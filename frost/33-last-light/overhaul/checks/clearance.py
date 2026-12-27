"""Cross-check rendered North meshes against common room paths and actual post centres.

This is an offline rest-pose triangle / axis-aligned box test. It complements (and
cannot replace) actual player movement, pose sweeps and the authoritative server
block checks. Gate states are selected as they would be when the player passes.
"""
import numpy as np
from pathlib import Path as P
from zipfile import ZipFile
from collections import Counter
import math, io, sys, json
qa=P(__file__).resolve().parents[1]/'qa'
def bank(raw,slide=2.736):
    f=io.BytesIO(raw)
    def n():return int.from_bytes(f.read(4),'big')
    def key():return f.read(int.from_bytes(f.read(2),'big')).decode()
    def data(k):return np.frombuffer(f.read(k*4),'>f').astype(np.float64)
    assert f.read(4)==b'NTH1'
    models={}
    for i in range(n()):
        name=key()
        parts=[(key(),data(n()*24).reshape(-1,24)[:,4:].reshape(-1,4,5)[:,:,:3]) for _ in range(n())]
        rest=data(12*len(parts)).reshape(-1,3,4)
        pieces=[]
        for (part,q),r in zip(parts,rest):
            if name=='gate_shut' and part in ('Leaf-1','Leaf1'):
                q=q+np.array([slide*(1 if part=='Leaf1' else -1),0,0])
            if name=='turn_aligned' and part!='Root':
                sweep=[]
                for stop in (-30,-15,0,15,16):
                    angle=math.radians(90+stop)
                    s,c=math.sin(angle),math.cos(angle)
                    sweep.append(q@np.array([[c,0,-s],[0,1,0],[s,0,c]]))
                q=np.concatenate(sweep)
            pieces.append(q@r[:,:3].T+r[:,3])
        quads=np.concatenate(pieces)
        for _ in range(n()):
            key();f.seek(4*12*len(parts)*n(),1)
        data(6)
        models[name]=quads
    assert not f.read(1)
    return models

def routes():
    # Coordinates are sole points. The body spans +.10 through +1.80. The elevator, shortcut and exit teleports are discontinuities.
    paths={}
    for filename in ['route','gallery','lower']:
        for row in (qa/(filename+'.txt')).read_text('utf-8-sig').splitlines():
            if not row.strip():continue
            i,x,y,z=map(int,('0 '+row if filename=='lower' else row).split())
            if filename=='route':x+=2144;z-=2832
            paths.setdefault(filename+str(i),[]).append((x+.5,y,z+.5))
    paths['steam']=[(2127.5,103,-2841.5),(2127.5,103,-2831.5),(2110.5,103,-2831.5),(2109.5,103,-2826.5),(2098.5,103,-2826.5)]
    paths['shortcut']=[(2195.5,103,-2831.5),(2202.5,103,-2831.5)]
    points={}
    for name,p in paths.items():
        for i,v in enumerate(p):
            x=np.array(v)
            a=np.array(p[max(0,i-1)])
            size=np.linalg.norm(x-a)
            count=math.ceil(size*2.7) if size<19 and abs(x[1]-a[1])<2 else 1
            for t in range(max(count,1)):
                pos=x+(a-x)*(t/max(count,1))
                points.setdefault(tuple(pos),name)
    return points

def overlap(q,p,half):
    # For a triangle and an AABB, test their normals and the cross-products of their edges.
    lo,hi=q.min(axis=1),q.max(axis=1)
    hit=[]
    for i,(center,r) in enumerate(zip(p,half)):
        mask=np.all((hi>=center-r)&(lo<=center+r),1)
        if not mask.any():continue
        rel=q[mask]-center
        tri=np.concatenate([rel[:,(0,1,2)],rel[:,(0,2,3)]])
        axes=np.eye(3)
        edges=tri-tri[:,(1,2,0)]
        normals=np.cross(edges[:,0],edges[:,1])
        prod=np.cross(edges[:,:,None,:],axes[None,None,:,:]).reshape(-1,9,3)
        test=np.concatenate([normals[:,None,:],prod],axis=1)
        limit=np.abs(test)@r
        pr=tri@test.transpose((0,2,1))
        if np.any(np.all((pr.min(1)<=limit+1e-8)&(pr.max(1)>=-limit-1e-8),1)):hit.append(i)
    return hit
def run(mods):
    points=routes()
    pos=np.array(list(points))
    names=list(points.values());n=len(names)
    centers=[pos+[0,1.62,0],pos+[0,.95,0]]
    half=[np.tile(a,(n,1)) for a in [[.12,.12,.12],[.30,.85,.30]]]
    labels=['eye','body']
    info=[names,names]
    with ZipFile(mods/'Nocturne.jar') as f:
        posts=np.array([list(map(int,l.split())) for l in f.read('assets/fwnocturne/posts.txt').decode().splitlines()])
    assert len(posts)==168
    widths=np.array([.75,1.14,.58,.96,1.42])[posts[:,1]]
    heights=np.array([1.04,1.88,.86,.58,1.6])[posts[:,1]]
    mob=posts[:,2:]+[.5,0,.5]
    mob[:,1]+=heights*.56
    centers.append(mob);half.append(np.c_[widths*.36,heights*.34,widths*.36])
    labels.append('post');info.append(['#%03d'%i for i in range(len(posts))])
    at=np.vstack(centers);radius=np.vstack(half)
    groups=np.repeat(np.arange(len(labels)),[len(p) for p in centers])
    keys=sum(info,[])
    with ZipFile(mods/'FrostLastLightDecor.jar') as f:
        prefix='assets/fwlastlightdecor/'
        fitted=b'colonnade' in f.read('fw/orangery/NorthAssets.class')
        models=bank(f.read(prefix+'north.bin'),2.736 if fitted else 2.125)
        lines=f.read(prefix+'placements.csv').decode('utf-8-sig').splitlines()
    report=[]; original_top=[]
    for row in lines:
        if not row.strip() or row.startswith(('#','id,')):continue
        key,name,x,y,z,yaw,flag,alt,action,scale=(row.split(',')+['']*4)[:10]
        if fitted and name=='colonnade':x=math.floor(float(x))+.5;z=math.floor(float(z))+.5
        if fitted and name in ('winter_bed','d03_spruce') and 65<=float(y)<66 and math.hypot(float(x)-2168.5,float(z)+2831.5)<28:
            x=float(x)+math.copysign(.345,float(x)-2168.5);z=float(z)+math.copysign(.345,float(z)+2831.5)
            if name=='winter_bed':scale=float(scale or 1)*.853
        if fitted and name=='frost_tuft' and float(y)==65 and float(x)==2203.5:x=2204.41
        if flag in ('heat','vent','mirror1','mirror2') and alt:
            if alt=='-':continue
            name=alt
        name=name.removesuffix('.glb')
        angle=math.radians(float(yaw))
        c,s=math.cos(angle),math.sin(angle)
        mat=np.array([[c,0,s],[0,1,0],[-s,0,c]])*float(scale or 1)
        mesh=models[name]@mat+np.array([float(x),float(y),float(z)])
        flat=mesh.reshape(-1,3)
        ids=np.where(np.all((at+radius>=flat.min(0))&(at-radius<=flat.max(0)),1))[0]
        if not ids.size:continue
        for i in ids[overlap(mesh,at[ids],radius[ids])]:
            contact=(labels[groups[i]],keys[i],name,key,at[i].round(3).tolist())
            report.append(contact)
            # Original overhanging steam-room fixture. Keep it in the counts.
            # Only the very top of the player box may graze the unchanged rim.
            head_mm=(at[i,1]+radius[i,1]-flat[:,1].min())*1000
            if contact[:4]==('body','steam','oven_lamp','a0978') and 0<=head_mm<=8.0:
                original_top.append(dict(contact=contact,overlapMillimetres=round(head_mm,4)))
    return dict(routeSamples=len(points),posts=len(posts),instances=len(lines),contacts=report,
                originalRim=original_top)
if __name__=='__main__':
    report=run(P(sys.argv[1]));hits=report['contacts']
    print(report['routeSamples'],'route samples',report['posts'],'mob cores')
    for k in ('eye','body','post'):print(k,Counter(h[2] for h in hits if h[0]==k))
    if len(sys.argv)>2 and not sys.argv[2].startswith('--'):P(sys.argv[2]).write_text(json.dumps(report,indent=2),'utf8')
    rim=report['originalRim']
    if rim:print('W11 steam lamp a0978 (retained), top of head only:',len(rim),'samples, max mm',max(v['overlapMillimetres'] for v in rim))
    if '--strict' in sys.argv and (len(hits)!=len(rim) or len(rim)>4):sys.exit('New intersections along the D03 course')
