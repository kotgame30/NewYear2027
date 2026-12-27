"""Assemble an offline, no-network comparison of original game captures."""
from common import *
import re,base64,csv
from ledger import ledger
import locker,trailmap,acoustic,tactics,photos,guide,cadence,instruments,saves,sunset
from journal import compile_journal

ART=P(os.environ.get('LYNX_SHEETS',P.home()/'Documents/FrostWar-Lynx-Decor-Codex-20261221/inputs'))
REF=P(os.environ.get('LYNX_PLANS',ROOT.parent/'BlueTrace-V2/refs'))
CAST=['snow_hound','watchman','ice','moth','toad','lamplighter','watchman_chief','toad_chief']
PLATES=['Разрез перевала','Застава и казармы','Водосброс и овраг','Подходы к арене',
        'Застава','Казармы','Водосброс','Насосная','Овраг','Арена','Общий набор','Механизмы']
ZONES=['Застава','Казармы','Водосброс','Овраг','Арена','Модели и снаряжение','Свет фонарей']
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()

LIGHTS=[
    ('A1b','Фонарь заставы','Светлое ядро под стеклом. На камень вокруг опоры ложится тёплый янтарный ореол.'),
    ('A4b','На цепи в оружейной','У малого подвеса тот же рисунок света. Размер ореола зависит от ширины стекла и расстояния до него.'),
    ('B3b','Кровати караула','Обычные фонари на стенах казарм получают такую же мягкую подсветку, как медные фонари на столбах.'),
    ('C5b','Насосная','Тёплый огонь под балкой выделяется на холодном камне и рядом с трубами.'),
    ('E2b','Фонарь двора','Перед входом в бой свет горит. Второй кадр проверяет погасшее состояние.'),
    ('Occluded','За камнем','Для этой проверки в тестовой копии перед фонарём поставили глухой экран. Ореол за ним исчезает.'),
    ('Rail','У водопада','На перилах нижнего моста остались прежние медные фонари. В сумерках у стекла видно тёплое ядро, за оправой свет постепенно рассеивается.')]
def compile_data(before,after,start,cast,target=None,lens=None):
    rows=[]
    def picture(base,folder,name):
        source=RUN/base/(name+'.png')
        assert source.is_file() and source.stat().st_size>1024,source
        if target:
            dest=target/folder/source.name
            if dest.exists():assert sha(source)==sha(dest)
            else:shutil.copyfile(source,dest)
        return name
    for line in (HERE/'captions.tsv').read_text('utf8').strip().splitlines():
        ident,title,text=line.split('\t')
        group='ABCDEM'.index(ident[0])
        if group==5:
            key=CAST[int(ident[1:])-1]
            pairs=[(picture(start,'before',f"cast-{key.replace('_chief','')}-{i}"),
                    picture(cast,'after',f'cast-{key}-{i}'))for i in (20,42,58)]
        else:
            views=[ident+s for s in ('','a','b','c')if(RUN/before/(ident+s+'.png')).exists()]
            pairs=[(picture(before,'before',key),picture(after,'after',key))for key in views]
        rows.append(dict(group=group,id=ident,title=title,text=text,views=pairs))
    assert len(rows)==40 and sum(len(r['views'])for r in rows[:32])==70
    if lens:
        for i,(ident,title,text)in enumerate(LIGHTS):
            pairs=[]
            for key in ([ident,'Extinguished'] if ident=='E2b' else [ident]):
                tag='light-'+key
                for folder,suffix in [('before','-off'),('after','')]:
                    source=RUN/lens/(key+suffix+'.png')
                    assert source.is_file()and source.stat().st_size>1024,source
                    if target:shutil.copyfile(source,target/folder/(tag+'.png'))
                pairs.append((tag,tag))
            rows.append(dict(group=6,id='L'+str(i+1),title=title,text=text,views=pairs))
    refs=[]
    for i,desc in enumerate(PLATES):
        image,=sorted((REF if i<4 else ART).glob(f'{(i if i<4 else i-4)+1:02}-*.png'))
        assert image.stat().st_size>10000
        if target:shutil.copyfile(image,target/'refs'/image.name)
        refs.append((image.name,desc))
    actors=['SnowHound-Codex-20261221/output/ref.png','Watchman-Codex-20261221/Frost-War-Lantern-Watchman-New-Reference.png',
            'Ledolaz-Codex-20261221/Frost-War-Ledolaz-Reference.png','Blizzard-Moth-Codex-20261221/04-Blizzard-Moth.png',
            'Sluice-Toad-Codex-20261221/Frost-War-Sluice-Toad-Reference.png']
    for i,relative in enumerate(actors):
        source=ART.parents[1]/('FrostWar-'+relative)
        assert source.is_file(),source
        name=f'actor-{i+1}.png'
        if target:shutil.copyfile(source,target/'refs'/name)
        refs.append((name,rows[32+i]['title']))
    # Owner-supplied light example is a private review aid, never a game asset.
    glass_sample=RUN/'light-reference.png'
    if glass_sample.is_file():
        assert sha(glass_sample)=='106009fcb63748075a5de35682c000cc09e676005e7a1088a10c4600c236e2b5'
        if target:shutil.copyfile(glass_sample,target/'refs'/glass_sample.name)
        refs.append((glass_sample.name,'Пример свечения · кадр Романа'))
    sounds=[]
    with zipfile.ZipFile(RUN/'stage/BlueTrace.jar')as z:
        prefix='assets/bluetrace/'
        translations=json.loads(z.read(prefix+'lang/ru_ru.json'))
        for key,row in json.loads(z.read(prefix+'sounds.json')).items():
            assert re.fullmatch(r'[a-z_]+',key)
            clip=z.read(prefix+'sounds/'+key+'.ogg')
            assert clip.startswith(b'OggS')
            if target:(target/'sounds'/(key+'.ogg')).write_bytes(clip)
            sounds.append((key,translations[row['subtitle']]))
    assert len(sounds)==16
    lenses=json.loads((RUN/lens/'lenses.json').read_bytes())if lens else {}
    return dict(items=rows,zones=ZONES,sounds=sounds,refs=refs,lenses=lenses)

def index(path,data):
    template=(HERE/'gallery.html').read_text('utf8')
    if 'inline' in data:
        template=re.sub('<nav>.*?</nav>', '<div class="word">СВЕТ ФОНАРЕЙ</div>',template)
        template=template[:template.index('<section class="shelves"')]+template[template.index('<footer>'):]
        template=template.replace('Рысь · Дальний огонь','Синий дозор · Рысь').replace('<select id="zone"','<select hidden id="zone"')
        if 'sunset'in data:
            template=template.replace('<div class="word">СВЕТ ФОНАРЕЙ</div>','<a class="word" href="#lampsReference">ОБРАЗЕЦ И ИГРА ↓</a>')
        elif 'evening'in data:
            example=data.pop('evening')
            section="""
<section id="lampsReference">
<h2>Свет в сумерках</h2>
<p class="muted">У стекла тёплое светлое ядро. За краем оправы свет рассеивается. Форма, текстура и крепление фонаря на мосту остались прежними.</p>
<div class="lightPair">
<figure><figcaption>Присланный образец</figcaption><img loading="lazy" src="data:image/png;base64,%%REF%%" alt="Пример тёплой подсветки у стены воды"></figure>
<figure><figcaption>Рысь · нижний мост, сумерки</figcaption><img loading="lazy" src="data:image/png;base64,%%GAME%%" alt="Фонари на мосту напротив водопада"></figure>
</div>
</section>
"""
            template=template.replace('<footer>',section.replace('%%REF%%',example[0]).replace('%%GAME%%',example[1])+'<footer>')
            template=template.replace('<div class="word">СВЕТ ФОНАРЕЙ</div>','<a class="word" href="#lampsReference">ОБРАЗЕЦ И СУМЕРКИ ↓</a>')
        template=template.replace('<footer>', '<footer><span>Включить и выключить ореол можно кнопками под кадром. Листайте места стрелками ← →.</span>')
        template=template.replace('<title>Рысь • Дальний огонь','<title>Рысь • Свет фонарей')
    template=template.replace('__TRAIL_SCRIPT__','' if 'inline'in data else (HERE/'trailmap.js').read_text('utf8'))
    template=template.replace('__PLATES__','' if 'inline'in data else (HERE/'plates.js').read_text('utf8'))
    for token,filename in [('__LAMP_FLIGHT__','glassview.html'),('__LAMP_SCRIPT__','glassview.js')]:
        template=template.replace(token,(HERE/filename).read_text('utf8')if 'lightWalk'in data else '')
    if 'lightWalk'not in data:
        template=re.sub('<a hidden href="#liveLight".*?</a>', '', template)
        template=template.replace(" $('compareFlight').hidden=!(light&&data.lightWalk);",'')
    if 'sunset'in data:
        marker='<footer>' if 'inline'in data else '<section id="reference">'
        assert marker in template
        template=template.replace(marker,(HERE/'sunset.html').read_text('utf8')+marker)
        template=template.replace('__SUNSET_PICKER__',(HERE/'sunset.js').read_text('utf8'))
    else:template=template.replace('__SUNSET_PICKER__','')
    content=template.replace('__LEDGER__',json.dumps(data,ensure_ascii=False).replace('</','<\\/'))
    path.write_text(content,'utf8')
    check=sp.run(['node','--check','-'],input=content.split('<script>')[1].split('</script>')[0].encode())
    check.check_returncode()

def lights_only(lens,film=None):
    from lenses import run
    run(lens,True)
    photos={};items=[]
    for i,(ident,title,text)in enumerate(LIGHTS):
        pairs=[]
        for key in ([ident,'Extinguished'] if ident=='E2b' else [ident]):
            tag='light-'+key
            for folder,suffix in [('before','-off'),('after','')]:
                src=RUN/lens/(key+suffix+'.png')
                photos[f'{folder}/{tag}.png']=base64.b64encode(src.read_bytes()).decode('ascii')
            pairs.append((tag,tag))
        items.append(dict(group=6,id='L'+str(i+1),title=title,text=text,views=pairs))
    target=RUN/'FrostWar-Lynx-Lights.html'
    board=dict(items=items,entry='L7',zones=ZONES,inline=photos,lenses=json.loads((RUN/lens/'lenses.json').read_bytes()))
    if (RUN/'light-reference.png').is_file():
        source=RUN/'light-reference.png'
        assert sha(source)=='106009fcb63748075a5de35682c000cc09e676005e7a1088a10c4600c236e2b5'
        if film:assert (RUN/film/'client.sha256').read_bytes()==(RUN/lens/'client.sha256').read_bytes()
        if (RUN/lens/'RailSide.png').exists():
            board['sunset']=dict(example='data:image/png;base64,'+base64.b64encode(source.read_bytes()).decode('ascii'),places=sunset.shots(lens))
        else:
            board['evening']=[base64.b64encode(f.read_bytes()).decode('ascii') for f in (source,RUN/lens/'Rail.png')]
    index(target,board)
    print('Independent page',len(photos),'real game captures',target)

def illuminated(target,film):
    source=RUN/'glasswalk.mp4'
    report=json.loads(source.with_suffix('.json').read_bytes())
    assert report['sha256']==sha(source)
    assert report['on']==film and report['off']=='glassDark'
    assert all(sha(RUN/(k+'.log'))==v for k,v in report['sessions'].items())
    assert all(s['gain_frames']>=s['length']*.85 and s['core_min_median_max'][1]>5 for s in report['scenes'])
    proof=target/'proof'
    proof.mkdir(exist_ok=True)
    for ext in ('.csv','.json'):
        shutil.copyfile(source.with_suffix(ext),proof/('glasswalk'+ext))
    shutil.copyfile(source,target/source.name)
    with (proof/'glasswalk.csv').open(encoding='ascii')as stream:
        samples=list(csv.DictReader(stream))
    assert len(samples)==report['frames']==sum(c['length'] for c in report['scenes'])
    assert [int(r['frame'])for r in samples]==list(range(len(samples)))
    report['x']=[round(float(r['x'])) for r in samples]
    return report

def bundle(tag,views,cast,solo,film,bench,lens='glassVale',tour='tourDawn',ridge='ridgeReturn',stock='stockReturn'):
    target=RUN/tag
    assert target.parent==RUN and re.fullmatch('[a-zA-Z0-9-]+',tag)
    assert not target.exists()
    init(target)
    for folder in ('before','after','proof','refs','sounds'):
        (target/folder).mkdir()
    photos.report('baseline4',views)
    data=compile_data('baseline4',views,'cast0',cast,target,lens)
    if (target/'refs/light-reference.png').exists():
        data['sunset']=dict(example='refs/light-reference.png',places=sunset.shots(lens,target))
    data['journal']=compile_journal(solo,target)
    data['detour']=compile_journal(tour,target,alternate=True)
    data['signals']=acoustic.inspect(solo)
    data['cues']=[json.loads((target/f/'walk.json').read_bytes())['cues'] for f in ('trail','detour')]
    assert sum(v['events']for v in data['signals'].values())==len(data['cues'][0])
    assert all(key in data['signals'] for stream in data['cues']for _,key in stream)
    data['combats']=tactics.marks(solo)
    data['otherCombats']=tactics.marks(tour)
    proof=target/'proof'
    cadence.combine([solo,tour])
    for key in (solo,tour):
        shutil.copyfile(RUN/key/'stride.csv',proof/(key+'-stride.csv'))
        audit=RUN/key/'playback.json'
        encoded=target/('trail'if key==solo else 'detour')/'walk.json'
        assert json.loads(audit.read_bytes())['sha256']==json.loads(encoded.read_bytes())['sha256']
        shutil.copyfile(audit,proof/(key+'-playback.json'))
    data['track']=trailmap.track(solo,json.loads((RUN/solo/'journey.json').read_bytes()))
    data['trackTwo']=trailmap.track(tour,json.loads((RUN/tour/'journey.json').read_bytes()))
    shutil.copyfile(RUN/tour/'tactics.json',proof/'detour-tactics.json')
    shutil.copyfile(RUN/solo/'steps.csv',proof/'steps.csv')
    shutil.copyfile(RUN/tour/'steps.csv',proof/'alternate.csv')
    relative=[
        'cadence.json','audio.json','guest.json','photos.json','repeat.json','transfer.json','night.json','convoy.json','camp.json','awards.json','timing.json','clearance.json','swept.json','supports.json','grip.json','save-check.json','economy.json','glass.json','lanterns.json',lens+'/lenses.json',cast+'/carried.json','topology.json','after/comparison.json','after/storage.json','after/lucky.json','after/deferred.json',
        'after/progress.json','after/chunks.json','firstBoot/report.json',
        solo+'/tactics.json',solo+'/journey.json',solo+'/journey.log',
        'arena.json','paces.json',
        'stage/SHA256SUMS.txt','delivery/SHA256SUMS.txt']
    if 'sunset'in data:relative.append(lens+'/sunset.json')
    for name in relative:
        source=RUN/name
        outname=source.name if not name.startswith('stage/')else 'modules.sha256'
        shutil.copyfile(source,proof/outname)
    assert bench=='none'
    for trial in (solo,tour):
        file=RUN/trial/'render.json'
        read=json.loads(file.read_bytes())
        assert len(read['other_client_or_renderer_samples'])>20 and read['cap']==45
        shutil.copyfile(file,proof/(trial+'-conditions.json'))
    ledger(proof,solo,tour,cast,film,ridge,stock)
    locker.make(stock,proof/'inventory.html')
    for name in ('QA.md','AUDIT.md','REFERENCES.md','README.md','CHANGELOG.md','BUILD.md'):
        page=(HERE.parent/name).read_text('utf8').replace('../../runs/FrostWar-Lynx-Loot.html','inventory.html')
        page=page.replace('../../runs/evidence/index.html#','../index.html#')
        page=page.replace('../../runs/FrostWar-Lynx-Lights.html#lampsReference',
                          '../index.html#lampsReference' if 'sunset'in data else '../index.html#L7')
        (proof/name).write_text(page,'utf8')
    instruments.page(proof)
    saves.make(proof/'saves.html')
    check=json.loads((proof/'save-check.json').read_bytes())
    assert check['unchanged_inputs'] and check['viewer']==sha(proof/'saves.html')==sha(saves.PAGE)
    assert check['summary']['different']==0 and check['summary']['matched']==111
    guide.build(proof)
    duration=round(json.loads((proof/'journey.json').read_bytes())['route_s'])
    data.update(elapsed=f'{duration//60} мин {duration%60:02} с')
    import provenance
    tests=(views,cast,solo,film,lens,tour,ridge,'glassDark','soloReturn','tourReturn')
    for test in tests:
        file=RUN/test/'client.sha256'
        assert provenance.matched(file)
        shutil.copyfile(file,proof/(test+'.sha256'))
    provenance.publish(proof,tests)
    for movie in ('FrostWar-Lynx','FrostWar-Lynx-Lanterns'):
        file=RUN/(movie+'.mp4')
        item=json.loads(file.with_suffix('.json').read_bytes())
        assert sha(file)==item['sha256']
        assert all(row['source']==(film if row['clip'].startswith('view-')else 'soloReturn')for row in item['order'])
        for row in item['order']:
            assert (RUN/row['source']/(row['clip']+'.mp4')).is_file()
            assert 0<=row['start']<row['end']<=row['source_frames']
        shutil.copyfile(file,target/file.name)
    data['lightWalk']=illuminated(target,film)
    index(target/'index.html',data)
    index(target/'lanterns.html',dict(data,entry='L1'))
    for folder in ('before','after'):
        print(folder,len(list((target/folder).glob('*.png'))))
    files=[p for p in sorted(target.rglob('*')) if p.is_file()and p.name!='.lys-owned']
    (target/'manifest.sha256').write_bytes(''.join(f'{sha(f)}  {f.relative_to(target).as_posix()}\n'for f in files).encode())
    print('Gallery verified',len(files),'files',target/'index.html')

if __name__=='__main__':
    if sys.argv[1]=='lights':lights_only(*sys.argv[2:])
    else:bundle(*sys.argv[1:])
