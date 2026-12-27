"""Build the campaign pair. Never package a runtime, player files, local config or logs."""
from pathlib import Path
from migration import make_index
import tempfile,hashlib,zipfile,shutil,json,sys
D=Path(__file__).resolve().parents[1]
UPSTREAM='FrostWar-0.9.13-'
VERSION='0.9.13-whiteforest.1'
NAME='FrostWar-'+VERSION+'-'
PORT=39504
GUEST,SERVER='Guest.mrpack','Server-Setup.zip'
DIGEST={GUEST:'ceb922cdc38e528f19e9de7f4c35a9605ecd30e07f32fac45403ed0d2c1e1651',
        SERVER:'43c57574af3c76c518c2da1a86a26bd4a54c042810263156041cdc1498c4bc37'}
ADD=['Snowroot.jar','Rimewild.jar','FrostWitch.jar']
JARS=['FrostNorthernAtlas.jar',*ADD]
WORLD='Frost1211.zip'
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def digest(s):
    return hashlib.sha256(s).hexdigest()
def merge(z,out,changes):
    with zipfile.ZipFile(out,'w')as dest:
        for k in sorted(set(z.namelist())|set(changes)):
            if k.endswith('/'):continue
            i=zipfile.ZipInfo(k,(2026,12,26,0,0,0))
            i.compress_type=0 if k.endswith(('.jar','.zip','.mca','.png'))else 8
            if k in changes:
                v=changes[k]
                if isinstance(v,Path):
                    with v.open('rb')as a,dest.open(i,'w')as b:shutil.copyfileobj(a,b,1048576)
                else:dest.writestr(i,v)
            else:
                i.compress_type=z.getinfo(k).compress_type
                with z.open(k)as a,dest.open(i,'w')as b:shutil.copyfileobj(a,b,1048576)
def script(name,v):
    body=v.decode('utf-8-sig').replace('runtime-three-trials','runtime-white-forest').replace('39485',str(PORT))
    anchor="'FrostTrials.jar'"
    assert body.count(anchor)==1
    body=body.replace(anchor,anchor+''.join(",'"+j+"'"for j in ADD))
    if name=='server.ps1':
        old='    if(!(Test-Path Frost1211/level.dat)'
        assert body.count(old)==1
        body=body.replace(old,'''    if(!(Test-Path Frost1211/white-forest.campaign) -or
       (Get-Content Frost1211/white-forest.campaign -Raw).Trim() -cne 'white-forest-v1'){
        throw 'Missing White Forest. Use the paired clean campaign setup, keep existing worlds separate.'
    }
'''+old)
    return body.encode('utf8')
def build(base,stage,overlay,cache,out):
    base,stage,overlay,cache,out=map(Path,(base,stage,overlay,cache,out))
    assert base.resolve()!=out.resolve()
    out.mkdir(exist_ok=False,parents=True)
    for k in (GUEST,SERVER):
        if sha(base/(UPSTREAM+k))!=DIGEST[k]:raise RuntimeError('Unexpected baseline '+k)
    assert (overlay/'white-forest.campaign').read_text().strip()=='white-forest-v1'
    files={k:stage/k for k in JARS}
    with zipfile.ZipFile(base/(UPSTREAM+GUEST))as z:
        meta=json.loads(z.read('modrinth.index.json'))
        meta.update(name='FROST WAR · Белый лес',versionId=VERSION,
                    summary='Четыре подземелья Северных земель. Морозная ведьма и Северный атлас.')
        merge(z,out/(NAME+GUEST),{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode('utf8'),
            **{'overrides/mods/'+k:v for k,v in files.items()}})
    with tempfile.TemporaryDirectory(dir=out)as tmp, zipfile.ZipFile(base/(UPSTREAM+SERVER))as z:
        shifts=z.read('lucky-moved.tsv').decode('ascii').rstrip()+'\n'+(cache/'luck.tsv').read_text('ascii')
        updates={'Frost1211/'+p.relative_to(overlay).as_posix():p for p in overlay.rglob('*')if p.is_file()}
        assert len(updates)>4
        for key in updates:
            assert key=='Frost1211/white-forest.campaign' or (key.startswith(('Frost1211/entities/r.','Frost1211/region/r.'))and key.endswith('.mca'))
        folder=Path(tmp)
        z.extract(WORLD,folder)
        w=folder/'map.zip'
        with zipfile.ZipFile(folder/WORLD)as old:
            importer=make_index(old,updates,z.read('lucky-moved.tsv').decode('ascii'),(cache/'luck.tsv').read_text('ascii'))
            merge(old,w,updates)
        pins=[s.split('  ')[1] for s in z.read('SHA256SUMS.txt').decode().splitlines() if s]
        assert pins[0]=='LuckyGroundwork.jar' and sorted(pins)==sorted(k for k in z.namelist() if k.endswith('.jar'))
        pinlist=''.join((sha(files[k]) if k in files else digest(z.read(k)))+'  '+k+'\n' for k in [*pins,*ADD])
        changes={**files,**importer,WORLD:w,'world.sha256':(sha(w)+'\n').encode('ascii'),
            'SHA256SUMS.txt':pinlist.encode('ascii'),'lucky-moved.tsv':shifts.encode('ascii')}
        for k in ['server.ps1','Start-DeepWinter.ps1']:changes[k]=script(k,z.read(k))
        cmd=z.read('Start-DeepWinter.cmd').decode('ascii').splitlines()
        # Prefer PowerShell 7 from a regular installation or the user's PATH.
        # The normal Windows script policy remains in effect.
        line=next(i for i,s in enumerate(cmd) if s.startswith('if exist "%ProgramFiles%'))
        cmd.insert(line,'for %%P in (pwsh.exe) do if not "%%~$PATH:P"=="" set "PS=%%~$PATH:P"')
        changes['Start-DeepWinter.cmd']=('\r\n'.join(cmd)+'\r\n').encode('ascii')
        changes['README.md']=(D/'INSTALL.md').read_text('utf8').encode('utf8')
        merge(z,out/(NAME+SERVER),changes)
    sums=''.join(sha(out/(NAME+k))+'  '+NAME+k+'\n'for k in (GUEST,SERVER))
    (out/'SHA256SUMS.txt').write_text(sums,'ascii')
    (out/'README.md').write_bytes(changes['README.md'])
    print(sums)
if __name__=='__main__':build(*sys.argv[1:])
