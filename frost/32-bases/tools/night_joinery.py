"""Latches, guide boxes and the five in-service door facings.
Closed meshes and moving leaves are derived from exactly the same geometry.
A concealed doorway is deliberately absent. Its outside must stay a swatch.
"""
from foundry_stock import Cast, SERIES, publish, read, ROOT, move

ENTRANCE=ROOT/"entrance"
FINISHES=(("p_oak","p_iron"),("f15_steel","f15_grey"),("f15_brass","p_bakelite"),
          ("f15_teal","f15_bronze"),("p_tin","p_steel"))

def guides(m):
    # Fixed actuator is behind the header, never stuck on a moving leaf.
    b=m.box
    w=m.w
    if m.kind=="hatch":
        for y in (5.66,23.91):
            b(14.55,y,4.61,15.92,y+4.07,5.51,m.metal)
            b(14.64,y+.09,4.12,15.87,y+3.99,4.91,m.edge,north="f15_gland")
            for h in (y+.21,y+3.06):
                b(14.53,h,3.98,15.96,h+.71,5.17,m.metal,north="f15_screw")
        b(.13,13.43,4.53,1.31,16.14,6.21,m.band,north="f15_gland")
    else:
        for x in ((8.01,23.99) if w==32 else (8.01,)):
            # Coupled drive at the upper gear. No lamp over the secret.
            b(x-4.18,30.23,3.89,x+4.18,31.89,6.34,m.metal,north="f15_gland")
            b(x-3.63,30.14,11.04,x+3.63,31.76,12.34,m.metal,south="f15_vent")
            for u in (x-3.79,x+2.67):
                b(u,30.08,3.72,u+1.09,31.92,5.43,m.band,north="f15_screw")
            if m.crew:
                b(x-1.13,30.17,3.56,x+1.13,31.79,4.26,m.edge,north="f15_roll")
            elif m.lab:
                for i in range(3):
                    a=x-2.17+i*1.72
                    b(a,30.22,3.47,a+.78,31.97,4.44,m.band,north="f15_screw")
            else:
                b(x-1.95,30.14,3.64,x+1.95,31.88,4.33,"p_bakelite",north="p_fins")
    # Vertical returns on the inside, behind the retraction line. These
    # are part of the frame and remain useful when wood trim is fitted.
    for x in (.12,w-1.09):
        b(x,2.38,10.72,x+.97,28.76,11.42,m.metal)
        for h in (3.17,10.41,23.23):
            b(x-.07,h,10.92,x+1.04,h+.91,11.83,m.edge,south="f15_screw")
    if m.crew:
        for x in (.27,w-.99):
            for y in (4.11,18.16):
                b(x,y,4.17,x+.72,y+4.52,5.57,m.metal,north="f15_carbon")
                b(x-.08,y+2.85,4.07,x+.8,y+3.62,5.44,m.edge,north="f15_screw")
    elif m.lab:
        b(.26,8.52,4.11,.98,24.09,5.28,m.band)
        for y in (9.13,17.74,22.72):
            b(.12,y,3.88,1.12,y+.83,5.29,m.metal,north="f15_screw")

def leaf(m,low,high,trim):
    b=m.box
    w=m.w
    center=(low+high)/2
    case,lock=FINISHES[trim-1] if trim else (m.metal,m.band)
    # Copper brackets and screw heads on the cedar/metal handle. Same
    # axis at front and back as the ordinary interaction test.
    if trim:
        x=3.31 if w==16 else 17.97 if low>=16 else 14.03
        for y in (12.09,16.21):
            b(x-.73,y-.62,3.8,x+.73,y+.61,4.49,lock,north="f15_screw")
            b(x-.73,y-.62,11.27,x+.73,y+.61,12.05,lock,south="f15_screw")
        b(x-.32,12.73,3.24,x+.32,15.64,4.25,case,north="f15_gland")
        b(x-.32,12.73,11.7,x+.32,15.64,12.53,case,south="f15_gland")
        # A small inset at the toe takes knocks; keep all five existing
        # wood, brass, graphite, verdigris and light faces recognisable.
        b(low+.83,.73,5.28,high-.83,1.49,6.43,case,north="p_tread")
        b(low+.93,.84,9.54,high-.93,1.37,10.77,case,south="p_rib")
        if m.kind=="hatch":
            for y in (7.41,23.38):
                b(11.13,y,4.97,14.48,y+.86,6.21,lock)
                b(11.34,y+.09,4.86,12.04,y+.81,5.19,case,north="f15_screw")
            return
    if m.kind=="hatch":
        # Plates tied to the hinge side; the fingers move with the leaf
        # while the outside pin remains on the jamb.
        for y in (6.22,23.96):
            b(12.05,y,4.53,14.57,y+1.01,6.13,case)
            b(12.29,y+.12,4.28,13.14,y+.93,4.81,lock,north="f15_screw")
            b(11.71,y,9.76,14.61,y+.93,11.11,case,south="f15_gland")
        return
    # Captive shoe below the moving rack. Clear both the rolling
    # pinion and the code reader at full retraction.
    for x in (center-4.91,center+3.74):
        b(x,26.83,4.82,x+1.17,29.89,6.41,case)
        b(x+.12,28.42,4.43,x+1.03,29.49,5.29,lock,north="f15_screw")
        b(x,27.04,9.77,x+1.17,29.96,10.93,case)
        b(x+.11,28.47,10.53,x+1.06,29.36,11.27,lock,south="f15_screw")

def build(s,k,i=0):
    m=Cast(s,k)
    m.w=32 if k=="shutter" else 16
    m.h=32
    stem=("trim"+str(i) if i else s)+"_"+k+"_"
    p=lambda piece:ENTRANCE/(stem+piece+".json")
    if not i:
        guides(m)
        publish(p("body"),s,move(m.parts["body"],16-m.w),True)
    leaves=[]
    for key,lo,hi in ([("left",16,29.84),("right",2.16,16)] if m.w==32 else [("left",1.3,14.7)]):
        m.part(key)
        leaf(m,lo,hi,i)
        publish(p(key),s,m.parts[key],True)
        leaves+=m.parts[key]
    publish(p("closed"),s,move(leaves,16-m.w),True)
    if not i:
        item=move(m.parts["body"]+leaves,(16-m.w)/2,-8)
        publish(p("kit"),s,item,True,pose=read(p("kit")).get("display"))

def make():
    for k in ("hatch","lock","shutter"):
        for s in SERIES:build(s,k)
        for i in range(1,6):build("standard",k,i)
if __name__=="__main__":make()
