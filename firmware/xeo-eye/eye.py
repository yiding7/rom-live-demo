#!/usr/bin/env python3
"""Mac maintenance tool for a single XEO Eye on native USB Serial/JTAG."""
import argparse
import hashlib
from pathlib import Path
import subprocess
import sys
import time

import serial
from serial.tools.list_ports import comports

root = Path(__file__).resolve().parents[2]
backups = root / ".local/xeo-eye-backup"
image = root / "build/xeo-eye/xeo-eye-merged.bin"


def target(port):
    ports = [d for d in comports() if (d.vid, d.pid) == (0x303A, 0x1001)
             and (not port or d.device == port)]
    if len(ports) != 1:
        sys.exit("Connect one Espressif USB Serial/JTAG device or select --port.")
    return ports[0]


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def check(path, full=False):
    if full and path.stat().st_size != 4194304:
        sys.exit("Expected a 4 MiB backup.")
    if digest(path) != Path(str(path)+".sha256").read_text().split()[0]:
        sys.exit("SHA-256 mismatch: " + str(path))


def maintain(args, board):
    def esp(*commands):
        subprocess.run([sys.executable, "-m", "esptool", "--chip", "esp32c3",
                        "-p", board.device, *commands], check=True)
    if args.action == "backup":
        backups.mkdir(parents=True, exist_ok=True, mode=0o700)
        path = backups / time.strftime("original-%Y%m%d-%H%M%S.bin")
        path.touch(mode=0o600, exist_ok=False)
        esp("--after", "no-reset", "read-flash", "0", "ALL", path)
        if path.stat().st_size != 4194304:
            sys.exit("Unexpected flash size. Do not proceed.")
        esp("--before", "no-reset", "verify-flash", "0", path)
        Path(str(path)+".sha256").write_text(f"{digest(path)}  {path.name}\n")
        Path(str(path)+".device").write_text(board.serial_number+"\n")
        print(path)
        return
    if not args.backup:
        sys.exit("Specify --backup PATH to the verified original from this device.")
    check(args.backup, full=True)
    if Path(str(args.backup)+".device").read_text().strip() != board.serial_number:
        sys.exit("Original backup belongs to another device.")
    path = image if args.action == "flash" else args.backup
    check(path)
    # Verify before the program can change NVS. Leave reset to the last command.
    esp("--after", "no-reset", "write-flash", "0", path)
    esp("--before", "no-reset", "verify-flash", "0", path)
    if args.action == "flash":
        # USB Serial/JTAG can stay in the downloader after a stub-only verify.
        time.sleep(.6)
        with serial.Serial(board.device, 115200, timeout=.2) as usb:
            usb.dtr = False
            usb.rts = True
            time.sleep(.12)
            usb.rts = False
            time.sleep(1.5)
        control(args, board)


def control(args, board):
    with serial.Serial(board.device, 115200, timeout=.2, write_timeout=1) as port:
        def send(line):
            port.write((line+"\n").encode("ascii"))

        def query(line, prefix):
            for _ in range(5):
                send(line)
                deadline = time.monotonic()+.45
                while time.monotonic() < deadline:
                    reply = port.readline().decode("ascii", errors="ignore").strip()
                    if reply.startswith(prefix):
                        print(reply)
                        return reply.split()
            sys.exit("No valid XEO Eye reply. Check the firmware and USB connection.")

        port.reset_input_buffer()
        send("")
        hello = query("HELLO 1", "XEO-EYE 1 ")
        if args.action in ("flash","showcase","check-cube") and hello[-2:] != ["LIVE","CUBE"]:
            sys.exit("The connected firmware does not report the LIVE CUBE build.")
        if args.action == "showcase":
            send("SHOWCASE")
            if query("PING","PONG ")[3] != "12":
                sys.exit("Showcase did not start")
            print("Showcase running. Reset or reconnect a host to stop.")
        elif args.action == "check-cube":
            for command,code in (("STATE WELCOME",6),("STATE IDLE",0),("STATE WIFI_WAIT",7),
                                 ("STATE WIFI_CONNECTING",8),("STATE BROWSE",13),("STATE THANKS",9),
                                 ("STATE GAME",4),("LOOK 85 -55",4),("STATE CELEBRATE",14),("STATE IDLE",0)):
                print(command,flush=True)
                send(command)
                for _ in range(3 if code in (9,14) else 2):
                    time.sleep(.65)
                    reply=query("PING","PONG ")
                    if int(reply[3])!=code:
                        sys.exit("Wrong mode")
                if code in (9,14):
                    time.sleep(.9)
                    if query("PING","PONG ")[3]!="4":
                        sys.exit("Game eye did not resume")
            print("PASS: eight Rom Cube states")
        elif args.action == "demo":
            before = int(query("PING", "PONG ")[2])
            for command in ("STATE SEARCH", "STATE CANDIDATE", "STATE CALIBRATING",
                            "STATE READY", "LOOK -95", "LOOK 95", "LOOK 0",
                            "EVENT SHOT 1", "EVENT SCORE 2", "EVENT SCORE 2",
                            "EVENT STREAK 3", "EVENT MISS 4", "STATE HOLD",
                            "STATE IDLE", "EVENT FINISH 5"):
                print(command, flush=True)
                send(command)
                time.sleep(.58)
                reply = query("PING", "PONG ")
                if command.startswith("LOOK") and int(reply[4]) != int(command.split()[1]):
                    sys.exit("LOOK mismatch")
            if int(reply[2]) != before+5:
                sys.exit("Unexpected event count")
            print("PASS: 5 unique events")
        else:
            for command in args.commands:
                send(command)
            until = time.monotonic()+args.seconds
            while True:
                query("PING", "PONG ")
                if time.monotonic() >= until:
                    break
                time.sleep(1)


def stress(board):
    """Exercise the live serial path. Closing the port does not remove USB power."""
    times, rates = [], []
    for session in range(20):
        with serial.Serial(board.device, 115200, timeout=.6, write_timeout=.8) as port:
            port.reset_input_buffer()
            port.write(b"\nHELLO 1\n")
            if not port.readline().startswith(b"XEO-EYE 1 "):
                sys.exit(f"Handshake failed on session {session+1}")
            for x in range(-100,100,20):
                start = time.monotonic()
                port.write(f"STATE READY\nLOOK {x}\nPING\n".encode())
                fields = port.readline().split()
                times.append((time.monotonic()-start)*1000)
                if len(fields)!=6 or fields[0]!=b"PONG" or fields[3]!=b"4" or int(fields[4])!=x:
                    sys.exit(f"Invalid response {fields}")
                rates.append(int(fields[1]))
                time.sleep(max(0, start+.05-time.monotonic()))
            if session == 19:
                time.sleep(3.2)
                port.write(b"PING\n")
                if port.readline():
                    sys.exit("Session did not expire")
                port.write(b"HELLO 1\nPING\n")
                if not port.readline().startswith(b"XEO-EYE 1 ") or port.readline().split()[3:5]!=[b"0",b"0"]:
                    sys.exit("Failed to reconnect in IDLE")
    print(f"PASS 20 sessions, 200 LOOK, timeout, reconnect. RTT P95 {sorted(times)[189]:.1f} ms, "
          f"firmware FPS {min(rates)}..{max(rates)}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("backup","restore","flash","demo","send","stress","showcase","check-cube"))
    parser.add_argument("commands", nargs="*")
    parser.add_argument("--port")
    parser.add_argument("--backup",type=Path)
    parser.add_argument("--seconds",type=float,default=0)
    args = parser.parse_args()
    board = target(args.port)
    if args.action == "stress":
        stress(board)
    elif args.action in ("backup","restore","flash"):
        maintain(args, board)
    else:
        control(args, board)
