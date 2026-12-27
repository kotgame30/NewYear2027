"""Architectural details drawn for the annotated W11 spans.
Units are blocks. All dimensions below reference surveyed walls and supports, not path voxels.
"""
from facets import *

def lantern(m,c,size=1):
    def b(mat,h,s):m.box(mat,c+Y*h*size,np.multiply(s,size))
    b('iron',-.46,(.53,.1,.53));b('brass',-.394,(.62,.061,.62))
    b('sun',0,(.449,.746,.449))
    for sign in (-1,1):
        for other in (-1,1):
            o=c+size*(X*.248*sign+Z*.248*other)
            m.rod('ink',o-Y*.421*size,o+Y*.42*size,.062*size)
        for v in [X,Z]:
            o=c+v*(.24*size*sign)
            m.rod('brass',o-Y*.369*size,o+Y*.369*size,.029*size)
    b('brass',.386,(.62,.086,.62));b('jade',.462,(.53,.122,.53))
    b('jade',.572,(.33,.114,.33));b('brass',.669,(.15,.101,.15))
    b('snow',.63,(.275,.034,.275))
    m.gem('honey',c-Y*.61*size,.099*size,.244*size,Y,4)

def bracket(m,base,d,run,height,width):
    # Three-centred, riveted knee bracket with separate extrados and tie.
    top=base+Y*height
    m.rod('iron',top,top+d*run,width)
    a=base
    for i in range(1,7):
        t=i*pi/12
        b=base+Y*height*sin(t)+d*run*(1-cos(t))
        m.rod('jade',a,b,width*.88)
        m.rod('brass',a-Y*(.56*width),b-Y*(.56*width),width*.27)
        if i in (2,4):m.rod('cu',b,b+Y*height*(1-sin(t)),width*.48)
        a=b

def arcade(k):
    # Original approach lanterns at X2164 and X2172 carry each arch.
    m=k.new('newel')
    for s in (-1,1):
        for u in (-1,1):
            o=vec(s*.51,0,u*.51)
            m.rod('ink',o+Y*.16,o+Y*4.22,.096)
            m.box('brass',o+Y*3.1,(.174,.134,.174))
            m.box('brass',o+Y*.63,(.178,.172,.178))
    for h in (.28,.55,2.104,2.91,3.98):
        m.box('jade' if h<3 else 'iron',Y*h,(1.163,.111,1.163))
        m.box('brass',Y*(h+.074),(1.142,.042,1.142))
    m.box('jade',Y*4.17,(1.24,.226,1.24))
    m.box('snow',Y*4.31,(1.265,.088,1.255))
    m.box('jade',Y*4.44,(.88,.184,.88))
    m.box('snow',Y*4.579,(.791,.133,.791))
    m.gem('brass',Y*4.819,.17,.46,Y,4)
    for s in (-1,1):
        o=Y*3.49+Z*s*.517
        m.rod('iron',o-X*.47,o+X*.47,.056)
        m.rod('iron',o-Y*.46,o+Y*.46,.061)
    for z in (-2784.5,-2791.5,-2798.5):
        for x in (2164.5,2172.5):k.add('newel',x,141,z)
    m=k.new('porte')
    for s in (-1,1):
        bracket(m,vec(s*3.93,2.77,0),-X*s,2.99,2.72,.24)
        m.rod('ink',vec(s*4,4.06,0),vec(s*3.65,5.55,0),.198)
        for i in range(3):
            o=vec((1.1+i*.86)*s,5.48,0)
            m.rod('cu',o,o+Y*.485,.107)
            m.gem('brass',o+Y*.57,.087,.23,Y,4)
    for h,w,d,mat in [(5.49,.18,.35,'jade'),(5.62,.075,.36,'brass'),(5.76,.22,.52,'jade'),(5.91,.094,.55,'snow')]:
        m.box(mat,Y*h,(7.61,w,d))
    m.rod('brass',Y*4.12,Y*5.79,.11)
    k.add('porte',2168.5,141,-2784.5)
    m=k.new('bay_tie')
    for s in (-1,1):
        bracket(m,vec(s*3.95,2.86,0),-s*X,2.02,1.77,.172)
    m.box('jade',Y*4.71,(7.94,.26,.38))
    m.box('snow',Y*4.87,(7.93,.107,.416))
    m.box('brass',Y*4.65,(7.94,.041,.423))
    for x in (-1.84,1.84):
        lantern(m,vec(x,3.711,0),.77)
        m.rod('iron',vec(x,4.22,0),vec(x,4.61,0),.052)
    k.add('bay_tie',2168.5,141,-2791.5)
    k.add('bay_tie',2168.5,141,-2798.5)
    # A hand-forged connection between newels, so no ornament hangs in mid-air.
    m=k.new('tie_span')
    m.rod('jade',vec(0,0,-3.16),vec(0,0,3.16),.183)
    m.rod('snow',vec(0,.098,-3.16),vec(0,.098,3.16),.071)
    for s in (-1,1):
        bracket(m,vec(0,-1.34,3.025*s),-Z*s,1.665,1.27,.147)
    for x in (2164.5,2172.5):
        for z in (-2788,-2795):k.add('tie_span',x,145.21,z)

def nursery(k):
    # Five bays along the actual stone parapet. Freestanding sides always sit on a fence post.
    m=k.new('hot_wall')
    # The five original vanilla lanterns are on the top surface of the piers.
    # Split the cast-iron shoe around them. Leave a clear reveal above each handle.
    for sign in (-1,1):
        a=vec(sign*.369,1.027,.158)
        knee=a+Y*.582
        m.box('iron',a,(.196,.083,.234))
        m.box('brass',a+Y*.068,(.148,.063,.17))
        m.rod('jade',a+Y*.071,knee,.091)
        m.rod('jade',knee,vec(.081*sign,1.921,0),.098)
        m.box('cu',knee,(.125,.163,.128))
        m.gem('brass',knee-Z*.068,.048,.045,Z,4)
        m.rod('iron',knee-Y*.079,vec(.373*sign,1.073,.328),.052)
    m.box('jade',Y*3.018,(.282,2.303,.282))
    for y,h in ((1.912,.132),(2.99,.18),(4.13,.37)):
        m.box('iron',Y*y,(.395,h,.395))
        m.box('brass',Y*(y+.057),(.406,.065,.406))
    for s in (-1,1):bracket(m,Y*2.84,X*s,1.09,1.28,.116)
    bracket(m,Y*2.63,-Z,1.46,1.5,.153)
    m.rod('iron',Y*3.99,Y*3.99-Z*.68,.094)
    lantern(m,Y*3.376-Z*.64,.722)
    for x in (2234.5,2239.5,2244.5,2250.5,2254.5):k.add('hot_wall',x,146,-2826.5)
    m=k.new('bay_rib')
    for s in (-1,1):
        base=Z*(s*2.57)
        m.rod('ink',base,base+Y*.24,.154)
        for i,(l,r) in enumerate([(0,.42),(.42,1)]):
            a=base*(1-l)+Y*(.174+.89*l+.742*sqrt(l))
            b=base*(1-r)+Y*(.174+.89*r+.742*sqrt(r))
            m.rod('jade',a,b,.164);m.rod('brass',a-Y*.08,b-Y*.08,.046)
        m.rod('cu',base+Y*.039,Z*(s*.63)+Y*.039,.071)
        m.rod('brass',base*.44+Y*1.10,base*.22+Y*.043,.048)
    m.rod('iron',-Z*.68+Y*.039,Z*.68+Y*.039,.105)
    m.gem('honey',Y*.064,.14,.386,Y,4)
    m.box('snow',Y*1.97,(.29,.165,.29))
    for x in (2234.5,2237,2239.5,2242,2244.5,2247.5,2250.5,2252.5,2254.5):
        k.add('bay_rib',x,150.13,-2829.08)
    from terrace import pane
    m=k.new('truss_roof')
    for j in range(5):
        h=[.136,1.055,1.776,1.055,.136][j]
        z=[-2.57,-1.491,0,1.491,2.57][j]
        m.box('ink' if j%2 else 'jade',vec(0,h,z),(5.01,.13,.138))
        m.box('snow',vec(0,h+.089,z),(5.006,.052,.154))
    for s in (-1,1):
        for i,(l,r) in enumerate([(0,.42),(.42,1)]):
            a=vec(0,.174+.89*l+.742*sqrt(l),s*2.57*(1-l))
            b=vec(0,.174+.89*r+.742*sqrt(r),s*2.57*(1-r))
            for j in range(5):
                o=X*(j-2.5)
                pane(m,o+a,o+b,o+X+b,o+X+a,(i+2)*5+j+s)
                if i==0:
                    m.rod('brass',o+a,o+b,.037)
                    z=a+.014*Y+o+X*.44
                    m.box('snow',z,(1.08,.099,.32))
                    m.gem('frost',z-Y*(.163+.048*j),.051,.346+.12*j,Y,4)
    for x in (2237,2242,2247,2252):k.add('truss_roof',x,150.13,-2829.08)
    m=k.new('winter_vine')
    for strand in range(5):
        o=vec((strand-2)*.391,0,.03+.065*(strand%2))
        m.rod('twig',o-Z*.624,o,.053)
        for j in range(4+strand%3):
            q=o+vec(.10*sin(strand+j),-.35,.049*cos(1.71*j+strand))
            m.rod('pine',o,q,.043)
            o=q
            n=vec((1 if j%2==0 else -1)*.172,-.333,.166)
            m.leaf('leaf' if strand%2 else 'fern',o+Y*.2,o+n,.116,Z)
            if j%3==1:
                m.gem('lilac' if strand%2 else 'frost',o+n*.56,.058,.14)
    # Underside of the planting balconies and greenhouse gable.
    for x in (2216.5,2223.5,2235.5,2240.5,2247.5,2252.5):
        k.add('winter_vine',x,141.12 if x<2228 else 145.29,-2823.04 if x<2228 else -2822.005,0,.83)
    for x in (2241.5,2246.5,2250.5):k.add('winter_vine',x,151.04,-2832.03,0,.84)
    m=k.new('rail_glass')
    m.box('jade',vec(0,.06,0),(4.926,.13,.126))
    m.box('brass',vec(0,.169,0),(4.928,.073,.146))
    m.box('snow',Y*.227,(4.94,.065,.173))
    for j in range(-4,5):
        x=j*.52
        m.box('ink',vec(x,-.34,0),(.048,.733,.072))
        m.box('jade',vec(x,-.708,0),(.536,.064,.11))
        for s in (-1,1):m.rod('brass',vec(x,-.55,0),vec(x+s*.246,-.26,0),.031)
        if j%3==0:
            m.box('rose',vec(x,-.282,0),(.144,.144,.084),rot(Z,pi/4))
    for x in (2238,2243,2248,2253):k.add('rail_glass',x,147.081,-2822.212)

def build(k):
    arcade(k);nursery(k)
