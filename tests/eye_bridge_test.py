"""Exercise the Mac relay without opening ADB or a serial port."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "firmware/xeo-eye"))
from bridge import HOME, GAMES, Relay

assert {"com.xeo.games.supermeink", "com.xeo.games.superme.board"} <= GAMES

sent = []
relay = Relay(sent.append)
game = "com.xeo.games.jugglepop.tracked"
for line in ("bad GAME 0", game+" SHOWCASE 0", game+" GAME 101", game+" GAME 0 bad",
             game+" GAME 0 SHOT 1"):
    relay.report(line, 1)
assert not sent and relay.last < 0

relay.report(HOME+" BROWSE 0", 10)
relay.report(game+" THANKS 0", 11)
relay.report(HOME+" IDLE 0", 11.1)  # Delayed pause of the previous activity.
relay.report(game+" THANKS 0", 12)
relay.report(game+" GAME -21", 14)
relay.report(game+" GAME -21", 15)
relay.report(game+" GAME 0", 16)
relay.report(game+" CELEBRATE 0", 17)
relay.report(game+" CELEBRATE 0", 18)
relay.report(game+" GAME 0", 20)
relay.report(game+" IDLE 0", 21)
assert sent == ["STATE BROWSE", "STATE THANKS", "STATE GAME", "LOOK -21", "LOOK 0",
                "STATE CELEBRATE", "STATE GAME", "STATE IDLE"]

sent.clear()
relay.report("com.xeo.games.hooprush GAME 2 SHOT", 23)
relay.report("com.xeo.games.hooprush GAME 2 SCORE", 24)
assert sent == ["STATE GAME", "LOOK 2", "EVENT SHOT 1", "EVENT SCORE 2"]

sent.clear()
for t in (30, 31, 33, 34):
    relay.fallback("com.xeo.games.radiofit", t)
relay.fallback("org.example.other", 35)
relay.fallback(HOME, 36)
assert sent == ["STATE THANKS", "STATE GAME", "STATE IDLE", "STATE BROWSE"]
print("PASS Eye relay, foreground fallback, event ordering and stale pause")
