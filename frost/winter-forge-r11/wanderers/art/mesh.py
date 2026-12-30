"""Hand-authored voxel sculpture primitives. Units are 1/24 of a block.
+X is image right in front view, +Y up, +Z forward. Pivots use parent space.
No image samples from the concept drawings are used. Build all UVs and paint
the new surface atlas on demand, including cut edges and pixel-scale wear.
"""
from math import *
from dataclasses import dataclass
import struct,io,random
import numpy as np
from PIL import Image

def add(a,b):return tuple(x+y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def mul(a,k):return tuple(x*k for x in a)
def length(a):return sqrt(sum(x*x for x in a))
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def unit(a):return mul(a,1/max(1e-8,length(a)))
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def lerp(a,b,t):return add(a,mul(sub(b,a),t))
def axis(a):
    x,y,z=map(radians,a);A,B,C=cos(x),cos(y),cos(z);D,E,F=sin(x),sin(y),sin(z)
    return ((C*B,C*E*D-F*A,C*E*A+F*D),(F*B,F*E*D+C*A,F*E*A-C*D),(-E,B*D,B*A))
def turn(a,v):return tuple(dot(row,v)for row in a)
def mid(ps):
    return tuple(sum(q)/len(ps) for q in zip(*ps))
ZERO=(0,0,0)
def color(s):
    if type(s)==str:s=int(s.lstrip('#'),16)
    return [(s>>16)&255,(s>>8)&255,s&255]
def shade(s,v):
    return ''.join(f'{max(0,min(255,round(k*v))):02x}'for k in color(s))
# Material legend. Normal pigments are individually varied by the painter.
class Dye:
    def __init__(self,hex,mode='cloth',alpha=1,glow=0):
        self.rgb=color(hex);self.mode=mode;self.alpha=round(255*alpha);self.glow=round(255*glow)
def metal(c):return Dye(c,'metal')
def stone(c):return Dye(c,'stone')
def bark(c):return Dye(c,'wood')
def hot(c,k=1,alpha=1):return Dye(c,'light',alpha,k)
def silk(c,k=.65):return Dye(c,'cloth',k,.15)
def ice(c,alpha=.72):return Dye(c,'glass',alpha,.45)
ink='171927'
pine='173148'
snow=Dye('edf6ff','snow')
snow2=Dye('c6d6ee','snow')
iron=metal('53596b')
dark=metal('272934')
steel=metal('94aec6')
silver=metal('d7e2ee')
gilt=metal('f0b251')
brass=metal('af6d34')
gold=metal('ffd984')
bronze=metal('86502f')
strap=bark('633a2c')
leather=bark('884731')
wood=bark('895637')
oak=bark('bd7d4a')
umber=bark('462c2a')
white=hot('fffce1')
cyan=hot('88fffa')
amber=hot('ffbc48')
violet=hot('bc7aff')
modes=['cloth','metal','stone','wood','light','snow','glass']
@dataclass
class Face:
    ps:tuple
    normal:tuple
    mat:Dye
    light:float
    w:int
    h:int
    uv:tuple=()
class Piece:
    def __init__(self,rig,key,parent,org,rot):
        self.rig,self.key,self.parent,self.org,self.rot=rig,key,parent,org,rot
        self.faces=[]
    def bone(self,key,at=ZERO,r=ZERO):
        return self.rig.joint(key,self,at,r)
    def face(self,m,ps,normal=None,value=1,double=False):
        if not isinstance(m,Dye):m=Dye(m)
        if len(ps)==3:ps=[*ps,ps[-1]]
        a,b,c,d=ps
        n=unit(cross(sub(b,a),sub(c,a)))
        if length(n)<.9:return
        if normal is not None and dot(n,normal)<0:
            ps=(d,c,b,a)if c!=d else (c,b,a,a)
            n=mul(n,-1)
        w=max(length(sub(a,b)),length(sub(c,d)))
        h=max(length(sub(b,c)),length(sub(a,d)))if c!=d else length(sub(b,c))
        scale=1.5 if m.mode!='light' else .7
        self.faces.append(Face(ps,n,m,value,max(1,min(85,round(w*scale))),max(1,min(85,round(h*scale)))))
        if double:self.face(m,[a,b,c,d],mul(n,-1),value)
    def solid(self,m,rings,cap=None):
        """Convex cross sections. Each list must have matching winding."""
        origin=mid([v for ring in rings for v in ring]);n=len(rings[0])
        def panel(ps,shade=1,material=m):
            self.face(material,ps,sub(mid(ps),origin),shade)
        for a,b in zip(rings,rings[1:]):
            for i in range(n):
                j=(i+1)%n
                panel([a[i],a[j],b[j],b[i]],1 if n<=6 else(.99 if i%2==0 else 1.06))
        for ring in (rings[0],rings[-1]):
            if n==4:panel(ring,1,cap or m)
            else:
                center=mid(ring)
                for i in range(0,n,2):
                    if i+1==n:panel([center,ring[i],ring[0]],1,cap or m)
                    else:panel([center,ring[i],ring[(i+1)%n],ring[(i+2)%n]],1,cap or m)
    def box(self,m,at,size,r=ZERO,b=0):
        """Single cuboid with optional eight-corner chamfer."""
        x,y,z=(t/2 for t in size)
        assert min(x,y,z)>.001,(self.key,size)
        matrix=axis(r)
        def local(v):return add(at,turn(matrix,v))
        if b:
            b=min(b,min(x,y,z)*.82)
            def corner(i,j,k,p):
                return local((i*(x-(b if p!=0 else 0)),j*(y-(b if p!=1 else 0)),k*(z-(b if p!=2 else 0))))
            def panel(ps,val=1):self.face(m,ps,sub(mid(ps),at),val)
            for i in (-1,1):
                for dim in range(3):
                    def pt(j,k):
                        v=[i,j,k]
                        return corner(*(v[-dim:]+v[:-dim]),dim)
                    panel([pt(-1,-1),pt(1,-1),pt(1,1),pt(-1,1)])
                for j in (-1,1):
                    for dim in range(3):
                        def edge(k,p):
                            v=[i,j,k]
                            return corner(*(v[-dim:]+v[:-dim]),(dim+p)%3)
                        panel([edge(-1,0),edge(-1,1),edge(1,1),edge(1,0)],1.13)
                    for k in (-1,1):panel([corner(i,j,k,d)for d in range(3)],1.09)
        else:
            corners=[local((i*x,j*y,k*z))for i in (-1,1)for j in (-1,1)for k in (-1,1)]
            for f in ((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)):
                ps=[corners[i]for i in f];self.face(m,ps,sub(mid(ps),at))
        return self
    def beam(self,m,a,b,w,d=None,tip=1,up=(0,0,1),twist=0,n=4):
        """Bone-local tapered prism, aligned along the whole vector."""
        u=unit(sub(b,a))
        if length(u)<.9:raise ValueError((self.key,a,b))
        if abs(dot(u,up))>.98:up=(0,1,0)if abs(u[1])<.9 else(1,0,0)
        across=unit(cross(u,up));v=unit(cross(across,u))
        def section(c,f):
            t=radians(twist);rx=w*f*.5;ry=(d or w)*f*.5
            size=sqrt(2) if n==4 else 1
            return [add(c,add(mul(across,rx*size*cos(t+(i+.5)*tau/n)),mul(v,ry*size*sin(t+(i+.5)*tau/n))))for i in range(n)]
        self.solid(m,[section(a,1),section(b,max(.02,tip))])
        return self
    def loft(self,m,rings,n=8,r=ZERO,at=ZERO,cap=None,square=.76):
        """y, width, depth [,z[,x]] layers from bottom to top."""
        mat=axis(r)
        def ring(y,w,d,z=0,x=0):
            def power(v):return copysign(abs(v)**square,v)
            return [add(at,turn(mat,(x+w*.5*power(cos((i+.5)*tau/n)),y,z+d*.5*power(sin((i+.5)*tau/n)))))for i in range(n)]
        self.solid(m,[ring(*row)for row in rings],cap)
        return self
    def prism(self,m,pts,z,d=.6,r=ZERO,at=ZERO):
        """Convex planar silhouette in x,y, extruded in z."""
        mat=axis(r)
        self.solid(m,[[add(at,turn(mat,(x,y,zz)))for x,y in pts]for zz in [z-d*.5,z+d*.5]])
        return self
    def strip(self,m,pairs):
        """Sequence of matched 3D edges, no automatic triangulation of curved forms."""
        for (a,b),(c,d)in zip(pairs,pairs[1:]):self.face(m,[a,b,d,c],double=True)
        return self
    def line(self,m,points,w,d=None,**opts):
        for a,b in zip(points,points[1:]):self.beam(m,a,b,w,d,**opts)
        return self
    def hoop(self,m,center,rad,w,d,n=12,r=ZERO,aspect=1,start=0,arc=tau):
        mat=axis(r)
        def ring(t):
            return [add(center,turn(mat,(a*cos(t),a*sin(t)*aspect,z)))for a,z in ((rad-w/2,-d/2),(rad+w/2,-d/2),(rad+w/2,d/2),(rad-w/2,d/2))]
        for i in range(n):
            a=ring(start+arc*i/n);b=ring(start+arc*(i+1)/n)
            for k in range(4):
                ps=[a[k],a[k-1],b[k-1],b[k]]
                self.face(m,ps,sub(mid(ps),mid(a+b)))
            if arc<tau and i==0:self.face(m,a,sub(mid(a),mid(b)))
            if arc<tau and i==n-1:self.face(m,b,sub(mid(b),mid(a)))
        return self
    def jewel(self,m,at,size=1,r=ZERO):
        mat=axis(r)
        def ring(z,s):
            return [add(at,turn(mat,(x*s*size,y*s*size,z*size)))for x,y in [(0,1),(-.78,0),(0,-1),(.78,0)]]
        self.solid(m,[ring(0,.84),ring(.32,1),ring(.62,.54)])
        return self
    def star(self,m,at,h,r=ZERO):
        self.box(m,at,(h*.25,h,.25),r)
        self.box(m,add(at,(0,0,.03)),(h*.86,h*.22,.28),r)
        self.box(m,add(at,(0,0,.1)),(h*.36,h*.36,.24),(r[0],r[1],r[2]+45))
        return self

class Rig:
    def __init__(self,key):
        self.key=key;self.bones=[];self.by={}
        self.root=self.joint('root',None,ZERO,ZERO)
    def joint(self,key,parent,org,r):
        assert key not in self.by and key.isascii(),key
        b=Piece(self,key,parent,org,r)
        self.bones.append(b);self.by[key]=b
        return b
    def atlas(self,faces):
        order=sorted(faces,key=lambda v:-v.h)
        for dim in [512,1024,2048,4096]:
            x=y=row=0
            for f in order:
                if x+f.w+2>dim:x=0;y+=row;row=0
                f.uv=(x+1,y+1);x+=f.w+2;row=max(row,f.h+2)
            if y+row<=dim:break
        else:raise ValueError('atlas packing')
        # Vectorized, deterministic per-texel paint. No external images or fonts.
        rng=np.random.default_rng(18035)
        dims=np.array([[f.w+2,f.h+2]for f in faces],dtype='i4')
        area=dims[:,0]*dims[:,1];n=int(area.sum())
        index=np.repeat(np.arange(len(faces)),area)
        local=np.arange(n)-(np.cumsum(area)-area)[index]
        wid,hei=dims[index].T;u,v=local%wid,local//wid
        u=np.minimum(wid-2,np.maximum(1,u))-1;v=np.minimum(hei-2,np.maximum(1,v))-1
        mode=np.array([modes.index(f.mat.mode)for f in faces])[index]
        light=mode==4;wooden=mode==3;iron=mode==1;frost=mode==5;glass=mode==6
        g=(wid>=5)&(hei>=5)
        seed=rng.random(len(faces))[index]
        large=(np.cos((u//3)*3.11+(v//3)*5.5+seed*57)+np.sin((u//2)*5+(v//2)*.91+seed*97))*.025
        wear=(rng.random(n)-.5)*.11+large
        outer=(u==0)|(v==0)|(u==wid-3)|(v==hei-3)
        diagonal=((u*2+v+np.floor(seed*15))%19)<=2
        value=1+wear+(seed-.5)*.09
        value+=np.where(g&outer,.105*(iron|glass)-.035,0)
        value+=np.where((iron|glass)&diagonal,.115,0)
        value+=np.where(wooden,np.cos((u+2*seed)*4.8+.43*(v//6))*.073,0)
        value+=np.where((rng.random(n)>.965)&(mode!=4),.065,0)
        value+=np.where(g&outer&(rng.random(n)<.09),.11,0)
        value=np.where(frost,.63+.37*value,value)
        value=np.where(light,.78+.22*value,value)
        value*=np.array([f.light for f in faces])[index]
        pigment=np.array([f.mat.rgb for f in faces])[index].astype('f')
        pigment= np.clip(pigment*value[:,None],1,255).astype('uint8')
        pos=np.array([f.uv for f in faces])[index]
        tex=np.zeros((dim,dim,3),'uint8')
        tex[pos[:,1]+local//wid-1,pos[:,0]+local%wid-1]=pigment
        out=io.BytesIO();Image.fromarray(tex).save(out,format='PNG')
        return out.getvalue(),dim
    def bake(self):
        faces=[f for b in self.bones for f in b.faces]
        texture,dim=self.atlas(faces)
        file=io.BytesIO()
        def out(fmt,*v):file.write(struct.pack('>'+fmt,*v))
        out('IHH',0x46574d31,len(self.bones),dim)
        for b in self.bones:
            code=b.key.encode('ascii')
            out('H',len(code));file.write(code)
            out('h6fH',self.bones.index(b.parent)if b.parent else -1,*b.org,*b.rot,len(b.faces))
            for f in b.faces:
                x,y=f.uv
                out('3bBBHHHH',*[round(a*127)for a in f.normal],f.mat.glow,f.mat.alpha,x,y,f.w,f.h)
                out('12f',*(v for p in f.ps for v in p))
        print(self.key,len(self.bones),'bones',len(faces),'faces',dim,'px')
        return file.getvalue(),texture
