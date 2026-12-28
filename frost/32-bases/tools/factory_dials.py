"""One scale per kind of measurement. The live hand in Minecraft is a separate model."""
from factory_ink import *

# Different ranges, materials and calibration paths. No frozen needles on a moving dial.
DIALS={
 'inlet':('СЕТЬ',0x222033,AQUA,ORANGE),
 'cell':('ЗАПАС',0x292c37,LEMON,MAG),
 'battery':('РЕЗЕРВ',0xf3ebbd,0x60317c,0x236163),
 'bank':('МОЩЬ',0x12283e,ICE,0x43f9b9),
 'meter':('ТОК',0x243239,0xedc986,MINT),
 'cistern':('ОБЪЁМ',0x174164,AQUA,0x85e8ff),
 'sluice':('НАПОР',0xfcdeb1,INK,0x096070),
 'charger':('ЗАРЯД',0x213040,0xf6de62,0x35edd0),
 'distributor':('КАНАЛ',0x421f49,PARCH,0xf9b143),
 'dispatch':('ЭФИР',0x0C373A,AQUA,0xB6FDA2),
 'sequencer':('ТАКТ',0x233141,0xc3ebee,AMBER),
 'core':('ПОИСК',0x0b2739,AQUA,MINT),
 'turbo':('ТЯГА',0x43332a,PARCH,MINT),
 'generator':('ОБОР',0x2a2a3c,0xd4cbf8,LEMON),
 'wind':('ВЕТЕР',0x1e2844,0xbfe9fc,0xd0ef5d),
 'solar':('СВЕТ',0x382336,LEMON,0xe89c7a)
}


def dial(k,index):
    label,base,normal,accent=DIALS[k]
    p=Sprite(64,64,INK)
    for r,col in ((32,INK),(31,FOG),(29,PLUM),(28,BRASS if index%2 else FOG),(26,base)):
        p.disk(31.5,31.5,r,col,r>26)
    def pt(i,n,r):
        a=-1.98+3.96*i/n
        return round(31.5+r*sin(a)),round(31.5-r*cos(a))
    n=20 if index%2 else 24
    for i in range(n+1):
        col=accent if i<n*.25 else (RUBY if i>n*.81 else normal)
        a,b=pt(i,n,24),pt(i,n,17 if i%4==0 else 21)
        p.line(*a,*b,col)
        if i%4==0:p.line(a[0]+1,a[1],b[0]+1,b[1],col)
        if i>0 and i<n and index%3!=1:
            p.line(*pt(i-1,n,15),*pt(i,n,15),col)
    if k in ('cistern','sluice'):
        for i in (0,4):line(p,[(17,31+i),(21,28+i),(26,31+i),(32,28+i),(38,31+i),(43,28+i),(46,31+i)],accent)
    elif k in ('bank','inlet','generator','battery'):
        line(p,[(23,33),(34,21),(32,30),(40,30),(30,40),(32,33),(23,33)],accent,True)
    elif k in ('dispatch','wind','sequencer','core'):
        for d in (3,6,9):
            for i in range(12):p.line(*pt(i,12,d),*pt(i+1,12,d),accent)
    else:
        for i in range(5):p.rect(20+i*5,36-i*2,3,i*2+2,accent if i<4 else RUBY)
    text(p,label,42,normal)
    for x in (11,52):p.disk(x,43,1,FOG)
    return p


def draw_scales(root):
    sheet=Sprite(256,256,INK)
    for j,k in enumerate(DIALS):sheet.paste(dial(k,j),64*(j%4),64*(j//4))
    sheet.png(root/'textures/block/power/field_scales.png')


def changes(obj,elements,kind):
    if kind not in DIALS:return
    q=list(DIALS).index(kind)
    for e in elements:
        for f in e['faces'].values():
            ref=obj['textures'][f['texture'][1:]].split('/')[-1]
            if ref not in ('phineas','night_phineas','iron_marks'):continue
            u,v,U,V=f['uv']
            i,j=int(min(u,U)//2),int(min(v,V)//2)
            if i+8*j!=(28 if ref=='iron_marks' else 37):continue
            f['uv']=[round(a+(old-b)*3.95/1.95,5) for a,b,old in zip(
                (4*(q%4)+.025,4*(q//4)+.025)*2,(2*i+.025,2*j+.025)*2,(u,v,U,V))]
            f['texture']='#scales'
            obj['textures']['scales']='frostbases:block/power/field_scales'
