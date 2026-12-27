"""Fly tower, fluted revolving capstan, the two lead weights and the wedge of moving chain."""
from sets import *
from spans import spans
AXLE=(63,31,20)
CORD=(54,3,24)
def part(anchor,point,mode=0,**kw):
    return Part(anchor,point,mode=128+mode,**kw)

def bearing(anchor,x,y,d,depth):
    """Fixed pillow block behind a toothed wheel. Axis is parallel to world north.
    Keep the rotating arms clear of the stationary upper and lower bearing straps.
    """
    assert depth>.47
    q=part(anchor,(x,y,d))
    b=q.box
    b(0,0,-.5*(depth+.098),.584,.588,depth-.078,STEEL)
    b(0,0,-.232,.721,.724,.168,BRASS)
    if depth<1:
        b(0,0,-depth+.12,1.312,1.32,.277,UMBER)
        for i in (-1,1):
            b(0,i*.513,-depth+.28,1.326,.115,.106,BRONZE)
            for s in (-1,1):q.stud(.487*s,.508*i,-depth+.34,BRASS,.11)
        return
    b(0,0,-depth,1.559,1.504,.472,UMBER)
    b(0,0,-depth+.227,1.203,1.192,.357,BRONZE)
    b(0,0,-depth+.426,.759,.771,.156,STEEL)
    for i in (-1,1):
        for j in (-1,1):
            q.stud(i*.508,j*.508,-depth+.429,BRASS,.146)
    # Bronze retaining collars along the shaft, visible from the side decks.
    for k in range(1,math.ceil(depth)-1):
        b(0,0,-k-.18,.724,.725,.155,BRONZE)
        b(0,0,-k-.282,.66,.654,.059,GOLD)
    for i in (-1,1):
        b(0,i*.665,-depth+.16,2.18,.212,.46,GOLD)
        b(0,i*.651,-depth+.418,1.726,.05,.077,BRASS)
    if x==43:
        # Two iced-in bolts. The other end of the shaft is on the solid ice.
        for i in (-1,1):
            b(1.279*i,0,-depth,.439,2.406,.729,WOOD)
            for j in (-1,1):
                b(1.28*i,.854*j,-depth+.02,.533,.368,.795,BRONZE)
                q.stud(1.28*i,.854*j,-depth+.421,BRASS,.162)
        b(0,0,-depth-.148,2.965,.419,.371,SHADOW)
    if x==57:
        # A long cantilever disappearing into the rock at x=61, d=14.
        b(1.464,0,-depth-.015,5.156,.92,.727,WOOD)
        b(1.46,.478,-depth+.055,5.161,.12,.714,BRONZE)
        for i in (1,3):
            b(i+.127,0,-depth,.216,1.09,.835,BRONZE)
            q.stud(i+.127,.02,-depth+.421,BRASS,.151)
        a=part(anchor,(x+2.06,y-1.339,d+depth-.011),roll=-26)
        a.box(0,0,0,4.489,.458,.412,CHERRY)
        a.box(0,-.216,.066,4.477,.1,.326,BRONZE)
        b(3.872,-1.23,-depth,.636,3.69,.728,WOOD)
        b(3.872,-2.16,-depth,.721,.437,.807,BRONZE)
    if x==88:
        # Yoke fastened to the post at x=86, d=24 and the cliff at x=90, d=22.
        b(0,0,-depth-.104,4.711,.892,.819,WOOD)
        for sign,reach in [(-1,6.865),(1,4.827)]:
            b(2*sign,0,-(depth+reach)*.5,.638,.847,reach-depth+.296,UMBER)
            b(2*sign,0,-depth,.734,1.124,.895,BRONZE)
            q.stud(2*sign,0,-depth+.477,BRASS,.22)
            a=part(anchor,(x+sign*1.301,y-.69,d+depth-.131),roll=-35*sign)
            a.box(0,0,0,1.779,.24,.341,BRONZE)
            b(sign*2,-.592,-depth,.418,1.335,.423,CHERRY)

def winch():
    # Physical ratio: a 4.65 m stroke drives the 3.2 m drum through ~83 degrees.
    x,y,d=71.5,20.5,9.
    r=3.2;travel=4.65
    for s in (-1,1):
        q=part(AXLE,(x,y,d+s*.848),mode=1,period=390,amount=-math.degrees(travel/r))
        q.ring(0,0,0,r,.76,.53,BRONZE,16)
        q.ring(0,0,-s*.311,r-.3,.35,.146,GOLD,14)
        q.ring(0,0,-s*.406,r-.77,.16,.12,BRASS,11)
        for i in range(16):
            u,v=cos(pi*i/8),sin(pi*i/8)
            q.box(u*3.13,v*3.13,-s*.17,.32,.32,.66,GOLD)
            q.box(u*2.83,v*2.83,-s*.412,.183,.183,.193,FIRE if i%2==0 else SHADOW)
        q.box(0,0,0,5.86,.42,.49,GOLD)
        q.box(0,0,0,.42,5.86,.49,GOLD)
        for i in (-1,1):
            for j in (-1,1):
                for k in range(1,6):q.box(.343*i*k,.343*j*k,0,.528,.528,.47,BRONZE)
    q=part(AXLE,(x,y,d),mode=1,period=390,amount=-math.degrees(travel/r))
    q.ring(0,0,0,r-.25,.36,1.52,SHADOW,13)
    for k in range(-2,3):q.ring(0,0,k*.28,r-.15,.27,.112,BRASS if k in (-2,2) else GOLD,11)
    q.box(0,0,0,1.3,1.3,3.52,UMBER)
    q.box(0,0,1.823,.982,.982,.279,BRASS)
    q.box(0,0,1.982,.473,.473,.224,FIRE)
    q=part(AXLE,(x,y,d))
    q.box(0,0,-1.653,1.48,1.48,2.4,BRONZE)
    for i in (-1,1):
        q.box(i*4.29,0,-1.818,2.89,.576,.702,GOLD)
        q.box(i*3.81,0,-1.4,.639,2.98,1.96,UMBER)
        q.box(i*3.81,0,-.339,.368,2.44,.34,BRASS)
    for i in (-1,1):
        # The two visible chains pay out in opposite directions from the groove.
        cx=x+i*r
        cy=1.5-i*7.7
        length=y-cy-1.96
        q=part(AXLE,(cx,y,d),mode=8,period=390,amount=i*travel/length)
        q.box(0,-length*.5,0,.12,length,.12,BRONZE)
        for t in range(int(length/.52)):
            q.box(0,-t*.52-.23,0,.251 if t%2 else .158,.238,.166 if t%2 else .235,GOLD)
        q=part(AXLE,(cx,cy,d),mode=7,period=390,amount=-i*travel)
        for j in range(-2,3):
            q.box(0,j*.834,0,2.364,.805,1.758,SLATE if j%2==0 else STEEL)
            q.box(0,.348+j*.834,0,2.408,.065,1.793,ICE)
            q.box(.412*i,.052+j*.834,.893,.587,.296,.043,STEEL if j%2==0 else SLATE)
        for v in (-1,1):
            q.box(0,v*2.061,0,2.61,.224,2.047,GOLD)
            q.box(0,v*2.203,0,2.012,.133,1.66,UMBER)
            for u in (-1,1):
                q.box(v*.949,0,u*.912,.235,4.4,.161,BRASS)
                q.box(v*1.109,0,u*.896,.112,4.426,.162,BRONZE)
                q.box(v*.949,u*2.081,1.026,.167,.167,.121,FIRE)
        q.box(0,2.441,0,.632,.524,.546,BRONZE)
        q.box(0,2.445,.282,.289,.264,.098,FIRE)
        q.box(0,0,0,2.51,.413,2.036,BRONZE)
        diamond(q,0,0,1.05,.64,FIRE)
        # Guide rope behind the lead weights. Held on both solid yokes.
        q=part(AXLE,(cx,0,11.02))
        for s in (-1,1):
            q.box(1.406*s,-.6,0,.126,44,.143,UMBER)
            for h in (-22,-10,2,14,21):q.box(s*1.406,h,0,.43,.728,1.05,GOLD)
    for i in (-1,1):
        q=part(AXLE,(x+i*6.51,y+1.5,11),mode=3,amount=i*360,period=360)
        gear(q,1.85,GOLD if i<0 else BRONZE)
        bearing(AXLE,x+i*6.51,y+1.5,11,.676)
def cable(ax,ay,bx,by,d,anchor):
    mid=((ax+bx)/2,(ay+by)/2,d)
    q=part(anchor,mid,roll=math.degrees(math.atan2(by-ay,bx-ax)))
    dist=math.hypot(by-ay,bx-ax)
    q.box(0,0,0,dist+.049,.114,.132,BRONZE)
    q.box(0,.084,.013,dist+.036,.055,.116,GOLD)
def pulley_houses():
    for s in spans:
        upper=s.id=='gallery'
        anchor=AXLE if upper else CORD
        d=s.d
        base=(60,80,96,112) if upper else (26,40,54)
        for sign in (-1,1):
            # Leave a clear span where each landing turns onto the walk.
            bays=base if sign<0 else (base[0]-2,*base[1:-1],base[-1]+2)
            plane=d+sign*2.475
            for i,v in enumerate(bays):
                y=s.heights[v]
                q=part(anchor,(v,y,plane))
                q.box(0,2.466,0,.416,7.64,.388,WOOD)
                q.box(0,-1.277,sign*.927,.573,.617,2.18,UMBER)
                for k in (0,2,5.822):q.box(0,k,0,.596,.307,.541,GOLD)
                q.box(0,6.239,0,.812,.239,.71,BRASS)
                q.box(0,6.529,0,.343,.468,.282,FIRE)
                q=part(anchor,(v,y+5.881,plane-sign*.335),mode=1,period=379,amount=9*sign)
                gear(q,.49,GOLD)
                # A swinging lantern outside the pedestrian envelope.
                q=part(anchor,(v+.56,y+5.64,plane+sign*.17),mode=1,period=114+i*16,amount=5.1,phase=i*.11)
                chain(q,0,0,0,1.43)
                q.box(0,-1.93,0,.457,.912,.457,FIRE)
                for h in (-1.47,-2.36):q.box(0,h,0,.722,.168,.701,BRONZE)
                for t in (-1,1):
                    for z in (-1,1):q.box(t*.237,-1.929,z*.237,.058,.933,.06,WOOD)
                if i<1:continue
                a=bays[i-1]
                def height(t):return 5.85+(1-t)*s.heights[a]+t*y-3.02*4*t*(1-t)
                for j in range(8):
                    ta,tb=j/8,(j+1)/8
                    cable(a+(v-a)*ta,height(ta),a+(v-a)*tb,height(tb),plane,anchor)
                    if j>0:
                        x=a+(v-a)*ta
                        if sign==1 and min(abs(x-s.left),abs(x-s.right))<1.6:continue
                        q=part(anchor,(x,height(ta),plane))
                        z=height(ta)-s.heights[round(x)]+1.06
                        q.box(0,-z/2,0,.084,z,.087,UMBER)
                        q.box(0,0,0,.27,.291,.242,GOLD)
                        q.box(0,-z,-sign*.469,.264,.284,1.22,GOLD if j%2 else BRONZE)
                    cable(a+(v-a)*ta,height(ta)-7.35,a+(v-a)*tb,height(tb)-7.35,plane,anchor)
            for i,v in enumerate(bays):
                if sign==1:continue
                q=part(anchor,(v,s.heights[v]-1.29,plane))
                q.box(0,0,2.46*sign,.474,.571,5.606,WOOD)
def skyline():
    # Fine ice needles and frosted, tapered aprons on the face visible from the walks.
    rng=random.Random(631)
    for x,d,y,h,anchor in ((42,13,-37,90,CORD),(93,20,-3,36,AXLE),(105,23,2,47,AXLE)):
        for t in range(1,h//18+1):
            for i in range(-2,3):
                if rng.random()<.19:continue
                k=y+t*18
                q=part(anchor,(x+i*.97,k-.46,d+t-3.48))
                height=rng.uniform(1.07,4.77)
                for j in range(5):
                    w=.62-j*.113
                    q.box(0,-(j+.5)*height/5,0,w,height/5,w,TEAL if j<2 else FOAM)
                    q.box(w*.36,-(j+.5)*height/5,w*.507,w*.162,height/5,.035,STAR)
    for x,y,d,a in ((43,19,10,CORD),(30,-3,14,CORD),(57,-9,10,CORD),(88,14,17,AXLE)):
        q=part(a,(x,y,d),mode=3,amount=360 if y<0 else -360,period=450+x)
        gear(q,2.43,GOLD)
        bearing(a,x,y,d,{43:5.48,30:.66,57:3.34,88:4.114}[x])
def lamps():
    a=(103,-31,74)
    for s in (-1,1):
        for rear in (False,True):
            x=103+s*(11.72 if rear else 10.77)
            d=71 if rear else 55
            # Bronze barn doors at a fixed focus. Axis pitched towards the wing footlights.
            q=Part(a,(x,-19.35,d),yaw=s*(-140 if not rear else -40),pitch=64)
            q.box(0,0,0,1.23,1.14,1.38,SHADOW)
            q.box(0,0,-.382,1.307,1.19,.25,GOLD)
            q.box(0,0,.534,1.376,1.23,.38,BRONZE)
            q.box(0,0,.756,1.024,.916,.102,STEEL)
            q.box(0,0,.82,.776,.788,.076,STAR if rear else FIRE)
            for t in (-1,1):q.box(t*.672,0,.86,.17,1.139,.58,WOOD)
            q=Part(a,(x,-19.35,d))
            for t in (-1,1):
                q.box(t*.876,.626,0,.188,1.564,.207,BRONZE)
                q.box(t*.81,0,0,.31,.351,.398,GOLD)
            q.box(0,1.49,0,1.927,.234,.228,GOLD)
            chain(q,0,6.146,0,4.595)
def make():
    winch();pulley_houses();skyline();lamps();balance();ticket();dresscircle()
def balance():
    x,y,d=40,6,7
    # The two faces give the same physical instruction from either direction.
    for sign in (-1,1):
        for side in (-1,1):
            q=part(CORD,(x+sign*.514,y+1.5,d+side*2),yaw=sign*90)
            q.box(0,0,.026,.964,.898,.122,BRONZE)
            q.box(0,0,.115,.833,.755,.1,UMBER)
            n=2 if side==-1 else 1
            for k in range(n):
                xx=(k-(n-1)*.5)*.352
                for j in range(-2,3):
                    q.box(xx+sign*side*(.097-abs(j)*.093),j*.11,.173,.125,.11,.041,FIRE if side==-1 else STAR)
            for s in (-1,1):q.box(s*.344,-.427,.092,.063,.071,.088,BRASS)
        q=part(CORD,(x+sign*.533,y+4.49,d),yaw=sign*90)
        for t in (-1,1):
            q.box(0,t*.484,0,7.37,.182,.13,BRONZE)
            q.box(0,t*.566,.031,7.51,.05,.11,BRASS)
            q.box(0,t*.422,.029,1.08,.071,.15,STAR)
        for t in range(-3,4):
            q.box(t-.481,0,0,.157,.846,.137,BRONZE)
            q.box(t+.481,0,0,.157,.846,.137,BRONZE)
            q.box(t,.35,.032,.875,.111,.094,UMBER)
            q.box(t,-.35,.032,.875,.111,.094,UMBER)
            if t!=0:q.stud(t,-.492,.093,FIRE,.063)
        for j in range(4):q.box(0,-.619-j*.102,.083,.15+j*.147,.115,.177,FOAM if j%2 else STAR)
        q=part(CORD,(x+sign*.706,y+4.5,d),yaw=sign*90,mode=9,amount=-1)
        for t in (-1,1):q.box(.46*t,0,0,.088,1.02,.09,BRASS)
        for t in (-1,1):q.box(0,.466*t,0,.945,.091,.083,BRASS)
        for side in (-1,1):
            q=part(CORD,(x+sign*.573,y+5.23,d+side*2.56),yaw=sign*90,mode=10,amount=-sign*97)
            gear(q,.61,GOLD)
            q=part(CORD,(x+sign*.044,y+4.84,d+side*3.48),yaw=sign*90)
            q.box(0,-2.16,-.02,.061,4.32,.06,UMBER)
            q.box(0,-4.29,-.019,.175,.1,.132,BRASS)
    for side in (-1,1):
        q=part(CORD,(x,y+2.68,d+side*3.48),mode=11,amount=.41*side)
        for h in range(-2,3):q.box(0,.215*h,0,.89,.206,.647,STEEL if h%2 else SLATE)
        for t in (-1,1):
            q.box(0,.526*t,0,.981,.096,.767,GOLD)
            q.box(0,0,.328*t,.942,.133,.096,BRONZE)
        q.box(0,0,0,.158,1.175,.725,BRASS)
        q.box(0,0,0,.931,1.082,.096,BRASS)
def ticket():
    a=(-4,68,2)
    rng=random.Random(236)
    for s in (-1,1):
        # The entrance was set into this particular hillside. Timber knees run up
        # to a deep layered eave, with cut ends, hammered nails and a snow lip.
        q=Part(a,(0,77.26,-5.7))
        for j in range(13):
            x=s*(.25+j*.5);y=-j*.254
            q.box(x,y,-.235,.506,.589,1.58,WOOD if j%2 else CHERRY)
            q.box(x,y+.312,-.234,.514,.236,1.65,NAVY)
            q.box(x,y+.559,-.186,.512,.34,1.809,ICE)
            q.box(x,y+.705,-.146,.529,.146,1.81,IVORY)
            q.box(x,y-.301,.423,.534,.086,.164,GOLD)
            if j%2==0:
                q.stud(x,y,.579,FIRE,.135)
                if j>=2:
                    n=rng.randint(1,5)
                    for k in range(n):q.box(x+.157*s,y+.327-.182*k,.741,.169-k*.031,.184,.174-k*.032,FOAM if k>2 else ICE)
        q.box(s*4.876,-4.36,-.23,.423,3.54,.793,WOOD)
        for j in range(9):q.box(s*(4.843-j*.235),-4.354+j*.236,-.193,.28,.591,.521,CHERRY)
        for j in (0,1,2):q.stud(s*4.876,-3.491-j*.941,.181,BRASS,.182)
        for j in range(3):
            # Layered fir fronds, tucked outside the five walkable treads.
            x=s*(5.17-.317*j)
            y=73.73+j*1.14
            q=Part(a,(x,y,-5.48-j*.056),mode=1,period=269+34*j,amount=1.27*s,phase=.21*j)
            for i in range(-4,5):
                h=-abs(i)*.138
                z=.127*(4-abs(i))
                size=.843+.046*(4-abs(i))
                q.box(i*.393,h,z,.48,.41,size,TEAL if (j+i)%2 else NAVY)
                q.box(i*.394,h+.228,z-.013,.482,.127,size+.15,ICE)
                q.box(i*.397,h-.173,z+.176,.31,.215,size*.83,NAVY)
                if i%3==0:
                    q.box(i*.392,h-.272,z+.34,.142,.252,.165,UMBER)
                    q.stud(i*.392,h-.383,z+.431,FIRE if j==0 else GOLD,.106)
        # Velvet pennants flank the entrance; the crest remains visible between them.
        for j in range(7):
            x=s*(3.74-j*.241)
            y=73.657-abs(j-3)*.125
            q=Part(a,(x,y,-4.018),mode=1,amount=1.29*s,phase=j/9,period=117)
            length=.553+.136*min(j,6-j)
            q.box(0,-length*.5,0,.257,length,.142,RED if j%2 else WINE)
            q.box(0,-length,0,.26,.086,.158,BRASS)
        q=Part(a,(s*3.19,73.64,-5.72),mode=1,period=163,amount=4.2*s)
        chain(q,0,.616,0,.621)
        q.box(0,-.353,0,.356,.588,.369,FIRE)
        for y in (0,-.656):q.box(0,y,0,.483,.121,.479,GOLD)
        for i in (-1,1):
            for j in (-1,1):q.box(i*.175,-.343,j*.18,.061,.612,.059,SHADOW)
        # A low gold handrail along the cut retaining wall.
        for k in range(8,15):
            height=71.063+max(0,(k-10)*.495)
            q=Part(a,(s*2.519,height-.387,-k))
            q.box(0,0,0,.13,.099,.967,BRONZE)
            q.box(0,.046,0,.14,.054,.966,BRASS)
            q.box(0,-.261,.394,.153,.432,.124,WOOD)
def dresscircle():
    # The outer arch and its two flanking balconies give the auditorium a
    # burgundy silhouette even from the far side of the illuminated rift.
    a=(98,-19,37)
    q=part(a,(103,-5.64,20.06))
    q.box(0,0,0,16.897,.542,.632,UMBER)
    q.box(0,.334,.04,17.4,.136,.69,BRASS)
    for i in range(-1,2):
        fringe(q,5.5*i,-.202,.194,5.49,2.14-.34*abs(i),RED,SCARLET,18)
    crest(part(a,(103,-6.937,19.41),size=1.5))
    for s in (-1,1):
        for j in range(3):
            u,v=103+s*(9.31+j*1.7),-6.1-j*.892
            q=part(a,(u,v,20.31),roll=-s*24)
            fringe(q,0,-.214,0,2.537,1.58+.21*j,WINE,RED,9)
            q.box(0,-.074,.12,2.756,.18,.16,BRASS)
        x=103+s*13.94
        q=part(a,(x,-12.78,19.568))
        q.box(0,-2.631,-.322,2.648,8.514,.296,WINE)
        for t in (-1,1):
            q.box(t*1.29,-2.73,-.125,.177,8.514,.34,GOLD)
            q.box(t*1.187,-2.73,-.065,.067,8.514,.389,BRASS)
        for i in range(-6,7):
            h=7.64+.316*abs(i)
            q.box(i*.19,1.5-h/2,0,.191,h,.167,RED if i%2 else WINE)
            q.box(i*.19,1.5-h,.105,.195,.213,.143,BRASS)
        q.box(0,1.54,0,3.54,.236,.419,BRONZE)
        face(part(a,(x,-14.873,19.339),size=1.402))
        q=part(a,(103+s*10.48,-9.438,19.6),mode=1,period=235,phase=s*.234,amount=3)
        chain(q,0,0,0,3.43)
        q.box(0,-4.232,0,1.16,1.611,1.16,FIRE)
        for u in (-1,1):
            q.box(0,-4.212+u*.88,0,1.581,.257,1.581,BRONZE)
            for v in (-1,1):q.box(u*.56,-4.212,v*.56,.123,1.79,.123,GOLD)
        q.box(0,-5.211,0,.79,.166,.79,BRASS)
        diamond(q,0,-5.64,0,.316)
        for j in range(5):
            q=part(a,(103+s*(j*2.761+1.385),-20.416,19.17))
            q.box(0,0,0,2.759,.273,.352,UMBER)
            q.box(0,.166,.008,2.771,.061,.419,GOLD)
            for k in (-1,0,1):
                q.box(k*.832,.536,0,.177,1.279,.152,BRONZE)
                q.box(k*.832,1.206,0,.248,.251,.245,BRASS)
            q.box(0,1.053,0,2.761,.177,.176,CHERRY)
            if j%2==1:fringe(q,0,-.12,.316,2.712,1.189,WINE,RED,11)
    # Rim the western dressing portals with the same masks and wine-coloured drapes.
    for a,x,y,d,w in (((12,16,35),12,21.08,29.3,9.3),((53,16,22),53,21.21,16.1,5.17),
                      ((24,-18,38),27,-12.93,28.28,7.23),((15,47,46),15,52.4,41.1,8.86)):
        q=part(a,(x,y,d))
        q.box(0,.014,0,w,.216,.346,WOOD)
        for s in (-1,1):fringe(q,s*.251*w,0,0,w*.5,.99,RED,WINE,13)
        for s in (-1,1):
            q=part(a,(x+s*w*.463,y-.6,d))
            chain(q,0,.643,0,1.325)
            q.box(0,-1.07,0,.32,.671,.324,FIRE)
            for h in (-.768,-1.42):q.box(0,h,0,.457,.149,.452,BRONZE)
        face(part(a,(x,y-.14,d-.327),size=1.26))

def belfry():
    # Pendants and the three mask banners hanging from the west-facing
    # gallery. All parts stay well outside the collision rails on both walks.
    a=(114,35,33)
    for j,d in enumerate((8,16,24)):
        for y in (-7.29,10.71,28.71):
            q=part(a,(117.348,y,d),yaw=-90)
            q.box(0,0,-.19,7.23,.246,.414,WOOD)
            q.box(0,-.137,.037,7.31,.119,.086,GOLD)
            for s in (-1,1):
                q.box(3.41*s,-.257,-.13,.36,.91,.412,BRONZE)
                q.stud(3.41*s,-.33,.092,FIRE,.187)
                fringe(q,1.671*s,-.124,-.054,3.257,1.35,WINE,SCARLET,10)
            if (j==1)==(y==10.71):
                # Longer central standard and mitred edge.
                q.box(0,-2.61,.092,2.214,4.981,.158,WINE)
                for s in (-1,1):
                    q.box(s*.977,-2.615,.207,.142,4.912,.128,BRASS)
                    for i in range(5):
                        q.box(s*(.049+i*.209),-5.571+i*.187,.108,.223,1.162,.184,RED if i%2 else WINE)
                        q.box(s*(.049+i*.209),-6.089+i*.187,.127,.225,.129,.229,GOLD)
                mask=part(a,(117.013,y-2.247,d),yaw=-90,size=1.417)
                face(mask,int(j==1))
                diamond(q,0,-4.157,.223,.62)
            else:
                q.ring(0,-.526,.17,.742,.143,.247,BRONZE,7)
                diamond(q,0,-.574,.34,.517)
            for jx in (-1,1):
                # Two drops and a real return pulley.
                chain(q,jx*2.59,2.301,-.062,2.259)
                q.ring(jx*2.59,2.6,.02,.359,.135,.309,BRONZE,5)
                q.stud(jx*2.59,2.62,.206,GOLD,.145)
