package tunnel

import (
	"bufio"
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"testing"
	"time"
)

func startTestProxy(t *testing.T, dial dialContextFunc) (*http.Server, net.Listener, string) {
	t.Helper()

	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatalf("failed to listen: %v", err)
	}

	srv := newHTTPProxyServer(dial)
	go func() {
		if err := srv.Serve(ln); err != nil && !errors.Is(err, http.ErrServerClosed) && !errors.Is(err, net.ErrClosed) {
			t.Logf("proxy serve error: %v", err)
		}
	}()

	t.Cleanup(func() {
		ctx, cancel := context.WithTimeout(context.Background(), 500*time.Millisecond)
		defer cancel()
		_ = srv.Shutdown(ctx)
		_ = srv.Close()
		_ = ln.Close()
	})

	return srv, ln, ln.Addr().String()
}

func TestHTTPProxyPlainForwarding(t *testing.T) {
	upstream := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("Proxy-Connection") != "" {
			t.Errorf("expected Proxy-Connection header stripped, got %q", r.Header.Get("Proxy-Connection"))
		}
		if r.Header.Get("Proxy-Authorization") != "" {
			t.Errorf("expected Proxy-Authorization header stripped, got %q", r.Header.Get("Proxy-Authorization"))
		}
		if r.Header.Get("Connection") != "" {
			t.Errorf("expected Connection header stripped, got %q", r.Header.Get("Connection"))
		}
		if r.Header.Get("Keep-Alive") != "" {
			t.Errorf("expected Keep-Alive header stripped, got %q", r.Header.Get("Keep-Alive"))
		}
		if r.Header.Get("X-Hop-Custom") != "" {
			t.Errorf("expected X-Hop-Custom header stripped, got %q", r.Header.Get("X-Hop-Custom"))
		}
		if got := r.Header.Get("X-Test-Header"); got != "stealth-ok" {
			t.Errorf("expected X-Test-Header=stealth-ok, got %q", got)
		}

		body, err := io.ReadAll(r.Body)
		if err != nil {
			t.Fatalf("read upstream body: %v", err)
		}

		w.Header().Set("X-Upstream-Reply", "pong")
		w.WriteHeader(http.StatusCreated)
		_, _ = fmt.Fprintf(w, "%s %s:%s", r.Method, r.URL.RequestURI(), string(body))
	}))
	defer upstream.Close()

	_, _, proxyAddr := startTestProxy(t, (&net.Dialer{}).DialContext)

	proxyURL, err := url.Parse("http://" + proxyAddr)
	if err != nil {
		t.Fatalf("parse proxy URL: %v", err)
	}

	client := &http.Client{
		Transport: &http.Transport{
			Proxy: http.ProxyURL(proxyURL),
		},
		Timeout: 5 * time.Second,
	}

	req, err := http.NewRequest(http.MethodPost, upstream.URL+"/hello?a=1", strings.NewReader("payload"))
	if err != nil {
		t.Fatalf("new request: %v", err)
	}
	req.Header.Set("X-Test-Header", "stealth-ok")
	req.Header.Set("Proxy-Connection", "keep-alive")
	req.Header.Set("Proxy-Authorization", "Basic secret")
	req.Header.Set("Connection", "keep-alive, X-Hop-Custom")
	req.Header.Set("Keep-Alive", "timeout=5")
	req.Header.Set("X-Hop-Custom", "should-not-forward")

	resp, err := client.Do(req)
	if err != nil {
		t.Fatalf("proxy request failed: %v", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusCreated {
		t.Fatalf("expected status 201, got %d", resp.StatusCode)
	}
	if got := resp.Header.Get("X-Upstream-Reply"); got != "pong" {
		t.Fatalf("expected X-Upstream-Reply=pong, got %q", got)
	}

	respBody, err := io.ReadAll(resp.Body)
	if err != nil {
		t.Fatalf("read response body: %v", err)
	}
	want := "POST /hello?a=1:payload"
	if string(respBody) != want {
		t.Fatalf("expected body %q, got %q", want, string(respBody))
	}
}

func TestHTTPProxyConnectTunnel(t *testing.T) {
	echoLn, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatalf("listen echo server: %v", err)
	}
	defer echoLn.Close()

	go func() {
		for {
			conn, err := echoLn.Accept()
			if err != nil {
				return
			}
			go func(c net.Conn) {
				defer c.Close()
				_, _ = io.Copy(c, c)
			}(conn)
		}
	}()

	_, _, proxyAddr := startTestProxy(t, (&net.Dialer{}).DialContext)

	conn, err := net.DialTimeout("tcp", proxyAddr, 3*time.Second)
	if err != nil {
		t.Fatalf("dial proxy: %v", err)
	}
	defer conn.Close()

	targetAddr := echoLn.Addr().String()
	reqStr := fmt.Sprintf("CONNECT %s HTTP/1.1\r\nHost: %s\r\n\r\n", targetAddr, targetAddr)
	if _, err := io.WriteString(conn, reqStr); err != nil {
		t.Fatalf("write CONNECT request: %v", err)
	}

	reader := bufio.NewReader(conn)
	resp, err := http.ReadResponse(reader, &http.Request{Method: http.MethodConnect})
	if err != nil {
		t.Fatalf("read CONNECT response: %v", err)
	}
	_ = resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected 200 Connection Established, got %d", resp.StatusCode)
	}

	msg := "hello-through-connect-tunnel\n"
	if _, err := io.WriteString(conn, msg); err != nil {
		t.Fatalf("write tunneled payload: %v", err)
	}

	line, err := reader.ReadString('\n')
	if err != nil {
		t.Fatalf("read tunneled echo: %v", err)
	}
	if line != msg {
		t.Fatalf("expected echoed %q, got %q", msg, line)
	}
}

func TestHTTPProxyBadGatewayOnDialFailure(t *testing.T) {
	failDial := func(ctx context.Context, network, addr string) (net.Conn, error) {
		return nil, errors.New("dial blocked")
	}

	_, _, proxyAddr := startTestProxy(t, failDial)

	proxyURL, err := url.Parse("http://" + proxyAddr)
	if err != nil {
		t.Fatalf("parse proxy URL: %v", err)
	}

	client := &http.Client{
		Transport: &http.Transport{
			Proxy: http.ProxyURL(proxyURL),
		},
		Timeout: 3 * time.Second,
	}

	resp, err := client.Get("http://ub.ac.id/test")
	if err != nil {
		t.Fatalf("plain HTTP call failed unexpectedly: %v", err)
	}
	_ = resp.Body.Close()
	if resp.StatusCode != http.StatusBadGateway {
		t.Fatalf("expected 502 Bad Gateway for plain HTTP, got %d", resp.StatusCode)
	}

	conn, err := net.DialTimeout("tcp", proxyAddr, 3*time.Second)
	if err != nil {
		t.Fatalf("dial proxy for CONNECT: %v", err)
	}
	defer conn.Close()

	if _, err := io.WriteString(conn, "CONNECT ub.ac.id:443 HTTP/1.1\r\nHost: ub.ac.id:443\r\n\r\n"); err != nil {
		t.Fatalf("write CONNECT: %v", err)
	}
	connectResp, err := http.ReadResponse(bufio.NewReader(conn), &http.Request{Method: http.MethodConnect})
	if err != nil {
		t.Fatalf("read CONNECT error response: %v", err)
	}
	_ = connectResp.Body.Close()
	if connectResp.StatusCode != http.StatusBadGateway {
		t.Fatalf("expected 502 Bad Gateway for CONNECT, got %d", connectResp.StatusCode)
	}
}

func TestHTTPProxyCloseFreesPortForRebind(t *testing.T) {
	srv, ln, addr := startTestProxy(t, (&net.Dialer{}).DialContext)

	// Confirm the proxy is accepting connections before closing.
	conn, err := net.DialTimeout("tcp", addr, 2*time.Second)
	if err != nil {
		t.Fatalf("dial active proxy: %v", err)
	}
	_ = conn.Close()

	ctx, cancel := context.WithTimeout(context.Background(), 500*time.Millisecond)
	defer cancel()
	_ = srv.Shutdown(ctx)
	_ = srv.Close()
	_ = ln.Close()

	rebound, err := net.Listen("tcp", addr)
	if err != nil {
		t.Fatalf("expected port %s to be freed immediately after close, got: %v", addr, err)
	}
	_ = rebound.Close()
}
