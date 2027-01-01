"""Read-only, offline checks for pristine 1.0.3 -> 1.0.4 server worlds.

Python 3.11+, nbtlib 2.x and NumPy. Both arguments point to the directory
containing level.dat, before the first launch. Optional --routes compares the
frozen courses and signs with a local survey directory. No output files.
This checks format, continuity and conservation. It does not replace checking
individual build cells against the approved plans, or playing the map.
"""
import argparse
from collections import Counter
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import struct
import zlib

import nbtlib
import numpy as np

MOUNTS = 'fw_print_mount.properties'
SITES = 'frost-market-sites/live.nbt'
DESIGN = {'grinch': 'north-grove', 'yeti': 'north1', 'crow': 'north-archive',
          'walrus': 'north1', 'beaver': 'north-hoist', 'sable': 'north-loom'}
ROADS = {'route': 'square', 'north': 'pine', 'east': 'harbor', 'meadow': 'mine'}
HOUSES = {'green_merchant': 'grinch', 'walrus_fisherman': 'walrus', 'yeti_banschik': 'yeti',
          'sable_tailor': 'sable', 'beaver_miner': 'beaver', 'beaver_prop': 'beaver',
          'crow_hoarder': 'crow', 'crow_counter': 'crow'}


class Problem(Exception):
    pass


def check(condition, message):
    if not condition:
        raise Problem(message)


def files(root):
    result = {}
    for p in root.rglob('*'):
        check(not p.is_symlink(), 'Unexpected link')
        if p.is_file():
            with p.open('rb') as f:
                result[p.relative_to(root).as_posix()] = hashlib.file_digest(f, 'sha256').digest()
    check({'level.dat', MOUNTS, SITES} <= result.keys(), 'Incomplete world')
    check('Player' not in nbtlib.load(root / 'level.dat')['Data']
          and not any(p.startswith('playerdata/') for p in result), 'Player data in save')
    return result


def entries(path):
    # The reference save includes empty entity containers.
    if path.stat().st_size == 0:
        return {}
    rx, rz = map(int, path.stem.split('.')[1:])
    result = {}
    with path.open('rb') as f:
        locations = struct.unpack('>1024I', f.read(4096))
        timestamps = struct.unpack('>1024I', f.read(4096))
        seen = {0, 1}
        for i, pointer in enumerate(locations):
            if not pointer:
                continue
            offset, count = pointer >> 8, pointer & 255
            pages = range(offset, offset + count)
            check(seen.isdisjoint(pages), 'Overlapping region records')
            seen.update(pages)
            f.seek(offset * 4096)
            size = int.from_bytes(f.read(4), 'big')
            check(0 < size <= count * 4096 - 4, 'Malformed region record')
            payload = f.read(size)
            check(len(payload) == size, 'Truncated region record')
            result[rx * 32 + i % 32, rz * 32 + i // 32] = timestamps[i], payload
    return result


def decode(raw):
    stream = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[raw[0]](raw[1:])
    return nbtlib.File.parse(io.BytesIO(stream))


def tag_bytes(item):
    out = io.BytesIO()
    item.write(out)
    return out.getvalue()


def point(v):
    v = int(v)
    return v >> 38, (v + 2048) % 4096 - 2048, ((v >> 12) + 2**25) % 2**26 - 2**25


def sites(base, world, routes):
    before, after = (nbtlib.load(root / SITES) for root in (base, world))
    for k in ('boardOrigin', 'world', 'format'):
        check(tag_bytes(before[k]) == tag_bytes(after[k]), 'Placement registry mismatch')
    key = nbtlib.load(world / 'frost-market-map.nbt')
    check(tag_bytes(after['world']) == tag_bytes(key['world']), 'Wrong registry owner')
    frames = after['sites']
    check(set(frames) == set(HOUSES.values()) | {'foma.' + k for k in ROADS}, 'Wrong site list')
    for k, row in frames.items():
        check(row['id'] == k and row['dimension'] == 'minecraft:overworld'
              and 0 < row['revision'] <= after['edition'], 'Wrong frame')
    plots, owned = {}, set()
    for k in set(HOUSES.values()):
        row = frames[k]
        check(row['design'] == DESIGN[k], 'Wrong building variant ' + k)
        area = [point(i['pos']) for i in row['owned']]
        check(row['mode'] == 'build' and area and len(set(area)) == len(area)
              and owned.isdisjoint(area), 'Invalid or overlapping plots')
        owned.update(area)
        plots[k] = np.min(area, axis=0), np.max(area, axis=0) + 1
    stops, count = [], 0
    for name, plan in ROADS.items():
        row = frames['foma.' + name]
        check(row['mode'] == 'route' and row['design'] == 'file-' + plan and row['yaw'] == 0,
              'Road frame mismatch')
        data = bytes(row['course'])
        if routes:
            check(data == (routes / (plan + '.csv')).read_bytes(), 'Frozen course differs')
        v = np.loadtxt(io.BytesIO(data), delimiter=',')
        check(v.shape[1] == 6 and np.isfinite(v).all(), 'Invalid samples')
        count += len(v)
        marker = np.flatnonzero(v[:, 5])
        check(marker.size == 2 and marker[0] == 0 and list(v[marker, 5]) == [1, 2],
              'Invalid stop sequence')
        xyz = v[:, 1:4] + point(row['anchor'])
        arc = np.diff(v[:, 0])
        step = np.linalg.norm(np.diff(xyz, axis=0), axis=1)
        turn = np.abs((np.diff(v[:, 4], append=v[0, 4]) + 180) % 360 - 180)
        check(abs(v[0, 0]) < .001 and arc.min() > 0 and step.max() < .25 and turn.max() < 5
              and np.max(np.abs(arc - step)) < .001 and math.dist(xyz[0], xyz[-1]) < .001,
              'Discontinuous route')
        a, b = [(tuple(xyz[i]), v[i, 4] % 360) for i in marker]
        if not stops:
            stops.append(a)
        check(stops[-1] == a, 'Route junction mismatch')
        stops.append(b)
    check(len(set(p for p, _ in stops)) == 5, 'Duplicate stops')
    return plots, [p for p, _ in stops], count, len(owned)


def index(root):
    result = {}
    for path in (root / 'entities').glob('*.mca'):
        for loc, (_, raw) in entries(path).items():
            record = decode(raw)
            check(tuple(record['Position']) == loc, 'Wrong entity record')
            for e in record['Entities']:
                key = tuple(e['UUID'])
                check(key not in result and e['id'] != 'minecraft:player', 'Duplicate or player')
                check(tuple(math.floor(e['Pos'][i]) // 16 for i in (0, 2)) == loc,
                      'Entity outside its chunk')
                result[key] = e
    return result


def entities(base, world, plots):
    old, new = index(base), index(world)
    check(old.keys() == new.keys(), 'Entity roster changed')
    mounts, moved, actors = {}, 0, Counter()
    for line in (world / MOUNTS).read_text('utf-8-sig').splitlines():
        if line.strip() and not line.startswith(('#', '!')):
            name, value = line.split('=', 1)
            check(name not in mounts, 'Duplicate mount')
            mounts[name] = value.replace(',', ' ').split()
    check(len(mounts) == 14, 'Print count changed')
    for key, e in new.items():
        prev = old[key]
        changed = {k for k in e.keys() | prev.keys()
                   if k not in e or k not in prev or tag_bytes(e[k]) != tag_bytes(prev[k])}
        actor = e['id'].removeprefix('luckygroundwork:')
        if e['id'] == 'minecraft:painting':
            name = e['variant'].split(':')[-1]
            tile = [str(int(e['Tile' + k])) for k in 'XYZ']
            face = ('south', 'west', 'north', 'east')[int(e['facing'])]
            check('fw_print_' + name in e['Tags']
                  and mounts.pop(name) == [r'minecraft\:overworld', *tile, face],
                  'Print does not match mount')
            moved += 'Pos' in changed
            changed -= {'Pos', 'Rotation', 'TileX', 'TileY', 'TileZ', 'facing'}
        elif e['id'].startswith('luckygroundwork:') and actor in HOUSES:
            low, high = plots[HOUSES[actor]]
            check('Pos' in changed and np.all(low <= e['Pos']) and np.all(e['Pos'] < high),
                  'Actor outside its plot')
            actors[actor] += 1
            changed -= {'Pos', 'Rotation'}
        check(not changed, 'Unexpected entity or tag change')
    check(not mounts and moved == 10 and actors == Counter([*HOUSES, 'beaver_prop']),
          'Missing actor or mount')
    return len(new)


def inspect_chunk(loc, a, b):
    check((b['xPos'], b['zPos']) == loc and b['Status'] == 'minecraft:full', 'Wrong chunk')
    for key in ('InhabitedTime', 'LastUpdate', 'DataVersion'):
        check(b[key] == a[key], 'Chunk clock or version changed')
    if a['Status'] == 'minecraft:full':
        check(tag_bytes(a['structures']) == tag_bytes(b['structures']), 'Structures changed')
    # structure_starts still has placeholder plains before vanilla generates biomes.
    if a['Status'] != 'minecraft:structure_starts':
        def biomes(chunk):
            return {i['Y']: tag_bytes(i['biomes']) for i in chunk['sections'] if 'biomes' in i}
        check(biomes(a) == biomes(b), 'Existing biomes changed')
    return a['Status'] != 'minecraft:full'


def terrain(base, world, changed, stops, routes):
    chunks, promoted, meetings, bells, signs = 0, 0, set(), set(), {}
    for path in sorted(changed - {SITES, MOUNTS}):
        kind = path.partition('/')[0]
        check(kind in {'region', 'entities', 'poi'} and path.endswith('.mca'),
              'File outside release scope changed')
        before, after = entries(base / path), entries(world / path)
        check(before.keys() <= after.keys(), 'Missing chunk record')
        for loc, (stamp, payload) in after.items():
            previous, old = before.get(loc, (stamp, None))
            check(stamp == previous, 'Changed chunk timestamp')
            if kind == 'entities' or payload == old:
                continue
            b = decode(payload)
            if kind == 'poi':
                for section in b['Sections'].values():
                    for rec in section['Records']:
                        if rec['type'] == 'minecraft:meeting':
                            p = tuple(rec['pos'])
                            check(p not in meetings and rec['free_tickets'] == 32, 'Wrong POI')
                            meetings.add(p)
                continue
            check(old is not None, 'Added terrain chunk')
            promoted += inspect_chunk(loc, decode(old), b)
            chunks += 1
            for device in b['block_entities']:
                p = tuple(int(device[k]) for k in 'xyz')
                if device['id'] == 'minecraft:sign':
                    side = device['front_text']
                    vals = [json.loads(v) for v in side['messages']]
                    signs[p] = [v if isinstance(v, str) else v['text'] for v in vals] + [
                        bool(side.get('has_glowing_text'))]
                elif device['id'] == 'minecraft:bell':
                    bells.add(p)
    check(len(bells) == 5 and meetings == bells, 'Stop POI mismatch')
    check(len(signs) == 18, 'Missing signs')
    for group in (signs, bells):
        distances = np.linalg.norm(np.array(stops)[:, None] - np.array(list(group)) - .5, axis=2)
        check(distances.min(axis=1).max() < 7 and len(set(distances.argmin(axis=1))) == 5,
              'Stop marker missing')
    if routes:
        source = json.loads((routes / 'stop-signs.json').read_text('utf-8-sig'))
        origin = tuple(math.floor(n) for n in stops[0])
        expected = {tuple(x + d for x, d in zip(origin, v[:3])): v[4:] for v in source}
        check(expected == signs, 'Sign content changed')
    return chunks, promoted


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', required=True, type=Path)
    parser.add_argument('--world', required=True, type=Path)
    parser.add_argument('--routes', type=Path)
    args = parser.parse_args()
    base, world = args.base, args.world
    original, installed = files(base), files(world)
    check(original.keys() == installed.keys(), 'Unexpected or missing save files')
    changed = {p for p in original if original[p] != installed[p]}
    check({MOUNTS, SITES} <= changed, 'Expected relocated sites and prints')
    plots, stops, samples, owned = sites(base, world, args.routes)
    count = entities(base, world, plots)
    chunks, promoted = terrain(base, world, changed, stops, args.routes)
    print(f'OK files={len(original)} changed={len(changed)} chunks={chunks} promoted={promoted} '
          f'entities={count} owned={owned} stops={len(stops)} samples={samples}')


if __name__ == '__main__':
    try:
        main()
    except Exception as exc:
        # Keep paths, personal data and map locations out of logs.
        detail = str(exc) if isinstance(exc, Problem) else type(exc).__name__
        raise SystemExit(f'FAILED: {detail}') from None
