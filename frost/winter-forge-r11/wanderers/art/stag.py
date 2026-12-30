"""The star hart. Four-beat gait, draw-length driven limbs and bowstring."""
from .kit import *
from .arrow import mint,starlight
ivory='ebdecf'
tufts=['f5eadc','c5b6ae','ded4c9','d8c8bc','f2e7d6']
bone=metal('ede0ce')
brown=['513b3d','3b2e34','624444','4a3836']
midnight='152449'
navy='1f305d'
braid=metal('566b93')
boot=metal('2b2731')
aurora=hot('c6fff0')
def flake(b,at,d=1,m=silver,r=ZERO):
    mat=axis(r)
    for i in range(4):
        t=tau*i/8
        delta=turn(mat,(sin(t)*d,cos(t)*d,0))
        b.beam(m,sub(at,delta),add(at,delta),.28*d,.19*d)
def sky(h):
    for s,k in sides:
        points=[(s*1.41,2.1,-.77),(s*2.74,5.51,-1.43),(s*8.46,6.51,-1.82),(s*13.47,5.45,-1.94),(s*19.46,7.23,-3.9),(s*24.75,9.23,-5.43),(s*24.41,15.92,-5.71)]
        for j,(a,b)in enumerate(zip(points,points[1:])):
            m=[2.19,1.93,2.23,1.94,1.73,1.36][j]
            h.beam(bone,a,b,m,1.81,1 if j!=5 else .61)
            if j in (1,2,3,4):
                h.beam(snow,add(a,(0,.97,0)),add(b,(0,.97,0)),.54,1.73)
        for i,(x,y,z,dx,dy,dz)in enumerate([(4.3,5.77,-1.59,.78,2.92,-1.72),(8.44,6.52,-1.81,.23,3.54,.34),
                (13.44,5.37,-1.9,-.3,4.91,.72),(19.21,7.14,-3.9,.13,4.22,-.13),
                (21.61,8.29,-4.74,.26,7.16,-2.61),(24.71,12.16,-5.41,-5.16,1.2,-1.57)]):
            a=(s*x,y,z);end=(s*(x+dx),y+dy,z+dz)
            h.beam(bone,a,end,1.71,1.71,.73)
            h.box(snow,end,(1.24,.61,1.44))
            if i==5:h.beam(ivory,end,add(end,(-s*.41,2.34,0)),1.44,1.55,.61)
        h.line(ivory,[(s*14.23,5.56,-2.1),(s*17,6.23,1.34),(s*21.22,7.1,2.75),(s*21.34,11.31,2.74)],1.26)
    const=h.bone('sky',(0,12.47,.1))
    positions=[(-16.15,-.37,.7),(-10.56,-1.96,1.21),(-5.83,.64,1.3),(0,2.41,1.48),(6.91,.52,1.32),(14,1.02,1.64)]
    for i,pt in enumerate(positions):
        polar=i==3
        star=const.bone('north'if polar else 'star'+str(i if i<3 else i-1),pt)
        d=4.27 if polar else 2.71
        star.star(mint,ZERO,d)
        star.box(white,(0,0,.24),(.22*d,.22*d,.33),(0,0,45))
        star.box(hot('6affdb',1,.29),(0,0,0),(.56*d,.56*d,.83),(0,0,45))
        star.box(hot('64ffcb',1,.22),(0,0,.11),(.63,.67*d,.68),(0,0,45))
        if i:
            ray=const.bone('ray'+str(i-1))
            p=positions[i-1]
            for t in (0,.51):ray.beam(hot('acffe7',1,.82),lerp(p,pt,t),lerp(p,pt,t+.44),.13,.14)
def deer(h):
    h.loft(ivory,[(-3.74,6.31,7.68),(-1.3,8.59,8.41),(2.66,8.11,8.48),(3.54,6.51,7.38)],square=.4)
    h.box(tufts[3],(0,-1.68,5.19),(5.83,3.96,6.28),(-6,0,0),.44)
    h.box(ivory,(0,-.96,5.33),(4.76,3.07,5.73),(-13,0,0),.41)
    h.box(boot,(0,-1.14,8.41),(3.14,1.98,1.71),b=.31)
    h.box(boot,(0,-2.03,8.57),(1.54,1.14,.91))
    h.box(brown[0],(0,-2.79,8.23),(5.23,.22,.46))
    h.box(ivory,(0,-3.36,6.7),(4.72,.91,3.43),b=.25)
    for s,k in sides:
        h.box(brown[1],(s*3.1,.42,3.67),(2.14,1.4,.74),(0,s*21,s*8))
        h.box(boot,(s*3.99,.22,2.91),(.58,1.37,2.16))
        e=h.bone('eye'+k,(s*3.37,.31,3.98),(0,s*32,0))
        e.box(mint,ZERO,(1.27,.89,.52))
        e.box(white,(0,.21,.23),(.36,.43,.21))
        h.beam(ivory,(s*1.77,.99,4.28),(s*4.44,1.96,3.23),1.01,1.16)
        ear=h.bone('ear'+k,(s*3.33,.39,-1.69),(0,-s*23,s*5))
        ear.prism(ivory,[(0,1.09),(s*2.73,3.03),(s*5.61,3.31),(s*4.21,.26),(s*1.41,-.38)],0,1.11)
        ear.prism('98645d',[(s*.63,.79),(s*2.63,2.14),(s*4.82,2.87),(s*3.84,.61)],.61,.39)
        tuft(h,tufts[2],(s*3.51,-1.87,-1.83),2.71,4.7,26*s,21,2.21)
    plume_snow(h,(0,3.62,.84),(5.38,.47,4.92),5,7)
    sky(h)
def saddle(body):
    body.box(brown[1],(0,7.04,-.31),(20.67,4.31,24.83),b=1.36)
    body.box(navy,(0,9.12,-.36),(20.13,1.79,17.41),b=.41)
    plume_snow(body,(0,10.03,-.21),(18.42,.81,16.58),11)
    for s,k in sides:
        p=body.bone('cloth'+k,(10*s,8.24,-.62),(-5,90*s,0))
        p.box(ivory,(0,-6,0),(15.52,13.18,1.24),b=.28)
        for t in (-1,1):
            p.box(braid,(t*6.28,-5.91,.72),(.91,11.2,.27))
            p.box(braid,(0,-5.91+t*5.26,.75),(12.71,.82,.29))
        for j in range(6):
            p.box(navy,(-5.72+j*2.32,-12.97,.13),(1.03,2.07,.62))
            p.box(ivory,(-5.72+j*2.32,-13.99,.12),(.98,1.11,.58))
        stars=[(-4,-5.63,1.08),(-2.87,-9.61,1.08),(.81,-7.41,1.08),(3.71,-3.29,1.08)]
        p.line(braid,stars,.16,.2)
        for j,v in enumerate(stars):
            p.star(braid,v,1.89)
            p.box(mint,add(v,(0,0,.31)),(.58,.58,.23),(0,0,45))
        q=body.bone('quiver'+k,(s*8.94,7.1,-12.45),(-18,s*84,-s*13))
        q.box(navy,(0,-3.3,0),(6.12,10.52,4.61),b=.57)
        flake(q,(0,-3.31,2.29),2.24)
        for t in [-8.41,1.98]:q.box(silver,(0,t,0),(6.31,1.53,4.99),b=.33)
        for j in range(4):
            x=(j-1.42)*1.31;y=9+j%3
            q.beam(wood,(x,2,0),(x*1.32,y,-.47),.43,.44)
            q.box(mint,(x*1.29,y-.71,-.41),(.84,2.67,.66),(0,0,-x*4))
def coat(c):
    c.loft(iron,[(-4,12.82,10.92),(4.03,10.64,9.31),(8.73,13,11.67),(15,17,14.12),(18.62,13.3,11.83)],square=.49)
    for i in range(5):c.box(steel,((i-2)*2.12,10.71,5.4-abs(i-2)*.34),(1.68,7.77,1.21),(13,0,-(i-2)*6))
    c.loft(steel,[(5.17,12.6,11.16),(6.27,12.43,10.97)],square=.51)
    for s,k in sides:
        c.beam(strap,(6.77*s,-1.91,2.39),(-5.34*s,3.33,4.71),2.43,.81)
        buckle(c,(s*4.44,1.31,4.19),2.75,s*28,silver)
        tuft(c,ivory,(s*6,1.43,.81),5.41,8.88,s*16,-12,4.76)
    c.loft(brown[1],[(1.27,13.11,12.3),(3.17,12.69,12.29)],square=.55)
    buckle(c,(0,2.36,6.01),2.47,0,steel)
    c.prism(ivory,[(-3,1.34),(3,1.34),(3,-7.83),(0,-10.04),(-3,-7.83)],6.51,1.21)
    c.prism(braid,[(-2.1,.98),(2.1,.98),(2,-6.14),(0,-7.8),(-2,-6.21)],7.18,.54)
    flake(c,(0,-4.66,7.59),1.36)
    frill(c,tufts,(0,17.01,.36),(7.41,5.77),7.83,17,3.98,17,1.64,.0,1.96)
    frill(c,tufts,(0,19.24,.36),(7.21,5.81),5.61,15,4.11,26,1.74,0,1.24)
    c.box(tufts[3],(0,21.32,-.34),(7,8.52,6.79),b=.69)
    c.loft(midnight,[(16.33,13.44,13.21,1),(18.64,16,15,.71),(21.89,12.34,12.74)],square=.61)
    c.loft(navy,[(18.24,15.97,15.24,.69),(19.76,15.96,15.04,.67)],r=(2,0,8))
    # Two independent banners with a three-link rig.
    for i in range(2):
        s=i*2-1
        g=c.bone('scarf'+str(i),(s*2.83,19.46,-5.33),(s*9,-s*8,0))
        for j in range(3):
            g=g.bone('ribbon'+str(i)+str(j))
            g.box(navy if i else midnight,(0,0,-5.55),(1.26,6.55,11.68),b=.23)
            if j>0:g.box(braid,(0,2.97,-5.5),(1.37,.34,11.13))
            if j==2:
                for t in (-1,1):
                    flake(g,(t*.71,0,-4.17),1.63,silver,(0,90*t,0))
                    flake(g,(t*.72,0,-8.07),1.36,silver,(0,90*t,0))
                for q in (-1,0,1):g.box(navy,(0,q*2.19,-12.43),(1.03,1.06,2.41))
                plume_snow(g,(0,3.3,-4.11),(1.51,.59,6.84),3)
            else:g=g.bone('knot'+str(i)+str(j),(0,0,-10.72))
def limbs(c):
    for s,k in sides:
        a=c.bone('arm'+k,(s*7.24,15.46,0))
        u=a.bone('upper'+k)
        u.beam(brown[0],(0,0,0),(0,-11.7,0),5.24,5.51,.73,n=8)
        u.box(navy,(0,-.11,0),(6,6.54,7.21),b=.61)
        frill(u,tufts,(0,.6,0),(3.16,3.54),5.1,9,3.34,25,1.18,0,.62)
        plume_snow(u,(.21,3.19,.41),(5.63,.69,5.41),5)
        v=a.bone('fore'+k,(0,-11.5,0))
        f=v.bone('sleeve'+k)
        f.beam(strap,(0,1.21,0),(0,-10.51,.12),4.61,4.41,.7,n=8)
        f.beam(brown[1],(0,-3.16,0),(0,-8.71,0),5.44,5.39,.76,n=8)
        for t in (1,-1):
            flake(f,(0,-5.61,t*2.39),1.24)
            f.box(silver,(t*2.41,-5.11,0),(.43,1.52,1.58),(45,0,0))
        for y in [-3.16,-8.77]:
            f.beam(silver,(0,y-.48,0),(0,y+.54,0),5.73 if y>-5 else 4.81,n=8)
def bow(aim):
    bow=aim.bone('bow',(-1.37,-1.34,22))
    bow.beam(boot,(0,-7.41,0),(0,7.41,0),2.27,n=8)
    for y in (-7.23,-4,4,7.23):bow.box(steel,(0,y,0),(2.81,1.49,2.87),b=.27)
    hand(bow.bone('handr',(0,-.21,.17)),brown[1],umber,4.04)
    for s,k in sides:
        q=bow.bone('limb'+k,(0,s*7.31,0))
        line=[(0,0,0),(0,s*5.61,-.87),(0,s*10.91,-3.43),(0,s*14.23,-5.46),(0,s*17.53,-9.41)]
        for j,(p,v)in enumerate(zip(line,line[1:])):
            q.beam(navy,p,v,2.41 if j<2 else 1.82,2.54 if j<2 else 1.76,.86,up=(1,0,0))
        for t in (-1,1):
            flake(q,(t*1.14,s*5.38,-1.18),1.43,silver,(0,90*t,0))
        q.box(silver,(0,s*10.94,-3.44),(2.92,1.64,3.22),(-26*s,0,0),.21)
        q.box(mint,(0,s*17.54,-9.41),(2.87,2.13,3.12),b=.21)
        q.box(white,(0,s*17.54,-9.41),(3.04,.71,2.01))
        q.box(hot('73ffc1',1,.29),(0,s*17.54,-9.41),(3.37,2.67,3.85))
        bow.bone('string'+k).beam(aurora,ZERO,(0,1,0),.158,.158)
    nock=bow.bone('nock',(1.37,1.34,-10.21))
    hand(nock.bone('handl',(1.45,-.21,-.19)),brown[1],umber,3.89)
    starlight(nock.bone('arrow'))
    for i in range(4):starlight(nock.bone('fan'+str(i),r=(0,[-18,-9,9,18][i],0)))
def make():
    r=Rig('stag')
    body=r.root.bone('body',(0,29.52,0))
    body.loft(brown[0],[(-19.33,9.84,10),(-13.29,17.41,17.35),(1,18.43,18.26),(14.34,19.37,19.16),(19.54,13.4,14)],n=12,r=(90,0,0),square=.61)
    body.loft(brown[1],[(-7.3,16.3,20),(.85,17.48,30),(4.33,13.1,19)])
    body.box(brown[0],(0,1.3,13.34),(16,14.23,11.67),b=2.14)
    frill(body,tufts,(0,6.42,12),(8.44,7.12),7.42,13,4.73,15,1.68,0,1.21)
    tail=body.bone('tail',(0,5.41,-17.16),(36,0,0))
    for j in range(5):tuft(tail,tufts[j],((j-2)*1.13,0,0),2.61,6.41+(j%3)*1.53,(j-2)*6,0,3.73)
    for s,k in sides:
        for j in range(2):
            key=k+str(j)
            thigh=body.bone('leg'+key,(s*5.63,.33,13.43-26.49*j),(6 if not j else -23,s*5,4*s))
            thigh.loft(brown[0],[(-12.52,4.94,5.09),(-5,6.44,8.36),(.26,7.24,10.05),(3,7,9.11)],square=.51)
            thigh.box(brown[2],(0,-5.41,.41),(5.84,6.13,6.77),b=.74)
            shin=thigh.bone('shin'+key,(0,-12.1,0),(-13 if not j else 39,0,-s*4))
            shin.box(brown[0],(0,-.73,.02),(5.03,4.77,5.41),b=.56)
            shin.beam(brown[0],(0,.1,.1),(0,-14.53,-.01),4.72,4.79,.74,n=8)
            shin.beam(ivory,(0,-9.32,0),(0,-14.56,0),4.39,4.55,.97,n=8)
            shin.box(tufts[1],(1,-9,1.22),(1.72,2.92,1.71))
            shin.box(tufts[0],(s*.42,-12.73,0),(4.62,2.21,4.69),b=.32)
            plume_snow(shin,(.04,.66,2.42),(3.12,.51,1.56),3,j*2+s)
            foot=shin.bone('hoof'+key,(0,-14.31-j*1.24,.36),(7 if not j else -16,0,0))
            foot.loft(boot,[(-3.76,4.98,6.27,1.16),(-.86,4.72,4.91),(1.17,4.4,4.72)],square=.36)
            foot.box(ink,(0,-2.61,3.64),(.33,2.44,1.19),(-14,0,0))
    saddle(body)
    c=body.bone('chest',(0,8.41,12.41))
    coat(c);limbs(c)
    deer(c.bone('head',(0,27.18,1.47)))
    bow(r.root.bone('shoot',(0,54.24,19.68)))
    return r
