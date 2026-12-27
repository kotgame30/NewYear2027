"""W11 lab. Bootstrap only new local profiles, and verify an existing profile without writing.
Every path is derived from this checkout, never from a global launcher game directory.
"""
from build import HERE,BASE,OUT,RT,LIB,NEO,ORIG,sha
from coordinates import PATCH
from build import PLAY_ONLY,disposable,PORT
import json,re
import os,sys,shutil,socket,subprocess,zipfile
from pathlib import Path
ROOT=HERE.parents[3].resolve()
LAB=ROOT/'runs'
CLIENT=LAB/'play-client'
JARS={ORIG.name:'d3ddf4c6fb8555c71e216b92b6d7015e440b1bf66721753bc5bd30a8e1656df2',
      **{name+'.jar':value for name,*_,value in PATCH}}
ARGS='''-Dfrost.lodge=false -Dfrost.magpie=true -Dfrost.snowTheatre=true -Dfrost.fjord=true -Xms512m -Xmx6g -XX:ActiveProcessorCount=4 -Dfile.encoding=UTF-8 -Dfrost.greenMerchant=true -Dfrost.banya=true -Dfrost.crowTower=true -Dfrost.walrus=true -Dfrost.beaver=true -Dfrost.expand5500=true @libraries/net/neoforged/neoforge/21.1.268/win_args.txt nogui'''
CONFIG=f'''server-ip=127.0.0.1
server-port={PORT}
enable-query=false
enable-rcon=false
online-mode=true
enforce-secure-profile=true
gamemode=survival
difficulty=normal
level-name=Frost1211
level-seed=20270101
spawn-protection=0
allow-flight=false
view-distance=6
simulation-distance=5
max-players=12
max-tick-time=300000
log-ips=false
motd=FROST WAR / Snow Theatre / Local
'''
def require(test,reason):
    if not test:raise RuntimeError(reason)
def guard():
    require(__debug__ and RT==LAB/'server' and LAB.resolve()==LAB and RT.resolve()==RT and CLIENT.resolve()==CLIENT,
            'Use Python without -O at the root of your isolated checkout')
    with socket.socket() as test:test.bind(('127.0.0.1',PORT))
def inputs(pack):
    guard()
    source=pack/'runtime-return'
    require(source.resolve()!=RT,'The reference must be external to the lab')
    for jar,value in JARS.items():
        require(sha(source/'mods'/jar)==value,'Expected original W11 '+jar)
    require('eula=true' in (source/'eula.txt').read_text('utf-8-sig').splitlines(),
            'Requires a previously initialized W11 runtime with EULA already accepted by its owner')
    require(sha(pack/'Frost1211.zip')=='a4a352010ffd63c53158869b6742e055c9bfdab2ada85f2d8a64be3c7b577ffd',
            'Unexpected campaign seed archive')
    require((pack/'config-defaults').is_dir(),'Missing W11 client defaults')
    for name in ('mods','config','defaultconfigs','libraries','hooks.csv','mobspots.csv','north.csv','frost-1211.marker'):
        require((source/name).exists(),name)
    require((NEO/'neoforge-21.1.268-client.jar').is_file(),'Missing NeoForge 21.1.268 client')
    require(shutil.which('javac') and shutil.which('java'),'Put JDK 21 on PATH for this shell')
    print('Verified W11 pack and local inputs')
    return source
def init(pack):
    source=inputs(pack)
    for p in (RT,LAB/'jvm.txt',OUT,ORIG.parent):
        require(not p.exists(),'Keep existing profile intact. Use a fresh checkout. '+str(p))
    RT.mkdir(parents=True)
    (RT/'magpie.qa').touch()
    for name in ('mods','config','defaultconfigs','libraries'):shutil.copytree(source/name,RT/name)
    for name in ('frost-1211.marker','hooks.csv','mobspots.csv','north.csv','eula.txt'):
        shutil.copy2(source/name,RT/name)
    (RT/'server.properties').write_text(CONFIG,'ascii')
    (LAB/'jvm.txt').write_text(ARGS+'\n','ascii')
    ORIG.parent.mkdir()
    for jar in JARS:shutil.copy2(source/'mods'/jar,ORIG.parent/jar)
    print('Isolated staging runtime prepared. No worlds copied.')
def verify(profile,playable=True):
    require(profile in (CLIENT,RT),'Not a lab profile')
    if profile==RT:
        require((RT/'magpie.qa').is_file(),'Wrong server profile')
        cfg=dict(s.split('=',1) for s in (RT/'server.properties').read_text('utf-8-sig').splitlines() if '=' in s and not s.startswith('#'))
        options=(LAB/'jvm.txt').read_text('ascii').strip().split()
        require(options==ARGS.split() or options==ARGS.replace('ActiveProcessorCount=4','ActiveProcessorCount=6').split(),'Unexpected JVM arguments')
        for k in ('allow-flight','server-ip','server-port','online-mode','enforce-secure-profile','gamemode','difficulty','enable-rcon','enable-query','level-name'):
            require(k+'='+cfg.get(k,'') in CONFIG.splitlines(),'Unexpected server option '+k)
    require(not (profile/'mods/MagpieQA.jar').exists(),'A QA jar remains')
    for name in JARS:
        p=profile/'mods'/name
        require(sha(p)==sha(OUT/name),'Build mismatch '+name)
        with zipfile.ZipFile(p) as z:
            require(not any(f.startswith(('fw/theatre/Pilot','fw/theatre/Inspector','magpieqa/','fw/theatre/MoveHouse')) for f in z.namelist()),'Test bytecode in '+name)
    if PLAY_ONLY.exists():
        require(json.loads(PLAY_ONLY.read_bytes())==fingerprints(profile),'Play profile was changed after verification')
    if playable and profile==RT:
        import nbtlib
        b=nbtlib.load(RT/'Frost1211/data/frost_snow_play.dat')['data']
        require(int(b['Ready']) and int(b['Anchor'])==((-429<<38)|((-3308&0x3ffffff)<<12)|68),'Not the relocated play map')
        expected=int(re.search(r'EDITION = (\d+);',(BASE/'theatre/src/fw/theatre/House.java').read_text('utf8'))[1])
        require(int(b['House'])==expected,'Unexpected set revision')
    print('Play profile verified',profile)
def fingerprints(profile):
    return {f.name:sha(f) for f in sorted((profile/'mods').glob('*.jar'))}
def local_address():
    # A new compact, uncompressed servers.dat inside the play profile only.
    # Do not import accounts, copy a global list or pre-authorize resource packs.
    import nbtlib as nbt
    return nbt.File({'servers':nbt.List[nbt.Compound]([nbt.Compound({
        'name':nbt.String('FROST WAR · Сорока'),
        'ip':nbt.String(f'127.0.0.1:{PORT}'),
        'hidden':nbt.Byte(0)})])})
def client(pack):
    disposable()
    inputs(pack)
    verify(RT)
    require(not CLIENT.exists(),'Refusing to overwrite an existing client')
    CLIENT.mkdir()
    shutil.copytree(RT/'mods',CLIENT/'mods')
    shutil.copytree(pack/'config-defaults',CLIENT/'config')
    for name in ('hooks.csv','mobspots.csv','north.csv'):shutil.copy2(RT/name,CLIENT/name)
    address=local_address()
    with (CLIENT/'servers.dat').open('xb') as f:address.write(f)
    with (CLIENT/'servers.dat').open('rb') as f:
        require(type(address).parse(f)==address,'Private server list mismatch')
    verify(CLIENT)
    require(fingerprints(CLIENT)==fingerprints(RT),'Server and play client mods differ')
    with PLAY_ONLY.open('x',encoding='utf8') as f:json.dump(fingerprints(RT),f,sort_keys=True,indent=2)
    print('Server reserved for play. Test/reset scripts will now refuse this profile.')
if __name__=='__main__':
    guard()
    mode=sys.argv[1]
    pack=(Path(sys.argv[2]) if len(sys.argv)>2 else Path.home()/'Documents/FW-Return/pairFinal-check').resolve()
    if mode=='init':init(pack)
    elif mode=='inputs':inputs(pack)
    elif mode=='client':client(pack)
    elif mode=='verify':
        require(PLAY_ONLY.is_file(),'Run stage.py client after preparing a playable world')
        verify(RT)
        verify(CLIENT)
    else:raise SystemExit('stage.py init|inputs|client|verify [path to W11 pack]')
