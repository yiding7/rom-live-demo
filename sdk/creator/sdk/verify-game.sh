#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
shasum -a 256 -c sdk/rom-motion-0.2.0.sha256
