#!/bin/sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PACKAGES=$ROOT/bin/24.10.5

for package in "$PACKAGES"/*.ipk; do
  echo "### $(basename "$package")"
  tar -tzf "$package"
  tar -xzOf "$package" ./control.tar.gz | tar -xzO ./control
done

TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
cd "$TEMP"
tar -xzOf "$PACKAGES/wdtt-client_0.3.251-r22_aarch64_cortex-a53.ipk" ./data.tar.gz | tar -xz
file ./usr/sbin/wdtt-client
readelf -h ./usr/sbin/wdtt-client | grep -E 'Class:|Machine:'
