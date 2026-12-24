"""Six original engine and storage assemblies. Pivots match PowerRenderer."""
from power_forms import Form


def north_engine(m):
    b=m.box
    m.bed()
    # Long rails, welded cage and a fuel bin with the serial stencil.
    for z in (1.43,12.95):
        b(.6,2.95,z,31.4,4.14,z+1.47,"steel")
        b(.85,13.07,z+.13,31.25,14.4,z+1.41,"steel")
        for x in (.7,11.86,29.7):
            b(x,3.83,z-.04,x+1.55,13.69,z+1.61,"steel")
            for y in (3.15,12.53):
                b(x-.2,y,z-.18,x+1.75,y+1.78,z+1.72,"pad",north="pin",south="pin")
    b(1.11,3.45,2.12,12.54,13.98,14.06,"shell",east="vents",south="vents")
    b(1.56,14,2.6,12.15,14.91,13.61,"shell",up="hatch")
    b(2.24,4.28,.97,11.87,12.92,2.36,"shell",north="n1")
    b(2.91,12.74,.61,11.14,13.68,2.51,"edge")
    for x in (2.24,10.15):
        b(x,12.21,.41,x+1.39,13.76,1.53,"steel",north="pin")
    b(4,14.88,4,9,15.46,9,"pad")
    b(5.58,13.38,.68,8.54,15.78,3.8,"rubber")
    m.part("fire").box(5.2,15.4,5.1,7.8,16,7.9,"yellow",bright=14)
    m.part("body")
    m.status(5.84,13.63,.43,2.4,2.03)
    b(13.71,4.15,6.16,29.52,10.87,13.35,"pad",south="cool")
    # Two opposed pistons share a moving crosshead, visible through the cage.
    for i,x in enumerate((14.31,17.4)):
        b(x,4.21,3.57,x+2.3,8.35,7.68,"steel",north="cool")
        b(x+.51,8.3,4,x+1.81,10.2,6.81,"edge")
        b(x,11.19,3.43,x+2.34,12.49,7.93,"steel")
        m.part("act").box(x-.11,9.04,3.52,x+2.45,10.67,7.15,"edge",north="latch")
        m.part("body")
    b(14,7.26,9.4,28.17,12.82,13.1,"steel",up="cool")
    b(14.5,4.15,13,28.7,11.72,14.73,"shell",south="vents")
    # Flywheel, axle and offset balancing weight. The rim rotates about (25,8.58).
    m.disc(25,8.58,4.59,4.25,7.37,"inside","rubber")
    m.part("rotor")
    m.disc(25,8.58,4.33,2.68,4.61,"fly","edge",11)
    b(24.55,5.11,2.35,25.45,11.97,2.73,"steel")
    b(23.95,10.68,2.16,26.05,11.89,2.43,"hot")
    m.disc(25,8.58,1.33,1.71,2.69,"pin","steel",5)
    m.part("body")
    b(13.26,5.19,1.41,29.78,5.88,2.18,"steel")
    for x in (15,18,21):
        b(x,3.79,1.46,x+.55,5.44,2.23,"steel")
    b(25.71,13.6,8.15,29.41,15.91,12.44,"pad",north="cool",up="mesh",west="cool")
    b(15.96,12.55,3.3,19.03,14.55,12.5,"steel",up="mesh")


def banana_engine(m):
    b=m.box
    for x in (2.62,24.38):
        # Four rubber-soled blue boots. Offset toes at the front.
        for z in (.9,10.37):
            b(x,0,z,x+5,1.15,z+4.57,"rubber")
            b(x+.04,1.15,z+.08,x+4.96,2.28,z+4.46,"blue")
            b(x+.5,2.2,z+1.07,x+4.45,4.68,z+4.31,"accent")
    b(3.47,1.91,2.2,28.53,4.18,13.79,"accent",north="stitch",south="stitch")
    m.status(13.95,1.62,1.64,4.1,2.4)
    # Stepped barrel, not a reskinned rectangular crankcase.
    for x,X,y,Y,z,Z in ((.73,3.16,5.22,11.59,4.79,11.45),(2.03,5.37,4.14,12.74,3.66,12.68),
                         (3.71,17.79,3.36,13.55,2.56,13.56),(22.82,28.65,3.34,13.47,2.73,13.43),
                         (27.53,30.22,4.2,12.71,3.73,12.41),(29.32,31.04,5.3,11.84,5.1,11.13)):
        m.chamfer(x,y,z,X,Y,Z,"shell",.69)
    b(30.72,6.38,6.01,31.92,10.53,10.28,"rubber",west="pin")
    b(5.71,4.09,13.41,16.54,12.29,14.45,"steel",south="hatch")
    b(21.79,4.13,13.36,27.28,12.43,14.26,"steel",south="cool")
    b(17.5,4,3.37,23.18,12.94,12.86,"rubber")
    m.part("act")
    for i in range(4):
        m.chamfer(17.83+i*1.14,3.59,2.76,18.55+i*1.14,13.69,13.56,"pad",.19)
    m.part("body")
    m.handle(9.37,13.39,7.18,14.65,"rubber",1.82)
    # Brass inspection window with a free-spinning three-spoke impeller.
    m.disc(10.47,8.45,5.05,.87,3.38,"inside","edge",11)
    m.part("rotor")
    b(9.92,7.89,.44,11.02,12.14,.89,"hot")
    b(9.92,4.94,.45,11.02,8.46,.92,"hot",angle=45,pivot=(10.47,8.45,.8))
    b(9.92,4.94,.46,11.02,8.46,.94,"pale",angle=-45,pivot=(10.47,8.45,.8))
    m.disc(10.47,8.45,1.22,.11,.73,"pin","shell",5)
    m.part("body")
    # The loose pocket is the coal hopper.
    m.chamfer(18.23,4.23,1.45,27.56,10.52,3.22,"accent",.72,"tag")
    b(18.16,9.83,1.06,27.62,10.77,3.03,"blue")
    for x in (18.7,26.15):
        m.fasten(x,10.01,.81,.68)
    b(24.79,13.04,6.52,27.1,13.87,9.74,"rubber")
    m.part("fire").box(24.97,13.86,6.71,26.97,14.56,9.48,"yellow",bright=14)


def inator_engine(m):
    b=m.box
    m.bed()
    # Off-centre dynamo, three alternating ceramic bobbins, oversized guarded lever.
    m.chamfer(1.22,2.79,3.31,21.88,10.38,13.49,"shell",1.04)
    b(1.97,9.64,3.95,15.32,10.84,13.66,"pale")
    b(1.89,3.13,2.26,6.3,8.95,4.22,"shell",north="vents")
    b(2.15,4,12.26,17.95,10.97,14.47,"shell",south="back")
    for x in (2.81,6.51,10.21):
        b(x,10.84,6.56,x+2.79,11.59,9.41,"pale")
        b(x+.57,11.53,7.09,x+2.21,15.27,8.81,"cyan")
        for y in (11.57,13.17,14.76):
            b(x+.17,y,6.71,x+2.6,y+.54,9.26,"glass")
    m.part("fire")
    for x in (2.81,6.51,10.21):
        for y in (12.11,13.71):
            b(x+.45,y,6.96,x+2.33,y+1.04,8.93,"cell",bright=15)
    m.part("body")
    m.disc(11.62,6.35,3.5,2.31,4.03,"bevel","pale",9)
    m.part("rotor")
    for a in (0,45,-45):
        b(11.24,3.73,1.71,12,8.97,2.34,"copper",angle=a)
    m.disc(11.62,6.35,1.01,1.18,1.98,"pin","edge",5)
    m.part("body")
    for x in (7.07,15.03):
        b(x,3.18,1.62,x+1.14,9.68,4.79,"shell")
    b(7.6,3.11,.7,15.66,4.63,2.46,"pale")
    m.chamfer(16.48,2.86,3.14,30.77,14.49,14.41,"shell",1.46,"hatch")
    m.chamfer(19.31,10.79,4.11,29.06,15.1,13.4,"lilac",.73)
    b(20.64,4.55,2.27,29.06,13.32,5.45,"rubber",north="mesh")
    m.guard(20.02,5.56,.68,9.95,7.09)
    b(20.09,3.17,.54,30.08,5.49,3.96,"hot",north="hazard")
    m.part("starter")
    b(24.1,7.51,.85,25.9,12.1,1.92,"pale",north="rib")
    b(22.76,11.01,.54,27.24,13.07,1.67,"pad")
    b(22.92,11.12,.28,27.08,12.96,.79,"cyan",north="@40")
    for x in (22.65,26.83):
        b(x,10.91,.37,x+.52,13.17,1.64,"lilac")
    m.disc(25,8,1.5,.17,1.53,"pin","edge",7)
    m.part("body")
    m.status(16.73,6.35,2.53,2.95)
    b(29.98,5.1,5.22,31.63,10.81,12.27,"pale",west="cool")
    b(20.12,5.2,13.89,26.3,11.71,15.1,"steel",south="cool")


def north_battery(m):
    b=m.box
    m.bed()
    b(1.62,2.57,3.53,14.38,28.16,14.15,"shell",east="vents",west="n2",south="back")
    b(2.34,2.91,1.63,13.66,26.59,4.05,"rubber",north="mesh")
    for x in (.84,13.43):
        for z in (1.6,12.74):
            b(x,1.8,z,x+1.73,28.74,z+1.85,"steel")
            for y in (1.31,26.58):
                b(x-.2,y,z-.24,x+1.93,y+2.46,z+2.07,"pad",north="pin")
    for y in (3.46,11,18.54):
        b(2.71,y,1.02,13.31,y+6.84,4.11,"steel")
        b(3.07,y+.61,.73,12.94,y+6.32,1.31,"pad")
        b(3.63,y+1.84,.45,10.6,y+5.34,.83,"rubber")
        b(11.03,y+1.34,.23,12.5,y+5.84,1.1,"edge",north="latch")
        for x in (3.05,12.18):
            m.fasten(x,y+.22,.62,.65)
    coords=[(4.05+2.14*i,y+2.2,.32,1.78,2.71) for y in (3.46,11,18.54) for i in range(3)]
    m.bars(coords+[(6.63,26.21,.92,3.34,1.42)],"yellow")
    b(1.14,25.91,1.56,14.86,28.91,14.41,"shell",up="hatch")
    m.handle(3.03,28.69,6.51,9.94,"rubber",2.4)
    m.status(3.17,26.1,.95,2.31,2.02)
    b(11,26.33,.81,12.88,27.97,1.75,"rubber")
    m.part("act").box(11.32,26.57,.32,12.56,27.4,.95,"pale")
    m.part("body")


def banana_battery(m):
    b=m.box
    m.legs(height=1.28,finish="blue")
    b(.8,1.49,1.61,15.2,6.92,14.23,"accent",north="stitch",south="stitch")
    b(1.27,5.87,2.56,14.73,14.62,14.27,"blue",south="stitch")
    for x in (1.04,8.42):
        m.chamfer(x,7.04,3.47,x+6.53,26.33,13.73,"shell",1.08)
        b(x+.31,9.19,3.51,x+6.22,23.52,14.19,"shell")
        b(x+.15,5.76,1.94,x+6.37,21.67,4.63,"rubber")
        b(x+.3,25.29,3.74,x+6.21,27.9,13.49,"steel")
        b(x+.87,27.9,5.02,x+5.67,28.74,12.49,"pad")
    for x in (.82,7.41,13.96):
        b(x,5.72,1.4,x+1.22,22.58,3.28,"blue")
    b(1.78,20.72,1.33,14.22,26.28,3.82,"rubber")
    for i,x in enumerate((4.36,11.64)):
        m.disc(x,23.68,3.58,.44,3.88,"goggle" if i else "drumcap","edge")
    m.part("act").box(2.49,24.91,.16,6.23,25.55,.47,"rubber")
    m.part("body")
    m.handle(2.51,28.32,7.12,10.98,"shell",2.56)
    b(2.39,1.72,.97,13.61,6.67,2.11,"steel")
    m.status(5.96,2.33,.56,4.08,3.81)
    for x in (3.3,11.51):
        m.fasten(x,3.54,.75,1.19)
    m.bars([(2.28+6.52*(i%2),6.64+2.76*(i//2),1.71,4.84,2.32) for i in range(10)],"yellow")


def inator_battery(m):
    b=m.box
    m.bed()
    m.chamfer(1.26,2.91,3.04,14.76,13.09,14.31,"shell",1.05)
    b(1.21,9.11,2.94,14.79,10.53,14.37,"pale")
    m.chamfer(2.17,2.35,1.17,13.83,12.93,5.44,"shell",1.34)
    m.gauge(8,7.64,.52,4.83)
    # Glass cylinder with a stepped U-shaped return on the left.
    b(2.73,12.18,3.22,14.69,14.26,13.74,"shell")
    b(3.73,14.22,4.4,13.74,24.93,12.83,"glass")
    b(4.61,14.28,3.51,12.91,24.91,13.72,"glass")
    b(2.87,24.71,3.11,14.64,26.58,13.75,"shell")
    b(4.11,26.46,4.39,13.39,27.88,12.42,"lilac")
    b(6.18,27.84,6.07,11.44,30.12,10.78,"steel")
    b(5.11,30.12,5.23,12.39,31.89,11.73,"shell")
    b(.62,10.53,7.02,2.42,28.57,9.26,"cyan")
    b(1.19,27.83,7.07,7.36,29.62,9.21,"cyan")
    for y in (12.05,20.76,26.66):
        b(.12,y,6.54,2.91,y+.92,9.72,"pale")
    b(.23,12.64,5.22,3.04,18.65,9.52,"shell")
    m.status(.59,14.67,4.73,2.15)
    m.bars([(4.7,14.32+i*1.03,3.36,8.12,1.03) for i in range(10)],"cell",back=None,smooth=True)
    b(11.75,14.33,3.15,12.22,24.51,3.59,"cyan")


def machinery(series, kind):
    m=Form(series,kind)
    recipes={
        "standard":(north_engine,north_battery),
        "despicable":(banana_engine,banana_battery),
        "phineas":(inator_engine,inator_battery)
    }
    recipes[series][int(kind=="battery")](m)
    m.part("body").ports()
    return m
