"""Python 3.11+. Assemble Deep Winter from the two verified 0.8.9 release assets."""
import hashlib
import json
import sys
import tomllib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile, ZipInfo

SERVER, GUEST = "Server-Setup.zip", "Guest.mrpack"
ORIGINAL = {
    SERVER: "2a10c3440d0de64d793f447d008a8e9defc14871c78d841cd320656535e57cf6",
    GUEST: "16653389a6fe9436398b77a2352adc214173add6da460a7495ee477ff7edf035",
}
EDITIONS = {"0.8.10": "Mockingbird", "0.9.0": "Keepsakes"}
JAR = "LuckyGroundwork.jar"
INDEX = "modrinth.index.json"
REQUIRED = {
    "groundwork/LuckySignal.class",
    "groundwork/FishingPier.class",
    "groundwork/WalrusFisherman.class",
    "groundwork/NpcBuildGuard.class",
    "groundwork/BeaverMine.class",
    "groundwork/ui/BeaverDialog.class",
    "assets/luckygroundwork/animations/entity/beaver_miner.animation.json",
    "assets/luckygroundwork/geo/entity/beaver_cart.geo.json",
    "assets/luckygroundwork/geo/entity/beaver_charge.geo.json",
    "groundwork/Mockingbird.class",
    "data/luckygroundwork/recipe/mockingbird.json",
    "data/luckygroundwork/advancement/recipes/misc/mockingbird.json",
    "assets/luckygroundwork/models/item/mockingbird.json",
    "assets/luckygroundwork/textures/item/mockingbird.png",
}

START = """Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21 x64

## Как начать

1. Распакуйте серверный ZIP в новую папку. Запустите Start-DeepWinter.cmd. Прочитайте EULA
   и подтвердите согласие, если принимаете условия. При первом запуске нужен интернет.
2. Импортируйте гостевой .mrpack версии {version} как отдельный профиль. Собственный мод
   LuckyGroundwork.jar уже включён в обе поставки. Не добавляйте его повторно.
3. С компьютера организатора подключайтесь к 127.0.0.1:59121. По умолчанию включена авторизация
   Minecraft. Дождитесь загрузки 288 точек и сообщений о готовности персонажей, включая
   FROST WALRUS READY и FROST BEAVER READY.
4. Для сохранения и остановки введите stop в серверной консоли. Храните рабочий мир отдельно.
"""

TALISMAN = """## Талисман

Возьмите вещь в основную руку и нажмите K или введите /talisman. В личном меню по умолчанию две ячейки.
В каждую можно положить только одну единицу, даже если в руке целый стак.
Контейнеры и неизвестные предметы других модов не принимаются.

Чтобы положить предмет или забрать его обратно, стойте на земле в Верхнем мире.
На стартовой площади обмен доступен сразу. В пути постойте 5 секунд с открытым меню.
После атаки или полученного урона обмен блокируется на 30 секунд.
Во время общего перерыва талисман недоступен.

Предмет останется в ячейке после смерти. Чтобы воспользоваться им, сначала заберите его.
Остальные вещи выпадают по обычным правилам. Подробности есть в инструкции этапа 20.
"""

BIRD = """## Пересмешник

Для медного свистка положите в сетку 2×2 по одному медному слитку, осколку аметиста, перу
и единице красной пыли в любом порядке. Держите свисток в основной руке.

- **ПКМ** подаёт сигнал из трёх нот. Его слышат все в пределах 64 блоков.
  Любой игрок со свистком может повторить ваш сигнал.
- **Приседание + ПКМ** создаёт ложный след. Через пять секунд с места активации послышатся
  шаги в сторону, куда вы смотрели, а в конце — звук открывающегося сундука.
  Преграды прерывают путь.

Между применениями у каждого игрока проходит 25 секунд. Свисток работает в Верхнем мире
за пределами укрытия и лобби. Координаты в чат не попадают.

## Перекличка

Если при открытии Lucky Block появляются два кольца, у вас есть 18 секунд.
Присядьте в золотом круге у блока на 4 секунды, чтобы забрать осколок аметиста.
Для совместной награды второй игрок приседает в бирюзовом кольце в 4–8 блоках от центра.
Пробудьте в своих кругах одновременно 2 секунды до одиночной выплаты. Каждый получит
осколок аметиста и ночное зрение на 30 секунд. Звон может привлечь посторонних.

## Архив инструкций к сборке 0.8.9

Ниже полностью сохранены заметки прошлых этапов о персонажах и карте. Указанные в них
версии сборок и адреса тестовых серверов относятся к прошлым испытаниям. Для этой
поставки следуйте разделу «Как начать» вверху файла.
"""


def mod_version(jar):
    with ZipFile(BytesIO(jar)) as archive:
        info = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
        version = next((m.get("version") for m in info.get("mods", [])
                        if m.get("modId") == "luckygroundwork"), None)
        if version not in EDITIONS or archive.testzip() is not None:
            raise SystemExit(f"Нужен исправный {JAR} версии 0.8.10 или 0.9.0")
        files = {f.filename for f in archive.infolist() if f.file_size}
        required = REQUIRED | ({"groundwork/Talisman.class", "groundwork/TalismanMenu.class",
                                "groundwork/ui/TalismanScreen.class"} if version == "0.9.0" else set())
        if missing := sorted(required - files):
            raise SystemExit(f"В {JAR} отсутствуют или пусты файлы — {', '.join(missing)}")
        return version


def changes(source, kind, jar, version):
    keepsakes = version == "0.9.0"
    name = "Талисман" if keepsakes else "Пересмешник"
    if kind == GUEST:
        index = json.loads(source.read(INDEX))
        summary = ("Сохраните выбранные вещи после смерти и испытайте свисток «Пересмешник»."
                   if keepsakes else "Соберите медный свисток, чтобы позвать друзей или создать ложный след.")
        index.update(versionId=version, name=f"FROST WAR Deep Winter · {name}", summary=summary)
        return {INDEX: json.dumps(index, ensure_ascii=False, indent=2).encode(),
                "overrides/mods/" + JAR: jar}
    sections = [f"# FROST WAR v{version} · {name}\n", START.format(version=version)]
    if keepsakes:
        sections.append(TALISMAN)
    sections.append(BIRD)
    readme = ("\n".join(sections) + "\n").encode() + source.read("README.md")
    checksum = f"{hashlib.sha256(jar).hexdigest().upper()}  {JAR}\n"
    return {JAR: jar, "SHA256SUMS.txt": checksum.encode(), "README.md": readme}


def build(original, output, kind, jar, version):
    with original.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != ORIGINAL[kind]:
            raise SystemExit(f"Неверная SHA-256 исходного архива v0.8.9 — {original}")
        stream.seek(0)
        with ZipFile(stream) as source:
            updates = changes(source, kind, jar, version)
            # Retain exactly the original file set, including the world, mod lock and startup flags.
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
    version = mod_version(jar)
    out.mkdir(parents=True, exist_ok=True)
    prefix = f"FrostWar-{version}-{EDITIONS[version]}"
    sums = f"{prefix}-SHA256SUMS.txt"
    names = {kind: f"{prefix}-{kind}" for kind in ORIGINAL}
    for name in [*names.values(), sums]:
        if (out / name).exists():
            raise SystemExit(f"Уже существует {out / name}. Выберите новую папку вывода.")
    with TemporaryDirectory(dir=out) as temp:
        work = Path(temp)
        lines = []
        for kind, name in names.items():
            src = folder / f"FrostWar-0.8.9-Beaver-{kind}"
            digest = build(src, work / name, kind, jar, version)
            lines.append(f"{digest}  {name}\n")
        (work / sums).write_text("".join(lines), encoding="ascii", newline="\n")
        for name in [*names.values(), sums]:
            (work / name).rename(out / name)
        print("Собрано и проверено в", out)
        print(*lines, sep="", end="")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <папка архивов v0.8.9> <LuckyGroundwork.jar> <папка вывода>")
    try:
        main(*map(Path, sys.argv[1:]))
    except (OSError, BadZipFile, KeyError, tomllib.TOMLDecodeError) as error:
        raise SystemExit(f"Ошибка сборки — {error}") from None
