"""Mounting and power equipment. Keep front connection faces, live bars and physical grips clear."""


def wiring(m):
    b=m.b
    lab=m.lab
    k=m.kind
    if k=='cable':
        # The six connection channels are clear. Losing a neighbour must never
        # leave a stub or a permanently drawn face across a shaft.
        edge=['chrome','gold'][lab]
        for x in (4.91,10.31):
            for y in (4.92,10.34):
                b(x,y,5.23,x+.78,y+.78,10.77,'violet' if lab else 'midnight')
                for z in (5.72,9.69):
                    b(x-.068,y-.072,z,x+.85,y+.85,z+.62,edge)
        if lab:
            b(6.11,9.74,5.02,9.75,10.72,6.53,'violet',north='tube_i')
            b(5.14,9.68,5.12,6.27,10.85,6.87,'copper')
        else:
            b(6.07,9.71,4.87,9.93,10.96,6.13,'ocean',north='slot',up='redfin')
        return
    if k=='meter':
        if lab:
            # Dead reckoning drum under the left cheek. A porcelain scale on
            # the right still rotates the original live hand.
            for j in range(3):
                x=1.28+1.26*j
                b(x,7.23,10.58,x+1.04,13.12,12.46,'ink',north='tube_i' if j==0 else 'prism')
                b(x,9.1-j*.5,10.29,x+1.04,9.49-j*.5,11.02,'copper')
            b(.66,12.75,10.25,5.45,14.01,13.91,'violet',north='generator')
            m.slip('amperes','east',15.74,6.63,12.88,5.77,3.56)
        else:
            b(1.71,7.19,9.99,7.3,8.35,12.31,'slate',north='warning')
            for x in (1.07,13.98):
                b(x,2.38,9.72,x+1.12,6.83,13.26,'midnight',north='exhaust')
            b(6.98,14.11,9.95,14.43,15.51,13.51,'redfin',north='slot')
        return
    if k=='distributor':
        if lab:
            # A splitter gets its own pair of bent conductors and a stepped
            # arc insulator; dial, terminal and loose cable stay distinct.
            for j,x in enumerate((.71,13.06)):
                b(x,2.17,2.97,x+2.19,13.98,5.71,'violet',north='circuit')
                b(x+.47,3.26,2.09,x+1.78,12.73,3.63,'copper')
                for y in (3.33,6.08,8.83,11.58):
                    b(x+.16,y,1.96,x+2.01,y+.52,3.72,'china')
            b(2.67,12.23,2.33,13.34,13.56,4.76,'violet',north='prism')
            m.slip('linkage','south',8.36,9.24,15.43,8.11,4.91)
        else:
            for j,x in enumerate((3.46,8,12.54)):
                b(x-1.42,11.29,1.27,x+1.42,14.02,6.37,'steelblue',north='grille')
                b(x-.37,10.48,1.14,x+.37,12.37,2.31,'ocean')
                b(x-.79,11.6,1.02,x+.79,12.91,2.44,('redfin','chrome','ocean')[j])
            b(.29,1.15,1.27,4.45,3.48,4.87,'slate',north='jet_wing')
            b(11.6,1.15,1.27,15.76,3.48,4.87,'slate',north='jet_wing')
        return
    # Open FE transformer. Keep the two front symbols and the sweep of the needle.
    if lab:
        b(.35,11.98,1.56,3.02,15.13,7.34,'ink',north='spring')
        m.valve(1.89,3.05,3.31,13.16,1.29,'juice',True)
        b(.66,13.6,1.99,5.02,14.63,4.19,'copper')
        b(4.33,14.33,2.28,5.61,15.68,6.36,'violet',north='prism')
        m.slip('warranty','east',15.63,9.04,7.99,9.15,4.42)
    else:
        for x in (1.63,12.92):
            # Two rolled hoops pass under the instrument glass.
            b(x,3.29,1.63,x+1.47,12.7,3.49,'ocean',north='exhaust')
            for y in (5.33,9.91):b(x-.17,y,1.22,x+1.65,y+.7,3.83,'chrome')
        b(5.95,13.02,.66,10.07,14.58,2.02,'riveted',north='spark')
        for x in (3.14,11.44):b(x,12.48,1.06,x+1.42,13.92,3.42,'redfin',angle=45)


def terminals(m):
    # Square connectors are shared with neighbouring power blocks. Keep a clean
    # 6.7 x 6.7 throat, including on the rotating manual generator.
    b=m.b
    lab=m.lab
    base='violet' if lab else 'slate'
    metal='copper' if lab else 'riveted'
    if m.kind=='crank':
        b(2.58,11.56,14.23,13.43,13.68,15.46,base,south='spring' if lab else 'warning')
        if lab:
            m.slip('handle','south',8.07,12.77,15.35,6.1,2.88,.29)
        else:
            for x in (2.12,12.04):
                b(x,5.76,14.45,x+1.86,10.48,15.71,'ocean',south='tube_g')
                for y in (5.62,9.87):b(x-.03,y,15.54,x+1.97,y+.65,15.86,'chrome')
            b(4.05,2.41,14.51,11.91,4.27,15.31,'ocean',south='exhaust')
    elif m.kind=='cell':
        b(4.28,1.39,13.09,11.7,4.43,14.96,base,south='slot' if lab else 'grille')
        if lab:m.slip('backup','south',8,2.78,14.91,5.27,3.04,.28)
        else:
            for x in (2.25,12.05):
                b(x,4.23,14.04,x+1.67,9.12,15.4,'midnight',south='tube_g')
                b(x-.06,8.08,14.51,x+1.71,8.67,15.73,'redfin')
            for x in (5.04,7.53,10.02):b(x,1.94,14.79,x+.97,3.77,15.58,'riveted',south='slot')
    elif m.kind=='wind':
        if lab:m.slip('intake','south',8,2.67,14.82,7.37,3.29,.22)
        else:
            b(2.33,1.8,14.33,13.68,4.42,15.26,'ocean',south='warning')
            for x in (2.48,11.81):b(x,5.94,14.03,x+1.69,10.06,15.12,'slate',south='jet_wing')
    elif m.kind=='solar' and lab:
        m.slip('ice','south',8,2.42,14.77,6.16,2.99,.29)
    for x in (4.11,11.44):
        b(x,4.58,14.04,x+.45,11.39,15.63,metal)
        for y in (4.94,10.85):m.bolt(x+.231,y,15.42,15.94,.253)


def crank(m):
    terminals(m)
    b=m.b
    if m.lab:
        # Oversized eccentric and a spring that belongs to the drive.
        m.valve(1.62,3.67,3.13,13.76,1.38,'juice',True)
        b(.45,13.17,3.01,6.06,14.71,5.74,'violet',north='circuit')
        b(.13,14.51,3.46,2.81,15.61,5.07,'copper')
        b(12.32,2.07,1.19,15.74,4.36,8.17,'violet',north='spring')
    else:
        for x in (.47,12.96):
            m.rail(x,2.13,2.65,x+2.61,11.78,6.83,'midnight')
            b(x+.36,3.97,2.35,x+2.17,10.8,4.39,'alumin',north='exhaust')
            b(x+.03,10.64,2.08,x+2.48,11.32,5.97,'redfin')
        b(3.21,.64,1.37,12.79,1.93,4.15,'slate',north='warning')
    # No blades on the hand grip: this brass cap follows the same crank in motion.
    m.part('act')
    m.disc(8,7.16,1.12,2.19,.76,'slot','gold' if m.lab else 'redfin',n=5)


def roof(m):
    terminals(m)
    b=m.b
    if m.kind=='solar':
        if m.lab:
            # A cut crystal and compensator on the base, below the moving tracker.
            m.valve(2.05,5.31,1.63,7.91,1.31,'prism')
            b(.9,6.93,3.68,4.99,7.96,6.33,'gold')
            m.part('act')
            b(.43,11.31,2.08,1.05,14.42,7.15,'mercury',west='circuit')
            b(.27,12.08,6.27,1.21,14.66,8.24,'violet',up='prism')
        else:
            b(2.01,1.36,1.79,4.84,6.51,5.57,'ocean',north='exhaust')
            b(2.09,2.43,1.42,4.92,3.24,6.88,'redfin')
            m.part('act')
            for x in (.17,14.97):
                b(x,11.56,2.76,x+.77,13.89,12.91,'slate',up='jet_wing')
                b(x,12.41,1.42,x+.77,13.81,3.63,'redfin')
        return
    if m.lab:
        # Insulated feed from the roof down to the little converter.
        for j in range(4):
            y=10.88+5.23*j
            b(5.49,y,5.63,6.54,y+4.91,6.73,'copper')
            b(5.18,y+4.32,5.33,6.83,y+5.36,7.21,'china',north='spring')
        m.part('tower',True)
        for j in (1.56,5.62,10.29):b(5.68,j,5.51,10.32,j+.86,10.81,'copper',north='spring')
        b(5.26,8.51,5.03,7.89,12.41,8.47,'violet',north='prism')
    else:
        for x in (1.08,12.51):m.rail(x,2.07,3.07,x+2.44,11.52,11.42,'ocean')
        b(8.82,5.84,.89,13.71,10.53,4.21,'slate',north='turbine')
        for y in (12.51,24.53):
            b(5.3,y,5.31,10.71,y+1.32,10.72,'redfin')
            b(5.47,y+.98,5.56,10.53,y+1.63,10.57,'alumin')
        m.part('tower',True)
        b(5.19,7.47,5.38,10.85,10.46,10.76,'ocean',north='jet_wing')
        b(5.86,7.31,5.83,10.25,8.24,10.21,'redfin')


def storage(m):
    b=m.b
    if m.kind=='cell':
        terminals(m)
        if m.lab:
            for y in (4.75,6.43,8.11,9.79):
                b(1.53,y,1.01,3.96,y+.83,7.25,'gold',north='spring')
            b(.91,2.19,2.76,2.15,11.95,4.89,'violet',north='tube_i')
        else:
            b(4.11,11.59,1.62,11.89,12.59,4.28,'redfin',north='slot')
            b(4.08,2.45,.65,11.92,3.51,3.24,'midnight',north='warning')
            for x in (3.15,11.71):
                b(x,9.27,1.04,x+1.17,12.38,5.56,'steelblue',north='exhaust')
        return
    if m.kind=='battery':
        if m.lab:
            # Twin exposed vertical terminals with a ground strap high on the tank.
            for j,x in enumerate((2.02,13.36)):
                b(x-.96,22.07,3.19,x+1.07,30.77-j*2.39,7.37,'violet',north='prism')
                for y in (23.18,25.09,27.0):
                    b(x-1.21,y,2.86,x+1.34,y+.64,7.67,'copper')
            b(1.72,26.61,1.99,13.72,27.53,4.93,'china',north='generator')
            m.slip('dial','south',7.72,19.87,15.38,11.1,5.11)
            b(2.71,12.98,2.07,3.63,23.12,5.41,'violet',north='tube_i')
        else:
            # Ejectable half-shells on the sides. Leave the stacked charge bars visible.
            for x in (.22,13.83):
                m.rail(x,3.09,1.36,x+1.91,24.69,5.39,'ocean')
                b(x+.21,6.71,1.16,x+1.62,13.96,4.66,'slate',north='exhaust')
                for y in (5.56,14.25,21.82):b(x-.11,y,.59,x+1.96,y+.67,6.11,'chrome')
            b(1.02,1.89,1.41,14.98,3.36,4.55,'slate',north='warning')
            b(3.33,17.29,13.79,12.73,25.97,15.84,'slate',south='blueprint')
            b(3.15,25.51,14.33,12.93,26.89,15.94,'redfin')
        return
    if m.lab:
        m.slip('bank','south',-9.17,20.36,15.68,11.44,5.71)
        # High voltage coils. A porcelain cap routes the turns to the gridded intake.
        for j,x in enumerate((-13.36,12.31)):
            b(x-.86,7.99,.91,x+1.15,27.51,3.89,'ink',north='prism')
            for y in (10.4,14.9,19.4,23.9,26.3):
                b(x-1.51,y,.72,x+1.61,y+.89,4.01,'copper',north='spring')
        b(-7.12,29.24,.39,7.12,31.54,2.33,'violet',north='generator')
        for x in (4.34,8.11,11.88):m.valve(x,13.98,18.3,28.26,1.63,'juice' if x<5 else 'tube_i')
    else:
        # Long winged skid, service cowl and three raised intake ribs.
        for x in (-15.46,9.92):
            b(x,1.73,.71,x+5.54,4.24,5.91,'slate',north='jet_wing')
        for x in (-12.57,5.97):
            b(x,27.53,.81,x+6.6,30.39,3.28,'ocean',north='exhaust')
            b(x-.21,29.58,.44,x+6.78,30.33,4.13,'redfin')
        b(-5.59,11.46,14.29,6.03,22.91,15.63,'midnight',south='delivery')
        for y in (10.22,22.55):b(-5.87,y,13.71,6.31,y+1.74,15.8,'riveted',south='warning')


def workbench(m):
    b=m.b
    lab=m.lab
    if m.kind=='fabricator':
        # The soldering hood moves with the original slide. Two little cable
        # housings outside the carriage allow sight of the product on the bed.
        if lab:
            m.valve(13.81,5.73,5.47,14.18,1.35,'tube_i')
            b(11.98,13.71,4.76,14.67,15.56,6.53,'violet',north='spring')
            b(9.73,14.64,4.98,13.19,15.29,6.29,'copper')
            m.slip('test','south',8.09,9.33,15.31,9.68,4.68)
        else:
            for x in (.46,13.53):
                b(x,5.71,1.68,x+1.93,12.76,4.91,'ocean',north='exhaust')
                b(x,9.47,1.55,x+1.94,10.43,5.61,'redfin')
            b(4.21,6.28,14.18,11.79,13.76,15.71,'midnight',south='blueprint')
        m.part('act')
        b(5.96,9.97,1.81,10.04,10.54,4.47,'copper' if lab else 'redfin')
        b(6.39,10.28,1.64,9.73,12.87,2.38,'violet' if lab else 'ocean',north='prism' if lab else 'visor')
        return
    if m.kind=='charger':
        # The hand-wired return path of the two jaws ends at the rear socket.
        for i,x in enumerate((2.26,12.26)):
            b(x,3.22,13.69,x+1.48,11.56,15.39,'ink' if lab else 'ocean',south='tube_i' if lab else 'circuit')
            for y in (3.32,7.04,10.91):
                b(x-.22,y,14.57,x+1.68,y+.72,15.73,'copper' if lab else 'riveted')
            a=5.61+5.0*i
            b(a-.86,7,13.87,a+.86,10.66,15.08,'mercury' if lab else 'jet',south='spring' if lab else 'exhaust')
            b(min(x,a),6.32,13.73,max(x,a)+1.21,7.14,15.38,'gold' if lab else ('redfin' if i else 'steelblue'))
        b(4.18,10.26,14.53,11.71,12.37,15.43,'violet' if lab else 'ocean',south='pulse' if lab else 'warning')
        if lab:
            m.slip('ready','west',.88,5.94,8,7.28,3.54)
            # X-ray hood high, working contacts and flat pad exposed below.
            for x in (2.24,10.31):b(x,12.22,10.11,x+3.51,13.23,13.51,'copper',north='tube_i')
            b(2.48,13.76,10.63,13.27,14.32,14.67,'violet',north='spring')
            b(2.57,10.19,9.28,3.67,14.82,11.34,'gold')
        else:
            for x in (1.07,13.07):
                m.rail(x,2.21,.86,x+1.86,7.19,11.96,'ocean')
                b(x+.16,5.66,.61,x+1.68,7.32,8.41,'redfin',up='slot')
            b(6.01,12.84,10.14,10.03,13.85,13.84,'redfin',north='warning')
        return
    if m.kind=='shredder':
        if lab:
            # A large crank shaft followed by a little paper witness on the side.
            b(.26,3.11,4.74,2.03,11.18,12.76,'violet',west='circuit')
            m.slip('waste','west',.35,7.98,8.77,7.89,3.87)
            b(13.64,9.42,3.78,15.36,14.81,12.46,'copper',east='spring')
            b(13.37,9.41,1.68,15.54,14.81,4.27,'violet',north='prism')
        else:
            b(1.03,10.37,.68,5.01,12.02,6.12,'slate',north='jet_wing')
            b(10.98,10.37,.68,14.97,12.02,6.12,'slate',north='jet_wing')
            # Waste drawer with a held lip. It never covers a rotating knife.
            b(2.69,1.14,.31,13.32,2.62,4.26,'midnight',north='grille')
            b(4.72,2.45,.17,11.34,2.93,1.66,'redfin')
            b(4.94,5.11,14.03,11.07,11.21,15.74,'slate',south='janitor')
        return
    if m.kind=='lamp':
        if lab:
            # Crescent hood and starboard ceramic balancer. Opaque additions
            # never cover a luminous surface when the bulb is on.
            for j in range(5):
                y=13.1-abs(j-2)*.49
                b(1.03+2.76*j,y,2.08,3.72+2.76*j,y+1.57,9.63,'violet' if j%2 else 'mercury',north='copper')
            m.slip('lit','east',14.42,7.52,10.06,7.79,3.91)
        else:
            for x in (1.31,13.43):
                b(x,4.88,2.43,x+1.24,11.8,8.36,'ocean',north='slot')
                b(x-.08,9.73,2.38,x+1.28,10.49,8.81,'redfin')
            b(4.17,13.06,2.23,11.83,14.44,9.73,'slate',north='exhaust')
        return
    if m.kind=='booster':
        if lab:
            # Faraday cage round a flywheel. Keep the hub itself on its true axis.
            for x in (.62,13.91):
                b(x,5.46,1.54,x+1.53,11.88,5.68,'violet',north='tube_i')
                for i in range(3):b(x-.18,6.78+i*1.83,1.44,x+1.64,7.11+i*1.83,6.13,'gold')
            m.slip('hot','south',8.01,12.75,15.11,6.72,3.33,.33)
        else:
            for i in range(3):
                b(.56,5.25+i*2.08,2.03,3.01,6.42+i*2.08,6.81,'slate',north='exhaust')
            b(3.21,13.28,2.06,12.76,14.51,8.04,'redfin',north='slot')
            b(4.82,11.12,14.41,11.17,14.47,15.45,'slate',south='exhaust')
        # Bypass pipes and the eccentric of the same crankshaft as the pump.
        for i,x in enumerate((1.12,12.31)):
            b(x,1.49,14.39,x+2.55,14.54,15.49,'violet' if lab else 'ocean',south='tube_i' if lab else 'tube_g')
            for y in (2.02,6.43,12.6):
                b(x-.29,y,14.7,x+2.85,y+1.02,15.85,'gold' if lab else ('steelblue' if i else 'redfin'))
            b(2.42+i*6.37,7.94,14.49,7.21+i*6.37,8.98,15.33,'copper' if lab else 'riveted')
        m.disc(8,8.35,14.46,15.49,2.21,'slot','copper' if lab else 'jet',n=7,back='turbine')
        m.part('act')
        b(7.21,7.56,15.46,8.79,9.14,15.87,'gold' if lab else 'chrome',south='spring' if lab else 'blink',angle=45)
        b(7.68,8.37,15.54,8.32,10.32,15.96,'violet' if lab else 'redfin')
        return
    if m.kind=='last_seal':
        if lab:
            b(1.21,4.04,1.43,3.08,13.33,5.64,'violet',north='tube_i')
            for j in range(4):b(.97,4.32+j*2.31,1.27,3.23,5.33+j*2.31,5.98,'gold')
            # No fake button on the detonation controls.
            b(4.11,2.06,13.79,12.24,12.44,15.07,'violet',south='circuit')
            m.slip('emergency','south',8.18,9.22,15.03,7.01,4.22)
        else:
            for x in (1.13,13.44):
                b(x,5.36,.98,x+1.42,13.62,4.11,'midnight',north='exhaust')
                for y in (6.81,11.52):b(x-.12,y,.81,x+1.56,y+.92,4.55,'redfin')
            b(3.16,1.02,.37,12.83,2.41,6.61,'slate',north='warning')
            b(3.91,4.86,13.66,12.11,13.06,15.17,'slate',south='hands')
