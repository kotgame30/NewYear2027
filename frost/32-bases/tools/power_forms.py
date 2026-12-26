"""Voxel workshop. Model in sixteenths, x from the viewer's left, z from the front.
Box surfaces have physical aspect, decorated panels use a full isolated atlas cell."""
from math import sqrt
from power_paint import TILES

SIDES = ("north", "south", "east", "west", "up", "down")


def uv(key, region=(0,0,1,1)):
    i = int(key[1:]) if key.startswith('@') else TILES.index(key)
    x,y = 2*(i%8),2*(i//8)
    a,b,c,d = region
    return [round(n,5) for n in (x+.025+1.95*a,y+.025+1.95*b,x+.025+1.95*c,y+.025+1.95*d)]


def coord(tup):
    return [round(i,4) for i in tup]


class Form:
    def __init__(self, series, kind):
        self.series = series
        self.kind = kind
        self.w = 32 if kind=="generator" else 16
        self.h = 32 if kind=="battery" else 16
        self.parts = {}
        self.part("body")

    def part(self,key):
        self.items = self.parts.setdefault(key,[])
        return self

    def box(self,x,y,z,X,Y,Z,key="steel", *, bright=0, angle=0, axis="z", pivot=None, **faces):
        assert 0<=x<X<=self.w and 0<=y<Y<=self.h and 0<=z<Z<=16, (self.series,self.kind,x,y,z,X,Y,Z)
        dx,dy,dz=X-x,Y-y,Z-z
        actual = {}
        for side in SIDES:
            tile=faces.get(side,key)
            if tile is None:
                continue
            if isinstance(tile,tuple):
                tex=uv(*tile)
            else:
                aspect = dict(north=(dx,dy),south=(dx,dy),east=(dz,dy),west=(dz,dy),
                              up=(dx,dz),down=(dx,dz))[side]
                w,h=aspect
                if not tile.startswith('@') and TILES.index(tile)<16:
                    # Crop a central strip for narrow metal, rather than stretching every screw.
                    if w>h*1.65: v=max(.13,h/w); u=1
                    elif h>w*1.65: u=max(.13,w/h); v=1
                    else: u=v=1
                    tex=uv(tile,((1-u)/2,(1-v)/2,(1+u)/2,(1+v)/2))
                else: tex=uv(tile)
            art = tile[0] if isinstance(tile,tuple) else tile
            actual[side]=dict(texture="#print" if art.startswith('@') else "#skin",uv=tex)
        element={"from":coord((self.w-X,y,z)),"to":coord((self.w-x,Y,Z)),"faces":actual}
        if bright:
            element.update(shade=False,neoforge_data=dict(block_light=bright,ambient_occlusion=False))
        if angle:
            ox,oy,oz=pivot or ((x+X)/2,(y+Y)/2,(z+Z)/2)
            element["rotation"]=dict(origin=coord((self.w-ox,oy,oz)),axis=axis,angle=angle)
        self.items.append(element)

    def plaque(self,x,y,z,w,h,texture,rim="steel", depth=.35, bright=0):
        self.box(x,y,z,x+w,y+h,z+depth,rim,north=texture,south=None,bright=bright)

    def disc(self,x,y,r,z,Z,face,rim="edge", steps=9,bright=0,*,back=None):
        # A dial buried in a panel needs only its front. A moving or freestanding
        # drum also needs a continuous rear cap, with one UV island for all strips.
        for j in range(steps):
            side=sqrt(1-((j+.5)*2/steps-1)**2)
            width=round(r*side,3)
            region=((1-side)/2,1-(j+1)/steps,(1+side)/2,1-j/steps)
            self.box(x-width,y-r+2*r*j/steps,z,x+width,y-r+2*r*(j+1)/steps,Z,rim,
                     north=(face,region),south=(back,region) if back else None,up=rim if j>=steps//2 else None,
                     down=rim if j<=steps//2 else None,bright=bright)

    def chamfer(self,x,y,z,X,Y,Z,key,c=1,face=None):
        for a,b,indent in ((y,y+c,c),(y+c,Y-c,0),(Y-c,Y,c)):
            tex=face or key
            if tex.startswith('@') or TILES.index(tex)>=16:
                tex=(tex,(indent/(X-x),1-(b-y)/(Y-y),1-indent/(X-x),1-(a-y)/(Y-y)))
            self.box(x+indent,a,z,X-indent,b,Z,key,north=tex,
                     down=key if a==y or not indent else None,up=key if b==Y or not indent else None)

    def status(self,x,y,z,w,h=None,screen=False):
        h=h or w
        self.box(x-.23,y-.23,z+.02,x+w+.23,y+h+.23,z+.38,"rubber")
        for mode,light in (("dark",0),("live",14),("low",13),("off",0)):
            key="network" if mode=="live" and screen else mode
            self.part("sign_"+mode).plaque(x,y,z,w,h,key,"shadow",.1,light)
        self.part("body")

    def gauge(self,x,y,z,r=3):
        self.disc(x,y,r,z,z+.65,"dial","pale")
        self.part("act")
        self.box(x-.16,y-.45,z-.26,x+.16,y+r*.73,z-.04,"knob")
        self.box(x-.42,y-.42,z-.36,x+.42,y+.42,z-.17,"steel",north="pin")
        self.part("body")

    def bars(self, coords, key, *, back="dead", smooth=False):
        # Loading one small level model avoids ten separate draw calls for ten lamps.
        for i,(x,y,z,w,h) in enumerate(coords):
            tex=(key, (0,(9-i)/10,1,(10-i)/10)) if smooth else key
            if back: self.plaque(x,y,z+.03,w,h,back,"rubber",.18)
            for level in range(i+1,11):
                self.part("bars"+str(level)).plaque(x,y,z,w,h,tex,key,.04,13)
            self.part("body")

    def port(self,side,kind):
        # Socket centres shared by all finishes. Root of a wide engine is its left cell.
        finish="steel" if self.series=="standard" else "edge" if self.series=="despicable" else "pale"
        if side=="rear":
            self.box(4.65,4.65,13.2,11.35,11.35,15.85,finish)
            self.box(5,5,15.85,11,11,16,"shadow",south=kind,north=None)
        elif side=="left":
            self.box(.15,4.65,4.65,2.95,11.35,11.35,finish)
            self.box(0,5,5,.15,11,11,"shadow",east=kind,west=None)
        elif side=="right":
            self.box(13.05,4.65,4.65,15.85,11.35,11.35,finish)
            self.box(15.85,5,5,16,11,11,"shadow",west=kind,east=None)
        elif side=="up":
            self.box(4.65,12.25,4.65,11.35,15.85,11.35,finish)
            self.box(5,15.85,5,11,16,11,"shadow",up=kind,down=None)
        elif side=="down":
            self.box(4.65,.15,4.65,11.35,2.2,11.35,finish)
            self.box(5,0,5,11,.15,11,"shadow",down=kind,up=None)

    def ports(self):
        for side in dict(generator=("rear","left"),battery=("rear","left","right","down"),
                         distributor=("rear","left","up","right"),meter=("rear",),lamp=("rear",))[self.kind]:
            mark=dict(generator="outlet",battery="both",meter="inlet",lamp="inlet",
                      distributor="inlet" if side=="rear" else "outlet")[self.kind]
            self.port(side,mark)

    def legs(self,width=None,height=2,finish="pad"):
        w=width or self.w
        for x in (.45,w-4.45):
            for z in (1,10.8):
                self.box(x,0,z,x+4,height,z+4.2,finish)
                self.box(x+.55,height,z+.65,x+3.45,height+.7,z+3.55,"steel")

    def handle(self,x,y,z,w,key="rubber",h=2.3):
        self.box(x,y,z,x+1.25,y+h,z+1.75,"steel")
        self.box(x+w-1.25,y,z,x+w,y+h,z+1.75,"steel")
        self.box(x+.14,y+h-.32,z+.05,x+w-.14,y+h+.6,z+1.7,key)
        self.box(x+w*.33,y+h-.45,z-.15,x+w*.67,y+h+.72,z+1.9,"rubber",north="rib")

    def fasten(self,x,y,z,n=1):
        self.box(x,y,z,x+n,y+n,z+.27,"edge",north="pin")

    def guard(self,x,y,z,w,h):
        for i in (0,w-.65):
            self.box(x+i,y,z,x+i+.65,y+h,z+2,"edge")
            self.box(x+i-.07,y+.1,z-.15,x+i+.72,y+1.14,z+.2,"hot")
        self.box(x+.05,y,z+.12,x+w-.05,y+.62,z+.71,"pale")

    def bed(self):
        self.legs(height=1.6)
        self.box(1,1.9,1.6,self.w-1,3.05,14.4,"rubber")
        self.box(1.05,2.05,1.27,self.w-1.05,2.87,2,"steel")
