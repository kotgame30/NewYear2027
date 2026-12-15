"""Read local, stopped FROST WAR 0.8.x worlds. Requires nbtlib==2.0.4."""
import argparse
from collections import Counter
from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import sys
import uuid

import nbtlib

TICKS_PER_HOUR = 20 * 60 * 60
WALK = ("walk_one_cm", "crouch_one_cm", "sprint_one_cm")
LUCKY = {"luckygroundwork:" + k for k in ("lucky_block", "aurora_block", "eclipse_block")}


@dataclass
class Session:
    manifest: bytes
    players: dict
    outcomes: Counter
    wild: dict
    retired: set


def count(value):
    if not isinstance(value, int) or value < 0:
        raise ValueError("Недопустимый счётчик статистики")
    return int(value)


def snapshot(root):
    sites = (root / "lucky-sites.tsv").read_bytes()
    if len(sites.splitlines()) != 289:
        raise ValueError("Ожидается реестр 288 стартовых точек FROST WAR 0.8.x")
    journal = nbtlib.load(root / "lucky-integrated.nbt")
    if journal.get("format") != 1:
        raise ValueError("Неизвестный формат журнала")
    players = {}
    for key, row in journal.get("winterStats", {}).items():
        players[uuid.UUID(key)] = Counter(
            blocks=count(row.get("BLOCKS", 0)), coins=count(row.get("COINS", 0)))
    for file in (root / "stats").glob("*.json"):
        stats = json.loads(file.read_text(encoding="utf-8"))["stats"]
        custom = stats.get("minecraft:custom", {})
        mined = stats.get("minecraft:mined", {})
        crafted = stats.get("minecraft:crafted", {})
        ores = sum(count(v) for key, v in mined.items() if key == "minecraft:ancient_debris"
                   or (key.startswith("minecraft:") and key.endswith("_ore")))
        player = players.setdefault(uuid.UUID(file.stem), Counter())
        player.update(ticks=count(custom.get("minecraft:play_time", 0)),
                      walk=sum(count(custom.get("minecraft:" + k, 0)) for k in WALK),
                      ore=ores, crafted=sum(count(n) for n in crafted.values()),
                      atlases=count(crafted.get("luckygroundwork:field_atlas", 0)),
                      broken=sum(count(mined.get(k, 0)) for k in LUCKY),
                      deaths=count(custom.get("minecraft:deaths", 0)))
    outcomes = Counter({k: count(v) for k, v in journal.get("luckyOutcomes", {}).items()})
    return Session(hashlib.sha256(sites.replace(b"\r\n", b"\n")).digest(), players, outcomes,
                   dict(journal.get("wild", {})), set(journal.get("used", {})))


def change(now, previous):
    if now.manifest != previous.manifest or not now.players.keys() >= previous.players.keys():
        raise ValueError("Разные реестры точек или пропали записи игроков")
    if not now.retired >= previous.retired or any(now.wild.get(k) != v for k, v in previous.wild.items()):
        raise ValueError("История точек не совпадает")

    def delta(new, old):
        if not new >= old:
            raise ValueError("Счётчик уменьшился. Проверь порядок копий и сброс статистики")
        return new - old

    return Session(now.manifest,
                   {k: delta(v, previous.players.get(k, Counter())) for k, v in now.players.items()},
                   delta(now.outcomes, previous.outcomes),
                   {k: v for k, v in now.wild.items() if k not in previous.wild},
                   now.retired - previous.retired)


def fmt(number):
    return f"{number:.1f}".replace(".", ",")


def markdown(session, interval):
    people = [session.players[k] for k in sorted(session.players)]
    total = sum(people, Counter())
    opened = total["blocks"]
    results = sum(session.outcomes.values())
    lines = ["# FROST WAR · наблюдения за игрой", "",
             "Период между двумя копиями." if interval else "За всю историю сохранённых счётчиков.", "",
             f"Засчитано открытий — **{opened}**. Появилось дополнительных точек — **{len(session.wild)}**.",
             f"Снято с повторной выдачи — {len(session.retired)}. Всего результатов в таблице — {results}.", "",
             "| Участник | Минуты | Пешком, м | Открытия | В час | Руда | Крафт | Атласы | Монеты | Смерти |",
             "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|"]
    for i, p in enumerate(people, 1):
        ticks = p["ticks"]
        minutes = fmt(ticks / 1200) if ticks else "—"
        rate = fmt(p["blocks"] * TICKS_PER_HOUR / ticks) if ticks >= TICKS_PER_HOUR else "—"
        lines.append(f"| {i} | {minutes} | {p['walk']/100:.0f} | {p['blocks']} | {rate} | "
                     f"{p['ore']} | {p['crafted']} | {p['atlases']} | {p['coins']} | {p['deaths']} |")
    lines += ["", "## Как читать результаты", "",
              "- Номера присвоены в пределах отчёта. Между разными списками игроков они могут меняться.",
              "- Время берётся из статистики Minecraft и включает лобби и простои. Темп показан от одного игрового часа. Прочерк означает, что данных мало.",
              "- Пешком учитывает ходьбу, приседание и бег. Перемещения командами сюда не входят.",
              "- Руда — разбитые ванильные рудные блоки и древние обломки. Крафт — количество созданных единиц, включая атласы. Повторная переработка может увеличить цифры.",
              "- Открытия учитывает журнал мода. Монеты включают другие источники начислений. Потраченные монеты не вычитаются.",
              "- Новые точки могут остаться ненайденными. Защита от повторной выдачи отмечает также заменённые блоки."]
    if total["broken"] != opened:
        lines.append(f"- Статистика Minecraft зарегистрировала {total['broken']} разрушений блоков с вопросом. "
                     "Сверь замены, повторные попытки и доступность файлов статистики.")
    if results != opened:
        lines.append("- Число исходов отличается от числа открытий. Таблица ведётся с 0.8.1. "
                     "Для обновлённого мира сравни две копии после переноса.")
    if results:
        lines += ["", "## Что выпало по основной таблице", ""]
        labels = {"cache":"Запасы", "feast":"Провизия", "aurora":"Сияние", "share":"Доля",
                  "star":"Звезда", "echo":"Эхо", "diamond_echo":"Эхо с алмазом",
                  "frost":"Стужа", "steps":"Чужие шаги", "choir":"Куриный хор",
                  "signal":"Перекличка (попытки)"}
        by_name = Counter()
        for key, value in session.outcomes.items():
            by_name[labels.get(key, "Другие строки")] += value
        lines += [f"- {name} — {n}" for name, n in by_name.most_common()]
        if session.outcomes.get("signal",0):
            lines += ["", "Перекличка учитывается при открытии блока. Успех пары, одиночный выигрыш "
                      "и пропущенные попытки в сохранении не различаются."]
        lines += ["", "Имена означают строки стандартной таблицы. Изменённые правила и фактический подбор вещей проверяй отдельно."]
    return "\n".join(lines)+"\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--before", type=Path)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    session = snapshot(args.world)
    if args.before:
        session = change(session, snapshot(args.before))
    result = markdown(session, bool(args.before))
    if args.out:
        roots = (args.world, args.before) if args.before else (args.world,)
        if any(args.out.resolve().is_relative_to(root.resolve()) for root in roots):
            parser.error("Сохраняй отчёт за пределами игрового мира")
        with args.out.open("x", encoding="utf-8") as file:
            file.write(result)
    else:
        sys.stdout.write(result)


if __name__ == "__main__":
    main()
