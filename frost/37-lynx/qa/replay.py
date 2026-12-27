"""Lossless picture concatenation with seekable chapters.
The extra audio track plays only this mod's logged SFX. No game mix was recorded.
"""
from common import *
from journal import label,names
from verify import digest
from movie import events,soundtrack
import re,tempfile,imageio_ffmpeg
FF=imageio_ffmpeg.get_ffmpeg_exe()
def output(alternate):
    return RUN/('FrostWar-Lynx-Detour.mp4' if alternate else 'FrostWar-Lynx-Survival.mp4')

def checksum(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def frames(path):
    result=sp.check_output([FF,'-nostdin','-v','error','-xerror','-threads','3','-i',path,'-map','0:v:0','-map','0:a:0',
                            '-fps_mode','passthrough','-progress','pipe:1','-nostats','-f','null','-'],
                            creationflags=sp.CREATE_NO_WINDOW)
    return int(re.findall(rb'^frame=(\d+)',result,re.M)[-1])

def assemble(path,chapters,dest,alternate):
    with tempfile.TemporaryDirectory(dir=RUN) as work:
        folder=P(work)
        specs=['ffconcat version 1.0']
        info=[';FFMETADATA1','title=FROST WAR  /  Рысь • '+('Другой путь' if alternate else 'Весь путь')]
        for c in chapters:
            file=c['file']
            assert re.fullmatch(r'play-[A-Za-z0-9]+\.mp4',file)
            src=(path/file).resolve()
            assert src.is_file()and src.parent==path.resolve()and "'"not in src.as_posix()
            specs.append(f"file '{src.as_posix()}'")
            title=c['name']
            assert all(x not in title for x in '\n#;=\\')
            info.extend(['[CHAPTER]','TIMEBASE=1/1000','START='+str(c['begin']*50),'END='+str(c['end']*50),'title='+title])
        (folder/'clips.txt').write_text('\n'.join(specs)+'\n','utf8')
        (folder/'index.txt').write_text('\n'.join(info)+'\n','utf8')
        tag=path.name
        # The audio recorder logs the chapter name and number of pictures
        # submitted at the time of each event. No loops or extra ambience.
        rows=[dict(source=tag,clip=P(c['file']).stem,at=c['begin'],length=c['end']-c['begin'],
              start=0,end=c['end']-c['begin'],source_frames=c['end']-c['begin'],ambient=None) for c in chapters]
        original=events(tag)
        cues=soundtrack(chapters[-1]['end'],rows,folder,{tag:original},center=True)
        assert len(cues)==len(original)>0 and all(c[3]for c in cues)
        positions={c['clip']:c['at']for c in rows}
        assert [(a,b)for a,b,*_ in cues]==[(positions[name]+tick,key)for name,tick,key,_ in original]
        sp.run([FF,'-nostdin','-v','error','-f','concat','-safe','0','-i','clips.txt',
                '-f','ffmetadata','-i','index.txt','-i','foley.wav','-map','0:v:0','-map','2:a:0','-map_metadata','1','-map_chapters','1',
                '-c:a','aac','-b:a','112k','-ac','1','-metadata:s:a:0','title=Дальний огонь · звуки по журналу',
                '-c:v','copy','-movflags','+faststart','-n','complete.mp4'],cwd=work,check=True,
               creationflags=sp.CREATE_NO_WINDOW)
        temp=folder/'complete.mp4'
        count=frames(temp)
        assert count==chapters[-1]['end'],(count,chapters[-1])
        temp.replace(dest)
    return count,[[t,k]for t,k,*_ in cues]

def build(tag):
    root=RUN/tag
    run=json.loads((root/'journey.json').read_bytes())
    assert run['start']==100 and run['victory'] and run['status']=='complete'
    assert run['input']==tag and run['route_s']==(run['end']-100)/20
    alternate=run['path']=='tour'
    dest=output(alternate)
    captures=run['shots_recorded']
    angles={}
    if alternate:
        angles=dict(re.findall(r'^LYS \d+ (\w+) CAMERA ([A-Z_]+)',(root/'journey.log').read_text('utf8'),re.M))
        assert list(angles)==list(run['route'])
        assert angles['E2']==angles['D5']==angles['D5b']=='THIRD_PERSON_BACK'and angles['cellar']=='FIRST_PERSON'
    assert len(captures)==len(run['route'])==(67 if alternate else 70)
    titles=names()
    chapters=[]
    start=0
    for goal,entry in run['route'].items():
        key='play-'+goal
        end=entry['tick']-100+1
        if goal=='D1exit':end=run['end']-100+1
        assert captures[key]==end-start>0,(key,end-start,captures[key])
        file=key+'.mp4'
        title=f"{entry['index']+1:02} · "+label(titles,goal)
        camera=angles.get(goal,'FIRST_PERSON')
        chapters.append(dict(file=file,sha256=checksum(root/file),begin=start,end=end,name=title,key=goal,camera=camera))
        start=end
    assert start==run['end']-99
    total,cues=assemble(root,chapters,dest,alternate)
    proof=dict(tag=tag,fps=20,frames=total,seconds=total/20,sha256=checksum(dest),chapters=chapters,source=run['sha256_log'],cues=cues,audio='BlueTrace events at 20 Hz, not a recording of the game mixer')
    (dest.with_suffix('.json')).write_text(json.dumps(proof,indent=2,ensure_ascii=False)+'\n','utf8')
    print('PASS',len(chapters),'chapters',len(cues),'timed effects,',total,'decoded video frames. One frame for every recorded tick.',dest)
def copy_replay(tag,folder,alternate=False):
    clip=output(alternate)
    index=clip.with_suffix('.json')
    meta=json.loads(index.read_bytes())
    assert meta['tag']==tag and meta['sha256']==checksum(clip)
    assert meta['source']==digest((RUN/(tag+'.log')).read_bytes())
    assert len(meta['cues'])==len(events(tag))>0
    assert len(meta['chapters'])==(67 if alternate else 70)
    dest=folder/'walk.mp4'
    assert not dest.exists()
    try:os.link(clip,dest)
    except OSError:shutil.copyfile(clip,dest)
    shutil.copyfile(index,folder/'walk.json')
if __name__=='__main__':
    for tag in sys.argv[1:]:build(tag)
