"""One continuous feather rig for folding, braking, powered flight and banking."""
from sculpt import *
FPS=30
LENGTHS={'idle':96,'watch':78,'caw':51,'steal':78,'perch':90,'launch':60,
         'flight':24,'glide':90,'land':72,'stash':72,'flee':24,'hurt':27,'fall':72}
LOOPS={'idle','perch','flight','flee'}
BASE=(0,13.403,-2.493)
def clamp(t):return max(0,min(1,t))
def ease(t):
    x=clamp(t)
    return x*x*(3-2*x)
def curve(t,*keys):
    for (a,v),(b,w) in zip(keys,keys[1:]):
        if t<=b:return v+(w-v)*ease((t-a)/(b-a))
    return keys[-1][1]
def spring(t,u,v,osc=1):
    f=clamp((t-u)/(v-u))
    return sin(tau*osc*f)*(1-f)**1.691
def euler(X,Y,Z):
    return degrees(atan2(Y[2],Z[2])),degrees(asin(max(-1,min(1,-X[2])))),degrees(atan2(X[1],X[0]))
def vane(pose,key,root,tip,N,L,scale=1):
    X=unit(sub(tip,root))
    Y=unit(cross(N,X)); Z=unit(cross(X,Y))
    if key.startswith('tail_'):
        pose(key,root,euler(mul(Y,-1),Z,mul(X,-1)),(scale,1,length(sub(tip,root))/L))
    else:pose(key,root,euler(X,Y,Z),(length(sub(tip,root))/L,scale,1))
def link(pose,key,root,tip,L):
    X,Y,Z=unit(sub(tip,root));d=max(1e-8,1-Y)
    pose(key,root,(degrees(atan2(-Z,1-Z*Z/d)),degrees(asin(max(-1,min(1,X*Z/d)))),degrees(atan2(X,1-X*X/d))),(1,length(sub(tip,root))/L,1))
def wing(pose,s,k,shoulder,open_,level,sweep,flex,bank,swish):
    # Three sets of tracking landmarks. The hand slides back alongside the
    # humerus to close, and fans out first when braking. The secondaries are
    # carried by the arm, while the primary tips lag the wrist on the upstroke.
    folded=((4.267,16.412,1.161),(6.126,12.83,-5.911),(6.663,16.58,.714),(6.99,13.43,-7.111))
    landing=((4.267,16.412,1.161),(9.061,21.69,-.324),(10.69,29.571,1.031),(18.731,34.586,.361))
    spread=((4.267,16.412,1.161),(11.619,16.668,-2.631),(17.428,17.713,2.273),(26.733,17.573,2.66))
    a=folded[0]
    def delta(v):
        x,y,z=sub(v,a)
        return s*x,y,z
    def fan(v):
        x,y,z=delta(v)
        if s>0:
            z+=.264*x;y-=.14*x+.59
        else:
            z+=.18*x;y+=.026*x
        return (x,y,z)
    def cruise(v,delay):
        x,y,z=delta(v)
        return turn(axis((0,0,s*(sweep+flex*delay))),(x,y,z+1.84*delay*swish))
    def path(u,v,w,d=0):
        C=delta(u);B=fan(v);D=cruise(w,d)
        pos=lerp(C,lerp(B,D,level),open_)
        return add(shoulder,turn(axis((0,0,bank)),pos))
    bones=[path(u,v,w,d)for u,v,w,d in zip(folded,landing,spread,(0,.07,.29,.492))]
    # A quill has a thin convex front and back. Keep the two faces coherent
    # throughout the half-roll from a vertical fan into a lifting surface.
    def normal(d):
        folded_normal=unit((s, .037,.096))
        landing_normal=unit((-.175,-.051,1))
        airborne_normal=turn(axis((0,0,s*(sweep+flex*d))),(0,-1,.123+swish*.16))
        return unit(turn(axis((0,0,bank)),lerp(folded_normal,lerp(landing_normal,airborne_normal,level),open_)))
    for i,L in enumerate(SPINE):
        N=normal(.2*i)
        adjust=mul(N,2.127)
        vane(pose,'spar_'+k+str(i),add(bones[i],adjust),add(bones[i+1],adjust),N,L)
    primaries=[(24.639,41.38,-1.241),(29.083,36.03,-.33),(30.384,29.83,.611),(29.128,23.221,.742),
          (26.987,17.425,.677),(23.105,13.026,.156),(18.787,10.223,-.633),(14.243,9.43,-1.321),(10.314,9.31,-2.47)]
    cruise_tips=[(39.723,16.171,3.271),(39.176,15.891,-.849),(37.538,15.733,-4.961),
          (34.861,15.71,-8.712),(30.881,15.795,-11.754),(26.89,15.721,-13.471),
          (22.152,15.93,-14.358),(16.885,15.858,-14.515),(11.716,15.434,-13.562)]
    fade=open_*(1-level)
    for i,L in enumerate(PINION):
        f=i/8
        w=1-f
        # The folded tips are shingled along the bird's flank.
        end=(4.728+2.663*f,6.634-1.159*f,-21.163+11.791*f)
        origin1=(6.546-.173*i,15.321-1.016*f,.668-3.341*f)
        origin2=(13.779-6.963*f,31.514-12.147*f,.738-.134*i)
        origin3=(22.431-13.59*f,17.341-.239*i,2.483-4.021*f)
        A=path(origin1,origin2,origin3,.28*w)
        plume=primaries[i] if s<0 else ((33.44,37.811,-1.463),(33.117,30.46,-.322),
            (30.884,24.836,.64),(27.91,20.15,.441),(24.421,16.484,-.526),(20.013,14.61,-1.031),
            (16.124,13.091,-1.918),(12.641,12.191,-3.182),(8.947,11.67,-4.485))[i]
        tip=path(end,plume,cruise_tips[i],.744+.256*w)
        F=normal(.58+.093*w)
        A=add(A,mul(F,.453-i*.102))
        tip=add(tip,mul(F,.534-i*.197))
        # Give the closing fan clearance over the back during its inward sweep.
        tip=add(tip,(s*4.233*sin(pi*open_),0,-1.621*sin(pi*open_)))
        vane(pose,'flight_'+k+str(i),A,tip,F,L,.91+.139*open_)
        # Secondary tier is offset towards the eye on both faces.
        offset=add(mul(F,.898),mul(unit(sub(tip,A)),-.563))
        P=add(A,offset);Q=add(lerp(A,tip,.562-.073*(i%2)),offset)
        vane(pose,'cover_'+k+str(i),P,Q,F,L*.579,.967+.152*open_)
    # Short root feathers fill the elbow fold.
    for i in range(3):
        start=add(bones[0],mul(normal(0),.311))
        end=path((7.899,11.632-1.48*i,-4.225),(10.42+i*.681,12.445+3.379*i,1.126),
                 (10.377+1.47*i,16.321,-6.8+1.471*i),.117)
        vane(pose,'scap_'+k+str(i),start,end,normal(0),8.872)
    for i in range(4):
        t=i/3
        N=normal(.167)
        u=lerp(bones[2],bones[0],.06+.626*t)
        v=path((7.619,14.367-4.726*t,-5.326),(16.156-4.087*t,28.733-10.115*t,.961),
               (16.488-7.936*t,16.297,-6.315),.33)
        vane(pose,'alula_'+k+str(i),add(u,mul(N,1.281)),add(v,mul(N,1.772)),N,6.531)
def tail(pose,at,flare,air,tip,bank,drift):
    for j,L in enumerate(TAIL):
        i=j-3
        ang=radians(i*(3.624+6.334*flare)-.977*flare)
        bias=-.114*i*i
        slope=radians((27.7+7.911*flare)*(1-air)-1.736*i*flare+tip)
        pivot=add(at,(1.047*i,.134*abs(i),-.32*abs(i)))
        axis0=(sin(ang),-cos(ang)*sin(slope),-cos(ang)*cos(slope))
        M=axis((0,drift+16.47*flare*(1-air),bank-12.31*flare*(1-air)))
        v=turn(M,axis0)
        N=turn(M,(0,cos(slope),-sin(slope)))
        # On approach the bird banks the fan to bleed speed asymmetrically.
        brake=ease((flare-.417)/.553)*(1-air)
        target=((-15.691,5.616,-20.93),(-15.642,.816,-23.52),(-13.511,-3.911,-25.712),
                (-7.04,-6.326,-27.412),(-1.793,-5.239,-26.778),(2.642,-3.714,-25.431),(6.742,-1.554,-23.8))[j]
        end=add(at,sub(target,(0,7.264,-9.367)))
        tippos=lerp(add(pivot,mul(v,L)),end,brake)
        N=unit(lerp(N,(.747,.449+.129*j,-.891),brake))
        vane(pose,'tail_'+str(j),pivot,tippos,N,L,1.139+.076*flare)

HOOK=(0.,1.227,5.176)
THIGH=6.01
def frame(rig,n,t):
    p={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def pose(key,o=None,r=None,size=None):
        if o is not None:p[key][:3]=o
        if r is not None:p[key][3:6]=r
        if size is not None:p[key][6:9]=size
    a=tau*t;wave=sin(a);soft=sin(pi*t)**2
    ramp=lambda a,b:ease((t-a)/(b-a))
    pulse=lambda a,b,c,d:ramp(a,b)-ramp(c,d)
    k=lambda *points:curve(t,*points)
    x=y=z=rx=ry=rz=0
    hx=hy=hz=0
    pitch=8.413;yaw=17.611;roll=-3.471
    open_=air=power=sweep=flex=swish=spread=bank=0
    foot=lift=drop=tuck=flare=glance=frown=0
    blink=fluff=tailtip=sway=snatch=hang=drag=0
    loop=n in ('flight','flee')
    has=n in ('launch','flight','land','glide','perch','hurt','fall')
    jaw=4.542 if has else .541
    loose=n=='flee'
    thread=0
    carrying=1 if has else 0
    if n in ('idle','perch'):
        y=.218*sin(2*a)
        hy=.128*sin(2*a);pitch-=1.074*sin(2*a);yaw+=4.111*wave
        blink=pulse(.57,.608,.616,.656)
        tailtip=2.476*wave+5.23*spring(t,.683,.916,1.26)
        fluff=.174*sin(2*a);thread=12.437*sin(2*a)
        hang=4.451*wave
    elif n=='watch':
        glance=k((0,0),(.137,-.22),(.292,-.848),(.46,-.817),(.556,.925),(.713,1),(.871,.143),(1,0))
        blink=pulse(.422,.459,.465,.511)
        hx=1.214*glance;hy=.661*soft-.673*glance;hz=1.141*soft
        yaw+=36.618*glance;roll-=21.659*glance;pitch+=6.815*glance
        x=.484*glance;ry=6.421*glance;rz=-2.844*glance
        tailtip=-7.293*soft;sway=7.014*glance
        fluff=.517*soft;thread=19.214*wave
    elif n=='caw':
        calls=pulse(.079,.189,.254,.374)+pulse(.414,.509,.684,.841)
        nod=pulse(.022,.174,.259,.388)+pulse(.366,.496,.687,.943)
        pitch-=24.237*nod;hy=1.18*nod;hz=.714*nod
        y=.543*nod;rx=-4.231*nod
        jaw+=23.814*calls+2.251*sin(a*7)*calls
        tailtip=6.731*nod;fluff=.92*nod
        frown=.41*nod;blink=pulse(.624,.663,.692,.748)
    elif n in ('steal','stash'):
        stash=n=='stash'
        q=1-t if stash else t
        snatch=curve(q,(0,0),(.123,.078),(.382,.904),(.443,1),(.531,1),(.784,.017),(.892,-.018),(1,0))
        carrying=1 if q>=.479 else 0
        y=-3.421*snatch;z=1.146*snatch;rx=18.647*snatch
        ry=-3.4*snatch;rz=1.758*snatch
        pitch+=90.84*snatch;yaw*=1-snatch;roll*=1-snatch
        open_=.212*snatch;tailtip=-21.814*snatch
        blink=pulse(.361,.393,.427,.474)
        jaw=curve(q,(0,.541),(.267,.541),(.376,13.43),(.442,9.12),(.484,4.542),(1,4.542))
        hang=(21.13 if not stash else -7.623)*spring(q,.541,.993,1.618)
        drag=-13.654*spring(q,.537,.973,1.274)
        thread=7.31*wave
    elif n in ('launch','land','flight','glide','flee'):
        # Lift originates at the feet. A separate wrist phase leads the tips.
        crook=impact=brake=0
        phase=0
        if n=='launch':
            crook=pulse(.004,.164,.203,.326)
            open_=ramp(.099,.391)
            power=ramp(.275,.559)
            lift=ramp(.226,.937)
            foot=ramp(.183,.298)
            tuck=ramp(.249,.592)
            air=ramp(.307,.788)
            phase=2.78*(t-1)
            y=-3.23*crook
            rx=10.63*crook-8.172*parabola(t,.281,.559)
            z=.868*crook
            hang=15.67*spring(t,.23,.945,1.874)
            thread=-33.441*parabola(t,.225,.584)
        elif n=='land':
            # The half-open brake at frame 36 matches the portrait silhouette.
            lift=1-ramp(.019,.459);air=1-ramp(.073,.407)
            tuck=1-ramp(.053,.277)
            foot=1-ramp(.326,.451)
            power=1-ramp(.132,.418)
            open_=1-ramp(.509,.926)
            phase=t*3.0
            brake=pulse(.128,.41,.543,.835)
            impact=parabola(t,.511,.677)
            y=-1.876*impact+.683*spring(t,.656,.922,1.101)
            pitch+=1.297*brake+6.986*impact
            hx+=.052*brake
            yaw+=2.796*brake
            tailtip=4.91*impact
            blink=pulse(.553,.591,.6,.639)
            hang=14.791*spring(t,.445,.936,1.723)
            thread=-22.355*spring(t,.416,.929,1.911)
        elif n=='glide':
            power=open_=lift=air=foot=tuck=1
            arc=sin(a)*soft
            bank=31.64*arc
            yaw+=22.47*arc;roll+=bank*.279
            x=-1.481*arc;hy=.449*soft;pitch-=4.21*soft
            tailtip=4.331*wave
            hang=13.347*wave
        else:
            power=open_=lift=air=foot=tuck=1
            phase=t
        beat=tau*phase
        sweep=power*(7.063+34.63*sin(beat))
        flex=power*(-9.371*cos(beat)-4.753*sin(beat))
        swish=power*cos(beat)
        y+=28.561*lift-1.228*sin(beat-.35)*power
        rx+=34.813*air-1.486*sin(beat+.43)*power
        pitch+=1.126*air+.979*sin(beat)*power
        yaw-=9.432*air
        roll+=bank*.131
        rz=bank*.477
        hy+=.561*air+.514*power*sin(beat-.41)
        tailtip+=3.817*sin(beat*1.0)*power
        thread+=power*(32.336+9.71*sin(beat))
        spread=.311*air+.632*brake
        hang+=power*(8.981+2.741*cos(beat))
    elif n=='hurt':
        strike=parabola(t,0,.68)
        recoil=spring(t,.189,.931,1.49)
        y=-1.42*strike;rx=-8.502*strike;rz=8.42*strike
        open_=.32*strike;tilt=9.812*recoil
        pitch-=10.673*strike;yaw+=23.68*strike;roll+=13.941*recoil
        hang=-24.376*spring(t,.061,.975,1.391);drag=14.711*strike
        blink=pulse(0,.141,.27,.546)
        fluff=soft;tailtip=12.487*strike
    elif n=='fall':
        fold=ramp(.078,.697);drop=ramp(.293,.699)
        impact=spring(t,.673,.909,1.279)
        blink=ramp(.146,.292)
        y=-5.891*fold+.62*impact;rx=47.282*fold
        x=-1.811*drop;rz=12.796*drop
        hy=-3.493*drop;hz=.238*drop
        pitch+=32.421*fold;roll-=39.91*drop;yaw+=18.427*drop
        open_=.296*pulse(.108,.256,.409,.762)+.127*drop
        jaw+=13.614*pulse(.208,.319,.481,.675)
        tailtip=-5.411*drop
        thread=18.421*spring(t,.219,.942,1.663)
    loc=add(BASE,(x,y,z))
    chest=axis((rx,ry,rz))
    def base(u):return add(loc,turn(chest,u))
    pose('chest',loc,(rx,ry,rz))
    at=add(base((0,10.334,10.402)),(hx,hy,hz))
    face=(pitch,yaw,roll)
    if n in ('steal','stash'):
        # At the grasp, the inner edge of the hooked bill exactly meets the ring.
        at=lerp(at,sub(HOOK,turn(axis(face),BITE)),snatch)
    pose('head',at,face)
    collar=lerp(base((0,2.205,1.116)),at,.541)
    pose('ruff',collar,(rx*.494+pitch*.28,ry+yaw*.38,rz+roll*.427),(1+.112*fluff,1+.046*fluff,1+.137*fluff))
    pose('bill',r=(jaw,0,0))
    for s,kid in SIDES:
        pose('eye_'+kid,size=(1-.331*blink,1-.999*blink,1))
        pose('brow_'+kid,r=(3.841*frown,0,-s*4.838*glance))
        wing(pose,s,kid,base((s*4.267,3.528,3.072)),open_,power,sweep,flex,bank,swish)
    tail(pose,base((0,-5.62,-7.456)),.086+.886*open_+.041*flare,air,tailtip,bank*.711,sway)
    for s,kid in SIDES:
        # A reverse ankle and three independent forward toes wrap the cedar.
        centre=(s*3.361,0,0)
        hip=base((s*2.983,-3.064,.639))
        airborne=add(hip,(s*.706,-10.12+6.823*tuck,-9.288*tuck))
        ankle=lerp(centre,airborne,foot)
        legrot=(58.391*tuck+21.74*foot*(1-tuck),s*3.072*foot,0)
        pose('foot_'+kid,ankle,legrot)
        A=add(ankle,turn(axis(legrot),(0,1.162,-.069)))
        sock=knee(hip,A,s)
        link(pose,'thigh_'+kid,hip,sock,THIGH)
        link(pose,'shin_'+kid,sock,A,TALON)
        for i in range(3):
            pose('toe_'+kid+str(i),r=(foot*(11.24*tuck-6.718),(3.211+5.166*foot)*(i-1),0))
            pose('hook_'+kid+str(i),r=(foot*(-38.24+61.843*tuck)+i*.437,0,0))
        pose('heel_'+kid,r=(foot*(32.73-52.914*tuck),0,0))
    pose('thread',r=(thread+1.771,14.517+4.14*wave,-10.067+5.416*wave))
    pose('thread_end',r=(.703*thread+22.67,8.116*wave,-12.331*wave))
    grip=add(at,turn(axis(face),BITE))
    point=grip if carrying else HOOK
    ring_rot=(hang,-24.29+(.652*yaw-11.483)*carrying*(1-snatch)+.242*bank,drag)
    if n=='fall' and t>.281:
        drop_pose=frame(rig,'fall',.281)['ring']
        sec=min(.568,(t-.281)*LENGTHS[n]/FPS)
        point=add(drop_pose[:3],(3.21*sec,1.14*sec-95.6*sec*sec,4.71*sec))
        ring_rot=(126*sec,-24.29+67*sec,133*sec)
    size=.0001 if loose else (max(.0001,1-ramp(.459,.515)) if n=='fall' else 1)
    pose('ring',point,ring_rot,(size,)*3)
    pose('gem',r=(hang*.541,-12.47+wave*4.367*carrying*(1-snatch),drag*.661+hang*.391))
    return {k:[round(float(v),5)for v in tr]for k,tr in p.items()}
def parabola(t,a,b):
    v=clamp((t-a)/(b-a))
    return 4*v*(1-v)
def knee(hip,A,s):
    line=sub(A,hip)
    d=length(line);v=unit(line)
    rear=(s*.132,0,-1)
    n=unit(sub(rear,mul(v,dot(v,rear))))
    reach=max(1,(d+.083)/(THIGH+TALON))
    u=(d*d+(THIGH**2-TALON**2)*reach**2)/(2*d)
    return add(hip,add(mul(v,u),mul(n,sqrt(max(.002,(THIGH*reach)**2-u*u)))))
def clips(rig):
    takes={}
    for n,m in LENGTHS.items():
        frames=[frame(rig,n,i/m)for i in range(m+1)]
        if n in LOOPS:frames[-1]=frames[0]
        takes[n]=dict(fps=FPS,loop=n in LOOPS,frames=frames)
    return takes
