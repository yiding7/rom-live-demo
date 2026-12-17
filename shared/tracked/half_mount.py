"""Set Half Duel 0.2.0's mount and intro timing in a verified, private board copy."""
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
# This APK embeds its own Shell. Keep its original particle burst and hold
# the static mark for the same 1250 ms after the 1900 ms settle as Shell.java.
fade = 1900 + 1250
for sequence, ms in (
    ("1603 c607 9c03 0703 8533 1504 5243", fade),       # intro: fade out
    ("1604 9808 3102 0004 3b02 0600", fade + 210),      # frame: enter
    ("1602 8809 3100 0002 3b00 1400", fade + 210 + 240) # frame: fade in complete
):
    before = bytes.fromhex(sequence)
    if dex.count(before) != 1:
        raise ValueError("Unexpected Half Duel intro timing")
    offset = dex.index(before) + 2
    dex[offset:offset+2] = ms.to_bytes(2, "little")
dex[12:32] = hashlib.sha1(dex[32:]).digest()
dex[8:12] = zlib.adler32(dex[12:]).to_bytes(4, "little")
path.write_bytes(dex)
