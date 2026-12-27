"""Cut recorded Minecraft frames at 20 Hz and reconstruct the isolated D03 sound bus only.

python reel.py LAB --index TAG
python reel.py LAB --edl montage.json --name Glassier
Each row is (take, scene, first frame relative to the scene, count, optional caption).
Use a negative offset relative to the end of a scene, or an integer as an absolute frame.
"""
from pathlib import Path as P
import argparse, json, os, re, subprocess as sp, tempfile, wave, hashlib, zipfile
import numpy as np
FPS=20
RATE=44100
SAMPLES=RATE//FPS

class Film:
    def __init__(self,src):
        self.src=src
        log=(src/'run.log').read_text('utf8',errors='replace')
        self.meta=json.loads((src/'build.json').read_text('utf8'))
        assert 'film' in self.meta['mode'] and 'D03 FAIL' not in log and 'D03 END ' in log
        self.tour=self.meta['mode'].startswith(('tour','cast'))
        self.movie=src/'play.mp4'
        self.frames,self.width,self.height=map(int,re.search(r'D03 VIDEO DONE (\d+) frames (\d+)x(\d+)',log).groups())
        self.scenes={}
        markers=[(int(f),k,int(t)) for f,k,t in re.findall(r'D03 VIDEO frame=(\d+) scene=([^ ]+) age=(\d+)',log)]
        for (f,k,t),(e,_,_) in zip(markers,markers[1:]+[(self.frames,None,None)]):
            assert k not in self.scenes and 0<=f<e<=self.frames
            self.scenes[k]=(f,e)
        self.sfx=[(int(f),k,float(g),float(p),float(d)) for f,k,g,p,d in re.findall(
            r'D03 SFX (\d+) \d+ (\w+) ([\d.]+) ([\d.]+) ([\d.]+) resolved=true',log)]
        self.points=[]
        for key,t in re.findall(r'D03 ([\w-]+) t=(\d+) step=',log):
            t=int(t)
            ix=[(f,k,a) for f,k,a in markers if a<=t]
            if not ix:continue
            f,k,a=ix[-1]
            self.points.append((f+t-a,key))
    def index(self):
        print(self.src.name,self.frames,self.width,self.height)
        for k,(a,b) in self.scenes.items():
            notes=' '.join(f'{key}@{f-a}' for f,key in self.points if a<=f<b)
            cues=' '.join(f'{key}@{f-a}' for f,key,*_ in self.sfx if a<=f<b and key not in ('dome','pipe'))
            print(f'{k:<13} [{a:>5},{b:>5}) {b-a:>4}   {notes}')
            if cues:print('   ',cues)
    def locate(self,scene,delta,count):
        if isinstance(scene,int):
            start=scene+delta
        else:
            a,b=self.scenes[scene]
            start=(a if delta>=0 else b)+delta
        assert 0<=start and start+count<=self.frames,(self.src,scene,start,count)
        return start

def stamp(frame):
    c=frame*100//FPS
    return '%d:%02d:%02d.%02d'%(c//360000,c//6000%60,c//100%60,c%100)

def caption(path,caption,n,tour,mode=""):
    # All type and the diamond inlay are outside the combat centre.
    lines=['''[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
ScaledBorderAndShadow: yes
WrapStyle: 2

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Name,Georgia,45,&H00EDF7FF,&H00FFFFFF,&H902B1710,&H6020130C,0,0,0,0,100,100,0,0,1,1.3,1.4,7,0,0,0,1
Style: Small,Bahnschrift,21,&H0097D4F6,&H00FFFFFF,&H70251A0E,&H70140D09,0,0,0,0,100,100,2.4,0,1,1,1,7,0,0,0,1
Style: Mark,Bahnschrift,16,&H00DAF6F5,&H00FFFFFF,&H8022140E,&H70201006,0,0,0,0,100,100,1.2,0,1,.8,1,7,0,0,0,1
Style: Draw,Arial,14,&H0097D4F6,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text''']
    def line(style,x,y,msg,fx='',fade=True):
        assert not any(c in msg for c in '{}\n')
        p=r'{\pos(%d,%d)%s%s}'%(x,y,r'\fad(210,240)' if fade else '',fx)
        lines.append('Dialogue: 0,0:00:00.00,%s,%s,,0,0,0,,%s%s'%(stamp(n),style,p,msg))
    if caption:
        label,title=caption
        line('Draw',52,559,'m 0 0 l 946 0 946 139 0 139',r'\p1\c&H1D130C&\alpha&H73&\blur29\fscx82')
        line('Draw',56,588,'m 0 8 l 8 0 16 8 8 16 m 3 8 l 8 13 13 8 8 3',r'\p1')
        line('Small',83,582,label.upper())
        line('Name',54,611,title)
    if not tour:line('Mark',25,27,'ВЫЖИВАНИЕ   /   АВТОПРОХОЖДЕНИЕ',fade=False)
    elif mode.startswith('tourtactics'):line('Mark',25,27,'АРЕНА   /   ПОСТАНОВОЧНЫЙ БОЙ',fade=False)
    elif mode.startswith('tourvignette'):line('Mark',25,27,'ОБЗОР   /   КАМЕРА НАБЛЮДАТЕЛЯ',fade=False)
    path.write_text('\n'.join(lines)+'\n','utf-8-sig')

def sha(f):
    with open(f,'rb') as stream:return hashlib.file_digest(stream,'sha256').hexdigest()


class Mix:
    """Mono game resources, recorded cue timing/pitch, stereo early reflections, no music."""
    def __init__(self,ff,mod,frames):
        self.samples={}
        self.events=[]
        self.length=frames*SAMPLES
        self.master=np.zeros((self.length,2),dtype=np.float32)
        with zipfile.ZipFile(mod) as z:
            for file in sorted(z.namelist()):
                if not re.fullmatch(r'assets/fwnocturne/sounds/[a-z_]+\.ogg',file):continue
                data=sp.check_output([ff,'-v','error','-i','pipe:0','-ac','1','-ar',str(RATE),'-f','f32le','pipe:1'],input=z.read(file))
                self.samples[P(file).stem]=np.frombuffer(data,'<f')
        assert len(self.samples)==16
    def cue(self,at,key,gain,pitch=1,d=0,pan=0,reason='event'):
        sound=self.samples[key]
        level=gain*max(0,1-d/(16*max(1,gain)))
        if level<=.002:return
        self.events.append([int(at),key,round(level,4),round(pitch,3),reason])
        data=np.interp(np.arange(0,len(sound)-1,pitch),np.arange(len(sound)),sound).astype(np.float32)
        for t,vol,p in [(0,1,pan),(.028,.12,-.69),(.051,.077,.82),(.089,.043,.23)]:
            s=int(round(at*SAMPLES+t*RATE))
            n=min(len(data),self.length-s)
            if n>0:
                self.master[s:s+n,0]+=data[:n]*(level*vol*(1-p)**.5)
                self.master[s:s+n,1]+=data[:n]*(level*vol*(1+p)**.5)
    def write(self,path):
        n=min(RATE,self.length//4)
        fade=np.linspace(0,1,n,dtype=np.float32)[:,None]
        self.master[:n]*=np.sqrt(fade)
        self.master[-n:]*=fade[::-1]
        assert np.isfinite(self.master).all() and np.abs(self.master).max()>.01
        with wave.open(str(path),'wb') as w:
            w.setparams((2,2,RATE,self.length,'NONE',''))
            w.writeframes((np.tanh(1.6*self.master)*31000).astype('<i2').tobytes())

def compose(lab,edl,name,mods=None):
    ff=lab/'ffmpeg.exe'
    mods=mods if mods else lab/'patch'
    mod=mods/'Nocturne.jar'
    proof=lab/'proof'
    doc=json.loads(edl.read_text('utf-8-sig'))
    films={k:Film(proof/k) for k,*_ in doc['shots']}
    assert all(f.meta['mods']['Nocturne.jar']==sha(mod) for f in films.values())
    assert {f.meta['mods']['FrostLastLightDecor.jar'] for f in films.values()}=={sha(mods/'FrostLastLightDecor.jar')}
    if doc.get('finalShowcase'):
        for f in films.values():
            check=json.loads((f.src/'video-check.json').read_text('utf8'))
            assert sha(f.movie)==check['sha256'] and f.frames==check['frames']
            assert (f.src/'guest.json').is_file() and len(check['samples'])>=5
        assert {f.meta['mode'] for f in films.values()}=={'gardensteamhuntfilm','tourvignetteanglesfilm','tourtacticsanglesfilm'}
    detail=doc.get('lanternsOnly',False)
    if detail:
        assert {k for _,k,*_ in doc['shots']}<={'lampTrue','lampGallery','lampGlass','lampTeardrop','galleryPass','stove','ignition','vault'}
        assert all(f.tour for f in films.values())
    else:
        assert {f.tour for f in films.values()}=={True,False}
    assert all(f.width==1280 and f.height==720 for f in films.values())
    total=sum(x[3] for x in doc['shots'])
    assert 20*(12 if detail else 25)<=total<=20*(30 if detail else 115)
    mix=Mix(ff,mod,total)
    target=proof/(name+'.mp4')
    assert not target.exists()
    cuts=[]
    def render(folder,*args):
        sp.run([ff,'-nostdin','-v','error','-y','-filter_threads','2','-threads','3',*map(str,args)],cwd=folder,check=True)
    with tempfile.TemporaryDirectory(dir=lab) as scratch:
        temp=P(scratch);segments=[];frame=0
        for i,(tag,scene,delta,count,label) in enumerate(doc['shots']):
            take=films[tag]
            start=take.locate(scene,delta,count)
            print(frame,tag,scene,start,count,flush=True)
            cuts.append(dict(take=tag,scene=scene,start=start,frames=count,offset=frame,caption=label))
            name0='clip%02d.mp4'%i
            caption(temp/'part.ass',label,count,take.tour,take.meta['mode'])
            fx=['setpts=PTS-STARTPTS','setsar=1']
            if label or not take.tour or take.meta['mode'].startswith(('tourtactics','tourvignette')):fx+=['ass=part.ass']
            if i==0:fx+=['fade=t=in:s=0:n=9']
            if i==len(doc['shots'])-1:fx+=['fade=t=out:s=%d:n=15'%(count-16)]
            render(temp,'-ss','%.4f'%(start/FPS),'-i',take.movie,'-frames:v',count,'-vf',','.join(fx),
                '-an','-c:v','libx264','-preset','veryfast','-threads','3','-crf','16','-pix_fmt','yuv420p',name0)
            segments.append("file '"+name0+"'")
            for f,k,g,p,d in take.sfx:
                if start<=f<start+count:mix.cue(frame+f-start,k,g,p,d)
            frame+=count
        # The tour has no active player. Use the same OGG ambience and close-up sounds.
        for at,key,gain,pitch,pan in doc.get('foley',[]):
            assert 0<=at<frame
            mix.cue(at,key,gain,pitch,0,pan,'design')
        if doc.get('room'):
            from room import mix_room
            assert not detail
            for index,steps in doc['steps'].items():
                shot=cuts[int(index)]
                assert all(0<=p<shot['frames'] for p in steps)
                shot['steps']=steps
            mix_room(mix,cuts,films,RATE,FPS)
        mix.write(temp/'mix.wav')
        (temp/'list.txt').write_text('\n'.join(segments)+'\n','ascii')
        render(temp,'-f','concat','-safe','1','-i','list.txt','-i','mix.wav','-map','0:v:0','-map','1:a:0',
               '-c:v','copy','-af','loudnorm=I=-18:LRA=11:TP=-1.5','-ar','48000','-c:a','aac','-b:a','192k',
               '-movflags','+faststart','-metadata','title=FROST WAR · Оранжерея последнего света',temp/'reel.mp4')
        info=sp.check_output([ff,'-nostdin','-v','error','-xerror','-threads','3','-i',temp/'reel.mp4','-f','null','-','-progress','pipe:1']).decode()
        actual=int(re.findall(r'frame=(\d+)',info)[-1])
        assert actual==total,(actual,total)
        (temp/'reel.mp4').replace(target)
    result={'sha256':sha(target),'fps':FPS,'frames':total,'seconds':total/FPS,'cuts':cuts,
            'audio':mix.events,'sources':{k:sha(f.movie) for k,f in films.items()}}
    target.with_suffix('.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),'utf8')
    print(target,total/FPS,result['sha256'])

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('--mods',type=P,help='The exact two JARs used when filming')
    a.add_argument('--index')
    a.add_argument('--edl',type=P)
    a.add_argument('--name',default='Glassier')
    opts=a.parse_args()
    if opts.index:Film(opts.lab/'proof'/opts.index).index()
    elif opts.edl:
        assert re.fullmatch(r'[a-zA-Z0-9_-]+',opts.name)
        compose(opts.lab.resolve(),opts.edl,opts.name,opts.mods)
    else:a.error('Use --index or --edl')
