"""Rebuild only the clean Frost1211 export, never a live server or a player save."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import sys
import tempfile

if not __debug__:
    raise RuntimeError("Run without -O. Map checks require assertions.")

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "midnight"))
from hamlets import move
from land import construct


def digest(path):
    if not path.exists():
        return None
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def check(world, expected):
    for folder in ("playerdata", "session.lock"):
        if (world / folder).exists():
            raise SystemExit(f"{folder} present. Use only a fresh extraction of 0.9.17.")
    for key, value in expected.items():
        path = world / key
        if path.resolve() != path or digest(path) != value:
            raise SystemExit(f"Unexpected map file {key}. No changes applied.")


def store(world, key, data):
    path = world / key
    path.parent.mkdir(exist_ok=True)
    path.write_bytes(data)


def upgrade(world):
    hashes = json.loads((HERE / "map-sha256.json").read_text("utf8"))
    before = {key: pair[0] for key, pair in hashes.items()}
    after = {key: pair[1] for key, pair in hashes.items()}
    check(world, before)
    # The source and staging paths differ, so cached source chunks cannot leak
    # into the second pass. Only the files on the allowlist can be installed.
    with tempfile.TemporaryDirectory(dir=world.parent) as temp:
        stage = Path(temp)
        for key, value in before.items():
            if value:
                (stage / key).parent.mkdir(exist_ok=True)
                shutil.copyfile(world / key, stage / key)
        move(world, lambda _, key, data: store(stage, key, data))
        construct(stage)
        check(stage, after)
        check(world, before)
        backup = stage / "original"
        backup.mkdir()
        updated = []
        try:
            for key, value in before.items():
                dest = world / key
                if value:
                    (backup / key).parent.mkdir(exist_ok=True)
                    shutil.copyfile(dest, backup / key)
                (stage / key).replace(dest)
                updated.append(key)
        except BaseException:
            for key in reversed(updated):
                if before[key]:
                    (backup / key).replace(world / key)
                else:
                    (world / key).unlink()
            raise
    print(f"R13.2 map verified and installed ({len(after)} files).")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("world", type=Path, help="Frost1211 directory extracted from 0.9.17 Server-Setup")
    upgrade(cli.parse_args().world.resolve(strict=True))
