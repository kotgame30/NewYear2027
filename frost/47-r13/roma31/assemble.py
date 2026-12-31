"""Reproduce the standalone R13.2 pair without accessing an installed game or a live world."""
import argparse
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

from mods import HERE, HAMLETS, DECOR, build_mods
from build import package, sha

GUEST = "Guest.mrpack"
SERVER = "Server-Setup.zip"


def load(path):
    return json.loads(path.read_bytes())


def original(folder, suffix):
    name = "FrostWar-0.9.17-" + suffix
    path = folder / name
    checks = (HERE.parent / "SHA256SUMS.txt").read_text("utf-8-sig").splitlines()
    if [sha(path), name] not in [line.split() for line in checks]:
        raise ValueError(f"{name} must be the unmodified v0.9.17 release")
    return path


def prepare_map(source, work):
    hashes = load(HAMLETS / "map-sha256.json")
    with zipfile.ZipFile(source) as archive:
        for name, (before, _) in hashes.items():
            entry = "Frost1211/" + name
            if before is not None:
                archive.extract(entry, path=work)
            elif entry in archive.namelist():
                raise ValueError(f"Unexpected {entry} in base")
    world = work / "Frost1211"
    subprocess.run([sys.executable, "-B", HAMLETS / "upgrade.py", world], check=True)
    return {"Frost1211/" + name: (world / name).read_bytes() for name in hashes}


def write_checked(source, target, changes):
    package(target, changes, source)
    with zipfile.ZipFile(source) as before, zipfile.ZipFile(target) as after:
        if len(after.infolist()) != len(after.NameToInfo) or set(after.namelist()) != (
                set(before.namelist()) | set(changes)):
            raise ValueError(f"Unexpected archive entries in {target.name}")
        for item in after.infolist():
            name = item.filename
            if name in changes:
                if after.read(item) != changes[name]:
                    raise ValueError(f"Corrupt entry {name}")
            else:
                old = before.getinfo(name)
                if (old.CRC, old.file_size) != (item.CRC, item.file_size):
                    raise ValueError(f"Unrelated change in {name}")
        if (bad := after.testzip()) is not None:
            raise ValueError(f"Corrupt entry {bad}")


def assemble(stock, cp_file, dest):
    guest, server = original(stock, GUEST), original(stock, SERVER)
    manifest = load(HERE.parent / "manifest.json")
    expected = load(HERE / "mods-sha256.json")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as temp:
        work = Path(temp).resolve()
        pair = work / "dist"
        pair.mkdir()
        with zipfile.ZipFile(guest) as pack:
            for entry in pack.namelist():
                if entry.startswith("overrides/mods/") and entry.endswith(".jar"):
                    pack.extract(entry, path=work)
            index = json.loads(pack.read("modrinth.index.json"))
        index.update(name="FROST WAR R13 Main", versionId="0.9.17-r13.2")
        mods = build_mods(work / "overrides/mods", cp_file, work)
        actual = {p.name: sha(p) for p in mods.glob("*.jar")}
        if actual != expected:
            names = sorted(k for k in actual.keys() | expected.keys()
                           if actual.get(k) != expected.get(k))
            raise ValueError(f"R13.2 JAR mismatch (check JDK, Python and zlib): {names}")

        for side, source, suffix in (("client", guest, GUEST), ("server", server, SERVER)):
            client = side == "client"
            changes = ({"modrinth.index.json": json.dumps(index).encode()} if client
                       else prepare_map(source, work))
            for name, digest in actual.items():
                if name == DECOR and not client:
                    continue
                prefix = "client-overrides/" if name == DECOR else "overrides/" if client else ""
                key = "mods/" + name
                manifest[side][key] = digest
                changes[prefix + key] = (mods / name).read_bytes()
            write_checked(source, pair / ("FrostWar-R13.2-" + suffix), changes)
            print(f"Verified {side}: {len(manifest[side])} mods")
            del changes

        (pair / "manifest.json").write_text(json.dumps(manifest, indent=2, sort_keys=True) + "\n",
                                            encoding="utf-8")
        checks = "".join(f"{sha(p)}  {p.name}\n" for p in sorted(pair.iterdir()))
        (pair / "SHA256SUMS.txt").write_text(checks, encoding="utf-8")
        if dest.exists():
            raise FileExistsError(dest)
        pair.rename(dest)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--stock", type=Path, required=True, help="directory with the two 0.9.17 archives")
    cli.add_argument("--cp-file", type=Path, required=True, help="UTF-8 Java classpath")
    cli.add_argument("--out", type=Path, required=True, help="new directory outside the game")
    args = cli.parse_args()
    if args.out.exists():
        cli.error("--out must be a new directory")
    assemble(args.stock.resolve(), args.cp_file.resolve(), args.out.resolve())
