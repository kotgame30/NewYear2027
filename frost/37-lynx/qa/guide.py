"""Static, offline reading view for our six source notes and the measured comparison.
All chart labels are printed too. The page works from file: without fetching data.
"""
from pathlib import Path
from html import escape
import json,re,csv,statistics
HERE=Path(__file__).resolve().parent
TITLES={'README':'Как играть','CHANGELOG':'Изменения','REFERENCES':'Образы Рыси',
        'AUDIT':'Исходный данж','QA':'Результаты','BUILD':'Сборка'}
CODE=chr(96)
TOKENS=re.compile(CODE+'([^'+CODE+']+)'+CODE+r'|\*\*(.+?)\*\*|\[([^\]]+)\]\(([^)]+)\)')
def inline(text):
    pieces=[];at=0
    for m in TOKENS.finditer(text):
        pieces.append(escape(text[at:m.start()]))
        code,bold,label,target=m.groups()
        if code:pieces.append('<code>'+escape(code)+'</code>')
        elif bold:pieces.append('<strong>'+escape(bold)+'</strong>')
        else:
            assert target in {k+'.md' for k in TITLES}|{'inventory.html','../index.html#lampsReference','../index.html#liveLight','../index.html#L7'},target
            link='#'+target[:-3] if target.endswith('.md')else target
            pieces.append(f'<a href="{link}">{escape(label)}</a>')
        at=m.end()
    pieces.append(escape(text[at:]))
    return ''.join(pieces)

def article(key,source,chart,figures=None):
    # All source notes are controlled local text, with no raw HTML allowed.
    body=[];index=[];i=0;rows=source.splitlines()
    assert rows[0].startswith('# ')
    while i<len(rows):
        line=rows[i].strip();i+=1
        if not line:continue
        if line.startswith(CODE*3):
            block=[]
            while i<len(rows) and rows[i].strip()!=CODE*3:
                block.append(rows[i]);i+=1
            assert i<len(rows)
            i+=1
            body+=['<pre tabindex="0"><code>',escape('\n'.join(block)),'</code></pre>']
        elif line.startswith('# '):
            body.append('<h1>'+inline(line[2:])+'</h1>')
            if key=='QA':body.append(chart)
        elif line.startswith('## '):
            anchor=key+'-'+str(len(index)+1)
            label=inline(line[3:])
            index.append(f'<a href="#{anchor}">{label}</a>')
            body.append(f'<h2 id="{anchor}">{label}</h2>')
            if key=='QA' and figures and label in figures:
                body.append(figures[label])
        elif line.startswith('|'):
            table=[line]
            while i<len(rows)and rows[i].startswith('|'):table.append(rows[i]);i+=1
            assert len(table)>=3 and re.fullmatch(r'[|:\-\s]+',table[1])
            body.append('<div class="scroll" tabindex="0"><table>')
            for n,row in enumerate(table):
                if n==1:continue
                kind='th' if n==0 else 'td'
                cells=row.strip('|').split('|')
                if n==0:columns=len(cells)
                assert len(cells)==columns,(key,row)
                body.append('<tr>'+''.join(f'<{kind}>{inline(s.strip())}</{kind}>' for s in cells)+'</tr>')
            body.append('</table></div>')
        elif re.match(r'^(\d+\. |- )',line):
            ordered=line[0].isdigit()
            mark='ol'if ordered else 'ul'
            body.append('<'+mark+'>');i-=1
            while i<len(rows)and re.match(r'^\d+\. 'if ordered else '^- ',rows[i]):
                body.append('<li>'+inline(rows[i].split(' ',1)[1])+'</li>');i+=1
            body.append('</'+mark+'>')
        else:body.append('<p>'+inline(line)+'</p>')
    assert len(index)>=2
    if key=='QA':
        body.insert(1,'<div class="files"><a href="../index.html#L7">Ореол на мосту</a><a href="lenses.json">Замеры света</a><a href="lanterns.json">Блоки фонарей</a><a href="glasswalk.json">Видеопробы света</a><a href="grip.json">Хват фонаря</a><a href="survey/ridge-check.json">Маршрут по склону</a><a href="clearance.json">Просветы пути</a><a href="swept.json">Подвижные детали</a><a href="supports.json">Крепления</a><a href="timing.json">Игровое и реальное время</a><a href="saves.html">Сравнить копии своего мира</a><a href="save-check.json">Контроль чтения</a><a href="awards.json">Награды на шестерых</a><a href="camp.json">Провизия для двоих</a><a href="transfer.json">Перенос сохранения</a><a href="revisions.json">Редакции записей</a><a href="soloDawn-playback.json">Проверка первого видео</a><a href="tourDawn-playback.json">Проверка второго видео</a></div>')
    return (f'<article id="{key}"><aside><div><span>На странице</span>'+''.join(index)+
            f'<a class="source" href="{key}.md" download>Исходник Markdown ↓</a></div></aside><div class="copy">'+
            ''.join(body)+f'<footer><a href="#{key}">К началу раздела ↑</a></footer></div></article>')

def time(s):
    t=round(s*100)
    return f'{t//6000}:{(t//100)%60:02},{t%100:02}'
def plain(s,digits=2):
    return f'{s:.{digits}f}'.replace('.',',')
def comparison(data):
    a,b=data['W11'],data['revision']
    def strip(card):
        return f'<strong>{time(card["egress_s"])}</strong>'
    rooms={'approach_tower':'Тропа и башня','barracks':'Казармы','waterworks':'Водосброс',
           'ravine':'Овраг','airlock':'Порог','court':'Двор Рыси','to_west_stair':'Лестница E3'}
    max_time=max(max(c['portions_s'].values()) for c in (a,b))
    assert all(abs(sum(c['portions_s'][k] for k in rooms)-c['egress_s'])<.001 for c in (a,b))
    bars=[]
    for name,title in rooms.items():
        first,second=[c['portions_s'][name]for c in (a,b)]
        def length(value):return max(.4,100*value/max_time)
        bars.append(f'<div class="segment"><span>{title}</span><div class="lines">'
                    f'<i style="width:{length(first):.2f}%"></i><b style="width:{length(second):.2f}%"></b></div>'
                    f'<span>{time(first)}</span><span>{time(second)}</span></div>')
    return f"""<section class="summary">
<div class="cap">Survival &nbsp; / &nbsp; Двое на маршруте</div><h2>Время до западной лестницы</h2>
<p>По одному полному проходу пары серверных игроков в каждой версии. Оба раза от южной тропы до E3, с шестью открытыми инвентарями. Время в тиках сервера при 20 тиках в секунду.</p>
<div class="score"><div>Исходная W11 {strip(a)}</div><div>Дальний огонь {strip(b)}</div></div>
<div class="legend"><span>W11</span><span>Обновление</span></div>
{''.join(bars)}
<p>В новой версии пара прошла ещё <b>{plain(b['portions_s']['evacuation'])} с</b> по галерее до D1. В W11 этот путь обрывался. Итог от старта до развилки в овраге составил <b>{time(b['total_s'])}</b>.</p>
<div class="files"><a href="convoy.json">Замеры по точкам</a><a href="camp.json">Расход снаряжения</a><a href="survey/events.log">События тестов</a>
<a href="../index.html#routeView">Карта одиночного пути</a></div></section>"""

def performance(folder):
    with (folder/'benchmark.csv').open(encoding='ascii')as f:rows=list(csv.DictReader(f))
    tags=list(dict.fromkeys(r['tag']for r in rows))
    assert len(tags)==2 and len(rows)==30
    a,b=[[r for r in rows if r['tag']==tag]for tag in tags]
    assert [r['place']for r in a]==[r['place']for r in b]
    conditions=[json.loads((folder/(s+'-conditions.json')).read_bytes())for s in [*tags,'brightness']]
    shared=sum(row['overlap'] for row in conditions)
    samples=sum(len(row['other_client_or_renderer_samples'])for row in conditions)
    caption=(f'При {shared} из {samples} опросов обнаружен другой игровой клиент или процесс рендера. '
             'Параллельная нагрузка могла повлиять на результат.' if shared else
             f'За {samples} опросов другие игровые клиенты и рендеры не обнаружены. Интервал опроса 4 секунды.')
    cols=('mean_fps','median_draw_ms','p95_draw_ms')
    def pair(r,s):
        def show(k):return '<td>'+plain(float(r[k]))+'</td><td>'+plain(float(s[k]))+'</td>'
        return '<tr><td>'+escape(r['place'])+'</td>'+''.join(show(k)for k in cols)+'</tr>'
    med=[dict(place='Медиана',**{k:statistics.median(float(r[k])for r in series)for k in cols}) for series in (a,b)]
    light=json.loads((folder/'exposure.json').read_bytes())
    diff=light['lit_minus_unlit']
    return f"""<section class="summary"><div class="cap">Клиент &nbsp; / &nbsp; 1280 × 720</div>
<h2>Скорость отрисовки</h2><p>В каждой паре слева W11, справа Дальний огонь. D2 показывает весь мост, Rail — крупный план фонарей в сумерках. Лимит 90 кадров/с. {caption}</p>
<div class="scroll" tabindex="0"><table class="metrics">
<tr><th rowspan="2">Камера</th><th colspan="2">Кадров/с</th><th colspan="2">Отрисовка, мс · p50</th><th colspan="2">Отрисовка, мс · p95</th></tr>
<tr>{'<th>W11</th><th>Новая</th>'*3}</tr>{''.join(pair(r,s)for r,s in zip(a,b))}{pair(*med)}</table></div>
<p>Отдельная проверка слоя света прошла в {light['sites']} точках. Между сериями менялась только видимость ореолов. На каждом месте чередовались четыре отрезка. Измерено {light['frames']} кадров.</p>
<p>Медианная разница между включённым и выключенным слоем составила <b>{plain(diff['fps'])} кадров/с</b> и <b>{plain(diff['median_draw_ms'],3)} мс</b> по времени отрисовки кадра. Эти значения относятся к испытательной машине.</p>
<div class="files"><a href="benchmark.csv">Сравнение версий</a><a href="exposure.csv">Свет по сериям</a><a href="../index.html#L7">Посмотреть свечение</a></div></section>"""

def equipment(folder):
    two=json.loads((folder/'camp.json').read_bytes())
    locations={'start':('Trail','Начало тропы'),'A6':('A6','Выход с заставы'),'B8':('B8','Выход из казарм'),
               'C7':('C7','Выход из водосброса'),'threshold':('threshold','Перед двором'),
               'E2':('E2','На арене'),'D1exit':('D1exit','Возврат к D1')}
    views=[]
    group=[(two,'1','Пара · первый'),(two,'2','Пара · второй')]
    for index,(payload,person,title)in enumerate(group):
        supply=payload['gear'][person]
        assert list(supply)==list(locations)
        rows=[]
        for key,(target,label) in locations.items():
            value=supply[key]
            def item(stat):
                maximum=supply['start'][stat]
                qty=value[stat]
                assert 0<=qty<=maximum
                return f'<td><div class="durability"><span>{qty}</span><meter min="0" max="{maximum}" value="{qty}" aria-label="{qty} из {maximum}"></meter></div></td>'
            rows.append(f'<tr><td><a href="../index.html#trail-{target}">{label}</a></td>'+''.join(item(s) for s in ('sword','shield','armor','steak'))+'</tr>')
        count=supply['start']['steak']-supply['D1exit']['steak']
        views.append(f"""<details class="figures"{" open"if index==0 else ""}><summary>{title} · {time(payload["total_s"])} · стейков съедено {count}</summary>
<div class="scroll" tabindex="0"><table><tr><th>Отметка</th><th>Мечи</th><th>Щиты</th><th>Броня</th><th>Стейки</th></tr>
{''.join(rows)}</table></div></details>""")
    return f"""<div class="reserves"><p>Остаток прочности в единицах по всем экземплярам предмета у игрока. Ссылки ведут к тем же местам в отдельной записи полного маршрута. Проверка запасов проводилась на выделенном сервере без видеозаписи.</p>
{''.join(views)}
<div class="files"><a href="camp.json">Путь вдвоём</a></div></div>"""

def wallclock(folder):
    clocks=json.loads((folder/'timing.json').read_bytes())
    rows=[]
    for key,label in (('campAlone','Все комнаты'),('paceFree','В обход')):
        result=clocks[key]['meter']
        assert result['frames']>0 and result['samples']>0
        na=result['overlap']
        rows.append(f"""<tr><td>{label}</td><td>{time(result['game_s'])}</td><td>{time(result['actual_s'])}</td>
<td>{plain(result['average_tps'])}</td><td>{plain(result['fps'])}</td>
<td>{plain(result['gap_ms'][1])}</td><td>{plain(result['gap_ms'][2])}</td>
<td>{result['over_100_ms']}</td><td>{na} / {result['samples']}</td></tr>""")
    return f"""<details class="figures" open><summary>Часы клиента и сервера</summary>
<div class="scroll" tabindex="0"><table><tr><th>Путь</th><th>Игровое время</th><th>По часам</th><th>Тиков/с</th><th>Кадров/с</th><th>p95, мс</th><th>p99, мс</th><th>Дольше 100 мс</th><th>Совпадения</th></tr>
{''.join(rows)}</table></div>
<p>Интервалы между отрисованными кадрами сняты на двух полных маршрутах без видеозаписи при ограничении в 45 кадров/с. 95 и 99 процентов интервалов не превысили соответственно p95 и p99. Последний столбец показывает, в скольких опросах раз в четыре секунды был виден ещё один клиент Minecraft или рендер.</p>
<div class="files"><a href="timing.json">Все интервалы и отметки</a><a href="survey/campAlone-meter.csv">Отрисовка на полном пути</a><a href="survey/paceFree-meter.csv">Отрисовка в обход</a></div></details>"""

def build(folder,preview=False):
    chart=comparison(json.loads((folder/'convoy.json').read_bytes()))
    figures={}
    if not preview:
        figures={'Поход с обычной едой':equipment(folder)}
    template=(HERE/'guide.html').read_text('utf8')
    content=[]
    for key in TITLES:
        content.append(article(key,(folder/(key+'.md')).read_text('utf8'),chart,figures))
    menu=''.join(f'<a data-doc="{key}" href="#{key}">{text}</a>'for key,text in TITLES.items())
    source=template.replace('@@MENU@@',menu).replace('@@ARTICLES@@','\n'.join(content))
    assert not re.search('@@(ARTICLES|MENU)@@',source)
    (folder/'guide.html').write_text(source,'utf8')
    print('Reading copy',len(content),'documents',len(source),'characters')
