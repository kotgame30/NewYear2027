"""Offline, single-use W11 transfer for the Magpie staging profile ONLY.
Target must not exist. Source and terrain template are read-only. No action on the live server.
"""
from footprint import *
from build import PORT,HERE,BASE,RT,OUT,ORIG,compile_java,sha,write
from server import run,disposable
from relocation import check_world,exposed
import socket,tempfile,shutil,zipfile,os
W11='d242ea1cb016a37e49414314372bbf3e745aaa04ce8f70b8243f7a7c64a1bb15'
NATURAL='c001373f4c00ba46c039f5add868639d592593ef150d6c3651bdd71fe20587d0'
TERRAIN_CELLS='fce7b5b859de6aca5e7487c9871fdb6bb8f594caaf1d5bb1759ca688088fcba2'
target=RT/'Frost1211'
GROUND=HERE/'transfer/w11-ground.bin.gz'
STREAM='ef1b4b95ed552bb2f4b6dcfb955f4815f924b666bb5bf16eba50cb9913ca604e'
def ground():
    import io
    # Saved palette of terrain only from a new copy of this exact campaign seed.
    # No chunk data, block entities, players, inventory, spawn, or issued prizes.
    data=gzip.decompress(GROUND.read_bytes())
    if hashlib.sha256(data).hexdigest()!=STREAM:raise ValueError('Incorrect W11 substrate')
    buf=io.BytesIO(data)
    def read(fmt):return struct.unpack('>'+fmt,buf.read(struct.calcsize('>'+fmt)))[0]
    assert read('I')==0x46574d32 and read('q')==20270101
    names=[buf.read(read('H')).decode('ascii') for _ in range(read('H'))]
    n=read('I')
    values=np.frombuffer(buf.read(),dtype='>u2')
    assert n==1570758 and len(values)==n
    with gzip.open(RES/'snow.bin.gz') as f:
        buf=f
        for _ in range(read('I')):f.read(read('H'))
        assert n==read('I')
        xyzd=np.frombuffer(f.read(),dtype='>i2').reshape((n,4)).astype(np.int32)
    order=np.ravel_multi_index(tuple((xyzd[:,:3]*np.array([1,1,-1])+[64,164,64]).T),layout()[1].shape)
    ref=Footprint(GROUND)
    ref.names=names
    ref.__dict__['values']=values[order.argsort()]
    assert ref.cell_hash()==TERRAIN_CELLS
    return ref
def book(world):
    b=nbt.load(world/'data/frost_snow_play.dat')['data']
    assert int(b['Ready'])==1 and int(nbt.load(world/'level.dat')['Data']['WorldGenSettings']['seed'])==20270101
    return b
def prop_shape(f):
    f.values
    return {k:tuple(str(b.get(t,'')) for t in ('id','Model','Scale','Turn')) for k,b in f.block_entities.items()}
def allowed(change):
    # Independent moving elements are reconstructed by the actual game. No replacement of foreign builds.
    (x,y,z),src,dst=change;d=-z
    start=src.split('[')[0].removeprefix('minecraft:')
    end=dst.split('[')[0].removeprefix('minecraft:')
    if start in ('chiseled_copper','copper_bulb') and end in [p+start for p in ('','exposed_','weathered_','oxidized_')]:return True
    if y>=63 and abs(x)<=23 and -15<=d<=28:
        if start==end=='spruce_leaves':return True
        if start in ('snow','air') and end in ('air','snow'):return True
        if start=='lantern' and end=='air' and d==-5 and abs(x) in (2,4):return True
    if 23<=x<=26 and -19<=y<=5 and 56<=d<=58:
        return {start,end}<={'waxed_copper_grate','waxed_cut_copper','waxed_cut_copper_slab','air'}
    for r in rows('snow.tsv'):
        if r[0]!='gate':continue
        i,j,k=map(int,r[1:4])
        if i==x and j<=y<=j+4 and abs(k-d)<=1:
            if (start,end) in (('iron_bars','air'),('iron_bars','iron_bars'),('redstone_block','ochre_froglight')):return True
    if start=='gray_concrete' and end in ('red_terracotta','orange_terracotta','ochre_froglight','sea_lantern'):
        return (x,y,d) in {(81,40,67),(81,34,29),(79,39,74),(78,33,37),(36,35,32),(36,35,36),(41,35,32),(41,35,36)}
    if start=='waxed_chiseled_copper' and end=='sea_lantern':return 55<=x<=57 and y==17 and d==60
    return False
def verify(source,reference):
    b=book(source)
    assert int(b['Anchor'])==((1662<<38)|((-1597&0x3ffffff)<<12)|68),'Source is not at the old location'
    assert reference.fingerprint()==W11,'Expected the W11 reference inputs'
    old=Footprint(source)
    check_build(reference,old)
    check_visitors(source)
    check_world(source)
    return old

def check_build(reference,old):
    assert len(reference.inventories)==30 and set(old.inventories)==set(reference.inventories),'Missing or unexpected inventory'
    assert prop_shape(old)==prop_shape(reference),'Unexpected block entities in the old footprint'
    unknown=[]
    for row in reference.compare(old):
        if not allowed(row):
            unknown.append(row)
            if len(unknown)==5:break
    if unknown:raise ValueError(('Refusing to erase unknown construction',unknown))

def check_visitors(source):
    # No player may return into solid rock. Refuse instead of editing anyone's character.
    def check(data):
        if not data:return
        coords=[]
        if str(data.get('Dimension'))=='minecraft:overworld':coords.append(data['Pos'])
        if 'SpawnX' in data and str(data.get('SpawnDimension','minecraft:overworld'))=='minecraft:overworld':
            coords.append([data['Spawn'+i] for i in 'XYZ'])
        if any(exposed(pos,site) for pos in coords for site in (BEFORE,GROVE)):
            raise ValueError('Take every character outside the work area and check bed positions before copying this save')
    for p in (source/'playerdata').glob('*.dat'):check(nbt.load(p))
    if (source/'level.dat').is_file():check(nbt.load(source/'level.dat')['Data'].get('Player'))

def terrain(natural,dest):
    assert natural.fingerprint()==NATURAL and not natural.block_entities
    # Write a compact palette stream, in exactly the published snow.bin.gz order.
    lookup=np.zeros(layout()[1].shape,dtype='>u2')
    lookup[tuple((natural.coords*np.array([1,1,-1])+[64,96,64]).T)]=natural.values-1
    with gzip.open(RES/'snow.bin.gz') as f:
        read=lambda fmt:struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))[0]
        for j in range(read('I')):f.read(read('H'))
        n=read('I')
        xyzd=np.frombuffer(f.read(),dtype='>i2').reshape((n,4)).astype(np.int32)
    cells=lookup[tuple((xyzd[:,:3]*np.array([1,1,-1])+[64,164,64]).T)]
    assert len(cells)==len(natural.coords)
    active,cells=np.unique(cells,return_inverse=True)
    cells=cells.reshape(-1)
    palette=[natural.names[i+1].encode('ascii') for i in active]
    out=struct.pack('>IqH',0x46574d32,20270101,len(palette))
    out+=b''.join(struct.pack('>H',len(m))+m for m in palette)
    out+=struct.pack('>I',len(cells))+cells.astype('>u2').tobytes()
    dest.write_bytes(gzip.compress(out,mtime=0))
def tooling():
    source=OUT/ORIG.name
    one=OUT/'move-once.jar'
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        folder=Path(folder);cl=folder/'out'
        script=(BASE/'theatre/src/fw/theatre/SnowPlay.java').read_text('utf8')
        start=script.index('  // SavedData storage catches')
        end=script.index('  if(clean){',start)
        script=script[:start]+'''  MoveHouse.prepare(w,book.installed,book.anchor);
  book.anchor=BASE.asLong();book.edition=0;
  boolean clean=true;
'''+script[end:]
        script=script.replace('StageCache.plant(w,pos,a[4],i(a,5),clean);','MoveHouse.move(w,pos);StageCache.plant(w,pos,a[4],i(a,5),false);')
        script=script.replace('   RoomFights.prime(w);','   MoveHouse.restore(w);\n   RoomFights.prime(w);')
        assert script.count('MoveHouse.')==3 and 'i(a,5),clean);' not in script
        changed=folder/'SnowPlay.java';changed.write_text(script,encoding='utf8')
        # Do not auto-rearm a finished run while copying an offline save, even if an hour has elapsed.
        # Encore.class in the playable artifact remains byte-for-byte identical to W11.
        site=folder/'Encore.java'
        text=(BASE/'theatre/src/fw/theatre/Encore.java').read_text('utf8')
        assert text.count('return Theatre.world==w;')==1
        site.write_text(text.replace('return Theatre.world==w;','return false;'),'utf8')
        compile_java([changed,site,HERE/'transfer/MoveHouse.java'],cl,[source])
        patched={p.relative_to(cl).as_posix():p for p in cl.rglob('*.class')}
        with zipfile.ZipFile(source) as src,zipfile.ZipFile(one,'w') as dst:
            for n in src.namelist():
                if n not in patched:write(dst,n,src.read(n))
            for n,p in patched.items():write(dst,n,p.read_bytes())
    return one
def postcheck(source,dst):
    old=Footprint(source);new=Footprint(dst,GROVE);back=Footprint(dst)
    a=book(source);b=book(dst)
    assert int(b['Anchor'])==((-429<<38)|((-3308&0x3ffffff)<<12)|68)
    assert sorted(a['Done'])==sorted(b['Done']) and a['Step']==b['Step']
    assert old.inventories==new.inventories and len(new.inventories)==30
    assert prop_shape(old)==prop_shape(new)
    assert not back.inventories and not back.block_entities
    natural=ground()
    differences=natural.compare(back)
    assert not differences,differences[:5]
    assert back.cell_hash()==TERRAIN_CELLS
    print('RESTORED',len(back.values),'original cells',TERRAIN_CELLS,flush=True)
    for name in ('theatre_prizes.dat','frost_expeditions.dat'):
        if not (source/'data'/name).exists():continue
        records=[nbt.load(f/'data'/name)['data'] for f in (source,dst)]
        if name.startswith('frost'):records=[r.get('theatre') for r in records]
        assert [x.snbt() if x is not None else None for x in records][0]==(records[1].snbt() if records[1] is not None else None),name
    print('TRANSFER PASS 30/30 exact stocks, 139 relocated, 0 left,',len(b['Done']),'flags, Step',int(b['Step']),flush=True)
def main():
    disposable()
    if not __debug__:raise SystemExit('Run Python without -O')
    source=Path(sys.argv[1]).resolve(strict=True)
    tag=sys.argv[2]
    reference=Path(sys.argv[3]).resolve() if len(sys.argv)>3 else Path.home()/'Documents/FW-Return/pairFinal-check/runtime-return/Frost1211'
    assert tag.isalnum() and tag.startswith('move')
    assert target.resolve()==HERE.parents[3]/'runs/server/Frost1211' and not target.exists()
    assert (RT/'magpie.qa').exists() and not target.is_relative_to(source)
    with socket.socket() as test:test.bind(('127.0.0.1',PORT))
    verify(source,Footprint(reference))
    ground()
    shutil.copyfile(GROUND,RT/'restore.bin.gz')
    jar=tooling()
    shutil.copytree(source,target,ignore=shutil.ignore_patterns('session.lock'))
    run(tag,jar)
    postcheck(source,target)
if __name__=='__main__':main()
