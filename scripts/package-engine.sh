#!/usr/bin/env bash
# Copyright (c) Waymesh contributors
# SPDX-License-Identifier: BSD-3-Clause
# Strip every shipped engine, preserving the per-ABI symbols for crash analysis.
set -euo pipefail
input=$1
output=$2
objcopy=$3
symbols=android/build/waymesh-symbols
work=$(mktemp -d android/libs/engine.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
unzip -qo "$input" -d "$work/archive"
mkdir -p "$work/symbols"
for lib in "$work"/archive/jni/*/libgojni.so; do
    test -s "$lib" || { echo "Missing libgojni.so in $input" >&2; exit 1; }
    abi=$(basename "$(dirname "$lib")")
    echo "Packaging VPN engine for $abi"
    mkdir "$work/symbols/$abi"
    "$objcopy" --only-keep-debug "$lib" "$work/symbols/$abi/libgojni.so.debug"
    "$objcopy" --strip-debug "$lib" "$lib.stripped"
    mv "$lib.stripped" "$lib"
done
# zip updates existing archives and can retain an old ABI. Always create a new archive.
(cd "$work/archive" && zip -q -r ../engine.zip .)
mkdir -p android/build
rm -rf "$symbols"
mv "$work/symbols" "$symbols"
mv "$work/engine.zip" "$output"
