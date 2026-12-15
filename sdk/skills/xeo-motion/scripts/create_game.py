"""Scaffold a new, single-player turn into the current ROM Live checkout."""
import argparse
import json
from pathlib import Path
import shutil
import sys

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("id")
    parser.add_argument("--name",required=True)
    parser.add_argument("--cover",type=Path,required=True)
    parser.add_argument("--category",action="append",required=True)
    args = parser.parse_args()
    root = Path.cwd()
    sys.path.insert(0,str(root/"shared"))
    import catalog
    games = catalog.read_games()
    cls = "".join(part.capitalize() for part in args.id.split("-"))+"Game"
    row = dict(id=args.id,name=args.name,icon=args.id+".jpg",package=args.id.replace("-",""),
               activity=cls,players=1,simultaneousPlayers=1,categories=args.category)
    games.append(row)
    catalog.validate(games,None)
    catalog.check_image(args.cover)
    target = root/"games"/args.id
    cover = root/"shared/covers"/row["icon"]
    if target.exists() or cover.exists():
        parser.error("New game only. Pick an unused ID or edit the existing game.")
    template = (Path(__file__).resolve().parents[1]/"assets/Game.java.in").read_text()
    source = template.replace("@CLASS@",cls).replace("@TITLE@",args.name)
    output = root/"games/catalog.json"
    data = "[\n  "+",\n  ".join(json.dumps(g,separators=(",",":")) for g in games)+"\n]\n"
    (target/"java").mkdir(parents=True)
    (target/"java"/(cls+".java")).write_text(source)
    with cover.open("xb") as dest, args.cover.open("rb") as src:
        shutil.copyfileobj(src,dest)
    output.write_text(data)
    print("Created",target)
    print("./shared/build.sh",args.id)
    print("./shared/build.sh launcher")

if __name__ == "__main__":
    main()
