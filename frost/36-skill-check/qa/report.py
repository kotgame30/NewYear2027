"""Assemble the offline P01 notebook. Uses only public tables, measurements and selected Demo captures."""
import argparse
from base64 import b64encode
from collections import Counter
import csv
import difflib
import json
from pathlib import Path
import re
import struct

HERE = Path(__file__).resolve().parent
AUDIT = HERE.parent
PROJECT = AUDIT.parents[1]
SKILLS = PROJECT / 'frost/21-wide-atlas/atlas/src'
SPEC = PROJECT / 'docs/specs/FROST-WAR-PROGRESSION-ROMA.md'
PAGES = ['page0', 'page1', 'page2', 'page3', 'tag375', 'tag414', 'tag455', 'tag492']


def ensure(test, message):
    if not test:
        raise ValueError(message)


def table(name, key):
    with (AUDIT / (name + '.tsv')).open(encoding='utf8', newline='') as file:
        rows = list(csv.DictReader(file, delimiter='\t'))
    ensure(rows and all(None not in row and all(v and v.strip() for v in row.values()) for row in rows), name)
    ensure(len({row[key] for row in rows}) == len(rows), 'duplicate ' + name)
    return rows


def patch_source():
    path = SKILLS / 'SkillData.java'
    name = path.relative_to(PROJECT).as_posix()
    old = path.read_text('utf8')
    match = 'return p!=null&&!p.hasDisconnected()'
    ensure(old.count(match) == 1, 'SkillData.active changed')
    new = old.replace(match, 'return p!=null&&!p.isFakePlayer()&&!p.hasDisconnected()')
    lines = difflib.unified_diff(old.splitlines(True), new.splitlines(True), 'a/'+name, 'b/'+name, n=2)
    return 'diff --git a/' + name + ' b/' + name + '\n' + ''.join(lines)


def validate(data):
    ensure(data['schema'] == 1 and data['pins'] == json.loads((HERE / 'profiles.json').read_bytes()), 'pin drift')
    ensure(patch_source() == (AUDIT / 'skill-guard.patch').read_text('utf8'), 'guard diff out of date')
    coverage = table('coverage', 'ref')
    text = SPEC.read_text('utf8').split('## 5.')[0]
    target = []
    for i, part in enumerate(re.split(r'### 4\.\d+\. ', text)[1:], 1):
        for j, line in enumerate([v for v in part.splitlines() if v.startswith('- [')], 1):
            target.append((f'4.{i}.{j}', line[3], line[6:].split(':')[0]))
    ensure(len(target) == 127 and target == [(v['ref'], v['type'], v['name']) for v in coverage], 'section 4 differs')
    ensure(len(set(v['branch'] for v in coverage)) == 10, 'branch list')
    ensure(Counter(v['basis'] for v in coverage) == dict(B=39, M=17, C=55, R=16), 'coverage totals')
    special = table('special','ref')
    rules = SPEC.read_text('utf8').split('## 5. ',1)[1].split('\n## 6. ',1)[0]
    nums = re.findall(r'^\*\*(\d\d)\. ',rules,re.M)
    ensure(len(nums)==16 and [v['ref'] for v in special]==['5.2.'+x for x in nums],'section 5.2')
    source = (SKILLS / 'Skill.java').read_text('utf8')
    legacy = table('legacy', 'code')
    ids = {int(i): code for code, i in re.findall(r'\b([A-Z]+)=(\d+)\b', source)}
    defs = re.findall(r'new Def\("([^"]+)","[^"]+","[^"]+",([\d,]+)\)', source)
    ensure(len(defs) == len(ids) == len(legacy) == 16, 'legacy IDs')
    for index, row in enumerate(legacy):
        ensure((ids[index], defs[index][0], len(defs[index][1].split(','))) ==
               (row['code'], row['title'], int(row['limit'])), 'legacy index ' + str(index))
    mods = table('modules', 'id')
    inv = {next(iter(v['versions']['control'])): v for v in data['inventory']}
    ensure(len(mods) == len(data['inventory']) == len(inv) == 24 and set(inv) == {m['id'] for m in mods}, 'inventory')
    for mod in mods:
        mod.update(inv[mod['id']])
    choices = table('choices', 'pin')
    ensure(len(choices) == 8 and len({c['section'] for c in choices}) == 7, 'choice list')
    for row in choices:
        pin, profile = row['pin'], row['profile']
        if pin == 'UjX6dr61':
            create = inv['create']
            ensure(create['source'].endswith('/' + pin) and create['versions']['control']['create'] == '6.0.10', 'Create')
            row.update(source=create['source'], version='6.0.10', language=[3619, 3639])
        else:
            package = data['pins']['packages'][pin]
            ensure(pin in data['pins']['profiles'][profile]['both'], 'choice ' + pin)
            row.update(source=package['source'], version=package['version'], language=data['integrity']['language'][pin])
    order = [key for key, run in json.loads((HERE / 'runs.json').read_bytes()).items() if run.get('client')]
    ensure(len(order) == 15 and set(data['profiles']) == set(data['keys']) == set(order), 'profile set')
    def confirm_ui(sessions, key):
        layouts = {(680,405):[404,104], (454,270):[373,83]}
        ensure(len(sessions)==2 and {tuple(v['scale']) for v in sessions}==set(layouts),key)
        ensure(all(v['remaining']==48 and v['ranks']==[1]*16 and v.get('serverRanks')
                   and v.get('geometry')==layouts[tuple(v['scale'])] for v in sessions),
               'client ranks and layout ' + key)
    for key in order:
        sessions = data['profiles'][key]['ui']
        confirm_ui(sessions, key)
        ensure(all(sum(map(len, data['keys'][key].values())) == v['keys'] for v in sessions), 'bindings ' + key)
        ensure(data['profiles'][key]['robot']['active'] != data['pins']['profiles'][key]['guard'], 'owner ' + key)
    from verify import folios
    ensure(set(data['books'])=={'srv-control','srv-combat','xp-srv-pilot'},'folio profiles')
    for v in data['books'].values():
        folios(dict(folio=v['folio'],_run=v['sessions'][0]),dict(readback=v['readback'],_run=v['sessions'][1]))
    ensure(len(data['drills']) == 4 and all(len(v['outcomes']) == 18 for v in data['drills'].values()), 'drills')
    ensure([v['after'] for v in data['transition']] == [1,4,4,4], 'transition')
    ensure(data['unused'] == ['i', 'j', 'm', 'y'], 'key assignments')
    from credit import patch
    ensure(patch() == (AUDIT/'skill-xp.patch').read_text('utf8'),'XP diff out of date')
    ensure(len(data['mechanics']['control']['actor'])==193, 'actor probe')
    xp = data['experience']
    ensure(all(len(xp[side])==4 and len(xp['live'][side]['kills'])==12 for side in ['before','after']),
           'XP attribution')
    confirm_ui(xp['ui'], 'xp-pilot')
    for demo in [*data['profiles'].values(), xp]:
        ensure(demo.get('saveCheck')==dict(quests=64, levels=[1]*16, spent=16),'saved Demo records')
    ensure(len(xp['regression'])==4,'XP regressions')
    return dict(xpPatch=patch(), order=order, mods=mods, legacy=legacy, coverage=coverage, special=special, choices=choices)


def captures(root, data):
    label = next(t['label'] for t in data['profiles']['pilot']['ui'] if t['scale'] == [680, 405])
    ensure(re.fullmatch(r'ui\d+-pilot', label), 'capture label')
    result = []
    for name in PAGES:
        file = root / 'ui-pilot' / 'shots' / f'{label}-{name}.png'
        raw = file.read_bytes()
        ensure(raw.startswith(b'\x89PNG\r\n\x1a\n') and struct.unpack('>II', raw[16:24]) == (1360,810), name)
        result.append('data:image/png;base64,' + b64encode(raw).decode('ascii'))
    return result


def generate(root, source, output):
    data = json.loads(source.read_bytes())
    payload = validate(data)
    payload.update(data=data, shots=captures(root, data), guard=patch_source())
    code = json.dumps(payload, ensure_ascii=False, separators=(',', ':')).replace('</', '<\\/')
    template = (HERE / 'template.html').read_text('utf8')
    ensure(template.count('/*__DATA__*/') == 1, 'report placeholder')
    output.parent.mkdir(exist_ok=True, parents=True)
    output.write_bytes(template.replace('/*__DATA__*/', code).encode('utf8'))
    print('OK · 24 modules / 8 options / 16 legacy / 127 planned / 16 rules / 8 frames ·', output)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('qa', type=Path)
    parser.add_argument('measurements', type=Path)
    parser.add_argument('file', type=Path)
    args = parser.parse_args()
    generate(args.qa, args.measurements, args.file)
