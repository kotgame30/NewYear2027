"""A walking belfry. The resonator is hollow; the clapper has free travel."""
from .kit import *
oak_dark=bark('67412e')
beam=bark('4b3027')
edge=metal('8c6a51')
rust=metal('654a43')
ironwork=metal('493b3c')
bronz=metal('936039')
patina=metal('93714a')
highlight=metal('d39a50')
emb=metal('d9993e')
fabric='f1d8bd'
def cross_mark(b,p,l,m=emb,angle=0):
    b.box(m,p,(l,l*.29,.39),(0,0,angle))
    b.box(m,add(p,(0,0,.03)),(l*.29,l,.37),(0,0,angle))
    b.box(gilt,add(p,(0,0,.27)),(l*.24,l*.24,.24),(0,0,45))
def plate(b,p,x,y,m=ironwork,star=True):
    b.box(m,p,(x,y,1.3),b=.31)
    for s,k in sides:
        b.box(edge,add(p,(s*(x-.85)/2,0,.65)),(.79,y,.43))
        b.box(edge,add(p,(0,s*(y-.88)/2,.68)),(x,.82,.43))
        for t in [-1,1]:
            stud(b,bronze, *add(p,((x*.5-1.08)*s,t*(y*.5-1.08),.89)),.7)
    if star:cross_mark(b,add(p,(0,0,.91)),min(x,y)*.62)
def cloth(b,h,w,crossed=True,material=fabric):
    b.box(material,(0,-h/2,0),(w,h,.64))
    for j in [-1,1]:b.box('cf9d58',(j*w*.421,-h/2,.34),(.38,h,.26))
    for j in range(5):
        d=[2.5,1.8,.29,1.52,2][j]
        b.box(material,((j-2)*w*.2,-h-d/2,0),(w*.2,d,.61))
    if crossed:cross_mark(b,(0,-h*.67,.51),w*.73)
def gantry(t):
    for s,k in sides:
        x=16.78*s
        t.box(beam,(x,3,0),(5,17,5.96),b=.37)
        t.box(oak_dark,(x+s*.9,2,2.88),(1.6,14,.62))
        t.box(rust,(x,-3,.03),(6,2.91,7.44),b=.38)
        t.box(ironwork,(s*12.69,-4.88,0),(13,3.8,7.52))
        plume_snow(t,(x,-1.28,1.14),(5.5,.7,5.01),5)
        t.box(beam,(s*8.9,5.41,-1.1),(1.34,8.52,1.24))
        for q in [1.32,8.5]:t.box(ironwork,(s*8.9,q,-1),(2.4,1.65,2.14))
    for j in range(3):
        t.box(beam if j==0 else oak_dark,(0,8.43+j*1.35,0),(46.82,1.31,10.06))
    for s,k in sides:
        x=s*16.8
        t.box(ironwork,(x,9.45,.1),(5.19,5.06,10.7))
        plate(t,(x,9.5,5.6),5.28,5.37,ironwork,False)
        t.box(rust,(x,9.54,6.45),(1.42,1.55,1.27),b=.28)
        plume_snow(t,(s*15.25,12.41,.03),(16.7,1.39,10.45),12,k=='r')
        t.box(snow,(s*17.53,11.86,5.17),(4.87,1.03,1.54))
    for j in range(6):
        w=18.45-j*3.1
        t.box(oak_dark,(0,10.56+1.53*j,4.87),(w,1.6,7.17))
        for s,k in sides:
            t.box(wood,(s*(w*.5-.53),11.09+1.53*j,5),(2.17,1.42,8.4))
            t.box(snow,(s*(w*.5-.66),12.07+1.53*j,4.95),(2.54,.99,8.6))
    t.box(beam,(0,9.45,7),(20.3,1.47,4))
    cross_mark(t,(0,13.69,8.66),4.09,gilt)
def casting(b):
    def shell(m,y,r,h,R,inside=False):
        for j in range(24):
            def tip(j,y,r):return (sin(tau*j/24)*r,y,cos(tau*j/24)*r)
            face=[tip(j,y,r),tip(j+1,y,r),tip(j+1,h,R),tip(j,h,R)]
            n=mid(face);n=(n[0],0,n[2])
            b.face(m,face,mul(n,-1 if inside else 1))
    layers=[(0,20.36,bronz),(2.54,20.12,highlight),(2.95,19.41,bronz),(4.8,18.42,highlight),
            (5.54,18.31,rust),(9.42,16.9,highlight),(10.02,16.72,patina),(16,15.2,bronz),
            (24.5,13.1,highlight),(25.2,13.97,patina),(27.2,13.81,highlight),(27.6,13.4,bronz),
            (29.6,12.42,patina),(31.6,10.25,bronz),(32.4,6.9,bronz)]
    for (a,r,m),(y,R,_)in zip(layers,layers[1:]):shell(m,a,r,y,R)
    shell(rust,0,18.16,18.3,12.5,True)
    b.hoop(emb,(0,.11,0),19.33,2.23,.38,n=24,r=(90,0,0))
    b.loft(ironwork,[(17.9,25.9,25.9),(19,25.4,25.4)],n=16)
    b.loft(bronz,[(31.7,21.5,21.5),(32.46,15,15)],n=16)
    # The band is cast into the bell rather than painted on the front.
    for j in range(24):
        t=(j+.5)*tau/24
        for sign in (-1,1):
            def pos(y,off):
                rad=18.33-.354*(y-5.58)
                return (rad*sin(t+off),y,rad*cos(t+off))
            b.beam(emb,pos(6.36 if j%2 else 8.44,0),pos(8.44 if j%2 else 6.36,sign*.109),.98,.59,up=(sin(t),0,cos(t)))
        if j%3!=0:
            b.box(snow,(13.13*sin(t),27.73,13.13*cos(t)),(3.43,.67,1.45),(0,degrees(t),0))
        if j in (20,21,22,9,10,14,1):
            b.box(snow,(18.85*sin(t),3.94,18.85*cos(t)),(4.97,.94,1.64),(0,degrees(t),0))
    g=b.bone('fissure')
    pts=[(0,8.0,20.44),(3.45,7.86,19.31),(3.6,6.67,19.3),(7.81,6.17,17.92),(8.02,4.76,17.85),
        (11.52,4.41,16.8),(11.74,3.28,16.72),(16.65,2.96,15.34),(16.8,4.37,15.28),
        (20.37,4.1,14.31),(20.66,2.84,14.28),(24.14,2.71,13.4)]
    path=[(x,y,sqrt(rad*rad-x*x))for y,x,rad in pts]
    b.line(bronze,path,1.28,.97)
    g.line(amber,[add(p,(.09,0,.56))for p in path],.67,.43)
    g.line(hot('fff09c',1,.84),[add(p,(.1,0,.81))for p in path],.22,.13)
    for j in (0,4,8):
        g.box(hot('ffae31',1,.32),add(path[j],(0,0,.74)),(1.48,1.52,1.42))
    c=b.bone('tongue',(0,16.14,0))
    c.beam(brass,(0,3,0),(0,-18.95,0),3.12,n=8)
    c.loft(metal('c07423'),[(-23.19,3.66,3.66),(-21.7,6.77,6.77),(-19.1,6.77,6.77),(-17.22,3.3,3.3)])
    c.beam(hot('ffab26',.63),(0,-21.24,0),(0,-19.35,0),6.83,n=8)
def hammer(g):
    m=g.bone('hammer',(0,0,.1))
    m.beam(wood,(-12,0,0),(3.86,0,0),2.72,n=8)
    for x in [-7,-3.15,3.43]:m.beam(bronze,(x-.54,0,0),(x+.54,0,0),3.4,n=8)
    m.box(ironwork,(-12,0,0),(7.66,9.75,7.06),b=.57)
    for s,k in sides:
        m.box(edge,(-12,s*4.4,0),(8.53,1.14,7.75),b=.32)
        m.box(emb,(-12,s*4.8,0),(8.62,.46,7.84))
    plate(m,(-12,0,3.53),7.51,7.66)
    plume_snow(m,(-12,5.42,0),(7.48,1.14,6.98),8)
    m.box(rust,(-12,6.31,0),(2.54,1.18,2.64))
    m.box(snow,(-12,7,0),(2.43,.56,2.45))
    aura=m.bone('hammerlight')
    cross_mark(aura,(-12,0,4.82),4.69,amber)
    for j in range(3):stud(aura,hot('fff695',.97,.85),-16+j*1.76,3.4+j*1.5,2,.74)
def make():
    r=Rig('bell')
    hips=r.root.bone('hips',(0,20,0))
    hips.box(ironwork,(0,.61,0),(24,6.41,8.04),b=1.1)
    t=hips.bone('chest',(0,31.22,0));gantry(t)
    b=t.bone('bell',(0,-.12,0))
    casing=b.bone('rim',(0,-32,0));casting(casing)
    for s,k in sides:
        x=9*s
        leg=hips.bone('thigh'+k,(x,.66,0),(-6*s,s*8,6*s))
        leg.box(ironwork,(0,-4.65,.53),(7.57,10.14,7.24),b=.81)
        leg.box(emb,(0,-6.2,4.32),(3.1,6.5,.95))
        leg.box(ironwork,(0,-2.36,0),(8.24,3.01,8.5),b=.64)
        shin=leg.bone('shin'+k,(0,-8.87,.57))
        shin.loft(ironwork,[(-9.01,10,10),(-1.83,8.57,8.16),(.3,8.93,8.5)],square=.38)
        shin.box(rust,(0,-2.06,0),(9.55,2.74,9.74),b=.35)
        shin.box(edge,(0,-2.1,4.9),(2,1.94,.39))
        plume_snow(shin,(1.6*s,-.69,3.98),(5,.94,2.1),5)
        foot=shin.bone('foot'+k,(0,-8.56,-.1))
        foot.box(ironwork,(0,-.27,1),(10.91,5.4,13.17),b=.81)
        for q in (-1,0,1):
            foot.box(rust,(3.51*q,-.36,6.71),(3.35,4.93,4.21),b=.32)
        plume_snow(foot,(-1,2.1,5.83),(7.57,.79,4.4),7)
        # Suspended stole
        t.box(ironwork,(x,1.1,8.6),(5.61,2.02,9.55),b=.49)
        t.box(fabric,(x,2.04,9.66),(4.92,1.59,8.69),b=.43)
        cloth(t.bone('stole'+k,(x,2.16,13.31),(-12,s*14,-s*4)),14.61,4.83)
        a=t.bone('arm'+k,(s*17.05,-5,.93),(-4,s*6,s*17))
        a.box(ironwork,(0,-7.63,0),(7.41,14.54,7.25),b=.67)
        a.box(edge,(0,-9,0),(7.74,3.89,7.67))
        a.box(ironwork,(0,-2,.3),(12.47,9.46,11.22),b=.67)
        plate(a,(0,-2,5.82),12.81,9.6)
        plume_snow(a,(0,2.91,.37),(12.1,.94,11.1),9,s+4)
        cloth(a.bone('tape'+k,(0,-6.67,5.65),(-14,0,-s*6)),9.46,2.64,False)
        cloth(a.bone('gold'+k,(s*2.16,-6.67,5.32),(-11,0,s*7)),7.35,2.04,False,'daa346')
        f=a.bone('fore'+k,(0,-12.49,0),(-13-7*(s<0),0,-s*6))
        f.box(ironwork,(0,-5,0),(7.54,9.51,7.54),b=.68)
        f.box(rust,(0,-3.32,0),(9.96,2.27,9.91),b=.43)
        plate(f,(0,-6.43,3.88),7.51,6.29,ironwork,False)
        plume_snow(f,(s*1.96,-2.14,-1.41),(4.43,.64,6.58),6)
        handpiece=f.bone('hand'+k,(0,-10.9,.61))
        if s<0:
            hand(handpiece,ironwork,rust,5.9);hammer(handpiece)
        else:
            handpiece.box(ironwork,(0,-1.7,.1),(6.58,5.1,5.2),b=.53)
            for x1 in [-2.06,0,2.06]:
                handpiece.box(rust,(x1,-4.61,.43),(1.86,4.81,3.14),(-6,0,0),.33)
                handpiece.box(ironwork,(x1,-6.45,1.54),(1.86,2.52,2.31),(-28,0,0),.34)
            handpiece.box(rust,(-3.64,-2.62,2.2),(2.27,3.84,3.01),(0,0,-26),.36)
    head=t.bone('head',(0,4.42,2.11))
    head.loft(ironwork,[(-4.47,11,10),(.29,10.27,10.32),(3,9.5,9.56),(6,4.2,6)],square=.58)
    head.box('20171a',(0,-.15,4.51),(7.69,2.5,1.55))
    head.box(edge,(0,1.41,4.95),(8.74,.94,1.54))
    for x in (-1.37,1.37):head.box(amber,(x,-.12,5.39),(.92,.97,.45))
    head.box(rust,(0,-2.87,5.23),(7.17,3.28,1))
    for j in range(4):head.box('221b1d',((j-1.5)*1.59,-2.74,5.81),(.69,2.07,.26))
    head.beam(edge,(0,1.42,5.22),(0,5.43,3),1.2,.92)
    guard=hips.bone('shield')
    for s,k in sides:
        for j in range(3):
            guard.hoop(hot('ffd45c',1,.48 if j==0 else .24),(0,5+7*j,0),22.46-j*1.9,.43,.45,16,(90,0,0),1,j*.42+s*pi*.5,2.58)
    return r
