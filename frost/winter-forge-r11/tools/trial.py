"""Start only disposable Minecraft profiles. No changes to the main game directories."""
from build import *
import socket,time
def place(side,slot):
    assert re.fullmatch('[a-zA-Z0-9_-]+',slot) and side in ('client','server')
    home=Path(os.environ.get("WINTER_SANDBOX",stage/'sandboxes')).resolve()
    assert home.name in ('sandboxes','Arms-Staging-20261230') and home!=lab.resolve() and not home.is_relative_to(lab.resolve())
    work=home/slot/side
    assert work.resolve()==work and work.resolve().is_relative_to(home) and not work.resolve().is_relative_to(lab.resolve())
    work.mkdir(parents=True,exist_ok=True)
    main=lab/side
    for name in ['config','defaultconfigs','mods','tacz']+(['libraries']if side=='server'else ['resourcepacks']):
        if not (work/name).exists():shutil.copytree(main/name,work/name)
    for name in ['north.csv','hooks.csv','mobspots.csv']:
        if (main/name).is_file():shutil.copyfile(main/name,work/name)
    shop='config/frostmarket/shops.json'
    if (base/shop).is_file() and sha(work/shop)!=sha(base/shop):
        assert (work/shop).resolve()==work/shop and (work/shop).stat().st_nlink==1
        shutil.copyfile(base/shop,work/shop)
    if side=='server':
        assert 'eula=true' in (main/'eula.txt').read_text('utf8')
        shutil.copyfile(main/'eula.txt',work/'eula.txt')
    return work
def result(job):
    assert re.fullmatch(r'[A-Za-z0-9_-]{1,60}',job)
    folder=stage/'tests'/job;folder.mkdir(parents=True)
    return folder
prev=src.with_name('long-night-r11')
atlas='FrostNorthernAtlas.jar'
def training():
    return ([prev/'r11-fixtures/R11Fixture.java',src/'qa-season/R11Train.java',src/'probe'/('season'+release)/'SeasonBudget.java',stage/('season'+release)/'qa/SeasonFixture.java'] if season
            else [prev/'r11-fixtures/R11Fixture.java',prev/'r11-fixtures/R11Train.java'])
def harness():
    return [*training(),prev/'r11-fixtures/R11Test.java',prev/'r11-fixtures/R11Run.java']
def prepare(work,report,mode,extra=()):
    receipt=js(out/'build.json')
    paths={'mods/'+eye:eye,'tacz/'+pack:pack}
    installed=mode.startswith('post')
    for target,k in paths.items():
        dest=work/target
        assert dest.resolve()==dest and dest.resolve().is_relative_to(work.resolve())
        assert not dest.exists() or dest.stat().st_nlink==1
        if not installed:shutil.copyfile(out/k,dest)
        assert sha(dest)==receipt['installed'][k],target
    main=lab/work.name
    if not installed:
        for name,value in cfg['baseline'].items():
            if name==eye:continue
            dest=work/'mods'/name
            assert dest.resolve()==dest and dest.stat().st_nlink==1 and sha(base/name)==value
            if sha(dest)!=value:shutil.copyfile(base/name,dest)
    mods={p.name:sha(p) for p in (work/'mods').glob('*.jar')}
    expected={p.name:sha(p) for p in (main/'mods').glob('*.jar')}
    if not installed:expected.update({**cfg['baseline'],eye:receipt['installed'][eye]})
    assert mods==expected and receipt['base']==cfg['baseline'],('side drift',work.name,release)
    record(report/'input.json',dict(mode=mode,installed=installed,assets=receipt['installed'],mods=mods))
    if extra:
        assert not installed or mode.startswith('post-client-') and work.name=='client'
        aux=sorted((stage/('season'+release)/'libraries').glob('*.jar')) if mode=='season' else []
        compiled=compile_java(extra,report/'test',classpath(work/'mods')+aux)
        assert all(k.startswith(('fw/aware/','northatlas/','fw/trials/'))for k in compiled)
        for jar_name,jar,prefix in [(eye,out/eye,'fw/aware/'),(atlas,base/atlas,'northatlas/'),('FrostTrials.jar',base/'FrostTrials.jar','fw/trials/')]:
            changes={k:v for k,v in compiled.items() if k.startswith(prefix)}
            if changes:
                if installed:
                    jar=work/'mods'/jar_name
                    assert jar_name in (eye,atlas,'FrostTrials.jar') and sha(jar)==receipt['installed'].get(jar_name,cfg['baseline'][jar_name])
                with zipfile.ZipFile(jar)as z:assert not set(z.namelist())&changes.keys()
                if mode=='fitgun' and jar_name==eye:
                    mix='frosteye.mixins.json'
                    with zipfile.ZipFile(jar)as z:config=json.loads(z.read(mix))
                    config['client']+=['PalmProbe','GunProbe']
                    changes[mix]=json.dumps(config,ensure_ascii=False).encode()
                package(work/'mods'/jar_name,changes,jar)
def options():
    return ['-XX:ActiveProcessorCount=7','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8']
def server(job,mode='boot',slot='north',world=None):
    world=world or job
    assert re.fullmatch('[A-Za-z0-9_-]+',world)
    report=result(job)
    work=place('server',slot)
    scripts=sorted((src/'qa').rglob('*.java')) if mode not in ('boot','post','vanilla')else []
    flags=[]
    if mode not in ("boot","post","vanilla"):
        assert re.fullmatch('[a-zA-Z0-9_,]+',mode)
        scripts+=harness()
        if not season:
            cases={p.stem:p for folder in ('r11-fixtures','r11-test') for p in (prev/folder).glob('R11*.java')}
            # The old trial harness compiles against the removed Pilgrimage API.
            for removed in ('R11Quest','R11Duel','R11Walk','R11Marks','R11Pages','R11Stories'):
                cases.pop(removed,None)
            if any('R11'+name in cases for name in mode.split(',')):
                scripts+=sorted(set(cases.values())-set(scripts)-{cases['R11Awards'],cases['R11PrizeRun']})
        flags=['-Dfw.armory=spec','-Dfw.case='+mode,'-Dfw.summary='+str(report/'summary.txt'),
               '-Dfw.readback='+str(work/(world+'-player.nbt'))]
        if mode=='SeasonForge' or mode=='SeasonWake':
            assert season
            scripts+=[src/'qa-season'/('R11'+mode+'.java')]
        if mode=='season':
            assert season
            scripts=sorted((stage/('season'+release)/'qa').rglob('*.java'))
            flags[0]='-Dfw.armory=season';flags[1]='-Dfw.case=points'
        if mode in ('points','season') and (work/(world+'-player.nbt')).exists():flags+=['-Dfw.restore=true']
    prepare(work,report,mode,scripts)
    with socket.socket() as b:
        b.bind(('127.0.0.1',0));port=b.getsockname()[1]
    fixture=root/'EyeLab/Points/ArsenalR8/work/server/ArsenalTest/datapacks/fw041'
    if fixture.is_dir() and not (work/world).exists():shutil.copytree(fixture,work/world/'datapacks/fw041')
    (work/'server.properties').write_text(f'''server-ip=127.0.0.1
server-port={port}
online-mode=true
enable-query=false
enable-rcon=false
enable-command-block=false
max-players=2
difficulty=normal
pvp=true
view-distance=4
simulation-distance=4
level-name={world}
level-type=minecraft\\:flat
generator-settings={{"layers":[{{"block":"minecraft:bedrock","height":1}},{{"block":"minecraft:stone","height":3}},{{"block":"minecraft:snow_block","height":1}}],"biome":"minecraft:snowy_plains"}}
generate-structures=false
level-seed=741518
spawn-monsters=false
spawn-animals=true
max-tick-time=120000
motd=Winter Forge local test
''','ascii')
    summary=report/'summary.txt'
    log=report/'console.txt'
    with log.open('wb') as fp:
        args=['java','-Xms1G','-Xmx4G',*options(),*flags,'-Dwf.test='+mode,'-Dwf.path='+str(report),'-Dwf.world='+world,'@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui']
        proc=subprocess.Popen(args,cwd=work,stdin=subprocess.PIPE,stdout=fp,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (report/'pid').write_text(str(proc.pid))
        start=time.monotonic();sent=False
        try:
            while proc.poll() is None:
                time.sleep(.65)
                t=log.read_text('utf8','replace')
                if time.monotonic()-start>375:raise TimeoutError(job)
                if not sent and 'Done (' in t and (not scripts or summary.exists()):
                    proc.stdin.write(b'list\nsave-all flush\nstop\n');proc.stdin.flush()
                    sent=True
            t=log.read_text('utf8','replace')
            issues=[x for x in t.splitlines() if any(k in x for k in ('/ERROR','FATAL','FAIL ','Caused by:','Exception:'))]
            if issues:print('\n'.join(issues[-16:])[-2050:])
            assert sent and not proc.returncode and 'All dimensions are saved' in t and 'FATAL' not in t
            if scripts:
                ans=summary.read_text('utf8')
                print('\n'.join(s for s in ans.splitlines() if s.startswith(('FAIL','TOTAL','ERROR')))[-2090:])
                assert re.search(r'TOTAL pass=\d+ fail=0',ans)
            print(job,mode,'clean stop',round(time.monotonic()-start,2))
        finally:
            if proc.poll() is None:
                proc.stdin.write(b'stop\n');proc.stdin.flush()
                try:proc.wait(30)
                except subprocess.TimeoutExpired:proc.kill();proc.wait()
if __name__=='__main__':
    if sys.argv[1]=='prepare':
        for side in ('server','client'):print(place(side,sys.argv[2]))
    else:server(*sys.argv[1:])
