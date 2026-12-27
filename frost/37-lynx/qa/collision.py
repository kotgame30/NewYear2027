"""Report occlusion of new props by the actual saved blocks and old decor.
This is a geometry diagnostic, not a visibility test. A brace, pipe end,
carved frame etc. is expected to penetrate a few centimetres into its support.
"""
from grid import *
import struct,io
import sys
sys.path.insert(0,str(HERE.parent/'art'))
from rigstudy import Reader,OUT,V,rot
NORTH=V/'north/resources/assets/fwnorth'
def models(directory,filename):
    b=Reader((directory/(filename+'.bin')).read_bytes());res={}
    assert b.i()==0x4e544831
    for _ in range(b.i()):
        name=b.s()
        parts=[(b.s(),b.array(b.i(),24))for i in range(b.i())]
        rest=b.array(len(parts),12).reshape(-1,3,4)
        for j in range(b.i()):
            b.s();b.seek(b.i()*len(parts)*48,1)
        bounds=b.array(2,3)
        res[name]=(parts,rest,bounds)
    assert not b.read()
    return res
def transform(k,x,y,z,yaw,scale,placed=True):
    mat=rot(-math.radians(float(yaw)),1)
    mat[:3,3]=[float(x),float(y),float(z)]
    if placed and k=='reservoir_edge'and float(x) in (3909.5,3916.5)and float(y)==99 and float(z)==-252.5:
        mat[2,3]+=2
    mat[:3,:3]*=float(scale[0]) if scale and scale[0]else 1.
    return mat
def placements(path,bank,placed=True):
    for line in csv.reader(path.read_text('utf-8-sig').splitlines()):
        if not line or line[0].startswith('#'):continue
        ident,k,x,y,z,yaw,flag,alt,action,*scale=line
        k=k.replace('.glb','')
        parts,rest,bounds=bank[k]
        mat=transform(k,x,y,z,yaw,scale,placed)
        samples=[]
        for (bone,faces),matrix in zip(parts,rest):
            points=faces[:,4:].reshape(-1,4,5)[:,:,:3]
            pts=points.mean(1)
            pts=pts@matrix[:,:3].T+matrix[:,3]
            samples.append(pts@mat[:3,:3].T+mat[:3,3])
        ends=bounds@mat[:3,:3].T+mat[:3,3]
        yield k,mat[:3,3],np.concatenate(samples),np.sort(ends,axis=0)
def original(placed=True):
    return list(placements(V/'data/north.csv',models(NORTH,'north'),placed))
def added():
    return list(placements(OUT/'distant.csv',models(OUT,'distant')))
def analyze(folder):
    g=np.load(RUN/folder/'blocks.npz');pal=[s.split('[')[0]for s in g['p']]
    cells=g['a']
    bad=np.asarray([s not in ('air','light','snow','cave_air','lever','wall_torch','fern','short_grass','tall_grass','rail','glow_lichen','chain','barrier','bluetrace:decor_hull','structure_void') for s in pal])
    boxes=[(name,b[0],b[1]) for name,_,_,b in original(folder!='before')]
    issues=[]
    for name,p,q,bounds in added():
        x,y,z=np.floor(q).astype(int).T
        a=cells[y-32,z+320,x-3744]
        overlap=[(k,((q>lo)&(q<hi)).all(axis=1).mean())for k,lo,hi in boxes if (bounds[1]>lo).all() and (bounds[0]<hi).all()]
        k,rate=max(overlap,key=lambda t:t[1],default=('',0.))
        if bad[a].mean()>.095 or rate>.14:
            issues.append([name,*p,round(float(bad[a].mean()),2),k,round(float(rate),2)])
    for row in issues:print(*row)
if __name__=='__main__':analyze(sys.argv[1] if len(sys.argv)>1 else 'after')
