"""South nursery return. Outboard cast iron bolted into the stone piers, sloping
fanlights and winter window boxes. All mounts behind the rail, none in a lane.
The five native pier lights sit 0.522 blocks further inboard at y + 1.
"""
from facets import *

def pane(m,a,b,c,d,seed):
    # Leave clear glass between leaded seams. Build a sparse pair of stepped
    # reflections instead of stretching a screen-door pattern across the sky.
    def at(u,v):
        return (a*(1-u)+b*u)*(1-v)+(d*(1-u)+c*u)*v
    def patch(mat,x0,y0,x1,y1):
        m.face(mat,at(x0,y0),at(x1,y0),at(x1,y1),at(x0,y1),True)
    patch('frost',.008,.016,.036,.951)
    patch('glass',.036,.016,.984,.043)
    patch('glass',.978,.043,.996,.981)
    patch('frost',.038,.947,.976,.974)
    if seed%4==0:return
    q=(.18,.56,.12,.43)[seed%4]
    r=(.23,.38,.76,.72,.21)[seed%5]
    for j in range(3 if seed%2 else 4):
        x=q+.053*j
        y=r-.044*j
        patch('ice' if j==1 else 'frost',x,y,x+.053,y+.039)
    if seed%3==0:
        patch('glass',q+.162,r+.031,q+.277,r+.078)

def ironwork(k):
    m=k.new('orangery_pier')
    # From the outside of a stone support, under the lantern, never through it.
    m.box('iron',Y*.52-Z*.135,(.338,.77,.378))
    m.box('jade',Y*2.39,(.204,3.83,.21))
    for h in (.442,.905,1.234,2.526,4.064):
        m.box('iron',Y*h,(.31,.148,.306))
        m.box('brass',Y*(h+.034),(.323,.054,.314))
    m.box('cu',Y*3.976,(.25,.361,.232))
    for s in (-1,1):
        m.rod('jade',Y*.451+Z*.057,vec(.603*s,1.102,.058),.101)
        m.box('brass',vec(s*.085,1.072,.125),(.048,.22,.036))
        # Stepped corbel underneath the lip of the roof.
        m.rod('iron',Y*3.192+Z*.058,vec(s*.51,4.093,.058),.088)
        m.rod('cu',Y*3.361-Z*.006,vec(s*.457,4.066,-.006),.041)
    m.rod('jade',Y*2.514,vec(-.25,4.533,-1.082),.098)
    m.rod('cu',Y*3.637,vec(-.114,3.637,-.612),.058)
    for x in (2235.5,2240.5,2245.5,2250.5,2255.5):
        k.add('orangery_pier',x,146,-2821.978)

def sash(k):
    m=k.new('orangery_light')
    # Five narrow glazed leaves, with an open centre and a cinquefoil fan.
    for y,h,mat in [(1.372,.079,'jade'),(2.692,.088,'jade'),(2.751,.029,'brass'),
                    (4.031,.076,'brass'),(4.131,.176,'jade'),(4.227,.092,'snow')]:
        m.box(mat,Y*y,(4.913,h,.102 if mat=='brass' else .146))
    for i in range(-2,3):
        x=i*.964
        for sign in (-1,1):
            o=X*(x+.48*sign)
            if sign==-1 or i==2:
                m.rod('iron',o+Y*1.377,o+Y*2.704,.051)
            m.rod('cu',o+Y*2.641,X*x+Y*2.275,.033)
        a=X*x+Y*1.397
        # Faint edge panes on either side leave the hills visible over the balcony.
        if abs(i)==2:
            pane(m,a-X*.484,a+X*.484,a+X*.484+Y*1.284,a-X*.484+Y*1.284,i+4)
        m.gem('glaze' if i==0 else 'garnet',X*x+Y*2.328,.094,.069,Z,4)
    crown=Y*2.702
    def rim(t):
        return crown+vec(2.351*cos(t),1.3*sin(t),0)
    for i in range(12):
        t=i*pi/12;a=rim(t);b=rim(t+pi/12)
        m.rod('jade',a,b,.096)
        m.rod('brass',a-Y*.058,b-Y*.058,.031)
        if i%2==0 and i>0:m.rod('iron',crown,a,.055)
        p0=crown*.66+a*.34;p1=crown*.66+b*.34
        color=['garnet','opal','opal','emerald','garnet','glaze'][min(i,11-i)]
        m.face(color,p0,p1,p1*.56+b*.44,p0*.56+a*.44,True)
        if i not in (0,11):
            m.face('frost',p0*.56+a*.44,p1*.56+b*.44,p1*.496+b*.504,p0*.496+a*.504,True)
        m.rod('iron',p0,p1,.042)
        m.rod('iron',p0*.56+a*.44,p1*.56+b*.44,.039)
    # A brass-rimmed centre pane, with a second layer of dark iron on the exterior.
    m.box('iron',Y*2.759,(.416,.416,.105),rot(Z,pi/4))
    m.box('brass',Y*2.759,(.338,.338,.138),rot(Z,pi/4))
    m.box('glaze',Y*2.759,(.239,.239,.157),rot(Z,pi/4))
    for s in (-1,1):
        m.rod('jade',vec(1.784*s,4.073,0),vec(2.392*s,3.276,0),.066)
        m.gem('garnet',vec(2.03*s,3.614,0),.118,.038,Z,4)
        for i in range(3):
            length=(.32,.19,.228)[i]
            m.gem('frost',vec((1.699+.134*i)*s,4.118-length*.39,.112),.052,length,Y,4)
    for x in (2238,2243,2248,2253):k.add('orangery_light',x,146,-2821.978)

def canopy(k):
    # The outer piers of the original W11 deck are offset one block east.
    # Shear each bay so that both ends are seated on ironwork, including the end caps.
    def p(i):
        d,h=[(0,4.266),(.232,5.096),(.491,5.427),(.767,5.052),(1,4.159)][i]
        return vec(d, h, 4.532*d)
    m=k.new('orangery_roof')
    for j in range(1,5):
        a,b=p(j-1),p(j)
        for i in range(5):
            o=X*(i-2.5)
            pane(m,a+o,b+o,b+o+X,a+o+X,5*j+i)
            if i:m.rod('iron',o+a,o+b,.047)
        if j<4:
            m.box('jade' if j==2 else 'iron',b,(5.002,.097,.083))
        if j<=3:
            width=[.242,.095,.154][j-1]
            m.box('snow',b+Y*.067,(5,.076,width))
    m.box('snow',p(0)+Y*.111+Z*.135,(5,.114,.243))
    m.box('snow',p(4)+Y*.159-Z*.088,(5,.127,.392))
    for x in (2237,2242,2247,2252):k.add('orangery_roof',x,146,-2826.51)
    m=k.new('orangery_bow')
    for j in range(1,5):
        a,b=p(j-1),p(j)
        m.rod('jade',a,b,.156)
        m.rod('cu',a-Y*.093,b-Y*.093,.061)
    m.rod('iron',p(0)-Y*.051,p(4)-Y*.051,.082)
    for i in (1,3):
        m.rod('brass',p(i),p(2)-Y*1.249,.055)
    m.box('iron',p(2)-Y*.246,(.176,.482,.172))
    m.gem('glaze',p(2)-Y*.457,.096,.292,Y,4)
    for x in (2234.5,2239.5,2244.5,2249.5,2254.5):k.add('orangery_bow',x,146,-2826.51)

def sill(k):
    m=k.new('orangery_box')
    m.box('twig',vec(0,.94,.33),(3.317,.484,.684))
    m.box('iron',vec(0,.75,.33),(3.41,.115,.735))
    m.box('jade',vec(0,1.103,.33),(3.421,.204,.784))
    m.box('cu',vec(0,1.237,.33),(3.437,.067,.806))
    m.box('snow',vec(0,1.296,.33),(3.283,.09,.689))
    for sign in (-1,1):
        for x in (.718,1.462):
            o=X*(x*sign)
            m.box('iron',o+vec(0,.944,.699),(.089,.512,.073))
            m.rod('jade',o+vec(0,.29,-.204),o+vec(0,.706,.512),.123)
            m.rod('cu',o+vec(0,.337,-.204),o+vec(0,1.108,-.199),.092)
            m.gem('brass',o+vec(0,.94,.734),.075,.078,Z,4)
        m.box('snow',vec(sign*1.094,1.339,.48),(.762,.088,.421))
    for x in (2238,2243,2248,2253):
        k.add('orangery_box',x,146,-2821.978)
    # Distinct rosehip heads, seed sprays and silver leaves in an irregular rhythm.
    for i,name in enumerate(('hips','willow','thyme')):
        rng=random.Random(920+i)
        m=k.new('orangery_'+name)
        for stem in range(1,6 if i!=1 else 5):
            n=X*cos(2.4*stem)+Z*sin(2.4*stem)
            base=n*.15
            h=(.66,.974,.451)[i]*rng.uniform(.7,1.22)
            a=base-Y*.07
            b=base+Y*(h*.62)+n*.116
            c=base+Y*h+n*(.169 if i!=2 else .254)
            m.rod('twig',a,b,.036)
            m.rod('pine',b,c,.028)
            for s in (-1,1):
                q=a+(b-a)*(.47+.124*s)
                tip=q+rot(Y,s*.79)@n*(.28+.07*i)+Y*(h*.54)
                m.leaf('leaf' if i!=1 else 'pine',q,tip,.097+.031*i,Z)
                if i==2 or stem%2==0:
                    m.leaf('snow' if i!=1 else 'fern',q*.38+tip*.62+Y*.027,tip+Y*.027,.049,Z)
            if i==0:
                for s in (-1,1):
                    m.gem('red' if stem%2 else 'wine',c+(X*.089+Y*.064)*s,.101,.217,Y,4)
                m.gem('snow',c+Y*.123+X*.089,.093,.106,Y,4)
            elif i==1:
                for j in range(3):
                    m.gem('lilac' if j<2 else 'snow',c+Y*(.109*j),.127-.021*j,.284,Y,4)
            else:
                m.leaf('frost',b,c+Y*.159,.082,n)
                m.gem('snow',c+Y*.107,.088,.121,Y,4)
    for bay,x in enumerate((2238,2243,2248,2253)):
        for j in range(3):
            idx=[2,1,0,1,0,2,0,1,2,2,0,1][3*bay+j]
            name=('hips','willow','thyme')[idx]
            k.add('orangery_'+name,x+(j-1)*1.063,147.337,-2821.605+(j%2)*.08,(bay*71+j*204)%360,.87+((j*7+bay*11)%4)*.044)

def build(k):
    ironwork(k);sash(k);canopy(k);sill(k)
