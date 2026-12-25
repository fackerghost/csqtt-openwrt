#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WORKDIR=${WORKDIR:-$HOME/csqtt-client-build}
REF=${AQ_REF:-cdea5ccda317a5c2398b89b135cd47719ecca81d}

mkdir -p "$WORKDIR"

if [ ! -d "$WORKDIR/src/.git" ]; then
  git clone --filter=blob:none --no-checkout https://github.com/Afteroid/csqttr.git "$WORKDIR/src"
fi
git -C "$WORKDIR/src" fetch --depth 1 origin "$REF"
git -C "$WORKDIR/src" checkout --force FETCH_HEAD

command -v zig >/dev/null 2>&1 || {
  echo "zig not found; install ziglang (pip install ziglang) and add its bin to PATH" >&2
  exit 1
}
command -v cargo-zigbuild >/dev/null 2>&1 || cargo install cargo-zigbuild --locked

export RUSTFLAGS="${RUSTFLAGS:-} -C target-feature=+crt-static"
# LuaJIT's build links a standalone `luajit` helper binary that we never use.
# With Zig's musl target that helper fails to resolve libgcc unwind symbols;
# `libluajit.a` itself is already complete, so make the unused helper link a no-op.
export TARGET_LD=/bin/true
export TARGET_STRIP=/bin/true

rustup target add aarch64-unknown-linux-musl
cargo zigbuild --release --locked --target aarch64-unknown-linux-musl \
  --manifest-path "$WORKDIR/src/rust-client/Cargo.toml"

cp "$WORKDIR/src/rust-client/target/aarch64-unknown-linux-musl/release/client" \
  "$ROOT/package/csqtt-client/files/csqtt-client"
chmod 0755 "$ROOT/package/csqtt-client/files/csqtt-client"
sha256sum "$ROOT/package/csqtt-client/files/csqtt-client"
