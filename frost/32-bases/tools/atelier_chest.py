"""Front controls and mechanical line-of-sight markers for registered anchors.
The vault works in the native 16 x 16 leaf co-ordinate system and is scaled
to a two-block-wide housing. Neither marker has an inventory dependency."""

def core(m):
    # Both casing halves have a detachable side return and cable loom. Keep
    # port centres fully bare, even for an old one-block specimen.
    m.select('base',True)
    rim=m.pick('brushed','chrome','brass')
    line=m.pick('wire','blue','tube')
    for s in (-1,1):
        x=8+s*5.96
        m.spindle(x-.36,8.48,12.11,x+.36,15.78,13.07,line)
        m.b(x-.67,11.06,12.06,x+.67,12.38,13.52,rim,south='latch')
        m.b(x-.54,13.32,12.2,x+.54,15.49,14.54,'rubber',south='ribs')
    m.b(4.22,12.26,13.64,11.78,15.93,15.72,'dark',south='!coreface')
    m.b(3.43,12.11,12.2,12.57,12.4,15.76,rim,south='latch')
    # Below the rear plug is a secured terminal strip.
    for j in range(3):
        x=6+2*j
        m.b(x-.65,2.13,13.68,x+.65,3.98,15.42,'dark',south='bolt')
        m.b(x-.31,3.83,13.96,x+.31,4.59,15.18,('red','blue','brass')[j])
    if m.gru:
        m.ring(8,7.64,4.57,.67,.59,1.52,'brushed')
        for s in (-1,1):
            x=8+s*4.56
            m.b(x-.56,6.12,.36,x+.56,9.17,1.56,'steel',north='tape')
            for y in (6.34,8.94):m.fasten(x,y,.23,.26,'chrome')
        # The filter inspection hatch has a foot lever and small ratchet.
        m.rail(5.41,10.59,1.76,.87,.41,'rubber')
        for x in (4.11,10.59):m.b(x,1.17,.54,x+1.47,2.32,2.11,'band',north='boot')
    if m.lab:
        # Keep the second compartment clear of the actual drawer and hat.
        m.spindle(14.03,2.72,.59,14.72,13.73,1.66,'brass')
        for j in range(6):
            y=3.12+j*1.72
            m.b(13.75,y,.47,15.01,y+.52,1.94,'tube',angle=22.5)
        m.b(10.03,11.85,.82,13.12,12.52,1.67,'red',north='ribs')
        m.fasten(13.18,12.15,.59,.37,'brushed')
    if m.nii:
        # The original terminal scale remains legible between the ceramic
        # sockets and the selector. Plomb on the back of the right-hand door.
        for j in range(4):
            x=7.51+1.59*j
            m.b(x-.51,2.77,.67,x+.51,4.12,1.84,'rubber',north='fuse')
            m.b(x-.36,3.89,.51,x+.36,4.58,1.06,'pale',north='bolt')
        m.b(13.78,3.31,13.18,14.01,5.42,14.98,'wire',angle=-22.5)
        m.b(13.44,2.87,14.37,14.86,3.99,15.32,'red',south='latch')
    m.select('head',True)
    # Backplane accessible before assembly against a wall.
    m.b(3.93,7.63,12.44,12.07,12.01,15.61,'dark',south='mesh')
    m.ticket(4.24,7.96,15.27,11.76,11.72,15.94,'south')
    for s in (-1,1):
        x=8+s*5.96
        m.b(x-.39,.12,12.11,x+.39,6.42,13.07,line)
        m.b(x-.68,.51,12,x+.68,1.54,13.76,rim,south='latch')
        m.b(x-.44,3.82,12.35,x+.44,8.27,14.02,'rubber',south='ribs')
        m.b(x-.62,7.69,12.26,x+.62,8.88,14.3,rim,south='bolt')
    if m.nii:
        # Sealed mechanical annunciator, directly below the dial.
        x,y=3.02,4.52
        m.b(.78,2.42,.37,5.23,6.43,1.61,'hood',north='mesh')
        m.b(1.13,6.01,.31,4.83,6.54,1.53,'rim')
    elif m.gru:
        # Bronze bridge over the two command desks. Its two exterior
        # shock mounts cannot reach the tray, moving workers or their tools.
        for x in (1.36,14.64):
            m.b(x-.76,1.38,.78,x+.76,9.06,3.44,'dark',north='mesh')
            m.spindle(x-.32,1.66,.47,x+.32,8.32,1.17,'chrome_y')
            for h in (2.31,7.11):m.b(x-.59,h,.36,x+.59,h+.76,1.39,'band',north='clip')
        m.ring(8,12.18,2.93,.44,.53,1.58,'chrome')
        x,y=12.54,12.08
        m.b(x-1.59,y-1.45,.72,x+1.59,y+1.74,2.64,'dark',north='mesh')
        m.b(2.42,10.63,.66,5.08,13.61,1.86,'dark',north='fuse')
    else:
        # A visible safety latch in front of the dial housing. Lift the
        # striped safety bar when the real control is disabled.
        x,y=4.21,6.96
        m.b(x-1.5,y-2.27,.41,x+1.62,y+2.35,1.52,'hood',north='ribs')
        m.b(x-1.43,y+1.82,.33,x+1.37,y+2.24,1.73,'brass')
        for h in (2.47,4.01,5.55,7.09):
            m.b(10.83,h,.52,12.16,h+.51,1.86,'copper',angle=22.5)
    # All three are mechanically latched semaphore indicators. No raw
    # charge, protection or registration information goes over the wire.
    m.select('flag',True)
    m.b(x-1.12,y-.81,.19,x+1.12,y+.81,.72,'dark',north='latch')
    m.b(x-.81,y-.36,.09,x+.81,y+.36,.24,rim,north='tape' if m.lab else 'strip')
    m.select('flag_on')
    m.b(x-.55,y-.21,.04,x+.55,y+.21,.16,'green',north='on',shine=True)
    m.select('flag_fault')
    m.b(x-.64,y-.29,.03,x+.64,y+.29,.11,'red',north='low',shine=True)

def vault(m):
    m.select('case',True)
    rim=m.pick('nickel','chrome','brass')
    pad=m.pick('rubber','dark','copper')
    # Inspection jack on the inside. In particular this is a fixed plate:
    # even with the leaves open there is no clue to contents or value.
    m.b(5.28,5.03,12.86,10.72,8.43,14.92,'hood',north='mesh')
    m.ticket(5.56,5.39,12.69,10.44,7.83,13.27)
    for x in (4.66,11.34):
        m.spindle(x-.17,3.37,12.81,x+.17,10.23,13.43,pad)
        for y in (4,9.55):m.b(x-.4,y,12.45,x+.4,y+.54,13.84,rim,north='bolt')
    # Reverse side has two external tie rods and a replaceable service bay.
    for x in (2.14,13.86):
        m.b(x-.26,1.73,13.22,x+.26,14.31,15.89,pad,south='ribs')
        for y in (3.28,7.13,11.39):
            m.b(x-.48,y,14.08,x+.48,y+.87,15.95,rim,south='bolt')
    # Keep the existing laundry scene on the back outside this region.
    m.b(4.14,8.56,14.18,11.86,11.7,15.91,'case',south='!lugs')
    m.b(4.02,8.17,14.66,11.98,8.58,15.98,'dark',south='latch')
    # Right-hand service key and cotter. The centre wheel must be free
    # to travel +2.8 on the other leaf before both doors fold inward.
    m.select('right',True)
    x,y=3.79,6.06
    m.rib(2.32,4.26,1.39,5.13,7.89,2.95,'hood',.36)
    m.drum(x,y,1.26,1.13,1.63,'steel','mesh')
    if m.nii:
        m.b(2.52,7.73,1.27,4.92,8.92,2.34,'rim',north='label')
        m.b(2.78,4.17,1.11,4.71,4.68,1.85,'brass',north='latch')
        m.b(2.39,5.61,1.09,2.73,6.87,2.17,'red',north='fuse')
    elif m.gru:
        m.ring(x,y,1.25,.25,.96,2.07,'chrome')
        for j in range(3):
            y0=4.48+.38*j
            m.b(4.63,y0,1.17,5.04,y0+.17,2.01,'band',angle=-22.5)
        m.b(2.57,7.62,1.1,4.86,8.18,2.35,'dark',north='ribs')
        # Four-stud seal under the guard, out of the way of the rig.
        for j in range(4):
            cx=6.71+.86*j
            m.b(cx-.21,1.04,.59,cx+.21,1.54,1.21,'chrome',north='bolt')
    else:
        # Silly external crank with a three-quarter-turn escapement.
        m.b(2.59,4.61,.91,2.96,7.64,1.85,'tube',north='vial')
        for y0 in (4.48,5.27,6.85,7.49):
            m.b(2.36,y0,.83,3.16,y0+.22,2.23,'brass',angle=-22.5)
        m.b(3.37,7.25,1.21,5.15,7.94,1.82,'tape')
    m.select('follower',True)
    if m.nii:
        m.drum(x,y,.96,.78,1.33,'brass','rotor')
        m.b(x-.74,y-.15,.42,x+.74,y+.15,.88,'rubber')
        m.b(x-.72,y-.14,.39,x-.37,y+.14,.51,'red')
    elif m.gru:
        m.drum(x,y,.94,.71,1.24,'dark','rotor')
        m.drum(x,y,.63,.53,.84,'band','collar')
        m.b(x-.09,y+.48,.41,x+.09,y+.86,.81,'band')
    else:
        m.clutch(x,y,.72,.92,key='brass')
        m.b(x-.73,y-.24,.16,x-.44,y+.24,.85,'green',north='led')
    m.fasten(x,y,.34,.19,'brushed')
    # The travelling proof scale on the ring has 12 major steps. The
    # pointer itself is a separate lever set by the authoritative notch.
    m.select('ring',True)
    import math
    for i in range(13):
        t=math.pi*i/12
        u=8+math.cos(t)*1.01
        v=3.08+math.sin(t)*1.01
        a=.088 if i%3==0 else .048
        m.b(u-a,v-a,.351,u+a,v+a,.614,rim if i<11 else 'red')
    m.select('index',True)
    m.b(8.63,3.025,.107,8.96,3.135,.24,m.pick('red','band','green'))
    m.select('wheel',True)
    if m.nii:
        m.b(7.84,8.48,.13,8.16,9.24,.77,'brass',north='latch')
    if m.gru:
        m.ring(8,7.3,1.94,.18,.33,.79,'chrome')
        for xx,y in ((8,9.35),(8,5.25),(5.95,7.3),(10.05,7.3)):
            m.b(xx-.14,y-.14,.19,xx+.14,y+.14,.57,'band',north='bolt')
    if m.lab:
        m.b(7.45,8.79,.16,8.55,9.26,.66,'tape',angle=-22.5)
        m.b(7.74,9.25,.21,8.26,9.8,.69,'tube',north='vial')
