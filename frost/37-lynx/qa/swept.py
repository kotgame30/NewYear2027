"""Survey the moving meshes shipped in FrostNorth.jar against the test paths.

NorthAssets.pose linearly interpolates its affine matrices. Each component of
a vertex interpolates between the same two frame endpoints. The per-quad
box across all endpoints therefore includes intermediate poses, even when a
flag is changed, a loop stops, or the actor and camera move at another rate.
Check each alternate mesh independently. Follow the polyline between actual
player feet positions with a slab test, never a segment between playthroughs.
"""
from clearance import track
from collision import Reader,transform
from common import RUN,zipfile,sys,json
from verify import digest
import numpy as np
import csv
from collections import Counter

MARGIN_LOW=np.array([.30,1.8,.30])
MARGIN_HIGH=np.array([.30,-.055,.30])

def models(data):
    src=Reader(data)
    assert src.i()==0x4e544831
    out={}
    for n in range(src.i()):
        name=src.s()
        parts=[(src.s(),src.array(src.i(),24)[:,4:].reshape(-1,4,5)[:,:,:3])for _ in range(src.i())]
        rest=src.array(len(parts),12).reshape(1,-1,3,4)
        clips={}
        for _ in range(src.i()):
            clip=src.s()
            clips[clip]=src.array(src.i(),len(parts)*12).reshape(-1,len(parts),3,4)
        bounds=src.array(2,3)
        assert name not in out
        out[name]=(parts,rest,clips,bounds)
    assert not src.read()
    return out

def boxes(mesh,clip):
    parts,rest,clips,bounds=mesh
    poses=np.concatenate([rest,clips[clip]])if clip else rest
    entries=[]
    for i,(label,quads)in enumerate(parts):
        if not len(quads):continue
        move=np.unique(poses[:,i],axis=0).astype(float)
        verts=quads.reshape(-1,3).astype(float)
        low=high=None
        for start in range(0,len(move),32):
            a=move[start:start+32]
            v=(verts@a[:,:,:3].transpose(0,2,1)+a[:,None,:,3]).reshape(len(a),-1,4,3)
            mn=np.min(v,(0,2))
            mx=np.max(v,(0,2))
            low=mn if low is None else np.minimum(mn,low)
            high=mx if high is None else np.maximum(mx,high)
        assert (low>=bounds[0]-1e-5).all()and(high<=bounds[1]+1e-5).all(),label
        entries.append((label,low,high,len(move)))
    return entries,len(poses)-1

def slab(origin,step,lo,hi):
    """Return all intersecting pairs for expanded axis-aligned quad boxes."""
    a=np.zeros((len(origin),len(lo)));b=np.ones_like(a)
    for i in range(3):
        x=origin[:,i,None];d=step[:,i,None]
        fixed=d==0
        den=np.where(fixed,1,d)
        p=(lo[:,i]-x)/den;q=(hi[:,i]-x)/den
        outside=fixed&((x<lo[:,i])|(x>hi[:,i]))
        a=np.where(outside,2,np.maximum(a,np.where(fixed,0,np.minimum(p,q))))
        b=np.minimum(b,np.where(fixed,1,np.maximum(p,q)))
    return np.where(a<=b)

def selftest():
    v=np.array([[0,0,0],[4,0,0],[2,0,0],[3,4,0],[0,0,0]],float)
    d=np.array([[4,0,0],[-4,0,0],[0,0,0],[0,0,0],[1,0,0]],float)
    lo=np.array([[1.5,-1,-1],[2,1.2,0],[0,0,0]],float)
    hi=lo+[[1,2,2],[0,1,1],[0,0,0]]
    assert list(zip(*slab(v,d,lo,hi)))==[(0,0),(0,2),(1,0),(1,2),(2,0),(4,2)]

def audit(tags,strict=True,root=RUN):
    selftest()
    jar=root/'stage/FrostNorth.jar'
    with zipfile.ZipFile(jar)as z:
        data=z.read('assets/fwnorth/distant.bin')
        sets=z.read('assets/fwnorth/distant.csv')
    bank=models(data)
    metadata={}
    paths=[]
    for tag in tags:
        base,gap=track(tag)
        assert np.isfinite(base).all()
        f=RUN/tag/'steps.csv'
        metadata[tag]={'observations':len(base),'interval_ticks':gap,'sha256':digest(f.read_bytes())}
        paths.append((base[:-1],base[1:]))
    start,finish=[np.concatenate(g)for g in zip(*paths)]
    offsets=np.cumsum([len(x)for x,_ in paths])
    delta=finish-start
    low=np.minimum(start,finish)-MARGIN_HIGH
    high=np.maximum(start,finish)+MARGIN_LOW
    stats=Counter()
    contacts=[]
    cache={}
    clearances={}
    lane_min=np.array([4032,102,-245])
    lane_max=np.array([4066,105.08,-242])
    for r in csv.reader(sets.decode('utf-8-sig').splitlines()):
        if not r or r[0].startswith('#'):continue
        name,model,x,y,z,yaw,flag,alt,action,*scale=r
        matrix=transform(model,x,y,z,yaw,scale)
        rot=matrix[:3,:3].T
        trans=matrix[:3,3]
        stats['placements']+=1
        clip=action.removeprefix('lit:').removeprefix('loop:')
        states=[(model,clip)]
        if alt and alt!='-':
            states.append((alt,''))
            stats['alternates']+=1
        for key in states:
            if key not in cache:cache[key]=boxes(bank[key[0]],key[1])
            parts,frames=cache[key]
            stats['animation_samples']+=frames
            stats['animated']+=bool(frames)
            bounds=bank[key[0]][3]
            mid=bounds.mean(0)@rot+trans
            size=((bounds[1]-bounds[0])/2)@np.abs(rot)+1e-5
            near=np.flatnonzero(((high>=mid-size)&(low<=mid+size)).all(1))
            deck=flag=='dl_calm' or key[0] in ('dl_pintle','dl_yardarm')
            yard=key[0]=='dl_swallow' and name in ('dl_131','dl_132','dl_134','dl_135','dl_136','dl_138')
            minimum=1000.
            for label,mn,mx,transforms in parts:
                stats['quads']+=len(mn)
                if transforms>1:stats['moving_quads']+=len(mn)
                if not len(near)and not deck and not yard:continue
                center=(mn+mx)*.5@rot+trans
                half=(mx-mn)*.5@np.abs(rot)+1e-5
                qlo=center-half;qhi=center+half
                if deck:
                    separation=np.maximum(qlo-lane_max,lane_min-qhi).max(1)
                    minimum=min(minimum,float(separation.min()))
                if yard:
                    ground=144 if float(x)<4000 else 72
                    minimum=min(minimum,float(qlo[:,1].min())-ground-3.08)
                if not len(near):continue
                use=near[((high[near]>=qlo.min(0))&(low[near]<=qhi.max(0))).all(1)]
                if not len(use):continue
                for a in range(0,len(use),128):
                    keep=use[a:a+128]
                    stats['slab_pairs']+=len(keep)*len(mn)
                    si,qi=slab(start[keep],delta[keep],qlo-MARGIN_LOW,qhi+MARGIN_HIGH)
                    if len(si):
                        for i in np.unique(np.searchsorted(offsets,keep[si],side='right')):
                            ids=keep[si][np.searchsorted(offsets,keep[si],side='right')==i]
                            contacts.append(dict(placement=name,part=label,model=key[0],
                                tag=tags[i],sample=int(ids[0]-(offsets[i-1]if i else 0)),
                                at=np.round(start[ids[0]],3).tolist(),pairs=len(ids)))
            if deck or yard:clearances[name+'/'+key[0]]=round(minimum,5)
    assert (stats['placements'],stats['animated'],stats['alternates']) in ((271,55,15),(294,55,21))
    assert len({k[0]for k in cache})==len(bank)
    record=dict(sha256_jar=digest(jar.read_bytes()),sha256_mesh=digest(data),sha256_contract=digest(sets),
                tracks=metadata,segments=len(start),models=len(bank),counts=stats,contacts=contacts,
                deck_and_banners=dict(lower=lane_min.tolist(),upper=lane_max.tolist(),
                                     player_and_jump=3.08,margins=clearances))
    print('Swept',len(start),'segments',dict(stats),'contacts',len(contacts),contacts[:3])
    if strict:
        assert not contacts
        assert len(clearances)==36 and min(clearances.values())>.025,clearances
        assert stats['placements']==294 and stats['animated']==55 and stats['alternates']==21
        assert all((RUN/t/'client.sha256').read_bytes().splitlines()==
                   (RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()for t in tags)
        (RUN/'swept.json').write_text(json.dumps(record,indent=2)+'\n','ascii')
    return record

if __name__=='__main__':audit(sys.argv[1:])
