"""Start a local instrumented Minecraft client on an isolated copy of Snowrange03."""
from trial import *
def start(job,mode='hands',slot='north',width=1366,height=768):
    assert re.fullmatch('[a-z0-9_-]+',mode)
    work=place('client',slot);report=result(job)
    tests=sorted((src/'client-test').rglob('*.java'))
    cinema=mode in ('reel','film','takes')
    if mode=='fitgun':tests+=sorted((src/'probe').glob('*.java'))
    if cinema:
        assert season
        tests+=[prev/'client-test/FrameWriter.java',src/'film/FrostReel.java',*training()]
    prepare(work,report,'post-client-'+mode if os.environ.get('WINTER_FROM_PACK') else mode,tests)
    arg=lab/'client/demo.args'
    args=arg.read_text('utf-8-sig').split('"--demo"')[0]
    if mode!='hearth':args=args.replace('-Dfrost.expand5500=true','-Dfrost.expand5500=false')
    assert '--launchTarget' in args and 'accessToken' not in args and '--gameDir' not in args
    o=(lab/'client/options.txt').read_text('utf-8-sig')
    conf=dict(renderDistance=5,simulationDistance=5,maxFps=92,biomeBlendRadius=0,guiScale=3,fullscreen='false',enableVsync='false',
        gamma='0.7',renderClouds='"false"',soundCategory_master='0.0',soundCategory_music='0.0',soundCategory_record='0.0',
        pauseOnLostFocus='false',onboardAccessibility='false',hideServerAddress='true')
    if mode=='hearth':conf.update(fov='0.0',bobView='false',renderDistance=5)
    if cinema:conf.update(fov='0.0',bobView='false',entityShadows='true',maxFps=65,guiScale=3,renderDistance=6)
    if mode=='reel':
        conf.update(soundCategory_master='0.65',soundCategory_weather='0',soundCategory_ambient='0',soundCategory_hostile='0.16',soundCategory_player='1',soundCategory_block='0.39')
    o='\n'.join(x for x in o.splitlines() if x.split(':')[0] not in conf and not x.startswith(('lastServer:','soundCategory_')))
    o+='\n'+''.join(f'{k}:{v}\n' for k,v in conf.items())
    (work/'options.txt').write_text(o,'utf8')
    args=args+'\n'+'\n'.join('"'+s+'"' for s in ['--demo','--username','AtlasView','--accessToken','0','--version','neoforge-21.1.268',
             '--gameDir',work.as_posix(),'--assetsDir',(Path(os.environ['APPDATA'])/'.minecraft/assets').as_posix(),'--assetIndex','17',
             '--width',str(width),'--height',str(height)])+'\n'
    (work/'forge.args').write_text(args,'utf8')
    world=work/'saves'/('Rime'+job)
    sample=root/'RelicLab/r11/work/client/saves/Snowrange03'
    if mode=='hearth':
        label=os.environ['HEARTH_SAMPLE']
        assert re.fullmatch('[A-Za-z0-9]+',label)
        sample=Path(os.environ['TEMP'])/'WinterHearth30'/label
        shutil.copyfile(sample/'hearth.txt',report/'hearth.txt')

    shutil.copytree(sample,world,ignore=shutil.ignore_patterns('session.lock','*.old'))
    os.environ['ALSOFT_DRIVERS']='null'
    if mode=='reel':
        os.environ['ALSOFT_DRIVERS']='wave'
        (work/'audio.conf').write_text('[general]\nchannels=stereo\nfrequency=48000\nsample-type=int16\nperiod_size=512\n[wave]\nfile='+(report/'game.wav').as_posix()+'\n','utf8')
        os.environ['ALSOFT_CONF']=str(work/'audio.conf')
    log=report/'console.txt'
    with log.open('wb')as fp:
        args=['java',*options(),'-Dwf.pick='+os.environ.get('WINTER_SHOTS',''),'-Dfw.capture='+(str(report)if mode=='reel'else ''),'-Dfw.ffmpeg='+str(root/'Witch-R3/ffmpeg.exe'),'-Dwf.test='+mode,'-Dwf.path='+str(report),'-Dwf.job='+job,'-Dwf.ffmpeg='+str(root/'Witch-R3/ffmpeg.exe'),'@forge.args']
        proc=subprocess.Popen(args,cwd=work,stdout=fp,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (report/'pid').write_text(str(proc.pid))
        try:proc.wait(920)
        except subprocess.TimeoutExpired:proc.kill();proc.wait();raise
        finally:print('Exit',proc.returncode)
    lines=log.read_text('utf8','replace').splitlines()
    issues=[x for x in lines if any(k in x for k in ('/ERROR','FATAL','FAIL ','Caused by:','Exception:','RIME DONE'))]
    print('\n'.join(issues[-14:])[-2260:])
    assert not any('/ERROR]' in row and 'frosteye.mixins.json:' in row for row in lines),'Client mixin error'
    assert not proc.returncode and any('RIME DONE' in x for x in lines)
    print(job,mode,'clean stop',len(list((report/'screenshots').glob('*.png'))),'screens')
if __name__=='__main__':start(*sys.argv[1:])
