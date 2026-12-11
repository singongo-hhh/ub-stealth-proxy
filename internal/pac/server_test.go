package pac

import (
	"context"
	"io"
	"net"
	"net/http"
	"strings"
	"testing"
	"time"
)

func TestGeneratePAC(t *testing.T) {
	script := GeneratePAC("127.0.0.1:10808")
	required := []string{
		`function FindProxyForURL(url, host)`,
		`host === "ub.ac.id"`,
		`dnsDomainIs(host, ".ub.ac.id")`,
		`return "SOCKS5 127.0.0.1:10808; DIRECT";`,
		`return "DIRECT";`,
	}
	for _, needle := range required {
		if !strings.Contains(script, needle) {
			t.Fatalf("PAC script missing %q:\n%s", needle, script)
		}
	}
}

func TestPACServerAndPortFallback(t *testing.T) {
	// Occupy a port first to verify fallback to ephemeral port.
	busyLn, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer busyLn.Close()

	srv, err := Start(busyLn.Addr().String(), "127.0.0.1:10808")
	if err != nil {
		t.Fatalf("expected fallback port when default is busy, got error: %v", err)
	}
	defer func() {
		ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
		defer cancel()
		_ = srv.Shutdown(ctx)
	}()

	if srv.URL() == "http://"+busyLn.Addr().String()+PACPath {
		t.Fatalf("expected fallback port different from occupied %s", busyLn.Addr().String())
	}

	resp, err := http.Get(srv.URL())
	if err != nil {
		t.Fatalf("GET %s failed: %v", srv.URL(), err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected HTTP 200, got %d", resp.StatusCode)
	}
	if ct := resp.Header.Get("Content-Type"); !strings.Contains(ct, PACContentType) {
		t.Fatalf("expected Content-Type %q, got %q", PACContentType, ct)
	}

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		t.Fatal(err)
	}
	if !strings.Contains(string(body), "SOCKS5 127.0.0.1:10808; DIRECT") {
		t.Fatalf("unexpected PAC body:\n%s", string(body))
	}
}
