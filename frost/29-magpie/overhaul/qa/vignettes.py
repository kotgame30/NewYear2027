"""Close-range props derived from the route plans and snowy cutaway.
No placement, inventories, hit proxies or tick events. Positive Z faces the viewer.
"""
from sets import *

def panel(key,side,x,y,depth=.595,**kw):
    u,v,d,w,r=rooms[key]
    p={'N':(u+x,v+y,d+r-depth),'S':(u-x,v+y,d-r+depth),
       'E':(u+w-depth,v+y,d-x),'W':(u-w+depth,v+y,d+x)}[side]
    return Part(anchor(key),p,yaw={'N':0,'S':180,'E':-90,'W':90}[side],**kw)

def surround(q,w,h,m=WOOD,inner=WINE):
    b=q.box
    b(0,0,0,w,h,.128,inner)
    for s in (-1,1):
        b(0,s*h*.5,.087,w+.244,.186,.244,m)
        b(0,s*(h*.5-.148),.138,w,.084,.113,BRONZE)
        b(s*w/2,0,.087,.185,h,.244,m)
        b(s*(w/2-.155),0,.136,.092,h,.112,BRASS)
        for t in (-1,1):q.stud(s*(w/2-.01),t*(h/2-.01),.221,FIRE,.102)

def prologue():
    # The booth's tall pediment and two narrow cladding strips. Existing
    # centre bird, red runner and warm hanging lamps remain unobstructed.
    a=(-4,68,2)
    q=Part(a,(0,73.41,-5.098))
    for s in (-1,1):
        for j in range(10):
            x=s*(.216+j*.429)
            y=1.77-.182*j
            q.box(x,y,.147,.441,.277,.341,WOOD)
            q.box(x,y-.133,.236,.439,.061,.282,BRASS)
            q.box(x,y+.168,.149,.436,.115,.319,ICE if j%3!=1 else IVORY)
        q.box(s*3.294,-2.16,-.018,.492,4.412,.643,WOOD)
        q.box(s*3.404,-2.274,.337,.137,4.274,.095,CHERRY)
        for h in (-.43,-.739,-3.734):
            q.box(s*3.284,h,.007,.612,.133,.809,BRONZE)
            q.stud(s*3.286,h,.431,GOLD,.094)
        for j in range(6):
            q.box(s*(3.23-.197*j),-.957+.202*j,.04,.45,.362,.431,CHERRY)
        q.box(s*1.954,-.023,.135,2.911,.21,.312,UMBER)
    # Recessed enamel face outside the masonry plane. Twelve stationary hour
    # indices and two hands sharing the central pivot, in a real 12:1 ratio.
    q.ring(0,.62,.448,.878,.16,.326,WOOD,10)
    q.ring(0,.62,.593,.762,.113,.175,BRASS,9)
    for j in range(-8,9):
        r=math.sqrt(.718**2-(.082*j)**2)
        q.box(0,.62+j*.082,.536,2*r,.082,.107,NAVY if j%4 else TEAL)
    for i in range(12):
        t=i*pi/6
        s=.102 if i%3==0 else .058
        q.box(.578*cos(t),.62+.578*sin(t),.632,s,s,.066,FIRE if i%3==0 else IVORY)
    for j in range(2):
        q=Part(a,(0,74.03,-5.79-.068*j),mode=3,amount=-360,period=621*(12 if j==0 else 1),phase=.072-.169*j)
        q.box(0,.127+.057*j,0,.071-.032*j,.442+.161*j,.038,GOLD if j==0 else IVORY)
        q.box(0,.323+.149*j,0,.106-.027*j,.082,.044,BRASS if j==0 else FIRE)
    q.stud(0,0,.063,STAR,.089)
    # First landing. The woodcarver's theatre inside the theatre, showing the
    # magpie and the two puppets before the player takes the first fork.
    k='in'
    q=panel(k,'N',0,2.36)
    surround(q,7.812,4.207,CHERRY,NAVY)
    for s in (-1,1):
        q.box(s*3.181,0,.152,1.173,3.892,.132,RED)
        for i in range(5):
            q.box(s*(2.699+i*.232),0,.242,.134,3.87,.178,SCARLET if i%2 else WINE)
        q.box(3.121*s,-.441,.351,1.216,.143,.122,GOLD)
        q.box(3.121*s,-.441,.421,.311,.329,.122,FIRE)
        fringe(q,s*1.82,1.972,.27,3.76,.628,WINE,SCARLET,12)
        # Each puppet hangs from a different rocking bar. Gold thread ends
        # on a swivel rather than passing through the wood.
        q1=panel(k,'N',1.64*s,3.617,1.012,mode=1,period=142+s*17,phase=.239*s,amount=4.2*s)
        b=q1.box
        b(0,-.015,0,1.351,.121,.11,BRASS)
        for t in (-1,1):
            b(t*.531,-.637,.03,.033,1.168,.034,BONE)
            b(t*.478,-1.314,.024,.185,.614,.203,CHERRY)
            b(t*.478,-1.636,.067,.215,.156,.23,BRASS)
            b(t*.182,-2.096,.055,.234,.644,.241,UMBER)
            b(t*.18,-2.434,.1,.248,.177,.341,GOLD)
        b(0,-1.421,0,.712,.834,.221,TEAL if s==-1 else WINE)
        b(0,-1.715,.028,.75,.098,.228,GOLD)
        b(0,-.691,.021,.632,.614,.219,IVORY)
        for t in (-1,1):b(.147*t,-.66,.146,.114,.092,.057,DARK)
        b(0,-.422,0,.756,.207,.324,RED if s==-1 else GOLD)
        if s<0:
            b(-.29,-.193,0,.166,.349,.124,TEAL)
            b(.29,-.193,0,.166,.349,.124,RED)
        else:
            b(0,-.214,0,.504,.183,.26,BRONZE)
        for j in range(3):q1.stud(0,-1.181-j*.191,.149,FIRE,.063)
    bird(panel(k,'N',0,2.705,1.076,mode=1,period=173,amount=6))
    q.box(0,-1.672,.142,4.974,.206,.161,WOOD)
    for j in range(-9,10):q.stud(.256*j,-1.639,.254,FIRE,.089)

def benchwork():
    # Five shallow tool boards. Racks sit against the masonry to avoid a new
    # obstacle in the workbench, Jump, or rag pack sidestep lanes.
    for index,(key,side,cx,width) in enumerate((('bench','S',3,2.74),('bench','S',-3,2.74),('rags','N',-3.435,4.225),
                                               ('master','N',0,3.675),('supply','S',0,6.45))):
        q=panel(key,side,cx,2.111)
        surround(q,width,3.462,WOOD,EBO)
        b=q.box
        n=5 if width>3.7 else 3
        for t in range(n):
            x=(t-(n-1)/2)*(width-.754)/n
            shape=(index+t)%4
            b(x,1.2,.145,.165,.117,.127,BRONZE)
            if shape==0:
                q.ring(x,.969,.221,.196,.059,.069,GOLD,4)
                for s in (-1,1):
                    for j in range(8):b(x+s*(j*.028+.012),.774-.139*j,.18,.074,.157,.091,STEEL if j<5 else BONE)
            elif shape==1:
                b(x,.541,.147,.113,1.268,.079,OAK)
                b(x,.967,.144,.481,.296,.139,STEEL)
                b(x-.192,.943,.217,.092,.296,.076,ICE)
            elif shape==2:
                b(x,.701,.154,.102,1.089,.182,STEEL)
                b(x,.031,.16,.162,.473,.218,CHERRY)
                b(x,.235,.21,.192,.086,.227,GOLD)
            else:
                q.ring(x,.963,.152,.207,.083,.061,BRASS,4)
                b(x,.344,.184,.078,.876,.082,GOLD)
                b(x+.085,.012,.188,.207,.18,.124,GOLD)
        b(0,-.457,.162,width-.235,.136,.326,CHERRY)
        b(0,-1.431,.172,width-.144,.152,.331,UMBER)
        for j in range(int(width/.626)):
            n=int(width/.626)
            x=(j-(n-1)*.5)*.546
            m=(RED,TEAL,BONE,OAK,PLUM,JADE,SCARLET)[(j+index)%7]
            b(x,-.992,.216,.375,.569,.229,m)
            for s in (-1,1):b(x,-.992+.301*s,.222,.473,.074,.256,BRONZE)
            b(x,-.903,.331,.312,.067,.036,LEMON)
    # Exposed, breathing mainsprings behind the coils and bench clamps.
    for k,i in (('springs',-2),('check',2),('master',0)):
        x,y,d,w,h=rooms[k]
        base=5.51 if k=='check' else 4.875
        for sx in (-1,1):
            q=part(k,i+sx*.826,base,h-1.153,mode=8,amount=.168,period=104,phase=sx*.245)
            q.box(0,-.23,-.032,.124,1.176,.126,STEEL)
            for j in range(32):
                a=j*pi*.25
                q.box(cos(a)*.263,-j*.047,sin(a)*.263,.132,.095,.135,BRASS if j%8<4 else BRONZE)
            q.box(0,-1.546,0,.683,.161,.622,UMBER)
            q.box(0,-1.703,0,.316,.257,.324,GOLD)
    # Jointed treadle and needle over the sewing bench. The moving piston
    # stops short of the painted fabric at the end of its downstroke.
    a=(31,47,75)
    q=Part(a,(31,49.57,75.769))
    surround(q,3.667,1.927,WOOD,EBO)
    q.box(.815,-.08,.214,.441,1.354,.245,TEAL)
    q.box(.302,.411,.226,1.513,.383,.252,JADE)
    q.box(-.475,.281,.211,.427,.534,.217,TEAL)
    q.box(-.31,-.641,.218,2.386,.087,.233,BRASS)
    q.box(-.725,-.571,.257,.953,.064,.233,RED)
    for j in range(6):q.box(-1.111+j*.13,-.568,.381,.064,.036,.027,BONE)
    gear(Part(a,(31.782,49.748,75.431),mode=3,amount=360,period=41),.453,BRASS,FIRE)
    q=Part(a,(30.53,49.628,75.562),mode=7,amount=.126,period=41)
    q.box(0,-.207,0,.066,.473,.093,ICE)
    q.box(0,-.05,0,.216,.113,.148,BRASS)

def theatre_of_shadows():
    a=(81,36,54)
    # Live diorama on the small key screen, visible from the east balcony.
    # Top and bottom lights leave separate silhouettes even across a restart.
    q=Part(a,(81,37.231,53.843),condition=8)
    q.box(0,0,0,2.638,1.312,.048,FIRE)
    q.box(0,.01,.031,2.546,1.202,.037,LEMON)
    for s in (-1,1):
        for j in range(6):
            h=.3+.052*abs(2-j)
            q.box(s*(.611+j*.117),.586-h/2,.081,.121,h,.051,WINE if j%2 else RED)
        q.box(s*1.164,-.04,.074,.164,1.097,.092,WINE)
        q.box(s*1.164,.038,.122,.167,.057,.044,BRONZE)
        q0=Part(a,(81+s*.718,37.599,53.692),condition=5 if s==-1 else 6,
                mode=1,period=116 if s==-1 else 149,amount=s*7)
        b=q0.box
        # The tailor and the sentry have different silhouettes.
        b(0,0,0,.443,.022,.032,INK)
        b(0,-.139,0,.173,.166,.024,BLACK)
        b(0,-.322,0,.194,.217,.024,BLACK)
        b(0,-.106,.02,.254,.067,.028,DARK)
        for t in (-1,1):
            b(.125*t,-.255,0,.083,.086,.029,INK)
            b(.187*t,-.151,0,.027,.293,.024,INK)
            b(.056*t,-.504,0,.064,.186,.033,BLACK)
        if s==1:
            b(0,-.036,0,.117,.086,.026,DARK)
            b(.192,-.281,.028,.163,.224,.05,INK)
        else:
            for j in range(3):b(.062*j-.067,-.062,0,.052,.082,.022,BLACK)
            for i in range(3):b(-.215-.043*i,-.309-.036*i,0,.052,.073,.02,INK)
    q.box(0,-.508,.073,2.469,.142,.054,NAVY)
    q=Part(a,(81,37.289,53.664),condition=7,mode=13,amount=.162,period=136)
    q.tile(['...#.....#....','...###...###..','....##..####..','..#######..###','....######....',
            '...#####......','..##.##.......','.#...#........'],{'#':INK},.053,0,.053)
    q.box(.185,.089,.03,.046,.039,.028,STAR)
    # A matched pair of lamps on the key screen body can be seen at range.
    for i,c in enumerate((5,6)):
        q=Part(a,(79.78,37.143+(1-i)*.484,53.434))
        q.box(0,0,0,.183,.212,.172,BRONZE)
        q.box(0,0,.093,.124,.144,.082,INK)
        q=Part(a,(79.78,37.143+(1-i)*.484,53.284),condition=c)
        q.box(0,0,0,.108,.122,.078,STAR)
    # Graded lens samples. There is deliberately no chest silhouette.
    for key,side,x in (('secret','E',0),('duo','S',3.65),('duo','S',-3.65)):
        q=panel(key,side,x,2.36)
        surround(q,2.39,3.713,UMBER,NAVY)
        for i in range(3):
            y=(i-1)*1.046
            q.ring(0,y,.211,.422,.112,.214,BRONZE,6)
            q.box(0,y,.154,.53,.58,.117,(SLATE,TEAL,JADE)[i])
            q.box(-.111,y+.109,.229,.158,.066,.059,ICE)
            q.box(-.161,y+.031,.229,.064,.089,.059,FOAM)
            for s in (-1,1):
                q.box(s*.639,y,.211,.445,.108,.145,BRASS)
                q.stud(s*.768,y,.286,STAR if i==1 else BRONZE,.086)

def wardrobe_wing():
    # Key cabinets on either side of the final lock room. All hooks are
    # sculpted wood. No item frames, accessible items or duplicated caches.
    for key,side,u,w in (('old','S',0,4.693),('hidden','N',0,3.289),('keys','S',2.56,1.623)):
        q=panel(key,side,u,2.17)
        surround(q,w,3.328,UMBER,WINE)
        n=int(w/.7)
        for j in range(n):
            x=(j-(n-1)*.5)*.64
            for i in range(2):
                y=1.155-i*1.317
                mat=(BRASS,STEEL,GOLD,IVORY)[(j+2*i)%4]
                q.box(x,y,.19,.114,.117,.262,GOLD)
                if (3*j+i+len(key))%6==4:continue
                q.ring(x,y-.141,.233,.148,.066,.078,mat,4)
                length=.381+.077*((j+i)%3)
                q.box(x,y-.247-length/2,.237,.078,length,.082,mat)
                for k in range(1+(j+i)%3):
                    q.box(x+.093,y-.219-length+.112*k,.24,.191,.069,.083,mat)
    for x in (29,37):
        a=(x,16,79)
        for s in (-1,1):
            for i in range(5):
                q=Part(a,(x+s*.736,16.932+.346*i,78.669))
                q.box(0,0,0,.181,.18,.181,BRONZE)
                q=Part(a,(x+s*.736,16.932+.346*i,78.531),mode=14,phase=.124*i,condition=9)
                q.box(0,0,0,.173,.169,.149,FIRE)
        # Angled footlights and a small makeup brush pot at one side.
        q=Part(a,(x-.69,16.947,78.414))
        q.box(0,.176,0,.235,.312,.234,TEAL)
        q.box(0,.314,0,.252,.051,.244,BRASS)
        for k in (-1,0,1):
            q=Part(a,(x-.69+.041*k,17.249,78.414),roll=-19*k)
            q.box(0,.116,0,.036,.332,.039,CHERRY)
            q.box(0,.269,0,.053,.077,.055,BRASS)
            q.box(0,.343,0,.073,.103,.071,BONE)
    # Carved comedy and tragedy plaques opposite the mask rack.
    for key,side,dx,wide in (('solo','N',3.55,3.2),('masks','N',-3,2.62),('wing','S',3.12,2.524),
                            ('coats','S',-3.12,2.638),('pass','N',2.942,2.442)):
        q=panel(key,side,dx,2.69)
        surround(q,wide,3.63,CHERRY,WINE)
        for s in (-1,1):
            q.box(s*(wide*.5-.377),0,.147,.117,2.991,.102,RED)
            diamond(q,s*(wide*.5-.369),-.969,.187,.246,FIRE)
        q=panel(key,side,dx,3.13,.834,size=1.135)
        face(q,int(dx>0))
        q=panel(key,side,dx,2.681,.866)
        fringe(q,0,-.33,0,wide-.563,.69,PLUM,PINK,9)

def signals():
    a=(68,3,56)
    # Facing approaches to the carriage. State is read from existing warning
    # circuitry, never inferred from the client clock or a server tick guess.
    for s in (-1,1):
        x=69+s*3.761
        for sign in (-1,1):
            d=57+sign*1.348
            kw={'yaw':s*90}
            q=Part(a,(x,5.984,d),**kw)
            chain(q,0,2.356,0,1.831)
            surround(q,.914,1.069,UMBER,NAVY)
            for cue in range(1,4):
                q=Part(a,(x,5.952,d),condition=20+cue,**kw)
                if cue==1:
                    q.tile(['.##.','####','####','####','.##.','....','.##.','.##.'],{'#':FIRE},.091,.192,.053)
                elif cue==2:
                    q.tile(['#.....#','.#...#.','..#.#..','...#...','..#.#..','.#...#.','#.....#'],{'#':FIRE},.088,.192,.053)
                else:
                    q.tile(['...#...','..#.#..','.#.#.#.','#.#.#.#','.#...#.'],{'#':STAR},.089,.192,.053)
    a=(72,6,56)
    for s in (-1,1):
        q=Part(a,(72+s*.967,9.321,56.934),mode=15,amount=.537)
        q.box(0,.158,0,.098,2.913,.1,BRONZE)
        q.box(0,1.597,0,.228,.243,.253,GOLD)
        q.box(0,-1.082,0,.273,.427,.291,STEEL)
        q.box(0,-1.221,0,.287,.104,.299,BRASS)
    # Cable windings stacked on the service wall in the long optional loop.
    for side,x in (('S',2.553),('S',-2.553)):
        q=panel('rope',side,x,2.223)
        surround(q,2.747,3.47,WOOD,EBO)
        for i in range(3):
            q.ring(0,.133,.154+i*.056,1.065-.179*i,.148,.157,OAK if i%2==0 else BONE,11)
        for s in (-1,1):
            q.box(s*.869,.306,.348,.156,.374,.221,BRONZE)
            q.stud(.867*s,.315,.467,FIRE,.087)
        q.box(.651,-.842,.227,.098,1.019,.113,BONE)
        q.box(.651,-1.30,.239,.181,.216,.128,BRASS)

def backstage():
    # Stacked folding screens in the scenery store. Each has a different
    # distance layer from the forest painting behind the final drapes.
    for j in range(3):
        q=panel('store','S',2.024*(j-1),2.02,.743+.215*j)
        surround(q,1.946,3.782,UMBER,(STEEL,SLATE,TEAL)[j])
        for k in range(-2,3):
            h=1.119+.331*abs(k)+.292*math.cos(j+k*3)
            x=k*.307
            q.box(x,-1.61+h*.48,.139,.081,h,.084,NAVY)
            for t in range(5):
                q.box(x,-1.574+h*(.337+.143*t),.148,.431-.076*t,.154*h,.07,NAVY)
            q.box(x,-1.574+h,.163,.057,.098,.089,ICE)
        if j==1:
            q.box(0,.733,.131,.618,.363,.087,STAR)
            q.box(0,.733,.118,.377,.643,.087,STAR)
    # Pipe organ and bellows in the orchestra pit. The two rows of keys are
    # behind the combat line, mounted flush on the wall under the pipes.
    for side,dx,w in (('S',-3.741,3.774),('S',3.741,3.774)):
        q=panel('guard',side,dx,2.387)
        surround(q,w,4.457,UMBER,WINE)
        for u in range(-5,6):
            h=1.286+.224*abs(u)
            x=.282*u
            q.box(x,1.894-h/2,.191,.243,h,.241,BRONZE)
            q.box(x-.048,1.91-h/2,.315,.051,h,.043,BRASS)
            q.box(x,1.91-h,.186,.257,.117,.267,GOLD)
            q.box(x,2.027-h,.333,.132,.093,.051,INK)
        for j in range(-9,10):
            q.box(.162*j,-.998,.247,.155,.527,.217,IVORY)
            if (j+18)%7 not in (2,6):q.box(.162*j+.079,-.922,.373,.094,.291,.097,BLACK)
        for j in (-1,0,1):
            q=panel('guard',side,dx+.945*j,.725,.841,mode=8,amount=.153,period=177,phase=j*.192)
            for t in range(4):q.box(0,-.082*t,0,.861,.101,.121,BRONZE if t%2 else SHADOW)
    # Broken gilt tracery and hanging ribbons on the ruined side of the auditorium.
    for s in (-1,1):
        q=part('ruin',1.72*s,4.212,1.871,roll=17*s)
        marquee(q,0,-.05,0,2.781)
        fringe(q,0,-.116,0,2.687,.876,WINE,RED,13)
        for j in (-1,1):
            q1=part('ruin',1.72*s+j,4.281+.331*s*j,1.957,mode=1,amount=4.2,period=177+s*28,phase=.23*j)
            h=.826+.54*(1+s*j)
            chain(q1,0,0,.02,h)
            diamond(q1,0,-h,.016,.224,FIRE)
def make():
    prologue();benchwork();theatre_of_shadows();wardrobe_wing();signals();backstage()
