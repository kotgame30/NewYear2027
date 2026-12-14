# FROST WAR · NewYear2027

**Кандидат 0.7.2.** На карте FROST WAR стандартный экран F3 по умолчанию скрывает координаты. [Правила разведки и настройка для отладки](frost/12-lucky-integrated/README.md#переходы-и-разведка)

**Кандидат 0.7.1.** Иногда открытие Lucky Block выдаёт место игрока фейерверком. [Принципы и настройка шанса](frost/12-lucky-integrated/README.md#случайные-блоки-магия-и-договор)

**Контрольная точка 0.7.0.** Поверх [PR №8](https://github.com/kotgame30/NewYear2027/pull/8) появились случайные Lucky Blocks, руны и договор с выбором между разделом и предательством. Дополнительный профиль Plus включает GunsMod. [Правила и команды](frost/12-lucky-integrated/README.md#случайные-блоки-магия-и-договор) · [Проверки](frost/12-lucky-integrated/ACCEPTANCE.md)

## Основа 0.6.0

Серверный кандидат **0.6.0** продолжает [версию Ромы 0.5.1](https://github.com/kotgame30/NewYear2027/releases/tag/v0.5.1). В нём есть общий старт, добровольный ледовый забег и зимняя резиденция для ожидания и перерывов. Перед игрой организатор может [подготовить карту](frost/12-lucky-integrated/README.md#подготовка-карты-перед-общей-игрой). [Исходная концепция](GAME_DESIGN.md) · [Аудит и задачи](docs/FROST-WAR-AUDIT.md) · [Текущий статус](STATUS.md)

**Новое в выживании.** Ищи потерянный мешок Деда Мороза, зажигай огни с напарником и открывай Lucky Blocks во время золотой лихорадки. Нажми **Взять след** в чате или введи `/frost trail`. Твои результаты доступны через `/frost stats`. [События, награды и команды](frost/12-lucky-integrated/README.md#зимние-события)

Уточнение к концепции от 13 декабря 2026 года — [общий старт у зимнего укрытия](docs/FROST-WAR-AUDIT.md#fw-01--общий-старт). Дальше каждый сам выбирает маршрут и место для базы.

В восьми районах карты 1700 × 1700 находятся 288 оригинальных Lucky Blocks. За пределами укрытия доступны свободная стройка, PvP и реальные рейды. Вещи можно потерять, а после гибели от другого игрока предусмотрена ограниченная помощь.

1. Гостю нужен [профиль FW-05 из релиза v0.4.0](https://github.com/kotgame30/NewYear2027/releases/tag/v0.4.0). Установку через официальный лаунчер описывает [START.txt](FW-05/guest/START.txt).
2. Организатору нужны Java 21 и [инструкция запуска сервера](frost/12-lucky-integrated/README.md). Из checkout можно сразу запустить `preview-neoforge.ps1`. Ключ `-Rehearsal` подготавливает отдельный сервер на этом ПК с авторизацией, белым списком и лобби.
3. В лобби гости отмечают готовность командой `/frost ready`. Организатор начинает игру через `frost resume` из консоли. [Сценарий приёмки](frost/12-lucky-integrated/README.md#совместная-проверка) · [Закрытый прогон](FW-05/README.md)

- [Исходники 0.7.0](frost/12-lucky-integrated/groundwork) · [Серверный JAR](frost/12-lucky-integrated/LuckyGroundwork.jar) · [SHA-256](frost/12-lucky-integrated/SHA256SUMS.txt) · [SHA-256 комплекта](frost/12-lucky-integrated/BUNDLE-SHA256.txt) · [Отчёт о проверках](frost/12-lucky-integrated/ACCEPTANCE.md)
- [Предыдущая игровая сборка v0.3.0](https://github.com/kotgame30/NewYear2027/releases/tag/v0.3.0)
- [Предварительный релиз карты v0.2.0](https://github.com/kotgame30/NewYear2027/releases/tag/v0.2.0) · [Проверки карты](frost/11-lucky-survival/RESULTS.md)
- [AGENTS.md](AGENTS.md) — правила работы · [STATUS.md](STATUS.md) — текущий статус · [CHANGELOG.md](CHANGELOG.md) — история проекта
