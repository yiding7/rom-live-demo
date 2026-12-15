"""Summarize one uninterrupted ROM Live v0.5 session from adb logcat -v threadtime."""
from datetime import datetime
from pathlib import Path
import argparse
import re
import statistics

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("log", type=Path)
args = parser.parse_args()
rows = []
for line in args.log.read_text().splitlines():
    if re.search(r"\bE\s+RomLive\s*:", line):
        parser.error("Application error during capture: " + line)
    if "RomLive" not in line or " pose=" not in line:
        continue
    date, clock, pid, *_ = line.split()
    stamp = datetime.strptime("2000-" + date + " " + clock, "%Y-%m-%d %H:%M:%S.%f")
    row = {key: float(value) for key, value in re.findall(r"(\w+)=([0-9.]+)", line)}
    if not {"total", "detected", "drawn", "drawP50", "drawP95", "preview", "yuv"} <= row.keys():
        parser.error("Missing v0.5 counters")
    if rows:
        last_stamp, last_pid, last = rows[-1]
        if pid != last_pid or any(row[k] < last[k] for k in ("total", "detected", "drawn")):
            parser.error("Process or session changed. Supply a single session.")
        if not 0 < (stamp - last_stamp).total_seconds() < 2:
            parser.error("Log gap or timestamp discontinuity")
    rows.append((stamp, pid, row))

if len(rows) < 2:
    parser.error("At least two records required")
first, final = rows[0][2], rows[-1][2]
seconds = (rows[-1][0] - rows[0][0]).total_seconds()
print(f"{rows[0][0].time()} – {rows[-1][0].time()}  {seconds:.3f} s  samples={len(rows)}")
for key in ("total", "drawn", "detected"):
    count = int(final[key] - first[key])
    print(f"{key}: {count} ({count / seconds:.2f}/s)")
for key in ("preview", "yuv", "pose", "prepMs", "waitMs", "inferMs"):
    values = [row[key] for _, _, row in rows[1:] if key in row]
    if values:
        print(f"{key}: mean={statistics.mean(values):.2f} min={min(values)} max={max(values)} n={len(values)}")
print(f"session draw P50={final['drawP50']:.0f} P95={final['drawP95']:.0f} ms (including empty results)")

# Only consecutive intervals where each completed result had at least one person.
start = best_start = best_end = 0
for i in range(1, len(rows)):
    a, b = rows[i - 1][2], rows[i][2]
    if not (b["total"] - a["total"] == b["detected"] - a["detected"] > 0):
        start = i
    if rows[i][0] - rows[start][0] > rows[best_end][0] - rows[best_start][0]:
        best_start, best_end = start, i
if best_end > best_start:
    begin, _, a = rows[best_start]
    end, _, b = rows[best_end]
    duration = (end - begin).total_seconds()
    count = int(b["detected"] - a["detected"])
    print(f"longest continuous detections: {begin.time()} – {end.time()}  "
          f"{duration:.3f} s  {count} results  {count / duration:.2f}/s")
