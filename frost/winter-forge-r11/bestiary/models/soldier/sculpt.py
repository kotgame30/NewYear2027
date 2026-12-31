"""Clockwork sentry. Rigid wooden pieces in local coordinates, 24 per block."""
import sys
from pathlib import Path
if not (Path(__file__).parent/'art'/'mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

red=bark('ae202f');scarlet=bark('c33037');edge=bark('7e1420')
wine=bark('521321');piping=bark('e25347')
navy=bark('1a2549');blue=bark('26345c');indigo=bark('121937')
boot=bark('20202b');welt=bark('363542');sole=stone('171821')
maple=bark('e9b38e');maple2=bark('da9974');rosy=bark('ca4541')
ivory=bark('f3e5d6');fur=bark('e2d4c3');chin=bark('c58261')
jet=stone('100c16');moustache=bark('221b25')
aureate=metal('e8aa51');rim=metal('ffd176');tarnish=metal('a46632')
plated=metal('da9c4b');keygold=metal('eeb560')
pin=bark('c3885d');hub=bark('92613e')
walnut=bark('62362b');grain=bark('8a4c34');burnished=metal('494c63')
honey=hot('ff9932');glint=hot('fff0a5')
# Limb lengths include the centres of the pinned, articulated joints.
HIPS=18.6
THIGH=8.35
CALF=7.8
ANKLE=HIPS-THIGH-CALF
SHOULDER=9.14
UPPER=5.86
REACH=6.96
MOUTH=12.8

def octagon(w,d,r,y,x=0,z=0):
    a=w*.5;b=d*.5
    return [(x+u,y,z+v)for u,v in [(-a+r,b),(a-r,b),(a,b-r),(a,-b+r),(a-r,-b),(-a+r,-b),(-a,-b+r),(-a,b-r)]]
def plank(b,m,rows):
    b.solid(m,[octagon(w,d,r,y,0,z[0] if z else 0)for y,w,d,r,*z in rows])
def nail(b,a,axis,r,paint=rim):
    b.beam(paint,a,add(a,mul(axis,.21)),r,n=8,tip=.81)
def button(b,x,y,z,s=.99):
    b.box(tarnish,(x,y,z),(s+.15,s+.15,.25),b=.046)
    b.box(aureate,(x,y,z+.13),(s,s,.23),b=.047)
    nail(b,(x,y,z+.21),(0,0,1),s*.48)
def emblem(h):
    # Recessed plate and a raised six-arm brass snow crystal.
    for j in range(6):
        ang=j*pi/3
        def p(x,y,z=4.64):
            return (x*cos(ang)+y*sin(ang),4.49+y*cos(ang)-x*sin(ang),z)
        h.beam(aureate,p(0,.14),p(0,2.01),.364,.27)
        for k in [-1,1]:
            h.beam(rim,p(0,1.12,4.68),p(k*.56,1.60,4.68),.281,.23)
    h.beam(rim,(0,4.49,4.55),(0,4.49,4.89),.81,n=6)
    nail(h,(0,4.49,4.85),(0,0,1),.42,plated)
def shako(head):
    h=head.bone('shako',(0,5.83,-.06))
    plank(h,navy,[(.18,9.94,8.48,.5),(.54,10.09,8.52,.52),(7.7,10.29,8.89,.52),(7.86,9.99,8.72,.52)])
    plank(h,indigo,[(-.07,10.18,8.81,.66),(.09,10.43,8.98,.65),(.64,10.38,8.92,.56)])
    # Visor is a separate curved ledge over the eyes.
    outline=[(-5.09,3.54),(-4.84,4.56),(-3.43,5.16),(-1.32,5.41),(1.32,5.41),(3.43,5.16),(4.84,4.56),(5.09,3.54)]
    h.solid(boot,[[(x,y,z)for x,z in outline]for y in (-.12,.43)])
    for y,w,d,thick in [(.6,10.32,8.82,.58),(7.22,10.49,9.08,.76)]:
        plank(h,aureate,[(y,w-.09,d-.1,.5),(y+.085,w,d,.5),(y+thick-.08,w,d,.5),(y+thick,w-.12,d-.11,.47)])
    plank(h,indigo,[(7.94,10.1,8.76,.49),(8.025,10,8.6,.48)])
    for k in [-1,1]:
        for y in [1.61,6.53]:
            h.box(plated,(k*4.25,y,4.42),(.75,.78,.26),b=.059)
            nail(h,(k*4.25,y,4.53),(0,0,1),.31)
            h.box(plated,(k*5.12,y,-3.37),(.29,.72,.72),b=.045)
        h.box(tarnish,(k*3.86,4.22,-4.42),(.26,6.15,.18))
    emblem(h)
    button(h,0,7.64,4.66,1.22)
    # The stepped plume flexes on its own brass socket.
    h.box(tarnish,(0,7.99,2.6),(1.97,.45,1.99),b=.1)
    f=h.bone('plume',(0,8,2.57))
    for j,(x,z,size) in enumerate([(0,.14,1.32),(.19,-.12,1.74),(.55,-.56,2.33)]):
        f.box(red,(x,.63+j*1.04,z),(size,1.39,1.69),(0,0,-6),.07)
        f.box(scarlet,(x-.23,.63+j*1.04,z+.84),(.53,1.34,.16),(0,0,-6),.04)

def face(t):
    # A true cutout between the cheeks allows the wooden lower jaw to slide.
    t.box(wine,(0,10.32,0),(6.22,1.31,4.69),b=.18)
    h=t.bone('head',(0,10.68,.04))
    h.box(chin,(0,3.04,-.96),(9,6.21,5.69),b=.15)
    for k in [-1,1]:
        h.box(maple,(k*3.06,2.96,2.66),(2.92,6.05,2.23),b=.11)
        h.box(rosy,(k*3.413,2.6,3.80),(1.43,1.39,.102),b=.022)
        # Eye recess and short bevel, pin-light can vanish inside it.
        h.box(chin,(k*2.114,4.08,3.819),(1.45,1.74,.19),b=.06)
        h.box(jet,(k*2.114,4.08,3.915),(1.28,1.53,.18),b=.06)
        lamp=h.bone('eye_'+('l' if k<0 else 'r'),(k*2.114,4.06,4.025))
        lamp.box(honey,(0,0,0),(.185,.2,.09))
        lamp.box(glint,(0,.018,.05),(.105,.142,.054))
        h.box(hub,(k*2.06,4.99,3.847),(1.83,.17,.17),(0,0,-k*4),.042)
        # Dense blocky ivory side curls, with square lower ends.
        h.box(fur,(k*4.73,3.09,-.46),(1.16,4.08,5.89),b=.14)
        for i in range(3):
            y=2.68+.21*abs(i-1);z=1.69-1.89*i
            h.box(ivory,(k*5.043,y,z),(1.22,3.25,1.94),(-1,0,k*2),.079)
            h.box(fur,(k*5.15,y-.76,z),(1.17,1.83,1.89),b=.062)
    h.box(maple,(0,3.88,2.65),(3.32,4.41,2.23),b=.071)
    h.box(wine,(0,1.11,2.46),(3.55,2.17,1.69))
    h.box(jet,(0,1.07,3.32),(3.33,1.94,.18))
    h.box(bark('f3b08a'),(0,3.58,4.5),(1.17,1.68,1.745),(9,0,0),.067)
    for k in [-1,1]:
        # Carved curled moustache, two convex sections per side.
        for poly in [[(.04,2.54),(.73,2.66),(1.21,2.59),(1.7,2.27),(2.42,2.19),(2.06,1.86),(.52,1.86),(.11,2.04)],
                     [(1.98,1.86),(2.36,2.20),(2.82,2.23),(2.97,2.54),(3.09,2.38),(2.89,2.02),(2.56,1.87)]]:
            # A common centre fan only on the short rectangular ranges avoids holes.
            points=[(k*x,y,4.288) for x,y in poly]
            for i in range(len(points)):
                a=points[i];b=points[(i+1)%len(points)]
                low=lambda p:add(p,(0,0,-.55))
                h.face(moustache,[low(a),low(b),b,a],mul(cross(sub(b,a),(0,0,1)),-k))
        # Flat face carved into the curled silhouette.
        for top,bot in zip([(.04,2.54),(.73,2.66),(1.21,2.59),(1.7,2.27),(2.4,2.19),(2.82,2.23),(2.97,2.54)],
                           [(.11,2.04),(.52,1.86),(1.21,1.86),(1.7,1.86),(2.56,1.87),(2.89,2.02),(3.09,2.38)]):
            if top[0]>.04:h.face(moustache,[a0,b0,(k*bot[0],bot[1],4.288),(k*top[0],top[1],4.288)],(0,0,1))
            a0=(k*top[0],top[1],4.288);b0=(k*bot[0],bot[1],4.288)
    j=h.bone('jaw',(0,.34,3.52))
    j.box(chin,(0,-.31,.092),(2.92,1.54,1.37),b=.08)
    j.box(maple,(0,-.62,.66),(2.98,.55,.49),b=.045)
    for x in [-1.045,-.348,.348,1.045]:
        h.box(ivory,(x,1.57,3.79),(.62,.725,.58),b=.045)
        j.box(ivory,(x,.27,.39),(.62,.93,.643),b=.056)
    shako(h)

def winding(t):
    # Offset spindle runs out from the back at a shallow angle.
    t.box(edge,(0,5.87,-2.61),(4.5,4.87,.94),b=.14)
    b=t.bone('socket',(.63,6.6,-2.58),(0,-26,0))
    for z,Z,d,m in [(.2,-1.23,4.4,tarnish),(-1.22,-1.63,3.54,aureate),(-1.62,-2.31,2.95,bronze),
                     (-2.28,-11.89,2.26,keygold),(-2.51,-3.11,2.51,plated),(-10.68,-11.13,2.52,plated)]:
        b.beam(m,(0,0,z),(0,0,Z),d,n=10)
    r=b.bone('spring',(0,0,-1.84))
    for i in range(10):
        theta=i*tau/10
        r.box(aureate,(1.64*sin(theta),1.64*cos(theta),0),(.54,.65,.59),(0,0,-i*36),.07)
    p=b.bone('key',(0,0,-11.96))
    p.beam(aureate,(0,0,.98),(0,0,-.55),2.28,n=10)
    q=p.bone('bow',(0,0,-.54),(0,31,0))
    q.box(keygold,(0,0,0),(2.72,3.12,1.51),b=.085)
    for k in (-1,1):
        q.box(tarnish,(0,0,k*.752),(.83,.83,.09))
        q.box(aureate,(0,0,k*.81),(.64,.64,.105),b=.031)
        # Faceted annulus with continuous bevel around inside and outside.
        def loop(rad,z):
            return [(rad*cos((i+.5)*pi/4),k*3.47+rad*sin((i+.5)*pi/4),z) for i in range(8)]
        rings=[loop(r,z) for r,z in [(3.105,-.76),(3.23,-.615),(3.23,.615),(3.105,.76),(1.578,.76),(1.46,.61),(1.46,-.61),(1.578,-.76)]]
        for j,(A,B) in enumerate(zip(rings,rings[1:]+rings[:1])):
            for i in range(8):
                ps=[A[i-1],A[i],B[i],B[i-1]]
                center=mid([v for s in rings for v in (s[i],s[i-1])])
                q.face([rim,plated,rim,keygold,rim,tarnish,rim,keygold][j],ps,sub(mid(ps),center))
def coat(hips):
    t=hips.bone('chest',(0,1,0))
    plank(t,red,[(-.22,7.36,5.13,.37),(.38,7.36,5.3,.41),(9.82,8.48,5.54,.48),(10.54,8.13,5.24,.4)])
    t.box(wine,(0,5.33,2.69),(.18,9.98,.24))
    for i,y in enumerate([8.44,6.39,4.34]):
        t.box(tarnish,(0,y-.09,2.825),(5.09,.52,.21),b=.065)
        t.box(aureate,(0,y,2.941),(5.13,.427,.25),b=.037)
        for k in [-1,1]:button(t,k*(2.54-.09*i),y,3.025,.97)
    plank(t,umber,[(.72,7.75,5.59,.41),(2.13,7.94,5.72,.41)])
    t.box(plated,(0,1.43,2.89),(2.34,1.51,.44),b=.092)
    t.box(wine,(0,1.41,3.112),(1.59,.92,.16))
    t.box(rim,(.21,1.43,3.21),(1.22,.19,.14))
    for k in [-1,1]:
        t.box(edge,(k*2.83,6.12,-2.726),(.23,8.06,.22),(0,0,-k*4))
    winding(t)
    hips.box(indigo,(0,.02,0),(7.13,3.44,4.71),b=.37)
    hips.box(wine,(0,.94,-2),(7.92,1.9,1.46),b=.16)
    for k,label in [(-1,'l'),(1,'r')]:
        hem=hips.bone('skirt_'+label,(k*2.13,2.05,.08))
        # Two split skirts on individual hip hinges; side and rear faces.
        for bottom,top,mat in [(-4.44,0,red),(-4.75,-4.29,aureate)]:
            for j in [0,1,2]:
                def layer(y,extra):
                    w=1.64-.198*y+extra
                    x=k*(.03-.072*y)
                    d=2.54-.187*y+extra
                    if j==0:return [(x+u,y,v)for u,v in [(-w,d),(w,d),(w,d-.59),(-w,d-.59)]]
                    if j==1:return [(x+k*u,y,v)for u,v in [(w,-d),(w,d),(w-.63,d),(w-.63,-d)]]
                    return [(x+u,y,v)for u,v in [(-w,-d),(w,-d),(w,.63-d),(-w,.63-d)]]
                hem.solid(mat,[layer(y,.055 if mat is aureate else 0)for y in [bottom,top]])
    return t

def joint(b,k,y,x,r=.81):
    b.beam(hub,(k*(x-.38),y,0),(k*(x+.035),y,0),r*2.17,n=10)
    b.beam(pin,(k*x,y,0),(k*(x+.31),y,0),r*2.03,n=10,tip=.94)
    b.beam(hub,(k*(x+.3),y,0),(k*(x+.36),y,0),r*.65,n=6)
def feet(hips,k,L):
    upper=hips.bone('thigh_'+L,(k*2.14,0,0))
    upper.box(navy,(0,-3.74,0),(3.54,8.79,3.6),b=.13)
    upper.box(plated,(k*1.793,-4.58,0),(.11,6.03,.54))
    upper.box(indigo,(0,-7.98,0),(3.3,1.28,3.37),b=.094)
    for side in (-1,1):joint(upper,side,-THIGH,1.71)
    lower=upper.bone('shin_'+L,(0,-THIGH,0))
    lower.box(blue,(0,-2.36,0),(3.47,4.38,3.49),b=.12)
    lower.box(plated,(k*1.744,-2.38,0),(.127,3.3,.55))
    lower.box(boot,(0,-6.14,0),(3.79,4.02,3.8),b=.12)
    lower.box(welt,(0,-4.49,0),(4.03,1.21,4.04),b=.1)
    shoe=lower.bone('boot_'+L,(0,-CALF,0))
    plank(shoe,sole,[(-ANKLE,4.05,6.32,.19,1.11),(-ANKLE+.14,4.22,6.49,.22,1.11),(-1.76,4.18,6.44,.22,1.11)])
    plank(shoe,boot,[(-1.88,4.07,6.21,.23,1.11),(.48,4.06,6.19,.25,1.11),(.7,3.82,5.94,.26,1.11)])
    shoe.box(welt,(0,.611,.15),(3.73,.54,3.72),b=.1)
    # Flecks left along the toe and the stitched welt.
    rng=random.Random(301+k)
    for i in range(10):
        x=rng.uniform(-1.6,1.57)
        shoe.box(snow if i%2 else snow2,(x,.703,rng.uniform(2.91,3.79)),(rng.uniform(.22,.62),rng.uniform(.096,.23),rng.uniform(.17,.61)))
    for i in range(7):
        shoe.box(snow2,(k*2.05,-1.74,rng.uniform(-1.72,3.76)),(.126,rng.uniform(.09,.31),rng.uniform(.22,.55)))
    for i in range(5):shoe.box(boot,(0,-ANKLE+.02,-1.48+i*1.23),(3.64,.098,.47))
def sleeves(t,k,L):
    a=t.bone('arm_'+L,(k*5.96,SHOULDER,0))
    a.box(red,(0,-2.54,0),(3.13,6.27,3.27),b=.13)
    a.box(edge,(k*1.504,-2.88,-.49),(.22,4.91,.236))
    a.box(edge,(0,-5.56,0),(3.04,1.83,3.18),b=.23)
    joint(a,k,-UPPER,1.65,.78)
    cap=t.bone('epaulet_'+L,(k*5.96,SHOULDER+.98,0))
    cap.box(tarnish,(0,0,0),(3.84,.84,3.85),b=.11)
    cap.box(aureate,(0,.19,0),(3.97,.78,3.94),b=.092)
    cap.box(plated,(0,.58,0),(3.27,.14,3.25),b=.05)
    for s in (-1,0,1):
        for v in (-1,1):
            cap.box(aureate if s!=0 else plated,(s*1.095,-1.18,v*1.729),(.89,1.84-.18*abs(s),.532),(-v*4,0,s*2),.069)
        cap.box(plated,(k*1.752,-1.13,s*1.072),(.5,1.81,.86),(0,0,k*5),.055)
    f=t.bone('sleeve_'+L,(0,0,0))
    f.box(red,(0,-2.45,0),(3.01,5.35,3.02),b=.13)
    f.box(navy,(0,-4.81,0),(3.36,2.21,3.27),b=.072)
    for y in (-3.81,-5.69):f.box(aureate,(0,y,0),(3.48,.438,3.39),b=.055)
    nail(f,(k*1.68,-4.77,0),(k,0,0),.55)

def musket(t):
    g=t.bone('musket')
    # The gun is built lengthwise along +Z from the breech, with two carved stocks.
    def body(m,rows):
        g.solid(m,[[(x,y,z) for x,y in [(-w/2,a),(w/2,a),(w/2,b),(-w/2,b)]]for z,a,b,w in rows])
    body(walnut,[(-6.43,-3.65,-1.33,1.66),(-5.9,-3.7,-1.14,1.67),(-3.16,-2.16,-.21,1.41),(-1.28,-1.62,.09,1.52),(.42,-1.55,.09,1.55),(10.53,-1.34,.08,1.4)])
    body(grain,[(-5.9,-1.37,-1.14,1.676),(-3.07,-.44,-.21,1.48),(-1.22,-.13,.14,1.55),(10.55,-.28,.13,1.42)])
    body(plated,[(-6.7,-3.72,-1.37,1.73),(-6.34,-3.76,-1.28,1.71)])
    g.beam(burnished,(0,.27,-1.17),(0,.27,11.46),1.31,n=10)
    g.beam(iron,(0,.27,-1.3),(0,.27,.12),1.43,n=10)
    g.beam(tarnish,(0,.27,10.48),(0,.27,11.42),1.83,n=10)
    g.beam(aureate,(0,.27,10.62),(0,.27,11.39),1.89,n=10)
    # Open polygonal barrel with dark bore and highlight on the lip.
    g.hoop(aureate,(0,.27,12.05),.796,.45,1.35,n=10,start=pi/10)
    g.hoop(rim,(0,.27,12.688),.813,.487,.19,n=10,start=pi/10)
    g.beam(jet,(0,.27,11.43),(0,.27,12.613),1.226,n=10)
    g.box(tarnish,(0,1.045,10.72),(.22,.38,.31))
    for k in (-1,1):
        g.box(iron,(k*.866,-.36,1.14),(.32,.969,3.83),b=.102)
        for z in (-.11,2.52):
            nail(g,(k*1.019,-.37,z),(k,0,0),.349,steel)
    g.box(dark,(1.04,-.079,1.51),(.46,.51,1.27),b=.053)
    hammer=g.bone('hammer',(1.18,-.07,1.08))
    hammer.box(burnished,(0,.64,-.18),(.37,1.69,.526),(-14,0,0),.072)
    hammer.box(iron,(0,1.376,-.167),(.46,.51,.92),b=.065)
    hammer.box(steel,(0,1.36,.129),(.42,.24,.63),b=.041)
    nail(hammer,(.085,0,0),(1,0,0),.46)
    g.line(plated,[(0,-1.34,-1.98),(0,-2.33,-1.94),(0,-2.66,-1.55),(0,-2.66,-.48),(0,-2.23,-.063),(0,-1.33,-.073)],.216,.36,up=(1,0,0))
    g.beam(iron,(0,-1.39,-1.11),(0,-2.15,-1.41),.237)
    tip=g.bone('muzzle',(0,.27,MOUTH))
    tip.beam(jet,(0,0,-.19),(0,0,-.12),1.186,n=10)
    # Radial burst, animated in muzzle space for both GLB and the native rig.
    flare=tip.bone('flare',(0,0,-.101))
    flare.beam(white,(0,0,.03),(0,0,1.51),.95,tip=2.21,n=6)
    flare.beam(glint,(0,0,1.51),(0,0,5.64),2.09,tip=.07,n=6)
    for i in range(7):
        a=tau*i/7
        r=2.28+.57*sin(i*8.15)
        u=(r*cos(a),r*sin(a),1.95+.93*cos(i*7.33))
        flare.beam(honey if i%2 else amber,(0,0,.692),u,1.04,tip=.048)
        v=add(mul(u,1.474),(0,0,.57))
        flare.beam(amber,v,mul(v,1.139),.202,tip=.64)
    for k,n in [(-1,'l'),(1,'r')]:
        h=g.bone('hand_'+n)
        h.box(maple2,(0,0,0),(2.95,2.81,3.03),b=.144)
        for i in (-1,0,1):
            h.box(maple,(.86,-.116,i*.95),(1.49,2.702,.945),(-2,0,-1),.072)
        h.box(maple,(.7,1.035,-k*.68),(2.12,1.12,1.41),(k*9,0,8),.12)
        h.box(maple2,(-.85,.65,0),(.94,2.37,2.68),b=.14)

def make():
    from patina import Painted
    rig=Painted('soldier')
    hips=rig.root.bone('hips',(0,HIPS,0))
    t=coat(hips)
    face(t)
    for k,L in [(-1,'l'),(1,'r')]:
        feet(hips,k,L)
        sleeves(t,k,L)
    musket(t)
    return rig
