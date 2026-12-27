from watch import *
def gauge():
    m=make('manifold')
    m.box('iron',0,0,0,5.33,1.58,.44)
    m.box('teal',0,0,.24,5.16,1.43,.107)
    for s in (-1,1):
        m.box('gold',0,s*.735,.295,5.22,.065,.09)
        m.box('brass',s*2.56,0,.29,.12,1.51,.12)
        for j in range(3):m.box('edge',s*2.57,(j-1)*.52,.38,.096,.096,.1,pi/4)
    for j in range(3):
        x=(j-1)*1.59
        m.ring('brass',x,0,.38,.551,.097,.18,16)
        m.ring('night',x,0,.34,.438,.18,.11,16)
        m.box('night',x,0,.33,.79,.79,.13)
        for i in range(-4,5):
            a=pi*.5+i*.32
            m.box('ruby' if i>2 else 'fire' if i< -2 else 'wool',x+.425*cos(a),.425*sin(a),.438,.087,.042,.044,a)
        # A journal for the two interchangeable needles. It meets both
        # the dial face and the moving pointer, behind the brass cap.
        m.box('iron',x,0,.457,.104,.104,.164,pi/4)
        m.line('patina',(x,-.69,0),((j-1),-1.42,0),.184)
        for k in range(3):
            on=k==1 or j==1 or k==j
            m.box('glow' if on else 'steel',x+(k-1)*.172,-.305,.48,.108,.103,.08)
    place('manifold',3929.5,81.79,-169.56)
    for on in (0,1):
        m=make('full' if on else 'low')
        a=.49 if on else 2.71
        m.box('signal' if on else 'ruby',.18*cos(a),.18*sin(a),0,.439,.075,.08,a)
        m.box('gold',0,0,.07,.155,.155,.112,pi/4)
    for i in range(3):place('low',3929.5+1.59*(i-1),81.79,-169.01,flag='dl_line'+str(i),alt='full')
    m=make('pipes')
    for s in (-1,1):
        m.box('teal',0,s*.48,0,7.86,.68,.72)
        m.box('patina',0,s*.48,.29,7.83,.42,.23)
        for i in range(-2,3):
            m.box('iron',i*1.82,s*.48,0,.18,.87,.88)
            m.box('brass',i*1.82,s*.48,.451,.1,.76,.045)
            for u in (-1,1):m.box('edge',i*1.82,s*.48+u*.285,.488,.122,.104,.049)
    for i in range(-3,4):
        for s in (-1,1):m.box('aqua',i+.07*s,-.48+.071*s,.424,.075,.226,.059,s*.6)
    place('pipes',3961.5,117.14,-241.5,90)
    place('pipes',3897.5,90.01,-191.5,90)
    place('pipes',3969.5,75.91,-163.5,90)
    place('pipes',3868.5,86.08,-195.5,-90,.91)
    m=make('drum',300)
    m.box('iron',0,0,0,3.98,.37,.31)
    for s in (-1,1):
        m.box('wood',s*1.76,1.59,0,.34,3.6,.41)
        m.box('brass',s*1.76,.11,0,.46,.61,.45)
        m.line('patina',(s*1.76,.2,0),(s*.56,1.57,0),.22)
    m.part('fan',lambda t:rot(tau*t))
    winch(m,0,0,.32,1.36)
    for j in range(8):
        a=j*pi*.25
        m.box('red' if j==0 else 'gold',.856*cos(a),.856*sin(a),.549,.65,.215,.126,a+.35)
    place('drum',3962.5,110.2,-195.5,-90,1,'wheel')
    place('drum',3868.5,86.85,-199.57,0,.81,'pump')
def ice():
    m=make('astrolabe',540)
    for i in range(6):
        a=i*pi/3
        x=3.55*cos(a);z=-3.55*sin(a)
        m.line('steel',(x,0,z),(.64*cos(a),5.31,-.64*sin(a)),.105)
        m.box('gold',x,.04,z,.425,.43,.43,pi/4)
        lantern(m,x,-.69,z,.85,'aqua')
        m.line('patina',(x,.11,z),(0,1.81,0),.12)
    m.ring('teal',0,0,0,3.56,.36,.33,24,1)
    m.ring('gold',0,-.153,0,3.38,.118,.089,24,1)
    m.ring('steel',0,.19,0,3.74,.147,.117,24,1)
    m.box('teal',0,4.76,0,.53,6.41,.53)
    for i in range(5):m.ring('brass',0,2+i*.64,0,.64,.18,.18,12,1)
    m.part('dial',lambda t:rot(t*tau,1))
    m.ring('brass',0,.015,0,2.44,.22,.21,24,1)
    for j in range(12):
        a=j*pi/6
        m.box('iron',1.22,.03,0,2.48,.13,.154,spin=rot(a,1))
        m.box('glacier' if j%2 else 'ice',2.45,-.49,0,.24,.89 if j%2 else 1.24,.24,spin=rot(a,1))
        m.box('aqua' if j%2 else 'glow',2.45,-.91 if j%2 else -1.08,0,.138,.42,.146,spin=rot(a,1))
    m.part('crystal',lambda t:rot(-tau*t,1,shift=(0,.13*sin(tau*t*4),0)))
    for i,c in enumerate(('glacier','ice','aqua','glacier','aqua','glow','glacier')):
        s=1.36-.315*abs(i-3)
        m.box(c,0,.57+(i-3)*.51,0,s,.55,s)
    place('astrolabe',3910.5,104.57,-241.5)
def hoist():
    for side in (-1,1):
        m=make('plus' if side<0 else 'minus')
        m.framed(0,0,0,1.51,.776,'navy' if side<0 else 'wine','brass')
        m.box('glow',-.378,0,.134,.364,.099,.071)
        if side<0:m.box('glow',-.378,0,.134,.099,.369,.073)
        for i in range(2 if side<0 else 3):m.box('glow',.09+i*.197,0,.144,.115,.39,.091)
        place('plus' if side<0 else 'minus',4136.5+side*4,85.51,-192.92)
    m=make('hoist')
    for s in (-1,1):
        winch(m,3*s,0,0,.856)
        m.box('wood',3*s,-.45,-.62,1.77,.27,.39)
        m.line('brass',(0,0,0),(3*s,.82,0),.115)
        m.line('iron',(0,-.35,0),(3*s,-.73,0),.125)
    m.box('teal',0,-.11,0,1.47,1.39,.38,pi/4)
    m.box('gold',0,-.11,.22,1.18,1.18,.18,pi/4)
    m.box('night',0,-.11,.32,1,1,.14,pi/4)
    for s in (-1,1):m.box('glow',0,-.11+s*.143,.412,.81,.11,.08)
    place('hoist',4136.5,89.88,-193.0)
def buildHydro():
    gauge();ice();hoist()
