"""Klepka. Travelling kiln, tool apron and a two-handed stone setter."""
from .kit import *
black='28212b'
soot='322837'
coal=metal('4b3638')
pewter=metal('745452')
pipe=metal('392d37')
hair='d5bcaf'
pale='f3e0c8'
copper=metal('c06c38')
ironband=metal('55424a')
pocket=bark('a64730')
apron='803424'
scar='87312e'
crystals=['ec0d37','af3af5','10c476']
def stone_set(b,center,m,size):
    # Stepped octagonal bezel with a clipped, faceted crystalline core
    x,y,z=center
    def octagon(offset,rad):
        return [(x+cos((i+.5)*tau/8)*size*rad,y+sin((i+.5)*tau/8)*size*rad,z+size*offset)for i in range(8)]
    b.solid(brass,[octagon(0,1.34),octagon(.35,1.34),octagon(.5,1.17)])
    b.hoop(gilt,(x,y,z+.48*size),1.12*size,.19*size,.26*size,8,start=pi/8)
    b.solid(m,[octagon(.51,1.04),octagon(.68,.97),octagon(1.03,.56)])
    b.box(hot('fff6b8',1,.84),(x-size*.41,y+size*.46,z+size*.98),(.37*size,.27*size,.39*size),(0,0,37))
def goggles(h):
    h.box(strap,(0,4.35,1.51),(16.76,1.77,10.21),b=.38)
    h.box(umber,(0,5.21,6.53),(4.13,1.11,1.19))
    for s,k in sides:
        g=h.bone('goggle'+k,(s*3.48,5,6.29),(-31,s*9,-s*6))
        g.box(coal,ZERO,(5.81,4.03,1.9),b=.49)
        g.box(metal('3a5369'),(0,0,1.1),(4.16,2.38,.6))
        for t in [-1,1]:
            g.box(copper,(0,t*1.49,1.18),(5.01,.71,1.02))
            g.box(copper,(2.3*t,0,1.18),(.74,3.09,1.02))
            g.box(gilt,(2.1*t,1.43,1.6),(.62,.67,.42),(0,0,43))
        g.box(ice('b7edff',.5),(-1,.37,1.46),(1.07,.59,.19),(0,0,12))
        g.box(ice('83b2c7',.47),(.94,-.63,1.47),(.56,.95,.17))
        plume_snow(g,(0,1.93,.74),(4.87,.48,1.68),3,s)
def head(h):
    h.loft(hair,[(-5.71,10.32,9.23,1),(-3.42,16.33,12.58,.59),(1.21,16.78,13.71),(5.45,12.45,11.86),(6.13,11.26,9.67)],square=.49)
    for s,k in sides:
        e=h.bone('ear'+k,(6.34*s,4.98,0),(0,0,-s*21))
        circle(e,soot,(0,1.43,.67),5.36,2.36,n=8)
        circle(e,'b16a62',(0,1.48,1.9),3.12,.34,n=8)
        plume_snow(e,(0,3.98,.61),(3.17,.54,2.34),4,s+4)
        for i in range(3):tuft(h,[hair,pale,hair][i],(6.51*s,2.06-i*1.4,2.47),3.41,4.33,s*(64-i*11),2,3.69)
        h.prism(soot,[(s*.74,.54),(s*2.14,4.47),(s*5.42,4.44),(s*6,.53),(s*4.85,-1.49),(s*1.62,-2.61)],6.41,1.02)
        h.box('1e171e',(s*3.31,.1,6.87),(3.7,1.81,.68))
        h.box(pale,(s*3.22,.21,7.13),(2.93,1.51,.79))
        eye=h.bone('eye'+k,(s*2.81,.29,7.49))
        eye.box('291b21',ZERO,(1.27,1.42,.37))
        eye.box(white,(s*.27,.21,.23),(.39,.39,.2))
        h.beam(black,(s*1.22,.61,7.71),(s*5.73,2.24,6.88),.65,.88,1.57)
        h.box(hair,(s*4.74,-2.02,6.01),(4.57,1.26,2.18),(0,6*s,9*s))
        h.box(pale,(s*2.32,-2.41,7.76),(4.68,2.38,3.26),(-3,12*s,4*s),.61)
        for i in range(3):
            h.line(pale,[(s*3.3,-1.93-i*.59,8.92),(s*5.75,-1.3-i*.82,9.44),(s*(9.26-i*.65),-1-i*1.2,9.73)],.21,.17)
    h.box(pale,(0,-1.46,7.79),(5.24,3.86,5.58),(-13,0,0),b=.46)
    h.box('211a25',(0,-1.83,10.61),(3.53,1.93,1.33),b=.32)
    h.box(black,(0,-2.62,10.56),(1.8,1.16,1.16))
    h.box(hair,(0,-4.16,7.93),(6.2,1.77,3.96),b=.41)
    h.line('24151a',[(-4.22,-2.6,8.29),(-3.92,-3.78,9.21),(-2.87,-4.13,9.8),(0,-3.79,10.11),(2.91,-3.77,9.53)],.39,.31)
    h.prism('261c21',[(-4.05,-2.97),(-1.07,-3.93),(-3.19,-4.27),(-3.91,-3.98)],9.61,.39)
    h.prism(snow,[(-3.8,-3.26),(-2.71,-3.61),(-3.27,-3.99),(-3.62,-3.87)],9.87,.27)
    h.line(scar,[(-5.81,-.37,6.38),(-6.87,-1.85,6.58),(-7.23,-3.02,5.91)],.31,.37)
    h.box(scar,(-6.61,-1.48,6.74),(.98,.22,.38),(0,0,-19))
    goggles(h)
def furnace(c):
    fire=c.bone('kiln',(9.91,15.93,-10.07),(-6,-22,-9))
    for s,k in sides:
        fire.beam(strap,(-10.2,6*s,5.3),(1.3,6*s,5.71),2.78,1.98)
    fire.box(ironband,ZERO,(16.1,19.71,11.37),b=.67)
    red=[bark('7f3026'),bark('993429'),bark('b94b32'),bark('6e2d27')]
    for j in range(7):
        y=-7.76+j*2.81
        for i in range(4):
            fire.box(red[(j*3+i*5)%4],(-6.02+4.02*i,y,-5.69),(3.83,2.67,.67))
            fire.box(red[(i*3+j)%4],(8.11,y,-4.2+2.76*i),(.71,2.67,2.61))
        fire.box(red[(j+1)%4],(0,y,5.68),(15.81,2.73,.63))
    for s,k in sides:
        fire.box(pipe,(0,7.23*s,0),(18.33,2.27,13.31),b=.41)
        for t in [-1,1]:
            fire.box(ironband,(t*7.9,0,s*5.72),(1.63,19.13,1.37),b=.24)
            fire.box(ironband,(s*8.01,t*7.29,5.94),(2.33,2.73,2.04))
            stud(fire,gilt,s*8.03,t*7.35,7.08,.94)
            fire.box(brass,(9.27,t*7.21,s*4.98),(.59,.87,.94))
    fire.box(hot('ee5321'),(8.67,0,0),(.72,7.31,7.86))
    fire.box(hot('f96217'),(0,0,-6.11),(8.33,7.91,.73))
    grate=fire.bone('fire')
    for j in range(5):
        h=[3.04,5.62,4.94,5.81,3.77][j]
        grate.box(hot('ffca42'),(9.03,h*.5-3.52,-3+j*1.51),(.46,h,1.42))
        grate.box(amber,(-3+j*1.51,h*.5-3.57,-6.51),(1.33,h,.41))
    for s,k in sides:
        fire.box(coal,(9.16,3.81*s,0),(1.09,.96,8.62))
        fire.box(coal,(0,3.81*s,-6.58),(9.61,1.1,.94))
    for j in range(-2,3):
        fire.box(pipe,(9.37,0,j*1.95),(.81,7.21,.63))
        fire.box(pipe,(j*2.02,0,-6.89),(.61,7.31,.73))
    plume_snow(fire,(0,10.67,0),(16.71,.88,11.78),13,18)
    fire.box(ironband,(3.81,16,0),(4.28,12.19,4.29))
    for j in range(4):
        fire.box(red[j],(3.81,11.61+j*2.38,0),(4.53,2.21,4.54))
    fire.box(pipe,(3.81,21.64,0),(6,2.31,5.95),b=.43)
    plume_snow(fire,(3.81,22.94,0),(5.96,.79,5.82),5)
    fire.box(ink,(3.81,23.32,0),(3.63,.32,3.61))
    for j in range(3):
        smoke=fire.bone('puff'+str(j),(3.81,23.24,0))
        smoke.box(silk('ded9e3',.49),ZERO,(2,2,2),(0,28*j,0))
        smoke.box(hot('ff9c34',1,.85),(-1.69,.13,1.11),(.37,.45,.43))
        smoke.box(hot('ffdb69',1,.98),(1.47,.86,-1),(.41,.36,.33))
def mallet(h):
    h.beam(wood,(-25,0,0),(17.36,0,0),3.12,n=8)
    for j in range(10):
        x=-9.16+j*1.93
        h.beam(pocket if j%2 else scar,(x-.69,0,0),(x+.69,0,0),3.33,n=8,twist=8)
    for x in [-18.38,-16.92,7.77,16.56]:
        h.beam(coal,(x-1.11,0,0),(x+1.12,0,0),4.72,n=8)
        h.beam(copper,(x-.66,0,0),(x+.63,0,0),4.81,n=8)
        stud(h,gilt,x,0,2.44,1.15)
    h.box(coal,(-24,0,0),(10.46,15.77,10.06),b=.87)
    for s,k in sides:
        h.box(pewter,(-24,s*6.92,0),(10.92,2.16,10.45),b=.34)
        for t in [-1,1]:
            h.box(ironband,(-24+s*4.44,0,4.93),(1.43,15.31,.86))
            h.box(copper,(-24+s*3.59,t*6.08,5.51),(1.14,1.12,.91),b=.18)
            h.box(brass,(-29.35,t*5.57,s*3.46),(.92,1.17,1.26),b=.18)
    h.beam(pipe,(-24,7.81,0),(-24,12.41,-.49),7.04,7.19,.47)
    plume_snow(h,(-24,8.06,3.54),(9.61,.71,2.73),5,40)
    gem=h.bone('heart',(-24,0,4.89))
    stone_set(gem,(0,0,.4),white,3.51)
    gem.hoop(hot('fff8b6',1,.67),(0,0,2.27),4.14,.33,.41,n=8)
    gem.box(hot('fff8d5',1,.21),(0,0,3.31),(5.24,5.29,1.36),(0,0,45))
    glint=h.bone('shine',(-24,0,8.46))
    glint.star(white,(-1.36,1.84,.5),2.84)
    glint.box(hot('fffab1',1,.67),(0,0,.54),(2.57,2.52,.46),(0,0,45))
    glint.box(hot('fff1a7',1,.42),(0,0,.11),(4.16,4.11,.41),(0,0,45))
    glint.star(amber,(2.43,-1.37,.37),1.68)
    glint.hoop(hot('fffded',1,.47),(0,0,-.8),4.8,.29,.51,n=8)
    for s,k in sides:
        g=h.bone('hand'+k,(s*12.77,0,.31))
        g.box(coal,(0,-.35,.49),(6.61,5.58,5.43),b=.74)
        for i in range(-1,2):
            g.box(ironband,(i*2.08,.12,2.37),(1.91,4.76,3.05),(14,0,0),.35)
            g.box(pewter,(i*2.08,-1.69,1.94),(1.88,2.09,2.68),b=.35)
        g.box(pewter,(-s*2.36,2.13,1.35),(2.28,2.51,3.31),(0,-s*18,0),.38)
        g.box(snow,(s*1.41,2.27,2.97),(3.3,.51,1.61))
def make():
    r=Rig('smith')
    hips=r.root.bone('hips',(0,14.56,0))
    hips.loft(soot,[(-5,17.92,14.12),(.39,23.01,17.01),(4,20.87,15.66)],square=.46)
    c=hips.bone('chest',(0,3,0))
    c.loft(black,[(-4.4,22,17),(5.11,23,18),(14.6,22.64,17.27),(18.67,16.53,13.12)],square=.55)
    frill(c,[soot,black,'47313b'],(0,18,0),(9.52,6.42),6.21,17,4.63,22,1.44,.0,1.53)
    furnace(c)
    c.box(apron,(0,6.74,8.16),(13.83,10.54,2.37),b=.64)
    c.box(pocket,(0,11.91,9.21),(13.16,.65,.68))
    for j in range(3):
        x=-3.11+j*2.42
        c.box(steel,(x,8.01,9.87),(1,5.26,.77),(0,0,13-5*j))
        c.box(silver,(x-.39,10.12+j*.19,9.91),(2.91 if not j else 1.21,.95+j*.44,.96),(0,0,12-4*j))
    c.box(pocket,(-.27,6.31,9.84),(8.29,3.91,1.56),(0,0,5),.31)
    c.box(leather,(-.27,8.01,10.74),(8.25,.78,.39),(0,0,5))
    c.loft(strap,[(-.61,25.26,20.36),(.12,25.45,20.73),(3.94,25.37,20.69),(4.44,24.93,20.37)],square=.41)
    for i,gem in enumerate([2,0,1]):
        p=((i-1)*4.41,2.04,10.46)
        size=1.81 if i==1 else 1.56
        c.box(coal,p,(size*2.54,size*2.51,1.37),b=.29)
        stone_set(c,add(p,(0,0,.43)),hot(crystals[gem],.81),size)
        c.bone('socket'+str(gem),p).hoop(white,(0,0,1.87),size*1.37,.23,.26,n=8)
    for s,k in sides:
        path=[(s*4.89,3.89,9.39),(s*6.93,13.11,8.43),(s*8.6,18.19,3.01),(s*9,17.37,-4.78),(s*8,6,-9.6)]
        strapline(c,apron,path,2.93,1.41)
        for j in range(4):stud(c,copper,s*(5.2+.63*j),5+j*3,10.01-j*.43,.87)
        buckle(c,(s*6.46,11.43,9.83),3.61,-s*13)
        skirt=hips.bone('skirt'+k,(s*4.93,1.86,5.84),(-14,0,-s*16))
        skirt.box(apron,(0,-3.96,0),(10.3,9.62,3.07),b=.57)
        skirt.box(pocket,(0,-8.13,1.52),(10.26,.97,.86))
        skirt.box('b85b39',(s*1.14,-5.61,1.69),(3.61,3.89,.56),(0,0,-8))
        for t in (-1,1):skirt.box(oak,(-s*2.61,-6.14,1.91),(.47,2.29,.31),(0,0,43*t))
        skirt.box(leather,(s*4.57,-3.57,-4.71),(3.67,9.63,13.64),b=.71)
        thigh=hips.bone('thigh'+k,(s*5.93,-1.38,0),(-s*12,6*s,s*8))
        thigh.box(soot,(0,-3.12,0),(8.92,8.91,9.91),b=.78)
        thigh.box(coal,(0,-5.84,.11),(9.28,1.38,10.23),b=.29)
        l=thigh.bone('shin'+k,(0,-6.01,0),(7,0,-s*5))
        l.box(umber,(0,-2.36,0),(7.79,5.68,8.8),b=.61)
        l.box(pewter,(0,-2.82,0),(8.12,2,9.41),b=.52)
        l.box(ironband,(0,-2.81,4.12),(4.43,2.71,1.74),b=.41)
        plume_snow(l,(.12,-1.36,4.76),(4.26,.62,1.55),3)
        f=l.bone('foot'+k,(0,-4.6,.33))
        f.box(coal,(0,-.23,1),(8.82,5.05,12.94),b=.81)
        f.box(ironband,(0,-.38,5.02),(8.93,4.11,6.27),b=.63)
        f.box(copper,(0,-2,5.52),(8.93,.64,5.5),b=.24)
        plume_snow(f,(0,1.69,5.53),(7.61,.57,4.12),6,s)
        a=c.bone('arm'+k,(s*10.83,13.19,.23),(0,0,s*21))
        u=a.bone('upper'+k)
        u.loft(black,[(-10.2,8.78,8.92),(-5.41,10.35,10.96),(-.32,10.27,10.93),(2.61,7.97,8.52)],square=.57)
        u.beam(hair,(0,-5.75,0),(0,-8.88,0),10.85,10.07,n=8)
        u.box(hair,(s*2.17,-6.17,4.04),(3.01,2.62,1.27),(0,s*28,-s*14))
        u.box(soot,(0,-1.03,4.93),(3.41,3.11,1.06))
        plume_snow(u,(0,2.83,.18),(7.43,.57,7.31),6,s+2)
        fore=a.bone('fore'+k,(0,-10,0),(-51,0,-s*28))
        sleeve=fore.bone('sleeve'+k)
        sleeve.loft(soot,[(-8.14,7.16,7.24),(-1.57,9.49,9.81),(1.41,8.73,8.73)])
        sleeve.box(coal,(0,-4.23,0),(9.11,4.16,9.34),b=.41)
        sleeve.box(pewter,(0,-2.53,0),(9.22,.61,9.37))
        for t in (-1,1):stud(sleeve,gilt,t*2.51,-4.4,4.72,.92)
        sleeve.box(ironband,(0,-7.38,0),(7.66,4.31,7.93),b=.71)
        plume_snow(sleeve,(s*1.61,-2.03,4.01),(4.99,.63,1.47),4,s+1)
    head(c.bone('head',(0,23.51,3.12),(0,7,0)))
    mallet(r.root.bone('hammer',(0,14.81,14.36),(0,0,3)))
    return r
