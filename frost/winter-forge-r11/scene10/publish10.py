"""Make a shareable R13 patch and keep the smoke test evidence beside it."""
import os
import shutil
import sys
import zipfile
import re
from build import src,eye,record,js,sha
from rollout import build_hash,verify_live,work,candidate

def publish(film,library,boot):
    digest=build_hash()
    verify_live(digest)
    receipt=js(work/'build.json')
    for key,value in receipt['sources'].items():
        assert sha(src/key)==value, key
    jobs={}
    for job in [film,library,boot]:
        assert re.fullmatch('[a-zA-Z0-9_]+',job)
        folder=work/'runs'/job
        data=js(folder/'info.json')
        assert data['candidate']==digest
        text=(folder/'console.txt').read_text('utf8','replace')
        assert 'SCENE10 FAIL' not in text and 'FILM10 FAIL' not in text and '/FATAL]' not in text
        if job==boot:
            assert data['tested']==digest and 'W11 glass round=' in text and 'All dimensions are saved' in text
        else:
            assert 'SCENE10 DONE' in text
            if job==film:
                assert 'FILM10 DONE' in text and 'no duplicate pickup or read effects' in text
                assert 'Escape completed early 143' in text and 'all eight cues verified' in text
            else:
                assert 'all 21 chapters and 42 cues' in text
                assert text.count('SCENE10 SOUND ')==42
                assert text.count('SCENE10 PASS real useItem consumed ')==21
        jobs[job]={'side':data['side'],'probe':data['probe'],'checks':[s for s in text.splitlines()
            if s.startswith(('SCENE10 PASS ','SCENE10 SOUND ','FILM10 DONE','SCENE10 DONE'))]}
    release=src/'release/Scene10'
    release.mkdir(exist_ok=True)
    assert release.resolve()==release
    def copy(old,name):
        dest=release/name
        assert dest.resolve()==dest and not dest.exists()
        shutil.copyfile(old,dest)
        assert sha(old)==sha(dest)
    movie=work/'runs'/film
    copy(movie/'Scene10.mp4','R13-Books.mp4')
    copy(src/'scene10/Книги.md','Книги.md')
    for kind in ('uncommon','rare','epic','legendary'):
        for phase in ('pickup','read'):
            name=f'{kind}-{phase}.png'
            copy(movie/'screenshots'/name,name)
    copy(movie/'screenshots/rare-start.png','fragments.png')
    album=release/'pages'
    album.mkdir()
    with zipfile.ZipFile(candidate) as z:
        import json
        books=json.loads(z.read('assets/frosteye/chapters.json'))
    assert len(books)==21
    for b in books:
        name=f"{b['number']:02} {b['name']}.png"
        assert len(name)<75 and not re.search(r'[\\/:*?"<>|]',name)
        copy(work/'runs'/library/'screenshots'/f"{b['id']}-read.png",'pages/'+name)
    record(release/'checks.json',{'release':'R13','stage':10,'jar':digest,'base':receipt['parent'],
        'jobs':jobs,'changes':receipt['entries'],'book_count':len(books),
        'world_files_checked':len(js(work/'worlds.json'))})
    path=release/'FrostWar-R13-Books.zip'
    with zipfile.ZipFile(path,'x',zipfile.ZIP_STORED) as z:
        z.write(candidate,'mods/'+eye)
        z.write(release/'Книги.md','Книги.md')
        z.writestr('SHA256SUMS.txt',digest+'  mods/'+eye+'\n')
    with zipfile.ZipFile(path) as z:
        assert not z.testzip()
        import hashlib
        with z.open('mods/'+eye) as stream:
            assert hashlib.file_digest(stream,'sha256').hexdigest()==digest
    files=[f for f in sorted(release.rglob('*')) if f.is_file() and f.name!='SHA256SUMS.txt']
    (release/'SHA256SUMS.txt').write_text(''.join(f'{sha(f)}  {f.relative_to(release).as_posix()}\n' for f in files),'utf8')
    print(release, len(files),'verified files, patch',sha(path))

if __name__=='__main__':publish(*sys.argv[1:])
