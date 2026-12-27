"""Leaded lights and the optical workshop. Each flower is a cell pattern, not a decal."""
from facets import *
from architecture import lantern,bracket

colours={'B':'opal','R':'garnet','A':'glaze','V':'berry','G':'emerald','W':'snow','N':'jade','L':'ice'}

def light(m,c,w,h,pattern,depth=.014):
    # Consistent grout at joints. Use individual faces so even a 6 m rose keeps the pixel scale.
    for i,row in enumerate(pattern):
        for j,s in enumerate(row):
            if s=='.':continue
            u=w/len(row);v=h/len(pattern)
            d=c+vec((j-len(row)*.5)*u,(len(pattern)-1-i)*v,depth)
            m.face(colours[s],d,d+X*u,d+X*u+Y*v,d+Y*v)

def motif(m,c,r,glass):
    # Lilies bloom towards the perimeter of an octagonal brass curb.
    m.ring('ink',c,Z,r,.095*r,.124*r,16)
    m.ring('brass',c+.077*r*Z,Z,r,.052*r,.051*r,16)
    for i in range(8):
        d=rot(Z,tau*i/8)@Y
        n=unit(np.cross(d,Z))
        p=c+Z*r*.088
        a=p+d*r*.23
        b=p+d*r*.61+n*.182*r
        e=p+d*r*.932
        f=p+d*r*.61-n*.182*r
        m.face(glass if i%2==0 else 'emerald',a,b,e,f,True)
        for u,v in [(a,b),(b,e),(e,f),(f,a)]:m.rod('ink',u,v,r*.039)
        m.rod('brass',a+Z*.018,e+Z*.018,r*.026)
    m.gem(['sun','honey','glaze'],c+Z*r*.108,r*.232,r*.24,Z,8)

def upper(k):
    m=k.new('fanlight')
    light(m,Y*.52,2.52,3.83,['...AAA...','..BGRGB..','.BBGAGBB.','BBBGGGBBB','GBBBABBBG',
        'RGBBABBGR','GBBGAGBBG','BBBRRRBBB','BBBGRGBBB','BBBGAGBBB','BBBGAGBBB','BGGAAAGGB','AAAAWAAAA'])
    for s in (-1,1):
        a=X*s*1.299+Y*.42
        m.rod('jade',a,a+Y*2.99,.177)
        m.rod('brass',a+Z*.086,a+Z*.086+Y*2.99,.051)
        for h in (.18,.36,1.88,2.74):
            p=a+Y*h
            m.box('iron',p,(.215,.146,.204))
            m.box('brass',p+Z*.107,(.211,.04,.031))
        b=a+Y*2.97
        for t in range(1,7):
            phi=pi*t/12
            dest=X*s*1.297*cos(phi)+Y*(3.388+1.019*sin(phi))
            m.rod('jade',b,dest,.146)
            m.rod('brass',b+Z*.092,dest+Z*.092,.048)
            b=dest
        for x in (.421,.85):
            m.rod('ink',vec(x*s,.53,.036),vec(x*s,4.23-.142*x,.036),.041)
    for h in (.45,1.38,3.384):
        m.box('jade',Y*h+Z*.041,(2.748,.093,.139))
        m.box('brass',Y*h+Z*.096,(2.745,.042,.054))
    m.box('iron',Y*.336,(2.763,.208,.246))
    m.box('snow',Y*.481+Z*.085,(2.724,.08,.157))
    motif(m,Y*2.33+Z*.118,.834,'garnet')
    for idx,reach in enumerate((1.5,3.5)):
        m=k.new('cantilever'+str(idx))
        for sign in (-1,1):
            o=X*.563*sign
            q=o+Z*reach
            m.rod('jade',o,q,.119)
            m.rod('brass',o+Y*.081,q+Y*.081,.041)
            m.rod('iron',o-Y*.63,q,.071)
            m.rod('brass',o-Y*.72,o,.07)
            m.gem('glaze',q,.149,.264,Y,5)
        m.rod('cu',vec(-.63,0,reach),vec(.63,0,reach),.16)
        m.box('brass',vec(0,-.076,reach),(.289,.217,.28))
    # Three fan lights with a clear halo behind the matching timed flower.
    for x,z,yaw,arch in [(2153.012,-2815.5,270,0),(2168.5,-2809.012,180,1),(2183.988,-2814.52,90,0)]:
        k.add('fanlight',x,150,z,yaw)
        k.add('cantilever'+str(arch),x,155.02,z,yaw)
    for x in (2162.5,2174.5):
        k.add('fanlight',x,150,-2810.018,180,.93)
    # A cast hook with six hanging stems. Gold piping is part of each cloth strip.
    m=k.new('apothecary',540)
    for s in (-1,1):
        m.rod('iron',X*.761*s,X*.761*s-Z*.71,.066)
        m.gem('brass',X*.79*s,.092,.218,X,4)
    m.rod('brass',-X*.8,X*.8,.074)
    def fall(t,index):
        A=np.eye(3);p=Y*0
        for i in range(index+1):
            f=.006+.027*(1+i*.11)*sin(tau*t-i*.47)+.009*sin(tau*2*t-i*.61)
            A=A@rot(X,f)
            if i<index:p+=A@(-Y*.304)
        return np.c_[A,p]
    for j in range(7):
        m.part('Hem'+str(j),lambda t,j=j:fall(t,j))
        w=.532 if j<6 else .391
        m.box('jade',-Y*.152,(2*w,.309,.031))
        for s in (-1,1):
            m.box('sand',vec(s*w,-.152,0),(.049,.309,.038))
            if 1<=j<=5:
                a=vec(0,-.271,.029);d=vec(.259*s,-.027,.029)
                m.rod('glaze' if j==3 else 'snow',a,d,.047)
        m.rod('sand',Z*.024,Z*.024-Y*.301,.054)
        if j==6:
            m.box('glaze',vec(0,-.299,0),(.763,.066,.059))
            m.gem('brass',Y*-.359,.111,.27,Y,4)
    for i,(x,y,z,yaw) in enumerate([(2161.97,145.78,-2807.72,0),(2175.04,145.78,-2807.72,0),
                                        (2164.81,154.38,-2809.53,180),(2172.19,154.38,-2809.53,180)]):
        k.add('apothecary',x,y,z,yaw,.89 if i<2 else 1.21,repeat=True)

def build(k):
    upper(k);rosette(k);gimbal(k)


def rose_cells():
    # Bent ruby ribbons carry the same eight-petal star as the machine in the vault.
    grid=[]
    for y in range(10,-11,-1):
        row=''
        for x in range(-10,11):
            a=math.atan2(y,x)
            radius=math.hypot(x,y)
            lobes=abs(sin(a*4))
            if radius>10.33:glass='.'
            elif radius>9.52:glass='A'
            elif radius>8.5:glass='G' if lobes<.82 else 'W'
            elif radius>7.93-1.6*lobes:glass='B'
            elif radius>6.36-2.51*lobes:glass='R'
            elif radius>3.37:glass='G' if lobes<.56 else 'B'
            elif radius>2.46:glass='V'
            elif radius>1.18:glass='A'
            else:glass='W'
            row+=glass
        grid.append(row)
    return grid

def projection():
    # Texture for an additive, non-occluding projection. Each cell has the same pigment
    # as the corresponding glass above. Gaps in the lead and grout receive very little light.
    a=np.full((252,252,4),255,dtype=np.uint8)
    a[:,:,:3]=0
    rnd=random.Random(30185)
    for i,row in enumerate(rose_cells()):
        for j,s in enumerate(row):
            if s=='.':continue
            base={'A':(205,131,41),'R':(198,24,66),'B':(52,104,181),'G':(22,166,135),'V':(119,49,157),'W':(224,195,142)}[s]
            for u in range(12):
                for v in range(12):
                    z=abs(i*12+u-126)/126
                    light=(1-.58*z)*rnd.uniform(.83,1)*(.35 if v in (0,11) or u in (0,11) else 1)
                    x=(j*12+v-126)/126
                    y=(i*12+u-126)/126
                    leading=abs(math.sin(4*math.atan2(y,x)))*math.hypot(x,y)
                    if leading<.068 or abs(math.hypot(x,y)-.296)<.018:light*=.2
                    a[i*12+u,j*12+v,:3]=np.multiply(base,light)
    for i in range(2):
        rgb=a[:,:,:3].astype(float)
        for ax in (0,1):
            rgb=(np.roll(rgb,2,axis=ax)+np.roll(rgb,-2,axis=ax)+2*rgb)*.25
        a[:,:,:3]=rgb
    def chunk(key,b):return struct.pack('>I',len(b))+key+b+struct.pack('>I',binascii.crc32(key+b))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',252,252,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+row.tobytes() for row in a),9))+chunk(b'IEND',b'')

def rosette(k):
    m=k.new('great_rose')
    light(m,Y*-3.62,7.24,7.24,rose_cells())
    for r,w,th,mat in [(3.62,.231,.213,'ink'),(3.783,.082,.084,'brass'),(3.445,.061,.118,'brass'),
                       (3.027,.058,.068,'ink'),(1.095,.128,.116,'ink'),(.96,.045,.147,'brass')]:
        m.ring(mat,Z*.066,Z,r,w,th,32 if r>2 else 16)
    for j in range(16):
        d=rot(Z,j*pi/8)@Y
        m.rod('ink',d*1.16+Z*.046,d*3.47+Z*.046,.089)
        if j%2==0:m.rod('brass',d*1.128+Z*.106,d*3.52+Z*.106,.043)
        m.box('jade',d*3.64+Z*.108,(.303,.378,.251),rot(Z,j*pi/8))
        m.gem('honey' if j%2==0 else 'brass',d*3.67+Z*.267,.094,.131,Z,5)
    motif(m,Z*.138,.913,'garnet')
    for s in (-1,1):
        p=X*3.67*s+Z*.017
        m.rod('jade',p,p-Y*4.43,.272)
        m.rod('brass',p-Z*.092,p-Y*4.3-Z*.092,.081)
        for h in (-4.2,-2.62,-.51):
            m.box('ink',p+Y*h,(.441,.278,.405))
            m.box('brass',p+Y*(h+.13),(.451,.042,.418))
        m.rod('jade',X*s*3.72-Y*3.24,X*s*2.35-Y*3.17,.169)
        m.rod('jade',X*s*2.35-Y*3.17,Y*-4.412+X*.91*s,.162)
        m.rod('brass',X*s*2.35-Y*3.319,Y*-4.558+X*.91*s,.065)
        m.rod('iron',Y*3.7,X*3.91*s+Y*.35,.138)
    k.add('great_rose',2254.486,115.66,-2831.986,90)
    # A ribbed cap across the gate, with a matching halo around the actual moving aperture.
    m=k.new('receiver')
    for r,mat,width in [(1.48,'ink',.119),(1.58,'brass',.061),(1.66,'jade',.107)]:
        m.ring(mat,Y*0,Z,r,width,.144,20)
    for j in range(16):
        d=rot(Z,j*pi/8)@Y
        m.rod('brass',d*1.628,d*(1.818+.157*(j%2)),.113)
        m.gem('honey' if j%2 else 'teal',d*(1.812+.157*(j%2))+Z*.061,.083,.176,Z,4)
    for s in (-1,1):
        m.rod('ink',X*1.83*s,X*3.38*s,.146)
        m.rod('jade',X*3.38*s,X*3.38*s+Y*1.96,.191)
        for j in range(5):m.rod('brass',X*s*(2.14+j*.272),X*s*(2.14+j*.272)+Y*(1.17+.15*j),.045)
    k.add('receiver',2254.623,109.625,-2832,90)
    m=k.new('sidestone')
    for s in (-1,1):
        p=X*1.41*s
        m.rod('jade',p,p+Y*4.039,.111)
        m.rod('brass',p+Z*.064,p+Y*4.019+Z*.064,.051)
        q=p+Y*4.03
        for i in range(1,7):
            a=i*pi/12
            dest=X*s*1.41*cos(a)+Y*(4.03+sin(a)*.681)
            m.rod('jade',q,dest,.131);m.rod('brass',q+Z*.07,dest+Z*.07,.038)
            q=dest
        m.box('iron',p,(.215,.347,.231))
    m.box('jade',-Y*.055,(3.02,.134,.206))
    m.box('brass',-Y*.114,(3.17,.048,.215))
    m.gem('honey',Y*4.744,.148,.429,Y,4)
    for z in (-2841.5,-2837.5,-2825.5,-2821.5):
        for y in (105,111,117):
            if y==105 and abs(z+2831.5)<9:continue
            k.add('sidestone',2254.583,y-.074,z,90)


def gimbal(k):
    # The central bay and CourtLens.java share this pivot, inclination, and scale.
    # A two-sided octagonal casing stays clear of the two direct sightlines.
    m=k.new('gimbal')
    tilt=rot(X,-.76)
    n=tilt@Y
    up=tilt@Z
    for radius,width,depth,step,base in [(3.312,.414,.236,-.108,'ink'),(3.50,.172,.177,.034,'jade'),
                                        (3.434,.058,.081,.116,'brass'),(3.207,.069,.061,.041,'brass'),
                                        (3.312,.041,.046,.017,'cu')]:
        m.ring(base,n*step,n,radius,width,depth,32)
    for i in range(32):
        theta=i*pi/16
        d=tilt@rot(Y,theta)@X
        m.rod('glaze' if i%4==0 else 'brass',d*3.271+n*.057,d*3.39+n*.057,.062,.047)
        if i%4==0:
            m.gem('ice',d*3.493+n*.151,.092,.158,n,4)
        if 1<=i<=15:
            # Back of the eyepiece is a half-gallery. No board across the aperture.
            u=d*3.31+n*.073
            h=.68+.25*sin(theta)
            m.rod('jade',u,u+n*h,.073)
            m.box('brass',u+n*(h-.128),(.094,.057,.091),tilt)
            m.gem('honey',u+n*(h+.034),.072,.19,n,4)
            if i>=2:
                back=(tilt@rot(Y,theta-pi/16)@X)*3.31+n*(.766+.25*sin(theta-pi/16))
                here=u+n*h
                m.rod('jade',back,here,.089)
                m.rod('brass',back+n*.041,here+n*.041,.037)
    for s in (-1,1):
        m.rod('ink',X*3.39*s,X*5.91*s,.231)
        for radius in (3.64,4.03,5.61):
            m.ring('brass',X*s*radius,X,.202,.085,.161,8)
        m.ring('cu',X*s*3.76,X,.27,.112,.217,12)
        m.box('jade',X*s*5.91,(.24,.397,2.44))
        for t in (-1,1):
            m.rod('jade',X*3.45*s+up*t*.72,X*5.79*s+Z*1.065*t,.137)
            m.rod('brass',X*3.57*s+up*t*.77,X*5.79*s+Z*1.095*t+Y*.077,.055)
            m.rod('iron',X*4.77*s,X*5.8*s+Y*.69+Z*t*1.1,.123)
    k.add('gimbal',2168.5,136.48,-2824.06,0,1,'well')
