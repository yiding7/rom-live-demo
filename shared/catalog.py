"""One checked source for launcher, application metadata and local game scaffolds."""
import hashlib
import json
import sys
import zipfile
from pathlib import Path
import re
import subprocess

CATEGORIES = ("Party", "Sports", "Action")

def board_package(game):
    # Preserve Android's upgrade path if the signed submission changed its package.
    return "com.xeo.games."+game.get("boardPackage",game["package"])+".board"

def validate(games, covers=Path("shared/covers")):
    if not isinstance(games, list) or not games:
        raise ValueError("Expected a nonempty game list")
    for field in ("id", "name", "activity", "package"):
        if len({g[field].lower() for g in games}) != len(games):
            raise ValueError(f"Duplicate {field}")
    boards=set()
    for g in games:
        for field, pattern in (("id", r"[a-z][a-z0-9]*(?:-[a-z0-9]+)*"),
                               ("activity", r"[A-Z][A-Za-z0-9]*"),
                               ("package", r"[a-z][a-z0-9]*"),
                               ("name", r"[A-Za-z0-9][A-Za-z0-9 !'.-]{0,23}")):
            if not re.fullmatch(pattern, g[field]) or g[field].strip() != g[field]:
                raise ValueError(f"Invalid {field}: {g[field]}")
        if g["id"] == "launcher" or g["icon"] != g["id"]+".jpg":
            raise ValueError("Expected a unique game ID and <id>.jpg cover")
        n, simultaneous = g["players"], g["simultaneousPlayers"]
        if type(n) != int or type(simultaneous) != int or not 1 <= simultaneous <= n <= 4:
            raise ValueError("Expected 1 <= simultaneousPlayers <= players <= 4")
        cats = g["categories"]
        if not isinstance(cats,list) or not cats or len(set(cats)) != len(cats) or not set(cats).issubset(CATEGORIES):
            raise ValueError(f"Choose one or more of {CATEGORIES}, without duplicates")
        for flag in ("trackedBuild","boardBuild"):
            if type(g.get(flag,False)) is not bool:
                raise ValueError(f"{flag} must be boolean")
        if g.get("trackedBuild") and g.get("boardBuild"):
            raise ValueError("Choose a single preferred variant")
        if "boardPackage" in g and (not g.get("boardBuild") or
                not isinstance(g["boardPackage"],str) or not re.fullmatch("[a-z][a-z0-9]*",g["boardPackage"])):
            raise ValueError("Expected a board package suffix for a board build")
        if g.get("boardBuild"):
            pkg=board_package(g)
            if pkg in boards:raise ValueError("Duplicate board package")
            boards.add(pkg)
        if (g.get("trackedBuild") or g.get("boardBuild")) and not all(g.get(k) for k in ("prebuiltSha256","rightsHolder")):
            raise ValueError("Local variants require a pinned original and a rights holder")
        if "rightsHolder" in g and (not isinstance(g["rightsHolder"],str) or
                not re.fullmatch(r"[^\x00-\x1f]{1,48}",g["rightsHolder"]) or not g["rightsHolder"].strip()):
            raise ValueError("Expected the game rights holder's name")
        if "prebuiltSha256" in g and not re.fullmatch("[a-f0-9]{64}",g["prebuiltSha256"]):
            raise ValueError("Invalid APK digest")
        if covers:
            check_image(covers/g["icon"])
    return games

def check_image(path):
    meta = subprocess.check_output(["sips","-g","format","-g","pixelWidth","-g","pixelHeight",str(path)],text=True)
    if "format: jpeg" not in meta:
        raise ValueError(f"{path} must be JPEG")
    w,h = [int(re.search(k+r": (\d+)",meta)[1]) for k in ("pixelWidth","pixelHeight")]
    if w < 1152 or h < 720 or not 1.59 <= w/h <= 1.79:
        raise ValueError(f"{path} needs at least 1152 x 720, 16:10 to 16:9")

def read_games():
    return validate(json.loads(Path("games/catalog.json").read_text()))

def verify_prebuilt(game, tools):
    gid=game["id"]
    apk=Path("games")/gid/f"xeo-{gid}.apk"
    if hashlib.sha256(apk.read_bytes()).hexdigest()!=game.get("prebuiltSha256"):
        raise ValueError(f"Unexpected prebuilt APK: {gid}")
    subprocess.run([tools/"apksigner","verify",apk],check=True)
    subprocess.run([tools/"zipalign","-c","-P","16","4",apk],check=True)
    info=subprocess.check_output([tools/"aapt2","dump","badging",apk],text=True)
    for field in (f"package: name='com.xeo.games.{game['package']}'",
                  f"launchable-activity: name='com.xeo.{game['activity']}'"):
        if field not in info:
            raise ValueError(f"Missing {field}")
    with zipfile.ZipFile(apk) as archive:
        if archive.read("assets/cover.jpg")!=(Path("shared/covers")/game["icon"]).read_bytes():
            raise ValueError(f"Cover mismatch: {gid}")

if __name__ == "__main__":
    games=read_games()
    if len(sys.argv)>=3:
        game=next(g for g in games if g["id"]==sys.argv[1])
        tracked="--tracked" in sys.argv
        if "--board" in sys.argv and not game.get("boardBuild"):
            raise ValueError("No board variant configured for this title")
        if tracked and not game.get("trackedBuild"):
            raise ValueError("No tracked variant configured for this title")
        verify_prebuilt(game,Path(sys.argv[2]))
        if tracked or "--board" in sys.argv:
            print(game["activity"])
    else:
        for game in games:
            if ("--tracked" not in sys.argv or game.get("trackedBuild")) and (
                    "--board" not in sys.argv or game.get("boardBuild")):
                print(game["id"])
