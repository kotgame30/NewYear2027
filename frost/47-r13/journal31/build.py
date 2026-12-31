"""Build the three F6 journal overlays from stock 0.9.17 archives."""
from argparse import ArgumentParser
from hashlib import file_digest, sha256
import json
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

# Preserve insertion order and timestamps of the R13.2 reference archives.
# Each value is (package, timestamp, original file SHA-256, journal contents digest).
MODULES = {
    "FrostNorthernAtlas.jar": (
        "northatlas", (2026, 12, 31, 7, 15, 16),
        "f2bbb9bb52916fabf7bf50dbd472acfd46f3130b495d0b66fd393f5084fa103f",
        "49c9a3530873212ce687eba93e5201e6b7effd3ee37b530520357077e746e940",
    ),
    "FrostEye-1.0.0.jar": (
        "fw/aware", (2026, 12, 31, 7, 15, 24),
        "d70b7de5e7d23141236393626a6f52cd83a3132a6ea22bd01734dad303bde6d3",
        "8501945965f166d2850695565aaebee7c701e9beb97219ceea793c1cb1a5467b",
    ),
    "FrostHonors-1.0.0.jar": (
        "fw/honors", (2026, 12, 31, 7, 7, 18),
        "3fd6325cce5cc7e86991a441c784f785cc7c504c4070e37dab1d8c5652cc702a",
        "3a5c9a9ac875dc522de636a06cea838d65586fb680f10db423bf71e664d61d9b",
    ),
}
OBSOLETE = {
    "northatlas/AtlasMod$Book.class",
    "northatlas/AtlasPackets$Edit.class",
    "assets/frostwar/models/item/northern_atlas.json",
    "assets/frostwar/textures/item/northern_atlas.png",
}


def file_sha(path):
    with path.open("rb") as f:
        return file_digest(f, "sha256").hexdigest()


def contents_sha(path):
    """Fingerprint all filenames and file bytes independently of zlib and OS."""
    digest = sha256()
    with ZipFile(path) as archive:
        for name in sorted(archive.namelist()):
            digest.update(name.encode() + bytes(1) + sha256(archive.read(name)).digest())
    return digest.hexdigest()


def overlay(source, destination, classes):
    prefix, timestamp, _, expected = MODULES[source.name]
    replacements = {
        f.relative_to(classes).as_posix(): f.read_bytes()
        for f in (classes / prefix).rglob("*.class")
    }
    with ZipFile(source) as base, ZipFile(destination, "x", ZIP_DEFLATED) as out:
        for info in base.infolist():
            name = info.filename
            if name in replacements or name in OBSOLETE:
                continue
            data = base.read(name)
            if name.startswith("assets/frostwar/lang/") and name.endswith(".json"):
                lang = json.loads(data)
                lang.pop("item.frostwar.northern_atlas", None)
                lang["key.frostwar.journal"] = "Атлас Северных земель" if "ru_ru" in name else "Northern Atlas"
                data = json.dumps(lang, ensure_ascii=False).encode()
            out.writestr(info, data)
        for name, data in sorted(replacements.items()):
            info = ZipInfo(name, timestamp)
            info.create_system = 0
            out.writestr(info, data, compress_type=ZIP_DEFLATED)

    if contents_sha(destination) != expected:
        raise ValueError(f"{source.name}: unexpected contents, check JDK and classpath")


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--mods", type=Path, required=True, help="stock 0.9.17 client mods")
    parser.add_argument("--cp-file", type=Path, required=True, help="NeoForge + MixinExtras classpath")
    parser.add_argument("--javac", default="javac", help="JDK 21 compiler")
    parser.add_argument("--out", type=Path, required=True, help="separate output directory")
    args = parser.parse_args()
    for name, (_, _, expected, _) in MODULES.items():
        if file_sha(args.mods / name) != expected:
            parser.error(f"{name}: expected original version from 0.9.17")
        if (args.out / name).exists():
            parser.error(f"{name}: output already exists")

    cp = args.cp_file.read_text(encoding="utf-8-sig").strip()
    sources = sorted((Path(__file__).parent / "src").glob("*.java"))
    args.out.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=args.out) as temp:
        stage = Path(temp)
        classes = stage / "classes"
        subprocess.run([
            args.javac, "-proc:none", "-encoding", "UTF-8", "-d", classes,
            "-cp", str(args.mods / "*") + os.pathsep + cp, *sources,
        ], check=True)
        for name in MODULES:
            overlay(args.mods / name, stage / name, classes)
        for name in MODULES:
            with (stage / name).open("rb") as src, (args.out / name).open("xb") as dst:
                shutil.copyfileobj(src, dst)
            print(file_sha(args.out / name), name)


if __name__ == "__main__":
    main()
