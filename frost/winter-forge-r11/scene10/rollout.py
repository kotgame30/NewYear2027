"""Install the R13 Atlas on the audited TracksLab pair. Run baseline before building.

With WINTER_RELEASE=13 and tools on PYTHONPATH:
    python -B scene10/rollout.py baseline | check | install | status
Only install writes to TracksLab. All other commands are read-only there.
"""
import os
import re
import shutil
import sys
import uuid
import zipfile
from pathlib import Path

from build import eye, js, lab, pack, release, sha, stage
from deploy import fixed, lock_test, put


OLD = '52f8c1ffae97fbba9c9f7acf1a52be4b7ee562d6cd0b4e10aa7f623622b7ebf8'
GUNS = 'dd801c6eefb9491bbe23c34f493fdf36cd0437e7d483142425e2a7890d43302d'
SIDES = ('client', 'server')
WORLDS = ('client/saves/Demo_World', 'client/saves/PointsQA1', 'server/Frost1211', 'server/SnowQA')
work = stage / 'Scene10'
previous = stage / 'Atlas9'
backup = work / 'backup' / eye
candidate = work / eye
targets = tuple(lab / side / 'mods' / eye for side in SIDES)


def paths():
    assert __debug__ and release == '13' and os.name == 'nt'
    assert lab == Path('E:/NewYear2027/TracksLab') and eye == 'FrostEye-1.0.0.jar'
    assert stage == Path('D:/NewYear2027-ForgeLab/R11')
    for folder in (lab, stage, previous, work, backup.parent):
        fixed(folder, True)
    for dst in targets:
        fixed(dst.parent, True)
        fixed(dst)
        assert dst.stat().st_nlink == 1, dst


def compare(actual, expected, label):
    diff = [k for k in actual.keys() | expected.keys() if actual.get(k) != expected.get(k)]
    if diff:
        raise RuntimeError(f'{label} changed: {len(diff)} files, including {sorted(diff)[:5]}')


def verify_live(digest, capture=False, exclusive=False):
    paths()
    initial = js(previous / 'baseline.json')
    assert sha(lab / 'server/server.properties') == js(stage/'Legend8/added.json')['properties']
    assert js(previous / 'build.json')['sha256']==OLD
    for side, dst in zip(SIDES, targets, strict=True):
        initial[side][eye] = OLD
        expected = {**initial[side], eye: digest}
        actual = {f.name: sha(f) for f in dst.parent.glob('*.jar')}
        compare(actual, expected, side)
        assert sha(lab / side / 'tacz' / pack) == GUNS, side
        print(side, len(actual), 'JARs and gun pack verified')
    maps = {str(f): sha(f) for folder in WORLDS for f in (lab / folder).rglob('*') if f.is_file()}
    assert len(maps) == len(js(previous/'worlds.json'))
    compare(maps, js(previous / 'worlds.json'), 'stage 9 maps')
    print(len(maps), 'world files and server.properties unchanged')
    if exclusive:
        for dst in targets:
            lock_test(dst)
    if capture:
        assert digest == OLD
        return initial, maps
    assert sha(backup) == OLD
    assert js(work / 'baseline.json') == initial
    compare(maps, js(work / 'worlds.json'), 'stage 10 maps')


def stage_copy(src, dst, digest):
    """Create one owned file with no overwrite, even across a race on Windows."""
    fixed(src)
    assert dst.resolve() == dst
    with src.open('rb') as origin, dst.open('xb') as f:
        try:
            shutil.copyfileobj(origin, f, 2**20)
            f.flush()
            os.fsync(f.fileno())
        except BaseException:
            f.close()
            dst.unlink()
            raise
    if sha(dst) != digest:
        dst.unlink()
        raise RuntimeError('Copy verification failed: ' + str(dst))


def capture():
    assert stage == Path('D:/NewYear2027-ForgeLab/R11') and backup.parent.resolve() == backup.parent
    backup.parent.mkdir(exist_ok=True, parents=True)
    initial, maps = verify_live(OLD, capture=True)
    if not os.path.lexists(backup):
        stage_copy(targets[0], backup, OLD)
    fixed(backup)
    assert backup.stat().st_nlink == 1 and sha(backup) == OLD
    for key, data in [('baseline.json', initial), ('worlds.json', maps)]:
        dest = work / key
        if not os.path.lexists(dest):
            put(dest, data)
        fixed(dest)
        assert js(dest) == data
    print('Stage 9 baseline and independent backup verified', backup, OLD)


def build_hash():
    fixed(candidate)
    fixed(work / 'build.json')
    digest = js(work / 'build.json')['sha256']
    assert re.fullmatch('[a-f0-9]{64}', digest) and digest != OLD
    assert sha(candidate) == digest
    with zipfile.ZipFile(candidate) as z:
        names = set(z.namelist())
        assert len(names) == len(z.infolist()) and z.testzip() is None
        assert {'fw/aware/SkillBook.class', 'fw/aware/ChapterPage.class',
                'fw/aware/AtlasCatalog.class', 'assets/frosteye/chapters.json'} <= names
        assert any(k.startswith('assets/frosteye/textures/scene10/') for k in names)
        assert not any(k.startswith(('fw/aware/VolumeCheck','fw/aware/AtlasCheck')) for k in names)
        assert all('fw/aware/'+cls+'.class' in names for cls in ('VolumeScene','VolumeMesh','VolumePickup','VolumeFX'))
        assert len([p for p in names if p.startswith('assets/frosteye/sounds/volume_') and p.endswith('.ogg')])==8
    return digest


def replace_pair(digest):
    # Keep both rollback copies on the target volume before replacing either live JAR.
    # The independent backup on D: is never consumed, including on success.
    code = uuid.uuid4().hex
    copies = {}
    restored = []
    try:
        for dst in targets:
            for label, src, fingerprint in [('prior', backup, OLD), ('next', candidate, digest)]:
                temp = dst.with_name(f'{eye}.{code}.{label}.partial')
                stage_copy(src, temp, fingerprint)
                copies[dst, label] = temp
        for dst in targets:
            fixed(dst)
            assert dst.stat().st_nlink == 1 and sha(dst) == OLD, dst
            lock_test(dst)
            os.replace(copies[dst, 'next'], dst)
            restored.append(dst)
            assert sha(dst) == digest
        verify_live(digest)
    except BaseException as cause:
        errors = []
        for dst in reversed(restored):
            try:
                fixed(dst)
                old = copies[dst, 'prior']
                assert sha(old) == OLD and dst.stat().st_nlink == 1 and sha(dst) == digest
                lock_test(dst)
                os.replace(old, dst)
                assert sha(dst) == OLD
            except BaseException as exc:
                errors.append((str(dst), repr(exc)))
        if errors:
            raise RuntimeError(f'Rollback incomplete: {errors}. Original is at {backup}') from cause
        raise
    finally:
        for path in copies.values():
            if path.is_file() and path.resolve() == path and path.stat().st_nlink == 1:
                path.unlink()


def main(mode='check'):
    assert mode in ('baseline', 'check', 'install', 'status')
    if mode == 'baseline':
        return capture()
    paths()
    digest = build_hash()
    verify_live(digest if mode == 'status' else OLD, exclusive=mode != 'status')
    if mode == 'install':
        replace_pair(digest)
    print(mode, 'OK', eye, digest)


if __name__ == '__main__':
    main(*sys.argv[1:])
