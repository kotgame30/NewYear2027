"""Framed galleries between rooms. Local +Z points back toward the visitor.
The origin for every part of a transverse arch is on its centreline, in
the block just below the ceiling. This also identifies its live bearing.
"""
from sets import *
from route import order,walk
from boxbuilder import prior
import hashlib

# Index into the long straight runs in the approved walk and offsets on each.
PICK={
0:[2,6,10,14,18,22,26,30],
1:[3],
2:[0,5,9],
3:[5,9,14,18,21,25,29,33,37,41],
4:[4,9],
6:[4],7:[4],9:[4],10:[6,12],
12:[6,12,18,24,30,36],
13:[5],14:[4],16:[3],
17:[1,6],18:[4,8],19:[4,10],
20:[2,8,14,20,26,30],
21:[3,7,12,16,20],
24:[5,11,14],25:[4,9,12],
27:[1,5,11],28:[3,7],29:[7],30:[5],32:[3],
33:[3,7],34:[4,8,12,16,20,23],35:[4,8],36:[4,8,12,16,20,24,27],
37:[2],38:[3],39:[5,11,14]}

FAN='packed_ice'
FLOODS=('ochre_froglight','sea_lantern')
HEADS=('dark_oak_log','stripped_dark_oak_wood')+FLOODS
ORIENT={(0,1):0,(1,0):-90,(0,-1):180,(-1,0):90}
def tracks():
    spans=[]
    seen=set()
    def outside(p):
        x,y,d=p
        return not any(abs(y-v)<3 and abs(x-u)<=a+1 and abs(d-w)<=b+1 for u,v,w,a,b in rooms.values())
    def direction(pair):
        u,v=pair
        return v[0]-u[0],v[2]-u[2]
    for a,b in zip(order,order[1:]):
        p=[rooms[a][:3],*walk(rooms[a][:3],rooms[b][:3])]
        for delta,group in itertools.groupby(zip(p,p[1:]),direction):
            v=[u for u,_ in group if outside(u)]
            if len(v)<5 or len(set(v)-seen)<4:continue
            seen.update(v)
            spans.append((a,b,v))
    assert hashlib.sha256(str(spans).encode()).hexdigest()=='f2adddadb027fae57cd26b29b604f95c6d6fa6a73806f9dcc7418a1cebeda75f'
    return spans

class Arch:
    def __init__(self,lane,index,route):
        self.x,self.y,self.d=self.home=route[index]
        self.ex=route[1][0]-route[0][0]
        self.ez=route[1][2]-route[0][2]
        self.yaw=ORIENT[self.ex,self.ez]
        self.lane=lane
        self.j=index
        self.panels=[]
        self.host=min(anchors,key=lambda a:math.dist(self.home,a))
        self.era=0 if lane<3 or lane==3 and index<19 else 1 if lane<12 else 2 if lane<17 else 3 if lane<33 else 4
    def cell(self,k,h):
        return prior((self.x+self.ez*k,self.y+h,self.d-self.ex*k)).split('[')[0]
    def part(self,height=3.75,mode=0,**options):
        assert 3<height<4 and mode in (0,1,3,18)
        p=Part(self.host,(self.x,self.y+height,self.d),mode=64+mode,yaw=self.yaw,**options)
        self.panels.append(p)
        return p

def sash(b,s,cold):
    # Narrow bronze muntins around a stone flood panel, with its centre left bare.
    m=FOAM if cold else BRASS
    for t in (-1,1):
        b(1.476*s,-1.25+.421*t,0,.074,.121,.998,UMBER)
        b(1.474*s,-1.25,.435*t,.074,.76,.13,UMBER)
        b(1.439*s,-1.25+.37*t,0,.026,.057,.859,m)
        b(1.439*s,-1.25,.375*t,.026,.704,.053,m)
        for u in (-1,1):b(1.432*s,-1.25+.325*t,.324*u,.082,.124,.119,GOLD)
    for z in (-.166,.166):b(1.466*s,-1.25,z,.037,.713,.036,BRONZE)

def lintel(a,q):
    b=q.box
    shade=(WOOD,NAVY,WINE,STEEL,CHERRY)[a.era]
    metal=(BRASS,TEAL,GOLD,BRONZE,BRASS)[a.era]
    glint=(FIRE,STAR,ROSE,FIRE,FIRE)[a.era]
    # Two short pieces leave the stained-glass ceiling light visible.
    for s in (-1,1):
        b(.978*s,.177,0,1.072,.182,.384,shade)
        b(.974*s,.067,0,1.048,.053,.346,metal)
        b(1.388*s,-.013,0,.227,.427,.439,shade)
        b(1.347*s,-.236,0,.318,.088,.472,metal)
        b(1.189*s,-.085,0,.229,.264,.316,BRONZE)
        b(1.026*s,-.016,0,.151,.134,.282,metal)
        for t in (-1,1):
            b(1.38*s,-.025,t*.242,.126,.132,.066,BRONZE)
            b(1.38*s,-.025,t*.277,.068,.071,.032,glint)
        if a.cell(s*2,3) not in FLOODS:
            b(1.438*s,-.445,0,.142,.338,.288,shade)
            b(1.403*s,-.606,0,.202,.085,.346,metal)
            b(1.43*s,-.711,0,.145,.131,.189,BRONZE)
    # The centre has a square sight-hole. The arms lap across the outer bands.
    for t in (-1,1):
        b(0,.176,t*.406,1.174,.149,.143,UMBER)
        b(0,.115,t*.473,1.083,.062,.047,metal)
        for s in (-1,1):
            b(.545*s,.156,t*.267,.205,.157,.211,BRONZE)
            b(.552*s,.151,t*.494,.105,.114,.058,GOLD)

def rosette(a,q):
    # At the stairs a brass eye and beak catch light from the flood panels.
    b=q.box
    for s in (-1,1):
        b(.36*s,.053,0,.187,.412,.154,BRONZE)
        for i in range(3):
            b((.312-i*.102)*s,-.091-i*.064,.029,.142,.113,.132,GOLD if i<2 else BRASS)
        b(.502*s,.009,0,.245,.144,.186,OAK)
        b(.735*s,-.064,0,.225,.264,.151,CHERRY)
        b(.741*s,-.215,0,.231,.065,.161,BRASS)
        b(.74*s,-.297,0,.066,.095,.076,GOLD)
    b(0,-.061,0,.421,.25,.135,WINE)
    b(0,-.16,0,.271,.194,.129,BRONZE)
    b(0,-.267,0,.117,.119,.114,BRASS)
    for t in (-1,1):
        b(0,-.082,.071*t,.241,.077,.098,LEMON)
        b(0,-.085,.129*t,.055,.134,.028,BLACK)

def frost(a,q):
    # Three silver ribs imitate the scalloped outline of the ice gallery.
    b=q.box
    for s in (-1,1):
        b(.438*s,.111,0,.108,.216,.12,STEEL)
        for k in range(4):
            h=(.176,.296,.233,.158)[k]
            b((.46+k*.164)*s,.065-h/2,0,.117,h,.093,ICE if k%2 else TEAL)
            b((.46+k*.164)*s,.013-h,0,.045,.112,.061,STAR if k==1 else FOAM)
    b(0,.14,0,.87,.083,.086,STEEL)
    b(0,.023,0,.047,.21,.057,GOLD)
    p=a.part(3.739,1,size=.854,amount=9,period=92+2*a.j,phase=(a.j%5)/5)
    for s in (-1,1):
        p.box(0,-.154,.025*s,.227,.051,.041,FOAM)
        p.box(0,-.154,.027*s,.05,.33,.041,ICE)
        p.box(0,-.155,.048*s,.127,.144,.046,STAR)
    p.box(0,-.154,0,.29,.086,.055,TEAL)
    p.box(0,-.155,0,.073,.409,.061,TEAL)
    p.box(0,-.338,0,.081,.099,.085,GOLD)

def silhouettes(a,q):
    # Portrait reliefs for the three puppets, on the far side of the glass.
    # Narrow horizontal facets and real turned edges, no flat alpha sprites.
    s,index={24:(-1,0),30:(1,1),35:(-1,2)}[a.j]
    b=q.box
    assert a.cell(s*2,2)==a.cell(s*2,3)==FAN
    b(s*1.485,-.93,0,.074,1.553,.857,NAVY)
    for t in (-1,1):
        b(s*1.42,-.903,t*.421,.096,1.65,.066,BRONZE)
        b(s*1.428,-.941,t*.367,.058,1.452,.037,TEAL)
        b(s*1.367,-.24,t*.423,.053,.082,.084,STAR)
    b(s*1.437,-.117,0,.146,.119,.946,TEAL)
    b(s*1.431,-1.682,0,.149,.106,.97,TEAL)
    b(s*1.375,-1.646,0,.073,.035,.914,FOAM)
    b(s*1.393,-.13,0,.092,.057,.851,GOLD)
    for j in range(3):b(s*1.422,-.193+j*.066,0,.119,.069,.741-j*.165,BRASS)
    # The thread, wrist angles and skirt differ for every doll.
    for t in (-1,1):
        b(s*1.426,-.458,.232*t,.039,.521,.018,STEEL)
        b(s*1.397,-.672,t*.144,.078,.099,.098,FOAM)
        k=(index==1 or (t==-1)==(index==0))
        b(s*1.393,-(.611 if k else .737),.185*t,.064,.136,.049,ICE)
        b(s*1.393,-(.546 if k else .809),.217*t,.063,.078,.089,STAR)
        b(s*1.405,-1.4,t*.077,.068,.297,.046,ICE)
        b(s*1.396,-1.55,t*.092,.076,.059,.095,STAR)
    b(s*1.382,-.45,0,.094,.218,.204,ICE)
    b(s*1.374,-.563,0,.073,.089,.092,STEEL)
    b(s*1.392,-.714,0,.082,.267,.218,TEAL)
    b(s*1.347,-.83,0,.043,.063,.205,GOLD)
    b(s*1.331,-.446,0,.032,.052,.213,SHADOW)
    for t in (-1,1):b(s*1.308,-.447,.05*t,.027,.028,.026,STAR)
    for i in range(5+index):
        b(s*1.387,-.905-i*.067,0,.089,.07,.187+i*.048,ICE if i%2 else TEAL)
        b(s*1.339,-.906-i*.067,0,.037,.066,.059+i*.018,FOAM)
    b(s*1.387,-.913-(5+index)*.067,0,.092,.071,.478+index*.047,GOLD)

def hem(a,q):
    # Pleated valance with a distinct double row of braid, mirrored on the exit side.
    b=q.box
    b(0,.079,0,1.863,.122,.105,BRONZE)
    for t in range(-7,8):
        d=abs(t)
        h=.076+(.0,.032,.064,.097,.173,.231,.159,.119)[d]
        b(t*.148,.068-h/2,0,.149,h,.211 if d%2 else .142,WINE if d%2 else RED)
        b(t*.148,.044-h,0,.15,.057,.195 if d%2 else .132,BRASS)
    p=a.part(3.745,1,size=.799,amount=6,period=103+a.j,phase=(a.j%3)/3)
    p.box(0,-.076,0,.058,.176,.065,GOLD)
    p.box(0,-.136,0,.156,.064,.146,BRASS)
    p.box(0,-.239,0,.121,.156,.113,PLUM)
    for z in (-.058,.058):
        p.box(0,-.24,z,.038,.132,.066,ROSE)
    p.box(0,-.326,0,.158,.057,.147,BRASS)
    p.box(0,-.382,0,.055,.071,.064,FIRE)

def sheave(p):
    for i in range(8):
        c=cos(i*pi/4)
        s=sin(i*pi/4)
        p.box(c*.161,s*.161,0,.072,.072,.085,BRASS)
        p.box(c*.131,s*.131,0,.086,.084,.093,BRONZE)
        if i%2==0:p.box(c*.071,s*.071,0,.095,.085,.081,GOLD)
    p.box(0,0,0,.146,.142,.112,UMBER)
    p.box(0,0,0,.086,.086,.139,FIRE)

def rig(a,q):
    # Overhead bobbin carrier. The spindle slides on two rods in its local
    # frame; the heads alternate with the bronze overhead take-up wheels.
    b=q.box
    for t in (-1,1):
        b(0,.003,t*.138,2.214,.066,.076,STEEL)
        for s in (-1,1):
            b(.953*s,-.014,t*.138,.117,.129,.117,BRASS)
            b(.687*s,-.01,t*.138,.037,.099,.115,BRONZE)
    if PICK[a.lane].index(a.j)%2==0:
        q.box(0,-.064,-.145,.126,.22,.077,BRONZE)
        q.box(0,-.095,-.07,.043,.046,.169,STEEL)
        p=a.part(3.655,3,amount=360 if a.j%2 else -360,period=118+a.j,phase=a.j*.04)
        sheave(p)
    else:
        p=a.part(3.769,18,amount=.704,period=93+2*a.j,phase=(a.j%6)/6)
        p.box(0,0,0,.204,.123,.405,BRONZE)
        for t in (-1,1):
            p.box(0,0,t*.215,.098,.08,.048,BRASS)
            p.box(0,-.215,t*.013,.137,.292,.057,GOLD)
        p.box(0,-.198,0,.167,.174,.165,RED)
        for h in (-.107,-.293):p.box(0,h,0,.213,.057,.221,BRASS)
        for h in (-.168,-.204,-.243):p.box(0,h,0,.171,.014,.177,SCARLET)

def organ(a,q):
    b=q.box
    if a.lane>=38:
        hem(a,q)
        # Cast gold mask and bright eyes like the auditorium proscenium.
        b(0,.049,0,.167,.074,.586,BRONZE)
        for t in (-1,1):
            for i,w in enumerate((.341,.403,.36,.279,.197,.082)):
                b(0,.045-i*.069,.304*t,w,.071,.079,BRASS if i<4 else GOLD)
            for s in (-1,1):
                b(.092*s,-.076,.347*t,.106,.073,.021,SHADOW)
                b(.092*s,-.072,.361*t,.042,.047,.013,LEMON)
            b(0,-.186,.347*t,.109,.045,.02,SHADOW)
        return
    b(0,.032,0,1.824,.107,.253,UMBER)
    # Smaller resonators on the way down, growing into one bank at the pit.
    phase=PICK[a.lane].index(a.j)%4
    for i in range(-4,5):
        h=.105+.045*(4-abs(i)) if phase%2 else .105+.045*abs(i)
        b(i*.197,-.012-.5*h,0,.114,h,.125,BRONZE)
        b(i*.197,-.031-h,0,.142,.058,.154,GOLD)
        b(i*.197,-.005-h,0,.076,.039,.167,SHADOW)
        if i==0:b(0,.029,0,.171,.111,.285,FIRE)

def make():
    records={}
    for lane,(_,_,v) in enumerate(tracks()):
        if lane not in PICK:continue
        for j in range(len(v)):
            a=Arch(lane,j,v)
            frame=j in PICK[lane]
            cameo=lane==3 and j in (24,30,35)
            rim=[s for s in (-1,1) if a.cell(s*2,2) in FLOODS]
            if not (frame or cameo or rim):continue
            if a.cell(0,4) not in HEADS:
                assert not frame and not cameo
                continue
            if not all(a.cell(k,h) in ('air','light') for k in (-1,0,1) for h in (2,3)):
                assert not frame and not cameo
                continue
            q=a.part()
            for s in rim:sash(q.box,s,a.cell(s*2,2)==FLOODS[1])
            if frame:
                lintel(a,q)
                (rosette,frost,hem,rig,organ)[a.era](a,q)
            if cameo:silhouettes(a,q)
            assert a.home not in records
            records[a.home]=a
    return records
