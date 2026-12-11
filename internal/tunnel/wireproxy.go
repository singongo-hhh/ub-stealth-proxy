package tunnel

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/http"
	"os"
	"sync"
	"time"

	"github.com/go-ini/ini"
	"github.com/things-go/go-socks5"
	"github.com/things-go/go-socks5/bufferpool"
	"github.com/windtf/wireproxy"

	"github.com/singongo-hhh/ub-stealth-proxy/internal/config"
)

// Manager owns the active userspace WireGuard VirtualTun and its local proxy listener.
type Manager struct {
	mu        sync.Mutex
	vt        *wireproxy.VirtualTun
	listener  net.Listener
	httpSrv   *http.Server
	socksAddr string
	confPath  string
}

// NewManager creates a userspace tunnel manager targeting socksAddr (defaults to 127.0.0.1:10808).
func NewManager(socksAddr string) *Manager {
	if socksAddr == "" {
		socksAddr = config.DefaultSocks5BindAddr
	}
	return &Manager{socksAddr: socksAddr}
}

// Start reads confPath, injects [Socks5] strictly in memory, starts the userspace
// WireGuard device via wireproxy, and exposes the local SOCKS5 proxy listener.
func (m *Manager) Start(confPath string) error {
	m.mu.Lock()
	defer m.mu.Unlock()

	if m.vt != nil || m.listener != nil || m.httpSrv != nil {
		m.stopLocked()
	}

	raw, err := os.ReadFile(confPath)
	if err != nil {
		return fmt.Errorf("gagal membaca file config %q: %w", confPath, err)
	}

	injected, err := config.InjectSocks5Config(raw, m.socksAddr)
	if err != nil {
		return fmt.Errorf("konfigurasi WireGuard tidak valid: %w", err)
	}

	wpCfg, err := parseInMemoryConfig(injected, m.socksAddr)
	if err != nil {
		return fmt.Errorf("gagal mem-parsing konfigurasi wireproxy: %w", err)
	}

	// logLevel 0 (LogLevelSilent) keeps WireGuard output quiet and avoids leaking details.
	vt, err := wireproxy.StartWireguard(wpCfg, 0)
	if err != nil {
		return fmt.Errorf("gagal memulai userspace WireGuard: %w", err)
	}

	if len(wpCfg.Device.CheckAlive) > 0 {
		vt.StartPingIPs()
	}

	ln, err := net.Listen("tcp", m.socksAddr)
	if err != nil {
		vt.Dev.Close()
		return fmt.Errorf("gagal membuka listener SOCKS5 di %s: %w", m.socksAddr, err)
	}

	srv := socks5.NewServer(
		socks5.WithDial(vt.Tnet.DialContext),
		socks5.WithResolver(vt),
		socks5.WithAuthMethods([]socks5.Authenticator{socks5.NoAuthAuthenticator{}}),
		socks5.WithBufferPool(bufferpool.NewPool(256*1024)),
	)

	go func(s *socks5.Server, l net.Listener) {
		if serveErr := s.Serve(l); serveErr != nil && !errors.Is(serveErr, net.ErrClosed) {
			// Listener closed or failed; handled during shutdown/reload.
			_ = serveErr
		}
	}(srv, ln)

	m.vt = vt
	m.listener = ln
	m.confPath = confPath
	return nil
}

// Reload stops the active tunnel (if any) and starts a new tunnel from confPath.
func (m *Manager) Reload(confPath string) error {
	return m.Start(confPath)
}

// StartHTTP reads confPath, injects [http] strictly in memory, starts the userspace
// WireGuard device via wireproxy, binds listenAddr directly, and serves HTTP/CONNECT
// proxy traffic through the WireGuard tunnel.
func (m *Manager) StartHTTP(confPath string, listenAddr string) error {
	if listenAddr == "" {
		listenAddr = config.DefaultHTTPBindAddr
	}

	m.mu.Lock()
	defer m.mu.Unlock()

	if m.vt != nil || m.listener != nil || m.httpSrv != nil {
		m.stopLocked()
	}

	raw, err := os.ReadFile(confPath)
	if err != nil {
		return fmt.Errorf("gagal membaca file config %q: %w", confPath, err)
	}

	injected, err := config.InjectHTTPConfig(raw, listenAddr)
	if err != nil {
		return fmt.Errorf("konfigurasi WireGuard tidak valid: %w", err)
	}

	wpCfg, err := parseInMemoryConfigWithRoutine(injected, &wireproxy.HTTPConfig{BindAddress: listenAddr})
	if err != nil {
		return fmt.Errorf("gagal mem-parsing konfigurasi wireproxy: %w", err)
	}

	vt, err := wireproxy.StartWireguard(wpCfg, 0)
	if err != nil {
		return fmt.Errorf("gagal memulai userspace WireGuard: %w", err)
	}

	if len(wpCfg.Device.CheckAlive) > 0 {
		vt.StartPingIPs()
	}

	ln, err := net.Listen("tcp", listenAddr)
	if err != nil {
		vt.Dev.Close()
		return fmt.Errorf("gagal membuka listener HTTP proxy di %s: %w", listenAddr, err)
	}

	httpSrv := newHTTPProxyServer(vt.Tnet.DialContext)
	go func(s *http.Server, l net.Listener) {
		if serveErr := s.Serve(l); serveErr != nil && !errors.Is(serveErr, http.ErrServerClosed) && !errors.Is(serveErr, net.ErrClosed) {
			_ = serveErr
		}
	}(httpSrv, ln)

	m.vt = vt
	m.listener = ln
	m.httpSrv = httpSrv
	m.confPath = confPath
	return nil
}

// Stop closes the local proxy server/listener and shuts down the userspace WireGuard device.
func (m *Manager) Stop() {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.stopLocked()
}

// SocksAddr returns the SOCKS5 bind address used by this tunnel manager.
func (m *Manager) SocksAddr() string {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.socksAddr
}

// ConfigPath returns the currently loaded .conf path.
func (m *Manager) ConfigPath() string {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.confPath
}

func (m *Manager) stopLocked() {
	if m.httpSrv != nil {
		ctx, cancel := context.WithTimeout(context.Background(), 500*time.Millisecond)
		_ = m.httpSrv.Shutdown(ctx)
		cancel()
		_ = m.httpSrv.Close()
		m.httpSrv = nil
	}
	if m.listener != nil {
		_ = m.listener.Close()
		m.listener = nil
	}
	if m.vt != nil {
		if m.vt.Dev != nil {
			m.vt.Dev.Close()
		}
		m.vt = nil
	}
}

func parseInMemoryConfig(injectedINI string, socksAddr string) (*wireproxy.Configuration, error) {
	return parseInMemoryConfigWithRoutine(injectedINI, &wireproxy.Socks5Config{BindAddress: socksAddr})
}

func parseInMemoryConfigWithRoutine(injectedINI string, routine wireproxy.RoutineSpawner) (*wireproxy.Configuration, error) {
	iniOpt := ini.LoadOptions{
		Insensitive:            true,
		AllowShadows:           true,
		AllowNonUniqueSections: true,
	}
	cfg, err := ini.LoadSources(iniOpt, []byte(injectedINI))
	if err != nil {
		return nil, err
	}

	device := &wireproxy.DeviceConfig{
		MTU: 1420,
	}
	if err := wireproxy.ParseInterface(cfg, device); err != nil {
		return nil, err
	}
	if err := wireproxy.ParsePeers(cfg, &device.Peers); err != nil {
		return nil, err
	}

	resolve := &wireproxy.ResolveConfig{
		ResolveStrategy: "auto",
	}

	return &wireproxy.Configuration{
		Device:   device,
		Routines: []wireproxy.RoutineSpawner{routine},
		Resolve:  resolve,
	}, nil
}
