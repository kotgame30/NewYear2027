"""Offline built-in demo. Does not read account data or write to launcher profiles."""
from pathlib import Path
import json,shutil,os,sys,subprocess as sp,time
from build import RT,LIB,OUT,ORIG,sha
ROOT=RT.parent
GAME=ROOT/'gallery'
MC=LIB.parent
def version(k):return json.loads((MC/'versions'/k/(k+'.json')).read_bytes())
def args(tag):
    nf=version('neoforge-21.1.268');mc=version('1.21.1')
    cp=[];seen=set()
    for v in (nf,mc):
        for a in v['libraries']:
            if any(r.get('os',{}).get('name','windows')!='windows' and r['action']=='allow' for r in a.get('rules',[])):continue
            p=a['downloads']['artifact']['path']
            if 'natives-' in p and ('natives-windows' not in p or 'arm64' in p or 'x86' in p):continue
            pair=a['name'].split(':');key=tuple(pair[:2]+pair[3:])
            if key in seen:continue
            seen.add(key)
            if (LIB/p).is_file():cp.append(str(LIB/p))
    jvm=[a.replace('\x24{library_directory}',str(LIB)).replace('\x24{classpath_separator}',os.pathsep).replace('\x24{version_name}',nf['id']) for a in nf['arguments']['jvm']]
    return ['java','-Dmagpie.gallery='+tag,'-Dfrost.magpie=true','-Dfrost.snowTheatre=true','-Dfrost.expand5500=true','-Dfrost.fjord=true',
            '-Xms512m','-Xmx4G','-XX:ActiveProcessorCount=5','-Dfile.encoding=UTF-8',*jvm,'-cp',os.pathsep.join(cp),nf['mainClass'],*nf['arguments']['game'],
            '--demo','--username','StageDemo','--accessToken','0','--version',nf['id'],'--gameDir',str(GAME),'--assetsDir',str(MC/'assets'),
            '--assetIndex',mc['assetIndex']['id'],'--width','1280','--height','720']
def prepare(tag):
    GAME.mkdir(exist_ok=True)
    (GAME/'gallery.qa').touch()
    before=tag.startswith('before')
    world=GAME/'saves'/('Demo_World' if before else 'Grove_World')
    fixture=Path.home()/'Documents/FW-Return/pairFinal-check/runtime-return/Frost1211' if before else ROOT/'fixture/Frost1211'
    if tag.startswith('take'):fixture=ROOT/'rehearsal/Frost1211'
    from reset import restore
    restore(fixture,world)
    if 'rooms' in tag:
        from views import write
        write(GAME/'seats.txt')
    if tag.startswith('journey'):
        from route import plan
        file=GAME/'journey.txt'
        plan(file,'span' in tag,loft='loft' in tag)
        approach=['walk 0 %d %d'%(71 if d>16 else 72 if d==16 else 68+max(0,(d-7)//2),-d) for d in range(20,0,-1)]
        file.write_text('\n'.join(approach)+'\n'+file.read_text())
    for f in ('hooks.csv','mobspots.csv','north.csv'):shutil.copy2(RT/f,GAME/f)
    (GAME/'mods').mkdir(exist_ok=True)
    for f in (RT/'mods').glob('*.jar'):
        if f.name not in ('FrostTheatre.jar','MagpieQA.jar'):shutil.copy2(f,GAME/'mods')
    for name in ('FrostTheatre.jar','FrostTrials.jar','FrostNorthernAtlas.jar'):
        shutil.copy2((ORIG.parent if before else OUT)/name,GAME/'mods')
    shutil.copy2(OUT/'client.jar',GAME/'mods/MagpieQA.jar')
    (GAME/'end.capture').unlink(missing_ok=True)
    (GAME/'options.txt').write_text(f'guiScale:{2 if tag.startswith(('take','cartograph','studio','journey')) else 3}\ntutorialStep:none\nonboardAccessibility:false\nversion:3955\nrenderDistance:10\nsimulationDistance:5\nmaxFps:{96 if 'meter' in tag else 30 if tag.startswith('journey') else 48}\nenableVsync:false\nbiomeBlendRadius:1\nentityShadows:true\nfov:0.1\ngamma:0.51\npauseOnLostFocus:false\nsoundCategory_master:0.0\nlang:ru_ru\n')
if __name__=='__main__':
    tag=sys.argv[1]
    assert tag.isalnum()
    assert not (ROOT/(tag+'.log')).exists() and not (GAME/'shots'/tag).exists(),'Use an unused tag'
    prepare(tag)
    files=['FrostTheatre.jar','FrostTrials.jar','FrostNorthernAtlas.jar','MagpieQA.jar']
    profile={n:sha(GAME/'mods'/n) for n in files}
    profile['lanterns']=not tag.startswith('dim')
    profile['options']=(GAME/'options.txt').read_text('utf8').splitlines()
    (ROOT/(tag+'.profile.json')).write_text(json.dumps(profile,indent=2)+'\n','ascii')
    from slot import gate,cooperate,benchmark,Busy
    launch=args(tag)
    if tag.startswith('dim'):launch.insert(1,'-Dfrost.theatre.lanterns=false')
    if tag.startswith(('film','take','journey')):
        encoder=Path(os.environ.get('MAGPIE_ENCODER','ffmpeg.exe')).resolve(strict=True)
        launch.insert(1,'-Dmagpie.encoder='+str(encoder))
    log=ROOT/(tag+'.log')
    for attempt in range(1,5):
        gate()
        meter=None
        try:
            with log.open('xb') as f:
                p=sp.Popen(launch,cwd=GAME,stdout=f,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
                print('Gallery',tag,p.pid,flush=True)
                try:
                    time.sleep(2.4)
                    cooperate(p,GAME,tag)
                    meter=benchmark(p,tag) if 'meter' in tag else None
                    p.wait(timeout=2700 if tag.startswith('journey') else 490 if tag.startswith(('take','cartograph','studio')) else 360)
                except sp.TimeoutExpired:
                    (GAME/'end.capture').touch()
                    p.wait(timeout=60)
                if meter is not None and meter.wait(timeout=15)!=0:raise SystemExit('Missing measurement context')
                print('exit',p.returncode)
        except Busy:
            # Race at startup. Own demo stopped at the title screen, before any world opened.
            assert p.poll() is not None and not (GAME/'shots'/tag).exists()
            alt=ROOT/(tag+f'.yield{attempt}.log')
            assert log.resolve()==log and alt.resolve()==alt and log.parent==alt.parent==RT.parent and not alt.exists()
            log.rename(alt)
            (GAME/'end.capture').unlink(missing_ok=True)
            print('Waiting for next quiet interval',tag,flush=True)
            continue
        if p.returncode or b'GALLERY DONE' not in log.read_bytes():raise SystemExit('Gallery incomplete '+tag)
        break
    else:raise SystemExit('Shared GPU busy for all attempts '+tag)
