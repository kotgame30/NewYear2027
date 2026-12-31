"""Sampled performance. Distances are 1/24 of a block, angular keys in degrees."""
from sculpt import *
FPS=30
LENGTHS={'idle':120,'look':81,'beckon':78,'guide':84,'gust':75,'listen':69,
         'lure':93,'treasure':105,'ambush':84,'flee':51,'hurt':33,'fade':78,'ignite':87}
LOOPS={'idle','guide','flee'}
def smooth(t,a,b):
    v=max(0,min(1,(t-a)/(b-a)))
    return v*v*(3-2*v)
def sweep(t,a,b,c,d):
    return smooth(t,a,b)-smooth(t,c,d)
def peak(t,a,b,c):
    return sweep(t,a,b,b,c)
def join(a,b):
    x,y,z=sub(b[:3],a[:3])
    return (*a[:3],0,-degrees(atan2(z,hypot(x,y))),degrees(atan2(y,x)),sqrt(x*x+y*y+z*z),1,1)
def held(x):return max(.0001,x)
def sample(rig,key,t):
    f={b.key:(*b.org,*b.rot,1,1,1) for b in rig.bones}
    p=t*tau
    # In the close-up the pitch is shallow. Move the flame against the lean.
    move=sin(pi*t)**2
    phases=2 if key in ['idle','guide','treasure','lure','ignite'] else 1
    breathe=sin(p*phases)
    x=.39*move*sin(p);y=.745*breathe;z=.236*sin(p)
    yaw=3.65*sin(p);roll=-2.56*move*sin(2*p);nod=2.816+1.42*breathe
    glance=.061*sin(p);brow=.041*breathe;frown=0
    shut=peak(t,.306,.329,.367) if key=='idle' else 0
    wind=velocity=bonus=0
    off=smoke=0
    if key=='look':
        left=sweep(t,.073,.207,.325,.497);right=sweep(t,.365,.514,.722,.925)
        yaw+=-39*left+57*right
        roll+=6.29*left-8.5*right
        x+=-1.11*left+1.15*right
        nod+=4.57*(left+right)
        glance+=-.129*sweep(t,.013,.112,.354,.479)+.14*sweep(t,.346,.417,.777,.938)
        brow+=.242*(left+right)
        shut=peak(t,.34,.372,.433)+peak(t,.823,.859,.928)
    elif key=='beckon':
        # Two short bows. The saucer rises between them.
        a=peak(t,.048,.207,.38);b=peak(t,.352,.514,.681);c=peak(t,.524,.761,1)
        nod+=16.3*a+19.5*b-6.82*c
        y+=-1.34*a-1.62*b+.426*c
        x+=.563*a+1.09*b-.75*c
        roll+=-6*a-8*b+3*c
        yaw+=16*sweep(t,.073,.314,.549,.793)-18*c
        shut=peak(t,.143,.207,.287)+peak(t,.451,.509,.616)
        bonus=.149*a+.103*b
        wind=-.43*c
    elif key in ('guide','flee'):
        speed=1 if key=='guide' else 1.53
        velocity=move*speed
        x+=2.392*sin(p)*move
        z+=1.36*move
        y+=.437*move+.462*sin(p*2)*speed
        yaw+=-31.21*velocity+20.92*move*cos(p)
        nod+=9.478*velocity
        roll+=8.837*sin(p)*move*speed
        glance=-.137*move
        wind=.617*velocity
        brow+=.21*velocity
        if key=='flee':
            shut=.633*move
            frown=-.21*move
    elif key=='gust':
        a=peak(t,.034,.283,.823)
        b=peak(t,.401,.598,.812)
        c=peak(t,.618,.798,.984)
        wind=1.644*a+.698*b-.641*c
        roll+=-13.51*a-6.28*b+7*c
        yaw+=-16.7*a+14*c
        x+=3.392*a+1.23*b-.743*c
        y+=-.833*a+.473*c
        shut=sweep(t,.127,.211,.631,.722)
        frown=.571*a
    elif key=='listen':
        a=sweep(t,.041,.312,.727,.946)
        roll+=18.23*a
        yaw+=24*a+12.1*peak(t,.48,.577,.921)
        x-=1.032*a
        nod-=5.741*a
        brow+=.232*a
        glance=.182*a
        shut=peak(t,.216,.284,.381)
        frown=-.362*a
    elif key=='lure':
        # Retreat a little, look over a shoulder, and float back.
        a=sweep(t,.021,.386,.632,.998)
        b=peak(t,.258,.671,.941)
        yaw+=-121.7*a+64.14*b
        roll+=9.33*a-13.86*b
        z-=5.891*a
        y+=1.859*a-.528*b
        x+=2.034*sin(p)*move
        nod+=8.31*a-10.49*b
        glance=.177*b
        wind=.632*a-.113*b
        velocity=.621*a
        brow+=.17*b
    elif key=='treasure':
        a=peak(t,.037,.224,.377)
        b=sweep(t,.215,.421,.699,.95)
        y+=-1.535*a+1.437*b
        nod+=10.11*a-5.3*b
        roll+=4.57*a-6.847*b
        yaw+=17.83*b
        x+=.591*a+.937*b
        bonus=.211*peak(t,.231,.341,.563)-.22*a
        shut=peak(t,.089,.211,.337)
        brow+=.23*b
    elif key=='ambush':
        a=sweep(t,.048,.154,.318,.542)
        b=peak(t,.282,.471,.703)
        c=peak(t,.531,.674,.873)
        x+=-1.573*a+2.301*b-1.106*c
        y+=.72*a-1.266*b
        yaw+=-38.3*a+49.36*b-26.25*c
        roll+=11.54*a-16.64*b+10.17*c
        nod+=11.055*b
        frown=1.079*move
        glance+=.167*(b-a)
        brow-=.186*move
        wind=-.477*a+.803*b-.379*c
        bonus=.093*a-.32*b+.11*c
    elif key=='hurt':
        a=peak(t,.008,.214,.63);b=peak(t,.273,.54,.974)
        x+=-1.769*a+.973*b
        z-=2.226*a
        y+=-1.798*a+.817*b
        roll+=-21*a+10*b
        nod+=-13.4*a+6.199*b
        yaw+=-22.216*a+9.121*b
        shut=sweep(t,.018,.121,.394,.57)
        wind=-.98*a+.74*b
        bonus=-.365*a
    elif key=='fade':
        off=smooth(t,.205,.501)
        down=smooth(t,.315,.91)
        y=.493*sin(p)*(1-down)-11.695*down
        x=.761*move
        yaw=15.3*move
        nod=2.816-2.816*down+8.66*move*(1-down)
        roll=7.626*sin(p)*move*(1-down)
        shut=smooth(t,.084,.331)
        wind=.68*peak(t,.147,.31,.466)
        smoke=sweep(t,.361,.475,.818,1)
        bonus=.151*peak(t,.061,.17,.293)
    elif key=='ignite':
        off=1-smooth(t,.214,.453)
        down=1-smooth(t,.244,.674)
        y=-11.695*down+1.6*peak(t,.512,.733,1)
        nod=2.816*(1-down)-6.09*peak(t,.245,.538,.941)
        roll=-6.435*sin(p)*move*(1-down)
        shut=1-smooth(t,.253,.428)+peak(t,.5,.534,.633)
        brow+=.188*peak(t,.243,.355,.548)
        bonus=.178*peak(t,.339,.505,.664)
        wind=-.711*peak(t,.291,.471,.655)
    on=1-off
    f['holder']=(x,16+y,z,nod,yaw,roll,1,1,1)
    for s,k in ((-1,'left'),(1,'right')):
        lift=brow-s*.16*glance
        f['eye_'+k]=(glance,-.162*shut,.003,0,0,4*s*frown,1,1-.922*shut,1)
        f['brow_'+k]=(.427*glance,.692+lift-.498*shut,.148,0,0,s*(33*frown+8.2*shut)+13*glance,1,1,1)
    # The base remains seated on the wick. Higher tiers see the wind later.
    fs=held((1+bonus)*on)
    flick=sin(p*5)*.045+sin(p*9)*.026
    f['fire']=(.19,13.943,-.518, -nod+2.816,0,-roll*.691,held(on**.643),held(fs*(1+flick-.267*abs(wind))),held(on))
    for j,(center,row) in enumerate(FIRE):
        t1=j/(len(FIRE)-1)
        lag=.77*t1
        swish=sin(3*p)*cos(3*lag)+.64*(cos(3*p)-1)*sin(3*lag)
        tremor=.363*sin(7*p-5*t1)*move
        bend=(1.396*swish+tremor+3.491*wind)*(smooth(t1,0,1))
        span=1+.101*sin(5*p)*t1+.161*abs(wind)*t1
        zz=(.467*sin(4*p-3*lag)*move+.61*velocity)*t1
        f['flame_'+str(j)]=(center+bend,j*PITCH,zz,0,0,0,span,1,1+.223*abs(wind)*t1)
    # Each joint is driven by two adjacent nodes on a travelling wave.
    # Keep directions unwrapped to avoid a 360° turn on a vertical tangent.
    for k,path in enumerate(WAVES):
        pts=[]
        form=1-smooth(t,.214,.538) if key=='fade' else smooth(t,.433,.761) if key=='ignite' else 1
        f['stream_'+str(k)]=(*path[0][:3],0,46.94*velocity+11.646*wind,0,*([held(form)]*3))
        for i,(X,Y,Z,d) in enumerate(path):
            h=i/(len(path)-1)
            freq=phases*p
            lag=8.14*h+1.314*k
            transverse=sin(freq-lag)+sin(lag)
            swell=sin(freq*1.5-lag)*move
            xx=X+(.58*wind+.127*transverse+.091*swell)*h**1.3
            yy=Y+(.596*transverse+.208*swell+.817*abs(wind))*h**1.16
            zz=Z+(.539*sin(p*2-lag)*move+.173*transverse)*h
            # Stream towards the rear, with a delayed tip as the spirit moves.
            yy+=-roll*.016*(xx-path[0][0])+1.225*h*velocity
            yy+=.31*abs(roll)*h*.136
            pts.append((xx,yy,zz))
        for i,(A,B) in enumerate(zip(pts,pts[1:])):
            q=join(A,B)
            f[f'wave_{k}_{i}']=(*sub(A[:3],path[0][:3]),*q[3:])
    # Gold light beads along the fork. Extra beads emerge from the pierced star.
    R=axis((nod,yaw,roll))
    start=add((x,16+y,z),turn(R,polar(20,6.422,-2.112)))
    for i in range(17):
        size=0;pos=(0,16,0)
        if i<6:
            X,Y,Z=[(-10.2,15.8,.51),(-9.813,18.632,1.323),(-11.142,20.441,.246),
                   (8.99,10.577,2.38),(12.462,12.738,1.827),(14.239,15.304,.741)][i]
            pos=(X+.644*sin(p+i),Y+1.27*sin(p*2+i*1.276),Z+.746*cos(p+i))
            size=(1.037+.493*cos(p*2+i*1.785))*on
        if key in ['treasure','ambush','beckon','guide','ignite','hurt','lure','flee'] and i>=6:
            j=i-6
            a=tau*j/10
            if key=='treasure':
                # Ten motes sketch the outline of the brass star below the dish.
                w=smooth(t,.23+.007*j,.449+.009*j)
                spread=smooth(t,.708,.936)
                rad=(4.374 if j%2==0 else 1.968) if j<10 else .01
                rad+=spread*4.85
                dest=(sin(a)*rad+2.031,8.21+cos(a)*rad-.367*spread,7.833+spread*1.53)
                pos=lerp(start,dest,w)
                size=(1.58+.314*sin(a+4*p))*sweep(t,.212+.009*j,.388+.009*j,.685,.97-.006*j)
            elif key in ('ambush','hurt','ignite'):
                life=(t-(.163 if key=='hurt' else .28)-j*.008)/(.563 if key=='hurt' else .614)
                rad=12.87*max(life,0)**.472
                h=24.6 if key=='ignite' else start[1]
                pos=(x+sin(a)*rad,h+(14.51+j%4)*clamp01(life)-18.92*clamp01(life)**2,z+cos(a)*rad+2.64)
                size=sweep(life,0,.196,.454,1)*1.463
            else:
                q=(t-.048*j)/.495
                pos=lerp(start,(10.15*sin(a+.417),10.85+1.674*sin(a*2),-10.95-j*.531),clamp01(q))
                size=sweep(q,0,.184,.593,1)*1.05
        f[f'mote_{i}']=(*pos,0,20,0,*([held(size)]*3))
    for i in range(5):
        h=(t-.382-i*.046)/.447
        progress=clamp01(h)
        size=held(1.34*smoke*sweep(h,0,.12,.64,1))
        v=add((x,16+y,z),turn(R,(.1,14.68,0)))
        pos=add(v,(progress*(2.62+sin(h*8.15)),progress*11.57,.96*progress*cos(h*4)))
        f[f'smoke_{i}']=(*pos,0,27,(sin(pi*progress)*47),size,size,size)
    # Invisible particles share a single dormant pose at clip boundaries.
    for k,q in f.items():
        if k.startswith(('smoke_','mote_')) and q[6]<=.0001 and (t==0 or t==1 or (k.startswith('smoke_') and key!='fade')):
            f[k]=(0,15,0,0,20 if k.startswith('mote_')else 27,0,.0001,.0001,.0001)
    return {k:[round(float(x),6)for x in q]for k,q in f.items()}
def clamp01(t):return min(1,max(0,t))
def clips(rig):
    takes={}
    for k,n in LENGTHS.items():
        frames=[sample(rig,k,i/n)for i in range(n+1)]
        takes[k]=dict(fps=FPS,loop=k in LOOPS,frames=frames)
    return takes
