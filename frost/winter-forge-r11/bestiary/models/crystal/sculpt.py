"""Crystal tick · 14. Sculpture in units of 1/24 of a block. +Z forwards."""
from legs import *

EYES=[(-.991,.729,.507),(.987,.741,.497),(.037,.357,.487),
      (-.873,-.432,.505),(.864,-.429,.501)]
HEAD=(.354,6.269,7.775)
DUST=22

def face(body):
    p=body.bone('head',HEAD,(3,-13.21,-4.72))
    p.box(plate('2d233e'),(0,.028,-.043),(3.551,2.885,3.314),(0,0,0),.142)
    p.box(plate('463555'),(0,.791,-.117),(3.584,1.31,3.639),(1,0,0),.027)
    p.box(plate('4a354f'),(0,-.653,.597),(3.173,1.028,2.184),(1,0,0),.063)
    p.box(plate('42304a'),(.034,.457,1.658),(1.19,1.944,.461),(-1,0,0),.054)
    for i,(x,y,width) in enumerate(EYES):
        z=1.889 if i==2 else 1.689
        s=-1 if x<0 else 1
        turn=(0,5*s if i!=2 else 0,(-1.783 if i<2 else 4.77)*s)
        w=width
        p.box(plate('1e132a'),(x,y,z-.025),(w*1.641,w*1.545,.24),turn,.061)
        eye=p.bone('eye_'+str(i),(x,y,z+.065),turn)
        eye.box(hot('a85012',.991),ZERO,(w*1.067,w*1.023,.187),b=.024)
        eye.box(hot('ffa123'),(0,0,.104),(w*.909,w*.895,.08))
        eye.box(hot('ffcf4b'),(.044,.018,.156),(w*.641,w*.781,.046))
        eye.box(hot('fff1a3'),(.093,.074,.195),(w*.38,w*.418,.043))
    for k,s in [('L',-1),('R',1)]:
        p.box(plate('302141'),(s*1.783,-.818,-.077),(.626,1.889,2.197),(-1,5*s,-4*s),.051)
        p.box(plate('1a1529'),(s*.431,-1.72,.918),(.661,1.189,.967),(-6,-1,4*s),.077)
        h=p.bone('fang_'+k,(1.466*s,-1.156,1.01))
        h.box(plate('251a37'),(.066*s,-.067,-.292),(1.09,.866,1.093),b=.088)
        shard(h,Dye('ffffff','enamel',.956,.702),
              [((0,.121,.113),.857,.821,0),((s*.201,-.311,1.032),.841,.886,.248),
               ((s*.081,-1.439,1.29),.627,.645,.565),
               ((-s*.191,-2.064,1.435),.437,.427,.786),
               ((-s*.621,-2.577,1.497),0,0,1)],
              -s*14,.021)
    return p

def plates(q):
    q.loft(plate('251d3c'),[(2.446,5.76,8.528,.36),(3.544,9.647,11.882,-.21),
          (5.741,11.28,13.189,-.394),(8.25,10.071,10.88,-.579),
          (9.488,7.144,7.604,-.68)],8,square=.423)
    # Interlocking tergites follow the downward slope to the small square face.
    for i,(z,w,y,depth,tilt) in enumerate([(-4.346,11.377,8.814,2.607,-5),
             (-1.747,12.168,9.058,3.182,1),(1.073,11.063,8.949,2.98,7),
             (3.547,9.426,8.31,2.793,16),(5.637,7.489,7.311,2.404,23)]):
        cap=plate(['423466','352957','3f3164','372958','30244e'][i])
        q.box(cap,(0,y+.488,z),(w*.492,2.478,depth),(tilt,0,0),.057)
        for s in (-1,1):
            q.box(cap,(s*w*.342,y+.013,z),(w*.365,2.753,depth+.013),(tilt,-4*s,-28*s),.029)
            q.box(plate('2b214a'),(s*w*.402,y-1.771,z),(w*.214,2.722,depth*.987),
                  (tilt,-6*s,-12*s),.055)
    for s in (-1,1):
        q.box(plate('423461'),(s*1.73,9.819,4.842),
              (1.973,1.491,3.254),(24,-7*s,-7*s),.026)
        q.box(plate('402f5d'),(s*1.581,8.952,6.629),
              (1.663,1.159,2.037),(22,-3*s,-5*s),.04)
    q.box(plate('403062'),(0,8.794,6.662),
          (1.648,.923,2.262),(17,0,0),.044)

def make():
    model=Crystal('crystal')
    pivot=model.root.bone('body',ORIGIN,(0,YAW,0))
    q=pivot.bone('thorax',(0,-HEIGHT,0))
    geode(q)
    plates(q)
    face(q)
    crown(q)
    legs(q)
    # Hairline highlights on upward rims, cut as geometry so they remain
    # sub-texel at distance. Only the exposed edges catch the cave light.
    for p in list(model.bones):
        for f in list(p.faces):
            if f.mat.mode!='shell' or f.normal[1]<.59:continue
            for j,(a,b) in enumerate(zip(f.ps,f.ps[1:]+f.ps[:1])):
                if length(sub(a,b))<1.125 or min(f.w,f.h)<2:continue
                center=mid([a,b])
                if center[2]<mid(f.ps)[2]-.01:continue
                p.beam(thread('d6d1ff',.508),a,b,.036,tip=.443)
    for i in range(DUST):
        piece=model.root.bone('chip_'+str(i))
        piece.box(Dye(['b782ff','8fbaff','dac2ff','aac6ff'][i%4],'spark',.831,.792),
                  ZERO,(1,1.345 if i%2 else 1,1))
    return model
