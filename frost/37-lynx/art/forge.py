"""Deterministic 16 px/m signal works. Units are blocks, front is +Z, up is +Y.
Writes the existing NTH1 format, leaving the original atlas/rig untouched.
"""
from pathlib import Path
import math,io,struct,random,json
from math import sin,cos,tau,pi,sqrt
import numpy as np
from PIL import Image,ImageDraw
D=Path(__file__).resolve().parents[1]
import os
OUT=Path(os.environ.get('LYNX_GENERATED',D.parents[1]/'runs/generated'))/'FrostNorth/assets/fwnorth'
OUT.mkdir(exist_ok=True,parents=True)
colors=dict(
    ink='171d2d',iron='303c4d',steel='5e7890',edge='98b8c6',ash='57565a',
    brass='c17b38',gold='f3bb64',umber='7d4023',rust='a64c27',patina='338582',
    teal='1b555b',mint='73c9bc',night='122b45',navy='194268',blue='226297',
    bluehi='42a3c6',ice='87c7e4',snow='e7f4f4',wool='e6d5aa',wine='772331',
    red='bd3540',coral='ef6952',oak='905837',wood='563428',bark='352525',
    spruce='2a4d47',pine='37695e',rope='b89161',paper='ffdda5',fire='ffd064',
    glow='fff4bf',aqua='8af9ff',ruby='ff713d',glacier='51bced',ebony='111521',
    leather='633b2c',canvas='b89566',valve='ad5541',signal='41dfbb',glass='13789b',
    indigo='222e54',ensign='324679',stitch='d6d7ce',conifer='253b37',
    rime='b9cddd',oxide='567567',basalt='454553',facet='666577')
lit={'fire','glow','aqua','ruby','signal','glacier'}
def atlas():
    out=Image.new('RGB',(512,512))
    for k,(mat,col) in enumerate(colors.items()):
        r=random.Random(43702+k);base=np.array(list(bytes.fromhex(col)))
        origin=(k%8*64,k//8*64)
        cells={}
        for y in range(64):
            for x in range(64):
                n=r.choice([-4,-2,0,0,0,3,7])
                if mat in ('oak','wood','bark'):
                    n+=cells.setdefault((x//r.choice([8,12]),y),r.randint(-13,10))
                    if y%12==0:n-=22
                    if y%12==1:n+=15
                elif mat in ('iron','oxide','brass','patina','steel','edge','gold','teal','rust','umber','ash','valve'):
                    n+=cells.setdefault((x//3,y//3),r.randint(-6,7))
                    if (y+x//9)%29==9:n+=11
                    if r.random()<.028:n-=19
                elif mat in ('indigo','ensign','red','wine','navy','blue','wool','rope','leather','canvas','paper'):
                    n+=5 if (x+y)%3==0 else -2
                    if x%13==0:n-=8
                elif mat in lit|{'ice','glass'}:
                    n+=22 if (x-y//2)%19<=2 else -9 if x%8==0 else 0
                else:n+=cells.setdefault((x//3,y//4),r.randint(-5,5))
                out.putpixel((origin[0]+x,origin[1]+y),tuple(map(int,(base+n).clip(0,255))))
    (OUT/'textures').mkdir(exist_ok=True)
    out.save(OUT/'textures/distant.png')
def rot(angle=0,axis=2,origin=(0,0,0),shift=(0,0,0)):
    r=np.eye(4);a,b=(axis+1)%3,(axis+2)%3
    r[a,a]=r[b,b]=cos(angle);r[a,b]=-sin(angle);r[b,a]=sin(angle)
    r[:3,3]=np.array(origin)-r[:3,:3]@origin+shift
    return r
static=lambda t:np.eye(4)
class Model:
    def __init__(self,name,frames=0,clip='cycle'):
        self.name=name;self.frames=frames;self.clip=clip;self.parts={};self.wicks=[];self.part('base')
    def part(self,key,fn=static):
        self.parts[key]=([],fn);self.current=key;return self
    def box(self,m,x,y,z,w,h,d,angle=0,axis=2,spin=None):
        assert min(w,h,d)>0
        r=rot(angle,axis);r[:3,3]=[x,y,z]
        if spin is not None:r=spin@r
        size=np.array([w,h,d]);i=list(colors).index(m)
        buf=self.parts[self.current][0]
        for k in range(3):
            a,b=(k+1)%3,(k+2)%3
            if k==1:a,b=0,2
            for sign in (-1,1):
                order=[(-1,-1),(1,-1),(1,1),(-1,1)]
                if sign*(1 if k!=1 else -1)<0:order.reverse()
                buf.extend(r[:3,k]*sign);buf.append(int(m in lit))
                du,dv=[min(59,max(2,round(q*16))) for q in (size[a],size[b])]
                x0=i%8*64+2;y0=i//8*64+2
                for u,v in order:
                    p=np.zeros(3);p[k]=sign;p[a]=u;p[b]=v
                    buf.extend((r[:3,:3]@(p*size*.5))+r[:3,3])
                    buf.extend(((x0+(.22 if u<0 else du-.22))/512,(y0+(.22 if v>0 else dv-.22))/512))
        return self
    def line(self,m,p,q,w,d=None):
        v=np.array(q)-p;length=np.linalg.norm(v);v=v/length
        side=np.cross(v,(0,0,1) if abs(v[2])<.95 else (1,0,0));side/=np.linalg.norm(side)
        r=np.eye(4);r[:3,:3]=np.column_stack([side,v,np.cross(side,v)]);r[:3,3]=(np.array(q)+p)*.5
        return self.box(m,0,0,0,w,length,w if d is None else d,spin=r)
    def ring(self,m,x,y,z,r,w,d,count=16,axis=2,start=0,end=None):
        for i in range(start,end if end is not None else count):
            a=tau*i/count
            if axis==2:self.box(m,x+r*cos(a),y+r*sin(a),z,w,2*r*math.tan(pi/count),d,a)
            else:self.box(m,x+r*cos(a),y,z-r*sin(a),w,d,2*r*math.tan(pi/count),a,1)
        return self
    def chain(self,x,y,z,length,w=.08):
        n=max(1,round(length/(w*3.4)));h=length/n
        for i in range(n):
            l=y-h*(i+.5);f=i%2==0
            for sign in (-1,1):
                self.box('iron',x+sign*w*.68*f,l,z+sign*w*.68*(not f),w,h,w)
                self.box('steel' if sign==1 else 'iron',x,l+sign*h*.4,z,w*(2 if f else 1),w,w*(1 if f else 2))
        return self
    def framed(self,x,y,z,width,height,mat='night',rim='brass',depth=.16):
        self.box(mat,x,y,z,width,height,depth)
        for s in (-1,1):
            self.box(rim,x+s*(width*.5-.045),y,z+depth*.5,.09,height,.06)
            self.box(rim,x,y+s*(height*.5-.045),z+depth*.5,width-.18,.09,.06)
            for t in (-1,1):self.box('gold',x+s*(width*.5-.085),y+t*(height*.5-.085),z+depth*.5+.055,.105,.105,.07)
    def mesh(self,stream):
        parts=[(k,q,fn) for k,(q,fn) in self.parts.items() if q]
        assert parts
        def put(*vals):stream.write(struct.pack('>'+'i'*len(vals),*vals))
        def floats(q):stream.write(np.asarray(q,dtype='>f4').tobytes())
        def name(s):stream.write(struct.pack('>H',len(s)));stream.write(s.encode('ascii'))
        name(self.name);put(len(parts))
        bounds=[]
        for k,q,fn in parts:
            name(k);put(len(q)//24);floats(q)
            a=np.array(q).reshape((-1,24));xyz=a[:,4:].reshape((-1,5))[:,:3]
            bounds.append(np.unique(xyz,axis=0))
            assert np.isfinite(a).all() and (a[:,7::5]>=0).all() and (a[:,8::5]<=1).all()
        lo=np.ones(3)*1e9;hi=-lo
        def pose(t):
            nonlocal lo,hi
            for (_,_,fn),xyz in zip(parts,bounds):
                m=fn(t)[:3,:]
                floats(m)
                q=xyz@m[:,:3].T+m[:,3]
                lo=np.minimum(lo,q.min(0));hi=np.maximum(hi,q.max(0))
        pose(0)
        put(int(self.frames>0))
        if self.frames:
            name(self.clip);put(self.frames+1)
            for j in range(self.frames+1):pose(j/self.frames)
        floats([*lo,*hi])
        return {'boxes':sum(len(q)//144 for k,q,fn in parts),'parts':[k for k,q,fn in parts],'bounds':np.round([*lo,*hi],4).tolist(),'frames':self.frames}
bank={}
placements=[]
def make(key,*args):
    assert key not in bank
    obj=Model('dl_'+key,*args);bank[key]=obj;return obj
def place(key,x,y,z,yaw=0,scale=1,flag='',alt='',clip=''):
    model=bank[key]
    if model.frames and not clip:clip='loop:'+model.clip
    placements.append([f'dl_{len(placements)}',model.name,x,y,z,yaw,flag,'dl_'+alt if alt and alt!='-' else alt,clip,scale])
def save():
    from glass import emit
    atlas()
    emit(bank)
    with (OUT/'distant.bin').open('wb') as f:
        f.write(struct.pack('>ii',0x4e544831,len(bank)))
        catalog={k:m.mesh(f)for k,m in bank.items()}
    for row in placements:
        assert row[7] in ('','-') or row[7][3:] in bank
    (OUT/'distant.csv').write_bytes((''.join(','.join(map(str,row))+'\n' for row in placements)).encode('utf8'))
    (OUT.parents[2]/'catalog.json').write_text(json.dumps(catalog,indent=2),'utf8')
    print('Distant Light:',len(bank),'models',len(placements),'placements',sum(k['boxes']*6 for k in catalog.values()),'unique quads')
