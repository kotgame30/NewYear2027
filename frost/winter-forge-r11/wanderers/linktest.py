"""One unmodified dedicated server and a client monitoring the vanilla network.
The disposable server listens on localhost only. No test accounts on live worlds.
"""
from showcase import *
import contextlib,uuid
def connect(job,version='release'):
    base=report(job);sv=place('server','road');cl=place('client','road')
    for pr in [cl,sv]:
        q=base/pr.name;q.mkdir()
        stage_mod(pr,q,version,[here/'link/RoadClient.java']if pr==cl else [])
    name="AtlasView"
    unique=uuid.UUID(bytes=hashlib.md5(('OfflinePlayer:'+name).encode(),usedforsecurity=False).digest(),version=3)
    p=port()
    setup(sv,job,False,p,4)
    props=sv/'server.properties'
    props.write_text(props.read_text('ascii').replace('online-mode=true','online-mode=false')+"""
enforce-secure-profile=false
white-list=true
enforce-whitelist=true
enable-command-block=false
spawn-protection=0
""",'ascii')
    (sv/'whitelist.json').write_text(json.dumps([dict(name=name,uuid=str(unique))]),'utf8')
    os.environ['WAND_FULL']='0'
    prepare(cl,job,1220,740,game=False)
    with contextlib.ExitStack()as stack:
        def boot(where,args):
            log=stack.enter_context((base/where.name/'console.txt').open('wb'))
            q=subprocess.Popen(['java',*options(),*args],cwd=where,stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
            (base/where.name/'pid').write_text(str(q.pid))
            return q
        def read(side):
            return (base/side/'console.txt').read_text('utf8','replace')
        def commands(*lines):
            server.stdin.write(('\n'.join(lines)+'\n').encode());server.stdin.flush()
        def seen(tag):
            return (base/('seen-'+tag)).is_file()
        def wait(check,limit,stage):
            t=time.monotonic()
            while not check():
                if server.poll()!=None or client is not None and client.poll()!=None:raise RuntimeError('exit '+stage)
                if time.monotonic()-t>limit:raise RuntimeError('timeout '+stage)
                time.sleep(.21)
            print('Network PASS',stage,flush=True)
        client=None
        server=boot(sv,['-Xms1G','-Xmx4G','@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'])
        try:
            wait(lambda:'Done ('in read('server'),190,'server')
            time.sleep(2.5)
            if server.poll() is not None:raise AssertionError('stopped after start')
            commands('gamerule doDaylightCycle false','time set noon','weather clear','gamerule doWeatherCycle false',
                 'gamerule doMobSpawning false','gamerule naturalRegeneration false','gamerule spawnRadius 0')
            client=boot(cl,['-Dwander.dir='+str(base),'-Dwander.port='+str(p),'@forge.args'])
            wait(lambda:seen('joined'),250,'connected')
            time.sleep(2.5)
            commands('gamemode creative AtlasView','tp AtlasView -115.5 124 -265.5 0 0')
            time.sleep(3)
            commands('fill -130 123 -278 -100 123 -233 minecraft:snow_block','tp AtlasView -115.5 124 -265.5 0 0')
            time.sleep(.8)
            commands('gamemode survival AtlasView','effect give AtlasView minecraft:resistance 240 3 true',
                'effect give AtlasView minecraft:regeneration 240 2 true','wanderers status')
            specs=['WARD','TOLL','CROSS','FADE','SCRIPT','FORGE','DRAW','SCOPE']
            distance=[5,6,5,4,8,4,11,15]
            for i,entry in enumerate(data()):
                k=entry['id']
                commands('tp AtlasView -115.5 124 -265.5 0 2',f'summon frostwanderers:{k} -115.5 124 {-265.5+distance[i]}')
                wait(lambda:seen('actor-'+k),15,k)
                wait(lambda:seen('move-'+k+'-'+specs[i]) and seen('bar-'+k),14,'sync '+k)
                if k=='widow':wait(lambda:seen('reflection'),8,'reflection')
                if k in ('lynx','owl','stag'):
                    wait(lambda:seen('bolt-'+str({'lynx':2,'owl':1,'stag':0}[k])),10,k+' projectile')
                time.sleep(1.69)
                commands('damage @e[type=frostwanderers:'+k+',sort=nearest,limit=1] 8000 minecraft:player_attack by AtlasView')
                wait(lambda:seen('drop-'+entry['item'].split(':')[1]),12,'drop '+k)
                time.sleep(1.2)
            print('Network PASS',sorted(f.name for f in base.glob('seen-stride*')),flush=True)
        finally:
            (base/'exit').write_text('stop')
            if client and client.poll()is None:
                try:client.wait(45)
                except subprocess.TimeoutExpired:client.terminate();client.wait(15)
            if server.poll()is None:
                commands('save-all flush','stop')
                server.wait(100)
        assert server.returncode==client.returncode==0
        assert 'All dimensions are saved'in read('server') and seen('done')
        assert not any('/ERROR]'in l and 'frostwanderers'in l for l in (read('server')+read('client')).splitlines())
        print('Network PASS',job)
if __name__=='__main__':connect(*sys.argv[1:])
