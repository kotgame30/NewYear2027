"""Tools for the isolated exhibition only. Never apply to an existing player save."""
import json


def _json(data):
    return json.dumps(data, ensure_ascii=False, separators=(',', ':'))


def _sign(x, y, z, lines, color="white"):
    messages = ",".join("'" + _json({"text": s}) + "'" for s in lines)
    return (f'setblock {x} {y} {z} minecraft:spruce_wall_sign[facing=north]'
            f'{{front_text:{{messages:[{messages}],color:"{color}",has_glowing_text:1b}}}}')


def _recipe():
    pages = []
    for title, body in (
        ("ЗАКАЗ  № 3", "Страж просит три заряда и запасную порцию с собой.\n\nВ котёл над синим огнём залей воду. Добавь кварц и кость. Подожди шесть секунд."),
        ("РОЗЛИВ", "ПКМ по котлу пустой бутылкой. Влей зелье в медный слив над насосом. Не пей!\n\nВторую бутылку оставь себе. В котле хватит ещё на одну."),
        ("ПРИВОД", "Пустой рукой открой малый кран над стеклом колбы. Ручка встанет вдоль трубы.\n\nКрути рукоять справа от слива до трёх порций. Проверь медью."),
        ("ПРОБА", "Закрой кран. Нажми на корпус для взвода и ещё раз для выпуска. Отойди за угол. В ходе выпуска ПКМ остановит колбу.\n\nСоседние колбы принимают другие смеси."),
    ):
        page = [{"text": title + "\n\n", "color": "dark_purple", "bold": True}, {"text": body}]
        pages.append(_json(page))
    return _json(dict(title="Заказ караула", author="Лаборатория", pages=pages))


def laboratory(welcome):
    """Build the same manual delivery chain as PowerTrial.kettle with no fluid preloaded."""
    assert "tag @s add frostbases_playground" in welcome and "Заказ караула" not in welcome
    lines = [line for line in welcome.splitlines() if not line.startswith(
        ('gamemode ', 'tp ', 'spawnpoint ', 'tellraw ', 'item replace entity @s hotbar.'))]
    lines += [line for line in welcome.splitlines() if line.startswith("item replace entity @s hotbar.8 ")]
    lines += [
        "gamemode survival @s", "tp @s 103.35 61 47.83 0 -12", "spawnpoint @s 103 61 47 0",
        "setblock 102 64 50 minecraft:air",
        _sign(102, 64, 50, ["ХРУПКОСТЬ", "Вода · кварц", "Кость · 6 с", "Бутылка →"], "white"),
        _sign(105, 63, 50, ["ПОДАЧА", "1. В слив", "2. Вход колбы", "3. Рукоять"], "yellow"),
        "setblock 102 62 51 minecraft:soul_campfire",
        "setblock 102 63 51 minecraft:cauldron",
        "data merge block 103 62 51 {post:{on:0b}}",
        "item replace entity @s hotbar.1 with minecraft:written_book[minecraft:written_book_content=" + _recipe() + "]",
        "item replace entity @s hotbar.2 with minecraft:water_bucket",
        "item replace entity @s hotbar.3 with minecraft:quartz",
        "item replace entity @s hotbar.4 with minecraft:bone",
        "item replace entity @s hotbar.5 with minecraft:glass_bottle",
        "item replace entity @s hotbar.6 with minecraft:glass_bottle",
        "item replace entity @s hotbar.7 with minecraft:copper_ingot",
        "item replace block 105 62 51 container.9 with minecraft:water_bucket",
        "item replace block 105 62 51 container.10 with minecraft:quartz 3",
        "item replace block 105 62 51 container.11 with minecraft:bone 3",
        "item replace block 105 62 51 container.12 with minecraft:glass_bottle 7",
        'tellraw @s {"text":"Заказ караула   •   2  Рецепт     9  Путеводитель","color":"gold"}',
    ]
    return "\n".join(lines) + "\n"
