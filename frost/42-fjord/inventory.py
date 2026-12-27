"""Read the initial serialized inventories. Never opens containers or writes to saves."""
from pathlib import Path
import json,sys
root=Path(__file__).resolve().parents[1]
mag=root/'29-magpie/overhaul'
sys.path.insert(0,str(mag/'qa'))
from footprint import Footprint,BEFORE,GROVE
from snapshot import chunk,nbt

def read(p):
    return json.loads(p.read_bytes())

def block(world,pos):
    x,y,z=pos
    data=chunk(world,x>>4,z>>4)
    b,=[b for b in data['block_entities'] if [int(b[k]) for k in 'xyz']==pos]
    return b

def verify(world):
    glass=read(root/'33-last-light/overhaul/baseline.json')['raw']
    assert len(glass)==10
    for v in glass:
        b=block(world,v['pos'])
        assert b['id']==v['id'] and b['LootTable']==v['LootTable'] and 'LootTableSeed' not in b and 'Items' not in b
    forest=root/'40-white-forest/design'
    origin=read(forest/'site.json')['origin']
    caches=read(forest/'design.json')['chests']
    assert len(caches)==9
    for v in caches:
        b=block(world,[x+y for x,y in zip(origin,v['at'])])
        assert b['id']=='minecraft:barrel' and list(b['Items'])==[nbt.parse_nbt(x) for x in v['items']]
    n=Footprint(world,GROVE)
    expected={tuple(a-b for a,b in zip(v['after'],GROVE)):v['inventory'] for v in read(mag/'moved.json')['containerMap'] if v['source']}
    assert len(expected)==30 and n.inventories==expected
    assert sum(str(b['id'])=='frosttheatre:stage_prop' for b in n.block_entities.values())==139
    for cx,cz,_ in Footprint(world,BEFORE).segments:
        if not (world/f'region/r.{cx>>5}.{cz>>5}.mca').is_file():continue
        c=chunk(world,cx,cz)
        if c:assert not any(str(b['id']).startswith('frosttheatre:') or 'StageInventory' in b for b in c.get('block_entities',()))
    print('PASS 10 glass tables, 9 exact forest barrels, 30 theatre stocks, 139 props, former site clear')

if __name__=='__main__':
    if not __debug__:raise SystemExit('Run with assertions enabled')
    for path in sys.argv[1:]:verify(Path(path))
