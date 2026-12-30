"""Stage 8. Build and verify a single additive mod for R13."""
from build import src,root,lab,stage,release,eye,defs,js,record,sha,dump,compile_java,classpath,package
from pathlib import Path
import tempfile,sys,os,json,zipfile,shutil,re
assert __debug__ and release=='13'
here=Path(__file__).resolve().parent
work=Path(os.environ.get('LEGEND_TEST',stage/'Legend8'))
work.mkdir(exist_ok=True,parents=True)
jar='FrostLegendBooks-1.0.0.jar'
artifact=work/jar
out=src/'release/LegendBooks'
sides=('client','server')
def deps():
    return [p for p in classpath(lab/'client/mods')if p.name!=jar]
def pool():
    with zipfile.ZipFile(lab/'server/mods'/eye)as z:
        specs=[a for a in json.loads(z.read('assets/frosteye/chapters.json')) if a['kind']=='legendary']
        assert len(specs)==5 and [a['number'] for a in specs]==[15,16,17,18,19]
        keys=re.findall(r'book\("([a-z_]+)"\)',(here/'src/fw/legends/LegendBooks.java').read_text('utf8'))
        assert keys==[a['key'].split('.')[-1] for a in specs]
        result=[]
        for key,a in zip(keys,specs,strict=True):
            ident='codex_'+key
            assert 'assets/frosteye/models/item/'+ident+'.json'in z.namelist()
            result.append(dict(item='frosteye:'+ident,book=a['name'],root=a['id'],number=a['number'],
                               weapon=next(d['name']for d in defs if d['id']==a['number'])))
        return result
def inputs():
    return sorted((here/'src').rglob('*.java'))+[here/k for k in ['neoforge.mods.toml','frostlegendbooks.mixins.json','legend.py']]
def fingerprints():
    return {f.relative_to(here).as_posix():sha(f)for f in inputs()}
def build():
    files=inputs()
    with tempfile.TemporaryDirectory(dir=work)as d:
        add=compile_java([f for f in files if f.suffix=='.java'],Path(d)/'compiled',deps())
        assert len(add)==3 and all(k.startswith('fw/legends/')for k in add)
        add['META-INF/neoforge.mods.toml']=files[-3].read_bytes()
        add[files[-2].name]=files[-2].read_bytes()
        assert len(pool())==5
        package(artifact,add)
        with zipfile.ZipFile(artifact)as z:
            assert len(z.namelist())==len(add)and z.testzip()is None
            for key,blob in add.items():assert z.read(key)==blob and b'net/minecraft/client/'not in blob
        record(work/'build.json',dict(file=jar,sha=sha(artifact),inputs=fingerprints(),books=pool()))
        print(artifact,artifact.stat().st_size,sha(artifact))
def verify():
    receipt=js(work/'build.json')
    assert receipt['sha']==sha(artifact)and receipt['inputs']==fingerprints()and receipt['books']==pool()
    return receipt['sha']
if __name__=='__main__':build()
