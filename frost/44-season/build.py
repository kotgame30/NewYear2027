"""Build the common mod with JDK 21 and an installed NeoForge 21.1.268 client.

Only the mod's own sources are packaged. Input mods are compile-time dependencies.
"""
import argparse
import hashlib
import sys
import io
import re
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import tomllib
import zipfile

HERE = Path(__file__).resolve().parent
NEO = "21.1.268"
MC = "1.21.1-20240808.144430"


def require(ok, message):
    if not ok:
        raise ValueError(message)


def binaries(mods):
    selected = {}
    accept = {"luckygroundwork", "frostmarket", "geckolib", "travelersbackpack", "frostbases", "frostdeath", "weather2"}
    for path in sorted(mods.glob("*.jar")):
        with zipfile.ZipFile(path) as z:
            name = "META-INF/neoforge.mods.toml"
            if name not in z.namelist():
                continue
            meta = tomllib.loads(z.read(name).decode("utf-8-sig"))
            for entry in meta.get("mods", []):
                key = entry["modId"]
                if key not in accept:
                    continue
                require(key not in selected, "duplicate " + key)
                selected[key] = path
                if key == "luckygroundwork":
                    require(entry["version"] == "0.9.8", "expected LuckyGroundwork 0.9.8")
                if key == "frostmarket":
                    require("fw/market/MarketEvents.class" in z.namelist(), "MarketEvents API 1 required at compile time")
    require("luckygroundwork" in selected and "frostmarket" in selected, "compile against #65 and LuckyGroundwork")
    require("weather2" in selected, "compile against Weather2 from the target campaign")
    with zipfile.ZipFile(selected["luckygroundwork"]) as binary:
        require("groundwork/CampaignLine.class" in binary.namelist() and "groundwork/TableRoom.class" in binary.namelist(), "apply the campaign layer first")
    return list(selected.values())


def classpath(libraries, mods):
    neodir = libraries / "net/neoforged/neoforge" / NEO
    heads = [neodir / f"neoforge-{NEO}-{kind}.jar" for kind in ("client", "universal")]
    heads.append(libraries / "net/minecraft/client" / MC / f"client-{MC}-srg.jar")
    require(all(p.is_file() for p in heads), "client libraries for NeoForge 21.1.268 required")
    others = []
    for p in sorted(libraries.rglob("*.jar")):
        if p.is_relative_to(neodir) or p.is_relative_to(libraries / "net/minecraft"):
            continue
        if p.name.endswith(("-sources.jar", "-javadoc.jar")):
            continue
        others.append(p)
    return os.pathsep.join(p.as_posix() for p in heads + others + binaries(mods))


def write_jar(classes, resources, target):
    entries = {"META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\n\r\n"}
    for root in (classes, resources):
        for f in root.rglob("*"):
            if not f.is_file():
                continue
            name = f.relative_to(root).as_posix()
            require(not f.is_symlink() and name not in entries, "ambiguous input")
            data = f.read_bytes()
            if name.endswith((".toml", ".json", ".mcmeta")):
                data = data.replace(b"\r\n", b"\n")
            entries[name] = data
    with zipfile.ZipFile(target, "w") as archive:
        for name, data in sorted(entries.items()):
            inf = zipfile.ZipInfo(name, (2026, 12, 29, 0, 0, 0))
            inf.create_system = 0
            inf.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(inf, data)


def build(root, jdk, cp, output, label="FrostSeason"):
    output.mkdir(exist_ok=True, parents=True)
    suffix = ".exe" if os.name == "nt" else ""
    javac = jdk / "bin" / ("javac" + suffix)
    require(javac.is_file() and 'JAVA_VERSION="21.' in (jdk / "release").read_text("utf8"), "JDK 21 required")
    sources = [p for p in sorted((root / "src").rglob("*.java")) if p.is_file()]
    if label == "FrostSeason":
        table = sorted((root / "table" / "src").rglob("*.java"))
        require({p.stem for p in table} == {"Mafia","Minutes","Round","Shelter","Table"}, "unexpected round sources")
        sources.extend(table)
    require(bool(sources), "sources not found")
    dest = output / (label + ".jar")
    with tempfile.TemporaryDirectory(dir=output, prefix="compile-") as name:
        temp = Path(name)
        classes = temp / "classes"
        classes.mkdir()
        args = ["--release", "21", "-encoding", "UTF-8", "-proc:none", "-g:none", "-classpath", cp,
                "-d", classes.as_posix(), *(p.as_posix() for p in sources)]
        require(all('"' not in s and "\n" not in s for s in args), "invalid path")
        argfile = temp / "compile.args"
        argfile.write_text("\n".join('"' + a + '"' for a in args), "utf8")
        env = os.environ.copy()
        env.update(TEMP=str(temp), TMP=str(temp), TMPDIR=str(temp))
        subprocess.run([javac, "-J-Xmx512m", "-J-XX:ActiveProcessorCount=2", "-J-XX:-UsePerfData",
                        "-J-Dfile.encoding=UTF-8", "-J-Djava.io.tmpdir=" + str(temp), "-J-Duser.home=" + str(temp),
                        "@compile.args"], cwd=temp, env=env, check=True,
                       stdout=subprocess.DEVNULL if label != "FrostSeason" else None,
                       stderr=subprocess.DEVNULL if label != "FrostSeason" else None)
        target = temp / dest.name
        write_jar(classes, root / "resources", target)
        if dest.exists():
            require(dest.read_bytes() == target.read_bytes(), "use another output directory")
        else:
            target.replace(dest)
    return dest


def same_jar(result, reference):
    with zipfile.ZipFile(result) as a, zipfile.ZipFile(io.BytesIO(reference)) as b:
        require(sorted(a.namelist()) == sorted(b.namelist()) and
                all(a.read(k) == b.read(k) for k in a.namelist()), "binary mismatch")


def extension(args, cp, common):
    import install
    info, files = install.kit(True)
    same_jar(common, files[install.COMMON])
    dest = args.out / install.SERVER
    if dest.exists():
        require(install.regular(dest) and dest.read_bytes() == files[install.SERVER], "use another output directory")
    else:
        install.commit([(dest, files[install.SERVER], None)],
                       lambda: require(install.checksum(dest) == info["server"], "binary mismatch"))
    if args.check:
        with tempfile.TemporaryDirectory(dir=args.out, prefix="link-") as name:
            check_links(args, cp, Path(name), common, dest)
    print("FW30 server artifact OK", info["version"])


def check_links(args, cp, tmp, common, dest):
    flags = ["-Xmx512m", "-XX:ActiveProcessorCount=2", "-XX:-UsePerfData",
             "-Djava.io.tmpdir=" + str(tmp), "-Duser.home=" + str(tmp), "-Dfile.encoding=UTF-8"]
    suffix = ".exe" if os.name == "nt" else ""
    files = [common.as_posix(), dest.as_posix()]
    import install
    entries = install.scan(args.mods)
    require({"frostbases", "frostdeath", "frostmarket"} <= entries.keys(), "incomplete companions")
    death = entries["frostdeath"][0]
    tasks = [
        ("javac", ["--release", "21", "-encoding", "UTF-8", "-proc:none", "-g:none",
                   "-d", tmp.as_posix(), (HERE / "tests" / "Link.java").as_posix(), (HERE / "tests" / "Adapters.java").as_posix()]),
        ("java", ["-Xverify:all", "-cp", os.pathsep.join([tmp.as_posix(), *files, cp]), "Link", *files, death])
    ]
    for cmd, params in tasks:
        argfile = tmp / "link.args"
        require(all('"' not in s and '\n' not in s and '\r' not in s for s in params), "invalid parameter")
        argfile.write_text("\n".join('"' + a + '"' for a in params), "utf8")
        jvm = ["-J" + a for a in flags] if cmd == "javac" else flags
        process = subprocess.run([args.jdk / "bin" / (cmd + suffix), *jvm, "@link.args"], cwd=tmp,
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if cmd == "java" and process.returncode == 3:
            print("FW30 CHECK B02")
        process.check_returncode()
    print("FW30 descriptors and adapters OK")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("--jdk", "--libraries", "--mods", "--out"):
        parser.add_argument(key, required=True, type=lambda s: Path(s).resolve())
    parser.add_argument("--both", action="store_true", help="also verify the shared build and extract the pinned server JAR")
    parser.add_argument("--check", action="store_true", help="also verify bytecode and type descriptors without starting the game")
    args = parser.parse_args()
    cp = classpath(args.libraries, args.mods)
    jar = build(HERE, args.jdk, cp, args.out)
    print(hashlib.sha256(jar.read_bytes()).hexdigest(), jar.name)
    if args.both or args.check:
        try:
            extension(args, cp, jar)
        except Exception:
            print("FW30 CHECK B01")
            return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
