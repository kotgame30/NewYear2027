"""Fly-gallery on the east wall and the rock returns below the theatre.

Only free cells inside the authored mask are used. The lower edge of the
observation walk remains walled by its continuous balustrade.
"""
from grotto import *

def edge(x,y,d,name):
    if (x,y,d) not in patch and not protect_room(x,y,d):
        empty(x,y,d,name)
def pin_chains():
    # Terminate every chandelier at an actual solid voxel, including the
    # chains where the reverse wall breaks away above the first cold lamp.
    for x,y,d,height in ((16,33,1,41),(24,38,-1,50),(88,39,-9,30),(103,43,-5,45),(117,34,2,34)):
        def built(y):
            return patch.get((x,y,d),(None,block(x,y,d)))[1].split('[')[0]
        top=y+1
        while built(top) in ('air','light'):
            top+=1
        assert built(top) not in ('skip','lantern','soul_lantern')
        for k in range(y+1,top):
            name=pin if k==top-1 else 'chain'
            assert put(x,k,d,name,{'air','light'})
        for k in (-1,1):
            edge(x+k,top-1,d,dark)
            edge(x+k,top-2,d,brass)
        edge(x,top-1,d-1,'light[level=11]')
        # Fine shafts of block light keep the cable legible at range.
        for k in range(y-height+3,top,8):
            edge(x,k,d-1,'light[level=9]')

def gallery():
    # A raked arcade on the east side. Massive shore braces at the ends
    # and three open arches, with the blue ice directly behind the brass.
    rng=random.Random(55819)
    for d in range(4,29):
        r=min((d-4)%8,8-(d-4)%8)
        x=123 if d<25 else 124
        for y in range(-32,50):
            ledge=(y%17==0)
            if y<-28+r*2 or y>45-r:
                edge(x-1,y,d,'polished_basalt' if d%3 else 'tuff')
            source=r>0 and (y+d//4)%6==0
            name='blue_ice' if (d+y//7)%3 else 'packed_ice'
            face='light_blue_stained_glass' if (d+y//6)%2 else 'cyan_stained_glass'
            if r==0:name='deepslate_bricks'
            edge(x+1,y,d,sea if source else name)
            edge(x,y,d,name if r==0 or (3*y//5+d)%5==0 else face)
            if ledge or r==0:edge(x-1,y,d,'deepslate_bricks' if r==0 else 'blue_ice')
            if source and r%2==1:edge(x-2,y,d,'light[level=13]')
        for base in (-23,-5,13):
            for i in range(118,x+1):
                edge(i,base-1,d,'polished_deepslate')
                edge(i,base,d,'stripped_spruce_wood' if i>118 else brass if r==0 else dark)
            for i in range(4):
                edge(119+i,base-i-2,d,dark if r==0 else 'deepslate' if i>=2 else 'tuff')
            if not r:
                for k in range(1,17):
                    edge(119,base+k,d,brass if k in (3,12,16) else 'stripped_spruce_log')
                    edge(120,base+k,d,dark)
                for k in (2,11):
                    edge(118,base+k,d,lit)
                    edge(118,base+k-1,d,pin)
                    edge(118,base+k+1,d,brass)
                for k in (6,15):edge(117,base+k,d,'light[level=12]')
            else:
                edge(118,base+1,d,'dark_oak_fence[north=true,south=true]')
                h=base+12+min(r+1,4)
                for i in (119,120):
                    edge(i,h,d,'stripped_spruce_wood')
                    edge(i,h+1,d,dark)
                edge(118,h,d,'stripped_mangrove_wood')
                if r==4:edge(118,h-1,d,brass)
                for k in range(rng.randint(1,5)):
                    edge(121,h-k,d,'packed_ice' if k else 'blue_ice')
        for k in range(34,37+r*2):
            edge(121,k,d,'blue_ice' if k%4 else 'light_blue_stained_glass')
        if d%3==0:edge(120,38,d,'light[level=12]')
    # A broken, blue-lit ledge on the rock descending below the seats. Fill
    # only the cavities. The masks of the playable auditorium stay intact.
    for x in range(88,121):
        span=max(0,6-int(abs(x-103)*.28))+rng.randrange(3)
        for t in range(span):
            y=-24-t
            for d in range(22+t//2,29):
                stone='tuff' if (x+d)%4==0 else 'polished_deepslate' if t%3==0 else 'deepslate'
                edge(x,y,d,stone)
        if x%4==0:
            edge(x,-25-span,23+span//2,'light[level=10]')
    # Blue mineral veins on the west return. The walk at d=7 stays open.
    for d in range(5,27):
        for y in range(-29,46):
            x=next((x for x in range(-20,13) if block(x,y,d)=='air'),None)
            if x is None:continue
            u=x+round(1.7+.66*cos(.17*y)+sin(d*1.29))
            icy=(d+y//27)%14 in (7,8,9,10)
            for j in range(x,u+1):
                b='tuff' if j==u and d%2==0 else 'deepslate'
                if icy:b='blue_ice' if j==u else sea if j==u-1 and y%8==2 else 'packed_ice'
                edge(j,y,d,b)
            if d%3==0 and y%7==2:edge(u+2,y,d,'light[level=13]' if icy else 'light[level=9]')
def links():
    # The original cold lights hung one block short of the beam. The source lamp
    # and attachment mode stay untouched. Each chain occupies one empty ceiling cell.
    for left,right,y,near,far in [(54,66,35,30,38),(60,68,36,67,75),
                                  (92,100,39,48,54),(92,100,41,67,75)]:
        for x in (left,right):
            for d in (near,far):
                assert block(x,y,d)=='soul_lantern' and (x,y,d) not in patch
                assert block(x,y+2,d) in ('waxed_cut_copper','dark_prismarine')
                assert empty(x,y+1,d,'chain')
def make():
    links()
    pin_chains()
    gallery()
