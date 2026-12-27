"""Trim the two original Foley takes; export positional mono Vorbis.
Usage: python foley.py ffmpeg.exe theatre-18.wav theatre-13.8.wav"""
import json,subprocess,sys,wave,io
import numpy as np
from pathlib import Path
out=Path(__file__).resolve().parents[2]/'theatre/resources/assets/frosttheatre'
sounds=out/'sounds'
sounds.mkdir(exist_ok=True)
events={}
def read(path):
    with wave.open(str(path)) as src:
        assert src.getnchannels()==2 and src.getframerate()==48000 and src.getsampwidth()==2
        return np.frombuffer(src.readframes(src.getnframes()),dtype='<i2').reshape(-1,2).mean(axis=1)
a,b=map(read,sys.argv[2:])
def cut(source,start,end,speed=1.,fade=.052):
    ts=np.arange(start*48000,end*48000,speed)
    data=np.interp(ts,np.arange(len(source)),source)
    n=int(min(len(data)*.4,fade*48000))
    data[:96]*=np.linspace(0,1,96)
    data[-n:]*=np.linspace(1,0,n)
    return data/max(abs(data))
def save(name,*layers):
    y=np.zeros(max(int(t*48000)+len(clip) for t,mix,clip in layers))
    for t,mix,clip in layers:
        i=int(t*48000);y[i:i+len(clip)]+=mix*clip
    data=np.asarray(np.round(y*23800/max(abs(y))),dtype='<i2')
    subprocess.run([sys.argv[1],'-loglevel','error','-y','-f','s16le','-ac','1','-ar','48000','-i','pipe:0','-ar','32000','-c:a','libvorbis','-q:a','5',sounds/(name+'.ogg')],input=data.tobytes(),check=True)
    events[name]={'sounds':['frosttheatre:'+name]}
    print(name,len(y)/48000)
save('iris',(0,1,cut(a,.079,.81)),(.04,.44,cut(b,10.25,10.88,1.22)))
save('shutter',(0,1,cut(a,2.035,2.93,.89)))
save('rag',(0,1,cut(a,3.985,4.396,1.24)),(.02,.55,cut(a,9.98,10.43,1.45)))
save('reel',(0,1,cut(a,5.235,6.14,1.56)),(.405,.79,cut(a,.08,.54,1.44)))
save('breath',(0,1,cut(a,7.738,9.54,1.21)))
save('velvet',(0,1,cut(a,9.971,11.02,.92)),(.41,.44,cut(b,9.13,9.95,1.45)))
save('latch',(0,1,cut(a,13.964,14.4)),(.035,.31,cut(a,.09,.43,.83)))
save('flyrail',(0,1,cut(a,14.495,16.33,.81,.19)))
save('draft',(0,1,cut(b,0,7.05,.94,.88)))
save('chatter',(0,1,cut(b,7.17,8.48)))
save('flight',(0,1,cut(b,9.135,10.1,.98)))
save('strand',(0,1,cut(a,.08,.47,1.34)),(.025,.69,cut(b,10.225,10.86,.79)))
(out/'sounds.json').write_text(json.dumps(events,indent=2,ensure_ascii=False)+'\n','utf8',newline='\n')
