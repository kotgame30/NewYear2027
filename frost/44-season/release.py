"""Build a fresh *local* pair from the pinned 0.9.16 release. No network or publication."""
from __future__ import annotations
import argparse
from datetime import datetime, timedelta
import hashlib
import io
import json
from pathlib import Path
import re
import shutil
import sys
import tempfile
import zipfile

from install import (BASE, COMMON, SERVER, ARCHIVE, HOME, CheckError, require, kit, overlay,
                     checksum, digest, member, inspect_jar, dependencies, regular,
                     SUPPLIES, SUPPLY_FILE, supports_supplies)

MANIFEST_916 = "f065d5b6a46a6b271f49dc038c43e143a1a5bde3d8b676053ff9bd655a9db661"
# The optional dependency remains a verified CDN download, never a copy in the source or guest archive.
CORPSE = {
    "slug": "corpse", "version": "SElnDbg1", "file": "corpse-neoforge-1.21.1-1.1.22.jar", "size": 256780,
    "url": "https://cdn.modrinth.com/data/WrpuIfhw/versions/SElnDbg1/corpse-neoforge-1.21.1-1.1.22.jar",
    "sha1": "0d73e082e4d5c0f185aa8030bcefb68c259d1107",
    "sha512": "22261271a46bdbbf8b27bf34304abe69561612d5c3b56947170910948426566b812b3f72153880b64a223fff5858b5ae1e8290d46deb9271ecf6dc88b0ba3f9b",
}
NEEDED = ("frostbases", "frostmarket", "frostdeath")
REMOVE = {"FrostBases-0.9.0.jar", "FrostMarket.jar"}
INDEX = "modrinth.index.json"
MODS = "overrides/mods/"
CONFIG = "config-defaults/"


def data(value):
    return (json.dumps(value, indent=2, ensure_ascii=False) + "\n").encode()


def entry(path):
    return {"file": path.name, "bytes": path.stat().st_size, "sha256": checksum(path)}


def stock(root):
    path = root / "FrostWar-0.9.16-manifest.json"
    require(regular(path) and checksum(path) == MANIFEST_916, "P01")
    spec = json.loads(path.read_text("utf-8-sig"))
    for ref in spec["artifacts"]:
        item = root / ref["file"]
        require(item.is_file() and regular(item) and item.stat().st_size == ref["bytes"]
                and checksum(item) == ref["sha256"].lower(), "P02")
    return spec


# Only the three approved release artifacts are eligible. No directory-wide copy.
# This shortcut targets one tested B set. Other builds use explicit, reviewed inputs.
REPO_B = {
    "32-bases/dist/FrostBases-0.10.1.jar": "fb314cb667adfbbf1184d3104723885a328f028fb8cf0fa5d5afe87043d16e85",
    "43-death/dist/FrostDeath-0.8.1-B.jar": "b3348e505ac852f6f5531a0693e7ec16ca027ba92cedcc2232391b67f0d9a6cc",
    "37-market/dist/FrostMarket.jar": "5d610e29c6faa98647018d24aa6a653f360949d328fc1865d5af232ae10dca59",
}
DEATH_B = "43-death/profile/corpse-server.toml"
PROFILE_B = "32c95b7bae5b479dd01edf31e28be439fcb48e9f9a37d3d8b6d8007d0924fa28"


def repository(root):
    def read(rel, limit):
        path = root / rel
        require(all(regular(p) for p in (path, *path.parents)) and path.is_file()
                and 0 < path.stat().st_size <= limit, "P36")
        return path.read_bytes()

    jars = {}
    for rel, expected in REPO_B.items():
        name = Path(rel).name
        sidecar = read(rel + ".sha256", 512).removeprefix(b"\xef\xbb\xbf").split()
        require(sidecar == [expected.encode(), name.encode()], "P37")
        content = read(rel, 64 * 1024 * 1024)
        require(digest(content) == expected, "P37")
        jars[name] = content
    profile = read(DEATH_B, 1024 * 1024).replace(b"\r\n", b"\n")
    require(digest(profile) == PROFILE_B, "P38")
    sources = ((name, io.BytesIO(content)) for name, content in jars.items())
    return collect(sources), profile


def inputs(args):
    if args.from_repo:
        require(args.companions is None and args.death_config is None, "P35")
        return repository(HOME.parent)
    require(args.companions is not None and args.death_config is not None, "P35")
    selected = select(args.companions)
    require(regular(args.death_config) and 0 < args.death_config.stat().st_size <= 1024 * 1024, "P30")
    return selected, args.death_config.read_bytes()


def select(folder):
    return collect((p.name, p) for p in folder.glob("*.jar"))


def collect(sources):
    choices = {}
    names = {}
    for filename, source in sources:
        if isinstance(source, Path):
            require(regular(source) and source.is_file(), "P03")
        mods = inspect_jar(source)
        matches = [mid for mid in mods if mid in NEEDED]
        if not matches:
            continue
        mid = matches[0]
        require(mid not in choices and len(mods) == 1 and
                re.fullmatch(r"[a-zA-Z0-9._+-]{1,100}\.jar", filename), "P04")
        choices[mid] = (mods[mid], source)
        names[mid] = filename
    require(set(choices) == set(NEEDED), "P05")
    dependencies({**choices, "luckygroundwork": ("0.9.8", None)})
    require(choices["frostbases"][0] != "0.9.0", "P06")
    with zipfile.ZipFile(choices["frostdeath"][1]) as z:
        import tomllib
        mods = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))
        require(any(link.get("modId") == "corpse" and link.get("versionRange") == "[1.21.1-1.1.22]"
                    for link in mods["dependencies"]["frostdeath"]), "P07")
    return {names[mid]: f.read_bytes() if isinstance(f, Path) else f.getvalue()
            for mid, (_, f) in choices.items()}


def calendar(days, at):
    require(10 <= days <= 15, "P08")
    if at is not None:
        require(re.fullmatch(r"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:Z|[+-]\d\d:\d\d)", at), "P08")
        if not at.endswith("Z"):
            hour, minute = int(at[-5:-3]), int(at[-2:])
            require(0 <= minute < 60 and (hour < 18 or (hour == 18 and minute == 0)), "P08")
        try:
            date = datetime.fromisoformat(at)
        except ValueError as ex:
            raise CheckError("P08") from ex
        now = datetime.now(date.tzinfo)
        require(date.tzinfo is not None and now < date <= now + timedelta(days=60), "P08")
    return (f"mode={'campaign' if at else 'standby'}\ndays={days}\nfinal-at={at or 'manual'}\n"
            "map-revision=0\noffset-east=0\noffset-south=0\n").encode("ascii")


def rebuild(source, dest, changes, remove):
    # All archive names come from a verified input or a fixed allowlist. No source tree extraction.
    with zipfile.ZipFile(source) as src, zipfile.ZipFile(dest, "x", allowZip64=True) as out:
        names = {p.filename for p in src.infolist()}
        require(len(names) == len(src.infolist()) and remove <= names, "P09")
        output = (names - remove) | changes.keys()
        require(len({s.casefold() for s in output}) == len(output), "P10")
        for key in sorted(output):
            require(not key.startswith("/") and "\\" not in key and ".." not in key.split("/"), "P11")
            meta = zipfile.ZipInfo(key, (2026, 12, 29, 0, 0, 0))
            meta.create_system = 0
            if key in changes:
                out.writestr(meta, changes[key])
            else:
                with src.open(key) as reader, out.open(meta, "w") as writer:
                    shutil.copyfileobj(reader, writer, 1024 * 1024)


def profile_guard(profile):
    # The package stays pinned. NightConfig writes section indentation and comments
    # to the installed TOML on first load, so hashing that copy breaks a second boot.
    # Parse only the simple scalar grammar actually used by Corpse 1.1.22.
    import tomllib
    try:
        table = tomllib.loads(profile.decode("utf-8-sig"))
    except (ValueError, UnicodeError) as err:
        raise CheckError("P34") from err
    entries = []

    def collect(dct, scope):
        for key, value in dct.items():
            require(re.fullmatch(r"[a-z][a-z0-9_]*", key) is not None, "P34")
            name = scope + key
            if type(value) is dict:
                require(dct[key], "P34")
                entries.append("[" + name + "]")
                collect(value, name + ".")
            else:
                require(type(value) in (bool, int), "P34")
                entries.append(name + "=" + str(value).lower())
    collect(table, "")
    require("corpse.access.only_owner=true" in entries and "corpse.access.skeleton=false" in entries
            and "death_storage_duration=0" in entries, "P34")
    expected = ",".join("'" + s + "'" for s in entries)
    code = r"""
    function Assert-FrostStorageSettings([string]$Path) {
        $item = Get-Item -LiteralPath $Path -Force
        if ($item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) -or $item.Length -gt 1MB) { throw 'FW30 P14' }
        if ((Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash -eq '__PIN__') { return }
        $keys = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
        $group = ''
        foreach ($raw in [IO.File]::ReadAllLines($item.FullName,[Text.UTF8Encoding]::new($false,$true))) {
            $line = ($raw -csplit '#',2)[0].Trim([char[]]@(9,32))
            if (!$line) { continue }
            if ($line -cmatch '^\[([a-z][a-z0-9_]*(?:\.[a-z][a-z0-9_]*)*)\]$') {
                $group = $Matches[1] + '.'
                $name = $line
            } elseif ($line -cmatch '^([a-z][a-z0-9_]*)[ \t]*=[ \t]*(true|false|0|-?[1-9][0-9]*)$') {
                $name = $group + $Matches[1] + '=' + $Matches[2]
            } else { throw 'FW30 P34' }
            if (!$keys.Add($name)) { throw 'FW30 P34' }
        }
        if (!$keys.SetEquals([string[]]@(__RULES__))) { throw 'FW30 P34' }
    }
    $profileSeed = Join-Path $root 'config-defaults/corpse-server.toml'
    Assert-FrostDigest $profileSeed '__PIN__'
    foreach ($folder in 'defaultconfigs','config','Frost1211/serverconfig') {
        $dest = Join-Path $runtime $folder
        if (!(Test-Path -LiteralPath $dest)) { [void](New-Item -ItemType Directory -Path $dest -Force) }
        if ((Get-Item -LiteralPath $dest).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'FW30 P14' }
        $file = Join-Path $dest 'corpse-server.toml'
        if (!(Test-Path -LiteralPath $file)) { Copy-Item -LiteralPath $profileSeed -Destination $file }
        Assert-FrostStorageSettings $file
    }
"""
    return code.replace("__PIN__", digest(profile)).replace("__RULES__", expected)


def prepare_server(src, backend, shared, code, settings, profile):
    def edit(key, a, b):
        old = changes.get(key)
        if old is None:
            old = member(src, key, 1024 * 1024)
        buf = old.decode("utf-8-sig")
        require(buf.count(a) == 1, "P12")
        changes[key] = buf.replace(a, b).encode("utf-8-sig")

    def pins(names):
        return ",".join("'" + k + "'" for k in sorted(names))

    additions = {**shared, SERVER: code}
    changes = {BASE: backend, **additions}
    require(not (set(src.namelist()) - REMOVE) & set(additions), "P13")
    for script in ("Start-DeepWinter.ps1", "server.ps1"):
        edit(script, "'FrostBases-0.9.0.jar','FrostMarket.jar'", pins(additions))
    edit("server.ps1", "'-Dfrost.fjord=true'",
         "'-Dfrost.fjord=true' '-Dfrost.death.copy=true' '-Dfrost.market.direction=true'")
    edit("server.ps1", "    if(!$PrepareOnly){", profile_guard(profile) + "    if(!$PrepareOnly){")
    lock = json.loads(member(src, "mods.lock.json", 1048576).decode("utf-8-sig"))
    require(all(v["file"] != CORPSE["file"] for v in lock), "P15")
    changes["mods.lock.json"] = data(lock + [CORPSE])
    current = member(src, "SHA256SUMS.txt", 1048576).decode("utf-8-sig").splitlines()
    kept = [row for row in current if row and row.split()[-1] not in REMOVE | {BASE}]
    updates = [digest(v) + "  " + k for k, v in sorted(additions.items())]
    changes["SHA256SUMS.txt"] = ("\n".join([digest(backend) + "  " + BASE, *kept, *updates]) + "\n").encode()
    changes[CONFIG + "corpse-server.toml"] = profile
    changes[CONFIG + "fw-season.properties"] = settings
    changes[CONFIG + "fw-encounters.properties"] = (HOME / "examples/fw-encounters.properties").read_bytes()
    return changes


def validate_pair(folder, version, info, index):
    with zipfile.ZipFile(folder / f"FrostWar-{version}-Guest.mrpack") as guest, \
            zipfile.ZipFile(folder / f"FrostWar-{version}-Server-Setup.zip") as server:
        require(not any(name.casefold().endswith((SERVER.casefold(), ARCHIVE.casefold()))
                        for name in guest.namelist()), "P16")
        require(SERVER in server.namelist() and ARCHIVE not in server.namelist(), "P17")
        launch = member(server, "server.ps1", 1024 * 1024).decode("utf-8-sig")
        profile = member(server, CONFIG + "corpse-server.toml", 1048576)
        require(launch.count(profile_guard(profile)) == 1, "P34")
        for flag in ("frost.fjord", "frost.death.copy", "frost.market.direction"):
            require(launch.count(f"'-D{flag}=true'") == 1 and launch.count("-D" + flag + "=") == 1, "P33")
        client_jars = {p[len(MODS):] for p in guest.namelist() if p.startswith(MODS)}
        require({f for f in server.namelist() if f.endswith(".jar")} == client_jars | {SERVER}, "P18")
        mods = {entry["file"]: entry["sha256"].lower() for entry in index["mods"]}
        require(len(mods) == len(index["mods"]) and SERVER not in mods, "P19")
        seen = set()
        for name in sorted(client_jars):
            a = guest.read(MODS + name)
            require(digest(a) == mods[name] == digest(server.read(name)), "P20")
            ids = inspect_jar(io.BytesIO(a))
            require(not (seen & ids.keys()) and not (set(ids) & {"fwseasonserver", "localqa", "flight11"}), "P21")
            seen.update(ids)
        require(set(NEEDED) | {"luckygroundwork", "frostseason"} <= seen, "P22")
        require(digest(server.read(SERVER)) == info["server"] and mods[COMMON] == info["common"]
                and mods[BASE] == info["patched"], "P23")
        # No client may carry a file from the server-only namespace, even if renamed.
        for path in guest.namelist():
            if path.lower().endswith(".jar"):
                with zipfile.ZipFile(io.BytesIO(guest.read(path))) as jar:
                    require(not any(k.startswith(("fw/server/", "fwserver/")) for k in jar.namelist()), "P24")
        listed = json.loads(guest.read(INDEX).decode("utf-8-sig"))
        require(listed["versionId"] == version, "P25")
        external = {v["path"].split("/")[-1] for v in listed["files"] if v["path"].startswith("mods/")}
        require(client_jars | external == set(mods) and not external & client_jars, "P26")
        require({v["file"] for v in json.loads(server.read("mods.lock.json"))} == external, "P27")
        require({guest.filename, server.filename} ==
                {str(folder / v["file"]) for v in index["artifacts"]}, "P28")
        for artifact in index["artifacts"]:
            require(entry(folder / artifact["file"]) == artifact, "P28")


def assemble(args, folder):
    manifest = stock(args.source)
    version = args.version
    require(re.fullmatch(r"\d+\.\d+\.\d+", version), "P29")
    info, files = kit(True)
    selected, profile = inputs(args)
    settings = calendar(args.days, args.final_at)
    shared = {**selected, COMMON: files[COMMON]}
    server = args.source / "FrostWar-0.9.16-Server-Setup.zip"
    guest = args.source / "FrostWar-0.9.16-Guest.mrpack"
    output = "FrostWar-" + version
    guest_out = folder / (output + "-Guest.mrpack")
    server_out = folder / (output + "-Server-Setup.zip")
    with zipfile.ZipFile(server) as s, zipfile.ZipFile(guest) as g:
        base = member(s, BASE, 16000000)
        require(base == member(g, MODS + BASE, 16000000), "P31")
        patched = overlay(base, info)
        patch = prepare_server(s, patched, shared, files[SERVER], settings, profile)
        if args.w07:
            supplies = CONFIG + SUPPLY_FILE
            require(supplies not in s.namelist(), "P33")
            market = next(buf for buf in selected.values() if "frostmarket" in inspect_jar(io.BytesIO(buf)))
            supports_supplies(io.BytesIO(market))
            patch[supplies] = SUPPLIES
        idx = json.loads(member(g, INDEX, 1048576).decode("utf-8-sig"))
        idx["versionId"] = version
        idx["files"].append({
            "path": "mods/" + CORPSE["file"], "hashes": {k: CORPSE[k] for k in ("sha512", "sha1")},
            "env": {"client": "required", "server": "required"}, "downloads": [CORPSE["url"]],
            "fileSize": CORPSE["size"]})
    changes = {MODS + k: v for k, v in {**shared, BASE: patched}.items()}
    changes[INDEX] = data(idx)
    rebuild(guest, guest_out, changes, {MODS + name for name in REMOVE})
    rebuild(server, server_out, patch, REMOVE)
    rows = [ref for ref in manifest["mods"] if ref["file"] not in REMOVE | {BASE}]
    rows.extend({"file": k, "bytes": len(v), "sha256": digest(v)} for k, v in {**shared, BASE: patched}.items())
    rows.append({"file": CORPSE["file"], "bytes": CORPSE["size"],
                 "sha256": "3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f"})
    manifest.update(version=version, artifacts=[entry(guest_out), entry(server_out)], mods=sorted(rows, key=lambda x:x["file"]))
    (folder / (output + "-manifest.json")).write_bytes(data(manifest))
    validate_pair(folder, version, info, manifest)
    return len(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("--source", "--output"):
        parser.add_argument(key, required=True, type=Path)
    parser.add_argument("--from-repo", action="store_true", help="use the pinned B releases in the same source tree")
    parser.add_argument("--companions", type=Path, help="directory with reviewed companion JARs")
    parser.add_argument("--death-config", type=Path, help="corpse-server.toml for those companions")
    parser.add_argument("--version", default="0.9.16")
    parser.add_argument("--days", type=int, default=12)
    parser.add_argument("--w07", action="store_true", help="seed W07 market switches for a fresh server")
    parser.add_argument("--final-at", help="ISO 8601 with seconds and explicit offset. Omit for standby.")
    args = parser.parse_args()
    try:
        out = args.output.absolute()
        require(not out.exists() and all(regular(p) for p in (out, *out.parents)), "P32")
        out.parent.mkdir(exist_ok=True, parents=True)
        with tempfile.TemporaryDirectory(dir=out.parent, prefix="fw-") as tmp:
            stage = Path(tmp) / "pair"
            stage.mkdir()
            mods = assemble(args, stage)
            require(not out.exists(), "P32")
            stage.rename(out)
    except CheckError as error:
        print("FW30 CHECK", str(error))
        return 2
    except Exception:
        print("FW30 CHECK P00")
        return 3
    print("FW30 PAIR OK", args.version, mods, "campaign" if args.final_at else "standby")
    return 0


if __name__ == "__main__":
    sys.exit(main())
