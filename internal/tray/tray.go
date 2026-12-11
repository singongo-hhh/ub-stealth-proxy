package tray

import (
	"fmt"

	"github.com/getlantern/systray"
)

// Run starts the system tray loop and blocks until Quit is triggered.
// onChangeConfig is called when the user clicks "Ganti File .conf" and should
// return the new config display name (empty string if cancelled).
func Run(initialConfigName string, onChangeConfig func() (string, error), onCleanup func()) {
	systray.Run(func() {
		systray.SetIcon(IconBytes())
		systray.SetTitle("UB Stealth Proxy")
		systray.SetTooltip("UB Stealth Proxy — Aktif (*.ub.ac.id)")

		mStatus := systray.AddMenuItem(formatStatusTitle(initialConfigName), "Status koneksi proxy UB")
		mStatus.Disable()

		systray.AddSeparator()
		mChange := systray.AddMenuItem("Ganti File .conf", "Pilih file konfigurasi WireGuard lain")
		mQuit := systray.AddMenuItem("Keluar", "Matikan tunnel dan kembalikan koneksi normal")

		go func() {
			for {
				select {
				case <-mChange.ClickedCh:
					if onChangeConfig == nil {
						continue
					}
					newName, err := onChangeConfig()
					if err != nil {
						mStatus.SetTitle("Status: Gagal ganti config")
						systray.SetTooltip(fmt.Sprintf("UB Stealth Proxy — Error: %v", err))
						continue
					}
					if newName != "" {
						mStatus.SetTitle(formatStatusTitle(newName))
						systray.SetTooltip("UB Stealth Proxy — Aktif (*.ub.ac.id)")
					}
				case <-mQuit.ClickedCh:
					systray.Quit()
					return
				}
			}
		}()
	}, func() {
		if onCleanup != nil {
			onCleanup()
		}
	})
}

// Quit signals the system tray event loop to exit cleanly.
func Quit() {
	systray.Quit()
}

func formatStatusTitle(confName string) string {
	if confName == "" {
		return "Status: Aktif (*.ub.ac.id)"
	}
	return fmt.Sprintf("Status: Aktif (%s)", confName)
}
