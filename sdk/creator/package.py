"""Assemble the Windows and Mac kits from an explicit list, never a working directory."""
from pathlib import Path
import hashlib
import json
import re
import tempfile
import zipfile

kit = Path(__file__).resolve().parent
root = kit.parents[1]
versions = json.loads((kit/"versions.json").read_text(encoding="utf-8"))
sdk_version, kit_version = versions["sdk"], versions["creator-kit"]
if not all(re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", v) for v in (sdk_version, kit_version)):
    raise SystemExit("Expected major.minor.patch release versions")
aar = f"build/rom-motion-{sdk_version}.aar"
lock = f"sdk/rom-motion-{sdk_version}.sha256"
digest, locked_path = (root/lock).read_text().split()
if locked_path != aar or hashlib.sha256((root/aar).read_bytes()).hexdigest() != digest:
    raise SystemExit(f"Use the verified {sdk_version} AAR")
sdk_info = f"ROM Motion SDK {sdk_version}\nAAR SHA-256 {digest}\n"
files = {"VERSION.txt": f"XEO Creator Kit {kit_version}\n{sdk_info}".encode()}
for path in [
    aar, lock, "sdk/verify-game.cmd", "sdk/example/PlayerInput.java", "sdk/skills/xeo-motion/assets/Game.java.in",
    "sdk/skills/xeo-motion/agents/openai.yaml", "shared/audio/compose.py",
    "shared/brand/Geist-VariableFont_wght.ttf", "shared/brand/Outfit-VariableFont_wght.ttf",
    "shared/brand/geist-license.txt", "shared/brand/outfit-license.txt",
    "shared/brand/logo_black.svg", "shared/brand/logo_white.svg",
    "shared/res/values/styles.xml", "shared/game/GL.java", "shared/game/Game.java",
    "shared/java/Mark.java", "shared/java/Shell.java", "shared/java/CueMixer.java", "shared/java/GameAudio.java", "shared/java/EyeState.java", "shared/java/EyeUsb.java", "shared/sport/Arena.java",
    "shared/sport/Sport.java", "shared/sport/GuestRound.java", "shared/sport/PlayerBadge.java", "shared/sport/PlayerSession.java", "shared/sport/PortraitState.java", "shared/sport/Physics.java", "shared/sport/lit.frag", "shared/sport/lit.vert",
    "shared/sport/sky.frag", "shared/sport/sky.vert", "shared/sport/FramingView.java", "shared/sport/StanceFrame.java", "shared/sport/PositionGuide.java", "shared/sport/JoinPreview.java"
]:
    files[path] = (root / path).read_bytes()
for name in ("Motion.java", "MotionCamera.java", "PlayerRecovery.java"):
    files["sdk/api/"+name] = (root/"sdk/java"/name).read_bytes()
for path in [
    "先读我.txt", "README.md", "sdk/README.md", "sdk/game-guide.md", "sdk/verify-game.sh",
    "tools/xeo.py", "tools/xeo.cmd", "tools/check.sh", "tools/download.sh", "tools/xeo.sh", "tools/verify.py",
    "tools/test.sh", "tools/RoundTest.java", "tools/handoff.py",
    "games/catalog.json", "games/star-scoop/java/Round.java",
    "games/star-scoop/java/StarScoopGame.java", "shared/covers/star-scoop.jpg",
    "shared/build.py", "shared/Icon.java", "shared/build.sh", "shared/catalog.py", "shared/manifest.py"
]:
    files[path] = (kit/path).read_bytes()
files["AGENTS.md"] = (kit/"AGENTS.md.in").read_bytes()
files["sdk/skills/xeo-motion/SKILL.md"] = (kit/"SKILL.md.in").read_bytes()
script = "sdk/skills/xeo-motion/scripts/create_game.py"
src = (root/script).read_text(encoding="utf-8")
before, found, after = src.partition('    print("./shared/build.sh",args.id)')
if not found or '    print("./shared/build.sh launcher")' not in after:
    raise SystemExit("Update creator scaffold output to match the repository")
files[script] = (before + '    print("tools/xeo.cmd deliver" if sys.platform=="win32" else "bash tools/xeo.sh deliver",args.id)\n' +
                 after.replace('    print("./shared/build.sh launcher")\n', '')).encode()
files[".gitignore"] = b".local/\nbuild/\n*.keystore\n__pycache__/\n.DS_Store\n"

def archive(product, folder, entries):
    version = versions[product]
    out = root/"build"/f"{product}-{version}.zip"
    folder = f"{folder}-{version}"
    with tempfile.TemporaryDirectory(dir=out.parent) as work:
        temp = Path(work)/out.name
        with zipfile.ZipFile(temp, "w") as z:
            for name, data in sorted(entries.items()):
                info = zipfile.ZipInfo(folder+"/"+name, (2026,12,16,0,0,0))
                info.create_system = 3
                info.external_attr = (0o100755 if name.endswith(".sh") else 0o100644) << 16
                if name.endswith((".cmd",".sh")):
                    data=data.replace(b"\r\n",b"\n")
                    if name.endswith(".cmd"):
                        data=data.replace(b"\n",b"\r\n")
                z.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED)
        temp.replace(out)
    print(out, len(entries), "files")

archive("creator-kit","XEO-Creator-Kit",files)

# Standalone consumers only need the AAR, its contract and the sample adapter.
sdk = {name:files[name] for name in (aar,lock,"sdk/example/PlayerInput.java",
                                    "sdk/verify-game.cmd","sdk/verify-game.sh")}
sdk["VERSION.txt"]=sdk_info.encode()
sdk["README.md"]=(kit/"sdk-start.md").read_bytes()
for name in ("AndroidManifest.xml","proguard.txt","java/Motion.java","java/MotionCamera.java","java/PlayerRecovery.java"):
    sdk["sdk/"+name]=(root/"sdk"/name).read_bytes()
doc=(root/"sdk/README.md").read_text(encoding="utf-8").split("## 验证\n")[0]
# Remove links to full-repository sources that are deliberately absent from this archive.
doc=re.sub(r"\[([^\]]+)\]\(([^)]+)\)",lambda m: m[0] if m[2].startswith(("#","https://"))
           or "sdk/"+m[2] in sdk else m[1],doc)
sdk["sdk/README.md"]=(doc+"## 验证\n\n见[开发包快速接入](../README.md)。\n").encode()
archive("sdk","ROM-Motion-SDK",sdk)
