"""Verify camera registration and frame statistics using the actual local Minecraft client log."""
from build import HERE,OUT,sha
import re,struct,json,math,sys
from functools import lru_cache

LAB=OUT.parent
SHOTS=LAB/'gallery/shots'
MARKS=('forest','lobby','boxes','glow','globe','masks','trellis','stage','house')
EXPECTED={k:tuple(map(float,args.split(','))) for k,args in re.findall(
    r'new Angle\("(\w+)",([.\d,-]+)\)',(HERE/'client/Gallery.java').read_text('utf8'))}

from views import angles,FIRST
EXPECTED.update(angles())

@lru_cache(maxsize=32)
def load(tag):
    assert tag.isalnum()
    log=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
    assert 'GALLERY DONE' in log,tag
    assert not re.search(r'(Error rendering block entity|Exception rendering|OpenGL Error)',log)
    return log

def view(tag,key,passName=None):
    assert key in EXPECTED,key
    specs=re.findall(r'^GALLERY '+key+r' camera=\(([^)]+)\) fps=',load(tag),re.M)
    assert len(specs)==1,(tag,key,specs)
    pos=list(map(float,specs[0].split(',')))
    old=key=='oldsite' or key!='clearing' and tag.startswith('before')
    base=(1662.5,-1596.5) if old else (-428.5,-3307.5)
    expected=dict(angles(FIRST)) if key.startswith('room_') and tag in ('rooms01','beforerooms01') else EXPECTED
    x,y,d,yaw,pitch=expected[key]
    assert math.dist(pos,[base[0]+x,y,base[1]-d])<=.001,(tag,key,pos)
    root=SHOTS/tag
    if passName is not None:
        assert passName in ('off','on')
        pair=re.findall(r'^PAIR '+key+r' camera=\(([^)]+)\) eye=\(([^)]+)\) tick=(\d+)',load(tag),re.M)
        assert len(pair)==1 and pair[0][0]==specs[0],(key,pair)
        root=root/'pair'/passName
    f=root/(key+'.png')
    with f.open('rb') as stream:
        assert stream.read(8)==b'\x89PNG\r\n\x1a\n'
        stream.read(8)
        assert struct.unpack('>II',stream.read(8))==(1280,720)
    meta=dict(id=tag,sha256=sha(f),camera=pos,yaw=yaw,pitch=pitch)
    if key.startswith('room_'):meta['fov']=80
    if key.startswith('study_'):meta['fov']=76
    if key in ('study_grand','stage'):meta['fov']=74
    if key in ('study_white','study_idle','study_cold','shutters'):meta['fov']=82
    if key in ('room_stage','room_out') or key.startswith('study_'):
        if 'room_' in key or key.split('_')[1] in ('seats','grand','house','foot','wing'):
            expected='part'
        elif key in ('study_white','study_beam'):expected='power_on'
        elif key=='study_cold':expected='power_off'
        else:expected=None
        if expected:
            assert load(tag).count('GALLERY cue='+expected+' pose=')==1,(tag,key,expected)
            meta['cue']=expected
    if 'OPTIC ' in load(tag):
        values=re.findall(r'^OPTIC '+key+r' yaw=(-?[\d.]+) pitch=(-?[\d.]+) fov=(\d+) eye=\(([^)]+)\)',load(tag),re.M)
        assert len(values)==1,(tag,key,values)
        u,v,fov,eye=values[0]
        u,v,fov=float(u),float(v),int(fov)
        assert abs(math.remainder(u-yaw,360))<.02 and abs(v-pitch)<.02,(tag,key,u,v,yaw,pitch)
        assert fov==meta.get('fov',fov),(tag,key,fov)
        eye=list(map(float,eye.split(',')))
        assert math.dist(eye,[pos[0],pos[1]+1.62,pos[2]])<.02,(tag,key,eye,pos)
        meta.update(observedYaw=u,observedPitch=v,fov=fov,eye=eye)
    if passName:
        meta.update(passName=passName,eye=list(map(float,pair[0][1].split(','))),tick=int(pair[0][2]))
    return meta

def measure(tag):
    assert 'meter' in tag
    lines=re.findall(r'^METER (\w+) frames=(\d+) fps=(\d+\.\d+) medianMs=(\d+\.\d+) p95Ms=(\d+\.\d+) maxMs=(\d+\.\d+)',load(tag),re.M)
    assert len(lines)==len(MARKS) and set(k for k,*_ in lines)==set(MARKS),lines
    rows={}
    for k,n,f,m,p,h in lines:
        n=int(n)
        f,m,p,h=map(float,(f,m,p,h))
        assert n>15 and m<=p<=h and f>0 and 2.8<n/f<5.4,(tag,k,n,f,m,p,h)
        rows[k]=dict(frames=n,fps=f,median=m,p95=p,peak=h,view=view(tag,k))
    return rows

def compare(before,dim,bright):
    assert before.startswith('before') and dim.startswith('dim') and bright.startswith('meter')
    result={name:measure(tag) for name,tag in zip(('w11','revised_no_glow','revised'),(before,dim,bright))}
    print('scene       W11 / no halo / halo (fps, median ms, p95 ms)')
    for k in MARKS:
        def line(m):return f"{m['fps']:5.1f} {m['median']:4.1f} {m['p95']:4.1f}"
        print(f'{k:12s}'+ ' / '.join(line(table[k]) for table in result.values()))
    for name,table in result.items():
        total=sum(q['frames'] for q in table.values())
        print(name,total,'frames',round(total/sum(q['frames']/q['fps'] for q in table.values()),2),'fps')
    folder=LAB/'verified'
    folder.mkdir(exist_ok=True)
    file=folder/(bright+'.json')
    context={}
    for tag in (before,dim,bright):
        marker=LAB/(tag+'.metrics.csv')
        if not marker.exists():continue
        samples=[]
        for line in marker.read_text('ascii').splitlines():
            t,others=map(int,line.split(','))
            assert not samples or t>samples[-1][0]
            samples.append([t,others])
        assert len(samples)>12
        context[tag]=dict(unit='ms',otherClients=samples,peakOthers=max(j for _,j in samples))
        print(tag,'other Minecraft clients',context[tag]['peakOthers'])
    details=dict(cap=96,dimensions=[1280,720],warmupTicks=[141,53],intervalTicks=70,renderDistance=10,
                 test='Integrated demo, spectator, settled views, individual frame intervals',data=result,
                 samples=context)
    file.write_text(json.dumps(details,indent=2)+'\n','ascii')
    print('PASS 27 matched views',file)

if __name__=='__main__':compare(*sys.argv[1:])
