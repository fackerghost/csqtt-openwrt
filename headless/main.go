package main

import (
	"context"
	"encoding/json"
	"flag"
	"fmt"
	"log"
	"net"
	"os"
	"os/signal"
	"path/filepath"
	"strings"
	"syscall"
	"time"

	"wg-turn-client/core"
)

var version = "dev"

func writeFile(path, value string, mode os.FileMode) {
	_ = os.MkdirAll(filepath.Dir(path), 0755)
	_ = os.WriteFile(path, []byte(value), mode)
}

func main() {
	var peer, password, passwordFile, hashes, listen, turnHost, turnPort, deviceID, captchaMode, obfsMode, runDir, dnsServer string
	var workers, mtu int
	flag.StringVar(&peer, "peer", "", "WDTT server host:DTLS-port")
	flag.StringVar(&password, "password", "", "WDTT password")
	flag.StringVar(&passwordFile, "password-file", "", "read WDTT password from file")
	flag.StringVar(&hashes, "vk", "", "comma-separated VK call hashes")
	flag.StringVar(&listen, "listen", "127.0.0.1:9000", "local UDP endpoint")
	flag.StringVar(&turnHost, "turn", "", "optional TURN host override")
	flag.StringVar(&turnPort, "port", "", "optional TURN port override")
	flag.StringVar(&deviceID, "device-id", "openwrt", "stable WDTT device id")
	flag.StringVar(&captchaMode, "captcha-mode", "auto", "auto, rjs or wv")
	flag.StringVar(&obfsMode, "obfs", "audio", "audio or video")
	flag.StringVar(&runDir, "run-dir", "/var/run/wdtt-client", "runtime directory")
	flag.StringVar(&dnsServer, "dns", "", "process-only DNS server")
	flag.IntVar(&workers, "n", 9, "TURN workers")
	flag.IntVar(&mtu, "mtu", 1380, "WireGuard MTU")
	flag.Parse()

	if password == "" && passwordFile != "" {
		if b, err := os.ReadFile(passwordFile); err == nil { password = strings.TrimSpace(string(b)) }
	}
	if peer == "" || password == "" || strings.TrimSpace(hashes) == "" {
		log.Fatal("-peer, -password and -vk are required")
	}
	if dnsServer != "" {
		if net.ParseIP(dnsServer) != nil { dnsServer = net.JoinHostPort(dnsServer, "53") }
		net.DefaultResolver = &net.Resolver{PreferGo: true, Dial: func(ctx context.Context, _, _ string) (net.Conn, error) {
			return (&net.Dialer{}).DialContext(ctx, "udp", dnsServer)
		}}
	}
	log.SetFlags(0)
	log.Printf("WDTT OpenWrt client %s", version)
	statePath := filepath.Join(runDir, "state")
	setState := func(s string) { writeFile(statePath, s+"\n", 0644); log.Printf("STATE %s", s) }
	setState("connecting")

	c := core.New(core.Config{
		PeerAddr: peer, Password: password,
		Hashes: strings.FieldsFunc(hashes, func(r rune) bool { return r == ',' || r == ' ' || r == '\n' }),
		Listen: listen, TurnHost: turnHost, TurnPort: turnPort, DeviceID: deviceID,
		Workers: workers, CaptchaMode: captchaMode, MTU: mtu, ObfsMode: obfsMode,
	})
	events, err := c.Start()
	if err != nil { setState("error"); log.Fatal(err) }

	sig := make(chan os.Signal, 1)
	signal.Notify(sig, syscall.SIGINT, syscall.SIGTERM)
	go func() { <-sig; c.Stop() }()

	stopTokens := make(chan struct{})
	go func() {
		t := time.NewTicker(time.Second)
		defer t.Stop()
		for {
			select {
			case <-stopTokens: return
			case <-t.C:
				p := filepath.Join(runDir, "captcha.token")
				b, err := os.ReadFile(p)
				if err == nil && strings.TrimSpace(string(b)) != "" {
					_ = os.Remove(p)
					c.SolveCaptcha(strings.TrimSpace(string(b)))
					setState("captcha_passed")
				}
			}
		}
	}()

	for ev := range events {
		switch ev.Type {
		case core.EventState:
			if ev.Status != "" { setState(ev.Status) }
		case core.EventLog:
			log.Printf("[%s] %s", ev.Level, ev.Message)
			low := strings.ToLower(ev.Message)
			if strings.Contains(low, "капча") || strings.Contains(low, "captcha") {
				if strings.Contains(low, "решил") || strings.Contains(low, "succeeded") { setState("captcha_passed") } else { setState("captcha_requested") }
			}
		case core.EventError:
			setState("error"); log.Printf("[ERROR] %s", ev.Message)
		case core.EventStats:
			b, _ := json.Marshal(map[string]any{"rx": ev.RxBytes, "tx": ev.TxBytes, "workers": ev.Workers, "turn_rtt_ms": ev.TurnRTTMs, "dtls_ms": ev.DTLSHSMs})
			writeFile(filepath.Join(runDir, "stats.json"), string(b)+"\n", 0644)
		case core.EventEvent:
			switch ev.Name {
			case "wg_config":
				writeFile(filepath.Join(runDir, "wg.conf"), ev.Data, 0600)
				setState("wg_config_ready")
			case "captcha_required":
				parts := strings.SplitN(ev.Data, "|", 3)
				data := map[string]string{"raw": ev.Data}
				if len(parts) > 0 { data["mode"] = parts[0] }
				if len(parts) > 1 { data["url"] = parts[1] }
				if len(parts) > 2 { data["session_token"] = parts[2] }
				b, _ := json.Marshal(data)
				writeFile(filepath.Join(runDir, "captcha.json"), string(b)+"\n", 0600)
				setState("captcha_requested")
			}
		}
	}
	close(stopTokens)
	setState("stopped")
	fmt.Println("WDTT core stopped")
}
