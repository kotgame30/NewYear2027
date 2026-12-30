"""Workshop enamels. Old lamps, port colours and atlas coordinates are stable.
Only the sheet stock, castings and detail textures are specialised per shop.
"""
from pixels import Sprite, grain, shift, mix
import power_paint
from make_power import ART

DEST=ART/"textures/block/power"
STOCK={
    # skin, structural steel, pale ceramics, gasket, lamp, trim, polished edge
    "despicable": (0xadc4c9,0x596f7d,0xdae7e5,0x263344,0xbaff57,0x6a8d9c,0xc0d3d7),
    "phineas": (0x826b95,0x51566d,0xf3ddbb,0x352f48,0x48ffe2,0x479f9c,0xb4bfcd),
}

# Custom UV islands share the legacy 8 x 8 grid. Keep the second sheet separate
# so a configurable workshop decal or the old local portrait is never replaced.
CUSTOM={}
def cells(sheet, names):
    names=names.split() if isinstance(names,str) else names
    assert len(names)<=64
    for i,name in enumerate(names):
        assert name not in power_paint.TILES and CUSTOM.get(name,(sheet,i))==(sheet,i),name
        CUSTOM[name]=(sheet,i)


def textures():
    return {key:"frostbases:block/power/iron_"+key for key in ("cast","notes","chassis")}


def aliases(parts):
    used={face["texture"][1:] for p in parts for face in p["faces"].values()}
    return {k:v for k,v in textures().items() if k in used}


def brand(p,x,y,r,base=0xc6d8d9,ink=0x141f28):
    """The cutout on the supplied fuselage. A black disk, diamond and return stroke."""
    for j in range(-r,r+1):
        for i in range(-r,r+1):
            if i*i+j*j>r*r:continue
            u,v=i/r,j/r
            cut=abs(u)+abs(v)<.74
            if u>=-.07 and -.07<=v<=.15:cut=False
            if u>.08 and -.44<=v<-.07:cut=(u-v<.52)
            p.dot(x+i,y+j,base if cut else ink)


def rolled(stock,crown=1,brushed=True):
    """Segmented reflectance band with bluish seams, scuffed flanges and four rivets."""
    p=Sprite(32,32,stock)
    for y in range(32):
        glint=(-19,-6,9,13,16,16,8,7,6,6,1,1,-1,-5,-9,-18)[y//2]
        for x in range(32):
            d=min(x,y,31-x,31-y)
            burr=-34 if d==0 and (x==31 or y==31) else 18 if d==0 else -3 if d==1 else 0
            fleck=grain(x,y)*.43+grain(x//5,y)*.54 if brushed else grain(x,y)*.32
            p.dot(x,y,shift(stock,crown*glint+fleck+burr))
    if brushed:
        for x,y in ((3,3),(28,3),(3,28),(28,28)):
            p.dot(x,y+1,shift(stock,-57))
            p.dot(x,y,shift(stock,41))
        for x,y,n in ((5,18,3),(19,25,4),(24,13,2),(11,6,2)):
            p.rect(x,y,n,1,shift(stock,-15))
            p.dot(x,y+1,shift(stock,15))
    return p


def metal(series):
    crew=series=="despicable"
    skin,steel,pale,black,light,trim,edge=STOCK[series]
    original=power_paint.FINISHES[series]
    try:
        power_paint.FINISHES[series]=STOCK[series]
        sheet=power_paint.atlas(series)
    finally:
        power_paint.FINISHES[series]=original
    def tile(key,p):
        i=power_paint.TILES.index(key)
        sheet.paste(p,i%8*32,i//8*32)
    for key,c,r in (("shell",skin,1),("steel",steel,.55),("edge",edge,1.36),("pale",pale,.7),
                    ("accent",trim,.5),("blue",0x415c70 if crew else 0x525676,.68),
                    ("lilac",0x7d99b3 if crew else 0xac93b9,.65),
                    ("copper",0xab6641 if crew else 0xba6b48,1.33)):
        tile(key,rolled(c,r,key not in ("pale","edge","copper")))
    if crew:
        # Fixed inspector dials are induction plates in this shop. Keep the
        # production gauges and actual energy bars on their own atlas cells.
        p=rolled(steel)
        p.disk(16,16,15,edge,True)
        p.disk(16,16,13,black)
        p.disk(16,16,11,steel,True)
        for x in range(10,25,4):p.rect(x,10,2,13,black)
        for x,y in ((6,16),(26,16),(16,6),(16,26)):p.screw(x,y,edge)
        tile("goggle",p)
        # Legacy workwear fittings become clamped metal panels. Blue cloth is only on crew.
        for key in ("stitch","clip","tag","side"):
            p=rolled(skin if key!="stitch" else steel,1)
            if key=="clip":
                p.rect(5,3,22,25,black,2)
                p.plate(7,5,18,18,edge,2)
                p.rect(12,9,8,10,black,1)
                p.plate(14,14,4,11,0xfeb927)
            elif key=="stitch":
                for y in (4,26):
                    p.rect(3,y,26,2,shift(steel,-31))
                    for x in (4,15,26):p.rect(x,y,2,1,edge)
            elif key=="tag":
                p.plate(8,5,16,22,steel,2)
                p.rect(10,8,12,4,black,1)
                p.plate(11,10,10,4,edge)
                p.stripes(10,17,12,5,0xffb521)
            else:
                p.rect(3,14,26,1,shift(skin,-30))
                p.rect(3,15,26,1,shift(skin,18))
                p.plate(11,11,10,8,steel,1)
                p.plate(13,13,6,4,edge)
            tile(key,p)
    else:
        p=rolled(0xd7d3c8,.6)
        for x in (5,13,21):
            p.rect(x,4,6,24,0x54475a,1)
            p.plate(x+1,6,4,20,0xb27755,1)
        tile("side",p)
    sheet.png(DEST/(series+".png"))
    sheet.png(DEST/("night_"+series+".png"))
    chip=Sprite(16,16,skin)
    chip.plate(0,0,16,16,skin)
    chip.png(DEST/("chip_"+series+".png"))


def finish():
    for s in STOCK:metal(s)
