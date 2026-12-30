"""Verify the assembled pair and exercise failure cases. Only a temporary directory is modified."""
from __future__ import annotations

import argparse
from datetime import datetime, timedelta, timezone
import io
import json
import re
from pathlib import Path
import shutil
import sys
import tempfile
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import audit
import install
import release


def reject(code, fn, *args):
    try:
        fn(*args)
    except install.CheckError as issue:
        install.require(str(issue) == code, "T01")
        return
    raise install.CheckError("T02")


def dates():
    now = datetime.now(timezone.utc).replace(microsecond=0)
    future = (now + timedelta(days=12)).isoformat()
    for days in range(10, 16):
        install.require(b"mode=standby" in release.calendar(days, None), "T03")
        for date in (future, future[:-6] + "Z", future[:-6] + "-03:30", future[:-6] + "+05:00"):
            install.require(b"mode=campaign" in release.calendar(days, date), "T04")
    for date in ("", future[:-6], future[:-6] + "+18:01", future[:-6] + "-06:60",
                 future[:5] + "13" + future[7:], (now - timedelta(hours=1)).isoformat(),
                 (now + timedelta(days=61)).isoformat()):
        reject("P08", release.calendar, 12, date)
    for days in (9, 16):
        reject("P08", release.calendar, days, future)


def supplies(temp, jar):
    folder = temp / "switches"
    mods = folder / "mods"
    mods.mkdir(parents=True)
    (mods / "FrostMarket.jar").write_bytes(jar)
    target = folder / "config" / install.SUPPLY_FILE
    reject("I42", install.supply_plan, folder, True)
    install.require(install.supply_plan(folder, False) == (target, install.SUPPLIES, None), "T06")
    target.parent.mkdir(parents=True)
    for conflict in (b"", b"enabled=false", install.SUPPLIES + b"contracts=false\n",
                     install.SUPPLIES.replace(b"kelp=true", b"Kelp=true")):
        target.write_bytes(conflict)
        reject("I43", install.supply_plan, folder, False)
        install.require(target.read_bytes() == conflict, "T07")
    text = b"# existing file\n" + install.SUPPLIES.replace(b"=", b" = ") + b"custom=preserve\n"
    target.write_bytes(text)
    install.require(install.supply_plan(folder, True) is None and target.read_bytes() == text, "T08")


def repo_inputs(root, bundle, profile):
    # Reconstruct a small fixture from the installed pair. Never edit a real dist directory.
    reject("P35", release.inputs, argparse.Namespace(from_repo=True, companions=root, death_config=None))
    reject("P35", release.inputs, argparse.Namespace(from_repo=False, companions=root, death_config=None))
    stage = root / "repo"
    for rel in release.REPO_B:
        dest = stage / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        data = bundle.read(release.MODS + dest.name)
        dest.write_bytes(data)
        dest.with_suffix(".jar.sha256").write_text(install.digest(data) + "  " + dest.name + "\n", "ascii")
    config = stage / release.DEATH_B
    config.parent.mkdir(parents=True, exist_ok=True)
    config.write_bytes(profile.replace(b"\n", b"\r\n"))
    market = stage / "37-market/dist/FrostMarket.jar"
    extra = market.with_name("unrelated.jar")
    extra.write_bytes(b"not shipped")
    expected = release.repository(release.HOME.parent)
    install.require(release.repository(stage) == expected and expected[1] == profile, "T15")
    install.require(set(expected[0]) == {Path(k).name for k in release.REPO_B}, "T16")
    note = market.with_suffix(".jar.sha256")
    raw = note.read_bytes()
    note.write_bytes(raw.replace(b"FrostMarket.jar", b"different.jar"))
    reject("P37", release.repository, stage)
    note.write_bytes(raw)
    config.write_bytes(profile + b"# edited\n")
    reject("P38", release.repository, stage)
    config.write_bytes(profile)
    market.write_bytes(b"bad")
    reject("P37", release.repository, stage)
    note.write_text(install.digest(b"bad") + "  FrostMarket.jar\n", "ascii")
    reject("P37", release.repository, stage)
    note.rename(stage / "missing")
    reject("P36", release.repository, stage)


def check(folder, version, root, from_repo=False):
    info, files = install.kit(True)
    index = json.loads((folder / f"FrostWar-{version}-manifest.json").read_text("utf-8-sig"))
    install.require(index["version"] == version, "T05")
    release.validate_pair(folder, version, info, index)
    with zipfile.ZipFile(folder / f"FrostWar-{version}-Server-Setup.zip") as server:
        profile = server.read(release.CONFIG + "corpse-server.toml")
        rule = release.profile_guard(profile)
        install.require(install.digest(profile) in rule and "only_owner=true" in rule, "T14")
        reject("P34", release.profile_guard, b"")
        reject("P34", release.profile_guard, profile + b"\n[corpse]\n")
        reject("P34", release.profile_guard, (b"death_storage_duration = 0\n"
                                              b"[corpse.access]\nonly_owner = false\nskeleton = false\n"))

    guest = root / "guest"
    mods = guest / "mods"
    packs = guest / "resourcepacks"
    packs.mkdir(parents=True)
    mods.mkdir()
    with zipfile.ZipFile(folder / f"FrostWar-{version}-Guest.mrpack") as bundle:
        if from_repo:
            repo_inputs(root, bundle, profile)
        # Only known, already-verified filenames enter the fixture.
        for name in (install.BASE, install.COMMON):
            (mods / name).write_bytes(bundle.read(release.MODS + name))
        for name in bundle.namelist():
            if name.startswith(release.MODS) and name.endswith(".jar"):
                buf = bundle.read(name)
                if "frostmarket" in install.inspect_jar(io.BytesIO(buf)):
                    supplies(root, buf)
        install.require(not any(name.endswith(install.SUPPLY_FILE) for name in bundle.namelist()), "T09")
    install.client_files(guest)
    rogue = packs / "pack.zip"
    shutil.copyfile(install.HOME / install.ARCHIVE, rogue)
    reject("I26", install.client_files, guest)
    rogue.rename(root / "bad-pack")
    rogue = mods / "local.jar"
    rogue.write_bytes(files[install.SERVER])
    reject("I26", install.client_files, guest)
    rogue.rename(root / "bad-module")

    other = root / "server"
    other.mkdir()
    first = mods / "example.jar"
    second = other / first.name
    with zipfile.ZipFile(first, "w") as fixture:
        fixture.writestr(install.TOML, '[[mods]]\nmodId="sample"\nversion="1"\n')
    shutil.copyfile(first, second)
    install.same_build((mods, other))
    with zipfile.ZipFile(second, "a") as fixture:
        fixture.writestr("revision", "2")
    reject("I33", install.same_build, (mods, other))
    log = root / "startup.log"
    log.write_text("[Server CHAT] FW30 MODULE OK\nFW30 LINK OK\n", "utf-8")
    reject("L04", audit.audit, log, True)
    log.write_text("FW30 MODULE OK\nFW30 STANDBY\nFW30 LINK OK\n", "utf-8")
    reject("L03", audit.audit, log, True)
    ready = ("LUCKY INTEGRATED READY\nFROST ROTATION READY\nFROST FIELD READY\nFW30 W07 READY\n"
             "FROST TABLE READY\nFW30 READY\nFW30 MODULE OK\nFW30 STANDBY\n"
             "THEATRE CAMPAIGN READY\nSNOW THEATRE READY\nDone (\n")
    log.write_text(ready + "[Server CHAT] FW30 ORDERS READY\n", "utf-8")
    audit.audit(log, False)
    reject("L06", audit.audit, log, False, False, other)
    settings = other / "config" / "fw-season.properties"
    settings.parent.mkdir()
    settings.write_bytes(b"\xef\xbb\xbfmode=standby\r\n")
    stamp = "FW30 CONFIG " + install.checksum(settings) + "\n"
    log.write_text(ready + "[Server CHAT] " + stamp, "utf-8")
    reject("L06", audit.audit, log, False, False, other)
    log.write_text(ready + stamp, "utf-8")
    audit.audit(log, False, False, other)
    settings.write_bytes(b"mode=campaign\n")
    reject("L06", audit.audit, log, False, False, other)
    log.write_text(ready + "[Server CHAT] FW30 ORDERS READY\n", "utf-8")
    reject("L21", audit.audit, log, False, True)
    log.write_text(ready + "FW30 ORDERS READY\n", "utf-8")
    audit.audit(log, False, True)
    e = "FROST TABLE IDLE seats=0 desk="
    for wrong in ("", "[Server CHAT] " + e + "READY", e + "CHECK", e + "LEGACY", e + "PENDING",
                  e + "READY\n" + e + "PENDING", "FROST TABLE PLAY seats=0 desk=READY"):
        log.write_text(ready + wrong + "\n", "utf-8")
        reject("L07", audit.audit, log, False, False, None, True)
    log.write_text(ready + e + "PENDING\n" + e + "READY\n", "utf-8")
    audit.audit(log, False, False, None, True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pair", required=True, type=Path)
    parser.add_argument("--version", default="0.9.16")
    parser.add_argument("--from-repo", action="store_true", help="also check the tested B release inputs")
    args = parser.parse_args()
    try:
        install.require(re.fullmatch(r"\d+\.\d+\.\d+", args.version), "P29")
        dates()
        with tempfile.TemporaryDirectory(dir=args.pair.absolute().parent, prefix="verification-") as tmp:
            check(args.pair.absolute(), args.version, Path(tmp), args.from_repo)
    except install.CheckError as issue:
        print("FW30 CHECK", issue)
        return 2
    except Exception:
        print("FW30 CHECK T00")
        return 3
    print("FW30 PAIR TESTS OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
