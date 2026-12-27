"""Transverse timber frames. The five acts are recognizable at eye level without a label.
Only the crests and corner braces project inward. Openings stay above the combat lanes.
"""
from sets import *

def frame(key,act,offset,side=0,crown=5.823):
    x,y,d,w,h=rooms[key]
    # The transverse beams face downstage or towards the two ends of the crossing.
    q=Part(anchor(key),(x if side==0 else x+offset,y,d+offset if side==0 else d),yaw=side*90)
    b=q.box
    half=(h if side else w)-.683
    back,face,bead,light=(
        (EBO,WOOD,CHERRY,FIRE),(NAVY,TEAL,SEA,STAR),(UMBER,WINE,SCARLET,FIRE),
        (DARK,SHADOW,BRONZE,FIRE),(EBO,CHERRY,RED,FIRE))[act-1]
    seat=3.085 if act!=2 else 3.32
    for s in (-1,1):
        # Paired king posts, built up against the original columns, with a mortised springer.
        u=(half-.019)*s
        b(u,seat+.042,0,.414,1.228,.491,back)
        b(u,seat+.216,0,.581,.232,.632,BRONZE)
        b(u,seat+.508,0,.683,.122,.726,face)
        b(u,seat-.471,0,.48,.166,.561,bead)
        for t in (1,-1):
            b(u,seat+.028,t*.352,.17,.887,.082,GOLD)
            b(u,seat+.254,t*.421,.225,.22,.123,light)
    n=2*round(half/.43)
    span=2*half/n
    def profile(z):
        f=abs(z)/half
        if act==2:return seat+.33+(crown-seat-.33)*(1-f)**.732
        if act==4:return seat+.295+(crown-seat-.295)*min(1.,(1.-f)*3.42)
        return seat+.298+(crown-seat-.298)*(1.-f**(2.15 if act!=1 else 1.43))**.81
    for j in range(n):
        xx=span*(j+.5-n/2)
        top=profile(xx)
        # Full-depth spine, tongue of colour and a fine brass lower bead.
        b(xx,top,0,span+.007,.824,.541,back)
        b(xx,top-.034,0,span+.003,.484,.608,face if j%5!=1 or act!=4 else SLATE)
        b(xx,top-.308,0,span+.004,.096,.637,bead if act in (1,2) else GOLD)
        if j%4==0 or j+1==n:b(xx,top-.081,0,.118,.123,.656,BRASS)
        if act==2 and j%2==0:
            drop=.343+.741*(.5+.5*cos(j*2.327+x*.95))
            for k,width in enumerate((.299,.212,.126)):
                b(xx,top-.353-drop*(k+.5)/3,-.081,width,drop/3+.012,.196-k*.054,(JADE,FOAM,ICE)[k])
        if act in (3,5) and -half*.81<xx<half*.81:
            low=top-.45-.284*(1-cos((xx/half)*pi*3.73))
            height=top-low-.232
            b(xx,low+height*.5,.014,span+.014,height,.312,RED if j%3 else WINE)
            b(xx,low,.018,span+.013,.071,.335,GOLD)
    if act==4:
        b(0,crown+.511,0,half*1.516,.185,.411,BRONZE)
        for j in range(-4,5):b(j*half*.154,crown+.27,0,.115,.773,.704,STEEL if j%3 else GOLD)
    # A shield/keystone differs in outline as well as tint.
    for t in (-1,1):
        b(0,crown-.185,t*.367,.589,.612,.121,BRONZE)
        b(0,crown-.205,t*.429,.466,.481,.081,back)
        b(0,crown-.176,t*.493,.244,.261,.064,light)
        if act in (3,5):
            for i in range(3):b(0,crown-.498-i*.119,t*.379,.524-i*.16,.125,.095,BRASS)
    # Independently hung light boxes keep a readable rhythm in the recesses.
    for s in (-1,1):
        u=(half-1.071)*s
        top=profile(u)-.284
        if act==2 or key in ('dolls','masks','guardcloth','guard'):continue
        metal=BRONZE if act!=5 else GOLD
        b(u,top-.174,0,.064,.378,.057,metal)
        b(u,top-.432,0,.501,.152,.538,metal)
        b(u,top-.771,0,.319,.528,.325,light)
        for t in (-1,1):
            b(u+.178*t,top-.764,0,.061,.649,.369,back)
        b(u,top-1.117,0,.462,.134,.463,metal)

def office():
    # The back-to-back rows of draped puppets under the two late beams are kept clear.
    frame('check',1,2.52,1,5.955)
    frame('bench',1,-2.62,0,5.84)
    frame('dolls',1,3.519,-1,6.115)
    frame('rags',1,-3.432,0,6.207)
    frame('jump',1,-2.536,0,6.44)
    frame('up',2,2.687,-1,6.175)
    frame('duo',2,-3.133,1,6.051)
    frame('west',2,3.183,-1,5.986)
    frame('coats',3,2.345,0,5.776)
    frame('pass',3,-2.459,-1,5.882)
    frame('wing',3,-2.232,0,5.727)
    frame('masks',3,-1.774,0,5.859)
    frame('desk',4,-2.531,1,5.536)
    frame('hoist',4,2.099,0,5.719)
    frame('guardcloth',4,3.64,-1,5.796)
    frame('work',4,2.452,1,5.535)
    frame('rest',5,-2.67,1,5.703)
    frame('tune',5,-2.523,0,5.875)
    frame('guard',5,-2.94,1,6.24)
    frame('guard',5,2.94,-1,6.24)

def frost():
    # Fragmented ice hood and bronze pendants framing the gallery mannequins.
    a=anchor('stage2')
    q=Part(a,(117.231,37,71),yaw=-90)
    for s in (-1,1):
        for i in range(6):
            x=s*(4.316-i*.183)
            y=3.24+i*.192
            q.box(x,y,.191,.399,.386,.632,SLATE if i<2 else NAVY)
            q.box(x,y+.164,.391,.361,.129,.312,FOAM if i%2 else TEAL)
        for j in range(6):
            q.box(s*4.235,2.961-j*.394,.224,.16,.286,.143,STAR if j%3==0 else JADE)
    for j in range(-11,12):
        x=j*.361
        h=4.143+.61*(1.-abs(x)/4)
        w=.367
        q.box(x,h+.033,-.162,w,.426,1.64,NAVY)
        q.box(x,h+.136,.637,w,.206,.246,JADE)
        q.box(x,h+.036,.754,w,.061,.059,FOAM)
        if j%3==0:
            n=3+(j*j//3)%4
            for i in range(n):
                q.box(x,h-.16-.126*i,.527,.277-.034*i,.131,.176-.015*i,ICE if i==n-1 else SEA)
    for j in (-1,1):
        x=j*1.504
        q.box(x,3.592,.354,.085,1.646,.099,GOLD)
        q.box(x,2.814,.364,.291,.198,.303,BRASS)
        q.box(x,2.512,.368,.168,.414,.186,STAR)
        q.box(x,2.214,.379,.319,.166,.318,BRONZE)
def make():
    office()
    frost()
