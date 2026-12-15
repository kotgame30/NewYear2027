"""Assemble the paired 0.9.3-trust.1 test packages from both official 0.9.3 assets. Python 3.11+."""
import hashlib
import json
import shutil
import sys
import tomllib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile, ZipInfo

SERVER, GUEST = "Server-Setup.zip", "Guest.mrpack"
ORIGINAL = {
    SERVER: "a8b59a3cf28c6161f2edcbf81d9a74d3e7206756dc37abfdfbf7122a3f0e872d",
    GUEST: "129f19b1a5b310a9d64087874556bea45188473c4f55656054b8c6c635c3e1d5",
}
JAR, ATLAS, WORLD = "LuckyGroundwork.jar", "FrostNorthernAtlas.jar", "Frost1211.zip"
INDEX = "modrinth.index.json"
ATLAS_HASH = "51aad69096d576a13bc249ac8c32f6e85faa7635db24d2939036a2cd68e4571c"
REQUIRED = {
    "groundwork/TrustCampaign.class", "groundwork/TrustMenu.class", "groundwork/ui/TrustScreen.class",
    "groundwork/TrustRooms.class", "groundwork/TrustRules.class", "groundwork/SkillBridge.class",
    "groundwork/mixin/TrustNoticeMixin.class",
    "groundwork/QuestBridge.class", "groundwork/AtlasSealBridge.class",
    "groundwork/ExpandedLuck.class", "groundwork/Mockingbird.class", "groundwork/Talisman.class",
    "groundwork/LuckySignal.class", "groundwork/BeaverMine.class", "groundwork/FishingPier.class",
}

README = """# FROST WAR 0.9.3-trust.1 · Испытание доверием

Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21 x64

## Подготовка кампании

1. Распакуйте серверный ZIP в новую пустую папку. Храните действующий мир отдельно.
   Запустите Start-DeepWinter.cmd. Прочитайте EULA и подтвердите условия, если согласны.
   При первом запуске нужен интернет.
2. Все шесть участников импортируют FrostWar-0.9.3-trust.1-Guest.mrpack в отдельные профили.
   Обе поставки уже включают LuckyGroundwork.jar и FrostNorthernAtlas.jar.
3. До входа игроков введите `frost pause` в консоли сервера, чтобы собрать всех в зимней
   резиденции. На компьютере организатора локальный адрес по умолчанию — 127.0.0.1:59121.
4. Когда все шестеро в резиденции, введите в консоли сервера `frost trust start`.
   Запускайте испытание один раз в начале общей кампании. Дождитесь поочерёдного выхода игроков.
5. Если кто-то отключится, дождитесь его возвращения под тем же аккаунтом. Чтобы сохранить
   мир и завершить работу, введите в консоли `stop`. Для продолжения запустите тот же сервер.
   Копируйте всё сохранение вместе с данными игроков и журналом lucky-integrated.nbt.

## В зале испытания

Нажмите ПКМ по кафедре, чтобы открыть личное окно. Вы увидите имя напарника и последствия
каждого решения. Выберите действие и отдельно подтвердите его. До подтверждения можно
передумать. После подтверждения решение окончательное.

| Ваш выбор | Напарник доверился | Напарник предал |
|---|---|---|
| Довериться | Обоим припасы и ранний выход | Без бонуса, поздний выход |
| Предать | Больше припасов и первый приоритет | Оба без бонуса, поздний выход |

Дождитесь результата. Если вам положен бонус, выберите один вариант. Вы получите припасы
при выходе. При равном приоритете порядок определит жребий. Путь от общей площади выбираете
вы. Общий отсчёт защиты от PvP начинается после выхода последнего участника.

## Для организатора

У всех должен быть свободный слот. Если игроки уже в мире, перед перерывом соберитесь на
защищённой площади. Игра вернёт каждого к его исходной точке на этой площади. Серверная
команда `frost trust status` покажет этап без имён и решений. Пока идёт испытание,
серверный чат и команды игроков закрыты. Порядок общения в голосовом канале выберите сами.

Для изменения баланса до старта создайте текстовый файл
`runtime/Frost1211/frost-trust.properties` в UTF-8. Стандартные настройки приведены ниже.

```properties
exit.seconds=12
protection.seconds=300
trust=bread:6,torch:12,iron_ingot:2
betray=bread:10,torch:24,iron_ingot:3
```

Интервал между выходами задаётся в секундах от 3 до 120. Защита от урона игроков после
последнего выхода длится от 1 до 3600 секунд. В строках припасов укажите одинаковые
предметы в одинаковом порядке. Во второй строке каждого должно быть больше. Если условия
некорректны, сервер оставит всех в резиденции. После старта условия уже записаны в мир.

Между игровыми вечерами используйте `frost pause` и штатный `stop`. Чтобы продолжить
обычное выживание после перерыва, организатор вводит `frost resume`, когда все собрались.
Для прерванного вступления достаточно вновь зайти тем же составом.

## Северный атлас

Сохранены чистая карта 5500×5500, пять персонажей, 3015 точек Lucky Blocks, навыки и восемь заданий.
Возьмите Северный атлас, чтобы открыть журнал заданий и портреты персонажей.
Возьмите Северный атлас в руку, нажмите ПКМ и откройте «Навыки». В ряду по две карточки,
колёсико листает ряды. Наведение показывает эффект и цену, левый клик покупает следующий
уровень, если хватает очков. Восстановление книги доступно через `/northernatlas`.
"""


def digest(stream):
    return hashlib.file_digest(stream, "sha256").hexdigest()


def check_mod(jar):
    with ZipFile(BytesIO(jar)) as mod:
        info = tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())
        version = next((m.get("version") for m in info.get("mods", [])
                        if m.get("modId") == "luckygroundwork"), None)
        if version != "0.9.3-trust.1" or len(mod.namelist()) != len(set(mod.namelist())) or mod.testzip():
            raise SystemExit("Нужен исправный LuckyGroundwork.jar версии 0.9.3-trust.1")
        if missing := REQUIRED - {entry.filename for entry in mod.infolist() if entry.file_size}:
            raise SystemExit("В моде отсутствуют или пусты файлы — " + ", ".join(sorted(missing)))


def changes(source, kind, jar):
    if kind == GUEST:
        index = json.loads(source.read(INDEX))
        index.update(versionId="0.9.3-trust.1", name="FROST WAR · Испытание доверием",
                     summary="Три тайные пары, личный выбор и старт общей кампании в зимнем мире.")
        return {INDEX: json.dumps(index, ensure_ascii=False, indent=2).encode(),
                "overrides/mods/" + JAR: jar}
    # server.ps1 reads the first line for LuckyGroundwork, then finds the Atlas line by name.
    hashes = (f"{hashlib.sha256(jar).hexdigest().upper()}  {JAR}\n"
              f"{ATLAS_HASH.upper()}  {ATLAS}\n")
    return {JAR: jar, "SHA256SUMS.txt": hashes.encode(), "README.md": README.encode()}


def assemble(original, output, kind, jar):
    with original.open("rb") as stream:
        if digest(stream) != ORIGINAL[kind]:
            raise SystemExit(f"SHA-256 не совпадает с релизом 0.9.3 — {original.name}")
        stream.seek(0)
        with ZipFile(stream) as source:
            updates = changes(source, kind, jar)
            names = sorted(source.namelist())
            if len(names) != len(set(names)) or not updates.keys() <= set(names):
                raise SystemExit(f"Неверный состав архива {original.name}")
            with ZipFile(output, "x") as archive:
                for name in names:
                    entry = ZipInfo(name, (2000, 1, 1, 0, 0, 0))
                    entry.create_system = 0
                    if name in updates:
                        archive.writestr(entry, updates[name])
                    else:
                        # The world alone is ~467 MB. Keep only a small buffer in memory.
                        with source.open(name) as src, archive.open(entry, "w") as dst:
                            shutil.copyfileobj(src, dst, 1024 * 1024)
            with ZipFile(output) as check:
                if check.namelist() != names:
                    raise SystemExit(f"Изменился состав архива {output.name}")
                atlas = ATLAS if kind == SERVER else "overrides/mods/" + ATLAS
                expected = {name: hashlib.sha256(data).hexdigest() for name, data in updates.items()}
                expected[atlas] = ATLAS_HASH
                if kind == SERVER:
                    expected[WORLD] = source.read("world.sha256").decode().strip().lower()
                for name in names:
                    if name not in expected:
                        with source.open(name) as original_member:
                            expected[name] = digest(original_member)
                    with check.open(name) as member:
                        if digest(member) != expected[name]:
                            raise SystemExit(f"Ошибка проверки {output.name} — {name}")
    with output.open("rb") as stream:
        return digest(stream).upper()


def main(folder, mod, out):
    jar = mod.read_bytes()
    check_mod(jar)
    out.mkdir(parents=True, exist_ok=True)
    if any(out.iterdir()):
        raise SystemExit("Для сборки нужна пустая папка вывода")
    with TemporaryDirectory(dir=out) as temp:
        work = Path(temp)
        lines = []
        for kind in ORIGINAL:
            name = f"FrostWar-0.9.3-trust.1-{kind}"
            src = folder / f"FrostWar-0.9.3-Northern-Quests-{kind}"
            lines.append(f"{assemble(src, work / name, kind, jar)}  {name}\n")
        (work / "SHA256SUMS.txt").write_text("".join(lines), encoding="ascii", newline="\n")
        for path in work.iterdir():
            path.rename(out / path.name)
    print(*lines, sep="", end="")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <папка архивов v0.9.3> <LuckyGroundwork.jar> <пустая папка вывода>")
    try:
        main(*map(Path, sys.argv[1:]))
    except (OSError, BadZipFile, KeyError, ValueError) as error:
        raise SystemExit(f"Ошибка сборки — {error}") from None
