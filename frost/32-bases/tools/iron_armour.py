"""Traverse beds, reciprocating heads and the polar ventilation equipment.
Preserve all origins, counts and control clearances in the existing rigs.
"""
import iron_air as air
import iron_guard as guard
from iron_castings import enamel, tile, NAMES, replace
from iron_polar import emit, loop
from make_power import move


def shoe(m):
    wide=m.kind in ("squall","ratchet")
    b=m.part("body").box
    # The rear two copper clips and the lower inlet remain reachable.
    for x in (2.49,4.01):
        b(x,2.52,14.61,x+1.12,3.69,15.52,"p_cream",south="p_insulator")
    for x in (1.43,12.93):
        b(x,1.67,.76,x+1.64,3.81,2.31,"p_sage",north="p_stud")
    b(5.41,1.41,.94,10.59,3.48,2.21,"p_iron",north="p_rib")
    b(3.21,2.04,1.02,5.46,3.28,1.47,"p_sage",north="p_guard")
    b(10.54,2.04,1.02,12.79,3.28,1.47,"p_sage",north="p_guard")
    b(6.31,4.17,13.43,9.43,5.01,15.21,"p_steel",south="p_mesh")
    # The series stamp is on the outside of the fixed fuse cover. The inert
    # demonstrator carries the same front and the same stamp as the З-1.
    code="s_squall" if m.kind=="squall" else "s_ratchet" if wide else "s_shield"
    b(.65,1.73,3.8,1.62,4.27,12.27,"p_oil")
    b(.53,1.84,4.23,1.46,4.16,11.46,"p_oil",west=code)
    for z in (3.44,11.96):
        b(.44,1.16,z,1.79,4.06,z+.67,"p_sage")
        b(.29,1.38,z+.06,.74,2.08,z+.63,"p_steel",west="p_bolt")
    if m.kind in ("ratchet","lancer"):
        m.part("lid")
        b(10.11,2.94,14.92,13.21,5.21,15.34,"p_steel",south="s_loader")
        for x in (9.67,12.93):
            b(x,2.53,14.71,x+.79,3.13,15.46,"p_brass",south="p_slot")
    # Bearings are coaxial with both the animated head and the projectile.
    m.part("yaw")
    if m.kind=="squall":
        b(5.16,5.37,7.67,10.84,6.18,10.49,"p_iron")
        b(7.23,5.33,4.06,8.77,5.61,7.87,"p_steel")
    for x in ((1.29,12.87) if wide else (3.15,10.99)):
        b(x,8.59,6.42,x+1.86,11.38,9.58,"p_sage",west="s_bearing",east="s_bearing")
        b(x-.28,9.44,7.44,x+2.14,10.56,8.56,"p_tin",west="p_bolt",east="p_bolt")
        b(x+.31,6.34,6.06,x+1.55,9.24,6.96,"p_oil",north="p_guard")
    m.part("body")


def breech(m):
    # The inert demonstrator has the same closed breech, rails, glazing,
    # illuminated lens and muzzle. Its rear clockwork is deliberately visible.
    b=m.part("head").box
    b(6.63,12.41,6.51,9.37,12.56,12.51,"p_shadow",up="p_jaws")
    for x in (6.12,9.23):
        b(x,12.31,6.29,x+.65,13.13,12.54,"p_steel",up="p_guard")
        b(x-.07,12.61,11.74,x+.71,13.42,12.64,"p_sage",up="p_stud")
    b(6.21,13.04,3.38,9.79,13.57,6.73,"p_sage")
    b(6.07,12.93,3.17,9.93,13.26,4.54,"d_moss",down="p_ink")
    for x in (5.06,10.06):
        b(x,11.23,4.15,x+.88,12.63,6.33,"d_khaki")
        b(x+.11,11.47,4.03,x+.77,12.36,4.63,"p_steel",north="p_slot")
    for x in (6.53,9.02):b(x,11.56,3.51,x+.45,13.22,5.72,"p_iron",north="p_slot")
    b(6.43,8.84,12.88,9.57,11.73,13.73,"p_oil",south="s_frame")
    m.part("carriage")
    for x in (5.76,9.74):
        b(x,9.06,1.61,x+.5,10.94,2.59,"p_oil",north="p_bolt")
        b(x+.04,9.44,2.57,x+.46,10.56,4.57,"p_steel")
    b(6.21,8.46,1.58,9.79,9.13,2.62,"p_sage",north="p_rib")
    m.part("head" if m.kind=="dummy" else "ram")
    if m.kind=="dummy":
        b(6.88,12.28,8.24,9.12,12.97,9.29,"p_brass",up="p_jaws")
        b(7.41,12.73,8.39,8.59,13.26,9.13,"hot")
    b(6.94,12.62,9.18,9.06,13.37,11.62,"p_oil",up="p_fins",south="p_guard")
    b(7.08,13.12,10.08,8.92,13.72,10.76,"p_tin",up="p_bolt")
    b(8.43,13.19,9.86,10.31,13.57,10.87,"p_steel")
    b(9.71,13.17,9.66,10.84,14.04,11.06,"p_bakelite",east="p_slot",up="p_stud")
    return_lip(m,"carriage",.36)


def return_lip(m,key,depth):
    """Sink the outer flange just enough to clear the cell on a diagonal.
    Only the material ahead of the bearing moves. The bore, trunnions and
    the game projectile axis remain concentric in both firing positions.
    """
    for p in m.parts[key]:
        for field in ("from","to"):
            pos=p[field]
            pos[2]=round(pos[2]+depth*max(0,1-pos[2]/4),4)


def twin(m):
    # Each bolt is part of its own recoil group. The transfer trough and
    # central sight remain on their independent original mechanisms.
    b=m.part("head").box
    b(6.66,12.13,2.48,9.34,12.64,5.42,"p_sage",down="p_ink")
    b(6.82,12.61,3.36,9.18,13.11,5.86,"d_khaki",up="p_bolt")
    for x,key in ((5.5,"left"),(10.5,"right")):
        m.part("head")
        b(x-1.08,12.21,4.54,x+1.08,12.36,11.68,"p_shadow",up="p_jaws")
        for j in (-1.51,1.02):
            b(x+j,12.09,4.53,x+j+.49,12.81,11.77,"p_steel")
            b(x+j-.11,12.53,10.83,x+j+.62,13.04,11.64,"p_iron",up="p_slot")
        # One or two pale enamel bands above each sliding block. The bolts
        # remain free to reciprocate between the rails.
        b(x-1.42,11.81,3.52,x+1.42,12.38,4.27,"d_moss")
        for u in ((-.23,) if x>8 else (-.61,.14)):
            b(x+u,11.94,3.44,x+u+.46,12.44,4.37,"d_milk")
        m.part(key)
        for j in (-1.78,1.26):b(x+j,8.97,1.19,x+j+.52,11.03,3.59,"p_sage",north="p_bolt")
        b(x-.91,11.39,2.63,x+.91,11.98,3.59,"p_oil")
        b(x-.87,12.22,4.68,x+.87,12.97,9.27,"p_oil",up="p_vent")
        b(x-.69,12.74,8.32,x+.69,13.34,9.37,"p_brass",up="p_bolt")
        b(x-.77,12.56,5.17,x+.77,13.24,5.81,"p_tin")
        return_lip(m,key,.29)
    m.part("vent")
    # Keep the heat flap within the swing of the twin cradle even at full
    # lift. The shoulders rest against a fixed ventilated recess when shut.
    for leaf in m.parts["vent"]:
        if leaf["from"]==[3.63,8.13,12.58]:
            leaf["from"][1]=9.82
    b(4.87,9.05,12.59,11.13,9.82,12.97,"d_moss")
    b(6.11,8.68,12.61,9.89,9.05,12.95,"d_moss")
    b(5.37,10.51,12.89,10.63,11.68,13.48,"p_iron",south="p_fins")
    m.part("head")
    b(3.69,8.11,12.28,12.31,9.97,12.52,"p_iron",south="p_vent")


def frost(m):
    b=m.part("head").box
    # A proper gap for the rotating vanes. Only the boss touches the axle.
    for q in m.parts["head"]:
        if q["from"][0]==2.56 and q["to"][0]==13.44:q["from"][2]=3.23
    b(7.31,9.31,2.94,8.69,10.69,4.33,"p_iron")
    b(3.12,6.73,1.34,12.88,7.16,2.19,"p_oil",north="p_guard")
    for x in (2.79,12.79):b(x,6.83,1.39,x+.42,7.66,3.41,"p_sage")
    # Insulated feed and return wrap over the cold chamber. The core stays
    # clear for a rotating fan and two independently feathering shutters.
    for x,X,y in ((2.61,5.31,14),(10.69,13.39,13.49)):
        u=x if x<8 else X-.76
        w=X-.76 if x<8 else x
        b(u,10.31,2.86,u+.76,y+.33,3.84,"p_ice",north="p_cold")
        b(x,y-.29,2.91,X,y+.56,4.14,"d_slate")
        b(w,y-.16,3.79,w+.76,y+.42,10.28,"p_ice")
        b(w,12.14,9.29,w+.76,y+.27,10.56,"d_navy")
        for z in (4.39,7.36):
            b(w-.21,y-.39,z,w+.97,y+.65,z+.73,"p_iron",up="p_bolt")
    b(3.06,12.89,.81,12.94,13.43,2.31,"p_steel",north="p_ice")
    for x in (3.13,4.25,8.13,9.72,11.37):
        b(x,12.85,.72,x+.88,13.49,1.31,"p_ice",up="p_light")
    for x in (2.41,12.87):
        b(x,7.74,.91,x+.72,8.89,2.49,"p_steel",north="p_cold")
        b(x,10.68,.94,x+.72,12.98,2.42,"p_ice")
    b(6.14,6.82,3.21,9.86,7.71,5.88,"p_oil",north="p_dust")
    b(6.03,12.27,6.69,9.97,13.26,10.94,"d_slate",up="p_grill")
    for x in (5.97,9.48):
        b(x,12.86,6.74,x+.55,13.55,11.02,"d_milk")
    m.part("vent")
    b(6.34,8.88,11.39,9.66,10.99,11.84,"p_oil",south="p_vent")
    m.part("chill")
    for x,h in ((5.91,.73),(7.13,.54),(10.47,.84)):
        b(x,10.26-h,.89,x+.28,10.26,1.24,"p_ice")
    cowl(m)


def cowl(m):
    """Round the shoulders of the cold head into its 16-unit sweep.
    The fan is unchanged. Trim only the outer castings, set the lip back
    from the working shutters and take their axles through to the housing.
    """
    for part in m.parts["head"]:
        # A 3.05 radius rotor turns between z=2.34 and 3.17.
        if part["from"]==[7.31,9.31,2.94]:continue  # central axle
        upper=part["from"][1] in (12.85,12.89) and part["from"][2]<1
        lower=part["from"]==[3.12,6.73,1.34]
        for field in ("from","to"):
            xyz=part[field]
            x,y,z=xyz
            u=abs(x-8)
            if u>3.25:x=8+(3.25+.4*(u-3.25))*(1 if x>8 else -1)
            if upper:y+=.26
            if lower:y-=.27
            if y>13.5:y=13.5+(y-13.5)*.49
            if z<3.31:z=2+.395*z
            xyz[:]=[round(v,4) for v in (x,y,z)]
    for key in ("louver","chill"):
        for p in m.parts[key]:
            for field in ("from","to"):
                xy=p[field]
                xy[0]=round(8+(xy[0]-8)*(.49 if key=="louver" else .39),4)
                if key=="chill":xy[1]=round(10+(xy[1]-10)*.68,4)
    b=m.part("head").box
    for x in (5.31,10.37):
        for y in (7.59,12.41):
            b(x,y-.14,1.16,x+.32,y+.14,3.67,"p_steel")
            b(x+.02,y-.16,1.01,x+.3,y+.16,1.37,"p_ice",north="p_stud")


def duct(m):
    # Ribs are entirely inside the wall. Neither the 14 x 14 bore nor
    # the red witness strip on a broken segment is occupied by a new part.
    b=m.part("wall").box
    for x in (1.35,13.71):
        b(x,1.06,.08,x+.94,14.94,.37,"d_navy",north="d_rim")
        for y in (1.41,13.53):b(x+.04,y,.03,x+.89,y+.96,.24,"p_steel",north="p_slot")
    for y in (4.96,10.7):
        b(2.17,y,.13,4.96,y+.47,.41,"d_navy")
        b(11.04,y,.13,13.83,y+.47,.41,"d_navy")
    for y in (1.84,13.34):
        b(3.14,y,.16,12.86,y+.66,.41,"d_navy")
    m.part("body")


def hatch(m):
    b=m.part("leaf").box
    if m.kind=="grille":
        # The streamer has a separate, never obstructed vertical slot.
        for y in (1.17,12.15):
            b(4.16,y,.09,14.34,y+.73,.81,"p_oil")
            for x in (4.53,13.41):b(x,y+.04,.04,x+.62,y+.67,.71,"p_tin",north="p_slot")
        b(4.63,5.19,.06,5.04,11.86,.97,"p_steel")
        for x in (5.27,12.57):
            b(x,2.14,.12,x+.51,12.35,.49,"d_navy")
    else:
        for x in (2.06,12.43):
            for y in (2.86,9.93):b(x,y,.03,x+1.49,y+1.53,.39,"p_oil",north="p_stud")
        b(5.17,4.11,.22,10.81,10.13,.78,"d_milk")
        for x in (2.31,12.76):
            b(x,4.58,.11,x+.93,9.79,.58,"d_milk")
        b(5.71,4.84,1.17,10.32,9.65,1.33,"p_iron",south="s_blower")
        m.part("body")
        for a in (.06,15.61):
            b(a,7.44,7.44,a+.33,8.56,8.56,"p_tin",west="p_bolt",east="p_bolt")
            b(7.44,a,7.44,8.56,a+.33,8.56,"p_tin",up="p_bolt",down="p_bolt")
    m.part("handle")
    for x in (5.48,9.83):b(x,13.08,.04,x+.69,14.07,2.05,"p_steel",north="p_slot",south="p_slot")
    m.part("body")


def blower(m):
    b=m.part("body").box
    loop(m,8,8,5.54,.34,2.51,3.12,"d_mint",steps=17)
    b(7.32,7.32,2.11,8.68,8.68,3.29,"p_iron")
    for x in (1.51,12.26):
        b(x,13.87,2.64,x+2.23,15.32,6.11,"p_sage",up="p_panel")
        b(x+.41,15.28,3.44,x+1.82,15.56,4.91,"p_steel",up="p_bolt")
    for x in (1.24,11.32):
        b(x,10.84,13.74,x+3.44,14.36,15.08,"p_iron",south="s_frame")
        b(x,1.78,13.84,x+3.44,5.04,15.17,"p_steel",south="p_guard")
    for x in (4.83,10.44):
        b(x,14.24,11.47,x+.74,15.55,14.51,"p_sage",up="p_guard")
    b(5.27,12.21,14.11,10.73,14.83,14.82,"p_steel",south="s_blower")
    for x in (1.35,13.23):
        b(x,4.34,.16,x+1.42,11.73,.69,"d_jade")
        b(x+.29,4.87,.09,x+1.13,11.22,.47,"d_mint")
    b(4.11,1.42,.12,11.89,3.01,.71,"d_slate",north="d_air")
    # The original RPM pointer still uses the machine's actual shaft speed.
    for q in m.parts["body"]:
        if q["from"]==[2.82,1.94,.27]:q["to"][1]=3.03
        for face in q["faces"].values():
            if face["texture"]=="#print" and q["from"][2]==.17 and NAMES[tile(face)]=="needle_dial":
                q["to"][2]=1.48
                replace(face,tile(face),"s_clock")
    m.part("rotor")
    b(8.54,11.67,1.51,9.27,12.28,2.32,"p_steel",north="p_bolt",angle=-22.5)
    # The four fixed sides are sleeves. The top filter itself is conditional.
    m.part("filter")
    b(7.06,15.63,12.36,8.94,15.96,13.61,"p_bakelite",up="p_handle")


def install(Press,kinds=("lancer","dummy","ratchet","squall","duct","grille","damper","blower")):
    from iron_shop import duct_kit
    from turret_legacy import refit
    for k in kinds:
        m=Press("standard",k)
        if k in ("lancer","dummy","ratchet","squall"):
            show=guard.weapon(m)
            shoe(m)
            (twin if k=="ratchet" else frost if k=="squall" else breech)(m)
            show=refit(m,show)
        elif k=="duct":
            air.duct(m)
            duct(m)
            show=[]
        elif k=="blower":
            show=air.blower(m)
            blower(m)
        else:
            show=air.hatch(m)
            hatch(m)
        enamel(m)
        preview=[]
        if k=="duct":
            preview=duct_kit(m)
        if k in ("squall","blower"):
            spacing=(-2.41,2.41) if k=="squall" else (-3.81,-1.27,1.27,3.81)
            preview=[q for y in spacing for q in move(m.parts["louver"],dy=y)]
        emit(m,show,preview=preview)
