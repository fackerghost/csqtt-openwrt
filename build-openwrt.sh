#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/codex-openwrt-sdk}
VERSION=25.12.5
SDK=openwrt-sdk-25.12.5-mediatek-filogic_gcc-14.3.0_musl.Linux-x86_64
FLAVOR=${FLAVOR:-huasifei}

case "$FLAVOR" in
  huasifei|generic) ;;
  *) echo "Unknown FLAVOR: $FLAVOR" >&2; exit 1 ;;
esac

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
rm -rf feeds/luci package/wdtt-client package/luci-app-wdtt package/luci-app-modem-recovery
git clone --quiet --depth 1 --branch openwrt-25.12 https://github.com/openwrt/luci.git feeds/luci
./scripts/feeds update luci
./scripts/feeds install luci-base
cp -a "$ROOT/package/wdtt-client" package/
cp -a "$ROOT/package/luci-app-wdtt" package/
if [ "$FLAVOR" = huasifei ]; then
  cp -a "$ROOT/package/luci-app-modem-recovery" package/
fi
if [ "$FLAVOR" = generic ]; then
  cp "$ROOT/variants/generic/wdtt-client.Makefile" package/wdtt-client/Makefile
  cp "$ROOT/variants/generic/wdtt-client.config" package/wdtt-client/files/wdtt-client.config
  cp "$ROOT/variants/generic/luci-app-wdtt.Makefile" package/luci-app-wdtt/Makefile
  cp "$ROOT/variants/generic/settings.js" package/luci-app-wdtt/htdocs/luci-static/resources/view/wdtt/settings.js
  cp "$ROOT/variants/generic/luci-app-wdtt.json" package/luci-app-wdtt/root/usr/share/luci/menu.d/luci-app-wdtt.json
fi
rm -f tmp/.packageinfo tmp/.packagedeps tmp/.packageauxvars tmp/.packageusergroup tmp/.config-package.in tmp/info/.files-packageinfo*
make defconfig
make -C package/wdtt-client compile TOPDIR="$PWD" V=s
make -C package/luci-app-wdtt compile TOPDIR="$PWD" V=s
if [ "$FLAVOR" = huasifei ]; then
  make -C package/luci-app-modem-recovery compile TOPDIR="$PWD" V=s
fi
OUT="$ROOT/bin/$VERSION/$FLAVOR"
mkdir -p "$OUT"
find bin/packages -type f \( -name 'wdtt-client-*.apk' -o -name 'luci-app-wdtt-*.apk' \) -exec cp -f {} "$OUT/" \;
if [ "$FLAVOR" = huasifei ]; then
  find bin/packages -type f -name 'luci-app-modem-recovery-*.apk' -exec cp -f {} "$OUT/" \;
  test "$(find "$OUT" -maxdepth 1 -name 'luci-app-modem-recovery-*.apk' | wc -l)" -ge 1
fi
test "$(find "$OUT" -maxdepth 1 -name 'wdtt-client-*.apk' | wc -l)" -ge 1
test "$(find "$OUT" -maxdepth 1 -name 'luci-app-wdtt-*.apk' | wc -l)" -ge 1
cd "$OUT"
sha256sum *.apk > SHA256SUMS
