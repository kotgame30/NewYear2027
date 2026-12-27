from barracks import *
from insignia import banner,way,raised
from masonry import buildMasonry
from fixtures import buildFixtures
from court import court
from marks import marks
from works import works
from stockade import stockade
from evacuation import rescue
from hydraulics import buildHydro
from anchors import mountings
def flag_link(index,t):
    # The server applies the squall in [0,41) ticks. It sounds 20 ticks
    # beforehand. Interpolate tautness over the same 120-tick cycle.
    phase=t*120
    def smooth(k):
        n=min(1.,max(0.,k));return n*n*(3-2*n)
    tension=1-smooth((phase-41)/14)+smooth((phase-100)/20)
    pin=np.array([0.,2.09,0.])
    start=pin.copy()
    for i in range(index+1):
        shake=sin(9*tau*t-.54*i)*.051+sin(5*tau*t-.34*i)*.071
        pitch=-.805+.725*tension-.049*i*(1-tension)+shake*(.51+.65*tension)
        yaw=.127*sin(t*tau*5-.43*i)+.038*sin(t*tau*12-i*.68)
        path=rot(yaw,1)@rot(pitch,2)
        if i<index:start+=path[:3,0]*.224
    out=path@rot(.087,2)
    rest=pin+rot(-.087,2)[:3,0]*(index*.224)
    out[:3,3]=start-out[:3,:3]@rest
    return out

def relay():
    for i in [-1,1]:
        m=make('port' if i<0 else 'star')
        m.framed(0,0,0,1.39,.935,'night','patina')
        m.box('iron',0,0,.14,1.18,.74,.035)
        m=make('port_on' if i<0 else 'star_on')
        m.framed(0,0,0,1.39,.935,'night','brass')
        for s in (-1,1):m.box('fire',.14*i,s*.14,.16,.51,.125,.095,-i*s*.61)
        m.box('glow',-.16*i,0,.159,.62,.126,.089)
    place('port',4019.929,75.43,-164.31,90,.93,'dl_port','port_on')
    place('star',4019.929,75.43,-162.69,90,.93,'dl_starboard','star_on')
    m=make('echo')
    m.box('wood',0,0,0,7.44,.34,.34)
    for s in (-1,1):
        m.box('brass',s*2.01,-.63,.18,.77,.72,.093,pi/4)
        m.box('night',s*2.01,-.63,.25,.637,.637,.06,pi/4)
        m.line('patina',(s*2,.0,0),(s*1.41,.84,0),.18)
    m.line('gold',(-1.61,.81,0),(1.61,.81,0),.117)
    m.part('base2')
    m.box('teal',0,.47,0,1.61,.95,.48)
    winch(m,0,.52,.33,.68)
    place('echo',4019.85,76.11,-163.5,90)
    for s in (-1,1):
        if s==1:place('vane',4119.5,101.98,-242.5,0,.94)
        place('vane',3856.5+12*s,139.96,-119.5,0,.86)
        place('vane',3948.5+12*s,153.96,-190.5,0,.86)
    # Both hands of the bridge see the same wind. The poles and their
    # lanterns stay on the original deck. The cloth has its own bearing
    # outside the rails so the free edge never crosses the deck.
    for calm in (False,True):
        m=make('windsafe' if calm else 'windsock')
        m.box('bark',0,1.3,0,.146,2.60,.146)
        # Heel fixed into the suspension deck instead of floating just
        # outside its chain. The pole stays above the invisible barrier.
        m.box('wood',0,-.55,0,.188,1.155,.187)
        m.box('oxide',0,-.336,0,.258,.21,.24)
        m.box('iron',0,-.971,0,.257,.16,.238)
        for h in (.09,.28,1.8,2.52,2.64):m.box('oxide',0,h,0,.218,.14,.218)
        m.box('snow',0,2.76,0,.28,.112,.28)
        if calm:lantern(m,0,3.184,0,.757)
        m=make('furled' if calm else 'squall',0 if calm else 360)
        for j in range(8):
            if not calm:m.part('canvas'+str(j),lambda t,j=j:flag_link(j,t))
            ang=-1.24 if calm else -.087
            u=.122+j*.224
            turn=rot(ang,2,(0,2.09,0))
            h=.652-j*.041
            m.box('ensign' if j%2==0 else 'indigo',u,2.09,0,.254,h,.053,spin=turn)
            for s in (-1,1):
                m.box('stitch',u,2.09+s*h*.438,0,.253,.046,.066,spin=turn)
            if j in (1,2,3):m.box('rime',u,2.09,0,.115,.245 if j==2 else .104,.072,pi/4,spin=turn)
    for x in (4035.5,4048.5,4061.5):
        for z in (-245.16,-241.84):place('windsock',x,102.91,z,90,.91,'dl_calm','windsafe')
    for on in (False,True):
        m=make('lens_on' if on else 'lens_off')
        m.box('brass',0,0,0,.407,.409,.22,pi/4)
        m.box('fire' if on else 'ink',0,0,.112,.293,.294,.13,pi/4)
        if on:m.box('glow',0,.025,.19,.158,.17,.041,pi/4)
    for i in range(4):place('lens_off',4019.635,76.153,-164.54+.695*i,90,.93,'dl_lamp'+str(i),'lens_on')
def lookout():
    m=make('scope')
    for s in (-1,1):
        m.line('oak',(s*.5,0,-.37),(0,1.21,0),.121)
        m.box('gold',s*.5,.087,-.37,.17,.174,.166)
    m.line('oak',(0,0,.53),(0,1.21,0),.121)
    m.box('teal',0,1.25,0,.61,.27,.54)
    for z,c,w,l in [(-.68,'leather',.22,.36),(-.38,'gold',.306,.33),(0,'teal',.411,.49),(.41,'brass',.536,.46),(.82,'iron',.676,.39),(1.07,'gold',.731,.19),(1.19,'aqua',.53,.1)]:
        m.box(c,0,1.6+.161*z,z,w,w,l,-.16,0)
    place('scope',4118.41,96,-244.11,90)
    m=make('windmill',420)
    m.box('teal',0,1.72,0,.31,3.46,.31)
    m.box('gold',0,2.53,0,.45,.18,.45)
    m.part('sails',lambda t:rot(tau*t,2,(0,3.38,.22)))
    for i in range(6):
        a=i*pi/3
        m.box('wood',.84*cos(a),3.38+.84*sin(a),.28,1.7,.11,.08,a)
        m.box('ensign' if i%2 else 'stitch',1.22*cos(a),3.38+1.22*sin(a),.36,.74,.54,.11,a+.19)
        m.box('gold',1.48*cos(a),3.38+1.48*sin(a),.426,.12,.521,.048,a+.19)
    m.box('brass',0,3.38,.39,.61,.61,.44,pi/4)
    m.box('glow',0,3.38,.64,.27,.27,.1,pi/4)
    place('windmill',4094.5,101.95,-244.5,90)
if __name__=='__main__':
    build();buildBarracks();buildHydro();relay();banner();lookout();way();buildMasonry();buildFixtures();court();stockade();marks();works();rescue();raised();mountings();save()
