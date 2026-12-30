"""Original service drawings on squared paper.

A stamp is 56 by 52 UI pixels. The two halves of the plate show the same
hardware at rest and with the working path highlighted. The UI takes its
reading from StationMenu; nothing here predicts motion, aim or a target.
"""
from math import cos, sin, pi
from pixels import Sprite

INK, LINE, HATCH = 0x2F403E, 0x577570, 0x92A49A
SHEET, ERASE, MATTE = 0xEFE7CE, 0xF9F1D9, 0xCDCCB5
RED, LAMP, COIL, FLOW = 0xA13F2A, 0xE08E30, 0xB9753E, 0x28746D
NAMES=(
    "trip","beam","watch","geophone","bell",
    "horn","lens","periscope","moth","dispatch",
    "sequencer","snare","sentry","diffuser","escape",
    "blower","duct","damper","grille","lancer",
    "ratchet","dummy","squall","torchjet","railgun",
)


def line(p,pts,c=INK):
    for (x,y),(u,v) in zip(pts,pts[1:]):
        p.line(x,y,u,v,c)


def box(p,x,y,w,h,body=MATTE,cut=0):
    p.rect(x,y,w,h,INK,cut)
    p.rect(x+1,y+1,w-2,h-2,body,max(0,cut-1))


def bearing(p,x,y,r=3,body=ERASE):
    p.disk(x,y,r,INK)
    p.disk(x,y,r-1,body)
    if r>=3:p.disk(x,y,1,LINE)


def arc(p,x,y,rx,ry,start,end,c=INK):
    n=max(6,int((end-start)/6))
    points=[]
    for j in range(n+1):
        a=(start+(end-start)*j/n)*pi/180
        points.append((x+round(rx*cos(a)),y+round(ry*sin(a))))
    line(p,points,c)


def arrow(p,x,y,u,v,c=RED):
    p.line(x,y,u,v,c)
    dx,dy=u-x,v-y
    size=max(1,(dx*dx+dy*dy)**.5)
    a,b=round(4*dx/size),round(4*dy/size)
    for k in (-1,1):
        p.line(u,v,u-a+k*round(b/2),v-b-k*round(a/2),c)


def ground(p,x=6,w=44,y=39):
    p.rect(x,y,w,1,INK)
    for a in range(x+2,x+w,4):p.line(a,y+1,a-2,y+3,HATCH)


def post(p,x=8,y=10,h=32):
    p.rect(x,y,1,h,INK)
    for a in range(y+1,y+h-1,4):p.line(x-1,a,x-3,a+2,HATCH)


def rays(p,x,y,d,c):
    for r in d:arc(p,x,y,r,r,-46,46,c)


def shell(p):
    p.rect(0,0,56,52,0x897F62)
    p.rect(1,1,54,50,SHEET)
    for x in range(5,55,5):p.rect(x,2,1,48,0xDEDCC4)
    for y in range(5,50,5):p.rect(2,y,52,1,0xDADDC4)
    for x in (4,51):
        p.rect(x-1,4,3,1,LINE);p.rect(x,3,1,3,LINE)
    p.rect(4,47,19,1,LINE)
    for x in (4,10,16,22):p.rect(x,45,1,3,LINE)
    p.rect(43,46,8,2,COIL)


def sensor(p,n,live):
    sig=RED if live else LINE
    ray=RED if live else HATCH
    if n=='trip':
        post(p)
        box(p,9,13,16,21,MATTE,2)
        box(p,11,15,12,17,ERASE)
        p.rect(11,28,5,1,sig);p.rect(11,21,5,1,sig)
        p.line(16,28,20,20,sig)
        bearing(p,16,28,2)
        p.rect(21,19,6,3,INK)
        line(p,[(17,12),(30,12),(34,21),(34,27)],INK)
        bearing(p,34,27,3,COIL)
        box(p,38,10,9,31,ERASE)
        p.rect(40,12,1,27,LINE)
        for y in (16,34):p.rect(43,y,2,2,LINE)
        arrow(p,45,8,30,8,sig)
        arrow(p,14,39,33,39,sig)
    elif n=='beam':
        post(p)
        box(p,9,16,12,19,MATTE,1)
        box(p,14,18,8,7,ERASE,1);box(p,14,26,8,7,ERASE,1)
        p.rect(20,19,3,5,sig);p.rect(20,27,3,5,sig)
        p.rect(46,12,2,26,INK)
        for y in range(14,39,4):p.line(48,y,50,y-2,LINE)
        line(p,[(42,19),(45,19),(45,31),(42,31)],INK)
        arrow(p,24,21,42,21,ray);arrow(p,42,29,24,29,ray)
        p.rect(42,21,1,9,ray)
        p.rect(26,39,17,1,LINE)
        for x in (26,42):p.rect(x,37,1,5,LINE)
    elif n=='watch':
        post(p)
        box(p,9,16,8,20)
        box(p,11,18,11,16,ERASE,2)
        bearing(p,21,26,7,MATTE)
        bearing(p,22,26,4,FLOW)
        p.dot(22,25,ERASE)
        p.line(26,22,44,10,ray);p.line(26,30,44,42,ray)
        for r in (15,23):arc(p,22,26,r,r,-32,32,ray)
        for x in range(28,47,3):p.dot(x,26,LINE)
    elif n=='geophone':
        ground(p)
        for x in (8,39):box(p,x,31,9,8,ERASE,1)
        box(p,12,18,31,18,MATTE,3)
        box(p,15,21,25,12,ERASE)
        line(p,[(16,27),(20,27),(22,24),(24,30),(27,22),(29,31),(32,24),(34,27),(38,27)],sig)
        for x in (18,36):
            p.rect(x,35,3,4,INK)
            p.rect(x+1,36,1,3,COIL)
        for x in (11,43):
            for r in (4,7):arc(p,x,19,r,r,220,318,ray)
    elif n=='bell':
        post(p)
        box(p,9,11,20,5,ERASE,1)
        p.rect(24,16,4,4,INK)
        line(p,[(16,30),(19,27),(20,20),(23,18),(29,18),(32,20),(33,27),(36,30)])
        for y in range(20,30):
            k=5+(y>=24)+(y>=27)+(y>=29)
            p.rect(26-k,y,2*k+1,1,0xE6C286)
            p.dot(26-k,y,INK);p.dot(26+k,y,INK)
        box(p,15,30,23,4,COIL,1)
        p.rect(25,34,2,3,INK);bearing(p,26,37,3,COIL)
        line(p,[(11,35),(11,24),(15,24)],INK);bearing(p,15,24,2,sig)
        rays(p,32,25,(8,13,17),ray)
    elif n=='horn':
        post(p)
        box(p,9,21,10,9,ERASE,2)
        for x in range(18,34):
            r=3+round(((x-18)/15)**1.5*8)
            p.rect(x,25-r,1,2*r+1,MATTE)
            p.dot(x,25-r,INK);p.dot(x,25+r,INK)
        p.line(19,24,33,19,ERASE)
        p.line(19,26,33,31,LINE)
        box(p,33,12,4,27,COIL,1)
        box(p,18,35,11,4,ERASE)
        p.line(23,35,23,30,INK);bearing(p,23,31,2,COIL)
        rays(p,35,25,(6,10,15),ray)
    elif n in ('lens','periscope'):
        post(p)
        line(p,[(9,31),(21,31),(21,28)],INK)
        line(p,[(9,35),(24,35),(24,28)],INK)
        p.rect(9,32,14,2,MATTE)
        if n=='periscope':
            box(p,10,36,18,5,ERASE,1)
            p.rect(16,34,5,3,LINE)
            arc(p,21,30,16,11,8,93,sig);arrow(p,37,32,38,28,sig)
        bearing(p,22,30,4,COIL)
        box(p,14,15,19,13,MATTE,2)
        box(p,12,13,24,4,ERASE,1)
        box(p,31,17,6,9,INK)
        box(p,36,15,4,13,FLOW)
        for x in (17,20,23):p.rect(x,21,1,4,LINE)
        line(p,[(50,13),(41,19),(41,24),(50,30)],ray)
        p.rect(16,18,5,2,sig)
    elif n=='moth':
        box(p,16,17,21,22,MATTE,3)
        box(p,20,20,13,11,ERASE,1)
        bearing(p,26,25,4,sig)
        for x in range(20,33,3):p.rect(x,33,1,3,LINE)
        box(p,21,39,11,3,COIL)
        p.rect(29,8,2,9,INK);bearing(p,30,9,2,sig)
        rays(p,30,13,(5,9),ray)
        line(p,[(11,19),(8,19),(8,34),(11,34)],LINE)
    elif n=='dispatch':
        ground(p)
        box(p,13,31,31,8,MATTE,2)
        box(p,16,33,10,4,INK)
        p.rect(17,34,8,2,FLOW)
        for x in (31,35,39):bearing(p,x,35,2,sig if x==31 else ERASE)
        for x in (20,36):p.line(x,31,28,12,INK)
        line(p,[(21,28),(31,20),(25,20),(34,28),(21,28)],LINE)
        p.rect(27,8,3,9,INK);bearing(p,28,12,3,COIL)
        rays(p,28,15,(8,13),ray)
        for r in (8,13):arc(p,28,15,r,r,137,223,ray)


def mechanism(p,n,live):
    ray=RED if live else HATCH
    if n=='sequencer':
        box(p,12,14,32,24,ERASE,2)
        box(p,17,20,10,13,COIL,2)
        for x in (19,21,23,25):p.rect(x,21,1,11,0x764226)
        for a,b in ((5,17),(39,50)):
            for y in (20,30):p.rect(a,y,b-a,1,ray);bearing(p,a if a==5 else 50,y,2)
        p.line(30,18,30,34,INK)
        line(p,[(39,20),(34,20),(34,18)],INK)
        line(p,[(39,30),(34,30),(34,32)],INK)
        line(p,[(34,31),(31,22)],RED)
        bearing(p,34,31,2)
        arrow(p,27,38,27,44,ray)
        arrow(p,27,7,27,13,ray)
    elif n=='snare':
        ground(p)
        box(p,10,33,36,6,MATTE,1)
        for i in range(2):arc(p,28,23,16-i,10-i,0,360,COIL if i else INK)
        line(p,[(17,30),(17,34),(39,34),(39,30)],INK)
        for x in (16,39):bearing(p,x,34,3,COIL)
        for x in (8,47):arrow(p,x,32,x,18,ray)
        arrow(p,28,8,28,19,ray)
    elif n=='sentry':
        post(p)
        box(p,9,18,19,17,MATTE,2)
        box(p,12,10,12,9,ERASE)
        for x in (15,20):bearing(p,x,14,3,ERASE)
        box(p,24,21,11,9,ERASE,1)
        p.rect(31,20,3,11,LINE)
        line(p,[(12,25),(14,22),(16,28),(18,22),(20,28),(22,25)],INK)
        bearing(p,41,25,4,ERASE);arrow(p,46,25,51,25,ray)
        p.line(30,35,45,35,ray)
    elif n=='diffuser':
        ground(p)
        box(p,13,14,24,24,ERASE,4)
        box(p,16,16,17,20,0xCCDBCA,2)
        for y in (20,24,28,32):p.rect(28,y,4,1,LINE)
        box(p,16,10,18,5,MATTE,2)
        box(p,23,6,5,5,COIL)
        box(p,10,35,30,4,MATTE,1)
        box(p,36,18,7,5,MATTE)
        bearing(p,40,30,5,COIL)
        for q in range(-2,3):p.line(44,20,50,20+3*q,ray)
    elif n=='escape':
        post(p)
        box(p,9,16,15,21,MATTE,1)
        box(p,11,19,10,15,ERASE,1)
        p.line(16,29,29,13,INK);p.line(17,30,30,14,INK)
        box(p,26,10,9,7,RED,2);bearing(p,16,29,4,COIL)
        arc(p,20,21,13,13,-12,56,ray)
        arrow(p,27,32,23,34,ray)
        box(p,38,12,9,28,ERASE)
        p.rect(40,14,1,24,HATCH)
        p.rect(37,25,5,4,INK)
    elif n=='blower':
        ground(p)
        box(p,8,15,14,20,MATTE,3)
        for y in range(18,34,4):p.rect(11,y,7,2,LINE)
        box(p,31,10,17,12,ERASE,1)
        box(p,45,8,5,16,MATTE)
        bearing(p,29,25,14,MATTE);bearing(p,29,25,11,ERASE)
        for j in range(6):
            a=pi*j/3
            x=29+round(7*cos(a));y=25+round(7*sin(a))
            u=29+round(8*cos(a+.45));v=25+round(8*sin(a+.45))
            line(p,[(29,25),(x,y),(u,v),(29,25)],FLOW)
        bearing(p,29,25,4,COIL)
        arrow(p,35,14,43,14,ray)
    elif n in ('duct','damper','grille'):
        box(p,6,14,43,23,ERASE,2)
        for x in (9,41):box(p,x,11,5,29,MATTE,1)
        for y in (16,21,29,34):
            p.rect(15,y,25,1,HATCH)
        if n=='damper':
            box(p,25,9,5,31,LINE)
            bearing(p,27,25,4,COIL)
            p.line(27,25,36,12,INK);p.line(28,25,37,12,INK)
            box(p,32,9,9,6,COIL,2)
        elif n=='grille':
            for j in range(4):box(p,19+j*5,13,3,24,MATTE)
            for x in (21,34):
                for y in (14,35):p.dot(x,y,INK)
        else:
            for x in range(17,38,3):p.line(x,32,x+2,30,HATCH)
        for x in (6,34):arrow(p,x,25,x+13,25,ray)

def turret(p,n,live):
    sig=RED if live else LINE
    ground(p)
    box(p,9,35,28,5,MATTE,1)
    box(p,13,28,20,8,ERASE,1)
    box(p,16,30,13,4,COIL)
    for x in range(18,30,3):p.rect(x,30,1,4,INK)
    for x in (11,34):p.rect(x,37,2,1,INK)
    # The curved arrow is the field of traverse, not a dot representing a target.
    arc(p,25,24,24,18,-54,44,sig)
    line(p,[(40,9),(43,9),(43,12)],sig)
    if n=='squall':
        box(p,8,14,26,16,MATTE,3)
        box(p,6,16,4,12,LINE)
        for y in (17,21,25):p.rect(13,y,8,2,INK)
        box(p,25,12,11,20,ERASE,2)
        for y in range(15,30,4):
            p.line(26,y,34,y+1,INK)
            p.line(26,y+1,34,y+2,LINE)
        for y in (18,23,28):arrow(p,38,y,44,y-1,sig)
        return
    if n=='railgun':
        for y in (15,23):
            box(p,18,y,27,5,MATTE,1)
            for x in range(22,39,4):box(p,x,y-1,4,7,COIL)
        p.rect(20,21,23,1,sig)
        box(p,8,13,14,17,ERASE,3)
        for x in range(11,20,4):p.rect(x,17,2,9,FLOW)
    elif n=='torchjet':
        box(p,10,16,19,14,MATTE,2)
        box(p,8,11,9,20,ERASE,3)
        p.rect(9,17,7,4,RED);p.rect(10,12,5,2,LINE)
        box(p,27,18,11,8,COIL)
        p.rect(31,17,2,10,INK)
        line(p,[(38,25),(41,24),(41,22),(45,20),(43,18),(42,20),(40,18),(38,15),(38,23)],RED)
        bearing(p,20,24,3,COIL)
    else:
        for y in ((14,23) if n=='ratchet' else (18,)):
            box(p,27,y,15,6,ERASE,1)
            box(p,36,y-1,6,8,MATTE,1)
            p.rect(28,y+2,8,1,LINE)
        box(p,9,13,20,17,MATTE,3)
        box(p,15,10,10,4,ERASE)
        bearing(p,23,21,5,ERASE)
        box(p,10,19,6,8,COIL,1)
        p.rect(12,21,2,4,LINE)
        if n=='dummy':
            line(p,[(14,15),(12,12),(15,10),(12,8),(10,10)],INK)
            line(p,[(40,23),(42,23),(41,20),(44,18),(42,17),(44,14)],LINE)
            box(p,43,9,8,6,RED,1)
        elif n=='lancer':
            p.rect(30,26,5,2,INK)
            p.line(30,26,26,29,INK)
        else:
            for x in (16,20,24):p.rect(x,27,2,2,COIL)


def sheet():
    plate=Sprite(560,260)
    for state in (0,1):
        for i,name in enumerate(NAMES):
            p=Sprite(56,52)
            shell(p)
            paint=sensor if i<10 else mechanism if i<19 else turret
            paint(p,name,state==1)
            plate.paste(p,56*(i%5+state*5),52*(i//5))
    return plate
