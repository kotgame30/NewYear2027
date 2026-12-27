"""Build the offline player and evidence pages using the actual local documents.
Only the small Markdown subset used by D03 is supported.
"""
import argparse,html,json,re,os,zipfile,hashlib
from pathlib import Path as P

here=P(__file__).parent.resolve()
area=here.parent
pages={
    'PLAY':('Запуск','portal'),
    'CHANGELOG':('Обновление','gate'),
    'SOUNDS':('Звук','lampTrue'),
    'LOOT':('Бочки','steam'),
    'ART_DIRECTION':('Референсы','pathway'),
    'QA':('Проверки','elm'),
    'AUDIT':('Исходник W11','garden'),
    'BUILD':('Сборка','lift'),
    'INTEGRATION':('Интеграция','well'),
}
he=html.escape

def url(base,out,path):
    special={'Start-Glassier.cmd','Glassier-D03-Guest.mrpack'}
    if path in special:target=out.parent/'delivery'/path
    elif path.endswith('.md') and path[:-3] in pages:return path[:-3]+'.html'
    else:
        assert not path.startswith(('http:','https:','file:','//','/'))
        target=(base/path).resolve()
    assert target.is_file() and target.stat().st_size,target
    return he(os.path.relpath(target,out).replace('\\','/'))

def markdown(file,out):
    lines=file.read_text('utf-8-sig').splitlines()
    def inline(text):
        chunks=re.split(r'(\x60[^\x60]+\x60|\*\*[^*]+\*\*|\[[^\]]+\]\([^)]+\))',text)
        for i,k in enumerate(chunks):
            if i%2==0:chunks[i]=he(k)
            elif k[0]==chr(96):chunks[i]='<code>'+he(k[1:-1])+'</code>'
            elif k[0]=='*':chunks[i]='<strong>'+inline(k[2:-2])+'</strong>'
            else:
                label,to=k[1:-1].split('](')
                chunks[i]='<a href="'+url(file.parent,out,to)+'">'+he(label)+'</a>'
        return ''.join(chunks)
    first=lines.pop(0)
    assert first.startswith('# ')
    contents=[]
    chunks=[]
    while lines:
        s=lines.pop(0).strip()
        if not s:continue
        if s.startswith('## '):
            idx='s'+str(1+len(contents))
            contents.append('<a href="#'+idx+'">'+he(s[3:])+'</a>')
            chunks.append('<h2 id="'+idx+'">'+inline(s[3:])+'</h2>')
        elif s.startswith('### '):
            chunks.append('<h3>'+inline(s[4:])+'</h3>')
        elif s.startswith(chr(96)*3):
            block=[]
            while lines and lines[0].strip()!=chr(96)*3:block.append(lines.pop(0))
            assert lines.pop(0)==chr(96)*3
            chunks.append('<pre><code>'+he('\n'.join(block))+'</code></pre>')
        elif s.startswith('|'):
            rows=[s]
            while lines and lines[0].startswith('|'):rows.append(lines.pop(0))
            assert '---' in rows.pop(1)
            chunks.append('<div role="region" aria-label="Таблица" tabindex="0" class="grid"><table>')
            length=0
            for i,row in enumerate(rows):
                cols=row.strip('|').split('|')
                if i==0:length=len(cols)
                assert length==len(cols),row
                tag='th' if i==0 else 'td'
                chunks.append('<tr>'+''.join('<'+tag+'>'+inline(c.strip())+'</'+tag+'>' for c in cols)+'</tr>')
            chunks.append('</table></div>')
        elif re.match(r'^(\d+\.|-)\s',s):
            tag,pat=('ul',r'^-\s') if s.startswith('-') else ('ol',r'^\d+\.\s')
            rows=[s]
            while lines and re.match(pat,lines[0]):rows.append(lines.pop(0))
            chunks.append('<'+tag+'>'+''.join('<li>'+inline(re.sub(pat,'',row))+'</li>' for row in rows)+'</'+tag+'>')
        else:chunks.append('<p>'+inline(s)+'</p>')
    return he(first[2:]),''.join(contents),'\n'.join(chunks)

def sounds(lab,out):
    group={'Оранжерея':['dome','bloom','pipe','whistle'],
           'Механизмы':['ratchet','lift','furnace','rack'],
           'Обитатели':['snap','pot','bird','ink','prism'],
           'Стекольщик':['edge','lens','crack']}
    lib=out/'audio'
    lib.mkdir(exist_ok=True)
    mod=lab/'patch'/'Nocturne.jar'
    with zipfile.ZipFile(mod) as z:
        def entry(path):return z.read('assets/fwnocturne/'+path)
        texts=json.loads(entry('lang/ru_ru.json'))
        assert {k for a in group.values() for k in a}=={k[8:] for k in texts if k.startswith('d03.sub.')}
        table=[he('Эти 16 звуков взяты из собранного мода. Нажмите на название, чтобы услышать исходный эффект без игровой обработки. В игре расстояние, высота звука и громкость меняются.')]
        nav=[]
        for i,(name,keys) in enumerate(group.items()):
            idx='s'+str(i+1)
            nav.append('<a href="#'+idx+'">'+name+'</a>')
            table.append('<h2 id="'+idx+'">'+he(name)+'</h2><section class="keys">')
            for k in keys:
                data=entry('sounds/'+k+'.ogg')
                path=lib/(k+'.ogg')
                if path.exists():assert path.read_bytes()==data
                else:path.write_bytes(data)
                table.append('<button aria-pressed="false" data-src="audio/'+k+'.ogg"><span aria-hidden="true">▷</span>'+he(texts['d03.sub.'+k])+'</button>')
            table.append('</section>')
        table.append('<p id="status" role="status" aria-live="polite"></p>')
    return 'Звуки Оранжереи',''.join(nav),'\n'.join(table)


def plates(output,summary):
    # Correspondence with the approved visual sheets. Selecting a tile opens
    # the current in-game shot beside its own source. Never convert or copy originals.
    page=(output/'index.html').read_text('utf8')
    shots=json.loads(re.search('^const data=(.+);$',page,re.M)[1])
    refs=json.loads((area/'references.json').read_text('utf8'))
    intro=next((k for k in refs if k.endswith('00-Approved-Concept.png')),None)
    tiles=[]
    def select(group,label,*choices):
        for key in choices:
            item=next((v for v in shots if v['id']==key and v['key']==group),None)
            if item is not None and item['ref']:
                tiles.append((item,label));return
    toc='<a href="#plates">Листы и кадры</a>'
    items=['<h2 id="plates">Листы и кадры</h2>']
    if intro:
        p=P.home()/'Documents'/intro
        if p.is_file() and hashlib.sha256(p.read_bytes()).hexdigest()==refs[intro]['sha256']:
            items.append('<p><a href="'+he(p.resolve().as_uri())+'">00 · Утверждённое описание</a>. На карточках ниже показаны кадры Minecraft. Нажмите на кадр, чтобы открыть его рядом с исходной иллюстрацией.</p>')
    select('L','Фонарь у воды','water','lampTrue')
    select('01','Зимний сад','pathway','garden')
    select('02','Сквозь линзу','well')
    select('03','Питомник','gables','upper')
    select('04','Нижние гряды','lower')
    select('05','Котельная','ignition')
    select('06','Отвод пара','steam')
    select('07','Стекольная мастерская','sunbeam')
    select('08','Два отражателя','gate')
    select('09','Арена под куполом','elm')
    select('10','Зеркальные рамы','mirror')
    select('11','Спуск к корням','arcade')
    select('12','Общий вид','ridge','terraces','roofs','evening-glassSky','start')
    for i,(tag,label) in enumerate(zip(['snap','pot','bird','ink','prism'],['Щёлкун','Горшечник','Стеклянный Клёст','Клякса','Витражница']),1):
        select('M0'+str(i),label,'model-'+tag)
    select('B01','Стекольщик','model-glazier')
    select('B02','Дистанция','stroke-5','first-boss')
    select('B03','Взмах резца','stroke-14','duel-2')
    select('B04','Вторая фаза','shard-28','ray-24','duel-4')
    select('B05','Финал боя','silver-26','strike-23','done-boss')
    if not tiles:return summary
    items.append('<div class="plates">')
    for shot,label in tiles:
        img=shot['after']
        assert (output/img).is_file()
        code='Ваш кадр' if shot['key']=='L' else ('Моб ' if shot['key'][0]=='M' else 'Босс ' if shot['key'][0]=='B' else 'Зал ')+shot['key'][-2:]
        items.append('<a href="index.html?ref#'+he(shot['id'])+'"><img loading="lazy" src="'+he(img)+'" alt=""><span>'+he(code)+'</span>'+he(label)+'</a>')
    items.append('</div>')
    name,nav,body=summary
    return name,toc+nav,body.replace('<h2 id="s1">',''.join(items)+'<h2 id="s1">',1)

def generate(lab,output,preview):
    index=lab/'proof/release-sessions.json'
    have={k:v for k,v in pages.items() if k=='SOUNDS' or (area/(k+'.md')).is_file() or k=='LOOT' and index.is_file()}
    if not preview:assert len(have)==len(pages)
    template=(here/'guide.html').read_text('utf-8-sig')
    for key,(title,hero) in have.items():
        if key=='LOOT':
            from ledger import render
            name,sections,body=render(lab,output,index)
        else:name,sections,body=sounds(lab,output) if key=='SOUNDS' else markdown(area/(key+'.md'),output)
        if key=='ART_DIRECTION':name,sections,body=plates(output,(name,sections,body))
        assert (output/'stills/D03'/(hero+'.png')).is_file()
        links=['<a href="index.html">Кадры</a>']
        if (output/'MAP.html').is_file():links.append('<a href="MAP.html">Карта</a>')
        for k,(label,_) in have.items():
            if k=='AUDIT' and key not in ('QA','AUDIT','INTEGRATION'):continue
            links.append('<a href="'+k+'.html"'+(' aria-current="page"' if k==key else '')+'>'+he(label)+'</a>')
        values={'PAGE':name,'URLS':''.join(links),'HERO':hero,'NAV':sections,'BODY':body,'SECTION':title}
        doc=template
        for k,v in values.items():doc=doc.replace('@@'+k+'@@',v)
        assert not re.search('@@[A-Z]+@@',doc)
        (output/(key+'.html')).write_text(doc,'utf8')
        print(key,len(body))
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('output',type=P)
    a.add_argument('--preview',action='store_true')
    args=a.parse_args()
    generate(args.lab.resolve(),args.output.resolve(),args.preview)
