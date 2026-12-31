"""The frostbound gamekeeper. Designed for the 24-unit Frost War joint renderer."""
import sys
from pathlib import Path
if not (Path(__file__).parent/'art'/'mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

THIGH,SHIN,ANKLE=10.14,9.73,2.95
UPPER,REACH=7.85,8.15
NECK,SHOULDER=14.85,12.76
BARREL=24.83
# Worn green wool, lanolin, frozen hides and gunmetal.
coat=Dye('33463c');dusk=Dye('20322f');flap=Dye('405247')
lapel=Dye('435246');fern=Dye('4a5b4b');lining=Dye('232d2a')
scarf=Dye('a7472e');fold=Dye('79372b');tassel=Dye('983f29')
fur=Dye('c0aa97');fur2=Dye('a18d7e');linen=Dye('b9aa99')
cap=Dye('4b3b38');cap2=Dye('392d2c');pants=Dye('433635')
cocoa=Dye('513e38');boot=bark('483630');welt=bark('60443a');sole=stone('291e22')
felt=Dye('69514a');knuckle=Dye('604c45');thread=Dye('dca252')
patch=Dye('805949');ash=Dye('867b79')
glacier=stone('727783');shadeface=stone('505763');nose=stone('91949d');cut=stone('343748')
hair=Dye('c3c4d2');snowtip=Dye('e6edfe');shadow=stone('181e2a')
ray=hot('56bbff');shine=hot('b8f2ff')
copper=metal('c57a53');dull=metal('874f36');golden=metal('daa85c')
wrap=bark('543329');hide=bark('633e32');straps=bark('422b25')
rust=metal('695751');lock=metal('706665');barrel=metal('57545a');bright=metal('988580')
walnut=bark('6e402d');groove=bark('532f27');stock=bark('89533a')
def ring(w,d,c,y,x=0,z=0):
    a=w/2;b=d/2
    return [(x+u,y,z+v)for u,v in [(-a+c,b),(a-c,b),(a,b-c),(a,-b+c),(a-c,-b),(-a+c,-b),(-a,-b+c),(-a,b-c)]]
def layers(b,m,rows):
    b.solid(m,[ring(w,d,c,y,x,z) for y,w,d,c,z,x in [(*row,*(0,)*(6-len(row))) for row in rows]])
def nail(b,m,p,N,r=.31):
    b.beam(m,p,add(p,mul(N,.142)),r,n=8,tip=.83)
def shell(b,at,dims,m=snow,seed=12,count=11):
    # Snow gathers into uneven horizontal islands that overhang the edges.
    x,y,z=at;w,d,h=dims
    rng=random.Random(seed)
    b.box(m,(x,y,z),(w,h,d),b=min(.092,h*.22))
    for j in range(count):
        u=rng.uniform(-.45,.45)*w
        v=rng.uniform(-.42,.42)*d
        if j%3==0:v=d*.45
        if j%4==0:u=-w*.45
        drop=rng.uniform(.13,.41) if j%3==0 or j%4==0 else -.05
        b.box(m if j%5 else snow2,(x+u,y-drop*.5,z+v),(min(w*.39,rng.uniform(.47,1.42)),h+.22+drop,min(d*.51,rng.uniform(.54,1.29))),b=.055)
def stitch(b,p,axes,angle=0,number=3,space=1.04):
    # Pairs of leather repairs stand slightly proud of the cloth.
    x,y,z=p
    def pos(dx,dy,dz):return add(p,turn(axis(axes),turn(axis((0,0,angle)),(dx,dy,dz))))
    b.beam(thread,pos(0,-.5*space*(number-.2),0),pos(0,.5*space*(number-.2),0),.18,.16)
    for i in range(number):
        yy=(i-(number-1)*.5)*space
        b.beam(thread,pos(-.46,yy+.09,.052),pos(.46,yy-.07,.052),.194,.164)
def face(t):
    h=t.bone('head',(0,NECK,1.1))
    layers(h,shadeface,[(-.86,5.63,5.65,1.15,.22),(.26,6.17,6.14,1.02,.37),(2.6,7.37,6.7,.89,.26),(5.85,7.39,6.8,.82,.16)])
    h.box(glacier,(0,1.75,3.54),(3.36,2.35,.68),b=.16)
    for k,L in [(-1,'l'),(1,'r')]:
        h.box(glacier,(k*2.08,1.86,3.15),(2.31,2.32,1.36),(-5,k*14,-k*7),.24)
        # Recesses with a brow ridge and glowing ice slits.
        h.box(cut,(k*1.59,3.57,3.49),(2.84,1.83,.88),(0,0,k*3.1),.31)
        h.box(shadow,(k*1.65,3.63,3.94),(2.25,1.1,.37),(0,0,k*4),.117)
        eye=h.bone('eye_'+L,(k*1.597,3.633,4.14),(0,0,k*3))
        eye.box(ray,(0,0,0),(1.04,.311,.09),b=.034)
        eye.box(shine,(-k*.023,0,.052),(.563,.265,.073))
        h.box(shadeface,(k*1.49,4.22,4.03),(2.91,.54,.69),(2,0,k*4),.08)
        h.line(cut,[(k*2.28,2.94,3.87),(k*1.65,2.29,3.967),(k*1.88,1.91,3.936),(k*1.61,1.1,3.847)],.092)
        h.beam(cut,(k*1.65,2.29,3.963),(k*.93,2.768,3.926),.075)
        h.box(glacier,(k*3.22,3.14,.91),(.82,3.81,3.43),(0,k*4,0),.14)
    # Faceted hooked ice nose and the splintered frost of the beard.
    layers(h,nose,[(1.69,.91,1.14,.16,4.25),(1.86,1.04,1.17,.12,4.3),(3.22,.81,1.02,.1,3.946),(4.16,.65,.82,.13,3.835)])
    h.box(cut,(0,1.64,4.27),(.86,.111,.96))
    for j,depth in enumerate([.76,.94,.69,1.23,1.93,2.35,1.24,1.75,.99]):
        x=(j-4)*.421
        y=1.521-.175*abs(x)
        z=4.26-.127*abs(x)+(.053 if j%2 else 0)
        h.box(hair,(x,y-.31,z),(.557,.89,.64),(7,0,-x*9),.041)
        h.beam(snowtip if j in [2,4,5,7] else hair,(x,y-.43,z+.217),(x+.043*x,y-depth*1.127,z+.387),.444,.362,.67)
    # The crown is a stack of three squared pieces of weathered hide.
    hat=h.bone('hat',(0,4.75,.04))
    layers(hat,cap,[(-.72,8.38,7.95,.79),(.96,8.75,8.42,.81),(4.19,8.81,8.26,.66),(4.6,8.24,7.91,.76)])
    layers(hat,cap2,[(.49,8.8,8.52,.62),(1.19,8.94,8.59,.66)])
    hat.box(fur2,(0,1.13,4.106),(9.18,3.057,2.0),b=.278)
    hat.box(fur,(0,1.08,4.632),(8.96,2.851,1.29),b=.195)
    rng=random.Random(144)
    for j in range(12):
        hat.box(fur if j%4 else fur2,((j-5.5)*.695,2.51+rng.uniform(-.12,.13),4.52),(.737,rng.uniform(.35,.68),1.043))
    shell(hat,(-.181,4.62,.075),(8.085,7.64,.49),seed=332,count=21)
    for p,d in [((-3.25,4.435,3.48),(2.08,1.46,.44)),((.27,4.48,3.96),(2.31,.98,.55)),((3.45,4.22,2.68),(.85,.94,.38))]:shell(hat,p,d,count=3)
    for x,y,z in [(-4.129,4.194,2.239),(-3.9,4.07,3.774),(-1.846,4.207,3.996),(1.373,4.13,4.06),(3.568,4.031,3.929)]:
        hat.box(snow2,(x,y,z),(.828,.863,.643),b=.072)
    for k,L in [(-1,'l'),(1,'r')]:
        ear=hat.bone('ear_'+L,(4.02*k,.84,.83),(3,-k*8,k*9))
        ear.box(cap,(0,-3.77,.25),(1.57,8.67,5.17),b=.14)
        ear.box(fur2,(0,-5.24,.5),(1.77,6.28,5.09),b=.163)
        ear.box(fur,(0,-4.59,2.7),(1.92,7.4,1.12),b=.126)
        ear.box(cap,(k*.52,-2.61,-.515),(.85,5.61,3.65),b=.11)
        ear.box(fur2,(k*.46,-6.56,.285),(.981,3.17,4.78),b=.12)
        for j in range(3):ear.box(fur,(k*.91,-4.84-.38*j,1.56-.63*j),(.28,1.18,.77))
        nail(ear,wrap,(k*.994,-6.76,-1.23),(k,0,0),.47)
    # Small translucent plumes from under the scarf. Their emission stops on aim.
    for i in range(4):
        vap=h.bone('mist_'+str(i),(0,1.052,5.111))
        vap.box(Dye('d8ebff','glass',.218-.023*i,.32),(0,0,0),(1.54,1.194,1.67),(7+i*14,-8,17*i))
        vap.box(Dye('f1f8ff','glass',.141,.28),(-.711,.412,.527),(1.121,.867,.98),(-6*i,4,0))
    return h

def muffler(t):
    b=t.bone('collar',(0,NECK-.68,1.07))
    layers(b,fold,[(-2.87,7.88,7.49,1.87,.36),(-2.15,8.64,8.51,1.76,.57),(-.67,9.2,9.5,2,.61),(.27,8.73,8.9,1.95,.63)])
    # Angled folds, dipping towards the knot at the right clavicle.
    for i,(y,w,d,yaw) in enumerate([(-2.42,8.66,8.67,-7),(-1.41,9.02,9.25,2),(-.18,8.97,9.69,-5)]):
        layers2=[]
        for dy,s in [(-.755,.92),(-.542,1),(.54,1),(.731,.94)]:
            layers2.append([add((0,y,.708),turn(axis((2,yaw*.37,yaw)),v))for v in ring(w*s,d*s,1.97,dy)])
        b.solid(scarf if i!=1 else fold,layers2)
    b.box(scarf,(3.25,-2.1,3.5),(2.76,2.14,2.16),(0,17,11),.28)
    for j,n in enumerate(('front','back')):
        tail=b.bone('scarf_'+n,(3.17+.65*j,-2.46,4.17-.92*j))
        for seg in range(2):
            length=2.19+.45*j
            if seg:tail=tail.bone('fringe_'+n,(0,-length,.03))
            tail.box(tassel if j==0 else fold,(0,-length/2,0),(2.68-j*.45,length+.17,.64),(0,0,0),.081)
        for i in range(4):
            tail.box(tassel,((i-1.5)*(.66-.12*j),-length-.36-.24*(i%2),0),(.38,1.13+.34*(i%2),.36),(0,0,i*3-5))

def ammunition(t):
    # The baldric wraps round both shoulders and has five distinct cartridge loops.
    t.beam(straps,(-5.27,5.1,2.77),(4.33,12.21,3.54),1.96,.6)
    t.beam(hide,(-5.44,4.64,3.04),(4.33,11.98,3.95),1.77,.67)
    t.beam(straps,(4.33,12.14,3.11),(4.05,14.18,-.34),1.94,.47,up=(1,0,0))
    t.beam(straps,(4.05,14.18,-.34),(-4.84,5.16,-3.22),1.79,.56)
    for i in range(5):
        x,y,z=-3.48+i*.996,6.11+i*.776,3.88+i*.103
        u=(-.51,.858,.032)
        at=(x,y,z)
        def p(d):return add(at,mul(u,d))
        t.beam(wrap,p(-1.06),p(.729),.886,.872)
        t.beam(hide,p(-.49),p(.39),.927,.904)
        t.beam(golden,p(.703),p(1.379),.731,n=9)
        t.beam(gilt,p(1.34),p(1.436),.827,n=9)
        t.beam(brass,p(1.43),p(1.473),.36,n=8)
    # Copper whistle suspended from a narrow cord, free to sway clear of the coat.
    t.line(brass,[(-.54,12.72,4.24),(1.33,9.87,4.93),(2.09,12.94,4.07)],.187)
    wh=t.bone('whistle',(1.3,9.89,4.94))
    wh.hoop(dull,(0,-.331,0),.314,.134,.138,9)
    wh.box(copper,(0,-1.069,0),(.68,.98,.69),b=.052)
    wh.box(straps,(0,-1.577,0),(.59,.22,.59))
    wh.box(copper,(0,-2.11,0),(.721,.97,.743),b=.042)
    wh.box(dull,(0,-1.6,-.26),(.71,.63,.24))
    nail(wh,sole,(-.31,-.973,0),(-1,0,0),.201)

def torso(hips):
    t=hips.bone('chest')
    layers(t,coat,[(-1.57,9.76,6.81,1.14),(.59,9.45,6.95,1.01),(6.2,9.14,6.57,.96),(10.8,10.5,6.88,1.21),(13.9,10.16,6.43,1.28),(14.6,8.32,5.91,1.25)])
    t.box(dusk,(0,6.88,3.17),(1.4,14,.91),(-.8,0,-2),.093)
    t.box(lapel,(.38,6.686,3.65),(.88,13.89,.38),(0,0,-2),.094)
    for k in (-1,1):
        t.beam(flap,(k*4.64,13.54,2.21),(k*2.35,7.71,3.24),1.6,.69,.65)
        t.beam(dusk,(k*4.53,12.38,2.82),(k*4.06,.023,3.06),.84,.579)
    t.beam(hide,(-.78,1.2,3.55),(3.04,9.66,3.82),1.013,.42)
    # Open, snow-filled hood folded down the back.
    layers(t,dusk,[(7.9,5.42,3.95,1.3,-4.06),(10.1,9.21,5.24,1.41,-4.16),(14.01,10.62,5.62,1.38,-3.82),(16.47,8.64,4.26,1.28,-3.34)])
    t.box(lining,(0,16.29,-3.64),(6.26,.69,3.1),b=.26)
    for k in [-1,1]:
        t.beam(fern,(4.18*k,14.43,-3.13),(1.09*k,9.61,-6.27),1.88,1.37)
        t.beam(dusk,(3.47*k,15.17,-2.61),(2.67*k,16.98,-3.98),2.61,2.3)
        shell(t,(k*2.77,16.81,-3.95),(2.38,2.08,.54),seed=44+k,count=5)
    shell(t,(0,15.93,-5.34),(4.88,1.17,.52),count=5)
    for i in range(3):nail(t,bronze,(-.24,1.43+2.55*i,3.77),(0,0,1),.519)
    ammunition(t)
    muffler(t)
    face(t)
    return t

def rag(b,m,c,w,h,d,mix,r=ZERO):
    b.box(m,c,(w,h,d),r,b=.056)
    for j,len2 in enumerate(mix):
        dx=w*((j+.5)/len(mix)-.5)
        pos=add(c,turn(axis(r),(dx,-.5*h-.5*len2+.04,0)))
        b.box(m if j%3!=1 else dusk,pos,(w/len(mix)*.931,len2+.13,d*.94),r)
def skirt(hips,k,L):
    # Independent fronts, side gussets, and two trailing split tails.
    panel=hips.bone('panel_'+L,(k*2.68,.41,.26))
    panel.box(coat,(0,-3.561,3.407),(5.47,8.696,.941),(0,-k*5,0),.051)
    panel.box(flap,(-k*2.4,-3.55,3.79),(.62,8.732,.68),b=.058)
    tip=panel.bone('hem_'+L,(0,-7.59,3.431))
    rag(tip,coat,(0,-1.742,0),5.41,3.831,.899,[1.26,.43,1.83,.8,2.65] if k<0 else [.56,1.35,.61,1.37,.11],(0,-k*5,0))
    tip.box(flap,(-k*2.4,-1.872,.427),(.62,4.14,.68),b=.058)
    if k==-1:
        stitch(panel,(1.299,-3.5,4.091),ZERO,0,3,.917)
        tip.box(patch,(-.17,-1.188,.581),(2.47,2.408,.194),(0,6,-6))
        for x,y in [(-1.497,-.984),(1.074,-1.42),(-.83,-2.478),(.35,-.091)]:
            tip.box(patch,(x,y,.61),(.542,.79,.201),(0,5,-12))
    else:
        tip.box(ash,(-.35,-1.33,.574),(2.29,1.87,.34),(0,-5,9))
        for i in range(3):
            tip.box(ash,(-1.22+i*.68,-2.48,.491),(.47,.68+.64*(i%2),.31))
    edge=hips.bone('gusset_'+L,(k*4.77,.21,0))
    rag(edge,coat,(0,-5.18,.118),6.87,11.9,.84,[.59,1.42,.24,1.17,2.15,1.05],(0,k*90,0))
    tail=hips.bone('tail_'+L,(k*2.52,.131,-2.95))
    rag(tail,dusk,(0,-5.63,.02),6.18,13.04,.757,[1.01,1.94,.49,2.12,1.26,2.17],(0,k*8,0))
    tail.box(coat,(k*2.693,-4.83,-.612),(.73,11.38,.497))
    # The inset gusset closes the dark gap between the tails as they swing back.
    edge.box(lining,(-k*.83,-5.177,-3.18),(3.12,11.774,.702),(0,k*42,0))
    edge.box(dusk,(-k*.798,-4.386,2.52),(2.81,10.25,.677),(0,-k*51,0))
    tail.box(dusk,(k*2.087,-4.498,.922),(2.846,10.195,.513),(0,-k*48,0))
    if k<0:
        bag=edge.bone('pouch',(-.647,-2.23,1.17),(0,-42,0))
        bag.box(straps,(0,-.58,0),(3.36,4.06,2.53),b=.194)
        bag.box(hide,(0,.377,1.119),(3.46,2.094,.652),b=.126)
        bag.box(wrap,(0,-.82,1.437),(.856,3.12,.311))
        bag.box(bright,(0,-.43,1.65),(.816,.901,.254),b=.042)
        nail(bag,steel,(0,-.43,1.756),(0,0,1),.365)

def sleeve(t,k,L):
    a=t.bone('arm_'+L)
    layers(a,coat,[(-8.57,4.36,4.53,.61),(-6.48,4.48,4.81,.61),(-1.613,4.66,4.91,.54),(.87,4.32,4.5,.57)])
    a.box(flap,(k*2.111,-3.597,.392),(.518,6.55,3.12),(0,0,-k*1),.097)
    a.box(dusk,(0,-7.63,0),(4.37,2.71,4.49),b=.311)
    stitch(a,(k*2.417,-5.37,.71),(0,k*90,0),-11*k,3,.921)
    stitch(a,(k*1.22,-2.78,2.448),ZERO,-29*k,2,.81)
    stitch(a,(k*2.428,-1.84,1.295),(0,k*90,0),-35,1)
    if k<0:
        for i in range(4):a.box(snow2,(k*2.42,-3.33+i*.71,-.61+.28*(i%2)),(.236,.845,.594))
    c=t.bone('mantle_'+L)
    layers(c,flap,[(-1.44,5.59,5.19,.67),(.46,5.17,5.62,.76),(1.51,4.41,4.617,.66),(1.89,3.63,4.33,.81)])
    for i in range(4):
        c.box(coat,(k*2.543,-1.25,.838*(i-1.42)),(.616,1.36+(i%3)*.33,.918),(0,0,k*13))
    shell(c,(-k*.26,1.92,-.17),(4.32,4.4,.527),seed=143+k,count=17)
    shell(c,(k*1.97,1.279,-.653),(1.57,2.08,.591),count=6)
    f=t.bone('sleeve_'+L)
    layers(f,coat,[(-6.58,3.83,4.05,.56),(-4.037,4.01,4.37,.49),(-1.621,4.57,4.61,.62),(.513,4.52,4.38,.51)])
    f.box(ash,(-.252,-3.22,2.165),(1.93,1.61,.224),(1,8,7))
    f.box(ash,(-.846,-2.84,2.277),(1.08,1.22,.157),(5,8,7))
    for j in [0,1]:
        f.box(ash,(k*2.209,-2.37,0),( .25,1.83,2.071),(0,0,-k*7),.033)
        f.box(ash,(k*2.242,-2.59+j*.371,-1.073+.45*j),(.244,1.03,1.47+j*.28),(-8,0,-k*7))
    layers(f,fur,[(-6.957,4.05,4.48,.63),(-6.77,4.39,4.61,.64),(-5.4,4.42,4.78,.64),(-5.181,4.21,4.57,.59)])
    for i in range(6):
        ang=tau*i/6
        f.box(fur if i%2 else fur2,(2.044*sin(ang),-5.985,2.191*cos(ang)),(.944,1.81,.429),(0,degrees(ang),3))

def legs(hips,k,L):
    a=hips.bone('thigh_'+L,(k*2.44,0,0))
    layers(a,pants,[(-10.51,4.42,4.65,.53),(-8.33,4.61,4.98,.62),(-1.51,4.86,5.61,.69),(.2,4.531,4.671,.56)])
    a.box(cocoa,(0,-8.51,.457),(4.81,3.49,4.381),(-8,0,-6*k),.119)
    a.box(boot,(0,-9.783,.61),(4.76,1.13,4.7),(-8,0,-4*k),.14)
    s=a.bone('shin_'+L,(0,-THIGH,0))
    layers(s,pants,[(-9.581,3.94,3.92,.56),(-5.31,4.42,4.48,.57),(-2.31,4.37,4.615,.53),(.13,4.121,4.21,.49)])
    s.box(pants,(0,-.262,.073),(4.286,2.711,4.63),b=.415)
    s.box(cocoa,(0,-1.21,.19),(4.662,1.22,4.791),(0,0,-5*k),.112)
    s.box(boot,(0,-7.87,0),(4.24,4.871,4.593),b=.25)
    for j,(y,tilt) in enumerate([(-6.91,17),(-5.933,-12),(-5.104,6)]):
        s.box(linen if j!=1 else fur2,(0,y,.009),(4.44+.124*j,1.243,4.916+.075*j),(6-4*j,0,tilt*k),.175)
    b=s.bone('boot_'+L,(0,-SHIN,0))
    layers(b,sole,[(-ANKLE,4.47,7.34,.34,1.274),(-2.778,4.721,7.48,.296,1.281),(-1.84,4.721,7.477,.28,1.28)])
    layers(b,boot,[(-1.971,4.477,7.292,.34,1.28),(-.474,4.447,7.27,.343,1.28),(.44,4.214,6.82,.39,1.17),(.811,4.09,5.11,.42,.611)])
    b.box(welt,(0,.737,.242),(4.17,1.934,4.688),b=.271)
    b.box(boot,(0,.84,1.847),(3.62,.76,2.431),(23,0,0),.118)
    for j in range(2):b.box(welt,(0,1.067-j*.43,2.115+j*.649),(3.103,.36,.78),(21,0,0),.115)
    stitch(b,(-2.282,-.477,1.37),(0,-90,0),-25,2,.952)
    shell(b,(0,.59,3.575),(3.298,1.537,.306),seed=711+k,count=6)
    for i in range(5):b.box(boot,(0,-ANKLE+.032,-1.54+1.39*i),(4.05,.121,.684))

def rifle(t):
    g=t.bone('rifle')
    # +Z follows the bore. Both mittens take their position from the wood.
    def butt(m,rows):
        g.solid(m,[[(x,y,z) for x,y in [(-w/2,y0),(w/2,y0),(w/2,y1),(-w/2,y1)]] for z,y0,y1,w in rows])
    butt(walnut,[(-14.18,-5.18,-.34,1.71),(-13.08,-4.88,-.22,1.8),(-7.75,-2.631,-.199,1.86),(-6.8,-2.919,-.061,1.83),(-5.84,-2.32,.058,1.75),(-3.199,-1.312,.415,1.719),(-1.28,-1.249,.191,1.871)])
    butt(lock,[(-14.53,-5.18,-.364,1.89),(-14.11,-5.244,-.291,1.901)])
    butt(stock,[(-13.966,-.769,-.31,1.82),(-8.447,-.544,-.17,1.89),(-6.677,-.582,.031,1.851)])
    g.beam(barrel,(0,.47,-2.33),(0,.47,BARREL-.1),1.146,n=8)
    butt(walnut,[(1.28,-1.218,.219,1.82),(6.1,-1.37,.22,1.738),(15.16,-1.052,.128,1.59)])
    butt(groove,[(1.23,-1.194,-.88,1.84),(6.1,-1.428,-1.16,1.76),(15.18,-1.138,-.82,1.64)])
    g.box(lock,(0,-.309,.065),(2.03,1.923,3.54),b=.093)
    g.box(sole,(0,.713,-.063),(1.887,.64,3.017),b=.069)
    for k in (-1,1):
        for z in (-1.145,1.214):
            nail(g,bright,(k*1.011,-.66,z),(k,0,0),.481)
        g.box(barrel,(k*.908,.729,.94),(.287,.687,1.39),b=.032)
    g.line(lock,[(0,-1.031,-.108),(0,-2.14,-.121),(0,-2.63,-.52),(0,-2.637,-2.58),(0,-2.37,-2.97),(0,-1.16,-3.07)],.214,.43,up=(1,0,0))
    g.beam(bright,(0,-1.29,-1.66),(0,-2.156,-1.99),.206)
    g.box(barrel,(0,.985,5.51),(1.19,.498,1.082),b=.05)
    g.box(lock,(0,.17,15.284),(1.93,2.188,.66),b=.107)
    g.hoop(barrel,(0,-1.321,15.279),.419,.196,.39,8,r=(0,90,0),aspect=1.097)
    g.box(lock,(0,1.289,23.48),(.82,1.03,.82),b=.058)
    g.box(sole,(-.405,1.379,23.46),(.09,.337,.44))
    g.hoop(lock,(0,.47,BARREL-.338),.486,.194,.643,8,start=pi/8)
    g.beam(jetblack,(0,.47,BARREL-.093),(0,.47,BARREL-.041),.916,n=8)
    bolt=g.bone('bolt',(0,.671,-.169))
    bolt.beam(bright,(0,0,-1.747),(0,0,1.26),.64,n=8)
    bolt.beam(barrel,(0,.014,-1.19),(-1.693,.64,-1.87),.324,n=6)
    bolt.box(bright,(-1.647,.636,-1.86),(.644,.7,.675),b=.133)
    # A single spent case can briefly separate from the receiver.
    case=g.bone('case',(0,.73,.01))
    case.beam(golden,(0,0,-.61),(0,0,.597),.434,n=8)
    case.beam(gilt,(0,0,-.703),(0,0,-.596),.519,n=8)
    case.beam(straps,(0,0,.598),(0,0,.613),.284,n=8)
    for k,L in [(-1,'l'),(1,'r')]:
        h=g.bone('hand_'+L)
        h.box(knuckle,(.059,-.141,0),(3.223,2.584,3.667),b=.372)
        for i in range(-1,2):
            h.box(felt if i else knuckle,(-1.08,-.126,i*1.09),(1.594,3.062,1.24),(k*5,0,5),.22)
            h.box(knuckle,(-1.17,1.252,i*1.092+.197*k),(1.128,1.495,1.19),(k*13,0,-8),.169)
        h.box(felt,(.969,1.103,.358*k),(1.036,2.409,1.99),(k*28,0,-8),.195)
        h.box(cocoa,(.017,-.633,-k*1.016),(3.246,1.82,1.904),b=.256)
    tip=g.bone('muzzle',(0,.47,BARREL))
    tip.beam(lock,(0,0,-.724),(0,0,-.62),1.137,n=8)
    flash=tip.bone('flare',(0,0,-.01))
    flash.beam(white,(0,0,0),(0,0,1.26),.68,tip=3,n=6)
    flash.beam(hot('fff5c3'),(0,0,1.23),(0,0,6.42),2.047,tip=.03,n=6)
    for j in range(8):
        v=(cos(j*pi/4)*2.11,sin(j*pi/4)*2.15,3.31+sin(7.826*j)*1.69)
        flash.beam(amber,(0,0,.23),v,1.12,tip=.05)
        p=add(mul(v,1.535),(0,0,.32))
        flash.beam(white,p,mul(p,1.2),.178,tip=.38)

jetblack=stone('14171b')
def make():
    from patina import Painted
    rig=Painted('keeper')
    hips=rig.root.bone('hips',(0,20,0))
    hips.box(pants,(0,-.689,0),(9.138,4.523,5.96),b=.434)
    t=torso(hips)
    for k,L in [(-1,'l'),(1,'r')]:
        legs(hips,k,L)
        skirt(hips,k,L)
        sleeve(t,k,L)
    rifle(t)
    return rig
