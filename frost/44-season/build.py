"""Build the common mod with JDK 21 and an installed NeoForge 21.1.268 client.

Only the mod's own sources are packaged. Input mods are compile-time dependencies.
"""
import argparse
import hashlib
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
    accept = {"luckygroundwork", "frostmarket", "geckolib", "travelersbackpack", "frostbases", "frostdeath"}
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
                        "@compile.args"], cwd=temp, env=env, check=True)
        target = temp / dest.name
        write_jar(classes, root / "resources", target)
        if dest.exists():
            require(dest.read_bytes() == target.read_bytes(), "use another output directory")
        else:
            target.replace(dest)
    return dest


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("--jdk", "--libraries", "--mods", "--out"):
        parser.add_argument(key, required=True, type=lambda s: Path(s).resolve())
    args = parser.parse_args()
    jar = build(HERE, args.jdk, classpath(args.libraries, args.mods), args.out)
    print(hashlib.sha256(jar.read_bytes()).hexdigest(), jar.name)


if __name__ == "__main__":
    main()
