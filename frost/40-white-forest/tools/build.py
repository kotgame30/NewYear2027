"""Rebuild our three mods and patch ONLY the Northern Atlas screen of the verified guest."""
from pathlib import Path
import argparse,hashlib,os,json,subprocess,zipfile,tempfile,shutil
D=Path(__file__).resolve().parents[1]
JARS={'witchvisual':('FrostWitch.jar','witch'),'rimewild':('Rimewild.jar','mobs'),'snowroot':('Snowroot.jar','forest')}
ATLAS='FrostNorthernAtlas.jar'
def compact(o):
    return json.dumps(o,ensure_ascii=False,indent=2).encode('utf-8')+b'\n'
def entries(base):
    return {f.relative_to(base).as_posix():f.read_bytes() for f in base.rglob('*') if f.is_file()and f.name!='.gitkeep'}
def write(dest,files):
    with zipfile.ZipFile(dest,'w') as archive:
        for name,value in sorted(files.items()):
            info=zipfile.ZipInfo(name,(2026,12,26,0,0,0))
            archive.writestr(info,value,compress_type=0 if name.endswith(('.ogg','.gz','.png')) else 8,compresslevel=None)
def advancement(data):
    for k in json.loads((D/'design/marks.json').read_text('utf8')):
        name=k['id']
        display=dict(title=dict(text=k['title']),description=dict(text=k['goal']),icon=dict(id='minecraft:'+k['icon']),
                 show_toast=True,announce_to_chat=False,hidden=False,
                 frame='challenge' if name=='mistress' else 'goal' if name in ('hart','apprentice')else 'task')
        content=dict(criteria={'visit':{'trigger':'minecraft:impossible'}},display=display)
        if k['parent']:content['parent']='snowroot:forest/'+k['parent']
        else:display['background']='minecraft:textures/block/deepslate_tiles.png'
        data['data/snowroot/advancement/forest/'+name+'.json']=compact(content)
def check_combat(data):
    for name in ('ice_melee','ice_ground','ice_projectile'):
        k='data/frostwitchvisual/damage_type/'+name+'.json'
        if json.loads(data[k])!={'exhaustion':.1,'message_id':'mob','scaling':'never'}:
            raise ValueError('Unexpected damage type '+name)
    for tag,kind in [('is_projectile','ice_projectile'),('bypasses_cooldown','ice_projectile'),('bypasses_shield','ice_ground')]:
        k='data/minecraft/tags/damage_type/'+tag+'.json'
        if json.loads(data[k])!={'replace':False,'values':['frostwitchvisual:'+kind]}:
            raise ValueError('Unexpected damage tag '+tag)
def classpath(args):
    lib=args.minecraft/'libraries'
    neo=lib/'net/neoforged/neoforge/21.1.268'
    cp=[neo/'neoforge-21.1.268-client.jar',neo/'neoforge-21.1.268-universal.jar',
        lib/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar',
        args.base/ATLAS]
    assert all(t.is_file()for t in cp)
    cp.extend(k for k in sorted(args.libraries.rglob('*.jar')) if not any(t in k.as_posix() for t in
                ['/net/minecraft/server/','/net/neoforged/neoforge/21.1.268/']))
    cp.extend(f for f in sorted((lib/'org/lwjgl').rglob('*.jar'))if 'natives' not in f.name)
    return os.pathsep.join(str(f.resolve().as_posix())for f in cp)
def build(a):
    build=a.stage.resolve()
    build.mkdir(exist_ok=True,parents=True)
    with tempfile.TemporaryDirectory(dir=build)as work:
        w=Path(work)
        classes=w/'classes';classes.mkdir()
        sources=list((D/'src/fw').rglob('*.java'))
        if not a.core:
            from book import screen
            screen(w)
            sources.extend((D/'atlas').rglob('*.java'))
            sources.extend(w.glob('*.java'))
        cp=classpath(a)
        opts=w/'compile.args'
        opts.write_text('-cp "'+cp+'"\n'+'\n'.join('"'+f.resolve().as_posix()+'"' for f in sorted(sources)),'utf8')
        subprocess.run([a.javac,'--release','21','-encoding','UTF-8','-proc:none','-g:source,lines','-d',classes,'@'+str(opts)],check=True)
        for group,(out,resource) in JARS.items():
            data=entries(D/'resources'/resource)
            assert not any(k.endswith(('.java','.class')) for k in data)
            data.update({'fw/'+group+'/'+k:v for k,v in entries(classes/'fw'/group).items()})
            if group=='witchvisual':check_combat(data)
            if group=='snowroot':
                for f in ['bounds.bin','site.txt']:
                    data['data/snowroot/'+f]=(a.cache/f).read_bytes()
                assert list(map(int,(a.cache/'site.txt').read_text().split('|')))==sum([json.loads((D/'design/site.json').read_text())[q]for q in ('origin','entrance')],[])
                advancement(data)
            write(build/out,data)
            print(out,(build/out).stat().st_size)
        if a.core:return
        with zipfile.ZipFile(a.base/ATLAS)as old:
            data={k:old.read(k) for k in old.namelist() if not k.startswith('northatlas/AtlasScreen') and not k.endswith('/')}
        conf=json.loads(data['frostwar-skills.mixins.json'])
        conf.setdefault('client',[]).append('ForestProgress')
        data['frostwar-skills.mixins.json']=compact(conf)
        for k,v in entries(classes/'northatlas').items():
            assert k.startswith(('AtlasScreen','Forest','mixin/ForestProgress'))
            data['northatlas/'+k]=v
        write(build/ATLAS,data)
        print(ATLAS,(build/ATLAS).stat().st_size)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('stage','base','libraries','cache'):p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--minecraft',type=Path,default=Path(os.environ.get('APPDATA','.'))/'.minecraft')
    p.add_argument('--javac',default='javac')
    p.add_argument('--core',action='store_true')
    build(p.parse_args())
