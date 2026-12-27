"""Parts made in the watch armoury. Plates 02, 03 and 04."""
from masonry import *

def governor():
    # A bronze water governor above the first inlet. The input axle runs
    # directly into the pipe. Two equal satellite shafts, 24 and 12 teeth.
    m=make('governor',810)
    for s in (-1,1):
        m.box('oxide',s*2.7,.22,-.51,1.027,1.49,.514)
        m.box('iron',s*2.7,.22,-.22,.84,1.13,.321)
        m.box('brass',s*2.7,.22,-.015,.477,.477,.51,pi/4)
        m.line('patina',(s*2.64,.24,-.417),(s*1.468,1.764,-.398),.231)
        m.box('iron',s*1.461,1.631,-.383,.288,.926,.54)
        m.box('gold',s*1.461,1.599,-.089,.115,.115,.081,pi/4)
        m.box('teal',s*2.73,1.169,-.44,.221,.576,.216)
        lantern(m,s*2.709,-1.426,-.35,.886)
        m.box('iron',s*2.71,-.651,-.35,.081,.441,.082)
    m.box('wood',0,1.953,-.486,6.239,.239,.61)
    m.box('oxide',0,2.067,-.451,6.32,.128,.62)
    m.box('rime',0,2.159,-.459,6.37,.102,.663)
    m.box('iron',0,.22,-.411,.771,.77,1.197)
    icicles(m,-2.16,1.807,-.263,1.47,446,.71)
    icicles(m,2.16,1.807,-.263,1.47,445,.67)
    for idx in [-1,0,1]:
        pivot=idx*2.7
        r=.90 if idx else 1.80
        n=12 if idx else 24
        rate=-2 if idx else 1
        m.part('spindle'+str(idx),lambda t,rate=rate,pivot=pivot:rot(tau*t*rate,2,(pivot,.22,0)))
        m.ring('iron',pivot,.22,0,r-.142,.211,.35,n)
        m.ring('oxide' if idx else 'brass',pivot,.22,.21,r-.143,.159,.079,n)
        for j in range(n):
            a=tau*(j+(.5 if idx else 0))/n
            p=rot(a,2,(pivot,.22,0))
            m.box('brass' if idx else 'steel',pivot+r,.22,.0,.194,.204,.28,spin=p)
            if j%3==0:
                m.box('gold',pivot+r-.15,.22,.273,.087,.089,.059,spin=p)
                m.box('wood',pivot+r*.48,.22,0,r*.833,.201,.283,spin=p)
                if not idx:
                    m.box('patina',pivot+1.092,.22,.21,.681,.133,.119,spin=p)
                    m.box('edge',pivot+1.243,.22,.284,.086,.129,.054,spin=p)
        m.box('iron',pivot,.22,.022,r*.39+.141,r*.39+.141,.624,pi/4)
        m.box('brass',pivot,.22,.36,r*.321,r*.321,.112,pi/4)
        m.box('ice' if idx else 'aqua',pivot,.22,.44,r*.151,r*.151,.093,pi/4)
    place('governor',3962.49,117.14,-241.5,-90)

def range_hood():
    # No extra stove. B4's stone firebox projects from the brick flue.
    m=make('hood')
    m.box('iron',0,.045,-.32,5.522,.188,1.836)
    m.box('brass',0,.143,.584,5.61,.135,.111)
    for i in range(7):
        w=5.413-i*.556
        h=.296+i*.23
        z=.493-.162*i
        m.box('teal' if i in (0,5) else 'oxide',0,h,(z-1.144)*.5,w,.226,z+1.144)
        for s in (-1,1):
            m.box('brass',s*(w*.5-.19),h,z,.124,.244,.09)
            m.box('steel',s*.563,h,z,.089,.243,.076)
            if i%2==0:m.box('gold',s*.56,h,z+.063,.063,.06,.073)
    m.box('iron',0,1.928,-.831,2.078,.551,.542)
    m.box('brass',0,1.893,-.532,2.14,.136,.111)
    for s in (-1,1):
        m.box('wood',s*2.289,.996,-.962,.231,2.227,.374)
        m.line('wood',(s*2.289,.22,.292),(s*2.289,1.561,-.856),.206)
        m.box('iron',s*2.28,.282,.312,.318,.29,.474)
        m.box('brass',s*2.28,.303,.548,.14,.14,.051,pi/4)
        m.box('brass',s*2.932,.06,.114,.576,.194,.199)
        m.chain(s*3.097,.05,.101,.915,.064)
        lantern(m,s*3.097,-1.297,.098,.78)
    place('hood',3983.375,147.44,-134.025,180)

def watchwalk():
    # Plate 01 gate gussets and plate 03 gallery. This is the back side of
    # the parade court, not another hinged gate or an interactive switch.
    m=make('loft')
    m.box('bark',0,0,.238,7.738,.472,.819)
    m.box('oak',0,.181,.659,7.923,.129,.114)
    for s in (-1,1):
        m.box('steel',s*3.007,-1.34,.138,.427,3.126,.651)
        m.box('teal',s*3.007,-1.329,.511,.346,2.973,.145)
        for y in (.212,-.385,-1.969,-2.613):
            m.box('oxide',s*3.007,y,.308,.59,.211,.812)
            m.box('gold',s*3.007,y,.742,.101,.101,.081,pi/4)
        m.line('wood',(s*2.995,-1.883,.452),(s*1.643,-.041,.438),.334)
        m.line('brass',(s*2.962,-1.861,.628),(s*1.648,-.065,.614),.094)
        m.line('oak',(s*3.525,.329,.328),(s*.047,2.631,.315),.358)
        for n in range(7):
            x=s*(.25+.535*n);y=2.996-.335*n
            m.box('teal',x,y,.224,.571,.29,1.56)
            m.box('oxide',x,y+.135,.984,.596,.116,.15)
            m.box('snow',x,y+.253,.24,.601,.157,1.771)
            if n in (2,4,6):icicles(m,x,y-.171,.843,.52,3*n+s,.77)
        m.chain(s*3.557,-.127,.515,1.335,.092)
        lantern(m,s*3.557,-1.946,.503,.803)
    m.box('brass',0,1.362,.657,1.701,1.701,.255,pi/4)
    m.box('indigo',0,1.362,.814,1.468,1.468,.16,pi/4)
    snowflake(m,0,1.362,.928,.735,'stitch',.064)
    place('loft',3948.5,150.06,-180.032,180)
    m=make('wing')
    m.box('teal',0,0,.281,6.12,.324,1.36)
    m.box('oxide',0,-.153,.947,6.12,.139,.227)
    m.box('snow',0,.242,.356,6.148,.201,1.287)
    for side in (-1,1):
        m.line('oak',(side*2.715,-1.912,.039),(side*.071,-.178,.07),.246)
        m.line('wood',(side*2.661,-1.738,.072),(side*2.666,-.077,.895),.263)
        m.box('oxide',side*2.651,-1.949,.118,.472,.436,.343)
        m.box('gold',side*2.651,-1.932,.311,.143,.143,.074,pi/4)
    icicles(m,-1.95,-.217,.781,1.673,9,.681)
    icicles(m,1.92,-.219,.783,1.887,18,.937)
    for s in (-1,1):
        place('wing',3948.5+s*9,151.8,-180.07,180)
    m=make('brace_walk')
    for s in (-1,1):
        m.line('bark',(s*3.385,-2.468,0),(s*1.215,.041,0),.312)
        m.box('oxide',s*3.368,-2.401,0,.503,.455,.493)
        for z in (-.26,.26):
            m.box('gold',s*3.368,-2.401,z,.161,.161,.087,pi/4)
        m.box('brass',s*1.196,-.072,0,.423,.389,.47)
        m.box('steel',s*2.299,-.661,0,.128,1.364,.165)
    m.box('wood',0,-.073,0,7.21,.223,.275)
    for z in (-182.5,-177.5):place('brace_walk',3915.5,151,z)
def works():
    governor()
    range_hood()
    watchwalk()
