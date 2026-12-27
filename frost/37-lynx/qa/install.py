"""Verify the paired installer in a disposable directory. No launcher changes,
EULA prompt automation, network downloads or installation into the source copy.
Uses the original, already-prepared W11 dependency and library caches."""
from common import *
import tempfile
sys.path.insert(0,str(HERE.parent))
from package_pair import sha,pairs,DELIVERY,SETUP,GUEST,NAMES,STAGE

def install():
    if sys.flags.optimize:raise RuntimeError('checks require Python without -O')
    for n,h in pairs((DELIVERY/'SHA256SUMS.txt').read_bytes()).items():
        assert P(n).name==n and sha(DELIVERY/n)==h
    assert (BASE/'eula.txt').read_text('utf-8-sig').strip().endswith('eula=true')
    with tempfile.TemporaryDirectory(dir=RUN) as d:
        installation=P(d);runtime=installation/'runtime-lynx'
        with zipfile.ZipFile(DELIVERY/SETUP) as server:
            for n in server.namelist():
                assert (installation/n).resolve().is_relative_to(installation.resolve())
            server.extractall(installation)
        with zipfile.ZipFile(DELIVERY/GUEST) as client:
            index=json.loads(client.read('modrinth.index.json'))
            assert index['dependencies']['neoforge']==NF
            guest={n.split('/')[-1]:hashlib.sha256(client.read(n)).hexdigest() for n in client.namelist() if n.startswith('overrides/mods/')}
            for n in NAMES:
                assert guest[n]==sha(STAGE/n)==sha(installation/n)
            print('PAIR',len(guest),'overrides and',len(index['files']),'downloads in original lock',flush=True)
        for name in ('Start-DeepWinter.ps1','server.ps1'):
            s=(installation/name).read_text('utf-8-sig')
            assert 'runtime-lynx' in s and '$Port=59311' in s and 'runtime-return' not in s
        assert 'server-ip=127.0.0.1' in s and 'server-port=$Port' in s
        mods=runtime/'mods';mods.mkdir(parents=True)
        for name in ('eula.txt','frost-1211.marker'):shutil.copy2(BASE/name,runtime)
        shutil.copytree(BASE/'libraries',runtime/'libraries')
        assert (runtime/'libraries/net/neoforged/neoforge'/NF/'win_args.txt').exists()
        for mod in json.loads((installation/'mods.lock.json').read_text('utf-8-sig')):
            path=BASE/'mods'/mod['file']
            assert P(mod['file']).name==mod['file'] and path.exists()
            assert hashlib.sha512(path.read_bytes()).hexdigest().lower()==mod['sha512'].lower()
            shutil.copy2(path,mods)
        java=shutil.which('java');assert java
        cmd=[shutil.which('pwsh') or 'powershell','-NoProfile','-NonInteractive','-File',
             str(installation/'Start-DeepWinter.ps1'),'-JavaExe',java,'-Magpie','-PrepareOnly']
        print('SETUP testing clean W11 cache in isolated copy',flush=True)
        sp.run(cmd,cwd=installation,stdin=sp.DEVNULL,check=True,timeout=400)
        delivered={p.name:sha(p) for p in mods.glob('*.jar')}
        assert len(delivered)==24 and all(delivered[k]==v for k,v in guest.items())
        for n,h in delivered.items():
            assert h==sha((STAGE if n in NAMES else BASE/'mods')/n)
        assert not (mods/'LynxSurvey.jar').exists()
        props=(runtime/'server.properties').read_text('utf-8-sig')
        assert {'server-ip=127.0.0.1','server-port=59311','online-mode=true','enforce-secure-profile=true',
                'enable-rcon=false','enable-query=false','level-name=Frost1211'}<=set(props.splitlines())
        for n in ('hooks.csv','north.csv','mobspots.csv','Frost1211/fjord.campaign',
                  'Frost1211/lucky-sites.tsv','Frost1211/frost-outer-lucky.tsv'):
            assert sha(runtime/n)==sha(BASE/n),n
        # The reference runtime has already booted once (world clock, feature
        # installation and patrol data). Compare the unbooted payload with
        # W11's own embedded ZIP, including the replaced base region.
        with zipfile.ZipFile(installation/'Frost1211.zip') as world:
            targets=[n for n in world.namelist() if n.endswith(('.mca','level.dat'))]
            for n in targets:
                if n=='Frost1211/region/r.4.-6.mca' and (installation/'r.4.-6.mca').exists():
                    h=sha(installation/'r.4.-6.mca')
                else:
                    with world.open(n) as f:h=hashlib.file_digest(f,'sha256').hexdigest()
                assert sha(runtime/n)==h,n
        print('PASS setup, 24 modules, 4 paired replacements, 3 CSV,',len(targets),'source archives/level identical. No QA module.',flush=True)
        if '--boot' in sys.argv:boot(runtime)

def boot(runtime):
    import psutil
    assert psutil.virtual_memory().available>11*1024**3
    with socket.socket() as test:
        if hasattr(socket,'SO_EXCLUSIVEADDRUSE'):test.setsockopt(socket.SOL_SOCKET,socket.SO_EXCLUSIVEADDRUSE,1)
        test.bind(('127.0.0.1',59311))
    log=RUN/'install-boot.log'
    with log.open('wb') as out:
        p=sp.Popen(['java',*jvm,'-XX:ActiveProcessorCount=4','@libraries/net/neoforged/neoforge/'+NF+'/win_args.txt','nogui'],
                   cwd=runtime,stdin=sp.PIPE,stdout=out,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        deadline=time.monotonic()+360
        try:
            while p.poll() is None and time.monotonic()<deadline:
                time.sleep(1)
                if b'BLUE TRACE E2 ready' in log.read_bytes():
                    time.sleep(6);break
        finally:
            if p.poll() is None:
                p.stdin.write(b'stop\n');p.stdin.flush();p.wait(timeout=200)
            p.stdin.close()
    raw=log.read_bytes()
    assert p.returncode==0 and b'All dimensions are saved' in raw and b'Distant Light installed' in raw
    from audit import collect
    from verify import load,terrain,modules
    import nbtlib
    source=RUN/'before';dest=RUN/'firstBoot'
    collect(runtime/'Frost1211',dest)
    left=load(source/'storage.json');right=load(dest/'storage.json');uuids=[]
    assert len(left)==len(right)==92
    for a,b in zip(left,right):
        if a==b:continue
        assert a['id']==b['id']=='minecraft:chest_minecart'
        u=nbtlib.parse_nbt(a.pop('nbt'));v=nbtlib.parse_nbt(b.pop('nbt'))
        assert a==b
        del u['UUID'],v['UUID']
        assert u.snbt()==v.snbt(),a['pos']
        uuids.append(a['pos'])
    for k in ('lucky.json','types.json','chunks.json','deferred.json'):
        assert load(source/k)==load(dest/k),k
    modules(load(source/'hashes.json'),load(dest/'hashes.json'))
    report={'different_entity_ids':uuids,'storage':len(right),'terrain':check_fjord(source,dest)}
    (dest/'report.json').write_text(json.dumps(report,indent=2),'utf8')
    print('PASS installed boot, all 92 inventories/loot seeds, unique generated minecart UUIDs',len(uuids),report['terrain']['changed'],'changed blocks')
def check_fjord(source,dest):
    """Compare every authored RLE cell, refit markers and placement from the
    upgrade. Different boots generate different outer vanilla chunks. Preserve
    raw differences, and only exclude terrain outside the authored map."""
    import numpy as np,gzip,struct,io
    from verify import load,terrain
    reference=RUN/'after'
    patches=terrain(source,reference)
    assert load(dest/'progress.json')==load(reference/'progress.json')
    with zipfile.ZipFile(BASE/'mods/BlueTrace.jar') as jar:
        plan=io.BytesIO(gzip.decompress(jar.read('fjord.rle.gz')))
    def short():return int.from_bytes(plan.read(2),'big')
    assert plan.read(4)==b'LYX1'
    for i in range(short()):plan.read(short())
    table={}
    for i in range(short()):
        x,z,n=struct.unpack('>hhi',plan.read(8))
        table[x,z]=np.frombuffer(plan.read(n*6),dtype='>u2').reshape(n,3).astype('i4')
    assert not plan.read() and len(table)==637
    def changes(l,r):
        a,b=[np.load(p/'blocks.npz')for p in (l,r)]
        ia=a['a'];ib=b['a'];pa=a['p'];pb=b['p']
        reverse={k:i for i,k in enumerate(pa)}
        y,z,x=np.where(ia!=np.asarray([reverse.get(k,65535)for k in pb],dtype='u2')[ib])
        values=zip(x+3744,y+32,z-320,pa[ia[y,z,x]],pb[ib[y,z,x]])
        return [(int(a),int(b),int(c),str(p),str(q))for a,b,c,p,q in values]
    special={(x,y,z)for x,y,z,p,q in changes(source,reference)}
    rows=changes(reference,dest)
    external=[];internal=[]
    for x,y,z,a,b in rows:
        key=(x//16,z//16);idx=(z%16)*3328+(x%16)*208+y-32
        if key in table:
            r=table[key]
            if ((idx>=r[:,0])&(idx<r[:,0]+r[:,1])).any() or (x,y,z) in special:
                internal.append([x,y,z,a,b]);continue
        if (x,y,z) in special:raise AssertionError((x,y,z))
        external.append([x,y,z,a,b])
    (dest/'generation.json').write_text(json.dumps({'within':internal,'outside':external}),'utf8')
    assert not internal,internal[:10]
    patches.update({'authored_chunks':len(table),'external_worldgen_diffs':len(external)})
    return patches
if __name__=='__main__':install()
