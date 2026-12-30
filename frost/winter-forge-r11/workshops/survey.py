"""Read the actual Anvil data. Keep protochunks, POIs and all registered sites out of the building area."""
from pathlib import Path
import os,json,zlib,io,math,sys,re
from collections import Counter
import nbtlib as n
import numpy as np
from functools import lru_cache

work=Path(os.environ['HEARTH'])
home=Path('E:/NewYear2027/TracksLab/client/saves')
demo=home/'Demo_World'
points=home/'PointsQA1'
ex=[(-429,-3308,486),(3856,-64,540),(2168,-2783,536),(110,853,566),(1680,-1571,475)]
def lucky(p):
    rows=[[int(t[i]) for i in [0,2]] for t in (l.split() for l in (p/'lucky-sites.tsv').read_text().splitlines()[1:]) if t]
    rows+=[[int(t[i]) for i in [1,3]] for t in (l.split() for l in (p/'frost-outer-lucky.tsv').read_text().splitlines()) if t]
    assert len(rows)==3015
    return np.array(rows)
def region(cx,cz):
    return f'r.{cx//32}.{cz//32}.mca'
def payload(b,x,z):
    k=(x%32+32*(z%32))*4
    start=int.from_bytes(b[k:k+3],'big')*4096
    if not start:return None
    size=int.from_bytes(b[start:start+4],'big')
    assert b[start+4]==2 and size+4<=b[k+3]*4096
    return b[start+5:start+size+4]
def scan(p):
    eligible={}
    stats=Counter()
    for file in sorted((p/'region').glob('*.mca')):
        _,rx,rz,_=file.name.split('.')
        b=file.read_bytes()
        for idx in range(1024):
            x=int(rx)*32+idx%32;z=int(rz)*32+idx//32
            data=payload(b,x,z)
            if not data:continue
            chunk=zlib.decompress(data)
            state=re.search(rb'Status..minecraft:([a-z_]+)',chunk).group(1).decode()
            stats[state]+=1
            X=x*16+8;Z=z*16+8
            if state not in ('full','light','initialize_light','spawn'):continue
            if not -880<X<4240 or not -4136<Z<984 or min(math.hypot(X-i,Z-j)-s for i,j,s in ex)<40:continue
            eligible[x,z]=state
    print(stats)
    for wanted in [('full',),('full','light','initialize_light','spawn')]:
        good=[(x,z)for x,z in eligible if all(eligible.get((x+i,z+j)) in wanted for i in [-1,0] for j in [-1,0])]
        print(wanted,len(good))
        print(np.histogram2d([z*16 for x,z in good],[x*16 for x,z in good],bins=(6,8),range=[[-4136,984],[-880,4240]])[0].astype(int))
    (work/'regions.json').write_text(json.dumps([[x,z,k]for (x,z),k in eligible.items()]))


def indices(b,bit,count):
    strip=64//bit
    longs=np.array(b,dtype='>i8').astype('uint64')
    return ((longs[:,None]>>np.arange(0,strip*bit,bit,dtype='uint64'))&((1<<bit)-1)).ravel()[:count].astype('int32')
def layers(tag):
    return indices(tag['data'],max(4,(len(tag['palette'])-1).bit_length()),4096).reshape(16,16,16) if 'data' in tag else np.zeros((16,16,16),dtype='int32')
def blocks(d):
    return {int(s['Y']):s['block_states']for s in d['sections']if 'block_states'in s}
def name(v):return str(v['Name']).removeprefix('minecraft:')
CLEAR={'air','snow','short_grass','tall_grass','fern','large_fern','sweet_berry_bush','dead_bush','brown_mushroom','red_mushroom','dandelion','poppy','lilac','allium','azure_bluet','oxeye_daisy','lily_of_the_valley','blue_orchid','cornflower','windswept:holly_berry_bush','windswept:snowy_spruce_sapling'}
GROUND={'grass_block','dirt','coarse_dirt','gravel','stone','podzol','snow_block','sand','andesite','diorite','granite','moss_block','rooted_dirt','mud','clay','mossy_cobblestone'}
def terrain(d):
    if d['block_entities'] or d['structures']['starts'] or d['InhabitedTime'] or d['entities'] or d.get('isLightOn'):return
    hi=indices(d['Heightmaps']['WORLD_SURFACE'],9,256).reshape(16,16)-65
    if np.median(hi)<63 or np.min(hi)<58:return
    top=hi.max()
    field=np.full((top-50+1,16,16),5,dtype='int16')
    names=set()
    for y,tag in blocks(d).items():
        if y*16>top or y<3:continue
        vals=[name(v)for v in tag['palette']]
        names.update(vals)
        if any('luckygroundwork' in x for x in vals):return
        idx=np.array([0 if k in CLEAR else 1 if k in GROUND else 2 if k in ('ice','water','powder_snow','packed_ice') else 3 if k.endswith(('_leaves','_log','_wood'))else 4 for k in vals])
        a=max(y*16,50);b=min(y*16+16,top+1)
        field[a-50:b-50]=idx[layers(tag)[a-y*16:b-y*16]]
    # First non-plant solid cell of every column must be natural ground.
    hk=top-np.argmax(field[::-1]!=0,axis=0)
    zz,xx=np.indices((16,16))
    surface=field[hk-50,zz,xx]
    for x,z in [(8,8),(7,7),(8,7),(7,8)]:
        area=np.s_[z-7:z+8,x-7:x+8];inner=np.s_[z-5:z+6,x-5:x+6]
        H=hk[area];mid=int(np.median(hk[inner]))
        if mid<63 or (surface[area]!=1).any() or H.min()<mid-2 or H.max()>mid+2:continue
        patch=hk[inner]
        if patch.min()<mid-1 or patch.max()>mid+1:continue
        if np.min(field[mid-52:mid-51,z-5:z+6,x-5:x+6])==0:continue
        if np.max(hi[area]-H)>2:continue
        if d['fluid_ticks']:continue
        y=next(v for v in d['sections']if int(v['Y'])==mid//16)
        biome=str(y['biomes']['palette'][0]).split(':')[-1]
        return x,mid,z,biome,np.round(H.std(),3),H.tolist()
targets=[(-415,-3970),(827,-3440),(2340,-3720),(3740,-3340),(-450,-1880),(1040,-2280),(2410,-1390),(3840,-1820),(-520,0),(1100,465),(2150,-230),(3080,575)]
def search():
    demo=work/'original/Demo_World'
    near=lucky(demo)
    spots=[]
    for x,z,s in json.loads((work/'regions.json').read_text()):
        if s!='initialize_light':continue
        X=x*16+8;Z=z*16+8
        dx=np.min(((near-(X,Z))**2).sum(1))**.5
        dist=min(math.hypot(X-i,Z-j)for i,j in targets)
        if dx>=21.25 and dist<711:spots.append((region(x,z),x,z,float(dx)))
    print('survey',len(spots),flush=True)
    prev=None;valid=[]
    for file,x,z,dx in sorted(spots):
        if file!=prev:
            b=(demo/'region'/file).read_bytes();prev=file
        payload0=zlib.decompress(payload(b,x,z))
        d=n.File.parse(io.BytesIO(payload0))
        e=terrain(d)
        if e is None:continue
        u,h,v,biome,slope,H=e
        X=x*16+u;Z=z*16+v
        valid.append([X,h,Z,biome,float(slope),round(float(np.min(((near-(X,Z))**2).sum(1))**.5),1),H])
    print(len(valid),Counter(v[3]for v in valid))
    (work/'choices.json').write_text(json.dumps(valid))
    for j,(i,k)in enumerate(targets):
        v=sorted(valid,key=lambda a:math.hypot(i-a[0],k-a[2])+a[4]*72)
        print(j,[(a[0],a[1],a[2],a[3],a[4])for a in v[:2]])

if __name__=='__main__':
    scan(work/'original/Demo_World')
    search()
