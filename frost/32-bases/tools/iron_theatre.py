"""Short mechanical scenes, all on their own stage. Nothing is an item or a mob."""
from iron_cast import save
from iron_captions import note


def scanner(m):
    """Fixed on the room side of sliding leaves, on the outside of a hinge.
    The gap between the rails is free over the whole stroke.
    """
    m.h=32
    b=m.box
    m.part("scan_post")
    b(.13,11.06,12.27,1.08,29.52,14.61,"steel",north="tooth",south="tooth")
    b(.51,11.21,12.11,.88,29.47,12.37,"pale")
    b(.48,11.21,14.52,.83,29.47,14.76,"pale")
    for y in (10.58,18.43,23.42):
        b(.06,y,11.87,1.19,y+.66,14.97,"blue",north="bolt",south="bolt")
    b(.22,24.07,11.39,5.04,24.55,15.77,"steel",north="rib",south="rib")
    b(.44,24.47,14.96,4.91,29.57,15.79,"shell",south="scan_idle")
    for x in (.12,4.72):
        b(x,24.33,12.37,x+.45,30.23,15.37,"edge")
        b(x+.06,25.17,11.49,x+.41,25.64,13.07,"brass")
    b(.11,29.97,11.62,5.14,30.51,15.87,"steel",north="stripe")
    b(.67,30.41,12.49,4.69,30.91,15.3,"shell",up="vents")
    b(.72,24.42,11.24,4.55,25.28,12.39,"blue",north="rib")
    for x in (1.03,3.8):b(x,25.17,11.33,x+.57,25.76,12.08,"hot")
    m.part("scan_arm")
    b(.02,18.4,11.67,1.19,21.64,15.08,"rubber",north="tooth")
    b(.12,19.28,11.56,1.65,20.78,15.21,"copper")
    m.chamfer(1.11,17.92,11.52,5.24,22.26,15.31,"steel",.49)
    b(1.33,18.14,11.36,5.02,22.01,15.47,"edge",north="scan_idle",south="scan_idle")
    for y in (17.67,22.21):
        b(1.61,y,11.2,4.84,y+.31,15.58,"blue",north="rib",south="rib")
    for x in (1.36,4.19):
        b(x,22.38,11.77,x+.76,22.86,14.77,"steel",north="bolt")
    m.part("scan_bar")
    b(1.34,19.76,11.24,5.01,20.02,15.61,"cyan",north="cell",south="cell")
    m.part("scan_pass")
    b(1.34,18.16,11.31,5.01,21.99,15.53,"steel",north="scan_ok",south="scan_ok")
    for x in (1.41,4.24):
        b(x,22.43,11.59,x+.65,22.92,14.91,"frog")


def write(Press):
    m=Press("despicable","sketch")
    scanner(m)
    m.part("clutch")
    m.box(3.64,10.87,.91,3.98,12.41,1.26,"steel")
    m.box(3.27,12.12,.73,4.35,12.48,1.37,"hot")
    m.disc(3.81,10.94,.39,.66,1.13,"bolt","edge",steps=5)
    # Six rigid segments fold into each hood. There is no moving geometry
    # over the protective cover, cartridge, timer or status strip.
    for name in ("blast_slat","blast_closed"):
        m.part(name)
        for x in (2.12,13.88):
            for i in range(6 if name=="blast_closed" else 1):
                y=10.12-.85*i
                m.box(x-1.64,y,.092,x+1.64,y+.85,.287,"steel",north="rib")
                m.box(x-1.61,y+.04,.067,x+1.61,y+.17,.15,"edge")
            if name=="blast_closed":
                m.box(x-1.25,7.92,.025,x+1.25,8.94,.127,"boot",north="hazard")
    m.part("eyepiece")
    m.disc(8,8,.64,6.99,8.84,"glass","steel",steps=5,back="emerald")
    m.box(7.46,7.55,6.98,7.64,8.46,8.29,"edge")
    m.part("puff")
    # A paper joke, with a folded seam and a tiny spring mast. It cannot be
    # mistaken for a combat cloud, even with particles switched off.
    m.box(7.86,4.92,7.81,8.14,8.42,8.16,"brass")
    m.box(5.48,7.46,7.77,10.52,10.87,8.23,"edge",north="paper_cloud",south="paper_cloud")
    m.box(6.81,7.11,7.84,9.19,7.53,8.16,"brass")
    save(m)
    m=Press("phineas","confidence")
    m.w=32
    m.part("vanity")
    m.box(27.67,12.46,1.15,28.01,14.62,1.56,"knob")
    m.disc(27.84,12.69,.42,.91,1.64,"pin","steel",steps=5)
    m.part("running_light")
    m.box(18.47,10.02,1.69,19.95,10.65,1.91,"ivory",north="cyan")
    m.part("whisker")
    m.box(15.83,10.97,6.23,16.21,15.07,6.61,"edge")
    m.box(15.48,14.46,5.88,16.56,15.57,6.96,"copper",north="bulb")
    m.part("again")
    m.box(17.51,10.59,1.41,24.96,14.33,1.84,"steel",north=note("locknote"))
    m.box(18.14,10.49,1.35,24.34,10.77,2.01,"copper")
    save(m)
