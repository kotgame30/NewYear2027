"""Print shop. Generic anonymous paper, engineering diagrams and rotary signs.
All faces here are designed for a 2:1 crop. Never include a saved note."""
from atelier_stock import Sprite,grain,mix,shift,angle,brand,letters,middle,ART,SERIES
from math import sin,cos,pi

FORMS=('ledger','report','memento','memo',
       'pull','down','isolate','armed',
       'fill','release','quartz','pressure',
       'coreface','balance','lugs','visit')

def paper(k,i):
    pale=0xffefca
    navy=(0x14393e,0x151f28,0x382547)[i]
    blue=(0x1d6785,0x3e668b,0x6246aa)[i]
    red=(0xb22229,0xbb3519,0xc62049)[i]
    gold=(0xe4c377,0xfbbb1f,0xff9a5d)[i]
    ice=(0x92e4d3,0x9fe0fa,0xb4e84c)[i]
    ink=0x253342
    slate=0x92a6ae
    def border(p):
        for x in (4,123):
            for y in (4,59):p.screw(x,y)
    def snow(p,x,y,r,c):
        for a in range(0,360,60):
            angle(p,x,y,a,0,r,c)
            ax=x+round(r*.57*sin(a*pi/180));ay=y-round(r*.57*cos(a*pi/180))
            for j in (-57,57):angle(p,ax,ay,a+j,0,.33*r,c)
    if k=='ledger':
        if i==0:
            p=Sprite(128,64,0x915a37)
            for x in range(128):
                for y in range(64):
                    p.dot(x,y,shift(0xb28459,grain(x//3,y//2)*2+grain(x,y)*1.3))
            p.plate(2,2,124,11,0x95302a)
            middle(p,4,'НИИ МОРОЗ    ВАХТА',pale)
            for x,y in ((20,26),(88,56),(112,40),(70,29),(56,57)):p.disk(x,y,1,0x684629)
            snow(p,109,27,8,pale)
            p.plate(8,44,31,16,0xe9deb6)
            letters(p,11,48,'31.12',red)
        elif i==1:
            p=Sprite(128,64,navy)
            for y in range(4,64,5):
                for x in range(3+y%2,128,6):p.rect(x,y,2,2,0x293f4f)
            brand(p,64,32,28,0x365568,navy)
            p.stripes(1,1,126,5,gold,7)
            p.stripes(1,59,126,4,gold,7)
            # Tiny return slip for the canteen.
            p.rect(5,39,34,17,0xe5e5cd,1)
            letters(p,8,44,'ОБЕД',navy,1)
            for x in (104,113,122):p.disk(x,13,2,gold)
        else:
            p=Sprite(128,64,0x30465a)
            for y in range(4,64,7):p.rect(0,y,128,1,0x48677b)
            for x in range(2,128,6):p.rect(x,0,1,64,0x48677b)
            for a,b,c,d in ((10,11,72,48),(72,48,105,24),(110,55,10,11),(105,24,51,14),(51,14,28,48)):
                p.line(a,b,c,d,0xc44354);p.disk(a,b,2,pale)
            p.rect(34,2,62,11,0xf8daa5)
            middle(p,4,'МОЙ ПЛАН',navy,1)
            p.line(74,5,92,10,red)
            p.plate(5,41,33,19,0xf4deaf,1);letters(p,8,47,'ПЛАН',ink)
            p.line(8,48,30,51,red)
        return p
    if k in ('report','memo','memento'):
        p=Sprite(128,64,(0xf0dec0,0xe4e9e7,0xf6e1ba)[i])
        if k=='memento':
            if i==0:
                p=Sprite(128,64,0x224b68)
                for x in range(128):
                    for y in range(64):
                        p.dot(x,y,mix(0x27405e,0x7ab5be,(y/64)**2))
                for x in range(3,126,8):p.disk(x,4+(x*7%26),1,pale)
                for x,y in ((15,18),(43,38),(91,17)):snow(p,x,y,6,0xc8eded)
                p.mountains(19,22,6,0xc9dce0)
                for x in (17,82,108):
                    for t in range(21):p.rect(x-t//2,32+(x%5)+t,t+1,1,navy)
                    p.disk(x,31+x%5,2,red)
                p.rect(1,51,126,12,red)
                middle(p,53,'С НОВЫМ ГОДОМ!',pale,True)
            elif i==1:
                p.plate(2,2,124,60,navy,2)
                for x in (43,83):
                    p.rect(x-13,16,26,34,gold,12)
                    p.rect(x-13,34,26,15,blue,4)
                    p.rect(x-16,22,32,6,0x0b1621)
                    p.disk(x,25,11,slate,True);p.disk(x,25,8,pale)
                    p.disk(x+(2 if x<50 else -2),25,4,0x55372b);p.disk(x+1,23,1,pale)
                    p.rect(x-4,38,8,8,navy,2)
                for x in (18,105):p.plate(x,17,9,24,slate,1)
                middle(p,52,'НОЧНАЯ СМЕНА',gold)
            else:
                p.rect(38,11,48,42,0x159889,11);p.rect(51,22,36,9,pale,3)
                for x in (64,83):p.rect(x,23,4,8,navy)
                p.plate(62,32,42,7,0xe98423,3)
                p.rect(45,5,32,13,0x3f252b,5);p.rect(35,15,52,3,0x48212a)
                p.line(27,8,108,49,red);p.line(27,49,108,8,red)
                middle(p,53,'ОПЯТЬ ОН',red,True)
            return p
        for y in range(16,60,10):p.rect(4,y,120,1,0xbdb9a4)
        p.rect(13,2,1,60,0xd78f77)
        if k=='report':
            p.rect(16,4,108,11,navy)
            letters(p,20,6,('ВЕДОМОСТЬ','ПРОПУСК','СМЕТА')[i],pale)
            for j in range(4):
                p.rect(20,21+j*10,36+(j*7)%21,2,ink)
                p.rect(18,23+j*10,9+(j*13)%43,1,ink)
            p.rect(80,16,1,44,0x968574)
            for a in range(360):angle(p,100,39,a,12,14,red)
            letters(p,95,36,('ОТК','ГР','Я')[i],red)
        else:
            lines=(('КЛЮЧИ','У ДЕЖУРНОГО'),('ПЕРЕРЫВ','НА БАНАН'),('НАПОМНИТЬ','ОТОМСТИТЬ'))[i]
            middle(p,15,lines[0],navy,True);middle(p,35,lines[1],red,True)
            p.line(26,48,95,47,red);p.line(44,50,109,45,red)
        return p
    if k in ('pull','down','isolate','armed','fill','release','lugs','visit'):
        word={
          'pull':('АВАРИЙНЫЙ ПРИВОД','ДЁРНИ ВНИЗ','ТЯНИ УЖЕ'),
          'down':('ВНИЗ','ТЯНИ','ОЙ'),
          'isolate':('ПОД ПЛОМБОЙ','ПОД ЗАМКОМ','ОПОМНИСЬ'),
          'armed':('ОПАСНО','ЭВАКУАЦИЯ','Я ПЕРЕДУМАЛ'),
          'fill':('ЗАПРАВКА','ЗАЛИВ','НАЛИТЬ'),
          'release':('ВЫПУСК','ПУСК','ВЫПУСТИТЬ'),
          'lugs':('РИГЕЛИ','ЗАПОР','ХВАТАЙ'),
          'visit':('БЮРО ПРОПУСКОВ','ДОПУСК ГРЮ','СЮДА НЕЛЬЗЯ')
        }[k][i]
        bg=red if k in ('isolate','armed') else navy
        p=Sprite(128,64,bg)
        p.plate(1,1,126,62,slate,3)
        p.plate(3,3,122,58,bg,2)
        if k in ('isolate','armed','down'):p.stripes(7,5,114,10,gold,12)
        else:p.rect(7,9,114,3,ice)
        middle(p,21,word,pale,i==2)
        if k in ('down','pull'):
            for x in (30,64,98):
                for t in range(4):
                    p.line(x-12,39+t,x,49+t,gold);p.line(x,49+t,x+12,39+t,gold)
        elif k in ('isolate','armed'):
            p.stripes(7,48,114,10,gold,10)
            middle(p,34,'САМОУНИЧТОЖЕНИЕ',pale)
        elif k=='lugs':
            for j in range(4):p.rect(15+26*j,37,17,13,ice,2)
        else:
            p.rect(32,36,65,13,gold,2)
            middle(p,39,('МОРОЗ','БЮРО 7','ИНАТОР')[i],navy)
        border(p)
        return p
    if k=='quartz':
        p=Sprite(128,64,navy)
        for x in range(7,126,16):
            p.plate(x,4,6,56,0x6a3826,1)
            p.rect(x+1,12,4,38,gold)
            p.rect(x+2,18,2,24,0xffeda4)
        return p
    if k in ('pressure','balance'):
        p=Sprite(128,64,pale if i==0 else navy)
        fg=navy if i==0 else ice
        for j in range(31):
            a=-60+4*j
            if j>23:angle(p,64,59,a,43,51,red)
            angle(p,64,59,a,34 if j%5==0 else 41,46,fg)
        for a in range(-63,64):angle(p,64,59,a,47,48,fg)
        middle(p,34,'БАР' if k=='pressure' else 'ТОК',fg)
        p.disk(64,58,8,navy)
        return p
    # Dispatch board on the core. This is a fixed wiring pinout.
    p=Sprite(128,64,navy)
    for x in range(4,128,9):p.rect(x,3,1,58,mix(navy,ice,.13))
    for y in range(4,62,9):p.rect(3,y,122,1,mix(navy,ice,.13))
    for x in (17,63,109):
        p.line(x,36,x,49,ice);p.line(x,49,63,49,ice)
        p.rect(x-10,15,21,23,slate,4);p.rect(x-8,17,17,19,navy,3)
        p.disk(x,26,6,ice if x==63 else gold)
    middle(p,4,('ПИТАНИЕ','СЕКТОР','СЕКРЕТ')[i],pale)
    return p

def print_shop():
    for i,name in enumerate(SERIES):
        t=Sprite(512,256,0x16222d)
        for j,k in enumerate(FORMS):t.paste(paper(k,i),128*(j%4),64*(j//4))
        t.png(ART/'textures/block/power'/('folio_'+name+'.png'))

if __name__=='__main__':print_shop()
