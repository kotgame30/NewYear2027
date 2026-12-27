"""Final reversible V13 -> V14 pass for the upper lighting booth. The new
walk follows the cavern contour. No edits to the base mask, gates or lamps."""
from boxwalk import *
from loom import block,BUNDLE,path,rows
import gzip,collections
existing={}
for key in ('inlay','vaults'):
    for row in gzip.decompress((BUNDLE/(key+'.tsv.gz')).read_bytes()).decode('ascii').splitlines():
        x,y,d,old,new=row.split('\t')
        existing[int(x),int(y),int(d)]=new

def prior(k):return existing.get(k,block(*k))
wood='stripped_dark_oak_wood'
oak='stripped_spruce_wood'
red='stripped_mangrove_wood'
gilt='waxed_chiseled_copper'
rim='waxed_cut_copper'
brass='waxed_copper_block'
blue='dark_prismarine'
fire='ochre_froglight'
cold='sea_lantern'
post='dark_oak_fence'
guard='frosttheatre:rope_guard'
lights='light[level=13]'
velvet='crimson_planks'
base='polished_deepslate'
sky='light_blue_stained_glass'
steps=deck()
edge=rails()
work={}
def put(x,y,d,name):
    k=x,y,d
    source=prior(k)
    if k in work and work[k]!=name:raise ValueError(('twice',k,work[k],name))
    if source!=name:
        entry=34<=x<=37 and d==5 and k in existing
        if not (source=='air' or source.startswith('light[') or
                (entry and source.split('[')[0] in (wood,oak,post,guard))):
            raise ValueError(('site',k,source,name))
    work[k]=name
def openCell(x,y,d,name):
    k=x,y,d
    if k not in work and prior(k)=='air':put(x,y,d,name)
DIRS=((1,0,'east'),(-1,0,'west'),(0,1,'north'),(0,-1,'south'))
def platform():
    for x,d in sorted(steps):
        y=floor(d)
        if d in STAIRS:m='spruce_stairs[facing=south]'
        elif d==5:m=wood
        elif x>=56:
            dist=max(abs(x-63),abs(d+34))
            m=red if x==63 or d==-34 else oak if dist%2 else 'spruce_planks'
            if (abs(x-63),abs(d+34)) in [(4,2),(2,2),(0,4)]:m=gilt
            if (x,d)==(63,-34):m='red_glazed_terracotta[facing=north]'
        elif d>=-17:m=red if d%4==0 else oak if x%2 else 'spruce_planks'
        else:m=red if (x-d)%9 in (0,1) else oak if (x+d)%3 else 'spruce_planks'
        put(x,y-1,d,m)
        for h in range(4):assert prior((x,y+h,d))=='air' or d==5
        if d==5:
            for h in (0,1):put(x,y+h,d,'air')
    for x,d in sorted(edge):
        y=floor(d)
        if d==5 and x==37:y+=1
        put(x,y-1,d,wood)
        inlet=d==5
        arch= x in (34,37) and d in (4,-2,-8,-14)
        niche=(x==34 and d==-18) or (x==39 and d==-20)
        box=d==-38 or x==70 and d<=-33 or (x,d) in ((58,-32),(68,-31))
        if arch or niche or inlet or box:
            height=6 if box else 5 if arch or niche else 3
            for h in range(height):
                m=gilt if h in (0,height-1) else wood
                if h==2 and (arch or niche):m=fire if d!=-8 else cold
                if box:
                    m=red if h in (0,5) else velvet
                    if x in (55,56,60,63,66,69,70) or d!=-38:m=gilt if h in (0,5) else wood
                    if h==3 and x in (56,69):m=fire
                put(x,y+h,d,m)
            continue
        if (x,d) in ((57,-31),(58,-31)):
            # Consecutive inward corners: the steep approach can slip along
            # two half-rails. Finish the end of the run with a joined plinth.
            put(x,y,d,wood)
            put(x,y+1,d,rim)
            put(x,y+2,d,red)
            continue
        conn=[n+'=true' for i,k,n in DIRS if (x+i,d+k) in edge]
        assert len(conn)>=2,(x,d,conn)
        ring=False
        if d<=-16:
            ring=(x,d) in {(37,-16),(42,-23),(45,-19),(47,-28),(50,-24),(52,-33),(55,-29),
                            (59,-30),(67,-30),(60,-29),(66,-29),(69,-31),(70,-32)}
        if ring:
            for h,m in enumerate((gilt,post,fire,wood)):put(x,y+h,d,m)
        else:
            put(x,y,d,post+'['+','.join(conn)+']')
            if -14<=d<=4:put(x,y+1,d,guard+'[axis=z]')
    # New left and right calls. Switches sit on the south face of the solid lamp
    # stand, above the railing. Leave the two walking cubes below unobstructed.
    for x,glass in ((60,fire),(66,cold)):
        assert work[x,13,-29]==post and work[x,14,-29]==fire
        work[x,13,-29]=gilt
        work[x,14,-29]=glass
        put(x,13,-30,'lever[face=wall,facing=south]')
    # The arch spans both treads. A row of inlaid footlights connects the stair
    # to the operator's screen, with every bulb above the player's silhouette.
    for d in (4,-2,-8,-14):
        y=floor(d)
        for x in range(34,38):
            put(x,y-2,d,wood)
            if x in (35,36):
                put(x,y+4,d,red)
                put(x,y+5,d,oak)
            else:
                put(x,y+5,d,wood)
                for k in (-1,1):
                    openCell(x,y+4,d+k,red)
                    openCell(x,y+3,d+k,wood)
        # Beams and corbels go into the left cliff, never through it.
        for x in range(33,22,-1):
            if prior((x,y-2,d))!='air':break
            put(x,y-2,d,rim if x==33 else wood)
            if d in (4,-2) and x<=33:break
        for j in range(2):
            for x in range(34,37-j):
                openCell(x,y-3-j,d,wood if x<36-j else rim)
    # A recessed amber beacon at the end of each run of treads.
    for x,d in [(35,-13),(36,0),(39,-18),(42,-19),(46,-23),(50,-27),(54,-31)]:
        put(x,floor(d)+3,d,'light[level=12]')
def brackets():
    # Cross beams, anchored on the wall under the timberwork.
    for x0,d0 in [(37,-18),(41,-18),(45,-22),(49,-26),(53,-30),(57,-34),(61,-34),(65,-34),(69,-34)]:
        x=x0
        near=max(d for i,d in steps|edge if i==x and d< -13)
        for d in range(near,-44,-1):
            if prior((x,10,d))!='air':break
            openCell(x,10,d,rim if d==near else wood)
        for i in range(1,10):
            d=near-i
            if prior((x,10-i,d))!='air':break
            openCell(x,10-i,d,wood if i%4 else brass)
            openCell(x,11-i,d,oak)
    for x in range(55,71):
        openCell(x,10,-36,red)
        openCell(x,10,-32,wood)
        for d in range(-38,-31):
            openCell(x,18,d,wood if x in (55,60,66,70) or d in (-38,-32) else red)
            if d in (-36,-33) and x%3==0:openCell(x,17,d,fire)
    # The last railing sits in front of the box so the person at eye height
    # sees the full shaft, without a wall of glass or a lintel across the stage.
    for x in (58,59,67,68):
        for d in (-34,-33,-32):openCell(x,17,d,rim)
    # The moving gimbals occupy the space under the two front mounts.
    # No solid blocks in the swing volume or the central sight line.
    for d in (-31,-30):
        for x in (61,65):openCell(x,10,d,red)
def compileBox():
    platform()
    brackets()
    assert not(set(work)&path)
    for row in rows('snow.tsv'):
        if row[0] in ('gate','loot','use','prop','sign'):
            x,y,d=map(int,row[1:4])
            assert all((u-x)**2+(h-y)**2+(v-d)**2>9 for u,h,v in work)
    for x,d in steps:
        y=floor(d)
        for h in range(3):
            k=x,y+h,d
            assert work.get(k,prior(k)) in ('air','lever[face=wall,facing=south]'),k
    cells=[]
    for p,new in sorted(work.items()):
        x,y,d=p
        old=prior(p)
        assert not any(b in old+new for b in ('lantern[','soul_lantern','spawner','chest','barrel','shulker','sign','iron_bars'))
        kind='board' if (x,d) in steps and y==floor(d)-1 else 'trim'
        cells.append(f'{x}\t{y}\t{d}\t{old}\t{new}\t{kind}\n')
    assert sum(t.endswith('board\n') for t in cells)==len(steps)
    print('Box',len(cells),'placements,',len(steps),'floor cells,',len(edge),'boundary,',len(list(perimeter())),'outward edges')
    (BUNDLE/'booth.tsv.gz').write_bytes(gzip.compress(''.join(cells).encode('ascii'),mtime=0))
if __name__=='__main__':compileBox()
