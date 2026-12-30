"""Articulated gloved hands for the private first-person renderer. Weapon shaft follows local Y.
Right wrist sits behind the palm on +Z. One unit is the width of one gloved finger.
"""
from metal import *
LINING=0x291e23;DARK=0x372733;HIDE=0x624036;BARK=0x815439;RUSSET=0x995c3d;LIP=0xb2764c
NAIL=0x665771;SILK=0xceae80;BRASS=0xb77b4c; RIM=0xe6b975;FELT=0x354153
def shell(m,profiles,color):
    # Tapered cross sections around the knuckles. The inside of the grip remains open.
    old=None
    for z,x,y,w,h,corner in profiles:
        r=min(corner,h*.48,w*.48)
        pts=[(x+u,y+v,z) for u,v in ((-w/2+r,-h/2),(w/2-r,-h/2),(w/2,-h/2+r),(w/2,h/2-r),
            (w/2-r,h/2),(-w/2+r,h/2),(-w/2,h/2-r),(-w/2,-h/2+r))]
        if old is None:
            for j in range(1,len(pts)-1):m.face(shade(color,.71),(pts[0],pts[j+1],pts[j]))
        else:
            for j in range(8):
                m.face(shade(color,[.8,.93,.97,1.1,1.12,1.03,.96,.78][j]),(old[j],old[(j+1)%8],pts[(j+1)%8],pts[j]))
        old=pts
    for j in range(1,len(old)-1):m.face(color,(old[0],old[j],old[j+1]))
def tube(m,spine,thick,c,side=(0,1,0),n=7):
    points=np.array([p if len(p)==4 else (*p,1) for p in spine],float);old=None
    axis=np.array(side,float)
    for k,data in enumerate(points):
        center=data[:3];r=data[3] if len(data)>3 else 1
        fwd=points[min(len(points)-1,k+1),:3]-points[max(0,k-1),:3]
        fwd/=np.linalg.norm(fwd)
        v=np.cross(fwd,axis);v/=np.linalg.norm(v)
        u=np.cross(v,fwd)
        row=[]
        for j in range(n):
            angle=tau*(j+.5)/n
            p=center+r*(thick[0]*cos(angle)*u+thick[1]*sin(angle)*v)
            row.append(tuple(p))
        if old is None:
            for j in range(1,n-1):m.face(shade(c,.65),(row[0],row[j+1],row[j]))
        else:
            for j in range(n):
                fac=(1 if j%2==0 else .96)*(.84 if k==1 else 1.08 if k==len(points)-1 else 1)
                m.face(shade(c,fac),(old[j-1],old[j],row[j],row[j-1]))
        old=row
    for j in range(1,n-1):m.face(shade(c,1.09),(old[0],old[j],old[j+1]))
def ring_z(m,z,x,y,w,h,d,c):
    shell(m,[(z-d/2,x,y,w-.11,h-.11,.47),(z-d*.26,x,y,w,h,.58),
             (z+d*.26,x,y,w,h,.58),(z+d/2,x,y,w-.14,h-.14,.51)],c)
def gauntlet():
    m=Mesh(0,0x854633,0x6bb2dc)
    # The cuff axis coincides with the vector from the wrist to the elbow, never the shaft.
    m.part('brace')
    shell(m,[(-.86,0,0,2.38,2.51,.39),(-.32,0,0,3.2,3.05,.51),(.46,0,0,3.34,3.39,.45),
            (1.76,0,0,4.27,4.2,.43),(2.87,0,0,4.67,4.66,.35)],LINING)
    ring_z(m,-.17,0,0,3.41,3.26,.36,HIDE)
    ring_z(m,.4,0,0,3.79,3.76,.66,BARK)
    ring_z(m,.08,0,0,3.72,3.65,.115,LIP)
    ring_z(m,.69,0,0,3.93,3.8,.14,LIP)
    ring_z(m,1.29,0,0,4.14,4.13,.53,HIDE)
    ring_z(m,2.02,0,0,4.65,4.65,1.18,FELT)
    ring_z(m,1.48,0,0,4.48,4.48,.21,BRASS)
    ring_z(m,2.47,0,0,4.83,4.83,.21,RIM)
    ring_z(m,2.88,0,0,4.97,4.97,.66,0xbbab93)
    ring_z(m,2.75,0,0,5.06,5.02,.37,0xe5d6ba)
    # Polar bear fur, not a featureless white tube.
    for n in range(4):
        for j in range(6):
            a=90*n
            x,y=spin((j-2.5)*.64,2.37,a)
            m.box(x,y,.76,.36,.78+(j%3)*.1,[0xe6d7bd,0xdec7ab,0xf5ebcf][(n+j*2)%3],2.78-(j%2)*.13,a,bv=.079)
        for j in range(4):
            x,y=spin((j-1.5)*.78,1.88,a)
            m.box(x,y,.31,.09,.07,0xd4a374,.42,a,bv=.022)
        x,y=spin(0,2.33,a)
        m.box(x,y,1.02,.27,.87,0x263244,1.99,a,bv=.08,edge=RIM)
        m.box(x,y,.51,.34,.45,STEEL,1.98,a,e=3,bv=.08)
    for n in range(4):
        a=90*n
        x,y=spin(0,1.96,a)
        m.box(x,y,1.36,.22,1.34,BRASS,.45,a,bv=.084)
        m.box(x,y,.94,.33,.92,LINING,.45,a,bv=.087)
        m.box(x,y,.31,.41,.69,SUN,.29,a,bv=.036)
    for mode in ('hold','point','pinch'):
        m.part(mode)
        shell(m,[(-1.19,1.17,-.02,1.01,3.67,.33),(-.63,1.34,-.03,1.06,3.97,.41),
                 (.49,1.29,-.13,1.19,3.82,.38),(1.24,.77,-.32,2.15,3.51,.38),
                 (2.13,.31,-.42,2.48,2.92,.47),(2.66,.27,-.55,2.21,2.62,.49)],DARK)
        for j in range(4):
            y=(1.5-j)*.946-.032*j*j
            if (mode=='point' and j==0)or(mode=='pinch'and j<2):
                tube(m,[(1.25,y,.12),(1.14,y+.05,-1.03),(.74,y+.11,-1.81),(.31,y+.23,-2.36),(.01,y+.31,-2.5,.74)],
                    (.491,.459),HIDE)
                continue
            h=.466-j*.012
            # Proximal and middle finger joints curl over the back of the handle.
            tube(m,[(1.31,y,.31,.91),(1.39,y,-.55),(1.16,y+.03,-1.16,1.055),(.45,y+.055,-1.45,.99),(-.18,y+.061,-1.44,.95)],
                 (h+.05,.53),HIDE)
            tube(m,[(-.15,y+.06,-1.44,.76),(-.55,y+.055,-1.38),(-1.06,y+.015,-1.1),(-1.366,y-.046,-.56,.96),
                 (-1.357,y-.091,.045-.059*j,.94),(-1.14,y-.156,.61-.075*j,.78),(-.97,y-.18,.76-.086*j,.52)],(h+.022,.461),[BARK,HIDE,BARK,HIDE][j])
            m.box(-1.73,y-.039,.138,.58,.66,0x946043 if j%2==0 else 0x7d523e,-.54,bv=.05)
            m.box(1.77,y,.31,.69,1.17,0x4c3435,-.51,bv=.085)
            m.box(1.89,y,.18,.51,.74,0x785145,-.76,bv=.075)
        # Separate thumb mound. Offset the tip from the finger rows to close the grip naturally.
        if mode=='pinch':
            tube(m,[(.76,-.38,1.09),(.29,.42,1.36),(-.56,1.13,.66),(-.64,1.54,-.58),(-.57,1.82,-1.81,.81),(-.42,1.82,-2.29,.56)],
                 (.57,.57),BARK,side=(1,0,0))
        else:
            tube(m,[(.85,-.37,1.74,1.15),(.48,.33,1.54,1.28),(-.12,1.17,1.42,1.19),(-.72,1.73,1.12),
                (-1.23,1.84,.87,.96),(-1.53,1.76,.39,.87),(-1.57,1.68,-.08,.56)],(.552,.561),BARK,side=(0,0,1))
            tube(m,[(.61,.12,2.09),(-.06,.96,2.02),(-.74,1.67,1.68,.74)],(.062,.066),LIP,side=(0,0,1),n=5)
        for j in range(3):
            m.box(1.81,-.64+j*.54,.33,.132,1.73,BRASS if j==1 else RUSSET,1.0,bv=.033)
    # Archery glove in a split-finger draw. The nock is the local origin, resting in the
    # gap between index and middle fingers. The string runs through three hooked fingertips.
    for state in ('draw','loose'):
        m.part(state)
        opened=state=='loose'
        shell(m,[(.62,.39,-.66,1.18,3.04,.41),(1.54,.48,-.77,1.49,3.64,.38),
                 (2.31,.37,-.92,1.79,3.39,.51),(3.61,.39,-1.02,2.08,2.84,.49),
                 (4.39,.29,-.92,2.32,2.31,.47)],DARK)
        for j in range(4):
            y=(.74,-.71,-1.63,-2.46)[j]
            r=(.49,.47,.44,.371)[j]
            if j<3:
                pts=[(.57,y,1.51),(.46,y,.79),(.03,y,.44),(-.49,y,.22),(-.44,y,-.26),
                     (-.04,y,-.48,.93),(.34,y,-.34,.72)]
                if opened:pts=[(.57,y,1.51),(.36,y,.61),(.01,y,-.17),(-.34,y,-.79),(-.39,y,-1.72+j*.24,.89)]
                tube(m,pts,(r,r*.94),BARK if j==0 else HIDE)
                tube(m,[(.96,y,1.49),(.93,y,.93),(.78,y,.52,.79)],(.274,.166),RUSSET)
                m.box(.86,y,.34,.65,.56,0x896044,.66,bv=.089)
            else:
                tube(m,[(.64,y,2.11),(.63,y,1.47),(.39,y,.81),(-.11,y,.67),(-.51,y,.95,.77)],(r,r),HIDE)
        # Thumb folded against the side of the palm, clear of the fletching and string.
        tube(m,[(.19,-.88,3.14),(-.32,-.22,2.72),(-.56,.36,2.21),(-.47,.74,1.66),(-.28,.78,1.17,.77)],
             (.56,.58),BARK,side=(1,0,0))
        for k in range(3):m.box(1.34,-1.61+k*.76,.18,.23,1.67,BRASS if k==1 else LIP,2.24,bv=.04)
        m.box(1.24,-.91,.37,1.84,.58,LINING,3.1,bv=.09)
        m.box(1.39,-.91,.21,.76,.44,BRASS,3.03,e=3,bv=.049)
    # Open palm supports the solar sphere. Palm normal +Y, fingertips towards -Z.
    m.part('open')
    shell(m,[(-1.44,0,0,3.32,1.01,.31),(-.84,0,0,3.87,1.27,.28),(.97,0,0,3.49,1.44,.28),
             (1.91,0,0,3.02,1.79,.36),(2.37,0,0,2.43,2.11,.42)],HIDE)
    for j in range(4):
        x=(j-1.5)*.929;d=(3.47,3.85,3.62,3.18)[j]
        tube(m,[(x,0,-.96),(x*1.04,.07,-1.73),(x*1.13,.43,-d+.33),(x*1.15,.84,-d), (x*1.09,1.43,-d-.13,.7)],(.44,.49),BARK,side=(1,0,0))
    tube(m,[(-1.16,0,1.12),(-1.95,.11,.41),(-2.51,.63,-.19),(-2.54,1.44,-.64,.85),(-2.46,1.85,-.8,.58)],(.56,.54),BARK,side=(1,0,0))
    m.box(.12,.67,2.39,.16,2.08,0x483537,-.19,bv=.061)
    return m.encode()
