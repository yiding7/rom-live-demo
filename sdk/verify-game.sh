#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(<VERSION)
[ -f "build/rom-motion-${version}.aar" ] || ./sdk/build.sh
shasum -a 256 -c "sdk/rom-motion-${version}.sha256"
