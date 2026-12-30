"""Build and validate the private, side-separated TracksLab winter profile."""
from pathlib import Path
import hashlib,json,zipfile,sys,shutil,re
from lab import base, game, records,compile_jar
dist=base/'dist'
pack=dist/'FrostWar-TracksLab-Winter.mrpack'
server=game.parent/'server'
upstream=game.parent/'Inventory/dist/FrostWar-TracksLab-Inventory.mrpack'
winter='FrostWinter-1.0.0.jar'

def digest(p,kind='sha256'):
    with Path(p).open('rb') as f: return hashlib.file_digest(f,kind).hexdigest()

def changes(run,side):
    assert re.fullmatch('[a-z0-9-]+',run) and side in ('client','server')
    result={'mods/'+m['file']:base/'cache'/m['file'] for m in records}
    for m in records:
        f=base/'cache'/m['file']
        assert m['url'].startswith('https://cdn.modrinth.com/data/'+m['project']+'/versions/'+m['version']+'/')
        assert f.stat().st_size==m['size'] and all(digest(f,k)==v for k,v in m['hashes'].items())
    result['mods/'+winter]=base/'tests'/run/winter
    for folder in (['overlay','client'] if side=='client' else ['overlay']):
        path=base/folder
        for p in path.rglob('*'):
            if p.is_file():
                dest=p.relative_to(path).as_posix()
                assert dest.startswith('config/') and p.suffix=='.toml'
                result[dest]=p
    return result

def materialize(work,side):
    assert side in ('client','server') and work.resolve().is_relative_to((base/'tests').resolve())
    with zipfile.ZipFile(pack) as z:
        doc=json.loads(z.read('modrinth.index.json'))
        for prefix in ['overrides/',side+'-overrides/']:
            for n in z.namelist():
                if not n.startswith(prefix):continue
                dest=work/n.removeprefix(prefix)
                assert dest.resolve().is_relative_to(work.resolve()) and not dest.exists()
                dest.parent.mkdir(parents=True,exist_ok=True)
                dest.write_bytes(z.read(n))
        for r in doc['files']:
            if r['env'][side]=='unsupported':continue
            dest=work/r['path']
            assert dest.resolve().is_relative_to(work.resolve()) and not dest.exists()
            orig=next(p for p in [base/'cache'/dest.name,game.parent/'Inventory/cache'/dest.name,base.parents[1]/'CombatLab/rebuild-mods'/dest.name,game/'mods'/dest.name] if p.is_file())
            assert orig.stat().st_size==r['fileSize'] and all(digest(orig,k)==v for k,v in r['hashes'].items()),orig
            dest.parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(orig,dest)
        assert len(list((work/'mods').glob('*.jar')))==(56 if side=='client' else 39)
        assert (work/'options.txt').exists()==(side=='client')
        assert (work/'mods/FrostInventory-1.0.0.jar').exists()==(side=='client')

def validate(archive):
    with zipfile.ZipFile(archive) as z:
        assert not z.testzip() and len(set(z.namelist()))==len(z.namelist())
        doc=json.loads(z.read('modrinth.index.json'))
        assert doc['dependencies']=={'minecraft':'1.21.1','neoforge':'21.1.268'}
        assert not any(w in s.lower() for s in z.namelist() for w in ('saves/','usercache','server.properties','probe.jar','.log','.csv.bak','.args','eula','/libraries/','account','token'))
        assert len(doc['files'])==34
        for side in ['client','server']:
            download={r['path'] for r in doc['files'] if r['env'][side]=='required'}
            own={p.split('/',1)[1] for p in z.namelist() if p.startswith(('overrides/',side+'-overrides/')) and p.endswith('.jar')}
            assert not download & own and len(download|own)==(56 if side=='client' else 39)
            assert 'mods/'+winter in own and ('mods/FrostInventory-1.0.0.jar' in own)==(side=='client')
        for r in doc['files']:
            assert r['path'].startswith('mods/') and r['downloads'][0].startswith(('https://cdn.modrinth.com/','https://edge.forgecdn.net/'))
        opts=z.read('client-overrides/options.txt').decode('utf8')
        assert opts.count('key_key.parcool.')==10 and 'key_key.parcool.crawl:key.keyboard.grave.accent' in opts
        assert 'soundCategory_master:' not in opts
        for r in records:
            assert any(f['hashes']==r['hashes'] and f['downloads']==[r['url']] for f in doc['files'])

def build(run):
    assert digest(upstream)=='c2a224b9c71487364051d1760cce16c434f5ffbbf9d627954f8371b262cc98fd'
    assert not pack.exists()
    dist.mkdir(exist_ok=True)
    allfiles=changes(run,'client')
    both=changes(run,'server')
    payload={}
    with zipfile.ZipFile(upstream) as z:
        doc=json.loads(z.read('modrinth.index.json'))
        for r in doc['files']:
            assert digest(game/r['path'],'sha512')==r['hashes']['sha512']
            if r['env']['server']=='required':
                assert digest(server/r['path'],'sha512')==r['hashes']['sha512']
        for name in z.namelist():
            if name=='modrinth.index.json':continue
            assert name.startswith('overrides/')
            rel=name.removeprefix('overrides/')
            prefix='overrides/' if (server/rel).is_file() else 'client-overrides/'
            data=z.read(name)
            if rel=='options.txt':
                data=data.rstrip()+b'\n'+(base/'bindings.txt').read_bytes()
            else:
                # The active campaign has moved on since the Inventory snapshot.
                # Export only its current, identically tested client/server pair.
                if rel in ('mods/FrostEye-1.0.0.jar','mods/FrostNorthernAtlas.jar'):
                    data=(game/rel).read_bytes()
                    assert data==(base/'tests'/run/'client'/rel).read_bytes()
                assert data==(game/rel).read_bytes(),rel
                if prefix=='overrides/':assert data==(server/rel).read_bytes(),rel
            payload[prefix+rel]=data
    for r in records:
        doc['files'].append(dict(path='mods/'+r['file'],hashes=r['hashes'],env=dict(client='required',server='required'),downloads=[r['url']],fileSize=r['size']))
    doc.update(name='FROST WAR · Зима',versionId='0.9.16-tracks-winter.1',summary='Метель Weather2, тёплая одежда, паркур с Better Combat, мебель, кухня и инвентарь.')
    for rel,source in allfiles.items():
        if rel.endswith('.jar') and rel!='mods/'+winter:continue
        payload[('overrides/' if rel in both else 'client-overrides/')+rel]=source.read_bytes()
    # Keep the campaign's snow settings on the dedicated server. No world,
    # account, EULA, network or graphics settings are exported.
    for name in ['Misc','Sand','Snow','Storm','Tornado']:
        rel='config/Weather2/'+name+'.toml'
        payload['server-overrides/'+rel]=(server/rel).read_bytes()
    payload['modrinth.index.json']=json.dumps(doc,ensure_ascii=False,indent=2).encode()
    staging=dist/('build-'+run+'.partial')
    with zipfile.ZipFile(staging,'x') as out:
        for name,data in sorted(payload.items()):
            info=zipfile.ZipInfo(name,(2026,12,30,0,0,0))
            out.writestr(info,data,compress_type=zipfile.ZIP_STORED if name.endswith('.jar') else zipfile.ZIP_DEFLATED)
    validate(staging)
    staging.rename(pack)
    (dist/'SHA256SUMS.txt').write_text(digest(pack)+'  '+pack.name+'\n','utf8')
    print(pack,pack.stat().st_size,digest(pack))
if __name__=='__main__':build(sys.argv[1])
