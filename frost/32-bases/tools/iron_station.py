"""Service decks, automatic-jig rails, terminal insulators and recovery bins.

The tool and all four presence lights remain in the original groups. The
operator only watches carriage travel and the public output-tray switch.
"""
from iron_service import BASE, SERIES, attach
from iron_workshop import preview_worker
from iron_cast import save
from iron_captions import note


def solder(m):
    b=m.box
    # Upper and lower guides leave the full 4.93-pixel travel unobstructed.
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    b(2.07,13.16,4.12,13.93,14.01,6.45,steel,north="rib")
    for x in (1.09,13.58):
        b(x,10.43,3.98,x+1.33,13.98,5.04,"steel",north="tooth")
        b(x-.29,13.39,3.81,x+1.62,14.69,5.21,trim,north="bolt")
        b(x+.12,6.61,3.12,x+1.21,7.92,5.04,trim,north="pin")
    # Keep the three ingredient lamps and the right-hand status lamp distinct.
    b(3.84,2.24,.64,12.12,2.78,1.79,steel,north="rib")
    for x in (3.31,11.85):
        b(x,2.34,.72,x+.71,5.11,1.41,steel,north="tooth")
    if m.crew:
        # Parallel bearings for the sliding platform. The operator stays in
        # front of the carriage even at full extension and maximum head yaw.
        for x in (12.57,14.92):
            b(x,5.52,1.14,x+.56,6.72,4.64,"steel",north="rib")
            b(x-.09,6.08,.67,x+.65,6.69,4.42,"edge",north="bolt")
        b(1.11,8.41,2.43,3.23,9.92,4.06,"blue",north="clip")
        b(.44,5.82,7.04,1.24,11.89,13.67,"steel",west="cool")
        return preview_worker(14.03,7.17,2.24,.64,"hardhat","electric","duo_clear","lip")
    if m.lab:
        # A labelled winding gauge and a pair of tall ceramic sleeves.
        b(.39,4.71,7.54,1.23,10.28,14.81,"ivory",west=note("extra"))
        b(14.94,6.43,6.68,15.72,10.17,14.98,"steel",east="lab_coil")
        for x in (1.39,13.39):
            b(x,6.08,2.18,x+1.22,10.44,3.94,"cyan")
            for y in (6.34,8.14,9.94):
                b(x-.21,y,2.03,x+1.43,y+.53,4.16,"copper")
        # A hollow porcelain hoop on the moving die.
        for x in (5.84,9.44):
            b=m.part("act").box
            b(x,10.34,1.97,x+.72,13.27,3.31,"ivory",north="rib")
        b(6.07,13.07,2.11,9.93,13.69,3.44,"copper")
    else:
        for x in (.29,14.62):
            b(x,5.64,6.96,x+1.09,12.41,14.61,"rifle",west="heat_sink",east="heat_sink")
            for z in (7.21,12.63):
                b(x-.12,5.26,z,x+1.21,13.91,z+.86,"steel",up="bolt")
        b(2.04,14.37,7.61,4.14,15.52,13.72,"brass",up="vents_small")
        b=m.part("act").box
        b(6.21,11.64,2.04,9.79,13.11,3.23,"rifle",north="range_strip")
        for x in (6.08,9.09):
            b(x,9.34,2.27,x+.83,11.67,3.79,"steel",north="rib")
    return []


def dock(m):
    b=m.box
    # Back rail. All arms move in front of it with the original contact jaws.
    if m.crew:
        m.chamfer(1.42,10.28,10.03,14.58,12.48,14.73,"shell",.59,"shell")
        b(2.64,9.61,11.45,13.36,11.24,13.79,"steel")
        m.handle(5.34,12.39,11.42,6.51,"edge",1.24)
        for x in (1.53,13.23):
            b(x,5.16,10.91,x+1.24,10.82,14.02,"blue",north="tooth")
        b(5.89,2.81,.81,9.61,4.76,2.37,"steel",north="vents")
        b(1.64,5.13,1.68,2.81,6.21,3.82,"edge",up="pin")
    elif m.lab:
        for x in (2.31,12.11):
            b(x,6.37,10.13,x+1.58,13.86,14.49,"cyan")
            for h in (6.34,9.37,12.41):
                b(x-.36,h,9.94,x+1.94,h+.84,14.67,"copper")
            b(x-.12,13.52,10.31,x+1.7,14.64,14.24,"ivory",up="pin")
        b(4.21,10.11,12.17,11.79,11.27,14.02,"steel")
        b(4.09,8.43,13.63,11.91,12.21,15.16,"ivory",south=note("charge"))
        b(5.89,2.81,.81,9.31,4.79,1.76,"ivory",north="lab_coil")
    else:
        for x in (.64,13.41):
            b(x,4.72,10.01,x+1.95,11.51,14.94,"rifle",north="rib")
            b(x+.36,11.16,10.47,x+1.59,12.64,14.61,"brass",up="pin")
        b(2.17,9.88,10.59,13.83,11.43,14.44,"rifle",north="range_strip")
        b(2.01,4.93,1.53,3.32,6.14,3.71,"brass",up="bolt")
        b(5.89,2.81,.81,9.76,4.76,1.84,"steel",north="heat_sink")
    for name,x in (("count1",12.63),("count2",1.06)):
        b=m.part(name).box
        b(x,6.68,3.93,x+2.31,9.05,4.73,m.choose("rifle","steel","ivory"),north="clip")
        b(x+.26,8.98,4.12,x+2.05,9.71,8.41,m.choose("brass","blue","copper"))
    return []


def cutter(m):
    b=m.box
    # Two distinct guards at the mouth, outside the stroke of the eight teeth.
    guard=m.choose("rifle","blue","ivory")
    trim=m.choose("brass","edge","copper")
    for x in (1.24,13.1):
        b(x,11.98,4.16,x+1.66,14.41,10.33,guard,north="tooth")
        b(x+.22,14.21,4.44,x+1.44,14.98,8.39,trim,up="pin")
    b(3.57,2.82,.81,12.43,3.63,2.42,guard,north="rib")
    for x in (3.22,11.28):
        b(x,1.53,.81,x+1.5,3.27,2.44,trim,north="bolt")
    if m.crew:
        # A scrap bin with a folding lip and a blue, stitched collection bag.
        for x in (1.34,13.34):
            b(x,3.08,1.54,x+1.32,8.99,3.96,"blue",north="stitch")
            b(x-.23,7.52,1.43,x+1.55,8.76,3.12,"edge",north="bolt")
        b(3.37,5.32,13.12,12.63,10.71,14.32,"steel",south="cool")
        b(1.16,5.01,5.17,1.88,8.96,12.42,"blue",west="manual")
    elif m.lab:
        b(3.11,9.46,.86,10.92,13.36,1.77,"ivory",north=note("delayed"))
        b(3.26,4.42,13.39,12.74,9.26,14.41,"ivory",south=note("mine"))
        for h in (4.11,7.89):
            b(.87,h,5.04,2.81,h+.83,9.04,"copper",west="coil")
    else:
        for x in (1.04,13.64):
            b(x,3.61,1.78,x+1.32,9.27,9.67,"rifle",north="tooth",west="heat_sink",east="heat_sink")
        b(3.16,9.98,.93,10.63,12.14,1.81,"rifle",north="range_strip")
        b(2.6,13.61,10.07,13.4,14.93,11.31,"brass",north="rib")
    return []


def workstations(Press):
    decks=Press("despicable","jig")
    b=decks.part("jig_deck").box
    b(12.12,6.67,.88,15.94,7.17,4.29,"blue",north="rib")
    b(12.01,6.86,.64,15.91,7.48,1.07,"edge",north="stripe")
    b(15.51,7.06,1.07,15.89,8.21,3.14,"steel",north="bolt")
    save(decks)
    for s in SERIES:
        if s=="standard":continue  # Dedicated presses in iron_bench.
        for kind,bake in (("fabricator",solder),("charger",dock),("shredder",cutter)):
            m=Press(s,kind)
            kit=bake(m)
            for key,parts in m.parts.items():
                attach(BASE/"power"/f"{s}_{kind}_{key}.json",s,parts)
                kit+=parts
            if m.crew and kind=="fabricator":kit+=decks.parts["jig_deck"]
            attach(BASE/"power"/f"{s}_{kind}_kit.json",s,kit)
