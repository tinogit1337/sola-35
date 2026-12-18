"""Render a pair of damped shutter curtains and a quiet felt stop."""
import math, random, wave, struct
random.seed(35)
rate=48000
samples=[0.0]*int(rate*.32)
def curtain(at,gain,pitch):
    low=body=air=0
    start=round(rate*at)
    for i in range(len(samples)-start):
        t=i/rate
        n=random.uniform(-1,1)
        low+=.032*(n-low)
        body+=.26*(n-body)
        air+=.50*(n-air)
        def decay(ms):
            return math.exp(-1000*t/ms)
        def ring(hz,ms):
            return math.sin(math.tau*hz*pitch*(t+.0016*(1-decay(9))))*decay(ms)
        thump=.42*ring(214,17)+.20*ring(401,11)+.085*ring(754,8)
        tick=.12*ring(1360,4)+.065*ring(2285,3)+.50*(air-body)*decay(6)
        brush=.64*(body-low)*decay(15)+.37*low*decay(28)
        samples[start+i]+=gain*(1-decay(.64))*(thump+tick+brush)
curtain(.001,.88,1.14)
curtain(.013,.18,1.52)
curtain(.061,1,.87)
curtain(.077,.16,.71)
for i in reversed(range(1,len(samples))):
    samples[i]+=samples[i-1]*.42
peak=max(map(abs,samples))
with wave.open('app/src/main/res/raw/shutter.wav','wb') as out:
    out.setparams((1,2,rate,0,'NONE','NONE'))
    out.writeframes(b''.join(struct.pack('<h',round(23500*x/peak)) for x in samples))
