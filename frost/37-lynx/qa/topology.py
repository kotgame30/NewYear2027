"""Static regression on real before/after Anvil cells, not a gameplay substitute.
Compute the reachable set of named rooms with each combination of gates along the
normal campaign. This approximation assumes 2 blocks of clearance, at most a
one-block step, no jumping gaps, no special items and no hostiles."""
from common import *
from collections import deque
import numpy as np
import csv
D=HERE.parents[1]/'31-lynx-fjord'
markers={k:tuple(v)for k,v in json.loads((D/'data/points.json').read_text('utf8')).items()}
markers.update(roof=(3965,153,-167),eastRim=(4085,90,-228),B7tunnel=(3890,127,-128),
               D8tunnel=(4052,72,-139),A6ramp=(3882,134,-116))
gates=[(k,int(x),int(y),int(z),f,axis)for k,x,y,z,kind,f,axis,*extra in csv.reader((BASE/'hooks.csv').read_text().splitlines())if kind=='gate']
order=['signal','handle','cellar','sluice','weight','short']
def describe(folder):
    raw=np.load(RUN/folder/'blocks.npz')
    arr=raw['a']
    names=[s.split('[')[0]for s in raw['p']]
    open_set=('air','light','snow','cave_air','lever','wall_torch','fern','short_grass','tall_grass','glow_lichen','rail')
    other=('barrier','bluetrace:decor_hull','water','lava','chain','spruce_fence','oak_fence','iron_bars','lantern','cobweb')
    clear=np.array([v in open_set for v in names])[arr]
    cannot=np.array([v in other for v in names])[arr]
    for k,x,y,z,f,axis in gates:
        assert names[arr[y-32,z+320,x-3744]]=='barrier',k
    valid=clear & np.roll(clear,-1,axis=0)&~np.roll(clear|cannot,1,axis=0)
    valid[:25]=False;valid[140:]=False
    valid[:,:19]=False;valid[:,305:]=False
    valid[:,:,:42]=False;valid[:,:,435:]=False
    yy,zz,xx=np.nonzero(valid)
    walk=set(zip(map(int,xx+3744),map(int,yy+32),map(int,zz-320)))
    assert len(markers)==37
    nodes={}
    for name,p in markers.items():
        dest=p if p in walk else min(walk,key=lambda q:(sum((i-j)**2 for i,j in zip(q,p)),q))
        assert sum((i-j)**2 for i,j in zip(p,dest))<=9,(name,p,dest)
        nodes[name]=dest
    def empty(x,y,z):
        return clear[y-32,z+320,x-3744]
    def reach(start):
        dist={start:0};q=deque([start])
        while q:
            p=q.popleft()
            x,y,z=p
            for u,v in ((x+1,z),(x-1,z),(x,z-1),(x,z+1)):
                for h in (y,y-1,y+1):
                    k=(u,h,v)
                    if k not in walk or k in dist:continue
                    if h>y and not empty(x,y+2,z)or h<y and not empty(u,y+1,v):continue
                    dist[k]=dist[p]+1;q.append(k)
        return dist
    phases={}
    for name in ['closed',*order]:
        if name=='signal':
            for x0,z0 in ((3948,-180),(3984,-153)):
                for col in range(x0-2,x0+3):
                    x=col-3744;z=z0+320
                    for y in range(145-32,150-32):
                        if names[arr[y,z,x]]=='iron_bars':clear[y,z,x]=True
                    if clear[113,z,x] and clear[114,z,x]:walk.add((col,145,z0))
            # Refit.cellarBars opens these two B7 grilles with the A6 gate.
            for near in (True,False):
                for i in range(-2,3):
                    x,y,z=(3926+i,124,-157) if near else (3929,135,-140+i)
                    for h in range(4 if near or abs(i)==2 else 6):
                        if names[arr[y+h-32,z+320,x-3744]]=='iron_bars':
                            clear[y+h-32,z+320,x-3744]=True
                    if clear[y-32,z+320,x-3744] and clear[y-31,z+320,x-3744]:walk.add((x,y,z))
        for k,x,y,z,flag,axis in gates:
            if flag!=name:continue
            for n in (-1,0,1):
                u=x+(n if axis=='z' else 0);v=z+(n if axis=='x'else 0)
                clear[y-32:y-29,v+320,u-3744]=True
                walk.add((u,y,v))
        distance=reach(nodes['A1'])
        phases[name]={k:distance[p]for k,p in nodes.items()if p in distance}
    return {'centres':nodes,'steps_from_A1':phases}
def compare():
    with (RUN/'topology.json').open('w',encoding='utf8')as output:
        data={k:describe(k)for k in ('before','after')}
        json.dump(data,output,indent=2)
    for k,before in data['before']['steps_from_A1'].items():
        after=data['after']['steps_from_A1'][k]
        diff=set(before)^set(after)
        print(k,len(before),len(after),sorted(diff))
        if k=='closed':
            assert not (set(after)-set(before))
            assert diff<={'B1','B2','B3','B4','B5','B6','roof'}
        else:assert not diff
    assert len(after)==len(markers),set(markers)-set(after)
    print('PASS 32 rooms, five landmarks, seven gate states')
if __name__=='__main__':compare()
