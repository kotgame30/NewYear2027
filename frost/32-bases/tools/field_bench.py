"""Mechanical implements. Axles are given in sixteenths, in the same frame as FieldKitMotion."""
from field_stock import Kit


def drill(m):
    m.hand((37,56,-17),(9,27,-4),(-1.85,2.4,-1.7),.508,
           (61,0,0),(0,1.37,1.62),.54,True)
    m.dynamic=True
    b=m.box
    # Deep blue die-cast gearbox, light magnesium bell and carbon-brush end cap.
    for z,Z,r,key in ((4.86,8,2.72,"worn"),(7.84,12.81,2.97,"blue"),
                      (12.74,13.43,2.84,"azure"),(13.4,14.4,2.6,"gun"),
                      (2.1,5.08,2.41,"alloy"),(2.04,2.58,2.53,"iron")):
        m.dial(8,10.2,z,Z,r,key,count=5)
    for x in (4.95,10.53):
        b(x,8.85,8.33,x+.52,11.56,12.48,"blue",e="krot",w="krot")
        b(x+.02,9.42,5.31,x+.53,10.94,7.53,"iron",e="vent",w="vent")
        b(x+.06,10,12.61,x+.46,11.1,13.62,"gun",e="screw",w="screw")
    b(6.39,12.76,8.35,9.61,13.36,12.38,"gun",u="vent")
    b(6.13,7.1,7.5,9.87,8.63,13.07,"gun")
    b(6.51,2.52,9.66,9.49,8.55,12.72,"grip",angle=-22.5,axis="x",pivot=(8,7.74,11))
    b(6.71,5.83,8.65,9.29,7.58,10.21,"heat","trigger")
    b(6.81,4.92,8.39,9.19,7.38,8.82,"alloy")
    b(6.83,4.89,8.7,9.17,5.26,11.16,"iron")
    # Replaceable type BP-4 capacitor, protected by rubber bumpers and a steel shoe.
    b(5.52,2.52,8.26,10.48,3.54,14.59,"plain")
    m.bevel(4.81,.49,7.46,11.19,3.07,15.17,"red",.51)
    b(5.02,.16,7.65,10.98,.93,15.08,"grip")
    for x in (4.77,10.36):
        b(x,.71,8.15,x+.87,2.73,14.44,"gun",e="ribs",w="ribs")
    b(6.26,1.05,14.76,9.74,2.71,15.27,"red",s="cell")
    # Front auxiliary handle with an insulated saddle.
    m.round(2.57,8.82,2.85,6.17,11.57,5.61,"iron","x",w="nut")
    b(2.12,8.28,2.69,4.69,10.35,5.63,"gun")
    b(1.87,7.84,2.48,4.89,8.53,5.77,"azure")
    m.round(2.19,3.72,2.91,4.59,8.13,5.33,"grip","y")
    b(2,3.12,2.65,4.79,4.05,5.58,"gun",d="pivot")
    # The spindle has keyed lands and two stepped helical flutes about (8,10.2).
    m.dial(8,10.2,1.28,1.98,2.04,"chrome",g="bit")
    m.dial(8,10.2,.08,1.33,1.86,"knurl",g="bit")
    m.dial(8,10.2,-.53,.14,1.38,"gun",g="bit",count=3)
    b(6.61,9.41,.2,9.39,11.01,2.14,"gun","bit")
    b(7.74,11.82,.18,8.26,12.12,1.23,"lemon","bit")
    b(7.41,9.61,-7.41,8.59,10.79,-.48,"iron","bit")
    for i in range(16):
        lo=-.48-(i+1)*.43
        if i%4==2:
            b(7.71,9.08,lo,8.29,11.32,lo+.43,"alloy","bit")
        else:
            b(6.88,9.91,lo,9.12,10.49,lo+.43,
              ("chrome","alloy","chrome","brush")[i%4],"bit",
              angle=(0,45,0,-45)[i%4],pivot=(8,10.2,0),axis="z")
    b(7.26,9.73,-7.89,8.74,10.67,-7.34,"gold","bit",n="chrome")
    b(7.65,9.91,-8.32,8.35,10.49,-7.84,"alloy","bit")
    # Charger interlock. Opening the two guard shoes reveals the brass contacts underneath.
    b(5.38,12.17,3.06,10.62,12.94,7.93,"gun",u="ribs")
    for x in (7.07,8.27):b(x,12.61,3.67,x+.66,13.18,7.27,"gold")
    b(6.35,13.22,3.31,7.95,13.91,7.7,"ochre","lid_l",u="hazard")
    b(8.05,13.22,3.31,9.65,13.91,7.7,"ochre","lid_r",u="hazard")
    for x,g in ((6.2,"lid_l"),(9.29,"lid_r")):
        b(x,12.81,3.57,x+.51,13.46,7.41,"iron",g)
    b(5.76,9.42,14.29,10.24,11.1,14.65,"iron")
    b(5.92,9.61,14.62,10.08,10.91,14.76,"ink")
    for i in range(6):
        x=6.04+i*.67
        b(x,9.78,14.71,x+.49,10.74,14.8,"glass")
    b(6.04,9.78,14.79,6.53,10.74,14.85,"aqua","lamp")
    b(7.47,11.29,14.35,8.53,12.02,14.49,"rubber",s="bulb")
    b(7.47,11.29,14.48,8.53,12.02,14.52,"heat","charge",s="bulb_on")
    m.inactive("lamp","charge")


def repair(m):
    m.hand((37,48,-16),(7,32,-13),(-1.9,2.44,-1.77),.532,
           (74,0,0),(0,1.28,.58),.54,True)
    m.dynamic=True
    b=m.box
    # Ceramic pencil iron, copper chisel, perforated heat guard and a Bakelite thumb lever.
    m.dial(8,8,7.19,14.62,1.69,"teal")
    m.dial(8,8,13.97,15.58,1.49,"teal_grip")
    m.dial(8,8,15.54,16.42,1.22,"gun","amp")
    m.dial(8,8,6.42,7.37,2.15,"mint")
    m.dial(8,8,5.69,6.51,1.78,"plain")
    m.dial(8,8,1.12,5.83,1.27,"heatwall")
    for z in (.67,4.87):
        m.dial(8,8,z,z+.65,1.34,"alloy")
    m.dial(8,8,-.4,.74,1.04,"gun",count=3)
    m.dial(8,8,-1.06,-.34,.83,"bronze",count=3)
    b(7.43,7.53,-3.76,8.57,8.47,-1.01,"copper")
    b(7.41,7.46,-5.27,8.59,8.14,-3.5,"tinned","tip",n="chrome")
    b(7.38,7.44,-5.29,8.62,8.16,-3.49,"orange","hot",n="hot")
    b(7.8,7.49,-5.85,8.2,7.93,-5.21,"hot","bead")
    b(7.91,7.73,-5.43,8.14,8,-5.12,"ash","fume")
    b(6.23,7.29,10.68,6.65,8.71,14.06,"teal",w="repair")
    b(9.35,7.32,10.68,9.77,8.68,14.06,"teal",e="repair")
    b(6.99,6.01,7.58,9.01,6.67,10.91,"red","lever",d="grip")
    # Bracket, pair of stamped spool cheeks, two physical windings and spring feed.
    for x in (5.28,10.21):
        b(x,8.29,9.39,x+.51,11.67,10.62,"gun")
        b(min(x,8),8.06,9.57,max(x+.51,8),8.81,10.41,"iron")
    m.round(5.08,10.75,9.53,10.92,12.19,10.97,"bronze","x",w="pivot",e="pivot")
    m.round(6.14,9.74,8.52,9.86,13.2,11.98,"tinned","x","spool",5)
    for x in (5.88,9.62):
        m.round(x,9.33,8.11,x+.5,13.61,12.39,"red","x","spool",5,e="spool",w="spool")
    # Straight approach, then a short sliding length from the guide down to the work.
    b(7.84,12.97,6.21,8.16,13.29,10.42,"solder")
    b(7.84,11.31,2.36,8.16,11.63,6.78,"solder",
      angle=-22.5,axis="x",pivot=(8,11.47,2.37))
    b(7.52,9.22,2.34,8.48,11.91,3.12,"bronze",s="screw")
    b(7.65,10.79,1.93,8.35,11.81,3.32,"iron",n="port")
    b(7.84,11.31,-4.58,8.16,11.63,2.4,"chrome","wire",
      angle=-22.5,axis="x",pivot=(8,11.47,2.37))
    b(7.62,9.44,13.1,8.38,9.95,13.84,"gun",u="bulb")
    b(7.62,9.94,13.1,8.38,9.99,13.84,"heat","pilot",u="bulb_on")
    m.inactive("hot","bead","fume","pilot")


def spanner(m):
    m.hand((12,-19,-31),(-11,-5,19),(-1.35,2.52,-1.7),.553,
           (14,-16,0),(0,1.91,1.5),.6)
    m.dynamic=True
    b=m.box
    # Cruciform forged web and a serviceable split grip. A brass ring identifies the stored line.
    b(6.7,.35,7.23,9.3,9.46,8.77,"alloy")
    m.dial(8,1,6.85,9.09,1.51,"alloy","nut",count=5)
    b(6.49,1.66,6.83,9.51,7.09,9.17,"blue_grip")
    b(6.42,1.46,6.73,9.58,2.15,9.27,"gun")
    b(6.33,6.56,6.71,9.67,7.3,9.29,"gold")
    b(7.21,2.35,9.07,8.79,6.36,9.26,"blue",s="plate")
    b(7.58,2.84,9.2,8.42,5.86,9.39,"night")
    b(7.58,2.84,9.37,8.42,5.86,9.45,"aqua","live")
    # The moving jaw rides a slotted carriage. The worm turns about X as the gap closes.
    m.bevel(4.09,8.02,6.59,11.91,12.67,9.41,"alloy",.89)
    b(4.19,10.89,6.36,11.81,11.82,9.64,"gun",s="grip")
    b(9.68,11.55,6.42,12.16,15.92,9.58,"alloy")
    b(9.59,15.33,6.61,11.83,16.78,9.39,"chrome")
    b(9.39,12.01,6.21,10.13,15.91,9.79,"gun",w="grip")
    b(4.47,11.53,6.46,6.45,15.41,9.54,"iron","jaw")
    b(5.96,12.23,6.24,6.82,15.47,9.76,"chrome","jaw",e="grip")
    b(4.31,10.9,6.17,6.7,12.47,9.83,"brush","jaw",s="nut")
    b(4.14,10.17,6.26,9.74,11.28,6.62,"iron","jaw",n="ribs")
    b(5.73,8.46,6.42,10.27,10.74,9.58,"coal")
    m.round(5.98,8.76,8.62,10.02,10.41,10.27,"brass_cut","x","worm")
    for x in (6.28,7.25,8.22,9.19):
        b(x,8.68,9.48,x+.34,10.48,10.32,"gold","worm",angle=-22.5)
    b(7.68,9.1,10.18,8.32,10.03,10.39,"red","worm")
    for x in (4.72,10.29):
        b(x,9.15,9.28,x+1,10.15,9.54,"gun",s="screw")
    m.inactive("live")


def cutters(m):
    m.hand((16,-15,-24),(-9,-7,14),(-1.52,2.33,-1.53),.53,
           (19,-24,0),(0,1.89,1.47),.55)
    m.dynamic=True
    b=m.box
    # A true pair of single forgings pivot about the same pin. One passes behind the other.
    for sign,g in ((1,"right"),(-1,"left")):
        x=8+sign*.75
        turn=dict(angle=22.5*sign,pivot=(8,9.05,8),g=g)
        z=7.95 if sign>0 else 6.91
        b(x-.64,4.27,z,x+.64,9.37,z+1.07,"iron",**turn)
        b(x-1.11,.69,6.81,x+1.11,6.26,9.19,"red_grip",**turn)
        for y in (.51,5.45):
            b(x-1.18,y,6.71,x+1.18,y+.84,9.29,"red",**turn)
        b(x-1.38,6.03,6.56,x+1.38,6.98,9.44,"lemon",**turn)
        b(x-.56,1.31,9.1,x+.56,4.66,9.37,"heat",s="stitch",**turn)
        b(6.83,7.99,z,9.17,10.66,z+1.07,"gun",**turn)
        b(7.03,10.09,6.95,8.97,13.43,9.05,"gun",**turn)
        x=8+sign*.44
        b(x-.5,12.99,7.06,x+.5,14.61,8.94,"iron",**turn)
        b(x-.31,10.61,6.85,x+.31,14.64,9.15,"chrome",**turn)
    m.dial(8,9.05,9.02,9.49,1.64,"alloy","pivot")
    m.dial(8,9.05,6.51,6.96,1.45,"iron","screw")
    b(7.12,8.68,6.9,8.88,9.42,9.36,"gun")


def wedge(m):
    m.hand((29,56,-19),(6,32,1),(-1.73,2.42,-1.72),.515,
           (90,0,0),(0,1.43,.9),.51,True)
    m.dynamic=True
    b=m.box
    # Safety orange expansion wedge. The head drives the taper between both steel cheeks.
    m.bevel(4.41,4.87,8.53,11.59,11.13,12.08,"heat",.64)
    for x in (4.31,10.52):
        b(x,5.62,8.19,x+1.17,10.38,12.28,"gun",w="paddle",e="paddle",s="hazard")
    for y in (4.5,10.61):
        b(5.18,y,8.65,10.82,y+.89,11.88,"iron")
    b(5.24,5.83,10.73,10.76,10.17,12.57,"rubber")
    b(5.85,6.35,9.54,10.15,9.65,14.09,"alloy","ram")
    m.bevel(5.19,5.84,13.73,10.81,10.16,15.29,"gun",.69,"ram",s="hazard")
    b(7.1,7.16,14.94,8.9,8.84,15.4,"gun","ram",s="nut")
    for sign,g in ((-1,"lower"),(1,"upper")):
        for i in range(5):
            n=i/4
            y=8+sign*(.39+1.46*n)
            x=1.84+.81*n
            b(8-x,y-.39,-.56+i*1.86,8+x,y+.39,1.31+i*1.86,
              "chrome" if i==0 else "alloy",g)
            if i:
                y=8+sign*(.59+1.46*n)
                b(8-x,y-.31,.77+i*1.86,8+x,y+.31,1.14+i*1.86,"iron",g)
    for i in range(4):
        t=.44+i*.35
        b(6.15,8-t,1.53+i*1.77,9.85,8+t,3.32+i*1.77,"gun","ram")
    b(6.01,6.5,8.52,9.99,9.5,10.01,"gun","ram")


def probe(m):
    m.hand((17,-30,-16),(-18,-16,-6),(-1.76,2.53,-1.52),.49,
           (10,-14,0),(0,2.29,1.28),.53)
    m.dynamic=True
    b=m.box
    # Brass pickups on a pair of steel reeds. Coil gap and jaws actually change on a notch.
    m.bevel(5.39,.24,6,10.61,7.78,10,"cork",.61)
    for y in (.52,4.46,5.73):
        b(5.21,y,5.81,10.79,y+.56,10.19,"bronze")
    b(5.57,1.08,5.76,10.43,4.45,10.24,"wood",s="kp",n="reg")
    m.bevel(4.17,5.34,6.2,11.83,12.12,10.19,"gun",.97)
    m.dial(8,8.77,5.12,10.38,3.61,"bronze","resonance",count=7)
    m.dial(8,8.77,10.37,10.58,3.28,"gun","resonance",count=7)
    b(5.53,8.65,10.61,8.21,8.89,10.78,"red","needle",
      angle=22.5,pivot=(8,8.77,10.69))
    m.dial(8,8.77,10.48,10.88,.5,"bronze","pivot",count=3)
    b(7.31,6.33,10.56,8.69,7.09,10.68,"gun",s="dim")
    b(7.31,6.33,10.65,8.69,7.09,10.75,"aqua","lamp",s="live")
    for sign,g in ((-1,"fork_l"),(1,"fork_r")):
        x=8+sign*2.15
        b(x-.72,10.42,7.1,x+.72,13.94,8.9,"iron")
        for y in (11.72,13.91):
            b(x-1.23,y,6.75,x+1.23,y+.47,9.25,"gold")
        b(x-1.12,12.11,6.94,x+1.12,13.98,9.06,"coil")
        b(x-.51,13.69,7.29,x+.51,16.97,8.71,"chrome",g)
        x-=sign*.3
        b(x-.83,16.37,7.01,x+.83,17.42,8.99,"gold",g,s="pivot")
    m.dial(8,8.77,4.93,5.61,2.77,"iron","speaker")
    m.inactive("lamp")
