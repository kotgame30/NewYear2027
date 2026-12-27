"""Frosted clerestory, rim instruments and proscenium. Mounted on the real velvet carrier."""
from sets import *

def gallery():
    a=(103,-31,74)
    for dx in (-4,0,4):
        # Three ice-blue lancets under the original oak voussoirs. Net upward light,
        # with milled bars on the audience side, one block in front of the lamps.
        q=Part(a,(103+dx,-17.05,69.443))
        height=5 if dx else 6
        b=q.box
        b(0,0,.048,3.407,.194,.239,UMBER)
        b(0,.172,.074,3.198,.138,.176,BRONZE)
        for s in (-1,1):
            b(1.472*s,(height-1)*.5,.04,.16,height-.8,.183,NAVY)
            b(1.599*s,(height-1)*.5,.056,.096,height-.82,.213,BRONZE)
            b(.534*s,(height-1)*.5,.148,.104,height-.92,.081,NAVY)
            b(.534*s,(height-1)*.5,.216,.038,height-.948,.041,BRASS)
            for h in (.475,height-1.42):
                b(1.472*s,h,.105,.28,.219,.268,UMBER)
                q.stud(1.462*s,h,.254,FIRE,.102)
            for i in range(7):
                x=(1.433-i*.204)*s
                y=height-1.63+1.57*math.sqrt(max(0,1-(x/1.53)**2))
                b(x,y,.067,.256,.416,.233,NAVY)
                b(x,y+.059,.193,.24,.093,.091,GOLD)
                if i%2==1:b(x,y-.236,.106,.189,.244,.145,TEAL)
        for h in (1.45,3.184):
            b(0,h,.195,2.88,.125,.12,NAVY)
            for s in (-1,1):q.stud(s*.54,h,.265,ICE,.063)
        b(0,height-.04,.131,.207,.43,.236,UMBER)
        diamond(q,0,height-.14,.293,.386)
        diamond(q,0,2.357,.23,.452)
    # Sockets coincide with SnowRenderer.wings. A short lever opens each
    # pair of shutters as the corresponding beam comes up.
    for i in range(4):
        rear=i>=2
        s=1 if i%2==0 else -1
        x=103+s*(11.49 if rear else 10.54)
        d=74-(3.29 if rear else 18.71)
        q=Part(a,(x,-19.986,d))
        chain(q,0,3.16,0,2.502)
        q.box(0,.768,0,.84,.178,.556,BRONZE)
        q.box(0,.426,0,.65,.638,.655,NAVY)
        q.box(0,.117,0,.911,.223,.904,GOLD)
        q.box(0,.005,0,.822,.141,.825,UMBER)
        q.box(0,-.076,0,.639,.106,.64,STAR if rear else FIRE)
        for t in (-1,1):
            q.box(.382*t,.427,0,.105,.62,.224,BRASS)
            q.stud(.381*t,.44,.155,FIRE,.103)
            q1=Part(a,(x+.383*t,-20.061,d),mode=12,amount=t*69,phase=.125*i)
            q1.box(0,-.357,0,.091,.662,.775,INK)
            q1.box(0,-.707,0,.115,.084,.813,BRONZE)
    # Hide the seam between the overhead framing and the moving truss.
    for s in (-1,1):
        q=Part(a,(103+s*8.01,-16.975,68.966))
        b=q.box
        chain(q,0,2.115,.12,2.24)
        b(0,-.146,.146,.724,.218,.749,UMBER)
        b(0,-.217,.138,.744,.077,.762,BRASS)
        b(0,-.801,.137,.513,1.052,.531,FIRE)
        b(0,-1.354,.142,.675,.172,.683,BRONZE)
        for u in (-1,1):
            for v in (-1,1):b(u*.244,-.824,.14+v*.241,.065,1.124,.068,SHADOW)
        diamond(q,0,-1.774,.151,.386)
