"""Repackage the pinned 0.9.13 client and server locally, without starting either."""
import argparse
import hashlib
import json
import shutil
import struct
import tempfile
import zipfile
from pathlib import Path


BASE = "FrostWar-0.9.13"
DIST = BASE + "-Market"
TITLE = "FROST WAR · Торговая площадь"
PORT = 39579
ADDRESS = f"127.0.0.1:{PORT}"
JAR = "FrostMarket.jar"
SOURCES = {
    "-Guest.mrpack": "ceb922cdc38e528f19e9de7f4c35a9605ecd30e07f32fac45403ed0d2c1e1651",
    "-Server-Setup.zip": "43c57574af3c76c518c2da1a86a26bd4a54c042810263156041cdc1498c4bc37",
}


def digest(path):
    with path.open("rb") as stream:
        h = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected 0.9.13 input near {old!r}")
    return text.replace(old, new)


def powershell(raw, setup):
    text = raw.decode("utf-8-sig")
    text = once(text, "[switch]$Magpie,", "[switch]$Magpie=$true,")
    text = once(text, "$Port=" + ("39485" if setup else "25565"), f"$Port={PORT}")
    text = once(text, "'runtime-three-trials'", "'runtime-market'")
    text = once(text, "'FrostTrials.jar'", f"'FrostTrials.jar','{JAR}'")
    # A separate marker prevents accidental adoption of a renamed campaign directory.
    text = text.replace("frost-1211.marker", "frost-market.marker")
    if not setup:
        text = once(text, "'-Dfrost.fjord=true'", "'-Dfrost.fjord=true' '-Dfrost.market.place=true'")
        text = once(text, "server-ip=127.0.0.1", "motd=Frost War - Market\r\nserver-ip=127.0.0.1")
    return text.encode("utf-8-sig")


def local_server():
    # ServerList.load in 1.21.1 reads an uncompressed NBT compound with a list of compounds.
    def utf(s):
        data = s.encode("utf-8")
        return struct.pack(">H", len(data)) + data
    entry = b"\x08" + utf("name") + utf(TITLE) + b"\x08" + utf("ip") + utf(ADDRESS)
    return (b"\x0a" + utf("") + b"\x09" + utf("servers") + struct.pack(">Bi", 10, 1)
            + entry + b"\x01" + utf("hidden") + b"\x00\x00\x00")


def client_changes(archive, jar):
    index = json.loads(archive.read("modrinth.index.json").decode("utf-8-sig"))
    if any(row["path"].casefold() == "servers.dat" for row in index["files"]):
        raise ValueError("The guest profile already manages its own server list")
    index.update(name=TITLE, versionId="0.9.13-market.1",
                 summary="FrostMarket · Доска, поставки и личный обмен · Отдельный профиль")
    return {
        "modrinth.index.json": json.dumps(index, ensure_ascii=False, indent=2).encode("utf-8"),
        "overrides/mods/" + JAR: jar,
        "overrides/servers.dat": local_server(),
    }


def server_changes(archive, jar):
    sums = archive.read("SHA256SUMS.txt").rstrip() + b"\n"
    sums += f"{hashlib.sha256(jar).hexdigest()}  {JAR}\n".encode("ascii")
    guide = archive.read("README.md").decode("utf-8-sig")
    guide = once(guide, "# FROST WAR 0.9.13 · Три испытания", f"# {TITLE} · 0.9.13 Market")
    guide = once(guide, "runtime-three-trials", "runtime-market")
    guide = once(guide, "127.0.0.1:39485", ADDRESS)
    guide = once(guide, "Импортируйте Guest.mrpack в новый профиль.",
                 f"Импортируйте {DIST}-Guest.mrpack в новый профиль. В него уже добавлен локальный сервер «{TITLE}».")
    guide = once(guide, "Распакуйте Server-Setup.zip отдельно", f"Распакуйте {DIST}-Server-Setup.zip отдельно")
    guide = once(guide, "3. Северный атлас", """3. Рядом со стартом под навесом стоит доска (1682 66 −1573). Откройте её правой кнопкой мыши и нажмите «Спрос поселения». Выберите первую поставку и отнесите партию торговцу. Для торговли с местными продавцами или обмена с игроком нажмите Shift + правую кнопку мыши. Кошелёк можно сделать из кожи и нити.
4. Для личной договорённости повесьте записку. Для проверяемой поставки выберите «Заказ». Исполнитель отвечает в письмах и подписывает условия у доски. Заказчик открывает ответ и вносит награду, пока оба у доски. Товар сдают и забирают здесь же во вкладке «Мои».

## Остальная карта

Северный атлас""")
    return {
        "Start-DeepWinter.ps1": powershell(archive.read("Start-DeepWinter.ps1"), True),
        "server.ps1": powershell(archive.read("server.ps1"), False),
        "SHA256SUMS.txt": sums,
        "README.md": guide.encode("utf-8"),
        JAR: jar,
    }


def repack(source, dest, jar, client):
    with zipfile.ZipFile(source) as src, zipfile.ZipFile(dest, "x") as out:
        if client and any(n.casefold().endswith("/servers.dat") for n in src.namelist()):
            raise ValueError("Existing servers.dat in 0.9.13")
        changes = (client_changes if client else server_changes)(src, jar)
        # Stream the original map and jars. Avoid a second 467 MB map buffer and recompression.
        for member in src.infolist():
            name = member.filename
            if name in changes:
                out.writestr(name, changes.pop(name), zipfile.ZIP_DEFLATED)
            else:
                with src.open(member) as reader, out.open(name, "w") as writer:
                    shutil.copyfileobj(reader, writer, 1024 * 1024)
        for name, data in changes.items():
            out.writestr(name, data, zipfile.ZIP_DEFLATED)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path)
    parser.add_argument("--work", type=Path, default=Path(__file__).resolve().parents[3])
    args = parser.parse_args()
    jar_path = args.work / "build" / JAR
    with zipfile.ZipFile(jar_path) as market:
        if "fw/market/Market.class" not in market.namelist() or market.testzip():
            raise ValueError("Expected a complete FrostMarket.jar")
    jar = jar_path.read_bytes()
    args.out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.out) as folder:
        files = []
        for suffix, expected in SOURCES.items():
            source = args.work / (BASE + suffix)
            if digest(source) != expected:
                raise ValueError(f"Input differs from 0.9.13 release: {source}")
            packed = Path(folder) / (DIST + suffix)
            repack(source, packed, jar, suffix.endswith(".mrpack"))
            files.append(packed)
        sums = Path(folder) / (DIST + "-SHA256SUMS.txt")
        sums.write_text("".join(f"{digest(p)}  {p.name}\n" for p in files), encoding="ascii")
        for path in [*files, sums]:
            print(path.replace(args.out / path.name))


if __name__ == "__main__":
    main()
