"""Produce matching FROST WAR 0.9.9 packs from the verified release 0.9.8."""
import hashlib
import json
from pathlib import Path
import shutil
import sys
import tomllib
from zipfile import ZipFile, ZipInfo

VERSION = "0.9.9"
PREFIX = f"FrostWar-{VERSION}-Magpie-"
MODS = ("LastStitch.jar", "EntrActe.jar", "FrostTheatre.jar")
IDS = ("stitch", "entracte", "frosttheatre")
OLD = "FrostWar-0.9.8-Lodge-"
PINS = {
    "Guest.mrpack": "ECC002FCB1F440FA624F669EC648CB293480E8670A8D78624A8886B93682F0C8",
    "Server-Setup.zip": "DD83EAA797F2015AFF5A3023AEBA7EAA41BB11D8363DD1225902D3F478FD8B97",
    "manifest": "B9B4A4A56A694D25A37C2C6AF259D1F9DAF0D895B89B785FE5DBFD4A8A3D708F",
}

def digest(p):
    with p.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest().upper()

def sha(b):
    return hashlib.sha256(b).hexdigest().upper()

def check(ok, message):
    if not ok:
        raise ValueError(message)

def js(v):
    return (json.dumps(v, indent=2, ensure_ascii=False) + "\n").encode()

def once(s, old, new):
    check(s.count(old) == 1, "Changed baseline script: " + old)
    return s.replace(old, new)

def launcher(data, entry):
    s = data.decode("utf-8-sig").replace("\r\n", "\n")
    s = once(s, "[switch]$Party,", r"""[switch]$Party,
    [switch]$Magpie,""")
    s = once(s, "$root=$PSScriptRoot", r"""$root=$PSScriptRoot
if($Party -and $Magpie){throw 'Magpie Theatre is available only in the campaign.'}""")
    if entry == "Start-DeepWinter.ps1":
        s = once(s, "'LuckyGroundwork.jar','FrostNorthernAtlas.jar','FrostLynx.jar'",
                 "'LuckyGroundwork.jar','FrostNorthernAtlas.jar','FrostLynx.jar','LastStitch.jar','EntrActe.jar','FrostTheatre.jar'")
        s = once(s, "-Party:$Party -PrepareOnly:", "-Party:$Party -Magpie:$Magpie -PrepareOnly:")
    else:
        s = once(s, "    if(!(Test-Path server.properties)){", r"""    foreach($name in 'LastStitch.jar','EntrActe.jar','FrostTheatre.jar'){
        $lines=@(Get-Content "$root/SHA256SUMS.txt" | Where-Object { $_ -match ("  "+[regex]::Escape($name)+"$") })
        if($lines.Count -ne 1){throw "Missing checksum for $name"}
        $pin=($lines[0] -split ' ')[0]
        Assert-FrostDigest "$root/$name" $pin
        if(!(Test-Path -LiteralPath "mods/$name")){Copy-Item -LiteralPath "$root/$name" -Destination mods}
        Assert-FrostDigest "mods/$name" $pin
    }
    if(!(Test-Path server.properties)){""")
        s = once(s, "        & $java $modeArg -Xms512m", r"""        $magpieArg=if($Magpie){'-Dfrost.magpie=true'}else{'-Dfrost.magpie=false'}
        & $java $modeArg $magpieArg -Xms512m""")
    return s.replace("\n", "\r\n").encode("ascii")

def archive(original, output, replacements, additions):
    with ZipFile(original) as src, ZipFile(output, "x") as out:
        names = src.namelist()
        existing = set(names)
        check(len(existing) == len(names) and not existing.intersection(additions), "Bad ZIP inventory")
        check(not set(replacements).difference(existing), "Missing entries")
        for name in sorted(existing | set(additions)):
            entry = ZipInfo(name, (2000, 1, 1, 0, 0, 0))
            entry.create_system = 0
            if name in replacements:
                out.writestr(entry, replacements[name])
            elif name in additions:
                out.writestr(entry, additions[name])
            else:
                with src.open(name) as a, out.open(entry, "w") as b:
                    shutil.copyfileobj(a, b, 1024 * 1024)

def main(base, jars, output):
    oldpath = base / "FrostWar-0.9.8-manifest.json"
    check(digest(oldpath) == PINS["manifest"], "Wrong v0.9.8 manifest")
    manifest = json.loads(oldpath.read_bytes())
    for name in ("Guest.mrpack", "Server-Setup.zip"):
        check(digest(base / (OLD + name)) == PINS[name], "Wrong baseline " + name)
    mods = {name:(jars/name).read_bytes() for name in MODS}
    for name, mod_id in zip(MODS, IDS):
        with ZipFile(jars/name) as jar:
            mod, = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))["mods"]
            check(mod["modId"] == mod_id and mod["version"] == VERSION, "Wrong built mod metadata")
    manifest.update(version=VERSION, base="v0.9.8", artifacts=[])
    manifest["firstPartyMods"] += [dict(file=n, sha256=sha(b)) for n,b in mods.items()]
    output.mkdir(parents=True, exist_ok=True)
    check(not any(output.iterdir()), "Output must be empty")
    guest = output / (PREFIX + "Guest.mrpack")
    server = output / (PREFIX + "Server-Setup.zip")
    with ZipFile(base/(OLD+"Guest.mrpack")) as z:
        index = json.loads(z.read("modrinth.index.json"))
    index.update(versionId=VERSION, name="FROST WAR: Magpie Theatre", summary="Magpie, puppets, and two victory prizes.")
    archive(base/(OLD+"Guest.mrpack"), guest, {"modrinth.index.json":js(index)}, {"overrides/mods/"+n:b for n,b in mods.items()})
    with ZipFile(base/(OLD+"Server-Setup.zip")) as z:
        pins = "".join(f'{o["sha256"]}  {o["file"]}\n' for o in manifest["firstPartyMods"]).encode("ascii")
        changes = {n:launcher(z.read(n),n) for n in ("server.ps1","Start-DeepWinter.ps1")}
        old_readme = z.read("README.md").decode("utf-8-sig")
        play = Path(__file__).with_name("PLAY.md").read_text(encoding="utf-8-sig")
    changes.update({"SHA256SUMS.txt":pins, "README.md":(play+"\n\n"+old_readme).encode()})
    archive(base/(OLD+"Server-Setup.zip"), server, changes, mods)
    for p in (server, guest):
        manifest["artifacts"].append(dict(file=p.name, bytes=p.stat().st_size, sha256=digest(p)))
    outjson = output/f"FrostWar-{VERSION}-manifest.json"
    outjson.write_bytes(js(manifest))
    with ZipFile(guest) as g, ZipFile(server) as s:
        for name in manifest["firstPartyMods"]:
            check(sha(g.read("overrides/mods/"+name["file"])) == name["sha256"] ==
                  sha(s.read(name["file"])), "Client and server JAR mismatch: "+name["file"])
    sums = "".join(f"{digest(p)}  {p.name}\n" for p in (guest,server,outjson))
    (output/"SHA256SUMS.txt").write_text(sums, encoding="ascii", newline="\n")
    print(sums, end="")

if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <release-0.9.8> <built-jars> <empty-output>")
    main(*map(Path,sys.argv[1:]))