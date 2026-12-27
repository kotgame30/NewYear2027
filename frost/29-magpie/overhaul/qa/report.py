"""Produce a local, dependency-free playbill from actual captures, route graph and the closed-world ledger.
Only small, explicitly curated frame sets are copied. The 64-bit Java seeds remain decimal strings in JS.
"""
from survey import *
from route import order,walk,balcony
from build import HERE,OUT,sha
from optics import view
import shutil,re
LAB=OUT.parent
DEST=LAB/'Delivery'
SHOTS=LAB/'gallery/shots'
GUIDES=HERE.parent
ACTS=[
    ('Под снегом','Вход под резным козырьком ведёт в мастерские. Из приёмки можно свернуть к куклам или пойти через раскройную. Дверь на мост держит Прыгун.'),
    ('Театр теней','Верхний и нижний прожекторы работают в разном ритме. За линзами открывается выход на подвесной мост над ледопадом.'),
    ('Гардероб','За рядами костюмов скрыт проход к зеркалу. На афише держится порядок трёх масок для текущего представления.'),
    ('Машинный зал','От пульта путь идёт к тормозу и лебёдке. С нижнего моста можно подняться в световую ложу. Дальше путь через решётку открывает противовес. К оркестру ведут подъёмник и лестница.'),
    ('Зрительный зал','За Сторожем расположены место отдыха и короткий путь к кассе. Дальше амфитеатр, куклы на нитях и два действия Сороки.')]
# Each name corresponds to a Gallery angle with identical pose and FOV in both installations.
LIGHTS={'glow','tallow','sconce','stairs','print','azure','paper','saffron','enamel'}
VIEWS=[
    ('stage',5,'Просцениум','Золотая маска над рампой, три высоких окна и прожекторы в ложах.'),
    ('glow',4,'Фонари на мосту','Два кадра одной сборки. Перетащите границу через фонарь, чтобы увидеть рассеяние на краях стекла.'),
    ('tallow',4,'Медный подвес','У стекла тёплый центр и мягкий край. Корпус и материал фонаря сохранены.'),
    ('towers',4,'Разрез театра','Вид наблюдателя на канатные мосты, ледопад, противовесы и тыльную сторону лож.'),
    ('forest',1,'Заснеженная касса','Новая лесная площадка и подход с юга. Снято с одинаковым смещением от кассы.'),
    ('oldsite',1,'Прежнее место у спавна','Камера стоит в одной точке исходной и чистой новой карты. После переноса под прежней кассой остался обычный рельеф.'),
    ('clearing',1,'Лесная поляна','Съёмка одного участка на северо-западе. На новом месте лестница спускается между стволами к входу.'),
    ('porch',1,'Часы над входом','Две стрелки перед эмалевым циферблатом. Под ними раскрывается касса.'),
    ('enamel',1,'Огни у кассы','На столбиках стоят обычные фонари. Над часами и у входа — подвесные огни.'),
    ('prologue',1,'У мастерских','Маленький кукольный театр перед первой развилкой.'),
    ('dolls',1,'Кукольная мастерская','На верхних балках подвешены марионетки, на полу видны разметка и места для сборки.'),
    ('needle',1,'Верстак','Катушки, направляющая и ручное колесо крупным планом.'),
    ('toolboard',1,'Столярные инструменты','Настенный держатель у стола кукольника.'),
    ('saffron',1,'Фонарь на верстаке','Можно рассмотреть свет у инструментов и на стойке переднего плана.'),
    ('jump',1,'Прыгун','Отдельная площадка стража перед верхним мостом.'),
    ('boxes',2,'Галерея теней','Три куклы в ледяных нишах и холодные огни.'),
    ('regalia',2,'Костюмы подо льдом','У одной куклы жезл, у второй венец, у третьей свёрток билетов.'),
    ('shutters',2,'Верхний свет','Медная оправа, створки прожектора и пульт.'),
    ('silhouette',2,'Экран','За полотном спрятаны две фигуры. Они появляются по мере включения прожекторов.'),
    ('azure',2,'Холодные огни','Подсветка фонарей душ над ледопадом. На обоих кадрах снят обновлённый мост.'),
    ('velvet',3,'Гардероб','Костюмы и швейные принадлежности у входа в гардероб.'),
    ('mirror',3,'Гримёрка','Зеркала с подсветкой, кисти и портьеры над шкафом с костюмами.'),
    ('masque',3,'Хранилище масок','Восемь резных масок на боковой стене гримёрной.'),
    ('masks',3,'Пульт с масками','Порядок на афише соответствует текущему представлению.'),
    ('drapes',3,'Дорога к гримёрной','Два лицевых щита на подвесах, деревянный ворот и малые маски у пола.'),
    ('paper',3,'Свет в гардеробной','Тёплое и холодное стекло рядом на одном подвесе.'),
    ('print',3,'Двойной фонарь','Тёплый и холодный свет на одном кронштейне. На заднем плане виден ещё один фонарь на цепи.'),
    ('trainhead',4,'Грузовой путь','Ходовая часть и сигнальные огни у рельсов.'),
    ('brass',4,'Канатная машина','Передача с маховиками у прохода к подъёмнику.'),
    ('ropework',4,'Механизмы','Парные барабаны и тросы машинного зала.'),
    ('cables',4,'Канатная переправа','Вид на новый мост со стороны лестницы. Слева прежняя шахта с той же точки.'),
    ('frozen',4,'Регулятор противовеса','Решётка на нижнем мосту. Две кнопки меняют положение груза разными шагами.'),
    ('sconce',4,'Цепочка огней','За передней стойкой видны огни ограждения и пульт в центре нижнего моста.'),
    ('shuttle',4,'Башня противовесов','Ролики и цепи под верхним мостом. Два груза идут в противоположных направлениях.'),
    ('guard',5,'Сторож','Площадка второго стража перед предсценьем.'),
    ('bellows',5,'Оркестровая яма','Ряды органных труб ведут к предсценью.'),
    ('flats',5,'Запасные декорации','Зимние задники у служебного прохода.'),
    ('playhouse',5,'Над провалом','Наружный портал с бархатными складками. Сквозь него видна внутренняя сцена.'),
    ('tiers',5,'Из боковой ложи','Можно рассмотреть глубину сцены и расстояние до верхнего яруса.'),
    ('stairs',5,'Огни у ступеней','На ограждениях зрительного зала рассеяние повторяет цвет фонарей.'),
    ('house',5,'Амфитеатр','Вид со сцены на ложи и центральный проход.')]
EXTRA={
  'stage':[
    ('study_grand',5,'Занавес открыт','Тот же ракурс после раскрытия. В обеих версиях запущено штатное раскрытие занавеса.'),
    ('study_house',5,'Панорама из ложи','У открытой сцены можно увидеть канаты, балки, ткань и лес за кулисами.')],
  'shutters':[
    ('study_white',2,'Прожектор горит','Включение света. Можно переключаться между положениями затвора.'),
    ('study_cold',2,'Прожектор погас','Створки снова сомкнулись. Оранжевые огни на корпусе остаются на месте.')],
  'trainhead':[
    ('study_pressure',4,'Стрелка тормоза','Положения стрелки зависят от огней над рукоятью. Каждое деление соответствует восьми секундам удержания.')]
}
def sequence(detailed,exhibits=()):
    from exhibits import SCENES
    groups=[EXTRA] if detailed else []
    groups.extend(SCENES[name] for name in exhibits)
    out=[]
    for base in VIEWS:
        out.append(base)
        for group in groups:out.extend(group.get(base[0],()))
    assert len(out)==len(VIEWS)+sum(len(v) for group in groups for v in group.values())
    return out
def line(points):
    out=[]
    for x,y,d in points:
        v=(x,-d)
        if len(out)>1 and (out[-1][0]*2==out[-2][0]+x and out[-1][1]*2==out[-2][1]-d):
            out.pop()
        out.append(v)
    return ' '.join(f'{x},{y}' for x,y in out)
def data(detailed=False,exhibits=()):
    manifest=json.loads((GUIDES/'moved.json').read_text('utf8'))
    assert sha(GUIDES/'initial.json')==manifest['sourceNBT']
    stock=manifest['containerMap']
    chest=manifest['nearby']
    stock.append(dict(before=chest['pos'],after=chest['pos'],source=None,
                      prop=None,model='',stockSeed=None,inventory={},**chest))
    for k,item in enumerate(stock):
        item['serial']=k+1
        for field in ('LootTableSeed','stockSeed'):
            if item[field]!=None:item[field]=str(item[field])
        if item['source']:
            item['key']=item['source'][0].removesuffix('-extra')
            assert item['key'] in rooms
    m=[dict(id=i+1,name=n,p=desc,rooms=[],lines=[],rail='') for i,(n,desc) in enumerate(ACTS)]
    entries={a[4]:a for a in rows('snow.tsv') if a[0]=='room'}
    node={pos[:3]:k for k,pos in rooms.items()}
    keys=list(dict.fromkeys(order))
    assert set(keys)==set(rooms)
    for k in keys:
        a=entries[k]
        i=int(a[7])-1
        x,y,d,w,h=rooms[k]
        m[i]['rooms'].append(dict(id=k,name=a[-1],center=[x-429,y,-3308-d],p=[x,-d,w,h],
            stock=[s['serial'] for s in stock if s.get('key')==k]))
    # Follow the real path network, keeping the in-act segments between room centers.
    g=graph()
    for pos,k in node.items():
        i=int(entries[k][7])-1
        q=[pos];seen=set(q)
        for t in q:
            for v in g[t]:
                if v in seen:continue
                seen.add(v)
                other=node.get(v)
                if other is None:q.append(v)
                elif other>k and entries[k][7]==entries[other][7]:
                    m[i]['lines'].append(line([pos,*walk(pos,v)]))
    for i,k in ((1,'low'),(3,'stone')):
        route=balcony(k)
        m[i]['rail']=line([rooms[k][:3],*route[:len(route)//2]])
    lookup={r["id"]:r for a in m for r in a['rooms']}
    for a,b in (('fly','stage2'),('drop2','wardin'),('drop3','machine'),('lift','orch')):
        assert walk(rooms[a][:3],rooms[b][:3])
        lookup[a]['to']=b;lookup[b]['to']=a
    panels={'light1':'Верхний свет','light2':'Нижний свет','bill':'Афиша','mask0':'Маска 1','mask1':'Маска 2',
            'mask2':'Маска 3','down':'Спуск','up':'Подъём','rest':'Отметка в предсценье','resume':'К предсценью',
            'home':'К кассе','exit':'Выход'}
    controls=[(panels[b['metadata'][0]],b['local']) for b in manifest['coordinates'] if b['kind']=='use']
    controls.append(('Рукоять тормоза',(92,4,78)))
    for title,(x,y,d) in controls:
        key=min(rooms,key=lambda k:math.dist((x,y,d),rooms[k][:3]))
        assert math.dist((x,y,d),rooms[key][:3])<=7
        lookup[key].setdefault('controls',[]).append([title,[x-429,y,-3308-d]])
    # The crossing does not occupy an established room.
    m[3]['counter']=[[-389,7,-3313],[-389,7,-3317]]
    from boxwalk import climb
    m[3]['loft']=line([(35,5,7),*climb()])
    m[3]['desk']=[[-369,13,-3278],[-363,13,-3278]]
    x,y,d=climb()[-1]
    m[3]['seat']=[x-429,y,-3308-d]
    views=[[k,act,title,caption,k in LIGHTS] for k,act,title,caption in sequence(detailed,exhibits)]
    from exhibits import ACCESS
    for act in m:
        for room in act['rooms']:
            room['photos']=[(k,title) for k,i,title,*_ in views if k in ACCESS.get(room['id'],())]
    assert set(ACCESS).issubset(node.values())
    assert len(set(v[0] for v in views))==len(views)
    return dict(acts=m,stock=stock,views=views,seed=manifest['seed'],hash=manifest['sourceNBT'])
def pace(route_tags,dest):
    """Match the first visit to every act against the trace, separately from the approach."""
    out=[]
    lookup={r[4]:int(r[7]) for r in rows('snow.tsv') if r[0]=='room'}
    for tag in route_tags:
        assert tag.isalnum()
        from routecheck import validate
        r=validate(tag)
        t=r['player']['t']
        starts=[min(tick for tick,k in r['visits'] if lookup[k]==i) for i in range(1,6)]+[t]
        elapsed=[b-a for a,b in zip(starts,starts[1:])]
        assert all(j>0 for j in elapsed)
        assert r['player']['stops']==69 and r['progress']==259 and r['phaseTicks'] in (None,12)
        assert (r['phaseTicks'] is None)==tag.startswith('base')
        old=tag.startswith('base')
        group=r['players']==2
        span='span' in tag
        iron='walker' in tag
        dodge=iron or group or 'skill' in tag
        intro='W11' if old else 'Повтор' if r['round']==2 else 'После'
        label=intro+' · '+('двое' if group else 'железо' if iron else 'лестница' if 'stair' in tag else 'два моста' if span else 'алмаз')
        name='Два автоигрока в алмазной броне' if group else 'Один автоигрок в '+('железной броне' if iron else 'алмазной броне')
        desc=name+'. '+('Пройдены обе переправы и проверен противовес.' if span else 'По основному пути, без новых переправ.')
        desc+=' В бою с труппой игрок '+('приоритетно уклоняется.' if dodge else 'поднимает щит.')
        if 'response' in r:
            ticks=r['response']['delay']
            label=intro+' · '+('железо' if iron else 'алмаз')+' · '+str(ticks*50)+' мс'
            if span:label+=' · мосты'
            elif not dodge:label+=' · щит'
            desc+=' Реакция на начало замаха, открытие нитей и окно для удара отложена на '+str(ticks)+' тиков. Это задержка решения автоигрока.'
        if tag.startswith('resume'):
            assert r['carried']==154
            label='Сохранение W11'
            desc='Продолжение после переноса частично пройденной W11. У одного игрока в алмазной броне уже засчитаны 154 отметки из 259 и одна маска. Из тайника с пружинами ранее взяты два лазурита. После выхода этот слот остался пустым.'
            shutil.copyfile(LAB/'verified'/(tag+'-save.json'),dest/'evidence/resumed.json')
        if tag.startswith('revisit'):
            label='После гибели'
            desc+=' В западной галерее игрок намеренно перестал защищаться. Через 12 секунд он вернулся в лес с прежним идентификатором и новым тестовым комплектом. Первые две части пути пришлось пройти снова.'
        if 'loft' in tag:
            label+=' · ложа'
            desc+=' В ложе игрок включает оба режима, гасит свет и дожидается автоматического выключения.'
        if 'lag7' in tag and not old:
            fixed=not tag.endswith('01')
            label+=' · '+('после' if fixed else 'до')
            desc+=' Направление прыжка Лоскутника фиксируется за '+('девять' if fixed else 'семь')+' тиков до удара.'
        if 'reverse' in tag and r['round']==1:label+=' · с нижнего'
        if tag.startswith('partyguest'):
            label='Повтор · с новичком'
            desc+=' После переноса завершённого мира W11 первый игрок вернулся с участником без побед. На выходе у них соответственно две и одна победы. Дубликата первого трофея нет.'
        if 'stair' in tag:desc+=' Спуск по лестнице в обход подъёмника.'
        if r['round']==2 and 'reverse' in tag:desc+=' Нижний прожектор включён первым.'
        trace=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
        fast='The game is sprinting' in trace
        timing='Ускоренный расчёт тиков.' if fast else 'Обычная скорость сервера.'
        out.append(dict(id=tag,iron=iron,dodge=dodge,sources=r['damage']['bySource'],label=label,desc=desc+' '+timing,acts=elapsed,first=starts[0],player=r['player'],
                        boss=r['boss'],group=group,phase=r['phaseTicks'],lag=r.get('response',{}).get('delay',0)))
        for ext in ('.txt','.json'):shutil.copyfile(LAB/'verified'/(tag+ext),dest/'evidence'/(tag+ext))
    return out
def seats(first,second,dest):
    assert first.startswith('before') and not second.startswith(('dim','before'))
    from views import angles
    records={}
    for key,_ in angles():
        a,b=view(first,key),view(second,key)
        assert a['fov']==b['fov']==80 and a['pitch']==b['pitch'] and a['yaw']==b['yaw']
        assert np.allclose(np.array(a['camera'])-b['camera'],[2091,0,1711],atol=.001,rtol=0.)
        records[key]=dict(old=a,new=b)
        for folder,q in (('old',a),('new',b)):
            target=dest/folder/(key+'.png')
            position=SHOTS/q['id']/target.name
            assert sha(position)==q['sha256']
            shutil.copyfile(position,target)
    assert len(records)==69
    (dest/'evidence/seats.json').write_text(json.dumps(records,indent=2)+'\n','ascii')
    print('69 paired room cameras, FOV 80')
def link_walk(path,dest):
    movie=Path(path).resolve(strict=True)
    metadata=movie.with_suffix('.json')
    log=movie.with_suffix('.txt')
    timeline=json.loads(metadata.read_text('utf8'))
    assert timeline['sha256']==sha(movie)
    assert timeline['flags']==259 and len(timeline['visits'])==69
    loft='loft' in timeline['id']
    assert len(timeline['sections'])==72+int(loft) and timeline['fps']==20
    assert sum(k=='seat' for k,n,t in timeline['sections'])==int(loft)
    assert timeline['h264'].startswith('SHA256=')
    assert timeline['id'].startswith('journey')
    sections=[[k,n/20,label] for k,n,label in timeline['sections']]
    assert all(0<=time<timeline['frames']/20 for key,time,name in sections)
    assert not (dest/'Walk.mp4').exists()
    shutil.copyfile(movie,dest/'Walk.mp4')
    shutil.copyfile(metadata,dest/'evidence/walk.json')
    shutil.copyfile(log,dest/'evidence/walk.txt')
    return dict(sections=sections,frames=timeline['frames'],size=round(movie.stat().st_size/2**20),
                sounds=len(timeline['audio']['events']))

def make(pre,post,film=None,disabled=None,atlasSeries=None,dest=DEST,routes=(),roomSeries=None,ff=None,journey=None,regie=None,passage=None,plates=None):
    exhibits={k:n for k,n in [('regie',regie),('passage',passage),('plates',plates)] if n}
    info=data(bool(roomSeries),exhibits)
    frames=sequence(bool(roomSeries),exhibits)
    curated=dict(study=roomSeries,box=regie,run=passage,plate=plates)
    assert pre.startswith('before') and not post.startswith(('before','dim'))
    pairs={}
    for key,*_ in frames:
        if '_' in key and key.split('_')[0] in curated:
            older,newer=curated[key.split('_')[0]]
            assert older.startswith('before') and not newer.startswith(('before','dim'))
            a,b=view(older,key),view(newer,key)
            assert all(a[n]==b[n] for n in ('fov','pitch','yaw','observedYaw','observedPitch')),key
            for field in ('camera','eye'):
                assert np.allclose(np.array(a[field])-b[field],[2091,0,1711],atol=.001,rtol=0.),(key,field)
            pairs[key]=dict(left=a,right=b,lightOnly=False)
        elif key in LIGHTS and disabled=='paired':
            pairs[key]=dict(left=view(post,key,'off'),right=view(post,key,'on'),lightOnly=True)
        else:
            control=disabled if key in LIGHTS else pre
            if key in LIGHTS:assert control and control.startswith('dim')
            pairs[key]=dict(left=view(control,key),right=view(post,key),lightOnly=key in LIGHTS)
    for folder in ('old','new','evidence'): (dest/folder).mkdir(parents=True,exist_ok=True)
    info['roomPhotos']=bool(roomSeries)
    if roomSeries:seats(*roomSeries,dest)
    for group in (('stage','study_grand'),('shutters','study_white','study_cold'),
                  ('box_noir','box_flame','box_stars'),('plate_apex','plate_descent','plate_half','plate_below')):
        if group[1] not in pairs:continue
        for side in ('left','right'):
            fixed=pairs[group[0]][side]
            for k in group[1:]:
                record=pairs[k][side]
                assert all(record[n]==fixed[n] for n in ('camera','fov','pitch','yaw')),(k,side)
    info['pace']=pace(routes,dest)
    info['paired']=disabled=='paired'
    info['lightReport']=False
    if info['paired']:
        # A changing pose on either side would make a misleading "before/after".
        for key in LIGHTS:
            a,b=pairs[key]['left'],pairs[key]['right']
            assert a['tick']==b['tick'] and a['eye']==b['eye'] and a['camera']==b['camera']
            assert a['sha256']!=b['sha256'],key
        study=LAB/'verified'/('lamps-'+post+'.json')
        if study.exists():
            detail=json.loads(study.read_text('ascii'))
            assert detail['control']=='paired' and detail['effect']==post
            for record in detail['measures']:
                key=record['id']
                if key=='lanterns':
                    for on,side in [('enabled','on'),('disabled','off')]:
                        source=SHOTS/post/'pair'/side/(key+'.png')
                        assert record[on]==sha(source)
                        shutil.copyfile(source,dest/'evidence'/('occluded-'+side+'.png'))
                    continue
                assert record['enabled']==pairs[key]['right']['sha256']
                assert record['disabled']==pairs[key]['left']['sha256']
            shutil.copyfile(study,dest/'evidence/lamps.json')
            info['lightReport']=True
    for folder,series in (('old',pre),('new',post)):
        for id,*_ in frames:
            viewMeta=pairs[id]['left' if folder=='old' else 'right']
            source=SHOTS/viewMeta['id']
            if 'passName' in viewMeta:source=source/'pair'/viewMeta['passName']
            file=source/(id+'.png')
            assert sha(file)==viewMeta['sha256']
            assert file.read_bytes()[:8]==b'\x89PNG\r\n\x1a\n',file
            shutil.copyfile(file,dest/folder/file.name)
    (dest/'evidence/cameras.json').write_text(json.dumps(pairs,indent=2)+'\n','ascii')
    for name in ('initial.json','moved.json'):
        shutil.copyfile(GUIDES/name,dest/'evidence'/name)
    info['atlas']=False
    atlasSeries=atlasSeries or post
    if (SHOTS/atlasSeries/'atlas_detail.png').exists():
        for key in ('atlas','atlas_detail'):
            shutil.copyfile(SHOTS/atlasSeries/(key+'.png'),dest/'evidence'/(key+'.png'))
        info['atlas']=True
    info['chapters']=[]
    if film:
        film=Path(film)
        cues=film.with_suffix('.json')
        if cues.exists():
            timeline=json.loads(cues.read_text('utf8'))
            assert sha(film)==timeline['sha256']
            names={'entrance':'Касса','thread':'Мастерская','panorama':'Мосты','lamp':'Прожектор',
                   'wardrobe':'Гардероб','sconce':'Фонари','windlass':'Лебёдка','aisle':'Сорока','phase':'Вторая фаза'}
            if any(c['shot']=='regie' for c in timeline['clips']):names['regie']='Световая ложа'
            for clip in timeline['clips']:
                if clip['shot'] in names:
                    info['chapters'].append([clip['frame']/timeline['fps'],names[clip['shot']]])
            assert len(info['chapters'])==len(names)
            shutil.copyfile(cues,dest/'evidence/timeline.json')
        if film.resolve()!=(dest/'Theatre.mp4').resolve():shutil.copyfile(film,dest/'Theatre.mp4')
    info['assembled']=dest.resolve()==DEST
    info['film']=(dest/'Theatre.mp4').is_file()
    info['walk']=link_walk(journey,dest) if journey else None
    info['sounds']=[]
    if ff:
        from listening import export
        info['sounds']=export(dest,ff)
    template=(HERE/'playbill.html').read_text('utf8')
    assert template.count('/*PLAYBILL*/')==1
    html=template.replace('/*PLAYBILL*/',json.dumps(info,ensure_ascii=False,separators=(',',':')).replace('</','<\\/'))
    (dest/'index.html').write_text(html,encoding='utf8')
    print('Local viewer',len(info['views']),'paired angles',sum(len(a['rooms']) for a in info['acts']),'rooms',len(info['stock']),'checks. Video',info['film'])
if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser()
    for arg in ('before','after','film','dim'):parser.add_argument(arg)
    parser.add_argument('--book')
    parser.add_argument('--ffmpeg')
    parser.add_argument('--journey')
    for opt in ('rooms','regie','passage','plates'):parser.add_argument('--'+opt,nargs=2)
    parser.add_argument('--routes',nargs='*',default=[])
    args=parser.parse_args()
    make(args.before,args.after,args.film,args.dim,args.book,routes=args.routes,roomSeries=args.rooms,ff=args.ffmpeg,journey=args.journey,
         regie=args.regie,passage=args.passage,plates=args.plates)
