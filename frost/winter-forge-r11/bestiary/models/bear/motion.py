"""Foot-target animation for the Long Night bestiary. Rotations use Rz Ry Rx."""
from sculpt import *
FPS=30
LENGTHS={'idle':108,'scent':87,'warn':60,'walk':54,'run':30,'bite':36,'swipe':60,'rear':102,'smash':72,'hurt':27,'fall':87}
LOOPS={'idle','walk','run'}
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
def clamp(t):
    return min(1.,max(0.,t))
def parabola(t,a,b):
    v=clamp((t-a)/(b-a));return 4*v*(1-v)
def spring(t,start,end,n):
    u=clamp((t-start)/(end-start));return sin(tau*n*u)*(1-u)**1.85
def bend(a,b,pole,u,v):
    # Cosine rule in the limb's current plane. Stretch both links evenly at full reach.
    span=sub(b,a)
    d=max(1e-4,length(span));w=unit(span)
    out=unit(sub(pole,mul(w,dot(w,pole))))
    e=d+.104-u-v
    scale=1+(e+sqrt(e*e+3.46))*.5/(u+v)
    along=(d*d+(u*u-v*v)*scale**2)/(2*d)
    return add(a,add(mul(w,along),mul(out,sqrt(max(.01,(scale*u)**2-along**2)))))

def foot0(s,f):
    return (s*13.065,ANKLE,16.282-s*.469) if f>0 else (s*12.164,ANKLE,-21.184+s*7.44)
def gait(n,t,s,f):
    # Lateral sequence at a walk. At speed the rear feet drive together,
    # just before the front reach. The stance segment has constant velocity.
    run=n=='run'
    step=42.2 if run else 24.7
    stride=.452 if run else .679
    lead=(.08 if s<0 else -.08) if run else (0 if s<0 else .5)
    phase=(t+lead+((.422 if run else .206) if f<0 else 0))%1
    w=clamp((phase-stride)/(1-stride))
    ht=sin(pi*w)**1.45
    return (s*ht*1.41, ht*(8.1 if run else 5.19),
            (stride*.5-phase+ease(w))*step),ht*(34 if run else 24)*sin(w*tau)
def frame(rig,n,t):
    p={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def pose(key,o=None,r=None,size=None):
        if o is not None:p[key][:3]=o
        if r is not None:p[key][3:6]=r
        if size is not None:p[key][6:9]=size
    a=tau*t;wave=sin(a);soft=sin(pi*t)**2
    k=lambda *points:curve(t,*points)
    ramp=lambda a,b:ease((t-a)/(b-a))
    pulse=lambda a,b,c,d:ramp(a,b)-ramp(c,d)
    x=y=z=rx=ry=rz=0
    hx=hy=hz=0
    pitch=15.11;yaw=-11.6;roll=0
    blink=glare=flick=lift=drop=tuck=stand=impact=settle=0
    arc=smack=windup=slam=ready=snap=recoil=roar=rollover=drive=0
    jaw=3.142
    if n=='idle':
        y=.471*sin(2*a)
        hy=.213*sin(2*a)
        pitch+=1.17*sin(2*a);yaw+=2.38*wave
        jaw+=1.251*sin(2*a)
        blink=pulse(.662,.694,.703,.741)
        flick=23.117*spring(t,.28,.53,1.411)
    elif n=='scent':
        down=k((0,0),(.227,.415),(.396,1),(.669,.928),(.887,.317),(1,0))
        puff=sin(a*6)*down
        y=-3.812*down;rx=4.26*down;z=1.36*down;ry=-3.731*wave
        hx=-2.744*wave;hy=-6.93*down+.711*puff;hz=2.49*down
        pitch+=26.52*down+2.35*puff-11.4*parabola(t,.77,.989)
        yaw-=16.814*wave;roll+=4.24*wave
        flick=-29.11*parabola(t,.69,.851)
        jaw-=2.74*down;blink=pulse(.24,.278,.289,.332)
    elif n=='warn':
        ready=pulse(.032,.32,.72,.984)
        roar=k((0,0),(.237,.164),(.322,.82),(.465,1),(.616,.84),(.73,.961),(.891,.039),(1,0))
        shudder=roar*sin(8*a)
        y=-1.613*ready+.231*shudder;z=3.76*ready;hy=2.38*roar-2.364*ready
        yaw+=10.37*wave;pitch+=9.381*ready-19.831*roar+1.062*shudder
        roll+=6.926*ready-12.431*roar
        glare=ready;hz=1.41*roar;jaw+=29.63*roar+2.221*shudder
    elif n in ('walk','run'):
        run=n=='run'
        y=(-1.941+2.268*sin(a-.91))if run else(-1.169-.784*cos(2*a-.22))
        x=(.882 if run else 1.753)*sin(a+.29)
        ry=wave*(2.611 if run else 4.12);rz=3.441*sin(a+1.247)
        rx=5.918*sin(a-.614)if run else 1.58*cos(2*a-.347)
        hy=-1.737-.772*sin(a if run else 2*a)
        pitch+=3.817-1.865*cos(2*a);yaw+=7.161-ry*.63;roll-=rz*.612
        glare=.89 if run else .44;jaw+=(9.738+2.21*wave if run else 1.581+sin(2*a))
    elif n=='bite':
        windup=pulse(0,.224,.251,.46)
        snap=pulse(.246,.463,.607,.967)
        ready=pulse(.064,.357,.414,.55)
        recoil=spring(t,.52,.814,1.07)
        x=-1.45*snap;z=6.411*snap-2.517*windup;y=-3.411*snap
        rx=3.645*snap;ry=6.415*windup-5.727*snap
        hz=3.64*snap;hy=1.397*windup-2.487*snap
        jaw+=26.511*ready-2.764*snap;pitch-=11.255*ready-7.63*snap-4.18*recoil
        roll-=7.278*snap+3.41*recoil;yaw+=8.177*ready;glare=soft
    elif n=='swipe':
        # The chained forepaw counter-sweeps to balance the weight on the right.
        windup=pulse(.021,.291,.355,.546)
        arc=k((0,0),(.105,0),(.296,.48),(.397,.918),(.46,1),(.494,.939),(.58,.14),(.626,0))
        drive=k((0,0),(.164,.16),(.32,.566),(.46,1),(.576,.931),(.681,.537),(.845,0))
        smack=pulse(.478,.593,.623,.872)
        ready=pulse(0,.329,.571,.968)
        x=-3.461*ready;z=2.76*drive-1.45*windup;y=.377*windup-3.741*smack
        ry=3.06*windup-6.82*smack;rx=-1.18*windup+3.54*smack;rz=4.13*windup-2.063*smack
        hy=1.022*windup-1.371*smack;hx=.891*ready
        jaw+=20.673*ready;pitch+=1.787*ready+3.63*smack;glare=ready
        yaw+=1.17*ready-11.1*smack
        roll+=1.746*windup-6.712*smack
        impact=parabola(t,.568,.815)
    elif n in ('rear','smash'):
        full=n=='rear'
        windup=pulse(.023,.132,.149,.301)
        stand=pulse(.122,.443,.698,.894)if full else pulse(.119,.412,.45,.647)
        lift=pulse(.136,.456,.704,.899)if full else pulse(.125,.411,.527,.656)
        tuck=pulse(.148,.334,.764,.892)if full else pulse(.119,.34,.54,.659)
        slam=pulse(.786,.904,.912,1)if full else pulse(.534,.676,.686,.951)
        impact=parabola(t,.88,.987)if full else parabola(t,.637,.911)
        roar=pulse(.32,.479,.652,.852)if full else pulse(.223,.456,.572,.71)
        shudder=roar*sin(8*a)
        ready=pulse(.083,.32,.756,.999)
        y=-3.056*windup-4.625*slam;z=-1.822*windup+3.411*slam-1.618*stand
        hy=-1.51*windup+3.694*stand-1.972*slam
        pitch+=10.616*windup-19.51*roar+11.362*slam+1.511*shudder
        yaw+=9.45*stand+9.54*roar*wave
        roll+=6.832*roar*wave
        jaw+=28.652*roar+2.185*shudder+9.726*slam;glare=ready
        rx=2.431*windup+4.332*slam
    elif n=='hurt':
        recoil=parabola(t,0,.588)
        recover=spring(t,.284,.977,1.21)
        x=2.28*recoil;z=-3.37*recoil;y=-1.461*soft
        rx=-4.61*recoil+3.549*recover;ry=7.64*recoil;rz=-5.66*recoil+2.132*recover
        yaw+=14.691*recoil;pitch-=11.64*recoil+8.45*recover;roll-=11.82*recoil
        jaw+=11.347*recoil;blink=pulse(.016,.143,.33,.609)
    elif n=='fall':
        fold=ramp(.133,.542)
        drop=ramp(.336,.699)
        settle=ramp(.592,.829)
        blink=ramp(.331,.646)
        bump=spring(t,.677,.923,1.184)
        z=-1.741*fold+4.674*drop;x=-2.912*fold
        y=-11.441*fold-3.136*drop+.381*bump
        rx=7.64*fold-8.997*drop;rz=2.418*fold-4.32*drop
        pitch-=13.761*parabola(t,.018,.387)+12.6*settle
        yaw-=15.869*drop;roll-=9.427*drop
        hy=-7.971*drop-1.37*settle+1.247*bump
        hz=3.413*fold;hx=-1.431*drop
        jaw+=11.17*parabola(t,.11,.61)-2.878*drop
        impact=parabola(t,.61,.848)
    inclination=(-62.13 if n=='rear' else -34.742)*stand
    basis=axis((rx+inclination,ry,rz))
    pivot=(x,29.418+y+1.77*stand+(3.367*drop if n=='fall' else 0),-17+z)
    def back(local):return add(pivot,turn(basis,local))
    chest=back((0,2.573,25))
    pose('chest',chest,(rx+inclination,ry,rz))
    hip=add(pivot,(0,-1.23*y*.34-4.795*drop,0))
    pose('rump',hip,(inclination*.64+rx*.39,-ry*.541,-rz*.421))
    pose('tail',r=(7.773*wave-21.38*drop,12.41*wave,3.257*sin(2*a)))
    head=add(back((0,5.721,45.317)),(hx,hy,hz))
    ruff=add(back((0,6.53,35.76)),(hx*.366,hy*.421,hz*.511))
    pose('ruff',ruff,(rx+inclination*.735-hy*1.078,ry+yaw*.22,rz+roll*.21))
    orient=(pitch+rx,yaw+ry,roll+rz)
    pose('head',head,orient)
    pose('jaw',r=(jaw,0,0))
    for s,kid in SIDES:
        pose('brow_'+kid,r=(glare*1.6,-s*4.391*glare,s*glare*3.391))
        pose('ear_'+kid,r=(4.328+glare*14.64+flick*(1 if s<0 else -.384)+drop*22.407,s*(14.058+glare*8.373+flick*.537),-s*(11.43+glare*3.9+blink*8.116)))
        pose('eye_'+kid,size=(1,1-.994*blink,.999-.633*blink))
    for s,f,key in LIMBS:
        front=f==1
        # The shoulder leads the stride, the thigh trails it. The elevated
        # wrist is a world-space target, just as a planted paw is.
        phase=a+(.3 if s>0 else -.3)
        if front:
            socket=back((s*11.826,7.881,30.246))
            U,V,pole=UPPER,FOREARM,(s*.133,0,-1)
        else:
            socket=add(hip,(s*10.191,1.641,-1.671))
            U,V,pole=LEG,CALF,(s*.077,0,1)
        if n=='fall':
            socket=add(socket,(s*fold*1.728,0,0))
            pole=(s*((.133 if front else .077)+fold*.36),.129*fold,-f)
        loc=foot0(s,f)
        rot=(0,s*(6.61 if front else 9.91),0)
        if n in LOOPS-{'idle'}:
            delta,heel=gait(n,t,s,f)
            loc=add(loc,delta)
            socket=add(socket,(0,0,delta[2]*.331))
            rot=(heel,rot[1],0)
        if n=='swipe' and key=='fl':
            loc=add(loc,(4.96*arc-4.429*smack,16.914*arc+1.431*smack,26.511*drive+5.391*smack))
            rot=(26.771*arc+1.726*smack,rot[1]-7.144*arc-19.716*smack,-12.331*arc)
        if n=='bite' and key=='fr':
            loc=add(loc,(-1.047*snap,3.911*parabola(t,.252,.479)+2.816*parabola(t,.733,.965),6.962*snap))
        if n in ('rear','smash') and front:
            high=n=='rear'
            dx=s*(6.431*tuck+3.46*roar)
            up=lift*(38.13 if high else 29.444)+s*2.166*roar+1.452*roar*wave
            extra=-5.66*stand if high else 8.311*lift+5.73*roar
            loc=add(loc,(dx,up,extra+3.718*slam+1.351*s*tuck))
            rot=((63.412 if high else 31.591)*lift,rot[1]-s*16.32*lift,s*7.133*tuck)
        if n=='hurt' and key=='fl':
            loc=add(loc,(recoil*.813,3.624*recoil,-2.16*recoil))
        if n=='fall':
            loc=add(loc,(s*(3.681 if front else 2.292)*fold,0,f*(13.737 if front else 8.21)*fold))
            rot=(0,rot[1]+s*19.13*drop,0)
        if rot[0] or rot[2] or loc[1]<ANKLE:
            lowest=np.min((rig.pads[key]*(1.084,1.038,1.018))@axis(rot)[1])
            loc=(loc[0],max(loc[1]+.038*ANKLE,-lowest),loc[2])
        else:loc=add(loc,(0,.038*ANKLE,0))
        if n=='swipe' and key=='fl':
            socket=add(socket,(3.769*drive,1.311*arc,2.4*drive))
        pose('paw_'+key,loc,rot,(1.084,1.038,1.018))
        elbow=bend(socket,loc,pole,U,V)
        # The elbow folds outwards in a collapse. Keep the snow-covered
        # lower leg tangent to the snow even when bent to an acute angle.
        if n=='fall':
            for _ in range(12):
                m=np.array(axis(align(elbow,loc)))[1]
                m[1]*=length(sub(loc,elbow))/V
                gap=np.min(rig.shins[key]@m)+elbow[1]
                if gap>=.009:break
                elbow=lerp(elbow,add(loc,(0,V,0)),min(.39,.038-.074*gap))
        for label,first,last,L in [('upper_',socket,elbow,U),('lower_',elbow,loc,V)]:
            pose(label+key,first,align(first,last),(1,length(sub(last,first))/L,1))
    # Breath, snow shed from the withers, and impact snow are also in the GLB.
    muzzle=axis(orient)
    start=add(head,turn(muzzle,(0,-2.653,16.477)))
    vec=turn(muzzle,(0,0,1))
    for j in range(8):
        u=((2 if n in ('idle','scent','rear') else 1)*t+.476-.048*j)%1
        f=clamp(u/.448)
        h=sin(pi*f)**.741
        loc=add(add(start,mul(vec,.311+f*(4.56+roar*4.631))),((j%2-.5)*1.12+f*(1.343*sin(j*9.2)-1.616),f*(2.851+.156*j),f*.11*j))
        scale=max(.001,(1-settle)*h*(.571+f*.761+roar*.441))
        pose('mist_'+str(j),loc,(j*16,j*13,5+j*29),(scale,)*3)
    for j in range(16):
        side=1 if j%2 else -1
        f=j/16
        b=((j*.579)%1)
        u=0
        if n in ('swipe','rear','smash','fall'):
            when={'swipe':.559,'rear':.874,'smash':.635,'fall':.602}[n]
            u=clamp((t-when-f*.032)/min(.274,.958-when))
        center=(side*(8+5*b),0,(26 if n!='fall' else 14)-j%3*3)
        if n=='swipe':center=(12.332,0,34.121)
        if u<=.00001 or u>=.99999:
            u=0;center=ZERO
        drift=(side*(3+b*13)*u,1+(5+21*b)*sin(pi*u)**.894,(sin(f*13.8)*12+3)*u)
        size=max(.001,(1-f*.411)*sin(pi*u)**.63)
        pose('flake_'+str(j),add(center,drift),(j*3+71*u,j*8+23*u,j*15),(size,)*3)
    return {key:[round(float(v),5)for v in tr]for key,tr in p.items()}
def link_anchor(p):
    q=p['lower_fl']
    return np.array(add(q[:3],turn(axis(q[3:6]),tuple(v*w for v,w in zip(q[6:9],HOOK)))))
def chain(fs,loop):
    # Three alternating iron rings, integrated at 150 Hz. Each pendulum is
    # advanced from the moving endpoint of the previous link, including the
    # angular inertia of the paw. Clamp the lower edge when it meets the snow.
    period=len(fs)-1
    anchors=np.array([link_anchor(p) for p in fs])
    for j,L in enumerate(LINKS):
        rot=np.zeros(2);vel=np.zeros(2)
        points=[];angle=[];raw=[]
        offset=(8,9,7)[j]
        for i in range(-2*period if loop else 0,period+1):
            idx=i%period if loop else i
            a=anchors[idx]
            if loop:
                acc=anchors[(idx+1)%period]+anchors[(idx-1)%period]-2*a
                speed=a-anchors[(idx-1)%period]
            else:
                acc=anchors[min(period,i+1)]+anchors[max(0,i-1)]-2*a
                speed=a-anchors[max(0,i-1)]
            torque=np.clip((acc[[2,0]]+.054*speed[[2,0]])*[1,-1],-1.6,1.6)
            for _ in range(5):
                vel+=(-torque*.077-rot*.075-vel*.177)*.2
                rot+=vel*.2
                rot=np.clip(rot,-.94,.94)
            w=1 if loop else ease(i/(period*.079))*ease((period-i)/(period*.156))
            pitch,roll=rot*w+np.array((.084,-.18+.098*j))
            yaw=radians(offset)+w*.257*sin(i/period*tau*2-j*.291)
            if i>=0:raw.append((pitch,roll,yaw))
        # The free end trails along the snow rather than swinging through the pad.
        # Propagate the required deflection into the lead-in and follow-through.
        raw=np.array(raw)
        ground=np.arccos(np.clip((anchors[:,1]-2.588)/L,0,1))
        for i in range(period+1):
            delta=abs(np.arange(period+1)-i)
            if loop:delta=np.minimum(delta,period-delta)
            lim=np.max(ground-.29*delta)
            if lim>-.97:raw[i,0]=max(lim,raw[i,0])
        for i,(pitch,roll,yaw) in enumerate(raw):
            m=np.array(axis((degrees(pitch),0,degrees(roll))))@np.array(axis((0,degrees(yaw),0)))
            ori=np.degrees([atan2(m[2,1],m[2,2]),asin(max(-1,min(1,-m[2,0]))),atan2(m[1,0],m[0,0])])
            points.append(anchors[i]-m[:,1]*L)
            angle.append(ori)
        angles=np.unwrap(np.array(angle),period=360,axis=0)
        for i,(p,at,ang) in enumerate(zip(fs,anchors,angles)):
            p['link_'+str(j)]=[round(float(v),5)for v in [*at,*ang,1,1,1]]
        anchors=np.array(points)
def clips(rig):
    rig.pads={k:np.array([pt for f in rig.by['paw_'+k].faces for pt in f.ps])for s,f,k in LIMBS}
    rig.shins={k:np.array([pt for f in rig.by['lower_'+k].faces for pt in f.ps]) for s,f,k in LIMBS}
    takes={}
    for n,m in LENGTHS.items():
        frames=[frame(rig,n,i/m)for i in range(m+1)]
        chain(frames,n in {'walk','run'})
        if n in LOOPS:frames[-1]=frames[0]
        takes[n]=dict(fps=FPS,loop=n in LOOPS,frames=frames)
    return takes
