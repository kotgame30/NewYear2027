"""Hand tool trim. Preserve the old texture overrides and show the working face to either hand."""
import json
from make_power import ART,write
from surfaces import resolve
from iron_service import BASE, PREFIX, attach, paired, centre_icon


def jumper(Press):
    # Four contacts, a flat ceramic strip and a conspicuous raised copper bridge.
    # The inset uses the original tuner's locally replaceable printed circuit.
    m=Press("standard","tuner")
    b=m.box
    m.chamfer(2.51,2.77,6.42,13.49,10.43,9.28,"rifle",.69,"rib")
    b(3.21,3.54,5.98,12.79,9.84,6.79,"emerald",south=None)
    m.items[-1]["faces"]["north"]={"texture":"#layer0","uv":[3.08,2.66,12.92,12.18]}
    b(3.11,4.01,9.19,12.89,8.35,9.58,"steel",south="split_pin")
    for x in (4.11,6.36,8.61,10.86):
        b(x,1.08,6.89,x+1.04,3.31,8.63,"brass")
        b(x+.11,.51,7.19,x+.93,1.32,8.33,"edge")
    for x in (2.24,11.31):
        b(x,3.11,5.31,x+2.45,10.84,9.68,"ivory",north="tooth")
        b(x-.04,8.72,5.07,x+2.49,11.17,9.83,"steel",north="bolt")
        b(x+.42,11.05,6.36,x+2.03,14.61,8.74,"copper")
    b(3.41,13.95,6.41,12.59,15.46,8.61,"copper")
    b(5.41,13.59,6.08,10.59,15.87,8.93,"cyan",north="rib")
    b(6.78,4.96,5.54,9.22,7.38,6.11,"steel",north="drive")
    pose=dict(gui=transform([18,205,-14],[0,0,0],.93),
              ground=transform([0,0,-12],[0,3,0],.41),
              fixed=transform([0,180,0],[0,0,0],.79),
              firstperson_righthand=transform([6,156,4],[.59,2.48,.5],.52),
              thirdperson_righthand=transform([12,144,0],[0,2.13,1.3],.53))
    path=ART/"models/item/tuner.json"
    skin=dict(layer0="frostbases:item/tuner",skin=PREFIX+"night_standard",
              particle=PREFIX+"chip_standard",print=PREFIX+"iron_marks")
    write(path,dict(textures=skin,display=centre_icon(paired(pose),m.parts["body"]),gui_light="front",
                    ambientocclusion=False,elements=resolve(m.parts["body"])))


def grip(m):
    b=m.box
    if m.kind=="spanner":
        # Ratchet teeth, insulated stop, and the captive wheel under the jaws.
        for x in (5.74,9.86):
            for y in (11.94,13.08,14.22):
                b(x,y,6.68,x+.41,y+.48,9.33,"steel")
        b(6.38,8.83,6.13,9.62,9.87,6.73,"brass",north="rib")
        b(6.09,6.12,6.39,9.91,7.05,9.61,"steel",north="cold_edge")
        b(6.55,.29,6.41,9.45,1.15,9.54,"brass")
    elif m.kind=="cutters":
        for sign in (-1,1):
            x=8+sign*2.96
            for y in (1.42,4.65):
                b(x-1.11,y,6.25,x+1.11,y+.69,8.61,"rubber",angle=22.5*sign,pivot=(x,3.52,7.47))
            b(x-1.38,5.83,6.11,x+1.38,6.61,8.74,"knob",angle=22.5*sign,pivot=(x,3.52,7.47))
        m.disc(8,9,.94,5.78,6.16,"bolt","rifle",steps=5)
    elif m.kind=="tester":
        for x in (4.13,10.98):
            b(x,2.26,5.43,x+.89,9.96,10.54,"rubber",north="rib")
            b(x-.09,10.24,6.13,x+.97,11.03,9.73,"steel")
        b(7.85,4.25,4.66,8.15,5.81,5.22,"knob",angle=-45,pivot=(8,4.35,4.73))
        b(7.58,3.93,4.49,8.42,4.77,4.9,"steel",north="bolt")
        for a,k in ((5.21,"rubber"),(9.39,"knob")):
            b(a,11.44,6.36,a+1.4,12.3,9.67,k,north="rib")
        # A trapped lead runs down the rear and back into its clip.
        b(6.11,2.18,10.41,6.87,9.8,11.11,"knob")
        b(9.13,2.18,10.38,9.89,9.8,11.07,"rubber")
        b(5.44,3.42,10.91,10.56,4.32,11.59,"steel",south="rib")
    elif m.kind=="lock_probe":
        b(7.88,9.84,4.13,8.12,11.43,4.52,"knob",angle=45,pivot=(8,9.3,4.32))
        for x in (4.84,10.37):
            b(x,7.41,5.16,x+.79,11.37,7.33,"steel",north="rib")
        for y in (1.76,4.67):b(5.01,y,4.89,10.99,y+.44,10.95,"brass")
        b(6.12,6.98,10.1,9.88,10.95,10.88,"steel",south="needle_dial")
    elif m.kind=="mark":
        # Bright centre, folding wire loop, spring shoe for attaching to an object.
        for x in (5.81,9.41):
            b(x,12.04,7.21,x+.78,15.34,8.28,"brass")
        b(6.1,14.67,7.23,9.9,15.67,8.27,"brass")
        m.disc(8,9.3,1.44,4.81,5.22,"emerald","steel",steps=5)
        b(5.47,1.49,6.9,10.53,2.91,9.96,"steel",north="rib")
        b(6.57,2.43,9.09,9.43,9.08,9.84,"rifle",south="tooth")
    elif m.kind=="cassette":
        # Wide two-lug keeper and striped bail match the slot in the genuine panel.
        for x in (1.83,11.89):
            b(x,2.4,4.85,x+2.28,12.32,11.21,"knob",north="hazard")
            for y in (3.17,10.68):
                b(x+.03,y,4.31,x+2.25,y+1.59,5.74,"steel",north="bolt")
        b(5.22,11.72,3.48,10.78,13.56,5.34,"knob",north="tread")
        b(5.26,4.41,11.57,10.74,10.97,12.31,"steel",south="split_pin")
    elif m.kind=="pack":
        b(6.28,3.97,3.71,10.22,4.53,4.26,"steel",north="rib")
        for y in (5.24,7.29,9.34):
            b(5.41,y,3.61,10.59,y+.47,4.06,"ivory",north="cold_edge")
        b(5.39,5.16,11.54,10.61,10.7,12.44,"rubber",south="both")
        for x in (3.32,11.25):
            b(x,12.36,4.77,x+1.43,13.59,11.34,"cyan")
    elif m.kind=="finder":
        b(10.47,13.52,6.14,12.18,14.39,7.78,"rubber")
        for y in (5.02,6.44,7.86):
            b(3.37,y,6.07,4.19,y+.61,9.77,"brass")
        b(11.64,4.24,6.27,12.67,11.24,9.98,"steel",east="rib")


def transform(rotation,translation,scale):
    return dict(rotation=rotation,translation=translation,scale=[scale]*3)


def tools(Press):
    jumper(Press)
    detailed=("spanner","cutters","tester","lock_probe","mark","cassette","pack","finder")
    for key in detailed+("wedge","drill","repair_kit","radio","driver","servo","optic","winding",
                          "board","substrate","aerial","impression","builders_chalk"):
        path=ART/f"models/item/{key}.json"
        if key in detailed:
            m=Press("standard",key)
            grip(m)
            attach(path,m.series,m.parts["body"])
        data=json.loads(path.read_text(encoding="utf-8"))
        pose=data["display"]
        if key in ("drill","wedge"):
            # These two have their long working axis along +X, not +Y.
            # Both tips aim away from the player, with equal inward cant.
            pose.update(firstperson_righthand=transform([6,112,3],[.42,2.5,.3],.51),
                        firstperson_lefthand=transform([6,-68,-3],[.42,2.5,.3],.51),
                        thirdperson_righthand=transform([90,90,0],[0,1.97,.91],.59),
                        thirdperson_lefthand=transform([90,-90,0],[0,1.97,.91],.59))
        else:
            if key in ("finder","mark","builders_chalk","impression"):
                pose["gui"]["rotation"]=[18,208,-13 if key in ("finder","mark") else -22]
                pose["fixed"]["rotation"]=[0,180,0]
            large=key in ("pack","cassette","repair_kit")
            twist=-5 if key in ("cutters","spanner","lock_probe") else 3
            pose["firstperson_righthand"]=transform([6,154,twist],[.51,2.5,.3],.48 if large else .54)
            pose["thirdperson_righthand"]=transform([11,146,0],[0,2.26,1.1],.46 if large else .57)
            paired(pose)
        centre_icon(pose,data["elements"])
        write(path,data)
    for shell in ("core_shell","vault_shell"):
        path=BASE/(shell+".json")
        data=json.loads(path.read_text(encoding="utf-8"))
        paired(data["display"])
        write(path,data)
