package pac

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/http"
	"sync"
	"time"
)

const (
	DefaultListenAddr = "127.0.0.1:18080"
	PACPath           = "/ub.pac"
	PACContentType    = "application/x-ns-proxy-autoconfig"
)

// GeneratePAC returns a Proxy Auto-Config (PAC) script that routes only ub.ac.id
// and *.ub.ac.id through the local SOCKS5 proxy, sending all other hosts DIRECT.
func GeneratePAC(socksAddr string) string {
	return fmt.Sprintf(`function FindProxyForURL(url, host) {
    host = host.toLowerCase();
    if (host === "ub.ac.id" || dnsDomainIs(host, ".ub.ac.id")) {
        return "SOCKS5 %s; DIRECT";
    }
    return "DIRECT";
}
`, socksAddr)
}

// Server serves /ub.pac over local HTTP on 127.0.0.1.
type Server struct {
	mu        sync.RWMutex
	socksAddr string
	listener  net.Listener
	httpSrv   *http.Server
}

// Start binds defaultAddr (falling back to 127.0.0.1:0 if busy) and serves /ub.pac.
func Start(defaultAddr string, socksAddr string) (*Server, error) {
	if defaultAddr == "" {
		defaultAddr = DefaultListenAddr
	}
	if socksAddr == "" {
		socksAddr = "127.0.0.1:10808"
	}

	ln, err := net.Listen("tcp", defaultAddr)
	if err != nil {
		ln, err = net.Listen("tcp", "127.0.0.1:0")
		if err != nil {
			return nil, fmt.Errorf("gagal menjalankan PAC HTTP server: %w", err)
		}
	}

	s := &Server{
		socksAddr: socksAddr,
		listener:  ln,
	}

	mux := http.NewServeMux()
	mux.HandleFunc(PACPath, s.handlePAC)

	s.httpSrv = &http.Server{
		Handler:           mux,
		ReadHeaderTimeout: 5 * time.Second,
	}

	go func() {
		if err := s.httpSrv.Serve(ln); err != nil && !errors.Is(err, http.ErrServerClosed) {
			_ = err
		}
	}()

	return s, nil
}

func (s *Server) handlePAC(w http.ResponseWriter, r *http.Request) {
	s.mu.RLock()
	socks := s.socksAddr
	s.mu.RUnlock()

	w.Header().Set("Content-Type", PACContentType)
	w.Header().Set("Cache-Control", "no-store")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write([]byte(GeneratePAC(socks)))
}

// SetSocksAddr updates the SOCKS5 target address served by /ub.pac.
func (s *Server) SetSocksAddr(socksAddr string) {
	if socksAddr == "" {
		return
	}
	s.mu.Lock()
	s.socksAddr = socksAddr
	s.mu.Unlock()
}

// URL returns the full http://127.0.0.1:<port>/ub.pac URL.
func (s *Server) URL() string {
	return fmt.Sprintf("http://%s%s", s.listener.Addr().String(), PACPath)
}

// Shutdown gracefully closes the local PAC HTTP server.
func (s *Server) Shutdown(ctx context.Context) error {
	if s == nil || s.httpSrv == nil {
		return nil
	}
	return s.httpSrv.Shutdown(ctx)
}
