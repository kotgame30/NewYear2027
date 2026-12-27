# Воспроизведение на Windows

Примеры команд проверялись в PowerShell 7. В Windows PowerShell 5.1 на тестовой машине локальная политика не разрешила прямой запуск сценария сверки. Глобальные настройки не менялись. Команды выполняются из корня **отдельной** рабочей копии. Для обычной игры достаточно [готовой пары](README.md). Ни компилятор, ни Python тестов игроку не нужны.

## Основа и инструменты

- W11 `e683b3e`. В `%USERPROFILE%\Documents\FW-Return\pairFinal` лежат оба исходных пакета 0.9.13-W11. Проверенные SHA-256 заданы в `package_pair.py`. В `pairFinal-check\runtime-return` находится неигранный запуск W11 с библиотеками и миром `Frost1211`. Для другой папки задайте `$env:W11`. Все эти входы читаются без записи.
- Сохраните исходные файлы этой пары. В проекте нет библиотек игры и чужих модов. Для сборки нужны кэш Java 21, `java` и `javac` в PATH, а также установленные Minecraft 1.21.1 и NeoForge 21.1.268 с библиотеками из `%APPDATA%\.minecraft`. Установщик для тестов использует локальную копию с уже принятой владельцем EULA. Самостоятельно он соглашение не принимает.
- Для компиляции и измерений использованы CPython 3.12.14 x64 и зависимости из `requirements.txt`. Для проверки JavaScript в галерее требуется Node.js. Для измерения доступности видеокарты перед тестами нужен `nvidia-smi`. Перед созданием кадров убедитесь, что сторонний клиент и Blender закрыты их владельцами. Тест ждёт свободного окна и не завершает их.
- Скрипты в `qa/` ставят временный мод только в `runs/server` и `runs/demo`. Каждая замена тестового мира проверяет путь и файл `.lys-owned`. Не используйте эти каталоги для собственной кампании.

## Сборка

```powershell
$ErrorActionPreference = 'Stop'
$env:PYTHONUTF8 = '1'
$d = 'frost\37-lynx'
$env:W11 = Join-Path $env:USERPROFILE 'Documents\FW-Return'
python -m venv 'runs\venv'
$py = 'runs\venv\Scripts\python.exe'
& $py -m pip install -r "$d\requirements.txt"
& $py "$d\build.py" --test
if ($LASTEXITCODE) { throw 'build failed' }
& $py "$d\build.py" --test --recheck
if ($LASTEXITCODE) { throw 'recheck failed' }
& $py "$d\package_pair.py"
if ($LASTEXITCODE) { throw 'packaging failed' }
& $py "$d\qa\install.py"
```

Сборка генерирует объекты и пиксельные материалы из `art/`, собирает модели, проверяет контакт с полом, синтезирует 16 сигналов, компилирует Java с `--release 21` и запускает тесты. Артефакты лежат в `runs/stage`, исходные координаты и меши дополнений в `runs/generated`, клиент и установщик в `runs/delivery`. Проверка `--recheck` повторяет сборку во временной папке и сравнивает каждый байт со стадией выдачи. Чертёж лестницы генерируется из `art/egress.py` и точной маски исходных материалов `art/evacuation.txt`. Её не нужно переснимать при сборке. Контрольные суммы сопровождают оба набора. Прямой вызов прежней сборки 31-й папки не генерирует новые ресурсы.

Для передачи исходников после фиксации своей ветки командой `& $py "$d\qa\source.py"` можно получить локальные ZIP и патч. Скрипт предназначен для Git-копии, содержащей историю W11. Он извлекает созданный архив во временную папку, повторяет в ней проверку сборки относительно `runs/stage` и только затем выдаёт файлы. Сборка из самого ZIP через обычный `build.py` не требует Git.

## Повторение серверной проверки

Эти команды рассчитаны на свежую рабочую копию без старых журналов. Каждый тест получает уникальное имя. Если уже есть одноимённый лог, скрипт откажется его затирать. `fresh` означает копию эталонного W11, `keep` сохраняет результат предыдущей остановки. Запускайте по очереди, порт занят только одним экземпляром.

```powershell
$w = Join-Path $env:W11 'pairFinal-check\runtime-return\Frost1211'
& $py "$d\audit.py" $w 'runs\before'
function Invoke-LynxProbe([string]$Edition,[string]$Case,[string]$Label,[string]$World='fresh') {
    & $py "$d\qa\server.py" $Edition $Case $Label $World
    if ($LASTEXITCODE) { throw $Label }
}
Invoke-LynxProbe before stock stockW11
Invoke-LynxProbe before reopen stockW11b keep
Invoke-LynxProbe after clean cleanReturn
Invoke-LynxProbe after clean cleanReturnb keep
& $py "$d\audit.py" 'runs\server\Frost1211' 'runs\after'
Invoke-LynxProbe after clean guardCopy
& $py "$d\qa\saves.py" fixtures
# Локальная сверка в Edge с отключённой сетью. Нужен Playwright.
node "$d\qa\gallery-test.cjs" saves
Invoke-LynxProbe after stock stockReturn
Invoke-LynxProbe after reopen stockReturnb keep
Invoke-LynxProbe before park parkW11
Invoke-LynxProbe before unseal unsealW11 keep
Invoke-LynxProbe before reopen savedW11 keep
Invoke-LynxProbe after park parkLynx
Invoke-LynxProbe after unseal unsealLynx keep
Invoke-LynxProbe after reopen savedLynx keep
& $py "$d\qa\retention.py"
& $py "$d\qa\verify.py" after stockReturn
& $py "$d\qa\locker.py" stockReturn
& $py "$d\qa\glasscheck.py"
& $py "$d\qa\grip.py"
& $py "$d\qa\economy.py"
& $py "$d\qa\lamps.py"
& $py "$d\qa\topology.py"
& $py "$d\qa\install.py" --boot
Invoke-LynxProbe before escape escapeW11
Invoke-LynxProbe after escape escape33
Invoke-LynxProbe after conflict conflictReturn
Invoke-LynxProbe before trade tradeOld
Invoke-LynxProbe after trade rawReturn
Invoke-LynxProbe before defend defendOld
Invoke-LynxProbe after defend shieldReturn
Invoke-LynxProbe before duet pairOld
Invoke-LynxProbe after duet pairNew
& $py "$d\qa\pace.py"
Invoke-LynxProbe after lift liftReturn
Invoke-LynxProbe after lifting liftingReturn keep
Invoke-LynxProbe after limits limitsReturn
Invoke-LynxProbe after rearm shiftReturn
Invoke-LynxProbe after again shiftReturnb keep
Invoke-LynxProbe after group groupReturn
$env:LYNX_SHORT = '1'
Invoke-LynxProbe after group shortReturn
Remove-Item Env:LYNX_SHORT
Invoke-LynxProbe before cliff cliffW11
$env:LYNX_CLIFF = 'true'
Invoke-LynxProbe after cliff cliffReturn
Invoke-LynxProbe after fall fallReturn
Remove-Item Env:LYNX_CLIFF
Invoke-LynxProbe after icebench frost01
Invoke-LynxProbe after wind windReturn
Invoke-LynxProbe before visitors visitorsOld
Invoke-LynxProbe after visitors visitorsReturn
Invoke-LynxProbe before stock takenW11
Invoke-LynxProbe before handover checkpointW11 keep
Invoke-LynxProbe after restore checkpointAfter keep
Invoke-LynxProbe after restored checkpointAgain keep
Invoke-LynxProbe after reopen openAfter keep
& $py "$d\qa\transfer.py"
Invoke-LynxProbe before convoy twinsW11
Invoke-LynxProbe after convoy twinsFinal
& $py "$d\qa\convoy.py" twinsFinal twinsW11
& $py "$d\qa\night.py" visitorsReturn twinsFinal
$env:LYNX_KIT = 'camp'
Invoke-LynxProbe after convoy campReturn
Remove-Item Env:LYNX_KIT
& $py "$d\qa\camp.py" campReturn
Invoke-LynxProbe before awards awardsW11
Invoke-LynxProbe after awards awardsNew
& $py "$d\qa\awards.py"
```

`verify.py` сравнивает один и тот же мир до и после. Для этой проверки важна именно исходная распакованная пара, включая UUID сущностей. `install.py --boot` отдельно проверяет развёртывание из архива без тестового мода и фиксирует UUID заново созданных вагонеток. Контроль авторских блоков сравнивает все записи RLE и новые позиции. Внешние различия генерации записываются отдельно.

В режиме `escape` сервер проверяет реальные формы коллизий в диапазоне высоты 44–90. До ремонта западной лестницы путь к первому мосту отсутствует. После ремонта проверяются оба направления и сохранение заслона. В режиме `conflict` только в одноразовой копии в горе появляется табличка до обработки чертежа. Тест проверяет сохранность этой таблички, отсутствие частичной записи и резервный выход. В `trade`, `defend`, `duet` контрольные точки перед ареной активируют постановочные участники. На пороге их заменяют серверные игроки с обычным инвентарём, здоровьем и управлением с локальной стороны.

В `convoy` на выделенном сервере идут два ServerPlayer. Временный мод создаёт их в начале южной тропы и работает через локальные обработчики ввода. Проверяются попадания, расход щитов, нажатия, открытие шести меню и личный зачёт. Обработчик `icebench` отдельно ставит обоих на лёд перед проломом и проверяет восстановление. Эти тесты не требуют доступа к чужому профилю или отключения авторизации. Они не измеряют сетевую задержку. Время определяется по числу тиков при 20 тиках в секунду.

## Клиентские испытания и медиа

```powershell
function Invoke-LynxClientTest([string]$Edition,[string]$Case,[string]$Label) {
    & $py "$d\qa\demo.py" $Edition $Case $Label
    if ($LASTEXITCODE) { throw $Label }
}
Invoke-LynxClientTest before shots baseline4
Invoke-LynxClientTest before cast cast0
Invoke-LynxClientTest after shots viewsDawn
& $py "$d\qa\photos.py" baseline4 viewsDawn
Invoke-LynxClientTest after cast castCourt
$env:LYNX_LENSES = '1'
Invoke-LynxClientTest after shots glassDawn
Remove-Item Env:LYNX_LENSES
& $py "$d\qa\lenses.py" glassDawn --strict --cast castCourt
# Смерть в W11 — измеряемый исход. Проверяем причину остановки.
& $py "$d\qa\demo.py" before walk w11Again
if ($LASTEXITCODE -and !(Select-String -Path 'runs\w11Again.log' -SimpleMatch 'FINISH death')) { throw 'W11 control' }
# Дополнительный замер вне протокола этой выдачи
<#
Invoke-LynxClientTest before stress perfW11
Invoke-LynxClientTest after stress perfReturn
& $py "$d\qa\telemetry.py" perf perfW11 perfReturn
Invoke-LynxClientTest after exposure brightness
& $py "$d\qa\telemetry.py" exposure brightness
#>
Invoke-LynxClientTest before ridge ridge0
Invoke-LynxClientTest after ridge ridgeReturn
$env:LYNX_VIDEO = '1'
Invoke-LynxClientTest after walk soloDawn
Invoke-LynxClientTest after tour tourDawn
Remove-Item Env:LYNX_VIDEO
& $py "$d\qa\telemetry.py" soloDawn tourDawn --strict
& $py "$d\qa\pace.py" w11Again soloDawn
& $py "$d\qa\trailmap.py" soloDawn tourDawn
& $py "$d\qa\cadence.py" soloDawn tourDawn
& $py "$d\qa\acoustic.py" soloDawn
& $py "$d\qa\tactics.py" soloDawn
& $py "$d\qa\tactics.py" tourDawn
& $py "$d\qa\timing.py"
& $py "$d\qa\provenance.py" soloDawn tourDawn
& $py "$d\qa\supports.py"
# Дополнительные сценарии ниже не входили в итоговую серию.
<#
$env:LYNX_KIT = 'camp'
Invoke-LynxClientTest after walk campAlone
Remove-Item Env:LYNX_KIT
& $py "$d\qa\camp.py" solo campAlone
Invoke-LynxClientTest after tour paceFree
& $py "$d\qa\telemetry.py" paceFree --strict
# Запустить подряд. Копия перед вторым входом нужна для испытания смерти.
Invoke-LynxClientTest after halt saveRelay
Invoke-LynxClientTest after reenter saveCourt
& $py "$d\qa\mortality.py" fork
Invoke-LynxClientTest after recover backHome
& $py "$d\qa\reentry.py"
Invoke-LynxClientTest after mortal fallAtE2
& $py "$d\qa\mortality.py" check
#>
Invoke-LynxClientTest after film filmCourt
$env:LYNX_DARK_GLASS = '1'
Invoke-LynxClientTest after film glassDark
Remove-Item Env:LYNX_DARK_GLASS
& $py "$d\qa\glasswalk.py" filmCourt glassDark
& $py "$d\qa\gallery.py" lights glassDawn filmCourt
& $py "$d\qa\guest.py"
```

В режиме `walk` настраивается один стартовый комплект на южной тропе. После старта агент осматривает мир, планирует шаги и управляет игроком. Время патрулей и выбор атак меняются между запусками. В режиме `tour` выбирается другая ветвь. На мостах, на крыше, у обоих старших и Рыси используется штатная камера F5 со спины. При входе в тоннели возвращается вид от первого лица. На обоих маршрутах в запись попадает один игровой кадр за тик. При гибели сохраняются кадр, лог и код ошибки. Тест не выдаёт незавершённый маршрут за прохождение. Режимы `shots`, `cast`, `stress` и `film` используют отдельную камеру наблюдателя.

В варианте `LYNX_KIT=camp` запас еды на старте ограничен 24 стейками. В одиночной попытке у игрока три меча и три щита, с напарником каждому выдаются два меча и два щита. Скрипт проверяет начальное количество предметов и снятую прочность по этапам, не использует золотую еду и не забирает припасы из контейнеров.

Для шести пролётов к фонарям `LYNX_DARK_GLASS=1` выбирает те же координаты и выставляет клиентский ключ `-Dfwnorth.noBloom=true` на один тестовый процесс. `glasswalk.py` сопоставляет положение источника с обеими записями, измеряет разницу в центре и на краях и складывает оба кадра в один видеопоток для точной перемотки. В галерее можно двигать разделитель во время воспроизведения. Переключатель не меняет чужих профилей и настройки игры.

В дополнительном сценарии проверки возрождения `mortality.py fork` копирует клиентское сохранение после прерванного боя в отдельный слот `LynxPass`. Основной пробный поход продолжается из `Demo_World`. На ответвлении `mortal` игрок заново проходит E3 → D1 → D8 → E1, останавливается перед Рысью, дожидается смертельного удара и запрашивает обычное возрождение с экрана смерти. Скрипт проверяет состояние механизмов и отсутствие пропуска и награды. Эта проверка не редактирует данные мира. Для запуска с нуля нужен свободный тестовый слот.

При наличии исходного PNG с примером свечения в `runs/light-reference.png` галерея дополнительно проверяет SHA-256 и помещает его рядом с пятью вечерними кадрами. Расчёт проекции, свет внутри стекла и изменение цвета за оправой проверяет `qa/sunset.py glassDawn --strict`. Для всех пяти снимков координаты и углы берутся из `qa/lens-notes.csv`. Это частный материал для сравнения. В клиент и установщик он не входит. Без него сохраняются все парные скриншоты.

В полных записях картинка соединена без перекодирования. Записаны все игровые тики со старта на тропе. Из событий `PlaySoundEvent` взяты имя кадра и идентификатор каждого сигнала BlueTrace. По ним при сборке MP4 звучат ровно те эффекты, которые запросила игра. Громкость зависит от удалённости источника. Это отдельная звуковая дорожка с нашими эффектами. Звук шагов Minecraft, музыка, микрофон и звук компьютера в запись не входят. Оба исходных фрагмента боя с Рысью в галерее сохранены без звука.

## Повторная упаковка исходных записей

Готовая страница в полном ZIP открывается без пересборки. Следующие команды предназначены для рабочей копии с исходным видеоматериалом. Для воспроизведения сборки игры достаточно раздела «Сборка». В сам архив с исходниками не входят тестовые профили, отдельные несмонтированные клипы, пробные миры и предыдущие версии модулей.

Проверка записей сравнивает оригинальные списки SHA-256 с модулями 36 в `runs/faces36/stage`, 38 в `runs/posts38/stage` и 39 в `runs/stage`. Она проверяет содержимое каждого файла внутри FrostNorth. Старые материалы не считаются результатом новой съёмки. Имена `soloReturn` и `tourReturn` относятся к редакции 36. Журнал `soloDawn` снят в 38, `tourDawn` в 39. В итоговом комплекте есть проверенные видеозаписи и хеши этих входов. При повторении отдельных тестов на новой копии используйте свободные имена и сверяйте её собственные модули.

Монтаж начинается с фактических номеров кадров конкретного прогона. Проверьте строки `LYS RECORDED` и `LYS SOUND` в журналах. При пересъёмке поправьте диапазоны в `qa/edit.csv`. Для исходных записей нескольких редакций в `runs` команды ниже воспроизводят монтаж и локальную страницу. Корневая папка листов для сравнения может быть задана переменными `LYNX_PLANS` и `LYNX_SHEETS`. Пять листов мобов ожидаются в соседних папках проекта от 21 декабря.

```powershell
& $py "$d\qa\replay.py" soloDawn tourDawn
& $py "$d\qa\provenance.py"
& $py "$d\qa\playback.py" main alt
& $py "$d\qa\movie.py" soloReturn filmCourt
& $py "$d\qa\movie.py" lamps filmCourt
# Сверить таблицы переключений в JAR перед сборкой памятки.
& $py "$d\qa\instruments.py"
& $py "$d\qa\gallery.py" evidence viewsDawn castCourt soloDawn filmCourt none glassDawn tourDawn
# Для полной проверки страницы нужны Playwright и Edge.
node "$d\qa\gallery-test.cjs" evidence
# Из рабочей копии с полной историей W11 после локальной фиксации исходников.
& $py "$d\qa\source.py"
& $py "$d\qa\start.py"
node "$d\qa\gallery-test.cjs" start
& .\runs\Verify-Lynx.ps1
& .\runs\Compare-Lynx.ps1 -GameDirectory "$env:W11\pairFinal-check\runtime-return"
& $py "$d\qa\bundle.py"
```
