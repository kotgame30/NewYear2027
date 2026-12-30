"""R13 dedicated-server checks in disposable copies. python -B balance11/test11.py heat
--stage copies the unmodified profile only. --compile performs a no-launch javac pass."""
import argparse, os, re, shutil, socket, subprocess, time, zipfile
from pathlib import Path
from build import src, stage, lab, eye, pack, sha, release, compile_java, classpath, package, record
from trial import options, place

work=stage/'Balance11'
home=work/'sandboxes'
code=src/'balance11/probe'
roam='FrostWanderers-1.0.0.jar'
atlas='FrostNorthernAtlas.jar'

def path(job):
    assert release=='13' and re.fullmatch('[a-zA-Z0-9_-]{1,38}',job)
    assert work==Path('D:/NewYear2027-ForgeLab/R11/Balance11') and work.resolve()==work
    assert lab==Path('E:/NewYear2027/TracksLab')
    assert home==home.resolve()==Path(os.environ['WINTER_SANDBOX']).resolve()
    env=home/job/'server'
    world=env/('Balance'+job)
    report=work/'runs'/job
    for p in (env,world,report): assert p.resolve()==p and p.is_relative_to(work)
    return env,world,report

def stage_profile(job):
    env,world,report=path(job)
    assert not report.exists() and not (env/'logs').exists(), 'use a new sandbox name'
    if not env.exists(): assert place('server',job)==env
    live=lab/'server/Frost1211'
    if not world.exists():shutil.copytree(live,world,ignore=shutil.ignore_patterns('*.old','session.lock'))
    assert not (world/'session.lock').exists() and sha(world/'level.dat')==sha(live/'level.dat')
    assert (world/'fjord.campaign').read_text('utf8').strip()=='fjord-v1'
    assert all(f.resolve()==f and f.stat().st_nlink==1 for f in world.rglob('*') if f.is_file())
    for name in (eye,roam,atlas):
        f=env/'mods'/name
        assert f.resolve()==f and f.is_file() and f.stat().st_nlink==1 and not f.samefile(lab/'server/mods'/name)
    return env,world,report

def build_probes(report,base,mode):
    files=[src/'qa-season/R11Train.java',src/'probe/season13/SeasonBudget.java',stage/'season13/qa/SeasonFixture.java',
           *sorted(code.glob('*.java'))]
    if mode:files=sorted((src/'wanderers/checks').glob('*.java'))
    cp=[*base.values(),*(f for f in classpath(lab/'server/mods') if f.is_file() and f.name not in base),
        *sorted((stage/'season13/libraries').glob('*.jar'))]
    classes=compile_java(files,report/'test',cp)
    prefixes={eye:'fw/aware/',roam:'fw/wander/',atlas:'northatlas/'}
    assert all(k.startswith(tuple(prefixes.values())) for k in classes)
    if mode:assert 'fw/wander/EncounterQA.class' in classes
    else:assert {'fw/aware/BalanceForge.class','fw/wander/BalanceWalk.class','northatlas/SeasonFixture.class'}<=classes.keys()
    return {name:{k:v for k,v in classes.items() if k.startswith(prefix)} for name,prefix in prefixes.items()}

def main(job,stage_only,compile_only,mode):
    env,world,report=stage_profile(job)
    print('Isolated profile',env,flush=True)
    if stage_only:return
    report.mkdir(parents=True)
    base={eye:work/eye,roam:work/roam,atlas:lab/'server/mods'/atlas}
    for path in base.values(): assert path.resolve()==path and path.is_file()
    modset={f.name:sha(f) for f in (env/'mods').glob('*.jar') if f.name not in (eye,roam)}
    assert modset=={f.name:sha(f) for f in (lab/'server/mods').glob('*.jar') if f.name not in (eye,roam)}
    gun=env/'tacz'/pack
    assert gun.resolve()==gun and gun.stat().st_nlink==1
    if (work/pack).is_file():shutil.copyfile(work/pack,gun)
    else:assert sha(gun)==sha(lab/'server/tacz'/pack)
    hashes={k:sha(f) for k,f in base.items()}
    injected=build_probes(report,base,mode)
    for name, additions in injected.items():
        dest=env/'mods'/name
        with zipfile.ZipFile(base[name]) as z:assert not additions.keys()&z.NameToInfo.keys()
        package(dest,additions,base[name])
    record(report/'info.json',dict(candidates=hashes,gun=sha(gun),dependencies=modset,world=world.name,
        probes={key:sorted(items) for key,items in injected.items()},tested={n:sha(env/'mods'/n) for n in base}))
    print('Test candidates',hashes,flush=True)
    if compile_only:return

    with socket.socket() as sock:
        sock.bind(('127.0.0.1',0))
        port=sock.getsockname()[1]
    props=env/'server.properties'
    assert not props.exists()
    props.write_text(f"""server-ip=127.0.0.1
server-port={port}
online-mode=true
enforce-secure-profile=true
enable-query=false
enable-rcon=false
level-name={world.name}
view-distance=3
simulation-distance=3
difficulty=easy
max-tick-time=180000
""",'ascii')
    flags=['-Dfrost.'+key+'=true' for key in
           'fjord market.place greenMerchant banya crowTower walrus beaver expand5500 magpie snowTheatre'.split()]
    command=['java','-Xms1G','-Xmx5G',*options(),*flags,('-Dwander.test='+mode if mode else '-Dbalance.world='+world.name),
             '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui']
    log=report/'console.txt'
    start=time.monotonic()
    def trace():return log.read_text('utf8','replace')
    with log.open('wb') as stream:
        proc=subprocess.Popen(command,cwd=env,stdin=subprocess.PIPE,stdout=stream,stderr=subprocess.STDOUT,
                              creationflags=subprocess.CREATE_NO_WINDOW)
        (report/'pid').write_text(str(proc.pid))
        try:
            while time.monotonic()-start<360 and proc.poll() is None:
                time.sleep(.65)
                t=trace()
                if mode and ('WANDER END ' in t or 'WANDER FAIL ' in t):break
                if 'BAL11 FAIL' in t or ('BAL11 FORGE DONE' in t and 'BAL11 WALK DONE' in t):break
        finally:
            if proc.poll() is None:
                try:proc.communicate(b'wanderers status\nsave-all flush\nstop\n',timeout=115)
                except subprocess.TimeoutExpired:
                    proc.kill();proc.wait()
                    raise
            t=trace()
            evidence=[s[s.index('BAL11 '):] for s in t.splitlines() if 'BAL11 ' in s]
            if mode:evidence=[s for s in t.splitlines() if s.startswith('WANDER ')]
            (report/'checks.txt').write_text('\n'.join(evidence)+'\n','utf8')
            print('\n'.join(evidence[-14:]))
    assert proc.returncode==0 and 'All dimensions are saved' in t and '/FATAL]' not in t,log
    if mode:
        assert 'WANDER FAIL' not in t and 'WANDER END ' in t and 'WANDER MISS' not in t
        print('Combat test',mode,'OK',job)
        return
    if 'fw/aware/BalancePower.class' in injected[eye]:assert 'BAL11 POWER DONE' in t
    assert 'BAL11 FAIL' not in t and 'BAL11 FORGE DONE' in t and 'BAL11 WALK DONE' in t,log
    assert t.count('BAL11 WEAPON ')==21 and t.count('BAL11 BOSS ')==8,log
    assert not [s for s in t.splitlines() if '/ERROR]' in s and re.search('frosteye|frostwanderers|fw[.](aware|wander)',s,re.I)],log
    print(job,'21 paths, 8 encounters, clean stop',round(time.monotonic()-start,1),'s',flush=True)

if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('job')
    args.add_argument('--stage',action='store_true')
    args.add_argument('--compile',action='store_true')
    args.add_argument('--mode',choices=('fight','counters','survey','many'))
    ns=args.parse_args()
    main(ns.job,ns.stage,ns.compile,ns.mode)
