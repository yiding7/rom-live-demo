#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f build/rom-motion-0.2.0.aar ] || ./sdk/build.sh
shasum -a 256 -c sdk/rom-motion-0.2.0.sha256
