#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
FLAVOR=generic exec "$ROOT/build-openwrt.sh"
