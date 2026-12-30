"""Compile just the Atlas screens against the verified stage-8 R13 distribution."""
from build import *
import art

aw=stage/'Atlas9'
original=aw/'backup'/eye
artifact=aw/eye
def build_atlas():
    assert release=='13'
    assert sha(original)=='ae8f97de23c386f4c8bfc93cd5d13f511f6c6d51882998d5b0a0efadfb25c8e3'
    source=[src/'season/fw/aware'/(k+'.java') for k in ('AtlasShelf','AtlasCatalog','ChapterPage','SkillBook')]
    with tempfile.TemporaryDirectory(dir=aw) as d:
        add=compile_java(source,Path(d)/'compiled',[original,*[p for p in classpath(lab/'client/mods') if p.name!=eye]])
    assert {k.split('$')[0].removesuffix('.class') for k in add}=={'fw/aware/'+f.stem for f in source}
    add.update(art.assets(original))
    package(artifact,add,original)
    with zipfile.ZipFile(original) as a,zipfile.ZipFile(artifact) as b:
        assert b.testzip() is None
        assert set(b.namelist())==set(a.namelist())|set(add)
        assert all('AtlasCheck' not in k for k in b.namelist())
        assert all(b.read(k)==buf for k,buf in add.items())
        assert all(a.read(k)==b.read(k) for k in a.namelist() if k not in add)
    info={'sha256':sha(artifact),'parent':sha(original),'entries':sorted(add),
          'sources':{str(k.relative_to(src)):sha(k) for k in source+[Path(__file__),Path(art.__file__)]}}
    record(aw/'build.json',info)
    print(len(add),'entries',info['sha256'])
if __name__=='__main__':build_atlas()
