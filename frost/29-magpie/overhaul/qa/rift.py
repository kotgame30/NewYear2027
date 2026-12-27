"""The visible fly tower. New walks stay on one side of each original progress gate."""
from elevation import *
from spans import spans
approved=finish|set('stripped_dark_oak_log polished_blackstone polished_blackstone_bricks chiseled_copper dark_oak_fence oxidized_chiseled_copper exposed_chiseled_copper weathered_chiseled_copper'.split())
reserved=set()
def place(x,y,d,name):
    k=x,y,d
    if k in barriers or k in inlay or block(*k) not in approved:
        raise ValueError(('Invalid bridge cell',k,block(*k),name))
    put(*k,name,approved)
    reserved.add(k)
def honey(x,y,d,name,allowed=approved):
    if (x,y,d) not in reserved:put(x,y,d,name,allowed)
def beam(x,y,d,h):
    for j in range(h):
        honey(x,y-j,d,pin if j==0 else brass if j%8==0 else dark,{'air','light'})
def spandeck(span):
    deck=span.surface(1);outer=span.surface(2);rail=outer-deck
    a,b=span.left,span.right
    cold=span.id=='gallery'
    glow=sea if cold else lit
    for x,d in sorted(outer):
        edge=(x,d) in rail
        y=span.heights[x]
        last=span.landings[int(x>(a+b)//2)]
        if d>=last and edge:continue
        # The broad higher edge on a stair is at the same level as the first flat board.
        step=span.steps.get(x)
        material='spruce_planks' if cold else 'stripped_spruce_wood'
        if step:material='spruce_stairs[facing='+('east' if step>0 else 'west')+']'
        elif x%5==1 and d==span.d:material=pin
        elif (x+d)%8==2:material='stripped_oak_wood'
        if edge:material='stripped_dark_oak_wood'
        place(x,y-1,d,material)
        if not edge:
            for j in range(4):place(x,y+j,d,'air')
            continue
        if d>=last-1:
            for j in range(5):honey(x,y+j,d,glow if j==2 else brass if j in (1,3) else dark)
            continue
        # A continuous 1.5 m rail, glazed to two metres at stair changes.
        conn=[]
        for i,k,key in ((1,0,'east'),(-1,0,'west'),(0,1,'north'),(0,-1,'south')):
            if (x+i,d+k) in rail or d+k==last and not i:conn.append(key+'=true')
        join='['+','.join(conn)+']' if conn else ''
        turn=x in (a-2,b+2) and d==span.d-2
        peg=(d==span.d-2 or d==span.d+2) and x in (
            (62,67,76,82,87,93,99,105,110) if cold else (28,33,39,45,50,53))
        peg|=(x in (a-2,b+2,a+2,b-2) and d-span.d in (6,12,18))
        if turn or peg:
            place(x,y,d,pin)
            place(x,y+1,d,'dark_oak_fence')
            place(x,y+2,d,'soul_lantern' if cold and x%3!=0 else 'lantern')
            beam(x,y-2,d,3)
            for i in (-1,1):
                if (x+i,d) in rail:honey(x+i,y-2,d,brass,{'air','light'})
            honey(x,y-3,d+(-1 if d<=span.d else 1),'light[level=13]',{'air','light'})
        else:
            place(x,y,d,'dark_oak_fence'+join)
            if step or x+1 in span.steps or x-1 in span.steps:
                place(x,y+1,d,'frosttheatre:rope_guard[axis=x]')
            elif d<last-2:place(x,y+1,d,'air')
        if x%4==1:honey(x,y-2,d,'stripped_spruce_wood',{'air','light'})
    for x,y,d in span.way():
        if d>span.d and (d-span.d)%4==2:honey(x,y+3,d,'light[level=13]',{'air'})
        if d==span.d and (x-a)%6==0:
            for j in (-1,0,1):honey(x,y-2,d+j,dark,{'air','light'})
            honey(x,y-3,d,glow,{'air','light'})
    # Bolt the lintels into the wall. Keep a minimum of three metres clear.
    for x,d in zip((a,b),span.landings):
        y=span.heights[x]
        for j in range(-2,3):
            honey(x+j,y+4,d-2,pin if abs(j)==2 else dark)
            honey(x+j,y+4,d-3,glow if j==0 else brass if abs(j)==2 else dark)
            honey(x+j,y+5,d-3,'dark_prismarine' if cold else 'stripped_spruce_wood')
        for s in (-1,1):
            for h in range(5):
                honey(x+s*2,y+h,d-3,brass if h in (0,3) else dark)
def cataract(x0,d0,y0,height,width,seed):
    """Stepped basins and backlit blue ice with cut-in, crystal-bright vertical highlights."""
    rng=random.Random(seed)
    for i in range(-width,width+1):
        x=x0+i
        steep=abs(i)/width
        lower=y0+round(9*steep**3)+rng.randint(-2,3)
        upper=y0+height-round(7*steep)+rng.randint(-2,3)
        ledge=rng.randint(0,3)
        for y in range(lower,upper):
            d=d0+int((y-y0)/18)+round(2*steep**2)+ledge//3
            if (x,y,d) in reserved or protect_room(x,y,d):continue
            iceface=abs(i)<width-1 or (i+y//7)%3==1
            if not iceface:
                honey(x,y,d,'tuff' if (i+y//4)%4==0 else 'deepslate',{'air','light'})
                continue
            name='blue_ice' if i%3 else 'packed_ice'
            if (2*y//5+i)%5 in (0,2):name='light_blue_stained_glass'
            if i%4==0 and y%14<6:name='cyan_stained_glass'
            honey(x,y,d,name,{'air','light'})
            honey(x,y,d+1,sea if i%3==0 and y%4==1 else 'blue_ice',{'air','light'})
            if i%4==0 and y%5==1:honey(x,y,d-1,'light[level=15]',{'air','light'})
            if (y-y0)%18==0:
                for k in range(1,4):
                    honey(x,y,d-k,'packed_ice' if k==1 else 'blue_ice',{'air','light'})
                if abs(i)<width-1:
                    honey(x,y-1,d-3,'cyan_stained_glass',{'air','light'})
                    for h in range(2,2+ledge):honey(x,y-h,d-3,'blue_ice',{'air','light'})
    for n in range(5):
        for x in range(x0-width+n,x0+width+1-n):
            for j in range(-1,7-n):
                honey(x,y0-n,d0-j,('light_blue_stained_glass' if n==0 else 'blue_ice' if n<3 else 'tuff'),{'air','light'})
def frame():
    # An open, bolted tower behind the main axle, with independent stepped knee braces.
    for x in (65,78):
        for y in range(-35,29):
            for d in (12,13):
                honey(x,y,d,pin if y in (-27,-14,-2,11,26) else 'stripped_spruce_log' if d==13 else dark,{'air','light'})
            if (y+27)%12==0:
                for s in (-1,1):
                    for j in range(1,5):
                        u=x+j*s
                        honey(u,y+j,12,brass if j==1 else dark,{'air','light'})
                        honey(u,y+j-1,12,'stripped_spruce_wood',{'air','light'})
                honey(x,y,11,lit,{'air','light'})
                honey(x,y-1,11,brass,{'air','light'})
    for x in range(62,82):
        honey(x,25,12,dark,{'air','light'})
        honey(x,24,12,pin if x%5==0 else 'stripped_spruce_wood',{'air','light'})
        honey(x,21,12,dark,{'air','light'})
        for y in (-24,-8,4,16):
            if 65<=x<=78:honey(x,y,14,brass if x%5==0 else dark,{'air','light'})
            if x%6==0:honey(x,y,13,'light[level=13]',{'air','light'})
def build():
    for s in spans:spandeck(s)
    # Separate from every existing key, inventory and mandatory route.
    for d in range(4,11):
        place(40,10,d,'gray_concrete')
        place(40,11,d,pin if d in (4,7,10) else dark)
    for d in (5,9):
        for y in range(6,10):
            place(40,y,d,pin if y in (6,7,9) else dark)
    for x in (39,41):
        for d in (5,9):
            # The west lamp is a standing lantern above this cell. A slim post
            # carries its base while leaving the selector on the central pier in sight.
            place(x,7,d,'dark_oak_fence' if x==39 else 'air')
    # W11 left a 1x1 shaft beside two projecting jambs in the curtain room.
    # Close its mouth with a lit copper post. It has no side entrance or loot.
    for y,m in enumerate((pin,dark,dark,brass,lit,dark),3):place(81,y,30,m)
    frame()
    cataract(42,13,-37,90,6,4127)
    cataract(7,30,-35,83,4,233)
    cataract(105,23,2,47,3,308)
    cataract(93,20,-3,36,3,123)
    vault();theatre_arch()
    # Hero vista from each bridge is lit from below, with the old wall still continuous.
    for x,d in ((19,25),(29,19),(53,18),(82,26),(106,24),(36,20),(75,15),(60,14)):
        for y in range(-31,49,6):honey(x,y,d,'light[level=13]',{'air','light'})
def vault():
    """Shape and illuminate the reverse view from the two public bridges.
    Keep the centre of the original viewing wedge completely free."""
    rng=random.Random(6526762)
    for x in range(0,125):
        for y in range(-34,55):
            d=next((k for k in range(-44,7) if block(x,y,k)=='air'),None)
            if d==None or (abs(x-62)<=10 and -3<=y<=20 and d< -26):continue
            depth=int(1.43+1.18*cos(.271*x+.44*sin(.26*y))+.867*sin(1.21*x+y*.071)+.555*cos(.23*y+rng.random()*.6))
            blue=(x+y//36)%26 in (0,1,2,3,4) and y> -24+x%5
            shingle='tuff' if x%4==0 else 'polished_basalt' if x%3==0 else 'deepslate'
            if x%16==0:shingle='deepslate_bricks'
            for n in range(depth+1):
                k=d+n
                if k>2:continue
                if y>=30 and k>0 and x<15:continue
                mat=shingle if n==depth else 'deepslate'
                if blue:
                    mat='blue_ice' if (x+y//5)%3 else 'packed_ice'
                    if n==depth and (y//3+x)%4==0:mat='light_blue_stained_glass'
                    if n==depth-1 and x%2==0 and y%8==4:mat=sea
                elif x%17==0 and y%7==0:mat='cobbled_deepslate'
                if (x,y,k) not in patch:honey(x,y,k,mat,{'air'})
            if x%6==0 and y%7==1 and d+depth<2:
                p=x,y,d+depth+2
                if p not in patch:honey(*p,'light[level='+('14' if blue else '9')+']',{'air','light'})
    for x,y,d,height in ((16,33,1,41),(24,38,-1,50),(88,39,-9,30),(103,43,-5,45),(117,34,2,34)):
        for t in range(height):
            honey(x,y-t,d,'chain',{'air','light'})
            if t%13==9:
                for i in (-1,1):
                    honey(x+i,y-t,d,brass,{'air','light'})
                    honey(x+i,y-t-1,d,'soul_lantern[hanging=true]',{'air','light'})
    for x in range(15,116,7):
        for k in range(3):
            u=x+k
            d=-2 if u<35 else -9 if u<107 else -3
            top=next((j for j in range(57,36,-1) if block(u,j,d)=='air'),None)
            if not top:continue
            for y in range(top,top-(4+int(4*abs(sin(x)))+rng.randint(0,3)-2*k),-1):
                honey(u,y,d,'blue_ice' if k!=1 else 'packed_ice',{'air','light'})
            honey(u,top-5,d+1,'light[level=12]',{'air','light'})

def theatre_arch():
    # An external proscenium on the reverse side of the upper seats.
    for i in range(-16,17):
        x=103+i
        h=-4-max(0,abs(i)-6)//2-max(0,abs(i)-12)
        for k in (21,22,23):
            for j in range(3):
                mat=dark if j==0 else 'stripped_mangrove_wood' if j==1 else 'crimson_planks'
                if j==1 and i%4==0:mat=lit
                honey(x,h-j,k,mat,{'air','light'})
            if abs(i) in (14,15,16):
                for y in range(-24,h-1):
                    mat='stripped_spruce_log' if abs(i)==15 else dark
                    if y in (-10,-22,-24):mat=brass
                    if abs(i)==15 and y in (-13,-19):mat=lit
                    honey(x,y,k,mat,{'air','light'})
        for k in range(19,26):
            honey(x,-22,k,'stripped_spruce_wood' if k!=20 else pin if i%4==0 else dark,{'air','light'})
            honey(x,-23,k,'deepslate_tiles',{'air','light'})
            if k==19:honey(x,-21,k,lit if i%4==0 else brass,{'air','light'})
        if i%5==0:
            for y in (-20,h-3):honey(x,y,20,'light[level=14]',{'air','light'})
    for s in (-1,1):
        for i in range(1,7):
            for k in (21,22,23):
                honey(103+s*(14-i),-23-i,k,dark,{'air','light'})
                honey(103+s*(14-i),-24-i,k,brass if i%3==0 else 'stripped_spruce_wood',{'air','light'})
