"""Make a paired Groundwork JAR while retaining the experimental server bytecode."""
import argparse
from copy import copy
import hashlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile


def overlay(base, classes, assets, destination):
    changed = {path.relative_to(classes).as_posix(): path.read_bytes()
               for path in classes.rglob("*.class")}
    required = ("AtlasPaper", "AtlasScreen", "AtlasSurface")
    if not all(f"groundwork/{name}.class" in changed for name in required) or not all(
            path.startswith("groundwork/Atlas") for path in changed):
        raise ValueError("Unexpected client class inventory")
    for name in ("atlas_labels.json", "atlas_golos.ttf", "atlas_golos_OFL.txt"):
        path = f"luckygroundwork/font/{name}"
        changed[f"assets/{path}"] = (assets / path).read_bytes()
    with ZipFile(base) as ink:
        if len(ink.namelist()) != len(set(ink.namelist())) or "groundwork/AtlasLibrary$Clip.class" not in ink.namelist():
            raise ValueError("Expected the 0.9.10 Ink atlas baseline")
        with ZipFile(destination, "x", ZIP_DEFLATED) as result:
            for info in ink.infolist():
                if info.filename not in changed:
                    result.writestr(copy(info), ink.read(info))
            for path, data in changed.items():
                result.writestr(path, data)
        with ZipFile(destination) as checked:
            if checked.testzip() is not None or any(checked.read(n) != ink.read(n)
                    for n in ink.namelist() if n not in changed):
                raise ValueError("Unexpected changed JAR member")
    print("Atlas UI SHA-256", hashlib.sha256(destination.read_bytes()).hexdigest())


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    for name in ("base", "classes", "assets", "destination"):
        cli.add_argument(name, type=Path)
    overlay(**vars(cli.parse_args()))
