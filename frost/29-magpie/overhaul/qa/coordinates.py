"""Two W11 integration edits made IN TEMPORARY SOURCES only. No replacement of shared source files."""
from build import *
import shutil
PATCH=[
    ('FrostTrials','35-return/src/fw/trials/Dungeon.java','fw/trials/Dungeon.class',
     '1662,68,-1593','-429,68,-3304','950ae09cf3d431a43faa6322d83a709e7a59d3c7b8923cef4bb06753970a8977'),
    ('FrostNorthernAtlas','33-last-light/src/atlas/AtlasScreen.java','northatlas/AtlasScreen.class',
     '1662,68,-1597','-429,68,-3308','d7bec683d70bab96c842f351e0dd07eaf7ac946a48091172327d77f25ed6d558')]
def integrate():
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        folder=Path(tmp)
        for jar,source,entry,old,new,expected in PATCH:
            orig=ORIG.parent/(jar+'.jar')
            if not orig.exists():shutil.copy2(RT/'mods'/orig.name,orig)
            assert sha(orig)==expected,'Wrong W11 base'
            src=BASE.parent/source
            raw=src.read_text('utf8')
            assert raw.count(old)==1
            q=folder/src.name
            q.write_text(raw.replace(old,new),'utf8')
            classes=folder/'compiled'
            compile_java([q],classes,[ORIG,orig])
            with zipfile.ZipFile(orig) as a,zipfile.ZipFile(OUT/orig.name,'w') as z:
                assert entry in a.namelist()
                for info in a.infolist():
                    z.writestr(info,(classes/entry).read_bytes() if info.filename==entry else a.read(info))
            with zipfile.ZipFile(orig) as a,zipfile.ZipFile(OUT/orig.name) as z:
                assert [n for n in a.namelist() if a.read(n)!=z.read(n)]==[entry]
            print(jar,entry,sha(OUT/orig.name))
if __name__=='__main__':integrate()
