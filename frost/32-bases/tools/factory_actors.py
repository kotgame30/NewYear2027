"""Short client-side reactions. Model coordinates use the pivots of WorkshopTheatre."""
from factory_model import Mould,DOOF,export,BIND


def make(root):
    m=Mould(DOOF,'actors')
    b=m.b
    # Drawer cage with a narrow door. Perry can reach the copper release tab
    # through the slot on the left. The back is open into the original mechanism.
    m.part('bird_frame')
    for x in (4.91,10.64):
        b(x,6.41,1.22,x+.45,11.44,1.73,'violet',north='copper')
        b(x,6.43,4.19,x+.45,11.44,4.66,'violet')
        for y in (6.59,10.96):
            b(x-.08,y,1.2,x+.51,y+.62,4.64,'copper')
    b(4.78,10.89,1.21,11.23,11.56,4.88,'violet',north='spring',up='circuit')
    b(5.41,11.49,1.63,10.58,11.92,4.17,'gold',north='prism')
    b(5.53,7.14,4.17,10.47,10.86,4.88,'ink',north='circuit')
    for x in (5.01,10.6):b(x,10.11,.61,x+.53,10.97,1.57,'chrome')
    m.part('bird_gate')
    for x in (5.43,6.56,9.21,10.34):
        b(x,6.97,.59,x+.23,10.79,.93,'chrome')
    b(5.4,6.83,.48,10.67,7.27,1.05,'violet',north='copper')
    b(5.36,10.51,.49,10.72,10.88,1.02,'copper')
    m.part('bird_lock')
    b(4.86,7.3,.24,7.57,7.72,.97,'copper',north='gold')
    b(5.26,7.07,.15,5.83,7.93,1.24,'violet',north='slot')
    b(6.96,7.12,.04,7.85,8.17,.79,'redfin',north='slot')
    # A tiny enamel cap on the output chute. It physically closes at the end of the run.
    m.part('jig_lid')
    b(5.15,5.21,1.04,10.85,5.61,4.39,'ocean',up='clean')
    b(5.02,4.66,.86,10.98,5.29,1.37,'redfin',north='warning')
    for x in (5.11,9.92):b(x,5.02,4.01,x+1.04,5.89,4.68,'chrome',up='slot')
    # Small clamp and a glass bell, leaving most of the view of the worker clear.
    m.part('sample_hood')
    b(1.07,11.22,.13,1.44,14.64,.52,'alumin',north='tube_g')
    b(3.12,11.21,.13,3.49,14.64,.52,'alumin',north='tube_g')
    b(1.07,14.45,.14,3.49,14.96,2.77,'ocean',north='slot')
    b(1.32,14.94,.39,3.23,15.46,2.53,'chrome',north='tube_g')
    b(1.89,15.39,.97,2.66,15.84,1.69,'redfin')
    b(1.03,11.04,.07,3.56,11.51,2.78,'ocean',north='warning')
    m.part('sample_drop')
    b(1.88,11.43,.68,2.71,12.46,1.57,'jade',north='juice')
    b(2.07,12.41,.84,2.51,12.98,1.37,'chrome',north='juice')
    # Cloth hangs on the service peg, at true scale on a two-block-wide safe.
    m.part('laundry')
    b(22.33,13.27,15.74,28.09,14.05,15.95,'glaze',south='chrome')
    b(22.51,11.64,15.75,27.94,13.34,15.94,'ocean')
    for x in (22.68,25.79):
        b(x,10.84,15.72,x+1.97,12.81,15.99,'steelblue')
        b(x+.04,10.9,15.69,x+1.91,11.27,16.016,'redfin')
    for x in (22.98,24.31,25.64,26.97):
        b(x,11.78,15.88,x+.37,13.29,16.015,'glaze')
    # A facial puff has volume and a very short life. No persistent particles in the world.
    m.part('burst')
    for (x,y,z,s) in ((0,0,0,.61),(.61,.39,.11,.5),(-.39,.62,-.13,.53),(.47,-.37,.11,.42)):
        b(x-s,y-s,z-s,x+s,y+s,z+s,'glaze' if x>.33 else 'chrome')
    # Each float sits ahead of the coloured glass and behind its raised guides.
    # This is also the visible travelling reference on the graduated window.
    for i,colour in enumerate(('cherise','aqua','mint')):
        m.part('float_'+str(i))
        b(-.61,-.26,.105,.57,.27,.39,'ink',north='violet')
        b(-.53,-.077,.026,.55,.13,.271,'chrome',north='glaze')
        b(-.31,-.27,.046,.34,.32,.249,colour,north=colour)
        b(-.18,.27,.13,.15,.41,.35,'glaze')
    # Two different souvenirs that bolt to the travelling charge clamp. The
    # carriage is 2.75 pixels wide and has 6.29 pixels of free vertical travel.
    m.part('lunar_cradle')
    b(-1.43,0,-1.47,1.43,.44,1.47,'slate',north='warning')
    b(-1.15,.42,-1.25,1.15,.84,1.25,'steelblue',north='jet_wing')
    b(-.56,.82,-.48,.56,1.52,.48,'ocean')
    for sgn in (-1,1):
        a=sgn*1.74
        b(a-.19,1.34,-.27,a+.19,3.83,.24,'alumin')
        u=sgn*1.18
        b(u-.67,.87,-.25,u+.67,1.38,.26,'ocean',angle=22.5*sgn)
        b(a-.26,2.77,-.32,a+.26,3.43,.35,'gold',north='slot')
    b(-1.97,3.65,-.19,-1.53,4.35,.22,'ocean',angle=-22.5)
    b(1.53,3.65,-.19,1.97,4.35,.22,'ocean',angle=22.5)
    b(-1.68,4.19,-.18,-.89,4.64,.21,'steelblue',angle=22.5)
    b(.89,4.19,-.18,1.68,4.64,.21,'steelblue',angle=-22.5)
    b(-1.1,4.48,-.23,1.1,4.91,.25,'riveted',north='slot')
    b(-.44,4.91,-.52,.44,5.23,.52,'redfin')
    m.part('lunar_surface')
    # The polar axis is the centre of this irregular, cratered globe.
    for j in range(7):
        y=-1.33+.38*j
        r=(.57,.96,1.21,1.33,1.21,.96,.57)[j]
        m.pot(0,0,y,y+.38,r,'chrome' if j>=4 else 'glaze' if j>=2 else 'alumin',n=5)
    for x,y,z,d in ((.49,.18,-1.13,.37),(-.49,-.41,-1.02,.37),(-.46,.49,-.96,.21),
                    (-.72,.05,.97,.34),(.23,.52,1.09,.24),(.48,-.11,1.14,.28)):
        b(x-d,y-d*.8,z-.18,x+d,y+d*.8,z+.18,'mercury',north='steelblue')
        b(x-d*.48,y-d*.42,z-.22,x+d*.64,y+d*.49,z+.22,'alumin')
    b(-1.42,-.33,-.41,-1.19,.47,.29,'mercury')
    b(1.04,-.29,-.48,1.37,.37,.31,'steelblue')
    m.part('lunar_signal')
    b(-.91,.47,-1.29,.91,.76,-1.13,'tube_g',light=11)
    b(-.09,1,-.05,.1,1.89,.12,'chrome',light=9)
    b(-.62,1.51,-.08,-.06,1.88,.08,'redfin',light=7)
    # A very small garden gnome on a wound spring. One single key indicates
    # that it is a hardware ornament, never an entity.
    m.part('gnome_stand')
    b(-1.31,0,-1.26,1.31,.27,1.31,'copper')
    b(-1.12,.26,-1.07,1.12,.47,1.12,'jade',north='spring')
    for i in (-1,1):
        a=i*.49
        b(a-.4,.44,-.91,a+.4,.88,.54,'ink')
        b(a-.29,.85,-.37,a+.29,1.39,.31,'jade')
    b(-.96,1.13,-.59,.96,2.11,.61,'aqua')
    b(-.76,1.94,-.55,.76,2.59,.57,'jade')
    b(-.98,1.37,-.63,.98,1.66,.66,'ink')
    b(-.27,1.31,-.71,.27,1.71,-.58,'gold')
    b(.67,1.71,-.37,1.23,2.37,.33,'jade')
    b(.86,1.33,-.5,1.28,1.87,.26,'peach')
    m.part('gnome_nod')
    b(-.91,2.33,-.64,.91,3.65,.71,'peach')
    for i in (-1,1):
        a=i*.42
        b(a-.24,2.96,-.74,a+.24,3.34,-.58,'glaze')
        b(a-.11,2.99,-.8,a+.11,3.22,-.68,'jet')
        b(a-.41,2.36,-.84,a+.41,2.78,-.59,'glaze',angle=22.5*i)
        b(i*.96-.18,2.59,-.34,i*.96+.18,3.21,.47,'peach')
    b(-.33,2.58,-1.07,.33,3,-.67,'copper',north='peach')
    b(-1.04,2.02,-.64,1.04,2.52,.61,'alumin',north='glaze')
    b(-.67,1.83,-.76,.67,2.26,-.37,'chrome')
    b(-.4,1.53,-.82,.4,1.96,-.5,'glaze')
    b(-1.04,3.35,-.84,1.04,3.79,.83,'redfin')
    b(-.77,3.76,-.62,.76,4.27,.68,'redfin')
    b(-.54,4.22,-.57,.58,4.73,.52,'redfin',angle=22.5)
    b(-.59,4.58,-.34,.04,5.23,.38,'redfin',angle=22.5)
    b(-.89,5.01,-.25,-.28,5.46,.28,'redfin',angle=-22.5)
    b(-1.06,4.87,-.22,-.78,5.29,.21,'gold')
    m.part('gnome_arm')
    b(-1.33,1.31,-.3,-.71,2.39,.31,'jade')
    b(-1.48,.98,-.38,-.91,1.56,.27,'peach')
    b(-1.28,.97,-.24,-1.11,1.17,1.16,'copper')
    b(-1.52,.78,.85,-.89,1.41,1.39,'gold',south='blink')
    m.part('gnome_key')
    b(-.12,-.11,0,.12,.11,.73,'copper')
    b(-.87,-.24,.69,.87,.24,.92,'gold')
    for i in (-1,1):
        a=i*.66
        b(a-.21,-.37,.64,a+.21,.37,.98,'copper',south='slot')
    # The small eccentric knob on each reel describes a complete circle.
    # Viewed from the back, rotation is around the hub and not a UV offset.
    for lab in (False,True):
        m.part('reel_f' if lab else 'reel_g')
        rim='gold' if lab else 'riveted'
        core='copper' if lab else 'redfin'
        m.disc(0,0,0,.19,1.81,'grille',rim,n=7,back='prism' if lab else 'turbine')
        for x,y in ((1.12,0),(0,1.12),(-1.12,0),(0,-1.12)):
            b(x-.34,y-.34,.137,x+.34,y+.34,.274,'ink' if lab else 'jet',angle=45)
        b(-.53,-.53,.125,.53,.53,.376,core,south='blink' if lab else 'logo',angle=45)
        b(-.21,1.22,.19,.21,1.81,.34,'mint' if lab else 'glaze')
    m.part('crank_mark')
    b(7.23,11.73,2.07,8.77,12.67,3.16,'redfin',north='slot')
    for key,parts in m.parts.items():
        if parts:
            export(root/('theatre/'+key+'.json'),dict(ambientocclusion=False,textures=BIND,elements=parts))
