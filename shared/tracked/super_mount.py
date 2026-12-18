"""Correct the independent camera in the hash-verified Super Me Ink 0.2.0 board copy."""
import hashlib
from pathlib import Path
import sys
import zipfile
import zlib

with zipfile.ZipFile(sys.argv[1]) as apk:
    dex = bytearray(apk.read("classes.dex"))
# SuperMeInkGame.connect: Options constructor, const/4 v1, 1, MotionCamera.create(...,v1,...).
# The caller verifies the signed APK. Reject any change to this call site as well.
prefix = bytes.fromhex("7051 0a04 2022")
call = prefix + bytes.fromhex("1211 7153 2004 1330 0c00 5b30 cb01")
if dex.count(call) != 1:
    raise ValueError("Unexpected SuperMeInkGame camera configuration")
dex[dex.index(call) + len(prefix) + 1] = 0x01  # const/4 v1, 0


# The game maps pose coordinates into a 1280x720 viewport. The original
# camera surface had only a quarter of that width and height.
surface = bytes.fromhex("1302 4001 1303 b400 7230 fb00 2103")
if dex.count(surface) != 1:
    raise ValueError("Unexpected SuperMeInkGame surface")
start = dex.index(surface)
dex[start:start+8] = bytes.fromhex("1302 0005 1303 d002")
dex[12:32] = hashlib.sha1(dex[32:]).digest()
dex[8:12] = zlib.adler32(dex[12:]).to_bytes(4, "little")
Path(sys.argv[2]).write_bytes(dex)
