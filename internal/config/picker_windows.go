//go:build windows

package config

import (
	"errors"
	"fmt"
	"unicode/utf16"
	"unsafe"

	"golang.org/x/sys/windows"
)

var (
	modComdlg32          = windows.NewLazySystemDLL("comdlg32.dll")
	procGetOpenFileNameW = modComdlg32.NewProc("GetOpenFileNameW")
)

const (
	ofnHideReadOnly  = 0x00000004
	ofnNoChangeDir   = 0x00000008
	ofnPathMustExist = 0x00000800
	ofnFileMustExist = 0x00001000
)

type openFileNameW struct {
	lStructSize       uint32
	hwndOwner         uintptr
	hInstance         uintptr
	lpstrFilter       *uint16
	lpstrCustomFilter *uint16
	nMaxCustFilter    uint32
	nFilterIndex      uint32
	lpstrFile         *uint16
	nMaxFile          uint32
	lpstrFileTitle    *uint16
	nMaxFileTitle     uint32
	lpstrInitialDir   *uint16
	lpstrTitle        *uint16
	flags             uint32
	nFileOffset       uint16
	nFileExtension    uint16
	lpstrDefExt       *uint16
	lCustData         uintptr
	lpfnHook          uintptr
	lpTemplateName    *uint16
	pvReserved        uintptr
	dwReserved        uint32
	flagsEx           uint32
}

// PickConfigFile opens a native Windows Open File Dialog (comdlg32.dll GetOpenFileNameW)
// so the user can select a WireGuard .conf file without CGO.
func PickConfigFile() (string, error) {
	fileBuf := make([]uint16, 4096)
	filter := utf16.Encode([]rune("WireGuard Config (*.conf)\x00*.conf\x00All Files (*.*)\x00*.*\x00\x00"))
	title, err := windows.UTF16PtrFromString("Pilih File Konfigurasi WireGuard (.conf) — vpn.ub.ac.id")
	if err != nil {
		return "", err
	}
	defExt, err := windows.UTF16PtrFromString("conf")
	if err != nil {
		return "", err
	}

	var ofn openFileNameW
	ofn.lStructSize = uint32(unsafe.Sizeof(ofn))
	ofn.lpstrFilter = &filter[0]
	ofn.nFilterIndex = 1
	ofn.lpstrFile = &fileBuf[0]
	ofn.nMaxFile = uint32(len(fileBuf))
	ofn.lpstrTitle = title
	ofn.lpstrDefExt = defExt
	ofn.flags = ofnPathMustExist | ofnFileMustExist | ofnNoChangeDir | ofnHideReadOnly

	ret, _, callErr := procGetOpenFileNameW.Call(uintptr(unsafe.Pointer(&ofn)))
	if ret == 0 {
		if callErr != nil && !errors.Is(callErr, windows.ERROR_SUCCESS) && !errors.Is(callErr, windows.Errno(0)) {
			return "", fmt.Errorf("dialog file gagal dibuka: %w", callErr)
		}
		return "", ErrFilePickerCancelled
	}

	return windows.UTF16ToString(fileBuf), nil
}
