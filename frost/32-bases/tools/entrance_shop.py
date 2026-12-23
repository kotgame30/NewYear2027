"""Joinery for non-branded frames, sliding survey doors and five interchangeable finishes."""
from math import cos,sin,pi
from pixels import Sprite,grain,shift
from power_forms import Form
from presswork import poly,ray,INK,CREAM,SEA,bolt
from make_power import ART,write,move

HOME=ART/"models/block/entrance"
ROOT="frostbases:block/"
PALETTES=[
    (0x67412d,0x38252a,0xd19452,0xc58244,0x6cbfc0),
    (0x374150,0x151b27,0x94a2a3,0xdc512f,0xf3ac4e),
    (0x143c45,0x162e39,0xf2bc68,0x52beac,0xfdeca4),
    (0x3b8470,0x225256,0xcd7744,0xe3aa70,0x52ebd8),
    (0xd4e1dc,0x304657,0x7393a3,0xd09630,0x9fe5f8),
]


def art():
    spread=Sprite(512,512,INK)
    for idx,(body,shade,rim,mark,glow) in enumerate(PALETTES):
        for j in range(8):
            c=[body,rim,shade,mark,body,shade,shade,shade][j]
            tile=Sprite(64,64,c)
            b,d=tile.rect,tile.disk
            tile.plate(0,0,64,64,c,1)
            if j in (0,4):
                if idx==0:
                    for col in range(0,64,16):
                        for x in range(16):
                            start=(x*23+col*3+13)%64
                            dep=(x*13+col*17)%47
                            for y in range(start,start+dep):
                                v=(y-64 if y>=64 else y)
                                tile.dot(x+col,v,shift(c,grain(x,v)*1.5+17*sin(x*43+col*.25)))
                        b(col,0,1,64,shade)
                        b(col+1,0,1,64,shift(body,23))
                        b(col+15,0,1,64,shift(shade,13))
                        if col%32==0:
                            d(col+8,col+15,4,0x583027,True)
                else:
                    for y in (4,58):
                        b(4,y,56,2,shade);b(5,y+1,54,1,rim)
                    for x in (4,58):
                        b(x,5,2,54,shade);b(x+1,5,1,54,rim)
                        for y in (7,55):tile.screw(x,y)
                if idx==3:
                    for i in range(35):
                        x,y=6+(i*19)%53,5+(i*i*13)%53
                        b(x,y,1+i%3,1+i%7,shift(c,(-1)**i*(i%20)))
                if idx==1:
                    for x in range(-47,50,12):
                        for i in range(5):tile.line(x+i,63,x+63+i,0,shift(body,-12))
                if j==4:
                    if idx==0:
                        d(32,27,19,shade);d(34,24,13,rim);d(39,20,11,shade)
                        for x,y in ((17,32),(30,28),(45,32)):
                            poly(tile,shade,(x-10,52),(x,y),(x+10,52))
                            poly(tile,rim,(x-6,y+12),(x,y),(x+5,y+13),(x,y+8))
                    elif idx==1:
                        for y in (16,26,36,46):
                            b(11,y,42,6,shade);b(12,y,41,1,rim)
                            b(37,y+2,13,2,mark)
                    elif idx==2:
                        for x in (10,18,26,38,46,54):tile.line(32,48,x,11,rim)
                        for y in (14,25,36,47):
                            tile.line(11,y,32,y+9,rim);tile.line(32,y+9,53,y,rim)
                    elif idx==3:
                        for i in range(4):
                            for x in range(10,54):
                                y=16+i*10+round(3*sin(x*.31+i*.62))
                                b(x,y,1,3,shade);b(x,y,1,1,rim)
                    else:
                        b(12,21,40,4,shade);b(12,27,40,2,rim)
                        b(21,34,22,10,shade);b(25,36,6,6,glow);b(34,36,5,6,mark)
            if j==5:
                for r,col in ((31,shade),(29,rim),(25,body),(23,shade),(20,0x194258),(16,0x31647a)):
                    d(31,31,r,col,True)
                ray(tile,31,31,25,12,shade)
                for x in range(16,26):tile.line(x,32,31,x+1,glow)
                tile.line(27,39,41,25,glow)
                if idx==2:
                    for a in range(4):
                        x=cos(a*pi/2);y=sin(a*pi/2)
                        poly(tile,rim,(31-int(y*4),31+int(x*4)),(31+int(x*20),31+int(y*20)),(31+int(y*4),31-int(x*4)))
                    d(31,31,5,shade);d(31,31,3,glow)
            if j==6:
                for r,col in ((31,shade),(30,rim),(26,shade),(21,rim),(18,shade),(10,rim),(6,mark)):
                    d(31,31,r,col,True)
                ray(tile,31,31,21,12,shade)
            if j==7:
                for y in range(7,61,9):
                    b(5,y,54,5,INK,1);b(5,y,54,2,rim)
            spread.paste(tile,j*64,idx*64)
    spread.png(ART/"textures/block/entrance/joinery.png")


def workshop(kind,skin):
    m=Form("standard",kind)
    m.h=32
    heavy=kind=="shutter"
    if heavy: m.w=32
    frame=2.1 if heavy else 1.28
    a,b,c,d,e,f,g,h=("@"+str(8*(skin-1)+i) for i in range(8))
    box=m.box
    for j in range(2 if heavy else 1):
        m.part("left" if j==0 else "right")
        x=frame+.09 if j==0 else 16.03
        X=15.97 if heavy and j==0 else m.w-frame-.09
        u=(x+X)/2
        handle=x+1.94 if j else X-1.94
        box(x,.49,6.12,X,30.04,9.94,a,south=e)
        for U in (x+.18,X-.99):
            box(U,.65,5.63,U+.81,29.88,10.26,c,north=b)
        if skin==1:
            for y in (2,12.81,26.67):
                box(x-.06,y,5.24,X+.06,y+1.79,10.73,c,north=c,south=c)
                for U in (x+.56,X-1.65):m.fasten(U,y+.34,4.91,1.04)
            box(x+1.32,15.92,5.89,X-1.32,26.22,6.38,c,north=e)
            box(x+2,3.98,5.79,X-2,11.98,6.34,b,north=a)
            box(handle-1.03,9.71,5.11,handle+1.03,16,6.13,c)
        elif skin==2:
            for y in (2.24,10.89,20.18):
                m.chamfer(x+.81,y,5.18,X-.81,y+8.08,6.51,c,.89,e if y>20 else a)
                for U in (x+1.32,X-2.33):m.fasten(U,y+1.04,4.89,1.01)
            box(x+1.96,16.76,4.94,X-1.96,17.92,5.86,d)
            m.disc(u,13.43,3.26,4.34,5.34,g,b,9)
        elif skin==3:
            box(x+1.15,1.37,5.61,X-1.15,28.96,6.34,c,north=e)
            for Y in (2.15,7.63,23.32,28.13):
                box(x+.32,Y,5.01,X-.32,Y+.44,6.09,b)
            for off in (-3.81,-2.62,2.24,3.45):
                box(u+off,3.1,5.21,u+off+.31,26.94,5.79,b)
            box(u-1.48,2.47,5.19,u+1.48,11.07,5.91,c)
            box(u-.33,2.78,4.87,u+.33,10.58,5.3,b)
            m.disc(u,18.3,4.64,4.61,5.63,f,b,13)
            for dx in (-.87,.36):box(u+dx,11.36,5.12,u+dx+.51,23.69,5.65,b)
        elif skin==4:
            for Y in (2.11,9.32,25.86):
                box(x+.16,Y,5.41,X-.16,Y+1.61,10.39,b)
            m.disc(u,20.33,4.76,4.53,6.48,f,b,13)
            box(x+1.87,4.26,5.81,X-1.87,8.94,6.37,c,north=e)
            m.disc(u,11.53,2.64,4.21,6.11,g,b,9)
        else:
            for Y in (1.38,16.62):
                m.chamfer(x+.35,Y,5.45,X-.35,Y+12.54,6.46,a,1.02,e if Y>10 else a)
            box(x+.25,8.14,5.09,X-.25,9.59,6.26,d)
            box(x+1.17,21.08,5.13,X-1.17,25.69,5.77,c,north=h)
            box(x+1.46,2.46,5.21,X-1.46,5.31,5.66,c,north=h)
            box(x+1.14,13.54,5.44,X-1.14,16.2,6.32,c)
        # Locking dog and curved pull, with matching rear grip.
        for z,Z in ((4.02,6.24),(9.63,11.82)):
            for y in (11.64,15.73):
                box(handle-.63,y,z,handle+.63,y+1.12,Z,b)
        box(handle-.45,11.91,3.39,handle+.45,16.47,4.46,c)
        box(handle-.45,11.91,11.48,handle+.45,16.47,12.42,c)
    prefix=HOME/f"trim{skin}_{kind}_"
    tex=dict(skin=ROOT+"power/standard",particle=ROOT+"power/chip_standard",
             print=ROOT+"entrance/joinery")
    for key in ("left","right"):
        if key in m.parts:write(prefix.with_name(prefix.name+key+".json"),dict(ambientocclusion=False,textures=tex,elements=m.parts[key]))
    pieces=move(m.parts["left"]+m.parts.get("right",[]),-16 if heavy else 0)
    write(prefix.with_name(prefix.name+"closed.json"),dict(textures=tex,ambientocclusion=False,elements=pieces))


def slide():
    m=Form("standard","secret")
    m.h=32
    b=m.box
    # Short fixed guide exposed only while open. Sufficient headroom for a walking player.
    b(.07,.01,1.16,1.36,31.43,14.84,"pad",north="tread",south="tread")
    b(14.86,0,2.04,15.96,31.21,13.96,"steel")
    b(.01,30.67,.61,15.99,31.99,15.39,"steel",north="hazard",south="hazard")
    for z in (.38,13.96):
        b(.03,11.94,z,3.09,18.74,z+1.66,"rubber",north="latch",south="latch")
        b(.66,12.95,z-.28,2.47,17.77,z+1.89,"copper",north="rib",south="rib")
    for z in (.41,13.93):
        b(12.92,11.93,z,15.95,18.75,z+1.66,"rubber",north="latch",south="latch")
        b(13.54,12.94,z-.28,15.31,17.78,z+1.89,"copper",north="rib",south="rib")
    m.part("carriage")
    b(13.71,.11,2.15,15.94,31.88,2.74,"steel",north="tread",south="tread")
    for y in (1.46,27.56):
        b(.01,y,1.79,15.95,y+2.42,2.66,"rubber",north="hazard")
        for x in (1.92,11.38):m.disc(x,y+1.21,1.46,1.57,2.81,"pin","pale",7)
    for y in (11.53,17.56):
        b(13.04,y,1.31,15.47,y+1.62,2.47,"edge")
    b(13.73,11.99,.74,14.81,18.64,1.61,"copper")
    # Each pull must emerge next to the passage, including on the rear.
    from copy import deepcopy
    m.parts["reverse"]=deepcopy(m.parts["carriage"])
    for q in m.parts["reverse"]:
        q["from"][0],q["to"][0]=round(16-q["to"][0],4),round(16-q["from"][0],4)
        faces=q["faces"]
        faces["west"],faces["east"]=faces["east"],faces["west"]
    m.part("exposed")
    for i in range(6):
        x=6.3+.68*i
        b(x,11.16+i*.87,.01,x+.86,12.43+i*.87,.15,"pad")
    b(7,11.37,.04,10.6,14.83,.23,"copper",north="coil")
    # Only the damaged state protrudes from the wall.
    for q in m.parts["exposed"]:
        q["from"][2]-=.25; q["to"][2]-=.25
    tex=dict(skin=ROOT+"power/standard",particle=ROOT+"power/chip_standard")
    for key,parts in m.parts.items():
        write(HOME/("rail_"+key+".json"),dict(textures=tex,ambientocclusion=False,elements=parts))


def pull_cord():
    """Retracting inner release. Mount at the top of the jamb, entirely on the
    room side. Existing frame and sill collision never change with a cosmetic."""
    m=Form("standard","lock")
    b=m.part("spool").box
    b(6.11,13.8,10.45,9.89,15.92,15.16,"steel",south="tread")
    b(6.54,13.38,12.76,9.46,14.4,14.93,"pad")
    b(6.72,14.29,15.16,9.28,15.46,15.45,"copper",south="hazard")
    for x in (6.19,9.18):
        b(x,14.03,15.07,x+.63,15.57,15.52,"pale",south="pin")
    # Two distinct runs to the yoke. The renderer takes up the slack in the box.
    b=m.part("chains").box
    for x in (7.07,8.35):
        b(x,0,13.46,x+.58,16,14.14,"copper",south="rib")
        for y in (.2,3.8,7.4,11,14.6):
            b(x-.13,y,13.29,x+.71,y+1.12,14.24,"steel",south="pin")
    b=m.part("loop").box
    # Yellow rubber grip with pale metal ends and a conspicuous open centre.
    b(6.35,3.21,12.97,9.65,4.36,14.84,"steel",south="hazard")
    b(7.23,4.15,13.18,8.77,4.71,14.54,"copper")
    for x in (5.9,9.36):
        b(x,.38,13.27,x+.74,3.67,14.65,"edge")
        b(x-.18,.02,12.91,x+.91,1.52,14.96,"pad",south="pin")
        b(x-.1,2.88,13.03,x+.81,3.83,14.97,"copper",south="pin")
    b(6.79,.16,13.04,9.21,1.39,14.85,"knob")
    b(6.97,.29,14.83,9.03,1.19,14.94,"yellow",bright=8)
    tex=dict(skin=ROOT+"power/standard",particle=ROOT+"power/chip_standard")
    for key,parts in m.parts.items():
        if parts: write(HOME/("return_"+key+".json"),dict(textures=tex,ambientocclusion=False,elements=parts))


def make():
    art()
    slide()
    pull_cord()
    for k in ("hatch","lock","shutter"):
        for i in range(1,6):workshop(k,i)
