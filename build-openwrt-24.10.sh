#!/bin/sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/codex-openwrt-sdk-24.10}
VERSION=24.10.5
SDK=openwrt-sdk-24.10.5-mediatek-filogic_gcc-13.3.0_musl.Linux-x86_64
SDK_SHA256=0fa98c542ee07f1423ebcdce19aed464bc7f8008ef2cbe83cb723ec694ed8c56
URL=https://downloads.openwrt.org/releases/$VERSION/targets/mediatek/filogic/$SDK.tar.zst

mkdir -p "$WORKDIR"
cd "$WORKDIR"

if [ ! -d "$SDK" ]; then
  if [ ! -f "$SDK.tar.zst" ]; then
    curl -L --fail --retry 3 -o "$SDK.tar.zst" "$URL"
  fi
  printf '%s  %s\n' "$SDK_SHA256" "$SDK.tar.zst" | sha256sum -c -
  python3 -m pip install --user -q zstandard
  python3 - "$SDK.tar.zst" <<'PY' | tar -xf -
import sys, zstandard
with open(sys.argv[1], 'rb') as source:
    zstandard.ZstdDecompressor().copy_stream(source, sys.stdout.buffer)
PY
fi

SDKROOT=$WORKDIR/$SDK
cd "$SDKROOT"
rm -rf package/wdtt-client package/luci-app-wdtt package/luci-app-modem-recovery
cp -a "$ROOT/package/wdtt-client" package/
cp -a "$ROOT/package/luci-app-wdtt" package/
cp -a "$ROOT/package/luci-app-modem-recovery" package/

# A freshly extracted SDK has no .config and otherwise opens interactive
# menuconfig. Generate the target defaults so the build stays unattended.
make defconfig

rm -rf \
  build_dir/target-aarch64_cortex-a53_musl/wdtt-client-0.3.251 \
  build_dir/target-aarch64_cortex-a53_musl/luci-app-wdtt-1.0 \
  build_dir/target-aarch64_cortex-a53_musl/luci-app-modem-recovery-1.0

make \
  package/wdtt-client/compile \
  package/luci-app-wdtt/compile \
  package/luci-app-modem-recovery/compile \
  V=s

OUT=$ROOT/bin/$VERSION
mkdir -p "$OUT"
find bin/packages -type f \( \
  -name 'wdtt-client_0.3.251-r23_*.ipk' -o \
  -name 'luci-app-wdtt_1.0-r22_*.ipk' -o \
  -name 'luci-app-modem-recovery_1.0-r14_*.ipk' \
\) -exec cp -f {} "$OUT/" \;

find "$OUT" -maxdepth 1 -name 'wdtt-client_0.3.251-r23_*.ipk' | grep -q .
find "$OUT" -maxdepth 1 -name 'luci-app-wdtt_1.0-r22_*.ipk' | grep -q .
find "$OUT" -maxdepth 1 -name 'luci-app-modem-recovery_1.0-r14_*.ipk' | grep -q .

cd "$ROOT/bin"
sha256sum "$VERSION"/*.ipk > "SHA256SUMS-$VERSION"
