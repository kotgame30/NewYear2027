"""Cross-check every cut against the recorded Minecraft source, frame clock and sound level."""
from pathlib import Path as P
import re, json, subprocess as sp, argparse, numpy as np
from reel import Film, sha, FPS

def check(lab,name,edl,mods):
    assert re.fullmatch('[a-zA-Z0-9_-]+',name)
    ff=lab/'ffmpeg.exe'
    src=lab/'proof'
    video=src/(name+'.mp4')
    report=src/(name+'.json')
    detail=json.loads(report.read_text('utf8'))
    plan=json.loads(edl.read_text('utf-8-sig'))
    assert sha(video)==detail['sha256'] and detail['fps']==FPS
    assert {r[0] for r in plan['shots']}==set(detail['sources'])
    films={}
    for tag,h in detail['sources'].items():
        assert re.fullmatch('[a-zA-Z0-9_-]+',tag)
        take=films[tag]=Film(src/tag)
        assert not take.meta['stock'] and sha(take.movie)==h and take.width==1280 and take.height==720
        assert (src/tag/'video-check.json').is_file()
        assert h==json.loads((src/tag/'video-check.json').read_text('utf8'))['sha256']
        for jar in ['Nocturne.jar','FrostLastLightDecor.jar']:
            assert sha(mods/jar)==take.meta['mods'][jar]
    def at(file,frame):
        raw=sp.check_output([ff,'-v','error','-nostdin','-threads','2','-ss',str(frame/FPS),'-i',file,
            '-vframes','1','-filter_threads','1','-pix_fmt','rgb24','-f','rawvideo','-'])
        # Compare only the area between the top credit and the lower-third titles.
        return np.frombuffer(raw,'u1').reshape(720,1280,3)[80:506].astype(np.int16)
    evidence=[]
    length=0
    assert len(plan['shots'])==len(detail['cuts'])
    for ix,(shot,cut) in enumerate(zip(plan['shots'],detail['cuts'])):
        tag,scene,delta,count,label=shot
        first=films[tag].locate(scene,delta,count)
        assert (tag,scene,first,count,label,length)==tuple(cut[k] for k in ('take','scene','start','frames','caption','offset'))
        lead=(count-1)//2
        if ix==0:assert lead>9
        if ix==len(plan['shots'])-1:assert count-lead>16
        ref=at(films[tag].movie,first+lead)
        actual=at(video,length+lead)
        error=np.abs(ref-actual)
        mean=round(float(error.mean()),4)
        assert mean<5.0 and actual.std()>5.5,(ix,tag,scene,mean)
        evidence.append(dict(clip=ix,scene=scene,take=tag,source=first+lead,frame=length+lead,mae=mean))
        length+=count
    assert length==detail['frames'] and length/FPS==detail['seconds']
    result=sp.run([ff,'-hide_banner','-nostdin','-xerror','-threads','2','-i',video,'-filter_threads','2',
        '-af','ebur128=peak=true:framelog=verbose','-f','null','-','-progress','pipe:1'],check=True,capture_output=True)
    metadata=result.stderr.decode('utf8',errors='replace')
    assert re.search(r'Video: h264.*1280x720.*20 fps',metadata)
    assert re.search(r'Audio: aac.*48000 Hz, stereo',metadata)
    assert int(re.findall(rb'frame=(\d+)',result.stdout)[-1])==length
    lufs=float(re.findall(r'I:\s+(-?[\d.]+) LUFS',metadata)[-1])
    peak=float(re.findall(r'Peak:\s+(-?[\d.]+) dBFS',metadata)[-1])
    assert -21<=lufs<=-15 and -9<=peak<-.3,(lufs,peak)
    verdict=dict(video=sha(video),edl=sha(edl),report=sha(report),fps=FPS,frames=length,
        seconds=length/FPS,samples=evidence,peakDBFS=peak,integratedLUFS=lufs)
    print(name,length,len(evidence),'clips','worst mean',max(k['mae'] for k in evidence),'peak',peak,'LUFS',lufs)
    return verdict

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('name')
    a.add_argument('edl',type=P)
    a.add_argument('--mods',type=P)
    a.add_argument('--out',type=P)
    x=a.parse_args()
    res=check(x.lab,x.name,x.edl,x.mods or x.lab/'patch')
    if x.out:x.out.write_text(json.dumps(res,indent=2)+'\n','utf8')
