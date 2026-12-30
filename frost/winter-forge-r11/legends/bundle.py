"""Collect verified campaign tests and build an additive patch for other R13 installations."""
from legend import *
from install import check,unchanged

def report(name,digest):
    folder=work/'runs'/name
    info=js(folder/'info.json')
    assert info['live'] and info['sha']==digest
    assert info['mods']==js(work/'initial.json')[info['side']]
    trace=(folder/'console.txt').read_text('utf8','replace')
    assert 'LEGEND FAIL' not in trace and 'All dimensions are saved'in trace
    checks=[k.removeprefix('LEGEND PASS ')for k in trace.splitlines()if k.startswith('LEGEND PASS ')]
    if name=='FinalBoot':
        assert info['qa']==digest and all('W11 '+s+' round='in trace for s in ['theatre','watch','glass'])
    elif info['side']=='client':
        assert 'LEGEND DONE'in trace and 'actual atlas on client fw.aware.LabScreen'in trace
    else:
        assert 'LEGEND END '+str(len(checks)) in trace
    return dict(side=info['side'],checks=checks,count=len(checks),instrumented=info['qa']!=digest)

def distribute(group='FinalRound',reopen='FinalReturn',actors='FinalActors',boot='FinalBoot',client='FinalLynx'):
    digest=check(True)
    assert unchanged()==1027
    runs={name:report(name,digest) for name in (group,reopen,actors,boot,client)}
    assert runs[group]['count']>=67 and runs[reopen]['count']>=21 and runs[actors]['count']>=36
    results=runs[actors]['checks']
    assert all(any(line.startswith(k+' single item entity ') for line in results)for k in ('curtain','watch','glass','mistress'))
    assert len([line for line in runs[group]['checks']if line.startswith('read ->')])==5
    assert len([line for line in runs[reopen]['checks']if 'no replay'in line])==4
    catalog=pool()
    guide=out/'Книги.md'
    for k in catalog:
        assert k['book']in guide.read_text('utf8') and k['weapon']in guide.read_text('utf8')
    with zipfile.ZipFile(artifact)as z:
        assert len(z.namelist())==5 and not any('qa/'in n for n in z.namelist())
        assert z.testzip()is None
    photos=work/'runs'/client/'screenshots'
    for frame in ('spark','holding','unlocked'):
        pic=photos/(frame+'.png')
        assert pic.read_bytes()[:8]==b'\x89PNG\r\n\x1a\n'
        shutil.copyfile(pic,out/pic.name)
    record(out/'checks.json',dict(release=release,mod=jar,sha256=digest,books=catalog,runs=runs))
    dest=out/'FrostWar-R13-LegendBooks.zip'
    contents={'mods/'+jar:artifact.read_bytes(),'Книги.md':guide.read_bytes(),'SHA256.txt':(digest+'  mods/'+jar+'\n').encode()}
    package(dest,contents)
    with zipfile.ZipFile(dest)as z:
        assert z.testzip()is None and set(z.namelist())==set(contents)
        assert all(z.read(k)==v for k,v in contents.items())
        assert all(z.read('mods/'+jar)==(lab/s/'mods'/jar).read_bytes() for s in sides)
    print({k:v['count']for k,v in runs.items()})
    print(dest,dest.stat().st_size,sha(dest))
if __name__=='__main__':distribute(*sys.argv[1:])
