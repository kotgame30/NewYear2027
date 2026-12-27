"""Weapons, provisioning sling, wind-sculpted roots and watch gallery."""
from masonry import *

def weapons():
    m=make('bucklers')
    for k in range(-9,10):
        m.box('bark' if k%3 else 'wood',k*.366,2.073,-.044,.362,3.664,.158)
    for x in (-3.49,-1.318,1.318,3.49):
        m.box('oak',x,2.008,.05,.216,4.027,.276)
        for y in (.22,.517,3.41,3.74):
            m.box('iron',x,y,.05,.248,.18,.312)
            m.box('brass',x,y,.224,.091,.092,.057,pi/4)
    for y,h in ((.293,.318),(1.282,.146),(2.493,.158),(3.616,.156),(3.982,.236)):
        m.box('wood',0,y,.048,7.236,h,.191)
    for i in (-1,1):
        for j in range(4):
            x=i*(1.71+.448*j)
            h=2.833+.161*(j%3)
            m.box('rope',x,h*.5+.303,.168,.085,h,.084)
            m.box('brass',x,h+.104,.157,.144,.247,.134)
            m.box('steel',x,h+.288,.172,.074,.638,.065)
            for s in (-1,1):
                m.box('edge',x+s*.065,h+.255,.154,.101,.413,.085,s*.224)
                m.line('iron',(x+s*.083,h+.074,.166),(x+s*.212,h-.112,.166),.055)
            for y in (1.291,2.471):m.box('iron',x,y,.209,.179,.095,.074)
        lantern(m,i*2.424,4.392,.099,.585)
    m.box('steel',0,2.543,.221,1.874,1.868,.152)
    m.box('indigo',0,2.565,.309,1.661,1.751,.07)
    for s in (-1,1):
        m.box('steel',s*.436,1.403,.221,1.269,.229,.173,s*.677)
        m.box('ensign',s*.34,1.556,.296,.784,.246,.094,s*.689)
        for y in (2.12,2.764,3.216):m.box('brass',s*.775,y,.347,.062,.059,.042)
    m.box('ensign',0,2.049,.307,1.321,.778,.078)
    m.box('ensign',0,1.73,.306,.911,.91,.079,pi/4)
    snowflake(m,0,2.408,.367,.729,'stitch',.044)
    place('bucklers',3812.094,130,-120.5,-90,1)

def sling():
    m=make('pallet',480)
    for s in (-1,1):
        for z in (-.91,.91):
            m.chain(s*1.65,2.396,z,1.768,.062)
            m.box('oxide',s*1.65,.599,z,.239,.21,.211)
    m.part('stowage',lambda t:rot(.016*sin(tau*t*2),0,(0,.605,0)))
    for k in range(-5,6):
        m.box('wood' if k%2 else 'oak',k*.406,.432,0,.395,.178,2.01)
    for z in (-.917,.917):
        m.box('bark',0,.553,z,4.502,.258,.151)
        m.box('brass',0,.427,z,4.51,.059,.167)
        m.box('iron',0,.275,z,4.461,.198,.232)
    # Segmented planks, diagonal lath, wrapped tent rolls.
    for j,(x,c,h) in enumerate([(-1.436,'oak',1.307),(0,'wood',.978),(1.428,'oak',1.169)]):
        m.box('bark',x,.533+h*.5,0,1.36,h,1.381)
        for s in (-1,1):
            for i in range(-2,3):
                m.box(c,x+.269*i,.545+h*.5,.71*s,.259,h-.037,.081)
            m.box('leather',x+s*.501,.54+h*.5,0,.102,h+.043,1.574)
            for y in (.631,.442+h):
                m.box('oxide',x,y,s*.779,1.38,.107,.079)
                m.box('gold',x+s*.496,y,.829,.076,.061,.039)
            m.line('rope',(x-.45,.694,s*.824),(x+.453,.373+h,s*.824),.071)
    for i,c in enumerate(('ensign','rime')):
        m.box(c,0,1.749,i*.529-.266,1.17,.399,.48,.263,0)
        for s in (-1,1):m.box('leather',s*.346,1.749,i*.529-.266,.116,.443,.522,.263,0)
    place('pallet',3998.5,148.802,-191.5,0,.94)

def roots():
    m=make('uproot')
    def limb(points,r,seed):
        # Split facets and short changes in grain direction keep roots distinct
        # from sawn timbers. Unit coordinates against the existing D3 opening.
        for j,(a,b) in enumerate(zip(points,points[1:])):
            u=r*(1-j/(len(points)-.48))
            p=np.array(a);q=np.array(b)
            m.line('wood' if (j+seed)%3 else 'bark',p,q,u,u*.879)
            m.box('wood',*a,u*.945,u*.93,u*.813,.241*j)
            m.line('oak',p+(u*.143,0,u*.407),q+(u*.105,0,u*.398),.113*u,.141*u)
            m.line('bark',p+(-u*.195,0,u*.417),q+(-u*.202,0,u*.426),.17*u,.153*u)
            if j<2 and seed%2==0:
                m.line('conifer',p+(u*.037,u*.332,u*.18),q+(u*.022,u*.314,u*.145),u*.436,.281*u)
    for s in (-1,1):
        limb([(s*.427,11.353,-.347),(s*.342,9.276,.167),(s*.751,7.614,.486),
              (s*1.849,6.544,.667),(s*2.701,5.197,.843),(s*3.283,3.044,.797),
              (s*3.42,1.307,.722),(s*4.782,.115,1.447)],1.312,2+s)
        limb([(s*.385,8.094,.469),(s*1.371,7.518,1.042),(s*2.416,7.685,1.218),
              (s*3.788,6.564,1.616),(s*4.038,5.196,1.688),(s*4.917,4.227,1.828),
              (s*4.744,3.437,2.033)],.793,2)
        limb([(s*2.14,6.17,.491),(s*2.252,5.741,1.152),(s*1.312,5.218,1.211),
              (s*.876,4.475,1.315),(s*.607,4.22,1.534)],.411,1)
        limb([(s*.415,9.314,-.217),(s*1.774,9.672,.467),(s*3.482,9.533,1.419),
              (s*4.606,8.327,2.416),(s*5.515,8.217,3.713),(s*6.156,7.109,4.334)],.681,4)
        for k in range(5):
            x=s*(2.33+k*.363);h=7.433-max(0,k-1)*.434
            limb([(x,h,1.331),(x+.086,h-.642,1.525),(x-.176,h-1.153,1.555),
                  (x+.011,h-1.736-.612*sin(k),1.547)],.12+.053*(k%2),3)
    # The hooks and climbing rope hang from the ceiling root, clear of the arch.
    # The existing W11 east-west spruce beam fills 105 <= y < 106.
    for x in (-.475,.475):m.chain(x,5.046,.743,.245,.075)
    m.box('oak',0,4.729,.739,1.401,.183,.206)
    lantern(m,0,4.066,.735,.858)
    place('uproot',4019.18,100,-243.5,90)

def gallery():
    m=make('cloister')
    for i in range(-5,6):
        y=5.461-.505*abs(i)
        m.box('wood',i*.669,y,0,.684,.346,1.988)
        m.box('rime',i*.669,y+.201,.099,.686,.114,2.177)
        m.box('snow',i*.669,y+.304,.093,.691,.154,2.114)
        m.box('oak',i*.669,y-.05,1.013,.663,.389,.395)
    m.box('bark',0,3.836,.094,6.153,.409,1.827)
    m.box('wood',0,3.621,.945,6.477,.182,.428)
    for s in (-1,1):
        m.line('oak',(s*2.644,3.868,.997),(0,5.387,.997),.261)
        m.line('bark',(s*2.164,3.584,.938),(s*2.877,2.885,.938),.219)
        m.box('oxide',s*2.819,3.741,1.103,.433,.571,.213)
        m.box('brass',s*2.812,3.687,1.242,.149,.158,.066,pi/4)
        m.chain(s*1.789,3.517,1.006,.392,.063)
        lantern(m,s*1.789,2.691,1.025,.646)
        icicles(m,2.624*s,3.067,1.22,1.457,22+s,.876)
    m.box('indigo',0,3.224,1.211,1.232,1.314,.137)
    m.box('indigo',0,2.694,1.205,.883,.884,.143,pi/4)
    snowflake(m,0,3.165,1.296,.483)
    place('cloister',4092.97,88,-193,90)

def stockade():
    weapons();sling();roots();gallery()
