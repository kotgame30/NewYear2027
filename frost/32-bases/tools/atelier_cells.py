"""Energy storage, from a portable field box to a floor-standing capacitor room."""
from atelier17 import *

def rocker(m):
    # Both visible marks match the switch's two actual hard stops.
    x=m.w*.5
    m.rib(x-3.16,.11,.52,x+3.16,2.51,3.54,'steel',.37)
    m.plate(x,1.31,.45,4.27,1.79,.27,'rubber','blackline')
    m.sample('rocker',delta=(.85,0,0))
    m.sample('mark_off')

def posts(m,z,y,X):
    # Raised ceramic insulators with washers and short copper bus bars.
    for j,x in enumerate(X):
        k='red' if j%2 else 'rubber'
        m.can(x,z,1.29,y,y+.82,'brushed',cap='bolt')
        m.can(x,z,.92,y+.73,y+1.76,k,cap='brass',steps=3)
        m.b(x-.47,y+1.67,z-.47,x+.47,y+2.35,z+.47,'brass',up='bolt')

def feet(m):
    for x in (1.07,m.w-4.12):
        for z in (2.03,10.81):
            m.b(x,0,z,x+3.06,1.09,z+3.23,'rubber')
            m.b(x+.24,.86,z+.29,x+2.83,1.83,z+2.94,'brushed')
    m.top(.73,1.21,1.79,m.w-.73,2.87,14.61,'foot',.74)

def signal(m):
    x,y,z,X,Y,Z=m.bounds('sign_live')
    m.b(x-.26,y-.23,z+.09,X+.27,Y+.24,max(Z+.46,2.23 if m.kind!='battery' else 5.51),'steel',north='off')
    x,y,z,X,Y,Z=m.bounds('current_in')
    m.b(x-.24,y-2.03,z+.31,X+.24,Y+2.03,5.75,'hood',north='ribs')
    for Y0 in (y-2,Y+2):
        m.b(x-.37,Y0-.17,z+.21,X+.37,Y0+.16,3.16,'brushed')
    x,y,z,X,Y,Z=m.bounds('bars10')
    m.b(x-.26,y-.28,z+.037,X+.27,Y+.33,max(z+.58,3.49),'dark',north='mesh')
    if m.gru and m.kind=='battery':
        # The old amber rectangle filled the entire grille. Slender
        # individual light pipes leave room for the cylinder and keyway.
        m.b(7.81,y-.04,z-.068,8.36,Y+.04,z+.43,'brushed')
        for n in range(1,11):
            piece='bars'+str(n)
            m.orig(piece)['elements']=[]
            m.select(piece)
            for i in range(n):
                xx=4.01+5.25*(i%2);yy=7.89+2.28*(i//2)
                m.b(xx,yy,1.784,xx+3.13,yy+.82,1.953,'steel',north='on',shine=True)
        m.select('body',True)
    else:
        for i in range(1,11):
            for e in m.orig('bars'+str(i))['elements']:
                for side in tuple(e['faces']):
                    e['faces'][side]=face(('led' if i<=2 else 'on') if side=='north' else 'dark')
    # A stored charge is shown as a mechanical pointer even with the
    # rocker down. No fake running lamp on a disconnected unit.
    m.sample('act')

def socket(m):
    x=24 if m.kind=='bank' else 8
    m.drum(x,8,3.29,11.67,15.14,'steel',None,'chrome',7)
    m.drum(x,8,2.61,14.82,15.74,'rubber',None,m.pick('case','chrome','brass'))
    m.b(x-1.99,6.01,15.53,x+1.99,9.99,16,'dark',south='port')
    for s in ((1,) if m.kind=='bank' else (0,1)):
        lo,hi=(m.w-3.82,m.w-.39) if s else (.39,3.82)
        m.rail(lo,hi,8,8,2.85,'steel','brushed')
        m.b(m.w-.72 if s else 0,6.23,6.23,m.w if s else .72,9.77,9.77,'rubber',east='port',west='port')
    m.b(x-2.59,.05,5.27,x+2.59,2.12,10.73,'steel',down='port')

def scale(m,x,y,h,z,width):
    # Fixed stop at both ends; a toothed level fork rides in the slot.
    m.b(x-width*.5,y-.64,z,x+width*.5,y+h+.64,z+.81,'dark',north='blackline')
    for i in range(11):
        Y=y+h*i/10
        m.b(x-width*.38,Y-.086,z-.06,x+(.39 if i%5==0 else .03)*width,Y+.086,z+.08,'pale' if i else 'red')
    for Y in (y-.68,y+h+.46):
        m.b(x-width*.56,Y,z-.11,x+width*.56,Y+.27,z+1.51,'brushed')
    m.select('level_fork',True)
    m.b(x-.6*width,y-.23,z-.31,x+.61*width,y+.23,z+.05,m.pick('clip','clip','brass'))
    m.b(x+.28*width,y-.43,z-.53,x+.66*width,y+.43,z+.04,'steel',north='bolt')
    m.select('body',True)

def cell(m):
    m.rib(1.13,2.19,1.39,14.83,5.32,14.32,'hood')
    if m.nii:
        # Field battery with an olive Bakelite handle, an armoured fan
        # grille, individual plugs and a cartridge fuse by the terminals.
        m.rib(.76,4.44,2.18,15.25,11.14,13.71,'case',.61)
        m.top(.56,10.74,2.03,15.44,11.72,13.97,'hood')
        m.b(3.63,6.57,1.74,13.31,10.03,2.84,'pale',north='vent')
        m.b(11.62,5.42,1.46,14.32,10.73,2.71,'steel',north='fuse')
        m.valve(5.42,7.44,1,.87)
        m.valve(8.13,7.44,.98,.89,'red')
        for x in (4.11,11.23):
            m.b(x-.35,11.57,7.21,x+.67,14.66,8.53,'brushed')
        m.rail(4,12.11,14.36,7.86,.8,'rubber')
        posts(m,11.72,11.67,(2.57,13.43))
        m.ticket(4.17,11.68,2.69,11.87,11.88,6.54,'up')
    elif m.gru:
        m.rib(1.11,4.24,2.52,14.87,9.95,13.86,'dark',1.24)
        for x in (4.63,11.37):
            m.drum(x,8.92,3.34,2.33,13.67,'case','brushed','mesh',7)
            m.drum(x,8.92,2.82,1.96,2.76,'steel','rubber')
            m.drum(x,8.92,2.26,1.53,2.29,'chrome','label' if x<5 else 'vent')
            for z in (4.01,10.66):m.drum(x,8.92,3.67,z,z+.78,'chrome',count=7)
        m.rail(3.86,12.17,13.94,8,.74,'brushed')
        for x in (3.77,11.27):m.b(x,10.92,7.43,x+1.01,14.07,8.57,'steel')
        m.rail(5.46,10.53,13.96,8,.85,'rubber')
        m.plate(8,9.01,1.35,8.41,1.39,1.34,'rubber','tape')
        posts(m,4.86,12.21,(4.63,11.37))
        m.ticket(4.59,10.31,13.54,11.41,13.65,13.8,'south')
        m.b(4.39,10.11,11.43,11.6,13.81,13.63,'steel')
    else:
        # Glass jar and a dial salvaged from a diving suit.
        m.rib(1.14,4.13,2.44,12.32,11.26,13.48,'case',1.12)
        m.can(12.13,9.53,2.77,5.12,13.43,'glass',cap='on')
        for y in (6.28,8.13,9.98,11.83):m.can(12.13,9.53,3.05,y,y+.57,'brass',cap='copper')
        m.can(12.13,9.53,1.78,13.41,14.55,'copper')
        m.b(11.86,13.86,9.27,12.53,15.64,9.94,'chrome_y')
        m.rail(4.21,12.19,15.22,9.58,.44,'wire')
        m.can(4.14,9.58,1.24,10.71,15.48,'brass',cap='cross')
        m.bezel(8,8.79,1.77,3.96,'brass','scale','hood',7)
        m.b(3.61,6.54,11.01,10.33,13.12,14.43,'hood')
        m.ticket(3.82,10.04,14.39,10.49,13.43,14.61,'south')
    scale(m,13.78,5.94,4.06,1.18,1.6)

def battery(m):
    if m.nii:
        # A three-tier rack on angle irons with staggered removable jars.
        m.rib(.76,2.24,2.38,15.25,5.55,13.87,'hood')
        m.b(1.59,4.6,10.96,14.53,26.52,13.91,'case',south='ribs')
        for x in (1.42,13.23):m.b(x,4.76,1.97,x+1.43,26.32,12.41,'hood',north='brushed')
        for j in range(3):
            y=5.29+j*5.96
            m.b(1.08,y,1.89,14.88,y+.96,13.25,'steel',north='rim')
            for x in (3.17,7.24):
                m.rib(x,y+1,2.96,x+3.64,y+5.33,10.89,'pale' if j!=1 else 'case',.51)
                m.b(x+.42,y+1.48,2.75,x+3.22,y+4.66,3.83,'dark',north='vial')
                m.b(x+.77,y+5.24,4.22,x+2.17,y+5.87,5.47,'brass',up='bolt')
            m.rail(4.42,9.21,y+5.51,4.82,.31,'copper')
            m.b(10.36,y+3.07,8.52,13.77,y+4.68,11.38,'wire')
        m.b(11.02,6.12,1.17,13.28,24.07,6.71,'case')
        m.b(11.77,19.74,1.11,15.14,23.14,7.61,'steel')
        m.rib(.72,23.45,1.38,15.27,28.76,13.84,'case',.65)
        m.rib(2.36,24.06,.87,5.76,28.09,2.42,'rubber',.43)
        m.b(2.82,24.27,.65,5.27,27.61,1.04,'steel',north='ribs')
        m.b(4.09,28.33,3.52,12.09,29.52,9.62,'brushed',up='vent')
        m.b(3.43,19.91,13.71,12.92,25.19,14.38,'pale')
        m.ticket(3.57,20.23,14.32,12.72,24.82,14.57,'south')
        m.rail(2.71,13.28,29.61,11.02,.58,'copper')
        posts(m,9.72,28.48,(2.43,13.57))
        scale(m,12,6.97,11.64,.81,1.84)
    elif m.gru:
        # Twin armoured flasks, side rails and an actual control loft
        # around the resident worker. The yellow is confined to the latches.
        m.rib(1.11,2.12,1.46,14.88,6.64,13.97,'hood',1.06)
        m.rib(4.81,2.43,1,11.12,6.21,3.67,'brushed',.73)
        for x in (4.38,11.62):
            m.can(x,8.37,3.53,5.64,24.82,'case',cap='bolt',steps=7)
            for y in (6.51,17.64,19.32):
                m.can(x,8.37,3.85,y,y+.82,'chrome',cap='brushed',steps=5)
        m.rib(2.42,6.83,2.21,14.05,19.4,6.12,'steel')
        m.b(.62,6.56,1.06,2.97,20.71,7.74,'hood',north='brushed')
        m.b(13.45,6.57,1.22,15.74,20.33,7.37,'hood',north='strip')
        m.rib(.85,19.53,3.83,15.06,21.04,13.66,'brushed',.53)
        m.rib(1.56,19.78,1.19,9.13,20.81,6.12,'steel',.39)
        m.rib(1.39,20.48,6.34,14.88,27.33,14.16,'dark',1.02)
        m.drum(11.36,24.1,3.76,3.28,10.47,'hood','brushed','mesh',7)
        m.bezel(11.36,24.1,2.55,2.91,'brushed','lens')
        m.b(9.46,22.94,1.89,13.18,26.43,3.38,'dark',north='ribs')
        for x in (1.73,8.74):
            m.b(x-.47,20.15,1.86,x+.47,27.82,2.81,'chrome_y')
            m.b(x-.54,21.06,1.71,x+.54,22.35,2.94,'clip',north='bolt')
        m.rail(1.26,9.18,22.18,1.97,.27,'steel')
        for j in range(3):
            y=27.31+j*.73
            m.top(.94+j*.96,y,1.52+j*.62,14.97-j*.96,y+.76,13.82-j*.62,'hood' if j!=1 else 'chrome',1.12)
        m.b(4.64,29.29,5.41,11.36,30.28,11.64,'brushed',up='label')
        posts(m,11.15,28.71,(3.49,12.51))
        m.ticket(4.05,21.49,14.12,11.96,25.44,14.36,'south')
        scale(m,14.53,7.46,11.79,.93,1.39)
    else:
        # The thermos has an exposed measuring column and an absurd
        # dial almost as large as the bottle it is supposed to read.
        m.rib(1.25,2.51,2.29,14.83,11.94,13.21,'case',1.23)
        m.drum(8,7.83,5.21,1.74,12.97,'hood','steel','mesh',9)
        m.bezel(8,7.83,.77,4.86,'brass','scale','brushed',7)
        m.can(7.31,8.62,5.41,11.15,26.07,'glass',cap='chamber',steps=7)
        m.can(7.31,8.62,5.87,11.77,13.72,'copper',cap='brass',steps=7)
        m.can(7.31,8.62,5.79,25.02,26.47,'brass',cap='copper',steps=7)
        m.can(7.31,8.62,4.62,26.34,27.75,'hood',cap='copper')
        m.can(7.31,8.62,3.44,27.63,28.76,'case')
        m.can(7.31,8.62,1.39,28.71,30.44,'copper',cap='bolt')
        m.b(1,11.62,1.33,2.64,23.71,6.43,'steel')
        m.b(12.13,11.13,5.42,15.49,26.49,10.23,'brass',north='ribs')
        m.b(13.1,21.41,4.23,14.87,30.49,6.28,'copper',north='fuse')
        m.rail(7.02,14.41,30.48,6.07,.59,'wire')
        m.b(6.54,29.48,5.59,7.92,30.93,8.56,'brass')
        m.b(3.22,21.63,12.11,11.62,26.24,15.26,'hood')
        m.ticket(3.46,21.91,15.14,11.43,25.89,15.43,'south')
        scale(m,13.44,16.79,9.07,3.94,1.94)
    # Anchor the top and the service port to the bus, without bridging
    # the air gap in the middle of a jar rack.
    for x in (3.34,12.23):
        m.b(x-.38,3.67,12.29,x+.51,23.09,13.48,'copper')
        for Y in (7.12,13.51,18.42):m.b(x-.62,Y,12.03,x+.74,Y+.65,13.81,'rubber')

def bank(m):
    # The bus is visible from behind. Only the socket on the anchor end
    # accepts the horizontal cable. Insulators sit above their own legs.
    m.b(1.46,2.52,2.16,30.56,9.98,13.87,'hood')
    m.rib(2.12,2.27,1.31,29.88,9.43,4.82,'case',.61)
    m.rail(2.12,29.96,9.68,13.91,.73,'copper')
    if m.nii:
        # A complete charging cubicle with an open centre and panel
        # meters to either side. Each jar sits on an individual tray.
        m.rib(.91,2.36,1.03,31.12,7.44,13.68,'case',.68)
        m.rib(22.84,2.94,.76,29.01,6.42,3.54,'rubber',.43)
        m.b(1.07,6.71,11.02,30.94,28.27,13.44,'hood',south='ribs')
        for x in (1,9.24,21.13,29.88):
            m.b(x-.52,7,1.88,x+1.06,29.17,12.82,'steel',north='brushed')
        for j in range(3):
            y=7.21+j*6.92
            m.b(.63,y,1.62,31.42,y+.93,13.66,'case',north='rim')
            for x in (3.31,10.48,15.74,22.69):
                w=4.94 if 9<x<20 else 6.03
                m.rib(x,y+.92,3.01,x+w,y+5.88,11.83,'pale' if j==1 else 'case',.46)
                m.b(x+.39,y+1.48,2.76,x+w-.38,y+5.21,3.31,'dark',north='vial' if x<20 else 'ribs')
                m.b(x+1.47,y+5.81,4.18,x+3.46,y+6.78,5.63,'copper',up='bolt')
        for x in (6.28,25.86):
            m.rib(x-3.18,20.23,1.44,x+3.19,27.28,6.77,'hood')
            m.meter(x,24.04,.83,2.63)
        m.rib(1.07,27.31,1.49,30.95,29.11,14.01,'case')
        posts(m,8.32,28.93,(3.27,11.02,20.56,28.62))
        m.rail(3.21,28.83,30.77,8.41,.4,'copper')
        m.b(10.03,21.55,1.11,20.95,27.42,4.06,'pale')
        m.ticket(10.29,21.82,.94,20.77,27,1.24)
        m.b(20.37,7.91,1.23,22.27,26.01,6.72,'hood')
        scale(m,21.34,8.63,16.08,.82,1.69)
    elif m.gru:
        # A two-cell submersible around the shift supervisor's control
        # cabin. Wraparound straps connect back to the central spine.
        for x in (7.12,24.88):
            m.can(x,8.25,5.96,8.84,25.68,'case',cap='brushed',steps=9)
            for y in (10.51,20.26,24.88):
                m.can(x,8.25,6.32,y,y+1.16,'chrome',cap='brushed',steps=7)
            m.can(x,8.25,5.28,26,27.38,'hood',steps=7)
            m.can(x,8.25,4.27,27.24,28.61,'brushed',cap='mesh')
            m.can(x,8.25,3.04,28.56,29.57,'steel',cap='label')
            m.drum(x,16.11,4.25,1.46,5.81,'hood','brushed',count=7)
            m.bezel(x,16.11,1.03,3.61,'chrome','label' if x>16 else 'lens','dark',7)
            for j in range(8):
                a=radians(j*45)
                m.fasten(x+3.71*cos(a),16.11+3.71*sin(a),.92,.26,'steel')
            m.b(x-2.67,22.19,1.13,x+2.67,25.41,5.12,'steel',north='vent')
        m.rail(6.88,25.12,22.86,13.42,1.23,'steel')
        m.rib(10.72,8.36,4.68,21.29,20.74,13.74,'steel',.92)
        m.rib(12.23,17.41,1.46,19.71,20.88,8.61,'hood')
        m.rib(11.25,20.61,6.04,20.78,28.11,13.08,'dark')
        for x in (11.57,20.34):
            m.b(x-.48,19.61,1.46,x+.48,28.23,2.43,'chrome_y')
            m.b(x-.59,20.99,1.37,x+.59,22.45,2.52,'clip',north='bolt')
        m.rail(11.25,20.87,22.19,1.75,.39,'brushed')
        for j in range(3):
            m.top(10.81+j,27.64+j*.77,1.13+j,21.16-j,28.48+j*.77,13.71-j,'hood' if j!=1 else 'chrome')
        m.top(13.71,29.88,4.21,18.31,30.94,10.46,'brushed')
        m.b(12.09,12.07,12.11,19.91,16.42,14.53,'hood')
        m.ticket(12.33,12.34,14.42,19.66,16.01,14.73,'south')
        m.b(.68,9.27,1.24,2.53,18.49,7.78,'hood')
        m.b(28.53,8.21,1.42,30.97,24.57,9.86,'dark')
        scale(m,29.73,9.87,13.42,.84,1.89)
    else:
        # A pair of laboratory coils, a miniature elevated console and an
        # oversized dial slung in the gap. The ceramic caps are unequal.
        m.b(1.02,2.42,1.39,31.04,10.33,13.98,'hood',north='ribs')
        m.rail(2.04,29.92,10.42,8,1.34,'brass')
        for x,y in ((6.17,24.37),(25.93,27.82)):
            m.can(x,8.03,4.13,9.73,y,'glass',cap='vial',steps=7)
            m.can(x,8.03,4.62,10.29,11.64,'brass')
            dt=(y-12.77)/6
            for j in range(6):
                a=12.34+j*dt
                m.can(x,8.03,4.56,a,a+.68,'copper',cap='copper',steps=5)
            m.can(x,8.03,4.37,y-.84,y+.61,'brass',cap='cross')
            m.can(x,8.03,3.27,y+.49,y+1.77,'case',cap='sun')
            m.can(x,8.03,1.46,y+1.64,y+3.29,'brushed')
        m.b(5.83,27.13,7.46,6.56,30.88,8.61,'wire')
        m.rail(5.59,26.34,30.53,8.06,.56,'wire')
        m.rib(10.93,8.34,3.71,21.1,21.24,13.78,'case')
        m.rib(11.24,9.66,2.31,20.76,16.12,8.46,'brass',.77)
        m.ticket(11.61,10.63,2.17,20.49,15.06,2.44)
        m.drum(16,22.95,6.16,1.76,12.1,'hood','brushed','mesh',9)
        m.bezel(16,22.95,1.24,5.63,'brass','scale','brushed',9)
        m.b(1.12,8.44,2.09,2.69,23.91,8.61,'steel',north='ribs')
        m.b(29.04,8.91,2.2,31.26,25.88,9.82,'steel',north='ribs')
        scale(m,30.22,10.66,14.28,1.82,1.73)
    for x in (8,19.1):
        m.b(x,7.48,12.22,x+.79,21.76,14.93,'copper')
        for y in (10.34,15.16,21.42):m.b(x-.28,y,12.17,x+1.03,y+.59,15.25,'rubber')
    m.b(11.01,6.22,12.27,17.43,11.12,15.06,'hood',south='fuse')

def storage(m):
    m.clean()
    feet(m)
    rocker(m)
    {'cell':cell,'battery':battery,'bank':bank}[m.kind](m)
    socket(m)
    signal(m)
