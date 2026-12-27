from grid import *
import heapq,functools
def graph():
    blocked=np.array([v in ('barrier','bluetrace:decor_hull','water','lava','chain','wall_torch','spruce_fence','oak_fence','iron_bars','lantern','cobweb') for v in types])[a]
    stand=clear & np.roll(clear,-1,axis=0)&~np.roll(clear|blocked,1,axis=0)
    stand[:25]=False;stand[140:]=False
    stand[:,:23]=False;stand[:,352:]=False
    stand[:,:,:38]=False;stand[:,:,438:]=False
    for key,x,y,z,kind,_,axis,*_ in csv.reader((BASE/'hooks.csv').read_text().splitlines()):
        if kind!='gate':continue
        for d in (-1,0,1):
            X,Y,Z=int(x)+(d if axis=='z' else 0)-3744,int(y)-32,int(z)+(d if axis=='x' else 0)+320
            stand[Y,Z,X]=True
            clear[Y:Y+3,Z,X]=True
    yy,zz,xx=np.nonzero(stand)
    return set(zip(map(int,xx+3744),map(int,yy+32),map(int,zz-320)))
walk=graph()
def near(pt):
    if tuple(pt) in walk:return tuple(pt)
    return min(walk,key=lambda p:math.dist(p,pt))
def route(start,goal):
    goal=near(goal);start=near(start)
    q=[(0,0,start)];prev={start:None};cost={start:0}
    while q:
        _,c,p=heapq.heappop(q)
        if p==goal:
            r=[]
            while p:r.append(p);p=prev[p]
            return r[::-1]
        if cost[p]<c:continue
        x,y,z=p
        for X,Z in [(x+1,z),(x-1,z),(x,z-1),(x,z+1)]:
            for Y in (y,y-1,y+1):
                k=X,Y,Z
                if k not in walk:continue
                if Y>y and not free(x,y+2,z) or Y<y and not free(X,y+1,Z):continue
                risk=sum((u,Y,v) not in walk for u,v in [(X+1,Z),(X-1,Z),(X,Z-1),(X,Z+1)])
                extra=0 if risk==0 else .45 if risk==1 else 1.4
                d=c+1+extra+abs(Y-y)*.25
                if d>=cost.get(k,1e9):continue
                cost[k]=d;prev[k]=p
                heapq.heappush(q,(d+abs(X-goal[0])+abs(Z-goal[2]),d,k))
    return []
def corners(r):
    return [p for i,p in enumerate(r) if i in (0,len(r)-1) or tuple(b-a for a,b in zip(r[i-1],p))!=tuple(b-a for a,b in zip(p,r[i+1]))]
if __name__=='__main__':
    print('nodes',len(walk))
    for k in ('A1 A2 A3 A4 A5 A6 B1 B2 B3 B6 B7 B4 B5 B8 C1 C2 C3 C4 C6 C5 C7 D1 D2 D3 D5 D4 D6 D7 D8 E1 E2 E3','A3 A5','B1 B7','C2 C6','D2 D4','D5 D6'):
        names=k.split()
        for u,v in zip(names,names[1:]):
            p=route(points[u],points[v]);print(u,v,len(p),corners(p)[:9])
