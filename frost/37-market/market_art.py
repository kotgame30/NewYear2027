"""Generate the trading desks and emblems for the market. Run alongside paint.py."""
from math import sin, cos, pi
import paint as p
from paint import (sheet, px, rect, poly, line, oval, rgb, shade, blend, cuts,
                   star, snow, grain, pine, nail, rng, coin, save)

INK = "271d27"
BRASS = "e8ac55"
GILT = "ffe49b"


def strip(x,y,w,h,top,bottom):
    for j in range(h):
        rect(x,y+j,x+w-1,y+j,blend(top,bottom,j/max(1,h-1)))


def material(x,y,w,h,color,rough=3,hide=False):
    for j in range(h):
        for i in range(w):
            a=min(i,j,w-1-i,h-1-j)
            shadow=max(0,6-a)**2*.43
            k=sin(i/17+j/21)+sin(i/24-j/14)*2+rng.randint(-rough,rough)-shadow
            if hide:
                k+=cos((j+i*.36)/2.8)*1.5+max(0,13-j)*.85
            px(x+i,y+j,shade(color,k))
    for _ in range(w*h//(22 if hide else 75)):
        i,j=rng.randrange(w-1),rng.randrange(h-1)
        px(x+i,y+j,shade(color,-rng.randrange(6,19)))
        if hide:px(x+i+1,y+j+1,shade(color,rng.randrange(2,14)))


def stitch(x,y,n,vertical=False,thread="f7cf80",shadow="522a26",step=5):
    u,v=(0,1) if vertical else (1,0)
    for i in range(0,n-2,step):
        a,b=x+u*i,y+v*i
        line([(a,b),(a+2*u+1,b+2*v+1)],shadow,2)
        line([(a,b),(a+2*u,b+2*v)],thread)
        px(a-1,b,shadow)


def stud(x,y,r=3):
    oval(x-r-1,y-r,x+r+1,y+r+2,INK)
    oval(x-r,y-r,x+r,y+r,"925024")
    oval(x-r,y-r,x+r,y+r-1,"e59e44")
    oval(x-r+1,y-r,x+r-1,y-1,GILT)
    px(x-1,y-1,"fffbd6")
    if r>3:
        oval(x-r+2,y-r+2,x+r-2,y+r-2,"b67732")
        px(x-2,y-2,GILT)


def stock(x,y,w,h,color="f8eaca",pin=False):
    cuts(x+1,y+2,w,h,2,"49282a")
    cuts(x,y,w,h,2,"a26e43")
    material(x+1,y+1,w-2,h-2,color)
    line([(x+3,y+1),(x+w-3,y+1)],"fff4cf")
    rect(x+2,y+h-3,x+w-2,y+h-3,"ceab70")
    if pin:
        stud(x+4,y+3,2);stud(x+w-4,y+3,2)


def cord(points):
    line(points,"371e24",5)
    line(points,"c49459",3)
    line([(x-1,y-1) for x,y in points],"ffeeac")
    for (a,b),(c,d) in zip(points,points[1:]):
        n=round(((a-c)**2+(b-d)**2)**.5/4)
        for i in range(n):
            x=round(a+(c-a)*i/n);y=round(b+(d-b)*i/n)
            line([(x-1,y+1),(x+1,y-1)],"985336")


def seal(x,y,r=11,good=True):
    colors=("112938","114243","226252","498f6a","9fc37e") if good else ("481926","85212a","b1362c","d54a31","fc9560")
    for i in range(10):
        a=i*pi/5
        a,b=x+round(r*.81*cos(a)),y+round(r*.81*sin(a))
        s=r//3
        oval(a-s-1,b-s-1,a+s+1,b+s+1,colors[0])
        oval(a-s,b-s,a+s,b+s,colors[2])
    for n,c in ((0,1),(1,4),(2,3),(4,1),(6,2)):
        if r>n:oval(x-r+n,y-r+n,x+r-n,y+r-n,colors[c])
    if r<=17:
        snow(x,y,r//2,GILT,"fceab0")
    else:
        if good:line([(x-15,y),(x-4,y+10),(x+14,y-11)],GILT,5)
        else:
            for sign in (-1,1):line([(x+14*sign,y-14),(x-14*sign,y+14)],GILT,5)


def medallion(x,y,r):
    for n,c in ((0,"522622"),(1,"b56626"),(2,"ffe881"),(4,"94511c"),(5,"f5ac30")):
        oval(x-r+n,y-r+n,x+r-n,y+r-n,c)
    line([(x-r+3,y-3),(x-5,y-r+3),(x,y-r+2)],"fffacd",2)
    if r>7:
        snow(x,y,r//2,"fff09b","fffaca")
    else:star(x,y,3,"ffc82c","ffffd2")


def pouch():
    sheet(128)
    cuts(75,6,40,52,7,INK)
    cuts(78,9,34,47,5,"be792b")
    cuts(83,14,24,37,2,INK)
    cuts(86,17,18,30,1,(0,0,0,0))
    line([(78,18),(82,10),(105,10)],GILT,2)
    cuts(9,24,99,94,8,INK)
    cuts(11,26,95,89,6,"e39540")
    cuts(15,30,87,75,5,"5f3126")
    cuts(14,39,92,63,3,"261b28")
    for x,y,r in [(36,40,19),(89,39,16),(62,29,21),(50,56,17),(25,57,15),(76,51,17)]:
        medallion(x,y,r)
    cuts(4,51,109,70,8,INK)
    cuts(6,53,105,66,5,"a04b2b")
    material(9,56,101,58,"953f2b",7,True)
    rect(10,55,108,56,"e0803e")
    rect(9,112,108,114,"65302b")
    for y in (61,109):stitch(13,y,94)
    for x in (13,105):stitch(x,65,41,True)
    for i in (0,1):
        snow(47,85-i,16,"522328" if i==0 else "ce6936",GILT)
    cuts(75,69,46,34,4,INK)
    cuts(77,71,42,29,3,"ca6936")
    cuts(79,74,40,24,2,"70322b")
    stitch(83,77,32);stitch(83,93,32)
    stud(93,85,8)
    star(72,10,5,"ffd574","fffce5");star(22,28,3,"fffdbc","fffcca")
    # Consume the leather grain in the same order. tools/dies.mjs exports the purse.


def emblems():
    sheet(16);stud(7,8,5);save("gui/pin")
    sheet(32);seal(15,15);save("gui/wax")
    for approved in (True,False):
        sheet(128)
        for sign in (-1,1):
            x=64
            for shift,color in [(0,INK),(2,"435650" if approved else "974236")]:
                poly([(x+sign*(2+shift),45),(x+sign*(24-shift),40),(x+sign*(43-shift),112-shift),
                      (x+sign*29,105-shift),(x+sign*(22+shift),120-shift)],color)
            line([(x+sign*17,65),(x+sign*31,102)],BRASS,2)
        seal(64,49,33,approved)
        save("gui/"+("approved" if approved else "cancelled"))
    sheet(32)
    cuts(4,2,23,27,2,INK);cuts(5,3,21,24,1,"bc9353")
    rect(6,4,24,25,"f5dfa4");rect(8,5,21,22,"e5c592")
    rect(6,10,24,12,"734236");rect(11,3,13,26,"aa6f3a")
    p.wax(12,11);rect(6,26,24,26,"f5dea2");line([(24,20),(24,24),(21,24)],"fff5c3")
    save("gui/closed")
    sheet(128)
    cuts(16,6,96,118,5,INK);cuts(18,8,92,114,4,"a26c34")
    for y in range(113,119,2):line([(23,y),(105,y)],"fff1c4")
    material(20,10,88,103,"efd69c")
    rect(21,11,26,112,"edc478")
    rect(27,11,28,111,"ab7339")
    rect(28,11,29,111,"fff6ce")
    for x in (34,101):rect(x,16,x,104,"b58948")
    for y in (16,104):rect(34,y,101,y,"b58948")
    for x in (33,100):
        for y in (16,103):star(x,y,4,"cc8741","7a4824")
    # A closed folio, tied and sealed. No preview map.
    oval(45,24,86,65,"cf9b52");oval(47,26,84,63,"f0d7a2")
    for n in range(8):
        a=n*pi/4;r=24 if n%2==0 else 14
        poly([(65+round(r*cos(a)),45+round(r*sin(a))),(65+round(5*sin(a)),45-round(5*cos(a))),
              (65,45)],"345368")
        poly([(65+round(r*cos(a)),45+round(r*sin(a))),(65-round(5*sin(a)),45+round(5*cos(a))),
              (65,45)],"6e9790")
    stud(65,45)
    cord([(16,75),(49,77),(111,75)])
    cord([(16,81),(54,77),(111,81)])
    for i in (-1,1):
        poly([(63,76),(65+i*8,75),(65+i*18,102),(65+i*9,99),(65+i*4,107)],"9b2930")
    seal(65,78,15,False);save("gui/cover")
    sheet(128)
    cuts(5,22,118,86,5,INK);material(8,25,112,80,"ead09a")
    for x in range(12,113,13):
        for y in (29,99):line([(x,y),(x+5,y)],"b85534",2)
    poly([(10,25),(64,74),(118,25)],"fff1bc")
    line([(7,26),(64,75),(120,26)],"9c6437",2)
    line([(10,103),(55,68)],"b98a53",2);line([(118,103),(77,68)],"b98a53",2)
    seal(64,71,14,False);save("gui/envelope")
    sheet(128)
    poly([(10,42),(74,16),(117,34),(116,95),(53,119),(10,95)],INK)
    poly([(13,42),(74,19),(113,35),(53,60)],"f4bb66")
    poly([(13,46),(53,64),(53,115),(13,93)],"bb6837")
    poly([(55,64),(113,39),(113,93),(55,115)],"96462b")
    for x in (24,85):
        poly([(x,54),(x+8,54),(x+8,100),(x,103)],"c4402d")
    cord([(34,103),(34,53),(95,27)])
    cord([(41,105),(41,56),(102,29)])
    cord([(41,30),(83,50),(83,106)])
    cord([(13,68),(54,88),(113,64)])
    seal(82,77,12,False)
    pine(48,36,1);pine(48,43,-1);save("gui/parcel")
    sheet(128)
    for n in range(3):
        x=10+n*4;y=46+n*16
        medallion(x+26,y,15)
    stock(47,16,61,83,"f4deae")
    cord([(45,62),(107,62)])
    seal(75,62,11,False)
    for j,body,light in [(0,"81412c","dc8944"),(1,"225156","589c89")]:
        def mitten(points,color):
            poly([(x if j==0 else 128-x,y if j==0 else 147-y) for x,y in points],color)
        mitten([(1,87),(12,72),(44,84),(66,77),(83,80),(61,103),(39,110),(20,121),(1,111)],INK)
        mitten([(4,89),(13,75),(43,87),(68,80),(77,81),(60,101),(38,107),(20,117),(3,109)],body)
        mitten([(20,80),(29,82),(29,111),(21,116)],light)
        mitten([(31,83),(41,69),(47,70),(44,84),(55,83),(40,90)],light)
    star(19,18,5,BRASS,"fff1c2");star(99,112,4,BRASS,"ffffff")
    save("gui/handshake")
    pouch()

# backing, inset, accent, ink for line illustrations, warm or cool paper
DESKS={
    "grinch":("4c1f25","17443d","ab3934","f8ce77","f6e1bb"),
    "yeti":("48272a","72442e","bf602e","ffd28d","f6e3c2"),
    "crow":("231f30","3c324e","80537c","e0b0dd","ede1c8"),
    "walrus":("352a2b","193e51","388391","9bddd8","eee6c9"),
    "beaver":("322728","1c3b4e","a95c2f","b1d5d4","f2dcba"),
    "sable":("42222c","552735","76506a","fbdda7","f7e6cb")
}


def wood(x,y,w,h,tone="73432c",planks=7):
    rect(x,y,x+w-1,y+h-1,INK)
    for i in range(planks):
        a,b=i*h//planks,(i+1)*h//planks
        grain(x,y+a+1,w,b-a-2,shade(tone,rng.randrange(-7,8)))
        rect(x+1,y+a+1,x+w-2,y+a+1,shade(tone,31))
        for _ in range(2):
            xx=rng.randint(x+3,x+w-28);yy=y+a+(b-a)//2
            oval(xx,yy-3,xx+22,yy+3,shade(tone,-15))
            oval(xx+1,yy-2,xx+20,yy+2,shade(tone,3))
            rect(xx+3,yy,xx+14,yy,shade(tone,-24))


def hide(x,y,w,h,c):
    cuts(x,y,w,h,4,"251a23")
    cuts(x+1,y+1,w-2,h-2,4,shade(c,32))
    material(x+3,y+3,w-6,h-6,c,6,True)
    for i in (0,1):
        stitch(x+7,y+6+i*(h-13),w-14)
        stitch(x+6+i*(w-13),y+9,h-17,True)


def exchange():
    material(9,39,382,180,"68352b",6,True)
    for i,c in enumerate(("f9e3be","e7e6c6")):
        x=15+188*i
        stock(x,43,182,117,c)
        # Counterpart ledgers with gilded rules and stitched centre.
        rect(x+3,60,x+178,60,"b9975d")
        rect(x+3,61,x+178,61,"fff3cc")
        rect(x+1,138,x+180,138,"c4a26c")
        rect(x+6,45,x+39,45,["a55437","478174"][i])
        rect(x+177,46,x+177,56,"c79459")
        stud(x+178,47,1)
    rect(198,46,201,156,"42252a")
    for y in range(49,159,14):
        line([(195,y),(204,y)],"5f3921",3)
        line([(195,y-1),(204,y-1)],GILT)
    stock(103,190,111,24,"eecf95")
    for x in (11,387):
        stitch(x,46,165,True)


def stationery(key):
    if key=="notices" or key=="demand":
        wood(9,39,382,180,"71402c" if key=="notices" else "695044",6)
        for x in (11,388):
            for y in range(52,217,31):nail(x,y)
        stock(303 if key=="notices" else 287,191,46 if key=="notices" else 52,21)
        for x in (17,348):pine(x,186,1)
    elif key=="wallet":
        material(9,39,382,180,"512626",5,True)
        hide(14,43,126,171,"783229")
        for y in (50,204):stud(144,y,3)
        stock(151,44,233,168,"f8eaca")
        rect(159,78,376,78,"cc9656")
        rect(159,79,376,79,"fff9cd")
        rect(305,48,305,96,"d6b885")
        for y in range(69,186,12):
            rect(140,y,145,y+5,INK);rect(141,y,144,y+3,BRASS)
            rect(142,y,142,y+2,GILT)
    elif key in ("mail","letter","contract"):
        wood(9,39,382,180,"56322a",5)
        stock(13,42,375,174,"e3b868")
        stock(11,40,376,176,"f2e3bd" if key=="mail" else "f5e3bf")
        for y in range(45,215,7):
            line([(12,y+4),(15,y+1)],"b3473a" if y%2==0 else "367078",2)
            line([(382,y+4),(385,y+1)],"b3473a" if y%2==0 else "367078",2)
        if key=="contract":
            for y in (104,132,169):
                rect(18,y,381,y,"e3ccac")
            for x in (11,387):
                rect(x-1,41,x+1,215,"8e3030")
                stitch(x,47,167,True,"f8b461","722233")
                for y in (44,212):stud(x,y,2)
        if key=="mail":
            for y in (115,183):
                for x in range(18,380,4):rect(x,y,x+1,y,"bc9966")
    elif key=="trade":
        material(9,39,382,180,"6a392a",6,True)
        stock(13,42,374,173,"f4e3ba")
        for y in range(54,211,12):
            rect(17,y,382,y,"e8d7b2")
    elif key=="exchange":
        exchange()
    else:
        rear,mid,accent,light,paper=DESKS[key]
        if key in ("beaver","yeti","grinch"):
            wood(9,39,382,180,mid,6)
        else:
            material(9,39,382,180,mid,5,True)
        if key=="sable":
            for x in range(12,390,7):rect(x,39,x,218,"673444")
            for y in range(43,218,7):rect(10,y,390,y,"622c3d")
            for x in (12,387):stitch(x,43,170,True,light)
        if key=="beaver":
            for x in range(12,390,10):rect(x,39,x,218,"36596b")
            for y in range(43,218,10):rect(10,y,390,y,"36596b")
            for x in (10,386):
                for y in range(42,218,4):rect(x,y,x+(3 if y%20==2 else 1),y,light)
        if key=="walrus":
            for x in (12,387):cord([(x,42),(x,216)])
        if key=="grinch":
            for x in (10,386):
                for y in range(39,218,8):rect(x,y,x+2,y+4,"b53631")
        if key=="crow":
            for x in (12,387):
                for y in range(47,218,12):star(x,y,3,"c99976","ffe3a2")
        if key=="yeti":
            for x in (12,387):
                rect(x-1,40,x+1,218,"ae6937")
                for y in range(48,218,16):nail(x,y)
        stock(16,65,368,14,paper)
        stock(16,188,368,27,paper)
        for x in (10,386):
            for y in (42,214):stud(x+1,y,2)
        # A small band of the stall's cloth above the exchange.
        for x in range(45,363):
            if (x%11)<4:rect(x,36,x+1,37,accent)
    return save("gui/desk_"+key)

def gear(x,y,r,ink,mid):
    for i in range(12):
        a=i*pi/6
        poly([(x+round(t*cos(a+d)),y+round(t*sin(a+d))) for t,d in
              ((r-1,-.16),(r+4,-.115),(r+4,.115),(r-1,.16))],ink)
    for k,c in ((r,ink),(r-2,mid),(r-6,ink),(r-7,mid),(r//3,ink),(r//3-2,mid)):
        oval(x-k,y-k,x+k,y+k,c)
    for i in range(6):
        a=i*pi/3
        line([(x+round((r-5)*cos(a)),y+round((r-5)*sin(a))),
              (x+round(r/3*cos(a)),y+round(r/3*sin(a)))],ink,2)


def illustration(key,ink,mid):
    if key=="beaver":
        for x in range(11,101,8):rect(x,116,x,218,"2f5567")
        for y in range(118,219,8):rect(10,y,101,y,"2f5567")
        for y in (126,183):
            rect(15,y,100,y,"648899")
            line([(16,y-3),(16,y+3)],ink)
        line([(21,126),(21,183)],ink)
        for y,s in ((126,1),(183,-1)):line([(18,y+3*s),(21,y),(24,y+3*s)],ink)
        gear(56,154,22,ink,mid);gear(85,184,12,"e7ba77",mid)
        line([(54,155),(82,126),(96,126)],"f6bf7d")
        for x in (51,54,57,60):rect(x,153,x,155,ink)
        poly([(14,202),(62,193),(64,203),(17,212)],"e1a34b")
        for i in range(11):
            x=16+i*4;y=202-round(.74*i)
            line([(x,y),(x+1,y+(6 if i%5==0 else 3))],INK)
        line([(25,173),(50,198)],"37292e",6)
        line([(25,173),(50,198)],"d77b35",3)
        line([(27,173),(50,196)],GILT)
        poly([(46,197),(51,195),(54,202)],"f5da9b");px(54,202,INK)
    elif key=="sable":
        for j in range(115,219):
            for i in range(10,102):
                px(i,j,shade(mid,((i%11<5)+(j%11<5))*9+rng.randrange(-4,5)))
        # Coat pattern, seam allowance, measuring tape, pins and thread.
        piece=[(17,135),(32,123),(41,132),(50,126),(65,131),(73,152),(61,159),
               (57,147),(60,186),(20,188),(26,150),(18,156),(12,147)]
        poly(piece,"d6a660");line(piece+[piece[0]],"fff0b0",2)
        for y in range(135,184,4):
            px(38,y,"83422b");px(38,y+1,"83422b");px(26,y,"854b35")
        for x in range(25,60,4):rect(x,182,x+1,182,"8a492c")
        for x,y in [(31,143),(49,158),(22,175)]:
            line([(x-2,y+7),(x+4,y-5)],"365461",2);oval(x+2,y-7,x+7,y-2,"973632")
        line([(45,181),(48,191),(58,200),(71,195),(76,181)],"efc997",2)
        for y in (161,195):cuts(66,y,32,7,2,"361f25");rect(69,y+1,95,y+4,BRASS)
        rect(70,167,93,194,"9e3641")
        for y in range(169,194,3):line([(71,y),(92,y-2)],"db6e58")
        line([(74,169),(74,192)],"fca97f")
        cord([(18,204),(31,198),(42,206)])
        line([(78,166),(88,125)],INK,4);line([(78,166),(88,125)],"e2e2cc",2)
        oval(85,119,92,128,"cebdd5");oval(87,121,90,126,mid)
    elif key=="walrus":
        for y in range(121,213,10):
            for x in range(15,92,12):
                line([(x,y),(x+5,y+2),(x+11,y)],"245167")
        cord([(27,112),(23,130),(45,153),(44,183),(55,194)])
        line([(51,163),(54,186),(62,191),(69,187),(71,177),(66,181)],"a3bdc8",3)
        oval(35,137,53,172,INK);oval(37,139,51,170,"e85235")
        rect(37,147,51,156,"fff0b9");rect(40,140,41,166,"fff4d8")
        line([(68,115),(65,135),(86,153)],"915538",3)
        poly([(60,121),(86,134),(92,164),(69,172),(57,138)],INK)
        poly([(61,124),(84,136),(90,162),(70,169),(59,138)],"ebc186")
        stud(68,135)
        for i in range(3):line([(66+i*2,149+i*5),(82+i*2,143+i*5)],"835639")
        poly([(13,193),(24,198),(15,191),(26,181),(31,182),(34,192),(41,198),(24,207),(19,204)],"406c82")
        oval(15,182,32,202,"a1c9c4");px(27,188,INK)
        for i in range(4):line([(17+i*3,188),(19+i*3,197)],"668f9c")
        pine(95,203,-1)
    elif key=="crow":
        for i in range(24):star(rng.randint(12,99),rng.randint(118,206),1,"91618c","edc48b")
        # A long quill and a cache of faceted stones.
        poly([(22,187),(26,154),(39,127),(63,116),(55,152),(43,171)],"151c2d")
        poly([(26,177),(33,146),(55,123),(42,159)],"536185")
        for j in range(6):
            line([(27+j*4,174-j*7),(25+j*5,161-j*7)],"9497b0")
            line([(27+j*4,174-j*7),(38+j*4,172-j*7)],"536185")
        line([(16,202),(36,157),(56,124)],BRASS,2)
        for x,y,r in [(67,165,21),(87,180,11),(49,187,13)]:
            poly([(x-r,y),(x-4,y-r*2),(x+r//2,y-r),(x+r//2,y+6)],INK)
            poly([(x-r+3,y-2),(x-4,y-r*2+4),(x,y-10),(x-4,y+2)],"9571b8")
            poly([(x-4,y-r*2+4),(x+9,y-r),(x,y-9)],"e4beff")
            poly([(x+8,y-r),(x+9,y+4),(x-2,y+2),(x,y-9)],"653c83")
        for i in range(8):coin(40+i*6,192+rng.randint(-6,8))
        star(59,127,5,"ddb4ef","fff4d4")
    elif key=="yeti":
        for j in range(4):
            line([(30+19*j,151),(25+19*j,140),(31+19*j,131),(29+19*j,122)],"b27851",3)
            line([(31+19*j,150),(26+19*j,140),(32+19*j,131)],"d59a68")
        cuts(20,149,59,48,5,INK)
        grain(22,152,55,42,"bb793d",True)
        for x in range(25,76,10):rect(x,160,x+1,193,"743d2b")
        for y in (166,186):
            rect(18,y,79,y+4,"34303a");rect(20,y,78,y+2,"8b8380")
            for x in (25,70):nail(x,y)
        oval(19,143,78,160,"f2bd6d");oval(23,146,74,158,"463539")
        oval(26,151,72,158,"80b6b0")
        for j in range(6):
            x=83+rng.randint(-10,6);y=145+rng.randint(-14,6)
            line([(61,208),(x,y+3)],"5f3126",3)
            oval(x-10,y-15,x+5,y+8,"2f412b");oval(x-8,y-11,x+4,y+6,"6e803c")
            line([(x-4,y+1),(x+2,y-8)],"b8bf65")
        for y in (178,182,186):line([(63,y),(77,y+4)],"e3b764",2)
        for x in (20,36,49,60):oval(x-7,197-(x%3)*3,x+6,207,"494043");rect(x-4,199,x,199,"b49576")
    else:
        for i in range(8):pine(17+i*8,119+(i%2)*3,1)
        for x,y in ((16,152),(54,143),(41,179)):
            cuts(x,y,40,30,2,INK);rect(x+2,y+2,x+37,y+28,"a32f35" if x<50 else "4a8f69")
            rect(x-1,y,x+40,y+6,"da5c44" if x<50 else "62af73")
            rect(x+17,y,x+22,y+28,"fddb79")
            line([(x+18,y),(x+8,y-7),(x+12,y-11),(x+20,y),(x+26,y-11),(x+34,y-8),(x+22,y)],"fdcc60",3)
            snow(x+8,y+18,5,"efe6be",GILT)
        for x,y in ((23,188),(35,199),(85,184),(78,197)):medallion(x,y,9)
        star(91,163,4,"ffe9a5","ffffdd")


def wing(key):
    rear,mid,accent,light,paper=DESKS[key]
    sheet(112,246)
    cuts(0,0,112,246,7,INK)
    cuts(2,2,109,242,5,rear)
    grain(4,8,103,230,rear,True)
    cuts(7,6,98,233,3,BRASS)
    material(9,8,94,229,mid,3,True)
    cuts(10,13,91,97,5,INK)
    cuts(11,14,89,95,5,BRASS)
    cuts(13,16,85,91,4,mid)
    # Portrait aperture used by MarketScreen. Never duplicate a resident's model or portrait.
    rect(15,18,96,103,INK)
    for y in (11,109):
        rect(10,y,101,y+1,"402327");rect(10,y-1,101,y-1,light)
    illustration(key,light,mid)
    cuts(10,217,92,19,3,INK)
    cuts(11,218,90,17,3,accent)
    rect(14,219,97,219,light)
    for x in (6,105):
        for y in (7,55,108,218,238):stud(x,y,3)
    for y in (56,173):
        rect(101,y,111,y+12,INK)
        rect(102,y+1,111,y+10,"b46d32");rect(102,y+1,111,y+2,GILT)
        nail(105,y+6)
    save("gui/wing_"+key)


def textures():
    rng.seed(27012027)
    emblems()
    for key in ("exchange","wallet","notices","demand","contract","mail","trade","letter",*DESKS.keys()):
        p.lodge(lambda: stationery(key))
    for key in DESKS:wing(key)


if __name__=="__main__":
    textures()
