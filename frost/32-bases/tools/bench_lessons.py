"""Original 7x7 Ponder models for our workshop. Python 3 + nbtlib, only for editing.
All state is staged inside Ponder's miniature. No server or stored player data."""
from io import BytesIO
from pathlib import Path
import gzip, json
from nbtlib import File, Compound, String, Int, List

ROOT=Path(__file__).resolve().parents[1]/'resources'
ASSETS=ROOT/'assets/frostbases'
SCENES=ASSETS/'ponder/bench'
SCENES.mkdir(parents=True,exist_ok=True)
LESSONS=[]
LANG={}
ALL=set()
def xyz(n):
    v=[n//100,n//10%10,n%10]
    assert v[0]<=6 and 0<v[1]<6 and v[2]<=6,n
    return v
def name(block):
    return block if ':' in block else 'frostbases:'+block
def stage(id,title,items,blocks,steps):
    assert id not in ALL
    ALL.add(id)
    palette=[]
    parts=[]
    def add(position,item,properties=None):
        data=Compound(Name=String(name(item)))
        if properties:
            data['Properties']=Compound({k:String(str(v).lower()) for k,v in properties.items()})
        if data not in palette:palette.append(data)
        parts.append(Compound(pos=List[Int](position),state=Int(palette.index(data))))
    for x in range(7):
        for z in range(7):
            corner=x in (0,6) and z in (0,6)
            rim=x in (0,6) or z in (0,6)
            add((x,0,z),'minecraft:'+('cut_copper' if corner else 'deepslate_tiles' if rim else 'smooth_stone'))
    for p,spec in blocks.items():
        t,*data=spec.split()
        opt=dict(x.split('=') for x in data)
        if t=='cable':
            opt['line']='live'
            for k,o in (('west',-100),('east',100),('north',-1),('south',1),('up',10),('down',-10)):
                if p+o in blocks and blocks[p+o].split()[0] in WIRED and k not in opt:opt[k]='true'
        elif t in ('core','vault'):opt['assembled']='true'
        add(xyz(p),t,opt)
    out=File(dict(size=List[Int]([7,6,7]),entities=List[Compound](),palette=List[Compound](palette),
                  blocks=List[Compound](parts),DataVersion=Int(3955)))
    stream=BytesIO()
    out.write(stream)
    (SCENES/(id+'.nbt')).write_bytes(gzip.compress(stream.getvalue(),mtime=0))
    key='frostbases.ponder.bench_'+id+'.'
    LANG[key+'header']=title
    script=[]
    shown=set()
    for i,(target,coordinates,item,effect,line) in enumerate(steps,1):
        for pos in coordinates:
            assert pos in blocks and pos not in shown,(id,pos,shown)
            shown.add(pos)
        assert target in shown and len(line)<111,(id,line)
        LANG[key+'text_'+str(i)]=line
        script.append(dict(line=line,target=target,reveal=coordinates,item=item,effect=effect))
    assert set(blocks)==shown,(id,set(blocks)-shown)
    LESSONS.append(dict(id=id,title=title,parts=items.split(),steps=script))

WIRED=set('cable crank generator battery cell bank wind turbo solar inlet distributor lamp meter trip bell watch beam geophone horn patrol dispatch lens periscope viewer escape sequencer diffuser sentry lock shutter remote last_seal sluice booster fabricator charger shredder lancer ratchet squall dummy blower'.split())
def row(*indexes):return dict.fromkeys(indexes,'cable')
def wood(*indexes):return dict.fromkeys(indexes,'minecraft:stripped_spruce_wood')
def floor(*indexes):return dict.fromkeys(indexes,'minecraft:polished_andesite')
def step(mark,blocks,line,item='',effect=''):return mark,blocks,item,effect,line

stage('home','Своё убежище за три шага','core vault builders_chalk',{
    **floor(213,313,413,314,315),223:'core',423:'vault', **wood(215,225,415,425),325:'minecraft:lantern'},[
    step(223,[213,313,413,314,315,223],'Найди центр будущего дома. Поставь ядро и открой его пустой рукой. Для регистрации ток не нужен.','hand'),
    step(223,[215,225,415,425,325],'Сверь границы и подтверди регистрацию. При выходе дом защищён даже без света.','hand'),
    step(423,[423],'Оставь справа и сверху место для сейфа. Нажми по нему и привяжи к дому.','hand'),
    step(225,[],'Общую комнату строй с мелом во второй руке. Печать её пропустит.','frostbases:builders_chalk')])
stage('spark','Свет без угля','crank cable lamp cell',{
    513:'crank',**row(413,313,213), 223:'lamp facing=up', 314:'cell facing=east'},[
    step(513,[513],'Разверни динамо ручкой к себе. Рядом оставь свободное место.'),
    step(413,[413,313,213],'Присядь и поставь провод вплотную к боку. Стыки появятся сами.','sneak'),
    step(223,[223],'Поставь лампу прямо на провод. Гнездо смотрит на место установки.','hand'),
    step(513,[],'Удерживай правую кнопку на рукояти. Отпусти, когда загорится лампа.','hand','run'),
    step(223,[],'Нет света? Щёлкни по лампе. Проверь провод тестером.','frostbases:tester','light'),
    step(314,[314],'Добавь ячейку к проводу. Свет продержится и после остановки.','hand','run')])
stage('coal','От мотора к запасу','generator turbo cable battery bank meter',{
    513:'generator',**row(514,414,314,214,313),213:'battery',323:'lamp facing=up',312:'meter facing=north'},[
    step(513,[513],'У мотора две половины. Подключай провод к задней стенке левой половины.'),
    step(514,[514,414,314,214,313],'Соедини тыл с будущим местом батареи. За ней тоже нужен стык.'),
    step(213,[213,323],'Подключай низ аккумулятора. Лампу поставь на отдельное ответвление.'),
    step(513,[],'Уголь положи в топку. Рычаг на передней панели даст ток.','coal','run'),
    step(323,[],'Запас тратится автоматически, когда мотор стоит.','hand','light'),
    step(312,[312],'Прибор со шкалой показывает запас. Его задняя часть должна касаться кабеля.','hand','run')])
stage('bell','Дверь, провод и звонок','trip bell cable spanner',{
    **wood(114,124,134,314,324,414,424,514,524),214:'minecraft:spruce_door facing=north half=lower',
    224:'minecraft:spruce_door facing=north half=upper', **row(234,334,434,534),
    233:'trip facing=north',533:'bell facing=north'},[
    step(214,[114,124,134,314,324,214,224],'Для первого звонка годится простая деревянная дверь. Ток пока не нужен.'),
    step(234,[234,334,414,424,434,514,524,534],'Вместо перемычки над дверью поставь кабель. Продли его по стене ещё на три блока.'),
    step(233,[233],'На первый кабель со стороны комнаты прикрепи концевик. Под ним должен остаться воздух.','frostbases:trip'),
    step(533,[533],'На последний кабель поставь звонок. Нажми на чашу и послушай.','hand','signal'),
    step(233,[],'Открой концевик и нажми «Проба цепи». Команда пройдёт по кабелю и без генератора.','hand','handshake'),
    step(214,[],'Сам ты входишь тихо. Попроси друга без доступа открыть закрытую дверь. Раздастся звон.','hand','stranger')])
stage('lookout','Тревога сама выбирает камеру','lens periscope viewer patrol horn watch geophone dispatch',{
    114:'battery',**row(214,314,414,514),224:'watch',324:'periscope',424:'patrol',524:'viewer'},[
    step(224,[114,214,224],'Поставь заряженную батарею. Смотрящий видит движение перед собой.','frostbases:tester','signal'),
    step(324,[314,324],'Поверни объектив ко входу. Подключи его к той же линии, что и датчик.','hand','run'),
    step(424,[414,424],'На пульте прими состав линии. При обрыве ты узнаешь о потере датчика.','sneak','run'),
    step(524,[514,524],'Открой видеопост пустой рукой и включи «По сигналу».','hand','run'),
    step(224,[],'На датчике нажми «Зона» и дай имя. На камере выбери ту же зону. Для одной камеры имя не обязательно.','hand'),
    step(524,[],'Снять кадр может только владелец. На отпечаток уйдёт лист из рюкзака.','paper','signal')])
stage('gate','Управление входом','lock shutter remote pass hatch',{
    113:'cell',**row(213,313,314,414,514),323:'lock',513:'remote facing=north',**floor(223,423),233:'minecraft:stone_bricks',433:'minecraft:stone_bricks'},[
    step(313,[113,213,313],'Проведи кабель под порогом. Батарея удержит замок при обрыве питания.'),
    step(323,[323,223,423,233,433],'Поставь дверь на провод. Для широкого шлюза запитай левую стойку.'),
    step(323,[],'Закрой замок и нажми по нему монтажным ключом. «Петли» меняют сторону сдвига.','frostbases:spanner'),
    step(513,[314,414,514,513],'Пульт подключается сзади. Выбери свой замок. За тобой дверь закроется сама.','hand'),
    step(323,[],'Карта гостя действует на один замок. Сейф остаётся закрытым.','frostbases:pass')])
stage('hidden','Стену можно открыть','secret',{
    313:'secret facade=0',323:'gate_leaf kind=secret section=2 facade=0',
    **dict.fromkeys((113,123,213,223,413,423,513,523,133,233,333,433,533),'minecraft:spruce_planks')},[
    step(213,[113,123,213,223,413,423,513,523],'Оставь проход шириной в блок и надёжную опору. Ток не нужен.'),
    step(313,[313,323,133,233,333,433,533],'Вставь створку. По низу нанеси материал стены, по верху — второй ряд.','spruce_planks'),
    step(313,[],'Настрой стук. Касайся верха и низа с небольшой паузой.','sneak','door'),
    step(313,[],'Можно выбрать «Связать с рамкой». Потом поверни предмет в рамке по соседству.','frostbases:spanner')])
stage('reserve','Оставь выход освещённым','distributor escape sequencer meter tester cutters',{
    114:'crank',**row(214,314,413,513,323),313:'distributor',333:'lamp facing=up',523:'lamp facing=up', 412:'cell facing=north'},[
    step(313,[114,214,314,313],'Заведи питание в тыл щитка. Смотри на три рычага со стороны рукояток.'),
    step(333,[323,333],'Верхний рычаг управляет светом в мастерской.','','light'),
    step(523,[413,513,523],'Другой выход питает свет у двери. Две ветки больше нигде не соединяй.','','light'),
    step(412,[412],'Батарея на ветке выхода примет избыток тока и вернёт его при остановке.'),
    step(313,[],'Выключи верхний рычаг. Проверь тестером, что пути в обход щитка нет.','frostbases:tester','cut'),
    step(523,[],'На выходе останется свет. Если всё погасло, проверь запас и положение рычага.','','light')])
stage('guard','Два рубежа вместо стены','beam snare sentry diffuser',{
    114:'battery',**row(214,314,414,514),224:'beam',221:'minecraft:amethyst_block',211:'minecraft:polished_andesite',
    424:'sentry series=despicable',524:'diffuser series=phineas',413:'snare'},[
    step(224,[114,214,224,211,221],'Луч направь прямо на аметист. Проверь просвет тестером.','frostbases:tester'),
    step(413,[413],'Петля с нитью работает без тока. Её можно перепрыгнуть.','string'),
    step(424,[314,414,424],'Снегомёт заряди снежками. Сначала прикрой вход от чудовищ.','snowball','run'),
    step(524,[514,524],'Дымовая порция скроет коридор. Выбери выпуск по тревоге. Встань за углом.','frostbases:mist_dose','run'),
    step(524,[],'Проверь сектор и оставь себе выход за угол. Облако заденет своих.','frostbases:tester','risk')])
stage('sluice','Вода остаётся до команды на слив','sluice cistern booster',{
    115:'battery facing=west',**row(215,315,415,515),314:'sluice series=phineas facing=north',414:'cistern',514:'booster facing=north',
    **dict.fromkeys([111,211,311,411,511,112,113,114,214,512,513],'minecraft:glass'),
    **dict.fromkeys([212,312,412,213,313,413],'minecraft:water')},[
    step(314,[115,215,315,314],'Затвор поставь у пола. Большой маховик смотрит в тамбур. Питание в этом разрезе с тыла.'),
    step(414,[414],'Воду подай сверху или налей ведром. Для большого зала пристыкуй баки.','water_bucket'),
    step(514,[415,515,514],'Дополнительный насос ускорит подачу и поднимет воду ещё на блок. Ему тоже нужен ток.','','run'),
    step(314,[112,113,114,214,512,513,511,411,311,211,111],'Тестер покажет щель или объём. В корпусе выбери глубину. Над водой нужен воздух.','frostbases:tester'),
    step(314,[],'Шесть свободных клеток в один слой потребуют шесть вёдер. Держи запас для повторной подачи.','water_bucket','prime'),
    step(314,[313,213,413,312,212,412],'Поверни вентиль. Потеря питания воду не уберёт. Дыра у пола выпустит весь запас.','hand','run'),
    step(314,[],'Тыльный вентиль вернёт оставшуюся воду даже без тока. Не загораживай к нему проход.','hand','drain')])
stage('patrol','Датчик закрывает дверь и зовёт на пост','watch horn lock patrol escape diffuser viewer beam',{
    114:'battery',**row(214,314,414,514,213,212,112,413,412,512),
    122:'watch',222:'patrol',224:'horn',324:'lock',424:'escape',524:'diffuser facing=north',
    422:'lens facing=west',522:'viewer'},[
    step(222,[114,214,213,212,112,122,222],'Проведи одну линию от батареи к датчику и посту. Все приборы поставь сам.'),
    step(224,[224],'Подключи рупор. На посту открой «Связи». Пробный звонок проверит только звук.','hand','signal'),
    step(424,[314,324,414,424],'Поставь аварийный рычаг сбоку замка. Включи режим «Тревога». По сигналу он закроет дверь.','hand','run'),
    step(524,[514,524],'Заряди смолу. Задай режим «Тревога». У липких стен копать сложнее даже хозяину.','frostbases:resin_dose','risk'),
    step(522,[413,412,422,512,522],'Добавь камеру и экран. Включи «По сигналу». Заряд батареи смотри в «Связях».','hand','signal'),
    step(424,[],'После тревоги отойди от струи и верни рычаг вверх. Дверь сама не откроется.','hand','stop')])
stage('seal','Покинуть убежище','last_seal cassette builders_chalk',{
    113:'battery',**row(213,313),323:'last_seal',413:'core',**wood(215,315,415,225,325,425,235,335,435)},[
    step(413,[413,215,315,415,225,325,425,235,335,435],'Печать разрушает личные постройки после регистрации. Общие отметь мелом.','frostbases:builders_chalk'),
    step(323,[113,213,313,323],'Подведи ток. Установи кассету с паяльной станции. Проверь план и пути отхода.','frostbases:cassette','cassette'),
    step(323,[],'Взведи и подтверди пуск. До нуля отбой сохранит кассету. Обвал смертельно опасен.','hand','risk'),
    step(335,[],'Уходи за пределы дома. После нуля отмены нет. Не доверяй укрытию внутри.','','risk')])

stage('assembly','Пресс, обмотка и первая плата','fabricator substrate board servo driver winding',{
    114:'create:basin',134:'create:mechanical_press',**row(315,415,515),215:'cell facing=west',
    314:'fabricator',514:'minecraft:barrel'},[
    step(114,[114,134],'Установи пресс Create над чашей и подай вращение на вал. Под прессом оставь зазор.','brick'),
    step(114,[],'Сложи в чашу кирпич, медный лист и красную пыль. Пресс выдаст пару подложек.','create:copper_sheet','press'),
    step(314,[215,315,314],'Четыре медных листа и вал дадут обмотки для первой станции. Подключи её к сети сзади.','frostbases:winding'),
    step(314,[],'Выбери образец платы. Подай подложку, красную пыль и золотой самородок.','frostbases:substrate','solder'),
    step(314,[],'Пайка расходует энергию. Слабый источник лишь замедлит работу. Партия даст три платы.','frostbases:board','boards'),
    step(514,[415,515,514],'Повторяй с разными образцами. Красный камень над станцией поставит пайку на паузу.','redstone')])
stage('factory','Привод и автоматическая подача','fabricator board inlet',{
    134:'inlet facing=north',**row(234,334),333:'fabricator',343:'minecraft:hopper facing=down',353:'minecraft:barrel',
    323:'minecraft:hopper facing=down',313:'minecraft:barrel',433:'minecraft:lever facing=east face=wall',
    **wood(114,124,214,224)},[
    step(134,[114,124,214,224,134,234,334],'Подключи ввод тылом к выходу FE. Ключ задаст направление, ручка ограничит ток.','frostbases:spanner'),
    step(333,[333],'Подай ток с тыла. Выбери образец и включи «Линия».','hand','run'),
    step(343,[343,353],'Подавай детали сверху. Лишнее останется во входной ёмкости.','frostbases:substrate','transfer'),
    step(333,[],'Пайка начнётся, когда в гнёздах появятся все три детали образца.','','solder'),
    step(433,[433],'Подай сигнал редстоуна на станцию для остановки. Запас останется внутри.','hand','pause'),
    step(323,[313,323],'Сними сигнал. Готовые платы уйдут по нижней воронке в бочку.','frostbases:board','output')])
stage('portable','Камера без провода через двор','charger pack radio dispatch aerial lens watch',{
    114:'cell',**row(214,314,414),224:'charger',324:'dispatch',424:'viewer',523:'lens series=phineas',
    **wood(524,534,514)},[
    step(224,[114,214,224],'Подключи зажим и вложи аккумулятор. Забери его пустой рукой после зарядки.','frostbases:pack','dock'),
    step(324,[314,324,414,424],'Свяжи одной линией свой передатчик и видеопост. Сверь номер узла монтажным ключом.','frostbases:spanner','run'),
    step(523,[514,524,534,523],'Прикрепи камеру поверх стены. Для работы без кабеля вставь заряженный аккумулятор.','frostbases:pack','pack'),
    step(523,[],'Установи радиомодуль. Выбери тот же узел. Питание и сигнал теперь независимы.','frostbases:radio','uplink'),
    step(424,[],'Открой экран. Датчик и рупор подключаются так же. Антенна на передатчике даст запас дальности.','hand','signal'),
    step(324,[],'Выключи передатчик. Сеть потеряет картинку, но питание камеры останется.','hand','offline')])
stage('beacon','Метка на вещи и ложный след','mark finder radio aerial moth',{
    114:'minecraft:crafting_table',214:'minecraft:chest',414:'charger',514:'cell',**row(415,515),
    312:'moth series=phineas'},[
    step(114,[114],'Нажми ПКМ с маячком. Выбери инструмент или снаряжение и закрепи метку.','frostbases:mark'),
    step(214,[214],'В сундуке вещь молчит. В рюкзаке или на земле её услышит твой приёмник.','diamond_pickaxe'),
    step(414,[514,515,415,414],'Заряди приёмник. В «Связи» выбери частоту метки. Держи прибор в руке и сделай два замера.','frostbases:finder','receiver'),
    step(414,[],'Покупатель может проверить весь рюкзак в разделе «Маячки» и снять маячок кусачками.','frostbases:cutters'),
    step(214,[],'Снятая метка ещё звучит. Оставь её как приманку или выбери «Погасить».','frostbases:mark','lure'),
    step(312,[312],'Глушитель питается от приёмника. Рядом с ним можно потерять след.','frostbases:finder','risk')])
stage('lab','Составы в чаше и выпуск','diffuser mist_dose frost_dose resin_dose',{
    114:'create:blaze_burner blaze=kindled',124:'create:basin',144:'create:mechanical_mixer',
    **row(314,414,514),214:'cell',424:'diffuser',524:'patrol'},[
    step(124,[114,124,144],'Нужна горелка с ифритом. Проверь поставки. Между чашей и смесителем оставь один блок.','coal'),
    step(124,[],'Подогрей древесный уголь, муку, бумагу и четверть ведра воды для дымовой смеси.','create:wheat_flour','brew'),
    step(124,[],'Для смолы возьми еловое бревно, саженец ели и воду. Для инея хватит снежка и льда с водой.','spruce_sapling'),
    step(424,[214,314,414,424],'Подключи ток. Выбери одну смесь в окне заправки. Впуск для зелья открывается краном.','frostbases:mist_dose'),
    step(524,[514,524],'В режиме «Тревога» пост управляет колбой. Правый маховик запускает подачу.','hand','signal'),
    step(424,[],'Заметил шипение — уходи за угол. Дым заденет своих и на время помешает наблюдению.','hand','cloud')])
stage('service','Лист с заказом и оригинал документа','notices shredder',{
    114:'notices',**wood(115,125,225),414:'shredder',**row(415),515:'cell'},[
    step(114,[115,125,225,114],'Прикрепи доску. Подключать питание не нужно. Нажми по доске и выбери раздел.','hand'),
    step(114,[],'Напиши объявление. За публикацию уйдёт один лист из рюкзака. Подписывать не обязательно.','paper'),
    step(414,[515,415,414],'Письмо с подписью можно уничтожить на отдельном станке. С тыла подведи питание.','written_book'),
    step(414,[],'Выбери свой подлинник и подтверди. Останутся и копии у читателей, и записи на доске.','hand','paper')])
stage('duty','Угол обстрела и обслуживание','lancer ratchet round squall dummy',{
    215:'battery facing=west',315:'cable',325:'lancer facing=north',
    411:'minecraft:oak_planks',421:'minecraft:target',311:'minecraft:oak_planks',321:'minecraft:target',
    413:'minecraft:polished_tuff',423:'minecraft:polished_tuff'},[
    step(325,[215,315,325],'Снизу подведи кабель к заряженному аккумулятору. Сзади оставь место для смены магазина.','','carriage'),
    step(325,[311,321,411,421],'Ключом открой «Показать сектор». Искры укажут края и мёртвую зону вблизи ствола.','frostbases:spanner','arc'),
    step(423,[413,423],'Кирпичи или камень обрывают луч. За укрытие можно отойти после щелчка.','','blocked'),
    step(325,[],'В режиме «Учение» нажми «Проба». Пост повернётся без расхода заряда.','hand','training'),
    step(325,[],'Останови пост. Подойди с тыла. Справа нажми зарядом на лоток. Слева находится выключатель.','frostbases:round','reload'),
    step(325,[],'«Заслон» держит прямую. «Трещотка» бьёт дважды в широком секторе. «Метель» сдувает дым.','','career')])
stage('extract','Реверс по лентам решёток','blower duct grille damper air_filter respirator',{
    23:'create:hand_crank facing=west',123:'create:gearshift axis=x',133:'minecraft:lever face=floor facing=north',
    223:'create:encased_fan facing=east',323:'blower facing=east',423:'duct west=true north=true south=true',
    422:'duct north=true south=true',421:'grille facing=north open=false',
    424:'damper facing=south open=true',425:'grille facing=south open=false',
    **floor(113,213,313,413,412,411,414,415)},[
    step(323,[313,323,413,423],'Раструб машины смотрит в воздуховод. От тройника пойдут две ветки. Выпусти их в разные комнаты.'),
    step(421,[412,422,411,421,414,424,415,425],'Разверни обе решётки в комнаты. Вставь заслонку вдоль одной трубы. Решётки можно оставить закрытыми.'),
    step(223,[213,223,113,123,23,133],'Вентилятор в кожухе ставь вплотную к тылу машины. Его крыльчатка должна смотреть в неё.'),
    step(323,[],'Загрузи порцию и выбери подачу. Вращай рукоять. Если ленты идут внутрь, переключи реверс.','frostbases:mist_dose','push'),
    step(424,[],'Закрой заслонку. Теперь весь поток идёт по свободной ветке.','hand','isolate'),
    step(133,[],'Открой заслонку. Переведи рычаг на реверсе и крути, как раньше. Ленты тянутся внутрь.','hand','pull'),
    step(223,[],'Останови вал. Воздух встанет. Чтобы перейти на ток, выключи машину и сними вентилятор.','','coast')])
stage('interlock','Открылась дверь — пресс остановился','trip tester bell',{
    211:'minecraft:oak_planks',411:'minecraft:oak_planks',
    **wood(212,222,232,412,422,432,332),
    312:'minecraft:oak_door facing=south half=lower',322:'minecraft:oak_door facing=south half=upper',
    333:'trip facing=south',134:'create:mechanical_press facing=east',114:'create:basin',234:'create:shaft axis=x',
    334:'create:clutch axis=x',434:'create:shaft axis=x',534:'create:hand_crank facing=east'},[
    step(134,[114,134,234,334,434,534],'Поставь муфту между двумя участками вала. Ось у всех одна. Пресс стоит через зазор над чашей.','','shaft'),
    step(312,[211,411,212,222,232,312,322,332,412,422,432],'Огороди доступ к прессу. Оставь под концевиком со стороны цеха воздух.'),
    step(333,[333],'Прикрепи концевик с внутренней стороны перемычки. Выбери «Пока открыто». Корпус касается муфты.','hand','peek'),
    step(312,[],'Открой дверь. Концевик подаст сигнал на муфту. Вал у рукояти ещё крутится, а пресс уже стоит.','hand','halt'),
    step(334,[],'Если встал весь привод, проверь нагрузку. Муфта разрывает только свой участок.','frostbases:tester'),
    step(312,[],'Закрой дверь. Сигнал погаснет, и пресс снова получит вращение. Для станка на FE сделай отдельный стоп.','hand','resume')])
stage('breach','Бур, клин и ремонт','drill wedge repair_kit steel cladding baffle composite concrete blast_panel geophone',{
    113:'cell',**row(213,313,413),223:'geophone',323:'steel',423:'charger',**wood(123,523,133,233,333,433,533)},[
    step(323,[123,323,523,133,233,333,433,533],'Вместо прочной двери можно ослабить стену. Клин оставит трещины под обычную кирку.','frostbases:wedge'),
    step(423,[113,213,313,413,423],'Заряди бур. Держи его на одной секции. Переключишь цель — придётся начинать заново.','frostbases:drill','drill'),
    step(223,[223],'Этим шумом можно выдать себя. Датчик у стены отзовётся даже за углом.','frostbases:tester','signal'),
    step(323,[],'Сохранившуюся секцию хозяин может залатать одним ремкомплектом.','frostbases:repair_kit')])

(ROOT/'frostbases').mkdir(exist_ok=True)
(ROOT/'frostbases/lessons.json').write_text(json.dumps(LESSONS,ensure_ascii=False,indent=2)+'\n','utf8')
for loc in ('ru_ru','en_us'):
    path=ASSETS/'lang'/(loc+'.json')
    lang={k:v for k,v in json.loads(path.read_text('utf8')).items() if not k.startswith('frostbases.ponder.bench_')}
    lang.update(LANG)
    path.write_text(json.dumps(lang,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
print(len(LESSONS),'workshop demonstrations')
