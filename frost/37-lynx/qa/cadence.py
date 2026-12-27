"""Read the actual client phase stream, separately from the model-space stance test.
A phase advance checks motion sampling only. It cannot certify every foot contact.
"""
from common import *
import csv,math,collections
from verify import digest
from telemetry import source

# Physical distance for a full cycle, after each renderer's model scaling.
DISTANCE={'snow_hound':(1.35,2.32),'watchman':(.97*1.04,.97*1.68),'ice':(.79*.95,.79*1.39),
          'toad':(.84,.84),'lamplighter':(1.14,2.10)}
def measure(tag):
    root=RUN/tag
    path=root/'stride.csv'
    raw=source(tag)
    assert 'LYS STRIDE unavailable' not in raw
    from provenance import matched
    assert matched(root/'client.sha256',('39','38','36'))
    info=json.loads((root/'journey.json').read_bytes())
    assert info['victory'] and info['sha256_log']==digest((RUN/(tag+'.log')).read_bytes())
    records=collections.defaultdict(list)
    last={};moving=0
    with path.open(encoding='ascii')as f:
        for row in csv.DictReader(f):
            tick=int(row['tick']);actor=int(row['actor']);kind=row['kind'];clip=row['clip']
            assert info['start']<=tick<=info['end']and clip in ('walk','run')and kind in DISTANCE
            state=[float(row[k]) for k in ('x','y','z','yaw','phase')]
            assert all(math.isfinite(v) for v in state)
            x,y,z,yaw,phase=state
            prev=last.get(actor);last[actor]=(tick,kind,clip,x,y,z,yaw,phase)
            if prev is None:continue
            t,k,c,u,v,w,facing,offset=prev
            assert k==kind and tick>t
            if t!=tick-1 or c!=clip:continue
            length=math.hypot(x-u,z-w)
            phase_length=(phase-offset)*DISTANCE[kind][clip=='run']
            # Count corrections above the regular interpolation step separately.
            limit={'lamplighter':.64,'snow_hound':1.5}.get(kind,.60)
            cap=length>limit+.00001
            straight=abs(math.remainder(yaw-facing,360))<=5 and abs(y-v)<.04 and length>.015
            records[kind].append((length,phase_length,cap,straight,tick,actor,clip))
            if length>.015:moving+=1
    assert moving>100 and len(records)>=3
    summary={}
    for kind,values in sorted(records.items()):
        direct=[r for r in values if not r[2]and r[3]]
        def summarize(group):
            residual=sorted(abs(a-b) for a,b,*_ in group)
            return dict(samples=len(group),travel=round(sum(r[0]for r in group),4),
                        phase_length=round(sum(r[1]for r in group),4),
                        p95_delta=round(residual[int(.95*len(residual))],7)if residual else None,
                        max_delta=round(max(residual),7)if residual else None,
                        over_cm=sum(1 for v in residual if v>.01))
        summary[kind]=dict(straight=summarize(direct),all_samples=summarize(values),
                           capped=sum(int(r[2])for r in values),actors=len(set(r[5]for r in values)))
        print(tag,kind,len(values),'steady',len(direct),'over cm',summary[kind]['straight']['over_cm'])
    return dict(by_type=summary,sha256=digest(path.read_bytes()),session=info['sha256_log'])
def combine(tags):
    assert tags
    result=dict((tag,measure(tag))for tag in tags)
    (RUN/'cadence.json').write_text(json.dumps(result,indent=2)+'\n','ascii')
    return result
if __name__=='__main__':combine(sys.argv[1:])
