"""Mounts and the signal path. Run after the original workshops.
Only the supporting pressings, rotating backs and dry side of the siren change.
A decoy continues to borrow every visible part of the fixed lens.
"""
from foundry_stock import Cast, SERIES, publish, part_path, frame, target, read, marked, move, loop
from copy import deepcopy

def cap(old):
    for e in old:
        # Machine down the FREE side of the existing flat 1.44-unit pressing.
        # The front of the instrument, mobile eye, liner and portable pack stay.
        if 14.32<=e["from"][2]<=14.56 and 15.97<=e["to"][2]<16 and "rotation" not in e:
            e["to"][2]=15.33
        if e["from"]==[5.3,1.53,14.31] and e["to"]==[10.7,5.02,16]:
            # The old low terminal was drawn twice, far below the cable.
            # Fold the lower outlet into a cable strain-relief cheek.
            e["to"][2]=15.57
    return old

def tails():
    for height in ("centre","low","high"):
        m=Cast("standard","lead")
        b=m.box
        b(6.51,0,6.51,9.49,.62,9.49,"f15_rubber",up="f15_gasket",down=None)
        if height=="centre":
            b(6.93,.48,6.93,9.07,2.52,9.07,"f15_steel")
            b(6.7,1.14,6.7,9.3,1.87,9.3,"f15_grey")
        else:
            b(7.11,.34,7.11,8.89,1.72,8.89,"f15_grey")
            b(7.27,.18,8.71,8.73,1.67,14.61,"f15_rubber")
            b(7.14,.11,10.06,8.86,1.82,10.75,"f15_bronze")
            b(7.21,.16,13.66,8.79,1.94,15.26,"f15_grey")
            if height=="high":
                b(7.38,1.41,13.88,8.62,5.63,15.14,"f15_rubber")
                b(7.17,3.54,13.67,8.83,4.52,15.37,"f15_bronze")
            else:b(7.06,1.31,13.41,8.94,2.63,15.54,"f15_steel")
        for i,dir in enumerate(("north","east","south","west")):
            parts=deepcopy(m.parts["body"])
            for p in parts:
                order=("north","east","south","west")
                for _ in range(i):
                    a,b=p["from"],p["to"]
                    p["from"]=[round(16-b[2],4),a[1],a[0]]
                    p["to"]=[round(16-a[2],4),b[1],b[0]]
                p["faces"]={order[(order.index(d)+i)%4] if d in order else d:face for d,face in p["faces"].items()}
            publish(target("feed_"+height+"_"+dir),"standard",parts)

def receiver(m):
    # The lugs ring a real centre contact. Tangential ribs, clearance
    # behind the yoke and package depth differ by manufacturer.
    b=m.box
    small=m.kind in ("trip","beam")
    gong=m.kind=="bell"
    l=5.28 if gong else 4.25 if small else 1.82
    bottom=4.26 if small else 1.89
    r=16-l
    for x in (l+.31,r-.89):
        b(x,bottom+.54,15.18,x+.58,15.46-bottom,15.79,m.metal)
        for y in (bottom+.89,14.41-bottom):
            b(x-.12,y,15.68,x+.72,y+.71,15.98,m.edge,south="f15_screw")
    b(6.06,6.06,15.2,9.94,9.94,15.64,m.edge,south="f15_gasket")
    b(6.55,6.55,15.53,9.45,9.45,16,"f15_rubber",south="inlet")
    if not small and not gong:
        b(5.52,1.87,15.46,10.48,4.87,15.77,m.metal,south="f15_vent")
    if small or gong:
        for y in (5.21,10.32):b(6.45,y,15.24,9.55,y+.37,15.61,m.band)
        return
    if m.crew:
        for x in (3.31,10.99):
            b(x,3.54,15.26,x+1.71,12.41,15.56,"f15_steel",south="f15_mesh")
            b(x-.19,10.42,15.38,x+1.89,11.31,15.74,"f15_amber")
        b(6.54,10.61,15.24,9.46,13.47,15.61,m.metal,south="f15_roll")
    elif m.lab:
        for x,h in ((3.62,5.79),(11.46,8.77)):
            b(x,3.33,15.18,x+.69,3.49+h,15.57,"cyan")
            for y in (3.38,1.99+h):b(x-.17,y,15.37,x+.94,y+.78,15.76,m.band)
        b(4.76,10.69,15.27,10.32,12.93,15.73,m.metal,south="lab_track")
    else:
        for x in (3.78,10.86):
            b(x,3.79,15.26,x+1.36,11.92,15.63,"p_bakelite",south="p_vent")
        b(5.65,10.44,15.27,10.29,12.91,15.71,"p_tin",south="s_plate")

def optical(m):
    b=m.box
    m.part("mount_plate")
    receiver(m)
    m.part("act")
    motor=m.kind=="periscope"
    if m.series=="standard":
        # Recessed inspection cassette and strain relief on the turntable.
        frame(m,4.76,6.98,10.41,11.24,11.94,10.95,"p_bakelite",.38,rear="p_vent")
        b(5.07,9.17,10.93,10.93,11.63,11.18,"p_tin",south="s_radio" if motor else "s_plate")
        for x in (4.39,10.98):
            b(x,7.23,10.19,x+.62,11.8,11.13,"p_iron")
            for y in (7.41,11.11):b(x+.04,y,10.96,x+.6,y+.53,11.23,m.band,south="p_bolt")
        if not motor:
            for x in (3.91,11.43):b(x,12.73,1.38,x+.61,13.61,8.41,"p_iron")
            b(4.47,13.12,1.04,11.55,13.86,2.68,"p_iron",north="p_steel")
        else:
            b(4.76,6.18,7.17,11.24,6.87,11.26,"p_tin")
    elif m.crew:
        # Keep the existing worker in the rear viewport. A cast shade and
        # eyecup follow the moving optical axis, not the wall.
        for x in (4.74,10.55):
            b(x,7.2,10.17,x+.64,12.18,10.71,m.metal)
            for y in (7.42,11.38):b(x-.13,y,10.59,x+.77,y+.56,10.98,m.edge,south="f15_screw")
        if motor:
            b(4.91,12.51,9.11,11.09,13.26,10.85,m.metal)
            b(6.45,12.59,10.7,9.55,13.21,10.98,m.mark)
        else:
            for x in (3.41,11.78):b(x,8.37,4.21,x+.81,10.38,7.83,"f15_rubber")
            b(4.24,12.25,1.28,11.76,12.84,2.21,"f15_steel")
    else:
        # Rolled corners around the paper note. Nothing over the lettering.
        for x in (4.14,11.35):
            b(x,7.34,9.41,x+.47,11.82,11.18,m.band)
            for y in (7.56,10.92):b(x-.1,y,10.67,x+.62,y+.54,11.34,m.edge,south="f15_screw")
        if not motor:
            b(4.29,11.79,3.1,5.41,14.07,8.26,m.band)
            b(3.91,13.52,5.09,5.88,14.62,7.48,"cyan",up="f15_screw")
    m.part("mount_floor")
    for x in (4.53,10.31):
        b(x,0,7.47,x+1.16,.65,13.77,m.metal,down="f15_grip")
        for z in (7.74,12.6):b(x+.11,.29,z,x+.99,1.16,z+.88,m.edge,up="f15_screw")
    m.part("mount_ceiling")
    for x in (5.09,10.2):
        b(x,14.75,11.09,x+.71,16,15.23,m.metal,up="f15_screw")
        b(x,5.57,13.87,x+.71,14.81,14.92,m.band)
    for k in ("act","mount_plate","mount_floor","mount_ceiling"):
        publish(part_path(m,k),m.series,m.parts[k],True,fit=cap if k=="mount_plate" else None)
    publish(part_path(m,"kit"),m.series,m.parts["act"]+m.parts["mount_plate"],True,fit=cap)

def alarm(m):
    b=m.box
    if m.crew:
        # Reserve the central apron and both strobes for the existing lookout.
        for x in (1.34,13.69):
            b(x,3.33,6.31,x+.97,4.04,12.21,m.metal)
            b(x+.12,2.79,6.55,x+.86,3.66,9.12,m.edge,north="f15_screw")
        b(3.27,13.7,10.39,12.73,14.85,13.49,m.metal,up="f15_vent")
        b(4.64,14.75,10.87,11.36,15.28,12.11,m.edge)
        m.part("striker")
        for x in (1.39,13.63):b(x,4.11,5.38,x+.99,4.68,6.99,m.mark)
    elif m.lab:
        # Twin forks of different lengths. Both arms are mechanically coupled.
        for x,h in ((1.24,3.58),(12.48,1.78)):
            b(x,9.46,8.18,x+1.41,11.33+h,11.94,m.metal)
            b(x-.16,10.47+h,7.51,x+1.59,11.73+h,12.05,m.band,north="f15_screw")
        m.part("striker")
        b(1.48,8.23,6.4,2.43,12.18,8.41,"cyan")
        b(1.17,10.21,5.86,2.72,11.51,7.05,m.band,north="f15_turbine")
    else:
        # Enclosed electromechanical knocker and a slotted foot. The exposed
        # arm works against the outer gong, not the middle of the horn.
        b(1.33,5.91,9.82,3.77,12.07,13.69,"p_iron",west="p_fins")
        b(1.51,6.46,8.28,2.66,8.82,10.42,"p_bakelite")
        b(12.81,6.12,8.14,14.72,11.78,13.61,"p_bakelite",east="p_grill")
        b(13.45,9.51,7.88,14.93,10.81,13.49,"p_tin",north="p_bolt")
        m.part("striker")
        b(1.27,7.83,7.36,1.78,11.81,9.11,"p_brass")
        b(.91,10.73,6.53,2.02,12.01,8.18,"p_red",north="p_bolt")
    publish(part_path(m,"striker"),m.series,m.parts["striker"])

def array():
    tails()
    for series in SERIES:
        for k in ("lens","periscope"):optical(Cast(series,k))
        for k in ("horn","trip","beam","geophone","watch","bell","escape","dispatch","sequencer","sentry","diffuser"):
            m=Cast(series,k);receiver(m)
            if k=="horn":alarm(m)
            publish(part_path(m,"body"),series,m.parts["body"],True,fit=cap)
            publish(part_path(m,"kit"),series,m.parts["body"]+m.parts.get("striker",[]),True,fit=cap)
if __name__=="__main__":array()
