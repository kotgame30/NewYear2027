"""Emit underlying assets, generated in-memory from the authored files in this checkout."""
import gunsmith,relicsteel,metal,choreography
import json

def resources(src,orig,defs,dump):
    a='assets/frosteye/';d='data/frosteye/'
    assert [row['id']for row in defs]==list(range(1,22)) and len({row['key'] for row in defs})==21
    common={a+'forge/plans.json':dump(defs)}
    from gauntlet import gauntlet
    common[a+'forge/glove.bin']=gauntlet()
    models={i:relicsteel.make(i,defs) for i in range(1,24)}
    tags={'swords':[],'enchantable/sword':[],'enchantable/bow':[],'enchantable/crossbow':[],'enchantable/durability':[],'enchantable/fire_aspect':[]}
    langs={lo:json.loads(orig.read(a+'lang/'+lo+'.json')) for lo in ('ru_ru','en_us')}
    buf=metal.io.BytesIO()
    metal.Image.new('RGBA',(4,4),(255,255,255,255)).save(buf,format='PNG')
    common[a+'textures/forge/ivory.png']=buf.getvalue()
    common[a+'textures/forge/temper.png']=metal.texture()
    for lo,lang in langs.items():
        lang.update({'key.frosteye.signature':'Приём оружия' if lo=='ru_ru' else 'Weapon technique',
            'key.frosteye.forge':'Северная кузница' if lo=='ru_ru' else 'Northern forge',
            'key.categories.winterforge':'Северная кузница' if lo=='ru_ru' else 'Northern forge'})
    for i,m in models.items():
        k=('high_noon' if i==22 else 'forge_ruby' if i==23 else defs[i-1]['key'])
        common[a+'forge/'+k+'.mesh']=m.encode()
        typ=('high_noon' if i==22 else 'ruby' if i==23 else defs[i-1]['style'])
        if i in gunsmith.KEYS:continue
        name={11:'Полночь',22:'Полдень',23:'Кузнечный рубин'}.get(i) or defs[i-1]['name']
        for lang in langs.values():lang['item.frosteye.'+k]=name
        common[a+'textures/item/'+k+'.png']=metal.paint(m,(80,80),icon=True,aa=3)
        common[a+'models/item/'+k+'.json']=dump({'parent':'minecraft:item/generated','textures':{'layer0':'frosteye:item/'+k}})
        if i==23:continue
        tags['enchantable/durability'].append('frosteye:'+k)
        if i not in (5,7,20):
            for tag in ('swords','enchantable/sword','enchantable/fire_aspect'):tags[tag].append('frosteye:'+k)
            choreography.choreograph(i,k,common,dump)
        if i in (7,20):
            tags['enchantable/'+typ].append('frosteye:'+k)
    for k,x in tags.items():common['data/minecraft/tags/item/'+k+'.json']=dump({'replace':False,'values':x})
    from bindings import generate
    generate(json.loads(orig.read(a+'chapters.json')),common,langs,dump)
    for lo,lang in langs.items():common[a+'lang/'+lo+'.json']=dump(lang)
    common[d+'recipe/forge_ruby.json']=dump({'type':'minecraft:crafting_shapeless','category':'misc',
       'ingredients':[{'item':'minecraft:amethyst_shard'}]+[{'item':'minecraft:redstone'}]*4,'result':{'id':'frosteye:forge_ruby','count':1}})
    # Keep the chapter format readable by earlier atlas tooling, without retired tasks.
    chapters=a+'chapters.json'
    pages=json.loads(orig.read(chapters))
    for page in pages:
        page['trial']=page['task']=''
    common[chapters]=dump(pages)
    tree=a+'textures/skills/tree.json'
    nodes=json.loads(orig.read(tree))
    for i,tail in [(50,' В испытании руна уже нанесена.'),(52,' Выбор в браузере действует на испытание.')]:
        nodes[i]['hint']=nodes[i]['hint'].removesuffix(tail)
    for node in nodes:
        if node['b']==10 and 'испытани' in node['desc']:
            node['desc']='Открывается книгой специализации.'
    common[tree]=dump(nodes)
    mix='frosteye.mixins.json'
    j=json.loads(orig.read(mix))
    j['mixins'].remove('CampMeal')
    for n in ('ForgeLayer','FirstGrip','GripLayer','GripPose','StockHands','BoreView'):
        if n not in j['client'] and (src/'java/fw/aware/mixin'/(n+'.java')).exists():j['client'].append(n)
    common[mix]=dump(j)
    print('Meshes',len(models),'groups',sum(len(m.faces) for m in models.values()),'quads',sum(sum(map(len,m.faces.values())) for m in models.values()),flush=True)
    pack=gunsmith.archive(models,defs,dump)
    for assets in (common,pack):
        for k,b in assets.items():
            assert b and k==k.lower()
            if k.endswith('json'):json.loads(b)
    return common,pack
