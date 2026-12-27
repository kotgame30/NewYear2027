"""Close-range regalia from the ice alcoves and the mask store in the handoff."""
from sets import *

def ice_troupe():
    a=(114,37,68)
    for i,d in enumerate((68,71,74)):
        q=Part(a,(118.07,37.46,d),yaw=-90)
        b=q.box
        # A strip of carved ice behind the mannequin, angled into the arch.
        for h in range(7):
            x=1.203-.127*h
            for s in (-1,1):
                b(x*s,2.911+h*.132,-.016,.138,.169,.058,SEA if h%2 else FOAM)
                b(x*s,2.911+h*.132,.031,.102,.049,.048,STAR if h in (1,4,6) else JADE)
        for s in (-1,1):
            b(1.194*s,1.42,-.036,.051,2.85,.074,SEA)
            b(s*.562,1.981,.185,.266,.165,.413,ICE)
            b(s*.565,1.969,.391,.281,.062,.047,STAR)
            for k in range(4):
                b(s*(.381+.081*k),1.848-.038*k,.381,.064,.136+.077*k,.067,FOAM if k%2 else SEA)
            b(.279*s,1.577,.287,.062,.553,.036,ICE)
            b(.251*s,2.197,.321,.106,.253,.086,SEA)
            b(.162*s,2.424,.347,.274,.063,.072,ICE)
            b(.132*s,2.143,.381,.206,.051,.035,FOAM)
            b(s*.115,2.266,.405,.071,.022,.018,STAR)
            b(s*.562,(1.213 if i!=2 else 1.466),.181,.242,.077,.291,JADE)
            if i==1:
                for k in range(5):
                    w=1.38-.136*k
                    b(s*(w*.5-.084),.122+k*.208,.36-k*.021,.134,.211,.051,FOAM)
                    b(s*.235,.119+k*.208,.373-k*.021,.039,.127,.05,ICE)
            else:
                b(.198*s,.802,.227,.259,.078,.099,FOAM)
                b(.198*s,.295,.168,.261,.071,.147,SEA)
        # Starched collar and faceted clasp at the end of the gold braid.
        for k in range(-4,5):
            b(.071*k,1.933+.038*abs(k),.372-.009*abs(k),.066,.165,.118,FOAM if k%2 else ICE)
        for k in range(-2,3):
            b(.099*k,1.602+.088*abs(k),.325,.091,.119,.043,GOLD)
        diamond(q,0,1.498,.391,.162)
        b(0,2.333,.423,.058,.191,.058,FOAM)
        b(0,2.066,.347,.23,.067,.041,STEEL)
        b(0,1.244,.332,.181,.126,.055,STAR)
        if i==0:
            # Feathered usher and the long hooked staff.
            b(.781,1.31,.284,.063,2.527,.07,BRASS)
            b(.677,1.083,.284,.27,.12,.12,ICE)
            q.ring(.781,2.77,.284,.211,.078,.104,FOAM,5)
            diamond(q,.781,2.747,.392,.11)
            for k in range(6):
                b(-.206-k*.061,2.68+k*.084,.182,.113,.211,.07,ICE if k%2 else SEA)
        elif i==1:
            # Snow queen. The skirts flare wider at the foot of the plinth.
            b(0,2.558,.071,.681,.105,.579,SEA)
            for j in range(-2,3):
                h=.447-.082*abs(j)
                b(.139*j,2.58+h*.5,.306,.104,h,.123,ICE if j%2 else FOAM)
                b(.139*j,2.58+h,.306,.067,.079,.102,STAR)
            b(0,.086,.36,1.353,.072,.062,STAR)
            b(0,.178,.36,1.386,.088,.062,FOAM)
        else:
            # Ticket roll under the heavy visor of the third sentinel.
            b(0,2.518,.37,.721,.064,.12,ICE)
            b(0,2.661,.351,.581,.055,.116,FOAM)
            diamond(q,0,2.688,.404,.119)
            for s in (-1,1):
                b(.606*s,1.184,.568,.116,.44,.096,ICE)
            for k in range(-4,5):
                b(k*.104,1.177,.597,.069,.113+.054*(k%2),.038,ICE if k%3 else STAR)

def masque():
    # The long burgundy wall is beside the entrance to the mirror room.
    a=(37,16,79)
    q=Part(a,(37.405,18.414,74.247),yaw=-90)
    b=q.box
    b(0,0,0,6.12,3.717,.091,EBO)
    for j in range(-7,8):
        b(.389*j,0,.087,.364,3.416,.084,WINE if j%3 else PLUM)
    for s in (-1,1):
        b(2.988*s,0,.115,.269,3.842,.248,WOOD)
        b(2.89*s,0,.244,.082,3.604,.107,BRASS)
        b(0,s*1.86,.091,6.297,.213,.288,UMBER)
        b(0,s*1.729,.227,6.118,.052,.098,GOLD)
        for h in (-1.864,0,1.864):q.stud(2.994*s,h,.249,FIRE,.135)
    for h in (-1.533,.017,1.564):
        b(0,h,.226,5.673,.094,.341,WOOD)
        b(0,h,.399,5.706,.043,.044,BRONZE)
    for sign in (-1,1):
        fringe(q,sign*1.537,2.066,.14,3.026,.472,WINE,SCARLET,14)
    # Each small plaque is ornamental. Distinct from the three switch faces.
    for j in range(8):
        u=(j%4-1.5)*1.363
        v=.834 if j<4 else -.716
        skin=(BONE,IVORY,BRASS,STEEL,FOAM,BRASS,BONE,IVORY)[j]
        accent=(RED,NAVY,TEAL,WINE,INK,SCARLET,PLUM,TEAL)[j]
        b(u,v,.155,.987,1.318,.134,accent)
        b(u,v,.243,.841,1.142,.092,EBO)
        b(u,v+.077,.302,.77,.591,.128,skin)
        for s in (-1,1):
            b(u+.39*s,v+.145,.331,.122,.346,.13,skin)
            b(u+.157*s,v+.122,.383,.193,.109,.062,DARK)
            b(u+.118*s,v+.097,.41,.126,.113,.047,DARK)
            for m in range(3):
                b(u+s*(.108+m*.09),v+.283+m*.052,.406,.095,.075,.039,GOLD if j%2 else accent)
            if j in (0,3,5,6):
                b(u+.344*s,v+.47,.34,.147,.196,.14,skin)
                b(u+.452*s,v+.541,.34,.134,.153,.134,GOLD)
        b(u,v+.007,.423,.077,.281,.122,skin)
        b(u,v-.221,.337,.598,.286,.166,skin)
        b(u,v-.368,.301,.411,.159,.124,skin)
        if j in (1,5):
            b(u,v-.128,.509,.16,.173,.257,BRASS)
            b(u,v-.224,.602,.115,.112,.119,BRONZE)
        else:
            smile=j in (0,2,7)
            b(u,v-.26,.437,.223,.057,.044,accent)
            for s in (-1,1):b(u+s*.141,v+(-.214 if smile else -.303),.439,.064,.095,.043,accent)
        if j in (1,4,7):
            for m in range(4):
                b(u+(m-1.5)*.167,v+.456,.362,.151,.117+.115*(m%2),.131,BRASS)
            b(u,v+.33,.392,.154,.131,.079,FIRE)
        elif j in (2,6):diamond(q,u,v+.452,.379,.206,FIRE)
    # Matching header over the existing dressing mirrors.
    for sign in (-1,1):
        q=Part(a,(33+sign*2.087,19.684,78.694))
        q.box(0,0,0,3.917,.134,.165,WOOD)
        q.box(0,-.093,.011,4.028,.051,.197,GOLD)
        for j in range(8):
            x=(j-3.5)*.472
            h=.163+.44*sin((j+.5)*pi/8)
            q.box(x,-h*.5,.123,.472,h,.083,WINE if j%2 else RED)
            q.box(x,-h-.022,.152,.461,.062,.103,BRASS)
        diamond(q,0,-.564,.184,.307,FIRE)
def make():
    ice_troupe()
    masque()
