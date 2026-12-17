"""Verify the co-installable APKs, including guest references to the rebuilt Java runtime."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import sys
import zipfile

os.chdir(Path(__file__).resolve().parents[2])
os.environ.setdefault("JAVA_HOME","/Applications/Android Studio.app/Contents/jbr/Contents/Home")
tools=Path(os.environ.get("ANDROID_HOME",Path.home()/"Library/Android/sdk"))/"build-tools/37.0.0"

def tool(name,*args):
    return subprocess.check_output([tools/name,*args],text=True)

def classes(data):
    result={}
    for block in data.split("Class descriptor  : ")[1:]:
        name=block.split("'")[1]
        parent=re.search(r"Superclass\s+: '([^']+)'",block)
        result[name]=(parent[1] if parent else "",set(re.findall(r"name\s+: '([^']+)'\s+type\s+: '([^']+)'",block)))
    return result

def check_linkage(runtime,guest):
    base,app=classes(runtime),classes(guest)
    assert not base.keys() & app.keys()
    all_classes={**base,**app}
    refs=re.findall(r"(L(?:com/xeo|dev/romlive|org/tensorflow)/[^;]+;)\.([^ :]+):([^ ]+) // (?:field|method)@",guest)
    assert any(owner=="Lcom/xeo/Sport;" for owner,_,_ in refs)
    for owner,name,desc in refs:
        parent=owner
        while parent in all_classes:
            parent,members=all_classes[parent]
            if (name,desc) in members:
                break
        else:
            # Framework methods inherited by the Activity are supplied by Android.
            assert parent.startswith(("Landroid/","Ljava/")), (owner,name,desc,parent)
    assert "Lcom/xeo/PlayerSession;" in base and "Ldev/romlive/motion/Motion$Portrait;" in base
    return app

# Author content must match the signed input. Only replace known XEO shell cues.
with tempfile.TemporaryDirectory() as folder:
    subprocess.run([sys.executable,"shared/audio/compose.py",folder],check=True)
    cues={"assets/"+path.name:path.read_bytes() for path in Path(folder).glob("*.wav")}
navigation={"assets/"+name+".wav" for name in ("move","row","ok","back","brand")}
for item in json.loads(Path("games/catalog.json").read_text()):
    if not item.get("trackedBuild"):continue
    gid=item["id"]
    original=Path("games")/gid/f"xeo-{gid}.apk"
    apk=Path("build/tracked")/f"xeo-{gid}-tracked.apk"
    assert hashlib.sha256(original.read_bytes()).hexdigest()==item["prebuiltSha256"]
    assert original.read_bytes()==(Path("build")/original.name).read_bytes()
    tool("apksigner","verify",apk)
    tool("zipalign","-c","-P","16","4",apk)
    info=tool("aapt2","dump","badging",apk)
    assert f"package: name='com.xeo.games.{item['package']}.tracked'" in info
    assert f"launchable-activity: name='com.xeo.{item['activity']}'" in info
    with zipfile.ZipFile(original) as initial,zipfile.ZipFile(apk) as live,tempfile.TemporaryDirectory() as tmp:
        replacements=navigation if gid=="bag-dodge" else set(cues)
        assert "assets/lobby.wav" not in live.namelist()
        for name in replacements:
            assert live.read(name)==cues[name],(gid,name)
        for name in initial.namelist():
            if name not in replacements and name.startswith("assets/") and not name.endswith((".frag",".vert")):
                assert initial.read(name)==live.read(name),name
        runtime=tool("dexdump",live.extract("classes.dex",tmp))
        assert "Lcom/xeo/FramingView;" in runtime
        assert "Ldev/romlive/motion/PlayerRecovery;" in runtime
        if gid=="juggle-pop":
            assert "versionName='0.8.0'" in info and "classes2.dex" not in live.namelist()
            linked=classes(runtime)
            assert "Lcom/xeo/Performer;" in linked and "Lcom/xeo/PlayerSession;" in linked
        else:
            guest=tool("dexdump","-d",live.extract("classes2.dex",tmp))
            linked=check_linkage(runtime,guest)
        # JoinPreview reads the game's real join bit, including games that do not
        # forward tracking callbacks to Sport. Verify layouts against the built APK.
        entry="Lcom/xeo/"+item["activity"]+";"
        assert entry in linked and "Lcom/xeo/JoinPreview;" in runtime
        if gid=="pulse-punch":
            assert ("state","I") in linked[entry][1]
        else:
            field,model={
                "bag-dodge":("m","Match"),"coast-rally":("m","Match"),
                "float-friends":("gesture","Gesture"),"fruit-rush":("r","Rush"),
                "everything-drums":("s","DrumSession"),"radio-fit":("session","Session"),
                "juggle-pop":("playerPose","Performer")
            }[gid]
            desc="Lcom/xeo/"+model+";"
            assert (field,desc) in linked[entry][1]
            assert ("playing" if gid=="everything-drums" else "joined","Z") in linked[desc][1]
        assert "Lcom/xeo/GuestRound;" in runtime
        print("PASS",gid,len(linked),"game classes, SDK linkage, assets, package, signature, alignment")
