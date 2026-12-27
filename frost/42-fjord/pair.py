"""Package only pristine campaign inputs. The former forest-only importer cannot relocate an installed theatre."""
from assemble import *
def pair(base,stage,runtime,manifest,out):
    out.mkdir(parents=True,exist_ok=False)
    m=json.loads(manifest.read_bytes())
    assert m['version']=='0.9.13'
    m.update(base='v0.9.13',version='0.9.14')
    prefix='FrostWar-0.9.14-'
    jars={p.name:p for p in stage.glob('*.jar')}
    assert len(jars)==9
    client=out/(prefix+'Guest.mrpack')
    server=out/(prefix+'Server-Setup.zip')
    with zipfile.ZipFile(next(base.glob('*.mrpack')))as z:
        meta=json.loads(z.read('modrinth.index.json'))
        meta.update(name='FROST WAR · Четыре подземелья',versionId='0.9.14',summary='Сорока, Рысь, Стекольщик и Морозная ведьма в одной кампании.')
        merge(z,client,{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode(),**{'overrides/mods/'+k:v for k,v in jars.items()}})
    with zipfile.ZipFile(next(base.glob('*Setup.zip')))as z:
        m['world']['archiveSha256']=z.read('world.sha256').decode().strip().upper()
        pins=[s.split('  ')[1]for s in z.read('SHA256SUMS.txt').decode().splitlines() if s]
        assert set(jars)<=set(pins) and len(pins)==17
        mods={p.name:p for p in (runtime/'mods').glob('*.jar')}
        assert len(mods)==27 and set(mods)==set(pins)|{p['file']for p in m['mods']}
        def artifact(p):return dict(file=p.name,bytes=p.stat().st_size,sha256=sha(p).upper())
        m['mods']=[artifact(mods[k])for k in sorted(mods)]
        changes={**jars,'SHA256SUMS.txt':''.join(sha(mods[k])+'  '+k+'\n' for k in pins).encode()}
        for k in ['server.ps1','Start-DeepWinter.ps1','Start-DeepWinter.cmd','README.md']:
            s=z.read(k).decode('utf-8-sig').replace('runtime-white-forest','runtime-fjord-four').replace('39504','39781')
            if k=='README.md':
                s=s.split('### Необязательный')[0].replace('Локальная сборка','Сборка').replace('0.9.13-whiteforest.1','0.9.14').replace('1662 | 68 | −1597','−429 | 68 | −3308').replace('Во вкладке «Достижения» семь личных отметок.', 'Во вкладке «Достижения» нажмите «Белый лес» для семи личных отметок Ведьмы или «Походы» для журнала трёх остальных данжей.')
                s+='\nНовый театр перенесён в рощу. Не переносите сохранения с прежним театром прямой заменой модов. Дождитесь сообщения SNOW THEATRE READY перед входом.\n'
            changes[k]=s.encode()
        for k in ('WhiteForestImport.java','white-forest-map.tsv'):z.filelist.remove(z.NameToInfo.pop(k))
        merge(z,server,changes)
    with zipfile.ZipFile(client)as a,zipfile.ZipFile(server)as b:
        assert not a.testzip() and not b.testzip()
        for k in pins:assert a.read('overrides/mods/'+k)==b.read(k)==mods[k].read_bytes(),k
        for v in meta['files']:assert hashlib.sha1(mods[Path(v['path']).name].read_bytes()).hexdigest()==v['hashes']['sha1']
        with b.open('Frost1211.zip')as f:assert hashlib.file_digest(f,'sha256').hexdigest().upper()==m['world']['archiveSha256']
    m['artifacts']=[artifact(p)for p in (client,server)]
    path=out/(prefix+'manifest.json')
    path.write_text(json.dumps(m,indent=2,ensure_ascii=False)+'\n','utf8',newline='\n')
    (out/'SHA256SUMS.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in [client,server,path]),'ascii',newline='\n')
    print(m['artifacts'])
if __name__=='__main__':pair(*map(Path,sys.argv[1:]))
