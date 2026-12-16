"""Original mono foley. Generate only the cues used by this title."""
import math
from pathlib import Path
import random
import struct
import sys
import wave

out=Path(sys.argv[1])
rng=random.Random(712)
rate=24000
tau=math.tau

def start(seconds):
    global samples
    samples=[0.0]*round(seconds*rate)

def save(name):
    # A soft limiter leaves space for simultaneous game cues.
    gain=1.9/max(map(abs,samples))
    pcm=[round(27600*math.tanh(gain*v)) for v in samples]
    with wave.open(str(out/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,0,'NONE','NONE'))
        w.writeframes(struct.pack('<%dh'%len(pcm),*pcm))

def tone(at,freq,decay,amp,drop=0,attack=.001):
    for i in range(round(at*rate),len(samples)):
        t=i/rate-at
        phase=t*freq+drop*.035*(1-math.exp(-t/.035))
        samples[i]+=amp*min(1,max(0,t)/attack)*math.exp(-t/decay)*math.sin(tau*phase)

def air(at,duration,low,high,amp,attack=.03,sweep=0):
    # Swept band of noise with a smooth attack and a longer turbulent tail.
    a=b=0.
    for i in range(round(at*rate),min(len(samples),round((at+duration)*rate))):
        u=max(0,(i/rate-at)/duration)
        f=1+sweep*u
        v=rng.uniform(-1,1)
        a+=(v-a)*min(1,tau*low*f/rate)
        b+=(v-b)*min(1,tau*high*f/rate)
        env=min(1,u/attack)**1.5*(1-max(0,u-attack)/(1-attack))**2
        samples[i]+=amp*env*(b-a)

def impact(at,root,volume):
    tone(at,root,.069,volume,root*.72)
    tone(at,root*2.35,.041,volume*.42,root*.4)
    air(at,.063,250,3500,volume*.7)

def pin(at,pitch,amp):
    air(at,.038,550,3800,amp*.95)
    for freq,vol,decay in [(348,.6,.052),(690,.55,.046),(1355,.38,.03),(2290,.22,.026)]:
        tone(at,freq*pitch,decay,amp*vol,46)

def laces(at,amp):
    air(at,.32,620,3800,amp,.24,-.52)
    for i in range(17):
        t=at+.046+i*.006+rng.uniform(0,.003)
        air(t,.029,1400,3900,amp*.53,.08)
        tone(t,rng.uniform(1050,2100),.008,amp*.048,-130)

if sys.argv[2]=='hoop-rush':
    start(.56)
    impact(.008,128,.37)
    air(.015,.32,210,1350,1.75,.39,1.8)
    air(.102,.39,490,3500,1.05,.15,-.72)
    tone(.035,920,.115,.17,-690,.079)
    tone(.146,340,.087,.065,620,.02)
    save('shoot')
    start(.71)
    impact(.002,186,.72)
    for f,a,d in [(482,.42,.11),(878,.51,.145),(1229,.27,.10),(1943,.22,.18),(2783,.11,.09)]:
        tone(.003,f,d,a,13)
        tone(.039,f*1.009,d,.32*a)
    save('rim')
    start(.58)
    impact(.002,98,1.)
    for f,a in [(178,.48),(267,.36),(413,.22),(1348,.069)]:tone(.002,f,.105,a,9)
    air(.017,.12,400,2500,.55)
    save('board')
    start(.4)
    impact(.001,112,.82)
    tone(.003,171,.055,.48,68)
    save('bounce')
    start(.46)
    laces(.003,1)
    save('net')
    start(.74)
    air(.001,.16,320,1650,.62,.31,1.2)
    laces(.042,1.4)
    impact(.123,164,.20)
    for i,f in enumerate([1174.66,1760,2349.32]):
        tone(.175+i*.052,f,.103,.12,0,.007)
    save('swish')
elif sys.argv[2]=='strike-club':
    start(.47)
    air(.002,.23,130,1250,.9,.34)
    impact(.075,78,1)
    impact(.158,108,.28)
    save('wood')
    start(1.12)
    air(0,1.12,60,560,.9,.44)
    # Integer cycles per loop, with amplitude modulated by contact with lane boards.
    for i in range(len(samples)):
        t=i/len(samples)
        samples[i]+=(.77+.16*math.sin(tau*12*t)+.07*math.sin(tau*21*t))*(
            .13*math.sin(tau*87*t)+.085*math.sin(tau*144*t)+.045*math.sin(tau*199*t))
    for i in range(1,11):impact(i*.095+rng.random()*.026,95,.046)
    save('roll')
    start(.67)
    impact(.001,106,.84)
    for i,t in enumerate([.001,.021,.044,.078,.111,.168,.194,.285,.338]):
        pin(t,rng.uniform(.74,1.44),.92*math.exp(-t*5))
    save('pins')
    start(.34)
    for t in [.002,.046,.12]:pin(t,rng.uniform(.8,1.6),math.exp(-t*8))
    save('clack')
    start(.69)
    for i,t in enumerate([.003,.097,.165,.237,.302,.346]):
        impact(t,91+6*i,.82**i)
        tone(t,362,.095,.29*.8**i,-84)
    air(.004,.62,120,1340,.6)
    save('gutter')
else:
    raise ValueError("Unknown court")
