"""Original faceted weapons. Right-handed 16-unit coordinates. One pivot per animated section."""
import math,struct,io
import numpy as np
from PIL import Image
from math import cos,sin,pi,hypot,sqrt,radians
from collections import defaultdict
tau=pi*2
NIGHT=0x121624;INK=0x252535;BRONZE=0x8c4a35;GOLD=0xe6a24f;SUN=0xffdb82;PALE=0xfff3c7
MILK=0xecfdff;MOON=0xa7c2d1;ICE=0x6da4b7;STEEL=0x54617a;SLATE=0x354257;BLACK=0x0d1521
LEATHER=0x633738;WINE=0x382134;OAK=0x995137;COPPER=0xc77949;BONE=0xe5d6ac;SAND=0xaf8663
TURQ=0x43d3c7;RED=0xda3651;LAVA=0xff6d2d;VIOLET=0x8560d8;BLUE=0x3367c5
def channels(c):return ((c>>16)&255,(c>>8)&255,c&255)
def shade(c,f):return sum(max(0,min(255,round(k*f)))<<s for k,s in zip(channels(c),(16,8,0)))
def blend(c,d,q):return sum(round(x*(1-q)+y*q)<<s for x,y,s in zip(channels(c),channels(d),(16,8,0)))
def spin(x,y,deg):
    a=radians(deg);return (x*cos(a)-y*sin(a),x*sin(a)+y*cos(a))
def spiro(x,y,rx,ry,n=8,offset=0):
    return [(x+rx*cos(i*tau/n+radians(offset)),y+ry*sin(i*tau/n+radians(offset))) for i in range(n)]
def cross2(a,b,c):return (b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1])
def triangulate(p):
    pos=list(range(len(p)))
    while len(pos)>3:
        for i,k in enumerate(pos):
            j=pos[i-1];l=pos[(i+1)%len(pos)]
            a,b,c=p[j],p[k],p[l]
            if cross2(a,b,c)<1e-6:continue
            if any(min(cross2(a,b,p[m]),cross2(b,c,p[m]),cross2(c,a,p[m]))>=-1e-6 for m in pos if m not in (j,k,l)):continue
            yield j,k,l
            pos.pop(i);break
        else:
            for i,k in enumerate(pos):
                if abs(cross2(p[pos[i-1]],p[k],p[pos[(i+1)%len(pos)]]))<1e-6:pos.pop(i);break
            else:raise ValueError(('self-intersecting outline',p))
    if len(pos)==3:yield tuple(pos)
class Mesh:
    def __init__(self,id,a,b):
        self.id=id;self.a=a;self.b=b
        self.faces=defaultdict(list);self.pivots={};self.gun=[];self.it=0
        self.part('core')
    def part(self,name,x=0,y=0,z=0):
        self.section=name;self.pivots[name]=(x,y,z);return self
    def face(self,c,points,e=0):
        if len(points)==3:points=(*points,points[-1])
        assert len(points)==4
        self.faces[self.section].append((c,e,tuple(points)))
    def poly(self,p,d,c,z=0,e=0,bevel=0,edge=None):
        assert d>0
        p=list(p)
        if sum(a[0]*b[1]-b[0]*a[1] for a,b in zip(p,p[1:]+p[:1]))<0:p.reverse()
        n=len(p);h=d*.5;u=min(h*.84,bevel)
        pos=[(x,y,z+h-u) for x,y in p];neg=[(x,y,z-h+u) for x,y in p]
        for j in range(n):self.face(shade(c,.77),[neg[j-1],neg[j],pos[j],pos[j-1]],e)
        if bevel:
            def left(a,b):
                dx=b[0]-a[0];dy=b[1]-a[1];l=hypot(dx,dy);return -dy/l,dx/l
            q=[]
            for j,(x,y) in enumerate(p):
                f,g=left(p[j-1],p[j]);a,b=left(p[j],p[(j+1)%n])
                t=min(2.0,1/max(.02,1+f*a+g*b))*bevel
                q.append((x+(a+f)*t,y+(b+g)*t))
            front=[(x,y,z+h) for x,y in q];back=[(x,y,z-h) for x,y in q]
            for j in range(n):
                fac=.94+.2*(p[j-1][0]>p[j][0])+.14*(p[j-1][1]>p[j][1])
                col=shade(edge if edge is not None else c,fac)
                self.face(col,[pos[j-1],pos[j],front[j],front[j-1]],e)
                self.face(col,[neg[j],neg[j-1],back[j-1],back[j]],e)
            pos,neg=front,back
        if n==4 and all(cross2(p[k-2],p[k-1],p[k])>0 for k in range(4)):
            self.face(c,pos,e);self.face(c,neg[::-1],e)
        else:
            for tri in triangulate(p):
                self.face(c,[pos[k] for k in tri],e);self.face(c,[neg[k] for k in tri[::-1]],e)
    def box(self,x,y,w,h,d,c,z=0,r=0,e=0,bv=0,edge=None):
        self.poly([(x+u,y+v)for u,v in [spin(w*i/2,h*j/2,r) for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]]],d,c,z,e,bv,edge)
    def bar(self,p,q,width,d,c,z=0,e=0,bv=0,cap=.025):
        x,y=p;u,v=q;t=math.degrees(math.atan2(v-y,u-x))
        self.box((x+u)/2,(y+v)/2,hypot(x-u,y-v)+cap,width,d,c,z,t,e,bv)
    def path(self,pts,w,d,c,z=0,e=0,bv=0):
        for i in range(1,len(pts)):self.bar(pts[i-1],pts[i],w,d,c,z,e,bv,w*.18)
    def ring(self,x,y,rx,ry,w,depth,c,z=0,n=12,rot=0,e=0,stop=None):
        a=spiro(x,y,rx+w*.5,ry+w*.5,n,rot);b=spiro(x,y,rx-w*.5,ry-w*.5,n,rot)
        for k in range(stop or n):
            h=(k+1)%n;col=c if e else shade(c,1+(.11 if k%3==0 else -.04))
            f=lambda p:(*p,z+depth*.5)
            g=lambda p:(*p,z-depth*.5)
            self.face(col,[f(a[k]),f(a[h]),f(b[h]),f(b[k])],e)
            self.face(col,[g(a[h]),g(a[k]),g(b[k]),g(b[h])],e)
            self.face(shade(c,.82),[g(a[k]),g(a[h]),f(a[h]),f(a[k])],e)
            self.face(shade(c,.72),[g(b[h]),g(b[k]),f(b[k]),f(b[h])],e)
            if stop and k==0:self.face(c,[g(b[k]),g(a[k]),f(a[k]),f(b[k])],e)
            if stop and k==stop-1:self.face(c,[g(a[h]),g(b[h]),f(b[h]),f(a[h])],e)
    def gem(self,x,y,w,h,d,c=None,z=0,n=4,e=1,r=0):
        c=c or self.b;pts=spiro(x,y,w*.5,h*.5,n,r)
        for sign in (-1,1):
            for i,(u,v) in enumerate(pts):
                k=pts[i-1];a=(k[0],k[1],z);b=(u,v,z);t=(x-w*.09,y+h*.09,z+d*.5*sign)
                color=blend(c,MILK,.45) if i==2 else shade(c,[.98,1.22,1.07,.72][i%4])
                self.face(color,[a,b,t] if sign>0 else [b,a,t],e)
    def stud(self,x,y,s=.42,depth=2.3,c=SUN):
        self.poly(spiro(x,y,s*.5,s*.5,6),depth,c,bevel=.05)
    def oval(self,x,y,w,h,d,c,z=0,n=8,e=0,bv=.1):
        self.poly(spiro(x,y,w*.5,h*.5,n,180/n),d,c,z,e,bv)
    def crest(self,x,y,w,h,d,c=None,trim=GOLD):
        self.poly(spiro(x,y,w*.68,h*.68,4),d,NIGHT,bevel=.11)
        self.ring(x,y,w*.58,h*.58,.23,d+.12,trim,n=4)
        self.inlay(x,y,w*.9,h*.89,d,c)
    def inlay(self,x,y,w,h,d,c,n=4,e=1,r=0):
        for side in (-1,1):self.gem(x,y,w,h,min(w,h)*.61,c,side*(d+.044)*.5,n,e,r)
    def turn(self,rows,n=10,x=0,z=0,r=0):
        """A continuous turned profile along Y. Radii can be scalars or pairs."""
        prev=None
        for row in rows:
            y,w,col,*value=row;e=value[0] if value else 0
            a,b=(w,w) if isinstance(w,(float,int)) else w
            ring=[(u,y,v) for u,v in spiro(x,z,a,b,n,r+180/n)]
            if prev:
                for k,pt in enumerate(ring):
                    self.face(shade(col,(.9,1,1.055,1,.95)[k%5]),[prev[k-1],ring[k-1],pt,prev[k]],e)
            prev=ring
    def ferrule(self,y,w,trim,thick=.59,x=0,z=0):
        h=thick*.5
        self.turn([(y-h,w*.61,trim),(y-h,w*.87,shade(trim,.87)),(y-h*.63,w,shade(trim,1.24)),
            (y+h*.61,w,trim),(y+h,w*.86,shade(trim,1.34)),(y+h,w*.61,shade(trim,.72))],10,x,z)
    def grip(self,lo=-4,hi=4,w=1.48,c=WINE,wrap=LEATHER,trim=GOLD):
        # The wrap winds *around* an oval tang with raised overlaps at the seam.
        d=w*.52
        self.turn([(lo,(d*.93,d*.9),c),(lo+.42,(d,d*.95),c),
            ((lo+hi)*.5,(d*1.03,d),shade(c,.84)),(hi-.35,(d,d*.95),c),(hi,(.88*d,.8*d),shade(c,.75))],10)
        threads=max(2,round((hi-lo-.94)/.82))
        pitch=(hi-lo-.93)/threads
        rad=d*1.1/cos(pi/9)
        for t in range(threads*9):
            def loop(t):
                a=t*tau/9+pi/2;u=rad*cos(a);v=rad*.94*sin(a)
                y=lo+.51+pitch*(t/9)
                return [(u*.86,y-pitch*.47,v*.86),(u,y-pitch*.31,v),
                        (u,y+pitch*.28,v),(u*.86,y+pitch*.42,v*.86)]
            a,b=loop(t),loop(t+1)
            col=shade(wrap,(.87,1.12,1.,1.04)[(t//9)%4])
            for lane,ink in enumerate((shade(col,.63),col,blend(col,SAND,.39))):
                self.face(ink,[a[lane],a[lane+1],b[lane+1],b[lane]])
        for y in [lo,hi]:
            self.ferrule(y,d+.29,trim)
            self.ferrule(y+(.39 if y==lo else -.39),d+.147,shade(trim,.68),.15)
    def pole(self,lo,hi,w=1.14,base=LEATHER,trim=GOLD):
        r=w*.54
        self.turn([(lo,r*.78,base),(lo+.51,r,shade(base,.67)),(-4.81,r*1.02,base),
            (-4.2,r*1.11,trim),(4.2,r*1.11,base),(4.81,r*1.04,trim),
            (hi-2.37,r,shade(base,1.17)),(hi,r*1.12,base)],10)
        for y in [lo+.45,hi-.5,hi-2.6,-4.7,4.7]:
            self.ferrule(y,r+.24,trim,.38)
        self.grip(-4,4,w+.27,NIGHT,blend(base,STEEL,.35),trim)
        self.turn([(lo-2.46,.025,STEEL),(lo-.69,r*.95,MOON),(lo-.48,r*.89,STEEL),
            (lo-.24,r+.08,trim),(lo,r+.1,base),(lo+.28,r,trim)],8)
    def blade(self,rows,c=STEEL,light=MOON,edge=MILK):
        # A fine honed bevel either side of the tempered spine, recessed fuller and narrow lips.
        bands=[(0,0),(.085,.245),(.28,.6),(.37,.63),(.8,.87),(.89,1),(1,.85)]
        for n in range(1,len(rows)):
            for sign in (-1,1):
                def profile(row):
                    y,x,w,d,*k=row;u=k[0] if k else x
                    left=[(x-w+(u-x+w)*t,y,d*z*sign)for t,z in bands]
                    right=[(x+w-(x+w-u)*t,y,d*z*sign)for t,z in bands[:-1]]
                    return left+right[::-1]
                a=profile(rows[n-1]);b=profile(rows[n])
                core=blend(c,SLATE,.28)
                for i,col in enumerate((edge,blend(light,edge,.57),shade(light,.79),light,
                     blend(light,MILK,.31),core,shade(core,.79),shade(c,1.29),c,
                     shade(c,.77),blend(light,edge,.45),edge)):
                    pts=[a[i],a[i+1],b[i+1],b[i]]
                    self.face(col,pts if sign>0 else pts[::-1])
    def ribbon(self,x,y,k=1,c=RED,n=5):
        for j in range(n):
            self.part(f'tassel{k}_{j}',x,y-j*1.1,0)
            self.box(x,y-j*1.1-.55,.74,1.23,.38,shade(c,1-.075*j),r=0,bv=.055)
            if j==n-1:self.box(x,y-n*1.1+.19,.85,.39,.43,SUN,bv=.06)
        self.part('core')
    def runes(self,x,y,length,step=1.55,deep=1.95,c=None):
        shapes=[[(0,-.52),(-.38,.26),(.38,.26),(0,-.52)],[(0,-.52),(0,.52),(.36,.19)],
         [(-.33,.4),(.33,0),(-.33,-.4)],[(0,-.52),(.33,0),(0,.52),(-.33,0),(0,-.52)]]
        for j in range(length):
            self.path([(x+u,y+v+j*step)for u,v in shapes[(self.id+j)%len(shapes)]],.125,deep,c or self.b,e=1)
    def encode(self):
        data=io.BytesIO()
        def add(pattern,*args):data.write(struct.pack('>'+pattern,*args))
        add('iii',0x52494D45,self.id,len(self.faces))
        for name,faces in self.faces.items():
            n=name.encode('ascii');add('H',len(n));data.write(n);add('3fi',*self.pivots[name],len(faces))
            for c,e,pts in faces:add('i12h',c+int(e)*0x1000000,*(round(q*512)for p in pts for q in p))
        return data.getvalue()
    def summary(self):
        return '%02d %d groups %d faces %d parts'%(self.id,len(self.faces),sum(len(f) for f in self.faces.values()),len(self.gun))


def rot(a,b,c):
    sx,cx=sin(radians(a)),cos(radians(a));sy,cy=sin(radians(b)),cos(radians(b));sz,cz=sin(radians(c)),cos(radians(c))
    return np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])@np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])@np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]])
def paint(m,size=(160,160),angles=None,icon=False,active=False,aa=2,debug=False):
    """Orthographic z-buffer used to bake the game icons directly from the shared meshes."""
    if angles is None:
        angles=(-10,20,0 if m.id in [5,17] else 5 if m.id in (2,10,21) else -34)
        if m.id in (18,):angles=(-9,20,23)
        if m.id in (7,):angles=(-19,24,-14)
    R=rot(*angles)
    f=[];cs=[];gl=[]
    for group,faces in m.faces.items():
        if group.startswith('aw') and not active or group in ['wolf','raven','bear','shot','gap','crown','awClaw','awMaul'] or group.startswith('extend') and not active:continue
        for c,e,pts in faces:
            if e==2 and not active:c=shade(c,.52)
            f.append(pts);cs.append(channels(c));gl.append(e)
    a=np.array(f,dtype=float)@R.T
    normal=np.cross(a[:,1]-a[:,0],a[:,2]-a[:,0])
    mag=np.linalg.norm(normal,axis=1)
    ns=normal/np.maximum(mag,1e-10)[:,None]
    light=np.array([-.45,.79,.53])
    intensity=np.maximum(.0,ns@light)
    edge=np.clip(ns@np.array([.88,.41,.13]),0,1)**4
    mat=np.array(cs,dtype=float)
    lit=mat*(.68+intensity[:,None]*.61)+edge[:,None]*np.array([35,62,83])
    bright=np.array(gl)==1 if not active else np.array(gl)>0
    lit[bright]=mat[bright]*1.12+9
    lit=np.round(lit).clip(0,255).astype('uint8')
    W,H=size[0]*aa,size[1]*aa
    lo=a.min(axis=(0,1));hi=a.max(axis=(0,1));scale=min((W*.933)/(hi[0]-lo[0]),(H*.933)/(hi[1]-lo[1]))
    a=(a-(lo+hi)/2)*[scale,-scale,scale]+(W*.5,H*.5,0)
    z=np.full((H,W),-1e8);out=np.zeros((H,W,4),dtype='uint8')
    for num,quad in enumerate(a):
        if ns[num,2]<1e-6:continue
        for i,j,k in ((0,1,2),(0,2,3)):
            x,y,t=quad[i];u,v,w=quad[j];g,h,l=quad[k]
            d=(v-h)*(x-g)+(g-u)*(y-h)
            if abs(d)<1e-5:continue
            left=max(0,math.ceil(min(x,u,g)));right=min(W,math.floor(max(x,u,g))+1)
            top=max(0,math.ceil(min(y,v,h)));bot=min(H,math.floor(max(y,v,h))+1)
            if left>=right or top>=bot:continue
            A=np.arange(left,right)-g;B=np.arange(top,bot)[:,None]-h
            r=((v-h)*A+(g-u)*B)/d;s=((h-y)*A+(x-g)*B)/d
            zz=r*t+s*w+(1-r-s)*l
            prev=z[top:bot,left:right];pix=out[top:bot,left:right]
            mask=(r>=-1e-7)&(s>=-1e-7)&(r+s<=1.0000001)&(zz>=prev)
            prev[mask]=zz[mask];pix[mask,:3]=lit[num];pix[mask,3]=255
    if icon:
        alpha=out[:,:,3]>0
        ys,xs=np.where(alpha)
        if len(ys):
            for dy,dx in ((0,1),(0,-1),(-1,0),(1,0),(1,1)):
                for k in range(1,1+max(aa,int(min(W,H)/115))):
                    idx=np.roll(alpha,(dy*k,dx*k),(0,1))&~alpha
                    out[idx]=[12,15,28,232]
    im=Image.fromarray(out)
    if aa!=1:im=im.resize(size,resample=Image.Resampling.LANCZOS)
    buf=io.BytesIO();im.save(buf,format='PNG');return buf.getvalue()

def texture():
    """2x2 material atlas. Directional satin, hammered warm metal, oiled hide and luminous enamel."""
    n=128
    yy,xx=np.mgrid[0:n,0:n]
    rng=np.random.default_rng(2027)
    def cell(scale):
        return rng.random((n//scale,n//scale)).repeat(scale,0).repeat(scale,1)-.5
    grain=cell(1);mottle=cell(4);patch=cell(8);coarse=cell(16)
    band=np.sin(xx*.125+yy*.048+.9*np.sin(yy*.061))
    stripe=np.exp(-((np.cos(.045*xx+.023*yy)-.56)*7)**2)
    scratches=np.where((rng.random((n,n))>.979),1.,0.)
    nick=(scratches+np.roll(scratches,1,1)*.84+np.roll(scratches,2,1)*.47-np.roll(scratches,1,0))
    brush=cell(1)[:,::4].repeat(4,1)+cell(2)[:,::8].repeat(8,1)
    satin=221+grain*21+brush*21+mottle*7+band*14+stripe*22+nick*27
    gilt=219+mottle*21+grain*23+patch*21+coarse*13+band*15+stripe*20+nick*27
    hide=208+grain*41+mottle*23+patch*24+(np.sin((xx+yy)*.77)+np.sin((xx-yy)*.85))*5+nick*14
    glass=239+grain*9+stripe*11+np.sin(.16*xx+.07*yy)*6+patch*9
    tiles=[]
    for i,channel in enumerate((satin,gilt,hide,glass)):
        shade=np.maximum(0,(245-channel)/3.2)
        rgb=np.stack([channel-shade,channel-shade*.3,channel],axis=2)
        if i==1:rgb=np.stack([channel,channel-.46*shade,channel-1.6*shade],axis=2)
        if i==2:rgb=np.stack([channel+.36*shade,channel,channel-.5*shade],axis=2)
        tiles.append(rgb.clip(0,255).astype('uint8'))
    sheet=np.vstack([np.hstack(tiles[:2]),np.hstack(tiles[2:])])
    buf=io.BytesIO();Image.fromarray(sheet).save(buf,format="PNG")
    return buf.getvalue()
