"""Conservative sweep of render-only carpentry against walking paths.
World uses X, Y, northing, and cell centers. Mesh rotations match Scenery.draw.
This checks graphical intrusion in addition to the live VoxelShape and hit-ray checks.
"""
from survey import *
from route import balcony
from loom import BUNDLE
from math import cos,sin,pi
def parts(source=None):
    with (source or BUNDLE/'acts.bin').open('rb') as f:
        def read(pattern):
            fmt='>'+pattern
            return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        magic,sets=read('IH')
        assert magic==0x53544733
        for g in range(sets):
            x,y,d,n=read('hhhH')
            for i in range(n):
                vals=read('10fBBH')
                boxes=np.asarray([read('6fBB') for _ in range(vals[-1])])
                yield (x,y,d),i,vals,boxes
        assert not f.read(1)
def transform(anchor,params,t):
    x,y,d,yaw,roll,pitch,amount,period,phase,scale,mode,cue,n=params
    osc=sin(2*pi*t)
    mode=mode&31
    amp=1
    if mode in (18,20):
        u=amount*(osc if mode==18 else 2*t-1)
        x+=u*cos(math.radians(yaw))
        d-=u*sin(math.radians(yaw))
    if mode==19:y+=amount*(2*t-1)
    if mode==21:y+=t*21
    if mode==22:amp=amount-t*21
    if mode==23:roll+=t*21*amount
    if mode==1:roll+=osc*amount
    if mode==2:yaw+=osc*amount
    if mode in (3,5,6,12):roll+=t*amount
    if mode==7:y+=osc*amount
    if mode==8:amp+=osc*amount
    if mode==9:d+=(6*t-3)*amount
    if mode==10:roll+=((3*t) if anchor==(97,3,78) else (6*t-3))*amount
    if mode==11:y+=(6*t-3)*amount
    if mode==13:
        x+=amount*osc;y+=.027*sin(4*pi*t);roll+=6.2*sin(6*pi*t)
    if mode==15:y-=amount*sin(pi*t)
    if mode in (16,17):
        yaw+=amount*(-11.5+15.5*osc)
        if mode==17:pitch+=-3.5+22.5*cos(2*pi*t)
    u,v,w=np.deg2rad([yaw,roll,pitch])
    yy=np.array([[cos(u),0,sin(u)],[0,1,0],[-sin(u),0,cos(u)]])
    rr=np.array([[cos(v),-sin(v),0],[sin(v),cos(v),0],[0,0,1]])
    pp=np.array([[1,0,0],[0,cos(w),-sin(w)],[0,sin(w),cos(w)]])
    m=np.diag([1,amp,-1])@yy@rr@pp*scale
    center=np.array(anchor)+[x,y,-d]
    return center,m
def inspect():
    from boxwalk import deck,floor
    platform={(x,floor(d),d) for x,d in deck()}
    points=sorted(path|platform|set(balcony('stone'))|set(balcony('low'))|{(0,68+max(0,(k-7)//2),-k) for k in range(7,16)})
    paths=np.asarray(points)
    cells=collections.Counter()
    records=[]
    total=0
    for anchor,i,params,boxes in parts():
        n=len(boxes);total+=n
        center=(boxes[:,:3]+boxes[:,3:6])*.5
        radii=(boxes[:,3:6]-boxes[:,:3])*.5
        for t in (np.arange(13)/12 if params[10]&31 else (0,)):
            pos,m=transform(anchor,params,t)
            c=center@m.T+pos
            r=radii@abs(m).T
            lower=(c-r).min(0)-[.3,1.82,.3]
            upper=(c+r).max(0)+[.3,-.05,.3]
            pid=np.where(((paths>lower)&(paths<upper)).all(1))[0]
            if not len(pid):continue
            for index in pid:
                target=paths[index]+[0,.93,0]
                mask=(abs(c-target)<r+[.3,.88,.3]).all(1)
                if mask.any():
                    cells[points[index]]+=1
                    records.append((points[index],anchor,i,params[10],round(t,3),np.flatnonzero(mask)[0].item(),
                                    c[mask][0].round(2).tolist(),r[mask][0].round(2).tolist()))
            if records and records[-1][1:3]==(anchor,i):break
    print('Route sweep',total,'cuboids',len(points),'cells',len(cells),'potential contacts')
    for rec in records[:40]:print(*rec)
    return cells
if __name__=='__main__':
    if inspect():raise SystemExit('Walkway intrusion')
