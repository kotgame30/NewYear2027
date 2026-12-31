"""Two-link inverse kinematics with a separately articulated ice point.
All leg goals and the support polygon are expressed in the initial ground frame.
The rig keeps every segment at its sculpted length."""
from sculpt import *

UP=np.array([0.,HEIGHT,0.])
BASE=np.array(axis((0,YAW,0)))
def euler(a):
    return tuple(map(degrees,[atan2(a[2,1],a[2,2]),asin(np.clip(-a[2,0],-1,1)),atan2(a[1,0],a[0,0])]))
def norm(a):return sqrt(a@a)
def direction(a):return a/norm(a)
def rotate(a,b):
    # Shortest swing, without a change of axial roll.
    a=direction(a);b=direction(b)
    x,y,z=a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]
    k=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    return np.eye(3)+k+(k@k)/(1+a@b)
def plant(model,put,k,local,claw,twist,stats=None):
    hip,knee,toe,_,w=LEGS[k]
    v=np.array(sub(knee,hip))
    c=model.by['claw_'+k]
    shin=np.array(add(c.org,turn(axis(claw),c.tip)))
    target=local-hip
    a,b,d=norm(v),norm(shin),norm(target)
    if stats is not None:stats.append((k,d-abs(a-b),a+b-d))
    dist=min(a+b-.00001,max(abs(a-b)+.00001,d))
    n=direction(target)
    midp=(a*a+dist*dist-b*b)/(2*dist)
    r=rotate(np.array(sub(toe,hip)),target)
    bend=r@v
    pole=direction(bend-n*(bend@n))
    if twist:
        pole=cos(twist)*pole+sin(twist)*np.cross(n,pole)
    ankle=midp*n+sqrt(max(0,a*a-midp*midp))*pole
    upper=rotate(v,ankle)
    lower=rotate(shin,n*dist-ankle)
    put('coxa_'+k,r=euler(upper))
    put('tibia_'+k,r=euler(upper.T@lower))
    put('claw_'+k,r=claw)
