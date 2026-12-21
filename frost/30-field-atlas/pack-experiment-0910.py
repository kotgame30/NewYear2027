"""Build the Field Atlas experiment from the official 0.9.10 guest package.

Does not overwrite anything, repack the main release, launch a server, or copy a world.
"""
import argparse
from copy import copy
import hashlib
import io
import json
import shutil
from pathlib import Path, PurePosixPath
from zipfile import ZIP_DEFLATED, ZipFile

BASE = '0.9.10'
VERSION = '0.9.10-field-next.1'
CORE = 'LuckyGroundwork.jar'
CORE_SLOT = 'overrides/mods/' + CORE

def require(test, reason):
    if not test:
        raise ValueError(reason)

def sha(data):
    return hashlib.sha256(data).hexdigest().upper()

def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest().upper()

def is_atlas(path):
    return (path.startswith('groundwork/Atlas') and path.endswith('.class')
        or path.startswith(('assets/luckygroundwork/font/north_', 'assets/luckygroundwork/font/atlas_', 'assets/luckygroundwork/textures/gui/north_')))

def unique_safe(zip_file):
    paths = zip_file.namelist()
    require(len(paths) == len(set(paths)), 'Duplicate ZIP paths')
    for path in paths:
        parsed = PurePosixPath(path)
        require(not parsed.is_absolute() and '..' not in parsed.parts and '\\' not in path, 'Unsafe ZIP path')
    return set(paths)

def validate_core(original_bytes, candidate_bytes):
    with ZipFile(io.BytesIO(original_bytes)) as a, ZipFile(io.BytesIO(candidate_bytes)) as b:
        orig, new = unique_safe(a), unique_safe(b)
        require(b.testzip() is None, 'Broken candidate JAR')
        outside_a = {x for x in orig if not x.endswith('/') and not is_atlas(x)}
        outside_b = {x for x in new if not x.endswith('/') and not is_atlas(x)}
        require(outside_a == outside_b, 'Candidate adds/removes files outside Atlas')
        for path in outside_a:
            require(a.read(path) == b.read(path), 'Changed outside Atlas: ' + path)
        require(a.read('groundwork/AtlasLibrary.class') != b.read('groundwork/AtlasLibrary.class'),
            'Candidate does not contain the new Atlas')
        require('groundwork/AtlasPaper.class' in new and 'groundwork/AtlasScreen.class' in new,
            'Candidate does not contain the Atlas UI')

def assemble(guest, manifest_path, core, output):
    manifest = json.loads(manifest_path.read_text('utf-8-sig'))
    require(manifest['version'] == BASE, 'Expected official 0.9.10')
    meta, = (x for x in manifest['artifacts'] if x['file'].endswith('Guest.mrpack'))
    require(digest(guest) == meta['sha256'].upper(), 'Official guest SHA-256 mismatch')
    new_core = core.read_bytes()
    with ZipFile(guest) as stock:
        old_paths = unique_safe(stock)
        pins = {x['file']:x['sha256'].upper() for x in manifest['firstPartyMods']}
        require(len(pins) == 6 and CORE in pins and 'FrostTheatre.jar' in pins
                and 'FrostNorthernAtlas.jar' in pins, 'Unexpected first-party manifest')
        for name,checksum in pins.items():
            require(sha(stock.read('overrides/mods/'+name)) == checksum, 'Official pinned module changed: '+name)
        validate_core(stock.read(CORE_SLOT),new_core)
        index = json.loads(stock.read('modrinth.index.json'))
        require(index['versionId'] == BASE, 'Unexpected Modrinth index version')
        index.update(versionId=VERSION,name='FROST WAR: Полевой атлас · Новый лист')
        replacements={CORE_SLOT:new_core,'modrinth.index.json':
            (json.dumps(index,ensure_ascii=False,indent=2)+'\n').encode('utf-8')}
        with ZipFile(output,'x',ZIP_DEFLATED) as out:
            for info in stock.infolist():
                out.writestr(copy(info),replacements[info.filename] if info.filename in replacements else stock.read(info))
        with ZipFile(output) as out:
            require(unique_safe(out)==old_paths, 'Experiment changes the guest package layout')
            require(out.testzip() is None, 'Experiment integrity check failed')
            for name in old_paths-replacements.keys():
                require(sha(stock.read(name))==sha(out.read(name)), 'Changed untouched entry: '+name)
            require(sha(out.read(CORE_SLOT))==sha(new_core), 'Wrong Atlas in experiment')
    print('PACK PASS',VERSION,digest(output),output.name)

def assemble_server(server, manifest_path, core, output):
    manifest = json.loads(manifest_path.read_text('utf-8-sig'))
    require(manifest['version'] == BASE, 'Expected official 0.9.10')
    meta, = (x for x in manifest['artifacts'] if x['file'].endswith('Server-Setup.zip'))
    require(digest(server) == meta['sha256'].upper(), 'Official server SHA-256 mismatch')
    new_core = core.read_bytes()
    with ZipFile(server) as stock:
        old_paths = unique_safe(stock)
        pins = {x['file']: x['sha256'].upper() for x in manifest['firstPartyMods']}
        require(len(pins) == 6 and CORE in pins, 'Unexpected server mod manifest')
        for name, checksum in pins.items():
            require(sha(stock.read(name)) == checksum, 'Official pinned module changed: ' + name)
        validate_core(stock.read(CORE), new_core)
        sums = stock.read('SHA256SUMS.txt').decode('ascii')
        marker = pins[CORE] + '  ' + CORE
        require(sums.count(marker) == 1, 'Expected one server Groundwork checksum')
        guide = (
            '# Полевой атлас · Новый лист\n\n'
            'Пара сервера и клиента 0.9.10-field-next.1. Распакуйте сервер отдельно и установите'
            ' соответствующий гостевой профиль. Перед переносом сохранения сделайте полную копию.\n\n'
            'Откройте Полевой атлас правой кнопкой. Колесо меняет масштаб, левая кнопка'
            ' перемещает лист, а щелчок открывает запись о месте. В режиме копирования'
            ' потяните правой кнопкой, чтобы выбрать район.\n\n'
        ).encode('utf-8')
        instructions = stock.read('README.md').decode('utf-8-sig')
        instructions = (instructions
            .replace('FrostWar-0.9.8-Lodge-Server-Setup.zip', output.name)
            .replace('FrostWar-0.9.8-Lodge-Guest.mrpack', 'FrostWar-0.9.10-AtlasNext-Guest.mrpack')
            .replace('Нужна пара 0.9.8.', 'Нужна пара 0.9.10-field-next.1.'))
        replacements = {
            CORE: new_core,
            'SHA256SUMS.txt': sums.replace(marker, sha(new_core) + '  ' + CORE).encode('ascii'),
            'README.md': guide + instructions.encode('utf-8'),
        }
        with ZipFile(output, 'x', ZIP_DEFLATED) as result:
            for info in stock.infolist():
                if info.filename in replacements:
                    result.writestr(copy(info), replacements[info.filename])
                else:
                    with stock.open(info) as source, result.open(copy(info), 'w') as destination:
                        shutil.copyfileobj(source, destination, length=1024 * 1024)
        with ZipFile(output) as checked:
            require(unique_safe(checked) == old_paths and checked.testzip() is None, 'Broken server archive')
            for name in old_paths - replacements.keys():
                with stock.open(name) as a, checked.open(name) as b:
                    require(hashlib.file_digest(a, 'sha256').digest() == hashlib.file_digest(b, 'sha256').digest(),
                            'Changed server entry: ' + name)
            require(sha(checked.read(CORE)) == sha(new_core), 'Wrong Atlas in server package')
    print('SERVER PACK PASS', VERSION, digest(output), output.name)


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    target = parser.add_mutually_exclusive_group(required=True)
    target.add_argument('--guest', type=Path)
    target.add_argument('--server', type=Path)
    for key in ('manifest', 'core', 'out'):
        parser.add_argument('--' + key, type=Path, required=True)
    args = parser.parse_args()
    if args.guest:
        assemble(args.guest, args.manifest, args.core, args.out)
    else:
        assemble_server(args.server, args.manifest, args.core, args.out)

