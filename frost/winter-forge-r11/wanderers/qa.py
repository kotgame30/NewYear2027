"""Strictly disposable game clients, servers and worlds for the Wanderers."""
from pack import *
from trial import place,options
import time,subprocess,socket
sandbox=Path(os.environ['WINTER_SANDBOX']).resolve()
assert sandbox.name=='sandboxes'and sandbox.parent.name=='WinterWalk07'and not sandbox.is_relative_to(lab.resolve())
def report(job):
    assert re.fullmatch('[a-zA-Z0-9_-]+',job)
    base=work/'runs'/job;base.mkdir(parents=True)
    return base
def stage_mod(profile,folder,buildkey,tests=()):
    live=buildkey=='live'
    artifact=(lab/profile.name/'mods'/jar)if live else home/(jar if buildkey=='release' else buildkey+'.jar')
    meta=js(home/((jar if live else artifact.name)+'.json'))
    assert sha(artifact)==meta['sha256']
    side=profile/'mods'
    assert profile.is_relative_to(sandbox)and side.resolve()==side
    dest=side/jar
    assert not dest.exists()or dest.stat().st_nlink==1 and dest.resolve()==dest
    orig=js(work/'initial.json')[profile.name]
    checked={p.name:sha(p)for p in side.glob('*.jar')if p!=dest}
    assert checked==orig,'Change in the staged dependency set'
    assert {p.name:sha(p)for p in (lab/profile.name/'mods').glob('*.jar')if p.name!=jar}==orig
    assert checked[eye]==meta['eye']
    if tests:
        c=compile_java(tests,folder/'compiled',[artifact,*(p for p in classpath(lab/'client/mods') if p.name!=jar)])
        assert all(k.startswith('fw/wander/')for k in c)
        with zipfile.ZipFile(artifact)as z:assert not(c.keys()&set(z.namelist()))
        package(dest,c,artifact)
    else:
        shutil.copyfile(artifact,dest);assert sha(dest)==meta['sha256']
    record(folder/'input.json',dict(side=profile.name,source=str(artifact),live=live,sha=meta['sha256'],qa=sha(dest),mods=checked,classes=[f.name for f in tests]))
def flags():
    return ['-Dfrost.'+key+'=true'for key in 'fjord market.place greenMerchant banya crowTower walrus beaver expand5500 magpie snowTheatre'.split()]
def port():
    with socket.socket()as b:
        b.bind(('127.0.0.1',0))
        return b.getsockname()[1]
def setup(profile,world,campaign,p,simulation=3):
    dst=profile/world
    assert dst.resolve()==dst and dst.is_relative_to(sandbox)
    if campaign and not dst.exists():
        shutil.copytree(lab/'server/Frost1211',dst,ignore=shutil.ignore_patterns('session.lock','*.old'))
    gen='' if campaign else """level-type=minecraft\\:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":3},{"block":"minecraft:snow_block","height":1}],"biome":"minecraft:snowy_plains"}
generate-structures=false"""
    (profile/'server.properties').write_text(f"""server-ip=127.0.0.1
server-port={p}
online-mode=true
enable-query=false
enable-rcon=false
max-players=12
level-name={world}
view-distance={simulation}
simulation-distance={simulation}
difficulty={os.environ.get('WAND_DIFFICULTY','normal')}
max-tick-time=180000
spawn-animals=false
{gen}
""",'ascii')
def server(job,version='logic',mode='survey',slot='encounters',world=None):
    folder=report(job)
    name=world or job
    assert re.fullmatch('[a-zA-Z0-9_-]+',name)
    profile=place('server',slot)
    scripts=sorted((here/'checks').glob('*.java')) if mode!='post' else []
    stage_mod(profile,folder,version,scripts)
    setup(profile,name,mode not in ('lab','arena'),port(),3)
    cli=['java','-Xms1G','-Xmx5G',*options(),*flags(),'-Dwander.test='+mode,'-Dwander.dir='+str(folder),
        '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui']
    log=folder/'console.txt'
    def read():return log.read_text('utf8','replace')
    with log.open('wb')as file:
        proc=subprocess.Popen(cli,cwd=profile,stdin=subprocess.PIPE,stdout=file,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (folder/'pid').write_text(str(proc.pid))
        t=time.monotonic()
        def send(s):proc.stdin.write((s+'\n').encode());proc.stdin.flush()
        try:
            while time.monotonic()-t<360 and proc.poll()is None:
                time.sleep(.65)
                txt=read()
                if 'Done (' in txt and (mode=='post' or 'WANDER END' in txt):break
            else:raise RuntimeError('No finish signal')
            send('wanderers status')
            send('save-all flush')
            send('stop')
            proc.wait(90)
            txt=read()
            assert 'All dimensions are saved'in txt and proc.returncode==0
            assert 'WANDER FAIL'not in txt
            assert not [l for l in txt.splitlines() if 'ERROR' in l and 'frostwanderers' in l]
            print(job,version,mode,'clean stop',round(time.monotonic()-t,1))
        finally:
            if proc.poll()is None:
                send('stop');proc.wait(90)
            lines=read().splitlines()
            print('\n'.join(x[-270:] for x in lines if 'WANDER'in x or '[FATAL' in x or 'Caused by:'in x and 'net.' not in x)[-1500:])
if __name__=='__main__':server(*sys.argv[1:])
