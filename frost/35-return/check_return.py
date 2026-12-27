"""Match repeatable loot and puzzle anchors against the shipped map inputs."""
import csv
import re
import struct
from pathlib import Path

HERE = Path(__file__).resolve().parent
STAGE = HERE.parent / '29-magpie/theatre'
WATCH = HERE.parent / '31-lynx-fjord'
GLASS = HERE.parent / '33-last-light'


def rows(path, sep=','):
    with path.open(encoding='utf-8') as file:
        return list(csv.reader(file, delimiter=sep))


def xyz(r):
    return tuple(map(int, r[1:4]))


def loot():
    stage = rows(STAGE / 'resources/snow.tsv', '\t')
    props = {xyz(r): r[4] for r in stage if r[0] == 'prop'}
    anchors = [r for r in stage if r[0] == 'loot']
    assert len(anchors) == len(set(map(xyz, anchors))) == 30
    assert {props[xyz(r)] for r in anchors} == {'01_06', '01_02', '00_06', '03_06'}
    assert [xyz(r) for r in anchors if r[4] == 'hidden'] == [(15, 16, 79)]
    assert {int(r[5]) for r in anchors} == {1, 2, 3, 4, 5}

    hooks = rows(WATCH / 'data/hooks.csv')
    assert len({xyz(r) for r in hooks if r[4] == 'chest'}) == 4
    gates = {r[0] for r in hooks if r[4] == 'gate' and r[6] in ('x', 'z')}
    assert gates == {'upgate', 'descend', 'back', 'sluicegate', 'ravine', 'return', 'arena'}
    cells = {xyz(r) for r in hooks if r[4] == 'ice'}
    assert {(3910 + i, 98, -242 + j) for i in (-3, 0, 3) for j in (-3, 0, 3)} <= cells

    # Compare the real map functions to Java placement, including scoreboard order.
    entries = (GLASS/'aurora/data/aurora/function/cache/init.mcfunction').read_text('utf-8')
    source = (GLASS/'src/ll/Rekindle.java').read_text('utf-8')
    stores = source.split('STORES={', 1)[1].split('};', 1)[0]
    ports = re.findall(r'[{](\d+),(-\d+)[}]', stores)
    assert len(ports) == len(set(ports)) == 10
    for i, (x, z) in enumerate(ports, 1):
        command = next(line for line in entries.splitlines() if f'aurora_cache_{i:02}' in line)
        assert f'if block {x} 103 {z} minecraft:barrel' in command
        assert command.endswith(f'function aurora:cache/{i:02}')
    assert ('2095', '-2827') not in ports  # the valve reward is a distinct inventory
    print('W11 anchors 30 + 4 + 10, separate ice and steam puzzles, seven locks')


def icons():
    tex = HERE/'resources/assets/frosttrials/textures'
    stamps = set()
    for name in ('gui/theatre', 'gui/watch', 'gui/glass', 'item/sealed_folio'):
        data = (tex/(name+'.png')).read_bytes()
        n = 16 if name.startswith('item/') else 20
        assert data[:8] == b'\x89PNG\r\n\x1a\n' and struct.unpack('>II', data[16:24]) == (n, n)
        assert data not in stamps
        stamps.add(data)


if __name__ == '__main__':
    loot()
    icons()
