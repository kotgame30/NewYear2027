"""Hand-held inserts. The head transform seats the elastics around the vanilla skin overlay."""
import make_power as P
from iron_service import centre_icon
from surfaces import resolve


def round_insert(m):
    # A reusable-looking ceramic puck with a captured impulse core. Same bull's-eye as the feed tray.
    b=m.box
    for z,Z,r,key in ((11.41,13.71,5.55,"steel"),(4.14,11.45,4.52,"brass"),(2.42,4.16,5.27,"rifle")):
        m.disc(8,8,r,z,Z,key,key,7,back="bearing")
    for x in (2.92,12.05):
        b(x,5.52,4.09,x+1.03,10.48,11.48,"knob",east="cylinder",west="cylinder")
    for y in (2.98,12.04):
        b(5.43,y,4.14,10.57,y+.98,11.41,"ivory",up="cylinder",down="cylinder")
    m.disc(8,8,4.49,1.82,2.52,"load_cell","hot",7)
    b(6.91,6.91,1.39,9.09,9.09,2.02,"brass",north="emerald")
    for x in (3.19,11.29):
        b(x,7.29,1.36,x+1.52,8.71,3.98,"steel",north="bolt")


def cartridge(m):
    b=m.box
    # Deep pleats show up as broad bands even in a 16 px hotbar slot.
    m.chamfer(2.83,2.21,4.39,13.17,13.39,11.61,"steel",1.3,"rib")
    b(3.14,3.11,4.06,12.86,12.21,11.94,"cyan",north="pleat",south="pleat")
    for y in (2.07,11.86):
        b(2.72,y,4,13.28,y+1.44,12,"cyan",north="cold_edge",south="cold_edge")
    for x in (2.91,11.81):
        b(x,2.91,3.81,x+1.28,12.79,12.19,"ivory",east="pleat",west="pleat")
    m.disc(8,7.77,2.59,3.43,4.19,"filter_good","steel",7)
    b(5.43,13.2,6.17,10.57,14.61,9.83,"steel",up="face_cup")
    b(5.72,1.33,6.56,10.28,2.21,9.44,"brass")


def mask(m, fill):
    b=m.box
    # The nose bridge and lower seal leave eyes visible. The top loop is above
    # the eye line. X +/- 7.6 and Z +/- 6.6 clear an outer player skin layer.
    for x in (.12,15.18):
        b(x,9.47,1.37,x+.7,11.1,14.68,"rubber",east="rib",west="rib")
        b(x,3.57,1.45,x+.7,5.21,14.63,"rubber")
        b(x,4.92,2.04,x+.7,9.74,3.29,"steel")
        b(x,4.7,11.67,x+.7,9.94,12.99,"steel")
    for y in (3.59,9.49):
        b(.27,y,14.32,15.73,y+1.58,15.12,"rubber",south="rib")
        b(6.53,y-.26,14.2,9.47,y+1.86,15.36,"steel",south="clip")
    b(.21,9.63,1.21,15.79,11.07,1.87,"rubber",north="rib")
    for x in (1.01,13.57):
        b(x,9.19,1.03,x+1.42,11.31,1.94,"brass",north="bolt")
    b(.43,3.91,.92,15.57,5.39,1.92,"steel",north="rib")
    m.chamfer(1.47,1.05,.74,14.53,6.37,1.85,"rubber",.96,"steel")
    b(5.92,5.98,.63,10.08,7.03,1.69,"rifle",north="mesh")
    for x in (1.38,11.39):
        b(x,1.53,.39,x+3.23,5.94,1.21,"cyan",north="pleat")
        b(x-.13,1.3,.27,x+3.36,2.08,1.44,"steel")
        b(x-.13,5.48,.27,x+3.36,6.14,1.44,"steel")
    m.disc(8,3.82,2.78,.41,.81,"face_cup","steel",7)
    if fill:
        m.disc(8,3.82,2.43,.04,.48,"filter_"+fill,"cyan" if fill=="good" else "knob",7)
    else:
        b(7.23,3.39,.28,8.77,4.25,.55,"knob",north="filter_blank")


def display(kind):
    def pose(turn,d,s):
        return dict(rotation=turn,translation=d,scale=[s]*3 if isinstance(s,(float,int)) else s)
    resp=kind=="respirator"
    return {
        "gui":pose(*{"round":([20,217,-24],[0,0,0],.89),
                      "air_filter":([17,205,15],[0,0,0],.95),
                      "respirator":([12,195,0],[-.3,1.56,0],.8)}[kind]),
        "ground":pose([0,0,-12],[0,3,0],.31 if resp else .4),
        "fixed":pose([0,180,0],[0,0,0],.79),
        "firstperson_righthand":pose([5,138,4],[.4,2.42,.15],.39 if resp else .49),
        "firstperson_lefthand":pose([5,138,4],[.4,2.42,.15],.39 if resp else .49),
        "thirdperson_righthand":pose([13,145,0],[0,2.4,1.36],.37 if resp else .49),
        "thirdperson_lefthand":pose([13,145,0],[0,2.4,1.36],.37 if resp else .49),
        **({"head":pose([0,0,0],[0,0,0],[1,.93,1.18])} if resp else {}),
    }


def held(Press):
    path=P.ART/"models/item"
    base="frostbases:block/power/"
    skin=dict(skin=base+"night_standard",particle=base+"chip_standard",print=base+"iron_marks")
    for kind in ("round","air_filter","respirator"):
        for fill in ([None,"low","good"] if kind=="respirator" else [None]):
            m=Press("standard",kind)
            if kind=="round":round_insert(m)
            elif kind=="air_filter":cartridge(m)
            else:mask(m,fill)
            obj=dict(ambientocclusion=False,display=display(kind),textures=skin,elements=resolve(m.parts["body"]))
            centre_icon(obj["display"],obj["elements"])
            if kind=="respirator" and not fill:
                obj["overrides"]=[dict(predicate={"frostbases:filter_life":n},model="frostbases:item/respirator_"+name)
                                  for n,name in ((.5,"low"),(1,"good"))]
            P.write(path/(kind+("_"+fill if fill else "")+".json"),obj)
