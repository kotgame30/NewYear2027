from pathlib import Path as P
import hashlib,sys,json,zipfile
root=P(__file__).resolve().parent
src,out=map(lambda x:P(x).resolve(),sys.argv[1:3])
dest=out/'dist'
dest.mkdir(exist_ok=True,parents=True)
def digest(b):return hashlib.sha256(b).hexdigest().upper()
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest().upper()
jars={k+'.jar':(out/'mods'/(k+'.jar')).read_bytes() for k in ['BlueTrace','FrostLynx','FrostNorth','FrostLynxLab','FrostNorthernAtlas']}
data={x.name:x.read_bytes() for x in (root/'data').glob('*.csv')}
move='''
            $sites=@(Get-Content Frost1211/frost-outer-lucky.tsv)
            foreach($row in Get-Content "$root/lucky-moved.tsv"){
                $v=$row.Split([char]9)
                $old=$v[0..3] -join [char]9
                $index=[array]::IndexOf($sites,$old)
                if($v.Count -ne 7 -or $index -lt 0 -or $index -ne [array]::LastIndexOf($sites,$old) -or
                   ([int]$v[1] -shr 4) -ne ([int]$v[4] -shr 4) -or ([int]$v[3] -shr 4) -ne ([int]$v[6] -shr 4)){throw 'Invalid Fjord site'}
                $sites[$index]=$v[0,4,5,6] -join [char]9
            }
            Set-Content Frost1211/frost-outer-lucky.tsv -Value $sites -Encoding ASCII
            Set-Content Frost1211/fjord.campaign -Value 'fjord-v1' -Encoding ASCII
'''
def script(b):
    s=b.decode('utf-8-sig').replace('runtime-theatre','runtime-fjord').replace("if($Party -and $Magpie)","if(!$Magpie){throw 'Use -Magpie for the joint Fjord campaign'}\nif($Party -and $Magpie)")
    s=s.replace("'FrostTheatre.jar'","'FrostTheatre.jar','BlueTrace.jar','FrostNorth.jar','FrostLynxLab.jar'")
    s=s.replace(' -DestinationPath $runtime\n',' -DestinationPath $runtime\n'+move) if '\r' not in s else s.replace(' -DestinationPath $runtime\r\n',' -DestinationPath $runtime\r\n'+move)
    s=s.replace('    if(!$PrepareOnly){','''    if(!(Test-Path Frost1211/fjord.campaign) -or (Get-Content Frost1211/fjord.campaign -Raw).Trim() -cne 'fjord-v1'){throw 'Expected isolated Fjord campaign'}
    foreach($csv in 'hooks.csv','north.csv','mobspots.csv'){Copy-Item -LiteralPath "$root/$csv" -Destination $runtime -Force}
    if(!$PrepareOnly){''')
    return s.replace('$snowArg -Xms512m -Xmx4g',"$snowArg '-Dfrost.fjord=true' -Xms512m -Xmx6g").replace('simulation-distance=5','simulation-distance=5\nmax-tick-time=300000').encode('utf-8-sig')
manifest={}
for kind,pin in [('Guest.mrpack','507683A900075ABEFF50D180F04F2A6A3BBB09E3FE0EDB813BB398FD172E43AB'),('Server-Setup.zip','8687C7C5014E940CF980EDF075123054867E4B763C00065093077AFC91E86B80')]:
    source=src/('FrostWar-0.9.10-Magpie-'+kind)
    assert sha(source)==pin
    target=dest/('FrostWar-0.9.11-Fjord-'+kind)
    with zipfile.ZipFile(source) as a,zipfile.ZipFile(target,'w',8) as b:
        if kind.startswith('Guest'):
            idx=json.loads(a.read('modrinth.index.json'))
            idx.update(versionId='0.9.11',name='FROST WAR - Fjord + Theatre')
            edits={'modrinth.index.json':json.dumps(idx,indent=2).encode(),'overrides/north.csv':data['north.csv']}
            edits.update({'overrides/mods/'+k:v for k,v in jars.items()})
        else:
            edits={**jars,**data,'lucky-moved.tsv':(root/'data/lucky-moved.tsv').read_bytes()}
            for k in ['server.ps1','Start-DeepWinter.ps1']:edits[k]=script(a.read(k))
            assert b'$sites=@' in edits['server.ps1']
            edits['Start-DeepWinter.cmd']=a.read('Start-DeepWinter.cmd').replace(b'ps1" %*',b'ps1" -Magpie %*')
            keys=[line.split()[1] for line in a.read('SHA256SUMS.txt').decode().splitlines()]
            edits['SHA256SUMS.txt']=''.join(digest(jars[k] if k in jars else a.read(k))+'  '+k+'\n' for k in dict.fromkeys(keys+list(jars))).encode()
            edits['README.md']=b'Frost War 0.9.11 - Fjord + Snow Theatre. New folder only. Java 21. Start-DeepWinter.cmd -Port 59330. Use matching Guest. Wait for BLUE TRACE route ready.\n'
        for k in a.namelist():
            if k not in edits:b.writestr(k,a.read(k),compress_type=0 if k.endswith('.zip') else 8)
        for k,v in edits.items():b.writestr(k,v)
    with zipfile.ZipFile(target) as check:assert not check.testzip()
    manifest[target.name]=sha(target)
base=src/'FrostWar-0.9.10-manifest.json'
if sha(base)!='460CD20E4948050CB402BD2A953952ED57DA5A665580DBDD3B83653B179ABBBF':
    raise ValueError('Unexpected base manifest')
release=json.loads(base.read_bytes())
release.update(version='0.9.11',base='v0.9.10',artifacts=[
    dict(file=k,bytes=(dest/k).stat().st_size,sha256=v) for k,v in manifest.items()])
guest,server=manifest
with zipfile.ZipFile(dest/guest) as g,zipfile.ZipFile(dest/server) as s:
    if digest(s.read('Frost1211.zip'))!=release['world']['archiveSha256']:
        raise ValueError('Original world has changed')
    if g.read('overrides/north.csv')!=s.read('north.csv'):
        raise ValueError('Decor placement mismatch')
    release['firstPartyMods']=[]
    for line in s.read('SHA256SUMS.txt').decode().splitlines():
        expected,name=line.split()
        if digest(g.read('overrides/mods/'+name))!=expected or digest(s.read(name))!=expected:
            raise ValueError('Mod mismatch: '+name)
        release['firstPartyMods'].append(dict(file=name,sha256=expected))
path=dest/'FrostWar-0.9.11-manifest.json'
path.write_text(json.dumps(release,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
manifest[path.name]=sha(path)
(dest/'SHA256SUMS.txt').write_text(''.join(f'{v}  {k}\n' for k,v in manifest.items()),encoding='ascii',newline='\n')
