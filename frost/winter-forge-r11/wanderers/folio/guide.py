"""Assemble the field guide using screenshots from the QA client, never modified save data."""
from models import *
from cinema.cut import duration
import shutil
rest=[29,7,19,19,19,29,49,7]
action_shot=[45,66,45,49,53,53,106,61]
presets=[[22,76,83,31],[-21,88,84,36],[11,82,91,32],[25,74,85,31],[-48,78,101,29],[-14,78,94,29],[-49,106,103,44],[13,65,68,25]]
mechanics=[
('Ловит заклинания и снаряды перед собой. От перехвата сабля загорается, а у заклинателя на время пропадает голос. Следом Глухарь бросается вперёд.',
 'Дождись, пока фиолетовый круг погаснет. Обойди клинок сбоку и ударь, пока Глухарь опускает саблю.'),
('Три удара по бронзе поднимают три волны. Вторая замедляет, третья прикрывает Звонаря золотым щитом.',
 'Бирюзовые стрелки показывают разрыв. После каждого звона он меняет сторону. Атакуй, пока колокол затихает.'),
('Фиолетовый клинок режет снег по диагонали. Через 0,7 с его пересечёт золотой. Если оба заденут тебя, второй удар будет сильнее.',
 'Уйди с пересечения полос. Когда Плясун после взмахов поклонится, он будет получать больше урона.'),
('Оставляет на льду отражение и скользит в сторону. Через 0,8 с она попытается вернуться и ударить кинжалом.',
 'У настоящей Вдовы на маске есть трещина. Одним ударом разбей целое зеркало, чтобы сорвать возвращение и выпад.'),
('Над спиной загораются три руны. Рысь посылает меч по прямой, затем поворачивается к тебе и прыгает следом.',
 'Сойди с синей линии перед броском клинка. Для прыжка оставь место, чтобы ещё раз отступить в сторону.'),
('Камень в молоте меняется после каждого удара по земле. Рубин поджигает, аметист возвращает часть магического урона, изумруд лечит Клёпку.',
 'Выйди за круг до падения молота. Бей, когда Клёпка меняет камень. В этот момент его защита слабее.'),
('С каждой одиночной стрелой между рогами загорается звезда. После пятой малой звезды Звездорог выпускает сразу пять стрел веером.',
 'Полярная звезда горит постоянно. Считай только малые огни. Перед залпом скройся за толстым стволом или камнем.'),
('Прижимается к прикладу и фиксирует прицел. Первое попадание оставляет осколок льда на 10 с. Повторное раскалывает его и наносит больше урона.',
 'Увидев синий блик, сместись поперёк линии выстрела. Пока Филин передёргивает затвор, смени укрытие.')
]
def records():
    src=here/'src/fw/wander/Kind.java'
    health={k.lower():[int(a),int(b)]for k,a,b in re.findall(r'([A-Z]+)\s*\([^,]+,[^,]+,[^,]+,(\d+),(\d+),',src.read_text('utf8'))}
    assert sorted(health)==sorted(kinds)
    result=[]
    for i,d in enumerate(data()):
        hp,armor=health[d['id']]
        result.append(dict(id=d['id'],n=d['n'],name=d['title'],tint=d['color'],png=d['src'],book=d['book'],
            no=d['chapter'],weapon=d['weapon'],item=d['item'],hp=hp,armor=armor,view=presets[i],
            strike=mechanics[i][0],dodge=mechanics[i][1],start=sum(duration[:i])/20,length=duration[i]/20))
    return result
def copy_shots(shoot):
    folder=work/'runs'/shoot
    assert js(folder/'input.json')['sha']==sha(home/jar)
    assert 'WANDER DONE' in (folder/'console.txt').read_text('utf8','replace')
    path=dest/'views';path.mkdir(parents=True,exist_ok=True)
    taking={}
    for i,k in enumerate(kinds):
        for suffix,frame in (('',rest[i]),('-move',action_shot[i])):
            img=folder/'screenshots'/f'{k}-{frame}.png'
            out=path/(k+suffix+'.png')
            assert img.is_file()and img.stat().st_size>120000
            shutil.copyfile(img,out)
            assert sha(out)==sha(img)
            taking[out.name]=[img.name,sha(out)]
    record(work/'captures.json',dict(job=shoot,samples=taking))
# Real first-person captures on the ice in two different copies of Demo_World.
field_shots=[
    ("PolarTrail01",["direction","dancer-CROSS-8","codex","holding","atlas"],["trail","encounter","drop","picked","reading"]),
    ("PolarTrail02",["direction","bell-TOLL-18","codex","holding","unlocked"],["hint","wave","paladin","reward","unlocked"])
]
def field():
    for job,imgs,tags in field_shots:
        run=work/'runs'/job
        assert js(run/'input.json')['sha']==sha(home/jar)
        trace=(run/'console.txt').read_text('utf8','replace')
        assert 'WANDER PASS picked up'in trace and 'WANDER PASS actual atlas on client'in trace and 'WANDER DONE'in trace
        for image,tag in zip(imgs,tags,strict=True):
            raw=run/'screenshots'/(image+'.png')
            out=dest/'views'/('field-'+tag+'.png')
            shutil.copyfile(raw,out)
            assert sha(raw)==sha(out)
def publish():
    field()
    page=(here/'folio/guide.html').read_text('utf8')
    script=(here/'folio/turntable.js').read_text('utf8')
    assert '</script>'not in script
    obj=records()
    html=page.replace('/*RECORDS*/',dump(obj).decode('utf8').replace('</','<\\/')).replace('/*RENDERER*/',script)
    (dest/'index.html').write_text(html,encoding='utf8')
    print('Guide',len(obj),'entries',len(html))
if __name__=='__main__':
    if len(sys.argv)>1:copy_shots(sys.argv[1])
    publish()
