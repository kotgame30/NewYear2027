"""Sample original PNGs in place. No image processing, alignment, resampling or edits.
Only valid for the fixed 1280x720 lampTrue camera and Roman's original 757x505 view.
These are screen-space sRGB samples of related surfaces, not physical luminance.
"""
from pathlib import Path as P
from PIL import Image
import argparse,hashlib,json

WINDOWS={
    'centre':((674,303,6),(410,201,4)),
    'diffuser':((645,283,8),(392,189,5)),
    'upright':((706,328,4),(430,216,2)),
    'foot':((704,360,5),(428,236,3)),
    'stone':((559,300,9),(340,199,5)),
    'rail':((680,432,8),(414,280,5)),
    'water':((366,310,15),(222,205,9)),
}
REFERENCE='106009fcb63748075a5de35682c000cc09e676005e7a1088a10c4600c236e2b5'

def sample(path,reference=False):
    sha=hashlib.sha256(path.read_bytes()).hexdigest()
    if reference:assert sha==REFERENCE,'Use the original user-provided image'
    with Image.open(path) as im:
        assert im.size==((757,505) if reference else (1280,720))
        stats={}
        for name,windows in WINDOWS.items():
            x,y,r=windows[int(reference)]
            # Read raw RGB without conversion or colour management.
            rgb=[0,0,0]
            for j in range(y-r,y+r+1):
                for i in range(x-r,x+r+1):
                    for k,v in enumerate(im.getpixel((i,j))[:3]):rgb[k]+=v
            rgb=[v/(2*r+1)**2 for v in rgb]
            stats[name]={'xyRadius':[x,y,r],'sRGB':[round(c,2) for c in rgb],
                         'Yprime':round(sum(v*w for v,w in zip(rgb,(.2126,.7152,.0722))),2)}
        return {'sha256':sha,'size':im.size,'samples':stats}

def check(proof,before,after):
    a=sample(proof/before/'lampTrue.png')
    b=sample(proof/after/'lampTrue.png')
    ref=sample(proof/'User-lantern.png',True)
    result={'W11':a,'D03':b,'reference':ref}
    def y(v,n):return v['samples'][n]['Yprime']
    def rgb(v,n):return v['samples'][n]['sRGB']
    # Preserve a dark, readable edge and a neutral background. Avoid a white wash.
    assert y(b,'centre')-y(a,'centre')>65 and y(b,'centre')-y(b,'upright')>110
    assert y(b,'foot')<65 and abs(y(b,'foot')-y(a,'foot'))<4
    assert y(b,'centre')-y(b,'diffuser')>22 and rgb(b,'centre')[1]-rgb(b,'centre')[2]>35
    assert max(abs(v-w) for v,w in zip(rgb(b,'water'),rgb(a,'water')))<6
    assert max(abs(v-w) for v,w in zip(rgb(b,'centre'),rgb(ref,'centre')))<14
    for name in WINDOWS:print(name,*(f"{key}={y(v,name):.1f}" for key,v in result.items()))
    return result

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('proof',type=P)
    p.add_argument('before')
    p.add_argument('after')
    p.add_argument('--out',type=P)
    a=p.parse_args()
    res=check(a.proof,a.before,a.after)
    if a.out:a.out.write_text(json.dumps(res,indent=2)+'\n','utf8')
