"""Copy only the twelve theatre effects. Compute waveform peaks for the local viewer.
Playback uses the exact .ogg streams from the mod. No autoplay, no microphone.
"""
import json,numpy as np,subprocess,shutil,zipfile
from build import HERE,OUT,sha,BASE
SAMPLES=[
 ('iris','Прожектор','Линза загорается'),
 ('shutter','Затвор','Створки закрываются'),
 ('latch','Фиксатор','Маски и противовес'),
 ('flyrail','Ворот','Движение тросов'),
 ('rag','Лоскутник','Прыжок'),
 ('reel','Катушечник','Размотка нити'),
 ('breath','Суфлёр','Набирает воздух'),
 ('velvet','Занавесник','Взмах ткани'),
 ('chatter','Сорока','Треск клюва'),
 ('flight','Бросок','Взмах крыльев'),
 ('strand','Обрыв нити','Кукла освобождена'),
 ('draft','Сквозняк','Открытая шахта')]
def export(dest,ff):
    folder=dest/'sounds'
    folder.mkdir(exist_ok=True)
    sounds=[]
    prefix='assets/frosttheatre/sounds/'
    with zipfile.ZipFile(OUT/'FrostTheatre.jar') as jar:
        assert len(SAMPLES)==12
        assert {k for k,*_ in SAMPLES}==set(json.loads(jar.read(prefix[:-1]+'.json')))
        for key,title,note in SAMPLES:
            name=key+'.ogg'
            path=BASE/'theatre/resources'/prefix/name
            assert path.read_bytes()==jar.read(prefix+name)
            shutil.copyfile(path,folder/name)
            assert sha(path)==sha(folder/name)
            raw=subprocess.check_output([ff,'-v','error','-i',path,'-f','s16le','-ac','1','-ar','32000','-'])
            src=np.abs(np.frombuffer(raw,'<i2').astype('int32'))
            high=int(src.max())
            assert high<32767
            peaks=[round(39*(int(v.max())/high)**.66)+1 for v in np.array_split(src,72)]
            sounds.append(dict(key=key,title=title,note=note,ms=round(len(src)/32),peaks=peaks))
    return sounds
