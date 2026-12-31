"""Movement for a hinged wooden watchman. Feet plant on the measured soles.
Shoulder and elbow positions follow the two grips throughout the animation.
"""
from sculpt import *
FPS=30
LENGTHS={'wind':72,'idle':90,'march':42,'scan':84,'aim':36,'fire':30,'reload':72,'hurt':24,'collapse':66}
LOOPS={'idle','march','scan'}
def ease(u):
    v=max(0,min(1,u));return v*v*(3-2*v)
def curve(t,*keys):
    for (a,x),(b,y) in zip(keys,keys[1:]):
        if t<=b:return x+(y-x)*ease((t-a)/(b-a))
    return keys[-1][1]
def align(a,b):
    # Transport the X and Z axes by the smallest rotation from -Y.
    x,y,z=unit(sub(b,a))
    d=max(1e-8,1-y)
    return degrees(atan2(-z,1-z*z/d)),degrees(asin(max(-1,min(1,x*z/d)))),degrees(atan2(x,1-x*x/d))
def two_link(a,b,pole):
    direction=unit(sub(b,a))
    bend=unit(sub(pole,mul(direction,dot(pole,direction))))
    d=length(sub(b,a))
    if d>UPPER+REACH-.05:
        a=add(a,mul(direction,d-UPPER-REACH+.05));d=UPPER+REACH-.05
    along=(UPPER**2+d*d-REACH**2)/(2*d)
    return a,add(add(a,mul(direction,along)),mul(bend,sqrt(max(0,UPPER**2-along**2))))
def stride(t):
    thigh=curve(t,(0,0),(.09,27),(.203,65),(.248,63),(.396,14),(.5,0),(.692,-11),(.893,-17),(1,0))
    bend=curve(t,(0,0),(.079,36),(.144,21),(.192,1),(.233,4),(.332,1),(.411,5),(.48,0),(.9,0),(1,0))
    boot=curve(t,(0,0),(.078,-14),(.171,39),(.23,61),(.278,36),(.38,0),(1,0))
    return thigh,bend,boot
def frame(rig,clip,t):
    def k(*pairs):return curve(t,*pairs)
    cycle=t*tau
    wave=sin(cycle);double=sin(cycle*2)
    a={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def setpose(n,p=None,r=None,size=None):
        if p is not None:a[n][:3]=p
        if r is not None:a[n][3:6]=r
        if size is not None:a[n][6:9]=[size]*3
    clock=tilt=twist=nod=jaw=plume=look=lean=kick=aim=hit=flinch=lock=ratchet=bob=shift=stiff=shiver=lower=roll=heel=0.
    load=handle=pull=turnwheel=flick=0.
    light=1
    if clip=='idle':
        bob=.19*wave
        look=k((0,0),(.16,0),(.26,8),(.55,8),(.63,-3),(.77,0))
        nod=.8*double
        jaw=k((0,0),(.27,0),(.31,.27),(.349,0))
        plume=2*wave;clock=2.2*double
    if clip=='march':
        heel=1
        shift=.73*wave
        twist=-2.7*wave
        lean=-2.45*wave
        bob=.18*double
        nod=-1.93*double
        look=-.75*twist
        jaw=.28*sin(cycle*2)**4
        plume=6.9*double-3.1*wave
        clock=-5.5*double
    if clip=='scan':
        look=k((0,0),(.145,35),(.19,29),(.37,29),(.513,-44),(.584,-38),(.81,-38),(.94,3),(1,0))
        nod=k((0,0),(.249,0),(.32,12),(.42,0),(.609,-6),(.702,2),(.84,0))
        twist=look*.24
        clock=look*.56
        tilt=look*.14
        plume=double*4;bob=.32*wave
        jaw=k((0,0),(.46,0),(.51,.68),(.56,0),(.611,.46),(.66,0))
    if clip in ('collapse','wind'):
        if clip=='wind':
            lower=k((0,1),(.217,.92),(.5,.8),(.74,-.034),(.82,.041),(.945,0))
            clock=k((0,0),(.19,-92),(.24,-87),(.415,-218),(.45,-212),(.655,-383),(.728,-352),(.797,-364),(1,-360))
            light=k((0,.001),(.24,.001),(.3,.54),(.37,.001),(.53,.001),(.603,1.34),(.68,.81),(.78,1))
            shiver=k((0,0),(.37,.3),(.67,1),(.9,0))*sin(cycle*8)
            nod=k((0,0),(.53,0),(.73,-16),(.82,6),(.94,0))
            jaw=k((0,0),(.54,0),(.684,1.12),(.741,.04),(.813,.48),(.86,0))
            plume=11*sin(4*cycle)*sin(pi*t)**2
        else:
            hit=k((0,0),(.124,1),(.263,.16),(.43,0))
            lower=k((0,0),(.26,0),(.38,.09),(.617,1),(.724,.89),(.877,1))
            clock=k((0,0),(.242,41),(.49,285),(.685,399),(.81,349),(.905,365),(1,360))
            nod=k((0,0),(.1,-12),(.57,-5),(.736,12),(.89,0))
            jaw=k((0,0),(.19,1.11),(.65,1),(.7,0),(.759,.31),(.879,0))
            plume=12*sin(4*cycle)*sin(pi*t)**2
            light=k((0,1),(.42,1),(.5,.001),(.56,.64),(.65,.001),(.76,.38),(.81,.001))
        tilt=7*lower+shiver
        twist=-5*lower+2*shiver
        nod+=19*lower
        shift=.18*shiver
    if clip=='aim':
        aim=k((0,0),(.16,.055),(.69,1.023),(.815,.965),(1,1))
        bob=k((0,0),(.19,-.68),(.47,.1),(.782,0))
        nod=k((0,0),(.14,-5),(.351,-3),(.712,1.8),(.9,0))
        clock=k((0,0),(.24,13),(.67,0))
        plume=-8*double*sin(pi*t)
        lock=k((0,0),(.26,0),(.42,1.24),(.48,1))
    if clip=='fire':
        aim=1
        lock=k((0,1),(.13,1),(.196,0))
        kick=k((0,0),(.197,0),(.29,1),(.44,.67),(.742,-.089),(.944,0))
        flinch=k((0,0),(.236,0),(.353,1),(.587,-.28),(.827,0))
        clock=k((0,0),(.2,0),(.33,41),(.617,379),(.72,353),(.849,363),(1,360))
        jaw=k((0,0),(.2,0),(.321,1.06),(.482,0),(.577,.32),(.64,0))
        plume=k((0,0),(.229,0),(.37,22),(.54,-19),(.668,8),(.87,0))
        light=1+.64*kick
    if clip=='reload':
        aim=k((0,1),(.25,0))
        load=k((0,0),(.275,1),(.72,1),(.946,0))
        handle=k((0,0),(.21,0),(.32,.43),(.414,1),(.679,1),(.82,0))
        pull=k((0,0),(.42,0),(.514,1),(.57,.05),(.627,.84),(.69,0))
        flick=k((0,0),(.15,0),(.302,1),(.385,0),(.711,0),(.817,-1),(.95,0))
        nod=load*14+pull*3
        look=-load*7
        tilt=4*load
        lock=.69*pull
        jaw=.38*pull
        clock=k((0,0),(.274,0),(.52,-193),(.59,-176),(.831,-369),(.93,-357),(1,-360))
        plume=4*flick-4*pull
    if clip=='hurt':
        hit=k((0,0),(.169,1),(.369,.54),(.58,-.16),(.719,.076),(.96,0))
        tilt=hit*14
        nod=hit*-9
        jaw=hit*.91
        plume=k((0,0),(.21,15),(.439,-14),(.657,6),(1,0))
        clock=-31*hit;light=max(.02,1-.94*hit)
    # Pinned boots. The supporting heel defines the height of the pelvis.
    floor=[]
    for side,L in [(-1,'l'),(1,'r')]:
        thigh,bend,toe=stride((t+(0 if side==-1 else .5))%1) if heel else (0,0,0)
        thigh+=aim*(10 if side<0 else -8)+7*hit+93*lower
        bend+=aim*(6 if side<0 else 2)+13*hit+7*lower
        toe+=74*lower
        sole_top=ANKLE*cos(radians(toe))+max(2.13*sin(radians(toe)),-4.32*sin(radians(toe)))
        spread=side*((7.15-1.6*side*wave)*heel*wave**2+4*aim+3*lower)
        floor.append(cos(radians(spread))*(THIGH*cos(radians(thigh))+CALF*cos(radians(thigh-bend)))+sole_top)
        setpose('thigh_'+L,r=(-thigh,0,spread))
        setpose('shin_'+L,r=(bend,0,0))
        # Cancel the lateral hip angle in shin space, so the sole lands flat.
        m=np.array(axis((thigh-bend,0,0))) @ np.array(axis((-toe,0,-spread)))
        setpose('boot_'+L,r=(degrees(atan2(m[2,1],m[2,2])),-degrees(asin(m[2,0])),degrees(atan2(m[1,0],m[0,0]))))
        setpose('skirt_'+L,r=(-max(0,thigh)*.925,0,side*(3+3*abs(wave)*heel)))
    setpose('hips',(shift,max(max(floor),3.24)+.039,0))
    setpose('chest',r=(aim*3-6*kick-9*hit+lower*7,twist+aim*27+11*hit,lean+hit*5.7))
    setpose('head',r=(nod+aim*3-5*flinch,look+5-30*aim-19*hit,tilt-8*aim-1.75*heel*wave))
    setpose('jaw',(0,.152-jaw*.95,3.52),(jaw*9,0,0))
    setpose('shako',(0,5.83+.185*abs(flinch)+.33*hit,-.06),(1.2*plume/6,0,-1.7*hit))
    setpose('plume',r=(plume,0,.43*plume))
    for L in ('l','r'):
        setpose('eye_'+L,size=max(.001,light))
    setpose('key',r=(0,0,clock))
    setpose('spring',r=(0,0,-clock*2))
    # One rigid musket controls both wrists, even during the recoil.
    p=(-.31+aim*2.15-.12*load,4.57+bob+aim*4.82+1.22*kick+load*.52+pull*.29+hit*.51+lower*.09,
        7.78+.61*aim-.72*kick+.07*load+.15*lower)
    rot=(-21.25+aim*21.25-12*kick-26*load-4*flick-6*hit+12*lower,
         -29.5+aim*2.5-8*load+3.4*flick-1.9*hit,
         -1.5+aim*2.7+load*9+pull*4+10*hit)
    setpose('musket',p,rot)
    setpose('hammer',r=(-24*lock+15*kick,0,0))
    flash=k((0,.001),(.173,.001),(.2,.72),(.236,1.18),(.269,.86),(.336,.001)) if clip=='fire' else .001
    setpose('flare',size=flash)
    for side,L in [(-1,'l'),(1,'r')]:
        center=(-.065,-2.1,4.35) if side<0 else (.39+handle*1.82,-2.78+handle*2.83,-3.23+handle*4.21-pull*.89)
        setpose('hand_'+L,center,(7*side-7*pull,side*3,side*-5+handle*9*(side>0)))
        wrist=add(p,turn(axis(rot),center))
        start=(side*(5.96-.42*aim),SHOULDER,1.04*aim+.38*load)
        pole=(-.91,-.9,-.49) if side<0 else (.61,-.77,-1.02)
        start,elbow=two_link(start,wrist,pole)
        setpose('arm_'+L,start,align(start,elbow))
        setpose('sleeve_'+L,elbow,align(elbow,wrist))
        setpose('epaulet_'+L,add(start,(0,.98,0)),(-7*aim-4*kick,-2*side,side*(-5+plume*.16-2*pull)))
    return {n:[round(float(v),5)for v in values]for n,values in a.items()}
def clips(rig):
    return {n:dict(fps=FPS,loop=n in LOOPS,frames=[frame(rig,n,i/m)for i in range(m+1)])for n,m in LENGTHS.items()}
