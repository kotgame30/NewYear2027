# Реестр модов и проверок

[Очередь](BACKLOG.md) · [Сборка двух модов FROST WAR](SOURCE-MAP.md) · [Предыдущие исследования с точными публикациями](MOD-REVIEW-2026-12-14.md)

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
