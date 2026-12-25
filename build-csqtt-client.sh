#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/csqtt-client-build}
REF=${AQ_REF:-cdea5ccda317a5c2398b89b135cd47719ecca81d}
CROSS=${CROSS:-$WORKDIR/aarch64-linux-musl-cross}

mkdir -p "$WORKDIR"
if [ ! -x "$CROSS/bin/aarch64-linux-musl-gcc" ]; then
  curl -fsSL --retry 3 https://musl.cc/aarch64-linux-musl-cross.tgz -o "$WORKDIR/musl.tgz"
  tar -xzf "$WORKDIR/musl.tgz" -C "$WORKDIR"
fi

if [ ! -d "$WORKDIR/src/.git" ]; then
  git clone --filter=blob:none --no-checkout https://github.com/Afteroid/csqttr.git "$WORKDIR/src"
fi
git -C "$WORKDIR/src" fetch --depth 1 origin "$REF"
git -C "$WORKDIR/src" checkout --force FETCH_HEAD

export CARGO_TARGET_AARCH64_UNKNOWN_LINUX_MUSL_LINKER="$CROSS/bin/aarch64-linux-musl-gcc"
export CC_aarch64_unknown_linux_musl="$CROSS/bin/aarch64-linux-musl-gcc"
export CXX_aarch64_unknown_linux_musl="$CROSS/bin/aarch64-linux-musl-g++"
export AR_aarch64_unknown_linux_musl="$CROSS/bin/aarch64-linux-musl-ar"
export RUSTFLAGS="${RUSTFLAGS:-} -C target-feature=+crt-static"

rustup target add aarch64-unknown-linux-musl
cargo build --release --locked --target aarch64-unknown-linux-musl \
  --manifest-path "$WORKDIR/src/rust-client/Cargo.toml"

cp "$WORKDIR/src/rust-client/target/aarch64-unknown-linux-musl/release/client" \
  "$ROOT/package/csqtt-client/files/csqtt-client"
chmod 0755 "$ROOT/package/csqtt-client/files/csqtt-client"
sha256sum "$ROOT/package/csqtt-client/files/csqtt-client"
