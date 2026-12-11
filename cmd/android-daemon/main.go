//go:build !android

package main

import (
	"flag"
	"fmt"
	"os"
	"os/signal"
	"syscall"

	"github.com/singongo-hhh/ub-stealth-proxy/internal/config"
	"github.com/singongo-hhh/ub-stealth-proxy/internal/tunnel"
)

func main() {
	confPath := flag.String("config", "", "Path to WireGuard .conf file")
	listenAddr := flag.String("listen", config.DefaultHTTPBindAddr, "Local HTTP proxy listen address")
	flag.Parse()

	if *confPath == "" {
		fmt.Fprintln(os.Stderr, "error: flag -config wajib diisi")
		os.Exit(1)
	}

	tun := tunnel.NewManager("")
	if err := tun.StartHTTP(*confPath, *listenAddr); err != nil {
		fmt.Fprintf(os.Stderr, "error: %v\n", err)
		os.Exit(1)
	}

	fmt.Println("READY")

	sigCh := make(chan os.Signal, 2)
	signal.Notify(sigCh, os.Interrupt, syscall.SIGTERM)
	<-sigCh

	tun.Stop()
}
