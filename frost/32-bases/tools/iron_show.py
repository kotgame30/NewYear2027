"""Additional moving parts for the optional laboratory button. One local datum at 8,8,8."""
import make_power as P
from iron_alloy import aliases
from iron_captions import note


def props(Press):
    m=Press("phineas","gag")
    b=m.part("tray").box
    b(4.92,5.63,5.81,11.08,6.11,9.79,"shell",up="heat_sink")
    for x in (4.72,10.72):
        b(x,5.52,5.66,x+.56,6.8,9.83,"copper",north="bolt")
    b(4.91,5.26,5.22,11.09,6.85,5.83,"ivory",north="range_strip")
    b(6.11,5.76,5.13,9.89,6.54,5.33,"knob",north="rib")
    m.part("tray_grip")
    for x in (5.91,9.27):
        b(x,6.09,6.42,x+.82,8.52,7.27,"copper",north="clip")
    b(5.41,8.04,6.13,10.59,8.93,7.44,"ivory")
    b(6.48,7.88,5.94,9.52,9.08,7.53,"cyan",north="rib")
    m.part("return")
    for i in range(5):
        z=3.52+i*.82
        b(7.23,6.7,z,8.77,8.61,z+.41,"brass" if i%2 else "cold_edge",angle=22.5,axis="x")
    for j,key in enumerate(("cover","overcoat")):
        m.part(key)
        d=.76*j
        u=5.39-d
        z=5.34-1.09*j
        front="shell" if j else "copper"
        b(u,u,z,16-u,16-u,z+.62,front,north="rib" if j else "guard_a",south="manual")
        if j:
            b(5.04,6.51,z-.13,10.96,9.43,z+.29,"ivory",north=note("cover"))
        for x in (u-.16,15.48-u):
            b(x,u+.33,z+.34,x+.68,16-u,z+1.22,front,north="rib")
        b(u-.05,15.56-u,z+.08,16.05-u,16.27-u,z+1.29,"ivory",north="tooth")
        b(7.13,u-.41,z-.31,8.87,u+.68,z+.59,"cyan",north="bolt")
    # The third tiny shutter opens to reveal an admission by the inventor.
    m.part("missing")
    b(4.87,6.17,3.55,11.13,9.83,4.33,"steel",north="rib")
    b(5.11,6.54,3.31,10.89,9.46,3.73,"ivory",north=note("oops"))
    m.part("blind")
    b(4.79,6.14,3.02,11.21,9.86,3.41,"copper",north="tooth")
    b(5.32,6.02,2.95,10.68,6.73,3.35,"steel",north="stripe")
    m.part("reel")
    b(4.76,9.27,5.17,11.24,10.83,7.83,"steel",north="rib")
    b(4.93,9.71,4.71,11.07,10.44,5.57,"edge",north="tooth")
    for x in (4.72,10.71):
        b(x,9.29,4.39,x+.57,10.86,6.34,"copper",north="bolt")
    m.part("tag_string")
    b(5.48,5.78,4.56,5.61,10.23,4.71,"ivory")
    m.part("paper_drop")
    b(4.56,5.74,4.07,11.44,10.14,4.51,"ivory",north=note("self"),south=note("extra"))
    b(5.36,9.88,3.91,5.83,10.36,4.66,"brass",north="bolt")
    m.part("launch")
    b(7.74,7.72,5.98,8.26,12.41,6.48,"copper",north="rib")
    b(7.58,11.97,5.83,8.42,12.86,6.56,"ivory",north="pin")
    m.part("flag")
    b(2.07,9.61,5.77,7.86,12.63,6.15,"ivory",north=note("pointless"),south="hazard")
    for y in (9.57,12.12):b(7.21,y,5.64,8.39,y+.46,6.51,"edge")
    # An entire gear train and antenna for one tiny light.
    m.part("bench")
    m.chamfer(4.02,5.36,5.67,11.98,10.64,7.82,"steel",.67,"rib")
    b(4.48,5.82,5.43,11.52,10.18,6.66,"ivory",north="switch_sheet")
    for x in (4.43,11.18):b(x,5.91,5.11,x+.39,9.81,5.72,"copper")
    b(6.32,10.36,5.39,9.68,10.99,7.17,"copper",north="tooth")
    m.part("cog")
    for a in (0,-45,45):
        b(7.73,6.29,4.66,8.27,9.71,5.28,"copper",angle=a)
    b(6.29,7.72,4.66,9.71,8.28,5.28,"copper")
    m.disc(8,8,1.28,4.37,5.51,"fly","ivory",steps=7)
    m.disc(8,8,.37,4.21,4.63,"pin","steel",steps=5)
    m.part("contact")
    b(7.81,6.36,3.81,8.19,9.76,4.34,"steel")
    m.disc(8,6.47,.47,3.63,5.57,"bolt","ivory",steps=5)
    b(7.39,9.34,3.56,8.61,10.32,4.33,"knob")
    m.part("stem")
    b(7.83,8.61,6.07,8.17,12.58,6.49,"edge")
    for y in (10.91,11.52,12.13):b(7.53,y,5.84,8.47,y+.34,6.72,"copper")
    b(7.19,12.39,5.61,8.81,13.07,6.94,"steel",north="tooth")
    m.part("lit")
    m.disc(8,13.46,.79,5.58,7.01,"bulb","hot",steps=5,back="bulb")
    for x in (6.24,9.31):
        b(x,14.31,5.98,x+.45,15.06,6.54,"ivory",angle=45 if x<8 else -45)
    b(7.78,14.72,5.91,8.22,15.53,6.59,"ivory")
    m.part("mast")
    b(7.58,4.87,5.33,8.42,8.19,7.92,"steel",north="rib")
    b(7.31,7.69,5.09,8.69,8.89,5.91,"copper",north="bolt")
    b(7.71,3.54,4.96,8.29,10.71,5.49,"ivory")
    m.part("truce")
    b(1.05,3.92,4.83,7.94,10.62,5.13,"ivory",north="surrender",south="folded")
    for y in (4.21,9.74):
        b(7.4,y,4.69,8.57,y+.68,5.67,"brass",north="bolt")
    b(.86,4.16,4.82,1.27,10.39,5.32,"cold_edge")
    base="frostbases:block/power/"
    skin=dict(skin=base+"night_phineas",particle=base+"chip_phineas",print=base+"iron_marks")
    for key,parts in m.parts.items():
        if parts:
            P.write(P.ART/"models/block/power"/("gag_"+key+".json"),
                    dict(ambientocclusion=False,textures=skin|aliases(parts),elements=parts))
