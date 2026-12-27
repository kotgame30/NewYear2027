"""Windows local integrated demo. Only a marked, disposable save is ever refreshed."""
from pathlib import Path as P
import sys,os,shutil,json,tempfile,subprocess as sp,zipfile,re,time
qa=P(__file__).resolve().parent
sys.path.insert(0,str(qa.parent))
from build_d03 import cp,compile_java,digest
box=P(sys.argv[1]).resolve()
tag,mode=sys.argv[2:4]
probe='--small-probe' in sys.argv
still='--still' in sys.argv
if still and (probe or mode not in ('tourmatch','tourguard')):sys.exit('Reserved for short sets of fixed reference shots')
light=probe or still
ally='--ally' in sys.argv
if ally and (mode!='steam' or '--resume' in sys.argv or '--guest' not in sys.argv):
    sys.exit('Only a fresh, isolated D03 demo may run the additional walker')
if probe and (('film' in mode) or mode.startswith(('tour','cast'))):
    sys.exit('Only mechanical checks or low-resolution walking probes, no slow pans, recording or renders')
assert re.fullmatch('[a-zA-Z0-9_-]+',tag) and (box/'setup/runtime-return/frost-1211.marker').is_file()
if mode.startswith(('reenter','second','walkhome')) and '--resume' not in sys.argv:sys.exit('Re-entry test needs its own W11 save (--resume)')
rt=box/'setup/runtime-return'
candidate=box/'patch'
if '--candidate' in sys.argv:
    key=sys.argv[sys.argv.index('--candidate')+1]
    if not key.isalnum() or not mode.startswith('tour') or any(t in sys.argv for t in ('--stock','--guest','--resume')):
        sys.exit('Candidate previews require a separate tour')
    candidate=box/key
    assert candidate.resolve().parent==box and candidate.is_dir()
    # The independent nursery candidate also uses the section-readiness guard.
    assert digest(candidate/'Nocturne.jar') in (digest(box/'patch/Nocturne.jar'),
        'ad575994a94a9674ed113659c21ee25a28a449000553458e9f0a3836577e529d')
realClock=mode.startswith('secondclock')
returning=mode=='walkhome'
game=box/('restClient' if realClock or returning else 'client')
if returning:
    if '--after-clock' not in sys.argv or '--guest' not in sys.argv:sys.exit('Supply the closed second-circle run')
    previousTag=sys.argv[sys.argv.index('--after-clock')+1]
    assert previousTag.isalnum()
    origin=box/'proof'/previousTag
    receipt=json.loads((origin/'outcome.json').read_text('utf8'))
    assert receipt['log']==digest(origin/'run.log') and receipt['inventory']==digest(origin/'inventory.json')
    assert receipt['ledger']==digest(game/'saves/Demo_World/data/frost_expeditions.dat')
    assert receipt['level']==digest(game/'saves/Demo_World/level.dat')
    assert 'W11 clear glass round=2' in (origin/'run.log').read_text('utf8',errors='ignore')
if realClock:
    if '--elapsed-from' not in sys.argv or '--stock' in sys.argv:sys.exit('Supply the completed D03 proof from rest.py')
    from rest import verify,keyOf
    clockTag=sys.argv[sys.argv.index('--elapsed-from')+1]
    game=box/keyOf(box,clockTag)
    age=verify(box,clockTag)
if mode=='reenter' and ('--from-leave' not in sys.argv or '--guest' not in sys.argv or '--resume' not in sys.argv):
    sys.exit('Specify --resume --guest --from-leave TAG to verify the interrupted world')
out=box/'proof'/tag
out.mkdir(parents=True,exist_ok=True)
if (out/'run.log').exists():sys.exit('That test already has a log, use a fresh name')
if shutil.disk_usage(box).free<(5 if 'film' in mode else 3)*1024**3:sys.exit('Not enough spare test storage')
mc=P(os.environ['APPDATA'])/'.minecraft'
lib=mc/'libraries'
own="""Get-CimInstance Win32_Process -Filter "name='java.exe' or name='javaw.exe'"|Where-Object {$_.CommandLine -like '*'+$env:D03_TEST_GAME+'*'}|Select-Object -ExpandProperty ProcessId"""
os.environ["D03_TEST_GAME"]=str(game)
if sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',own],creationflags=sp.CREATE_NO_WINDOW).strip():
    sys.exit('This client is in use, leaving it untouched')
game.mkdir(exist_ok=True)
if not (game/'.d03').exists():
    assert not list(game.iterdir())
    (game/'.d03').touch()
if not (game/'mods').is_dir():
    for name in ['config','defaultconfigs','mods']:
        if (rt/name).is_dir():shutil.copytree(rt/name,game/name,dirs_exist_ok=True)
    for name in ['north.csv','hooks.csv','mobspots.csv']:shutil.copy2(rt/name,game)
    pack=P.home()/'Documents/FW-Return/demo/resourcepacks/BlueWatch-Pixel.zip'
    if pack.is_file():
        (game/'resourcepacks').mkdir()
        shutil.copy2(pack,game/'resourcepacks')
assert not game.is_symlink() and (game/'.d03').exists()
world=game/'saves/Demo_World'
if '--resume' in sys.argv and not (world/'.d03-test').is_file():sys.exit('Expected an isolated D03 test save')
if '--resume' not in sys.argv:
    if world.exists():
        assert world.resolve()==box/'client/saves/Demo_World' and (world/'.d03-test').is_file()
        shutil.rmtree(world)
    shutil.copytree(rt/'Frost1211',world)
    (world/'.d03-test').touch()
if '--add-boundary' in sys.argv:
    if not realClock or '--guest' not in sys.argv:sys.exit('Reserved for a previously closed D03 test profile')
    from checks.boundary import compare_versions
    validation=compare_versions(game/'mods',box/'patch')
    age['boundaryUpgrade']=validation
    (out/'upgraded.json').write_text(json.dumps(age,indent=2)+'\n','utf8')
    for mod in validation:shutil.copyfile(box/'patch'/mod,game/'mods'/mod)
    verified=verify(box,sys.argv[sys.argv.index('--elapsed-from')+1])
    assert verified['levelSHA256']==age['levelSHA256'] and verified['ledgerSHA256']==age['ledgerSHA256']
for mod in ['Nocturne.jar','FrostLastLightDecor.jar']:
    # Reconnect to the exact build which created the disconnected copy.
    if '--resume' in sys.argv:
        current=(rt/'mods' if '--stock' in sys.argv else box/'patch')/mod
        assert (game/'mods'/mod).is_file() and digest(game/'mods'/mod)==digest(current),'Cannot resume with different mods'
        continue
    shutil.copy2((rt/'mods' if '--stock' in sys.argv else candidate)/mod,game/'mods')
if '--guest' in sys.argv:
    if '--stock' in sys.argv:sys.exit('Guest parity check is only for the patched client')
    guest=box/'delivery'
    from client import install
    install(guest,check=True)
    expected=json.loads((guest/'D03-client.json').read_text('utf8'))['sha256']
    actual={name:digest(game/name) for name in expected}
    assert expected==actual and len(actual)==26
    assert {q.name for q in (game/'mods').glob('*.jar') if q.name!='D03Test.jar'}=={P(k).name for k in actual if k.startswith('mods/')}
    (out/'guest.json').write_text(json.dumps(actual,sort_keys=True,indent=2)+'\n','utf8')
for file in qa.glob('*.txt'):shutil.copy2(file,game)
(game/'end.capture').unlink(missing_ok=True)
with tempfile.TemporaryDirectory(dir=box) as d:
    d=P(d)
    compile_java(sorted(qa.glob('*.java')),cp(rt,lib),d)
    with zipfile.ZipFile(game/'mods/D03Test.jar','w') as z:
        z.writestr('META-INF/neoforge.mods.toml','modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All rights reserved"\n[[mods]]\nmodId="d03test"\nversion="1.0"\ndisplayName="Glassier local test"\n')
        for f in d.rglob('*.class'):z.write(f,f.relative_to(d))
def version(k):return json.loads((mc/'versions'/k/(k+'.json')).read_bytes())
nf=version('neoforge-21.1.268');mc1=version('1.21.1')
files=[];seen=set()
for v in (nf,mc1):
    for a in v['libraries']:
        if any(b.get('os',{}).get('name','windows')!='windows' and b['action']=='allow' for b in a.get('rules',[])):continue
        path=a['downloads']['artifact']['path']
        if 'natives-' in path and ('natives-windows' not in path or 'arm64' in path or 'x86' in path):continue
        pair=a['name'].split(':');key=tuple(pair[:2]+pair[3:])
        if key in seen:continue
        seen.add(key)
        if (lib/path).is_file():files.append(str(lib/path))
jvm=[a.replace('${library_directory}',str(lib)).replace('${classpath_separator}',';').replace('${version_name}',nf['id']) for a in nf['arguments']['jvm']]
args=['java','-Dfrost.magpie=true','-Dfrost.fjord=true','-Dfrost.snowTheatre=true','-Dlastlight.capture=true','-Dfrost.expand5500=true','-Xms768m','-Xmx5G','-XX:ActiveProcessorCount=5','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8','-Dd03.out='+str(out),'-Dd03.mode='+mode,'-Dd03.small='+str(probe).lower(),'-Dd03.ally='+str(ally).lower(),'-Dd03.feet='+str('--feet' in sys.argv).lower(),'-Dd03.ffmpeg='+str(box/'ffmpeg.exe'),*jvm,'-cp',';'.join(files),nf['mainClass'],*nf['arguments']['game'],'--demo','--username','TraceDemo','--accessToken','0','--version',nf['id'],'--gameDir',str(game),'--assetsDir',str(mc/'assets'),'--assetIndex',mc1['assetIndex']['id'],'--width','1280','--height','720']
(game/'options.txt').write_text('''tutorialStep:none
onboardAccessibility:false
version:3955
renderDistance:8
simulationDistance:5
maxFps:45
enableVsync:false
biomeBlendRadius:1
entityShadows:true
fov:0.1
gamma:0.51
pauseOnLostFocus:false
soundCategory_master:0.0
soundCategory_music:0.0
soundCategory_record:0.0
guiScale:2
lang:ru_ru
resourcePacks:["vanilla","mod_resources","file/BlueWatch-Pixel.zip"]
''')
if mode=='tourcost':
    assert not light and ('--guest' in sys.argv or '--stock' in sys.argv)
    opts=game/'options.txt'
    opts.write_text(opts.read_text().replace('maxFps:45','maxFps:60'))
if light:
    # Slow reference stills or low-resolution mechanical probes. No film or camera pans.
    size=[('1280','854'),('720','480')] if probe else []
    for a,b in size+[('-XX:ActiveProcessorCount=5','-XX:ActiveProcessorCount=3'),('-Xmx5G','-Xmx4G')]:
        args[args.index(a)]=b
    opts=game/'options.txt'
    opts.write_text(opts.read_text().replace('maxFps:45','maxFps:20').replace('renderDistance:8','renderDistance:5'))
# Recheck *after* javac: another isolated profile may have started while preparing.
query="""Get-CimInstance Win32_Process -Filter "name='java.exe' or name='javaw.exe'"|Where-Object {$_.CommandLine -match '--demo|--gameDir|--launchTarget +[a-z]*client|launch[.]args'}|Select-Object -ExpandProperty ProcessId"""
if '--after-pid' in sys.argv:
    pid=','.join(str(int(v)) for v in sys.argv[sys.argv.index('--after-pid')+1].split(','))
    sp.run(['powershell','-NoProfile','-NonInteractive','-Command',f'Get-Process -Id {pid} -ErrorAction SilentlyContinue | Wait-Process -Timeout 660 -ErrorAction SilentlyContinue'],creationflags=sp.CREATE_NO_WINDOW)
def headroom():
    gpu=sp.check_output(['nvidia-smi','--query-gpu=memory.used,utilization.gpu','--format=csv,noheader,nounits'],creationflags=sp.CREATE_NO_WINDOW).decode().splitlines()[0]
    used,busy=map(int,gpu.split(','))
    ram=int(sp.check_output(['powershell','-NoProfile','-Command','(Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory'],creationflags=sp.CREATE_NO_WINDOW).strip())
    print('GPU',gpu,'RAM',ram,flush=True)
    if light:
        if mode=='regress' and used<4350 and busy<47 and ram>26000000:return True
        if used<3700 and busy<42 and ram>29000000 or used<5300 and busy<37 and ram>28500000:return True
        # Low-priority 20 FPS runs stay below 4 GiB heap and use little VRAM.
        if used<5750 and busy<45 and ram>33000000:return True
        if used<5500 and busy<51 and ram>28500000:
            return not sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',query],creationflags=sp.CREATE_NO_WINDOW).strip()
        return False
    if used>7900 or busy>52 or ram<18500000:return False
    return not sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',query],creationflags=sp.CREATE_NO_WINDOW).strip()
limit=time.monotonic()+(1200 if '--wait-free' in sys.argv else 0)
samples=0
while True:
    if headroom():
        samples+=1
        # A second local process can wake on the exact same exit notification.
        # Let any immediate taker have this slot, then sample RAM, GPU and PIDs again.
        if samples>=(2 if not light else 3 if mode=='regress' else 5):break
        time.sleep(2.35 if not light else 3)
        continue
    samples=0
    if time.monotonic()>=limit:sys.exit('Another client or insufficient render headroom, skipping')
    # Yield to active renderers. Wake promptly after the last client exits.
    if not light:
        watcher=query+"""|ForEach-Object {$p=Get-Process -Id $_ -ErrorAction SilentlyContinue; if($p){$p.WaitForExit(15000)}}"""
        done=sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',watcher],creationflags=sp.CREATE_NO_WINDOW).strip()
        if done:continue
    time.sleep(6 if light else 12)
if mode=='reenter':
    from checks.resume import verify as same_world
    same_world(box,world,sys.argv[sys.argv.index('--from-leave')+1],out)
if returning:
    assert receipt['ledger']==digest(game/'saves/Demo_World/data/frost_expeditions.dat') and receipt['level']==digest(game/'saves/Demo_World/level.dat')
    (out/'home.json').write_text(json.dumps(dict(source=previousTag,**receipt),indent=2)+'\n','utf8')
if realClock:
    # The bench may have waited for GPU and RAM. Read the actual wall-clock time again.
    age.update(verify(box,sys.argv[sys.argv.index('--elapsed-from')+1]))
    (out/'clock.json').write_text(json.dumps(age,indent=2)+'\n','utf8')
(out/'build.json').write_text(json.dumps({'mode':mode,'stock':'--stock' in sys.argv,'resume':'--resume' in sys.argv,'probe':probe,'still':still,'partner':ally,'feet':'--feet' in sys.argv,'mods':{p.name:digest(p) for p in (game/'mods').glob('*.jar')}},indent=2,sort_keys=True),'utf8')
with (out/'run.log').open('wb') as f:
    p=sp.Popen(args,cwd=game,stdout=f,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW|(sp.BELOW_NORMAL_PRIORITY_CLASS if light else 0))
    print(tag,p.pid,flush=True)
    # Different test profiles can wake together. Recheck after the JVM becomes
    # visible, before the game is loaded. Our QA mod can close just this client
    # from its own title screen. A deferred attempt never counts as a pass.
    yielded=False
    if not light:
        time.sleep(2.4)
        other=sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',query],
                              creationflags=sp.CREATE_NO_WINDOW).decode('ascii').split()
        if any(int(pid)!=p.pid for pid in other) and p.poll() is None:
            assert game.resolve() in (box/'restClient',box/'restV',box/'client') and (game/'.d03').is_file()
            print('Another client started concurrently, deferring our camera before world load.',flush=True)
            (game/'end.capture').touch()
            yielded=True
    try:p.wait(timeout=1800)
    except sp.TimeoutExpired:
        (game/'end.capture').touch()
        p.wait(timeout=90)
    print('exit',p.returncode)
    if yielded:sys.exit(75)
    sys.exit(p.returncode)
