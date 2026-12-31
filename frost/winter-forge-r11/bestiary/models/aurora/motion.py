"""Underwing view, banking flight. Euler angles in degrees, Rz Ry Rx."""
from sculpt import *
FPS=30
LENGTHS=dict(bank=84,glide=87,beat=69,watch=87,circle=99,tuck=48,dive=51,skim=63,soar=78,
             hurt=39,veil=72,awaken=78,turn=93)
LOOPS={'bank','beat','watch'}
TAU=2*pi
# x, altitude, depth, incidence, heading, roll, sweep, vanishing
H=(2.291,54.529,0,-37,6,32.057,0,0)
G=(0,51,0,-23,0,0,0,0)
J=(-3,61,-4,-12,16,-24,.10,0)
D=(-5,65,-10,21,29,-17,.94,0)
S=(4,27,6,4,19,6,.51,0)
U=(4,41,4,-21,-9,14,0,0)
V=(0,57,-5,-19,0,0,.46,1)
STOPS=[H,H,G,G,G,J,D,S,U,G,G,V,G,H]
def ease(x):
    v=clamp01(x)
    return v*v*(3-2*v)
def pulse(v):
    return sin(pi*clamp01(v))**2
def shape(t,a,b,c):
    return ease((t-a)/(b-a))*ease((c-t)/(c-b))
def at(q,x=ZERO):
    return add(q[:3],turn(axis(q[3:6]),tuple(a*b for a,b in zip(x,q[6:]))))
def pose(model,key,t):
    f={b.key:(*b.org,*b.rot,1,1,1)for b in model.bones}
    def put(k,o=None,r=None,s=None):
        a=f[k]
        f[k]=(*(o if o is not None else a[:3]),*(r if r is not None else a[3:6]),
              *(a[6:] if s is None else (s,s,s) if np.isscalar(s) else s))
    cut=list(LENGTHS).index(key)
    start,finish=STOPS[cut:cut+2]
    h=ease(t)
    x,y,z,pitch,yaw,roll,fold,vanish=[a+(b-a)*h for a,b in zip(start,finish)]
    m=pulse(t)
    p=t*TAU
    w=sin(p)
    lead=glance=nod=lids=cry=ache=gust=brake=splay=drag=0
    phase=p
    effort=0
    if key=='bank':
        roll+=4*w-6*m;pitch+=5*m
        x-=3*m;y+=2.2*w;z+=2.5*m
        look=shape(t,.14,.53,.96)
        glance=-10*look
        lids=shape(t,.644,.681,.73)
        effort=6*m
    elif key=='glide':
        y+=2*w; pitch-=3*w;roll+=4*w
        x+=4*w; yaw-=12*m;glance=4*w
        lead=3*m;effort=8*m
    elif key=='beat':
        # The keel falls slightly on the upstroke. The wrist follows the elbow.
        phase=2*p
        effort=26*(1-(1-m)**3)
        y+=4*m-3.6*m*sin(phase-.83)
        pitch+=4*m*sin(phase+.44); nod=-1.9*w
        roll+=3*w; splay=m
    elif key=='watch':
        glance=-20*shape(t,.025,.225,.57)+23*shape(t,.46,.74,.98)
        nod=10*m+5*m*sin(2*p)
        y+=2*w; yaw+=glance*.46;roll-=glance*.39
        lead=3.4*m; effort=4*m
        lids=shape(t,.448,.484,.527)
    elif key=='circle':
        x+=11*m*w; y+=6*m;z-=7*m
        yaw-=36*m;roll-=28*m; pitch-=11*m
        glance=-12*m; nod=5*m
        effort=10*m;phase=2*p
        drag=-7*m
    elif key=='tuck':
        pitch-=13*shape(t,0,.29,.72)
        y+=5*m; roll-=12*m
        lead=23*shape(t,0,.36,.83)
        effort=7*m;nod=7*m
        splay=shape(t,.09,.43,.72)
    elif key=='dive':
        # Accelerate through the apex. Open wrists just before levelling out.
        rush=shape(t,.0,.45,.965)
        pitch+=27*rush
        yaw+=10*rush
        roll+=11*rush
        fold+=.19*rush
        y+=6*w*m; z-=5*m; nod=-6*rush
        cry=shape(t,.35,.64,.951)
        lead=-9*rush;gust=rush;drag=6*rush
    elif key=='skim':
        y-=6*shape(t,0,.236,.74)
        x+=9*m;z+=4*m
        roll-=14*m; pitch-=9*m
        brake=shape(t,.085,.38,.86)
        lead=22*brake-14*shape(t,.46,.77,.989)
        drag=4*m; yaw+=11*w;glance=-9*m
        splay=brake; nod=-6*m
    elif key=='soar':
        y+=10*m;pitch-=16*m; roll+=16*m; yaw-=14*m
        x-=8*m;z-=3*m; phase=p*2
        effort=24*m; y-=3.13*sin(phase-.48)*m
        lead=3*m; nod=-7*m; splay=m
    elif key=='hurt':
        ache=shape(t,0,.234,.63)
        catch=shape(t,.25,.6,1)
        pitch-=11*ache;roll-=27*ache-9*catch
        y-=5*m;z-=6*ache;x+=4*m; yaw-=13*ache
        lead=17*ache-19*catch; nod=-10*ache
        lids=shape(t,.135,.241,.414);cry=ache
    elif key=='veil':
        vanish=ease((t-.155)/.845)
        y+=6*m;roll+=16*m; yaw+=24*m
        lead=26*m; lids=ease((t-.17)/.52);nod=10*m
        drag=7*m
    elif key=='awaken':
        vanish=1-ease(t/.784)
        roll-=17*m; yaw-=23*m; pitch-=11*m; y+=5*m
        lead=34*shape(t,0,.37,.661)-21*shape(t,.414,.67,.992)
        lids=1-ease((t-.178)/.28)
        splay=m; cry=shape(t,.326,.56,.81)
    elif key=='turn':
        x-=7*m; y+=3*w; yaw+=24*m; roll+=24*m
        pitch-=6*m;effort=8*m;glance=-10*m;drag=4*m
    fold=clamp01(fold)
    vel=1-.994*ease((vanish-.16)/.84)
    put('body',(x,y,z),(pitch,yaw,roll),vel)
    aim=ease((pitch+21)/52)
    put('mask',o=(.595,-4.51+2.86*aim,8.185+3.33*aim),
        r=(44.262286-.382*(pitch+37)+nod-22*aim,
                  yaw*.29+roll*.22333+glance, -.2443*roll-glance*.235-ache*6))
    put('bill',r=(15*cry,0,0))
    for k,s in [('L',-1),('R',1)]:
        put('eye_'+k,s=(1+cry*.081,1-lids*.954+.096*cry,1))
        put('brow_'+k,r=(0,0,s*(2.45*lids-3.7*gust+3.1*cry)+.082*glance))
        put('ear_'+k,r=(3.1*w+8*gust,s*(6.5*m-12*ache),s*(5*lids+7*cry-4*fold)))
        for j in range(4):
            beat=effort*sin(phase-.518*j)
            elev=(lead*[1,.047,-.16,-.136][j]+beat*[1,.493,.377,.206][j]+
                  fold*[13,4,-8,-4][j]-ache*s*[21,12,6,4][j])
            rake=fold*[39,19,12,7][j]+(.13*effort*(1+cos(phase-.32*j)) if j<2 else 0)
            put('spar_'+k+str(j),r=(.11*beat-.154*lead,s*rake,s*elev),
                s=(.923,1,1) if not j else 1)
        for group,count in [('flight_',13),('fan_',12)]:
            for j in range(count):
                q=j/12
                lag=phase-1.42*q-(.13 if group=='fan_' else .352)
                flutter=sin(lag-.72)*effort*.216+2.6*m*sin(2*lag+q)
                rake=(q-.4)*(-11*splay+7*fold)
                freeze=ease((vanish-.32*(1-q))/.6)
                put(group+k+str(j),r=(flutter+6*brake-3*fold+freeze*27,s*rake,s*flutter*.361),
                    s=(1,1,(1-.187*fold+.055*splay)*(1-.83*freeze)))
        path=PATHS[k]
        for j in range(9):
            lag=p-.771*j-s*.208
            # The first joints follow the keel. The last joints trail the turn.
            ax=(sin(lag)+.324*sin(2*lag))*m*5.2+1.47*w*(j+1)/9
            ax+=fold*(-5 if j<3 else 1.21)+(brake*5.31 if j<3 else 0)
            ay=4.8*m*sin(lag+.737)+drag*.38+fold*[2,6,11,12,6,-6,-10,-14,-4][j]*.82
            az=s*m*4.32*sin(lag*2)+1.62*w
            put('train_'+k+str(j),r=(ax+15*vanish,ay-s*vanish*10,az+12*vanish*s))
        tip=sub(path[-1],path[-2])
        for j in reversed(range(9)):
            tip=at(f['train_'+k+str(j)],tip)
        tip=at(f['body'],tip)
        for j in range(ICE//2):
            # Each speck leaves the light at a different point in its cycle.
            i=j*2+(s>0)
            theta=TAU*(j*.618033989+.098*s)+p
            rad=1.48+3.467*(j%4)/3+1.527*gust
            behind=(j/14)*(9+6*gust)
            mist=(tip[0]+sin(theta)*rad+behind*.68,tip[1]+cos(theta)*rad-behind*.123,tip[2]-behind)
            theta+=s*vanish*2.7
            mist=lerp(mist,(x+sin(theta)*17,y+cos(theta*2)*11,z+cos(theta)*19),vanish)
            size=(.32+.09*(i%4))*(.2+.8*(.5+.5*cos(theta+1.9)))+.123*gust+.38*vanish
            put('flake_'+str(i),(mist[0],max(.872,mist[1]),mist[2]),(0,7*w,16*sin(theta)),size)
    return {k:[round(float(a),6)for a in x]for k,x in f.items()}

def clips(model):
    return {k:dict(fps=FPS,loop=k in LOOPS,frames=[pose(model,k,i/n) for i in range(n+1)])for k,n in LENGTHS.items()}
