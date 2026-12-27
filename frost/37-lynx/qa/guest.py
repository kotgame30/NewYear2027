"""Verify the guest pack against the working W11 cache and local modules.
Read only public game data. No launcher profiles, accounts, remote downloads
or installation into the user's game directory are involved.
"""
from common import *
sys.path.insert(0,str(HERE.parent))
from package_pair import sha,pairs,DELIVERY,SETUP,GUEST,NAMES,STAGE,OVERLAY
from verify import digest

def check():
    if sys.flags.optimize:raise RuntimeError('checks require Python without -O')
    pins=pairs((DELIVERY/'SHA256SUMS.txt').read_bytes())
    for name in (SETUP,OVERLAY,GUEST):assert sha(DELIVERY/name)==pins[name]
    files={}
    with zipfile.ZipFile(DELIVERY/GUEST)as pack,zipfile.ZipFile(DELIVERY/SETUP)as setup:
        listed=json.loads(pack.read('modrinth.index.json'))
        assert listed['dependencies']==dict(minecraft='1.21.1',neoforge=NF)
        assert listed['game']=='minecraft'and listed['formatVersion']==1
        locked={r['file']:r for r in json.loads(setup.read('mods.lock.json').decode('utf-8-sig'))}
        assert len(locked)==len(listed['files'])==10
        assert pack.testzip()is None
        for row in listed['files']:
            label=row['path'];name=P(label).name
            assert 'mods/'+name==label and label not in files
            assert row['env']=={'client':'required','server':'required'}
            source=BASE/label
            assert row['fileSize']==source.stat().st_size
            assert row['hashes']['sha512'].lower()==locked[name]['sha512'].lower()
            assert set(row['hashes'])=={'sha1','sha512'}
            for algo,h in row['hashes'].items():
                with source.open('rb') as f:assert hashlib.file_digest(f,algo).hexdigest()==h.lower()
            files[label]=sha(source)
        for override in pack.namelist():
            if override=='modrinth.index.json':continue
            label=override.removeprefix('overrides/')
            assert override!=label and label not in files and '..'not in P(label).parts
            h=digest(pack.read(override))
            if label.startswith('mods/'):
                name=P(label).name
                assert label=='mods/'+name and name.endswith('.jar')
                assert h==digest(setup.read(name))==sha((STAGE if name in NAMES else BASE/'mods')/name)
            elif label=='north.csv':assert h==sha(BASE/label)==digest(setup.read(label))
            else:
                assert label=='resourcepacks/BlueWatch-Pixel.zip'
                with zipfile.ZipFile(next((FW/'pairFinal').glob('*.mrpack')))as source:
                    assert digest(source.read(override))==h
            files[label]=h
        expected={str('mods/'+p.name)for p in (BASE/'mods').glob('*.jar')}
        assert len(expected)==24 and set(files)==expected|{'resourcepacks/BlueWatch-Pixel.zip','north.csv'}
        with zipfile.ZipFile(DELIVERY/OVERLAY)as z:
            hashes=pairs(z.read('SHA256SUMS.txt'))
            assert set(hashes)=={'mods/'+k for k in NAMES}
            for key,h in hashes.items():assert files[key]==h==digest(z.read(key))
    # Compare against a staged QA client when available. That instance also
    # contains the survey mod, hooks and patrols for the integrated server.
    local=(GAME/'.lys-owned').is_file()
    if local:
        assert all(sha(GAME/k)==h for k,h in files.items()),'stage an after-version demo first'
        assert (GAME/'mods/LynxSurvey.jar').is_file()
    payload=dict(sha256=pins[GUEST],version=listed['dependencies'],client_checked=local,
        mods=24,downloaded_from_w11_cache=10,embedded=14,files=files)
    (RUN/'guest.json').write_text(json.dumps(payload,indent=2,sort_keys=True)+'\n','ascii')
    print('PASS 10 dependency files from W11 cache, 14 overrides, CSV, resource pack and overlay. QA client match',local)
if __name__=='__main__':check()
