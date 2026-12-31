"""Motion score for the figure on the pass. Units are 1/24 of a block."""
from sculpt import *
FPS=30
LENGTHS={'idle':108,'watch':84,'walk':72,'blink':54,'reach':72,'slash':42,
         'summon':96,'hurt':27,'vanish':45,'appear':54,'fall':84}
LOOPS={'idle','watch','walk'}
def ease(u):
    v=max(0,min(1,u));return v*v*(3-2*v)
def curve_at(t,*keys):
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
def knee(a,b,pole):
    delta=sub(b,a)
    d=length(delta);direction=unit(delta)
    hinge=unit(sub(pole,mul(direction,dot(pole,direction))))
    span=THIGH+SHIN
    j=(d*d+(THIGH**2-SHIN**2)*max(1,d/span)**2)/(2*d)
    return add(lerp(a,b,j/d),mul(hinge,sqrt(max(.068,THIGH**2-j*j))))
def frame(rig,n,t):
    p={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def pose(key,o=None,r=None,size=None):
        if o is not None:p[key][:3]=o
        if r is not None:p[key][3:6]=r
        if size is not None:p[key][6:9]=size
    a=tau*t;wave=sin(a);soft=sin(pi*t)**2
    k=lambda *points:curve_at(t,*points)
    x=y=z=0
    rx=11.2;ry=-3.2;rz=8.89
    nod=-6.842;look=2.998;cock=21.473
    reach=grip=arc=stir=fold=flinch=0
    stride=gust=rise=storm=flame=step=0
    wind=1;air=0
    # Extreme stillness of the head and hands contrasts with the moving air.
    air=1
    wind=1+.13*sin(2*a)
    shell=1
    drift=roll=impact=hang=collapse=grasp=windup=strike=trail=drag=0
    pulse=lambda a,b,c,d:ease((t-a)/(b-a))-ease((t-c)/(d-c))
    if n=='watch':
        # The mask tracks first. Nothing under it moves during the long hold.
        tilt=k((0,0),(.106,0),(.249,.433),(.421,.55),(.483,1.027),(.521,1),(.814,.999),(.958,0))
        look+=k((0,0),(.154,0),(.317,24.6),(.446,24.6),(.496,-16.77),(.783,-16.77),(.909,0))
        cock-=44.19*tilt;nod+=6.23*tilt
        grip=.471*parabola(t,.537,.688)
        gust=.332*soft
    elif n=='walk':
        stride=1
        z=.17*cos(2*a)
        y=-1.342-.681*cos(a*2)
        x=1.148*sin(a+.164)
        ry+=5.214*wave;rx+=2.882+.844*cos(a*2)
        rz+=2.146*sin(a+.685)
        nod-=2.21+.917*cos(a*2)
        look-=5.219*wave;cock-=3.636+1.452*sin(a+.441)
        gust=.234*sin(a+.5)
    elif n=='blink':
        # Two discrete positions separated by a snow curtain. No visible glide.
        storm=pulse(.067,.397,.583,.911)
        shell=1-pulse(.33,.409,.536,.646)
        step=-13.21 if t<.479 else 0
        z=step
        rise=4.851*storm
        cock-=37.76*pulse(.148,.381,.697,.826)
        nod+=4.511*parabola(t,.568,.817)
        flinch=-.483*spring(t,.579,.968,1.04)
        gust=1.188*storm
    elif n=='reach':
        reach=k((0,0),(.131,.137),(.336,.735),(.43,.749),(.538,1.046),(.61,1),(.732,.963),(.936,.012),(1,0))
        grasp=k((0,0),(.402,0),(.52,-.168),(.592,1),(.683,.893),(.872,.381),(.96,0))
        x=-1.653*reach;z=1.68*reach;y=-.869*reach
        ry+=11.515*reach;rx+=8.113*reach;rz-=7.12*reach
        look-=14.13*reach;cock-=18.235*reach;nod-=5.106*reach
        gust=.504*soft
        trail=spring(t,.49,.935,1.48)
    elif n=='slash':
        windup=pulse(0,.27,.327,.487)
        strike=pulse(.329,.522,.588,.947)
        arc=pulse(.123,.306,.51,.797)
        recoil=spring(t,.526,.961,1.173)
        x=1.489*windup-2.067*strike
        y=-1.38*strike+.541*windup
        z=2.18*strike
        ry+=18.476*windup-28.629*strike
        rx+=7.958*strike-4.537*windup
        rz+=5.287*strike-8.437*windup+3.263*recoil
        nod-=5.553*strike-2.611*windup
        cock-=22.33*windup+8.617*strike
        look+=14.314*strike-15.172*windup
        gust=.917*pulse(.284,.527,.691,.98)
        storm=.385*parabola(t,.361,.814)
    elif n=='summon':
        stir=k((0,0),(.127,.131),(.338,.826),(.498,.948),(.621,1),(.748,.951),(.867,.317),(1,0))
        storm=pulse(.142,.551,.764,1)
        flare=parabola(t,.564,.78)
        gust=1.41*storm
        rx-=13.29*stir;rz-=9.41*stir
        y=-.381*stir
        nod-=21.731*stir;cock-=22.144*stir-4.183*flare
        grip=-.219*stir+.713*flare
        trail=sin(a*3)*stir
    elif n=='hurt':
        flinch=parabola(t,0,.574)
        roll=spring(t,0,.968,1.412)
        z=-2.844*flinch;y=-1.518*parabola(t,.274,.789)
        rx-=19.618*roll;ry+=16.438*flinch;rz-=10.673*flinch
        nod-=22.142*roll;cock+=17.128*roll;look+=19.821*flinch
        gust=1.126*parabola(t,0,.873)
        grip=.611*soft
    elif n in ('appear','vanish'):
        # The eyes and body materialise as a single silhouette in the crosswind.
        u=1-t if n=='appear' else t
        storm=ease(u/.513)*(1-ease((u-.641)/.359))
        shell=1-ease((u-.438)/.131)
        rise=8.579*storm
        gust=1.544*storm
        rx-=8.54*storm;rz-=5.99*storm
        nod+=3.649*storm;cock-=18.27*storm
        drift=1.823*storm
        grip=.358*storm
    elif n=='fall':
        fold=ease((t-.026)/.307)
        flinch=parabola(t,0,.171)
        collapse=ease((t-.283)/.152)
        shell=1-collapse
        storm=pulse(.122,.322,.503,.839)
        gust=1.38*storm;rise=4.289*collapse
        rx+=26.165*fold-13.588*flinch
        ry-=11.134*fold;rz-=7.217*fold
        cock-=26.44*fold;nod+=6.224*fold-15.974*flinch
        y=-5.487*fold;z=1.287*fold
        grip=fold
    offset=(x,y,z)
    hip=add(HIPS,offset)
    pose('hips',hip)
    pose('chest',(0,1.315,0),(rx,ry,rz))
    pose('hood',r=(nod,look,cock))
    pose('wrap',r=(2.11,-7.2,12.436))
    # Articulated sleeve, exposed dowel, wrist, palm, thumb and three two-link claws.
    for s,kid in SIDES:
        shoulder=(9-rx,s*2.186,s*17.82-rz+1.14)
        elbow=(-12.46,0,s*2.241)
        palm=(-6.41,-s*19.17,-s*14.64)
        curl=0
        if stride:
            shoulder=add(shoulder,(s*14.146*wave-1.071,s*3.11*wave,s*1.632*cos(a)))
            elbow=add(elbow,(s*4.391*sin(a-.683)-3.631,0,0))
            palm=add(palm,(-s*5.32*sin(a-.836),0,s*2.381*wave))
        if reach:
            if s<0:
                shoulder=add(shoulder,(-63.69*reach,-13.21*reach,-8.66*reach))
                elbow=add(elbow,(-17.224*reach+5.183*trail,0,6.382*reach))
                palm=add(palm,(5.711*reach+22.417*grasp,27.14*reach,-21.965*reach))
            else:
                shoulder=add(shoulder,(15.972*reach,0,5.334*reach))
        if arc or strike or windup:
            if s>0:
                shoulder=add(shoulder,(-74.21*arc-18.47*strike,44.887*windup-31.182*strike,16.797*windup-8.438*strike))
                elbow=add(elbow,(-10.48*arc,-6.61*strike,0))
                palm=add(palm,(20.599*strike,14.3*arc,28*windup))
            else:
                shoulder=add(shoulder,(21.553*strike-8.347*windup,-4*strike,-10.329*strike))
        if stir:
            shoulder=add(shoulder,(-34.354*stir,s*2.426*stir,s*(81.046*stir+2.617*trail)))
            elbow=add(elbow,(-11.852*stir,0,s*6.407*stir))
            palm=add(palm,(-9.453*stir,0,s*(19.162*stir+4.435*trail)))
        if flinch or fold:
            shoulder=add(shoulder,(15.84*flinch-11.833*fold,3.54*flinch,s*(16.54*flinch+8.94*fold)))
            palm=add(palm,(14.682*flinch,0,s*12.281*flinch))
        curl=grip*(1 if s==1 or n!='watch' else -.172)
        if s<0:curl+=.752*grasp-.206*reach
        if s>0:curl+=.363*strike-.193*arc
        spread=.617*stir+.293*arc+.419*reach-.481*max(0,curl)
        # Discrete finger delays make the grasp travel from index to little finger.

        pose('sleeve_'+kid,r=shoulder)
        pose('arm_'+kid,r=elbow)
        pose('hand_'+kid,r=palm)
        for j in range(3):
            opening=(j-1)*14.368*(1+spread)
            close=curl*(.892+j*.137)
            pose('claw_'+kid+str(j),r=(-1.5+46*close,0,s*(opening+1.6)))
            pose('tip_'+kid+str(j),r=(-6.28+51*close,0,s*(-18.31-.16*opening)))
        pose('thumb_'+kid,r=(-6.24+31*curl,s*5.1,s*(-6.16+12*curl)))
        # From the sole upwards so the boot is planted independently of the pelvis.
        pos=(s*7.904,0,-.34*s)
        foot=(0,s*31.714,0)
        if stride:
            phase=round((t+(.081 if s>0 else .581))%1,10)
            hold=.592
            u=clamp((phase-hold)/(1-hold))
            motion=phase/hold if phase<hold else 1-ease(u)+(1-hold)/hold*u*(1-u)*(1-2*u)
            height=sin(pi*u)**1.212
            toe=12.328*sin(tau*u)*height
            pos=(s*(6.317+.79*height),2.461*height,(.5-motion)*hold*18.621)
            foot=(toe,s*(14.541+5.481*height),0)
        if n=='blink':pos=add(pos,(0,0,step))
        if n=='hurt' and s>0:pos=add(pos,(0,1.632*flinch,-2.36*flinch))
        pose('boot_'+kid,pos,foot)
        joint=add(pos,turn(axis(foot),(0,ANKLE,0)))
        socket=add(hip,(s*3.384,-.281,-.351))
        midleg=knee(socket,joint,(s*.039,0,1))
        for key,b,c,l in [('thigh_',socket,midleg,THIGH),('shin_',midleg,joint,SHIN)]:
            pose(key+kid,b,align(b,c),(1,length(sub(c,b))/l,1))
    # The skirt is open, with successively delayed motion towards the back.
    for i,(label,*_) in enumerate(PANELS):
        side=1 if i>=4 else -1
        yaw=0
        pitch=.716*sin(a-i*.47)*air
        splay=.821*sin(a-.367*i)*wind*air
        pitch+=gust*(5.409 if label.startswith('back') else 1.142)
        if stride:
            swing=sin(a+side*pi*.5-.562)
            pitch-=stride*(7.252+5.438*swing) if label.startswith(('front','side')) else 0
            splay+=side*1.637
        if n in ('hurt','fall','reach','slash') and label.startswith(('front','side')):
            pitch-=flinch*5.617+fold*13.727+reach*5.895+strike*3.814
        splay+=gust*(1.456+1.284*sin(a*2-.485*i))
        pose(label,r=(pitch,yaw,splay))
    # Ribbon knots are integrated from the moving collar, not from world space.
    anchor=add(add(hip,(0,1.315,0)),turn(axis((rx,ry,rz)),(-1.812,15.298,5.384)))
    base=[-14.111,-7.66,-2.114,3.51,18.113,21.01,-8.178,-9.957,-2.642,12.615,10.26]
    for i,l in enumerate(FOLDS):
        u=i/(len(FOLDS)-1)
        w=sin(2*a-4.311*u)+.532*sin(a-6.137*u)
        curve=base[i]+(3.26+6.447*u)*wind*w*air
        twist=sin(2*a-6.64*u)*air
        curve+=gust*(4.161+10.917*sin(a*3-5.373*u))-stir*12.761
        rot=(4.8*twist+gust*13.172*sin(a*2-5.17*u),(8.18*twist+2.617)*u+gust*8.637*cos(a-3.8*u),curve)
        pose('silk_'+str(i),anchor,rot)
        # Advance by the actual local X-axis so there can be no disjoint sections.
        center=turn(axis(rot),(l,0,0))
        anchor=add(anchor,center)
    # Close the articulated marionette into a narrow column of snow. The mask
    # follows the hood exactly up to the release frame, then flies independently.
    def euler(m):
        return degrees(atan2(m[2,1],m[2,2])),-degrees(asin(max(-1,min(1,m[2,0])))),degrees(atan2(m[1,0],m[0,0]))
    basis=np.asarray(axis((rx,ry,rz)))
    face=basis@np.asarray(axis((nod,look,cock)))
    hood=add(add(hip,(0,1.315,0)),turn(basis,p['hood'][:3]))
    faceAt=add(hood,turn(face,(0,4.558,3.339)))
    pose('mask',faceAt,euler(face))
    if shell<1:
        scale=max(.001,shell)
        center=(drift,6.574+rise if n=='fall' else 33.25+rise,z)
        for b in rig.bones:
            if b.parent is not rig.root or b.key.startswith('sleet_') or (n=='fall' and b.key=='mask'):continue
            val=p[b.key]
            pose(b.key,lerp(center,val[:3],scale),size=mul(val[6:9],scale))
    if n=='fall' and t>2/7:
        release=frame(rig,'fall',2/7)['mask']
        flight=clamp((t-2/7)/.36)
        rebound=parabola(t,2/7+.36,.789)
        settle=parabola(t,.789,.878)
        x0,y0,z0=release[:3]
        orient=list(lerp(release[3:6],(-90,-17,0),ease(flight)))
        orient[0]+=9.371*rebound-2.148*settle
        orient[1]+=8.184*ease((t-.646)/.221)
        x0+=6.544*flight+.961*ease((t-.646)/.266)
        z0+=5.317*flight+.539*ease((t-.646)/.287)
        y0=1.189+(y0-1.189)*(1-flight**2)+3.637*rebound+.672*settle
        pose('mask',(x0,y0,z0),orient)
    for j in range(14):
        phi=tau*j/14
        turn0=phi+a*(1+j%2)+storm*2.345
        r=9.9+5.34*sin(7.927*j)+2.543*cos(phi+a)+storm*(5.6+2.656*cos(phi))
        v=(t*(1+j%2)+.174*j)%1
        size=max(.001,sin(v*pi)**.731*(.655+1.892*storm)*(.916+.22*cos(phi)))
        pos=(cos(turn0)*r,.527+v*3.916+storm*(3.624+v*62.51),sin(turn0)*r*.814+z)
        pose('sleet_'+str(j),pos,(11*sin(turn0),-39.71*cos(turn0+.013),6.12*cos(phi)),(size,size,size))
    # Billowing patches of spindrift, invisible outside the gale.
    for j in range(13):
        phi=tau*j/13
        rot=phi+2*a+storm*2.519
        rise0=(t+j*.383)%1
        radius=6.911+4.712*sin(j*4.82)+5.11*rise0
        pos=(cos(rot)*radius+drift,5.1+60.821*rise0,z+sin(rot)*radius+2.483)
        size=max(.001,storm*(sin(pi*rise0)**.25)*(.721+.192*sin(j*11.87)))
        pose('gust_'+str(j),pos,(11.5*sin(rot),23.48*sin(rot),11*cos(rot)),(size,size,size))
    return {key:[round(float(v),5)for v in tr]for key,tr in p.items()}
def clips(rig):
    return {n:dict(fps=FPS,loop=n in LOOPS,frames=[frame(rig,n,i/m)for i in range(m+1)])for n,m in LENGTHS.items()}
