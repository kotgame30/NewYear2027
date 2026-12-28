"""Field 15. Mechanical castings for industrial equipment.
All bearings move relative to the existing public shaft. No animation clock here.
X is in model coordinates, not screen coordinates. Stationary elements use the
same transforms as the original retired presses and are baked into the chunk.
"""
from foundry_stock import Cast, SERIES, publish, part_path, read, move, marked
from copy import deepcopy

def plant(s,k):
    m=Cast(s,k)
    m.w=32 if k in ("generator","turbo","bank") else 16
    m.h=32 if k in ("battery","bank") else 16
    return m

def fit(m,body="body",dy=0,dz=0,kit=True):
    block=move(m.parts[body],dx=16-m.w)
    publish(part_path(m,body),m.series,block,True)
    bits=deepcopy(m.parts[body])
    for key,parts in m.parts.items():
        if key==body:continue
        publish(part_path(m,key),m.series,parts)
        bits+=parts
    if kit:
        p=part_path(m,"kit")
        pose=read(p).get("display")
        publish(p,m.series,move(bits,dx=(16-m.w)/2,dy=(16-m.h)/2+dy,dz=dz),True,pose=pose)

def powerpack(m):
    turbo=m.kind=="turbo"
    b=m.box
    # Seat, return and guard under the load, so a group of machines reads
    # as a row of individual assemblies instead of one unbroken grey mat.
    for x in (4.11,26.61):
        b(x,.18,2.01,x+1.12,2.34,13.43,m.metal,down="f15_gasket")
        for z in (2.12,12.46):
            b(x-.38,.05,z-.21,x+1.5,.71,z+1.17,"f15_rubber",down="f15_screw")
    if m.crew:
        # A low-profile shaft cooler over the return side. The clear annulus
        # gives the four vanes daylight even from the cable side.
        x,z=8.15,12.61
        m.collar(x,z,2.96,10.96,13.52,"f15_steel",top="f15_mesh",n=7)
        b(7.6,13.18,12.06,8.7,15.92,13.16,"f15_grey",up="f15_head")
        for a,c in ((-2.85,-.37),(2.18,-.37),(-.32,2.18),(-.32,-2.83)):
            b(x+a,12.68,z+c,x+a+.66,15.49,z+c+.66,"f15_grey",up="f15_screw")
        for h in (11.4,13.18):
            b(6.41,h,15.06,9.89,h+.36,15.71,m.metal,south="f15_vent")
        b(5.27,15.37,12.35,11.02,15.76,12.87,m.edge)
        b(7.91,15.34,9.82,8.39,15.81,15.41,m.metal)
        b(7.54,15.63,12.02,8.77,15.98,13.2,m.mark,up="f15_screw")
        # Tension straps join the two casings over the shock mounts.
        for u in (3.17,11.84):
            b(u,2.87,14.23,u+.48,4.84,15.67,"f15_steel",south="f15_gland")
        m.part("drive")
        for a in (0,90):
            if a:
                b(x-.41,14.06,z-2.09,x+.4,14.64,z+2.09,"f15_blue",up="f15_grey")
                b(x-.39,14.65,z-2.05,x+.39,14.72,z-1.6,m.mark)
            else:
                b(x-2.08,14.12,z-.48,x+2.08,14.59,z+.38,"f15_grey",up="f15_blue")
                b(x+1.37,14.55,z-.46,x+2.07,14.73,z+.36,m.mark)
        b(x-.79,13.61,z-.79,x+.79,15.15,z+.79,m.metal,up="f15_flange")
    elif m.lab:
        # Oversized safety plunger driven by an eccentric, inside a crooked
        # fork. Its excursion never reaches the actual starter or joke button.
        x,z=18.71,12.41
        m.collar(x,z,2.13,10.71,11.93,m.metal,top="f15_oil")
        m.collar(x,z,1.51,11.83,12.84,"f15_bronze",top="f15_gasket")
        for i,k in enumerate(("f15_lilac","f15_bronze","f15_lilac")):
            b(15.81+i*.86,10.17,12.51,16.33+i*.86,13.28+i*.33,13.66,k)
        b(15.89,13.14,12.48,18.19,13.74,13.64,m.band,angle=-22.5)
        b(20.81,10.37,11.97,21.5,15.96,12.83,m.band)
        b(20.68,15.34,11.61,23.19,15.93,13.15,"f15_grey",up="f15_sigh")
        for h in (10.61,11.92,13.24):
            b(20.61,h,11.8,21.81,h+.42,13.05,"cyan" if h>13 else m.shell)
        m.part("drive")
        b(18.14,11.02,11.84,19.28,14.68,12.98,m.edge)
        b(17.37,13.44,11.08,20.05,14.24,13.74,m.metal,south="f15_sigh")
        b(17.56,14.13,11.28,19.86,14.79,13.54,m.mark,up="f15_roll")
        b(18.29,14.71,11.99,19.13,15.23,12.83,"f15_bronze",up="f15_screw")
    else:
        # Visible centre coupling, finite gap below the inspection bridge.
        # The red index is on the shaft. Never animate the support bearing.
        b(11.25,13.43,9.33,21.04,14.37,10.27,"p_steel")
        for x in (11.32,19.71):
            b(x,7.61,8.39,x+1.38,14.66,11.49,"p_iron",up="p_bolt")
            b(x-.06,14.39,8.82,x+1.44,15.14,10.77,"p_steel",up="p_cap")
            b(x+.31,14.83,9.36,x+1.09,15.5,10.23,"p_brass",up="p_stud")
        b(13.45,12.08,8.21,19.51,12.31,11.48,"p_oil",up="f15_gland")
        for x in (12.74,18.97):
            b(x,10.17,11.54,x+.53,15.71,12.18,"p_steel",up="p_bolt")
        b(12.69,15.1,11.52,19.63,15.61,12.16,"p_brass",south="p_slot")
        # Lugged return line and a bakelite oil cap on the shroud.
        if not turbo:
            b(24.77,13.42,6.29,25.69,15.47,10.47,"p_brass")
            b(24.43,14.77,6.18,26.08,15.61,7.81,"p_bakelite",up="p_cap")
            b(20.61,13.47,6.69,25.22,14.12,7.41,"p_copper")
        else:
            b(19.37,11.94,12.22,27.15,13.47,13.91,"p_iron",south="p_fins")
            for x in (19.87,25.91):
                b(x,12.51,12.09,x+.83,13.67,14.23,"p_brass",up="p_bolt")
        m.part("drive")
        b(12.12,13.24,9.14,19.84,14.56,10.46,"p_shadow")
        for x,r,col in ((12.74,.94,"p_brass"),(14.04,1.51,"p_steel"),
                        (15.22,1.34,"p_iron"),(16.82,1.51,"p_steel"),(18.03,.94,"p_brass")):
            b(x,13.9-r,9.8-r*.46,x+.94,13.9+r,9.8+r*.46,col,up="p_stud")
            b(x+.02,13.9-r*.46,9.8-r,x+.92,13.9+r*.46,9.8+r,col)
        b(13.91,15.14,9.43,17.92,15.57,10.17,"p_red" if not turbo else "p_amber")
    fit(m)

def mill_cap(orig,dy=0):
    # The Gru and Doofel bank used to share one solid 32 x 16 lid.
    # Make room for a different cooling saddle on each chassis. Do not
    # shorten the chin, bus structure, workers' window or fixed corners.
    for e in orig:
        a,c=e["from"],e["to"]
        if c[1]==31.69+dy and a[1]==29+dy and c[2]==15 and c[0]-a[0]>30:
            c[1]=29.81+dy
        if a[1]==29.47+dy and c[1]==31.97+dy and c[2]==3.25:
            c[1]=31.32+dy
    return orig

def shelf(m):
    b=m.box
    if m.crew:
        # Saddle hoods with daylight down both sides and three turn-down
        # bridges sunk into the transverse members. Leave the lookout open.
        for x in (4.11,17.92):
            for y,w in ((29.62,5.51),(30.39,4.81),(31.11,3.98)):
                b(x+5-w,y,3.52,x+5+w,y+.82,13.69,m.metal if y<30 else m.edge,up="f15_vent")
            for j in (4.02,11.44):
                b(x-.33,29.61,j,x+.52,31.29,j+1.63,m.shell)
                b(x+9.48,29.61,j,x+10.33,31.29,j+1.63,m.shell)
        for x in (4.42,15.46,26.24):
            b(x,29.47,1.51,x+1.66,31.54,4.08,m.metal,up="f15_screw")
        for y in (8.15,20.44):
            b(3.21,y,14.61,8.33,y+.73,15.71,m.metal,south="f15_gland")
        for y in (5.66,24.78):
            b(19.08,y,14.02,24.24,y+.55,15.13,m.band)
        b(3.7,11.12,14.41,7.88,17.21,15.48,"f15_rubber",south="f15_vent")
    elif m.lab:
        # A chunky busbar loop and three isolated disks; the tall left
        # terminal keys into the hardware already on the side of this cabinet.
        for x,h in ((3.14,31.83),(7.57,31.54),(12.08,31.28)):
            m.collar(x,9.78,1.77,29.62,h-.4,m.band,"f15_gasket")
            m.collar(x,9.78,1.27,h-.51,h,"f15_aubergine","f15_flange")
            b(x-.44,h-.51,9.27,x+.44,h+.1,10.29,m.mark)
        b(11.98,30.04,9.46,24.66,30.72,10.12,m.band)
        b(20.24,29.41,3.57,30.07,30.58,13.64,m.metal,up="f15_mesh")
        for x in (21.07,23.41,25.75,28.09):
            b(x,30.36,3.74,x+.66,31.95,13.52,m.shell)
            b(x-.25,30.81,10.31,x+.91,31.77,11.76,m.band,up="f15_screw")
        for x in (3.45,7.94):
            b(x,3.27,14.01,x+1.05,9.76,15.72,m.band,south="f15_roll")
        b(3,8.98,14.29,9.36,9.9,15.92,m.metal,south="f15_bridge")
    else:
        # Machined edge clips, staggered ventilation louvres and porcelain
        # line-down feeds. Preserve the two rows of analogue indicators.
        for x in (1.2,15.49,29.01):
            for y in (2.42,14.24,26.08):
                b(x,y,13.69,x+1.19,y+2.36,15.24,"p_iron",south="p_bolt")
        for x in (6.14,17.55):
            for index in range(4):
                z=14.912+index*.014
                b(x,18.79+index*2.36,z-1.11,x+7.82,19.36+index*2.36,z+.72,"p_steel",axis="x",angle=-22.5)
            b(x-.19,27.75,13.32,x+8.08,29.17,15.11,"p_sage",south="f15_supply1" if x<12 else "f15_supply2")
        b(15.15,8.01,13.62,15.89,29.22,15.07,"p_copper")
        b(15.63,7.68,13.79,22.07,8.53,15.37,"p_copper")
        for y in (8.47,12.74,16.91,23.66):
            b(14.86,y,13.72,16.17,y+.72,15.63,"p_ceramic",south="p_stud")
    if not (m.crew or m.lab):fit(m);return
    publish(part_path(m,"body"),m.series,move(m.parts["body"],dx=-16),True,fit=mill_cap)
    p=part_path(m,"kit")
    publish(p,m.series,move(m.parts["body"],dx=-8,dy=-8),True,pose=read(p)["display"],fit=lambda q:mill_cap(q,-8))

def battery(m):
    b=m.box
    # Do not place a fake top socket. Both floor packs expose FE on sides,
    # back and bottom only. Two or three ceramic feedthroughs join a plate.
    if m.crew:
        for x in (2.18,12.71):
            b(x,13.54,13.11,x+1.06,29.81,14.78,m.metal)
            for y in (14.14,20.41,27.54):
                b(x-.19,y,12.7,x+1.22,y+1.18,15.48,m.edge,south="f15_screw")
        for x in (3.44,9.25):
            b(x,28.85,9.71,x+3.31,30.34,13.65,m.metal,up="f15_roll")
            b(x+.51,30.28,10.16,x+2.87,30.82,13.31,m.edge,up="f15_screw")
        # A rounded cross-piece shielding the original worker compartment.
        for j in range(3):
            b(2.07+j*.83,28.64+j*.41,1.69+j*.17,13.93-j*.83,29.59+j*.41,6.8,m.edge if j==2 else m.metal,
              up="f15_vent" if j==2 else m.metal)
        b(1.81,3.04,13.66,3.43,10.44,15.24,m.metal,south="f15_gland")
    elif m.lab:
        # Exposed bus, taller on one side. The bobbin never masks the
        # needle even at the full-charge end stop.
        for x,h in ((4.02,30.27),(7.67,28.83),(12.33,29.65)):
            b(x-.52,25.52,12.01,x+.52,h,13.06,m.band)
            for y in (h-1.16,h-.34):
                b(x-.94,y,11.57,x+.94,y+.63,13.54,m.metal,up="f15_screw")
        b(3.8,27.19,12.31,12.62,28.03,13.41,m.band)
        b(1.57,29.22,2.52,2.35,31.54,3.62,m.band)
        b(.73,30.81,2.27,3.28,31.88,4.86,m.metal,up="f15_sigh")
        for y in (8.31,11.71,15.11,23.57):
            b(12.99,y,12.41,14.95,y+1.2,15.28,m.edge,south="f15_screw")
        b(13.45,7.14,12.89,14.59,26.12,14.66,"f15_steel")
    else:
        # Two cradles and four clamped return straps running down the back.
        for x in (3.68,11.04):
            b(x,28.53,3.09,x+1.29,30.09,12.16,"p_copper")
            b(x-.22,29.6,3.07,x+1.51,30.87,4.96,"p_ceramic",up="p_bolt")
            b(x-.31,29.36,11.48,x+1.61,30.58,13.41,"p_bakelite",up="p_rib")
        for x in (1.69,13.18):
            b(x,6.83,13.51,x+.91,28.67,14.78,"p_oxide")
            for y in (7.07,13.83,20.12,26.47):
                b(x-.26,y,13.77,x+1.14,y+.87,15.42,"p_ceramic",south="p_stud")
        b(4.34,12.54,13.82,11.66,13.76,15.08,"p_sage",south="f15_bridge")
        for y in (15.12,16.28,17.44):
            b(4.96,y,13.51,11.04,y+.44,15.37,"p_iron",angle=-22.5,axis="x")
    fit(m)

def cell(m):
    b=m.box
    if m.crew:
        for x in (4.42,11.58):
            m.collar(x,4.88,1.41,13.46,14.68,m.metal,"f15_screw")
        b(4.32,13.45,10.41,11.66,14.6,12.62,m.metal,up="f15_mesh")
        for x in (2.58,12.05):b(x,1.01,12.32,x+1.33,3.67,14.55,m.edge,south="f15_screw")
    elif m.lab:
        for x in (3.46,11.37):
            b(x,11.96,9.64,x+1.17,15.53,10.81,m.edge)
            b(x-.56,14.57,9.21,x+1.69,15.64,11.31,m.metal,up="f15_screw")
        b(3.96,14.32,9.74,11.89,15.17,10.71,m.band)
    else:
        for x in (2.48,12.21):
            b(x,5.19,13.84,x+1.31,12.14,14.92,"p_bakelite")
            for y in (5.44,10.11):
                b(x-.12,y,13.81,x+1.43,y+1.44,15.38,"p_steel",south="p_stud")
        b(4.17,12.49,9.52,11.8,13.22,11.76,"p_tin",up="f15_reserve")
    fit(m)

def make():
    for s in SERIES:
        for k in ("generator","turbo"):powerpack(plant(s,k))
        shelf(plant(s,"bank"))
        battery(plant(s,"battery"))
        cell(plant(s,"cell"))
if __name__=="__main__":make()
