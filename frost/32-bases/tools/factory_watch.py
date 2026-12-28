"""Optics, intercoms and detectors. Rotating sights have trim on the moving model.
A decoy uses the same camera renderer. There is intentionally no visible tip-off."""


def camera(m):
    b=m.b
    pan=m.kind=='periscope'
    if m.lab:
        # A carbon pinion turns the camera and its lopsided focus rig as a unit.
        m.rail(6.31,2.7,4.55,9.69,5.67,12.16,'violet')
        b(6.51,3.54,4.19,9.52,4.97,6.11,'gold',north='spring')
        if pan:
            for j in range(3):
                b(.77,3.59+1.53*j,6.67,2.66,4.27+1.53*j,13.07,'copper')
            b(1.19,2.42,6.88,2.16,9.41,12.24,'violet',north='prism')
        m.part('act')
        # Flared glass eyebrow and split iris hinges. The actual aperture is clear.
        for j in range(3):
            y=12.24+.52*(1-abs(j-1))
            b(4.23+j*2.52,y,1.21,6.71+j*2.52,y+1.32,6.84,'violet',north='copper')
        b(3.21,6.49,2.39,4.87,11.86,8.05,'mercury',west='circuit',north='slot')
        b(11.98,7.63,2.32,12.87,12.52,5.53,'violet',north='tube_i')
        for y in (8.02,10.81,12.13):b(11.74,y,2.18,13.16,y+.56,6.12,'gold')
        if pan:
            # Small folded director with a real mast instead of a thin flat graphic.
            b(10.27,11.69,5.91,11.07,15.46,7.22,'copper',angle=-22.5)
            b(10.28,14.7,5.71,12.23,15.63,8.48,'violet',up='prism')
            # The older head ends at 10.61. Fasten the memo to its exterior
            # and leave it inside the keep-out radius of the rotating bracket.
            b(4.09,6.32,10.26,11.92,12.66,10.91,'violet',south='circuit')
            m.slip('sees','south',8.04,9.78,10.84,7.22,3.57,.28)
            b(3.91,11.79,9.24,12.02,12.56,11.06,'violet',south='spring')
            for x in (4.39,10.59):b(x,6.22,10.46,x+.98,7.83,11.12,'gold')
            b(6.53,6.11,10.37,9.48,7.38,11.22,'ink',south='slot')
        else:
            b(4.89,6.54,9.39,11.11,12.76,10.83,'ink',south='platy')
            b(4.44,6.01,9.28,11.56,6.78,10.92,'copper')
            for x in (4.39,11.1):
                b(x,7.02,10.06,x+.57,12.17,10.95,'violet')
                for y in (7.36,11.89):m.bolt(x+.28,y,10.86,11.12,.21)
    else:
        # A cranked fork and anti-vibration dampers that stay still on the mount.
        for x in (4.72,10.09):
            b(x,2.56,5.91,x+1.19,5.29,11.63,'ocean',north='slot')
            b(x,2.81,5.62,x+1.19,3.44,8.69,'redfin')
        m.part('act')
        if pan:
            # Deep periscope sun visor with two concentric hood lips.
            m.rail(3.69,12.34,1.66,12.31,14.15,7.69,'midnight')
            b(3.96,12.59,1.43,12.06,13.46,7.36,'slate',north='jet_wing')
            for x in (3.41,11.7):b(x,7.02,2.39,x+.92,12.63,7.23,'alumin',north='exhaust')
        else:
            for x in (3.19,11.71):
                b(x,8.06,2.53,x+1.11,12.06,6.41,'ocean',north='slot')
                b(x-.06,9.34,2.29,x+1.16,10.16,6.18,'redfin')
            b(5.18,12.91,1.13,10.82,13.72,5.66,'slate',north='grille')
        # Service hatch faces the mounting foot even when the head turns.
        b(4.36,6.34,9.28,11.64,12.91,10.38,'midnight',south='hero' if pan else 'visor')
        for y in (6.22,12.61):b(4.03,y,9.34,11.97,y+.58,10.54,'chrome')
        for x in (4.01,11.39):
            b(x,6.73,9.87,x+.6,12.67,10.68,'ocean',south='exhaust')
            for y in (7.05,12.12):m.bolt(x+.31,y,10.56,10.93,.19)
        b(6.72,5.85,9.24,9.28,6.64,10.57,'redfin')
    for placement in ('mount_floor','mount_ceiling','mount_wall','mount_plate'):
        m.part(placement,False)
        if placement=='mount_floor':
            # Machined lower sole; no cut-out or bare yellow on the heel.
            if m.lab:
                b(4.52,.11,9.79,11.52,1.73,14.79,'violet',south='generator',down='circuit')
                b(4.6,1.37,10.71,11.41,2.31,14.96,'copper',south='slot')
            else:
                b(4.07,.08,9.12,11.93,1.53,15.03,'slate',south='grille',down='clean')
                b(4.23,1.31,9.26,11.84,2.11,15.21,'ocean',south='jet_wing')
                for x in (4.21,10.75):b(x,.15,9.38,x+.91,1.66,15.27,'chrome')


def backplate(m):
    """Four open service wells. Keep the FE socket centred and visible below."""
    b=m.b
    lab=m.lab
    shadow='ink' if lab else 'midnight'
    edge='copper' if lab else 'riveted'
    coat='violet' if lab else 'ocean'
    for x in (1.84,13.37):
        b(x,3.8,14.61,x+.79,13.08,15.77,coat,south='spring' if lab else 'exhaust')
        for y in (4.11,12.66):m.bolt(x+.41,y,15.58,15.94,.213)
    if m.kind=='viewer':
        # The paired reels sit on real stepped shoulders. The indicator strip
        # and the edge of a hanging proof remain visible between both hubs.
        b(2.81,5.19,14.64,13.2,12.87,15.39,shadow,south='circuit' if lab else 'clean')
        for x in (5.64,10.36):
            m.disc(x,10.12,15.27,15.54,2.14,'slot',edge,n=7,back='turbine')
            b(x-.31,6.41,15.32,x+.31,9.1,15.57,edge)
        b(3.21,7.35,15.21,12.79,7.85,15.72,edge,south='slot')
        if lab:
            m.slip('mirror','south',8.04,6.08,15.42,5.07,2.33,.26)
            b(3.45,12.97,14.58,5.98,14.12,15.49,'violet',south='tube_i')
            b(10.03,12.97,14.58,12.55,14.12,15.49,'violet',south='tube_i')
        else:
            b(4.09,12.76,14.57,11.86,13.61,15.44,coat,south='warning')
            for j,name in enumerate(('salt','eyes','hero')):
                x=4.37+2.49*j
                b(x,5.18,15.37,x+2.25,7.37,15.79,'glaze',south=name)
    else:
        # A working mechanical flag follows the patrol selector. At no point
        # does it encode guest names, camera images, coordinates or signal ids.
        b(3.04,10.52,14.74,12.96,12.79,15.43,shadow,south='slot')
        b(3.23,11.42,15.05,12.77,11.75,15.65,edge)
        b(4.16,12.81,14.69,11.84,13.71,15.37,coat,south='pulse' if lab else 'warning')
        if lab:
            for x in (3.03,12.25):
                for i in range(3):b(x,5.84+i*1.72,15.53,x+.72,6.93+i*1.72,15.92,'violet',south='amber')
            b(5.41,5.21,14.73,10.5,5.83,15.73,'copper')
        else:
            b(3.09,5.36,14.83,8.35,10.35,15.66,shadow,south='hero')
            for x in (8.97,10.33,11.69):
                b(x,5.58,14.72,x+.86,10.33,15.71,'ocean',south='tube_g')
                for y in (5.6,9.89):b(x-.07,y,15.34,x+.93,y+.38,15.89,'chrome')
        m.part('act')
        b(7.21,10.76,15.59,8.78,12.39,15.92,'copper' if lab else 'redfin',south='blink' if lab else 'logo')
        b(7.59,10.52,15.77,8.4,11.11,15.97,'china')
        m.part('body')


def displays(m):
    b=m.b
    patrol=m.kind=='patrol'
    backplate(m)
    if m.lab:
        # Asymmetric operator station: a heavy selector hood, recessed
        # service coils and a hinged-looking scope on the far shoulder.
        if patrol:
            for x in (1.14,13.76):
                b(x,2.73,1.74,x+1.47,12.69,7.07,'violet',north='circuit')
                for y in (4.02,8.48,11.46):b(x-.17,y,1.58,x+1.61,y+.48,6.36,'copper')
            b(4.74,13.86,1.87,8.34,15.17,6.03,'gold',north='tube_i')
            m.slip('radar','east',14.98,7.86,9.36,9.21,4.63)
        else:
            m.rail(.16,4.08,1.83,1.87,13.67,10.91,'violet')
            b(.08,6.38,1.61,1.94,12.19,10.61,'ink',north='prism')
            for y in (6.14,8.66,11.18):b(.05,y,1.44,2.02,y+.51,10.34,'gold')
            b(11.14,14.18,1.02,14.71,15.67,8.13,'violet',north='tube_i')
    else:
        if patrol:
            for x in (1.19,12.69):
                b(x,3.27,1.53,x+2.09,12.79,6.61,'ocean',north='slot')
                b(x+.06,10.83,1.42,x+2.04,11.76,8.21,'redfin')
            b(3.31,12.68,1.31,9.24,14.01,5.33,'slate',north='exhaust')
        else:
            b(2.31,13.99,.66,13.81,15.08,6.81,'ocean',north='grille')
            for x in (.46,14.08):
                b(x,4.47,.72,x+1.46,12.79,9.47,'slate',north='exhaust')
                for y in (5.39,10.46):b(x-.06,y,.61,x+1.53,y+.67,6.03,'redfin')


def radio(m):
    b=m.b
    if m.kind=='moth':
        # A dark keyhole and two countersunk loops, never a lit tracking dot.
        m.disc(8,8,14.72,15.24,2.84,'slot','ink' if m.lab else 'jet',n=7,back='circuit' if m.lab else 'grille')
        for x in (5.56,9.55):
            b(x,6.14,14.85,x+.92,10.02,15.48,'violet' if m.lab else 'slate',south='slot')
            m.bolt(x+.46,9.56,15.33,15.69,.2)
        b(7.29,5.04,14.78,8.71,8.02,15.44,'ink' if m.lab else 'midnight')
        m.bolt(8,7.89,15.22,15.89,.52)
        # The spy stays small: folded F-antenna and the watch feed are
        # identifiable up close without adding a luminous location beacon.
        if m.lab:
            b(4.04,6.06,11.07,5.17,11.91,14.94,'ink',north='circuit')
            b(4.37,11.88,11.69,7.48,12.51,13.84,'copper')
            b(10.47,5.43,10.91,11.93,9.68,14.33,'violet',north='tube_i')
            b(10.39,9.41,10.81,12.03,9.79,14.41,'gold')
        else:
            b(4.23,9.76,10.76,5.89,11.33,14.63,'ocean',north='slot')
            b(10.14,9.77,10.76,11.81,11.29,14.63,'ocean',north='slot')
            b(6.08,11.03,10.91,9.94,11.74,13.83,'alumin',north='exhaust')
        return
    if m.lab:
        # Pseudo-parabolic dish. Three stepped rings taper to a pearl feedhorn.
        b(2.76,8.54,8.61,4.02,12.71,11.52,'copper')
        b(1.62,9.46,8.36,5.33,10.57,12.14,'violet')
        m.disc(3.76,12.33,7.42,10.27,3.29,'arc','velvet',n=9)
        m.disc(3.76,12.33,7.27,8.71,2.39,'circuit','mercury',n=7)
        b(3.55,12.06,5.46,4.04,12.59,7.77,'copper')
        m.disc(3.76,12.33,5.12,5.86,.52,'prism','violet',n=5)
        b(13.71,6.62,10.03,15.06,13.88,13.67,'violet',north='tube_i')
        for y in (7.31,9.72,12.13):b(13.58,y,9.82,15.26,y+.56,13.79,'copper')
        m.slip('tilt','east',14.33,4.21,12.76,5.81,3.01)
    else:
        for x in (1.16,13.42):
            b(x,4.07,9.26,x+1.45,12.73,12.44,'ocean',north='exhaust')
            b(x,11.86,8.99,x+1.51,12.56,12.66,'redfin')
        # Double loop antenna with a cross-brace. Keep both round tuners visible.
        for x in (3.36,10.46):
            b(x,12.93,10.63,x+.48,15.57,11.31,'chrome')
            b(x+1.84,12.92,10.63,x+2.29,15.53,11.31,'chrome')
            b(x,15.26,10.58,x+2.29,15.74,11.37,'redfin')
        b(4.81,13.94,10.31,11.24,14.39,12.03,'slate',north='slot')


def alarm(m):
    k=m.kind
    b=m.b
    if k=='trip':
        if m.lab:
            b(4,5.57,10.48,5.51,11.42,14.76,'violet',north='prism')
            b(3.94,9.45,10.32,5.62,10.16,13.76,'copper')
        else:
            b(4.09,10.17,10.14,11.94,11.33,13.55,'slate',north='warning')
            for x in (4.21,10.88):b(x,6.01,10.16,x+.91,9.57,12.21,'ocean',north='slot')
        return
    if k=='bell':
        if m.lab:
            # Offset ringing hammer bracket; the actual bell and pull stay free.
            b(12.32,4.04,10.93,13.63,13.39,14.61,'violet',north='tube_i')
            b(12.13,11.58,10.76,13.86,12.25,14.72,'copper')
            m.slip('whistle','east',13.49,8.06,13.02,5.62,3.57)
            b(3.66,13.06,10.07,8.19,14.08,13.26,'gold',north='spring')
        else:
            for x in (2.12,12.48):
                b(x,4.83,10.38,x+1.42,11.71,14.46,'steelblue',north='exhaust')
                b(x-.11,9.71,10.24,x+1.52,10.57,14.59,'redfin')
            b(5.34,13.23,10.31,10.68,14.56,13.88,'slate',north='slot')
        return
    if k=='beam':
        for x in (3.63,11.07):
            b(x,6.02,9.62,x+1.3,10.07,13.27,'violet' if m.lab else 'ocean',north='prism' if m.lab else 'slot')
            b(x,10.04,9.51,x+1.32,10.87,13.26,'copper' if m.lab else 'redfin')
        b(5.58,11.13,9.73,10.42,12.3,13.42,'violet' if m.lab else 'slate',north='spring' if m.lab else 'exhaust')
        return
    if k=='watch':
        if m.lab:
            b(1.11,4.28,8.04,3.16,12.74,13.01,'violet',north='tube_i')
            for y in (5.41,8.61,11.81):b(.98,y,7.89,3.31,y+.68,13.14,'copper')
            b(10.74,12.77,8.26,14.06,14.33,11.81,'gold',north='spring')
            m.slip('walk','west',1.31,9.37,12.08,7.46,3.61)
        else:
            # Split shield. Its sensor has the same sweep between the two supports.
            for x in (1.49,12.69):
                b(x,6.09,8.01,x+1.84,12.71,12.77,'slate',north='slot')
                b(x,10.33,7.74,x+1.84,11.14,12.87,'redfin')
            b(4.33,13.48,7.94,11.68,14.79,10.84,'midnight',north='grille')
        return
    if k=='geophone':
        for x in (2.04,12.39):
            b(x,1.59,10.69,x+1.61,8.71,14.09,'ink' if m.lab else 'midnight',north='spring' if m.lab else 'slot')
            b(x-.29,1.17,10.4,x+1.89,2.36,14.37,'copper' if m.lab else 'chrome')
        if m.lab:
            b(2.06,11.72,10.38,5.21,14.66,13.41,'violet',north='prism')
            m.slip('sand','east',14.45,9.24,13.02,5.63,3.19)
        else:
            b(4.51,12.87,10.41,11.48,14.59,13.33,'slate',north='pulse')
        return
    if k=='sequencer':
        if m.lab:
            b(1.14,10.14,3.05,3.61,15.19,9.81,'violet',north='spring')
            b(1.51,11.54,2.87,4.79,12.39,8.51,'copper')
            b(13.22,5.37,3.16,14.64,12.31,7.86,'violet',north='prism')
            m.slip('order','east',15.18,8.47,10.14,9.74,4.53)
        else:
            for i in range(3):
                x=4.46+2.61*i
                b(x,11.98,2.75,x+1.74,14.29,7.32,'midnight',north='slot')
                b(x,13.61,2.59,x+1.74,14.42,7.33,('redfin','alumin','ocean')[i])
            b(3.04,3.26,2.74,12.91,4.37,6.03,'slate',north='grille')
        return
    if k=='horn':
        if m.lab:
            # A finned speaking trumpet with a copper rim and a return path.
            for j in range(3):
                x=1.09+j*.56
                b(x,5.47+j*1.86,5.86-j*.44,x+1.31,6.86+j*1.86,13.56,'gold',north='slot')
            b(12.71,5.71,6.61,14.92,13.91,12.79,'violet',north='tube_i')
            m.slip('cone','east',14.74,8.77,11.61,7.58,3.92)
        else:
            # Match the actual loudhailer beside the crew, keep their face visible.
            for x in (1.24,13.07):
                b(x,3.26,6.07,x+1.69,8.27,12.83,'ocean',north='exhaust')
                b(x-.17,7.06,5.96,x+1.84,7.91,13.14,'redfin')
            b(3.72,13.21,8.11,12.33,14.41,13.21,'slate',north='warning')
