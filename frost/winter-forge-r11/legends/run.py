"""Launch stage-8 checks only on disposable copies of the campaign."""
from legend import *
from trial import options,place
import time,subprocess,socket
sandbox=Path(os.environ['WINTER_SANDBOX']).resolve()
assert sandbox==Path('C:/Users/kotga/AppData/Local/Temp/WinterBooks08/sandboxes')
def prep(job,side='server',slot='north',live=False,probe=True):
    assert re.fullmatch('[a-zA-Z0-9_]+',job)
    results=work/'runs'/job;results.mkdir(parents=True)
    env=place(side,slot)
    assert env.resolve()==sandbox/slot/side
    mods=env/'mods'
    orig=lab/side/'mods'/jar if live else artifact
    key=verify()
    assert sha(orig)==key
    target=mods/jar
    assert target.resolve()==target and (not target.exists()or target.stat().st_nlink==1)
    if probe:
        files=sorted((here/'checks').glob('*.java'))
        if side=='client':files+=sorted((here/'screen').glob('*.java'))
        classes=compile_java(files,results/'classes',[orig,*deps()])
        assert classes and all(k.startswith('fw/legends/qa/')for k in classes)
        package(target,classes,orig)
    else:
        shutil.copyfile(orig,target)
        assert sha(target)==key
    before={f.name:sha(f)for f in (lab/side/'mods').glob('*.jar') if f.name!=jar}
    assert {f.name:sha(f)for f in mods.glob('*.jar')if f.name!=jar}==before
    record(results/'info.json',dict(sha=key,qa=sha(target),live=live,side=side,mods=before))
    return env,results
def server(job,mode='boot',slot='north',version='test',mapname=''):
    real=version=='live'
    env,results=prep(job,slot=slot,live=real,probe=mode=='test'or mode=='again'or mode=='actors')
    name=mapname or job
    assert re.fullmatch('[a-zA-Z0-9_]+',name)
    if not(env/name).exists():
        assert mode!='again'
        shutil.copytree(lab/'server/Frost1211',env/name,ignore=shutil.ignore_patterns('*.old','session.lock'))
    with socket.socket()as s:
        s.bind(('127.0.0.1',0))
        port=s.getsockname()[1]
    (env/'server.properties').write_text(f"""server-ip=127.0.0.1
server-port={port}
online-mode=true
enforce-secure-profile=true
enable-query=false
enable-rcon=false
level-name={name}
view-distance=3
simulation-distance=3
difficulty=easy
max-tick-time=180000
""",'ascii')
    flags=['-Dfrost.'+key+'=true'for key in 'fjord market.place greenMerchant banya crowTower walrus beaver expand5500 magpie snowTheatre'.split()]
    args=['java','-Xms1G','-Xmx5G',*options(),*flags,'-Dlegend.test='+mode,
             '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui']
    log=results/'console.txt'
    def read():return log.read_text('utf8','replace')
    with log.open('wb')as f:
        proc=subprocess.Popen(args,cwd=env,stdin=subprocess.PIPE,stdout=f,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (results/'pid').write_text(str(proc.pid))
        t=time.monotonic()
        try:
            while time.monotonic()-t<240 and proc.poll()is None:
                time.sleep(.5)
                trace=read()
                if mode=='boot' and 'W11 glass round='in trace or 'LEGEND END'in trace:break
            if proc.poll()is None:
                proc.stdin.write(b'wanderers status\nsave-all flush\nstop\n');proc.stdin.flush()
                proc.wait(100)
        finally:
            if proc.poll()is None:proc.stdin.write(b'stop\n');proc.stdin.flush();proc.wait(100)
            trace=read()
            print('\n'.join(x[-270:]for x in trace.splitlines()if re.search('LEGEND |W11 clear |W11 .*round=|/FATAL|Caused by:.*[Mm]ixin|Exception: Snow Theatre|InjectionError|AssertionError|[Ee]rror.*frostlegend',x))[-1680:])
        assert proc.returncode==0 and 'All dimensions are saved'in trace and 'W11 glass round='in trace
        assert 'LEGEND FAIL' not in trace and (mode=='boot'or 'LEGEND END'in trace)
        assert not any('/ERROR]'in x and 'frostlegend'in x.lower()for x in trace.splitlines())
        print('Clean stop',job,round(time.monotonic()-t,1))
if __name__=='__main__':server(*sys.argv[1:])
