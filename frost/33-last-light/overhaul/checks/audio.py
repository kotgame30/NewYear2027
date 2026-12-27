"""Decode the actual jar files with the local FFmpeg build, check levels and localisation."""
from pathlib import Path
import numpy as np
import sys, zipfile, subprocess as sp, json, hashlib, re

def measure(ff,jar):
    result={};heard=set()
    with zipfile.ZipFile(jar) as src:
        base='assets/fwnocturne/'
        def obj(name):return json.loads(src.read(base+name+'.json'))
        captions=[obj('lang/'+lang) for lang in ('ru_ru','en_us')]
        cues=obj('sounds')
        assert len(cues)==16
        for key,row in cues.items():
            assert row['sounds']==['fwnocturne:'+key]
            assert all(len(loc[row['subtitle']])>=6 for loc in captions)
            raw=src.read(base+'sounds/'+key+'.ogg')
            assert raw[:4]==b'OggS'
            header=raw.index(b'\x01vorbis')+11
            assert raw[header]==1
            hz=int.from_bytes(raw[header+1:header+5],'little')
            assert hz==44100
            buf=sp.check_output([ff,'-v','error','-i','pipe:0','-f','f32le','pipe:1'],input=raw)
            digest=hashlib.sha256(buf).hexdigest()
            assert digest not in heard
            heard.add(digest)
            y=np.frombuffer(buf,dtype='<f4')
            duration=len(y)/hz
            peak=float(np.max(np.abs(y)))
            level=20*np.log10(float(np.sqrt(np.mean(y*y))))
            assert .32<duration<5 and peak<.999 and -39<level<-8,(key,peak,level)
            assert np.isfinite(y).all() and abs(float(np.mean(y)))<.02 and abs(y[-1])<.01
            result[key]={'seconds':round(duration,4),'peak':round(peak,5),'rmsDBFS':round(level,2),'mono':True,'hz':hz}
    return result
if __name__=='__main__':
    data=measure(*sys.argv[1:3])
    print("SFX PASS",len(data),"unique mono effects, both subtitle sets, peak",max(f['peak'] for f in data.values()))
    if len(sys.argv)>3:Path(sys.argv[3]).write_text(json.dumps(data,indent=2)+'\n','utf8')
    for log in sys.argv[4:]:
        events=re.findall(r'^D03 SFX \d+ \d+ (\w+) .+resolved=(true|false)',Path(log).read_text('utf8',errors='replace'),re.M)
        assert events and all(e=='true' for k,e in events)
        seen={k for k,e in events}
        print(log,'resolved',len(events),'events,',len(seen),'cues, absent',set(data)-seen)
