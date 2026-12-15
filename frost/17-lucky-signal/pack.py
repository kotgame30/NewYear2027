"""Python 3.11+. Собрать сервер и гостевой профиль из оригинальных архивов Deep Winter."""
import hashlib
import json
import sys
import tomllib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile, ZipInfo

VERSION = "0.8.7"
PREFIX = f"FrostWar-{VERSION}-Signal"
SERVER, GUEST = "Server-Setup.zip", "Guest.mrpack"
ORIGINAL = {
    SERVER: "8bbf56d53d06df4a953da7f162f1ec67850713c60d320e98848ecee9c5ca4edc",
    GUEST: "23ec7eb800db40d2b75dba6cd7a96bc072023271e42c451d0f595384649756b4",
}
JAR = "LuckyGroundwork.jar"
INDEX = "modrinth.index.json"
RULES = """## Перекличка

Иногда после открытия Lucky Block появляются два кольца. У вас 18 секунд.
В золотом круге у блока удерживайте приседание 4 секунды, чтобы забрать осколок аметиста.
Для совместной награды второй игрок приседает в бирюзовом кольце в 4–8 блоках от центра.
Пробудьте в своих кругах одновременно 2 секунды до одиночной выплаты. Каждый получит
осколок аметиста и ночное зрение на 30 секунд. Успех будет слышен издалека.
Любой выживший может занять любое место."""


def changes(source, kind, jar):
    if kind == GUEST:
        index = json.loads(source.read(INDEX))
        index.update(versionId=VERSION, name="FROST WAR Deep Winter · Перекличка",
                     summary="Вдвоём успейте присесть в двух кругах у Lucky Block, чтобы получить общую награду.")
        return {INDEX: json.dumps(index, ensure_ascii=False, indent=2).encode(),
                "overrides/mods/" + JAR: jar}
    old = source.read("README.md").decode("utf-8-sig")
    # Оставляем проверенные инструкции запуска и памятку по персонажам этапа 16.
    start = old[old.index("## Запуск"):old.index("## Сборка")].replace("0.8.6", VERSION)
    title = f"# FROST WAR v{VERSION} · Перекличка\n\nMinecraft Java 1.21.1 / NeoForge 21.1.268 · Deep Winter"
    readme = f"{title}\n\n{RULES}\n\n{start.strip()}\n"
    checksum = f"{hashlib.sha256(jar).hexdigest().upper()}  {JAR}\r\n"
    return {JAR: jar, "SHA256SUMS.txt": checksum.encode(), "README.md": readme.encode()}


def build(original, output, kind, jar):
    with original.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != ORIGINAL[kind]:
            raise SystemExit(f"Неверная SHA-256 исходного архива v0.8.6 — {original}")
        stream.seek(0)
        with ZipFile(stream) as source:
            updates = changes(source, kind, jar)
            # Вложенные ZIP и JAR уже сжаты. Без повторного сжатия результат не зависит от zlib.
            with ZipFile(output, "x") as archive:
                for name in sorted(source.namelist()):
                    entry = ZipInfo(name, (2000, 1, 1, 0, 0, 0))
                    entry.create_system = 0
                    archive.writestr(entry, updates[name] if name in updates else source.read(name))
            with ZipFile(output) as check:
                if sorted(check.namelist()) != sorted(source.namelist()):
                    raise SystemExit(f"Изменился состав архива {output.name}")
                for name in check.namelist():
                    expected = updates[name] if name in updates else source.read(name)
                    if check.read(name) != expected:
                        raise SystemExit(f"Ошибка проверки {output.name} — {name}")
    with output.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest().upper()


def main(folder, mod, out):
    jar = mod.read_bytes()
    with ZipFile(BytesIO(jar)) as archive:
        info = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
        if not any(m.get("modId") == "luckygroundwork" and m.get("version") == VERSION
                   for m in info.get("mods", [])) or archive.testzip() is not None:
            raise SystemExit(f"Нужен исправный {JAR} версии {VERSION}")

    out.mkdir(parents=True, exist_ok=True)
    sums = f"{PREFIX}-SHA256SUMS.txt"
    names = {kind: f"{PREFIX}-{kind}" for kind in ORIGINAL}
    for name in [*names.values(), sums]:
        if (out / name).exists():
            raise SystemExit(f"Уже существует {out / name}. Выберите новую папку вывода.")
    with TemporaryDirectory(dir=out) as temp:
        work = Path(temp)
        lines = []
        for kind, name in names.items():
            src = folder / f"FrostWar-0.8.6-Yeti-Crow-{kind}"
            digest = build(src, work / name, kind, jar)
            lines.append(f"{digest}  {name}\n")
        (work / sums).write_text("".join(lines), encoding="ascii", newline="\n")
        for name in [*names.values(), sums]:
            (work / name).rename(out / name)
        print("Собрано и проверено в", out)
        print(*lines, sep="", end="")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <папка архивов v0.8.6> <LuckyGroundwork.jar> <папка вывода>")
    try:
        main(*map(Path, sys.argv[1:]))
    except (OSError, BadZipFile, KeyError, tomllib.TOMLDecodeError) as error:
        raise SystemExit(f"Ошибка сборки — {error}") from None
