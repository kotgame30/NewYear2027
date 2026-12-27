"""Cable shrouds, hanging yards and wind pennant brackets for W11."""
from forge import make,place,pi

def mountings():
    # The two running ropes sit 0.67 blocks either side of the centre.
    # Their posts are only one block thick. Fit a saddle over each cheek.
    m=make('saddle')
    for s in (-1,1):
        m.box('bark',0,.015,s*.572,.635,.395,.168)
        m.box('iron',0,-.045,s*.664,.611,.292,.169)
        for t in (-1,1):
            m.box('oxide',t*.235,-.027,s*.668,.112,.371,.244)
            m.box('brass',t*.235,-.027,s*.813,.073,.073,.061,pi/4)
        m.line('patina',(0,-.413,s*.463),(0,-.127,s*.65),.11,.152)
    for x,y,z in [(3856.5,137.6,-119.5),(3948.5,151.8,-190.5)]:
        for s in (-1,1):place('saddle',x+12*s,y,z)

    # Keeper plates join the beam above the tool rack without moving
    # either of the lanterns dangling from the two ends of the beam.
    m=make('stirrup')
    m.box('iron',0,-.059,0,.224,.258,.167)
    m.box('oxide',0,-.015,0,.399,.087,.323)
    m.box('brass',0,-.133,.096,.088,.085,.043,pi/4)
    for t in (-1,1):place('stirrup',3915.5+t*1.352,149.985,-169.5)

    # Twin chains hang from either side of each yard. Their two sizes
    # match the shorter banners over the bunks and the tall D8 entrance.
    for room,width,run in [('bunk',1.22,1.58),('passage',1.77,.643)]:
        m=make('tie_'+room)
        m.box('oak',0,0,0,width+.44,.158,.178)
        m.box('wood',0,.148,run/2,.287,.174,run+.105)
        m.box('oxide',0,.057,0,.352,.311,.256)
        m.box('gold',0,.045,-.146,.116,.116,.076,pi/4)
        for s in (-1,1):
            m.box('patina',s*width/2,-.026,0,.126,.22,.21)
            m.line('iron',(s*width*.472,.058,.013),(.015*s,.18,run*.75),.081)
    for s in (-1,1):
        place('tie_bunk',3948.5+s*5,150.187,-137.5)
        place('tie_passage',4105.5+s*3.18,80.054,-137.5,180)

    # The flight of steps in the rear timber arch rises by one block to
    # either side of the keystone. The bar is fixed into those shoulders.
    m=make('yard')
    m.box('wood',0,0,0,4.817,.243,.29)
    m.box('snow',0,.141,0,4.674,.071,.276)
    for s in (-1,1):
        m.box('iron',1.222*s,-.07,0,.183,.254,.344)
        m.box('brass',1.222*s,-.065,-.191,.094,.094,.061,pi/4)
        m.line('oak',(s*1.976,.03,0),(s*1.976,.836,.519),.237,.227)
        m.line('patina',(s*1.958,.695,.446),(s*1.464,.063,0),.128)
        m.box('oxide',s*2,.011,0,.257,.368,.39)
        m.box('gold',s*2,.011,-.223,.116,.116,.083,pi/4)
    place('yard',4105.5,86.299,-63.47)

    # All fittings sit beneath the snow and the lamp cap. The extra arm on
    # the windward side gives a 2.37-unit span for the slack in the flag.
    m=make('yardarm')
    m.box('iron',-.173,2.466,0,.42,.154,.174)
    m.line('bark',(-.327,2.466,0),(-.703,2.676,0),.157,.179)
    m.box('bark',-1.602,2.672,0,1.946,.174,.179)
    m.box('snow',-1.603,2.779,0,1.916,.061,.16)
    m.box('patina',-2.37,2.309,0,.112,.767,.114)
    for s in (-1,1):
        m.line('iron',(-.07,1.684,s*.073),(-.98,2.656,s*.106),.079)
        for u in (-2.364,-.991):
            m.box('brass',u,2.67,s*.118,.112,.239,.066)
            m.box('gold',u,2.671,s*.157,.077,.077,.028,pi/4)
    m.box('brass',-2.37,2.088,0,.155,.224,.166)
    m=make('pintle')
    m.box('iron',.204,2.09,0,.472,.107,.116)
    m.line('patina',(0,1.807,0),(.302,2.075,0),.081)
    m.box('brass',.428,2.09,0,.17,.225,.161)
    for x in (4035.5,4048.5,4061.5):
        for k,z,run in [('yardarm',-245.16,-2.37),('pintle',-241.84,.428)]:
            place(k,x,102.91,z,90,.91)
            place('squall',x,102.91,round(z+run*.91,6),90,.91,'dl_calm','furled')
