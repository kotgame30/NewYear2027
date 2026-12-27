from common import *
def itinerary(mode,version='after'):
    if mode=='mortal':return itinerary('recover',version)
    usual=(HERE/'route.csv').read_text('utf8').splitlines()
    if mode=='ridge':
        ridge=[(3870,118,-46),(3883,115,-57),(3892,112,-72),(3903,117,-85),
               (3911,123,-101),(3928,120,-108),(3941,129,-119),(3958,130,-126),
               (3966,136,-142),(3960,144,-160),(3953,146,-177)]
        return [usual[0],*(f'ridge{i},{x},{y},{z}' for i,(x,y,z) in enumerate(ridge)),usual[10]]
    if mode=='tour':
        # Revisit the now-open B7 and D8 passages on foot, carry the
        # handle straight to the upper drive and cross D5 against the wind.
        byname={row.split(',')[0]:row for row in usual}
        names=('Trail A1 A2 A3 A5 A6 B1 B3 B4 roof B2 B7 cellar A3b A2b A6b B1b B2b B5 handle B8 '
               'C1 C3 wheel C5 west crank east sluice C7 '
               'D1 D2 D4 eastRim D6 D5 D3 D1b lookout echo1 echo2 echo3 echo4 D3b D5b D6b '
               'D7 left1 left2 right1 weight D8 short tunnel D1c tunnelBack D8b threshold E1 E2 E3 westStair gallery sill runout reachD1 D1exit').split()
        byname.update(roof='roof,3965,153,-167',eastRim='eastRim,4085,90,-228',
                      tunnel='tunnel,4052,72,-139',tunnelBack='tunnelBack,4052,72,-139')
        for n in names:
            if n not in byname:
                assert n[-1] in 'bc'
                byname[n]=','.join([n,*byname[n[:-1]].split(',')[1:4]])
        return [byname[n] for n in names]
    if mode in ('halt','reenter','recover'):
        byname={row.split(',')[0]:row for row in usual}
        byname.update(eastRim='eastRim,4085,90,-228',passage='passage,4052,72,-139',
                      bend='bend,4012,72,-139',out='out,4077,72,-84')
        names=('Trail A1 A2 A3 A5 A6 B1 B2 B5 handle B8 C1 C3 wheel C5 west crank east sluice C7 '
               'D1 lookout echo1 echo2 echo3 echo4 D2 D4 eastRim D6 D7 left1 left2 right1 weight '
               'D8 short threshold E1 E2 E3 westStair gallery sill runout reachD1 D1exit').split()
        if mode=='recover':
            names='E3 westStair gallery sill runout reachD1 D1exit bend passage D8 threshold E1 E2 out'.split()
        return [byname[n] for n in names]
    if version=='before':
        return [s for s in usual if s.split(',')[0] not in ('lookout','echo1','echo2','echo3','echo4','cable','westStair','gallery','sill','runout','reachD1','D1exit')]
    return usual
def command(mode):
    def version(k):return json.loads((MC/'versions'/k/(k+'.json')).read_bytes())
    nf=version('neoforge-'+NF);mc=version('1.21.1')
    paths=[];seen=set()
    for v in (nf,mc):
        for a in v['libraries']:
            if 'rules' in a and any(b.get('os',{}).get('name','windows')!='windows' and b['action']=='allow' for b in a['rules']):continue
            path=a['downloads']['artifact']['path']
            if 'natives-' in path and ('natives-windows' not in path or 'arm64' in path or 'x86' in path):continue
            pair=a['name'].split(':');key=tuple(pair[:2]+pair[3:])
            if key in seen:continue
            seen.add(key)
            if (LIB/path).is_file():paths.append(str(LIB/path))
    flags=[a.replace('$'+'{library_directory}',str(LIB)).replace('$'+'{classpath_separator}',';').replace('$'+'{version_name}',nf['id']) for a in nf['arguments']['jvm']]
    video=[]
    if mode=='film' or os.environ.get('LYNX_VIDEO')=='1':
        from imageio_ffmpeg import get_ffmpeg_exe
        video=['-Dlynx.ffmpeg='+get_ffmpeg_exe()]
    if mode=='shots' and os.environ.get('LYNX_LENSES')=='1':video.append('-Dlynx.lenses=true')
    if mode=='film' and os.environ.get('LYNX_DARK_GLASS')=='1':video.append('-Dfwnorth.noBloom=true')
    return ['java',*jvm,'-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8',*video,'-Dlynx.qa='+mode,'-Dtrace.capture=true','-Dfwnorth.trace=true','-Dfrostlynx.trace=true',*flags,'-cp',';'.join(paths),nf['mainClass'],*nf['arguments']['game'],'--demo','--username','LynxSurvey','--accessToken','0','--version',nf['id'],'--gameDir',str(GAME),'--assetsDir',str(MC/'assets'),'--assetIndex',mc['assetIndex']['id'],'--width','1280','--height','720']
def run(version,mode,tag):
    assert tag.replace('-','').isalnum() and version in ('before','after')
    assert mode in ('walk','resume','cast','shots','film','stress','exposure','tour','ridge','halt','reenter','recover','mortal')
    assert not (RUN/tag).exists() and not (RUN/(tag+'.log')).exists()
    keep=mode in ('resume','reenter','recover')
    if keep:
        assert (GAME/'progress.txt').exists()
        if mode!='resume':
            prior=(GAME/'route.csv').read_text('utf8').splitlines()
            assert prior==itinerary('halt')
            current=int((GAME/'progress.txt').read_text('utf8'))
            assert prior[current].split(',')[0]==('echo3'if mode=='reenter'else 'E2')
    else:(GAME/'progress.txt').unlink(missing_ok=True)
    prepare(GAME,version)
    qa(GAME,'client')
    if mode=='mortal':
        assert version=='after'
        replica=GAME/'saves/LynxPass'
        assert (replica/'.lys-owned').is_file() and (replica/'level.dat').is_file()
    elif not keep:copy_world(GAME/'saves/Demo_World')
    (GAME/'shots.csv').write_text(''.join((HERE/f).read_text('utf8').strip()+'\n' for f in ('shots.csv','study.csv')),'utf8')
    if mode=='shots' and os.environ.get('LYNX_LENSES')=='1':
        assert version=='after'
        shots=GAME/'shots.csv'
        rows={line.split(',')[0]:line for line in shots.read_text('utf8').splitlines()}
        rows['Rail']=(HERE/'relay-light.csv').read_text('ascii').strip()
        seq='A1b A4b B3b C5b A3a B2b D7a Rail E2b'.split()
        pairs=(HERE/'lens-notes.csv').read_text('ascii').strip()+'\n'
        shots.write_text(''.join(rows[k]+'\n'for k in seq)+pairs+rows['E2b'].replace('E2b,','Extinguished,')+'\n'
                         +rows['A1b'].replace('A1b,','Occluded,')+'\n','utf8')
    elif mode in ('stress','exposure'):
        with (GAME/'shots.csv').open('a',encoding='utf8') as shots:
            shots.write((HERE/'relay-light.csv').read_text('ascii').strip()+'\n')
    elif mode=='shots' and os.environ.get('LYNX_VIEWS'):
        seq=os.environ['LYNX_VIEWS'].split(',')
        shots=GAME/'shots.csv'
        rows={line.split(',')[0]:line for line in shots.read_text('utf8').splitlines()}
        shots.write_text(''.join(rows[k]+'\n'for k in seq),'utf8')
    if mode=='film':
        if os.environ.get('LYNX_DARK_GLASS')=='1':
            names={v.split(';')[0].removeprefix('view-')for v in (HERE/'lamp-cuts.csv').read_text('utf8').splitlines()}
            flights=[v for v in (HERE/'film.csv').read_text('utf8').splitlines() if v.split(',')[0]in names]
            assert len(flights)==len(names)==6 and version=='after'
            (GAME/'film.csv').write_text('\n'.join(flights)+'\n','utf8')
        else:shutil.copy2(HERE/'film.csv',GAME)
    route=itinerary(mode,version)
    (GAME/'route.csv').write_text('\n'.join(route)+'\n','utf8')
    if mode in ('recover','mortal'):(GAME/'resume.txt').write_text('0','utf8')
    elif keep:shutil.copy2(GAME/'progress.txt',GAME/'resume.txt')
    else:(GAME/'resume.txt').unlink(missing_ok=True)
    (GAME/'options.txt').write_text('guiScale:2\ntutorialStep:none\nonboardAccessibility:false\nversion:3955\nrenderDistance:8\nsimulationDistance:5\nmaxFps:' + ('90' if mode in ('stress','exposure') else '45') + '\nenableVsync:false\nbiomeBlendRadius:1\nentityShadows:true\nfov:0.1\ngamma:0.51\npauseOnLostFocus:false\nsoundCategory_master:0.0\nlang:ru_ru\nresourcePacks:["vanilla","file/BlueWatch-Pixel.zip"]\n','utf8')
    shots=GAME/'shots'
    if shots.exists():assert not list(shots.iterdir())
    shots.mkdir(exist_ok=True)
    (GAME/'end.capture').unlink(missing_ok=True)
    log=RUN/(tag+'.log')
    assert not (RUN/tag).exists()
    # The other dungeons share this GPU. Never start beside another
    # renderer. Observe process exit rather than missing quiet gaps during
    # an arbitrary polling delay, then recheck memory, load and client list.
    import psutil
    limit=time.monotonic()+3*3600
    report=0.
    while time.monotonic()<limit:
        visible=list(running())
        if visible:
            if time.monotonic()>=report:
                print('Deferred, other client/renderer count:',len(visible),flush=True)
                report=time.monotonic()+45
            try:psutil.Process(visible[0]).wait(timeout=4)
            except (psutil.TimeoutExpired,psutil.NoSuchProcess):pass
            except psutil.AccessDenied:time.sleep(2)
            continue
        if not available(verbose=False):
            time.sleep(2)
            continue
        time.sleep(.85+os.getpid()%17/32)
        if available(verbose=False):break
    else:raise RuntimeError('GPU busy, defer')
    shutil.copyfile(GAME/'route.csv',shots/'itinerary.csv')
    if mode=='film':shutil.copyfile(GAME/'film.csv',shots/'flight.csv')
    planned=BASE/'mods' if version=='before' else RUN/'stage'
    modules=['BlueTrace.jar','FrostNorth.jar','FrostLynxLab.jar','FrostLynx.jar']
    def stamps(root):
        return ''.join(hashlib.sha256((root/name).read_bytes()).hexdigest()+'  '+name+'\n'for name in modules)
    current=stamps(GAME/'mods')
    assert current==stamps(planned)
    (shots/'client.sha256').write_bytes(current.encode())
    with log.open('wb') as out:
        p=sp.Popen(command(mode),cwd=GAME,stdout=out,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        print('LYS demo',tag,p.pid,flush=True)
        if mode in ('stress','exposure'):
            (shots/'render.json').write_text(json.dumps(dict(edition=version,cap=90,paired=mode=='exposure')),'utf8')
        try:
            if mode in ('stress','exposure','walk','tour'):
                stationary=mode in ('stress','exposure')
                budget=1200 if stationary else 5400
                # Record possible competition without recording another
                # instance's paths, identity or arguments in the test report.
                started=time.monotonic()
                series=[]
                while p.poll()is None and time.monotonic()-started<budget:
                    series.append((round(time.monotonic()-started,2),sum(1 for pid in running()if pid!=p.pid)))
                    try:p.wait(timeout=4)
                    except sp.TimeoutExpired:pass
                if p.poll()is None:raise sp.TimeoutExpired([mode],budget)
                data=dict(edition=version,cap=90 if stationary else 45,paired=mode=='exposure',
                          other_client_or_renderer_samples=series,overlap=sum(int(n>0)for _,n in series))
                (shots/'render.json').write_text(json.dumps(data,indent=2)+'\n','ascii')
                print('Other client or renderer present in',data['overlap'],'of',len(series),'four-second samples')
            else:p.wait(timeout=450 if mode=='shots' else 5400)
        except sp.TimeoutExpired:
            (GAME/'end.capture').touch();p.wait(timeout=90)
    shots.rename(RUN/tag)
    assert p.returncode==0 and b'LYS DONE' in log.read_bytes(),log
if __name__=='__main__':run(*sys.argv[1:])
