"""Package only a single game's source, artwork and catalog entry."""
from pathlib import Path
import json,sys,zipfile
root=Path(__file__).resolve().parents[1]
import os
os.chdir(root)
sys.path.insert(0,str(root/"shared"))
import catalog
games=catalog.validate(json.loads(Path("games/catalog.json").read_text()),None)
if len(sys.argv)!=2 or sys.argv[1] not in {g["id"] for g in games}:
    sys.exit("Usage: python3 -B tools/handoff.py <game-id>")
game=next(g for g in games if g["id"]==sys.argv[1])
folder=Path("games")/game["id"]
out=Path("build")/(game["id"]+"-source.zip")
paths=[Path("shared/covers")/game["icon"]]
for child in ["java","assets"]:
    for p in (folder/child).rglob("*"):
        if p.is_file() and p.suffix.lower() in {".java",".wav",".ogg",".mp3",".png",".jpg",".jpeg",".webp",".vert",".frag",".json",".glb"}:
            paths.append(p)
if folder/"java"/(game["activity"]+".java") not in paths:sys.exit("Missing game entry")
for p in paths:
    if p.resolve()!=root/p:sys.exit("Symlinks not allowed")
with zipfile.ZipFile(out,"w",compression=zipfile.ZIP_DEFLATED) as archive:
    archive.writestr("catalog-entry.json",json.dumps(game,indent=2))
    for p in paths:archive.write(p)
print(out)
