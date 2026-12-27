"""Read-only inventory of an offline W11 save. Never opens containers in game."""
from pathlib import Path
import nbtlib, io, zlib, hashlib, json, re, sys, zipfile, collections
def digest(b):return hashlib.sha256(b).hexdigest()
def chunks(world):
    data=(world/'region/r.4.-6.mca').read_bytes()
    for i in range(1024):
        x,z=128+i%32,-192+i//32
        if not (130<=x<=143 and -180<=z<=-168):continue
        pos=int.from_bytes(data[i*4:i*4+3],'big')*4096
        if not pos:continue
        size=int.from_bytes(data[pos:pos+4],'big')
        assert data[pos+4]==2
        n=nbtlib.File.parse(io.BytesIO(zlib.decompress(data[pos+5:pos+4+size])))
        assert (n['xPos'],n['zPos'])==(x,z)
        yield n
def inventory(world):
    result=[]
    for n in chunks(world):
        for b in n.get('block_entities',[]):
            x,y,z=map(int,(b['x'],b['y'],b['z']))
            if not (2087<=x<=2295 and -2879<=z<=-2674 and 52<=y<=182):continue
            if 'Items' not in b and 'LootTable' not in b and not re.search('barrel|chest|hopper|furnace|dispenser|dropper|brewing|shulker|crafter',str(b['id'])):continue
            result.append(dict(pos=[x,y,z],id=str(b['id']),LootTable=b.get('LootTable'),LootTableSeed=int(b['LootTableSeed']) if 'LootTableSeed' in b else None,Items=[s.snbt() for s in b.get('Items',[])],nbt=b.snbt()))
    return sorted(result,key=lambda i:i['pos'])
def baseline(rt):
    world=rt/'Frost1211'
    pack=world/'datapacks/aurora'
    fn=pack/'data/aurora/function'
    loot={}
    for l in (fn/'cache/init.mcfunction').read_text().splitlines():
        p,i=re.search(r'if loaded (.*?) if block .*cache/(\d+)',l).groups()
        loot[p]=re.search(r'LootTable:"([^"]+)"',(fn/('cache/'+i+'.mcfunction')).read_text()).group(1)
    raw=inventory(world)
    assert len(loot)==10 and {tuple(map(int,p.split())) for p in loot}=={tuple(i['pos']) for i in raw}
    with zipfile.ZipFile(rt/'mods/FrostLastLightDecor.jar') as d,zipfile.ZipFile(rt/'mods/Nocturne.jar') as a:
        layout=d.read('assets/fwlastlightdecor/placements.csv').decode('utf-8-sig').splitlines()
        posts=a.read('assets/fwnocturne/posts.txt').decode().splitlines()
    return dict(base='e683b3ea985027965a707f8d9d778b2d195b242da11b79d26e563bf7b981b8f8',
        hashes={f.relative_to(rt).as_posix():digest(f.read_bytes()) for f in sorted([*(rt/'mods').glob('*.jar'),world/'region/r.4.-6.mca',*pack.rglob('*')]) if f.is_file()},
        raw=raw,initial_tables=loot,decor=collections.Counter(l.split(',')[1] for l in layout),
        posts=collections.Counter(l.split()[1] for l in posts))
if __name__=='__main__':
    data=baseline(Path(sys.argv[1]))
    print(len(data['raw']),data['initial_tables'],sum(data['decor'].values()),data['posts'])
    print(data['raw'][0])
    Path(sys.argv[2]).write_text(json.dumps(data,ensure_ascii=False,indent=2,sort_keys=True)+'\n',encoding='utf8')
