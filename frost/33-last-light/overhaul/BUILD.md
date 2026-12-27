# D03 · Воспроизводимая сборка

Владелец игровой копии может пересобрать локальный комплект из своих оригинальных файлов. [PLAY.md](PLAY.md) описывает быстрый запуск уже готового комплекта. Архив исходников содержит папку `frost/33-last-light` и два неизменённых проверочных класса W11, нужных для `checks/run.py`.

## Исходные данные

- База на ветке `dungeon/03-glassier-overhaul` — `e683b3ea985027965a707f8d9d778b2d195b242da11b79d26e563bf7b981b8f8`. Перед интеграцией сравните код с вашей сборкой W11. В старом `origin/main` на момент аудита отсутствовала логика повторного прохождения.
- Windows x64, PowerShell 7, JDK 21.0.13.1 (в PATH нужны java и javac), Python 3.12.14. Комплект проверен с numpy 2.3.5, Pillow 13.0.0 и nbtlib 2.0.4. Для проверки звука и записи нужен FFmpeg с libx264, libvorbis и libass. Готовые авторские OGG входят в исходники.
- В `Documents/FW-Return/dist` нужны два проверяемых архива `FrostWar-0.9.13-W11-Server-Setup.zip` и `FrostWar-0.9.13-W11-Guest.mrpack`. В `Documents/FW-Return/server` используются установленные библиотеки, сторонние зависимости с проверкой SHA-512, маркер и уже принятый на этой машине EULA. Карта берётся из исходного ZIP.
- Для компиляции нужны установленные клиентские библиотеки Minecraft 1.21.1 и NeoForge 21.1.268. По умолчанию читается `%APPDATA%/.minecraft/libraries`. Для сборки JAR можно явно задать `--client`. Автопрохождение читает также штатные ресурсы и JSON версий из .minecraft. Рабочие файлы клиента находятся в отдельной папке.

## Сборка

Выполняйте из `frost/33-last-light`. Переменная `$lab` должна указывать на новый отдельный каталог. После каждой команды проверяйте код возврата. Подготовка создаёт исходный эталон, а локальный запуск — другую копию.

```powershell
$fw = Join-Path $env:USERPROFILE 'Documents/FW-Return'
$lab = 'E:\NewYear2027\Dungeon03-Glassier-Overhaul\rebuild-01'
$rt = "$lab/setup/runtime-return"
$m = "$lab/patch"
$env:PYTHONUTF8 = '1'
python overhaul/prepare.py "$fw/dist" "$fw/server" $lab
python overhaul/build_d03.py $rt $m
python overhaul/verify.py $rt $m
python overhaul/checks/run.py $rt $m
python overhaul/checks/payout.py $rt $m
python overhaul/checks/culling.py $m
python overhaul/checks/layout.py $rt
python overhaul/checks/clearance.py $m "$lab/clearance.json" --strict
python overhaul/checks/lamps_clear.py $rt $m "$lab/fittings.json" --strict
python overhaul/checks/casings.py $m "$lab/casings.json" --strict
python overhaul/checks/root_fit.py $rt $m "$lab/roots.json" --strict
python overhaul/checks/motion.py $rt $m "$lab/motion.json"
python overhaul/stage.py "$fw/dist" $m "$lab/delivery" --seed $rt --java (Get-Command java.exe).Source
python overhaul/client.py "$lab/delivery"
python overhaul/client.py "$lab/delivery" --check
& "$lab/delivery/Start-Glassier.cmd" --check
```

При повторной сборке с тем же эталоном пропустите `prepare.py` и выберите новые каталоги для модов и комплекта. Для измерения звука положите локальный FFmpeg в `$lab/ffmpeg.exe` и выполните `python overhaul/checks/audio.py "$lab/ffmpeg.exe" "$m/Nocturne.jar" "$lab/sound.json"`. Если на диске есть согласованные иллюстрации, `python overhaul/checks/references.py` проверит их по манифесту. Для игры эти изображения не нужны.

## Состав и контроль

| Файл | SHA-256 |
| --- | --- |
| Nocturne.jar | `ad575994a94a9674ed113659c21ee25a28a449000553458e9f0a3836577e529d` |
| FrostLastLightDecor.jar | `d38ac37857df65923080450db733bc7e3136f1598a4d07815a2774c5548f1187` |
| Glassier-D03-Guest.mrpack | `18024129f1bc65683129123df71f75ce432e3f0f3b3b2e7b45eddd48ceb964d8` |

`build_d03.py` компилирует только `src/ll` и `src/decor`, добавляет ресурсы из `overhaul/resources` и собственную геометрию, затем пересобирает два JAR на базе W11. Звуки синтезирует `foley.py`. При сборке используются готовые файлы, чтобы версия энкодера не влияла на результат. Запускать прежние `build.py` и `package.py` для этой версии не нужно.

В `Nocturne.jar` должны быть шесть классов из `fw/ll/approach`, а в `META-INF/neoforge.mods.toml` должна быть зарегистрирована конфигурация `fwnocturne.approach.json`. Они защищают проход на улице от падающих блоков, разлива из раздатчиков, течения жидкости и распространения огня. Границы и совместимость описаны в [инструкции для интеграции](INTEGRATION.md).

`stage.py` меняет две позиции и их контрольные суммы только в новом серверном комплекте. В локальном гостевом пакете меняются те же две позиции, имя и идентификатор версии. Стартовый командный файл проверяет набор модов и адрес до запуска. `client.py` копирует клиентские файлы в новую папку `Client` и проверяет контрольные суммы всех 24 модов, `north.csv` и пакета ресурсов. Режим `--check` только проверяет их. Выбор установленной версии и вход в аккаунт остаются за лаунчером. Служебные D03Test и D03Bench существуют только в лаборатории.

## Контроль игрового маршрута

В примерах ниже `$lab`, `$rt` и `$m` соответствуют сборке из предыдущего раздела. Заранее установите клиентскую версию NeoForge и проверьте наличие оригинального BlueWatch-Pixel.zip в `Documents/FW-Return/demo/resourcepacks`. Оставьте включёнными проверки Python. Клиент создаёт свой каталог с тестовым миром и временным тестовым модом. Ключ `--guest` сверяет 26 файлов клиентского комплекта и состав каталога mods перед запуском. Каждый новый журнал требует своего тега. Убедитесь, что после старта в каталоге `proof` появился файл `run.log`, а перед следующим запуском закройте тест записью его результата.

Ключ `--wait-free` проверяет память, видеокарту и другие запущенные клиенты. Через 20 минут ожидания можно повторить команду, если журнал ещё не создан. Ключ `--small-probe` включает компактный режим для проверки механик с ограничением частоты и пониженным приоритетом. Для съёмки оставляйте обычный режим. В каждой паре сравнивайте только одинаковые настройки. При одновременном запуске другой крупной проверки код 75 означает, что клиент вышел ещё в меню. Используйте новое имя прогона, когда видеокарта освободится.

### Первый и второй круги

Выполняйте последовательно. `stores.py` работает после закрытия игры, пока проверяемое сохранение ещё на месте. Без `--resume` следующая команда создаёт тестовый мир заново поверх собственной помеченной копии. `secondsteam` продолжает предыдущую игру. В этом ускоренном варианте один раз переводится срок ожидания только в памяти этого теста. Само восстановление выполняет W11.

```powershell
python overhaul/qa/play.py $lab orig steam --stock --wait-free
python overhaul/qa/stores.py $lab orig
python overhaul/qa/play.py $lab orig2 secondsteam --stock --resume --wait-free
python overhaul/qa/stores.py $lab orig2
python overhaul/qa/play.py $lab pace steam --guest --wait-free
python overhaul/qa/stores.py $lab pace
python overhaul/qa/play.py $lab pace2 secondsteam --guest --resume --wait-free
python overhaul/qa/stores.py $lab pace2 --reference orig2
python overhaul/checks/evidence.py $lab orig orig2 pace pace2 --patch $m --pair orig pace --pair orig2 pace2 --second orig2 pace2 --out "$lab/proof/pace.json"
```

Для проверки реального срока завершите отдельный первый круг и сразу передайте его `rest.py`. Он переименует только каталог закрытого тестового профиля, сохранив хеши level.dat и frost_expeditions.dat. См. `deadlineUTC` в `proof/rested/clock.json`. До наступления срока можно запускать обычные тесты на другом сохранении. Команды для запуска второго круга выполняйте после указанного времени. Открывать мир вручную или менять часы не требуется.

```powershell
python overhaul/qa/play.py $lab rested gardenwetsteamhuntplain --guest --wait-free
python overhaul/qa/stores.py $lab rested
python overhaul/qa/rest.py $lab rested
```

```powershell
python overhaul/qa/play.py $lab natural secondclocksteam --resume --guest --elapsed-from rested --wait-free
python overhaul/qa/stores.py $lab natural --reference orig2
python overhaul/checks/evidence.py $lab orig2 rested natural --patch $m --second orig2 natural --out "$lab/proof/elapsed.json"
```

### Переподключение, смерть и ограждения

При выходе после решения оптики и повторном входе нужна та же сборка. Проверяются живой счётчик прохода, короткий путь, доступ после восточного порога и выход с арены. В режиме `plainfall` тестовый игрок опускает защиту в бою, дожидается естественной гибели и отправляет штатный запрос возрождения. Режим `regress` отдельно проверяет контакты с перилами, стёклами, вентиль и сброс индикации.

```powershell
python overhaul/qa/play.py $lab away gardenwetsteamhuntleave --guest --wait-free
python overhaul/qa/stores.py $lab away
python overhaul/qa/play.py $lab back reenter --resume --from-leave away --guest --wait-free
python overhaul/qa/stores.py $lab back
python overhaul/qa/play.py $lab death plainfall --guest --wait-free
python overhaul/qa/stores.py $lab death
python overhaul/qa/play.py $lab rails regress --guest --small-probe --wait-free
python overhaul/verify.py $rt $m "$lab/client/saves/Demo_World" --save "$lab/proof/rails/inventory.json"
python overhaul/checks/evidence.py $lab away back death rails --patch $m --out "$lab/proof/rejoin.json"
```

### Выход от мёртвого дерева

Вариант `rootwalk` начинает восемь независимых проверок у корней. В тестовой копии задаются флаг пройденного боя и позиции на основании дерева. До плиты выхода игрок идёт обычными кнопками. В журнале фиксируются траектория и срабатывание штатной функции возвращения. Это отдельная проверка движения, в измерение длительности прохождения она не входит.

```powershell
python overhaul/qa/play.py $lab perimeter rootwalk --guest --small-probe --wait-free
python overhaul/verify.py $rt $m "$lab/client/saves/Demo_World" --save "$lab/proof/perimeter/inventory.json"
python overhaul/checks/evidence.py $lab perimeter --patch $m --out "$lab/proof/roots.json"
```

### Два участника на маршруте

Ключ `--ally` включает дополнительного серверного игрока FakePlayer в неопубликованной локальной игре. Он следует по тому же маршруту. Клиент управляет первым участником и механизмами. Проверяются пересечение порога, удары двух бойцов, общий трофей и записи участников после выхода. Для серверного профиля общие условия телепортов W11 дополнительно вызываются от его имени, поскольку он не подключён через сетевой список игроков. Обработчик сети FakePlayer в этой версии игнорирует перемещения. Поэтому проверочный класс принимает только два абсолютных перемещения, вызванных самими функциями W11. Контрольные суммы соответствуют оригинальным tick, down и escape. По пути сохраняется непрерывная запись позиции и здоровья. Клиентский код W11 и игровые функции для второго участника не меняются.

```powershell
python overhaul/qa/play.py $lab together steam --guest --small-probe --ally --wait-free
python overhaul/qa/stores.py $lab together
python overhaul/checks/evidence.py $lab together --patch $m --out "$lab/proof/together.json"
```

### Наблюдение за шагом

Ключ `--feet` добавляет к клиенту отдельный наблюдатель. После отрисовки он считывает интерполированные позы ступней в радиусе 16 блоков. В W11 используются готовые матрицы, а в D03 кватернион и смещение преобразуются тем же методом, что в игровом рендерере. Результат сохраняется в `support.csv.gz`. Такие прогоны не подходят для оценки скорости отрисовки. Оба замера делайте с одним маршрутом и одинаковыми настройками.

```powershell
python overhaul/qa/play.py $lab supportA steam --stock --feet --small-probe --wait-free
python overhaul/qa/stores.py $lab supportA
python overhaul/qa/play.py $lab supportB steam --guest --feet --small-probe --wait-free
python overhaul/qa/stores.py $lab supportB
python overhaul/checks/support.py $lab supportA supportB --out "$lab/proof/support.json"
```

### Доступ ко всем бочкам

На отдельной одноразовой копии режим `steamcaches` идёт к каждой из одиннадцати бочек после штатного сброса пара. Клиент наводит курсор на настоящий блок, нажимает правую кнопку и записывает содержимое пришедшего меню. Предметы остаются в слотах. Первое открытие закрытой бочки само раскрывает её таблицу, поэтому для сравнения используются данные того же сохранения. Каталог комплекта игрока этот сценарий не использует в качестве мира.

```powershell
python overhaul/qa/play.py $lab boxes steamcaches --guest --wait-free
python overhaul/qa/stores.py $lab boxes
python overhaul/checks/evidence.py $lab boxes --patch $m --out "$lab/proof/menus.json"
```

## Выделенный сервер

Для запуска игры нужен свободный порт 127.0.0.1:59313. В `server.py` для изолированных тестов можно добавить `--low-port`, чтобы занять свободный 127.0.0.1:39313 на время одного запуска. Проверка адреса и штатная авторизация сохраняются. Настройки комплекта игрока от этого не меняются. Прогоны `fresh` и `restart` выполняются подряд. Режимы `open` и `upgrade` работают с одним и тем же выделенным сохранением. Выберите новое имя пары, если Sample уже существует. Оба прогона `roll` создают временную копию этого состояния. В конце пара `--half` проверяет обновление отдельной копии с пятью открытыми и пятью закрытыми бочками. Она переиспользует уже выделенный профиль `party`, поэтому завершите его предыдущие проверки до запуска этой пары. Сравнение включает типы NBT, номера слотов, компоненты и количество. Для закрытых бочек сравнивается запись источника лута. Проверка не генерирует выпадения в игровой копии.

```powershell
python overhaul/qa/server.py $lab first fresh
python overhaul/qa/server.py $lab second restart
foreach ($mode in 'mixed','duet','drills','keepers','bounds','probes','pistonOld','pistonD03','hingeD03','weatherSafe','postOld','posting') {
    python overhaul/qa/server.py $lab $mode $mode
    if ($LASTEXITCODE) { throw $mode }
}
python overhaul/qa/server.py $lab indirect weatherSafe --flow
python overhaul/qa/server.py $lab old open --pair Sample
python overhaul/qa/server.py $lab rollsA rollold --pair Sample
python overhaul/qa/server.py $lab rollsB rollnext --pair Sample
python overhaul/qa/server.py $lab new upgrade --pair Sample
python overhaul/qa/server.py $lab half1 open --half
python overhaul/qa/server.py $lab half2 upgrade --half
python overhaul/checks/evidence.py $lab first second mixed duet drills keepers bounds probes pistonOld pistonD03 hingeD03 weatherSafe postOld posting indirect old new rollsA rollsB half1 half2 --rolled old new --partial half1 half2 --restock old rollsA rollsB --patch $m --out "$lab/proof/bench.json"
```

Пара `postOld` и `posting` проверяет 49 постов при одновременном приходе трёх игроков в питомник на границу загруженных участков. Журнал отдельно считает повторные попытки регистрации уже известного UUID. Параметр сервера `--low-port` выбирает 127.0.0.1:39313 в лабораторной копии. Готовый комплект остаётся на 127.0.0.1:59313.

Для экономии места четыре команды с `--pair Sample` можно запустить с `--party-witness` вместо именованной пары. В этом случае все четыре опыта идут подряд на выделенном одноразовом профиле после остальных боевых проверок, перед `--half`. Отдельная длительная копия не создаётся. Оба режима `weatherSafe` устанавливают проверочные блоки только за границей наружной лестницы. Принудительный бросок для воспроизводимой проверки горения делается только в расширенном режиме `--flow`.

Для отдельного теста установленного комплекта без тестовых модов используйте свежий экземпляр без игроков. Скрипт запускает готовый CMD, запрашивает список игроков и наборов данных, сохраняет мир, посылает stop и проверяет освобождение порта. При запуске сервер создаёт собственные файлы сохранения.

```powershell
python overhaul/qa/deployed.py "$lab/delivery" "$lab/proof/shipped"
python overhaul/verify.py $rt $m "$lab/delivery/Server/runtime-return/Frost1211" --save "$lab/proof/shipped/inventory.json"
python overhaul/checks/evidence.py $lab shipped --patch $m --out "$lab/proof/shipped.json"
```

## Кадры и звук

Режимы `tourcast` и `tourdusknight` используют обзорную камеру. Для проверки конкретного фонаря используется `tourextras`. Для сравнения с присланным Романом кадром в масштабе 1 к 1 служит `tourmatch`. В этом режиме Minecraft сохраняет окно целиком и одновременно считывает область 757 × 505 без пересчёта пикселей. `checks/alignment.py` сверяет каждую точку с полным игровым кадром. Эти три ракурса также снимаются при `tourdusknight` и `tourcast`, с одинаковым дневным светом в обоих случаях. Сравнивайте камеры по имени. `checks/lamp.py` требует исходный PNG Романа в `proof/User-lantern.png`. Это дополнительная сверка, для игры она не нужна.

```powershell
python overhaul/qa/play.py $lab sampleA tourextras --stock --wait-free
python overhaul/qa/play.py $lab sampleB tourextras --guest --wait-free
python overhaul/checks/lamp.py "$lab/proof" sampleA sampleB --out "$lab/proof/lamp.json"
python overhaul/qa/play.py $lab alignedA tourmatch --stock --wait-free
python overhaul/qa/play.py $lab alignedB tourmatch --guest --wait-free
python overhaul/checks/alignment.py "$lab/proof" alignedA alignedB --out "$lab/proof/alignment.json"
```

Режим `tourcost` проверяет 13 камер при 1280 × 720 с ограничением в 60 кадров в секунду. Время определяется по System.nanoTime и асинхронным меткам OpenGL для кадра и двух этапов отрисовки. Учитываются все подписчики этапа, ожидания драйвера и нагрузка на машину. Отдельно до начала измерения читаются цвет и глубина одного и того же кадра у фонаря до и после этапа частиц. При проверке нужен контекст OpenGL с поддержкой запросов времени. Для остальных режимов запросы не используются.

```powershell
python overhaul/qa/play.py $lab costW tourcost --stock --wait-free
python overhaul/qa/play.py $lab costV tourcost --guest --wait-free
python overhaul/checks/stages.py $lab costW costV --out "$lab/proof/cost.json"
```

При съёмке нужен FFmpeg. Режимы с суффиксом `film` записывают только игровой буфер и журнал событий. Системное аудио, микрофон и рабочий стол не захватываются. Для роликов использованы `tourshortcastfilm`, `gardensteamhuntfilm` и `gardenwetsteamhuntplainanglesfilm`. В версии с новой террасой применяется также `tourvignetteanglesfilm`. В этом режиме камера движется в игровом мире. При смене ракурса запись возобновляется после загрузки окружения. Отдельный режим `tourtacticsanglesfilm` снимает атаки на арене. Он устанавливает начальные позиции, фазу выбора действия и защищает исполнителя от урона. Выбор атаки и попадание в зеркало выполняет сам босс. Сверяйте запись с одновременными PNG командой `python overhaul/qa/video_check.py $lab тег`. Списки склеек и синхронизации привязаны к конкретным записям. Для новых прохождений заново сопоставьте события с кадрами.

Следующие команды относятся к сохранённым на этой машине исходным записям. Укажите рабочий каталог выдачи в `$lab` и выберите свободное имя экспорта. Скрипт `boundary.py` сверяет каждую запись обоих модов. Он отдельно проверяет добавление класса GlassBoundary, две изменённые числовые границы отрисовки в Afterglow и синхронизацию часов анимации при разбитии стекла в Actor, Hunt и Visual с помощью хешей и разбора байт-кода. Проверка `refit.py` сравнивает модели, неизменность всех прежних размещений и регистрацию мобов при загрузке границы видимости. Для свежих записей, снятых на итоговой сборке, используйте `--mods "$lab/patch"`.

```powershell
python overhaul/checks/boundary.py "$lab/mediaMods" "$lab/slope"
python overhaul/checks/refit.py "$lab/slope" "$lab/patch"
python overhaul/qa/reel.py $lab --edl overhaul/qa/montage.json --mods "$lab/mediaMods" --name AnotherCut
python overhaul/qa/reel.py $lab --edl overhaul/qa/lamps.json --mods "$lab/mediaMods" --name AnotherLight
python overhaul/qa/cut_check.py $lab AnotherCut overhaul/qa/montage.json --mods "$lab/mediaMods" --out "$lab/proof/AnotherCut-check.json"
```

Команды ниже обновляют локальную галерею по проверенным материалам. В архив исходников видеозаписи и миры не входят. Для карты нужны координаты из paceV и newFilm, журнал проверенных снимков меню cache-source.json и реестр release-sessions.json. Путь к бочкам снят ранее на версии из hinge. Для боковой дороги вместо newFilm можно передать прошедший проверку прогон с нижними грядами. После подготовки страниц повторите вызов gallery.py для ссылок на них. Режимы дополнительных съёмок и проверок из инструкции не означают, что все они запускались. Список фактических прогонов приведён в отчёте.

```powershell
python overhaul/qa/gallery.py "$lab" "$lab/showcase" stockViews afterFinal newFilm --extra stockDetails --refs "$env:USERPROFILE/Documents" --facets guardW guardC --alignment "$lab/proof/offlineU/alignment.json"
python overhaul/qa/atlas.py $rt "$lab/showcase" --walk paceV --side newFilm --caches boxesT --movie newFilm
python overhaul/qa/guide.py $lab "$lab/showcase"
python overhaul/checks/diagnostics.py "$lab/proof/release-sessions.json" "$lab/proof/media-sessions.json" --out "$lab/proof/diagnostics.json"
```

## Архив с исходниками

Из чистой локальной ветки после фиксации правок выполните `python overhaul/export.py $lab "$lab/new-sources" --dist "$fw/dist"`. Каталог назначения должен быть новым. Экспорт проверяет, что вся дельта относится только к `frost/33-last-light`, применяет патч в отдельном временном индексе и сравнивает его с деревом исходников. Затем он извлекает архив, собирает оба JAR и проверочные моды, повторяет тесты и сравнивает гостевой пакет побайтно. Идентификатор Git, SHA-256 исходников, патча и модов записываются в `source.json`.
