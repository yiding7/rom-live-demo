"""XEO's original UI cues, synthesized at build time without external samples."""
import math, os, random, struct, sys, wave

rate = 24000

def write(name, samples, peak):
    gain = peak/max(map(abs,samples))
    with wave.open(os.path.join(sys.argv[1], name+'.wav'),'wb') as w:
        w.setparams((1,2,rate,0,'NONE','NONE'))
        w.writeframes(struct.pack('<%dh'%len(samples),*[round(gain*v) for v in samples]))

def render(name, notes, decay, gap, peak):
    samples = [0.0]*(round(rate*decay)+round(rate*gap*(len(notes)-1)))
    for i,f in enumerate(notes):
        if not f:
            continue
        start = round(i*gap*rate)
        for j in range(round(rate*decay)):
            t = j/rate
            # Rounded mallet attack, slight downward pitch bend, damped partials.
            attack = math.sin(math.pi*.5*min(1,t/.014))**2
            envelope = attack*(1-t/decay)**2
            phase = math.tau*f*(t+.00065*(1-math.exp(-t*60)))
            samples[start+j] += envelope*(math.sin(phase)+.085*math.exp(-t*22)*math.sin(phase*2))
    write(name, samples, peak)

def logo():
    # Shell triggers at 250 ms. Follow the two eased turns from 450 to 1650 ms.
    rng = random.Random(720)
    samples = []
    low = mid = air = 0.0
    for i in range(round(1.86*rate)):
        t = i/rate
        u = min(1,max(0,(t-.2)/1.2))
        turns = 2*u*u*(3-2*u)
        speed = 4*u*(1-u)
        # Two soft sweeps of filtered air over a gently swelling open fifth.
        mid += (.09+.12*speed)*(rng.uniform(-1,1)-mid)
        low += .032*(mid-low)
        air += .23*(mid-low-air)
        swell = speed*(.70-.30*math.cos(math.tau*turns))
        v = swell*(.54*air+.13*math.sin(math.tau*146.83*t+.45*turns)
                   +.085*math.sin(math.tau*220*t+.7*turns))
        # Resolve to D major as the ring expands. Leave room before the lobby fades in.
        for start,hz,level in ((1.30,146.83,.20),(1.34,293.66,.16),(1.38,369.99,.115),(1.40,440,.084)):
            x = t-start
            if x>0:
                env = math.sin(math.pi*.5*min(1,x/.060))**2*(1-x/(1.86-start))**2
                v += level*env*math.sin(math.tau*hz*x)
        samples.append(v)
    write('brand',samples,5400)

# Navigation stays below confirmation, even when repeatedly paging through cards.
render('move',[330],.092,0,4300)
render('row',[247,330],.135,.047,5250)
render('ok',[294,440],.19,.070,6200)
render('back',[330,220],.16,.055,5100)
logo()
if "--navigation" not in sys.argv:
    render('launch',[220,294,370,440],.31,.072,7600)
    render('pop',[494,740],.12,.034,9400)
    render('miss',[185,123],.21,.08,8800)
    render('win',[294,370,440,0,554,659,740],.44,.11,10400)
    render('beat',[196,0,392,0,294,370,0,440,330,0,659,0,494,392,440,0],.125,.125,8800)
