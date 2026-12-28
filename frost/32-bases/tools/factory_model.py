"""Late surface and solid-tooling pass for Gru and Doofenshmirtz.
A separate namespace for the dies makes the pass idempotent on a clean bake,
on the checked-in assets and after edits to any one older generator.
Coordinates are in sixteenths of a block; north faces the viewer.
"""
import json
from copy import deepcopy
from math import sqrt
from pathlib import Path
from collections import Counter
import make_power as P
from surfaces import resolve
from iron_service import centre_icon
from factory_ink import NOTES,uv
from factory_dials import changes
from iron_roof import compressed
from atomic_art import put

GRU='despicable'
DOOF='phineas'
VIEWS=('north','south','east','west','up','down')
GATES={'hatch','lock','shutter','secret','remote'}
WIDE={'shutter','generator','bank','turbo'}
TALL={'shutter','bank','battery','hatch','lock'}
GUNS={'lancer','ratchet','squall','dummy'}
BIND={'factory':'frostbases:block/power/field_factory','scrap':'frostbases:block/power/field_scrap'}
STOCK='frostbases:block/power/field_factory'


def own(e):
    return all(f['texture'] in ('#factory','#scrap') for f in e['faces'].values())


def file(base,style,kind,part):
    if kind in ('core','vault'):
        if part=='kit':return base/f'{kind}_{style}.json'
        return base/'device'/f'{style}_{part}.json'
    return base/('entrance' if kind in GATES else 'power')/f'{style}_{kind}_{part}.json'


class Mould:
    def __init__(self,style,kind):
        self.style=style
        self.kind=kind
        self.lab=style==DOOF
        self.parts={}
        self.kit=[]
        self.part('body')

    def part(self,key,show=None):
        self.key=key
        self.layer=self.parts.setdefault(key,[])
        if show is None:
            show=key in ('body','head','act','yaw','carriage','case','base','closed','leaf')
        self.packed=show
        return self

    def b(self,x,y,z,X,Y,Z,mat,*,angle=0,axis='z',light=0,center=None,**sides):
        """One solid. Panels receive entire art islands, even on animated parts."""
        a=[round(q,4) for q in (x,y,z)]
        b=[round(q,4) for q in (X,Y,Z)]
        assert all(-16<=u<v<=32 for u,v in zip(a,b)),(self.kind,self.key,mat,a,b)
        assert not set(sides).difference(VIEWS),sides
        faces={}
        for side in VIEWS:
            token=sides.get(side,mat)
            if token is None:continue
            faces[side]=uv(*token) if isinstance(token,tuple) else uv(token)
        e={'from':a,'to':b,'faces':faces}
        if angle:
            assert angle in (-45,-22.5,22.5,45)
            e['rotation']={'angle':angle,'axis':axis,'origin':list(center) if center else [round((u+v)*.5,4) for u,v in zip(a,b)]}
        if light:e.update(shade=False,neoforge_data={'block_light':light,'ambient_occlusion':False})
        self.layer.append(e)
        if self.packed:self.kit.append((self.key,e))
        return e

    def disc(self,x,y,z,Z,r,key,mat='chrome',n=7,back=None,light=0):
        """Continuous UV across a stepped front, solid turned side walls."""
        for i in range(n):
            c=sqrt(1-((i+.5)*2/n-1)**2);w=c*r
            q=((1-c)*.5,1-(i+1)/n,(1+c)*.5,1-i/n)
            self.b(x-w,y-r+2*r*i/n,z,x+w,y-r+2*r*(i+1)/n,Z,mat,north=(key,q),
                   south=(back,q) if back else None,up=mat if i>=n//2 else None,
                   down=mat if i<=n//2 else None,light=light)

    def pot(self,x,z,y,Y,r,mat,cap=None,n=5,light=0):
        """Cylinder vertical to the deck, on a separate control or support."""
        for i in range(n):
            c=sqrt(1-((i+.5)*2/n-1)**2);w=c*r
            q=((1-c)*.5,i/n,(1+c)*.5,(i+1)/n)
            self.b(x-w,y,z-r+2*r*i/n,x+w,Y,z-r+2*r*(i+1)/n,mat,up=(cap or mat,q),
                   north=mat if i<=n//2 else None,south=mat if i>=n//2 else None,light=light)

    def valve(self,x,z,y,Y,r,key='tube_i',wire=False):
        """Glass bolted into a stepped collar. Wire does not hide the liquid level."""
        rim='copper' if self.lab else 'riveted'
        band='china' if self.lab else 'chrome'
        self.pot(x,z,y+.12,Y-.28,r*.83,key,n=5)
        for t in (y,Y-.42):
            self.pot(x,z,t,t+.42,r,rim,'slot',n=5)
            self.b(x-r*.69,t+.12,z-r-.036,x+r*.69,t+.31,z-r+.15,band)
        if wire:
            for j in range(3):
                v=y+.7+(Y-y-1.6)*j/3
                self.b(x-r*.96,v,z-r*.92,x+r*.96,v+.22,z+r*.88,rim,
                       north='spring',angle=22.5 if j%2==0 else -22.5)

    def rail(self,x,y,z,X,Y,Z,t):
        """Raised armour lip with opposite chamfers."""
        cut=min((Y-y)*.3,(X-x)*.24,.49)
        self.b(x+cut,y,z,X-cut,y+cut,Z,t,up=None)
        self.b(x,y+cut,z,X,Y-cut,Z,t)
        self.b(x+cut,Y-cut,z,X-cut,Y,Z,t,down=None)

    def bolt(self,x,y,z,Z,r=.27):
        self.b(x-r,y-r,z,x+r,y+r,Z,'midnight',north='chrome',south='chrome',angle=45)

    def slip(self,which,face,x,y,z,w,h,depth=.17):
        """A clamped reminder facing one side of the real metal case."""
        assert which in NOTES and face in ('north','south','east','west')
        paper='china'
        if face in ('north','south'):
            s=1 if face=='south' else -1
            a,b=sorted([z,z+s*depth])
            self.b(x-w/2,y-h/2,a,x+w/2,y+h/2,b,paper,**{face:which})
            a,b=sorted([z+s*(depth+.045),z+s*(depth-.055)])
            self.b(x-w*.14,y+h/2-.23,a,x+w*.14,y+h/2+.24,b,'copper')
        else:
            s=1 if face=='east' else -1
            a,b=sorted([x,x+s*depth])
            self.b(a,y-h/2,z-w/2,b,y+h/2,z+w/2,paper,**{face:which})
            a,b=sorted([x+s*(depth+.045),x+s*(depth-.055)])
            self.b(a,y+h/2-.23,z-w*.14,b,y+h/2+.24,z+w*.14,'copper')

    def display(self,key):
        if self.kind=='core':return (0,8 if key=='head' else -8,0)
        if self.kind=='vault':return None
        if self.kind in ('meter','call','remote'):return (0,0,-5)
        return (8 if self.kind in WIDE and key=='body' else -8 if self.kind in WIDE else 0,
                -8 if self.kind in TALL else 0,0)

    def bake(self,root,src):
        snapshots=[]
        for key,e in self.kit:
            shift=self.display(key)
            if self.kind=='wind':snapshots+=compressed([e],key)
            elif shift is not None:snapshots+=P.move([e],*shift)
        if snapshots:self.parts.setdefault('kit',[]).extend(snapshots)
        for key,parts in self.parts.items():
            dest=file(src,self.style,self.kind,key)
            if not parts and not dest.exists():continue
            assert dest.exists(),dest
            obj=json.loads(dest.read_bytes())
            assert 'elements' in obj,dest
            old=[v for v in obj['elements'] if not own(v)]
            service_lid(old,self.kind,key)
            if self.style==GRU:recoat(obj,old,self.kind)
            else:changes(obj,old,self.kind)
            # Original buttons and moving parts always have priority. Only trim
            # is clipped. No accumulated differences on a second invocation.
            elements=[v for v in resolve(parts+old) if own(v)]+old
            for slot in BIND:obj['textures'].pop(slot,None)
            obj['textures'].update({k:v for k,v in BIND.items() if any(
                f['texture']=='#'+k for e in elements for f in e['faces'].values())})
            if elements==obj['elements'] and not parts and obj==json.loads(dest.read_bytes()):continue
            obj['elements']=elements
            if 'display' in obj and 'gui' in obj['display'] and key=='kit' and self.kind not in ('vault','core'):
                centre_icon(obj['display'],elements)
            export(root/dest.relative_to(src),obj)


def service_lid(elements,kind,part):
    """Machine the stock seat, not the player-facing frame or neighbouring cell.
    Older universal casings put an opaque lid in front of the service hatch.
    The FE plug, fasteners, item mounts and all unrelated castings stay put."""
    if part not in ('body','kit'):return
    if kind not in ('viewer','patrol','moth','booster'):return
    for e in elements:
        a,b=e['from'],e['to']
        face=e['faces'].get('south',{}).get('texture','')
        if face!='#skin':continue
        if kind=='booster':
            if a==[0,0,12.88] and b==[16,16,15.92]:b[2]=14.61
        elif a[2]==14.55 and b[2]==15.99 and b[0]-a[0]>6:
            b[2]=14.79


def recoat(obj,elements,kind):
    """Catch the old yellow castings on backs, ducts, brackets and item icons.
    Keep indicator bulbs, safety paint, the brass bell, and actual character skin."""
    labels=obj['textures']
    for e in elements:
        ranges=[b-a for a,b in zip(e['from'],e['to'])]
        for side,f in e['faces'].items():
            ref=labels.get(f['texture'][1:],'').split('/')[-1]
            if ref not in ('despicable','night_despicable','iron_marks'):continue
            uv0=f['uv']
            i,j=int(min(uv0[0],uv0[2])//2),int(min(uv0[1],uv0[3])//2)
            cell=i+j*8
            dims=(0,1) if side in ('north','south') else (1,2) if side in ('east','west') else (0,2)
            area=ranges[dims[0]]*ranges[dims[1]]
            if ref=='iron_marks':
                if cell!=25:continue
                key='clean'
            elif cell in (12,42) and area>=17 and kind not in ('beam','bell') and 'neoforge_data' not in e:
                key='alumin' if kind in ('lens','periscope','crank') else 'steelblue'
            else:continue
            face=uv(key)
            u,v,U,V=face['uv']
            f['uv']=[round(a+(old-b)*1.954/1.95,5) for a,b,old in zip((u,v,u,v),(2*i+.025,2*j+.025)*2,uv0)]
            # Keep material remaps separate from trim so re-baking preserves them.
            f['texture']='#fresh_metal'
            labels['fresh_metal']=STOCK


def export(path,obj):
    head=obj.copy()
    el=head.pop('elements')
    assert el and all(any(True for _ in q['faces']) for q in el),path
    for q in el:
        assert all(-16<=lo<=hi<=32 for lo,hi in zip(q['from'],q['to'])),path
        for f in q['faces'].values():
            assert f['texture'][1:] in head['textures'],(path,f)
            assert all(-.0001<=n<=16.0001 for n in f.get('uv',[])),(path,f)
    out=json.dumps(head,indent=2)[:-2]+',\n  "elements": [\n    '
    out+=',\n    '.join(json.dumps(q,separators=(',',':')) for q in el)+'\n  ]\n}\n'
    path.parent.mkdir(parents=True,exist_ok=True)
    put(path,out.encode('utf8'))
