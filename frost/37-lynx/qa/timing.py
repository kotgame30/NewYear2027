"""Separate wall-clock time, game ticks, and video playback. Never infer FPS
from an encoder. Report external client overlap without storing identifiers.
"""
from common import *
from telemetry import source
from verify import digest
import re,csv,numpy as np,collections

def bounds(tag):
    rows=source(tag).splitlines()
    stamps=[]
    tick=-1
    for i,line in enumerate(rows):
        if line.startswith('LYS '):
            stamp=re.match(r'^LYS (\d+) ',line)
            if stamp:tick=int(stamp[1])
        tm=re.match(r'^\[(\d\d):(\d\d):(\d\d)\]',line)
        if not tm:continue
        h,m,s=map(int,tm.groups())
        now=h*3600+m*60+s
        if stamps and now<stamps[-1][1]-43200:now+=86400
        stamps.append((i,now,tick))
    def moment(pattern):
        pos=next(i for i,s in enumerate(rows)if re.search(pattern,s))
        low=next(t for i,t,_ in reversed(stamps)if i<pos)
        high=next(t for i,t,_ in stamps if i>pos)+1
        assert low<=high
        return low,high
    start=moment(r'^LYS (?:100 Trail|12 Trail BEGIN)')
    def interval(pattern):
        a,b=moment(pattern)
        return [a-start[1],b-start[0]]
    result=dict(tag=tag,sha256_log=digest((RUN/(tag+'.log')).read_bytes()),
                end_s=interval(r'^(?:LYS \d+ \w+ FINISH |LYS COMPLETE convoy)'))
    if any(re.match(r'^LYS \d+ E3 (?:PAIR_POINT|REACHED)',s)for s in rows):
        result['gate_s']=interval(r'^LYS \d+ E3 (?:PAIR_POINT|REACHED)')
    result['behind_ms']=[int(n)for n in re.findall(r'Running (\d+)ms or \d+ ticks behind','\n'.join(rows))]
    messages=[s for s in rows if '/WARN]'in s]
    result['warnings_by_source']=dict(collections.Counter(s.split('] [')[-1].split(']:')[0].strip('/')for s in messages))
    result['marked_removed']=dict(collections.Counter(re.findall(r'Tried to add entity (\S+) but it was marked as removed','\n'.join(messages))))
    result['errors']=dict(collections.Counter(s.split('] [')[-1].split(']:')[0].strip('/')for s in rows if '/ERROR]' in s))
    assert not any('/FATAL]' in s or 'NORTH GLASS paused' in s or 'NORTH aborting' in s for s in rows)
    fps=[int(n) for n in re.findall(r'^LYS \d+ \w+ STATE .*? FPS=(\d+)',source(tag),re.M)]
    if fps:
        result['fps_samples']=len(fps)
        result['fps_p5_median_p95']=np.round(np.percentile(fps,[5,50,95]),2).tolist()
    return result

def measured(tag):
    p=RUN/tag
    j=json.loads((p/'journey.json').read_bytes())
    version=(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
    assert j['victory'] and not j['shots_recorded']and (p/'client.sha256').read_bytes().splitlines()==version
    r=json.loads((p/'render.json').read_bytes())
    assert r['cap']==45 and r['edition']=='after'
    seq=re.findall(r'^LYS (\d+) \S+ WALL (\w+) (\d+) (\d+)$',source(tag),re.M)
    assert [mark for _,mark,_,_ in seq]==[*j['route'],'end']
    def clock(ns):return round(int(ns)*1.e-9,6)
    points={k:dict(client_tick=int(t),elapsed_s=clock(tm),server_ticks=int(s)) for t,k,tm,s in seq}
    with (p/'meter.csv').open(encoding='ascii')as f:
        rows=list(csv.reader(f))
    assert rows[0]==['client_tick','server_ticks','ns']
    t,s,n=np.array(rows[1:],dtype='i8').T
    gaps=np.diff(n)*1.e-6
    assert np.all(gaps>0) and np.all(np.diff(t)>=0) and np.all(np.diff(s)>=0)
    assert t[0]>=100 and t[-1]<=j['end'] and n[-1]<=int(seq[-1][2])
    tm=points['end']['elapsed_s']
    assert points['end']['client_tick']==j['end']
    result=dict(game_s=j['route_s'],actual_s=tm,server_ticks=points['end']['server_ticks'],average_tps=round(points['end']['server_ticks']/tm,3),
                frames=len(n),fps=round(len(n)/tm,2),gap_ms=[round(float(v),3) for v in np.percentile(gaps,[50,95,99,100])],
                over_50_ms=int(np.sum(gaps>50)),over_100_ms=int(np.sum(gaps>100)),over_250_ms=int(np.sum(gaps>250)),
                overlap=r['overlap'],samples=len(r['other_client_or_renderer_samples']))
    result['slowest_tick']=int(t[np.argmax(gaps)+1])
    print(tag,result)
    result['points']=points
    return result

def collect():
    names=['w11Again','soloDawn','tourDawn','twinsW11','twinsFinal','campReturn']
    for name in ('soloReturn','tourReturn'):
        if (RUN/(name+'.log')).exists():names.append(name)
    traces={k:bounds(k)for k in names}
    for k in names:
        ref='twinsW11'if k in ('twinsW11','twinsFinal','campReturn') else 'w11Again'
        assert set(traces[k]['errors'])<=set(traces[ref]['errors']),k
    (RUN/'timing.json').write_text(json.dumps(traces,indent=2,sort_keys=True)+'\n','ascii')
    print('PASS client/server clocks. Includes delayed ticks, startup errors and original-world warnings.')
if __name__=='__main__':collect()
