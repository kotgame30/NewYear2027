"""Cable cage, glass-walk and greenhouse headers. Local dimensions follow W11 block faces."""
from facets import *
from architecture import bracket

def cage(k):
    # Seven-block cage at both landings. The open gate and contact volumes belong to W11.
    m=k.new('guides')
    for s in (-1,1):
        inside=-Z*s
        plane=Z*s*3.475
        for y,w,mat in ((.133,.182,'jade'),(.267,.053,'brass'),(1.026,.061,'iron'),
                        (2.095,.182,'jade'),(2.208,.037,'brass'),(2.911,.178,'jade'),(4.767,.34,'jade')):
            m.box(mat,plane+Y*y,(6.996,w,.145))
        for x in (-3.283,-1.167,1.167,3.283):
            b=plane+X*x
            m.box('iron',b+Y*2.445,(.214,4.89,.192))
            m.box('jade',b+Y*2.445+inside*.11,(.137,4.89,.08))
            m.box('brass',b+Y*2.465+inside*.144,(.035,4.338,.04))
            for y in (.22,2.52,4.694):
                m.box('cu',b+Y*y,(.31,.421,.329))
                for dy in (-.162,.162):m.box('brass',b+Y*(y+dy),(.328,.043,.346))
                m.gem('iron',b+Y*y+inside*.17,.096,.11,Z,4)
        for x in (-2.199,0,2.199):
            b=plane+X*x
            m.box('ink',b+Y*2.537,(1.842,.627,.095))
            for j in range(-2,3):
                c=b+Y*2.538+inside*.071+X*j*.345
                m.box('cu',c,(.42,.42,.057),rot(Z,pi/4))
                m.box('brass',c+inside*.042,(.274,.274,.05),rot(Z,pi/4))
                m.box('teal' if j==0 else 'jade',c+inside*.083,(.165,.165,.042),rot(Z,pi/4))
            for side in (-1,1):
                m.rod('jade',b+X*side*.931+Y*3.86,b+X*side*.342+Y*4.68,.11)
                m.rod('brass',b+X*side*.949+Y*3.604,b+X*side*.14+Y*4.68,.042)
                m.rod('iron',b+X*side*.922+Y*.321,b+Y*1.025,.06)
                m.rod('brass',b+X*side*.922+Y*1.872,b+Y*1.025,.042)
        # Cable guides behind the crossheads, out of the doorway.
        for x in (-3.03,3.03):
            b=X*x+Z*s*2.914
            m.box('ink',b+Y*2.452,(.29,4.956,.185))
            for side in (-1,1):
                c=b+X*side*.096+inside*.101
                m.rod('brass',c,c+Y*4.841,.057)
            m.box('iron',b+Y*.21,(.391,.416,.342))
            m.box('cu',b+Y*4.634,(.46,.369,.41))
            bracket(m,b+Y*3.612,inside,1.201,.96,.143)
        m.box('iron',Z*s*2.816+Y*4.926,(6.961,.129,.367))
        for x in (-2.965,2.965):
            m.box('jade',X*x+Y*4.781,(.262,.299,5.87))
            m.box('brass',X*x+Y*4.619,(.313,.049,5.91))
    # Centre of ceiling left open between the three transverse ties.
    for x in (-1.132,0,1.132):
        m.box('jade',X*x+Y*4.9,(.128,.223,6.854))
    for side in (-1,1):
        o=Y*4.78+Z*side*1.4
        m.box('ink',o,(2.25,.148,.711))
        m.box('glaze',o-Y*.098,(2.054,.064,.47))
        for j in range(-3,4):m.box('iron',o+X*j*.32-Y*.142,(.047,.063,.583))
    for y in (141,103):
        k.add('guides',2195.5,y,-2831.5)
    # A pinion meshing with the governor which sits above each gate.
    m=k.new('crosshead',150)
    for s in (-1,1):
        c=X*s*1.24
        m.rod('iron',c-Z*.154,c+Z*.057,.258)
        m.rod('jade',c,c+X*s*.972-Y*.586,.176)
        m.rod('brass',c+Y*.41,c+X*s*1.58+Y*1.153,.111)
        m.rod('iron',c+Y*.413,c+Y*1.496,.095)
        m.ring('ink',c,Z,.479,.106,.133,10)
        if s<0:m.rod('brass',Y*.739,Y*1.449,.083)
        m.part('Pinion'+str(s),lambda t,b=c:pose(Z,tau*t,b))
        m.ring('cu',c+Z*.077,Z,.378,.111,.144,10)
        for j in range(10):
            d=rot(Z,j*tau/10)@X
            m.rod('brass',c+Z*.107+d*.4,c+Z*.107+d*.476,.081)
            if j%2==0:m.rod('jade',c+Z*.07,c+Z*.07+d*.355,.076)
        m.gem('honey',c+Z*.194,.144,.24,Z,6)
        if s<0:m.part('East')
    for h in (144.46,106.46):
        for x,yaw in ((2192.34,90),(2198.66,270)):
            k.add('crosshead',x,h,-2831.5,yaw,.9,'vent',repeat=True)

def transom(k):
    # Entrance to the lift. The two vertical members sit against the stone piers at X2187.
    m=k.new('transom')
    for s in (-1,1):
        pilaster=Z*s*4.465
        m.box('jade',pilaster+Y*3.47,(.287,6.968,.22))
        for dy in (.37,2.788,3.239,6.691):
            m.box('iron',Y*dy+pilaster,(.431,.334,.296))
            m.box('brass',Y*(dy+.142)+pilaster,(.46,.079,.32))
        for j in range(10):
            def curve(n):return vec(0,3.15+3.243*sin(n*pi/20),s*4.39*cos(n*pi/20))
            a,b=curve(j),curve(j+1)
            m.rod('jade',a,b,.226)
            m.rod('brass',a-Y*.117,b-Y*.117,.062)
            if j<9:
                m.rod('iron',b,b+Y*(6.935-b[1]),.101)
                c,d=a+Y*(6.942-a[1]),b+Y*(6.942-b[1])
                m.face('glass',a,b,d,c,True)
                centre=(a+b+c+d)*.25-X*.045
                h=(d[1]-b[1])*.32
                if j>=2:
                    m.box('jade',centre,(.117,.225,.225),rot(X,pi/4))
                    m.box('garnet' if j in (3,7) else 'glaze',centre-X*.046,(.079,.141,.141),rot(X,pi/4))
                    m.leaf('emerald',centre+Y*.114,centre+Y*h,.079,X)
                    m.leaf('emerald',centre-Y*.114,centre-Y*h,.079,X)
            if j in (2,4,7):
                m.gem('brass',b-X*.11,.125,.244,X,6)
        for h in (1.711,2.088):
            o=Y*h+pilaster-s*Z*.135
            m.box('brass',o,(.322,.322,.069),rot(Z,pi/4))
            m.box('teal',o-s*Z*.041,(.211,.211,.085),rot(Z,pi/4))
    m.box('jade',Y*6.912,(.447,.127,8.981))
    c=Y*6.047
    m.ring('ink',c,X,.741,.177,.16,12)
    m.ring('brass',c-X*.047,X,.738,.071,.207,12)
    for j in range(8):
        v=rot(X,tau*j/8)@Y
        m.leaf('glaze' if j%2==0 else 'garnet',c-X*.139+v*.071,c-X*.148+v*.682,.142,X)
    m.gem('sun',c-X*.086,.182,.284,X,8)
    k.add('transom',2187.5,141,-2831.5)

def walk(k):
    # Pier pairs are five blocks apart. Keep the T-junction open on the southern side.
    m=k.new('walk_arc')
    for s in (-1,1):
        b=Z*s*2.983
        for y in (.22,.915,1.947,3.037,4.14):
            m.box('jade',b+Y*y,(1.104,.137,1.119))
            m.box('brass',b+Y*(y+.047),(1.143,.053,1.134))
        for dx in (-.516,.516):
            for dz in (-.512,.512):
                c=b+X*dx+Z*dz
                m.rod('iron',c,c+Y*4.39,.068)
                m.gem('cu',c+Y*3.414,.108,.274,Y,4)
        bracket(m,b-Z*s*.45+Y*3.02,-Z*s,2.211,1.513,.171)
        m.rod('jade',b+Y*4.723,b-Z*2.995*s+Y*4.723,.201)
        for j in range(3):
            c=vec(0,4.618,s*(1.63-.444*j))
            m.rod('brass',c,c-Y*(.266-.067*j),.063)
            m.gem('frost',c-Y*(.35-.055*j),.081,.21,Y,4)
    m.gem(['glaze','opal'],Y*4.368,.294,.665,Y,4)
    m.rod('iron',Y*4.567,Y*4.992,.125)
    for x in (2200.5,2205.5,2215.5):
        k.add('walk_arc',x,141,-2831.5)
    m=k.new('walk_glass')
    m.box('jade',Y*3.525,(4.127,.113,.124))
    m.box('jade',Y*4.94,(4.127,.123,.27))
    for j in range(-2,3):
        c=X*j*.781+Y*4.227
        m.rod('iron',c+X*.396-Y*.697,c+X*.396+Y*.716,.076)
        m.face('glass',c-X*.389-Y*.652,c+X*.389-Y*.652,c+X*.389+Y*.652,c-X*.389+Y*.652,True)
        m.box('ink',c,(.42,.42,.071),rot(Z,pi/4))
        m.box('glaze' if j else 'garnet',c,(.331,.331,.089),rot(Z,pi/4))
        for s in (-1,1):
            m.rod('brass',c+Y*s*.206,c+Y*s*.697,.069)
            m.rod('jade',c+X*s*.212,c+X*s*.381,.108)
    for x in (2203,2208,2213,2218):
        k.add('walk_glass',x,141,-2834.5)
        if x==2203 or x==2218:k.add('walk_glass',x,141,-2828.5,180)
    m=k.new('crossing')
    # The same crossbill motif as the feathered bird overhead, pointing to the wet route.
    for s in (-1,1):
        o=vec(2.36*s,4.27,0)
        m.rod('iron',o,o+Y*.689,.121)
        m.rod('brass',o+Y*.023,o+Y*.023-X*s*2.437,.072)
        for j in range(3):
            a=vec((j*.491+.315)*s,4.302,.02)
            m.leaf('garnet' if j==0 else 'teal',a,a+vec(s*(.55+.04*j),.54,.02),.201,Z)
            m.leaf('ice',a,a+vec(s*.446,-.385+j*.08,.02),.126,Z)
    m.ring('jade',Y*4.319,Z,.513,.121,.133,10)
    for s in (-1,1):
        m.rod('brass',vec(s*.296,4.581,.067),Y*4.114+Z*.067,.089)
        m.rod('mint',vec(s*.174,4.588,.006),Y*4.324+Z*.008,.11)
    k.add('crossing',2210.5,141,-2828.5,180)

def build(k):
    cage(k);transom(k);walk(k)
