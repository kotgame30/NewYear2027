"""New housings, with the old pivots, cartridge sockets and real switch positions.
Coordinates are in world sixteenths measured from the front north corner.
The stage under each worker is part of the appliance, never a separate entity.
"""
from copy import deepcopy
import json
from make_power import ART, move, display, write
from iron_alloy import aliases
from iron_service import BASE, PREFIX, centre_icon, paired
from iron_power import belt, reserve
from power_forms import Form
from field_panels import engine_controls, fuel_chute, rocker


def out(m,show,original=None,extra=(),retained=()):
    """Rebuild the housing and miniature from original source, not last run's JSON.
    Preserve the binding for every functional part supplied by another workshop.
    """
    s=m.series
    stem=s+"_"+m.kind+"_"
    path=lambda key:BASE/"power"/(stem+key+".json")
    refs=dict(skin=PREFIX+"night_"+s,particle=PREFIX+"chip_"+s,print=PREFIX+"iron_marks")
    if original:
        refs["label"]=PREFIX+"print_"+s
        for key,pieces in original.parts.items():
            items=deepcopy(pieces)
            for box in items:
                for face in box["faces"].values():
                    if face["texture"]=="#print":face["texture"]="#label"
            m.parts.setdefault(key,[]).extend(items)
    for key,pieces in m.parts.items():
        assert pieces,(stem,key)
        emit=move(pieces,16-m.w) if key=="body" else pieces
        write(path(key),dict(ambientocclusion=False,textures=refs|aliases(emit),elements=emit))
    kit=[e for key in ("body",*show) for e in m.parts[key]] + list(extra)
    for key in retained:
        source=json.loads(path(key).read_bytes())
        for part in source["elements"]:
            for f in part["faces"].values():
                old=f["texture"][1:]
                new="hold_"+old
                refs[new]=source["textures"][old]
                f["texture"]="#"+new
            kit.append(part)
    kit=move(kit,(16-m.w)/2,(16-m.h)/2)
    pose=centre_icon(paired(display(m.kind)),kit)
    write(path("kit"),dict(ambientocclusion=False,textures=refs|aliases(kit),display=pose,elements=kit))


def props(m,name):
    return json.loads((BASE/"theatre"/(name+".json")).read_bytes())["elements"]


def preview_worker(x,y,z,scale,head="parting",coat="classic",eyes="duo_clear",mouth="grin",back=False):
    """One neutral pose in the inventory miniature. No second copy on a world block."""
    parts=[]
    for key,dx in (("coat_"+coat,0),("head",0),(head,0),(eyes,0),("mouth_"+mouth,0),
                   ("shoe",-.74),("shoe",.74),("hand",-2.08),("hand",2.08)):
        for piece in props(None,key):
            for point in (piece["from"],piece["to"])+((piece["rotation"]["origin"],) if "rotation" in piece else ()):
                for i,(base,pivot) in enumerate(((x,8-dx),(y,0),(z,8))):
                    point[i]=round(base+scale*(point[i]-pivot),4)
            if back:
                for i,base in ((0,x),(2,z)):
                    piece["from"][i],piece["to"][i]=(round(2*base-piece["to"][i],4),round(2*base-piece["from"][i],4))
                    if "rotation" in piece:
                        r=piece["rotation"]
                        r["origin"][i]=round(2*base-r["origin"][i],4)
                        if r["axis"]=="xz"[i//2]:r["angle"]*=-1
                mirror={"north":"south","south":"north","east":"west","west":"east"}
                piece["faces"]={mirror.get(side,side):face for side,face in piece["faces"].items()}
                for side in ("up","down"):
                    if side in piece["faces"]:piece["faces"][side]["rotation"]=180
            parts.append(piece)
    return parts


def engine(m):
    """Retro jet with a recessed two-rail cab between the firebox and flywheel."""
    turbo=m.kind=="turbo"
    m.w=32
    b=m.box
    old=Form(m.series,"generator")
    old.ports()
    old.kind=m.kind
    engine_controls(old)
    fuel_chute(old)
    # Isolated shoes and the two bottom runners. A ridge catches the skylight.
    for x in (2.18,24.26):
        b(x,.57,1.52,x+5.68,2.1,14.48,"steel",north="tread")
        b(x-.32,.91,1.41,x+5.99,1.27,14.59,"edge")
        for z in (1.2,10.36):b(x+.11,0,z,x+5.57,.79,z+4.4,"rubber")
    b(2.92,1.78,2.79,29.08,4.87,13.21,"steel",south="cool")
    b(2.68,2.26,2.14,29.32,2.84,14.13,"edge")
    # Stepped nacelle, tapering left towards a fluted turbine and FE collar.
    for x,X,y,Y,z,Z,c in (
            (16.88,27.28,3.35,13.46,2.31,13.69,"shell"),(26.82,29.14,4.04,12.88,3.52,12.48,"shell"),
            (28.86,30.77,4.8,11.86,4.28,11.72,"edge"),(30.49,31.29,5.36,11.13,5.12,10.88,"steel"),
            (3.99,11.77,3.38,12.39,3.14,13.41,"shell"),(2.03,4.37,4.45,11.51,3.99,12.67,"shell"),
            (1.11,2.54,5.41,10.57,5.11,11.88,"steel")):
        m.chamfer(x,y,z,X,Y,Z,c,min(.72,(X-x)*.28))
    # The inspection lamp is on the exhaust head, not behind the master switch.
    b(26.42,9.89,2.57,30.37,13.46,6.41,"steel",up="vents")
    m.status_at(26.88,10.29,2.14,2.98,2.64)
    for x in (17.41,24.61):
        b(x,4.14,2.09,x+.78,12.81,13.91,"edge")
        for y in (4.39,11.88):b(x-.07,y,2.01,x+.86,y+.95,3.16,"steel",north="bolt")
    b(19.08,4.93,13.26,26.57,11.86,14.37,"steel",south="silver_stamp")
    for x in (17.82,27.13):
        b(x,4.46,13.19,x+.94,11.98,14.18,"edge")
    # Machined rotor fingers. None cross the head of the new operator.
    m.disc(21.53,8.45,4.49,.89,3.22,"inside","edge",steps=11)
    m.part("rotor")
    for a in (0,-45,45):
        b(21.18,4.81,.49,21.88,12.09,.93,"pale" if not a else "copper",angle=a)
    m.disc(21.53,8.45,1.04,.105,.76,"pin","steel",steps=7)
    m.part("body")
    # Fuel door and rear service pipe. Keep the 5.34-unit aperture untouched.
    m.chamfer(4.29,3.85,1.81,11.72,10.69,3.86,"edge",.57)
    for h in (4.31,10.09):b(4.97,h,1.67,11.54,h+.39,2.36,"steel")
    b(5.11,11.13,2.21,11.35,12.53,6.78,"steel",north="cool")
    for x in (5.36,10.61):
        b(x,11.81,3.31,x+.48,13.29,10.94,"edge")
    m.collar(8.15,8.4,2.48,12.05,13.46,"steel","vents")
    m.part("fire")
    m.collar(8.15,8.4,1.84,13.44,13.68,"yellow","starlight")
    m.part("body")
    # Keep the entire stroke of the heat damper in front of this neutral
    # ribbed casing. The left edge is the old plane x=-16 in the wide model.
    b(.57,3.65,3.66,2.42,12.53,12.44,"steel",west="rib")
    b(.39,4.27,4.26,.81,11.86,11.89,"shell",west="tread")
    for z in (4.11,11.41):
        b(.26,3.94,z,.74,12.17,z+.62,"edge",west="rib")
    for y in (4.13,11.48):
        b(.23,y,4.18,.74,y+.54,11.98,"steel",west="edge")
    for z in (5.09,7.32,9.55):
        b(.24,4.91,z,.77,7.62,z+1.46,"steel",west="vents_small")
    # Side bands and crank, retained on the same piston pin as before.
    belt(m)
    # Clear rectangular working well, reinforced seat back and overhanging cowl.
    b(11.13,4.57,6.14,17.79,13.93,11.41,"blue",north="rib")
    b(11.62,5.41,1.52,17.13,6.84,7.36,"steel",north="tooth")
    b(11.85,6.63,1.13,17.1,6.94,6.78,"edge")
    b(12.74,6.94,4.39,16.26,9.81,6.31,"rubber",north="tread")
    b(12.91,7.33,3.67,16.09,7.98,5.12,"webbing")
    for x in (11.54,16.84):
        b(x,6.67,4.41,x+.39,14.57,6.78,"edge")
        b(x-.07,8.82,4.28,x+.43,9.41,6.86,"steel")
    b(11.34,13.97,1.94,17.57,14.61,8.47,"steel")
    b(11.75,14.55,2.36,17.19,15.08,9.48,"shell",up="hatch")
    b(12.47,13.86,2.22,16.51,14.02,2.96,"pale",down="bulb")
    # Unobstructed front, waist-high control plinth and actual little lever.
    b(11.86,6.89,.8,17.05,7.86,2.49,"rubber",north="rib")
    for x in (12.07,15.91):b(x,7.67,.76,x+.94,8.32,1.97,"steel",north="bolt")
    b(13.45,7.68,.74,15.51,8.11,1.88,"pale",up="dial")
    # Rear concertina cooler and two different engine crowns.
    m.part("act")
    for x in (10.13,11.39,12.65,13.91):
        b(x,4.63,11.27,x+.71,12.81,14.88,"steel",south="rib")
    m.part("body")
    if turbo:
        for x in (2.67,27.93):
            m.collar(x,9.33,2.41,11.45,14.77,"steel")
            m.collar(x,9.33,2.05,14.68,15.39,"edge")
            m.collar(x,9.33,1.54,15.28,15.94,"copper","vents_small")
            b(x-.44,9.16,11.23,x+.44,14.11,13.24,"copper")
        for x in (18.61,20.54,22.47,24.4):
            b(x,13.37,4.32,x+1.02,15.31,12.77,"edge",north="vents",up="grille")
    else:
        b(18.64,13.48,6.74,24.24,14.12,11.96,"shell",up="vents")
    out(m,("starter","mark_on","sign_live","flap","fire","rotor","act","rod","piston"),old,
        preview_worker(14.48,6.94,3.34,.88))


def alarm(m):
    # The old push-cap and optional receiver and battery pack remain in their exact places.
    b=m.box
    m.chamfer(1.7,1.7,14.55,14.3,14.3,15.99,"steel",.74,"rib")
    b(5.3,1.53,14.31,10.7,5.02,16,"rubber",south="inlet")
    b(5.97,1.59,9.86,9.96,4.26,14.69,"steel")
    b(2.6,4.14,11.26,13.4,13.88,14.69,"shell",north="vents")
    keep=len(m.items)
    for x in (4.39,11.61):
        m.disc(x,11.06,2.54,10.67,12.42,"edge","steel",steps=7)
        m.disc(x,11.06,3.04,8.91,10.98,"steel","shell",steps=7)
        m.disc(x,11.06,3.43,7.88,9.08,"pale","edge",steps=9)
        m.disc(x,11.06,3.02,7.72,7.99,"throat","steel",steps=9)
        m.part("act")
        m.disc(x,11.06,2.49,7.41,8,"speaker","steel",steps=7)
        m.part("body")
        b(x-.81,6.44,9.18,x+.81,8.82,11.46,"steel",north="rib")
        b(x-1.55,5.63,8.34,x+1.55,7.11,11.99,"edge",north="vents")
    m.items[keep:]=move(m.items[keep:],dz=1.96)
    m.parts["act"]=move(m.parts["act"],dz=1.96)
    for x in (4.51,10.83):
        b(x,4.89,5.28,x+.66,5.61,12.07,"steel",north="pin")
    b(4.48,4.81,6.52,11.52,5.38,11.55,"rubber")
    b(5.17,5.32,7.31,10.83,6.51,10.89,"blue",north="rib")
    for x in (6.2,9.08):b(x,6.51,7.25,x+.72,8.71,8.11,"pale",north="bolt")
    # Lamp tower and the worker travel with the extendable shelf.
    p=type(m)(m.series,"alarm_stage")
    p.part("alarm_stage")
    p.box(4.16,4.64,2.94,11.84,5.06,8.71,"edge",north="stripe")
    p.box(4.47,4.33,4.27,11.53,4.72,7.8,"steel",north="rib")
    for x in (4.61,10.78):
        p.box(x,5.04,3.94,x+.61,6.89,5.54,"steel",north="bolt")
        p.box(x-.28,6.78,3.61,x+.89,7.08,6.02,"hot")
    p.part("beacon_arch")
    p.box(5.87,10.63,5.94,10.13,11.24,6.71,"steel")
    p.box(7.43,5.01,6.12,8.57,11.14,6.85,"blue",north="rib")
    for x in (5.68,10.32):
        p.collar(x,5.32,1.17,10.91,11.36,"boot")
        p.collar(x,5.32,.96,11.34,12.82,"insulated","red_lens")
        p.collar(x,5.32,.76,12.78,13.11,"beacon")
        p.box(x-.39,10.69,5.58,x+.39,11.13,6.33,"edge")
    p.part("beacon_flash")
    p.collar(8,5.32,1.02,11.36,12.74,"red_lens","red_lens")
    p.collar(8,5.32,.83,12.71,13.18,"starlight")
    p.part("megaphone")
    p.box(7.76,1.13,7.21,8.24,1.66,8.84,"boot")
    for x,X,r,tex in ((7.09,8.64,.5,"pale"),(6.52,7.13,.77,"steel"),(5.79,6.59,1.12,"coat")):
        p.disc(8,1.36,r,x,X,"throat" if x==5.79 else tex,tex,steps=5)
    from iron_cast import save
    for key in ("alarm_stage","beacon_arch","beacon_flash"):
        p.parts[key]=move(p.parts[key],dy=.74)
    save(p)
    out(m,("act",),extra=move(p.parts["alarm_stage"]+p.parts["beacon_arch"],dz=2.1)+
        preview_worker(8,5.80,6.75,.83,"firehat","rescue","duo_clear","gasp"),retained=("sign_live",))


def machines(Press):
    for k in ("generator","turbo"):engine(Press("despicable",k))
    alarm(Press("despicable","horn"))
    for k in ("cell","battery","bank"):storage(Press("despicable",k))


def storage(m):
    """Three separate accumulation vessels. Reuse the ten real charge segments,
    keyed switch, six mounting faces and any legacy side emblem, not a camera.
    """
    bank=m.kind=="bank"
    cell=m.kind=="cell"
    old=Form(m.series,m.kind)
    m.w=old.w=32 if bank else 16
    m.h=old.h=16 if cell else 32
    b=m.box
    old.bed() if bank else old.legs(height=1.28,finish="blue")
    for side in ("rear","left","down")+(() if bank else ("right",)):
        old.part("body").port(side,"both")
    rocker(old)
    reserve(m)
    show=("sign_live","mark_on","rocker","act","bars8")
    if cell:
        # A low clam shell, folding handle, cooling slots and a vertical disconnect.
        m.chamfer(1.03,1.66,2.52,14.97,12.42,13.43,"shell",1.14)
        b(.81,1.74,1.54,15.19,5.17,14.32,"steel",north="stitch")
        b(2.42,5.27,1.88,13.44,11.67,3.54,"edge",north="cool")
        m.disc(8,8.52,3.11,1.45,2.42,"silver_stamp","steel",steps=9)
        for x in (4.11,11.07):
            b(x,6.91,1.08,x+.81,10.06,2.47,"rubber",north="tooth")
            m.part("act")
            b(x-.12,8.17,.92,x+.93,9.33,1.21,"copper",north="bolt")
            m.part("body")
        b(3.21,12.27,3.01,12.79,13.71,12.62,"steel",up="vents")
        m.handle(3.42,13.49,7.12,9.16,"edge",1.66)
        m.status_at(12.37,2.73,1.19,1.87,1.77)
        m.bars([(2.17+i*.95,2.72,1.26,.79,1.83) for i in range(10)],"cell")
        out(m,show,old)
        return
    if not bank:
        m.chamfer(.85,1.55,1.54,15.15,6.69,14.2,"steel",.74)
        m.chamfer(1.29,5.42,4.76,14.71,26.61,13.73,"shell",1.06)
        b(3.14,2.04,1.12,13.38,6.13,3.84,"shell",north="rib")
        m.status_at(6.11,2.9,.68,3.78,2.67)
        for x in (3.54,10.62):
            b(x,3.32,.81,x+1.91,5.23,1.51,"steel",north="bolt")
        for x in (2.79,8.64):
            b(x,6.32,2.18,x+5.33,20.13,7.74,"rubber",north="rib")
            for h in (6.19,19.37):
                b(x-.11,h,1.29,x+5.61,h+.94,7.33,"edge",north="cool")
        for x in (2.34,8.18,13.97):b(x,6.39,1.56,x+.55,20.04,3.13,"steel")
        m.bars([(3+5.79*(i%2),7.42+2.32*(i//2),1.88,4.89,2.02) for i in range(10)],"yellow")
        # Upper blister, with a working circuit breaker and a technician's bench.
        m.chamfer(1.02,19.58,5.44,15.05,29.28,14.54,"shell",.84)
        b(1.52,19.97,1.62,14.47,20.77,7.64,"steel",north="rib")
        b(2.02,20.65,5.03,8.48,28.76,7.84,"rubber",north="vents")
        b(8.43,20.69,2.37,14.22,28.62,7.63,"shell")
        b(8.83,21.32,2.09,13.72,28.09,3.48,"steel",north="tooth")
        for x in (9.27,11.96):b(x,22.09,1.76,x+1.36,27.67,3.29,"copper",north="coil")
        m.part("act")
        b(9.46,24.62,1.39,13.15,25.87,2.01,"steel",north="rib")
        b(10.71,24.31,1.08,11.89,26.18,1.56,"hot")
        m.part("body")
        b(2.19,20.67,1.28,8.46,22.08,2.04,"blue",north="stitch")
        for x in (2.62,7.18):b(x,22.01,1.14,x+.71,22.56,2.17,"knob")
        b(1.87,27.82,1.71,14.03,29.21,7.23,"edge",up="cool")
        m.handle(3.27,28.96,7.14,9.46,"steel",2.08)
        for x in (.46,14.05):
            for y in (22.31,24.1,25.89):
                b(x,y,4.23,x+1.49,y+1.04,13.42,"edge",north="rib",west="cool",east="cool")
        for x in (.61,13.78):
            b(x,12.12,5.57,x+1.61,20.44,12.91,"steel",west="cool",east="cool")
            for h in (12.36,19.53):b(x-.17,h,5.3,x+1.78,h+.67,13.23,"edge")
        extra=preview_worker(5.34,20.77,3.6,.93,"hardhat","electric","solo_clear","lip")
        out(m,show,old,extra)
        return
    # A two-cell induction bank with double end-caps and a raised gangway.
    b(1.32,2.12,4.03,30.68,29.47,13.93,"steel")
    b(.36,29,.72,31.64,31.69,15,"shell",north="stripe",up="cool")
    b(2.36,2.21,1.31,29.73,9.17,5.41,"blue",north="cool")
    m.status_at(24.67,4.44,.78,3.71,3.32)
    m.bars([(4.28+i*1.89,4.23,.89,1.69,3.64) for i in range(10)],"cell")
    for x in (3.66,10.19,16.72,23.25):
        m.chamfer(x,9.33,1.16,x+5.19,20.23,7.11,"shell",.89)
        b(x+.51,10.69,.99,x+4.68,19.1,1.54,"steel",north="rib")
        b(x+1.31,10.52,.62,x+3.89,19.34,1.37,"copper",north="coil")
        for h in (11.59,14.29,16.99):
            b(x+.27,h,.54,x+4.92,h+.49,1.9,"blue")
    for x in (3.61,20.26):
        b(x,20.06,1.16,x+8.13,28.93,6.17,"edge",north="cool")
        b(x+.98,20.79,.93,x+7.13,28.21,1.47,"shell",north="hatch")
    b(11.38,20.08,4.91,20.62,28.94,8.31,"steel",north="vents")
    b(11.36,19.88,.63,20.64,20.76,6.47,"blue",north="rib")
    b(11.99,20.63,.66,20.01,21.61,1.46,"edge",north="cool")
    for x in (12.07,18.42):b(x,21.28,.6,x+1.51,22.57,2.39,"blue",north="bolt")
    m.part("act")
    for x in (4.66,21.31):
        b(x,23.41,.63,x+6.01,24.62,1.06,"steel",north="rib")
        b(x+2.03,23.07,.47,x+3.98,24.91,.73,"copper",north="bolt")
    m.part("body")
    extra=preview_worker(16,20.76,2.98,1.02,"headset","classic","solo_clear","lip")
    out(m,show,old,extra)
