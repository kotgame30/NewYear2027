"""Instrument only a disposable copy. Retain the runtime's authentication and secure profiles."""
from build import *
from route import plan
import json,socket,shutil,time,subprocess as sp
LOG=RT.parent
def instrument(source):
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        classes=Path(tmp)/'audit'
        compile_java((HERE/'dedicated').glob('*.java'),classes,[source])
        dest=RT/'mods'/source.name
        with zipfile.ZipFile(source) as a,zipfile.ZipFile(dest,'w') as z:
            for n in a.namelist():write(z,n,a.read(n))
            for f in classes.rglob('*.class'):write(z,f.relative_to(classes).as_posix(),f.read_bytes())
def run(tag,migration=None):
    disposable()
    clean='clean' in sys.argv or migration is not None
    assert tag.isalnum() and RT.name=='server' and RT.parent.name=='runs'
    props=(RT/'server.properties').read_text(encoding='utf-8-sig').splitlines()
    assert set(['server-ip=127.0.0.1',f'server-port={PORT}','online-mode=true','enforce-secure-profile=true','gamemode=survival','difficulty=normal'])<=set(props)
    with socket.socket() as sock:sock.bind(('127.0.0.1',PORT))
    source=ORIG if tag.startswith('base') else OUT/ORIG.name
    for name in ('FrostTrials.jar','FrostNorthernAtlas.jar'):
        overlay=source.parent/name
        if overlay.exists():shutil.copy2(overlay,RT/'mods')
    if migration is not None:
        assert migration.resolve()==OUT/'move-once.jar'
        shutil.copy2(migration,RT/'mods'/source.name)
    elif clean:shutil.copy2(source,RT/'mods')
    else:
        instrument(source)
        plan(RT/'route.txt','span' in tag,'reverse' in tag,'stair' in tag,'loft' in tag)
        if tag.startswith('treads'):
            from spans import edges
            edges(RT/'edges.txt')
    # The disposable marker is created only by the profile initializer.
    # Record the binary behind each result as well as the instrumented copy.
    # This holds no player identifier, access token or launch command.
    profile={k:sha(source.parent/k) for k in ('FrostTheatre.jar','FrostTrials.jar','FrostNorthernAtlas.jar')}
    profile['loaded']=sha(RT/'mods'/source.name)
    profile['port']=PORT
    profile['instrumented']=not clean
    profile['mode']='transfer' if migration else 'clean' if clean else 'real time' if 'normal' in sys.argv else 'sprint'
    if clean and migration is None:assert profile['loaded']==profile[source.name]
    (LOG/(tag+'.profile.json')).write_text(json.dumps(profile,indent=2)+'\n','ascii')
    log=LOG/(tag+'.log')
    stop=LOG/(tag+'.stop')
    stop.unlink(missing_ok=True)
    jvm=(LOG/'jvm.txt').read_text().replace('ActiveProcessorCount=6','ActiveProcessorCount=4').split()
    if migration is not None:jvm.insert(0,'-Dmagpie.transfer=copy')
    with log.open('wb') as out:
        p=sp.Popen(['java','-Dmagpie.qa='+tag,'-Dtheatre.trace=true',*jvm],cwd=RT,stdin=sp.PIPE,stdout=out,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        print(tag,p.pid,flush=True)
        sent=False
        try:
            for _ in range(3600):
                if p.poll() is not None or stop.exists():break
                time.sleep(.5)
                buf=log.read_bytes()[-200000:]
                if b'PILOT END' in buf or b'PILOT FAIL' in buf or b'Encountered an unexpected exception' in buf:break
                if b'PILOT START' in buf and not sent and 'normal' not in sys.argv:
                    p.stdin.write(b'tick sprint 70000t\n');p.stdin.flush();sent=True
                if clean and b'SNOW THEATRE READY' in buf:
                    time.sleep(8);break
        finally:
            if p.poll() is None:
                try:
                    p.stdin.write(b'stop\n');p.stdin.flush()
                except OSError:
                    # Windows may have closed stdin between poll() and flush().
                    if p.wait(timeout=45)==0:raise
            print('exit',p.wait(timeout=210),flush=True)
            shutil.copy2(source,RT/'mods')
    data=log.read_bytes()
    marker=b'SNOW THEATRE READY' if clean else b'PILOT END'
    if p.returncode or marker not in data or b'Encountered an unexpected exception' in data or b'PILOT FAIL' in data:
        print('FAILED:',log)
        raise SystemExit(1)
    print('PASS:',log)
if __name__=='__main__':run(sys.argv[1])
