"""Heat-operated latch for the right end of each wide generator. Sixteenths.
Standalone parts so no shell, game contact, timing or collision box changes."""
import make_power as power
from power_forms import Form

def build():
    for s,trim,grip in zip(power.SERIES,("yellow","blue","copper"),("steel","yellow","pale")):
        for kind in ("generator","turbo"):
            m=Form(s,kind)
            m.w=32
            # A swivel beside the exhaust. Local (Y,Z) hinge at 12, 3.75.
            # Outer face is x=0 on the wide model. The linkage clears the case.
            m.part("heel")
            m.box(28,11,2.7,30.77,13.18,4.82,"shell",north="stripe")
            m.box(30.76,10.52,2.48,31.28,13.32,5.1,trim)
            m.box(31.19,11.38,3.13,32,12.62,4.37,"steel",west="pin")
            m.box(28.91,5,2.4,31.42,6.17,4.93,trim)
            m.box(30.78,5,2.17,31.94,6.27,2.67,"rubber")
            m.part("counter")
            m.box(31.47,5.46,3.43,31.83,12.14,4.07,"steel")
            m.box(31.8,7.44,3.56,31.87,10.96,3.95,trim)
            m.box(31.32,4.93,2.72,31.93,6.98,4.78,grip,west="rib")
            m.box(31.26,5.58,2.69,31.96,6.27,4.82,trim)
            m.box(31.48,4.77,3.47,31.86,5.04,4.03,"steel")
            m.part("fob")
            for i in range(3):
                y=4.94-.61*i
                if i%2:
                    m.box(31.5,y-.83,3.67,31.89,y,3.83,"steel")
                else:
                    for side in (-.26,.14):m.box(31.56,y-.64,3.75+side,31.71,y,3.87+side,trim)
                    m.box(31.56,y-.76,3.49,31.71,y-.63,4.01,trim)
            m.box(31.42,2.21,3.31,31.86,3.11,4.19,grip,west="pin")
            for key in ("heel","counter","fob"):
                textures=dict(particle="frostbases:block/power/chip_"+s,skin="frostbases:block/power/night_"+s)
                power.write(power.ART/"models/block/power"/(s+"_"+kind+"_"+key+".json"),
                            dict(ambientocclusion=False,textures=textures,elements=m.parts[key]))

if __name__=="__main__":build()
