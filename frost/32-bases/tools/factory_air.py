"""Air and water circuits. The duct bore, manual lever, liquid level,
shaft and side control keep their original clearance."""
from iron_shop import duct_kit


def ventilation(m):
    b=m.b
    lab=m.lab
    if m.kind=='duct':
        m.part('wall',False)
        if lab:
            # Alignment rails keep wall plates visually connected through turns.
            for x in (4.11,11.02):
                b(x,3.54,.12,x+.75,12.41,.63,'violet',north='tube_i')
                for y in (4.36,10.96):b(x-.17,y,.036,x+.93,y+.55,.79,'copper')
            b(5.16,11.27,.09,10.84,12.98,.49,'ink',north='spring')
            b(5.16,3.24,.09,10.84,4.77,.49,'violet',north='circuit')
        else:
            # Brushed steel on a rolled hem, four real corner catches.
            for x in (1.84,12.78):
                b(x,2.38,.13,x+1.41,13.61,.71,'ocean',north='slot')
                for y in (3.26,11.47):
                    b(x-.08,y,.067,x+1.49,y+1.29,.89,'steelblue',north='jet_wing')
            b(5.12,12.16,.093,10.81,13.19,.67,'slate',north='exhaust')
            b(5.11,2.83,.078,10.86,3.34,.74,'redfin')
        # This is the fold-out pattern of the inventory item only.
        m.parts['kit']=duct_kit(m)
        return
    if m.kind in ('damper','grille'):
        door=m.kind=='damper'
        # Narrow fixed brackets face the room from either side. Their tops
        # stay inside the weather seal. The pull handle remains usable from inside.
        for x in (1.06,12.78):
            b(x,14.58,1.64,x+2.17,15.28,5.46,'copper' if lab else 'slate',down='spring' if lab else 'slot')
            b(x,14.58,10.53,x+2.17,15.28,14.36,'violet' if lab else 'ocean',down='circuit' if lab else 'redfin')
        m.part('leaf')
        if door:
            if lab:
                for x in (1.71,13.33):
                    b(x,3.12,.18,x+.94,11.62,.68,'ink',north='prism')
                    for y in (4.01,7.44,10.87):b(x-.11,y,.066,x+1.06,y+.46,.79,'gold')
                b(4.54,10.93,.11,11.46,12.19,.77,'violet',north='spring')
                m.slip('tube','south',8.01,7.14,1.11,8.29,3.97,.135)
                b(3.96,9.21,1.036,12.08,9.64,1.27,'copper')
            else:
                for x in (1.58,12.71):
                    b(x,4.76,.12,x+1.71,9.79,.73,'ocean',north='exhaust')
                    b(x-.14,9.98,.09,x+1.87,10.73,.69,'redfin')
                b(3.71,3.48,1.029,12.31,11.94,1.26,'slate',south='salt')
                for y in (3.09,11.76):b(3.32,y,1.006,12.68,y+.55,1.36,'chrome')
        elif lab:
            b(5.43,4.16,.077,12.78,4.76,.33,'violet',north='spring')
            for x in (5.22,10.58):
                b(x,9.74,.026,x+1.26,10.66,.47,'gold',north='prism')
            b(4.66,12.17,.094,10.6,13.01,.71,'violet',north='circuit')
        else:
            b(8.42,2.47,.051,9.66,11.62,1.37,'ocean',north='exhaust')
            for y in (3.87,9.29):b(8.23,y,.027,9.83,y+.75,1.39,'redfin')
            b(5.82,12.54,.087,11.28,13.07,.77,'alumin',north='slot')
        return
    if m.kind=='blower':
        if lab:
            # Reverse connections around the shaft; a very deliberate L-shaped duct.
            b(12.81,5.09,.28,14.52,12.91,3.91,'violet',north='tube_i')
            for y in (5.11,8.64,12.17):b(12.57,y,.17,14.88,y+.66,4.31,'copper')
            b(3.72,14.26,3.06,6.53,15.69,9.38,'violet',up='prism',north='tube_i')
            b(3.34,14.83,6.52,7,15.93,7.18,'gold')
            b(11.98,5.43,14.41,14.94,10.73,15.49,'violet',south='circuit')
            m.slip('wiggle','south',8,3.33,15.18,7.19,3.11)
        else:
            b(5.67,13.23,.66,10.35,14.31,4.01,'steelblue',north='exhaust')
            for x in (1.45,13.26):
                b(x,5.19,.52,x+1.26,10.41,4.87,'ocean',north='slot')
                b(x-.11,7.49,.39,x+1.36,8.37,5.04,'redfin')
            b(6.41,11.62,14.03,13.21,14.49,15.08,'slate',south='warning')
            b(5.11,14.03,14.1,13.91,14.87,15.28,'redfin')
        return


def water(m):
    b=m.b
    if m.kind=='cistern':
        if m.lab:
            # Graduations and a cork secured by a clamp on the return line.
            m.valve(1.38,4.76,3.14,13.56,1.22,'tube_i')
            for y in (5.31,8.62,11.93):
                b(.14,y,2.93,2.69,y+.46,6.42,'copper')
            b(1.09,13.34,3.89,6.91,14.46,5.62,'gold')
            m.slip('bleed','south',7.93,8.12,15.31,9.16,4.39)
        else:
            b(2.42,13.86,.79,13.53,14.92,4.96,'steelblue',north='jet_wing')
            for x in (.12,14.31):
                m.rail(x,2.31,1.93,x+1.54,13.11,5.05,'ocean')
                b(x+.11,4.12,1.79,x+1.42,10.72,4.87,'slate',north='slot')
                b(x-.08,10.54,1.62,x+1.63,11.27,5.23,'redfin')
            b(1.17,5.47,13.79,7.59,11.98,15.58,'slate',south='salt')
        return
    if m.kind=='sluice':
        if m.lab:
            # Side glass, physical flange and three-section check valve. A real pressure needle in front.
            m.valve(1.44,4.37,4.09,14.69,1.22,'tube_i')
            for y in (6.14,10.58):b(.21,y,2.73,3.19,y+.61,6.04,'gold')
            b(1.03,14.16,3.34,8.07,15.31,5.44,'copper',north='spring')
            b(5.14,13.64,3.06,6.43,15.79,5.74,'violet',north='tube_i')
            m.slip('yes','west',.22,8.09,10.61,8.71,4.04)
        else:
            for x in (1.26,13.51):
                b(x,1.73,3.52,x+1.26,8.94,6.01,'ocean',north='exhaust')
                b(x-.09,2.72,3.31,x+1.37,3.49,6.66,'redfin')
            b(4.36,1.57,2.37,9.13,3.15,3.89,'slate',north='warning')
            b(5.74,13.26,3.11,9.38,14.55,5.42,'slate',north='slot')
            b(2.43,6.61,14.31,8.54,12.79,15.67,'ocean',south='turbine')
        m.part('act')
        for s in (-1,1):
            b(5.94,7.44+2.97*s,.25,6.59,8.12+2.97*s,1.33,'gold' if m.lab else 'redfin',angle=45)
        return
    if m.kind=='diffuser':
        if m.lab:
            # The payload is visible through a central meniscus. Only the return
            # condenser on the shoulder receives an extra sealed ampoule.
            m.valve(1.62,8.44,4.27,14.06,1.42,'prism',True)
            b(.87,13.71,7.71,6.42,14.57,9.59,'copper')
            b(5.89,12.24,7.57,6.69,14.31,10.83,'violet')
            b(.92,3.83,4.12,2.61,5.21,9.04,'violet',north='spring')
            m.slip('inkpot','south',8.53,8.27,15.09,9.44,4.46)
        else:
            b(2.93,14.68,3.44,6.78,15.61,8.21,'slate',north='slot')
            b(1.27,3.67,4.07,2.33,10.33,8.13,'ocean',north='exhaust')
            b(1.14,5.61,3.85,2.52,6.41,8.47,'redfin')
            b(3.22,1.76,4.47,10.63,2.94,8.22,'slate',north='grille')
            b(3.04,5.06,13.86,11.11,13.17,15.43,'ocean',south='chef')
            b(2.79,12.53,13.95,11.37,13.66,15.65,'redfin')
