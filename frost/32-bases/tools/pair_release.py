#!/usr/bin/env python3
"""Offline FrostBases overlay for the two pinned FROST WAR 0.9.13 archives.

Python 3.11+. No downloads, process execution or general archive extraction.
The small Delta directory is independent of the private local build products.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import shutil
import stat
import sys
import tomllib
from zipfile import BadZipFile, ZipFile, ZipInfo

BASE = "0.9.13"
RC = "0.10.0-rc.3"
OLD = "FrostBases-0.6.1.jar"
NEW = f"FrostBases-{RC}.jar"
OLD_SHA = "f021055f9bb260435976b3f5b6c84fa1212ab2651b77f7337fbc08446b324406"
WORLD = "a4a352010ffd63c53158869b6742e055c9bfdab2ada85f2d8a64be3c7b577ffd"
PIXEL = "BlueWatch-Pixel.zip"
PIXEL_SHA = "19656b4816ef4ab7319c9d246567d2c78837869d7dc1fb51705b2d58d9aaf058"
PINS = {
    "FrostWar-0.9.13-Guest.mrpack": "ceb922cdc38e528f19e9de7f4c35a9605ecd30e07f32fac45403ed0d2c1e1651",
    "FrostWar-0.9.13-Server-Setup.zip": "43c57574af3c76c518c2da1a86a26bd4a54c042810263156041cdc1498c4bc37",
}
VERSION = f"{BASE}+FrostBases-{RC}"
PREFIX = f"FrostWar-{VERSION}-"
GUEST, SERVER, MANIFEST = (PREFIX + tail for tail in ("Guest.mrpack", "Server-Setup.zip", "manifest.json"))
SUMS = "SHA256SUMS.txt"
INDEX = "modrinth.index.json"
LOCK = "mods.lock.json"
MODS = "overrides/mods/"
BLUE = "overrides/resourcepacks/" + PIXEL
GAME = {"minecraft": "1.21.1", "neoforge": "21.1.268"}
# Pin the reviewed public stock only. Headers, credits and TSVs travel
# with the effects. The separate personal resource pack must never enter
# either side, even if an OGG is renamed to replace an expected one.
FOLEY = "assets/frostbases/sounds/foley/"
CREDITS = {FOLEY + "provenance.tsv"} | {
    FOLEY + folder + "/" + filename for folder in ("industrial", "mechanics")
    for filename in ("credits.txt", "sources.tsv")
}
STOCK_AUDIO = "d3f13092e5a379b33162494a218232dfa69180236fabea9e2b47af5a383b3601"
HERE = Path(__file__).resolve()
MIB = 1024 * 1024


def require(ok, label):
    if not ok:
        raise ValueError(label)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def digest(stream, algorithm="sha256"):
    return hashlib.file_digest(stream, algorithm).hexdigest()


def file_hash(path, algorithm="sha256"):
    require(path.is_file() and not path.is_symlink(), f"Expected a regular file: {path}")
    with path.open("rb") as stream:
        return digest(stream, algorithm)


def encode(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()


def sums(table):
    return "".join(f"{h}  {name}\n" for name, h in table.items()).encode()


def parse_sums(data):
    table = {}
    seen = set()
    for line in data.decode("utf-8-sig").splitlines():
        match = re.fullmatch(r"([0-9a-fA-F]{64})  ([a-zA-Z0-9._+-]+)", line)
        require(match and match[2].casefold() not in seen, "Malformed or duplicate SHA-256 entry")
        table[match[2]] = match[1].lower()
        seen.add(match[2].casefold())
    return table


def safe_zip(z, budget):
    """Reject ambiguous entries even on a case-insensitive Windows volume."""
    seen = set()
    total = 0
    for entry in z.infolist():
        name = entry.filename
        key = name.removesuffix("/").casefold()
        parts = key.split("/")
        require(name == entry.orig_filename and re.fullmatch(r"[a-zA-Z0-9_/$+.-]+", name)
                and all(part and not part.endswith(".") and not re.fullmatch(
                    r"(?:aux|prn|nul|con|com[0-9]|lpt[0-9])(?:\..*)?", part) for part in parts)
                and key not in seen and not stat.S_ISLNK(entry.external_attr >> 16)
                and entry.flag_bits & 1 == 0, f"Unsafe or duplicate ZIP entry: {name}")
        seen.add(key)
        total += entry.file_size
        require(total <= budget, "Unexpected archive size")


def candidate(path):
    require(path.name == NEW and not path.is_symlink() and path.is_file()
            and path.stat().st_size <= 64 * MIB, f"Expected {NEW}")
    data = path.read_bytes()
    with ZipFile(io.BytesIO(data)) as z:
        safe_zip(z, 96 * MIB)
        names = set(z.namelist())
        require({"frostbases/FrostBases.class", "frostbases/Combat.class", "frostbases/AirBlock.class",
                 "frostbases.mixins.json", "META-INF/neoforge.mods.toml"} <= names, "Missing game classes")
        allowed = {"pack.mcmeta", "frostbases.mixins.json", "frostbases/lessons.json",
                   "frostbases/manual_ru.json", "META-INF/MANIFEST.MF", "META-INF/neoforge.mods.toml"}
        allowed.update(CREDITS)
        for name in names:
            require(name in allowed or name.endswith("/")
                    or name.startswith("frostbases/") and name.endswith(".class")
                    or name.startswith(("assets/frostbases/", "assets/create/", "assets/minecraft/"))
                    and name.endswith((".json", ".png", ".ogg", ".nbt", ".mcmeta"))
                    or name.startswith(("data/frostbases/", "data/create/", "data/minecraft/"))
                    and name.endswith(".json"), f"Unexpected content in candidate: {name}")
        require(CREDITS <= names, "Missing attribution for common sounds")
        def fingerprint(name):
            body = z.read(name)
            return sha(body if name.endswith(".ogg") else body.replace(b"\r\n", b"\n"))
        tracks = sorted(n for n in names if n in CREDITS or n.endswith(".ogg") or n == "assets/frostbases/sounds.json")
        require(len(tracks) == 171 and sha("".join(
            n + " " + fingerprint(n) + "\n" for n in tracks).encode()) == STOCK_AUDIO,
            "Expected the reviewed public sounds, credits and sound manifest")
        meta = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        mod, = meta["mods"]
        require((mod["modId"], mod["version"]) == ("frostbases", RC), "Wrong candidate id/version")
        requirements = {"minecraft": "[1.21.1,1.21.2)", "neoforge": "[21.1.268,21.2)",
                        "create": "[6.0.10,6.1)"}
        for dep in meta["dependencies"]["frostbases"]:
            if dep["type"] == "optional":
                continue
            require(dep["side"] == "BOTH" and dep["type"] == "required"
                    and requirements.pop(dep["modId"], None) == dep["versionRange"], "Unexpected dependency")
        require(not requirements and z.read("frostbases/FrostBases.class")[:8] == b"\xca\xfe\xba\xbe\0\0\0A"
                and z.testzip() is None, "Incomplete or damaged Java 21 game JAR")
    return data


def source_paths(folder):
    receipt = folder / SUMS
    if receipt.exists():
        table = parse_sums(receipt.read_bytes())
        require(all(table.get(k) == v for k, v in PINS.items()), "Wrong source checksum receipt")
    paths = [folder / k for k in PINS]
    for path in paths:
        require(file_hash(path) == PINS[path.name], f"Wrong original archive: {path.name}")
    return paths


def locked_files(index, lock):
    require(index["formatVersion"] == 1 and index["game"] == "minecraft"
            and index["dependencies"] == GAME and len(lock) == len(index["files"]) == 10,
            "Unexpected game, loader or dependency count")
    table = {}
    for entry, dep in zip(index["files"], lock):
        name = dep["file"]
        require(re.fullmatch(r"[a-zA-Z0-9._+-]+\.jar", name)
                and name.casefold() not in {k.casefold() for k in table}
                and entry["path"] == "mods/" + name and entry["downloads"] == [dep["url"]]
                and entry["env"] == {"client": "required", "server": "required"}
                and entry["fileSize"] == dep["size"]
                and entry["hashes"] == {key: dep[key] for key in ("sha512", "sha1")},
                f"Different Guest and Server dependencies: {name}")
        table[name] = dep
    require(table["create-1.21.1-6.0.10.jar"]["version"] == "6.0.10+mc1.21.1", "Create version")
    return table


def member_hash(z, name):
    with z.open(name) as stream:
        return digest(stream)


def inspect_pair(guest, server, jar_name, jar_sha):
    safe_zip(guest, 96 * MIB)
    safe_zip(server, 600 * MIB)
    index = json.loads(guest.read(INDEX))
    require(index["versionId"] == (BASE if jar_name == OLD else VERSION), "Profile version")
    locked = locked_files(index, json.loads(server.read(LOCK)))
    local = parse_sums(server.read(SUMS))
    require(len(local) == 14 and next(iter(local)) == "LuckyGroundwork.jar"
            and local.get(jar_name) == jar_sha and sum(k.casefold().startswith("frostbases") for k in local) == 1
            and set(local) == {n for n in server.namelist() if n.lower().endswith(".jar")}
            and {MODS + n for n in local} == {n for n in guest.namelist() if n.lower().endswith(".jar")}
            and len({n.casefold() for n in (*local, *locked)}) == 24, "Wrong module list or checksum order")
    for name, value in local.items():
        require(value == member_hash(guest, MODS + name) == member_hash(server, name),
                f"Different bundled mod: {name}")
    require(member_hash(guest, BLUE) == PIXEL_SHA and guest.read("overrides/north.csv") == server.read("north.csv"),
            "Guest resources mismatch")
    require(server.read("world.sha256").decode().strip().lower() == WORLD
            and member_hash(server, "Frost1211.zip") == WORLD, "World mismatch")
    wrapper = server.read("Start-DeepWinter.ps1").decode("utf-8-sig")
    startup = server.read("server.ps1").decode("utf-8-sig")
    require(all(word in startup for word in ("online-mode=true", "enforce-secure-profile=true",
                                             "server-ip=127.0.0.1", "runtime-three-trials"))
            and all(text.count("'" + jar_name + "'") == 1 for text in (wrapper, startup)), "Server startup contract")
    return index, local, locked


def replace_once(data, old, new):
    require(data.count(old) == 1, f"Expected exactly one occurrence of {old!r}")
    return data.replace(old, new)


def updates(guest, server, data):
    index, local, locked = inspect_pair(guest, server, OLD, OLD_SHA)
    index.update(versionId=VERSION, name=index["name"] + f" · FrostBases {RC}")
    # Replacing a key in a new ordered comprehension keeps LuckyGroundwork
    # first, with the candidate exactly where the old checksum was read.
    local = {NEW if k == OLD else k: sha(data) if k == OLD else v for k, v in local.items()}
    client = {MODS + OLD: (MODS + NEW, data), INDEX: (INDEX, encode(index))}
    setup = {OLD: (NEW, data), SUMS: (SUMS, sums(local))}
    for name in ("Start-DeepWinter.ps1", "server.ps1"):
        setup[name] = name, replace_once(server.read(name), f"'{OLD}'".encode(), f"'{NEW}'".encode())
    readme = "README.md"
    setup[readme] = readme, replace_once(server.read(readme), b"FrostBases 0.6.1", f"FrostBases {RC}".encode())
    return client, setup, local, locked


def overlay(source, destination, changes):
    """Fixed order, date and attributes. Store instead of depending on zlib versions."""
    with ZipFile(destination, "x") as target:
        for original in source.infolist():
            name, replacement = changes.get(original.filename, (original.filename, None))
            record = ZipInfo(name, (2026, 12, 26, 0, 0, 0))
            record.create_system = 0
            record.external_attr = 0o600 << 16
            with target.open(record, "w") as stream:
                if replacement is None:
                    with source.open(original) as member:
                        shutil.copyfileobj(member, stream, MIB)
                else:
                    stream.write(replacement)


def verify_overlay(original, result, changes):
    require(result.namelist() == [changes.get(name, (name,))[0] for name in original.namelist()],
            "Archive order, name or content list mismatch")
    for name in original.namelist():
        target, data = changes.get(name, (name, None))
        expected = member_hash(original, name) if data is None else sha(data)
        require(member_hash(result, target) == expected, f"Unexpected change: {target}")


def put(path, data):
    with path.open("xb") as stream:
        stream.write(data)


def delta_contents(data):
    doc = HERE.with_name("PAIR.md")
    if not doc.is_file():
        doc = HERE.parent.parent / "PAIR.md"
    contents = {NEW: data, HERE.name: HERE.read_bytes(), "PAIR.md": doc.read_bytes()}
    contents[SUMS] = sums({name: sha(blob) for name, blob in contents.items()})
    return contents


def verify_files(folder, expected):
    require({p.name for p in folder.iterdir()} == set(expected), f"Unexpected file list in {folder}")
    for name, data in expected.items():
        require(file_hash(folder / name) == sha(data), f"Incorrect file: {name}")


def verify_cache(folder, locked):
    for name, dep in locked.items():
        path = folder / name
        require(path.stat().st_size == dep["size"] and file_hash(path, "sha512") == dep["sha512"],
                f"External JAR mismatch: {path}")


def stage(folder, guest, server, local, locked, cache):
    """Write only fixed, checked game files. Never copy a working game directory."""
    folder.mkdir()
    for side, z, prefix in (("Guest", guest, MODS), ("Server", server, "")):
        game = folder / side
        game.mkdir()
        mods = game / "mods"
        mods.mkdir()
        for name in local:
            put(mods / name, z.read(prefix + name))
        for name in locked:
            with (cache / name).open("rb") as src, (mods / name).open("xb") as dst:
                shutil.copyfileobj(src, dst, MIB)
        put(game / "north.csv", z.read("overrides/north.csv" if prefix else "north.csv"))
    packs = folder / "Guest" / "resourcepacks"
    packs.mkdir()
    put(packs / PIXEL, guest.read(BLUE))
    put(folder / "Guest" / "options.txt", b'resourcePacks:["vanilla","mod_resources","file/BlueWatch-Pixel.zip"]\n')


def installed(guest, server, local, locked):
    require(guest.resolve() != server.resolve(), "Use two different installations")
    require(file_hash(guest / "resourcepacks" / PIXEL) == PIXEL_SHA, "Missing BlueWatch-Pixel")
    with (guest / "options.txt").open(encoding="utf-8") as settings:
        packs, = [json.loads(s.partition(":")[2]) for s in settings if s.startswith("resourcePacks:")]
    require(packs.count("file/" + PIXEL) == 1 and packs.index("file/" + PIXEL) > packs.index("mod_resources"),
            "Enable BlueWatch-Pixel above mod resources")
    for game in (guest, server):
        mods = game / "mods"
        require({p.name for p in mods.iterdir() if p.name.lower().endswith(".jar")} == set(local) | set(locked),
                f"Expected exactly 24 game JARs in {mods}")
        verify_cache(mods, locked)
        for name, expected in local.items():
            require(file_hash(mods / name) == expected, f"Installed JAR mismatch: {game.name}/{name}")
    print(f"OK Guest and Server 24/24 JARs each, {NEW} SHA-256 {local[NEW]}")


def sidecars(folder, local, locked):
    outputs = {name: file_hash(folder / name) for name in (GUEST, SERVER)}
    manifest = encode({
        "kind": "local FrostBases candidate", "campaign": BASE, "profile": VERSION,
        "java": 21, "dependencies": GAME, "sourceSha256": PINS,
        "candidate": {"file": NEW, "version": RC, "sha256": local[NEW]},
        "pairedJarsSha256": local, "externalJarsSha512": {k: v["sha512"] for k, v in locked.items()},
        "worldSha256": WORLD, "resourcePackSha256": {PIXEL: PIXEL_SHA}, "archiveSha256": outputs,
    })
    return {MANIFEST: manifest, SUMS: sums({**outputs, MANIFEST: sha(manifest)})}


def run(args):
    build = args.action == "build"
    out = args.out
    if build:
        require(not out.exists() and not out.is_symlink() and out.parent.is_dir(),
                "The output directory must be new under an existing parent")
    delta, folder, staged = out / "Delta", out / "local", out / "stage"
    data = candidate(args.jar)
    package = delta_contents(data)
    if args.jar.resolve() == HERE.with_name(NEW):
        # The portable overlay always checks its contents against
        # the supplied receipt. Compare the receipt externally before use.
        require((HERE.parent / SUMS).read_bytes() == package[SUMS], "Delta receipt mismatch")
    guest_path, server_path = source_paths(args.source)
    with ZipFile(guest_path) as guest, ZipFile(server_path) as server:
        client, setup, local, locked = updates(guest, server, data)
        if build:
            if args.cache:
                verify_cache(args.cache, locked)
            out.mkdir()
            folder.mkdir()
            overlay(guest, folder / GUEST, client)
            overlay(server, folder / SERVER, setup)
        with ZipFile(folder / GUEST) as result, ZipFile(folder / SERVER) as paired:
            inspect_pair(result, paired, NEW, sha(data))
            verify_overlay(guest, result, client)
            verify_overlay(server, paired, setup)
            if build and args.cache:
                stage(staged, result, paired, local, locked, args.cache)
            if staged.exists():
                installed(staged / "Guest", staged / "Server", local, locked)
                for side in ("Guest", "Server"):
                    require(file_hash(staged / side / "north.csv") == member_hash(paired, "north.csv"), side)
            if not build and args.installed:
                installed(*args.installed, local, locked)
    metadata = sidecars(folder, local, locked)
    if build:
        delta.mkdir()
        for name, blob in package.items():
            put(delta / name, blob)
        for name, blob in metadata.items():
            put(folder / name, blob)
    verify_files(delta, package)
    for name, blob in metadata.items():
        require(file_hash(folder / name) == sha(blob), f"Incorrect {name}")
    require({p.name for p in folder.iterdir()} == {GUEST, SERVER, MANIFEST, SUMS}, "Unexpected local files")
    print(f"OK {VERSION} - pinned sources, 14 identical paired JARs, 10 external locks, world and all entries")
    if not staged.exists() and (build or not args.installed):
        print("External JAR bytes not checked. Supply --cache on build or --installed on verify.")
    print(metadata[SUMS].decode(), end="")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    for action in ("build", "verify"):
        command = actions.add_parser(action)
        command.add_argument("--source", type=Path, required=True, help="directory with the two original 0.9.13 archives")
        command.add_argument("--jar", type=Path, default=HERE.with_name(NEW), help=f"game JAR, {NEW}")
        command.add_argument("--out", type=Path, required=True, help="new directory for build, existing pair for verify")
        if action == "build":
            command.add_argument("--cache", type=Path, help="also stage both mod sets using the ten locked JARs here")
        else:
            command.add_argument("--installed", type=Path, nargs=2, metavar=("GUEST_GAME", "SERVER_RUNTIME"),
                                 help="also inspect both installations and enabled resource pack order")
    try:
        run(parser.parse_args())
    except (OSError, ValueError, KeyError, TypeError, BadZipFile, RuntimeError) as error:
        print("ERROR", error, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
