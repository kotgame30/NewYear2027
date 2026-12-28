"""Articulated core and strongbox detailing. Keep the original finish and local re-skin slots.
Doors live in half-width XY coordinates, with their full depth, as in EquipmentRenderer.
"""
from geometry import components, closed
from make_equipment import articulated, references
from make_power import ART, SERIES
from surfaces import resolve
import iron_bunker
from iron_alloy import textures
from iron_chassis import cast


def locking(m):
    # The lock takes up the load on four tongues before the leaves can move.
    # Their exposed tips line up with the fixed sockets in the two jambs.
    steel=m.choose("rifle","blue","copper")
    trim=m.choose("brass","edge","ivory")
    top=m.choose(11.98,9.35,8.2)
    for i,leaf in enumerate(("right","left")):
        recessed=False
        def box(x,y,z,X,Y,Z,*args,**kw):
            if i: x,X=16-X,16-x
            # The two shorter cabinets have a second channel below the path of
            # the travelling centre lock (z = 2.03 at its deepest).
            if recessed:
                z=2.06+(z-.95)*.102
                Z=max(Z,2.06+(Z-.95)*.102)
            m.box(x,y,z,X,Y,Z,*args,**kw)
        for j,y in enumerate((3.11,top)):
            m.part("case")
            box(1.43,y-.6,.82,2.185,y+.59,2.88,"steel",north="bolt")
            m.part(leaf)
            recessed=j and (m.lab or m.crew)
            # Polished witness stripe shows a real gap when released.
            box(2.26,y-.49,1.97,4.91,y+.49,2.74,"rubber",north="tooth")
            box(3.21,y-.62,1.07,4.08,y+.64,2.56,steel,north="rib")
            for h in (y-.75,y+.41):
                box(3.11,h,.95,4.19,h+.35,2.41,trim)
            m.part("piston_"+leaf)
            box(1.7,y-.295,1.36,3.54,y+.295,1.92,"pale",north="cold_edge" if j else trim)
            box(1.83,y-.33,1.29,2.04,y+.33,1.96,trim)
            box(2.91,y-.337,1.23,3.16,y+.337,1.99,"knob")
        recessed=False
        m.part(leaf)
        # Captive rods and indexing rail on the empty side of both doors.
        box(3.48,2.37,4.01,7.44,top+.38,4.3,"steel",south="inner_skin")
        box(4.05,2.63,4.25,4.57,top+.19,5.08,trim)
        for y in (3.11,top):
            box(3.53,y-.39,4.31,5.22,y+.39,5.33,steel,south="pin")
        box(5.13,4.46,4.24,7.41,8.52,4.63,"rubber",south="counterweight")
        # Narrow folded edge faces the opening and reveals the depth in motion.
        box(7.43,4.59,3.2,7.976,8.91,4.83,steel,**{"west" if i else "east":"rib"})
        for y in (5,8):
            box(7.54,y,3.77,7.984,y+.67,4.99,"edge",**{"west" if i else "east":"bolt"})

    m.part("case")
    # Closed, constant backing. No item or inventory state is in this assembly.
    for x in (4.38,11.22):
        m.box(x,2.16,13.33,x+.4,10.38,14.31,"steel")
    m.box(5.29,4.32,13.35,10.71,8.67,14.39,"rubber",north="hatch_plate")
    m.box(6.23,4.77,13.06,9.77,8.27,13.39,trim,
          north=m.choose("missing_spanner","mitten_drop","split_pin"),angle=m.choose(0,-22.5,0))
    m.box(6.31,8.86,13.06,9.69,9.37,14.2,"steel")
    # Tiny strip under a shade. Pick up the status material from the existing case variant.
    m.box(6.59,8.69,13.17,9.41,8.93,13.69,"pale",bright=11)
    m.items[-1]["faces"]["north"]={"texture":"#lamp","uv":[0,0,16,16]}

    # The pointer rides with the lock, not the door frame. At rest it points left.
    m.part("ring")
    m.box(7.66,3.66,1.22,8.34,4.82,1.94,steel,north="rib")
    m.disc(8,3.08,1.19,.57,1.67,"needle_dial",trim,steps=9)
    m.part("index")
    m.box(7.87,2.99,.35,8.91,3.17,.54,"knob")
    m.box(7.84,2.92,.17,8.16,3.24,.39,"rubber",north="pin")

    if m.crew:
        # Rounded suitcase handle coupled to two sliding locks.
        m.part("case")
        for x in (6.38,9):
            m.box(x,14.64,.73,x+.62,15.77,2.85,"blue")
        m.box(6.23,15.24,.61,9.77,15.89,1.49,"rubber",north="rib")
        for x in (.46,14.14):
            m.box(x,11.95,.8,x+1.4,13.76,1.61,"edge",north="clip")
        m.part("wheel")
        for x in (5.64,9.6):
            m.box(x,6.94,.13,x+.76,7.66,.47,"brass",north="bolt")
    elif m.lab:
        # Ceramic sockets and a copper return line are asymmetric on the real panel.
        m.part("case")
        m.box(1.68,13.21,1.39,2.26,14.65,4.49,"ivory")
        for z in (4.23,5.3,6.37):
            m.box(1.51,15.29,z,2.65,15.99,z+.48,"copper")
        m.box(1.84,15.52,3.64,2.31,15.92,7.15,"cyan")
        m.part("wheel")
        m.box(7.71,7.5,.4,8.29,8.92,.8,"copper",north="rib")
        m.disc(8,8.98,.49,.21,.56,"drive","ivory",steps=5)
    else:
        m.part("case")
        for x in (2.29,12.79):
            m.box(x,13.93,.74,x+.92,15.81,5.16,"rifle",north="tooth")
        for x in (.012,15.12):
            m.box(x,2.39,10.89,x+.868,13.72,12.04,"steel")
            for y in (4.06,11.21):
                m.box(x-.01,y,10.54,x+.875,y+.92,12.52,"brass")
        m.part("wheel")
        for x,y in ((5.8,7.3),(10.2,7.3),(8,5.1),(8,9.5)):
            m.box(x-.34,y-.34,.075,x+.34,y+.34,.36,"rifle",north="bolt")
    # The carrying position in the kit uses the unpowered index, tongues extended.
    m.parts.pop("body")


def write_devices(Press):
    root=ART/"models/block"
    iron_bunker.moving(Press)
    for series in SERIES:
        if series=="standard":continue  # Entire command unit and vault in iron_polar.
        groups=components(series)
        m=Press(series,"vault")
        locking(m)
        iron_bunker.cabinet(m,groups)
        core(m)
        if m.crew or m.lab:iron_bunker.shell(m,groups)
        for part,items in m.parts.items():
            groups.setdefault(part,[]).extend(items)
        for part,items in groups.items():
            kind="core" if part in ("base","head","control") else "vault"
            path=root/f"device/{series}_{part}.json"
            articulated(path,kind+"_shell",paint(series,kind),resolve(items))
        for kind in ("vault","core"):
            path=root/f"{kind}_{series}.json"
            kit=closed(groups,kind)
            for part in kit:
                if "rotation" not in part:continue
                origin=part["rotation"]["origin"]
                if kind=="vault":
                    origin[0],origin[1]=2*origin[0]-8,2*origin[1]-8
                else:
                    origin[1]+=8 if part["from"][1]>=8 else -8
            articulated(path,kind+"_shell",paint(series,kind),resolve(kit+iron_bunker.preview(series,kind)))


def paint(series,kind):
    refs=dict(references(series,kind),skin="power/night_"+series,print="power/iron_marks")
    if kind=="core":refs["chassis"]="power/iron_chassis"
    if series!="standard":
        refs.update({k:v.split("block/")[1] for k,v in textures().items()})
    return refs


def core(m):
    trim=m.choose("brass","edge","ivory")
    frame=m.choose("rifle","blue","copper")
    m.part("base")
    # Transfer box behind the chassis. Strip the two-step boot into the cable clamp.
    m.box(4.17,4.27,13.23,11.83,11.73,15.46,frame,south="rib")
    m.box(4.62,4.69,15.45,11.38,11.31,15.76,"rubber")
    m.box(5,5,15.75,11,11,16,"shadow",south="both",north=None)
    m.box(4.47,.31,4.63,11.53,2.1,11.37,"steel")
    m.box(5,0,5,11,.33,11,"shadow",down="both",up=None)
    for x in (4.38,10.48):
        m.box(x,2.17,14.18,x+1.14,4.58,15.42,trim,south="coil")
    for x in (0,15.91):
        m.box(x,5,5,x+.09,11,11,"shadow",east="both",west="both")
        for y in (4.46,10.89):
            m.box(x+.02,y,4.6,x+.07,y+.56,11.4,trim)
        m.box(0.06 if x==0 else 14.49,4.79,4.75,1.51 if x==0 else 15.94,11.21,11.25,"steel")
    if not (m.crew or m.lab):
        # Apertures and a raised brass dog over each pull. Hard stops below the nameplate.
        m.box(3.21,2.52,.88,12.79,8.07,1.26,"rifle",north=cast(m,"console"))
        for x in (4.23,7.23,10.23):
            m.box(x,4.23,.29,x+1.54,6.88,.59,"rifle",north=cast(m,"rib"))
            m.box(x+.18,6.36,.1,x+1.36,7.11,.36,"brass")
        for x in (.64,13.83):
            m.box(x,3.39,.38,x+1.53,4.97,.91,"steel",north=cast(m,"corner"))
            m.box(x+.26,5.09,.84,x+1.26,11.46,1.33,"rifle",north=cast(m,"rib"))
            m.box(x+.07,9.28,.63,x+1.46,10.24,1.45,"brass")
        for y in (7.99,13.97):
            m.box(3.19,y,.61,12.81,y+.5,1.47,"rifle",north=cast(m,"lip"))
        m.part("head")
        # Stamped steel yoke and interrupted pressure guard. The needle remains readable.
        m.box(3.27,2.89,.78,12.73,11.75,1.38,"rifle",north=cast(m,"plane"))
        for x in (3.53,11.41):
            for h in (3.11,10.44):
                m.box(x,h,.53,x+1.06,h+1.06,1.04,"steel",north=cast(m,"bolt"))
        m.box(4.56,13.91,1.22,11.37,14.68,6.42,"rifle",up="rib")
        for x in (2.23,12.81):
            m.box(x,3.45,.48,x+.96,10.92,1.84,"rifle",north=cast(m,"rib"))
            for h in (3.15,10.73):
                m.box(x-.16,h,.31,x+1.12,h+.68,2.48,"brass")
        m.plaque(.33,8.73,.46,1.82,2.03,"expedition")
        m.plaque(13.79,8.73,.46,1.9,2.03,"crest")
        m.box(4.23,.86,14.68,11.77,5.32,15.43,"rubber",south="heat_sink")
        for x in (.18,15.38):
            m.box(x,3.11,4.34,x+.44,5.25,8.82,"rifle",west="rib",east="rib")
        m.part("control")
        m.box(7.87,7.54,.21,8.13,10.49,.34,"brass")
        m.disc(8,7.3,.51,.07,.29,"bolt","rifle",steps=5)
