package config

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"sort"
	"strings"
)

const (
	appDirName     = "ub-stealth-proxy"
	activeConfName = "active.conf"
)

// ErrFilePickerCancelled is returned when the user cancels the file selection dialog.
var ErrFilePickerCancelled = errors.New("pemilihan file .conf dibatalkan")

// ActiveConfigPath returns the persistent per-user config location (%APPDATA%\ub-stealth-proxy\active.conf).
func ActiveConfigPath() (string, error) {
	dir, err := os.UserConfigDir()
	if err != nil {
		return "", fmt.Errorf("gagal membaca direktori AppData: %w", err)
	}
	return ActiveConfigPathIn(dir), nil
}

// ActiveConfigPathIn returns the persistent config path inside appDataDir.
func ActiveConfigPathIn(appDataDir string) string {
	return filepath.Join(appDataDir, appDirName, activeConfName)
}

// SaveActiveConfig validates srcPath as a WireGuard config and copies it into
// appDataDir/ub-stealth-proxy/active.conf with 0600 permissions.
func SaveActiveConfig(srcPath string, appDataDir string) (string, error) {
	raw, err := os.ReadFile(srcPath)
	if err != nil {
		return "", fmt.Errorf("gagal membaca file config %q: %w", srcPath, err)
	}
	if err := ValidateWireGuardConfig(raw); err != nil {
		return "", fmt.Errorf("file config tidak valid: %w", err)
	}

	destPath := ActiveConfigPathIn(appDataDir)
	absSrc, errSrc := filepath.Abs(srcPath)
	absDest, errDest := filepath.Abs(destPath)
	if errSrc == nil && errDest == nil && strings.EqualFold(absSrc, absDest) {
		return destPath, nil
	}

	if err := os.MkdirAll(filepath.Dir(destPath), 0o700); err != nil {
		return "", fmt.Errorf("gagal membuat direktori config: %w", err)
	}
	if err := os.WriteFile(destPath, raw, 0o600); err != nil {
		return "", fmt.Errorf("gagal menyimpan active.conf: %w", err)
	}
	return destPath, nil
}

// ResolveConfig finds the WireGuard .conf file in priority order:
//  1. First CLI argument / drag-and-drop path (args[0])
//  2. First *.conf file inside <workDir>/config/
//  3. Saved <appDataDir>/ub-stealth-proxy/active.conf
//  4. Interactive picker(), whose selection is copied to active.conf
func ResolveConfig(args []string, workDir string, appDataDir string, picker func() (string, error)) (string, error) {
	if len(args) > 0 && strings.TrimSpace(args[0]) != "" {
		candidate := strings.TrimSpace(args[0])
		if info, err := os.Stat(candidate); err == nil && !info.IsDir() {
			return candidate, nil
		}
		return "", fmt.Errorf("file konfigurasi dari argumen tidak ditemukan: %s", candidate)
	}

	if workDir != "" {
		matches, err := filepath.Glob(filepath.Join(workDir, "config", "*.conf"))
		if err == nil && len(matches) > 0 {
			sort.Strings(matches)
			return matches[0], nil
		}
	}

	if appDataDir != "" {
		saved := ActiveConfigPathIn(appDataDir)
		if info, err := os.Stat(saved); err == nil && !info.IsDir() {
			return saved, nil
		}
	}

	if picker == nil {
		return "", ErrFilePickerCancelled
	}

	picked, err := picker()
	if err != nil {
		return "", err
	}
	return SaveActiveConfig(picked, appDataDir)
}
