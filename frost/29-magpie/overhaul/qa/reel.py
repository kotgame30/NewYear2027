"""Edit real in-game frames at 20 fps. No retime, generative replacement frames or music.
Usage: python -B reel.py <ffmpeg.exe> film04 take03 <movie.mp4>
"""
from build import *
import re, json, math
import numpy as np
from dataclasses import dataclass
from functools import lru_cache

LAB=OUT.parent
SHOTS=LAB/'gallery/shots'
SOUNDS=BASE/'theatre/resources/assets/frosttheatre/sounds'
HZ=48000
TICK=HZ//20
# Source ranges in game ticks, relative to each cue. End is exclusive.
TOUR=[
    ('entrance',4,67,'Касса в заснеженном лесу'),
    ('prologue',4,33,'Театр кукол'),('bench',4,32,'Мастерская'),
    ('thread',3,35,'Катушечник'),('rag',6,35,'Лоскутники'),('jumper',13,55,'Прыгун'),
    ('panorama',5,89,'Канатные мосты и противовесы'),
    ('ice',20,54,'Ледяная галерея'),('lamp',9,79,'Свет прожектора и ход створок'),
    ('voice',7,37,'Суфлёр'),('silhouette',10,45,'Театр теней'),('azure',5,43,'Верхний мост'),
    ('wardrobe',4,32,'Гардероб'),('hem',4,27,'Красный переход'),
    ('score',6,38,'Пульт масок'),('velvet',10,44,'Занавесник'),('pressure',4,51,'Тормоз грузов'),('sconce',7,46,'Огни у лестницы'),
    ('rope',8,44,'Канатная переправа'),('tallow',4,43,'Свет на подвесе'),('dial',8,91,'Указатель противовеса'),
    ('regie',3,110,'Световая ложа'),('windlass',13,56,'Подъёмная машина'),('warden',9,47,'Сторож'),('tiers',6,40,'Боковые ложи'),('curtain',5,94,'Занавес')]
@dataclass
class Source:
    file:Path
    size:int
    ranges:dict
    events:list
    phase:int=0

def read(tag):
    log=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
    path=SHOTS/tag/'theatre.mp4'
    assert path.is_file() and 'GALLERY DONE' in log
    size=int(re.search(r'^FILM frames=(\d+)',log,re.M)[1])
    if tag.startswith('film'):
        starts=re.findall(r'^FILM scene=(\w+) start=(\d+)',log,re.M)
        ends=list(map(int,re.findall(r'^FILM end=(\d+)',log,re.M)))
        assert len(starts)==len(ends) and size==ends[-1]
        bounds={key:(int(start),end) for (key,start),end in zip(starts,ends)}
        return Source(path,size,bounds,[])
    assert tag.startswith('take') and 'LIVE result=victory' in log
    phase=int(re.search(r'^LIVE second phase frame=(\d+)',log,re.M)[1])
    events=[(e,int(n),int(swings)) for e,n,swings in re.findall(r'^LIVE (\w+) frame=(\d+) hp=\S+ swings=(\d+)',log,re.M)]
    return Source(path,size,{},events,phase)

def finale(src):
    # Choose continuous pieces of the actual victory. The transition is not cut.
    def first(key):return next(n for q,n,_ in src.events if q==key)
    dive=first('first_dive')
    plunge=first('first_drop')
    bow=first('second_defeat')
    return [('aisle',27,min(92,dive-9),'Вход в зал · Survival'),
            ('dive',dive-6,min(plunge-3,dive+47),'Пикирование'),
            ('drop',plunge-3,plunge+42,'Разрыв нитей и контратака'),
            ('phase',src.phase-35,src.phase+49,'Сорока · переход между фазами'),
            ('final',bow-52,src.size,'Сорока · финальный поклон')]

def edit(assets):
    cues=[];cursor=0
    for i,parts in enumerate([TOUR,finale(assets[1])]):
        source=assets[i];previous=0
        for key,a,b,caption in parts:
            start,end=(source.ranges[key] if i==0 else (0,source.size))
            assert 0<=a<b<=end-start and previous<=start+a,(key,a,b,previous,start,end)
            cues.append(dict(shot=key,label=caption,source=source.file.parent.name,track=i,start=start+a,end=start+b,
                             frame=cursor,duration=b-a,local=a))
            previous=start+b;cursor+=b-a
    return cues

@lru_cache(maxsize=64)
def sample(ff,name,rate):
    data=subprocess.check_output([ff,'-v','error','-i',SOUNDS/(name+'.ogg'),'-ar',str(HZ),'-ac','1','-f','f32le','pipe:1'])
    x=np.frombuffer(data,'<f4')
    return np.interp(np.arange(0,len(x),rate),np.arange(len(x)),x)
def dub(ff,assets,cues):
    frames=sum(q['duration'] for q in cues)
    out=np.zeros((frames*TICK,2))
    def play(name,frame,gain,rate=1,pan=0):
        x=sample(ff,name,rate)
        # Discrete stereo reflections from the two hard walls of the pit.
        for delay,a,b in ((0,1,pan),(.052,.15,-pan-.21),(.089,.12,-pan+.09),(.171,.06,pan)):
            start=round(TICK*frame+HZ*delay)
            lo=max(0,-start);hi=min(len(x),len(out)-start)
            if hi<=lo:continue
            for channel,side in enumerate((-1,1)):
                out[start+lo:start+hi,channel]+=x[lo:hi]*gain*a*math.sqrt(.5+.5*side*max(-1,min(1,b)))
    # Continuous non-musical air in the shaft. Only the original theatre samples.
    pos=-39.;idx=0
    while pos<frames:
        rate=(.891,1.08,.721,1.01,.818)[idx%5]
        play('draft',pos,.124,rate,.29*(-1)**idx)
        pos+=150/rate-26;idx+=1
    sounds={
        'entrance':[('latch',25,.55,1.03,-.21),('flyrail',39,.35,1.23,.1)],
        'prologue':[('strand',7,.62,1.06,.27)],'bench':[('reel',7,.53,.73,-.28)],
        'thread':[('reel',13,.78,1.08,.32)],'rag':[('rag',23,.63,1.13,-.39),('rag',36,.56,.84,.21)],
        'jumper':[('chatter',13,.5,1.13,.14),('strand',34,.64,.76,-.07),('latch',51,.62,.85,.18)],
        'panorama':[('flyrail',2,.49,.68,.39),('draft',8,.147,1.12,-.33),('reel',48,.43,.79,-.56)],
        'ice':[('latch',30,.3,1.43,.5)],'lamp':[('latch',12,.29,1.19,-.25),('latch',24,.31,1.33,-.25),
                    ('iris',36,.82,1.08,.2),('shutter',57,1.02,.92,.19)],
        'voice':[('breath',10,.57,1.03,0)],'silhouette':[('iris',15,.61,.8,.02),('velvet',23,.43,.99,-.35)],
        'azure':[('draft',1,.15,1,-.38),('flyrail',7,.31,1.21,.53)],'wardrobe':[('velvet',6,.35,.82,.16)],
        'hem':[('rag',7,.55,.88,-.41)],'velvet':[('velvet',8,.66,1.12,.13)],
        'pressure':[('latch',14,.55,.89,-.04),('reel',17,.46,1.3,-.08)],
        'sconce':[('reel',14,.29,.86,-.4)],'rope':[('flyrail',11,.45,.81,.3)],
        'score':[('latch',10,.47,1.19,-.25),('latch',19,.34,1.02,.16),('latch',29,.31,1.15,.42)],
        'tallow':[('draft',5,.28,.81,.39),('strand',24,.3,.78,-.13)],
        'tiers':[('velvet',12,.25,.68,.28)],
        'regie':[('latch',4,.53,.84,-.59),('iris',5,.62,.84,-.47),('latch',55,.54,1.13,.53),
                 ('iris',56,.66,1.14,.42),('shutter',100,.63,.94,.33)],
        'dial':[('latch',13,.62,.9,-.35),('latch',36,.62,.91,-.35),
                ('latch',58,.58,1.33,.35),('flyrail',57,.47,1.13,0)],
        'windlass':[('flyrail',15,.61,.97,-.21)],'warden':[('chatter',8,.62,.71,0),('latch',42,.71,.67,.23)],
        'curtain':[('flyrail',8,.44,.69,.13),('velvet',15,.53,.71,-.34),('velvet',17,.45,.69,.32)],
        'aisle':[('chatter',35,.42,1.02,0)]}
    for clip in cues:
        for name,f,g,r,p in sounds.get(clip['shot'],[]):
            play(name,clip['frame']+f-clip['local'],g,r,p)
        if not clip['track']:continue
        boss=assets[1]
        def frame(t):return clip['frame']+t-clip['start']
        if clip['start']<=boss.phase<clip['end']:play('shutter',frame(boss.phase-10),.94,.72)
        last=-90;strikes=0;prev=None
        for event,t,n in boss.events:
            e=event.split('_',1)[1]
            new=n>strikes;strikes=n
            same=event==prev;prev=event
            if not clip['start']<=t<clip['end']:continue
            if new:play('strand',frame(t),.67,1.17 if 'cut' in e else .78)
            if same:continue
            if e in ('dive','rise','drop') and t-last>12:
                last=t;play('flight',frame(t),.73,1.13 if e=='rise' else .89,.22)
            if e in ['thrust','backhand','slash']:
                play('iris',frame(t),.48,.93,-.16)
                impact={'thrust':23,'slash':14,'backhand':16}[e]+t
                if impact<clip['end']:play('latch',frame(impact-1),.6,.69,.13)
            if e=='defeat':
                play('flyrail',frame(t),.62,.92);play('velvet',frame(t+10),.52,.82,-.26)
    out[:HZ//6]*=np.linspace(0,1,HZ//6)[:,None]
    out[-HZ:]*=np.linspace(1,0,HZ)[:,None]
    out=np.tanh(out*1.78)
    out*=.789/max(abs(out).max(),.01)
    print('Stereo peak %.3f rms %.3f'%(abs(out).max(),np.sqrt(np.mean(out*out))))
    return out.astype('<f4')

def mux(ff,assets,cues,movie):
    frames=sum(q['duration'] for q in cues)
    filters=[]
    args=[ff,'-y','-loglevel','error','-nostdin']
    for i,video in enumerate(assets):
        args+=['-threads','3','-i',video.file]
        select='+'.join('between(n,%d,%d)'%(q['start'],q['end']-1) for q in cues if q['track']==i)
        filters.append(f"[{i}:v]select='{select}',setpts=N/20/TB[v{i}]")
    filters.append(f'[v0][v1]concat=n=2:v=1:a=0,fade=out:s={frames-11}:n=10[cut]')
    args+=['-f','f32le','-ar',str(HZ),'-ac','2','-i','pipe:0','-filter_complex_threads','2',
            '-filter_complex',';'.join(filters),'-map','[cut]','-map','2:a','-c:v','libx264','-threads','4',
            '-preset','medium','-crf','16','-pix_fmt','yuv420p','-r','20','-c:a','aac','-b:a','192k',
            '-metadata','title=FROST WAR · Сорока · Театр под снегом','-movflags','+faststart',movie]
    subprocess.run(args,input=dub(ff,assets,cues).tobytes(),check=True)
    check=subprocess.run([ff,'-v','error','-xerror','-threads','3','-i',movie,'-progress','pipe:1','-f','null','-'],
                          capture_output=True,check=True)
    assert int(re.findall(rb'frame=(\d+)',check.stdout)[-1])==frames
    timeline=dict(fps=20,frames=frames,sha256=sha(movie),sources={s.file.parent.name:sha(s.file) for s in assets},clips=cues)
    movie.with_suffix('.json').write_text(json.dumps(timeline,ensure_ascii=False,indent=2)+'\n','utf8')
    print(movie,len(cues),'scenes',frames,'frames',frames/20,'seconds',timeline['sha256'])
if __name__=='__main__':
    ff,film,take,movie=sys.argv[1:]
    src=[read(tag) for tag in [film,take]]
    mux(ff,src,edit(src),Path(movie))
