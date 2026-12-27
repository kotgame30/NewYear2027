from watch import *
def sled():
    m=make('sled')
    for s in (-1,1):
        m.box('oak',0,0,s*.81,4.76,.18,.19)
        m.box('steel',0,-.116,s*.81,4.76,.056,.17)
        m.line('oak',(2.31,.0,s*.81),(2.9,.63,s*.81),.17)
        m.line('gold',(2.82,.58,s*.81),(2.82,.84,s*.81),.18)
        for x in (-1.84,-.63,.63,1.84):
            m.line('wood',(x-.15,.06,s*.81),(x,.66,s*.81),.14)
            m.box('brass',x,.59,s*.81,.24,.14,.24)
        m.box('ensign',.27,.83,s*.97,4.77,.25,.13)
        m.box('gold',.27,.97,s*.97,4.77,.055,.14)
        m.line('oak',(-1.92,.51,s*.82),(-2.51,1.69,s*.82),.135)
        m.box('wood',.0,.62,s*.82,4.12,.15,.21)
        m.chain(s*1.65,2.4,s*.91,1.43,.064)
        m.chain(s*1.65,2.4,-s*.91,1.43,.064)
    m.box('brass',-2.51,1.71,0,.2,.17,1.88)
    for i in range(-5,6):m.box('oak',.42*i,.72,0,.39,.11,1.91)
    for i,(x,c,h) in enumerate([(-1.4,'teal',.73),(-.42,'oak',1.04),(.37,'rope',.58),(1.17,'navy',.86)]):
        m.box(c,x,.78+h/2,0,.77,h,1.48)
        for s in (-1,1):m.box('leather',x+s*.22,.78+h/2,0,.079,h+.06,1.53)
        m.box('gold',x,.92+h*.3,.76,.19,.16,.069)
    lantern(m,1.99,1.21,.17,.79)
    place('sled',3821.5,134.18,-120.5,90,.93)
def drying():
    m=make('laundry',240)
    for i in range(-6,6):
        x=i*1.01;y=.8*(x/6)**2
        m.line('rope',(x,y,0),(x+1.01,.8*((x+1.01)/6)**2,0),.06)
    for j in range(7):
        x=(j-3)*1.51;y=.8*(x/6)**2
        for s in (-1,1):m.box('oak',x+s*.26,y-.026,0,.09,.22,.11,s*.15)
    for j in range(7):
        x=(j-3)*1.51;y=.8*(x/6)**2
        m.part('cloth'+str(j),lambda t,j=j,y=y:rot(.13*sin(tau*(2*t+j*.12))+.04,0,(0,y,0)))
        c=['indigo','ensign','wool','ensign','indigo','navy','wool'][j]
        if j%2==0:
            m.box(c,x,y-.66,0,.77,1.24,.104)
            for s in (-1,1):
                m.box(c,x+s*.493,y-.49,0,.24,.83,.11,s*.26)
                m.box('wool',x+s*.588,y-.88,0,.245,.14,.135,s*.26)
            m.box('wool',x,y-1.17,0,.79,.087,.13)
            # Folded wool collars, fur edging, a belt and stitch on both sides.
            trim='oak' if c=='wool' else 'wool'
            for s in (-1,1):
                m.box(trim,x+s*.209,y-.105,0,.492,.201,.189,-s*.295)
                m.box('leather',x+s*.117,y-.141,0,.116,.127,.208,s*.78)
                m.box('leather',x,y-.786,s*.064,.787,.085,.043)
                m.box('brass',x,y-.786,s*.087,.129,.125,.032)
                for k in range(2):
                    m.box('brass',x,y-.235-.128*k,s*.059,.054,.054,.043,pi/4)
                for k in range(4):
                    m.box(trim,x+.195,y-.494,s*.069,.214,.031,.023,k*pi/4)
                m.box('leather',x+s*.232,y-.918,0,.13,.23,.131,s*.177)
            m.box('leather',x,y-1.228,0,.779,.038,.129)
        else:
            for s in (-1,1):
                m.box(c,x+s*.27,y-.48,0,.33,.84,.14)
                m.box(c,x+s*.385,y-.87,0,.56,.27,.15)
                m.box('paper',x+s*.27,y-.19,0,.34,.12,.17)
    place('laundry',3948.5,148.98,-141.5)
    place('laundry',3948.5,149.15,-131.5,180)
def kitchen():
    m=make('kettle')
    for y,r,c in [(0,.68,'iron'),(.22,.91,'ink'),(.44,1,'iron'),(.65,1.05,'teal'),(.88,1.07,'patina'),(1.09,1.04,'brass'),(1.28,1.12,'gold')]:
        m.ring(c,0,y,0,r,.28,.238,16,1)
    m.box('iron',0,.02,0,1.23,.17,1.23)
    m.box('rust',0,.91,0,1.51,.44,1.51)
    for s in (-1,1):
        m.ring('brass',s*1.27,1.04,0,.35,.105,.15,10)
        m.line('brass',(s*1.19,1.33,0),(s*.46,2.28,0),.13)
        m.box('iron',s*.39,2.37,0,.16,.31,.16)
    m.box('steel',0,2.31,0,1.03,.15,.15)
    m.chain(0,3.04,0,.71)
    m.box('wood',0,3.02,0,7,.21,.23)
    for s in (-1,1):
        m.chain(s*3,3.02,0,1.63)
        lantern(m,s*3,.84,0,.86)
        for i in range(3):
            x=s*(1.46+i*.53)
            m.line('rope',(x,2.96,0),(x,2.61,0),.058)
            for j,(w,h,c) in enumerate([(.44,.19,'ice'),(.2,.21,'steel'),(.37,.43,'edge'),(.34,.24,'teal')]):
                m.box(c,x,[2.57,2.41,2.11,1.79][j]+i*.08,0,w,h,.18)
            m.box('ink',x+.08,1.8+i*.08,.1,.07,.08,.05)
    place('kettle',3984.5,147.14,-142.5)
def compass():
    m=make('chronometer',420)
    m.ring('wood',0,0,0,1.35,.265,.41,20)
    m.ring('gold',0,0,.234,1.29,.125,.09,20)
    m.ring('ink',0,0,.04,1.08,.38,.28,20)
    m.box('night',0,0,.02,1.76,1.76,.25)
    for j in range(20):
        a=j*tau/20;large=j%5==0
        m.box('fire' if large else 'wool',1.075*cos(a),1.075*sin(a),.258,.283 if large else .128,.086,.084,a)
    for s in (-1,1):
        m.chain(s*.92,2.29,0,1.38)
        m.box('teal',s*1.98,0,0,1.15,.22,.27)
        lantern(m,s*2.46,-.59,0,.87)
    for k in (0,1):
        m.part('needle'+str(k),lambda t,k=k:rot((1 if k==0 else -2)*tau*t))
        m.box('red' if k else 'gold',.293,.0,.32+k*.1,1.13,.146,.094)
        m.box('wool',.72,0,.38+k*.1,.14,.15,.04,pi/4)
        m.box('brass',0,0,.35+k*.1,.27,.27,.14,pi/4)
    place('chronometer',3915.5,148,-163.5,90,.94)
    place('chronometer',4105.5,75.99,-138.5,180,.9)
def hall():
    m=make('tackle')
    m.box('wood',0,.07,0,7.37,.33,.35)
    for s in (-1,1):
        m.chain(2.94*s,0,0,1.3)
        lantern(m,2.94*s,-1.92,0,.9)
        m.box('brass',2.94*s,.07,0,.235,.38,.45)
        for i in range(3):
            x=s*(1.15+.47*i)
            m.box('steel',x,-.69,0,.116,1.89,.12,s*.22)
            m.box('brass',x+s*.19,-1.51,0,.38,.15,.13,s*.22)
            m.box('edge',x+s*.28,-1.72,.0,.24,.4,.14,s*.22)
    winch(m,0,-.62,0,.74)
    m.ring('gold',0,-1.67,0,.28,.09,.17,10,2,2,10)
    place('tackle',3999.5,143.5,-231.5)
    place('tackle',3915.5,149.7,-169.5,0,.74)
def buildBarracks():
    sled();drying();kitchen();compass();hall()
