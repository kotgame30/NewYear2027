"""Snowman Mimic. Original jointed, face-painted mesh; 24 units per block.
All coordinates below are relative to the pivot of the owning bone.
"""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

powder=Dye('edf4ff','snow')
snowcap=Dye('fbfeff','snow')
side=Dye('ced9ed','snow')
blue=Dye('a8c0de','snow')
crack=stone('506181')
coal=stone('292839')
tear=stone('141932')
bronze_rust=metal('83483c')
hatmat=metal('28516a')
edgemat=metal('4b6c82')
scarf=Dye('c52534')
bark1=bark('633622')
bark2=bark('784630')
bark3=bark('4a271f')
def blockshape(b,m,layers):
    # y, width, depth, cut, [z, x], the front face points towards +Z.
    def ring(y,w,d,k,z=0,x=0):
        w/=2;d/=2
        return [(x+u,y,z+v)for u,v in ((-w+k,d),(w-k,d),(w,d-k),(w,-d+k),(w-k,-d),(-w+k,-d),(-w,-d+k),(-w,d-k))]
    b.solid(m,[ring(*row)for row in layers])
def button(b,p,size,angle=0):
    b.box(stone('6f809d'),add(p,(0,-.12,-.14)),(size+.21,size+.21,.34),(0,0,angle))
    b.box(coal,p,(size,size,.68),(0,0,angle),.14)
    b.box(stone('47455a'),add(p,(-size*.21,size*.27,.342)),(size*.32,.16,.04),(0,0,angle))
def icicle(b,x,z,h,w,up):
    top=(x,0,z)
    tip=(x+sin(x*15)*.17,up*h,z+.03)
    b.beam(hot('a3dffc',.58),top,tip,w,w*.69,.041,twist=20)
    b.beam(hot('edffff',.96),add(top,(-w*.26,-up*.02,w*.29)),tip,w*.21,w*.13,.09)
    b.beam(hot('52badc',.41),add(top,(w*.35,0,w*.21)),tip,w*.28,w*.21,.07)
def snowbody(s):
    # Leading edge of the lower jaw. A separate throat fills the cavity
    # right up to the hinge, including in profile.
    blockshape(s,side,[(0,20.6,17.1,2.4),(.7,21.5,18.1,2.1),(2,21.9,18.5,2.1)])
    blockshape(s,powder,[(.5,21.5,18,2.45),(3.1,22.9,19.5,2.3),(7.7,23.5,20,2.6),(10,22.5,19.2,2.9),(10.2,21.4,18.6,2.55),(12.8,20.5,17.6,2.25),(13.16,19.9,17.3,2.2)])
    button(s,(-.22,10.05,9.52),2.18,-3)
    # The pivot is close to the back of the waist. Top and bottom occlude
    # each other when the false seam closes. The fangs slide into the snow.
    jaw=s.bone('chest',(0,12.99,-6.5))
    blockshape(jaw,powder,[(-.29,19.78,17,2.15,6.5),(.34,20.4,17.6,2.3,6.5),(3.65,20.2,17.58,2.35,6.5),(6.1,19.2,16.3,2.32,6.5),(8.58,16.6,14.4,2.11,6.5),(9.8,14.4,13.3,2,6.5)])
    button(jaw,(.22,5.62,14.78),1.96,5)
    lower=s.bone('jaw_lower',(0,13.07,8.36))
    upper=jaw.bone('jaw_upper',(0,-.19,14.95))
    for direction,b in ((1,lower),(-1,upper)):
        points=[(-7.82,.57),(-6.48,.21),(-5.14,1.08),(-4.12,.34),(-1.28,.6),(1.6,.38),(3.1,.76),(5,.29),(6.5,.9),(7.84,.5)]
        for j,((x,u),(xx,v)) in enumerate(zip(points,points[1:])):
            b.prism(blue if j%3 else side,[(x,-.21*direction),(xx,-.21*direction),(xx,.52*v*direction),(x,.52*u*direction)],.27,.45)
        for i in range(13):
            x=(i-6)*1.12+(0 if direction<0 else .44)
            h=([1,3.54,.82,2.37,.52,1.48,.46,1.41,2.83,.74,3.16,.66,1.55] if direction<0 else [.52,.41,1.46,.63,1.1,.52,1.25,.78,.62,1.49,.62,1.1,.39])[i]
            icicle(b,x,-.09 if direction>0 else .02,h*(1.39 if direction>0 else 1.08),.52+min(.42,h*.21),direction)
    throat=s.bone('throat',(0,12.8,0))
    blockshape(throat,metal('244062'),[(-.1,19.0,16.2,2.1),(.48,18.63,15.9,2.6),(3.5,18,14.3,3.8),(5.6,17.6,13.5,3.5)])
    # Blue light below a broken ridge of black ice
    for i in range(-10,11):
        x=i*.72
        rng=random.Random(i+1122)
        h=rng.uniform(.49,1.66)
        throat.box(hot('287899',.38),(x,.6,7.77-.18*max(0,abs(x)-5)),(.76,h*.83,.61))
        throat.beam(hot('4bdafa',.68),(x,.39,8.03-.19*max(0,abs(x)-5)),(x+.23,h,7.97-.19*max(0,abs(x)-5)),.57,.35,.01)
    for k in (-1,1):
        jaw.line(crack,[(k*6.8,.07,15.21),(k*7.26,1.31,15.33),(k*6.74,2.17,15.32)],.11)
    return jaw

def coalface(h):
    blockshape(h,powder,[(-.8,13.3,10.84,1.32),(.03,14.38,11.98,1.34),(9.72,14.37,11.98,1.24),(10.44,13.88,11.6,1.3)])
    # inset blue eye, differently shaded recessed facets and radiating cuts
    h.box(tear,(-3.55,6.45,6.04),(2.37,2.43,.57),(0,0,-1),.115)
    for i,(x,y) in enumerate([(0,3.69),(1.37,3.75),(-1.38,3.72),(2.55,4.14),(-2.51,4.06),(3.6,4.67),(-3.65,4.72),(4.73,5.46),(-4.72,5.46)]):
        h.box(coal,(x,y-1.6,6.10),(1.04,1.01,.37),(0,0,[-5,3,7,-4,5,7,-6,-2,7][i]),.07)
    h.box(crack,(3.50,6.56,6.01),(2.84,3.15,.12),(0,0,-6))
    h.box(tear,(3.56,6.58,6.11),(2.54,2.68,.14))
    for t,pts in enumerate([[(2.29,7.59),(1.68,8.16),(1.75,8.74),(.99,9.75)],[(4.66,7.32),(5.34,7.66),(5.94,8.19)],[(4.6,5.89),(5.06,5.75),(5.71,4.82)],[(2.68,5.29),(2.19,4.82),(2.27,4.2)]]):
        h.line(crack,[(x,y,6.033) for x,y in pts],.12)
    for x,y,r in [(3.49,8.18,-7),(4.94,6.4,2),(2.13,7.02,0),(2.93,5.12,-6)]:
        h.box(side,(x,y,6.06),(1.24 if y>8 else .64,.93,.32),(0,0,r),.07)
    eye=h.bone('spark',(3.61,6.26,6.17))
    for i,(c,d) in enumerate([('154572',1.64),('0879b0',1.22),('04bffa',.89),('acfeff',.49),('ffffff',.24)]):
        eye.box(hot(c,.55 if i<2 else 1),(0,0,i*.056),(d,d,.12))
    h.bone('lid',(3.54,6.51,6.48)).box(coal,(0,0,0),(2.59,2.65,.53),(0,0,-5),.09)
    # carrot tapers in short, angled steps
    carrot=h.bone('carrot',(.05,5.01,5.78),(-5,5,0))
    for i,(c,w) in enumerate(zip(['aa4118','ed6117','d94a0a','f77813','f08218','fe9622'],[2.26,2,1.77,1.44,1.18,.85])):
        carrot.beam(bark(c),(0,0,i*.62),(0,0,i*.62+.69),w,w,.89,n=8)

def bucket(head):
    b=head.bone('pail',(0,9.21,0),(-2,-4,4))
    # Facets, a tarnished flange, top crust, bail hinged on both sides.
    b.loft(hatmat,[(0,16.42,15.77),(1.4,16.1,15.38),(7.7,14.14,13.43),(8,14.17,13.49)],n=20,square=1)
    for m,y,w,d in [(iron,-.23,16.74,.44),(edgemat,.08,16.88,.18),(metal('35485b'),.29,16.39,1.96),(edgemat,2.1,16.43,.2),(metal('465968'),7.46,14.32,.56)]:
        b.loft(m,[(y,w,w-.46),(y+d,w-.14,w-.6)],n=20,square=1)
    b.loft(snowcap,[(7.76,14.69,14.02),(8.44,14.55,14.28),(8.78,13.44,13.5)],n=20,square=.97)
    rng=random.Random(137)
    for i in range(20):
        a=i*tau/20;nr=degrees(a)
        for t in range(rng.randrange(1,4)):
            b.box(snowcap if t else powder,(6.87*sin(a),8.47+rng.uniform(-.17,.23),6.69*cos(a)),(rng.uniform(.74,2.49),rng.uniform(.42,.91),1.0),(0,nr,0))
        if i%4==1 or i%7==0:
            b.box(powder,(7.03*sin(a),7.81,6.81*cos(a)),(.64,rng.uniform(1,1.88),.51),(6,nr,0))
        if i%3==2:
            b.box(side,(8*sin(a),2.235,7.77*cos(a)),(1.33,.26,.7),(0,nr,0))
    for sign in (-1,1):
        b.box(iron,(sign*8.09,1.39,0),(.68,2.04,2.07),b=.17)
        b.beam(steel,(sign*8.28,1.49,0),(sign*8.85,1.49,0),.64,n=8)
    arm=b.bone('handle',(0,1.49,0),(-16,0,0))
    arm.line(metal('605c63'),[(8.49,0,0),(8.96,-6,-2.16),(6.28,-7.12,-6.14),(3,-7.12,-7.36),(-3,-7.12,-7.36),(-6.28,-7.12,-6.14),(-8.96,-6,-2.16),(-8.49,0,0)],.59,.47)
    arm.box(bark1,(0,-7.12,-7.36),(4.38,.83,.72))
    # two creases make a dent beneath the rim
    for m,dx,y,r in [(metal('143649'),.0,5.75,-29),(metal('41627a'),.19,5.02,13)]:
        b.prism(m,[(-.86,-.11),(.31,.52),(.79,.12),(.69,-.32)],0,.13,(9,0,r),(.34+dx,y,7.018+(5.75-y)*.16))

def limbs(b):
    def twig(node,a,z,w,paint=False):
        node.beam(bark1,a,z,w,w*.94,.86,twist=4)
        along=sub(z,a)
        if paint:
            top=(0,w*.5,0)
            for i in range(3):
                at=add(add(a,mul(along,.25+i*.23)),top)
                node.box(powder,at,(w*.68,.29,w*.78),(0,0,-13 if along[0]<0 else 16))
        node.box(bark2,z,(w*.82,w*.77,w*.86),(7,0,15))
    for k,j in [(-1,'left'),(1,'right')]:
        shoulder=b.bone(j+'_arm',(k*7.57,5.99,6.3))
        elbow=(k*6.92,2.75*k,.4)
        twig(shoulder,(0,0,0),(k*4.76,k*2.39,-.07),1.87,True)
        twig(shoulder,(k*4.3,k*2.24,0),elbow,1.67)
        fore=shoulder.bone(j+'_elbow',elbow)
        wrist=(k*2.77,k*4.34,1.35)
        twig(fore,(0,0,0),wrist,1.51)
        fore.beam(snowcap,(k*.23,1.1*k,.69),(k*1.52,3.8*k,1.59),.39,.76)
        hand=fore.bone(j+'_hand',wrist)
        hand.box(bark1,(k*.12,k*.57,.21),(1.84,1.78,1.54),(0,14,-23),.19)
        # Three hooked twigs per hand. The tips curl independently.
        for n,(x,y,z,dx,dy,dz) in enumerate([(-.9,3.94,.13,1.75,1.08,1.04),(2.65,3,.12,1.2,-.53,1.34),(3.68,.64,.14,.29,-1.23,1.28)]):
            finger=hand.bone(j+'_twig'+str(n),(k*.27,k*.77,.32))
            end=(k*x,k*y,z);hook=add(end,(k*dx,k*dy,dz))
            twig(finger,(0,0,0),end,1.02 if n!=1 else 1.15)
            finger.beam(bark2,end,hook,.93,.8,.93)
            finger.beam(bark3,hook,add(hook,(k*.22,-k*.84,.51)),.82,.77,.57)
            if k>0 and n<2:
                finger.beam(powder,add(end,(-.29,.34,.19)),add(hook,(-.22,.46,.03)),.28,.6)
def winterknit(b):
    band=b.bone('cowl',(0,10.96,6.54),(0,0,4))
    band.loft(scarf,[(-1.92,16.69,15.5),(-1.65,17.92,16.68),(-.39,17.64,16.08),(0,17.01,15.9),(.62,17.8,16.2),(1.76,17.46,15.95),(2.07,16.48,15.03)],n=16,square=.63)
    band.box(scarf,(-7.3,-.08,-1.5),(4.6,4.32,5.2),(3,12,16),.69)
    for j,length,org,r in [('banner',5.01,(-8.33,.44,-2.29),(0,-6,-7)),('streamer',4.42,(-8.18,-.66,-1.81),(3,2,9))]:
        for i in range(3):
            tail=(tail if i else band).bone(j+str(i),(-length,0,0)if i else org,r if not i else (0,0,5 if i==2 else -9))
            tail.box(scarf,(-length*.5,0,0),(length+.16,3.76 if j=='banner' else 3.28,.78))
        for t in range(-1,2):
            tail.box(scarf,(-length-.96,t*1.26,.09),(2.21-abs(t)*.43,.73,.68),(0,0,t*3))
    flap=band.bone('flap',(-4.54,-1.16,7.08),(-19,0,-25))
    flap.box(scarf,(0,-2.85,0),(3.37,5.88,.7))
    for n in (-1,0,1):
        flap.box(scarf,(n*1.15,-6.39,0),(.86,1.64,.55),(0,0,n*8))
def make():
    from winter import WinterRig
    rig=WinterRig('snowman')
    s=rig.root.bone('drift')
    jaw=snowbody(s)
    limbs(jaw)
    winterknit(jaw)
    head=jaw.bone('head',(0,12.41,6.45),(-1,0,11))
    coalface(head)
    bucket(head)
    return rig
