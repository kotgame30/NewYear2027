"""Reproducible 16-pixel swatches and a finite patch of solid finish blocks.
No world writes here. Derive only from the shipped sculpture mask."""
from survey import *
import random,struct
from collections import Counter
BUNDLE=RES/'assets/frosttheatre/decor'
def atlas():
    # 8x4 sheets. Tiles 16 and 17 are self-lit in SnowRenderer.
    colors=('181627 332643 59253c 882337 c53743 ef6051 78361c a55926 '
            'd58832 fbc259 fff0af 503f2d e6c58e f5e6c6 c6dbe0 96b1ca '
            'ffcd69 9bf6ff 163044 195766 288185 47b1a6 7bdad2 416179 '
            '532653 953361 d16873 352020 5d3525 89472e b68859 12131d').split()
    rng=random.Random(14973)
    def rgb(tile,x,y):
        c=bytes.fromhex(colors[tile])
        # Two-pixel weave, hammered gilt, enamel and grain.
        grain=rng.choice((-7,-4,-1,0,1,1,3,6))
        if tile in (2,3,4,5,24,25,26):
            grain+=(-13,-6,9,13,8,-2,-7,-9)[x%8]+(2 if (x+y)%3==0 else -2)
        elif tile in (6,7,8,9,10,11,16):
            grain+=(10 if (x+2*y)%13<2 else -3)+(7 if (x-y)%7==0 else 0)
        elif tile in (14,15,17,18,19,20,21,22,23):
            grain+=17 if (x-y)%13<2 else -6 if (x+y)%9<2 else 1
        elif tile in (27,28,29,30):
            grain+=(-11,-1,0,4,9,-2,-5,1)[(y+x//9)%8]
        if x==0 or y==0:grain+=16
        if x==15 or y==15:grain-=17
        return bytes(min(255,max(0,a+grain)) for a in c)
    raw=b''.join(b'\0'+b''.join(rgb(x//16+y//16*8,x%16,y%16) for x in range(128)) for y in range(64))
    def part(tag,b):return struct.pack('>I',len(b))+tag+b+struct.pack('>I',zlib.crc32(tag+b))
    png=b'\x89PNG\r\n\x1a\n'+part(b'IHDR',struct.pack('>IIBBBBB',128,64,8,2,0,0,0))+part(b'IDAT',zlib.compress(raw,9))+part(b'IEND',b'')
    (BUNDLE/'marquetry.png').write_bytes(png)
if __name__=='__main__':atlas()

def finish():
    data={}
    allowed=set(('stripped_spruce_wood spruce_planks stripped_oak_wood dark_oak_planks mangrove_planks red_wool '
               'crimson_planks dark_oak_log stripped_dark_oak_wood stripped_mangrove_wood polished_andesite '
               'light_blue_terracotta red_terracotta red_nether_bricks dark_prismarine waxed_cut_copper '
               'polished_deepslate orange_terracotta deepslate_tiles nether_wart_block waxed_copper_block '
               'light_gray_terracotta spruce_log deepslate_bricks').split())
    keep={tuple(map(int,r[1:4])) for r in rows('snow.tsv') if r[0] in ('gate','loot','use','prop')}
    def put(i,j,k,m):
        p=i,j,k
        old=block(*p)
        if old in allowed and old!=m and p not in keep:
            data[p]=(old,m)
    glow='ochre_froglight';sea='sea_lantern';brass='waxed_cut_copper'
    crest='waxed_chiseled_copper';jade='dark_prismarine';gold='yellow_terracotta'
    # Alternate act-specific architraves, illuminated corner mouldings and marquetry.
    palettes=[('dark_oak_planks','stripped_mangrove_wood',brass,glow),
              (jade,'cyan_terracotta','waxed_oxidized_cut_copper',sea),
              ('crimson_planks','red_nether_bricks','purple_terracotta',glow),
              ('deepslate_tiles','polished_blackstone_bricks',brass,glow),
              ('stripped_dark_oak_wood','red_nether_bricks','stripped_mangrove_wood',glow)]
    for key,(x,y,d,w,h) in rooms.items():
        if key in ('box','out','stage','step','train','lift','booth','machine','cat','light1','light2','masks'):continue
        chapter=0 if y==47 else 1 if y>20 else 2 if y>10 else 3 if y>0 else 4
        dark,velvet,band,lit=palettes[chapter]
        for sx,sd,r in ((1,0,h),(-1,0,h),(0,-1,w),(0,1,w)):
            for a in range(-r+1,r):
                xx=x+sx*w+sd*a;dd=d+sd*h+sx*a
                if block(xx,y+2,dd) not in allowed:continue
                if block(xx-sx,y+2,dd-sd)!='air':continue
                if abs(a)==r-2:
                    for m,material in enumerate((dark,crest,lit,brass,dark)):
                        put(xx,y+m,dd,material)
                elif abs(a)>=2:
                    put(xx,y,dd,dark)
                    put(xx,y+1,dd,band)
                    put(xx,y+4,dd,dark)
                elif abs(a)==1:put(xx,y+3,dd,band)
        for sx in (-1,1):
            for sd in (-1,1):
                for i in range(1,w-1):
                    for j in range(1,h-1):
                        edge=min(w-i,h-j)
                        xx=x+sx*i;dd=d+sd*j
                        if block(xx,y,dd)!='air':continue
                        if edge==2:
                            marker=(w-i==2 and h-j==2)
                            put(xx,y-1,dd,crest if marker else dark)
                        elif edge==3 and abs(i-j)==0:put(xx,y-1,dd,band)
                if w>5 and h>5:
                    put(x+sx*(w-3),y-1,d+sd*(h-3),lit)
        if key in ('jump','guard','duo','guardcloth'):
            for i in range(-w+1,w):
                for j in range(-h+1,h):
                    dist=math.hypot(i,j)
                    if 3.75<dist<4.6:put(x+i,y-1,d+j,brass if (i*j)%3 else band)
                    if abs(i)+abs(j)==3:put(x+i,y-1,d+j,velvet)
            put(x,y-1,d,crest)
    # Backstage parquet: brass, smoked oak and tide-green enamel.
    for i in range(-10,11):
        for j in range(-12,10):
            x=103+i;d=64+j
            radius=math.hypot(i,j)
            if radius>9.6:continue
            if radius>8.5:m=brass if abs(i*j)%3 else 'stripped_mangrove_wood'
            elif radius>7.72:m=jade
            elif 5.86<radius<6.68:m='stripped_dark_oak_wood'
            elif abs(i)==abs(j) and abs(i)>=3:m='stripped_oak_wood'
            elif abs(i)+abs(j)==3:m='stripped_mangrove_wood'
            elif (not i or not j) and radius>=3:m=brass if radius!=5 else crest
            elif (abs(i),abs(j)) in ((3,2),(2,3)):m='stripped_oak_wood'
            else:continue
            if abs(i)==abs(j)==6:m=glow
            put(x,-32,d,m)
    # A thin footlight line guides back from dead ends and lights the stair landings.
    for x,y,d in path:
        if y<=-19 or y>=55 or not (x%5==0 or d%5==0):continue
        if any(abs(x-i)<=w and abs(d-k)<=h and abs(j-y)<4 for i,j,k,w,h in rooms.values()):continue
        if block(x,y-1,d)!='stripped_spruce_wood':continue
        for dx,dz in ((1,0),(0,1)):
            if (x-dx,y,d-dz) in path and (x+dx,y,d+dz) in path and (x*dx+d*dz)%6==0:
                for s in (-1,1):
                    i,k=x+dz*s,d+dx*s
                    if block(i,y,k)=='air':put(i,y-1,k,sea if y>20 and y<40 else glow)
    from spans import portal
    data={p:v for p,v in data.items() if not portal(*p)}
    # Plain text contents with a stable GZIP header.
    raw=''.join(f'{x}\t{y}\t{d}\t{old}\t{new}\n' for (x,y,d),(old,new) in sorted(data.items()))
    (BUNDLE/'inlay.tsv.gz').write_bytes(gzip.compress(raw.encode('ascii'),mtime=0))
    print(len(data),'checked finish cells',Counter(v for _,v in data.values()))
if __name__=='__main__':finish()
