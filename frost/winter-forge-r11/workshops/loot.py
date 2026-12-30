"""Place one uncommon volume and one rare leaf in the two different chests of each workshop."""
import copy,io,json,os,random,sys,zipfile,zlib,shutil
from collections import Counter
from pathlib import Path
import nbtlib as n
from apply import digest,check,execute,plan,unpack,location
from sites import demo,points,work

root=Path(__file__).resolve().parents[1]
stage=work/'BeforeLoot'
lab=demo.parents[2]
worlds=(demo,points,lab/'server/Frost1211')
package=work/'WorkshopLoot.zip'
temp=Path(os.environ['TEMP'])/'WinterHearth30'
build4=work/'Hearth04.zip'
expected={'uncommon':{1,2,4,8},'rare':{5,6,7,10}}
prefixes=('frosteye:codex_','frosteye:fragment_')

def catalogue():
    jars=[lab/side/'mods/FrostEye-1.0.0.jar'for side in ('client','server')]
    check(digest(jars[0].read_bytes())==digest(jars[1].read_bytes()),'Client/server mismatch')
    with zipfile.ZipFile(jars[0])as z:
        specs=json.loads(z.read('assets/frosteye/chapters.json'))
        lang=json.loads(z.read('assets/frosteye/lang/ru_ru.json'))
        for kind,numbers in expected.items():
            check({s['number']for s in specs if s['kind']==kind}==numbers,kind)
        out={}
        for s in specs:
            if s['kind'] not in expected:continue
            key=s['key'].split('.')[-1]
            for part in ((0,) if s['kind']=='uncommon'else(1,2,3)):
                short='fragment_'+key+'_'+str(part)if part else 'codex_'+key
                check('assets/frosteye/models/item/'+short+'.json'in z.namelist(),short)
                title=lang['item.frosteye.'+short]
                check(title.endswith(' · '+s['name']),title)
                out[s['number'],part]=dict(item='frosteye:'+short,chapter=s['number'],part=part,title=title)
    check(len(out)==16,'Missing item')
    return out

def layout(places,items,seed=20270105):
    # Shuffle without replacement within each band. No hunt for a duplicate leaf
    # can prevent a complete set. Each craft sees three distinct books and sets.
    rng=random.Random(seed)
    check([p['id']for p in places]==list(range(1,13)),'Site order')
    def draw(numbers):
        row=sorted(numbers)
        for _ in range(10000):
            seq=[]
            for band in range(3):seq.extend(rng.sample(row,4))
            if all(len({seq[k] for k,p in enumerate(places)if p['kind']==kind})==3
                   for kind in ('forge','hunt','rifle','herbs')):
                return seq
        raise RuntimeError('No matching distribution')
    books=draw(expected['uncommon'])
    for _ in range(500):
        leaves=draw(expected['rare'])
        if len(set(zip(books,leaves)))==12:break
    else:raise RuntimeError('Repeated pairing')
    parts={i:rng.sample([1,2,3],3)for i in leaves}
    sides=[0,1]*6;rng.shuffle(sides)
    for i,p in enumerate(places):
        book=items[books[i],0];leaf=items[leaves[i],parts[leaves[i]].pop()]
        queue=[book,leaf]if not sides[i]else[leaf,book]
        p['loot']=[dict(obj,slot=rng.choice([10,11,12,13,14,15,16]),pos=pos)
                   for obj,pos in zip(queue,p['chests'])]
    return places

def serialize(d):
    buf=io.BytesIO();d.write(buf);return buf.getvalue()
def containers(d):
    return {tuple(int(e[a])for a in 'xyz'):e for e in d['block_entities'] if e['id']=='minecraft:chest'}
def add(raw,p):
    d=n.File.parse(io.BytesIO(raw))
    check(serialize(d)==raw and digest(raw)==p['new'],p['name'])
    c=containers(d)
    check(sorted(c)==sorted(map(tuple,p['chests'])),p['id'])
    for loot in p['loot']:
        chest=c[tuple(loot['pos'])]
        check('LootTable'not in chest and p['name']in chest['CustomName'],p['name'])
        stack=chest['Items']
        check(len(stack)==2 and all(str(i['id']).startswith('minecraft:')and int(i['Slot'])!=loot['slot']for i in stack),p['id'])
        stack.append(n.Compound(Slot=n.Byte(loot['slot']),id=n.String(loot['item']),count=n.Int(1)))
    updated=serialize(d)
    # Removing exactly the two inserted entries must restore the original NBT byte for byte.
    undo=n.File.parse(io.BytesIO(updated))
    for ch in containers(undo).values():ch['Items'].pop()
    check(serialize(undo)==raw,p['name'])
    return updated

def create(dest):
    items=catalogue()
    with zipfile.ZipFile(build4)as old,zipfile.ZipFile(dest,'x')as z:
        places=layout(json.loads(old.read('places.json')),items)
        for p in places:
            name=str(p['id'])+'.z'
            raw=add(zlib.decompress(old.read(name)),p)
            p.update(previous=p['old'],old=p['new'],new=digest(raw))
            z.writestr(name,zlib.compress(raw,9))
        z.writestr('places.json',json.dumps(places,indent=2,ensure_ascii=False).encode())
    return places

def records():
    with zipfile.ZipFile(package)as z:return json.loads(z.read('places.json'))
def chunk(world,p):
    x,y,z=p['center']
    b=(world/'region'/p['region']).read_bytes()
    return unpack(b,x//16%32+32*(z//16%32))
def stacks(ch):
    return {int(i['Slot']):(str(i['id']),int(i.get('count',1)))for i in ch['Items']}
def verify(world,played=False):
    found=Counter()
    items=catalogue()
    with zipfile.ZipFile(build4)as old:
        for p in records():
            raw=chunk(world,p)
            if not played:check(digest(raw)==p['new'],p['name'])
            d=n.File.parse(io.BytesIO(raw))
            prior=containers(n.File.parse(io.BytesIO(zlib.decompress(old.read(str(p['id'])+'.z')))))
            out=containers(d)
            check(len(out)==2 and out.keys()==prior.keys(),p['name'])
            check(sorted(bool(a['part'])for a in p['loot'])==[False,True],p['id'])
            for item in p['loot']:
                pos=tuple(item['pos'])
                expected_stacks=stacks(prior[pos])
                expected_stacks[item['slot']]=(item['item'],1)
                check(stacks(out[pos])==expected_stacks and len(out[pos]['Items'])==3,(pos,stacks(out[pos])))
                check(p['name']in out[pos]['CustomName']and 'LootTable'not in out[pos],pos)
                found[item['item']]+=1
    check(found==Counter({a['item']:1 if a['part']else 3 for a in items.values()}),found)
    print(world.name,'12 volumes, 12 leaves, 48 original stacks intact')
def rehearse():
    # Test the identical release package against a pristine map and a stage-four campaign.
    for slot,source in [('BooksFresh',work/'original/Demo_World'),('BooksClient',stage/'Demo_World')]:
        target=temp/slot
        if slot=='BooksClient':shutil.copytree(source,target)
        else:
            (target/'region').mkdir(parents=True)
            for k in ('session.lock','fjord.campaign','lucky-sites.tsv'):shutil.copyfile(source/k,target/k)
            for p in records():shutil.copyfile(source/'region'/p['region'],target/'region'/p['region'])
        if slot=='BooksClient':
            before={p.name:digest(p.read_bytes())for p in (target/'region').glob('*')}
            try:execute([target],package,work/'LootTest',True,interrupt=5)
            except InterruptedError:pass
            else:raise AssertionError('Expected test interruption')
            check(all(digest(p.read_bytes())==before[p.name]for p in (target/'region').glob('*')),'Rollback failed')
        execute([target],package,work/'LootTest',True)
        verify(target)
        check(not plan(target,package),'reroll')
    shutil.copytree(stage/'Frost1211',temp/'BooksServer')
    execute([temp/'BooksServer'],package,work/'LootTest',True)
    verify(temp/'BooksServer')
    check(not (temp/'BooksServer/session.lock').exists(),'Temporary lock')
if __name__=='__main__':
    if not package.exists():
        for p in create(package):print(p['id'],*(a['title'] for a in p['loot']))
    if 'test'in sys.argv:rehearse()
