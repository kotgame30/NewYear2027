"""Verify W16 asset wiring and the transitions in the actual scoreboard functions.
This is a deliberately small evaluator of score guards, not a Minecraft emulator.
"""
import csv
import re
from collections import Counter, deque
from itertools import product
from pathlib import Path

FROST = Path(__file__).resolve().parents[1]
FN = FROST / "33-last-light/aurora/data/aurora/function"
THEATRE = FROST / "29-magpie/theatre/resources/snow.tsv"
SITES = FROST / "31-lynx-fjord/data/mobspots.csv"
POSTS = FROST / "33-last-light/assets/fwnocturne/posts.txt"


def positions():
    with SITES.open(encoding="utf-8") as file:
        lynx = list(csv.reader(file))
    assert {row[0] for row in lynx} == {f"guard{i}" for i in range(250)}
    assert len(lynx) == len({tuple(map(float, row[2:])) for row in lynx}) == 250
    assert {r[1] for r in lynx} == {"hound", "ice", "moth", "watchman", "toad"}
    glass = [line.split() for line in POSTS.read_text("utf-8").splitlines()]
    assert len(glass) == len({tuple(map(int, row[2:])) for row in glass}) == 168
    assert {int(r[1]) for r in glass} == set(range(5))
    with THEATRE.open(encoding="utf-8") as file:
        plan = list(csv.reader(file, delimiter="\t"))
    props = {tuple(row[1:4]): row[4] for row in plan if row[0] == "prop"}
    controls = {row[4]: row for row in plan if row[0] == "use"}
    assert len(props) == 139
    for name in ("light1", "light2", "mask0", "mask1", "mask2", "bill"):
        target = tuple(controls[name][5:8])
        assert props[target] == {"light": "02_03", "mask": "03_02", "bill": "03_05"}[name.rstrip("012")]
    assert tuple(controls["mask1"][5:8]) == ("56", "18", "61")
    assert props[("31", "18", "44")] == "03_05"
    assert sum(1 for row in plan if row[0] == "path") == 1814
    # Marks use signed half-block offsets, while the placement table counts
    # whole blocks north from the theatre box office. Cover the two new walls
    # and their controls at the same floor height, including corner contact.
    with THEATRE.with_name("casting.tsv").open(encoding="utf-8") as file:
        shows = list(csv.reader(file, delimiter="\t"))
    assert len(shows) == 65 and sum(len(r) - 6 for r in shows) == 190
    solids = {(16, x, 61) for x in range(54, 59)}
    solids |= {(16, x, 60) for x in range(55, 58)}
    solids |= {(3, x, 79) for x in range(91, 94)}
    solids.add((3, 92, 78))
    for key, east, floor, north, _, _, *slots in shows:
        for i, marker in enumerate(slots):
            _, _, u, v = marker.split(",")
            x, z = int(east) + .5 * int(u), int(north) - .5 * int(v)
            for y, column, row in solids:
                if int(floor) == y:
                    assert max(abs(x - column), abs(z - row)) >= 1, (key, i, column, row)
    print("Posts", Counter(r[1] for r in lynx), Counter(r[1] for r in glass))
    print("Theatre: 190 marks, 139 anchors, 1814 route samples, both projectors, three faces, two posters")


def matches(x, target):
    if ".." not in target:
        return x == int(target)
    lo, hi = target.split("..")
    return (not lo or int(lo) <= x) and (not hi or x <= int(hi))


# Parse only mechanics under test. Fail on any unrecognised score condition.
def parse(name):
    for line in (FN / (name + ".mcfunction")).read_text("utf-8").splitlines():
        if line.startswith("#") or not line.strip():
            continue
        if name == "tick" and not re.search(r"players \w+ (gateTravel|optLock|focus) |function aurora:solve$", line):
            continue
        condition, action = line.split(" run ", 1) if " run " in line else ("", line)
        parsed = re.fullmatch(r"scoreboard players (set|add|remove) (\w+) llglass (-?\d+)", action)
        call = re.fullmatch(r"function aurora:(solve|set_mirror[12])", action)
        if not (parsed or call):
            continue
        deps = re.findall(r"(if|unless) score (\w+) llglass matches ([.\-\d]+)", condition)
        assert not condition or "execute " + " ".join(
            f"{polarity} score {key} llglass matches {domain}" for polarity, key, domain in deps
        ) == condition, condition
        yield deps, parsed.groups() if parsed else ("call", call[1], 0)


ACTIONS = {n: list(parse(n)) for n in ("tick", "handle_mirror1", "handle_mirror2",
                                     "set_mirror1", "set_mirror2", "solve", "load")}


def apply(scores, function, count=1):
    for _ in range(count):
        for deps, (op, k, v) in ACTIONS[function]:
            if not all(matches(scores.get(key, 0), rng) == (kind == "if") for kind, key, rng in deps):
                continue
            if op == "call":
                apply(scores, k)
            else:
                value = scores.get(k, 0)
                scores[k] = {"set": int(v), "add": value + int(v), "remove": value - int(v)}[op]


def optics():
    graph = {}
    for a, b in product(range(4), repeat=2):
        initial = dict(mirror1=a, mirror2=b, solved=0, focus=0, heat=1, optLock=0, gateTravel=0)
        pair = lambda s: (s["mirror1"], s["mirror2"])
        graph[a, b] = set()
        for key in (1, 2):
            action = f"handle_mirror{key}"
            s = initial | {"heat": 0}
            apply(s, action)
            assert pair(s) == (a, b)
            s = initial.copy()
            apply(s, action)
            expected = ((a + 1) % 4, b) if key == 1 else ((a - 1) % 4, (b + 1) % 4)
            assert pair(s) == expected
            graph[a, b].add(pair(s))
            apply(s, "tick", 9)
            assert s["optLock"] == 1 and not s["focus"]
            apply(s, action)
            assert pair(s) == expected
            apply(s, "tick")
            assert not s["optLock"]
        s = initial.copy()
        apply(s, "tick", 23)
        assert not s["solved"]
        apply(s, "tick")
        assert bool(s["solved"]) == ((a, b) == (2, 3))
        if s["solved"]:
            assert not s["gateTravel"]
            apply(s, "tick", 35)
            assert s["gateTravel"] == 35
            apply(s, "tick", 3)
            assert s["gateTravel"] == 36
            apply(s, "handle_mirror2")
            assert pair(s) == (a, b)
        s = initial | {"solved": 1}
        apply(s, "load")
        assert pair(s) == (2, 3)
    lengths = {}
    for state in graph:
        visit, queue = {state}, deque([(state, 0)])
        while queue:
            pair, distance = queue.popleft()
            if pair == (2, 3):
                lengths[state] = distance
                break
            for neighbor in graph[pair] - visit:
                visit.add(neighbor)
                queue.append((neighbor, distance + 1))
    assert len(lengths) == 16 and lengths[0, 0] == 4
    print("Glassworks: 16 solvable states, 32 transitions, heat lock, debounce, 24 focus and 36 travel ticks")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Enable assertions for the test suite")
    positions()
    optics()
