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

def check_linkage(runtime,guest,parent_type="Sport"):
    base,app=classes(runtime),classes(guest)
    assert not base.keys() & app.keys()
    all_classes={**base,**app}
    refs=re.findall(r"(L(?:com/xeo|dev/romlive|org/tensorflow)/[^;]+;)\.([^ :]+):([^ ]+) // (?:field|method)@",guest)
    assert any(owner==f"Lcom/xeo/{parent_type};" for owner,_,_ in refs)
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
    gid=item["id"]
    if item.get("trackedBuild"):
        variant="tracked"
    elif item.get("boardBuild") and gid not in ("angry-me","half-duel"):
        variant="board"
    else:
        continue
    original=Path("games")/gid/f"xeo-{gid}.apk"
    apk=Path("build")/variant/f"xeo-{gid}-{variant}.apk"
    assert hashlib.sha256(original.read_bytes()).hexdigest()==item["prebuiltSha256"]
    assert original.read_bytes()==(Path("build")/original.name).read_bytes()
    tool("apksigner","verify",apk)
    tool("zipalign","-c","-P","16","4",apk)
    info=tool("aapt2","dump","badging",apk)
    package=item.get("boardPackage",item["package"]) if variant=="board" else item["package"]
    assert f"package: name='com.xeo.games.{package}.{variant}'" in info
    version,code={"super-me":("0.3.1",4),"juggle-pop":("0.9.0",9),"radio-fit":("0.6.0",6)}.get(gid,("0.3.0",3))
    assert f"versionCode='{code}' versionName='{version}'" in info,gid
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
        assert "Lcom/xeo/FramingView;" in runtime and "Lcom/xeo/StanceFrame;" in runtime
        assert "Ldev/romlive/motion/PlayerRecovery;" in runtime
        if gid in ("juggle-pop","fish-gates","sky-gull"):
            assert "classes2.dex" not in live.namelist()
            linked=classes(runtime)
            assert "Lcom/xeo/PlayerSession;" in linked
        else:
            guest=tool("dexdump","-d",live.extract("classes2.dex",tmp))
            linked=check_linkage(runtime,guest,"Game" if gid=="super-me" else "Sport")
        # JoinPreview reads the game's real join bit, including games that do not
        # forward tracking callbacks to Sport. Verify layouts against the built APK.
        entry="Lcom/xeo/"+item["activity"]+";"
        assert entry in linked and "Lcom/xeo/JoinPreview;" in runtime
        if gid=="super-me":
            assert linked[entry][0]=="Lcom/xeo/Game;"
            assert "Lcom/xeo/SuperMeGame;" not in linked
            assert ("back","()V") in linked[entry][1]
            assert "Lcom/xeo/Lobby;" in linked and "Lcom/xeo/Ranking;" in linked
            assert re.search(r"const/16 v2, #int 1280 .*\n.*const/16 v3, #int 720 .*\n.*SurfaceHolder;.setFixedSize",guest)
            assert "Lcom/xeo/InkMirror;.post:" in guest and "Lcom/xeo/Pose;.view:" in guest
            assert re.search(r"const/4 v1, #int 0 .*\n.*invoke-static \{v3, v1, v0, v3, v3\}, Ldev/romlive/motion/MotionCamera;.create:",guest)
        elif gid in ("fish-gates","sky-gull"):
            assert ("joining","()Z") in linked[entry][1]
        elif variant=="board":
            assert ("s","Lcom/xeo/Stage;") in linked[entry][1]
            assert ("joined","Z") in linked["Lcom/xeo/Stage;"][1]
            assert ("onRecovery","(Ldev/romlive/motion/Motion$Frame;Z)V") in linked[entry][1]
        elif gid=="pulse-punch":
            assert ("state","I") in linked[entry][1]
        else:
            if gid=="radio-fit":
                assert ("returnToMenu","()V") in linked[entry][1]
                assert ("seedBeat","(Ldev/romlive/motion/Motion$Frame;)V") in linked["Lcom/xeo/Session;"][1]
                assert ("interrupted","Z") in linked["Lcom/xeo/Session;"][1]
                for method in ("originalTracking","originalFrame","originalDrawLive"):
                    assert "Lcom/xeo/RadioFitGame;."+method+":" in guest
                assert re.search(r"RadioFitGame.returnToMenu:\(\)V\n.*RadioFitGame;.menu:\(\)V",guest)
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
