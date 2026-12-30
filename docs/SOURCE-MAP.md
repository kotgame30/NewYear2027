# FROST WAR · где менять код

Сверено 17 декабря по [0.9.6 в main](https://github.com/kotgame30/NewYear2027/tree/f480bc55ad950ed51ba64058eb8972a1626b8c5549049f237c0277ec329f3bad). Minecraft Java 1.21.1, NeoForge 21.1.268, Java 21. [Активные уведомления](COORDINATION.md) · [Результаты аудита](AUDIT-2026-12-17.md).

## Дополнение 0.9.7

[Этап 26](../frost/26-blue-watch/README.md) добавляет ключ `-WithBlueWatch` после этапа 23. [Watch.java](../frost/26-blue-watch/src/fw/lynx/Watch.java) отвечает за размещение и выдачу, [Combat.java](../frost/26-blue-watch/src/fw/lynx/Combat.java) за тайминги и радиусы. [pack.py](../frost/26-blue-watch/pack.py) собирает пару из исходных выпусков и двух новых JAR. Стартовую проверку атласа в six.cjs выполняйте с учётом шага выдачи в 20 тиков.

## Как получается итоговая сборка

1. [Build-Beaver.ps1](../frost/19-beaver-mine/Build-Beaver.ps1) формирует рабочую копию для `LuckyGroundwork.jar`. Для цепочки 0.9.6 нужны `-Edition 0.9.3-trust.1` и `-SableBackpackJar` с Traveler’s Backpack 10.1.41. Старое имя параметра выбирает этапы. Без последнего аргумента пропускается Соболь.
2. Основа [13](../frost/13-frost-1211/groundwork/) → замены [16](../frost/16-yeti-and-crow/overlay/groundwork/) → файлы и [патч 17](../frost/17-lucky-signal/hooks.patch) → [18](../frost/18-walrus/overlay/) → [19](../frost/19-beaver-mine/overlay/) → [20](../frost/20-keepsakes/Apply.ps1) → [21](../frost/21-wide-atlas/Apply.ps1) → [22](../frost/22-trust/Apply.ps1) → [23](../frost/23-sable/Apply.ps1). В конце этапа 21 по порядку выполняются [Apply-Skills](../frost/21-wide-atlas/Apply-Skills.ps1), [Apply-QuestHooks](../frost/21-wide-atlas/Apply-QuestHooks.ps1) и [Apply-ServerAudit](../frost/21-wide-atlas/Apply-ServerAudit.ps1).
3. Отдельный [Build-NorthernAtlas.ps1](../frost/21-wide-atlas/atlas/Build-NorthernAtlas.ps1) собирает `FrostNorthernAtlas.jar` из [src](../frost/21-wide-atlas/atlas/src/) и [ui](../frost/21-wide-atlas/atlas/ui/). Ему нужны свежий `LuckyGroundwork.jar` и Weather2. Для выпуска не включать `-QA`.
4. [Pack-Polish096.ps1](../frost/24-polish/Pack-Polish096.ps1) берёт проверенные JAR и парные архивы 0.9.4-Trust, обновляет зависимости и выпускает комплект 0.9.6. Точный список модов берите из `mods.lock.json` в Server Setup [выпуска 0.9.6](https://github.com/kotgame30/NewYear2027/releases/tag/v0.9.6). Исходники и готовые архивы проверяйте раздельно.

## Где искать реализацию

Имена соседних файлов в строке относятся к каталогу, на который ведёт ссылка. Поздние сценарии могут заменить отдельные методы.

| Система | Исходники и точки проверки |
|---|---|
| Запуск сервера, защита, регистрация событий | [Integrated.java](../frost/16-yeti-and-crow/overlay/groundwork/Integrated.java), `Groundwork.java` и `ShelterWriteMixin.java` из этапа 16 перекрывают одноимённые файлы основы. Затем проверить патч 17 и сценарии 20–23. |
| Настройки и состояние выживания | [Settings.java](../frost/13-frost-1211/groundwork/Settings.java), `lucky-integrated.properties` и [SurvivalStore.java](../frost/13-frost-1211/groundwork/SurvivalStore.java). Учитывать правки поздних этапов и параметры запуска из комплекта сервера. |
| Договоры, смерть, зимние события | [Pacts.java](../frost/13-frost-1211/groundwork/Pacts.java), [Recovery.java](../frost/13-frost-1211/groundwork/Recovery.java), `WinterEvents.java`, `WinterTrail.java`, `WinterStats.java`. Recovery отвечает за помощь после PvP-смерти. Полноценные могилы требуют отдельного задания. |
| Размещение и награды Lucky Blocks | [ExpandedLuck.java](../frost/21-wide-atlas/groundwork/ExpandedLuck.java) и [world-proof.json](../frost/21-wide-atlas/world-proof.json) для расширенного мира. [LuckyTable.java](../frost/13-frost-1211/groundwork/LuckyTable.java), `WildLuck.java`, `Fortune.java`, обработка открытия в `Integrated.java`, [LuckySignal.java](../frost/17-lucky-signal/groundwork/LuckySignal.java) и патчи 17 и 21. |
| Резиденция, забег и «Два обещания» | [Arena.java](../frost/13-frost-1211/groundwork/Arena.java) и `WinterLodge.java`, затем [Apply.ps1 этапа 22](../frost/22-trust/Apply.ps1). [TrustCampaign.java](../frost/22-trust/groundwork/TrustCampaign.java), `TrustRules.java`, `TrustRooms.java`, `TrustMenu.java`, `ui/TrustScreen.java`. Снимки возвращают `Arena` и `SurvivalStore`. |
| Публичные уведомления | [TrustNoticeMixin.java](../frost/22-trust/groundwork/TrustNoticeMixin.java), `TrustCampaign.privateAwards` и подключение в этапе 22. Исправление для всей кампании и сообщений о смерти проверяйте отдельно в [№34](https://github.com/kotgame30/NewYear2027/pull/34). |
| Полевой атлас 0.8.0 | [Самостоятельный модуль](../frost/30-field-atlas/README.md), `src/privateatlas`, `resources`. Для проверки установки и импорта см. памятку и миграцию модуля. |
| Полевой атлас, код 0.9.11 | [AtlasItem.java](../frost/13-frost-1211/groundwork/AtlasItem.java), `AtlasLibrary.java`, `AtlasNetwork.java`, [экран этапа 13](../frost/13-frost-1211/groundwork/ui/AtlasScreen.java). Проверить ключ книги, независимость копии и возврат после потери. |
| Северный атлас | [AtlasMod.java](../frost/21-wide-atlas/atlas/src/AtlasMod.java), `AtlasData.java`, `AtlasPackets.java`, `Sites.java`, [экран этапа 21](../frost/21-wide-atlas/atlas/ui/AtlasScreen.java). Проверить привязку к игроку, выдачу, раскрытие и синхронизацию. |
| Навыки | [Skill.java](../frost/21-wide-atlas/atlas/src/Skill.java), `SkillData.java`, `SkillEffects.java`, `SkillPackets.java`, `Skill*Mixin.java` и [SkillPage.java](../frost/21-wide-atlas/atlas/ui/SkillPage.java). Для очков за блоки проверить также [SkillBridge.java](../frost/21-wide-atlas/groundwork/SkillBridge.java) и `Apply-Skills.ps1`. |
| Квесты и диалоги | [QuestDef.java](../frost/21-wide-atlas/atlas/src/QuestDef.java), `QuestLedger.java`, `QuestPackets.java`, `QuestSystem.java`, [QuestPage.java](../frost/21-wide-atlas/atlas/ui/QuestPage.java), `QuestDialog.java`, [QuestBridge.java](../frost/21-wide-atlas/QuestBridge.java) и `Apply-QuestHooks.ps1`. Здесь же задания Соболя. |
| Персонажи и постройки | [Гринч, Йети и Ворон](../frost/16-yeti-and-crow/overlay/groundwork/) — `GreenMerchant`, `YetiBanschik`, `CrowHoarder`. [Морж](../frost/18-walrus/overlay/groundwork/WalrusFisherman.java) и `FishingPier`. [Бобёр](../frost/19-beaver-mine/overlay/groundwork/BeaverMine.java), `BeaverMiner` и `BeaverRound`. [Соболь](../frost/23-sable/groundwork/SableTailor.java), `SableWorkshop`, `SableGate` и `TailorBridge` для рюкзаков. |
| Пересмешник и Талисман | [Mockingbird.java](../frost/20-keepsakes/bird/groundwork/Mockingbird.java), [Talisman.java](../frost/20-keepsakes/overlay/groundwork/Talisman.java), `bird.patch` и `overlay.patch` этапа 20. При изменении книг проверить сохранение привязки и повторную выдачу. |

## Перед изменениями

Сначала отследите выбранный метод по всей цепочке. Например, для награды за открытие блока проверьте `Integrated.java` этапа 16 и точную замену в `Apply-Skills.ps1`. Правьте исходный файл или сценарий, который вносит нужную строку. Рабочее дерево сборщика создаётся заново. При изменении этапов обновите эту таблицу.

Для правил вступления есть [TrustCheck.java](../frost/22-trust/probe/TrustCheck.java). Для игровых проверок используйте [Test-Winter.ps1](../frost/17-lucky-signal/Test-Winter.ps1) из нужной ветки на копии совместимого мира. Режимы `privacy` и `six` появились в [№34](https://github.com/kotgame30/NewYear2027/pull/34) и [№35](https://github.com/kotgame30/NewYear2027/pull/35) соответственно. На дату сверки оба PR открыты.

## Указания из параллельных веток 18 декабря

| Проверка | Как повторить |
|---|---|
| [M10](specs/maps.md#m10) · [№34, личный прогресс](https://github.com/kotgame30/NewYear2027/blob/3b65ffee31d952b4844373a8805abefedb9d88d7c1c9dd1e482a6fce44d19503/frost/25-privacy/README.md) | На базе 0.9.6 с Соболем и рюкзаками запустить два клиента и `Test-Winter.ps1 -Mode privacy`. Уведомления новых модов, наград, умений и секретных веток проверять у владельца и наблюдателя. Проверять меню достижений и личный экран смерти. Исключить данные предмета, в том числе всплывающие подсказки, из общих и командных сообщений о смерти. |
| [K17](specs/campaign.md#k17) · [№35, 0.9.6-opening.1](https://github.com/kotgame30/NewYear2027/blob/a77f72c550c3afd6578ebda0155a73ad49003dc5d0b13010367611e426e6f225/frost/22-trust/README.md) | Сохранить изменения №34. Использовать парные исходные архивы v0.9.6 и новый мод из этапов 22–23. Проверять сбор на отдельной копии через `Test-Winter.ps1 -Mode six`. Режим `trust` с двумя участниками проверяет другие ситуации. Приёмка людьми остаётся отдельной. |

При сопряжении этих версий с очередью прежние вставки в начало AGENTS.md уже учтены в таблице. Для проверенных вершин №34 и №35 при конфликте оставить краткий AGENTS.md из ветки очереди, сохранить обе профильные памятки и эту таблицу. При новых коммитах сверить изменения повторно. Игровые файлы в рамках переноса инструкций не править.

### 0.9.16 · W14

В сборке кампании с параметром `-WithSeason` после шага 28 выполняется [шаг 44](../frost/44-season/apply.py). На временное дерево действуют [точечные изменения](../frost/44-season/hooks.json) и [дополнительные классы](../frost/44-season/overlay/groundwork). Вступление остаётся в [шаге 22](../frost/22-trust/groundwork). [Установка и проверка](../frost/44-season/README.md) описывают точное соответствие исходников и поставки. В папке есть закрытый архив со спойлерами, участникам игры его открывать не нужно.
