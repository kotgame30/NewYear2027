"""Larger set pieces on the room walls. Set depths start at the solid pilaster.
The aim is to give each side room a silhouette of its own when seen from the aisle.
"""
from sets import *
from vignettes import panel

BAYS={
    'pit':('W',-.421,3.955,1),
    'tune':('E',-.13,3.86,1),
    'west':('N',0,4.822,0),
    'store':('N',0,3.126,0),
    'coats':('E',.678,4.63,1),
    'desk':('N',.275,4.924,0),
    'springs':('S',0,3.825,0),
    'back':('S',0,4.57,0),
    'orch':('E',0,4.487,1),
    'master':('W',0,4.469,1),
    'rest':('E',0,4.522,1),
    'lift':('S',0,5.63,0),
}
DETAILS=collections.defaultdict(list)

def piece(k,x=0,y=0,z=0,**kw):
    side,u,h,t=BAYS[k]
    s={'pit':.864,'store':.765}.get(k,1)
    q=panel(k,side,u+x*s,h+y*s,.5+t+z*s,size=s,**kw)
    DETAILS[k].append(q)
    return q

def arm(q,x,y,z,w,h,m):
    q.box(x,y,z,w,h,.098,m)
    q.box(x,y+.28*h,z+.063,w*.95,h*.21,.051,BRASS)

def pip(q,x,y,z,r,metal=BRASS):
    b=q.box
    b(x,y,z,r,r,.074,metal)
    b(x,y,z+.035,r*.619,r*.619,.063,UMBER)
    b(x,y,z+.067,r*.32,r*.32,.042,FIRE)

def lyre():
    # The stage boxes face away from the back benches. Fill their long
    # acoustic panel with a single suspended lyre behind the last row.
    q=piece('pit')
    b=q.box
    b(0,0,.045,5.657,3.547,.13,UMBER)
    b(0,-.021,.106,5.331,3.211,.079,WINE)
    for i in range(-10,11):
        b(.245*i,-.04,.151,.239,3.064,.044,PLUM if i%2 else WINE)
    for s in (-1,1):
        for h,w,d,m in ((1.753,6.45,.228,CHERRY),(1.602,5.71,.105,GOLD),(1.512,5.405,.065,BRASS)):
            b(0,h*s,.107,w,d,.18,m)
        b(s*2.886,0,.099,.206,3.479,.22,BRONZE)
        b(s*2.674,0,.122,.259,3.368,.193,WOOD)
        b(s*2.602,0,.223,.045,3.155,.044,BRASS)
        for t in (-1,1):
            b(2.917*s,1.486*t,.122,.425,.183,.263,GOLD)
            pip(q,2.898*s,1.738*t,.201,.172)
        # Velvet, gathered in a turned wooden cuff.
        for j in range(6):
            x=s*(2.564-.154*j)
            h=1.682-.052*j
            z=.256 if j%2==0 else .312
            b(x,1.585-h/2,z,.165,h,.133,(RED,WINE,SCARLET,WINE,RED,WINE)[j])
            b(x,1.614-h,z+.019,.168,.075,.172,BRASS)
            bottom=1.499-.084*j
            b(x,-1.558+bottom/2,z,.163,bottom,.125,WINE if j%2 else RED)
            b(x,-1.504+.035*j,z+.06,.164,.035,.093,GOLD)
        b(2.204*s,-.022,.314,.908,.184,.259,GOLD)
        pip(q,2.162*s,-.024,.461,.262)
        # Compound curves cut from horizontal sections in the lyre cheeks.
        for i,(x,w) in enumerate(((.555,.476),(.781,.39),(.938,.295),(1.021,.256),
                 (1.108,.239),(1.177,.23),(1.241,.219),(1.278,.234),(1.281,.267),
                 (1.25,.331),(1.15,.428),(.946,.392),(.856,.271))):
            y=-1.005+i*.174
            b(s*x,y,.3,w,.182,.238,GOLD)
            b(s*(x+w*.296),y,.422,w*.256,.178,.044,BRASS)
        b(s*.803,1.177,.347,.237,.21,.24,BRONZE)
        pip(q,s*.823,1.117,.471,.141)
    b(0,-1.126,.297,1.448,.285,.255,BRONZE)
    b(0,-1.326,.297,1.114,.119,.265,BRASS)
    arm(q,0,-.921,.433,1.466,.121,GOLD)
    arm(q,0,.637,.427,2.336,.168,BRONZE)
    for j in range(-4,5):
        h=.828+(.193 if j%2 else .135)
        b(j*.153,-.151,.387,.019,1.59,.024,IVORY)
        b(j*.153,h-.227,.371,.038,.238,.094,BRONZE)
        b(j*.153,h-.111,.375,.104,.104,.129,GOLD)
        q.stud(j*.153,.64,.501,LEMON,.049)
    # A slow pair of carved feather ornaments swings from the outer pins.
    for s in (-1,1):
        b(1.534*s,1.389,.336,.114,.117,.354,BRONZE)
        p=piece('pit',1.534*s,1.388,.482,mode=1,period=154+s*15,phase=s*.12,amount=4.4*s)
        chain(p,0,0,0,.511,BRASS)
        p.box(0,-.665,0,.155,.325,.075,TEAL)
        p.box(0,-.825,0,.089,.125,.082,FOAM)
        p.box(0,-.823,.052,.04,.268,.044,GOLD)
        p.stud(0,.01,.037,BRASS,.046)

def escapement():
    # A weighted metronome: the pendulum crosses the scale; its counterweight
    # passes in a slot above the foot. The tooth is fixed to the pendulum.
    q=piece('tune')
    b=q.box
    b(0,-1.554,.086,3.867,.252,.225,UMBER)
    b(0,-1.415,.179,3.747,.082,.218,BRASS)
    b(0,-1.291,.145,3.149,.186,.244,CHERRY)
    b(0,1.286,.055,2.256,.259,.193,WOOD)
    for i in range(13):
        y=-1.146+i*.19
        w=2.979-.128*i
        b(0,y,.048,w,.194,.143,UMBER)
        b(0,y,.124,w-.184,.194,.074,NAVY if i>2 else WOOD)
        for s in (-1,1):
            b(s*(w-.08)*.5,y,.163,.161,.193,.165,GOLD)
            b(s*(w-.233)*.5,y,.201,.074,.193,.105,BRASS)
            if i>=4:
                wide=(i-4)%4==0
                b(s*(w-.598)*.5,y,.176,.209 if wide else .093,.042,.044,FOAM if wide else TEAL)
    b(0,1.277,.174,1.523,.209,.204,GOLD)
    b(0,1.414,.182,1.26,.105,.214,BRASS)
    b(0,1.507,.05,.611,.123,.149,CHERRY)
    b(0,1.598,.07,.224,.114,.171,GOLD)
    for i in range(-5,6):
        b(.134*i,-.514,.181,.074,.126 if i%2==0 else .081,.059,BRASS)
    for s in (-1,1):
        x=1.596*s
        b(x,-.407,.049,.153,2.106,.151,UMBER)
        b(x,-.135,.121,.092,1.366,.155,BRONZE)
        b(x,-.961,.166,.136,.66,.29,STEEL)
        for i in (-1,1):b(x,-.985+i*.262,.163,.183,.084,.331,BRASS)
        b(x,.665,.118,.329,.124,.235,GOLD)
        b(x,.812,.106,.227,.189,.221,BRONZE)
        pip(q,x,.812,.218,.153)
        q.stud(x,-.864,.311,FIRE,.063)
    b(0,-.849,.306,.179,.182,.379,BRONZE)
    p=piece('tune',0,-.849,.394,mode=1,period=52,amount=16)
    arm(p,0,0,0,.24,.231,BRONZE)
    p.box(0,.704,0,.083,2.425,.078,BRASS)
    p.box(0,1.896,0,.143,.097,.083,LEMON)
    p.box(0,-.328,.021,.275,.293,.154,STEEL)
    p.box(0,-.33,.102,.127,.045,.025,IVORY)
    p.box(0,1.021,.059,.399,.22,.141,GOLD)
    p.box(0,1.104,.089,.31,.149,.124,BRASS)
    p.box(0,1.01,.134,.361,.073,.047,TEAL)
    pip(p,0,0,.115,.319)

def blast():
    # A speaking trumpet wreathed in two fans of cut ice, high on the western balcony.
    q=piece('west')
    b=q.box
    for s in (-1,1):
        for j in range(7):
            x=s*(.9+.221*j)
            h=.58+.093*j
            y=.317-.069*j
            z=.061+.022*(j%2)
            b(x,y,z,.223,h,.154,TEAL if j%2 else NAVY)
            b(x,y+h/2,z+.019,.226,.083,.167,ICE)
            b(x,y-.5*h,z,.203,.062,.157,BRASS)
            b(x,y-h*.5-.135,z,.116,.218,.14,ICE)
            b(x,y-h*.5-.254,z,.054,.105,.087,STAR)
        b(1.233*s,.657,.121,.262,.752,.159,TEAL)
        b(1.223*s,1.012,.154,.311,.091,.169,GOLD)
        b(1.229*s,.892,.117,.072,.67,.211,FOAM)
        for t in range(4):
            b(s*(1.407+t*.218),.563+t*.086,.191,.259,.174,.159,BRONZE)
            b(s*(1.4+t*.218),.639+t*.086,.269,.222,.055,.077,BRASS)
    # Round backplate built in horizontal slices.
    for j in range(-10,11):
        w=math.sqrt(110-j*j)*.207
        b(0,j*.103,.078,w,.106,.192,NAVY)
    q.ring(0,0,.172,1.021,.151,.208,UMBER,12)
    q.ring(0,0,.293,.928,.083,.087,GOLD,11)
    for i in range(12):
        a=pi*i/6
        q.stud(.983*cos(a),.983*sin(a),.33,FOAM if i%3==0 else BRASS,.087)
    b(-.377,-.141,.267,.641,.12,.23,BRONZE)
    for t in (-1,1):
        b(-.503+t*.195,-.144,.333,.056,.213,.197,BRASS)
    for j in range(6):
        x=-.17+j*.097
        y=-.117+j*.062
        h=.209+.115*j
        b(x,y,.27,.112,h,.256,GOLD if j%2==0 else BRONZE)
        b(x,y+h/2,.397,.106,.068,.049,BRASS)
    b(.393,.237,.302,.093,.821,.247,BRASS)
    b(.441,.227,.303,.063,.713,.262,SHADOW)
    b(.498,.215,.258,.047,.481,.187,TEAL)
    b(.64,.22,.232,.036,.16,.12,STAR)
    b(.585,.409,.237,.036,.121,.141,FOAM)
    b(.585,.032,.237,.036,.12,.141,FOAM)
    # One wire and the horizontal cradle support the weathered horn.
    b(.073,-.357,.211,.091,.27,.143,BRONZE)
    b(-.128,-.515,.212,.723,.081,.187,BRASS)
    b(-.461,-.349,.274,.068,.273,.169,GOLD)

def bolt(b,x,y,z,r,paint,edge):
    # Rolled cloth with a stepped spiral end cap. The spindle rests in the shelf.
    b(x,y,z,r*1.98,r*1.151,.257,paint)
    b(x,y,z,r*1.57,r*1.624,.261,paint)
    b(x,y,z,r*1.06,r*2,.254,paint)
    for i,(dx,dy,w,h) in enumerate(((0,.687,.84,.114),(-.49,.34,.15,.752),(-.2,-.057,.654,.119),
                                    (.221,.076,.145,.374),(.333,.352,.344,.14),(.624,0,.158,.779),
                                    (.37,-.45,.594,.156),(-.16,-.634,.673,.136))):
        b(x+dx*r,y+dy*r,z+.136,r*w,r*h,.03,edge if i%3 else BONE)

def wardrobe_cart():
    # Stored backdrops use the three production colours. Open racks and
    # exposed spindles keep the outline distinct from a container.
    q=piece('store')
    b=q.box
    for s in (-1,1):
        x=1.383*s
        b(x,.048,.077,.173,2.875,.211,WOOD)
        b(x,.012,.191,.103,2.762,.117,BRONZE)
        b(x,-1.286,.154,.291,.266,.342,GOLD)
        b(x,1.137,.134,.309,.279,.291,CHERRY)
        for h in (-.818,.321,1.068):pip(q,x,h,.252,.14)
        # Loose, folded brocade tails on either side of the open frame.
        for j in range(5):
            u=(1.571+.16*j)*s
            h=.704+.101*j
            z=.107+(j%2)*.061
            b(u,1.256-h/2,z,.165,h,.151,(RED,WINE,RED,SCARLET,WINE)[j])
            b(u,1.232-h,z,.165,.058,.165,BRASS)
        b(1.878*s,1.331,.122,1.149,.201,.232,UMBER)
        b(1.889*s,1.409,.227,1.166,.053,.085,BRASS)
    for y in (-1.112,-.432,.263,.932):
        b(0,y,.131,2.731,.107,.342,WOOD)
        b(0,y-.024,.304,2.67,.071,.056,BRASS)
    for j,color in enumerate(((ROSE,WINE,TEAL,INK),(TEAL,NAVY,PLUM,TEAL),(WINE,RED,TEAL,WOOD))):
        for i,m in enumerate(color):
            x=(i-1.5)*.618
            bolt(b,x,-.78+.681*j,.162,.277,m,ICE if m in (NAVY,TEAL,INK) else CORAL)
    b(0,1.07,.077,2.846,.138,.222,BRONZE)
    for j in range(3):
        for s in (-1,1):
            b(s*(.732+j*.152),1.252+.141*j,.039,.249,.257,.142,WOOD)
            b(s*(.732+j*.152),1.36+.141*j,.135,.259,.078,.131,GOLD)

def wickets():
    # Stitched fan, high over the hanging costumes. Seven pleats on either side.
    q=piece('coats')
    b=q.box
    b(0,.348,.061,4.994,.207,.171,CHERRY)
    b(.03,.443,.141,4.943,.079,.153,GOLD)
    for s in (-1,1):
        for j in range(8):
            x=s*(.221+j*.296)
            h=(.391,.58,.716,.809,.734,.635,.539,.354)[j]
            b(x,.323-h*.5,.111+.06*(j%2),.305,h,.188,WINE if j%2 else RED)
            b(x,.318-h,.107+.071*(j%2),.305,.084,.202,BRASS)
            if j in (2,4,6):
                b(x,.241-h,.162,.077,.143,.089,GOLD)
                b(x,.093-h,.165,.116,.177,.12,BRONZE)
                b(x,.041-h,.185,.139,.068,.126,LEMON)
        b(s*.432,.638,.101,.148,.468,.206,BRONZE)
        b(s*.422,.843,.113,.231,.107,.252,BRASS)
    # A double white collar and empty gilded neck.
    b(0,.23,.198,.654,.699,.204,PLUM)
    b(0,.499,.248,.347,.563,.174,WOOD)
    b(0,.798,.284,.426,.067,.256,GOLD)
    b(0,.913,.21,.15,.199,.196,CHERRY)
    b(0,1.012,.228,.243,.097,.192,BRASS)
    for s in (-1,1):
        for t in range(4):
            x=s*(.292-.054*t)
            b(x,.453-.114*t,.34,.187,.134,.118,BONE if t%2 else IVORY)
        b(.249*s,-.202,.277,.138,.225,.186,TEAL)
    pip(q,0,-.076,.392,.236)

def tension():
    # Counterweights are moved by the two ends of the same chain.
    q=piece('desk')
    b=q.box
    b(0,.417,.05,4.144,.208,.185,SLATE)
    b(0,.366,.146,4.196,.077,.106,BRASS)
    b(0,.255,.128,3.719,.103,.188,UMBER)
    b(0,.02,.114,.277,.488,.233,BRONZE)
    for s in (-1,1):
        x=1.727*s
        b(x,.033,.064,.209,1.213,.185,SHADOW)
        b(x,.154,.119,.342,.379,.189,STEEL)
        b(x,-.267,.128,.123,.973,.148,BRONZE)
        b(x,-.766,.164,.455,.166,.175,GOLD)
        pip(q,x,.168,.201,.248)
        for j in range(4):
            b(x-s*.161,-.16-j*.142,.089,.125 if j%2 else .237,.044,.116,BRASS)
        b(s*.998,-.051,.153,.045,.726,.042,BRASS)
        b(s*.777,-.051,.153,.045,.726,.042,STEEL)
        b(s*.881,.105,.061,.159,.246,.209,BRONZE)
        p=piece('desk',s*.889,-.358,.204,mode=7,amount=.206*s,period=134)
        p.box(0,0,0,.49,.59,.19,TEAL if s>0 else WINE)
        p.box(0,-.334,0,.565,.078,.247,BRASS)
        p.box(0,.3,0,.526,.063,.227,GOLD)
        for i in (-1,1):
            p.box(.189*i,0,.056,.048,.599,.144,BRONZE)
        pip(p,0,0,.12,.183)
    b(0,-.105,.142,.551,.547,.113,SHADOW)
    b(0,-.105,.22,.131,.126,.178,STEEL)
    p=piece('desk',0,-.105,.277,mode=1,period=134,amount=32)
    p.ring(0,0,0,.36,.078,.134,GOLD,7)
    for j in range(8):
        x=.352*cos(j*pi/4);y=.352*sin(j*pi/4)
        p.box(x,y,0,.136,.137,.103,BRASS)
        if j%2:
            for i in range(4):p.box(x*(.2+i*.225),y*(.2+i*.225),0,.085,.086,.097,BRONZE)
    p.box(0,0,0,.209,.211,.19,WOOD)
    pip(p,0,0,.117,.184)

def make():
    lyre();escapement();blast();wardrobe_cart();wickets();tension()
    springs();glasses();staff();drill();portal();floorboard()
def springs():
    # Three bench vices, not identical: their steel, copper and gilt springs
    # breathe at different rates while the sliding jaws follow the last coil.
    q=piece('springs')
    b=q.box
    b(0,0,.048,3.966,2.053,.145,UMBER)
    b(0,0,.112,3.76,1.93,.115,WOOD)
    for s in (-1,1):
        b(0,.989*s,.177,4.228,.162,.287,BRONZE)
        b(0,1.106*s,.045,4.426,.073,.153,BRASS)
        b(2.029*s,.034,.102,.136,2.038,.251,BRONZE)
        for t in (-1,1):pip(q,2.012*s,.996*t,.336,.138)
    for j in range(3):
        x=(j-1)*1.227
        metal=(BRONZE,STEEL,GOLD)[j]
        highlight=(CORAL,ICE,BRASS)[j]
        b(x,0,.182,1.053,1.821,.129,SHADOW)
        b(x,.783,.291,.839,.176,.281,metal)
        b(x,.694,.269,.701,.083,.301,highlight)
        b(x,-.832,.27,.87,.191,.221,BRONZE)
        for s in (-1,1):
            b(x+s*.368,-.035,.316,.044,1.683,.079,metal)
            b(x+s*.379,.85,.327,.122,.122,.206,BRASS)
        b(x,-.028,.298,.092,1.455,.091,STEEL)
        n=6+j
        amp=.102-.013*j
        period=119+23*j
        p=piece('springs',x,.663,.34,mode=8,period=period,phase=j/3,amount=amp)
        for i in range(n):
            gap=1.156/n
            y=-i*gap
            p.box(-.126,y-.08*gap,.044,.251,.061,.092,highlight)
            p.box(.13,y-.236*gap,.044,.285,.063,.091,metal)
            p.box(.239,y-.401*gap,.016,.083,.079,.173,metal)
            p.box(.119,y-.515*gap,-.052,.228,.062,.047,highlight)
            p.box(-.129,y-.668*gap,-.052,.295,.062,.046,metal)
            p.box(-.245,y-.875*gap,.019,.083,gap*.433,.17,metal)
        p=piece('springs',x,-.493,.34,mode=7,period=period,phase=j/3,amount=-1.156*amp)
        p.box(0,0,0,.88,.133,.227,metal)
        p.box(0,-.071,.102,.579,.059,.068,highlight)
        p.stud(0,.019,.121,FIRE,.058)
    b(0,1.179,.093,1.554,.086,.221,CHERRY)
    for s in (-1,1):b(.526*s,1.289,.067,.153,.216,.184,BRASS)

def glasses():
    # Twin shutters of the optical workbench. An enamel highlight is inlaid
    # as a stepped diagonal instead of painting a flat disc over the wall.
    q=piece('back')
    b=q.box
    arm(q,0,.736,.043,4.213,.182,BRONZE)
    b(0,.752,.027,4.333,.085,.133,UMBER)
    for s in (-1,1):
        x=.867*s
        b(x,.621,.043,.115,.475,.143,UMBER)
        b(x,.493,.139,.247,.175,.227,BRASS)
        b(x,-.011,.032,1.034,1.125,.114,SHADOW)
        for i in range(-5,6):
            w=.21*math.sqrt(31-i*i)
            b(x,i*.109,.136,w,.114,.149,(NAVY,TEAL)[s==1])
        q.ring(x,0,.199,.701,.161,.143,BRONZE,9)
        q.ring(x,0,.296,.668,.067,.088,BRASS,8)
        q.ring(x,0,.231,.544,.065,.096,JADE,6)
        for i in range(4):
            b(x-.307+i*.088,.098+i*.078,.239,.116,.102,.055,ICE if i in (0,3) else STAR)
        b(x+.252,-.213,.231,.069,.076,.058,FOAM)
        b(x+.305,-.153,.23,.089,.056,.055,TEAL)
        for i in range(3):
            b(x+s*(.683+.114*i),.086+i*.076,.158,.146,.114,.138,GOLD)
        b(s*1.871,.228,.061,.134,.516,.184,STEEL)
        pip(q,s*1.872,.434,.148,.154)
    b(0,0,.119,.557,.131,.245,BRONZE)
    b(0,.025,.22,.295,.147,.175,GOLD)
    pip(q,0,.024,.319,.127)

def staff():
    # The orchestra arch has two U-shaped tuning forks and a baton's ball joint.
    q=piece('orch')
    b=q.box
    b(0,.068,.04,4.46,.508,.144,UMBER)
    b(0,.286,.138,4.57,.097,.142,BRONZE)
    b(0,-.173,.139,4.669,.067,.154,GOLD)
    for s in (-1,1):
        x=1.986*s
        b(x,-.709,.059,.64,1.422,.144,WINE)
        b(x,-1.246,.155,.497,.099,.149,GOLD)
        b(x,-1.396,.028,.486,.141,.196,CHERRY)
        for t in (-1,1):
            b(x+t*.154,-.652,.158,.085,.837,.143,BRASS)
            b(x+t*.151,-.228,.199,.094,.108,.197,BONE)
        b(x,-1.03,.168,.325,.103,.155,GOLD)
        b(x,-1.129,.176,.083,.147,.132,BRASS)
        for i in range(5):
            n=s*(.462+.241*i)
            b(n,.049,.14,.091,.253,.069,BRONZE)
            b(n,.097,.203,.139,.083,.074,BRASS if i%2 else IVORY)
    b(0,.068,.18,.637,.334,.111,CHERRY)
    b(0,.053,.271,.193,.181,.22,BRONZE)
    p=piece('orch',0,.062,.322,mode=1,period=59,amount=19)
    p.box(0,.263,0,.042,1.053,.048,IVORY)
    p.box(0,.789,0,.091,.147,.053,BONE)
    p.box(0,-.232,0,.102,.27,.108,BRONZE)
    p.box(0,-.379,0,.136,.096,.139,BRASS)
    pip(p,0,.006,.064,.186)

def drill():
    # Two opposed screw clamps and square nuts either side of the door to the master.
    q=piece('master')
    b=q.box
    b(0,.167,.031,4.682,.284,.141,WOOD)
    b(0,.079,.136,4.726,.093,.162,BRONZE)
    b(0,.294,.098,2.364,.135,.211,BRASS)
    for s in (-1,1):
        x=2.029*s
        b(x,-.654,.061,.534,1.808,.162,CHERRY)
        b(x,-.606,.149,.112,1.606,.161,STEEL)
        for i in range(7):
            h=-.154-i*.148
            b(x,h,.197,.26,.067,.114,BRASS if i%2 else BRONZE)
            b(x+.073*s,h-.029,.277,.138,.049,.09,GOLD)
        b(x,-1.242,.184,.441,.206,.259,BRONZE)
        b(x,-1.39,.139,.601,.087,.266,BRASS)
        b(s*1.433,.206,.167,.27,.152,.173,UMBER)
        pip(q,s*1.426,.194,.245,.173)
        for j in range(4):
            b(s*(.384+.211*j),-.011,.155,.123,.119,.12,STEEL)
            b(s*(.384+.211*j),-.104,.165,.046,.138 if j%2 else .081,.055,BRASS)
    b(0,-.03,.176,.321,.564,.174,UMBER)
    pip(q,0,.002,.276,.237)

def portal():
    # The last safe landing. The silk comes apart high in the middle and
    # gathers against the posts of the real exit, not over the interaction.
    q=piece('rest')
    b=q.box
    b(0,1.467,.042,6.348,.194,.252,CHERRY)
    b(0,1.601,.091,6.564,.084,.219,GOLD)
    b(0,1.327,.057,6.254,.099,.173,BRASS)
    for s in (-1,1):
        for j in range(13):
            x=s*(.129+j*.223)
            h=.371+.207*math.sin(pi*j/5)+.568*(1-math.cos(pi*j/12))
            z=.163+.034*(j%3)
            b(x,1.364-h*.5,z,.228,h,.195,(RED,WINE,SCARLET,WINE)[j%4])
            b(x,1.338-h,z,.228,.076,.211,BRASS)
            b(x,1.43-h,z+.018,.228,.034,.206,GOLD)
            if j%3==2:
                b(x,1.208-h,z,.038,.214,.059,BRONZE)
                b(x,1.108-h,z,.097,.083,.086,BRASS)
        for j in range(6):
            x=s*(1.799+.213*j)
            h=2.12+.391*math.cos(j*pi/4)
            z=.156+.079*(j%2)
            b(x,.071-h/2,z,.217,h,.217,WINE if j%2 else RED)
            b(x,.095-h,z,.216,.078,.261,BRASS)
            b(x,.226-h,z+.041,.215,.039,.222,BRONZE)
            b(x,.47,.057,.218,.863,.16,PLUM)
        b(s*2.347,-.568,.279,1.353,.234,.246,GOLD)
        b(s*2.348,-.569,.371,1.293,.108,.107,BRASS)
        pip(q,s*2.201,-.537,.46,.268)
        b(s*3.13,.436,.06,.192,2.088,.201,CHERRY)
        for j in range(3):
            b(s*(.611+j*.219),.946+j*.076,.311,.217,.243,.134,GOLD)
            b(s*(.611+j*.219),.909+j*.076,.366,.206,.068,.093,BRASS)
    # A smaller relative of the proscenium crest.
    b(0,1.077,.235,.496,.387,.319,BRONZE)
    for i,w in enumerate((.606,.876,.977,.946,.854,.698,.509,.262)):
        b(0,1.142-i*.129,.365,w,.13,.224,GOLD)
        for s in (-1,1):b(s*(w-.061)*.5,1.158-i*.129,.473,.064,.148,.056,BRASS)
    for s in (-1,1):
        b(.203*s,.794,.492,.246,.109,.066,SHADOW)
        b(.192*s,.79,.525,.129,.045,.031,LEMON)
        b(.317*s,.866,.5,.068,.071,.047,SHADOW)
    b(0,.558,.474,.098,.317,.08,BRASS)
    b(0,.391,.49,.263,.061,.051,SHADOW)

def floorboard():
    # A pointer in the same position at both landings. The machine is read
    # from the real slab column, including half-height steps and restart.
    for k,height in [('lift',5.428),('orch',5.431)]:
        q=panel(k,'S',0,height,.5)
        DETAILS[k].append(q)
        b=q.box
        b(0,.0,.057,4.657,.923,.157,UMBER)
        b(0,.034,.119,4.516,.798,.136,STEEL)
        b(0,0,.191,3.349,.449,.047,SHADOW)
        for j in range(-7,8):
            b(.201*j,.074,.222,.042,.174 if j%7==0 else .094,.023,IVORY if j%7==0 else GOLD)
        for s in (-1,1):
            b(0,.48*s,.16,4.756,.073,.116,GOLD)
            b(s*1.684,0,.19,.085,.628,.073,BRONZE)
            b(s*2.257,0,.179,.088,.764,.074,BRASS)
            b(s*1.97,0,.19,.419,.567,.082,TEAL if s<0 else WINE)
            for i in range(3):
                b(s*1.97,s*(.138-i*.064),.238,.066+.103*i,.071,.046,FOAM if s<0 else LEMON)
            b(s*1.97,-s*.104,.24,.085,.163,.071,BRASS)
            for t in (-1,1):pip(q,s*2.256,t*.426,.205,.168)
        b(0,-.238,.215,3.271,.075,.069,BRONZE)
        p=panel(k,'S',0,height,.774,mode=20,amount=1.407)
        DETAILS[k].append(p)
        p.box(0,-.229,0,.256,.143,.122,GOLD)
        p.box(0,-.121,0,.071,.201,.066,BRASS)
        p.box(0,.018,.036,.053,.272,.05,FIRE)
        p.box(0,.185,.021,.095,.082,.084,IVORY)
