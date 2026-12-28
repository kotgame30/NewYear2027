"""НИИ «Мороз». Replacement shells for the existing 'standard' item and block IDs.
The whole shop works in physical model coordinates, north is the service side.
'device' and 'power' still use their original public state and attachment points.
"""
from copy import deepcopy
from math import sqrt
import json
from make_power import ART, display, move, write
from iron_service import paired, centre_icon
from surfaces import resolve
from iron_alloy import aliases
import iron_porcelain as fired
import iron_department as shop

ROOT=ART/"models/block"
POWER=ROOT/"power"
PREFIX="frostbases:block/power/"
STOCK={"skin":PREFIX+"night_standard","print":PREFIX+"iron_marks",
       "porcelain":PREFIX+"iron_porcelain","engraving":PREFIX+"iron_engraving",
       "department":PREFIX+"iron_department",
       "lamp":"frostbases:block/amber","label":PREFIX+"print_standard"}


def model(path,parts,parent=None,pose=None,extra=None):
    """Emit only referenced materials. Do not touch the other two manufacturers."""
    refs=STOCK|aliases(parts)|(extra or {})
    used={q["texture"][1:] for p in parts for q in p["faces"].values()}
    spec={"ambientocclusion":False,"textures":{"particle":PREFIX+"chip_standard"}|
          {k:refs[k] for k in sorted(used)}}
    if parent:spec["parent"]="frostbases:block/"+parent
    if pose:spec["display"]=centre_icon(paired(pose),parts)
    spec["elements"]=parts if path.parent.name in ("power","entrance") else resolve(parts)
    write(path,spec)


def emit(m,show,preview=(),extra=None):
    """Static shells start at the foot of the root cell. Moving parts share
    a common root on the western edge of the complete assembly."""
    path=lambda key:POWER/("standard_"+m.kind+"_"+key+".json")
    for key,parts in m.parts.items():
        assert parts,(m.kind,key)
        if key.startswith("nii_"):
            model(ROOT/"theatre"/(key+".json"),parts,extra=extra)
        else:
            model(path(key),move(parts,16-m.w) if key=="body" else parts,extra=extra)
    kit=[e for key in ("body",*show) for e in m.parts[key]]+list(preview)
    kit=move(kit,(16-m.w)/2,(16-m.h)/2,-5 if m.kind in ("meter","call") else 0)
    pose=display(m.kind)
    pose["gui"]["rotation"]=[18,332,0] if m.kind=="dummy" else [21,207,0]
    model(path("kit"),kit,pose=pose,extra=extra)


def headlamp(m,x,y,z,w,h):
    m.box(x,y,z,x+w,y+h,z+.17,"p_amber",bright=11)
    m.items[-1]["faces"]["north"]={"texture":"#lamp","uv":[0,0,16,16]}


def pilot(m,x,y,z,r,*,off="off",low="low",live="live",dark="on"):
    """Different shapes as well as colours. The same four existing lamp states."""
    b=m.box
    b(x-r-.17,y-r-.17,z+.06,x+r+.17,y+r+.17,z+1.24,"p_iron",north="p_stud")
    for part,tex in (("dark",dark),("off",off),("live",live),("low",low)):
        m.part("sign_"+part)
        b(x-r,y-r,z,x+r,y+r,z+.09,"p_ink",north="s_"+tex,bright=13 if part in ("live","low") else 0)
    m.part("body")


def frame(m,x,y,z,X,Y,Z,c,cut=.45,front=None,rear=None):
    """Rolled corners. Retain the UV of the entire plate across the shoulders."""
    h=Y-y
    assert 0<cut<min(h,X-x)/2
    for a,d,i in ((y,y+cut,cut),(y+cut,Y-cut,0),(Y-cut,Y,cut)):
        uv=(i/(X-x),1-(d-y)/h,1-i/(X-x),1-(a-y)/h)
        m.box(x+i,a,z,X-i,d,Z,c,north=(front or c,uv),south=(rear or c,uv),
              up=c if a>y else None,down=c if d<Y else None)


def bezel(m,x,y,z,w,h,d,c,ink,*,bright=0):
    """Recessed CRT with a raised rubber lip. Corners are part of the tube."""
    cut=min(w,h)*.081
    b=m.box
    frame(m,x-.27,y-.28,z+.13,x+w+.27,y+h+.28,z+d,c,cut+.13)
    for a,t,i in ((y,y+cut,cut),(y+cut,y+h-cut,0),(y+h-cut,y+h,cut)):
        b(x+i,a,z,x+w-i,t,z+.19,c,bright=bright,north=(ink,(i/w,1-(t-y)/h,1-i/w,1-(a-y)/h)))


def tube(m,x,y,z,w,h,key,*,bright=0):
    """Moving raster. The unlit envelope is a separate, permanent solid."""
    for a,d,i in ((0,.074,.076),(.074,.926,0),(.926,1,.076)):
        m.box(x+i*w,y+a*h,z,x+(1-i)*w,y+d*h,z+.03,"p_ink",north=(key,(i,1-d,1-i,1-a)),bright=bright,
              south=None,east=None,west=None,up=None,down=None)


def loop(m,x,y,r,t,z,Z,c,steps=11):
    """Hollow annulus for the handwheel or the rim of a flywheel."""
    pitch=2*r/steps
    for j in range(steps):
        h=(j+.5)*pitch-r
        outer=sqrt(max(0,r*r-h*h))
        inner=sqrt(max(0,(r-t)*(r-t)-h*h))
        # Two adjacent slices always meet, even on a thin rolled rim.
        if inner and abs(h)+pitch<r:
            inner=min(inner,max(0,sqrt(r*r-(abs(h)+pitch)**2)-.18))
        y0=y-r+j*pitch
        for a,b in (((-outer,-inner),(inner,outer)) if inner else ((-outer,outer),)):
            m.box(x+a,y0,z,x+b,y0+pitch,Z,c)


def core(m):
    # Independent sleepers. There is daylight under the centre of the base.
    m.part("base")
    b=m.box
    for x in (.46,11.94):
        b(x,.06,1.08,x+3.6,.85,15.28,"p_rubber",north="p_feet")
        b(x+.11,.77,.94,x+3.49,2.44,15.51,"p_iron",north="p_panel",south="p_guard")
        b(x+.55,2.26,1.28,x+3.05,3.8,14.2,"p_steel")
        for z in (.69,15.34):
            b(x+.91,.95,z,x+2.69,2.56,z+.47,"p_iron",north="p_bolt",south="p_bolt")
        for y in (1.81,3.13):
            b(x+.31,y,2.54,x+3.3,y+.32,13.85,"p_oil")
    frame(m,1.08,2.94,2.73,14.92,14.45,13.64,"d_deep",.96,"p_guard")
    frame(m,.78,13.51,1.45,15.22,14.61,14.76,"d_jade",.37)
    # The upper instrument sits on two rubber shock mounts above the supply.
    # A narrow neck leaves daylight between the two separate castings.
    for x in (2.14,10.39):
        b(x,14.49,3.26,x+3.47,15.07,13.28,"d_rim")
        b(x+.31,14.94,3.61,x+3.16,16,12.93,"p_rubber",north="p_fins")
    b(5.41,14.5,6.13,10.59,16,12.91,"p_iron")
    # Real inward-facing FE sockets. White ceramic glands and compression rings.
    for x,X in ((.05,1.61),(14.39,15.95)):
        b(x,4.52,4.57,X,11.56,11.43,"p_iron",west="p_rivets",east="p_rivets")
    for x in (0,15.91):b(x,5,5,x+.09,11,11,"p_rubber",east="both",west="both")
    b(4.6,.28,4.68,11.4,3.95,11.32,"p_iron",north="p_feet")
    b(4.54,.59,4.63,11.46,.92,11.41,"p_steel")
    b(5,0,5,11,.33,11,"p_ink",down="both")
    b(4.36,4.39,13.11,11.64,11.61,15.47,"p_iron",south="p_panel")
    b(4.77,4.76,15.33,11.23,11.23,15.86,"p_rubber")
    b(5,5,15.77,11,11,16,"p_shadow",south="both")
    for x in (2.12,12.58):
        b(x,3.71,13.2,x+1.3,14.72,14.58,"p_rubber")
        for y in (4.38,11.28):
            b(x-.34,y,13.27,x+1.64,y+1.53,14.87,"p_cream",south="p_insulator")
        b(x-.17,9.78,13.37,x+1.47,10.36,14.8,"p_brass")
    b(4.74,11.71,13.37,11.26,13.31,13.93,"p_sage",south="p_grill")
    # Two-pole bakelite breakers next to the stamped inspection cover.
    frame(m,.85,3.25,1.96,15.15,13.94,3.37,"d_jade",.88)
    frame(m,6.03,4.02,1.61,14.13,13.41,2.31,"d_deep",.56)
    b(6.43,5.39,1.38,13.73,12.98,2.04,"d_milk",north="d_crest")
    b(6.63,4.32,1.44,13.53,5.09,2.03,"p_iron",north="p_vent")
    b(2.06,4.42,1.56,5.98,13.08,2.36,"d_milk",north="p_panel2")
    b(2.49,5.02,1.35,5.62,6.09,1.67,"d_deep",north="d_power")
    for x in (2.56,4.41):
        b(x,6.11,1.36,x+1.11,11.82,2.04,"p_iron",north="p_mat")
        b(x+.31,7.77,.68,x+.89,10.52,1.71,"p_tin",angle=22.5,axis="x")
        b(x-.12,9.15,.22,x+1.23,10.54,1.07,"p_bakelite",north="p_handle")
    for x in (.65,14.36):
        for y in (4.48,11.46):
            b(x-.13,y,.51,x+1.13,y+1.31,2.46,"d_deep",north="p_slot")
        b(x+.09,5.11,.16,x+.91,12.11,.95,"d_rim")
        b(x+.02,6.38,.05,x+.98,10.84,1.02,"p_bakelite")
        for y in (6.14,10.82):b(x-.01,y,.08,x+1.01,y+.31,1.05,"d_rim")
    # The upper instrument comprises two separate cases. Offset tube, pressure
    # ring, sun visor, carriage bolts. The tube does not change size on power loss.
    m.part("head")
    frame(m,.69,0,2.23,15.31,1.88,14.68,"d_deep",.49)
    frame(m,5.28,.64,1.9,15.86,13.81,14.29,"d_jade",1.17,"d_jade","d_mint")
    frame(m,6.05,2.43,13.82,14.86,12.62,15.39,"d_deep",.74)
    b(6.58,3.43,15.18,14.18,11.92,15.56,"p_oil",south="d_intake")
    for z in (4.09,12.28):
        b(5.77,13.19,z,15.04,14.11,z+.84,"d_mint")
    # Short folding handle across the heat shield.
    for x in (7.36,12.27):
        b(x,13.37,7.23,x+1.31,15.39,8.94,"p_iron",north="p_bolt")
    b(7.41,14.95,7.45,13.43,15.62,8.81,"d_rim")
    b(8.43,14.78,7.39,12.46,15.8,8.88,"p_bakelite",north="p_handle")
    frame(m,5.6,2.92,1.21,15.41,11.61,3.16,"p_iron",.74,"p_rubber")
    bezel(m,6.36,3.85,1.14,8.29,6.78,1.21,"p_shadow","s_glass")
    for x in (5.54,14.87):
        b(x,3.61,.54,x+.57,11.53,2.92,"d_mint")
        for y in (4.11,10.01):b(x-.035,y,.43,x+.61,y+.65,1.36,"p_steel",north="p_stud")
    # Glare visor with the original brush name. The lower return of the
    # black boot is continuous across the front of the ray tube.
    frame(m,5.07,11.25,.25,15.93,13.88,4.76,"d_milk",.43)
    b(6.84,11.36,.16,14.34,13.76,.71,"d_milk",north="d_polyus")
    b(5.98,11.02,.08,15.03,11.44,1.53,"p_ink")
    b(6.09,3.04,.47,14.92,3.72,1.63,"p_rubber")
    b(6.52,1.19,1.49,14.46,2.64,2.37,"d_deep",north="p_vent")
    b(15.61,2.48,4.19,15.97,11.92,12.93,"d_mint",east="d_intake")
    # The handwritten line really does extend from underneath the riveted plate.
    frame(m,.16,.89,1.75,5.26,13.37,13.76,"d_milk",.79)
    frame(m,.38,11.19,.96,5.19,13.57,5.07,"d_milk",.39)
    b(.77,11.5,.87,4.77,13.11,1.45,"d_milk",north="d_source")
    b(.61,1.58,13.41,5.92,9.96,15.04,"p_cream",south="s_pencil")
    b(.71,7.78,14.78,5.76,12.29,15.27,"p_brass",south="s_archive")
    for key,y,Y in (("base",10.29,16),("head",0,6.45)):
        m.part(key)
        b(12.04,y,14.67,12.64,Y,15.85,"p_rubber")
        h=4.82 if key=="head" else 10.36
        b(11.87,h,13.32,12.8,h+1.11,15.93,"p_steel",south="p_grommet")
    m.part("head")
    b(.05,3.23,4.2,.42,9.26,10.84,"p_steel",west="d_core_id")
    b(.04,10.26,3.66,.47,11.66,11.49,"d_mint",west="p_vent")
    m.disc(2.94,8.73,2.04,1.21,2.07,"s_volts","p_iron",steps=9)
    b(1.35,2.42,1.44,4.44,5.96,2.07,"p_iron",north="p_mat")
    b(1.67,4.16,1.08,4.14,5.66,1.74,"p_steel",north="p_rubber")
    headlamp(m,1.94,4.39,.94,1.91,1.05)
    for x in (1.86,3.52):
        b(x,2.73,1.07,x+.54,3.68,1.66,"p_ceramic")
    m.part("control")
    b(2.83,8.37,1.09,3.05,10.27,1.19,"p_ink")
    b(2.83,9.79,1.052,3.05,10.33,1.13,"p_red")
    b(2.61,8.42,.97,3.27,9.05,1.18,"p_iron",north="p_bolt")
    m.part("nii_relay")
    b(1.99,2.97,.64,3.92,3.46,1.14,"p_brass")
    b(2.42,2.77,.48,3.48,3.63,.93,"p_iron",north="p_stud")
    for key in ("chart","alert","broken"):
        m.part("nii_"+key)
        tube(m,6.36,3.85,1.085,8.29,6.78,"s_"+key,bright=12)
    m.part("nii_trace")
    b(6.4,7.12,1,14.61,7.36,1.08,"p_light",bright=15)
    return ["nii_chart","nii_relay"]


def device(m,extras,kind,display_dir=None):
    """In-world blocks and the item share the same rest pose and mounting points."""
    kit=[]
    parts=dict(m.parts)
    parts.pop("body",None)
    for key,items in parts.items():
        if key.startswith("nii_"):
            model(ROOT/"theatre"/(key+".json"),items)
            if key not in extras:continue
        else:model(ROOT/"device"/("standard_"+key+".json"),items,kind+"_shell")
        if kind=="core":
            kit+=move(items,dy=-8 if key=="base" else 8)
        else:
            for piece in deepcopy(items):
                for v in [piece["from"],piece["to"]]+([piece["rotation"]["origin"]] if "rotation" in piece else []):
                    v[0],v[1]=round(v[0]*2-8,5),round(v[1]*2-8,5)
                kit.append(piece)
    base=display_dir or ROOT
    pose=json.loads((base/(kind+"_shell.json")).read_bytes())["display"]
    pose["gui"]["rotation"]=[19,208,0]
    model(ROOT/(kind+"_standard.json"),kit,kind+"_shell",pose=pose)


def retool(Press,source=None,first=False):
    fired.paint(ART)
    shop.paint(ART)
    m=Press("standard","core")
    device(m,core(m),"core",source)
    m=Press("standard","vault")
    device(m,vault(m),"vault",source)
    from iron_plant import engine,store,dynamo
    for kind in ("generator","turbo"):
        engine(Press("standard",kind),source)
    if first:return
    for kind in ("cell","battery","bank"):
        store(Press("standard",kind))
    dynamo(Press("standard","crank"))
    import iron_switchgear
    iron_switchgear.install(Press)
    import iron_bulkheads
    iron_bulkheads.install(Press,source)
    import iron_bench
    iron_bench.install(Press)
    import iron_castings
    iron_castings.install(Press)
    import iron_manifold
    iron_manifold.install(Press)
    import iron_armour
    iron_armour.install(Press)
    import iron_weather
    iron_weather.install(Press)


def vault(m):
    """Two solid leaves turn on the existing hinges. X and Y double in-world.
    Keep the lock within one leaf after its sideways transfer, and leave the
    last 1.65 depth units for a solid back. No relation to the vault contents.
    """
    b=m.part("case").box
    # Deep welded shoe. Contrasting bands at the reveal show the wall thickness.
    frame(m,.53,.42,14.01,15.47,15.43,15.54,"p_iron",.39,"d_moss","d_moss")
    b(1.48,1.26,15.37,14.52,14.83,15.71,"d_khaki",south="d_armoured")
    b(5.96,9.3,15.67,10.04,13.07,15.84,"p_steel",south="d_vault_id")
    for x in (2.43,12.86):
        b(x,1.21,15.62,x+.72,14.55,15.9,"p_iron")
        for y in (1.42,13.61):b(x-.07,y,15.81,x+.79,y+.83,15.99,"p_steel",south="p_bolt")
    # Broad shoulder and a plated sill. The hinge bosses interrupt the silhouette.
    frame(m,.09,13.19,1.43,15.91,15.18,15.31,"d_moss",.76)
    frame(m,1.36,13.29,1.02,14.64,15.58,4.14,"d_khaki",.37)
    b(1.78,13.34,.83,14.22,13.59,2.14,"p_steel")
    b(4.09,15.07,4.45,11.91,15.52,13.81,"d_moss")
    b(.4,.25,.93,15.6,1.76,15.66,"p_iron",north="p_rubber")
    b(1.38,1.51,.71,14.62,1.88,3.98,"p_steel")
    b(3.43,.57,.53,12.57,1.34,1.58,"d_moss",north="p_feet")
    frame(m,4.01,13.65,.39,11.99,15.84,5.27,"d_moss",.32,"d_reserve")
    for x in (2.11,12.56):
        b(x+.06,13.88,.29,x+1.15,14.97,1.49,"p_iron",north="p_bolt")
        # Lifting eyes cast into the case. They are never tied to a door leaf.
        b(x-.7,14.18,.41,x+1.82,14.73,14.44,"d_moss")
        for z in (4.32,11.58):
            for a in (x-.7,x+1.26):b(a,14.72,z,a+.56,15.94,z+1.42,"p_steel")
            b(x-.62,15.62,z+.12,x+1.74,16,z+1.31,"p_steel")
    for j,key in enumerate(("right","left")):
        def face(x,y,z,X,Y,Z,c,**kw):
            if j:x,X=16-X,16-x
            b(x,y,z,X,Y,Z,c,**kw)
        m.part("case")
        face(.27,.01,1.02,2.58,1.54,15.41,"p_iron",north="p_seam")
        face(.57,.4,.83,1.64,1.46,2.07,"p_steel",north="p_stud")
        face(.32,1.39,1.91,1.44,14.73,15.35,"d_moss")
        face(.21,1.14,1.01,1.84,14.41,3.78,"p_iron",north="d_moss")
        face(1.29,1.79,4.13,1.56,13.65,14.75,"p_ink")
        face(.08,1.53,4.21,.47,13.77,14.06,"d_khaki",east="d_armoured",west="d_armoured")
        for y in (2.24,12.25):
            face(.03,y,3.29,.57,y+.55,14.73,"p_iron")
        for z in (5.21,12.06):
            face(.01,2.75,z,.49,12.26,z+1.05,"d_moss")
        # Paired pilot windows use the original display variant (never item state).
        face(.34,6.17,.69,1.69,8.48,1.44,"p_ink",north="p_guard")
        headlamp(m,14.58 if j else .54,6.47,.56,.88,1.68)
        face(.32,8.41,.4,1.73,8.78,1.32,"p_steel")
        # Constant interior lining, no changing shelves or stacks.
        face(1.26,3.14,13.78,2.9,11.86,14.18,"p_tin",north="p_rib")
        face(1.74,12.57,6,2.43,13.46,14.19,"p_iron")
        # Barrels wrap the pivot at x=2.2. Outer two knuckles fixed, centre turns.
        for y in (4.72,10.07):
            m.part("case")
            face(.14,y-.58,1.17,2.13,y+.58,3.65,"d_moss")
            face(.41,y-.34,.85,1.09,y+.34,1.66,"p_steel",north="p_stud")
            for h in (y-1.02,y+.61):
                face(1.35,h,1.71,2.55,h+.4,4.46,"p_steel")
                face(1.57,h,1.37,2.39,h+.4,2.11,"p_brass")
            face(1.84,y-1.17,2.79,2.56,y+1.17,4.38,"p_iron")
            m.part(key)
            face(1.76,y-.57,1.68,3.72,y+.57,4.64,"d_moss")
            face(1.69,y-.57,1.18,2.62,y+.57,2.61,"p_tin")
            face(1.96,y-.57,.98,2.35,y+.57,1.48,"p_steel")
            face(2.63,y-.41,1.67,3.76,y+.41,2.28,"p_steel")
            face(3.18,y-.26,1.56,3.73,y+.26,1.97,"p_iron",north="p_stud")
        # A stepped metal edge, asbestos-coloured lining and black compression seal.
        m.part(key)
        face(2.32,1.99,2.51,7.982,13.08,4.07,"p_iron")
        face(2.42,2.06,2.27,7.91,13.01,3.24,"d_khaki")
        # Reinforcement beads run above and below the travelling carriage.
        # Their ends are cropped so the locking rods can still slide through.
        for y in (3.72,10.64):
            face(2.83,y,1.94,7.62,y+.39,2.54,"d_moss")
            face(3.02,y+.27,1.83,7.49,y+.45,2.47,"d_khaki")
        for y in (2.24,11.28):
            face(4.53,y,2.06,7.43,y+1.34,2.39,"d_moss")
            face(4.73,y+.14,2.01,7.31,y+1.2,2.22,"d_khaki")
        if not j:
            # Inventory stencil on the non-travelling door. It remains visible
            # at a glance while the folded fire tag stays hidden until opening.
            face(2.53,5.38,2.21,5.21,9.26,2.43,"d_khaki",north="d_steel17")
        else:
            face(3.09,5.81,2.22,5.14,8.92,2.45,"d_khaki",north="d_seal")
            face(4.88,11.47,1.94,7.17,12.34,2.34,"d_moss",north="p_rib")
        face(2.63,2.22,3.99,7.91,12.84,4.51,"p_rubber")
        face(2.7,2.38,4.34,7.77,12.68,5.08,"p_steel",south="p_guard")
        face(2.99,2.63,4.92,7.58,12.43,5.28,"d_moss",south="d_armoured")
        face(7.64,2.1,2.19,7.92,12.91,2.69,"p_iron")
        face(7.7,2.78,3.26,7.98,12.41,4.65,"p_tin")
        face(6.19,2.47,5.15,6.49,12.41,5.55,"p_steel")
        for y in (3.15,6.15,9.18,11.89):
            face(7.58,y,3.45,7.987,y+.33,4.28,"p_iron",**{("west" if j else "east"):"p_bolt"})
            face(5.96,y,5.25,6.76,y+.32,5.68,"p_iron")
        if not j:
            # Folded over the end of the door behind the travelling lock.
            # When closed the lock hides the tag. A side-on print would face
            # the back wall as the doors fold inwards.
            face(7.88,6.08,2.24,7.996,8.52,4.89,"p_cream")
            face(5.96,6.08,2.19,7.985,8.52,2.34,"p_cream",north="s_firetag")
        else:
            face(3.01,5.8,5.24,5.26,8.35,5.54,"p_steel",south="p_label")
        for y in (2.79,11.98):
            m.part("case")
            face(1.09,y-.61,.78,2.19,y+.61,2.69,"p_steel",north="p_guard")
            face(1.27,y-.32,.64,1.91,y+.32,1.32,"p_iron",north="p_slot")
            m.part(key)
            face(2.28,y-.46,1.98,5.45,y+.46,2.72,"p_iron",north="p_mat")
            face(3.29,y-.56,1.08,4.19,y+.56,2.51,"p_oil",north="p_guard")
            for a in (y-.64,y+.4):face(3.17,a,.95,4.27,a+.24,2.36,"p_steel")
            m.part("piston_"+key)
            face(1.67,y-.31,1.29,3.96,y+.31,1.94,"p_tin")
            face(2.22,y-.334,1.21,2.53,y+.334,1.96,"p_brass")
            face(2.61,y-.328,1.19,2.76,y+.328,1.98,"p_ink")
    m.part("case")
    b(5.41,8.96,13.91,10.59,12.11,14.57,"p_iron",north="p_guard")
    for y in (2.63,3.12,3.61):
        b(3.43,y,13.73,12.57,y+.26,14.16,"p_oil")
    for x in (4.11,11.38):
        b(x,4.26,13.72,x+.51,12.84,14.56,"p_iron")
    b(6.41,5.56,13.62,9.59,8.46,14.37,"p_steel",north="p_label")
    b(6.44,10.92,13.42,9.56,11.69,14.15,"p_ink")
    headlamp(m,6.69,11.14,13.29,2.62,.31)
    # Centre wheel rides on two guide shoes. The dial below records public lock travel.
    m.part("ring")
    b(7.68,3.93,1.57,8.32,5.62,2.17,"p_steel")
    m.disc(8,3.08,1.16,.54,1.98,"s_scale","p_iron",steps=9)
    m.part("index")
    b(7.88,2.99,.33,8.9,3.17,.52,"p_ink")
    b(7.85,2.93,.18,8.15,3.23,.41,"p_steel",north="p_bolt")
    m.part("ring")
    m.disc(8,7.3,2.64,1.44,2.18,"s_ring","p_ink",steps=13,back="s_bearing")
    loop(m,8,7.3,2.71,.37,.52,1.67,"d_rim",steps=15)
    for x,y in ((5.52,7.3),(10.48,7.3),(8,4.83),(8,9.77)):
        b(x-.31,y-.31,.41,x+.31,y+.31,1.32,"p_iron",north="p_bolt")
    m.part("wheel")
    loop(m,8,7.3,2.09,.47,.21,1.19,"d_red",steps=15)
    for angle in (-22.5,22.5):
        b(7.82,5.56,.36,8.18,9.04,1.25,"d_oxide",angle=angle)
    b(6.24,7.11,.33,9.76,7.49,1.24,"d_oxide")
    m.disc(8,7.3,.74,.15,1.58,"p_lock","p_brass",steps=7)
    b(7.69,8.81,.06,8.31,9.34,.61,"p_bakelite",north="p_handle")
    return []
