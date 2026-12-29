#!/bin/bash
set -eu
cd "$(dirname "$0")"
out=$PWD/bin
mkdir -p "$out"
linker="$(rustc --print sysroot)/lib/rustlib/x86_64-unknown-linux-gnu/bin/rust-lld"
for platform in linux:x86_64-unknown-linux-gnu windows:x86_64-pc-windows-msvc arm64-v8a:aarch64-linux-android x86_64:x86_64-linux-android armeabi-v7a:armv7-linux-androideabi x86:i686-linux-android;do
 dir=${platform%:*};target=${platform#*:}
 mkdir -p "$out/$dir"
 rustc --edition=2021 world.rs -C opt-level=3 --target "$target" --crate-type lib --emit obj -C panic=abort -C overflow-checks=no -C relocation-model=pic -o "$out/world.o"
 if [ "$dir" = windows ];then
 "$linker" -flavor link /dll /noentry /nodefaultlib /machine:x64 /export:Java_studio_north_fpv_Atlas_sample /export:Java_studio_north_fpv_Atlas_cell /out:"$out/$dir/northmap.dll" "$out/world.o"
 else
 "$linker" -flavor gnu -shared -z max-page-size=16384 --no-undefined --soname=libnorthmap.so -o "$out/$dir/libnorthmap.so" "$out/world.o"
 fi
done
rm "$out/world.o" "$out/windows/northmap.lib"
