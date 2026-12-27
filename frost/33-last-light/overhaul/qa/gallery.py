"""An offline, side-by-side inspector. Copies camera captures bit for bit."""
from pathlib import Path as P
import argparse, json, os, shutil, hashlib, struct, subprocess as sp
from collections import Counter
qa=P(__file__).parent
records=[
('Маршрут',[
 ('portal','01','Внешняя аллея','Ажурная рама над ступенями и фонари на медных стойках продолжают рисунок центральной розы.'),
 ('garden','01','Вход под купол','Ветки в кадках, снег и лёд под проломом. Тёплые фонари обрамляют вход из холодного сада.'),
 ('pathway','01','Вяз в зимнем саду','Обе лестницы огибают дерево. У корней можно рассмотреть арену сквозь центральную линзу.'),
 ('bridge','02','К центральному лифту','Обе дорожки сходятся в галерее. Цветные метки рядом с настилом указывают направление.'),
 ('balcony','02','Верхняя галерея','Путь по балкону длиннее. Он проходит мимо припасов и трёх световых бутонов.'),
 ('newel','02','Восточная арка','Синяя стрелка в полу ведёт к лифту. Над переходом висит медная роза.'),
 ('well','02','Окно в зал корней','В центральной линзе увеличены дерево, три наклонные рамы и спящий Стекольщик. Боковые окна дают прямой обзор вниз.'),
 ('seed','02','Ловцы света','Круг на настиле и белая риска подсказывают момент, когда надо присесть. Здесь можно зажечь один из трёх бутонов.'),
 ('nursery','03','Галерея питомника','От лестницы на террасу путь продолжают узкие фермы. На открытом участке легко заметить летящего Клёста.'),
 ('side','03','У развилки','Между двумя уровнями есть переход. Оба ведут к вентиляции.'),
 ('traverse','03','Поперечный мост','Под дорожкой из медных пластин проходит мокрая ветвь через нижний питомник.'),
 ('upper','03','Верхние мостки','Стеклянная галерея над нижними грядами. Над открытыми участками охотятся Клёсты.'),
 ('walkway','03','По настилу','Сквозь стеклянную кровлю виден снег по сторонам. Линию прохода держат тёмные деревянные стойки.'),
 ('lower','04','Мокрые гряды','Нижняя дорога идёт между оранжереями, каналами и полками бокового склада.'),
 ('wetbeds','04','У канала','Поливочные канавки тянутся мимо грядок и витражей к лестнице.'),
 ('shed','04','Боковой склад','На пути от канала к штурвалу можно заглянуть за стеллажи.'),
 ('wheel','03','Вентиляция','Маховик слева открывает створки. На раме загораются три индикатора.'),
 ('lift','06','Площадка лифта','Светящийся круг обозначает место поездки. Вниз можно отправиться после открытия вентиляции.'),
 ('hoist','06','Подъёмная клеть','Рёбра в форме креста и венцы медной оправы видны изнутри.'),
 ('stove','05','Площадка топки','На медных трубах видны крепления и боковые манометры. Слева от печи находится канал.'),
 ('boiler','05','Печь и паровой барабан','Кирпичная топка под медным барабаном. По тягам и шкале можно понять, запущено ли отопление.'),
 ('steam','06','Подземный канал','Трубы связывают печь с боковой ветвью. Перед выбросом пара решётка светлеет и слышен свист.'),
 ('optics','07','Стекольная мастерская','У большого витража меняются рисунок света на полу и цвет луча. За камнем можно переждать вспышку.'),
 ('dial','08','Наклон зеркала','Следите за траекторией на полу. Первое зеркало направляет луч ко второму, второе ведёт его в приёмник.'),
 ('gate','08','Финальная линза','Приёмник над воротами открывает проход и обратный путь. Повторно решать задачу после гибели не придётся.'),
 ('descent','11','Спуск','На лестнице виден свет нижнего яруса. Орнамент на опорах повторяет рисунок входной арки.'),
 ('arcade','11','Галерея перед ареной','Между тяжёлыми опорами висят стеклянные подвески и поперечные фермы.'),
 ('elm','09','Мёртвое дерево','Снег на корнях и иней на концах ветвей. Удар босса можно увести в одну из трёх зеркальных рам.'),
 ('mirror','10','Наклонные щиты','Белый блик указывает, куда придётся удар. Разбитое зеркало меняет направление следующих рикошетов.'),
 ('beacon','09','Кольцо корней','У корней виден остров с разбитой снежной кромкой. В бой можно вступить после прохода через восточный вход.')]),
('Обитатели',[
 ('model-snap','M01','Щёлкун','Ледяные листья скрывают стеклянную челюсть. Следите за раскрытием лепестков.'),
 ('model-pot','M02','Горшечник','Тяжёлый горшок опирается на четыре корневые ноги. Крепления следуют за движением опор.'),
 ('model-bird','M03','Стеклянный Клёст','Цветная грудка, скрещённый клюв и стеклянные перья. Перед пикированием на настиле появляется метка.'),
 ('model-ink','M04','Клякса','Стеклянная крошка повторяет изгибы мокрой замазки.'),
 ('model-prism','M05','Витражница','Витраж на спине задаёт рисунок вспышки. После фиксации пятна можно выйти за край или укрыться за каменной клумбой.'),
 ('model-rootkeeper','M02','Смотритель корней','При промахе на опорах открываются две уязвимые точки. Точный удар прерывает следующую часть атаки.'),
 ('model-glasskeeper','M05','Старшая витражница','Внутри розы остаётся тёмная полоса. При следующей вспышке безопасный проход меняет сторону.'),
 ('model-glazier','B01','Стекольщик','Маска с одним ромбом, три пластины за плечом, длинный резец и короткий зажим. Оба инструмента закреплены на кистях.')]),
('Свет и тепло',[
 ('tracery','02','Остекление балкона','Цветной орнамент повторяется в верхней галерее и над воротами мастерской.'),
 ('under','04','Под мостками','Между высокими грядами видны полки, фермы и каналы.'),
 ('potting','04','Нижний питомник','По нижнему настилу можно дойти до склада и подняться к тому же штурвалу.'),
 ('ignition','05','Отопление работает','В топке разгорается огонь, движутся тяги и стрелка манометра.'),
 ('sunbeam','07','Роза над воротами','В нагретой мастерской цветные пятна пересекают медную разметку пола.'),
 ('arboretum','02','Прогретый сад','Линза показывает, как изменилось освещение у корней.'),
 ('vault','09','Свет у корней','Свет доходит до острова в центре арены.'),
 ('apex','09','Под сводом','Мёртвые ветви на фоне стёкол купола.')]),
('Выживание',[
 ('start','12','С наружной лестницы','Автоматический игрок начинает у подножия на обычном рельефе W11.'),
 ('done-stairs','01','Ворота','Игрок дошёл до входа по ступеням без полёта и телепортации.'),
 ('action-petal1','02','По белой дуге','Второй из трёх бутонов. Белая дуга показывает, когда нажать приседание.'),
 ('done-petal1','02','Пойманный свет','Успешная активация окрашивает лепестки в красный цвет.'),
 ('keeper-root','M02','Дорога к вентиляции','Смотритель корней выходит на игрока у последней грядки перед штурвалом.'),
 ('action-vent','03','Маховик','Нажатие на игровую ручку открывает створки вентиляции.'),
 ('video-stop','05','У нижней остановки','За поворотом от лифта проход ведёт вокруг шахты на запад к топке.'),
 ('action-heat','05','Топка','Пуск отопления из котельной.'),
 ('action-drive','06','Привод','Исходная рукоять Create открывает короткое окно для запуска сброса.'),
 ('action-valve','06','Отвод пара','В конце канала сброс пара открывает уже существовавший в W11 тайник.'),
 ('keeper-glass','M05','Старшая витражница','Встреча в начале пути к зеркалам. Теперь безопасная полоса меняет сторону при каждой вспышке.'),
 ('action-mirror1','08','Первое зеркало','Первое отражение выставляется вручную в мире.'),
 ('video-mirror2','08','Второе зеркало','Поворот второго зеркала меняет угол первого. Видно отражение луча на грани.'),
 ('action-mirror2','08','У приёмника','Через отражатель луч проходит к приёмнику. Следите за полосами света на полу.'),
 ('done-threshold','10','Восточный проход','До пересечения порога у дерева нет активного босса и полосы здоровья.'),
 ('first-boss','B02','Пробуждение','Стекольщик встаёт после входа игрока через восточный проход.'),
 ('duel-1','B03','Поединок','Игрок поднимает щит, когда Стекольщик подходит вплотную.'),
 ('duel-2','B03','За щитом','Защита снижает риск при сближении. Для парирования важен момент подъёма щита.'),
 ('duel-3','B04','Бутоны раскрылись','Первая смена фазы. Свет верхней галереи оглушил Стекольщика на короткое время.'),
 ('duel-4','B04','Последняя грань','Удар по Стекольщику у зеркальной рамы. Здоровье босса видно вверху.'),
 ('done-boss','B05','Победа','В этом прохождении ворота открыты, а сервер уже зарегистрировал победу.'),
 ('arrival','11','Возвращение','После боя игрок вернулся к входу в оранжерею.')])]
records.insert(1,('Фонари',[
 ('lampTrue','L','Фонарь у воды','Мягкий свет на стекле и медной рамке фонаря. Форма, текстуры и размер остались исходными.'),
 ('lampByWater','L','С края канала','Яркость постепенно спадает от стекла к поручню. На верхнем ярусе остаются видны отдельные огни.'),
 ('lampNear','L','Вблизи','Светящийся центр совпадает с серединой стеклянной вставки. При приближении ореол сохраняет пропорции.'),
 ('lampFar','05','Боковая галерея','У перил и над каналом видны отдельные источники света.'),
 ('lampGallery','05','На верхнем мостке','Даже вблизи источника сохраняется силуэт тёмных креплений.'),
 ('galleryPass','02','Люстра зимнего сада','Свет отражается на поручнях над верхней галереей.'),
 ('lampGlass','09','Балкон над ареной','Свет в подвесных светильниках теплее дневного света за стеклом.'),
 ('lampTeardrop','09','Свет под куполом','В каждой большой люстре подсвечены четыре боковых плафона и один нижний.')]))
def archived(lab,first,last):
    import sys
    sys.path.insert(0,str(qa.parent.resolve()))
    from checks.boundary import compare_versions
    from checks.refit import compare
    middle=lab/'slope'
    part=compare_versions(lab/'mediaMods',middle)
    for k,v in part.items():
        assert first['mods'][k]==v['capture']
    if all(last['mods'][k]==v['release'] for k,v in part.items()):return
    for k,v in compare(middle,lab/'patch').items():
        assert part[k]['release']==v['source'] and last['mods'][k]==v['release']

def main(lab,output,before,after,walk,refs,extra=None,night=None,tactics=None,alignment=None,facets=None):
    output.mkdir(exist_ok=True,parents=True)
    capture=lab/'proof'
    def read(tag):
        folder=capture/tag
        assert 'D03 END ' in (folder/'run.log').read_text('utf8',errors='ignore')
        return json.loads((folder/'build.json').read_text('utf8')) if (folder/'build.json').exists() else {}
    new=read(after);play=read(walk);oldBuild=read(before)
    assert oldBuild['stock'] and not new['stock'] and not play['stock']
    supplement=read(extra) if extra else oldBuild
    assert supplement['stock']
    jars=['Nocturne.jar','FrostLastLightDecor.jar']
    for jar in jars:
        assert play['mods'][jar]!=oldBuild['mods'][jar]==supplement['mods'][jar]
        assert new['mods'][jar]!=oldBuild['mods'][jar]
    if any(play['mods'][j]!=new['mods'][j] for j in jars):
        # The complete older cast survey may accompany the newer verified walk.
        # Authenticate the two archives in chronological order.
        if all(play['mods'][j]==hashlib.sha256((lab/'patch'/j).read_bytes()).hexdigest() for j in jars):
            archived(lab,new,play)
        else:archived(lab,play,new)
    sources=json.loads((qa.parent/'references.json').read_text('utf8'))
    ref={}
    if refs:
        for name,val in sources.items():
            f=refs/name
            if f.is_file() and hashlib.sha256(f.read_bytes()).hexdigest()==val['sha256']:
                key=('M' if '-Mobs-' in name else '' if '-Decor-' in name else 'B')+f.name[:2]
                ref[key]=f.resolve().as_uri()
    def png(folder,side,key):
        src=capture/folder/(key+'.png')
        target=output/'stills'/side/src.name
        target.parent.mkdir(exist_ok=True,parents=True)
        with src.open('rb') as f:assert struct.unpack('>II',f.read(24)[16:24])==((757,505) if key.startswith('view-align') else (1280,720)),src
        shutil.copyfile(src,target)
        assert hashlib.sha256(src.read_bytes()).digest()==hashlib.sha256(target.read_bytes()).digest()
        return target.relative_to(output).as_posix()
    photo=capture/'User-lantern.png'
    if refs and photo.is_file() and hashlib.sha256(photo.read_bytes()).hexdigest()=='106009fcb63748075a5de35682c000cc09e676005e7a1088a10c4600c236e2b5':
        ref['L']=P(os.path.relpath(photo,output)).as_posix()
    moments={}
    if any(group=='Выживание' for group,items in records):
        from reel import Film, FPS, sha
        film=Film(capture/walk)
        assert not film.tour and film.frames>0
        assert sha(film.movie)==json.loads((capture/walk/'video-check.json').read_text('utf8'))['sha256']
        # Link to the verified capture in this local project. Keep the earlier
        # film in the gallery intact when the delivery includes a newer walk.
        raw=film.movie
        existing=output/'Survival.mp4'
        if existing.is_file() and sha(existing)==sha(raw):raw=existing
        walkMovie=P(os.path.relpath(raw,output)).as_posix()
        assert (output/walkMovie).resolve()==raw.resolve()
        moments={k:f for f,k in film.points}
        moments['arrival']=film.scenes['arrival'][0]+19
        moments['video-stop']=film.scenes['heat'][0]+47
        moments['start']=0
        moments['video-mirror2']=next(f for f,k in film.points if k=='action-mirror2')+9
    shots=[]
    for group,items in records:
        j={'Маршрут':0,'Фонари':0,'Обитатели':1,'Свет и тепло':2,'Выживание':3}[group]
        for key,sheet,title,desc in items:
            source=before if (capture/before/(key+'.png')).is_file() else extra
            old=png(source,'W11',key) if j<=1 else ''
            if key.startswith('video-'):
                path=output/'stills/D03'/(key+'.png')
                sp.run([lab/'ffmpeg.exe','-nostdin','-v','error','-y','-threads','2','-ss',str(moments[key]/FPS),
                    '-i',raw,'-frames:v','1',path],check=True)
                now=path.relative_to(output).as_posix()
            else:now=png(walk if j==3 else after,'D03',key)
            mode=['Одинаковая камера и дневное освещение. Съёмка в режиме наблюдателя.',
                'Постановочный показ игровых моделей с одной точки камеры.',
                'Обзорная камера. Для показа механизмов установлены флаги прогресса на копии мира.',
                'Игровая камера. Автоматический игрок в режиме выживания.'][j]
            if key.startswith('video-'):mode+=' Стоп-кадр из записи.'
            if j!=3 and any(play['mods'][x]!=new['mods'][x] for x in jars):
                mode+=' Обзор до последних правок теплицы, корней и опор.'
            video=walkMovie+'#t=%.2f'%max(0,moments[key]/FPS-2.5) if j==3 else ''
            shots.append(dict(video=video,group=group,id=key,title=title,text=desc,key=sheet,ref=ref.get(sheet,''),before=old,after=now,mode=mode))
    if facets:
        stock,d03=facets
        was,now=read(stock),read(d03)
        assert was['stock'] and not now['stock']
        assert was['mode']==now['mode']=='tourguard' and was['still']==now['still']
        for jar in jars:
            assert was['mods'][jar]==oldBuild['mods'][jar]
            assert now['mods'][jar]==play['mods'][jar]
        for group,where,items in [
                ('Маршрут','nursery',[
                    ('gables','03','Две галереи','У края террасы железные арки огибают огни на старых каменных тумбах.'),
                    ('banks','03','Зимние ящики','За перилами растут шиповник и зимние травы. На переднем крае остался ровный проход к ограде.'),
                    ('eaveView','03','У высокого пролёта','Узкие рёбра остекления тянутся вдоль дороги к штурвалу.')]),
                ('Маршрут','elm',[
                    ('snowFoot','09','Край острова','Заснеженная кора повторяет ступени каменного основания. Внешнее кольцо остаётся открытым для боя.'),
                    ('warmRoot','09','Среди подснежников','Между тумбами можно отступить на снег. Опасайтесь отражения от дальней рамы.')]),
                ('Фонари','lampGallery',[
                    ('forgeClose','05','Под паровыми трубами','Между металлическим ободком и медной трубой есть зазор. Подвес сохранил старое положение.'),
                    ('roofPost','03','На каменной тумбе','Раздвоенная стойка опирается на края камня. Светильник и его петля помещаются под ней.'),
                    ('roofLight','03','Два яруса света','Подвесные огни идут вдоль галереи. Нижний ряд освещает край настила у перил.')])]:
            pos=next(i for i,s in enumerate(shots) if s['id']==where)+1
            for key,refid,title,text in items:
                shots.insert(pos,dict(video='',group=group,id=key,title=title,text=text,
                    key=refid,ref=ref.get(refid,''),before=png(stock,'W11',key),after=png(d03,'D03',key),
                    mode='Одинаковая камера на двух копиях мира. Фиксированный дневной свет.'))
                pos+=1
    if alignment:
        stamp=json.loads(alignment.read_text('utf8'))
        p,q=stamp['runs'];take=stamp['scene']
        assert take in ('alignMain','alignCheck','alignInner')
        base=read(p);candidate=read(q)
        assert base['stock'] and not candidate['stock']
        for jar in jars:assert base['mods'][jar]==oldBuild['mods'][jar]
        if any(candidate['mods'][jar]!=play['mods'][jar] for jar in jars):
            import sys
            sys.path.insert(0,str(qa.parent.resolve()))
            from checks.refit import compare
            for jar,v in compare(lab/'slope',lab/'patch').items():
                assert candidate['mods'][jar]==v['source'] and play['mods'][jar]==v['release']
        assert 'L' in ref and stamp['reference']['sha256']==hashlib.sha256(photo.read_bytes()).hexdigest()
        def extract(version,folder):
            info=stamp[version]
            for name,key in [(take,'viewport'),('view-'+take,'sha256')]:
                real=capture/folder/(name+'.png')
                assert info[key]==hashlib.sha256(real.read_bytes()).hexdigest()
            return png(folder,version,'view-'+take),png(folder,version,take)
        (old,wideOld),(now,wideNew)=extract('W11',p),extract('D03',q)
        pos=next(i for i,s in enumerate(shots) if s['group']=='Фонари')
        shots.insert(pos,dict(video='',group='Фонари',id='water',title='В том же ракурсе',
            text='У воды в котельной. Тот же стеклянный фонарь над медной опорой. Слева можно выбрать исходную сборку или присланный скриншот.',
            key='L',ref=ref['L'],before=old,after=now,wideBefore=wideOld,wideAfter=wideNew,
            mode='Камера наблюдателя. Область 757 × 505 пикселей из одного кадра Minecraft. Цвета и масштаб сохранены. Снимок до заключительной подгонки опор и корней.'))
    if night:
        stock,d03=night
        duskOld,duskNew=read(stock),read(d03)
        assert duskOld['stock'] and not duskNew['stock']
        assert duskOld['mode']==duskNew['mode']=='tourdusknight'
        for jar in ('Nocturne.jar','FrostLastLightDecor.jar'):
            assert duskOld['mods'][jar]==oldBuild['mods'][jar]
            assert duskNew['mods'][jar]==hashlib.sha256((lab/'patch'/jar).read_bytes()).hexdigest()
        if duskNew['mods']['Nocturne.jar']!=new['mods']['Nocturne.jar']:
            archived(lab,new,duskNew)
        mainShots={s['id']:s for s in shots}
        outside={
            'footArch':('01','У подножия','Подвесные фонари у наружной арки видны ещё до подъёма на лестницу.'),
            'earlyStep':('01','Первые ступени','Тёплый свет двух рядов фонарей показывает подъём в сад.'),
            'firstPost':('01','У первой стойки','Свечение у подножия появляется уже на подходе к воротам.'),
            'stairView':('01','Подъём из долины','Огни на медных стойках продолжают путь по внешней лестнице.'),
            'stairLamp':('01','На повороте лестницы','Эта медная опора остаётся на месте, даже если снаружи запитать поршень.'),
            'stairLine':('12','Лестница на склоне','За линией огней начинается верхняя терраса.'),
            'glassSky':('12','Вечер над садом','Стеклянный купол и дорожка к наружной арке со стороны горного склона.')}
        keys='footArch earlyStep firstPost stairView stairLamp stairLine glassSky portal garden pathway balcony galleryPass well newel walkway upper traverse lower wheel lampTrue lampGallery lampGlass lampTeardrop elm apex'.split()
        if facets:keys.extend('gables banks eaveView roofLight forgeClose snowFoot'.split())
        for key in keys:
            if key in outside:sheet,title,desc=outside[key]
            else:
                day=mainShots[key]
                sheet,title,desc=day['key'],day['title'],day['text']
                day['change']='evening-'+key
            shots.append(dict(video='',group='Сумерки',id='evening-'+key,title=title,text=desc,key=sheet,ref=ref.get(sheet,''),
                     before=png(stock,'W11/dusk',key),after=png(d03,'D03/dusk',key),
                     mode='Одна точка в обеих версиях. Время в игре 13 200 тиков, ясно.' if key!='apex' else 'Обзорная камера после пуска отопления на обеих копиях мира.',
                     change=key if key in mainShots else ''))
    if tactics:
        from reel import Film, FPS, sha
        staged=read(tactics)
        assert not staged['stock'] and staged['mode']=='tourtacticsanglesfilm'
        for jar in jars:assert staged['mods'][jar]==hashlib.sha256((lab/'patch'/jar).read_bytes()).hexdigest()
        root=capture/tactics
        assert 'D03 TACTICS PASS panes=3' in (root/'run.log').read_text('utf8',errors='ignore')
        film=Film(root)
        assert film.tour and tuple(film.scenes)==('stroke','ray','shard','strike','silver','facet')
        verified=json.loads((root/'video-check.json').read_text('utf8'))
        assert sha(film.movie)==verified['sha256'] and len(verified['samples'])==6
        video=output/'Tactics.mp4'
        if not video.exists():shutil.copyfile(film.movie,video)
        assert sha(video)==verified['sha256']
        timings={k:f for f,k in film.points}
        for key,sheet,title,desc in [
            ('stroke-5','B02','Дистанция','Стоит подойти ближе, и Стекольщик выбирает взмах резцом.'),
            ('stroke-11','B03','Замах','На последних мгновениях замаха можно уйти с линии удара.'),
            ('stroke-14','B03','Взмах резца','Клинок проходит сбоку. Разворот щита и время подъёма важны для парирования.'),
            ('ray-24','B04','Рикошет','Вспышка в зеркале показывает место отражения луча.'),
            ('shard-28','B04','Вид сверху','Изменение угла можно проследить от руки до точки отражения.'),
            ('strike-23','B05','Таран','Игрок уходит в сторону. Лезвие врезается в первую раму.'),
            ('silver-26','B05','Осколки','Вместе со стеклом исчезает одна из точек отражения.'),
            ('facet-33','B05','Открытое ядро','После тяжёлого удара у игрока есть две секунды для контратаки.')]:
            segment=key.split('-')[0]
            a,b=film.scenes[segment]
            assert a<=timings[key]<b
            shots.append(dict(video='Tactics.mp4#t=%.2f'%(a/FPS),group='Бой',id=key,title=title,text=desc,key=sheet,ref=ref.get(sheet,''),before='',after=png(tactics,'D03/duel',key),mode='Постановка в Minecraft. Позиции и начало цикла заданы для съёмки, игрок защищён от урона. Выбор атаки и попадание рассчитывает игра.'))
    template=(qa/'gallery.html').read_text('utf-8-sig')
    body=template.replace('/*RECORDS*/[]',json.dumps(shots,ensure_ascii=False))
    if (output/'Glow.mp4').is_file():
        from reel import sha
        manifest=json.loads((output/'Glow.json').read_text('utf8'))
        assert sha(output/'Glow.mp4')==manifest['sha256']
        assert len(manifest['sources'])==2 and len(manifest['samples'])==3*len(manifest['cuts'])
        for k,v in manifest['sources'].items():
            record=read(k)
            assert sha(capture/k/'play.mp4')==v and sha(capture/k/'lenses.csv')==manifest['camera'][k]
            baseline=oldBuild if record['stock'] else new
            assert {j:h for j,h in record['mods'].items() if j!='D03Test.jar'}=={j:h for j,h in baseline['mods'].items() if j!='D03Test.jar'}
        body=body.replace('/*LANTERN_FILM*/false','true').replace('href="Lanterns.mp4" hidden>Фонари в движении','href="Glow.mp4" hidden>До и после в движении')
    elif (output/'Lanterns.mp4').is_file():body=body.replace('/*LANTERN_FILM*/false','true')
    if (output/'LastLight.mp4').is_file():
        from reel import sha
        manifest=json.loads((output/'LastLight.json').read_text('utf8'))
        assert sha(output/'LastLight.mp4')==manifest['sha256']
        assert walk in manifest['sources'] and tactics in manifest['sources']
        for k,v in manifest['sources'].items():
            record=read(k)
            assert sha(capture/k/'play.mp4')==v
            for jar in jars:assert record['mods'][jar]==new['mods'][jar]
        body=body.replace('href="Glassier.mp4">Смотреть ролик','href="LastLight.mp4">Смотреть ролик')
    elif not (output/'Glassier.mp4').is_file():
        if moments:body=body.replace('href="Glassier.mp4">Смотреть ролик','href="'+walkMovie+'">Автопрохождение')
        else:body=body.replace('<a id="toMovie"','<a hidden id="toMovie"')
    links=''.join('<a href="'+key+'.html">'+label+'</a>' for key,label in
                  [('MAP','Карта'),('SOUNDS','Звук'),('LOOT','Бочки'),('PLAY','Запуск'),('QA','Проверки')] if (output/(key+'.html')).is_file())
    body=body.replace('<a href="QA.md">Проверки</a>',links)
    (output/'index.html').write_text(body,'utf8')
    if alignment:(output/'LIGHT.html').write_text(body.replace('<title>Оранжерея последнего света','<title>Свечение фонарей'),'utf8')
    print(Counter(v['group'] for v in shots))
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('output',type=P)
    a.add_argument('before')
    a.add_argument('after')
    a.add_argument('walk')
    a.add_argument('--refs',type=P)
    a.add_argument('--extra',help='W11 cameras added after the main reference pass')
    a.add_argument('--night',nargs=2,metavar=('W11','D03'),help='Matched sunset captures')
    a.add_argument('--facets',nargs=2,metavar=('W11','D03'),help='Matched fixture, nursery and tree cameras')
    a.add_argument('--tactics',help='Verified clip of the staged battle in the delivery')
    a.add_argument('--alignment',type=P,help='Result from checks/alignment.py for the user perspective')
    args=a.parse_args()
    main(**vars(args))
