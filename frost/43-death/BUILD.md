# Собрать и сверить FrostDeath

Для игры скачайте [FrostDeath-0.8.1-B.jar](https://github.com/kotgame30/NewYear2027/raw/bceabb486191f266e73db092bd649109f8d848db55c35ba7ee968ce5739df5c6/frost/43-death/dist/FrostDeath-0.8.1-B.jar) и откройте [установку B](INSTALL-B.md). Команды ниже предназначены для самостоятельного воспроизведения сборки.

Сборка локальная. Скрипт использует уже установленные библиотеки, сам ничего не скачивает. Нужны Python 3.11 или новее и JDK 21 с javac. Для контрольной сборки использовался Temurin 21.0.13.1 и свежая папка вывода. Предпочтителен чистый профиль с NeoForge 21.1.268 для Minecraft 1.21.1. В клиентской папке `libraries` должны быть клиентский NeoForge, клиентский SRG и LWJGL, в серверной — серверный SRG, серверный NeoForge, universal и зависимости. Если найдены разные SRG одного типа, подготовьте отдельную папку с одной установленной версией.

## Входные файлы

Пути в примере указывают на собственные копии установленных клиентских и серверных библиотек и модов. Все имена относительны рабочей папке. Образы мира, профили, сборки других веток и архивы со звуками в компиляции не участвуют.

| Мод | Файл на проверенной паре | Роль |
| --- | --- | --- |
| [Corpse](https://modrinth.com/mod/corpse/version/SElnDbg1) | `corpse-neoforge-1.21.1-1.1.22.jar` | Обязательное событие смерти и данные вещей. Сборка проверяет SHA-256. |
| Traveler’s Backpack | `travelersbackpack-neoforge-1.21.1-10.1.41.jar` | Адаптер рюкзака, вложений, слотов и улучшений. |
| UnionLib | `unionlib-12.0.18.jar` | Адаптер надетых украшений. |
| TaCZ | `tacz-neoforge-1.21.1-1.2.0-hotfix2.jar` | Адаптер оружия и боезапаса. |

Эти JAR нужны на пути компиляции. В игровой копии 0.9.16 уже есть три нижних мода. Отдельно получите неизменённый Corpse с SHA-256 `3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f`. Не вынимайте из существующего мира моды, чьи предметы или слоты уже сохранены.

## Пример в PowerShell

В каталоге `frost/43-death` убедитесь, что переменная JAVA_HOME указывает на JDK, и задайте свои пути к трём папкам.

```powershell
$ClientLibraries = "..\..\..\profile\client\libraries"
$ServerLibraries = "..\..\..\profile\server\libraries"
$Mods = "..\..\..\profile\client\mods"
$Output = "..\..\..\review-output"

python -B tools/build.py --jdk "$env:JAVA_HOME" --client $ClientLibraries --server $ServerLibraries `
  --corpse "$Mods\corpse-neoforge-1.21.1-1.1.22.jar" `
  --travel "$Mods\travelersbackpack-neoforge-1.21.1-10.1.41.jar" `
  --union "$Mods\unionlib-12.0.18.jar" `
  --tacz "$Mods\tacz-neoforge-1.21.1-1.2.0-hotfix2.jar" --output $Output --example
if ($LASTEXITCODE) { throw "Сборка не завершена" }

$Expected = (Get-Content -LiteralPath 'dist/FrostDeath-0.8.1-B.jar.sha256' -Raw).Split(' ')[0]
$Actual = (Get-FileHash -LiteralPath "$Output\FrostDeath.jar" -Algorithm SHA256).Hash
if ($Actual -ne $Expected) { throw "Файл отличается от контрольной сборки" }
```

[Скрипт](tools/build.py) пишет один игровой файл `FrostDeath.jar`. Сверьте его с [контрольной суммой 0.8.1-B](dist/FrostDeath-0.8.1-B.jar.sha256). Файл с номером версии в `dist` совпадает с проверенным `FrostDeath.jar` из B. Установите только один из них. При несовпадении проверьте версии JDK, Python, зависимости, изменённые ресурсы и исходники. Другой компилятор или библиотека сжатия могут менять байты архива.

## Что отделено от игрового JAR

- `--example` компилирует [наблюдателя](example/RouteObserver.java) и запускает проверку двух подписок с повторной доставкой. Ожидаются три разных итоговых события. Пример и его исполняемый тест в мод не попадают.
- [Объявления API 1](compileOnly/fw/market/api/CashDesk.java) описывают только форму вызовов. Они компилируются во временный файл, который удаляется вместе с рабочей папкой компилятора. Отдельной реализации кассы здесь нет. Чтобы свериться с настоящим интерфейсом, можно добавить `--cash-api ПУТЬ_К_API_1.jar`. Отдельный JAR только с объявлением API не устанавливают в mods. Полный FrostMarket из №65 устанавливают на обе стороны.
- Сервер получает реальную кассу только от совместимого мода FrostMarket. Прогрессия не определяет цену. Присутствие адаптера на стороне FrostDeath не подтверждает возможность оплаты.
- [BakeShop.java](tools/BakeShop.java) заново создаёт авторскую текстуру мастерской. Для сверки выполните `java -Djava.awt.headless=true -Dfile.encoding=UTF-8 tools/BakeShop.java ПУСТАЯ_ПАПКА` и сравните `assets/frostdeath/textures/entity/workshop.png` с файлом в [ресурсах](resources/assets/frostdeath/textures/entity/workshop.png). Для обычной компиляции все изображения уже готовы.
- [Происхождение звуков](resources/META-INF/FROSTDEATH-FOLEY.txt). Игровые эффекты включают собственный синтез контактов и мотора и обработанные объекты из [100 CC0 SFX](https://opengameart.org/content/100-cc0-sfx) и [100 CC0 SFX 2](https://opengameart.org/content/100-cc0-sfx-2). Условия [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) относятся к исходным звукам. Лицензия этих шумов не распространяется на прилагаемые обработанные игровые реплики и пять автомобильных фрагментов из предоставленного комплекта. Исходные фильмы и полные дорожки для сборки не нужны. У сторонних модов свои условия, их бинарники здесь не распространяются.
