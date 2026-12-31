"""Grounded stance, planted-foot crouches and grip-driven arms, sampled at 30 Hz."""
from sculpt import *
FPS=30
LENGTHS={'idle':96,'stalk':60,'ambush':90,'track':84,'aim':42,'hold':45,'fire':30,'reload':72,'hurt':27,'fall':72}
LOOPS={'idle','stalk','ambush','track','hold'}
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
def two_link(a,b,pole,upper=UPPER,reach=REACH):
    direction=unit(sub(b,a))
    bend=unit(sub(pole,mul(direction,dot(pole,direction))))
    d=length(sub(b,a))
    if d>upper+reach-.05:
        a=add(a,mul(direction,d-UPPER-REACH+.05));d=upper+reach-.05
    along=(upper**2+d*d-reach**2)/(2*d)
    return a,add(add(a,mul(direction,along)),mul(bend,sqrt(max(0,upper**2-along**2))))

def euler(matrix):
    m=matrix
    return degrees(atan2(m[2,1],m[2,2])),-degrees(asin(max(-1,min(1,m[2,0])))),degrees(atan2(m[1,0],m[0,0]))
def relative(parent,child):
    return euler(np.array(axis(parent)).T @ np.array(axis(child)))
def frame(rig,clip,t):
    def k(*pairs):return curve(t,*pairs)
    cycle=t*tau;wave=sin(cycle);double=sin(cycle*2);soft=sin(pi*t)**2
    poses={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def setpose(n,p=None,r=None,size=None):
        if p is not None:poses[n][:3]=p
        if r is not None:poses[n][3:6]=r
        if size is not None:poses[n][6:9]=[size]*3
    breath=wave if clip in ('idle','ambush','track') else 0
    sweep=fear=gaze=tip=tilt=ajar=wind=lift=drift=fall=step=lean=roll=aim=kick=hit=flinch=0.
    load=handle=pull=twist=case=lock=0.
    glint=1.
    if clip=='idle':
        wind=.54*wave+.19*double
        tip=-1.24*breath
        gaze=k((0,0),(.14,0),(.34,9),(.59,9),(.946,0))
        glint=1+.113*wave
    if clip=='stalk':
        step=1
        drift=1.27*wave
        lift=.44-.44*cos(cycle*2)-.08*double
        sweep=4.041*(1-cos(cycle))
        roll=1.81*wave
        lean=1.31*double
        tip=-1.47*double
        gaze=-.72*sweep
        wind=.97*wave-.464*double
        breath=.3*double
    if clip=='ambush':
        ajar=k((0,0),(.32,.94),(.485,1),(.746,.86),(.954,0))
        drift=-2.21*ajar
        gaze=k((0,0),(.277,-14),(.48,-8),(.639,23),(.847,12),(1,0))
        sweep=7*ajar
        lean=9*ajar
        tilt=6*ajar
        tip=-2*ajar
        wind=double*.5
        glint=1-.39*ajar
    if clip=='track':
        gaze=k((0,0),(.174,-31),(.26,-33),(.538,18),(.638,24),(.847,20),(1,0))
        tilt=-.174*gaze
        tip=k((0,0),(.26,7),(.6,-6),(.816,-3),(1,0))
        sweep=gaze*.37
        lean=1.6*double
        drift=wave*.69
        wind=.51*wave
    if clip=='aim':
        aim=k((0,0),(.194,.125),(.7,.967),(.826,1.008),(1,1))
        lift=k((0,0),(.16,-.712),(.53,.43),(.843,0))
        tip=k((0,0),(.13,-5),(.38,-3),(.641,4),(.937,0))
        wind=double*soft
        glint=1+.26*soft
    if clip=='hold':
        breath=.123*wave
        gaze=.56*double
        aim=1
        tip=.192*wave
        glint=1+.279*soft
    if clip=='fire':
        aim=1
        kick=k((0,0),(.19,0),(.294,1),(.4,.711),(.751,-.04),(.976,0))
        flinch=k((0,0),(.227,0),(.369,1),(.614,-.17),(.9,0))
        wind=k((0,0),(.223,0),(.312,1.5),(.523,-1.13),(.721,.65),(.91,0))
        glint=1-.7*kick
    if clip=='reload':
        aim=k((0,1),(.36,0))
        load=k((0,0),(.282,.967),(.42,1),(.7,.959),(.965,0))
        handle=k((0,0),(.19,0),(.393,1),(.682,1),(.843,0))
        twist=k((0,0),(.36,0),(.426,1),(.631,1),(.705,0))
        pull=k((0,0),(.43,0),(.523,1),(.56,1),(.644,0))
        case=k((0,0),(.484,0),(.922,1))
        tip=load*14+pull*3
        tilt=3.12*load
        gaze=-12*load
        wind=.5*double
    if clip=='hurt':
        hit=k((0,0),(.142,1),(.398,.44),(.672,-.06),(.928,0))
        tip=-13*hit;gaze=-19*hit;tilt=11*hit
        sweep=16*hit
        wind=.94*double
        glint=1-.83*hit
    if clip=='fall':
        hit=k((0,0),(.084,1),(.312,0))
        fall=k((0,0),(.148,0),(.333,.26),(.581,1),(.683,.949),(.841,1))
        lean=k((0,0),(.151,-8),(.511,6),(.661,17),(.84,11),(1,14))
        tip=k((0,0),(.15,-11),(.48,4),(.679,17),(.796,9),(1,14))
        tilt=-16*fall;gaze=-11*fall
        roll=6*fall
        wind=1.3*sin(3*cycle)*soft
        glint=k((0,1),(.186,.624),(.272,1),(.48,.217),(.567,.584),(.808,.001))
    # A bent, asymmetric stance. In a step the planted foot tracks back at a
    # constant speed. The travelling boot eases forward and rolls through the toe.
    hips=(drift,20.42+lift-.84*aim-4.39*ajar-.72*hit-8.74*fall+.096*breath,0)
    setpose('hips',hips)
    for side,L in [(-1,'l'),(1,'r')]:
        phase=(t if side<0 else (t+.5)%1) if step else (0 if side<0 else .5)
        swing=sin(tau*phase)**2 if phase<.5 else 0
        z=-6.47+12.94*(ease(phase*2)if phase<.5 else (1-phase)*2)
        toe=curve(phase,(0,0),(.124,-22),(.27,-7),(.419,14),(.5,0)) if step else 0
        z=z*(1-fall)-8.953*fall
        toe-=75.33*fall
        foot_y=ANKLE*cos(radians(toe))+max(2.46*sin(radians(toe)),-5.026*sin(radians(toe)))
        goal=(side*(4.714+.48*swing)-drift,.048+foot_y+2.43*swing-hips[1],z)
        hip=(side*2.44,0,0)
        anchor,knee=two_link(hip,goal,(side*.135,0,1),THIGH,SHIN)
        qa=align(anchor,knee);qb=align(knee,goal)
        foot=(-toe,side*7.7,0)
        setpose('thigh_'+L,anchor,qa)
        setpose('shin_'+L,(0,-THIGH,0),relative(qa,qb))
        setpose('boot_'+L,(0,-SHIN,0),relative(qb,foot))
        # Open the split front over each bent knee. Keep the rear tails behind.
        advance=max(0,-qa[0])
        split=side*(7.13+advance*.067+2.01*ajar+16*fall)
        skirt=-advance*1.086-.97+1.3*wind-5.31*swing-3.22*ajar
        setpose('panel_'+L,r=(skirt,side*(8.61+advance*.156),split))
        setpose('hem_'+L,r=(advance*.574+wind*2.16-7.9*swing-42*fall,-3*wind,side*(3.74+fall*16)))
        setpose('tail_'+L,r=(15+abs(z)*.86+28*fall+4.49*wind,side*3,side*(5+fall*11)))
        setpose('gusset_'+L,r=(5.291-advance*.333+3.17*wind+fall*37,side*7,side*(10.3+advance*.09+fall*21)))
        if side<0:setpose('pouch',r=(wind*11,-42+lean*.2,-roll*2))
    pitch=15.67+lean-10.8*aim-7.49*kick-12.14*hit-.66*breath
    yaw=-4.5+sweep-37.5*aim+4.47*kick
    setpose('chest',r=(pitch,yaw,roll+1.34+hit*6))
    setpose('head',r=(-7.96-.611*lean+tip+2.74*aim-4*flinch,-5.31+gaze+45.31*aim-2*kick,-6.49+tilt+14.71*aim))
    setpose('hat',r=(-.88+.77*wind+3.18*hit,0,.33*wind))
    for side,L in [(-1,'l'),(1,'r')]:
        setpose('eye_'+L,size=max(.001,glint))
        setpose('ear_'+L,r=(1.61+2.61*wind+5.1*hit+1.9*flinch-.28*tip,-side*8,side*(9+.71*wind-.16*tilt)+roll*.33))
    # Stagger the small ice clouds. At both ends of a take the air is clear.
    until={'idle':(.099,.691),'stalk':(.197,.75),'ambush':(.16,.565),'track':(.463,.919),
           'fire':(.442,.985),'reload':(.234,.843),'hurt':(.193,.961),'fall':(.046,.556)}
    for i in range(4):
        low,high=until.get(clip,(2,3))
        q=max(0,min(1,((t-low)/(high-low)-i*.091)/.727))
        amount=max(.001,sin(pi*q)**.84*(.605+.611*q+.175*(i%2)))
        if q>=1:
            stop=low+(high-low)*(.727+.091*i)
            q=1-ease((t-stop)/(1-stop)) if stop<1 else 0
        setpose('mist_'+str(i),(q*(1.15*sin(i*7.82)+1.2*q),1.136+q*(1.127+.723*sin(i*4.85)),5.11+q*(5.72-.23*i)),
                (q*7,q*11+i*7,-q*6),amount)
    setpose('collar',r=(-5.38-.12*lean+2.61*breath,-3-1.6*wind,-1.9+roll*.21))
    for i,tag in enumerate(['front','back']):
        setpose('scarf_'+tag,r=(-19-3*i-.42*lean+6*wind,12+2*wind,9+i*12+4.3*wind+4.1*breath+roll))
        setpose('fringe_'+tag,r=(3*breath-2*wind,8*wind,2+wind*5+5*i+2*breath))
    setpose('whistle',r=(-pitch*.84+wind*4,5*wind-12,-roll+9*wind+3.126*breath))
    # Bring the long stock to the shoulder as the body turns side-on.
    pos=(-3.81+6.28*aim-1.49*load+1.17*hit,4.59+.117*breath+11.31*aim+1.02*kick+.367*step*double+2.22*load+1.63*hit+1.197*ajar,
         8.44+5.312*aim-1.376*kick+.322*breath+.494*pull+1.73*fall+1.064*ajar)
    rot=(-2.115-.91*aim-8.74*kick-15.621*load-7*hit+5.5*fall+.95*wind-2.41*ajar,
         60.5-18.5*aim-4*load-1.12*wind-4.19*hit,
         -3.96+3.958*aim-4*load+1.987*pull-2.742*fall+2.391*roll)
    setpose('rifle',pos,rot)
    setpose('bolt',(0,.671,-.169-2.01*pull),(0,0,-52.7*twist))
    if case>=1:case=0
    setpose('case',(-8.71*case,.734+17.32*case-23.64*case*case,.561-case),
            (642*case,410*case,211*case),max(.001,ease(case*17)*ease((1-case)*5)))
    flash=k((0,.001),(.171,.001),(.2,.82),(.232,1.14),(.263,.77),(.328,.001)) if clip=='fire' else .001
    setpose('flare',size=flash)
    for side,L in [(-1,'l'),(1,'r')]:
        # The trigger mitten leaves the stock only to work the bolt.
        grip=(-.44-1.413*handle,-.867+1.871*handle,-4.62+2.98*handle-1.97*pull) if side<0 else (.036,-1.469,8.69-4.16*aim-1.21*load)
        setpose('hand_'+L,grip,(side*8,-side*3,side*6.8+handle*18*(side<0)))
        wrist=add(pos,turn(axis(rot),grip))
        shoulder=(side*(6.31-.7*aim),SHOULDER+.844*aim+.23*breath,(-.03+2.66*aim if side>0 else -.843*aim)+1.146*load)
        pole=(-1.21,-.673,-1.069) if side<0 else (.231,-1.072,-.217)
        anchor,elbow=two_link(shoulder,wrist,pole)
        setpose('arm_'+L,anchor,align(anchor,elbow))
        setpose('sleeve_'+L,elbow,align(elbow,wrist))
        setpose('mantle_'+L,add(anchor,(0,.113,0)),(-6.3-3.21*lead(aim,side),side*8.21,side*(-14.32+2.61*wind-1.796*pull)))
    return {n:[round(float(v),5)for v in values]for n,values in poses.items()}
def lead(aim,k):
    return aim*(1 if k>0 else -.6)
def clips(rig):
    return {n:dict(fps=FPS,loop=n in LOOPS,frames=[frame(rig,n,i/m)for i in range(m+1)])for n,m in LENGTHS.items()}
