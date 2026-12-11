//go:build windows

package proxy

import (
	"errors"
	"fmt"

	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
)

const (
	internetSettingsKeyPath      = `Software\Microsoft\Windows\CurrentVersion\Internet Settings`
	autoConfigURLValueName       = "AutoConfigURL"
	internetOptionRefresh        = 37
	internetOptionSettingsChange = 39
)

var (
	modWininet               = windows.NewLazySystemDLL("wininet.dll")
	procInternetSetOptionW   = modWininet.NewProc("InternetSetOptionW")
	modKernel32              = windows.NewLazySystemDLL("kernel32.dll")
	procSetConsoleCtrlHandlr = modKernel32.NewProc("SetConsoleCtrlHandler")
)

// EnablePAC writes AutoConfigURL under HKCU Internet Settings and notifies WinINet
// so Chromium-based browsers and system-proxy clients immediately apply the PAC URL.
func EnablePAC(pacURL string) error {
	key, _, err := registry.CreateKey(registry.CURRENT_USER, internetSettingsKeyPath, registry.SET_VALUE)
	if err != nil {
		return fmt.Errorf("gagal membuka registry Internet Settings: %w", err)
	}
	defer key.Close()

	if err := key.SetStringValue(autoConfigURLValueName, pacURL); err != nil {
		return fmt.Errorf("gagal menulis AutoConfigURL ke registry: %w", err)
	}

	return notifyProxyChange()
}

// DisablePAC removes AutoConfigURL from HKCU Internet Settings and refreshes WinINet
// so the user's normal internet connection is restored cleanly.
func DisablePAC() error {
	key, err := registry.OpenKey(registry.CURRENT_USER, internetSettingsKeyPath, registry.SET_VALUE)
	if err != nil {
		if errors.Is(err, registry.ErrNotExist) {
			return nil
		}
		return fmt.Errorf("gagal membuka registry Internet Settings untuk cleanup: %w", err)
	}
	defer key.Close()

	if err := key.DeleteValue(autoConfigURLValueName); err != nil && !errors.Is(err, registry.ErrNotExist) {
		return fmt.Errorf("gagal menghapus AutoConfigURL dari registry: %w", err)
	}

	return notifyProxyChange()
}

func notifyProxyChange() error {
	if r1, _, err := procInternetSetOptionW.Call(0, internetOptionSettingsChange, 0, 0); r1 == 0 {
		return fmt.Errorf("InternetSetOptionW(SETTINGS_CHANGED) gagal: %w", err)
	}
	if r1, _, err := procInternetSetOptionW.Call(0, internetOptionRefresh, 0, 0); r1 == 0 {
		return fmt.Errorf("InternetSetOptionW(REFRESH) gagal: %w", err)
	}
	return nil
}

// RegisterConsoleCloseHandler registers a Windows console control handler for
// close, logoff, and shutdown events so AutoConfigURL is always cleaned up.
func RegisterConsoleCloseHandler(cleanup func()) {
	if cleanup == nil {
		return
	}
	cb := windows.NewCallback(func(ctrlType uint32) uintptr {
		cleanup()
		return 0
	})
	_, _, _ = procSetConsoleCtrlHandlr.Call(cb, 1)
}
