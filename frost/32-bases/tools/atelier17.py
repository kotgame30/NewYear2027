"""Final machine shop. Build against the unmodified B16 export, not last run's meshes.
Pass the original RC5 game JAR, or an archive of the B16 resources from git.
Only the explicitly selected families are written. No runtime resource generator."""
from pathlib import Path
from math import hypot,sin,cos,radians,sqrt,prod
from copy import deepcopy
from collections import defaultdict, Counter
import zipfile,json,argparse
from make_power import ART,write,move
from iron_service import centre_icon,paired
from surfaces import PLANES,resolve
from atelier_stock import SERIES,CARDS,SLOTS,maps as alloy
from atelier_paper import FORMS,print_shop

def maps():
    alloy(); print_shop()

# Common shop datum. Width is 16 Minecraft pixels per block. The front is -Z,
# X grows to the observer's left. Large bases have the anchor in the right block.
WIDE={'turbo','generator','bank','shutter'}
TALL={'battery','bank','shutter','hatch','lock','secret'}
DOORS={'hatch','lock','shutter','secret','remote'}
ORIGIN='models/block/'
TILES='frostbases:block/power/'
SEED={}
REPORT=Counter()
MODIFIED=set()

def init(source):
    global SEED
    with zipfile.ZipFile(source) as jar:
        for name in jar.namelist():
            if 'assets/frostbases/models/' in name and name.endswith('.json'):
                SEED[name.split('assets/frostbases/')[1]]=jar.read(name)
    assert 'models/block/power/standard_dummy_kit.json' in SEED,'Use the export of RC5'
def old(path,required=True):
    if path in SEED:return json.loads(SEED[path])
    assert not required,path
    return {'ambientocclusion':False,'textures':{},'elements':[]}

def f(v):return round(v,4)

def face(key):
    if key[0]=='!':
        slot=FORMS.index(key[1:]);u,v=slot%4*4,slot//4*4
        return dict(texture='#folio17',uv=[u+.045,v+.045,u+3.955,v+3.955])
    if key[0]=='@':
        slot=list(CARDS).index(key[1:]);name='#ticket17'
    else:
        slot=SLOTS.index(key);name='#stock17'
    u,v=slot%8*2,slot//8*2
    return dict(texture=name,uv=[u+.025,v+.025,u+1.975,v+1.975])

def box(x,y,z,X,Y,Z,k='case',*,angle=0,axis='z',pivot=None,shine=False,**faces):
    a,b=[f(q) for q in (x,y,z)],[f(q) for q in (X,Y,Z)]
    assert all(-16<=u<v<=32 for u,v in zip(a,b)),(a,b,k)
    el=dict(zip(('from','to'),(a,b)))
    el['faces']={s:face(key) for s in PLANES if (key:=faces.get(s,k))}
    assert all(s in PLANES for s in faces),faces
    if angle:
        assert angle in (-45,-22.5,22.5,45)
        el['rotation']=dict(angle=angle,axis=axis,origin=[f(q) for q in (pivot or [(u+v)/2 for u,v in zip(a,b)])])
    if shine:el['neoforge_data']={'block_light':13,'sky_light':13}
    return el

def shape(e):return (*e['from'],*e['to'])
def mid(e):return [(x+y)/2 for x,y in zip(e['from'],e['to'])]
def dims(e):return [y-x for x,y in zip(e['from'],e['to'])]
def displaced(e,dx=0,dy=0,dz=0):
    return move([e],dx,dy,dz)[0]

def contained(es):
    """Prune buried faces on unrotated, solid housing parts. Holes, glass,
    paper labels and empty panel cuts are never used as occluders."""
    occluders=[]
    for j,e in enumerate(es):
        if len(e['faces'])==6 and 'rotation' not in e and all(t['texture']=='#stock17' for t in e['faces'].values()):
            occluders.append((j,e['from'],e['to']))
    out=[]
    for j,e in enumerate(es):
        if 'rotation' in e or min(dims(e))<=0:out.append(e);continue
        lo,hi=e['from'],e['to'];fs=dict(e['faces'])
        for s in e['faces']:
            a,high,_,_=PLANES[s];u=(a+1)%3;v=(u+1)%3
            depth=(hi if high else lo)[a]
            for other,x,X in occluders:
                if other==j or x[u]>lo[u] or x[v]>lo[v] or X[u]<hi[u] or X[v]<hi[v]:continue
                if x[a]<=depth<X[a] if high else x[a]<depth<=X[a]:
                    fs.pop(s);break
        if fs:out.append({**e,'faces':fs})
    return out

def emit(rel,model,ser,trim=True):
    es=model['elements']
    if trim:es=contained(es)
    es=resolve(es)
    assert len(es)>0,rel
    used={q['texture'][1:] for e in es for q in e['faces'].values()}
    model['elements']=es
    model['textures'].setdefault('particle',TILES+'chip_'+ser)
    for key,prefix in [('stock17','atelier_'),('ticket17','tickets_'),('folio17','folio_')]:
        if key in used:model['textures'][key]=TILES+prefix+ser
    for e in es:
        assert all(-16<=a<=b<=32 for a,b in zip(e['from'],e['to'])),(rel,shape(e))
        for v in e['faces'].values():
            assert v['texture'][1:] in model['textures'],(rel,v)
    if 'display' in model and 'gui' in model['display']:centre_icon(paired(model['display']),es)
    write(ART/rel,model)
    MODIFIED.add(rel)
    REPORT['faces']+=sum(len(e['faces']) for e in es)

class Rig:
    def __init__(self,kind,idx):
        self.kind=kind;self.i=idx;self.s=SERIES[idx]
        self.nii=idx==0;self.gru=idx==1;self.lab=idx==2
        self.w=32 if kind in WIDE else 16
        self.h=32 if kind in TALL else 16
        self.root=ORIGIN+('entrance/' if kind in DOORS else 'power/')+self.s+'_'+kind+'_'
        self.kitshift=((16-self.w)/2,(16-self.h)/2,-5 if kind in ('call','meter','remote') else 0)
        if kind in ('core','vault'):self.root=ORIGIN+'device/'+self.s+'_'
        self.edits={}
        self.new=defaultdict(list)
        self.icons=set()
        self.select('body',kind not in ('core','vault'))
    def pick(self,*colours):return colours[self.i]
    def path(self,name):
        if name=='kit' and self.kind in ('core','vault'):return ORIGIN+self.kind+'_'+self.s+'.json'
        return self.root+name+'.json'
    def select(self,name='body',icon=False):
        self.part=name
        if icon:self.icons.add(name)
        return self
    def orig(self,part):
        if part not in self.edits:
            self.edits[part]=old(self.path(part),part in ('body','kit'))
            if part=='body' and self.w==32:
                self.edits[part]['elements']=move(self.edits[part]['elements'],16)
        return self.edits[part]
    def remove(self,test,parts=('body',)):
        # Match only the original pieces which are actually present in the
        # corresponding closed kit. Clearance cuts never change anchors.
        signatures=set()
        for part in parts:
            es=self.orig(part)['elements']
            keep=[]
            for e in es:
                if not test(e):keep.append(e);continue
                signatures.add(shape(displaced(e,*self.kitshift)))
            self.edits[part]['elements']=keep
        self.orig('kit')['elements']=[e for e in self.orig('kit')['elements'] if shape(e) not in signatures]
    def bounds(self,part):
        es=self.orig(part)['elements']
        return tuple(min(e['from'][i] for e in es) for i in range(3))+tuple(max(e['to'][i] for e in es) for i in range(3))
    def clean(self):
        # A fresh silhouette. Retain the kit's render settings, but never
        # leave old fittings floating in it after removing the housing.
        self.orig('body')['elements']=[]
        self.orig('kit')['elements']=[]
        return self
    def sample(self,*parts,delta=(0,0,0)):
        # Add only the known closed pose. Never bake active flags or a
        # player's inventory into the handheld version.
        kit=self.orig('kit')
        for part in parts:
            source=self.orig(part)
            es=move(source['elements']+self.new[part],*(a+b for a,b in zip(self.kitshift,delta)))
            for e in es:
                for v in e['faces'].values():
                    name=v['texture'][1:]
                    if name in ('stock17','ticket17','folio17'):continue
                    tex=source['textures'][name]
                    if name in kit['textures'] and kit['textures'][name]!=tex:name=part+'_'+name
                    kit['textures'][name]=tex
                    v['texture']='#'+name
            kit['elements'].extend(es)
        return self
    def strip(self,*parts):
        self.remove(lambda _:True,parts or ('body',))
        return self
    def b(self,*a,**kw):
        self.new[self.part].append(box(*a,**kw))
    def ticket(self,x,y,z,X,Y,Z,side='north',key=None,**kw):
        self.b(x,y,z,X,Y,Z,self.pick('brushed','dark','paper'),**{side:'@'+(key or self.kind)},**kw)
    def drum(self,x,y,r,z,Z,key,cap=None,back=None,count=5,**kwargs):
        # A lathe with three, five or seven linearly cut chords. All chord
        # edges share the same UV grid so the cap reads as one surface.
        assert count%2==1 and count>=3
        step=2*r/count
        for n in range(count):
            Y=y+r-n*step
            w=min(r,sqrt(r*r-abs(r-(n+.5)*step)**2)*1.028)
            q=box(x-w,Y-step,z,x+w,Y,Z,key,north=cap or key,south=back or key,**kwargs)
            for s in ('north','south'):
                if s not in q['faces']:continue
                u,v,U,V=q['faces'][s]['uv']
                q['faces'][s]['uv']=[f(u+(1-w/r)*.975),f(v+1.95*n/count),f(U-(1-w/r)*.975),f(v+1.95*(n+1)/count)]
            self.new[self.part].append(q)
    def ring(self,x,y,r,width,z,Z,k,skip=(),**kwargs):
        # Open eight-piece casting, usable around a moving bore. The
        # chord ends overlap slightly so there are no light leaks.
        for j in range(8):
            if j in skip:continue
            u=x+r*cos(radians(45*j));v=y+r*sin(radians(45*j))
            a,b=width*.5,(r+width*.5)*.417
            if j%4==2:a,b=b,a
            self.b(u-a,v-b,z-.013*(j%2),u+a,v+b,Z+.008*(j%2),k,
                   angle=0 if j%2==0 else 45 if j%4==1 else -45,**kwargs)
    def bezel(self,x,y,z,r,frame='chrome',glass='lens',back='dark',count=5):
        self.drum(x,y,r,z+.13,z+.66,back,frame,count=count)
        self.drum(x,y,r*.79,z,z+.185,frame,glass,count=count)
    def can(self,x,z,r,y,Y,k,axis='y',cap='bolt',steps=5):
        # Vertical orientation. The equivalent end plates on X use rail().
        assert axis=='y'
        h=2*r/steps
        for j in range(steps):
            z0=z-r+h*j;w=min(r,sqrt(r*r-(z0+h*.5-z)**2)*1.025)
            e=box(x-w,y,z0,x+w,Y,z0+h,k,up=cap,down=cap)
            for side in ('up','down'):
                a,b,c,d=e['faces'][side]['uv']
                t=j if side=='up' else steps-1-j
                e['faces'][side]['uv']=[f(a+.975*(1-w/r)),f(b+1.95*t/steps),f(c-.975*(1-w/r)),f(b+1.95*(t+1)/steps)]
            self.new[self.part].append(e)
    def rail(self,x,X,y,z,r,k,cap='bolt'):
        self.b(x,y-r*.56,z-r,X,y+r*.56,z+r,k,west=cap,east=cap)
        for side in (-1,1):
            t=y+side*.78*r
            self.b(x,t-.22*r,z-r*.59,X,t+.22*r,z+r*.59,k)
    def plate(self,x,y,z,w,h,d,key='rim',panel=None):
        self.b(x-w/2,y-h/2,z,x+w/2,y+h/2,z+d,key,north=panel or key)
    def valve(self,x,y,z,r=1.5,k='rubber',centre='bolt'):
        self.drum(x,y,r,z+.28,z+.9,'steel','brushed')
        self.drum(x,y,r*.84,z,z+.43,k,centre)
        self.b(x-.09*r,y+.24*r,z-.049,x+.09*r,y+.78*r,z+.05,'white')
    def meter(self,x,y,z,r,moving=False):
        self.bezel(x,y,z,r,self.pick('dark','chrome','brass'),'scale' if moving else 'dial','steel',7 if r>2 else 5)
    def spindle(self,x,y,z,X,Y,Z,k='chrome'):
        self.b(x,y,z,X,Y,Z,k)
        w=(X-x)*.12;d=(Z-z)*.12
        for a,b in [(y,y+.56),(Y-.56,Y)]:
            self.b(x-w,a,z-d,X+w,b,Z+d,'steel',up='bolt')
    def clutch(self,x,y,z,r,axis='z',key='copper',axle='bolt'):
        # Teeth are spaced 45 degrees apart. Rotate the companion by 22.5.
        assert axis=='z'
        self.drum(x,y,r*.77,z,z+.47,key,'rotor',count=5)
        for j in (0,45):
            for a,b in ((r,.153*r),(.153*r,r)):
                self.b(x-a,y-b,z+.075+(j/400),x+a,y+b,z+.39+(j/600),key,angle=j)
        self.b(x-.23*r,y-.23*r,z-.21,x+.23*r,y+.23*r,z+.61,'steel',north=axle)
    def fasten(self,x,y,z,r=.32,k='nickel',facekey='bolt'):
        self.b(x-r,y-r,z,x+r,y+r,z+.26,k,north=facekey)
    def rib(self,x,y,z,X,Y,Z,k,cut=.65):
        self.b(x,y+cut,z,X,Y-cut,Z,k)
        self.b(x+cut,y,z,X-cut,y+cut,Z,k)
        self.b(x+cut,Y-cut,z,X-cut,Y,Z,k)
    def top(self,x,y,z,X,Y,Z,k,cut=.61):
        self.b(x,y,z+cut,X,Y,Z-cut,k)
        self.b(x+cut,y,z,X-cut,Y,z+cut,k)
        self.b(x+cut,y,Z-cut,X-cut,Y,Z,k)
    def emit(self):
        for part in sorted(self.icons):
            bits=self.new[part]
            if bits:
                if self.kind in ('core','vault'):
                    # Node uses a 16-by-16 source for a two-block safe,
                    # and two separate full-size bays for the command unit.
                    # Transform rotation centres by exactly the same map.
                    def into_kit(pt):
                        x,y,z=pt
                        if self.kind=='vault':return [f(2*x-8),f(2*y-8),z]
                        return [x,f(y+(-8 if part=='base' else 8)),z]
                    copy=deepcopy(bits)
                    for e in copy:
                        for k in ('from','to'):e[k]=into_kit(e[k])
                        if 'rotation' in e:e['rotation']['origin']=into_kit(e['rotation']['origin'])
                    self.new['kit'].extend(copy)
                elif self.kind=='wind':
                    new=deepcopy(bits)
                    for e in new:
                        for pt in ('from','to'):e[pt][1]=f(e[pt][1]*.73+(8 if part in ('tower','act') else -15.36))
                        if 'rotation' in e:
                            e['rotation']['origin'][1]=f(e['rotation']['origin'][1]*.73+(8 if part in ('tower','act') else -15.36))
                    self.new['kit'].extend(new)
                else:self.new['kit'].extend(move(bits,*self.kitshift))
        for part in sorted(set(self.edits)|set(self.new)):
            data=self.orig(part)
            es=data['elements']+self.new[part]
            if not es:continue
            if part=='body' and self.w==32:es=move(es,-16)
            data['elements']=es
            emit(self.path(part),data,self.s)
        REPORT['models']+=1
