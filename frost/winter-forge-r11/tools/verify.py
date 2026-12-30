"""Offline release audit. The original Eye jar and the five checksums stay pinned."""
from build import *
import struct,io,math
from collections import Counter

def guard(cond,msg):
    if not cond: raise RuntimeError(str(msg))
def mesh(data,i):
    b=io.BytesIO(data)
    def take(fmt):return struct.unpack('>'+fmt,b.read(struct.calcsize('>'+fmt)))
    magic,n,count=take('iii')
    guard(magic==0x52494d45 and n==i and 0<count<96,('mesh',i,n))
    faces=0;names=set()
    for _ in range(count):
        name=b.read(take('H')[0]).decode('ascii')
        x,y,z,q=take('3fi')
        guard(name and name not in names and 0<q<5000 and all(map(math.isfinite,(x,y,z))), (i,name,q))
        names.add(name);faces+=q
        guard(len(b.read(q*28))==q*28,(name,q))
    guard(not b.read(1),(i,'trailing bytes'))
    return {'groups':count,'quads':faces,'pieces':sorted(names)}
def archive(z):
    guard(len(set(z.namelist()))==len(z.infolist()),'Duplicate entry')
    guard(not any(n.startswith('/')or '..' in n.split('/')or '\\' in n for n in z.namelist()),'Invalid path')
    guard(z.testzip() is None,'Corrupt archive')
def library_models(z,spec):
    import hashlib
    records={}
    for b in spec:
        key=b['key'].split('.')[-1]
        records['codex_'+key]='Тайная книга · '+b['name']
        if b['kind']=='rare':
            for n,num in enumerate(('I','II','III'),1):
                records[f'fragment_{key}_{n}']=f"Фрагмент {num} · "+b['name']
    guard(len(records)==33 and {b['number'] for b in spec if b['kind']=='rare'}=={5,6,7,10},'Rare books')
    # One recipe per rare identity and one hidden recipe-book hint per set.
    keys={b['key'].split('.')[-1] for b in spec if b['kind']=='rare'}
    recipes='data/frosteye/recipe/'
    hints='data/frosteye/advancement/recipes/misc/'
    for prefix in (recipes,hints):
        guard({p for p in z.namelist() if p.startswith(prefix+'codex_')}==
              {prefix+'codex_'+k+'.json' for k in keys},prefix)
    for k in keys:
        leaf=[f'frosteye:fragment_{k}_{i}' for i in range(1,4)]
        file='codex_'+k+'.json'
        code='frosteye:codex_'+k
        r=json.loads(z.read(recipes+file))
        guard(r['type']=='minecraft:crafting_shapeless' and r['result']==dict(id=code,count=1)
              and r['ingredients']==[dict(item=v) for v in leaf],file)
        adv=json.loads(z.read(hints+file))
        guard(adv['rewards']=={'recipes':[code]} and adv['requirements']==[['has_fragment','has_the_recipe']]
              and adv['criteria']['has_fragment']==dict(trigger='minecraft:inventory_changed',conditions={'items':[{'items':leaf}]})
              and adv['criteria']['has_the_recipe']==dict(trigger='minecraft:recipe_unlocked',conditions={'recipe':code}),file)
    folder='assets/frosteye/'
    for prefix,suffix in [('models/item/','.json'),('textures/item/','.png')]:
        root=folder+prefix
        guard({n for n in z.namelist()if n.startswith((root+'codex_',root+'fragment_'))}==
              {root+n+suffix for n in records},root)
    for lang in ('ru_ru','en_us'):
        names=json.loads(z.read(folder+'lang/'+lang+'.json'))
        guard(all(names['item.frosteye.'+k]==v for k,v in records.items()),lang+' books')
    variants=set();textures=set()
    for key in records:
        art=json.loads(z.read(folder+'models/item/'+key+'.json'))
        data=z.read(folder+'textures/item/'+key+'.png')
        textures.add(hashlib.sha256(data).digest())
        guard(data[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',data[16:24])==(128,128),key)
        guard(art['textures']['0']==art['textures']['particle']=='frosteye:item/'+key,key)
        views=art['display']
        guard({'gui','ground','fixed','firstperson_righthand','firstperson_lefthand',
               'thirdperson_righthand','thirdperson_lefthand'}==set(views),key)
        for hand in ('lefthand','righthand'):
            guard(all(.2<=x<=.42 for x in views['firstperson_'+hand]['scale']),key)
        guard(2<len(art['elements'])<160,key)
        variants.add(tuple(tuple(e['from']+e['to']) for e in art['elements']))
        for e in art['elements']:
            guard(all(-16<=a<b<=32 for a,b in zip(e['from'],e['to'])) and e['faces'],key)
            for face in e['faces'].values():
                guard(face['texture']=='#0' and all(0<=v<=16 for v in face['uv']),key)
    guard(len(variants)==len(textures)==33,'Duplicate geometry or textures')
    return {'volumes':21,'fragments':12,'binding_recipes':len(keys),'unique_shapes':len(variants),'unique_textures':len(textures)}

def audit():
    receipt=js(out/'build.json')
    guard(release==receipt['release'] and receipt['base']==cfg['baseline'],'Mismatched inputs')
    for k,v in cfg['baseline'].items(): guard(sha(base/k)==v,('Original changed',k))
    guard(receipt['original']==receipt['base'][eye],'Inconsistent manifest')
    checks={k:sha(out/k)for k in (eye,pack)}
    guard(checks==receipt['installed'],'Rebuild required')
    fields=['passive','tip','awakening','plus','name','lore','type']
    guard([d['id'] for d in defs]==list(range(1,22)) and len({d['key']for d in defs})==21,'Recipes')
    for k in fields:guard(len({d[k]for d in defs if d[k].strip()})==21,k)
    with zipfile.ZipFile(out/eye)as z,zipfile.ZipFile(base/eye) as orig,zipfile.ZipFile(out/pack)as guns:
        archive(z);archive(guns)
        changed=set(receipt['entries'])
        import classcheck
        linkage=classcheck.check(orig,z,changed,release)
        guard(set(receipt['deleted'])==classcheck.RETIRED,'Unexpected removed classes')
        unchanged=set(orig.namelist())-changed-classcheck.RETIRED
        guard(set(z.namelist())==changed|unchanged,'Unexpected entry list')
        guard(not set(z.namelist())&classcheck.RETIRED,'Retired class')
        forbidden=[k[:-6].encode() for k in classcheck.RETIRED]+[b'fw/aware/Pilgrimage']
        for k in z.namelist():
            if k.endswith('.class'):
                blob=z.read(k)
                guard(not any(x in blob for x in forbidden),('Dangling trial reference',k))
        guard(sorted(guns.namelist())==receipt['guns'],'Different TaCZ manifest')
        for n in unchanged:
            guard((orig.getinfo(n).CRC,orig.getinfo(n).file_size)==(z.getinfo(n).CRC,z.getinfo(n).file_size),n)
        for n in changed:
            if n.endswith('.class'):
                guard(n.startswith('fw/aware/')and not re.search(r'/(R11|FrostReel|FrostStages|WinterLook|RimeLab|FrameWriter|TwoHunters|SeasonFixture|SmithTest|ArmsTester)',n),n)
                guard(z.read(n)[:8]==b'\xca\xfe\xba\xbe\x00\x00\x00A',n)
            if n.endswith('.json'):json.loads(z.read(n))
        for n in guns.namelist():
            if n.endswith('.json'):json.loads(guns.read(n))
        spec=json.loads(z.read('assets/frosteye/chapters.json'))
        relics=json.loads(z.read('assets/frosteye/long_night/collection.json'))
        guard(len(spec)==21 and sum(len(d['nodes'])for d in spec)==108 and sum(len(n['cost'])for d in spec for n in d['nodes'])==138 and len(relics)==40,'Original content')
        guard(json.loads(z.read('assets/frosteye/forge/plans.json'))==defs,'Stale plans')
        guard('assets/frosteye/long_night/collection.json' not in changed,'Unexpected relic overlay')
        original=json.loads(orig.read('assets/frosteye/chapters.json'))
        guard(spec==[dict(p,trial='',task='') for p in original],'Unexpected chapter change')
        tree='assets/frosteye/textures/skills/tree.json'
        old_nodes=json.loads(orig.read(tree));nodes=json.loads(z.read(tree))
        guard(len(old_nodes)==len(nodes),'Tree size')
        for i,(before,after) in enumerate(zip(old_nodes,nodes)):
            expected=before.copy()
            if i in (50,52):expected['hint']=before['hint'].split(' В испытании')[0].split(' Выбор в браузере')[0]
            if before['b']==10 and 'испытани' in before['desc']:expected['desc']='Открывается книгой специализации.'
            guard(expected==after,('Unexpected tree change',i))
        for lang in ('en_us','ru_ru'):
            n='assets/frosteye/lang/'+lang+'.json'
            before=json.loads(orig.read(n));after=json.loads(z.read(n))
            guard(all(after.get(k)==v for k,v in before.items()),'Old text changed '+lang)
        mix='frosteye.mixins.json'
        old=json.loads(orig.read(mix));new=json.loads(z.read(mix))
        old['mixins'].remove('CampMeal')
        guard('CampMeal' not in new['mixins'],'Trial campfire hooks')
        for side in ('client','mixins'):
            guard(set(old[side])<=set(new[side]) and len(set(new[side]))==len(new[side]),side)
        guard('ForgeLayer' in new['client'] and 'GunFlight' in new['mixins'],'Missing hooks')
        guard(('fw/aware/SeasonScroll.class'in z.namelist())==season,'Edition mismatch')
        if release=='13':
            guard('FieldBearing' in new['client'],'Compass mixin missing')
            for n in ('SurveyRoute','FieldCompass','mixin/FieldBearing','SeasonPage','SeasonProgress'):
                key='fw/aware/'+n+'.class'
                guard(z.read(key)==orig.read(key),key)
            guard(sha(base/'tacz'/pack)==cfg['priorPack'],'Previous gun pack')
        key='fw/aware/Loadout$Request.class'
        _,api0,refs0=classcheck.readclass(orig.read(key))
        _,api1,refs1=classcheck.readclass(z.read(key))
        removed={(owner,name) for owner,_,name,_ in refs0-refs1}
        guard(api0==api1 and not refs1-refs0 and removed=={
            ('fw/aware/Pilgrimage','index'),('fw/aware/Pilgrimage','begin'),('fw/aware/Pilgrimage','trials'),
            ('java/util/Map','containsKey'),('net/minecraft/server/level/ServerPlayer','closeContainer')},
            'Unexpected change to the loadout protocol')
        books=library_models(z,spec)
        meshes={};native={}
        for i,k in enumerate([d['key']for d in defs]+['high_noon','forge_ruby'],1):
            meshes[k]=mesh(z.read('assets/frosteye/forge/'+k+'.mesh'),i)
            ammo={2:'tacz:9mm',10:'tacz:12g',21:'tacz:792x57'}.get(i)
            if ammo:
                gc=json.loads(guns.read('data/winterforge/data/guns/'+k+'_data.json'))
                guard(gc['ammo']==ammo and 'data/winterforge/index/guns/'+k+'.json'in guns.namelist(),k)
                clip=json.loads(guns.read('assets/winterforge/animations/'+k+'.animation.json'))['animations']
                guard({'draw','put_away','inspect','reload_empty','reload_tactical','shoot'}<=clip.keys(),k)
                if i==21:guard('bolt'in clip and 'shoot_scope'in clip,k)
                for suffix in ('','_dawn'):
                    guard('assets/winterforge/geo_models/gun/'+k+suffix+'.json'in guns.namelist(),k)
                    guard(guns.read('assets/winterforge/textures/gun/slot/'+k+suffix+'.png')[:4]==b'\x89PNG',k)
                native[k]={'ammo':ammo,'clips':list(clip)}
            else:
                guard(z.read('assets/frosteye/textures/item/'+k+'.png')[:4]==b'\x89PNG',k)
                guard('assets/frosteye/models/item/'+k+'.json' in z.namelist(),k)
        bc=sum(n.startswith('assets/frosteye/player_animations/') for n in changed)
        attrs=sum(n.startswith('data/frosteye/weapon_attributes/') for n in changed)
        rests=sum('assets/frosteye/player_animations/rest_' in n for n in changed)
        guard((bc-rests,rests,attrs)==(44,6,16),'Melee clips')
        totals={**books,'models':len(meshes),'groups':sum(v['groups']for v in meshes.values()),'quads':sum(v['quads']for v in meshes.values()),'bc_clips':bc-rests,'rest_poses':rests,'bc_items':attrs,'gun_clips':sum(len(v['clips'])for v in native.values()),'unchanged':len(unchanged),'linkage':linkage}
    return dict(release=release,base=receipt['base'],installed=checks,models=meshes,totals=totals,guns=native)

def matrix(prefix):
    d=stage/'tests'/(prefix+'Matrix')
    receipt=js(out/'build.json')
    evidence=js(d/'checks.json')
    guard(evidence['assets']==receipt['installed'] and evidence['version']==release and not evidence['failures'],prefix)
    guard(len(evidence['tests'])==evidence['expected']==(11 if season else 19)and evidence['part']=='full',prefix)
    for job,total in evidence['tests'].items():
        folder=d.parent/job
        guard(js(folder/'input.json')['assets']==evidence['assets'],job)
        guard(total>0 and ('TOTAL pass='+str(total)+' fail=0')in(folder/'summary.txt').read_text('utf-8'),job)
    return sum(evidence['tests'].values())
if __name__=='__main__':
    data=audit()
    record(out/'verified.json',data)
    print(release,data['totals'],data['installed'])
    if len(sys.argv)>1:print('Verified checks',matrix(sys.argv[1]))
