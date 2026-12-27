"""Solo loopback server guard. Stop only the process this script starts, via its own stdin."""
from common import *
import psutil,re
def run(version,mode,tag,world='fresh'):
    assert mode in ('clean','stock','reopen','lift','lifting','party','again','limits','cliff','fall','guard','rearm','group','duet','defend','trade','awards','escape','conflict','convoy','park','unseal','icebench','wind','handover','restore','restored','visitors')
    assert version in ('before','after') and tag.replace('-','').isalnum()
    assert world in ('fresh','keep')
    # Wait for the previous loopback listener to release its address. Never
    # interrupt processes and never bind to a different or public interface.
    for attempt in range(18):
        try:
            with socket.socket() as test:
                if hasattr(socket,'SO_EXCLUSIVEADDRUSE'):test.setsockopt(socket.SOL_SOCKET,socket.SO_EXCLUSIVEADDRUSE,1)
                test.bind(('127.0.0.1',59311))
            break
        except OSError:
            if attempt==17:raise
            time.sleep(2)
    if psutil.virtual_memory().available<11*1024**3:raise RuntimeError('defer for other tests')
    assert (BASE/'eula.txt').read_text('utf-8-sig').strip().endswith('eula=true')
    candidate=os.environ.get('LYNX_TEST_STAGE','')
    stage=RUN/'stage'
    if candidate and version=='after':
        assert re.fullmatch('[a-zA-Z0-9-]+',candidate)
        root=RUN/candidate
        assert root.resolve().parent==RUN.resolve()and (root/'.lys-owned').is_file()
        stage=root/'stage'
    prepare(SERVER,version,stage)
    src=SERVER/'Frost1211'
    if world=='fresh':copy_world(src)
    else:assert (src/'.lys-owned').is_file()
    probe=SERVER/'mods/LynxSurvey.jar'
    if mode=='clean':probe.unlink(missing_ok=True)
    elif mode in ('convoy','icebench'):
        qa(SERVER,'convoy')
        from demo import itinerary
        route=itinerary('walk',version)
        if mode=='icebench':route=[s for s in route if s.split(',')[0] in ('floe','exitIce')]
        (SERVER/'route.csv').write_text('\n'.join(route)+'\n','utf8')
    else:qa(SERVER,'server')
    log=RUN/(tag+'.log')
    assert not log.exists()
    cmd=['java',*jvm,'-XX:ActiveProcessorCount=4','-Dlynx.qa='+mode,'-Dlynx.cliff.assert='+os.environ.get('LYNX_CLIFF','false'),'-Dlynx.shortrange='+('true' if os.environ.get('LYNX_SHORT')=='1' else 'false'),'-Dtrace.capture=true','-Dfrostlynx.trace=true',
         '@libraries/net/neoforged/neoforge/'+NF+'/win_args.txt','nogui']
    with log.open('wb') as out:
        p=sp.Popen(cmd,cwd=SERVER,stdin=sp.PIPE,stdout=out,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        print('LYS loopback',mode,p.pid,flush=True)
        started=time.monotonic();done=False
        try:
            while p.poll() is None and time.monotonic()-started<(3100 if mode=='convoy' else 360):
                time.sleep(.09 if mode=='lift' else .8)
                b=log.read_bytes()[-24576:]
                if b'LYS FAILED' in b or b'Encountered an unexpected exception' in b:break
                if mode=='clean' and b'BLUE TRACE E2 ready' in b:
                    time.sleep(4);done=True;break
                if mode!='clean' and b'LYS COMPLETE' in b:done=True;break
        finally:
            if p.poll() is None:
                p.stdin.write(b'stop\n');p.stdin.flush()
                p.wait(timeout=170)
            p.stdin.close()
    b=log.read_bytes()
    for line in b.decode('utf8','replace').splitlines():
        if line.startswith('LYS ') or 'Distant Light installed' in line:print(line[:190])
    assert done and p.returncode==0 and b'All dimensions are saved' in b,(log,p.returncode,b[-380:])
    if mode=='convoy':shutil.copyfile(SERVER/'route.csv',RUN/(tag+'.csv'))
    (RUN/(tag+'.sha256')).write_bytes(''.join(hashlib.sha256((SERVER/'mods'/file).read_bytes()).hexdigest()+'  '+file+'\n'
        for file in ('BlueTrace.jar','FrostNorth.jar','FrostLynxLab.jar','FrostLynx.jar')).encode())
    if mode!='clean' and (SERVER/'inventory.snbt').exists():
        (SERVER/'inventory.snbt').replace(RUN/(tag+'.snbt'))
    print('LYS stopped and saved',mode,p.pid)
if __name__=='__main__':run(*sys.argv[1:])
