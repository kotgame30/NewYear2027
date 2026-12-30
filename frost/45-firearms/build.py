"""Apply the approved R8 subset to the current Atlas. No TaCZ art or binaries are redistributed."""
from pathlib import Path
import argparse
from copy import copy
import hashlib
import json
import os
import re
import subprocess
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
GUNPACK = 'assets/tacz/custom/tacz_default_gun/'
TA = 'tacz-neoforge-1.21.1-1.2.0-hotfix2.jar'
DIGEST = 'b7e1ce718ae38d62fa20d50708038265128350c1f9b363c21ca084613c8d6ce1'
MODELS = set('glock_17 b93r uzi hk_mp5a5 db_long m870 m1014 ak47 m4a1 sks_tactical kar98 rpk'.split())
COMPAT = 'compat_1_21_1/'
REC = COMPAT + 'data/tacz/recipe/'
STATIONS = {
    'gun_smith_table': ('GunId', dict(pistol='glock_17', smg='hk_mp5a5', shotgun='m870', rifle='ak47',
                                     dmr='sks_tactical', sniper='kar98', mg='rpk')),
    'ammo_workbench': ('AmmoId', dict(pd_cartridges='9mm', ifp_rifle_cartridges='762x39', shotgun_shells='12g')),
    'attachment_workbench': ('AttachmentId', dict(scope='sight_t2', muzzle='muzzle_compensator_trident',
                                                  stock='stock_moe', grip='grip_rk0',
                                                  extended_mag='light_extended_mag_1', laser='laser_compact'))
}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def encode(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(',', ':')).encode('utf-8')


def sha(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def read_pack(z, name):
    text = z.read(GUNPACK + name).decode('utf-8-sig')
    return json.loads(re.sub(r'(?ms)/\*.*?\*/|//[^\n]*', '', text))


def station_patch(z, path):
    key, choices = STATIONS[Path(path).stem]
    tabs = {}
    for tab in read_pack(z, path)['tabs']:
        kind = tab['id'].split(':')[1]
        if kind in choices:
            item = 'tacz:' + choices[kind]
            icon = ({'components': {'minecraft:custom_data': '{' + key + ':"' + item + '"}'}}
                    if path.startswith(COMPAT) else {'nbt': {key: item}})
            tabs[tab['id']] = {'icon': icon}
    check(len(tabs) == len(choices), 'Missing tabs in ' + path)
    return dict(filter='tacz:default', tabs=tabs)


def gun_patch(data, spec, ids):
    check(data['ammo'] == 'tacz:' + spec['ammo'] and data['fire_mode'] == spec['modes'], spec['label'])
    stats = data['bullet']
    check(stats['bullet_amount'] == spec.get('pellets', 1), 'Projectile mismatch')
    bands = spec['falloff']
    check(bands[-1][0] == 'infinite' and all(v > 0 for _, v in bands), 'Missing damage band')
    check(all(bands[i][0] < bands[i+1][0] for i in range(len(bands)-2)), 'Range order')
    check(all(a[1] > b[1] for a, b in zip(bands, bands[1:])), 'Damage must fall with range')
    check(bands[0][1] * spec['head'] < 20, 'One-shot at full health')
    extra = dict(armor_ignore=0, head_shot_multiplier=spec['head'],
                 damage_adjust=[dict(distance=d, damage=v) for d, v in bands])
    bullet = dict(damage=bands[0][1], extra_damage=extra, pierce=min(1, stats['pierce']))
    if 'knockback' in spec:
        bullet['knockback'] = spec['knockback']
    changes = dict(rpm=spec['rpm'], bullet=bullet,
                   allow_attachment_types=[k for k in data['allow_attachment_types'] if k in ids])
    if 'burst' in spec:
        check(data['burst_data']['count'] == 3 and 'burst' in spec['modes'], 'Unexpected burst profile')
        changes['burst_data'] = dict(bpm=spec['burst'][0], min_interval=spec['burst'][1])
    if 'semi' in data.get('fire_mode_adjust', {}):
        changes['fire_mode_adjust'] = {'semi': {'head_shot_multiplier': 0}}
    if 'spread' in spec:
        changes['inaccuracy'] = dict(zip(['stand','move','sneak','aim'], spec['spread'], strict=True))
    for k, field in [('weight','weight'), ('aim','aim_time')]:
        if k in spec:
            changes[field] = spec[k]
    return changes


def check_audio(z, name, patches):
    """Keep local sound resources and timings. Drop stale authoring cues, not working TaCZ events."""
    display = 'assets/tacz/display/guns/' + name + '_display.json'
    view = read_pack(z, display)
    path = 'assets/tacz/animations/' + view['animation'].split(':')[1] + '.animation.json'
    clips = read_pack(z, path)['animations']

    def exists(sound):
        return (sound.startswith('tacz:') and
                GUNPACK + 'assets/tacz/tacz_sounds/' + sound[5:] + '.ogg' in z.NameToInfo)

    for action, sound in view['sounds'].items():
        if exists(sound):
            continue
        # MP5 and AKM reload/inspect are authored as multiple timed Foley cues.
        check(name in ('hk_mp5a5', 'ak47') and clips[action].get('sound_effects') and
              all(exists(v['effect']) for v in clips[action]['sound_effects'].values()), sound)
        patches.setdefault(display, {'sounds': {}})['sounds'][action] = None

    for action, clip in clips.items():
        changes = {}
        for at, cue in clip.get('sound_effects', {}).items():
            if exists(cue['effect']):
                continue
            if cue['effect'] == 'tacz:m1014/cloth_move_3':
                changes[at] = dict(effect='tacz:m1014/cloth_move_1')
            elif cue['effect'] == 'ak47_drum_reload_twist':
                changes[at] = dict(effect='tacz:rpk/rpk_reload_tactical_start')
            else:
                # TaCZ also plays the gun display track for these actions. Adding
                # a second copy to the keyframe would double its draw or shot.
                check(exists(view['sounds'].get(action, '')) or
                      (name == 'rpk' and cue['effect'] == 'ak47_drum_reload_end' and
                       any(v['effect'] == 'tacz:rpk/rpk_reload_tactical_end'
                           for v in clip['sound_effects'].values())), cue['effect'])
                changes[at] = None
        if changes:
            for change in changes.values():
                check(change is None or exists(change['effect']), 'Replacement sound')
            patches.setdefault(path, {'animations': {}})['animations'][action] = {'sound_effects': changes}


def rules(jar):
    check(jar.name == TA and sha(jar) == DIGEST, 'Use the unmodified TaCZ from FROST WAR 0.9.16')
    spec = json.loads((HERE/'balance.json').read_text('utf-8'))
    guns = spec['guns']
    ammo = spec['ammo_batches']
    check(set(guns) == MODELS, 'Expected exactly the 12 approved models')
    check(set(spec['refit_camera']) == MODELS, 'Missing inspection camera')
    check(set(ammo) == {s['ammo'] for s in guns.values()} and len(ammo) == 5, 'Calibres')
    parts = {i for s in guns.values() for i in s['kit'] + s['options']}
    check(len(parts) == 20 and set(spec['adjust_attachments']) <= parts, 'Accessory selection')
    recipes = {cat + '/' + i for cat, entries in [('gun', guns), ('ammo', ammo), ('attachments', parts)] for i in entries}
    patches = {}
    builtin = set()
    with zipfile.ZipFile(jar) as z:
        def resolve(tag, seen=()):
            check(tag not in seen, 'Cyclic tag ' + tag)
            values = set()
            for item in read_pack(z, 'data/tacz/tacz_tags/attachments/' + tag + '.json'):
                if item.startswith('#tacz:'):
                    values.update(resolve(item[6:], (*seen, tag)))
                else:
                    values.add(item.removeprefix('tacz:'))
            return values

        def attachment_type(i):
            return read_pack(z, 'data/tacz/index/attachments/' + i + '.json')['type']

        for name, cfg in guns.items():
            check_audio(z, name, patches)
            display = read_pack(z, 'assets/tacz/display/guns/' + name + '_display.json')
            geo = 'assets/tacz/geo_models/' + display['model'].removeprefix('tacz:') + '.json'
            camera = spec['refit_camera'][name]
            check(geo not in patches and len(camera)==3 and camera[0]>0, 'Invalid inspection camera')
            patches[geo] = dict(refit_camera=camera)
            # The stock pack supplies M4A1 with an extra stock_m4ss. It is not in this
            # profile. Without that field TaCZ uses the factory virtual stock like the other rifles.
            recipe = REC + 'gun/' + name + '.json'
            extras = read_pack(z, recipe)['result'].get('attachments')
            if extras:
                check(name == 'm4a1' and extras == {'stock': 'tacz:stock_m4ss'}, 'Unknown pre-installed part')
                patches[recipe] = {'result': {'attachments': None}}
            path = 'data/tacz/data/guns/' + name + '_data.json'
            data = read_pack(z, path)
            own = {v.split(':')[1] for slot in data.get('builtin_attachments', {}).values()
                   for v in slot['attachments']}
            builtin.update(own)
            choices = cfg['kit'] + cfg['options']
            check(len(set(choices)) == len(choices), name + ' duplicate part')
            check(len({attachment_type(i) for i in cfg['kit']}) == len(cfg['kit']), name + ' slot collision')
            picks = set(choices) | own
            tag = 'allow_attachments/' + name
            check(picks <= resolve(tag), name + ' non-native attachment')
            types = {attachment_type(i) for i in picks}
            check(types <= set(data['allow_attachment_types']), name + ' invalid slot')
            patches['data/tacz/tacz_tags/attachments/' + tag + '.json'] = ['tacz:' + i for i in sorted(picks)]
            patches[path] = gun_patch(data, cfg, types)

        for name, edits in spec['adjust_attachments'].items():
            patches['data/tacz/data/attachments/' + name + '_data.json'] = edits
        for name, count in ammo.items():
            idx = read_pack(z, 'data/tacz/index/ammo/' + name + '.json')
            check(0 < count <= idx['stack_size'], name + ' batch exceeds one stack')
            patches[REC + 'ammo/' + name + '.json'] = {'result': {'count': count}}
        patches['data/tacz/recipe_filters/default.json'] = dict(
            whitelist=['tacz:' + r for r in sorted(recipes)], blacklist=[])
        ids = {'guns': set(guns), 'ammo': set(ammo), 'attachments': parts | builtin, 'slot_adapters': set()}

        def keep(path):
            q = path.removeprefix(COMPAT)
            if not q.startswith('data/tacz/'):
                return True
            q = q[len('data/tacz/'):]
            if q.startswith(('advancements/', 'advancement/', 'recipes/', 'tacz_loot_injectors/')):
                return False
            if q.startswith('tacz_tags/attachments/'):
                return path in patches
            if q.startswith('recipe/'):
                return path.startswith(REC) and q[7:-5] in recipes
            if q.startswith('data/blocks/'):
                patches[path] = station_patch(z, path)
            for category, allowed in ids.items():
                if q.startswith(('data/' + category + '/', 'index/' + category + '/')):
                    return Path(path).stem.removesuffix('_data') in allowed
            return True

        files = sorted(n[len(GUNPACK):] for n in z.namelist()
                       if n.startswith(GUNPACK) and not n.endswith('/') and keep(n[len(GUNPACK):]))
        check(set(patches) <= set(files), 'Missing original ' + str(set(patches) - set(files)))
        check({k[len(REC):-5] for k in files if k.startswith(REC)} == recipes, 'Missing recipe')
        for category, allowed in ids.items():
            found = {Path(k).stem for k in files if k.startswith('data/tacz/index/' + category + '/')}
            check(found == allowed, 'Registry mismatch ' + category)
        for k in recipes:
            result = read_pack(z, REC + k + '.json')['result']
            check(result['id'] == 'tacz:' + k.split('/')[1], 'Recipe gives wrong item ' + k)
    return {'version': 8, 'jar': TA, 'sha256': DIGEST, 'keep': files, 'patches': patches}


def build(atlas, mods, libraries, out):
    check(atlas.resolve() != out.resolve(), 'Specify a clean output file')
    check(not out.exists(), 'Refusing to overwrite ' + str(out))
    jar = mods/TA
    settings = rules(jar)
    libs = [libraries/'com/google/code/gson/gson/2.10.1/gson-2.10.1.jar',
            libraries/'net/neoforged/fancymodloader/loader/4.0.45/loader-4.0.45.jar']
    check(all(i.is_file() for i in libs), 'Expected NeoForge 21.1.268 server libraries')
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out.parent) as tmp, zipfile.ZipFile(atlas) as src:
        tmp = Path(tmp)
        cp = os.pathsep.join(map(str, [tmp, *libs]))
        check('northatlas/mixin/CombatLoader.class' in src.namelist() and
              'CombatLoader' in json.loads(src.read('frostwar-skills.mixins.json'))['mixins'], 'Missing Atlas loader')
        subprocess.run(['javac', '-proc:none', '--release', '21', '-encoding', 'UTF-8', '-cp', cp,
                        '-d', tmp, HERE/'CombatPack.java', HERE/'Index.java'], check=True)
        index = tmp/'combat.json'
        index.write_bytes(encode(settings))
        subprocess.run(['java', '-cp', cp, 'northatlas.Index', index, jar, tmp/'prepared'], check=True)
        overlay = {'northatlas/CombatPack.class': (tmp/'northatlas/CombatPack.class').read_bytes(),
                   'northatlas/combat.json': index.read_bytes()}
        for data in sorted((HERE/'res').rglob('*.json')):
            overlay[data.relative_to(HERE/'res').as_posix()] = data.read_bytes()
        dest = tmp/'FrostNorthernAtlas.jar'
        with zipfile.ZipFile(dest, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=8) as target:
            for entry in src.infolist():
                if entry.filename not in overlay:
                    target.writestr(copy(entry), src.read(entry))
            for k, v in overlay.items():
                target.writestr(zipfile.ZipInfo(k, (2026, 12, 29, 0, 0, 0)), v, compress_type=zipfile.ZIP_DEFLATED)
        with zipfile.ZipFile(dest) as built:
            check(built.testzip() is None, 'Invalid output')
            check(all(built.read(k) == src.read(k) for k in src.namelist() if k not in overlay), 'Unrelated changes')
        dest.replace(out)
    print('Arsenal R8:', len(settings['keep']), 'TaCZ files, Atlas SHA-256', sha(out))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('atlas','mods','libraries','out'):
        parser.add_argument(key, type=Path)
    build(**vars(parser.parse_args()))
