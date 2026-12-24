"""Adventure-safe, player-craftable written book. Only local page links."""
import json
import make_power as P

# One practical problem per spread. ProofClient measures real font wraps at 114 px.
CARDS=[
    ("Зажечь свет", "К боку динамо — провод. На провод — лампу.\n\nЗажмите ПКМ на ручке. Если темно, щёлкните лампу. Медь на проводе покажет разрыв."),
    ("Первая тревога", "Язычок концевика направьте к двери. Под ним и звонком проложите провод. Откройте дверь.\n\nТок не нужен. Приборы ставит один мастер. Медь покажет линию."),
    ("Два рубежа", "Посту нужен ток. Свяжите датчики и рупор проводом. Редстоун сменит номер линии.\n\nShift + ПКМ на посте. Дайте пробный сигнал. Он сам стихнет."),
    ("Увидеть двор", "Запитайте оптику и пост одной линии. ПКМ по экрану.\n\nДля снимка нужен лист во второй руке. Отпечаток можно продать. Он выцветает."),
    ("Нет питания", "Уголь в топку, рычаг на пуск. Выход за левой половиной. Батарея берёт ток у основания.\n\nПроверьте стыки медью. Ножницы на проводе размыкают и чинят стык."),
    ("Вход и выход", "Подведите плиты к бокам реле. Часами задайте «А → Б». Лампа спереди.\n\nПройдите слева направо. Обратно пройдёте без света."),
    ("Перед рейдом", "Зарядите резерв. Отведите свет на боковую ветку. Выход проверьте изнутри.\n\nЗагрузите нить в петлю, снежки в снегомёт. Медь покажет сектор. ПКМ ставит на взвод."),
    ("Проверить вещь", "Зарядите приёмник у накопителя. Покупку во вторую руку. С приёмником нажмите Shift + ПКМ в воздух.\n\nПовторите с ножницами. Снятая метка всё ещё в эфире!"),
    ("Поймать сигнал", "Освободите вторую руку. Shift + ПКМ меняет волну, удержание ПКМ слушает эфир.\n\nСделайте замер из пары мест. Сильный сигнал бывает и у приманки."),
    ("Облако и отход", "Залейте мёд в колбу. ПКМ — взвод, ещё раз — пуск вручную. Укройтесь за углом. Облако заденет своих.\n\nДля завесы залейте ночное зрение в пустую колбу."),
    ("Отдать заказ", "Назовите бумагу на наковальне. Возьмите её и откройте доску. Проверьте текст и подпись.\n\nС гостем делитесь нужным прибором. Права на сейф отдельные."),
    ("Печать и мел", "Печать сотрёт личное. Для общего возьмите мел во вторую руку.\n\nДва ока — осмотр. До нуля отмените пустой рукой. Плата сгорит.")
]

def link(caption,page):
    return dict(text=caption,color="#20565b",underlined=False,
                clickEvent=dict(action="change_page",value=str(page)))

def emit():
    pages=[["",dict(text="КНИГА МЕХАНИКА",bold=True,color="dark_red"),"\n"]]
    for num,(name,body) in enumerate(CARDS,2):
        pages[0].extend(["\n",link(f"{num-1}. {name}",num)])
        pages.append(["",dict(text=name,color="#842d25",bold=True),"\n\n",body,"\n",link("‹ Оглавление",1)])
    book=dict(title="Книга механика",author="Северная экспедиция",generation=2,resolved=True,
              pages=[json.dumps(page,ensure_ascii=False,separators=(",",":")) for page in pages])
    result=dict(id="minecraft:written_book",count=1,components={"minecraft:written_book_content":book})
    P.write(P.DATA/"recipe/mechanics_journal.json",dict(type="minecraft:crafting_shaped",category="misc",
        pattern=["C","B"],key=dict(C=dict(item="minecraft:copper_ingot"),B=dict(item="minecraft:book")),result=result))
    trigger=dict(trigger="minecraft:inventory_changed",conditions=dict(items=[dict(items="minecraft:copper_ingot")]))
    P.write(P.DATA/"advancement/recipes/mechanics_journal.json",dict(parent="minecraft:recipes/root",
        criteria=dict(material=trigger),rewards=dict(recipes=["frostbases:mechanics_journal"])))

if __name__=="__main__":emit()
