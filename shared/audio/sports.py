"""Maintainer tool. Trim Freesound HQ MP3 previews, named <id>.mp3. APK builds use the checked-in clips."""
import array
import math
from pathlib import Path
import subprocess
import sys
import wave

RATE = 24000
# Original recording, start in seconds, duration, high-pass Hz, peak dBFS.
CLIPS = {
    "hoop-rush": {
        "shoot": (381410, 4.635, .185, 430, -8),
        "rim": (450722, 2.908, .420, 180, -6),
        "board": (450722, .540, .510, 65, -5),
        "bounce": (381410, 3.352, .380, 52, -5),
        "net": (381410, 7.175, .465, 300, -6),
        "swish": (381410, .150, .427, 320, -5),
    },
    "strike-club": {
        "wood": (128969, .018, .520, 45, -5),
        "roll": (128969, .620, 2.86, 58, -8),
        "pins": (82358, 2.376, 1.195, 110, -5),
        "clack": (82358, 11.205, .250, 230, -8),
        "gutter": (82358, 4.318, .485, 75, -7),
    }
}

def trim(folder, dest, name, source, start, duration, cutoff, peak):
    pcm = array.array("h", subprocess.check_output([
        "ffmpeg", "-v", "error", "-i", folder / f"{source}.mp3", "-ss", str(start), "-t", str(duration),
        "-af", f"highpass=f={cutoff}", "-ac", "1", "-ar", str(RATE), "-f", "s16le", "-"]))
    if sys.byteorder != "little":
        pcm.byteswap()
    if abs(len(pcm)-duration*RATE)>2:
        raise ValueError(f"Missing audio in {source}")
    if name == "roll":
        # Equal-power overlap joins two non-periodic stretches of lane rumble.
        n = RATE//8
        for i in range(n):
            phase = math.pi*.5*i/(n-1)
            pcm[i] = round(pcm[i-n]*math.cos(phase)+pcm[i]*math.sin(phase))
        del pcm[-n:]
    else:
        for i, sample in enumerate(pcm):
            fade = min(1, i/(RATE*.004), (len(pcm)-1-i)/(RATE*.055))
            pcm[i] = round(sample*fade*fade*(3-2*fade))
    gain = 32767*10**(peak/20)/max(map(abs,pcm))
    samples = array.array("h", (round(s*gain) for s in pcm))
    if sys.byteorder != "little":
        samples.byteswap()
    with wave.open(str(dest / (name+".wav")), "wb") as output:
        output.setparams((1,2,RATE,0,"NONE","NONE"))
        output.writeframes(samples.tobytes())

if __name__ == "__main__":
    for game, clips in CLIPS.items():
        assets = Path(__file__).resolve().parents[2]/"games"/game/"assets"
        assets.mkdir(exist_ok=True)
        for name, spec in clips.items():
            trim(Path(sys.argv[1]),assets,name,*spec)
