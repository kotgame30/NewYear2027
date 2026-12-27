"""Conservative air connectivity and surface checks, only on the staging campaign copy."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
from relief import *
from collections import Counter

def inspect(root,cache,report):
    s=Sculpt(cache);s.plan()
    root=Path(root)
    src=Regions(root/'region')
    # Begin with the original fully generated natural underground outside the changed tiles.
    with_regions=(s.touched | (s.x==0)&(s.z==0))
    with_regions[WINDOW]|=s.active
    chunks=nd.maximum_filter(with_regions.reshape(COUNT,16,COUNT,16).any((1,3)),3)
    for r,j in np.argwhere(chunks):
        cx,cz=X0//16+int(j),Z0//16+int(r)
        t=src.get(cx,cz)
        if t is not None and t['Status']=='minecraft:full':
            s.blocks[:,16*r:16*(r+1),16*j:16*(j+1)]=s.palette.read(t)
    mat=s.blocks[(slice(0,272),)+WINDOW]
    names=s.palette.names()
    # Ignore all mount shapes. Count even water, snow layers, vines and half-slabs as passable.
    allowed=np.array([k in ('air','void_air','cave_air','water','lava','vine','snow','light','#mount','powder_snow','kelp','kelp_plant','chain','ladder','cave_vines','big_dripleaf','pointed_dripstone','sculk_vein','glow_lichen')or k.startswith('#half')or k.endswith(('_slab','_stairs','_grass','_vine','_fence','_flower','_torch')) for k in names])
    y0=64+Y
    # Seal just the intended front door in this temporary in-memory copy.
    open_mask=allowed[mat]
    open_mask[y0+174:y0+199,288+99:288+100,256-10:256+11]=False
    passable=open_mask[:-1]&open_mask[1:]
    labels,n=nd.label(passable)
    locs={}
    for row in (D/'resources/forest/data/snowroot/locations.txt').read_text('utf8').splitlines():
        k,x,y,z,*_=row.split('|')
        if k=='1':continue
        pos=math.floor(float(y))+y0, math.floor(float(z))+288,math.floor(float(x))+256
        locs[k]=int(labels[pos])
    assert 0 not in locs.values(),locs
    ok=np.zeros(n+1,bool)
    ok[list(locs.values())]=True
    group=ok[labels]
    limits=np.fromfile(Path(cache)/'bounds.bin',dtype='>i2').reshape((544,560,2))
    broken=[]
    for j in range(len(group)):
        hole=group[j]&((j-64<limits[:,:,0])|(j-64>limits[:,:,1]))
        if hole.any():
            z,x=np.argwhere(hole)[0]
            broken.append((j-64,int(hole.sum()),int(x-256)+X,int(z-288)+Z))
    print('components',Counter(locs.values()),'cells',int(group.sum()),'outside',len(broken),broken[:6],broken[-6:])
    del open_mask,passable,labels,group
    # Detect unrooted snow and wooden crowns using 26-neighbour connectivity.
    v=s.blocks[124:304]
    ring=nd.maximum_filter(s.touched,11)
    drift=np.array([k in ('snow','snow_block') for k in names])
    foliage=np.array([k.endswith(('_leaves','_log','_wood'))for k in names])
    airy=np.array([k in ('air','void_air','cave_air','vine','light')for k in names])
    mixed=(drift[v]|foliage[v])
    pts,n=nd.label(mixed,structure=np.ones((3,3,3),np.uint8))
    # A cluster is rooted when a non-air, non-foliage support is directly below it.
    base=s.blocks[123:303]
    roots=mixed & ~(airy[base]|drift[base]|foliage[base])
    grounded=np.zeros(n+1,bool)
    grounded[pts[roots]]=True;grounded[0]=True
    grounded[pts[:,~ring]]=True
    floating=~grounded[pts]
    newly=floating&(v!=s.natural[124:304])
    col=Counter(str(names[k])for k in v[newly])
    samples=[(int(x+X0),int(y+60),int(z+Z0),str(names[v[y,z,x]])) for y,z,x in np.argwhere(newly)[:7]]
    print('isolated on staging',int(floating.sum()),'new',int(newly.sum()),col,samples)
    rows=dict(sealedThreshold=True,components=len(set(locs.values())),positions=len(locs),airLeaks=broken,newlyFloating=int(newly.sum()),examples=samples)
    Path(report).write_text(json.dumps(rows,indent=2),'utf8')
if __name__=='__main__':inspect(*sys.argv[1:])
