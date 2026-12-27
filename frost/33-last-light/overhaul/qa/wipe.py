"""A matched A/B reveal, using only two real 720p game-camera passes.
The video is cut on matching measured in-game camera coordinates. The
comparator never warps an image, interpolates pixels or grades either side.
"""
from pathlib import Path as P
import argparse, csv, json, re, subprocess as sp, tempfile
import numpy as np
from reel import Film, Mix, RATE, FPS, stamp, sha
from room import mix_room

W,H=1280,720
# A hold on either side of the change, then a short pause at the centre.
def split(t):
    def ease(p):return p*p*(3-2*p)
    v=(1 if t<.125 else 1-.5*ease((t-.125)/.26) if t<.385 else
       .5 if t<.51 else .5-.5*ease((t-.51)/.28) if t<.79 else 0)
    return 2*round(v*W/2)

def ticks(film,key):
    """Match the recorded camera, including both angles. Exclude presentation repeats."""
    rows=list(csv.DictReader((film.src/'lenses.csv').read_text('utf8').splitlines()))
    assert [int(r['frame']) for r in rows]==list(range(film.frames))
    start,end=film.scenes[key]
    assert end-start==90
    poses={}
    for i in range(start,end):
        r=rows[i]
        assert r['scene']==key
        pose=tuple(float(r[k]) for k in ('x','y','z','yaw','pitch'))
        if pose not in poses:poses[pose]=i
    return poses

def sources(lab,stock,new,keys):
    proof=lab/'proof'
    tags=[stock,new]
    assert len(set(tags))==2
    films=[Film(proof/k) for k in tags]
    for i,f in enumerate(films):
        assert (f.width,f.height,f.meta['stock'])==(W,H,not i)
        assert f.meta['mode']=='tourvignetteanglesfilm'
        data=json.loads((f.src/'video-check.json').read_text('utf8'))
        assert data['frames']==f.frames==1530 and sha(f.movie)==data['sha256']
        assert len(data['samples'])==17
        for jar in ['Nocturne.jar','FrostLastLightDecor.jar']:
            assert f.meta['mods'][jar]==sha((lab/('patch' if i else 'setup/runtime-return/mods'))/jar)
    cuts=[]
    for key in keys:
        left,right=[ticks(f,key) for f in films]
        paired=[(left[pos],right[pos]) for pos in left if pos in right]
        assert len(paired)>=84,(key,'insufficient shared camera positions',len(paired))
        assert all(1<=x2-x<=3 and 1<=y2-y<=3 for (x,y),(x2,y2) in zip(paired,paired[1:]))
        cuts.append(dict(take=new,scene=key,offset=sum(c['frames'] for c in cuts),frames=len(paired),
                         start=paired[0][1],pairs=paired))
    return films,cuts

def labels(path,cuts):
    script=r'''[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
ScaledBorderAndShadow: yes
WrapStyle: 2

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Label,Bahnschrift,23,&H00EDF7FF,&H00FFFFFF,&H902B1710,&H6020130C,0,0,0,0,100,100,2.1,0,1,.75,1,7,0,0,0,1
Style: ID,Bahnschrift,19,&H0097D4F6,&H00FFFFFF,&H902B1710,&H6020130C,0,0,0,0,100,100,1.3,0,1,.65,1,7,0,0,0,1
Style: Ink,Arial,14,&H0097D4F6,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
'''
    for cut in cuts:
        offset=cut['offset'];n=cut['frames']
        for left,x,w,title,season,a,b in [(True,30,146,'ДО','W11',0,.66),(False,1072,178,'ПОСЛЕ','D03',.245,1)]:
            times=stamp(offset+round(n*a))+','+stamp(offset+round(n*b))
            def place(style,u,y,msg,fx=''):
                pos=r'{\pos(%d,%d)\fad(100,140)%s}'%(x+u,y,fx)
                return 'Dialogue: 0,%s,%s,,0,0,0,,%s%s\n'%(times,style,pos,msg)
            script+=place('Ink',0,28,'m 0 0 l %d 0 %d 20 %d 40 0 40'%(w-9,w,w-9),
                          r'\p1\c&H1D130C&\alpha&H51&\blur1')
            script+=place('Ink',0,28,'m 0 0 l 3 0 3 40 0 40',r'\p1'+(r'\c&HE7DAC4&' if left else ''))
            script+=place('Label',15,36,title)
            script+=place('ID',w-66,38,season,r'\c&HE7DAC4&' if left else '')
            script+=place('Ink',w-87,44,'m 0 4 l 4 0 8 4 4 8',r'\p1'+(r'\c&HE7DAC4&' if left else ''))
    path.write_text(script,'utf-8-sig')

def take_frames(ff,video,ids):
    start=ids[0]
    count=ids[-1]-start+1
    assert ids==sorted(set(ids))
    with sp.Popen([ff,'-v','error','-xerror','-nostdin','-threads','2','-ss',str(start/FPS),'-i',video,
        '-frames:v',str(count),'-an','-filter_threads','1','-pix_fmt','yuv420p','-f','rawvideo','-'],stdout=sp.PIPE) as p:
        try:
            for i in range(start,start+count):
                b=p.stdout.read(W*H*3//2)
                assert len(b)==W*H*3//2,(video,i,len(b))
                if i in ids:yield np.frombuffer(b,dtype=np.uint8)
            assert not p.stdout.read(1) and p.wait()==0
        finally:
            p.stdout.close()

def divide(a,b,x):
    if x==0:return b
    if x==W:return a
    result=np.empty_like(a)
    for pos,cols,rows,edge,ink in ((0,W,H,x,218),(W*H,W//2,H//2,x//2,83),(W*H*5//4,W//2,H//2,x//2,146)):
        span=slice(pos,pos+cols*rows)
        t=result[span].reshape(rows,cols)
        t[:,:edge]=a[span].reshape(rows,cols)[:,:edge]
        t[:,edge:]=b[span].reshape(rows,cols)[:,edge:]
        if cols==W:
            # One fine line at the seam. No blending over glass or gameplay.
            t[:,edge-2:edge+2]=[40,ink,ink,40]
        else:t[:,edge-1:edge+1]=ink
    return result

def validate(ff,films,video,cuts):
    details=[]
    for c in cuts:
        keys=[6,round(c['frames']*.443),c['frames']-6]
        groups=[take_frames(ff,f.movie,[c['pairs'][k][i] for k in keys]) for i,f in enumerate(films)]
        groups.append(take_frames(ff,video,[k+c['offset'] for k in keys]))
        for local,(a,b,actual) in zip(keys,zip(*groups,strict=True),strict=True):
            x=split(local/(c['frames']-1))
            test=[]
            for tag,source,left,right in [('W11',a,0,x-6),('D03',b,x+6,W)]:
                if right<=left:continue
                region=lambda y:y[:W*H].reshape(H,W)[86:,left:right].astype(np.int16)
                err=float(np.abs(region(actual)-region(source)).mean())
                assert err<3.25,(c['scene'],local,tag,err)
                test.append([tag,round(err,4)])
            details.append(dict(scene=c['scene'],sample=c['offset']+local,x=x,meanLumaError=test))
    p=sp.run([ff,'-hide_banner','-nostdin','-xerror','-threads','2','-i',video,'-filter_threads','2',
        '-af','ebur128=peak=true:framelog=verbose','-f','null','-','-progress','pipe:1'],check=True,capture_output=True)
    metadata=p.stderr.decode('utf8',errors='replace')
    assert re.search(r'Video: h264.*1280x720.*20 fps',metadata)
    assert re.search(r'Audio: aac.*48000 Hz, stereo',metadata)
    assert int(re.findall(rb'frame=(\d+)',p.stdout)[-1])==sum(c['frames'] for c in cuts)
    lufs=float(re.findall(r'I:\s+(-?[\d.]+) LUFS',metadata)[-1])
    peak=float(re.findall(r'Peak:\s+(-?[\d.]+) dBFS',metadata)[-1])
    assert -21<=lufs<=-15 and -9<=peak<-.3,(lufs,peak)
    return dict(samples=details,integratedLUFS=lufs,peakDBFS=peak)

def main(lab,stock,new,recipe,name):
    ff=lab/'ffmpeg.exe'
    design=json.loads(recipe.read_text('utf-8-sig'))
    assert re.fullmatch('[a-zA-Z0-9_-]+',name)
    video=lab/'proof'/(name+'.mp4')
    assert not video.exists() and not video.with_suffix('.json').exists()
    films,cuts=sources(lab,stock,new,list(design))
    length=sum(c['frames'] for c in cuts)
    with tempfile.TemporaryDirectory(dir=lab) as folder:
        temp=P(folder)
        mix=Mix(ff,lab/'patch/Nocturne.jar',length)
        for c in cuts:
            for offset,key,gain,pitch,pan in design[c['scene']]:
                assert 0<=offset<c['frames']
                mix.cue(c['offset']+offset,key,gain,pitch,0,pan,'design')
        mix_room(mix,cuts,{new:films[1]},RATE,FPS)
        mix.write(temp/'mix.wav')
        labels(temp/'titles.ass',cuts)
        with sp.Popen([ff,'-nostdin','-v','error','-filter_threads','1','-threads','1',
            '-f','rawvideo','-pix_fmt','yuv420p','-s','1280x720','-framerate',str(FPS),'-i','pipe:0',
            '-i','mix.wav','-vf','ass=titles.ass','-c:v','libx264','-preset','veryfast','-threads','3',
            '-crf','15','-pix_fmt','yuv420p','-af','loudnorm=I=-18:LRA=11:TP=-1.5','-ar','48000',
            '-c:a','aac','-b:a','192k','-movflags','+faststart','-metadata',
            'title=FROST WAR · Оранжерея · До и после','take.mp4'],stdin=sp.PIPE,cwd=temp) as p:
            try:
                for cut in cuts:
                    groups=[take_frames(ff,f.movie,[pair[i] for pair in cut['pairs']]) for i,f in enumerate(films)]
                    print(cut['scene'],cut['frames'],flush=True)
                    for index,pair in enumerate(zip(*groups,strict=True)):
                        p.stdin.write(divide(*pair,split(index/(cut['frames']-1))))
            finally:p.stdin.close()
            assert p.wait()==0
        test=validate(ff,films,temp/'take.mp4',cuts)
        report=dict(sha256=sha(temp/'take.mp4'),fps=FPS,frames=length,seconds=length/FPS,cuts=cuts,audio=mix.events,
                    recipe=sha(recipe),sources={f.src.name:sha(f.movie) for f in films},
                    camera={f.src.name:sha(f.src/'lenses.csv') for f in films},**test)
        (temp/'take.mp4').replace(video)
        video.with_suffix('.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n','utf8')
    print(video,length/FPS,'s',test['integratedLUFS'],'LUFS',test['peakDBFS'],'dBFS',report['sha256'])

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('stock')
    a.add_argument('new')
    a.add_argument('--recipe',type=P,default=P(__file__).with_name('glow.json'))
    a.add_argument('--name',default='Glow')
    x=a.parse_args()
    main(x.lab.resolve(),x.stock,x.new,x.recipe,x.name)
