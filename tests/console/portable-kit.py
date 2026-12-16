"""Check both release archives offline, with an installed JDK 21 and Android SDK."""
import hashlib
import json
import os
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
import zipfile

root=Path(__file__).resolve().parents[2]
env=os.environ.copy()
windows=os.name=="nt"
if sys.platform=="darwin":
    env.setdefault("JAVA_HOME","/Applications/Android Studio.app/Contents/jbr/Contents/Home")
    env.setdefault("ANDROID_HOME",str(Path.home()/"Library/Android/sdk"))

def run(folder,cmd,expected=0,**opts):
    result=subprocess.run(cmd,cwd=folder,env=opts.get("env",env),stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    if result.returncode!=expected:
        raise AssertionError((cmd,result.returncode,result.stdout.decode("utf-8","replace")))
    return result.stdout

with tempfile.TemporaryDirectory(prefix="XEO 测试 ",dir=root/"build") as tmp:
    versions=json.loads((root/"sdk/creator/versions.json").read_text())
    folders={}
    for product,prefix in (("creator-kit","XEO-Creator-Kit"),("sdk","ROM-Motion-SDK")):
        version=versions[product]
        name=f"{product}-{version}.zip"
        folders[product]=Path(tmp)/f"{prefix}-{version}"
        with zipfile.ZipFile(root/"build"/name) as z:
            assert z.testzip() is None
            for path in z.namelist():
                assert path.startswith(f"{prefix}-{version}/") and ".." not in Path(path).parts
                assert not path.endswith((".apk",".keystore",".jks")) and ".local/" not in path
                if path.endswith(".cmd"):
                    assert b"\r\n" in z.read(path) and b"\n" not in z.read(path).replace(b"\r\n",b"")
            z.extractall(tmp)
    kit,sdk=folders["creator-kit"],folders["sdk"]
    digest,aar=(root/f"sdk/rom-motion-{versions['sdk']}.sha256").read_text().split()
    assert (kit/"VERSION.txt").read_text().splitlines()[0]==f"XEO Creator Kit {versions['creator-kit']}"
    for product,folder in folders.items():
        readme=(folder/"README.md").read_text(encoding="utf-8")
        assert f"{product}-{versions[product]}.zip" in readme
        assert folder.name in readme and "VERSION.txt" in readme
        info=(folder/"VERSION.txt").read_text().splitlines()
        assert info[-2:]==[f"ROM Motion SDK {versions['sdk']}",f"AAR SHA-256 {digest}"]
        assert hashlib.sha256((folder/aar).read_bytes()).hexdigest()==digest
    if windows:
        run(sdk,["cmd.exe","/d","/c","sdk\\verify-game.cmd","example"])
        entry=["cmd.exe","/d","/c","tools\\xeo.cmd"]
    else:
        run(sdk,["bash","sdk/verify-game.sh"])
        with zipfile.ZipFile(sdk/aar) as library:
            library.extract("classes.jar",sdk/"build")
        cp=env["ANDROID_HOME"]+"/platforms/android-36.1/android.jar"+os.pathsep+"build/classes.jar"
        run(sdk,[env["JAVA_HOME"]+"/bin/javac","--release","11","-encoding","UTF-8","-cp",cp,
                 "-d","build","sdk/example/PlayerInput.java"])
        entry=[sys.executable,"-I","-B","tools/xeo.py"]
    assert b"READY" in run(kit,entry+["check"])
    assert b"PASS Star Scoop" in run(kit,entry+["test"])
    assert b"PASS" in run(kit,entry+["deliver","star-scoop"])
    # UTF-8 filenames, spaces and a two-category title.
    (kit/"封面 图.jpg").write_bytes((kit/"shared/covers/star-scoop.jpg").read_bytes())
    run(kit,entry+["new","star-path","--name","Star Path","--cover","封面 图.jpg",
                   "--category","Action","--category","Sports"])
    assert b"PASS" in run(kit,entry+["deliver","star-path"])
    with zipfile.ZipFile(kit/"build/star-path-source.zip") as source:
        assert "games/star-path/java/StarPathGame.java" in source.namelist()
    with zipfile.ZipFile(kit/"build/xeo-star-path.apk") as apk:
        assert apk.read("assets/cover.jpg")== (kit/"封面 图.jpg").read_bytes()
        assert apk.read("res/drawable/icon.png")[16:24]==(192).to_bytes(4,"big")*2
    (kit/aar).write_bytes(b"wrong")
    assert b"Invalid ROM Motion" in run(kit,entry+["check"],1)
    # No downloads. Simulate missing Android tools and protect against bad cached files.
    (kit/aar).write_bytes((sdk/aar).read_bytes())
    blank=dict(env,ANDROID_HOME="",ANDROID_SDK_ROOT="",LOCALAPPDATA=tmp)
    assert b"ANDROID_LICENSE_REQUIRED" in run(kit,entry+["prepare"],4,env=blank)
    assert not (kit/".local/toolchain/downloads").exists()
    driver=runpy.run_path(str(kit/"tools/xeo.py"))
    cache=driver["CACHE"]
    downloads=cache/"downloads"
    downloads.mkdir(parents=True)
    fixture=downloads/"test.zip"
    fixture.write_bytes(b"bad")
    try:
        driver["install"]("invalid://test/test.zip","0"*64,"check","tool")
    except SystemExit as exc:
        assert "Checksum mismatch" in str(exc)
    else:
        raise AssertionError("Accepted damaged archive")
    with zipfile.ZipFile(fixture,"w") as z:
        z.writestr("package/tool","test")
    driver["install"]("invalid://test/test.zip",hashlib.sha256(fixture.read_bytes()).hexdigest(),"check","tool")
    assert (cache/"check/tool").read_bytes()==b"test"
print("PASS",sys.platform,"SDK sample, creator CLI, two APKs, source ZIP, integrity checks and license gate")
