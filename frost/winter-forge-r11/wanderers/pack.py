"""Frost War roaming mini-bosses. Build a separate NeoForge mod for both sides.
Run from the winter-forge-r11 workspace with tools on PYTHONPATH and WINTER_RELEASE=13.
The art source, generated rig files, and QA fixtures are independent of live worlds.
"""
from build import src,root,stage,lab,eye,js,dump,sha,classpath,compile_java,write,package,record,release
import sys,os,zipfile,tempfile,json,io,hashlib,shutil,re
from pathlib import Path
assert release=='13' and __debug__
here=Path(__file__).resolve().parent
proof=src/'release/Wanderers'
work=Path(os.environ.get('WAND_WORK',stage/'Wanderers7'))
home=work/'build'
mod='frostwanderers'
jar='FrostWanderers-1.0.0.jar'
kinds=['capercaillie','bell','dancer','widow','lynx','smith','stag','owl']
path='assets/'+mod+'/'
def data():
    config=js(proof/'concepts.json')
    with zipfile.ZipFile(lab/'server/mods'/eye)as z:
        specs={a['number']:a for a in json.loads(z.read('assets/frosteye/chapters.json')) if a['kind']=='epic'}
        assert set(specs)=={3,9,11,12,13,14,20,21}=={p['chapter']for p in config}
        for p,k in zip(config,kinds,strict=True):
            b=specs[p['chapter']]
            assert p['book']==b['name'] and k+'.png' in p['src']
            key='codex_'+b['key'].split('.')[-1]
            assert 'assets/frosteye/models/item/'+key+'.json'in z.namelist()
            p['id']=k;p['item']='frosteye:'+key
    return config
def assets(render=True):
    from audio_bank import add_sounds
    out={}
    add_sounds(out)
    out['META-INF/neoforge.mods.toml']=(here/'neoforge.mods.toml').read_bytes()
    out['pack.mcmeta']=dump({'pack':{'description':'Frost War · Странники Долгой ночи','pack_format':34}})
    lang={'entity.frostwanderers.afterimage':'Осколок зеркала','entity.frostwanderers.comet':'Осколок севера'}
    for p in data():
        k=p['id']
        table={'type':'minecraft:entity','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':p['item']}]}]}
        out[f'data/{mod}/loot_table/entities/{k}.json']=dump(table)
        lang['entity.'+mod+'.'+k]=p['title']
    for k in ['afterimage','comet']:
        out[f'data/{mod}/loot_table/entities/{k}.json']=dump({'type':'minecraft:entity','pools':[]})
    for tag in ['freeze_immune_entity_types','powder_snow_walkable_mobs']:
        out[f'data/minecraft/tags/entity_type/{tag}.json']=dump({'replace':False,'values':[mod+':'+k for k in kinds]})
    for locale in ['ru_ru','en_us']:out[path+'lang/'+locale+'.json']=dump(lang)
    if render:
        from art import generate
        for key,value in generate(kinds).items():out[path+key]=value
    return out
def sources():
    return sorted((here/'src').rglob('*.java'))
def build(mode='release'):
    assert mode in ('release','logic','compile','look')
    home.mkdir(exist_ok=True,parents=True)
    with tempfile.TemporaryDirectory(dir=home,prefix='classes-')as td:
        files=sources()
        deps=[p for p in classpath(lab/'client/mods') if p.name!=jar]
        classes=compile_java(files,Path(td)/'compiled',deps)
        print('Java',len(files),'sources',len(classes),'classes')
        if mode=='compile':return
        assert all(k.startswith('fw/wander/')and not any(x in k for x in ('Test','Probe','Gallery','Fixture','CheckQA'))for k in classes)
        add={**classes,**assets(mode!='logic')}
        target=home/(jar if mode=='release' else mode+'.jar')
        package(target,add)
        with zipfile.ZipFile(target)as z:
            assert len(z.namelist())==len(add)and z.testzip()is None
            for key,blob in add.items():
                assert z.read(key)==blob
                if key.endswith('.json'):json.loads(blob)
        stamp={'file':target.name,'sha256':sha(target),'entries':len(add),'eye':sha(lab/'server/mods'/eye),
               'inputs':{p.relative_to(here).as_posix():sha(p)for p in files+[here/'pack.py',here/'neoforge.mods.toml',here/'audio_bank.py']+sorted((here/'art').glob('*.py'))+sorted(p for p in (here/'audio').rglob('*') if p.is_file())}}
        record(home/(target.name+'.json'),stamp)
        print(target,len(add),target.stat().st_size,stamp['sha256'])
if __name__=='__main__':build(*sys.argv[1:])
