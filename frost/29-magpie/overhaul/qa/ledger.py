"""Audit an actual closed fresh installation and produce an explicit 1:1 document.
The canary chest in the new forest is outside both the theatre footprint and the old 32 entries.
"""
from footprint import *
from build import HERE,OUT,RT,sha,ORIG
import json
GROUND={"minecraft:chests/simple_dungeon":3607001049098313063}
PRE=HERE.parent/'initial.json'
def canary(world):
    x,y,z=-347,25,-3274
    c=chunk(world,x>>4,z>>4)
    chest,=[b for b in c['block_entities'] if [int(b[k]) for k in 'xyz']==[x,y,z]]
    assert str(chest['id'])=='minecraft:chest'
    assert GROUND[str(chest['LootTable'])]==int(chest['LootTableSeed'])
    assert not chest.get('Items')
    return dict(pos=[x,y,z],id='minecraft:chest',LootTable=str(chest['LootTable']),LootTableSeed=int(chest['LootTableSeed']),Items=None)
def exact(world):
    assert __debug__ and world.is_dir()
    data=snapshot(world)
    assert json.dumps(data,ensure_ascii=False,indent=2)+'\n'==PRE.read_text('utf-8')
    nw=Footprint(world,GROVE)
    prev=Footprint(world,BEFORE)
    assert len(nw.inventories)==30
    # A virgin pack has not even generated every chunk in the former mask.
    # Inspect any serialized block entities in those chunks without generating more terrain.
    for cx,cz,_ in prev.segments:
        p=world/f'region/r.{cx>>5}.{cz>>5}.mca'
        c=chunk(world,cx,cz) if p.is_file() else None
        if not c:continue
        for b in c.get('block_entities',()):
            assert not str(b['id']).startswith('frosttheatre:') and 'StageInventory' not in b
        for section in c['sections']:
            for state in section.get('block_states',{}).get('palette',()):
                # Old edited palettes can hold unused entries. Inspect only live indices.
                if str(state['Name']).startswith('frosttheatre:'):
                    for y,names,arr in voxels(c):
                        assert not any(names[j].startswith('frosttheatre:') for j in np.unique(arr))
                    break
    assert len([b for b in nw.block_entities.values() if str(b['id'])=='frosttheatre:stage_prop'])==139
    assert not any(any(n in b for n in ('Items','LootTable','LootTableSeed','inventory','Inventory')) for b in nw.block_entities.values())
    ids=nw.values;cells=np.isin(ids,[j for j,n in enumerate(nw.names) if n.startswith(('frosttheatre:prop_cell[','frosttheatre:stage_prop'))])
    contacts={tuple(map(int,c)) for c in nw.coords[cells]*[1,1,-1]}
    for f in ('vaults','inlay'):
        lines=gzip.decompress((RES/f'assets/frosttheatre/decor/{f}.tsv.gz').read_bytes()).decode().splitlines()
        reserved={tuple(map(int,s.split('\t')[:3])) for s in lines}
        assert not contacts&reserved,(f,len(contacts&reserved),sorted(contacts&reserved)[:4])
    ledger=[]
    seen=set()
    for stock in data['containers']:
        old=stock['pos']
        new=(old[0]-2091,old[1],old[2]-1711) if stock['source'] else old
        if stock['source']:
            k=tuple(a-b for a,b in zip(new,GROVE))
            assert nw.inventories[k]==stock['inventory']
            assert k not in seen;seen.add(k)
        ledger.append({'before':old,'after':new,**{k:v for k,v in stock.items() if k!='pos'}})
    assert seen==set(nw.inventories) and len(ledger)==32
    assert len(contacts)==1532,len(contacts)
    print('Exact inventories 30 + 2. New forest canary',canary(world))
    print(len(contacts),'prop cells checked, no overlaps with added masonry')
    anchors=[]
    for r in rows('snow.tsv'):
        if r[0] in ('room','use','gate','prop','loot'):
            x,y,d=map(int,r[1:4])
            anchors.append(dict(kind=r[0],local=[x,y,d],before=xyz(r),after=[x-429,y,-3308-d],metadata=r[4:]))
    return dict(format=1,seed=data['seed'],sourceJar=sha(ORIG),sourceNBT=sha(PRE),base=GROVE,
                containerMap=ledger,nearby=canary(world),coordinates=anchors)
if __name__=='__main__':
    data=exact(Path(sys.argv[1]) if len(sys.argv)>1 else RT/'Frost1211')
    report=HERE.parent/'moved.json'
    text=json.dumps(data,ensure_ascii=False,indent=2)+'\n'
    if report.exists():assert report.read_text('utf8')==text
    else:report.write_text(text,'utf8',newline='\n')
    print(sha(report),report)
