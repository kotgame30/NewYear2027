"""Showpieces with their controls kept accessible. The service side is a
second point of view, not an export of the animation-only front shell."""


def hub(m):
    b=m.b
    m.part('base')
    if not m.lab:
        # Rounded split tail shell. Central, fixed G stays between two tapered outriggers.
        for center in (1.66,14.34):
            m.rail(center-1.11,2.38,1.54,center+1.11,12.77,8.2,'midnight')
            m.rail(center-.81,2.93,1.21,center+.81,12.32,3.8,'alumin')
            b(center-.65,5.04,1.095,center+.65,10.97,1.54,'slate',north='exhaust')
            for j in (3.91,11.08):
                b(center-.83,j,1.02,center+.83,j+.61,2.32,'redfin')
            m.bolt(center,4.25,.84,1.14,.20)
            b(center-.97,.51,1.11,center+.97,1.07,8.05,'chrome')
        b(4.31,1.27,1.11,11.89,2.81,2.27,'ocean',north='warning')
        b(5.09,12.71,.89,10.91,14.26,1.76,'jet',north='pulse',light=6)
        for x in (4.11,11.57):b(x,12.83,.8,x+.53,14.06,1.76,'redfin')
        # Rear snack and maintenance doors either side of the battery sockets.
        for x,t in ((.33,'banana'),(11.13,'blueprint')):
            b(x,3.43,14.3,x+4.54,9.52,15.77,'slate',south=t)
            b(x+.56,9.23,15.3,x+3.95,9.74,15.91,'chrome')
        m.part('head')
        for x in (.12,14.54):
            m.rail(x,2.6,1.47,x+1.34,10.81,10.07,'ocean')
            b(x+.14,4.06,1.22,x+1.17,8.91,3.27,'steelblue',north='jet_wing')
            b(x-.06,8.71,1.14,x+1.4,9.07,6.42,'chrome')
        # Command-room overhead curved windscreen with two spot lamps.
        for x in (2.43,11.41):
            m.disc(x+.82,10.97,1.09,1.67,.65,'blink','chrome',5)
        for x in (1.32,13.33):
            b(x,13.09,2.62,x+1.35,14.07,12.78,'redfin',up='jet_wing')
        b(5.51,14.58,2.66,10.49,15.31,3.6,'steelblue',north='grille')
        # One little lamp hinges with the existing needle.
        m.part('control',False)
        b(7.84,13.79,.335,8.16,14.33,.75,'redfin',north='lemon',light=4)
        return
    # Inator cabinet. A bulky ceramic column on one shoulder leaves the false
    # button and the visitor's drawer completely clear.
    for y in (3.02,11.04,14.27):
        b(.15,y,6.9,1.86,y+1.06,13.9,'violet',north='spring')
    m.valve(1.16,10.52,3.61,11.87,1.14,'tube_i')
    for y in (5.16,7.44,9.69):
        b(.08,y,8.15,1.93,y+.41,12.26,'copper')
    b(10.21,12.37,1.07,15.29,13.32,4.99,'ink',north='smelt')
    # A paper sketch on the back of the filing press, held by a real rail.
    b(2.21,4.62,13.65,8.97,12.93,15.38,'violet',south='target')
    b(1.85,12.73,14.27,9.31,13.64,15.59,'copper')
    m.slip('echo','south',12.46,7.83,15.02,5.75,3.16)
    m.part('head')
    # A radar display, cropped to a circle. The red finder follows the existing pivot.
    m.disc(8,6.02,.52,.78,3.41,'arc','ink',n=11,light=5)
    b(.11,1.34,3.35,1.47,11.16,12.41,'violet',west='circuit')
    m.valve(.85,2.81,1.06,9.98,.8,'prism')
    b(.22,8.98,2.04,1.43,10.74,4.37,'copper')
    # Art-deco fan crown echoing the supplied corporate tower.
    for j in range(7):
        x=1.09+1.79*j;hh=15.96-.19*(j-3)**2
        b(x,13.58,2.13,x+1.66,hh,5.07,'mercury' if j%2==0 else 'velvet',north='violet' if j%2 else 'velvet')
        b(x+.07,hh-.18,1.99,x+1.48,hh+.01,3.01,'chrome')
    for y in (11.7,13.01,14.32):
        b(13.71,y,4.35,15.46,y+.61,6.37,'copper')
    b(14.09,10.29,4.58,15.08,15.38,5.95,'jade',north='tube_i',light=4)
    b(13.84,15.17,4.43,15.31,15.84,6.08,'redfin')
    m.part('control',False)
    b(7.77,7.82,.194,8.23,9.15,.42,'mint',light=10)
    b(7.3,8.42,.16,8.7,8.72,.44,'mint',light=8)


def safe(m):
    b=m.b
    m.part('case',False)
    if not m.lab:
        # Twin pinned guards, hard red corners and folded aluminium handles.
        # Half-resolution XY. The actual sliding runners keep the original play.
        for x in (.26,14.61):
            m.rail(x,1.05,.84,x+1.13,14.8,2.81,'slate')
            for y in (2.23,5.14,10.17,13.08):
                b(x+.063,y,.57,x+1.06,y+.67,2.33,'chrome',north='jet_wing')
                m.bolt(x+.58,y+.31,.46,.62,.124)
        # Recessed inspection chart on the top surface, next to the handle.
        b(4.28,15.78,4.97,11.17,15.98,10.13,'slate',up='blueprint')
        # A tiny washing line across the service corner. The clip really is
        # on the reverse, reachable and in the same place in all door poses.
        b(9.96,7.21,15.59,14.07,7.31,15.73,'chrome')
        b(12.37,6.72,15.66,12.83,7.64,15.96,'redfin',angle=22.5)
        b(12.45,7.14,15.93,12.71,7.36,15.986,'lemon')
        m.part('wheel',False)
        for i in (-1,1):
            b(7.76,8.03+i*1.54-.25,.23,8.24,8.03+i*1.54+.25,.79,'alumin',north='redfin',angle=45)
    else:
        # The eccentric linkage looks extra because it actually follows the dial.
        for x in (.17,14.39):
            b(x,4.06,1.18,x+1.42,10.01,1.79,'ink',north='tube_i')
            for y in (4.05,5.72,7.39,9.11):
                b(x+.03,y,1.04,x+1.38,y+.32,1.71,'gold')
        b(4.9,.46,1.62,10.87,1.82,3.08,'violet',north='spring')
        m.slip('safe','south',7.72,12.81,15.65,6.68,3.15,.19)
        m.part('wheel',False)
        b(7.75,7.82,.12,8.26,9.87,.86,'copper')
        m.disc(8,9.76,.07,.63,.54,'blink','violet',n=5)


def power(m):
    turbo=m.kind=='turbo'
    b=m.b
    if not m.lab:
        # Local X spans -16..16 on these double engines. The rear inspection
        # door opens onto an instrument panel instead of another logo.
        for z in (4.58,11.41):
            b(2.1,13.13,z,10.5,13.94,z+.42,'midnight')
            b(2.42,13.86,z-.08,10.12,14.24,z+.5,'chrome')
        b(-5.01,6.96,13.52,1.84,12.99,15.47,'slate',south='chef' if turbo else 'janitor')
        for x in (-5.29,1.47):b(x,6.56,13.28,x+.66,13.19,15.75,'chrome')
        for x in (1.99,8.62):
            b(x,13.37,2.03,x+.62,14.28,6.21,'redfin',north='slot')
        if turbo:
            # Twin supercharger scoops, projecting heat shield and scarlet fins.
            for x in (3.11,7.17):
                m.rail(x-1.63,12.74,2.42,x+1.67,15.89,11.92,'redfin')
                m.rail(x-1.41,13.11,2.14,x+1.43,15.54,3.73,'slate')
                b(x-1.22,13.32,1.98,x+1.24,15.34,3.14,'midnight',north='exhaust')
                b(x-1.43,13.62,11.18,x+1.42,15.39,12.38,'alumin',south='slot')
            for j in range(4):
                z=3.37+j*2.39
                b(-14.21,9.11,z,-11.43,14.19,z+.78,'redfin',west='jet_wing',angle=22.5)
            b(-11.48,12.29,2.32,-5.24,13.19,3.37,'redfin')
            for x in (-10.97,-9.6,-8.23,-6.86):b(x,13.15,2.68,x+.85,15.79,4.24,'slate',north='exhaust',up='slot')
            for z in (1.41,13.92):
                b(-14.37,2.19,z,-5.77,3.19,z+.46,'redfin',north='jet_wing')
            for j in range(3):
                b(10.3,5.26+1.29*j,1.91,12.9,5.89+1.29*j,5.07,'steelblue',north='chrome',angle=22.5)
        else:
            # Single intake, short tail fin. The intake isn't a second moving wheel.
            for i in range(3):
                x=3.54+i*1.03
                b(x,13.17,3.77,x+1.63,14.46+i*.62,12.13,'steelblue' if i!=1 else 'alumin',north='exhaust')
            b(7.17,13.13,3.52,9.34,14.69,11.92,'slate',north='slot',up='turbine')
            b(-13.51,10.83,8.42,-11.48,14.96,10.49,'alumin',west='jet_wing',angle=22.5)
            b(-14.17,14.58,8.03,-11.81,15.46,10.97,'redfin')
            b(-12.72,2.07,1.02,-4.76,3.28,2.31,'slate',north='bullet')
        return
    if turbo:
        # A three-bore colour engine carried by the *front* bridge of the turbo.
        # This leaves the entire throw of the real cut-out and both lamps clear.
        # The floats (theatre/float_*) are driven by WorkshopTheatre, never baked.
        b(1.48,10.35,1.31,8.93,14.57,2.38,'ink',north='circuit')
        b(1.38,10.13,.37,8.98,10.72,3.67,'violet',north='copper')
        b(1.41,10.36,.1,8.91,10.56,1.14,'chrome',north='slot')
        for i,(x,col) in enumerate(((2.69,'prism'),(5.2,'tube_i'),(7.68,'juice'))):
            y=(14.83,15.88,14.83)[i]
            b(x-.96,10.68,.39,x+.96,y-.57,1.97,col,north=col,light=6)
            for sign in (-1,1):
                a=x+sign*.94
                b(a-.12,10.57,.14,a+.12,y-.4,1.77,'copper' if i==1 else 'mercury')
            for n in range(3+i%2):
                v=11.11+n*.75
                b(x-.85,v,.26,x-.35+n%2*.18,v+.12,.69,'glaze')
            b(x-1.11,y-.77,.16,x+1.11,y-.29,2.65,'violet',north='chrome')
            b(x-.76,y-.31,.58,x+.76,y,2.43,'copper',up='generator')
        # Serrated heat vanes on the outboard edge, completely behind the switch.
        for j in range(6):
            y=4.05+j*1.67
            b(-15.87,y,3.13,-13.57,y+.95,13.97,'velvet',west='circuit',north='copper',axis='x',angle=22.5)
            b(-15.97,y+.34,2.33,-14.88,y+.66,4.06,'copper')
        for j,x in enumerate((4.36,8.06,11.76)):
            b(x-1.31,13.34,6.92,x+1.31,15.41,9.17,'violet',up='turbine')
            b(x-.79,15.36,7.16,x+.79,15.82,8.94,'chrome',up=('prism','tube_i','juice')[j])
        b(-15.61,4.42,4,-14.08,13.31,13.69,'ink')
        m.slip('turbo','west',-15.69,8.51,8.83,9.02,4.33)
        m.slip('turbo','south',-9.87,8.8,15.14,9.31,4.48)
    else:
        m.valve(-14.69,2.81,5.08,15.88,1.27,'tube_i',True)
        b(-15.07,5.44,4.03,-14.27,5.99,10.74,'copper')
        b(-15.41,14.62,3.12,-14.04,15.24,10.24,'copper',up='spring')
        b(-14.77,14.51,8.15,-3.04,15.31,9.08,'copper',up='bend')
        b(-14.56,13.67,5.12,-6.03,14.48,6.76,'copper')
        b(-7.23,10.57,5.21,-6.24,14.3,6.57,'chrome')
        b(-12.33,2.16,.19,-7.11,3.19,2.76,'violet',north='arc')
        m.slip('fuel','south',-9.76,7.89,15.23,9.59,4.07)
    b(8.42,4.27,13.51,14.93,11.87,15.37,'violet',south='ghost')
    for y in (3.92,11.36):
        b(8.1,y,13.9,15.35,y+.71,15.61,'copper',south='generator')
