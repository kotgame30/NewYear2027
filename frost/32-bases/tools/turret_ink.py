"""Foundry marks for the night shift. Every island is drawn at its final aspect."""
from math import cos, sin, radians, hypot
from iron_alloy import brand, cells
from iron_captions import LETTERS
from pixels import Sprite, grain, shift, mix

# Medium values are chosen for the front in daylight. Rolled shoulders
# brighten the crown of the castings without baking a fake glow at night.
METALS = {
    'field':0x707e55, 'drab':0x434e3c,'cream':0xe1d6b3,'oxide':0xa33b2a,
    'alum':0xaac0c9,'frost':0xe2edec,'tungsten':0x4c6578,'slate':0x233444,
    'orchid':0x9156ad,'amethyst':0x573765,'pearl':0xffe6c6,'turquoise':0x39a399,
    'copper':0xbe6840,'gold':0xd9a352,'yellow':0xf6bd32,'rubber':0x1b2429,
    'cast':0x3e474b,'titan':0x808d91,'white':0xfaf0dc,'soot':0x101b23,
    'ceramic':0xafd6d7,'insulator':0x81778f,'cobalt':0x265da0,'resin':0x673932
}
NAMES=list(METALS)+"""
    temp temp_g temp_i charge charge_g charge_i anchor rotor
    pressure tap coil plate vent feed cap port
    flame cold neon hot arc belt plug shield
    gunner shorted forged ram spark fuel spine heat
    instruction arrow warning forged_i brushed brand hat frozen
    """.split()
assert len(set(NAMES))==len(NAMES)==64
cells('turrets',['t_'+name for name in NAMES])
DARK=0x142029
MILK=0xffefc9
EDGE=0xc4d2ce
RED=0xea4c29


def letters(p,word,box,ink,lean=0):
    x,y,w,h=box
    span=len(word)*6-1
    assert w-lean>=span and h>=7,(word,box)
    for i in range(w-lean):
        g,c=divmod((2*i+1)*span//(2*(w-lean)),6)
        for j in range(h):
            row=LETTERS[word[g]][min(6,(2*j+1)*7//(2*h))]
            if c<5 and row&(16>>c):p.dot(x+i+round(lean*(h-j-1)/(h-1)),y+j,ink)


def steel(name,c):
    p=Sprite(64,64,c)
    rolled=name in ('alum','frost','copper','gold','ceramic','yellow','titan')
    k=NAMES.index(name)
    for y in range(64):
        v=(6,10,14,24,17,13,9,6,1,-2,-4,-10,-15,-23,-20,-16)[y//4]
        for x in range(64):
            d=(v if rolled else v*.46)+grain(x,y)*.19+grain((x+3*k)//5,(y+4*k)//4)*.37
            if x<1 or y<1:d+=18
            elif y>=62 or x>=62:d-=13
            p.dot(x,y,shift(c,d))
    if name in ('field','orchid','tungsten','cast'):
        for x,y,n in ((5+k%10,60,8),(41,2,6),(44,4,2),(1,29,3)):
            p.rect(x,y,n,2,shift(c,-27))
            p.rect(x,y,n//2,1,mix(c,EDGE,.56))
    return p


def sweep(p,r,start,end,tone,width=2):
    for angle in range(start,end+1):
        a=radians(angle)
        p.rect(round(31.5+r*sin(a)),round(31.5-r*cos(a)),width,width,tone)


def charge_scale(name):
    """Eight notches on the ceramic strip from zero to the seventh contact."""
    lab=name.endswith('_i')
    gru=name.endswith('_g')
    p=Sprite(64,64,DARK)
    edge=0xb36f47 if lab else 0x638497 if gru else 0x9ca486
    p.plate(1,1,62,62,edge,2,.48)
    if not gru:
        # The cursor spans 2.52 units on a 3.26-unit strip. Each engraved
        # mark is aligned with an actual commutator step, zero through seven.
        p.rect(3,5,58,54,0xffdb94 if lab else 0xf3e7c8)
        ink=0x5b2641 if lab else 0x272d26
        p.rect(6,11,52,2,ink)
        for j in range(8):
            x=6+j*7
            p.rect(x,12,2,19 if j in (0,7) else 12,RED if j==7 else ink)
            if j<7:p.rect(x+4,12,1,6,ink)
        letters(p,'0',(6,35,7,15),ink)
        letters(p,'7',(51,35,7,15),ink)
        p.rect(23,42,18,2,ink)
        for x in (29,33):p.rect(x,33,2,20,ink)
        return p
    p.rect(3,5,58,54,0x0d2935)
    for j in range(8):
        x=6+7*j
        c=0xe6e1bf if j in (0,7) else 0x80becc
        p.rect(x,51-5*j,3,7+5*j,c)
        p.rect(x,8,3,5,c)
    return p


def instrument(name):
    """The same physical zero and full scale are used by the hot dials."""
    gru=name.endswith('_g')
    lab=name.endswith('_i')
    paper=0x22313c if gru else 0xffe9ad if lab else 0xeee1c5
    ink=0xe0f3f5 if gru else 0x392136 if lab else 0x312c29
    rim=0xc47a4f if lab else 0xb7c6c7 if gru else 0x899093
    p=Sprite(64,64,DARK)
    for r,c in ((32,DARK),(30,rim),(27,DARK),(25,paper)):p.disk(32,32,r,c,r!=25)
    sweep(p,22,-74,74,ink,1)
    sweep(p,22,44,74,RED,3)
    for j in range(13):
        a=radians(-74+j*148/12)
        for r in range(15 if j%3==0 else 19,23):
            p.rect(round(31.5+r*sin(a)),round(31.5-r*cos(a)),2,2,ink)
    if lab:
        p.line(57,21,51,25,RED)
        p.line(57,22,51,26,RED)
    # Percentage of the actual public heat/charge scale, never fake degrees.
    p.disk(25,41,3,ink)
    p.disk(38,49,3,ink)
    p.line(26,51,37,38,ink)
    p.line(27,51,38,38,ink)
    p.disk(32,32,3,ink)
    return p


def sheet(name):
    if name in METALS:return steel(name,METALS[name])
    if name.startswith('charge'):return charge_scale(name)
    if name.startswith('temp'):return instrument(name)
    p=Sprite(64,64,DARK)
    if name in ('tap','anchor','rotor','plug'):
        # Bolt heads, ceramic cable seats and the bearing retain separate surfaces.
        c={'tap':0xb86c43,'anchor':0xc2cbbe,'rotor':0x93abbc,'plug':0xf0dfbb}[name]
        for r,col in ((31,0x293740),(29,c),(25,0x4c5557),(21,DARK),(17,c),(13,0x65727a)):
            p.disk(32,32,r,col,True)
        if name=='plug':
            p.disk(32,32,14,0xb35e2d,True)
            p.disk(32,32,8,0x481d17,True)
        elif name=='rotor':
            p.disk(32,32,12,DARK)
            for i in range(0,360,45):
                a=radians(i)
                p.disk(round(32+27*sin(a)),round(32-27*cos(a)),2,DARK)
        else:
            for j in range(-2,3):p.line(22+j,38,40+j,25,DARK)
    elif name in ('coil','plate','vent','feed','spine','frozen','brushed'):
        c={'coil':0xb16134,'plate':0xbac8c9,'vent':0x4e575e,'feed':0x988b66,
           'spine':0x498780,'frozen':0x8dbac7,'brushed':0x6a8292}[name]
        p.plate(0,0,64,64,shift(c,-43),1,.25)
        if name=='plate':
            p.plate(2,2,60,60,c,2,.48)
            for x in (7,56):
                for y in (6,57):p.disk(x,y,2,shift(c,-38),True)
        elif name=='brushed':
            p.plate(1,1,62,62,0x91a7b3,1,.41)
            p.rect(3,28,58,8,0x283c4d)
            for i in (9,17,45,53):p.disk(i,32,2,0xe0e7e9,True)
        else:
            for j in range(6):
                x=3+j*10
                p.rect(x,3,8,58,0x101924)
                p.plate(x,3,6 if name=='vent' else 8,56,c,1,.45)
                p.rect(x+1,12,4,9,shift(c,34))
            if name=='frozen':
                for j in range(7):
                    x=1+j*9
                    p.rect(x,1,8,9+(j*13)%14,0xd1e8ec,2)
                    p.rect(x+1,3,6,5,0xf6fffd,1)
    elif name in ('flame','cold','neon','hot','arc','fuel','spark','cap','pressure'):
        c={'flame':0xf97623,'cold':0x294457,'neon':0x56eafb,'hot':0xff3f18,
           'arc':0xd9fdff,'fuel':0xeb881f,'spark':0xffd260,'cap':0x3096ae,
           'pressure':0xa43d2e}[name]
        for i in range(64):
            for j in range(64):
                x=abs(i-31.5)/32
                y=abs(j-31.5)/32
                n=grain(i//3,j//2)
                if name in ('pressure','cold'):
                    # The coloured filter by itself does not emit. Give only
                    # the upper lip a reflection, also with the circuit off.
                    value=0x5b211c if name=='pressure' else 0x122836
                    p.dot(i,j,shift(value,14*(1-y)+n*.32+8*(j<26)))
                    continue
                if name in ('fuel','cap','neon','arc'):
                    d=(1-x*x)*.55*(1-y*.67)
                    if 5<i<11:d+=.35
                else:d=max(0,1-hypot(x,y))
                p.dot(i,j,shift(mix(shift(c,-35),0xfff6d5,d),n*.33))
        if name=='fuel':p.rect(0,0,64,5,0xffd686)
        if name=='pressure':
            sweep(p,21,-64,-27,0xd58455,3)
            sweep(p,21,116,132,0x964351,3)
    elif name=='belt':
        p.plate(0,0,64,64,0x363830)
        p.stripes(1,6,62,52,0xffbc28,12)
        p.rect(0,2,64,3,EDGE)
    elif name in ('shield','ram','heat','arrow','warning'):
        c=0x2a4357 if name=='ram' else 0x363b3e
        p.plate(0,0,64,64,c,2,.35)
        if name=='ram':
            p.plate(6,5,52,53,0x9ca8a3,4,.78)
            p.plate(9,8,46,47,0x363f47,4)
        if name=='shield':
            p.disk(32,32,28,0x948b69,True)
            p.disk(32,32,23,DARK)
            p.disk(32,32,15,0x403130,True)
            p.disk(32,32,11,0x15121a)
        elif name=='warning':
            for h in range(52):
                w=(h+1)*29//52
                p.rect(31-w,h+5,w*2+2,1,0xf6c244)
            for h in range(18):
                p.rect(34-h//2,18+h,6,1,DARK)
                p.rect(33-h//3,34+h,5,1,DARK)
            p.rect(25,33,14,4,DARK)
        elif name=='arrow':
            for j in range(13):p.rect(30-j,8+j,4+j*2,2,MILK)
            p.rect(25,19,14,36,MILK)
        elif name=='heat':
            for x in (15,31,47):
                for j in range(39):p.rect(x+round(3*sin(j*.19)),9+j,4,2,0xf2a147)
            p.rect(8,51,48,5,0xf2a147)
    elif name in ('instruction','forged_i'):
        p.plate(0,0,64,64,0xf8e4ad,2,.4)
        for y in range(9,64,10):p.rect(2,y,60,1,0xc9cdab)
        for y,line in zip((10,26,43),('ПРОВЕРЯТЬ','С ЭТОГО','КОНЦА') if name=='instruction'
                          else ('НЕ ГРЕТЬ!','УЖЕ','ГОРЯЧО')):
            letters(p,line,(3,y,58,11),0x65253c if y==43 else 0x35203e,3)
        p.line(13,57,51,55,0xad4f40)
    elif name in ('gunner','shorted','forged'):
        for j,line in enumerate(('НИИ МОРОЗ',dict(gunner='РТ-7',shorted='ОТ-4',forged='М-2')[name])):
            letters(p,line,(5,7+19*j,54,10 if not j else 24),MILK)
        p.rect(3,20,58,2,EDGE)
        p.rect(3,54,58,2,EDGE)
        for x in (3,60):
            for y in (3,60):p.screw(x,y)
    elif name=='port':
        for r,c in ((31,0xc0ccd0),(28,0x354858),(25,0x6d8392),(23,DARK),(20,0x305361),(14,0x1b3444)):
            p.disk(32,32,r,c,True)
        p.rect(16,19,10,8,0xc5eff3,2)
        p.rect(25,15,5,4,0xeafffb)
        p.rect(38,42,6,3,0x7cc1cb)
    elif name=='brand':
        p.plate(0,0,64,64,0xa9bbc3,1,.54)
        brand(p,32,32,26,0xc5d5db,DARK)
    elif name=='hat':
        p.plate(0,0,64,64,0x372b49,3,.54)
        for j in range(34):
            x=22-j//2
            p.rect(x,9+j,64-2*x,1,0xb272c4)
        p.rect(6,44,52,6,0xc29760)
        p.rect(22,16,20,11,0x7adac0)
    else:raise KeyError(name)
    return p


def paint(dst):
    atlas=Sprite(512,512)
    for i,name in enumerate(NAMES):atlas.paste(sheet(name),64*(i%8),64*(i//8))
    atlas.png(dst/'textures/block/power/turret_works.png')
