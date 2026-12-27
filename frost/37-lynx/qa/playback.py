"""Independent decode checks at the original 20 Hz clock.
The video sample for each reached point and inventory must agree with the
original uncompressed client picture. Each cue must be audible at its own
timestamp, including the release of a lever on the last tick of a chapter.
"""
from common import *
from movie import FF,SR,S,FPS,sounds,events
from replay import output,checksum
from PIL import Image
import numpy as np
from telemetry import source
import re,collections

def verify(track):
    meta=json.loads(track.with_suffix('.json').read_bytes())
    tag=meta['tag']
    root=RUN/tag
    info=json.loads((root/'journey.json').read_bytes())
    assert meta['sha256']==checksum(track)
    assert info['sha256_log']==meta['source']
    assert meta['frames']==info['end']-99
    def ff(*args):return sp.check_output([FF,'-nostdin','-v','error','-xerror','-threads','2',*args],
                                         creationflags=sp.CREATE_NO_WINDOW)
    sample=ff('-i',track,'-map','0:a:0','-vn','-ar',str(SR),'-ac','1','-f','f32le','pipe:1')
    audio=np.frombuffer(sample,dtype='float32')
    pad=len(audio)-S*meta['frames']
    peak=float(np.max(np.abs(audio)))
    assert np.isfinite(audio).all() and 0<=pad<1024 and .05<peak<=1.,(peak,pad)
    bank=sounds()
    start={P(c['file']).stem:c['begin']for c in meta['chapters']}
    markers=events(tag)
    assert len(markers)==len(meta['cues'])==sum(info['recorded_audio_events'].values())
    by=collections.defaultdict(list)
    for (scene,index,key,r),(frame,name)in zip(markers,meta['cues']):
        assert key==name and index+start[scene]==frame
        u=bank[key]
        speed=.95 if key=='gears'else 1.
        if key=='detent'and scene in ('play-echo1','play-echo2','play-echo3'):
            speed=.96+.115*int(scene[-1])
        v=np.interp(np.arange(0,len(u),speed),np.arange(len(u)),u).astype('float32')
        y=audio[frame*S:frame*S+len(v)]
        v=v[:len(y)]
        energy=np.sum(y*y)
        coefficient=(y*v).sum()/np.sqrt((v*v).sum()*energy)
        assert energy>0 and coefficient>.05,(frame,key,energy,coefficient)
        by[key].append(round(float(coefficient),4))
    results=dict(cues=len(markers),files=len(by),peak=round(peak,5),
                 audio_samples=len(audio),aac_padding=pad,same_time_correlations=dict(by))
    del sample,audio
    def match(frame,original):
        with Image.open(root/original)as f:
            a=np.asarray(f.convert('RGB')).astype('int16')
        b=ff('-ss',str(frame/FPS),'-i',track,'-map','0:v:0','-frames:v','1','-pix_fmt','rgb24','-f','rawvideo','pipe:1')
        b=np.frombuffer(b,dtype='uint8').reshape(a.shape)
        mae=float(np.abs(b-a).mean())
        assert mae<7.5,(frame,original,mae)
        return dict(image=original,frame=frame,mae=round(mae,4))
    photos=[];menus=[]
    ticks=list(map(int,re.findall(r'^LYS (\d+) \w+ LOOT',source(tag),re.M)))
    for i,c in enumerate(meta['chapters']):
        key=c['key']
        entry=info['route'][key]
        photos.append(match(entry['tick']-100,f'{i:02}-{key}.png'))
        source_key='basin_cache_v1' if key=='floe' else key
        if source_key in info['screens_opened']:
            menus.append(match(ticks.pop(0)-100,'menu-'+str(i+1)+'.png'))
    assert not ticks and len(photos)==len(info['route'])and len(menus)==len(info['screens_opened'])
    worst=max(r['mae'] for r in photos+menus)
    proof=dict(tag=tag,sha256=meta['sha256'],chapters=photos,inventories=menus,max_mae=worst,audio=results)
    (root/'playback.json').write_text(json.dumps(proof,indent=2)+'\n','ascii')
    print('PASS',tag,len(photos),'landmarks',len(menus),'menus, worst MAE',worst,len(markers),'decoded SFX')
if __name__=='__main__':
    for name in sys.argv[1:]:verify(output({'main':False,'alt':True}[name]))
