"""Handheld product line. +Z is the face seen by the operator. -Z is the working end.
Each joint lives in model units and is clipped only against its own rigid body.
The complete neutral pose is also baked for inventories, machines and dropped items.
"""
from collections import defaultdict
from copy import deepcopy
from math import sqrt
import json
from atomic_art import put
from iron_service import centre_icon, paired
from surfaces import PLANES, resolve
from turret_geometry import exterior
from field_ink import uv, SKINS


def pose(angles,offset=(0,0,0),scale=1):
    return dict(rotation=angles,translation=offset,scale=[scale]*3)


def display(gui=(15,-24,-8),first=(-14,-12,-6),shift=(-1,2.4,-1.25),size=.52,
            third=(6,-17,0),carry=(0,2.5,1.1),grip=.52,flat=False):
    return paired({
        "gui":pose(gui),
        "firstperson_righthand":pose(first,shift,size),
        "thirdperson_righthand":pose(third,carry,grip),
        "fixed":pose((0,0,0) if not flat else (22,66,-12),scale=.81 if not flat else .64),
        "ground":pose((0,0,-12) if not flat else (0,15,0),(0,3,0),.35),
    })


def save(path,obj):
    data=(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n').encode()
    path.parent.mkdir(parents=True,exist_ok=True)
    put(path,data)


def tidy(x):return round(x,4)


class Kit:
    def __init__(self,key):
        self.key=key
        self.pieces=defaultdict(list)
        self.live=set()
        self.display=display()
        self.overrides=[]
        self.dynamic=False

    def hand(self,*args,**kw):
        self.display=display(*args,**kw)

    def inactive(self,*pieces):
        """Overlay-only parts such as an exposed terminal, molten tin, a lit bulb."""
        self.live.update(pieces)

    def box(self,x,y,z,X,Y,Z,k,g='body',axis='z',angle=0,pivot=None,**skin):
        assert x<X and y<Y and z<Z,(self.key,k,x,y,z,X,Y,Z)
        assert not skin.keys()-set("udnswe"),skin.keys()
        a=[tidy(i) for i in (x,y,z)]
        b=[tidy(i) for i in (X,Y,Z)]
        assert all(-16<=v<=32 for v in a+b)
        sides={}
        for d in PLANES:
            cut=skin.get(d[0],k)
            if cut:
                ref,tile=uv(cut)
                sides[d]={"texture":"#"+ref,"uv":list(tile)}
        part={"from":a,"to":b,"faces":sides}
        if angle:
            assert angle in (-45,-22.5,22.5,45) and axis in "xyz"
            if pivot is None:pivot=[(s+t)/2 for s,t in zip(a,b)]
            part["rotation"]=dict(origin=[tidy(i) for i in pivot],axis=axis,angle=angle)
        self.pieces[g].append(part)

    def bevel(self,x,y,z,X,Y,Z,k,r=.48,g='body',edge=None,**skin):
        """Shallow shoulders keep a wide, unbroken graphic field on the front and back."""
        assert 0<2*r<min(X-x,Y-y)
        self.box(x+r,y,z,X-r,Y,Z,k,g,**skin)
        for u in (x,X-r):
            self.box(u,y+r,z,u+r,Y-r,Z,edge or k,g)

    def round(self,x,y,z,X,Y,Z,k,axis='z',g='body',count=3,**caps):
        """Stepped turning with the end print continuous across the lands.
        Each slice consumes a crop of the cap in its native Minecraft UV direction.
        """
        i="xyz".index(axis)
        j=1 if i!=1 else 2
        u=3-i-j
        a=[x,y,z]
        b=[X,Y,Z]
        assert count%2==1
        for n in range(count):
            lo,hi=a[:],b[:]
            lo[j]+=n/count*(b[j]-a[j])
            hi[j]-=(count-n-1)/count*(b[j]-a[j])
            t=abs(2*(n+.5)/count-1)
            bite=(1-sqrt(1-t*t))*.5*(b[u]-a[u])
            lo[u]+=bite
            hi[u]-=bite
            self.box(*lo,*hi,k,g,**caps)
            for d,face in self.pieces[g][-1]["faces"].items():
                a0,_,s,t=PLANES[d]
                if a0!=i:continue
                rect=face["uv"][:]
                for h,v in enumerate((s,t)):
                    q=abs(v)-1
                    span=b[q]-a[q]
                    l,r=(lo[q]-a[q])/span,(b[q]-hi[q])/span
                    if v<0:l,r=r,l
                    f=face["uv"]
                    delta=rect[h+2]-rect[h]
                    f[h]=round(rect[h]+l*delta,6)
                    f[h+2]=round(rect[h+2]-r*delta,6)

    def dial(self,x,y,z,Z,r,k,cap=None,g='body',count=5):
        self.round(x-r,y-r,z,x+r,y+r,Z,k,g=g,s=cap or k,count=count)

    def shell(self,data,scale=None):
        obj=dict(ambientocclusion=False,textures=SKINS,elements=data)
        if scale:
            obj['display']=centre_icon(deepcopy(scale),data)
        return obj

    def bake(self,root,variant=None):
        directory=root/"models/item"
        groups={k:resolve(exterior(p)) for k,p in self.pieces.items()}
        neutral=resolve([e for k,parts in groups.items() if k not in self.live for e in parts])
        full=self.shell(neutral,self.display)
        if self.overrides:full["overrides"]=self.overrides
        name=self.key if variant is None else "field/"+variant
        save(directory/(name+".json"),full)
        if not self.dynamic:return ()
        assert "body" in groups
        for k,parts in groups.items():
            save(directory/"field"/(self.key+"_"+k+".json"),self.shell(parts))
        return tuple(groups)
