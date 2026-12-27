"""Shallow practical scenery, fitted to individual solid wall bays.
Nothing here opens an inventory, covers a lever or represents a new reward.
"""
from vignettes import panel
from sets import *

# Room, wall, horizontal bay, lowest cell and thickness of existing pilaster.
SITES={
    'rubble':('W',1,2,0), 'cut':('N',0,2,0), 'fly':('E',-1,2,0),
    'glass':('E',0,1,0), 'back':('N',2,2,1), 'blind':('N',1,3,0),
    'low':('E',-1,2,0), 'drop2':('N',.333,2,0),
    'wardin':('N',0,2,0), 'board':('W',0,2,1), 'fake':('W',0,2,1), 'drop3':('N',0,2,0),
    'machine':('N',0,2,0), 'view':('E',0,2,0), 'cat':('E',0,2,0), 'lift':('N',-3,2,0),
    'metal':('W',0,2,0), 'stone':('E',0,2,0),
    'orch':('W',0,2,0), 'deaf':('S',0,3,0), 'side':('N',0,2,0),
    'shortcut':('W',0,2,1), 'stageway':('E',2,2,1)}

STUDIES=collections.defaultdict(list)

def wall(k,dx=0,dy=0,z=0,**kw):
    side,x,y,d=SITES[k]
    p=panel(k,side,x+dx,y+1+dy,.5+d+z,**kw)
    STUDIES[k].append(p)
    return p

def bearing(q,x,y,z=.145,r=.148):
    q.box(x,y,z/2,r,r,z+.047,BRONZE)
    q.box(x,y,z+.016,r*.588,r*.588,.061,BRASS)

def drum(q,r,metal=BRONZE,wood=WOOD):
    q.ring(0,0,0,r,.217*r,.087,metal,6)
    for s in (-1,1):
        for j in range(1,5):
            n=s*j*r*.152
            q.box(n,n,0,.187*r,.187*r,.053,wood)
            q.box(n,-n,0,.187*r,.187*r,.053,wood)
    q.box(0,0,0,.63*r,.63*r,.103,metal)
    q.stud(0,0,.055,GOLD,.231*r)

def workrooms():
    # Cracked sill. Projecting cut ends of two fallen posts run over layered
    # rubble. Between the posts, metal shoes and the lower half of an old cog.
    q=wall('rubble')
    b=q.box
    for j in range(9):
        x=(j-4)*.305
        h=(.79,.396,.58,.279,.35,.29,.813,1.08,1.54)[j]
        b(x,-.841+h/2,.016,.305,h,.183,(INK,SLATE,NAVY)[j%3])
        b(x,h-.827,.042,.318,.074,.276,STEEL if j%3==0 else ICE)
        if j%2==0:b(x+.072,-.895+h*.5,.123,.064,h*.58,.049,SHADOW)
    for x,y,a,length in ((-.475,.111,-26,1.894),(.33,.384,22,1.923)):
        p=wall('rubble',x,y,.158 if x<0 else .261,roll=a)
        p.box(0,0,0,length,.224,.119,CHERRY)
        p.box(0,.072,.062,length,.057,.032,OAK)
        for s in (-1,1):
            p.box(s*(length*.5-.183),0,0,.13,.256,.153,BRONZE)
            p.box(s*(length*.5-.183),0,.085,.064,.067,.039,GOLD)
    for j in range(5):
        a=pi*(.068+j*.191)
        b(.38+.393*cos(a),-.43+.393*sin(a),.248,.218,.193,.097,UMBER)
    b(.41,-.49,.254,1.18,.107,.166,WOOD)
    for j in range(3):b(.156+j*.384,-.697,.273,.418,.243,.177,(SLATE,INK,SHADOW)[j])

    # The paper pattern and sample bolts are opposite the large hinged shears.
    q=wall('cut')
    b=q.box
    b(0,0,.031,2.7,1.721,.133,EBO)
    for u in (-1,1):
        b(0,.832*u,.084,2.847,.093,.162,CHERRY)
        b(u*1.336,0,.084,.093,1.787,.161,WOOD)
    b(-.377,.036,.136,1.256,1.368,.083,BONE)
    b(-.392,.023,.174,1.165,1.271,.036,IVORY)
    for u in (-1,1):
        b(-.377,u*.693,.175,1.325,.113,.123,OAK)
        for j in range(7):
            x=-.377+u*(.24+.043*max(0,j-3))
            b(x,.455-.148*j,.197,.038,.09,.019,BRONZE)
        b(-.377+.096*u,.489,.198,.185,.054,.022,PLUM)
        b(-.377+.263*u,-.474,.198,.324,.049,.026,PLUM)
    b(-.377,0,.198,.026,.754,.026,PINK)
    for i,(m,r) in enumerate(((TEAL,SEA),(WINE,SCARLET),(PLUM,ROSE))):
        x=.498+.267*i
        length=1.062+.131*(i%2)
        b(x,0,.161,.24,length,.191,m)
        b(x-.059,0,.251,.078,length,.028,r)
        for s in (-1,1):b(x,s*.506*length,.162,.259,.095,.218,OAK)
        b(x,-.153,.187,.241,.097,.241,BRASS)
    b(-1.171,0,.154,.111,1.267,.128,GOLD)
    for j in range(8):b(-1.143,-.552+j*.151,.223,.066,.03,.021,SHADOW)

    # Winged casting for the transition to the high bridge. A tiny swinging
    # clapper hangs from the diagonal timber corbels.
    q=wall('fly')
    b=q.box
    for s in (-1,1):
        for j in range(6):
            x=s*(1.273-.202*j)
            y=-.21+j*.165
            b(x,y,.072,.264,.337,.181,CHERRY)
            b(x,y+.122,.12,.275,.093,.117,BRASS)
            b(x,y-.185,.127,.074,.278-.023*j,.11,BRONZE)
        for j in range(3):
            b(s*(.911-j*.117),-.587+.102*j,.028,.574,.144,.146,TEAL)
            b(s*(1.18-j*.117),-.571+.102*j,.113,.132,.093,.067,JADE)
        bearing(q,s*1.189,-.117,.191)
    b(0,.612,.083,.695,.211,.216,UMBER)
    b(0,.448,.124,.092,.331,.115,BRASS)
    for j in range(4):b(0,.227-j*.146,.159,.337+.072*j,.169,.207,GOLD if j in (0,3) else BRONZE)
    b(0,-.299,.181,.751,.094,.239,BRASS)
    p=wall('fly',0,-.245,.205,mode=1,period=107,amount=14)
    p.box(0,-.163,0,.072,.34,.074,UMBER)
    p.box(0,-.324,0,.151,.166,.144,GOLD)


def optics():
    # Spare lenses on felt, a pair of angle clamps, eyelids carved above the
    # blind box and a suspended shard just inside the cold balcony.
    q=wall('glass')
    b=q.box
    b(0,0,.026,.841,1.832,.128,TEAL)
    for s in (-1,1):
        y=s*.43
        b(0,y,.102,.755,.774,.071,NAVY)
        q.ring(0,y,.16,.29,.085,.122,BRASS,6)
        for j in range(-2,3):
            b(0,y+j*.081,.188,.449-.076*abs(j),.082,.107-.017*abs(j),FOAM if j==2 else SEA)
        b(-.116,y+.09,.247,.067,.117,.037,STAR)
        b(0,y-.308,.208,.68,.095,.15,WOOD)
        for u in (-1,1):bearing(q,.317*u,y-.263,.269,.093)
    for s in (-1,1):
        q=wall('back',2*(s-1))
        b=q.box
        b(0,0,.028,.212,1.739,.134,SHADOW)
        for i in (-1,1):
            b(0,.616*i,.102,.579,.127,.148,BRONZE)
            b(-.19*s,.552*i,.158,.099,.206,.11,BRASS)
            bearing(q,.165*s,.614*i,.209,.118)
        b(.129*s,.012,.141,.372,1.056,.129,WOOD)
        b(.129*s,.012,.199,.274,.913,.081,STEEL)
        for j in range(4):b(s*(.055+.055*j),-.156+.129*j,.239,.062,.27,.025,IVORY)
        q=wall('blind',s-1)
        b=q.box
        b(0,.04,.031,.742,1.46,.125,DARK)
        for j in range(7):
            x=s*(.096*(j-3))
            b(x,.314-.048*abs(j-3),.12,.105,.174,.084,TEAL)
            b(x,-.073+.052*abs(j-3),.158,.098,.068,.14,BRASS)
            if j%2==0:b(x,-.184+.05*abs(j-3),.17,.041,.171,.099,BRONZE)
        for v in (-1,1):b(.347*v,.07,.141,.078,1.37,.124,JADE)
        b(0,.698,.132,.789,.123,.131,GOLD)
        diamond(q,0,-.489,.139,.239)
    q=wall('low')
    b=q.box
    for i in range(5):
        h=(.394,.782,.947,.507,.645)[i]
        x=(i-2)*.164
        b(x,.798-h*.5,.014,.169,h,.177,TEAL if i%2 else SEA)
        b(x,.817-h*.5,.098,.073,h,.064,FOAM)
        b(x,.771-h,.071,.093,.132,.152,ICE)
    b(0,.805,.087,.829,.124,.234,ICE)
    b(0,.753,.176,.227,.121,.121,BRONZE)
    p=wall('low',0,.729,.232,mode=1,period=172,amount=6.9)
    chain(p,0,0,0,1.137,SLATE)
    diamond(p,0,-1.34,0,.338)
    # A roll of crimson silk, threaded through two rollers. The icy selvage
    # transitions into the colour used by the wardrobe one level below.
    q=wall('drop2')
    b=q.box
    for s in (-1,1):
        b(.945*s,.389,.036,.134,.793,.147,WOOD)
        b(.945*s,.766,.046,.179,.221,.248,UMBER)
    b(0,.691,.104,2.117,.18,.163,TEAL)
    b(0,.182,.111,2.022,.126,.184,UMBER)
    for j in range(11):
        x=(j-5)*.148
        h=1.071+.058*((7*j)%6)
        b(x,.626-h*.5,.104+.039*(j%2),.151,h,.129,WINE if j%2 else RED)
        b(x,.69-h,.18,.154,.081,.075,BRASS)
        b(x,.341,.211,.152,.108,.073,JADE if j%2 else SEA)
        b(x,.509,.211,.152,.201,.074,FOAM if j%2 else ICE)
        if j in (0,10):b(x,.142,.199,.061,.791,.107,GOLD)
    for j in range(8):
        x=-.348+j*.102
        y=-.279+.119*sin(j*.8)
        b(x,y,.23,.109,.123,.058,CORAL)
        b(x,y+.017,.257,.081,.048,.042,BRASS)
    for s in (-1,1):bearing(q,.966*s,.694,.208)


def costumes():
    # A tailor's half form. The right side has its finished rose-coloured
    # panels, the left retains the canvas and pinned paper pattern.
    q=wall('wardin')
    b=q.box
    b(0,0,.03,2.067,1.739,.15,WINE)
    for s in (-1,1):
        b(1.026*s,0,.096,.167,1.79,.187,CHERRY)
        b(0,s*.825,.099,2.295,.14,.196,UMBER)
        bearing(q,1.018*s,.824,.24)
        bearing(q,1.018*s,-.824,.24)
        for j in range(5):
            w=(.341,.477,.364,.26,.401)[j]
            b(s*w/2,.521-.166*j,.159,w,.167,.178,(IVORY if j%2 else BONE) if s<0 else (PINK if j%2 else ROSE))
        for j in range(5):
            w=.386+j*.067
            b(s*w/2,-.234-.109*j,.157,w,.11,.158,(OAK if j==4 else BONE) if s<0 else (BRASS if j==4 else RED))
        for j in range(4):b(s*(.087+j*.096),.531-.082*j,.26,.102,.069,.046,BRASS)
    b(0,.622,.172,.34,.187,.161,WOOD)
    b(0,-.011,.252,.07,1.393,.043,BRONZE)
    b(0,-.118,.253,.79,.095,.044,GOLD)
    for i in range(4):b(0,.259-.18*i,.279,.087,.074,.047,IVORY)
    b(-.76,.064,.159,.1,1.223,.141,BRASS)
    bearing(q,-.76,.615,.225,.089)
    for j in range(9):b(-.749,.581-.112*j,.241,.077,.028,.034,SHADOW)
    b(.749,.263,.146,.11,.793,.118,GOLD)
    q.ring(.749,-.157,.183,.098,.033,.066,BRASS,4)

    q=wall('board')
    b=q.box
    b(0,0,.015,2.52,1.819,.117,EBO)
    for j in range(8):
        h=1.208-.147*(j%3)
        b((j-3.5)*.298,.797-h*.5,.087,.302,h,.076,PINK if j%3==0 else WINE)
    for j in range(6):
        x=(j-2.5)*.412
        h=1.593-.15*(j%2)
        b(x,-.884+h*.5,.118,.332,h,.136,CHERRY if j%2 else WOOD)
        b(x-.117,-.883+h*.5,.181,.036,h,.026,OAK)
        b(x+.06,-.88+h,.116,.184,.236,.127,WOOD)
    for y,a in ((.33,-12),(-.21,15)):
        p=wall('board',0,y,.226 if y>0 else .307,roll=a)
        p.box(0,0,0,2.716,.241,.09,OAK if y>0 else CHERRY)
        p.box(0,.046,.05,2.653,.047,.03,BONE if y>0 else WOOD)
        for u in (-1,1):
            p.box(1.016*u,0,.048,.109,.116,.035,SHADOW)
            p.box(1.016*u,0,.073,.059,.058,.031,STEEL)

    # False perspective on a shallow theatrical flat. Two small hinges
    # secure it to the wall. The opening is painted over at plinth height.
    q=wall('fake')
    b=q.box
    b(0,0,.043,2.45,1.784,.122,INK)
    b(0,.065,.096,1.32,1.471,.073,NAVY)
    for j in range(5):
        h=.565-j*.085
        w=.773-j*.116
        for s in (-1,1):
            b(w*s,.049,.156-.009*j,.114,2*h,.072,(BRONZE,PLUM,PINK,JADE,FOAM)[j])
        b(0,h+.062,.156-.009*j,2*w+.098,.081,.072,(GOLD,ROSE,TEAL,JADE,FOAM)[j])
        b(0,-h+.015,.156-.009*j,2*w,.079,.065,SLATE if j%2 else STEEL)
    b(0,.034,.127,.401,.447,.06,TEAL)
    diamond(q,0,.078,.199,.217,STAR)
    for s in (-1,1):
        b(.317*s,.646,.184,.211,.098,.136,GOLD)
        for j in range(4):
            h=1.412+.093*(j%2)
            b((.887+j*.106)*s,.032,.162+j%2*.043,.115,h,.103,RED if j%2 else PLUM)
        b(1.022*s,-.041,.182,.455,.102,.211,BRASS)
        b(1.29*s,0,.059,.105,1.83,.166,WOOD)
        for h in (-.445,.455):bearing(q,1.303*s,h,.174,.159)
    b(0,.816,.172,2.731,.192,.197,UMBER)
    b(0,-.731,.172,2.687,.236,.22,WOOD)
    b(0,-.628,.243,2.795,.071,.153,BRASS)

    # Rail transition. A turned return sheave hauls a loop of red silk.
    q=wall('drop3')
    b=q.box
    b(0,.012,.021,1.216,1.717,.151,SLATE)
    for s in (-1,1):
        b(.53*s,0,.136,.112,1.767,.117,BRONZE)
        b(.378*s,0,.127,.069,1.352,.109,RED)
        b(.459*s,-.57,.156,.159,.217,.132,CHERRY)
        b(.016,-.606*s,.124,1.79,.124,.177,WOOD)
        for j in range(5):
            x=s*(.757+j*.123)
            h=1.392-.128*j
            b(x,.699-h*.5,.017,.127,h,.169,(PINK,WINE,RED)[j%3])
            b(x,.719-h,.069,.121,.087,.173,GOLD)
    for y in (-.468,.431):
        bearing(q,0,y,.213)
        drum(wall('drop3',0,y,.238,mode=3,period=182,amount=-360),.34,BRASS,BRONZE)


def machinery():
    # Opposite weights share the stroke of the sheave above them. Vertical
    # cords always disappear into the bodies, never below them.
    q=wall('machine')
    b=q.box
    for s in (-1,1):
        for j in (0,1):
            b(s*(.299+.656*j),0,.017,.089,1.767,.129,SHADOW)
            b(s*(.299+.656*j),0,.086,.055,1.612,.036,STEEL)
        b(0,.801*s,.056,2.273,.154,.165,WOOD)
        b(s*.618,-.168,.116,.539,1.311,.088,NAVY)
        b(s*.618,.168,.192,.041,1.157,.054,BRASS)
        for j in range(4):b(s*1.16,.411-.294*j,.019,.372,.099,.176,BRONZE if j%2 else CHERRY)
        p=wall('machine',s*.618,-.182,.23,mode=7,amount=.204*s,period=154)
        for j in range(3):
            p.box(0,.167*(j-1),0,.463,.161,.087,SLATE if j!=1 else STEEL)
            p.box(0,.167*(j-1)-.059,.045,.477,.042,.048,BRONZE)
        for t in (-1,1):p.box(t*.151,0,.057,.044,.5,.047,BRASS)
        bearing(q,.618*s,.589,.191,.111)
        b(.618*s,.569,.072,.417,.289,.148,CHERRY)
        drum(wall('machine',.618*s,.58,.208,mode=1,period=154,amount=58.44),.199,GOLD,STEEL)
        b(.435*s,.586,.149,.036,.237,.062,GOLD)
    b(0,.713,.137,.904,.049,.075,GOLD)

    # A model of the two rims, water, broken ice and the suspended bridge
    # inside the lookout. Lit from the same material atlas as the ice choir.
    q=wall('view')
    b=q.box
    b(0,0,.014,2.694,1.71,.145,NAVY)
    for s in (-1,1):
        b(1.307*s,0,.106,.161,1.813,.204,CHERRY)
        b(0,s*.778,.092,2.802,.17,.192,WOOD)
        b(0,s*.674,.154,2.548,.067,.088,BRASS)
        for j in range(5):
            n=(1.174-j*.097)*s
            h=.802-.136*j
            b(n,.612-h*.5,.103,.124,h,.071,TEAL if j%2 else JADE)
            m=.815-.15*((j+1)%5)
            b(n,-.64+m*.5,.161,.124,m,.101,SLATE if j%2 else INK)
        b(.635*s,.079,.208,.056,.646,.085,BRONZE)
        b(.635*s,.397,.222,.079,.103,.121,FIRE)
    for j in range(9):
        x=-.412+.103*j
        y=-.058+.138*((j-4)*.25)**2
        b(x,-.004,.089,.111,1.297,.064,TEAL if j%3!=1 else SEA)
        b(x-.026,-.074+(j%3)*.153,.125,.061,.581,.031,FOAM if j%3!=2 else ICE)
        b(x,y,.173,.108,.13,.087,WOOD)
        b(x,y+.133,.214,.107,.079,.058,BRASS)
    for s in (-1,1):
        b(s*.516,.064,.186,.219,.142,.118,WOOD)
        b(s*.516,.191,.211,.222,.081,.079,BRASS)
    for i in range(-2,3):b(.109*i,.328+.031*(i%2),.141,.062,.047,.061,ICE)

    # Twin belt pulleys of different radii. Angular speed follows the
    # circumference, while both belts are flush with the rims.
    q=wall('cat')
    b=q.box
    for t in (-1,1):
        b(0,.644*t,.053,2.8,.184,.236,WOOD)
        b(0,.692*t,.177,2.833,.054,.041,BRONZE)
        b(.812*t,0,.071,.188,1.392,.211,SHADOW)
        for j in (-1,1):bearing(q,.813*t,.646*j,.221)
    for x,r,period in ((-.812,.421,237),(.812,.282,159)):
        bearing(q,x,0,.187,.237)
        drum(wall('cat',x,0,.223,mode=3,period=period,amount=-360),r,GOLD if x<0 else STEEL)
    for s in (-1,1):wall('cat',0,.377*s,.211,roll=-4.89*s).box(0,0,0,1.691,.059,.069,CHERRY)

    # A scale lift in a tall shaft, with rails and a continuous chain.
    q=wall('lift')
    b=q.box
    b(0,0,.021,1.081,1.794,.108,NAVY)
    for s in (-1,1):
        b(s*.451,0,.126,.089,1.807,.128,BRONZE)
        b(s*.238,.125,.108,.038,1.411,.108,BRASS)
        b(0,.839*s,.125,1.44,.151,.198,UMBER)
        for j in range(5):
            b(s*(.763+.133*(j%3)),.629-j*.323,.039,.464,.214,.121,SLATE if j%2 else INK)
        b(.238*s,.688,.159,.217,.227,.132,GOLD)
    p=wall('lift',0,-.045,.183,mode=19,amount=.303)
    for s in (-1,1):
        p.box(0,s*.304,.019,.749,.092,.146,GOLD)
        p.box(.319*s,0,.023,.082,.66,.146,BRONZE)
        p.box(.123*s,0,.024,.047,.537,.111,BRASS)
    p.box(0,0,0,.611,.583,.069,TEAL)
    diamond(p,0,-.015,.068,.181,FIRE)

    # Drive parts hang on the board by pegs. There are no collectables here.
    q=wall('metal')
    b=q.box
    for j in range(6):
        b((j-2.5)*.443,0,.031,.437,1.755,.147,WOOD if j%2 else CHERRY)
    for s in (-1,1):
        b(0,s*.784,.111,2.757,.152,.181,UMBER)
        b(s*1.219,0,.091,.114,1.799,.158,BRONZE)
        bearing(q,s*1.219,.663,.197)
    for x,y,r in ((-.762,.337,.25),(-.193,-.231,.348),(-.81,-.297,.204)):
        q.ring(x,y,.171,r,.103,.113,STEEL,6)
        for j in range(8):
            a=pi*.25*j
            b(x+cos(a)*r*1.112,y+sin(a)*r*1.112,.166,.126,.114,.116,SHADOW)
        bearing(q,x,y+r-.062,.218,.088)
    for j in range(2):
        x=.426+j*.434
        b(x,-.111,.176,.117,.928,.157,STEEL)
        b(x,.237,.178,.296,.167,.162,SLATE)
        for s in (-1,1):b(x+s*.128,.358,.177,.113,.267,.155,STEEL)
        bearing(q,x,.338,.186,.113)
        q.ring(x,-.479,.216,.113,.063,.136,STEEL,4)

    # A sheared wheel half-buried in the rockfall. It spans two intact bays.
    q=wall('stone',-.5)
    b=q.box
    for j in range(7):
        h=.64+.17*((j+2)%4)
        b((j-3)*.234,.824-h*.5,.02,.245,h,.153,INK if j%2 else SLATE)
        b((j-3)*.234,.79-h,.07,.217,.142,.131,STEEL)
    bearing(q,.113,.143,.208,.283)
    drum(wall('stone',-.387,.143,.184,roll=-17),.522,BRONZE)
    for j in range(5):
        h=.845-.147*((j*3+1)%4)
        b((j-2)*.325,-.866+h*.5,.077,.354,h,.233,SLATE if j%2 else SHADOW)
        b((j-2)*.325,-.843+h,.139,.349,.067,.202,STEEL)


def orchestra_wing():
    # The low notes of the larger pipes continue into the side passage.
    q=wall('orch')
    b=q.box
    for s in (-1,1):
        b(0,-.243+.51*s,.054,2.77,.164,.189,WOOD)
        b(s*1.277,-.022,.146,.094,1.72,.094,BRONZE)
        bearing(q,1.276*s,-.719,.205)
    for j in range(9):
        x=(j-4)*.26
        h=1.547-.167*abs(j-4)
        b(x,-.721+h*.5,.162,.209,h,.171,STEEL if j%2 else SLATE)
        b(x-.056,-.721+h*.5,.246,.047,h,.029,ICE)
        b(x,h-.731,.173,.244,.09,.192,BRASS)
        b(x,-.229,.229,.173,.134,.067,DARK)
        b(x,-.136,.197,.224,.059,.174,GOLD)
    # Muted horn. Felt fills the bell and the binding wraps the bell's neck.
    q=wall('deaf')
    b=q.box
    b(0,0,.026,2.644,1.819,.153,WINE)
    for s in (-1,1):
        b(0,s*.847,.124,2.78,.116,.116,CHERRY)
        for j in range(4):b(s*1.251,j*.41-.612,.107,.116,.407,.138,RED if j%2 else PINK)
    q.ring(-.442,-.111,.152,.478,.104,.121,GOLD,8)
    q.ring(-.442,-.111,.152,.275,.083,.09,BRONZE,6)
    b(-.455,-.11,.16,.805,.11,.102,BRASS)
    b(-.13,.377,.154,1.286,.122,.115,GOLD)
    for j in range(5):
        h=.21+j*.132
        b(.437+j*.129,.34-.036*j,.159,.131,h,.158,BRASS if j in (1,4) else BRONZE)
    b(1.05,.166,.212,.133,.914,.159,PLUM)
    for j in range(3):b(.167+.144*j,.369,.218,.088,.423,.127,RED if j%2 else SCARLET)
    p=wall('deaf',.19,-.146,.212,roll=-15)
    p.box(0,0,0,.182,.912,.095,RED)
    p.box(0,-.418,.043,.211,.072,.064,GOLD)

    # Opera glasses hanging from a velvet cord, on a two-tier balcony rail.
    q=wall('side')
    b=q.box
    for s in (-1,1):
        b(.734*s,-.026,.018,1.336,1.514,.169,RED if s<0 else WINE)
        b(0,.728*s,.089,2.791,.138,.169,WOOD)
        b(0,.623*s,.113,2.72,.059,.175,GOLD)
        b(1.184*s,0,.12,.143,1.444,.137,BRONZE)
        for j in range(4):b((.456+.168*j)*s,.191+.104*j,.167,.195,.133,.132,GOLD)
        q.ring(.425*s,-.084,.178,.339,.094,.164,BRASS,6)
        for j in range(-2,3):
            b(.425*s,-.084+.098*j,.202,.509-.086*abs(j),.099,.119,NAVY if j<0 else TEAL)
        b(.425*s-.086,.009,.268,.093,.092,.057,STAR)
    b(0,-.004,.17,.407,.109,.14,BRONZE)
    bearing(q,0,-.018,.242,.118)

    q=wall('shortcut')
    b=q.box
    # Companion to the outside twelve-hour clock. Both hands use the same
    # epoch, phase and speed as the face above the ticket office.
    for s in (-1,1):
        b(s*.692,0,.031,1.303,.322,.148,CHERRY)
        b(s*.891,.029,.114,.828,.087,.067,BRONZE)
        for j in range(5):b(s*(.636+.127*j),0,.136,.096,1.002-.146*j,.136,BRONZE if j%2 else GOLD)
    for j in range(-7,8):
        b(0,j*.088,.052,2*math.sqrt(.709**2-(.088*j)**2),.089,.168,NAVY)
    q.ring(0,0,.117,.764,.137,.176,GOLD,8)
    for j in range(12):
        a=j*pi/6
        size=.103 if j%3==0 else .058
        b(.552*cos(a),.552*sin(a),.171,size,size,.081,IVORY)
    bearing(q,0,0,.221)
    for j in range(2):
        p=wall('shortcut',0,0,.218+.058*j,mode=3,amount=-360,period=621*(12 if j==0 else 1),phase=.072-.169*j)
        p.box(0,.136+.071*j,0,.069-.024*j,.401+.162*j,.037,BRASS if not j else IVORY)
    p.stud(0,0,.034,FIRE,.081)

    # Two narrow tied-back wings leave the original crest and footlight free.
    for s in (-1,1):
        q=wall('stageway',0 if s==1 else -5)
        b=q.box
        b(0,.847,.074,.829,.138,.215,UMBER)
        for j in range(5):
            x=(j-2)*.14
            z=j%2*.091
            b(x,.383,.037+z,.153,.861,.151,SCARLET if j%2 else RED)
            b(x,-.457,.043+z,.144,.843-.039*j,.159,RED if j%2 else WINE)
            b(x,-.823+.021*j,.062+z,.149,.063,.133,GOLD)
        b(0,-.066,.093,.731,.131,.341,BRASS)
        diamond(q,0,-.087,.268,.192,FIRE)
        bearing(q,0,.799,.189)

def make():
    workrooms()
    optics()
    costumes()
    machinery()
    orchestra_wing()
