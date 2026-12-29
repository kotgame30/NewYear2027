"""Read-only preflight for the specific FrostDeath review pair. Python 3.11+."""
from __future__ import annotations

import argparse
import hashlib
from pathlib import Path
import re
import sys
import tomllib
import zipfile

HOME = Path(__file__).resolve().parents[1]
CORPSE = "3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f"
ADAPTERS = {
    "travelersbackpack": "c0fabf0ff28654f23a5a11697f2222377b5df2eb870deddd646e1f911ce0ffd1",
    "unionlib": "c17d45e053844b1a5f6fa847f2658c0476a0770d476d3ffd3808ed877f8b6a96",
    "tacz": "b7e1ce718ae38d62fa20d50708038265128350c1f9b363c21ca084613c8d6ce1",
}
KNOWN = {"corpse", "frostdeath", "frostbases", "frostmarket", *ADAPTERS}
CONFLICTS = {"gravestone", "yigd"}
LIMIT = 1024 * 1024


def digest(path: Path) -> str:
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def release() -> str:
    mark = HOME / "dist/FrostDeath-0.7.0-rc.1-public.jar.sha256"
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


def main():
    parser = argparse.ArgumentParser(description="Сверка FrostDeath на двух остановленных тестовых копиях")
    parser.add_argument("--client", type=Path, required=True, help="Папка с клиентской mods")
    parser.add_argument("--server", type=Path, required=True, help="Папка с серверной mods и миром")
    parser.add_argument("--world", default="world", help="Имя папки мира из level-name")
    args = parser.parse_args()
    try:
        problems, notes = verify(args.client, args.server, args.world, release())
    except (OSError, ValueError) as error:
        print("Проверку завершить не удалось.", error)
        return 2
    for message in notes:
        print("Уточните ·", message)
    for message in problems:
        print("Исправьте ·", message)
    if problems:
        return 1
    print("Совпали FrostDeath, Corpse и настройки выбранного мира.")
    print("Проверьте параметры запуска сервера по README, включая -Dfrost.death.copy=true.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
