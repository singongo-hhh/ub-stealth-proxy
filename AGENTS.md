# AGENTS.md — `ub-stealth-proxy`

## Overview & Architecture

`ub-stealth-proxy` is a Windows-first, Pure Go (`CGO_ENABLED=0`) stealth WireGuard userspace proxy designed for Universitas Brawijaya (`*.ub.ac.id`) resources without requiring Administrator privileges, virtual network adapters (Wintun/TAP), or a Windows VPN tray icon.

### Module Structure

- `cmd/launcher/` — Application entrypoint (`main.go`): resolves `.conf`, initializes userspace WireGuard tunnel, launches local PAC HTTP server, hooks Windows Internet Settings (`AutoConfigURL`), registers signal/console close handlers, and runs the system tray UI.
- `cmd/android-daemon/` — Android userspace WireGuard HTTP proxy entrypoint split by build tags:
  - `jni_android.go` (`//go:build android`): CGO JNI shared-library entrypoint compiled with `-buildmode=c-shared` into `libwireproxy.so`, running the `internal/tunnel` HTTP proxy directly in-process via `System.loadLibrary("wireproxy")` to comply with Android 10–15+ SELinux `execve` restrictions and Android 15 16 KB page alignment.
  - `main.go` (`//go:build !android`): Standalone CLI daemon accepting `-config` and `-listen` (`127.0.0.1:18081`), starting `internal/tunnel` HTTP proxy, printing `READY` to stdout when ready, and cleaning up on `SIGINT`/`SIGTERM`.
- `android/` — Native Android Kotlin + Jetpack Compose Material 3 + WebView browser app (`compileSdk = 35`, `minSdk = 24`, no `BIND_VPN_SERVICE`). `TunnelManager.kt` pre-resolves `Endpoint` hostnames via Android `InetAddress` (since Android lacks `/etc/resolv.conf` for Go's resolver) and controls the native `libwireproxy.so` tunnel over JNI instead of spawning a subprocess. `MainActivity.kt` scopes WebView traffic via `androidx.webkit` `ProxyController` (`127.0.0.1:18081`) and hosts the Compose UI under `ui/`:
  - `ui/theme/` — Material 3 color palette, typography, and theme definitions.
  - `OnboardingScreen.kt` — Interactive 3-slide onboarding tutorial with Skip action.
  - `ConfigSetupScreen.kt` — WireGuard `.conf` file import and in-app `vpn.ub.ac.id` direct download mode.
  - `BrowserScreen.kt` — Integrated WebView browser with live connection status pill, omnibox, quick chips (`Brone`, `SIAM`, `Gapura`, `Jurnal UB`), and custom native error screen.
- `internal/config/` — Per-user WireGuard `.conf` discovery, validation, in-memory `[Socks5]` and `[http]` injection, `%APPDATA%\ub-stealth-proxy\active.conf` persistence, and native Windows `comdlg32.dll` (`GetOpenFileNameW`) file picker (`picker_windows.go`, `picker_other.go`).
- `internal/tunnel/` — Userspace WireGuard engine wrapping `github.com/windtf/wireproxy` (formerly `github.com/whyvl/wireproxy`) to expose local listeners entirely in memory without modifying the user's original `.conf` file:
  - `wireproxy.go` — Core tunnel manager exposing a local SOCKS5 listener (`127.0.0.1:10808`).
  - `http_proxy.go` — Local HTTP/CONNECT proxy listener (`127.0.0.1:18081`) used by Android `ProxyController`.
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

## Build & Verification Commands

### Windows & Go Tests (Pure Go, `CGO_ENABLED=0`)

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

### Android JNI Shared Libraries (`CGO_ENABLED=1`, Android NDK `c-shared`)

`libwireproxy.so` is compiled via CGO with Android NDK clang (`-tags android -buildmode=c-shared`) and `-Wl,-z,max-page-size=16384` for Android 15 16 KB page alignment:

```bash
NDK_ROOT="${ANDROID_NDK_LATEST_HOME:-$ANDROID_NDK_HOME}"
if [ -z "$NDK_ROOT" ] && [ -d "$ANDROID_HOME/ndk" ]; then
  NDK_ROOT="$ANDROID_HOME/ndk/$(ls -1 "$ANDROID_HOME/ndk" | sort -V | tail -n 1)"
fi
NDK_BIN="$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin"
mkdir -p android/app/src/main/jniLibs/arm64-v8a android/app/src/main/jniLibs/armeabi-v7a

CC="$NDK_BIN/aarch64-linux-android24-clang" \
CGO_ENABLED=1 GOOS=android GOARCH=arm64 \
CGO_LDFLAGS="-Wl,-z,max-page-size=16384" \
go build -tags android -buildmode=c-shared -ldflags="-s -w" \
  -o android/app/src/main/jniLibs/arm64-v8a/libwireproxy.so ./cmd/android-daemon

CC="$NDK_BIN/armv7a-linux-androideabi24-clang" \
CGO_ENABLED=1 GOOS=android GOARCH=arm GOARM=7 \
CGO_LDFLAGS="-Wl,-z,max-page-size=16384" \
go build -tags android -buildmode=c-shared -ldflags="-s -w" \
  -o android/app/src/main/jniLibs/armeabi-v7a/libwireproxy.so ./cmd/android-daemon

rm -f android/app/src/main/jniLibs/*/*.h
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

---

## Git Commit Convention

Every commit in this repository MUST include the following trailer on the very bottom line (separated by one blank line):

```text
Co-authored-by: gemini-code-assist[bot] <176961590+gemini-code-assist[bot]@users.noreply.github.com>
```
