"""Animated mimic. Dense local samples at 30 Hz for the game and glTF."""
from math import *
FPS=30
LENGTHS={'idle':90,'wave':72,'lure':60,'wake':45,'chase':24,'attack':36,'hurt':24,'freeze':33,'death':60}
def ease(x):
    x=max(0,min(1,x))
    return x*x*(3-2*x)
def curve(t,*keys):
    for (a,x),(b,y) in zip(keys,keys[1:]):
        if t<=b:return x+(y-x)*ease((t-a)/(b-a))
    return keys[-1][1]
def frame(rig,clip,t):
    # A common calm and a common hunting pose link the individual takes.
    cycle=t*tau
    air=squish=roll=pitch=lunge=yaw=raiseL=raiseR=turnHead=look=tilt=fling=sink=hit=fall=travel=0.
    m=0. if clip in ('idle','wave') else 1.
    gape=m
    def k(*pairs):return curve(t,*pairs)
    if clip=='wake':
        m=k((0,0),(.18,.04),(.37,.87),(.58,1))
        gape=k((0,0),(.23,0),(.42,.38),(.54,.18),(.74,1.43),(.91,.88),(1,1))
        roll=k((0,0),(.21,-1.7),(.48,2.1),(.78,-1.3),(1,0))
        tilt=k((0,0),(.12,12),(.25,10),(.32,-12),(.4,5),(.7,-7),(1,0))
        look=k((0,0),(.23,-4),(.47,9),(.73,-16),(.9,4),(1,0))
        squish=k((0,0),(.18,.04),(.24,0),(.54,.12),(.73,-.052),(.95,.023),(1,0))
        fling=k((0,0),(.17,.18),(.39,-.23),(.56,-.44),(.74,.97),(.9,-.33),(1,0))
        turnHead=k((0,0),(.21,14),(.42,-9),(.61,2),(1,0))
    if clip=='wave':
        hit=sin(pi*t)**2
        raiseR=-17*hit+sin(cycle*2)*hit*21
        turnHead=8*hit
        tilt=7*hit*sin(cycle)
        roll=1.5*hit
    if clip=='freeze':
        m=k((0,1),(.29,.92),(.42,.14),(.67,0))
        gape=k((0,1),(.13,1.23),(.33,0),(.44,.07),(.55,0))
        squash=k((0,0),(.14,-.024),(.34,.135),(.6,-.026),(.9,0))
        squish=squash
        tilt=k((0,0),(.29,-14),(.48,8),(.61,-3),(.86,0))
        fling=k((0,0),(.22,.32),(.46,-.63),(.7,.12),(1,0))
    if clip=='chase':
        # Two short dragging contacts surround a ballistic free phase.
        q=min(1,max(0,(t-.23)/.51))
        air=4*q*(1-q)
        travel=sin(cycle)
        squish=k((0,0),(.15,.16),(.26,-.063),(.58,0),(.74,-.034),(.81,.17),(1,0))
        pitch=k((0,0),(.2,5),(.4,-3),(.69,6),(.84,3),(1,0))
        roll=2.14*travel
        yaw=8*travel
        look=-.75*pitch
        raiseL=10*travel+12*air
        raiseR=-13*travel+7*air
        gape=1+.22*sin(cycle*2)*sin(t*pi)
        fling=sin(cycle*2)*.34
    if clip=='attack':
        # Compressed wind-up, jaw unlock, explosive closing snap then recovery.
        anticipate=k((0,0),(.25,1),(.39,0))
        snap=k((0,0),(.27,0),(.49,1),(.58,.93),(.8,.21),(1,0))
        pitch=-9*anticipate+16*snap
        lunge=k((0,0),(.24,-1.8),(.47,7.65),(.64,5.5),(.8,2.8),(1,0))
        gap=k((0,1),(.27,.65),(.41,1.79),(.48,1.52),(.54,.035),(.63,.08),(.81,1.22),(1,1))
        gape=gap
        air=.42*k((0,0),(.26,0),(.405,1),(.59,0))
        squish=k((0,0),(.25,.135),(.38,-.045),(.51,-.04),(.62,.152),(.8,-.012),(1,0))
        yaw=9*anticipate-4*snap
        roll=2*anticipate-1.6*snap
        look=-6*anticipate+5*snap
        tilt=8*anticipate-5*snap
        fling=k((0,0),(.25,.66),(.41,.92),(.54,-1),(.8,.32),(1,0))
        raiseL=-12*anticipate+32*snap
        raiseR=20*anticipate-23*snap
    if clip=='hurt':
        hit=k((0,0),(.14,1),(.48,-.17),(.73,.06),(1,0))
        roll=5*hit;pitch=-9*hit;lunge=-3*hit;tilt=14*hit
        turnHead=-18*hit;fling=hit;gape=1+.32*hit;squish=.084*hit
    if clip=='death':
        fall=k((0,0),(.13,.5),(.22,.23),(.65,1))
        sink=k((0,0),(.31,0),(.63,.93),(.77,.85),(.91,1))
        squish=.13*fall
        tilt=22*fall
        roll=2.7*fall
        yaw=-14*fall
        pitch=-7*fall
        look=21*fall
        fling=sin(3*cycle)*fall
        gape=k((0,1),(.22,1.4),(.48,0))
        raiseR=-77*fall
    if clip=='lure':
        gape=.855+.065*sin(cycle)
    # rotations on local axes are independent of the contact translation
    a={b.key:[*b.org,*b.rot,1,1,1]for b in rig.bones}
    def anim(b,x=0,y=0,z=0,rx=0,ry=0,rz=0,sx=1,sy=1,sz=1):
        for i,v in enumerate((x,y,z,rx,ry,rz)):a[b][i]+=v
        a[b][6:]=sx,sy,sz
    anim('root',.62*travel,air*4.15+abs(roll)*.105+abs(pitch)*.087,lunge,0,yaw*.37,roll)
    anim('drift',rx=pitch*.37,sx=1+squish*.48+.063*sink,sy=1-squish-.52*sink,sz=1+squish*.46)
    anim('chest',0,.91*gape,1.28*gape,pitch*.63-9.9*gape,yaw*.58,-2*m+roll*.65,1,1-.66*sink,1)
    anim('throat',sy=max(.012,gape*.79))
    for b in ('jaw_upper','jaw_lower'):anim(b,sy=max(.01,min(1.09,gape*1.21)))
    anim('head',rx=9.6*gape+look+1.6*m,ry=turnHead-yaw*.53,rz=-14*m+tilt)
    anim('lid',0,.88*m,-.53*m,0,0,-29*m,*([max(.008,1-ease(m*1.52))]*3))
    strength=.02+.98*m*(1-fall)
    anim('spark',sx=strength,sy=strength,sz=strength)
    anim('carrot',rx=8*fling)
    anim('pail',y=.46*abs(fling)+.6*air,rx=5*fling,rz=tilt*.3+2*travel-18*sink,x=1.84*sink)
    anim('handle',rx=18*fling+15*travel-12*air)
    for j,d,h in [('left',-1,raiseL),('right',1,raiseR)]:
        anim(j+'_arm',rx=9*m,ry=-d*(28*m+abs(h)*.41-20*fling),rz=-(10 if d<0 else 21)*m+h*.56-10*fling)
        anim(j+'_elbow',rx=d*29*m,ry=-d*(10*m+abs(h)*.27),rz=h*.56-9*fling)
        anim(j+'_hand',rx=8*fling,ry=d*(-14*m+10*fling),rz=h*.84-5*roll)
        for i in range(3):anim(j+'_twig'+str(i),rx=-d*(13*m+10*fling),rz=(i-1)*(-12*m+9*fling))
    # Out-of-phase flag segments, anchored at the knot, always loop.
    for j,offset in [('banner',0),('streamer',.93)]:
        for i in range(3):
            phase=i*.79+offset
            sway=(.65+m*.57)*(sin(cycle-phase)-sin(-phase))
            anim(j+str(i),rx=2*sway,ry=4*sway+fling*4,rz=3.1*sway-4*m+(5-i*3)*fling+sink*14)
    anim('flap',rx=fling*10-6*m+5*travel,rz=3*fling+2*m)
    if clip=='lure':
        for b in rig.bones:
            if b.key.startswith(('left_','right_')):
                a[b.key][3:6]=list(b.rot)
        anim('chest',rz=7,x=.95)
        anim('head',rz=12+1.3*sin(cycle),ry=3)
        anim('left_arm',ry=13,rz=-25)
        anim('left_hand',ry=-13,rz=28)
        anim('right_hand',rz=4*sin(cycle))
        a['throat'][7]=.91
    if clip=='death':
        anim('head',x=-5*sink,z=4*sink)
        scale=max(.001,1-ease((t-.86)/.14))
        a['root'][6:]=[scale]*3
    return {k:[round(float(v),5) for v in x]for k,x in a.items()}
def clips(rig):
    return {k:dict(fps=FPS,loop=k in ('idle','chase','wave','lure'),frames=[frame(rig,k,f/n)for f in range(n+1)])for k,n in LENGTHS.items()}
