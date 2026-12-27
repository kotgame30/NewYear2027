"""An original 6×6 material library for the W11 UV layout.
The original north sheet stays intact on the greenhouse glazing and encounter reflectors.
"""
from facets import *

# Slate, kiln brick, three bark cuts, zinc, verdigris, copper, gold,
# frost, stained glass, winter leaves, canvas, iron and the furnace.
paint=[
 ('524f59','bbb6b1'),('302e38','696974'),('181826','494456'),('713832','ca6743'),
 ('382d33','91664b'),('513528','b57543'),('271f29','674637'),('393746','797079'),
 ('181a24','484450'),('204643','6c9883'),('68342b','d47a45'),('5b381d','dfa35e'),
 ('a96835','ffe5a0'),('bed3e5','fffef6'),('6a9cbb','deffff'),('7da6bf','e2f6ff'),
 ('457583','b0d5df'),('284970','82aeda'),('661933','ef6682'),('164b51','63ccb6'),
 ('482952','b882c2'),('bd6419','ffcc66'),('183638','56765a'),('436241','adc267'),
 ('654229','c49256'),('aa835c','ffeece'),('122d3b','365b5f'),('4b1626','a54a49'),
 ('1b1824','412934'),('101722','272736'),('cdf6ff','ffffff'),('fb952d','fffad4'),
 ('ba2c10','ffbb3c'),('0b1319','233c56'),('345070','d9faff'),('5a899c','caf6ff')]

def library():
    rng=np.random.default_rng(20261222)
    pix=np.zeros((768,768,4),np.uint8)
    y,x=np.mgrid[:128,:128]
    def noise(px,py):
        return rng.uniform(-1,1,(128//py,128//px)).repeat(py,axis=0).repeat(px,axis=1)
    def rgb(key):return np.array(list(bytes.fromhex(key)))
    for i,(lo,hi) in enumerate(paint):
        n1=noise(1,1);n2=noise(2,2);n4=noise(4,4);n8=noise(8,8)
        f=.49+.052*n1+.089*n2+.048*n4+.071*n8
        stain=0
        if i in (0,1,2,7,8,29):
            sx,sy=x%32,y%32
            f+=.055*noise(32,32)
            f+=.18*((sy==2)|(sx==2))-.25*((sy==0)|(sx==0))-.12*((sy==31)|(sx==31))
            nail=((sx-5)**2+(sy-5)**2<6)|((sx-27)**2+(sy-27)**2<6)
            f=np.where(nail,.57+.31*((sy-4)%22==0),f)
        elif i==3:
            sy=y%8;sx=(x+8*((y//8)%2))%16
            f+=noise(8,4)*.11+.17*(sy==1)-.25*(sy==7)
            f=np.where((sx==0)|(sy==0),.095+.05*n2,f)
        elif i in (4,5,6,28):
            # Long discontinuous grooves, end checks and short lateral scars.
            f+=.15*noise(4,32)+.096*noise(2,8)
            groove=(x+np.floor(noise(16,16)*2).astype(int)+(y//16)%2)%13
            f-=.24*(groove==0)+.16*((groove==1)&(n4<.1))
            f+=.24*(groove==12)
            f-=.16*((y%7==1)&(n4>.46))
            f+=.09*((x%2==0)&(n8<-.15))
        elif i in (9,10,11,12):
            sx=x%32;sy=y%32
            f+=.16*noise(8,16)+.055*noise(1,8)
            f+=.115*np.cos(y*.19)+.13*((sy==2)|(sx==2))-.27*((sy==1)|(sx==1))
            f+=.29*((sy==5)&(n4>.1))+.18*((sx==22)&(n8<0))
            stain=np.clip((n8+.6*n4+.33*n2-1.13)*1.4,0,.7) if i in (9,10) else 0
        elif i==13:
            f=.7+.067*n1+.11*n2+.074*n8+.13*(n2>.73)-.14*(n4<-.68)
        elif i in (14,15,16,17,18,19,20,21,34,35):
            line=(x+y)%37
            f=.41+.095*n2+.078*n4+.132*n8+.08*np.sin(.22*y)
            f+=.29*(line<5)+.22*(line==2)+.37*(line==8)
            f+=.35*((x-y)%61==4)
            f-=.16*((x%32==0)|(y%32==0))
        elif i in (22,23):
            f+=.2*((y+abs(x%16-8))%7==1)+.26*(x%16==8)
        elif i in (24,25,26,27):
            f+=.088*((x+y)%2==0)+.083*(x%4==0)-.12*(y%4==2)
        elif i in (30,31,32):
            f=.7+.1*n4+.14*n2+.16*np.cos(y*.19+x*.08)+.15*(n1>.72)
        a=rgb(lo)+(rgb(hi)-rgb(lo))*np.clip(f[...,None],0,1)
        if isinstance(stain,np.ndarray):
            a+=stain[...,None]*(np.array([63,116,102])-a)
        at=pix[i//6*128:i//6*128+128,i%6*128:i%6*128+128,:]
        at[:,:,:3]=np.clip(a,0,255)
        at[:,:,3]=0 if i==33 else 255
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',768,768,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in pix),9))+chunk(b'IEND',b'')

def putty():
    """Crushed stone, grout, old putty and bottle-glass chips for the soft-body UVs."""
    rng=np.random.default_rng(411)
    y,x=np.mgrid[:256,:256]
    def layer(dx,dy):
        return rng.uniform(-1,1,(256//dy,256//dx)).repeat(dy,axis=0).repeat(dx,axis=1)
    fine=layer(2,2)
    mid=layer(4,4)
    broad=layer(16,8)
    dust=layer(8,4)
    height=.45+.072*fine+.113*mid+.102*broad+.08*dust
    seam=(y+(x//16)*2+(mid*2).astype(int))%18
    height+=.073*(seam<3)-.103*(seam>16)
    height+=(.156*(mid>.55)-.12*(mid<-.7))*(abs(dust)>.71)
    pix=np.zeros((256,256,4),np.uint8)
    rgb=np.array([33,33,45])+(np.array([135,128,121])-np.array([33,33,45]))*height[...,None]
    chalk=(mid>.57)&(broad<-.36)
    rgb[chalk]=(rgb[chalk]*.86+np.array([50,42,29]))
    rgb[(dust>.85)&(mid>.62)]=[77,122,98]
    pix[:,:,:3]=np.clip(rgb,0,255)
    pix[:,:,3]=255
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',256,256,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in pix),9))+chunk(b'IEND',b'')

def halo():
    # The eyes shader adds RGB without alpha multiplication.
    y,x=(np.mgrid[:96,:96]-47.5)/47.5
    r=np.hypot(x,y)
    q=np.clip(1-r,0.,1.)
    falloff=.63*q**2+.37*q**7
    a=np.full((96,96,4),255,np.uint8)
    a[:,:,:3]=np.round(falloff[...,None]*255).astype(np.uint8)
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',96,96,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in a),9))+chunk(b'IEND',b'')
