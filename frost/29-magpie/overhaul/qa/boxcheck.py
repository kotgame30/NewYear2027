"""The viewing gallery is mounted on the reverse cavern wall. Check bearings,
scenic attachments, lever reach and headroom against the generated installation.
Also sweep both independent axes of the two optical heads, including poses that
cannot occur together during the actual warm/cold crossfade.
"""
from boxbuilder import prior,edge,steps,work,guard,platform,brackets
from boxwalk import floor,walk,STAIRS,perimeter
from clearance import transform
from regie import CORD,sets,brasswork,house_sign,lunar_map,valance,louvers
import math,collections,itertools
import numpy as np

def generated(k):
    return work.get(k,prior(k)).split('[')[0]

def parts(fn,*args):
    v=sets[CORD]
    start=len(v)
    fn(*args)
    return v[start:]

def world(p,yaw=0,pitch=0):
    values=list(p.params)
    motion=values[10]&127
    values[10]=0
    values[3]+=yaw if motion in (16,17) else 0
    values[5]+=pitch if motion==17 else 0
    o,m=transform(CORD,(*values,0),0)
    b=np.asarray(p.boxes)
    return (b[:,:3]+b[:,3:6])*.5@m.T+o,(b[:,3:6]-b[:,:3])*.5@abs(m).T

def nearby(c,r,padding=.009):
    lo=np.floor((c-r).min(0)+[.5,0,.5]-padding).astype(int)
    hi=np.floor((c+r).max(0)+[.5,0,.5]+padding).astype(int)
    for k in itertools.product(*(range(u,v+1) for u,v in zip(lo,hi))):
        v=generated(k)
        if v not in ('air','cave_air','skip','light'):yield k,v

def supported():
    cells={k for k,m in work.items() if not m.startswith(('air','light['))}
    pins=set()
    neighbours=lambda p: [(p[0]+x,p[1]+y,p[2]+d) for x,y,d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))]
    for k in cells:
        for a in neighbours(k):
            if a in work or a[2]>5:continue
            if generated(a) not in ('air','light','skip','cave_air'):pins.add(k)
    flood=list(pins)
    for k in flood:
        for a in neighbours(k):
            if a in cells and a not in pins:
                pins.add(a);flood.append(a)
    assert pins==cells,sorted(cells-pins)[:8]
    for x,d in steps:
        y=floor(d)
        assert (x,y-1,d) in pins
        assert ('stairs[' in work[x,y-1,d])==(d in STAIRS)
        assert generated((x,y,d))=='air'
        assert generated((x,y+1,d)) in ('air','lever')
    for x in (60,66):
        assert generated((x,13,-30))=='lever' and 'copper' in generated((x,13,-29))
        for dx in (-.39,.39):
            for dz in (-.39,.39):
                assert math.dist((63+dx,13.62,-30+dz),(x,13.5,-29.64))<4.2
    print('Attached',len(pins),'gallery blocks,',len(steps),'floor cells,',len(edge),'boundary,',len(list(perimeter())),'edges')

def contacts(label,pieces,show=True):
    from rigging import connected
    c,r=[np.vstack(v) for v in zip(*(world(p) for p in pieces))]
    roots=set()
    for i,p in enumerate(pieces):
        a,b=world(p)
        base=sum(len(q.boxes) for q in pieces[:i])
        for k,m in nearby(a,b):
            center,half=[0,.5,0],[.5,.5,.5]
            if m=='lever':
                # Conservative hull of a south-facing wall switch at either angle.
                center,half=[0,.5,.255],[.26,.322,.246]
            overlap=(b+half-abs(a-np.asarray(k)-center)).min(1)
            assert overlap.max()<(.001 if m in ('lever',guard,'lantern','soul_lantern') else .117),(label,i,k,m,overlap.max(),np.argmax(overlap))
            roots.update(base+int(j) for j in np.flatnonzero(overlap>=-1e-6))
    assert roots,label
    connected(label,c,r,roots)
    if show:print(label,len(c),'cubes',len(roots),'anchored')

def sweep(x,sign):
    items=parts(brasswork,x,sign)
    pad,arms,drum,*filters=items
    assert [p.params[11] for p in filters]==[30,31,32]
    assert generated((x,18,-32))=='stripped_dark_oak_wood'
    contacts('spot'+str(x),items)
    # The adjustment pin sits inside both trunnions. Leave room between the
    # drum and the upper rail over the full tilt range (including closeout).
    pos,extent=world(arms)
    underside=(pos-extent)[1,1]
    wall=np.array([p for p,v in nearby(*world(pad),padding=1.011)])+[0,.5,0]
    count=0;gap=10
    from functools import lru_cache
    material=lru_cache(None)(generated)
    for theta in (*range(-26,20,2),19):
        for phi in range(-27,5):
            c,r=[np.vstack(v) for v in zip(*(world(p,phi*sign,theta) for p in items[1:]))]
            overlaps=(r[:,None,:]+.5-abs(c[:,None,:]-wall[None,:,:])).min(2)
            assert overlaps.max()<.00001,(x,theta,phi,overlaps.max(),np.unravel_index(overlaps.argmax(),overlaps.shape))
            gap=min(gap,underside-(c+r)[len(arms.boxes):,1].max())
            # First eight blocks of throw must clear the desk and both signs.
            h=math.radians(theta);p=math.radians(phi*sign)
            for j in range(7,80):
                t=j*.1
                k=(round(x+.122*sign-t*math.sin(p)*math.cos(h)),int(15.955+t*math.sin(h)),round(-31.92+t*math.cos(h)*math.cos(p)))
                assert material(k) in ('air','light'),(x,theta,phi,k,material(k))
            count+=1
    assert gap>.01,(x,'clearance',gap)
    print('PASS head',x,count,'poses, gap',round(gap,3))
    return count

def run():
    platform();brackets();supported()
    panels=parts(louvers)
    assert len(panels)==33
    for i,p in enumerate(panels):contacts('panel'+str(i),[p],False)
    print('PASS 33 fixed panels clear of both lever sweeps')
    contacts('arch',parts(house_sign))
    contacts('sky',parts(lunar_map))
    contacts('valance',parts(valance))
    print('PASS',sweep(61,1)+sweep(65,-1),'head positions, both switches in reach')

if __name__=='__main__':run()
