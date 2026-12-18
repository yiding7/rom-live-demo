#!/bin/bash
# Install only the Launcher and its preferred game variants on one Android board.
set -euo pipefail
cd "$(dirname "$0")"
if command -v shasum >/dev/null; then
    shasum -a 256 -c SHA256SUMS
else
    sha256sum -c SHA256SUMS
fi
if [[ ${1:-} == --check ]]; then exit 0; fi
target=(adb)
if [[ -n ${1:-} ]]; then target+=(-s "$1"); fi
"${target[@]}" get-state
while IFS= read -r file; do
    echo "Installing $file"
    "${target[@]}" install --no-incremental -r "$file"
done < board-install.txt
"${target[@]}" shell am start -W -n com.xeo.launcher/com.xeo.Home
