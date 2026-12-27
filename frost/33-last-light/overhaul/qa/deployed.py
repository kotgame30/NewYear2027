"""Smoke-test the local D03 player launcher. Never operate on a live or nonlocal server."""
from pathlib import Path as P
import subprocess as sp,time,sys,json,shutil,hashlib,socket,os
base,out=P(sys.argv[1]).resolve(),P(sys.argv[2]).resolve()
settings=json.loads((base/'D03-build.json').read_text('utf8'))
rt=base/'Server/runtime-return'
props=(rt/'server.properties').read_text('utf-8-sig').splitlines()
assert {'server-ip=127.0.0.1','online-mode=true','server-port=59313','enforce-secure-profile=true'}<=set(props)
assert not (rt/'Frost1211/playerdata').is_dir() or not list((rt/'Frost1211/playerdata').glob('*.dat'))
assert len(list((rt/'mods').glob('*.jar')))==24 and not list((rt/'mods').glob('D03*.jar'))
with socket.socket() as test:test.bind(('127.0.0.1',59313))
out.mkdir(parents=True,exist_ok=True)
log=out/'server.log'
mods={f.name:hashlib.sha256(f.read_bytes()).hexdigest() for f in (rt/'mods').glob('*.jar')}
assert all(mods[k]==v for k,v in settings['mods'].items())
(out/'build.json').write_text(json.dumps(mods,indent=2,sort_keys=True),'utf8')
with log.open('wb') as f:
    p=sp.Popen([str(base/'Start-Glassier.cmd')],env={**os.environ,"D03QA":"1"},
            cwd=base,stdin=sp.PIPE,stdout=f,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
    print('launcher pid',p.pid,flush=True)
    ready=False
    try:
        until=time.monotonic()+360
        while p.poll() is None and time.monotonic()<until:
            data=log.read_bytes()
            if b'Encountered an unexpected exception' in data:break
            if b'Done (' in data:
                ready=True
                p.stdin.write(b'list\ndatapack list enabled\nsave-all flush\n');p.stdin.flush()
                time.sleep(8)
                break
            time.sleep(.8)
    finally:
        if p.poll() is None:p.stdin.write(b'stop\n');p.stdin.flush()
        print('exit',p.wait(timeout=210))
data=log.read_bytes()
assert ready and p.returncode==0
for need in [b'Starting Minecraft server on 127.0.0.1:59313',b'There are 0 of',b'file/aurora',b'Saved the game',b'All dimensions are saved']:assert need in data,need
with socket.socket() as test:test.bind(('127.0.0.1',59313))
print('PASS local clean dedicated server started, saved and exited. Port free.')
