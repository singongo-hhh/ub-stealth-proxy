//go:build !windows

package proxy

import "errors"

// EnablePAC is only implemented on Windows in this build.
func EnablePAC(_ string) error {
	return errors.New("Windows registry proxy hook is only supported on Windows")
}

// DisablePAC is a no-op on non-Windows platforms in this build.
func DisablePAC() error {
	return nil
}

// RegisterConsoleCloseHandler is a no-op on non-Windows platforms.
func RegisterConsoleCloseHandler(_ func()) {}
