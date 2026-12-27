"""Check every soffit, bearing and panel in the passages, including the
lateral travel and complete angular sweep of the spools and sheaves.
"""
from passages import *
from rigging import connected,model,surrounding
from clearance import parts,transform

def inspect(a):
    supports=0
    assert a.cell(0,4) in HEADS and a.cell(0,3)=='air'
    assert a.cell(0,-1) in ('stripped_spruce_wood','spruce_stairs','spruce_planks')
    short=9
    for t in (np.arange(24)/24 if len(a.panels)>1 else [0]):
        bones=[model(a.host,p,t) for p in a.panels]
        c,r=[np.vstack(q) for q in zip(*bones)]
        walls,materials=surrounding(c,r)
        overlaps=(r[:,None,:]+.5-abs(c[:,None,:]-walls[None,:,:])).min(-1)
        roots=set()
        for i,j in zip(*np.where(overlaps>=-1.e-6)):
            material=materials[j]
            if material=='light':continue
            assert overlaps[i,j]<.039 and i<len(a.panels[0].boxes),(a.home,t,i,material)
            assert material not in ('lantern','soul_lantern','chain','lever','stone_button'),(a.home,i,material)
            roots.add(int(i))
        connected(a.home,c,r,roots)
        local=abs(c-a.home)
        cross=0 if a.ex==0 else 2
        span=2-cross
        # Stay inside this section even on the steepest runs of stairs.
        assert (local[:,span]+r[:,span]).max()<.526
        side=local[:,cross]-r[:,cross]
        bottom=local[:,1]-r[:,1]
        assert bottom.min()>2.01
        if any(side<1.2):
            short=min(short,bottom[side<1.2].min())
            assert short>3.4,(a.home,t,short)
        supports+=1
    return supports,float(short)

def separate(gallery):
    # No pre-existing trim in any bay, including the moving edge of the gears.
    g=list(gallery.values())
    centre=np.asarray([a.home for a in g])+[0,3.015,0]
    extents=np.asarray([(1.56,1.025,.53) if a.ex==0 else (.53,1.025,1.56) for a in g])
    bays=0
    for anchor,i,params,boxes in parts():
        if 96<=params[10]<128:continue
        if 64<=params[10]<96:
            bays+=len(boxes)
            continue
        mid=(boxes[:,:3]+boxes[:,3:6])*.5
        radii=(boxes[:,3:6]-boxes[:,:3])*.5
        for t in (np.arange(12)/12 if params[10]&63 else (0,)):
            pos,m=transform(anchor,params,t)
            c=mid@m.T+pos
            r=radii@abs(m).T
            near=np.flatnonzero((((c-r).min(0)<centre+extents)&((c+r).max(0)>centre-extents)).all(-1))
            for j in near:
                assert not (abs(c-centre[j])<r+extents[j]).all(-1).any(),(g[j].home,anchor,i,params[10])
    assert bays==sum(len(p.boxes) for a in g for p in a.panels)
    return bays

if __name__=='__main__':
    gallery=make()
    draws,low=zip(*(inspect(a) for a in gallery.values()))
    bays=separate(gallery)
    panels=sum(a.cell(s*2,2) in FLOODS for a in gallery.values() for s in (-1,1))
    print('PASS',len(gallery),'bays,',sum(map(len,PICK.values())),'arches,',panels,'light frames,',bays,'cuboids,',sum(draws),'poses, centre clearance',round(min(low),3))
