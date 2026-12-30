"""Solo client verification on an isolated copy of Demo_World. Never launches lab itself."""
from run import *
def prepare(work,job,width,height,game=True):
    args=(lab/'client/demo.args').read_text('utf-8-sig').split('"--demo"')[0]
    assert '--launchTarget' in args and 'accessToken' not in args and '--gameDir' not in args
    o=(lab/'client/options.txt').read_text('utf-8-sig')
    conf=dict(renderDistance=5,simulationDistance=5,maxFps=64,biomeBlendRadius=0,guiScale=2,fullscreen='false',enableVsync='false',
        gamma='0.79',renderClouds='"false"',soundCategory_master='0.0',soundCategory_music='0.0',soundCategory_record='0.0',
        pauseOnLostFocus='false',onboardAccessibility='false',hideServerAddress='true',fov='-0.29',
        bobView='false',entityShadows='true',particles='0',graphicsMode='1',entityDistanceScaling='1.0',fovEffectScale='0.0')
    o='\n'.join(x for x in o.splitlines() if x.split(':')[0] not in conf and not x.startswith(('lastServer:','soundCategory_')))
    o+='\n'+''.join(f'{k}:{v}\n' for k,v in conf.items())
    (work/'options.txt').write_text(o,'utf8')
    args=args+'\n'+'\n'.join('"'+s+'"'for s in ['--demo','--username','AtlasView','--accessToken','0','--version','neoforge-21.1.268',
             '--gameDir',work.as_posix(),'--assetsDir',(Path(os.environ['APPDATA'])/'.minecraft/assets').as_posix(),'--assetIndex','17',
             '--width',str(width),'--height',str(height)])+'\n'
    (work/'forge.args').write_text(args,'utf8')
    world=work/'saves'/('Legend'+job)
    sample=lab/'client/saves/Demo_World'
    if game:shutil.copytree(sample,world,ignore=shutil.ignore_patterns('session.lock','*.old'))
    os.environ['ALSOFT_DRIVERS']='null'
    return world
def start(job,version='live'):
    local,folder=prep(job,'client','lens',live=version=='live')
    prepare(local,job,1456,900)
    log=folder/'console.txt'
    with log.open('wb')as fp:
        args=['java',*options(),'-Dlegend.test=screen','-Dlegend.dir='+str(folder),'-Dlegend.job='+job,'@forge.args']
        proc=subprocess.Popen(args,cwd=local,stdout=fp,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (folder/'pid').write_text(str(proc.pid))
        try:proc.wait(310)
        except subprocess.TimeoutExpired:proc.kill();proc.wait();raise
        finally:
            trace=log.read_text('utf8','replace')
            print('Exit',proc.returncode)
            print('\n'.join(l[:240]for l in trace.splitlines() if re.search('LEGEND |Exception: |Error: |W11 clear|BLUE TRACE E2',l))[-1520:])
        assert proc.returncode==0 and 'LEGEND DONE'in trace and 'LEGEND PASS actual atlas on client'in trace
        assert (folder/'screenshots/unlocked.png').is_file()
if __name__=='__main__':start(*sys.argv[1:])
