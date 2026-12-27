"""Validate the large reliefs and the one-way drive from the original copper
platform into the cage, sheaves, scale model and two landing pointers.
"""
from hoist import *
from rigging import model,surrounding,connected,solid,validate
from clearance import parts
import reliefs

def geometry(t):
    c,r=[np.vstack(x) for x in zip(*[model(BLOCK,p,t) for p in SUSPENSION])]
    return c,r

def supports():
    for y in range(-18,3):
        assert solid(24,y,57)=='air'
    assert solid(24,-19,57)=='waxed_cut_copper'
    fixed=len(SUSPENSION[0].boxes)
    c,r=geometry(0)
    walls,mats=surrounding(c,r)
    gears=0
    for step in range(43):
        c,r=geometry(step/42)
        delta=(r[:,None,:]+.5-abs(c[:,None,:]-walls[None,:,:])).min(-1)
        # Only the four fixed beams may enter the masonry. The pivots are
        # deliberately embedded less than four centimetres into their bearings.
        assert delta.max()<.036 and delta[fixed:].max()<1.e-5
        roots=np.where((delta[:fixed]>=-1.e-7).any(1))[0].tolist()
        assert len(roots)>=4
        connected('well',c,r,roots)
        # The axles may cross the centre of each wheel, nowhere else.
        hits=(r[:fixed,None,:]+r[None,fixed:,:]-abs(c[:fixed,None,:]-c[None,fixed:,:])).min(-1)
        moving=np.where(hits>.01)
        assert set(moving[0].tolist())=={7,16,35,44}
        # A long run of gear teeth has a wide world AABB at 45 degrees.
        # Check its exact inner radius before treating that as a contact.
        offset=fixed
        for p in SUSPENSION[1:]:
            for a,b in zip(*moving):
                j=fixed+b-offset
                if 0<=j<len(p.boxes):
                    assert p.params[10]==119
                    bx=p.boxes[j]
                    inner=math.hypot(*(max(0,bx[i],-bx[i+3]) for i in [0,1]))
                    if inner<.071:assert math.dist(c[a,:2],c[fixed+b,:2])<.115
            offset+=len(p.boxes)
        # Actual standing poses at all nine boarding places. Check the
        # middle of the open side too, with full width, at both landings.
        deck=START+.5*step
        assert np.min((c-r)[:,1])>=deck-1.e-5
        for i,j in itertools.product(range(-1,2),repeat=2):
            assert not (abs(c-[24+i,deck+1.6,57+j])<r+[.32,1.598,.32]).all(1).any()
            gears+=1
        if step in (0,42):
            assert not (abs(c-[25.53,deck+1.08,57])<r+[.61,1.069,1.33]).all(1).any()
        assert (abs(c[fixed:,0]-24)+r[fixed:,0]).max()<1.499
        assert (abs(c[fixed:,2]-57)+r[fixed:,2]).max()<1.499
        for p in SUSPENSION:
            if p.params[10]!=118:continue
            u,v=model(BLOCK,p,step/42)
            assert np.allclose((u-v)[:,1],deck+CROWN)
            assert np.allclose((u+v)[:,1],HIGH)
    return gears
def drive():
    # The test model should be exactly what made it into the render stream.
    targets={19:1,20:2,96:1,117:1,118:4,119:4}
    count=collections.Counter()
    for a,i,v,b in parts():
        if v[10] in targets:
            count[v[10]]+=1
            if v[10]>=96:assert a==BLOCK
    assert count==targets
    reliefs.make()
    samples=0
    for k,ps in reliefs.DETAILS.items():
        samples+=validate(k,ps)
        for t in (0,.5,1.):
            for p in ps:
                c,r=model(anchor(k),p,t)
                assert (c-r)[:,1].min()>=rooms[k][1]+1.99,(k,t)
    return samples
if __name__=='__main__':
    make()
    print('PASS 43 heights, 4 sheaves,',supports(),'boarding checks,',drive(),'relief poses')
