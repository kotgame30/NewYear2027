"""Verify the shipped jar without a game profile. Python >= 3.11, stdlib only."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ASSET = 'assets/frostbases/'


def require(ok, why):
    if not ok:
        raise ValueError(why)


def verify(path, portable=False):
    with zipfile.ZipFile(path) as jar:
        require(jar.testzip() is None, 'bad zip CRC')
        names = {p for p in jar.namelist() if not p.endswith('/')}
        require(len(names) == sum(not n.endswith('/') for n in jar.namelist()), 'duplicate entries')
        meta = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8-sig'))
        require([(v['modId'], v['version']) for v in meta['mods']] == [('frostbases', '0.10.0')], 'wrong mod/version')
        classes = {p for p in names if p.endswith('.class')}
        resources = {p.relative_to(ROOT / 'resources').as_posix():p for p in (ROOT / 'resources').rglob('*') if p.is_file()}
        for p in classes:
            require(p.startswith('frostbases/') and not p.startswith('frostbases/smoke/'), 'foreign class '+p)
        for name in ('WorkshopEvents', 'FieldTraining', 'RaidPolicy', 'api/ShelterEvents', 'Plant', 'FrostBases'):
            require('frostbases/'+name+'.class' in classes, 'missing '+name)
        if not portable:
            for name in ('WorkshopRecipes', 'WorkshopLessons'):
                require(any(p.endswith('/'+name+'.class') for p in classes), 'missing compatibility '+name)
        require(set(resources) == names-classes-{'META-INF/MANIFEST.MF'}, 'stale or extra resources')
        for k, p in resources.items():
            require(p.suffix not in ('.jar','.zip','.dll','.log','.dat','.class'), 'unexpected binary '+k)
            data = jar.read(k)
            require(data == p.read_bytes(), 'content changed '+k)
            if p.suffix in ('.json','.mcmeta'):
                json.loads(data)
        sounds = json.loads(jar.read(ASSET+'sounds.json'))
        voices = set()
        texts = [json.loads(jar.read(ASSET+'lang/'+lang+'.json')) for lang in ('ru_ru','en_us')]
        for key, event in sounds.items():
            if 'subtitle' in event:
                require(all(event['subtitle'] in tr for tr in texts), 'subtitle '+key)
            for value in event['sounds']:
                name = value if isinstance(value,str) else value['name']
                ns, file = name.split(':',1)
                require(ns=='frostbases' and ASSET+'sounds/'+file+'.ogg' in names, 'unresolved '+name)
                if file.startswith('voice/'):
                    voices.add(file+'.ogg')
        rows = (ROOT / 'checks/voice20.tsv').read_text(encoding='ascii').splitlines()
        manifest = {r['file']:r['sha256'] for r in csv.DictReader(rows,delimiter='\t')}
        require(voices == manifest.keys() and len(voices)==103, 'voice bank changed')
        for name, checksum in manifest.items():
            data = jar.read(ASSET+'sounds/'+name)
            require(data.startswith(b'OggS') and hashlib.sha256(data).hexdigest()==checksum, name)
        for table, count in (('voice_index',123), ('voice_routes',112)):
            rows = json.loads(jar.read(ASSET+table+'/field15.json'))
            require(len(rows)==count, 'incomplete '+table)
            for cue in rows.values():
                for take in cue.get('takes',[]):
                    key = take if isinstance(take,str) else take['event']
                    require(key in sounds, 'unresolved take '+key)
        for prefix, minimum in ((ASSET+'models/',3177),(ASSET+'blockstates/',92),
                                (ASSET+'ponder/',22),('data/frostbases/recipe/',239)):
            require(sum(k.startswith(prefix) for k in names)>=minimum, 'missing content '+prefix)
        print(f'{len(classes)} classes, {len(resources)} resources, {len(sounds)} sound events, '
              f'{len(voices)} takes, both languages, CRC and source contents OK')
    with path.open('rb') as f:
        print(hashlib.file_digest(f,'sha256').hexdigest(), path.name)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jar',type=Path)
    parser.add_argument('--without-integrations',action='store_true',
                        help='Also allow a developer build without Ponder or JEI compilation')
    args = parser.parse_args()
    verify(args.jar, args.without_integrations)
