"""Two workshops. Draw fresh machine skins, glass, crew art, doodles and labels.
All illustrations are pixel constructions. The user supplied character references
are interpreted in block scale, never distributed as embedded photographs."""
from math import cos,sin,pi,hypot
from pixels import Sprite,grain,shift,mix
from iron_captions import text,width
from iron_alloy import brand
from make_power import ART

NIGHT=0x101928
SEA=0x365568
FERRO=0x708698
MILK=0xe7eeed
BLACK=0x12141c
BOLT=0xE2F8FF
WET=0x24586E
RUST=0xB45E41
ORANGE=0xf68430
LEMON=0xffc42f
DENIM=0x2a5b88
AQUA=0x50FDE4
MOSS=0x0F7872
PLUM=0x4f365d
INK=0x351e3d
MAG=0xAC4780
PURPLE=0x9878B4
PARCH=0xfbe9bc
RUBY=0xc22935
FOG=0xaabbc5
AMBER=0xFFB05B
ICE=0xB3F9FF
MINT=0xb5ff5a
BRASS=0xC79759

ALLOY={
    'midnight':NIGHT,'jet':BLACK,'slate':SEA,'riveted':FERRO,'alumin':0xADC3CC,'glaze':MILK,
    'redfin':0xc9362c,'lemon':LEMON,'steelblue':0x53758E,'gold':0xca8040,
    'peach':0xe1b78c,'china':PARCH,'ink':INK,'violet':PLUM,'velvet':PURPLE,
    'cherise':MAG,'aqua':AQUA,'amber':AMBER,'mint':MINT,'jade':MOSS,
    'mercury':0x829bad,'copper':0xce7346,'chrome':0xe4f6fd,'ocean':0x183f5e}
EXTRA="""jet_wing exhaust gplate bullet tube_g tube_i clean
        smelt pulse spark pressure visor turbine arc
        warning hands scale tap_hot slot grille juice
        banana logo blueprint ghost platy target hat eyes
        delivery janitor salt chef hero bend
        prism spring circuit generator blink""".split()
KEYS=[*ALLOY,*EXTRA]
assert len(KEYS)==len(set(KEYS))<=64

# Optional small notes on surfaces that people only see on a second look.
NOTES={
    'gatehouse':('ВХОД','Я ЖЕ САМ','ЗАКРЫЛ!'),
    'linkage':('ПЛАН А','/ПЛАН Б','И ГДЕ В?'),
    'intake':('ВЕТЕР','НЕ СЮДА!'),
    'whistle':('ГРОМЧЕ','*СОСЕДЕЙ'),
    'hatch':('ТОЛКНИ','/ТЯНИ','ОЙ...'),
    'tilt':('ГОРИЗОНТ','*ПРИМЕРНО'),
    'turbo':('ВЕЧНЫЙ','*ГАРАНТИЯ','*ДО СРЕДЫ'),
    'mirror':('ЭТО ТЫ','*И Я'),
    'safe':('КОД','/1234','НЕ ПОМНЮ'),
    'backup':('ЗАПАС','НА ВСЯКИЙ','*МЕНЯ'),
    'bleed':('ТЕЧЬ','*ПО ПРОЕКТУ'),
    'laser':('ЛУЧШИЙ','*ЛУЧ'),
    'echo':('УТКОНОС?','*ЭТО ЭХО'),
    'sees':('СЛЕЖУ','*ЗА СОБОЙ'),
    'lit':('СВЕТЛО!','*ТЕМНО?'),
    'press':('ПЕЧАТЬ','*ЗЛА'),
    'oops':('НЕ ХВАТАТЬ','*ПЕРЧАТКУ'),
    'hot':('НЕ ТРОГАЙ','*ТРУБКУ'),
    'feed':('БРАТУ','*НЕ ДАВАТЬ'),
    'cold':('МОРОЖЕНОЕ','*ВЫШЛО'),
    'maze':('ЭТО','КРАТКИЙ','*ПУТЬ'),
    'yes':('Я ЗНАЮ','*ЧТО ДЕЛАЮ'),
    'waste':('БЕЗ УЛИК','*ПОЧТИ'),
    'tube':('МОЙ ЛАЗ','*УВЫ МАЛ'),
    'fuse':('ФИНАЛ','*РЕПЕТИЦИЯ'),
    'honest':('ЛОВУШКА','*ЧЕСТНО'),
    'boots':('ОБУВЬ','*СНИМАТЬ!'),
    'landing':('ПЕРВЫЙ','*ЭТАЖ!'),
    'reel':('ПЕРРИ','*НЕ ЖДАЛ'),
    'wash':('ЦВЕТ','*СТОЙКИЙ'),
    'cone':('СЛЫШНО?','*А МНЕ?'),
    'dupe':('ТРЕТИЙ','*ДУБЛЬ'),
    'badge':('ПРОПУСК','*У МАМЫ'),
    'frost':('СЕВЕР','*ТАМ!'),
    'fuel':('ЖУЖЖИТ','*РАБОТАЕТ'),
    'amperes':('ТОК','*УШЁЛ'),
    'bank':('ЭНЕРГИЯ','*ЗАВТРА'),
    'panel':('Я ЭТО','*НАЖИМАЛ?'),
    'emergency':('ПУСК','*ОТМЕНА','*ОТМЕНЫ'),
    'handle':('ЛЕВАЯ','*ИЛИ НЕТ'),
    'drill':('МНЕ','*ПРОВЕРКА'),
    'lunch':('УЙДУ','НА ОБЕД','*ВЧЕРА'),
    'trick':('ТАЙНИК','/ТУТ','ТАМ!'),
    'radar':('ЛОВИТ','*СОСЕДА'),
    'latch':('РУЧКУ','*ВЕРНУТЬ!'),
    'warranty':('ВСКРЫТО','*МНОЮ'),
    'ice':('СНЕГ','*ЗАКАЗАЛ'),
    'motion':('ТИШЕ','*Я СЛУШАЮ'),
    'walk':('ОДИН ШАГ','*ЕЩЁ ШАГ'),
    'calm':('БЕЗ','*ПАНИКИ!'),
    'test':('ОПЫТ 43','*ЦЕЛ!'),
    'dial':('КУДА Я','*КРУТИЛ?'),
    'inkpot':('НАЛИТЬ','*ПОЛЧАШКИ'),
    'broom':('ВРАГОВ','*СМЕТАТЬ'),
    'wiggle':('ДЁРНИ','*НЕМНОГО'),
    'ready':('ЗАРЯЖЕН','*ПОЧТИ'),
    'paper':('СДЕЛАНО','*МНОЙ'),
    'ring':('ПОЗВОНИ','*ЗАРАНЕЕ'),
    'sand':('НЕ ТРЯСТИ','*ЗЕМЛЮ'),
    'order':('ОЧЕРЕДЬ','*ЗА МНОЙ'),
    'box':('ТРЕВОГА!','*УЧЕБНАЯ'),
    'punch':('ЗАХВАТ','*ЗАНЯТО'),
}
assert len(NOTES)<=64


def line(p,pts,c,bold=False):
    for (x,y),(X,Y) in zip(pts,pts[1:]):
        p.line(x,y,X,Y,c)
        if bold:p.line(x,y+1,X,Y+1,c)


def bolts(p):
    for x in (4,59):
        for y in (4,59):p.screw(x,y,0xe5f2f8)


def metal(key,base):
    p=Sprite(64,64)
    for j in range(64):
        for i in range(64):
            value=(31-j)*.23+grain(i,j)*.4+grain(i//7,j)*.18
            if key in ('alumin','mercury','chrome','copper','gold','riveted','steelblue'):
                # Rolled bands, sparse hammer scars. Wear lies on the edges.
                value+=9*cos((i+j*.18)*pi/30.5-1.6)+8*sin(i*pi/42.)
                if 11<i+j*.21<16:value+=12
            if min(i,j)<2:value+=13
            if max(i,j)>62:value-=17
            p.dot(i,j,shift(base,value))
    if key=='riveted':
        for y in (5,59):
            p.rect(0,y-1,64,1,0x8299a5)
            p.rect(0,y,64,1,0x384858)
            for x in range(5,64,13):p.screw(x,y+2,FOG)
    return p


def gauge(p,key):
    for r,col in ((31,NIGHT),(30,FOG),(27,SEA),(25,BLACK),(23,0xFAECCA)):
        p.disk(31.5,31.5,r,col,r>24)
    for i in range(19):
        theta=(i-9)*.157
        x,y=sin(theta),-cos(theta)
        a,b=22,16 if i%3==0 else 19
        c=RUBY if i>14 or key=='pressure' and i<3 else NIGHT
        p.line(round(32+x*a),round(33+y*a),round(32+x*b),round(33+y*b),c)
        if i%3==0:p.line(round(31+x*a),round(33+y*a),round(31+x*b),round(33+y*b),c)
    line(p,[(32,33),(15 if key=='pressure' else 43,19)],RUBY,True)
    p.disk(32,33,3,NIGHT,True);p.disk(32,33,1,FOG)
    text(p,'АТМ' if key=='pressure' else 'ТОК',40,NIGHT)


def glass(col,key):
    p=Sprite(64,64)
    for y in range(64):
        for x in range(64):
            tint=(.11+.31*cos((x-21)*pi/45)+(.18 if (x+y)%48<5 else 0))
            c=mix(0x0b2433,col,.38+tint)
            if y>=27+int(2*sin(x/9)):
                c=mix(c,col,.72 if y<55 else .46)
            if x<4 or x>59:c=mix(c,INK,.43)
            if 9<=x<=12 and 5<y<52 or x==49:c=mix(c,0xf6ffff,.80)
            p.dot(x,y,c)
    for a,b,r in ((30,17,5),(21,34,2),(39,7,3),(37,46,3),(28,54,1)):
        p.disk(a,b,r,0xD7FFF6,True)
        p.disk(a,b,r-1,shift(col,-37))
    for j in range(11,57,6):p.rect(48,j,8 if j%12==11 else 4,1,PARCH)
    return p


def cabin(p,n,key):
    # Small enamel-parade portraits from the visitor-supplied crew sheets.
    p.plate(1,1,62,62,0x162C3C,6)
    p.plate(4,4,56,56,0x456880,6)
    p.rect(6,7,52,48,NIGHT,5)
    for x in range(9,53,5):p.rect(x,10,1,41,0x3e5363)
    p.rect(14,13,36,39,LEMON,10)
    p.rect(15,35,34,18,DENIM,4)
    for x in (15,43):p.rect(x,32,5,12,0x4685ab)
    p.plate(23,39,18,12,0x39648b,2)
    brand(p,32,45,5)
    p.rect(11,23,42,5,BLACK)
    for x in ((32,) if n==1 else (23,41)):
        r=12 if n==1 else 9
        for d,c in ((r,NIGHT),(r-1,FOG),(r-3,0xffffee),(r//2-1,0x784226),(r//2-2,BLACK)):
            p.disk(x+(2 if d<5 else 0),25,d,c,d==r-1)
        p.disk(x,23,1,BOLT)
        if key=='salt':
            p.rect(x-r+2,21,2*r-4,9,0x215165,2)
            line(p,[(x-r+3,27),(x+1,22)],ICE)
    line(p,[(26,35),(31,37),(37,34)],NIGHT,True)
    if key=='chef':
        for x in (21,31,43):p.disk(x,11,7,MILK)
        p.rect(14,12,35,6,0xc0cfcb,2);p.rect(15,15,32,1,BOLT)
    elif key in ('delivery','janitor'):
        p.plate(13,9,38,10,RUBY if key=='delivery' else 0x4c8058,4)
        p.plate(23,16,31,4,0x7d2223 if key=='delivery' else 0x3d5a39,1)
    else:
        for i in range(-2,3):p.line(32+i,15,32+4*i,9,NIGHT)
    for x in (12,51):
        p.disk(x,50,5,BLACK);p.rect(x-4,44,4,7,BLACK,1)
    p.plate(3,53,58,8,SEA,1);p.stripes(18,55,28,4,LEMON,6);bolts(p)


def hat(p,x,y,s):
    p.rect(x-9*s,y-9*s,17*s,10*s,BLACK,2*s)
    p.rect(x-8*s,y-8*s,15*s,7*s,0x733638,2*s)
    p.rect(x-9*s,y-4*s,17*s,3*s,0x221726)
    p.rect(x-14*s,y-s,28*s,3*s,BLACK,s)
    p.rect(x-13*s,y,26*s,s,0x854044)


def agent(p,target):
    p.plate(0,0,64,64,0x654573,4)
    p.plate(3,3,58,58,PARCH,3)
    for x in (9,54):p.screw(x,7)
    p.rect(19,22,28,28,0x117d80,4)
    p.rect(22,23,23,24,0x2abfb2,3)
    for x in (25,40):
        p.disk(x,27,6,MILK)
        p.disk(x+1,27,3,BLACK)
        p.rect(x-7,20,14,6,0x157c7b)
    p.rect(11,35,33,9,0xfa8627,4)
    line(p,[(15,40),(37,40),(41,38)],0xb4421b,True)
    hat(p,33,21,1)
    text(p,'ГДЕ ПЕРРИ?' if not target else 'КТО ОПЯТЬ?',50,INK)
    if target:
        for i in range(4):p.line(10+i,46,48+i,10,RUBY)


def overlay(key):
    if key in ALLOY:return metal(key,ALLOY[key])
    if key in ('tube_g','tube_i','juice','prism'):
        return glass({'tube_g':ICE,'tube_i':AQUA,'juice':MINT,'prism':0xFF75AE}[key],key)
    p=Sprite(64,64,NIGHT)
    if key in ('pressure','scale'):gauge(p,key)
    elif key in ('delivery','chef','janitor','salt','hero'):cabin(p,1 if key in ('salt','hero','delivery') else 2,key)
    elif key in ('platy','target'):agent(p,key=='target')
    elif key=='hat':
        p.plate(0,0,64,64,0x98d8c6,4)
        hat(p,32,32,2)
        text(p,'ОН ЗДЕСЬ',44,INK)
    elif key=='eyes':
        p.plate(0,0,64,64,0x173b4a,4)
        for x in (17,47):
            p.disk(x,32,14,FOG,True);p.disk(x,32,11,PARCH)
            p.disk(x-3,32,7,0x9b4428);p.disk(x-3,32,4,BLACK)
            p.disk(x-4,30,1,MILK)
            p.rect(x-10,23,20,5,LEMON,1)
        p.stripes(3,52,58,6,LEMON,6)
    elif key in ('logo','gplate'):
        p=metal('alumin',0x839caa if key=='logo' else 0xb5c6cf)
        brand(p,32,32,26,NIGHT,0xd4e7e8)
        bolts(p)
    elif key in ('warning','hands','jet_wing','bullet'):
        p=metal('alumin',0x6a899a)
        if key=='jet_wing':
            for j in range(64):
                x=int(j*.65)
                p.rect(x,j,22,1,0xab2822)
                p.rect(x+2,j,2,1,PARCH)
                p.rect(x+15,j,4,1,0xdb4b3b)
        elif key=='bullet':
            p.stripes(0,6,64,12,LEMON,10)
            p.stripes(0,45,64,12,LEMON,10)
            text(p,'ОСТОРОЖНО',28,BOLT)
        elif key=='warning':
            p.stripes(0,0,64,64,0xf4af26,13)
            for y in (2,60):p.rect(0,y,64,2,FOG)
        else:
            p.plate(3,3,58,58,NIGHT,4)
            for x in (19,26,33,40):p.rect(x,12+abs(30-x)//2,6,22,MILK,1)
            p.rect(19,26,27,21,MILK,4)
            p.rect(12,28,11,13,MILK,3)
            for i in range(3):p.line(5+i,52,54+i,7,RUBY)
        bolts(p)
    elif key in ('exhaust','grille','slot','clean','blink','turbine'):
        p=metal('slate',SEA)
        if key=='exhaust':
            p.plate(3,3,58,58,FOG,4);p.rect(7,7,50,50,NIGHT,3)
            for i in range(7):
                p.plate(8,9+i*7,48,5,0x68828d,2)
                p.rect(11,10+i*7,42,1,0xc4e4e6)
        elif key=='clean':
            p.plate(2,2,60,60,0xaabdc7,8)
            p.plate(6,6,52,52,0x627b8c,7)
            p.plate(9,9,46,46,0x95afb9,6)
            for x in (15,38):
                p.plate(x,15,11,32,0x455b67,4)
                p.plate(x+1,16,9,28,0x7794a2,4)
            p.stripes(23,49,18,4,LEMON)
        elif key=='slot':
            for x in range(4,62,9):p.plate(x,2,7,60,0x546978,2)
            p.rect(17,21,30,22,NIGHT,4);p.plate(19,23,26,18,0xc47642,3)
            p.rect(22,26,20,12,0x152a32,3)
            p.rect(26,30,12,4,ICE)
        elif key=='blink':
            for r,c in ((31,BLACK),(30,FOG),(25,WET),(22,NIGHT),(17,0xAB3D22),(12,0xED6F34),(8,0xFEC65D),(4,BOLT)):
                p.disk(32,32,r,c,True)
            p.disk(23,20,3,MILK)
        else:
            for a,c in ((30,NIGHT),(29,FOG),(26,DENIM),(24,BLACK)):p.disk(31.5,31.5,a,c,True)
            for j in range(8):
                a=j*pi*.25
                def pos(t,r):return (32+round(cos(t)*r),32+round(sin(t)*r))
                for i in range(5):
                    p.line(*pos(a+i*.11,22),*pos(a+.53,4),shift(0xcedce8 if key=='grille' else 0xd98036,-12*i))
            p.disk(32,32,6,FERRO,True);p.disk(32,32,3,BLACK)
        bolts(p)
    elif key in ('spark','smelt','spring','circuit','pulse','arc','generator','tap_hot','bend'):
        base=INK if key in ('spring','arc','spark','circuit') else NIGHT
        p.plate(0,0,64,64,PLUM if base==INK else SEA,3)
        p.rect(3,3,58,58,base,3)
        for j in range(8,59,8):
            p.rect(6,j,52,1,shift(base,17));p.rect(j,6,1,52,shift(base,17))
        if key in ('circuit','bend'):
            for j in range(4):
                t=11+10*j
                line(p,[(2,t),(15,t),(30,t+10),(62,t+10)],AMBER,True)
                p.disk(16,t,4,0xa55d32,True);p.disk(16,t,2,PARCH)
                p.disk(43,t+10,4,MOSS,True);p.disk(43,t+10,2,AQUA)
        elif key in ('tap_hot','spring','generator'):
            for x in range(8,58,10):
                p.plate(x,7,9,50,RUST,1);p.rect(x+1,19,6,9,AMBER)
                p.rect(x+1,21,6,2,PARCH);p.rect(x+1,51,6,4,PLUM)
            if key=='tap_hot':p.stripes(6,29,52,8,ORANGE)
        else:
            c=RUBY if key=='smelt' else MINT if key=='spark' else AQUA
            if key in ('smelt','arc'):
                trace=[(5,33),(15,29),(25,41),(32,13),(36,52),(44,27),(52,36),(60,35)]
            else:trace=[(x,round(33+(10 if key=='pulse' else 17)*sin(x*.28))) for x in range(5,60,2)]
            for j in (-2,2):line(p,[(x,y+j) for x,y in trace],mix(c,base,.55),True)
            line(p,trace,c,True)
            for x in (11,18,24):p.rect(x,51,4,3,c)
        bolts(p)
    elif key in ('blueprint','visor','ghost','banana'):
        p.plate(0,0,64,64,PLUM if key=='ghost' else SEA,4)
        p.rect(3,4,58,56,INK if key=='ghost' else 0x133146,2)
        for i in range(7,61,8):p.rect(i,5,1,54,0x235065);p.rect(4,i,56,1,0x235065)
        if key=='banana':
            for i in range(10):
                line(p,[(12,25+i),(16,33+i),(24,38+i),(35,40+i),(46,36+i),(53,30+i),(48,42+i),(40,47+i),(27,47+i),(15,40+i),(9,30+i)],shift(LEMON,-i*3))
            p.rect(8,22,6,6,RUST,2);p.rect(50,27,5,5,RUST,1);text(p,'ЗАПАС',10,PARCH)
        elif key=='ghost':
            line(p,[(16,47),(17,26),(44,26),(45,47),(16,47),(10,41),(11,19),(38,19),(44,26)],AQUA,True)
            hat(p,31,20,1);p.rect(21,31,18,6,MILK,1);p.rect(24,33,3,4,NIGHT);p.rect(32,33,3,4,NIGHT)
        elif key=='visor':
            p.plate(8,19,48,26,FOG,6)
            p.rect(10,21,44,21,NIGHT,6)
            line(p,[(15,37),(31,24),(41,24),(25,37)],ICE,True)
            line(p,[(29,37),(45,24),(48,24),(32,37)],AQUA,True)
        else:
            line(p,[(11,35),(19,26),(40,26),(49,20),(46,30),(51,33),(42,39),(20,39),(11,35)],ICE,True)
            p.disk(27,32,4,0x2d99b3,True);p.disk(27,32,2,BOLT)
            for i in (0,5,10):p.rect(12+i*3,45,11,1,ICE)
            text(p,'ЧЕРТЁЖ',9,AQUA)
        bolts(p)
    else:raise KeyError(key)
    return p


def message(k,i):
    rows=NOTES[k]
    # The paper has a cropped tall or wide island according to the number of lines.
    h=len(rows)*10+8;y=32-h//2
    p=Sprite(64,64,PARCH if i%4!=3 else 0xf6d1be)
    for j in range(y,y+h):
        for x in range(64):
            p.dot(x,j,shift(p.p[j][x],(grain(x,j)+grain(x//5,j//3))*.45))
    for j,line0 in enumerate(rows):
        t=line0.lstrip('/*');assert width(t)<63,(k,t,width(t))
        ty=y+5+j*10
        text(p,t,ty,RUBY if '*' in line0 else 0x3e3348)
        if line0.startswith('/'):
            p.line(5,ty+6,56,ty,RUBY)
            p.line(13,ty+6,58,ty+2,RUBY)
    p.rect(0,y,64,1,0xc3a475);p.rect(0,y+h-1,64,1,0xc3a475)
    p.disk(31 if i%2 else 43,y+1,1,RUBY)
    return p


def uv(k,cut=None):
    if k in NOTES:
        i=list(NOTES).index(k);h=len(NOTES[k])*10+8
        cut=cut or (0,(32-h//2)/64,1,(32+h//2)/64)
        name='scrap'
    else:
        i=KEYS.index(k);name='factory'
    a,b,c,d=cut or (0,0,1,1)
    x,y=2*(i%8),2*(i//8)
    return dict(texture='#'+name,uv=[round(n,5) for n in (x+.023+1.954*a,y+.023+1.954*b,x+.023+1.954*c,y+.023+1.954*d)])


def draw(root):
    assert not set(NOTES).intersection(KEYS)
    for keys,src,tag in [(KEYS,lambda k,i:overlay(k),'factory'),(NOTES,message,'scrap')]:
        atlas=Sprite(512,512,NIGHT)
        for j,k in enumerate(keys):atlas.paste(src(k,j),64*(j%8),64*(j//8))
        atlas.png(root/('textures/block/power/field_'+tag+'.png'))


if __name__=='__main__':draw(ART)
