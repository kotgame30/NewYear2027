"""Fourteen connected clips at 30 Hz, with procedural contact and a ballistic leap."""
from steps import *

FPS=30
LENGTHS=dict(lurk=84,listen=69,creep=90,fold=64,sleep=69,flare=42,
             pounce=35,land=28,bite=52,recoil=68,hurt=38,chime=74,shatter=76,reform=81)
LOOPS={'lurk','sleep','creep','listen'}
def gate(x,a,b):
    v=max(0,min(1,(x-a)/(b-a)))
    return v*v*(3-2*v)
def arch(x,a,b,c):return gate(x,a,b)*(1-gate(x,b,c))
def pulse(t):return sin(pi*min(1,max(0,t)))**2

def pose(model,key,t,stats=None):
    f={b.key:(*b.org,*b.rot,1,1,1)for b in model.bones}
    def put(k,o=None,r=None,s=None):
        a=f[k]
        f[k]=(*(o if o is not None else a[:3]),*(r if r is not None else a[3:6]),
              *(a[6:] if s is None else (s,s,s) if np.isscalar(s) else s))
    h=gate(t,0,1)
    p=tau*t;m=pulse(t)
    w=sin(p)
    x=y=z=rx=ry=rz=pack=jaw=tilt=look=blink=flare=ring=air=breakup=0
    geode=roll=fan=quake=0
    if key=='lurk':
        y=.191*w;rx=1.46*m
        geode=1.7*w
        look=-7.6*arch(t,.02,.417,.81)+2.53*arch(t,.67,.82,1)
        tilt=2.1*w; jaw=4.8*arch(t,.17,.271,.42)
        blink=arch(t,.585,.623,.677)
    elif key=='listen':
        left=arch(t,.025,.27,.54);right=arch(t,.39,.69,1)
        look=-24*left+18*right;tilt=-8*m+3*m*sin(2*p)
        y=.277*m;rx=-2*m;rz=-2.2*w;ry=-4*w
        ring=.45*m;fan=3*w
    elif key=='creep':
        # Two four-foot support sets lead in turn on the way out and back.
        z=.872*arch(t,0,.49,1)
        x=-1.24*arch(t,.031,.51,.967)
        rz=-2.23*sin(p*2)*m
        ry=-5.4*m;rx=1.26*m*sin(p*4)
        y=.317*sin(p*4)*m
        roll=-2.6*m*sin(2*p-.48)
        look=-6.5*m+6.6*w
    elif key=='fold':
        pack=gate(t,.081,.955)
        z=-3.751*pack
        y=-1.579*pack+.36*w*m
        rx=1.38*pack;tilt=8*pack
        roll=-2.21*m;fan=-3.6*m
    elif key=='sleep':
        pack=1
        z=-3.751;y=-1.579+.106*w;rx=1.38;tilt=8
        geode=.67*w;fan=1.52*m*sin(2*p)
    elif key=='flare':
        pack=1-gate(t,.258,.926)
        z=-3.751
        y=-1.579+.47*m+.419*h
        rx=1.38-3.18*h;tilt=8-11*h
        flare=gate(t,.053,.442);jaw=17*h
        ring=arch(t,.104,.53,1);fan=8*ring
    elif key=='pounce':
        # Compress, spring, flight, first contact. The two forelegs reach
        # forward before the hind pair. Avoid translating the grounded feet.
        launch=gate(t,0,.238)
        v=max(0,min(1,(t-.19)/.81))
        air=4*v*(1-v)
        z=-3.751+4.791*gate(t,.19,1)
        y=-1.16*(1-launch)+6.52*air+.244*launch
        rx=-1.8-7.71*launch+12.21*gate(t,.393,1)
        tilt=-3+9.57*air+3*gate(t,.45,1)
        jaw=17+15*air-4*h;flare=1-.52*h
        geode=-4*air;rz=4.21*air*sin(p*.73)
        fan=12*air;ring=air
    elif key=='land':
        slam=arch(t,0,.231,.662)
        after=arch(t,.401,.68,1)
        z=1.04+.348*m
        y=.244*(1-h)-1.277*slam+.343*after
        rx=2.7*(1-h)-1.6*slam+1.12*after
        jaw=13*(1-h);flare=.48*(1-h)
        geode=3.76*slam-1.43*after;tilt=5*slam
        fan=-9*slam+3*after
    elif key=='bite':
        open1=arch(t,0,.257,.508)
        open2=arch(t,.482,.684,.868)
        thrust=arch(t,.243,.476,.676)+.746*arch(t,.65,.82,1)
        z=1.04-.84*open1+.763*thrust
        rx=-5.23*open1+4.474*thrust
        y=.478*open1-.409*thrust
        jaw=28*open1+18*open2-6*thrust;tilt=-9*open1+9*thrust
        look=-3.6*m*sin(p*2);flare=.733*open1+.61*open2
    elif key=='recoil':
        z=1.04*(1-h)-1.27*m
        y=.321*m*sin(p*2)
        rz=3.71*w*m;ry=-6*w*m;look=13*m
        jaw=3.7*m
    elif key=='hurt':
        strike=arch(t,0,.219,.558);sway=arch(t,.313,.622,1)
        x=.822*strike-.272*sway;z=-.573*strike
        y=-.551*strike+.204*sway;rz=-6.634*strike+3.369*sway
        fan=-9.41*strike+4*sway;look=13.84*strike
        tilt=-9*strike;jaw=13*strike;blink=arch(t,.045,.244,.443)
        ring=strike
    elif key=='chime':
        ring=arch(t,0,.421,1)
        y=.713*ring;rx=-3.452*ring;tilt=-9*ring
        flare=ring;fan=11*ring
        quake=ring*sin(7*p)
        roll=1.71*ring*sin(p*2);geode=1.273*quake
    elif key=='shatter':
        breakup=gate(t,.148,.87)
        pack=gate(t,.05,.79)
        y=-1.73*pack+.48*arch(t,0,.126,.26)
        rz=-5*m; tilt=11*pack; jaw=12*m
        geode=-2.068*m;fan=9*m
        ring=arch(t,0,.214,.517)
    elif key=='reform':
        breakup=1-gate(t,.09,.763)
        pack=1-gate(t,.236,.973)
        y=-1.73*pack+.449*arch(t,.551,.769,1)
        tilt=11*pack-5*m;fan=-7*m
        ring=arch(t,.213,.587,.948)
        flare=arch(t,.491,.638,.887)
    delta=np.array([x,y,z])
    bodyrot=(rx,YAW+ry,rz)
    inverse=np.array(axis(bodyrot)).T@BASE
    put('body',np.array(ORIGIN)+BASE@delta,bodyrot)
    put('geode',(0,9.86+.117*ring,-10.14+.387*pack),
        (geode+2.27*pack,roll+.177*look,-.344*roll),s=(1+.0041*w,1+.012*w-.018*pack,1))
    put('head',add(HEAD,(0,.241*pack,-1.773*pack+.341*air)),
        r=(3+tilt,-13.21+look,-4.72+3.11*pack-.08*look))
    for k,s in [('L',-1),('R',1)]:
        put('fang_'+k,r=(26*pack-jaw*.443, s*(jaw*.427-4.34*pack),
                         s*(jaw-3.57*pack)+1.62*quake))
    for i in range(5):
        d=i-2
        tremor=sin(p*3.1-d*.648)*ring
        put('shard_'+str(i),r=(fan+2.1*tremor-9*pack,3*quake,
             d*(-2.21*pack-3.24*flare+6.61*breakup)+1.3*tremor),
             s=1-.604*gate(breakup,.071+.079*i,1)+.082*ring)
        close=1-pack
        if key=='flare':close=gate(t,.041+[.147,.198,0,.093,.233][i],.199+[.147,.198,0,.093,.233][i])
        size=.0002+.9998*close
        put('eye_'+str(i),s=(size*(1+.19*flare),size*(1-.955*blink+.22*flare),size*(1+.113*flare)))

    for k,(_,_,toe,_,_) in LEGS.items():
        j=int(k[1]);s=1 if k[0]=='R' else -1
        group=(j+(s>0))%2
        foot=np.array(toe,dtype=float)
        prop=flex=reach=0
        under=pack
        if key=='lurk' and k=='R1':
            prop=.594*arch(t,.51,.655,.84)
        if key=='listen' and j==0:
            prop=1.921*(arch(t,.077,.244,.48) if s<0 else arch(t,.519,.713,.939))
            foot[2]+=.37*prop
            flex=-6*prop
        if key in ('creep','recoil'):
            offset=group*.245+j*.006
            u=(t-offset)/.214
            v=(t-.5-offset)/.214
            advance=gate(u,0,1)-gate(v,0,1)
            prop=(pulse(u)+pulse(v))*(1.384-.098*j)
            foot+=np.array([-1.326,0,.871])*advance if key=='creep' else np.array([0,0,1.04*(1-gate(u,0,1))-1.046*advance])
            flex=-6*prop
        if key=='fold':
            u=(t-.027-.468*group-.018*j)/.391
            under=gate(u,0,1);prop=.643*pulse(u)
            foot[2]-=3.751*under
        if key in ('sleep','flare'):
            foot[2]-=3.751
            if key=='flare':
                u=(t-.205-.013*j-.363*group)/.306
                under=1-gate(u,0,1);prop=.571*pulse(u)
        if key=='pounce':
            v=max(0,min(1,(t-.19)/.81))
            wgt=gate(v,0,1)
            foot[2]+=-3.751+4.791*wgt
            foot[1]+=6.52*air
            foot[2]+=[1.93,1.11,-.26,-1.71][j]*air
            foot[0]+=s*(.376+.573*sin(pi*v))*air
            prop=(1.61-j*.483)*air
            reach=(j-1.6)*air
            flex=(-21+9*j)*air
        if key in ('land','bite'):foot[2]+=1.04
        if key=='chime' and j==0:
            prop=1.088*ring;flex=11*ring
        if key=='hurt' and s<0:prop=.191*ring
        foot[0]-=s*[1.158 if s<0 else 3.124,2.751,3.073,3.036][j]*under
        foot[2]+=[-.782 if s<0 else -1.172,-.855,1.005,3.128][j]*under
        foot[1]+=prop
        claw=(flex+13.9*under,-s*(4.1*under+3.7*reach),s*(10.3*under-4.1*reach))
        target=inverse@(foot-UP-delta)+UP
        plant(model,put,k,target,claw,s*(.144*under+.066*reach),stats)
    for i in range(DUST):
        ph=i*2.39996323
        dist=2.7+6.6*((.267*i)%1)
        if key=='land':
            age=gate(t,.043+.127*(i%4)/4,.76+.064*(i%4))
            r=dist*(.47+age*.88)
            point=(1.04+r*cos(ph),.295+4*age*(1-age)*(1.36+(i%6)*.52),3.7+.61*r*sin(ph))
            size=.256*sin(pi*age)**.51
        else:
            flight=sin(pi*breakup)
            r=dist*(.403+1.09*flight)
            point=(r*cos(ph),.378+4.189*breakup+flight*(9.231+i%6),1.713+r*sin(ph))
            size=(.32+.061*(i%5))*flight
        if key=='land':
            # Park invisible debris at the same location between cuts.
            resting=(.403*dist*cos(ph),.378,1.713+.403*dist*sin(ph))
            point=lerp(resting,point,gate(t,0,.043)*(1-gate(t,.961,1)))
        put('chip_'+str(i),point,(24*sin(p+ph),39*sin(ph-p),14*w),max(.0001,size))
    return {k:[round(float(a),6)for a in x]for k,x in f.items()}

def clips(model):
    return {k:dict(fps=FPS,loop=k in LOOPS,frames=[pose(model,k,i/n) for i in range(n+1)])for k,n in LENGTHS.items()}
