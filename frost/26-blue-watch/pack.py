"""Build the 0.9.7 release from the pristine 0.9.6 pair and two local JARs. Python 3.11+."""
import hashlib
import json
import re
import shutil
import sys
import tomllib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile, ZipInfo

VERSION = "0.9.7"
SERVER, GUEST = "Server-Setup.zip", "Guest.mrpack"
BASE = {
    SERVER: "776FFE0BBC1DE43181E5DB471340F6C95A9AACFB76D88080D660C9A68D1B8F35",
    GUEST: "9875A5022B48DDE54A1EADC702D4616A4005CDD13B2380708BC5EB5A945C71BD",
}
GROUND, ATLAS, LYNX = "LuckyGroundwork.jar", "FrostNorthernAtlas.jar", "FrostLynx.jar"
ATLAS_HASH = "D1971E0E98EAB73492AE1EA83F3476C3EB2EB1D4E7E2063BCD93E933880E8A17"
WORLD_HASH = "A4A352010FFD63C53158869B6742E055C9BFDAB2ADA85F2D8A64BE3C7B577FFD"
INDEX = "modrinth.index.json"
PLATFORM = {"minecraft": "1.21.1", "neoforge": "21.1.268"}

README = r"""# FROST WAR 0.9.7 · Синий дозор

Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21 x64

## Как начать

1. Распакуйте FrostWar-0.9.7-BlueWatch-Server-Setup.zip в новую пустую папку.
   Запустите `.\Start-DeepWinter.ps1` из PowerShell 7 с разрешённым запуском локальных
   скриптов. Прочитайте EULA и подтвердите условия, если согласны. Для запуска также есть
   Start-DeepWinter.cmd. Если Windows запрещает скрипты, используйте разрешённую оболочку.
   Политику безопасности менять не требуется.
   При первой установке нужен интернет. Для теста башни сначала прочитайте раздел ниже.
2. Импортируйте FrostWar-0.9.7-BlueWatch-Guest.mrpack в отдельный профиль лаунчера
   с поддержкой Modrinth. Обоим пакетам нужна одна версия. На компьютере организатора
   подключайтесь к 127.0.0.1:59121. Сервер по умолчанию слушает только локальный адрес.
3. Для обычного выживания никаких команд старта не нужно. Если хотите начать кампанию
   со вступления для шестерых, до входа участников введите в консоли frost trust gather.
   В зале каждый отмечает готовность правой кнопкой по колоколу или командой /frost ready.
   Ведущий проверяет frost trust status и запускает frost trust start. До жеребьёвки
   frost trust cancel оставит обычную паузу. Для выхода из паузы используйте frost resume.

## Синий дозор · только по решению организатора

Башня по умолчанию не строится. Для пробы на отдельной чистой карте откройте
PowerShell 7 в распакованной папке и выполните до первого старта игрового сервера

```powershell
.\Start-DeepWinter.ps1 -PrepareOnly
```

После подготовки создайте обычный текстовый файл runtime/blue-watch.properties
рядом с server.properties. Пример временного места на поставляемой карте

```properties
enabled=true
x=1647
y=66
z=-1643
```

Теперь запустите тот же скрипт без параметра -PrepareOnly. Не меняйте координаты уже созданной башни.
Для другой позиции используйте новую копию карты. В бою выходите из синей зоны.
Под низкой балкой цепь застревает и открывает окно для контратаки.
«Рысья заначка» вмещает три предметных слота. Её можно спрятать в снегу.

## Сохранение и возврат

Штатно остановите сервер командой stop. Перед обновлением сохраните копию всего
каталога сервера. Для продолжения существующего мира проверяйте обновление на копии,
сохраняйте все данные мира, карту атласов и вещи игроков. Не распаковывайте чистую карту
поверх сохранения. Для отката верните исходный каталог и прежний клиентский профиль.
"""


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def digest(stream):
    return hashlib.file_digest(stream, "sha256").hexdigest().upper()


def file_hash(path):
    with path.open("rb") as stream:
        return digest(stream)


def encoded(obj):
    return (json.dumps(obj, ensure_ascii=False, indent=2) + "\n").encode()


def sums(hashes):
    return "".join(f"{sha}  {name}\n" for name, sha in hashes.items()).encode("ascii")


def read_mod(path, mod_id, required):
    data = path.read_bytes()
    with ZipFile(BytesIO(data)) as jar:
        names = jar.namelist()
        require(len(names) == len(set(names)) and not jar.testzip(), f"Повреждён {path.name}")
        for name in names:
            require(not re.search(
                r"(^/|\\|(^|/)(\.\.|logs|playerdata|qa|test|probe|cache)(/|$)|"
                r"\.(jar|zip|log|key|exe|bat|ps1)$|(?:Probe|AtlasQa|Check)\.class$)",
                name, re.I), f"Лишний файл в {path.name} — {name}")
        info = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))
        require([(m["modId"], m["version"]) for m in info["mods"]] == [(mod_id, VERSION)],
                f"Ожидался {mod_id} {VERSION}")
        for name in required:
            require(jar.getinfo(name).file_size > 0, f"Пустой файл — {name}")
    return data


def replace_once(archive, name, old, new):
    raw = archive.read(name)
    require(raw.count(old.encode()) == 1, f"Неожиданная версия скрипта {name}")
    return raw.replace(old.encode(), new.encode())


def server_updates(source, hashes):
    # Keep both checks: the launcher's allowlist and the runtime copy's digest.
    atlas = "    Assert-FrostDigest 'mods/FrostNorthernAtlas.jar' $atlasHash"
    lynx = r"""
    $lynxHash=((Get-Content "$root/SHA256SUMS.txt" | Where-Object {$_ -match 'FrostLynx\.jar$'}) -split ' ')[0]
    Assert-FrostDigest "$root/FrostLynx.jar" $lynxHash
    if(!(Test-Path -LiteralPath 'mods/FrostLynx.jar')){Copy-Item -LiteralPath "$root/FrostLynx.jar" -Destination mods}
    Assert-FrostDigest 'mods/FrostLynx.jar' $lynxHash"""
    return {
        "Start-DeepWinter.ps1": replace_once(source, "Start-DeepWinter.ps1",
            "@('LuckyGroundwork.jar','FrostNorthernAtlas.jar')",
            "@('LuckyGroundwork.jar','FrostNorthernAtlas.jar','FrostLynx.jar')"),
        "Start-DeepWinter.cmd": (
            '@echo off\r\nsetlocal\r\ncd /d "%~dp0" || exit /b 1\r\n'
            'set "PS=%SystemRoot%\\System32\\WindowsPowerShell\\v1.0\\powershell.exe"\r\n'
            'if exist "%ProgramFiles%\\PowerShell\\7\\pwsh.exe" set "PS=%ProgramFiles%\\PowerShell\\7\\pwsh.exe"\r\n'
            '"%PS%" -NoProfile -File ".\\Start-DeepWinter.ps1" %*\r\n'
            'if errorlevel 1 (pause & exit /b 1)\r\n'
        ).encode("ascii"),
        "server.ps1": replace_once(source, "server.ps1", atlas, atlas + lynx),
        "README.md": README.encode(),
        "SHA256SUMS.txt": sums(hashes),
    }


def guest_index(source, lock):
    index = json.loads(source.read(INDEX))
    require(index["dependencies"] == PLATFORM, "Версии клиента не совпадают")
    files = index["files"]
    require(len(files) == len(lock) == 7, "Неполный комплект зависимостей")
    for mod in lock:
        path = "mods/" + mod["file"]
        matches = [f for f in files if f["path"] == path]
        require(len(matches) == 1, f"Проверьте зависимость {path}")
        f = matches[0]
        require(f["fileSize"] == mod["size"] and f["downloads"] == [mod["url"]]
                and f["hashes"] == {key: mod[key] for key in ("sha1", "sha512")},
                f"Версии зависимости не совпадают — {path}")
    index.update(versionId=VERSION, name="FROST WAR · Синий дозор",
                 summary="Рысь-фонарщица, Синий дозор и общий сбор у ёлки для шестерых.")
    return encoded(index)


def assemble(baseline, output, kind, mods, hashes, lock):
    original = baseline / f"FrostWar-0.9.6-Sable-{kind}"
    with original.open("rb") as stream:
        require(digest(stream) == BASE[kind], f"Не совпадает SHA-256 {original.name}")
        stream.seek(0)
        with ZipFile(stream) as source:
            prefix = "" if kind == SERVER else "overrides/mods/"
            if kind == SERVER:
                lock.extend(json.loads(source.read("mods.lock.json")))
                require(source.read("world.sha256").decode().strip().upper() == WORLD_HASH,
                        "Подмена контрольной суммы мира")
                updates = server_updates(source, hashes)
            else:
                updates = {INDEX: guest_index(source, lock)}
            updates.update({prefix + name: data for name, data in mods.items()})
            names = set(source.namelist())
            require(len(names) == len(source.namelist()) and updates.keys() - names == {prefix + LYNX},
                    "Неожиданный состав исходной поставки")
            names.add(prefix + LYNX)
            expected = {}
            with ZipFile(output, "x") as archive:
                for name in sorted(names):
                    entry = ZipInfo(name, (2000, 1, 1, 0, 0, 0))
                    entry.create_system = 0
                    if name in updates:
                        archive.writestr(entry, updates[name])
                        expected[name] = hashlib.sha256(updates[name]).hexdigest().upper()
                    else:
                        with source.open(name) as src, archive.open(entry, "w") as dst:
                            shutil.copyfileobj(src, dst, 1024 * 1024)
                        with source.open(name) as src:
                            expected[name] = digest(src)
    expected.update({prefix + name: sha for name, sha in hashes.items()})
    if kind == SERVER:
        expected["Frost1211.zip"] = WORLD_HASH
    with ZipFile(output) as check:
        require(check.namelist() == sorted(expected), "Неожиданный состав итогового архива")
        for name, sha in expected.items():
            with check.open(name) as member:
                require(digest(member) == sha, f"Неверная копия файла {name}")


def main(baseline, jars, output):
    mods = {
        GROUND: read_mod(jars / GROUND, "luckygroundwork", (
            "groundwork/TrustCampaign.class", "groundwork/TrustGathering.class",
            "groundwork/mixin/DeathNoticeMixin.class", "groundwork/mixin/TrustNoticeMixin.class",
            "groundwork/SableTailor.class", "groundwork/ui/SableWorkshopClient.class",
            "groundwork/QuestBridge.class", "groundwork/ui/TrustScreen.class",
        )),
        LYNX: read_mod(jars / LYNX, "frostlynx", (
            "fw/lynx/Watch.class", "fw/lynx/Lynx.class", "fw/lynx/Combat.class",
            "fw/lynx/Tower.class", "fw/lynx/Stash.class", "fw/lynx/StashScreen.class",
            "assets/frostlynx/animations/entity/lynx_lamplighter.animation.json",
            "assets/frostlynx/geo/entity/lynx_lamplighter.geo.json",
            "assets/frostlynx/textures/entity/lynx_lamplighter.png",
        )),
    }
    # server.ps1 reads the first line as the Groundwork checksum.
    hashes = {GROUND: hashlib.sha256(mods[GROUND]).hexdigest().upper(), ATLAS: ATLAS_HASH,
              LYNX: hashlib.sha256(mods[LYNX]).hexdigest().upper()}
    output.mkdir(parents=True, exist_ok=True)
    require(not any(output.iterdir()), "Выберите пустой каталог вывода")
    lock, artifacts, checksums = [], [], {}
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        for kind in (SERVER, GUEST):
            path = work / f"FrostWar-{VERSION}-BlueWatch-{kind}"
            assemble(baseline, path, kind, mods, hashes, lock)
            checksums[path.name] = file_hash(path)
            artifacts.append(dict(file=path.name, bytes=path.stat().st_size, sha256=checksums[path.name]))
        manifest = work / f"FrostWar-{VERSION}-manifest.json"
        manifest.write_bytes(encoded({
            "version": VERSION, **PLATFORM, "base": "v0.9.6",
            "world": dict(width=5500, depth=5500, luckyBlocks=3015, archiveSha256=WORLD_HASH),
            "artifacts": artifacts, "firstPartyMods": [dict(file=k, sha256=v) for k, v in hashes.items()],
            "serverModLock": lock,
        }))
        checksums[manifest.name] = file_hash(manifest)
        (work / "SHA256SUMS.txt").write_bytes(sums(checksums))
        for path in list(work.iterdir()):
            path.rename(output / path.name)
    print(sums(checksums).decode("ascii"), end="")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("python pack.py <архивы v0.9.6> <каталог двух JAR v0.9.7> <пустой каталог>")
    try:
        main(*map(Path, sys.argv[1:]))
    except (OSError, KeyError, ValueError, BadZipFile) as exc:
        raise SystemExit(f"Ошибка сборки — {exc}") from None
