package config

import (
	"errors"
	"fmt"
	"strings"
)

const (
	DefaultSocks5BindAddr = "127.0.0.1:10808"
	DefaultHTTPBindAddr   = "127.0.0.1:18081"
)

var (
	ErrEmptyConfig       = errors.New("konfigurasi WireGuard kosong")
	ErrMissingInterface  = errors.New("section [Interface] tidak ditemukan")
	ErrMissingPrivateKey = errors.New("PrivateKey pada [Interface] tidak ditemukan")
	ErrMissingPeer       = errors.New("section [Peer] tidak ditemukan")
	ErrMissingPublicKey  = errors.New("PublicKey pada [Peer] tidak ditemukan")
	ErrMissingEndpoint   = errors.New("Endpoint pada [Peer] tidak ditemukan")
)

// ValidateWireGuardConfig verifies that raw contains a valid WireGuard configuration
// with [Interface] (PrivateKey) and at least one [Peer] (PublicKey, Endpoint).
func ValidateWireGuardConfig(raw []byte) error {
	text := strings.TrimSpace(string(raw))
	if text == "" {
		return ErrEmptyConfig
	}

	var (
		section          string
		hasInterface     bool
		hasPrivateKey    bool
		hasPeer          bool
		peerHasPublicKey bool
		peerHasEndpoint  bool
	)

	lines := strings.Split(strings.ReplaceAll(text, "\r\n", "\n"), "\n")
	for _, line := range lines {
		trimmed := strings.TrimSpace(line)
		if trimmed == "" || strings.HasPrefix(trimmed, "#") || strings.HasPrefix(trimmed, ";") {
			continue
		}

		if strings.HasPrefix(trimmed, "[") && strings.HasSuffix(trimmed, "]") {
			section = strings.ToLower(strings.TrimSpace(trimmed[1 : len(trimmed)-1]))
			switch section {
			case "interface":
				hasInterface = true
			case "peer":
				hasPeer = true
			}
			continue
		}

		parts := strings.SplitN(trimmed, "=", 2)
		if len(parts) != 2 {
			continue
		}
		key := strings.ToLower(strings.TrimSpace(parts[0]))
		val := strings.TrimSpace(parts[1])
		if val == "" {
			continue
		}

		switch section {
		case "interface":
			if key == "privatekey" {
				hasPrivateKey = true
			}
		case "peer":
			switch key {
			case "publickey":
				peerHasPublicKey = true
			case "endpoint":
				peerHasEndpoint = true
			}
		}
	}

	if !hasInterface {
		return ErrMissingInterface
	}
	if !hasPrivateKey {
		return ErrMissingPrivateKey
	}
	if !hasPeer {
		return ErrMissingPeer
	}
	if !peerHasPublicKey {
		return ErrMissingPublicKey
	}
	if !peerHasEndpoint {
		return ErrMissingEndpoint
	}
	return nil
}

// InjectSocks5Config validates the WireGuard config and returns an in-memory copy
// with any existing [Socks5] section replaced by a [Socks5] section binding bindAddr.
// The original .conf file on disk is never modified.
func InjectSocks5Config(raw []byte, bindAddr string) (string, error) {
	return injectBindSection(raw, "Socks5", bindAddr, DefaultSocks5BindAddr)
}

// InjectHTTPConfig validates the WireGuard config and returns an in-memory copy
// with any existing [http] section replaced by a [http] section binding bindAddr.
// The original .conf file on disk is never modified.
func InjectHTTPConfig(raw []byte, bindAddr string) (string, error) {
	return injectBindSection(raw, "http", bindAddr, DefaultHTTPBindAddr)
}

func injectBindSection(raw []byte, sectionHeader string, bindAddr string, defaultAddr string) (string, error) {
	if err := ValidateWireGuardConfig(raw); err != nil {
		return "", err
	}
	if strings.TrimSpace(bindAddr) == "" {
		bindAddr = defaultAddr
	}

	targetSection := strings.ToLower(sectionHeader)
	normalized := strings.ReplaceAll(string(raw), "\r\n", "\n")
	lines := strings.Split(normalized, "\n")
	filtered := make([]string, 0, len(lines)+4)

	inTarget := false
	for _, line := range lines {
		trimmed := strings.TrimSpace(line)
		if strings.HasPrefix(trimmed, "[") && strings.HasSuffix(trimmed, "]") {
			sec := strings.ToLower(strings.TrimSpace(trimmed[1 : len(trimmed)-1]))
			inTarget = sec == targetSection
			if inTarget {
				continue
			}
		}
		if inTarget {
			continue
		}
		filtered = append(filtered, line)
	}

	body := strings.TrimRight(strings.Join(filtered, "\n"), "\n")
	return fmt.Sprintf("%s\n\n[%s]\nBindAddress = %s\n", body, sectionHeader, bindAddr), nil
}
