"""One-way route back to the ravine, behind the west stair grille."""
from forge import *
from egress import feet,walls,height,ARCH

def hang(key,x,y,z,yaw=0):
    place(key,x,y,z,yaw,1,'dl_exit_ready','','lit:'+('loop:cycle' if bank[key].frames else ''))
def markers():
    for s,k in [(1,'egress_turn'),(-1,'egress_west')]:
        m=make(k)
        m.framed(0,0,0,1.98,.886,'night','patina',.101)
        # A low stretcher under a snow cross, then a pair of route chevrons.
        m.box('ensign',-.441*s,0,.098,.523,.506,.063,pi/4)
        m.box('stitch',-.441*s,0,.147,.418,.101,.052)
        m.box('stitch',-.441*s,0,.15,.111,.413,.058)
        for t in (-1,1):
            m.line('gold',(.145*s,t*.238,.106),(.437*s,0,.106),.079,.07)
            m.line('fire',(.417*s,t*.234,.103),(.706*s,0,.103),.091,.074)
        for t in (-1,1):m.box('iron',t*.766,.376,-.103,.073,.61,.112)
    hang('egress_turn',4045.68,67.18,-83.5,-90)
    hang('egress_west',4049.5,74.55,-141.889)
    m=make('egress_trail')
    for s in (-1,1):
        m.line('oxide',(s*.59,.01,.46),(0,.01,.15),.013,.106)
        m.line('patina',(s*.59,.012,.22),(0,.012,-.09),.018,.107)
        m.line('gold',(s*.472,.013,-.089),(0,.013,-.351),.013,.098)
    for d in (89,94,99,106,114,118,126,133):
        hang('egress_trail',4049.5,feet(d)+.004,-d+.5)
    hang('egress_trail',4048.5,72.004,-138.5,-90)

def beams():
    for w,h,name in ((3,4,'lintel'),(5,5,'tie'),(4,5,'roof')):
        m=make('rescue_'+name)
        m.box('bark',0,h-.151,0,w,.268,.286)
        m.box('oak',0,h-.306,0,w-.11,.077,.21)
        for s in (-1,1):
            u=s*(w/2-.078)
            m.line('wood',(u,h-1.128,0),(u-s*.857,h-.244,0),.166)
            m.line('bark',(u,h-1.028,.136),(u-s*.823,h-.222,.136),.07)
            m.box('oxide',u,h-1.166,0,.152,.187,.404)
            m.box('brass',u-s*.055,h-1.161,.213,.14,.133,.071)
            v=u-s*.811
            m.box('iron',v,h-.199,0,.207,.361,.324)
            m.box('brass',v,h-.203,.18,.091,.092,.057)
        m.box('patina',0,h-.26,.161,.671,.662,.135,pi/4)
        m.box('night',0,h-.26,.25,.473,.468,.096,pi/4)
        for s in (-1,1):
            m.line('stitch',(s*.186,h-.327,.306),(0,h-.181,.306),.066)
    for d in ARCH:
        a,b=walls(d)
        w=b-a-1
        key={3:'lintel',4:'roof',5:'tie'}[w]
        hang('rescue_'+key,(a+b+1)/2,feet(d),-d+.5)
    m=make('rescue_sash')
    for i in (-1,0,1):
        m.box('iron',i*.617,0,0,.107,1.976,.089)
        for s in (-1,1):
            m.box('oxide',i*.617,s*.631,.04,.142,.196,.083)
    m.box('wood',0,-.986,0,1.97,.153,.177)
    m.box('brass',0,.032,.049,1.96,.071,.058)
    for d in (120,125,129):
        for x,s in zip(walls(d),(-1,1)):
            hang('rescue_sash',x+.5-s*.569,feet(d)+2,-float(d),90*s)

def stretcher():
    m=make('litter',372)
    # Carrier shoe hangs from the roof and the litter swings about its pin.
    m.box('iron',0,4.889,0,4.69,.184,.186)
    for s in (-1,1):
        m.box('teal',s*1.729,4.875,0,.246,.25,.35)
        m.box('brass',s*1.729,4.833,.179,.107,.099,.063)
    m.box('wood',0,4.583,0,2.38,.204,.214)
    for s in (-1,1):
        u=1.008*s
        m.ring('brass',u,4.774,.13,.142,.066,.081,10)
        m.box('iron',u,4.785,.168,.117,.123,.381)
    m.part('cradle',lambda t:rot(.048*sin(t*tau)+.012*sin(t*2*tau),0,(0,4.59,0)))
    for s in (-1,1):
        m.box('oak',0,2.92,.454*s,3.575,.126,.118)
        for side in (-1,1):
            m.box('leather',side*1.59,2.92,.454*s,.38,.139,.132)
            m.box('brass',side*1.435,2.92,.454*s,.071,.158,.146)
            m.box('rope',side*1.09,2.923,.451*s,.156,.186,.166)
            m.line('rope',(side*1.09,2.971,.453*s),(side*1.01,4.59,0),.044)
        m.box('wood',s*1.238,2.92,0,.183,.126,.913)
    m.box('canvas',0,2.896,0,2.664,.073,.837)
    m.box('ensign',-.235,3.021,0,1.863,.205,.764)
    m.box('wool',.891,3.124,0,.458,.391,.733)
    for s in (-1,1):
        m.box('leather',.877,3.119,s*.242,.494,.428,.079)
        m.box('rope',s*.599,3.035,0,.072,.237,.796)
        m.box('stitch',-.244,3.057,s*.39,.36,.065,.016)
        m.box('stitch',-.244,3.057,s*.393,.069,.175,.023)
    hang('litter',4048.196,69,-105.5,-90)

def rescue():
    markers();beams();stretcher()
