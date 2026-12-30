"""Clockwork harlequin. Twin crescent blades and reversible eclipse lantern."""
from .kit import *
aub='3b244b'
night='2d213f'
vio='502e60'
wine='8a2d4d'
maroon='671d3b'
pearl='f2dac8'
pin=metal('c7873c')
bone=bark('ae775b')
silveredge=metal('c1b6d6')
def joint(b,pos,w=1.9):
    b.box(umber,pos,(w,w,w),b=.31)
    for s,k in sides:
        b.box(pin,add(pos,(0,0,w*s*.48)),(w*.82,w*.82,w*.26))
        b.box(bronze,add(pos,(0,0,w*s*.64)),(w*.39,w*.39,w*.23),(0,0,45))
def theatre(h):
    h.box(night,(0,.57,-.61),(8.58,8.48,7.23),b=.89)
    h.box('201620',(0,-.59,2.38),(7.81,6.41,1.87),b=.42)
    for s,k in sides:
        mat='322736' if s<0 else pearl
        outline=[(0,-5.26),(s*2.5,-4.28),(s*3.67,-2.62),(s*3.81,3.54),(0,3.56)]
        h.prism(mat,outline,3.77,1.28)
        h.prism('130f1b',[(s*2.97,.07),(s*2.39,.77),(s*1.67,.95),(s*.9,.77),(s*.55,0)],4.49,.22)
        h.box(amber,(s*1.46,.21,4.66),(.41,.44,.17))
        h.prism('110b16',[(0,-2.44),(s*1.51,-2.2),(s*2.6,-1.23),(s*1.98,-2.65),(s*.88,-3.3),(0,-3.44)],4.5,.16)
        h.box(aub,(s*4.31,1.97,.83),(1.15,5.08,5.11))
        h.box(pin,(s*4.68,1.37,3.19),(.42,5.67,1.14))
        h.box(pin,(s*4.71,-.86,3.35),(1,1.06,1.21))
        drop=h.bone('ear'+k,(s*4.71,-1.2,3.35))
        drop.box(umber,(0,-.72,0),(.32,1.46,.33))
        drop.box(gilt,(0,-1.76,0),(.72,1.1,.71))
        h.box(wine if s<0 else maroon,(s*2.52,4.79,-.26),(5.07,2.49,6.53),(0,0,-s*8),.51)
        h.box(embossed,(s*2.29,3.91,3.43),(4.59,.66,1.32),(0,0,0))
        plume_snow(h,(s*2.42,6.11,-.97),(3.78,.53,5.83),3,s+2)
    h.beam(maroon,(-3,4.5,-1),(-6.47,2.44,-1.66),3.12,3,.68)
    h.beam(wine,(-6.47,3,-1.66),(-6.94,-1.75,-1.65),2.21,2.23,.57)
    h.box(gilt,(-6.9,-1.68,-1.64),(1.54,.94,1.69))
    tassel(h.bone('fringe',(-6.86,-1.71,-1.66)),embossed,umber,(0,0,0),2.28,.96)
    stalk=h.bone('stalk',(-2.51,5.1,-.53))
    pts=[(0,0,0),(0,2.84,0),(2.64,5.72,0),(6,6.11,0),(9.7,6.21,0)]
    stalk.line(wood,pts,1,1.42)
    for j,p in enumerate(pts[1:]):
        stalk.box(gilt,p,(1.46+j*.14,1.5+j*.21,1.7),b=.24)
        if j:stalk.box(snow,add(p,(-1,.9+j*.03,0)),(3.42,.51,1.57),(0,0,j))
    sun=stalk.bone('sun',(9.7,5.21,0))
    sun.box(umber,(0,-.68,0),(.44,1.55,.61))
    sun.hoop(gilt,(0,-3.84,0),2.75,.34,1,n=20)
    circle(sun,hot('ffbe4d'),(0,-3.84,0),5.51,.85,n=20)
    circle(sun,hot('ffe7a4'),(0,-3.84,.46),5.21,.17,n=20)
    circle(sun,'231c31',(-.49,-3.83,.64),4.77,.35,n=20)
    sun.hoop(hot('ffbb43',1,.26),(0,-3.84,0),2.93,.84,.83,n=20)
embossed=metal('e8a451')
def knives(parent,s,k):
    moon=s<0
    m=silveredge if moon else gilt
    core=hot('c076ff')if moon else hot('fff08a')
    base=night if moon else brass
    g=parent.bone('knife'+k,(0,0,.4))
    g.beam(umber,(-2.41*s,-1.62,0),(2.18*s,1.33,0),1.16,.98)
    guard=(2.18*s,1.33,0)
    if moon:
        g.beam(m,(-1.28,-1.01,0),(-3.16,3.55,0),.82,.94)
        for t in (1,-1):g.box(m,(-2.18-t*.91,1.36+t*2.39,0),(1.63,.69,1.27),(0,0,21))
        g.hoop(m,(2.43,-1.91,0),1.45,.49,.79,n=11,start=-1.98,arc=3.71)
    else:
        for i in range(8):
            t=i*tau/8
            g.beam(gilt,guard,add(guard,(cos(t)*2.8,sin(t)*2.8,0)),.72,.66,.46)
        g.box(brass,guard,(2.62,2.52,1.7),b=.32)
        g.box(amber,add(guard,(0,0,1.09)),(1.64,1.64,.78),b=.27)
        g.box(white,add(guard,(0,0,1.53)),(.71,.71,.22))
        g.box(pin,(-2.42,-1.74,0),(1.36,1.11,1.5),(0,0,36))
    # Distinct offset scimitars. Outer edge and ridge meet at a common tip.
    edge=g.bone('edge'+k)
    points=[(2.33,1.14,1.23),(5.24,2.38,1.46),(8,4,1.91),(10.36,6.17,2.26),(11.95,8.48,2.19),(12.48,11,1.81),(12.23,13.3,.73),(11.56,14.5,.04)]
    for j in range(len(points)-1):
        x,y,w=points[j];X,Y,W=points[j+1]
        a=(s*x,y,0);d=(s*X,Y,0)
        t=max(0,(j-1)/5)*1.46
        u=min(1,j/5)*1.46
        q=(s*(x+w*sin(t)),y-w*cos(t),0);p=(s*(X+W*sin(u)),Y-W*cos(u),0)
        g.prism(base,[v[:2]for v in [a,q,p,d]],0,.65)
        for z in [-.42,.42]:
            g.prism(m,[v[:2]for v in [q,p,lerp(d,p,.57),lerp(a,q,.57)]],z,.27)
        edge.beam(core,q,p,.26,1.03)
        edge.beam(hot('a345ee'if moon else'ffb820',1,.26),q,p,.87,1.41)
    edge.star(core,(s*12.94,10.52,.46),1.48)
    arc=g.bone('arc'+k)
    trail(arc,hot('c863ff'if moon else'ffb72c',1,.43),16.05,18.51,134 if moon else 46,-s*83)
def make():
    r=Rig('dancer')
    hips=r.root.bone('hips',(0,26.24,0))
    hips.loft(night,[(-4,8.21,6),(.2,7.88,6.47),(2,6,5.1)])
    torso=hips.bone('chest')
    torso.loft(aub,[(0,6.74,5.65),(4.25,7.94,6.83),(10.1,11.44,7.83),(13.1,10.6,6.52)],square=.54)
    for s,k in sides:
        for j in range(3):
            y=3.43+3.46*j
            if (s+j)%2 and j==1:continue
            for x in ([s*2.51] if j!=1 else [0]):
                if s<0 and x==0:continue
                torso.prism(pin,[(x,y+1.93),(x+1.29,y),(x,y-1.95),(x-1.29,y)],3.3+j*.24,.39)
        for j in range(3):
            y=1.89+3.59*j
            torso.prism(embossed,[(s*1.25,y-1.78),(s*2.61,y),(s*1.25,y+1.78),(0,y)],3.26+j*.24,.35)
        torso.beam(pin,(s*2.69,.75,2.76),(s*4.04,12,3.33),.47,.56)
    for j in range(3):
        torso.box(maroon,(2.6+j*.49,3.75+j*3,3.59+j*.16),(1.59,3.51,.59),(0,0,-8))
        torso.box(gilt,(2.68+j*.46,3.84+j*3,4.04+j*.16),(1.19,1.19,.67),b=.21)
    # Pleated linen ruff.
    torso.box(umber,(0,14.21,0),(4.62,6.01,4.66))
    for j in range(22):
        a=tau*j/22
        torso.box(pearl if j%2 else 'dec5b7',(sin(a)*4.17,14.47,cos(a)*4.17),(1.43,2.28,5.47),(-12,degrees(a),0),.15)
    theatre(torso.bone('head',(0,21.14,.36),(-5,0,9)))
    for s,k in sides:
        arm=torso.bone('arm'+k,(5.62*s,11.2,0),(0,0,s*81))
        joint(arm,ZERO,3)
        arm.beam(bone,(0,0,0),(0,-7.39,0),2.88,2.73,.79,n=8)
        arm.loft(aub,[(-5.4,6.03,6.03),(-4.3,7.62,7.62),(-1.82,6.19,6.21),(.25,3,3)])
        arm.beam(pin,(0,-5.27,0),(0,-4.76,0),6.87,n=8)
        for j in range(4):
            q=tau*j/4
            arm.beam(pin,(cos(q)*1.76,-.44,sin(q)*1.76),(cos(q)*3.49,-4.45,sin(q)*3.49),1.12,.42,1.47,up=(cos(q),0,sin(q)))
        arm.box(snow,(-s*3.47,-4.09,.04),(.44,2.01,3.01))
        elbow=arm.bone('fore'+k,(0,-7.53,0),(-9,0,-s*3))
        joint(elbow,ZERO,2.37)
        elbow.beam(bone,(0,-1,0),(0,-6.62,0),2.97,2.94,.72,n=8)
        elbow.box(gilt,(0,-6.49,0),(3.23,1.39,3.51),b=.26)
        elbow.box(snow,(-s*1.24,-3.95,.49),(.41,2.48,1.58))
        g=elbow.bone('hand'+k,(0,-8.25,.04),(0,0,-s*78))
        hand(g,ink,night,2.82);knives(g,s,k)
        l=hips.bone('thigh'+k,(s*2.27,-1,0),(-11*s,s*15,23*s))
        l.beam(bone,(0,-2,.1),(0,-11.23,.54),4,3.94,.83,n=8)
        l.loft(aub,[(-7.23,7.28,6.45),(-.21,5.74,6.18)],square=.51)
        l.beam(gilt,(0,-7.26,0),(0,-6.75,0),7.48,6.9,n=8)
        for j in range(2):
            for q in (-1,1):
                x=q*1.45;y=-1.57-j*3
                l.prism(pin if j!=(q==s)else vio,[(x-1.4,y),(x,y-1.43),(x+1.39,y),(x,y+1.43)],3.09,.36)
        shin=l.bone('shin'+k,(0,-11.14,.54),(7,0,-s*5))
        joint(shin,ZERO,3.53)
        shin.beam(bone,(0,-1,0),(0,-10.51,-.14),3.37,3.79,.65,n=8)
        shin.box(gilt,(0,-9.69,0),(2.95,1.24,3.43),b=.22)
        foot=shin.bone('foot'+k,(0,-10.69,0),(-4,s*22,s*-18))
        joint(foot,ZERO,2.62)
        foot.beam(umber,(0,-.52,-.65),(0,-4.98,-1.73),1.55,1.48,.65)
        foot.beam(aub,(0,-.01,0),(0,-3.92,2.73),3.33,3.61,1)
        foot.box(night,(0,-4.04,3.11),(3.49,1.98,3.64),b=.3)
        foot.box(pin,(0,-3.12,3.34),(3.59,.49,3.36))
        foot.box(snow,(0,-2.61,3.66),(1.94,.54,1.61))
        tuft(hips,night,(3.86*s,.48,-2.8),6.4,12,11*s,11,1.36)
    hips.loft(wine,[(-1,8.73,7.39),(1.99,8.57,7.38)])
    hips.box(maroon,(0,.57,3.51),(8.86,1.12,1.13),(0,0,-10))
    hips.box(wine,(-3.65,.3,3.73),(2.9,2.9,2.62),(0,0,17),.37)
    for j in range(2):
        sash=hips.bone('sash'+str(j),(-3.62,.26,3.87),(-13-7*j,0,-23-j*34))
        sash.beam(wine,(0,0,0),(0,-10.95,0),2.2,.96,1.71)
        for x in range(-2,3):
            l=(x+4+j)%3*.85
            sash.box(maroon,(x*.72,-10.92-l*.5,.1),(.72,.76+l,.79))
        sash.box('d58b7e',(0,-9.33,.53),(3.33,.61,.36))
        sash.box('d58b7e',(0,-8.93,.55),(1.02,1.54,.43))
    return r
