"""Read the actual local proof index. An inspection aid, independent of the launcher."""
import json,re,html,os,hashlib,sys
from pathlib import Path as P
import nbtlib
here=P(__file__).resolve().parents[1]
sys.path.insert(0,str(here))
from verify import typed,compare
esc=html.escape

def read(path):return json.loads(path.read_text('utf-8-sig'))
def digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def bypos(rows):return {tuple(r['pos']):r for r in rows}
def slots(record):
    a=nbtlib.parse_nbt(record['nbt'])
    assert 'LootTable' not in a and a['id']=='minecraft:barrel'
    data={int(s['Slot']):s for s in a['Items']}
    assert len(data)==len(a['Items']) and all(0<=i<27 for i in data)
    return data

labels={'arrow':'Стрела','coal':'Уголь','cooked_salmon':'Жареный лосось',
        'redstone':'Красная пыль','bread':'Хлеб','lapis_lazuli':'Лазурит',
        'torch':'Факел','experience_bottle':'Пузырёк опыта','gold_ingot':'Золотой слиток',
        'cooked_chicken':'Жареная курица','leather':'Кожа','iron_ingot':'Железный слиток',
        'iron_nugget':'Кусочек железа','amethyst_shard':'Осколок аметиста',
        'golden_apple':'Золотое яблоко','baked_potato':'Печёный картофель','string':'Нить',
        'golden_carrot':'Золотая морковь','potion':'Зелье','healing':'Лечение',
        'fire_resistance':'Огнестойкость'}
def item(s):
    k=str(s['id']).removeprefix('minecraft:')
    name=labels.get(k,k)
    if k=='potion':
        kind=str(s.get('components',{}).get('minecraft:potion_contents',{}).get('potion','')).removeprefix('minecraft:')
        if kind:name+=' · '+labels.get(kind,kind)
    return esc(name)+' × '+str(int(s.get('count',1)))
def coords(pos):return ' '.join(map(str,pos))
def matrix(a,b):
    one,two=slots(a),slots(b)
    assert all(i in two and typed(two[i])==typed(s) for i,s in one.items())
    pieces=['<div class="slots" aria-hidden="true">']
    for i in range(27):
        state='same' if i in one else 'fresh' if i in two else 'absent'
        pieces.append(f'<span class="{state}">{i:02}</span>')
    pieces.append('</div><div class="grid" tabindex="0" role="region" aria-label="Содержимое"><table><tr><th>Слот</th><th>Предмет</th><th>Круг</th></tr>')
    for i,s in sorted(two.items()):
        pieces.append(f'<tr><td>{i:02}</td><td>{item(s)}</td><td>'+('1 и 2' if i in one else '2')+'</td></tr>')
    pieces.append('</table></div>')
    return ''.join(pieces)
def render(lab,out,index):
    proof=lab/'proof'
    assert index.resolve().parent==proof.resolve()
    tests=read(index)['tests']
    core=read(here/'baseline.json')
    source=core['raw']
    runtime=lab/'setup/runtime-return'
    path='Frost1211/datapacks/aurora/data/aurora/function/cache/init.mcfunction'
    assert core['hashes'][path]==digest(runtime/path)
    order={n:tuple(map(int,pos.split())) for pos,n in re.findall(r'if loaded (.*?) if block .*cache/(\d+)',(runtime/path).read_text('utf8'))}
    assert sorted(order)==[f'{i:02}' for i in range(1,11)] and set(order.values())==set(bypos(source))
    def url(file,text):
        assert file.is_file() and file.stat().st_size>0
        return '<a href="'+esc(os.path.relpath(file,out).replace('\\','/'))+'">'+esc(text)+'</a>'
    docs=[]
    def find(mode,stock=False,partial=False):
        for t in tests.values():
            if mode==t['mode'] and t['stock']==stock and 'inventory' in t and bool(t.get('partial'))==partial:
                if mode=='steam' and ('footwork' in t or 'partner' in t or not t.get('probe')):continue
                return t
    def load(t,label):
        assert re.fullmatch('[a-zA-Z0-9_-]+',t['tag'])
        file=proof/t['tag']/'inventory.json'
        assert digest(file)==t['inventory']['sha256']
        docs.append(url(file,label))
        return read(file)
    shipped=load(find('smoke'),'Закрытые · сервер')
    compare(source,shipped)
    first=load(find('open',True),'Вскрытие · W11')
    upgraded=load(find('upgrade'),'Вскрытие · D03')
    old=load(find('rollold',True),'Возврат · W11')
    new=load(find('rollnext'),'Возврат · D03')
    compare(first,upgraded);compare(old,new)
    for folder in (find('rollold',True),find('rollnext')):
        compare(first,read(proof/folder['tag']/'before.json'))
    total=lambda rows:sum(len(slots(r)) for r in rows)
    keep=total(first)
    filled=total(new)
    stored=bypos(shipped)
    assert all(row['LootTable'] and 'LootTableSeed' not in nbtlib.parse_nbt(row['nbt']) and not row['Items'] for row in shipped)
    assert set(stored)==set(bypos(first))==set(bypos(new))
    pages=[];toc=[]
    def title(id,text):
        pages.append('<h2 id="'+id+'">'+text+'</h2>')
        toc.append('<a href="#'+id+'">'+text+'</a>')
    title('verdict','Сверка с W11')
    pages.append(f'<p>Все <strong>10 бочек</strong> находятся на исходных местах. В закрытой бочке задана таблица. Поле <code>LootTableSeed</code> отсутствует. Конкретные предметы появляются при первом открытии. Два независимых открытия могут дать разные результаты.</p>')
    pages.append(f'<div class="values"><p><b>10 / 10</b>совпали до открытия</p><p><b>{keep} / {keep}</b>стопок сохранилось</p><p><b>{filled} / {filled}</b>стопок совпало на круге 2</p></div>')
    pages.append('<p>На копии W11 бочки открыли один раз. После установки D03 сравнили то же сохранение вплоть до типов полей, слотов и свойств зелий. Затем запустили штатное пополнение в двух копиях. В обоих случаях свободных слотов стало на '+str(filled-keep)+' меньше. Повторный вызов для того же круга ничего не добавил.</p>')
    subset=[find('open',True,True),find('upgrade',False,True)]
    if all(subset):
        a,b=[load(t,'Смешанное сохранение · '+label) for t,label in zip(subset,['W11','D03'])]
        compare(a,b)
        assert len(a)==10 and sum(bool(row['LootTable']) for row in a)==sum(bool(row['Items']) for row in a)==5
        pages.append('<p>В другой копии W11 открыли половину бочек. Стопок до и после обновления — '+str(total([row for row in a if not row['LootTable']]))+'. Остальные пять бочек сохранили свои таблицы. Поле начального значения не появилось.</p>')
    title('list','Расположение и содержимое')
    menus=next((v for v in tests.values() if 'menus' in v),None)
    if not menus and (proof/'cache-source.json').is_file():
        snapshot=read(proof/'cache-source.json')['tests']
        menus=next(v for v in snapshot.values() if v.get('historicalMenus'))
        assert len(menus['menus'])==11 and digest(proof/menus['tag']/'run.log')==menus['logSHA256']
    def evidence(n,pos):
        if not menus:return ''
        key='box'+n
        record=menus['menus'][key]
        assert list(pos)==record['pos']
        root=proof/menus['tag']
        link='<a href="MAP.html#'+key+'">На карте</a>　' if (out/'MAP.html').is_file() else ''
        return '<p>'+link+url(root/('approach-'+key+'.png'),'Вид от игрока')+'　'+url(root/('menu-'+key+'.png'),'Открытая бочка')+'　·　'+str(record['distance']).replace('.',',')+' блока до клика</p>'
    pages.append('<p>Номера совпадают с функциями Aurora. Нажмите на строку, чтобы увидеть слоты. Мятным отмечено исходное содержимое после открытия, золотом отмечено штатное пополнение W11.</p>')
    if menus:pages.append('<p>Кадры в раскрытых строках показывают отдельный обход в режиме выживания на сборке до заключительных правок лестницы и корней. Содержимое каждого меню сверено с записью именно этого обхода. Набор случайных предметов на фото может отличаться от контрольной таблицы ниже.</p>')
    def panel(n,pos,label,row,refill):
        return ('<details class="bin" id="box'+n+'"><summary><strong>'+n+'</strong> <code>'+coords(pos)+'</code> <span>'+esc(label)+'</span></summary>'
                +'<div>'+matrix(row,refill)+evidence(n,pos)
                +'<details class="raw"><summary>Данные NBT первого и второго круга</summary><pre><code>'+esc(row['nbt'])+'\n\n'+esc(refill['nbt'])+'</code></pre></details></div></details>')
    for n,pos in order.items():
        loot=stored[pos]['LootTable']
        assert core['initial_tables'][coords(pos)]==loot
        pages.append(panel(n,pos,loot,bypos(first)[pos],bypos(new)[pos]))
    a,b,c,d=find('steam',True),find('steam'),find('secondsteam',True),find('secondsteam')
    if all((a,b,c,d)):
        title('line','Тайник паровой ветви')
        pos=(2095,104,-2827)
        sa=load(a,'Пар 1 · W11');sb=load(b,'Пар 1 · D03')
        sc=load(c,'Пар 2 · W11');sd=load(d,'Пар 2 · D03')
        compare(sa,sb);compare(sc,sd)
        for group in (sb,sd):
            compare(source,[s for s in group if tuple(s['pos'])!=pos])
        pages.append('<p>Дополнительная бочка появляется после успешного отвода пара. В обоих прохождениях её содержимое совпало с той же стадией W11.</p>')
        pages.append(panel('11',pos,'Паровая ветвь',bypos(sb)[pos],bypos(sd)[pos]))
        natural=find('secondclocksteam')
        if natural:
            compare(sc,load(natural,'Пар 2 · после 90 минут'))
            pages.append('<p>Та же проверка прошла на сохранении после окончания реального срока ожидания W11.</p>')
    title('evidence','Протоколы')
    if menus:docs.append(url(proof/menus['tag']/'menus.json','Дистанции и слоты'))
    docs.append(url(index,'Общий журнал сверки'))
    pages.append('<ul>'+''.join('<li>'+s+'</li>' for s in docs)+'</ul>')
    return 'Бочки и тайник паровой ветви',''.join(toc),'\n'.join(pages)
