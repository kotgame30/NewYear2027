# Реестр модов и проверок

[Очередь](BACKLOG.md) · [Сборка двух модов FROST WAR](SOURCE-MAP.md) · [Предыдущие исследования с точными публикациями](MOD-REVIEW-2026-12-14.md)

## P01 · 0.9.16

[Боевая сборка](../frost/42-fjord/COMBAT.md) использует четыре оригинальных мода и автоматическую локальную подготовку TaCZ. Далее приведены результаты исходной проверки.

## P01 · Результат 04.1 · 27 декабря 2026

[Установка](../frost/41-skill-trial/prepare.py) · [разбор испытаний](../frost/41-skill-trial/README.md) · [измерения](../frost/41-skill-trial/results.json)

На изолированной копии 0.9.13-whiteforest.1 совместно работают Better Combat 2.4.0, playerAnimator 2.0.4, Cloth Config 15.0.166 и TaCZ 1.2.0-hotfix2. Важны серверная проверка дистанции, обычный размашистый удар, список доступных GunId и рецептов, настройки стекла, щита и отдельных областей попаданий. Состав старых 16 навыков сохранён. Личная маскировка через KeepItSecret 1.0.3 не подходит, скрытие имён за стеной действует и для союзников. В общую пару он не входит.

Данные оружия изменены только в локальной копии. До поставки отдельно проверить условия распространения ресурсов, два реальных клиента, доступность материалов и совместную игру. Сторонние JAR и набор TaCZ в репозиторий не добавлены.

## P01 · Выбор для этапа 04.1 · 27 декабря 2026

[Обоснование и перевод](skills-04/README.md) · [Файлы и версии](skills-04/selection.json) · [Все пункты ТЗ](skills-04/routes.tsv) · [Пять профилей](skills-04/TRIAL.md)

Роман утвердил для пробы на 0.9.13-whiteforest.1 Better Combat 2.4.0, playerAnimator 2.0.4, Cloth Config 15.0.166 и TaCZ 1.2.0-hotfix2. На первом стенде оставить только Glock 17, СКС и M870. KeepItSecret 1.0.3 — отдельно. Create и FrostBases сохраняются. Алхимия использует штатную стойку, магию планируем в FROST WAR. Ars Nouveau и Curios оставлены для сравнения. Simply Swords, SecurityCraft и Better Brewing отложены.

Решение касается отбора для проверки. Измерения ниже относятся к более ранним конфигурациям. Баланс и общий запуск с Белым лесом предстоит проверить на копии.

## B14 · Отдельный профиль баз 25 декабря 2026

[FrostBases 0.8.1](../frost/32-bases/README.md) · Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21. Один JAR для сервера и клиента. Выбор зависимостей этого кандидата сделан по прямому разрешению Олега от 24.12. Автономному моду достаточно NeoForge. Сборка профиля не требует изменения версий основной кампании.

- На полигоне установлены [Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61) и [Create: New Age 1.2.0](https://modrinth.com/mod/create-new-age/version/IwtuwMZy), [EMI 1.1.24](https://modrinth.com/mod/emi/version/5sIPA1To) только на клиенте. Проверены муфта, ручная подача жидкости и два поршня с бочками через границу защиты. Переносные стыки, поезда и произвольные чужие приводы требуют отдельной проверки.
- В Зимнем дворе используются те же Create и New Age. Дверь открывается через реле, насос подаёт мёд. Для 12 сцен клиент подключает Ponder 1.0.82 из поставки Create. [Сборка](../frost/32-bases/README.md#сборка) не включает библиотеку в мод. На отдельном сервере без Create проверены два клиента без Ponder.
- В 0.8.1 [колбы](../frost/32-bases/FIELD-GUIDE.md#как-обойти-колбу) и затвор принимают также местные материалы. Пчёлы и ульи ванильные. [Шаблон пасеки](../frost/32-bases/tools/winter_apiary.py) необязателен. Новых зависимостей игры нет.
- В отдельной лаборатории добавлены [Aspect Alchemy 2.4.0](https://modrinth.com/mod/aspect-alchemy/version/4qOYzu6P) и [Architectury 13.0.8](https://modrinth.com/mod/architectury-api/version/ZxYGwlk0). Используется стандартная порция жидкости без зависимости ядра баз от алхимического мода. Сохранения лаборатории открывать только с её составом.
- [Сравнение механизмов, исходники, лицензии и ограничения](../frost/32-bases/OPTIONAL-NIGHT.md) · [Серверные проверки](../frost/32-bases/CHECKS.md) · [Экономика комплектов](../frost/32-bases/BALANCE-NIGHT.md). Сторонние JAR и миры в Git не добавляются. Специализации и личные карты не привязаны к этим расширениям.

## P01 · Проверка навыков 24 декабря 2026

[Технический итог](../frost/36-skill-check/README.md) · [Механики и ограничения](../frost/36-skill-check/CHECKS.md) · [24 файла сборки](../frost/36-skill-check/modules.tsv) · [127 узлов](../frost/36-skill-check/coverage.tsv) · [16 особых правил](../frost/36-skill-check/special.tsv) · [Зависимости и SHA-512](../frost/36-skill-check/qa/profiles.json) · [Протокол](../frost/36-skill-check/results.json)

**Клиент и сервер.** Minecraft Java 1.21.1, NeoForge 21.1.268, Java 21. Основа [0.9.13](https://github.com/kotgame30/NewYear2027/releases/tag/v0.9.13) и зависимый локальная сборка W11. Сверены 10 загрузок и 14 встроенных модов в каждой паре. 15 основных профилей, в каждом отдельный сервер на loopback и два запуска Demo со встроенным сервером. В дополнительных копиях протестированы [правка опыта](../frost/36-skill-check/skill-xp.patch) и [фильтр автоматизации](../frost/36-skill-check/skill-guard.patch). Число профилей не означает число одновременных игроков. Живую группу, задержку сети и FPS не измеряли.

**Правило от 25.12.** По [C01](COORDINATION.md) ответственный самостоятельно выбирает моды направления. [№36](https://github.com/kotgame30/NewYear2027/issues/36) служит для конкретных пересечений с прогрессией. Эти пробы P01 остаются техническими результатами. Для первой пробы предложены существующая сборка, два обычных меча со специальной настройкой Better Combat и проверка скрытия имён вдвоём. У каждого кандидата в [таблице решений](../frost/36-skill-check/choices.tsv) указаны сложность, настройка рецептов и параметров, риск для темпа и нагрузки, проверка и оставшийся вопрос. Ни один новый мод в релиз не добавлен.

### Проверенные версии для семи направлений

Указаны сведения конкретного выпуска и профиль с фактическим результатом. В колонке RU посчитаны совпавшие с английским набором ключи, без оценки качества текста. Идентификаторы лицензий из карточек проектов нужны для сверки перед поставкой. Архив P01 не содержит сторонних JAR.

| Проверка | Мод и публикация | Зависимости и условия | Что получилось и что ограничивает выбор | Освоение и RU | Предложение |
|---|---|---|---|---|---|
| 24.12.26 | [Better Combat 2.4.0+1.21.1-neoforge](https://modrinth.com/mod/better-combat/version/VhIOvcXP) · 2026-07-14 · release · обе стороны · [LicenseRef-All-Rights-Reserved](https://modrinth.com/mod/better-combat) | `melee` · Player Animator 2.0.4 и Cloth Config 15.0.166 | Две руки чередуются с раздельным износом. При стандартных настройках «Точный замах» перестал влиять на союзника. В испытанной серии изменился урон основной цели. Остаются синхронизация движений и нагрузка при ударе по группе. | Средняя · 43/49 | С настройкой |
| 24.12.26 | [Simply Swords 1.70.2-1.21.1](https://modrinth.com/mod/simply-swords/version/nS0Yahr5) · 2026-08-27 · release · обе стороны · [LicenseRef-Custom](https://modrinth.com/mod/simply-swords) | `dual` · Architectury 13.0.12, Fzzy Config 0.7.7+fix1, Kotlin for Forge 5.13.0 и Simply Tooltips 0.1.5 на клиенте | Рапира допускает парный режим. Клеймор и молот отмечены двуручными. Два рецепта совместимости не загружаются. 140 предметов и 99 рецептов в своём пространстве имён. Много непереведённых строк и пересечение с собственной добычей. | Средняя · 597/2267 | Отложить |
| 24.12.26 | [TaCZ 1.2.0-hotfix2](https://modrinth.com/mod/timeless-and-classics-zero/version/ynVt8gti) · 2026-12-07 · release · обе стороны · [GPL-3.0-only](https://modrinth.com/mod/timeless-and-classics-zero) | `guns` · Внешние библиотеки сверх базы не потребовались | Пистолет расходует патроны, различает перезарядку, промах, стену и отказ. Событие пули может прийти при нулевом уроне. Клавиши пересекаются с рюкзаком и магией. Очереди и несколько стрелков потребуют замера. Из 20 HP без брони три пули часто снимают все. | Выше средней · 798/829 | Отдельная проба |
| 24.12.26 | [Ars Nouveau 5.14.0](https://modrinth.com/mod/ars-nouveau/version/QdnXYimH) · 2026-11-30 · release · обе стороны · [LicenseRef-All-Rights-Reserved](https://modrinth.com/mod/ars-nouveau) | `spell` · Curios 9.6.1 и уже имеющийся GeckoLib 4.9.6 | Проверены касание, снаряд, сковывание, отмена, стена, перехват и нехватка маны. На 10 блоках воспроизведён пролет сквозь движущуюся цель. Порталы меняют прохождение данжей. Массовые эффекты и сложные комбинации ещё не измерены. Появляется предупреждение карты для ars_nouveau:jar. | Высокая · 2325/2334 | Отдельная проба |
| 24.12.26 | [Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61) · 2026-04-21 · release · обе стороны · [LicenseRef-Create-Mod-License](https://modrinth.com/mod/create) | `control` · Вложенные компоненты Flywheel и Ponder | Автономный активатор видит ранги владельца. Тестовая поправка убрала доступ ко всем 16 и сохранила бонус самого игрока. Кинетический пресс не предоставляет FE. Суммирование личных бонусов с автоматической обработкой и нагрузка большого цеха. Для каждой машины нужно проверять владельца и ресурс. | Высокая · 3619/3639 | Уже в сборке |
| 24.12.26 | [Better Brewing 1.0.0](https://modrinth.com/mod/betterbrewing/version/o8Df6ZVU) · 2026-05-05 · release · обе стороны · [MIT](https://modrinth.com/mod/betterbrewing) | `brew` · Дополнительных библиотек не потребовалось | Аметист дал спешку. Обычные рецепты скорости и силы сохранились. Для проверенной левитации нужен панцирь шалкера. Нет русских соответствий 67 строкам из добавленного языкового набора. Прямой риск нагрузки низкий по составу, эффект на автоматическую варку не измерялся. | Низкая · 0/67 | По необходимости |
| 24.12.26 | [SecurityCraft v1.10.2.1](https://modrinth.com/mod/security-craft/version/X9nq0PvS) · 2026-06-28 · release · обе стороны · [MIT](https://modrinth.com/mod/security-craft) | `guard` · Дополнительных библиотек сверх сборки не потребовалось | У усиленного камня и кодовой панели твёрдость −1. У композита FrostBases она 128. Проверка касается обычного разрушения. Добавляются 671 предмет и параллельная защита построек. Частые сканирования датчиков и осада с турелями не проверены. | Высокая · 1563/1564 | Отложить |
| 24.12.26 | [KeepItSecret 1.0.3](https://modrinth.com/mod/keepitsecret/version/PJjgzyOy) · 2026-11-05 · release · предпочтительны обе стороны · [MIT](https://modrinth.com/mod/keepitsecret) | `veil` · В тесте установлен на обеих сторонах. У версии 1.0.3 есть клиентский обработчик. Установку только на сервер не проверяли. | Серверные правила переключились, имя тестового жителя скрылось за стеной и появилось при прямой видимости. По умолчанию правила выключены. Правила общие для мира. Влияние на подсказки союзников, имена настоящих игроков и нагрузку толпы ещё предстоит проверить. | Низкая · 0/3 | С настройкой |

Для KeepItSecret карточка проекта и выпуск 1.0.3 указывают разные стороны. В JAR есть клиентский обработчик пакета и изменение отрисовки подписей. В опыте мод установлен с обеих сторон. Нельзя считать подтверждённым скрытие имён на клиенте без мода. [Проект](https://modrinth.com/mod/keepitsecret) и [публикация 1.0.3](https://modrinth.com/mod/keepitsecret/version/PJjgzyOy).

### Дополнительные библиотеки в тех же испытаниях

| Проверка | Библиотека и версия | Лицензия проекта | Профиль и условия | Граница результата |
|---|---|---|---|---|
| 24.12.26 | [Curios 9.6.1+1.21.1](https://modrinth.com/mod/curios/version/8lywiRts) · release | [LGPL-3.0-or-later](https://modrinth.com/mod/curios) | spell, combat · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Kotlin for Forge 5.13.0](https://modrinth.com/mod/ordsPcFz/version/9ZlVvei8) · release | [LGPL-2.1-only](https://modrinth.com/mod/ordsPcFz) | sword, dual · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Player Animator 2.0.4+1.21.1-forge](https://modrinth.com/mod/playeranimator/version/HJZB6bmA) · beta | [MIT](https://modrinth.com/mod/playeranimator) | melee, combat, dual, tuned, pilot · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Simply Tooltips 0.1.5](https://modrinth.com/mod/simply-tooltips/version/Zb6dytvm) · release | [LicenseRef-Timefall-Development-License-1.2](https://modrinth.com/mod/simply-tooltips) | sword, dual · только клиент | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Cloth Config 15.0.166+neoforge](https://modrinth.com/mod/cloth-config/version/hKRoaPL6) · release | [LGPL-3.0-only](https://modrinth.com/mod/cloth-config) | melee, combat, dual, tuned, pilot · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Fzzy Config 0.7.7+fix1+1.21+neoforge](https://modrinth.com/mod/fzzy-config/version/jRuOkBAG) · release | [LicenseRef-TDL-M](https://modrinth.com/mod/fzzy-config) | sword, dual · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |
| 24.12.26 | [Architectury API 13.0.12+neoforge](https://modrinth.com/mod/architectury-api/version/xGfBrBzj) · release | [LGPL-3.0-only](https://modrinth.com/mod/architectury-api) | sword, dual · обе стороны | Загружена с указанными модами. Отдельная совместимость всех функций не проверялась. |

## E02–E04 и доска M09 · 27 декабря 2026

[FrostMarket 0.1.0](../frost/37-market/README.md) · обе стороны 0.9.13 · NeoForge 21.1.268, Groundwork 0.9.8, Traveler’s Backpack 10.1.41, лист Полевого атласа 0.9.0. В [Secure Trade 1.4.0](https://github.com/Navielon/SecureTrade/blob/f2fdd5589f5c2d18c856df34ff5048a930d4a3f0/common/src/main/java/com/securetrade/network/TradeLockPacket.java) пакет согласия содержит флаг. Нужны привязка к версии, сохранение двух инвентарей и скрытый лист, обмен опытом исключён. Применён собственный мод без добавочных библиотек. Автоматический маршрут пройден на сервере. Визуал и удобство требуют приёмки на клиентах.

## Состав 0.9.6

Minecraft Java 1.21.1, NeoForge 21.1.268, Java 21. Источник — `mods.lock.json` в Server Setup [v0.9.6](https://github.com/kotgame30/NewYear2027/releases/tag/v0.9.6). 18 декабря сверены SHA-512 семи локальных файлов с этим списком. В [№34](https://github.com/kotgame30/NewYear2027/pull/34) и [№35](https://github.com/kotgame30/NewYear2027/pull/35) их ранее запускали с изменённым LuckyGroundwork на локальных клиентах. Нового игрового прогона 18 декабря не было. Сверка файла не доказывает работоспособность каждого сценария.

| Мод и версия из списка | Что проверить при изменениях |
|---|---|
| [Windswept 4.0.4](https://modrinth.com/mod/windswept/version/4IuP7gWB) | Зимние биомы, сохранённый мир, генерация новых чанков |
| [Naturalist 2.0.7+1.21.1-neoforge](https://modrinth.com/mod/naturalist/version/9Yn8ig4c) | Сущности, нагрузка, приватность достижений |
| [Weather2 1.21.0-2.8.7](https://modrinth.com/mod/weather-storms-tornadoes/version/yjf2exnB) | Метель, пауза, частицы, сборка Северного атласа |
| [Blueprint 8.2.4](https://modrinth.com/mod/blueprint/version/OAKZpEVW) | Зависимые моды и запуск обеих сторон |
| [GeckoLib 4.9.6](https://modrinth.com/mod/geckolib/version/k7D9pAsm) | Анимации персонажей, модели и нагрузка |
| [CoroUtil 1.21.0-1.3.8](https://modrinth.com/mod/coroutil/version/H2YXCYUY) | Совместный запуск с Weather2 |
| [Traveler’s Backpack 10.1.41](https://modrinth.com/mod/travelersbackpack/version/JrOhWsXk) | Соболь, вложенные предметы, гибель, перерыв, отсутствие дубликатов |

## D01–D08 и M05 · FrostDeath 0.8.1-B · 30 декабря 2026

| Проба 30 декабря | Отдельный профиль 0.9.16 · Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21 | Результат и границы |
| --- | --- | --- |
| [Corpse 1.21.1-1.1.22](https://modrinth.com/mod/corpse/version/SElnDbg1) | Клиент и выделенный сервер, [настройка](../frost/43-death/profile/corpse-server.toml). Отдельная установка. | Смерть в выживании и возврат через один обработчик. История Corpse отключена. Одновременно не устанавливать YIGD и Gravestone. |
| [FrostDeath 0.8.1-B](https://github.com/kotgame30/NewYear2027/raw/bceabb486191f266e73db092bd649109f8d848db55c35ba7ee968ce5739df5c6/frost/43-death/dist/FrostDeath-0.8.1-B.jar) · [Установка](../frost/43-death/INSTALL-B.md) | Обе стороны, 0.9.16 с заменами №63 и №65 и отдельным Corpse. Для сборки нужны Traveler’s Backpack 10.1.41, UnionLib 12.0.18 и TaCZ 1.2.0-hotfix2. | [Результаты](../frost/43-death/CHECKS.md). Нужны CashDesk API 1 и LuckyGroundwork 0.9.8. Пломбы рейдов проверены с FrostBases 0.10.1. Для M05 используется физический том и архив установленного Frost Private Antique Atlas 0.9.0. Северный атлас исключён. |
| [FrostMarket №65](https://github.com/kotgame30/NewYear2027/pull/65) | 0.10.0-beta.24 для A и beta.27 для испытаний B, одна касса, кампанийный режим. | Рынок запускается без тестовых параметров. TaCZ использует комплект кампании с `DefaultPackDebug = true`. |

## Кандидаты, проверенные 14 декабря

Сводка [предыдущей проверки](MOD-REVIEW-2026-12-14.md). Здесь указаны сведения о конкретных файлах и заявленных возможностях. Совместный игровой тест с 0.9.6 для этих кандидатов не подтверждён. Состав не утверждён.

| Задача | Кандидат и версия | Результат и оставшийся вопрос |
|---|---|---|
| M01 | [Atlasbound 0.4.1](https://modrinth.com/mod/atlasbound/version/rUD1daAR), [Syrup Library 0.8.0](https://modrinth.com/mod/syrup-library/version/pQmNon58) | Заявлена синхронизация копий. Проверить независимость снимков и запись маршрута после кражи |
| M01 | [AA4 Atlas 1.1.2](https://modrinth.com/mod/aa4-atlas/version/6qNlFux1) | Требуются Connector, Fabric API, Surveyor и Antique Atlas от 2.11.0. Сравнить стоимость интеграции с расширением Полевого атласа |
| D01 | [Corpse 1.1.22](https://modrinth.com/mod/corpse/version/SElnDbg1) | По манифесту подходит. Проверить доступ, координаты в истории смерти, разделение прав и содержимое рюкзаков |
| D01 | [You're in Grave Danger 2.0.13](https://modrinth.com/mod/yigd/version/Axk4bfXT) | Диапазон в JAR исключает 1.21.1, вопреки карточке. Нужен другой файл или подтверждённое испытание |
| P01 | [Ars Nouveau 5.14.0](https://modrinth.com/mod/ars-nouveau/version/QdnXYimH) | Curios и GeckoLib. Проверить освоение, контрмеры и рецепты без двух измерений |
| P01 | [Simply Swords 1.70.2](https://modrinth.com/mod/simply-swords/version/nS0Yahr5) | Architectury, Fzzy Config и Simply Tooltips. Проверить дубли и роль оружия |
| P01 | [Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61) | Вложены Flywheel и Ponder. Проверить обучение, нагрузку и остановку устройств |
| P08 | [Better Brewing 1.0.0](https://modrinth.com/mod/betterbrewing/version/o8Df6ZVU), [KubeJS](https://modrinth.com/mod/kubejs/version/GDXCpKlp) | У первого заявлена 1.21.1. У второго зафиксирован ID файла GDXCpKlp и зависимость Rhino. Уточнить версию перед выбором, сначала оценить датапак |
| B02, M07 | [SecurityCraft 1.10.2.1](https://modrinth.com/mod/security-craft/version/X9nq0PvS), [KeepItSecret 1.0.3](https://modrinth.com/mod/keepitsecret/version/PJjgzyOy) | Отдельно проверить доступность контрмер против защиты и видимость имён на двух клиентах |
| P01, W03 | [GunsMod из Plus, файл yPc34FH8](https://modrinth.com/mod/gunsmod/version/yPc34FH8), [Lucky Block 13.0](https://www.curseforge.com/minecraft/mc-mods/lucky-block/files/7380115) | Первый требует 1.21.8, второй от 1.21.6. Эти файлы не подходят базе. В FROST WAR уже есть собственные физические блоки. Подбор огнестрела остаётся открыт |

**B01–B07, 23 декабря.** SecurityCraft 1.10.2.1 и Powah 6.2.10 запущены на отдельном сервере 1.21.1 / NeoForge 21.1.268. Проверены приём Forge Energy и интерфейс Keypad Chest. Locksmith 1.3.3.5, CC: Tweaked 1.122.0 и Create: New Age 1.2.0 изучены по исходникам. [Решение, лицензии и границы проверки](../frost/32-bases/AUDIT.md).

**B13, 24 декабря.** [FrostBases 0.6.0](../frost/32-bases/MECHANICS.md) работает отдельно. На копии с Create 6.0.10 и Create: New Age 1.2.0 проверены оба направления передачи FE. Реальный вал через катушку и щётки заряжает сеть, реле переключает муфту. В обратном направлении накопитель питает двигатель и механический пресс. Мод не меняет чужие JAR и не зависит от их классов. Используются NeoForge FE, редстоун, тег ключей и необязательная метка щёток. EMI 1.1.24 только для просмотра рецептов на стенде. [Границы проверки](../frost/32-bases/CHECKS.md). Решение об обязательном составе кампании остаётся в [№36](https://github.com/kotgame30/NewYear2027/issues/36).

**B13, 23 декабря.** [FrostBases 0.5.0](../frost/32-bases/FRONTIER.md) · Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Автономный мод на отдельном сервере и двух клиентах. В изолированной копии [Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61) и [Create: New Age 1.2.0](https://modrinth.com/mod/create-new-age/version/IwtuwMZy) передали FE от водяных колёс, муфта и резерв переключились. [EMI 1.1.24](https://modrinth.com/mod/emi/version/5sIPA1To) только на клиенте для рецептов. SHA-512 трёх файлов сверены с метаданными выпусков. Отдельно проверена классификация проходов с Private Atlas 0.9.0, Antique Atlas 8.0.1 и UnionLib. [Метод и пределы проверки](../frost/32-bases/CHECKS.md). Мобильная разгрузка и сложная автоматизация остаются открытыми. Состав кампании и её файлы фиксации версий не менялись.

**B12, 23 декабря.** [Сеть FrostBases 0.4.0](../frost/32-bases/ENERGY.md) использует NeoForge FE и собственный расчёт физических веток. Игровому профилю достаточно одного FrostBases. На копии Starter Energy Cell из Powah! 6.2.10 автоматически питала смешанную сеть через кабель и отдельно заряжала аккумулятор с работающей лампой. Зарегистрированное ядро принимает FE без изменения прав сейфа. [Пределы проверки](../frost/32-bases/CHECKS.md). Create и Create: New Age для B12 не устанавливались. Подключение конвертера и баланс мощностей остаются отдельным решением.

**B01/B04/B05/B09 и добровольная часть B10, 23 декабря.** [FrostBases 0.3.0](../frost/32-bases/README.md) использует обычные рецепты NeoForge, модели из собственных частей, клиентскую отрисовку, серверное хранилище и единый вход FE. Серии «Северная экспедиция», «Миньоны» и «Инаторы» используют одинаковые права и параметры. Отдельный [локальный ресурс-пак](../frost/32-bases/AUDIO.md) переопределяет выбранные звуковые события. Нет обязательной зависимости от Create, Powah! или SecurityCraft. [Проверка на клиенте и сервере](../frost/32-bases/CHECKS.md).

**B01/B04/B05/B09, 23 декабря.** [FrostBases 0.2.0](../frost/32-bases/README.md) на сервере и двух клиентах 1.21.1 / NeoForge 21.1.268 / Java 21 без обязательных техномодов. Отдельно на копии проверены доступность перемещения и путь добычи [Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61). Движущаяся машина в сборке кампании ожидает отдельной приёмки. [Результаты](../frost/32-bases/CHECKS.md).

## Как обновлять

Добавлять одну строку на проверенную версию с датой, ссылкой, зависимостями, условиями проверки, результатом и ограничением. Для совместимости указывать комплект, клиент и сервер, для исследования без запуска — что именно изучено. Повторять проверку при смене версий, набора, конфигурации, появлении ошибки или нового сценария. Не скачивать и не тестировать заново тот же набор без причины. Для выбора сравнивать качество игры, сложность освоения, совместимость, производительность, поддержку и условия лицензии.
