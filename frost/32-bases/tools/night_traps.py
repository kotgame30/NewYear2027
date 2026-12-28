"""Field 15. Serviceable traps. Front plates stay flush with the opening.
Air, rear contact and compressed spring occupy different volumes.
"""
from foundry_stock import Cast, SERIES, publish, part_path, read, move, marked

def relieve(old):
    for e in old:
        a,c=e["from"],e["to"]
        if a==[.02,.01,2.38] and c==[15.98,15.99,15.98]:c[2]=4.81
        if a in ([.02,.02,3.8],[.02,.02,4]) and c[2]==15.99:c[2]=5.43
        if a==[.4,.36,13.3] and c==[15.6,15.7,16]:
            a[:]=[1.82,1.56,14.31];c[:]=[14.18,14.44,15.39]
        # The taped note on the old thrower protruded into the adjacent
        # block. Set both layers on the new cast cheek instead.
        if a[0]<0 and c[2]>8:
            a[0]=round(a[0]+.12,6);c[0]=round(c[0]+.12,6)
        if a==[.09,5.82,4.11] and c[2]==14.97:a[2]=5.66
    return old

def case(m):
    for k in ("body","kit"):
        p=part_path(m,k)
        bits=m.parts["body"]+(m.parts.get("collar",[]) if k=="kit" else [])
        publish(p,m.series,bits,True,pose=read(p).get("display") if k=="kit" else None,fit=relieve)

def terminals(m):
    b=m.box
    # Sockets at the centre of the bottom and back. One bail at the
    # ceiling for a ceiling cleat. No dummy sockets on the face.
    b(4.62,.02,4.62,11.38,1.21,11.38,m.metal,down="f15_gasket")
    b(5.1,0,5.1,10.9,.37,10.9,m.band,down="f15_head")
    b(4.93,4.93,13.43,11.07,11.07,15.73,m.metal,south="f15_gasket")
    b(5.36,5.36,15.62,10.64,10.64,16,m.band,south="f15_head")
    b(5.71,14.81,5.52,10.29,16,10.48,m.metal,up="f15_mesh")
    b(6.34,13.61,7.19,9.66,15.39,9.74,m.edge,up="f15_head")
    for x in (4.81,10.42):
        b(x,14.58,4.27,x+.77,15.48,10.82,m.edge,up="f15_gland")
        b(x+.06,14.97,9.84,x+.7,15.78,10.63,m.metal,up="f15_screw")

def dye(m):
    b=m.box
    terminals(m)
    # Large dye tank and an offset, independently plumbed pressure pot.
    # The colour slot has a white baked liquid tinted by the public dye.
    m.cast_tube(6.25,9.52,4.71,1.01,14.67,m.shell)
    for y,h,mat in ((.63,1.27,m.metal),(2.09,.68,m.band),(12.98,.69,m.band),(14.03,.96,m.metal)):
        m.collar(6.25,9.52,4.96,y,y+h,mat,"f15_carbon",7)
    b(.82,2.27,7.34,2.67,13.24,11.6,m.metal,west="f15_mesh")
    for z in (7.21,10.94):
        b(.23,2.57,z,1.42,13.52,z+.54,m.edge)
        for y in (2.43,12.77):
            b(.09,y,z-.18,1.47,y+.79,z+.87,m.metal,west="f15_screw")
    b(.47,3.13,7.62,1.68,12.87,10.91,"f15_rubber")
    for j in range(9):
        y=3.56+j*1.07
        b(.14,y,7.58,.81,y+.11,8.52 if j%4 else 8.86,m.edge)
    b(.34,3.21,8.97,.94,3.46,10.88,m.edge)
    b(.34,12.26,8.97,.94,12.52,10.88,m.mark)
    if m.crew:
        m.cast_tube(12.81,9.64,2.13,2.14,13.77,"f15_steel")
        for y in (2.81,11.63):m.collar(12.81,9.64,2.51,y,y+1.23,"f15_grey","f15_carbon")
        b(14.03,4.79,4.54,15.81,14.14,14.13,m.metal)
        b(14.22,5.36,13.89,15.63,13.73,15.68,m.edge,south="f15_gland")
        b(14.14,13.57,5.43,15.76,14.56,14.38,m.shell)
        for x in (10.91,13.28):
            b(x,1.41,6.12,x+.67,2.93,11.38,m.mark)
    elif m.lab:
        for i in range(3):
            r=1.28+.17*i
            x=13.27-i*.19
            z=6.01+i*3.48
            m.collar(x,z,r,2.39,14.33-i*.66,"f15_aubergine","f15_screw")
            m.collar(x,z,r+.21,12.55-i*.58,13.48-i*.58,m.band,"f15_gasket")
            b(x-.35,3.83,z-.47,x+.36,12.73-i*.58,z+.47,m.mark)
        b(14.17,8.32,4.21,15.78,13.19,14.09,m.metal)
        b(10.98,1.47,6.05,13.84,3.17,14.27,m.band)
        for y in (3.01,5.38,7.75):
            b(14.17,y,4.55,15.31,y+.67,13.81,m.edge)
    else:
        m.cast_tube(13.14,9.18,2.08,1.21,13.04,"p_tin",rim="p_vent")
        b(12.57,12.78,8.56,13.71,14.24,9.8,"p_brass")
        b(9.55,13.24,8.77,13.4,14.06,9.59,"p_copper")
        for y in (3.11,9.61):
            m.collar(13.14,9.18,2.41,y,y+.86,"p_bakelite")
        b(11.13,3.44,11.01,14.5,10.24,12.67,"p_iron",south="p_fins")
        b(11.71,1.61,4.69,14.44,2.57,8.6,"p_bakelite")
        b(2.03,5.86,12.08,4.68,10.2,13.91,"p_iron",south="p_rib")
    m.part("pigment")
    b(.25,3.56,8.96,.68,12.12,10.78,"p_white")
    for e in m.parts["pigment"]:
        for face in e["faces"].values():face["tintindex"]=0
    publish(part_path(m,"pigment"),m.series,m.parts["pigment"])
    case(m)

def ram(m):
    b=m.box
    terminals(m)
    # Barrel on four guides, with open corners and a live squeeze ring.
    m.shell_disc(8,8,4.87,5.07,14.62,m.metal)
    for x in (2.53,12.53):
        for y in (2.67,12.39):
            b(x,y,5.23,x+.94,y+.94,14.76,m.edge)
            for z in (5.16,13.37):
                b(x-.41,y-.41,z,x+1.35,y+1.35,z+1.21,m.shell,south="f15_screw")
            b(x-.07,y-.06,15.01,x+1.01,y+1.01,15.76,m.metal,south="f15_screw")
    if m.crew:
        b(.26,3.29,5.23,1.64,12.91,15.3,m.metal)
        for y in (3.14,12.27):
            b(.17,y,5.25,3.76,y+.73,15.17,m.edge)
        # One heavy telescopic sleeve, two interrupted lock rings.
        m.shell_disc(8,8,5.71,5.4,7.53,m.shell)
        m.shell_disc(8,8,5.42,11.71,13.72,m.edge)
        b(12.27,6.21,11.97,14.66,9.95,15.28,m.metal,east="f15_screw")
        b(10.83,6.39,5.27,14.83,9.81,6.63,m.edge,east="f15_roll")
    elif m.lab:
        b(.13,5.31,5.13,1.43,11.74,15.04,m.metal)
        for y in (5.16,10.92):
            b(.23,y,5.27,4.21,y+.88,14.59,m.band)
        for i,z in enumerate((5.78,7.05,12.42,13.67)):
            m.shell_disc(8,8,5.71 if i%2 else 5.34,z,z+.63,m.band if i%2 else m.shell)
        for x in (2.56,12.47):
            b(x,8.14,5.36,x+1.31,9.42,7.96,m.mark)
            b(x,8.09,11.47,x+1.31,9.51,14.72,m.mark)
        b(11.21,4.95,11.96,15.32,7.97,13.26,m.metal,east="f15_gland")
    else:
        for z in (6.14,7.21,11.78,12.85):
            m.shell_disc(8,8,5.76,z,z+.57,"p_steel")
        for x in (.47,13.91):
            b(x,4.33,4.89,x+1.62,11.67,7.47,"p_sage",west="p_rib",east="p_rib")
            b(x,5.74,12.72,x+1.62,10.26,14.59,"p_steel",west="p_stud",east="p_stud")
        b(1.34,2.64,5.43,14.66,3.27,6.78,"p_steel")
    m.part("collar")
    # Crosshead traverses 1.65 model units behind the guard, far less
    # than the projecting face. It returns with the actual rod.
    m.shell_disc(8,8,5.82,8.18,9.45,m.band)
    for x in (1.14,12.88):
        b(x,6.88,8.28,x+1.98,9.12,9.26,m.mark,west="f15_screw",east="f15_screw")
    publish(part_path(m,"collar"),m.series,m.parts["collar"])
    case(m)

def comb(m):
    # Slender collar, fork and offset tooth, respectively. All three top
    # profiles terminate at y=6.30; changing finish never changes reach.
    b=m.box
    for j in range(7):
        x=2.59+1.86*j
        m.part("body")
        b(x-.79,.63,5.28,x-.66,.84,10.72,m.metal,up="f15_gland")
        m.part("row")
        if m.crew:
            b(x-.47,3.98,6.12,x+.47,4.52,9.88,"f15_rubber",north="f15_screw")
            for z in (6.59,8.94):b(x-.28,4.28,z,x+.28,5.29,z+.47,m.shell)
        elif m.lab:
            z=6.22 if j%2 else 9.16
            b(x-.33,4.18,z,x+.33,5.65,z+.62,m.band,up="f15_screw")
            b(x-.51,3.51,6.08,x+.51,3.97,9.92,m.metal)
        else:
            b(x-.6,2.77,6.13,x+.6,3.51,9.87,"p_iron",north="p_stud",south="p_stud")
            if j in (0,3,6):b(x-.37,5.05,6.81,x+.37,5.31,9.2,"p_brass")
    for mode in ("body","row"):publish(part_path(m,mode),m.series,m.parts[mode],True)
    p=part_path(m,"kit")
    publish(p,m.series,m.parts["body"]+m.parts["row"],True,pose=read(p).get("display"))

def pit(m):
    b=m.box
    # Recessed brake shoes and pivots. Low enough to keep the disguising
    # wood uninterrupted. Do not protrude into the fall opening.
    for x in (.035,15.175):
        for z in (2.34,12.76):
            b(x,7.26,z,x+.79,12.77,z+.93,m.metal)
            for y in (8.12,11.64):
                b(x-.02,y,z-.32,x+.81,y+.54,z+1.33,m.band,west="f15_screw",east="f15_screw")
        b(x+.06,6.19,1.51,x+.72,6.89,14.48,m.metal,down="f15_gland")
    for name in ("west","east"):
        m.part(name)
        x=1.79 if name=="west" else 6.03
        for z in (4.11,10.82):
            b(x,13.43,z,x+1.89,14.87,z+1.09,m.edge,down="f15_screw")
        b(x+.51,13.73,5.01,x+1.32,14.85,11.03,m.shell,down="f15_roll" if m.crew else "f15_gland")
    combined=[]
    for mode,pieces in m.parts.items():
        publish(part_path(m,mode),m.series,pieces,True)
        combined+=pieces
    p=part_path(m,"kit")
    publish(p,m.series,combined,True,pose=read(p).get("display"))

def drop(m):
    m.h=32
    b=m.box
    # Fixed post and shoe around the outside of each runner. The little
    # wedge descends with the bar and lands between the end stops.
    for x in (.22,14.81):
        m.part("body")
        b(x,1.02,10.41,x+.97,28.92,11.34,m.metal,south="f15_gland")
        for y in (1.01,8.19,22.69,27.28):
            b(x-.15,y,10.31,x+1.12,y+1.19,11.77,m.edge,south="f15_screw")
        for y in ((4.73,5.67,6.61) if m.crew else (25.63,26.44)):
            b(x-.07,y,10.76,x+1.04,y+.51,11.58,m.band if not m.crew else m.mark)
        m.part("bottom")
        q=x+1.41 if x<4 else x-1.42
        b(q,.67,6.87,q+1.04,1.64,9.12,m.metal,north="f15_screw",south="f15_screw")
    m.part("body")
    if m.crew:
        for x in (4.51,10.07):b(x,29.88,10.95,x+1.37,31.38,12.61,m.band,south="f15_screw")
        b(6.01,30.19,11.78,10.02,31.06,12.76,m.shell,south="f15_roll")
    elif m.lab:
        for x in (3.17,6.58,10.73):
            b(x,29.68,11.27,x+2.01,31.69,12.87,m.band,south="f15_gland")
    else:
        b(3.21,29.84,11.62,12.79,31.73,12.69,m.metal,south="p_vent")
        for x in (3.86,11.19):b(x,30.3,12.42,x+.92,31.22,12.94,m.edge,south="p_bolt")
    for name in ("body","bottom"):publish(part_path(m,name),m.series,m.parts[name],True)
    p=part_path(m,"kit")
    publish(p,m.series,m.parts["body"]+m.parts["bottom"],True,pose=read(p).get("display"))

def make():
    for s in SERIES:
        dye(Cast(s,"paint_jet"))
        ram(Cast(s,"shove"))
        pit(Cast(s,"drop_floor"))
        comb(Cast(s,"tines"))
        drop(Cast(s,"cut_gate"))
if __name__=="__main__":make()
