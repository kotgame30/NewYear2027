"""Original 64 px screen prints for the workshop. Coordinates are in each sign's frame.
All shapes are drawn from primitives, including the character studies from the supplied model sheets."""
from math import cos, sin, pi
from pixels import Sprite, grain, shift
from power_paint import FINISHES

INK, CREAM, METAL = 0x171929, 0xfff0c7, 0xb9c7d2
SUN, SEA, RUST, COLD = 0xffce31, 0x18b6af, 0xc85937, 0x21486c
SKIN, HAIR, LAB, VIOLET = 0xf3b786, 0x78351e, 0xe9f9e1, 0x562657
WHITE, RED, LIME, COAL = 0xfffcf4, 0xff5446, 0xb2ed55, 0x2d2330


def poly(p, fill, *pts):
    for y in range(min(v for u,v in pts),max(v for u,v in pts)+1):
        spans=[]
        for (u,v),(x,z) in zip(pts,pts[1:]+pts[:1]):
            if min(v,z)<=y<max(v,z):
                spans.append(round(u+(x-u)*(y-v)/(z-v)))
        spans.sort()
        for a,b in zip(spans[::2],spans[1::2]):
            p.rect(a,y,b-a+1,1,fill)


def edge(p, fill, *pts):
    poly(p, fill, *pts)
    for (x,y),(a,b) in zip(pts,pts[1:]+pts[:1]):
        p.line(x,y,a,b,INK)


def ray(p,x,y,r,n,col,start=0):
    for j in range(n):
        a=2*pi*j/n+start
        p.line(round(x+r*cos(a)),round(y+r*sin(a)),round(x+(r+4)*cos(a)),round(y+(r+4)*sin(a)),col)


def bolt(p,x,y,s,c):
    def f(i,j):return x+int(i*s),y+int(j*s)
    poly(p,c,f(1,0),f(8,0),f(4,6),f(9,6),f(-1,17),f(2,9),f(-2,9))


def banana(p,x,y):
    edge(p,SUN,(x-6,y-8),(x-4,y-8),(x-4,y-3),(x+1,y+1),(x+8,y+1),(x+11,y-1),
         (x+12,y+1),(x+6,y+6),(x,y+7),(x-6,y+4),(x-8,y),(x-6,y-4))
    p.line(x-6,y+1,x,y+5,0xbf671c)
    p.line(x-3,y+1,x+4,y+3,CREAM)


def eye(p,x,y,r,look,blink):
    d=p.disk
    for rad,c in [(r+1,INK),(r,METAL),(r-2,0x67637b),(r-3,WHITE)]:
        d(x,y,rad,c,c==METAL)
    d(x+look,y+1,r*.48,0x5c3025)
    d(x+look,y+1,r*.29,INK)
    d(x+look-1,y-1,1.3,WHITE)
    if blink:
        for i in range(-r+3,r-2):
            h=int(((r-3)**2-i*i)**.5)
            if h>0:
                p.rect(x+i,y-h,1,h,SUN)
                p.dot(x+i,y,INK)
    p.line(x-3,y-r+1,x+2,y-r+1,WHITE)


def crew(p,k):
    # Round, single-eyed and double-eyed workers, with a different occupation on each plate.
    d,b=p.disk,p.rect
    double = k in (1,3,5,7,10,14,16,24,26)
    dirn = 1 if k%3 else -1
    x=30 if dirn==1 else 34
    y=28-(k%3)
    rear=k in (6,15,25)
    for dx in (-8,8):
        b(x+dx-5,49,10,10,INK,2)
    b(x-17,y-15,35,43,INK,11)
    b(x-16,y-14,33,40,0xffac20,10)
    b(x-15,y-14,30,39,SUN,9)
    b(x-11,y-12,9,4,0xffea72,2)
    for i in (-6,0,6):
        p.line(x+i,y-13,x+i*2,y-18,INK)
    b(x-16,y+16,33,13,INK,4)
    b(x-15,y+17,31,11,COLD,3)
    b(x-11,y+13,23,12,0x336a99,2)
    for a in (-1,1):
        for j in range(3):p.line(x+10*a,y+16+j,x+16*a,y+9+j,COLD)
        d(x+10*a,y+16,1,CREAM)
    b(x-19,y-4,39,6,INK,2)
    b(x-18,y-3,36,2,0x464454,1)
    if rear:
        for a in (-1,1):
            d(x+7*a,49,8,0xe68c25)
            d(x+7*a,48,7,SUN)
        p.line(x,46,x,53,0xab621e)
        b(x-12,39,25,4,0x285979)
        for i in range(5):p.line(x,y-14,x-9+i*4,y-9,INK)
    else:
        if double:
            for a in (-1,1):eye(p,x+8*a,y,8,dirn,k in (1,10))
        else:
            eye(p,x,y,10,dirn*2,k in (4,12,17))
        b(x-5,y+10,11,4,INK,2)
        b(x-3,y+10,7,1,WHITE)
        if k%3==2: b(x-3,y+11,8,3,SUN)
        d(x,49,4,INK)
        d(x,49,3,0x5184ab)
        p.line(x-2,49,x+2,49,INK)
    tool=x+dirn*21
    p.line(x+dirn*14,40,tool,44,INK)
    p.line(tool,44,tool,34,INK)
    p.line(x+dirn*14,39,tool,43,SUN)
    p.line(tool,43,tool,33,SUN)
    d(tool,34,4,INK)
    if k in (0,10,26): # Tin headphones and a crooked lightning rod
        for sign in (-1,1):
            b(x+sign*17-2,20,6,13,INK,2)
            b(x+sign*17-1,22,4,9,0x636b85,1)
        p.line(x-16,23,x-10,9,INK)
        p.line(x-10,9,x+9,9,INK)
        p.line(x+9,9,x+17,23,INK)
        bolt(p,tool-3,17,.83,CREAM)
    elif k in (1,7,16):
        for j in (0,1,2): p.line(tool-2+j,36,tool+1+j,17,METAL)
        d(tool+2,16,5,INK);d(tool+2,16,4,METAL)
        b(tool+1,11,3,5,INK)
        b(x-18,14,37,5,0xca5030,2);b(x-11,9,23,7,RED,3)
        p.line(x-5,11,x+4,11,CREAM)
    elif k in (5,8,14,17,24):
        d(tool,24,6,INK);d(tool,24,5,0x8cf5cb)
        b(tool-3,28,7,3,METAL)
        ray(p,tool,24,8,8,CREAM,.3)
        b(x-17,17,35,4,INK)
        b(x-11,11,24,7,0x352934,2)
    elif k in (2,3,9,11,13,18,27):
        banana(p,tool-dirn*3,22)
        p.line(x-10,13,x,8,INK)
        b(x-12,11,24,4,0x317ba4,1)
    else:
        b(tool-3,19,7,12,INK,2)
        b(tool-2,20,5,9,RED)
        b(tool-1,21,3,3,CREAM)
        for j in (-1,1):p.line(tool+3*j,18,tool+6*j,13,CREAM)


def spy(p,k):
    d,b=p.disk,p.rect
    edge(p,0xe57d36,(35,52),(49,34),(59,32),(60,44),(45,56))
    for j in range(3):p.line(47+j*4,38,51+j*3,44,0xa85638)
    edge(p,SEA,(11,55),(16,28),(16,19),(25,12),(44,15),(49,24),(46,42),(54,55))
    poly(p,0x10736e,(43,21),(48,24),(46,43),(52,54),(41,54))
    for x in (22,36):
        d(x,27,6,INK);d(x,27,5,WHITE);d(x-2,25,2,INK)
        poly(p,INK,(x-7,20),(x+6,21),(x+6,25),(x-5,26))
    edge(p,0xffa324,(28,28),(35,33),(28,36),(17,36),(6,39),(10,34),(22,32))
    p.line(9,36,27,34,CREAM)
    edge(p,0x582e37,(11,22),(17,12),(25,14),(39,7),(48,13),(49,18),(56,21),(35,22))
    b(16,17,35,4,INK,1)
    p.line(18,16,41,12,0x99624d)
    if k%3==1:
        b(30,41,8,10,INK,1)
        b(31,42,6,6,METAL)
        d(34,45,2,SEA)
        ray(p,34,45,6,8,WHITE)
    else:
        for t in (0,1,2):p.line(14,46+t,33,49+t,INK)
        d(34,50,5,INK); d(34,50,4,METAL);d(34,50,3,VIOLET)
        p.line(32,49,34,47,WHITE)


def inventor(p,k):
    d,b=p.disk,p.rect
    # Long nose, swept spikes, coat and a raised glove from the supplied profile.
    edge(p,WHITE,(26,59),(36,37),(43,37),(52,44),(57,59))
    poly(p,INK,(36,38),(43,37),(48,57),(37,57))
    edge(p,SKIN,(40,12),(46,19),(44,28),(49,26),(51,31),(47,34),(43,33),
         (42,39),(34,40),(17,40),(20,34),(19,31),(23,29),(6,29),(12,26),(26,25),(30,14))
    edge(p,HAIR,(42,22),(37,13),(30,15),(33,11),(24,9),(38,9),(34,4),(43,10),(53,8),(47,13),(54,17),(46,17),(45,25))
    for x,y,r in ((28,21,5),(36,21,6)):
        d(x,y,r,INK);d(x,y,r-1,0xf6eeff);d(x-3,y,1.6,INK)
    p.line(31,15,34,16,INK)
    p.line(39,14,42,17,INK)
    p.line(19,32,28,33,INK); p.line(28,33,34,30,INK)
    p.line(34,30,35,32,INK)
    p.line(47,29,45,31,RUST)
    p.line(34,43,31,46,INK);p.line(31,46,36,48,INK);p.line(36,48,30,55,INK)
    if k%3==0:
        b(7,50,17,8,INK,1);b(9,51,13,5,METAL,1)
        b(10,45,11,6,RED,2);p.line(13,46,17,46,WHITE)
        ray(p,15,47,8,9,SUN)
    elif k%3==1:
        edge(p,SEA,(9,41),(17,41),(17,46),(23,54),(22,57),(5,57),(5,54),(10,46))
        b(8,40,11,3,CREAM);b(8,51,12,4,LIME,1)
        for u,v in [(11,47),(16,51),(18,48),(10,38)]:d(u,v,1,WHITE)
    else:
        b(5,45,21,13,INK,1)
        b(6,46,19,11,0x394550)
        p.line(9,53,12,49,LIME);p.line(12,49,16,54,LIME)
        p.line(16,54,22,48,LIME)


def tower(p,k):
    b,d=p.rect,p.disk
    d(40,21,14,0xb4ffbf)
    for x in range(1,64,7):
        y=33+(13*x+k)%17
        b(x,y,6,64-y,0x1d2142)
        for j in range(y+2,56,4):b(x+2,j,2,2,0xebb286)
    edge(p,0x9683bb,(21,60),(19,27),(36,26),(36,22),(21,22),(21,13),(25,7),
         (37,6),(44,11),(45,58))
    b(24,30,5,28,0x584a83);b(39,21,4,36,0x6a5798)
    for x in (28,34,40):p.line(x,8,33,15,0x564578)
    b(20,14,26,8,INK);b(21,15,24,6,SEA)
    for j,ch in enumerate(('111101101101111','111100110100111','111010010010111')):
        for i,c in enumerate(ch):
            if c=='1':b(23+j*7+2*(i%3),15+i//3,2,1,VIOLET)
    for j in range(3):p.line(33,6,44+j*5,2,LIME)


def station(p,k):
    d,b=p.disk,p.rect
    # Arctic linocuts: compass, mountains, radio masts, generators, yard and expedition lamps.
    d(45,19,10,0xefaf4b)
    for a in range(7):
        x=6+(a*13+k*5)%48;y=6+(a*7+k*3)%17
        b(x,y,2,1,CREAM)
    for x,y in [(15,22+k%6),(40,25-k%3),(29,15+k%7)]:
        poly(p,0x628886,(x-22,48),(x,y),(x+19,48))
        poly(p,0x344c56,(x,47),(x,y),(x+19,48))
        poly(p,0xe6eac5,(x-9,y+10),(x,y),(x+9,y+12),(x+1,y+6),(x-3,y+11),(x-5,y+8))
    poly(p,INK,(1,41),(17,35),(32,44),(48,37),(63,41),(62,63),(1,62))
    if k%5==0:
        b(11,38,32,13,RUST);b(34,23,5,21,RUST);b(33,21,7,4,INK)
        for x in (15,23,31):b(x,43,5,4,SUN)
        for j in range(3):p.line(37,18-j,47+j,10,CREAM)
    elif k%5==1:
        for x,y in ((17,29),(36,24),(50,35)):
            b(x-1,y,3,51-y,INK);d(x,y,3,RUST)
            ray(p,x,y,3,3,CREAM,1)
    elif k%5==2:
        for x in (20,47):
            b(x-1,23,3,29,INK);b(x-6,29,13,3,INK)
            b(x-3,24,7,2,RUST)
        for j in range(2):
            p.line(20,25+j*5,32,31+j*5,CREAM);p.line(32,31+j*5,47,25+j*5,CREAM)
    elif k%5==3:
        for i in range(8):
            x=5+(i*19)%53;y=25+(i*23)%17
            poly(p,0x192f31,(x-5,46),(x,y),(x+5,46))
        b(20,39,23,12,0x884735);b(24,42,6,5,SUN);b(34,41,4,10,INK)
        edge(p,CREAM,(14,39),(31,29),(49,39))
    else:
        d(30,32,14,INK);d(30,32,11,RUST);d(30,32,9,INK)
        bolt(p,27,23,1.12,CREAM)
        ray(p,30,32,16,12,SUN)
    b(7,53,50,2,CREAM)
    for j in range(6):b(8+j*4,56,2,2,0xefaf4b if k & 1<<j else 0x414550)


def counter(p,k,s):
    p.rect(0,0,64,64,INK)
    col=(0xffb345,0xffff72,0x8effd8)[s]
    if k==18:
        p.disk(31,31,25,0x573749);p.disk(31,31,21,col)
        p.rect(19,20,6,10,INK,2);p.rect(38,20,6,10,INK,2)
        p.rect(17,35,29,11,INK,5);p.rect(21,35,21,4,CREAM,1)
        p.rect(29,35,5,4,INK)
        return
    rows=("01100010001000100111","11100001111010001111","11100001011000011110")[k-19]
    for i,bit in enumerate(rows):
        if bit=="1":
            p.rect(13+i%4*10,8+i//4*10,8,8,col,1)
            p.rect(14+i%4*10,9+i//4*10,6,2,WHITE)


def diagram(p,k,s):
    b,d=p.rect,p.disk
    col=(0xffc767,0xffd340,0x83ffdd)[s]
    if k==3:
        for i in range(3):
            x=15+17*i
            b(x-5,16,11,29,INK,2)
            b(x-3,19,7,23,METAL,2)
            b(x-5,18+13*(i%2),11,9,(LIME,RED,SEA)[i],1)
            p.line(x,45,x,51,CREAM)
            d(x,12,2,col)
        b(15,51,35,2,CREAM)
        if s==1:
            for x in (14,32,49):
                d(x,12,6,SUN)
                eye(p,x,12,5,1,False)
        elif s==2:
            for j in (0,1,2):bolt(p,10+17*j,6,.76,col)
    if k==5:
        d(31,28,18,col)
        d(31,27,15,0x273b4d)
        if s==1:
            eye(p,31,26,13,3,False)
        elif s==2:
            edge(p,LIME,(26,12),(35,12),(35,23),(42,35),(22,35),(28,23))
            b(27,30,10,3,SEA)
        else:
            bolt(p,27,15,1.42,col)
        ray(p,31,28,21,12,CREAM,.23)
        b(20,42,23,10,INK,2)
        for y in (43,47,51):b(21,y,21,2,METAL)
        b(26,53,11,4,col,1)
    if k==7:
        edge(p,METAL,(25,55),(30,24),(35,24),(39,55))
        for j in range(3):
            a=2*pi*j/3+.26
            def v(t,h):return round(32+t*cos(a)-h*sin(a)),round(29+t*sin(a)+h*cos(a))
            edge(p,CREAM,v(0,0),v(16,-4),v(24,-1),v(22,4),v(13,5))
            poly(p,col,v(11,2),v(22,2),v(22,4),v(13,5))
        d(32,29,6,INK);d(32,29,4,col)
        for i in (0,1,2):b(6,43+i*3,11-i,1,CREAM)
        if s==1:eye(p,32,29,7,1,False)
        elif s==2:
            b(28,26,9,6,RED,2);ray(p,32,29,11,8,LIME)
    if k==8:
        d(32,21,12,SUN)
        ray(p,32,21,14,12,col,.25)
        b(20,17,25,5,INK,1)
        for x in (21,33):
            b(x,17,10,8,INK,2)
            p.line(x+3,19,x+1,21,WHITE)
        edge(p,COLD,(7,50),(15,36),(48,36),(56,50))
        for x in range(4):p.line(22+7*x,36,19+x*9,50,col)
        b(11,43,41,1,col)
        b(29,51,6,5,METAL)
    if k==9:
        b(20,10,24,44,INK,3)
        b(27,7,10,5,METAL,1)
        b(22,12,20,40,METAL,2)
        b(24,14,16,36,INK,1)
        for i in range(3):b(25,34+5*i,14,4,col)
        if s==1:banana(p,30,24)
        else:bolt(p,28,16,1.1,col)
        for x in (9,49):b(x,31,6,2,CREAM)
        b(51,29,2,6,CREAM)
    if k==10:
        if s==1:
            for j,x in enumerate((16,48,32)):
                y=23 if j==2 else 29
                b(x-9,y-9,19,34,INK,7)
                b(x-8,y-8,17,30,SUN,6)
                b(x-8,y+12,17,9,COLD,3)
                b(x-9,y-1,19,4,INK,1)
                if j==0:
                    eye(p,x,y,7,0,False)
                else:
                    for q in (-4,4):eye(p,x+q,y,5,1,j==2)
                b(x-3,y+8,7,2,INK,1)
        elif s==2:
            for x,col,h in [(14,SEA,18),(32,LIME,4),(50,VIOLET,12)]:
                b(x-7,h+5,15,48-h,INK,4)
                b(x-5,h+9,11,38-h,col,2)
                b(x-4,h+10,2,27-h,WHITE)
                for y in range(h+14,43,6):d(x+2,y,1,WHITE)
                b(x-6,47,13,6,METAL,1)
        else:station(p,3)
    if k==11:
        if s==1:
            banana(p,31,27)
            bolt(p,27,35,1.1,CREAM)
        else:
            for i in range(6):
                x=10+i*7
                b(x,17,8,29,0xa84e2a,3);b(x+1,18,3,26,0xffc16d,1)
            bolt(p,26,11,2,SEA if s==2 else CREAM)
        for i in (0,1):b(8,9+46*i,48,2,col)


def goggles(p,k):
    # Three expressions. Satin bezels, the reflection of a skylight and a thin brass iris.
    d=p.disk
    for radius,c in [(43,0x35384c),(31,0xb6b8bf),(29,0xf5ebdf),(27,0x707785),(25,INK),(23,0xd4e3ec),(21,WHITE)]:
        d(32,32,radius,c,radius in (31,29,27))
    u,v={29:(37,34),30:(34,33),31:(26,36)}[k]
    for r,c in [(13,0x3e241e),(11,0x96411b),(10,0xc17a2f),(9,0x814021),(8,0x1d1521)]:
        d(u,v,r,c)
    if k==31:
        for i in range(-22,23):
            h=int((22**2-i*i)**.5)
            if h<2:continue
            p.rect(32+i,32-h,1,h-1,0xf8c62c)
            p.dot(32+i,31,0x8c4e14)
    d(u-4,v-3,3,WHITE)
    d(u+4,v+4,1.5,CREAM)
    for i in (0,1):
        p.line(8,19+i,16,10+i,WHITE)
        p.line(11,19+i,18,11+i,WHITE)
        p.line(47,54+i,55,46+i,0xa9d9fb)
    p.rect(6,29,2,6,0x606270); p.rect(56,29,2,6,0x606270)


def denim(p):
    p.plate(0,0,64,64,0x1b395a)
    edge(p,0x376b91,(1,1),(62,1),(60,50),(32,62),(4,50))
    for x in range(5,57,7):p.rect(x,5,4,1,CREAM)
    for x in (6,56):
        for y in range(10,48,6):p.rect(x,y,1,3,0xe5ca86)
    for i in range(4):
        p.rect(9+i*6,49+i*2,3,1,0xe5ca86);p.rect(52-i*6,49+i*2,3,1,0xe5ca86)
    p.disk(32,30,20,0x75a3b8)
    poly(p,INK,(32,11),(51,30),(32,49),(13,30))
    p.disk(32,30,11,0x5287a5)
    p.disk(32,30,7,INK)
    p.rect(32,26,15,4,INK)
    p.rect(32,30,11,3,0x5287a5)


def power_arrow(p,outbound):
    # On a narrow enamel strip. Symbol on each end depicts the workshop and the line.
    bg=0x39251c if outbound else 0x112f37
    c=0xffae44 if outbound else 0x6ffadb
    p.plate(0,0,64,64,bg,4)
    p.rect(3,3,58,3,c);p.rect(3,57,58,3,c)
    for x in (6,12):
        p.rect(x,13,4,13,c)
    p.rect(5,23,12,16,c,2)
    p.rect(9,36,4,15,c)
    poly(p,c,(50,10),(59,10),(54,28),(60,28),(48,54),(51,35),(45,35))
    def t(x,y):return (64-x if outbound else x,y)
    poly(p,WHITE,t(20,25),t(31,25),t(31,14),t(42,32),t(31,50),t(31,39),t(20,39))


def sticker(p,k,s):
    if k in (36,37,41,42):
        enabled=k in (37,42)
        col=(0xb6ff82 if enabled else 0xffaa78) if k<41 else 0x9a9682
        p.plate(0,0,64,64,0x182427)
        p.disk(32,32,31,0x30403e if k>=41 else (0x14834e if enabled else 0xb93c23))
        if enabled:
            p.rect(26,11,12,42,col,2)
            p.rect(27,13,3,36,WHITE if k==37 else 0xbbb69d)
        else:
            p.disk(32,32,21,col)
            p.disk(32,32,11,0xa53226 if k==36 else 0x383630)
        return
    if 44<=k<=46:
        # A cast window and live flames only under real electrical load.
        i=k-44
        shell=(0x435246,0x1b3d66,0x3e2e5b)[s]
        hearth=(0x652713,0x682013,0x15233c)[s]
        hot=(0xe5591c,0xed6624,0x138890)[s]
        core=(0xffb837,0xffd443,0x49f9e3)[s]
        p.plate(0,0,64,64,shell,3)
        p.rect(5,7,54,49,INK,4)
        p.rect(8,10,48,42,hearth,2)
        poly(p,hot,(8,49),(9,29+i),(17,34-i*2),(24,17+i*3),(27,27),(34+i*2,9+i*2),
             (44,31),(49,21-i*4),(55,32),(55,48),(36,52),(18,51))
        poly(p,core,(11,47),(17,29+i*4),(23,34),(32+i*3,17),(39,37-i*3),(48,27+i*5),
             (52,47),(29,52))
        poly(p,CREAM,(20,45),(26,35),(30,40),(34-i*2,28+i*3),(42,45),(34,48))
        for x in (11,24,39,50):
            p.rect(x,47,7,6,INK,1)
            p.rect(x+1,47,4,2,hot)
        for x in (12,43):
            p.rect(x,15+i*4,3,3,core)
        return
    if k==47:
        p.plate(0,0,64,64,0x472219)
        for x in range(0,63,13):
            p.rect(x,8,7,47,0xf2742d if s!=2 else 0x31a9cb)
            p.rect(x+1,28,5,24,0xffdf83 if s!=2 else 0xaaedff)
            p.rect(x+7,2,5,61,INK)
        return
    if k==38:
        p.plate(0,0,64,64,(0x405053,0x1b3d66,0x3e2e5b)[s],3)
        p.rect(5,7,54,49,INK,4)
        poly(p,0xf5ab33,(11,44),(15,26),(24,32),(34,11),(42,28),(51,24),(49,47),(31,54))
        poly(p,CREAM,(22,43),(30,28),(34,38),(43,32),(39,48),(28,50))
        poly(p,INK,(9,48),(22,38),(30,44),(39,41),(53,49),(53,54),(9,54))
        return
    if k==39:
        p.plate(0,0,64,64,INK)
        for i in range(-4,5):
            a=i*.225
            u,v=round(31+29*sin(a)),round(47-41*cos(a))
            p.rect(u-1,v-1,4,8,(0xc06247 if i<0 else 0xe9cc8d if i==0 else 0x69c78c))
        p.disk(32,43,12,0x514637)
        return
    if k==40:
        base=(0xd9502f,0xf5b922,0x39ccbc)[s]
        p.plate(0,0,64,64,base,6)
        for i in range(6,63,12):p.rect(i,7,4,50,shift(base,-31))
        p.rect(5,6,54,6,shift(base,36))
        p.rect(5,53,54,6,shift(base,-39))
        return
    if k==43:
        p.plate(0,0,64,64,0x140f13)
        for i in range(8,63,13):
            p.rect(i,8,6,48,0x473431)
            p.rect(i+1,36,4,16,0xbb5727)
        return
    if k in (29,30,31):
        goggles(p,k)
        return
    if k==32:
        denim(p)
        return
    if k==33:
        p.plate(0,0,64,64,0xecad34)
        for i in range(3):banana(p,11+i*20,20+(i%2)*18)
        return
    if k in (34,35):
        power_arrow(p,k==35)
        return
    if k in (18,19,20,21):
        counter(p,k,s)
        return
    p.plate(0,0,64,64,(0x183036,0x173b58,0x351e46)[s],4)
    if k==22:
        p.disk(32,32,31,INK)
        p.disk(32,32,28,0xab191a,True)
        p.disk(32,31,24,0xdd3426,True)
        p.rect(18,13,22,4,0xff9284,2)
        edge(p,CREAM,(20,25),(26,23),(33,29),(39,22),(45,25),(38,34),(44,40),(39,45),(33,39),(26,45),(20,41),(27,34))
        return
    if k==23:
        for i in range(4):
            a=pi*(1-i/3)*.65+pi*.175
            x,y=round(31-23*cos(a)),round(33-22*sin(a))
            p.disk(x,y,4,(SEA,CREAM,SUN,RED)[i])
        p.disk(32,36,13,0x506075,True)
        return
    for x in range(4,61,7):
        p.line(x,4,x,60,(0x1a4046,0x214866,0x4b2d62)[s])
        p.line(4,x,60,x,(0x1a4046,0x214866,0x4b2d62)[s])
    if k in (3,5,7,8,9,10,11):diagram(p,k,s)
    elif s==0:station(p,k)
    elif s==1:crew(p,k)
    elif k in (1,4,6,7,9,11,16,26,28):spy(p,k)
    elif k in (2,8,27):tower(p,k)
    else:inventor(p,k)
    ink=(0xe6bf7d,0xfbc443,0x47e3c3)[s]
    for i in range(2):
        p.rect(3,2+i*59,58,1,ink);p.rect(2+i*59,3,1,58,ink)
        for j in range(2):
            p.screw(5+53*i,5+53*j)


def sheet(series):
    p=Sprite(512,512,INK)
    style=list(FINISHES).index(series)
    for k in range(48):
        cell=Sprite(64,64,INK)
        sticker(cell,k,style)
        p.paste(cell,k%8*64,k//8*64)
    return p
