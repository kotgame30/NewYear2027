"""Build the paired FROST WAR 0.9.12 Atlas candidate from the verified 0.9.11 campaign."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import zipfile


BASE = '0.9.11'
VERSION = '0.9.12'
ATLAS = 'Frost-Private-Antique-Atlas-0.8.0.jar'
ATLAS_SHA = '4403BD65F3E2283713E749EBE7AED6E8ACF81654A69B8EADDE76FEE129EB86A4'
ANTIQUE_URL = 'https://mediafilez.forgecdn.net/files/6849/155/Antique%20Atlas-1.21.1-8.0.1-NeoForge.jar'
DEPENDENCIES = [
    dict(slug='antique-atlas', version='8.0.1', file='AntiqueAtlas-1.21.1-8.0.1-NeoForge.jar',
         sha1='61fdc2384975445faacc548076f597e40315b773',
         sha512='9a050899cace18f0a907c5e460feddcc9b17ddcf6c5a3113921ead70c275f0e16cb23a374a7c537b30632be690a85149f0f1d536052baeca770970bae1284573',
         size=1477919, url=ANTIQUE_URL),
    dict(slug='unionlib', version='1.21.1-12.0.18-NeoForge', file='UnionLib-1.21.1-12.0.18-NeoForge-all.jar',
         sha1='12e93a3df3383a67a4df7101beb4cc70ff287960',
         sha512='9f4c0d74c68431be4c7629f32e54d03470ba0acce717b79caf0a1055726b7f95360850b8d35efe9a499f247e19522b50f61fb84d82c503f64a4f46c1cd35eacc',
         size=732829,
         url='https://cdn.modrinth.com/data/EkkPwdCY/versions/apj1lnco/UnionLib-1.21.1-12.0.18-NeoForge-all.jar'),
]
BASE_ASSETS = {
    'FrostWar-0.9.11-Fjord-Guest.mrpack': 'E91F7EA8F47FD3EC652080D55E9CFEB57B98DF3CE843D6376E3E12D67CD521AB',
    'FrostWar-0.9.11-Fjord-Server-Setup.zip': '31B67D6E24334DE6FFFA9031B4E85F3B49E61A7447F41EB7DB4E32887A127194',
    'FrostWar-0.9.11-manifest.json': '986E5538313A5BC6FD769301F5AB32E078F6A84B7A8B8837F640F66A2A2DB174',
}


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest().upper()


def check(value, message):
    if not value:
        raise ValueError(message)


def encode(value):
    return (json.dumps(value, ensure_ascii=False, indent=2) + '\n').encode()


def copy_zip(source, target, changes):
    with zipfile.ZipFile(source) as old, zipfile.ZipFile(target, 'x', zipfile.ZIP_DEFLATED) as new:
        for entry in old.infolist():
            if entry.filename in changes:
                continue
            with old.open(entry) as before, new.open(entry, 'w') as after:
                shutil.copyfileobj(before, after, 1024 * 1024)
        for name, data in changes.items():
            new.writestr(name, data)


def edit_server_script(data, setup):
    script = data.decode('utf-8-sig')
    old = "'FrostLynxLab.jar'"
    check(script.count(old)==1, 'Expected one server first-party list')
    script = script.replace(old, old + ",'" + ATLAS + "'")
    if setup:
        old = "([Uri]$mod.url).Host -ne 'cdn.modrinth.com'"
        check(script.count(old)==1, 'Expected pinned mod origin check')
        script = script.replace(old, f"(({old}) -and $mod.url -cne '{ANTIQUE_URL}')")
    return script.encode('utf-8-sig')


def make(base_dir, atlas, out):
    guest, server, manifest = (base_dir / name for name in BASE_ASSETS)
    for path in (guest, server, manifest):
        check(digest(path)==BASE_ASSETS[path.name], 'Unexpected base asset: '+path.name)
    check(digest(atlas)==ATLAS_SHA, 'Use the tested Atlas 0.8.0 JAR')
    original = json.loads(manifest.read_bytes())
    original_lock = original['serverModLock']
    check(all(d['file'] not in {m['file'] for m in original_lock} for d in DEPENDENCIES),
          'Dependency collision')
    out.mkdir(parents=True)
    atlas_data = atlas.read_bytes()
    target_guest = out/f'FrostWar-{VERSION}-Atlas-Guest.mrpack'
    target_server = out/f'FrostWar-{VERSION}-Atlas-Server-Setup.zip'

    with zipfile.ZipFile(guest) as stock:
        index = json.loads(stock.read('modrinth.index.json'))
        check(index['versionId']==BASE, 'Unexpected Guest version')
        index.update(versionId=VERSION, name='FROST WAR — Фьорд, Театр и Полевой атлас')
        for dep in DEPENDENCIES:
            index['files'].append(dict(path='mods/'+dep['file'],
                                       hashes={name:dep[name] for name in ('sha1','sha512')},
                                       downloads=[dep['url']], fileSize=dep['size'],
                                       env=dict(client='required',server='required')))
    copy_zip(guest,target_guest,{'modrinth.index.json':encode(index),'overrides/mods/'+ATLAS:atlas_data})

    with zipfile.ZipFile(server) as stock:
        check(json.loads(stock.read('mods.lock.json'))==original_lock, 'Server and Guest dependency locks differ')
        changes = {name:edit_server_script(stock.read(name),name.startswith('Start-'))
                   for name in ('Start-DeepWinter.ps1','server.ps1')}
        changes.update({'mods.lock.json':encode(original_lock+DEPENDENCIES),
                        'SHA256SUMS.txt':stock.read('SHA256SUMS.txt').rstrip()+f'\n{ATLAS_SHA}  {ATLAS}\n'.encode(),
                        ATLAS:atlas_data})
    copy_zip(server,target_server,changes)

    with zipfile.ZipFile(target_guest) as g, zipfile.ZipFile(target_server) as s:
        for entry in original['firstPartyMods']+[dict(file=ATLAS,sha256=ATLAS_SHA)]:
            k=entry['file']
            sha=hashlib.sha256(g.read('overrides/mods/'+k)).hexdigest().upper()
            check(sha==entry['sha256'] and g.read('overrides/mods/'+k)==s.read(k),'Mod pair mismatch: '+k)
        check(g.read('overrides/north.csv')==s.read('north.csv'),'North data differs')
        with s.open('Frost1211.zip') as world:
            check(hashlib.file_digest(world,'sha256').hexdigest().upper()==original['world']['archiveSha256'],
                  'World archive differs')

    original.update(version=VERSION, base='v'+BASE, serverModLock=original_lock+DEPENDENCIES,
                    firstPartyMods=original['firstPartyMods']+[dict(file=ATLAS,sha256=ATLAS_SHA)],
                    artifacts=[dict(file=p.name,bytes=p.stat().st_size,sha256=digest(p))
                               for p in (target_guest,target_server)])
    target_manifest=out/f'FrostWar-{VERSION}-manifest.json'
    target_manifest.write_bytes(encode(original))
    (out/'SHA256SUMS.txt').write_text(''.join(f'{digest(p)}  {p.name}\n' for p in
                                             (target_guest,target_server,target_manifest)),
                                      encoding='ascii',newline='\n')


if __name__ == '__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('base',type=Path)
    cli.add_argument('atlas_jar',type=Path)
    cli.add_argument('out',type=Path)
    options=cli.parse_args()
    make(options.base,options.atlas_jar,options.out)
