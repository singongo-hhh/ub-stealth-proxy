package config

import (
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"
)

const sampleValidConf = `# Konfigurasi uji dummy (bukan key asli)
[Interface]
PrivateKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=
Address = 10.10.10.2/32, fd00::2/128
DNS = 10.10.10.1

[Peer]
PublicKey = BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB=
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = 198.51.100.10:51820
`

func TestValidateWireGuardConfig(t *testing.T) {
	if err := ValidateWireGuardConfig([]byte(sampleValidConf)); err != nil {
		t.Fatalf("expected valid config, got error: %v", err)
	}

	cases := []struct {
		name string
		body string
		want error
	}{
		{name: "empty", body: "   \n ", want: ErrEmptyConfig},
		{name: "no interface", body: "[Peer]\nPublicKey = x\nEndpoint = 1.2.3.4:51820\n", want: ErrMissingInterface},
		{name: "no private key", body: "[Interface]\nAddress = 10.0.0.2/32\n[Peer]\nPublicKey = x\nEndpoint = 1.2.3.4:51820\n", want: ErrMissingPrivateKey},
		{name: "no peer", body: "[Interface]\nPrivateKey = x\n", want: ErrMissingPeer},
		{name: "no public key", body: "[Interface]\nPrivateKey = x\n[Peer]\nEndpoint = 1.2.3.4:51820\n", want: ErrMissingPublicKey},
		{name: "no endpoint", body: "[Interface]\nPrivateKey = x\n[Peer]\nPublicKey = y\n", want: ErrMissingEndpoint},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			err := ValidateWireGuardConfig([]byte(tc.body))
			if !errors.Is(err, tc.want) {
				t.Fatalf("got error %v, want %v", err, tc.want)
			}
		})
	}
}

func TestInjectSocks5Config(t *testing.T) {
	out, err := InjectSocks5Config([]byte(sampleValidConf), DefaultSocks5BindAddr)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if !strings.Contains(out, "[Socks5]\nBindAddress = 127.0.0.1:10808\n") {
		t.Fatalf("injected config missing Socks5 section:\n%s", out)
	}
	if !strings.Contains(out, "# Konfigurasi uji dummy") {
		t.Fatalf("expected comments to be preserved:\n%s", out)
	}

	withExistingSocks := sampleValidConf + "\n[Socks5]\nBindAddress = 127.0.0.1:9999\n"
	replaced, err := InjectSocks5Config([]byte(withExistingSocks), "127.0.0.1:10809")
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if strings.Contains(replaced, "127.0.0.1:9999") {
		t.Fatalf("old Socks5 bind should be stripped:\n%s", replaced)
	}
	if strings.Count(replaced, "[Socks5]") != 1 || !strings.Contains(replaced, "BindAddress = 127.0.0.1:10809") {
		t.Fatalf("expected exactly one new Socks5 section:\n%s", replaced)
	}
}

func TestInjectHTTPConfig(t *testing.T) {
	out, err := InjectHTTPConfig([]byte(sampleValidConf), "")
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if !strings.Contains(out, "[http]\nBindAddress = 127.0.0.1:18081\n") {
		t.Fatalf("injected config missing default [http] section:\n%s", out)
	}
	if !strings.Contains(out, "# Konfigurasi uji dummy") {
		t.Fatalf("expected comments to be preserved:\n%s", out)
	}

	withExistingHTTP := sampleValidConf + "\n[HTTP]\nBindAddress = 127.0.0.1:8888\n"
	replaced, err := InjectHTTPConfig([]byte(withExistingHTTP), "127.0.0.1:18082")
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if strings.Contains(replaced, "127.0.0.1:8888") {
		t.Fatalf("old HTTP bind should be stripped:\n%s", replaced)
	}
	if strings.Count(strings.ToLower(replaced), "[http]") != 1 || !strings.Contains(replaced, "[http]\nBindAddress = 127.0.0.1:18082") {
		t.Fatalf("expected exactly one new [http] section:\n%s", replaced)
	}

	if _, err := InjectHTTPConfig([]byte("[Interface]\nPrivateKey = x\n"), DefaultHTTPBindAddr); !errors.Is(err, ErrMissingPeer) {
		t.Fatalf("expected ErrMissingPeer, got %v", err)
	}
}

func TestResolveConfigPriority(t *testing.T) {
	tmp := t.TempDir()
	workDir := filepath.Join(tmp, "work")
	appData := filepath.Join(tmp, "appdata")
	configDir := filepath.Join(workDir, "config")
	if err := os.MkdirAll(configDir, 0o755); err != nil {
		t.Fatal(err)
	}

	cliConf := filepath.Join(tmp, "cli.conf")
	localConf := filepath.Join(configDir, "ub.conf")
	pickedConf := filepath.Join(tmp, "picked.conf")
	for _, p := range []string{cliConf, localConf, pickedConf} {
		if err := os.WriteFile(p, []byte(sampleValidConf), 0o600); err != nil {
			t.Fatal(err)
		}
	}

	// 1. CLI arg wins over ./config/*.conf and AppData
	got, err := ResolveConfig([]string{cliConf}, workDir, appData, func() (string, error) {
		t.Fatal("picker should not be called when CLI arg exists")
		return "", nil
	})
	if err != nil || got != cliConf {
		t.Fatalf("expected %s, got %s (err=%v)", cliConf, got, err)
	}

	// 2. ./config/*.conf wins over AppData
	got, err = ResolveConfig(nil, workDir, appData, func() (string, error) {
		t.Fatal("picker should not be called when ./config/*.conf exists")
		return "", nil
	})
	if err != nil || got != localConf {
		t.Fatalf("expected %s, got %s (err=%v)", localConf, got, err)
	}

	// 3. Picker fallback copies selected file into AppData/ub-stealth-proxy/active.conf
	emptyWork := filepath.Join(tmp, "empty-work")
	got, err = ResolveConfig(nil, emptyWork, appData, func() (string, error) {
		return pickedConf, nil
	})
	expectedSaved := ActiveConfigPathIn(appData)
	if err != nil || got != expectedSaved {
		t.Fatalf("expected %s, got %s (err=%v)", expectedSaved, got, err)
	}

	// 4. Subsequent run reads saved active.conf without invoking picker
	got, err = ResolveConfig(nil, emptyWork, appData, func() (string, error) {
		t.Fatal("picker should not be called when active.conf exists")
		return "", nil
	})
	if err != nil || got != expectedSaved {
		t.Fatalf("expected %s, got %s (err=%v)", expectedSaved, got, err)
	}
}
