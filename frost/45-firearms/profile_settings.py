"""Developer helper for the local R7 -> R8 test client. No dependency at game launch."""
import argparse
from pathlib import Path
import re
import tempfile


def propose(home):
    options = home / "options.txt"
    config = home / "config/tacz-client.toml"
    original = {file: file.read_bytes() for file in (options, config)}
    changed = dict(original)
    for name, letter in ((b"refit", b"m"), (b"fire_select", b"y")):
        field = b"key_key.tacz." + name + b".desc:"
        data = changed[options]
        rows = [s for s in data.splitlines() if s.startswith(field)]
        if len(rows) != 1:
            raise ValueError(f"Unknown settings in {options}: {field!r}")
        target = b"key.keyboard." + letter
        if rows[0] == field + target:
            continue
        if rows[0] != field + b"key.keyboard.unknown":
            raise ValueError(f"Preserving custom binding {rows[0]!r}")
        if any(s.startswith(b"key_") and s.split(b":", 1)[-1] == target for s in data.splitlines()):
            raise ValueError(f"Already bound: {target!r}")
        changed[options] = data.replace(rows[0], field + target, 1)
    pattern = rb"(?m)^([ \t]*AutoSelectGunSmithTableFilter[ \t]*=[ \t]*)(?:true|false)(?=[ \t]*(?:#.*)?\r?$)"
    changed[config], count = re.subn(pattern, rb"\g<1>false", original[config])
    if count != 1:
        raise ValueError("Unexpected tacz-client.toml")
    return {f: (original[f], updated) for f, updated in changed.items() if updated != original[f]}


def write_atomic(path, data):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as f:
        f.write(data)
    Path(f.name).replace(path)


def apply(home, backup):
    updates = propose(home)
    if not updates:
        return
    if backup is not None:
        for path, (before, _) in updates.items():
            dest = backup / path.relative_to(home)
            dest.parent.mkdir(parents=True, exist_ok=True)
            with dest.open('xb') as f:
                f.write(before)
    for path, (before, after) in updates.items():
        print(path)
        if backup is not None:
            if path.read_bytes() != before:
                raise RuntimeError(f"Changed during install: {path}")
            write_atomic(path, after)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('client', type=Path)
    parser.add_argument('--apply-with-backup', type=Path, help='Without this path, report planned changes only')
    args = parser.parse_args()
    apply(args.client.resolve(), args.apply_with_backup)
