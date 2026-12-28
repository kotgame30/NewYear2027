"""Three workshops. Enamel, spun duralumin and home-wound coils under the same light.
All texels, including the little Cyrillic labels, are authored here. No font files."""
from math import hypot, sin, cos, radians, atan2, pi
from pixels import Sprite, grain, shift, mix
from iron_alloy import brand
from iron_captions import LETTERS, width
from make_power import ART

SERIES=('standard','despicable','phineas')
SLOTS="""case rim hood pale dark rubber clip foot
chrome chrome_y brushed band brass copper nickel steel
tape wire red blue green glass tube light
port mesh ribs label vent hole bolt latch
led on low off lens scale scope drum
strip blackline white line rotor vial fuse crank
trace pad wafer shoe sun pilot sight chamber
hook collar cross boot pulse dial blink paper""".split()
assert len(SLOTS)==len(set(SLOTS))==64
SWATCHES=[
    (0x4c7f78,0xa7beb3,0x354e53,0xe6d6ac,0x202c2e,0x2c2320,0x984338,0x354643),
    (0x829eaa,0xd7e9ec,0x344c61,0xe1e9e9,0x192132,0x111921,0xf5b308,0x243546),
    (0x705179,0xc3a3b2,0x422f5d,0xf1cd95,0x322446,0x221b36,0x44cfc1,0x674253)]
INK=(0x182c31,0x141d2a,0x382746)
RED=(0xb13327,0xd14822,0xc62144)
AQUA=(0x7affab,0x69e4ff,0xaafa62)
SUPPORT=[0xbcc9c8,0xcfe0e5,0xa5abb1,0x424957,0xc99445,0xae6138,0xd8d1c5,0x535f6c,
         0xe9a837,0x36434a,0xc4402d,0x2b65a0,0x4b9471,0x5698b1,0xc6f5f4,0xffc448]

def letters(p,x,y,t,c,slant=0):
    for j,ch in enumerate(t):
        for v,row in enumerate(LETTERS[ch]):
            for u in range(5):
                if row & (16>>u):
                    p.dot(x+u+((6-v)//3 if slant else 0)-(2 if ch in '.,!' else 0),
                          y+v+(int(j%7==3) if slant else 0),c)
        x+=4 if ch==' ' else 3 if ch in '.,!' else 6

def middle(p,y,t,c,pen=False):
    x=(p.w-width(t))//2
    assert x>0,t
    letters(p,x,y,t,c,pen)

def angle(p,x,y,a,r,R,col):
    c,s=sin(radians(a)),cos(radians(a))
    p.line(round(x+c*r),round(y-s*r),round(x+c*R),round(y-s*R),col)

def hammer(x,y):
    # A shallow hammered coating, occasional round pits in the enamel.
    rad=9
    for i in range(x//6-1,x//6+2):
        for j in range(y//6-1,y//6+2):
            rad=min(rad,hypot(x-6*i-grain(i,j)*.32-3,y-6*j-grain(i+17,j)*.32-3))
    return max(-10,min(11,(rad-2.25)*4))+grain(x,y)*.4

def base(i,k):
    idx=SLOTS.index(k)
    a=SWATCHES[i];ink=INK[i]
    p=Sprite(32,32,ink)
    if idx<24:
        c=(*a,*SUPPORT)[idx]
        for y in range(32):
            for x in range(32):
                u=y if k in ('chrome','band','copper','glass') else x
                f=grain(x,y)*.43+grain(x//3,y//3)*.26
                if k in ('case','hood','rim','pale','foot','clip'):
                    if i==0:f+=hammer(x,y)+7-y*.41
                    if i==1:f+=grain(x//12,y)*.44+13-y*.86-(8 if y==19 else 0)
                    if i==2:f+=13-y*.78+(8 if y<3 else 0)+(3 if x%13==0 else 0)
                if k in ('chrome','chrome_y','glass','tube'):
                    f+=(-5,12,23,46,57,36,23,13,-21,-46,-26,-12,-8,2,16,-14)[u//2]
                    if u in (2,25):f+=19
                if k in ('glass','tube'):
                    f+=(14 if (x+y)%23<3 else 0)
                    c=(0x295449,0x347284,0x4a9b97)[i] if k=='glass' else (0xefa743,0x8feaff,0x88fa71)[i]
                if k in ('nickel','brass','copper','steel','brushed'):
                    f+=grain(0,y)*.7+14-y*.85+5*sin(x*.32)
                if k in ('wire','rubber'):f+=5 if (x+y)%5==0 else -2
                if k=='tape':c=a[6] if ((x+y)//8)%2 else a[4]
                if k=='band':f+=(14,-17,-5,2)[y%4]
                p.dot(x,y,shift(c,f))
        return p
    if k in ('port','bolt','hook','hole','crank','cross','rotor','latch','collar','boot','sight'):
        p.plate(0,0,32,32,a[4])
        for r,c in [(15,0x0d1520),(14,0x889397),(12,0xcfd4ca),(10,a[4]),(9,0x0e1720)]:
            p.disk(16,16,r,c,True)
        if k in ('bolt','latch','hook','cross'):
            p.plate(7,7,19,19,0xafb6b3 if k!='hook' else 0xcc8544,5)
            if k=='latch':p.plate(12,9,8,15,0x3e3134,2)
            else:
                p.line(11,10,22,21,ink);p.line(10,10,22,22,ink)
                if k=='cross':p.line(10,22,22,10,ink)
        if k=='port':
            for j in (-1,1):
                p.disk(16+j*4,16,3,0xb47c44,True);p.disk(16+j*4,16,1,ink)
            p.rect(15,9,3,4,a[6])
        if k=='crank' or k=='rotor':
            for j in range(8):
                angle(p,16,16,j*45,2,10,0x9ca5ab)
            p.disk(16,16,5,a[6],True);p.disk(16,16,2,a[2],True)
        if k=='boot':
            for r in range(10,1,-2):p.disk(16,16,r,shift(a[4],r*2),True)
        if k=='sight':
            for j in range(4):angle(p,16,16,90*j,3,9,0xfbea9c)
            p.disk(16,16,1,0xff4520)
        return p
    if k in ('mesh','vent','ribs','shoe','white','strip','blackline','line','label'):
        p.plate(0,0,32,32,a[2] if k not in ('shoe','white') else a[3])
        if k in ('mesh','vent'):
            p.rect(2,2,28,28,ink,2)
            if k=='mesh':
                for y in range(3,29,4):
                    for x in range(3+y%3,29,4):
                        p.rect(x,y,2,2,0x060b11);p.rect(x,y+2,2,1,a[2])
            else:
                for y in range(4,27,5):
                    p.plate(3,y,26,4,a[0],1);p.rect(4,y+3,24,1,0x12171e)
        if k in ('strip','ribs','shoe','white'):
            for x in range(3,31,5):
                p.plate(x,2,3,28,a[5] if k=='ribs' else a[1] if k=='strip' else a[3])
        if k in ('blackline','line'):
            for y in (5,22):p.rect(0,y,32,5,a[5] if k=='blackline' else a[6])
        if k=='label':
            p.plate(0,0,32,32,a[4])
            if i==1:brand(p,16,16,15,0xe2edef)
            if i==2:
                p.line(4,12,28,13,0x1e1321);p.plate(10,7,13,6,0x562539,2)
                p.plate(6,15,19,5,0x32b3ad,1);p.plate(12,20,16,4,0xffb03f,1)
                for x in (11,18):p.dot(x,16,0xffffff)
            if i==0:
                for j in range(6):
                    angle(p,16,16,60*j,0,14,0xe6eeee)
                    for w in (-1,1):
                        angle(p,16,16,60*j+w*10,8,12,0xc1ebed)
                p.disk(16,16,4,0xb3352b)
        return p
    if k in ('on','low','off','led','lens','pilot','blink','sun'):
        c=dict(on=AQUA[i],low=0xff4a21,off=0x5c5b53,led=0xffc22d,lens=0x4288ac,
               pilot=0xff5922,blink=0xeafdfa,sun=0x406591)[k]
        p.plate(0,0,32,32,a[4])
        for r,col in ((15,0x191c25),(14,0x9eaba9),(12,0x373134),(11,shift(c,-51)),(9,c)):
            p.disk(16,16,r,col,True)
        if k in ('on','low','pilot','blink','led'):
            for x in range(9,25,4):p.rect(x,12,1,9,shift(c,42))
            p.rect(12,12,9,7,mix(c,0xfff9cd,.76),3)
        if k=='lens':
            p.disk(16,16,7,0x0a3643);p.disk(16,16,4,0x10222a);p.rect(19,20,4,2,0x61b9e8)
        p.rect(10,9,6,3,0xe6fffb,1);p.rect(9,12,2,3,0xb5e1ef)
        return p
    if k in ('scale','dial','drum','fuse','vial','chamber'):
        p.plate(0,0,32,32,a[3] if k in ('dial','scale') else a[4])
        if k in ('scale','dial'):
            for j in range(-70,71,7):
                angle(p,16,25,j,15 if j%35 else 11,18,RED[i] if j>=42 else ink)
            if k=='dial':angle(p,16,25,28,0,15,0xc73520)
            p.disk(16,25,2,ink)
            middle(p,15,"А" if i==0 else "Ф" if i==2 else "А",ink)
            p.screw(3,28);p.screw(29,28)
        else:
            for j in range(0,31,4):
                p.rect(1,j,30,2,0x915530 if k=='drum' else 0x343b52)
                p.rect(1,j,30,1,0xda8b43 if k=='drum' else 0x587488)
            if k!='drum':
                c=0xff8a30 if k=='fuse' else AQUA[i]
                p.plate(5,2,22,28,0x367184,4);p.rect(8,5,16,22,mix(c,ink,.44),4)
                p.rect(9,12,14,15,c,2);p.rect(9,12,14,2,mix(c,0xffffff,.7))
                for x in [9,20]:p.rect(x,5,2,19,0xc5faff)
                for j in range(3):p.disk(13+j*2,22-j*6,1,0xffffbf)
        return p
    if k in ('scope','pulse','pad','wafer','trace'):
        c=AQUA[i];p.plate(0,0,32,32,0x102b32 if i!=2 else 0x372248)
        if k in ('scope','pulse'):
            for u in range(4,32,4):
                p.line(2,u,29,u,0x28514a);p.line(u,2,u,29,0x28514a)
            for x in range(2,30):
                def graph(t):return round(16+6*sin(t*.4)+4*sin(t*.7)) if k=='scope' else 18 if t%12>4 else 9
                p.line(x,graph(x),x+1,graph(x+1),c)
            p.rect(6,3,16,1,0x91bbc2)
        else:
            p.plate(0,0,32,32,(0x285748,0x21536c,0x61165a)[i])
            for o in range(4,31,6):
                p.line(1,o,6,o,0xc99c52);p.line(6,o,10,o-4,0xe2b766);p.line(10,o-4,23,o-4,0xda9944)
                p.disk(4,o,1,0xf5d461);p.rect(28,o,4,2,0xffe68d)
            p.plate(10,9,12,12,ink,2);p.disk(12,11,1,0xdce9e7)
            for j in range(9,23,3):
                p.rect(j,7,2,3,0xadb5b1);p.rect(j,21,2,3,0xadb5b1)
        return p
    assert k=='paper',k
    p.plate(0,0,32,32,0xe9d9ad)
    for y in (6,11,16,21,26):p.rect(2,y,28,1,0xa3bcba)
    return p

# Designation / institute pencil note / inventor's independent observations.
# Each label is recessed on its own appliance. Not all are on the front.
CARDS="""generator Г-1|В смену без чайника|Ток пошёл/куда не сказал
turbo ГТ-2|Резерв диспетчера|Педаль газа/у соседа
crank ДР-3|Смена сдала 14 об.|Крутить до/озарения
battery АК-7|Снято с лунохода|Прятал заряд/сам нашёл
bank БА-4|Секции 1-3 списаны|Не кормить/молнией
cell БП-6|Запас вахты|Мой карман/ещё меньше
wind ВЭ-8|Штиль в журнал|Сдуло смету
solar СФ-2|Снег снять мягко|Ночью/притворяется
meter Э-36|Ноль проверен|Деления/приблизительны
lamp ПР-5|Лампа до января|Ослепляет/и автора
inlet ВП-6|Сначала разъём|Второй вход/это выход
distributor ЩР-2|Ключ у мастера|Средний знал/слишком много
cable Ж-3|Линия обхода|Тот самый провод
call К-4|Проба по средам|Срочно/репетировать
patrol РИ-1|Вахта 31.12|Сегодня/без утконоса
beam ЛД-7|Зайцев не считать|Здесь кончается/невидимость
watch ДМ-5|Кота не трогать|Я тоже/иногда шевелюсь
geophone СД-4|Лифт не писать|Сосед сверху/снова танцует
trip КД-3|Пружина заедает|Я же запирал
bell ЗД-2|После двух тише|Один звонок/маме
horn РУ-6|Отбой на посту|Потише/я злодействую
lens ВН-1|Протёрто в 23.50|Улыбнись/это улика
periscope ПН-3|Поворот ограничен|Лево у меня/с другой стороны
viewer ВК-6|Канал 2 на крыше|Отменить/крупный план
decoy_lens МК-1|Образец пустой|Глаз нарисован/не моргать
dispatch ПРД-8|Ключ у радиста|Мама, я в эфире
moth ПШ-3|Помеха штатная|Тишина/в эфире я
sequencer РШ-9|Пятый ход лишний|Шаг до провала
snare ПЗ-9|Петлю расправить|Ногу сюда
sentry МС-2|Снег просеять|Град в декабре
diffuser АР-2|Стекло не греть|С запахом/поражения
last_seal АС-0|Пульт под пломбой|Это не учебная/кнопка
fabricator ПС-2|Жало залужено|Мостик между/всеми ножками
charger ЗУ-8|Щётки притёрты|Полярность/дело вкуса
shredder РБ-3|Скобы извлечь|Мемуары/том второй
notices ДС-3|Рапорт под стекло|Список тех/кто не верил
lancer ОТ-1|Прицел сверен|А здесь прицел/для прицела
ratchet ОТ-2|По два за раз|Второй выстрел/на всякий случай
squall ОТ-3|Беречь ведомости|План улетел
dummy МУ-4|Патронов не давать|Почти попал
torchjet ОТ-5|Рукавицы в шкафу|Свечи задуть/я просил иначе
railgun ОТ-6|Шины протянуты|Кто взял/седьмую катушку?
hatch Д-6|Петли смазаны|Стучать ногой
lock З-4|Пропуск дежурного|Ключ под ковриком
shutter ГЗ-5|Двойной прижим|Гараж/в другом конце
remote ВУ-4|Линия затвора|Слева было/справа
secret СД-2|Панель по месту|Здесь просто/стена
escape АВ-7|Открывать изнутри|Запасной вход/для ухода
shove ТБ-2|Не облокачиваться|В сторону/мечты
cut_gate ОР-1|Кисти за черту|Одну минуточку
tines ГР-1|Сапоги списаны|Коврик для ног
drop_floor НП-4|Не складировать|Минус один этаж
paint_jet КФ-3|Сушить на воздухе|Я тебя/раскрасил
core ЦУ-01|Вахта до утра|План А/был лучше
vault СМ-09|Ключ в конверте|Здесь нет/запасного ключа
mechanical_seal ПМ-1|Подпись мастера|Честное слово
brace ПК-3|Отмечено мелом|Держится!
pennant БАХ!|БУМ!|ПУФ!
fresnel Т|Т|Т
emergency Т|Т|Т
reflector Т|Т|Т
analyser Т|Т|Т
raster Т|Т|Т
postmap Т|Т|Т"""
CARDS={k:tuple(v.split('|')) for k,v in (l.split(' ',1) for l in CARDS.splitlines())}
assert len(CARDS)<=64

def label(k,i):
    number,remark,claim=CARDS[k]
    if k in ('fresnel','emergency','reflector'):
        p=Sprite(128,64,0x293d48)
        bright=k!='reflector'
        core=0xff4a21 if k=='emergency' else (0xffdf8f,0x95edff,0xd4ff71)[i] if bright else 0x456479
        rim=0x822015 if k=='emergency' else 0x213246
        for y in range(64):
            for x in range(128):
                dx,dy=(x//2-31.5),y-31.5
                r=hypot(dx,dy)
                if r>31:continue
                q=1-.39*min(1,r/29)
                q+=((r if i!=1 else y)%4)/14
                if i==2 and (x//2+y)%7<2:q-=.21
                colour=mix(rim,core,min(1,q))
                if bright and r<10:colour=mix(colour,0xfffcdb,(10-r)*.1)
                if 12<r<30 and -137<atan2(dy,dx)*180/pi<-114:colour=mix(colour,0xe7fbff,.5)
                p.dot(x,y,colour)
        return p
    if k in ('raster','postmap'):
        ink=(0x96edab,0x93e0fb,0xd4fa85)[i]
        bg=(0x092e29,0x09233b,0x2a233c)[i]
        dull=mix(bg,ink,.56)
        grid=mix(bg,ink,.16)
        p=Sprite(128,64,bg)
        for x in range(4,126,8):p.rect(x,4,1,56,grid)
        for y in range(4,63,8):p.rect(4,y,120,1,grid)
        for a,b in ((1,1),(1,-1),(-1,1),(-1,-1)):
            x=64-55*a;y=32-23*b
            p.line(x,y,x+10*a,y,dull);p.line(x,y,x,y+7*b,dull)
        if k=='postmap':
            # Only a circuit schematic, independent of player tracking.
            for j in range(3):
                x=29+34*j
                p.rect(x-11,20,23,22,dull,4)
                p.rect(x-9,22,19,18,bg,2)
                if i==0:letters(p,x-5,28,'0'+str(j+1),ink)
                if i==1:
                    p.disk(x,31,8,dull);p.disk(x,31,6,bg)
                    p.disk(x-(j-1)*3,31,3,ink)
                if i==2:
                    p.line(x-6,32,x,25,ink);p.line(x,25,x+6,32,ink)
                    p.rect(x-4,32,9,5,ink);p.rect(x-1,33,3,4,bg)
                if j<2:p.rect(x+11,31,13,2,ink)
                p.rect(x-1,41,2,6,dull)
            p.rect(28,47,70,2,dull)
            letters(p,51,9,('ПОСТ','ГРЮ','ПЛАН')[i],ink)
        elif i==0:
            # Factory test card, 4:3 circles compensated for the panel.
            for y in range(8,53):
                for x in range(26,104):
                    r=hypot((x-64)*.7,y-31)
                    if 19<r<21 or 17.5<r<18:p.dot(x,y,ink)
            for x in range(45,83,4):p.rect(x,17,2,28,dull)
            p.rect(36,24,57,14,bg)
            letters(p,40,28,'МОРОЗ  04',ink)
            for j in range(8):p.rect(31+j*8,49,8,6,mix(bg,ink,j/7))
        elif i==1:
            # A mischievous single-eyed calibration technician drawn
            # from our supplied little headphone reference.
            p.disk(63,28,21,dull)
            p.rect(42,27,43,22,dull,5)
            p.rect(41,25,46,6,bg)
            p.disk(63,28,15,bg);p.disk(63,28,13,ink)
            p.disk(69,29,6,bg);p.disk(70,26,2,0xeafffe)
            p.rect(42,44,43,10,bg,3)
            p.rect(51,46,25,10,ink,2)
            for a in (-1,1):
                p.rect(62+25*a,20,4,16,ink,1)
                p.line(63+a*25,22,63+a*17,12,ink)
                p.line(63+a*17,12,63+a*9,8,ink)
                p.line(63+a*21,48,63+a*33,56,dull)
            for x in (20,103):
                for y in (18,27,36):p.rect(x,y,5,5,dull,1)
        else:
            # An unpaid clandestine visitor on the line. A felt hat and
            # the bill alone read at the scale of a distant CRT screen.
            p.rect(48,18,40,36,dull,8)
            p.rect(52,24,14,10,ink,4);p.rect(63,24,20,10,ink,4)
            p.disk(56,28,3,bg);p.disk(75,28,3,bg)
            p.rect(34,35,39,5,0xf5c458,2)
            p.line(35,39,57,44,0xf5c458)
            p.line(57,44,69,39,0xf5c458)
            p.rect(49,6,36,13,0x0e0e1e,4)
            p.rect(32,16,73,4,0x0e0e1e,2)
            for y in range(4):p.line(32,18+y,103,13+y,0x130d1b)
            p.line(51,9,82,7,0xa05d58)
            p.rect(101,28,4,10,ink,1);p.rect(101,41,4,4,ink,1)
        for y in range(3,62,3):
            for x in range(4,124):p.dot(x,y,mix(bg,p.p[y][x],.76))
        return p
    if k=='analyser':
        p=Sprite(128,64,0x142932)
        for x in range(4,127,10):p.rect(x,4,1,55,0x2d4d55)
        for y in range(6,63,10):p.rect(4,y,121,1,0x2d4d55)
        for j in range(3):
            for x in range(7,121):
                y=32+round(12*sin(x*.13)+3*cos(x*.21))+j
                p.dot(x,y,(0x238461,AQUA[i],0x367a71)[j])
        return p
    if k=='pennant':
        # A woven paper flag with individually cut funny capitals.
        p=Sprite(128,64,(0xf2d88d,0x151d27,0xd1f2e5)[i])
        p.plate(3,3,122,58,(0xad231b,0xf7b407,0xc41a5c)[i],6)
        for x in range(10,119,8):
            for y in (8,55):p.rect(x,y,5,1,0xf1dfb8)
        text=CARDS[k][i]
        col=(0xfff1d8,0x172b3b,0xffefd2)[i]
        for j,c in enumerate(text):
            for v,row in enumerate(LETTERS[c]):
                for u in range(5):
                    if row & (16>>u):
                        p.rect(10+j*29+5*u,15+v*5,5,5,col)
        return p
    code=list(CARDS).index(k)+1
    if i==0:
        p=Sprite(128,64,0x405655)
        p.plate(1,1,126,62,0xddd4b2,3)
        p.rect(5,5,118,16,0x19373c,1)
        middle(p,9,'НИИ МОРОЗ   '+number,0xf5edce)
        p.rect(4,36,119,1,0x526557)
        middle(p,26,'СЕРИЯ 12-86   '+str(2518+code*7),0x293f3f)
        if code%5==0:
            p.rect(10,40,108,18,0xeddfb8)
            middle(p,45,'С НОВЫМ ГОДОМ!',0xb73d31,True)
            for x in (13,113):
                for a in range(0,360,60):angle(p,x,48,a,0,6,0x407983)
        else:
            middle(p,45,remark.upper(),0x35518a,True)
        for x in (6,121):
            for y in (6,56):p.screw(x,y)
    elif i==1:
        p=Sprite(128,64,0x1d2b37)
        p.plate(0,0,128,64,0x9caeb3,3)
        p.plate(1,1,126,62,0x1c2834,3)
        brand(p,31,31,24,0xcedfe2,0x0b121c)
        p.plate(60,7,59,19,0xecab23,1)
        letters(p,65,13,'ГРЮ   '+str(code).zfill(2),0x161b22)
        p.rect(59,30,61,23,0xb9cbd0)
        for x in range(62,117):
            if grain(x,code)>-2:p.rect(x,33,1,12 if x%4==0 else 17,0x0d1d24)
        if code%4==1:
            # One greasy fingerprint on the logistics sticker.
            for j in (0,1,2):p.disk(83+8*j,34-4*(j%2),4,0x494134,True)
            p.plate(81,36,23,9,0x494134,4)
        for x in (5,122):
            for y in (5,58):p.screw(x,y)
    else:
        p=Sprite(128,64,0xc0ad83)
        p.plate(1,1,126,62,0xf5e2ae,2)
        for j in (13,29,45,60):p.rect(4,j,120,1,0xcfcaa3)
        p.rect(9,3,1,58,0xcc6954)
        p.rect(47,1,34,8,0xc6bb90)
        p.rect(49,4,30,1,0xe3d6af)
        lines=claim.upper().split('/')
        for j,t in enumerate(lines):
            y=(18 if len(lines)>1 else 28)+17*j
            middle(p,y,t,0x251e46 if j==0 else 0xa92e26,True)
        xx=(code*4)%18+58
        p.line(26,51,xx,49,0xae3026);p.line(xx,49,107,48,0xb43930)
        if code%3==0:
            p.line(109,7,117,11,0x311e3c);p.line(113,6,110,14,0x311e3c)
    return p

def maps():
    folder=ART/'textures/block/power'
    for i,name in enumerate(SERIES):
        t=Sprite(256,256,0x343338)
        for j,k in enumerate(SLOTS):t.paste(base(i,k),32*(j%8),32*(j//8))
        t.png(folder/('atelier_'+name+'.png'))
        t=Sprite(1024,512,0x11151d)
        for j,k in enumerate(CARDS):t.paste(label(k,i),128*(j%8),64*(j//8))
        t.png(folder/('tickets_'+name+'.png'))

if __name__=='__main__':maps()
