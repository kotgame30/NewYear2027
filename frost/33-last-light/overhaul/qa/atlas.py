"""A local guide to the rooms the player can actually reach in the W11 save.
Run atlas.py <setup/runtime-return> <showcase> --walk <walk> --side <walk> --caches <walk> --movie <walk>.
The map is drawn directly from support cells. It does not open or write player worlds.
"""
from pathlib import Path as P
import argparse, csv, hashlib, json, math, os, shutil, sys
from collections import defaultdict

qa=P(__file__).parent.resolve()
sys.path.insert(0,str(qa.parent/'checks'))
# The W11 block reader expects its runtime as the first positional argument.
if __name__=='__main__':import layout

def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def get(path):return json.loads(path.read_text('utf8'))
# Min/max coordinates of each plan, in blocks. North is always up.
floors=[
 ('Сад и питомник',2134,2268,-2864,-2776,135,150,'136–150'),
 ('Котельная',2088,2204,-2865,-2799,101,109,'103'),
 ('Мастерская',2190,2274,-2865,-2799,101,109,'103–105'),
 ('У корней',2135,2275,-2865,-2777,64,102,'65')]
# The coordinates mark reachable points, including a viewing position east of the tree.
stops=[
 (0,'portal',2168,141,-2783,'Ворота','От подножия на 2168 / 69 / −2676 поднимайтесь на север между фонарями. Вершина лестницы на 72 блока выше.'),
 (0,'well',2168,141,-2824,'Стеклянный пол','Из зимнего сада видно дерево внизу. Основной путь уходит направо к лифту и дальше на восток.'),
 (0,'balcony',2168,150,-2813,'Три бутона','На балконе приседайте при совпадении белых отметок. Успех поможет в первой смене фазы босса. Можно пропустить.'),
 (0,'lower',2226,136,-2808,'Нижние гряды','После лифта на развилке есть спуск к воде. Вдоль каналов можно дойти до склада и снова подняться к верхней дороге.'),
 (0,'wheel',2257,146,-2838,'Вентиляция','В дальнем конце найдите штурвал. Нажмите на рукоять и проверьте три светящихся индикатора.'),
 (0,'lift',2195,141,-2832,'Клеть лифта','Вернитесь на запад. Когда вентиляция работает, встаньте в центре круглой метки и присядьте.'),
 (1,'video-stop',2195,103,-2832,'Нижняя остановка','Лифт опускает на 38 блоков. Обойдите шахту с севера или юга. Путь к топке ведёт на запад.'),
 (1,'lampTrue',2117,103,-2842,'Фонарь у воды','Поток воды и тёплый свет на перилах помогают найти северную сторону котельной. Топка восточнее фонаря.'),
 (1,'boiler',2127,103,-2846,'Топка','Запустите отопление. После свиста решётка выпускает пар. Уйдите с неё или перепрыгните струю.'),
 (1,'action-drive',2109,103,-2827,'Рукоять','Западная ветвь необязательна. Поверните рукоять и идите прямо к концу канала. Если привод остановился, включите его снова.'),
 (1,'steam',2098,103,-2827,'Отвод пара','У конца канала сбросьте давление. Возвращайтесь мимо печи на восток и обойдите шахту.'),
 (2,'keeper-glass',2210,103,-2829,'Вход в цех','От лифта идите на восток. После пуска отопления проход свободен. У вспышек Старшей витражницы меняется безопасная полоса.'),
 (2,'action-mirror1',2234,103,-2820,'Нижнее зеркало','С южной стороны поверните первое зеркало. Проследите за медной линией на полу.'),
 (2,'video-mirror2',2236,105,-2832,'Второе зеркало','Поднимитесь к центральной грани. Поворот второго зеркала связан с первым. Следите за лучом у приёмника.'),
 (2,'gate',2255,103,-2832,'Ворота под розой','Дождитесь открытия створок. На повторном подходе после решения работает короткий путь с приседанием.'),
 (3,'descent',2262,101,-2828,'Длинный спуск','Спуститесь по лестнице в конце мастерской. Нижний коридор поворачивает на запад, затем на север.'),
 (3,'arcade',2239,65,-2791,'Подвесные стёкла','Под стеклянными подвесами идите на запад. Поверните направо вдоль стены до восточного порога.'),
 (3,'done-threshold',2202,65,-2832,'Восточный порог','Соберите группу перед входом. Бой начнётся, когда игрок пересечёт порог со стороны спуска.'),
 (3,'elm',2178,65,-2832,'Мёртвое дерево','Дерево отмечает центр арены. Между рамой и Стекольщиком можно спровоцировать таран. Отойдите вбок до контакта.'),
 (3,'arrival',2168,65,-2805,'Возврат в сад','После победы идите к южному краю арены. Переход вернёт к входу в зимний сад.')]
optional={'balcony','lower','lampTrue','action-drive','steam'}

def material(s):
    if s in ('snow_block','grass_block','stone','podzol','barrier','lucky_block') or s.endswith(('_fence','_wall','_leaves')):return None
    if s in ('water','ice'):return 2
    if 'glass' in s or 'lantern' in s or 'light' in s:return 3
    if 'copper' in s or s.endswith('_planks'):return 4
    if 'stairs' in s:return 5
    if 'deepslate' in s or 'blackstone' in s:return 6
    if s.endswith(('bricks','andesite','slab')):return 1
    return 7

def plans():
    garden=layout.flood((2168,141,-2783))
    lower=layout.flood((2195,103,-2832),True,True)
    assert (len(garden),len(lower))==(21866,10159)
    for i,k,x,y,z,_,_ in stops:
        assert (x,y,z) in (garden if not i else lower),(k,x,y,z)
    panes={}
    for line in layout.approved().splitlines():
        x,z,low,high,old,new=line.split()
        for y in range(int(low),int(high)+1):panes[int(x),y,int(z)]=new
    plans=[]
    for i,(name,x0,x1,z0,z1,lo,hi,label) in enumerate(floors):
        grid=[[0]*(x1-x0+1) for _ in range(z0,z1+1)]
        for x,y,z in sorted(garden if i==0 else lower,key=lambda v:v[1]):
            if not (x0<=x<=x1 and z0<=z<=z1 and lo<=y<=hi):continue
            base=panes.get((x,y-1,z),layout.block(x,y-1,z))
            k=material(base)
            if k:grid[z-z0][x-x0]=k
        rows=[''.join(map(str,row)) for row in grid]
        assert sum(len(s)-s.count('0') for s in rows)>1000
        plans.append(dict(name=name,x=x0,z=z0,rows=rows,label=label))
    return plans
def tracks(lab,plans,walk,side,caches):
    from walks import samples
    release=get(lab/'proof/release-sessions.json')['tests']
    logs={}
    if caches not in release:
        history=get(lab/'proof/cache-source.json')['tests'][caches]
        assert history['historicalMenus'] and history['mode']=='steamcaches'
        release[caches]=history
    for tag in (walk,side,caches):
        t=release[tag];d=lab/'proof'/tag
        assert t['trace']['sha256']==sha(d/'walk.csv') and sha(d/'run.log')==t['logSHA256']
        assert t.get('guest') and not t['stock'] and set(t['clicks'])>={'vent','heat','mirror1','mirror2'}
        origin='hinge' if t.get('historicalMenus') else 'patch'
        assert t['mods']=={k:sha(lab/origin/k) for k in ('Nocturne.jar','FrostLastLightDecor.jar')}
        logs[tag]=samples(d,t['legs'])
    assert release[walk]['mode']=='steam' and 'total' in release[walk]
    assert 'garden' in release[side]['mode']
    assert len(release[caches]['menus'])==11 and 'total' in release[caches]
    # Segment the live trace at world transports. Keep XYZ resolution of one tenth of a block.
    def path(tag,keys,index):
        def clip(v):
            x,y,z,t=v
            if index=='beds':return (2209.7<=x<=2230.95 and z>=-2832) or (y<141 and x>2209)
            if index=='lift':return x>=2194
            if index=='entry':return x<=2197
            if index=='hall':return x<=2204
            if index=='shop':return 2192<=x and y>=102
            if index=='steps':return y<=102
            if index=='tree':return y<75
            return True
        p=[];lines=[];prev=None
        for key in keys:
            for v in logs[tag][key]:
                if not clip(v) or prev and math.dist(v[:3],prev[:3])>3.1:
                    if len(p)>1:lines.append(p)
                    prev=None;p=[]
                if not clip(v):continue
                q=[round(v[0],1),round(v[2],1)]
                if not p or math.dist(q,p[-1])>.15:p.append(q)
                prev=v
        if len(p)>1:lines.append(p)
        assert lines,index
        return lines
    sources=[
        [(walk,['vent'],'main'),(walk,['lift'],'lift'),(side,['petal0','petal1','petal2','petal3'],'buds'),(side,['vent'],'beds')],
        [(walk,['heat'],'main'),(walk,['mirror1'],'hall'),(walk,['drive','valve'],'steam'),(caches,list(release[caches]['menus'])+['return'],'cache')],
        [(walk,['mirror1','mirror2','gate','threshold'],'shop')],
        [(walk,['threshold'],'steps'),(walk,['boss'],'tree'),(walk,['escape'],'tree')]]
    for plan,group in zip(plans,sources):
        lines=defaultdict(list)
        for tag,keys,index in group:
            if index=='beds' and 'wet' not in release[tag]['mode']:continue
            code={'lift':'back','buds':'extra','beds':'extra','steam':'extra','cache':'cache'}.get(index,'road')
            lines[code].extend(path(tag,keys,index))
        plan['paths']=dict(lines)
    return {key:value['pos'] for key,value in release[caches]['menus'].items()}

def replay(lab,output,tag,plans):
    from reel import Film
    from walks import samples
    path=lab/'proof'/tag
    info=get(lab/'proof/release-sessions.json')['tests'][tag]
    film=Film(path)
    assert info['trace']['sha256']==sha(path/'walk.csv') and info['logSHA256']==sha(path/'run.log')
    assert info['movie']['frames']==film.frames and info['movie']['fps']==20 and not film.tour
    checksum=sha(film.movie)
    assert checksum==get(path/'video-check.json')['sha256']
    assert info['guest'] and not info['stock'] and set(info['clicks'])>={'vent','heat','mirror1','mirror2','valve'}
    assert info['mods']=={k:sha(lab/'patch'/k) for k in ('Nocturne.jar','FrostLastLightDecor.jar')}
    # CSV tick 0 precedes movement. The recorder writes frame 0 at the end of tick 1.
    raw=samples(path,info['legs'])
    assert list(raw)==list(film.scenes)[:-1]
    for key,rows in raw.items():assert rows[-1][-1]==film.scenes[key][1],key
    with (path/'walk.csv').open(encoding='ascii') as f:
        track=[[int(row['tick']),*[float(row[k]) for k in ('x','y','z','yaw','hp')]] for row in csv.DictReader(f)]
    assert track[0][0]==0 and track[-1][0]==info['total']['t'] and all(0<b[0]-a[0]<=2 for a,b in zip(track,track[1:]))
    assert [b[0] for a,b in zip(track,track[1:]) if math.dist(a[1:4],b[1:4])>3]==[film.scenes[k][1] for k in ('lift','escape')]
    def at(key):return film.scenes[key][0]
    def enter(key,fn):return next(p[-1] for p in raw[key] if fn(*p[:3]))-1
    # Camera sections follow the recorded route. The lower beds and the pool-side
    # lamp are optional detours on another route, so they have no fake seek point.
    chapters=[
      (0,-1,'stairs','Подъём на 72 блока'),
      (at('atrium'),0,'portal','Вход под стеклянный свод'),
      (enter('atrium',lambda x,y,z:z<=-2813),0,'well','Окно к мёртвому дереву'),
      (at('petal0'),0,'balcony','Три бутона'),
      (at('vent'),0,'wheel','Вентиляция и Смотритель корней'),
      (at('lift'),0,'lift','Возвращение к лифту'),
      (at('heat')-1,1,'video-stop','Обход шахты'),
      (enter('heat',lambda x,y,z:x<=2140),1,'boiler','Пуск отопления'),
      (at('drive'),1,'action-drive','Привод'),
      (at('valve'),1,'steam','Сброс давления'),
      (at('return'),1,'return','Путь обратно через котельную'),
      (enter('mirror1',lambda x,y,z:x>=2195),2,'keeper-glass','Старшая витражница'),
      (enter('mirror1',lambda x,y,z:x>=2220),2,'action-mirror1','Нижнее зеркало'),
      (at('mirror2'),2,'video-mirror2','Второе зеркало'),
      (at('gate'),2,'gate','Открытые ворота'),
      (enter('threshold',lambda x,y,z:y<=102),3,'descent','Спуск к корням'),
      (enter('threshold',lambda x,y,z:y<=65.15),3,'arcade','Подвесные стёкла'),
      (enter('threshold',lambda x,y,z:z<=-2814 and y<=66),3,'done-threshold','Восточный порог'),
      (at('boss'),3,'elm','Стекольщик'),
      (at('escape'),3,'arrival','Путь к выходу'),
      (at('arrival')-1,0,'finish','Возврат в сад')]
    assert all(a[0]<b[0] for a,b in zip(chapters,chapters[1:]))
    assert len(set(c[2] for c in chapters))==len(chapters)
    assert set(p[1] for p in stops)-{c[2] for c in chapters}=={'lower','lampTrue'}
    for t,x,y,z,yaw,hp in track:
        i=next(layer for start,layer,_,_ in reversed(chapters) if start<=max(0,t-1))
        if i<0:continue
        plan=plans[i]
        assert 0<=z-plan['z']<len(plan['rows']) and 0<=x-plan['x']<len(plan['rows'][0]),(t,x,y,z,i)
    return dict(src=P(os.path.relpath(film.movie,output)).as_posix(),sha=checksum,
                frames=film.frames,fps=20,track=track,chapters=chapters)

def main(runtime,output,walk,side,caches,movie):
    lab=runtime.resolve().parents[1]
    assert layout.rt.resolve()==runtime.resolve() and (lab/'setup/runtime-return/frost-1211.marker').is_file()
    assert output.resolve().parent==lab
    bg=plans()
    points=[]
    for i,(layer,key,x,y,z,label,text) in enumerate(stops,1):
        assert (output/f'stills/D03/{key}.png').is_file(),key
        level=bg[layer]
        assert 0<=z-level['z']<len(level['rows']) and 0<=x-level['x']<len(level['rows'][0])
        points.append(dict(n=i,layer=layer,key=key,pos=[x,y,z],name=label,text=text,extra=key in optional))
    bins=tracks(lab,bg,walk,side,caches)
    folder=output/'stills/D03/stores'
    folder.mkdir(parents=True,exist_ok=True)
    for key in bins:
        old=lab/'proof'/caches/('approach-'+key+'.png')
        dest=folder/(key+'.png')
        assert old.is_file() and old.stat().st_size>10000
        if dest.exists():assert sha(old)==sha(dest)
        else:shutil.copyfile(old,dest)
    body=(qa/'atlas.html').read_text('utf8')
    data=dict(plans=bg,stops=points,bins=bins,replay=replay(lab,output,movie,bg))
    if caches not in get(lab/'proof/release-sessions.json')['tests']:
        body=body.replace('</main>','<p>Путь к бочкам снят в предыдущем прогоне. Основной маршрут и видео записаны в итоговой версии.</p></main>')
    body=body.replace('/*MAP*/null',json.dumps(data,ensure_ascii=False,separators=(',',':')))
    assert len(body.encode('utf8'))<1000000
    (output/'MAP.html').write_text(body,'utf8')
    print(len(bg),'maps',len(points),'stops',len(bins),'locations',len(body.encode('utf8')),'bytes')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('runtime',type=P)
    a.add_argument('output',type=P)
    a.add_argument('--walk',required=True)
    a.add_argument('--side',required=True)
    a.add_argument('--caches',required=True)
    a.add_argument('--movie',required=True)
    main(**vars(a.parse_args()))
