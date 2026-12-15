#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
CMAKE="$SDK/cmake/3.31.6/bin"
mkdir -p .local/xeo/bullet build/physics
src=.local/xeo/bullet.tar.xz
if [ ! -f "$src" ]; then
  curl -fsSL --retry 2 --max-time 160 'https://deb.debian.org/debian/pool/main/b/bullet/bullet_3.24+dfsg.orig.tar.xz' -o "$src.part"
  mv "$src.part" "$src"
fi
echo "43c1edae2024ba18bb5d7bfd3bb2394b066a79151a29789504a2d8efcdc333d7  $src" | shasum -a 256 -c -
if [ ! -f .local/xeo/bullet/src/btBulletDynamicsCommon.h ]; then
  tar xf "$src" -C .local/xeo/bullet --strip-components 1 bullet3-3.24/src bullet3-3.24/LICENSE.txt
fi
"$CMAKE/cmake" -S shared/physics -B build/physics -G Ninja -DCMAKE_MAKE_PROGRAM="$CMAKE/ninja" \
  -DCMAKE_TOOLCHAIN_FILE="$SDK/ndk/27.3.13750724/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release
"$CMAKE/cmake" --build build/physics --parallel 8
