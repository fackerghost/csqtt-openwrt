#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/codex-openwrt-sdk}
VERSION=25.12.4
SDK=openwrt-sdk-25.12.4-mediatek-filogic_gcc-14.3.0_musl.Linux-x86_64

"$ROOT/build-client.sh"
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
rm -rf feeds/luci package/wdtt-client package/luci-app-wdtt
git clone --quiet --depth 1 --branch openwrt-25.12 https://github.com/openwrt/luci.git feeds/luci
./scripts/feeds update luci
./scripts/feeds install luci-base
cp -a "$ROOT/package/wdtt-client" package/
cp -a "$ROOT/package/luci-app-wdtt" package/
rm -f tmp/.packageinfo tmp/.packagedeps tmp/.packageauxvars tmp/.packageusergroup tmp/.config-package.in tmp/info/.files-packageinfo*
make defconfig
make package/wdtt-client/compile V=s -j2
make -C package/luci-app-wdtt compile TOPDIR="$PWD" V=s
mkdir -p "$ROOT/bin/$VERSION"
find bin/packages -type f \( -name 'wdtt-client-*.apk' -o -name 'luci-app-wdtt-*.apk' \) -exec cp -f {} "$ROOT/bin/$VERSION/" \;
test "$(find "$ROOT/bin/$VERSION" -maxdepth 1 -name 'wdtt-client-*.apk' | wc -l)" -ge 1
test "$(find "$ROOT/bin/$VERSION" -maxdepth 1 -name 'luci-app-wdtt-*.apk' | wc -l)" -ge 1
cd "$ROOT/bin"
sha256sum "$VERSION"/*.apk > SHA256SUMS
