#!/usr/bin/env python3
"""Live USB relay for a Mac connected separately to Orange Pi (ADB) and Eye (CDC)."""
import argparse
import contextlib
import json
import os
from pathlib import Path
import re
import select
import signal
import subprocess
import time

root = Path(__file__).resolve().parents[2]
HOME = "com.xeo.launcher"
# These installed local builds can remain on the board across catalog revisions.
GAMES = {"com.xeo.games."+name+".tracked" for name in
         ("everythingdrums", "radiofit", "floatfriends", "jugglepop")}
for game in json.loads((root / "games/catalog.json").read_text()):
    package = "com.xeo.games." + game["package"]
    GAMES.add(package)
    if game.get("trackedBuild"):
        GAMES.add(package+".tracked")
    if game.get("boardBuild"):
        GAMES.add("com.xeo.games."+game.get("boardPackage", game["package"])+".board")


class Relay:
    """Handle only the small, whitelisted snapshots emitted by the XEO foreground app."""
    def __init__(self, send):
        self.send = send
        self.owner = ""
        self.state = ""
        self.look = 0
        self.sequence = 0
        self.last = -10
        self.fallback_entry = 0

    def update(self, app, scene, x=0, event=None):
        if (app,scene) != (self.owner,self.state):
            self.owner,self.state,self.look = app,scene,0
            self.send("STATE "+scene)
        if scene == "GAME":
            if x != self.look:
                self.look = x
                self.send(f"LOOK {x}")
            if event:
                self.sequence += 1
                self.send(f"EVENT {event} {self.sequence}")

    def report(self,line,now):
        parts = line.split()
        if len(parts) not in (3,4):
            return
        app,scene,look = parts[:3]
        if app not in GAMES and app != HOME:
            return
        if scene not in ("BROWSE","THANKS","GAME","CELEBRATE","IDLE"):
            return
        if not re.fullmatch(r"-?[0-9]{1,3}",look) or abs(int(look))>100:
            return
        event = parts[3] if len(parts)==4 else None
        if event and event not in ("SHOT","SCORE","MISS","STREAK"):
            return
        if scene=="IDLE" and self.owner and app!=self.owner:
            return
        self.last=now
        self.update(app,scene,int(look),event)

    def fallback(self,app,now):
        # Catalog-only, original-signature APKs have no trusted round-end notification.
        if app==HOME:
            self.update(app,"BROWSE")
        elif app in GAMES:
            if app!=self.owner:
                self.fallback_entry=now
            self.update(app,"THANKS" if now-self.fallback_entry<2.6 else "GAME")
        else:
            self.update("","IDLE")


def foreground(adb):
    output=subprocess.check_output([*adb,"shell","dumpsys window | grep mCurrentFocus"],
                                   timeout=1.2,text=True)
    match=re.search(r"mCurrentFocus=.*?\bu\d+ ([a-zA-Z0-9._]+)/",output)
    return match[1] if match else ""


def run(adb,port):
    def send(command):
        port.write((command+"\n").encode("ascii"))
        if command.startswith("STATE "):
            print(time.strftime("%T"),relay.owner,command,flush=True)

    def request(command,prefix):
        for _ in range(3):
            send(command)
            line=port.readline().decode("ascii","ignore").strip()
            if line.startswith(prefix):
                return line
        raise OSError("No valid "+prefix+" reply")

    relay=Relay(send)
    port.reset_input_buffer()
    send("")
    hello=request("HELLO 1","XEO-EYE 1 ")
    if not hello.endswith("LIVE CUBE"):
        raise SystemExit("Flash the LIVE CUBE firmware first")
    print(hello,flush=True)
    # Start at the current device time, never replay saved events from earlier games.
    since=subprocess.check_output([*adb,"shell","date +%s.%3N"],text=True,timeout=3).strip()
    if not re.fullmatch(r"\d+\.\d+",since):
        raise OSError("Cannot determine Android log time")
    cmd=[*adb,"logcat","-b","main","-v","raw","-T",since,"-s","XeoCube:I"]
    with subprocess.Popen(cmd,stdout=subprocess.PIPE,bufsize=0) as log:
        try:
            buf=b""
            next_ping=0
            next_focus=time.monotonic()+.95
            last_reply=None
            while True:
                if select.select([log.stdout],[],[],.08)[0]:
                    chunk=os.read(log.stdout.fileno(),8192)
                    if not chunk:
                        raise OSError("ADB disconnected")
                    buf+=chunk
                    while b"\n" in buf:
                        line,buf=buf.split(b"\n",1)
                        relay.report(line.decode("ascii","ignore"),time.monotonic())
                    if len(buf)>512:
                        buf=b""
                now=time.monotonic()
                if now-relay.last>1.75 and now>=next_focus:
                    relay.fallback(foreground(adb),now)
                    next_focus=now+.8
                if now>=next_ping:
                    reply=request("PING","PONG ")
                    status=reply.split()
                    if len(status)!=6:
                        raise OSError("Bad PONG")
                    if last_reply!=status[2:4]:
                        print(time.strftime("%T"),reply,flush=True)
                        last_reply=status[2:4]
                    next_ping=now+.55
        finally:
            log.terminate()
            with contextlib.suppress(OSError):
                send("STATE IDLE")


def main():
    from eye import serial, target
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--board",help="USB ADB serial; default selects a single USB device")
    parser.add_argument("--port",help="ESP32 serial port, e.g. /dev/cu.usbmodem2101")
    args=parser.parse_args()
    adb=["adb","-s",args.board] if args.board else ["adb","-d"]
    board=target(args.port)
    def stop(*_):
        raise KeyboardInterrupt
    signal.signal(signal.SIGTERM,stop)
    print(f"PID {os.getpid()}  {board.device}",flush=True)
    while True:
        try:
            # Release CDC if the Android board disconnects. Reopen only this same screen.
            subprocess.run([*adb,"get-state"],timeout=3,check=True,stdout=subprocess.DEVNULL)
            current=target(board.device)
            if current.serial_number!=board.serial_number:
                raise SystemExit("Eye device changed")
            with serial.Serial(current.device,115200,timeout=.3,write_timeout=.5,exclusive=True) as port:
                run(adb,port)
        except (OSError,subprocess.SubprocessError) as exc:
            print(exc,flush=True)
            time.sleep(2)


if __name__=="__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
