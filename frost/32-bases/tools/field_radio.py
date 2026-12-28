"""Radio and test equipment. Printed arcs share their pivots with the moving indices."""
from field_stock import Kit


def tester(m):
    m.hand((15,-24,-10),(-23,-24,-5),(-1.09,2.52,-2.16),.516,
           (11,-12,0),(0,1.9,1.18),.48)
    m.dynamic=True
    b=m.box
    # Pressed fibre back box, Bakelite cheeks, ivory range switch and a sunken mirror scale.
    m.bevel(3.41,1.3,5.51,12.59,14.48,10.05,"gun",.69)
    m.bevel(3.54,1.72,5.18,12.46,14.16,5.86,"rubber",.77)
    b(4.19,7.77,4.99,11.81,13.07,5.28,"gun",n="tool")
    b(4.63,2.5,4.89,11.37,7.83,5.23,"iron",n="plate")
    b(6.78,2.73,4.53,9.22,3.54,5.18,"rubber")
    b(3.83,7.89,9.94,12.17,13.89,10.53,"ink")
    b(4.22,8.35,10.36,11.78,13.39,10.55,"white",s="meter")
    for x in (3.83,11.78):b(x,8.27,10.41,x+.39,13.54,10.98,"plain")
    for y in (7.89,13.39):b(3.86,y,10.46,12.14,y+.48,10.96,"plain")
    # Center of movement (8,8.98). Zero is 67.5 degrees to the left of vertical.
    b(4.92,8.885,10.59,8.46,9.075,10.73,"red","needle",
      angle=-22.5,pivot=(8,8.98,10.67))
    m.dial(8,8.98,10.48,10.83,.47,"gun","pivot",count=3)
    b(3.76,1.71,9.94,12.24,7.91,10.41,"cream")
    m.dial(8,4.81,10.28,10.57,2.55,"gun","selector",count=7)
    m.dial(8,4.81,10.51,11.34,1.45,"grip","screw",count=5)
    b(7.43,3.51,11.17,8.57,6.52,11.79,"gun","wheel")
    b(7.81,5.51,11.63,8.19,6.58,11.88,"white","wheel")
    b(10.47,6.19,10.27,11.7,7.43,10.62,"plain",s="dim")
    b(10.47,6.19,10.61,11.7,7.43,10.68,"aqua","test",s="live")
    b(10.47,6.19,10.61,11.7,7.43,10.68,"heat","limit",s="bulb_on")
    b(4.27,5.71,10.3,5.63,7.17,10.64,"rubber",s="screw")
    # Real test leads, boots and two probe handles stored in split clips along the case.
    for sign,k,tip in ((-1,"rubber","pack_neg"),(1,"red","pack_pos")):
        x=8+sign*5.42
        t=8+sign*3.07
        m.dial(t,3.08,10.4,10.96,.79,k,tip,count=3)
        b(t-.24,.34,10.66,t+.24,3.01,11.13,k)
        b(min(x,t)-.23,.13,10.47,max(x,t)+.23,.65,11.11,k)
        b(x-.23,.16,8.06,x+.23,.62,10.72,k)
        b(x-.29,.46,7.94,x+.29,4.37,8.52,k)
        for y in (4.11,8.62):
            b(min(x-.7,8),y,7.36,max(x+.7,8),y+.72,8.59,"plain")
        b(x-.61,3.32,7.61,x+.61,10.19,8.88,k)
        b(x-.83,9.91,7.31,x+.83,10.62,9.11,k)
        b(x-.42,10.54,7.79,x+.42,12.37,8.67,k)
        b(x-.22,12.29,8.02,x+.22,14.89,8.44,"chrome")
    m.inactive("test","limit")


def yagi(m,x,y,z,s=1,g="body"):
    # Two directors, one driven folded element and a long reflector.
    b=m.box
    b(x-.3*s,y,z-.32*s,x+.3*s,y+7.13*s,z+.32*s,"bronze",g)
    for i,half in enumerate((5.52,4.98,4.29,3.83)):
        v=y+(.84+1.93*i)*s
        b(x-.53*s,v-.51*s,z-.47*s,x+.53*s,v+.47*s,z+.47*s,"cream",g)
        col="copper" if i==1 else "alloy"
        b(x-half*s,v-.24*s,z-.25*s,x+half*s,v+.24*s,z+.25*s,col,g)
        if i==1:
            for t in (x-half*s,x+(half-.46)*s):
                b(t,v-.25*s,z-.28*s,t+.46*s,v+.87*s,z+.28*s,"bronze",g)
            b(x-half*s,v+.55*s,z-.22*s,x+half*s,v+.97*s,z+.22*s,"copper",g)
    b(x-.48*s,y+6.84*s,z-.44*s,x+.48*s,y+7.51*s,z+.44*s,"red",g)


def finder(m):
    m.hand((14,-23,-9),(-19,-18,-5),(-1.33,2.56,-2.16),.503,
           (11,-14,0),(0,2.27,1.12),.47)
    m.dynamic=True
    b=m.box
    # Army-green field receiver with a sun hood and a slide-on battery box.
    m.bevel(3.81,1.24,5.54,12.19,13.04,10.45,"olive",.76)
    b(4.09,.77,5.32,11.91,3.28,10.64,"pine")
    b(4.61,1.52,10.52,11.39,3.12,10.8,"gun",s="vent")
    for x in (4.38,11.14):
        b(x,2.01,10.62,x+.48,2.49,10.89,"plain",s="screw")
    b(4.47,.5,5.66,11.53,1.38,10.36,"gun")
    b(4.35,3.16,5.08,11.65,11.93,5.82,"pine",n="vent")
    b(5.36,6.19,4.79,10.64,9.41,5.3,"iron",n="rx")
    b(3.39,4.19,6.13,4.39,11.69,9.52,"grip",w="rx")
    b(11.62,3.21,6.15,12.77,12.13,9.48,"grip",e="vent")
    for y in (3.55,11.25):
        b(12.4,y,6.69,13.12,y+.65,8.91,"bronze")
    b(12.81,3.89,6.87,13.54,11.61,8.73,"cloth",e="stitch")
    m.dial(7.48,9,10.21,11.13,3.47,"gun","bearing",count=7)
    b(4.55,12.23,9.79,10.41,12.72,11.47,"pine")
    b(7.31,7.45,11.19,7.65,11.39,11.33,"aqua","azimuth")
    b(7.29,9.91,11.23,7.67,11.35,11.4,"amber","azimuth")
    b(7.13,11.07,11.2,7.83,11.6,11.43,"heat","azimuth")
    m.dial(7.48,9,11.08,11.62,.45,"gun","pivot",count=3)
    m.dial(7.48,9,11.61,11.68,.37,"aqua","live","near",count=3)
    # S-meter below the compass, a vertical cell monitor and a top watch pilot.
    b(4.43,3.58,10.26,9.51,5.22,10.77,"gun")
    for i in range(4):
        x=4.72+1.17*i
        b(x,3.78,10.71,x+.91,5,10.86,"glass")
    b(4.72,3.78,10.84,5.63,5,10.91,"aqua","signal")
    b(11.06,5.51,10.23,12.04,10.98,10.72,"ink")
    for i in range(5):b(11.19,5.78+i,10.63,11.91,6.52+i,10.79,"glass")
    b(11.19,5.78,10.76,11.91,6.52,10.87,"lemon","charge")
    b(11.06,11.21,10.3,12.04,12.18,10.64,"gun",s="dim")
    b(11.06,11.21,10.63,12.04,12.18,10.71,"orange","watch",s="bulb_on")
    m.dial(10.68,4.2,10.38,11.41,.84,"knurl","screw",count=3)
    # A stock whip fits the same socket as the large directional array.
    m.round(4.02,12.57,6.6,6.36,13.89,8.94,"gun","y",u="port")
    b(4.57,13.54,7.1,5.81,14.69,8.34,"gold")
    b(4.86,14.64,7.39,5.52,17.29,8.05,"alloy","whip")
    b(4.73,16.98,7.26,5.65,17.68,8.18,"red","whip")
    yagi(m,5.19,14.5,7.72,.66,"array")
    m.round(8.82,12.57,6.47,11.64,14.3,9.29,"knurl","y","dial",5,u="selector")
    b(9.98,14.22,8.01,10.48,14.5,9.04,"lemon","dial")
    m.inactive("azimuth","near","signal","watch","charge","array")


def pack(m):
    m.hand((23,-32,-8),(-22,-17,-4),(-1.42,2.26,-2.09),.464,
           (72,180,0),(0,-1.92,-2.62),.438)
    m.dynamic=True
    b=m.box
    # The bank is held between stamped carrier plates. The real cell ends remain visible.
    b(2.61,1.04,4.05,13.39,11.74,11.95,"ochre")
    m.bevel(2.14,.55,3.64,13.86,2.68,12.36,"gun",.47)
    m.bevel(2.09,10.69,3.52,13.91,12.86,12.48,"gun",.52)
    for sign in (-1,1):
        x=8+sign*5.47
        for z in (5.46,8,10.54):
            m.round(x-1.11,2.49,z-1.07,x+1.11,10.98,z+1.07,"orange","y")
            for y in (3.13,9.1):b(x-1.14,y,z-1.1,x+1.14,y+.71,z+1.1,"bronze")
        b(x-1.24,5.07,4.19,x+1.24,6.17,11.81,"rubber",w="knurl",e="knurl")
    b(3.23,3.02,11.59,12.77,10.38,12.42,"ochre")
    m.dial(6.71,6.97,12.15,12.96,3,"gun","battery",count=7)
    b(4.47,6.85,13,6.96,7.09,13.18,"red","needle",
      angle=22.5,pivot=(6.71,6.97,13.08))
    m.dial(6.71,6.97,12.91,13.3,.46,"bronze","screw",count=3)
    b(10.03,4.1,12.34,12.41,10,12.82,"gun")
    for i in range(5):
        y=4.28+i*1.12
        b(10.28,y,12.78,12.16,y+.83,12.96,"glass")
    b(10.28,4.28,12.91,12.16,5.11,13.04,"aqua","lamp")
    b(4.42,2.83,3.84,11.58,10.56,4.32,"iron",n="plate")
    b(5.79,7.13,3.57,10.21,9.51,4.02,"gun",n="cell")
    b(6.37,3.85,3.21,9.63,6.72,4.31,"rubber",n="port")
    # Threaded terminals sit in front of the hinged handle.
    for x,k,face in ((4,"red","pack_pos"),(12,"rubber","pack_neg")):
        m.round(x-1.14,12.69,9.36,x+1.14,13.93,11.64,k,"y",u=face)
        m.round(x-.81,12.69,5.51,x+.81,14.1,7.32,"iron","y",u="screw")
        b(x-.54,13.66,5.83,x+.54,16.34,7.04,"iron","handle")
    b(3.7,15.82,5.58,12.3,17.09,7.51,"plain","handle")
    b(5,15.64,5.32,11,17.27,7.77,"grip","handle")
    m.inactive("lamp")


def aerial(m):
    m.hand((24,-34,-22),(-13,-7,14),(-1.35,2.21,-1.92),.499)
    b=m.box
    m.round(6.22,.84,6.22,9.78,2.18,9.78,"knurl","y",d="socket")
    m.round(6.58,2,6.58,9.42,4.74,9.42,"cream","y")
    b(6.25,2.18,6.25,9.75,4.49,9.75,"pine",s="whip",n="port")
    m.round(7.21,4.42,7.21,8.79,8.16,8.79,"gun","y")
    for y in (4.85,5.92,6.99):b(6.92,y,6.92,9.08,y+.44,9.08,"bronze")
    yagi(m,8,7.72,8,1.13)


def mark(m):
    m.hand((17,-33,-17),(-17,-17,-8),(-1.02,2.49,-1.51),.45,
           (72,180,0),(0,-2.41,-2.45),.5)
    m.dynamic=True
    b=m.box
    # Hook, staked shoe and swinging interlock. A coded seal closes the latch.
    m.dial(8,7.63,6.11,9.78,4.59,"gun","socket",count=7)
    m.dial(8,7.63,9.57,10.2,4.16,"bronze","speaker",count=7)
    m.dial(8,7.63,10.07,10.59,2.97,"lilac","cap",count=5)
    m.dial(8,7.63,10.54,10.76,1.61,"gun","dim",count=5)
    m.dial(8,7.63,10.75,10.92,1.59,"aqua","live","beacon",count=5)
    m.dial(8,7.63,5.36,6.23,3.48,"iron","plate")
    b(6.89,10.96,6.59,9.11,12.48,9.41,"gold",s="pivot")
    b(5.66,11.48,7.55,6.67,15.39,8.45,"copper")
    b(6.39,14.71,7.55,9.62,15.88,8.45,"copper")
    b(9.32,13.91,7.55,10.34,15.39,8.45,"copper")
    b(8.77,11.4,7.51,9.72,14.17,8.49,"chrome","clip",
      angle=-22.5,pivot=(9,11.75,8))
    b(5.17,1.64,6.33,10.83,4.52,9.67,"pine")
    b(5.54,1.66,9.66,10.46,3.42,10.24,"pine",s="mark")
    b(5.17,1.16,6.28,10.83,1.97,9.72,"iron",d="port")
    for x in (5.76,8.98):
        b(x,.45,7.01,x+1.26,1.41,8.99,"gold")
    m.inactive("beacon")


def tuner(m):
    m.hand((16,-28,-18),(-18,-16,-7),(-1.17,2.32,-1.73),.482,
           (72,180,0),(0,-2.33,-2.23),.515)
    m.dynamic=True
    b=m.box
    # Spring terminal bridge. A tiny contact replicates the authorised hand puzzle's cursor.
    m.bevel(3.08,3.07,6.01,12.92,12.21,9.99,"night",.75)
    b(4.41,3.98,5.76,11.59,11.33,6.33,"pine",n="pcb")
    for x,k in ((3.14,"red"),(11.49,"azure")):
        b(x,3.91,5.83,x+1.37,12.56,10.27,k,s="grip")
        b(x+.2,11.88,7.31,x+1.17,15.12,8.69,k)
    b(3.79,14.02,7.31,12.21,15.13,8.69,"copper")
    b(5.17,13.66,6.96,10.83,15.49,9.04,"tape")
    for i in range(4):
        x=4.3+2.17*i
        b(x-.48,1.81,6.61,x+.48,3.82,9.39,"cream")
        b(x-.31,.54,7.22,x+.31,1.97,8.78,"gold")
    b(4.74,7.29,9.87,11.26,11.42,10.25,"ink",s="glassbar")
    b(4.86,7.39,10.24,5.33,11.33,10.51,"aqua","finger")
    for i in range(3):
        x=5.59+i*2.39
        m.dial(x,5.59,9.86,10.59,.77,"gun","dim",count=3)
    m.dial(5.59,5.59,10.57,10.66,.74,"aqua","live","ok",count=3)
    m.inactive("ok")
