from forge import *
def lantern(m,x,y,z,s=1,hot='fire'):
    m.wicks.append((m.current,x,y,z,.52*s,.62*s,'warm' if hot=='fire' else 'ice'))
    for i,(dy,w,h,c) in enumerate([(-.46,.46,.13,'ink'),(-.35,.67,.12,'brass'),(0,.52,.62,hot),(.35,.68,.10,'gold'),(.46,.79,.13,'teal'),(.58,.51,.12,'patina'),(.68,.24,.14,'iron')]):
        m.box(c,x,y+s*dy,z,w*s,h*s,w*s)
    for a in (-1,1):
        for b in (-1,1):m.box('umber',x+a*.265*s,y,z+b*.265*s,.07*s,.64*s,.07*s)
    m.box('glow' if hot=='fire' else 'edge',x,y,z+.266*s,.13*s,.37*s,.02*s)
def crest():
    m=make('lynx')
    # stepped ruff, copper mask and the split tufts of a northern lynx
    m.ring('ink',0,0,-.08,1.88,.42,.49,24)
    m.ring('brass',0,0,.195,1.91,.13,.09,24)
    m.ring('gold',0,0,.23,1.75,.065,.09,24)
    for i in range(-7,8):
        m.box('navy' if i%2 else 'night',i*.223,0,-.13,.221,2*sqrt(1.81**2-(i*.223)**2),.24)
    for i in range(24):
        a=i*pi/12;m.box('gold' if i%3==0 else 'steel',1.915*cos(a),1.915*sin(a),.28,.102,.102,.08,a)
    for s in (-1,1):
        def b(c,x,y,w,h,z=.4,d=.19,ang=0):
            m.box(c,s*x,y,z,w,h,d,ang*s)
        b('ink',1.1,1.14,.86,1.26,.29,.45,-.28)
        b('brass',1.1,1.14,.69,1.1,.55,.13,-.28)
        b('umber',1.1,1.23,.37,.65,.64,.09,-.28)
        b('ink',1.35,1.91,.25,.68,.37,.35,-.34)
        b('steel',1.55,2.13,.105,.52,.39,.2,-.44)
        b('rust',.56,.31,1.13,1.63,.32,.49)
        b('brass',.66,.47,1.19,.73,.6,.18,-.12)
        for i in range(3):
            b('umber',.24+i*.23,.81+i*.08,.14,.42,.72,.09,.19)
            b('ink',1.13-i*.19,-.17-i*.32,1.04,.39,.46,.31,-.42)
            b('wool',1.13-i*.19,-.09-i*.32,.94,.33,.655,.14,-.42)
            b('rust',1.21-i*.18,-.05-i*.32,.19,.1,.76,.08,-.42)
        b('ink',.62,.21,.92,.4,.77,.1,.26)
        b('fire',.59,.195,.51,.174,.846,.07,.26)
        b('glow',.50,.18,.12,.19,.9,.047,.26)
        b('ink',.65,.21,.079,.223,.907,.027)
        b('gold',.43,-.11,.61,.22,.79,.15,-.35)
        b('snow',.283,-.46,.567,.41,.81,.41,.12)
        for i in range(2):b('gold',1.02,-.48-i*.115,.98,.05,1.02,.04,.05+i*.13)
    m.box('wool',0,-.73,.65,.91,.35,.42)
    m.box('iron',0,-.647,.89,.52,.062,.1)
    m.box('brass',0,.06,.82,.32,1.16,.22)
    m.box('ink',0,-.3,1,.46,.16,.18)
    m.box('ink',0,-.412,1,.24,.09,.15)
    m.box('glacier',0,-1.31,.27,.39,.39,.13,pi/4)
    for sign in (-1,1):
        m.box('gold',sign*.54,-1.36,.3,.45,.095,.082,sign*.55)
    # The carved animal lives on the ravine windlass alone (plate 05/6).
    # The copper trunnions touch the oak cheeks on either side of the
    # windlass. Keep both bolts behind the raised face of the dial.
    for sign in (-1,1):
        m.box('iron',sign*2.087,0,-.17,.339,.364,.417)
        m.box('patina',sign*2.079,0,.024,.191,.392,.156)
        m.box('gold',sign*2.079,0,.119,.096,.096,.069,pi/4)
    place('lynx',4136.5,88.36,-192.12,0,.68)
    m=make('beam')
    m.box('wood',0,0,0,11.8,.61,.63)
    m.box('oak',0,.37,0,12.4,.15,.87)
    m.box('snow',0,.5,0,12.35,.14,.86)
    for s in (-1,1):
        m.line('wood',(s*5.15,-1.95,0),(s*2.7,-.11,0),.34)
        m.line('brass',(s*5.15,-1.95,.19),(s*2.7,-.11,.19),.08)
        for i in (0,1,2):
            x=s*(2.27+i*1.35)
            m.box('iron',x,0,0,.21,.65,.68)
            m.box('gold',x,.04,.35,.09,.09,.08)
            m.box('gold',x,-.15,.35,.09,.09,.08)
        m.chain(s*3.48,-.31,.42,.7)
        lantern(m,s*3.48,-1.68,.42,.91)
        m.box('bark',s*5.12,-2.83,0,.71,5.74,.71)
        for y in (-.77,-1.98,-4.43,-5.47):
            m.box('brass',s*5.12,y,0,.82,.19,.82)
        m.box('iron',s*5.12,-5.04,0,.89,.62,.89)
        for h in range(3):
            m.box('oxide',s*5.12,-2.68-.45*h,.38,.21,.21,.11,pi/4)
    place('beam',3856.5,129.66,-68.5)
def signal():
    # Plate 01/5. W11 supplies the cage and the charcoal bed in both states.
    # Embers alone may breach the rim before the switch resets.
    m=make('blaze',186)
    for j in range(7):
        a=tau*(j-1)/6
        x=.55*cos(a) if j else 0
        z=.55*sin(a) if j else 0
        def lick(t,j=j,x=x,z=z):
            phi=t*tau*6+j*2.39
            h=.87+.147*sin(phi)+.15*cos(phi*1.5)
            r=rot(.163*sin(phi*.5),2,(x,0,z),(.054*sin(phi),0,.055*cos(phi)))
            r[:3,1]*=h
            return r
        m.part('flame'+str(j),lick)
        h=1.98 if not j else 1.24+.32*sin(a*3+1.6)
        for k,c in enumerate(('ruby','fire','glow','fire')):
            w=(.59 if j else .78)*(.98-.201*k)
            m.box(c,x+.065*k*cos(a),h*(.126+.23*k),z+.066*k*sin(a),w,h*.286,w,.125*sin(a*k),1)
    for j in range(6):
        def spark(t,j=j):
            n=(t*4+.316*j)%1
            r=rot(0,1,shift=(.79*cos(4.21*j+n)+.26*n,2.4*n+.11,.71*sin(4.21*j+n)))
            r[:3,:3]*=.12+.88*sin(pi*n)
            return r
        m.part('ember'+str(j),spark)
        m.box('fire',0,0,0,.082,.14,.08,pi/8)
    place('blaze',3830.5,157.073,-173.5,0,1,'signal','','lit:loop:cycle')
    m=make('basket')
    for y,r,c in [(0,.888,'iron'),(.246,1,'steel'),(.676,1.165,'ink'),(.766,1.184,'brass')]:
        m.ring(c,0,y,0,r,.119,.105,12,1)
    for i in range(12):
        a=pi*i/6
        m.box('iron',1.042*cos(a),.399,-1.042*sin(a),.11,.918,.148,-.353,2,spin=rot(a,1,origin=(1.042*cos(a),.399,-1.042*sin(a))))
        m.box('brass',1.197*cos(a),.589,-1.197*sin(a),.121,.121,.121,a,1)
    place('basket',3830.5,156.905,-173.5)
    m=make('arms',84,'swing')
    m.box('bark',0,0,-.52,.41,.42,1.14)
    m.box('oxide',0,0,-.34,.677,.68,.236,pi/4)
    m.box('iron',0,0,0,1.25,1.25,.42,pi/4)
    m.box('brass',0,0,.1,.93,.93,.39,pi/4)
    m.box('aqua',0,0,.31,.46,.46,.09,pi/4)
    for s in (-1,1):
        m.part('flag'+str(s),lambda t,s=s:rot(s*(-.8+1.33*(t*t*(3-2*t))),2))
        m.box('umber',s*1.75,0,0,3.5,.57,.23)
        m.box('ensign',s*1.98,0,.13,2.93,.42,.1)
        for i in range(3):
            m.box('wool',s*(2.11+i*.5),0,.211,.18,.41,.085,s*.23)
        m.box('fire',s*3.4,0,.18,.2,.39,.18)
    # A5 itself carries only the working fire basket. The first semaphore is at the far arch.
    place('arms',3895.31,149.14,-163.5,90,.8,'signal','','swing')
    place('arms',3998.5,149.29,-209.36,0,.72,'handle','','swing')
    place('arms',3943.29,81.97,-163.5,90,.75,'sluice','','swing')
    place('arms',4136.5,83.45,-163.74,180,.7,'weight','','swing')
    # A cantilevered sight vane. The arrow sits inside a stationary compass.
    m=make('vane',390)
    m.box('teal',0,1.52,0,.25,3.04,.25)
    for y in (.22,.42,1.9,2.11,2.94):m.box('brass',0,y,0,.39,.11,.39)
    m.box('gold',0,3.11,0,.31,.31,.31,pi/4)
    m.ring('brass',0,1.7,0,1.04,.09,.14,16,1)
    for j in range(4):
        m.box('ink',0,1.71,.57,.12,.08,1.12,spin=rot(j*pi/2,1))
        m.box('ice',0,1.82,1.05,.14,.14,.14,spin=rot(j*pi/2,1))
    m.part('pointer',lambda t:rot(tau*t+.44*sin(tau*t*3),1))
    m.box('steel',0,2.58,0,2.88,.13,.13)
    m.box('ensign',-1.06,2.58,0,.57,.54,.11)
    m.box('wool',-.86,2.58,0,.1,.49,.155)
    for s in (-1,1):m.box('gold',1.12,2.58+s*.155,0,.59,.19,.23,-s*.56)
def winch(m,x,y,z,r):
    m.ring('ink',x,y,z,r,.2*r,.42*r,16)
    m.ring('brass',x,y,z+.2*r,r,.085*r,.12*r,16)
    for j in range(8):
        a=j*pi/4
        m.box('patina',x+.5*r*cos(a),y+.5*r*sin(a),z,r*.93,r*.112,r*.21,a)
        m.box('gold',x+r*cos(a),y+r*sin(a),z+.29*r,.096*r,.1*r,.09*r)
    m.box('iron',x,y,z,.51*r,.51*r,.72*r,pi/4)
    m.box('gold',x,y,z+.4*r,.25*r,.25*r,.15*r)
def cable():
    m=make('rail')
    for s in (-1,1):
        m.box('steel',0,.02,s*.67,1,.079,.079)
        m.box('ink',0,-.085,s*.67,1,.09,.11)
    m=make('car',480)
    for s in (-1,1):
        for j in (-1,1):
            winch(m,s*1.09,.24,j*.67,.235)
            m.line('steel',(s*1.09,.24,.67*j),(s*1.55,-1.65,.9*j),.135)
            m.box('brass',s*1.09,.24,.83*j,.12,.12,.22)
        m.box('wood',s*1.09,.16,0,.21,.16,1.96)
    m.part('gondola',lambda t:rot(.034*sin(2*tau*t),0,(0,-1.58,0)))
    m.box('night',0,-2.76,0,3.46,.33,1.81)
    for s in (-1,1):
        m.box('oak',0,-1.69,s*.89,3.46,.16,.14)
        m.box('wood',s*1.63,-1.69,0,.16,.16,1.78)
        for i in range(3):
            m.box('teal',0,-2.51+i*.259,s*.87,3.38,.235,.14)
            m.box('patina',s*1.62,-2.51+i*.259,0,.15,.235,1.6)
        for j in (-1,1):
            m.box('brass',s*1.6,-2.23,j*.88,.18,1.26,.18)
            m.box('steel',s*.91,-2.23,j*.954,.165,1.26,.1)
            m.box('gold',s*.91,-2.52,j*1.03,.095,.1,.065)
        m.box('gold',0,-2.2,s*.98,.57,.57,.085,pi/4)
        m.box('ink',0,-2.2,s*1.04,.39,.39,.055,pi/4)
        m.box('aqua',0,-2.2,s*1.085,.18,.18,.05,pi/4)
    for i in range(3):
        m.box(['ensign','rope','navy'][i],i-.92,-1.74,0,.87,.91,.87,i*.09)
        m.box('wool',i-.92,-1.72,0,.09,.93,.92,i*.09)
    lantern(m,1.04,-1.03,.54,.75)
    # Only B2 carries a slung load. At A3 the guards show the colours, at D6
    # tools and empty irons are left on the line where the tracks turn.
    m=make('hook',330)
    for x in (-.41,.41):
        m.box('iron',x,.13,0,.24,.23,1.66)
        for z in (-.69,.69):m.box('brass',x,.234,z,.284,.272,.21,pi/4)
    m.part('pully',lambda t:rot(.06*sin(2*tau*t),0))
    for x in (-.41,.41):
        for z in (-.67,.67):m.line('steel',(x,.13,z),(0,-.7,0),.077)
    m.chain(0,-.66,0,.886,.096)
    m.box('oxide',0,-1.62,0,.407,.316,.25)
    m.box('gold',0,-1.62,0,.172,.177,.318)
    m.box('steel',0,-1.97,0,.148,.428,.14)
    m.ring('iron',.31,-2.131,0,.321,.16,.17,16,2,7,17)
    m.box('steel',.616,-2.057,0,.121,.313,.13,-.29)
    for x,y,z,width in [(3856.5,137.6,-119.5,24),(3948.5,151.8,-190.5,24),(4107.,100.16,-242.5,25)]:
        for i in range(width):place('rail',x+i-width/2+.5,y,z)
    place('car',3954.445,151.8,-190.5)
    for i in range(3):place('hook',4103.4+i*3.4,100.16,-242.5)
def build():
    crest();signal();cable()
if __name__=='__main__':build();save()
