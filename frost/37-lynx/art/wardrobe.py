"""Additional rigid pieces in the shipped bind space, using palette texels of each rig.
No repaint or resample of the base skin. Original matrices, anchors and attack tracks stay byte-identical.
"""
from rigstudy import *
from functools import lru_cache
TARGET=OUT.parents[2]/'FrostLynxLab/assets/frostlynxlab'
TARGET.mkdir(parents=True,exist_ok=True)
class Gear(Model):
    """A rig bone may be fitted in several passes. Preserve its earlier panels."""
    def part(self,key,fn=static):
        if key in self.parts:
            assert fn is static
            self.current=key
            return self
        return super().part(key,fn)
class Swatch:
    def __init__(self,img):
        im=Image.open(img).convert('RGBA')
        self.size=np.array(im.size)
        a=np.array(im);y,x=np.where(a[:,:,3]==255)
        self.xy=np.stack((x,y),axis=1)
        self.rgb=a[y,x,:3].astype('i4')
    @lru_cache(None)
    def texel(self,m):
        c=np.array(list(bytes.fromhex(colors[m])))
        j=np.sum((self.rgb-c)**2,axis=1).argmin()
        return self.xy[j]
    def __call__(self,m):
        return (self.texel(m)+.5)/self.size
def quad(m):
    for k,(q,fn) in m.parts.items():
        for f in np.asarray(q).reshape(-1,24):
            u,v=f[7:9]
            color=list(colors)[int(u*8)+8*int(v*8)]
            yield k,color,f[:3],f[4:].reshape(-1,5)[:,:3]
def ward(r):
    # Raise the buckler with shoulder and elbow pivots. A rigid wrist binds
    # the glove/strap together. The original lantern hand and FX never move.
    source=r.poses['sweep'];frames=source.astype('f8')
    upper,lower,hand,shield=[r.names.index(k) for k in ('LSleeve','LArm','LGlove','Buckler')]
    def ease(t):
        t=max(0,min(1,t));return t*t*(3-2*t)
    def turn(u,v,w):
        u=u/np.linalg.norm(u);v=v/np.linalg.norm(v)
        k=np.cross(u,v)
        norm=np.linalg.norm(k)
        if norm<1e-8:return np.eye(3)
        angle=math.atan2(norm,np.dot(u,v))*w
        x,y,z=k/norm
        s=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
        return np.eye(3)+s*sin(angle)+(s@s)*(1-cos(angle))
    for i,frame in enumerate(frames):
        u=ease(i/13)*ease((61-i)/16)
        if u==0:continue
        def move(joint,rotation,src,dst):
            bone=frame[joint];m=bone[:12].reshape((3,4))
            m[:,:3]=rotation@m[:,:3]
            m[:,3]=rotation@(m[:,3]-src)+dst
            bone[12:]=rotation@(bone[12:]-src)+dst
        shoulder=frame[upper,12:].copy();elbow=frame[lower,12:].copy()
        glove=frame[hand,12:].copy()
        arm=turn(elbow-shoulder,np.array([-.112,-.124,.244]),u)
        fore=turn(glove-elbow,np.array([-.12,.078,.199]),u)
        target=turn(frame[shield,:12].reshape(3,4)[:,2],np.array([.031,.066,1]),u)
        hinge=shoulder+arm@(elbow-shoulder);wrist=hinge+fore@(glove-elbow)
        move(upper,arm,shoulder,shoulder)
        move(lower,fore,elbow,hinge)
        for k in (hand,shield):move(k,target,glove,wrist)
        for j,k in ((upper,lower),(lower,hand),(hand,shield)):
            a,b=frame[j,12:],frame[k,12:]
            base=source[i,j,12:]-source[i,k,12:]
            assert abs(np.linalg.norm(a-b)-np.linalg.norm(base))<1e-6
    centre=frames[33,shield,:12].reshape(3,4)@np.array([.384,1.016,.345,1])
    assert abs(centre[0])<.36 and centre[1]>1.24 and centre[2]>.69,centre
    return struct.pack('>H4si',4,b'ward',len(frames))+frames.astype('>f4').tobytes()

def saveRig(key,gear,variant=''):
    r=Rig(key);sw=Swatch(SRC/'textures/entity'/(key+'.png'))
    verts=[];hot=[]
    for bone,c,n,points in quad(gear):
        idx=r.names.index(bone)
        (hot if c in lit else verts).extend([*pt,*n,*sw(c),idx,idx,0] for pt in points)
    a=np.asarray(verts+hot,dtype='>f4')
    l=r.lit
    mesh=np.concatenate([r.mesh[:l],a,r.mesh[l:]]).astype('>f4')
    ix=np.concatenate([np.where(r.indices>=l,r.indices+len(a),r.indices),np.arange(l,l+len(a))]).astype('>i4')
    clips=r.raw[r.tail:]
    if key=='watchman' and variant=='_chief':
        clips=struct.pack('>i',len(r.poses)+1)+ward(r)+clips[4:]
    packed=r.raw[:r.stop]+struct.pack('>ii',l+len(verts),len(mesh))+mesh.tobytes()+struct.pack('>i',len(ix))+ix.tobytes()+clips
    (TARGET/(key+variant+'.bin')).write_bytes(packed)
    print(key+variant,len(a)//24,'new cuboids')
def hound():
    m=Gear('courier')
    # The hound uses a Z-up skeleton and local pivot coordinates.
    m.part('Chest')
    # Worn rectangular buckles over the existing X-shaped leather harness.
    for sign in (-1,1):
        m.box('leather',sign*.424,.037,.046,.09,.239,.243,.53,0)
        for k in range(4):
            q=rot(.53+k*pi/2,0,(0,.037,.046))
            m.box('brass',sign*.475,.127,.046,.032,.029,.207,spin=q)
        m.box('umber',sign*.486,.054,.06,.025,.121,.023,.53,0)
    m.part('HarnessEnd')
    m.box('brass',0,-.041,-.052,.124,.039,.127)
    m.box('wood',0,-.065,-.052,.074,.021,.074)
    for k in ('EarL','EarR'):
        m.part(k);m.box('rime',.015 if k=='EarL' else -.015,.081,.269,.094,.084,.057,.12,0)
    # Light muzzle, layered winter ruff and pale ear tufts match the courier
    # silhouette. Keep teeth on the upper jowl so the lower jaw still opens.
    m.part('Head')
    for s in (-1,1):
        m.box('rime',.188*s,-.464,-.063,.078,.164,.109,-s*.058)
        m.box('snow',.183*s,-.5,-.156,.045,.059,.127,-.11,0)
        m.box('ink',.185*s,-.423,-.1,.066,.094,.035)
        for k in range(3):
            m.box(['steel','edge','stitch'][k],s*(.314+.019*k),-.269+.092*k,-.079-.033*k,.133,.188,.21,s*.41,1)
        m.box('rime',s*.249,-.353,.22,.187,.134,.033,-s*.242,1)
        m.box('ice',s*.206,-.383,.231,.086,.092,.032,-s*.242,1)
    m.part('Neck')
    for i in range(-2,3):
        m.box('rime' if abs(i)<2 else 'edge',i*.102,-.273,-.221+.058*abs(i),.134,.148,.349-.036*abs(i),-.16*i,1)
    sw=Swatch(SRC/'textures/entity/snow_hound.png')
    by={}
    for bone,c,n,q in quad(m):by.setdefault(bone,[]).extend([*pt,*sw(c),*n] for pt in q)
    raw=(SRC/'hound.hnd').read_bytes();b=Reader(raw);b.i();num=b.i()
    result=bytearray(raw[:8]);n=0
    for _ in range(num):
        i=b.tell();k=b.s();b.i();size=b.i()
        result.extend(raw[i:b.tell()-4]);add=by.get(k,[])
        result.extend(struct.pack('>i',size+len(add)))
        result.extend(b.read(size*32));result.extend(np.asarray(add,dtype='>f4').tobytes());n+=(size+len(add))//4
    result.extend(b.read());(TARGET/'hound.hnd').write_bytes(result)
    print('hound',n,'quads')
def watch():
    m=Gear('porter')
    m.part('Buckler')
    # Riveted timber shield, hide rim, fur collar and snow on one sleeve.
    for s in (-1,1):
        m.box('iron',.383+s*.131,.979,.286,.041,.511,.047)
        m.box('iron',.383,.979+s*.293,.286,.197,.038,.045)
        for j in (-1,1):
            m.box('steel',.383+s*.112,.979+j*.265,.286,.095,.037,.047,-s*j*.75)
            m.box('edge',.383+s*.109,.979+j*.209,.319,.033,.036,.03)
    for i in range(-1,2):m.box('wood' if i else 'oak',.383+i*.076,.979,.293,.074,.544,.018)
    m.part('Head')
    for s in (-1,1):
        m.box('steel',s*.184,1.854,.118,.074,.046,.172)
        m.box('facet',s*.174,1.823,.168,.063,.029,.084)
    m.part('RSleeve')
    for i in range(5):
        m.box('rime' if i%2 else 'snow',-.349-.032*i,1.588-.009*i,.031-.043*i,.089,.059,.116,.173)
        m.box('rime',-.476,1.525-.017*(i%3),.101-.048*i,.051,.097,.056)
    m.part('Coat')
    for s in (-1,1):
        for i in range(3):
            m.box('canvas' if i%2 else 'wool',s*(.087+.069*i),1.481+.042*i,.196-.029*i,.11,.119,.084,.33*s)
    saveRig('watchman',m)
    m.part('LSleeve')
    for i in range(3):
        m.box('brass',.405,1.385+.057*i,.132,.197,.034,.037,-.23)
    m.part('Buckler')
    # A full kite-shaped painted boss over the existing strapped timber.
    # No extension towards the hand and no new impact/contact marker.
    x=.384
    m.box('brass',x,1.016,.345,.39,.472,.047)
    m.box('brass',x,.76,.345,.279,.279,.046,pi/4)
    m.box('indigo',x,1.013,.368,.343,.433,.041)
    m.box('indigo',x,.774,.368,.24,.24,.039,pi/4)
    for i in range(4):
        m.box('stitch',x,1.015,.399,.276 if i%2==0 else .229,.022,.021,i*pi/4)
    for s in (-1,1):
        m.box('steel',x+s*.186,1.028,.324,.028,.444,.133)
        m.box('gold',x+s*.15,1.185,.403,.025,.026,.014,pi/4)
        m.box('brass',x+s*.079,.717,.394,.161,.018,.023,s*pi/4)
        m.box('gold',x+s*.009,1.014,.415,.052,.054,.03,pi/4)
    m.part('Coat')
    for s in (-1,1):
        for i in range(4):
            m.box('wool' if i%2==1 else 'rime',s*(.274+.045*i),1.589-.034*i,.031,.113,.132,.376,-s*.419)
    m.part('Head')
    m.box('brass',0,1.923,.194,.376,.052,.061)
    m.box('steel',0,1.942,.208,.146,.114,.044,pi/4)
    m.box('gold',0,1.943,.234,.075,.075,.016,pi/4)
    assert 'Lantern' not in m.parts
    saveRig('watchman',m,'_chief')
def bestiary():
    m=Gear('climber');m.part('Head')
    for s,side in ((-1,'L'),(1,'R')):
        m.part('Head')
        m.box('steel',s*.19,1.046,1.272,.084,.097,.285,-.13*s,1)
        m.box('rime',s*.197,1.091,1.334,.071,.043,.147,-.13*s,1)
        for tag,x,y,z in [('Front',.463,1.014,.613),('Rear',.398,.968,-.685)]:
            m.part(side+' '+tag+'.socket')
            m.box('bark',s*x,y,z,.152,.147,.05,pi/4)
            m.box('brass',s*x,y,z+.03,.115,.114,.032,pi/4)
            m.box('iron',s*x,y,z+.053,.061,.061,.029,pi/4)
    m.part('Chest')
    for i in range(3):
        m.box('rime',0,1.419-.037*i,.011+.184*i,.107,.079,.161,.157,0)
        m.box('ice',0,1.377-.037*i,.011+.184*i,.122,.052,.15,.157,0)
    m.part('Head')
    for s in (-1,1):
        m.box('ice',s*.132,1.008,1.422,.062,.047,.11,-.26*s,1)
        m.box('aqua',s*.136,.984,1.449,.044,.032,.066,-.26*s,1)
        m.box('rime',s*.123,.911,1.409,.049,.112,.069,.336,0)
    saveRig('ice',m)
    m=Gear('moth')
    for s,k in ((-1,'R'),(1,'L')):
        m.part('Fore'+k+'1')
        for side in (-1,1):
            m.box('iron',s*1.442,1.28,.108+.081*side,.30,.297,.046,pi/4)
            m.box('steel',s*1.442,1.28,.108+.111*side,.236,.234,.035,pi/4)
            m.box('iron',s*1.442,1.28,.108+.14*side,.146,.146,.03,pi/4)
            m.box('rime',s*1.442,1.28,.108+.167*side,.071,.071,.031,pi/4)
        # Paired rings in the fore and hind wings, pale tips and a dark
        # vein along the leading edge. Each piece moves with its own joint.
        m.part('Fore'+k+'2')
        for side in (-1,1):
            for i in range(4):
                m.box('stitch' if i%2==0 else 'rime',s*(1.744+.102*i),1.58-.066*i,.106+side*.075,.132,.158,.03,-.33*s)
            m.box('indigo',1.805*s,1.238,.119+side*.06,.317,.055,.033,-s*.512)
        m.part('Hind'+k+'1')
        for side in (-1,1):
            for i,c in enumerate(('steel','indigo','stitch')):
                w=.205-.061*i
                m.box(c,s*1.25,.618,side*(.064+.019*i),w,w,.024,pi/4)
        m.part('Hind'+k+'2')
        for i in range(3):
            m.box('ice',s*(1.478+.104*i),.578-.033*i,0,.081,.271,.092,-.44*s)
            m.box('rime',s*(1.415+.104*i),.457-.033*i,0,.066,.078,.073,-.44*s)
    saveRig('moth',m)
    m=Gear('valve');m.part('Sluice')
    # Two copper straps holding the grate; no loose tank above the hind legs.
    for s in (-1,1):
        m.box('leather',.728*s,1.199,-.357,.119,.378,.202,s*.12)
        m.box('brass',.777*s,1.179,-.36,.068,.186,.196)
        m.box('bark',.814*s,1.179,-.36,.032,.12,.136)
        m.box('oxide',.835*s,1.201,-.36,.029,.094,.042)
        m.box('brass',.513*s,1.401,-.866,.137,.118,.19,.28,0)
        m.box('oxide',.513*s,1.464,-.866,.058,.056,.06)
    saveRig('toad',m)
    m.part('Back')
    m.box('iron',0,1.439,-.596,.216,.56,.201)
    m.ring('brass',0,1.721,-.596,.458,.091,.114,12,1)
    for i in range(3):m.box('rust',0,1.731,-.596,.901,.078,.091,i*pi/3,1)
    m.box('oxide',0,1.829,-.596,.165,.136,.165)
    m.part('Skull')
    for s in (-1,1):
        m.box('rime',s*.51,1.215,1.032,.087,.14,.288,-.37*s,1)
    # Pair of copper lugs, reinforced ice visor and two outriggers.
    # All hardware attaches to the skull or the existing drain grate.
    m.part('Skull')
    for s in (-1,1):
        m.box('brass',s*.623,1.278,.781,.172,.349,.613,.061,0)
        m.box('iron',s*.635,1.274,1.089,.198,.238,.099,pi/4)
        m.box('gold',s*.635,1.274,1.151,.141,.139,.047,pi/4)
        m.box('indigo',s*.635,1.274,1.179,.073,.071,.02,pi/4)
        m.box('brass',s*.375,1.729,.625,.405,.071,.528,-s*.09)
        m.box('oxide',s*.368,1.763,.623,.366,.085,.317,-s*.09)
        m.box('rime',s*.368,1.812,.622,.304,.051,.281,-s*.09)
    m.part('Sluice')
    for s in (-1,1):
        x=.642*s
        m.box('iron',x,1.47,-.644,.271,.983,.256)
        for y in (1.411,1.664,1.909):
            m.box('brass',x,y,-.644,.312,.099,.311)
        m.box('oxide',x,2.053,-.644,.249,.229,.269)
        m.box('ink',x,2.076,-.484,.158,.149,.061)
        m.box('gold',x,2.147,-.644,.303,.062,.289)
        m.box('rime',x,2.173,-.644,.226,.069,.218)
    saveRig('toad',m,'_chief')
if __name__=='__main__':hound();watch();bestiary()
