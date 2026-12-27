"""Verify the shipped mono effects, subtitles and matching local game events."""
from common import RUN,HERE
import io,hashlib,zipfile,collections,sys,json
from movie import events
import soundfile as sf
import numpy as np

def inspect(tag=None):
    records=collections.Counter()
    if tag:
        cues=events(tag)
        log=json.loads((RUN/tag/'journey.json').read_bytes())
        assert log['victory'] and log['input']==tag
        for scene,frame,key,distance in cues:
            assert scene in log['shots_recorded']and 0<=frame<=log['shots_recorded'][scene]
            assert 0<=distance<50,(scene,key,distance)
            records[key]+=1
        assert records==log['recorded_audio_events']
    root='assets/bluetrace/'
    report={};hashes=set()
    with zipfile.ZipFile(RUN/'stage/BlueTrace.jar')as archive:
        manifest=json.loads(archive.read(root+'sounds.json'))
        titles=[json.loads(archive.read(root+'lang/'+k+'.json')) for k in ('ru_ru','en_us')]
        assert len(manifest)==16 and set(records)<=set(manifest)
        for key,sample in manifest.items():
            assert sample['sounds']==['bluetrace:'+key]
            labels=[lang[sample['subtitle']]for lang in titles]
            assert all(labels)
            raw=archive.read(root+'sounds/'+key+'.ogg')
            with sf.SoundFile(io.BytesIO(raw))as stream:
                assert stream.format=='OGG' and stream.subtype=='VORBIS'
                assert stream.samplerate==32000 and stream.channels==1
                x=stream.read(dtype='float32')
            assert np.isfinite(x).all()
            assert 0.1<len(x)/32000<5 and 0.05<np.max(np.abs(x))<.96
            assert np.mean(np.abs(x[[0,-1]]))<.03 and abs(x.mean())<.01
            rms=lambda v:float(np.sqrt(np.mean(v*v)))
            assert .01<rms(x)<.4
            sig=hashlib.sha256(x.tobytes()).hexdigest()
            assert sig not in hashes
            hashes.add(sig)
            peaks=[rms(v)for v in np.array_split(x,52)]
            report[key]=dict(labels=labels,sha256=hashlib.sha256(raw).hexdigest(),
                peak=round(float(np.max(np.abs(x))),4),dbfs=round(float(20*np.log10(rms(x))),2),
                duration=len(x)/32000,envelope=[round(v/max(peaks)*100)for v in peaks],
                events=records[key]if tag else None)
    if tag:
        (RUN/'audio.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n','utf8')
    peak=max(v['peak'] for v in report.values())
    print('PASS 16 mono Vorbis, both locales, peak',peak,'client events',sum(records.values()) if tag else 'n/a')
    if tag:print('Not triggered in this run:',sorted(set(report)-set(records)))
    return report

if __name__=='__main__':inspect(*sys.argv[1:])
