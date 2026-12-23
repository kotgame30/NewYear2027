"""Field power. Each physical kit has a common foot and three distinct assemblies."""
from power_forms import Form
from power_machines import machinery

AUX = ("turbo","wind","solar","crank","cell","bank")


def supercharge(series):
    m = machinery(series,"generator")
    m.kind = "turbo"
    b = m.part("body").box
    # Extra induction chamber, external pressure bleeders and armoured rails.
    if series=="standard":
        for x in (4,8,12,16):
            b(x,13.2,3,x+2.6,15.95,12,"steel",north="grille",up="cool")
            b(x+.35,12.7,1.15,x+2.25,15.26,3,"copper")
        b(.14,14.4,1.22,30.77,15.5,2,"pale",north="stripe")
        b(20,12.31,.1,29,14.4,1.56,"steel",north="hazard")
    elif series=="despicable":
        for x in (2,25):
            b(x,4.2,11,x+4.9,14.5,15,"blue",up="drumcap")
            b(x+.76,14.5,11.73,x+4.12,15.88,14.3,"knob")
            for y in (5,11.6):
                b(x-.3,y,10.6,x+5.23,y+1.3,15.56,"pale",south="hazard")
        b(.3,1.23,.25,31.7,3.54,1.12,"blue",north="stitch")
        m.plaque(23.4,1.42,.09,6,1.98,"warning")
    else:
        for x in (1,27):
            b(x,3.8,9,x+3.8,14.7,14.7,"lilac",south="coil")
            b(x+.77,4.2,8.5,x+3.07,15.99,13.3,"cyan",up="gem")
            for y in (5,7.4,9.8,12.2):
                b(x-.4,y,8.18,x+4.24,y+.72,15,"pale")
        b(3,14.7,11,29,15.8,12.18,"cyan")
    return m


def mount(m, top=4):
    b = m.box
    b(1.45,.52,2,14.55,top,14.25,"steel",south="vents")
    for x in (1.3,11.5):
        b(x,0,1.23,x+3.2,1.24,14.75,"pad")
        b(x+.36,1.23,1.12,x+2.79,1.67,14.9,"pale")


def face(m,x,y,z,r):
    m.disc(x,y,r,z+.12,z+.92,"goggle","pale",7)
    m.part("act").disc(x,y,r*.31,z,z+.23,"pin","rubber",4)
    m.part("body")


def wind(m):
    m.h = 32
    b = m.box
    mount(m)
    m.chamfer(1.7,2.52,2,14.3,13,14,"shell",1.3,"front")
    m.status(6.6,6.6,1.27,2.8)
    b(3,12.88,3,13,15,13,"steel",north="hazard")
    # Top assembly is relative to the second storey. Axis x=8 z=8.
    b(6.1,14.7,6.1,9.9,32,9.9,"pale")
    for y in (16,22,28):
        b(5.2,y,5.2,10.8,y+1.6,10.8,"edge")
    for x in (4.38,10.2):
        b(x,14,7.3,x+1.51,30.4,8.7,"steel" if m.series!="phineas" else "cyan")
    m.part("tower")
    b(6,0,6,10,19,10,"pale")
    for y in (0,7,14):
        b(5.33,y,5.33,10.67,y+1.52,10.67,"shell",north="stripe")
    b(4,15,4,12,18,12,"steel",north="vents",south="grille")
    b(7,18,7,9,30,9,"edge")
    m.part("act")
    # Vertical axis wind turbines, 3 independent blade profiles.
    if m.series=="standard":
        for y in (18,29):
            b(1,y,7.54,15,y+.61,8.46,"edge")
            b(7.54,y,1,8.46,y+.61,15,"edge")
        for a in range(4):
            for y,Y,mat in ((17.2,19,"knob"),(19,28.5,"pale"),(28.5,30.4,"knob")):
                if a<2:
                    x,z = ((.22,6.52),(14.6,7.1))[a]
                    b(x,y,z,x+1.18,Y,z+2.36,mat,angle=22.5,axis="y")
                else:
                    x,z = ((7.1,.22),(6.52,14.6))[a-2]
                    b(x,y,z,x+2.36,Y,z+1.18,mat,angle=22.5,axis="y")
        b(6.8,29.4,6.8,9.2,31.5,9.2,"knob")
    elif m.series=="despicable":
        b(1.15,23,7.1,14.85,24.5,8.9,"blue")
        b(7.1,24.6,1.15,8.9,26.1,14.85,"blue")
        for x,z in ((.22,5.34),(10.97,5.93),(5.5,.3),(5.91,10.96)):
            b(x+.4,19,z+.4,x+4.4,28.5,z+4.4,"shell",north="goggle",south="goggle")
            b(x,19.5,z,x+4.8,21.13,z+4.8,"blue")
            b(x+.45,28.5,z+.45,x+4.35,29.46,z+4.35,"rubber",up="drumcap")
        b(6.9,29.8,6.9,9.1,31.85,9.1,"hot")
    else:
        for j in range(5):
            x=abs(2-j)*1.32
            b(x+.2,18+j*2.35,6.21,6.5+x*.34,20.36+j*2.35,8.05,"lilac",north="coil")
            b(9.5-x*.34,18+j*2.35,7.95,15.8-x,20.36+j*2.35,9.79,"cyan",south="coil")
        b(4,22,7,12,25,9,"shell",north="gem")
        b(6.6,28,6.6,9.4,31.89,9.4,"cyan",up="gem")
    m.part("body")

def solar(m):
    b = m.box
    mount(m)
    b(2.5,2.1,2.23,13.5,7.23,13.77,"shell",north="grille")
    b(6,7.2,6,10,12,10,"copper")
    m.status(6.7,3.55,1.66,2.6)
    m.part("act")
    if m.series=="standard":
        b(.12,11.44,.12,15.88,12.35,15.88,"edge")
        for i in range(3):
            for j in range(3):
                x,z=.47+i*5.07,.47+j*5.07
                b(x,12.35,z,x+4.74,12.99,z+4.74,"steel",up="glass")
    elif m.series=="despicable":
        b(1.7,10.96,2,14.3,12.28,14,"shell",north="hazard")
        for x in (.12,8.07):
            b(x,12.01,2.25,x+7.82,13.02,13.75,"rubber",up="goggle")
            b(x+.56,13.02,4,x+7.26,13.38,12,"blue",up="cell")
        for z in (.3,14):
            b(3.2,12,z,12.8,13.4,z+1.6,"shell")
    else:
        for i in range(5):
            x=.24+i*3.13
            inset=abs(2-i)*1.5
            b(x,11.04,.56+inset,x+2.9,12.77,15.44-inset,"lilac",up="glass")
            b(x+.15,12.77,.67+inset,x+2.75,13.04,1.11+inset,"cyan")
        b(6.55,12.87,6.55,9.45,14.11,9.45,"steel",up="gem")
    m.part("body")


def crank(m):
    b=m.box
    mount(m)
    if m.series=="standard":
        m.chamfer(1.6,2.4,3.5,14.4,12.2,13.6,"shell",1.3,"cool")
        m.handle(4.5,12,7,7)
        m.disc(8,7.3,4,2.5,3.76,"fly","pale")
    elif m.series=="despicable":
        m.chamfer(1.84,2.2,3.13,14.16,14.3,14.77,"shell",1.97,"yellow")
        b(1.45,4.41,3,14.55,7.28,14.9,"blue",south="stitch")
        m.disc(8,7.3,4.68,2.27,3.69,"goggle","pale")
        b(6.28,14,7,9.72,15.24,10.5,"knob")
    else:
        b(2,2.3,3.33,14,6,13.7,"lilac",north="vents")
        for x in (2,10.62):
            b(x,5.93,6,x+3.38,14.7,10,"cyan",north="coil")
            b(x-.31,12.87,5.33,x+3.69,14.5,10.63,"pale")
        m.disc(8,7.3,4.64,2.32,7.24,"socket","shell")
    m.part("act")
    b(7.05,6.35,1.5,8.95,8.25,2.71,"edge",north="pin")
    b(7.42,7.48,1.73,8.58,11.22,2.21,"copper")
    b(7.18,10,.06,8.82,11.6,1.95,"knob")
    m.part("body")
    m.status(1.99,2.01,.92,1.78)
    m.bars([(4.28+i*.74,2.09,.84,.59,1.06) for i in range(10)],"live")


def cell(m):
    mount(m)
    b=m.box
    if m.series=="standard":
        m.chamfer(1.32,1.71,2,14.68,12.84,14,"shell",1.2,"hatch")
        m.handle(4.46,12.81,7,7)
        m.plaque(3.55,8.6,1.74,8.88,2.96,"stripe")
        m.part("act").box(5.77,6.1,1.13,10.23,8.27,1.91,"knob",north="rib")
        m.part("body")
    elif m.series=="despicable":
        m.chamfer(1.18,1.8,2.44,14.82,14.13,13.56,"shell",2.4,"yellow")
        b(1,2.4,1.55,15,5.83,14.45,"blue",north="stitch")
        face(m,6.45,9.53,1.24,3.19)
        m.disc(11.73,9.17,2,1.38,2.51,"drumcap")
        b(5,14,6,11,15,10,"rubber")
    else:
        b(1.28,1.69,2.3,14.72,12.28,13.7,"shell",north="grille")
        b(4,12.21,4,12,14.12,12,"cyan",up="coil")
        b(6,14,6,10,15.97,10,"pale",up="gem")
        m.gauge(8,8.5,1.72,3.41)
    m.status(1.62,2.51,1.23,1.93)
    m.bars([(4.22+i*.93,2.58,1.16,.81,1.82) for i in range(10)],"live")


def bank(m):
    m.w=m.h=32
    m.bed()
    b=m.box
    b(1,2.34,2,31,29.3,14,"steel",south="back")
    for x in (.33,28.82):
        b(x,2,1.22,x+2.85,30.77,14.78,"shell",north="tread")
    b(.36,29,.72,31.64,31.69,15,"shell",north="stripe",up="cool")
    b(3.25,3,1.18,28.75,10,2.36,"rubber",north="vents")
    m.status(4.17,5.1,.69,3.69)
    m.bars([(9+i*1.86,5.17,.67,1.61,3.53) for i in range(10)],"live")
    if m.series=="standard":
        for i in range(3):
            for j in range(3):
                x,y=3.36+8.57*i,10.36+6.32*j
                b(x,y,.76,x+8.12,y+5.88,3.42,"shell",north="hatch")
                b(x+1.23,y+3,.27,x+6.89,y+4.16,.91,"pale",north="rib")
                m.fasten(x+.41,y+.46,.55,.69)
        m.part("act").box(4.32,3.44,.14,7.72,4.92,1.26,"knob",north="rib")
    elif m.series=="despicable":
        for i,x in enumerate((3.41,16.3)):
            m.chamfer(x,10.5,1.47,x+12.48,28.4,6.12,"shell",2,"yellow")
            b(x,11.15,.82,x+12.48,15.36,2,"blue",north="stitch")
            b(x,20.56,.95,x+12.48,23.05,1.62,"rubber")
            if i==0: face(m,x+6.24,21.82,.15,4.66)
            else:
                for u in (3.18,9.3): face(m,x+u,21.82,.15,3.04)
            b(x+4,16,.91,x+8.21,16.71,1.53,"rubber")
    else:
        for x in (3.71,22.17):
            b(x,10.43,1.33,x+6.12,28.22,3.48,"cyan",north="cell")
            for y in (11,15,23,26):
                b(x-.23,y,.73,x+6.35,y+1.04,3.72,"lilac")
        m.gauge(16,22,1.12,5.32)
        m.plaque(11.5,11,.83,9,4.87,"coil")
    m.part("body")


def auxiliary(series,kind):
    if kind=="turbo": return supercharge(series)
    m=Form(series,kind)
    dict(wind=wind,solar=solar,crank=crank,cell=cell,bank=bank)[kind](m)
    for side in ("rear","left","down") + (() if kind=="bank" else ("right",)):
        m.port(side,"both" if kind in ("cell","bank") else "outlet")
    return m
