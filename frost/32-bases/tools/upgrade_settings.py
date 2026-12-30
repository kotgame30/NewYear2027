"""Preview a FrostBases 0.9.0 -> 0.10.0 config on a copy. Python 3.11+, no server access."""
import argparse
from pathlib import Path
import tomllib

REFERENCE = Path(__file__).resolve().parents[1] / 'settings' / 'frostbases-server.toml'
PREVIOUS = {
    'guardRange': 8, 'guardWindup': 24, 'guardRecovery': 110, 'guardSlowTicks': 38,
    'snowSpeed': 16, 'snareWindup': 7, 'snareSlowTicks': 46, 'diffuserEffect': 65,
    'jetCloudTicks': 44, 'resinGripTicks': 34, 'alarmSeconds': 8,
}


def flatten(data):
    result = {}
    for key, value in data.items():
        if '.' in key:
            raise ValueError(f'Unsupported key {key!r}')
        if isinstance(value, dict):
            for name, item in value.items():
                if '.' in name or type(item) is not int:
                    raise ValueError(f'Unexpected value in {key}.{name}')
                result[f'{key}.{name}'] = item
        elif type(value) is int:
            result[key] = value
        else:
            raise ValueError(f'Unexpected value in {key}')
    return result


def convert(source, keep=()):
    template = REFERENCE.read_text(encoding='utf-8-sig')
    new = flatten(tomllib.loads(template))
    old = flatten(tomllib.loads(source))
    old_values = {'night.'+k:v for k,v in PREVIOUS.items()}
    unknown = (old.keys() - new.keys()) | (set(keep) - old.keys())
    if unknown or not {'hutRadius', 'vaultSlots', 'power.lineRate', 'night.alarmSeconds'} <= old.keys():
        raise ValueError('Expected FrostBases server settings. Unknown keys: '+', '.join(sorted(unknown)))
    result = new.copy()
    changes = {}
    for key, value in old.items():
        if key not in keep and key in old_values and value == old_values[key] and value != new[key]:
            changes[key] = (value, new[key])
        else:
            result[key] = value
    lines = []
    section = ''
    for line in template.splitlines():
        if line.startswith('['):
            section = line[1:-1] + '.'
        elif ' = ' in line and not line.startswith('#'):
            key = line.split(' = ',1)[0]
            line = f'{key} = {result[section+key]}'
        lines.append(line)
    text = '\n'.join(lines)+'\n'
    if result != flatten(tomllib.loads(text)):
        raise ValueError('Inconsistent output')
    return text, changes, len(new.keys()-old.keys())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('--keep', action='append', default=[], metavar='night.alarmSeconds',
                        help='Preserve a deliberate choice equal to a 0.9.0 default. Can repeat.')
    parser.add_argument('--out',type=Path,help='A new file only. Default is preview.')
    args = parser.parse_args()
    text, changes, added = convert(args.source.read_text(encoding='utf-8-sig'),args.keep)
    for name,(before,after) in changes.items():
        print(f'{name}   {before} -> {after}')
    print(f'{len(changes)} old defaults, {added} missing values filled. Input untouched.')
    if args.out:
        with args.out.open('x',encoding='utf-8',newline='\n') as out:
            out.write(text)
        print(args.out)


if __name__ == '__main__':
    main()
