"""Read the installed TaCZ pack's index and verify gun -> data -> ammunition.
The optional comparison uses actual translation keys, not guessed registry IDs.
No pack is downloaded, unpacked or edited. Run on installations after first startup.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import unicodedata

CATEGORIES = {"9mm": "9x19", "12g": "12ga", "762x39": "7.62x39", "556x45": "5.56x45", "792x57": "7.92x57"}



def require(test, code):
    if not test:
        raise ValueError(code)


def checked(path, root):
    require(not path.is_symlink() and path.resolve(strict=True).is_relative_to(root), "A01")
    return path


def unique(entries):
    data = {}
    for key, value in entries:
        require(key not in data, "A02")
        data[key] = value
    return data


def read_json(path, root):
    checked(path, root)
    require(path.is_file() and 0 < path.stat().st_size <= 2_097_152, "A03")
    lines = path.read_text(encoding="utf-8-sig").splitlines()
    # Stock 7.62x39 contains a full-line comment.
    text = "\n".join("" if s.lstrip().startswith("//") else s for s in lines)
    data = json.loads(text, object_pairs_hook=unique)
    require(isinstance(data, dict), "A04")
    return data


def resource(name):
    require(isinstance(name, str) and re.fullmatch(r"[a-z0-9._-]+:[a-z0-9._/-]+", name), "A05")
    ns, key = name.split(":")
    require(ns not in {".", ".."} and not {"", ".", ".."}.intersection(key.split("/")), "A05")
    return name


def report(root):
    root = root.resolve(strict=True)
    directory = checked(root / "tacz", root)
    require(not any(f.suffix.lower() in {".zip", ".jar"} for f in directory.iterdir()), "A06")
    out = {}
    registry = {}
    translations = {}
    groups = ("index/guns", "data/guns", "index/ammo")
    for pack in sorted(directory.iterdir()):
        if not pack.is_dir():
            continue
        checked(pack, root)
        for group in groups:
            for index in sorted((pack / "data").glob("*/" + group + "/**/*.json")):
                checked(index, root)
                namespace = index.relative_to(pack / "data").parts[0]
                name = index.relative_to(pack / "data" / namespace / group).with_suffix("").as_posix()
                key = group, resource(namespace + ":" + name)
                require(key not in registry, "A07")
                registry[key] = index
        for path in sorted((pack / "assets").glob("*/lang/ru_ru.json")):
            for key, val in read_json(path, root).items():
                if isinstance(val, str):
                    translations.setdefault(key, set()).add(val)
    for (group, key), index in sorted(registry.items()):
        if group != "index/guns":
            continue
        item = read_json(index, root)
        source = registry[("data/guns", resource(item["data"]))]
        cfg = read_json(source, root)
        ammo = resource(cfg["ammo"])
        cartridge = registry[("index/ammo", ammo)]
        spec = read_json(cartridge, root)
        require(type(spec.get("stack_size")) is int and spec["stack_size"] > 0, "A08")
        require(type(cfg.get("ammo_amount")) is int and cfg["ammo_amount"] > 0, "A09")
        labels = translations.get(item["name"], set())
        out[key] = {
            "type": item["type"], "ammo": ammo, "capacity": cfg["ammo_amount"], "stack": spec["stack_size"],
            "name": next(iter(labels)) if len(labels) == 1 else None,
            "cartridge": CATEGORIES.get(ammo.partition(":")[2], "check"),
            "file_sha256": [hashlib.sha256(f.read_bytes()).hexdigest() for f in (index, source, cartridge)],
        }
    require(out, "A10")
    return out


def verify_known(rows):
    require(set(rows) == {"tacz:glock_17", "tacz:sks_tactical", "tacz:m870"}, "A11")
    require([(rows[k]["type"], rows[k]["ammo"], rows[k]["capacity"]) for k in sorted(rows)] == [
        ("pistol", "tacz:9mm", 17), ("shotgun", "tacz:12g", 5), ("dmr", "tacz:762x39", 10)], "A12")


def normal(name):
    return "".join(c for c in unicodedata.normalize("NFKC", name).casefold() if c.isalnum())


def compare(rows, reference):
    # One unambiguous exact display name or parenthesised alias plus the known ammunition.
    matched = set()
    for human, expected in reference.items():
        choices = set()
        for key, item in rows.items():
            name = item["name"] or ""
            labels = [name, *re.findall(r"\(([^()]+)\)", name)]
            if normal(human) in set(map(normal, labels)):
                choices.add(key)
        if len(choices) == 1:
            key = next(iter(choices))
            if rows[key]["cartridge"] == expected:
                matched.add(key)
    return len(matched)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server", type=Path)
    parser.add_argument("--client", type=Path)
    parser.add_argument("--check-916", action="store_true")
    parser.add_argument("--compare", type=Path, help="local JSON object mapping Russian item names to cartridges")
    parser.add_argument("--save", type=Path, help="new local file outside the game, do not distribute")
    args = parser.parse_args()
    try:
        rows = report(args.server)
        if args.check_916:
            verify_known(rows)
        if args.client is not None:
            other = report(args.client)
            require(rows.keys() == other.keys(), "A13")
            for key, row in rows.items():
                require(row["file_sha256"] == other[key]["file_sha256"], "A14")
                row["name"] = other[key]["name"] or row["name"]
        if args.save:
            require(all(not args.save.resolve().is_relative_to(side.resolve()) for side in
                        (args.server, args.client) if side), "A15")
            with args.save.open("x", encoding="utf-8") as out:
                json.dump(rows, out, indent=2, ensure_ascii=False)
                out.write("\n")
        print("Index", len(rows), "models,", len({r["ammo"] for r in rows.values()}), "ammunition definitions",
              "(pair)" if args.client else "(server)")
        if args.compare:
            expected = read_json(args.compare, args.compare.parent.resolve())
            require(expected and all(normal(k) and v in CATEGORIES.values() for k,v in expected.items()), "A18")
            n = compare(rows, expected)
            print("Matched by name and cartridge", n, "of", len(expected), "other or unresolved", len(rows)-n)
    except ValueError as ex:
        print("FW30 CHECK", str(ex) if re.fullmatch(r"A\d\d", str(ex)) else "A16")
        return 2
    except (OSError, KeyError, TypeError, RecursionError):
        print("FW30 CHECK A17")
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
