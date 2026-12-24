"""Additional native events for the existing mono Foley library. No sound synthesis."""
import json
import make_power as P

# Existing recording, speed, gain, local falloff, subtitles
EVENTS={
    "watch_alarm": ("alarm", 1.14, 1.26, 23, "Рупор сообщает о тревоге", "Intrusion horn sounds"),
    "contact_bell": ("sensor_trip", 1.39, 1.04, 13, "Звенит пружина", "Contact bell rings"),
    "quiet_tap": ("contact", 0.79, 0.65, 5, "Пост тихо щёлкает", "Panel clicks quietly"),
    "drill_call": ("install", 1.33, 0.93, 12, "Пробная тревога", "Siren test"),
    "line_fault": ("load_lost", 0.75, 1, 10, "На линии обрыв", "Connection lost"),
    "line_live": ("link", 1.17, 0.92, 9, "Связь восстановлена", "Connection restored"),
    "black_out": ("power_lost", 1.18, 0.88, 9, "Прибор обесточен", "Instrument loses power"),
    "trip_ready": ("latch", 1.17, 0.93, 8, "Фиксатор взведён", "Latch armed"),
    "trip_warning": ("sensor_trip", 0.73, 1.3, 12, "Ловушка захватывает цель", "Trap locks on"),
    "reload": ("seal", 1.22, 0.91, 9, "Установлен заряд", "Magazine loaded"),
    "mist_prime": ("rotor", 1.31, 0.86, 10, "Открывается клапан", "Valve primes"),
    "interference": ("rotor", 0.68, 0.74, 8, "Дрожит обмотка", "Coil rattles"),
    "escape_trip": ("seal", 0.74, 1.09, 14, "Сработал аварийный рычаг", "Emergency lever trips"),
    "evacuation": ("alarm", 0.7, 1.45, 24, "Последняя печать запущена", "Final seal begins"),
    "paper_print": ("latch", 1.32, 0.79, 6, "Пост выдаёт снимок", "Monitor prints a sheet"),
    "paper_pin": ("contact", 1.31, 0.83, 7, "Записка приколота", "Notice pinned"),
}

def install(strings):
    manifest=P.ART/"sounds.json"
    data=json.loads(manifest.read_text(encoding="utf-8"))
    for name,(take,pitch,gain,radius,ru,en) in EVENTS.items():
        caption="subtitles.frostbases."+name
        strings[caption]=(ru,en)
        for series in P.SERIES:
            # Always refer to the packaged file. A local custom vault alarm or engine
            # sound must never be mistaken for an evacuation, beam or radio warning.
            base=data[f"device.{series}.{take}"]["sounds"][0]["name"]
            assert (P.ART/"sounds"/(base.split(":")[1]+".ogg")).is_file()
            data[f"device.{series}.{name}"]=dict(subtitle=caption,sounds=[
                dict(name=base,pitch=pitch,volume=gain,attenuation_distance=radius)])
    P.write(manifest,data)
