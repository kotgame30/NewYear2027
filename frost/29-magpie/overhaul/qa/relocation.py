"""Additional read-only checks on a W11 source before building a disposable copy.
A block made of naturally occurring stone can still be a player construction.
Verify the actual cells of all previously generated destination chunks against
the clean W11 grove, independently of SnowBuild's runtime block checks.
"""
from footprint import Footprint,GROVE,chunk,voxels,np
from pathlib import Path
import hashlib,json

def terrain_hash(area,section,index):
    # Only cells incorporated into the theatre. No changes to neighbouring terrain.
    source=area.world_coords[index]
    code=np.zeros(len(index),dtype=np.int32)
    palette={'?':0}
    parts={int(s['Y'])*16:list(map(Footprint.spec,s['block_states']['palette'])) for s in section['sections'] if 'block_states'in s}
    for y,_,arr in voxels(section):
        sub=source[:,1]//16==y//16
        if not sub.any():continue
        aligned=[palette.setdefault(name,len(palette)) for name in parts[y]]
        code[sub]=np.take(aligned,arr[tuple((source[sub]&15).T)])
    assert np.all(code>0),'Missing cells in the saved forest'
    used,sequence=np.unique(code,return_inverse=True)
    names=list(palette)
    remap=sorted(names[i] for i in used)
    values=np.asarray([remap.index(names[k]) for k in used],dtype='>u2')[sequence.flatten()]
    return hashlib.sha256('\n'.join(remap).encode('utf-8')+b'\0'+values.tobytes()).hexdigest()

def sites(source):
    area=Footprint(source,GROVE)
    for x,z,index in area.segments:
        p=source/f'region/r.{x>>5}.{z>>5}.mca'
        c=chunk(source,x,z) if p.is_file() else None
        if not c or c['Status']!='minecraft:full':continue
        yield f'{x},{z}',terrain_hash(area,c,index)

REFERENCE=Path(__file__).with_name('transfer')/'w11-grove.json'
def encode(virgin):
    entries=dict(sites(virgin))
    assert len(entries)==83
    text=json.dumps(entries,sort_keys=True,indent=2)+'\n'
    if REFERENCE.exists():assert REFERENCE.read_text('ascii')==text
    else:REFERENCE.write_text(text,'ascii',newline='\n')

def verify_sites(entries):
    mapping=json.loads(REFERENCE.read_text('ascii'))
    assert len(mapping)==83
    n=0
    for key,value in entries:
        if mapping.get(key)!=value:
            raise ValueError(f'Changed forest at chunk {key}. No automatic transfer.')
        n+=1
    print('Forest before transfer:',n,'full chunks identical to W11;',83-n,'will generate normally',flush=True)

def occupied(obj):
    name=str(obj['id'])
    if name=='minecraft:experience_orb':return False
    identity=('Owner','OwnerUUID','Thrower','CustomName','Leash','leash','SaddleItem','Passengers')
    if any(key in obj for key in identity):return True
    # W11 may already have loose, unowned lanterns under the entrance.
    # A player-thrown or customised stack must not be buried by the move.
    if name=='minecraft:item':return bool(obj.get('Item',{}).get('components'))
    if name.endswith((':minecart',':boat',':raft','_minecart','_boat','_raft',
                      'item_frame','armor_stand','painting','item_display','block_display')):return True
    if any(key in obj for key in ('Items','LootTable','Inventory','Item')):return True
    return any(obj.get(key) for key in ('Tame','ChestedHorse','Saddle','PersistenceRequired'))

def exposed(pos,base):
    import math
    from survey import block
    x,y,z=map(math.floor,pos)
    i=x-base[0];d=base[2]-z
    if i< -24 or i>130 or d< -46 or d>101 or not -49<=y<=86:return False
    # Cover the block of the body and its six direct neighbours. An item frame and
    # its supporting wall can be on opposite sides of the footprint boundary.
    return any(block(i+a,y+b,d+c)!='skip' for a,b,c in
        ((0,0,0),(0,1,0),(0,-1,0),(1,0,0),(-1,0,0),(0,0,1),(0,0,-1)))

def check_entity(obj,base):
    if exposed(obj["Pos"],base) and occupied(obj):
        x,y,z=map(float,obj["Pos"])
        raise ValueError(f'Saved vehicle, inventory, decoration or owned entity {obj["id"]} at {x},{y},{z}. No automatic transfer.')

def mobiles(world,base):
    area=Footprint(world,base)
    seen=set()
    for x,z,_ in area.segments:
        for i,j in ((x,z),(x+1,z),(x-1,z),(x,z-1),(x,z+1)):
            if (i,j) in seen:continue
            seen.add((i,j))
            if not (world/f'entities/r.{i>>5}.{j>>5}.mca').is_file():continue
            data=chunk(world,i,j,'entities')
            if data is None:continue
            for obj in data.get('Entities',[]):check_entity(obj,base)

def check_world(world):
    from footprint import BEFORE
    verify_sites(sites(world))
    for base in (BEFORE,GROVE):mobiles(world,base)
    print('No saved vehicles or owned entities in either footprint',flush=True)
