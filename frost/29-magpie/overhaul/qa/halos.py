"""Optical halo only. No replacement light blocks, lantern models, textures or light values."""
from loom import *
import math,hashlib
# Revision immediately preceding the optical layer. This is intentionally a different
# comparison from the W11 plot, which preceded the new bridges and the forest entrance.
BEFORE_GLOW='fe5afc9faec89b979650113d4f2ebfbc36ab90a4dae4e200dd2485ee9dd572ba'
def lanterns(files=None):
    names,v=layout()
    indexes=[k for k,n in enumerate(names) if n.split('[')[0] in ('lantern','soul_lantern')]
    locations={(int(x)-64,int(y)-96,int(d)-64):names[v[x,y,d]] for x,y,d in zip(*np.where(np.isin(v,indexes)))}
    for path in ('inlay','vaults'):
        raw=files[path] if files else (BUNDLE/(path+'.tsv.gz')).read_bytes()
        for ln in gzip.decompress(raw).decode('utf8').splitlines():
            x,y,d,_,entry=ln.strip().split('\t')
            locations[int(x),int(y),int(d)]=entry
    for s in (-1,1):
        for d in (8,13):
            for y in range(65,74):locations.pop((3*s,y,-d),None)
            top=max(70,68+(d-7)//2)+2
            locations[3*s,top,-d]='lantern'
    return {p:b for p,b in locations.items() if b.split('[')[0] in ('lantern','soul_lantern')}
def verify(world):
    from footprint import Footprint,GROVE
    src=Footprint(Path(world),GROVE)
    v=src.values
    ids=[i for i,n in enumerate(src.names) if n.split('[')[0] in ('minecraft:lantern','minecraft:soul_lantern')]
    actual={(int(x),int(y),-int(d)):src.names[v[j]] for j in np.flatnonzero(np.isin(v,ids)) for x,y,d in (src.coords[j],)}
    expected=lanterns()
    assert actual.keys()==expected.keys()
    for p,item in expected.items():
        assert actual[p].startswith('minecraft:'+item.split('[')[0]+'[')
        assert ('hanging=true' in item)==('hanging=true' in actual[p])
    print('Layout and installed lantern blocks match at all',len(actual),'centres')
    return actual
def continuity(world):
    """Match the closed play world, the pre-halo plan, the installation and the W11 textures."""
    import subprocess,zipfile
    from build import OUT,ORIG,sha
    def git(path):
        return subprocess.check_output(['git','show',BEFORE_GLOW+':frost/29-magpie/theatre/'+path])
    actual=verify(world)
    plan=lanterns({key:git('resources/assets/frosttheatre/decor/'+key+'.tsv.gz') for key in ('inlay','vaults')})
    assert plan==lanterns()
    rows=[]
    for (x,y,d),name in sorted(plan.items()):
        state=actual[x,y,d]
        assert 'waterlogged=false' in state
        rows.append(dict(position=[x-429,y,-3308-d],original=name,installed=state))
    digest=lambda b:hashlib.sha256(b).hexdigest()
    compiled=OUT/ORIG.name
    with zipfile.ZipFile(ORIG) as w,zipfile.ZipFile(compiled) as cur:
        retained={name:digest(w.read(name)) for name in w.namelist() if name.endswith(('.trace','.png','.rig'))}
        assert len(retained)==19 and all(digest(cur.read(name))==value for name,value in retained.items())
        assert not any(name.startswith('assets/minecraft/') and 'lantern' in name for name in cur.namelist())
        assert git('resources/snow.bin.gz')==cur.read('snow.bin.gz')
        packed=cur.read('assets/frosttheatre/decor/lanterns.bin')
        assert packed==encode(plan)
    return dict(preHalo=BEFORE_GLOW,archive=sha(compiled),baseline=sha(ORIG),unchangedW11=retained,
                pack=digest(packed),fixtures=rows,warm=sum(row['original'].startswith('lantern') for row in rows),
                cold=sum(row['original'].startswith('soul_') for row in rows),
                hanging=sum('hanging=true' in row['original'] for row in rows))
def sprite():
    # An additive beam of light. RGB vanishes at the edge, including the corners at mip zero.
    size=128
    def pixel(x,y):
        r2=((x+.5)/size*2-1)**2+((y+.5)/size*2-1)**2
        core=.47*math.exp(-44*r2)+.32*math.exp(-9*r2)+.21*math.exp(-3.9*r2)
        value=round(max(0,min(1,(1-r2)*2.5))*core*255)
        return bytes((value,value,value,255))
    raw=b''.join(b'\0'+b''.join(pixel(x,y) for x in range(size)) for y in range(size))
    def tag(k,p):return struct.pack('>I',len(p))+k+p+struct.pack('>I',zlib.crc32(k+p))
    return (b'\x89PNG\r\n\x1a\n'+tag(b'IHDR',struct.pack('>IIBBBBB',size,size,8,6,0,0,0))+
            tag(b'IDAT',zlib.compress(raw,9))+tag(b'IEND',b''))
def encode(entries):
    assert len(entries)==375
    binary=(struct.pack('>IH',0x474c4f31,len(entries))+
        b''.join(struct.pack('>hhhB',*p,int(b.startswith('soul_'))+2*int('hanging=true' in b)) for p,b in sorted(entries.items())))
    # Freeze all lamp addresses, types and attachment modes from the pre-halo theatre.
    assert hashlib.sha256(binary).hexdigest()=='b3b722cd42624243aebb152ae0bc987196564e8a8a40ebdb1501952371ac26d2'
    return binary
def write():
    entries=lanterns()
    print(Counter(v.split('[')[0] for v in entries.values()))
    (BUNDLE/'lanterns.bin').write_bytes(encode(entries))
    (BUNDLE/'falloff.png').write_bytes(sprite())
if __name__=='__main__':
    if len(sys.argv)>1:verify(sys.argv[1])
    else:write()
