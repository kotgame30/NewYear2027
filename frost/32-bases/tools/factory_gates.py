"""Moving door panels and wall controls. All new fittings ride on the correct moving leaf."""
from factory_model import P


def entrance(m):
    b=m.b
    hatch=m.kind=='hatch'
    wide=m.kind=='shutter'
    # Draw once. Both the closed chunk model and the individually rendered
    # moving leaf use exactly this geometry, including the stickers on the back.
    for side,lo,hi in ([('left',16,29.9),('right',2.1,16)] if wide else [('left',1.28,14.72)]):
        m.part(side,True)
        x=(lo+hi)/2
        if not m.lab:
            if hatch:
                b(1.84,1.08,4.94,14.16,2.52,6.41,'slate',north='warning')
                for i in range(3):
                    b(3.21,11.38+i*.77,4.81,7.27,11.82+i*.77,6.02,'ocean',north='slot')
                b(3.42,26.42,4.89,10.06,27.78,6.11,'redfin',north='jet_wing')
                b(4.44,4.26,9.79,11.56,11.39,10.75,'ocean',south='janitor')
            elif wide:
                # The two breakaway ribs form a swept chevron when the leaves meet.
                x0=lo+.38 if side=='right' else hi-1.84
                b(x0,3.98,4.62,x0+1.47,24.21,5.67,'ocean',north='exhaust')
                for j in (0,1,2):
                    a=lo+1.48+3.46*j
                    c=2-j if side=='right' else j
                    y=26.42+.47*c
                    b(a,y,4.74,a+3.16,y+1.81,6.3,'redfin',north='jet_wing')
                b(x-4.01,4.39,4.59,x+4.01,8.48,5.4,'midnight',north='grille')
                b(x-4.13,3.88,4.46,x+4.12,4.63,6.12,'chrome')
                b(x-4.16,19.94,9.79,x+4.16,27.75,10.7,'slate',south='salt' if side=='right' else 'delivery')
                b(x-4.63,27.61,9.74,x+4.56,28.28,10.84,'redfin')
            else:
                for j in range(3):
                    y=4.84+1.67*j
                    b(2.14,y,4.63,3.77,y+.96,6.07,'ocean',north='slot')
                    b(12.23,y,4.63,13.86,y+.96,6.07,'ocean',north='slot')
                b(3.08,25.79,4.73,11.41,27.49,6.03,'slate',north='warning')
                b(1.89,11.21,4.77,11.87,12.41,6.11,'redfin',north='jet_wing')
                for x0 in (3.17,10.56):m.bolt(x0+.54,11.81,4.56,4.88,.27)
                b(3.77,3.54,9.79,12.23,11.68,10.63,'steelblue',south='blueprint')
                b(3.44,3.19,9.81,12.56,4.04,10.79,'midnight',south='slot')
            # Riveted folds, never drawn across the central seam or the reader.
            for y in (1.75,28.52):
                for x0 in (lo+1.09,hi-1.09):
                    m.bolt(x0,y,4.48,5.84,.39)
        else:
            if hatch:
                b(3.43,26.76,4.76,11.48,28.94,6.01,'violet',north='circuit')
                b(2.91,1.92,4.71,12.83,3.27,6.06,'ink',north='spring')
                m.slip('hatch','south',7.99,8.14,10.53,8.43,4.91)
                b(3.14,11.03,9.77,12.89,11.62,10.79,'gold')
                for x0 in (1.9,12.96):
                    b(x0,13.27,4.68,x0+1.01,24.83,6.21,'violet',north='tube_i')
            elif wide:
                x0=hi-2.61 if side=='left' else lo+.74
                tube='tube_i' if side=='right' else 'prism'
                b(x0,5.51,4.67,x0+1.84,28.28,6.18,'ink',north=tube)
                for y in (6.27,9.29,12.31,24.48,26.89):
                    b(x0-.11,y,4.47,x0+1.93,y+.64,6.04,'copper')
                b(x-3.68,26.43,4.61,x+3.68,28.19,6.14,'violet',north='generator')
                b(x-4.48,19.65,9.76,x+4.48,28.51,10.67,'jade',south='platy' if side=='right' else 'target')
                m.slip('gatehouse' if side=='left' else 'maze','south',x,7.87,10.23,9.49,5.33)
                b(x-4.89,10.42,9.81,x+4.87,11.16,10.49,'gold')
            else:
                b(2.88,24.76,4.51,11.04,26.37,5.91,'violet',north='spring')
                for i in range(3):
                    b(2.41,12.74+i*2.39,4.49,4.11,13.51+i*2.39,5.44,'copper')
                b(4.14,19.61,9.77,11.86,27.43,10.62,'ink',south='hat')
                b(3.74,26.79,9.82,12.26,27.73,10.81,'copper')
                m.slip('badge','south',7.76,6.86,10.49,8.11,3.71)
                b(3.53,8.41,9.78,12.12,9.27,10.74,'violet')
            for x0 in (lo+.39,hi-1.17):
                b(x0,2.61,5.37,x0+.78,9.43,6.34,'velvet',north='slot')
        m.parts.setdefault('closed',[]).extend(P.move(m.layer,-16 if wide else 0))


def small(m):
    b=m.b
    k=m.kind
    if k=='notices':
        if m.lab:
            # Little graphite crayon and folded corner in the margin.
            b(.87,4.29,11.56,1.68,12.04,13.34,'violet')
            b(1.34,6.13,11.09,1.82,10.71,11.96,'gold',angle=-22.5)
            b(10.03,13.67,11.59,14.94,14.73,14.92,'violet',north='circuit')
        else:
            b(1.12,1.76,11.44,4.96,2.91,14.79,'ocean',north='jet_wing')
            b(1.32,12.54,11.41,5.91,13.87,13.64,'slate',north='slot')
            b(11.57,3.03,11.51,14.89,6.41,13.21,'chrome',north='banana')
        return
    if k=='remote':
        if m.lab:
            b(.69,2.24,8.91,2.67,12.46,12.67,'violet',north='tube_i')
            for y in (3.12,5.71,8.3,10.89):
                b(.43,y,8.63,2.99,y+.71,12.97,'copper')
            b(10.13,13.71,9.73,14.85,15.32,13.12,'ink',north='spring')
        else:
            for x in (1.38,12.65):
                b(x,7.97,8.99,x+1.97,13.04,12.36,'ocean',north='exhaust')
                b(x,12.86,8.74,x+1.97,13.74,13.61,'redfin')
            b(4.07,1.39,8.99,11.91,2.33,12.41,'slate',north='slot')
        return
    if k=='call':
        # The red X has a physical surface. Keep it visible and clear between the jambs.
        if m.lab:
            b(.26,2.06,9.98,2.62,14.41,12.69,'violet',north='prism')
            for y in (2.03,7.34,12.65):b(.17,y,9.74,2.84,y+.73,13.41,'gold')
            b(3.51,14.27,10.11,12.36,15.37,14.34,'violet',north='circuit')
            m.slip('ring','east',15.17,8.17,13.02,5.34,2.96)
        else:
            for x in (.47,13.51):
                m.rail(x,2.81,9.97,x+2.03,13.61,13.22,'ocean')
                b(x+.34,4.21,9.84,x+1.69,11.34,10.74,'slate',north='slot')
                b(x+.12,11.63,9.73,x+1.91,12.37,12.39,'redfin')
        return
    if k=='escape':
        if m.lab:
            b(.98,3.12,6.41,2.44,13.06,10.11,'violet',north='tube_i')
            for x in (1.04,13.68):
                for y in (3.21,6.78,10.35):b(x,y,6.26,x+1.45,y+.6,10.77,'copper')
            m.slip('latch','east',14.33,12.02,11.32,6.66,3.76)
        else:
            b(3.01,1.59,6.19,12.99,2.97,11.53,'slate',north='warning')
            for x in (1.07,13.19):
                b(x,11.07,6.38,x+1.74,13.73,13.61,'redfin',north='jet_wing')
