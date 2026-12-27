"""Shape sightlines in the approved cross-section. Coordinates use W11 x,y,north.
Never change the mask, the route clearance, any physical cache or control."""
from loom import *
from math import *
stone=set('deepslate polished_deepslate cobbled_deepslate polished_basalt deepslate_bricks deepslate_tiles stone tuff'.split())
trim=set('dark_oak_wood stripped_dark_oak_wood dark_oak_log stripped_spruce_wood stripped_spruce_log spruce_log spruce_planks dark_oak_planks mangrove_planks'.split())
ice=set('blue_ice packed_ice light_blue_terracotta blue_terracotta light_blue_stained_glass cyan_stained_glass dark_prismarine cyan_terracotta'.split())
metal=set('waxed_cut_copper waxed_copper_block waxed_copper_grate waxed_chiseled_copper waxed_oxidized_cut_copper copper_bulb'.split())
ornament=set('light ochre_froglight sea_lantern soul_lantern lantern chain snow_block snow dark_oak_fence orange_terracotta red_terracotta red_wool'.split())
carve=stone|trim|ice|ornament|metal|{'air','polished_andesite'}
dark='stripped_dark_oak_wood';brass='waxed_cut_copper';pin='waxed_chiseled_copper'
lit='ochre_froglight';sea='sea_lantern'
patch={}
# The far edge of the large 00_02 fixture protrudes two cells from its origin.
barriers={(-2,50,44)}
for r in rows('snow.tsv'):
    if r[0] in ('gate','loot','use','prop','sign'):
        x,y,d=map(int,r[1:4])
        size=2 if r[0]=='gate' else 1
        for i in range(-size,size+1):
            for j in range(-size,size+1):
                for h in range(-1,5):barriers.add((x+i,y+h,d+j))
for x,y,d in path:
    for i in (-1,0,1):
        for j in (-1,0,1):
            for h in range(-1,3):barriers.add((x+i,y+h,d+j))
for x in range(22,28):
    for y in range(-20,8):
        for d in range(55,60):barriers.add((x,y,d))
inlay={tuple(map(int,s.split('\t')[:3])) for s in gzip.decompress((BUNDLE/'inlay.tsv.gz').read_bytes()).decode().splitlines()}
def put(x,y,d,name,allowed=carve):
    key=x,y,d
    if key in barriers or key in inlay:return False
    old=block(*key)
    if old=='skip' or old not in allowed:return False
    if old==name:patch.pop(key,None)
    else:patch[key]=old,name
    return True
def empty(x,y,d,name):
    if (x,y,d) not in patch:return put(x,y,d,name,{'air','light'})
def porch():
    # Snow roof, overhanging fir boughs, tall timber knee braces and four lamps on real beams.
    for s in (1,-1):
        for i in range(1,6):
            y=77-i//2
            put(s*i,y,-5,'stripped_spruce_wood',{'spruce_leaves','air','spruce_log'})
            put(s*i,y+1,-5,'snow_block',{'air','snow','snow_block'})
            if i in (2,4):put(s*i,y-1,-5,'lantern[hanging=true]',{'air','lantern'})
        for j in range(3):
            put(5*s,72+j,-4,brass if j==0 else 'stripped_spruce_wood')
        put(4*s,74,-4,'stripped_dark_oak_wood')
        put(3*s,75,-4,brass)
        put(2*s,75,-4,dark)
        for t in range(6,15):
            # keep the lean-to out of the walking profile
            for i in range(4,8):
                x=i*s
                h=69+int((t-6)*.57)+int(1.7*cos(t*.76+i))
                for j in range(65,h+1):
                    m='snow_block' if j==h else ('tuff' if (i+t+j)%5 else 'cobbled_deepslate')
                    empty(x,j,-t,m)
    put(0,77,-5,dark,{'air','spruce_leaves','spruce_log'})
    put(0,78,-5,'snow_block',{'air','snow'})
def protect_room(x,y,d):
    for key,(a,b,c,w,h) in rooms.items():
        if abs(a-x)<=w and abs(c-d)<=h and b-1<=y<=b+6:return True
    return False
def archwalk(axis,begin,end,centre,act,low,high):
    # Identified spans only. Uprights, real fence and a narrow glazed guard cap.
    def coord(n,offset):
        return (n,centre+offset) if axis=='x' else (centre+offset,n)
    for n in range(begin,end+1):
        i,k=coord(n,0)
        floors=[y for y in range(low,high+1) if (i,y,k) in path]
        if len(floors)!=1:continue
        y=floors[0]
        pier=n in (begin,end) or (n-begin)%6==0 and end-n>=3
        for s in (-1,1):
            u,v=coord(n,2*s)
            if (u,y,v) in barriers or protect_room(u,y,v):continue
            if block(u,y,v) not in carve:continue
            # Open up the rock behind the reveal. Never hollow the outer shell or a neighbour.
            for j in range(2,8):
                x,d=coord(n,j*s)
                for h in range(-2 if j>=4 else 0,7):
                    if protect_room(x,y+h,d):continue
                    if j>=4 and block(x,y+h,d) not in stone|{'light','air'}:continue
                    if h<0 and (x,y+h+1,d) in path:continue
                    put(x,y+h,d,'air')
            if pier:
                for h,m in enumerate((pin,dark,dark,lit if act!=2 else sea,brass,'dark_oak_wood')):
                    put(u,y+h,v,m)
                for h in range(1,4):
                    x,d=coord(n,3*s)
                    put(x,y+h,d,'stripped_spruce_wood' if h!=3 else 'dark_oak_wood')
            else:
                join='east=true,west=true' if axis=='x' else 'north=true,south=true'
                put(u,y,v,'dark_oak_fence['+join+']')
                put(u,y+1,v,'frosttheatre:rope_guard[axis='+('x' if axis=='x' else 'z')+']')
                if (n-begin)%6==3:
                    for h in range(2,5):put(u,y+h,v,'chain')
            put(u,y+4,v,dark if not pier else brass)
            x,d=coord(n,s)
            # Replace low lintels with a higher timber arch, never alter a stair.
            if not pier:
                for h in range(4,7):put(x,y+h,d,'air')
            else:
                put(x,y+4,d,'stripped_spruce_wood')
                put(x,y+5,d,dark)
        if not pier:
            for h in (4,5,6):put(i,y+h,k,'air')
        else:
            put(i,y+4,k,lit if act!=2 else sea)
            put(i,y+5,k,dark)
def bridges():
    # The upper and lower balcony cross the fault on different levels.
    for lo,hi,c in [(69,75,34),(71,76,71),(87,91,71),(86,90,51),(103,108,51)]:
        archwalk('x',lo,hi,c,2,31,37)
    for lo,hi,c in [(42,64,64),(40,45,96),(57,64,96),(41,45,114)]:
        archwalk('d',lo,hi,c,2,31,37)
    for lo,hi,c in [(51,61,57),(77,87,57),(51,63,78),(51,65,35),(30,37,35)]:
        archwalk('x',lo,hi,c,4,3,6)
    archwalk('d',65,72,69,4,3,6)
    archwalk('x',23,27,51,1,47,47)
    archwalk('x',73,81,38,5,-18,-18)
    archwalk('x',20,26,57,3,16,16)

def colonnade():
    # Three arched turquoise sculpture niches on the ice gallery's east wall.
    fit=carve|set('black_wool gray_wool light_gray_wool white_wool polished_blackstone_bricks'.split())
    for i,d in enumerate(range(67,76)):
        middle=(i%3)==1
        for y in range(37,43):
            name=pin if y==37 else 'blue_ice' if middle else 'dark_prismarine'
            if y==41 and middle:name=sea
            if y==42:name='polished_deepslate'
            put(119,y,d,name,fit)
            if y<42:put(118,y,d,'air',fit)
        if middle:put(118,36,d,sea,fit)
    for d in (66,76):
        for y in range(37,43):put(118,y,d,brass if y in (37,41) else 'polished_deepslate',fit-{'air'})
def fault():
    # Turn isolated ice into stepped luminous cataracts behind the bridges, leaving the rift open.
    rng=random.Random(4798)
    for x0,d0,y0,height,r in ((71,45,19,32,4),(60,48,-32,45,3),(30,49,26,27,3),(49,42,-18,24,2),
                               (84,69,6,36,3),(89,39,24,23,2),(11,51,-28,39,3),(38,64,-26,32,2)):
        for t in range(-r,r+1):
            width=r-abs(t)
            lower=y0+abs(t)*2+rng.randint(-1,4)
            upper=y0+height-abs(t)+rng.randint(-1,1)
            for y in range(lower,upper+1):
                d=d0+(y-y0)//13+abs(t)//2
                x=x0+t
                if protect_room(x,y,d):continue
                if block(x,y,d) not in ice|{'air','light'}:continue
                name='blue_ice' if (t+y//4)%4 else 'packed_ice'
                if width==0:name='packed_ice'
                if (y-lower)%9==2 and t%2==0:
                    empty(x,y,d+1,sea)
                    name='cyan_stained_glass'
                elif width>0 and (t+2*y//3)%4==3:name='light_blue_stained_glass'
                if (x,y,d) not in patch:put(x,y,d,name,ice|{'air','light'})
                if t%2==0 and y%6==0 and not protect_room(x,y,d-1):empty(x,y,d-1,'light[level=12]')
            for j in range(3+width):
                if not protect_room(x0+t,lower,d0-j):empty(x0+t,lower,d0-j,'packed_ice' if j<2 else 'blue_ice')
    # Irregular icicles over the coloured fronts. Respect the room openings.
    for key in ('in','check','dolls','rags','springs','up','secret','glass','west','low','duo','rope','tune','side'):
        x,y,d,w,h=rooms[key]
        for j in range(-w,w+1):
            if rng.random()>.57:continue
            u=x+j;v=d-h-2
            top=y+(8 if w>=6 else 6)-max(0,abs(j)-(w-3))
            if top>56:continue
            for z in range(v,v+3):empty(u,top,z,'snow_block' if y>28 else 'tuff')
            for n in range(rng.randint(1,4)):
                if not protect_room(u,top-n-1,v):empty(u,top-n-1,v,'blue_ice' if n<1 else 'packed_ice')
def stage():
    # Three recessed windows in the actual front of the proscenium. The only gilt
    # mask is the articulated one above the drapes. Keep the enclosing oak rib.
    arch=carve|set('gold_block crimson_planks black_concrete red_nether_bricks nether_wart_block'.split())
    for i in range(-6,7):
        x=103+i
        for h in range(7):
            y=h-18
            off=abs((i+2)%4-2)
            cap=6-int(off==1)-int(abs(i)>=3)
            pane=off<2 and 0<h<=cap
            if pane:
                front='light_blue_stained_glass' if off==0 else 'cyan_stained_glass'
                back=sea if not off or h in (1,4) else 'blue_ice'
            else:
                front=brass if h==0 or h==1 and off==2 else dark if off==2 else 'dark_prismarine'
                back='polished_deepslate'
            assert put(x,y,70,front,arch),(x,y,block(x,y,70))
            put(x,y,71,back,arch)
    # Focus a few warm pools on the playing surface. No new solid collision.
    for x in (93,113):
        for d in (55,69):
            empty(x,-28,d,'light[level=13]')
    # Clusters of real footlights sunk into the stage edge beyond the actors' strike lanes.
    for s in (-1,1):
        for n in (54,59,64,69):
            for j in range(-1,2):
                put(103+s*11,-32,n+j,lit if j==0 else brass,carve-{'air','light'})
def write():
    porch();bridges();colonnade();fault();stage()
    from elevation import facades
    facades()
    import rift
    rift.build()
    import flanks
    flanks.make()
    assert not (set(patch)&barriers)
    assert not(set(patch)&inlay)
    rows=[]
    for p,(old,new) in sorted(patch.items()):
        if old=='dark_oak_fence' and new=='air':continue
        assert old!='skip' and all(v not in old for v in ('barrel','chest','shulker','sign','spawner','iron_bars'))
        x,y,d=p
        rows.append(f'{x}\t{y}\t{d}\t{old}\t{new}\n')
    print(len(rows),'authored scenery changes',Counter(new for old,new in patch.values()).most_common(6))
    (BUNDLE/'vaults.tsv.gz').write_bytes(gzip.compress(''.join(rows).encode('ascii'),mtime=0))
if __name__=='__main__':
    sys.modules['grotto']=sys.modules[__name__]
    write()
