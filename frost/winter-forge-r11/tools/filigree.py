"""Final fittings. Surfaces are solid on both sides, including details hidden by the shop camera."""
from metal import *

IVORY=0xf5ebce
IRIS=0x9befff
DUSK=0x191c33
BRASS=0xb07439
SUNLIT=0xffce76
FIR=0x254751
BLOOD=0x8d2834

def bone(m,part):
    m.part(part,*m.pivots[part])

def seam(m,pts,c,d,width=.16,e=0):
    # Capless relief strip, continuous mitered corners, dark side walls.
    heights=[d/2-.078,d/2+.011]
    seg=[]
    for a,b in zip(pts,pts[1:]):
        x,y=b[0]-a[0],b[1]-a[1]
        l=max(hypot(x,y),1e-5);seg.append((-y/l,x/l))
    for sign in (-1,1):
        prev=None
        for k,(x,y) in enumerate(pts):
            u,v=seg[max(k-1,0)];a,b=seg[min(k,len(seg)-1)]
            dlt=.5*width/max(.65,1+u*a+v*b)
            X=dlt*(u+a);Y=dlt*(v+b)
            frame=[(x+X,y+Y,heights[0]*sign),(x+X,y+Y,heights[1]*sign),(x-X,y-Y,heights[1]*sign),(x-X,y-Y,heights[0]*sign)]
            if prev:
                for j in range(3):
                    q=[prev[j],prev[j+1],frame[j+1],frame[j]]
                    m.face(c if j==1 else shade(c,.63),q if sign>0 else q[::-1],e)
            prev=frame

def pin(m,x,y,size,depth,c=GOLD,gem=PALE,hot=False):
    m.oval(x,y,size,size,depth,shade(c,.74),n=6,bv=min(.105,size*.12))
    m.inlay(x,y,size*.61,size*.61,depth,gem,n=5,e=int(hot))

def loop(m,x,y,radius,depth,metal=GOLD):
    m.ring(x,y,radius,radius,.16,depth,shade(metal,.72),n=12)
    m.ring(x,y,radius-.16,radius-.16,.12,depth+.025,metal,n=12,rot=15)

def both(m,points,c,d,width=.16,e=0):
    for sign in (-1,1):seam(m,[(x*sign,y) for x,y in points],c,d,width,e)

def frost_star(m,x,y,r,d,c=IRIS,ink=MOON):
    for j in range(6):
        a=60*j
        left=spin(-r*.085,r*.57,a)
        tip=spin(0,r,a)
        right=spin(r*.085,r*.57,a)
        m.poly([(x,y),(x+left[0],y+left[1]),(x+tip[0],y+tip[1]),(x+right[0],y+right[1])],d,ink)
    m.inlay(x,y,r*.54,r*.54,d,c,n=6)

def scythe(m):
    # The ivory jaw closes round the ferrule. Hinged cheek plates and a dorsal spine.
    m.turn([(7.44,.72,SLATE),(8.64,.95,FIR),(9.61,.77,SLATE),(12.48,1.08,0x354754),
            (13.19,1.31,BRONZE),(13.36,1.31,GOLD),(14.59,1.86,FIR),(15.11,1.72,BONE)],10)
    for k in range(3):m.ferrule(9+k*1.12,.99+.064*k,0x71928c,.28)
    for s in (-1,1):
        m.poly([(2.63*s,20.55),(3.86*s,19.65),(3.41*s,17.21),(2.03*s,16.56),(1.85*s,17.67)],
            4.12,SAND,bevel=.22,edge=BONE)
        m.poly([(.24*s,19.39),(1.37*s,20.52),(3.49*s,20.79),(2.42*s,19.64),(1.39*s,19.84)],
            4.77,IVORY,bevel=.095,edge=SAND)
        m.poly([(.32*s,19.11),(1.97*s,19.7),(2.41*s,18.79),(1.77*s,17.57),(.72*s,17.97)],
            4.48,0x102430,bevel=.15,edge=FIR)
        m.inlay(1.38*s,18.58,.75,1.59,4.52,0x7affcf,r=s*12)
        m.oval(1.34*s,18.61,.18,.81,4.97,0x1b696a,n=5,bv=0)
        # Horn segments taper from ochre at the cheek to bleached bone at the tips.
        m.blade([(20.43,2.52*s,.8,.91),(22.58,s*4.12,.79,.8),(24.17,s*4.62,.56,.61),
            (25.38,4.35*s,.43,.48),(26.87,s*3.47,.05,.05)],SAND,IVORY,BONE)
        for t in range(3):
            m.box((3.44+.42*t)*s,21.82+t*.83,1.88-.18*t,.26,1.82-.14*t,BRASS,r=(-35+7*t)*s,bv=.06)
        m.box(1.52*s,15.97,.59,2.12,4.28,IVORY,r=-7*s,bv=.13)
        m.box(.49*s,15.92,.76,1.84,4.33,BONE,bv=.15)
        m.gem(.34*s,17.11,.5,1.1,4.74,NIGHT,e=0,r=17*s)
    m.inlay(0,20.88,.89,1.24,4.33,TURQ)
    seam(m,[(-5.4,18.62),(-3.92,20.05),(-3.31,19.31)],BONE,2.36,.27)
    seam(m,[(3.41,16.94),(8.39,15.55),(12.88,12.59),(16.64,7.44)],0x1f555d,2.18,.34)
    seam(m,[(3.23,16.48),(8.21,15.01),(12.48,12.21),(15.31,8.48)],BONE,2.23,.16)
    seam(m,[(3.63,14.4),(6.43,13.69),(11.55,11.23),(15.49,7.27),(19.23,2.4)],MILK,1.91,.145,1)
    for k in range(6):
        x=4.23+k*1.45;y=15.31-.33*k-.067*k*k
        m.box(x,y,.23,.92,2.25,0x41676b,r=-33-4*k)
    for k,(x,y,angle) in enumerate([(6.58,20.11,-22),(9.15,18.94,-33),(11.66,17.16,-46),(13.67,15.31,-56)]):
        pin(m,x,y,.68,2.63,SAND,BONE)
        m.box(x+.54,y-.67,.18,1.09,2.37,IVORY,r=angle)
    m.part('awFins',10.34,19.23)
    for k in range(3):
        x,y=9.4+2.01*k,19.54-1.85*k
        m.poly([(x-.56,y-.52),(x+.82,y+.87),(x+3.16-k*.42,y+1.23),(x+1.26,y-.35),(x+.72,y-1.6)],
            1.33,0x437471,bevel=.11,edge=BONE)
        m.gem(x+1.26,y+.59,1.51,.5,1.49,TURQ,r=24)
    bone(m,'mote')
    m.ring(-4.91,12.71,1.24,2.51,.18,.8,SAND,n=6)
    pin(m,-4.91,18.01,.92,2.56,BRONZE,SUN)

def axe(m):
    # Riveted heat shields over the iron core; the two crescent edges are ground independently.
    m.turn([(7.91,.82,BLOOD),(8.54,1.22,WINE),(9.51,1.05,BRONZE),(11.63,1.46,SLATE),
       (12.27,1.69,GOLD),(12.66,1.83,BRASS)],10)
    for y,r in [(8.44,1.26),(9.73,1.26),(11.65,1.54)]:m.ferrule(y,r,COPPER,.35)
    both(m,[(2.34,19.46),(4.31,19.4),(5.87,20.58),(6.88,18.18),(6.91,16.43)],COPPER,2.28,.27)
    both(m,[(2.13,13.77),(4.21,13.45),(6.54,11.72),(7.02,13.53),(6.46,14.82)],BRASS,2.31,.29)
    both(m,[(5.52,22.64),(7.58,20.46),(8.64,17.51),(8.34,13.01),(9.79,10.07)],0x913737,2.47,.29)
    both(m,[(6.85,22.73),(8.68,20.27),(9.93,17.73),(9.55,12.82),(9.23,10.15)],0xffa05a,2.51,.41)
    both(m,[(1.56,13.02),(2.36,15.37),(2.43,18.36),(1.46,20.04)],COPPER,3.98,.25)
    for s in (-1,1):
        for j in range(3):
            x=s*(4.48+.85*j)
            m.box(x,14.71-j*.31,.33,1.14,2.29,0x361a28,r=s*22,bv=.06)
            m.box(x+.06*s,14.68-j*.31,.14,.87,2.34,0xee6837,r=s*22,e=1)
        pin(m,3.19*s,18.79,.96,2.65,BRONZE,SUNLIT)
        pin(m,3.32*s,14.33,.89,2.67,BRASS,GOLD)
        m.bar((1.37*s,13.19),(3.18*s,14.33),.6,2.54,0x804034,bv=.115)
        m.poly([(2.1*s,19.66),(2.32*s,22.14),(3.16*s,21.49),(3.93*s,19.3)],1.74,0x392136,bevel=.15,edge=GOLD)
        for j in range(3):
            x=s*(.73+.54*j)
            m.box(x,12.82,.19,.83,4.38,shade(BRONZE,1.16),r=s*17,bv=.035)
        m.box(1.46*s,16.56,.29,4.83,4.22,BRONZE,bv=.069)
    m.ring(0,16.54,2.28,3.1,.38,4.53,GOLD,n=4)
    m.ring(0,16.54,1.8,2.49,.18,4.64,0xfb7344,n=4,e=1)
    m.part('vents',0,16.54)
    for r in (-1,1):
        for k in (-1,1):
            m.gem(1.74*r,16.54+k*2.35,.93,1.74,4.71,LAVA,r=-r*k*25,e=2)
    bone(m,'furnace')
    m.inlay(0,16.54,1.05,1.95,6.17,SUNLIT)

def camp(m):
    # A small cast-brass storm lantern with a cage, hanging wick and two-stage chimney.
    bone(m,'lamp')
    m.box(4.56,15.11,3.62,.34,3.3,BRONZE,bv=.09)
    m.box(4.56,15.58,1.33,.74,1.97,SLATE,bv=.19)
    for s in (-1,1):
        m.bar((4.56+s*1.41,14.5),(4.56-s*1.41,11.19),.17,2.82,BRASS,bv=.04)
        m.box(4.56+s*1.45,12.92,.15,3.58,2.77,SUNLIT)
        m.gem(4.56+.86*s,15.71,.32,1.09,2.11,PALE)
        pin(m,4.56+s*1.83,10.95,.42,3.24,BRONZE,GOLD)
    m.inlay(4.56,12.81,1.39,2.25,2.91,0xffd26d,n=6)
    for y in [11.43,14.31]:m.box(4.56,y,3.52,.17,2.92,0xffbc5b)
    m.part('core')
    pin(m,4.57,18.18,.92,2.13,COPPER,BONE)
    m.ferrule(16.51,1.24,BRONZE)
    for s in (-1,1):
        m.blade([(17.84,1.31*s,.59,.56),(19.83,2.83*s,.47,.42),(22.36,3.02*s,.31,.32),
            (23.67,2.8*s,.02,.02)],BRONZE,GOLD,SUNLIT)
        seam(m,[(.73*s,22.5),(.92*s,24.61),(.27*s,29.28)],BRONZE,1.86,.17)
        pin(m,1.29*s,20.32,.56,2.74,GOLD,BRASS)
    m.ring(0,20.58,1.28,1.93,.19,2.52,GOLD,n=4)
    m.ring(0,20.58,1.61,2.32,.12,2.41,MOON,n=4)
    for j in range(3):
        y=10+j*1.86
        m.ferrule(y+.53,.9,BRASS,.18)
        m.ferrule(y-.53,.9,BRASS,.18)
    m.ferrule(-8.14,.94,COPPER,.21)
    m.ferrule(-8.76,.96,SUN,.23)
    m.gem(0,-10.31,1.49,2.34,1.59,0xff8b48,e=0)

def fit(m):
    m.part('core')
    job={1:surgeon,3:quiet,4:venom,11:twins,22:twins,12:shadow,5:gate,6:axe,7:hound,8:camp,9:chimes,13:winter,14:furnace,15:throne,
         16:voices,17:solar,18:scythe,19:archon,20:bow,23:cut_ruby}.get(m.id)
    if job:job(m)
    if m.id==5:rampart(m)

def along_x(m,fn):
    side=Mesh(-1,m.a,m.b)
    fn(side)
    for c,e,pts in side.faces['core']:
        m.face(c,[(z,x,y)for x,y,z in pts],e)

def hound(m):
    # A bent wrist grip, brass guard and trigger use the YZ plane under the stock.
    def under(a):
        a.poly([(-.92,-.6),(1.21,-.8),(1.08,-2.16),(.54,-4.76),(-1.72,-5.24),
            (-1.84,-4.87),(-1.04,-3.46)],1.86,LEATHER,bevel=.23,edge=BRASS)
        a.poly([(-.79,-1.69),(.64,-1.78),(.13,-4.31),(-1.26,-4.69)],1.99,0x793f2c,bevel=.105,edge=BRONZE)
        for k in range(4):a.bar((-.9-k*.11,-2.32-k*.46),(.52-k*.09,-2.05-k*.46),.18,2.1,BRONZE,bv=.045)
        a.path([(.63,-3.13),(2.86,-2.88),(3.38,-1.46)],.36,.74,GOLD,bv=.08)
        a.path([(2.11,-1.21),(1.76,-2.34),(2.14,-2.59)],.31,.44,SLATE,bv=.055)
        a.poly([(3.69,-1.26),(10.1,-1.23),(9.42,-3.17),(7.63,-3.8),(4.33,-2.83)],2.33,0x733928,bevel=.27,edge=BRONZE)
        for j in range(5):a.box(5.41+.81*j,-2.28,.34,1.99,2.47,SLATE,r=-18,bv=.076)
    along_x(m,under)
    m.box(0,3.54,4.81,1.27,4.49,SLATE,bv=.23)
    m.box(0,3.54,4.95,.28,4.57,SUNLIT)
    # The channel stays open above the rail. The two retaining jaws rotate as the latch closes.
    for s in (-1,1):
        m.box(s*1.56,6.35,.49,9.78,.6,0x526581,1.99,bv=.078)
        for j in range(4):m.box(s*1.6,4.77+j*.89,.48,.23,.23,GOLD,2.24)
        m.box(s*1.43,-.91,.73,1.89,1.73,SLATE,1.83,bv=.15)
        pin(m,1.47*s,.36,.83,4.86,BRONZE,PALE)
        m.part('jawL' if s==-1 else 'jawR',1.42*s,.1,2.8)
        m.bar((1.42*s,.1),(.62*s,1.19),.39,.51,GOLD,2.91,bv=.083)
        m.part('core')
        m.path([(s*1.22,-8.86),(s*.9,-5.68),(s*.71,-3.26)],.2,2.84,COPPER)
        # Recessed tracks on each flexible limb, layered tip and brass nock housing.
        bone(m,'prodL'if s<0 else'prodR')
        m.bar((3.11*s,9.63),(6.1*s,10.02),.3,1.98,BRASS)
        m.bar((3.41*s,8.94),(6.29*s,8.69),.4,1.4,SLATE,bv=.091)
        m.bar((6.19*s,8.69),(10.19*s,8.37),.39,1.47,BRASS,bv=.074)
        m.box(s*8.01,9.61,.71,2.26,2.01,0x2a333e,r=-18*s,bv=.099)
        pin(m,8.01*s,9.61,.69,2.27,GOLD,PALE)
        m.bar((10.18*s,8.41),(13.01*s,5.46),.24,2.1,MOON)
        m.ring(s*13.12,5.37,1.39,1.39,.36,2.46,SLATE,n=10)
        m.ring(s*13.12,5.37,1.16,1.16,.19,2.59,SUN,n=10)
        m.part('core')
    m.crest(0,10.21,2.71,2.1,4.67,m.b,BRASS)
    # Iron-spined hunting quarrel and the two fletches.
    bone(m,'shot')
    for s in (-1,1):
        m.poly([(s*.2,.36),(s*.98,.18),(s*.97,1.63),(s*.26,3.07)],.41,RED,2.61,bevel=.071,edge=GOLD)
        m.bar((s*.25,12.41),(s*.98,12.23),.29,.49,STEEL,2.57)
    m.box(0,9.16,.73,.68,.75,BRASS,2.58,bv=.11)
    m.part('core')

def bow(m):
    # Sculpted recurve halves. Nothing is attached to the string except the arrow.
    for s in (-1,1):
        tag='L' if s<0 else'R'
        bone(m,'limb'+tag)
        seam(m,[(.05,3.81*s),(2.14,6.84*s),(2.49,10.59*s),(-1.26,14.61*s),(-5.91,17.41*s)],0xb1deff,2.01,.215)
        m.bar((-.41,13.07*s),(-2.41,15.46*s),.49,2.23,0x4f619b,bv=.11)
        m.poly([(.1,10.83*s),(-1.78,12.5*s),(-3.76,16.91*s),(-1.6,15.49*s),(.8,13.39*s)],
            1.18,0x263850,bevel=.11,edge=GOLD)
        m.box(-5.86,17.66*s,2.44,1.18,2.41,0x1e2d4f,r=s*14,bv=.183)
        for j in (-1,1):m.box(-5.85+j*.08,17.69*s+j*.43*s,2.52,.23,2.49,BRASS,r=s*14)
        m.oval(-5.8,17.69*s,1.31,1.19,2.68,GOLD,n=8)
        m.inlay(-5.8,17.69*s,.84,.83,2.72,m.b)
        # Gold string guide concentric with the serving. The cable runs to the arrow rest.
        m.oval(-6.12,17.77*s,1.22,1.08,2.2,SLATE,1.93,n=8)
        m.oval(-6.12,17.77*s,1.41,1.38,.29,BRASS,2.91,n=10)
        m.oval(-6.12,17.77*s,.85,.85,.68,MOON,3.10,n=10)
        m.oval(-6.12,17.77*s,1.26,1.26,.24,SLATE,3.45,n=10)
        m.gem(-6.12,17.77*s,.72,.72,.22,m.b,3.57)
        # Recessed gold rib and a polar diamond seen from behind the string.
        m.bar((-6.88,18.05*s),(-6.32,20.18*s),.49,1.66,0x243157,bv=.061)
        m.bar((-7.08,18.05*s),(-6.48,20.19*s),.16,.41,0xeaba71,bv=.047)
        m.box(-7.09,17.72*s,.61,.97,2.09,0x354771,r=s*14,bv=.119)
        m.box(-7.39,17.71*s,.21,.56,.63,0xa9f4fe,r=s*14,e=1,bv=.052)
        for t in (0,1,2):
            x=-1.05+t*.179
            m.box(x,(3.89+t*.31)*s,.42,.23,1.97,BRASS if t!=1 else MOON,r=-31*s,bv=.045)
        m.bar((-1.02,4.35*s),(-.15,6.12*s),.69,1.09,0x374779)
        m.bar((-1.31,4.41*s),(-.42,6.17*s),.22,.44,0xfee8aa)
        m.box(-1.09,5.19*s,.49,.59,.65,0x96edff,r=-32*s,e=1,bv=.086)
        m.bar((-6.12,17.69*s),(-5.48,20.36*s),.61,.66,0x476790,1.09,bv=.09)
        seam(m,[(2.46,7.36*s),(4.03,8.18*s),(5.05,12.58*s)],GOLD,1.57,.14)
        m.gem(3.83,10.31*s,.86,2.41,1.73,0x7ccaff,r=s*16)
        m.bar((-.41,3.41*s),(1.15,5.74*s),1.41,2.34,SLATE,bv=.19)
        for j in range(2):
            m.box(.13+j*.43,4.12*s+j*.72*s,2.17,.23,2.46,SUNLIT,r=-s*32)
        m.ring(2.45,9.36*s,1.88,1.81,.22,2.33,MOON,n=10)
        m.inlay(2.45,9.36*s,1.36,2.18,2.65,m.b)
        m.inlay(2.45,9.36*s,2.19,1.32,2.65,m.b)
        m.part('core')
        m.path([(0,3.05*s),(2.4,4.11*s),(4.34,6.67*s)],.52,1.24,SLATE,bv=.098)
        m.bar((.21,3.08*s),(2.42,4.13*s),.2,1.39,BRASS)
        pin(m,2.44,4.29*s,1.,1.61,GOLD,m.b,True)
    # A rigid arrow shelf on a two-piece brass bracket, with a clear throat for the moving shaft.
    m.box(.45,1.73,1.79,.32,4.32,SLATE,1.48,bv=.087)
    m.box(.45,1.92,1.44,.14,3.6,BRASS,1.87,bv=.032)
    m.box(.51,1.62,1.11,.22,1.86,0x775134,2.62,bv=.079)
    m.box(.33,2.16,.71,.62,.18,0x9a734a,3.56,bv=.059)
    m.box(.61,2.23,.86,.61,.17,0x405372,2.75,bv=.043)
    m.bar((-.23,2.29),(1.41,3.51),.52,1.57,0x3e6289,.46,bv=.073)
    m.box(.22,1.18,1.16,.43,2.14,0xb88e55,bv=.112)
    m.box(.34,1.61,.49,.25,.28,m.b,3.61,e=1)
    for k in range(3):m.box(-.21+.53*k,1.73,.14,.22,.11,BRASS,3.65)
    m.ring(3.26,2.43,.92,.92,.21,1.21,GOLD,n=10)
    m.gem(3.26,2.43,.34,.34,.38,MILK)
    bone(m,'shot')
    m.faces['shot'].clear()
    m.box(4.53,2.13,21.3,.36,.36,0xb5c4db,3.18,bv=.085)
    m.box(-5.92,2.13,.53,.58,.57,SLATE,3.18,bv=.08)
    for k in (0,1,2):m.box(11.78+k*.54,2.13,.28,.59,.63,GOLD if k<2 else SLATE,3.18,bv=.052)
    for sign in (-1,1):
        v=2.13
        m.poly([(-5.71,v),(-5.18,v+1.01*sign),(-3.35,v+.83*sign),(-2.26,v)],.22,0x416eba,
            3.18,bevel=.055,edge=MOON)
        m.bar((-5.22,v+.84*sign),(-3.52,v+.66*sign),.16,.24,m.b,3.18,e=1)
        m.poly([(12.66,v),(12.48,v+1.19*sign),(16.98,v),(14.21,v-.12*sign)],.68,0x588cbb,
            3.18,bevel=.094,edge=MILK)
    m.gem(14.55,2.13,4.68,.74,.96,m.b,3.18)

def gate(m):
    # Centre boss, reinforced corners and a usable handle secured to the back with four plates.
    for s in (-1,1):
        for j in (-1,1):
            m.box(s*1.12,j*3.1,1.61,1.59,.48,BRASS,-1.12,r=45,bv=.14)
            m.oval(s*1.12,j*3.1,.69,.69,.44,MOON,-1.36,n=8)
        m.box(0,3.14*s,2.14,.86,2.68,SLATE,-2.28,bv=.16)
        m.box(0,3.14*s,1.74,1.05,1.66,BRASS,-3.23,bv=.163)
        m.path([(s*3.27,-7.21),(s*2.08,-8.24),(0,-10.26)],.42,.4,0x637b8a,-1.15,bv=.084)
        m.bar((s*2.87,6.43),(0,9.84),.31,.32,0xc3bb99,-1.21,bv=.063)
        m.bar((s*2.81,7.91),(0,10.56),.25,.25,BRASS,-1.21,bv=.049)
        m.oval(s*2.86,7.21,.72,.72,.33,COPPER,-1.34,n=6)
        for j in range(5):
            m.box(s*2.64,-5.66+j*2.62,.21,2.03,.22,STEEL,-1.06)
            m.oval(s*2.68,-4.36+j*2.62,.39,.39,.22,GOLD,-1.17,n=6,bv=.037)
        bone(m,'leafL'if s<0 else'leafR')
        for j in range(3):
            y=6.41-j*6.65
            m.box(s*4.29,y,.62,.71,2.48,BRASS,-.23,bv=.09)
            m.bar((s*4.71,y),(s*8.14,y+.86),.85,.54,0x493741,-1.42,bv=.12)
            m.oval(s*7.66,y+.71,.62,.62,.31,GOLD,-1.7)
            m.oval(s*5.36,y+.16,.5,.5,.26,COPPER,-1.72)
        m.path([(s*5.04,-6.61),(s*7.92,-4.49),(s*8.38,8.38)],.27,.33,COPPER,-1.47,bv=.062)
        m.box(6.6*s,1.24,1.22,12.02,.47,0x2f4d65,-1.34,bv=.12)
        for k in (-1,1):
            m.gem(6.64*s,3.94*k+1.16,.63,2.18,.26,0x8dc9df,-1.71,e=0)
        seam(m,[(s*4.96,-6.97),(s*7.74,-4.84),(s*7.99,4.02)],SUNLIT,1.81,.18)
        m.part('core')
    m.ring(0,6.04,1.48,1.48,.41,.42,SLATE,-1.18,n=8)
    m.ring(0,6.04,1.28,1.28,.16,.51,GOLD,-1.24,n=8)
    m.oval(0,6.04,2.26,2.26,.39,0x2a4160,-1.21,n=8)
    m.gem(0,6.04,.84,2.03,.42,m.b,-1.56)
    m.gem(0,6.04,1.91,.74,.39,m.b,-1.57)
    m.ring(0,1.71,3.73,3.88,.18,.42,MOON,2.17,n=12)
    for k in range(7):
        m.box(0,-2.36+k*.78,1.24,.32,1.35,0x814642,-3.31,r=-17,bv=.068)

def rampart(m):
    # Recessed heraldry faces outward when blocking. The two leaves fold with the brass ridge.
    for sign in (-1,1):
        m.part('core')
        m.poly([(1.07*sign,10.52),(2.44*sign,9.58),(2.29*sign,5.46),(.56*sign,6.93)],
            .39,0x253551,1.43,bevel=.12,edge=MOON)
        m.box(1.46*sign,7.88,.27,2.4,.15,ICE,1.66,r=sign*9)
        m.poly([(.52*sign,-7.77),(2.76*sign,-5.7),(1.6*sign,-3.04)],
            .42,0x142a43,1.5,bevel=.09,edge=GOLD)
        m.gem(1.64*sign,-5.49,.62,2.12,.39,m.b,1.77)
        bone(m,'leafL'if sign<0 else'leafR')
        for k in range(3):
            y=3.12-3.24*k
            m.box(6.72*sign,y,2.99,.16,.22,SUNLIT,1.13,r=37*sign)
            m.box(6.52*sign,y-.48,2.81,.32,.16,SLATE,1.12,r=37*sign)
            m.oval(5.35*sign,y-.76,.44,.44,.23,GOLD,1.3,n=6,bv=.05)
        m.ring(6.54*sign,6.28,1.43,2.52,.23,.49,GOLD,1.14,n=4)
        m.gem(6.54*sign,6.3,.83,2.47,.45,IRIS,1.55)
    m.part('core')
    m.ring(0,1.72,4.16,4.32,.23,.53,BRONZE,2.07,n=12)
    for k in range(12):
        x,y=spin(0,3.98,k*30)
        m.oval(x,1.72+y,.38,.38,.51,PALE,2.4,n=6,bv=.052)
    m.ring(0,1.71,1.54,1.54,.19,.39,0x355570,3.09,n=8)
    m.gem(0,1.71,1.51,1.84,.5,IRIS,3.37)

def surgeon(m):
    # A sterile ground edge, folded spine and an enamel instrument dial.
    m.box(-2.39,9.34,.42,8.16,2.52,SLATE,bv=.077)
    for k in (0,1,2):
        y=6.9+2.35*k
        for sign in (-1,1):
            m.box(-1.3+sign*.78,y,.14,2.26,2.46,0x8996a9)
        m.box(-1.31,y-1.11,2.11,.22,2.51,COPPER,bv=.049)
    m.path([(-2.48,5.63),(-3.17,6.45),(-3.17,11.86),(-2.46,12.77)],.31,.91,MOON,bv=.067)
    m.poly([(.24,4.76),(2.31,5.01),(2.95,6.52),(.11,6.26)],1.86,SLATE,bevel=.13,edge=MOON)
    pin(m,1.52,5.46,.78,2.07,COPPER,PALE)
    seam(m,[(2.44,4.09),(4.13,5.92),(4.37,13.54),(3.36,14.84)],0xceecf7,1.59,.18)
    seam(m,[(1.31,6.55),(1.36,10.94),(2.58,12.54),(2.32,14.41)],STEEL,1.59,.17)
    m.oval(2.84,13.36,1.21,1.26,1.77,NIGHT,n=10,bv=.084)
    m.ring(2.84,13.36,.63,.64,.18,1.81,MOON,n=10)
    for k in range(4):m.box(4.47,7.19+.84*k,.49,.136,1.62,0x75a0b7,r=-27)
    loop(m,.12,3.55,1.79,3.14,GOLD)
    m.ring(.12,3.55,1.22,1.22,.13,3.18,RED,n=12)
    m.part('vitals',.12,3.55)
    for k in range(4):
        x,y=spin(0,1.39,k*90)
        m.box(.12+x,3.55+y,.44,.28,3.27,m.b,r=k*90,e=1)
    m.part('core')
    pin(m,2.66,3.57,.82,2.79,STEEL,PALE)
    pin(m,-2.61,2.96,.79,2.79,STEEL,PALE)
    m.box(-1.37,14.54,1.94,.72,1.68,SLATE,bv=.13)
    for k in range(3):m.box(-2.01+k*.64,14.49,.21,.56,1.81,MOON)
    m.ring(0,-4,1.49,1.51,.17,1.74,STEEL,n=8)
    bone(m,'awPulse')
    seam(m,[(.12,10.48),(.82,10.68),(1.02,11.34),(1.31,10.62),(1.72,10.88)],m.b,1.82,.145,1)

def quiet(m):
    # A whole basket guard instead of a line running down the side of a blade.
    for sign in (-1,1):
        m.poly([(1.32,3.31),(3.3,4.27),(4.42,3.07),(4.03,1.14),(3.01,.71),(2.84,1.92)],
            .39,0x50456c,sign*.91,bevel=.097,edge=MOON)
        m.path([(3.51,2.14),(3.75,.11),(2.91,-2.37),(1.27,-3.84)],.36,.53,0x756485,sign*.73,bv=.083)
        m.bar((2.26,-2.86),(2.26,-2.86+.48),.43,1.86,MOON,bv=.093)
    seam(m,[(2.08,3.36),(3.24,2.94),(3.68,1.16)],0xb9a9e3,2.4,.15)
    for s in (-1,1):
        m.poly([(s*3.1,3.8+s*.6),(s*3.12,5.77+s*.56),(s*3.44,7.22+s*.48),
            (s*4.11,5.98+s*.61),(s*4.23,4.68+s*.63)],1.96,0x302b51,bevel=.13,edge=MOON)
        pin(m,3.59*s,4.64+s*.57,.76,2.28,STEEL,m.a,True)
        m.gem(3.43*s,6.99+s*.61,.54,1.86,2.04,m.b,r=s*12)
    m.oval(0,3.46,4.14,4.12,2.17,DUSK,n=10)
    loop(m,0,3.46,2.47,2.37,MOON)
    m.ring(0,3.46,1.43,1.43,.18,2.58,GOLD,n=10)
    seam(m,[(.96,11.42),(.76,14.1),(2.31,20.23),(5.09,25.39)],0xccb8e4,1.55,.14)
    for k in range(4):
        x=-.22+.25*k;y=12.4+1.47*k
        m.inlay(x,y,.37,.79,1.78,m.b)
    m.part('core')
    m.ferrule(-3.34,.96,GOLD,.19)
    bone(m,'chime')
    m.turn([(-.18,.74,BRASS),(.05,.81,SUN),(.46,.51,GOLD),(1.3,.24,BRONZE),
            (1.42,.09,SUN)],8,-3.44)
    m.oval(-3.44,-.64,.52,.59,.56,MOON,n=6)

def venom(m):
    # Overlapping enamel scales trace the guard. The two vial windows remain independent.
    for s in (-1,1):
        for j,(x,y,turn) in enumerate([(4.55,4.49,16),(4.47,5.16,12),(4.37,5.83,6),(3.92,6.37,35)]):
            m.box(s*x,y,.83,.49,1.95,0x347066,r=s*turn,bv=.067)
            m.box(s*x,y+.18,.79,.13,2.04,0xa9d797,r=s*turn)
        m.poly([(1.69*s,7.4),(2.47*s,7.68),(1.8*s,6.16)],1.11,IVORY,bevel=.091)
        m.poly([(2.56*s,8.39),(2.84*s,9.39),(3.76*s,10.03),(3.27*s,8.18)],
            1.16,0x438f7a,bevel=.08,edge=SUNLIT)
        pin(m,2.16*s,8.44,.63,2.22,0x122840,0xff783d,True)
        m.bar((1.91*s,9.02),(1.28*s,9.74),.17,.29,BLOOD)
        m.bar((1.28*s,9.74),(1.3*s,10.36),.13,.19,RED)
        bone(m,'glass'+str(1 if s==1 else 2))
        m.ring(2.73*s,3.47,1.11,1.48,.21,2.32,GOLD,n=8)
        m.box(2.73*s,5.06,1.14,.47,1.89,BRASS,bv=.076)
        m.gem(s*3.03,3.78,.31,.89,2.97,IVORY,r=s*-14)
        m.part('core')
    m.ring(0,3.31,1.81,2.01,.24,2.29,0x364b48,n=4)
    m.crest(0,3.44,1.19,1.51,3.72,SUN,BRONZE)
    m.turn([(-5.4,.13,GOLD),(-4.83,.68,FIR),(-4.72,.87,BRASS),(-4.39,.76,GOLD),(-3.84,.85,FIR)],10)
    m.bar((3.93,1.51),(3.11,-1.7),.67,.9,FIR,bv=.09)
    for j in range(3):m.box(3.89-.24*j,.84-.87*j,.74,.19,.96,SUN,r=-15)
    bone(m,'awHelix')
    for s in (-1,1):
        for j in range(5):m.gem(.83*s*math.cos(j*2.08),10.53+j*1.72,.42,.69,.58,PALE,s*1.44)

def twins(m):
    day=m.id==22;d=-1 if day else 1
    trim=SUN if day else 0xc3d1fa
    base=BRONZE if day else 0x383268
    c=0xffc15d if day else 0xb9a6ff
    pale=PALE if day else 0xe7f7ff
    rim=GOLD if day else 0x6a739c
    # Concentric astrolabe bezels mirror one another. The rotating eclipse is visible from both faces.
    m.ring(0,3.41,2.47,2.47,.36,2.67,trim,n=16)
    m.ring(0,3.41,2.76,2.76,.24,2.45,base,n=16)
    for j in range(12):
        x,y=spin(0,2.59,30*j)
        m.box(x,3.41+y,.169,.48 if j%3==0 else .27,2.86,pale if j%3==0 else rim,r=30*j)
    m.poly([(2.42*d,2.42),(3.41*d,1.78),(4.77*d,3.32),(5.62*d,7.03),(4.71*d,5.36),(3.93*d,4.31)],
        2.63,base,bevel=.155,edge=trim)
    m.poly([(-2.23*d,2.08),(-4.66*d,2.25),(-5.62*d,6.22),(-4.61*d,5.51),(-2.72*d,3.71)],
        2.28,base,bevel=.114,edge=trim)
    for s in (-1,1):
        pin(m,s*3.64*d,3.94,.97,2.76,rim,c,True)
        if day:
            m.blade([(4.29,3.11*s,.51,.51),(6.13,3.95*s,.55,.49),(8.12,(4.28 if s>0 else 4.77)*s,.02,.02)],rim,trim,pale)
        else:
            m.ring(s*3.72,4.18,.9,1.08,.22,2.77,rim,n=9,rot=-49+s*90,stop=6)
    if day:
        bone(m,'eclipse')
        for s in (-1,1):m.gem(.13*s,3.39,.82,1.46,.22,MILK,1.99*s)
    else:
        bone(m,'eclipse')
        for sign in (-1,1):
            m.gem(.82,4.47,.31,.44,.31,PALE,sign*1.51)
            m.gem(1.33,2.99,.23,.53,.27,PALE,sign*1.51)
    m.part('core')
    # Fine inlaid constellations follow the convex spine.
    seam(m,[(1.76*d,6.44),(1.76*d,11.64),(.08*d,15.77),(-3.26*d,19.1)],trim,1.58,.13)
    for k,(x,y) in enumerate([(1.62,8.02),(1.57,10.16),(.93,12.86),(-.28,15.41),(-2.52,17.87)]):
        m.inlay(x*d,y,.5 if k%2 else .33,.84 if k%2 else .51,1.7,pale)
    m.ring(0,-4.04,1.21,1.71,.19,1.44,trim,n=6,rot=30)
    m.ferrule(-2.84,.94,rim,.14)
    m.part('awSolstice',0,3.41)
    for j in range(3):
        x,y=spin(0,3.23,j*120+15*d)
        m.gem(x,3.41+y,.86,1.29,.87,c,r=j*120+15*d)

def shadow(m):
    # Two opposed raven wings protect the reflective glass.
    for s in (-1,1):
        for k in range(3):
            x=s*(2.03+.63*k);y=1.84+.54*k
            m.poly([(x-s*.47,y+.19),(x+s*.47,y-.21),(x+s*(1.12-.13*k),y+2.48),
              (x-s*.39,y+1.31)],2.03,0x312c4b if k==1 else 0x545172,bevel=.095,edge=ICE)
            m.gem(x+s*.36,y+.98,.43,1.61,2.41,m.b if k==1 else m.a,r=-s*24)
        m.box(s*3.1,2.28,.75,.19,2.36,MOON,r=33*s)
        m.gem(s*2.17,5.24,.74,3.03,.82,0x8a84be,r=-s*11)
        m.poly([(s*.8,4.11),(s*1.64,4.53),(s*2.03,6.18),(s*.71,5.17)],1.27,DUSK,bevel=.136,edge=MOON)
    m.ring(0,2.96,2.08,1.59,.21,2.41,MOON,n=10)
    m.ring(0,2.96,2.34,1.89,.16,2.3,0x634f8b,n=10)
    bone(m,'pupil')
    for d in (-1,1):m.gem(.24,3.38,.29,.41,.13,MILK,1.51*d)
    m.part('core')
    m.ring(0,-4.08,1.01,1.02,.16,.87,DUSK,n=9)
    m.box(0,-5.51,.74,.64,1.12,0x643979,bv=.13)
    m.gem(0,-6.69,.75,2.09,.84,m.a)
    seam(m,[(-1.49,4.77),(-2.21,6.48),(-.73,9.45),(.16,12.74)],0x8dbfd5,1.27,.14)
    m.part('awMirror',-.46,9.71)
    for x,y in [(-2.41,9.72),(2.12,12.21),(.94,15.64)]:
        m.gem(x,y,.72,2.1,.52,0xc0ebe2,r=-29)

def chimes(m):
    # Stepped strikers; the square end faces carry an inlaid twelve-point dial.
    def dial(a):
        a.oval(12.12,0,5.12,5.12,14.01,0xa36837,n=12,bv=.161)
        a.ring(12.12,0,2.4,2.4,.28,14.19,SUN,n=12)
        a.oval(12.12,0,3.98,3.98,14.07,0x214052,n=12,bv=.11)
        for k in range(12):
            x,y=spin(0,1.64,k*30)
            a.box(12.12+x,y,.18,.81 if k%3==0 else .44,14.14,m.b if k%3==0 else GOLD,r=k*30)
        a.ring(12.12,0,1.1,1.1,.19,14.24,GOLD,n=12)
        a.oval(12.12,0,1.71,1.71,14.27,SUNLIT,n=10,bv=.14)
        a.inlay(12.12,0,1.12,1.12,14.28,PALE,n=6)
    along_x(m,dial)
    for s in (-1,1):
        m.box(5.41*s,12.12,.33,7.61,6.17,0xab6539,bv=.076)
        for k in (-1,1):
            y=12.12+k*2.71
            m.box(3.84*s,y,1.93,1.29,5.57,0x664334,r=-s*k*13,bv=.145)
            pin(m,3.74*s,y,.72,5.69,GOLD,IVORY)
            m.box(5.01*s,12.04+k*3.47,1.09,.34,5.81,BRONZE,bv=.07)
        m.ring(s*2.44,6.52,.62,.62,.27,.87,BRONZE,n=8)
        m.bar((2.3*s,7.46),(3.36*s,9.54),.55,3.23,BRONZE,bv=.073)
        m.box(4.88*s,12.12,.36,3.92,5.72,0x412b38,bv=.08)
        for k in range(3):m.box(4.88*s,11.02+k*1.14,.47,.44,5.79,LAVA if k==1 else GOLD,r=45)
    m.turn([(4.7,.83,BRASS),(5.27,1.31,SLATE),(5.78,.91,GOLD),(6.1,1.,SLATE)],10)
    m.ring(0,12.12,2.91,2.91,.25,5.37,0x133142,n=16)
    m.ring(0,12.12,1.95,1.95,.19,5.73,BRONZE,n=16)
    m.gem(0,12.1,1.25,1.26,7.52,IVORY,n=8)
    bone(m,'cog')
    for k in range(8):
        x,y=spin(0,2.32,k*45+22.5)
        m.box(x,y+12.1,.31,.54,5.76,BRONZE,r=k*45+22.5)
    bone(m,'tongue')
    m.turn([(6.05,.46,FIR),(6.39,.7,BRONZE),(7.22,.42,GOLD),(7.9,.26,BRONZE)],8)
    m.part('awCarillon',0,16.2)
    m.ring(0,16.19,1.29,1.29,.19,1.31,MOON,n=8)
    for j in (0,1,2):
        x,y=spin(1.13,0,120*j)
        m.gem(x,16.19+y,.54,1.31,1.53,SUN,r=120*j-90)

def winter(m):
    # Openwork battlements, two parallel engraved flutes, three moving rune seals.
    both(m,[(1.31,5.05),(1.05,9.41),(1.13,17.4),(.93,22.03),(.41,25.61)],0xa5d7fc,1.63,.19)
    both(m,[(1.13,5.29),(.83,9.45),(.84,18.47),(.66,22.53)],0x1d3255,1.71,.14)
    both(m,[(.61,2.44),(3.85,3.02),(5.49,4.76),(5.61,6.11)],0x95bfea,2.41,.2)
    for s in (-1,1):
        m.poly([(1.33*s,4.08),(3.69*s,5.12),(2.93*s,7.46),(2.28*s,6.42)],
            1.94,SLATE,bevel=.13,edge=MOON)
        pin(m,s*4.29,4.13,1.24,2.64,SLATE,m.b,True)
        m.bar((s*2.39,3.26),(s*3.51,3.51),.31,2.52,BRASS,bv=.05)
        for j in range(2):
            m.box(s*(2.76+j*.61),4.21,.13,1.66,2.43,GOLD,r=s*11)
        m.gem(s*5.49,6.92,1.03,2.32,2.41,m.b,r=11*s)
    m.ring(0,3.61,2.58,3.02,.27,2.87,SLATE,n=4)
    m.crest(0,3.61,1.54,2.33,4.14,IRIS,MOON)
    m.ring(0,-5.27,1.48,1.94,.18,1.76,SLATE,n=6,rot=30)
    for j in range(3):
        bone(m,'rune'+str(j+1))
        r=3.64-j*.26
        for k in range(4):
            x,y=spin(0,r,k*90+45)
            m.box(x,8.09+5.25*j+y,.97,.18,.62,BRASS if j!=1 else SLATE,r=k*90+45)
            m.box(x,8.09+5.25*j+y,.18,.69,.66,m.b,r=k*90+45,e=2)
        m.ring(0,8.09+5.25*j,r+.34,r+.34,.084,.34,GOLD if j==1 else MOON,n=16,rot=11)

def furnace(m):
    # Vent slats, anchored striking face, crystal collets with four locking jaws per socket.
    def striker(a):
        a.box(12.42,0,6.88,5.49,17.96,STEEL,bv=.27,edge=MOON)
        # Limit the relief to the flat end of the hammer. The claw on the other end stays clear.
        for sign in (-1,1):
            a.bar((10.1,2.23*sign),(12.47,1.31*sign),.42,18.08,0x313340,bv=.082)
            a.bar((12.47,1.31*sign),(14.78,2.23*sign),.42,18.08,0x313340,bv=.082)
        a.ring(12.41,0,2.36,2.26,.31,18.13,BRASS,n=4)
        a.ring(12.41,0,1.84,1.84,.16,18.18,PALE,n=4)
        a.crest(12.41,0,1.31,1.31,18.26,LAVA)
    sides=Mesh(-1,m.a,m.b)
    along_x(sides,striker)
    for c,e,pts in sides.faces['core']:
        if max(p[0]for p in pts)>8.45:
            m.face(c,[(max(8.43,x),y,z)for x,y,z in pts],e)
    for s in (-1,1):
        x=s*2.23
        for k in range(4):
            a=k*90+45;u,v=spin(0,2.06,a)
            m.box(x+u,12.41+v,.71,.99,6.38,SLATE,r=a,bv=.097,edge=BRASS)
            m.box(x+u,12.41+v,.46,.39,6.51,MOON,r=a)
        m.ring(x,12.41,1.61,1.61,.14,6.38,COPPER,n=8)
        m.box(0,12.41+3.31*s,9.59,.41,6.55,0x4a3642)
        for j in range(4):
            pin(m,-4.26+j*2.9,12.41+3.31*s,.51,6.79,COPPER,PALE)
        pin(m,6.07,12.41+s*2.63,1.03,6.79,SLATE,SUNLIT)
        m.bar((.71*s,5.98),(3.49*s,8.99),.47,2.51,0x80362a,bv=.089)
        m.bar((1.41*s,7.71),(3.26*s,8.98),.31,2.67,GOLD)
    m.poly([(-10.31,10.64),(-8.04,13.71),(-6.19,14.35),(-6.11,12.85),(-8.32,12.48)],
        3.42,0x313240,bevel=.109,edge=MOON)
    seam(m,[(-9.28,11.54),(-7.73,13.15),(-6.66,13.44)],LAVA,3.46,.21,1)
    pin(m,-6.59,12.91,.84,3.67,BRASS,GOLD)
    m.part('vents',0,12.41)
    for s in (-1,1):
        for j in range(4):
            m.box(-2.51+1.68*j,12.41+3.32*s,.89,.24,6.63,LAVA,r=12*s,e=1)
    m.part('core')
    m.ferrule(5.97,1.41,SLATE,.39)
    m.ferrule(5.63,1.18,SUN,.23)
    bone(m,'awAnvil')
    for s in (-1,1):
        m.path([(2.83*s,16.21),(1.58*s,17.32),(1.98*s,18.92)],.48,1.03,BRASS,bv=.08)
        m.gem(1.71*s,18.46,.69,2.59,1.32,LAVA,r=-s*17)

def throne(m):
    # A jointed coronet set into the thick centre blade and shattered blue edge.
    m.turn([(6.71,.78,SLATE),(8.44,1.1,STEEL),(9.82,1.,0x214689),(11.51,1.22,MOON),
            (12.52,1.94,0x1d4265),(13.14,2.18,ICE)],10)
    for y,r in [(8.4,1.21),(9.44,1.16),(10.88,1.32)]:
        m.ferrule(y,r,MOON,.28)
        m.ferrule(y+.29,r*.86,GOLD,.14)
    seam(m,[(-6.57,14.67),(-5.4,17.24),(-5.92,19.41),(-5.69,23.54)],0x183e6a,2.23,.29)
    seam(m,[(-5.31,14.57),(-6.22,18.14),(-5.11,22.33)],MILK,2.38,.19,1)
    seam(m,[(-8.16,16.46),(-7.26,17.87),(-7.88,20.09)],STEEL,2.07,.26)
    seam(m,[(2.04,18.42),(3.78,19.11),(5.52,20.24),(4.97,16.54)],0x174270,2.4,.38)
    seam(m,[(.79,22.43),(.91,24.76),(.16,30.77)],MILK,2.04,.21)
    for s in (-1,1):
        m.poly([(1.26*s,14.92),(2.52*s,14.41),(3.14*s,16.12),(2.71*s,18.02),(1.32*s,16.41)],
            2.67,0x19375f,bevel=.177,edge=MOON)
        pin(m,s*2.51,15.77,.89,2.92,ICE,IRIS,True)
        m.blade([(11.03,1.15*s,.53,.49),(13.83,1.74*s,.86,.63),(15.11,2.69*s,.024,.021)],SLATE,0x86b9df,IRIS)
        for k in range(2):m.box(s*(.71+.63*k),13.22+k*.58,.22,1.36,3.96,MOON,r=-28*s)
    m.ring(0,17.91,2.93,2.92,.33,3.19,0x223460,n=12)
    m.ring(0,17.91,3.09,3.08,.14,3.21,MOON,n=12)
    m.crest(0,17.91,1.84,3.82,4.21,IRIS,MOON)
    bone(m,'frost')
    for j in range(6):
        x,y=spin(0,2.84,60*j+30)
        m.gem(x,y+17.91,.81,1.58,3.49,m.b,r=60*j+30)
    bone(m,'awCrown')
    for j in range(6):
        x,y=spin(0,4.06,60*j+30)
        m.gem(x,y+17.91,.47,1.34,2.42,MOON,r=60*j+30)

def voices(m):
    m.turn([(5.12,.84,OAK),(6.51,.91,LEATHER),(7.16,1.22,FIR),(7.72,1.27,BRASS),
        (9.1,1.37,LEATHER),(10.38,.95,FIR),(11.91,1.48,BONE)],10)
    for y,r in [(6.33,1.11),(7.49,1.36),(9.63,1.31),(10.28,1.15)]:
        m.ferrule(y,r,SAND,.33)
    for s in (-1,1):
        m.bar((s*.36,9.81),(3.39*s,13.07),.51,1.84,0x437366,bv=.083)
        pin(m,s*3.48,13.45,.81,2.14,BRASS,TURQ,True)
        m.ring(s*6.92,19.92,.74,.72,.24,.89,BRASS,n=8)
        m.gem(s*7.02,18.3,.77,2.16,.71,SUNLIT,r=5*s)
        m.bar((s*5.58,20.44),(s*4.99,22.07),.34,2.02,SAND,bv=.07)
        m.gem(s*5.02,23.22,.62,1.29,1.99,IRIS)
        for k in range(3):m.box(s*(4.83+.18*k),14.66+k*.65,1.41,.29,1.93,LEATHER,r=-s*17)
        m.poly([(s*1.14,10.38),(s*2.39,11.31),(s*2.51,13.76),(s*.91,12.67)],
            1.53,FIR,bevel=.142,edge=BRASS)
        m.gem(s*1.97,12.17,.54,1.32,1.98,m.b,r=-12*s)
    for j in range(12):
        x,y=spin(0,5.16,j*30)
        m.box(x,y+17.46,.57,.99,1.64,BONE,r=j*30,bv=.09)
        m.box(x,y+17.46,.18,.67,1.67,BRASS,r=j*30)
    bone(m,'spirit')
    m.ring(0,17.63,1.66,1.65,.26,1.82,GOLD,n=10)
    for k in range(3):
        x,y=spin(0,3.54,k*120+60)
        m.gem(x,17.63+y,.92,1.56,1.34,m.b,r=k*120+60)
    # Blade roots, overlapping knuckle plates and three individual talons.
    bone(m,'wolf')
    for s in (-1,1):
        m.box(s*2.61,-.47,.74,3.78,4.82,0x294556,bv=.17)
        for j in range(3):
            m.box(2.44*s,-1.92+1.23*j,1.51,.71,4.98,0x55848d,r=-s*24,bv=.14)
            m.box(2.44*s,-1.84+1.23*j,1.58,.15,5.04,BONE,r=-s*24)
        m.gem(s*2.24,2.38,.97,2.61,5.38,0xc0ebe5,r=s*14,e=0)
        m.gem(s*1.14,3.89,.36,.78,5.65,TURQ,r=s*18)
        m.poly([(s*2.41,5.11),(s*3.46,6.18),(s*3.92,9.41),(s*2.68,7.61)],
            1.09,0x426575,bevel=.114,edge=MOON)
    pin(m,0,.12,1.75,4.89,BRASS,m.b,True)
    bone(m,'raven')
    for s in (-1,1):
        for k in range(4):
            q=s*(5.68+.72*k);y=17.36+1.36*k
            m.gem(q,y,1.33,4.51,1.79,0x49506c,r=-s*(60-7*k),e=0)
            m.gem(q+s*1.81,y+.71,.72,2.87,1.91,m.b if k%2 else m.a,r=-s*(60-7*k))
        m.box(1.48*s,19.38,2.23,.43,3.14,MOON,r=s*19,bv=.089)
    m.crest(0,19.69,1.12,1.67,3.16,0xbcfbd9,BRASS)
    m.inlay(0,16.98,.93,2.73,3.39,BRONZE,e=0)
    bone(m,'bear')
    for s in (-1,1):
        m.bar((2.21*s,8.48),(4.03*s,14.61),.38,5.93,0x472934)
        m.bar((4.03*s,14.52),(3.72*s,19.73),.52,5.91,0x4c2631)
        for j in range(3):
            pin(m,(3.61+j*.19)*s,11.31+j*1.81,.69,6.23,BRONZE,GOLD)
        m.poly([(2.17*s,11.94),(2.02*s,13.19),(2.76*s,16.78),(3.48*s,15.46)],
            6.36,BRONZE,bevel=.149,edge=BONE)
        m.gem(s*1.31,13.02,.68,2.04,6.83,BONE,r=s*-14,e=0)
        m.gem(s*1.19,14.91,.56,.64,6.8,IRIS)
    m.poly([(-2.51,17.51),(0,19.9),(2.51,17.51),(0,16.06)],6.24,0x33404c,bevel=.23,edge=BRASS)
    m.crest(0,17.95,1.91,2.52,6.54,m.b,BRASS)

def solar(m):
    # A fluted cup levitates above the palm. Its three struts never touch the glowing sphere.
    m.turn([(.16,.18,0x342134),(.41,.89,GOLD),(.69,1.32,0x7d3430),(1.24,1.54,SLATE),
       (1.51,1.97,SUNLIT),(1.94,1.51,BRONZE)],10)
    for s in (-1,1):
        seam(m,[(s*.72,1.23),(s*3.75,2.14),(s*6.24,5.11),(s*6.87,7.66)],GOLD,2.31,.21)
        m.poly([(s*3.42,2.16),(s*5.92,2.56),(s*7.18,4.24),(s*7.52,6.44),(s*5.39,4.21)],
            1.99,0x442438,bevel=.161,edge=BRASS)
        pin(m,4.26*s,3.01,.92,2.45,BRONZE,SUNLIT,True)
        m.gem(s*6.34,6.04,.98,2.91,2.49,LAVA,r=-12*s)
        m.gem(s*6.61,8.72,.59,1.52,1.46,PALE,r=11*s)
    m.crest(0,2.38,1.23,1.68,4.16,SUNLIT,GOLD)
    m.ring(0,2.38,2.21,2.42,.23,2.83,0x862d32,n=4)
    for side in (-1,1):
        for j in range(2):
            z=(2.84+j*.76)*side
            m.path([(-3.34+1.56*j,3.71),(-1.68+j*.66,1.87),(0,1.05),(1.68-j*.66,1.87),(3.34-1.56*j,3.71)],
                .23,.42,GOLD,z)
            m.bar((0,1.04),(0,2.02),.58,abs(z)*2.09,BRONZE,bv=.08)
            for s in (-1,1):m.gem(s*(3.46-j*1.52),4.21,.64,1.94,.72,LAVA,z,r=-s*9)
    # Pronounced sunspots and molten equatorial seams rotate with the emissive body.
    bone(m,'solar')
    for j in range(9):
        lng=j*tau/9
        lat=.57*sin(j*2.52)
        def sphere(d,h):
            dist=4.225+h
            a=lng+.115*cos(d*tau/6);b=lat+.149*sin(d*tau/6)
            return (dist*cos(a)*cos(b),10.06+dist*sin(b),dist*sin(a)*cos(b))
        center=(4.265*cos(lng)*cos(lat),10.06+4.265*sin(lat),4.265*sin(lng)*cos(lat))
        for k in range(6):
            m.face(0xffea7a if j%3 else 0xffac41,[center,sphere(k+1,0),sphere(k,0)],1)
    for s in (0,1):
        bone(m,'orbit'+str(s))
        r=5.46+s*.84
        for j in range(12):
            x,y=spin(r,0,22.5*j+32*s+8)
            m.box(x,y+10.06,.75,.19,.91,PALE if j%3 else LAVA,r=j*22.5+32*s+8,e=1)
    m.part('awAurora',0,10.06)
    for k in range(7):
        x,y=spin(0,7.36,360*k/7)
        m.gem(x,10.06+y,.46,1.57,.82,SUNLIT,r=k*360/7-27)

def archon(m):
    # Layered golden quills. Each flight feather has its own groove and ivory barb.
    for s in (-1,1):
        bone(m,'wingL'if s<0 else'wingR')
        for j in range(4):
            x=(2.91+j*1.18)*s;y=5.61-.38*j
            tip=x+s*(3.46+.33*j);height=8.77-1.11*j
            m.poly([(x-s*.06,y+.33),(x+s*.43,y+.51),(tip,y+height-.14),
                (x+s*1.11,y+height*.48)],1.95,0xffdb94,-.16*j,bevel=.074,edge=IVORY)
            for sign in (-1,1):
                m.bar((x+s*.15,y+.38),(tip-s*.34,y+height-.61),.143,.21,BRASS,sign*.99-.16*j)
                for k in range(2):
                    a=.21+.13*k
                    dx=(tip-x)*a
                    m.bar((x+dx,y+height*a),(x+dx+s*.81,y+height*a+.53),.14,.16,PALE,sign*1.02-.16*j)
            pin(m,x+.27*s,y+.49,.7,2.51,BRASS,PALE)
        m.part('core')
        m.bar((1.74*s,3.77),(5.12*s,2.94),.48,2.33,BRONZE,bv=.09)
        m.gem(5.47*s,3.11,1.81,1.72,2.82,IRIS)
        m.poly([(1.63*s,9.43),(2.73*s,10.53),(3.22*s,15.39),(1.85*s,13.74)],
            1.63,0x784132,bevel=.173,edge=GOLD)
        seam(m,[(1.36*s,8.19),(1.54*s,12.77),(.03*s,18.76)],SUN,2.47,.17,1)
    m.ring(0,6.15,3.53,3.57,.28,2.94,PALE,n=12)
    m.crest(0,6.15,2.63,4.46,5.89,0xa9edf9,GOLD)
    m.crest(0,6.15,1.72,2.79,7.21,PALE,BRONZE)
    m.ferrule(-4.84,1.13,BRASS,.18)
    m.ring(0,-6.59,1.84,2.41,.26,2.61,SLATE,n=6,rot=30)
    for k in range(3):
        y=15.67+3.46*k
        bone(m,'extend'+str(k+1))
        m.ring(0,y+1.32,1.87,1.81,.23,2.25,BRASS,n=4)
        for s in (-1,1):
            m.gem(1.61*s,y+1.39,.83,1.91,2.44,SUN,e=1)
    bone(m,'awDawn')
    for k in range(8):
        x,y=spin(0,3.61,k*45+22.5)
        m.box(x,6.15+y,.29,.88,3.11,SUN,r=k*45+22.5,e=1)

def cut_ruby(m):
    m.ring(0,0,5.59,6.79,.39,4.91,0x903548,n=6)
    for side in (-1,1):
        for k in range(6):
            a=spin(4.99,0,60*k);b=spin(2.46,0,60*k+13)
            m.bar(a,b,.12,.19,0xff9776,side*3.51,e=1)
