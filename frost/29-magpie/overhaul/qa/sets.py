"""Scenic carpentry. Dimensions in blocks; +X right, +Y up, +Z toward audience.
Every assembly is bound to an existing, non-ticking stage prop. No additional entities.
"""
from loom import *
from math import cos,sin,pi
from dataclasses import dataclass
anchors={tuple(map(int,r[1:4])):r[4] for r in rows('snow.tsv') if r[0]=='prop'}
sets=collections.defaultdict(list)
BLACK,INK,WINE,RED,SCARLET,CORAL,UMBER,BRONZE,GOLD,BRASS,LEMON,SHADOW,BONE,IVORY,ICE,STEEL,FIRE,STAR,NAVY,TEAL,JADE,SEA,FOAM,SLATE,PLUM,PINK,ROSE,EBO,WOOD,CHERRY,OAK,DARK=range(32)
class Part:
    def __init__(self,anchor,point,*,yaw=0,roll=0,pitch=0,mode=0,amount=0,period=100,phase=0,condition=0,size=1):
        assert anchor in anchors,anchor
        self.boxes=[]
        x,y,d=point
        self.params=(x-anchor[0],y-anchor[1],anchor[2]-d,yaw,roll,pitch,amount,period,phase,size,mode,condition)
        sets[anchor].append(self)
    def box(self,x,y,z,w,h,d,m):
        assert w>0 and h>0 and d>0
        self.boxes.append((x-w/2,y-h/2,z-d/2,x+w/2,y+h/2,z+d/2,m))
    def stud(self,x,y,z,m=FIRE,r=.12):
        b=self.box
        b(x,y,z,r*1.6,r*1.6,r*.6,BRONZE)
        b(x,y,z+r*.41,r,r,r*.44,m)
    def ring(self,x,y,z,r,thick,depth,m,step=12):
        # Pixel contour with horizontal runs and solid sides, no curved billboard.
        n=step
        for j in range(-n,n+1):
            top=int(math.sqrt((n+.5)**2-j*j))
            inside=(n+.5-thick*n/r)**2-j*j
            low=int(math.sqrt(inside))+1 if inside>=0 else 0
            inc=r/n
            if low<=0:self.box(x,y+j*inc,z,(top*2+1)*inc,inc,depth,m)
            elif low<=top:
                for s in (-1,1):self.box(x+s*(top+low)*inc/2,y+j*inc,z,(top-low+1)*inc,inc,depth,m)
    def tile(self,pattern,material,scale,z=0,depth=.09,cx=0,cy=0):
        for j,row in enumerate(pattern):
            i=0
            for key,run in itertools.groupby(row):
                span=len(list(run))
                if key!='.':self.box(cx+(i+span/2-len(row)/2)*scale,cy+((len(pattern)-1)/2-j)*scale,z,span*scale,scale,depth,material[key])
                i+=span
def faces(boxes):
    """Suppress a face only when one opaque box in the SAME rigid assembly
    fully occludes it. Never cull across hinges, camera angles, or cue states.
    For coincident surfaces the later, more specific paint layer wins."""
    count=len(boxes)
    if count==1:return [63]
    bounds=np.asarray(boxes,dtype=np.float32)[:,:6].astype(np.float64)
    lo,hi=bounds[:,:3],bounds[:,3:]
    visible=np.full(count,63,dtype=np.uint8)
    idx=np.arange(count)
    # A small offset is for common edges after conversion to packed floats.
    eps=1.e-6
    contains=(lo[None,:,:]<=lo[:,None,:]+eps)&(hi[None,:,:]>=hi[:,None,:]-eps)
    for axis,bit in ((2,0),(0,2),(1,4)):
        cover=contains[:,:,(axis+1)%3]&contains[:,:,(axis+2)%3]
        for positive in (0,1):
            a=lo[:,axis];b=hi[:,axis]
            if not positive:a,b=-b,-a
            inside=(a[None,:]<=b[:,None]+eps)&(b[None,:]>b[:,None]+eps)
            tied=(np.abs(b[None,:]-b[:,None])<=eps)&(idx[None,:]>idx[:,None])
            hidden=(cover&(inside|tied)).any(axis=1)
            visible[hidden]&=63^(1<<(bit+positive))
    return visible.tolist()
def write():
    data=bytearray(struct.pack('>IH',0x53544733,len(sets)))
    source=kept=0
    for (x,y,d),parts in sorted(sets.items()):
        data+=struct.pack('>hhhH',x,y,d,len(parts))
        for p in parts:
            assert p.boxes and all(-80<k<80 for b in p.boxes for k in b[:6])
            data+=struct.pack('>10fBBH',*p.params,len(p.boxes))
            for q,m in zip(p.boxes,faces(p.boxes)):
                source+=6;kept+=m.bit_count()
                data+=struct.pack('>6fBB',*q,m)
    print('faces',kept,'/',source,'hidden',source-kept)
    (BUNDLE/'acts.bin').write_bytes(data)
    print(len(sets),'anchor groups',sum(map(len,sets.values())),'moving & rigid parts',sum(len(p.boxes) for a in sets.values() for p in a),'cuboids')
def gear(q,r,metal=GOLD,glow=FIRE):
    q.ring(0,0,0,r,r*.24,.18,metal,9)
    for i in range(12):
        a=i*pi/6
        q.box(cos(a)*r*1.05,sin(a)*r*1.05,0,r*.26,r*.26,.16,metal)
    for i in range(4):
        for s in (-1,1):
            v=r*.145*(i+1)
            q.box(s*v,v,0,r*.21,r*.21,.13,BRONZE)
            q.box(s*v,-v,0,r*.21,r*.21,.13,BRONZE)
    q.box(0,0,0,r*.6,r*.6,.29,UMBER)
    q.stud(0,0,.165,glow,r*.25)
def wing(q,s,y,z,length,metal,tip):
    b=q.box
    for i in range(7):
        a=length*(1-i*.093)
        h=length*.083
        b(s*(.19+a*.5),y+(.5-i*.92)*h,z+i*.008,a,h,.13,metal if i%2==0 else BRONZE)
        b(s*(.19+a+.055),y+(.5-i*.92)*h,z+i*.008,.13,h,.15,tip if i%2==0 else BRASS)
        b(s*(.27+a*.55),y+(.5-i*.92)*h,z+i*.008+.071,a*.6,h*.32,.025,BRASS)
def chain(q,x,y,z,height,metal=BRONZE):
    q.box(x,y-height/2,z,.046,height,.046,metal)
    for j in range(int(height*2)):
        q.box(x,y-.22-j*.5,z,.12,.08,.105,GOLD if j%2==0 else SHADOW)
def diamond(q,x,y,z,r,crystal=STAR):
    for i,k in enumerate((.33,.68,1,.68,.33)):
        q.box(x,y+(i-2)*r*.27,z,k*r,.27*r,r*.46,crystal if i in (1,2) else JADE)
    q.box(x,y+r*.73,z,r*.43,r*.2,r*.46,BRASS)
def fringe(q,x,y,z,width,height,base=RED,edge=SCARLET,n=12):
    b=q.box
    for j in range(n):
        xx=x+width*((j+.5)/n-.5)
        h=height*(.45+.55*math.sin(pi*(j+.5)/n))
        zz=z+.045*(j%2)
        b(xx,y-h*.5,zz,width/n,h,.135,base if j%2 else edge)
        b(xx,y-h,zz+.007,width/n,.087,.16,BRASS)
        if j%3==1:
            b(xx,y-h-.115,zz,.038,.19,.04,GOLD)
            b(xx,y-h-.206,zz,.093,.13,.085,FIRE)
def marquee(q,cx,cy,z,w):
    for y,m,h in ((0,UMBER,.34),(.17,GOLD,.07),(-.17,BRASS,.055)):q.box(cx,cy+y,z,w,h,.26,m)
    for i in range(int(w/.36)):q.stud(cx+(i-(int(w/.36)-1)/2)*.36,cy,z+.15,FIRE,.102)
def bird(q):
    q.tile(['...gg...........','..gggg..........','..ikkk..........','ggkfik..........','..kkkki...ii..i.','...iwiikkikkiik.','...iwwwwiikkkk..','....wwwwkkki....','.....wwkiikik...','......kk..kiik..','.......g...kiik.','.....gg.....kii.'],{'k':BLACK,'i':TEAL,'w':IVORY,'g':BRASS,'f':FIRE},.107,0,.22)
    q.box(-.25,.18,.117,.18,.1,.036,STAR)
def face(q,op=0):
    q.tile(['g...g...g','gg.ggg.gg','ggggggggg','.wwwwwww.','.wkkwkkw.','.wkkwkkw.','..wwwww..','..wrrrw..','...www...'],{'g':BRASS,'w':IVORY,'k':NAVY,'r':WINE},.132,.12,.19)
    for s in (-1,1):q.stud(s*.2,0,.225,STAR if op else FIRE,.066)
def icon(q,i):
    glyph=[
    ['...###...','..###....','.###.....','.##......','.##......','.###...#.','..######.','...####..','.........'],
    ['......###','....#####','...###.##','..###.##.','..##.###.','..#.##...','.#.##....','.#.......','#........'],
    ['....#....','...###...','..#####..','..#####..','..#####..','.#######.','#########','.........','...###...']][i]
    q.box(0,0,0,1.15,1.15,.12,BRASS);q.box(0,0,.075,1.02,1.02,.08,(TEAL,WINE,PLUM)[i])
    q.tile(glyph,{'#':(STAR,IVORY,FIRE)[i]},.1,.131,.063)
def anchor(key):
    x,y,d,*_=rooms[key]
    return min(anchors,key=lambda a:(a[0]-x)**2+(a[2]-d)**2+5*(a[1]-y)**2)
def part(key,dx,dy,dd,**kwargs):
    x,y,d,*_=rooms[key]
    return Part(anchor(key),(x+dx,y+dy,d+dd),**kwargs)
def spindle(q,color):
    b=q.box
    b(0,0,0,.56,.81,.56,color)
    for j in range(5):b(0,-.3+.15*j,0,.62,.067,.62,(SCARLET if color==RED else FOAM) if j%2 else color)
    for s in (-1,1):
        b(0,s*.412,0,.78,.096,.78,WOOD)
        b(0,s*.469,0,.64,.047,.64,BRASS)
        b(0,s*.53,0,.18,.115,.18,BRONZE)
def shears(key):
    for s in (-1,1):
        q=part(key,0,4.23,0,roll=s*24,mode=1,period=114,amount=11*s,phase=.25)
        b=q.box
        b(0,.52,0,.15,1.12,.12,STEEL)
        b(.067*s,.45,.04,.063,.87,.09,ICE)
        b(0,1.12,0,.075,.19,.08,IVORY)
        b(0,-.27,0,.13,.55,.13,BRONZE)
        q.ring(0,-.81,0,.326,.124,.15,BRASS,6)
    q=part(key,0,4.23,0)
    q.stud(0,0,.109,FIRE,.185)
    for s in (-1,1):chain(q,s*.92,2.77,0,2.59)
    for s in (-1,1):q.box(s*.46,.18,-.13,.97,.11,.14,GOLD)
def atrium(key,variant):
    x,y,d,w,h=rooms[key]
    # Keep moving ornaments above heads. Wrap around existing centre lamps.
    r=min(1.94,(w-1)*.52,(h-1)*.52)
    q=part(key,0,4.62,0)
    b=q.box
    for s in (-1,1):
        for t in (-1,1):
            chain(q,s*r,2.38,t*.42,2.39)
            diamond(q,s*r,-.38,t*.42,.26,STAR if variant==1 else FIRE)
        b(s*r,.02,0,.18,.19,1.07,GOLD)
        b(0,.02,s*.42,2*r,.13,.125,UMBER)
        b(0,.10,s*.42,2*r,.064,.125,BRASS)
        for i in range(-3,4):b(i*r/4,0,s*.5,.087,.087,.09,FIRE)
    b(0,0,0,2*r,.11,.14,BRONZE)
    if variant==0:
        for i in (-1,0,1):
            q=part(key,i*r*.62,3.83 if i==0 else 4.01,0,mode=2,period=108+i*17,amount=18,phase=i*.27,size=1 if i==0 else .7)
            chain(q,0,.79 if not i else .91,0,.39)
            spindle(q,TEAL if i==0 else RED)
    elif variant==1:
        q=part(key,0,3.89,0,mode=2,period=173,amount=37)
        q.ring(0,0,0,.67,.085,.11,BRASS,9)
        q=part(key,0,3.89,0,mode=3,period=214,amount=360)
        q.ring(0,0,0,.52,.083,.086,TEAL,8)
        diamond(q,0,0,0,.43)
        for i in (-1,1):diamond(q,i*.55,0,0,.19,FIRE)
    elif variant==2:
        for s in (-1,1):
            q=part(key,s*r*.55,4.49,0,mode=1,period=120,phase=.25*s,amount=7)
            chain(q,0,0,0,.48)
            q.box(0,-.5,0,.4,.05,.1,GOLD)
            for i in range(5):
                h=.57+.21*math.cos(i*1.4)
                q.box((i-2)*.132,-.52-h*.5,0,.132,h,.14,RED if i%2 else SCARLET)
                q.box((i-2)*.132,-.52-h,0,.133,.067,.15,BRASS)
        q=part(key,0,4.015,0,mode=2,period=160,amount=33)
        face(q)
    elif variant==3:
        gantry=q
        for s in (-1,1):
            gantry.box(s*.7,-.34,-.16,.14,.71,.12,UMBER)
            gantry.box(s*.7,-.69,-.12,.19,.19,.29,BRONZE)
            q=part(key,s*.7,3.94,0,mode=3,amount=360*s,period=199,phase=.041*(1+s)/2)
            gear(q,.58,GOLD if s<0 else JADE,STAR)
    else:
        for i in range(-4,5):
            q=part(key,i*.325,4.54,0,mode=1,amount=3.5,period=111,phase=i*.08)
            h=.59+(.5+.5*math.cos(i*.83))*.82
            b=q.box;b(0,-h/2,0,.219,h,.24,BRONZE)
            b(-.05,-h/2,.132,.066,h,.035,BRASS)
            b(0,-h,0,.28,.09,.28,GOLD)
            b(0,-h+.123,.14,.12,.067,.05,FIRE)


def workshop():
    a=(-4,68,2)
    q=Part(a,(0,71.72,-3.18))
    marquee(q,0,.4,0,6.1)
    for s in (-1,1):
        wing(q,s,.32,.19,2.24,TEAL,STAR)
        chain(q,s*2.83,1.56,0,1.12)
        diamond(q,s*2.83,-.12,0,.42)
    q=Part(a,(0,72.21,-3.47),size=1.38)
    q.ring(0,0,-.17,.71,.13,.12,BRASS,8)
    bird(q)
    for key in ('check','rags','dolls','bench'):atrium(key,0)
    shears('cut')
    q=part('jump',0,4.87,4.9)
    marquee(q,0,.68,0,10.6)
    for s in (-1,1):
        wing(q,s,.32,0,3.54,RED,FIRE)
        chain(q,4.32*s,.65,0,1.14)
        spindle(part('jump',s*4.32,3.86,4.9,mode=2,amount=360,period=116),TEAL)
    q=part('jump',0,4.6,4.51,mode=1,amount=7,period=160,size=1.53)
    gear(q,.89,BRASS,STAR)
    face(part('jump',0,4.6,4.18,mode=2,amount=22,period=153))
def lenses():
    for key in ('up','east','west','duo'):atrium(key,1)
    for y,d in ((37,74),(31,37)):
        a=(81,y,d)
        q=Part(a,(81,y+2.01,d+.75))
        # Radial shutter housing and articulated brass petals.
        q.ring(0,0,0,1.53,.14,.17,BRONZE,16)
        q.ring(0,0,.116,1.38,.069,.096,BRASS,14)
        for i in range(20):
            angle=i*pi/10
            q.stud(1.54*cos(angle),1.54*sin(angle),.13,STAR if i%5==0 else FIRE,.097)
        for s in (-1,1):
            q=Part(a,(81+s*1.46,y+1.58,d+.3),roll=0,mode=5,amount=-s*51)
            for j in range(3):
                q.box(s*.157*j,1.02-j*.18,0,.143,1.65-j*.32,.146,(BRASS,JADE,TEAL)[j])
                q.box(s*.157*j,1.85-j*.34,0,.147,.122,.15,STAR)
            q.stud(0,.18,.1,FIRE,.16)
        # Three aligned reflectors mirror the rhythm above the projector.
        for i in range(3):
            q=Part(a,(80.21+.79*i,y+4.07,d+.44))
            chain(q,0,.9,0,.82)
            q.ring(0,0,0,.32,.106,.1,BRASS,5)
            diamond(Part(a,(80.21+.79*i,y+4.07,d+.41),condition=1+i),0,0,0,.30,FIRE)
            diamond(Part(a,(80.21+.79*i,y+4.07,d+.41),condition=4),0,0,0,.32)
def wardrobe():
    for key in ('coats','wing','solo','pass'):atrium(key,2)
    for x in (29,37):
        a=(x,16,79)
        q=Part(a,(x,16,79.48))
        for s in (-1,1):
            q.box(s*1.026,1.36,0,.18,2.72,.21,UMBER)
            for i in range(7):q.stud(s*1.026,.31+i*.358,.128,FIRE,.129)
        marquee(q,0,2.76,0,2.41)
        for s in (-1,1):wing(q,s,3.11,.064,1.28,SCARLET,FIRE)
        diamond(q,0,3.06,.298,.42)
    q=part('mirror',0,4.73,4.5)
    for s in (-1,1):fringe(q,2.44*s,0,0,4.87,.69,RED,SCARLET,16)
    q=part('masks',3,3.8,4.42)
    marquee(q,0,0,0,4.96)
    for s in (-1,1):
        fringe(q,s*1.91,-.12,.15,1.18,.84,PLUM,PINK,7)
        diamond(q,s*1.82,-1.31,.1,.24)
    # The order is copied from the server's W11 rotation, never a fixed answer.
    for a in ((30,18,62),(31,18,44)):
        x,y,d=a
        q=Part(a,(x,y+1.69,d-.18))
        marquee(q,0,.46,0,3.73)
        for j in range(3):
            for value in range(3):
                q=Part(a,(x+(j-1)*1.07,y+1.46,d-.35),condition=10+j*3+value,size=.86)
                icon(q,value)
    for s in (-1,1):
        q=part('poster',s*2.53,4.37,3.71)
        fringe(q,0,0,0,3.45,.75,PLUM,PINK,12)
def rail():
    for k in ('desk','hoist','work','guardcloth'):atrium(k,3)
    for i in (-1,1):
        a=(68,3,56)
        q=Part(a,(69,7.36,57+i*2.29))
        for s in (-1,1):
            q.box(s*2.4,0,0,4.8,.261,.2,SHADOW)
            q.box(s*2.4,.136,0,4.8,.054,.21,GOLD)
            for j in range(5):q.stud(s*(.55+j*.85),0,.108,FIRE,.13)
            wheel=Part(a,(69+s*2.2,7.65,57+i*2.26),mode=6,amount=360*s,period=86)
            gear(wheel,.72,GOLD,STAR)
    governor()

def governor():
    # A three-step dial above the existing wind-up handle. The three
    # windows read the real illuminated row, also for the lever fallback.
    # No blocks cover the cogs, handle, signal row, loot or standing lane.
    anchor=(97,3,78)
    face=(92,6.346,77.61)
    q=Part(anchor,face)
    b=q.box
    # Back rail sits on the existing bank, spindle joins it to the front dial.
    b(0,-.214,-1.258,2.833,.248,.91,UMBER)
    b(0,-.19,-.681,.39,.286,1.42,BRONZE)
    b(0,-.038,-.5,.216,.204,.934,BRASS)
    b(0,-.143,.106,2.815,.29,.34,CHERRY)
    b(0,-.257,.118,2.944,.086,.37,BRASS)
    for s in (-1,1):
        for i in range(10):
            # Tiered cheeks follow the barrel vault.
            x=1.311-i*.13
            y=.17+(.99*math.sqrt(max(0,1-(x/1.39)**2)))
            b(s*x,y*.5,.087,.14,y,.262,UMBER)
            b(s*x,y,.148,.165,.141,.32,BRONZE)
            b(s*x,y-.062,.307,.14,.08,.05,GOLD)
        b(s*1.253,.183,.16,.29,.557,.403,WOOD)
        b(s*1.253,.185,.38,.068,.525,.052,BRASS)
        b(s*1.25,.482,.166,.362,.149,.408,BRONZE)
        q.stud(s*1.255,.487,.397,LEMON,.102)
    b(0,.616,.15,.457,1.179,.285,UMBER)
    b(0,1.181,.242,.646,.144,.303,BRASS)
    b(0,1.302,.253,.367,.12,.19,GOLD)
    for i in range(-10,11):
        x=i*.101
        h=math.sqrt(max(0,1.08**2-x*x))
        b(x,h*.5,.25,.102,h,.157,TEAL)
    # Red stop at zero, increasing white notches count the three eight-second intervals.
    for i in range(25):
        a=(i-12)*5*pi/180
        u,v=sin(a),cos(a)
        tick=i%8==0
        radius=.94 if tick else .985
        b(u*radius,v*radius,.349,.089 if tick else .04,.098 if tick else .04,.06,
          (SCARLET if i==0 else IVORY) if tick else BRASS)
        if tick:
            n=i//8
            if n==0:
                q.ring(u*.777,v*.777,.361,.086,.042,.065,SCARLET,3)
            else:
                for j in range(n):
                    t=(j-(n-1)*.5)*.084
                    b(u*.751+t*v,v*.751-t*u,.363,.061,.071,.061,STAR)
    for s in (-1,1):
        b(s*.863,.006,.326,.761,.079,.084,GOLD)
        q.stud(s*1.264,-.124,.334,BRASS,.11)
    # Real shaft, geared sectors and a counterbalanced enamel pointer.
    b(0,0,.373,.296,.298,.487,BRONZE)
    wheel=Part(anchor,face,mode=10,amount=86)
    wheel.ring(0,0,.388,.251,.07,.07,BRASS,7)
    for i in range(12):
        t=i*pi/6
        wheel.box(.262*cos(t),.262*sin(t),.379,.071,.074,.056,GOLD)
    pointer=Part(anchor,face,mode=10,roll=60,amount=-40)
    pointer.box(0,.407,.47,.091,.807,.099,BRONZE)
    pointer.box(0,.428,.534,.043,.776,.042,LEMON)
    pointer.box(0,.804,.485,.116,.14,.09,IVORY)
    pointer.box(0,-.121,.47,.182,.098,.107,RED)
    pointer.box(0,0,.527,.26,.23,.112,GOLD)
    pointer.stud(0,0,.601,LEMON,.107)

def orchestra():
    for k in ('guard','tune','rest'):atrium(k,4)
    for k in ('pit','guard','tune'):
        x,y,d,w,h=rooms[k]
        # Graduated pipe banks left and right of the doors.
        for s in (-1,1):
            q=part(k,s*(w-2.37),3.22,h-1.42)
            b=q.box
            for i in range(7):
                xx=s*(i-3)*.286
                length=.82+.175*i
                b(xx,.75-length*.5,0,.25,length,.215,BRONZE)
                b(xx-.052,.75-length*.5,.118,.074,length,.04,BRASS)
                b(xx,.75-length,0,.275,.1,.29,GOLD)
                b(xx,.94-length,.137,.164,.078,.04,NAVY)
                b(xx,1.024-length,.123,.192,.053,.041,FIRE)
            b(0,.81,0,2.16,.16,.29,UMBER)
            chain(q,0,1.85,0,1.02)


def stage():
    a=(103,-31,74)
    # Centrepiece: two-tier winged lunar clock, over the split curtains.
    q=Part(a,(103,-20.56,72.05))
    q.ring(0,0,0,2.1,.28,.4,UMBER,17)
    q.ring(0,0,.24,1.96,.14,.12,BRASS,16)
    q.ring(0,0,.32,1.68,.095,.07,TEAL,14)
    for i in range(24):
        t=i*pi/12;q.stud(1.86*cos(t),1.86*sin(t),.295,FIRE if i%3 else STAR,.112 if i%3 else .196)
    for s in (-1,1):
        wing(Part(a,(103+s*1.52,-20.64,72.09),roll=s*15,mode=1,period=268,amount=s*3),s,.4,0,5.51,TEAL,STAR)
    q=Part(a,(103,-20.56,71.64),mode=3,amount=-360,period=860)
    for i in range(8):
        t=i*pi/4
        diamond(q,1.36*cos(t),1.36*sin(t),0,.223,STAR if i%2 else FIRE)
    crest(Part(a,(103,-20.58,71.42),size=1.12))
    # Three discontinuous, physical perches. Keep the 2-block leap gaps.
    for cx,w in ((96,7),(103,5),(110,7)):
        q=Part(a,(cx,-26.5,67.43))
        marquee(q,0,-.17,0,w-.06)
        q.box(0,.27,0,w-.053,.094,.21,BRASS)
        for s in (-1,1):
            x=s*(w/2-.23)
            q.box(x,0,0,.215,.97,.239,BRONZE)
            q.stud(x,.157,.148,STAR,.14)
            # Back stays routed behind the bird, outside the forward dive arc.
            chain(q,x,10.43,-1.23,10.51)
            q.box(x,-.07,-.67,.113,.123,1.26,GOLD)
        for x in range(-(w//2),w//2+1):
            q.box(x,.13,.06,.265,.074,.12,JADE)
    for s in (-1,1):
        x=103+s*10.86
        q=Part(a,(x,-22.19,72.95))
        q.box(0,-4,0,.43,8.52,.47,UMBER)
        for j in range(7):
            xx=s*(j-3)*.286
            q.box(xx,-3.96,.165 if j%2 else 0,.296,8.11,.36,(PLUM,WINE,RED,SCARLET,RED,WINE,PLUM)[j])
            q.box(xx,-8.04,.23,.293,.17,.44,GOLD)
        for k in (-5.61,-.04):marquee(q,0,k,.34,2.31)
        diamond(q,0,-5.75,.71,.67)
        for i in range(3):
            q=Part(a,(103+s*(2.03+3.46*i),-22.24,73.39))
            fringe(q,0,0,0,3.54,.9,RED,WINE,14)
        # Wing boxes, separate from the boss's real three-actor rig.
        for j in range(3):
            q=Part((97 if s<0 else 109,-20,64),(103+s*13.4,-23.7,55+6.6*j),yaw=-s*90)
            marquee(q,0,0,0,4.42)
            fringe(q,0,-.21,0,4.38,.86,PLUM,RED,17)
            for i in (-1,1):
                chain(q,1.94*i,2.78,0,2.77)
                diamond(q,1.94*i,-1.24,0,.264)
    # A row of hand-cut shell lights along the actual aisle. Never on a stair tread.
    for x,s in ((98,1),(108,-1)):
        for y in range(-19,-31,-2):
            d=37+(-19-y)
            q=Part((x,y,d),(x+s*1.28,y+.16,d))
            q.box(0,.35,0,.168,.67,.168,BRONZE)
            q.box(0,.08,0,.29,.12,.29,UMBER)
            diamond(q,0,.79,0,.27,FIRE)



def crest(q):
    # Gilt hollow-eyed theatre mask matching the cutaway's banners and proscenium.
    q.tile([
        'ggg...........ggg','gbgggg.....ggggbg','ggbbbgggggggbbbgg',
        '.ggbbbbfffbbbbgg.','.gggkkkgbgkkkggg.','..gggkkgbgkkggg..',
        '...gggggbggggg...','....ggggbgggg....','....gbbkkkbbg....',
        '.....ggggggg.....','.......ggg.......'],
        {'g':GOLD,'b':BRASS,'f':FIRE,'k':DARK},.174,0,.33)
    for s in (-1,1):
        for i in range(4):q.box(s*(.29+i*.247),.47+.086*i,.20,.27,.12,.19,LEMON if i==0 else BRASS)
        q.box(s*.66,-.32,.18,.27,.26,.085,BRONZE)
    q.box(0,.01,.217,.168,.67,.15,BRASS)
    q.box(0,-.256,.239,.23,.124,.205,LEMON)
def glacial_boxes():
    a=(114,37,68)
    for i,d in enumerate((68,71,74)):
        q=Part(a,(118.385,37,d),yaw=-90)
        b=q.box
        # Wall-side plinths and pointed arches, stepped inward by one stone each course.
        b(0,2.4,-.01,2.97,4.8,.086,NAVY)
        for s in (-1,1):
            b(s*1.382,1.96,.14,.245,3.98,.28,SLATE)
            b(s*1.27,1.96,.182,.042,3.71,.21,JADE)
            for y in (.16,3.68):b(s*1.38,y,.17,.29,.26,.32,STEEL if y>.2 else BRONZE)
            for j in range(5):b(s*(1.245-j*.25),3.88+j*.213,.12,.298,.46,.256,SLATE)
        b(0,.147,.31,1.94,.274,.83,TEAL)
        b(0,.314,.31,1.66,.102,.68,FOAM)
        b(0,.408,.31,1.42,.091,.66,JADE)
        diamond(q,0,3.93,.36,.33,STAR)
        chain(q,0,4.64,.36,.53)
        q=Part(a,(118.07,37.46,d),yaw=-90)
        b=q.box
        # Three different costumes, all deliberately still. Separate from the live dolls.
        if i==1:
            for j in range(6):
                w=1.38-.136*j
                b(0,.12+j*.208,.07,w,.213,.54-.042*j,JADE if j%2==0 else TEAL)
                b(-.156,.12+j*.208,.362-j*.021,w*.17,.209,.043,ICE)
            b(0,1.20,.06,.747,.098,.41,GOLD)
        else:
            for s in (-1,1):
                b(.198*s,.46,.056,.213,.91,.256,SLATE)
                b(.198*s,.11,.138,.26,.19,.4,JADE)
                b(.198*s,.925,.055,.31,.52,.33,TEAL)
            if i==2:b(0,.935,-.142,1.11,1.42,.19,SLATE)
        b(0,1.57,.087,.646,.74,.382,JADE if i==1 else SLATE)
        b(0,1.24,.088,.683,.096,.399,BRONZE)
        b(0,1.906,.103,1.041,.17,.432,FOAM if i!=2 else ICE)
        for s in (-1,1):
            b(s*.48,1.68,.112,.235,.498,.31,TEAL)
            b(s*.55,1.31 if i!=2 else 1.59,.188,.181,.461,.241,STEEL)
            b(s*.55,1.072 if i!=2 else 1.37,.218,.2,.17,.219,ICE)
        if i==2:
            b(0,1.31,.514,1.29,.125,.146,BRASS)
            b(0,1.14,.522,1.059,.238,.126,TEAL)
        b(0,2.265,.082,.557,.554,.471,FOAM)
        b(0,2.254,.34,.45,.297,.06,TEAL)
        for s in (-1,1):b(.113*s,2.274,.388,.092,.057,.032,STAR)
        if i==0:
            b(0,2.56,.075,.61,.138,.494,BRONZE)
            b(-.173,2.797,.085,.157,.429,.1,ICE)
        if i==2:b(0,2.613,.078,.64,.24,.538,SLATE)

def pine_scene():
    a=(103,-31,74)
    # The R3 painted linen remains the rear flat. Snowy branches occupy the
    # 0.96 block air gap between the travelling velvet and this original linen.
    q=Part(a,(103,-31,75.925))
    def b(x,y,z,w,h,depth,tile):q.box(x,y,z*.683,w,h,depth*.683,tile)
    for j,c in enumerate((FOAM,ICE,STEEL,SLATE,TEAL,NAVY,INK)):
        b(0,1+j*2,0,21.98,2.01,.1,c)
    # Layered moon behind frosted hill flats, physical thickness at the turned-out edges.
    for j,w in enumerate((.82,1.84,2.23,2.48,2.55,2.48,2.23,1.84,.82)):
        b(1.34,4.87+.263*j,.081,w,.268,.056,STAR if j%4 else ICE)
    for j in range(26):
        x=-10.3+(j*13%27)*.762;y=5.44+(j*7%17)*.463
        if abs(x-1.3)<1.9 and y<9:continue
        side=.055+.041*(j%3);b(x,y,.111,side,side,.05,ICE if j%2 else STAR)
    for k in range(-27,28):
        x=k*.398
        h=2.12+1.21*abs(sin(k*.317))+.46*sin(k*.482)+.155*abs(k)
        b(x,h/2,.161,.405,h,.096,STEEL if k>0 else SLATE)
        b(x,h,.169,.407,.22,.11,ICE)
    for layer in (0,1):
        for i in range(-9,10):
            x=i*1.139+(.61 if layer else 0)
            h=2.95+abs(x)*.405+.84*cos(i*2.7+layer)+.77*layer
            z=.322+.238*layer
            m=TEAL if layer==0 else NAVY
            b(x,h*.48,z,.25,h*.96,.14,m)
            for j in range(6):
                w=(1.74-j*.263)*(.59+h*.067)
                b(x,h*(.321+.124*j),z,w,.135*h,.154,m)
                if layer==0 and j%2==0:b(x,h*(.36+.124*j),z+.083,w*.79,.09,.04,FOAM)
            b(x,h*.983,z,.146,.36,.14,ICE if i%3==0 else m)
    for i in range(-18,19):
        h=.35+abs(i)*.072+.243*sin(i*1.8)
        b(i*.594,h/2,.81,.596,h,.12,ICE)
    # The snow line flickers only at the edges, behind the actual curtain and telegraphs.
    for s in (-1,1):
        q=Part(a,(103+s*8.15,-29,75.288),mode=1,amount=3*s,period=292,phase=(s+1)*.185)
        for j in range(7):
            q.box(s*.24*j,1.2*j,.01,.082,.082,.074,STAR)
def fitting():
    # Silhouettes against the back wall at the second, taller costume rail.
    for key in ('coats','wing'):
        x,y,d,w,h=rooms[key]
        for s in (-1,1):
            if key=='wing' and s<0:continue
            u=x+s*3.13
            q=Part(anchor(key),(u,y+3.46,d+h-.712))
            q.box(0,.271,-.027,3.92,.166,.188,UMBER)
            for t in (-1,1):
                chain(q,1.59*t,2.53,-.01,2.27)
                q.box(1.5*t,0,-.025,.105,.487,.137,BRASS)
            q.box(0,0,0,3.68,.077,.124,GOLD)
            for j in range(3):
                q=Part(anchor(key),(u+(j-1)*1.153,y+3.46,d+h-.827),mode=1,amount=1.76,period=114+j*19,phase=(j+1)*.227)
                b=q.box
                base,shade,edge=((PLUM,WINE,ROSE),(RED,WINE,BRASS),(TEAL,NAVY,GOLD))[(j+1+s)%3]
                b(0,-.124,-.103,.069,.31,.082,GOLD)
                b(0,-.281,-.017,.801,.091,.104,OAK)
                b(0,-.46,0,.781,.31,.275,base)
                b(0,-.844,0,.482,.68,.263,shade)
                b(0,-1.126,0,.514,.074,.29,edge)
                for t in (-1,1):
                    b(t*.379,-.779,.016,.143,.896,.21,base)
                    b(t*.379,-1.192,.02,.168,.085,.223,edge)
                    b(t*.075,-.612,.185,.126,.461,.096,edge)
                    for m in range(4):
                        length=1.04+j*.16-.057*m
                        b(t*(.058+m*.115),-1.157-.5*length,.027-.016*m,.117,length,.312,base if m%2 else shade)
                        b(t*(.058+m*.115),-1.171-length,.023-.016*m,.117,.077,.324,edge)
                q.stud(0,-.481,.205,FIRE,.076)
            for j in range(-1,2):face(Part(anchor(key),(u+j*1.174,y+4.679,d+h-.64),size=.762),int(j==0))

if __name__=='__main__':
    workshop();lenses();wardrobe();rail();orchestra();stage()
    glacial_boxes();pine_scene();fitting()
    sys.modules['sets']=sys.modules[__name__]
    import flytower
    flytower.make()
    flytower.belfry()
    import oriel
    oriel.gallery()
    import vignettes
    vignettes.make()
    import ribs
    ribs.make()
    import regalia
    regalia.make()
    import joinery
    joinery.bars()
    import sidewalls
    sidewalls.make()
    import regie
    regie.make()
    import passages
    passages.make()
    import reliefs
    reliefs.make()
    import hoist
    hoist.make()
    write()
