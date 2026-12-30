"""Cut the four original paired Sound takes into eight independently timed UI events."""
from build import src,stage
import numpy as np
import soundfile as sf

raw=stage/'Scene10'/'sound'
dest=src/'scene10'/'cues'
dest.mkdir(exist_ok=True)
rate=48000
def size(t):return int(round(t*rate))
def ramp(x,ms):
    n=size(ms/1000);x[:n]*=np.linspace(0,1,n)[:,None];x[-n:]*=np.linspace(1,0,n)[:,None]
def add(w,start,source,a,b,gain=1,speed=1):
    part=source[size(a):size(b)].copy()
    ramp(part,10)
    if speed!=1:
        steps=np.arange(0,len(part)-1,speed)
        part=np.array([np.interp(steps,np.arange(len(y)),y) for y in part.T]).T
    i=size(start)
    w[i:i+len(part)]+=gain*part[:len(w)-i]
def export(w,name):
    x=w.copy()
    # Very short transients stay clear while the quieter tails remain audible.
    loud=max(np.std(z)for z in np.array_split(x,len(x)//4800))
    x*=min(.17/loud,.84/np.max(np.abs(x)))
    x=.92*np.tanh(x*1.12)
    ramp(x,55)
    path=dest/('volume_'+name+'.ogg')
    sf.write(path,x,rate,format='OGG',subtype='VORBIS')
    y,s=sf.read(path)
    assert s==rate and y.shape==x.shape and np.max(np.abs(y))<.96
    print(name,len(y)/rate,round(np.abs(y).max(),3),round(np.std(y),4))
    return y
def blank(seconds):return np.zeros((size(seconds),2))
def main():
    files=sorted(raw.glob('*.wav'),key=lambda f:f.stat().st_size)
    assert len(files)==4
    takes=[]
    for f,seconds in zip(files,[8.2,8.9,9.3,10.2]):
        assert f.with_suffix('.dat').stat().st_size>50000
        x,r=sf.read(f)
        assert r==rate and x.shape==(size(seconds),2)
        takes.append(x)
    for i,name in enumerate(['uncommon','rare','epic','legendary']):
        a=blank([3.35,3.90,4.05,4.55][i]);b=blank([4.2,4.35,4.6,5][i])
        x=takes[i]
        if i==0:
            add(a,.01,x,.10,.55,.69)
            add(a,.33,x,.52,2.38,8,.83)
            add(a,.83,x,5.21,6.45,.42,1.22)
            add(a,1.86,x,.65,2.19,3.7,1.34)
            add(b,0,x,3.96,7.88,1)
            add(b,.22,x,.49,2.34,6,1.29)
            add(b,1.96,x,.66,2.3,3.2,1.22)
        elif i==1:
            for start,speed in [(.05,.81),(.49,.95),(1,1.13)]:add(a,start,x,.172,.51,.5,speed)
            add(a,1.32,x,.53,2.42,1.48,.91)
            add(a,1.7,x,6.17,7.53,.71,.83)
            add(b,.06,x,.51,1.76,.49,1.03)
            add(b,.86,x,5.34,8.8,.91,.96)
            add(b,1.41,x,.57,2.53,.64,.71)
        elif i==2:
            add(a,0,x,.0,4.05,.95,1.019)
            add(b,0,x,4.64,9.3,1)
            add(b,1.74,x,.06,.653,.41,1.21)
        else:
            add(a,.035,x,0,4.59,1,.97)
            add(b,0,x,5.18,10.2,1,.998)
        # Shared foley cut from the soft paper section, before the heartbeat.
        if i!=0:add(b,.12,takes[0],3.983,4.87,1.88,.97)
        for t,clip in [('get',a),('read',b)]:
            export(clip,name+'_'+t)
if __name__=='__main__':main()
