"""Milepost Zero. Travelling snowy owl, fir-covered mantle and bolt rifle."""
from .kit import *
mid='1b2956'
blue='2e4382'
coal='2a2a3c'
brown=bark('633f35')
soot='333245'
whitecap=['c5c6db','e7e1e2','f6eced','b6b9d1','9399b8','d6d3e2']
bone='ebe1dd'
gunmetal=metal('36394c')
black=metal('191e2f')
crown=metal('a9794a')
glass=hot('59caff')
def eagle(h):
    h.loft(whitecap[1],[(-4.52,12.76,9.43),(-2.87,15.61,11.86),(3.96,15.42,12.54),(5.31,13.43,11.54)],square=.34)
    for s,k in sides:
        h.box(whitecap[5],(s*3.49,.14,5.63),(6.74,7.23,1.84),(0,6*s,5*s),.64)
        h.box(bone,(s*3.68,-.1,6.43),(5.49,5.09,1.32),(0,6*s,5*s),.45)
        for j in range(3):tuft(h,whitecap[j],(s*(1.34+j*1.52),-1.42,6.34-j*.15),2.45,3.17-j*.23,7*s,-4,1.45)
        # One bright amber eye, the other deliberately closed
        if s<0:
            e=h.bone('eye',(s*3.21,.07,6.98))
            circle(e,ink,ZERO,3.74,.61,n=8)
            circle(e,hot('e57812',.84),(0,0,.39),3.12,.51,n=8)
            e.box(amber,(0,-.96,.68),(1.72,.69,.32))
            e.box(black,(.16,.27,.68),(1.76,1.93,.54),b=.31)
            e.box(white,(-.78,.51,.93),(.43,.51,.16))
        else:
            h.line(ink,[(1.31,-.42,7.19),(3.06,-.31,7.26),(4.85,.45,7.06)],.52,.48)
        h.beam('211f28',(s*.69,.51,7.35),(s*5.56,2.27,6.63),.87,.81)
        h.beam(whitecap[1],(s*.19,.96,7.53),(s*5.88,3.21,6.46),1.11,1.02,1.7)
        h.beam(whitecap[4],(s*.47,1.93,6.74),(s*5.66,4.56,5.83),1.51,1.22)
        ear=h.bone('ear'+k,(s*4.74,3.84,4.02),(0,s*12,-s*16))
        for j in range(3):
            ear.beam(soot,(s*.05,-1.34+j*.83,j*.33),(s*(4.54-.37*j),2.61+j*1.37,0),1.81,2.71,.66)
        ear.beam(whitecap[0],(s*.02,.54,1.33),(s*3.43,3.92,1.27),1.39,.64,1.26)
        ear.box(snow,(s*3.61,5.37,.27),(2.62,.49,2.31),(0,0,14*s))
        h.box(whitecap[3],(6.91*s,1.23,4.34),(1.92,6.31,3.41),(0,0,s*6),.32)
        h.box(whitecap[2],(7.21*s,1.62,4.86),(.84,4.81,2.92),(0,0,s*5))
        h.box(whitecap[4],(.87*s,3.54,6.04),(1.62,2.27,.53),(0,0,11*s))
    plume_snow(h,(0,5.49,-.48),(12.47,.74,10.48),9,7)
    h.loft(black,[(-4.38,.49,.56,8.52),(-2.7,1.99,2.93,7.91),(-.56,1.44,2.22,7.45),(.16,.97,1.41,6.91)],square=.58)
def fir(b):
    for j in range(3):
        q=(-4.31-j*1.63,-1.71-j*2.86,2.62+.31*j)
        b.beam('5d4930',ZERO,q,.37)
        for i in range(5):
            pos=lerp(ZERO,q,.31+i*.154)
            b.beam(['283520','425034','3a4b30'][i%3],pos,add(pos,(-1.35,-1.4*(i%2),1.05)),.51,.49,.51)
        b.box(snow,add(q,(.51,1.31,.1)),(2.94,.54,1.83),(0,-14,19))
        if j>0:
            b.loft(brown,[(-1,1.32,1.32),(-.27,2.13,2.11),(.92,1.62,1.56)],at=q)
            for x in [-1,0,1]:b.box(oak,add(q,(x*.52,-.41*abs(x),1.02)),(.74,.67,.67),(0,0,45))
def cape(c):
    back=c.bone('cape',(0,16.87,-6.69),(17,0,0))
    for j in range(9):
        x=j-4;h=25.24-abs(x)*1.62+(j*7%5)
        g=back.bone('quill'+str(j),(x*2.48,0,.24*x*x),(4,x*-9,4*x))
        g.prism(whitecap[(j+3)%6],[(-1.31,1),(1.53,.1),(2.91,-h*.72),(1.43,-h),(-2.67,-h*.91)],-.13,1.51)
        for t in [-1,1]:
            g.box('4a4960',(t*.74,-h*.94,-.41),(1.59,3.11+t*.73,1.59))
            for q in range(2):
                g.box(whitecap[4],(t*.71,-h*.72+q*7.37,-1.01),(1.44,1.48,.57))
        tuft(g,whitecap[j%3],(.32,-2,-1.12),4.37,h*.59,x*3,5,1.31)
    for s,k in sides:
        wing=c.bone('wing'+k,(s*8.46,14.46,-1.79),(19,0,s*21))
        for j in range(6):
            w=whitecap[(j+3)%6]
            z=4-j*1.71
            size=14.31+j*1.27
            tuft(wing,w,(s*2.03,-.31,z),5.41,size,s*(4+j),14,2.21)
            tuft(wing,whitecap[j%3],(s*3.17,.23,z),4.44,size*.78,s*(7+j),11,2.04)
            wing.box(whitecap[4],(s*(4+j*.44),-9.16,z-1.66),(1.83,1.89,1.81))
        tuft(wing,whitecap[0],(3.43*s,-4.73,3.99),5.55,15,s*17,8,2.07)
        tuft(wing,whitecap[2],(3.74*s,.47,4.46),4.61,12.34,s*25,11,2.65)
        plume_snow(wing,(s*1.97,.91,-.21),(6.61,.71,8.57),7,1+s)
def rifle(g):
    # All parts share a bore running down local +Z, with the origin at the chamber.
    g.box(brown,(0,-1.19,6),(2.61,2.16,22.46),b=.34)
    g.beam(wood,(0,-1.32,-3.93),(0,-3.42,-8.63),2.57,2.37,1.49,up=(0,1,0))
    g.box(brown,(0,-3.36,-12.84),(3.36,5.12,10.04),(8,0,0),.38)
    g.box(black,(0,-3.96,-17.44),(3.62,5.52,1.1),(8,0,0),.26)
    for j in range(3):
        g.box(blue if j==1 else mid,(0,-3.21,-11.2-j*.86),(3.58,5.41,.84),(8,0,0))
    g.box(mid,(0,-7.01,-11.77),(1.65,4.78,.61),(-12,0,0))
    g.box(blue,(0,-6.71,-12.49),(1.56,3.81,.61),(12,0,0))
    g.beam(gunmetal,(0,.17,-4.84),(0,.17,17.92),1.84,n=8)
    g.beam(gunmetal,(0,.17,16.92),(0,.17,30.77),1.22,n=8)
    g.beam(iron,(0,.17,29.24),(0,.17,31.61),1.63,n=8)
    g.beam(black,(0,.17,31.58),(0,.17,31.79),1.11,n=8)
    g.box(gunmetal,(0,1.07,29.68),(.84,1.34,1.14))
    g.box(black,(0,-2.81,-2.63),(.57,2.25,.44),(24,0,0))
    g.line(gunmetal,[(0,-2,-4.67),(0,-3.45,-4.33),(0,-3.6,-1.42),(0,-2.14,-1)],.39)
    for j in range(3):
        g.box(blue if j==0 else mid,(0,-.61,13.04+j*.74),(2.91,3.41,.73),b=.24)
    g.box(gunmetal,(0,-.56,17.12),(2.71,3.22,.84),b=.29)
    for j in (0,1):g.box(snow,(0,1.19,8.34+j*6.92),(1.72,.39,3.49))
    bolt=g.bone('bolt',(0,.17,-3.77))
    bolt.beam(iron,(0,0,0),(0,0,4.31),2.04,n=8)
    bolt.beam(steel,(0,0,.62),(-2.51,-1.87,.54),.49,n=8)
    bolt.box(iron,(-2.55,-1.84,.49),(1.01,1.12,1.08),b=.32)
    for z in (-3.82,.74):
        g.box(gunmetal,(0,1.84,z),(1.43,2.37,1.14),b=.16)
        g.box(crown,(0,1.53,z),(1.72,.62,1.11))
    g.beam(black,(0,3,-6.93),(0,3,5.11),2.21,n=10)
    g.beam(gunmetal,(0,3,3.29),(0,3,7.87),2.31,2.31,1.52,n=10)
    for z in [-6.91,-4.91,.73,3.39,7.62]:
        g.beam(crown,(0,3,z-.41),(0,3,z+.47),3.78 if z>5 else 2.64,n=10)
    g.box(iron,(0,3,-1.69),(2.82,2.66,1.21),b=.26)
    g.beam(crown,(0,4.3,-1.69),(0,4.82,-1.69),1.64,n=8)
    g.beam(black,(0,3,8.02),(0,3,8.34),3.36,n=12)
    g.beam(metal('1f456b'),(0,3,8.31),(0,3,8.53),2.84,n=12)
    glint=g.bone('glint',(0,3,8.61))
    glint.star(glass,ZERO,3.54)
    glint.star(white,(0,0,.12),2.23)
    glint.box(hot('479dff',1,.42),(0,0,.12),(2.94,2.85,.57),(0,0,45))
    glint.hoop(hot('5dceff',1,.37),(0,0,.09),2.19,.25,.27,12)
    flash=g.bone('flash',(0,.19,31.66))
    flash.beam(amber,(0,0,.03),(0,0,4.5),3.72,3.51,.11,n=8)
    flash.beam(hot('ffb652',1,.39),(0,0,.09),(0,0,6.5),5.67,5.37,.22,n=6)
    for j in range(6):
        a=j*tau/6
        flash.beam(white,(0,0,.41),(cos(a)*3,sin(a)*3,2.71),.71,.71,.13)
def arms(c,g):
    for s,k in sides:
        a=c.bone('arm'+k,(s*8.46,12.41,.03))
        u=a.bone('upper'+k)
        u.beam(soot,ZERO,(0,-9.6,0),6.79,6.91,.73,n=8)
        frill(u,whitecap,(0,1.51,0),(3.8,3.8),6.76,8,4.11,21,1.62,0,1.01)
        frill(u,whitecap[:3],(0,2.77,0),(3.39,3.39),4.47,7,3.91,23,1.57)
        f=a.bone('fore'+k,(0,-9.61,.07))
        l=f.bone('sleeve'+k)
        l.beam(coal,(0,.74,0),(0,-9.96,0),5.41,5.63,.69,n=8)
        for j in range(2):
            frill(l,whitecap,(0,-.1-j*3.86,0),(2.81-j*.32,2.74-j*.32),5.14,8,2.94,15,1.21)
        l.box(mid,(0,-8.46,0),(4.38,1.43,4.43),b=.31)
    # Right talons support the forestock from below, left index rests at the trigger.
    palm=g.bone('handr',(.04,-3.18,7.37))
    palm.box(whitecap[1],(0,0,0),(4.46,2.58,5.11),b=.43)
    for i in (-1,0,1):
        palm.beam(bone,(1,-.38,i*1.63),(1.96,2.57,i*1.63),1.31,1.23,.86)
        palm.beam(black,(1.93,2.27,i*1.63),(1.41,3.94,i*1.53),1.23,1.11,.42)
    palm.box(bone,(-1.86,.8,0),(1.58,3.11,1.63),(0,0,19),.29)
    back=g.bone('handl',(.31,-2.36,-5.61))
    back.box(bone,ZERO,(4.17,4.31,4.27),b=.73)
    for i in (-1,0,1):
        back.beam(whitecap[5],(1.43,.34,i*1.37),(1.67,-2.47,i*1.37+.53),1.27,1.24,.93)
        back.beam(black,(1.67,-2.47,i*1.37+.53),(.81,-2.97,i*1.37+1.12),1.22,1.13,.37)
    back.beam(bone,(1.24,.52,1.71),(.97,-.38,3.51),1.32,1.23,.81)
    back.beam(black,(1,-.37,3.51),(.28,-1.13,3.78),.77,.74,.5)
    for j in (-1,0,1):
        tuft(back,whitecap[1-j],(j*1.18,1.89,-1.42),1.61,3.11,j*8,-56,1.02)
def make():
    r=Rig("owl")
    hips=r.root.bone('hips',(0,14.31,0))
    hips.loft(soot,[(-3.62,16.86,13),(.67,19.74,16.53),(4.46,18,14.54)],square=.54)
    c=hips.bone('chest',(0,2.91,.22))
    c.loft(whitecap[3],[(-2.87,18.64,15.92),(4.12,18.18,15.03),(11.64,19.92,16.08),(16.21,17.92,14.74)],square=.52)
    frill(hips,whitecap,(0,4,.13),(9,7.38),9,15,4.93,22,1.84,.0,.98)
    frill(hips,whitecap,(0,3.11,-.26),(8.64,7.63),11,14,4.48,11,1.74,1.36,2.66)
    hips.loft(mid,[(.72,22,18.94),(3.37,22.94,19.13)],square=.51)
    for j in range(2):
        c.beam(mid,(-9.84+j*4.68,13.21,5.61),(3.51+j*3,-1.33,9.52),2.27,1.18)
    buckle(c,(2.11,2.04,9.81),2.41,-33,crown)
    pouch=hips.bone('pouch',(7.61,2.11,7.76),(0,18,6))
    pouch.box(brown,(0,-2.43,0),(6.74,6.94,3.31),b=.37)
    pouch.box(umber,(0,-.77,1.58),(6.91,3.03,1.21),b=.37)
    buckle(pouch,(0,-2.43,2.31),1.54,0,brass)
    plume_snow(pouch,(0,.97,.51),(6.12,.46,3.46),4,2)
    for s,k in sides:
        thigh=hips.bone('thigh'+k,(5.37*s,-.79,0),(-6*s,s*11,12*s))
        thigh.box(soot,(0,-2.7,.3),(7.13,8.52,8.38),b=.76)
        thigh.box(whitecap[4],(0,-4.43,.46),(7.11,1.92,8.61),b=.26)
        l=thigh.bone('shin'+k,(0,-5.89,.1),(5,0,-s*4))
        l.beam(black,(0,0,0),(0,-6,0),5.53,5.85,.86,n=8)
        l.box(brown,(0,-3.31,0),(5.63,2.82,5.8),b=.33)
        buckle(l,(0,-3.41,2.92),1.94,0,brass)
        foot=l.bone('foot'+k,(0,-5,0),(4,6*s,-s*7))
        foot.box(black,(0,-2.16,1.27),(6,1.57,9.54),b=.39)
        foot.box(brown,(0,-.87,1.51),(5.87,2.57,8.67),b=.51)
        plume_snow(foot,(0,.42,3.24),(4.68,.46,4.07),4,5+s)
    cape(c)
    for s,k in sides:
        c.beam(whitecap[0],(s*8.94,17.01,4.21),(-s*1.69,11.06,9.16),2.43,2.22,1.07)
        c.beam(whitecap[2],(s*8.94,17.74,4.52),(-s*1.61,12.43,9.3),1.29,1.78)
    c.loft(whitecap[3],[(13,14.32,12.92),(15,17.31,15.21),(18.31,11.3,11.18)])
    fir(c.bone('fir',(-7.63,18.13,5.61)))
    eagle(c.bone('head',(0,21.42,1.92)))
    g=r.root.bone('rifle',(0,25.44,12.57),(0,-57,0))
    rifle(g);arms(c,g)
    return r
