"""Read the actual Anvil data, not a reconstruction of StageCache.stock."""
import csv, hashlib, io, json, sys, zlib, gzip
from collections import Counter
from pathlib import Path
import nbtlib as nbt

ROOT=Path(__file__).resolve().parents[2]
RES=ROOT/'theatre/resources'
def rows(name):
    with (RES/name).open(encoding='utf-8') as f: return list(csv.reader(f,delimiter='\t'))
def xyz(row):
    x,y,d=map(int,row[1:4])
    return (1662+x,y,-1597-d)
def chunk(world,x,z,kind="region"):
    assert kind in ("region","entities")
    region=world/f'{kind}/r.{x>>5}.{z>>5}.mca'
    with region.open('rb') as f:
        f.seek(((x&31)+(z&31)*32)*4)
        offset=int.from_bytes(f.read(3),'big')
        if not offset: return None
        f.seek(offset*4096)
        size=int.from_bytes(f.read(4),'big')
        codec=f.read(1)[0]
        data=f.read(size-1)
    return nbt.File.parse(io.BytesIO({1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[codec](data)))
def inside(x,y,z):
    x,d=x-1662,-1597-z
    return (-19<=x<=126 and -5<=d<=99 and -45<=y<=57 or
            -4<=x<=4 and -15<=d<-7 and 63<=y<=72 or
            -9<=x<=9 and -7<=d<=28 and 46<y<=82 or
            -22<=x<=-8 and -4<=d<=6 and 65<=y<=72)
def snapshot(world):
    seed=int(nbt.load(world/'level.dat')['Data']['WorldGenSettings']['seed'])
    data=rows('snow.tsv')
    anchors={xyz(r):r[4:] for r in data if r[0]=='loot'}
    assert len(anchors)==30
    props={xyz(r):r[4:] for r in data if r[0]=='prop'}
    observed=set()
    items={}
    ids=Counter()
    book=nbt.load(world/'data/frost_snow_play.dat')['data']
    loc=int(book['Anchor'])
    old=(1662<<38)|((-1597&0x3ffffff)<<12)|68
    new=(-429<<38)|((-3308&0x3ffffff)<<12)|68
    assert loc in (old,new)
    shifts=[(0,0)] if loc==old else [(0,0),(-2091,-1711)]
    for dx,dz in shifts:
      for cx in range((1640+dx)>>4,((1788+dx)>>4)+1):
        for cz in range((-1696+dz)>>4,((-1582+dz)>>4)+1):
            c=chunk(world,cx,cz)
            if c is None:continue
            for b in c['block_entities']:
                pos=tuple(int(b[k]) for k in 'xyz')
                pos=(pos[0]-dx,pos[1],pos[2]-dz)
                if not inside(*pos):continue
                if loc==new and dx==0:
                    assert str(b['id'])!='frosttheatre:stage_prop','A prop remains at spawn'
                    if pos in anchors:raise AssertionError(('Old cache',pos))
                if str(b['id'])=='frosttheatre:stage_prop':
                    assert pos not in observed,('Duplicated prop',pos)
                    observed.add(pos)
                if loc==new and dx!=0 and pos not in anchors:
                    assert not any(key in b for key in ('StageInventory','LootTable','Items')),('Extra inventory',b)
                    continue
                ids[str(b['id'])]+=1
                if pos not in anchors and not any(k in b for k in ('StageInventory','Items','LootTable','LootTableSeed','inventory','Inventory')):continue
                assert pos not in items
                inv=b.get('StageInventory',b)
                x,y,z=pos
                value=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&4095)
                items[pos]=dict(pos=pos,source=anchors.get(pos),prop=props.get(pos),id=str(b['id']),
                                model=str(b.get('Model','')),LootTable=inv.get('LootTable'),LootTableSeed=inv.get('LootTableSeed'),
                                stockSeed=(seed^value) if pos in anchors else None,
                                inventory=inv.snbt() if inv is not b else {k:b[k].snbt() for k in ('Items','inventory','Inventory') if k in b})
                if pos in anchors:assert 'StageInventory' in b
    assert observed==set(props),('Missing or extra prop',observed^set(props))
    print(len(observed),'unique theatre props,',len(anchors),'cache anchors')
    assert anchors.keys()<=items.keys(),anchors.keys()-items.keys()
    print('Block entities:',ids,'Inventories:',len(items),'Additional:',items.keys()-anchors.keys())
    return dict(seed=seed,containers=[items[k] for k in sorted(items)])
def digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()
if __name__=='__main__':
    world=Path(sys.argv[1])
    target=Path(sys.argv[2])
    content=json.dumps(snapshot(world),ensure_ascii=False,indent=2)+'\n'
    if target.exists():
        if target.read_text('utf-8')!=content:
            import difflib
            print('\n'.join(difflib.unified_diff(target.read_text('utf-8').splitlines(),content.splitlines()))[:2000])
            raise SystemExit('Inventory mismatch')
        print('Match',digest(target))
    else:
        target.write_text(content,encoding='utf-8',newline='\n')
        print('Recorded',digest(target))
