"""Particle and geometry resources for the animated R13 Atlas."""
from math import sin,cos,tau,hypot
from pathlib import Path
import json
from io import BytesIO
from PIL import Image,ImageDraw
from . import pages10

here=Path(__file__).parent
def glyph(pen,x,y,r,a,n):
    pen.line([(round(x+r*(u*cos(a)-v*sin(a))),round(y+r*(u*sin(a)+v*cos(a)))) for u,v in pages10.RUNES[n%8]],'white',max(2,round(r*.19)),joint='curve')
def ring(im,x,count):
    d=ImageDraw.Draw(im)
    x+=384
    y=384
    for radius,weight,alpha in ((358,4,250),(350,2,235),(297,3,242),(287,2,140)):
        d.ellipse((x-radius,y-radius,x+radius,y+radius),outline=(255,255,255,alpha),width=weight)
    for n in range(count):
        a=n*tau/count;cx=cos(a);cy=sin(a)
        px=x+cx*322;py=y+cy*322
        if n%4==0:
            d.polygon([(px+cx*u-cy*v,py+cy*u+cx*v) for u,v in [(0,-16),(26,0),(0,16),(-26,0)]],outline='white',width=4)
            d.ellipse((px-6,py-6,px+6,py+6),'white')
        else:glyph(d,px,py,15,a+tau/4,n)
        d.line((x+353*cx,y+353*cy,x+366*cx,y+366*cy),'white',3)
    for n in range(4):d.arc((x-371,y-371,x+371,y+371),n*90+11,n*90+79,'white',3)
    if count==24:
        d.line([(x+287*sin(j*tau*2/5),y-287*cos(j*tau*2/5)) for j in range(6)],(255,255,255,160),3)
def build(read):
    path='assets/frosteye/'
    prefix=path+'textures/'
    result=pages10.assets(read)
    def png(key):return Image.open(BytesIO(read(prefix+key+'.png'))).convert('RGBA')
    im=Image.new('RGBA',(2048,1280),(255,255,255,0))
    ring(im,0,24);ring(im,768,32)
    d=ImageDraw.Draw(im)
    light=Image.new('RGBA',(256,256),'white')
    alpha=Image.new('L',light.size)
    alpha.putdata([round(255*max(0,1-hypot(u-127.5,v-127.5)/126)**2.1)for v in range(256)for u in range(256)])
    light.putalpha(alpha);im.paste(light,(1536,0))
    d.polygon([(1856+x,64+y)for x,y in [(0,-61),(9,-10),(52,0),(9,10),(0,61),(-9,10),(-52,0),(-9,-10)]],'white')
    d.rectangle((1920,0,1944,24),'white')
    d.polygon([(1920,80),(2044,65),(2044,95)],'white')
    for j in range(8):glyph(d,1568+64*j,288,26,0,j)
    d.rectangle((1795,133,1876,233),'#915b32');d.rectangle((1795,130,1876,230),'#ffe7ac')
    for j in range(6):d.rectangle((1804,141+j*12,1855+(7*j)%12,145+j*12),'#af7541')
    d.rectangle((1846,194,1867,219),'#972736');d.rectangle((1850,200,1863,211),'#ffb42c')
    for i,b in enumerate(json.loads(read(path+'chapters.json'))):
        n=b['id'];assert i+1==b['number']
        im.paste(png('chapters/book'+str(n)),(i%12*128,768+i//12*128))
        if b['kind']=='rare':
            assert n in (144,145,146,149)
            for j in range(3):
                x=128*(3*(144,145,146,149).index(n)+j)
                im.paste(png(f'atlas9/part{n}_{j+1}').resize((108,108),Image.Resampling.NEAREST),(x+10,1034))
                d.rectangle((x+42,1157,x+86,1180),'#0c1022',outline='#68dfff',width=1)
                for k in range(j+1):
                    xx=x+64+9*k-4.5*j
                    d.line((xx,1162,xx,1175),'#d9faff',3)
                    for y in [1162,1175]:d.line((xx-3,y,xx+3,y),'#d9faff',2)
    buf=BytesIO();im.save(buf,format='PNG')
    fx=prefix+'scene10/effects.png'
    result[fx]=buf.getvalue();result[fx+'.mcmeta']=b'{"texture":{"blur":true,"clamp":true}}'
    sounds=json.loads(read(path+'sounds.json'))
    for rarity in pages10.LIGHT:
        for phase in ('get','read'):
            key=f'volume_{rarity}_{phase}'
            clip=(here/'cues'/(key+'.ogg')).read_bytes()
            assert clip.startswith(b'OggS') and b'vorbis' in clip[:128]
            result[path+'sounds/'+key+'.ogg']=clip
            sounds[key]={'sounds':[{'name':'frosteye:'+key,'stream':False}]}
    result[path+'sounds.json']=json.dumps(sounds,ensure_ascii=False,separators=(',',':')).encode('utf-8')
    return result
