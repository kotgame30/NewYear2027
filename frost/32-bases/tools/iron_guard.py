"""Shared cradles, four distinct work heads. No hidden or inventory-dependent parts in the baked model."""
from iron_captions import note
from iron_workshop import preview_worker


def plinth(m):
    b = m.box
    case = m.choose("olive","shell","ivory")
    trim = m.choose("brass","blue","copper")
    # Feet and four bolts transfer the load. Leave a recess under the bed for the FE seat.
    if m.crew:
        for x in (1.45,11.55):
            b(x,0,1.44,x+3,1.25,14.4,"blue",north="bearing",south="bolt")
        m.chamfer(1,1.22,1,15,3.54,14.15,"blue",.65,"blue")
        m.chamfer(1.48,2.38,1.29,14.52,4.35,13.69,"shell",.61,"shell")
        for x in (3.15,12.85):m.disc(x,2.31,.91,.85,1.31,"bolt","blue",5)
    elif m.lab:
        for x,z,w,h in ((1.2,1.3,4,12.6),(10.8,1.15,4,4.63),(11,9.9,3.5,4.12)):
            b(x,0,z,x+w,1.01,z+h,"rubber",north="bolt")
            b(x+.31,.88,z+.27,x+w-.31,2.21,z+h-.3,"copper")
        b(1.42,1.81,1.4,14.48,3.36,14.29,"shell",north="rib")
        b(1.25,3.34,1.86,14.72,4.06,13.86,"copper")
        b(2.31,4.04,2.48,13.69,4.42,13.51,"ivory")
        b(1.18,2.62,4.73,3.26,6.69,10.05,"shell",west="lab_coil")
        for z in (5,8.69):b(1.03,5.91,z,3.43,7.23,z+1.12,"copper",up="bolt")
        b(1.74,6.41,6.12,2.72,7.03,8.71,"cyan",west="glass")
    else:
        for x in (1.04,11.41):
            b(x,0,1.01,x+3.55,1.15,14.9,"rubber",north="tread")
            b(x+.11,1.13,1.32,x+3.44,2.09,14.62,"rifle",up="tread")
        b(1.26,1.86,1.12,14.74,3.44,14.39,"rifle",north="steel")
        b(1.54,3.41,1.42,14.46,4.09,14.08,"olive")
        for x in (1.96,12.32):
            for z in (1.83,11.96):
                b(x,4.07,z,x+1.72,4.43,z+1.73,"steel",up="bolt")
        b(1.03,2.42,4.31,2.83,5.45,10.51,"olive",west="expedition")
    b(5,0,5,11,2.44,11,"rubber",down="inlet")
    b(5.43,1.38,13.51,10.36,4.73,15.92,"steel",south="inlet")
    # Raised hard stops and etched traverse scale point forward even when disarmed.
    for x in (4.38,10.57):
        b(x,3.36,2.02,x+1.05,4.76 if m.kind=="squall" else 5.2,3.06,trim,up="bolt")
    b(5.7,3.82,1.67,10.3,4.64,2.48,"rubber",up="range_strip",north="range_strip")
    m.collar(8,8,4.72,4,4.87 if m.kind=="squall" else 5.13,"rubber","tooth",5)
    # Back left is the exposed contact. Back right is the magazine door.
    b(2.24,2.19,12.73,5.44,5.97,14.93,case,south="mesh")
    for x in (2.65,4.13):
        b(x,2.64,14.83,x+.87,5.16,15.33,"copper",south="coil")
        b(x-.12,4.47,15.19,x+.98,5.58,15.56,"brass",south="bolt")
    if m.kind!="dummy":
        m.part("flag")
        b(2.75,5.56,14.58,5.17,6.56,15.47,"knob",south="hazard")
        # A witness mark sits on the rear inspection block while evidence lives.
        m.part("nick")
        b(3.13,5.62,14.16,4.95,7.44,15.07,"steel",south="practice")
        m.part("scuff")
        b(2.67,5.62,14.28,5.12,6.88,15.32,"rifle",south="cold_edge")
        for x in (3.15,3.97):
            b(x,5.7,15.24,x+.34,6.96,15.45,"pale",angle=22.5)
        if m.kind!="squall":
            m.part("spent")
            b(3.74,5.66,14.41,4.88,6.48,15.38,"brass",south="tooth")
        m.part("body")
    m.status_at(6.91,1.73,.79,2.18,1.39)
    return case,trim


def magazine(m, case, trim, capacity):
    b = m.box
    if m.crew:
        m.chamfer(11.98,1.96,3.97,15.4,5.74,13.65,"blue",.71,"shell")
    else:
        b(12.56,2.18,3.98,15.2,5.39,13.56,case,north="clip",south="clip")
    b(15.09,2.36,4.28,15.48,5.26,13.33,"rubber",east="mesh")
    b(9.49,2.53,12.55,13.98,6,14.68,"shadow",south="hatch_plate")
    for j in range(capacity):
        z = 4.52+8.54*j/capacity+(.08 if capacity==6 and j%2==0 else 0)
        w = 8.54/capacity-(.24 if capacity==6 else .16)
        b(15.41,2.66,z,15.56,4.97,z+w,"steel",east="dead")
        if m.kind!="dummy":
            # One batched mesh per fill level, irrespective of how many cells are visible.
            for level in range(j+1,capacity+1):
                m.part("stock"+str(level))
                b(15.49,2.81,z+.055,15.78,4.83,z+w-.055,"brass",east="load_cell",west=None)
            m.part("body")
    if m.kind=="dummy":
        return
    m.part("lid")
    b(9.54,2.73,14.69,13.8,5.96,15.02,case,south="clip",north="mitten_tug" if m.crew else "range_strip")
    for x in (9.67,12.79):b(x,5.03,14.94,x+.87,5.85,15.67,trim)
    b(10.03,5.32,15.44,13.32,5.95,15.94,"rubber",south="rib")
    m.part("finger")
    b(15.04,4.88,4.5,15.92,5.58,5.47,trim,east="hot")
    if m.crew:
        m.part("card")
        b(14.57,5.64,6.9,14.85,9.11,10.39,"pale",east="last_round",west="last_round")
        b(14.43,5.39,7.19,14.95,6.04,10.09,"blue")
        m.part("body")
        b(14.21,5.4,6.19,15.36,5.91,11.04,"blue",up="shadow")
    m.part("body")


def swivel(m, case, trim):
    b = m.part("yaw").box
    m.collar(8,8,4.35,5.14,6.04,trim,"steel",5)
    b(7.5,5.11,2.88,8.5,5.86,4.04,"hot",north="knob")
    if m.crew:
        m.chamfer(3.43,5.86,5.68,12.57,8.1,11.61,"blue",.61,"rib")
        for x in (3.28,11.27):
            b(x,7.18,6.41,x+1.45,10.84,10.17,"shell")
            b(x-.19,8.44,6.2,x+1.64,11.53,9.86,"blue",east="bearing",west="bearing")
    elif m.lab:
        b(3.87,5.96,6.46,11.13,7.16,10.98,"shell",north="coil")
        b(3.46,6.34,6.74,4.74,11.85,9.26,"ivory",west="coil")
        b(3.11,8.7,6.57,4.9,11.43,9.51,"copper",west="drive")
        b(10.29,6.29,7.43,11.67,10.56,8.57,"copper",east="coil")
        b(10.29,9.16,7.02,12,10.94,8.98,"shell",east="drive")
    else:
        b(3.45,5.99,5.36,12.55,7.1,11.31,"rifle",north="tooth")
        for x in (3.47,11.21):
            b(x,6.91,5.58,x+1.32,9.34,11.26,"olive",north="clip")
            b(x-.13,8.81,6.27,x+1.45,11.56,9.78,"rifle",east="bearing",west="bearing")
            b(x-.21,9.48,7.35,x+1.53,10.55,8.61,"brass",east="bolt",west="bolt")
    m.part("body")


def lookout(m):
    """Seat is attached to the yaw fork, never the recoiling or elevating barrel.
    Its sight has its own pitch trunnion. The magazine card clears the bottom.
    """
    wide=m.kind in ("squall","ratchet")
    x,y,z,scale=(14.24,11.38,8.05,.60) if wide else (14.01,9.69,8.14,.68)
    m.part("yaw")
    b=m.box
    w=1.51 if wide else 1.77
    b(11.62,y-.53,z-1.42,x+w,y,z+1.85,"blue",north="tooth")
    b(x-w,y-.27,z-1.69,x+w,y+.01,z+1.71,"edge")
    b(x-1.04,y-.54,z+1.28,x+1.04,y+1.92,z+1.93,"steel",south="cool")
    b(x-.79,y+.04,z+1.16,x+.79,y+1.87,z+1.56,"rubber")
    b(x-w,y-.51,z-2.23,x+w,y+.46,z-1.12,"blue",north="rib")
    for dx in (-w+.15,w-.58):
        b(x+dx,y+.45,z-1.88,x+dx+.45,y+1.28,z-1.44,"copper")
        b(x+dx-.06,y+1.14,z-1.94,x+dx+.51,y+1.49,z-1.39,"hot")
    b(x-.27,y+.24,z-2.13,x+.27,y+2.06,z-1.68,"edge")
    b(x-.52,y+1.62,z-2.24,x+.52,y+2.24,z-1.49,"rubber",north="bearing")
    if not wide:
        b(12.38,7.53,7.75,13.43,9.26,9.23,"blue",east="bolt")
        b(12.84,8.44,7.95,14.61,9.29,8.95,"steel")
    m.part("body")
    return preview_worker(x,y,z,scale,"winter" if m.kind=="squall" else "patrol_cap",
                          "classic" if m.kind=="squall" else "security","duo_clear","lip")


def lancer(m, case, trim):
    b = m.part("head").box
    if m.crew:
        m.chamfer(4.91,7.83,5.42,11.09,12.79,13.16,"shell",.92,"shell")
        b(5.12,8.45,12.64,10.88,11.94,13.39,"blue",south="counter")
        m.disc(8,12.77,1.56,6.45,9.64,"dial","blue",7,back="counter")
        b(6.19,13.94,6.73,9.81,14.61,9.22,"shell",north="rib")
        for x in (5.01,10.08):
            b(x,9.49,3.76,x+.91,11.84,7.16,"blue",north="bolt")
    elif m.lab:
        b(5.03,8.01,5.1,10.23,11.97,12.7,"ivory",south="lab_coil")
        b(5.23,11.82,4.73,6.75,13.29,12.41,"shell",west="coil")
        b(8.31,11.74,8.61,11.12,12.91,12.44,"copper",east="lab_coil")
        for z in (6.59,8.08,9.57):
            b(5.33,12.91,z,6.63,14.07,z+.68,"copper")
        b(5.66,13.28,5.3,6.31,13.86,11.7,"cyan",north="glass",west="glass")
        b(9.61,8.7,6.1,10.38,11.65,11.41,"shell")
    else:
        b(5.02,7.86,4.62,10.98,11.84,13.19,"rifle",south="expedition")
        b(5.26,10.18,4.33,10.74,12.49,12.79,"olive",up="expedition")
        for x in (5.01,10.16):
            b(x,8.08,3.47,x+.83,11.64,6.55,"olive",north="bolt")
            b(x,9.2,9.48,x+.83,11.68,12.46,"steel",east="cool",west="cool")
    # A recessed sight remains on the yoke while the split rail runs back.
    b(6.84,11.29,3.88,9.16,13.1,6.45,"rubber",south="bolt")
    m.part("sight")
    b(7.14,11.64,3.75,8.86,12.84,3.94,"steel",north="emerald",south=None)
    m.part("lock")
    b(7.14,11.64,3.75,8.86,12.84,3.94,"steel",north="ember",south=None)
    m.part("carriage")
    for x in (6,9.03):
        b(x,9.14,.33,x+.97,10.86,5.92,trim,up="range_strip",north="bolt")
    b(6.58,8.69,.55,9.42,9.3,5.37,"steel",north="tooth")
    b(6.85,9.26,1.02,9.15,10.69,5.39,"rubber",north="shadow")
    # Open muzzle, centre (8,10,0). The game spawns from this opening.
    for x in (6.13,9.02):
        b(x,8.89,0,x+.85,11.11,.65,case,north="cold_edge")
    for y in (8.53,11.07):
        b(6.31,y,.025,9.69,y+.4,.68,case)
    if m.crew:
        # A stepped rocket coupling and segmented cooling ring.
        for z,r,key in ((.57,1.77,"edge"),(1.34,1.64,"steel"),(2.17,1.5,"shell")):
            for dx in (-1,1):
                a=8+dx*r
                b(a-.24,9.12,z,a+.24,10.88,z+.54,key)
                h=10+dx*(r-.48)
                b(6.57,h-.21,z,9.43,h+.21,z+.49,key)
    elif m.lab:
        # The two involuntary coils move with the slide, not the turntable.
        for z,r in ((.31,1.52),(1.2,1.88),(2.14,2.13)):
            for side in (-1,1):
                x=8+side*r
                b(x-.27,8.91,z,x+.27,11.09,z+.43,"copper")
                y=10+side*(r-.45)
                b(8-r+.19,y-.23,z,8+r-.19,y+.23,z+.39,"copper")
        for x in (5.71,9.82):
            b(x,9.71,1.39,x+.47,10.29,4.87,"cyan",north="glass",west="coil",east="coil")
        m.part("head")
        b(4.81,10.36,5.55,5.39,13.73,12.57,"pale",west=note("dummy" if m.kind=="dummy" else "sorry"))
        b(8.57,12.32,8.89,10.17,13.77,11.51,"edge",up="drive")
    if m.kind=="dummy":
        m.part("body")
        return
    m.part("ram")
    z = 11.92 if m.crew else 8.24
    b(6.88,12.28,z,9.12,12.97,z+1.05,trim,up="tooth")
    b(7.41,12.73,z+.15,8.59,13.26,z+.89,"hot")
    m.part("body")


def fake(m,case,trim):
    b=m.box
    # From the front this is exactly the same casting and rail. The service
    # side has an empty cradle, a clockwork return and a dangling lunch ticket.
    for x in (9.17,13.63):
        b(x,2.46,14.24,x+.54,6.38,15.04,case,south="rib")
    b(9.25,2.42,14.46,14.02,3.04,15.57,trim)
    b(5.43,4.61,14.32,6.31,7.44,15.21,"steel",south="bolt")
    b(5.56,6.74,14.52,13.39,7.34,15.12,"rubber")
    b(9.88,3.33,14.65,13.59,5.91,14.73,"shadow",south="dead")
    m.part("spring")
    for i in range(5):
        b(6.14+i*.68,6.16,14.21,6.48+i*.68,7.87,15.59,
          trim if i%2 else "cold_edge",angle=22.5)
    m.part("note")
    b(11.37,5.13,15.06,11.9,7.22,15.51,"steel")
    b(9.78,2.44,15.55,13.49,6.35,15.77,"ivory",south="tea",north="tea")
    b(11.16,5.96,15.32,12.08,6.62,15.91,"brass",south="bolt")
    m.part("body")


def wide_bed(m,case,trim):
    b = m.part("yaw").box
    if m.kind=="squall":m.collar(8,8,3.38,4.88,5.72,trim,"steel",5)
    else:m.collar(8,8,4.29,5.13,5.88,trim,"steel",5)
    b(7.45,5.11,2.97,8.55,5.78,4.23,"hot")
    depth=7.95 if m.kind=="squall" else 5.79
    b(2.21,5.83,depth,13.79,7.42,11.02,m.choose("rifle","blue","shell"),north="tooth")
    for x in (1.55,12.99):
        b(x,6.64,7.12,x+1.46,10.05,9.45,case,north="clip")
        b(x-.07,8.71,6.61,x+1.53,11.23 if m.crew else 11.47,9.39,trim,west="bearing",east="bearing")
    m.part("body")


def ratchet(m,case,trim):
    b=m.part("head").box
    # Offset lower trough and independent impulse shoes. The active side moves.
    if m.crew:
        m.chamfer(2.66,7.49,4.61,12.63,12.43,12.16,"shell",.97,"blue")
        for x in (5.5,10.5):
            m.disc(x,10,2.29,3.01,6.11,"bearing","blue",7)
            m.disc(x,12.89,1.21,5.47,7.95,"needle_dial","blue",7)
    elif m.lab:
        b(3.12,7.58,4.81,12.88,10.45,12.41,"shell",north="coil")
        for x in (3.35,8.44):
            m.chamfer(x,8.29,3.58,x+4.18,11.91,11.87,"pale",.54,"shell")
        b(3.21,11.81,5.14,6.81,12.63,10.17,"copper",up="lab_coil")
        b(10.03,11.68,6.31,11.2,13.57,8.45,"cyan",north="glass",east="glass")
    else:
        b(2.83,7.78,3.32,13.17,11.79,12.38,"rifle",north="cool",south="expedition")
        for x in (3.13,8.65):
            b(x,10.76,3.16,x+4.21,12.25,11.47,case,up="vents")
            b(x+.31,12.23,3.59,x+3.89,12.59,4.29,"brass",up="range_strip")
    for x,key in ((5.5,"left"),(10.5,"right")):
        m.part(key)
        b(x-1.42,8.61,1.21,x+1.42,11.39,4.18,trim,north="bearing")
        b(x-1.08,8.94,1,x+1.08,11.06,1.47,"rubber",north="shadow")
        for y in (8.53,11.02):
            b(x-1.53,y,1.09,x+1.53,y+.44,3.78,case)
        if m.lab:
            for dx in (-1.67,1.21):
                b(x+dx,8.97,1.61,x+dx+.46,11.14,4.14,"copper",north="bolt")
            for z in (1.2,2.3):
                b(x-1.68,11.44,z,x+1.68,11.98,z+.48,"cyan",north="coil")
                b(x-1.68,8.05,z,x+1.68,8.58,z+.48,"copper")
        elif m.crew:
            m.disc(x,10,.94,1.04,1.22,"throat","rubber",steps=7)
    m.part("tray")
    b(3.62,7.43,2.58,12.38,8.11,5.36,m.choose("rifle","blue","shell"),north="tooth")
    b(7.36,7.51,2.39,8.64,8.26,3.11,"hot")
    m.part("head")
    b(6.94,10.11,2.88,9.06,12.23,4.59,"steel",north="rib")
    for key,face in (("sight","emerald"),("lock","ember")):
        m.part(key)
        b(7.23,10.49,2.71,8.77,12.06,2.97,"steel",north=face)
        b(3.67,8.06,12.13,12.33,11.47,12.55,"steel",south="slide" if key=="sight" else "ember")
    m.part("vent")
    b(3.63,8.13,12.58,12.37,11.67,12.98,case,south="cool",north="bent_fin")
    b(3.34,11.48,12.31,12.66,12.11,13.19,trim,south="rib")
    if m.lab:b(4.82,8.32,12.91,11.18,11.39,13.18,"pale",south=note("miss"))
    if m.crew:
        m.part("warning")
        b(7.44,11.47,12.32,8.56,12.85,12.91,"blue")
        b(6.16,12.42,12.54,9.84,15.07,12.79,"pale",south="bent_fin",north="wrong_socket")
    m.part("body")


def squall(m,case,trim):
    from iron_air import wheel
    b=m.part("head").box
    # Taper the inlet to clear the hard stops over the full -22..26 degree arc.
    b(3.11,7.48,5.91,12.89,12.49,11.14,"steel",south="cool")
    if m.crew:
        m.disc(8,10,3.77,4.26,6.25,"blue_valve","blue",11,back="counter")
        m.disc(8,10,3.41,3.31,4.33,"mesh","shell",9)
        for x in (2.76,11.01):
            m.chamfer(x,7.58,1.64,x+1.56,12.73,6.31,"shell",.49,"shell")
            b(x+.16,9.13,1.36,x+1.4,10.68,1.76,"blue",north="bolt")
        b(6.44,13.32,4.46,9.56,14.24,6.32,"shell",north="rib")
    elif m.lab:
        b(3.03,6.93,3.33,12.97,13.62,6.21,"shell",north="mesh",south="lab_coil")
        for x in (2.43,12.47):
            b(x,7.48,1.41,x+1.1,13.29,5.77,"ivory",north="coil")
        b(2.31,13.23,2.83,11.74,13.91,5.94,"copper",up="coil")
        b(12.23,12.39,2.76,13.75,14.01,5.18,"cyan",north="glass",east="glass")
        b(2.11,8.24,2.63,2.91,12.39,5.06,"copper",west="lab_coil")
    else:
        b(2.82,6.92,3.31,13.18,13.75,6.45,"rifle",north="mesh",south="vents")
        for x in (2.13,12.72):
            b(x,7.45,1.22,x+1.15,13.23,6.14,case,north="rib")
        b(2.56,6.99,2.53,13.44,7.46,6.23,case,north="rib")
        b(2.56,12.81,1.48,13.44,13.47,6.23,case,north="range_strip")
        for x in (2.39,12.38):
            b(x,8.93,1.15,x+1.23,10.68,1.79,"rifle",north="bolt")
    for x in (4.26,10.13):
        b(x,12.44,6.05,x+1.61,13.09,11.26,trim,up="coil")
    wheel(m,8,10,2.34,3.05)
    for key,face in (("sight","emerald"),("lock","ember")):
        m.part(key)
        b(7.36,9.36,1.21,8.64,10.64,2.46,"steel",north=face)
    m.part("louver")
    b(3.07,9.7,1,12.93,10.3,1.39,trim,north="cold_edge")
    m.part("chill")
    b(4.09,10.08,.94,11.83,10.39,1.37,"cold_edge",north="glaze")
    for x,h in ((5.09,.49),(6.38,.88),(9.83,.62),(11.33,.48)):
        b(x,10.25-h,.9,x+.26,10.28,1.26,"ivory",north="glaze")
    m.part("vent")
    b(4.05,8.14,11.19,11.95,11.67,11.51,case,south="vents",north="scarf")
    b(3.91,11.45,11.06,12.09,12.11,11.77,trim,south="rib")
    if m.lab:b(4.83,8.24,11.47,11.17,11.4,11.63,"pale",south=note("squall"))
    if m.crew:
        m.part("warning")
        b(7.38,11.57,11.2,8.62,12.69,11.63,"blue")
        b(6.17,12.39,11.24,9.83,15.17,11.59,"pale",south="wrong_socket",north="scarf")
    m.part("body")
    b(10.34,2.48,12.96,13.77,5.86,14.97,case,south="blue_valve")
    b(13.71,2.86,4.83,15.1,5.84,11.23,case,east="flow_meter")


def weapon(m):
    from turret_legacy import refit
    show=station(m)
    return show if m.series=="standard" else refit(m,show)


def station(m):
    case,trim = plinth(m)
    if m.crew:m.driver=lookout(m)
    gear=["sign_live","yaw","head","sight"]
    if m.kind=="squall":
        wide_bed(m,case,trim)
        squall(m,case,trim)
        return gear+["rotor","vent"]
    count=6 if m.kind=="ratchet" else 4
    magazine(m,case,trim,count)
    if m.kind=="ratchet":
        wide_bed(m,case,trim)
        ratchet(m,case,trim)
        gear+=["left","right","tray","vent"]
    else:
        swivel(m,case,trim)
        lancer(m,case,trim)
        gear+=["carriage"]
        if m.kind=="dummy":
            fake(m,case,trim)
            return gear+["spring","note"]
        gear+=["ram"]
    return gear+["lid","finger","stock"+str(count)]
