"""Read Anvil/NBT without loading or unpacking loot. No save operations."""
from pathlib import Path
import zlib,struct,io,json,hashlib,sys,csv,collections
import nbtlib as n
import numpy as np
HERE=Path(__file__).resolve().parent
OLD=HERE.parent/'31-lynx-fjord'
DATA=OLD/'data'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def chunks(folder):
    for rx in range(7,9):
        for rz in (-1,0):
            p=folder/f'r.{rx}.{rz}.mca'
            if not p.exists():continue
            with p.open('rb') as f:
                loc=f.read(4096)
                for i,(v,) in enumerate(struct.iter_unpack('>I',loc)):
                    cx,cz=rx*32+i%32,rz*32+i//32
                    if not (v and 230<=cx<=270 and -26<=cz<=10):continue
                    f.seek((v>>8)*4096)
                    L,c=struct.unpack('>IB',f.read(5))
                    assert c in (1,2,3) and L<=(v&255)*4096
                    b=f.read(L-1)
                    yield cx,cz,n.File.parse(io.BytesIO(b if c==3 else zlib.decompress(b,47)))
def decode(bs):
    p=bs['palette']
    if len(p)==1:return np.zeros(4096,dtype='i2')
    bits=max(4,(len(p)-1).bit_length())
    i=np.arange(4096,dtype='uint64')
    return ((np.asarray(bs['data'],dtype='uint64')[i//(64//bits)]>>((i%(64//bits))*bits))&((1<<bits)-1)).astype('i2')
def collect(w,out):
    out.mkdir(exist_ok=True,parents=True)
    records=[]; counter=collections.Counter(); lucky=[]
    pal={'air':0}; grid=np.zeros((152,368,448),dtype='uint16')
    def item(b,kind):
        key=str(b['id'])
        counter[key]+=1
        if not (any(t in b for t in ('Items','LootTable','LootTableSeed','Item','RecordItem','Book','item','inventory')) or
                any(t in key for t in ('chest','barrel','shulker','furnace','smoker','dropper','dispenser','hopper','pot','crafter','brewing','lectern','vault','jukebox','bookshelf','campfire','shelf','storage','depot','basin','crate','cache','lucky'))):return
        pos=list(map(int,(b[k] for k in 'xyz'))) if kind=='block' else list(map(float,b['Pos']))
        records.append(dict(kind=kind,pos=pos,id=key,table=str(b.get('LootTable','')) or None,seed=int(b['LootTableSeed']) if 'LootTableSeed' in b else None,items=b['Items'].snbt() if 'Items' in b else None,nbt=b.snbt()))
    ids=[]
    for cx,cz,r in chunks(w/'region'):
        ids.append([cx,cz])
        assert cx==r['xPos'] and cz==r['zPos']
        for b in r.get('block_entities',[]):item(b,'block')
        if not (234<=cx<262 and -20<=cz<3):continue
        for sec in r.get('sections',[]):
            y=int(sec['Y'])*16-32
            if 'block_states' not in sec or y<0 or y>=152:continue
            bs=sec['block_states']
            lookup=[]
            for b in bs['palette']:
                name=str(b['Name']).removeprefix('minecraft:')
                if 'Properties' in b:
                    name+='['+','.join(f'{k}={v}' for k,v in sorted(b['Properties'].items()))+']'
                lookup.append(pal.setdefault(name,len(pal)))
            a=np.array(lookup,dtype='uint16')[decode(bs)].reshape((16,16,16))
            for j,b in enumerate(bs['palette']):
                if b['Name'].startswith('luckygroundwork:'):
                    for dy,dz,dx in zip(*np.where(a==lookup[j])):
                        lucky.append([int(cx*16+dx),int(y+32+dy),int(cz*16+dz),str(b['Name'])])
            z=(cz+20)*16;x=(cx-234)*16
            grid[y:y+16,z:z+16,x:x+16]=a[:min(16,152-y)]
    for cx,cz,r in chunks(w/'entities'):
        for b in r['Entities']:
            if 'minecart' in b['id'] or 'boat' in b['id']:item(b,'entity')
    def dump(k,obj): (out/(k+'.json')).write_text(json.dumps(obj,ensure_ascii=False,indent=2,sort_keys=True)+'\n','utf8')
    records.sort(key=lambda r:r['pos'])
    dump('storage',records)
    dump('lucky',sorted(lucky))
    dump('types',counter)
    dump('chunks',ids)
    np.savez_compressed(out/'blocks.npz',a=grid,p=list(pal))
    dump('progress',{k:int(v) for k,v in n.load(w/'data/bluetrace_route.dat')['data'].items()})
    stock={}
    for key,x,y,z,kind,t,*_ in csv.reader((w.parent/'hooks.csv').read_text().splitlines()):
        if kind!='chest':continue
        t=int(t)
        stock[key]=[int(x),int(y)-2,int(z),{10:['baked_potato',5+2*t],16:['arrow',12+4*t],
            12:['diamond_sword' if t==2 else 'crossbow' if key=='closet' else 'shield' if t==1 else 'honey_bottle',1],
            14:['golden_apple' if t==2 else 'spectral_arrow' if key=='closet' else 'cooked_salmon',2 if t==2 else 6]}]
    stock['hatch']=[3930,122,-150,{}]
    stock['basin_cache_v1']=[3910,98,-242,{11:['golden_apple',2],13:['spectral_arrow',12],15:['cooked_beef',5]}]
    dump('deferred',stock)
    files=[*w.parent.glob('*.csv'),*w.parent.glob('mods/*.jar'),*w.glob('*.tsv'),*w.glob('*.nbt'),*w.glob('region/r.[78].*.mca')]
    dump('hashes',{f.relative_to(w.parent).as_posix():sha(f) for f in files})
    print('chunks',len(ids),'storage',collections.Counter(b['id'] for b in records),'types',counter,'palette',len(pal))
    print('protected',[(b['id'],b['pos']) for b in records if 3786<=b['pos'][0]<=4178 and -301<=b['pos'][2]<=-16][:50])
if __name__=='__main__':collect(Path(sys.argv[1]),Path(sys.argv[2]))
