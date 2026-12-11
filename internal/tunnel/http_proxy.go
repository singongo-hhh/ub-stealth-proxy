package tunnel

import (
	"context"
	"fmt"
	"io"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"
)

var hopByHopHeaders = []string{
	"Proxy-Connection",
	"Connection",
	"Keep-Alive",
	"Proxy-Authenticate",
	"Proxy-Authorization",
	"TE",
	"Trailers",
	"Transfer-Encoding",
	"Upgrade",
}

type dialContextFunc func(ctx context.Context, network, addr string) (net.Conn, error)

func newHTTPProxyServer(dialContext dialContextFunc) *http.Server {
	transport := &http.Transport{
		DialContext:           dialContext,
		IdleConnTimeout:       90 * time.Second,
		TLSHandshakeTimeout:   15 * time.Second,
		ExpectContinueTimeout: 1 * time.Second,
	}

	var (
		connMu      sync.Mutex
		activeConns = make(map[net.Conn]struct{})
	)

	trackConn := func(c net.Conn) {
		connMu.Lock()
		activeConns[c] = struct{}{}
		connMu.Unlock()
	}

	untrackConn := func(c net.Conn) {
		connMu.Lock()
		delete(activeConns, c)
		connMu.Unlock()
	}

	handler := http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodConnect {
			handleConnectTunnel(w, r, dialContext, trackConn, untrackConn)
			return
		}
		handlePlainHTTP(w, r, transport)
	})

	srv := &http.Server{
		Handler:           handler,
		ReadHeaderTimeout: 30 * time.Second,
	}

	srv.RegisterOnShutdown(func() {
		transport.CloseIdleConnections()
		connMu.Lock()
		conns := make([]net.Conn, 0, len(activeConns))
		for c := range activeConns {
			conns = append(conns, c)
		}
		connMu.Unlock()
		for _, c := range conns {
			_ = c.Close()
		}
	})

	return srv
}

func handleConnectTunnel(
	w http.ResponseWriter,
	r *http.Request,
	dialContext dialContextFunc,
	trackConn func(net.Conn),
	untrackConn func(net.Conn),
) {
	target := r.Host
	if target == "" {
		target = r.URL.Host
	}
	if target == "" {
		http.Error(w, "missing CONNECT target host", http.StatusBadRequest)
		return
	}

	targetConn, err := dialContext(r.Context(), "tcp", target)
	if err != nil {
		http.Error(w, fmt.Sprintf("proxy connect failed: %v", err), http.StatusBadGateway)
		return
	}

	hj, ok := w.(http.Hijacker)
	if !ok {
		_ = targetConn.Close()
		http.Error(w, "hijacking not supported", http.StatusInternalServerError)
		return
	}

	clientConn, bufRW, err := hj.Hijack()
	if err != nil {
		_ = targetConn.Close()
		http.Error(w, fmt.Sprintf("hijack failed: %v", err), http.StatusServiceUnavailable)
		return
	}

	trackConn(clientConn)
	trackConn(targetConn)
	defer func() {
		untrackConn(clientConn)
		untrackConn(targetConn)
		_ = targetConn.Close()
		_ = clientConn.Close()
	}()

	if _, err := io.WriteString(clientConn, "HTTP/1.1 200 Connection Established\r\n\r\n"); err != nil {
		return
	}

	var clientReader io.Reader = clientConn
	if bufRW != nil && bufRW.Reader.Buffered() > 0 {
		clientReader = bufRW.Reader
	}

	var wg sync.WaitGroup
	wg.Add(2)

	go func() {
		defer wg.Done()
		_, _ = io.Copy(targetConn, clientReader)
		closeWriteOrConn(targetConn)
	}()

	go func() {
		defer wg.Done()
		_, _ = io.Copy(clientConn, targetConn)
		closeWriteOrConn(clientConn)
	}()

	wg.Wait()
}

func handlePlainHTTP(w http.ResponseWriter, r *http.Request, transport *http.Transport) {
	outReq := r.Clone(r.Context())
	outReq.RequestURI = ""
	outReq.Close = false

	if outReq.URL.Scheme == "" {
		outReq.URL.Scheme = "http"
	}
	if outReq.URL.Host == "" {
		outReq.URL.Host = outReq.Host
	}
	if outReq.URL.Host == "" {
		http.Error(w, "missing target host", http.StatusBadRequest)
		return
	}
	if outReq.Host == "" {
		outReq.Host = outReq.URL.Host
	}

	stripHopByHopHeaders(outReq.Header)

	resp, err := transport.RoundTrip(outReq)
	if err != nil {
		http.Error(w, fmt.Sprintf("proxy request failed: %v", err), http.StatusBadGateway)
		return
	}
	defer resp.Body.Close()

	stripHopByHopHeaders(resp.Header)

	dst := w.Header()
	for k, vals := range resp.Header {
		for _, v := range vals {
			dst.Add(k, v)
		}
	}
	w.WriteHeader(resp.StatusCode)
	_, _ = io.Copy(w, resp.Body)
}

func stripHopByHopHeaders(h http.Header) {
	for _, connVal := range h.Values("Connection") {
		for _, token := range strings.Split(connVal, ",") {
			if name := strings.TrimSpace(token); name != "" {
				h.Del(name)
			}
		}
	}
	for _, key := range hopByHopHeaders {
		h.Del(key)
	}
}

func closeWriteOrConn(c net.Conn) {
	if cw, ok := c.(interface{ CloseWrite() error }); ok {
		_ = cw.CloseWrite()
		return
	}
	_ = c.Close()
}
