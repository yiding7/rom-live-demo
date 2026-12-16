"""Build and stage only the versioned Launcher, games and development kits for upload."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

from catalog import read_games


def main():
    os.chdir(Path(__file__).resolve().parents[1])
    os.environ.setdefault("JAVA_HOME", "/Applications/Android Studio.app/Contents/jbr/Contents/Home")
    tools = Path(os.environ.get("ANDROID_HOME", Path.home() / "Library/Android/sdk")) / "build-tools/37.0.0"
    build = Path("build")
    release = build / "release"
    subprocess.run(["./sdk/verify-game.sh"], check=True)
    subprocess.run(["./shared/build.sh"], check=True)
    subprocess.run([sys.executable, "-B", "sdk/creator/package.py"], check=True)

    with tempfile.TemporaryDirectory(dir=build) as work:
        stage = Path(work) / "release"
        stage.mkdir()
        packages = {"launcher": "com.xeo.launcher"}
        packages.update({g["id"]: "com.xeo.games." + g["package"] for g in read_games()})
        for app, package in packages.items():
            apk = build / f"xeo-{app}.apk"
            subprocess.run([tools / "apksigner", "verify", apk], check=True)
            subprocess.run([tools / "zipalign", "-c", "-P", "16", "4", apk], check=True)
            info = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
            match = re.match(r"package: name='([^']+)'.*?versionName='(\d+\.\d+\.\d+)'", info)
            if not match or match[1] != package:
                raise ValueError(f"Unexpected package or version in {apk}")
            shutil.copyfile(apk, stage / f"{apk.stem}-{match[2]}.apk")

        versions = json.loads(Path("sdk/creator/versions.json").read_text())
        for product in ("sdk", "creator-kit"):
            name = f"{product}-{versions[product]}.zip"
            with zipfile.ZipFile(build / name) as archive:
                if archive.testzip() is not None:
                    raise ValueError(f"Corrupt archive: {name}")
            shutil.copyfile(build / name, stage / name)

        checksums = [f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n"
                     for p in sorted(stage.iterdir())]
        (stage / "SHA256SUMS").write_text("".join(checksums))
        if release.exists():
            history = build / "previous-archives"
            history.mkdir(exist_ok=True)
            previous = Path(tempfile.mkdtemp(prefix="release-", dir=history))
            release.rename(previous / "release")
            print("Previous release saved in", previous)
        stage.rename(release)
    print(f"Ready: {release.resolve()} ({len(checksums)} files + SHA256SUMS)")


if __name__ == "__main__":
    main()
