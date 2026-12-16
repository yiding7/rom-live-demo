"""Windows bootstrap after Python is available. Also runnable for offline host tests."""
from pathlib import Path
import hashlib
import os
import platform
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".local/toolchain"
WINDOWS = os.name == "nt"
EXE = ".exe" if WINDOWS else ""
GOOGLE = "https://dl.google.com/android/repository/"
# Google repository2-3.xml and Amazon Corretto 21 release digests.
ARCHIVES = {
    "platform": (GOOGLE+"platform-36.1_r01.zip", "f87dc23b7ddba6934908da6cfb58fd5b258077ce",
                 "platforms/android-36.1", "android.jar"),
    "tools": (GOOGLE+"build-tools_r37_windows.zip", "e9c97e26b5b5678002e9d3fed632c841ae62d99f",
              "build-tools/37.0.0", "aapt2.exe"),
    "jdk": ("https://corretto.aws/downloads/resources/21.0.13.1.2/amazon-corretto-21.0.13.1.2-windows-x64-jdk.zip",
            "e91d8d38fe7af1e13ddde5c65d6c0cdd62d68fe091e9003464f5b45c422fb683", "jdk", "bin/javac.exe")
}

def install(url, digest, folder, marker):
    dest = CACHE / folder
    if dest.exists():
        sys.exit(f"Incomplete installation, check {dest}")
    archive = CACHE / "downloads" / url.split("/")[-1]
    archive.parent.mkdir(parents=True, exist_ok=True)
    if not archive.exists():
        part = archive.with_suffix(".part")
        subprocess.run(["curl.exe", "-fLsS", "--retry", "2", "--proto", "=https", "--proto-redir",
                        "=https", "--max-time", "1800", "-o", part, url], check=True)
        part.replace(archive)
    h = hashlib.sha256() if len(digest)==64 else hashlib.sha1()
    with archive.open("rb") as src:
        for block in iter(lambda: src.read(1024*1024), b""):
            h.update(block)
    if h.hexdigest()!=digest:
        archive.replace(archive.with_suffix(".rejected"))
        sys.exit(f"Checksum mismatch: {archive.name}")
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        with zipfile.ZipFile(archive) as z:
            z.extractall(tmp)
        roots = list(Path(tmp).iterdir())
        if len(roots)!=1 or not (roots[0]/marker).is_file():
            sys.exit(f"Unexpected layout: {archive.name}")
        dest.parent.mkdir(parents=True, exist_ok=True)
        roots[0].rename(dest)

def find_tools():
    homes = [Path(os.environ["JAVA_HOME"])] if os.environ.get("JAVA_HOME") else []
    homes.extend([CACHE/"jdk", Path(os.getenv("ProgramFiles", "C:/Program Files"))/"Android/Android Studio/jbr"])
    if shutil.which("javac"):
        homes.append(Path(shutil.which("javac")).resolve().parents[1])
    result = {}
    for home in homes:
        if all((home/"bin"/(name+EXE)).is_file() for name in ("java","javac","jar","keytool")):
            version = subprocess.check_output([home/"bin"/("javac"+EXE), "-version"], stderr=subprocess.STDOUT)
            if b"javac 21." in version:
                result["jdk"] = home.resolve()
                break
    sdks = [Path(os.environ[k]) for k in ("ANDROID_HOME","ANDROID_SDK_ROOT") if os.environ.get(k)]
    sdks.extend([Path(os.getenv("LOCALAPPDATA", Path.home()/"AppData/Local"))/"Android/Sdk", CACHE])
    for sdk in sdks:
        tools = sdk/"build-tools/37.0.0"
        jar = sdk/"platforms/android-36.1/android.jar"
        if all((tools/f).is_file() for f in ("aapt2"+EXE,"zipalign"+EXE,"lib/d8.jar","lib/apksigner.jar")):
            result.setdefault("tools", tools.resolve())
        if jar.is_file():
            result.setdefault("platform", jar.resolve())
    return result

def main(args):
    os.chdir(ROOT)
    action = args.pop(0) if args else "check"
    if action not in ("check","prepare","test","new","run","deliver"):
        sys.exit("Use check, prepare, test, new, run or deliver")
    digest, name = Path("sdk/rom-motion-0.3.0.sha256").read_text().split()
    if hashlib.sha256(Path(name).read_bytes()).hexdigest()!=digest:
        sys.exit("Invalid ROM Motion AAR")
    settings = find_tools()
    missing = ARCHIVES.keys()-settings.keys()
    if missing:
        print("Missing:", ", ".join(sorted(missing)))
        if missing & {"tools","platform"} and not (action=="prepare" and args==["--android-license-agreed"]):
            print("ANDROID_LICENSE_REQUIRED https://developer.android.com/studio/terms")
            return 4
        if action!="prepare":
            print("NEEDS_SETUP")
            return 3
        if not WINDOWS or platform.machine().lower() not in ("amd64","x86_64"):
            sys.exit("Automatic setup requires Windows x64")
        for key in sorted(missing):
            install(*ARCHIVES[key])
        settings = find_tools()
        if ARCHIVES.keys()-settings.keys():
            sys.exit("Toolchain incomplete after setup")
    tools = settings["tools"]
    os.environ.update(JAVA_HOME=str(settings["jdk"]), XEO_TOOLS=str(tools), XEO_JAR=str(settings["platform"]),
                      PATH=str(settings["jdk"]/"bin")+os.pathsep+os.environ["PATH"])
    def run(*cmd):
        subprocess.run(cmd, check=True)
    def script(file, *params):
        run(sys.executable,"-X","utf8","-B",file,*params)
    script("shared/catalog.py")
    run(tools/("aapt2"+EXE),"version")
    run("java","-jar",tools/"lib/apksigner.jar","version")
    print("READY", flush=True)
    if action=="new":
        script("sdk/skills/xeo-motion/scripts/create_game.py",*args)
    elif action=="run":
        if not args:
            sys.exit("Missing command")
        if args[0] in ("python","python3"):
            script(*args[1:])
        else:
            run(*args)
    elif action=="test":
        Path("build/check").mkdir(parents=True,exist_ok=True)
        run("javac","--release","11","-encoding","UTF-8","-d","build/check",
            "games/star-scoop/java/Round.java","tools/RoundTest.java")
        run("java","-cp","build/check","com.xeo.RoundTest")
    elif action=="deliver":
        if len(args)!=1:
            sys.exit("Expected one game ID")
        for step in ("shared/build.py","tools/handoff.py","tools/verify.py"):
            script(step,args[0])
    return 0

if __name__=="__main__":
    sys.exit(main(sys.argv[1:]))
