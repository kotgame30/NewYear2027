from common import *
import numpy as np,csv,math
data=np.load(RUN/'before/blocks.npz')
a=data['a'];pal=list(data['p'])
types=[s.split('[')[0] for s in pal]
clear=np.array([v in ('air','light','snow','cave_air','lever','wall_torch','fern','short_grass','tall_grass','rail','glow_lichen') for v in types])[a]
def at(x,y,z):return types[a[y-32,z+320,x-3744]]
def free(x,y,z):return clear[y-32,z+320,x-3744]
def column(x,y,z):return ''.join('.' if free(x,k,z) else '#' for k in range(y-1,y+13))
points=json.loads((HERE.parents[1]/'31-lynx-fjord/data/points.json').read_text())
mobs=list(csv.reader((BASE/'mobspots.csv').read_text().splitlines()))
def survey():
    facing='N N N W N E E N S E N S W N W W W W N W E E N N E E E N S S S W'.split()
    output=[]
    for (name,(x,y,z)),dir in zip(points.items(),facing):
        dx,dz=dict(N=(0,-1),W=(-1,0),E=(1,0),S=(0,1))[dir]
        yaw=dict(N=180,W=90,E=-90,S=0)[dir]
        candidates=[]
        for i in range(-10,1):
            for j in range(-4,5):
                for h in range(1,6):
                    sx=x+i*dx-j*dz;sz=z+i*dz+j*dx
                    if not free(sx,y+h,sz):continue
                    score=-abs(i+7)-abs(h-3)*2-abs(j)*.5
                    for d in range(1,9):
                        if not free(sx+dx*d,y+h,sz+dz*d):break
                        score+=1.8
                    candidates.append((score,sx,y+h,sz))
        _,sx,sy,sz=max(candidates)
        output.append(f'{name},{sx+.5},{sy-1.12:.2f},{sz+.5},{yaw},10')
        print(name,dir,column(x,y,z),at(x,y-1,z),sx,sy,sz,','.join(f'{r[1]}@{r[0][5:]}' for r in mobs if math.dist((x,y,z),list(map(float,r[2:])))<13))
    (HERE/'shots.csv').write_text('\n'.join(output)+'\n','utf8')
if __name__=='__main__':survey()
