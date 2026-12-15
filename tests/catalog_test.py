"""Metadata regressions independent of a board or a signed APK."""
from pathlib import Path
import json
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"shared"))
from catalog import validate

games=json.loads(Path("games/catalog.json").read_text())
validate(games,None)
row=games[-1]
validate([dict(row,categories=["Action","Sports"])],None)
for change in (dict(name="非英文"),dict(name=""),dict(icon="../out.jpg"),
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
