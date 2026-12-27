"""Sample the unedited in-game glass. No photograph is written or required at runtime.
The optional external still is the user's supplied lamp reference. We report only
statistics for its front window, never include the picture in the package.
"""
from photometry import LAB,shot
from pathlib import Path
import json,numpy as np,subprocess,sys

PERCENTILES=(25,50,90,96,99)
WINDOWS={'tallow':(593,236,721,411),'paper':(579,326,688,399)}

def stats(pixels):
    return np.percentile(pixels.reshape(-1,3),PERCENTILES,axis=0).round().astype(int).tolist()

def inspect(ff,tag,key):
    lit,pos,bright=shot(ff,tag,key,'on')
    dark,again,base=shot(ff,tag,key,'off')
    assert pos==again and (lit-dark).min()>=-1
    x,y,x1,y1=WINDOWS[key]
    # Define the sample on the unlit materials only. The bridle and frame are
    # excluded from the glass even when an effect brightens them.
    r,g,b=dark[y:y1,x:x1].transpose(2,0,1)
    panes=(r>=110)&(g>=82)&(b>=39)&(g>=r*.69)&(g<=r*.94)&(b>g*.39)&(b<g*.65)
    frame=(r<60)&(g<35)
    n,m=int(panes.sum()),int(frame.sum())
    assert n>1600 and m>700,(key,n,m)
    warm=stats(lit[y:y1,x:x1][panes])
    bar=stats(lit[y:y1,x:x1][frame])
    # Red and green retain a warm contrast against both the frame and the unlit material.
    assert warm[1][0]>warm[1][1]>warm[1][2]
    assert warm[1][1]>bar[1][1]+76
    return dict(view=key,lit=bright,unlit=base,count=n,frameCount=m,rectangle=WINDOWS[key],
        window=warm,original=stats(dark[y:y1,x:x1][panes]),surround=bar)

def sample(ff,tag,ref=None):
    if ref:
        data=subprocess.check_output([ff,'-v','error','-i',ref,'-f','rawvideo','-pix_fmt','rgb24','-'])
        target=stats(np.frombuffer(data,dtype=np.uint8).reshape((505,757,3))[185:220,380:423])
    else:
        target=[[207,180,141],[228,193,146],[255,217,153],[255,225,156],[255,230,157]]
    record=dict(tag=tag,percentiles=PERCENTILES,reference=target,samples=[])
    for key in WINDOWS:
        s=inspect(ff,tag,key)
        print(key,'glass median / highlight',s['window'][1],s['window'][3],'frame median',s['surround'][1])
        record['samples'].append(s)
    print('Reference glass median / highlight',target[1],target[3])
    dest=LAB/'verified'/('glass-'+tag+'.json')
    dest.write_text(json.dumps(record,indent=2)+'\n','ascii')
    return record
if __name__=='__main__':sample(*sys.argv[1:])
