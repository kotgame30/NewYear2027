"""Parametric meshes in Minecraft XYZ. No Blender, world edits or imported artwork."""
import math, struct, random, zlib, binascii
from math import sin,cos,pi,tau,sqrt
import numpy as np
from pathlib import Path
from zipfile import ZipFile

# Individual 16 px material tiles, no filtering between neighbours.
palette={
 'iron':('191c2b','43465a'),'ink':('11141f','273041'),'jade':('144144','4f9281'),
 'brass':('77401d','f7c16b'),'cu':('532f27','be6242'),'snow':('9abad6','ecfbff'),
 'leaf':('123740','30a88a'),'fern':('225063','85d39c'),'twig':('362234','835441'),
 'lilac':('654174','cc86c5'),'ice':('386e9a','93e3ff'),'pine':('1a2e3b','487263'),
 'sun':('f99c36','fff4a8'),'mint':('43bcb7','dcfff7'),'rose':('a92451','ff8e72'),
 'coal':('441932','df431b'),'frost':('598eb7','d5efff'),'honey':('bc6825','ffc958'),
 'white':('d7f6ff','ffffff'),'wine':('351e33','8b3350'),'blue':('174478','539be0'),
 'teal':('0f6064','36d3ba'),'red':('591a28','d44733'),'glass':('619ab5','bffafa'),
 'cobalt':('1a235a','5052ae'),'sand':('9a704a','eed39c'),'orchid':('84486c','ffa6ce'),
 'opal':('273756','7798b3'),'garnet':('601337','c53053'),'emerald':('14474e','33ab95'),
 'berry':('362448','96609d'),'glaze':('9f713a','fcd498')}
emit={'sun':1,'mint':1,'white':1,'rose':2,'honey':2,'ice':2,'teal':2,'blue':2,'orchid':2,'opal':2,'garnet':2,'emerald':2,'glaze':2}
def atlas():
    pix=np.zeros((64,128,4),np.uint8)
    rnd=random.Random(3019)
    for i,(name,(dark,light)) in enumerate(palette.items()):
        lo=np.array(list(bytes.fromhex(dark)));hi=np.array(list(bytes.fromhex(light)))
        for y in range(16):
            for x in range(16):
                t=.2+.6*(15-y)/15+rnd.uniform(-.1,.1)
                if name in ('brass','iron','jade','cu','ink','twig','wine','sand'):
                    t+=.14 if y in (1,7,10) else -.2 if y in (2,15) else 0
                    if x==0:t+=.12
                    if x==15:t-=.15
                elif name in ('opal','garnet','emerald','berry','glaze'):
                    t=.37+.27*(x<y+3)+.19*(8<y<12)+rnd.uniform(-.115,.115)
                    if (2*y+x)//3 in (3,4,9):t+=.22
                    if min(x,y,15-x,15-y)==0:t=-.32
                    elif min(x,y,15-x,15-y)==1:t=.22
                elif name in ('pine','leaf','fern','snow'):
                    t+=.22 if x in (7,8) or (y+abs(x-8))%7==1 else 0
                else:
                    t+=(.25 if x>y else -.11)+(.33 if (x+y)%13 in (1,2) else 0)
                    if x in (0,15) or y==15:t-=.25
                a=0 if name=='glass' and (x+3*y)%4<2 else 255
                pix[i//8*16+y,i%8*16+x]=[*np.clip(lo+(hi-lo)*t,0,255),a]
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',128,64,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in pix),9))+chunk(b'IEND',b'')
def vec(x,y,z):return np.array([x,y,z],float)
X,Y,Z=np.eye(3)
def unit(v):return v/np.linalg.norm(v)
def axes(n):
    n=unit(n)
    u=unit(np.cross(Y if abs(n[1])<.9 else Z,n))
    return u,np.cross(n,u),n
def rot(n,a):
    x,y,z=unit(n);s=sin(a)
    return np.eye(3)*cos(a)+np.outer([x,y,z],[x,y,z])*(1-cos(a))+s*np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
def pose(n=Y,a=0,pivot=(0,0,0),shift=(0,0,0)):
    r=rot(n,a)
    return np.c_[r,pivot-r@pivot+shift]
def word(s):return struct.pack('>H',len(s.encode()))+s.encode()
def num(i):return struct.pack('>I',i)
def floats(v):return np.asarray(v,dtype='>f4').tobytes()

class Model:
    def __init__(self,name,frames=0):
        self.name='d03_'+name
        self.parts={};self.frames=frames;self.part('Base')
    def part(self,name,fn=lambda t:pose()):
        assert name not in self.parts
        self.quads=[]
        self.parts[name]=(self.quads,fn)
    def face(self,m,a,b,c,d=None,reverse=False):
        if d is None:d=c
        n=unit(np.cross(b-a,c-a))
        i=list(palette).index(m)
        u,v=i%8*16,i//8*16
        uv=[((u+s)/128,(v+t)/64) for s,t in ((.2,15.8),(15.8,15.8),(15.8,.2),(.2,.2))]
        verts=list(zip((a,b,c,d),uv))
        for sign in ([1,-1] if reverse else [1]):
            self.quads.append([*(sign*n),emit.get(m,0),*(k for p,st in (verts if sign>0 else reversed(verts)) for k in (*p,*st))])
    def box(self,m,c,size,r=np.eye(3)):
        u,v,w=(r@np.diag(np.multiply(size,.5))).T
        for a,b,n in ((u,v,w),(v,w,u),(w,u,v)):
            for sign in [-1,1]:
                o=c+n*sign
                self.face(m,o-a*sign-b,o+a*sign-b,o+a*sign+b,o-a*sign+b)
    def rod(self,m,a,b,w,h=None):
        a,b=np.array(a),np.array(b)
        self.box(m,(a+b)*.5,(w,h or w,np.linalg.norm(b-a)+.006),np.array(axes(b-a)).T)
    def ring(self,m,c,n,r,w,depth,N=16,begin=0,end=tau):
        u,v,n=axes(n);a=(end-begin)/N
        for i in range(N):
            t=begin+(i+.5)*a
            d=cos(t)*u+sin(t)*v
            self.box(m,c+r*d,(w,2*(r+w*.45)*math.tan(a*.5),depth),np.array([d,np.cross(n,d),n]).T)
    def gem(self,m,c,r,h,n=Y,N=6):
        u,v,n=axes(n)
        def p(i):return c+r*(u*cos(tau*i/N)+v*sin(tau*i/N))
        for i in range(N):
            color=m[i%len(m)] if isinstance(m,list) else m
            self.face(color,p(i),p(i+1),c+n*h*.48)
            self.face(color,p(i+1),p(i),c-n*h*.52)
    def leaf(self,m,a,b,w,bend=Y):
        a,b=np.array(a),np.array(b)
        side=unit(np.cross(b-a,bend))*w
        center=a*.45+b*.55
        mid=center+bend*w*.55
        for sign in (-1,1):
            p=center+side*sign
            self.face(m if sign==1 else {'leaf':'fern','ice':'frost','lilac':'orchid','pine':'leaf'}.get(m,m),a,p,b,mid,True)
    def encode(self):
        parts={k:v for k,v in self.parts.items() if v[0]}
        assert parts
        b=word(self.name)+num(len(parts))
        for k,(qs,fn) in parts.items():
            assert np.isfinite(qs).all() and np.shape(qs)==(len(qs),24)
            b+=word(k)+num(len(qs))+floats(qs)
        seq=np.array([[fn(i/max(self.frames,1)) for qs,fn in parts.values()] for i in range(self.frames+1)])
        b+=floats(seq[0])+num(int(bool(self.frames)))
        if self.frames:b+=word('turn')+num(len(seq))+floats(seq)
        bounds=[]
        for j,(qs,_) in enumerate(parts.values()):
            verts=np.array(qs)[:,4:].reshape((-1,5))[:,:3]
            corners=np.array([[x,y,z,1] for x in [min(verts[:,0]),max(verts[:,0])] for y in [min(verts[:,1]),max(verts[:,1])] for z in [min(verts[:,2]),max(verts[:,2])]])
            bounds.extend((seq[:,j]@corners.T).transpose((0,2,1)).reshape((-1,3)))
        return b+floats([np.min(bounds,axis=0),np.max(bounds,axis=0)])

class Kit:
    def __init__(self):self.models={};self.positions=[]
    def new(self,key,frames=0):
        assert key not in self.models
        m=Model(key,frames);self.models[key]=m
        return m
    def add(self,key,x,y,z,yaw=0,scale=1,flag='',alt='',repeat=False):
        m=self.models[key]
        clip=('loop:' if repeat else '')+'turn' if m.frames else ''
        variant=self.models[alt].name if alt and alt!='-' else alt
        self.positions.append(','.join(map(str,[f'd03_{len(self.positions):03}',m.name,x,y,z,yaw,flag,variant,clip,scale])))
    def write(self,base,dst):
        dst.mkdir(parents=True,exist_ok=True)
        (dst/'textures').mkdir(exist_ok=True)
        (dst/'textures/patina.png').write_bytes(atlas())
        with ZipFile(base) as z:
            prev=z.read('assets/fwlastlightdecor/north.bin')
            csv=z.read('assets/fwlastlightdecor/placements.csv').rstrip()
        from fit import fit
        prev=fit(prev)
        assert prev[:4]==b'NTH1'
        count=len(self.models)
        data=prev[:4]+num(int.from_bytes(prev[4:8],'big')+count)+prev[8:]+b''.join(m.encode() for m in self.models.values())
        (dst/'north.bin').write_bytes(data)
        (dst/'placements.csv').write_bytes(csv+b'\n'+('\n'.join(self.positions)+'\n').encode())
        print('D03 meshes',count,'anchors',len(self.positions),'quads',sum(len(q) for m in self.models.values() for q,_ in m.parts.values()))
