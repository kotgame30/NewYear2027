"""Adventure-safe, player-craftable written book. Only local page links."""
import json
import make_power as P

# Two short indexes, with local links. No commands or external links.
HOME=[
    ("Мой первый дом", "Поставь ядро в центре дома. Оставь место сверху.\n\nНажми пустой рукой. Осмотри границы. Если всё внутри, подтверди дом."),
    ("Спрятать вещи", "Сейф ставь внутри дома. Освободи ещё по блоку справа и сверху.\n\nОткрой и привяжи. Гостю можно дать вклад без выдачи."),
    ("Зажечь свет", "К боку динамо добавь провод. Поставь лампу прямо на него.\n\nЗажми ПКМ на ручке. Если темно, нажми по лампе."),
    ("Первая тревога", "Концевик язычком к двери. Под ним и звонком протяни провод. Открой дверь.\n\nТок не нужен. Оба прибора ставь сам."),
    ("Мотор и запас", "Уголь в топку. Рычаг внизу — пуск. Выход слева.\n\nПодключи к низу батареи. Если мотор встанет, запас пойдёт в сеть."),
    ("Дверь с замком", "Провод под порог. Над ним — замок. Нужен ток. Выдай карту через замок.\n\nДверь закроется сама. Часы меняют сторону сдвига."),
    ("Камера и экран", "Объектив и экран ставь сам. Ток и сигнал идут по общему проводу.\n\nПКМ по экрану. Лист во второй руке нужен для снимка."),
    ("Тайный ход", "Зажми Shift и нажми по тайнику. Запомни стук по двум рядам.\n\nИли коснись пером тайника, потом рамки с предметом."),
    ("Пропал свет", "Щёлкни медным слитком по кабелю. Ищи разрыв или закрытый рычаг.\n\nНожницы на стыке размыкают его и соединяют снова."),
]
WORK=[
    ("Два рубежа", "Пост, датчики и рупор на общей линии. Дай ток. Пылью меняй номер.\n\nShift + ПКМ на посте. Прими приборы. Дай пробный сигнал."),
    ("Вход и выход", "Плиты у боков реле. Часами задай ход. Запитай снизу.\n\nЛампа редстоуна спереди. Теперь пройди по плитам туда и обратно."),
    ("Перед рейдом", "Заряди нитью петлю и снежками снегомёт. Медь покажет зону.\n\nПустой рукой поставь на взвод. Проверь свой путь к выходу."),
    ("Проверить вещь", "Заряди приёмник у батареи. Покупку во вторую руку. Нажми Shift + ПКМ приёмником.\n\nСними ножницами. Приманка звучит!"),
    ("Поймать сигнал", "Со свободной второй рукой Shift + ПКМ меняет волну.\n\nЗажми ПКМ. Встань сбоку, повтори. Громче не всегда значит ближе."),
    ("Туман и завеса", "Мёд мешает ломать стены. Ночное зрение даёт пелену.\n\nПравой кнопкой взвод, ещё раз — пуск. Укройся за углом. Заденет всех."),
    ("Отдать заказ", "Назови бумагу на наковальне и нажми ею по доске.\n\nВ допуске колбы закажи одну порцию. Это не даст гостю ключей."),
    ("Оставить свет", "Щиток питается с тыла. Верх отдай цеху, бок — выходу.\n\nРядом поставь рычаг эвакуации. Выбери верх. Сбрось его."),
    ("Залить тамбур", "Вентиль у пола. Закрой двери. Медь покажет щели или расход воды.\n\nВедро — в корпус. Крути вентиль для пуска и для слива."),
    ("Печать и мел", "С мелом во второй руке строят общее. Печать разрушит личное.\n\nДо нуля нажми пустой рукой для отмены. Иначе уходи из дома."),
]
def link(caption,page):
    return dict(text=caption,color="#20565b",underlined=True,
                clickEvent=dict(action="change_page",value=str(page)))

def emit():
    pages=[[],[]]
    for index,(title,entries) in enumerate((("НАЧАТЬ ДОМА",HOME),("МАСТЕРСКАЯ",WORK))):
        menu=pages[index]
        menu.extend(["",dict(text=title,bold=True,color="dark_red"),"\n"])
        for i,(name,body) in enumerate(entries,1):
            menu.extend(["\n",link(f"{i}. {name}",len(pages)+1)])
            pages.append(["",dict(text=name,color="#842d25",bold=True),"\n\n",body,"\n\n",link("‹ К разделам",index+1)])
        menu.extend(["\n\n",link("‹ Начать дома" if index else "Мастерская ›",2-index)])
    book=dict(title="Книга механика",author="Северная экспедиция",generation=2,resolved=True,
              pages=[json.dumps(page,ensure_ascii=False,separators=(",",":")) for page in pages])
    result=dict(id="minecraft:written_book",count=1,components={"minecraft:written_book_content":book})
    P.write(P.DATA/"recipe/mechanics_journal.json",dict(type="minecraft:crafting_shaped",category="misc",
        pattern=["C","B"],key=dict(C=dict(item="minecraft:copper_ingot"),B=dict(item="minecraft:book")),result=result))
    trigger=dict(trigger="minecraft:inventory_changed",conditions=dict(items=[dict(items="minecraft:copper_ingot")]))
    P.write(P.DATA/"advancement/recipes/mechanics_journal.json",dict(parent="minecraft:recipes/root",
        criteria=dict(material=trigger),rewards=dict(recipes=["frostbases:mechanics_journal"])))

if __name__=="__main__":emit()
