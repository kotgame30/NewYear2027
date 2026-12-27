"""Build the standalone read-only W11 save comparison. No external code.
'fixtures' copies just seven/eight input region files into an isolated QA folder
from the W11 reference and a stopped test-server snapshot, without player data.
"""
from common import *
from verify import digest

PAGE=RUN/'FrostWar-Lynx-Saves.html'
TRIAL=RUN/'saveTrial'
def make(dest=PAGE):
    js=(HERE/'saves.js').read_text('utf8')
    tpl=(HERE/'saves.html').read_text('utf8')
    assert '</script>'not in js.lower() and tpl.count('__LYNX_MCA__')==1
    dest.write_bytes(tpl.replace('__LYNX_MCA__',js).encode())
    print('Local viewer',len(dest.read_bytes()),digest(dest.read_bytes()))

def stage(src,case):
    assert case in ('one','second','frozen')
    target=TRIAL/case
    if not TRIAL.exists():init(TRIAL)
    assert (TRIAL/'.lys-owned').exists()
    if not target.exists():init(target)
    assert (target/'.lys-owned').exists()
    written=0
    for part in ('region','entities'):
        (target/part).mkdir(exist_ok=True)
        for x in (7,8):
            for z in (-1,0):
                name=part+'/r.'+str(x)+'.'+str(z)+'.mca'
                f=src/name
                if not f.exists():
                    assert name=='entities/r.8.0.mca'
                    continue
                q=target/name
                if not q.exists():shutil.copyfile(f,q)
                assert digest(f.read_bytes())==digest(q.read_bytes())
                written+=1
    assert len(list(target.rglob('*.mca')))==written
    print(case,written)

def prepare(label):
    stage(BASE/'Frost1211','one')
    if label=='same':stage(BASE/'Frost1211','second')
    else:
        assert label=='fixtures'
        name='guardCopy'
        # This specific probe has finished saving the unchanged starting
        # inventory. Never collect a world underneath an active test process.
        from telemetry import source
        log=source(name)
        assert 'All dimensions are saved'in log and 'BLUE TRACE E2 ready'in log and 'Distant Light installed 3122 additive blocks'in log
        assert (RUN/(name+'.sha256')).read_bytes().splitlines()==(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
        assert (SERVER/'.lys-owned').is_file()
        with socket.socket()as sock:
            assert sock.connect_ex(('127.0.0.1',59311))!=0
        stage(SERVER/'Frost1211','frozen')
if __name__=='__main__':
    make()
    if len(sys.argv)>1:prepare(sys.argv[1])
