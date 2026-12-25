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

WIRED=set('cable crank generator battery cell bank wind turbo solar inlet distributor lamp meter trip bell watch beam geophone horn patrol lens periscope viewer escape sequencer diffuser sentry lock shutter remote last_seal sluice'.split())
def row(*indexes):return dict.fromkeys(indexes,'cable')
def wood(*indexes):return dict.fromkeys(indexes,'minecraft:stripped_spruce_wood')
def floor(*indexes):return dict.fromkeys(indexes,'minecraft:polished_andesite')
def step(mark,blocks,line,item='',effect=''):return mark,blocks,item,effect,line

stage('home','Своё убежище за три шага','core vault builders_chalk',{
    **floor(213,313,413,314,315),223:'core',423:'vault', **wood(215,225,415,425),325:'minecraft:lantern'},[
    step(223,[213,313,413,314,315,223],'Поставь ядро в центре дома. Оставь место над ним.','hand'),
    step(223,[215,225,415,425,325],'Сверь границы и подтверди регистрацию. При выходе дом защищён даже без света.','hand'),
    step(423,[423],'Оставь справа и сверху место для сейфа. Нажми по нему и привяжи к дому.','hand'),
    step(225,[],'Общую комнату строй с мелом во второй руке. Печать её пропустит.','frostbases:builders_chalk')])
stage('spark','Свет без угля','crank cable lamp cell',{
    513:'crank',**row(413,313,213), 223:'lamp facing=up', 314:'cell facing=east'},[
    step(513,[513],'Разверни динамо ручкой к себе. Рядом оставь свободное место.'),
    step(413,[413,313,213],'Присядь и поставь провод вплотную к боку. Стыки появятся сами.','sneak'),
    step(223,[223],'Поставь лампу прямо на провод. Гнездо смотрит на место установки.','hand'),
    step(513,[],'Удерживай правую кнопку на рукояти. Отпусти, когда загорится лампа.','hand','run'),
    step(223,[],'Нет света? Щёлкни по лампе. Проверь провод медным слитком.','copper_ingot','light'),
    step(314,[314],'Добавь ячейку к проводу. Свет продержится и после остановки.','hand','run')])
stage('coal','От мотора к запасу','generator turbo cable battery bank meter',{
    513:'generator',**row(514,414,314,214,313),213:'battery',323:'lamp facing=up',312:'meter facing=north'},[
    step(513,[513],'У мотора две половины. Подключай провод к задней стенке левой половины.'),
    step(514,[514,414,314,214,313],'Соедини тыл с будущим местом батареи. За ней тоже нужен стык.'),
    step(213,[213,323],'Подключай низ аккумулятора. Лампу поставь на отдельное ответвление.'),
    step(513,[],'Уголь положи в топку. Рычаг на передней панели даст ток.','coal','run'),
    step(323,[],'Запас тратится автоматически, когда мотор стоит.','hand','light'),
    step(312,[312],'Прибор со шкалой показывает запас. Его задняя часть должна касаться кабеля.','hand','run')])
stage('bell','Дверь, провод и звонок','trip bell cable',{
    213:'minecraft:spruce_planks',223:'minecraft:spruce_door facing=north half=lower',233:'minecraft:spruce_door facing=north half=upper',
    323:'trip facing=west',523:'bell', **row(313,413,513)},[
    step(223,[213,223,233],'Для первого звонка годится простая деревянная дверь. Ток не нужен.'),
    step(323,[323],'Поставь концевик сбоку. Его язычок должен смотреть прямо на дверь.'),
    step(523,[313,413,513,523],'Соедини свои приборы проводом снизу. Кистью спрячь кабель. Образец стены возьми во вторую руку.'),
    step(223,[],'Открой дверь. Концевик отзовётся даже в обесточенном доме.','hand','door'),
    step(523,[],'Звонок слышно только рядом. Для громкой тревоги нужен рупор и ток.','','signal')])
stage('lookout','Тревога сама выбирает камеру','lens periscope viewer patrol horn watch geophone dispatch',{
    114:'battery',**row(214,314,414,514),224:'watch',324:'periscope',424:'patrol',524:'viewer'},[
    step(224,[114,214,224],'Поставь заряженную батарею. Смотрящий видит движение перед собой.','copper_ingot','signal'),
    step(324,[314,324],'Поверни объектив ко входу. Подключи его к той же линии, что и датчик.','hand','run'),
    step(424,[414,424],'На пульте прими состав линии. При обрыве ты узнаешь о потере датчика.','sneak','run'),
    step(524,[514,524],'Открой видеопост пустой рукой и включи «По сигналу».','hand','run'),
    step(224,[],'С одной камерой бирки не нужны. Для нескольких назови датчик и камеру одинаково.','name_tag'),
    step(524,[],'Чистый лист во второй руке позволит хозяину сделать один снимок.','paper','signal')])
stage('gate','Управление входом','lock shutter remote pass hatch',{
    113:'cell',**row(213,313,314,414,514),323:'lock',513:'remote facing=north',**floor(223,423),233:'minecraft:stone_bricks',433:'minecraft:stone_bricks'},[
    step(313,[113,213,313],'Проведи кабель под порогом. Батарея удержит замок при обрыве питания.'),
    step(323,[323,223,423,233,433],'Поставь дверь на провод. Для широкого шлюза запитай левую стойку.'),
    step(323,[],'Часами по закрытой одинарной двери можно изменить сторону сдвига.','clock'),
    step(513,[314,414,514,513],'Пульт подключается сзади. Выбери свой замок. За тобой дверь закроется сама.','hand'),
    step(323,[],'Карта гостя действует на один замок. Сейф остаётся закрытым.','frostbases:pass')])
stage('hidden','Стену можно открыть','secret',{
    313:'secret facade=0',323:'gate_leaf kind=secret section=2 facade=0',
    **dict.fromkeys((113,123,213,223,413,423,513,523,133,233,333,433,533),'minecraft:spruce_planks')},[
    step(213,[113,123,213,223,413,423,513,523],'Оставь проход шириной в блок и надёжную опору. Ток не нужен.'),
    step(313,[313,323,133,233,333,433,533],'Вставь створку. По низу нанеси материал стены, по верху — второй ряд.','spruce_planks'),
    step(313,[],'Настрой стук. Касайся верха и низа с небольшой паузой.','sneak','door'),
    step(313,[],'Можно обойтись без стука. Пером отметь тайник, потом рамку с предметом.','feather')])
stage('reserve','Оставь выход освещённым','distributor escape sequencer meter',{
    114:'crank',**row(214,314,413,513,323),313:'distributor',333:'lamp facing=up',523:'lamp facing=up', 412:'cell facing=north'},[
    step(313,[114,214,314,313],'Заведи питание в тыл щитка. Смотри на три рычага со стороны рукояток.'),
    step(333,[323,333],'Верхний рычаг управляет светом в мастерской.','','light'),
    step(523,[413,513,523],'Другой выход питает свет у двери. Две ветки больше нигде не соединяй.','','light'),
    step(412,[412],'Батарея на ветке выхода примет избыток тока и вернёт его при остановке.'),
    step(313,[],'Выключи верхний рычаг. Проверь медью, что пути в обход щитка нет.','copper_ingot','cut'),
    step(523,[],'На выходе останется свет. Если всё погасло, проверь запас и положение рычага.','','light')])
stage('guard','Два рубежа вместо стены','beam snare sentry diffuser',{
    114:'battery',**row(214,314,414,514),224:'beam',221:'minecraft:amethyst_block',211:'minecraft:polished_andesite',
    424:'sentry series=despicable',524:'diffuser series=phineas',413:'snare'},[
    step(224,[114,214,224,211,221],'Луч направь прямо на аметист. Проверь просвет медью.','copper_ingot'),
    step(413,[413],'Петля с нитью работает без тока. Её можно перепрыгнуть.','string'),
    step(424,[314,414,424],'Снегомёт заряди снежками. Сначала прикрой вход от чудовищ.','snowball','run'),
    step(524,[514,524],'Дымовая порция скроет коридор. Выбери выпуск по тревоге. Встань за углом.','frostbases:mist_dose','run'),
    step(524,[],'Проверь сектор и оставь себе выход за угол. Облако заденет своих.','copper_ingot','risk')])
stage('sluice','Налить воду и вернуть её в бак','sluice',{
    115:'cell',**row(215,315),314:'sluice series=phineas',
    **dict.fromkeys([111,211,311,411,511,112,113,114,214,414,512,513,514],'minecraft:glass'),
    **dict.fromkeys([212,312,412,213,313,413],'minecraft:water')},[
    step(314,[115,215,315,314],'Поставь затвор у пола. Вентиль смотрит в тамбур. С тыла подключи питание.'),
    step(314,[112,113,114,214,414,512,513,514,511,411,311,211,111],'Медь покажет щель или объём. Shift + ПКМ — глубина до трёх слоёв. Оставь ряд воздуха над водой.','copper_ingot'),
    step(314,[],'Шесть клеток — шесть вёдер. Включённый затвор растопит и шесть блоков снега.','snow_block','prime'),
    step(314,[313,213,413,312,212,412],'Поверни вентиль. В режиме «Редстоун» подай сигнал. Если ток пропадёт, вода уйдёт.','hand','run'),
    step(314,[],'Снова нажми, чтобы осушить тамбур. Противник может срезать тягу ножницами.','shears','drain')])
stage('patrol','Датчик закрывает дверь и зовёт на пост','watch horn lock patrol escape diffuser viewer beam',{
    114:'battery',**row(214,314,414,514,213,212,112,413,412,512),
    122:'watch',222:'patrol',224:'horn',324:'lock',424:'escape',524:'diffuser facing=north',
    422:'lens facing=west',522:'viewer'},[
    step(222,[114,214,213,212,112,122,222],'Проведи одну линию от батареи к датчику и посту. Все приборы поставь сам.'),
    step(224,[224],'Подключи рупор. На посту открой «Связи». Пробный звонок проверит только звук.','hand','signal'),
    step(424,[314,324,414,424],'Поставь аварийный рычаг сбоку замка. Включи режим «Тревога». При сигнале он закроет дверь.','hand','run'),
    step(524,[514,524],'Дай колбе смолу или мёд. Выбери «Тревога». Янтарь замедляет добычу и хозяину.','frostbases:resin_dose','risk'),
    step(522,[413,412,422,512,522],'Добавь камеру и экран. Включи «По сигналу». Заряд батареи смотри в «Связях».','hand','signal'),
    step(424,[],'После тревоги отойди от струи и верни рычаг вверх. Дверь сама не откроется.','hand','stop')])
stage('seal','Покинуть убежище','last_seal builders_chalk',{
    113:'battery',**row(213,313),323:'last_seal',413:'core',**wood(215,315,415,225,325,425,235,335,435)},[
    step(413,[413,215,315,415,225,325,425,235,335,435],'Печать разрушает личные постройки после регистрации. Общие отметь мелом.','frostbases:builders_chalk'),
    step(323,[113,213,313,323],'Запитай печать. Осмотри границы. Для сверки возьми алмазы или око Эндера.','diamond'),
    step(323,[],'Спишется только выбранная плата. До нуля можно прервать отсчёт пустой рукой.','hand','risk'),
    step(335,[],'Уходи за пределы дома. После нуля отмены нет. Не доверяй укрытию внутри.','','risk')])

(ROOT/'frostbases').mkdir(exist_ok=True)
(ROOT/'frostbases/lessons.json').write_text(json.dumps(LESSONS,ensure_ascii=False,indent=2)+'\n','utf8')
for loc in ('ru_ru','en_us'):
    path=ASSETS/'lang'/(loc+'.json')
    lang={k:v for k,v in json.loads(path.read_text('utf8')).items() if not k.startswith('frostbases.ponder.bench_')}
    lang.update(LANG)
    path.write_text(json.dumps(lang,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
print(len(LESSONS),'workshop demonstrations')
