"""Read-only W11 chain of custody. Run on a stopped world (untouched or played)."""
from pathlib import Path as P
import argparse, json, zipfile, re, nbtlib
from audit import baseline, inventory, digest

here=P(__file__).parent.resolve()
lock=json.loads((here/'baseline.json').read_text('utf8'))
def require(condition,reason):
    if not condition:raise ValueError(reason)
def typed(n):
    # NBT numerics compare by value in Python. Remember the tag id of every single
    # value as well (e.g. Slot: 1b must not silently become Slot: 1).
    if isinstance(n,nbtlib.Compound):
        v=tuple((key,typed(val)) for key,val in sorted(n.items()))
    elif isinstance(n,nbtlib.List):
        v=(n.subtype.tag_id,tuple(map(typed,n)))
    else:v=n.snbt()
    return n.tag_id,v
def compare(a,b):
    def keyed(rows):
        result={tuple(r['pos']):nbtlib.parse_nbt(r['nbt']) for r in rows}
        require(len(result)==len(rows),'duplicated block entity')
        return result
    aa,bb=keyed(a),keyed(b)
    require(aa.keys()==bb.keys(),('container locations',aa.keys()^bb.keys()))
    for pos,expected in aa.items():
        current=bb[pos]
        require(typed(current)==typed(expected),(pos,'NBT mismatch',expected,current))
        for key in ('LootTable','LootTableSeed','Items'):
            require((key in expected)==(key in current) and type(current.get(key))==type(expected.get(key)),(pos,key))
def lamp_bank(raw):
    import io
    f=io.BytesIO(raw)
    def uint(n=4):return int.from_bytes(f.read(n),'big')
    def key():return f.read(uint(2)).decode('utf8')
    require(f.read(4)==b'NTH1','north format')
    out={}
    for _ in range(uint()):
        offset=f.tell()
        name=key();parts=uint()
        for _ in range(parts):
            key();f.seek(96*uint(),1)
        f.seek(48*parts,1)
        for _ in range(uint()):
            key();f.seek(48*parts*uint(),1)
        f.seek(24,1)
        if name in {'workshop_lamp','oven_lamp','nightpost','chandelier','sconce','dome_lantern'}:
            out[name]=digest(raw[offset:f.tell()])
    require(f.tell()==len(raw) and len(out)==6,'incomplete lamp bank')
    return out
def check_lamps(old,new):
    a='assets/fwlastlightdecor/'
    maps='textures/north.png'
    require(old.read(a+maps)==new.read(a+maps),'original lamp atlas')
    expected=lamp_bank(old.read(a+'north.bin'))
    require(expected==lamp_bank(new.read(a+'north.bin')),'lamp model or motion changed')
    def loc(z):
        return [r for r in z.read(a+'placements.csv').decode('utf-8-sig').splitlines() if ',' in r and r.split(',')[1] in expected]
    require(loc(old)==loc(new),'lamp positions, scale or yaw')
    print('PASS W11 fixture records, original atlas, rotation, scale and anchors')
def code(rt,patch):
    require(baseline(rt)==lock,'W11 base changed')
    print('W11 matched',len(lock['hashes']),'SHA-256 digests, including world region and all Aurora files')
    for jar in ['Nocturne.jar','FrostLastLightDecor.jar']:
        with zipfile.ZipFile(rt/'mods'/jar) as old,zipfile.ZipFile(patch/jar) as new:
            require(len(set(new.namelist()))==len(new.namelist()),'duplicate jar entries')
            require(not (set(old.namelist())-set(new.namelist())), 'missing original files')
            changed=[f for f in new.namelist() if f not in old.namelist() or new.read(f)!=old.read(f)]
            if jar=='Nocturne.jar' and 'fwnocturne.approach.json' in changed:
                from checks.stairs import check
                scoped=check(old,new)
            else:scoped=set()
            for f in changed:
                if f in scoped:continue
                require(re.fullmatch(r'fw/ll/(?:Actor|Combat|RigidPose|MirrorStep|Glasshouse|Hunt|Light|Nocturne|Visual|Chimes|Conservatory|Skylight|Silver|GlassTrim|GlassBoundary)(?:\$\w+)?\.class|fw/orangery/(?:NorthAssets|NorthRender|Lumen|Afterglow|CourtLens|LampLight)(?:\$\w+)?\.class|assets/fwnocturne/(?:well\.txt|[0145]\.bin|trim[0-5]\.bin|lang/\w+\.json|sounds\.json|sounds/[a-z_]+\.ogg|textures/(?:patina|putty|crossbill|sprigs|terracotta)\.png)|assets/fwlastlightdecor/(?:lanterns\.txt|north\.bin|placements\.csv|(?:textures/)?[a-z_]+\.png)',f),('unreviewed jar change',f))
            if jar=='Nocturne.jar':
                for f in ['SteamLine','Rekindle','GlassThreshold','ArenaRails','Zone','Shelter','CastSpacing','Resonance','WeakSpot']:
                    k='fw/ll/'+f+'.class'
                    require(new.read(k)==old.read(k),'unapproved change '+k)
                require(len([i for i in new.namelist() if i.endswith('.ogg')])>=16,'incomplete audio')
            else:
                if 'fw/orangery/LampLight.class' in new.namelist():check_lamps(old,new)
                if 'assets/fwlastlightdecor/lanterns.txt' in new.namelist():
                    from lanterns import positions
                    require(new.read('assets/fwlastlightdecor/lanterns.txt')==positions(rt/'Frost1211'),'vanilla lantern coverage')
                k='assets/fwlastlightdecor/placements.csv'
                require(new.read(k).startswith(old.read(k).rstrip()),'changed original placement')
            print(jar,digest((patch/jar).read_bytes()),len(changed),'reviewed entries')
def check_save(world,ref,target):
    actual=inventory(world)
    if target:
        target.write_text(json.dumps(actual,ensure_ascii=False,indent=2)+'\n','utf8')
    expected=json.loads(ref.read_text('utf8')) if ref else lock['raw']
    compare(expected,actual)
    print('NBT PASS',len(actual),'containers,',sum(len(row['Items']) for row in actual),'stacks, all tags and positions match')
    return actual
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('runtime',type=P)
    p.add_argument('patch',type=P)
    p.add_argument('world',nargs='?',type=P)
    p.add_argument('--compare',type=P)
    p.add_argument('--save',type=P)
    a=p.parse_args()
    code(a.runtime,a.patch)
    check_save(a.world or a.runtime/'Frost1211',a.compare,a.save)
