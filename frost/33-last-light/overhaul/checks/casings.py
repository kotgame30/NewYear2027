"""Check actual triangle crossings of added decor and every legacy modelled light.
Touching edges and coplanar seats are allowed. Complements the solid bulb tests in lamps_clear.
"""
import json,sys,math
from pathlib import Path as P
from zipfile import ZipFile
from collections import Counter
import numpy as np
sys.path.insert(0,str(P(__file__).parent.resolve().parent))
from checks.clearance import bank
lights={'workshop_lamp','oven_lamp','chandelier','nightpost','sconce'}

def spans(arr):
    return arr.min(1),arr.max(1)
def tris(quads):
    a=quads[:,[0,1,2,2,3,0],:].reshape(-1,3,3)
    return a[np.linalg.norm(np.cross(a[:,1]-a[:,0],a[:,2]-a[:,0]),axis=1)>1e-8]

def pierce(lines,faces):
    # Three directed edges of triangle A against the interior of B.
    if not len(lines):return None
    d1=faces[:,1]-faces[:,0];d2=faces[:,2]-faces[:,0]
    dot=lambda a,b:np.sum(a*b,1)
    for k in range(3):
        v=lines[:,k];ray=lines[:,(k+1)%3]-v
        p=np.cross(ray,d2)
        det=dot(d1,p)
        inv=np.divide(1.,det,out=np.zeros_like(det),where=np.abs(det)>1.e-10)
        s=v-faces[:,0];u=inv*dot(s,p)
        q=np.cross(s,d1);w=inv*dot(ray,q);t=inv*dot(d2,q)
        e=.00004
        ids=np.where((u>e)&(w>e)&(u+w<1-e)&(t>e)&(t<1-e))[0]
        if ids.size:
            i=ids[0]
            return (v[i]+ray[i]*t[i]).round(6).tolist()
    return None

def hit(a,b):
    v=tris(a);w=tris(b)
    l,r=spans(v);x,y=spans(w)
    mask=np.all((r>=x.min(0))&(l<=y.max(0)),1)
    v,l,r=v[mask],l[mask],r[mask]
    for j in range(0,len(v),96):
        i,k=np.nonzero(np.all((r[j:j+96,None,:]>=x)&(l[j:j+96,None,:]<=y),axis=2))
        if not len(k):continue
        point=pierce(v[j+i],w[k]) or pierce(w[k],v[j+i])
        if point:return point
    return None

def run(folder):
    with ZipFile(folder/'FrostLastLightDecor.jar') as f:
        path='assets/fwlastlightdecor/'
        models=bank(f.read(path+'north.bin'))
        rows=f.read(path+'placements.csv').decode('utf-8-sig').splitlines()
    lamps=[];work=[]
    for row in rows:
        key,name,x,y,z,yaw,flag,alt,motion,scale=(row.split(',')+['']*4)[:10]
        if name not in lights and not name.startswith('d03_'):continue
        x,y,z=map(float,(x,y,z))
        if name=='d03_spruce' and 65<=y<66 and math.hypot(x-2168.5,z+2831.5)<28:
            x+=math.copysign(.345,x-2168.5);z+=math.copysign(.345,z+2831.5)
        angle=math.radians(float(yaw));c,s=math.cos(angle),math.sin(angle)
        mat=np.array([[c,0,s],[0,1,0],[-s,0,c]])*float(scale or 1)
        for part in [name]+([alt] if alt not in ('','-') else []):
            mesh=models[part]@mat+[x,y,z]
            a=mesh.reshape(-1,3)
            table=lamps if name in lights else work
            table.append((key,part,mesh,a.min(0),a.max(0)))
    left=np.array([v[3] for v in lamps]);right=np.array([v[4] for v in lamps])
    hits=[];broad=0
    assert len(lamps)==279
    for key,name,geo,low,high in work:
        for i in np.where(np.all((right>=low)&(left<=high),1))[0]:
            broad+=1
            id0,name0,target,_,_=lamps[i]
            p=hit(geo,target)
            if p:hits.append(dict(key=key,name=name,lamp=id0,type=name0,point=p))
    return dict(count=len(lamps),models=len(work),pairs=broad,crossings=hits)

if __name__=='__main__':
    r=run(P(sys.argv[1]))
    print(r['count'],r['models'],r['pairs'],len(r['crossings']))
    print(Counter((z['name'],z['type']) for z in r['crossings']))
    for v in r['crossings'][:16]:print(*v.values())
    if len(sys.argv)>2:P(sys.argv[2]).write_text(json.dumps(r,indent=2)+'\n','utf8')
    if '--strict' in sys.argv:assert not r['crossings']
