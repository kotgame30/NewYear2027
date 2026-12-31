"""Sampled chamber choreography; all rotations use Rz @ Ry @ Rx."""
from sculpt import *
FPS=30
LENGTHS={'ready':96,'watch':75,'laugh':81,'walk':48,'run':30,'knock':66,'aim':60,'throw':66,'draw':69,'spell':81,'guard':54,'hurt':33,'fall':90}
LOOPS={'ready','walk','run'}
def smooth(t,a,b):
    v=max(0,min(1,(t-a)/(b-a)))
    return v*v*(3-2*v)
def gate(t,a,b,c,d):
    return smooth(t,a,b)-smooth(t,c,d)
def peak(t,a,b,c):
    return gate(t,a,b,b,c)
def clamp(t):
    return max(0,min(1,t))
def toss(t):
    # Reach back, whip the ball out beyond the shoulder, then follow through.
    back=gate(t,0,.224,.255,.461)
    swing=gate(t,.218,.476,.58,.915)
    arc=peak(t,.263,.37,.474)
    return (17.471+1.236*back-7.335*swing+1.369*arc,
            46.38-3.723*back-12.039*swing+3.457*arc,
            3.595-10.126*back+14.739*swing),-37*back-22*swing
HOLD=(1.027,-.75,1.257)
RELEASE=.357
IMPACT=.813
def ballistic(t):
    phase=clamp((t-RELEASE)/(IMPACT-RELEASE))
    hand,raise_angle=toss(RELEASE)
    pin=add(hand,turn(axis((0,-11,-13+raise_angle)),HOLD))
    offset=(0,-7.545,0)
    start=add(pin,turn(axis((22,0,-12)),offset))
    goal=(20.16,3.019,32.31)
    pos=add(lerp(start,goal,phase),(0,77.8*phase*(1-phase),0))
    rot=(22+267*phase,-77*phase,-12+51*phase)
    return sub(pos,turn(axis(rot),offset)),rot

def aim(a,b,base):
    x,y,z=sub(b,a)
    ang=(degrees(atan2(-z,hypot(x,y))),0,degrees(atan2(x,-y)))
    return (*a,*ang,1,length((x,y,z))/base,1)
def point(q,offset=ZERO):
    return add(q[:3],turn(axis(q[3:6]),tuple(x*y for x,y in zip(offset,q[6:]))))
def pose(model,key,t):
    f={b.key:(*b.org,*b.rot,1,1,1) for b in model.bones}
    def setpart(k,xyz=None,rot=None,scale=1):
        a=f[k]
        f[k]=(*(a[:3] if xyz is None else xyz),*(a[3:6] if rot is None else rot),*((scale,)*3 if isinstance(scale,(int,float)) else scale))
    # Character space before gesture offsets.
    waist=(0,28.974,0)
    chest=(0,0,0)
    head=(0,14.25,-2.76)
    sidestep=0
    hand=[(-17.236,29.847,8.527),(17.471,46.38,3.595)]
    elbow=[(-11.116,31.293,2.14),(11.872,38.387,2.129)]
    feet=[(-11.21,0,4.56),(9.947,0,-4.56)]
    footang=[-30.113,54.313]
    twist=(0,0,5.12)
    raising=0
    tilt=0
    orb=(0,0,0)
    cycle=t*tau
    side=sin(cycle)
    move=sin(pi*t)**2
    beat=sin(2*cycle)
    blink=nod=jaw=squint=grin=0
    step=0
    scale=1
    trail=0
    sway=0
    lift=0
    collapse=0
    chest=(.931*beat,0,.691*side)
    head=(-.941*beat,14.25+1.45*side,-2.76)
    waist=add(waist,(.175*side,.317*beat,0))
    hand[0]=add(hand[0],(.304*side,.31*beat,.493*side))
    hand[1]=add(hand[1],(-.284*side,.49*beat,-.261*side))
    orb=(2.566*beat,3.896*side,-3.474*side)
    if key=='ready':
        blink=peak(t,.662,.689,.72)
        grin=move
        jaw=1.623*beat
        head=add(head,(-2.381*move,4.27*side,-3.589*move))
    elif key=='watch':
        a=gate(t,.033,.216,.397,.551)
        b=gate(t,.409,.574,.749,.989)
        head=add(head,(-6*a+6.78*b,-34*a+22*b,4*a-7.2*b))
        chest=add(chest,(1.81*b,-9*a+8*b,4*a-2*b))
        hand[1]=add(hand[1],(2*a+1.623*b,-5.911*a-5.245*b,3*b))
        squint=.84*a+.58*b
        blink=peak(t,.386,.421,.477)
        grin=.557*b
        orb=add(orb,(8*side,2.4*side,5*beat))
    elif key=='laugh':
        peal=sin(3*cycle-.53)*move
        x=4.811*peal
        chest=(-6.309*move+x,8*side,-6*move)
        head=(-8.39*move+1.219*x,14.25-17*move,-2.76+8*move)
        waist=add(waist,(.631*side,peal*1.271,1.851*move))
        hand[0]=add(hand[0],(1.05*side,2.421*peal,2.667*move))
        hand[1]=add(hand[1],(1.541*move,-8.19*move+peal*1.48,-1.7*side))
        blink=.84*move
        grin=move
        jaw=move*17.84-12.2*peal
        orb=add(orb,(8.74*peal,5*beat,-9.6*beat))
        sway=10*peal
    elif key in ('walk','run'):
        # The supporting foot moves back linearly at the speed of the body.
        # Its partner accelerates in the air, easing into and out of contact.
        fast=key=='run'
        phase=t*2
        for i in range(2):
            h=(phase+i)%2
            flight=max(h-1,0)
            up=sin(pi*flight)**2
            stride=4.56-9.12*h+18.24*smooth(flight,0,1)
            feet[i]=(feet[i][0]+(1-i*2)*up*2.52,up*(3.46 if fast else 2.393),stride)
            footang[i]+=(-1 if i else 1)*up*12
        step=side*(1.243 if fast else .803)
        waist=add(waist,(-1.921*side,(1.527 if fast else .871)*side**2,-1.457*move))
        tilt=2.484*side
        sidestep=-4.014*step
        chest=(move*(9.136 if fast else 3.86)+1.621*beat,12.99*step,1.753*side)
        head=add(head,(-5.264*move,-8.21*step,-2.71*side))
        hand[0]=add(hand[0],(-1.68*side,1.217*step+1.358*move,5.673*move))
        hand[1]=add(hand[1],(-.773*side,-6.483*move+beat*1.7,-6.48*move))
        twist=(1.09*move-1.566*side**2,9.12*side,5.12-4.817*step)
        orb=add(orb,(12*step,-6*step,9.46*side))
        sway=8.311*beat
    elif key=='knock':
        lift=peak(t,.01,.301,.468)
        slam=gate(t,.282,.471,.513,.982)
        after=peak(t,.463,.593,.769)
        hand[0]=add(hand[0],(-1.781*lift,7.284*lift-7.412*slam+.634*after,3.723*slam))
        hand[1]=add(hand[1],(.791*lift,-4.133*slam,-2.819*slam))
        waist=add(waist,(-2*slam,-2.438*slam+.643*after,0))
        chest=(13*slam-5*lift,-6.711*lift+7.13*slam,10.122*slam)
        head=add(head,(7.761*slam,-17*slam,-7.817*slam))
        twist=(-11.9*lift,2.792*lift,5.12+9*lift-3.243*slam)
        blink=peak(t,.43,.479,.592)
        grin=lift
        sway=9.276*after
        jaw=10.4*slam
        orb=add(orb,(-14*after,0,11*slam))
    elif key=='aim':
        pull=gate(t,.021,.386,.629,.996)
        hand[1]=add(hand[1],(-.625*pull,-4.191*pull,10.813*pull))
        head=add(head,(3.112*pull,9.72*pull,-4.146*pull))
        chest=(1.362*pull,4.559*pull,-1.948*pull)
        squint=pull
        raising=11.6*pull
        jaw=6.112*pull
        orb=(7.255*pull,-3.571*pull,-4.121*beat)
    elif key=='throw':
        hand[1],raising=toss(t)
        back=gate(t,.018,.221,.245,.455)
        swing=gate(t,.201,.493,.56,.952)
        waist=add(waist,(2.31*back-1.64*swing,-1.69*back-1.71*swing,-1.625*back+1.999*swing))
        chest=(-8.047*back+16.473*swing,18.3*back-31.6*swing,-6.71*back+8.811*swing)
        sidestep=3.492*back-4.836*swing
        head=(5.217*back-9.459*swing,14.25-18.22*back+23.198*swing,-2.76+9.13*back-7.19*swing)
        hand[0]=add(hand[0],(-.767*back-4.817*swing,-2.992*back+2.031*swing,1.73*back+7.684*swing))
        twist=(-5.339*swing,5.211*side,5.12-9.341*swing)
        blink=peak(t,.265,.334,.394)
        jaw=13.989*swing
        trail=swing-back
        sway=17*peak(t,.281,.494,.742)-6.563*back
        orb=lerp((-18.192*back,0,11.148*back),(22,0,-12),smooth(t,.272,RELEASE))
    elif key=='draw':
        collect=gate(t,.014,.366,.448,.844)
        hand[1]=lerp(hand[1],(9.298,30.624,8.47),collect)
        raising=49.12*collect
        head=add(head,(10.74*collect,14.078*collect,6.51*collect))
        chest=(8.425*collect,4.796*collect,-8.861*collect)
        waist=add(waist,(1.11*collect,-1.22*collect,.61*collect))
        blink=peak(t,.396,.443,.506)
        orb=add(orb,(-14*collect,0,22.941*peak(t,.403,.576,.82)-4*peak(t,.712,.841,1)))
        scale=max(.0001,smooth(t,.444,.699))
    elif key=='spell':
        a=gate(t,.05,.334,.503,.849)
        b=peak(t,.372,.58,.897)
        hand[0]=add(hand[0],(-3.384*a,3.867*a-1.491*b,6.781*b+3.492*a))
        twist=(5.349*b-13.35*a,38.359*a,5.12+24*a-23.949*b)
        chest=(-6.882*a+9.123*b,14.028*move,7.61*b)
        hand[1]=add(hand[1],(1.728*a,-4.63*b,-3.17*move))
        head=add(head,(4.651*a,-25.419*move,-5*b))
        grin=a
        jaw=16.547*a
        orb=add(orb,(-5.677*b,0,-13.981*b))
    elif key=='guard':
        a=gate(t,.017,.278,.577,.941)
        x=peak(t,.256,.396,.658)
        hand[0]=lerp(hand[0],(-8.174,32.815,18.783),a)
        twist=(11.883*a,21.169*a,5.12-47.4*a+11.716*x)
        hand[1]=add(hand[1],(.891*a,-7.52*a,-6.811*a))
        waist=add(waist,(1.97*a,-3.886*a,-1.63*a))
        chest=(16.88*a-8.74*x,15.92*a,-6.561*a)
        head=add(head,(-8.681*a,-15.218*a,7.673*a))
        blink=.89*x
        jaw=-3.174*a
        orb=(-19.261*x,0,-8.721*a)
    elif key=='hurt':
        a=peak(t,.008,.221,.627)
        b=peak(t,.234,.58,.995)
        waist=add(waist,(2.115*a,-2.307*a,-1.511*a))
        chest=(-18.21*a+6.288*b,-15.4*a,-14*a)
        head=add(head,(-8.781*a+9.421*b,9.694*a,6.813*a))
        hand[0]=add(hand[0],(-1.83*a,4.991*a,3.8*a))
        hand[1]=add(hand[1],(1.912*a,-7.361*a,-4.778*a))
        twist=(-.626*a,0,5.12+7.147*a)
        blink=gate(t,.011,.133,.331,.564)
        jaw=17.81*a
        sway=-11.149*a
        orb=(-23.31*a+16.12*b,0,-9.311*a+12.481*b)
    elif key=='fall':
        first=peak(t,.043,.194,.446)
        collapse=smooth(t,.169,.694)
        bounce=peak(t,.684,.77,.931)
        blink=smooth(t,.109,.31)
        chest=(8.328*first-7.443*collapse,4.125*collapse,-3.118*collapse)
        head=add(head,(9.29*first+6.16*collapse,15*collapse,3.616*collapse))
        hand[0]=add(hand[0],(-2.543*collapse,-6*first-5.31*collapse,2.211*collapse))
        hand[1]=add(hand[1],(1.184*collapse,-11.214*collapse-8.105*first,-1.728*collapse))
        twist=(-6.327*collapse,0,5.12-20.942*collapse)
        orb=(-18.676*first,0,7.632*collapse)
        scale=max(.0001,1-smooth(t,.148,.387))
        jaw=13.35*first
        setpart('root',(0,0,-3.724*collapse),(-82.48*collapse+3.17*bounce,0,0))
    # Secondary action: brows, apron, hair and independent candy charms.
    setpart('jaw',rot=(jaw,0,0))
    for j,k in enumerate(('r','l')):
        s=j*2-1
        setpart('eye_'+k,scale=(1,max(.047,(1-.941*blink)*(1-squint*(.27 if j else .682))),1))
        setpart('brow_'+k,add(f['brow_'+k][:3],(0,-.331*blink+.298*grin-.145*squint,0)),(0,0,-s*(10*grin+7*blink-7*squint)))
        setpart('temple_'+k,rot=(side*2.314+sway*.49,5.72*side,1.119*beat+s*2.76*move))
        for m in range(4):
            setpart('panel_'+k+str(m),rot=(-2.141*step*s*(1-m*.295),s*step*.641,0))
    for j in range(9):
        name='lock_'+str(j)
        setpart(name,rot=add(f[name][3:6],(-.67*sway+2.829*beat,1.679*side+5.25*trail,-.56*sway+2*beat)))
    setpart('hat',rot=(1.046*side+sway*.298,1.418*beat,1.395*side))
    setpart('curl',rot=(3.631*beat,3.51*side,-3.35*side-.473*sway))
    setpart('apron',rot=(-1.891*abs(step),1.248*step+1.396*trail,1.167*side))
    for i,k in enumerate(['near','far']):
        setpart('charm_'+k,rot=(-3.6*abs(beat)-2.313*abs(step),0,3.478*side+2.91*i*beat+6*trail))
    # The hooked end is kept ahead of the brim. The ferrule clears the pleats.
    twist=add(twist,(-4.153,0,0))
    # Track each inside seam under the bell.
    for i in (0,1):
        shoulder=point((*waist,0,sidestep,tilt,1,1,1),point((0,0,0,*chest,1,1,1),((2*i-1)*5.028,7.828,0)))
        ell=lerp(shoulder,hand[i],.518)
        bias=(.257,-1.592,-.772) if not i else (.464,-2.76,.259)
        elbow[i]=add(ell,bias)
    # IK and anchors
    setpart('waist',waist,(0,sidestep,tilt))
    setpart('chest',rot=chest)
    setpart('head',rot=head)
    for i,(s,k) in enumerate([(-1,'r'),(1,'l')]):
        shoulder=point(f['waist'],point(f['chest'],(s*5.028,7.828,0)))
        hip=point(f['waist'],(s*3.771,-1.167,-.391))
        knee=lerp(hip,feet[i],.498)
        knee=add(knee,(s*1.074,.943,1.059))
        f['thigh_'+k]=aim(hip,knee,12)
        f['shin_'+k]=aim(knee,add(feet[i],(0,3.616,0)),12)
        setpart('boot_'+k,feet[i],(0,footang[i],0))
        f['upper_'+k]=aim(shoulder,elbow[i],8.27)
        f['lower_'+k]=aim(elbow[i],hand[i],11.723)
        if i and f['lower_l'][5]<0:
            q=f['lower_l']
            f['lower_l']=(*q[:5],q[5]+360,*q[6:])
        setpart('glove_'+k,hand[i],twist if not i else (0,-11,-13+raising))
    setpart('cane',hand[0],twist)
    attachment=point(f['glove_l'],(1.027,-.75,1.257))
    if key=='throw' and t>=RELEASE:
        attachment,orb=ballistic(t)
        if t>=IMPACT:
            scale=.0001
            r=smooth(t,IMPACT,1)
            attachment=lerp(attachment,point(f['glove_l'],HOLD),r)
            orb=mul(orb,1-r)
    setpart('ball',attachment,orb,scale)
    setpart('fuse',scale=1+.205*sin(8*cycle))

    for i in range(7):
        a=360*i/7+14.162*beat
        setpart('flash_'+str(i),turn(axis((0,0,a)),(0,1.648+.404*sin(i+cycle*5),0)),(0,0,a),1+.356*sin(cycle*6+i))
    for i in range(23):
        a=tau*i/23
        pos=(0,28,0);size=.001
        if key=='throw':
            life=(t-IMPACT+.004)/.189
            v=clamp(life)
            # A brief shower of coloured glass, then the embers cool.
            r=v*(6.841+6.949*(i%4)/3)
            pos=(20.16+r*sin(a),3.12+v*(11.31+4.885*(i%5))-v*v*11.372,32.31+r*cos(a))
            size=max(.0001,2.13*gate(v,0,.147,.242,1))
        if key=='knock':
            v=clamp((t-.472)/.452)
            r=v*(6+1.749*(i%5))
            pos=(-16.451+r*cos(a),.489+v*(10.812+1.644*(i%4))-v*v*10.943,13.924+r*sin(a))
            size=max(.0001,1.68*gate(v,0,.097,.424,1))
        if key=='spell':
            v=clamp((t-.197-i*.0071)/.588)
            source=point(f['cane'],(-2.836,9.59,0))
            r=1.419+6.65*v
            pos=add(source,(sin(a+v*5)*r,cos(a+v*5)*r,18.86*v))
            size=max(.0001,1.716*gate(v,0,.172,.577,1))
        if key=='fall':
            v=clamp((t-.376)/.48)
            pos=(15.225+v*10.521*sin(a),30.571+v*(i%4)*2.1-20.375*v*v,9.064+v*8.116*cos(a))
            size=max(.0001,1.968*gate(v,0,.146,.551,1))
        if size<=.001 and t in (0,1):pos=(0,28,0);size=.001
        setpart('spark_'+str(i),pos,(sin(a)*21,19,360*i/23-180+15*beat),size)
    if key=='fall' and t>0:
        matrices={}
        low=0.
        for b in model.bones:
            q=f[b.key]
            M=np.eye(4);M[:3,:3]=np.array(axis(q[3:6]))*q[6:9];M[:3,3]=q[:3]
            if b.parent:M=matrices[b.parent.key]@M
            matrices[b.key]=M
            if b.faces and not b.key.startswith('spark_'):
                if not hasattr(b,'floor_points'):
                    b.floor_points=np.unique([(*p,1.) for face in b.faces for p in face.ps],axis=0).T
                low=min(low,(M[1]@b.floor_points).min())
        f['root']=(0,-low,*f['root'][2:])
    return {k:[round(float(x),6) for x in q] for k,q in f.items()}
def clips(rig):
    takes={}
    for k,n in LENGTHS.items():
        frames=[pose(rig,k,i/n) for i in range(n+1)]
        takes[k]=dict(fps=FPS,loop=k in LOOPS,frames=frames)
    return takes
