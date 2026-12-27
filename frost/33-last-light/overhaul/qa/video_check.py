"""Read the actual recording and the simultaneous Minecraft PNGs. Never modify originals."""
from pathlib import Path as P
import argparse, sys, json, subprocess as sp
from reel import Film, sha, FPS
import numpy as np
from PIL import Image

def check(lab,tag):
    folder=lab/'proof'/tag
    take=Film(folder)
    ff=lab/'ffmpeg.exe'
    cases=({'model-snap','model-glazier','lampTrue','garden','vault','apex','ignition','sunbeam'}
           if take.tour else {'done-stairs','action-petal1','keeper-glass','action-heat','action-valve',
                               'action-vent','action-mirror2','duel-1','duel-2','done-boss'})
    if take.meta['mode'].startswith('tourtactics'):
        cases={'stroke-14','ray-24','shard-28','strike-23','silver-26','facet-33'}
    if take.meta['mode']=='tourvignetteanglesfilm':
        cases=set(take.scenes)
        assert len(cases)==17 and {b-a for a,b in take.scenes.values()}=={90}
    proof={}
    # Each shot is written to the same filename on a retry. The saved PNG therefore
    # corresponds to the last occurrence in the journal.
    for key,pos in {key:f for f,key in take.points}.items():
        if key not in cases:continue
        assert 0<=pos<take.frames
        ref=np.asarray(Image.open(folder/(key+'.png')).convert('RGB')).astype(np.int16)
        raw=sp.check_output([ff,'-v','error','-nostdin','-threads','2','-ss',str(pos/FPS),'-i',take.movie,
            '-vframes','1','-filter_threads','1','-pix_fmt','rgb24','-f','rawvideo','-'])
        dec=np.frombuffer(raw,'u1').reshape(ref.shape)
        errors=[round(float(np.abs(ref-r).mean()),4) for r in (dec,dec[::-1,:,:],dec[:,:,::-1])]
        proof[key]=dict(frame=pos,meanAbsError=errors[0],flipped=errors[1],bgr=errors[2],sha256=sha(folder/(key+'.png')))
        print(key,pos,errors,flush=True)
    assert len(proof)>=5
    if take.meta['mode'] in ('tourvignetteanglesfilm','tourtacticsanglesfilm'):assert set(proof)==cases
    assert all(v['meanAbsError']<7.5 and v['meanAbsError']<min(v['flipped'],v['bgr']) for v in proof.values()),'inspect video colour or timing'
    doc=dict(samples=proof,frames=take.frames,fps=FPS,sha256=sha(take.movie))
    (folder/'video-check.json').write_text(json.dumps(doc,indent=2)+'\n','utf8')
    print('PASS video colour, orientation and timestamps',tag,len(proof),'samples')
if __name__=='__main__':check(P(sys.argv[1]),sys.argv[2])
