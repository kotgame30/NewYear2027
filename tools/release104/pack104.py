#!/usr/bin/env python3
"""Build a narrow 1.0.3 -> 1.0.4 overlay and verify the four downloadable files.

Python 3.11+. Скачайте оригинальные четыре файла v1.0.3 в base. В stage поместите
mods/FrostMarket.jar, чистый Frost1211 целиком либо изменённые файлы карты с теми
же путями, при необходимости config/frostmarket/foma-road.properties. Нельзя брать
мир после тестовых игроков. Дополнительные согласованные пути передаются через
--allow списком UTF-8 по одному относительному пути от корня сервера на строку.

python pack104.py build --base base --stage stage --out output
python pack104.py verify --base base --stage stage --out downloaded

Для независимой сверки скачанного релиза --stage необязателен. Для проверки
свежей установки укажите --installed-client и/или --installed-server до входа.
"""
from __future__ import annotations

import argparse
import copy
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import shutil
import stat
import tempfile
import tomllib
import zipfile


OLD, NEW = '1.0.3', '1.0.4'
GUEST, SERVER, MANIFEST = 'Guest.mrpack', 'Server-Setup.zip', 'manifest.json'
SUMS = 'SHA256SUMS.txt'
ORIGINAL_SUMS = 'a972f446f31e5ea96dec9d1ba7a5bdfd7f3e4f48831d109f51ac11ac71cdfc8a'
WORLD = 'Frost1211/'
MARKET = 'mods/FrostMarket.jar'
SITES = WORLD + 'frost-market-sites/live.nbt'
INDEX = 'modrinth.index.json'
PROPERTIES = 'server.properties'
SUMMARY = 'FROST WAR v1.0.4 · Шесть мастерских, точное направление на доске объявлений и рейсы Фомы.'
MUTABLE = {
    MARKET, SITES, 'config/frostmarket/foma-road.properties',
    WORLD + 'fw_print_mount.properties',
    *(WORLD + 'data/frost_' + n + '_v1.dat'
      for n in ('banya', 'beaver_mine', 'crow_lookout', 'walrus_pier')),
}
MCA = re.compile(r'Frost1211/(region|poi|entities)/(r\.-?\d+\.-?\d+\.mca)')
BUFFER = 2 ** 20


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def digest(stream):
    return hashlib.file_digest(stream, 'sha256').hexdigest()


def file_sha(path):
    with path.open('rb') as f:
        return digest(f)


def member_sha(archive, name):
    with archive.open(name) as f:
        return digest(f)


def name(version, artifact):
    return f'FrostWar-{version}-{artifact}'


def json_bytes(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + '\n').encode()


def check_sums(folder, version):
    sums = folder / SUMS
    if version == OLD:
        require(file_sha(sums) == ORIGINAL_SUMS, 'Use the original release v1.0.3')
    files = [name(version, part) for part in (GUEST, SERVER, MANIFEST)]
    hashes = {key: file_sha(folder / key) for key in files}
    require(sums.read_bytes() == checksum_bytes(hashes), 'Mismatch in ' + str(sums))
    return hashes


def checksum_bytes(hashes):
    return ''.join(f'{value}  {path}\n' for path, value in hashes.items()).encode('ascii')


def check_name(path):
    parts = path.split('/')
    require(all(p not in ('', '.', '..') for p in parts)
            and not re.search(r'[\\:\x00-\x1f]', path), f'Unsafe path {path!r}')


def members(archive):
    seen = set()
    for path in archive.namelist():
        check_name(path)
        key = path.casefold()
        require(key not in seen, 'Duplicate path ' + path)
        seen.add(key)
    return set(archive.namelist())


def allow_list(path):
    extra = set()
    if path:
        for line in path.read_text('utf-8-sig').splitlines():
            item = line.partition('#')[0].strip()
            if not item:
                continue
            check_name(item)
            require(re.fullmatch(
                r'(?:Frost1211/(?:data/)?[a-zA-Z0-9._-]+\.(?:dat|nbt|properties)|'
                r'config/frostmarket/[a-zA-Z0-9._-]+\.(?:csv|tsv|properties|json))', item)
                and not re.search(r'player|secret|password|token|creds|usercache|session|'
                                  r'private|level\.dat|test|backup|pending', item, re.I),
                'Unexpected extra entry ' + item)
            extra.add(item)
    return extra


def allowed(path, original, extra):
    region = MCA.fullmatch(path)
    if region:
        return WORLD + 'region/' + region[2] in original
    return path in MUTABLE or path in extra


def staged_files(stage, original, extra):
    require(stage.is_dir(), 'Missing stage directory')
    paths = {}
    for file in stage.rglob('*'):
        path = file.relative_to(stage).as_posix()
        check_name(path)
        require(not file.is_symlink() and file.resolve().is_relative_to(stage)
                and not getattr(file.lstat(), 'st_file_attributes', 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT,
                'Linked file or junction ' + path)
        if file.is_dir():
            continue
        require(file.is_file(), 'Not a regular file ' + path)
        paths[path] = file
    require(len({k.casefold() for k in paths}) == len(paths), 'Case-duplicate paths')
    before = members(original)
    if WORLD + 'level.dat' in paths:
        require(all(p in paths for p in before if p.startswith(WORLD)), 'Incomplete full world')
    changed = {}
    for key, file in paths.items():
        mutable = allowed(key, before, extra)
        require(mutable or (key.startswith(WORLD) and key in before), 'Not staged for release ' + key)
        if key in before and original.getinfo(key).file_size == file.stat().st_size:
            if file_sha(file) == member_sha(original, key):
                continue
        require(mutable, 'Unexpected change to protected file ' + key)
        changed[key] = file
    require(MARKET in changed and SITES in changed and any(
        p.startswith(WORLD + 'region/') for p in changed), 'Expected a new market, registry and map')
    return changed


def new_info(key):
    info = zipfile.ZipInfo(key, date_time=(2027, 1, 2, 0, 0, 0))
    info.compress_type = zipfile.ZIP_DEFLATED
    info.create_system = 0
    info.external_attr = 0o600 << 16
    return info


def rewrite(source, destination, replacements):
    """Keep member order and metadata for untouched entries. Never unpack the source tree."""
    initial = members(source)
    with zipfile.ZipFile(destination, 'x', zipfile.ZIP_DEFLATED) as out:
        for path in source.namelist() + sorted(replacements.keys() - initial):
            if path in replacements:
                value = replacements[path]
                stream = io.BytesIO(value) if isinstance(value, bytes) else value.open('rb')
                info = new_info(path)
            else:
                stream = source.open(path)
                info = copy.copy(source.getinfo(path))
            with stream, out.open(info, 'w') as dest:
                shutil.copyfileobj(stream, dest, BUFFER)


def output_metadata(base, out, jar_hash):
    data = json.loads((base / name(OLD, MANIFEST)).read_bytes())
    data.update(version=NEW, tag='v' + NEW)
    hashes = {}
    for row, suffix in zip(data['artifacts'], (GUEST, SERVER), strict=True):
        key = name(NEW, suffix)
        hashes[key] = file_sha(out / key)
        row.update(file=key, bytes=(out / key).stat().st_size, sha256=hashes[key])
    for side in ('client', 'server'):
        data[side][MARKET] = jar_hash
    key = name(NEW, MANIFEST)
    (out / key).write_bytes(json_bytes(data))
    hashes[key] = file_sha(out / key)
    (out / SUMS).write_bytes(checksum_bytes(hashes))


def package(base, stage, tmp, changes):
    with zipfile.ZipFile(base / name(OLD, GUEST)) as guest:
        index = json.loads(guest.read(INDEX))
        index.update(name=f'FROST WAR FINAL {NEW}', summary=SUMMARY, versionId=NEW)
        rewrite(guest, tmp / name(NEW, GUEST),
                {INDEX: json_bytes(index), 'overrides/' + MARKET: changes[MARKET]})
    with zipfile.ZipFile(base / name(OLD, SERVER)) as server:
        old = server.read(PROPERTIES)
        motd = old.replace(f'motd=FROST WAR FINAL {OLD}'.encode(),
                           f'motd=FROST WAR FINAL {NEW}'.encode())
        require(motd != old, 'Unexpected MOTD')
        rewrite(server, tmp / name(NEW, SERVER), {**changes, PROPERTIES: motd})
    output_metadata(base, tmp, file_sha(stage / MARKET))

def check_market(before, current):
    """Keep the original assets and a production-only class tree."""
    with zipfile.ZipFile(io.BytesIO(before)) as old, zipfile.ZipFile(io.BytesIO(current)) as jar:
        files = members(jar)
        require(current != before and jar.testzip() is None, 'Unchanged or broken market')
        meta = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8-sig'))
        require([entry['modId'] for entry in meta['mods']] == ['frostmarket'], 'Wrong modId')
        for path in files:
            if path.endswith('.class'):
                require(path.startswith('fw/market/') and not re.search(
                    r'/(?:qa/|test/|debug/|probe/|[A-Za-z0-9_]*(?:QA|Probe|Test)(?:[$.]|$))',
                    path), 'Unexpected class ' + path)
            else:
                require(path.startswith(('assets/', 'META-INF/', 'catalog/', 'data/'))
                        or path == 'frostmarket.mixins.json', 'Unexpected component ' + path)
        assets = [k for k in old.namelist() if k.startswith('assets/')]
        require(set(assets) <= files, 'Lost market resources')
        require(all(jar.read(k) == old.read(k) for k in assets if k.endswith('.ogg')),
                'Existing game audio changed')
        for key in ('Foma', 'Gelik', 'Wayfinder', 'client/BearingPanel', 'client/SignNeedle'):
            require('fw/market/' + key + '.class' in files, 'Missing ' + key)
        print('FrostMarket', meta['mods'][0]['version'], len(assets), 'original resource paths present')


def check_sites(current, old):
    """Sanity check of named NBT tags. Gameplay validation is done on the server."""
    live = gzip.decompress(current.read(SITES))
    baseline = gzip.decompress(old.read(SITES))
    marker = b'\x0b\x00\x05world\x00\x00\x00\x04'
    require(marker in baseline and marker in live
            and baseline.split(marker, 1)[1][:16] == live.split(marker, 1)[1][:16],
            'World id differs from the original release')
    for actor, design in (('grinch', 'north-grove'), ('beaver', 'north-hoist'),
                          ('crow', 'north-archive'), ('sable', 'north-loom'),
                          ('walrus', 'north1'), ('yeti', 'north1')):
        for key, value in (('id', actor), ('design', design)):
            tag = b'\x08\x00' + bytes([len(key)]) + key.encode() + b'\x00' + bytes(
                [len(value)]) + value.encode()
            require(live.count(tag) == (2 if value == 'north1' else 1), 'Missing site ' + value)


def compare_files(package, original, changes, extra):
    """All release files outside the narrow change set must be identical after decompression."""
    old, new = members(original), members(package)
    require(old <= new, 'Missing original files')
    require([key for key in package.namelist() if key in old] == original.namelist(),
            'Original archive order changed')
    differences = set()
    for path in package.namelist():
        actual = member_sha(package, path)
        if path in old and actual == member_sha(original, path):
            continue
        require(path in changes or allowed(path, old, extra), 'Unapproved change ' + path)
        differences.add(path)
    return differences


def check_tables(side, release, hashes, index):
    embedded = {}
    if side == 'client':
        for path in release.namelist():
            if path.startswith(('overrides/mods/', 'client-overrides/mods/')):
                embedded[path.split('/', 1)[1]] = member_sha(release, path)
        deps = [x['path'] for x in index['files']]
        require(len(embedded) == 34 and len(deps) == 38, 'Unexpected guest mod count')
    else:
        embedded = {p: member_sha(release, p) for p in release.namelist() if p.startswith('mods/')}
        lock = json.loads(release.read('mods.lock.json'))
        deps = [x['path'] for x in lock]
        client_rows = {x['path']: x for x in index['files']}
        for row in lock:
            shared = client_rows[row['path']]
            require(row['url'] in shared['downloads'] and row['sha512'] == shared['hashes']['sha512'],
                    'Guest / server dependency mismatch ' + row['path'])
        require(len(embedded) == 33 and len(deps) == 20, 'Unexpected server mod count')
    require(len(embedded) + len(deps) == len(hashes) and set(embedded) | set(deps) == set(hashes),
            'Wrong ' + side + ' manifest paths')
    for key, value in embedded.items():
        require(value == hashes[key], 'Bad ' + side + ' digest ' + key)


def installed(side, location, release, manifest):
    if not location:
        return
    mods = {path.relative_to(location).as_posix() for path in (location / 'mods').glob('*.jar')}
    require(mods == set(manifest[side]), 'Wrong installed mod set')
    for item in mods:
        require(file_sha(location / item) == manifest[side][item], 'Installed mismatch ' + item)
    for path in release.namelist():
        if side == 'client' and path == INDEX:
            continue
        key = path.split('/', 1)[1] if side == 'client' else path
        if not key.startswith('mods/'):
            require(member_sha(release, path) == file_sha(location / key), 'Installed mismatch ' + key)
    print('Clean installation:', side, len(mods), 'mods')


def verify(base, out, changes, extra, client=None, server=None):
    hashes = check_sums(out, NEW)
    old = json.loads((base / name(OLD, MANIFEST)).read_bytes())
    new = json.loads((out / name(NEW, MANIFEST)).read_bytes())
    require(list(old) == list(new) and new['version'] == NEW and new['tag'] == 'v' + NEW,
            'Invalid manifest revision')
    require((new['minecraft'], new['neoforge']) == ('1.21.1', '21.1.268'), 'Wrong platform')
    for row, suffix in zip(new['artifacts'], (GUEST, SERVER), strict=True):
        key = name(NEW, suffix)
        require(row == {'file': key, 'bytes': (out / key).stat().st_size, 'sha256': hashes[key]},
                'Bad artifact ' + key)
    for side in ('client', 'server'):
        require(list(old[side]) == list(new[side]), 'Manifest keys changed')
        require({k for k in old[side] if old[side][k] != new[side][k]} == {MARKET},
                'Expected one changed mod on ' + side)
    with (zipfile.ZipFile(base / name(OLD, GUEST)) as before,
          zipfile.ZipFile(out / name(NEW, GUEST)) as guest):
        changed = compare_files(guest, before, {INDEX, 'overrides/' + MARKET}, set())
        require(changed == {INDEX, 'overrides/' + MARKET}, 'Unexpected guest content')
        index = json.loads(guest.read(INDEX))
        original = json.loads(before.read(INDEX))
        require(index == {**original, 'name': 'FROST WAR FINAL ' + NEW, 'summary': SUMMARY,
                          'versionId': NEW}, 'Bad Modrinth index')
        check_tables('client', guest, new['client'], index)
        client_market = guest.read('overrides/' + MARKET)
        check_market(before.read('overrides/' + MARKET), client_market)
        installed('client', client, guest, new)
    with (zipfile.ZipFile(base / name(OLD, SERVER)) as before,
          zipfile.ZipFile(out / name(NEW, SERVER)) as setup):
        changed = compare_files(setup, before, {PROPERTIES}, extra)
        require({MARKET, PROPERTIES, SITES} <= changed and
                any(k.startswith(WORLD + 'region/') for k in changed), 'Incomplete world update')
        if changes is not None:
            require(changed == set(changes) | {PROPERTIES}, 'Stage differs from setup')
            for path, file in changes.items():
                require(member_sha(setup, path) == file_sha(file), 'Staged file drift ' + path)
        require(before.read(PROPERTIES).replace(OLD.encode(), NEW.encode()) == setup.read(PROPERTIES),
                'Unexpected changes to server.properties')
        check_tables('server', setup, new['server'], index)
        require(setup.read(MARKET) == client_market, 'Different market on guest and server')
        check_sites(setup, before)
        installed('server', server, setup, new)
        print('Verified', len([p for p in setup.namelist() if p.startswith(WORLD)]),
              'world files,', len(changed), 'changes in server package')
    for key, value in hashes.items():
        print(value, key)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=('build', 'verify'))
    parser.add_argument('--base', required=True, type=Path, help='Official v1.0.3 files')
    parser.add_argument('--stage', type=Path, help='Directory with release changes only')
    parser.add_argument('--out', required=True, type=Path, help='New or downloaded v1.0.4 files')
    parser.add_argument('--allow', type=Path, help='Approved extra paths, one per line')
    parser.add_argument('--installed-client', type=Path, help='Freshly installed guest game folder')
    parser.add_argument('--installed-server', type=Path, help='Clean server before first start')
    args = parser.parse_args()
    base, out = args.base.resolve(), args.out.resolve()
    check_sums(base, OLD)
    approved = allow_list(args.allow)
    stage, changes = None, None
    if args.stage:
        stage = args.stage.resolve()
        with zipfile.ZipFile(base / name(OLD, SERVER)) as server:
            changes = staged_files(stage, server, approved)
    if args.action == 'verify':
        verify(base, out, changes, approved, args.installed_client, args.installed_server)
        return
    require(stage is not None, 'build needs --stage')
    require(not out.exists() and not out.is_relative_to(base) and not out.is_relative_to(stage),
            'Choose a new output directory outside base and stage')
    out.parent.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(prefix='.release-', dir=out.parent) as temp:
        prepared = Path(temp) / 'files'
        prepared.mkdir()
        package(base, stage, prepared, changes)
        verify(base, prepared, changes, approved)
        prepared.rename(out)
    print('Ready:', out)


if __name__ == '__main__':
    main()
