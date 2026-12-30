"""Verify the shipped overlay against a full Build-Beaver.ps1 -WithSeason build."""
from pathlib import Path
import argparse
import io
import sys
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import install as kit  # noqa: E402


def hashes(src):
    values = {}
    with zipfile.ZipFile(src) as z:
        records = [e for e in z.infolist() if not e.is_dir()]
        kit.require(len(records) < 8192 and sum(e.file_size for e in records) <= 128 << 20, "O02")
        for e in records:
            name = e.filename
            kit.require(name not in values and e.file_size <= 16 << 20, "O03")
            values[name] = kit.digest(z.read(e))
    return values


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, required=True, help="stock 0.9.16 LuckyGroundwork.jar")
    parser.add_argument("--compiled", type=Path, required=True, help="independent full build")
    args = parser.parse_args()
    try:
        info = kit.kit(False)[0]
        kit.require(kit.checksum(args.base) == info["base"] == kit.FIXED_916, "O01")
        raw = args.base.read_bytes()
        original = hashes(io.BytesIO(raw))
        actual = hashes(io.BytesIO(kit.overlay(raw, info)))
        full = hashes(args.compiled)
        groups, _, classes = kit.load_delta(info, kit.HOME)
        kit.require(actual == full, "O04")
        for name in original.keys() | actual.keys():
            if original.get(name) != actual.get(name):
                kit.require(name.endswith(".class") and name[:-6].split("$", 1)[0] in groups, "O05")
        print("FW30 OVERLAY OK", len(actual), "entries,", len(classes), "classes in patch")
        return 0
    except (OSError, ValueError, KeyError, TypeError, RuntimeError, zipfile.BadZipFile, kit.CheckError) as ex:
        print("FW30 CHECK", str(ex) if isinstance(ex, kit.CheckError) else "O06")
        return 2


if __name__ == "__main__":
    sys.exit(main())
