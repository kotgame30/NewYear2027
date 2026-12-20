"""Pair a tested Field Atlas build with the unmodified 0.9.9 world and Northern Atlas.

Python 3.11+. Input: both original archives, the original release manifest, and
the new LuckyGroundwork.jar. The separate --lynx option prepares the same
version-pinned companion for an isolated test before packaging.
"""
from io import BytesIO
from pathlib import Path
import re
from runpy import run_path
import sys
from tempfile import TemporaryDirectory
import tomllib
from zipfile import BadZipFile, ZipFile


LODGE = Path(__file__).resolve().parents[1] / "28-lodge"
build = run_path(str(LODGE / "pack.py"))
checks = run_path(str(LODGE / "verify.py"))
pack, once, encoded = build["pack"], build["once"], build["encoded"]
sha, checksum, lines = build["sha"], build["checksum"], build["lines"]
parse, digest, require = checks["parse"], checks["digest"], checks["require"]

VERSION = "0.9.9-field.2"
SERVER, GUEST = "Server-Setup.zip", "Guest.mrpack"
PREFIX = f"FrostWar-{VERSION}-"
TOML = "META-INF/neoforge.mods.toml"
GROUND, NORTH, LYNX = checks["MODS"]
INDEX, SUMS = checks["INDEX"], checks["SUMS"]
MIB = 1024 * 1024
MANIFEST_SHA = "8D0C9981EE2BC44FAAB47CD7C381FEE310FF8D7D1FE7C318B8A2CE5476060CAF"
LYNX_SHA = "896877041DF6369B668478010EA93A4FD073862A9DEB1309CAB8720C3BB58C68"


def retarget_lynx(old):
    require(sha(old) == LYNX_SHA, "Expected FrostLynx.jar from 0.9.8")
    output = BytesIO()
    with ZipFile(BytesIO(old)) as source, ZipFile(output, "w") as dst:
        for info in source.infolist():
            data = source.read(info)
            if info.filename == TOML:
                text = once(data.decode(), 'version="0.9.8"', f'version="{VERSION}"')
                data = once(text, 'versionRange="[0.9.8]"', f'versionRange="[{VERSION}]"').encode()
            dst.writestr(info, data)
    with ZipFile(BytesIO(old)) as source, ZipFile(output) as dst:
        require(dst.namelist() == source.namelist(), "Changed Lynx inventory")
        for name in source.namelist():
            if name != TOML:
                require(dst.read(name) == source.read(name), "Changed Lynx entry " + name)
        info = tomllib.loads(dst.read(TOML).decode())
        pins = [d["versionRange"] for d in info["dependencies"]["frostlynx"] if d["modId"] == "luckygroundwork"]
        require(info["mods"][0]["version"] == VERSION and pins == [f"[{VERSION}]"], "Lynx version mismatch")
    return output.getvalue()


def check_groundwork(original, candidate):
    with ZipFile(BytesIO(original)) as old, ZipFile(BytesIO(candidate)) as new:
        names = checks["files"](new, 12 * MIB)
        allowed = re.compile(r"groundwork/Atlas(Item|Library|Network|Paper|Screen|Guide|Compass)(\$[\w$]+)?\.class")
        for name in set(old.namelist()) ^ names:
            require(allowed.fullmatch(name), "Unexpected Groundwork inventory change: " + name)
        expected = tomllib.loads(old.read(TOML).decode("utf-8-sig"))
        expected["mods"][0]["version"] = VERSION
        require(tomllib.loads(new.read(TOML).decode("utf-8-sig")) == expected,
                "Groundwork version or dependencies changed")
        for name in ("AtlasLibrary", "AtlasNetwork", "AtlasScreen"):
            path = "groundwork/" + name + ".class"
            require(new.read(path) != old.read(path), "Missing field changes to " + path)
        for path in names:
            data = new.read(path)
            if path.endswith(".class"):
                require(data.startswith(b"\xca\xfe\xba\xbe") and int.from_bytes(data[4:8]) == 65,
                        "Expected Java 21 " + path)
                if not allowed.fullmatch(path):
                    require(data == old.read(path), "Unexpected non-atlas class change: " + path)
                checks["check_private"](data, path)
            elif path == "META-INF/MANIFEST.MF":
                require(re.fullmatch(rb"Manifest-Version: 1\.0\r\nCreated-By: 21[ -~]+\r\n\r\n", data),
                        "Unexpected Groundwork manifest")
            elif path == TOML:
                checks["check_private"](data, path)
            else:
                require(data == old.read(path), "Unexpected resource change: " + path)


def server_notes(source):
    guide = Path(__file__).with_name("PLAY.md").read_text(encoding="utf-8-sig").strip()
    require(guide, "Missing field atlas instructions")
    # Keep both launch modes and the rollback procedure from Lodge.
    original = source.read("README.md").decode("utf-8-sig")
    original = original.replace(" Таймеры, которых 0.9.7 ещё не записывала, задним числом не восстанавливаются.", "")
    original = original.replace("0.9.9-Magpie", VERSION).replace("0.9.8-Lodge", VERSION)
    original = original.replace("0.9.8", VERSION).replace("0.9.7", "0.9.9")
    notes = (guide + "\n\n---\n\n" + original).encode()
    checks["check_private"](notes, "README.md")
    return notes


def verify_archive(source, path, changes):
    """Reopen the candidate and verify each member, including launch scripts and config."""
    with ZipFile(path) as result:
        require(checks["files"](result, 510 * MIB) == set(source.namelist()), "Archive inventory")
        for name in result.namelist():
            expected = sha(changes[name]) if name in changes else digest(source.open(name))
            require(digest(result.open(name)) == expected, "Changed archive member " + name)


def assemble(base, jar, work):
    info = base / "FrostWar-0.9.9-manifest.json"
    require(checksum(info) == MANIFEST_SHA, "Expected the original 0.9.9 release manifest")
    manifest = parse(info.read_bytes())
    originals = {}
    for item in manifest["artifacts"]:
        source = base / item["file"]
        require(checksum(source) == item["sha256"], "Wrong source " + source.name)
        originals[source.name] = source

    ground = jar.read_bytes()
    with ZipFile(originals["FrostWar-0.9.9-Magpie-" + SERVER]) as server, ZipFile(originals["FrostWar-0.9.9-Magpie-" + GUEST]) as guest:
        check_groundwork(server.read(GROUND), ground)
        mods = {GROUND: ground, LYNX: retarget_lynx(server.read(LYNX))}
        pins = {}
        for mod in manifest["firstPartyMods"]:
            name = mod["file"]
            if name in mods:
                mod["sha256"] = sha(mods[name])
            pins[name] = mod["sha256"]
        require(tuple(pins) == (GROUND, NORTH, LYNX, "LastStitch.jar", "EntrActe.jar", "FrostTheatre.jar"), "Unexpected JAR pin order")
        index = parse(guest.read(INDEX))
        index.update(versionId=VERSION, name="FROST WAR · Полевой атлас",
                     summary="Разведка и обмен физическими картами на территории 5500 × 5500.")
        artifacts = {
            SERVER: (server, {**mods, SUMS: lines(pins), "README.md": server_notes(server)}),
            GUEST: (guest, {INDEX: encoded(index), **{"overrides/mods/" + n: v for n, v in mods.items()}}),
        }
        manifest.update(version=VERSION, base="v0.9.9", artifacts=[])
        sums = {}
        for suffix, (source, changes) in artifacts.items():
            path = work / (PREFIX + suffix)
            pack(source, path, changes)
            verify_archive(source, path, changes)
            sums[path.name] = checksum(path)
            manifest["artifacts"].append(dict(file=path.name, bytes=path.stat().st_size, sha256=sums[path.name]))

    with ZipFile(work / (PREFIX + SERVER)) as server, ZipFile(work / (PREFIX + GUEST)) as guest:
        checks["check_world"](server, manifest["world"]["archiveSha256"])
        require(parse(server.read("mods.lock.json")) == manifest["serverModLock"], "Unexpected mod lock")
        require(server.read(SUMS) == lines(pins), "Embedded JAR checksums")
        for name, pin in pins.items():
            require(digest(server.open(name)) == pin == digest(guest.open("overrides/mods/" + name)),
                    "Unpaired server/guest JAR: " + name)
    target = work / f"FrostWar-{VERSION}-manifest.json"
    target.write_bytes(encoded(manifest))
    sums[target.name] = checksum(target)
    (work / SUMS).write_bytes(lines(sums))
    return sums


def main(base, jar, output):
    output.mkdir(parents=True, exist_ok=True)
    require(not any(output.iterdir()), "Choose an empty output directory")
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        sums = assemble(base, jar, work)
        for name in (*sums, SUMS):
            (work / name).rename(output / name)
    print(lines(sums).decode(), end="")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <release-0.9.9> <LuckyGroundwork.jar> <empty-dir>\n"
                         "python pack.py --lynx <0.9.8-FrostLynx.jar> <new-FrostLynx.jar>")
    try:
        if sys.argv[1] == "--lynx":
            lynx = retarget_lynx(Path(sys.argv[2]).read_bytes())
            with Path(sys.argv[3]).open("xb") as file:
                file.write(lynx)
            print(sha(lynx), LYNX)
        else:
            main(*map(Path, sys.argv[1:]))
    except (OSError, ValueError, BadZipFile, KeyError, TypeError, IndexError, RuntimeError) as error:
        raise SystemExit(f"FAIL — {error}") from None
