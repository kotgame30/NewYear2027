"""The house lighting booth above the reverse of the lower bridge.
All articulated parts pivot at the very same pins used by the optical simulation.
+Z points towards the mural. The lenses look out along local -Z.
"""
from sets import *
from flytower import CORD,part
from boxwalk import floor

def brasswork(x,s):
    pivot=x+.122*s,15.955,-31.92
    # The thrust bearing hangs one block below the canopy. Its stepped
    # square cut and bottom plate stay fixed while the yoke turns beneath.
    q=part(CORD,pivot)
    b=q.box
    b(0,1.966,-.155,.692,.168,.492,UMBER)
    b(0,1.817,-.153,.52,.139,.401,BRASS)
    b(0,1.429,-.166,.35,.683,.322,BRONZE)
    b(0,1.113,-.099,.461,.154,.393,GOLD)
    for h in (1.292,1.59,1.682):
        b(0,h,-.164,.42,.043,.376,BRASS)
    b(0,1.003,0,.589,.098,.704,UMBER)
    b(0,.925,0,.558,.078,.592,GOLD)
    b(0,.858,0,.244,.124,.24,STEEL)
    for i in (-1,1):
        for j in (-1,1):b(.227*i,.935,.284*j,.086,.093,.092,BRASS)
    # Azimuth bearing is separate from the transverse barrel bearing.
    q=part(CORD,pivot,mode=16,amount=s)
    b=q.box
    b(0,.816,0,.343,.081,.345,BRASS)
    b(0,.755,0,1.089,.126,.213,SHADOW)
    b(0,.807,0,1.083,.049,.218,BRONZE)
    for u in (-1,1):
        b(.506*u,.335,0,.104,.909,.151,BRONZE)
        b(.535*u,.465,.079,.055,.447,.041,BRASS)
        b(.509*u,.695,0,.162,.13,.244,GOLD)
        b(.493*u,0,0,.167,.246,.239,SHADOW)
        b(.432*u,0,0,.167,.114,.11,GOLD)
        b(.591*u,0,0,.086,.194,.186,BRASS)
        b(.646*u,0,0,.042,.083,.086,STEEL)
        q.stud(.508*u,.663,.129,BRASS,.066)
    # Fluted lamp house, cut into thin octagonal facets.
    q=part(CORD,pivot,mode=17,amount=s)
    b=q.box
    def shell(z,r,length,m):
        b(0,0,z,2*r,1.12*r,length,m)
        b(0,0,z,1.12*r,2*r,length,m)
        b(0,0,z,1.633*r,1.633*r,length,m)
    shell(.048,.36,.805,NAVY)
    for centre in (-.287,.351):
        shell(centre,.393,.089,BRONZE)
        shell(centre+.003,.401,.03,GOLD)
    for i in range(-2,3):
        for u in (-1,1):
            b(0,.363*u,.026+i*.116,.287,.022,.054,STEEL)
            if i:b(.366*u,0,.026+i*.116,.026,.29,.054,STEEL)
    b(0,0,0,.833,.13,.154,SHADOW)
    shell(.47,.308,.085,UMBER)
    q.ring(0,0,.514,.247,.057,.063,BRASS,6)
    for i in range(-2,3):
        b(0,.064*i,.522,.34-.028*abs(i),.036,.031,BLACK)
    shell(-.411,.327,.16,STEEL)
    shell(-.498,.307,.118,BLACK)
    q.ring(0,0,-.565,.339,.088,.113,BRONZE,7)
    q.ring(0,0,-.638,.35,.052,.061,BRASS,7)
    q.ring(0,0,-.67,.323,.039,.037,UMBER,7)
    for cue,m,core in ((30,INK,TEAL),(31,FIRE,LEMON),(32,STAR,FOAM)):
        q=part(CORD,pivot,mode=17,amount=s,condition=cue)
        for j,w in enumerate((.33,.463,.57,.621,.633,.62,.571,.463,.33)):
            q.box(0,(j-4)*.063,-.583,w,.064,.08,m)
        q.box(-.07,.065,-.632,.155,.14,.026,core)
        q.box(.035,.117,-.633,.072,.062,.025,IVORY)
        q.box(.087,-.093,-.634,.139,.058,.029,core)
    # Contact in the yoke is confined to the horizontal spindle.


def medallion(q,hot,scale=1):
    q.box(0,0,0,.865,.868,.079,BRONZE)
    q.box(0,0,.035,.775,.775,.054,TEAL if not hot else WINE)
    for i in (-1,1):
        for j in (-1,1):q.stud(.351*i,.351*j,.069,BRASS,.055)
    glyph=(['....+....','.+..+..+.','..+...+..','...###...','++.#*#.++','...###...','..+...+..','.+..+..+.','....+....']
        if hot else ['....+....','..+.#.+..','.+.+#+.+.','..++#++..','+###*###+','..++#++..','.+.+#+.+.','..+.#.+..','....+....'])
    q.tile(glyph,{'+':BRASS if hot else FOAM,'#':FIRE if hot else STAR,'*':IVORY},.073*scale,.077,.055)

def house_sign():
    # The gold eye repeats at each turn in the stair. A split iris shows the
    # warm and cold positions of the desk before the player reaches the box.
    for i,d in enumerate((4,-2,-8,-14)):
        y=floor(d)
        q=part(CORD,(35.5,y+4.49,d+.515),yaw=180)
        b=q.box
        b(0,0,0,3.54,.226,.103,UMBER)
        for s in (-1,1):
            b(1.47*s,.013,.046,.202,.71,.116,GOLD)
            b(1.47*s,-.413,.054,.248,.197,.133,BRONZE)
            for k in range(3):
                b(s*(.971-k*.081),.083-.16*k,.087,.764-.163*k,.138,.103,(BRASS,GOLD,BRONZE)[k])
            q.stud(1.459*s,.024,.121,FIRE,.13)
            for k in range(4):
                b(s*(1.027+k*.104),-.652-.161*k,.052,.134,.339,.187,BRONZE)
                b(s*(1.025+k*.104),-.621-.161*k,.149,.061,.291,.053,GOLD)
        # Timber braces occupy the outer halves of the arch at both ends.
        # Limit the cheek ornaments to the opening between those braces.
        q.boxes=[(x*.536,a,z,u*.536,h,d,m) for x,a,z,u,h,d,m in q.boxes]
        q.ring(0,0,.115,.427,.088,.123,BRASS,8)
        b(0,0,.066,.619,.624,.154,INK)
        for j in (-1,1):
            m=(FIRE if j==1 else STAR) if i==0 or i==3 else (FIRE if i==1 else STAR)
            b(.118*j,0,.159,.229,.226,.042,m)
            b(.074*j,.165,.161,.141,.099,.044,m)
            b(.074*j,-.165,.161,.141,.099,.044,m)
        # Return side, cut brass eyelets for the traveller walking back down.
        q=part(CORD,(35.5,y+4.161,d-.513))
        q.box(0,0,0,1.81,.223,.095,UMBER)
        for j in range(-2,3):q.stud(j*.355,0,.06,BRASS,.084)
        # Small bronze knees at the underside of the timber, kept clear of heads.
        for s in (-1,1):
            q=part(CORD,(35.5+s*.743,y+3.747,d),roll=s*-45)
            q.box(0,0,0,.668,.171,.446,BRONZE)
            q.box(.038*s,-.059,0,.562,.123,.454,GOLD)
    for x in (60,66):
        q=part(CORD,(x,14.48,-29.527))
        medallion(q,x==60)
        # Leave the actual lever visible and usable in either position.
        q.box(0,-.489,0,1.05,.075,.141,UMBER)
        q.box(0,-.54,.025,1.032,.04,.16,BRASS)
        for j in (-1,1):
            q.box(.387*j,-.992,.007,.101,.875,.111,BRONZE)
            for k in (-1,1):q.stud(.387*j,-.98+.294*k,.073,BRASS,.053)

def lunar_map():
    """Relief of a magpie over a midnight snow plain. Stepped brass edges
    catch the side light. The cuts in the sky double as a marionette string chart."""
    q=part(CORD,(63,15.03,-37.474),yaw=180)
    b=q.box
    b(0,0,0,10.741,4.137,.079,CHERRY)
    b(0,.01,.037,10.511,3.88,.063,NAVY)
    for s in (-1,1):
        b(0,1.993*s,.05,10.721,.133,.079,BRONZE)
        b(5.286*s,0,.054,.144,4.216,.087,BRONZE)
        b(5.159*s,0,.068,.071,3.896,.081,GOLD)
        b(0,1.882*s,.064,10.38,.058,.064,BRASS)
        for i in range(-6,7):
            q.stud(i*.833,s*1.996,.105,BRASS,.065)
    # Snow ridge, overlapping cuts of two heights, with a tiny lit ticket hut.
    for i in range(-24,25):
        a=abs(i)/24
        h=.27+a*a*.91+.151*(1+sin(i*1.253))
        b(i*.206,-1.775+h*.5,.076,.208,h,.034,TEAL if i%7 else JADE)
        b(i*.206,-1.765+h,.08,.209,.08,.039,STEEL if i%3 else FOAM)
        h=.083+.471*a+.052*sin(.44*i)
        b(i*.206,-1.784+h*.5,.106,.21,h,.039,ICE)
    for j in (0,1,2,3,4,5):
        h=.7+.04*(j%3);x=2.24+.477*j
        for sign in (-1,1):
            u,v=x*sign,-1.60+.08*j
            b(u,v+.284,.121,.092,.668,.05,CHERRY)
            for k in range(4):
                b(u,v+.352+k*h*.226,.137,.607-k*.129,h*.246,.054,NAVY if j%2 else TEAL)
                b(u,v+.445+k*h*.226,.141,.604-k*.129,.052,.054,ICE)
    q.tile(['...gg.....','..gggg....','.gggggg...','gggggggg..','..wuwwu...','..wffwf...','..wwwww...'],
           {'g':RED,'w':CHERRY,'f':FIRE,'u':GOLD},.095,.128,.057,-.51,-1.213)
    # Moon is built as an actual cut-out crescent, with no background square.
    for j in range(-10,11):
        x=math.sqrt(max(0,10.6**2-j*j))
        right=math.sqrt(max(0,9.26**2-(j-1.6)**2))
        width=min(2*x,max(0,5+x-right))
        if width>.1:b(-.07+(-x+width*.5)*.11,.397+.111*j,.109,width*.11,.111,.07,BRASS if j<-6 else LEMON)
    for i in range(25):
        j=1+i//2
        u=(1.34+.296*(j%12))*(-1 if i%2 else 1)
        v=.196+(math.sin(1.761*j+i*.873)+.85)*.712
        r=.098 if i%3 else .168
        b(u,v,.097,r,.033,.049,STAR if i%5 else FIRE)
        b(u,v,.101,.037,r,.052,IVORY)
    for j in range(2):
        sx=-1 if j else 1
        for u,v in ((1.85,.813),(3.498,1.354),(4.252,.74)):
            b(u*sx,(1.795+v)*.5,.098,.029,1.8-v,.047,GOLD)
            diamond(q,u*sx,v,.117,.187,FIRE if j==0 else STAR)
    # Ivory wing feathers, a glint of gold at the beak and a long iridescent tail.
    emblem=part(CORD,(63.117,15.216,-37.232),yaw=180,size=1.44)
    bird(emblem)
    q.box(.097,.255,.164,1.149,.557,.149,INK)

def valance():
    # The house crest is visible from the span. Above the seats, an embroidered
    # scallop hangs from the roof, with gold thread and a row of footlights.
    for s in (-1,1):
        q=part(CORD,(63+s*2.293,18,-31.49),yaw=180)
        q.box(0,.114,0,4.562,.273,.232,UMBER)
        fringe(q,0,.03,.024,4.614,1.037,RED,SCARLET,15)
        q.box(0,.021,.133,4.59,.091,.058,GOLD)
    q=part(CORD,(63,17.521,-31.401),yaw=180)
    q.box(0,.063,.078,1.365,1.34,.243,WINE)
    face(q,0)
    mark=q
    for s in (-1,1):
        q=mark
        q.box(0,.718*s,.086,1.481,.073,.237,GOLD)
        q.box(.705*s,0,.089,.073,1.38,.241,BRASS)
        q=part(CORD,(63+6.127*s,17.6,-31.467),yaw=180)
        q.box(0,.352,0,1.145,.286,.258,UMBER)
        for i in range(-2,3):
            h=1.557+.082*i*i
            q.box(.203*i,.251-h*.5,.019*(i%2),.204,h,.184,RED if i%2 else WINE)
            q.box(.203*i,.252-h,.018*(i%2),.205,.122,.207,GOLD)
        q.box(0,-.763,.017,1.05,.133,.277,BRASS)
        diamond(q,0,-.812,.165,.321,FIRE)

def louvers():
    # The booth's new fixed flood panels are made out of ordinary solid
    # froglight blocks. No lantern, lamp glass or wick is rescaled or repainted.
    from boxbuilder import work,platform,brackets,prior,cold,fire
    if not work:platform();brackets()
    for (x,y,d),name in sorted(work.items()):
        if name not in (fire,cold):continue
        def free(i,j,k):
            p=x+i,y+j,d+k
            return work.get(p,prior(p)).split('[')[0] in ('air','light')
        q=part(CORD,(x,y+.5,d))
        m=BRASS if name==fire else FOAM
        # A face is cut for every unobstructed side of the panel. Keep all
        # raised parts in a margin of 0.1 blocks, away from adjacent walkways.
        for dx,dd in ((1,0),(-1,0),(0,1),(0,-1)):
            if not free(dx,0,dd) or x in (60,66) and d==-29 and dd==-1:continue
            def bar(u,v,h,w,t,a,paint):
                q.box(dx*h+dd*u,v,-dd*h+dx*u,a if dx else w,t,w if dx else a,paint)
            for s in (-1,1):
                bar(0,s*.431,.519,.998,.132,.069,UMBER)
                bar(0,s*.369,.541,.993,.042,.062,m)
                bar(.439*s,0,.517,.117,.76,.081,BRONZE)
                bar(.409*s,.026,.568,.069,.589,.05,GOLD)
                bar(.348*s,.261,.524,.096,.178,.072,BRONZE)
                bar(.353*s,-.314,.523,.081,.082,.065,BRONZE)
                bar(.443*s,.424,.558,.093,.092,.057,m)
            if y>=17:
                for u in (-.148,.148):bar(u,.013,.51,.034,.742,.047,BRONZE)
            else:
                bar(0,-.201,.515,.779,.033,.052,BRONZE)
                bar(0,.29,.517,.584,.049,.054,GOLD)
                bar(0,.25,.521,.185,.184,.073,UMBER)
                bar(0,.238,.568,.09,.092,.043,m)
        if free(0,-1,0):
            for i,k in ((1,0),(0,1)):
                for s in (-1,1):
                    q.box(i*s*.382,-.53,k*s*.382,.248 if i else 1,.099,1 if i else .248,UMBER)
                    q.box(i*s*.27,-.564,k*s*.27,.043 if i else .59,.086,.59 if i else .043,m)
            q.box(0,-.604,0,.139,.118,.139,GOLD)
            for i,k in ((1,0),(0,1)):q.box(0,-.538,0,.534 if i else .033,.078,.033 if i else .534,BRONZE)
        assert q.boxes,(x,y,d)

def make():
    louvers()
    brasswork(61,1);brasswork(65,-1)
    house_sign()
    lunar_map()
    valance()
