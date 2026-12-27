# Звуки Оранжереи

Шестнадцать звуков синтезированы в [foley.py](foley.py). Игровые файлы OGG находятся в каталоге ресурсов. Канал моно, частота 44,1 кГц. Проверка [audio.py](checks/audio.py) декодирует звук, проверяет субтитры и соответствие событий.

| Событие | Подпись в игре | Длина, с | Пик |
| --- | --- | --- | --- |
| [bloom](resources/assets/fwnocturne/sounds/bloom.ogg) | Раскрывается стеклянный цветок | 1.65 | 0.769 |
| [ratchet](resources/assets/fwnocturne/sounds/ratchet.ogg) | Вентиляция набирает ход | 1.36 | 0.790 |
| [furnace](resources/assets/fwnocturne/sounds/furnace.ogg) | В топке вспыхивает пламя | 2.24 | 0.786 |
| [rack](resources/assets/fwnocturne/sounds/rack.ogg) | Сцепляются оправы зеркал | 0.68 | 0.812 |
| [lift](resources/assets/fwnocturne/sounds/lift.ogg) | Тросы кабины натягиваются | 1.44 | 0.787 |
| [snap](resources/assets/fwnocturne/sounds/snap.ogg) | Щёлкун раскрывает челюсти | 0.59 | 0.771 |
| [pot](resources/assets/fwnocturne/sounds/pot.ogg) | Горшечник пускает корни | 0.93 | 0.813 |
| [bird](resources/assets/fwnocturne/sounds/bird.ogg) | Клёст пикирует | 0.87 | 0.832 |
| [ink](resources/assets/fwnocturne/sounds/ink.ogg) | Клякса вытягивается | 0.91 | 0.771 |
| [prism](resources/assets/fwnocturne/sounds/prism.ogg) | Витражница собирает свет | 1.38 | 0.803 |
| [edge](resources/assets/fwnocturne/sounds/edge.ogg) | Стекольщик заносит резец | 0.84 | 0.768 |
| [lens](resources/assets/fwnocturne/sounds/lens.ogg) | Луч наведён на зеркало | 1.59 | 0.794 |
| [crack](resources/assets/fwnocturne/sounds/crack.ogg) | Трескается серебряная грань | 1.70 | 0.736 |
| [dome](resources/assets/fwnocturne/sounds/dome.ogg) | Под куполом скрипит стекло | 4.10 | 0.800 |
| [pipe](resources/assets/fwnocturne/sounds/pipe.ogg) | В трубах гудит пар | 3.30 | 0.781 |
| [whistle](resources/assets/fwnocturne/sounds/whistle.ogg) | Свистит клапан в полу | 1.69 | 0.741 |

[Chimes](../src/ll/Chimes.java) назначает события действиям. Озвучивание ролика отдельно использует те же эффекты, синхронизированные с журналом, и [шумы помещения](qa/room.py).
