# Воспроизведение P01 на отдельной копии

Проверенные условия — Windows x64, Java 21 JDK, Python 3.12 с `nbtlib`, NeoForge 21.1.268 и Minecraft 1.21.1. Стенд использует релиз 0.9.13 и отдельные локальные пакеты W11 с повторными походами. Нужны обе пары сборок для полной проверки. В архиве проверки отсутствуют сторонние моды, миры, журналы, профили пользователей и авторизационные данные. **Тестовый мод не переносить в игру.** Он создаёт искусственных участников, выдаёт тестовые очки, меняет блоки и удаляет существ на площадке. В клиенте используется отдельный Demo с отключённым звуком.

## Входные файлы

- `$server` — подготовленный и остановленный чистый локальный сервер 0.9.13, `Frost1211` без игроков и данных походов, с привязкой к 127.0.0.1, `online-mode=true`, `enforce-secure-profile=true`, RCON и Query выключены. Нужны папки `mods` и `libraries`. Для сборки нужен также локальный профиль NeoForge в `%APPDATA%\.minecraft`. Авторизационные настройки не меняются.
- `$stage` — собранные JAR модулей W11. `$stock` и `$w11` — две разные папки с соответствующей парой `*.mrpack` и `*Setup.zip` в каждой. Контрольные суммы модов внутри обеих пар приведены в [results.json](../results.json).
- `$demo` — собственная пустая копия Demo с `saves/Demo_World`, `resourcepacks` и `options.txt`. В тесте язык `ru_ru`, обычная раскладка, `soundCategory_master:0.0`. Копия не должна содержать каталог `versions`.
- `$qa` — новая отдельная рабочая папка, внутри `modules` с уже полученными нужными зависимостями из [profiles.json](profiles.json). Версии проверяются по SHA-512. Сценарий ничего не загружает. Папки `srv-…` и `ui-…` создаются заново. Полный набор копий требует существенного места на диске.
- В `PATH` нужны `java`, `javac`, `jar`. Запускать PowerShell от корня проекта. Параметры ниже означают пути к своим подготовленным копиям. `python` должен видеть зависимости W11. При внешнем архиве наложить патч на указанную в нём базу W11.

## Одиночная проверка

```powershell
$tool = "frost/36-skill-check/qa"
python -B "$tool/prepare.py" control $qa $server $stage $stock $w11
python -B "$tool/check.py" "$qa/srv-control" first-control
python -B "$tool/check.py" "$qa/srv-control" second-control
python -B "$tool/prepare.py" control $qa $server $stage $stock $w11 --demo $demo
python -B "$tool/check.py" "$qa/ui-control" test-control --client --libraries "$server/libraries"
python -B "$tool/check.py" "$qa/ui-control" compact-test-control --client --libraries "$server/libraries"
```

Второй запуск на том же сервере проверяет сохранённый ранг. Всегда использовать новое имя прогона. Сервер запускается на свободном тестовом порту без подключений. Для досрочной остановки одного прогона создать пустой `stop.qa` в соответствующей тестовой папке. Незавершённый опыт не проходит проверку. Даже штатное завершение JVM само по себе не подтверждает ожидаемые результаты.

## Полная проверка

Запускать последовательно на **новом** наборе папок. Создать сначала стандартный профиль `melee`, так как для `tuned` и `pilot` нужен созданный модом `srv-melee/config/bettercombat/server.json5`. В `runs.json` зафиксированы метки зачтённых запусков. В предварительных опытах некоторые профили уже сохраняли ранг до финальной записи. При новом старте с нуля поля `prior`, `accepted`, хеши, порядок примеров рецептов, траектории, разброс и метки времени могут отличаться. Проверки сверяют смысловые условия и отдельные пары перезапуска.

```powershell
$tool = "frost/36-skill-check/qa"
$plan = Get-Content "$tool/runs.json" -Raw | ConvertFrom-Json
function Invoke-FrostSkillCheck {
    param([string[]]$Arguments)
    python -B @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Проверка прервана" }
}
foreach ($entry in $plan.PSObject.Properties) {
    $id = $entry.Name
    $case = $entry.Value
    Invoke-FrostSkillCheck @("$tool/prepare.py",$id,$qa,$server,$stage,$stock,$w11)
    foreach ($prefix in @($case.cold,$case.server) + @($case.pairs)) {
        if ($prefix) { Invoke-FrostSkillCheck @("$tool/check.py","$qa/srv-$id","$prefix-$id") }
    }
    if ($id -in @("orig","control","fix","pilot")) {
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/srv-$id","lifecycle-$id")
    }
    if ($id -in @("orig","control","pilot")) {
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/srv-$id","mods-2-$id")
    }
    if ($id -in @("orig","control","pilot","combat")) {
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/srv-$id","finishes-1-$id")
        Invoke-FrostSkillCheck @("$tool/prepare.py",$id,$qa,$server,$stage,$stock,$w11,"--experience")
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/xp-srv-$id","finishes-1-$id")
        if ($id -eq "combat") {
            foreach ($folder in @("srv-combat","xp-srv-combat")) {
                Invoke-FrostSkillCheck @("$tool/check.py","$qa/$folder","kills-2-combat")
            }
        }
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/xp-srv-$id","skills-xp-$id")
    }
    if ($case.client) {
        Invoke-FrostSkillCheck @("$tool/prepare.py",$id,$qa,$server,$stage,$stock,$w11,"--demo",$demo)
        foreach ($prefix in $case.client) {
            Invoke-FrostSkillCheck @("$tool/check.py","$qa/ui-$id","$prefix-$id","--client","--libraries","$server/libraries")
        }
    }
}
Invoke-FrostSkillCheck @("$tool/prepare.py","pilot",$qa,$server,$stage,$stock,$w11,"--demo",$demo,"--experience")
foreach ($label in @("xp-ui-pilot","compact-xp-pilot")) {
    Invoke-FrostSkillCheck @("$tool/check.py","$qa/xp-ui-pilot",$label,"--client","--libraries","$server/libraries")
}
foreach ($folder in @("srv-control","srv-combat","xp-srv-pilot")) {
    foreach ($step in @("send","read")) {
        Invoke-FrostSkillCheck @("$tool/check.py","$qa/$folder","books-1-$step-$folder")
    }
}
Invoke-FrostSkillCheck @("$tool/bridge.py",$qa,$server,$stage,$stock,$w11)
Invoke-FrostSkillCheck @("$tool/verify.py",$qa,$stock,$w11,"$qa/results.json")
Invoke-FrostSkillCheck @("$tool/selftest.py","--qa",$qa)
Invoke-FrostSkillCheck @("$tool/report.py",$qa,"$qa/results.json","$qa/index.html")
```

Для проверки приложенного снимка с файлами P01 в дереве W11 выполните из корня репозитория одну команду.

```powershell
python -B frost/36-skill-check/qa/selftest.py
```

Проверяется целостность таблиц, привязка к исходным навыкам, очки, повторы покупок и выдачи, геометрия интерфейса и сводки боёв. Без параметра `--qa` пропускается один дополнительный тест журнала. При наличии папки с результатами он поочерёдно портит копии записей в памяти и проверяет, что анализатор обнаруживает ошибки.

## Как устроена проверка

- `prepare.py` собирает отдельные папки по локальным источникам. `integrity.py` проверяет всю пару и содержимое каждого набора. Статический счётчик отмечает верхнеуровневые классы со ссылками на выбранные события. Вложенные библиотеки и вызовы по отражению могут быть пропущены. Ссылка сама по себе не означает конфликт.
- `check.py` компилирует временный мод только в тестовой копии. `Probe` требует специального маркера, совпадающего пути и имени испытания. `Trial` проверяет сервер и отдельные обработчики. `Display` использует реальный экран и пакеты навыков в режиме Demo. `Handover` работает только с метками `bridge-…`. `guard.py` компилирует исходный класс и сверяет его байты с версией из архива, затем проверяет единственное изменение и сохраняет резервную копию. Игровые исходники не перезаписываются.
- `Melee`, `Shots`, `Spells` подключаются только в профилях с нужными библиотеками. `Pairs` используется с префиксом `pairs-`. Код не публикует сетевые команды, не запускает обычный клиент игрока и не обслуживает реальных участников. Профиль `crossfix` служит только для второго набора серверных сближений.
- «mods-2» проверяет две физические книги, палатку с атласом во второй руке, 71 тип существ с вариантами создания и пробные смерти. Проверяются суммарные значения сфер с учётом их объединения. Префикс «finishes-1» задаёт 36 смертей с контрольными источниками за запуск. «kills-2» использует живые снаряды и штатный серверный обработчик комбо. В этой серии сферы снимаются с площадки в момент первого события выдачи, до возможного подбора. Ранний замер после 15 тиков не годится для подсчёта оставшихся сфер и в итоговую таблицу не входит.
- Параметр --experience добавляет только в новую копию правку SkillEffects. Реализация в credit.py сверяется с отдельным патчем. Профиль pilot сочетает обе поправки. Вариант и оригинал одного профиля используют одинаковый локальный порт, поэтому их запускают строго по очереди.
- `Books` проверяет отправку и чтение запечатанных книг W11 на трёх профилях. Приготовлены личные записи о прохождениях для штатной выдачи через `Spoils.reserve` и `deliver`. Код вызывает обработчик предмета, передаёт книгу через сохранённый рюкзак и повторяет проверку печати после полного перезапуска. В протоколе нет имён знаний, UUID и мест получения.
- `bridge.py` создаёт ещё одну копию. В ней меняется только набор модов между штатными остановками. Записанные очки проверяются через повторную доставку прав на награду, без прохождения испытаний босса.
- `verify.py` останавливается при несоответствии контрольным условиям, в том числе при неполном сохранении или лишнем нажатии мыши. Он намеренно подтверждает воспроизводимые дефекты в исходном профиле и отсутствие утечки в вариантах с фильтром. Для нового исправленного релиза ожидания нужно пересмотреть. Префикс `compact-` задаёт масштаб 3, остальные запуски клиента — масштаб 2.
- `report.py` проверяет полноту сопоставления с ТЗ и реестром, прикладывает игровые кадры и выпускает самодостаточный локальный HTML. Сырой журнал и файлы `.ndjson` остаются только в папках испытаний. Если первичные данные уже убраны, готовый результат можно прочитать в `results.json`.
