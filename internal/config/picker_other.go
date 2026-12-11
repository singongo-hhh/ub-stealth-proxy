//go:build !windows

package config

import "errors"

// PickConfigFile is only supported on Windows in this build.
func PickConfigFile() (string, error) {
	return "", errors.New("native file picker is only implemented on Windows")
}
