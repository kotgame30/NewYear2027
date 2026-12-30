"""Client-side rendering QA in a disposable local Minecraft profile."""
from qa import *
def prepare(work,job,width,height,film=False,game=True):
    args=(lab/'client/demo.args').read_text('utf-8-sig').split('"--demo"')[0]
    if os.environ.get('WAND_FULL')!='1':args=args.replace('-Dfrost.expand5500=true','-Dfrost.expand5500=false')
    assert '--launchTarget' in args and 'accessToken' not in args and '--gameDir' not in args
    o=(lab/'client/options.txt').read_text('utf-8-sig')
    conf=dict(renderDistance=5,simulationDistance=5,maxFps=64,biomeBlendRadius=0,guiScale=2,fullscreen='false',enableVsync='false',
        gamma='0.79',renderClouds='"false"',soundCategory_master='0.0',soundCategory_music='0.0',soundCategory_record='0.0',
        pauseOnLostFocus='false',onboardAccessibility='false',hideServerAddress='true',fov='-0.60',
        bobView='false',entityShadows='true',particles='0',graphicsMode='1',entityDistanceScaling='1.0',fovEffectScale='0.0')
    if job.startswith('PolarTrail'):
        conf.update(fov='0.0')
    if film:
        conf.update(soundCategory_master='0.79',soundCategory_weather='0',soundCategory_ambient='0',soundCategory_hostile='0.86',soundCategory_player='0',soundCategory_block='0.11',soundCategory_neutral='0',soundCategory_voice='0',soundCategory_ui='0')
    o='\n'.join(x for x in o.splitlines() if x.split(':')[0] not in conf and not x.startswith(('lastServer:','soundCategory_')))
    o+='\n'+''.join(f'{k}:{v}\n' for k,v in conf.items())
    (work/'options.txt').write_text(o,'utf8')
    args=args+'\n'+'\n'.join('"'+s+'"'for s in ['--demo','--username','AtlasView','--accessToken','0','--version','neoforge-21.1.268',
             '--gameDir',work.as_posix(),'--assetsDir',(Path(os.environ['APPDATA'])/'.minecraft/assets').as_posix(),'--assetIndex','17',
             '--width',str(width),'--height',str(height)])+'\n'
    (work/'forge.args').write_text(args,'utf8')
    world=work/'saves'/('Wander'+job)
    sample=root/'RelicLab/r11/work/client/saves/Snowrange03'
    if os.environ.get('WAND_FULL')=='1':sample=lab/'client/saves/Demo_World'
    if game:shutil.copytree(sample,world,ignore=shutil.ignore_patterns('session.lock','*.old'))
    os.environ['ALSOFT_DRIVERS']='null'
    return world
def start(job,version='look',pick='12345678',mode='photo',width=1232,height=832):
    assert re.fullmatch('[1-8]+',pick)
    work=place('client','portrait');folder=report(job)
    assert mode in ('photo','screen','film','field')
    tests=sorted((here/('studio' if mode=='photo' else 'cinema')).glob('*.java'))
    if mode=='field':
        tests=[here/'field/Wild.java']
    elif mode!='photo':
        writer=(src.parent/'long-night-r11/client-test/FrameWriter.java').read_text('utf8')
        dest=folder/'FrameWriter.java'
        dest.write_text(writer.replace('package fw.aware;','package fw.wander;').replace('frame%35==0?sound.length():0','sound.length()'),'utf8')
        tests.append(dest)
    stage_mod(work,folder,version,tests)
    prepare(work,job,width,height,mode=='film')
    if mode=='film':
        os.environ['ALSOFT_DRIVERS']='wave'
        (work/'audio.conf').write_text('[general]\nchannels=stereo\nfrequency=48000\nsample-type=int16\nperiod_size=512\n[wave]\nfile='+(folder/'game.wav').as_posix()+'\n','utf8')
        os.environ['ALSOFT_CONF']=str(work/'audio.conf')
    log=folder/'console.txt'
    with log.open('wb')as fp:
        args=['java',*options(),'-Dwander.pick='+pick,'-Dwander.test='+mode,'-Dwander.dir='+str(folder),'-Dwander.job='+job,
               '-Dfw.capture='+(str(folder) if mode=='film' else ''),'-Dfw.ffmpeg='+str(root/'Witch-R3/ffmpeg.exe'),'@forge.args']
        proc=subprocess.Popen(args,cwd=work,stdout=fp,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (folder/'pid').write_text(str(proc.pid))
        try:proc.wait(780)
        except subprocess.TimeoutExpired:proc.kill();proc.wait();raise
        finally:print('Exit',proc.returncode)
    lines=log.read_text('utf8','replace').splitlines()
    issues=[x for x in lines if any(k in x for k in ('/ERROR','FATAL','FAIL ','Caused by:','Exception:','WANDER DONE'))]
    print('\n'.join(issues[-11:])[-1450:])
    assert not any('/ERROR]' in row and 'frostwanderers' in row for row in lines)
    assert not proc.returncode and any('WANDER DONE' in x for x in lines)
    print(job,mode,'clean stop',len(list((folder/'screenshots').glob('*.png'))),'screens')
if __name__=='__main__':start(*sys.argv[1:])
