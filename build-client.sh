#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/codex-wdtt-client}
GO=${GO:-$HOME/codex-openwrt-core/go/bin/go}
[ -x "$GO" ] || GO=$(command -v go 2>/dev/null || true)
SOURCE_COMMIT=e403980e2632052f331af7ed0b340506374c1f3b
VERSION=0.3.251

[ -n "$GO" ] && [ -x "$GO" ] || { echo "Go toolchain not found" >&2; exit 1; }
rm -rf "$WORKDIR/source"
mkdir -p "$WORKDIR"
git clone --quiet https://github.com/ildarmaga/pwdtt-client.git "$WORKDIR/source"
git -C "$WORKDIR/source" checkout --quiet "$SOURCE_COMMIT"
git -C "$WORKDIR/source" apply "$ROOT/patches/0001-process-resolver.patch"
mkdir -p "$WORKDIR/source/client/cmd/wdtt-headless"
cp "$ROOT/headless/main.go" "$WORKDIR/source/client/cmd/wdtt-headless/main.go"
cd "$WORKDIR/source/client"
"$GO" test ./core
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 "$GO" build -trimpath \
  -ldflags="-s -w -X main.version=$VERSION" \
  -o "$ROOT/package/wdtt-client/files/wdtt-client" ./cmd/wdtt-headless
file "$ROOT/package/wdtt-client/files/wdtt-client"
sha256sum "$ROOT/package/wdtt-client/files/wdtt-client"
