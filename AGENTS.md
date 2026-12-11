# AGENTS.md — `ub-stealth-proxy`

## Overview & Architecture

`ub-stealth-proxy` is a Windows-first, Pure Go (`CGO_ENABLED=0`) stealth WireGuard userspace proxy designed for Universitas Brawijaya (`*.ub.ac.id`) resources without requiring Administrator privileges, virtual network adapters (Wintun/TAP), or a Windows VPN tray icon.

### Module Structure

- `cmd/launcher/` — Application entrypoint (`main.go`): resolves `.conf`, initializes userspace WireGuard tunnel, launches local PAC HTTP server, hooks Windows Internet Settings (`AutoConfigURL`), registers signal/console close handlers, and runs the system tray UI.
- `internal/config/` — Per-user WireGuard `.conf` discovery, validation, in-memory `[Socks5]` injection, `%APPDATA%\ub-stealth-proxy\active.conf` persistence, and native Windows `comdlg32.dll` (`GetOpenFileNameW`) file picker (`picker_windows.go`, `picker_other.go`).
- `internal/tunnel/` — Userspace WireGuard engine wrapping `github.com/windtf/wireproxy` (formerly `github.com/whyvl/wireproxy`) to expose a local SOCKS5 listener (`127.0.0.1:10808`) entirely in memory without modifying the user's original `.conf` file.
- `internal/pac/` — Local HTTP PAC server (`127.0.0.1:18080`, fallback `:0`) serving `/ub.pac` (`application/x-ns-proxy-autoconfig`) that routes only `ub.ac.id` and `*.ub.ac.id` through SOCKS5 and sends all other traffic `DIRECT`.
- `internal/proxy/` — OS-specific proxy hook & cleanup (`hook_windows.go`, `hook_other.go`). On Windows, updates `HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings\AutoConfigURL` via `golang.org/x/sys/windows/registry` and calls `wininet.dll` `InternetSetOptionW` (`INTERNET_OPTION_SETTINGS_CHANGED=39`, `INTERNET_OPTION_REFRESH=37`), plus `SetConsoleCtrlHandler` for graceful cleanup.
- `internal/tray/` — Minimalist system tray UI (`github.com/getlantern/systray`) with embedded 16x16 `.ico` bytes, connection status, **"Ganti File .conf"**, and **"Keluar"**.

---

## Security Rules (Mandatory)

1. **NEVER read, inspect, print, log, modify, or commit** any `.conf`, `.ovpn`, `config/`, or `.env` files containing user WireGuard keys or credentials.
2. **NEVER hardcode** WireGuard private keys, peer public keys, endpoints, or internal UB credentials into source code or tests. Test configs must use dummy/placeholder values only.
3. **NEVER mutate** the user's original `.conf` file; inject `[Socks5]` configuration strictly in memory (or ephemeral `0600` temp files removed immediately after parsing if required by parser APIs).
4. Always verify `.gitignore` blocks `*.conf`, `*.ovpn`, `*.exe`, `config/`, `.env`, and `dist/` before staging commits.

---

## Build & Verification Commands (Pure Go, `CGO_ENABLED=0`)

```powershell
# Static analysis & unit tests
$env:CGO_ENABLED = "0"
go vet ./...
go test -v ./...

# Production Windows GUI binary (no console window, stripped symbols)
$env:CGO_ENABLED = "0"
$env:GOOS = "windows"
$env:GOARCH = "amd64"
go build -ldflags="-H windowsgui -s -w" -o ub-stealth-proxy.exe ./cmd/launcher
```

---

## Extending to macOS & Linux

Platform-specific functionality is isolated behind build tags in `internal/config/picker_*.go` and `internal/proxy/hook_*.go`:

1. **macOS (`*_darwin.go`):**
   - **Proxy hook:** Use `networksetup -setautoproxyurl "<Service>" "<pacURL>"` and `networksetup -setautoproxystate "<Service>" on/off` (or `scutil` / SystemConfiguration) across active network services (`Wi-Fi`, `Ethernet`).
   - **File picker:** Use `osascript -e 'POSIX path of (choose file of type {"conf"})'` or Cocoa/AppKit if CGO is acceptable on macOS.
   - **Tray:** `github.com/getlantern/systray` requires `CGO_ENABLED=1` on macOS (`NSStatusBar`).
2. **Linux (`*_linux.go`):**
   - **Proxy hook:** Configure GNOME (`gsettings set org.gnome.system.proxy mode 'auto'` & `autoconfig-url`), KDE (`kwriteconfig5`/`kwriteconfig6`), and/or print `ALL_PROXY`/`HTTPS_PROXY` export hints for CLI tools.
   - **File picker:** Invoke `zenity --file-selection`, `kdialog --getopenfilename`, or XDG Desktop Portal via D-Bus.
   - **Tray:** `github.com/getlantern/systray` uses AppIndicator/StatusNotifierItem (`CGO_ENABLED=1` or pure-Go D-Bus SNI fork).
