"""Transfer only the checked player files, approved local proofs and source archive.
Leave demo profiles, player state, build tools, caches and interim captures out.
"""
from common import *
from start import bill,BILLS,TITLE,PAGE,sha
import tempfile,re

ARCHIVE=RUN/(TITLE+'-W11.zip')
FOLDER=TITLE+'/'
def export():
    items=bill(BILLS)
    assert PAGE in items and len(items)>300
    items[BILLS]=sha(BILLS)
    for f in items:
        rel=f.relative_to(RUN)
        assert len(rel.parts)==1 or rel.parts[0]in ('evidence','delivery')
        assert f.suffix.lower() not in ('.mca','.dat','.jar','.exe','.dll','.lib','.key','.db','.tmp')
        assert f.name not in ('.lys-owned','server.properties','options.txt','eula.txt')
        assert f.is_file()and f.resolve().is_relative_to(RUN.resolve())and not f.is_symlink()
        assert not any(k.startswith('.')or ':'in k for k in rel.parts)
        assert len(rel.as_posix())<160
        if f.suffix.lower()in ('.txt','.log','.csv','.snbt','.md','.html','.json','.tsv','.patch','.ps1'):
            content=f.read_bytes().lower()
            for local in (P.home(),ROOT):
                for name in (str(local),local.as_posix(),str(local).replace('\\','\\\\')):
                    assert name.lower().encode('utf-8')not in content,f
    need=sum(p.stat().st_size for p in items)
    if shutil.disk_usage(RUN).free<need+3*1024**3:raise RuntimeError('Insufficient headroom to duplicate the delivery')
    with tempfile.TemporaryDirectory(dir=RUN) as scratch:
        temp=P(scratch)/ARCHIVE.name
        expected={}
        with zipfile.ZipFile(temp,'x',allowZip64=True)as z:
            for p in sorted(items,key=lambda f:(f!=PAGE,f.as_posix())):
                key=FOLDER+p.relative_to(RUN).as_posix()
                expected[key]=items[p]
                entry=zipfile.ZipInfo(key,(2026,12,27,0,0,0))
                entry.external_attr=0o100644<<16
                if p.suffix.lower()in ('.html','.txt','.log','.csv','.snbt','.md','.json','.tsv','.patch','.ps1'):
                    entry.compress_type=zipfile.ZIP_DEFLATED
                with p.open('rb') as src,z.open(entry,'w')as dst:
                    shutil.copyfileobj(src,dst,1024*1024)
        with zipfile.ZipFile(temp)as z:
            assert len(z.infolist())==len(expected)
            assert z.namelist()==list(expected)
            for k,h in expected.items():
                with z.open(k)as src:
                    assert hashlib.file_digest(src,'sha256').hexdigest()==h,k
        temp.replace(ARCHIVE)
    h=sha(ARCHIVE)
    ARCHIVE.with_suffix('.zip.sha256').write_bytes((h+'  '+ARCHIVE.name+'\n').encode())
    print('PASS local portable copy',ARCHIVE.name,len(items),'verified entries',ARCHIVE.stat().st_size,'bytes',h)
if __name__=='__main__':export()
