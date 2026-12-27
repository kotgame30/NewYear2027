"""Check new non-lamp geometry against the original lamp casings and luminous inserts.
Uses the original, in-place W11 block states, then SAT on every nearby rest-pose quad.
"""
import sys, math, io, json
from pathlib import Path as P
from collections import Counter
import numpy as np
from zipfile import ZipFile
here=P(__file__).parent.resolve()
sys.path.insert(0,str(here.parent))
from audit import chunks
from lanterns import belongs
from checks.clearance import bank,overlap

def blocks(rt):
    for chunk in chunks(rt/'Frost1211'):
        for section in chunk['sections']:
            states=section.get('block_states')
            if not states:continue
            pal=states['palette']
            lights={i for i,b in enumerate(pal) if str(b['Name']) in ('minecraft:lantern','minecraft:soul_lantern')}
            if not lights:continue
            bits=max(4,(len(pal)-1).bit_length());width=64//bits
            data=list(map(int,states.get('data',[])))
            for i in range(4096):
                entry=(data[i//width]>>(bits*(i%width)))&((1<<bits)-1) if data else 0
                if entry not in lights:continue
                x=int(chunk['xPos'])*16+i%16
                y=int(section['Y'])*16+i//256
                z=int(chunk['zPos'])*16+i//16%16
                if belongs(x,y,z):
                    hang=str(pal[entry]['Properties']['hanging'])=='true'
                    yield x,y,z,hang

def glass(raw):
    f=io.BytesIO(raw)
    def n():return int.from_bytes(f.read(4),'big')
    def key():return f.read(int.from_bytes(f.read(2),'big')).decode()
    def data(k):return np.frombuffer(f.read(k*4),'>f').astype(np.float64)
    assert f.read(4)==b'NTH1'
    models={}
    for i in range(n()):
        name=key()
        parts=[(key(),data(n()*24).reshape(-1,24)) for _ in range(n())]
        rest=data(12*len(parts)).reshape(-1,3,4)
        if name in ('workshop_lamp','oven_lamp','chandelier','nightpost','sconce','dome_lantern'):
            lit=[]
            for (part,q),r in zip(parts,rest):
                qs=q[q[:,3]==1,4:].reshape(-1,12*4,5)[:,:,:3]
                lit.extend(qs@r[:,:3].T+r[:,3])
            models[name]=lit
        for _ in range(n()):
            key();f.seek(4*12*len(parts)*n(),1)
        data(6)
    return models

def run(rt,mods):
    with ZipFile(mods/'FrostLastLightDecor.jar') as f:
        prefix='assets/fwlastlightdecor/'
        raw=f.read(prefix+'north.bin')
        models=bank(raw)
        bulbs=glass(raw)
        lines=f.read(prefix+'placements.csv').decode('utf-8-sig').splitlines()
    labels=[];centers=[];half=[]
    native=list(blocks(rt))
    for x,y,z,hang in native:
        # Standing lamp bottom at Y+0, hanging lamp at Y+1/16.
        o=np.array([x+.5,y+int(hang)/16,z+.5])
        for name,c,r in [('globe',3.5,(3,3.5,3)),('cap',8,(2,1,2))]:
            labels.append(f'{name} {x} {y} {z}')
            centers.append(o+[0,c/16,0]);half.append(np.array(r)/16-.0001)
    count=0;fixtures=0;parts=[]
    for row in lines:
        key,name,x,y,z,yaw,flag,alt,motion,scale=(row.split(',')+['']*4)[:10]
        if name not in bulbs and not name.startswith('d03_'):continue
        x,y,z=map(float,(x,y,z))
        if name=='d03_spruce' and 65<=y<66 and math.hypot(x-2168.5,z+2831.5)<28:
            x+=math.copysign(.345,x-2168.5);z+=math.copysign(.345,z+2831.5)
        angle=math.radians(float(yaw));c,s=math.cos(angle),math.sin(angle)
        mat=np.array([[c,0,s],[0,1,0],[-s,0,c]])*float(scale or 1)
        if name in bulbs:
            if name=='dome_lantern':
                assert not bulbs[name]
                continue
            assert len(bulbs[name])==(5 if name=='chandelier' else 1)
            fixtures+=1
            for i,points in enumerate(bulbs[name]):
                a=points@mat+[x,y,z]
                lo,hi=a.min(0),a.max(0)
                count+=1
                labels.append(f'{name} {key} {i}')
                centers.append((lo+hi)*.5);half.append((hi-lo)*.5-.0001)
        else:
            for n in [name]+([alt] if alt and alt!='-' else []):
                parts.append((key,n,mat,[x,y,z]))
    assert len(native)==393 and fixtures==279 and count==443
    at=np.array(centers);radius=np.array(half)
    hits=[]
    for key,name,mat,o in parts:
        mesh=models[name]@mat+o
        flat=mesh.reshape(-1,3)
        ids=np.where(np.all((at+radius>=flat.min(0))&(at-radius<=flat.max(0)),1))[0]
        if not ids.size:continue
        for i in ids[overlap(mesh,at[ids],radius[ids])]:
            hits.append((name,key,labels[i],at[i].round(4).tolist(),o))
    return dict(native=len(native),fixtures=fixtures,inserts=count,placements=len(parts),hits=hits)

if __name__=='__main__':
    report=run(P(sys.argv[1]),P(sys.argv[2]))
    if len(sys.argv)>3 and not sys.argv[3].startswith('--'):P(sys.argv[3]).write_text(json.dumps(report,indent=2)+'\n','utf8')
    print({k:v if k!='hits' else len(v) for k,v in report.items()})
    print(Counter(r[0] for r in report['hits']))
    for r in report['hits'][:34]:print(*r)
    if '--strict' in sys.argv:assert not report['hits']
