from pathlib import Path as P
import os,json,shutil,subprocess as sp,sys,zipfile,hashlib,time,socket
HERE=P(__file__).resolve().parent
ROOT=HERE.parents[2]
RUN=ROOT/'runs'
FW=P(os.environ.get('W11',P.home()/'Documents/FW-Return'))
BASE=FW/'pairFinal-check/runtime-return'
MC=P(os.environ['APPDATA'])/'.minecraft';LIB=MC/'libraries'
GAME=RUN/'demo'
SERVER=RUN/'server'
NF='21.1.268'
def cp(root=BASE):
    nf=LIB/'net/neoforged/neoforge'/NF
    j=[nf/f'neoforge-{NF}-client.jar',nf/f'neoforge-{NF}-universal.jar',LIB/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    j.extend(x for x in sorted((root/'libraries').rglob('*.jar')) if not any(k in x.as_posix() for k in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
    j.extend(sorted((root/'mods').glob('*.jar')))
    j.extend(p for p in (LIB/'org/lwjgl').rglob('*.jar') if 'natives' not in p.name)
    assert all(p.is_file() for p in j)
    return j
def compile_java(src,out,files=None,classpath=None):
    out.mkdir(exist_ok=True,parents=True)
    arg=out/'args.txt'
    arg.write_text('-cp "'+os.pathsep.join(p.as_posix() for p in (classpath or cp()))+'"','utf8')
    sp.run(['javac','-J-XX:ActiveProcessorCount=4','--release','21','-encoding','UTF-8','-proc:none','@'+str(arg),'-d',out,*(files or sorted(src.rglob('*.java')))],check=True)
    arg.unlink()
def repack(src,out,resources=None):
    with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED) as z:
        for folder in ([src,resources] if resources else [src]):
            for f in sorted(folder.rglob('*')):
                if f.is_file():z.writestr(zipfile.ZipInfo(f.relative_to(folder).as_posix(),(2026,12,26,0,0,0)),f.read_bytes(),zipfile.ZIP_DEFLATED)
def cleanup(folder):
    assert folder.resolve().is_relative_to(RUN.resolve()) and not folder.is_symlink() and (folder/'.lys-owned').exists()
    shutil.rmtree(folder)
def init(folder):
    folder.mkdir(exist_ok=False,parents=True)
    (folder/'.lys-owned').touch()
def qa(dest,mode):
    out=RUN/('probe-'+mode)
    if out.exists():cleanup(out)
    init(out)
    units=sorted((HERE/mode).rglob('*.java'))
    if mode=='convoy':units.extend(HERE/'client'/f for f in ('Walk.java','IceRoute.java'))
    compile_java(HERE,out,units)
    (out/'.lys-owned').unlink()
    repack(out,dest/'mods/LynxSurvey.jar',HERE/'resources')
    (out/'.lys-owned').touch()
def copy_world(dest):
    if dest.exists():cleanup(dest)
    src=BASE/'Frost1211'
    assert not list((src/'playerdata').glob('*.dat')) and (src/'fjord.campaign').exists()
    init(dest)
    shutil.copytree(src,dest,ignore=shutil.ignore_patterns('playerdata','advancements','session.lock','stats'),dirs_exist_ok=True)
def prepare(dest,version,stage=None):
    if stage is None:stage=RUN/'stage'
    units=('FrostLynxLab.jar','BlueTrace.jar','FrostLynx.jar','FrostNorth.jar')
    if version=='after':assert stage.resolve().is_relative_to(RUN.resolve()) and (stage/'SHA256SUMS.txt').is_file()
    assert dest in (GAME,SERVER)
    if not dest.exists():init(dest)
    assert (dest/'.lys-owned').exists()
    for name in ['config','defaultconfigs']:
        if not (dest/name).exists():shutil.copytree(BASE/name,dest/name)
    if dest==SERVER:
        if not (dest/'libraries').exists():shutil.copytree(BASE/'libraries',dest/'libraries')
        import re
        for n in ('eula.txt','frost-1211.marker'):shutil.copy2(BASE/n,dest)
        s=(BASE/'server.properties').read_text('utf-8-sig')
        assert {'server-ip=127.0.0.1','online-mode=true','enforce-secure-profile=true','enable-rcon=false','enable-query=false','level-name=Frost1211'}<=set(s.splitlines())
        (dest/'server.properties').write_text(re.sub(r'(?m)^server-port=\d+$','server-port=59311',s),'utf8')
    else:
        with zipfile.ZipFile(next((FW/'pairFinal').glob('*.mrpack'))) as z:
            p='resourcepacks/BlueWatch-Pixel.zip'
            (dest/'resourcepacks').mkdir(exist_ok=True)
            (dest/p).write_bytes(z.read('overrides/'+p))
    (dest/'mods').mkdir(exist_ok=True)
    for f in [*(BASE/'mods').glob('*.jar'),*BASE.glob('*.csv')]:
        target=dest/f.relative_to(BASE)
        override=stage/f.name
        source=override if version=='after' and f.name in units else f
        shutil.copy2(source,target)
    if version=='after':
        rows=(stage/'SHA256SUMS.txt').read_text('ascii').splitlines()
        assert len(rows)==len(units) and {r.split('  ')[1]for r in rows}==set(units)
        for line in rows:
            h,n=line.split('  ')
            assert hashlib.sha256((dest/'mods'/n).read_bytes()).hexdigest()==h,n
    assert len([p for p in (dest/'mods').glob('*.jar') if p.name!='LynxSurvey.jar'])==24
def running():
    import psutil
    for p in psutil.process_iter(['pid','name','cmdline']):
        if (p.info['name'] or '').lower() in ('java.exe','javaw.exe','blender.exe'):
            args=p.info['cmdline'] or []
            if any('neoforgeclient' in s.lower() or 'minecraft.client' in s.lower() or '--gameDir' in s for s in args) or p.info['name']=='blender.exe':
                yield p.pid
def available(verbose=True):
    import psutil
    if psutil.virtual_memory().available<12*1024**3:return False
    gpu=sp.check_output(['nvidia-smi','--query-gpu=utilization.gpu,memory.free','--format=csv,noheader,nounits']).decode().strip()
    a,b=map(int,gpu.split(','))
    active=list(running())
    if verbose:print('GPU',gpu,'other clients/renderers',active,flush=True)
    return a<60 and b>4100 and not active
jvm=['-Dfrost.lodge=false','-Dfrost.magpie=true','-Dfrost.snowTheatre=true','-Dfrost.fjord=true','-Dfrost.expand5500=true','-Dfrost.greenMerchant=true','-Dfrost.banya=true','-Dfrost.crowTower=true','-Dfrost.walrus=true','-Dfrost.beaver=true','-Xms768m','-Xmx5g','-XX:ActiveProcessorCount=5','-Dfile.encoding=UTF-8']
if __name__=='__main__':print(BASE,ROOT,available())
