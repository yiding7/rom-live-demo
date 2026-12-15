# Source with the optional target serial as $1. Time out a stalled USB transport
# without restarting the ADB server or interrupting unrelated devices.
if [ -n "${1:-}" ]; then ADB=(adb -s "$1"); else ADB=(adb -d); fi
board(){
    python3 -c '
import subprocess, sys
try:
    sys.exit(subprocess.run(sys.argv[1:],timeout=45).returncode)
except subprocess.TimeoutExpired:
    print("ADB timed out: " + " ".join(sys.argv[1:]),file=sys.stderr)
    sys.exit(124)
' "${ADB[@]}" "$@"
}
