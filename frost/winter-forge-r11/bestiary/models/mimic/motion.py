"""A box pretending to be inanimate. All animation data is rigid and in local space."""
from sculpt import *
FPS=30
LENGTHS={'gift':60,'tease':81,'wake':54,'idle':108,'prowl':48,'bite':45,'hurt':30,'hide':54,'fuse':66,'burst':48}
LOOPS={'idle','gift','prowl'}
def clamp(t):
    return min(1.,max(0.,t))
def ease(t):
    u=clamp(t)
    return u*u*(3-2*u)
def curve(t,*keys):
    for (a,x),(b,y) in zip(keys,keys[1:]):
        if t<=b:return x+(y-x)*ease((t-a)/(b-a))
    return keys[-1][1]
def shock(t,start,end,cycles):
    u=clamp((t-start)/(end-start))
    return (1-u)**1.85*sin(tau*cycles*u)
def arcing(t,start,end):
    u=clamp((t-start)/(end-start))
    return 4*u*(1-u)

def frame(rig,n,t):
    # Independent controls for rise, extension, lid, spring, neck and the flame.
    p={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def setpose(name,o=None,r=None,size=None):
        if o is not None:p[name][:3]=o
        if r is not None:p[name][3:6]=r
        if size is not None:p[name][6:9]=size if type(size) in (tuple,list) else [size]*3
    a=tau*t
    x=y=z=rx=ry=rz=jump=flap=bounce=scan=blink=walk=wag=0
    openby=22.3
    high=show=out=lit=burn=1
    tension=explode=fire=vanish=0
    k=lambda *keys:curve(t,*keys)
    if n=='gift':
        high=out=show=lit=openby=0
        flap=shock(t,.32,.94,2.1)*2.5
    elif n=='tease':
        high=out=lit=0
        show=k((0,0),(.163,0),(.278,.97),(.381,.841),(.722,.846),(.781,0),(1,0))
        scan=k((0,0),(.284,0),(.332,-1),(.484,-.98),(.571,1),(.677,.858),(.741,0))
        openby=show*(.16+.1*sin(a*3))
        flap=shock(t,.096,.391,2)*6.91+shock(t,.764,1,2.1)*-11.31
        blink=k((0,0),(.451,0),(.467,1),(.491,0))
    elif n=='wake':
        high=k((0,0),(.214,0),(.393,1),(.62,1),(.718,.549),(.864,1.08),(1,1))
        out=k((0,0),(.237,0),(.389,1),(.618,1.14),(.729,.914),(1,1))
        show=k((0,0),(.054,0),(.181,1))
        jump=arcing(t,.254,.721)*3.383
        y=-.315*arcing(t,.672,.793)
        lit=k((0,0),(.28,0),(.468,1))
        openby=k((0,0),(.132,1),(.225,.52),(.437,32),(.571,29.3),(.72,12.6),(.847,24.3),(1,22.3))
        rx=k((0,0),(.227,0),(.396,-5.7),(.612,3.8),(.744,.757),(.892,-.915),(1,0))
        ry=sin(tau*1.5*t)*sin(pi*t)**2*7.44
        flap=shock(t,.117,.392,1.5)*7.71-shock(t,.284,.737,1.4)*15.9-shock(t,.705,1,1.8)*15.51
        bounce=shock(t,.691,1,1.71)*-11
        wag=sin(pi*t)*.51
    elif n=='idle':
        high=1+.09*sin(2*a)
        openby+=2.02*sin(a*2)+.942*sin(a*4)
        rx=-.871*sin(2*a)
        ry=k((0,0),(.124,0),(.294,-7),(.415,-6.76),(.633,8.554),(.752,7.15),(.891,0))
        rz=.366*ry
        scan=k((0,0),(.08,0),(.126,-.911),(.346,-.89),(.421,.848),(.682,.92),(.731,0))
        blink=k((0,0),(.348,0),(.374,1),(.4,0),(.783,0),(.799,.967),(.82,0))
        flap=1.86*sin(a*2)+.85*sin(a*4)+shock(t,.435,.693,1.63)*8
        wag=sin(a*3)+.217*sin(a*6)
    elif n=='prowl':
        walk=1
        high=1-.189*cos(2*a)
        x=.716*sin(a);z=.341*cos(2*a)
        rx=1.94*sin(2*a+.41);ry=4.351*sin(a);rz=3.246*sin(a-.54)
        openby+=2.737*cos(2*a-.281)
        flap=-5.31*cos(2*a-.875);bounce=4.53*sin(2*a-.827)
        wag=.79*sin(a*2-.5)
    elif n=='bite':
        load=arcing(t,0,.248)
        jump=arcing(t,.211,.56)*3.652+arcing(t,.631,.868)*1.547
        z=k((0,0),(.206,-2.61),(.499,5.63),(.614,5.31),(.887,0))
        high=k((0,1),(.19,.616),(.349,1.1),(.474,1.181),(.565,.641),(.692,.984),(.889,.86),(1,1))
        rx=k((0,0),(.19,-4),(.329,-6.145),(.491,11.38),(.585,4.27),(.67,1),(.773,-3.15),(1,0))
        ry=4.316*sin(a*1.5)*sin(pi*t)**2
        openby=k((0,22.3),(.169,15.2),(.355,36.64),(.411,37.66),(.485,.4),(.52,1.38),(.677,18.55),(.78,14.18),(.926,23.75),(1,22.3))
        blink=.47*load
        lit=k((0,1),(.297,1),(.412,0),(.607,0),(.797,1))
        bounce=-10*load+shock(t,.48,.781,1.27)*22
        flap=10*load-14*sin(pi*clamp((t-.21)/.25))-shock(t,.446,.991,3.2)*24
        wag=1.15*sin(a)
    elif n=='hurt':
        z=-2.95*arcing(t,0,.58)
        jump=1.887*arcing(t,0,.563)
        rz=-10.957*shock(t,0,1,1.504)
        rx=-14.421*shock(t,0,1,1.263);ry=16.78*shock(t,0,.87,1.325)
        openby+=12.471*shock(t,0,.951,1.901)
        high=1-.287*arcing(t,.517,.729)
        flap=24*shock(t,.06,.96,2.39);bounce=-14*shock(t,.03,.87,2.18)
        blink=k((0,0),(.131,1),(.294,1),(.402,.053),(.453,.761),(.52,0))
        wag=2.394*shock(t,.05,1,1.9)
    elif n=='hide':
        scan=k((0,0),(.08,-1),(.212,1),(.32,0))
        lit=k((0,1),(.146,1),(.274,0))
        show=k((0,1),(.361,1),(.526,0))
        high=k((0,1),(.201,1.12),(.528,0))
        out=k((0,1),(.217,1),(.49,0))
        ry=5.728*shock(t,0,.523,1.81)
        openby=k((0,22.3),(.18,26.463),(.377,1.614),(.459,0),(.499,1.512),(.557,0))
        flap=-12*arcing(t,.198,.46)-23*shock(t,.5,.988,2.41)
        bounce=-16*shock(t,.479,.913,2.1)
    elif n in ('fuse','burst'):
        tension=ease(t) if n=='fuse' else 1
        phase=(5*t+6*t*t) if n=='fuse' else 11+10*t
        burn=1-t**1.45 if n=='fuse' else 0
        lit=1-ease((t-.88)/.12) if n=='fuse' else 0
        wobble=sin(tau*phase)*tension
        x=.29*wobble;rx=1.721*wobble
        rz=3.28*sin(tau*phase*.5+pi*.09)*tension
        high=1-.324*tension+.068*wobble
        openby+=6.91*tension+2.617*wobble
        flap=5.765*wobble+7*tension
        bounce=-5.9*wobble
        wag=2*wobble
        if n=='burst':
            vanish=ease((t-.084)/.1)
            explode=ease((t-.015)/.101)
            fire=k((0,0),(.056,.201),(.149,1),(.241,.57),(.349,0))
            jump=arcing(t,.021,.386)*2.056
            openby+=14.21*explode
            high+=.43*explode
    visible=max(.001,1-vanish)
    mult=(1+.066*tension+.191*explode)*visible
    setpose('root',size=SCALE)
    pos=(x, .122+high*3.678+jump+y+vanish*6,z)
    rot=(rx,ry,rz)
    setpose('body',pos,rot,mult)
    setpose('hinge',(0,H+.24*openby,-Z),(-openby*.224,0,openby*.142))
    setpose('mask',(0,0,Z),size=(1,max(.001,show),1))
    setpose('lid',(0,show*MASK,Z))
    teeth=max(.001,ease((openby-1.6)/13.6))
    setpose('fangs',(0,.107*(1-teeth),Z),size=(1,teeth,1))
    setpose('mandible',(0,H+.03-.181*(1-teeth),0),size=(1,teeth,1))
    setpose('throat',size=(1,max(.001,openby),1))
    setpose('knot',r=(bounce,0,.248*flap))
    for s,kid in [(-1,'l'),(1,'r')]:
        setpose('loop_'+kid,r=(flap*.357,0,s*flap*(1+.092*s)))
        setpose('tail_'+kid,r=(-bounce*.42,-s*(28+flap*.25),s*(.451*flap+.19*bounce)))
        setpose('eye_'+kid,(s*4.861+.712*scan,1.217-.317*blink,Z+.14),size=(1,max(.001,1-blink),1))
        setpose('pupil_'+kid,(-s*.119+.497*scan,.275,.173))
        setpose('brow_'+kid,r=(0,0,s*(-3.824*blink+1.4*scan*s)))
    for s,f,name in PAWS:
        phase=a+(pi if s*f<0 else 0)
        step=sin(phase)*walk
        lift=max(0,cos(phase))**1.45*walk
        reach=jump*(.631 if f==1 else -.468)
        foot=((s*(6.78+2.921*out)+.36*x)*visible,max(0,(1-out))*2.113+1.81*lift+jump*(.848+.132*max(0,f))+6*vanish,
              (f*(4.817+2.948*out)+2.431*step+.918*z+reach)*visible)
        strength=max(.001,ease((out-.063)/.84))*visible
        setpose(name,foot,(-12*lift-3.1*jump,s*(10 if f>0 else 166),0),strength)
        # Each shin ends at a body-space socket regardless of pitch, recoil or yaw.
        hip=add(pos,mul(turn(axis(rot),(s*6.546,2.435,f*5.464)),mult))
        ankle=add(foot,(0,1.248*strength,-.09))
        d=sub(hip,ankle)
        slope=degrees(asin(max(-1,min(1,unit(d)[2]))));yaw=degrees(atan2(-d[0],d[1]))
        setpose('shin_'+name,ankle,(slope,0,yaw),(strength,max(.001,length(d)*min(1,strength*2)),strength))
    # Bend a square wick along an S. As it burns, arc length is consumed from the tip.
    def cord(v):
        u=v*(.071+.929*burn)
        return (4.203+u*5.891,.106+2.526*ease(u*3.051)+.858*sin(u*tau*1.04)+.484*wag*u,
                Z-2.286+4.414*u+.373*sin(tau*u-.7)*wag)
    for i in range(NSEG):
        o=cord(i/NSEG);d=sub(cord((i+1)/NSEG),o)
        incline=degrees(asin(max(-1,min(1,-unit(d)[2]))));heading=degrees(atan2(d[1],d[0]))
        v=max(.001,lit)
        setpose('wick_'+str(i),add((5.323,H-.38,Z-2.286),mul(sub(o,(5.323,-.38,Z-2.286)),lit)),(0,incline,heading),
                (max(.001,length(d)*v),v,v))
    tip=add((5.323,H-.38,Z-2.286),mul(sub(cord(1),(5.323,-.38,Z-2.286)),lit))
    setpose('match',tip,size=max(.001,lit))
    for j in range(NSPARK):
        q=(t*(6 if n=='idle' else 4)+j/NSPARK+.128)%1
        phi=j*1.933
        o=(1.79+1.77*sin(phi),3.184+1.186*cos(phi),1.516*cos(phi*2))
        brightness=max(.001,lit*sin(pi*q)**.647*(1+.41*tension))
        setpose('spark_'+str(j),add(tip,mul(o,(.45+.779*q)*lit)),(6*sin(phi),13*cos(phi),14*sin(phi)),brightness)
    setpose('flash',(0,9.416,0),(0,fire*6,fire*8),max(.001,fire))
    for i in range(NSTRIP):
        phase=tau*i/NSTRIP
        u=clamp((t-.098-i%3*.011)/(.758+.091*cos(i*57.14))) if n=='burst' else 0
        radius=u*(19.281+6.483*sin(i*7.62))
        height=8.99*(1-u)+(11.22+5.23*sin(i*56.1))*4*u*(1-u)
        o=(radius*cos(phase),height,radius*sin(phase))
        setpose('foil_'+str(i),o,(273*u,475*u*sin(i+.3),360*u*cos(phase)),max(.001,ease(u/.087)*(1-ease((u-.532)/.439))))
    return {s:[round(float(v),5)for v in tr]for s,tr in p.items()}

def clips(rig):
    return {n:dict(fps=FPS,loop=n in LOOPS,frames=[frame(rig,n,i/m)for i in range(m+1)])for n,m in LENGTHS.items()}
