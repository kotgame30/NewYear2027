"""Bake only the four FrostBases air devices. Run after iron_shop.py.

North is the open end. All dimensions below are sixteenths of a block and
match AirGeometry. The compressed grid is a build-time tool, never a renderer.
It removes the entire lumen from the shell *after* joining the branches. This
also removes partitions in tees and crosses, including at a change of axis.
"""
from collections import defaultdict
from itertools import combinations, product
from math import hypot, sin, cos, radians

import make_power as P
import air_finish
import manifold_art
from iron_alloy import cells
from iron_shop import Press
from pixels import Sprite, grain, mix, shift
from power_forms import uv
from surfaces import PLANES

NAMES = """body inside fold rim bolt latch brass rubber
silver seat ribs casing patch hub vane edge
meter signal flag plate crown grip coil risk
hood slat blade handle button steel enamel band
socket buckle tread ink frost resin frail mist
motor_l motor_r hand_l hand_r needleway seam carbon seal""".split()
cells("air", ["air_"+key for key in NAMES])
# Cold pressed enamel, rolled sheet and the inventor's porcelain over copper.
# Separate colour ramps for the open tunnel, return fold and split flange.
PALETTE = {
    "standard": (0x649586,0x365450,0xB6C5A9,0x233434,0xB89053,0xA8BCB2,0xBB3B21,0xE2E0BE),
    "despicable": (0x7C91AB,0x344962,0xBBD8F1,0x162634,0x7592A7,0xD4E1E3,0xF5B91D,0xC1E5F5),
    "phineas": (0x8B628B,0x584166,0xA585AE,0x352445,0xD5864E,0xCFBAAD,0x17D5BE,0xCFEAE0),
}
PREF="frostbases:block/power/"
D=("down","up","north","south","west","east")
B=2.2
W=1.875


def paint(series):
    a,b,c,d,e,f,g,h=PALETTE[series]
    stock=(a,mix(b,d,.49),c,b,f,e,e,d,
           f,b,b,a,b,d,a,c,
           b,g,h,d,c,d,e,d,
           a,a,f,d,g,b,c,e,
           b,b,b,d,0x68D8EC,0xEB9C44,0xC082DB,0xEAEBE2,
           d,d,d,d,d,a,c,b)
    assert len(stock)==len(NAMES)
    atlas=Sprite(256,256,d)
    for i,base in enumerate(stock):
        t=Sprite(32,32,base)
        key=NAMES[i]
        for x,y in product(range(32),repeat=2):
            # A broad enamel highlight survives the mip levels. The middle of
            # the duct is quiet so that a row of many sections reads as one run.
            u=(15.5-x)/15.5
            v=(15.5-y)/15.5
            wave=grain(x,y)*.53+grain(x//8,y//3)*.65
            if key in ("fold","silver","brass","edge","band","rim","coil","slat"):
                wave+=17*sin(.16*y+.7)+9*sin(.17*y+1.6)+grain(x//7,y)
            elif key in ("rubber","grip","ink"):
                wave+=-4*(x%4==0)+5*(x%4==1)+1.2*v
            elif key=="inside":
                wave+=1.75*v-7*(abs(u)**3+abs(v)**3)
            else:
                wave+=5*v-7*(u*u+v*v)+3.5*sin(y*.16)
            t.dot(x,y,shift(base,wave))
        if key in ("frost","resin","frail","mist"):
            for x in range(32):
                shine=38 if 5<=x<=8 else 13 if x in (4,9) else -39*abs(x-15.5)/15.5
                t.rect(x,0,1,32,shift(base,shine))
            t.rect(0,0,32,2,mix(base,0xffffff,.5))
        if key=="edge":
            # The die leaves an annular bevel and dark seal, with four pressed
            # bosses in the visible end face. It does not paint a solid cap.
            for x,y in product(range(32),repeat=2):
                distance=min(x,y,31-x,31-y)
                t.dot(x,y,shift(mix(b,e,.49) if series=="phineas" else b,
                                (-20,-4,25,10,36)[min(4,distance)]+grain(x,y)))
            for x,y in product((3,28), repeat=2):t.screw(x,y,f)
            for x in (8,23):
                t.screw(x,2,f);t.screw(x,29,f)
        if key in ("body","casing","hood"):
            if key=="body":
                for j in (5,26):
                    t.rect(1,j,30,1,shift(base,-19))
                    t.rect(1,j+1,30,1,shift(base,12))
            for x,y,l in ((5,8,2),(21,23,3),(18,4,1),(3,21,2)):
                t.rect(x,y,l,1,shift(base,-15))
        if key=="inside":
            for j in (4,26):
                t.rect(0,j,32,1,shift(base,-16));t.rect(0,j+1,32,1,shift(base,12))
            for j in (3,28):
                for k in (3,28):t.screw(j,k,shift(base,54))
        if key in ("bolt","latch","button","socket"):
            t.disk(15.5,15.5,15,d)
            t.disk(15.5,15.5,13,base,True)
            if series=="standard":
                t.rect(5,14,22,4,d,1);t.rect(7,18,18,1,shift(base,42))
            elif series=="despicable":
                t.disk(15.5,15.5,7,shift(d,-12),True)
                t.disk(15.5,15.5,3,d,True)
            else:
                t.rect(12,5,8,22,d,3);t.rect(5,12,22,8,d,3)
        if key in ("ribs","tread","grip"):
            for j in range(2,32,6):
                t.rect(0,j,32,3,shift(base,-28));t.rect(0,j+3,32,1,shift(base,30))
        if key in ("hub","seat","buckle","patch"):
            t.plate(1,1,30,30,shift(base,14),6 if series!="standard" else 3)
            t.plate(3,3,26,26,d,4)
            if key=="hub":
                t.disk(15.5,15.5,12,e,True);t.disk(15.5,15.5,8,b,True)
                t.disk(15.5,15.5,4,f,True)
            if key=="buckle":
                t.rect(6,14,20,4,b)
                for j in (6,25):t.screw(j,16,f)
            for x in (4,27):
                for y in (4,27):t.screw(x,y,f)
        if key in ("vane","slat","blade"):
            t.rect(0,0,32,2,shift(base,28));t.rect(0,30,32,2,shift(base,-41))
            t.rect(0,25,32,1,shift(base,-23))
            if key=="blade":
                t.rect(22,0,4,32,e);t.rect(25,0,1,32,shift(e,-39))
        if key in ("risk","coil","handle"):
            shade=g if key!="coil" else e
            for j in range(1,32,7):
                t.rect(0,j,32,4,shade);t.rect(0,j,32,1,shift(shade,22))
        if key=="plate":
            t.plate(1,1,30,30,d,2)
            for x,y in ((4,4),(27,27)):t.screw(x,y,f)
            # A factory A-13 stamp on the single inspection lid.
            for off,rows in ((4,("010","101","111","101","101")),
                             (14,("010","110","010","010","111")),
                             (22,("111","001","011","001","111"))):
                for y,row in enumerate(rows):
                    for x,bit in enumerate(row):
                        if bit=="1":t.rect(off+x*2,11+y*2,2,2,h)
            t.rect(10,15,3,2,h)
        if key=="meter":
            t.disk(15.5,15.5,15,d)
            t.disk(15.5,15.5,13,h)
            for step in range(13):
                angle=radians(196-step*17.7)
                for r in range(9 if step%3==0 else 11,13):
                    t.dot(round(15.5+r*cos(angle)),round(17-r*sin(angle)),d if step<10 else g)
            t.rect(12,23,8,2,d)
        if key.startswith(("motor_","hand_")):
            # Positive lever angle is on the right, except on the mirrored
            # cheek. The drive has a powered arc, the valve has two stops.
            rev=key.endswith("_l")
            hand=key.startswith("hand")
            zero,ink,pale,green=0xCE4E31,0x1C272A,0xE2E9DA,0x42DBB3
            if hand:
                t.disk(15.5,15.5,15,shift(e,-6),True)
                t.disk(15.5,15.5,13,ink)
                for j in range(12):
                    t.disk(round(15.5+11*cos(radians(30*j))),round(15.5+11*sin(radians(30*j))),2,b,True)
                t.disk(15.5,15.5,9,e,True)
                t.disk(15.5,15.5,7,d)
            else:
                t.plate(0,0,32,32,ink,6)
                if series=="standard":t.plate(2,2,28,21,h,6)
                if series=="phineas":t.plate(2,2,28,25,0x593960,4)
                if series=="despicable":t.disk(15.5,15.5,14,b)
            for deg in range(-65,66):
                theta=radians(-deg if rev else deg)
                lo=(9 if deg%20==0 else 11) if hand else (10 if deg%15==0 else 12)
                dc=zero if deg>=40 else green if deg<(-40 if hand else -10) else pale
                if not hand and series=="standard" and dc==pale:dc=d
                for r in range(lo,15):
                    t.dot(round(15.5+r*sin(theta)),round(15.5-r*cos(theta)),dc)
            for off,up in ((7,True),(24,False)):
                x=31-off if rev else off
                if up:t.rect(x-1,21,3,7,green)
                else:
                    t.disk(x,24,3,zero)
                    t.disk(x,24,1,ink)
        if key=="needleway":
            t.plate(0,0,32,32,b,3)
            t.plate(1,1,30,30,d,3)
            for j in range(4,30,4):
                t.rect(j,2,1,4 if j%8==0 else 2,c)
                t.rect(j,26 if j%8==0 else 28,1,4 if j%8==0 else 2,c)
                t.rect(2,j,4 if j%8==0 else 2,1,c)
                t.rect(26 if j%8==0 else 28,j,4 if j%8==0 else 2,1,c)
            t.disk(15.5,15.5,5,shift(b,-12),True);t.disk(15.5,15.5,2,d)
        if key=="seam":
            t.rect(0,10,32,10,shift(a,-38));t.rect(0,19,32,2,shift(c,20))
            for x in (4,16,27):t.screw(x,15,f)
        if key=="carbon":
            for y in range(2,31,5):
                t.rect(0,y,32,2,d);t.rect(0,y+2,32,1,shift(f,-22))
                t.rect(0,y+3,32,1,shift(c,11))
            for x in (1,29):t.rect(x,0,2,32,shift(b,-15))
        if key=="seal":
            t.disk(15.5,15.5,15,d)
            t.disk(15.5,15.5,13,shift(f,-16),True)
            t.disk(15.5,15.5,11,e)
            t.disk(15.5,15.5,9,d)
            for x,y in product((10,20),repeat=2):t.screw(x,y,f)
            t.rect(5,14,22,4,g)
        if key=="flag":
            t.rect(0,3,32,4,g);t.rect(0,24,32,4,g)
        if key=="crown":
            t.rect(0,3,32,3,shift(c,20));t.rect(0,27,32,3,shift(c,-42))
        for y in range(32):
            atlas.p[(i//8)*32+y][i%8*32:(i%8+1)*32]=t.p[y]
    atlas.png(P.ART/("textures/block/power/air_pressed_"+series+".png"))


def part(m,face,lo,hi,material,cover=None,inside=None,**kw):
    """North-local cuboid mounted on any of the six sides."""
    def turn(pt):
        x,y,z=pt
        return ((x,z,16-y),(x,16-z,y),(x,y,z),(16-x,y,16-z),(z,y,16-x),(16-z,y,x))[face]
    a,b=turn(lo),turn(hi)
    if cover:kw[D[face]]=cover
    if inside:kw[D[face^1]]=inside
    m.box(*map(min,a,b),*map(max,a,b),material,**kw)


class Shell:
    """Compressed constructive geometry. Coat only the exposed faces.
    Cut a single beveled lumen through the elbows and the entire collar."""
    def __init__(self):
        self.boxes=[]

    def layer(self,bounds,key):
        # Reflected coordinates such as 16-14.15 and 1.85 denote the same
        # plane. Quantise before compression, not only when writing the JSON.
        self.boxes.append(tuple(round(i,4) for i in bounds)+(key,))

    def arm(self,side,x,y,z,X,Y,Z,key):
        def turn(p):
            x,y,z=p
            return ((x,z,16-y),(x,16-z,y),(x,y,z),(16-x,y,16-z),(z,y,16-x),(16-z,y,x))[side]
        l,r=turn((x,y,z)),turn((X,Y,Z))
        self.layer([*map(min,l,r),*map(max,l,r)],key)

    def cut(self,a,b,length,width,material=None):
        low,high=[0]*3,[16]*3
        for d,r in ((a,length),(b,width)):
            axis=(1,2,0)[d//2]
            if d&1:low[axis]=16-r
            else:high[axis]=r
        self.layer(low+high,material)

    def wrap(self,a,b):
        for u,v,depth in ((4.70,6.41,1.66),(6.41,8.48,1.25),(8.48,11.38,.93),(11.38,14.82,.79)):
            lo,hi=[2]*3,[14]*3
            i,j=(1,2,0)[a//2],(1,2,0)[b//2]
            lo[i],hi[i]=(14.06,16-depth) if a&1 else (depth,1.94)
            lo[j],hi[j]=(16-v,16-u) if b&1 else (u,v)
            self.layer(lo+hi,"casing")

    def rectangles(self):
        points=[sorted({b[i+j] for b in self.boxes for j in (0,3)}|{0,16}) for i in range(3)]
        cells={}
        bore,returns=set(),set()
        for box in self.boxes:
            ranges=[range(points[i].index(box[i]),points[i].index(box[i+3])) for i in range(3)]
            region=product(*ranges)
            if box[-1]=="tunnel":bore.update(region)
            elif box[-1]=="return":returns.update(region)
            else:
                for p in region:cells[p]=box[-1]
        # No seam at the root of a flange. The inside chamfer continues
        # through it on both ends instead of stopping at the bend.
        for p in sorted(bore-returns):cells[p]="tunnel"
        edges=defaultdict(set)
        for p,key in cells.items():
            if not key or key=="tunnel":continue
            for side,(a,sign,u,v) in PLANES.items():
                q=list(p);q[a]+=sign*2-1
                other=cells.get(tuple(q))
                if other and other!="tunnel":continue
                level=points[a][p[a]+sign]
                material=key
                if other=="tunnel":material="inside"
                elif level in (0,16):material="edge"
                elif key=="body" and level not in (W,16-W,1.5,14.5):material="fold"
                edges[side,level,material].add((p[abs(u)-1],p[abs(v)-1]))
        for (side,level,key),occupied in edges.items():
            axis,sign,u,v=PLANES[side]
            i,j=abs(u)-1,abs(v)-1
            for x,y in sorted(occupied):
                if (x,y) not in occupied:continue
                X,Y=x+1,y+1
                while (X,y) in occupied:X+=1
                while all((col,Y) in occupied for col in range(x,X)):Y+=1
                for cell in product(range(x,X),range(y,Y)):occupied.remove(cell)
                lo,hi=[level]*3,[level]*3
                lo[i],hi[i]=points[i][x],points[i][X]
                lo[j],hi[j]=points[j][y],points[j][Y]
                U,V=(lo[i],hi[i]) if u>0 else (16-hi[i],16-lo[i])
                L,R=(lo[j],hi[j]) if v>0 else (16-hi[j],16-lo[j])
                island=uv("@"+str(NAMES.index(key)),(U/16,L/16,V/16,R/16))
                yield {"from":[round(e,4) for e in lo],"to":[round(e,4) for e in hi],
                       "faces":{side:{"texture":"#air","uv":island}}}


def band(shell,d):
    for x,y in ((.65,1.85),(1.85,.65),(1.12,1.12)):
        shell.arm(d,x,y,0,16-x,16-y,1.18,"rim")
        shell.arm(d,x,y,0,16-x,16-y,.16,"rubber")


def opening(shell,d):
    shell.arm(d,B,B,0,16-B,16-B,B,"tunnel")


def shell(ports,outer=W):
    r=Shell()
    r.layer([outer]*3+[16-outer]*3,"body")
    for d in ports:r.arm(d,outer,outer,0,16-outer,16-outer,2,"body")
    closed=[i for i in range(6) if i not in ports]
    if ports:r.layer([B]*3+[16-B]*3,"tunnel")
    # Keep the seat under a player's feet and return the metal around the
    # outside of an elbow. Cut the corners only after all returns are in place.
    trims=[]
    for a,b in combinations(closed,2):
        if a//2==b//2:continue
        if len(ports)==2 and a^1 in ports and b^1 in ports:
            r.wrap(a,b);r.wrap(b,a)
            skin=((2.09,4.70),(2.47,3.54),(2.72,3.04),(2.88,2.88))
            bore=((2.61,3.88),(2.86,3.26),(3.02,3.02))
        else:
            skin=((2.07,3.68),(2.32,2.94),(2.60,2.60))
            bore=((2.51,3.13),(2.82,2.82))
        if ports:
            for u,v in bore:
                r.cut(a,b,u,v,"return")
                if u!=v:r.cut(b,a,u,v,"return")
        for l,w in skin:
            trims.append((a,b,l,w))
            if l!=w:trims.append((b,a,l,w))
    for t in trims:r.cut(*t)
    for d in ports:band(r,d)
    if outer==1.5:
        # The grip has an actual recess in the forward mounting bar.
        # Its continuous lower lip and inner saddle still enclose the bore.
        r.layer((3.86,13.93,0,12.14,16,.91),None)
    for d in ports:opening(r,d)
    return list(r.rectangles())


def ferrule(m):
    # A through-wall flashing, flush with masonry. Its inner edge overlaps the
    # actual tube wall, never the clear lumen.
    m.part("sleeve")
    for d in (2,3):
        for x,y,X,Y in ((0,0,2.12,16),(13.88,0,16,16),(2.12,0,13.88,2.12),(2.12,13.88,13.88,16)):
            part(m,d,(x,y,1.6),(X,Y,2.15),"air_rim","air_silver")
        # Turn the flashing into the three bevels of the tube. A square
        # opening alone leaves four thin diagonal light leaks at the shoulders.
        for sx,sy in product((False,True),repeat=2):
            for u,a,b in ((2.12,2.42,3.04),(2.42,2.68,2.68),(2.68,3.04,2.42)):
                x,X=(16-a,16-u) if sx else (u,a)
                y,Y=(16-b,13.88) if sy else (2.12,b)
                part(m,d,(x,y,1.6),(X,Y,2.15),"air_rim","air_silver")
        for x,y in product((.35,14.85), repeat=2):
            part(m,d,(x,y,1.31),(x+.80,y+.80,1.75),"air_steel","air_bolt")
    m.part("body")


# Canonical joints and the rotations available to vanilla multipart models.
# A second T is needed when the two opposed arms are vertical.
JOINTS={
    "wall":(), "cap":(2,), "body":(2,3), "bend":(2,5),
    "tee":(2,4,5), "upright":(2,3,5), "tripod":(1,2,5),
    "cross":(2,3,4,5), "fork":(1,2,3,5),
    "five":(1,2,3,4,5), "six":(0,1,2,3,4,5),
}


def variants():
    result={}
    for name,ports in JOINTS.items():
        for x,y in product(range(4),repeat=2):
            mask=0
            for d in ports:
                for _ in range(x):d=(3,2,0,1,4,5)[d]
                for _ in range(y):d=(0,1,5,4,2,3)[d]
                mask|=1<<d
            rot={}
            if x:rot["x"]=90*x
            if y:rot["y"]=90*y
            result.setdefault(mask,(name,rot))
    assert set(result)==set(range(64)),sorted(set(range(64))-set(result))
    return result


def states():
    gallery=variants()
    used={item[0] for item in gallery.values()}
    for kind in ("duct","grille","damper","blower"):
        sections,overrides=[],[]
        for n,s in enumerate(P.SERIES):
            path=PREF+s+"_"+kind+"_"
            overrides.append(dict(predicate=dict(custom_model_data=n+1),model=path+"kit"))
            def add(name,test,rot):
                sections.append(dict(when=dict(series=s,**test),apply=dict(model=path+name,**rot)))
            if kind=="duct":
                for mask,(name,rot) in sorted(gallery.items()):
                    flags={label:str(bool(mask&1<<n)).lower() for n,label in enumerate(D)}
                    add(name,flags,rot)
                    if name=="body":add("sleeve",flags|dict(sleeve="true"),rot)
                for side in D[2:]:
                    for shaft in ({"up":"true"},{"up":"false","down":"true"}):
                        add("steps",{side:"false",**shaft},P.DIRECTIONS[side])
            else:
                for face,rot in P.DIRECTIONS.items():
                    if kind=="blower" and face in ("up","down"):continue
                    add("body",dict(facing=face),rot)
                    if kind!="blower":add("sleeve",dict(facing=face,sleeve="true"),rot)
        P.write(P.ART/("blockstates/"+kind+".json"),dict(multipart=sections))
        P.write(P.ART/("models/item/"+kind+".json"),dict(parent=overrides[0]["model"],overrides=overrides))
    return used


def main():
    used=states()
    for series in P.SERIES:
        paint(series)
        manifold_art.paint(series)
        for kind in ("duct","grille","damper","blower"):
            m=Press(series,kind)
            if kind=="duct":
                for name,ports in JOINTS.items():
                    if name in used:m.part(name).items.extend(shell(ports))
                ferrule(m)
                kit=air_finish.duct(m,JOINTS,used)
            elif kind=="blower":
                kit=air_finish.blower(m)
            else:
                m.items.extend(shell((2,3),1.5))
                ferrule(m)
                kit=air_finish.shutter(m)
            manifold_art.assembly(m,kit)


if __name__=="__main__":
    main()
