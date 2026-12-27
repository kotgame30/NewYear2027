from pathlib import Path
import tempfile,sys,json,zipfile,subprocess,hashlib,os,io,copy
D=Path(__file__).resolve().parent
sys.path[:0]=[str(D.parent/x) for x in ('41-skill-trial','36-skill-check/qa','35-return/qa')]
import arsenal as a,guard,credit

def rules(jar):
    doc=dict(jar=jar.name,sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),keep=[],patches={})
    def delta(x,y):
        return {k:delta(x[k],v) if isinstance(v,dict) and k in x else v for k,v in y.items() if x.get(k)!=v}
    with zipfile.ZipFile(jar)as z:
        for path in z.namelist():
            if not path.startswith(a.PREFIX) or path.endswith('/'):continue
            k=path[len(a.PREFIX):]
            if not a.keep(k):continue
            doc['keep'].append(k)
            if k.startswith('data/tacz/data/guns/'):
                b=a.parse(z.read(path))
                patch=delta(b,a.tune(copy.deepcopy(b),Path(k).stem.removesuffix('_data')))
            elif k.startswith('compat_1_21_1/data/tacz/data/blocks/'):
                b=a.parse(z.read(path))
                dest=a.table(copy.deepcopy(b),Path(k).stem)
                patch=delta(b,dest)
                if 'tabs' in patch:
                    patch['tabs']={t['id']:delta(next(x for x in b['tabs'] if x['id']==t['id']),t) for t in dest['tabs']}
            elif k=='data/tacz/recipe_filters/default.json':
                patch=dict(whitelist=['tacz:'+x for x in sorted(a.RECIPES)],blacklist=[])
            else:continue
            doc['patches'][k]=patch
    assert len([k for k in doc['keep'] if k.startswith('data/tacz/index/guns/')])==3
    return json.dumps(doc).encode()

def build(orig,mods,lib,mc):
    nf=mc/'net/neoforged/neoforge/21.1.268'
    cp=[nf/'neoforge-21.1.268-client.jar',nf/'neoforge-21.1.268-universal.jar',mc/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    cp.extend(j for j in sorted(lib.rglob('*.jar')) if not any(k in j.as_posix() for k in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
    with tempfile.TemporaryDirectory()as tmp:
        tmp=Path(tmp)
        for name in orig.namelist():
            if name.startswith('northatlas/') and name.endswith('.class'):orig.extract(name,tmp)
        cp.extend([tmp,*sorted(mods.glob("*.jar"))])
        args=tmp/'args.txt'
        args.write_text('-cp "'+os.pathsep.join(p.as_posix()for p in cp)+'"','utf8')
        changes={}
        def compile(*src):
            subprocess.run(['javac','--release','21','-encoding','UTF-8','-proc:none','@'+str(args),'-d',tmp,*src],check=True)
        for p,edit in [(guard.SOURCE,lambda s:s.replace(guard.OLD,guard.NEW)),(credit.PATH,credit.transform)]:
            k='northatlas/'+p.stem+'.class'
            compile(p)
            assert (tmp/k).read_bytes()==orig.read(k),k
            f=tmp/p.name
            f.write_text(edit(p.read_text('utf8')),'utf8',newline='\n')
            compile(f)
            changes[k]=(tmp/k).read_bytes()
            assert changes[k]!=orig.read(k)
        compile(D/'CombatLoader.java',D/'CombatPack.java')
        for k in ('northatlas/CombatPack.class','northatlas/mixin/CombatLoader.class'):changes[k]=(tmp/k).read_bytes()
        k='frostwar-skills.mixins.json'
        mix=json.loads(orig.read(k));mix['mixins'].append('CombatLoader')
        changes[k]=json.dumps(mix).encode()
        changes['northatlas/combat.json']=rules(next(mods.glob('tacz-*.jar')))
        return changes

def datapack(mods):
    with tempfile.TemporaryDirectory()as t:
        p=Path(t)
        (p/'server.properties').touch()
        (p/'Frost1211').mkdir()
        (p/'mods').mkdir()
        a.configure_world(p,mods)
        return {f.relative_to(p/'Frost1211/datapacks/fw041').as_posix():f.read_bytes() for f in (p/'Frost1211/datapacks/fw041').rglob('*') if f.is_file()}
