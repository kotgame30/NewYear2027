"""Crossover measurements for the additive lantern pass, without changing client builds."""
import sys,json,re,statistics as stats,math
from optics import load,view,LAB,MARKS,sha
def sample(tag):
    assert tag.startswith('crossmeter') and tag.isalnum()
    trace=load(tag)
    profile=json.loads((LAB/(tag+'.profile.json')).read_bytes())
    assert profile['lanterns'] and 'maxFps:96' in profile['options']
    draw=re.findall(r'^CROSS (\w+) lit=(true|false) pixels=(\d+) timeNs=(\d+) yaw=([-\d.]+) pitch=([-\d.]+) eye=\(([^)]+)\)',trace,re.M)
    marks=re.findall(r'^METER (\w+) frames=(\d+) fps=(\d+\.\d+) medianMs=(\d+\.\d+) p95Ms=(\d+\.\d+) maxMs=(\d+\.\d+)',trace,re.M)
    assert len(draw)==len(marks)==8*len(MARKS)
    pairs={}
    records={}
    for i,(meta,m) in enumerate(zip(draw,marks)):
        label,state,pixels,ns,yaw,pitch,eye=meta
        key,j=label.rsplit('_',1)
        assert j==str(i%8) and m[0]==label and key in MARKS
        state=state=='true'
        assert state==(('10010110'[i%8]=='1')^(i//8%2==1))
        if not state:assert int(pixels)==0
        if key=='glow' and state:assert int(pixels)>=150
        cam=view(tag,key)
        assert abs(math.remainder(float(yaw)-cam['yaw'],360))<.021 and abs(float(pitch)-cam['pitch'])<.021
        assert math.dist(cam['eye'],list(map(float,eye.split(','))))<.01
        n,fps,med,p95,peak=map(float,m[1:])
        assert 1.04<n/fps<2.1 and n>10 and med<=p95<=peak
        records.setdefault(key,dict(camera=cam,windows=[]))['windows'].append(dict(
            lit=state,pixels=int(pixels),frames=int(n),fps=fps,median=med,p95=p95,peak=peak,wall=int(ns)*1.e-9))
    assert set(records)==set(MARKS)
    def rate(rows):return sum(r['frames'] for r in rows)/sum(r['frames']/r['fps'] for r in rows)
    def summary(windows):
        halves=[[r for r in windows if r['lit']==b] for b in (False,True)]
        off,on=map(rate,halves)
        assert len(windows)==2*len(halves[0])==2*len(halves[1])
        out=dict(fpsOff=round(off,2),fpsOn=round(on,2),frames=sum(r['frames'] for r in windows))
        for name,rows in zip(('Off','On'),halves):
            out['median'+name]=round(stats.median(r['median'] for r in rows),3)
            out['p95'+name]=round(stats.median(r['p95'] for r in rows),3)
        difference=[]
        for a,b in zip(windows[::2],windows[1::2]):
            assert a['lit']!=b['lit']
            difference.append((a['median']-b['median'])*(1 if a['lit'] else -1))
        out['pairedMedianChangeMs']=round(stats.median(difference),3)
        return out
    for name in MARKS:
        item=records[name]
        assert len(item['windows'])==8
        pairs[name]=summary(item['windows'])
        print(name,pairs[name]['fpsOff'],pairs[name]['fpsOn'],pairs[name]['pairedMedianChangeMs'])
    samples=[list(map(int,l.split(','))) for l in (LAB/(tag+'.metrics.csv')).read_text('ascii').splitlines()]
    assert len(samples)>40
    total=summary([r for item in records.values() for r in item['windows']])
    out=dict(tag=tag,sha256=sha(LAB/(tag+'.log')),profile=profile,shots=records,summary=pairs,total=total,
        unit='ms',otherClients=samples,peakOthers=max(j for _,j in samples),
        design='4 pairs in each stationary scene, ABBA BAAB or its inverse. Each window has 10 untimed ticks including a same-frame readback and 29 timed ticks. The off condition detaches only the scatter listener. Each p95 summary is the median of window p95 values.')
    (LAB/'verified'/(tag+'.json')).write_text(json.dumps(out,indent=2)+'\n','ascii')
    print('PASS 72 timed intervals, 36 camera-matched pairs.',total,'Competing clients',out['peakOthers'])
    return out
if __name__=='__main__':sample(sys.argv[1])
