"""Rebuild the four original mono cues using only the standard library."""
from pathlib import Path
from math import exp, sin, pi
import random, wave, struct

rng = random.Random(236)
for name, duration in [('loose', .34), ('wood', .21), ('metal', .42), ('creak', .12)]:
    pcm = bytearray()
    hiss = 0
    for i in range(round(24000 * duration)):
        t = i / 24000
        phase = 2*pi*t
        hiss = .75*hiss + .25*rng.uniform(-1, 1)
        if name == 'loose':
            v = .55*sin(phase*(390-660*t))*exp(-26*t) + hiss*sin(pi*t/duration)**2
        elif name == 'wood':
            v = (.48*sin(phase*135)+.31*sin(phase*302)+hiss)*exp(-23*t)
        elif name == 'metal':
            v = (.25*sin(phase*1821)+.21*sin(phase*2793)+.3*sin(phase*631))*exp(-13*t)+hiss*exp(-30*t)
        else:
            v = (.34*sin(phase*(247+490*t))+.21*sin(phase*571)+hiss)*(.7+.3*sin(phase*38))*sin(pi*t/duration)
        pcm.extend(struct.pack('<h', int(30000*max(-1,min(1,v))*min(1,i/30))))
    with wave.open(str(Path(__file__).parent/'assets'/(name+'.wav')), 'wb') as out:
        out.setparams((1,2,24000,0,'NONE','not compressed'))
        out.writeframes(pcm)
