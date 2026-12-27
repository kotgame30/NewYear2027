"""Local handoff, no publication. Only our module, the three private lab builds and
the explicitly selected reports. No platform, third-party jar, account, world or full log.
"""
from pathlib import Path
import argparse,hashlib,os,json,re,shutil,subprocess,tempfile,zipfile
from build import HERE,BASE,OUT,RT,sha,ORIG
from stage import verify,JARS,CLIENT,PLAY_ONLY
from report import DEST,LAB
ROOT=HERE.parents[3]
MODULE=BASE.relative_to(ROOT).as_posix()
BASELINE='e683b3e'

def git(*args,cwd=ROOT):
    env=os.environ.copy()
    if cwd!=ROOT:
        assert cwd.resolve().is_relative_to(LAB)
        env['GIT_CEILING_DIRECTORIES']=str(cwd.parent)
        env.pop('GIT_WORK_TREE',None)
        env.pop('GIT_DIR',None)
    return subprocess.check_output(['git',*args],cwd=cwd,env=env).decode('utf8').strip()

def code(dest):
    assert MODULE=='frost/29-magpie'
    latest=git('rev-parse','HEAD')
    parent=git('rev-parse',BASELINE)
    assert git('merge-base',parent,latest)==parent
    assert not git('status','--porcelain','--',MODULE),'Commit the local module before export'
    assert all(line.startswith(MODULE+'/') for line in git('diff','--name-only',parent,latest).splitlines())
    dest.mkdir(exist_ok=True)
    package=dest/'Theatre-source.zip'
    patch=dest/'Theatre.patch'
    git('archive','--format=zip','--output='+str(package),latest,'--',MODULE)
    git('diff','--binary','--full-index','--output='+str(patch),parent,latest,'--',MODULE)
    git('apply','--reverse','--check',str(patch))
    git('apply','--unidiff-zero','--check',str(HERE.parent/'coordinates.patch'))
    with zipfile.ZipFile(package) as z:
        assert z.testzip() is None
        files={p for p in z.namelist() if not p.endswith('/')}
        assert all(p.startswith(MODULE+'/') for p in files)
        assert not any(p.endswith(('.log','.mca','.jar','.dat','.class','.pyc')) for p in files)
        with tempfile.TemporaryDirectory(dir=LAB) as tmp:
            lab=Path(tmp)
            git('archive','--format=zip','--output='+str(lab/'old.zip'),parent,'--',MODULE)
            with zipfile.ZipFile(lab/'old.zip') as old:old.extractall(lab)
            # Without a repository Git interprets full indices as SHA-1 even
            # when the binary patch came from our SHA-256 W11 repository.
            algo=git('rev-parse','--show-object-format')
            assert algo in ('sha1','sha256')
            git('init','--object-format='+algo,'-q',cwd=lab)
            assert Path(git('rev-parse','--show-toplevel',cwd=lab)).resolve()==lab
            git('apply','--check',str(patch),cwd=lab)
            git('apply',str(patch),cwd=lab)
            actual={p.relative_to(lab).as_posix() for p in (lab/MODULE).rglob('*') if p.is_file()}
            assert actual==files,(files-actual,actual-files)
            for name in sorted(files):
                a=z.read(name)
                b=(lab/name).read_bytes()
                if a!=b:
                    assert b'\0' not in a+b and a.replace(b'\r\n',b'\n')==b.replace(b'\r\n',b'\n'),name
    print('Local patch applied to a temporary W11 tree, matched',len(files),'source files',latest)
    return dict(base=parent,head=latest,objectFormat=algo,module=MODULE,sourceFiles=len(files),patch=sha(patch))

def foley(tag):
    assert tag.isalnum()
    data=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
    assert 'GALLERY DONE' in data and 'FOLEY verified 12' in data
    variants=json.loads((BASE/'theatre/resources/assets/frosttheatre/sounds.json').read_text('utf8'))
    seen={}
    for key,count,peak in re.findall(r'^FOLEY (\w+) mono samples=(\d+) peak=(\d+)',data,re.M):
        assert key not in seen and variants[key]['sounds']==['frosttheatre:'+key]
        path=BASE/'theatre/resources/assets/frosttheatre/sounds'/(key+'.ogg')
        assert int(count)>6000 and 4096<int(peak)<32767
        seen[key]=dict(monoSamples=int(count),peak=int(peak),sha256=sha(path))
    assert len(variants)==12 and set(variants)==set(seen)
    return dict(decoder='Minecraft JOrbisAudioStream',sampleRate=32000,channels=1,events=seen)

def assets(dest):
    assert PLAY_ONLY.is_file()
    verify(RT)
    verify(CLIENT)
    dest.mkdir(exist_ok=True)
    assert not set(f.name for f in dest.iterdir())-set(JARS)
    result={}
    for name in JARS:
        source=OUT/name
        shutil.copyfile(source,dest/name)
        assert sha(source)==sha(dest/name)
        result[name]=sha(source)
    return result

def record(p):
    with p.open('rb') as f:
        return {'size':p.stat().st_size,'sha256':hashlib.file_digest(f,'sha256').hexdigest()}

def main(tag,meter,film,crossover):
    assert all(s.isalnum() for s in (tag,meter,film,crossover))
    assert DEST.resolve()==ROOT/'runs/Delivery' and (DEST/'index.html').is_file()
    assert not any(f.is_symlink() or f.resolve()!=f for f in DEST.rglob('*'))
    evidence=DEST/'evidence'
    assert sha(evidence/'initial.json')==sha(HERE.parent/'initial.json')
    assert sha(evidence/'moved.json')==sha(HERE.parent/'moved.json')
    timeline=json.loads((evidence/'timeline.json').read_text('utf8'))
    assert sha(DEST/'Theatre.mp4')==timeline['sha256']
    seats=json.loads((evidence/'seats.json').read_bytes())
    assert len(seats)==69
    rooms,={x['new']['id'] for x in seats.values()}
    assert rooms.isalnum() and 'rooms' in rooms
    cameras=json.loads((evidence/'cameras.json').read_bytes())
    groups={'study_':rooms}
    for prefix,kind in [('box_','regie'),('run_','passage'),('plate_','plates')]:
        sources={x['right']['id'] for key,x in cameras.items() if key.startswith(prefix)}
        if not sources and prefix!='box_':continue
        newer,=sources
        assert newer.isalnum() and newer.startswith(kind)
        groups[prefix]=newer
    for key,pairing in cameras.items():
        newer=next((v for k,v in groups.items() if key.startswith(k)),tag)
        assert pairing['right']['id']==newer
        for side,folder in [('left','old'),('right','new')]:
            assert pairing[side]['sha256']==sha(DEST/folder/(key+'.png'))
    for key,seat in seats.items():
        for side,folder in [('old','old'),('new','new')]:
            assert seat[side]['sha256']==sha(DEST/folder/(key+'.png'))
    walk=json.loads((evidence/'walk.json').read_bytes())
    assert sha(DEST/'Walk.mp4')==walk['sha256']
    assert len(walk['sections'])==72 and walk['id']=='journeyspan01'
    assert walk['source']==sha(LAB/'gallery/shots'/walk['id']/'theatre.mp4')
    assert (evidence/'resumed.json').is_file()
    assert film in timeline['sources'] and len(timeline['sources'])==2
    for probe,sig in timeline['sources'].items():
        assert probe.isalnum() and sha(LAB/'gallery/shots'/probe/'theatre.mp4')==sig
    rebuilt=json.loads((LAB/'verified/rebuild.json').read_bytes())
    assert rebuilt['head']==git('rev-parse','HEAD') and rebuilt['regenerated']
    shutil.copyfile(LAB/'verified/rebuild.json',evidence/'rebuild.json')
    meta=dict(format=1,title='Сорока · Театр под снегом',coordinates=[-429,68,-3308],
        localOnly=True,source=code(DEST/'source'),artifacts=assets(DEST/'build'),baselineArtifacts=JARS)
    assert rebuilt['jars']==meta['artifacts']
    from halos import continuity
    check=continuity(RT/'Frost1211')
    (evidence/'fixtures.json').write_text(json.dumps(check,indent=2)+'\n','ascii')
    pair=LAB/'verified'
    fps=json.loads((pair/(meter+'.json')).read_bytes())
    assert len(fps['samples'])==3 and meter in fps['samples']
    cross=json.loads((pair/(crossover+'.json')).read_bytes())
    assert cross['tag']==crossover and len(cross['shots'])==9
    probes={tag,walk['id'],*timeline['sources'],*groups.values(),crossover,*fps['samples'],'before3'}
    if (evidence/'last-shots.json').exists():
        extra=json.loads((evidence/'last-shots.json').read_bytes())
        assert len(extra)>=4
        for key,picture in extra.items():
            probes.add(picture['id'])
            assert sha(DEST/'final'/(key+'.png'))==picture['sha256']
    archive={'film03':'13b','journeyspan01':'13b','crossmeter01':'14b','studio06':'14c','rooms01':'14c','regie02':'14c'}
    timed='4df980d9b7f3f3754f38ba13dcd5218e1f3b799841ba9e7cf60a080f7ca68caa'
    probes.update(x['left']['id'] for k,x in cameras.items() if any(k.startswith(p) for p in groups))
    meta['sessions']={}
    for probe in sorted(probes):
        assert probe.isalnum()
        file=LAB/(probe+'.profile.json')
        recordHash=sha(LAB/(probe+'.log'))
        if not file.exists():
            assert probe in ('take02','before3','beforemeter02')
            meta['sessions'][probe]=dict(log=recordHash,profile=None,version='W11' if probe.startswith('before') else 'earlier boss take, no binary profile')
            continue
        profile=json.loads(file.read_bytes())
        target=dict(JARS if probe.startswith('before') else meta['artifacts'])
        version='W11' if probe.startswith('before') else 'final'
        if probe in archive:
            version=archive[probe]
            target['FrostTheatre.jar']=sha(OUT/('show'+version+'.jar'))
        elif probe in ('meter03','dimmeter02'):
            version='prior lighting test'
            target['FrostTheatre.jar']=timed
        assert all(profile[k]==v for k,v in target.items()),probe
        if not probe.startswith('before'):assert bool(profile['lanterns'])!=probe.startswith('dim')
        meta['sessions'][probe]=dict(log=recordHash,profile=profile,version=version)
    assert cross['profile']==meta['sessions'][crossover]['profile']
    assert walk['profile']==meta['sessions'][walk['id']]['profile']
    for name,out in [('cases','cases'),('glass-'+tag,'glass'),(meter,'frames'),(crossover,'crossover')]:
        shutil.copyfile(pair/(name+'.json'),evidence/(out+'.json'))
    proof=json.loads((evidence/'cases.json').read_bytes())
    for test in ('matchlive15','partyspan13','skillloftspan03'):
        result,=[s for s in proof['saves'] if s['id']==test]
        assert all(result['profile'][name]==sig for name,sig in meta['artifacts'].items())
    assert any(p['id'].startswith('woodsfinal') and p['profile']['loaded']==meta['artifacts']['FrostTheatre.jar'] for p in proof['cases'])
    decoded=foley(film)
    assert {q.stem for q in (DEST/'sounds').glob('*.ogg')}==set(decoded['events'])
    for k,item in decoded['events'].items():
        assert sha(DEST/'sounds'/(k+'.ogg'))==item['sha256']
    (evidence/'sound.json').write_text(json.dumps(decoded,indent=2)+'\n','ascii')
    assert (evidence/'lamps.json').is_file()
    shutil.copyfile(LAB/'second-round.json',evidence/'round2.json')
    index=DEST/'manifest.json'
    meta['files']={}
    for file in sorted(DEST.rglob('*')):
        if file==index or not file.is_file():continue
        assert file.suffix in ('.html','.png','.jar','.txt','.json','.zip','.patch','.mp4','.md','.ogg'),file
        assert file.suffix!='.jar' or file.parent==DEST/'build'
        assert file.suffix!='.ogg' or file.parent==DEST/'sounds'
        meta['files'][file.relative_to(DEST).as_posix()]=record(file)
    index.write_text(json.dumps(meta,indent=2,ensure_ascii=False)+'\n','utf8')
    for name,expected in meta['files'].items():assert record(DEST/name)==expected,name
    print('Handoff verified',len(meta['files']),'files, local only',index)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('gallery')
    parser.add_argument('measurements')
    parser.add_argument('film')
    parser.add_argument('crossover')
    args=parser.parse_args()
    main(args.gallery,args.measurements,args.film,args.crossover)
