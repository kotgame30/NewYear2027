"""Warm propagating beds and gravity-fed rills, based on the 04 lower nursery section."""
from facets import *
from architecture import bracket, lantern

def nursery(k):
    # The same arch has a low profile under the walkway and a deep, lit profile at the store.
    for deep in [0,1]:
        m=k.new('store_bay' if deep else 'bed_bay')
        top=7.91 if deep else 3.92
        drop=2.21 if deep else 1.17
        for sign in (-1,1):
            o=X*sign*2.568
            base=o+Y*(top-drop)
            bracket(m,base,-sign*X,2.572,drop,.206 if deep else .172)
            m.box('iron',base,(.216,.314,.295))
            m.box('brass',base+Y*.078,(.221,.067,.312))
            m.box('jade',X*sign*2.674+Y*1.013,(.726,.269,.132))
            m.box('cu',X*sign*2.68+Y*.844,(.719,.083,.124))
            m.box('ink',X*sign*2.68+Y*.207,(.718,.083,.124))
            if deep:
                o=X*sign*1.338+Y*(top-.487)
                m.rod('jade',o,o+Y*.47,.081)
                m.box('glaze',o+Y*.188,(.19,.137,.174))
                m.rod('iron',base+Y*.08,X*sign*2.972+Y*(top-drop-.468),.135)
                m.rod('jade',X*sign*2.576+Y*.956,base,.063)
                m.rod('brass',X*sign*2.72+Y*1.031,base+X*sign*.147,.062)
                m.box('jade',X*sign*2.68+Y*2.15,(.725,.191,.107))
                for i in [0,1,2]:
                    m.gem('sand',X*sign*(2.5+.18*i)+Y*2.15+Z*.048,.053,.111,Z,4)
        m.box('brass',Y*top+Z*.108,(6.023,.063,.071))
        if deep:
            m.rod('iron',Y*(top+.141),Y*6.341,.048)
            lantern(m,Y*5.81,.89)
            for s in (-1,1):
                m.rod('iron',X*s*2.41+Y*6.508,Y*6.93,.079)
                m.rod('jade',X*s*2.41+Y*6.377,Y*6.79,.047)
        else:
            m.gem('glaze',Y*(top-.063)+Z*.13,.189,.418,Y,4)
    for x in (2217.5,2223.5):
        k.add('bed_bay',x,136,-2817.943)
        k.add('bed_bay',x,136,-2823.057,180)
    for x in (2237.5,2243.5,2249.5,2255.5):
        k.add('store_bay',x,136,-2821.94)
        k.add('winter_vine',x+1.82,143.87,-2821.85,0,1.15)
    for x in (2234.5,2246.5,2258.5):
        k.add('apothecary',x,141.85,-2821.743,0,.91,repeat=True)
    # A heated brass grille in the wall of each seven-block bed. The lip follows the
    # stone at y=137, preserving the original plants and the outer snow layer.
    m=k.new('germinator')
    m.box('twig',Y*.457,(6.974,.827,.048))
    for h in (.101,.884):
        m.box('ink',Y*h+Z*.033,(6.991,.111,.088))
        m.box('glaze',Y*(h+.054)+Z*.078,(6.986,.023,.027))
    m.box('jade',Y*.97+Z*.025,(6.997,.113,.145))
    for x in (-3.265,-1.031,1.031,3.265):
        m.box('iron',X*x+Y*.483+Z*.081,(.183,.986,.159))
        m.box('cu',X*x+Y*.78+Z*.089,(.211,.219,.182))
        m.gem('brass',vec(x,.78,.208),.067,.081,Z,4)
    for j in range(3):
        q=Y*.459+X*2.133*(j-1)
        m.box('ink',q+Z*.049,(1.83,.572,.043))
        m.box('honey',q+Z*.07,(1.698,.356,.026))
        m.box('sun',q+Z*.077,(1.594,.252,.029))
        for sign in [-1,1]:
            m.box('brass',q+Z*.092+Y*sign*.196,(1.732,.041,.045))
        for i in range(-2,3):
            m.box('iron',q+Z*.107+X*i*.331,(.047,.481,.031))
    for q in m.quads:
        for i in range(6,24,5):q[i]*=.70
    for x,z in [(2218.5,-2823.5),(2218.5,-2815.5),(2218.5,-2809.5),(2238.5,-2818.5),(2249.5,-2818.5)]:
        k.add('germinator',x,136,z+1.475)
        k.add('germinator',x,136,z-1.475,180)
    # Water runs through dark prismarine channels. The copper boots break at the bridges.
    m=k.new('sluice_edge')
    for s in (-1,1):
        m.box('jade',Z*s*.486+Y*(-.066),(1.003,.167,.089))
        m.box('brass',Z*s*.481+Y*.021,(.969,.032,.066))
        m.box('ink',Z*s*.504+Y*.019+X*.438,(.099,.062,.123))
        for i in range(4):
            q=vec(-.427+.214*i,-.091,.414*s)
            a=q-X*.043
            m.face('fern' if i in (0,3) else 'pine',a,q-Z*s*(.099+.045*(i%2)),q+X*.122,q+Z*s*.037,True)
    m=k.new('sluice_steps')
    for s in (-1,1):
        m.box('iron',Z*.441*s+Y*.025,(.992,.041,.08))
        for i in [-1,1]:m.gem('brass',vec(i*.353,.038,.441*s),.051,.042,Y,4)
    for i in range(7):
        m.box('twig' if i%2 else 'sand',X*(i-3)*.14+Y*.012,(.121,.019,.818))
    for x in range(2226,2259):
        if 2237<=x<=2242 or x==2251:continue # Leave the ice especially clear.
        k.add('sluice_steps' if x in (2228,2229,2230,2244,2245,2254) else 'sluice_edge',x+.5,136,-2814.5)
    for z in range(-2824,-2802):
        if z==-2815:continue
        k.add('sluice_steps' if z in (-2822,-2821,-2820,-2809,-2808,-2807) else 'sluice_edge',2225.5,136,z+.5,90)
    # Sparse stalks growing from the moss bricks. Break the line of bulbs with a wilted head.
    m=k.new('teasel')
    for i in range(5):
        a=i*2.4;d=vec(cos(a),0,sin(a));height=(1.03,.86,.54,.73,.46)[i]
        q=d*.154+Y*height
        m.rod('pine',Y*.01,q,.027)
        m.leaf('leaf',q*.46,q*.79-d*.19,.067)
        m.leaf('fern',q*.23,q*.52+d*.23,.085)
        if i<3:
            m.gem(['sand','twig'],q,.067,.31,Y,5)
            m.gem('snow',q+Y*.107,.071,.182,Y,5)
    for i,(x,z) in enumerate([(2224.77,-2817.5),(2224.84,-2810.8),(2234.5,-2815.24),(2246.1,-2815.18),
                             (2252.73,-2815.19),(2257.21,-2815.15),(2227.21,-2813.93),(2232.7,-2813.91)]):
        k.add('teasel',x,136,z,i*137%360,.65+.13*(i%3))
