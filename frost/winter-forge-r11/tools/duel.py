"""Only connects two isolated Minecraft test profiles on a private loopback port."""
from trial import *
import contextlib,uuid
run=sys.argv[1]
report=result(run)
names_qa=('NorthHunter','NorthWitness')
mirror='post' in sys.argv
server=place('server','check-'+run if mirror else 'spire')
client=place('client','check-'+run if mirror else 'spire')
second=place('client','witness-'+run if mirror else 'witness')
legacy='legacy' in sys.argv
assert not mirror or legacy
for side,directory in [('server',server),('player',client),('witness',second)]:
    status=report/side;status.mkdir()
    if side=='server':
        stage_file=src/'net-test/FrostStages.java'
        if not legacy:
            stage_file=status/'FrostStages.java'
            text=(src/'net-test/FrostStages.java').read_text('utf8')
            assert text.count('p.stopUsingItem();inv.clearContent();')==1
            study='R11Train.profile(p,id);' if season else """
            R11Train.seen(p,true);
            for(int j=0;j<8;j++)for(var node:plan(id).book().nodes())
                Chapters.purchase(p,node.id(),Chapters.rankOf(p,node.id()));
            """
            study+='if(training(p,id)!=2)throw new AssertionError("Training "+id);'
            stage_file.write_text(text.replace('p.stopUsingItem();inv.clearContent();','p.stopUsingItem();inv.clearContent();'+study),'utf8')
        fixtures=[] if legacy else training()+[stage_file]
    else:
        fixtures=[prev/'net-test/TwoHunters.java' if legacy else src/'net-test/ForgeHunters.java']
    prepare(directory,status,(('post' if side=='server' else 'post-client-duel')if mirror else 'duel'),fixtures)
    assert sha(directory/'tacz'/pack)==sha(out/pack)
if legacy:assert sha(server/'mods'/eye)==sha(out/eye)
def offline_user(n):
    raw=hashlib.md5(('OfflinePlayer:'+n).encode('utf-8'),usedforsecurity=False).digest()
    return dict(name=n,uuid=str(uuid.UUID(bytes=raw,version=3)))
template=root/'EyeLab/Points/AlchemyR3/work/Client'
args=(root/'TracksLab/client/demo.args').read_text('utf-8-sig').split('"--demo"')[0]
assert 'accessToken' not in args and '--gameDir' not in args and '--launchTarget' in args
args=args.replace('expand5500=true','expand5500=false').replace('ActiveProcessorCount=7','ActiveProcessorCount=4').replace('-Xmx5G','-Xmx4G')
with socket.socket() as b:
    b.bind(('127.0.0.1',0))
    port=b.getsockname()[1]
world='World'+run
pack=root/'EyeLab/Points/ArsenalR8/work/server/ArsenalTest/datapacks/fw041'
if pack.is_dir():shutil.copytree(pack,server/world/'datapacks/fw041')
(server/'whitelist.json').write_text(json.dumps(list(map(offline_user,names_qa))),'utf8')
(server/'server.properties').write_text(f'''server-ip=127.0.0.1
server-port={port}
online-mode=false
enforce-secure-profile=false
white-list=true
enforce-whitelist=true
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
level-seed=37651488
spawn-protection=0
spawn-monsters=false
spawn-animals=true
max-tick-time=120000
motd=Disposable local network test
''','ascii')
def client_args(player,work):
    opt=(root/'TracksLab/client/options.txt').read_text('utf-8-sig')
    cfg=dict(renderDistance=4,simulationDistance=5,maxFps=55,biomeBlendRadius=0,guiScale=2,fullscreen='false',enableVsync='false',
        gamma='0.8',renderClouds='"false"',soundCategory_master='0.0',soundCategory_music='0.0',soundCategory_record='0.0',
        pauseOnLostFocus='false',onboardAccessibility='false',hideServerAddress='true')
    opt='\n'.join(x for x in opt.splitlines() if x.split(':')[0] not in cfg and not x.startswith(('lastServer:','soundCategory_')))
    opt+='\n'+''.join(f'{k}:{v}\n' for k,v in cfg.items())
    (work/'options.txt').write_text(opt,'utf8')
    cfg=work/'config/tacz-client.toml'
    cfg.write_text(cfg.read_text('utf8').replace('AutoSelectGunSmithTableFilter = true','AutoSelectGunSmithTableFilter = false'),'utf8')
    demo=['--demo','--username',player,'--accessToken','0','--version','neoforge-21.1.268','--gameDir',work.as_posix(),
        '--assetsDir',(Path(os.environ['APPDATA'])/'.minecraft/assets').as_posix(),'--assetIndex','17','--width','1366','--height','768']
    (work/'duel.args').write_text(args+'\n'+'\n'.join('"'+s+'"' for s in demo)+'\n','utf8')
    return ['-Dnight.localPort='+str(port),'-Dnight.testPlayer='+player,'-Dnight.duel='+report.as_posix(),'@duel.args']
def signal(which):
    f=report/'run.tmp';f.write_text(str(which),'ascii')
    for _ in range(50):
        try:os.replace(f,report/'run');return
        except PermissionError:time.sleep(.02)
    raise RuntimeError('client signal')
os.environ['ALSOFT_DRIVERS']='null'
players=[]
def text(name):return (report/(name+'.log')).read_text('utf8','replace')
def wait_for(check,seconds,phase):
    start=time.monotonic()
    while not check():
        if sv.poll()!=None or any(c.poll()!=None for c in players):
            raise RuntimeError('stopped during '+str(phase))
        if time.monotonic()-start>seconds:raise TimeoutError(phase)
        time.sleep(.25)
    print('passed stage',phase,flush=True)
def commands(*lines):
    sv.stdin.write(('\n'.join(lines)+'\n').encode());sv.stdin.flush()
def both(n,timeout=35):wait_for(lambda:all((report/(name+'.'+str(n))).exists() for name in names_qa),timeout,n)
with contextlib.ExitStack() as stack:
    def boot(name,where,more):
        output=stack.enter_context((report/(name+'.log')).open('wb'))
        p=subprocess.Popen(['java','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=9','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=9',
          '-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8',*more],cwd=where,stdin=subprocess.PIPE,
          stdout=output,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (report/(name+'.pid')).write_text(str(p.pid))
        return p
    sv=boot('server',server,['-Dwf.station='+report.as_posix(),'-Xms768m','-Xmx3300m','-XX:ActiveProcessorCount=5','@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'])
    try:
        wait_for(lambda:'Done (' in text('server'),190,'server')
        commands('gamerule doDaylightCycle false','time set noon','weather clear','gamerule doWeatherCycle false',
                 'gamerule doMobSpawning false','gamerule naturalRegeneration false','gamerule spawnRadius 0',
                 'forceload add 160 176 199 219','fill 165 123 180 192 123 212 minecraft:snow_block',
                 'setworldspawn 179 124 196')
        for n,w in zip(names_qa,[client,second]):
            players.append(boot(n,w,client_args(n,w)))
        both(0,245)
        time.sleep(2.5)
        if not legacy:
            commands('list','gamemode survival @a','clear @a','tp NorthHunter 179.5 124 196.5 0 0',
                     'tp NorthWitness 182.3 124 201.5 150 8','effect clear @a',
                     'execute as NorthHunter at @s run frostspec book 15')
            time.sleep(1.1)
            for k in (1,2,3,4,5,6,7,8,10,11,12,13,14,15,16):
                if k==3:commands('setblock 179 124 198 minecraft:smithing_table')
                if k==5:commands('setblock 179 124 198 minecraft:air')
                if k>=5:
                    commands('tp NorthHunter 179.5 124 196.5 0 6',
                             'effect give NorthWitness minecraft:instant_health 1 4 true',
                             'effect clear NorthWitness minecraft:slowness',
                             'tp NorthWitness 179.5 124 '+('199.0' if k in (11,12,13,14) else '202.5')+' 180 4')
                time.sleep(.65);signal(k);both(k,50)
        else:
            commands('list','gamemode survival @a','clear @a','tp NorthHunter 179.5 124 196.5 0 0',
                     'tp NorthWitness 179.5 124 200.5 180 0','effect clear @a minecraft:resistance',
                     'execute as NorthHunter at @s run relics grant ace_of_diamonds',
                     'item replace entity NorthHunter hotbar.1 with minecraft:iron_sword',
                     'item replace entity NorthHunter hotbar.2 with minecraft:bow',
                     'item replace entity NorthHunter weapon.offhand with minecraft:gold_nugget',
                     'item replace entity NorthHunter hotbar.3 with minecraft:arrow 16',
                     'execute as NorthHunter at @s run relics grant blue_second',
                     'execute as NorthWitness at @s run relics grant blue_second')
            time.sleep(1)
            for k in range(1,5):
                signal(k);both(k,50)
            # Second exchange. Check a single two-relic arrow from both clients.
            commands('fill 178 124 205 180 127 205 minecraft:spruce_planks',
                     'tp NorthHunter 179.5 124 196.5 0 0',
                     'tp NorthWitness 181.15 124 203.3 49 10',
                     'execute as NorthHunter at @s run relics grant glass_eye',
                     'execute as NorthHunter at @s run relics grant amber_firefly')
            signal(5);both(5,45)
            for k in (6,7):
                signal(k);both(k,25)
            # Distinct chapter ownership over the real container protocol.
            commands('clear @a','execute as NorthHunter at @s run frostspec book 19',
                     'execute as NorthWitness at @s run frostspec book 1')
            time.sleep(1.0);signal(8);both(8,40)
            # Standard TaCZ item data. The untouched server owns all shot checks and ammo.
            commands('clear @a','tp NorthHunter 179.5 124 196.5 0 7.5','tp NorthWitness 179.5 124 200.5 180 3',
                     'effect give NorthWitness minecraft:instant_health 1 4 true',
                     'execute as NorthHunter at @s run relics grant stage_boots',
                     'item replace entity NorthHunter hotbar.5 with tacz:modern_kinetic_gun[minecraft:custom_data={GunId:"tacz:hk_mp5a5",GunCurrentAmmoCount:16,HasBulletInBarrel:1b,GunFireMode:"SEMI"}]')
            time.sleep(1.0);signal(10);both(10,45)
            signal(11);both(11,45)
        signal(9)
        for c in players:c.wait(50)
        assert not any(c.returncode for c in players)
        notes=[s for name in names_qa for s in text(name).splitlines() if s.startswith('DUEL ')]
        status=[s for s in notes if ' OK ' in s];errors=[s for s in notes if ' FAIL ' in s]
        summary=f'TOTAL pass={len(status)} fail={len(errors)}'
        (report/'summary.txt').write_text('\n'.join(notes+[summary])+'\n','utf8')
        print('\n'.join(errors+[summary]),flush=True)
        assert len(status)>=(85 if legacy else 45) and not errors and all('COMPLETE failures=0' in text(n) for n in names_qa)
    finally:
        signal(9)
        for c in players:
            if c.poll() is None:
                try:c.wait(12)
                except subprocess.TimeoutExpired:c.kill();c.wait()
        if sv.poll() is None:
            commands('save-all flush','stop')
            try:sv.wait(45)
            except subprocess.TimeoutExpired:sv.kill();sv.wait()
    assert sv.returncode==0 and 'All dimensions are saved' in text('server')
