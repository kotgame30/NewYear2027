"""Northern bindings. Author geometry in quarter units on the front, back and spine.
All textures and relief profiles are generated here from the individual heraldic designs.
"""
import io,math,random,json
from PIL import Image,ImageDraw

# Leather, raised metal, inlay, jewel. Chapter order is the order in the northern atlas.
PALETTES=[
 '7f233a f3c786 fff8dd 54eab8','5c352c e7a654 ffe39c 7bd5eb',
 '332249 b193ec e3ffff 54dcfa','14483f d7b063 89fff0 b7f34c',
 '20537b adcbdb f9f5d8 67edff','712532 e37b40 ffd079 f54130',
 '244537 cb8c4a ffe6ac 98f48b','774223 eeb45c ffe3b2 ff7433',
 '952f2b ecb545 fff5cb 75e0ea','2b3e50 a4bbc9 ffaa43 80ddff',
 '2e2043 b084e0 fdd867 79dffd','2e3153 b3bfdf d4fff8 5aefc5',
 '142f60 75b9ec d8f5ff 5bf3fa','582422 d78e4e ffc153 ff6935',
 '183883 afdfff ddfeff 44dcff','193d3b c99856 c7ffe7 43eca2',
 '872119 ed9243 ffffad ff501b','222339 9f88c6 e4dfb3 58ffac',
 'd2bb92 d98024 fffff1 ffea57','183246 96cfc1 fbd679 61f9ec',
 '232749 c1bde8 eefcff 88aaff']
RARITY={'uncommon':'71eb82','rare':'4da7ff','epic':'cf78ff','legendary':'ffaf35'}
INK=(20,15,32)
WHITE=(255,253,228)
def rgb(s):return tuple(bytes.fromhex(s))
def blend(a,b,t):return tuple(round(x+(y-x)*max(0,min(1,t))) for x,y in zip(a,b))
def shade(c,v):return blend(c,WHITE if v>=0 else INK,abs(v))
def texture(im):
    stream=io.BytesIO()
    im.save(stream,format='PNG')
    return stream.getvalue()

def emblem(i):
    """32 px signs with opaque enamel, an inset outline and a separately raised gem."""
    b,m,l,j=map(rgb,PALETTES[i-1].split())
    im=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(im);s=shade(m,-.48);dark=shade(b,-.60);w=WHITE
    def line(c,width,*points):d.line(points,fill=c,width=width,joint='curve')
    def poly(c,*points,edge=None):d.polygon(points,fill=c,outline=edge)
    def rect(c,x,y,u,v):d.rectangle((x,y,u,v),fill=c)
    def disc(c,x,y,r):d.ellipse((x-r,y-r,x+r,y+r),fill=c)
    def gem(x,y,rx,ry,c):
        poly(shade(c,-.38),(x,y-ry),(x+rx,y),(x,y+ry),(x-rx,y))
        poly(c,(x-rx,y),(x,y-ry),(x+rx,y),(x,y+1))
        line(shade(c,.64),1,(x-rx+1,y),(x,y-ry+1))
        line(shade(c,.35),1,(x,y+1),(x,y+ry-1))
        rect(w,x-1,y-1,x,y)
    def star(x,y,r,c):
        line(c,1,(x,y-r),(x,y+r));line(c,1,(x-r,y),(x+r,y))
        if r>=3:disc(c,x,y,1)
        rect(w,x,y,x,y)
    def wing(x,y,sg,c):
        for row in range(3):
            u=x+sg*(12-2*row);v=y+row*4
            poly(shade(c,-.17*row),(x,v),(u,v-5),(u-sg*2,v),(x,v+5))
            line(shade(c,.55),1,(x,v),(u,v-5))
    def sword(a,z,c):
        x,y=a;u,v=z
        dx=1 if u>x else -1
        line(s,4,(x,y),(u-dx*2,v+2));line(c,3,(x,y),(u-dx*2,v+2))
        line(w,1,(x+dx*4,y-5),(u,v))
        line(dark,3,(x,y),(x+dx*5,y-5))
        line(m,3,(x+2*dx,y-9),(x+9*dx,y-2))
        line(shade(m,.48),1,(x+2*dx,y-10),(x+9*dx,y-3));disc(m,x,y,2)
    if i==1: # Stitched heart and silver field cross
        poly(m,(2,11),(6,6),(12,6),(16,10),(20,6),(26,6),(30,11),(30,16),(16,29),(2,16))
        poly((174,30,54),(4,12),(7,8),(12,8),(16,12),(21,8),(25,8),(28,12),(28,15),(16,26),(4,15))
        line((255,133,126),2,(5,13),(8,9),(11,9))
        rect(l,13,6,18,22);rect(l,8,11,23,16);rect(j,14,12,17,15)
        for t in (0,3,6):line(l,1,(7+t,18+t),(5+t,20+t))
    elif i==2: # Cogwheel, offset spanner
        for a in range(0,360,45):
            x=round(11*math.cos(math.radians(a)));y=round(11*math.sin(math.radians(a)))
            rect(m,14+x,14+y,18+x,18+y)
        disc(m,16,16,11);disc(dark,16,16,8);disc(s,16,16,6)
        line(dark,7,(5,27),(22,10));line(l,5,(5,27),(22,10));disc(l,21,10,7);disc(j,6,26,2)
        poly(dark,(20,3),(20,10),(24,12),(29,9),(30,1))
        line(w,1,(5,24),(15,14))
    elif i==3: # The blinded eye
        poly(m,(1,16),(10,8),(21,8),(30,16),(21,23),(10,23))
        poly(l,(4,16),(11,11),(20,11),(27,16),(20,21),(11,21))
        disc(dark,16,16,6);gem(16,16,3,5,j)
        for x in (8,16,24):line(m,2,(x,8),(x+(x-16)//3,4))
        line(INK,5,(5,27),(26,4));line(l,2,(5,27),(26,4));star(25,6,4,j)
    elif i==4: # Retort
        poly(l,(12,5),(20,5),(20,12),(28,23),(25,28),(7,28),(4,23),(12,12))
        poly(dark,(14,8),(18,8),(18,13),(25,23),(23,26),(9,26),(7,23),(14,13))
        poly(j,(11,18),(16,20),(21,17),(25,23),(23,26),(9,26),(7,23))
        rect(m,11,4,21,7);rect(w,12,5,18,5);line(l,2,(9,21),(11,18))
        disc(w,16,23,1);disc(j,22,10,1);star(25,4,3,j)
    elif i==5: # Gate shield
        poly(m,(3,6),(16,2),(28,6),(27,19),(23,25),(16,30),(8,25),(4,19))
        poly(b,(6,8),(16,5),(25,8),(24,18),(21,23),(16,26),(10,23),(7,18))
        poly(shade(b,.29),(7,9),(15,7),(15,25),(10,22),(8,17))
        for x in [9,15,21]:rect(l,x,11,x+1,19)
        rect(l,9,12,22,14);gem(16,14,4,7,j)
    elif i==6: # Hatchets
        for sg in (-1,1):
            line(m,4,(16+sg*9,27),(16-sg*8,6));line(l,1,(16+sg*9,26),(16-sg*8,5))
            poly(l,(16-sg*13,5),(16-sg*10,8),(16-sg*4,5),(16-sg*3,11),(16-sg*10,17),(16-sg*14,13))
            line(m,2,(16-sg*12,6),(16-sg*11,12),(16-sg*9,14))
        gem(16,18,4,5,j)
    elif i==7: # Wolf print
        for x,y in ((5,13),(12,8),(20,8),(27,13)):
            d.ellipse((x-3,y-4,x+2,y+3),fill=l)
            line(m,2,(x-1,y+2),(x+1,y));line(w,1,(x-1,y-1),(x-1,y-5))
        poly(m,(6,23),(13,15),(19,15),(26,23),(25,28),(20,28),(16,26),(11,28),(6,27))
        gem(16,21,4,5,j)
    elif i==8: # Storm lamp
        disc(m,16,7,5);disc(dark,16,7,3)
        rect(m,7,11,24,25);rect(dark,9,12,22,23)
        poly(l,(4,13),(10,6),(21,6),(27,13));rect(s,7,12,24,13)
        gem(16,18,5,7,j);star(16,19,3,l)
        rect(l,5,24,26,27);rect(m,8,28,23,28)
    elif i==9: # Dawn bell
        for sg in (-1,1):wing(16+sg*2,9,sg,l)
        disc(m,16,25,4);disc(s,16,10,7);disc(m,16,10,5)
        poly(s,(8,10),(16,6),(24,10),(25,20),(28,24),(4,24),(7,20))
        poly(m,(10,10),(15,8),(21,11),(23,20),(8,20))
        rect(l,5,21,26,23);gem(16,14,3,6,l)
    elif i==10: # Breach insignia, shell and double chevron
        for y in (16,23):
            line(l,4,(3,y-3),(16,y+3),(29,y-3));line(m,1,(3,y-1),(16,y+5),(29,y-1))
        poly(m,(11,17),(11,7),(14,3),(18,3),(21,7),(21,17))
        rect(l,12,8,19,15);rect(w,13,7,14,15);rect(dark,11,16,21,17)
        rect(m,10,18,22,20);star(25,6,3,j)
    elif i==11:
        sword((5,26),(27,3),l);sword((26,26),(4,3),j)
        disc(dark,16,15,5);gem(16,15,3,5,l)
    elif i==12: # Half mask
        poly(m,(3,7),(16,10),(28,7),(26,20),(16,29),(6,20))
        poly(l,(5,9),(15,12),(15,26),(8,19));poly(shade(m,-.22),(17,12),(26,9),(24,19),(17,26))
        for sg in [-1,1]:line(dark,3,(16+sg*3,17),(16+sg*9,13))
        gem(16,8,3,6,j);star(23,22,3,j)
    elif i==13: # Rune blade
        poly(m,(11,18),(11,7),(16,1),(21,7),(21,18));poly(l,(12,17),(12,8),(16,3),(16,18))
        line(b,1,(13,8),(17,11),(14,14),(18,16))
        rect(m,14,18,18,28);rect(l,13,26,19,29)
        line(j,3,(5,16),(7,20),(25,20),(27,16));gem(16,20,4,4,l)
    elif i==14: # Forge and faceted ember
        poly(m,(2,13),(29,13),(24,19),(20,19),(19,23),(24,27),(8,27),(13,23),(12,19),(8,19))
        rect(l,3,13,28,15);rect(s,10,26,22,27)
        gem(16,8,7,6,j);star(16,7,3,l)
        for x in (4,27):star(x,6,2,l)
    elif i==15: # Crown of ice
        for n in range(6):
            a=n*math.pi/3;vx=math.sin(a);vy=math.cos(a)
            def xy(h,t=0):return (round(16+vx*h+vy*t),round(16+vy*h-vx*t))
            line(m,3,xy(0),xy(14));line(l,2,xy(7),xy(11,4));line(l,2,xy(7),xy(11,-4))
            line(w,1,xy(3),xy(13))
        gem(16,16,6,8,j);star(16,16,3,w)
    elif i==16: # Antlered spirit
        for sg in (-1,1):
            def v(x,y):return (16+sg*x,y)
            line(m,3,v(4,14),v(11,10),v(13,3));line(l,2,v(8,10),v(7,4))
            line(m,2,v(10,9),v(14,7))
            poly(l,v(0,13),v(10,16),v(14,13),v(6,23),v(0,29))
            line(dark,3,v(3,21),v(7,18))
        gem(16,13,4,8,j);star(16,23,2,m)
    elif i==17: # Fire
        poly(j,(4,22),(5,13),(10,17),(10,10),(17,1),(18,9),(22,15),(26,10),(29,20),(25,26),(16,30),(8,27))
        poly(m,(8,22),(8,17),(13,20),(16,8),(21,19),(25,16),(23,24),(16,29),(11,27))
        poly(l,(12,24),(16,14),(18,21),(21,19),(21,25),(16,29));star(16,23,3,w)
    elif i==18: # Bone mask
        for sg in (-1,1):
            line(m,3,(16+sg*5,12),(16+sg*11,9),(16+sg*12,3))
        disc(l,16,15,10);rect(l,10,19,22,27);rect(s,7,19,25,21)
        for x in (11,21):
            disc(dark,x,16,4);disc(j,x,16,2)
        poly(dark,(16,18),(14,22),(18,22))
        for x in (12,16,20):rect(dark,x,25,x,28)
        star(16,9,3,j)
    elif i==19:
        for sg in (-1,1):wing(16+sg,13,sg,l)
        disc(m,16,15,9);disc((255,193,52),16,15,7)
        gem(16,15,5,14,l);line(w,2,(4,15),(27,15));star(16,15,5,w)
    elif i==20:
        line(l,1,(4,5),(26,26));line(m,3,(4,5),(13,4),(21,9),(26,17),(26,26))
        line(j,2,(4,27),(25,6));poly(l,(21,4),(29,2),(27,11))
        for x,y in [(12,4),(22,10),(26,19),(9,23),(15,16)]:star(x,y,3,w)
        line(l,2,(3,23),(3,28),(8,28))
    elif i==21: # North star in a range finder
        disc(m,16,16,12);disc(dark,16,16,9)
        for a in range(4):
            vx=round(math.sin(a*math.pi/2));vy=round(math.cos(a*math.pi/2))
            line(l,2,(16+vx*7,16+vy*7),(16+vx*15,16+vy*15))
        gem(16,16,4,8,j);star(16,16,5,l)
    else:raise ValueError(i)
    return im

def guiview(page=False):
    # Keep both hands clear of the sight line. The front is the south face.
    def t(rotation,translation,scale):
        return dict(rotation=rotation,translation=translation,scale=[scale]*3)
    result={'gui':t([10,-18,-10]if page else[14,-25,-11],[0,.35,0],.92 if page else .87),
            'ground':t([0,0,-13],[0,2.4,0],.36),
            'fixed':t([0,180,0],[0,0,0],.91)}
    for side in ['righthand','lefthand']:
        result['firstperson_'+side]=t([-7,-23,-10],[.15,3.15,-.15],.37 if page else .36)
        result['thirdperson_'+side]=t([64,4,0],[0,2.35,1.1],.43 if page else .47)
    return result

class Model:
    def __init__(self,name,i,page=False):
        self.name=name
        self.rand=random.Random(i*1741)
        self.i=i
        self.b,self.m,self.l,self.j=map(rgb,PALETTES[i-1].split())
        self.im=Image.new('RGB',(128,128),INK)
        self.d=ImageDraw.Draw(self.im)
        self.tiles={}
        tex='frosteye:item/'+name
        self.boxes=[]
        self.data=dict(gui_light='front',textures={'particle':tex,'0':tex},display=guiview(page),elements=self.boxes)
    def swatch(self,c):
        if c not in self.tiles:
            n=len(self.tiles);assert n<384
            x=n%32*4;y=80+4*(n//32)
            self.d.rectangle((x,y,x+3,y+3),fill=c)
            self.tiles[c]=(x+.5,y+.5,x+3.5,y+3.5)
        return self.tiles[c]
    def box(self,x,y,z,u,v,t,c,**faces):
        # y measured from the top of the atlas; 4 pixels to one model unit.
        assert x<u and y<v and z<t
        a=[x/4,16-v/4,z/4];b=[u/4,16-y/4,t/4]
        obj={'from':a,'to':b,'faces':{}}
        for side in ('south','east','west','up','down','north'):
            tx=faces.get(side,c)
            if tx is None:continue
            if len(tx)==3:tx=self.swatch(tx)
            obj['faces'][side]={'uv':[n/8 for n in tx],'texture':'#0'}
        self.boxes.append(obj)
    def metal(self,x,y,z,u,v,t,c):
        self.box(x,y,z,u,v,t,shade(c,-.28),south=c,north=c,up=shade(c,.38),west=shade(c,.07),down=shade(c,-.55))
    def gem(self,x,y,z,r,c):
        self.metal(x-r,y-r+1,z,x+r,y+r-1,z+2,shade(c,-.25))
        self.metal(x-r+1,y-r,z+.25,x+r-1,y+r,z+2.25,c)
        self.metal(x-r+1,y-r+1,z+2.25,x,y,z+2.75,shade(c,.68))
    def export(self,common,dump):
        key='assets/frosteye/'
        common[key+'textures/item/'+self.name+'.png']=texture(self.im)
        common[key+'models/item/'+self.name+'.json']=dump(self.data)

def surface(im,x,y,w,h,body,seed):
    for yy in range(h):
        for xx in range(w):
            grain=seed.uniform(-.046,.046)+.022*math.sin(1.7*xx+.6*yy)
            val=(xx/w-.35)**2+(yy/h-.32)**2
            im.putpixel((x+xx,y+yy),shade(body,.078-.52*val+grain))

def relief(shape):
    """Combine neighboring solid pixels into shallow boxes, preserving the holes in the metalwork."""
    bands=[]
    for y in range(shape.height):
        x=0
        while x<shape.width:
            if not shape.getpixel((x,y))[3]:
                x+=1;continue
            u=x+1
            while u<shape.width and shape.getpixel((u,y))[3]:u+=1
            for part in reversed(bands):
                if part[0]==x and part[2]==u and part[3]==y:
                    part[3]+=1;break
            else:bands.append([x,y,u,y+1])
            x=u
    return bands

def bind(i,key,kind):
    a=Model('codex_'+key,i)
    d=a.d;b,m,l,j=a.b,a.m,a.l,a.j;r=rgb(RARITY[kind]);s=shade(m,-.55)
    box=a.box;metal=a.metal;im=a.im
    mark=emblem(i)
    for offset in (0,48):
        surface(im,offset,0,48,60,b,a.rand)
        def frame(n,c):
            d.rectangle((offset+5+n,n,offset+47-n,59-n),outline=c)
        frame(1,shade(b,-.55));frame(2,shade(m,-.18));frame(4,shade(b,.24));frame(5,shade(b,-.34))
        for y in (8,51):
            for x in range(13,42):
                h=round(1.35*math.cos((x-26)*math.pi/6))
                im.putpixel((offset+x,y+h),shade(m,-.15))
                if (x-14)%6==0:d.line((offset+x,y-2,offset+x,y+2),fill=m)
        # Blind-stamped back board and inset front plate.
        for rad in [17,15]:
            color=shade(m,-.18 if rad==17 else -.4)
            cx=offset+27;cy=29
            if i in (1,3,7,9,10,14,16,19,21):
                d.ellipse((cx-rad,cy-rad,cx+rad,cy+rad),outline=color)
            else:
                d.polygon([(cx,cy-rad-1),(cx+rad,cy),(cx,cy+rad+1),(cx-rad,cy)],outline=color)
        for k in range(42):
            x=a.rand.randint(9,43);y=a.rand.randint(10,48)
            if (x-27)**2+(y-29)**2>=226:d.point((offset+x,y),fill=shade(m,a.rand.uniform(-.39,.12)))
        if offset:
            d.line((cx-6,cy,cx+6,cy),fill=m)
            d.line((cx,cy-11,cx,cy+11),fill=m)
            for radius in (3,7,10):
                d.polygon([(cx,cy-radius),(cx+radius,cy),(cx,cy+radius),(cx-radius,cy)],outline=shade(m,-.22))
            d.rectangle((cx-1,cy-1,cx+1,cy+1),fill=r)
        else:
            d.ellipse((13,15,41,43),fill=shade(b,-.63),outline=shade(m,-.35))
            for x,y,u,v in relief(mark):d.rectangle((11+x,15+y,10+u,14+v),fill=INK)
            im.paste(mark,(11,13),mark)
    # Ribbed leather on the spine and many individually shaded leaves.
    for x in range(96,128):
        level=a.rand.uniform(-.24,.08)
        for y in range(60):
            col=shade((255,231,173),level-.18*(abs(y-30)/30)**4) if x<112 else shade(b,.13-.5*((x-118)/10)**2+a.rand.uniform(-.04,.04))
            d.point((x,y),fill=col)
    for y in range(4,57,4):d.point((118,y),fill=m)
    paper=(96,1,112,59)
    box(11,4,26,54,60,38,(215,176,112),east=paper,up=(96,0,112,46),down=(96,2,112,48))
    # Twin hard covers, bevels and half-round spine.
    for z,side,ofs in [(23,'north',48),(38,'south',0)]:
        for x,y,u,v in [(8,4,56,60),(10,2,54,4),(10,60,54,62)]:
            face=(ofs+x-8,y-2,ofs+u-8,v-2)
            if side=='north':face=(face[2],face[1],face[0],face[3])
            box(x,y,z,u,v,z+3,shade(b,-.36),**{side:face})
    box(7,2,22,15,62,42,shade(b,-.34),south=(112,0,120,60),north=(120,0,128,60),west=(112,0,128,60))
    box(5,3,24,7,61,40,shade(b,-.39),west=(112,0,128,60))
    metal(14,3,41,15,61,43,m)
    bands=[6,16,46,54] if i in (1,6,9,14,15,17,20) else [5,12,29,48,55]if i%3==0 else [6,21,40,55]
    for y in bands:
        metal(4,y,23,7,y+3,41,m)
        metal(7,y,21,15,y+3,43,m)
        if i%2:metal(8,y+1,43,14,y+2,43.5,s)
    # Individual relief, laid over the embossed recess. Each surface samples the original pixel signs.
    for x,y,u,v in relief(mark):
        box(19+x,15+y,41,19+u,15+v,43.6,s,south=(11+x,13+y,11+u,13+v),up=shade(m,.43),down=INK,north=None)
    # Paired corner mounts. The small colored setting at the foot encodes rarity.
    for cx,sign in [(16,1),(57,-1)]:
        for cy,up in [(1,1),(63,-1)]:
            def pad(x,y,w,h,col,z=43):
                x0=cx+sign*x;y0=cy+up*y
                metal(min(x0,x0+sign*w),min(y0,y0+up*h),41,max(x0,x0+sign*w),max(y0,y0+up*h),z,col)
            pad(0,0,6+i%4,3,m);pad(0,3,3,5+(i*3)%4,m)
            pad(3,3,2,2,shade(m,.34))
            if kind in ('epic','legendary'):
                pad(5,5,2,2,l);pad(7,7,1.5,1.5,m)
            pad(1,1,2,2,shade(l,.13),44)
    # Clasp, with a different locking mechanism on each family.
    for y in ([19,44]if i in (2,5,6,10,11,14,18,21)else[31]):
        metal(54,y-3,24,58,y+3,42,s)
        metal(51,y-2,41,58,y+2,43,m)
        a.gem(54,y,43,2.4,j)
    # Ribbon tails with gilt end weights.
    for n in range(2 if i in (1,4,8,11,12,15,16,19,20)else 1):
        x=20+(i*7)%14+n*6;length=5+((i+n*3)%5)
        metal(x,57,31,x+4,58+length,33,j if n else r)
        metal(x,58+length,30.75,x+4,59+length,33.25,m)
    metal(28,53,41,42,59,43,s);metal(30,54,43,40,58,44,m)
    a.gem(35,56,44,3,r)
    # Characteristic silhouettes, independent of tint.
    if i==1:
        for y in range(21,46,5):metal(6,y,42,13,y+2,43,l)
    if i in (2,10,21):
        for y in ([18,24,30,36]if i==10 else [33,39,45]):
            metal(6,y,43,14,y+3,45,m);metal(13,y,45,15,y+3,46,l)
    if i in (3,5,13,15,19):
        for x in ([19,26,34,42,50]if i==15 else [27,35,43]):
            h=(6 if x in (34,35) else 3) if i in (15,19) else 2
            metal(x-2,1,35,x+2,5,42,m)
            metal(x-1,1-h,36,x+1,1,41,j if i!=19 else l)
    if i in (4,8,14,17):
        for y in ([29] if i in (4,17) else [18,43]):
            metal(4,y,31,9,y+8,40,s);a.gem(6,y+4,40,3,j)
    if i in (6,7,12,16,18):
        for x in ([20,47]if i!=18 else[23,30,37,44]):
            metal(x,2,35,x+4,6,42,m)
            metal(x+1,-1,36,x+4,2,41,l)
            if i in (7,16):metal(x+3,-2,37,x+6,1,40,m)
    if i in (9,11,20):
        for y in (8,49):
            for k in range(3):metal(55+k,y+k*2,36,59+k,y+2+k*2,40,j if k==1 else m)
    return a

def fragment(i,key,part):
    a=Model('fragment_'+key+'_'+str(part),i,True)
    d=a.d;b,m,l,j=a.b,a.m,a.l,a.j
    paper=(251,221,158)
    if i==5:paper=(226,233,208)
    if i==10:paper=(191,214,220)
    ink=shade(b,-.29);wood=blend(paper,ink,.50)
    # Both torn edges use the same seam as the adjacent piece of this page.
    def seam(num,y):
        if num in [0,3]:return 1 if num==0 else -1
        return random.Random(231*num+20*i+y//3).choice([-3,-2,-1,0,1,2,3])
    strips=[]
    for y in range(0,54,3):
        x=4+seam(part-1,y);u=44+seam(part,y)
        strips.append((x,y,u,y+3))
        for xx in range(x,u):
            for yy in range(y,y+3):
                v=a.rand.uniform(-.041,.033)+.03-.35*(math.hypot((xx-24)/26,(yy-26)/36)**3)
                if xx in (x,u-1):v-=.22
                d.point((xx,yy),fill=shade(paper,v))
                d.point((xx+48,yy),fill=shade(paper,v-.07))
    for k in (0,48):
        for x in (11,37):
            d.line((x+k,2,x+k,51),fill=wood)
            for y in range(6,52,10):
                d.polygon([(x-2+k,y),(x+k,y-2),(x+2+k,y),(x+k,y+2)],fill=ink)
        for y in [4,49]:
            d.line((k+9,y,k+39,y),fill=ink)
        for y in [8,12,16,20,24,28,32,36,40,44]:
            x=14
            while x<31:
                width=a.rand.randint(2,7)
                d.line((k+x,y,k+x+width,y),fill=wood);x+=width+2
    # A large enamel badge remains legible at hotbar scale.
    d.ellipse((9,5,39,35),fill=ink,outline=wood,width=1)
    d.ellipse((11,7,37,33),outline=m)
    mark=emblem(i)
    a.im.paste(mark,(8,4),mark)
    for x,y,u,v in strips:
        a.box(x+8,y+5,31,u+8,v+5,32.5,wood,south=(x,y,u,v),north=(u+48,y,x+48,v))
    for x,y,u,v in relief(mark):
        a.box(16+x,9+y,32.5,16+u,9+v,34.2,ink,south=(8+x,4+y,8+u,4+v),up=shade(m,.34),north=None)
    # The outer leaves retain their rolled edges, the middle leaf retains the binding thread.
    if part!=2:
        x=11 if part==1 else 50
        a.metal(x,3,29,x+3,61,35,wood)
        a.metal(x+1,4,35,x+3,60,36,paper)
        for y in [8,51]:a.metal(x-1,y,29,x+4,y+4,37,m)
    else:
        for x in (25,35):
            a.metal(x,3,29,x+2,11,34,b);a.metal(x-1,2,30,x+3,5,35,m)
    # Wax seals and hanging tabs at different offsets. Raised roman numerals mark I, II and III.
    cx=32+(part-2)*5;cy=49
    wax={5:(41,106,197),6:(201,43,38),7:(42,126,69),10:(85,77,124)}[i]
    for dx in [-6,2]:
        end=63 if dx<0 else 66
        a.metal(cx+dx,51,33,cx+dx+5,end,35,b);a.metal(cx+dx,end-3,35,cx+dx+5,end-1,36,m)
    a.metal(cx-10,cy-6,32.5,cx+10,cy+6,35,shade(wax,-.4))
    a.metal(cx-7,cy-9,32.5,cx+7,cy+9,35,shade(wax,-.4))
    a.metal(cx-8,cy-6,35,cx+8,cy+6,37,wax)
    a.metal(cx-6,cy-8,35,cx+6,cy+8,37,wax)
    for k in range(part):
        x=cx+4*k-2*(part-1)
        a.metal(x-1,cy-5,37,x+1,cy+5,38,WHITE)
    return a

def library(chapters):
    assert [b['number'] for b in chapters]==list(range(1,22))
    assert [b['number'] for b in chapters if b['kind']=='rare']==[5,6,7,10]
    for b in chapters:
        yield bind(b['number'],b['key'].split('.')[-1],b['kind']),b,0
    for b in chapters:
        if b['kind']=='rare':
            for part in range(1,4):
                yield fragment(b['number'],b['key'].split('.')[-1],part),b,part

def book_recipes(chapters,common,dump):
    # One shapeless recipe per registered rare volume. Discovery grants the
    # recipe alone, leaving chapter and blueprint access to the existing reader.
    for b in chapters:
        if b['kind']!='rare':continue
        key=b['key'].split('.')[-1]
        leaves=[f'frosteye:fragment_{key}_{n}' for n in (1,2,3)]
        book='codex_'+key
        recipe='frosteye:'+book
        common['data/frosteye/recipe/'+book+'.json']=dump({
            'type':'minecraft:crafting_shapeless','category':'misc',
            'ingredients':[{'item':item} for item in leaves],
            'result':{'id':recipe,'count':1}})
        common['data/frosteye/advancement/recipes/misc/'+book+'.json']=dump({
            'parent':'minecraft:recipes/root',
            'criteria':{
                'has_fragment':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':leaves}]}},
                'has_the_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':recipe}}},
            'requirements':[['has_fragment','has_the_recipe']],
            'rewards':{'recipes':[recipe]}})

def generate(chapters,common,langs,dump):
    book_recipes(chapters,common,dump)
    for art,b,part in library(chapters):
        art.export(common,dump)
        for lang in langs.values():
            lang['item.frosteye.'+art.name]=('Тайная книга' if not part else 'Фрагмент '+('I','II','III')[part-1])+' · '+b['name']
