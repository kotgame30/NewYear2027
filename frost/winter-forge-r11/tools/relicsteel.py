"""The forge bench. Each function draws one distinct silhouette and rig."""
from metal import *

def stitch(m):
    # A silver surgical cleaver suspended on the brass spine of a blood gauge.
    m.grip(-3.2,3.2,1.52,LEATHER,0x964353,MOON)
    m.crest(0,-4,1.95,2,1.65,m.a,MOON)
    m.poly([(-2.2,3.3),(1.8,3.5),(3.8,5.3),(4.3,12.9),(3.2,15.2),(-2.1,13.7)],1.46,0x67829a,bevel=.23,edge=MOON)
    m.poly([(1.36,3.8),(3.56,6.1),(3.7,12.6),(3.13,14.55),(1.4,14.14)],1.53,MOON)
    m.poly([(1.56,3.68),(2.49,3.77),(4.56,5.65),(4.81,13.94),(3.09,15.43),(3.36,13.86),(3.32,6.5)],1.57,MILK)
    for j in range(3):
        m.box(2.35,7.2+j*1.52,1.1,.19,1.59,STEEL,r=-32)
        m.stud(.65,7.4+j*1.52,.38,1.67,SUN)
    m.box(-1.32,8.7,2.38,11.86,1.95,NIGHT,bv=.26)
    m.box(-1.33,9.3,1.49,7.95,2.09,0x733248,bv=.26)
    for j in range(3):
        m.part('charge'+str(j+1),-1.3,6.93+2.35*j)
        m.box(-1.3,6.93+2.35*j,1.28,2.12,2.25,m.a,bv=.17,e=2)
        m.box(-1.58,7.3+2.35*j,.22,.85,2.29,0xff94a0,e=1)
    m.part('core')
    for y in (5.36,13.1,13.93):m.box(-1.35,y,2.53,.56,2.45,GOLD,bv=.105)
    for i in range(6):m.box(-.38,6.44+i*1.08,.61 if i%2 else .86,.12,2.33,PALE)
    m.box(0,3.23,6.48,1.19,2.67,MOON,r=6,bv=.21)
    m.oval(.12,3.55,3.5,3.4,2.95,WINE,n=8)
    m.box(.12,3.55,1.69,.55,3.03,m.b,e=1)
    m.box(.12,3.55,.56,1.77,3.08,m.b,e=1)
    m.ring(-2.65,2.39,1,1,.29,.72,GOLD,n=8)
    m.ribbon(-2.75,1.57,1,RED,4)
    m.part('drop',-1.28,14.2)
    m.gem(-1.28,15.01,1.2,2.19,1.26,m.a)
    m.part('awPulse',0,4)
    for s in (-1,1):m.gem(.5,11.9,1.28,2.32,1,m.b,1.15*s)

def hush(m):
    # An asymmetrical boarding sabre with a tuning-fork guard and a caged chime.
    m.grip(-3.55,3.25,1.54,INK,0x765280,MOON)
    m.blade([(2.95,0,1.3,.74),(7,-.31,1.69,.93,-.75),(14.6,.1,1.73,.8,-.4),(19.8,1.5,1.94,.76,1),
        (23.6,3.4,1.42,.51,3.4),(27,6.36,.018,.02)],0x664c85,0xab9aca,0xe9ebff)
    m.path([(-.6,5),(-.74,9),(-.44,14.2),(.95,19),(3.1,23.2)],.19,1.91,m.b,e=1)
    for j in range(3):m.box(.33,7.3+1.79*j,1.38,.33,1.81,NIGHT,r=32)
    m.path([(-4.9,6.3),(-3.37,3),(.32,2.99),(3.7,4.53),(4.39,7.7)],1.04,2.14,SLATE,bv=.13)
    for s in (-1,1):
        m.gem(s*4.75,7.13+s*.59,1.46,3.9,1.8,m.a,r=12*s)
        m.bar((s*3.39,3.76+s*.61),(s*4.67,6.91+s*.61),.3,2.2,MOON)
    m.path([(3.95,4.1),(4.49,.18),(3.62,-2.14),(1,-3.84),(0,-3.84)],.62,1.07,MOON,bv=.11)
    m.crest(0,-4,1.75,2.28,1.72,m.a,MOON)
    m.ring(0,3.46,1.56,1.62,.48,2.44,MOON,n=8)
    m.part('whispers',0,3.46)
    for k in range(7):
        x,y=spin(0,2.09,360*k/7)
        m.box(x,y+3.46,.32,.71,2.82,m.a,r=360*k/7,e=2,bv=.061)
        m.box(x+.24,y+3.61,.39,.2,2.83,m.b,r=360*k/7+37,e=2)
    m.part('mute',0,3.46);m.ring(0,3.46,1.13,1.13,.24,2.63,m.a,n=4,e=1)
    m.inlay(0,3.46,1.15,1.72,2.63,m.b)
    m.part('chime',-3.51,3.17)
    m.bar((-3.44,2.84),(-3.44,1),.2,.3,GOLD)
    m.gem(-3.44,.32,.88,2.63,.88,m.b)
    m.part('awHalo',0,3.46)
    for k in range(4):
        x,y=spin(2.54,0,90*k);m.gem(x,3.46+y,.56,1.58,.63,m.b,r=k*90)

def serpent(m):
    # Fine emerald edge, two opposed snakes, faceted alchemical ampoules.
    m.grip(-3.9,3.38,1.31,0x234042,0x4b8e79)
    m.gem(0,-4.58,1.62,2.91,1.62,m.a,n=6)
    m.blade([(3.28,0,1.64,.88),(7,0,1.17,.77),(17,0,.79,.51),(26.87,0,.008,.01)],0x35776d,0x86c798,0xe2ffda)
    m.gem(0,13,.44,18.6,1.8,m.b)
    m.path([(2.54,3.55),(4.1,1.4),(3.19,-1.62),(.4,-3.97)],.44,.66,GOLD,bv=.084)
    for s in (-1,1):
        pts=[(0,3.61),(2.51*s,2.6),(4.46*s,4.02),(4.14*s,6.12),(2.57*s,7.61)]
        m.path(pts,1,1.62,0x3c7c68,bv=.16)
        m.path(pts,.27,1.71,SUN)
        m.poly([(s*3.67,6.61),(s*2.85,8.91),(s*1.83,9.39),(s*1.71,7.43)],1.86,GOLD,bevel=.11)
        m.inlay(s*2.58,8,.61,1.1,1.86,m.a)
        m.part('glass'+str(1 if s==1 else 2),2.72*s,3.66)
        m.oval(2.73*s,3.61,2.08,2.99,2.08,0x477576,n=8)
        m.box(s*2.7,4.9,1.22,.42,1.4,BRONZE)
        m.inlay(s*2.73,3.42,1.54,2.21,2.08,m.b if s>0 else m.a,n=6,e=2)
        m.part('core')
    m.crest(0,3.3,2.74,3.49,2.21,m.a)
    m.part('awHelix',0,7)
    for s in (-1,1):m.path([(s*1.86,9.9),(-s*1.29,12.5),(s*1.33,15.1),(-s*.89,17.92)],.17,.17,m.b if s==1 else m.a,s*1.24,1)

def gate(m):
    # Three plates. The hinges move independently; the rear has a grip, ridges and rivets.
    for s in [0,-1,1]:
        m.part('core' if not s else ('leafL' if s<0 else 'leafR'),s*3.95,0,-.28)
        a=[(-4,10.48),(-2,11.2),(0,12.48),(2,11.2),(4,10.48),(4,-9),(0,-12.1),(-4,-9)] if not s else [
            (s*3.81,10.2),(s*7.51,9.41),(s*9.38,10.79),(s*9.08,-5.43),(s*3.81,-9.4)]
        m.poly(a,1.88 if not s else 1.49,0x26374d,-.49 if s else 0,bevel=.28,edge=MOON)
        if s:
            m.poly([(s*4.56,9.28),(s*8.46,8.87),(s*8.16,-5.15),(s*4.49,-7.98)],.41,0x386694,.38,bevel=.13)
            m.bar((s*8.58,9.2),(s*8.36,-5),.54,.8,MOON,.54,bv=.1)
            for k in range(4):
                x=s*5.7
                m.bar((x,-4.8+k*3.5),(s*7.49,-3.24+k*3.5),.71,.46,ICE,.6,bv=.075)
                m.stud(4.44*s,7-k*4.35,.67,2.24,GOLD)
            m.gem(s*6.51,6.22,1.65,4.16,1.14,m.b,.92)
            m.box(3.96*s,.25,.68,18.61,2.23,GOLD,-.34,bv=.11)
            for j in range(3):m.box(s*3.97,6.41-j*6.65,1.17,1.96,2.69,SLATE,-.23,bv=.14)
            m.box(6.41*s,.55,.42,13.91,.37,STEEL,-1.24,bv=.06)
    m.part('core')
    for s in (-1,1):
        m.poly([(s*.27,11.3),(s*3.41,9.79),(s*3.4,-8.7),(s*.27,-10.97)],.63,0x37658a,1.01,bevel=.1)
        m.bar((0,-9.8),(s*3,-7.42),.53,.46,SUN,1.36)
        m.bar((0,10.41),(s*3,9.11),.47,.47,SUN,1.36)
        m.box(0,s*3.12,1.51,1.13,3.62,STEEL,-2,bv=.24)
        m.box(s*2.92,1.2,.33,12.4,.43,MOON,-.93)
    m.box(0,0,1.16,6.26,1.24,LEATHER,-3.31,bv=.15)
    m.box(0,1.63,.76,16.91,1.14,MOON,1.19,bv=.16)
    m.oval(0,1.71,7.49,7.96,1.53,SLATE,1.65)
    m.ring(0,1.71,3.35,3.52,.53,.86,GOLD,2.31,n=8)
    m.part('lock',0,1.71,2.61)
    for k in range(8):
        x,y=spin(1.86,0,45*k);m.box(x,y+1.71,1.62,.35,.4,m.b,2.59,45*k,e=1)
    m.gem(0,1.71,3.24,3.49,1.68,m.b,2.69)
    for k in range(3):
        m.part('charge'+str(k+1),0,-3.17-k*1.48)
        m.gem(0,-3.17-k*1.48,1.3,1.44,.93,m.b,1.85,e=2)
        for side in (-1,1):m.gem((1.85+k*.99)*side,8.05-k*.79,.94,1.37,.66,m.b,-1.34,e=2)
    m.part('awHalo',0,1.71,3)
    m.ring(0,1.71,4.14,4.19,.15,.25,m.b,3.13,n=12,e=1)
    for s in (-1,1):m.gem(s*3.96,1.71,1.24,1.86,.66,SUN,3.16)

def thaw(m):
    # Broken glacier axe, uneven cutting edges over a fiery core.
    m.pole(-9,21,1.62,0x392234,BRONZE)
    for s in (-1,1):
        m.poly([(0,14.12),(3.5*s,12.96),(6.1*s,10.63),(9.82*s,8.12),(8.44*s,13.4),(9.61*s,18.6),
            (8.53*s,21.94),(5.16*s,24.21),(5.49*s,21.9),(2.19*s,20.11),(0,20.86)],2.14,0x5c3040,bevel=.27,edge=BRONZE)
        m.poly([(8.73*s,8.85),(10.75*s,12.48),(10.93*s,17.86),(9.29*s,21.92),(4.99*s,24.49),(7.22*s,20.6),
                (8.16*s,17.57),(7.54*s,13.31)],2.38,0xc95131,bevel=.23,edge=0xff9556)
        m.path([(9.52*s,9.39),(10.71*s,12.64),(10.89*s,17.74),(9.2*s,21.88),(5.21*s,24.29)],.34,2.42,SUN,e=1)
        m.part("charge2",0,16.4)
        m.path([(1.7*s,16),(4.58*s,16.65),(5.61*s,15.09),(7.8*s,15.31)],.32,2.54,LAVA,e=2)
        m.part("charge3",0,17.8)
        m.path([(3.89*s,16.41),(5.23*s,18.09),(7.36*s,18.64)],.22,2.54,SUN,e=2)
        m.part("core")
        m.stud(3.32*s,14.33,.81,2.48,BRONZE);m.stud(3.13*s,18.79,.81,2.48,GOLD)
    m.blade([(19.2,0,2.37,1.48),(21.64,0,1.83,1.25),(26.93,0,.025,.02)],0x87343d,0xdc663d,0xffcb72)
    m.box(0,16.44,4.07,8.22,3.55,INK,bv=.38)
    for y in (12.74,20.07):m.box(0,y,4.54,.91,4.21,COPPER,bv=.17)
    m.crest(0,16.5,4.29,6,3.94,RED,BRONZE)
    m.part('furnace',0,16.5);m.inlay(0,16.5,2.14,3.87,4.84,m.b)
    m.part('awFire',0,16.5)
    for s in (-1,1):m.gem(s*5,21,2.18,7.15,1.48,m.b,r=-31*s)
    m.ribbon(-1.42,10.85,1,RED,5)

def hound(m):
    # Sinew bow, paired antler hooks, brass stirrup and a string running down to the sear.
    m.poly([(-2.39,-9.6),(-1.32,-3.09),(-1.29,11.9),(1.29,11.9),(1.32,-3.09),(2.39,-9.6)],2.73,OAK,bevel=.29)
    m.box(0,-9.59,4.87,1.12,3,SLATE,bv=.17)
    m.crest(0,-7.2,2.52,2.86,2.92,0xb86c32)
    m.box(0,6.12,3.54,12,3.5,LEATHER,bv=.28)
    m.box(0,5.63,2.72,12.11,.58,STEEL,1.85,bv=.09)
    m.box(0,5.2,.82,13.43,.17,INK,2.19)
    m.box(0,1.6,1.61,4.21,1.51,NIGHT,-2.14,r=0,bv=.22)
    m.ring(0,12.32,1.77,2.46,.61,.89,MOON,n=8)
    for s in (-1,1):
        m.box(s*1.14,6.49,.31,9.82,.21,SUN,2.12)
        m.box(s*1.89,6.71,.56,6.16,3.17,COPPER,bv=.09)
        m.part('prod'+('L' if s<0 else 'R'),1.66*s,9.71)
        p=[(1.34*s,9.49),(5.64*s,10.43),(9.82*s,9.03),(13.33*s,5.17)]
        m.path(p,1.82,1.82,0x60303a,bv=.19)
        m.path(p,.51,1.96,COPPER)
        m.bar((6.24*s,9.52),(8.57*s,7.44),1.14,1.68,BONE,bv=.14)
        m.blade([(5.54,13*s,.79,.84),(8.91,13.07*s,.71,.67),(11.51,11.91*s,.01,.01)],SAND,BONE,MILK)
        m.oval(13.13*s,5.37,2.11,2.35,2.51,GOLD)
        m.inlay(13.13*s,5.37,1.52,1.6,2.54,m.b,n=6)
        for j in range(3):m.box((4.18+j*.62)*s,10.09+.13*j,.34,2,2.18,LEATHER,r=s*11)
        m.part('cordL' if s<0 else 'cordR',13.11*s,5.13,2.24)
        m.box(6.555*s,5.13,13.11,.16,.19,PALE,2.24)
    m.part('core')
    m.oval(0,9.88,5.63,4.31,4.26,SLATE,-.16)
    for s in (-1,1):
        m.gem(s*1.52,10.1,1.21,2.3,.96,m.b,2.16,r=-s*51)
        m.poly([(s*1.34,11.39),(s*2.88,13.13),(s*2.74,9.82)],.84,BONE,1.89,bevel=.15)
        m.oval(s*1.27,1.3,1.13,1.92,.68,GOLD,2.36)
    m.part('shot',0,1)
    m.box(0,6.03,.59,12.33,.63,BONE,2.56,bv=.11)
    m.gem(0,13.4,1.34,4.47,1.41,MOON,2.56,e=0)
    m.box(0,1.54,1.14,2.19,.57,RED,2.55)
    m.part('awFang',0,10)
    for s in (-1,1):m.gem(s*3.47,11.72,1.19,7.31,1.18,m.b,r=-s*27)

def camp(m):
    # A hanging lantern pivots around a hook beneath the spear point.
    m.pole(-11.29,23.1,1.27,0x653a32,COPPER)
    m.blade([(18.83,0,1.29,1.06),(21.21,0,2.35,.97),(24.65,0,1.83,.87),(31.41,0,.01,.03)],STEEL,MOON,MILK)
    m.poly([(-1.64,20.8),(0,23.28),(1.66,20.8),(0,17.1)],2.38,SLATE,bevel=.23)
    m.gem(0,25.09,.5,8,2.27,SUN)
    m.crest(0,20.51,2,3,2.39,m.b)
    m.path([(-3.59,20.83),(-2.46,18),(3.36,17.96),(4.59,19.51),(5.91,18.14),(4.63,17.28)],.62,1.51,GOLD,bv=.11)
    m.box(0,17.49,2.33,1.63,2.32,COPPER,bv=.19)
    m.part('lamp',4.53,17.44)
    m.ring(4.53,16.91,.73,.85,.27,.39,SUN,n=8)
    for s in (-1,1):
        m.bar((4.56,16.22),(4.56+2.21*s,14.89),.53,2.51,0x975032,bv=.1)
        m.box(4.56+s*1.86,12.96,.38,4,2.32,SLATE,bv=.075)
    for y in [10.89,14.85]:
        m.box(4.56,y,4.88,.62,3.13,INK,bv=.12);m.box(4.56,y+.14,4.91,.15,3.21,GOLD)
    m.box(4.56,12.86,3.39,3.81,2.49,LAVA,e=1,bv=.15)
    for j in range(3):
        m.box(4.56,11.71+j*1.11,2.64,.77,2.58,[0xffb039,m.b,PALE][j],e=2)
    m.gem(4.56,10.4,1.58,2.3,1.51,m.b)
    m.part('core')
    for j in range(3):
        m.part('charge'+str(j+1),0,10+j*1.86)
        m.box(0,10+j*1.86,1.71,.79,1.78,m.b,e=2,bv=.11)
    m.part('awEmber',0,18)
    for j in range(3):m.gem(-2.9-.94*j,16.8+.65*j,.73,2.18,.97,SUN,r=-21)
    m.ribbon(-2.29,18,1,RED,6)

def bell(m):
    m.grip(-4.53,4.73,1.56,0x224150,0x336a74)
    m.crest(0,-5.22,2.11,2.86,2.18,PALE)
    m.box(0,7.52,1.87,6,1.88,0x794031,bv=.19)
    m.box(0,12.11,8.64,6.03,4.96,0x315164,bv=.28,edge=GOLD)
    for s in (-1,1):
        m.box(4.58*s,12.12,1.45,7.08,5.64,BRONZE,bv=.28)
        m.box(5.64*s,12.12,1.3,7.6,6.09,GOLD,bv=.26)
        m.box(6.43*s,12.12,.97,6.81,5.6,SUN,bv=.14)
        for k in range(3):m.box(s*3.64,10.32+k*1.79,1.78,.41,5.02,PALE,r=30*s)
        m.bar((s*1.36,9.98),(s*2.51,6.6),.61,2.74,GOLD,bv=.13)
        m.box(s*1.68,6.55,2.4,.51,3.09,SUN,r=-8*s)
    m.ring(0,12.1,2.52,2.52,.47,5.52,GOLD,n=12)
    m.oval(0,12.1,3.68,3.68,5.55,0xd78a37,n=10)
    m.inlay(0,12.1,2.59,2.59,5.59,m.b,n=8)
    m.ring(0,16.19,1.81,1.91,.64,1.22,GOLD,n=10)
    m.part('tongue',0,9.01)
    m.gem(0,6.46,2.11,3.12,3.59,m.b)
    m.part('cog',0,12.1)
    for j in range(8):
        x,y=spin(0,2.19,j*45);m.box(x,12.1+y,.24,1.05,5.68,m.b,r=45*j,e=1)
    m.part('awBell',0,12.1)
    for j in range(2):
        m.ring(0,12.1,3.84,3.95,.18,.24,m.b,3.04*(-1 if j else 1),n=10,e=1)
    m.ribbon(2.42,6.66,1,0x45cabb,4)

def twins(m):
    solar=m.id==22;s=-1 if solar else 1
    base=BRONZE if solar else 0x423e7e
    edge=0xfff1ab if solar else 0xc5cfff
    light=0xf6a440 if solar else 0x8870ce
    pulse=0xffde6d if solar else 0xc4baff
    metal=GOLD if solar else MOON
    m.grip(-3.4,2.93,1.51,INK,base,metal)
    m.blade([(2.63,0,1.96,.86),(7,.68*s,2.16,.94),(12.71,.14*s,1.88,.86),
        (16.15,-1.69*s,1.91,.75),(19.32,-4.76*s,1.21,.47),(21.69,-8.39*s,.01,.01)],base,light,edge)
    m.path([(.36*s,4.56),(1.14*s,7.91),(.61*s,12.43),(-1.56*s,16.41),(-4.26*s,18.92)],.21,1.94,pulse,e=1)
    m.path([(-4.87*s,5.53),(-2.46*s,2.77),(1.12*s,2.68),(3.79*s,4.31),(5.18*s,7.84)],.91,2.44,metal,bv=.14)
    m.path([(-4.81*s,5.13),(-4.23*s,1.91),(-1.59*s,1.04)],.57,1.62,light,bv=.11)
    m.gem(0,-4.02,2.04,3,2.33,pulse)
    for j in range(3):m.inlay(.02*s,6+j*2,.52,1.21,1.94,edge)
    m.oval(0,3.41,4.88,4.88,2.58,base,n=10)
    m.part('eclipse',0,3.41)
    if solar:
        m.inlay(0,3.41,2.77,2.77,2.61,pulse,n=10)
        for j in range(10):
            x,y=spin(0,1.87,j*36);m.box(x,3.41+y,.31,.89,2.78,PALE,r=j*36,e=1)
    else:
        for sign in (-1,1):
            m.ring(.19,3.41,1.32,1.4,.86,.26,pulse,sign*1.37,n=12,rot=60,e=1,stop=8)
            m.gem(.85,3.42,.84,1.36,.41,PALE,sign*1.51)
    m.part('awTwins',0,3.41)
    m.ring(0,3.41,3,3,.17,1.48,pulse,n=12,e=1)
    for j in range(2):
        m.gem(s*(2.96+j*.38),6.31+j*1.93,.74,2.57,.79,pulse,r=-20*s)
    m.ribbon(-1.12,-3.23,1,light,4)

def ghost(m):
    m.grip(-2.97,2.79,1.32,INK,0x59416a,ICE)
    m.ring(0,-4.1,1.36,1.37,.47,.81,MOON,n=8)
    m.gem(0,-4.08,.82,1.42,.98,m.b)
    m.part("shadeGlass",0,3.2)
    m.blade([(2.62,0,1.96,.74),(6.13,-1.2,1.86,.89),(9.43,.31,1.68,.74),(12.65,.91,1.28,.6),(17.92,-.62,.01,.01)],
        0x453359,0x9681bc,0xc0ebe2)
    m.part("core")
    m.path([(-.41,3.97),(-1.58,5.98),(.42,9.84),(.96,12.56),(-.39,16.85)],.28,1.83,m.b,e=1)
    for s in (-1,1):
        m.poly([(s*.52,2.58),(s*2.86,4.88),(s*4.74,5.42),(s*3.55,2.09),(s*1.87,1.12)],1.74,0x623e76,bevel=.2,edge=MOON)
        m.bar((s*1.41,2.63),(s*3.77,4.25),.42,1.88,m.a)
        m.gem(s*2.77,3.14,.66,1.82,2.41,m.b,r=-s*51)
    m.oval(0,2.94,4.16,3.32,2.24,NIGHT)
    for s in (-1,1):m.oval(0,2.94,3.27,1.59,.18,m.b,1.21*s,n=6,e=1)
    m.part('pupil',0,2.94)
    for s in (-1,1):m.gem(0,2.94,.97,1.84,.22,INK,1.37*s,e=0)
    m.part('awShade',0,4)
    for s in (-1,1):
        m.gem(s*2.91,9.22+1.9*s,.71,4.64,.81,m.a,r=-24)
        m.gem(s*3.31,11.82+1.9*s,.67,1.29,.68,m.b)

def word(m):
    m.grip(-4.84,3.8,1.51,0x24324f,0x456482,MOON)
    m.crest(0,-5.27,2.01,2.92,1.66,m.a,MOON)
    m.blade([(3.55,0,2.49,.97),(7.13,0,2.07,.92),(21.72,0,1.91,.73),(25.08,0,1.47,.53),(29.51,0,.01,.01)],0x2d4d8d,0x578ed9,0xc3ebff)
    m.gem(0,19.1,1.23,18.3,1.98,m.b)
    m.runes(0,7,9,1.8,2.19,PALE)
    for s in (-1,1):
        m.poly([(0,2.06),(s*4.83,2.94),(s*6.37,5.49),(s*5.36,7.86),(s*3.93,5.32),(0,4.52)],2.21,0x355581,bevel=.23,edge=ICE)
        m.path([(0,3.5),(s*4.77,4.12),(s*5.59,6)],.42,2.39,m.b,e=1)
    m.crest(0,3.59,3.36,4.65,2.62,0x419fe9,MOON)
    for k in range(3):
        y=8.09+5.25*k;r=3.64-k*.26
        m.part('rune'+str(k+1),0,y)
        m.ring(0,y,r,r,.51,.51,MOON if k!=1 else GOLD,n=12)
        for j in range(4):
            x,u=spin(r,0,90*j)
            m.box(x,y+u,.97,.97,.65,SLATE,r=45)
            m.inlay(x,y+u,.99,1.06,.68,m.b if k%2==0 else SUN,e=2)
    m.part('awGlyph',0,3.5)
    for j in range(8):
        x,u=spin(0,3,j*45);m.gem(x,3.5+u,.51,1.22,.81,m.b,r=j*45)
    m.ribbon(-4.57,3,1,0x4986c6,5)

def heart(m):
    m.pole(-6.48,15.46,1.61,0x522c26,COPPER)
    m.box(0,12.41,12.58,7.13,5.6,0x3e3542,bv=.4,edge=COPPER)
    m.path([(-7.12,12.49),(-9.45,12.01),(-11.48,10.36)],1.74,2.21,COPPER,bv=.19)
    m.poly([(-10.31,9.95),(-9.83,12.73),(-7.51,15.43),(-5.3,15.77),(-5.94,11.02),(-8.37,10.79),(-12.2,8.74)],3.16,STEEL,bevel=.21,edge=MOON)
    m.box(6.11,12.41,2.2,8.36,6.53,BRONZE,bv=.31,edge=GOLD)
    m.box(7.46,12.41,1.41,8.96,7.14,SLATE,bv=.25,edge=MOON)
    m.box(8.45,12.41,.84,8.36,6.46,MOON,bv=.19)
    for sign in (-1,1):
        m.box(.12,12.41+sign*3.31,10.16,1.35,6.49,BRONZE,bv=.28,edge=GOLD)
        for j in range(4):m.stud(-4.26+j*2.9,12.41+sign*3.31,.45,6.63,SUN)
    for j in range(2):
        x=2.23-j*4.48
        m.oval(x,12.41,4.49,4.49,5.89,NIGHT,n=8)
        m.ring(x,12.41,1.92,1.92,.38,6.01,GOLD,n=8)
        m.part('socket'+str(j+1),x,12.41)
        m.inlay(x,12.41,3,3.36,5.92,m.b if j==0 else RED,n=4 if j==0 else 6,e=2)
        m.part('core')
    m.crest(0,7.14,2.21,3.21,2.61,LAVA)
    for j in range(3):
        m.box(7.49,10.07+2.34*j,.83,.44,7.18,LAVA,e=1)
        m.box(-5.61,10.94+j*1.56,1.17,.48,5.77,LAVA,r=12,e=1)
    m.part('awAnvil',0,12.41)
    for s in (-1,1):
        m.gem(s*3,17.1,1.18,3.1,1.02,SUN,r=-s*17)
        m.gem(s*3.38,7.74,.94,2.63,1.1,LAVA,r=s*11)

def throne(m):
    m.pole(-11.13,23.12,1.39,0x25426a,MOON)
    m.blade([(12.31,0,1.16,.83),(18.34,0,2.45,1.34),(22.91,0,2.16,1.01),
        (25.83,0,1.37,.91),(32.11,0,.02,.02)],0x3775bf,0x86d9f5,MILK)
    m.poly([(-.61,15.79),(-3.3,15.21),(-5.75,11.57),(-6.51,17.73),(-4.92,20.56),(-6.11,25.47),(-2.87,22.58),(-2.44,20.36),(-.58,20.22)],1.97,m.a,bevel=.21,edge=ICE)
    m.path([(-5.74,11.9),(-7.63,15.57),(-7.87,20.41),(-6.12,25.67)],1.46,1.84,0x83ceef,bv=.21)
    m.path([(-5.74,11.96),(-8.34,15.57),(-8.56,20.41),(-6.12,25.47)],.38,1.91,MILK,e=1)
    m.poly([(1.31,16.53),(4.33,17.29),(6.31,14.18),(5.75,20.91),(1.36,20.13)],2.2,0x5886b8,bevel=.21,edge=MILK)
    m.path([(-6.76,19.77),(-2.72,17.45),(3.62,18.81),(5.77,16.21)],.36,2.39,m.b,e=1)
    m.gem(0,24.14,.94,12.62,2.54,m.b)
    for s in (-1,1):
        m.bar((s*1.41,16.14),(s*3.8,21.57),1.44,2.57,ICE,bv=.14)
        m.gem(s*3.42,22.09,2.46,6.69,2.62,m.b,r=-18*s)
    m.crest(0,17.91,3.61,5.36,2.81,0x7ae6ff,MOON)
    m.part('frost',0,17.91)
    for j in range(6):
        x,y=spin(0,2.33,60*j)
        m.box(x,y+17.91,.24,1.39,3.04,MILK,r=j*60,e=1)
    m.part('awCrown',0,17.91)
    for j in range(6):
        x,y=spin(0,4.64,60*j)
        m.gem(x,y+17.91,.87,2.14,1.18,m.b,r=60*j)
    m.ribbon(2.06,15.7,1,m.a,5)

def mask(m,x,y,c,d,who):
    # Rim, brow, cheeks and a different jaw for each animal.
    m.oval(x,y,5.73,5.38,d,c,n=8)
    for s in (-1,1):
        if who=='wolf':
            m.poly([(x+s*2.52,y+.73),(x+s*3.25,y+4.4),(x+s*.34,y+1.79)],d-.2,c,bevel=.21,edge=BONE)
            m.bar((x+s*2.24,y+.19),(x+s*1.86,y-2.22),1.04,d+.12,BONE,bv=.13)
        elif who=='bear':
            m.oval(x+s*2.11,y+2.06,2.41,2.63,d*.94,SAND)
            m.oval(x+s*2.11,y+2.06,1.41,1.67,d*.99,LEATHER)
        else:
            for j in range(3):
                m.gem(x+s*(2.61+.56*j),y-.47+j*.82,1.39,4.41,1.91,SLATE if j!=2 else ICE,r=-51*s,e=0)
        m.box(x+s*1.12,y+.65,1.61,.71,d+.13,NIGHT,r=s*24)
        m.box(x+s*1.12,y+.64,.91,.33,d+.21,m.b,r=s*24,e=1)
    if who=='raven':m.inlay(x,y-.88,2.4,4.23,d,SUN)
    else:
        m.oval(x,y-1.11,3.01 if who=='bear' else 2.26,2.12 if who=='bear' else 3.19,d+.36,BONE)
        m.box(x,y-.86,1.44,.78,d+.73,NIGHT,bv=.16)
        m.box(x,y-1.58,.22,.93,d+.47,LEATHER)

def voices(m):
    m.pole(-9.08,15.93,1.56,0x694430,SAND)
    m.ring(0,17.46,5.09,5.46,.86,1.53,0x90603d,n=12)
    m.ring(0,17.46,4.53,4.88,.18,1.63,m.b,n=12,e=1)
    for s in (-1,1):
        pts=[(0,11.62),(s*4.81,14.12),(s*6.19,19.12),(s*5.14,23.81)]
        m.path(pts,1.18,1.75,BONE,bv=.16)
        m.bar((s*5.78,17.41),(s*8.01,21.71),.91,1.41,SAND,bv=.14)
        m.gem(s*5.07,24.02,1.09,3.82,1.01,PALE,r=11*s,e=0)
        m.oval(s*5.93,17.63,1.89,2.12,2.06,0x267d74)
        m.ribbon(4.44*s,14.11,s,0x42ae97 if s==1 else 0xc36a43,5)
    m.crest(0,12.26,2.41,3.51,2,m.b,BRONZE)
    m.crest(0,23.12,2.73,3.66,1.66,m.b,BRONZE)
    m.part('spirit',0,17.63)
    for j in range(3):
        x,y=spin(0,2.32,120*j);m.gem(x,y+17.63,2.31,3.71,2.16,[m.b,BONE,TURQ][j],r=120*j)
    m.gem(0,17.63,2.39,3.08,2.79,PALE)
    m.part("raven",0,17.7)
    mask(m,0,17.7,0x363857,2.89,"raven")
    for s in (-1,1):
        for j in range(4):
            x=s*(4.4+j*1.12)
            m.poly([(s*3.17,16.9),(x,16.3+j*1.38),(s*(9.6+1.23*j),17.66+2.32*j),
                (s*(6.78+.55*j),15.03+1.49*j)],1.26,0x34304f if j%2==0 else 0x4a4b70,bevel=.13,edge=MOON)
            m.bar((s*4.31,15.92+.83*j),(s*(9.16+1.11*j),17.4+2.17*j),.16,1.43,m.b,e=1)
    # The wolf's two gauntlets replace the staff. Only this gauntlet is an item, its
    # spectral twin is rendered on the opposite empty hand of the same bearer.
    m.part("wolf",0,3.8)
    m.box(0,-.37,5.63,5.06,4.24,0x34545f,bv=.48,edge=MOON)
    for y in (-2.67,.76,2.23):
        m.box(0,y,5.89,.76,4.69,BRONZE,bv=.15)
        m.box(0,y,5.98,.16,4.84,PALE,e=1)
    for j in (-1,0,1):
        h=15.34-abs(j)*1.97
        m.blade([(2.56,j*2.08,.88,.69),(6.64,j*2.43,1.03,1.04),(10.32,j*2.56,.91,.92),
                 (h-1.6,j*2.14,.44,.53),(h,j*1.69,.01,.01)],0x528698,0xc3ebee,PALE)
        m.path([(j*2.13,4.28),(j*2.62,9.15),(j*2.28,h-2.1)],.21,2.16,m.b,e=1)
    mask(m,0,3.26,0x628989,4.92,"wolf")
    m.part("awClaw",0,4)
    for s in (-1,1):
        m.gem(s*3.61,4.21,.86,6.41,.84,m.b,r=-s*13)
        m.gem(s*4.03,8.35,.49,1.84,.51,PALE,r=-s*8)
    # Bear form is a short two-handed stone cudgel with bands of raw oak.
    m.part("bear",0,12.4)
    m.pole(-6.48,12.91,2.03,0x754137,BRONZE)
    m.poly([(-2.01,6.2),(-4.3,9.41),(-5.09,16.93),(-4.06,20.44),(0,21.57),
            (4.06,20.44),(5.09,16.93),(4.3,9.41),(2.01,6.2)],5.73,0x724332,bevel=.61,edge=0xd5974d)
    for y,x in [(9.6,4.61),(17.96,5.17),(19.42,4.65)]:
        m.box(0,y,x*2,1.28,6.08,SLATE,bv=.21,edge=BRONZE)
        for s in (-1,1):
            m.stud(x*s*.77,y,.67,6.32,m.b)
            m.gem(s*(x+.58),y+1.27,1.33,4.17,1.12,BONE,r=-s*36,e=0)
    mask(m,0,14.22,0x9a633d,6.14,"bear")
    m.crest(0,7.88,2.53,3.25,6.34,m.b)
    m.part("awMaul",0,13.4)
    for j in (-1,0,1):
        m.gem(j*2.56,21.26-abs(j)*.82,1.84,4.63,1.86,m.b,r=-j*26)
    m.part('awSpirit',0,17.6)
    for j in range(6):
        x,y=spin(0,6.62,60*j)
        m.gem(x,y+17.6,.68,1.44,.83,m.b,r=j*60)

def sun(m):
    # A suspended faceted sun under two fragments of a scorched astrolabe.
    m.oval(0,1.22,2.41,1.32,2.46,BRONZE,bv=.17)
    for s in (-1,1):
        m.poly([(0,.69),(s*4.18,1.76),(s*6.92,5.48),(s*6.61,8.91),(s*5.34,5.93),(s*2.88,3.98),(0,3.21)],
            2.12,0x593039,bevel=.21,edge=COPPER)
        m.path([(s*1.14,2.15),(s*4.48,3.24),(s*6.22,5.73)],.36,2.23,LAVA,e=1)
    m.crest(0,2.38,3.03,3.34,2.54,m.a)
    m.part('solar',0,10.06)
    n=24;r=4.21
    def coord(i,j):
        a,b=i*tau/n,j*pi/16-pi*.5
        return (r*cos(a)*cos(b),10.06+r*sin(b),r*sin(a)*cos(b))
    for k in range(n):
        for j in range(16):
            c=[0xb73329,LAVA,0xf98027,0xffb937,0xffcc48,0xff9a34,LAVA,0xc43228][min(7,max(0,int(j*.5+.58*sin(.72*k+j*.44))))]
            c=shade(c,.84+.065*((k*93+j*7)%5))
            m.face(c,[coord(k,j),coord(k,j+1),coord(k+1,j+1),coord(k+1,j)],1)
    for t in (0,1):
        m.part('orbit'+str(t),0,10.06)
        m.ring(0,10.06,5.46+t*.84,5.46+t*.84,.51,.73,0x502332 if t else BRONZE,n=16,rot=32*t,stop=13)
        m.ring(0,10.06,5.81+t*.84,5.81+t*.84,.17,.89,SUN if t else LAVA,n=16,rot=32*t,stop=13,e=1)
        for j in range(5):
            x,y=spin(5.43+t*.81,0,45*j+32*t)
            m.gem(x,10.06+y,.81,1.67,1.23,GOLD if t else PALE,r=45*j+32*t)
    for j in range(3):
        m.part('charge'+str(j+1),0,10.06)
        x,y=spin(0,7.27,120*j)
        m.gem(x,10.06+y,1.7,4.6,1.57,m.a,r=120*j,e=2)
        m.gem(x*1.24,10.06+y*1.24,1.09,2.64,1.04,m.b,r=120*j,e=2)
    m.part('awFlare',0,10.06)
    for j in range(12):
        x,y=spin(0,5,30*j)
        m.gem(x,10.06+y,.88,2.26,1,SUN,r=30*j)

def harvest(m):
    m.pole(-11.82,20.41,1.41,0x323441,BONE)
    m.poly([(-5.4,17.01),(-6.56,20.18),(-1.36,22.94),(4.97,22.17),(10.23,19.82),(15.11,14.61),
        (18.45,8.58),(19.17,2.61),(16.41,7.84),(12.71,12.79),(8.64,15.46),(3.68,16.91),(-.46,15.65)],2.03,0x40525b,bevel=.23,edge=SAND)
    m.poly([(1.78,17.31),(7.87,16.84),(13.13,13.4),(17.36,8.39),(19.38,2.23),(15.19,7.21),
        (11.43,11.07),(6.37,13.62),(3.32,14.1)],1.74,0x70bca7,bevel=.17,edge=m.b)
    m.path([(3.41,14.24),(6.35,13.6),(11.41,11.03),(15.38,7.03),(19.26,2.39)],.32,1.84,m.b,e=1)
    m.path([(1.86,21.7),(6.03,20.68),(9.82,19.12),(14.99,13.83)],.74,2.21,BONE,bv=.1)
    for j in range(4):
        m.bar((3.67+j*2.39,21.33-j*.99),(5.11+j*2.39,17.81-j*1.11),.73,2.45,BONE,bv=.09)
        m.part('charge'+str(min(3,j+1)),0,18)
        if j<3:
            x,y=4.62+j*2.46,19.39-j*1.09
            m.oval(x,y,1.84,2.67,2.55,0x14203a,n=8)
            m.oval(x,y-.07,1.57,2.35,2.59,m.b,n=7,e=2)
            for s in (-1,1):
                m.oval(x+.32*s,y+.26,.48,.65,2.71,INK,n=5,bv=.03)
            m.oval(x,y-.52,.46,.74,2.73,INK,n=5,bv=.02)
        m.part('core')
    m.oval(0,18.79,7.03,6.54,4.14,BONE,n=10,bv=.26)
    m.box(0,16.02,4.27,2.88,3.82,BONE,bv=.31)
    for s in (-1,1):
        m.oval(1.37*s,18.79,2.37,2.18,4.23,INK,n=6)
        m.inlay(1.26*s,18.46,1.09,1.67,4.31,m.b)
        m.path([(s*2.41,20.62),(s*4.41,22.96),(s*4.36,25.39)],.91,1.91,SAND,bv=.11)
    for j in range(3):m.box(-1.08+1.08*j,15.46,.19,1.63,3.92,LEATHER)
    m.part('mote',-4.91,18.36)
    for k in range(4):m.ring(-4.91,17.91-k, .49,.72,.19,.32,MOON,n=6)
    m.gem(-4.91,12.71,1.94,4.52,1.84,m.b)
    m.part('awBone',0,19)
    for j in range(3):m.gem(2.67+2.35*j,23.54-j*.48,1.42,3.79,1.62,m.b,r=-24)

def afterglow(m):
    m.grip(-5.52,4.91,1.59,0x743c32,0xc67839)
    m.crest(0,-6.32,2.51,3.56,2.41,m.b)
    m.blade([(4.33,0,2.88,1.05),(8.82,0,2.52,1.21),(16.98,0,2.38,.96),(20.52,0,.03,.01)],0xdc9645,0xffcc80,PALE)
    m.poly([(-1.51,5.12),(-1.12,13.06),(0,17.78),(1.12,13.06),(1.51,5.12)],2.31,0xb36a31,bevel=.23,edge=SUN)
    m.runes(0,9.21,4,1.51,2.43,m.b)
    for j in range(3):
        y=15.67+3.46*j
        m.part('extend'+str(j+1),0,y)
        m.blade([(y,0,2.51,1.01),(y+3.48,0,2.36,.98),(y+6.46,0,.03,.01)],0xe49e42,0xffd98b,MILK)
        m.inlay(0,y+1.54,1.69,3.39,2.13,PALE)
        for s in (-1,1):m.bar((0,y+.34),(s*1.94,y+1.54),.21,2.05,GOLD)
    m.part('core')
    for s in (-1,1):
        m.path([(0,5.6),(s*4.98,4.26),(s*7.81,5.91)],1.28,2.62,GOLD,bv=.24)
        m.part('wingL' if s<0 else 'wingR',s*1.67,5.17)
        for j in range(4):
            x=(2.91+j*1.18)*s;y=5.61-.38*j
            m.poly([(x-s*.77,y),(x+s*.43,y-.41),(x+s*(3.46+.33*j),y+8.77-1.11*j),
                (x+s*.06,y+3.46-.45*j)],1.84,shade(PALE,1-.051*j),-.16*j,bevel=.12,edge=GOLD)
            m.bar((x,y+.12),(x+s*1.23,y+2.38-.24*j),.28,2.1,SUN)
        m.part('core')
    m.ring(0,6.15,3.26,3.38,.51,2.79,BRONZE,n=12)
    m.crest(0,6.15,4.82,6.24,2.93,PALE)
    m.part('awDawn',0,6.15)
    for j in range(8):
        x,y=spin(0,3.62,j*45);m.gem(x,y+6.15,.62,2.33,3.39,m.b,r=45*j)

def stars(m):
    m.grip(-3.39,3.39,1.65,0x272d68,0x4561a1,MOON)
    for s in (-1,1):
        m.part('limbL' if s<0 else 'limbR',0,s*3.34)
        pts=[(0,3.35*s),(2.14,6.78*s),(2.41,10.44*s),(-1.38,14.86*s),(-5.94,17.42*s),(-5.47,20.41*s)]
        m.path(pts,1.89,1.64,0x243761,bv=.18)
        m.path(pts,.56,1.82,0x629cd5)
        m.path([(-.41,4.08*s),(.8,7.26*s),(1.04,10.29*s),(-1.71,13.56*s)],.29,1.96,m.b,e=1)
        m.bar((-6.15,17.5*s),(-5.46,20.54*s),1.04,1.97,MOON,bv=.16)
        m.gem(-5.44,20.42*s,1.46,4.16,1.48,m.b,r=-s*17)
        m.poly([(1.44,6.07*s),(4.32,8.14*s),(5.39,13.79*s),(2.12,10.77*s)],1.38,0x526fa6,bevel=.14,edge=MOON)
        m.oval(2.45,9.36*s,3.69,3.41,2.04,0x303d6b)
        m.ring(2.45,9.36*s,1.36,1.42,.34,2.19,GOLD,n=8)
        m.inlay(2.45,9.36*s,1.91,2.68,2.06,PALE)
        m.part('cordL' if s<0 else 'cordR',-6.12,17.77*s,3.18)
        m.box(-6.12,17.77*s*.5,.135,17.77,.16,0xedffff,3.18,e=1)
    m.part('core')
    m.ring(0,0,3.6,4.06,.39,.61,GOLD,n=12,rot=-90,stop=6)
    for k,(x,y) in enumerate([(-2.15,15.21),(1.32,5.27),(3.64,0),(1.32,-5.27),(-2.15,-15.21)]):
        m.part('charge'+str(k+1),x,y)
        m.gem(x,y,1.4,3.26,2.56,m.b,e=2)
        m.gem(x,y,3.09,1.16,2.43,m.b,e=2)
    m.part('shot',-6.1,2.13,3.18)
    m.box(2.19,2.13,16.62,.31,.32,PALE,3.18)
    m.box(-4.61,2.13,2.35,.93,.35,BLUE,3.18)
    m.gem(10.24,2.13,4.31,1.46,1.24,m.b,3.18)
    m.part('awTail',0,0)
    for s in [-1,1]:
        prev=(3.91,s*.81)
        for j in range(3):
            p=(4.61+((j+1)%2)*.49,s*(2.43+j*2.17))
            m.bar(prev,p,.16,.17,m.b,e=1);m.gem(*p,.85,1.27,.85,PALE);prev=p

def ruby(m):
    m.oval(0,0,11.23,13.45,4.72,0x781533,n=6,bv=.37)
    m.inlay(0,0,11.8,13.06,4.79,0xdb2144,n=6)
    m.gem(-1.21,1.88,3.22,6.27,1.22,0xffb3a5,4.54,r=-25)
    m.gem(1.73,-3.49,2.18,2.31,1.13,0xff4c4a,4.21)

def make(i,defs):
    if i==23:m=Mesh(23,RED,SUN)
    else:
        d=defs[(11 if i==22 else i)-1];m=Mesh(i,int(d['tone'],16),int(d['light'],16))
    if i in (2,10,21):
        import gunsmith
        gunsmith.design(m)
    else:
        [None,stitch,None,hush,serpent,gate,thaw,hound,camp,bell,None,twins,ghost,word,heart,throne,voices,
            sun,harvest,afterglow,stars,None,twins,ruby][i](m)
        import filigree
        filigree.fit(m)
    return m
