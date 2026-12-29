#!/usr/bin/env bash
# SPDX-License-Identifier: LGPL-2.1-or-later
set -euo pipefail
cd "$(dirname "$0")"
build=$1
ndk=$2
rev=$(cat revision)
rust=$(cat rust-version)
target=aarch64-linux-android
src=$build/tinyasr-$rev
out=$build/jni/arm64-v8a
die() { echo "tinyasr: $*" >&2; exit 1; }
command -v rustup >/dev/null && rustup target list --installed --toolchain "$rust" | grep -qx "$target" ||
    die "run rustup toolchain install $rust --profile minimal --target $target"
case $(uname -s) in
    Linux) host=linux-x86_64 ;;
    Darwin) host=darwin-x86_64 ;;
    MINGW*|MSYS*) host=windows-x86_64 ;;
    *) die "unsupported NDK host" ;;
esac
tools=$ndk/toolchains/llvm/prebuilt/$host/bin
mkdir -p "$out"
if [[ ! -d $src/.git ]]; then
    git init -q "$src"
    git -C "$src" remote add origin https://github.com/dkaraush/tinyasr.git
    MSYS2_ARG_CONV_EXCL="/" git -C "$src" sparse-checkout set --no-cone /src/ /include/ /Cargo.toml /LICENSE /LICENSE-EXCEPTION.md
fi
if ! git -C "$src" rev-parse --verify HEAD >/dev/null 2>&1; then
    git -C "$src" fetch --no-tags --depth=1 --filter=blob:none origin "$rev"
    git -C "$src" checkout -q --detach FETCH_HEAD
fi
[[ $(git -C "$src" rev-parse HEAD) == "$rev" ]] || die "wrong revision"
git -C "$src" diff --exit-code HEAD --quiet || die "modified sources"
[[ -z $(git -C "$src" ls-files --others -- src include) ]] || die "unexpected source files"
# Archive only the pinned sparse inputs. Never include models or generated outputs.
tar -C "$src" -czf "$build/tinyasr-$rev.tar.gz" src include Cargo.toml LICENSE LICENSE-EXCEPTION.md
cargo +"$rust" build --offline --manifest-path "$src/Cargo.toml" --target-dir "$build/cargo" \
    --release --target "$target" --features c-api
so=$out/libtinyasr_jni.so
"$tools/clang" --target=aarch64-linux-android23 -shared -O2 -Wall -Wextra -Werror \
    -fvisibility=hidden -I"$src/include" src/main/c/bridge.c \
    "$build/cargo/$target/release/libtinyasr.a" -ldl -lm -llog \
    -Wl,--no-undefined,--exclude-libs,ALL,--gc-sections,-z,max-page-size=16384 \
    -Wl,-soname,libtinyasr_jni.so -o "$so"
"$tools/llvm-readelf" -lW "$so" | awk '$1=="LOAD"{n++;if ($NF!="0x4000") bad=1} END{exit(!n||bad)}' ||
    die "expected 16 KiB LOAD alignment"
"$tools/llvm-nm" -D --defined-only "$so" | awk '
    $3 !~ /^Java_org_fcitx_tinyasr_Native_(load|transcribe|free)$/ {bad=1}
    END {exit(bad||NR!=3)}' || die "unexpected JNI exports"
