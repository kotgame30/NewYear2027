"""Measure the actual IHandRenderer silhouette, including both arms, with the world keyed out. QA only."""
from build import *
import numpy as np
from PIL import Image
def measure(p):
    a=np.asarray(Image.open(p).convert('RGB'))
    h,w,_=a.shape
    # Green here is a uniform post-world render target and is never the color of a glove.
    mask=(a[:,:,1]!=255)|(a[:,:,2]!=0)|(a[:,:,0]!=0)
    y,x=mask.nonzero()
    assert len(x)>0 and mask.mean()<.88,p
    nx=(x+.5-w/2)/h;ny=(y+.5-h/2)/h
    radius=(nx*nx+ny*ny).min()**.5
    main=((np.abs(nx)<.145)&(np.abs(ny)<.155)).sum()/(.29*.31*h*h)
    central=((np.abs(nx)<.09)&(np.abs(ny)<.14)).sum()/(.18*.28*h*h)
    return dict(pct=round(float(mask.mean()*100),2),distance=round(float(radius*100),2),
                target=round(float(main*100),2),cross=round(float(central*100),2),width=w,height=h)
def review(job,report=True):
    r=stage/'tests'/job; shots=r/'screenshots'
    masks={p.stem:measure(p) for p in sorted(shots.glob('*.png'))}
    data={}
    for i in range(1,23):
        if 'idle-'+str(i) not in masks:continue
        row=masks['idle-'+str(i)];data[i]=row
        key='pose-'+str(i)+'-'
        arc=[v for n,v in masks.items()if n.startswith(key) and (i not in (7,20,5) or int(n[len(key):])%2==0)]
        worst=max([row,*arc],key=lambda x:x['pct'])
        if report:print(f"{i:2}  {row['pct']:5.2f}  {row['distance']:5.2f}  {row['target']:5.2f}  {row['cross']:5.2f}   max {worst['pct']:5.2f}   touch {sum(v['distance']<3. for v in arc)}")
    record(r/'space.json',dict(kit=js(r/'input.json')['assets'],masks=masks))
    return data
if __name__=='__main__':
    for job in sys.argv[1:]:
        data=review(job)
        print(job,'items',len(data),'average',round(sum(v['pct']for v in data.values())/len(data),2))
