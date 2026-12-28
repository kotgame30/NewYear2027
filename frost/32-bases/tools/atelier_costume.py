"""Costumes for the small crews. All pivots fit the B16 articulated body.
The workers follow the character sheets supplied with the project. The
stitching, lens pieces and work clothes are generated at production scale.
"""
from atelier17 import *
from pixels import Sprite,grain,shift,mix
from iron_alloy import brand
from math import atan2,pi

WEAVE={
    'flight':0x673f34,'racing':0xbb3332,'weld':0x275953,'insulated':0xd87835,
    'belt':0x38443e,'canvas':0x7d8267,'midnight':0x232e49,'scarf':0xb02124,
    'silver':0x8797a0,'meter':0xf0dfb7,'check':0xd4dedb,'stripes':0x284f80,
    'glass':0x226665,'eye':0xdbe3e5,'iris':0x643a24,'cap':0x2a4662
}
def cloth(k):
    colour=WEAVE[k]
    p=Sprite(64,64,colour)
    for y in range(64):
        for x in range(64):
            d=(x+2*y)%7
            t=grain(x,y)+3*d-8-abs(x-26)*.46
            if (x+y)%17==1:t-=6
            p.dot(x,y,shift(colour,t))
    if k=='silver':
        for y in range(64):
            for x in range(64):p.dot(x,y,shift(colour,47*sin((y*3+x)*pi/54)+grain(x,y)))
    elif k=='eye':
        # No pupil in the socket. Two irises are on a separate carriage.
        for y in range(64):
            for x in range(64):
                u=x-31.5;v=y-31.5;r=hypot(u,v);a=atan2(v,u)
                c=0x465059
                if r<31.6:c=shift(0xbac7cd,41*sin(a*2)+42*cos(a*3)-v*.93)
                if r<29.4:c=shift(0x758a9c,-86*cos(a+.55))
                if r<28.4:c=shift(0xcfd8dd,-42*sin(a)+31*cos(a*4))
                if r<25.7:c=shift(0x715f5a,20*sin(a))
                if r<24.4:c=shift(0xfffcf4,11-.035*r*r+v*.45)
                p.dot(x,y,c)
        p.line(9,18,18,9,0xffffff);p.line(9,19,19,9,0xfffcf6)
    elif k=='iris':
        p=Sprite(64,64,None)
        for y in range(64):
            for x in range(64):
                u=x-31.5;v=y-31.5;r=hypot(u,v);a=atan2(v,u)
                if r>31.5:continue
                c=shift(0x854624,19*sin(a*43)+v*1.17) if r<28 else 0x351e1c
                if r<19:c=0x140e15
                p.dot(x,y,c)
        p.disk(44,17,7,0xffffff);p.disk(19,43,3.8,0xdead76)
    elif k=='glass':
        for y in range(64):
            for x in range(64):
                c=shift(colour,15-abs(y-31)*1.5+35*cos((x+y)*.11))
                if (x+y)%45 in range(7):c=mix(c,0xb6fff2,.36)
                p.dot(x,y,c)
    elif k=='meter':
        for j in range(13):
            a=radians(-62+10*j)
            for i in range(27 if j%3 else 24,32):
                p.dot(int(32+sin(a)*i),int(43-cos(a)*i),0xb3292b if j>9 else 0x132129)
        p.rect(20,50,24,7,0x202c3d,2)
    elif k=='check':
        p.plate(2,1,60,62,0xffefc6)
        for y in range(10,54,10):
            p.rect(11,y,46,2,0x989d90);p.rect(11,y-4,5,4,0x4c5569)
        for y in (10,20,30):
            p.line(9,y-5,13,y-1,0x144c39);p.line(13,y-1,21,y-10,0x144c39)
    elif k=='cap':
        p.rect(0,22,64,4,0xf5bd4a);p.rect(0,47,64,4,0xf5bd4a)
        brand(p,31,34,19,0xf6c86f)
    elif k=='stripes':
        for y in range(3,62,14):p.rect(0,y,64,6,0xe3e6db)
    elif k=='racing':
        for x in (4,43):p.rect(x,0,9,64,0xf5eabc)
        p.rect(22,0,14,64,0x3b4146)
        brand(p,30,36,16,0xfde08d)
    elif k=='scarf':
        for x in (3,10,57):p.rect(x,0,3,64,0xf5bd74)
    else:
        for x in range(2,59,5):
            p.rect(x,4,3,1,shift(colour,45));p.rect(x,60,3,1,shift(colour,43))
        for y in range(4,58,5):
            p.rect(5,y,1,3,shift(colour,40));p.rect(58,y,1,3,shift(colour,46))
    return p

def sheet():
    paper=Sprite(256,256,None)
    for n,k in enumerate(WEAVE):paper.paste(cloth(k),64*(n%4),64*(n//4))
    paper.png(ART/'textures/block/power/tailor17.png')

class Cut(Rig):
    def fabric(self,key):
        n=list(WEAVE).index(key)
        u,v=(n%4)*4,(n//4)*4
        return dict(texture='#cloth17',uv=[u+.01,v+.01,u+3.99,v+3.99])
    def seam(self,x,y,z,X,Y,Z,k,panel=None,**args):
        self.b(x,y,z,X,Y,Z,'hood',**args)
        faces=self.new[self.part][-1]['faces']
        for d in faces:faces[d]=self.fabric(panel if panel and d=='north' else k)
    def finish(self):
        for name,es in self.new.items():
            tex={'cloth17':TILES+'tailor17'}
            emit('models/block/theatre/'+name+'.json',{'ambientocclusion':False,'textures':tex,'elements':es},self.s)
        print(' '.join(sorted(self.new)))

def glasses(m):
    for solo in (True,False):
        number='one' if solo else 'two'
        r=1.18 if solo else .858
        for x in ([8] if solo else [7.144,8.856]):
            # Keep the hinge at the same depth as the single leather strap.
            m.select('socket_'+number)
            m.drum(x,4.87,r,6.015,6.76,'chrome','dark',count=7)
            for j,e in enumerate(m.new[m.part][-7:]):
                u,v,U,V=m.fabric('eye')['uv']
                hw=dims(e)[0]/(2*r)
                e['faces']['north']=dict(texture='#cloth17',uv=[f(u+(1-hw)*1.99),f(v+3.98*j/7),
                    f(U-(1-hw)*1.99),f(v+3.98*(j+1)/7)])
            m.select('iris_'+number)
            a=r*.424
            m.b(x-a,4.87-a,5.977,x+a,4.87+a,6.002,'dark',west=None,east=None,south=None,up=None,down=None)
            m.new[m.part][-1]['faces']['north']=m.fabric('iris')

def jacket(m,name,weave,pocket,zipper=True):
    m.select('coat_'+name)
    m.seam(6.7,1,6.91,9.3,1.56,9.15,weave)
    m.seam(6.35,1.3,6.63,9.65,3.36,9.37,weave)
    m.seam(6.16,1.65,6.85,9.84,3.16,9.17,weave)
    m.seam(6.45,3.12,6.57,9.55,3.49,9.43,pocket)
    m.b(6.28,1.36,6.52,9.72,1.69,9.46,'rubber')
    m.b(7.62,1.29,6.42,8.38,1.76,6.61,'steel',north='brass')
    if zipper:m.b(7.89,1.67,6.56,8.11,3.24,6.73,'brushed')
    m.seam(6.51,1.94,6.44,7.53,2.77,6.72,pocket)
    m.b(6.66,2.53,6.396,7.42,2.82,6.58,'nickel',north='tape')
    m.b(8.27,2.13,6.46,9.23,3.01,6.74,'rubber',north='label')
    m.b(7.27,1.74,9.32,8.73,3.11,9.48,'rubber',south='label')

def aviator(m):
    jacket(m,'flight','flight','racing')
    m.select('coat_flight')
    m.seam(6.47,3.04,6.39,9.73,3.39,9.52,'scarf')
    m.seam(9.27,2.94,6.29,9.95,3.49,6.94,'scarf',angle=22.5)
    m.select('kerchief')
    m.seam(9.5,2.74,6.36,10.44,3.18,7.91,'scarf',angle=22.5,axis='x')
    m.seam(9.64,2.29,7.51,10.63,2.75,8.89,'scarf',angle=22.5,axis='x')
    m.select('flight_cap')
    m.seam(6.28,5.65,6.74,9.72,6.28,9.36,'flight')
    m.seam(6.72,6.16,6.92,9.28,6.55,9.07,'flight')
    m.seam(7.55,5.93,6.61,8.45,6.62,9.38,'racing')
    for x in (6.14,9.86):
        m.seam(x-.24,3.91,6.88,x+.24,6.12,9.16,'flight')
        m.rail(x-.36,x+.36,4.73,7.92,.88,'rubber','brushed')
        m.rail(x-.43,x+.43,4.73,7.92,.53,'nickel','bolt')
    m.b(5.83,4.03,6.39,6.12,4.39,7.64,'chrome',angle=22.5,axis='x')
    m.b(5.94,3.76,6.16,6.93,3.96,6.58,'steel')
    m.b(6.86,3.61,6.04,7.42,4.09,6.62,'rubber',north='mesh')

def bench(m):
    jacket(m,'maker','weld','canvas')
    m.select('brow')
    m.seam(6.21,5.83,6.42,9.79,6.31,9.39,'weld')
    m.seam(6.64,6.19,7.01,9.36,6.61,9.07,'canvas')
    for x in (6.19,9.81):m.drum(x,5.79,.36,5.86,7.64,'rubber','clip',count=3)
    # A real open seam above the filter and a pivot on either side.
    m.select('shade')
    m.b(5.99,5.68,5.61,10.01,5.95,6.12,'steel')
    m.b(6.15,3.92,5.63,9.85,4.2,6,'steel')
    for x in (6.19,9.81):
        m.b(x-.159,4.01,5.64,x+.159,5.94,5.97,'hood')
        m.fasten(x,5.79,5.49,.182,'chrome')
    m.seam(6.32,4.19,5.76,9.68,5.7,5.87,'glass')
    m.b(7.88,4.14,5.59,8.12,5.74,5.74,'brushed')
    m.select('stylus_hand')
    m.b(7.82,1.13,7.01,8.18,1.57,9.46,'hood',east='tape')
    m.b(7.76,1.08,9.36,8.24,1.6,9.73,'brass')
    m.b(7.86,1.19,9.71,8.14,1.49,10.49,'nickel')
    m.b(7.946,1.26,10.47,8.054,1.41,10.91,'copper')
    m.select('touch')
    m.b(7.889,1.22,10.78,8.111,1.45,11.02,'led',shine=True)

def detachment(m):
    jacket(m,'feed','belt','canvas',False)
    m.select('coat_feed')
    m.seam(6.31,2.25,6.12,9.69,2.83,6.54,'flight',angle=-22.5)
    for j in range(5):
        x=6.69+.67*j;y=3.08-.27*j
        m.b(x-.155,y-.41,6.009,x+.155,y+.38,6.36,'brass',angle=-22.5)
        m.b(x-.11,y+.31,6.071,x+.173,y+.52,6.32,'copper',angle=-22.5)
    m.select('muffs')
    m.seam(6.17,5.97,6.87,9.83,6.36,9.34,'canvas')
    m.seam(6.62,6.29,7.06,9.38,6.72,9.09,'canvas')
    m.seam(6.08,5.82,6.19,9.92,6.13,8.52,'belt')
    m.b(7.33,6.17,6.48,8.67,6.75,9.17,'steel',north='tape')
    for x in (6.14,9.86):
        m.b(x-.238,4.63,7.31,x+.238,6.12,8.58,'nickel')
        m.rail(x-.36,x+.36,4.64,7.92,.98,'rubber','brushed')
        m.rail(x-.45,x+.45,4.64,7.92,.59,'steel','clip')
    jacket(m,'valet','midnight','cap')
    m.select('coat_valet')
    m.b(7.7,2.07,6.33,8.15,3.32,6.56,'red')
    for x in (7.51,8.37):m.b(x-.22,2.66,6.38,x+.22,3.39,6.64,'pale',angle=22.5 if x<8 else -22.5)
    m.select('visor')
    m.seam(6.17,5.93,6.72,9.83,6.38,9.35,'midnight')
    m.seam(6.62,6.24,6.97,9.38,6.71,9.07,'cap')
    m.b(6.18,5.87,5.7,9.82,6.07,7.2,'rubber',north='brass')
    m.seam(7.42,5.91,6.28,8.58,6.91,6.88,'cap')
    # A pencil jammed behind the left ear.
    m.b(9.86,4.98,7.16,10.06,5.19,9.87,'clip',angle=-22.5,axis='x')
    m.b(9.85,5.47,9.48,10.07,5.77,9.93,'red',angle=-22.5,axis='x')
    m.select('punch')
    m.b(7.84,1.08,7.02,8.16,1.55,9.12,'brass')
    m.drum(8,1.29,.49,9.01,9.67,'rubber','bolt','label')

def switchboard(m):
    jacket(m,'arc','insulated','midnight')
    m.select('coat_arc')
    for x in (6.69,9.03):
        m.b(x-.21,1.58,6.31,x+.21,3.32,6.71,'pale',north='tape')
    m.select('ceramic')
    m.seam(6.03,5.94,6.22,9.97,6.26,9.52,'midnight')
    m.seam(6.43,6.23,6.77,9.57,6.57,9.21,'insulated')
    for x in (6.53,9.47):
        m.b(x-.25,6.36,7.56,x+.25,7.23,8.13,'brass')
        for y in (6.62,6.96):m.b(x-.41,y,7.47,x+.41,y+.14,8.21,'pale')
    m.b(7.41,6.22,6.61,8.59,6.74,8.86,'brushed',north='off')
    m.select('ceramic_live')
    m.b(7.57,6.28,6.51,8.43,6.68,6.69,'led',shine=True)
    m.select('reader')
    # The casing and needle turn together in the crook of the glove.
    m.b(7.74,.94,7.38,8.25,1.48,9.06,'rubber')
    m.b(7.12,.84,8.61,8.88,1.57,10.22,'steel')
    m.seam(7.28,1.51,8.76,8.72,1.61,10.06,'meter')
    m.b(7.21,1.36,8.61,8.79,1.69,8.88,'dark')
    m.select('reader_pin')
    m.b(7.963,1.62,9.02,8.037,1.68,9.86,'red')
    m.b(7.886,1.61,9.02,8.114,1.71,9.29,'rubber')

def break_room(m):
    m.select('thermos')
    m.can(8,8,1.05,0,1.99,'pale',cap='rubber',steps=5)
    m.can(8,8,.868,1.97,2.08,'copper',cap='dark',steps=3)
    m.b(7.52,.62,6.88,8.48,1.51,7.13,'hood',north='label')
    for y in (.39,1.31):m.b(8.87,y,7.77,9.64,y+.26,8.16,'pale')
    m.b(9.46,.39,7.82,9.75,1.57,8.11,'pale')
    m.select('note')
    m.seam(6.94,1.13,7.61,9.07,1.22,10.63,'check')
    m.b(7.33,.89,10.17,8.66,1.34,10.64,'chrome')
    m.select('receipt')
    m.seam(7.34,1.19,7.08,8.66,1.27,10.63,'check')
    m.b(7.28,.97,9.62,8.71,1.41,10.27,'green')

def workwear():
    sheet()
    m=Cut('turbo',1)
    for f in (glasses,aviator,bench,detachment,switchboard,break_room):f(m)
    m.finish()

if __name__=='__main__':workwear()
