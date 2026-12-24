"""The outpost is a throwaway workshop wing. All coordinates are local to the synthetic flat save."""
import workshop
from frontier import device
from ranges import put, fill, cable, N,B,I, note, road, pine

def station(x,y,z,kind,finish=N,face='north',line=0,mode=0,stock=0,**more):
    fields=dict(line=line,mode=mode,stock=stock,on="1b",t=2,**more)
    data="post:{"+",".join(k+":"+str(v) for k,v in fields.items())+"}"
    device(x,y,z,kind,finish,face,extra=data)

def shed(x,z,X,Z):
    fill(x-1,59,z-1,X+1,60,Z+1,'polished_tuff')
    fill(x,61,z,X,69,Z,'air')
    fill(x,60,z,X,60,Z,'spruce_planks')
    for col in (x,X):
        for row in (z,Z):
            fill(col,61,row,col,66,row,'stripped_spruce_log')
            put(col,61,row,'polished_andesite')
    for col in (x,X):
        fill(col,65,z,col,65,Z,'dark_oak_log[axis=z]')
    for row in (z,Z):
        fill(x,65,row,X,65,row,'stripped_spruce_log[axis=x]')
        for col in (x+1,X-1):
            put(col,64,row,'lantern[hanging=true]')
    for i in range(3):
        fill(x-1+i,66+i,z-1,X+1-i,66+i,Z+1,'deepslate_tile_slab')
        fill(x+i,66+i,z,X-i,66+i,Z,'spruce_planks')
    fill(x+2,69,z,X-2,69,Z,'snow')
    for i in range(x+2,X-1,4):
        fill(i,65,z+2,i,65,Z-1,'stripped_spruce_log[axis=z]')
        put(i,64,z+2,'lantern[hanging=true]')

def outpost():
    x,z,X,Z=120,41,134,54
    shed(x,z,X,Z)
    fill(120,61,44,120,64,53,'stone_bricks')
    fill(134,61,44,134,64,53,'stone_bricks')
    fill(121,61,51,129,64,51,'dark_oak_planks')
    fill(121,63,51,129,63,51,'stripped_dark_oak_log[axis=x]')
    fill(121,61,54,133,64,54,'spruce_planks')
    fill(123,62,54,128,63,54,'glass')
    fill(122,61,50,128,61,50,'polished_deepslate')
    fill(121,64,50,129,64,50,'stripped_spruce_log[axis=x]')
    for i in (121,125,129): put(i,63,50,'lantern[hanging=true]')
    for a in range(121,129):cable(a,60,50)
    for a in range(47,51):cable(121,60,a)
    for a in (122,126):cable(a,61,50)
    for a in (124,128):
        cable(a,61,50)
        cable(a,62,50)
    device(121,61,50,'battery',N,'north',422000)
    cable(121,61,47)
    station(121,62,47,'beam',N,'east')
    fill(132,61,47,132,64,47,'polished_andesite')
    put(132,62,47,'amethyst_block')
    for i in range(122,132):
        put(i,60,47,'chiseled_tuff_bricks' if i%2 else 'polished_tuff')
    station(122,62,50,'geophone',I)
    station(124,63,50,'horn',B)
    for y in range(60,64):cable(123,y,51)
    station(123,63,50,'dispatch',I,zone='"Караул"')
    cable(125,61,50)
    station(125,62,50,'viewer',I)
    for y in range(60,64):cable(120,y,48)
    station(121,63,48,'periscope',N,'east',zone='"У ворот"',pitch=3)
    station(126,62,50,'patrol',N,zone='"Главный вход"')
    station(128,63,50,'watch',N,mode=1)
    device(127,62,50,'call',I)
    fill(129,61,50,129,64,50,'stripped_spruce_log')
    fill(131,61,50,133,64,50,'spruce_planks')
    put(130,61,50,'spruce_door[half=lower,facing=north]')
    put(130,62,50,'spruce_door[half=upper,facing=north]')
    fill(130,63,50,130,64,50,'spruce_planks')
    for y in range(60,65):cable(129,y,50)
    cable(130,64,50)
    station(130,64,49,'lens',B,'north',zone='"Крыльцо"',pitch=2)
    station(130,62,51,'trip',N)
    station(131,62,51,'bell',B,'south')
    note(130,63,49,['ЗАПАСНОЙ','ВХОД','без питания'],'north','white')
    put(123,62,50,'spruce_planks')
    put(127,63,50,'spruce_planks')
    note(123,62,49,['УДАР ПО СТЕНЕ','шум выдаст','подкоп'],'north')
    note(127,63,49,['КНОПКА','для учений'],'north','white')
    note(126,64,49,['01  КАРАУЛ','ПКМ · журнал','медь · зона'],'north')
    note(132,63,46,['ОТРАЖАТЕЛЬ','пересеките','световую нить'],'north')
    fill(120,61,38,134,60+1,40,'air')
    road(125,37,129,41)
    for i in (117,137):pine(i,41,7)
    for i in range(122,132,2): put(i,60,44,'dark_oak_planks')

def guide(title,link):
    return [
        ["",title("НОЧНОЙ КАРАУЛ"),link("К посту охраны","tp @s 126.5 61 44.1 0 2"),
         "Пройдите до пульта. Откройте журнал.\n\nЗайдите через деревянную дверь. За ней звонок без питания.\n\n",link("Во двор","tp @s 114 61 89 90 2")],
        ["",title("ПЕРВЫЙ РУБЕЖ"),"Медь покажет зону. Красная пыль сменит линию. Бирка даст ей имя.\n\nНа одном кабеле и номере работают датчик и сирена. Добавьте пульт для журнала и режимов."]
    ]
