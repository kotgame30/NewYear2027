from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from audit import *
rt=Path(sys.argv[1])
sections={}
for c in chunks(rt/'Frost1211'):
 for s in c['sections']:
    if 'block_states' not in s:continue
    q=s['block_states'];pal=[str(b['Name']).split(':')[-1] for b in q['palette']]
    bits=max(4,(len(pal)-1).bit_length())
    sections[int(c['xPos']),int(s['Y']),int(c['zPos'])]=(pal,bits,list(map(int,q.get('data',[]))))
def block(x,y,z):
    p,b,v=sections[x>>4,y>>4,z>>4]
    i=(x&15)+16*(z&15)+256*(y&15)
    return p[0 if not v else (v[i//(64//b)]>>(b*(i%(64//b))))&((1<<b)-1)]

from collections import deque
def floor(x,y,z):
    return block(x,y,z) not in {'air','light','snow','cave_air'}
def flood(origin,heat=False,gate=False,glazing=None):
    def solid(x,y,z):
        if 103<=y<=106 and -2834<=z<=-2830 and ((x==2206 and heat) or (x==2258 and gate)):return False
        if glazing is not None and (x,y,z) in glazing:return glazing[x,y,z] in ('glass','light_blue_stained_glass')
        return floor(x,y,z)
    q=deque([origin]);seen={origin:None}
    while q:
        x,y,z=old=q.popleft()
        for u,v in [(x-1,z),(x+1,z),(x,z-1),(x,z+1)]:
            if not (2088<=u<=2294 and -2879<=v<=-2770):continue
            for h in (y,y-1,y+1):
                p=u,h,v
                if p in seen:break
                if solid(*p) or solid(u,h+1,v) or not solid(u,h-1,v):continue
                if h>y and solid(x,y+2,z) or h<y and solid(u,y+2,v):continue
                seen[p]=old;q.append(p);break
    return seen
def path(origin,dest):
    seen=flood(origin)
    assert dest in seen,dest
    steps=[]
    while dest!=None:
        steps.append(dest)
        dest=seen[dest]
    return steps[::-1]

def windows():
    for z,half in enumerate([4,5,6,6,5,3],-2827):
        for x in range(2168-half,2169+half):
            yield x,z,90,140
    for z,half in enumerate([3,4,3],-2819):
        for x in range(2168-half,2169+half):
            yield x,z,90,102

def approved():
    # Coordinates are deliberately confined to a single W11 chunk.
    from itertools import groupby
    approved={'air','glass','stone','stone_bricks','polished_andesite','chiseled_stone_bricks','light_blue_stained_glass','polished_deepslate','deepslate_bricks','ochre_froglight','sea_lantern','pearlescent_froglight','oxidized_cut_copper'}
    def records(x,z,lo,hi,window=False):
        assert (x//16,z//16)==(135,-177)
        def pair(y):
            old=block(x,y,z)
            assert old in approved,(x,y,z,old)
            if y==140 and 2166<=x<=2170 and -2826<=z<=-2823:return old,'light_blue_stained_glass'
            return old,('glass' if y==hi or window else 'air')
        for (old,new),ys in groupby(range(lo,hi+1),pair):
            row=list(ys)
            yield f'{x} {z} {row[0]} {row[-1]} {old} {new}'
    rows=[]
    for x,z,lo,hi in windows():
        assert block(x,hi,z)!='air' and block(x,hi+1,z) in ['snow','air','light'],(x,hi,z,block(x,hi+1,z))
        rows.extend(records(x,z,lo,hi))
    for x in range(2165,2172):rows.extend(records(x,-2821,103,106,True))
    return '\n'.join(rows)+'\n'

if __name__=='__main__':
    dest=Path(__file__).parents[1]/'resources/assets/fwnocturne/well.txt'
    data=approved()
    if '--write' in sys.argv:dest.write_bytes(data.encode('ascii'))
    assert data==dest.read_text('ascii')
    from collections import Counter
    counts=Counter(b[3] for b in windows())
    print('Glazed floors',dict(counts),'side panels',28,'runs',len(data.splitlines()))
    pts=[(2168,141,-2829),(2165,141,-2840),(2154,150,-2816),(2168,150,-2813),(2182,150,-2816),(2171,141,-2840),(2171,141,-2829)]
    steps=[len(path(a,b))-1 for a,b in zip(pts,pts[1:])]
    print('walkable gallery',steps,sum(steps))
    installed={}
    for line in data.splitlines():
        x,z,low,high,old,new=line.split()
        for y in range(int(low),int(high)+1):
            pos=(int(x),y,int(z))
            assert pos not in installed and block(*pos)==old
            installed[pos]=new
    assert len(installed)==3591
    assert sum(block(*p)!=name for p,name in installed.items())==1817
    assert not set(installed).intersection(tuple(r['pos']) for r in inventory(rt/'Frost1211'))
    print('Volume',len(installed),'checked, 1817 edits, 0 containers')
    probes=[(2257,146,-2838),(2127,103,-2846),(2234,103,-2820),(2202,65,-2832),(2168,65,-2804)]
    for start,h,g,exp in [((2168,141,-2783),False,False,'10000'),((2195,103,-2832),False,False,'01000'),((2195,103,-2832),True,False,'01100'),((2195,103,-2832),True,True,'01111')]:
        reach=flood(start,h,g)
        observed=''.join('1' if p in reach else '0' for p in probes)
        after=flood(start,h,g,installed)
        revised=''.join('1' if p in after else '0' for p in probes)
        print('reachability',start,h,g,len(reach),observed,'->',len(after),revised)
        assert observed==exp and revised==exp
        assert reach.keys()==after.keys(), "changed set of reachable cells"
        if start[1]==141:
            for l in (Path(__file__).parents[1]/'qa/lower.txt').read_text('utf8').splitlines():
                p=tuple(map(int,l.split()))
                assert p in after or block(*p).endswith('stairs'),p
