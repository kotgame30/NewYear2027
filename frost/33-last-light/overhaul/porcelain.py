"""D03 procedural pixel materials in the authored UV islands (4x4 and 8x8).
Leaf veins, crazed clay, leading and snow collect on the actual mesh.
No image source or dependence on a private texture pack.
"""
import numpy as np
from random import Random
import zlib,struct,binascii

def png(rgb):
    h,w,_=rgb.shape
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return (b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))+
        chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in rgb),9))+chunk(b'IEND',b''))

snow='7291b5 f5ffff'
rime='437798 c1ebff'
ochre='704428 fce2a4'
bark='261d2a 764b3b'
grain='392333 9e6d51'
pots=['6e302b ca7854','481d27 9e4932',bark,grain,'140f1b 483343',
      '62432e deb675','16363f 44877d',snow,rime,'83422d f6ab65',
      '382232 957141','190f1a 4f2c37','a1402e e78b5e','502633 b5593d',
      '462934 ad704e',ochre]
sprigs=[bark,grain,'211823 574046','142930 39504b','18343a 526851',
        '244448 798856','40584b 96a570',snow,'532e26 af6f39',ochre,'1c111e 54252a','85482b f9be78',
        '355771 84b3b6','456b82 a9d5d5','4f879b c5f2f8','91b8cb eaffff']
feathers=['661324 ce4b37','82122a ec5935','982338 ff8849','481a32 ac3645','31192e 783543',
          '251831 5f3446','9e471f eb9044','ae5520 ffb14f','693022 d2783f','341b28 855143',
          '251f31 61445b','503135 a88367','96512e e2a45e','bb8948 ffe7a1','0b0e1e 312c3b','b3d5ed f9ffff']

def color(s):return np.array(list(bytes.fromhex(s)),dtype=float)
def ramp(s,t):
    lo,hi=map(color,s.split())
    return lo+(hi-lo)*min(1.16,max(-.19,t))

def almanac(kind):
    n=8 if kind==2 else 4
    size=32 if kind==2 else 48
    palette=[sprigs,pots,feathers*4][kind]
    a=np.empty((n*size,n*size,3),np.uint8)
    rnd=Random(31109+986*kind)
    for i,swatch in enumerate(palette):
        f=np.array([[rnd.uniform(-1,1) for _ in range(size)] for _ in range(size)])
        def noise(w,h):
            return np.array([[rnd.uniform(-1,1) for _ in range(size//w)] for _ in range(size//h)]).repeat(h,0).repeat(w,1)
        m,b,l=noise(2,2),noise(4,4),noise(2,size//2)
        for y in range(size):
            for x in range(size):
                u=x/size;v=y/size
                edge=min(x,y,size-1-x,size-1-y)
                small,med,large,vertical=f[y,x],m[y,x],b[y,x],l[y,x]
                g=.54+.085*small+.11*med+.073*large+.24*(.5-v)
                frost=0
                if kind==2:
                    # Each wing panel has a thin perimeter of lead and two facets.
                    g+=.126*(x>y+1)-.127*(x+3<y)+.091*(x+y<size-2)
                    if i<48:
                        if edge<=1:g=-.39
                        elif edge==2:g=.92 if x<4 or y<4 else .06
                        if x+y in (15,16,19) and edge>3:g+=.343
                        if x==y and 5<y<size-6:g+=.208
                    if 16<=i<48:
                        line=size-3-(x//5)%3-round(1.2*large)
                        if i>=32:line-=2
                        frost=.99 if y>=line else .51 if y==line-1 else .141 if y==line-2 else 0
                    if i<6 and (x==3 or y==3) and small>.15:frost=.65
                elif swatch in (bark,grain) or kind==1 and i in (4,10,14) or kind==0 and i==2:
                    g+=.15*vertical+.061*large
                    ring=(x+round(1.1*large)+int(y/14))%9
                    g-=.315*(ring==0)+.095*(ring==1)
                    g+=.184*(ring==8)+.153*(med>.81)
                    if large<-.6 and y%14<2:g-=.229
                elif kind==1 and i in (0,1,12,13):
                    # A turned red body with matte chips and a darker kiln band.
                    g+=.091*vertical+.136*large+.026*(y%2)-.051*(y%8==0)
                    if y in [4,5,39]:g+=.179
                    if y in [7,41]:g-=.195
                    if med>.65 and large<-.2:g-=.255
                    if (x+y//7)%19==0 and large<.09 and y<32:g-=.29
                    if (y<5 and large>.02) or (y<9 and med>.47 and large>.46):frost=.25+.124*small
                elif kind==0 and 3<=i<=6:
                    # Veined fir sprays and frost on the upturned tips.
                    d=abs(x-23)
                    g+=.14*(d<2)-.131*(d==3)+.081*vertical
                    g+=.164*((y+d//2)%12<2)-.136*((y+d//2)%12 in (2,3))
                    if y<4+large*3 or (y<10 and med>.69):frost=.52 if i<5 else .84
                elif kind==0 and i>=12:
                    # Wavy pressed border with three engraved diamonds on the jaws.
                    g+=.11*(x>=y)-.232*(y>41)+.215*(y<8)
                    if (x+y)%27 in (4,5,8):g+=.29
                    if y<4+round(large*1.1) or y>=45:frost=.87
                    if i in (12,13):
                        r=abs((x%16)-8)+abs(y-23)*.62
                        if 6.24<r<8.5:frost=.846
                        if r<6.24:g-=.073
                        if r<2.1:frost=.75
                elif swatch in (snow,rime):
                    g+=.133+.135*(small>.53)+.084*(y%10==0)
                    if (x+y)%13<2 and med>0:g+=.22
                else:
                    g+=.156*vertical+.189*(y%11==1)-.216*(y%11==2)
                    if (x+y)%34<3:g+=.217
                    if edge<3:g-=.186
                result=ramp(swatch,g)
                if frost:result=result*(1-frost)+frost*ramp(snow,.686+.164*small+.096*med)
                a[(i//n)*size+y,(i%n)*size+x]=np.clip(result,0,255)
    return png(a)

def build(dst):
    for i,key in enumerate(('sprigs','terracotta','crossbill')):
        (dst/(key+'.png')).write_bytes(almanac(i))
