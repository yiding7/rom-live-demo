"""One checked source for launcher, application metadata and local game scaffolds."""
import json
from pathlib import Path
import re
import struct

CATEGORIES = ("Party", "Sports", "Action")

RESERVED_IDS = {
    "launcher", "sky-dash", "x-dash", "prism-party", "hoop-rush", "strike-club",
    "everything-drums", "radio-fit", "float-friends", "half-duel", "juggle-pop",
    "fruit-rush", "coast-rally", "pulse-punch", "angry-me", "bag-dodge",
    "wind-whisper", "rom-blocks", "fish-gates", "super-me", "super-me-ink", "beat", "drift",
    "freeze", "mochi", "sky-gull",
}
RESERVED_PACKAGES = {gid.replace("-", "") for gid in RESERVED_IDS}

def validate(games, covers=Path("shared/covers")):
    if not isinstance(games, list):
        raise ValueError("Expected a game list")
    for field in ("id", "name", "activity", "package"):
        if len({g[field].lower() for g in games}) != len(games):
            raise ValueError(f"Duplicate {field}")
    for g in games:
        for field, pattern in (("id", r"[a-z][a-z0-9]*(?:-[a-z0-9]+)*"),
                               ("activity", r"[A-Z][A-Za-z0-9]*"),
                               ("package", r"[a-z][a-z0-9]*"),
                               ("name", r"[A-Za-z0-9][A-Za-z0-9 !'.-]{0,23}")):
            if not re.fullmatch(pattern, g[field]) or g[field].strip() != g[field]:
                raise ValueError(f"Invalid {field}: {g[field]}")
        if (g["package"] in RESERVED_PACKAGES or g["id"] in RESERVED_IDS or
                g["id"] == "all" or g["icon"] != g["id"]+".jpg"):
            raise ValueError("Expected a unique game ID and <id>.jpg cover")
        if re.fullmatch(r"con|prn|aux|nul|com[1-9]|lpt[1-9]",g["id"]):
            raise ValueError("Reserved Windows filename")
        n, simultaneous = g["players"], g["simultaneousPlayers"]
        if type(n) != int or type(simultaneous) != int or not 1 <= simultaneous <= n <= 4:
            raise ValueError("Expected 1 <= simultaneousPlayers <= players <= 4")
        cats = g["categories"]
        if not isinstance(cats,list) or not cats or len(set(cats)) != len(cats) or not set(cats).issubset(CATEGORIES):
            raise ValueError(f"Choose one or more of {CATEGORIES}, without duplicates")
        if covers:
            check_image(covers/g["icon"])
    return games

def check_image(path):
    if not path.is_file():
        raise ValueError(f"Missing cover: {path}")
    # Read the JPEG frame header without depending on sips or Pillow.
    with path.open("rb") as src:
        if src.read(2)!=b"\xff\xd8":
            raise ValueError(f"{path} must be JPEG")
        while True:
            if src.read(1)!=b"\xff":
                raise ValueError(f"Invalid JPEG header: {path}")
            marker=src.read(1)
            while marker==b"\xff":
                marker=src.read(1)
            size=int.from_bytes(src.read(2),"big")
            if size<2 or marker in (b"\xda",b"\xd9"):
                raise ValueError(f"No JPEG dimensions: {path}")
            if marker in (b"\xc0",b"\xc1",b"\xc2"):
                h,w=struct.unpack(">xHH",src.read(5))
                break
            src.seek(size-2,1)
    if w < 1152 or h < 720 or not 1.59 <= w/h <= 1.79:
        raise ValueError(f"{path} needs at least 1152 x 720, 16:10 to 16:9")

def read_games():
    return validate(json.loads(Path("games/catalog.json").read_text()))

if __name__ == "__main__":
    for game in read_games():
        print(game["id"])
