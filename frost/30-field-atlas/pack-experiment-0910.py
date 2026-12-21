"""Build the Field Atlas experiment from the official 0.9.10 guest package.

Does not overwrite anything, repack the main release, launch a server, or copy a world.
"""
import argparse
from copy import copy
import hashlib
import io
import json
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

if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for key in ('guest','manifest','core','out'):
        parser.add_argument('--'+key,type=Path,required=True)
    args=parser.parse_args()
    assemble(args.guest,args.manifest,args.core,args.out)

