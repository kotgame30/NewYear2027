"""Distribution boxes, instruments, work lights and cable fittings."""
from power_forms import Form


def north_box(m):
    b=m.box
    m.bed()
    b(1.7,2.52,3.04,14.3,14,14.28,"shell",east="vents",west="vents",south="cool")
    for x in (1.09,13.43):
        for z in (2.43,12.78):
            b(x,2.5,z,x+1.48,14.62,z+1.55,"steel")
            b(x-.28,12.96,z-.19,x+1.75,14.83,z+1.74,"pad",north="pin")
    b(2.31,9.23,2.69,7.88,14.08,3.21,"shell",north="n3")
    b(7.98,9.29,2.74,13.58,14,3.34,"shell",north="vents")
    b(2.04,3.12,1.87,13.96,9.34,3.51,"pad")
    b(2.36,3.36,1.54,13.64,9.04,2.05,"rubber")
    b(1.83,9.04,1.12,14.16,9.67,3.24,"steel")
    m.status(6.88,10.48,2.21,2.29)
    for i,x in enumerate((4.35,8,11.65)):
        b(x-.85,4.02,1.27,x+.85,6.6,1.86,"steel")
        b(x-.84,7.08,1.29,x+.84,8.48,1.77,"dead")
        m.part("lever"+str(i))
        b(x-.49,4.47,.73,x+.49,6.44,1.47,"edge",angle=-22.5,axis="x")
        b(x-.73,5.81,.18,x+.73,6.81,1.09,"pale")
        m.part("pilot"+str(i))
        b(x-.86,7.08,1.22,x+.86,8.48,1.37,"yellow",bright=14)
        m.part("body")


def banana_box(m):
    b=m.box
    # The upper contact is behind the three glove toggles, not inside a hand.
    b(.96,.04,1.81,15.04,2.39,14.6,"blue",north="stitch")
    m.chamfer(1.29,1.67,2.62,14.71,11.36,14.56,"accent",1.01,"stitch")
    b(4.84,10.78,4.98,11.16,13.41,11.28,"rubber")
    b(2.61,4.25,1.61,13.39,10.73,3.34,"shell")
    for x in (1.58,12.86):
        b(x,1.61,1.31,x+1.53,4.49,3.94,"steel",north="latch")
    m.status(6.81,1.16,1.13,2.38)
    for i,x in enumerate((3.41,8,12.59)):
        m.disc(x,7.05,2.21,.57,2.36,"goggle","edge",7)
        b(x-.63,9.56,2.21,x+.63,12.49,3.99,"shell")
        m.part("lever"+str(i))
        b(x-1.11,11.5,1.73,x+1.11,12.36,3.81,"rubber")
        b(x-1.38,12.28,1.24,x+1.38,13.96,3.14,"pad")
        b(x-1.69,12.89,1.47,x-1.06,14.02,3.19,"rubber")
        for j in range(3):
            u=x-1.29+.91*j
            b(u,13.9,1.3,u+.74,15.62-.37*abs(j-1),3.12,"pad")
        m.part("pilot"+str(i))
        b(x-.71,6.34,.42,x+.71,7.76,.66,"yellow",bright=14)
        m.part("body")


def inator_box(m):
    b=m.box
    m.bed()
    m.chamfer(3.21,2.86,3.44,12.79,13.05,14.75,"shell",1.03,"vents")
    b(5.43,12.75,4.86,10.58,14.33,10.76,"steel")
    m.disc(8,7.44,3.79,1.73,4.93,"dial","pale")
    m.part("act")
    b(7.43,6.86,1.13,8.57,10.16,1.91,"shell")
    m.disc(8,7.44,1.21,.72,1.76,"pin","steel",5)
    m.part("body")
    m.status(6.9,2.02,1.04,2.2,1.6)
    for i,(x,y) in enumerate(((2.38,7.51),(8,13.54),(13.62,7.51))):
        b(x-1.54,y-1.54,2.08,x+1.54,y+1.54,4.84,"pale")
        b(x-1.26,y-1.26,1.54,x+1.26,y+1.26,2.1,"steel")
        b(x-.72,y-.72,1.41,x+.72,y+.72,1.72,"dead")
        m.part("lever"+str(i))
        b(x-1.29,y-1.42,.97,x+1.29,y-1.03,1.6,"lilac")
        m.part("pilot"+str(i))
        b(x-.74,y-.74,1.26,x+.74,y+.74,1.55,"gem",bright=14)
        m.part("body")


def north_meter(m):
    b=m.box
    m.chamfer(.68,.57,11.65,15.32,14.77,14.77,"shell",1)
    for x in (.12,13.7):
        for y in (.16,12.82):
            b(x,y,11.4,x+2.18,y+2.25,15.51,"steel",north="pin")
    b(1.71,7.16,11.07,7.48,12.97,11.79,"shell",north="n4")
    b(7.76,6.68,11.06,14.37,13.96,11.91,"rubber")
    m.status(8.17,8.49,10.85,5.79,5.17,True)
    m.bars([(8.17+.59*i,7.16,10.85,.49,.93) for i in range(10)],"yellow")
    b(1.73,1.64,11.02,10.54,5.91,12.08,"pad")
    for x in (2.48,5.19,7.9):
        b(x,2.54,10.39,x+1.45,4.59,11.52,"pale",axis="x",angle=-22.5)
    b(11.13,1.43,10.97,14.47,6.24,11.91,"steel")
    m.part("act").box(11.84,2.39,10.35,13.76,5.36,11.02,"knob")
    m.part("body")
    b(6.32,14.57,12.58,9.68,15.26,14.34,"steel")
    b(6.98,15.21,12.8,9.02,15.94,14.13,"yellow")
    for y in (1.74,12.47):
        b(2,y,14.66,14,y+1.31,15.58,"steel",south="pin")


def banana_meter(m):
    b=m.box
    m.chamfer(.61,.47,11.92,15.39,14.27,14.73,"accent",1.21,"stitch")
    b(1.4,8.8,11.54,14.6,14.48,14.02,"shell")
    for x in (4.39,11.61):
        m.disc(x,10.32,3.55,10.73,12.47,"inside","edge")
    m.status(9.43,8.28,10.56,4.36,4.19,True)
    m.bars([(2.18+(i//2)*.91,8.79+.98*(i%2),10.59,.77,.84+(i//2)*.31*(i%2))
            for i in range(10)],"yellow")
    m.part("act").box(2.26,11.24,10.44,6.52,12.27,10.71,"edge")
    m.part("body")
    b(4.61,13.88,11.91,11.39,15.43,14.41,"pad")
    for i in range(3):
        b(5.61+1.91*i,14.31,11.73,6.64+1.91*i,15.06,12.13,"hot")
    b(7.01,1.47,11.46,13.72,6.54,12.11,"blue",north="tag")
    for x in (2.06,4.78):
        b(x,3.72,11.1,x+.92,6.52,12.83,"edge")
    b(2.9,2.51,10.26,4.93,5.04,11.78,"rubber")
    b(2.39,1.66,10.02,5.41,3.07,11.71,"pad")
    for x in (.12,14.02):
        b(x,9.08,11.47,x+1.84,11.51,14.58,"shell")


def inator_meter(m):
    b=m.box
    m.chamfer(.63,.39,11.84,15.37,14.88,14.81,"shell",1.07)
    b(9.1,12.73,11.47,15.03,15.64,13.04,"steel")
    for x in (9.94,11.47,13):
        b(x,13.73,11.21,x+1.25,15.18,11.76,"gem")
    m.gauge(5.83,10.36,10.94,4.72)
    b(11.28,6.87,11.29,14.7,13.14,12.24,"rubber")
    m.bars([(11.86+1.27*(i%2),7.51+(i//2)*1.02,11.06,1.01,.87) for i in range(10)],"gem")
    b(1.32,1.07,11.34,8.22,6.7,12.14,"pale")
    # The lower relay window and the gauge rim must leave all three nodes
    # of the live network schematic visible, even with the selector raised.
    m.status(1.71,1.52,11.03,5.21,3.98,True)
    b(9.54,1.63,11.28,14.78,6.06,12.07,"rubber")
    b(10.47,2.41,10.56,13.88,5.19,11.47,"knob",axis="x",angle=22.5)
    m.guard(9.29,1.51,10.19,5.74,4.47)
    b(.18,5.14,12.12,1.12,12.79,13.86,"cyan")
    for y in (5,10.62):
        b(.13,y,11.88,1.74,y+1,14.29,"pale")


def side_light(m):
    """Fixed louvres and replaceable illuminated faces. The lantern can point
    up or down. Give all four edges a readable state even at eye height.
    The same full-bright insert can turn red on an evacuation. No extra light
    source, render pass, clock or block state is needed."""
    # Local x and y about the socket. Only the two external faces are baked
    # per pair. All glass planes sit outside the shell, behind the grille.
    def sides(axis,edge,a,b,z,Z,mat,part="body"):
        sides=dict(east=mat,west=mat) if axis else dict(up=mat,down=mat)
        corners=(edge,a,z,16-edge,b,Z) if axis else (a,edge,z,b,16-edge,Z)
        m.part(part).box(*corners,None,bright=15 if part=="fire" else 0,**sides)
    def frame(axis,edge,a,b,z,Z,mat):
        # The thin die-cast rim intersects the existing metalwork. Its inner
        # plane lies below the glass, which is not coplanar with any trim.
        for high in (0,1):
            lo,hi=(edge,edge+.56) if not high else (16-edge-.56,16-edge)
            box=(lo,a,z,hi,b,Z) if axis else (a,lo,z,b,hi,Z)
            m.part("body").box(*box,mat)
    for axis in (True,False):
        def pane(edge,a,b,z,Z,color="bulb"):
            sides(axis,edge,a,b,z,Z,"dead")
            sides(axis,edge-.054,a+.055,b-.055,z+.055,Z-.055,color,"fire")
        if m.series=="standard":
            # Cast-iron cage with three warm frosted panes and two brass locks.
            edge=1.49 if axis else 1.41
            frame(axis,edge,3.54,12.46,7.56,13.43,"steel")
            for a,b in ((3.91,6.32),(6.68,9.32),(9.68,12.09)):
                pane(edge-.079,a,b,8.07,12.89)
            for a in (3.77,11.44):
                sides(axis,edge-.17,a,a+.79,7.63,8.04,"copper")
        elif m.series=="despicable":
            # A row of twin portholes on a dark strap. The lens rims remain
            # visible when unpowered, unlike a painted yellow indicator.
            edge=1.12 if axis else 1.34
            frame(axis,edge,4.52,11.49,7.18,13.06,"rubber")
            for c in (6.34,9.66):
                sides(axis,edge-.036,c-1.6,c+1.6,8.43,11.63,"bevel")
                pane(edge-.089,c-1.03,c+1.03,8.97,11.09,"yellow")
            sides(axis,edge-.042,6.18,9.82,12.02,12.68,"edge")
            sides(axis,edge-.043,7.37,8.63,11.79,12.71,"blue")
        else:
            # Thin turquoise tubes with violet clamps over the white side fins.
            edge=1.49 if axis else 1.92
            z,Z=(4.34,11.11) if axis else (4.28,12.26)
            frame(axis,edge,4.36,11.64,z,Z,"lilac")
            for a in (4.89,7.28,9.67):
                pane(edge-.09,a,a+1.44,z+.58,Z-.58,"cell")
                sides(axis,edge-.173,a-.17,a+1.61,z+.41,z+1.15,"steel")
                sides(axis,edge-.176,a-.17,a+1.61,Z-1.15,Z-.41,"steel")
    m.part("body")


def north_light(m):
    b=m.box
    m.chamfer(1.71,1.62,6.82,14.29,14.38,14.43,"shell",1.72,"vents")
    b(2.05,2.84,4.98,13.95,13.16,7.19,"pad")
    b(2.72,3.43,3.81,13.28,12.57,5.33,"edge")
    b(3.19,3.86,3.51,12.81,12.14,4.46,"dead")
    m.part("fire").box(3.21,3.88,3.38,12.79,12.12,3.66,"bulb",bright=15)
    m.part("body")
    for x in (4.16,7.78,11.4):
        b(x,3.23,2.97,x+.44,12.77,3.51,"steel")
    for y in (3.17,7.77,12.41):
        b(2.61,y,2.67,13.39,y+.41,3.43,"steel")
    b(1.17,12.76,2.22,14.83,13.64,7.33,"shell",up="stripe")
    m.status(6.97,1.36,4.61,2.06,1.66)


def banana_light(m):
    b=m.box
    m.chamfer(1.31,2.42,6.33,14.69,13.82,14.36,"shell",2.01)
    b(2.21,1.61,5.73,13.79,4.09,14.1,"accent",north="stitch")
    b(1.18,6.92,5.86,14.82,10.78,13.01,"rubber")
    m.disc(8,8.81,5.61,3.05,7.49,"inside","edge",11)
    m.disc(8,8.81,3.67,2.76,3.12,"dead","steel",9)
    m.part("fire").disc(8,8.81,3.69,2.64,2.92,"bulb","pale",9,15)
    m.part("body")
    m.status(6.94,1.43,5.21,2.12,1.57)


def inator_light(m):
    b=m.box
    m.chamfer(2.47,2.04,10.14,13.53,13.96,14.61,"shell",1.4)
    for x in (2.02,11.94):
        b(x,4.02,4.35,x+2.04,11.96,11.29,"pale")
        for y in (4.16,7.62,11.08):
            b(x-.43,y,4.01,x+2.47,y+.73,7.47,"cyan")
    m.chamfer(4.34,3.33,3.73,11.66,12.67,10.73,"dead",1.02)
    m.part("fire").chamfer(4.27,3.21,3.61,11.73,12.79,10.85,"bulb",1.02)
    m.part("body")
    for y in (2.91,12.32):
        b(3.89,y,2.81,12.11,y+1.47,11.35,"shell")
        b(5.21,y+.27,2.56,10.79,y+1.17,3.47,"lilac")
    m.status(6.99,2.02,2.21,2.02,1.8)


def equipment(series,kind):
    index=("standard","despicable","phineas").index(series)
    m=Form(series,kind)
    dict(distributor=(north_box,banana_box,inator_box),meter=(north_meter,banana_meter,inator_meter),
         lamp=(north_light,banana_light,inator_light))[kind][index](m)
    if kind=="lamp":side_light(m)
    m.part("body").ports()
    return m


def cable(series):
    m=Form(series,"cable")
    b=m.box
    # Each exposed side has a local, non-numeric continuity window.
    if series=="standard":
        b(5.01,5.01,5.01,10.99,10.99,10.99,"rubber",west="rib",east="rib")
    elif series=="despicable":
        m.chamfer(5,5,5.12,11,11,10.88,"shell",.5)
        b(5.35,5.39,5.06,10.65,10.61,10.94,"accent",up="clip",down="clip")
    else:
        m.chamfer(5.11,5.11,5.18,10.89,10.89,10.82,"lilac",.55)
        b(5.23,5.03,5.26,10.77,10.97,10.74,"cyan")
    for line in ("cold","live","low"):
        m.part("hub_"+line)
        # A tiny enamel inspection lamp faces each adjacent block.
        # A solid slit, two dark contacts, or an amber warning triangle are readable without hue.
        def windows(start,end,lo,hi,mat,glow=0):
            b(start,lo,4.97,end,hi,11.03,None,north=mat,south=mat,bright=glow)
            b(4.97,lo,start,11.03,hi,end,None,east=mat,west=mat,bright=glow)
            b(start,4.97,lo,end,11.03,hi,None,up=mat,down=mat,bright=glow)
        if line=="low":
            windows(6.78,9.22,6.78,9.22,"low",11)
        elif line=="cold":
            windows(6.59,7.66,7.37,8.63,"latch")
            windows(8.34,9.41,7.37,8.63,"latch")
        else:
            windows(6.61,9.39,7.39,8.61,"leaf",12)
    m.part("band")
    b(5.1,5.6,4.92,10.9,6.66,11.08,None,north="hazard",south="hazard")
    b(4.92,5.6,5.1,11.08,6.66,10.9,None,east="hazard",west="hazard")
    b(5.6,4.92,5.1,6.66,11.08,10.9,None,up="hazard",down="hazard")
    m.part("arm")
    if series=="standard":
        b(6,6,.86,10,10,5.32,"rubber",north=None,south=None)
        b(5.7,5.7,.03,10.3,10.3,.96,"copper",north="socket")
        b(5.9,5.9,4.06,10.1,10.1,4.54,"edge",south=None)
    elif series=="despicable":
        b(6.24,6.24,1.11,9.76,9.76,5.45,"rubber",north=None,south=None)
        for z in (2.68,3.67,4.66):
            b(5.83,5.83,z,10.17,10.17,z+.52,"pad")
        b(5.45,5.45,.03,10.55,10.55,.59,"shell",north="socket")
        b(5.07,5.07,.59,10.93,10.93,1.16,"edge")
        b(5.28,5.28,1.16,10.72,10.72,2.43,"accent",east="clip",west="clip",up="stitch",down="stitch")
    else:
        b(6.01,6.01,.83,9.99,9.99,5.4,"lilac",south=None)
        b(5.75,5.75,3.41,10.25,10.25,4.04,"cell")
        b(5.61,5.61,.03,10.39,10.39,1.04,"rubber",north="socket")
        b(5.32,5.32,.68,10.68,10.68,1.45,"gem")
        b(5.04,5.04,1.45,10.96,10.96,2.33,"seal")
    return m
