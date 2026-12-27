"""The conservatory's dial motif starts as a seed and opens into a solar crown."""
from facets import *

def flower(m,o,scale,color,phase=0):
    for i in range(6):
        a=i*tau/6+phase
        r=vec(cos(a),0,sin(a))
        m.leaf(color,o,o+scale*(r*.34+Y*(.21+.095*(i%2))),.105*scale,unit(Y-r*.6))
    m.gem(['sun','honey'],o+Y*.16*scale,.103*scale,.39*scale)
def botany(k):
    for v in range(3):
        m=k.new('hellebore'+str(v))
        rnd=random.Random(486+v)
        for j in range(5):
            phi=j*2.4
            d=vec(cos(phi),0,sin(phi))
            root=d*.12
            knee=d*rnd.uniform(.15,.36)+Y*rnd.uniform(.33,.51)
            head=knee+d*rnd.uniform(.03,.24)+Y*rnd.uniform(.25,.97)
            m.rod('pine',root,knee,.064);m.rod('leaf',knee,head,.042)
            for i in range(3):
                a=i*2.4+phi
                m.leaf('leaf' if i%2 else 'pine',root+(knee-root)*i*.27,knee+vec(cos(a)*.41,.2+.24*i,sin(a)*.41),.13)
            if j<3:flower(m,head,.68+.13*j,['ice','snow','lilac'][v],phi)
            else:m.gem(['sun','honey'],head,.07,.29)
    m=k.new('spruce')
    m.rod('twig',Y*.02,Y*2.48,.18)
    for i in range(6):
        h=.4+i*.38
        for j in range(6):
            a=j*tau/6+i*.39
            r=vec(cos(a),0,sin(a))
            tip=Y*h+r*(1.09-i*.155)
            m.leaf('pine',Y*(h+.56),tip,.36-.042*i)
            if (i+j)%3!=0:
                m.leaf('snow',Y*(h+.59)+r*.012,tip+Y*.09,.33-.042*i)
            if (i*3+j)%7==0:m.gem(['rose','red'],tip-Y*.08,.084,.22)
    m.gem(['ice','white'],Y*2.87,.14,.53)
    # Use the edges of the original planter volumes, never the walkway.
    for i,row in enumerate((Path(__file__).parents[1]/'assets/fwlastlightdecor/placements.csv').read_text('utf-8-sig').splitlines()):
        f=row.split(',');x,y,z=map(float,f[2:5])
        if f[1]=='flowers' and y>=136 and i%2==0:k.add('hellebore'+str(i%3),x,y,z,137*i%360,.76)
        if f[1]=='winter_bed':k.add('spruce',x,y+.23,z,i*29%360,.76 if y==65 else 1.03)
        if f[1]=='frost_tuft' and y>=141 and i%4==0:k.add('hellebore'+str(i%3),x,y,z,i*47%360,.84)
    for side in (-1,1):
        for j in range(5):
            k.add('hellebore'+str(j%3),2168.5+side*6.43,142,-2818.5-j*1.52,42*j,1.08)
        for j in range(3):k.add('spruce',2168.5+side*9,142,-2780.5-8*j,26*j,1.15)
    for j in range(6):
        a=tau*j/6
        k.add('hellebore'+str(j%3),2168.5+2.01*cos(a),141.04,-2831.5+2.01*sin(a),60*j,.98)

def medallion(m,c,r,glass):
    m.ring('ink',c,Z,r,.15*r,.22*r,16)
    m.ring('brass',c+.09*r*Z,Z,r,.065*r,.12*r,16)
    m.ring('jade',c,Z,r*.7,.056*r,.12*r,12)
    for j in range(8):
        s=rot(Z,tau*j/8)@Y
        m.leaf(glass if j%2==0 else 'ice',c+.17*r*s,c+.93*r*s,.148*r,Z)
        m.rod('brass',c+.72*r*s,c+1.12*r*s,.053*r)
        m.gem('sun' if j%2==0 else 'honey',c+r*s+Z*.13*r,.067*r,.18*r,s,4)
    m.gem(['white','sun','honey'],c+Z*r*.07,.23*r,.64*r,Z,8)

def garden(k):
    m=k.new('lintel')
    medallion(m,Y*.0,1.14,'rose')
    for s in (-1,1):
        for j in range(4):
            t=vec(s*(1.0+.66*j),-.25-.09*j*j,0)
            end=t+vec(s*.67,-.17*(j+1),0)
            m.rod('jade',t,end,.15)
            m.rod('brass',t+Z*.08,end+Z*.08,.046)
            m.leaf('teal',t,end+vec(.16*s,.65,.0),.21,Z)
            m.leaf('ice',t,end+vec(-.2*s,-.6,0),.19,Z)
            m.gem('sun',t+Z*.15,.077,.3)
        # Paired frost-laden tracery springs from the centre rose into the lintel.
        root=vec(1.05*s,.44,.026)
        for j in range(7):
            t=(j+1)/7
            p=vec(s*(1.05+2.25*t),.44+.452*sin(pi*t)-.066*t,.026)
            m.rod('jade',root,p,.114)
            m.rod('snow',root+Y*.093,p+Y*.093,.079)
            m.rod('brass',root+Z*.064-Y*.03,p+Z*.064-Y*.03,.044)
            if j in (1,3,5):
                m.rod('ink',p,p+Y*(.266-p[1]),.086)
                m.leaf('leaf',p,p+vec(s*.28,.335,.04),.115,Z)
                m.leaf('frost',p,p+vec(-s*.118,.26,.02),.082,Z)
            if j==3:
                m.gem('honey',p+Y*.251,.12,.43,Y,4)
            root=p
        m.rod('jade',root,root-Y*.7,.127)
        for j in (0,1,2):
            h=(.322,.541,.177)[j]
            m.gem('frost',root+vec(-s*.171*j,-h*.5,.135),.058,h,Y,4)
    k.add('lintel',2168.5,146.18,-2807.53)
    k.add('lintel',2168.5,146.45,-2784.172,0,1.07)
    # Seed cells on the original elm. Two nested cage rings and an articulated core.
    m=k.new('seed_lantern',276)
    m.rod('brass',Y*1.01,Y*2.66,.044)
    for i in range(4):
        r=rot(Y,i*pi/2)@X
        a=r*.57+Y*.08
        m.rod('jade',a,Y*1.03,.057);m.rod('brass',a,-Y*.81,.049)
        m.leaf('fern',Y*1.02,Y*.22+r*.48,.133,unit(Y+r))
    for h in [-.84,.92]:m.ring('brass',Y*h,Y,.15,.082,.14,8)
    m.gem('mint',Y*(-.99),.096,.38)
    m.part('Bud',lambda t:pose(Y,tau*t,shift=Y*.08*sin(tau*t)))
    m.gem(['sun','honey','white'],Y*.055,.28,1.31)
    m.ring('brass',Y*.055,unit(Y+Z),.41,.034,.05,12)
    for j in range(6):
        a=j*tau/6
        k.add('seed_lantern',2168.5+4.1*cos(a),145.61+.56*(j%3),-2831.5+4.1*sin(a),j*73,.84,repeat=True)
    for j in range(3):
        k.add('seed_lantern',2168.5,146.4,-2810.5-4*j,45*j,.64,repeat=True)
    for j in range(3):
        k.add('seed_lantern',2241.5+5*j,152.05,-2835.5,40*j,1.1,repeat=True)
    m=k.new('sunfan',165)
    m.ring('iron',Y*0,Z,1.19,.18,.21,16)
    m.ring('brass',Z*.104,Z,1.16,.045,.086,16)
    for s in (-1,1):m.rod('jade',X*s*1.2,X*s*2.4,.15)
    m.part('Rotor',lambda t:pose(Z,-tau*t))
    for j in range(8):
        a=tau*j/8;r=rot(Z,a)@X
        m.leaf('ice',r*.14,rot(Z,.35)@r*1.098,.193,Z)
        m.rod('brass',r*.19,rot(Z,.35)@r*1.025,.044)
    m.gem(['sun','honey'],Z*.087,.26,.48,Z,8)
    k.add('sunfan',2257.5,148.04,-2839.83,0,.81,'vent',repeat=True)
    # Scalloped frame deliberately outside the clickable wheel's rim.
    m=k.new('valve_index')
    for j in range(12):
        n=rot(Z,j*pi/6)@X
        m.rod('sun' if j%3==0 else 'brass',n*.56,n*(.7 if j%3==0 else .63),.047)
    k.add('valve_index',2255.282,147.27,-2839.79)
    for active in (False,True):
        m=k.new('cage_live' if active else 'cage_dark')
        for s in (-1,1):
            m.ring('brass',Y*.0,Y,1.78+s*.14,.065,.028,24)
        for j in range(12):
            n=rot(Y,tau*j/12)@X
            m.box(('mint' if active else 'cu') if j%3==0 else 'jade',n*1.78,(.225,.03,.38),rot(Y,tau*j/12))
        for s in (-1,1):
            for h in (0,.39):
                m.rod('sun' if active else 'cu',vec(0,.01,.58+h),vec(s*.51,.01,1.01+h),.095,.035)
    for y in (103.03,141.03):k.add('cage_dark',2195.5,y,-2831.5,90,1,'vent','cage_live')
    m=k.new('governor',150)
    m.ring('jade',Y*0,Z,.76,.105,.17,12)
    m.part('Wheel',lambda t:pose(Z,-tau*t))
    for i in range(6):
        r=rot(Z,tau*i/6)@Y
        m.rod('brass',Y*.0,r*.63,.066)
        m.gem(['sun','honey'],r*.56,.097,.25,r,4)
    m.gem('teal',Z*.04,.23,.4,Z,6)
    for y in (103,141):
        for x,yaw in [(2192.34,90),(2198.66,270)]:k.add('governor',x,y+3.46,-2831.5,yaw,.9,'vent',repeat=True)


def engine(k):
    # Eccentric flywheel, rod and piston, with a fixed steam jacket.
    m=k.new('beam_engine',186)
    for s in (-1,1):
        m.box('iron',vec(s*.99,1.66,0),(.18,5.04,.24))
        for h in (-.68,1.62,3.98):
            m.box('cu',vec(s*.99,h,0),(.31,.28,.4))
            m.gem('brass',vec(s*.99,h,.21),.09,.12,Z,6)
    m.box('ink',vec(0,0,-.17),(2.24,.32,.4))
    m.box('jade',vec(0,3.26,.08),(1.24,1.56,.64))
    for h in (2.5,2.77,3.66,4.0):
        m.box('brass',vec(0,h,.08),(1.39,.12,.75))
    for s in (-1,0,1):m.box('coal',vec(s*.34,3.23,.428),(.19,.7,.08))
    m.part('Crank',lambda t:pose(Z,tau*t))
    m.ring('cu',Y*0,Z,.88,.18,.24,16)
    m.ring('brass',Z*.104,Z,.89,.053,.085,16)
    for j in range(8):
        d=rot(Z,j*pi/4)@Y
        m.rod('jade',Y*0,d*.84,.098)
        m.box('iron',d*.992,(.18,.18,.23),rot(Z,j*pi/4))
    m.gem('honey',Z*.175,.24,.28,Z,8)
    m.box('brass',vec(.48,0,.2),(.23,.23,.49))
    def pin(t):return vec(.48*cos(t*tau),.48*sin(t*tau),.46)
    def top(t):return vec(0,pin(t)[1]+sqrt(1.69**2-pin(t)[0]**2),.46)
    m.part('Linkage',lambda t:pose(Z,math.asin(pin(t)[0]/1.69),shift=pin(t)))
    m.box('iron',Y*.845,(.18,1.69,.13));m.box('brass',Y*.845+Z*.069,(.065,1.52,.04))
    for h in (0,1.69):m.gem('honey',Y*h+Z*.051,.148,.22,Z,8)
    m.part('Plunger',lambda t:pose(shift=top(t)))
    m.box('brass',vec(0,.775,-.23),(.22,1.57,.26))
    m.box('cu',vec(0,0,-.1),(.89,.18,.31))
    for side in (-1,1):k.add('beam_engine',2122.5+side*3.86,107.6,-2847.14,0,.94,'heat',repeat=True)
    m=k.new('pressure')
    m.ring('iron',Y*0,Z,.73,.19,.3,12)
    m.ring('brass',Z*.12,Z,.74,.064,.13,12)
    m.box('ink',Y*0,(1.13,1.13,.1))
    for j in range(13):
        d=rot(Z,(6-j)*.315)@Y
        m.rod('rose' if j>9 else 'sun' if j>5 else 'ice',d*.47+Z*.11,d*.69+Z*.11,.082)
    m.gem('honey',Z*.21,.13,.31,Z,8)
    m=k.new('needle',73)
    m.part('Gauge',lambda t:pose(Z,1.51-2.69*(1-(1-t)**3)+sin(4*pi*t)*(1-t)*.3))
    m.rod('white',vec(0,-.22,.19),vec(0,.565,.19),.064)
    for x in [2127.5]:
        for model in ('pressure','needle'):
            k.add(model,x,105.69,-2847.17,0,.84,'heat' if model=='needle' else '')
    m=k.new('steam_pipe')
    # Even the collars clear the rims of the six suspended original oven lamps.
    for s in (-1,1):
        z=s*.55
        m.rod('cu',vec(-2,0,z),vec(2,0,z),.216)
        for x in (-1.9,-1.69,0,1.69,1.9):
            m.box('brass' if x==0 else 'jade',vec(x,0,z),(.12,.298,.281))
        m.rod('iron',vec(0,.09,z),vec(0,1.48,z),.095)
        m.rod('jade',vec(0,-.07,z+s*.068),vec(0,-.43,0),.095)
    m.box('brass',vec(0,-.5,0),(.45,.19,.45))
    m.gem('sun',vec(0,-.78,0),.234,.55)
    m=k.new('grating')
    m.box('ink',Y*0,(2.64,.025,.84))
    for sign in (-1,1):
        m.box('brass',vec(0,.01,sign*.40),(2.68,.026,.065))
        m.box('cu',vec(sign*1.27,.01,0),(.09,.026,.83))
    for j in range(13):
        m.box('iron',vec((j-6)*.189,.012,0),(.101,.032,.738))
        for sign in (-1,1):
            m.box('brass' if j%3==0 else 'cu',vec((j-6)*.189,.024,sign*.304),(.056,.026,.064))
    m=k.new('spool')
    for j in range(-5,6):
        m.box('honey',vec(j*.193,.043,0),(.092,.022,.456))
    for i,(x,z) in enumerate([(2127.5,-2840.5),(2133.5,-2833.5),(2134.5,-2845.5)]):
        k.add('grating',x,103.016,z,0 if i==0 else 90)
        k.add('spool',x,103.016,z,0 if i==0 else 90,1,'relief'+str(i))
    for x in (2098,2102,2106,2110):k.add('steam_pipe',x,107.291,-2826.5)
    for x in (2162,2166,2170,2174,2178,2182,2186):k.add('steam_pipe',x,107.64,-2844.5)

def optics(k):
    # Dial ticks show the receiver's required detent, needle follows both rack positions.
    for index in (1,2):
        m=k.new('face'+str(index))
        m.ring('jade',Y*0,Z,1,.088,.14)
        m.ring('brass',Z*.06,Z,.91,.042,.08)
        for j in range(4):
            n=rot(Z,-pi*j/2)@Y
            m.gem(['sun','honey'] if j==index+1 else 'ice',n*.95+Z*.13,.103,.38,n,4)
            for i in range(j if j else 4):
                m.rod('sun' if j==index+1 else 'snow',n*1.14+Z*.1+np.cross(n,Z)*.094*(i-((j if j else 4)-1)*.5),n*1.31+Z*.1+np.cross(n,Z)*.094*(i-((j if j else 4)-1)*.5),.05)
    m=k.new('pointer',120)
    m.part('Index',lambda t:pose(Z,-tau*t))
    m.gem(['rose','white','rose'],Y*.73+Z*.17,.123,.36,Y,4)
    for i,x,y,z,yaw in [(1,2234,105.62,-2822,0),(2,2234,107.62,-2832,270)]:
        k.add('face'+str(i),x,y,z,yaw,1.32)
        k.add('pointer',x,y,z,yaw,1.32,'dial'+str(i))
    m=k.new('astrolabe',510)
    m.rod('iron',Y*1.95,Y*6.5,.136)
    m.ring('brass',Y*0,Z,2,.117,.17,24)
    for j in range(12):
        n=rot(Z,j*tau/12)@Y
        m.rod('jade',n*1.7,n*2.28,.116)
        m.gem('mint',n*2.22,.095,.35,n,4)
    m.part('Ecliptic',lambda t:pose(Y,t*tau))
    m.ring('jade',Y*0,unit(X+Y),1.71,.095,.16,18)
    medallion(m,Y*0,1.23,'teal')
    m.part('Equator',lambda t:pose(Y,-t*tau))
    m.ring('cu',Y*0,unit(Z+Y*.6),1.55,.107,.116,16)
    for s in (-1,1):
        m.gem(['rose','orchid'],X*s*1.55,.215,.64)
    k.add('astrolabe',2246.5,115.68,-2831.5,270,1.19,'heat',repeat=True)
    m=k.new('rose_floor')
    for i in range(12):
        d=rot(Y,i*pi/6)@X
        o=d*.26
        for j,color in enumerate(['honey','rose','teal' if i%2 else 'blue']):
            a=.21+j*.69
            p=o+d*a
            u=np.cross(Y,d)
            # Brass engraving carries light but is never brighter than a combat warning.
            if j<2:
                for s in (-1,1):
                    end=p+d*.34+u*s*(.124+.033*j)
                    m.rod('brass',p,end,.021,.014);m.rod('brass',end,p+d*.66,.021,.014)
            else:m.gem('cu',p+d*.34,.089,.02,Y,4)
        m.rod('brass',d*2.39,d*2.64,.06,.02)
    for z in (-2835.5,-2827.5):k.add('rose_floor',2247.5,103.026,z,0,1.12)
    m=k.new('arcade_chime',360)
    for j in range(-3,4):
        h=1.84-abs(j)*.34
        o=vec(j*.48,0,0)
        m.rod('brass',o,o+Y*2.15,.048)
        m.rod('jade',o,o-Y*h,.116)
        m.rod('honey',o-Y*(h-.2),o-Y*(h+.16),.15)
    for j in range(-3,4):
        h=1.84-abs(j)*.34
        o=vec(j*.48,-h,0)
        m.part('Drop'+str(j),lambda t,j=j,o=o:pose(Z,.13*sin(tau*t+j*.59),o))
        m.gem(['mint' if j%2 else 'rose','ice'],o-.59*Y,.169,.92)

def crown(k):
    # A thin hammered edge follows the actual 12° sloping mirror, facing the room.
    # The dead tree keeps its original uninterrupted contour.
    m=k.new('silver_bevel')
    for s in (-1,1):
        for j in range(3):
            y=1.34+j*2.45
            p=vec(s*2.41,y,.2126*y-.399)
            m.box('brass',p,(.36,.34,.08),rot(X,.21))
            m.box('iron',p-Z*.05,(.257,.254,.067),rot(Z,pi/4)@rot(X,.21))
            m.gem('frost',p-Z*.084,.066,.132,Z,4)
        for j in range(6):
            o=vec(s*(2.45-j*.217),7.998,1.458)
            h=.158+.267*((j*7+1)%5)/4
            m.box('snow',o,(.242,.103,.341))
            if j%2==0:m.gem('frost',o-Y*h*.46-Z*.14,.044,h,Y,4)
    for i,(x,z,yaw) in enumerate([(2153.09276762,-2838.68451045,115),(2182.42558475,-2841.25079942,235),(2177.7588636,-2817.24260034,327)]):
        k.add('silver_bevel',x,65,z,yaw,1,'silver'+str(i),'-')
    m=k.new('heartwood',360)
    for i in range(3):
        m.part('Seeds'+str(i),lambda t,i=i:pose(Y,.012*sin(t*tau+i),shift=Y*.064*sin(tau*t+2*i)))
        for j in range(8):
            a=tau*j/8+i
            n=vec(cos(a),0,sin(a))
            stem=n*(4.56+.23*i)+Y*.153
            tip=stem+Y*(.46+.33*sin(j*3.67+i))+n*.26
            m.rod('fern',stem,tip,.037)
            m.gem(['sun','honey','white'],tip,.068,.187)
            m.leaf('leaf',stem,stem+Y*.23+n*.42,.071,np.cross(n,Y))
    k.add('heartwood',2168.5,65.53,-2831.5,0,1,'bloom',repeat=True)

def glazing(k):
    m=k.new('oculus')
    # Brass mullions live just below the glass. They leave the optical axis clear.
    for y in [0,-5,-16,-27,-38]:
        for side in (-1,1):
            o=vec(side*5.81,y,0)
            m.box('jade',o,(.19,.17,3.54))
            m.box('brass',o+Y*.076,(.21,.046,3.6))
            for front in (-1,1):
                p=vec(3.43*side,y,front*2.87)
                q=vec(side*5.81,y,front*1.1)
                m.rod('jade',q,p,.156)
                m.rod('brass',p,vec(0,y,2.87*front),.078)
                m.box('iron',q,(.39,.24,.31))
                m.box('sun',q+Y*.09,(.214,.14,.241))
                if y==0:
                    m.rod('brass',q,q-Y*37.97,.086)
                    m.rod('jade',q+X*.104*side,q+X*.104*side-Y*37.97,.126)
    for x in (-4.47,-2.5,2.5,4.47):
        m.box('jade',vec(x,-.084,-.49),(.108,.105,4.94))
        m.box('brass',vec(x,-.019,-.49),(.036,.054,4.94))
    # Flush fillet around the 5 × 4 blue pane. No crossing over the view itself.
    for side in (-1,1):
        m.box('jade',vec(2.5*side,.083,0),(.163,.035,4.146))
        m.box('jade',vec(0,.083,side*2),(5,.035,.163))
        m.box('brass',vec(2.5*side,.098,0),(.051,.022,4.053))
        m.box('brass',vec(0,.098,side*2),(5,.022,.051))
        for front in (-1,1):
            o=vec(2.5*side,.11,front*2)
            m.box('iron',o,(.369,.025,.369),rot(Y,pi*.25))
            m.box('brass',o+Y*.018,(.287,.022,.287),rot(Y,pi*.25))
            m.gem('glaze',o+Y*.039,.14,.042,Y,4)
        for j in range(-2,3):
            m.box('glaze',vec(j*.634,.106,side*2),(.052,.031,.167))
            m.box('glaze',vec(2.5*side,.106,j*.613),(.167,.031,.052))
    k.add('oculus',2168.5,140.923,-2824,0,1,'well')
    m=k.new('observatory')
    for x in (-3.44,-1.61,1.61,3.44):
        m.rod('brass',vec(x,.01,0),vec(x,3.9,0),.09)
        m.box('jade',vec(x,1.96,0),(.173,.21,.157))
        m.rod('cu',vec(x,.016,.06),vec(x,.016,3.87),.049,.015)
    for s in (-1,1):
        o=vec(s*3.41,1.92,.1)
        m.rod('jade',o,o+vec(-1.3*s,1.97,0),.158)
        m.rod('iron',o,o+vec(-.98*s,1.91,.029),.056)
    medallion(m,vec(0,3.27,.13),.55,'teal')
    k.add('observatory',2168.5,103.013,-2819.936,0,1,'well')
    m=k.new('frost_bracket')
    for s in (-1,1):
        o=vec(0,-.26,0)
        m.rod('jade',o,o+X*1.53*s,.133)
        m.rod('brass',o-Y*.07,o+X*1.53*s-Y*.07,.056)
        m.rod('iron',o+X*1.29*s,o+Y*.61+X*1.89*s,.147)
    for j in range(12):
        h=.31+.55*(sin(j*3.3+2)+1)*.5
        p=vec((j-5.5)*.223,-.27,.05)
        m.box('snow',p,(.245,.12,.19))
        m.gem('frost' if j%2 else 'ice',p-Y*.42*h,.065,h,Y,4)
    for x,z,yaw in [(2174.398,-2853.51,15),(2191.287,-2831.5,90),(2148.766,-2820.107,240)]:
        k.add('frost_bracket',x,156.33,z,yaw)


def build(base,dst):
    k=Kit()
    for f in (botany,garden,engine,optics,crown,glazing,gallery):f(k)
    import architecture
    architecture.build(k)
    import hoist
    hoist.build(k)
    import industrial
    industrial.build(k)
    import atelier
    atelier.build(k)
    import propagation
    propagation.nursery(k)
    import deadwood
    deadwood.build(k,base)
    import passages
    passages.build(k)
    # The upper lens takes its sleeping figure from the actual W11 Glazier.
    # This mesh has no world placement, collision, spawn, AI, drop or interaction.
    from rigging import repose
    repose(k,base.with_name('Nocturne.jar'))
    import terrace
    terrace.build(k)
    k.write(base,dst)
    from materials import library,halo
    (dst/'textures/halo.png').write_bytes(halo())
    (dst/'textures/projection.png').write_bytes(atelier.projection())
    (dst/'textures/winter.png').write_bytes(library())


def gallery(k):
    for active in (False,True):
        m=k.new('rooted' if active else 'catcher')
        m.ring('brass',Y*0,Y,1.05,.072,.022,24)
        m.ring('jade',Y*0,Y,.86,.065,.021,20)
        for j in range(8):
            n=rot(Y,j*pi/4)@X
            m.leaf('mint' if active else 'teal',n*.19,n*.8,.133,Y*.16)
        if active:m.ring('sun',Y*.011,Y,1.065,.077,.029,36)
        m.gem('sun' if active else 'ice',Y*.023,.155,.077,Y,8)
        m.ring('brass',Y*3.86,Y,.76,.072,.105)
        for j in range(3):
            n=rot(Y,j*tau/3)@X
            m.rod('jade',Y*3.86+n*.76,Y*4.85,.068)
        m.rod('brass',Y*4.85,Y*5.04,.082)
        for j in range(6):
            n=rot(Y,j*tau/6)@X
            tip=Y*3.69+n*.92 if active else Y*3.09+n*.22
            m.leaf('fern' if active else 'ice',Y*3.86+n*.58,tip,.23,n)
        m.gem(['sun','white'] if active else ['orchid','rose'],Y*3.42,.206,.86)
    for i,period in enumerate([92,78,66]):
        m=k.new('pollen'+str(i),period*3)
        # At time zero the pointer is +X, the middle of the accepted interval.
        r=tau*12/period
        m.ring('white',Y*.012,Y,1.065,.081,.029,16,pi-r,pi+r)
        for a in (-r,r):
            d=rot(Y,a)@X
            m.rod('white',d*.89+Y*.018,d*1.22+Y*.018,.047,.034)
        m.part('Sun',lambda t:pose(Y,tau*t))
        m.gem(['sun','white'],X*1.04+Y*.044,.151,.059,Y,6)
        for j in range(1,5):
            n=rot(Y,-.143*j)@X
            m.gem('honey',n*1.04+Y*.037,.124-.015*j,.042,Y,4)
        flag=['sunWest','sunSouth','sunEast'][i]
        x,z=[(2154.5,-2815.5),(2168.5,-2812.5),(2182.5,-2815.5)][i]
        k.add('catcher',x,150.024,z,0,1,flag,'rooted')
        k.add('pollen'+str(i),x,150.024,z,0,1,flag,'-')
    # Direction is +Z before yaw. A split brass vein is visible even without colour.
    for color in ('mint','honey','rose'):
        m=k.new('vein_'+color)
        for s in (-1,1):
            m.rod('brass',vec(s*.27,0,-.165),vec(0,0,.19),.064,.024)
            m.rod(color,vec(s*.215,.006,-.29),vec(0,.006,.003),.084,.022)
        m.gem(color,vec(0,.011,-.23),.071,.035,Y,4)
    for x,z,yaw in [(2168.5,-2819.5,180),(2171.5,-2828.5,270),(2175.5,-2829.5,270),(2185.5,-2829.5,270),(2204.5,-2829.5,270),(2214.5,-2829.5,270)]:
        k.add('vein_mint',x,141.026,z,yaw)
    for x,z,yaw in [(2165.5,-2835.5,180),(2171.5,-2835.5,180),(2165.5,-2839.5,90),(2171.5,-2839.5,270)]:
        k.add('vein_rose',x,141.026,z,yaw)
    for x,z,yaw in [(2188.5,-2834.5,180),(2186.5,-2844.5,90),(2179.5,-2844.5,90),(2162.5,-2844.5,90),(2159.5,-2837.5,0),(2153.5,-2833.5,180),(2152.5,-2843.5,180),(2144.5,-2845.5,90),(2134.5,-2845.5,90)]:
        k.add('vein_honey',x,103.027,z,yaw)
    for x in range(2212,2262,8):k.add('vein_mint',x+.5,65.027,-2790.5,90)
    for z in range(-2799,-2830,-8):k.add('vein_mint',2203.5,65.027,z+.5,180)
