"""Assemble the local start page after explicit proof checks. No network calls."""
from common import *
import re,html.parser
from source import git,ORIGIN

TITLE='FrostWar-Lynx'
PAGE=RUN/(TITLE+'.html')
BILLS=RUN/(TITLE+'.sha256')
SOURCES=[TITLE+'-'+name for name in ('Integration.patch','Source.json','Source.zip')]
REPORTS=[TITLE+'-'+name for name in ('Loot.html','Lights.html','Saves.html')]
PROOF=RUN/'evidence'
GAMEFILES=RUN/'delivery'

def read(name):return json.loads((RUN/name).read_bytes())
def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def clock(value):
    seconds=round(value)
    return f'{seconds//60}:{seconds%60:02}'
def size(path):return f'{path.stat().st_size/1048576:.1f}'.replace('.',',')+' МиБ'
def markup(rev,brief,long,lanterns,alternate):
    fields=dict(SHORT=clock(brief),FULL=clock(long),ALT=clock(alternate),LAMPS=clock(lanterns),REV=rev[:10],BASE=ORIGIN,
                SERVER=size(GAMEFILES/(TITLE+'-W11-Server-Setup.zip')),GUEST=size(GAMEFILES/(TITLE+'-W11-Guest.mrpack')))
    source=(HERE/'start.html').read_text('utf8')
    for key,value in fields.items():
        name='@@'+key+'@@'
        assert source.count(name)==1
        source=source.replace(name,value)
    assert '@@'not in source
    return source

def bill(path):
    files={}
    for line in path.read_text('utf8').splitlines():
        h,name=line.split('  ')
        assert re.fullmatch(r'[0-9a-f]{64}',h)
        p=path.parent/name
        assert p.is_file()and not p.is_symlink()and p not in files
        assert p.resolve().is_relative_to(path.parent.resolve())
        assert sha(p)==h,name
        files[p]=h
    assert len(files)
    return files

class Check(html.parser.HTMLParser):
    def __init__(self):
        super().__init__()
        self.refs=set();self.anchors=set()
    def handle_starttag(self,tag,attrs):
        for k,v in attrs:
            if k=='id':
                assert v not in self.anchors
                self.anchors.add(v)
            if k in ('href','src'):self.refs.add(v)
def collect():
    meta=read(SOURCES[1])
    assert meta['commit']==git('rev-parse','HEAD').decode().strip()
    assert meta['base'].startswith(ORIGIN)
    assert not git('status','--porcelain','--',*meta['scope']).strip()
    short=read(TITLE+'.json');long=read(TITLE+'-Survival.json')
    lamps=read(TITLE+'-Lanterns.json')
    alternate=read(TITLE+'-Detour.json')
    assert len(alternate['chapters'])==67
    films=[('detour/walk.mp4',alternate),('FrostWar-Lynx.mp4',short),('trail/walk.mp4',long),('FrostWar-Lynx-Lanterns.mp4',lamps)]
    assert 20<=short['seconds']<150 and len(long['chapters'])==70
    guest=read('guest.json')
    assert guest['client_checked'] and guest['mods']==24
    game=bill(GAMEFILES/'SHA256SUMS.txt')
    proof=bill(PROOF/'manifest.sha256')
    modules=bill(RUN/'stage/SHA256SUMS.txt')
    assert len(modules)==4 and len(game)==3
    assert (PROOF/'proof/modules.sha256').read_bytes()==(RUN/'stage/SHA256SUMS.txt').read_bytes()
    assert (PROOF/'proof/SHA256SUMS.txt').read_bytes()==(GAMEFILES/'SHA256SUMS.txt').read_bytes()
    assert len(proof)>300
    assert proof[PROOF/'proof/guest.json']==sha(RUN/'guest.json')
    assert proof[PROOF/'proof/saves.html']==sha(RUN/(TITLE+'-Saves.html'))
    assert guest['sha256']==game[GAMEFILES/(TITLE+'-W11-Guest.mrpack')]
    for name,item in films:
        assert proof[PROOF/name]==item['sha256']
        assert item['seconds']==item['frames']/20
    for p in (PROOF/'trail/walk.json',PROOF/'proof/journey.json'):
        assert json.loads(p.read_bytes()).get('source'if p.name=='walk.json'else'sha256_log')==long['source']
    assert json.loads((PROOF/'detour/walk.json').read_bytes())['source']==alternate['source']
    for name in (SOURCES[0],SOURCES[2]):assert sha(RUN/name)==meta[name]
    extra=[RUN/name for name in SOURCES+REPORTS+[TITLE+'.json']]
    for name in ('Verify-Lynx.ps1','Compare-Lynx.ps1'):
        checker=RUN/name
        shutil.copyfile(HERE/checker.name,checker)
        extra.append(checker)
    extra.extend([GAMEFILES/'SHA256SUMS.txt',PROOF/'manifest.sha256'])
    for p in extra:assert p.is_file()and not p.is_symlink()
    all_files={**proof,**game,**{p:sha(p)for p in extra}}
    source=markup(meta['commit'],short['seconds'],long['seconds'],lamps['seconds'],alternate['seconds'])
    parser=Check();parser.feed(source)
    for link in parser.refs:
        name,_,anchor=link.partition('#')
        if not name:assert anchor in parser.anchors
        else:assert RUN/name in all_files or RUN/name==BILLS,link
    PAGE.write_bytes(source.encode())
    all_files[PAGE]=sha(PAGE)
    BILLS.write_bytes(''.join(f'{h}  {p.relative_to(RUN).as_posix()}\n'for p,h in sorted(all_files.items())).encode('utf8'))
    assert bill(BILLS)==all_files
    print('PASS',len(all_files),'local files, game build',meta['commit'],'and',len(parser.refs),'links',PAGE)
    return all_files

if __name__=='__main__':collect()
