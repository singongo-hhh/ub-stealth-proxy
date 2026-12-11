use crate::config::WireGuardConfig;
use boringtun::noise::{Tunn, TunnResult};
use boringtun::x25519::{PublicKey, StaticSecret};
use log::{debug, error, info, warn};
use std::net::{SocketAddr, ToSocketAddrs};
use std::sync::{Arc, Mutex};
use std::thread::{self, JoinHandle};
use std::time::Duration;
use tokio::net::UdpSocket;
use tokio::sync::watch;

const MAX_PACKET_BUF: usize = 65536;
const TIMER_TICK_MS: u64 = 250;

#[derive(Debug, Clone)]
pub enum TunnelStatus {
    Idle,
    Starting,
    Running,
    Error(String),
}

impl TunnelStatus {
    pub fn as_str(&self) -> String {
        match self {
            TunnelStatus::Idle => "IDLE".to_string(),
            TunnelStatus::Starting => "STARTING".to_string(),
            TunnelStatus::Running => "RUNNING".to_string(),
            TunnelStatus::Error(msg) => format!("ERROR: {msg}"),
        }
    }

    pub fn is_running(&self) -> bool {
        matches!(self, TunnelStatus::Running)
    }
}

pub struct TunnelController {
    shutdown_tx: Option<watch::Sender<bool>>,
    worker: Option<JoinHandle<()>>,
    status: Arc<Mutex<TunnelStatus>>,
}

impl TunnelController {
    pub fn new() -> Self {
        Self {
            shutdown_tx: None,
            worker: None,
            status: Arc::new(Mutex::new(TunnelStatus::Idle)),
        }
    }

    pub fn status_string(&self) -> String {
        self.status
            .lock()
            .map(|s| s.as_str())
            .unwrap_or_else(|_| "ERROR: poisoned state".to_string())
    }

    pub fn is_running(&self) -> bool {
        self.status
            .lock()
            .map(|s| s.is_running())
            .unwrap_or(false)
    }

    pub fn stop(&mut self) {
        if let Some(tx) = self.shutdown_tx.take() {
            let _ = tx.send(true);
        }
        if let Some(handle) = self.worker.take() {
            let _ = handle.join();
        }
        if let Ok(mut st) = self.status.lock() {
            *st = TunnelStatus::Idle;
        }
        info!("WireGuard Rust engine stopped");
    }

    /// Starts the boringtun WireGuard engine.
    ///
    /// - `tun_fd`: Android `VpnService.Builder.establish().detachFd()` file descriptor (`>= 0`),
    ///   or `None` when invoked via legacy proxy-compat mode.
    /// - `protect_udp_fd`: optional callback invoked synchronously on the calling thread (where
    ///   `JNIEnv` is valid) with the newly bound UDP socket fd so `VpnService.protect(fd)` can
    ///   exempt the WireGuard transport socket from VPN routing loops.
    pub fn start<F>(
        &mut self,
        cfg: WireGuardConfig,
        tun_fd: Option<i32>,
        protect_udp_fd: F,
    ) -> Result<(), String>
    where
        F: FnOnce(i32) -> Result<bool, String>,
    {
        self.stop();

        if let Ok(mut st) = self.status.lock() {
            *st = TunnelStatus::Starting;
        }

        let endpoint = resolve_endpoint(&cfg.peer.endpoint)?;
        let std_udp = bind_udp_socket(endpoint)?;

        #[cfg(unix)]
        {
            use std::os::unix::io::AsRawFd;
            let udp_raw_fd = std_udp.as_raw_fd();
            match protect_udp_fd(udp_raw_fd) {
                Ok(true) => info!("Protected WireGuard UDP socket fd={udp_raw_fd}"),
                Ok(false) => {
                    warn!("VpnService.protect(fd={udp_raw_fd}) returned false");
                }
                Err(e) => {
                    let msg = format!("Failed to protect UDP socket: {e}");
                    self.set_error(&msg);
                    return Err(msg);
                }
            }
        }
        #[cfg(not(unix))]
        {
            let _ = protect_udp_fd;
        }

        let static_private = StaticSecret::from(cfg.interface.private_key);
        let peer_public = PublicKey::from(cfg.peer.public_key);
        let keepalive = cfg.peer.persistent_keepalive.or(Some(25));

        let tunn = Tunn::new(
            static_private,
            peer_public,
            cfg.peer.preshared_key,
            keepalive,
            0,
            None,
        )
        .map_err(|e| {
            let msg = format!("Failed to initialize boringtun Tunn: {e}");
            self.set_error(&msg);
            msg
        })?;

        #[cfg(unix)]
        let dup_tun_fd = match tun_fd {
            Some(fd) if fd >= 0 => {
                // Duplicate the fd so Rust owns its lifecycle independently of ParcelFileDescriptor.
                let duplicated = unsafe { libc::dup(fd) };
                if duplicated < 0 {
                    let err = std::io::Error::last_os_error();
                    let msg = format!("Failed to dup tunFd={fd}: {err}");
                    self.set_error(&msg);
                    return Err(msg);
                }
                Some(duplicated)
            }
            _ => None,
        };
        #[cfg(not(unix))]
        let dup_tun_fd = tun_fd;

        info!(
            "Starting boringtun tunnel -> endpoint={} peer={} addresses={:?} dns={:?} mtu={:?} allowed_ips={:?} tun_fd={:?}",
            endpoint,
            cfg.peer.public_key_fingerprint(),
            cfg.interface.addresses,
            cfg.interface.dns,
            cfg.interface.mtu,
            cfg.peer.allowed_ips,
            dup_tun_fd
        );

        let (shutdown_tx, shutdown_rx) = watch::channel(false);
        let status_arc = Arc::clone(&self.status);

        let worker = thread::Builder::new()
            .name("ubstealth-wg".to_string())
            .spawn(move || {
                let rt = match tokio::runtime::Builder::new_current_thread()
                    .enable_all()
                    .build()
                {
                    Ok(rt) => rt,
                    Err(e) => {
                        error!("Failed to build tokio runtime: {e}");
                        if let Ok(mut st) = status_arc.lock() {
                            *st = TunnelStatus::Error(format!("Tokio runtime error: {e}"));
                        }
                        close_tun_fd(dup_tun_fd);
                        return;
                    }
                };

                if let Ok(mut st) = status_arc.lock() {
                    *st = TunnelStatus::Running;
                }

                let run_result =
                    rt.block_on(run_tunnel_loop(tunn, std_udp, endpoint, dup_tun_fd, shutdown_rx));

                close_tun_fd(dup_tun_fd);

                if let Err(err) = run_result {
                    error!("Tunnel loop exited with error: {err}");
                    if let Ok(mut st) = status_arc.lock() {
                        *st = TunnelStatus::Error(err);
                    }
                } else if let Ok(mut st) = status_arc.lock() {
                    *st = TunnelStatus::Idle;
                }
            })
            .map_err(|e| {
                close_tun_fd(dup_tun_fd);
                let msg = format!("Failed to spawn tunnel worker thread: {e}");
                self.set_error(&msg);
                msg
            })?;

        self.shutdown_tx = Some(shutdown_tx);
        self.worker = Some(worker);
        Ok(())
    }

    fn set_error(&self, msg: &str) {
        if let Ok(mut st) = self.status.lock() {
            *st = TunnelStatus::Error(msg.to_string());
        }
    }
}

fn resolve_endpoint(raw: &str) -> Result<SocketAddr, String> {
    if let Ok(addr) = raw.parse::<SocketAddr>() {
        return Ok(addr);
    }
    raw.to_socket_addrs()
        .map_err(|e| format!("Failed to resolve Endpoint '{raw}': {e}"))?
        .next()
        .ok_or_else(|| format!("No IP address resolved for Endpoint '{raw}'"))
}

fn bind_udp_socket(endpoint: SocketAddr) -> Result<std::net::UdpSocket, String> {
    let bind_addr = if endpoint.is_ipv6() {
        "[::]:0"
    } else {
        "0.0.0.0:0"
    };
    let sock = std::net::UdpSocket::bind(bind_addr)
        .map_err(|e| format!("Failed to bind UDP socket ({bind_addr}): {e}"))?;
    sock.set_nonblocking(true)
        .map_err(|e| format!("Failed to set UDP socket nonblocking: {e}"))?;
    Ok(sock)
}

async fn run_tunnel_loop(
    mut tunn: Tunn,
    std_udp: std::net::UdpSocket,
    endpoint: SocketAddr,
    tun_fd: Option<i32>,
    mut shutdown_rx: watch::Receiver<bool>,
) -> Result<(), String> {
    let udp = UdpSocket::from_std(std_udp)
        .map_err(|e| format!("Failed to register UDP socket with tokio: {e}"))?;
    udp.connect(endpoint)
        .await
        .map_err(|e| format!("Failed to connect UDP socket to {endpoint}: {e}"))?;

    // Kick off initial WireGuard handshake immediately.
    let mut scratch = vec![0u8; MAX_PACKET_BUF];
    match tunn.format_handshake_initiation(&mut scratch, false) {
        TunnResult::WriteToNetwork(pkt) => {
            if let Err(e) = udp.send(pkt).await {
                warn!("Initial handshake send failed: {e}");
            } else {
                debug!("Sent initial WireGuard handshake initiation ({} bytes)", pkt.len());
            }
        }
        TunnResult::Done => {}
        TunnResult::Err(e) => warn!("Initial handshake formatting error: {e:?}"),
        _ => {}
    }

    // Channel for outbound IP packets read from Android TUN fd.
    let (tun_tx, mut tun_rx) = tokio::sync::mpsc::channel::<Vec<u8>>(256);
    if let Some(fd) = tun_fd {
        spawn_tun_reader(fd, tun_tx, shutdown_rx.clone());
    }

    let mut udp_buf = vec![0u8; MAX_PACKET_BUF];
    let mut timer = tokio::time::interval(Duration::from_millis(TIMER_TICK_MS));

    loop {
        tokio::select! {
            changed = shutdown_rx.changed() => {
                if changed.is_err() || *shutdown_rx.borrow() {
                    info!("Shutdown signal received in boringtun loop");
                    break;
                }
            }
            maybe_pkt = tun_rx.recv(), if tun_fd.is_some() => {
                let Some(ip_pkt) = maybe_pkt else {
                    info!("TUN reader channel closed");
                    break;
                };
                match tunn.encapsulate(&ip_pkt, &mut scratch) {
                    TunnResult::WriteToNetwork(enc) => {
                        if let Err(e) = udp.send(enc).await {
                            warn!("UDP send error: {e}");
                        }
                    }
                    TunnResult::Done => {}
                    TunnResult::Err(e) => debug!("boringtun encapsulate error: {e:?}"),
                    _ => {}
                }
            }
            recv_res = udp.recv(&mut udp_buf) => {
                match recv_res {
                    Ok(n) if n > 0 => {
                        handle_udp_datagram(&mut tunn, &udp, tun_fd, &udp_buf[..n], &mut scratch).await;
                    }
                    Ok(_) => {}
                    Err(e) => {
                        warn!("UDP recv error: {e}");
                    }
                }
            }
            _ = timer.tick() => {
                match tunn.update_timers(&mut scratch) {
                    TunnResult::WriteToNetwork(pkt) => {
                        if let Err(e) = udp.send(pkt).await {
                            warn!("Timer packet UDP send error: {e}");
                        }
                    }
                    TunnResult::Done => {}
                    TunnResult::Err(e) => debug!("boringtun update_timers error: {e:?}"),
                    _ => {}
                }
            }
        }
    }

    Ok(())
}

async fn handle_udp_datagram(
    tunn: &mut Tunn,
    udp: &UdpSocket,
    tun_fd: Option<i32>,
    datagram: &[u8],
    scratch: &mut [u8],
) {
    match tunn.decapsulate(None, datagram, scratch) {
        TunnResult::WriteToNetwork(reply) => {
            if let Err(e) = udp.send(reply).await {
                warn!("UDP handshake reply send error: {e}");
                return;
            }
            // Drain any queued packets after handshake completion (required by boringtun).
            loop {
                match tunn.decapsulate(None, &[], scratch) {
                    TunnResult::WriteToNetwork(queued) => {
                        if let Err(e) = udp.send(queued).await {
                            warn!("UDP queued packet send error: {e}");
                            break;
                        }
                    }
                    TunnResult::Done => break,
                    TunnResult::Err(e) => {
                        debug!("boringtun drain error: {e:?}");
                        break;
                    }
                    _ => break,
                }
            }
        }
        TunnResult::WriteToTunnelV4(pkt, _) | TunnResult::WriteToTunnelV6(pkt, _) => {
            if let Some(fd) = tun_fd {
                if let Err(e) = write_tun_packet(fd, pkt) {
                    warn!("TUN write error: {e}");
                }
            }
        }
        TunnResult::Done => {}
        TunnResult::Err(e) => debug!("boringtun decapsulate error: {e:?}"),
    }
}

#[cfg(unix)]
fn spawn_tun_reader(
    fd: i32,
    tx: tokio::sync::mpsc::Sender<Vec<u8>>,
    shutdown_rx: watch::Receiver<bool>,
) {
    thread::Builder::new()
        .name("ubstealth-tun-rx".to_string())
        .spawn(move || {
            let mut buf = vec![0u8; MAX_PACKET_BUF];
            loop {
                if *shutdown_rx.borrow() {
                    break;
                }
                let n = unsafe {
                    libc::read(fd, buf.as_mut_ptr() as *mut libc::c_void, buf.len())
                };
                if n > 0 {
                    let pkt = buf[..n as usize].to_vec();
                    if tx.blocking_send(pkt).is_err() {
                        break;
                    }
                } else if n == 0 {
                    break;
                } else {
                    let err = std::io::Error::last_os_error();
                    if err.kind() == std::io::ErrorKind::Interrupted {
                        continue;
                    }
                    if !*shutdown_rx.borrow() {
                        debug!("TUN read loop exited: {err}");
                    }
                    break;
                }
            }
        })
        .ok();
}

#[cfg(not(unix))]
fn spawn_tun_reader(
    _fd: i32,
    _tx: tokio::sync::mpsc::Sender<Vec<u8>>,
    _shutdown_rx: watch::Receiver<bool>,
) {
}

#[cfg(unix)]
fn write_tun_packet(fd: i32, pkt: &[u8]) -> Result<(), String> {
    let n = unsafe { libc::write(fd, pkt.as_ptr() as *const libc::c_void, pkt.len()) };
    if n < 0 {
        Err(format!(
            "libc::write(fd={fd}) failed: {}",
            std::io::Error::last_os_error()
        ))
    } else {
        Ok(())
    }
}

#[cfg(not(unix))]
fn write_tun_packet(_fd: i32, _pkt: &[u8]) -> Result<(), String> {
    Ok(())
}

#[cfg(unix)]
fn close_tun_fd(tun_fd: Option<i32>) {
    if let Some(fd) = tun_fd {
        if fd >= 0 {
            unsafe {
                libc::close(fd);
            }
        }
    }
}

#[cfg(not(unix))]
fn close_tun_fd(_tun_fd: Option<i32>) {}
