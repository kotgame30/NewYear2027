"""Build the eight R13.2 mod changes on a verified 0.9.17 input only."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import zipfile

HERE = Path(__file__).resolve().parent
WINTER = HERE.parents[1] / "winter-forge-r11"
HAMLETS = WINTER / "hamlets"
MIDNIGHT = WINTER / "midnight"
sys.path.insert(0, str(MIDNIGHT))
import atelier
from build import compile_java, package

ATLAS = "FrostNorthernAtlas.jar"
GROUND = "LuckyGroundwork.jar"
MARKET = "FrostMarket.jar"
DECOR = "FrostMidnight-1.0.0.jar"
EXPORT = "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"


def combine_atlas(base, journal, changes, target):
    """Coordinates come from Shift. All other entries retain the journal version."""
    if set(changes) != {"northatlas/Sites.class", "northatlas/SkillEffects.class"}:
        raise ValueError("Unexpected atlas patch")
    with zipfile.ZipFile(base) as original, zipfile.ZipFile(journal) as updated:
        for name in changes:
            if original.read(name) != updated.read(name):
                raise ValueError(f"Journal and routes both changed {name}")
        with zipfile.ZipFile(target, "x") as out:
            for index, name in enumerate(updated.namelist()):
                # Preserve the two ZIP timestamps of the approved R13.2 atlas.
                entry = zipfile.ZipInfo(name, (2026, 12, 31, 7, 31, 12 if index < 56 else 14))
                entry.create_system = 0
                data = changes[name] if name in changes else updated.read(name)
                out.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED)


def place_sites(base, journal, result, work, cp):
    shutil.copyfile(HAMLETS / "routes.txt", work / "routes.txt")
    subprocess.run(["javac", EXPORT, "-encoding", "UTF-8", "-d", work,
                    HAMLETS / "Shift.java", MIDNIGHT / "Square.java"], check=True)
    java = ["java", EXPORT, "-cp", work]
    classes = work / "classes"
    for jar, prefix in ((GROUND, "groundwork"), (ATLAS, "northatlas")):
        subprocess.run([*java, "Shift", base / jar], cwd=work, check=True,
                       stdout=subprocess.DEVNULL)
        changes = {p.relative_to(classes).as_posix(): p.read_bytes()
                   for p in (classes / prefix).rglob("*.class")}
        if jar == ATLAS:
            combine_atlas(base / jar, journal / jar, changes, result / jar)
        else:
            changes.update(compile_java([HAMLETS / "Waystation.java"], work / "guard", cp))
            package(work / jar, changes, base / jar)

    for src, name in ((work / GROUND, "groundwork/Groundwork.class"),
                      (base / MARKET, "fw/market/Market.class")):
        patch = work / "square.bin"
        subprocess.run([*java, "Square", src, name, patch], cwd=work, check=True)
        package(result / src.name, {name: patch.read_bytes()}, src)



def build_wanderers(base, result, work, cp):
    source = WINTER / "wanderers"
    sys.path.insert(0, str(source))
    from audio_bank import add_sounds
    name = "FrostWanderers-1.0.0.jar"
    files = sorted((source / "src").rglob("*.java"))
    changes = compile_java(files, work / "wanderers", cp)
    add_sounds(changes)
    package(result / name, changes, base / name)


def build_mods(base, cp_file, work):
    libs = cp_file.read_text(encoding="utf-8-sig").strip()
    cp = sorted(base.glob("*.jar")) + [Path(k) for k in libs.split(os.pathsep)]
    if not libs or any(not p.is_absolute() or not p.is_file() for p in cp):
        raise ValueError("Use absolute paths to existing JARs in the classpath file")
    result = work / "rebuilt"
    result.mkdir()
    journal = work / "journal"
    python = [sys.executable, "-B"]
    subprocess.run([*python, HERE.parent / "journal31/build.py", "--mods", base,
                    "--cp-file", cp_file, "--out", journal], check=True)
    for name in ("FrostEye-1.0.0.jar", "FrostHonors-1.0.0.jar"):
        shutil.copyfile(journal / name, result / name)
    place_sites(base, journal, result, work, cp)
    atelier.build(base, work / "ornaments", cp)
    shutil.copyfile(work / "ornaments" / DECOR, result / DECOR)
    full_cp = work / "full-cp.txt"
    full_cp.write_text(os.pathsep.join(map(str, cp)), encoding="utf-8")
    subprocess.run([*python, WINTER / "bestiary/forge.py",
                    "--classpath-file", full_cp, "--out", result], check=True)
    build_wanderers(base, result, work, cp)
    return result
