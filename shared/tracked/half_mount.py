"""Change only Half Duel 0.2.0's default mount in a verified, private board copy."""
from pathlib import Path
import hashlib, sys, zlib

path = Path(sys.argv[1])
dex = bytearray(path.read_bytes())
# HalfDuelGame.init: getPreferences(0).getBoolean("inverted", true)
# The caller pins the entire APK. Also guard the exact dex instruction sequence.
before = bytes.fromhex("1a01 8006 1213 7230 0b00 1003 0a00 5c80 b000")
if dex.count(before) != 1:
    raise ValueError("Expected a single HalfDuelGame inverted preference")
dex[dex.index(before)+5] = 0x03  # const/4 v3, 0
dex[12:32] = hashlib.sha1(dex[32:]).digest()
dex[8:12] = zlib.adler32(dex[12:]).to_bytes(4, "little")
path.write_bytes(dex)
