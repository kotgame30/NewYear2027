"""Trim actual 20 Hz Minecraft framebuffer recordings with no retiming.
Requires a real recording list, never substitutes a still. Stereo Foley laid
against submitted in-game sound events, with air over observer shots."""
from common import *
import csv,io,re,tempfile,math
from imageio_ffmpeg import get_ffmpeg_exe
import numpy as np
import soundfile as sf

FF=get_ffmpeg_exe()
SR=32000
FPS=20
S=SR//FPS
HEADER="""[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
ScaledBorderAndShadow: yes
YCbCr Matrix: TV.709
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Tag,Segoe UI Semibold,19,&H008FD1FF,&H00FFFFFF,&H00211208,&H70000000,-1,0,0,0,100,100,2.1,0,1,1.0,0,7,0,0,0,1
Style: Name,Segoe UI Semibold,36,&H00F3F4FC,&H00FFFFFF,&H00211208,&H60000000,-1,0,0,0,100,100,0,0,1,1.1,0,7,0,0,0,1
Style: Card,Segoe UI,20,&H33211208,&H00FFFFFF,&H00211208,&H55000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""

def stamp(frame):
    t=frame*100//FPS
    return f'0:{t//6000:02}:{t//100%60:02}.{t%100:02}'
def badge(start,end,tag,title,upper):
    if not tag:return ''
    y=39 if upper else 554
    w=max(286,75+max(len(tag)*13,len(title)*20))
    def event(layer,style,x,y,text,extra=''):
        p=r'{\an7\pos('+f'{x},{y}'+r')\fad(160,280)'+extra+'}'
        return f'Dialogue: {layer},{stamp(start)},{stamp(end)},{style},,0,0,0,,{p}{text}\n'
    def panel(x,y,w,h,body=''):
        return event(0,'Card',x,y,f'm 0 0 l {w} 0 {w} {h} 0 {h}',r'\p1'+body)
    return (panel(47,y,w,91)+panel(47,y,4,91,r'\1c&H82BEFF&\1a&H00&')+
            event(1,'Tag',70,y+11,tag)+event(1,'Name',68,y+33,title))

def sounds():
    bank={}
    with zipfile.ZipFile(RUN/'stage/BlueTrace.jar')as z:
        for path in z.namelist():
            if not path.endswith('.ogg'):continue
            u,rate=sf.read(io.BytesIO(z.read(path)),dtype='float32')
            assert rate==SR
            bank[P(path).stem]=u
    return bank
def events(source):
    text=(RUN/(source+'.log')).read_text('utf8',errors='replace')
    return [(scene,int(frame),key,float(r))for scene,frame,key,r in
            re.findall(r'LYS SOUND (\S+) (\d+) (\w+) ([-+eE\d.]+)',text)]
def cuts(csvpath,solo,film):
    result=[];cursor=0
    for row in csv.reader(csvpath.read_text('utf-8-sig').splitlines(),delimiter=';'):
        if not row or row[0].startswith('#'):continue
        name,a,b,tag,title,ambient=row
        start,end=int(a),int(b)
        src=solo if name.startswith('play-')else film
        fn=RUN/src/(name+'.mp4')
        assert fn.is_file()and start>=0 and end>start,fn
        rows=re.findall(r'LYS RECORDED (\S+) (\d+) frames',(RUN/(src+'.log')).read_text('utf8',errors='replace'))
        assert 0<end<=int(dict(rows)[name]),row
        result.append(dict(source=src,clip=name,source_frames=int(dict(rows)[name]),start=start,end=end,at=cursor,length=end-start,tag=tag,title=title,ambient=ambient))
        cursor+=end-start
    return result,cursor

def soundtrack(total,rows,folder,inputs,*,center=False):
    # Positional vanilla sounds and music are never captured or used here.
    bank=sounds();mix=np.zeros((total*S,2),np.float32);log=[]
    def add(frame,key,gain,pan,natural,pitch=1.):
        u=bank[key];start=frame*S
        if pitch!=1.:
            u=np.interp(np.arange(0,len(u),pitch),np.arange(len(u)),u).astype('float32')
        if start>=len(mix)or start+len(u)<=0:return
        log.append((frame,key,round(float(gain),3),natural))
        i=max(0,start);j=min(len(mix),start+len(u));g=np.array([1-pan,1+pan])**.5*gain
        mix[i:j]+=u[i-start:j-start,None]*g[None,:]
    for cut in rows:
        key=cut['ambient']
        if key:
            # Observer cuts have no listener pawn. Use the same dungeon
            # ambience as the room, never tracks or outside recordings.
            for f in range(cut['at'],cut['at']+cut['length']-7,max(9,round(len(bank[key])/S)-7)):
                add(f,key,.21,.18*math.sin(f*.45),False)
        for scene,frame,key,r in inputs[cut['source']]:
            # A sound can arrive on the terminal tick after its frame
            # was written and before the next chapter opens (A5 winch).
            if scene!=cut['clip']or not (cut['start']<=frame<cut['end'] or frame==cut['end']==cut['source_frames']):continue
            start=cut['at']+frame-cut['start']
            scale=.29 if key in ('wind','timber','cistern')else .56
            pitch=.95 if key=='gears'else 1.
            if key=='detent' and re.fullmatch('play-echo[123]',scene):
                pitch=.96+.115*int(scene[-1])
            add(start,key,scale*max(.15,1-r/17),0. if center else .16*math.cos(frame*.07),True,pitch)
    # Smooth the two ends of the soundtrack, preserving release tails.
    n=SR//3
    mix[:n]*=np.linspace(0,1,n)[:,None];mix[-n:]*=np.linspace(1,0,n)[:,None]
    mix*=1.7
    np.tanh(mix,out=mix)
    mix*=.92
    assert np.isfinite(mix).all() and np.max(np.abs(mix))>.05
    sf.write(folder/'foley.wav',mix,SR,'PCM_16')
    return log

def encode(solo,film,csvpath,output):
    rows,total=cuts(csvpath,solo,film)
    assert total>20
    with tempfile.TemporaryDirectory(dir=RUN)as work:
        temp=P(work)
        notes=HEADER
        for c in rows:
            notes+=badge(c['at'],c['at']+min(c['length'],75),c['tag'],c['title'],c['clip'].startswith('play-'))
        (temp/'labels.ass').write_text(notes,'utf-8-sig')
        fx=soundtrack(total,rows,temp,{src:events(src)for src in (solo,film)})
        filters=f"ass=labels.ass,fade=in:s=0:n=9,fade=out:s={total-11}:n=11,format=yuv420p"
        enc=[FF,'-nostdin','-v','error','-f','rawvideo','-pix_fmt','yuv420p','-s','1280x720','-r','20','-i','pipe:0',
              '-i','foley.wav','-vf',filters,'-map','0:v','-map','1:a','-c:v','libx264','-threads','3',
              '-preset','medium','-crf','17','-c:a','aac','-b:a','160k','-movflags','+faststart',
              '-metadata','title=FROST WAR | Рысь · Дальний огонь','-n','movie.mp4']
        with sp.Popen(enc,cwd=work,stdin=sp.PIPE,creationflags=sp.CREATE_NO_WINDOW)as writer:
            for c in rows:
                clip=RUN/c['source']/(c['clip']+'.mp4')
                dec=[FF,'-nostdin','-v','error','-ss',str(c['start']/FPS),'-threads','2','-i',str(clip),
                     '-frames:v',str(c['length']),'-map','0:v','-pix_fmt','yuv420p','-f','rawvideo','pipe:1']
                with sp.Popen(dec,stdout=sp.PIPE,creationflags=sp.CREATE_NO_WINDOW)as reader:
                    length=0
                    while block:=reader.stdout.read(262144):
                        writer.stdin.write(block);length+=len(block)
                    assert reader.wait()==0 and length==c['length']*1280*720*3//2,(c,length)
                    print(c['clip'],c['length'],flush=True)
            writer.stdin.close();assert writer.wait()==0
        # Decode the entire final A/V stream, checking exact frame count.
        path=temp/'movie.mp4'
        validation=sp.check_output([FF,'-nostdin','-v','error','-xerror','-threads','2','-i',str(path),'-map','0:v','-map','0:a',
                                    '-progress','pipe:1','-nostats','-f','null','-']).decode()
        assert int(re.findall(r'^frame=(\d+)',validation,re.M)[-1])==total
        assert output.parent==RUN and output.suffix=='.mp4'
        path.replace(output)
        record=dict(fps=FPS,frames=total,seconds=total/FPS,order=rows,foley=fx,sha256=hashlib.sha256(output.read_bytes()).hexdigest())
        output.with_suffix('.json').write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n','utf8')
        print('Verified',output,total/FPS,'seconds',len(fx),'original SFX placements')
if __name__=='__main__':
    if sys.argv[1]=='lamps':
        encode(sys.argv[2],sys.argv[2],HERE/'lamp-cuts.csv',RUN/'FrostWar-Lynx-Lanterns.mp4')
    else:encode(sys.argv[1],sys.argv[2],HERE/'edit.csv',RUN/'FrostWar-Lynx.mp4')
