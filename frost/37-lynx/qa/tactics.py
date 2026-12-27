"""Bookmarks from observed target/clip telemetry only. No staged deaths or attack inserts."""
from common import RUN
from telemetry import source
import json,re

examples=[
 ('Дозор','snow_hound','dash bite','Снежный гончий','Перед броском гончий опускает корпус. Повернитесь к нему со щитом или сойдите с линии рывка.'),
 ('Дозор','watchman','sweep bash','Дозорный с фонарём','Дождитесь прохода оружия перед собой. Отвечать удобнее, когда рука уже идёт вниз.'),
 ('Дозор','ice','ambush claw','Ледолаз','Смотрите на потолок у прохода. При ударе сверху покиньте отмеченное место приземления.'),
 ('Дозор','moth','pollen veil','Метельник','Не стойте в завесе. Между залпами уйдите за простенок и сближайтесь от укрытия.'),
 ('Дозор','toad','spit swipe','Шлюзник','Уйдите от направления плевка. Если подходите вплотную, оставьте место для отхода после замаха.'),
 ('Старшие','watchman','ward','Старший фонарщик','Когда щит поднят, заходите сбоку. Попадание во фланг срывает замах. Лобовая атака оставляет вас перед ударом в секторе щита.'),
 ('Старшие','toad','swipe','Смотритель водосброса','Волна расходится от лап по полу. Прыгайте перед самым приближением гребня. Чем вы дальше, тем позже нужен прыжок.'),
 ('Рысь','lamplighter','arc pendulum','Цепь','Первые четыре тика Рысь следит за выбранной целью. Удар приходится на тики 12–15. Второй замах может начаться на 23-м тике.'),
 ('Рысь','lamplighter','rush','Рывок','После замаха отступите вбок. Поймайте момент торможения и жёлтую полосу здоровья.'),
 ('Рысь','lamplighter','retrace','Обратный след','Держитесь в стороне от следа и после рывка. На 44-м тике удар возвращается по той же линии.'),
 ('Рысь','lamplighter','brace','Защита','Дождитесь жёлтой полосы. При этой стойке окно ответа длится с 18-го по 35-й тик.'),
 ('Рысь','lamplighter','bell','Двойной звон','Сначала удар проходит по кольцу, ещё через секунду задевает центр. Переждите оба удара за кольцом или смените позицию между ними.'),
 ('Рысь','lamplighter','volley','Ледяной залп','Следите за линиями полёта с верхнего помоста. В группе следующей целью может стать напарник.'),
 ('Рысь','lamplighter','toll','Три волны','Перепрыгните три расходящихся круга. Волны выходят по очереди с интервалом 28 тиков.'),
 ('Рысь','lamplighter','stalk pounce','Прыжок через двор','Выйдите из полосы прыжка, пока Рысь примеряется. До завершения всей серии не спешите за ней.'),
 ('Рысь','lamplighter','exhaust','Передышка','После серии прыжков полоса становится жёлтой. Это короткое окно для ответа, пока Рысь не вернулась к охоте.')
]

def marks(tag):
    run=RUN/tag
    info=json.loads((run/'journey.json').read_bytes())
    raw=source(tag)
    leaders=set(re.findall(r'^LYS \d+ \w+ LEADER .* actor=(\d+)$',raw,re.M))
    assert len(leaders)>=2
    pattern=r'^LYS (\d+) (\w+) FILM (\d+) (\w+) (\w+) (-?\d+) (\S+) (\S+) actor=(\d+)$'
    camera=dict(re.findall(r'^LYS \d+ (\w+) CAMERA (\w+)$',raw,re.M))
    samples=[]
    for tick,key,frame,kind,clip,age,hp,distance,actor in re.findall(pattern,raw,re.M):
        tick=int(tick);frame=int(frame)
        assert frame<=info['shots_recorded']['play-'+key]
        samples.append((tick,key,frame,kind,clip,int(age),float(distance),actor))
    marks=[]
    for category,role,clips,title,note in examples:
        options=[]
        for t,k,f,kind,clip,age,dist,actor in samples:
            if kind!=role or clip not in clips.split():continue
            if (category=='Старшие')!=(actor in leaders):continue
            # Prefer a complete cue observed near its beginning and held on
            # the same actor. For bosses a projectile can be at long range.
            same=[p for p in samples if p[-1]==actor and p[4]==clip and t-5<=p[0]<t+35]
            score=(len(same)-.043*abs(age-4)-.13*abs(dist-3.1))
            options.append((score,t,k,clip,f,actor))
        if not options:continue
        score,t,k,clip,f,actor=max(options)
        at=(t-100)/20
        marks.append(dict(title=title,group=category,actor=actor,clip=clip,frame=f,tick=t,
                          key=k,behind=camera.get(k)=='THIRD_PERSON_BACK',anchor=info['route'][k]['index'],at=at,open=max(0,at-1.42),note=note,
                          stamp=f'{int(at)//60:02}:{int(at)%60:02}'))
    assert marks
    print('Recorded encounters',len(marks),[r['clip']for r in marks])
    (run/'tactics.json').write_text(json.dumps(marks,ensure_ascii=False,indent=2)+'\n','utf8')
    return marks
if __name__=='__main__':
    import sys
    marks(sys.argv[1])
