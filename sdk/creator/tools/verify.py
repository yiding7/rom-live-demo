"""Check the delivered APK and source archive for this game, without a device."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile

game_id = sys.argv[1]
game = next(g for g in json.loads(Path("games/catalog.json").read_text()) if g["id"] == game_id)
tools = Path(os.environ["XEO_TOOLS"])
apk = Path("build") / f"xeo-{game_id}.apk"
source = Path("build") / f"{game_id}-source.zip"
exe = ".exe" if os.name=="nt" else ""
subprocess.run(["java","-jar",tools/"lib/apksigner.jar", "verify", apk], check=True)
subprocess.run([tools/("zipalign"+exe), "-c", "-P", "16", "4", apk], check=True)
metadata = subprocess.check_output([tools/("aapt2"+exe), "dump", "badging", apk], encoding="utf-8")
for value in [f"package: name='com.xeo.games.{game['package']}'",
              f"launchable-activity: name='com.xeo.{game['activity']}'",
              "android.permission.CAMERA", "arm64-v8a"]:
    if value not in metadata:
        raise SystemExit(f"APK missing {value}")

with zipfile.ZipFile(apk) as z:
    for name in ["classes.dex", "AndroidManifest.xml", "assets/pose.rknn",
                 "assets/face_landmark.tflite", "lib/arm64-v8a/librompose.so",
                 "lib/arm64-v8a/librknnrt.so", "assets/cover.jpg"]:
        if not z.getinfo(name).file_size:
            raise SystemExit(f"Empty APK entry {name}")
    if z.testzip():
        raise SystemExit("Corrupt APK")
with zipfile.ZipFile(source) as z:
    if z.testzip() or json.loads(z.read("catalog-entry.json")) != game:
        raise SystemExit("Source archive mismatch")
    z.getinfo(f"games/{game_id}/java/{game['activity']}.java")
    for item in z.namelist():
        if item == "catalog-entry.json":
            continue
        if not (item.startswith(f"games/{game_id}/") or item == f"shared/covers/{game_id}.jpg"):
            raise SystemExit(f"Unexpected source path {item}")
        if z.read(item) != Path(item).read_bytes():
            raise SystemExit(f"Source file mismatch {item}")
print("PASS · APK 签名、对齐、入口、体感资源和源码包已校验，未进行实机测试")
print("APK", apk.resolve())
print("SHA-256", hashlib.sha256(apk.read_bytes()).hexdigest())
print("SOURCE", source.resolve())
