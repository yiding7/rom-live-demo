"""Assemble the self-service Mac kit from an explicit list, never a working directory."""
from pathlib import Path
import hashlib
import tempfile
import zipfile

kit = Path(__file__).resolve().parent
root = kit.parents[1]
aar = "build/rom-motion-0.2.0.aar"
lock = "sdk/rom-motion-0.2.0.sha256"
if hashlib.sha256((root / aar).read_bytes()).hexdigest() != (root / lock).read_text().split()[0]:
    raise SystemExit("Use the verified 0.2.0 AAR")
files = {}
for path in [
    aar, lock, "sdk/example/PlayerInput.java", "sdk/skills/xeo-motion/assets/Game.java.in",
    "sdk/skills/xeo-motion/agents/openai.yaml", "shared/audio/compose.py",
    "shared/brand/Geist-VariableFont_wght.ttf", "shared/brand/Outfit-VariableFont_wght.ttf",
    "shared/brand/geist-license.txt", "shared/brand/outfit-license.txt",
    "shared/brand/logo_black.svg", "shared/brand/logo_white.svg",
    "shared/res/values/styles.xml", "shared/game/GL.java", "shared/game/Game.java",
    "shared/java/Mark.java", "shared/java/Shell.java", "shared/sport/Arena.java",
    "shared/sport/Sport.java", "shared/sport/PlayerSeat.java", "shared/sport/Physics.java", "shared/sport/lit.frag", "shared/sport/lit.vert",
    "shared/sport/sky.frag", "shared/sport/sky.vert"
]:
    files[path] = (root / path).read_bytes()
for name in ("Motion.java", "MotionCamera.java"):
    files["sdk/api/"+name] = (root/"sdk/java"/name).read_bytes()
for path in [
    "先读我.txt", "sdk/README.md", "sdk/game-guide.md", "sdk/verify-game.sh",
    "tools/check.sh", "tools/download.sh", "tools/xeo.sh", "tools/verify.py",
    "tools/test.sh", "tools/RoundTest.java", "tools/handoff.py",
    "games/catalog.json", "games/star-scoop/java/Round.java",
    "games/star-scoop/java/StarScoopGame.java", "shared/covers/star-scoop.jpg",
    "shared/build.sh", "shared/catalog.py", "shared/manifest.py"
]:
    files[path] = (kit/path).read_bytes()
files["AGENTS.md"] = (kit/"AGENTS.md.in").read_bytes()
files["sdk/skills/xeo-motion/SKILL.md"] = (kit/"SKILL.md.in").read_bytes()
script = "sdk/skills/xeo-motion/scripts/create_game.py"
src = (root/script).read_text()
before, found, after = src.partition('    print("./shared/build.sh",args.id)')
if not found or '    print("./shared/build.sh launcher")' not in after:
    raise SystemExit("Update creator scaffold output to match the repository")
files[script] = (before + '    print("bash tools/xeo.sh deliver",args.id)\n' +
                 after.replace('    print("./shared/build.sh launcher")\n', '')).encode()
files[".gitignore"] = b".local/\nbuild/\n*.keystore\n__pycache__/\n.DS_Store\n"
out = root/"build/xeo-creator-kit-0.2.0.zip"
with tempfile.TemporaryDirectory(dir=out.parent) as work:
    temp = Path(work)/out.name
    with zipfile.ZipFile(temp, "w") as z:
        for name, data in sorted(files.items()):
            info = zipfile.ZipInfo("XEO-Creator-Kit/"+name, (2026,12,15,0,0,0))
            info.external_attr = (0o100755 if name.endswith(".sh") else 0o100644) << 16
            z.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED)
    temp.replace(out)
print(out, len(files), "files")
