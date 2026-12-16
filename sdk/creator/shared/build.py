"""Build one game using JDK 21 and Android Build Tools, with no Unix shell dependencies."""
from pathlib import Path
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"shared"))
from catalog import read_games

def run(*command):
    subprocess.run(command, check=True)

def build(app, out):
    tools = Path(os.environ["XEO_TOOLS"])
    jar = Path(os.environ["XEO_JAR"])
    exe = ".exe" if os.name=="nt" else ""
    sign = ["java","-jar",tools/"lib/apksigner.jar"]
    assets = out/"assets"
    native = out/"lib/arm64-v8a"
    classes = out/"classes"
    for path in (assets,native,classes):
        path.mkdir(parents=True)
    shutil.copytree("shared/res",out/"res")
    for item in Path("shared/brand").iterdir():
        if item.suffix in (".ttf",".txt"):
            shutil.copyfile(item,assets/item.name)
    run(sys.executable,"-X","utf8","-B","shared/manifest.py",out,app)
    run(sys.executable,"-X","utf8","-B","shared/audio/compose.py",assets)
    game = Path("games")/app
    shutil.copyfile(Path("shared/covers")/(app+".jpg"),assets/"cover.jpg")
    if (game/"assets").is_dir():
        shutil.copytree(game/"assets",assets,dirs_exist_ok=True)
    motion = out/"motion"
    digest,aar = Path("sdk/rom-motion-0.2.0.sha256").read_text().split()
    if hashlib.sha256(Path(aar).read_bytes()).hexdigest()!=digest:
        sys.exit("Invalid ROM Motion AAR")
    with zipfile.ZipFile(aar) as library:
        library.extractall(motion)
    shutil.copytree(motion/"assets",assets,dirs_exist_ok=True)
    for so in (motion/"jni/arm64-v8a").glob("*.so"):
        shutil.copyfile(so,native/so.name)
    for shader in Path("shared/sport").iterdir():
        if shader.suffix in (".vert",".frag"):
            shutil.copyfile(shader,assets/shader.name)
    aapt = tools/("aapt2"+exe)
    apk = out/"base.apk"
    run(aapt,"compile","--dir",out/"res","-o",out/"res.zip")
    run(aapt,"link","-I",jar,"--manifest",out/"AndroidManifest.xml","-o",apk,out/"res.zip")
    sources = [src for folder in ("shared/java","shared/game","shared/sport",game/"java")
               for src in sorted(Path(folder).glob("*.java"))]
    dep = motion/"classes.jar"
    run("javac","--release","11","-encoding","UTF-8","-classpath",os.pathsep.join(map(str,(jar,dep))),
        "-d",classes,*sources)
    run("jar","cf",out/"game.jar","-C",classes,".")
    run("java","-cp",tools/"lib/d8.jar","com.android.tools.r8.D8","--lib",jar,"--min-api","29",
        "--output",out,out/"game.jar",dep)
    with zipfile.ZipFile(apk,"a",compression=zipfile.ZIP_STORED) as z:
        for entry in [*out.glob("classes*.dex"),*assets.rglob("*"),*native.glob("*.so")]:
            if entry.is_file():
                z.write(entry,entry.relative_to(out).as_posix())
    aligned = out/"aligned.apk"
    run(tools/("zipalign"+exe),"-P","16","-f","4",apk,aligned)
    key = Path(".local/debug.keystore")
    key.parent.mkdir(exist_ok=True)
    if not key.exists():
        run("keytool","-genkeypair","-keystore",key,"-alias","androiddebugkey","-storepass","android",
            "-keypass","android","-keyalg","RSA","-keysize","2048","-validity","3650","-dname","CN=ROM Live Local Debug")
    signed = out/"signed.apk"
    run(*sign,"sign","--ks",key,"--ks-pass","pass:android","--out",signed,aligned)
    run(*sign,"verify",signed)
    target = Path("build")/f"xeo-{app}.apk"
    signed.replace(target)
    print("OK",target)

if __name__=="__main__":
    os.chdir(ROOT)
    if len(sys.argv)!=2 or sys.argv[1] not in {g["id"] for g in read_games()}:
        sys.exit("Choose a game ID from games/catalog.json, e.g. star-scoop")
    os.umask(0o077)
    with tempfile.TemporaryDirectory(prefix="xeo.",dir="build") as tmp:
        build(sys.argv[1],Path(tmp))
