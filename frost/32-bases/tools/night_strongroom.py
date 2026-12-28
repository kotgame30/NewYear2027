"""Profile the old armoured cabinets in model space.
The original display decals, state substitutions and in-cabinet characters
are left intact. Components behind the lock move with the correct leaf.
"""
from foundry_stock import Cast, SERIES, publish, read, marked, ROOT, move
from copy import deepcopy

def sides(elems,scale=1,shift=0):
    # Recess the service panels without shifting the opening or the front
    # hinge centres. Shared edges and cropped decals use the same mapping.
    for e in elems:
        for v in [e["from"],e["to"]]+([e["rotation"]["origin"]] if "rotation" in e else []):
            x=(v[0]-shift)/scale
            if 0<=x<1.38:x=.43+x*(.95/1.38)
            elif 14.62<x<=16:x=15.57-(16-x)*(.95/1.38)
            else:continue
            v[0]=round(x*scale+shift,6)
    return elems

def part(m,key,parts,wide=False):
    p=ROOT/"device"/(m.series+"_"+key+".json")
    fit=sides if key in ("head","base","case") and not any(marked(e) for e in read(p)["elements"]) else None
    publish(p,m.series,parts,True,fit=fit)
    if not wide:return move(parts,dy=8 if key=="head" else -8)
    kit=deepcopy(parts)
    for e in kit:
        for v in [e["from"],e["to"]]+([e["rotation"]["origin"]] if "rotation" in e else []):
            v[0],v[1]=round(v[0]*2-8,5),round(v[1]*2-8,5)
    return kit

def release(m,wide):
    extra=[]
    for name,pieces in m.parts.items():
        if name!="body":extra+=part(m,name,pieces,wide)
    p=ROOT/(m.kind+"_"+m.series+".json")
    doc=read(p)
    fit=None if any(marked(e) for e in doc["elements"]) else (
        (lambda e:sides(e,2,-8)) if wide else sides)
    pose=doc.get("display") or read(ROOT/(m.kind+"_shell.json"))["display"]
    pose["gui"]["rotation"]=[20,208 if wide else 204,0]
    publish(p,m.series,extra,True,pose,fit)

def edges(m,side):
    def press(a,y,z,A,Y,Z,key,face=None,**kw):
        x,X=(16-A,16-a) if side else (a,A)
        if face:kw["east" if side else "west"]=face
        m.box(x,y,z,X,Y,Z,key,**kw)
    return press

def core(m):
    b=m.box
    m.part("base")
    for side in range(2):
        rail=edges(m,side)
        # Cabinet stands on pads. Do not frame the side or rear FE jack
        # with a second socket that cannot be connected.
        for z in (2.12,12.38):
            rail(.21,.56,z,1.52,2.14,z+1.49,m.metal,"f15_screw",down="f15_gasket")
            rail(.37,12.51,z,1.91,13.63,z+1.45,m.band,"f15_screw")
        if m.crew:
            for j in range(3):
                rail(.05,11.86+j*.89,3.54,.79,12.22+j*.89,12.49,"f15_steel",angle=-22.5 if side else 22.5,axis="z")
            rail(.12,2.12,3.07,.72,13.93,3.83,m.shell,"f15_gland")
        elif m.lab:
            rail(.13,2.41,12.68,1.84,14.33,13.73,m.metal,"f15_roll")
            for y in (4.72,10.86):
                rail(.04,y,12.17,1.31,y+1.31,14.22,m.band,"f15_screw")
        else:
            rail(.24,13.64,4.09,.86,14.43,11.59,"p_tin","p_slot")
    if not (m.crew or m.lab):
        # Paired rear connectors between the oscilloscope and its base.
        for x in (4.31,12.54):
            b(x-.41,10.68,13.6,x+.41,16,15.48,"p_bakelite",up=None)
            b(x-.66,12.01,13.92,x+.66,13.63,15.88,"p_brass",south="f15_gland")
    m.part("head")
    if m.crew:
        for side in range(2):
            q=edges(m,side)
            q(.28,3.27,4.05,.75,9.87,10.08,m.metal,"f15_carbon")
            for y in (3.19,9.39):
                q(.08,y,3.89,.94,y+.62,10.29,m.edge)
                q(.04,y-.08,4.26,.81,y+.71,5.04,"f15_rubber","f15_screw")
            # Four outward-canted vents in the blind cheek, attached to
            # the frame behind the miniature control room.
            for j in range(4):
                q(.13,4.56+j*1.16,4.79,.61,4.94+j*1.16,9.57,m.shell,angle=-22.5 if side else 22.5,axis="z")
            q(.03,4.11,10.34,1.04,9.71,11.12,m.metal)
        b(3.43,9.94,14.21,12.57,10.53,15.61,m.edge)
        for x in (2.73,11.94):
            b(x,2.42,14.51,x+1.31,11.22,15.58,m.metal,south="f15_gland")
        b(7.24,10.09,15.43,8.76,10.38,15.81,"f15_amber")
    elif m.lab:
        # Keep the whole side oscilloscope. A four-post return to the
        # aerial at the back is external, off the number scale.
        for side in range(2):
            q=edges(m,side)
            for z in (3.38,11.75):
                q(.17,1.99,z,3.67,10.11,z+.55,m.metal)
                for y in (2.13,5.23,9.39):
                    q(.04,y,z-.18,2.81,y+.8,z+.87,m.band,"f15_screw")
        for x,h in ((1.38,12.21),(13.36,9.83)):
            b(x,2.18,13.68,x+.96,h,14.97,m.metal,south="f15_roll")
            b(x-.28,h-.43,13.17,x+1.18,h+.66,15.35,"f15_bronze",south="f15_screw")
        b(12.99,4.22,15.24,14.74,7.99,15.72,m.edge,south="f15_mesh")
    else:
        for x in (4.31,12.54):
            b(x-.41,0,13.72,x+.41,3.19,15.48,"p_bakelite",down=None)
            b(x-.66,2.33,13.87,x+.66,3.69,15.81,"p_ceramic",south="p_bolt")
        for side in range(2):
            q=edges(m,side)
            for z in (2.59,12.08):
                q(.13,2.01,z,.97,12.39,z+.66,"p_tin" if not side else "p_steel")
                for y in (2.31,11.17):
                    q(.04,y,z-.23,.88,y+.87,z+.87,"p_iron","p_bolt")
            if side:
                for i in range(5):
                    q(.07,3.71+1.32*i,4.46,.63,4.17+1.32*i,11.74,"p_steel",angle=-22.5 if side else 22.5,axis="z")
        b(2.07,8.57,14.33,5.71,11.73,15.81,"p_ink",south="p_fins")
        b(2.41,10.81,14.67,5.36,11.25,15.89,"p_tin")
    release(m,False)

def vault(m):
    b=m.box
    m.part("case")
    for side in range(2):
        q=edges(m,side)
        if m.crew:
            # Faceted helmet over the staff booth, airflow through the two
            # recessed sides. Clear the rear laundry line and front window.
            for j in range(4):
                q(.11,5.17+1.36*j,4.62,.57,5.56+1.36*j,12.58,m.metal,angle=22.5 if side else -22.5,axis="z")
            for z in (3.14,13.21):
                q(.17,1.66,z,.72,14.57,z+1.05,m.edge)
                q(.04,1.42,z-.16,.86,2.77,z+1.21,m.metal,"f15_screw")
                q(.04,12.26,z-.16,.86,13.61,z+1.21,m.metal,"f15_screw")
            q(.31,14.01,2.59,2.21,14.97,14.39,m.edge)
            q(.67,14.64,3.21,2.73,15.57,13.81,m.metal,"f15_gland")
        elif m.lab:
            # Insulated link to the hinge. Opposite sides get different
            # trunk lengths and service doors.
            z=4.79 if side else 11.83
            q(.16,2.01,z,.88,13.53,z+.59,m.band)
            for y in (3.92,7.36,10.82):
                q(.03,y,z-.32,.78,y+.74,z+.95,m.metal,"f15_screw")
            for j in range(3):
                q(.09,2.11+j*.6,5.57,.82,2.41+j*.6,11.38,m.metal if side else m.shell)
            if not side:
                q(.09,10.21,6.51,.64,13.14,10.76,"f15_tin","f15_theory")
                q(.035,12.83,7.99,.23,13.38,9.28,m.band)
        else:
            # Tongue-and-groove armoured walls edged with caps and six
            # recessed anchor heads. The original safe number remains clear.
            for z in (3.74,13.97):
                q(.11,1.01,z,.89,14.72,z+.78,"p_iron")
                for y in (1.31,7.21,13.58):
                    q(.02,y,z-.13,.56,y+.68,z+.91,"p_steel","p_bolt")
            for y in (2.29,12.31):
                q(.07,y,4.15,.66,y+.55,14.31,"p_iron")
                q(.012,y-.08,7.91,.54,y+.62,8.94,"p_brass","p_stud")
            q(.18,3.03,5.08,.67,12.21,5.64,"p_olive")
            q(.18,3.03,12.31,.67,12.21,12.87,"p_olive")
            q(.21,8.89,6.63,.65,10.38,11.42,"p_lead","s_archive")
        # Sole plates recessed under the casing. Back and front faces keep
        # their old clearances so adjacent cabinets can still sit flush.
        q(.16,.06,2.18,2.07,.59,14.78,m.metal,"f15_mesh",down="f15_gasket")
    if not (m.crew or m.lab):
        for x in (4.11,11.37):
            b(x,1.8,15.43,x+.56,13.79,15.93,"p_steel")
            for y in (1.91,8.29,12.84):
                b(x-.13,y,15.59,x+.69,y+.83,15.987,"p_iron",south="p_bolt")
        for y in (2.08,7.41):
            b(4.41,y,15.48,11.67,y+.64,15.86,"p_steel")
        b(6.31,3.5,15.54,9.69,5.98,15.94,"p_olive",south="p_vent")
    # Two distinct bolt sliders. Their tie bars and lugs are attached to
    # the back of each moving leaf; no visible loot or numeric information.
    for left in (True,False):
        m.part("left" if left else "right")
        q=edges(m,left)
        hi=m.choose(11.93,9.17,8.18)
        out=m.choose(5.43,4.84,4.93)
        q(5.91,2.79,4.07,6.48,hi,out,m.metal)
        for y in (3.06,hi-.78):
            q(4.12,y,4.21,7.17,y+.52,out+.18,m.band)
            q(5.84,y-.09,4.31,6.58,y+.61,out+.27,m.edge,south="f15_screw")
        if m.lab:
            q(3.21,9.33,3.87,6.96,11.95,4.22,m.metal,south="f15_mesh")
        if m.crew:
            for y in (4.19,7.89):
                q(2.81,y,1.31,3.36,y+.92,2.79,m.metal,north="f15_screw")
    m.part("wheel")
    if m.crew:
        for x in (6.28,9.31):
            b(x,6.95,.11,x+.41,7.65,.63,"f15_amber",north="f15_gland")
        b(7.68,8.91,.1,8.32,9.61,.71,m.edge,north="f15_screw")
    elif m.lab:
        b(7.57,5.42,.09,8.43,6.31,.58,m.band,north="f15_screw")
        b(7.93,7.91,.06,8.07,9.39,.24,m.band)
    else:
        for x,y in ((6.41,7.3),(8,8.89),(9.59,7.3),(8,5.71)):
            b(x-.21,y-.21,.08,x+.21,y+.21,.45,"p_bakelite",north="p_stud")
        b(7.85,9.09,.04,8.15,9.38,.29,"p_cream")
    release(m,True)

def make():
    for s in SERIES:
        core(Cast(s,"core"))
        vault(Cast(s,"vault"))
if __name__=="__main__":make()
