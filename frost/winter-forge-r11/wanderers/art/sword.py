from .kit import *
blue=metal('233e9d')
azure=hot('67dfff')
dire=metal('353956')
def longsword(b,cast=False):
    # +Z is the tip. Six bevels on each side, each its own material.
    def profile(z,w):
        return [(x*w,y*w,z)for x,y in [(-.98,-.84),(0,-2.36),(.98,-.84),(.98,.84),(0,2.36),(-.98,.84)]]
    back=profile(-19.42,1.08);front=profile(25.71,.98);tip=profile(33.54,.02)
    for i in range(6):
        j=(i+1)%6
        m=iron if i in (2,5) else steel
        for a,v in [(back,front),(front,tip)]:
            p=[a[i],a[j],v[j],v[i]]
            b.face(m if a is back else silver,p,mid(p))
    for j in range(6):
        plume_snow(b,(0,2.26-j*.037,-13.7+6.01*j),(1.14,.36,5.87),2,j)
    b.box(dire,(0,0,-19.53),(3.36,11.76,2.47),b=.43)
    b.box(dire,(0,0,-20.71),(3.48,7.37,2.24),b=.31)
    for s,k in sides:
        b.box(steel,(0,s*5.79,-18.95),(3.57,1.71,4.42),b=.23)
        b.box(iron,(0,s*5.34,-17.48),(3.69,2.51,1.54))
        b.box(silver,(s*1.73,0,-19.99),(.58,10.22,.81))
        b.box(iron,(s*1.71,0,-19.91),(1.17,4.41,4.41),(45,0,0),.32)
        b.jewel(silver,(s*2.15,0,-19.86),2.72,(0,s*90,0))
        b.jewel(blue,(s*3.48,0,-19.86),1.69,(0,s*90,0))
    plume_snow(b,(0,6.76,-19.12),(2.93,.38,3.54),4,5)
    b.beam(dark,(0,0,-21),(0,0,-30.32),2.65,n=8)
    for j in range(6):
        b.beam(blue if j%2 else dire,(0,0,-21.95-j*1.31),(0,0,-22.94-j*1.31),2.81,n=8)
    b.box(steel,(0,0,-30.94),(4.16,4.37,3.44),b=.59)
    for s,k in sides:
        b.box(blue,(s*2.11,0,-30.96),(.43,2.54,2.39))
        b.box(azure,(s*2.43,0,-30.96),(.27,1.36,1.33),(45,0,0))
    for j in range(3):
        at=(0,0,-14.5+12.26*j)
        hoop=b.bone('ring'+str(j),at)
        for sat in (-1,1):
            hoop.box(blue,(sat*2.91,0,0),(1.07,8.35,1.19))
            hoop.box(blue,(0,sat*4.07,0),(6.92,1.08,1.19))
        light=hoop.bone('rune'+str(j))
        for s in (-1,1):
            for f in (-1,1):
                light.box(azure,(s*2.92,0,f*.66),(.43,8.31,.43))
                light.box(azure,(0,s*4.12,f*.66),(6.51,.39,.43))
            light.box(cyan,(s*3.55,0,0),(.29,8.43,1.19))
            light.box(hot('6daaff',1,.42),(s*2.96,0,0),(2.14,9.37,1.86))
            light.box(hot('6daaff',1,.36),(0,s*4.12,0),(6.73,1.67,1.91))
            light.box(white,(s*3.49,0,0),(.49,.62,1.48))
            light.box(white,(0,s*4.64,0),(.71,.34,1.47))
        if cast:light.star(white,(2.86,3,.86),1.25)
def make():
    r=Rig('sword');longsword(r.root,True);return r
