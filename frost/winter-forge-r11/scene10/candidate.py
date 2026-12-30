"""Verify the completed R13 build and stage only its client/server JAR for rollout.py.

Run python -B scene10/candidate.py with the same WINTER_OUT and PYTHONPATH as tools/build.py.
No game installation, build, launch or save access.
"""
import hashlib
import io
import json
import os
from pathlib import Path
import re
import tempfile
import zipfile

from PIL import Image

from build import eye, js, out, release, sha, src, stage
from rollout import OLD, backup, build_hash, candidate, fixed, put, stage_copy, work

HERE = Path(__file__).resolve().parent
ROOT = 'assets/frosteye/'
TEXTURES = ROOT + 'textures/scene10/'
SOUNDS = ROOT + 'sounds.json'
KEYS = {f'volume_{kind}_{phase}' for kind in ('uncommon', 'rare', 'epic', 'legendary')
        for phase in ('get', 'read')}
CLASSES = {'SkillBook', 'VolumeScene', 'VolumeMesh', 'VolumePickup', 'VolumeFX'}
PROBES = ('AtlasCheck', 'VolumeCheck', 'VolumeFilm')


def unique(pairs):
    result = dict(pairs)
    assert len(result) == len(pairs), 'Duplicate JSON keys'
    return result


def document(archive, path):
    return json.loads(archive.read(path), object_pairs_hook=unique)


def textures(archive, names):
    books = document(archive, ROOT + 'chapters.json')
    ids = {book['id'] for book in books}
    assert len(books) == len(ids) == 21
    effects = TEXTURES + 'effects.png'
    sheets = {TEXTURES + f'mesh{number}.png' for number in ids}
    images = sheets | {effects}
    expected = images | {path + '.mcmeta' for path in images}
    actual = {name for name in names if name.startswith(TEXTURES)}
    assert actual == expected, sorted(actual ^ expected)
    pixels = set()
    for path in sorted(images):
        data = archive.read(path)
        with Image.open(io.BytesIO(data)) as image:
            assert image.format == 'PNG', path
            image.verify()
        with Image.open(io.BytesIO(data)) as image:
            if path == effects:
                assert image.size == (2048, 1280) and image.mode == 'RGBA', path
                assert image.getchannel('A').getextrema() == (0, 255), path
            else:
                assert image.size == (1024, 512) and image.mode == 'RGB', path
                pixels.add(hashlib.sha256(image.tobytes()).digest())
        meta = document(archive, path + '.mcmeta')
        assert meta == {'texture': {'blur': True, 'clamp': True}}, path
    assert len(pixels) == 21, 'Duplicate book textures'
    return expected


def audio(prior, archive, names):
    before, after = document(prior, SOUNDS), document(archive, SOUNDS)
    assert not KEYS.intersection(before)
    assert after.keys() - before.keys() == KEYS
    assert all(after.get(key) == value and key in after for key, value in before.items()), 'Changed existing sound'
    files = {ROOT + 'sounds/' + key + '.ogg' for key in KEYS}
    assert files == {name for name in names if name.startswith(ROOT + 'sounds/volume_')}
    clips = set()
    for key in KEYS:
        assert after[key] == {'sounds': [{'name': 'frosteye:' + key, 'stream': False}]}, key
        data = archive.read(ROOT + 'sounds/' + key + '.ogg')
        assert data.startswith(b'OggS') and b'\x01vorbis' in data[:128], key
        assert data == (HERE / 'cues' / (key + '.ogg')).read_bytes(), key
        clips.add(hashlib.sha256(data).digest())
    assert len(clips) == 8, 'Duplicate sound recordings'
    return files | {SOUNDS}


def compare(jar):
    with zipfile.ZipFile(backup) as prior, zipfile.ZipFile(jar) as archive:
        old, names = set(prior.namelist()), set(archive.namelist())
        assert len(old) == len(prior.infolist()) and len(names) == len(archive.infolist()), 'Duplicate ZIP entries'
        assert not old - names, ('Missing previous entries', sorted(old - names))
        assert not any(probe in name for name in names for probe in PROBES), 'QA class packaged'
        assert {'fw/aware/' + cls + '.class' for cls in CLASSES} <= names
        allowed = textures(archive, names) | audio(prior, archive, names)
        changed, unexpected = [], []
        # Compare actual uncompressed bytes, independent of entry order, timestamps or compression.
        for name in sorted(names):
            data = archive.read(name)
            if name in old and data == prior.read(name):
                continue
            changed.append(name)
            if name in allowed:
                continue
            match = re.fullmatch(r'fw/aware/(SkillBook|Volume\w+)(?:\$[\w$]+)?\.class', name)
            if not match or match[1] not in CLASSES and not (src / 'season/fw/aware' / (match[1] + '.java')).is_file():
                unexpected.append(name)
                continue
            assert data.startswith(b'\xca\xfe\xba\xbe'), name
            assert not any(probe.encode() in data for probe in PROBES), ('Test dependency', name)
        assert not unexpected, ('Outside Scene10', len(unexpected), unexpected[:30])
        assert 'fw/aware/SkillBook.class' in changed and allowed <= set(changed)
    return changed


def publish(receipt):
    destination = work / 'build.json'
    existing = os.path.lexists(candidate)
    assert existing == os.path.lexists(destination), 'Incomplete previous staging pair'
    if existing:
        for path in (candidate, destination):
            fixed(path)
            assert path.stat().st_nlink == 1
        previous = js(destination)
        assert previous['parent'] == OLD and previous['sha256'] == sha(candidate)
    # Keep both the pending pair and any rollback files on the staging volume.
    with tempfile.TemporaryDirectory(prefix='publish-', dir=work) as temporary:
        temp = Path(temporary)
        stage_copy(out / eye, temp / eye, receipt['sha256'])
        put(temp / 'build.json', receipt)
        pair = (candidate, destination)
        if existing:
            for path in pair:
                stage_copy(path, temp / ('old-' + path.name), sha(path))
        replaced = []
        try:
            for path in pair:
                if existing:
                    os.replace(temp / path.name, path)
                else:
                    os.rename(temp / path.name, path)  # On Windows, reject an unexpected existing file.
                replaced.append(path)
            assert build_hash() == receipt['sha256'] and js(destination) == receipt
        except BaseException:
            for path in reversed(replaced):
                if existing:
                    os.replace(temp / ('old-' + path.name), path)
                else:
                    path.unlink()
            raise


def main():
    assert os.name == 'nt' and release == '13' and stage == Path('D:/NewYear2027-ForgeLab/R11')
    assert work == stage / 'Scene10' and out.resolve() != work
    for folder in (stage, work, backup.parent, out):
        fixed(folder, True)
    for path in (backup, out / 'build.json', out / eye):
        fixed(path)
    assert sha(backup) == OLD
    build = js(out / 'build.json')
    digest = sha(out / eye)
    assert build['release'] == release and build['installed'][eye] == digest and digest != OLD
    changes = compare(out / eye)
    java = src / 'season/fw/aware'
    files = [java / 'SkillBook.java', *java.glob('Volume*.java'), src / 'tools/build.py',
             HERE / 'candidate.py', HERE / 'bake10.py', HERE / 'pages10.py', HERE / 'mix10.py',
             *(HERE / 'cues' / (key + '.ogg') for key in KEYS)]
    receipt = {'release': release, 'sha256': digest, 'parent': OLD, 'entries': changes,
               'sources': {str(p.relative_to(src)): sha(p) for p in files}}
    publish(receipt)
    print('Scene10 verified: 21 unique books, effects sheet, 22 metadata files, 8 OGG cues')
    print(len(changes), 'changed entries, staged', candidate, digest)


if __name__ == '__main__':
    main()
