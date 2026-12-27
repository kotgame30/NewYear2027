"""An uncut integrated demo run. Copy the game's H.264 stream and lay out only
the original theatre cues against their actual ticks. No microphone, account,
desktop or other software output is accessed. A complete log is mandatory.
"""
from collections import Counter
import math,sys,re,subprocess,json
from pathlib import Path
import numpy as np
from reel import SHOTS,LAB,SOUNDS,HZ,TICK,sample,sha,OUT
from survey import rooms,rows

CUE=re.compile(r'^CUE (emitted|received|engine) (\w+) frame=(\d+) vol=([-\d.]+) pitch=([-\d.]+) distance=([\d.]+) pan=([-\d.]+)$',re.M)
def soundlog(log,frames):
    events=[]
    known={p.stem for p in SOUNDS.glob('*.ogg')}
    totals=Counter()
    for channel,name,n,vol,tone,radius,pan in CUE.findall(log):
        assert name in known
        n=int(n)
        assert 0<=n<frames
        totals[channel]+=1
        if channel=='engine':continue
        vol,tone,radius,pan=map(float,(vol,tone,radius,pan))
        assert 0<=vol<=8 and .12<tone<4 and -1.01<=pan<=1.01
        events.append(dict(channel=channel,key=name,n=n,volume=vol,pitch=tone,distance=radius,pan=pan))
    # A level dispatch is observed both server-side and client-side in some
    # configurations. Never play two copies of the same sound from one dispatch.
    assert totals['emitted'] or totals['received'],totals
    mode='emitted' if totals['emitted'] else 'received'
    all_events=[ev for ev in events if ev['channel']==mode]
    audio=[]
    for ev in all_events:
        r=ev['distance'];v=ev['volume']
        gain=min(1.,v)*max(0.,1.-r/(16*max(1.,v)))
        if gain<=.0025:continue
        audio.append({**ev,'gain':round(gain,6)})
    assert len(audio)>30,len(audio)
    return dict(raw=dict(totals),mode=mode,played=dict(Counter(e['key'] for e in audio)),events=audio)

def private_trace(tag):
    assert re.fullmatch('journey[a-z0-9]+',tag)
    path=LAB/(tag+'.log')
    text=path.read_text('utf8',errors='replace')
    assert all(w in text for w in ('GALLERY DONE','FOLEY verified 12','JOURNEY START '+tag+' SURVIVAL','JOURNEY stage clear ','LIVE second phase frame=','FILM 1280x720 @20'))
    assert all(w not in text for w in ('JOURNEY FAIL','Exception rendering','OpenGL Error','Error rendering block entity'))
    def single(pattern):
        values=re.findall(pattern,text,flags=re.M)
        assert len(values)==1,(pattern,len(values))
        return values[0]
    frames=int(single(r'^FILM frames=(\d+)'))
    record=single(r'^JOURNEY END (.*)$')
    end={k:float(v) for k,v in re.findall(r'(\w+)=([\d.]+)',record)}
    assert end['ticks']==frames and end['all']==69 and end['hp']>0
    assert end['roomSwings']>250 and end['bossSwings']>10
    assert single(r'^JOURNEY bill ([012]{3})$') in ('012','021','102','120','201','210')
    labels={r[4]:r[-1] for r in rows('snow.tsv') if r[0]=='room'}
    visits={}
    for step,k in re.findall(r'^JOURNEY visit (\d+) (\w+) pos=',text,re.M):
        assert k in labels
        visits.setdefault(k,dict(frame=int(step),name=labels[k]))
    assert len(visits)==len(rooms)==69 and list(visits)[0]=='box' and list(visits)[-1]=='out'
    assert all(0<=v['frame']<frames for v in visits.values())
    flags=re.findall(r'SNOW SOLVED ([\w.]+)',text)
    assert len(set(flags))==259 and all(x in flags for x in ('masks','jump','guard','lights','rest','victory'))
    assert text.count('THEATRE CURTAIN begin ')==text.count('THEATRE CURTAIN end ')==1
    assert 'SNOW_LIFT arrived=0 passengers=1' in text
    assert 'span' not in tag or 'SNOW USE flyrail actor=' in text
    battle=[dict(n=int(n),motion=move,swings=int(s),hp=float(hp))for n,move,s,hp in re.findall(
        r'^JOURNEY battle (\d+) (\w+) swings=(\d+) hp=([\d.]+)',text,re.M)]
    phase=min(x['n'] for x in battle if x['motion'].startswith('second_'))
    final=min(x['n'] for x in battle if x['motion']=='second_defeat')
    assert visits['step']['frame']<phase<final<visits['out']['frame']
    # The stage centre is traversed on foot after the curtain call. Index
    # the actual entrance of the bird instead of the walk to the exit.
    entrance=min(x['n'] for x in battle if x['motion']!='first_approach')
    sections=[('forest',0,'Лес'),*[(k,entrance if k=='stage' else v['frame'],v['name'])for k,v in visits.items()],
              ('phase2',phase,'Сорока · вторая фаза'),('defeat',final,'Последний поклон')]
    if 'loft' in tag:
        seat=int(single(r'^JOURNEY seat (\d+) '))
        depart=int(single(r'^JOURNEY left seat (\d+)$'))
        assert visits['stone']['frame']<seat<depart<visits['lift']['frame'] and depart-seat>=240
        controls=[(int(t),int(mode)) for t,mode in re.findall(r'^JOURNEY desk (\d+) wants=(\d+)$',text,re.M)]
        assert all(seat<t<depart for t,v in controls)
        assert [mode for t,mode in controls]==[1,2,0],controls
        assert re.findall('SNOW BOOTH cue=([012])',text)==['1','2','0']
        sections.append(('seat',seat,'Ложа · смена света'))
    sections.sort(key=lambda t:t[1])
    profile=json.loads((LAB/(tag+'.profile.json')).read_bytes())
    for name in ('FrostTheatre.jar','FrostTrials.jar','FrostNorthernAtlas.jar'):
        assert profile[name]==sha(OUT/name)
    assert profile['lanterns']
    notes=[s for s in text.splitlines() if s.startswith(('JOURNEY ','LIVE second phase frame=','FILM ','FOLEY '))]
    data=dict(id=tag,fps=20,frames=frames,flags=len(set(flags)),end=end,visits=visits,sections=sections,
              battle=battle,audio=soundlog(text,frames),profile=profile,log=sha(path))
    return data,notes


def mesh(ff,data):
    # Fifteen-second buffers. Cue amplitude, pitch, pan and delay are the
    # logged values. The stereo projection and limiter belong to this edit.
    events=[]
    for e in data['audio']['events']:
        mono=sample(ff,e['key'],1.)
        duration=math.ceil(len(mono)/e['pitch'])
        events.append((e['n']*TICK,duration,e,mono))
    length=TICK*data['frames']
    peak=0.
    for origin in range(0,length,HZ*15):
        count=min(HZ*15,length-origin)
        chunk=np.zeros((count,2),dtype=np.float32)
        for start,duration,e,x in events:
            lo=max(0,origin-start)
            hi=min(duration,origin+count-start)
            if hi<=lo:continue
            pan=max(-.9,min(.9,e['pan']*.87))
            y=np.interp(np.arange(lo,hi)*e['pitch'],np.arange(len(x)),x)
            index=start+lo-origin
            for i,side in enumerate((-1,1)):
                chunk[index:index+len(y),i]+=y*(e['gain']*math.sqrt(.5+.5*pan*side))
        chunk=np.tanh(chunk*2.1)*.924
        peak=max(peak,float(np.max(abs(chunk))))
        yield chunk.astype('<f4',copy=False).tobytes()
    data['audio']['peak']=peak

def h264(ff,p):
    return subprocess.check_output([ff,'-v','error','-i',p,'-map','0:v:0','-c:v','copy','-f','hash',
                                    '-hash','sha256','pipe:1'],text=True).strip()

def create(ff,tag,dst):
    assert __debug__ and dst.resolve().parent==LAB and dst.suffix=='.mp4'
    assert not any(dst.with_suffix(ext).exists() for ext in ('.mp4','.txt','.json'))
    data,notes=private_trace(tag)
    src=SHOTS/tag/'theatre.mp4'
    args=[ff,'-n','-loglevel','error','-nostdin','-i',src,'-f','f32le','-ar',str(HZ),'-ac','2','-i','pipe:0',
          '-map','0:v:0','-map','1:a:0','-c:v','copy','-c:a','aac','-b:a','160k','-movflags','+faststart',dst]
    with subprocess.Popen(args,stdin=subprocess.PIPE) as encoder:
        for chunk in mesh(ff,data):encoder.stdin.write(chunk)
        encoder.stdin.close()
        if encoder.wait():raise RuntimeError('Uncut walk mux failed')
    fingerprint=h264(ff,src)
    assert h264(ff,dst)==fingerprint and re.fullmatch('SHA256=[0-9a-f]{64}',fingerprint)
    data['h264']=fingerprint
    data['source']=sha(src)
    data['sha256']=sha(dst)
    result=subprocess.check_output([ff,'-loglevel','error','-threads','3','-xerror','-i',dst,'-map','0:v:0',
                                    '-map','0:a:0','-progress','pipe:1','-f','null','-'],text=True)
    total=int(re.findall(r'^frame=(\d+)',result,re.M)[-1])
    assert total==data['frames'] and 'progress=end' in result
    assert 0<data['audio']['peak']<=.925
    dst.with_suffix('.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')
    dst.with_suffix('.txt').write_text('\n'.join(notes)+'\n','utf8')
    print('PASS 69 stops, 259 flags, H.264 unchanged,',total,'frames,',len(data['audio']['events']),'original SFX')

if __name__=='__main__':create(sys.argv[1],sys.argv[2],Path(sys.argv[3]))
