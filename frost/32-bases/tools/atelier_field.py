"""Stamped route cards, film gate and acoustic laboratory keys.
This sheet only ships with the optional exhibition world."""
from pixels import Sprite,grain,shift
from pathlib import Path
from math import cos,sin,pi
def plate():
    p=Sprite(256,256)
    dark=0x111f25; brass=0xb48c53; light=0xf5df9e; steel=0x8caaa8; teal=0x285356
    def screw(x,y):
        p.disk(x,y,2.4,0x151b1c)
        p.disk(x,y,1.8,brass,True)
        p.line(x-1,y+1,x+1,y-1,0x313a39)
    p.rect(0,0,168,112,0x180f0e,7)
    p.plate(1,1,166,110,brass,6)
    p.plate(3,3,162,106,0x192f35,6)
    p.plate(5,5,158,102,0x193539,4)
    for x in (4,163):
        for y in (5,106):screw(x,y)
        for h in (17,76):
            p.plate(x-3,h,7,18,dark,2);p.plate(x-2,h,5,17,steel,2)
            for y in range(h+3,h+15,3):p.rect(x-1,y,3,1,0x455657)
    p.rect(13,2,142,1,light)
    for i,c in enumerate((0x304a4c,0x286660,0x9c442a,0xecc064,0x704966,0x12262d)):
        x=0 if i%2==0 else 88;y=114+i//2*22
        p.rect(x,y,86,21,0x0b1417,3)
        p.plate(x+1,y+1,84,19,0x364243,2,.48)
        p.plate(x+2,y+2,82,16,c,2,.3)
        p.rect(x+5,y+2,73,1,shift(c,42))
        for t in (x+2,x+82):p.rect(t,y+6,2,7,shift(c,-17))
    # Three slotted paper inserts, each retained by a bent right-hand clip.
    for j,c in enumerate((0xe9dfbd,0x963c28,0xffd57f)):
        y=181+25*j
        p.rect(0,y,128,24,0x0f1717,2)
        p.plate(1,y+1,126,22,0x7d6a53,2)
        p.rect(2,y+2,124,20,c,1)
        for u in range(3,125):
            for v in range(3,21):p.dot(u,y+v,shift(c,grain(u,v)*.41))
        p.rect(3,y+2,122,1,shift(c,17))
        p.rect(3,y+21,122,1,shift(c,-32))
        p.rect(3,y+3,122,1,shift(c,13))
        for x in (2,122):
            p.rect(x,y+7,4,10,0x754d37)
            p.plate(x,y+6,4,10,brass,1)
            p.rect(x+1,y+8,1,6,light)
    # Right-hand band of the sheet carries the transport, led and spool parts.
    p.rect(170,0,86,54,0x112224,3)
    p.plate(171,1,84,52,0x614d39,2)
    p.plate(172,2,82,50,0x13292d,2)
    for y in (3,47):
        for x in range(175,251,8):p.rect(x,y,5,4,0x729491,1)
    for i,c in enumerate((0x17292c,0x9ce1b6,0xffc550,0xe56946)):
        x=178+i*18
        p.disk(x,63,7.8,dark)
        p.disk(x,63,6.7,steel,True)
        p.disk(x,63,5.2,dark)
        p.disk(x,63,4,c,True)
        p.rect(x-2,60,3,1,0xadcdc4 if i==0 else 0xfffadc)
    for x in (196,236):
        p.disk(x,94,18.86,dark)
        p.disk(x,94,17.41,brass if x==196 else steel,True)
        p.disk(x,94,15.77,0x485d5d,True)
        p.disk(x,94,14.73,0x92a6a1,True)
        for j in range(5):
            a=2*pi*j/5-.42
            p.disk(x+9*cos(a),94+9*sin(a),4.61,dark)
        p.disk(x,94,4,0x302d28)
        p.disk(x,94,3,brass,True)
        p.rect(x-1,93,3,3,0x313b3d)
    # Voice coil and speaker grille. No generic system or app symbols.
    p.plate(177,115,78,33,dark,4)
    for x in range(180,254,3):
        p.rect(x,120,1,24,0x576b67)
        p.rect(x,120,1,1,steel)
    for x in (190,242):
        p.disk(x,131,12,dark);p.disk(x,131,11,0x677a7c,True)
        p.disk(x,131,9,0x101d20);p.disk(x,131,7,0x354549,True);p.disk(x,131,4,0xc1894f,True)
    p.plate(177,151,78,26,0x183332,2)
    for x in range(182,251,3):
        h=5+int(abs(sin(x*.116))*12+grain(x,6)*.3)
        for y in range(h//2):p.rect(x,171-2*y,2,1,0xd66a48 if y>6 else 0xe7bd68 if y>4 else 0x7ca595)
    for j in range(3):
        x=132+j*41
        c=(0x40877b,0x456789,0x724d82)[j]
        p.plate(x,181,40,40,0x101718,6)
        p.plate(x+1,182,38,38,0x9e8d70,4)
        p.plate(x+2,183,36,36,c,3)
        p.plate(x+4,185,32,32,shift(c,-32),2)
        for u in range(x+6,x+35,5):p.rect(u,187,1,26,shift(c,-25))
        for y in range(187,215,5):p.rect(x+6,y,28,1,shift(c,-20))
    p.plate(135,226,116,29,0x0c191d,3)
    p.rect(136,228,114,11,0x143037)
    p.rect(136,240,114,12,0x101e23)
    p.rect(141,229,103,1,0x294345)
    p.png(Path(__file__).resolve().parents[1]/'checks/field14/resources/assets/frostbases_field/textures/gui/street17.png')
if __name__=='__main__':plate()
