"""Install the campaign module on a stopped staging copy. Python 3.11+, no network."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import re
import sys
import tempfile
import tomllib
import zipfile

HOME = Path(__file__).resolve().parent
COMMON = "FrostSeason.jar"
SERVER = "FrostSeasonServer.jar"
BASE = "LuckyGroundwork.jar"
DELTA = "groundwork.zip"
FIXED_916 = "9a415e5d1064fda3a98c3be2a540042fcde3201373f6d00efac722d95175e621"
ARCHIVE = "SPOILERS-Season.zip"
TOML = "META-INF/neoforge.mods.toml"


class CheckError(Exception):
    pass


def require(test, code):
    if not test:
        raise CheckError(code)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def checksum(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def regular(path):
    # Include junctions and files redirected through reparse points on Windows.
    try:
        return not path.is_symlink() and not (getattr(path.lstat(), "st_file_attributes", 0) & 0x400)
    except FileNotFoundError:
        return not path.is_symlink()


def member(z, name, maximum):
    choices = [e for e in z.infolist() if e.filename.casefold() == name.casefold()]
    require(len(choices) == 1 and choices[0].filename == name, "I01")
    require(0 < choices[0].file_size <= maximum and not choices[0].flag_bits & 1, "I02")
    return z.read(choices[0])


def inspect_jar(source):
    with zipfile.ZipFile(source) as jar:
        if TOML not in jar.namelist():
            return {}
        meta = tomllib.loads(member(jar, TOML, 131072).decode("utf-8-sig"))
        mods = {}
        for mod in meta.get("mods", []):
            key = mod["modId"]
            require(key not in mods, "I03")
            mods[key] = mod.get("version", "")
        return mods


def check_common(data, version):
    require(inspect_jar(io.BytesIO(data)) == {"frostseason": version}, "I04")
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        paths = jar.namelist()
        require(len(set(paths)) == len(paths) and "fw/season/Season.class" in paths, "I05")
        require({"fw/season/TableScreen.class", "fw/season/Games.class", "fw/season/BreakSafety.class",
                 "fw/season/PackSlot.class", "fw/season/TableWire.class",
                 *(f"frostwar/table/{name}.class" for name in ("Table", "Mafia", "Minutes", "Shelter", "Round"))} <= set(paths), "I05")
        require(all(re.fullmatch(r"frostwar/table/(?:Table|Round|Mafia|Minutes|Shelter)(?:\$[A-Za-z0-9_$]+)?\.class", p) or
                    p.startswith(("fw/season/", "assets/frostseason/", "data/frostseason/")) or
                    p in (TOML, "META-INF/MANIFEST.MF", "pack.mcmeta", "frostseason.mixins.json") for p in paths), "I06")
        require(all(".." not in p and "\\" not in p and not p.endswith((".jar", ".zip")) for p in paths), "I06")


def load_delta(info, home):
    path = home / "dist" / DELTA
    require(regular(path) and 0 < path.stat().st_size <= 8000000 and checksum(path) == info["delta"], "G03")
    with zipfile.ZipFile(path) as patch:
        meta = json.loads(member(patch, "patch.json", 1048576))
        require(meta.get("version") == "0.9.8" and meta.get("base") == info["base"] == FIXED_916
                and meta.get("jar") == info["patched"], "G04")
        groups = {"groundwork/" + k for k in meta["classes"]}
        require(all(re.fullmatch(r"groundwork/(?:ui/)?[A-Za-z0-9_]+", g) for g in groups), "G05")
        files = {}
        for e in patch.infolist():
            if e.filename == "patch.json":
                continue
            name = e.filename
            require(re.fullmatch(r"groundwork/(?:ui/)?[a-zA-Z0-9_$]+\.class", name) and
                    name[:-6].split("$", 1)[0] in groups, "G06")
            content = member(patch, name, 1048576)
            require(content.startswith(b"\xca\xfe\xba\xbe"), "G07")
            files[name] = content
        require({"groundwork/TableRoom", "groundwork/Arena", "groundwork/TrustCampaign", "groundwork/CampaignLine",
                 "groundwork/FieldLuck"} <= groups and all(group + ".class" in files for group in groups), "G08")
    return groups, meta["stock"], files


def overlay(raw, info, home=HOME):
    if digest(raw) == info["patched"]:
        return raw
    require(digest(raw) == info["base"] == FIXED_916, "G02")
    groups, stock, files = load_delta(info, home)
    with zipfile.ZipFile(io.BytesIO(raw)) as jar:
        require(inspect_jar(io.BytesIO(raw)) == {"luckygroundwork": "0.9.8"}, "G09")
        checked = {}
        for e in jar.infolist():
            name = e.filename
            if e.is_dir():
                continue
            data = jar.read(e)
            if name.endswith(".class") and name[:-6].split("$", 1)[0] in groups:
                checked[name] = digest(data)
            else:
                require(name not in files, "G10")
                files[name] = data
        require(checked == stock, "G11")
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w") as jar:
        # Stored entries make the published digest independent of the local Deflate version.
        for name, data in sorted(files.items()):
            entry = zipfile.ZipInfo(name, (2026, 12, 29, 0, 0, 0))
            entry.create_system = 0
            jar.writestr(entry, data)
    result = out.getvalue()
    require(digest(result) == info["patched"], "G12")
    return result


def commit(changes, verify):
    temps, staged, done = [], [], []

    def stage(dest, content):
        with tempfile.NamedTemporaryFile(dir=dest.parent, prefix="fw_", suffix=".tmp", delete=False) as f:
            path = Path(f.name)
            temps.append(path)
            f.write(content)
            f.flush()
            os.fsync(f.fileno())
        require(checksum(path) == digest(content), "I29")
        return path

    try:
        for dest, data, old in changes:
            tmp = stage(dest, data)
            keep = stage(dest, old) if old is not None else None
            staged.append((tmp, dest, keep, digest(data)))
        for tmp, dest, keep, sha in staged:
            require(regular(dest) and regular(dest.parent), "I18")
            if keep is not None:
                # The only eligible replacement is the pinned base build.
                require(checksum(dest) == checksum(keep) == FIXED_916, "G02")
                tmp.replace(dest)
            elif os.name == "nt":
                tmp.rename(dest)
            else:
                os.link(tmp, dest)
            done.append((dest, keep, sha))
        verify()
    except BaseException:
        for dest, keep, sha in reversed(done):
            if regular(dest) and dest.is_file() and checksum(dest) == sha:
                if keep is None:
                    dest.unlink()
                else:
                    keep.replace(dest)
        raise
    finally:
        for tmp in temps:
            tmp.unlink(missing_ok=True)


def kit(server, home=HOME):
    info = json.loads((home / "KIT.json").read_text("utf-8-sig"))
    v = info["version"]
    require(info["schema"] == 2 and re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", v), "I07")
    load_delta(info, home)
    path = home / "dist" / COMMON
    require(regular(path) and 0 < path.stat().st_size <= 96000000 and checksum(path) == info["common"], "I08")
    public = path.read_bytes()
    require(digest(public) == info["common"], "I08")
    check_common(public, v)
    files = {COMMON: public}
    if server:
        private = home / ARCHIVE
        require(regular(private) and 0 < private.stat().st_size <= 96000000 and checksum(private) == info["archive"], "I09")
        with zipfile.ZipFile(private) as z:
            require(z.namelist() == ["dist/" + SERVER] and not z.comment, "I09")
            code = member(z, "dist/" + SERVER, 64000000)
        require(digest(code) == info["server"] and
                inspect_jar(io.BytesIO(code)) == {"fwseasonserver": v}, "I10")
        with zipfile.ZipFile(io.BytesIO(code)) as jar:
            names = jar.namelist()
            require(len(set(names)) == len(names) and not jar.comment and all(
                    re.fullmatch(r"fw/server/[A-Za-z0-9_$]+\.class|fwserver/[A-Za-z0-9_]+\.json", n)
                    or n in (TOML, "META-INF/MANIFEST.MF") for n in names), "I10")
            manifest = tomllib.loads(jar.read(TOML).decode("utf-8-sig"))
            require(any(e.get("modId") == "frostseason" and e.get("versionRange") == f"[{v}]" and
                        e.get("side") == "SERVER" for e in manifest["dependencies"]["fwseasonserver"]), "I11")
        files[SERVER] = code
    return info, files


def dependencies(entries, market=True):
    require(entries.get("luckygroundwork", (None,))[0] == "0.9.8", "I12")
    if market or "frostmarket" in entries:
        require("frostmarket" in entries, "I13")
        with zipfile.ZipFile(entries["frostmarket"][1]) as z:
            require("fw/market/MarketEvents.class" in z.namelist(), "I14")
            toml = tomllib.loads(member(z, TOML, 131072).decode("utf-8-sig"))
            require(any(d.get("versionRange") == "[0.9.8]" for d in toml["dependencies"]["frostmarket"]
                        if d.get("modId") == "luckygroundwork"), "I15")


def scan(mods):
    entries = {}
    seen = set()
    for path in mods.iterdir():
        if path.suffix.casefold() != ".jar":
            continue
        require(path.is_file() and regular(path) and path.name.casefold() not in seen, "I16")
        seen.add(path.name.casefold())
        for key, version in inspect_jar(path).items():
            require(key not in entries, "I17")
            entries[key] = (version, path)
    return entries


def client_files(root):
    # Check the usual launcher destinations, including an accidentally renamed resource pack.
    forbidden = {ARCHIVE.casefold(), SERVER.casefold()}
    for folder in (root, root / "mods", root / "resourcepacks"):
        if not folder.exists():
            continue
        require(regular(folder) and folder.is_dir(), "I26")
        for path in folder.iterdir():
            require(path.name.casefold() not in forbidden, "I26")
            if not path.is_file() or path.suffix.casefold() not in {".jar", ".zip", ".mrpack"}:
                continue
            require(regular(path), "I26")
            if not zipfile.is_zipfile(path):
                continue
            with zipfile.ZipFile(path) as archive:
                for key in archive.namelist():
                    name = key.replace("\\", "/").lstrip("/").casefold()
                    require(name.split("/")[-1] not in forbidden and not name.startswith(
                        ("fw/server/", "fwserver/", "src/fw/server/", "resources/fwserver/")), "I26")


def same_build(folders):
    # New client-only and server-only modules can coexist. A shared modId must refer to the same bytes.
    a, b = [scan(folder) for folder in folders]
    checked = set()
    for key in a.keys() & b.keys():
        if key in {"frostseason", "fwseasonserver", "luckygroundwork"}:
            continue  # These three are checked against the kit separately, including partial installs.
        first, second = a[key][1], b[key][1]
        if (first, second) not in checked:
            require(first.stat().st_size == second.stat().st_size and checksum(first) == checksum(second), "I33")
            checked.add((first, second))


def inspect_target(root, server, files, require_full, info):
    mods = root / "mods"
    require(all(regular(p) for p in [mods, root, *root.parents]) and mods.is_dir(), "I18")
    if server:
        require((root / "server.properties").is_file() and
                not (root / "options.txt").exists() and not (root / "servers.dat").exists(), "I19")
        cfg = (root / "server.properties").read_text("utf-8-sig")
        require(not re.search(r"(?m)^\s*(online-mode|enforce-secure-profile)\s*=\s*false\b", cfg, re.I), "I20")
    else:
        require(not (root / "server.properties").exists(), "I21")
    current = scan(mods)
    dependencies(current)
    require(current["luckygroundwork"][1].name == BASE, "G01")
    pin = checksum(mods / BASE)
    require(pin == info["patched"] or (not require_full and pin == info["base"]), "G02")
    require("flight11" not in current and "localqa" not in current, "I31")
    for code, name in (("frostseason", COMMON), ("fwseasonserver", SERVER)):
        if code in current:
            require(name in files and current[code][1].name == name, "I22")
        else:
            require(not (mods / name).exists(), "I23")
            if require_full:
                require(name not in files, "I24")
        if name in files and code in current:
            require(checksum(mods / name) == digest(files[name]), "I25")
    if not server:
        client_files(root)
    return mods


SUPPLIES = b"enabled=true\nkelp=true\nbrewing=true\ncontracts=true\n"
SUPPLY_FILE = "frostmarket/w07.properties"


def supports_supplies(source):
    # The market owns all of the offers and JEI. This only selects the four documented switches.
    with zipfile.ZipFile(source) as jar:
        require("fw/market/Supply.class" in jar.namelist(), "I41")


def supply_plan(root, check):
    path = root / "config" / SUPPLY_FILE
    for folder in (path.parent.parent, path.parent):
        require(regular(folder) and (not folder.exists() or folder.is_dir()), "I18")
    require(regular(path), "I18")
    supports_supplies(scan(root / "mods")["frostmarket"][1])
    if not path.exists():
        require(not check, "I42")
        return (path, SUPPLIES, None)
    # Never overwrite an operator's file, even if the requested switches differ.
    require(path.is_file() and path.stat().st_size <= 65536, "I43")
    needed = {"enabled", "kelp", "brewing", "contracts"}
    seen = set()
    for line in path.read_text("utf-8").splitlines():
        if not line.strip() or line.lstrip().startswith(("#", "!")):
            continue
        require("\\" not in line, "I43")
        pair = re.fullmatch(r"\s*([a-zA-Z0-9._-]+)(?:\s*[:=]\s*|\s+)(.*?)\s*", line)
        require(pair is not None, "I43")
        key, value = pair.groups()
        if key in needed:
            require(key not in seen and value.casefold() == "true", "I43")
            seen.add(key)
    require(seen == needed, "I43")
    return None


def install(targets, check_only=False, home=HOME, public_server=False, w07=False):
    require(bool(targets), "I27")
    info, all_files = kit(any(s for s, _ in targets) and not public_server, home)
    plans = []
    for server, root in targets:
        files = {name: data for name, data in all_files.items() if server or name == COMMON}
        mods = inspect_target(root, server, files, check_only, info)
        plans.append((mods, files))
    if len(targets) > 1:
        a, b = [root.resolve() for _, root in targets]
        require(not a.is_relative_to(b) and not b.is_relative_to(a), "I28")
        same_build([plan[0] for plan in plans])
    extra = []
    if w07:
        roots = [root for server, root in targets if server]
        require(len(roots) == 1, "I42")
        plan = supply_plan(roots[0], check_only)
        if plan:
            extra.append(plan)
    if check_only:
        return info
    changes = []
    for folder, files in plans:
        original = (folder / BASE).read_bytes()
        mapped = overlay(original, info, home)
        if mapped != original:
            changes.append((folder / BASE, mapped, original))
        for name, data in files.items():
            dest = folder / name
            if dest.exists():
                require(regular(dest) and checksum(dest) == digest(data), "I25")
            else:
                changes.append((dest, data, None))

    def verify():
        for (server, root), (_, files) in zip(targets, plans):
            inspect_target(root, server, files, True, info)
            if server and w07:
                supply_plan(root, True)

    made = []
    try:
        if extra:
            path = extra[0][0]
            for folder in (path.parent.parent, path.parent):
                if not folder.exists():
                    folder.mkdir()
                    made.append(folder)
                require(regular(folder) and folder.is_dir(), "I18")
        commit(changes + extra, verify)
    except BaseException:
        for folder in reversed(made):
            try:
                if regular(folder):
                    folder.rmdir()
            except OSError:
                pass
        raise
    return info


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server", type=Path, help="stopped dedicated staging root with server.properties and mods")
    parser.add_argument("--client", type=Path, help="clean client game folder with mods")
    parser.add_argument("--check", action="store_true", help="verify an installed pair without writing")
    parser.add_argument("--public-server", action="store_true", help="staging rehearsal only, omit the extension")
    parser.add_argument("--kit", action="store_true", help="verify the supplied archive without installing")
    parser.add_argument("--w07", action="store_true", help="enable or verify the server's W07 supplies, keeping operator files")
    opts = parser.parse_args()
    targets = [(side, Path(os.path.abspath(p))) for side, p in ((True, opts.server), (False, opts.client)) if p]
    try:
        if opts.kit:
            require(not targets and not opts.check and not opts.public_server and not opts.w07, "I30")
            info, _ = kit(True)
        else:
            require(not opts.public_server or opts.server, "I32")
            info = install(targets, opts.check, public_server=opts.public_server, w07=opts.w07)
    except CheckError as error:
        print("FW30 CHECK", str(error))
        return 2
    except Exception:
        print("FW30 CHECK I00")
        return 3
    print("FW30 OK", info["version"], "check" if opts.check or opts.kit else "install")
    return 0


if __name__ == "__main__":
    sys.exit(main())
