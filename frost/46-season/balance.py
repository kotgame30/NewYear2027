"""Offline estimates. Input is a generated catalogue. No profile or save is touched."""
from pathlib import Path
import json,sys
from webbuild import events
def check(build):
    nodes={int(k):v for k,v in json.loads((build/'nodes.json').read_text('utf-8')).items()}
    books=json.loads((build/'books.json').read_text('utf-8'))
    ev=events()
    assert ev['total']==80
    assert len(nodes)==237 and sum(len(r['cost']) for r in nodes.values())==387
    names={0:'Выживание',1:'Ближний бой',2:'Огнестрел',3:'Магия',11:'Лучник',4:'Скрытность',6:'Алхимия',7:'Оборона'}
    school=['Мороз','Руны','Духи','Пламя','Тьма','Лечение']
    def setof(g):
        return {k:len(n['cost']) for k,n in nodes.items() if n['group']==g or g>=300 and n['group']==3 and n['school']==g-300}
    def cost(a):return sum(sum(nodes[k]['cost'][:v]) for k,v in a.items())
    def profile(label,groups,add,total):
        # Apply prerequisites to purchased ranks, including alternatives and rank-two gates.
        goal={k:v for g in groups for k,v in setof(g).items()}
        goal.update(add)
        a={};order=[]
        while a!=goal:
            last=len(order)
            for k,rank in goal.items():
                n=nodes[k];v=a.get(k,0)
                if v>=rank:continue
                if n['group']>=140:
                    if k!=n['group'] and not a.get(n['group']):continue
                    if cost({q:a[q]for q in a if nodes[q]['group']<140})<n['gate']:continue
                ok=lambda pairs:all(a.get(j,0)>=u for j,u in pairs)
                if n['req'] and not any(ok(r) for r in n['req']):continue
                if v and not ok(n['extra']):continue
                a[k]=v+1;order.append(k)
            assert last!=len(order),(label,{j:(nodes[j]['name'],nodes[j]['req'],nodes[j]['extra']) for j in goal if goal[j]!=a.get(j,0)})
        reading=[b for b in books if b['id'] in a]
        assert len(reading)<=2 and sum(b['gate']==30 for b in reading)<=1
        spent=cost(a)
        assert spent==total,(label,spent)
        return {'name':label,'spent':spent,'at70':70-spent,'at80':80-spent,
                'books':[b['name'] for b in reading],'orderedRanks':order}
    fits=[
        profile('Выживание и Кочевник',[0,147],{},50),
        profile('Оборона и Несгибаемый',[7,144],{},56),
        profile('Алхимия и Трансмутационный алхимик',[6,143],{},60),
        profile('Лучник и Северный стрелок',[11,171],{},64),
        profile('Огнестрел и Снайпер',[2,172],{1:1,2:1,77:1},67),
        profile('Пламя, Тьма и Пиромант',[303,304,156],{},71),
        profile('Маг-ассасин',[304,157],{76:3,77:2,81:2,83:2,85:2,0:3,1:2,106:3},72),
        profile('Весь ближний бой и Берсерк',[1,145],{},86)]
    # Each identifier represents a real, distinct server award. Model only the pacing.
    codes=['S','N0 N1 N2 N3 N4 N5','Q0 Q2 Q4 Q6 Q7 Q9','Q1 Q3 Q5 Q8 Q10 Q11 Q12 Q13',
           'L0 L1 L2 L3 L4 L5 L6 L7','F0 F1 F2 F3','R0 R1 R2 R3','H2 H5 H8 H11 H15 H19 H24 H30',
           'C15 C50 C100 T10 E25','A I D P K','B3 B10 B25','X Y']
    actions={}
    for i,words in enumerate(codes):
        for key,row in zip(words.split(),ev['items'][i],strict=True):
            assert key not in actions
            actions[key]=(i,row[1],row[0])
    active=['S N0 N1 N2 Q0 L0 H2 B3','N3 N4 N5 Q2 Q3 Q5 I H5','F0 C15 Q4','Q6 Q10 L1 P H8',
            'F1 L2 T10 B10','Q7 Q8 L3 D K H11','F2 E25 L4 C50','Q9 Q11 R0 L5 H15','F3 X','Q1 R1 L6 H19 A']
    def run(label,expeditions,hours,expected):
        seen=set();earned=0;rows=[];bySource=[0]*12
        for steps in expeditions:
            gain=0
            for key in steps.split():
                if key in seen:continue
                ix,value,title=actions[key]
                if key.startswith("R"):assert "F"+key[1:] in seen
                seen.add(key);earned+=value;gain+=value;bySource[ix]+=value
            rows.append(dict(earned=earned,gain=gain,steps=[actions[k][2]for k in steps.split()]))
        assert earned==expected and all(x<=m for x,m in zip(bySource,ev['maximum'])),(earned,label)
        return dict(label=label,hours=hours,earnings=earned,bySource=bySource,pointsPerHour=round((earned-3)/hours,2),expeditions=rows)
    sessions=[
        run('Пять коротких вылазок',active[:5],10,39),
        run('Активное прохождение',active,20,70),
        run('Те же цели за один заход',[' '.join(active)],20,70),
        run('Все цели',[*active[:6],active[6]+' Y',active[7]+' Q12 Q13 L7 H24',active[8]+' R2 C100',active[9]+' R3 H30 B25'],40,80),
        run('Повтор одного босса',['S F0 R0']+['R0 F0']*9,20,8)]
    assert sessions[1]['bySource']==sessions[2]['bySource']
    assert sessions[1]['bySource']==[3,6,12,6,7,16,2,6,4,5,2,1]
    assert sessions[3]['bySource']==ev['maximum']
    return dict(branches=[[title,len(setof(k)),cost(setof(k))] for k,title in names.items()],
            schools=[[v,cost(setof(j+300))]for j,v in enumerate(school)],
            specializations=[[b['name'],b['gate'],b['price'],len(b['nodes'])] for b in books],
            profiles=fits,sessions=sessions)
if __name__=='__main__':
    data=check(Path(sys.argv[1]))
    print(json.dumps(data,ensure_ascii=False,indent=2))
