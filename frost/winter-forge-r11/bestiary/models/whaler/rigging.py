"""Root space control rig for anchored boots, grip, loops and a live leader."""
from sculpt import *
def clamp(v):return min(1,max(0,v))
def ease(t,a,b):
    v=clamp((t-a)/(b-a))
    return v*v*(3-2*v)
def gate(t,a,b,c,d):return ease(t,a,b)-ease(t,c,d)
def peak(t,a,b,c):return gate(t,a,b,b,c)
def at(frame,v=ZERO):
    return add(frame[:3],turn(axis(frame[3:6]),tuple(x*y for x,y in zip(v,frame[6:]))))
def trace(a,b,base=1,dir=1,twist=0,diam=1):
    x,y,z=mul(sub(b,a),dir)
    return (*a,degrees(atan2(z,hypot(x,y))),twist,degrees(atan2(-x,y)),diam,length((x,y,z))/base,diam)
def sleeve(a,b,twist):
    # Choose the forearm's forward axis first. A hanging-sleeve rig would
    # roll over as soon as the fist crosses the elbow's height.
    v=sub(b,a)
    x,y,z=turn(axis((0,0,-twist)),v)
    return (*a,-degrees(atan2(hypot(x,z),-y)),degrees(atan2(x,z)),twist,.943,length(v)/9.731,.943)
def plant(model,k,toe,roll,bend):
    a=axis(roll)
    bone=next(j for j in model.bones if j.key==k)
    if not hasattr(bone,'bottom'):
        bone.bottom=np.unique([v for g in bone.faces for v in g.ps if v[1]<-.1],axis=0).T
    return (toe[0],.004+bend-float((np.array(a)[1]@bone.bottom).min()),toe[2])
def setup(model):
    return {b.key:(*b.org,*b.rot,1,1,1) for b in model.bones}
def put(f,k,o=None,r=None,s=None):
    old=f[k]
    f[k]=(*(o if o is not None else old[:3]),*(r if r is not None else old[3:6]),
        *(old[6:] if s is None else (s,s,s) if np.isscalar(s) else s))
def finish(f):
    return {k:[round(float(a),6)for a in x]for k,x in f.items()}
def rig(model,f,hip,hiprot,torso,head,feet,knees,elbows,left,lrot,right,rrot,hook,hrot,
        open_fist=0,taut=0,wave=0,swell=0,wind=0,reel=0,slack=0):
    put(f,'hips',hip,hiprot)
    put(f,'chest',hip,torso)
    put(f,'head',r=head)
    put(f,'harpoon',hook,hrot)
    put(f,'fist_L',left,lrot)
    put(f,'fist_R',right,rrot)
    for i,k in enumerate(['L','R']):
        s=2*i-1
        a,b,h=feet[i]
        foot=plant(model,'boot_'+k,a,b,h)
        put(f,'boot_'+k,foot,b)
        joint=at(f['hips'],(s*4.087,-.542,.1))
        f['thigh_'+k]=trace(joint,knees[i],13.41,-1,s*9)
        f['shin_'+k]=trace(knees[i],foot,13.934,-1,b[1]*.77)
        socket=at(f['chest'],(s*9.24,11.714,.84))
        f['upper_'+k]=trace(socket,elbows[i],9.061,-1,8*s,.976)
        wrist=at(f['fist_'+k],(0,.162,-1.89))
        f['sleeve_'+k]=sleeve(elbows[i],wrist,13.43*s)
    for i in range(4):put(f,'finger_L'+str(i),r=(open_fist*(79-i*5),0,open_fist*(12-8*i)))
    put(f,'thumb_L',r=(-29*open_fist,0,31*open_fist))
    start=at(f['harpoon'],BUTT)
    end=at(f['fist_R'],BELAY)
    # The paid-out rope bows downstream. Its first and last nodes remain
    # attached even during the release and the return catch.
    sag=(1-taut)*(7.949+.893*swell+slack)+.38
    path=[]
    for i in range(LEADR+1):
        u=i/LEADR
        arc=4*u*(1-u)
        path.append(add(lerp(start,end,u),((1-taut)*(-1.179+wind*.792)*sin(tau*u),-sag*arc,
                    ((4.492+.672*wave)*arc+(.813*swell+1.141)*sin(tau*u))*(1-.846*taut))))
    for j in range(LEADR):
        f['line_'+str(j)]=trace(path[j],path[j+1])
    for j in range(3):
        q=1.09-reel*(.62+.115*j)
        put(f,'coil_'+str(j),add(end,((j-1)*.477,-.03*j,(j-1)*.593)),
                (j*7-12+7*swell,j*26-28+4*wave,-12+10*j+13*wave-17*reel),(q,q,q))
    for j in range(7):
        name='tail_'+str(j)
        put(f,name,r=add(f[name][3:6],(6*wave+4*swell+14*wind,3*wave+5*swell,
            -12*wind+(6+2*sin(1.7*j))*swell+wave*6*cos(j*.876))))
    # The oilskin rides up with the leading knee. Its far hem drifts
    # independently, but the flap over the knee cannot fold through the leg.
    for j,k in ((7,'R'),(8,'L')):
        n='tail_'+str(j)
        leg=f['thigh_'+k]
        r=leg[3:6]
        bend=ease(-r[0],8,67)
        above=.96+6.068*bend
        span=(13.21-above)*leg[7]
        rise=at(leg,(0,-above,5.15+.472*bend))
        off=(swell*3-wave*1.41,1.641*wave,2.216*swell)
        put(f,n,rise,add(r,off),(.962 if j==7 else 1.471,span/(9.277 if j==7 else 10.557),.812))
    put(f,'float',r=(4+12*wave-6*wind,8+14*swell,-16+12*swell-9*wave-19*wind))
    put(f,'hawser',r=(4*wave-3,6+3*swell,-18+2*wave))
    for j in range(3):
        put(f,'kelp_'+str(j),r=(-6+6.6*wave-11*wind,2*swell,3*swell+4*wave*(j-1)-3*wind))
        for i in range(3):
            n='frond_'+str(j*3+i)
            put(f,n,r=(6.3*swell-5.7*wind,3.8*wave,8.3*swell+3*wave*sin(i+j)-4*wind))
    return finish(f)
