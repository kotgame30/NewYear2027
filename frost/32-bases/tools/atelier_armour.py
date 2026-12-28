"""Bracing, fracture, and the exposed cross-sections at the range.

The front of a panel stays at or behind z=11, and the sound outer face
of camouflage cladding keeps the very same spruce-plank texture as a
normal wall. No ownership, tier, thickness or resistance changes here.
"""
from make_power import ART,write
from pixels import Sprite,grain,shift,mix
from math import hypot,sin
from make_fort import MATERIALS,BLOCKS

def bolt(p,x,y,base=0xa7abaf):
    p.disk(x,y,3,0x293030)
    p.disk(x,y,2,base,True)
    p.line(x-1,y+1,x+1,y-1,0x31383d)
    p.dot(x-1,y-1,0xf1efd9)

def timber(p,k):
    for j in range(4):
        y=j*16
        c=(0x98603f,0x7d5033,0x855536,0x986448)[j]
        if k=='cladding':c=shift(c,-7)
        p.plate(0,y,64,16,c,0,1.3)
        for x in range(64):
            for i in range(2,14):
                f=grain((x+30*i)//8,6*j+i)+(1 if i%4==0 else -.42)*grain(x//5,4+j)
                p.dot(x,y+i,shift(c,grain(x,i)*.6+f*1.29))
        pos=((j*19+34)%43)+9
        for u in range(-10,11):
            a=abs(u)
            y1=y+7+round(max(0,8-a)*.44)
            p.dot(pos+u,y1,shift(c,-19));p.dot(pos+u,2*y+14-y1,shift(c,-10))
        p.disk(pos,y+7,2,shift(c,-15));p.rect(pos-2,y+7,6,1,shift(c,-33))
    if k=='timber':
        for x in (4,52):
            p.rect(x-1,0,10,64,0x392d29)
            p.plate(x,0,8,64,0x545458)
            p.rect(x+2,1,1,62,0x88816e)
            for y in (8,24,40,56):bolt(p,x+4,y,0x9b947c)
    else:
        for y in (8,46):
            p.plate(0,y,64,9,0x515459)
            for x in (10,53):bolt(p,x,y+4,0xaca38d)

def masonry(p):
    for j in range(4):
        for i in range(-1,2):
            x,y=i*32+16*(j%2),16*j
            col=shift(0x807c70,grain((i+3)%2,2*j+1)*1.8)
            p.plate(x+1,y,31,15,col,2,1.38)
            for a in range(28):
                for b in range(11):
                    if grain(a//2+i,(b+j*20)//2)>6:p.dot(x+a+2,y+b+2,shift(col,-12+grain(b,a)))
    for y in (27,):
        p.plate(0,y,64,10,0x534f4c,0,.5)
        p.plate(4,y+2,56,6,0x72685f)
        for x in (9,54):bolt(p,x,y+5,0xb48c63)

def pour(p):
    base=0xa5a39a
    p.plate(0,0,64,64,base,1,1.33)
    for x in range(2,62):
        for y in range(2,62):
            v=grain(x,y)+.66*grain(x//5,y//7)+.4*grain(x//2,y//3)
            if x%16 in (0,15):v+=4 if x%16==0 else -6
            if (grain(x*13,y*11)>7 and grain(y,x)>4):v-=17
            p.dot(x,y,shift(base,v))
    for x in (9,54):
        for y in (10,53):
            p.disk(x,y,4,0x989589);p.disk(x,y+1,3,0xbdb9ad)
            p.disk(x,y,3,0x736f66);p.disk(x,y,2,0x55514b)
            p.dot(x,y+1,0x89857e)
    for j in (20,24,28):p.rect(j,55,2,4,0x939184)

def plating(p,k):
    if k=='blast_panel':
        p.plate(0,0,64,64,0x41494f,2)
        p.plate(3,3,58,58,0x5c7078,5)
        for y in (10,42):
            p.plate(1,y,62,12,0x202530)
            p.stripes(2,y+2,60,8,0xe39c2f,9)
        for x in (6,57):
            for y in (6,32,57):bolt(p,x,y)
        for x in (17,29,41):p.plate(x,27,6,10,0x2d3f47,1)
    elif k=='steel':
        p.plate(0,0,64,64,0x42545e,2,.61)
        p.plate(4,4,56,56,0x72828c,5,.9)
        p.plate(9,8,46,48,0x61747d,6,.82)
        for y in (8,55):
            for x in (8,55):bolt(p,x,y,0x9eafb7)
        for x in (15,23,31,39,47):
            p.plate(x-1,13,5,38,0x475c67,2,.57)
            p.rect(x,16,2,32,0x455b67)
        for j in range(9):
            c=grain(j,9)*2
            p.rect(2+7*j,2,4,1,shift(0x9ba5a2,c))
            p.rect(3+7*j,60,4,1,shift(0x49555a,c))
    else:
        p.plate(0,0,64,64,0x233541,1)
        p.plate(3,3,58,58,0x515960,7)
        p.plate(7,7,50,50,0x212e36,3)
        for y in range(9,55):
            for x in range(9,55):
                f=(x+y)%8
                n=(x-y)%8
                v=12*(n in (1,2)) if f<4 else 19*(f==6)
                p.dot(x,y,shift(0x2e414a,v+grain(x//3,y)*.55))
        for x in (6,57):
            for y in (6,57):
                p.plate(x-5,y-5,11,11,0xac7748,2);bolt(p,x,y,0xeab368)
        for y in (4,56):p.plate(20,y,24,4,0x62a0a0)
    # A broken surface reveals raw stock. Leave sound faces clean.

def pane(p):
    for x in (0,60):p.plate(x,0,4,64,0x475f70)
    for y in (0,60):p.plate(0,y,64,4,0x56898e)
    for x in (4,54):
        for y in (4,54):
            p.plate(x,y,6,6,0x73999f,1);p.screw(x+3,y+3)
    for x,y,n in ((12,27,14),(18,29,5),(39,53,13),(39,47,3)):
        for t in range(n):
            p.dot(x+t,y-t,0xa0e0e0)
            if 1<t<n-3:p.dot(x+t+1,y-t,0x7fb5bc)

def baffle(p):
    for y in range(0,64,16):
        for x in range(0,64,16):
            p.plate(x,y,16,16,0x312f3c,1)
            p.plate(x+1,y+1,14,14,0x474552,1)
            p.plate(x+2,y+2,12,12,0x4f4d5c,1)
            p.plate(x+3,y+3,10,10,0x615e69,1)
            for u in range(5,12,2):
                for v in range(5,12,2):p.dot(x+u,y+v,0x464451)

def breach(p,k,j):
    # A single local tear, then a linked crack across the panel.
    # No burnt black discs on glass, wood or armour. Different stock
    # fails differently, and the shape grows from the first fracture.
    glass=k=='armour_glass'
    wood=k in ('timber','cladding')
    steel=k in ('steel','blast_panel','composite')
    x0,y0=[(29,35),(44,18)][j]
    shadow=(0x412b20 if wood else 0x5092a3 if glass else 0x282731)
    edge=0xf7ca88 if wood else 0xfff9ee if glass else 0xbfc6bf if steel else 0xeee2cf
    branches= [(-22,-9),(-7,22),(18,16),(15,-17)] if not j else [(14,-12),(-16,17),(-21,-2),(14,20)]
    for i,(dx,dy) in enumerate(branches):
        if wood:dx=int(dx*1.5);dy//=2
        if k=='baffle':dx=int(dx*.82);dy=int(dy*.82)
        x,y=x0,y0
        for q in range(1,6):
            a=x0+dx*q//5+round(grain(i*3+q,3)*.51)
            b=y0+dy*q//5+round(grain(q,i+5)*.49)
            if q<4:
                p.line(x,y+1,a,b+1,edge)
                if not glass:p.line(x+1,y,a+1,b,shadow)
            p.line(x,y,a,b,shadow)
            if q in (2,4) and (glass or i%2==0):
                p.line(a,b,a+(3 if i&1 else -4),b-7,edge if glass else shadow)
            x,y=a,b
    if glass:return
    for y in range(-8,9):
        for x in range(-10,11):
            r=hypot(x*(.62 if wood else 1),y*(1.9 if wood else 1))
            d=r+.16*grain(x0+x,y0+y)
            if d>7:continue
            base=shadow
            if d>5:base=edge if y>0 else 0x634d3a if wood else 0x687075
            elif d<4 and k=='concrete' and x in (-1,0):base=0x9a705b
            elif d<4 and k=='composite':base=0xaf7541 if y%3==0 else 0x263346
            elif d<4 and wood:base=0x33231c if y%2==0 else 0x684d3c
            elif d<4 and steel:base=0x151c24 if x+y>0 else 0x3e4c57
            elif d<5 and k=='baffle':base=0xb1a990
            p.dot(x+x0,y+y0,shift(base,grain(x,y)))

def tex(k,stage):
    p=Sprite(64,64,None if k=='armour_glass' else 0x292c31)
    if k in ('timber','cladding'):timber(p,k)
    elif k=='masonry':masonry(p)
    elif k=='concrete':pour(p)
    elif k=='armour_glass':pane(p)
    elif k=='baffle':baffle(p)
    else:plating(p,k)
    for j in range(stage):breach(p,k,j)
    p.png(ART/'textures/block/fort'/f'{k}_{stage}.png')

def panel(k,stage):
    # Span the front with a single UV field so neither the fracture
    # nor the punched screw heads jump between the changes of depth.
    name=k+'_'+str(stage)
    tex='frostbases:block/fort/'+name
    grain='minecraft:block/spruce_planks' if k=='cladding' and stage==0 else tex
    pieces=[]
    def add(x,y,z,X,Y,Z,back=False):
        assert 11<=z<Z<=16
        F={}
        for d in ('north','south','east','west','down','up'):
            if d=='south' and Z!=16:continue
            if d=='north' and back:continue
            a=dict(texture='#face' if d=='north' else '#stock')
            if d=='north':a['uv']=[16-X,16-Y,16-x,16-y]
            if d=='south':a['uv']=[x,16-Y,X,16-y]
            if ((d=='south' and Z==16) or (d=='east' and X==16) or (d=='west' and x==0)
                or (d=='up' and Y==16) or (d=='down' and y==0)):a['cullface']=d
            F[d]=a
        pieces.append(dict(zip(('from','to','faces'),([x,y,z],[X,Y,Z],F))))
    def front(x,y,X,Y,z,base):
        add(16-X,16-Y,z,16-x,16-y,base)
    if k=='cladding':
        # No raised detail visible outside. Straps run on the inside.
        add(0,0,11,16,16,15.51)
        pieces[0]['faces']['south']=dict(texture='#stock',uv=[0,0,16,16])
        for y in (2.12,11.75):add(0,y,15.5,16,y+2.01,16,True)
    elif k=='baffle':
        add(0,0,12.78,16,16,16)
        # Absorbers with alternating ridges and porous cloth ends.
        for j in range(4):
            for i in range(4):
                x,y=i*4,j*4
                front(x+.27,y+.27,x+3.73,y+3.73,11.06 if (i+j)%2 else 11.51,12.78)
    elif k=='blast_panel':
        add(0,0,12.46,16,16,16)
        front(.75,.75,15.25,15.25,11.93,12.46)
        for y in (2.5,10.5):front(.25,y,15.75,y+3,11,12.46)
        for x in (4.25,7.25,10.25):front(x,6.75,x+1.5,9.25,11.36,11.93)
        for x in (1,14):front(x,6.67,x+.94,9.33,11.31,11.93)
    elif k=='timber':
        add(0,0,11.64,16,16,16)
        for x in (1,13):
            front(x,0,x+2,16,11.22,11.64)
            for y in (1.42,5.42,9.42,13.42):front(x+.36,y,x+1.78,y+1.39,11,11.22)
    elif k=='masonry':
        add(0,0,11.78,16,16,16)
        front(0,6.75,16,9.25,11.17,11.78)
        for x in (1.17,12.6):front(x,7,x+2.05,9,11,11.17)
    elif k=='steel':
        add(0,0,12.42,16,16,16)
        front(1,1,15,15,11.82,12.42)
        for x in (3.5,5.5,7.5,9.5,11.5):front(x,3.25,x+1.25,12.75,11.11,11.82)
        for y in (1.26,13.12):
            for x in (1.26,13.12):front(x,y,x+1.62,y+1.62,11.45,11.82)
    elif k=='concrete':
        add(0,0,11.44,16,16,16)
        front(3.75,.65,12.25,15.35,11.14,11.44)
        for y in (1.21,12.04):
            for x in (1,12.31):front(x,y,x+2.69,y+2.69,11.04,11.44)
    elif k=='composite':
        add(0,0,12.02,16,16,16)
        front(.75,.75,15.25,15.25,11.73,12.02)
        front(1.75,1.75,14.25,14.25,11.43,11.73)
        for y in (.25,13):
            for x in (.25,13):front(x,y,x+2.75,y+2.75,11,12.02)
        for y in (1,14):front(5,y,11,y+1,11.18,11.73)
    else:raise KeyError(k)
    data=dict(parent='minecraft:block/block',textures=dict(face=grain,stock=tex,particle=tex),elements=pieces)
    write(ART/'models/block/fort'/(name+'_panel.json'),data)

def run():
    for k in MATERIALS:
        for i in range(3):
            tex(k,i)
            if k!='armour_glass':panel(k,i)

if __name__=='__main__':run()
