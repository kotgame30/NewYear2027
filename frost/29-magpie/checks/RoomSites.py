"""Check exported actor starts against actual blocks. No server, generator or loaded save required."""
import gzip, struct, itertools
from pathlib import Path
src=Path(__file__).resolve().parents[1]
resources=src/'theatre/resources'
with gzip.open(resources/'snow.bin.gz','rb') as data:
    def uint(): return struct.unpack('>I',data.read(4))[0]
    def string(): return data.read(struct.unpack('>H',data.read(2))[0]).decode('ascii')
    palette=[string() for _ in range(uint())]
    n=uint()
    blocks={(x,y+68,-z):palette[k] for x,y,z,k in struct.iter_unpack('>hhhh',data.read())}
assert len(blocks)==n
rows=[i.split('\t') for i in (resources/'snow.tsv').read_text('utf8').splitlines()]
casts={'rag':[(-1,1),(1,1),(0,-1)], 'duet':[(-1,1),(1,1)],'jumper':[(-1,1)],'guard':[(1,1)],
       'prompt':[(0,1)],'thread':[(0,1)],'curtain':[(1,1)]}
def block(x,y,d):return blocks.get((x,y,d),'skip')
def positions(rows):
    for line in rows:
        if line[0]!='fight':continue
        x,y,d,key,kind,a,b=line[1:]
        x,y,d,a,b=map(int,(x,y,d,a,b))
        yield key,kind,x,y,d,a,b

solid={'spruce_planks','stripped_spruce_wood','dark_oak_planks','polished_andesite',
       'mangrove_planks','red_wool','waxed_cut_copper','sea_lantern','ochre_froglight'}
def open_column(x,y,d,height):
    return block(x,y-1,d) in solid and all(block(x,y+h,d)=='air' for h in range(height))
def flood(points,start):
    assert start in points
    seen={start}
    q=[start]
    for i,j in q:
        for neighbor in ((i-1,j),(i+1,j),(i,j-1),(i,j+1)):
            if neighbor in points and neighbor not in seen:
                seen.add(neighbor)
                q.append(neighbor)
    return seen

count=0
assert len(list(positions(rows)))==8
for key,kind,x,y,d,a,b in positions(rows):
    cells=set(itertools.product(range(-a,a+1),range(-b,b+1)))
    walk={p for p in cells if open_column(x+p[0],y,d+p[1],2)}
    assert flood(walk,(0,0))==walk,key
    doors=[]
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        line=[(a*dx+r*dz,b*dz+r*dx) for r in (-1,0,1)]
        if all((i,j) in walk and all(block(x+i+dx,y+h,d+j+dz)=='air' for h in (0,1)) for i,j in line):
            doors.append((dx,dz))
    assert len(doors)>=2,(key,doors)
    height=4 if kind=='curtain' else 2
    # More conservative than the hitboxes: require a full 3x3 with a flat floor.
    wide={p for p in cells if all((p[0]+i,p[1]+j) in cells and
         open_column(x+p[0]+i,y,d+p[1]+j,height)
         for i,j in itertools.product(range(-1,2),repeat=2))}
    safe=flood(wide,(0,0))
    assert len(safe)>=24
    for hx,hz in casts[kind]:
        slot=hx*min(3,a-1),hz*min(2,b-1)
        assert slot in safe,(key,slot)
        count+=1
    print(key,'actors',len(casts[kind]),'open',len(walk),'body lanes',len(safe),'doors',len(doors))
assert count==13
assert open_column(0,68,0,2)
assert all(block(x,y,d)=='air' for x in range(23,26) for y in range(-18,8) for d in range(56,59))
assert all(block(26,y,d)=='air' for y in [-18,-17,-16,3,4,5] for d in range(56,59))
print('PASS: 8 rooms, 13 start positions, ticket office return, lift shaft and both gates.')
