"""Parts, service charges, passes and equipment for the pocket or helmet slot."""
from field_stock import pose


def pins(m,number,y,spacing,h=1.86,z=8,width=.83):
    # Tin shoulder, square brass tail and a short solder fillet at every pad.
    for i in range(number):
        x=8+(i-(number-1)/2)*spacing
        w=width/2
        m.box(x-w-.22,y-.52,z-.74,x+w+.22,y+.56,z+.74,"solder")
        m.box(x-w,y-h,z-.48,x+w,y-.35,z+.48,"gold")


def substrate(m):
    m.hand((25,-18,-29),(-17,-18,-7),(-1.22,2.52,-1.62),.44)
    b=m.box
    # Unpopulated alumina wafer on a thin copper backing. A real cut-out keys the corner.
    m.bevel(1.43,3.15,7.36,14.57,13.34,8.73,"cream",.58)
    b(2.03,3.82,8.61,13.97,12.67,8.84,"white",s="blank")
    b(2.2,3.57,7.17,13.8,12.99,7.54,"bronze",n="brush")
    for x in (2.43,12.88):b(x,4.52,8.72,x+.69,11.98,9.12,"white")
    for y in (5.55,7.97,10.39):
        b(3.08,y,8.79,12.76,y+.74,9.18,"copper")
    pins(m,6,3.52,1.88,1.16)


def board(m):
    m.hand((23,-22,-17),(-17,-23,-5),(-1.31,2.55,-1.7),.459)
    b=m.box
    m.bevel(1.28,3.03,7.13,14.72,13.91,8.65,"teal",.74)
    b(2.03,3.16,7.04,13.97,13.78,8.73,"teal",n="reverse",s="pcb")
    pins(m,7,3.49,1.73,2.26)
    # The DIP package actually stands on two rows of leads.
    for x in (4.11,9.37):
        for i in range(5):
            y=6.01+i*1.17
            b(x,y,8.51,x+1.31,y+.51,9.64,"chrome")
    b(4.99,5.63,9.2,9.8,11.62,10.04,"coal",s="chip")
    for x,k in ((2.49,"heat"),(11.66,"blue")):
        for i in range(2):
            y=5.59+i*3.47
            b(x,y-.15,8.67,x+.98,y+2.55,9.3,"solder")
            b(x-.09,y+.4,8.88,x+1.07,y+2.13,9.89,k)
    b(4.08,11.94,8.57,10.79,12.91,9.56,"plain",s="ribs")
    b(6.39,4,8.52,9.74,5.13,9.91,"bronze",s="grip")


def winding(m):
    m.hand((29,-34,-13),(-17,-12,-6),(-1.05,2.65,-1.81),.418)
    b=m.box
    for y in (2.06,12.19):
        m.round(1.85,y,1.85,14.15,y+1.69,14.15,"gun","y",count=5,u="wound",d="wound")
    m.round(3.01,3.58,3.01,12.99,12.39,12.99,"coil","y",count=5)
    for y in (3.77,11.65):
        m.round(2.85,y,2.85,13.15,y+.54,13.15,"copper","y",count=5)
    for z in (2.37,12.39):b(6.93,2.89,z,9.07,12.93,z+1.19,"cream",s="stitch")
    m.round(5.36,13.66,5.36,10.64,14.21,10.64,"bronze","y",u="port")
    # Bent wire end tucked under the insulating tape.
    b(8.42,5.74,12.03,13.95,6.37,12.82,"copper")
    b(13.31,5.94,12.01,13.99,9.07,12.86,"copper")
    b(13.19,8.67,11.74,14.15,10.86,13.06,"solder")


def optic(m):
    m.hand((19,-35,-13),(-16,-11,-7),(-1.13,2.55,-1.83),.441)
    b=m.box
    # Breech-lock lugs, knurled focusing collar and a recessed coated front element.
    for z,Z,r,k,c in ((2.17,4.72,4.23,"gun","port"),(4.08,5.08,4.86,"bronze","nut"),
                      (4.84,8.64,5.46,"rubber","iris"),(7.85,10.31,6.11,"knurl","iris"),
                      (10.18,11.07,6.01,"gun","optic"),(10.98,11.37,5.67,"azure","optic")):
        m.dial(8,8,z,Z,r,k,c,count=7)
    for x,y in ((4.11,4.1),(10.61,4.1),(4.11,10.61),(10.61,10.61)):
        b(x,y,3.03,x+1.28,y+1.28,5.01,"alloy",n="screw")
    b(6.77,12.99,5.51,9.23,13.56,9.72,"iron",u="ribs")
    b(7.68,13.15,6.31,8.32,13.84,10.36,"heat")
    b(2.67,7.48,5.94,3.43,8.52,7.96,"gold")


def servo(m):
    m.hand((21,-36,-8),(-20,-14,-8),(-1.15,2.32,-1.81),.438)
    b=m.box
    # Offset output spindle and horn. Three insulated conductors leave a rear gland.
    m.bevel(2.39,2.67,4.92,13.61,12.87,10.59,"copper",.88)
    b(2.09,3.65,5.13,13.91,11.89,6.16,"gun",n="hatch")
    m.bevel(2.23,2.57,9.89,13.77,12.97,11.26,"plain",.97)
    for x in (1,12.49):
        b(x,6.2,7.42,x+2.51,9.8,9.14,"iron",s="screw")
    for x in (3.28,11.59):
        for y in (3.52,10.91):b(x,y,11.05,x+1.13,y+1,11.46,"gun",s="cross")
    m.dial(7.42,8.52,11.22,11.81,3.26,"bronze","cog",count=7)
    m.dial(7.42,8.52,11.72,12.96,2.21,"iron","piston")
    b(6.52,3.82,12.57,8.32,13.94,13.27,"cream",angle=-45,pivot=(7.42,8.52,13))
    m.dial(7.42,8.52,13.11,13.56,1.24,"chrome","cross")
    for i,k in enumerate(("rubber","red","lemon")):
        x=6.47+i*1.04
        b(x,1.31,5.3,x+.97,3.12,6.32,k)
        b(x,1.32,1.91,x+.97,2.29,5.63,k)
    b(6.04,1.03,1.12,9.96,2.56,3.11,"rubber",n="port")


def radio(m):
    m.hand((17,-30,-16),(-18,-16,-6),(-1.22,2.36,-1.85),.461)
    b=m.box
    m.bevel(1.97,3.58,6.91,14.03,12.51,8.51,"lilac",.55)
    b(2.55,3.71,6.79,13.45,12.38,8.66,"blue",s="switchboard",n="reverse")
    pins(m,5,4.03,1.91,2.53)
    b(3.22,5.04,8.42,9.52,11.37,9.46,"alloy",s="frequency")
    b(3.71,5.45,9.2,9.02,10.94,9.88,"chrome",s="quartz")
    m.round(10.28,4.86,8.03,12.71,10.78,10.46,"coil","y",u="wound")
    for y in (4.53,10.62):
        b(10.19,y,8.16,12.8,y+.61,10.57,"bronze",u="nut")
    b(2.87,12.16,7.15,4.96,13.52,9.21,"gold")
    b(3.37,13.26,7.71,4.46,15.78,8.8,"rubber")
    b(3.31,14.98,7.65,4.52,15.91,8.86,"red")
    for i in range(3):b(5.97+i*1.98,11.19,8.32,7.19+i*1.98,12.28,9.46,"cream")


def driver(m):
    m.hand((15,-29,-9),(-14,-18,-7),(-1.28,2.53,-1.81),.46,
           (10,-16,0),(0,1.92,1.75),.48)
    b=m.box
    # Thermionic switch on an insulating base. The heat sink and high-current pins
    # make the power part recognisable next to the much flatter board and radio.
    m.bevel(1.81,3.56,4.44,14.19,6.83,11.56,"ochre",.49)
    pins(m,4,3.76,2.78,2.55,width=1.57)
    m.round(2.21,6.53,4.98,8.35,8.34,11.12,"rubber","y")
    m.round(2.73,8.17,5.54,7.83,13.51,10.64,"glass","y",s="vacuum",n="vacuum",w="vacuum")
    b(2.97,8.36,10.41,7.59,13.5,10.77,"glass",s="vacuum")
    m.round(3.22,13.15,6.01,7.34,14.23,10.13,"azure","y",u="ceramic")
    m.round(4.32,14.08,7.16,6.24,15.24,9.08,"bronze","y",u="contact")
    b(9.43,6.53,5.77,13.48,12.11,10.23,"gun",e="heat_sink")
    for y in (7.02,8.53,10.04,11.55):
        b(8.94,y,4.81,14,y+.72,11.19,"iron",u="brush")
    b(10.14,11.92,6.83,12.8,13.46,9.17,"gold",u="screw")
    for x in (3.11,10.58):
        b(x,4.18,11.21,x+2.34,6.19,11.81,"gun",s="terminal")


def cassette(m):
    m.hand((20,-29,-9),(-16,-14,-8),(-1.31,2.33,-1.83),.443,
           (72,180,0),(0,-2.52,-2.04),.44)
    b=m.box
    # Sealed fictional control insert. The shutter and twin lugs match the console slot.
    m.bevel(2.37,2.03,4.53,13.63,12.82,11.47,"red",.81)
    b(2.77,2.58,4.31,13.23,12.32,5.06,"gun",n="case")
    for x in (1.84,12.24):
        b(x,3.13,4.31,x+1.92,12.13,11.66,"gun",e="grip",w="grip")
        b(x+.12,4.97,11.49,x+1.8,10.31,11.99,"ochre",s="hazard")
        for y in (3.14,10.44):
            b(x+.12,y,11.54,x+1.8,y+1.68,12.19,"iron",s="nut")
    m.bevel(4.35,3.06,11.21,11.65,11.13,12.36,"rubber",.48)
    b(4.86,3.84,12.12,11.14,10.41,12.54,"gun",s="warning")
    b(3.68,11.51,4.93,12.32,13.63,11.91,"gun",s="vent")
    for x in (4.4,10.01):b(x,12.97,7.23,x+1.59,15.36,9.81,"iron",s="pivot")
    b(4.89,14.38,7.06,11.11,15.72,9.94,"heat",s="grip")
    pins(m,3,2.52,2.09,1.32)


def round_cell(m):
    m.hand((21,-37,-16),(-17,-15,-7),(-1.07,2.43,-1.95),.433)
    b=m.box
    # A reusable-looking impulse cell with the same ceramic feed-tray bull's-eye.
    for z,Z,r,k,cap in ((2.19,4.61,5.46,"iron","mount"),(4.54,11.49,4.61,"brass_cut","wound"),
                        (11.41,13.34,5.38,"gun","round"),(13.26,13.96,4.54,"bronze","round")):
        m.dial(8,8,z,Z,r,k,cap,count=7)
    m.dial(8,8,2.03,2.4,4.12,"gun","mount")
    for x,k in ((2.82,"red"),(12.13,"red")):
        b(x,6.98,4.14,x+1.05,9.02,11.72,k)
    for y in (2.8,12.15):
        b(6.28,y,4.29,9.72,y+1.05,11.69,"cream",u="ribs")
    m.dial(8,8,13.83,14.4,1.69,"gold","live")
    for x in (3.49,11.28):
        b(x,7.39,13.22,x+1.23,8.61,14.14,"alloy",s="cross")


def escapement(m):
    m.hand((23,-28,13),(-17,-15,-6),(-1.21,2.39,-1.88),.435)
    b=m.box
    # Bell's square follower, eccentric nose, four notches and rectangular pull.
    m.bevel(2.08,3.09,4.16,13.92,13.09,7.68,"pine",.94)
    b(3.11,4.64,3.67,12.89,11.54,4.47,"gun",n="spring")
    for x in (1.39,13.18):b(x,5.62,4.59,x+1.43,10.38,7.93,"iron",s="screw")
    b(7.12,7.19,3.29,8.88,8.91,10.86,"gun")
    m.dial(8,8.35,8.03,10.93,4.55,"copper","gear",count=7)
    m.dial(8,8.35,10.79,11.53,1.84,"bronze","pivot")
    b(6.56,12.16,8.39,9.44,14.36,10.68,"gold",u="screw")
    for x,y in ((4.62,7.75),(10.21,7.75),(7.4,5.08),(7.4,10.67)):
        b(x,y,10.81,x+1.16,y+1.16,11.26,"gun",s="screw")
    for x in (4,11.2):
        b(x,1.97,7.57,x+.8,6.16,9.89,"bronze")
        b(x-.6,4.68,7.59,x+1.4,6.42,10.31,"iron",s="screw")
    b(4,1.56,7.3,12,2.44,9.93,"gold")
    b(6,1.21,9.83,10,2.91,10.68,"red",s="grip")


def chalk(m):
    m.hand((17,-30,-33),(-7,-12,21),(-1.41,2.29,-1.62),.516,
           (11,-12,0),(0,2.47,1.09),.55)
    m.dynamic=True
    b=m.box
    # A builder's flat chalk holder. The slider follows the scored rail.
    m.bevel(5.5,1.26,6.31,10.5,11.02,9.69,"azure",.42)
    b(5.67,1.12,6.15,10.33,2.19,9.85,"bronze",d="cross")
    b(5.27,8.48,6.14,10.73,11.26,9.86,"rubber",s="flag",n="grip")
    b(5.68,10.94,6.36,10.32,11.91,9.64,"chrome")
    b(6.1,11.86,6.87,9.9,14.61,9.13,"white","slider",s="tip",n="tip")
    b(6.28,14.57,7.23,9.72,15.66,8.77,"white","slider",u="tip")
    b(7.21,2.41,9.41,8.79,8.71,9.92,"gun",s="ribs")
    b(6.68,5.63,9.88,9.32,7.36,10.51,"gold","slider",s="brass_cut")
    b(6.64,1.98,5.97,9.36,8.65,6.55,"gun",n="grip")
    b(7.21,4.36,5.36,8.79,8.52,6.17,"iron")


def paper(m):
    m.hand((13,-16,-13),(-21,-22,-9),(-1.27,2.61,-1.67),.476,
           (18,-9,0),(0,1.62,.68),.44)
    b=m.box
    b(.53,2.16,7.63,15.47,13.84,8.39,"cream",n="stamp")
    b(.76,2.52,8.31,15.24,13.69,8.58,"white")
    b(1.33,5.31,8.52,14.67,12.85,8.73,"gun",s="polar_photo")
    b(1.42,3.01,8.49,6.53,4.86,8.69,"cream",s="press")
    for x in (11.89,12.81,13.73):
        b(x,3.14,8.49,x+.53,4.35,8.65,"bronze")
    # Fold-over brass paper clip and a small red film edge.
    b(11.04,12.01,7.33,13.87,14.14,8.03,"bronze")
    b(11.16,13.21,7.78,13.75,14.03,9.27,"red")
    b(11.73,12.29,8.55,13.18,13.56,9.18,"gold",s="screw")


def charge(m):
    m.hand((19,-22,-11),(-19,-18,-9),(-1.23,2.46,-1.58),.439)
    b=m.box
    # Portion is a dry charge. All three wrappings have crimped seals, no liquid meniscus.
    kind=m.key.split("_")[0]
    if kind=="resin":
        m.bevel(2.48,2.34,6.03,13.52,12.35,9.97,"cork",.71)
        b(3.21,2.66,5.74,12.79,12.28,10.26,"ochre",n="cloth",s="resin")
        b(2.14,11.98,6.07,13.86,13.87,9.93,"bronze",s="brass_cut")
        b(2.71,12.87,9.81,13.29,13.49,10.46,"gold")
        b(3.04,1.69,6.62,12.96,2.91,9.38,"cream",s="ribs")
        b(11.78,11.43,10.09,13.49,13.12,10.73,"red",s="seal")
    elif kind=="mist":
        m.bevel(2.22,3.51,4.74,13.78,12.12,11.26,"iron",1.17)
        m.round(2.76,3.37,4.42,13.24,12.65,11.58,"white",s="mist",n="hatch",count=5)
        for y in (2.27,12.14):b(2.14,y,6.13,13.86,y+1.66,9.87,"mint",s="knurl")
        for x in (2.15,12.95):
            b(x,4.86,5.27,x+.9,10.77,10.73,"plain",w="grip",e="grip")
        b(7.17,12.14,9.3,8.83,13.92,10.38,"red")
    else:
        m.bevel(3.47,1.98,5.59,12.53,13.92,10.41,"blue",.71)
        b(4.14,2.36,5.44,11.86,13.64,10.56,"azure",s="frost",n="snowstamp")
        for y in (1.19,13.47):
            b(3.75,y,5.72,12.25,y+1.28,10.28,"chrome",s="knurl")
        for x in (3.15,11.73):
            b(x,4.61,5.53,x+1.12,11.29,10.47,"mint",w="grip",e="grip")
        b(8.97,12.92,10.36,11.64,14.37,10.73,"white",s="snowstamp")


def pass_card(m):
    m.hand((14,-18,-12),(-20,-22,-8),(-1.14,2.55,-1.49),.46,
           (72,180,0),(0,-2.38,-2.2),.46)
    b=m.box
    index=("pass","pass_standard","pass_despicable","pass_phineas").index(m.key)
    if not index:
        m.overrides=[dict(predicate={"custom_model_data":value},model="frostbases:item/"+key)
                     for value,key in ((1,"pass_standard"),(2,"pass_despicable"),(3,"pass_phineas"),
                                       (81,"yard_host"),(82,"yard_raider"))]
    edge=("cream","pine","gun","lilac")[index]
    metal=("iron","bronze","chrome","copper")[index]
    back=("blank","date","plate","stitch")[index]
    m.bevel(1.01,2.54,7.42,14.99,13.46,8.58,edge,.54)
    b(2.05,3.31,7.28,13.95,12.69,8.76,"cream",s="seal"+str(index+1),n=back)
    # A real crimped clip, with an opening between the pin and its sides.
    for x in (5.71,9.37):
        b(x,12.7,7.23,x+.92,15.07,8.61,metal)
    b(6.2,14.51,7.15,9.8,15.68,8.69,metal)
    b(5.1,12.47,6.97,10.9,13.64,8.96,metal,s="ribs")
    if index==1:
        b(1.03,3.69,7.12,1.89,12.31,9.04,"cork",s="stitch")
        b(14.03,3.69,7.12,14.89,12.31,9.04,"cork",s="stitch")
        b(11.94,2.91,8.68,13.63,4.6,9.15,"red",s="seal")
    elif index==2:
        for x in (.88,13.58):
            for y in (3.42,10.05):
                b(x,y,7.26,x+1.54,y+2.42,8.97,"iron",s="pivot")
        b(2,2.28,7.13,14,3.34,8.93,"lemon",s="hazard")
    elif index==3:
        b(.69,3.89,7.12,2.12,12.46,8.95,"teal")
        b(13.71,6.34,7.05,15.48,11.66,9.19,"bronze",s="coil")
        b(13.93,11.41,7.66,15.31,13.64,8.82,"alloy")
        b(13.59,13.23,7.23,15.71,14.81,9.21,"red",s="bulb_on")


def badge(m):
    m.hand((8,-15,-5),(-15,-18,-5),(-1.15,2.46,-1.48),.43,
           (72,180,0),(0,-2.38,-2.1),.43)
    b=m.box
    raid=m.key=="yard_raider"
    fill="red" if raid else "teal"
    edge="gun" if raid else "gold"
    if not raid:
        m.dial(8,7.9,6.9,8.66,6.46,edge,count=7)
        m.dial(8,7.9,8.52,9.1,5.64,fill,count=7)
        # Keep the original house and doorway legible in a sixteen-pixel slot.
        b(4.77,4.27,8.94,11.23,9.29,9.48,"gold")
        b(6.81,4.06,9.42,9.19,7.36,9.66,fill)
        for i in range(4):
            w=4.23-i*.94
            b(8-w,8.94+i*.83,9.04,8+w,9.8+i*.83,9.56,"chrome")
        b(4.69,9.29,9.01,5.74,11.39,9.49,"chrome")
    else:
        m.bevel(1.84,5.18,6.94,14.16,13.89,8.88,fill,1.12)
        for i in range(4):
            w=5.1-i*1.14
            b(8-w,4.12-i*1.04,6.98,8+w,5.26-i*1.04,8.82,fill)
        m.bevel(2.78,6.56,8.61,13.22,10.67,9.37,"ink",.52)
        for x in (4.11,9.62):b(x,7.88,9.21,x+2.27,9.33,9.68,"white")
        b(5.05,4.01,8.7,10.95,5.13,9.12,"heat",s="grip")
    b(4.14,6.1,6.63,11.86,11.15,7.21,edge,n="loan" if raid else "true")
    b(7.19,3.45,6.07,8.81,8.71,6.77,"iron",n="grip")
    for x in (6.43,8.7):b(x,13.42,7.26,x+.87,15.48,8.44,edge)
    b(6.78,14.92,7.26,9.22,15.89,8.44,edge)


def filter_insert(m,spent=False):
    m.hand((19,-31,-14),(-16,-19,-5),(-1.2,2.44,-1.66),.441)
    b=m.box
    # Sealed paper pleats and a bayonet socket. Both the mask and the exhaust accept the insert.
    m.bevel(2.57,2.12,4.32,13.43,13.88,11.68,"iron",.9)
    b(3.11,2.73,3.96,12.89,13.35,12.04,"cream",n="filter",s="filter")
    for y in (2.28,11.89):
        b(2.69,y,3.81,13.31,y+1.79,12.19,"teal",s="knurl")
    for x in (2.77,11.91):
        b(x,3.57,3.58,x+1.32,12.43,12.42,"white",w="ribs",e="ribs")
    for x in (2.31,12.96):
        b(x,4.18,5.73,x+.73,11.82,10.27,"gun",e="vent",w="vent")
        for y in (3.67,11.45):
            b(x-.06,y,4.14,x+.79,y+.76,11.86,"teal")
    m.dial(8,8,11.79,12.52,3.22,"gun","filter_low" if spent else "filter_good")
    m.dial(8,8,12.43,12.86,2.41,"red" if spent else "teal","filter_low" if spent else "valve")
    b(5.39,13.26,6.12,10.61,14.63,9.88,"gun",u="port")
    b(6.19,1.51,6.54,9.81,2.37,9.46,"bronze")
    b(5.43,5.74,3.79,10.57,10.26,4.39,"pine",n="sieve")


def mask(m):
    # HEAD uses -Z for the face. Keep the existing eye line and outer-skin clearance.
    m.hand((14,202,0),(-15,163,1),(-1.21,2.76,-1.89),.367,
           (12,164,0),(0,2.06,1.11),.356)
    m.display["fixed"]=pose((0,180,0),scale=.78)
    m.display["head"]=dict(rotation=[0,0,0],translation=[0,0,0],scale=[1,.93,1.18])
    b=m.box
    for x in (.12,15.18):
        for y in (3.57,9.47):
            b(x,y,1.36,x+.7,y+1.62,14.73,"rubber",w="grip",e="grip")
        for z in (2.06,11.67):
            b(x,4.7,z,x+.7,9.95,z+1.32,"gun",w="stitch",e="stitch")
        b(x-.08,4.26,3.78,x+.78,6.44,5.96,"bronze",e="screw",w="screw")
    for y in (3.59,9.49):
        b(.27,y,14.32,15.73,y+1.58,15.12,"rubber",s="grip")
        b(6.53,y-.26,14.2,9.47,y+1.86,15.36,"iron",s="hatch")
    b(.21,9.63,1.21,15.79,11.07,1.87,"rubber",n="grip")
    for x in (1.01,13.57):
        b(x,9.19,1.03,x+1.42,11.31,1.94,"bronze",n="nut")
    b(.43,3.91,.92,15.57,5.39,1.92,"gun",n="ribs")
    m.bevel(1.47,1.05,.74,14.53,6.37,1.85,"rubber",.96)
    b(5.92,5.98,.63,10.08,7.03,1.69,"iron",n="mask_back")
    for x in (1.38,11.39):
        b(x,1.53,.39,x+3.23,5.94,1.21,"mint",n="filter")
        b(x-.13,1.3,.27,x+3.36,2.08,1.44,"teal")
        b(x-.13,5.48,.27,x+3.36,6.14,1.44,"teal")
        for s in (x-.04,x+2.88):
            b(s,1.9,.26,s+.41,5.68,.78,"gun")
    m.round(5.22,1.04,.38,10.78,6.6,.81,"gun",count=7,n="face_cup")
    if m.key=="respirator":
        b(7.23,3.39,.22,8.77,4.25,.55,"red",n="hazard")
        m.overrides=[dict(predicate={"frostbases:filter_life":n},model="frostbases:item/respirator_"+name)
                     for n,name in ((.5,"low"),(1,"good"))]
    else:
        good=m.key.endswith("_good")
        m.round(5.57,1.39,.04,10.43,6.25,.5,"teal" if good else "red",count=7,
                n="filter_good" if good else "filter_low")
        for x in (2.4,12.4):
            b(x,1.49,.19,x+1.2,2.77,.41,"aqua" if good else "heat")

def mechanical_seal(m):
    """Two folded sleeves, wound cotton and a brittle wax compass.
    The band is pulled out and pinned across the jambs on installation.
    """
    m.hand((15,-21,-17),(-17,-18,-9),(-1.25,2.95,-1.69),.468,
           (11,-23,0),(0,2.5,1.67),.486)
    b=m.box
    for side in (-1,1):
        x=8+4.32*side
        m.round(x-1.6,4.7,6.45,x+1.6,11.3,9.55,"thread",axis="y",count=5)
        for y in (4.11,11.21):
            m.round(x-1.97,y,6.13,x+1.97,y+.75,9.87,"knurl",axis="y",u="bearing",d="bearing",count=5)
        m.round(x-.61,3.55,7.39,x+.61,12.41,8.61,"gold",axis="y",u="cross",d="cross")
        for y in (5.24,10.05):
            b(x-.8,y,9.12,x+.8,y+.77,10.2,"bronze",s="cross")
        x+=1.46*side
        m.bevel(x-.51,4.53,7.48,x+.51,11.41,9.93,"gun",.3)
    # folded paper tape with visible graduations and a duplicate serial on the back
    m.bevel(2.16,6.43,6.08,13.84,9.57,6.51,"cream",.22,n="bandage")
    b(4.75,5.87,5.96,11.25,10.13,6.47,"cream",n="numbered")
    m.bevel(2.12,6.38,9.36,13.88,9.66,9.91,"khaki",.18,s="bandage")
    for x in (4.34,10.85):
        b(x,5.54,8.21,x+.81,10.59,10.18,"alloy",s="brush")
    for x,y,a in ((7.14,3.7,-22.5),(9.17,4.14,22.5)):
        b(x-1,y,8.44,x+.68,7.9,9.16,"cream",angle=a,s="bandage")
    # Uneven wax skirt, thumbprint in relief, two cooled drips.
    m.dial(8,8.12,9.76,10.69,3.81,"red",count=7)
    m.dial(7.92,8.05,10.61,11.11,3.41,"red","witness",count=9)
    b(5.58,4.48,9.82,6.31,5.64,10.42,"red")
    b(9.27,4.13,9.77,10.18,5.57,10.53,"red")
    b(10.03,5.18,9.91,10.94,6.22,10.62,"heat")
    b(6.41,11.54,9.83,7.25,11.91,10.49,"red")
