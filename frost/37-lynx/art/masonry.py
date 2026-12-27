"""Structures from the Blue Watch concept boards. Native model space in blocks."""
from insignia import *
def icicles(m,x,y,z,length,seed=1,height=1):
    r=random.Random(seed)
    n=round(length*3.1)
    for i in range(n):
        xx=x+(i+.5-n*.5)*length/n
        if r.random()<.23:continue
        h=r.uniform(.2,1.14)*height*(1.3 if i%6==0 else .78)
        w=r.uniform(.113,.225)
        zz=z+r.uniform(-.083,.076)
        for k,c in enumerate(('rime','ice','edge')):
            m.box(c,xx,y-h*(k+.5)/3,zz,w*(1-.30*k),h*.345,w*(1-.28*k))
        m.box('snow',xx-w*.22,y-h*.175,zz+w*.52,.034,h*.28,.016)

def gate():
    m=make('springer')
    # 01. The snow-bearing cornice and two rows of alternating voussoirs
    # stand on the jambs of the timber lifting frame. 7+ blocks clear below.
    for sign in (-1,1):
        for h in range(10):
            x=sign*5.104
            m.box(['basalt','facet','basalt','iron'][h%4],x,.291+h*.583,-.04,1.088,.574,.982)
            if h in (1,7,9):
                m.box('oxide' if h==7 else 'iron',x,.569+h*.583,-.04,1.226,.146,1.132)
                m.box('brass',x,.564+h*.583,.548,.123,.123,.065,pi/4)
        for i in range(7):
            xx=sign*(4.544-.434*i)
            yy=3.426+2.128*sqrt(i/6)
            m.box('basalt' if i%2 else 'facet',xx,(5.94+yy)*.5,-.137,.462,6-yy,1.022)
            m.box('iron',xx,yy,.421,.486,.282,.274)
            m.box('wood',xx,yy+.142,.50,.483,.133,.217)
            m.box('oxide',xx,5.86,.358,.492,.23,.26)
        m.box('iron',sign*4.276,6.17,-.017,2.067,.61,1.262)
        m.box('oxide',sign*4.275,6.518,-.017,2.257,.16,1.393)
        m.box('snow',sign*4.275,6.674,-.018,2.421,.187,1.417)
        m.box('facet',sign*5.012,6.991,-.018,.727,.962,1.068)
        m.box('snow',sign*5.015,7.521,-.018,.833,.179,1.139)
        m.box('oxide',sign*5.015,7.32,-.018,.815,.228,1.124)
        # Recessed plaque
        m.framed(sign*5.1,1.274,.503,.981,.982,'basalt','iron')
        snowflake(m,sign*5.1,1.274,.659,.339,'edge')
        for q in range(3):
            m.box('snow',sign*(5.31-.23*q),.158-.041*q,.483,.61,.318-.088*q,.59)
        icicles(m,sign*4.424,6.595,.689,2.11,4+sign,.84)
    m.box('basalt',0,6.44,-.155,6.81,1.407,1.076)
    for i in range(-4,5):
        m.box('facet' if i%3 else 'basalt',i*.714,6.106,.385,.706,.574,.139)
        m.box('oxide',i*.714,6.659,.377,.704,.262,.241)
        m.box('snow',i*.714,7.241,-.085,.72,.24+.039*(i%3),1.291)
    m.box('iron',0,7.483,-.139,2.29,.552,1.118)
    m.box('oxide',0,7.742,-.139,2.38,.171,1.199)
    m.box('snow',0,7.887,-.126,2.516,.15,1.257)
    icicles(m,0,7.142,.554,6.33,142,.76)
    place('springer',3856.5,124,-68.5)
    # 06. Fixed metal surround at the escape passage. The middle remains
    # a normal 3 x 3 opening, so no additional lock appears at E3.
    m=make('egress')
    for s in (-1,1):
        m.box('wood',s*1.717,1.51,0,.467,3.027,.69)
        for y in (.22,.631,2.382,2.76):
            m.box('oxide',s*1.717,y,0,.518,.133,.764)
            m.box('brass',s*1.717,y,.413,.094,.084,.06)
        m.line('wood',(1.614*s,2.103,.108),(.815*s,3.146,.108),.222)
        m.box('steel',s*1.426,2.331,.246,.197,.133,.105)
    m.box('basalt',0,3.174,.033,4.267,.45,.755)
    m.box('oxide',0,3.441,.062,4.218,.17,.829)
    m.box('snow',0,3.596,.003,4.446,.189,.887)
    m.framed(0,3.237,.561,.837,.838,'iron','oxide')
    snowflake(m,0,3.237,.716,.352)
    for j in range(2):
        for s in (-1,1):
            m.box('edge',s*(.821+j*.357),3.22,.462,.232,.119,.071)
    place('egress',4080.33,72,-83.5,-90)
    place('egress',4105.5,72,-106.14,0,.99)

def aqueduct():
    m=make('weir')
    # 03/6. Continuous breakup through all three sluice openings; large
    # silhouette from C1 and another layer of details at walking distance.
    for i in range(-6,7):
        x=i*1.007
        m.box('basalt' if i%2 else 'iron',x,3.009,-.367,.999,6.02,1.08)
        for k in range(2):m.box('facet' if i%2 else 'basalt',x,6.196+.453*k,-.173,1,.447,1.344)
        m.box('oxide',x,6.92,-.13,1.019,.156,1.434)
        m.box('snow',x,7.115,-.141,1.021,.239+.027*(i%3),1.549)
    for j in range(-2,2):
        x=4.005*(j+.5)
        for h in range(8):
            m.box('basalt' if h%3 else 'facet',x,.44+.792*h,.213,.871,.779,1.4)
        for h in (.475,5.54,6.34):
            m.box('iron',x,h,.206,1.071,.258,1.543)
            m.box('oxide',x,h+.19,.206,1.151,.153,1.689)
        m.framed(x,4.819,1.02,.755,.752,'iron','oxide')
        snowflake(m,x,4.82,1.17,.251)
    r=random.Random(9204)
    for group in (-1,0,1):
        x=group*4.006
        m.box('ink',x,3.246,.239,3.132,5.444,.26)
        m.box('ice',x,3.153,.499,3.124,4.684,.35)
        for j in range(11):
            a=x+(j-5)*.274
            c=r.choice(['ice','blue','bluehi','glass','glass','rime'])
            h=4.44+r.random()*.91
            m.box(c,a,.56+h*.5,.837,.285,h,.404)
            m.box('rime',a,h+.496,.931,.295,.259,1.034)
            m.box('edge',a,1.23+r.random()*.61,1.01,.31,1.69,1.109)
            for k in range(2):
                m.box('rime' if k else 'edge',a+.089*k,1.996+2.5*r.random(),1.062,.056,r.uniform(.22,1.23),.063)
            m.box('snow',a,.486,1.383,.326,.244+.667*r.random(),.765)
        icicles(m,x,5.54,1.43,3.149,270+group,1.83)
        for s in (-1,1):
            m.box('wood',x+s*1.086,5.902,.886,.161,.395,.327)
            m.box('brass',x+s*1.086,5.989,1.081,.088,.093,.076)
        m.box('wood',x,5.909,.843,3.164,.251,.31)
        m.box('oxide',x,5.766,.883,3.137,.115,.298)
    for i in range(-1,2):lantern(m,i*4.006,6.463,.73,.583)
    place('weir',3910.5,99,-254.33)
    m=make('frozen_lip')
    for i in range(9):
        x=(i-4)*.547
        m.box('ice' if i%2 else 'edge',x,.227,-.02,.56,.47,.86)
        m.box('rime',x,.481,.057,.558,.181,1.059)
        m.box('snow',x,.593,-.038,.56,.077,1.08)
    icicles(m,0,.264,.478,4.86,36,1.022)
    for x,y,z,yaw,scale in [(3915.33,102.91,-253.18,0,.66),(3905.72,103.01,-253.18,0,.68),
                          (3961.5,116.93,-251.88,0,1.2),(3969.5,75.44,-157.01,180,.96),
                          (3909.5,102.34,-230.83,180,.95),(4018.5,104.37,-251.12,0,.84),
                          (4092.48,91.42,-192.64,90,.81),(4136.5,89.998,-193.0,0,.86)]:
        place('frozen_lip',x,y,z,yaw,scale)
    m=make('water_sill',280)
    for s in (-1,1):
        m.box('iron',0,.011,s*.38,2.994,.022,.093)
        for x in (-1.38,0,1.38):m.box('oxide',x,.026,s*.38,.159,.013,.12)
    m.box('glass',0,.006,0,2.996,.012,.697)
    for k in range(9):
        m.box('teal',-1.32+k*.33,.013,0,.30,.007,.65)
    for k in range(4):
        m.part('flow'+str(k),lambda t,k=k:rot(0,1,shift=(.23*sin(t*tau+k),.002*cos(t*tau+k),0)))
        m.box('ice',-.94+.61*k,.023,.167*(-1)**k,.292,.007,.052)
        m.box('edge',-.72+.61*k,.024,.077*(-1)**k,.143,.006,.036)
    for z in (-197.5,-194.5,-191.5,-188.5):
        place('water_sill',3895.5,85.007,z,90)
def buildMasonry():
    gate();aqueduct()
