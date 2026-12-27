"""Blue Watch cloth and the track found on the east bank (plates 05, 06, 07)."""
from watch import *

def snowflake(m,x,y,z,r,material='stitch',depth=.032):
    # The central diamond, split ice needles and the square ends survive mipmapping.
    for i in range(8):
        a=i*pi/4
        c,s=cos(a),sin(a)
        length=r*(.84 if i%2 else 1)
        m.box(material,x+.58*length*c,y+.58*length*s,z,length*.78,.091*r,depth,a)
        m.box(material,x+length*c,y+length*s,z,.149*r,.149*r,depth,a+.785)
        if i%2==0:
            for d in (-1,1):
                for h in (.51,.75):
                    m.box(material,x+(h*c-.104*d*s)*r,y+(h*s+.104*d*c)*r,z+.001,.315*r,.085*r,depth,a+d*.765)
    m.box(material,x,y,z+.004,r*.29,r*.29,depth,pi/4)
    m.box('indigo',x,y,z+.016,r*.136,r*.136,depth,pi/4)

def banner():
    m=make('swallow',420)
    m.box('wood',0,0,0,2.1,.132,.158)
    for s in (-1,1):
        m.box('oxide',s*1.043,0,0,.139,.24,.247)
        m.chain(s*.82,.785,0,.748,.064)
        m.box('leather',s*.62,-.09,0,.124,.31,.215)
    m.part('banner',lambda t:rot(.052*sin(tau*t*2),0))
    m.box('indigo',0,-1.34,0,1.57,2.69,.097)
    m.box('ensign',0,-1.31,0,1.31,2.58,.116)
    for s in (-1,1):
        m.box('stitch',s*.738,-1.52,0,.06,2.996,.128)
        for i in range(6):
            m.box('ensign',s*(.064+.122*i),-2.59-.037*i,0,.121,.137+.079*i,.116)
        m.box('stitch',s*.369,-2.819,0,.893,.072,.126,-s*.55)
        snowflake(m,0,-1.36,.069*s,.596)
    for x,y,z,yaw,scale in [
            (3856.5,130.56,-67.92,0,1.06),(4105.5,85.14,-63.47,180,1.49),
            (4136.5,88.39,-193.58,180,.84)]:
        place('swallow',x,y,z,yaw,scale)
    for i in range(-1,2):
        scale=.924-abs(i)*.119
        place('swallow',3856.5+7.86*i,137.57-.748*scale,-118.83,0,scale)
    for s in (-1,1):
        place('swallow',4105.5+3.18*s,79.212,-137.5,180,1.08)
        place('swallow',4105.5+1.62*s,77.461,-109.5,180,.69)
        place('swallow',4105.5+6.84*s,84.19,-63.42,180,1.6)
        place('swallow',3948.5+5*s,149.632,-137.5,180,.744)

def way():
    # The player's heel impressions cross the trail at D6. The animal prints
    # cut across the earlier ones and disappear below the hanging load.
    # Tapered snowfield thrown against the roofed side. Top at y=.014.
    # This is the same walkable floor as before, below both sets of prints.
    m=make('drift')
    for j in range(14):
        x=j*.734;front=-1.87-.71*cos(j*.32)-.376*sin(j*1.72)
        back=.97+.67*sin(j*.64+.557)+max(0,j-4)*.26
        m.box('snow',x,.006,(front+back)*.5,.734,.016,back-front)
        for s,z in [(-1,front),(1,back)]:
            m.box('rime',x,.004,z+s*.161,.732,.013,.32)
            for k in (-1,1):
                m.box('snow',x+k*.184,.002,z+s*(.22+.22*sin(k+j)*.5),.367,.009,.162+.267*abs(cos(j+k)))
    place('drift',4105.37,92,-241.74)
    m=make('tracks')
    for k in range(2):
        x=.17*(-1)**k;z=k*.76-.38
        for c,h in [('rime',.009),('iron',.019)]:
            f=1 if c=='iron' else 1.15
            m.box(c,x,h,z,.276*f,.012,.208*f)
            for s in (-1,1):
                m.box(c,x+s*.068,h,z+.19,.096*f,.013,.124*f)
                m.box(c,x+s*.188,h,z+.112,.08*f,.012,.099*f,-s*.38,1)
    m=make('heel')
    for k in range(2):
        x=.168*(-1)**k;z=k*.81-.39
        m.box('facet',x,.006,z-.126,.193,.01,.111)
        m.box('facet',x,.006,z+.064,.215,.01,.22)
        for s in (-1,1):m.box('steel',x,.012,z+.05*s,.202,.007,.025)
    for i in range(6):place('heel',4105.86+i*1.62,92.023,-240.85+.24*sin(i),-90,1)
    for i,(x,z) in enumerate([(4106.98,-244.11),(4108.28,-243.28),(4109.62,-242.43),(4110.72,-241.33),(4111.37,-239.97),(4111.41,-238.61)]):
        place('tracks',x,92.021,z,[-56,-59,-48,-32,-26,-18][i],1.08)
    # Riveted brass inlays in the walking lane. The original markers were
    # free-standing stakes with no collider and could cover the camera.
    m=make('finger')
    m.box('iron',-.012,.006,0,1.31,.012,.63)
    m.box('oxide',-.012,.012,0,1.24,.009,.564)
    m.box('ink',-.012,.017,0,1.14,.005,.483)
    for sign in (-1,1):
        m.box('brass',.248,.021,sign*.134,.42,.009,.111,sign*pi/4,1)
        m.box('gold',.241,.026,sign*.134,.396,.004,.046,sign*pi/4,1)
        for x in (-.591,.567):
            m.box('brass',x,.019,sign*.245,.061,.014,.06,pi/4,1)
    m.box('brass',-.081,.024,0,.927,.008,.103)
    m.box('gold',-.085,.030,0,.905,.004,.036)
    for sign in (-1,1):
        m.box('brass',-.407,.022,sign*.091,.236,.01,.067,sign*pi/4,1)
        m.box('teal',-.124,.022,sign*.175,.24,.009,.043)
    for x,y,z,yaw in [(3853,124,-75,-90),(3847,130,-124,180),(3888,144,-166,0),
                     (3917,144,-168,0),(3950,144,-124,90),(3984,144,-194,0),
                     (3958,112,-239,180),(3899,85,-189,0),(3974,71,-166,0),
                     (4014,71,-174,-90),(4114,92,-246,0),(4134,82,-184,-90),(4108,72,-131,90)]:
        place('finger',x+.5,y+.002,z+.5,yaw,.74 if x==4134 else .94)

def raised():
    # Keep the timber signs and their snowy silhouettes on load-bearing
    # parapets and high fence posts. The coordinates reference W11 blocks.
    m=make('pointer')
    m.box('wood',0,.86,0,.24,1.72,.24)
    m.box('oxide',0,1.74,0,.31,.24,.31)
    m.box('snow',0,1.9,0,.348,.09,.342)
    for y in (.16,.35,1.55):m.box('brass',0,y,0,.268,.086,.268)
    m.box('oxide',.084,1.235,.181,1.25,.424,.146)
    m.box('wood',.09,1.235,.181,1.122,.316,.171)
    m.box('oxide',.687,1.235,.181,.476,.476,.173,pi/4)
    m.box('wood',.68,1.235,.181,.351,.351,.196,pi/4)
    for x in (-.386,.04,.48):m.box('brass',x,1.235,.18,.062,.063,.224)
    m.box('iron',0,.067,0,.437,.14,.437)
    for s in (-1,1):
        m.box('brass',.351,1.235+s*.124,.286,.406,.077,.037,-s*pi/4)
    for x,y,z,yaw in [(3853,126,-78,-90),(3842,132,-124,180),(3887,146,-169,0),
                     (3952,146,-124,90),(4015,73,-173,-90),(4109,74,-127,90)]:
        place('pointer',x+.5,y,z+.5,yaw,.90)
