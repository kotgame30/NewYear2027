"""Snow reliefs, bridge abutments and the inlaid keep court. Plates 05 and 06."""
from masonry import *

def yard():
    m=make('seal')
    # The dark polished floor remains the substrate. All inlay stays within
    # 1/16 block of the original walkable plane. No new damage/contact sites.
    for i in range(-4,5):
        for j in range(-4,5):
            corner=abs(i)==4 and abs(j)==4
            shade='steel' if corner else 'rime' if max(abs(i),abs(j))==4 else 'stitch' if (i+j)%3==0 else 'snow'
            m.box(shade,i*.54,.008,j*.54,.531,.014,.531)
            if corner:m.box('ink',i*.54,.016,j*.54,.252,.007,.252,pi/4,1)
    for i in range(8):
        a=i*pi/4
        def stroke(x,z,l,w,c='iron',angle=0,dy=0):
            m.box(c,x,.02+dy,z,l,.008,w,angle,1,spin=rot(a,1))
        r=2.214 if i%2==0 else 2.444
        stroke(.52*r,0,r*.86,.175)
        stroke(.946*r,0,.259,.259,'ink',pi/4,.001)
        for side in (-1,1):
            stroke(.598*r,side*.18,.635,.151,'iron',-side*pi/4,.002)
            if i%2==0:stroke(.777*r,side*.131,.396,.13,'basalt',-side*pi/4,.002)
        stroke(.576,.0,.144,.41,'steel',0,.003)
    m.box('iron',0,.021,0,.653,.012,.653,pi/4,1)
    m.box('stitch',0,.03,0,.354,.009,.354,pi/4,1)
    m.box('ink',0,.036,0,.175,.006,.175,pi/4,1)
    place('seal',4105.5,72.023,-83.5)
    # Original wall lamps and two low stages stay untouched. Narrow snowy
    # ledges at the projecting upper courses carry the two flanking colours.
    m=make('high_beam')
    m.box('wood',0,0,-.343,4.76,.398,1.53)
    m.box('oxide',0,.228,-.157,4.89,.133,1.166)
    m.box('snow',0,.344,-.147,4.963,.128,1.204)
    for s in (-1,1):
        m.box('iron',s*1.981,0,-.26,.295,.441,1.518)
        m.box('brass',s*1.981,0,.516,.118,.123,.064,pi/4)
        m.line('bark',(s*1.981,-.07,.252),(s*1.981,-1.262,-.64),.25)
    icicles(m,-1.49,.18,.312,1.45,12,.95)
    icicles(m,1.58,.18,.312,1.42,52,1.211)
    for z in (-97,-71):
        for x,y,yaw in [(4081.21,78.51,-90),(4127.79,79.48,90)]:
            place('high_beam',x,y,z+.5,yaw)
            place('swallow',x,y-.931,z+.5,yaw,1.187)

def bridge():
    # Snow on the rail tops, no extra mesh at foot height. The old model
    # contains four 6 metre arch bays with abutments every six blocks.
    m=make('rime_arch')
    m.box('basalt',0,-.23,-.163,1.186,.966,.489,pi/4)
    m.box('facet',0,-.23,.09,.957,.939,.1,pi/4)
    m.box('iron',0,-.23,.162,.797,.797,.057,pi/4)
    snowflake(m,0,-.23,.209,.426,'rime',.044)
    for i in (-2,-1,0,1,2):
        m.box('snow',i*.853,1.097+(i%2)*.018,-.734,.852,.073,.193)
        if i%2:m.box('rime',i*.853+.114,1.047,-.629,.36,.09,.069)
    for s in (-1,1):
        m.box('oxide',s*1.352,-.071,-.381,1.148,.127,.361)
        m.box('rime',s*1.378,.031,-.379,1.169,.087,.399)
        m.line('steel',(s*.68,-.182,-.159),(s*1.88,-.332,-.221),.11)
        icicles(m,s*1.35,-.091,-.204,1.275,34+s,1.007)
    for x in (4040,4046,4052,4058):
        for z,yaw in [(-182.779,0),(-188.221,180)]:
            place('rime_arch',x,75.012,z,yaw)
    m=make('stone_flag')
    m.box('basalt',0,.842,0,.512,1.694,.514)
    m.box('wood',0,2.526,0,.251,5.076,.259)
    m.box('oxide',0,4.871,0,.442,.291,.447)
    m.box('snow',0,5.143,0,.486,.252,.496)
    for y in (.22,.53,1.224,1.621):
        m.box('iron' if y<1.6 else 'oxide',0,y,0,.592,.188,.604)
    m.box('wood',.739,4.07,0,2.294,.158,.2)
    m.box('brass',1.814,4.07,0,.184,.284,.215)
    m.line('oak',(0,3.271,0),(.774,4.061,0),.145)
    for x,z,yaw,s in [(4037.11,-183.68,0,1),(4060.89,-187.32,180,-1)]:
        place('stone_flag',x,74.883,z,yaw)
        place('swallow',x+s*1.105,78.423,z,yaw,.73)
def court():
    yard();bridge()
