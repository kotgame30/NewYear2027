"""Offline release comparison. Python 3.11+, no extraction, install or network access."""

import gzip
import hashlib
import json
import re
import stat
import sys
import tomllib
from pathlib import Path
from zipfile import BadZipFile, ZipFile


VERSION = "0.9.8"
BASE = {
    "FrostWar-0.9.7-BlueWatch-Server-Setup.zip": "63DFE97E942D7262522D41C83C89129FAA180859D4B19B2B44F4F332E8652F0B",
    "FrostWar-0.9.7-BlueWatch-Guest.mrpack": "39219CB4188CDDB8BB3248CAA3BF2C69B2715C25B3C6A02946F83DA585B7E2FB",
    "FrostWar-0.9.7-manifest.json": "F360DB6F9FB6F2A2EA23836C6F95EDFF7BE368A76C326883EBAE37E1C59EAFA1",
}
SERVER = "FrostWar-0.9.8-Lodge-Server-Setup.zip"
GUEST = "FrostWar-0.9.8-Lodge-Guest.mrpack"
MANIFEST = "FrostWar-0.9.8-manifest.json"
SUMS = "SHA256SUMS.txt"
GROUND, ATLAS, LYNX = "LuckyGroundwork.jar", "FrostNorthernAtlas.jar", "FrostLynx.jar"
MODS = (GROUND, ATLAS, LYNX)
TOML = "META-INF/neoforge.mods.toml"
INDEX = "modrinth.index.json"
WORLD = "Frost1211.zip"
SCRIPTS = ("Start-DeepWinter.ps1", "server.ps1")
MIB = 1024 * 1024


def require(ok, message):
    if not ok:
        raise ValueError(message)


def unique(pairs):
    result = dict(pairs)
    require(len(pairs) == len(result), "Duplicate JSON key")
    return result


def parse(data):
    return json.loads(data, object_pairs_hook=unique)


def digest(stream):
    with stream:
        return hashlib.file_digest(stream, "sha256").hexdigest().upper()


def sums(hashes):
    return "".join(f"{sha}  {name}\n" for name, sha in hashes.items()).encode("ascii")


def files(archive, limit):
    """Reject ambiguous paths and extra payloads. Nothing is written to disk."""
    seen = set()
    require(not archive.comment, "Archive comment")
    for item in archive.infolist():
        name = item.filename
        key = name.rstrip("/").casefold()
        limit -= item.file_size
        require(limit >= 0 and item.orig_filename == name and key not in seen
                and not (item.flag_bits & 1 or item.comment)
                and (not item.extra or (name == "META-INF/" and item.extra == b"\xfe\xca\0\0"))
                and stat.S_IFMT(item.external_attr >> 16) in (0, stat.S_IFDIR, stat.S_IFREG)
                and not re.search(r"[\\:\x00-\x1f]", key)
                and all(part and not part.endswith((".", " ")) for part in key.split("/")),
                "Unexpected archive member, metadata or size")
        seen.add(key)
    return set(archive.namelist())


def check_world(server, sha):
    # Pin every byte (including all region and journal data) to the published clean map.
    require(digest(server.open(WORLD)) == server.read("world.sha256").decode().strip() == sha,
            "World SHA-256 mismatch")
    with server.open(WORLD) as stream, ZipFile(stream) as world:
        names = files(world, 850 * MIB)
        require(len(names) == 244 and all(name.startswith("Frost1211/") and not re.search(
            r"/(playerdata|advancements|stats|logs|backups|profiles|plugins|mods)/|"
            r"/(usercache|whitelist|ops|banned-players)\.json$|/server\.properties$|"
            r"\.(jar|zip|log|lock|old|key|pem)$", name, re.I) for name in names),
            "Unexpected files or player data in world")
        level = gzip.decompress(world.read("Frost1211/level.dat"))
        require(b"\x0a\x00\x06Player" not in level, "Embedded player data in level.dat")
        core = world.read("Frost1211/lucky-sites.tsv").splitlines()[1:]
        outer = world.read("Frost1211/frost-outer-lucky.tsv").splitlines()
        coords = {tuple(map(int, row.split(b"\t")[offset:offset+3]))
                  for rows, offset in ((core, 0), (outer, 1)) for row in rows}
        require((len(core), len(outer), len(coords)) == (288, 2727, 3015), "Lucky site lists")


def check_private(data, label):
    require(not re.search(
        rb"(?i)(?:\b[a-z]:[\\/]|/(?:home|Users|mnt|tmp)/|-----BEGIN [^\n]*PRIVATE KEY|"
        rb"github_pat_|gh[pousr]_[a-z0-9]{24}|bearer\s+\S+|(?:access[_-]?token|password|"
        rb"api[_-]?key|client[_-]?secret)\s*[:=]\s*\S+|--accessToken\b)", data),
        "Check for local paths or private data in " + label)


def check_mod(previous, current, name):
    with previous.open(name) as a, current.open(name) as b, ZipFile(a) as old, ZipFile(b) as new:
        expected = set(old.namelist())
        if name == GROUND:
            expected.add("groundwork/LodgeParty.class")
        require(files(new, 12 * MIB) == expected, "Unexpected contents of " + name)
        for path in expected:
            if path == TOML:
                # Compare the dependency graph as well as the mod version.
                metadata = tomllib.loads(old.read(path).decode("utf-8-sig"))
                metadata["mods"][0]["version"] = VERSION
                if name == LYNX:
                    dependencies = metadata["dependencies"]["frostlynx"]
                    [ground] = [d for d in dependencies if d["modId"] == "luckygroundwork"]
                    ground["versionRange"] = f"[{VERSION}]"
                raw = new.read(path)
                check_private(raw, name)
                require(tomllib.loads(raw.decode("utf-8-sig")) == metadata, "Mod pins in " + name)
            elif name == GROUND and re.fullmatch(
                    r"groundwork/(Arena|Integrated|LodgeParty|SkillBridge|TrustCampaign|WildLuck|WinterEvents)\.class",
                    path):
                data = new.read(path)
                require(data.startswith(b"\xca\xfe\xba\xbe") and int.from_bytes(data[4:8]) == 65,
                        "Expected Java 21 " + path)
                check_private(data, path)
                require(path == "groundwork/LodgeParty.class" or data != old.read(path),
                        "Missing change in " + path)
            elif name == GROUND and path == "groundwork/Integrated$ShopMenu.class":
                # Only a four-line shift of source references in the nested class.
                require(digest(new.open(path)) == "C816F0F971B1C11CD3F7AA96DBDF70D764189546333BE37E3E913696022DB37E",
                        "Unexpected ShopMenu change")
            elif name == GROUND and path == "META-INF/MANIFEST.MF":
                # The build may use another Java 21 distribution.
                manifest = new.read(path)
                check_private(manifest, path)
                require(re.fullmatch(rb"Manifest-Version: 1\.0\r\nCreated-By: 21[ -~]+\r\n\r\n", manifest),
                        "Unexpected Groundwork manifest")
            else:
                require(digest(new.open(path)) == digest(old.open(path)), "Unexpected change in " + path)


def check_dependencies(previous, guest, server, lock):
    require(parse(server.read("mods.lock.json")) == lock and len(lock) == 7, "Mod lock")
    require(guest.getinfo(INDEX).file_size < MIB, "Unexpected guest index size")
    raw = guest.read(INDEX)
    check_private(raw, INDEX)
    index = parse(raw)
    expected = parse(previous.read(INDEX))
    expected.update(versionId=VERSION, name="FROST WAR · Зимняя резиденция",
                    summary="Кампания и отдельная вечеринка с ледовым забегом.")
    require(index == expected, "Unexpected change to guest index, loader or dependency list")
    require(len(index["files"]) == len(lock), "External mod count")
    for mod in lock:
        [file] = [f for f in index["files"] if f["path"] == "mods/" + mod["file"]]
        require(file["hashes"] == {key: mod[key] for key in ("sha1", "sha512")}
                and file["downloads"] == [mod["url"]] and file["fileSize"] == mod["size"],
                "Guest/server dependency mismatch")


def check_launch(server):
    for name in (*SCRIPTS, "README.md"):
        raw = server.read(name)
        check_private(raw, name)
        require("party" in raw.decode("utf-8-sig").lower(), "Missing party option in " + name)
        if name in SCRIPTS:
            for flag in (b"[switch]$Party,", b"if($Party)", b"'runtime-party'",
                         b"'.party-server'", b"'Frost1211/.lodge-only'"):
                require(flag in raw, "Party not isolated in " + name)
    launcher = server.read(SCRIPTS[0])
    require(b"-Party:$Party" in launcher and b"cdn.modrinth.com" in launcher
            and b"SHA512" in launcher, "Guest selection or external mod validation")
    script = server.read("server.ps1").decode("utf-8-sig").splitlines()
    require(any("if($Party){'-Dfrost.lodge=true'}else{'-Dfrost.lodge=false'}" in line for line in script),
            "Campaign must remain the default")
    for line in ("server-ip=127.0.0.1", "online-mode=true", "enforce-secure-profile=true",
                 "enable-query=false", "enable-rcon=false", "gamemode=survival"):
        require(script.count(line) == 1, "Unexpected server default " + line)
    for name in (SERVER, GUEST):
        require(name.encode() in server.read("README.md"), "README does not reference " + name)


def verify(base, out):
    for name, pin in BASE.items():
        require(digest((base / name).open("rb")) == pin, "Wrong 0.9.7 file " + name)
    require({p.name for p in out.iterdir()} == {SERVER, GUEST, MANIFEST, SUMS},
            "Use a directory containing exactly the four candidate artifacts")
    for p in out.iterdir():
        require(p.is_file() and not p.is_symlink() and p.stat().st_size <= (
                510 * MIB if p.name == SERVER else 32 * MIB if p.name == GUEST else MIB),
                "Unexpected release file type or size")
    hashes = {name: digest((out / name).open("rb")) for name in (SERVER, GUEST, MANIFEST)}
    require((out / SUMS).read_bytes() == sums(hashes), "Release checksums")
    old_server, old_guest, old_meta = BASE
    expected = parse((base / old_meta).read_bytes())
    with (ZipFile(base / old_server) as before, ZipFile(base / old_guest) as client,
          ZipFile(out / SERVER) as server, ZipFile(out / GUEST) as guest):
        require(files(server, 510 * MIB) == set(before.namelist()), "Server file list")
        require(files(guest, 32 * MIB) == set(client.namelist()), "Guest file list")
        for name in (*SCRIPTS, "README.md", SUMS, "world.sha256", "mods.lock.json"):
            require(server.getinfo(name).file_size < MIB, "Unexpected size of " + name)
        check_world(server, expected["world"]["archiveSha256"])
        check_dependencies(client, guest, server, expected["serverModLock"])
        check_launch(server)
        for name in set(before.namelist()) - {GROUND, LYNX, WORLD, *SCRIPTS, "README.md", SUMS}:
            require(digest(before.open(name)) == digest(server.open(name)), "Changed " + name)
        for name in (GROUND, LYNX):
            check_mod(before, server, name)
        mods = {name: digest(server.open(name)) for name in MODS}
        require(server.read(SUMS) == sums(mods), "Embedded mod checksums")
        for name, sha in mods.items():
            require(digest(guest.open("overrides/mods/" + name)) == sha, "Guest mismatch " + name)
    expected.update(version=VERSION, base="v0.9.7",
                    artifacts=[dict(file=n, bytes=(out / n).stat().st_size, sha256=hashes[n])
                               for n in (SERVER, GUEST)],
                    firstPartyMods=[dict(file=n, sha256=h) for n, h in mods.items()])
    require(parse((out / MANIFEST).read_bytes()) == expected, "Release manifest")
    print("PASS 0.9.8 | 3 paired JARs | 7 external pins | 3015 unique sites | clean 0.9.7 world")
    print(sums(mods).decode("ascii") + sums(hashes).decode("ascii"), end="")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("python verify.py <release-0.9.7> <release-0.9.8>")
    try:
        verify(*map(Path, sys.argv[1:]))
    except (OSError, ValueError, BadZipFile, KeyError, TypeError, IndexError, RuntimeError) as exc:
        raise SystemExit(f"FAIL — {exc}") from None
