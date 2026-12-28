"""Night workshop captions. Never resurrect pitched stand-ins for dedicated effects."""
import nii_cues

EVENTS={
    "watch_alarm": ("Рупор сообщает о тревоге", "Intrusion horn sounds"),
    "quiet_tap": ("Пост тихо щёлкает", "Panel clicks quietly"),
    "drill_call": ("Пробная тревога", "Siren test"),
    "line_fault": ("На линии обрыв", "Connection lost"),
    "line_live": ("Связь восстановлена", "Connection restored"),
    "black_out": ("Прибор обесточен", "Instrument loses power"),
    "trip_ready": ("Фиксатор взведён", "Latch armed"),
    "trip_warning": ("Ловушка захватывает цель", "Trap locks on"),
    "reload": ("Установлен заряд", "Magazine loaded"),
    "mist_prime": ("Растёт давление в колбе","Atomizer builds pressure"),
    "interference": ("Дрожит обмотка", "Coil rattles"),
    "escape_trip": ("Сработал аварийный рычаг", "Emergency lever trips"),
    "evacuation": ("Сигнал эвакуации", "Evacuation alarm"),
    "paper_print": ("Пост выдаёт снимок", "Monitor prints a sheet"),
    "paper_pin": ("Записка приколота", "Notice pinned"),
}

def install(strings):
    for name,pair in (EVENTS|nii_cues.SUBTITLES).items():
        strings["subtitles.frostbases."+name]=pair
    nii_cues.install()
