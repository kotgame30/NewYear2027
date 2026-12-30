"""Read the installed 0.9.16 server world on a stopped, unused copy. Print only counts.
This is a release test. Nothing is sent to clients and nothing is repaired or written.
"""
import argparse
import collections
import gzip
import io
from pathlib import Path
import struct
import sys
import zlib


TYPES = ("luckygroundwork:lucky_block", "luckygroundwork:aurora_block", "luckygroundwork:eclipse_block")
TAGS = ("NORMAL", "FAVORABLE", "VOLATILE")


def require(ok):
    if not ok:
        raise ValueError("unexpected world format")


def parse(raw):
    """Read Java Edition named binary tags, including packed section data."""
    data = io.BytesIO(raw)

    def take(n):
        require(0 <= n <= len(raw) - data.tell())
        return data.read(n)

    def number(code):
        return struct.unpack(">" + code, take(struct.calcsize(">" + code)))[0]

    def name():
        return take(number("H")).replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")

    def count():
        n = number("i")
        require(0 <= n <= len(raw))
        return n

    def value(kind, depth):
        require(depth <= 64)
        if 1 <= kind <= 6:
            return number("bhiqfd"[kind - 1])
        if kind == 8:
            return name()
        if kind == 9:
            child, n = number("B"), count()
            require(child <= 12 and (child or not n))
            return [value(child, depth + 1) for _ in range(n)]
        if kind == 10:
            result = {}
            while True:
                child = number("B")
                if not child:
                    return result
                key = name()
                require(key not in result)
                result[key] = value(child, depth + 1)
        if kind in (7, 11, 12):
            n = count()
            if kind == 7:
                return take(n)
            code = "i" if kind == 11 else "q"
            return struct.unpack(f">{n}{code}", take(n * struct.calcsize(">" + code)))
        raise ValueError("tag")

    require(number("B") == 10)
    name()
    result = value(10, 0)
    require(not data.read(1))
    return result


def metadata(file):
    with gzip.open(file, "rb") as f:
        raw = f.read(16 * 1024 * 1024)
        require(not f.read(1))
    return parse(raw)


def chunk(region, cx, cz):
    region.seek(4 * ((cz & 31) * 32 + (cx & 31)))
    entry = int.from_bytes(region.read(4), "big")
    sector, span = entry >> 8, entry & 255
    require(sector >= 2 and span)
    region.seek(4096 * sector)
    length, method = struct.unpack(">iB", region.read(5))
    require(1 < length <= span * 4096 - 4 and method == 2)
    unpack = zlib.decompressobj()
    raw = unpack.decompress(region.read(length - 1), 8 * 1024 * 1024)
    require(unpack.eof and not unpack.unused_data)
    record = parse(raw)
    require(record["xPos"] == cx and record["zPos"] == cz)
    return {s["Y"]: s["block_states"] for s in record["sections"] if "block_states" in s}


def block(sections, x, y, z):
    section = sections[y >> 4]
    names = section["palette"]
    if len(names) == 1:
        return names[0]["Name"]
    bits = max(4, (len(names) - 1).bit_length())
    key = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15)
    cell, offset = divmod(key, 64 // bits)
    index = (section["data"][cell] >> (offset * bits)) & ((1 << bits) - 1)
    return names[index]["Name"]


def index(root):
    core = (root / "lucky-sites.tsv").read_text("utf-8-sig").splitlines()[1:]
    outer = (root / "frost-outer-lucky.tsv").read_text("utf-8-sig").splitlines()
    require(len(core) == 288 and len(outer) == 2727)
    entries = {}
    seen, keys = set(), set()
    for line in core:
        x, y, z, tag, *_ = line.split("\t")
        entries[int(x), int(y), int(z)] = TYPES[TAGS.index(tag)]
    for line in outer:
        key, x, y, z = map(int, line.split("\t"))
        require((x >> 4, z >> 4) not in seen and 0 <= key < 55 ** 2)
        require(key not in keys)
        seen.add((x >> 4, z >> 4))
        keys.add(key)
        entries[x, y, z] = None
    require(len(entries) == 3015)
    return entries


def audit(root, ready):
    plan = index(root)
    if ready:
        require(metadata(root / "data/bluetrace_route.dat")["data"]["fjord_v1"] == 1)
        require(not metadata(root / "lucky-integrated.nbt").get("used"))
    else:
        require(not (root / "data/bluetrace_route.dat").exists())
    files = collections.defaultdict(list)
    for x, y, z in plan:
        files[x >> 9, z >> 9].append((x, y, z))
    count, missing = 0, collections.Counter()
    for (rx, rz), sites in sorted(files.items()):
        with (root / "region" / f"r.{rx}.{rz}.mca").open("rb") as region:
            for x, y, z in sites:
                name = block(chunk(region, x >> 4, z >> 4), x, y, z)
                expected = plan[x, y, z]
                require(expected is None or name == expected)
                if name in TYPES:
                    count += 1
                else:
                    missing[name] += 1
    return len(plan), count, missing


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--world", required=True, type=Path)
    parser.add_argument("--prepared", action="store_true", help="Before the first protected boot only")
    args = parser.parse_args()
    try:
        total, count, missing = audit(args.world, not args.prepared)
        expected = 2998 if args.prepared else 3012
        require(count == expected and sum(missing.values()) == total - count)
    except (OSError, EOFError, IndexError, KeyError, TypeError, ValueError, struct.error, zlib.error):
        print("FW30 CHECK O07", file=sys.stderr)
        return 2
    print(f"FW30 WORLD OK indexed={total} present={count} absent={total-count}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
