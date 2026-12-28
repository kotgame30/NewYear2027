"""Silver command nacelle, double hull strongbox and the inventor's asymmetric tower.
The core has a real cut-out gallery. The visitor's compartment in the tower is
separate from its right-hand button and has no access to the primary controls.
"""
from iron_captions import note, factory_name
from iron_cast import save
from iron_workshop import preview_worker, props
from make_power import move
from iron_chassis import cast


def slot(m,side,ref):
    m.items[-1]["faces"][side]={"texture":"#"+ref,"uv":[0,0,16,16]}


def lamp(m,x,y,z,X,Y,Z):
    m.box(x,y,z,X,Y,Z,"pale",bright=12)
    for side in tuple(m.items[-1]["faces"]):slot(m,side,"lamp")


def tag(m,key,side,x,y,z,X,Y,Z,colour="steel"):
    m.box(x,y,z,X,Y,Z,colour,**{side:note(key)})


def shell(m,groups):
    for k in ("base","head","control"):groups[k]=[]
    if m.crew:command(m,groups)
    else:tower(m,groups)


def command(m,groups):
    """Two purpose-built stations sharing the view of a real warning lamp above."""
    b=m.box
    m.part("base")
    for x in (.38,12.52):
        b(x,0,1.34,x+3.1,1.61,14.89,"rubber",north="tread")
        b(x+.19,1.52,1.78,x+2.91,2.88,14.24,"steel",north="bolt")
    for x,y,z,X,Y,Z,c in (
            (2.12,.73,3.36,13.88,3.16,12.64,"steel"),(1.48,2.32,2.38,14.52,13.82,13.62,"shell"),
            (.92,3.44,3.15,15.08,13.29,12.85,"shell"),(1.08,12.14,1.65,14.92,15.13,14.35,"steel"),
            (.73,14.69,1.17,15.27,16,14.83,"shell")):m.chamfer(x,y,z,X,Y,Z,c,.47)
    # Convex hatch, visible hinge ears, potted cooling lines.
    m.chamfer(2.42,3.21,1.39,13.58,12.42,4.14,"steel",.74)
    m.chamfer(2.88,3.59,1.07,13.12,12.03,1.53,"shell",.68)
    b(3.21,4.17,.96,12.79,11.46,1.26,"edge",north=cast(m,"plane"))
    m.disc(8,7.89,2.61,.91,1.06,"silver_stamp","shell",steps=9)
    for y in (3.71,11.49):
        b(4.68,y,.86,11.32,y+.41,1.23,"steel",north=cast(m,"lip"))
    for x in (2.48,12.56):
        for y in (4.11,9.33):
            b(x,y,.76,x+1.01,y+1.97,1.93,"steel",north="bolt")
            m.collar(x+.49,1.26,.42,y-.27,y+2.25,"edge")
    b(2.29,12.53,1.06,13.71,14.28,3.18,"rubber",north="cool")
    for x in (.35,14.29):
        b(x,3.43,2.69,x+1.36,13.56,6.42,"edge",north=cast(m,"rib"))
        b(x-.08,7.03,2.48,x+1.44,9.44,4.41,"steel",north="clip")
        b(x,11.3,5.17,x+1.29,14.01,12.38,"steel",east="grille",west="grille")
    b(4.41,1.31,1.78,11.59,2.68,3.29,"steel",north="stripe")
    b(4.69,12.16,13.22,11.31,14.31,14.74,"steel",south="vents")
    m.part("head")
    # Open gallery. Clear working depth to the seat backs is 4.7 units.
    b(.77,0,1.16,15.23,1.33,14.84,"steel",north="rib")
    b(1.02,1.15,4.98,14.98,10.36,14.53,"blue",north=cast(m,"console"))
    b(1.27,1.29,.49,14.73,1.68,6.48,"edge")
    for x in (.51,14.38):
        b(x,1.04,3.41,x+1.11,10.57,12.24,"shell")
        b(x+.19,1.09,1.08,x+.92,10.31,4.57,"edge")
        for y in (1.32,7.38):b(x-.18,y,.88,x+1.29,y+1.19,3.88,"steel",north=cast(m,"corner"))
        b(x-.11,4.63,.93,x+1.22,6.73,2.18,"steel")
        lamp(m,x+.11,4.89,.81,x+1,6.49,1.27)
    for x in (4.62,11.38):
        b(x-1.64,1.72,4.52,x+1.64,6.81,5.54,"rubber",north="tread")
        b(x-2.31,1.63,.84,x+2.31,3.18,1.92,"steel",north=cast(m,"grille"))
        b(x-2.48,3.03,.44,x+2.48,3.46,2.24,"pale",up="cool")
        b(x-.96,3.39,.69,x+.96,4.33,1.46,"rubber",north="dial")
        for u in (x-2.31,x+1.78):b(u,3.44,1,u+.53,3.83,1.71,"hot")
    b(7.43,1.67,1.41,8.57,3.42,5.67,"blue",north="clip")
    b(1.44,9.12,1.07,14.56,10.6,13.97,"steel")
    b(1.75,9.37,1.01,14.25,10,1.31,"rubber",north=cast(m,"lip"))
    for x in (2.61,9.84):lamp(m,x,9.03,1.36,x+3.55,9.24,2.41)
    # Twin pressure caps and a recessed real-state instrument at the top centre.
    m.chamfer(1.1,10.01,1.86,14.9,13.77,14.08,"shell",.83)
    m.chamfer(2.18,13.45,3.24,13.82,15.06,12.76,"edge",.57)
    m.chamfer(3.76,14.96,4.33,12.24,15.76,11.67,"shell",.3,"rib")
    b(4.73,15.71,5.26,11.27,15.91,10.74,"steel",up="vents")
    for x in (2.26,10.78):
        b(x,10.55,1.52,x+2.96,12.82,3.19,"steel",north="vents")
        for y in (10.02,12.84):lamp(m,x,y,1.39,x+2.96,y+.47,1.94)
    m.disc(8,12.21,2.84,.93,3.59,"steel","edge",steps=11)
    m.disc(8,12.21,2.36,.71,1.14,"needle_dial","steel",steps=9)
    for x in (1.26,10.71):
        b(x,3.74,13.95,x+4.03,10.69,15.13,"steel",south="rib")
    b(5.23,3.77,14.5,10.77,9.35,15.32,"edge",south="moon_sheet")
    # The small safety sketch is visible only looking down behind the control desk.
    b(3.42,1.46,4.25,5.82,3.92,4.76,"steel",north="watch_banana")
    m.part("control")
    b(7.87,12.04,.47,8.13,14.07,.75,"knob")
    b(7.61,11.83,.23,8.39,12.59,.55,"steel",north="pin")


def tower(m,groups):
    b=m.box
    m.part("base")
    # Offset lower tower. The visible card drops into a roller-blind niche.
    b(.14,0,.69,15.86,1.68,15.58,"steel",north="rib")
    b(.76,1.41,1.19,15.24,2.84,14.81,"pale")
    b(1.26,2.78,9.4,14.74,15.92,14.09,"shell")
    b(1.49,2.68,6.88,9.57,13.21,9.78,"rubber",north=cast(m,"console"))
    b(1.89,2.8,1.32,9.4,3.37,7.74,"edge")
    for x in (1.17,8.83):
        b(x,2.69,1.77,x+1.07,13.64,8.54,"steel",north=cast(m,"rib"))
        b(x+.29,3.33,1.43,x+.77,12.81,3.59,"copper")
    b(1.64,9.37,1.68,9.56,10.38,8.01,"steel",north="rib")
    b(1.87,10.31,2.19,9.39,12.72,9.68,"shell")
    b(2.32,10.58,1.9,8.94,12.42,3.76,"steel",north="cold_edge")
    # A private red button mounted on the independent large shoulder.
    b(9.46,2.66,1.54,15.32,14.03,12.84,"shell")
    b(9.77,2.88,1.23,15.5,8.77,6.22,"steel")
    b(10.31,3.13,.91,15.29,8.07,2.01,"pale",north=cast(m,"plane"))
    tag(m,"hands","north",9.68,8.91,.74,15.54,11.86,2.31)
    for x in (2.23,7.51):
        b(x,12.58,1.49,x+.82,15.33,5.46,"copper")
        b(x-.24,13.05,1.28,x+1.08,13.68,5.72,"pale")
    b(2.29,13.44,2.46,12.26,16,12.65,"shell")
    b(.57,15.1,1.04,14.14,16,14.04,"steel",north="rib")
    b(10.64,12.41,2.57,13.53,16,10.68,"edge")
    b(11.09,12.99,2.23,13.03,15.42,3.25,"rubber",north="bolt")
    for x in (1.12,12.17):b(x,12.13,13.59,x+2.71,14.79,14.54,"pale",south="coil")
    m.part("head")
    b(1.32,0,4.14,13.44,10.61,14.39,"shell")
    b(1.63,.33,1.33,13.68,10.43,4.96,"steel")
    b(2.16,.83,.94,13.09,9.87,2.84,"pale",north=cast(m,"plane"))
    for x in (2.71,11.36):
        for y in (2.95,8.52):
            b(x,y,.76,x+.74,y+.74,1.12,"copper",north=cast(m,"bolt"))
    # Broad central screen with a real coloured annunciator, never numerical base data.
    m.disc(8,6.02,3.79,.6,1.23,"needle_dial","steel",steps=11)
    for x in (1.32,12.36):
        b(x,.76,.58,x+1.06,9.84,3.76,"rubber")
        for j in range(3):lamp(m,x+.15,1.61+j*2.41,.46,x+.91,3.27+j*2.41,1.04)
    b(3.02,1.08,.38,11.88,2.71,1.35,"steel",north=cast(m,"grille"))
    # The silhouette echoes the supplied fan-shaped roof, split by an offset coil.
    for j in range(5):
        d=j*.77
        b(.67+d,10.12+j*1.03,3.37+d*.57,13.03-d,11.32+j*1.03,13.81-d*.57,
          "shell" if j%2==0 else "blue")
    b(.33,9.85,.89,13.51,14.1,4.37,"steel")
    tag(m,"company","north",.62,10.11,.62,13.22,13.81,1.47,"shell")
    b(13.13,1.81,3.71,15.89,7.17,8.78,"steel",east="vents")
    b(13.47,6.82,4.13,15.49,10.77,6.58,"cyan",north="coil")
    for y in (6.85,8.18,9.52):b(13.23,y,3.92,15.73,y+.61,6.81,"copper")
    b(3.17,1.36,13.92,12.37,10.68,15.06,"steel",south="boss_tower")
    tag(m,"priority","south",3.67,1.81,14.96,11.97,5.48,15.43,"pale")
    # The long company name hangs from the offset tower on two copper braces.
    for x in (3.77,9.79):
        b(x,9.77,12.91,x+.71,13.69,14.94,"copper")
    b(.28,10.57,13.84,15.69,15.19,15.04,"steel")
    b(.48,10.76,14.85,15.49,14.99,15.34,"edge",south=factory_name())
    m.part("control")
    b(7.79,5.6,.39,8.21,8.88,.59,"knob")
    b(7.42,5.44,.19,8.58,6.6,.46,"copper",north="pin")


def moving(Press):
    m=Press("despicable","desk")
    m.part("tray")
    m.box(6.88,3.29,1.11,9.12,3.54,3.18,"steel",north="hazard")
    for x in (6.82,8.97):m.box(x,3.45,1.04,x+.21,3.78,3.19,"edge")
    m.part("grip")
    m.box(4.21,3.21,1.11,4.52,4.12,1.46,"steel")
    m.box(4.01,4.01,1.01,4.82,4.41,1.57,"hot")
    save(m)
    m=Press("phineas","theatre")
    m.part("office")
    # A panel with a completely different note on the reverse. It turns up
    # into the upper magazine before the visitor steps into the light.
    m.box(2.36,3.39,1.81,8.8,9.41,2.25,"steel",north="pale",south="duck_sheet")
    tag(m,"no_read","north",2.57,5.87,1.68,8.59,9.14,1.95,"pale")
    m.box(2.57,3.68,1.66,8.59,5.91,1.96,"edge",north="rib")
    m.part("answer")
    tag(m,"seen","north",2.56,6.17,1.19,8.58,8.95,1.49,"edge")
    m.part("display_button")
    m.box(10.73,3.57,.51,14.87,7.63,1.13,"pad",north="hazard")
    m.disc(12.8,5.6,1.65,.04,.68,"red_lens","knob",steps=7)
    m.part("drawer")
    m.box(2.04,3.04,1.33,8.99,3.54,6.88,"steel",north="rib")
    for x in (2.31,8.03):
        m.box(x,3.17,1.27,x+.79,3.88,5.87,"pale",north="bolt")
    m.part("aerial")
    for y in (8.48,10.08,11.68):
        m.box(13.33,y,4.03,15.57,y+.68,6.82,"edge",north="coil")
    m.box(14.03,7.43,5.11,14.87,13.51,5.83,"copper")
    m.box(13.88,13.12,4.9,15.02,14.26,6.04,"gem")
    m.part("armature")
    m.box(14.16,10.58,5.22,14.74,14.31,5.86,"blue")
    m.box(13.91,13.86,4.97,15.07,15.01,6.1,"bulb")
    m.part("marquee")
    for i in range(7):
        x=.84+i*1.91
        m.box(x,9.87,.52,x+.68,10.18,.92,"starlight")
    save(m)


def preview(series,kind):
    if kind=="vault" and series=="despicable":
        return preview_worker(8,13.86,3.54,.92,"patrol_cap","security","duo_clear","lip")
    if kind!="core":return []
    if series=="phineas":
        low=props(None,"office")+props(None,"display_button")
        return move(low,dy=-8)+move(props(None,"aerial"),dy=8)
    if series!="despicable":return []
    return move(preview_worker(4.62,1.68,3.34,.9)+
                preview_worker(11.38,1.68,3.34,.91,"headset","classic","solo_clear","lip"),dy=8)


def cabinet(m,groups):
    """Door and wheel coordinates are half-size in XY, full-size in Z. The
    clearances for the four bolts and the double-thickness hinge do not move."""
    b=m.box
    if m.lab:
        # Retain the local portrait slots. Move the paper map to the inner
        # shutter, and retire the old repetitive English corporate fascia.
        for key in ("case","right","left"):
            groups[key]=[e for e in groups[key] if not any(
                f["texture"]=="#title" for f in e["faces"].values())]
        m.part("case")
        for x in (4.38,8.07):
            b(x,13.27,1.29,x+3.55,15.59,3.82,"steel")
        tag(m,"mine","north",4.45,13.42,.84,11.55,15.49,1.39)
        tag(m,"secretbox","south",3.88,8.84,15.76,11.31,10.52,15.98)
        for x in (.47,14.61):
            b(x,4.38,1.86,x+.92,9.78,4.31,"copper")
            for y in (4.78,7.96):b(x-.17,y,1.46,x+1.09,y+.64,3.69,"pale",north="clip")
        for key,x in (("left",8.6),("right",3.17)):
            m.part(key)
            tag(m,"locknote" if key=="left" else "keyhere","south",
                x,9.46,4.36,x+4.11,12.25,4.78,"pale")
        # A tiny bearded garden watchman, firmly fixed to the backplate.
        m.part("case")
        b(10.49,3.6,12.88,12.94,3.88,14.28,"steel")
        b(11.13,3.87,12.89,12.31,4.61,13.71,"boot")
        b(10.86,4.18,12.91,12.58,5.63,13.89,"denim")
        b(10.99,5.29,12.76,12.45,6.51,13.96,"tail")
        b(11.24,4.84,12.53,12.21,5.8,12.97,"coat")
        b(11.49,5.67,12.27,11.95,6.03,12.71,"blush")
        for x in (11.18,12.12):b(x,6.01,12.61,x+.16,6.18,12.89,"boot")
        for i in range(4):
            d=i*.23
            b(10.85+d,6.32+i*.39,12.68+d/2,12.59-d,6.76+i*.39,14.09-d/2,"insulated")
        tag(m,"gnome","north",10.23,2.14,12.63,13.21,3.54,14.22)
        return
    if not m.crew:return
    for k in ("case","right","left","ring","wheel"):groups[k]=[]
    m.part("case")
    # Double hull and ridged service well. Both leave a 12-unit pocket for
    # the leaves. There is deliberately no dynamic slot in the well.
    b(.95,.82,14.09,15.05,15.07,15.21,"steel",north="rib")
    b(1.46,10.48,15.17,14.54,14.57,15.59,"shell")
    for x in (2.07,8.48):
        b(x,11.06,15.44,x+5.45,14.02,15.78,"steel",south="cool")
    for x in (1.09,14.13):
        b(x,2.1,15.14,x+.76,14.11,15.88,"edge")
        for y in (2.35,12.81):b(x-.07,y,15.67,x+.83,y+.89,15.96,"blue",south="bolt")
    b(2.07,2.44,15.14,9.74,10.16,15.61,"edge")
    slot(m,"south","rear")
    for y in (2.53,5.81,9.14):b(2.21,y,13.63,13.79,y+.56,14.16,"edge",north="tooth")
    # Local inspection target. On a tall cabinet this is x4..12 y8..15
    # of the root lower block seen from behind. No container action.
    b(9.92,3.88,15.15,14.09,7.68,15.42,"blue",south="rib")
    b(10.04,7.08,15.39,13.96,7.19,15.63,"pith")
    b(10.5,6.33,15.56,13.5,7.04,15.79,"coat",south="stripes_white")
    b(10.63,5.54,15.59,13.37,6.48,15.78,"denim")
    b(11.04,4.96,15.57,12.96,5.74,15.83,"denim")
    b(11.36,4.59,15.58,12.64,5.22,15.81,"washed")
    for x in (10.62,13.09):
        b(x,6.83,15.63,x+.29,7.57,15.92,"apron")
        b(x+.06,7.04,15.88,x+.23,7.26,15.97,"badge_brass")
    for x in (.1,14.04):
        b(x,1.19,2.18,x+1.86,14.32,15.67,"shell",east="shell",west="shell")
        b(x+.16,.44,1.14,x+1.74,14.19,3.98,"steel",north="rib")
        for y in (2.45,9.32):
            b(x,y,.73,x+1.86,y+2.4,2.23,"blue",north="bearing")
            b(x+.61,y-.48,.53,x+1.18,y+2.88,.73,"edge")
        lamp(m,x+.48,5.51,.74,x+1.38,8.81,1.65)
        for y in (5.16,8.57):b(x+.28,y,.61,x+1.59,y+.51,1.89,"edge")
        b(x-.08,4.78,4.31,x+1.94,10.84,12.87,"steel",west="vents",east="vents")
        for y in (4.38,10.86):
            b(x-.09,y,4.22,x+1.95,y+.48,12.96,"edge")
    b(.39,.04,1.22,15.61,1.7,15.83,"steel",north="tread")
    b(2.25,.39,.79,13.75,1.58,1.23,"edge",north="rib")
    for x in (.25,13.37):
        b(x,.01,.68,x+2.38,1.77,4.12,"rubber",north="bolt")
        lamp(m,x+.57,1.69,.75,x+1.82,2.28,2.36)
    # The lock keeper has his own observation blister in the upper frame.
    b(.28,10.61,5.39,15.72,14.49,15.58,"steel",north="rib")
    b(1.09,10.62,1.38,14.91,10.93,6.42,"edge")
    for x in (1.21,9.73):
        m.chamfer(x,10.76,2.05,x+5.06,14.76,10.67,"shell",.54)
        b(x+.36,11.04,1.63,x+4.64,14.17,2.48,"edge",north="cool")
    b(6.39,10.82,4.98,9.61,14.54,6.21,"rubber",north="tread")
    for x in (6.12,9.56):
        b(x,10.78,1.82,x+.32,14.89,5.78,"steel")
    b(6.48,10.88,1.08,9.52,11.62,2.19,"steel",north="tooth")
    for x in (6.72,8.89):lamp(m,x,11.56,1.16,x+.42,11.79,1.94)
    b(.84,14.48,1.71,15.16,15.26,14.93,"edge")
    b(1.81,15.23,3.2,14.19,15.93,14.38,"shell",up="vents")
    b(3.21,11.24,1.48,5.92,13.95,1.87,"shell",north="silver_stamp")
    # Beaded, convex door leaves; the centre wheel travels over the recessed skin.
    for key,x in (("right",2.22),("left",8.015)):
        m.part(key)
        b(x,1.81,2.73,x+5.765,10.48,4.03,"steel",south="rib")
        m.chamfer(x+.15,1.94,2.39,x+5.62,10.36,2.81,"shell",.42)
        b(x+.42,2.56,2.27,x+5.31,9.79,2.51,"edge")
        b(x+.36,4.08,2.21,x+5.38,8.83,2.39,"shell")
        for y in (3.77,8.97):b(x+.27,y,2.17,x+5.42,y+.21,2.51,"steel")
    m.part("ring")
    m.disc(8,7.3,2.87,1.38,2.02,"bevel","steel",steps=11)
    m.part("wheel")
    m.disc(8,7.3,1.61,.71,1.37,"bearing","edge",steps=9)
    for x,y,w,h in ((5.52,7,1.53,.6),(8.95,7,1.53,.6),(7.69,4.78,.62,1.36),(7.69,8.46,.62,1.36)):
        b(x,y,.37,x+w,y+h,1.2,"steel")
    b(7.46,6.76,.36,8.54,7.84,.93,"brass",north="pin")
