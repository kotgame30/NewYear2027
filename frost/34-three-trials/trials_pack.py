"""Produce an isolated local test pair from the two pinned 0.9.12 archives."""
from pathlib import Path
import argparse
import hashlib
import json
import shutil
import zipfile

HERE = Path(__file__).resolve().parent
VERSION = '0.9.13'
BASE = 'FrostWar-0.9.12-'
NAME = f'FrostWar-{VERSION}-'
GUEST, SERVER = 'Guest.mrpack', 'Server-Setup.zip'
PINS = {
    GUEST: '59afab610a442ee5dc22b1feb0e9413433ad76570e9f3a36d78a876794e5ffdd',
    SERVER: 'f8acefee78a7c5557b874d95b0e3c4200d35aa8d0ae29b90a1837bb3dc786ce3'
}
CREATE = {
    'slug': 'create', 'version': '6.0.10+mc1.21.1', 'file': 'create-1.21.1-6.0.10.jar',
    'sha512': '11cc8fc049d2f67f6548c7abfada6b82a3adb5c7ca410a742de04bbca76e03862c518721b88d806f6e6d768a4d68531fdb903a85859b25d1484d550cc7bafd4b',
    'sha1': '0e97e49837bed766e6f28a4c95b04885d6acc353', 'size': 19123767,
    'url': 'https://cdn.modrinth.com/data/LNytGWDc/versions/UjX6dr61/create-1.21.1-6.0.10.jar'
}
JARS = ['BlueTrace.jar', 'FrostLynx.jar', 'FrostLynxLab.jar', 'FrostNorth.jar',
        'FrostTheatre.jar', 'FrostLastLightDecor.jar', 'Nocturne.jar', 'FrostTrials.jar']
RUNTIME = 'runtime-three-trials'
PORT = '39485'


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def encode(obj):
    return (json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode()


def overlay(source, dest, files):
    """Stream the original 445 MiB world. Nothing from a running save is included."""
    with zipfile.ZipFile(dest, 'w') as archive:
        for key in sorted(set(source.namelist()) | set(files)):
            if key.endswith('/'):
                continue
            info = zipfile.ZipInfo(key, (2026, 12, 24, 0, 0, 0))
            if key in files:
                archive.writestr(info, files[key], compress_type=0 if key.endswith('.jar') else 8)
            else:
                info.compress_type = source.getinfo(key).compress_type
                with source.open(key) as src, archive.open(info, 'w') as out:
                    shutil.copyfileobj(src, out, length=1024 * 1024)


def staged_modules(stage):
    # Old W16 stages contain eight overlays. W11 also needs the Atlas bridge.
    # Refuse a half-update instead of silently publishing a broken classpath.
    with zipfile.ZipFile(stage / 'FrostTrials.jar') as jar:
        if 'fw/trials/Returns.class' in jar.namelist():
            return set(JARS) | {'FrostNorthernAtlas.jar'}
    return set(JARS)


def prepare(base, stage, out):
    out.mkdir(parents=True, exist_ok=True)
    if base.resolve() == out.resolve():
        raise ValueError('Keep the original archives and checksum list separate')
    jars = {name: (stage / name).read_bytes() for name in sorted(staged_modules(stage))}
    for tail, pin in PINS.items():
        path = base / (BASE + tail)
        if digest(path) != pin:
            raise ValueError('Wrong upstream archive: ' + path.name)
    with zipfile.ZipFile(base / (BASE + GUEST)) as client:
        meta = json.loads(client.read('modrinth.index.json'))
        meta.update(name='FROST WAR · Three Trials', versionId=VERSION,
                    summary='FROST WAR · three dungeons · Create 6.0.10')
        meta['files'].append(dict(
            path='mods/' + CREATE['file'], hashes={k: CREATE[k] for k in ('sha1', 'sha512')},
            env=dict(client='required', server='required'), downloads=[CREATE['url']],
            fileSize=CREATE['size']))
        patch = {'overrides/mods/' + k: v for k, v in jars.items()}
        patch['modrinth.index.json'] = encode(meta)
        overlay(client, out / (NAME + GUEST), patch)
    with zipfile.ZipFile(base / (BASE + SERVER)) as server:
        files = jars.copy()
        pins = [line.split('  ')[1] for line in server.read('SHA256SUMS.txt').decode().splitlines() if line]
        if pins[0] != 'LuckyGroundwork.jar' or set(pins) != {k for k in server.namelist() if k.endswith('.jar')}:
            raise ValueError('Unexpected server module list')
        pins.append('FrostTrials.jar')
        files['SHA256SUMS.txt'] = ''.join(
            hashlib.sha256(files[k] if k in files else server.read(k)).hexdigest() + '  ' + k + '\n'
            for k in pins).encode()
        files['mods.lock.json'] = encode([*json.loads(server.read('mods.lock.json')), CREATE])
        files['mobspots.csv'] = (HERE.parent / '31-lynx-fjord/data/mobspots.csv').read_bytes()
        pack = HERE.parent / '33-last-light/aurora'
        for f in pack.rglob('*'):
            if f.is_file() and f.suffix in {'.mcfunction', '.json', '.mcmeta'}:
                files[f.relative_to(pack.parent).as_posix()] = f.read_bytes()
        for name in ('Start-DeepWinter.ps1', 'server.ps1', 'README.md'):
            text = server.read(name).decode().replace('runtime-lastlight', RUNTIME).replace('59121', PORT)
            if name.endswith('.ps1'):
                anchor = "'FrostLastLightDecor.jar'"
                if text.count(anchor) != 1:
                    raise ValueError('Unexpected module list ' + name)
                text = text.replace(anchor, anchor + ",'FrostTrials.jar'")
            if name == 'README.md':
                text = text.replace('# FROST WAR 0.9.12 · Оранжерея последнего света',
                                    '# FROST WAR ' + VERSION + ' · Три испытания')
                text = text.replace('Create опционален и не включён.',
                                    'Профиль и установщик скачивают Create 6.0.10 с Modrinth автоматически.')
                text += '\n\nПо умолчанию доступ локальный. Нужен новый мир в отдельной папке. Открывайте через Start-DeepWinter.cmd. На старом сервере 0.9.12 механизмы работать не будут.\n'
            files[name] = text.encode()
        overlay(server, out / (NAME + SERVER), files)
    verify(out, stage)
    (out / 'SHA256SUMS.txt').write_bytes(''.join(
        digest(out / (NAME + k)) + '  ' + NAME + k + '\n' for k in PINS).encode())


def verify(out, stage):
    modules = staged_modules(stage)
    def require(ok, label):
        if not ok:
            raise ValueError(label)
    with zipfile.ZipFile(out / (NAME + GUEST)) as client, zipfile.ZipFile(out / (NAME + SERVER)) as server:
        for src in (client, server):
            keys = src.namelist()
            require(len(keys) == len(set(keys)) and src.testzip() is None, src.filename)
            require(not any(k.startswith(('/', 'runtime', 'logs/')) or '..' in Path(k).parts or
                            k.endswith(('eula.txt', 'Survey.jar', 'server.properties')) for k in keys), 'private file')
        mods = json.loads(client.read('modrinth.index.json'))['files']
        urls = json.loads(server.read('mods.lock.json'))
        require(len(mods) == len(urls) == len({k['file'] for k in urls}) == 10, 'lock length')
        require(CREATE in urls, 'Create version')
        for dep in urls:
            match, = [f for f in mods if f['path'] == 'mods/' + dep['file']]
            require(match['hashes']['sha512'] == dep['sha512'] and dep['url'] in match['downloads']
                    and match['fileSize'] == dep['size'], dep['file'])
        sums = server.read('SHA256SUMS.txt').decode().splitlines()
        local = {k for k in server.namelist() if k.endswith('.jar')}
        guest = {k.removeprefix('overrides/mods/') for k in client.namelist() if k.endswith('.jar')}
        require(local == guest == {line.split('  ')[1] for line in sums}
                and len(local) == len(sums) == 14, 'module list')
        require(not local.intersection(f['file'] for f in urls), 'duplicate dependencies')
        for line in sums:
            sha, k = line.split('  ')
            data = server.read(k)
            require(hashlib.sha256(data).hexdigest() == sha, k)
            require(client.read('overrides/mods/' + k) == data, 'mod mismatch ' + k)
            if k in modules:
                require((stage / k).read_bytes() == data, 'stale module ' + k)
        require(client.read('overrides/north.csv') == server.read('north.csv'), 'decor')
        # The source checkout may use CRLF on Windows. The two archives,
        # module hashes and world must still match byte for byte.
        def same_source(name, path):
            return server.read(name).replace(b'\r\n', b'\n') == path.read_bytes().replace(b'\r\n', b'\n')
        require(same_source('mobspots.csv', HERE.parent / '31-lynx-fjord/data/mobspots.csv'), 'patrol posts')
        pack = HERE.parent / '33-last-light/aurora'
        expected = {p.relative_to(pack.parent).as_posix(): p for p in pack.rglob('*')
                    if p.is_file() and p.suffix in {'.mcfunction', '.json', '.mcmeta'}}
        require({k for k in server.namelist() if k.startswith('aurora/')} == set(expected), 'data pack list')
        for key, path in expected.items():
            require(same_source(key, path), 'outdated ' + key)
        with server.open('Frost1211.zip') as stream:
            require(hashlib.file_digest(stream, 'sha256').hexdigest() ==
                    server.read('world.sha256').decode().strip().lower(), 'world')
        config = server.read('server.ps1').decode()
        require(all(s in config for s in ('online-mode=true', 'enforce-secure-profile=true',
                                          'server-ip=127.0.0.1', RUNTIME)), 'server config')
        require(PORT in server.read('Start-DeepWinter.ps1').decode(), 'port')
        print('Archive integrity, world, 14 paired modules and 10 dependencies verified.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    for arg in ('base', 'stage', 'out'):
        parser.add_argument(arg, type=Path)
    opt = parser.parse_args()
    prepare(opt.base, opt.stage, opt.out)
