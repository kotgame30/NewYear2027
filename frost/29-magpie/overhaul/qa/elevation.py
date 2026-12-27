"""Masonry portals facing the ice rift and the director's viewing wedge."""
from grotto import *
finish=carve|set('bookshelf crimson_planks nether_wart_block red_nether_bricks dark_oak_wood stripped_oak_wood stripped_mangrove_wood purple_terracotta yellow_terracotta brown_terracotta light_gray_terracotta black_wool light_gray_wool gold_block basalt'.replace('\n',' ').split())
def bay(x,y,d,w,top,act,wide=False):
    light=sea if act==2 else lit
    lip='dark_prismarine' if act==2 else 'stripped_mangrove_wood' if act==3 else dark
    for i in range(-w,w+1):
        u=x+i
        height=top-((max(0,abs(i)-w//2)+1)//2 if not wide else max(0,abs(i)-w+4))
        # Between solid jambs the physical rail and its glass crest remain two blocks tall.
        post=abs(i)==w or (wide and abs(i) in (7,))
        for k in range(0,3):
            for h in range(0,height+1):
                if k==0 and post:name=(pin if h in (0,height) else lip)
                elif k==1 and post:name=light if h==height-1 or h==1 else brass if h in (0,2,height) else dark
                elif h==height:name=lip if k!=1 else 'stripped_spruce_wood'
                elif h==0 and k==0:name='dark_oak_fence[east=true,west=true]'
                elif h==1 and k==0:name=('light_blue' if act==2 else 'light_gray')+'_stained_glass_pane[east=true,west=true]'
                else:name='air'
                put(u,y+h,d-k,name,finish)
        # Gold cap and a free-standing threshold on the spectator side.
        put(u,y-1,d-2,brass if abs(i)%4==0 else lip,finish)
        put(u,y-2,d-2,light if abs(i)%5==0 else 'dark_oak_wood',finish)
        if abs(i)<w and (i%5==1 or i==0):
            empty(u,y+2,d-3,'light[level=14]')
        if post:
            put(u,y-1,d-3,pin,finish)
            for h in range(height-1):
                if h==height-2:put(u,y+h,d-3,brass,finish)
                elif h in (1,height-3):put(u,y+h,d-3,light,finish)
                else:put(u,y+h,d-3,'stripped_spruce_log',finish)
            for j in range(1,3):
                put(u-(1 if i>0 else -1)*j,y+height-2+j,d-3,dark,finish)
        if abs(i)==w-1:
            put(u,y,d-2,pin,finish)
            put(u,y+1,d-2,'soul_lantern' if act==2 else 'lantern',finish)
    # Illuminate exposed stone even when all higher levels are idle.
    empty(x,y+top+1,d-4,'light[level=13]')
def gallery():
    for key in ('closet','check','springs','supply','stage2','glass','screen','back','low',
                'coats','solo','fake','train','lift','guardcloth','stone','rope','pit','deaf','shortcut','store'):
        x,y,d,w,h=rooms[key]
        act=1 if y>39 else 2 if y>28 else 3 if y>10 else 4 if y>0 else 5
        bay(x,y,d-h,w-1,6 if w>=6 else 5,act)
    # The upper and lower spotlight receiver blocks remain entirely intact.
    for key in ('light1','light2'):
        x,y,d,w,h=rooms[key]
        for s in (-1,1):
            for j in range(1,5):barriers.add((x,y+j,d-h))
        bay(x,y,d-h,w-1,5,2)
    bay(103,-18,28,14,9,5,True)
def highwalks():
    # Genuine stair runs drift across the section, following their native pitch.
    for first,last,d,act,lo,hi in (
        (-1,32,25,3,16,31),(42,54,20,2,31,31),(74,108,28,4,3,16),
        (70,75,21,5,-18,-18),(86,95,31,5,-18,-18)):
        archwalk('x',first,last,d,act,lo,hi)
        for i in range(first,last+1):
            for y in range(lo,hi+1):
                if (i,y,d) not in path:continue
                for t in range(2,5):
                    put(i,y-1,d-t,'stripped_dark_oak_wood' if t!=3 else 'stripped_spruce_wood',finish)
                put(i,y-2,d-4,brass if i%4==0 else dark,finish)
                if i%4==0:
                    put(i,y-1,d-4,pin,finish)
                    put(i,y,d-4,'lantern',finish)
                    empty(i,y+2,d-5,'light[level=14]')
                if (i-first)%6==0:
                    for j in range(4):put(i,y+j,d-3,brass if j==0 else 'stripped_dark_oak_wood',finish)
                    put(i,y+3,d-4,lit,finish)
                if i%5==2:empty(i,y-3,d-5,'light[level=12]')
def dressing():
    # Catch-light along the rims of the six background waterfalls in the section.
    for x0,d0,y0,y1 in ((7,26,-32,7),(36,37,-31,10),(42,44,12,45),(78,54,12,47),(115,31,-6,50),(20,38,19,49)):
        for y in range(y0,y1,6):
            for x in (x0-4,x0,x0+4):
                if not protect_room(x,y,d0-1):empty(x,y,d0-1,'light[level=14]')
    for x0,y0,d0,r in ((63,18,24,5),(39,-6,32,4),(85,23,48,3)):
        for j in range(8):
            x=x0+round(r*cos(j*pi/4));y=y0+round(r*sin(j*pi/4))
            empty(x,y,d0-2,'light[level=14]')
        for s in (-1,1):
            for j in range(1,14):
                if j%5==0:empty(x0+s*r,y0-j,d0-3,'light[level=13]')
def facades():
    highwalks()
    gallery()
    dressing()
