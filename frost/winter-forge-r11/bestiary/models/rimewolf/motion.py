"""Foot-target animation for the Long Night bestiary. Rotations use Rz Ry Rx."""
from sculpt import *
FPS=30
LENGTHS={'idle':108,'scent':87,'stalk':60,'listen':72,'snarl':54,'run':24,'pounce':39,'bite':33,'howl':108,'hurt':27,'fall':69}
LOOPS={'idle','stalk','run'}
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
    return (s*5.139,0,15.251-s*.812) if f>0 else (s*4.751,0,-12.376-s*5.874)
def frame(rig,n,t):
    p={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def pose(key,o=None,r=None,size=None):
        if o is not None:p[key][:3]=o
        if r is not None:p[key][3:6]=r
        if size is not None:p[key][6:9]=size
    a=tau*t;wave=sin(a);soft=sin(pi*t)**2
    k=lambda *points:curve(t,*points)
    x=y=z=rx=ry=rz=0
    pitch=14.85;yaw=22.16;roll=0
    hx=hy=hz=0
    perk=swivel=flick=blink=glare=fluff=0
    jaw=5.96
    tail=twist=curl=whip=0
    recoil=pounce=drop=springback=lift=0
    if n=='idle':
        y=.411*sin(2*a)
        hy=.231*sin(a*2)
        yaw+=1.46*wave
        pitch+=.86*sin(2*a)
        jaw+=1.17*sin(a*2)
        twist=7.1*wave
        flick=19.2*spring(t,.23,.47,1.51)
        blink=k((0,0),(.66,0),(.688,1),(.72,0))
    elif n=='scent':
        # Lower the shoulders first. The nose searches in short, interrupted arcs.
        sniff=k((0,0),(.231,.926),(.429,1),(.591,.798),(.725,1),(.801,.949),(1,0))
        puff=sin(a*6)*sniff
        y=-.827*sniff
        z=.861*sniff
        rx=2.616*sniff;rz=1.927*wave
        hy=-1.349*sniff+.203*puff
        hx=1.254*wave;hz=.26*puff
        yaw+=k((0,0),(.247,7.63),(.381,5.08),(.608,-13.02),(.757,-10.51),(1,0))
        pitch+=3.21*sniff-1.228*puff
        jaw-=4.18*sniff
        twist=5.52*wave;tail=-6.66*soft
        flick=17.42*spring(t,.247,.49,1.08)-23.22*spring(t,.709,.987,1.22)
        roll=3.12*wave
        blink=k((0,0),(.18,0),(.21,.842),(.25,0),(.713,0),(.746,.813),(.773,0))
        lift=parabola(t,.467,.826)
    elif n=='listen':
        rise=k((0,0),(.147,1.047),(.243,.96),(.714,1),(.869,.236),(1,0))
        turnhead=k((0,0),(.124,-.53),(.33,-.707),(.403,-.672),(.557,1),(.766,.954),(1,0))
        y=1.13*rise;z=-1.36*rise;rx=-4.53*rise
        hz=-2.56*rise;hy=3.51*rise
        hx=2.533*turnhead
        yaw+=26.33*turnhead-13*rise
        pitch-=16.1*rise
        roll=-7.122*turnhead
        perk=-12.61*rise;swivel=22.8*turnhead
        flick=28.313*spring(t,0,.329,1.391)-25*spring(t,.421,.769,1.21)
        twist=-9*turnhead;tail=-7.218*rise
        jaw-=4.631*rise
        lift=k((0,0),(.282,.951),(.64,1),(.799,0))
        blink=k((0,0),(.421,0),(.444,.97),(.47,0))
    elif n=='snarl':
        glare=k((0,0),(.136,.31),(.247,.93),(.619,1),(.758,.941),(1,0))
        rattle=sin(8*a)*glare
        x=.4*wave
        y=-.61*glare+.095*rattle;rx=1.832*glare
        z=.84*glare;hz=1.063*glare;hy=1.476*glare
        yaw+=-9.86*glare+1.91*wave;pitch-=11.912*glare+1.015*rattle
        roll=2.3*wave
        perk=37*glare;swivel=13*glare
        flick=7*spring(t,.164,.587,2.1)
        fluff=glare;tail=14.81*soft;whip=6.426*wave
        jaw+=k((0,0),(.124,3.54),(.24,16.26),(.426,11.245),(.581,19.36),(.833,11.46),(1,0))+1.76*rattle
    elif n=='stalk':
        y=.417*sin(2*a-.37)-.448;rx=.973*sin(2*a-.532)
        ry=3.29*wave;rz=2.37*sin(a-.421);x=.718*sin(a-.273)
        hx=-.823*sin(a-.281);hy=.275*cos(2*a+.144)
        yaw-=ry+12.666+2.921*wave
        pitch+=1.181*sin(2*a+.79)
        twist=-5.511*wave;whip=3.872*cos(a);curl=1.478*sin(2*a+.22)
        jaw+=1.592*sin(2*a)
        swivel=6.534*sin(a+.683);flick=12*spring(t,.07,.423,1.19)
    elif n=='run':
        reach=cos(a-.263)
        # One suspended and one gathered phase of a transverse gallop.
        y=1.876*cos(a-.374)+.616*cos(2*a+.336)
        rx=-5.879*sin(a+.49);ry=1.408*sin(a);rz=.916*cos(a)
        yaw-=18+ry;pitch-=6.932+rx*.849
        hy=1.234+.913*sin(a+.41);hz=1.293*reach
        jaw+=6.28-3.119*cos(a)
        perk=29.127+7.61*sin(a);fluff=.25+.206*reach
        tail=12.745-8*sin(a-.864);twist=4.122*sin(a-.532);curl=-7.438*cos(a-.12)
    elif n=='pounce':
        pounce=parabola(t,.188,.669)
        compress=parabola(t,0,.246)+.89*parabola(t,.603,.816)
        retreat=parabola(t,.709,.967)
        y=5.27*pounce-2.332*compress+1.319*retreat
        z=k((0,0),(.168,-2.496),(.61,6.724),(.72,6.128),(.973,0))
        rx=k((0,0),(.112,2.308),(.252,-8.156),(.38,-6.991),(.604,8.919),(.698,2.906),(.819,-4.132),(1,0))
        yaw-=17.317*soft
        pitch-=11.551*soft+3.718*compress+.441*rx;hy=1.216*soft+.583*compress
        hz=.926*pounce
        jaw+=k((0,0),(.121,-2.567),(.317,15.592),(.506,26.197),(.578,-4.293),(.68,-1.741),(.784,6.32),(1,0))
        tail=17.316*pounce-4.531*compress;twist=5.79*wave
        curl=9.14*spring(t,.563,1,1.03)
        perk=31.51*soft;fluff=.913*soft;glare=soft
        flick=16.48*spring(t,.62,.992,1.633)
    elif n=='bite':
        recoil=k((0,0),(.197,-.559),(.489,1),(.623,.671),(.846,-.119),(1,0))
        jaw+=k((0,0),(.172,7.116),(.341,29.442),(.423,27.563),(.493,-4.23),(.664,-4.42),(.838,1.87),(1,0))
        glare=soft;fluff=.755*soft
        hy=1.428*soft;hz=2.473*recoil
        z=3.411*recoil;y=-1.024*recoil;rx=3.147*recoil
        pitch+=k((0,0),(.281,-16.313),(.377,-15.937),(.516,3.041),(.774,-3.194),(1,0))
        yaw-=12.844*soft
        roll=9.46*sin(a)*soft-3.946*recoil
        perk=36.4*soft;twist=12.716*wave;tail=10.63*soft
        flick=19.731*spring(t,.439,.764,1.12)
        blink=k((0,0),(.442,0),(.507,1),(.56,0))
    elif n=='howl':
        # The inhale precedes the upward movement. Throat and lower jaw pulse on exhale.
        gather=parabola(t,0,.199)
        high=k((0,0),(.106,.061),(.324,1.009),(.419,.94),(.611,1),(.756,.921),(.924,.163),(1,0))
        note=sin(6*a)*high
        y=1.718*high-.772*gather;z=-2.141*high
        rx=-8.334*high
        hy=5.337*high-.491*gather+.189*note;hz=-5.597*high
        pitch-=59.743*high+1.206*note
        yaw-=19.673*high;roll=1.824*note
        jaw+=k((0,0),(.123,-4.441),(.211,6.948),(.31,19.272),(.389,12.312),(.684,15.114),(.771,7.741),(.866,-1.97),(1,0))+1.683*note
        perk=21.5*high;swivel=11.511*high
        flick=13.588*spring(t,.792,.991,1.204)
        blink=k((0,0),(.227,0),(.313,1),(.717,.95),(.792,0))
        tail=-9.52*high;twist=7.235*wave;curl=6.938*high
        fluff=.86*high
    elif n=='hurt':
        stagger=parabola(t,0,.53)
        x=1.43*soft;z=-2.741*parabola(t,0,.791)
        y=1.528*stagger-1.026*parabola(t,.431,.748)
        rx=-5.539*spring(t,0,.913,1.17);ry=11.44*stagger;rz=6.158*stagger
        hy=1.327*stagger;hx=1.871*stagger;hz=-1.914*stagger
        pitch-=16.72*spring(t,0,.814,1.32)
        yaw+=11.712*spring(t,0,.89,1.093)
        roll=12.89*spring(t,0,.869,1.72)
        jaw+=12.63*stagger;flick=29.13*spring(t,.057,.917,1.81)
        perk=36.826*stagger;twist=-13.816*wave;tail=-11.324*soft
        blink=k((0,0),(.117,1),(.355,1),(.501,0))
        lift=stagger
    elif n=='fall':
        fold=ease((t-.186)/.399);drop=ease((t-.207)/.442)
        knock=parabola(t,0,.406)
        bounce=spring(t,.577,.871,1.641)
        x=-.823*drop;z=-2.23*knock-.978*drop
        y=-7.554*drop+1.366*knock+.619*bounce
        rx=-5.45*knock+2.355*drop+4.177*parabola(t,.22,.497)
        rz=-4.494*drop-5.786*knock
        hy=2.302*drop+1.882*knock+.431*bounce;hx=1.812*drop;hz=.354*drop
        pitch=14.85-17.246*knock-16.363*drop
        yaw+=19.373*drop-17*knock;roll=6.758*drop
        jaw+=6.221*knock-5.419*drop
        perk=43.629*fold;swivel=19*fold;flick=14.73*spring(t,.452,.91,1.46)
        tail=8.764*knock+7.118*drop;twist=-14.021*drop;curl=8.262*drop
        blink=ease((t-.123)/.296)
    sp=add(SPINE,(x,y,z))
    sr=(rx,ry,rz)
    M=axis(sr)
    base=lambda v:add(sp,turn(M,sub(v,SPINE)))
    pose('spine',sp,sr,(1,1-.219*drop,1))
    hd=add(base(HEAD),(hx,hy,hz))
    ruff=base((0,15.911,10.268))
    diff=sub(hd,ruff)
    length0=length(diff)
    pose('ruff',ruff,(-degrees(asin(diff[1]/length0)),degrees(atan2(diff[0],diff[2])),roll*.361+rz*.417),
         (1+.075*fluff,1+.091*fluff-.14*drop,length0/9.81))
    pose('head',hd,(pitch+rx,yaw+ry,roll+rz),(1.05,1.043,1.035))
    pose('jaw',r=(jaw,0,0))
    for s,kid in SIDES:
        pose('ear_'+kid,r=(8+perk+(flick if s==1 else -.438*flick),s*(7+swivel),-s*(6+.581*perk)+.213*flick))
        pose('brow_'+kid,r=(0,0,s*(6.71*glare+1.713*blink)))
        pose('eye_'+kid,size=(1,max(.02,1-blink),1))
    for i in range(3):
        pose('crest_'+str(i),r=(fluff*(12-i*1.52),0,(-1)**i*5))
    for i,(angle,y0) in enumerate([(-29,0),(-6,0),(21,0),(27,0)]):
        pose('brush_'+str(i),r=(angle+tail/(1+i*3)+curl*i*.355,y0+twist*(1-.087*i)+whip*i*.326,0))
    for s,f,key in PAWS:
        pos=foot0(s,f)
        toe=0;turnout=s*(6.64 if f>0 else 8.53)
        rollfoot=flex=0
        if n in ('stalk','run'):
            gallop=n=='run'
            if gallop:
                phase=(t+(.887 if f>0 else .407)+.071*s)%1
                stance=.327
                stride=45.35
                span=9.713 if f>0 else -11.701
            else:
                phase=(t+(.89 if f>0 else .052)+(.5 if s<0 else 0))%1
                stance=.628
                stride=17.728
                span=10.634 if f>0 else -11.646
            sweep=clamp((phase-stance)/(1-stance))
            # Ground speed is constant during stance. Continue rearwards briefly through toe-off.
            progress=(phase/stance if phase<stance else
                      1-ease(sweep)+(1-stance)/stance*sweep*(1-sweep)*(1-2*sweep))
            stroke=stride*stance*(.5-progress)
            air=sin(pi*sweep)**1.39
            toe=air*((23.361 if gallop else 15.149)*cos(pi*sweep)+5.672)
            flex=air*(2.941 if gallop else 1.061)
            loft=air*((4.748 if f>0 else 4.412) if gallop else 2.339)
            if gallop:loft+=1.373*max(0,cos(a-.171))**2
            pos=(s*((3.813 if gallop else 4.132)+.518*air),loft,span+stroke)
            turnout*=.467
        elif n in ('listen','scent') and f>0 and s==1:
            pos=add(pos,(.219*lift,(4.03 if n=='listen' else 1.58)*lift,-2.116*lift))
            toe=19.536*lift;flex=1.84*lift
        elif n=='pounce':
            land=parabola(t,.736,.961)
            leap=parabola(t,.186 if f==1 else .275,.61 if f==1 else .718)
            reach=k((0,0),(.171,0),(.394,1),(.591,.831),(.739,.695),(.937,0))
            anchor=k((0,0),(.278,0),(.542,1),(.721,1),(.951,0))
            pos=add(pos,(s*(.641*leap),leap*(6.683 if f>0 else 6.102)+1.826*land,
                      (9.787*reach-2.013*land) if f>0 else 5.971*anchor-4.674*leap))
            toe=leap*(-16.615 if f>0 else 28.659)
            flex=leap*(-.882 if f>0 else 1.272)
        elif n=='hurt':
            if s==1:pos=add(pos,(.126*lift,1.58*lift,-2.187*lift))
        elif n=='fall':
            target=(s*5.68,0,15.93+s*.477) if f>0 else (s*5.597,0,-8.891-s*.524)
            pos=lerp(pos,target,drop);turnout+=s*9.373*drop
        R=(toe,turnout,rollfoot)
        pose('paw_'+key,pos,R,(1.062,1.034,1.052))
        ankle=add(pos,turn(axis(R),(0,1.889,-.147)))
        if f==1:
            upper=base((s*3.519,15.186,10.271))
            wrist=add(ankle,(s*(-.267),2.992,-1.372-flex))
            if n in ('stalk','run','scent','listen'):
                # The scapula glides along the ribs. During recovery the carpus
                # leads the paw instead of passing underneath the elbow.
                reach=(pos[2]-10.34)/8.67
                trail=ease(.51-.664*reach)*(1 if n in ('stalk','run') else soft)
                raised=ease(pos[1]/4.11)
                upper=add(upper,(0,1.784*trail+1.883*raised,-2.681*trail+.519*raised))
                wrist=add(ankle,(-.267*s,2.992-1.11*trail-.342*raised,-1.372+3.46*trail+1.206*raised))
            elbow=bend(upper,wrist,(s*.133,0,-1),5.867,8.51)
        else:
            upper=base((s*3.527,17.221,-10.617))
            wrist=add(ankle,(-.241*s,5.784,(-12.871+z-pos[2])*.639-1.352-flex))
            elbow=bend(upper,wrist,(s*.119,0,1),6.712,6.646)
        if drop:
            wrist=lerp(wrist,(s*5.624,2.553,12.982) if f>0 else (s*5.141,2.426,-13.496),drop)
            elbow=lerp(elbow,(s*5.863,2.827,5.896) if f>0 else (s*5.412,3.027,-6.661),drop)
        for label,first,last in [('upper_',upper,elbow),('shin_',elbow,wrist),('wrist_',wrist,ankle)]:
            pose(label+key,first,align(first,last),(1,length(sub(last,first)),1))
    # Breath, snow grains and the hoarfrost wave are actual GLB nodes. Keep the
    # expanding vapour aloft even when the head tilts down towards a footprint.
    muzzle=axis((pitch+rx,yaw+ry,roll+rz))
    start=add(hd,turn(muzzle,(0,-2.723,12.437)))
    direction=unit(turn(muzzle,(0,0,1)))
    power=(1-drop)*(1+fluff*.28)
    cycles=2 if n in ('idle','scent','howl') else 1
    for i in range(6):
        u=(cycles*t+.383-.079*i)%1
        v=clamp(u/.487)
        alpha=(sin(v*pi)**.643)*power
        drift=(1.761+.282*i)*v
        d=add(mul(direction,.797+(3.92+.19*i)*v),
              (.63*sin(i*8.331)*v,drift+.351*cos(i*27)*v,.51*i*v-.283*drift))
        pos=add(start,d)
        size=max(.001,alpha*(.441+.823*v))
        pose('mist_'+str(i),pos,(7*i+8,15*i,21*i),(size,)*3)
    for i in range(9):
        f=i/8
        u=clamp((t-.186-.241*f)/.446)
        alpha=sin(u*pi)*fluff if n in ('howl','snarl','pounce') else 0
        if alpha<.0001:u=0
        pos=base((1.343*sin(7*i)+.85,22.716+u*(4.46+2.113*sin(i*5.711)),10.41-21.81*f-u*3.411))
        size=max(.001,alpha*(.64+.431*cos(i*5.796)))
        pose('drift_'+str(i),pos,(13*i+22*alpha,21*i,15*alpha),(size,)*3)
    return {key:[round(float(v),5)for v in tr]for key,tr in p.items()}
def clips(rig):
    return {n:dict(fps=FPS,loop=n in LOOPS,frames=[frame(rig,n,i/m)for i in range(m+1)])for n,m in LENGTHS.items()}
