"""Stage one local XEO release candidate. No tag creation or network publishing."""
import argparse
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


def checksum(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def checksums(folder):
    rows = [f"{checksum(p)}  {p.relative_to(folder).as_posix()}\n"
            for p in sorted(folder.rglob("*"))
            if p.is_file() and p.name not in ("SHA256SUMS", ".DS_Store")]
    (folder / "SHA256SUMS").write_text("".join(rows), encoding="utf-8")
    return len(rows)


def stage_apk(tools, apk, package, destination):
    subprocess.run([tools / "apksigner", "verify", apk], check=True)
    subprocess.run([tools / "zipalign", "-c", "-P", "16", "4", apk], check=True)
    info = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
    match = re.match(r"package: name='([^']+)'.*?versionName='(\d+\.\d+\.\d+)'", info)
    if not match or match[1] != package:
        raise ValueError(f"Unexpected package or version in {apk}")
    shutil.copyfile(apk, destination / f"{apk.stem}-{match[2]}.apk")


def apk_zip(folder):
    apks = sorted(folder.glob("*.apk"))
    if not apks:
        raise ValueError(f"No APKs in {folder}")
    path = folder.with_suffix(".zip")
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as archive:
        for apk in apks:
            archive.write(apk, f"{folder.name}/{apk.name}")
    with zipfile.ZipFile(path) as archive:
        for apk in apks:
            if archive.read(f"{folder.name}/{apk.name}") != apk.read_bytes():
                raise ValueError(f"APK mismatch in {path}: {apk.name}")


def source_zip(path, tag):
    # Export only repository sources. Creator APKs are delivered separately.
    names = subprocess.check_output(["git", "ls-files", "-z"]).decode().split("\0")
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as archive:
        for name in sorted(filter(None,names)):
            src = Path(name)
            if src.suffix == ".apk" or src.is_symlink():
                continue
            if src.parts[0] in ("build",".local",".git") or src.suffix in (".keystore",".jks",".log",".env"):
                raise ValueError(f"Unexpected file in source list: {name}")
            archive.write(src, f"xeo-{tag}/{name}")
    with zipfile.ZipFile(path) as archive:
        if archive.testzip() or f"xeo-{tag}/build.sh" not in archive.namelist():
            raise ValueError("Incomplete source archive. Check git ls-files before packaging.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--tag", default="v0.2.0-RC5")
    tag = parser.parse_args().tag
    if not re.fullmatch(r"v\d+\.\d+\.\d+-RC[1-9]\d*", tag):
        parser.error("Expected vX.Y.Z-RCN")
    os.chdir(Path(__file__).resolve().parents[1])
    os.environ.setdefault("JAVA_HOME", "/Applications/Android Studio.app/Contents/jbr/Contents/Home")
    tools = Path(os.environ.get("ANDROID_HOME", Path.home() / "Library/Android/sdk")) / "build-tools/37.0.0"
    build = Path("build")
    release = build / tag
    if release.exists():
        parser.error(f"{release} already exists. Move the previous candidate or advance RC.")
    for cmd in (["./sdk/verify-game.sh"], ["./build.sh"], ["./shared/build.sh"],
                ["./shared/build.sh","all","--tracked"], [sys.executable,"-B","tests/console/tracked.py"],
                [sys.executable,"-B","sdk/creator/package.py"], ["./firmware/xeo-eye/build.sh"]):
        subprocess.run(cmd, check=True)

    count = package_release(build, tools, release)
    print(f"Ready: {release.resolve()} ({count} files, SHA256SUMS)")


def package_release(build, tools, release):
    tag = release.name
    with tempfile.TemporaryDirectory(dir=build) as work:
        stage = Path(work) / tag
        extras = stage / "extras"
        extras.mkdir(parents=True)
        games = stage / "games"
        games.mkdir()
        stage_apk(tools,build/"xeo-launcher.apk","com.xeo.launcher",stage)
        stage_apk(tools,build/"rom-live-debug.apk","dev.romlive.debug",extras)
        for game in read_games():
            base = "xeo-" + game["id"]
            package = "com.xeo.games." + game["package"]
            stage_apk(tools,build/(base+".apk"),package,games)
            if game.get("trackedBuild"):
                stage_apk(tools,build/"tracked"/(base+"-tracked.apk"),package+".tracked",games)
        apk_zip(games)
        apk_zip(extras)

        versions = json.loads(Path("sdk/creator/versions.json").read_text())
        for product in ("sdk", "creator-kit"):
            name = f"{product}-{versions[product]}.zip"
            with zipfile.ZipFile(build / name) as archive:
                if archive.testzip() is not None:
                    raise ValueError(f"Corrupt archive: {name}")
            shutil.copyfile(build / name, stage / name)

        eye = build / "xeo-eye"
        firmware = eye / "xeo-eye-merged.bin"
        version = (eye / "VERSION.txt").read_text().strip()
        if not re.fullmatch(r"\d+\.\d+\.\d+", version) or checksum(firmware) != (eye/"xeo-eye-merged.bin.sha256").read_text().split()[0]:
            raise ValueError("Invalid XEO Eye firmware")
        shutil.copyfile(firmware,stage/f"xeo-eye-{version}-merged.bin")
        source_zip(stage/f"xeo-source-{tag}.zip",tag)
        count = checksums(stage)
        stage.rename(release)
    return count


if __name__ == "__main__":
    main()
