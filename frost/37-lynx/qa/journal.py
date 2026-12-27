"""Index untouched first-person frames. Each filename is fixed by the
actual reached index. No screenshot is substituted if an event was missed."""
from common import *
import re
def names():
    titles={k:title for k,title,text in (s.split('\t')for s in (HERE/'captions.tsv').read_text('utf8').splitlines())}
    titles.update(
        roof='Крыша казарм',eastRim='Восточная кромка ущелья',tunnel='Из D8 через тоннель',
        tunnelBack='Обратно через тоннель',Trail='Южная тропа',arsenal='Сундук в оружейной',Cross='К подъёму на башню',
        hatch='Люк погреба',cellar='Засов со стороны погреба',locker='Личный ящик',closet='Тайник кладовой',
        handle='Рукоять склада',floe='Шесть огней на льду',exitIce='Уступ у воды',relic='Тайник насосной',
        wheel='Колесо машинной',west='Левая линия давления',crank='Привод Create',east='Правая линия давления',
        sluice='Штурвал заслонки',lookout='Боковое реле',cable='У троса с лентами',left1='Левый барабан · 1',
        left2='Левый барабан · 2',right1='Правый барабан',weight='Стопор противовеса',short='Короткий путь к D1',
        threshold='Подход к шлюзу',westStair='Западная лестница',gallery='Галерея с носилками',
        sill='Односторонний уступ',runout='Нижняя площадка',reachD1='У развилки к мосту',D1exit='Снова в овраге')
    for i in range(1,5):titles['echo'+str(i)]=f'Реле · {i} из 4'
    return {k:v for k,v in titles.items()}
def label(titles,name):
    k=re.sub("^([A-E][1-8])[bc]$",r"\1",name)
    if name=='D1c':return titles[k]+' · из тоннеля'
    if name=='D5b':return titles[k]+' · после запуска реле'
    return titles[k]+(' · обратно' if k!=name else '')
def compile_journal(tag,target,alternate=False):
    run=RUN/tag
    info=json.loads((run/'journey.json').read_bytes())
    folder=target/('detour' if alternate else 'trail')
    folder.mkdir()
    titles=names()
    def copy(name):
        p=run/(name+'.png')
        assert p.is_file()and p.stat().st_size>10000,p
        shutil.copyfile(p,folder/p.name)
        return folder.name+'/'+p.name
    rows=[]
    for name,row in info['route'].items():
        i=row['index']
        assert i==len(rows)
        title=label(titles,name)
        screen=copy('%02d-%s'%(i,name))
        menu=copy('menu-'+str(i+1)) if name in ('arsenal','hatch','locker','closet','floe','relic')else None
        pos=', '.join(str(round(float(s),1))for s in row['position'].strip('()').split(', '))
        seconds=(row['tick']-info['start'])//20
        rows.append(dict(title=title,key=name,file=screen,menu=menu,seconds=seconds,
                         at=round((row['tick']-100)/20,2),start=rows[-1]['at']+.05 if rows else 0,
                         stamp=f'{seconds//60:02}:{seconds%60:02}',xyz=pos,hp=row['hp']))
    assert sum(bool(row['menu']) for row in rows)==(0 if alternate else 6)
    assert info['victory'] and rows[-1]['key']=='D1exit'
    clip=run/'play-E2.mp4'
    assert clip.stat().st_size>2000000 and info['shots_recorded']['play-E2']>500
    shutil.copyfile(clip,folder/'court.mp4')
    from replay import copy_replay
    copy_replay(tag,folder,alternate)
    return rows
