"""Read-only preflight for the specific FrostDeath review pair. Python 3.11+."""
from __future__ import annotations

import argparse
import json
import hashlib
from pathlib import Path
import re
import sys
import tomllib
import zipfile

HOME = Path(__file__).resolve().parents[1]
CORPSE = "3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f"
BASES = "fb314cb667adfbbf1184d3104723885a328f028fb8cf0fa5d5afe87043d16e85"
ADAPTERS = {
    "travelersbackpack": "c0fabf0ff28654f23a5a11697f2222377b5df2eb870deddd646e1f911ce0ffd1",
    "unionlib": "c17d45e053844b1a5f6fa847f2658c0476a0770d476d3ffd3808ed877f8b6a96",
    "tacz": "b7e1ce718ae38d62fa20d50708038265128350c1f9b363c21ca084613c8d6ce1",
}
KNOWN = {"corpse", "frostdeath", "frostbases", "frostmarket", "luckygroundwork", *ADAPTERS}
CONFLICTS = {"gravestone", "yigd"}
LIMIT = 1024 * 1024


def digest(path: Path) -> str:
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def release() -> str:
    mark = HOME / "dist/FrostDeath-0.8.1-B.jar.sha256"
    parts = mark.read_text("ascii").strip().split()
    if len(parts) != 2 or not re.fullmatch("[a-f0-9]{64}", parts[0]) or parts[1] != mark.stem:
        raise ValueError("Повреждён файл контрольной суммы")
    return parts[0]


def manifest(path: Path) -> set[str]:
    with zipfile.ZipFile(path) as file:
        for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
            if name in file.namelist():
                if file.getinfo(name).file_size > LIMIT or file.namelist().count(name) != 1:
                    raise ValueError("Необычный размер или повтор манифеста")
                data = tomllib.loads(file.read(name).decode("utf-8-sig"))
                return {entry["modId"] for entry in data["mods"]}
        return set()


def inspect(folder: Path, side: str, issues: list[str], notes: list[str]) -> dict[str, str]:
    result = {}
    mods = folder / "mods"
    if not mods.is_dir():
        issues.append(f"{side} · нет папки mods")
        return result
    for f in sorted(mods.iterdir()):
        if f.suffix.lower() != ".jar" or not f.is_file():
            continue
        try:
            ids = manifest(f)
        except (ValueError, KeyError, TypeError, OSError, RuntimeError, zipfile.BadZipFile):
            issues.append(f"{side} · не удалось прочитать манифест {f.name}")
            continue
        if not ids:
            notes.append(f"{side} · без манифеста NeoForge или Forge, проверьте отдельно {f.name}")
        for mid in sorted(ids & CONFLICTS):
            issues.append(f"{side} · конфликт обработчиков могил, обнаружен {mid}")
        for mid in sorted(ids & KNOWN):
            if mid in result:
                issues.append(f"{side} · два экземпляра {mid}")
            else:
                result[mid] = digest(f)
    for mid in ("frostdeath", "corpse"):
        if mid not in result:
            issues.append(f"{side} · отсутствует {mid}")
    return result


def compare_settings(template: dict, actual: dict, where: str, issues: list[str], key: str = ""):
    for name, value in template.items():
        path = key + name
        current = actual.get(name)
        if isinstance(value, dict) and isinstance(current, dict):
            compare_settings(value, current, where, issues, path + ".")
        elif type(current) is not type(value) or current != value:
            issues.append(f"{where} · проверьте {path}")


def verify(client: Path, server: Path, world: str, expected: str) -> tuple[list[str], list[str]]:
    issues, notes = [], []
    if not world.strip() or world in (".", "..") or re.search(r'[\\/:\0]', world):
        raise ValueError("Передайте имя папки мира без пути")
    c = inspect(client, "Клиент", issues, notes)
    s = inspect(server, "Сервер", issues, notes)
    for mid in sorted(KNOWN):
        if c.get(mid) != s.get(mid):
            issues.append(f"Разные файлы или состав на двух сторонах · {mid}")
    for mid, pin in (("frostdeath", expected), ("corpse", CORPSE)):
        for side, data in (("Клиент", c), ("Сервер", s)):
            if mid in data and data[mid] != pin:
                issues.append(f"{side} · {mid} отличается от проверенного JAR")
    for mid, pin in ADAPTERS.items():
        if s.get(mid) != pin:
            notes.append(f"{mid} · в испытанном профиле 0.9.16 был другой состав")
    reader = HOME / "profile/corpse-server.toml"
    template = tomllib.loads(reader.read_text("utf-8-sig"))
    config = server / world / "serverconfig/corpse-server.toml"
    if not config.is_file():
        issues.append("Не найден явный профиль Corpse в serverconfig выбранного мира")
    else:
        if config.stat().st_size > LIMIT:
            raise ValueError("Необычный размер профиля Corpse")
        compare_settings(template, tomllib.loads(config.read_text("utf-8-sig")), "Мир", issues)
    return issues, notes


def check_game(jar: Path, issues: list[str]):
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        if len(names) != len(z.infolist()) or z.testzip():
            issues.append("FrostDeath · повтор записей или повреждение архива")
            return
        if not {"frostdeath/NoEnderChest.class", "data/minecraft/recipe/ender_chest.json",
                "assets/frostdeath/textures/entity/workshop.png"}.issubset(names):
            issues.append("FrostDeath · неполная сборка")
        asset = "assets/frostdeath/"
        events = json.loads(z.read(asset + "sounds.json"))
        lips = json.loads(z.read(asset + "dom/lips.json"))
        if len(lips) < 96 or not all(re.fullmatch("[0-9a-f]+", v) for v in lips.values()):
            issues.append("FrostDeath · проверьте дорожки мимики")
        cues = {"dom." + k: "dom/" + k for k in lips}
        cues.update({"shop.motor_" + name: "motor/motor_" + name for name in ("on", "off", "idle", "rev", "blip")})
        for key, path in cues.items():
            samples = events.get(key, {}).get("sounds", [])
            if (not samples or samples[0].get("name") != "frostdeath:" + path or
                    not z.read(asset + "sounds/" + path + ".ogg").startswith(b"OggS")):
                issues.append("FrostDeath · не найден звук " + key)
        if any(name.startswith(("fw/market/api/", "fwrehearsal/", "frosttest/")) or name.endswith("/FireRun.class") for name in names):
            issues.append("FrostDeath · лишние тестовые классы или копия кассы")


def check_campaign(client: Path, server: Path, issues: list[str]):
    """Additional profile gates for the 0.9.16 integration. Does not emulate a live CashDesk."""
    for side, folder in (("Клиент", client), ("Сервер", server)):
        files = {}
        for jar in sorted((folder / "mods").glob("*")):
            if jar.is_file() and jar.suffix.lower() == ".jar":
                for mid in manifest(jar):
                    if mid in files:
                        issues.append(f"{side} · повтор modId {mid}")
                    files[mid] = jar
        expected = {"frostdeath", "frostbases", "frostmarket", "corpse", "luckygroundwork", *ADAPTERS}
        for mid in sorted(expected.difference(files)):
            issues.append(f"{side} · для кампании нужен {mid}")
        if "frostdeath" in files:
            check_game(files["frostdeath"], issues)
        if "frostbases" in files and digest(files["frostbases"]) != BASES:
            issues.append(side + " · для рейдов нужна проверенная сборка FrostBases 0.10.1 из №63")
        if "frostmarket" in files:
            with zipfile.ZipFile(files["frostmarket"]) as z:
                if "fw/market/api/CashDesk.class" not in z.namelist():
                    issues.append(side + " · нет API кассы FrostMarket")
        if "luckygroundwork" in files:
            with zipfile.ZipFile(files["luckygroundwork"]) as z:
                data = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))
                ver = next(entry["version"] for entry in data["mods"] if entry["modId"] == "luckygroundwork")
                if ver != "0.9.8":
                    issues.append(side + " · для данной связки нужен LuckyGroundwork 0.9.8")
        cfg = folder / "config/tacz-pre.toml"
        if not cfg.is_file() or tomllib.loads(cfg.read_text("utf-8-sig")).get("gunpack", {}).get("DefaultPackDebug") is not True:
            issues.append(side + " · для сохранения оружия кампании нужен DefaultPackDebug = true в tacz-pre.toml")


def main():
    parser = argparse.ArgumentParser(description="Сверка FrostDeath на двух остановленных тестовых копиях")
    parser.add_argument("--client", type=Path, required=True, help="Папка с клиентской mods")
    parser.add_argument("--server", type=Path, required=True, help="Папка с серверной mods и миром")
    parser.add_argument("--world", default="world", help="Имя папки мира из level-name")
    parser.add_argument("--campaign", action="store_true", help="Связка 0.9.16 с кассой, голосом, героем и TaCZ")
    args = parser.parse_args()
    try:
        problems, notes = verify(args.client, args.server, args.world, release())
        if args.campaign:
            check_campaign(args.client, args.server, problems)
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RuntimeError, zipfile.BadZipFile) as error:
        print("Проверку завершить не удалось.", error)
        return 2
    for message in notes:
        print("Уточните ·", message)
    for message in problems:
        print("Исправьте ·", message)
    if problems:
        return 1
    print("Совпали FrostDeath, Corpse и настройки выбранного мира.")
    if args.campaign:
        print("Совпала сборка FrostBases 0.10.1. Найдены ресурсы гаража, интерфейс кассы и профиль кампании 0.9.16.")
    print("Проверьте параметры запуска сервера по README, включая -Dfrost.death.copy=true.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
