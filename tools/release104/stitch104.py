#!/usr/bin/env python3
"""Overlay reviewed edits on a pristine Minecraft Java 1.21.1 overworld.

Run on stopped copies with Python 3.11+ and nbtlib 2.0.4. The base is the only
source for clocks, progression, inventories and unrelated entities. A witness is
a separate clean copy where Minecraft has completed terrain generation. The donor
was built on the same map with the actual mods. No world is edited in place.

--cells accepts JSON arrays of [x, y, z, fromState, toState], in order. With
--sites give the six checked plots as "id x0 y0 z0 x1 y1 z1" (inclusive).
Site edits are the intersection of those boxes and the actual market journal.
Use --after for exact changes made after placing the buildings. --paintings
takes the expected number of moved variants. --routes moves only the public
route records and can be used in a later pass on top of the clean house result.

Use --remount --paintings 3 for the reviewed print corrections only. Supply
--mounts JSON to additionally require each proposed [x, y, z, direction].
This mode takes no terrain witness. All transforms come from the stopped
native donor, never from the proposal. The site registry must be byte-identical.
"""
from __future__ import annotations

import argparse
from collections import Counter, defaultdict
from copy import deepcopy
from dataclasses import dataclass
from functools import lru_cache
import gzip
import io
import json
import math
import os
from pathlib import Path
import re
import shutil
import stat
import struct
import tempfile
import zlib
import zipfile

import nbtlib as nbt
from nbtlib import tag


SECTOR = 4096
MIN_Y, MAX_Y = -64, 319
AIR = 'minecraft:air'
VERSION = 3955
LIVE = 'frost-market-sites/live.nbt'
MAP_ID = 'frost-market-map.nbt'
FRAMES = 'fw_print_mount.properties'
REMOUNTS = frozenset({'shirt', 'creeper', 'truce'})
HOUSES = dict(grinch='north-grove', beaver='north-hoist', sable='north-loom',
              crow='north-archive', yeti='north1', walrus='north1')
ROLES = dict(green_merchant='grinch', beaver_miner='beaver', beaver_prop='beaver',
             sable_tailor='sable', crow_counter='crow', crow_hoarder='crow',
             yeti_banschik='yeti', walrus_fisherman='walrus')
Pos = tuple[int, int, int]
Chunk = tuple[int, int]


def check(value, *details):
    if not value:
        raise ValueError(' '.join(map(str, details)))


def body(obj):
    stream = io.BytesIO()
    obj.write(stream)
    return stream.getvalue()


def encode(chunk):
    payload = zlib.compress(body(chunk), 6)
    return struct.pack('>IB', len(payload) + 1, 2) + payload


def decode(raw):
    codec = raw[4]
    check(codec in (1, 2, 3), 'Unsupported region codec or external chunk', codec)
    payload = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec](raw[5:])
    obj = nbt.File.parse(io.BytesIO(payload))
    check(int(obj['DataVersion']) == VERSION, 'Wrong data version')
    check(body(obj) == payload, 'NBT round-trip mismatch, refusing to reserialize')
    return obj


def point_chunk(pos: Pos) -> Chunk:
    return pos[0] // 16, pos[2] // 16


def unpack_pos(value) -> Pos:
    n = int(value)
    y, z = n & 4095, (n >> 12) & 0x3ffffff
    return n >> 38, y - 4096 if y >= 2048 else y, z - (1 << 26) if z >= (1 << 25) else z


def region_key(kind, chunk):
    x, z = chunk
    return f'{kind}/r.{x//32}.{z//32}.mca', x % 32 + 32 * (z % 32)


@lru_cache(maxsize=512)
def directory(path):
    if not path.exists():
        return {}
    size = path.stat().st_size
    if not size and path.parent.name in {'entities', 'poi'}:
        return {}
    check(size >= 2 * SECTOR and size % SECTOR == 0, 'Invalid MCA', path.name)
    with path.open('rb') as f:
        header = f.read(2 * SECTOR)
    used = {0, 1}
    records = {}
    for i, (entry,) in enumerate(struct.iter_unpack('>I', header[:SECTOR])):
        if not entry:
            continue
        off, count = entry >> 8, entry & 255
        check(count and (off + count) * SECTOR <= size, 'Bad MCA index', path.name, i)
        ids = range(off, off + count)
        check(used.isdisjoint(ids), 'Overlapping MCA records', path.name, i)
        used.update(ids)
        stamp = header[SECTOR + 4*i:SECTOR + 4*i + 4]
        records[i] = off * SECTOR, count * SECTOR, stamp
    return records


def raw_record(source, record):
    off, capacity, _ = record
    source.seek(off)
    length = source.read(4)
    size = int.from_bytes(length, 'big')
    check(1 < size <= capacity - 4, 'Invalid MCA record', source.name, off)
    data = source.read(size)
    check(len(data) == size, 'Truncated MCA record')
    return length + data


def read(world, kind, chunk):
    key, slot = region_key(kind, chunk)
    path = world / key
    record = directory(path).get(slot)
    if not record:
        return None
    with path.open('rb') as f:
        obj = decode(raw_record(f, record))
    if kind == 'region':
        check((int(obj['xPos']), int(obj['zPos'])) == chunk, 'Misplaced chunk', chunk)
    elif kind == 'entities':
        check(tuple(obj['Position']) == chunk, 'Misplaced entity list', chunk)
    return obj


class Patch:
    """Only keep modified records in memory. All other compressed payloads stay identical."""

    def __init__(self, base):
        self.base = base
        self.edits = defaultdict(dict)
        self.files = {}
        self.stats = Counter()
        self.entity_proof = None

    def put(self, kind, chunk, obj):
        key, slot = region_key(kind, chunk)
        check(slot not in self.edits[key], 'Chunk edited twice', key, slot)
        data = encode(obj)
        check(body(decode(data)) == body(obj), 'Invalid encoded chunk', key, slot)
        if self.entity_proof is not None:
            rec = directory(self.base / key).get(slot)
            check(kind == 'entities' and rec and len(data) <= rec[1],
                  'A remount would require a new or larger entity sector')
        self.edits[key][slot] = data
        self.stats['chunks_' + kind] += 1

    def emit(self, out, delta):
        if not delta:
            shutil.copytree(self.base, out)
        else:
            out.mkdir()
        for key, changed in sorted(self.edits.items()):
            src, dst = self.base / key, out / key
            old = directory(src)
            if self.entity_proof is not None:
                # The reviewed mounts fit existing entity slots. Keep every other
                # sector, index entry, timestamp and padding byte of the base.
                check(key.startswith('entities/') and changed.keys() <= old.keys(),
                      'A remount would require a new entity chunk')
                if delta:
                    dst.parent.mkdir(exist_ok=True, parents=True)
                    shutil.copyfile(src, dst)
                with dst.open('r+b') as f:
                    for slot, data in changed.items():
                        off, capacity, _ = old[slot]
                        check(len(data) <= capacity, 'A remount would require a larger sector')
                        f.seek(off)
                        f.write(data.ljust(capacity, b'\0'))
                        check(raw_record(f, old[slot]) == data, 'Remounted record mismatch')
                continue
            records = {}
            if old:
                with src.open('rb') as f:
                    for slot, rec in old.items():
                        records[slot] = raw_record(f, rec)
            records.update(changed)
            dst.parent.mkdir(exist_ok=True, parents=True)
            with dst.open('wb') as f:
                header = bytearray(SECTOR * 2)
                f.write(header)
                for i, data in sorted(records.items()):
                    off, count = f.tell() // SECTOR, math.ceil(len(data) / SECTOR)
                    check(off < (1 << 24) and count <= 255, 'MCA overflow', key, i)
                    struct.pack_into('>I', header, 4*i, off * 256 + count)
                    if i in old:
                        header[SECTOR + 4*i:SECTOR + 4*i + 4] = old[i][2]
                    f.write(data)
                    f.write(bytes(-len(data) % SECTOR))
                f.seek(0)
                f.write(header)
            fresh = directory(dst)
            check(fresh.keys() == records.keys(), 'MCA index mismatch')
            with dst.open('rb') as f:
                for slot, data in records.items():
                    check(raw_record(f, fresh[slot]) == data, 'MCA write mismatch', key, slot)
        for key, data in self.files.items():
            f = out / key
            f.parent.mkdir(exist_ok=True, parents=True)
            f.write_bytes(data)


def text(name, props):
    fields = ','.join(f'{k}={props[k]}' for k in sorted(props))
    return str(name) + ('[' + fields + ']' if fields else '')


def state(value):
    return text(value['Name'], value.get('Properties', {}))


@lru_cache(maxsize=8192)
def split(value):
    name, delim, rest = value.partition('[')
    check(re.fullmatch(r'[a-z0-9._-]+:[a-z0-9._/-]+', name), 'Invalid block id', name)
    props = {}
    if delim:
        check(rest.endswith(']'), 'Invalid block syntax', value)
        for pair in rest[:-1].split(','):
            key, eq, v = pair.partition('=')
            check(key and eq and v and key not in props, 'Invalid property', pair)
            props[key] = v
    return name, props


def block_tag(s):
    name, props = split(s)
    result = tag.Compound(Name=tag.String(name))
    if props:
        result['Properties'] = tag.Compound({k: tag.String(v) for k, v in props.items()})
    return result


def pack(values, bits):
    per = 64 // bits
    words = [0] * math.ceil(len(values) / per)
    for i, val in enumerate(values):
        check(0 <= val < (1 << bits), 'Invalid packed integer', val)
        words[i // per] |= val << ((i % per) * bits)
    return tag.LongArray([w if w < (1 << 63) else w - (1 << 64) for w in words])


def unpack(data, bits, size):
    per, mask = 64 // bits, (1 << bits) - 1
    check(len(data) == math.ceil(size / per), 'Wrong packed array length')
    words = list(map(int, data))
    return [(words[i // per] >> ((i % per) * bits)) & mask for i in range(size)]


def values(sec):
    if sec is None or 'block_states' not in sec:
        return [AIR] * 4096
    blocks = sec['block_states']
    palette = [state(record) for record in blocks['palette']]
    if len(palette) == 1:
        return palette * 4096
    bits = max(4, (len(palette) - 1).bit_length())
    return [palette[index] for index in unpack(blocks['data'], bits, 4096)]


def repack(states):
    ids = {s: i for i, s in enumerate(dict.fromkeys(states))}
    result = tag.Compound(palette=tag.List[tag.Compound]([block_tag(s) for s in ids]))
    if len(ids) > 1:
        result['data'] = pack([ids[v] for v in states], max(4, (len(ids) - 1).bit_length()))
    check(values({'block_states': result}) == states, 'Block palette mismatch')
    return result


def xyz(entry):
    return tuple(int(entry[n]) for n in ('x', 'y', 'z'))


def local(p):
    x, y, z = p
    return (y % 16) * 256 + (z % 16) * 16 + (x % 16)


class Layers:
    def __init__(self, chunk):
        self.chunk = chunk
        self.sections = {int(s['Y']): s for s in chunk['sections']}
        self.cache = {}

    def section(self, y):
        if y not in self.cache:
            self.cache[y] = values(self.sections.get(y))
        return self.cache[y]

    def at(self, point):
        return self.section(point[1] // 16)[local(point)]


def inside(point, box):
    return all(box[i] <= point[i] <= box[i+3] for i in range(3))


def bounds(path):
    boxes = {}
    if not path:
        return boxes
    for line in path.read_text('utf-8-sig').splitlines():
        row = line.partition('#')[0].split()
        if not row:
            continue
        key, *numbers = row
        b = tuple(map(int, numbers))
        check(key in HOUSES and key not in boxes and len(b) == 6, 'Invalid bounds line', key)
        check(MIN_Y <= b[1] <= b[4] <= MAX_Y and inside(b[:3], b), 'Inverted bounds', key)
        boxes[key] = b
    check(set(boxes) == set(HOUSES), 'Expected six approved bounds')
    return boxes


def same_before(left, right):
    """Allow only neutral differences in native ground cover between clean starts."""
    if left == right:
        return True
    a, props = split(left)
    b, current = split(right)
    cover = {'minecraft:' + k for k in ('air', 'short_grass', 'tall_grass', 'fern', 'large_fern')}
    if a in cover and b in cover:
        return True
    if a != b:
        return False
    if a.endswith('_leaves'):
        return {k for k in props.keys() | current.keys() if props.get(k) != current.get(k)} <= {'distance'}
    return False


@dataclass
class Edit:
    before: str
    after: str
    reason: str


class Plan:
    def __init__(self):
        self.by_chunk = defaultdict(dict)
        self.counts = Counter()

    def add(self, point, before, after, reason):
        check(len(point) == 3 and all(type(n) is int for n in point)
              and MIN_Y <= point[1] <= MAX_Y, 'Invalid position', point)
        before, after = text(*split(before)), text(*split(after))
        cells = self.by_chunk[point_chunk(point)]
        prior = cells.get(point)
        if prior:
            check(same_before(prior.after, before) or
                  (before, after) == (prior.before, prior.after),
                  'Broken edit sequence', point, prior, before, after)
        cells[point] = Edit(prior.before if prior else before, after, reason)
        self.counts[reason] += 1

    def files(self, paths):
        for path in paths:
            records = json.loads(path.read_text('utf-8-sig'))
            check(isinstance(records, list), 'Expected an array', path.name)
            for x, y, z, before, after in records:
                self.add((x, y, z), before, after, path.stem)

    def houses(self, root, boxes, live):
        saved = {}
        for role, design in HOUSES.items():
            entry = live['sites'][role]
            check(entry['id'] == role and entry['design'] == design and entry['mode'] == 'build'
                  and entry['dimension'] == 'minecraft:overworld'
                  and inside(unpack_pos(entry['anchor']), boxes[role]), 'Wrong site', role)
            x0, _, z0, x1, _, z1 = boxes[role]
            for cx in range(x0 // 16, x1 // 16 + 1):
                for cz in range(z0 // 16, z1 // 16 + 1):
                    # An entrance can occupy a chunk containing no changed template blocks.
                    self.by_chunk.setdefault((cx, cz), {})
            rev = int(entry['revision'])
            if rev not in saved:
                journal = nbt.load(root / 'frost-market-sites' / f'snapshot-{rev}.nbt')
                check(tuple(journal['world']) == tuple(live['world'])
                      and int(journal['to']['edition']) == rev, 'Wrong market journal', rev)
                saved[rev] = journal
            journal = saved[rev]
            prior = journal['to']['sites'][role]
            check(all(prior[k] == entry[k] for k in ('id', 'revision', 'design', 'yaw', 'anchor')),
                  'Wrong placement revision', role)
            for row in journal['changes'][role]:
                pos = unpack_pos(row['pos'])
                if inside(pos, boxes[role]):
                    self.add(pos, state(row['from']), state(row['to']), role)
                else:
                    # Removing a legacy site is authorized separately by the exact cell file.
                    check(pos in self.by_chunk.get(point_chunk(pos), {}),
                          'Missing exact legacy edit', role, pos)
                    self.counts['journal_outside_bounds'] += 1
            check(self.counts[role] > 0, 'No native placement records', role)


def check_world(root, world_id, seed):
    check(not root.is_symlink() and root.is_dir(), 'Missing world', root)
    check(not any((root / 'playerdata').glob('*.dat*')), 'Unexpected player state', root)
    check(not (root / 'frost-market-sites/pending.nbt').exists(), 'Unfinished site move', root)
    data = nbt.load(root / 'level.dat')['Data']
    check(int(data['DataVersion']) == VERSION and 'Player' not in data, 'Wrong world format')
    check(int(data['WorldGenSettings']['seed']) == seed, 'Different terrain seed')
    check(tuple(nbt.load(root / MAP_ID)['world']) == world_id, 'Different market world')


def identical(first, second):
    # Java's compound order is not stable between saves, but array and list order is.
    if type(first) is not type(second):
        return False
    if isinstance(first, tag.Compound):
        return first.keys() == second.keys() and all(identical(first[k], second[k]) for k in first)
    if isinstance(first, tag.List):
        return len(first) == len(second) and all(identical(a, b) for a, b in zip(first, second))
    return body(first) == body(second)


def registry(base, donor, patch, sites, routes):
    original = nbt.load(base / LIVE)
    live = nbt.load(donor / LIVE)
    for book, world in ((original, base), (live, donor)):
        check(tuple(book['world']) == tuple(nbt.load(world / MAP_ID)['world'])
              and int(book['format']) == 1, 'Wrong site registry')
    check(live['boardOrigin'] == original['boardOrigin'], 'Unexpected board origin')
    roles = set(original['sites']) | set(live['sites'])
    for role in roles:
        row = live['sites'].get(role)
        if (role in HOUSES and sites) or (role.startswith('foma.') and routes):
            if row:
                check(row['id'] == role and row['dimension'] == 'minecraft:overworld',
                      'Wrong frame', role)
                check(row['mode'] == 'off' or row['design'] != 'inlet', 'Ice crossing enabled')
            continue
        check(row is not None and role in original['sites']
              and identical(row, original['sites'][role]), 'Unapproved frame', role)
    check(int(live['edition']) >= int(original['edition']), 'Site registry rollback')
    patch.files[LIVE] = (donor / LIVE).read_bytes()
    return live


def full(obj):
    return obj is not None and str(obj.get('Status')) == 'minecraft:full'


def clean_chunk(base, witnesses, point):
    original = read(base, 'region', point)
    if full(original):
        return original, base
    key, slot = region_key('region', point)
    check((base / key).is_file(), 'Outside original map', point)
    for root in witnesses:
        result = read(root, 'region', point)
        if not full(result):
            continue
        check(not result.get('entities'), 'Nested entities in a completed chunk', point)
        # Promote only this native chunk. Keep playtime from the pristine map.
        for key in ('InhabitedTime', 'LastUpdate'):
            result[key] = deepcopy(original[key]) if original and key in original else tag.Long(0)
        return result, root
    raise ValueError(f'Native generation witness required at chunk {point}')


def invalidate_light(chunk):
    # Vanilla rebuilds the two layers from the final terrain during native loading.
    chunk.pop('isLightOn', None)
    for section in chunk['sections']:
        section.pop('BlockLight', None)
        section.pop('SkyLight', None)


def update_heights(dest, observed, terrain, delta, stats):
    """Use only native heights with an unchanged surface and clear space above it.

    A map that cannot be certified from either source is primed by vanilla from
    the resulting block states. Never transplant a donor height for an unrelated
    block column.
    """
    touched = {}
    for x, y, z in delta:
        i = (z % 16) * 16 + (x % 16)
        touched[i] = max(y, touched.get(i, MIN_Y))
    if not touched:
        return

    @lru_cache(maxsize=None)
    def highest_difference(column):
        for y in range(MAX_Y // 16, MIN_Y // 16 - 1, -1):
            a, b = terrain.section(y), observed.section(y)
            for j in range(15, -1, -1):
                index = column + j * 256
                if a[index] != b[index]:
                    return y * 16 + j
        return MIN_Y - 1

    maps = dest.get('Heightmaps', {})
    for kind in list(maps):
        other = observed.chunk.get('Heightmaps', {}).get(kind)
        initial = maps[kind]
        if len(initial) != 37 or other is None or len(other) != 37:
            del maps[kind]
            stats['prime_on_load'] += 1
            continue
        old, new = unpack(initial, 9, 256), unpack(other, 9, 256)
        for column, y in touched.items():
            if y < old[column] + MIN_Y - 1:
                continue
            if highest_difference(column) < new[column] + MIN_Y - 1 or (
                    not new[column] and highest_difference(column) < MIN_Y):
                old[column] = new[column]
            else:
                del maps[kind]
                stats['prime_on_load'] += 1
                break
        else:
            maps[kind] = pack(old, 9)


def check_empty(block, point):
    for key in ('Items', 'LootTable', 'Book', 'RecordItem', 'item', 'Bees', 'components'):
        check(not block.get(key), 'Nonempty device cannot be moved blindly', point, key)


def merge_devices(chunk, donor, edited, actual, stats):
    dest = []
    seen = set()
    for entry in chunk['block_entities']:
        p = xyz(entry)
        if p in edited:
            check_empty(entry, p)
            stats['block_entities_removed'] += 1
        else:
            dest.append(entry)
    for entry in donor['block_entities']:
        p = xyz(entry)
        if p not in edited:
            continue
        check(p not in seen and split(edited[p])[0] == split(actual.at(p))[0],
              'Mismatched block entity', p)
        check_empty(entry, p)
        seen.add(p)
        dest.append(entry)
        stats['block_entities_added'] += 1
    chunk['block_entities'] = tag.List[tag.Compound](dest)
    # No scheduled test ticks. Preserve unrelated timers and drop obsolete ones.
    for key in ('block_ticks', 'fluid_ticks'):
        if key in chunk:
            chunk[key] = tag.List[tag.Compound]([v for v in chunk[key] if xyz(v) not in edited])


def merge_poi(primary, donor, patch, point, edited, promote):
    original = read(patch.base, 'poi', point)
    source = read(primary, 'poi', point) if promote else original
    observed = read(donor, 'poi', point)
    obj = deepcopy(source) if source else nbt.File({
        'DataVersion': tag.Int(VERSION), 'Sections': tag.Compound()})
    sections = obj['Sections']
    before = body(obj)
    for level in sorted({p[1] // 16 for p in edited}):
        address = str(level)
        section = sections.get(address, {})
        native = observed['Sections'].get(address, {}) if observed else {}
        records = [r for r in section.get('Records', []) if tuple(map(int, r['pos'])) not in edited]
        added = set()
        for row in native.get('Records', []):
            pos = tuple(map(int, row['pos']))
            if pos not in edited:
                continue
            check(pos not in added and pos[1] // 16 == level and point_chunk(pos) == point,
                  'Bad POI position', pos)
            added.add(pos)
            records.append(row)
        if not section and not records:
            continue
        # The game validates the list against real block states on first load.
        sections[address] = tag.Compound(Valid=tag.Byte(0), Records=tag.List[tag.Compound](records))
    if (promote and source is not None and (original is None or body(original) != body(obj))) or (
            before != body(obj)):
        patch.put('poi', point, obj)


def final_state(edit, actual, point, stats):
    """Keep authored states; accept native connections and complete property subsets."""
    if edit.after == actual:
        return actual
    name, requested = split(edit.after)
    other, observed = split(actual)
    if name == other:
        diff = {k for k in requested if requested[k] != observed.get(k)}
        if diff <= {'north', 'south', 'west', 'east', 'up', 'shape'}:
            stats['native_connections'] += 1
            return actual
        if diff <= {'snowy', 'layers', 'distance', 'powered', 'open', 'lit'}:
            stats['ignored_transient_states'] += 1
            return edit.after
    if same_before(edit.after, actual) or {name, other} <= {'minecraft:snow', AIR}:
        stats['ignored_cover_changes'] += 1
        return edit.after
    raise ValueError(f'Unconfirmed result {edit.reason} at {point}: expected {edit.after}, got {actual}')


def terrain(patch, plan, witnesses, donor):
    halo = set()
    for c, cells in sorted(plan.by_chunk.items()):
        selected, root = clean_chunk(patch.base, witnesses, c)
        observed = read(donor, 'region', c)
        check(full(observed), 'Donor terrain not fully loaded', c)
        promoted = root != patch.base
        target, actual = Layers(selected), Layers(observed)
        changes = {}
        for point, edit in sorted(cells.items()):
            old = target.at(point)
            if old != edit.before:
                check(same_before(edit.before, old), 'Preimage mismatch', point,
                      'expected', edit.before, 'actual', old, edit.reason)
                patch.stats['ground_cover_variations'] += 1
            chosen = final_state(edit, actual.at(point), point, patch.stats)
            if old != chosen:
                target.section(point[1] // 16)[local(point)] = chosen
                changes[point] = chosen
                patch.stats['cells_' + edit.reason] += 1
        if not changes and not promoted:
            continue
        if promoted:
            patch.stats['native_generation'] += 1
        for y in sorted({p[1] // 16 for p in changes}):
            section = target.sections.get(y)
            check(section is not None, 'Missing complete biome section', c, y)
            section['block_states'] = repack(target.section(y))
        merge_devices(selected, observed, changes, actual, patch.stats)
        merge_poi(root, donor, patch, c, changes, promoted)
        update_heights(selected, actual, target, changes, patch.stats)
        invalidate_light(selected)
        patch.put('region', c, selected)
        patch.stats['changed_cells'] += len(changes)
        for x, _, z in changes:
            halo.update((cx, cz) for cx in range((x - 15) // 16, (x + 15) // 16 + 1)
                        for cz in range((z - 15) // 16, (z + 15) // 16 + 1))
    # No generation or cell changes in adjacent chunks. Only discard affected light caches.
    for c in sorted(halo):
        key, slot = region_key('region', c)
        if slot in patch.edits.get(key, {}):
            continue
        obj = read(patch.base, 'region', c)
        if not full(obj):
            continue
        if 'isLightOn' not in obj and not any('BlockLight' in s or 'SkyLight' in s for s in obj['sections']):
            continue
        invalidate_light(obj)
        patch.put('region', c, obj)
        patch.stats['light_only'] += 1


def entity_key(e):
    name = str(e['id'])
    if name == 'minecraft:painting':
        return 'picture', str(e['variant']).split(':')[-1]
    if name.startswith('luckygroundwork:') and name.split(':')[-1] in ROLES:
        role = name.split(':')[-1]
        return role, int(e['form']) if role == 'beaver_prop' else 0
    return None


def entity_index(root, proof=None):
    selected, identities = {}, set()

    def scan(e, c, child):
        check(e['id'] != 'minecraft:player', 'Player stored in entity region')
        uid = tuple(e['UUID'])
        if proof is not None:
            check(uid not in identities, 'Duplicate entity UUID')
            # Serializing each root also covers its full passenger tree.
            if not child:
                proof[uid] = (c, body(e))
        key = entity_key(e)
        if key:
            check(not child and not e.get('Passengers'), 'Mounted merchant or painting', key)
            check(key not in selected and uid not in identities, 'Duplicate merchant or painting', key)
            selected[key] = (c, e)
        identities.add(uid)
        for nested in e.get('Passengers', []):
            scan(nested, c, True)

    for path in sorted((root / 'entities').glob('r.*.*.mca')):
        a, b = map(int, path.stem.split('.')[1:])
        for slot in directory(path):
            c = a*32 + slot % 32, b*32 + slot // 32
            record = read(root, 'entities', c)
            for e in record['Entities']:
                scan(e, c, False)
    return selected


def mount_rows(root):
    records = {}
    for raw in (root / FRAMES).read_text('utf-8-sig').splitlines():
        if not raw.strip() or raw.startswith('#'):
            continue
        name, sep, values = raw.partition('=')
        check(sep and name not in records, 'Duplicate mount')
        dim, x, y, z, direction = values.replace('\\:', ':').replace(',', ' ').split()
        check(dim == 'minecraft:overworld', 'Invalid painting dimension')
        records[name] = (int(x), int(y), int(z), direction)
    return records


def remount_registry(base, donor, moved, plan):
    """Keep the original file order, comments and line endings, including its timestamp."""
    check(set(moved) == REMOUNTS, 'Wrong set of remounted variants')
    if plan:
        targets = json.loads(plan.read_text('utf-8-sig'))
        check(targets == {name: list(mount) for name, mount in moved.items()},
              'Native remounts differ from the approved proposal')
    source = (donor / FRAMES).read_bytes()
    lines = {row.partition(b'=')[0]: row for row in source.splitlines() if b'=' in row}
    pending = {name.encode('ascii') for name in moved}
    out = bytearray()
    for row in (base / FRAMES).read_bytes().splitlines(keepends=True):
        key = row.partition(b'=')[0]
        if key in pending:
            pending.remove(key)
            tail = row[len(row.rstrip(b'\r\n')):]
            row = lines[key] + tail
        out.extend(row)
    check(not pending, 'Missing print registry line')
    return bytes(out)


def verify_mount(e, name, mount, variant):
    directions = {'south': (0, 1), 'west': (-1, 0), 'north': (0, -1), 'east': (1, 0)}
    x, y, z, facing = mount
    dx, dz = directions[facing]
    check(str(e['variant']) == variant['asset_id'] and 'fw_print_' + name in e.get('Tags', ()),
          'Wrong painting variant or missing original tag')
    check((x, y, z) == tuple(int(e['Tile' + key]) for key in 'XYZ')
          and tuple(directions).index(facing) == int(e['facing']), 'Painting registry mismatch')
    across = 0.5 if variant['width'] % 2 == 0 else 0
    up = 0.5 if variant['height'] % 2 == 0 else 0
    center = x + 0.5 + dz*across - dx*0.46875, y + 0.5 + up, z + 0.5 - dx*across - dz*0.46875
    check(math.dist(e['Pos'], center) < 0.001, 'Unexpected painting position')


def move_entities(patch, donor, boxes, paintings, *, remount=False, mounts=None):
    if remount:
        patch.entity_proof = {}
    original, built = entity_index(patch.base, patch.entity_proof), entity_index(donor)
    expected = {(k, 0) for k in ROLES} | {('beaver_prop', 1)}
    if paintings is not None:
        previous, current = mount_rows(patch.base), mount_rows(donor)
        with zipfile.ZipFile(patch.base / 'datapacks/FW_Print_Data.zip') as archive:
            variants = {Path(p).stem: json.loads(archive.read(p)) for p in archive.namelist()
                        if p.endswith('.json') and '/painting_variant/' in p}
        check(previous.keys() == current.keys() == variants.keys() and len(current) == 14,
              'Unexpected painting registry')
        moved = {k: v for k, v in current.items() if v != previous[k]}
        check(len(moved) == paintings, 'Wrong moved painting count')
        expected |= {('picture', k) for k in current}
        check(set(original) == set(built) == expected, 'Missing or duplicate display entities')
        if remount:
            expected = {('picture', k) for k in current}
            patch.files[FRAMES] = remount_registry(patch.base, donor, moved, mounts)
        else:
            patch.files[FRAMES] = (donor / FRAMES).read_bytes()
    else:
        check(expected <= set(original) and expected <= set(built), 'Missing merchant or tool')

    pending = {}

    def record(c):
        if c not in pending:
            old = read(patch.base, 'entities', c)
            pending[c] = old if old is not None else nbt.File({
                'Position': tag.IntArray(c), 'DataVersion': tag.Int(VERSION),
                'Entities': tag.List[tag.Compound]()})
        return pending[c]

    for key in sorted(expected):
        kind, form = key
        old_chunk, old = original[key]
        new_chunk, native = built[key]
        destination = tuple(math.floor(float(n)) for n in native['Pos'])
        check(point_chunk(destination) == new_chunk, 'Entity stored in wrong chunk', key)
        fields = ['Pos', 'Rotation']
        if kind == 'picture':
            verify_mount(old, form, previous[form], variants[form])
            if remount:
                check(body(old['UUID']) == body(native['UUID']), 'Changed painting UUID')
                verify_mount(native, form, current[form], variants[form])
                yaw, pitch = map(float, native['Rotation'])
                error = (yaw - 90 * int(native['facing']) + 180) % 360 - 180
                check(abs(error) < .001 and abs(pitch) < .001, 'Invalid native print rotation')
            if previous[form] == current[form]:
                continue
            if not remount:
                verify_mount(native, form, current[form], variants[form])
                check(tuple(old['UUID']) == tuple(native['UUID']), 'Painting UUID changed')
            fields.extend(('TileX', 'TileY', 'TileZ', 'facing'))
            patch.stats['paintings'] += 1
        else:
            check(tuple(old['UUID']) == tuple(native['UUID']), 'Actor UUID changed', kind, form)
            check(inside(destination, boxes[ROLES[kind]]), 'Actor outside approved site', kind)
            patch.stats['residents_and_props'] += 1
        # Always reuse the original entity, including UUID, flags, name, item state and tags.
        updated = deepcopy(old)
        for name in fields:
            updated[name] = deepcopy(native[name])
        if remount:
            patch.entity_proof[tuple(old['UUID'])] = (new_chunk, body(updated))
        src = record(old_chunk)['Entities']
        i = next(i for i, e in enumerate(src) if tuple(e['UUID']) == tuple(old['UUID']))
        if old_chunk == new_chunk:
            src[i] = updated
        else:
            del src[i]
            record(new_chunk)['Entities'].append(updated)
    for c, rec in sorted(pending.items()):
        if remount:
            for e in rec['Entities']:
                check(patch.entity_proof[tuple(e['UUID'])] == (c, body(e)),
                      'Unplanned entity edit during remount')
        patch.put('entities', c, rec)


def pristine(root):
    for f in root.rglob('*'):
        flags = getattr(f.lstat(), 'st_file_attributes', 0)
        check(not f.is_symlink() and not flags & stat.FILE_ATTRIBUTE_REPARSE_POINT, 'Linked path')
        leaf = f.name.lower()
        check(not (f.is_file() and (leaf in {'session.lock', 'level.dat_old'} or
                  leaf.endswith(('.tmp', '.bak', '.log', '.old')) or
                  {'playerdata', 'advancements', 'stats'} & set(f.relative_to(root).parts))),
              'Unclean base', f.relative_to(root))


def plan_world(args):
    base, donor = args.base.resolve(), args.donor.resolve()
    witnesses = [p.resolve() for p in args.witness]
    remount = getattr(args, 'remount', False)
    mounts = getattr(args, 'mounts', None)
    check(base != donor and donor not in witnesses, 'Separate copies required')
    check(witnesses or remount, 'Supply a separate --witness for terrain edits')
    check(not mounts or remount, 'Use --mounts with --remount')
    if remount:
        check(not any((args.sites, args.routes, args.cells, args.after, args.bounds, witnesses)),
              'Remount must be a separate pass without terrain or site edits')
        check(args.paintings == len(REMOUNTS), 'Supply the expected --paintings count')
    pristine(base)
    world_id = tuple(nbt.load(base / MAP_ID)['world'])
    seed = int(nbt.load(base / 'level.dat')['Data']['WorldGenSettings']['seed'])
    for root in (base, *witnesses, donor):
        check_world(root, world_id, seed)
    patch = Patch(base)
    if remount:
        check((base / LIVE).read_bytes() == (donor / LIVE).read_bytes(),
              'Remount requires the exact original site registry')
        live = nbt.load(base / LIVE)
        check(tuple(live['world']) == world_id and int(live['format']) == 1, 'Wrong site registry')
        move_entities(patch, donor, {}, args.paintings, remount=True, mounts=mounts)
        check(patch.stats['paintings'] == args.paintings and set(patch.files) == {FRAMES},
              'Incomplete remount')
        return patch
    check(args.sites == bool(args.bounds), 'Use --bounds with --sites')
    check(args.paintings is None or args.sites, 'Use --paintings with --sites or --remount')
    boxes = bounds(args.bounds)
    plan = Plan()
    plan.files(args.cells)
    if args.sites or args.routes:
        live = registry(base, donor, patch, args.sites, args.routes)
    if args.sites:
        plan.houses(donor, boxes, live)
    plan.files(args.after)
    check(plan.by_chunk or args.routes, 'No edits supplied')
    print('Plan', dict(plan.counts), len(plan.by_chunk), 'chunks', flush=True)
    terrain(patch, plan, witnesses, donor)
    if args.sites:
        move_entities(patch, donor, boxes, args.paintings)
    check(patch.edits or patch.files, 'No changes')
    return patch


def run(args):
    check(args.out or args.dry_run, 'Supply --out for a new world')
    check(not args.out or not args.dry_run, 'Choose --out or --dry-run')
    roots = [p.resolve() for p in (args.base, args.donor, *args.witness)]
    for p in (args.out, args.report):
        if p:
            check(not p.exists() and all(not p.resolve().is_relative_to(root) for root in roots),
                  'Choose a new path outside all input worlds', p)
    if args.out and args.report:
        check(not args.report.resolve().is_relative_to(args.out.resolve()), 'Keep the report outside the save')
    patch = plan_world(args)
    if args.out:
        args.out.parent.mkdir(exist_ok=True, parents=True)
        with tempfile.TemporaryDirectory(prefix='.map-overlay-', dir=args.out.parent) as tmp:
            world = Path(tmp) / 'ready'
            patch.emit(world, args.delta)
            if patch.entity_proof is not None:
                check(mount_rows(world) == mount_rows(args.donor), 'Emitted mount registry mismatch')
                if not args.delta:
                    actual = {}
                    entity_index(world, actual)
                    check(actual == patch.entity_proof, 'Unexpected entity difference after remount')
                    check((world / LIVE).read_bytes() == (patch.base / LIVE).read_bytes(),
                          'Site registry changed during remount')
            if args.sites and not args.delta:
                original = entity_index(args.base.resolve())
                result = entity_index(world)
                check(result.keys() == original.keys(), 'Changed unique actors')
                for k, (_, e) in original.items():
                    check(body(e['UUID']) == body(result[k][1]['UUID']), 'Changed actor identity')
            world.rename(args.out)
    if args.report:
        args.report.parent.mkdir(exist_ok=True, parents=True)
        summary = {'counts': dict(patch.stats), 'files': sorted([*patch.files, *patch.edits])}
        with args.report.open('x', encoding='utf8') as f:
            json.dump(summary, f, ensure_ascii=False, indent=2)
    print('Verified', dict(patch.stats), len(patch.files) + len(patch.edits), 'files')


def parser():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--base', required=True, type=Path)
    cli.add_argument('--witness', type=Path, nargs='+', default=[])
    cli.add_argument('--donor', required=True, type=Path)
    cli.add_argument('--cells', type=Path, nargs='+', default=[])
    cli.add_argument('--after', type=Path, nargs='+', default=[])
    cli.add_argument('--bounds', type=Path)
    cli.add_argument('--sites', action='store_true')
    cli.add_argument('--paintings', type=int)
    cli.add_argument('--remount', action='store_true', help='Only update the approved prints')
    cli.add_argument('--mounts', type=Path, help='Check native mounts against this reviewed JSON')
    cli.add_argument('--routes', action='store_true')
    cli.add_argument('--out', type=Path)
    cli.add_argument('--delta', action='store_true', help='Write only the changed files')
    cli.add_argument('--dry-run', action='store_true')
    cli.add_argument('--report', type=Path)
    return cli


if __name__ == '__main__':
    run(parser().parse_args())
