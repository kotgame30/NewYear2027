"""Terrain fit for the 0.9.13 southwest ridge. All design coordinates are at the feet."""
import json, math, random
import numpy as np
from scipy import ndimage as nd
from scan import X0,Z0,COUNT
from anvil import *
D=Path(__file__).resolve().parents[1]
SITE=json.loads((D/'design/site.json').read_text('utf8'))
X,Y,Z=SITE['origin']
SIZE=16*COUNT
WINDOW=np.s_[Z-288-Z0:Z+256-Z0,X-256-X0:X+304-X0]
def smooth(t):
    v=np.clip(t,0,1)
    return v*v*(3-2*v)
def grid(x,z):
    return int(z)-Z0,int(x)-X0
def gauss(x,z,cx,cz,w,h,ang=0):
    a=math.cos(ang);b=math.sin(ang)
    u=x-cx;v=z-cz
    return np.exp(-(((u*a+v*b)/w)**2+((u*b-v*a)/h)**2))
def trail():
    # A saddle path from the east bank. Switchbacks turn only on level landings.
    # Each entry gives the central block and height at the top of the tread.
    way=[(26,875,160),(26,889,154),(55,889,136),(55,901,131),
         (81,901,116),(81,882,106),(105,882,95),(105,862,89),
         (133,862,81),(133,850,80),(153,850,79),(153,862,78),(166,862,78)]
    result=[]
    for (x,z,y),(x1,z1,y1) in zip(way,way[1:]):
        n=abs(x-x1)+abs(z-z1)
        assert not (x!=x1 and z!=z1) and n>=abs(y1-y)+6
        dx,dz=(x1-x)//n,(z1-z)//n
        for i in range(n):
            steps=round(max(0,min(i-3,n-6))*(y-y1)/(n-6))
            result.append((x+i*dx,z+i*dz,y-steps,dx,dz))
    result.append((*way[-1],1,0))
    return result

def slope_envelope(floor,rate):
    """Max-plus distance transform. Rounds off sharp room outlines on the mountainside."""
    s=floor.copy().astype(float)
    for a in (s,s.T):
        t=np.arange(a.shape[0])[:,None]*rate
        a[:]=np.maximum.accumulate(a+t,0)-t
        a[:]=np.maximum.accumulate((a-t)[::-1],0)[::-1]+t
    return s
class Sculpt:
    def __init__(self,cache):
        self.cache=Path(cache)
        self.natural=np.load(self.cache/'ground.npy',mmap_mode='r')
        self.original=json.loads((self.cache/'ground.json').read_text('utf8'))
        self.palette=Palette(self.original['labels'])
        self.b=self.palette.id
        self.design=json.loads((D/'design/design.json').read_text('utf8'))
        self.map=np.array([self.b(v) for v in self.design['labels']],np.uint16)
        with np.load(D/'design/sanctuary.npz')as q:
            self.lo=q['low'];self.hi=q['high'];self.cave=q['core'];self.switches=q['switches']
        self.active=self.hi>=self.lo
        self.floor0=np.load(self.cache/'top.npy')
        self.blocks=self.natural.copy()
        self.path=trail()
        self.stones_at=[(22,884,-1),(46,885,1),(59,897,-1),(75,905,1),(85,889,-1),(99,878,1),
                        (110,866,-1),(125,866,1),(139,846,1),(157,858,-1),(163,866,1)]
        self.rng=random.Random(31017)
        self.z,self.x=np.mgrid[Z0:Z0+SIZE,X0:X0+SIZE]
        self.rh=np.zeros((SIZE,SIZE),np.int16)
        self.lucky=[]
        self.changes=[]
    def plan(self):
        z,x=self.z,self.x
        base=self.floor0
        # The mount is tied to two existing spurs and the river bend. The lower
        # eastern half (archives, trial and lake) remains entirely underground.
        top=np.full(base.shape,-90,dtype=np.int16)
        top[WINDOW]=np.where(self.active,np.minimum(self.hi,190)+Y+7,-90)
        grove=self.hi>=230
        self.grove=grove
        qx=x-X;qz=z-Z
        lip=np.hypot(qx/29,(qz-102)/31)
        fixed=(lip<.84)&(qz<=122)
        self.fixed=fixed
        # Required uninterrupted cover over vaults. Above the tree keep original top.
        overhead=(top>0)&~fixed
        roof=np.where(overhead,top,0)
        roof[WINDOW][grove]=np.minimum(roof[WINDOW][grove],157)
        roof[fixed]=160
        waves=2.3*np.sin(.132*x+.036*z)+1.55*np.sin(.271*z+.147*x)+2.7*np.sin(.138*z-.094*x)
        waves+=.74*np.cos(.55*x+.29*z)+.61*np.sin(.29*x-.58*z)
        broad=slope_envelope(roof,1.10)
        rounded=nd.gaussian_filter(broad,6)
        height=np.maximum(roof+1,np.maximum(broad-3,rounded+6)+waves)
        # Angled, overlapping summits: west fault, river bluffs and the split crown.
        for args in [(-83,703,101,47,.66,118),(-134,631,65,56,-.1,97),
                     (-9,692,63,40,-.48,102),(46,785,64,98,-.31,114),
                     (6,816,44,65,-.31,78),(118,791,65,62,.32,34),
                     (-29,592,72,48,-.58,64),(-40,789,59,46,-.38,62)]:
            v=gauss(x,z,*args[:-1])
            height=np.maximum(height,(65+args[-1]*v+waves)*smooth(v/.16))
        # Preserve these buildings and the pass with their original approaches.
        clear=np.minimum.reduce([np.hypot(x-a,z-b) for a,b in
                                [(98,533),(-277,634),(165,550),(244,852),(84,982),(-201,408)]])
        height=base+(height-base)*smooth((clear-21)/32)
        height=np.maximum(height,np.where(overhead,roof,0))
        w=smooth((height-base-1)/13)
        h=base+np.maximum(0,(height-base)*w)
        h=np.maximum(h,np.where(overhead,roof,0))
        # Preserve the hidden threshold and blend its lip into the fir slope.
        old=self.cave
        idx=[i for i,k in enumerate(self.design['labels']) if k in ('dirt','snow_block','#icecap') or k.startswith('#floe')]
        mask=np.isin(old[212:260],idx)
        top0=223-np.argmax(mask[::-1],axis=0)+Y
        lip0=np.where(mask.any(0),top0,160)
        # No model or trunk is used as a surface sample.
        lip0=np.where((lip0>183)|(lip0<155),160,lip0)
        w0=smooth((lip[WINDOW]-.70)/.70)
        h[WINDOW]=np.where((lip[WINDOW]<1.4)&(qz[WINDOW]<131),h[WINDOW]*w0+(1-w0)*lip0,h[WINDOW])
        h=np.maximum(h,np.where(overhead,roof-1,0))
        # Side slopes of the switchback. One smooth road surface even at corners.
        for a,b,t,_,_ in self.path:self.rh[grid(a,b)]=t-1
        self.dist,near=nd.distance_transform_edt(self.rh==0,return_indices=True)
        road=self.rh[tuple(near)]
        shoulders=nd.gaussian_filter(slope_envelope(np.where(self.rh==0,-90,self.rh),1.25),3)
        h=np.maximum(h,shoulders-1.6+waves*.42)
        w=smooth((22-self.dist)/19)*np.maximum(smooth((qz-116)/7),smooth((x-47)/18))*smooth((177-x)/8)
        h=h*(1-w)+road*w
        # Remove unnatural small discontinuities at the toe and fractured tree.
        h=np.where((height<63)&(shoulders<63)&~overhead,base,h)
        h=np.maximum(h,np.where(overhead&(qz<119),roof-1,-65))
        # A low first vault curves under the lip. Its roof must not be sacrificed
        # while blending out the original exterior above it.
        self.vault=(qz[WINDOW]<=90)&(np.abs(qx[WINDOW])<=30)&grove
        h[WINDOW][self.vault & ~fixed[WINDOW]]=np.maximum(h[WINDOW][self.vault & ~fixed[WINDOW]],166)
        # Keep the new path between the two spurs, without cutting a vertical trench.
        cap=-slope_envelope(np.where(self.rh>0,-self.rh,-900),1.46)
        trim=smooth((x-52)/22)*smooth((49-self.dist)/19)
        h-=trim*np.maximum(0,h-cap-1.6-waves*.19)
        h=np.rint(h).astype(np.int16)
        h[WINDOW][fixed[WINDOW]]=lip0[fixed[WINDOW]]
        # The previous distance field picked the nearest stair even between two
        # flights. A jump on a Voronoi boundary left a sheer seam on every turn.
        # Blend the two banks first, then fit a shoulder of snow-covered scree
        # to both the clearing and the true edges of the treads.
        path_mask=self.dist<=2.4
        h[path_mask]=road[path_mask]
        edge=nd.distance_transform_edt(~fixed)
        zone=smooth((45-self.dist)/20)*smooth((x+33)/24)*smooth((191-x)/19)
        blend=zone*smooth((self.dist-2.36)/3.4)
        locks=fixed | path_mask
        cap0=nd.median_filter(h,3)
        cap0[path_mask]=road[path_mask]
        raised=slope_envelope(np.where(locks,cap0,-500),1.71)
        lowered=-slope_envelope(np.where(locks,-cap0,-500),1.60)
        sm=h.astype(float)
        # Keep a softly scalloped profile at large distance with occasional
        # saddles and shelves for tree clusters further up the snowy ridge.
        ripple=.55*np.sin(.39*x+.21*z)+.51*np.sin(.49*z-.22*x)+.3*np.sin(.96*x-.35*z)
        for radius in (3.4,2.1,1.3):
            hill=nd.gaussian_filter(sm,radius)
            hill=np.minimum(lowered,np.maximum(raised,hill))
            sm=np.where(locks,h,sm+(hill-sm)*np.maximum(zone,smooth((15-edge)/8)))
        sm+=ripple*blend*smooth((edge-.5)/4)
        # At the rim of the exterior snapshot, 'hi' includes air up to the
        # treetops. Only stone above the first vault needs a minimum elevation.
        protected=overhead.copy()
        protected[WINDOW]&=~grove
        sm=np.where(zone>0,np.maximum(sm,np.where(protected&(qz<119),roof-1,-65)),sm)
        rim=smooth((24-edge)/13)*smooth((qz-86)/12)
        sm+=rim*(nd.gaussian_filter(sm,3.8)+.82*ripple-sm)
        sm=np.where(locks,h,sm)
        sm=np.where(zone>.8,np.minimum(sm,lowered+.25),sm)
        sm[fixed]=h[fixed]
        sm[WINDOW][self.vault & ~fixed[WINDOW]]=np.maximum(sm[WINDOW][self.vault & ~fixed[WINDOW]],166)
        h=np.rint(sm).astype(np.int16)
        h[path_mask]=road[path_mask]
        self.new=h
        self.touched=((abs(h-base)>0)&~fixed)|path_mask
        self.touched|=fixed
        self.grade=nd.maximum_filter(h,3).astype(float)-nd.minimum_filter(h,3)
        self.grade[fixed]=0
        assert not np.any((clear<18)&self.touched)
        assert not self.touched[:6].any() and not self.touched[-6:].any() and not self.touched[:,:6].any() and not self.touched[:,-6:].any()
    def write_caves(self):
        # Work only in a footprint with an enclosing five-block shell. Preserve surrounding veins.
        M=self.blocks[(slice(None),)+WINDOW]
        for y in range(-36,244):
            take=self.active & (self.lo<=y)&(self.hi>=y)
            if y>=167:
                # The outer plateau of the demo is never pasted. Crown only in its actual clearing.
                subsurface=(~self.grove | (self.vault & (y<=187))) & (self.new[WINDOW]>=y+Y+2)
                take &= self.fixed[WINDOW] | subsurface
            if y>=150:
                take &= (~self.grove | self.fixed[WINDOW] | (self.new[WINDOW]>=y+Y+2))
            if y>=161:
                take &= ~((self.dist[WINDOW]<4)&(self.z[WINDOW]>Z+122))
            M[y+Y+64][take]=self.map[self.cave[y+36][take]]
        M[2][self.switches]=self.b('#pulse[beat=0]')
        # Beacons are at absolute build bottom. No game rules or dimension generator changes.
        full=np.zeros_like(self.touched)
        full[WINDOW]=self.active
        for z,x in np.argwhere(full.reshape(COUNT,16,COUNT,16).any((1,3))):
            self.blocks[0,z*16,x*16]=self.b('#sentinel')
        # The activation strips live below the natural bedrock cap.
    def sculpt(self):
        r=self.rng;B=self.b;mat=self.blocks
        rock=B('stone');andesite=B('andesite');dirt=B('dirt');snow=B('snow_block')
        drift=[B(f'snow[layers={i}]') for i in (1,1,1,2,2,3)]
        shale=B('windswept:shale');slate=B('deepslate[axis=y]')
        gravel=B('gravel');tuff=B('tuff')
        # Regions outside this mask are untouched, including the texture of the original river.
        for a,b in np.argwhere(self.touched):
            col=mat[:,a,b]
            y=int(self.new[a,b])+64
            old=int(self.floor0[a,b])+64
            x=b+X0;z=a+Z0
            if self.fixed[a,b]:
                y=Y+173+64
            col[min(old-2,y-2):y]=rock
            col[y+1:]=0
            cliff=self.grade[a,b]>4 or self.grade[a,b]>2 and r.random()<.54
            f=math.sin(x*.076+z*.13)+math.sin(.167*x-.071*z)
            vein=tuff if f>.95 else andesite if f>0 else shale if f<-1.46 else rock
            col[y-r.randint(4,8):y]=vein
            if cliff and self.dist[a,b]>3 and not self.fixed[a,b]:
                col[y]=slate if y<168 and r.random()<.22 else vein
                if r.random()<.31:col[y+1]=drift[0]
            else:
                col[y-2:y]=dirt
                col[y]=snow if y>169 or r.random()<.83 else B('grass_block[snowy=true]')
                if r.random()<.85 or col[y]!=snow:col[y+1]=r.choice(drift)
    def run(self):
        self.plan()
        self.sculpt()
        self.write_caves()
        self.trees()
        self.pave()
        self.crown()
        self.luck()
        self.bounds()

    def trees(self):
        r=self.rng;B=self.b;mat=self.blocks
        # At the boundary, eliminate orphaned fragments of generated crowns. Leave
        # connected parts of the native canopy in place even across a chunk edge.
        names=self.palette.names()
        leaf=np.array([k.endswith('_leaves') for k in names])
        log=np.array([k.endswith(('_log','_wood'))for k in names])
        foliage=np.array([k in ('snow','vine','beehive') or k.endswith(('icicles','pinecone','moss_carpet')) for k in names])
        # Section-local clean-up in two height ranges. Four layers overlap.
        for bottom,stop in [(62,146),(134,224)]:
            v=mat[bottom+64:stop+64]
            ring=nd.maximum_filter(self.touched,23)
            cluster=(leaf[v]|log[v])
            pts,count=nd.label(cluster,structure=np.ones((3,3,3),np.uint8))
            valid=np.zeros(count+1,bool)
            base=mat[bottom+63:stop+63]
            ground=~(leaf[base]|log[base]|(base==0)|foliage[base])
            valid[np.unique(pts[(log[v]&ground)])]=True
            valid[pts[0].ravel()]=True
            valid[pts[-1].ravel()]=True
            valid[np.unique(pts[:,~ring])]=True
            orphan=cluster & ~valid[pts]
            v[orphan]=0
            for _ in range(3):v[(base==0) & ring & foliage[v]]=0
        # Fir groves trace the new snow line. Tighter on the sheltered eastern face.
        fir=B('spruce_log[axis=y]')
        needles=B('spruce_leaves[distance=1,persistent=true,waterlogged=false]')
        dust=B('snow[layers=1]');puff=B('snow[layers=2]')
        no=~self.touched | self.fixed | (self.dist<5.4)
        for x,z,d in self.stones_at:
            a,b=grid(x,z);no[a-3:a+4,b-3:b+4]=True
        trunks=np.zeros_like(no)
        for turn in range(5700):
            a=r.randrange(9,SIZE-9);b=r.randrange(9,SIZE-9)
            if no[a,b] or self.grade[a,b]>4 or trunks[a-4:a+5,b-4:b+5].any():continue
            y=int(self.new[a,b])+65
            density=.76+.12*math.sin(b/9)+.15*math.cos(a/6.1)+.09*math.sin((a+b)*.066)
            if r.random()>density or y>235 and r.random()<.62:continue
            H=r.randint(9,18)+(r.randint(1,7) if r.random()<.22 else 0)
            if np.count_nonzero(mat[y+3:y+H+3,a-1:a+2,b-1:b+2])>2:continue
            trunks[a,b]=True
            mat[y-1:y+H,a,b]=fir
            sway=r.random()*.65
            for d in range(1,H-2,2 if H<14 else 3):
                n=r.randint(5,8);angle=r.random()*3
                for j in range(n):
                    phi=angle+2*math.pi*j/n
                    length=round((.88+.264*d)*r.uniform(.7,1.08))
                    for i in range(1,min(6,length)+1):
                        z=a+round(math.sin(phi)*i+sway);x=b+round(math.cos(phi)*i)
                        h=y+H-d-round(i*.37)
                        for v,u in ([(0,0),(0,1),(1,0),(-1,0),(0,-1)] if i<length else [(0,0)]):
                            c=mat[:,z+v,x+u]
                            if c[h] in (0,dust,puff) and h>=int(self.new[z+v,x+u])+67:
                                c[h]=needles
                                if c[h+1]==0 and r.random()<.77:c[h+1]=dust if r.random()<.75 else puff
            mat[y+H:y+H+2,a,b]=needles
            mat[y+H+2,a,b]=dust
        self.firs=int(trunks.sum())
    def crown(self):
        # The crown is a volume. Cutting it along the imported ground boundary
        # used to leave a bisected fir at the last turn. Grow short tiered
        # boughs from actual logs crossing this seam, never from empty air.
        r=random.Random(8311)
        log=self.b('spruce_log[axis=y]')
        leaf=self.b('spruce_leaves[distance=1,persistent=true,waterlogged=false]')
        dust=self.b('snow[layers=1]');puff=self.b('snow[layers=2]')
        mask=self.fixed & (nd.distance_transform_edt(self.fixed)<5.5)
        for a,b in np.argwhere(mask):
            trunk=np.where(self.blocks[:,a,b]==log)[0]
            if len(trunk)<7:continue
            base,top=int(trunk.min()),int(trunk.max())
            for k in range(0,top-base-1,3):
                n=7+k//6;angle=r.uniform(0,math.pi)
                for j in range(n):
                    phi=angle+2*j*math.pi/n
                    length=min(7,max(2,round((1.9+.31*k)*r.uniform(.82,1.18))))
                    for t in range(1,length+1):
                        z=a+round(math.sin(phi)*t);x=b+round(math.cos(phi)*t)
                        y=top-k-round(t*.38)
                        for dz,dx in ([(0,0),(1,0),(-1,0),(0,1),(0,-1)] if t<length else [(0,0)]):
                            u,v=z+dz,x+dx
                            c=self.blocks[:,u,v]
                            if y-64 < self.new[u,v]+3 or (self.dist[u,v]<3.2 and y-64<self.new[u,v]+6):continue
                            if c[y] not in (0,dust,puff):continue
                            c[y]=leaf
                            if c[y+1]==0 and r.random()<.88:c[y+1]=r.choice([dust,dust,puff])
            c=self.blocks[:,a,b]
            if c[top+1]==0:
                c[top+1]=leaf
                if c[top+2]==0:c[top+2]=dust
    def pave(self):
        r=self.rng;B=self.b;M=self.blocks
        stairs={d:B('stone_brick_stairs[facing='+name+',half=bottom,shape=straight,waterlogged=false]') for d,name in
                [((1,0),'west'),((0,1),'north'),((0,-1),'south'),((-1,0),'east')]}
        stair2={d:B('cobbled_deepslate_stairs[facing='+name+',half=bottom,shape=straight,waterlogged=false]') for d,name in
                [((1,0),'west'),((0,1),'north'),((0,-1),'south'),((-1,0),'east')]}
        stone=[B(k) for k in ('stone_bricks','stone_bricks','andesite','polished_andesite','cracked_stone_bricks','cobblestone')]
        slate=B('cobbled_deepslate');edge=B('deepslate_bricks')
        snow=B('snow_block');dust=B('snow[layers=1]');root=B('#root3')
        lamp=B('soul_lantern[hanging=false,waterlogged=false]')
        # The path is never a single-block floating staircase.
        for j,(x,z,y,dx,dz) in enumerate(self.path):
            stair=j+1<len(self.path) and self.path[j+1][2]<y
            for i in range(-2,3):
                a,b=grid(x+i*dz,z-i*dx)
                c=M[:,a,b]
                h=y+63
                c[h+1:h+32]=0
                c[h-4:h]=slate
                if stair:c[h]=(stairs if abs(i)<2 else stair2)[dx,dz]
                else:c[h]=r.choice(stone) if abs(i)<2 else edge
                if not stair and abs(i)==2 and r.random()<.41:c[h+1]=dust
                if abs(i)<2 and j>len(self.path)-10 and r.random()<.55:c[h]=snow
        # Fill the four outer corners left by turning a five-block-wide flight.
        for j,(x,z,y,dx,dz) in enumerate(self.path[1:],1):
            if (dx,dz)==self.path[j-1][3:]:continue
            for b in range(x-2,x+3):
                for a in range(z-2,z+3):
                    q,t=grid(b,a);h=y+63
                    M[h-4:h,q,t]=slate;M[h,q,t]=r.choice(stone);M[h+1:h+12,q,t]=0
        # Hand-set route stones. A dark cleft, blue crystal and snow-capped branch.
        self.stones=[]
        for i,(x,z,d) in enumerate(self.stones_at):
            # Twin fragments on the high turns, smaller broken ones in between.
            a,b=grid(x,z);y=int(self.new[a,b])+65
            c=M[:,a,b];side=M[:,a,b+d]
            t=(2,0,1,2,0,1,2,0,1,0,3)[i]
            c[y-4:y]=slate;c[y]=edge;c[y+1:y+t+1]=root
            c[y+t+1]=B('#rift8');c[y+t+2]=B('#slate2');c[y+t+3]=r.choice([dust,snow])
            side[y-4:y]=slate;side[y:y+max(1,t)]=B('#root2')
            side[y+max(1,t)]=B('#cross1')
            side[y+max(1,t)+1]=lamp
            if t>=2:
                for da,db in [(1,0),(-1,0),(0,-d)]:
                    if self.dist[a+da,b+db]<3:continue
                    p=M[:,a+da,b+db];w=int(self.new[a+da,b+db])+65
                    if p[w] not in (0,dust,B('snow[layers=2]'),B('snow[layers=3]')):continue
                    p[w]=r.choice([B('#root2'),B('#slate1'),B('#root3')]);p[w+1]=dust
            self.stones.append([x,y-64,z])
    def luck(self):
        # Keep each outer lucky block in its original chunk at its original X/Z.
        lookup=[i for i,k in enumerate(self.original['labels']) if k.startswith('luckygroundwork:')]
        for v in lookup:
            for t,y,x in np.argwhere(self.natural==v):
                y,x,t=map(int,(y,x,t));c=self.blocks[:,y,x]
                if int(c[t])==v:continue
                h=int(self.new[y,x])+65
                if not self.touched[y,x] or self.fixed[y,x] or self.dist[y,x]<=3:raise AssertionError((x+X0,y+Z0))
                # Avoid burying the site in the crown of a fir. Choose the closest
                # open foothold in the same chunk (the campaign indexes by chunk).
                options=[]
                for b in range(x&~15,(x&~15)+16):
                    for a in range(y&~15,(y&~15)+16):
                        if self.fixed[a,b] or self.dist[a,b]<4:continue
                        sky=int(self.new[a,b])+65
                        if self.grade[a,b]>3 or self.blocks[sky-1,a,b]==0 or self.blocks[sky+1:sky+5,a,b].any():continue
                        if self.blocks[sky,a,b] not in [0,*[self.b('snow[layers='+str(i)+']') for i in range(1,5)]]:continue
                        access=0
                        for i,j in [(1,0),(0,1),(-1,0),(0,-1)]:
                            ground=int(self.new[a+i,b+j])+65
                            if abs(ground-sky)<=1 and not self.blocks[ground+1:ground+3,a+i,b+j].any():access+=1
                        if access>=2:options.append(((b-x)**2+(a-y)**2,a,b,sky))
                if not options:raise AssertionError(('no luck',x+X0,y+Z0))
                _,a,b,h=min(options)
                self.blocks[h,a,b]=v
                self.lucky.append([x+X0,t-64,y+Z0,b+X0,h-64,a+Z0])
    def bounds(self):
        # Per-column legal envelope. The outside hillside, unrelated caves and
        # open sky are not part of the dungeon. Control cells at -62 are separate.
        low=np.where(self.active,self.lo+Y,0).astype(np.int16)
        high=np.where(self.active,np.minimum(self.hi,189)+Y,-1).astype(np.int16)
        high=np.minimum(high,self.new[WINDOW]-3)
        high[self.grove & ~self.fixed[WINDOW]]=np.minimum(high[self.grove & ~self.fixed[WINDOW]],163)
        high[self.fixed[WINDOW]]=175
        self.bounds_data=np.stack((low,high),-1)
        self.bounds_data.astype('>i2').tofile(self.cache/'bounds.bin')
        (self.cache/'site.txt').write_text('|'.join(map(str,SITE['origin']+SITE['entrance']))+'\n','utf8')
        info={'trail':self.path,'stones':self.stones,'surface':int(self.touched.sum()),'luck':self.lucky,
              'trees':self.firs,'bottom':int(low.min()),'site':SITE}
        (self.cache/'fit.json').write_text(json.dumps(info,indent=2),'utf8')
        print('Terrain fit',self.firs,'trees',info['surface'],'columns',len(self.lucky),'lucky sites',info['bottom'],'lowest shell')
if __name__=='__main__':
    import sys
    g=Sculpt(sys.argv[1]);g.run()
