"""Verify the map in an isolated copy of the dedicated R13 server."""
from trial import place,prepare,result,options
from audit import audit
from apply import execute
from sites import sites
from pathlib import Path
import shutil,socket,sys,subprocess,time,json,zipfile,os
def run(job,version):
    template=Path('E:/NewYear2027/CombatLab/setup/runtime-fjord-combat/Frost1211')
    work=Path(os.environ['HEARTH'])
    parent=Path(os.environ['TEMP'])/'WinterHearth30'
    loot=version=='WorkshopLoot'
    source=parent/job/'Frost1211'
    assert not any((template/'playerdata').iterdir())
    assert not any(p.is_symlink()or p.is_junction()for p in template.rglob('*'))
    shutil.copytree(work/'BeforeLoot/Frost1211' if loot else template,source)
    delta=work/(version+'.zip')
    execute([source],delta,work/'backups-server',True)
    if loot:
        from loot import verify
        verify(source)
    else:audit(source)
    with zipfile.ZipFile(delta)as z:places=json.loads(z.read('places.json'))
    test=place('server','dedloot' if loot else 'dedicated')
    report=result(job)
    prepare(test,report,'post')
    shutil.copytree(source,test/'Frost1211',ignore=shutil.ignore_patterns('session.lock'))
    with socket.socket()as b:
        b.bind(('127.0.0.1',0))
        port=b.getsockname()[1]
    (test/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=true\nenable-query=false\nenable-rcon=false\nmax-players=2\nview-distance=4\nsimulation-distance=4\nmax-tick-time=240000\nlevel-name=Frost1211\n','ascii')
    flags=['-Dfrost.'+key+'=true'for key in 'fjord market.place greenMerchant banya crowTower walrus beaver expand5500 magpie snowTheatre'.split()]
    args=['java','-Xms1G','-Xmx6G',*options(),*flags,'@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui']
    log=report/'console.txt'
    def read():return log.read_text('utf8','replace')
    with log.open('wb')as out:
        p=subprocess.Popen(args,cwd=test,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (report/'pid').write_text(str(p.pid))
        def wait(pattern,limit=170):
            t=time.monotonic()
            while p.poll()is None and time.monotonic()-t<limit:
                if pattern in read():return
                time.sleep(.5)
            raise RuntimeError(read()[-450:])
        def command(s):p.stdin.write((s+'\n').encode());p.stdin.flush()
        try:
            wait('Done (')
            command('gamerule randomTickSpeed 0')
            command('gamerule doMobSpawning false')
            for info in places:
                x,y,z=info['center']
                command(f'forceload add {x} {z}')
            time.sleep(8)
            for info in places:
                for j,(x,y,z)in enumerate(info['chests']):
                    case='Items[1]'
                    if loot:
                        item=info['loot'][j]
                        assert item['pos']==[x,y,z]
                        case='Items[{Slot:%db,id:"%s"}]'%(item['slot'],item['item'])
                    command(f'execute if block {x} {y} {z} minecraft:chest if data block {x} {y} {z} {case} run say VERIFIED-WORKSHOP-{info["id"]}-{j}')
            command('say HEARTH-CHECK-COMPLETE')
            wait('HEARTH-CHECK-COMPLETE')
            for info in places:
                x,y,z=info['center']
                command(f'forceload remove {x} {z}')
            command('save-all flush')
            command('stop');p.wait(90)
            assert p.returncode==0 and 'All dimensions are saved' in read()
            assert read().count('VERIFIED-WORKSHOP-')==24
            print('Dedicated R13 server: 24/24 named supply chests checked')
            if loot:verify(test/'Frost1211',True)
            else:audit(test/'Frost1211',True)
        finally:
            if p.poll() is None:command('stop');p.wait(90)
if __name__=='__main__':run(*sys.argv[1:])
