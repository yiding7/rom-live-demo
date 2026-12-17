"""Violet Drift — original XEO lobby score. No recordings, samples or external MIDI.
16 bars of 4/4 at 96 BPM, rendered as one circular 24 kHz mono buffer.
"""
from array import array
from math import exp, sin, tau, tanh
from pathlib import Path
from random import Random
import sys
import wave

RATE = 24000
BEAT = RATE*60//96
N = 64*BEAT
rng = Random(9407)
music = [0.0]*N
keys = [0.0]*N

def note(beat, midi, beats, level, voice):
    start = round(beat*BEAT)
    length = round(beats*BEAT)
    step = tau*440*2**((midi-69)/12)/RATE
    attack = {'pad':.48, 'bass':.025, 'keys':.018, 'lead':.024}[voice]
    target = music if voice=='bass' else keys
    for i in range(length):
        t = i/RATE
        p = step*i
        amp = level*min(1,t/attack)
        if voice=='pad':
            amp *= min(1,(length-i)/RATE/.95)
            sample = .52*sin(p*.9984)+.48*sin(p*1.0016)
        elif voice=='bass':
            amp *= (1-i/length)**.75
            sample = sin(p)+.34*sin(2*p)+.07*sin(3*p)
        else:
            amp *= (1-i/length)**2
            # Felt keys with a gently decaying tine and a soft chorus on the melody.
            sample = sin(p+.24*exp(-5*t)*sin(2*p))+.12*sin(2*p)
            if voice=='lead':
                sample = .74*sample+.26*sin(1.003*p)
        target[(start+i)%N] += amp*sample

def drum(beat, kind, level):
    start = round(beat*BEAT)
    length = int(RATE*(.28 if kind=='kick' else .14))
    low = mid = 0
    for i in range(length):
        t = i/RATE
        if kind=='kick':
            v = sin(tau*(67*t+1.85*(1-exp(-36*t))))*exp(-16*t)
        else:
            # Filtered noise for a brushed rim and a quiet shaker.
            white = rng.uniform(-1,1)
            low += .20*(white-low)
            mid += .62*(white-mid)
            v = (mid-low)*exp(-38*t) if kind=='hat' else (low+.22*sin(tau*192*t))*exp(-26*t)
        music[(start+i)%N] += level*v*min(1,t/.005)*min(1,(length-i)/240)

# Bass and close upper voicings. The second pass changes the approach back to G.
chords = [
    (43, (54,59,62,69)), (42, (52,57,61,66)), (40, (55,59,62,66)), (45, (55,59,61,66)),
    (38, (54,57,61,64)), (47, (54,57,62,66)), (40, (55,59,62,69)), (45, (55,59,62,64)),
    (43, (54,59,62,69)), (42, (52,57,61,66)), (40, (55,59,62,66)), (45, (55,59,61,66)),
    (38, (54,57,61,64)), (42, (52,57,61,66)), (47, (54,57,61,62)), (45, (55,59,62,64))
]
for bar,(root,chord) in enumerate(chords):
    b = bar*4
    for j,pitch in enumerate(chord):
        note(b-.18, pitch, 5.22, .045, 'pad')
        note(b+.018*j, pitch, 2.65, .097-.009*j, 'keys')
    note(b, root, 2.35, .195, 'bass')
    note(b+2.55, root+7 if bar%4!=3 else root+12, 1.16, .107, 'bass')
    note(b+1.56, chord[1], 1.1, .069, 'keys')
    note(b+2.54, chord[2], 1.48, .082, 'keys')
    if bar%4!=3:
        note(b+3.53, chord[3], .93, .052, 'keys')
    drum(b,'kick',.148)
    if bar%4!=3: drum(b+2.54,'kick',.091)
    if bar not in (0,15):
        for off in (1.02,3.02): drum(b+off,'rim',.116)
        for off in (.56,1.56,2.56,3.56): drum(b+off,'hat',rng.uniform(.029,.057))

# Short call and response with two bars of space before the loop returns.
for beat,pitch,duration in [
    (1,71,1.2),(1.54,74,2.3),(3,69,1.6),(5.56,66,1.7),(6.5,64,1.8),
    (9,67,1.1),(9.56,71,1.6),(11,66,2.3),(13.54,64,1.2),(14,61,2.2),
    (18.54,69,1.6),(19.5,73,1.4),(20.54,71,2.4),(23,66,1.3),
    (25,64,1.3),(26,67,1.1),(26.56,69,2.2),(29,64,2.5),
    (33,71,1.2),(33.54,74,1.7),(34.55,76,1.5),(35.54,73,1.6),(37.5,69,2.6),
    (40.54,67,1.4),(41.54,71,1.4),(42.56,74,1.9),(44.55,73,2.2),(47,69,1.7),
    (49.54,66,2),(51,64,1.8),(53,61,1.5),(54.55,64,1.4),(56,66,2.8),(58.54,62,2.2)
]:
    note(beat,pitch,duration,.136,'lead')

# Wrap releases and echoes into the start, including the last bar's pad.
for i,v in enumerate(keys):
    music[i] += v+.18*keys[i-3*BEAT//4]+.09*keys[i-3*BEAT//2]+.065*keys[i-3023]
pcm = array('h',(round(25300*tanh(1.10*v)) for v in music))
if sys.byteorder!='little': pcm.byteswap()
with wave.open(str(Path(sys.argv[1])/'lobby.wav'),'wb') as out:
    out.setparams((1,2,RATE,0,'NONE','NONE'))
    out.writeframes(pcm.tobytes())
