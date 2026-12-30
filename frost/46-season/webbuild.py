"""Build the offline seasonal planner against the unmodified R11 atlas and jars."""
from pathlib import Path
import argparse, re, json, zipfile, shutil, hashlib, math
from rates import pricebook,fmt
here=Path(__file__).resolve().parent
def read(p):return p.read_text('utf-8-sig')
def checked(s,before,after):
    if s.count(before)!=1:raise ValueError((before,s.count(before)))
    return s.replace(before,after)
def events():
    data=read(here/'src/northatlas/Season.java')
    page=read(here/'src/fw/aware/SeasonPage.java')
    q=read(here/'src/northatlas/QuestDef.java')
    villagers=read(here.parent/'21-wide-atlas/atlas/src/Sites.java')
    def array(key,src=data):
        return json.loads('['+re.search(r'\b'+key+r'=\{([^}]*)\}',src,re.S)[1]+']')
    npc=re.findall(r'^\s*[A-Z_]+\("[^"]+",\s*"([^"]+)"',villagers,re.M)
    quests=re.findall(r'new QuestDef\("[^"]+",\s*(\d+),\s*"([^"]+)"',q)
    sites=re.findall(r'new Landmark\("([^"]+)",(-?\d+),(-?\d+),(-?\d+)\)',data)
    assert (len(npc),len(quests),len(sites))==(6,14,8)
    rewards=[int(x) for x in re.findall(r'new QuestDef\([^\n]+,(\d+)\),?\s*$',q,re.M)]
    assert len(rewards)==len(quests)
    def tasks(which):return [[quests[i][1],rewards[i],npc[int(quests[i][0])]] for i in array(which)]
    # Browser-only bearings measured from Frost1211's shared spawn (level.dat).
    # No XYZ coordinates or world data are exported to the browser.
    def place(n,x,y,z):
        dx,dz=int(x)-1680,int(z)+1571
        direction=math.floor(.5+math.atan2(dx,-dz)*4/math.pi)%8
        heading=['север','северо-восток','восток','юго-восток','юг','юго-запад','запад','северо-запад'][direction]
        return [n,1,f'{heading} · {math.floor(math.hypot(dx,dz)+.5)} бл.']
    cats=[
        [['Первые шаги',3,'Начало игры']],
        [[n,1]for n in npc],tasks('STORY'),tasks('SIDE'),
        [place(*site) for site in sites],
        [[n,4]for n in array('BOSS')],[[n,1]for n in array('BOSS')],
        [['Личные достижения · '+str(n),1]for n in array('HONORS')],
        [[n,1]for n in ['15 врагов','50 врагов','100 врагов','10 видов врагов','25 врагов в подземельях']],
        [[n,1]for n in ['Сварить 5 разных зелий','Выковать комплект железной брони','Добыть алмаз','Приготовить 5 разных блюд','Собрать и запустить механизм Create']],
        [['Открыто блоков · '+str(n),1]for n in array('LUCKY')],
        [['Белый лес',1,'Тайная комната воспоминаний'],['Оранжерея',1,'За паровой завесой у дренажа']]
    ]
    assert [sum(t[1] for t in items) for items in cats]==array('MAX') and sum(array('MAX'))==80
    return dict(total=sum(array('MAX')),names=array('LEFT',page),guides=array('GUIDES',page),art=array('ART',page),items=cats,maximum=array('MAX'))
def build(original,base,output):
    assert output.resolve()!=original.resolve()
    output.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(base/'FrostEye-1.0.0.jar')as ar:tree,books,N=pricebook(ar)
    def save(name,s): (output/name).write_text(s,'utf8',newline='\n')
    def parse(name):
        return json.JSONDecoder().raw_decode(read(original/name).split('=',1)[1].strip())[0]
    catalog=parse('data46.js')
    chapters=parse('trees21.js')
    native={n['nativeIndex']:n for n in tree if n['b']!=10}
    ids={int(i):n for i,n in native.items()}
    for n in catalog['all']:
        if n['b']==10:continue
        i=n['nativeIndex']
        assert i in N and N[i]['group']==n['b']
        n['cost']=N[i]['cost']
        if i==96:
            n.update(name=native[i]['name'],description=native[i]['desc'],limits=native[i]['hint'],display=[dict(key='value',label='Лечение',format='#'),dict(key='time',label='Время',format='#')],rankData=[dict(value='4 HP',time='2 с'),dict(value='5 HP',time='1,25 с')])
        ids[i]=n
    for ch,book in zip(chapters['volumes'],books,strict=True):
        assert ch['index']==book['number'] and ch['name']==book['name']
        ch.update(gate=book['gate'],gateBranch=None,points=book['price'],task=book['task'],nativeIndex=book['id'])
        for n,native_node in zip(ch['nodes'],book['nodes'],strict=True):
            i=native_node['id']
            assert n['index']==native_node['number'] and n['id']==native_node['key']
            n.update(nativeIndex=i,cost=N[i]['cost'],name=N[i]['name'])
            ids[i]=n
    def prereq(group):
        return [dict(id=ids[q]['ref'] if q<159 or q>170 else '4.11.'+str(q-158),rank=lvl) for q,lvl in group]
    for ch in chapters['volumes']:
        base_row=N[ch['nativeIndex']]
        assert len(base_row['req'])==1
        ch.update(requires=prereq(base_row['req'][0]),rank2Requires=prereq(base_row['extra']))
        for n in ch['nodes'][1:]:
            n['prereq']=[prereq(g)for g in N[n['nativeIndex']]['req']]
    for n in catalog['all']:
        if n['b']!=10:
            n['prereq']=[prereq(g) for g in N[n['nativeIndex']]['req']]
    assert set(N)==set(ids)
    save('data46.js','window.catalog='+fmt(catalog)+'\n')
    save('trees21.js','window.catalog.specializations21='+fmt(chapters)+';\n')
    arch=checked(read(original/'archer10.js'),"id:'fw.archery.'+key,ref:","nativeIndex:158+n,id:'fw.archery.'+key,ref:")
    save('archer10.js',arch)
    s=read(original/'special21.js')
    s=s[:s.index('  function reset(v)')]+"""  function reset(v){Season12.open(v.nativeIndex)}
  function resetAll(){Season12.open(999)}
  function options(){Season12.open()}
"""+s[s.index('  const linkHash='):]
    s=checked(s,'return show||(ordinarySpent','return (ordinarySpent')
    s=checked(s,'if(!v||!known(find(v)))','if(!v||!known(find(v))||Season12.block(v))')
    s=checked(s,'pts=161','pts=3')
    s=checked(s,"v.gateBranch===6?'В алхимии':'В основных навыках'","'В основных навыках'")
    s=checked(s,"show?'от '+v.gate+' очков':Math.min(v.gate,points)","points")
    s=checked(s,'if(!show&&!atMax&&!baseOK','if(!atMax&&!baseOK')
    s=checked(s,"    const heading='<h2 class=\"cardName\">'+y.name","    if(Season12.block(v))dependencies='<p class=\"lim12\">'+Season12.block(v)+'</p>'+dependencies\n    const heading='<h2 class=\"cardName\">'+y.name")
    s=checked(s,"+(y.basis==='current'?' · из игры':'')","")
    save('special21.js',s)
    s=read(original/'ui47.js')
    s=re.sub(r'^function settings\(\).*$','function settings(){Season12.open()}',s,flags=re.M)
    s=checked(s,"slots=['magic.lance','magic.pulse','','']","slots=['','','','']")
    s=checked(s,"for(let i of [1,2,3,7,8])ranks['4.4.'+i]=1","")
    s=checked(s,"$('#points').innerHTML=","$('#points').setAttribute('aria-label','Сезонный путь. Свободно очков · '+pts);$('#points').innerHTML=")
    save('ui47.js',s)
    cfg=events()
    cfg['nodes']={i:[n['group'],n['school'],n['gate'],n['cost'],n['req'],n['extra']]for i,n in N.items()}
    save('season-data.js','window.seasonSource='+fmt(cfg)+';\n')
    for f in (here/'web').glob('season12.*'):shutil.copyfile(f,output/f.name)
    for i,place in enumerate(cfg['items'][4]):
        name=f'season-field-{i}.png'
        shutil.copyfile(here/'web'/name,output/name)
    for n in ['lesser','greater']:
        shutil.copyfile(here/('assets/frosteye/textures/item/'+n+'_oblivion.png'),output/('scroll-'+n+'.png'))
    with zipfile.ZipFile(base/'LuckyGroundwork.jar') as lucky:
        (output/'season-lucky.png').write_bytes(lucky.read('assets/luckygroundwork/textures/block/lucky_block.png'))
    revisions={x.name:hashlib.sha256(x.read_bytes()).hexdigest()[:10]for x in output.iterdir()if x.suffix in ('.js','.css') and x.is_file()}
    for name in ['index','Archer','Northern-Archer','Sniper','Specializations','Season','Field']:
        text=read(original/('index.html' if name in ('Season','Field') else name+'.html'))
        text=checked(text,'<body','<link rel="stylesheet" href="season12.css"><body'+(' data-season="field"' if name=='Field' else ' data-season="on"' if name=='Season' else ''))
        text=checked(text,'<script>Special21.boot()</script>','<script src="season-data.js"></script><script src="season12.js"></script><script>Special21.boot();Season12.init()</script>')
        if name=='Field':text=re.sub(r'<title>.*?</title>','<title>Полевой атлас · Исследование мира</title>',text)
        if name=='Season':text=re.sub(r'<title>.*?</title>','<title>Северный атлас · Сезонный путь</title>',text)
        for key,rev in revisions.items():
            text=re.sub(r'(?<=[="\'])'+re.escape(key)+r'(?:\?v=[-\w.]+)?',key+'?v='+rev,text)
        save(name+'.html',text)
    print(f'{len(N)} skills, {sum(sum(n["cost"]) for n in N.values())} points, {len(books)} books. {output}')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    for arg in ['original','base','output']:a.add_argument(arg,type=Path)
    p=a.parse_args()
    build(p.original,p.base,p.output)
