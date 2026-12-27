"""Heat hall, the two feed lines and a small set of workman's fittings.
The travel of the governor, stoker and flywheel shares the W11 heat state.
"""
from facets import *
from architecture import lantern,bracket

def pipe(m,mat,a,b,radius,n=12,cap=True):
    # A true cylinder with individually textured plates, ends and a soldered longitudinal seam.
    x,y,z=axes(b-a)
    for i in range(n):
        t=tau*(i-.5)/n
        p=radius*(x*cos(t)+y*sin(t))
        q=radius*(x*cos(t+tau/n)+y*sin(t+tau/n))
        m.face(mat,a+p,a+q,b+q,b+p)
        if cap:
            m.face(mat,a,a+q,a+p)
            m.face(mat,b,b+p,b+q)

def cuff(m,c,axis,r,paint='jade',nuts=True):
    m.ring(paint,c,axis,r*1.042,r*.178,r*.614,12)
    m.ring('brass',c+axis*r*.224,axis,r*1.12,r*.063,r*.116,12)
    if nuts:
        for i in range(6):
            x,y,z=axes(axis)
            d=rot(z,tau*i/6)@x
            m.gem('sand',c+d*r*1.147,r*.11,r*.22,d,4)

def drum(k):
    m=k.new('steam_drum')
    # Long copper drum, two straps, flanged outlet above the existing firing chamber.
    for j in range(5):
        a,b=X*(-3.86+1.544*j),X*(-3.86+1.544*(j+1))
        pipe(m,'cu',a,b,1.21,16,j in (0,4))
    for sign in (-1,1):
        for x in (1.43,3.54):
            cuff(m,X*sign*x,X*sign,1.2,'jade',True)
            m.rod('ink',vec(x*sign,-1.24,.8),vec(x*sign,-.73,.8),.218)
        m.ring('brass',X*sign*3.873,X,.88,.13,.288,12)
        m.box('iron',vec(sign*2.39,-1.319,1.06),(3.36,.27,.54))
        m.box('brass',vec(sign*2.39,-1.211,1.35),(3.38,.092,.057))
        c=vec(sign*2.46,0,.08)
        a=c+Y*2.68
        pipe(m,'cu',c+Y,a,.44)
        cuff(m,c+Y*1.49,Y,.44)
        for t in range(5):
            n=X*sign
            b=c+Y*2.68+.99*(Y*sin(pi*(t+1)/10)+n*(1-cos(pi*(t+1)/10)))
            pipe(m,'cu',a,b,.461,10,False)
            a=b
        pipe(m,'cu',a-X*sign*.12,a+X*sign*1.87,.456)
        cuff(m,a+X*sign*.58,X*sign,.44)
        pipe(m,'jade',a+X*sign*1.82,a+X*sign*1.82-Z*1.49,.47)
        m.box('iron',a+X*sign*1.82,(1.02,1.014,.996))
        m.rod('brass',vec(sign*2.43,-.35,1.19),vec(sign*2.43,.44,1.19),.064)
    # The spindle's horizontal sight glass is the first warm spot to appear on ignition.
    for y in (-.39,.38):
        m.box('ink',vec(0,y,1.23),(2.074,.133,.154))
        m.box('brass',vec(0,y,1.313),(2.056,.059,.046))
    for x in (-1,-.8,-.4,0,.4,.8,1):
        m.rod('brass',vec(x,-.37,1.282),vec(x,.35,1.282),.078 if abs(x)==1 else .043)
    m.box('iron',vec(0,0,1.18),(2,.681,.09))
    k.add('steam_drum',2122.5,111.42,-2849.31)
    m=k.new('pilot_dark')
    m.box('blue',Y*0,(1.94,.09,.028))
    m=k.new('pilot_lit')
    m.box('honey',Y*0,(1.94,.562,.028))
    for j in range(4):
        m.box('sun',vec((j-1.5)*.406,.031,.023),(.266,.07,.033))
    k.add('pilot_dark',2122.5,111.42,-2848.067,0,1,'heat','pilot_lit')
    # Outer balustrade. Warm lanterns and their cast iron brackets are symmetric;
    # the handwheel is left clear on the player's right.
    m=k.new('stoker')
    for s in (-1,1):
        for x in (.46,1.5,2.52,3.51):
            m.rod('brass',vec(s*x,0,0),vec(s*x,.99,0),.073)
            m.gem('honey',vec(s*x,.99,0),.088,.21,Y,4)
        for h in (.24,.96):m.rod('brass',vec(s*.46,h,0),vec(s*3.58,h,0),.066)
        for h in (.012,-.187):
            m.rod('iron',vec(s*.038,h,0),vec(s*3.69,h,0),.157)
        for x in (1.5,3.5):
            m.rod('jade',vec(x*s,-.183,0),vec(x*s,-.99,-1.24),.186)
        o=vec(2.94*s,-2.047,.062)
        m.rod('ink',o-Y*.322,o+Y*.831,.087)
        m.rod('iron',o+Y*.78,o+Y*.78-Z*1.18,.108)
        lantern(m,o,.708)
    k.add('stoker',2122.5,109.96,-2847.58)
    # Running bond reveals the firebox instead of covering the damper and temperature dial.
    m=k.new('fire_arch')
    for s in (-1,1):
        for i in range(6):
            h=.401+i*.402
            p=vec(s*(2.857 if i<4 else 2.691),h,0)
            m.box('wine' if i%4==0 else 'cu',p,(.661,.385,.43))
            m.box('red' if i%2 else 'cu',p+Z*.218,(.645,.359,.019))
            if i in (0,4):
                m.box('jade',p+Z*.223,(.728,.121,.052))
                m.box('brass',p+Z*.274,(.673,.034,.036))
        for i in range(6):
            t=(i+.5)*pi/12
            a=vec(s*2.609*cos(t),1.807+1.416*sin(t),0)
            b=unit(vec(-s*2.609*sin(t),1.416*cos(t),0))
            c=unit(np.cross(b,Z))*s
            w=np.linalg.norm(vec(2.61*sin(t),1.41*cos(t),0))*.263
            r=np.array([b,c,-Z*s]).T
            m.box('cu',a,(w,.36,.44),r)
            m.box('brass' if i%2 else 'iron',a+Z*.234,(w*.985,.27,.04),r)
            m.gem('honey',a+Z*.278,.076,.157,Z,5)
    k.add('fire_arch',2122.5,103,-2848.199)
    # Glowing tongues sit behind the original cast grate, midway to the backplate.
    for name in ('embers','flames'):
        live=name=='flames'
        m=k.new(name)
        for j in range(16):
            p=X*((j-7.5)*.264)+Y*.401
            m.gem('coal',p+Y*.126,.157,.29,Y,5)
            if live:
                h=.53+1.11*(sin(j*3.22+.4)**2)*max(.48,1-abs(j-8)/12)
                m.gem(['honey','sun','honey'],p+Y*(.17+.43*h),.167,h,Y,5)
    k.add('embers',2122.5,103,-2848.824,0,1,'heat','flames')

def works(k):
    # Recessed floor markings surround, never cover, the existing seven powered blocks.
    m=k.new('travel')
    for s in (-1,1):
        m.rod('ink',vec(-.63,0,s*.532),vec(.63,0,s*.532),.087,.026)
        m.rod('brass',vec(-.55,.007,s*.536),vec(.55,.007,s*.536),.043,.028)
        m.rod('jade',vec(.12,.009,s*.829),vec(-.22,.009,s*.568),.109,.032)
        m.rod('honey',vec(.298,.009,s*.829),vec(-.042,.009,s*.568),.064,.026)
    for x in (2111,2109,2106,2103,2101,2098,2096):k.add('travel',x+.5,103.013,-2826.5)
    m=k.new('manifold')
    for s in (-1,1):
        c=X*1.044*s
        m.rod('iron',c+Y*.238,c+Y*4.82,.183)
        for h in (.23,.54,1.27,2.82,3.41,4.14):
            m.box('cu',c+Y*h,(.256,.123,.325))
            m.gem('brass',c+Y*h+Z*.177,.064,.067,Z,4)
        v=c+Y*3.75
        m.rod('jade',v,v-X*.863*s+Y*.96,.157)
        m.box('jade',c+Y*4.9,(.296,.537,.395))
        m.box('brass',c+Y*4.783,(.323,.083,.415))
    m.box('iron',Y*4.72,(2.57,.352,.497))
    m.box('cu',Y*4.917,(2.62,.152,.586))
    for i in (-1,0,1):m.box('honey',vec(i*.34,4.722,.269),(.195,.146,.043))
    for x,z,yaw in ((2111.956,-2826.5,90),(2096.031,-2826.5,270)):
        k.add('manifold',x,103,z,yaw)
    m=k.new('condensate')
    for j in range(5):
        c=X*(j-2.0)*.46
        s=-1 if j%2==0 else 1
        pipe(m,'cu',c-Y*1.84,c+Y*.17,.14,8)
        m.rod('jade',c-Y*1.811,c+X*.5*s-Y*1.811,.211)
        m.box('brass',c-Y*1.19,(.369,.076,.365))
    for h in (-1.6,-.21,.04):
        m.box('iron',Y*h,(2.43,.132,.434))
        m.box('brass',Y*h+Z*.221,(2.408,.059,.038))
    for x in (2099.5,2105.5,2110.5):
        k.add('condensate',x,108.6,-2825.44,180,.82)
    # Warm braces over the drainage bridge and the long service return.
    m=k.new('culvert')
    for s in (-1,1):
        # Offset the knee lattice relative to the original row of hanging lights.
        # A short cantilever returns to the centreline. The bulbs never move.
        o=X*(s*2.46)+Z*.64
        bracket(m,o,-X*s,2.41,1.97,.183)
        m.rod('cu',o+Y*1.86,o+Y*2.54,.236)
        m.box('brass',o+Y*1.91,(.315,.17,.328))
    m.box('jade',Y*2.056+Z*.64,(5.14,.122,.39))
    m.box('iron',Y*2.234+Z*.64,(5.14,.238,.43))
    m.box('brass',Y*2.364+Z*.64,(5.14,.064,.436))
    m.box('iron',Y*2.054+Z*.283,(.207,.168,.782))
    m.rod('brass',Y*2.084,Y*2.318+Z*.635,.056)
    m.rod('iron',Y*1.25,Y*2.11,.072)
    lantern(m,Y*.923,.682)
    for x in (2161.5,2169.5,2177.5,2185.5):k.add('culvert',x,105.871,-2844.5,90,.98)
    m=k.new('sluice')
    for s in (-1,1):
        p=X*.949*s
        m.box('iron',p,(.119,.286,1.013))
        for j in range(4):
            q=p+Z*(j-1.5)*.25
            m.rod('brass',q-X*.147*s+Y*.14,q+Y*.14,.06)
            m.box('cu',q+Y*.167,(.088,.066,.071))
    for z in (-2834.5,-2833.5,-2832.5,-2831.5,-2830.5):
        k.add('sluice',2117,102.882,z)

def build(k):
    drum(k);works(k)
