"""Elevating fittings use the same head and sliding rail as the shot. A decoy
has the same frontal casting, even in the preview; look at the rear to tell."""


def gun(m):
    from turret_legacy import fittings
    trim(m)
    fittings(m)


def trim(m):
    b=m.b
    lab=m.lab
    k=m.kind
    # Short cradles on the frame leave the FE plug and the rear service port open.
    for x in (1.39,12.77):
        if lab:
            b(x,.81,2.38,x+1.84,3.54,10.43,'violet',north='spring')
            b(x-.09,2.21,2.19,x+1.92,2.88,10.81,'copper')
        else:
            m.rail(x,.77,1.31,x+1.88,3.76,9.12,'ocean')
            b(x+.06,1.14,1.13,x+1.81,3.36,3.74,'steelblue',north='exhaust')
            b(x-.16,2.72,1.06,x+2.03,3.44,6.17,'redfin')
    m.part('yaw')
    if lab:
        b(3.21,5.63,6.17,4.87,8.36,10.54,'violet',west='tube_i')
        b(3.08,6.43,6.03,4.96,6.98,10.68,'copper')
    else:
        b(4.98,5.42,3.97,11.02,6.49,6.27,'slate',north='warning')
        b(4.61,5.21,6.71,5.31,7.23,9.51,'redfin')
    if k in ('lancer','dummy'):
        m.part('head')
        if lab:
            # Slim high voltage bottles trail with elevation, below the pitch limit.
            m.valve(10.03,9.61,11.41,15.31,.91,'juice')
            b(8.43,12.28,5.63,10.79,13.07,8.52,'violet',north='tube_i')
            b(4.63,8.28,5.51,5.46,10.24,10.83,'gold',west='spring')
            b(6.21,8.74,11.94,9.82,11.84,12.84,'violet',south='circuit')
        else:
            # Triple shark fins and wing-bolted heat shroud, sight stays uncovered.
            for j in range(3):
                x=5.63+j*1.41
                b(x,11.82,7.17,x+.64,13.69+(.79 if j==1 else 0),11.31,'redfin',north='slot')
            b(4.74,9.09,5.81,5.43,11.43,11.82,'ocean',west='jet_wing')
            b(10.62,9.17,5.81,11.26,11.38,11.82,'ocean',east='jet_wing')
        m.part('carriage')
        # Four independently constructed outer vanes slide with the barrel.
        for s in (-1,1):
            x=8+s*2.39
            if lab:
                b(x-.24,9.28,.84,x+.24,10.77,3.86,'violet',north='prism')
                b(x-.35,9.07,1.33,x+.33,10.92,1.89,'gold')
                b(x-.38,9.21,2.99,x+.35,10.8,3.47,'copper')
            else:
                b(x-.27,9.37,1.11,x+.27,10.67,4.38,'ocean',north='redfin',east='jet_wing',west='jet_wing')
                b(x-.48,9.69,2.59,x+.48,10.31,3.51,'chrome')
        if k=='dummy':
            m.part('note',True)
            b(9.84,2.5,15.69,13.41,5.96,15.81,'china',south='hat' if lab else 'banana')
        return
    if k=='ratchet':
        m.part('head')
        if lab:
            # A double induction yoke with two mismatched charge colours.
            for j,x in enumerate((3.91,9.47)):
                b(x,12.49,3.71,x+2.54,13.91,10.66,'ink',north='tube_i' if j else 'prism',
                  up='tube_i' if j else 'prism')
                for z in (4.39,7.04,9.69):
                    b(x-.11,12.26,z,x+2.66,14.18,z+.67,'copper')
            b(6.69,12.06,5.08,9.33,13.11,7.62,'gold',north='spring')
        else:
            for x in (3.69,9.31):
                b(x,12.23,3.57,x+3.01,13.42,11.87,'steelblue',north='grille',up='jet_wing')
                b(x+.11,13.33,4.42,x+2.92,13.79,8.81,'ocean',up='slot')
        for side,x in (('left',5.5),('right',10.5)):
            m.part(side,True)
            for s in (-1,1):
                u=x+1.69*s
                b(u-.21,9.04,.89,u+.21,11.06,3.08,'violet' if lab else 'ocean',north='mint' if lab else 'redfin')
            b(x-1.42,11.39,.92,x+1.42,11.85,1.67,'copper' if lab else 'chrome',north='spring' if lab else 'slot')
        m.part('tray',True)
        b(4.28,7.22,2.52,6.53,7.97,4.42,'ink' if lab else 'midnight',north='prism' if lab else 'exhaust')
        return
    # SQUALL has a cold disc instead of a barrel. Leave the rotor and the changing
    # line of frost clear. The cheek coolers spread out towards the rim.
    m.part('head')
    for s in (-1,1):
        x=8+5.33*s
        if lab:
            b(x-.86,7.44,1.26,x+.84,13.29,4.31,'violet',north='tube_i')
            for j in range(3):
                y=7.99+j*2.07
                b(x-.92,y,1.11,x+.95,y+.48,4.77,'copper')
        else:
            for j in range(3):
                y=7.71+j*1.86
                b(x-.78,y,1.01,x+.8,y+1.01,5.41,'ocean',north='slot')
            b(x-.86,12.66,1.21,x+.84,13.71,5.18,'redfin',north='jet_wing')
    if lab:
        b(3.16,13.77,3.54,10.47,14.39,7.41,'violet',north='tube_i')
        for j in range(3):
            x=3.46+j*2.72
            b(x,13.51,3.39,x+.61,14.74,7.67,'gold')
    else:
        m.rail(4.17,13.21,3.15,11.83,14.54,6.68,'slate')
        b(4.71,13.49,2.94,11.29,14.27,5.66,'redfin',north='exhaust')


def traps(m):
    b=m.b
    lab=m.lab
    k=m.kind
    if k=='sentry':
        m.part('act')
        if lab:
            b(2.46,7.19,3.06,3.98,12.31,9.06,'violet',north='tube_i')
            for y in (7.52,9.37,11.22):b(2.29,y,2.92,4.08,y+.61,9.28,'gold')
            b(4.42,12.87,3.76,8.44,14.06,8.67,'violet',north='circuit')
        else:
            for x in (3.22,11.37):
                b(x,7.48,2.63,x+1.42,12.36,8.66,'ocean',north='slot')
                b(x-.1,9.76,2.48,x+1.52,10.49,8.82,'redfin')
            b(5.41,12.88,2.01,10.61,13.74,6.56,'slate',north='exhaust')
        m.part('body')
        if lab:m.slip('frost','east',14.86,8.21,10.78,8.72,3.92)
        else:b(9.46,2.71,5.33,14.61,3.82,9.44,'slate',north='warning')
        return
    if k=='snare':
        # No raised snags above the travel surface. Keep the loop open.
        for x in (1.41,12.29):
            b(x,.25,5.72,x+2.29,1.62,10.41,'violet' if lab else 'slate',up='circuit' if lab else 'jet_wing')
            for z in (5.71,9.82):
                b(x+.11,.39,z,x+2.17,1.8,z+.55,'copper' if lab else 'alumin')
        return
    if k=='drop_floor':
        # Visible only from underneath, allowing the ordinary camouflage to remain.
        for key,x in (('west',1.72),('east',9.83)):
            m.part(key,True)
            b(x,13.86,5.04,x+4.41,14.38,10.98,'violet' if lab else 'slate',
              down=('platy' if lab else 'janitor') if key=='east' else ('circuit' if lab else 'jet_wing'))
            for z in (4.19,11.18):
                b(x-.07,13.74,z,x+4.61,14.63,z+.55,'copper' if lab else 'chrome')
        return
    if k=='shove':
        # The pad rides on the piston. Nothing is painted on the collision plane.
        m.part('head')
        if lab:
            for y in (3.21,11.91):
                b(4.06,y,.23,11.94,y+.62,1.47,'violet',north='prism')
            b(3.86,4.14,2.43,12.14,12.03,2.79,'violet',south='platy')
        else:
            for x in (1.48,13.45):
                b(x,4.59,.52,x+1.07,11.12,1.53,'ocean',north='slot')
                b(x,8.83,.41,x+1.06,9.62,1.81,'redfin')
            b(4.67,4.47,2.62,11.33,11.17,2.86,'midnight',south='hands')
        m.part('body')
        if lab:m.slip('oops','west',.14,8.44,9.54,10.86,5.24)
        else:b(.07,3.57,5.94,.37,12.63,14.94,'slate',west='jet_wing')
        return
    if k=='cut_gate':
        # Trim stays inside the two columns. No cut-outs in adjacent masonry.
        for x in (.12,14.89):
            b(x,3.63,4.04,x+.97,24.67,6.17,'violet' if lab else 'ocean',north='tube_i' if lab else 'slot')
            for y in (4.27,10.82,17.37,23.92):
                b(x-.08,y,3.87,x+1.06,y+.87,6.26,'copper' if lab else 'chrome')
        m.part('brace',True)
        for x in (4.33,9.97):
            b(x,9.71,6.81,x+1.72,10.83,9.19,'violet' if lab else 'ocean',north='prism' if lab else 'redfin')
        return
    if k=='paint_jet':
        if lab:
            b(.41,2.59,1.22,1.98,14.74,5.37,'violet',north='prism')
            for y in (3.66,9.06,13.31):
                b(.18,y,1.03,2.31,y+.67,6.11,'copper')
            m.slip('wash','east',15.74,10.76,9.17,9.43,4.37)
        else:
            b(3.29,13.53,.81,12.71,14.98,5.16,'slate',north='exhaust')
            b(3.07,13.38,.69,12.98,13.93,6.13,'redfin')
            b(12.81,2.31,1.21,14.92,7.14,5.93,'ocean',north='slot')
            b(15.56,5.02,5.01,15.99,13.89,13.86,'slate',east='chef')
        return
    if k=='tines':
        # Mark the hinge without altering the blade row or the warning indicator.
        for x in (.41,13.71):
            b(x,.17,4.31,x+1.86,.94,11.68,'violet' if lab else 'ocean',up='spring' if lab else 'slot')
            b(x,.46,7.27,x+1.86,1.01,8.42,'copper' if lab else 'redfin')
