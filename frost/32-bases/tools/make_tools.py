"""Original held hardware in the field palette. No external resources."""
from make_power import ART, write
from make_fort import recipe
from power_forms import Form


def model(m):
    def pose(turn,d,s):
        return dict(rotation=turn,translation=d,scale=[s,s,s])
    display={
        "gui":pose([17,35,-24],[0,0,0],.92),
        "ground":pose([0,0,-12],[0,3,0],.41),
        "fixed":pose([0,0,-18],[0,0,0],.79),
        "firstperson_righthand":pose([0,-84,6],[1.5,2.4,.15],.54),
        "firstperson_lefthand":pose([0,96,-6],[-1.5,2.4,.15],.54),
        "thirdperson_righthand":pose([0,-90,0],[0,1.8,1.35],.65),
        "thirdperson_lefthand":pose([0,90,0],[0,1.8,1.35],.65)}
    write(ART/"models/item"/(m.kind+".json"),dict(display=display,ambientocclusion=False,
          textures=dict(skin="frostbases:block/power/standard",particle="frostbases:block/power/chip_standard"),
          elements=m.parts["body"]))


def drill():
    m=Form("standard","drill")
    b=m.box
    b(10.3,1.4,6.6,13.55,9.24,9.4,"rubber",north="grille",south="grille",angle=-22.5)
    b(8.7,4.7,6.74,10.64,6.82,9.26,"knob")
    b(8,.34,5.48,15.46,2.77,10.52,"steel",north="hazard",south="hazard")
    b(8.14,2.66,5.87,15.28,3.54,10.13,"edge")
    m.chamfer(7,6.64,4.8,15.9,13,11.2,"shell",.89,"vents")
    b(13.45,7.03,4.47,15.21,12.67,11.53,"steel",north="cool")
    b(7.43,7.57,4.52,8.29,12.03,11.48,"knob")
    b(7.78,12.98,5.55,11.11,14,10.45,"steel",up="live")
    b(5.1,7.4,5.51,7.08,12.13,10.49,"copper",north="rib",south="rib")
    for j in range(5):
        h=.36+j*.29
        b(.23+j,9.77-h,8-h,1.36+j,9.77+h,8+h,"edge" if j%2==0 else "steel")
    model(m)
    recipe("drill",["DIR","ICB"," LH"],dict(D="diamond",I="iron_ingot",R="redstone_block",C="copper_block",
                                           B="piston",L="lever",H="iron_bars"),1)


def wedge():
    m=Form("standard","wedge")
    b=m.box
    b(9,5,4,14.4,11,12,"knob",north="hazard",south="hazard")
    b(13,4.67,3.5,15,11.33,12.5,"steel",west="fly")
    for j in range(5):
        h=.54+j*.58
        b(1.2+1.6*j,8-h,5.83,2.83+1.6*j,8+h,10.17,"steel",north="rib",south="rib")
    b(8.26,3.44,4.37,10,12.56,11.63,"pale",north="latch")
    m.disc(11.6,8,1.74,3.3,4.07,"pin")
    model(m)
    recipe("wedge",["ISI","DPD","IRI"],dict(I="iron_ingot",D="gold_ingot",P="piston",R="redstone_block",S="amethyst_shard"),1)


if __name__=="__main__":
    drill()
    wedge()
