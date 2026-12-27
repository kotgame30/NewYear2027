"""Audit 1:1 screenshots against the untouched local reference. Read-only PNG sampling.
The optional area screenshot is captured by GlassQA at the same instant as its full frame.
No image registration, colour correction or replacement of game pixels is performed.
"""
from pathlib import Path as P
import argparse,hashlib,json,re,statistics
from PIL import Image

REFERENCE='106009fcb63748075a5de35682c000cc09e676005e7a1088a10c4600c236e2b5'
WINDOWS={'glass':(410,201,4),'side':(395,190,5),'post':(430,216,2),
         'foot':(428,236,3),'rail':(414,280,5),'water':(222,205,9),
         'distant':(552,115,2),'copper':(510,209,5)}
# Dark-to-light or light-to-dark steps crossing the upright, glass and water boundaries.
# Axis, location along axis, fixed transverse coordinate and direction of change.
EDGES=[('x',308,140,1),('x',315,425,1),('x',361,192,-1),('x',372,192,1),
       ('x',436,192,1),('x',457,192,-1),('x',362,218,-1),('x',373,218,1),
       ('x',438,218,1),('x',460,218,-1),('y',159,398,1),('y',177,398,1),
       ('y',226,398,-1),('y',246,398,1),('y',257,398,-1),('y',286,640,-1)]
def digest(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def luma(rgb):return sum(a*b for a,b in zip(rgb,(.2126,.7152,.0722)))
def sample(path,wide=None):
    with Image.open(path) as im:
        assert im.size==(757,505)
        if wide:
            with Image.open(wide) as viewport:
                assert viewport.size==(1280,720) and im.mode==viewport.mode
                for j in range(505):
                    for i in range(757):
                        assert im.getpixel((i,j))==viewport.getpixel((375+i,101+j))
        def avg(x,y,r):
            rgb=[0,0,0]
            for j in range(y-r,y+r+1):
                for i in range(x-r,x+r+1):
                    for k,v in enumerate(im.getpixel((i,j))[:3]):rgb[k]+=v
            return [round(v/(2*r+1)**2,2) for v in rgb]
        pixels={}
        for name,(x,y,r) in WINDOWS.items():
            rgb=avg(x,y,r)
            pixels[name]=dict(sRGB=rgb,signal=round(luma(rgb),2),xyRadius=[x,y,r])
        edges=[]
        for axis,pos,c,sgn in EDGES:
            def at(k):return luma(im.getpixel((k,c) if axis=='x' else (c,k)))
            chosen=max(range(pos-4,pos+5),key=lambda k:(sgn*(at(k)-at(k-1)),-abs(k-pos)))
            edges.append(chosen)
        return dict(samples=pixels,edges=edges,sha256=digest(path),viewport=digest(wide) if wide else None)
def check(proof,before,after,take):
    ref=proof/'User-lantern.png'
    assert digest(ref)==REFERENCE
    assert take in ('alignMain','alignCheck','alignInner')
    def camera(folder):
        row=re.findall('^D03 ALIGN '+take+' (.+)$',(folder/'run.log').read_text('utf8',errors='replace'),re.M)
        assert len(row)==1 and 'region=375,101,757,505' in row[0]
        return row[0]
    assert camera(proof/before)==camera(proof/after)
    a,b=[sample(proof/t/('view-'+take+'.png'),proof/t/(take+'.png')) for t in (before,after)]
    r=sample(ref)
    report=dict(W11=a,D03=b,reference=r,frame=camera(proof/after),scene=take,
                preselectedEdges=EDGES,runs=[before,after])
    for name in WINDOWS:print(name,*(m['samples'][name]['signal'] for m in (a,b,r)))
    for test in (a,b):
        offsets=[abs(v-w) for v,w in zip(test['edges'],r['edges'])]
        test['medianEdgeOffsetPx']=statistics.median(offsets)
        test['maxEdgeOffsetPx']=max(offsets)
        print('abs dx/dy',offsets)
    assert a['medianEdgeOffsetPx']<=2 and b['medianEdgeOffsetPx']<=2
    def y(v,n):return v['samples'][n]['signal']
    assert y(b,'glass')-y(a,'glass')>55
    assert y(b,'glass')-y(b,'post')>90
    assert y(b,'glass')-y(b,'side')>18
    assert abs(y(b,'rail')-y(r,'rail'))<15
    assert abs(y(b,'glass')-y(r,'glass'))<19
    assert abs(y(b,'water')-y(r,'water'))<12
    return report

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('proof',type=P)
    p.add_argument('before')
    p.add_argument('after')
    p.add_argument('--take',default='alignMain')
    p.add_argument('--out',type=P)
    a=p.parse_args()
    res=check(a.proof,a.before,a.after,a.take)
    if a.out:a.out.write_text(json.dumps(res,indent=2)+'\n','utf8')
