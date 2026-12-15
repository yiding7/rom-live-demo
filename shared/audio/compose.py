"""Original short stereo-compatible synth cues. Rendered at build time."""
import math, os, struct, sys, wave
rate = 24000
def render(name, notes, decay=.12, gap=.055):
    samples = [0.0]*int(rate*(decay+gap*len(notes)+.02))
    for i,f in enumerate(notes):
        if not f:
            continue
        for j in range(int(rate*decay)):
            t=j/rate
            envelope=min(1,t*120)*(1-t/decay)**2
            phase=math.tau*f*t
            samples[int(i*gap*rate)+j]+=envelope*(math.sin(phase)+.20*math.sin(phase*2.01))
    with wave.open(os.path.join(sys.argv[1], name+'.wav'),'wb') as w:
        w.setparams((1,2,rate,0,'NONE','NONE'))
        w.writeframes(encode(samples))
def encode(samples):
    gain=20500/max(1,max(map(abs,samples)))
    return struct.pack('<%dh'%len(samples),*[int(gain*v) for v in samples])
render('move',[780,1046],.078,.028)
render('row',[330,494,659],.15)
render('ok',[660,990,1320],.23,.069)
render('back',[640,430],.18,.065)
render('launch',[392,494,587,784,988],.32,.06)
render('brand',[196,294,392,494,0,587,784,988,0,0,1175,1568],.52,.112)
render('pop',[1230,1850],.115,.024)
render('miss',[185,123],.2,.08)
render('win',[523,659,784,0,1046,1318,1568],.46,.109)
render('beat',[196,0,392,0,294,370,0,440,330,0,659,0,494,392,440,0],.13,.125)
