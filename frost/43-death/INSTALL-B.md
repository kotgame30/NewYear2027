# Установить FrostDeath и FrostBases из поставки B

Для копии FROST WAR 0.9.16 с выделенным сервером. Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Сборка из исходников не требуется.

## Что скачать

| Файл | Куда положить | Как проверить |
| --- | --- | --- |
| [FrostDeath-0.8.1-B.jar](https://github.com/kotgame30/NewYear2027/raw/bceabb486191f266e73db092bd649109f8d848db55c35ba7ee968ce5739df5c6/frost/43-death/dist/FrostDeath-0.8.1-B.jar) | В `mods` клиента и сервера | [SHA-256](https://github.com/kotgame30/NewYear2027/raw/bceabb486191f266e73db092bd649109f8d848db55c35ba7ee968ce5739df5c6/frost/43-death/dist/FrostDeath-0.8.1-B.jar.sha256) |
| [FrostBases-0.10.1.jar](https://github.com/kotgame30/NewYear2027/raw/aa490816c8ca24191ec2bc6a71f19155856acf0ecaf34bbebb4c4f95e7a45917/frost/32-bases/dist/FrostBases-0.10.1.jar) | В `mods` клиента и сервера | [SHA-256](https://github.com/kotgame30/NewYear2027/raw/aa490816c8ca24191ec2bc6a71f19155856acf0ecaf34bbebb4c4f95e7a45917/frost/32-bases/dist/FrostBases-0.10.1.jar.sha256) |
| [corpse-server.toml](https://github.com/kotgame30/NewYear2027/raw/bceabb486191f266e73db092bd649109f8d848db55c35ba7ee968ce5739df5c6/frost/43-death/profile/corpse-server.toml) | На сервер, в три каталога ниже | [Профиль](profile/corpse-server.toml) |
| [frostbases-server.toml](https://github.com/kotgame30/NewYear2027/raw/aa490816c8ca24191ec2bc6a71f19155856acf0ecaf34bbebb4c4f95e7a45917/frost/32-bases/settings/frostbases-server.toml) | На сервер, в `config` нового профиля | Образец для сравнения с прежними настройками |
| [tacz-pre.toml](https://github.com/kotgame30/NewYear2027/raw/902589f4f3927f20bf91a6387d2a72b97d3e2689d282b70996bd95148d62c0bf/frost/42-fjord/combat/tacz-pre.toml) | В `config` обеих сторон, если нет настройки базовой 0.9.16 | Секция `[gunpack]`, ключ `DefaultPackDebug = true` |

Ссылки на JAR закреплены за коммитами поставки. В проверенной локальной паре файл `FrostDeath.jar` имел более короткое имя. Его содержимое совпадает с `FrostDeath-0.8.1-B.jar`. **Оставьте только один файл каждого мода.** Скачивайте сами файлы, без страниц HTML и добавочного расширения `.txt`.

## Заменить моды на обеих сторонах

1. Остановите копию игры. Сохраните вместе мир с данными игроков, моды, настройки сервера и соответствующий клиент. Особенно важны связанные записи сейфов, мешков и кассы. Для возврата используйте весь снимок.
2. Уберите из обеих папок `mods` все прежние экземпляры с идентификаторами `frostdeath` и `frostbases`, включая файлы без номера версии, FrostDeath 0.8.0-A и FrostBases 0.10.0. Храните резервные файлы за пределами `mods`. Установите два JAR из таблицы. В них уже есть персонажи, модели, текстуры, анимации, 96 реплик Доминика с мимикой, пять звуков мотора, 103 записи Мастерской и сцены Ponder. Отключите старые пакеты Workshop-RU и Garage-01/02, если они перекрывают штатные ресурсы.
3. На обеих сторонах нужен один оригинальный [Corpse 1.21.1-1.1.22 для NeoForge](https://modrinth.com/mod/corpse/version/SElnDbg1). Он ставится отдельно. Уберите другие обработчики могил, включая YIGD и Gravestone.
4. Сохраните штатные зависимости 0.9.16, включая Create 6.0.10 с Ponder, LuckyGroundwork 0.9.8, Traveler’s Backpack 10.1.41, UnionLib 12.0.18 и TaCZ 1.2.0-hotfix2 с его игровым набором. Для этих двух модов JEI необязателен. Если ставите JEI для рынка, следуйте указаниям C2.
5. Для кассы, доставки и отработки замените базовый FrostMarket с обеих сторон **одним** совместимым JAR с CashDesk API 1 из [№65](https://github.com/kotgame30/NewYear2027/pull/65). В согласованной общей паре используйте версию C2. На отдельной пробе B применялся FrostMarket beta.27. В [опубликованной beta.25](https://github.com/kotgame30/NewYear2027/blob/0df9638e8accaf25b3d404a37d87129ff46d61a9353a4f74dec2c00d426fe418/frost/37-market/README.md) совпадают все семь файлов классов CashDesk. Это проверка интерфейса кассы. Остальное содержимое двух выпусков рынка может различаться.

## Настроить сервер

- Сохраните один и тот же `corpse-server.toml` в `config`, `defaultconfigs` и `<мир>/serverconfig`. Возьмите имя мира из `level-name` в `server.properties`. Для `world` третий файл лежит в `world/serverconfig/corpse-server.toml`. Настройки мира имеют приоритет.
- Для нового профиля используйте `config/frostbases-server.toml` из таблицы. При обновлении сохраните свои значения и сверьте верхнеуровневый ключ `finishAfterLogoutSeconds = 60`. В этом режиме при выходе хозяина можно закончить уже начатый взлом в пределах минуты.
- FrostDeath создаёт `config/frostdeath/trophies.rules` и `config/frostdeath/route.properties` из встроенных ресурсов. Отдельно скачивать их не нужно. Перед переносом изменённых ставок прочитайте [правила обновления](README.md#настройки-кампании-и-старые-сохранения).
- Включите `-Dfrost.death.copy=true` в параметрах JVM выделенного сервера перед аргументами запуска. Сохраните штатные параметры кампании. Исключите режимы `frost.death.range`, `frost.death.practice`, `frost.market.cashOnly` и тестовые партии. Встроенный сервер одиночной игры для этой связки не подходит.

## Сверить файлы и включить выдачу

В PowerShell из каталога скачанных файлов выполните команду ниже. Сравните с таблицей и проверьте установленные копии на обеих сторонах. При несовпадении суммы остановитесь до запуска игры.

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath 'FrostDeath-0.8.1-B.jar','FrostBases-0.10.1.jar'
```

| Файл | SHA-256 |
| --- | --- |
| FrostDeath-0.8.1-B.jar | `b3348e505ac852f6f5531a0693e7ec16ca027ba92cedcc2232391b67f0d9a6cc` |
| FrostBases-0.10.1.jar | `fb314cb667adfbbf1184d3104723885a328f028fb8cf0fa5d5afe87043d16e85` |
| corpse-neoforge-1.21.1-1.1.22.jar | `3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f` |

На остановленных копиях доступна [дополнительная проверка установки](README.md#проверить-до-запуска) из дерева №64 с Python 3.11+. Она выявляет дубли по идентификатору мода, проверяет версии, профиль мира и ресурсы.

После запуска проверьте `/gamerule keepInventory false` и `/gamerule announceAdvancements false`. На сервере выполните `/frostgarage info`. Если гараж уже установлен, повторная постройка не нужна. Для нового мира выберите свободное место согласно [схеме площадки и командам](README.md#установить-мастерскую). Сначала осмотрите предложенные границы. Применяйте размещение только на выбранной свободной площадке. Для доставки нужен работающий приёмщик.

[Сценарии и границы проверки](CHECKS.md) · [Мост для навыков](EVENTS.md) · [Сейф и выдача в №63](https://github.com/kotgame30/NewYear2027/pull/63)
