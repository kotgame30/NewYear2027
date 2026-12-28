"""Freestanding mechanical leaves for the unskinned workshop doorways.
The jamb, live contact and transformed rolling or hinged brackets retain their
old coordinates. Wall swatches and closed concealed doors never enter here.
"""
from make_access import equipment
from make_power import move, display, write
from power_forms import Form
from iron_alloy import aliases
from iron_captions import note
from iron_service import PREFIX, paired, centre_icon, moving, attach


def rebuild(m,path):
    wide=m.w==32
    old=Form(m.series,m.kind)
    old.w,old.h=m.w,m.h
    equipment(old)
    # Construct the hardware around the same physical aperture and receiver.
    # Do not keep printed faces from the former sliding panels.
    body=m.parts["body"]+old.parts["body"]
    moving(path("body"),m.series,move(body,16-m.w))
    leaves=[]
    for side in ("left","right") if wide else ("left",):
        for name in (side,"catch_"+side):
            moving(path(name),m.series,m.parts[name])
            leaves.extend(m.parts[name])
    moving(path("closed"),m.series,move(leaves,16-m.w))
    tiny=move(body+leaves+old.parts.get("live",[]),-8 if wide else 0,-8)
    paint=dict(skin=PREFIX+"night_"+m.series,particle=PREFIX+"chip_"+m.series,print=PREFIX+"iron_marks")
    view=centre_icon(paired(display("bank" if wide else "battery")),tiny)
    write(path("kit"),dict(textures=paint|aliases(tiny),ambientocclusion=False,display=view,elements=tiny))


def skin(m,side,lo,hi):
    mid=(lo+hi)/2
    b=m.part(side).box
    hatch=m.kind=="hatch"
    wide=m.kind=="shutter"
    # Both faces have a weather seal and a continuous visible rebate.
    b(lo,.43,6.17,hi,30.19,9.81,"steel",north="shell",south="cool")
    for x in (lo+.08,hi-.66):
        b(x,.67,5.69,x+.58,29.88,10.06,"rubber",north="tooth")
    if m.crew:
        m.chamfer(lo+.53,2.14,5.83,hi-.53,29.47,6.41,"shell",1.17,"shell")
        b(lo+.76,2.66,5.63,hi-.76,10.98,6.08,"steel",north="cool")
        for y in (3.15,10.24,24.73):
            b(lo+.78,y,5.39,hi-.78,y+.54,6.11,"edge")
        if hatch:
            # The hinge carries a window, offset so the *fixed* scanner
            # never crosses it from a normal viewpoint.
            x=mid-1.42
            m.disc(x,21.18,4.11,4.72,6.33,"steel","steel",steps=11)
            m.disc(x,21.18,3.54,4.49,4.98,"porthole_ice","edge",steps=11)
            for dx in (-3.81,3.09):
                b(x+dx,20.78,4.26,x+dx+.71,21.59,4.82,"edge",north="bolt")
            m.disc(mid,6.81,2.71,4.97,5.97,"silver_stamp","steel",steps=9)
            b(7.84,12.41,5.28,10.86,15.46,6.29,"steel",north="vents_small")
            b(5.47,26.49,10.04,10.53,28.92,10.52,"brass",south="stripe")
        elif wide:
            # Split doors share a raised transverse bumper when they meet.
            b(lo+.14,2.36,5.01,hi-.18,3.69,6.47,"edge",north="hazard")
            b(lo+.18,12.07,5.22,hi-.18,18.79,6.12,"blue",north="rib")
            for y in (12.36,17.92):
                b(lo+.08,y,4.89,hi-.08,y+.61,5.55,"pale")
            m.disc(mid,15.39,2.9,4.22,5.37,"silver_stamp" if side=="left" else "two_bites","steel",steps=9)
            m.chamfer(lo+1.57,19.53,5.49,hi-1.57,24.06,5.98,"steel",.74,"vents")
            x=lo+.37 if side=="left" else hi-1.21
            b(x,7.36,4.66,x+.84,25.24,5.99,"steel",north="tooth")
            for y in (9.17,22.69):
                b(x-.24,y,4.34,x+1.08,y+.89,5.23,"blue",north="clip")
            b(mid-3.78,4.49,5.19,mid+3.78,8.48,5.92,"edge",north="cool")
        else:
            # Reinforced narrow sliding leaf with split induction ring.
            b(lo+.67,12.04,5.52,hi-.69,25.74,6.21,"steel",north="tread")
            m.disc(7.28,19.86,4.47,4.87,5.87,"edge","steel",steps=11)
            m.disc(7.28,19.86,3.74,4.55,5.16,"silver_stamp","edge",steps=11)
            for x in (2.31,11.38):
                b(x,18.74,4.37,x+.98,23.28,5.54,"blue",north="tooth")
                b(x+.12,19.66,4.19,x+.86,21.96,4.87,"edge",north="pin")
            b(4.33,4.03,5.12,11.67,9.38,6.07,"edge",north="vents")
            b(5.03,5.87,4.94,10.97,6.77,5.23,"blue",north="stripe")
    else:
        # Ivory torsion frame and a sliding bank of short gas tubes.
        m.chamfer(lo+.46,1.12,5.83,hi-.46,28.99,6.43,"ivory",.86,"pale")
        b(lo+.67,3.56,5.48,hi-.67,11.41,6.17,"shell",north="rib")
        for y in (1.13,10.42,25.38):
            b(lo+.21,y,5.34,hi-.23,y+.88,6.61,"copper")
        if hatch:
            # Visible clockwork pinion, turned by the same hand that lifts the latch.
            for x in (2.42,10.19):
                b(x,13.43,5.31,x+1.12,25.73,6.11,"copper",north="coil")
                for y in (15.22,22.57):
                    b(x-.19,y,5.08,x+1.31,y+.91,5.86,"ivory")
            m.disc(mid,21.14,4.27,4.47,6.19,"steel","copper",steps=9)
            m.disc(mid,21.14,3.43,4.16,4.91,"glacier","ivory",steps=9)
            b(3.21,4.64,4.61,10.61,8.39,5.67,"ivory",north=note("hello"))
            m.part("catch_"+side)
            m.disc(5.5,14.5,1.94,4.37,4.91,"fly","ivory",steps=9)
            b(5.32,14.61,4.09,5.68,16.33,4.44,"copper")
            m.part(side)
        elif wide:
            x=mid-1.37 if side=="left" else mid+1.37
            for d in (-2.47,0,2.47):
                b(x+d-.63,12.63,5.33,x+d+.63,25.11,6.08,"steel")
                b(x+d-.48,13.21,5.02,x+d+.48,24.64,5.68,"cyan",north="cell")
                for y in (13.19,23.58):
                    b(x+d-.83,y,4.82,x+d+.83,y+1.14,6.02,"copper")
            b(x-3.38,17.74,4.43,x+3.38,19.73,5.67,"ivory",north="rib")
            m.disc(x,18.68,2.45,3.96,4.93,"gem","steel",steps=7)
            b(mid-3.71,4.57,4.72,mid+3.71,8.22,5.89,"ivory",north=note("desk" if side=="left" else "delayed"))
        else:
            m.disc(mid-.64,18.91,4.67,4.97,6.06,"lab_coil","copper",steps=11)
            m.disc(mid-.64,18.91,3.7,4.29,5.19,"gem","steel",steps=9)
            for y in (17.04,18.81,20.58):
                b(mid-4.48,y,4.11,mid+3.23,y+.56,4.92,"ivory")
            b(lo+.78,12.57,5.02,lo+2.35,24.22,5.95,"copper",north="coil")
            b(3.11,4.42,4.61,10.72,8.35,5.87,"steel",north=note("keyhere"))
        k="extra" if hatch else "stool" if side=="left" else "outside"
        y=17.43 if hatch else 13.96
        b(mid-4.27,y,10.53,mid+4.27,y+4.12,10.86,"ivory",south=note(k))


def remote(m,home):
    # The access radio has a separate live window. Its decoration remains
    # below the display and away from the contact and wall cable.
    b=m.box
    if m.crew:
        m.disc(8,5.34,3.26,8.11,8.97,"silver_stamp","edge",steps=9)
        for x in (2.38,11.83):b(x,2.59,9.33,x+1.79,7.73,11.17,"blue",north="vents")
    elif m.lab:
        b(6.83,2.71,8.86,14.18,6.46,10.36,"ivory",north=note("radio"))
        b(1.71,12.21,9.77,2.69,15.09,12.77,"copper")
        for y in (12.84,14.12):b(1.43,y,9.54,2.98,y+.47,11.39,"ivory")
        b(1.38,14.86,9.48,3.04,15.82,11.68,"cyan",north="gem")
    else:
        b(2.59,2.37,9.21,13.41,3.15,11.37,"rifle",north="range_strip")
        for x in (1.29,13.22):
            b(x,7.29,9.73,x+1.49,13.79,11.24,"rifle",north="rib")
            b(x+.14,11.79,9.56,x+1.36,13.04,10.41,"brass",north="bolt")
    for key in ("body","kit"):
        attach(home/f"{m.series}_remote_{key}.json",m.series,m.parts["body"],dz=-5 if key=="kit" else 0)
