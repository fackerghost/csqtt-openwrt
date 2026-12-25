#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/codex-openwrt-sdk}
VERSION=25.12.5
SDK=openwrt-sdk-25.12.5-mediatek-filogic_gcc-14.3.0_musl.Linux-x86_64
BINARY="$ROOT/package/csqtt-client/files/csqtt-client"
BINARY_SHA256=6f302155c9e1a2e66d0d5a3ab79a5e9f54f6628a63451287e15f720f0af190a7

printf '%s  %s\n' "$BINARY_SHA256" "$BINARY" | sha256sum -c -

python3 -m pip install --user -q zstandard
mkdir -p "$WORKDIR"; cd "$WORKDIR"
if [ ! -d "$SDK" ]; then
  curl -L --fail --retry 3 -o "$SDK.tar.zst" \
    "https://downloads.openwrt.org/releases/$VERSION/targets/mediatek/filogic/$SDK.tar.zst"
  python3 - "$SDK.tar.zst" <<'PY' | tar -xf -
import sys, zstandard
with open(sys.argv[1], 'rb') as f:
    zstandard.ZstdDecompressor().copy_stream(f, sys.stdout.buffer)
PY
fi

cd "$WORKDIR/$SDK"
rm -rf feeds/luci package/csqtt-client package/luci-app-csqtt package/luci-app-modem-recovery
git clone --quiet --depth 1 --branch openwrt-25.12 https://github.com/openwrt/luci.git feeds/luci
./scripts/feeds update luci
./scripts/feeds install luci-base
cp -a "$ROOT/package/csqtt-client" package/
cp -a "$ROOT/package/luci-app-csqtt" package/
cp -a "$ROOT/package/luci-app-modem-recovery" package/

rm -f tmp/.packageinfo tmp/.packagedeps tmp/.packageauxvars tmp/.packageusergroup tmp/.config-package.in tmp/info/.files-packageinfo*
make defconfig
make -C package/csqtt-client compile TOPDIR="$PWD" V=s
make -C package/luci-app-csqtt compile TOPDIR="$PWD" V=s
make -C package/luci-app-modem-recovery compile TOPDIR="$PWD" V=s

OUT="$ROOT/bin/$VERSION/csqtt"
mkdir -p "$OUT"
find bin/packages -type f \( \
  -name 'csqtt-client-*.apk' -o \
  -name 'luci-app-csqtt-*.apk' -o \
  -name 'luci-app-modem-recovery-*.apk' \
\) -exec cp -f {} "$OUT/" \;
test "$(find "$OUT" -maxdepth 1 -name 'csqtt-client-*.apk' | wc -l)" -ge 1
test "$(find "$OUT" -maxdepth 1 -name 'luci-app-csqtt-*.apk' | wc -l)" -ge 1
test "$(find "$OUT" -maxdepth 1 -name 'luci-app-modem-recovery-*.apk' | wc -l)" -ge 1
cd "$OUT"
sha256sum *.apk > SHA256SUMS
