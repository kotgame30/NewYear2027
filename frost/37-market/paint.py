"""Rebuild the original winter market art. Requires Python 3 and Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random
import json
from math import sqrt, sin, cos, pi

out = Path(__file__).resolve().parent / "resources/assets/frostmarket"
rng = Random(19741231)
def rgb(s):
    if not isinstance(s, str): return s
    return tuple(bytes.fromhex(s.lstrip("#"))) + (255,)
def shade(s,v):
    c=rgb(s)
    return tuple(max(0,min(255,round(k+v))) for k in c[:3])+(c[3],)
def blend(a,b,t):
    return tuple(round(i*(1-t)+j*t) for i,j in zip(rgb(a),rgb(b)))
def sheet(x,y=0,c=(0,0,0,0)):
    global im,d
    im=Image.new("RGBA",(x,y or x),rgb(c))
    d=ImageDraw.Draw(im)
def rect(x,y,r,b,c):
    if x<=r and y<=b:d.rectangle((x,y,r,b),rgb(c))
def line(points,c,w=1):d.line(points,rgb(c),width=w)
def oval(x,y,r,b,c):d.ellipse((x,y,r,b),rgb(c))
def poly(points,c):d.polygon(points,rgb(c))
def px(x,y,c):d.point((x,y),rgb(c))
def cuts(x,y,w,h,t,c):
    poly([(x+t,y),(x+w-t-1,y),(x+w-1,y+t),(x+w-1,y+h-t-1),(x+w-t-1,y+h-1),(x+t,y+h-1),(x,y+h-t-1),(x,y+t)],c)
def save(s):
    dest=out/"textures"/(s+".png")
    dest.parent.mkdir(parents=True,exist_ok=True)
    im.save(dest,optimize=True)
    return im.copy()
def data(s,v):
    dest=out/(s+".json")
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text(json.dumps(v,ensure_ascii=False,indent=2)+"\n", encoding="utf-8")

def coin(x,y):
    oval(x-5,y-5,x+5,y+5,"392031")
    oval(x-4,y-4,x+4,y+4,"aa5627")
    oval(x-4,y-4,x+4,y+3,"ffd055")
    oval(x-3,y-3,x+3,y+3,"bb651e")
    oval(x-2,y-2,x+2,y+2,"e89b2c")
    line([(x-3,y-3),(x+1,y-4)],"fffabc")
    line([(x-4,y-2),(x-4,y+1)],"ffed81")
    line([(x,y-2),(x,y+2)],"fff695")
    line([(x-2,y),(x+2,y)],"fff695")
    px(x,y,"fffde1")
def stitch(x,y,c="f1cf80"):
    rect(x,y,x+1,y+1,"7d381c")
    line([(x,y),(x+1,y)],c)
def star(x,y,r,a,b):
    for i in range(-r,r+1):
        for j in range(-r,r+1):
            if (abs(i)+0.4)*(abs(j)+.4)<=(r+.4)*.4:
                px(x+i,y+j,a if abs(i)+abs(j)>=r*.6 else b)
def snow(x,y,r,a,b):
    for n in range(6):
        t=n*pi/3+pi/2
        ex,ey=round(r*cos(t)),round(r*sin(t))
        line([(x,y),(x+ex,y+ey)],a)
        bx=x+round(ex*.56);by=y+round(ey*.56)
        for side in (-1,1):
            line([(bx,by),(bx+round(r*.33*cos(t+side*1.1)),by+round(r*.33*sin(t+side*1.1)))],a)
    rect(x-1,y-1,x+1,y+1,b)
    px(x,y,"ffffff")
def wallet():
    sheet(32)
    # Brass clasp and a short strap peeking out from behind the folded hide.
    cuts(19,3,11,14,3,"261b28");cuts(20,4,9,12,2,"c97430")
    cuts(21,5,7,10,1,"57302d");cuts(22,6,5,8,1,(0,0,0,0))
    rect(22,4,26,4,"ffe399")
    cuts(2,7,25,20,3,"251d2a");cuts(3,8,23,17,2,"af5e31")
    cuts(4,9,21,15,2,"44232b")
    coin(9,8);coin(17,7);coin(22,10)
    cuts(1,11,28,19,3,"241d2a");cuts(2,12,26,17,2,"693027")
    cuts(3,13,24,14,1,"98442b")
    for x in range(4,26):
        for y in range(13,27):
            px(x,y,shade("94382c",rng.randrange(-5,6)+7*sin(x*0.52)-max(y-19,0)*5))
    line([(2,15),(2,25),(5,28),(24,28)],"482635")
    line([(4,26),(24,26),(26,24),(26,15)],"c46b35")
    line([(4,25),(23,25),(25,23)],"61272a")
    for x in range(5,24,3):stitch(x,24)
    poly([(2,13),(27,13),(27,18),(22,21),(9,21),(2,18)],"482533")
    poly([(2,12),(27,12),(27,17),(22,20),(9,20),(2,17)],"c36b37")
    poly([(2,12),(27,12),(27,15),(22,18),(8,18),(2,16)],"eb9650")
    poly([(3,13),(26,13),(26,15),(21,18),(8,18),(3,16)],"ab4e2d")
    line([(3,12),(24,12)],"ffcb78")
    for x in (4,7,20,23):stitch(x,15 if x in (4,23) else 16)
    cuts(11,11,9,12,2,"522836");cuts(12,12,7,10,1,"bd753a")
    line([(13,12),(17,12)],"ffe18a")
    oval(10,13,20,23,"2c2029");oval(11,14,19,22,"be7926");oval(11,14,19,21,"ffdd73")
    oval(12,15,18,21,"154350");oval(13,16,17,19,"207182")
    star(15,18,2,"63cdbd","d7ffec")
    rect(27,18,29,25,"392129");rect(28,20,30,26,"125460")
    line([(29,20),(30,24)],"449b9d")
    rect(28,18,29,19,"fbc85f")
    px(30,26,"4ddacf");px(6,14,"df8041")
    return save("item/wallet")

def letter():
    sheet(32)
    poly([(2,12),(15,2),(18,2),(29,12),(29,26),(2,26)],"3c2326")
    poly([(3,13),(16,3),(28,13),(28,25),(3,25)],"d3843b")
    cuts(6,5,20,19,2,"794836");cuts(7,6,18,17,1,"fff1c8")
    for y in (8,10,12,14):rect(10,y,22-(y%4),y,"a67d5f")
    poly([(3,13),(16,19),(28,13),(28,25),(3,25)],"d4a25a")
    poly([(3,25),(16,17),(28,25)],"ffde91")
    line([(3,24),(16,16),(28,24)],"a15f32")
    line([(3,13),(16,19),(28,13)],"fff7d1")
    wax(16,18)
    return save("gui/letter")
def wax(x,y):
    oval(x-4,y-4,x+4,y+4,"71222b");oval(x-3,y-3,x+3,y+3,"bc3430")
    rect(x-2,y-3,x+1,y-3,"f36643")
    star(x,y,2,"eda457","ffe7ab")
def trade():
    sheet(32)
    for i in (0,1):
        for offset,c in ((1,"2a1923"),(0,"ffd879" if i==0 else "7ce7cc")):
            points=[(4,10),(7,7),(20,7),(20,3),(28,10),(20,17),(20,13),(7,13)]
            if i: points=[(31-x,31-y) for x,y in points]
            poly([(x,y+offset) for x,y in points],c)
    coin(15,15);star(29,3,2,"ffe29f","ffffff");star(2,28,2,"aaffdd","ffffff")
    return save("gui/trade")

def payments():
    sheet(16)
    coin(7,8)
    star(13,2,2,"ca8027","fff2aa")
    save("gui/coin")
    sheet(16)
    coin(5,6)
    poly([(4,9),(10,9),(10,5),(15,10),(10,15),(10,12),(4,12)],"133d42")
    poly([(5,10),(11,10),(11,8),(13,10),(11,12),(11,11),(5,11)],"5dd491")
    rect(5,10,10,10,"b3f8bd");px(13,10,"f4ffe4")
    save("gui/advance")
    sheet(16)
    # A burgundy bag held shut by a brass clasp.
    poly([(5,5),(3,1),(6,2),(8,0),(10,2),(13,1),(10,5),
          (14,10),(14,13),(12,15),(3,15),(1,13),(1,10)],"442233")
    poly([(6,5),(5,3),(7,3),(8,2),(9,3),(11,3),(9,5),
          (13,10),(13,13),(11,14),(4,14),(2,13),(2,10)],"942038")
    poly([(2,10),(5,6),(8,6),(6,13),(3,13)],"d9533f")
    line([(9,7),(11,10),(11,12)],"6e2339")
    rect(4,4,11,6,"67362a");rect(4,4,11,5,"eba84c")
    rect(5,4,8,4,"fff5a2")
    star(7,10,2,"fec965","fff9ba")
    save("gui/pledge")
    sheet(16)
    # The reserve is locked at the board.
    cuts(3,0,10,11,3,"162739");cuts(4,1,8,9,2,"80bcc0")
    cuts(6,3,4,7,1,"20394e");rect(7,4,8,6,(0,0,0,0))
    line([(4,6),(4,3),(6,1),(9,1)],"e2f5ee")
    cuts(1,6,14,10,2,"102033");cuts(2,7,12,8,1,"296178")
    rect(3,8,12,12,"408299");rect(3,7,11,7,"95ccd5")
    oval(5,7,10,12,"38343e");oval(6,8,9,11,"ffce68")
    rect(7,10,8,13,"f2b84a");px(7,9,"fffee1")
    save("gui/reserve")

def grain(x,y,w,h,base,vertical=False):
    a,b=(w,h) if vertical else (h,w)
    for i in range(a):
        u=rng.randrange(-12,10)
        for j in range(b):
            px(x+(i if vertical else j),y+(j if vertical else i),shade(base,u+rng.randrange(-7,8)+sin(j/3.3)*3))
    for _ in range(max(1,w*h//25)):
        i=rng.randrange(a);j=rng.randrange(b)
        for k in range(j,min(b,j+rng.randrange(2,12))):
            px(x+(i if vertical else k),y+(k if vertical else i),shade(base,19 if i%2 else -22))
def nail(x,y):
    rect(x-1,y-1,x+1,y+1,"3c2729");rect(x-1,y-1,x,y,"cc9354");px(x-1,y-1,"ffdc90")
def pine(x,y,f):
    for i in range(24):
        oy=y+round(2*sin(i*.2))
        px(x+f*i,oy,"332127")
        c=rng.choice(("123c3b","174e46","1a6558","173a36","276557"))
        h=rng.randrange(2,6)
        for k in range(h):
            px(x+f*(i+k),oy+k-2,c)
            px(x+f*(i+k),oy-k+2,c)
        if i%3==0: px(x+f*(i+1),oy-1,"80a981")
    for dx,dy in ((7,2),(4,1),(13,-1)):
        rect(x+f*dx,y+dy,x+f*dx+2,y+dy+2,"9c2530")
        px(x+f*dx,y+dy,"ff7852")

def board():
    sheet(128)
    for n in range(6):
        y=n*12
        grain(0,y,64,12,["91502c","743819","7a4125","883f20","7b4524","7c3d21"][n])
        rect(0,y,63,y,"44272a");rect(0,y+1,63,y+1,"c98243");rect(0,y+11,63,y+11,"48222a")
        nail(3,y+5);nail(60,y+5)
    grain(64,0,16,96,"804527",True)
    rect(64,0,64,95,"43202a");rect(65,0,65,95,"b06e36")
    rect(78,0,79,95,"51232a")
    grain(0,72,64,16,"944524")
    rect(0,72,63,73,"d99c57");rect(0,86,63,87,"4d2a27")
    for y in range(16):
        for x in range(16):px(80+x,y,shade("ae6330",sin(x/1.6)*16+sin(y/1.4)*12+rng.randrange(-10,10)))
    rect(80,0,95,0,"ffe78d");rect(80,14,95,15,"5a2a27")
    nail(87,8)
    for x in range(96,128):
        for y in range(16):px(x,y,shade(blend("f9fcff","96bcd3",y/17),rng.randrange(-5,5)))
    for _ in range(14):
        x=rng.randrange(96,126);y=rng.randrange(8)
        rect(x,y,x+2,y+2,"ffffff")
    # Two frost-cut timbers, central snowflake, notices and short strings of holly.
    pine(1,8,1);pine(62,8,-1)
    snow(31,8,7,"ffcf6d","fff1c8")
    for n in range(13):
        px(rng.randrange(64),rng.randrange(11,70),"ffd67d")
    # One side of a tiny lantern with glowing panes.
    rect(81,18,95,37,"192730")
    rect(83,20,93,35,"db7430")
    rect(84,21,92,34,"ffbd43")
    rect(85,22,91,33,"ffdb6c")
    rect(86,24,90,31,"ffffcf")
    for i in range(2):
        line([(82+i*12,20),(88,24),(94-i*12,20)],"73372a")
    rect(81,36,95,36,"ad6a32")
    rect(81,38,95,53,"293b45");rect(82,39,95,40,"59636c");rect(82,47,95,49,"16212f")
    uv={}
    for i,(w,h,co) in enumerate([(21,24,"f9e3ac"),(22,18,"f3c174"),(18,20,"efdfbb"),(22,17,"ffc982"),(22,23,"e2cd95"),(16,16,"f4e3bf")]):
        x=i*21+1;y=92
        uv[i]=(x,y,x+w,y+h)
        rect(x,y,x+w-1,y+h-1,"86512f")
        for a in range(w-2):
            for b in range(h-2):px(x+1+a,y+1+b,shade(co,rng.randrange(-5,6)))
        rect(x+1,y+1,x+w-2,y+1,"ffecb3")
        rect(x+2,y+3,x+w-3,y+4,"834531" if i%2 else "39505a")
        for b in range(y+7,y+h-4,3):
            rect(x+3,b,x+rng.randrange(8,w-2),b,"997042")
        nail(x+w//2,y+1)
        if i in (0,2,4):wax(x+w-6,y+h-6)
        if i==3:snow(x+9,y+10,4,"157071","194b57")
    atlas=save("block/board")
    tim=(64,0,80,94); brass=(80,0,96,16); wood=(0,72,64,88); ice=(96,0,128,16); iron=(81,38,96,54); body=(0,0,64,72)
    elements=[]
    def box(a,b,base=tim,front=None,ends=None,top=None,shade=True,back=None):
        def face(uv):return {"uv":[v/8 for v in uv],"texture":"#plaza"}
        faces={side:face(base) for side in ("west","east","south","north","up","down")}
        if front:faces["north"]=face(front);faces["south"]=face(back or front)
        if ends:faces["west"]=face(ends);faces["east"]=face(ends)
        if top:faces["up"]=face(top)
        elements.append({"from":a,"to":b,"faces":faces,"shade":shade})
    for x in (1,12):
        box([x,0,6.5],[x+3,26,9.5],tim)
        box([x-.25,0,6],[x+3.25,2,10],iron)
        box([x-.25,1.8,5.75],[x+3.25,2.7,10.25],brass)
        box([x-.25,5.6,5.75],[x+3.25,6.4,10.25],brass)
    box([0,7,6],[16,25,10],tim,body,tim,wood)
    for y in (6.4,24.5):
        box([-.6,y,5.4],[16.6,y+1.35,10.6],wood,wood,brass)
    for x in (0,15):
        box([x,7,5.6],[x+1,25,6.1],tim)
        box([x,7,9.9],[x+1,25,10.4],tim)
    # Thick notices on both faces. Keep the two large ones one layer closer.
    for i,(x,y) in enumerate(((1.55,14.9),(5.8,16),(10.05,15.2),(1.6,9.2),(5.8,8.5),(10.3,9.8))):
        a,b,c,e=uv[i]
        w=(c-a)*.224;h=(e-b)*.242
        dz=.125+(i%3)*.125
        box([x,y,5.875-dz],[x+w,y+h,6.025],(1,93,4,96),uv[i])
        box([16-x-w,y,9.975],[16-x,y+h,10.125+dz],(1,93,4,96),uv[i])
    box([-.95,25.85,4.55],[16.95,27,11.45],iron,wood,brass)
    box([-1,27,4.25],[17,28.25,11.75],ice)
    box([-.15,28.25,5.25],[16.15,29,10.75],ice)
    for n,x in enumerate((-.8,1.2,3.8,11.7,15.1)):
        box([x,26.8-(n%3)*.5,4.18],[x+1,27.5,4.8],ice)
    for x in (.25,15.75):
        box([x-.25,24.75,3.1],[x+.25,26.45,5.65],iron)
        box([x-.75,24.1,2.6],[x+.75,24.8,4.1],brass)
        box([x-1,21.6,2.4],[x+1,24.1,4.4],(81,18,96,38),shade=False)
        box([x-1.125,21.2,2.25],[x+1.125,21.6,4.5],iron)
    name="frostmarket:block/board"
    data("models/block/board",{"parent":"minecraft:block/block","textures":{"plaza":name,"particle":name},"elements":elements})
    variants={"facing="+face+",half=lower":{"model":name,"y":i*90}
              for i,face in enumerate(("north","east","south","west"))}
    variants["half=upper"]={"model":"frostmarket:block/board_top"}
    data("models/block/board_top",{"textures":{"particle":name},"elements":[]})
    data("blockstates/board",{"variants":variants})
    sheet(32)
    rect(5,12,8,30,"352127");rect(23,12,26,30,"352127")
    for x in [6,24]:
        rect(x,16,x+1,29,"9b5231");rect(x-1,26,x+2,27,"d59b48")
    rect(2,4,29,23,"321b24");rect(3,5,28,21,"824329")
    rect(1,21,30,22,"552d27");rect(1,21,30,21,"ba7236")
    rect(1,3,30,5,"562b25");rect(1,2,30,3,"a1c8e3");rect(3,1,28,2,"eafaff")
    pine(3,6,1)
    for x,y in [(4,9),(12,11),(20,9)]:
        rect(x,y,x+6,y+8,"f1c987");rect(x+1,y+1,x+6,y+7,"ffe4ad")
        for z in [y+2,y+4]:rect(x+1,z,x+4,z,"af7345")
        rect(x+2,y-1,x+3,y,"ec543e")
        rect(x+4,y+6,x+5,y+7,"a82d32")
    snow(15,6,3,"ffda6f","fff6b8")
    return save("item/board"),atlas

def lodge():
    sheet(400,246)
    cuts(0,0,400,246,7,"131622")
    cuts(1,1,398,244,6,"532d21")
    for x in (2,391):
        grain(x,7,7,231,"77432b",True)
    grain(8,1,384,7,"884526");grain(8,238,384,7,"673927")
    cuts(6,5,388,236,4,"2b2023")
    cuts(7,6,386,234,3,"c0823e")
    cuts(8,7,384,232,3,"ffe09a")
    cuts(9,8,382,230,2,"173343")
    for y in range(39,220):
        for x in range(9,391):
            k=min(x-9,390-x,y-39,219-y)
            shadow=max(0,10-k)**2*.36
            noise=sin(x/33+y/31)*1.6+sin(x/19+y/17)*1.4+rng.choice((-2,-1,-1,0,0,0,1,1,2))
            px(x,y,shade("f1e1bd",noise-shadow))
    for _ in range(730):
        x,y=rng.randint(10,389),rng.randint(40,218)
        px(x,y,shade(im.getpixel((x,y)),rng.choice((-12,-8,6,10))))
    for n in range(3):
        x=36+n*162
        for y in range(40,218):
            xx=x+round(2*sin(y/31))
            px(xx,y,shade(im.getpixel((xx,y)),-4))
            px(xx+1,y,shade(im.getpixel((xx+1,y)),5))
    for y in range(9,38):
        rect(9,y,390,y,blend("11293d","264654",(y-9)/29))
        for x in range(232,391):
            px(x,y,blend(im.getpixel((x,y)),"3e717a",((x-232)/159)*.7))
    for i in range(36):px(rng.randrange(274,388),rng.randrange(10,34),"81afad")
    oval(329,11,342,24,"fbdda1");oval(326,9,339,22,"2c5665")
    for x,y in [(314,13),(348,17),(300,23)]:star(x,y,2,"6aa8a6","fff19b")
    for x,y in [(272,22),(290,18),(310,22),(332,23),(357,15),(376,17)]:
        poly([(x-26,37),(x,y),(min(390,x+24),37)],"3c6978")
        poly([(x-20,37),(x,y),(min(390,x+9),37)],"325562")
        poly([(x-6,y+5),(x,y),(x+8,y+5),(x+3,y+4),(x,y+5),(x-2,y+3)],"81a5ae")
    for x in range(277,388,3):
        t=rng.randrange(3,10)
        poly([(x-3,37),(x,37-t),(x+3,37)],"1b414c")
    for x,y in [(343,27),(351,25),(359,28),(330,29),(319,31)]:
        rect(x,y,x+7,37,"47292b")
        rect(x+1,y+2,x+6,37,"794337")
        poly([(x-2,y),(x+3,y-4),(x+9,y)],"21394a")
        line([(x-2,y),(x+3,y-4),(x+9,y)],"badeeb",2)
        for t in (1,5):rect(x+t,y+2,x+t+1,y+4,"ffd66a")
    for x,h in [(338,9),(369,14),(367,10),(313,11)]:
        for i in range(3):
            y=37-h+i*h//3
            poly([(x-2-i,y+h//3+1),(x,y),(x+2+i,y+h//3+1)],"12313b")
        for i in range(4):px(x-rng.randrange(2),37-rng.randrange(h),"7fabb4")
    # Dim the central area, retaining readable white text over it.
    for y in range(9,38):
        for x in range(240,370):
            k=max(0,min(1,(366-x)/110+.1,(x-240)/42))
            px(x,y,blend(im.getpixel((x,y)),"193245",k*.92))
    rect(9,37,390,37,"95613a");rect(9,38,390,38,"e3b868")
    rect(9,219,390,219,"916038");rect(9,220,390,220,"f5c673")
    for y in range(221,238):rect(9,y,390,y,blend("203c47","122c39",(y-220)/18))
    snow(21,229,6,"d7ad64","fbe9c5")
    # Brass corner guards, oiled studs, and a subtle engraved edge.
    for x,dx in ((0,1),(399,-1)):
        for y,dy in ((0,1),(245,-1)):
            for u in range(25):
                for v in range(25):
                    if u+v<=7 or min(u,v)>9:continue
                    if min(u,v)>5 and max(u,v)>10:continue
                    if min(u,v)<1 and max(u,v)>17:continue
                    if max(u,v)+min(u,v)>25:continue
                    tint=["985130","f5c56b","bc8648","d99f55","a86431","79432b","c99054","dda151","f8ce7e","895331"][min(u,v)]
                    px(x+dx*u,y+dy*v,tint)
            for u,v in ((7,7),(3,16),(16,3)):
                xx,yy=x+dx*u,y+dy*v
                oval(xx-2,yy-2,xx+2,yy+2,"7a432a")
                rect(xx-1,yy-1,xx+1,yy+1,"cc8e44")
                rect(xx-1,yy-1,xx,yy,"ffe293")
    return save("gui/lodge")
wallet();board();letter();trade();lodge();payments()
for name in ("board","wallet"):
    data("models/item/"+name,{"parent":"minecraft:item/generated","textures":{"layer0":"frostmarket:item/"+name}})
for loc,labels in {
    "ru_ru":["Доска объявлений","Кошелёк удачи","ПКМ · спрос, поручения и личная почта","ПКМ · положить или снять монеты"],
    "en_us":["Noticeboard","Lucky purse","Use to browse requests, orders and private replies","Use to deposit or withdraw coins"]
}.items():
    data("lang/"+loc,dict(zip(("block.frostmarket.board","item.frostmarket.wallet","tooltip.frostmarket.board","tooltip.frostmarket.wallet"),labels)))
