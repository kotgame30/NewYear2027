"""The five line-driven mechanisms. Geometry in local sixteenths.
Run after iron_shop. Parts listed in save() also appear in the hand.
No borrowed sprites. The upper face of the floor is sampled at render time.
"""
from math import sin, cos, pi
from random import Random

import iron_alloy
from iron_shop import Press, save, states
from iron_captions import text
from pixels import Sprite, shift
from make_power import ART, SERIES, write
from release_shop import get


def plates():
    # Keep one small MIP-safe sheet. The dark groove through the top skin
    # is the tell even if the player never sees the underside of the trap.
    sheet = Sprite(512,512,0x353934)
    plates = {}
    dark, milk, red, yellow = 0x262F34, 0xE3D8B8, 0xAB3D2D, 0xEBC049
    metal, violet, sky = 0x53655A,0x624975,0x9CCBC6
    def tile(key, base, gain=6):
        rng=Random(key)
        p=plates[key]=Sprite(64,64,base)
        for y in range(64):
            line=rng.randint(-gain,gain)
            for x in range(64):
                p.dot(x,y,shift(base,line//2+rng.randint(-gain,gain)))
        return p
    def fix(p,x,y):
        p.disk(x+1,y+1,3,dark)
        p.disk(x,y,3,0x949790)
        p.line(x-1,y+1,x+1,y-1,dark)
    p=tile('scarred',0x626664)
    rng=Random(72)
    p.rect(3,3,58,58,dark,5)
    p.plate(5,5,54,54,0x827F71,3)
    for x in (10,53):
        for y in (10,53): fix(p,x,y)
    for x in (19,30,41):p.rect(x,12,5,39,0x40483F,1)
    for i in range(106):
        x,y=rng.randint(11,51),rng.randint(6,56)
        p.line(x,y,x+rng.randint(1,7),y-1,rng.choice((0xADA590,0x535550,0x827A68)))
    p=tile('late',milk);p.rect(2,2,60,60,dark,5);p.rect(4,4,56,56,milk,4)
    for a in range(-60,61,10):
        w=a*pi/180
        l=23 if a%30 else 19
        col=red if a>19 else dark
        for off in (0,1):
            p.line(32+int(l*sin(w))+off,39-int(l*cos(w)),32+int(27*sin(w))+off,39-int(27*cos(w)),col)
    p.rect(7,44,50,12,red,2);text(p,'ПОЗДНО',47,0xFFF7D1)
    p.disk(32,38,5,dark);fix(p,9,10);fix(p,54,10)
    p=tile('fingers',violet);p.rect(2,2,60,60,dark,2);p.rect(4,4,56,56,0xD5EDDA)
    text(p,'БЕРЕЧЬ',12,violet);text(p,'ИЗДЕЛИЕ',23,violet)
    p.rect(6,36,52,16,violet)
    text(p,'ОТ РУК',40,0xF5C27A)
    for x in (4,59):fix(p,x,31)
    p=tile('below',dark)
    for x in range(2,62,4):
        for off in range(3):p.line(x,7+off,x,9+off,yellow)
    text(p,'ПОДНЯТЬ',49, milk)
    p.rect(27,20,10,22,milk)
    for j in range(14):p.rect(31-j,14+j,2*j+2,1,milk)
    for x in (5,59):fix(p,x,35)
    for i,(ident,col,serial,header) in enumerate((
        ('polars',metal,'НП-04','МОРОЗ'),('yard_crew',0x3E5873,'БР. 3','СМЕНА'),('misstep',violet,'08-Н','ПАКОСТЬ'))):
        p=tile(ident,col)
        p.rect(3,3,58,58,milk,3);p.rect(5,5,54,54,col,2)
        text(p,header,12,milk)
        p.rect(10,25,44,2,milk)
        text(p,serial,33,yellow if i==1 else milk)
        for j in range(0,39,3):
            p.rect(12+j,46,1+(j%4==0),5+(j%7==0),milk)
        for x in (6,57):fix(p,x,31)
    p=tile('ink_mark',milk)
    for y in range(20):
        w=1+y//2
        p.rect(31-w,7+y,2*w,1,dark)
    p.disk(31,28,11,dark);p.disk(27,27,3,sky)
    text(p,'КРАСКА',46,dark)
    p=tile('bootmark',yellow)
    p.rect(2,2,60,60,dark,4);p.rect(4,4,56,56,yellow,4)
    for a,b in [(11,9),(34,22)]:
        p.rect(a,b,17,17,dark,4);p.rect(a+1,b+9,15,12,dark,2)
        p.rect(a+2,b+23,13,9,dark,2)
        for off in (4,9,14):p.line(a+2,b+off,a+13,b+off+1,0x956A2C)
    p.line(8,56,55,7,red);p.line(9,56,56,7,red)
    for name,color in (('green_flag',metal),('orange_flag',0xD28023),('alarm_flag',red)):
        p=tile(name,color)
        p.rect(1,1,62,62,shift(color,-43),3);p.rect(3,3,58,58,color,2)
        if name=='green_flag':p.rect(15,28,34,8,milk)
        elif name=='orange_flag':
            for j in range(2):
                for i in range(6):
                    for d in (-1,1):p.line(12,31+16*d+i+17*j-10,52,31+i+17*j-10,dark)
        else:
            p.rect(27,9,10,30,milk,1);p.rect(27,44,10,10,milk,1)
    p=tile('scrape',0x5E615E,13)
    for x in range(5,55):
        for y in range(64):
            p.dot(x,y,shift(0xBDBFB1,int(25*sin(x*.68)+13*sin(y*.18)+rng.randint(-16,10))))
    for i in range(38):
        x,y=rng.randint(2,61),rng.randint(0,63)
        p.line(x,y,x,y+rng.randint(3,18),rng.choice((0xE0D9B9,0x555752,0x908168)))
    for i,(key,p) in enumerate(plates.items()):sheet.paste(p,64*(i%8),64*(i//8))
    root=ART/'textures/block/power'
    sheet.png(root/'iron_safety.png')
    iron_alloy.cells('safety',list(plates))
    prev=iron_alloy.textures
    iron_alloy.textures=lambda:prev()|{'safety':'frostbases:block/power/iron_safety'}


class Tool(Press):
    def __init__(self,series,kind):
        super().__init__(series,kind)
        if kind=='cut_gate':self.h=32
        self.paint=self.choose('olive','shell','ivory')
        self.foot=self.choose('rifle','blue','lilac')
        self.trim=self.choose('ivory','yellow','lab_coil')
        self.token=self.choose('polars','yard_crew','misstep')
        self.knob=self.choose('rifle','blue','lilac')
        self.strip=self.choose('brass','yellow','emerald')

    def switch(self,x,y,z,w=1.5,h=1.55,back=False):
        # Physical semaphore. The white bar stays horizontal at rest.
        # Arming raises the handle. On release the red pawl projects.
        box=self.box
        box(x-.2,y-.2,z+.4,x+w+.2,y+h+.32,z+.69,'rubber')
        for name,skin,height,step in (('safe','green_flag',.04,.28),('armed','orange_flag',.24,.16),('warn','alarm_flag',.41,0)):
            self.part(name)
            box(x,y+height,z+step,x+w,y+h+height,z+.42,self.knob,north=skin,up=skin,bright=6 if name=='warn' else 0)
            if back:
                box(x,y+height,15.58-z,x+w,y+h+height,16-z-step,self.knob,south=skin,up=skin,bright=6 if name=='warn' else 0)
        self.part('body')

    def dial(self,x,y,z,r):
        self.disc(x,y,r,z+.17,z+.58,'late','rubber',steps=7)
        self.part("needle")
        # Pointer follows the real pawl, from the left stop to the red sector.
        self.box(x-.062,y-.27*r,z,x+.062,y+.57*r,z+.121,'ember',angle=45,pivot=(x,y-.2*r,z))
        self.box(x-.142,y-.2*r-.142,z-.025,x+.142,y-.2*r+.142,z+.075,'bolt')
        self.part("body")


def floor(m):
    box=m.box
    # Slim carriers run beside, never across, the real hole.
    for u in (0,15.12):
        box(u,7.44,.05,u+.88,13.47,15.95,m.foot,east='scrape',west='scrape',south='bolt',north='bolt')
        box(u+.09,6.45,.3,u+.8,7.47,15.7,m.paint,down='hazard')
        for z in (.86,10.96):
            box(u+.03,12.5,z,u+.84,15.78,z+3.46,'steel',up='scrape')
            box(u+.18,15.78,z+.17,u+.78,16,z+3.12,'edge',up='bolt')
        if m.crew:
            for z in (4.6,8.66):box(u+.02,11.02,z,u+.87,13.42,z+1.6,'yellow',east='bolt',west='bolt')
        elif m.lab:
            for j in range(3):box(u+.14,7.36,5.1+j*1.6,u+.76,8.65,5.72+j*1.6,'lilac')
    for name,y,col in (('safe',15.994,'green_flag'),('armed',15.998,'orange_flag'),('warn',16,'alarm_flag')):
        m.part(name)
        box(.05,14.82,5.65,.88,y,8.64,m.knob,up=col,bright=5 if name=='warn' else 0)
        box(.04,6.22,5.76,.86,6.49,8.55,m.knob,down=col)
    for name,x,d in (('west',.88,1),('east',15.12,-1)):
        m.part(name)
        def panel(a,b,u,v,z,Z,mat,**kw):
            e,f=sorted((x+d*a,x+d*b))
            box(e,u,z,f,v,Z,mat,**kw)
        panel(0,7.03,14.67,15.91,.014,15.986,'steel',up='dark',down=m.paint)
        panel(6.6,7.02,13.55,14.68,.04,15.94,'rubber',down='scrape')
        for z in (.36,12.81):
            panel(.12,6.69,13.71,14.71,z,z+2.8,m.foot,down='rib')
            for dx in (.15,5.16):
                panel(dx,dx+1.1,13.51,13.76,z+.78,z+2,m.strip,down='bolt')
        panel(.64,5.97,14.32,14.71,4.2,11.75,m.foot,down='below' if d==1 else m.token)
        panel(5.58,6.72,13.97,14.73,5.05,10.84,'scrape')
        panel(5.8,6.42,13.56,14.05,6.48,9.52,m.strip)
        # Recessed red pull, accessible from below.
        for z in (5.8,9.56):panel(5.65,6.6,13.36,14.07,z,z+.65,'steel')
        panel(5.64,6.62,13.16,13.53,5.84,10.17,'ember')
        # Read the underside on approach from the first end of the run.
        for e in m.items:
            if 'down' in e['faces'] and e['faces']['down']['texture']=='#safety':
                e['faces']['down']['rotation']=180
    save(m,['west','east','safe'])


def shove(m):
    box=m.box
    box(.02,.02,3.8,15.98,15.98,15.99,m.paint,north='shadow',east='rib',west='vents',up='inside',south='back')
    box(.4,.36,13.3,15.6,15.7,16,m.foot,south='hatch_plate')
    for x in (.12,14.74):
        box(x,.02,.94,x+1.12,15.96,4,m.foot,north='scrape')
        for y in (.8,7.61,14.27):box(x+.12,y,.66,x+1,y+.86,1.12,'edge',north='bolt')
    box(1.35,.1,1.62,14.65,2.1,4.14,m.paint,north='vents')
    box(1.31,13.72,1.41,14.69,15.92,4.15,m.foot)
    for x in (4.39,11.61):
        m.disc(x,7.8,2.14 if m.crew else 1.65,3.44,4.1,'bearing',m.strip,steps=6)
        m.part('piston')
        m.disc(x,7.8,1.09 if m.crew else .77,.05,3.85,'steel','scrape',steps=5,back='steel')
        for z in (.3,2.95):
            m.disc(x,7.8,1.32 if m.crew else 1.12,z,z+.43,'steel',m.knob,steps=4,back='bolt')
        m.part('body')
    if m.crew:
        # Round blind head with a warning printed over the worn push pad.
        m.disc(8,14.74,.94,.34,1.6,'goggle','steel',steps=5)
        for x in (2,11.1):box(x,14.14,.86,x+2.9,15.15,1.62,'yellow',north='rib')
    elif m.lab:
        m.dial(11.37,14.74,.24,1.13)
        box(6.7,13.95,1.02,9.7,15.5,1.51,'lilac',north='fingers')
    else:
        box(6.72,13.86,1.08,11.63,15.58,1.59,'rifle',north=m.token)
        box(12.1,14.21,.96,13.8,15.24,1.6,'steel',north='bearing')
    m.switch(3.2,13.92,.68,2.03,1.21)
    m.part('head')
    if m.crew:
        for x in (3.07,12.93):
            box(x-1.42,3.4,1.06,x+1.42,12.28,2.72,m.strip)
        m.disc(8,7.77,5.63,.66,2.74,'tread',m.foot,steps=9,back='rib')
        m.disc(8,7.77,4.47,.14,.81,'bootmark','edge',steps=9)
    else:
        box(1.54,2.42,.97,14.46,13.28,2.68,m.foot,north='tread',south='rib')
        box(2.07,3,.44,13.93,12.76,1.18,m.paint,north='scarred' if not m.lab else 'fingers')
        if m.lab:
            for x in (3.06,12.94):
                box(x-.42,3.3,.08,x+.42,12.43,.57,'lilac',north='stripe')
            for x,angle in ((2.57,-22.5),(13.43,22.5)):
                box(x-.48,9.8,.21,x+.48,12.5,.9,'emerald',angle=angle)
        else:
            for y in (2.76,11.88):box(2.13,y,.23,13.87,y+.96,.68,'steel',north='hazard')
            for x in (1.84,13.23):
                for y in (3.3,11.2):box(x,y,.155,x+.93,y+.9,.71,'edge',north='bolt')
    save(m,['head','piston','safe']+(['needle'] if m.lab else []))


def grille(m):
    box=m.box
    for x in (0,14.64):
        box(x,0,5.25,x+1.36,31.64,10.75,m.foot,north='scrape',south='scrape')
        for d in (6.2,9):
            box(x+.16,.5,d,x+1.2,30.4,d+.45,'steel',east='scrape',west='scrape')
        for y in (0,13.8,27.15):
            box(x+.01,y,5.01,x+1.335,y+1.88,10.99,m.paint,north='bolt',south='bolt')
        # Red return grip on both approaches. The real side rails are
        # deliberately clickable along their whole length.
        for front in (True,False):
            z=4.97 if front else 10.74
            box(x+.01,16.9,z,x+1.33,23.36,z+.29,m.strip,north='hazard',south='hazard')
            z=4.71 if front else 10.75
            for y in (17.02,22.54):
                box(x+.14,y,z,x+1.2,y+.68,z+.54,'edge',north='bolt',south='bolt')
            z=4.34 if front else 11.08
            box(x+.29,17.29,z,x+1.07,22.89,z+.57,'ember')
    box(.02,29.4,4,.02+15.96,32,12,m.paint,north='rib',south='rib',down='shadow')
    box(1.38,29.36,4.24,14.62,29.66,11.76,m.foot,down='scrape')
    for z in (4.72,10.14):
        box(1.37,28.88,z,14.63,29.52,z+1.14,'steel',down='scrape')
    if m.crew:
        for x in (4.33,11.67):
            m.disc(x,30.67,1.3,3.54,4.02,'bearing','yellow',steps=7)
            m.disc(x,30.67,.75,3.3,3.64,'bolt','edge',steps=5)
            m.disc(x,30.67,1.3,11.96,12.46,'steel','yellow',steps=7,back='bearing')
            for j in range(3):
                box(x-.8+j*.66,30.25,4.18,x-.42+j*.66,31.13,11.82,'steel')
    elif m.lab:
        m.dial(11.7,30.64,3.32,1.29)
        for z in (3.53,11.83):box(2.03,29.77,z,6.45,31.46,z+.68,'lilac',north='fingers',south='fingers')
    else:
        for z in (3.58,11.86):box(2.03,29.52,z,5.34,31.87,z+.56,'rifle',north='polars',south='polars')
        for x in (10.13,11.36,12.59):
            box(x,29.91,3.59,x+.69,31.37,4.2,'scrape',north='bolt')
    m.switch(7.11,29.69,3.29,1.78,1.72,True)
    m.part('bars')
    for x in (3.6,6.53,9.47,12.4):
        box(x-.53,1.75,7.44,x+.53,30.8,8.56,'steel',north='scrape',south='scrape')
        for y in (4.05,24.26):box(x-.57,y,7.38,x+.57,y+.77,8.62,m.foot)
    m.part('brace')
    box(1.24,9.75,6.96,14.76,10.76,9.04,m.paint,north='stripe',south='stripe')
    for x in (3.6,6.53,9.47,12.4):box(x-.37,9.85,6.83,x+.37,10.62,9.17,'edge',north='bolt',south='bolt')
    m.part('bottom')
    box(1.02,.04,7.02,14.98,1.75,8.98,m.foot,north='hazard',south='hazard',down='rubber')
    for x in (1.11,13.45):box(x,0,6.84,x+1.44,.52,9.16,'rubber')
    save(m,['safe','bottom','brace','bars']+(['needle'] if m.lab else []))
    # Two-cell inventory model cannot stick through the first-person view.
    path=ART/('models/block/power/'+m.series+'_'+m.kind+'_kit.json')
    data=get(path)
    for k,tr in data['display'].items():
        if k=='gui':continue
        tr['scale']=[round(a*.58,4) for a in tr['scale']]
        tr['translation'][1]=round(tr['translation'][1]-7*tr['scale'][1],3)
    write(path,data)


def paint(m):
    box=m.box
    # Solid back box: routes through the wall leave no daylight around the fitting.
    box(.02,.01,2.38,15.98,15.99,15.98,m.paint,south='back',east='vents',up='hatch_plate',west='rib')
    for x in (.12,14.55):
        box(x,.02,1.78,x+1.33,15.98,2.79,m.foot,north='scrape')
        for y in (.63,14.54):box(x+.19,y,1.47,x+1.07,y+.87,1.85,'edge',north='bolt')
    box(1.68,.22,1.99,14.32,1.42,2.51,'rubber',north='rib')
    box(1.63,1.55,1.82,14.36,5.12,2.52,m.foot)
    for x in (2.24,11.69):
        box(x,2.01,1.64,x+2.07,4.57,2.21,'steel',north='vents')
    if m.lab:
        m.dial(10.79,11.26,1,2.66)
        box(8.32,5.9,1.78,13.54,7.72,2.56,'lilac',north='lab_coil')
        box(6.5,4.95,1.32,7.19,9.3,2.54,'emerald')
        box(7.13,8.68,1.34,9.42,9.32,2.43,'lilac')
        box(2.7,7.21,1.42,5.8,13.51,2.48,m.foot,north='ink_mark')
    elif m.crew:
        box(2.47,8.51,.85,13.54,12.95,2.51,'blue',north='rib')
        for x,y,k in ((5.64,10.73,'goggle'),(10.33,10.73,'bearing')):
            m.disc(x,y,2.65,.58,2.88,'rubber','steel',steps=7)
            m.disc(x,y,2.14,.36,.83,k,'edge',steps=7)
        box(7.24,5.16,1.14,12.29,6.72,2.49,'rubber',north='stitch')
        box(10.71,5.1,1.02,12.06,5.89,1.34,'ivory')
    else:
        box(6.02,6.5,1.88,13.79,14.2,2.64,m.foot,north='polars')
        box(2.54,8.84,1.78,5.14,13.82,2.59,'steel',north='ink_mark')
        box(7.03,5.19,1.65,13.47,6.17,2.41,'brass',north='scrape')
    m.switch(2.88,5.58,1.32,2.06,1.68)
    m.disc(8,3,2,1.31,2.25,'bearing',m.strip,steps=6)
    m.part('jet')
    m.disc(8,3,1.35,.72,1.82,'dark',m.knob,steps=6,back='steel')
    m.disc(8,3,.94,.18,.88,'shadow','brass',steps=5)
    box(7.31,2.35,.14,8.69,3.62,.29,'rubber')
    save(m,['safe','jet']+(['needle'] if m.lab else []))


def tines(m):
    box=m.box
    box(.09,.01,4.13,15.91,.54,11.87,m.foot,up='inside')
    for z in (4.13,10.89):
        box(.2,.52,z,15.8,.85,z+.98,m.paint,up='scrape')
        for x in (1.38,13.85):box(x,.826,z+.13,x+.77,.91,z+.86,'edge',up='bolt')
    for x in (.18,14.73):
        box(x,.54,5.02,x+1.09,.9,10.98,m.knob,up='hazard')
    box(1.3,.51,5.16,14.7,.66,10.84,'rubber',up='shadow')
    for i in range(8):
        x=1.48+i*1.86
        box(x,.66,5.04,x+.37,.89,10.96,'steel',up='scrape')
    # A folded sill is only 0.91 high. Leave the working slots clear
    # while making the three end caps legible from either side of the door.
    for z in (4.17,10.96):
        if m.crew:
            for x in (2.76,11.76):box(x,.82,z,x+1.48,.907,z+.79,'blue',up='rib')
            for x in (5,8,11):box(x-.51,.82,z,x+.51,.91,z+.86,'yellow',up='hazard')
        elif m.lab:
            for k in range(3):
                x=4.8+2.6*k
                box(x-.9,.842,z+.12,x+.9,.91,z+.68,'emerald')
            box(2.33,.81,z,3.54,.901,z+.78,'lilac',up='stripe')
            box(12.46,.81,z,13.67,.901,z+.78,'lilac',up='stripe')
        else:
            box(6.02,.845,z+.01,9.98,.904,z+.78,'rifle',up='rib')
            for x in (3.17,12.83):
                box(x-.56,.84,z+.02,x+.56,.91,z+.79,'brass',up='bolt')
    for name,height,col in (('safe',.906,'green_flag'),('armed',.95,'orange_flag'),('warn',1.23,'alarm_flag')):
        m.part(name)
        for x in (.29,14.85):
            box(x,.86,6.49,x+.84,height,9.51,m.knob,up=col,bright=6 if name=='warn' else 0)
    m.part('row')
    # Individual stepped blades with openings preserved between them.
    for i in range(7):
        x=2.59+i*1.86
        box(x-.63,.66,5.35,x+.63,2.36,10.65,m.foot,up='scrape',north='bolt',south='bolt')
        box(x-.52,2.26,6.17,x+.52,4.61,9.83,'steel',east='scrape',west='scrape')
        box(x-.37,4.58,6.89,x+.37,5.52,9.11,'scrape')
        box(x-.21,5.48,7.44,x+.21,6.3,8.56,'edge')
        if m.crew:box(x-.6,1.61,5.21,x+.6,2.1,10.79,'yellow')
        elif m.lab:box(x-.54,2.11,5.77,x+.54,3.18,10.23,'lilac',north='lab_coil',south='lab_coil')
    save(m,['row','safe'])

DRAWINGS=dict(drop_floor=floor,shove=shove,cut_gate=grille,paint_jet=paint,tines=tines)

def build():
    plates()
    for kind,press in DRAWINGS.items():
        for series in SERIES:
            m=Tool(series,kind)
            press(m)
            assert all(m.parts.values())
            assert set(('safe','armed','warn','body'))<=set(m.parts)
            print(series,kind,'parts',len(m.parts),'elements',sum(map(len,m.parts.values())))
        states(kind)


if __name__=='__main__':
    build()
