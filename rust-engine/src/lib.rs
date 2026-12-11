mod config;
mod tunnel;

use config::parse_wireguard_config_file;
use jni::objects::{JObject, JString, JValue};
use jni::sys::{jboolean, jint, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use log::{error, info, warn};
use std::path::Path;
use std::sync::{Mutex, Once, OnceLock};
use tunnel::TunnelController;

static LOGGER_INIT: Once = Once::new();
static CONTROLLER: OnceLock<Mutex<TunnelController>> = OnceLock::new();

fn init_logger() {
    LOGGER_INIT.call_once(|| {
        #[cfg(target_os = "android")]
        {
            android_logger::init_once(
                android_logger::Config::default()
                    .with_max_level(log::LevelFilter::Info)
                    .with_tag("ubstealth"),
            );
        }
    });
}

fn controller() -> &'static Mutex<TunnelController> {
    CONTROLLER.get_or_init(|| Mutex::new(TunnelController::new()))
}

fn jstring_to_string(env: &mut JNIEnv, input: JString) -> Result<String, String> {
    if input.is_null() {
        return Err("Null JNI string parameter".to_string());
    }
    env.get_string(&input)
        .map(Into::into)
        .map_err(|e| format!("Failed to read JNI string: {e}"))
}

fn to_jstring(env: &mut JNIEnv, value: &str) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(e) => {
            error!("Failed to allocate JNI string: {e}");
            std::ptr::null_mut()
        }
    }
}

/// Calls Android `VpnService.protect(int socket)` via JNI so the WireGuard UDP socket
/// bypasses the VPN TUN interface and never loops back into itself.
fn protect_socket(env: &mut JNIEnv, vpn_service: &JObject, fd: i32) -> Result<bool, String> {
    if vpn_service.is_null() {
        return Ok(true);
    }
    let result = env
        .call_method(vpn_service, "protect", "(I)Z", &[JValue::Int(fd)])
        .map_err(|e| format!("JNI VpnService.protect({fd}) call failed: {e}"))?;
    result
        .z()
        .map_err(|e| format!("Unexpected return type from VpnService.protect({fd}): {e}"))
}

fn start_tunnel_impl(
    env: &mut JNIEnv,
    conf_path: JString,
    tun_fd: Option<i32>,
    vpn_service: Option<&JObject>,
) -> jstring {
    init_logger();

    let path_str = match jstring_to_string(env, conf_path) {
        Ok(s) => s,
        Err(e) => return to_jstring(env, &e),
    };

    let cfg = match parse_wireguard_config_file(Path::new(&path_str)) {
        Ok(c) => c,
        Err(e) => {
            error!("Config parse error: {e}");
            return to_jstring(env, &e);
        }
    };

    let mut guard = match controller().lock() {
        Ok(g) => g,
        Err(_) => return to_jstring(env, "Tunnel controller mutex poisoned"),
    };

    let start_res = guard.start(cfg, tun_fd, |udp_fd| match vpn_service {
        Some(svc) => protect_socket(env, svc, udp_fd),
        None => Ok(true),
    });

    match start_res {
        Ok(()) => {
            info!("Rust boringtun tunnel started successfully");
            to_jstring(env, "")
        }
        Err(e) => {
            error!("Rust boringtun tunnel failed to start: {e}");
            to_jstring(env, &e)
        }
    }
}

fn stop_tunnel_impl() {
    init_logger();
    match controller().lock() {
        Ok(mut guard) => guard.stop(),
        Err(_) => warn!("Tunnel controller mutex poisoned during stop"),
    }
}

/// Primary JNI entrypoint for Android VpnService TUN mode:
/// `external fun startTunnel(confPath: String, tunFd: Int, vpnService: Any?): String`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_startTunnel(
    mut env: JNIEnv,
    _thiz: JObject,
    conf_path: JString,
    tun_fd: jint,
    vpn_service: JObject,
) -> jstring {
    let fd = if tun_fd >= 0 { Some(tun_fd) } else { None };
    let svc = if vpn_service.is_null() {
        None
    } else {
        Some(&vpn_service)
    };
    start_tunnel_impl(&mut env, conf_path, fd, svc)
}

/// Primary JNI entrypoint to stop the Rust boringtun tunnel:
/// `external fun stopTunnel()`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_stopTunnel(
    _env: JNIEnv,
    _thiz: JObject,
) {
    stop_tunnel_impl();
}

/// Returns current engine status (`IDLE`, `STARTING`, `RUNNING`, or `ERROR: ...`):
/// `external fun getStatus(): String`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_getStatus(
    mut env: JNIEnv,
    _thiz: JObject,
) -> jstring {
    init_logger();
    let status = controller()
        .lock()
        .map(|g| g.status_string())
        .unwrap_or_else(|_| "ERROR: mutex poisoned".to_string());
    to_jstring(&mut env, &status)
}

/// Returns `true` if the Rust boringtun tunnel loop is actively running:
/// `external fun isRunning(): Boolean`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_isRunning(
    _env: JNIEnv,
    _thiz: JObject,
) -> jboolean {
    init_logger();
    let running = controller()
        .lock()
        .map(|g| g.is_running())
        .unwrap_or(false);
    if running {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

/// Backward-compatible JNI entrypoint matching the existing `TunnelManager.kt` contract:
/// `private external fun nativeStartTunnel(confPath: String, listenAddr: String): String`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_nativeStartTunnel(
    mut env: JNIEnv,
    _thiz: JObject,
    conf_path: JString,
    _listen_addr: JString,
) -> jstring {
    start_tunnel_impl(&mut env, conf_path, None, None)
}

/// Backward-compatible JNI entrypoint matching the existing `TunnelManager.kt` contract:
/// `private external fun nativeStopTunnel()`
#[no_mangle]
pub extern "system" fn Java_id_ac_ub_stealthproxy_TunnelManager_nativeStopTunnel(
    _env: JNIEnv,
    _thiz: JObject,
) {
    stop_tunnel_impl();
}
