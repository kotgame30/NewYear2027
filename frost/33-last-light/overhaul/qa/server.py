"""Run a dedicated local smoke test or a disposable synthetic party. Nothing is installed to the user profile."""
from pathlib import Path as P
import shutil,socket,time,subprocess as sp,sys,tempfile,zipfile,os
qa=P(__file__).parent.resolve()
sys.path.insert(0,str(qa.parent))
from build_d03 import cp,compile_java,digest
import json
box=P(sys.argv[1]).resolve();tag=sys.argv[2];kind=sys.argv[3]
assert tag.isalnum() and kind in ['fresh','restart','smoke','stock','open','upgrade','drills','probes','keepers','bounds','duet','mixed','rollold','rollnext','pistonOld','pistonD03','hingeOld','hingeD03','weatherProbe','weatherSafe','postOld','posting']
rolled=kind in ('rollold','rollnext')
rt=box/'setup/runtime-return'
pair=sys.argv[sys.argv.index('--pair')+1] if '--pair' in sys.argv else ''
assert not pair or pair.isalnum() and (kind in ('open','upgrade') or rolled)
s=box/('smoke' if kind=='smoke' else 'witness'+pair if kind in ('open','upgrade') else 'party')
partial='--half' in sys.argv
inplace='--party-witness' in sys.argv
if partial or inplace:
    assert not pair and (kind in ('open','upgrade') or inplace and rolled and not partial)
    # Exclusively reuse the marked synthetic-party server after the other scenarios.
    s=box/'party'
    assert s.resolve()==box/'party' and (s/'.d03-bench').is_file()
if kind=='upgrade' and not (s/'.d03-bench').is_file():sys.exit("No matching W11 witness")
if pair and kind=='open' and s.exists():sys.exit("Already prepared. Choose a new W11 witness")
proof=box/'proof'/tag
proof.mkdir(parents=True,exist_ok=True)
if (proof/'server.log').exists():sys.exit('Test name is in use, choose a new one')
port=39313 if '--low-port' in sys.argv else 59313
with socket.socket() as test:test.bind(('127.0.0.1',port))
if rolled:
    from verify import compare
    from audit import inventory
    assert (pair or inplace) and shutil.disk_usage(box).free>4*1024**3
    source=box/'party' if inplace else box/('witness'+pair)
    assert source.resolve().parent==box and (source/'.d03-bench').is_file()
    before=inventory(source/'Frost1211')
    compare(json.loads((source/'rolled.json').read_text('utf8')),before)
    assert len(before)==10 and all(c['Items'] and c['LootTable'] is None for c in before)
    (proof/'before.json').write_text(json.dumps(before,indent=2,ensure_ascii=False)+'\n','utf8')
    fork=tempfile.TemporaryDirectory(prefix='d03-cache-',dir=box)
    s=P(fork.name)
    assert s.resolve().parent==box and not list(s.iterdir())
    shutil.copytree(rt,s,dirs_exist_ok=True,ignore=lambda src,names:['Frost1211'] if P(src)==rt else [])
    shutil.copytree(source/'Frost1211',s/'Frost1211')
    (s/'.d03-bench').touch()
    compare(before,inventory(s/'Frost1211'))
elif not s.exists():
    shutil.copytree(rt,s)
    (s/'.d03-bench').touch()
assert s.resolve().parent==box and (s/'.d03-bench').is_file()
props=set((s/'server.properties').read_text('utf-8-sig').splitlines())
assert {'server-ip=127.0.0.1','online-mode=true','server-port=59313','enforce-secure-profile=true'}<=props
if kind in ('fresh','stock','open','drills','probes','keepers','bounds','duet','mixed','pistonOld','pistonD03','hingeOld','hingeD03','weatherProbe','weatherSafe','postOld','posting'):
    world=s/'Frost1211'
    if (world/'data/scoreboard.dat').exists():
        assert world.resolve() in (box/'party/Frost1211',box/('witness'+pair)/'Frost1211')
        shutil.rmtree(world)
        shutil.copytree(rt/'Frost1211',world)
if kind!='smoke':
    with tempfile.TemporaryDirectory(dir=box) as tmp:
        d=P(tmp)
        compile_java(sorted((qa/'server').glob('*.java')),cp(rt,P(os.environ['APPDATA'])/'.minecraft/libraries'),d)
        with zipfile.ZipFile(s/'mods/D03Bench.jar','w') as z:
            z.writestr('META-INF/neoforge.mods.toml','modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All rights reserved"\n[[mods]]\nmodId="d03bench"\nversion="1.0"\ndisplayName="Glassier isolated bench"\n')
            for f in d.rglob('*.class'):z.write(f,f.relative_to(d))
candidate=box/'patch'
if '--candidate' in sys.argv:
    key=sys.argv[sys.argv.index('--candidate')+1]
    assert key.isalnum() and (box/key).resolve().parent==box
    candidate=box/key
for jar in ['Nocturne.jar','FrostLastLightDecor.jar']:
    shutil.copy2((rt/'mods' if kind in ('stock','open','rollold','pistonOld','postOld') else candidate)/jar,s/'mods')
args='-Dfrost.lodge=false -Dfrost.magpie=true -Dfrost.snowTheatre=true -Dfrost.fjord=true -Xms512m -Xmx5g -XX:ActiveProcessorCount=4 -Dfile.encoding=UTF-8 -Dfrost.greenMerchant=true -Dfrost.banya=true -Dfrost.crowTower=true -Dfrost.walrus=true -Dfrost.beaver=true -Dfrost.expand5500=true @libraries/net/neoforged/neoforge/21.1.268/win_args.txt nogui'.split()
if port!=59313:args.extend(['--port',str(port)])
if kind.startswith('weather'):
    args[args.index('-XX:ActiveProcessorCount=4')]='-XX:ActiveProcessorCount=3'
extra=[] if kind=='smoke' else ['-Dd03.test='+str(s),'-Dlastlight.capture=true','-Dd03.bench='+kind,'-Dd03.restart='+str(kind=='restart').lower()]
if partial:extra.append('-Dd03.half=true')
if '--flow' in sys.argv:
    assert kind=='weatherSafe'
    extra.append('-Dd03.weather.long=true')
(proof/'build.json').write_text(json.dumps({'mode':kind,'port':port,'partial':partial,'mods':{p.name:digest(p) for p in (s/'mods').glob('*.jar')}},indent=2,sort_keys=True),'utf8')
log=proof/'server.log'
with log.open('wb') as f:
    p=sp.Popen(['java',*extra,*args],cwd=s,stdin=sp.PIPE,stdout=f,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
    print(tag,p.pid,flush=True)
    try:
        for i in range(500):
            if p.poll() is not None:break
            txt=log.read_bytes()
            if b'BENCH END' in txt or b'Encountered an unexpected exception' in txt:break
            if kind=='smoke' and b'Done (' in txt:
                p.stdin.write(b'list\ndatapack list enabled\nsave-all flush\n');p.stdin.flush();time.sleep(8);break
            time.sleep(.6)
    finally:
        if p.poll() is None:p.stdin.write(b'stop\n');p.stdin.flush()
        print('server exit',p.wait(timeout=210))
data=log.read_text('utf8',errors='replace')
print('\n'.join(l for l in data.splitlines() if 'BENCH' in l or 'AssertionError' in l or 'D03 SOLAR' in l))
assert f'Starting Minecraft server on 127.0.0.1:{port}' in data
assert p.returncode==0 and 'BENCH FAIL' not in data and ('BENCH END' in data if kind!='smoke' else 'Done (' in data)
if rolled:
    current=inventory(s/'Frost1211')
    assert len(current)==10 and all(z['Items'] and not z['LootTable'] for z in current)
    compare(before,inventory(source/'Frost1211'))
    (proof/'inventory.json').write_text(json.dumps(current,indent=2,ensure_ascii=False)+'\n','utf8')
    print(kind,'10 cache results',sum(len(z['Items']) for z in current),'stacks')
    fork.cleanup()
if kind in ('open','upgrade'):
    from verify import compare
    from audit import inventory
    current=inventory(s/'Frost1211')
    assert len(current)==10
    assert all(bool(z['Items'])!=bool(z['LootTable']) for z in current)
    assert sum(bool(z['Items']) for z in current)==(5 if partial else 10)
    record=json.dumps(current,indent=2,ensure_ascii=False)+'\n'
    (proof/'inventory.json').write_text(record,'utf8')
    saved=s/('half-roll.json' if partial else 'rolled.json')
    if partial:
        assert len(current)==10 and sum(bool(row['LootTable']) for row in current)==5
        assert sum(bool(row['Items']) for row in current)==5
    if kind=='open':saved.write_text(record,'utf8')
    else:compare(json.loads(saved.read_text('utf8')),current)
    print(kind,'10 containers',sum(len(z['Items']) for z in current),'stacks')
