"""Metadata regressions independent of a board or a signed APK."""
from pathlib import Path
import json
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"shared"))
from catalog import validate, board_package

games=json.loads(Path("games/catalog.json").read_text())
validate(games,None)
for gid,category in (("fruit-rush","Action"),("coast-rally","Sports")):
    item=next(g for g in games if g["id"]==gid)
    assert item["rightsHolder"]=="Camilla Xue" and item["trackedBuild"] is True
    assert item["categories"]==[category] and item["players"]==item["simultaneousPlayers"]==1
blocks=next(g for g in games if g["id"]=="rom-blocks")
assert blocks["rightsHolder"]=="Quentin Liu" and blocks["categories"]==["Action"]
assert blocks["activity"]=="RomBlocksGame" and blocks["package"]=="romblocks"
assert blocks["players"]==blocks["simultaneousPlayers"]==1
bag=next(g for g in games if g["id"]=="bag-dodge")
assert bag["rightsHolder"]=="Leo Yan" and bag["trackedBuild"] and bag["categories"]==["Sports"]
archery=next(g for g in games if g["id"]=="wind-whisper")
assert archery["rightsHolder"]=="Oscar Xu"
assert archery["categories"]==["Sports","Action"] and archery["activity"]=="WindWhisperGame"
submitted={
    "fish-gates":("Max Gao",2,["Action"]),
    "super-me":("Ken Liu",1,["Action","Party"]),
    "beat":("Ken Liu",1,["Sports","Party"]),
    "drift":("Ken Liu",1,["Action","Party"]),
    "freeze":("Ken Liu",1,["Sports","Party"]),
    "mochi":("Ken Liu",1,["Action","Party"]),
    "sky-gull":("Max Gao",1,["Action"]),
}
assert {g["id"] for g in games if g.get("boardBuild")}=={"angry-me","half-duel",*submitted}
for gid,meta in submitted.items():
    item=next(g for g in games if g["id"]==gid)
    assert (item["rightsHolder"],item["players"],item["categories"])==meta
    source="super-me-ink" if gid=="super-me" else gid
    assert item["simultaneousPlayers"]==1 and item["package"]==source.replace("-","")
    assert item["activity"]==source.title().replace("-","")+"Game"
    assert board_package(item)=="com.xeo.games."+gid.replace("-","")+".board"
ink=next(g for g in games if g["id"]=="super-me")
assert ink["name"]=="Super Me"
for suffix in ("bad.name", "beat", ""):
    try:
        validate([dict(g,boardPackage=suffix) if g is ink else g for g in games],None)
    except ValueError:
        continue
    raise AssertionError(suffix)
punch=next(g for g in games if g["id"]=="pulse-punch")
assert punch["rightsHolder"]=="Aldis Kong" and punch["trackedBuild"] is True
assert punch["categories"]==["Sports","Action"] and punch["players"]==punch["simultaneousPlayers"]==1
angry=next(g for g in games if g["id"]=="angry-me")
assert angry["rightsHolder"]=="William Wang" and angry["trackedBuild"] is False
assert angry["categories"]==["Action","Party"] and angry["players"]==angry["simultaneousPlayers"]==1
expected={"everything-drums":"Yong Liu","radio-fit":"Allen Wang","float-friends":"Simon Wei","half-duel":"Hope Zhou","juggle-pop":"Allen Wang"}
for gid,owner in expected.items():
    item=next(g for g in games if g["id"]==gid)
    assert item["rightsHolder"]==owner and item["trackedBuild"]==(gid!="half-duel")
row=next(g for g in games if g["id"]=="float-friends")
assert row["categories"]==["Party"] and row["players"]==row["simultaneousPlayers"]==1
validate([dict(row,categories=["Action","Sports"])],None)
for change in (dict(name="非英文"),dict(name=""),dict(rightsHolder=""),dict(rightsHolder=None),dict(trackedBuild=1),dict(boardBuild=1),dict(boardBuild=True),dict(icon="../out.jpg"),
               dict(categories=["Adventure"]),dict(categories=["Party","Party"]),
               dict(categories=[]),dict(players=0),dict(simultaneousPlayers=5),
               dict(players=1,simultaneousPlayers=2),dict(players=True)):
    try:
        validate([dict(row,**change)],None)
    except ValueError:
        continue
    raise AssertionError(change)
try:
    validate(games+[row],None)
except ValueError:
    pass
else:
    raise AssertionError("duplicate game")
print("PASS XEO catalog, name, cover, party sizes and categories")
