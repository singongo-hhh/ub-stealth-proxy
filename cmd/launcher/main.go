package main

import (
	"context"
	"errors"
	"os"
	"os/signal"
	"path/filepath"
	"sync"
	"syscall"
	"time"

	"github.com/singongo-hhh/ub-stealth-proxy/internal/config"
	"github.com/singongo-hhh/ub-stealth-proxy/internal/pac"
	"github.com/singongo-hhh/ub-stealth-proxy/internal/proxy"
	"github.com/singongo-hhh/ub-stealth-proxy/internal/tray"
	"github.com/singongo-hhh/ub-stealth-proxy/internal/tunnel"
)

func main() {
	workDir, _ := os.Getwd()
	appDataDir, err := os.UserConfigDir()
	if err != nil {
		os.Exit(1)
	}

	confPath, err := config.ResolveConfig(os.Args[1:], workDir, appDataDir, config.PickConfigFile)
	if err != nil {
		if errors.Is(err, config.ErrFilePickerCancelled) {
			os.Exit(0)
		}
		os.Exit(1)
	}

	tun := tunnel.NewManager(config.DefaultSocks5BindAddr)
	if err := tun.Start(confPath); err != nil {
		os.Exit(1)
	}

	pacSrv, err := pac.Start(pac.DefaultListenAddr, tun.SocksAddr())
	if err != nil {
		tun.Stop()
		os.Exit(1)
	}

	if err := proxy.EnablePAC(pacSrv.URL()); err != nil {
		ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
		_ = pacSrv.Shutdown(ctx)
		cancel()
		tun.Stop()
		os.Exit(1)
	}

	var cleanupOnce sync.Once
	cleanup := func() {
		cleanupOnce.Do(func() {
			_ = proxy.DisablePAC()
			ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
			_ = pacSrv.Shutdown(ctx)
			cancel()
			tun.Stop()
		})
	}
	defer cleanup()

	proxy.RegisterConsoleCloseHandler(func() {
		cleanup()
		tray.Quit()
	})

	sigCh := make(chan os.Signal, 2)
	signal.Notify(sigCh, os.Interrupt, syscall.SIGTERM)
	go func() {
		<-sigCh
		cleanup()
		tray.Quit()
	}()

	onChangeConfig := func() (string, error) {
		picked, pickErr := config.PickConfigFile()
		if pickErr != nil {
			if errors.Is(pickErr, config.ErrFilePickerCancelled) {
				return "", nil
			}
			return "", pickErr
		}
		savedPath, saveErr := config.SaveActiveConfig(picked, appDataDir)
		if saveErr != nil {
			return "", saveErr
		}
		if reloadErr := tun.Reload(savedPath); reloadErr != nil {
			return "", reloadErr
		}
		return filepath.Base(picked), nil
	}

	tray.Run(filepath.Base(confPath), onChangeConfig, cleanup)
}
