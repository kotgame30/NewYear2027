"""Refresh hardware events from packaged CC0 masters. The positional argument
is retained for old build scripts. Editing the two public inputs is opt-in
through nii_cues.py and requires no asset download during a normal build.
"""
import json
import sys
import nii_cues

from prepare_audio_pack import CUES as ALL_CUES
# This generator owns the first family of hardware recordings only.
CUES = ALL_CUES[:26]

ASSETS=nii_cues.ART
RU = ("Доступ разрешён", "Замок отверг ключ", "Датчик сработал", "Вскрывают сейф", "Ядро повреждено",
      "Крепления защёлкнулись", "Створка открывается", "Створка закрывается", "Сейф вскрыт", "Питание включено", "Питание отключено",
      "Запускается двигатель", "Гудит генератор", "Затихает двигатель", "Щёлкает рубильник",
      "Засыпано топливо", "Включился резерв", "Прибор предупреждает", "Гаснет светильник",
      "Вращается рукоятка", "Раскручивается ветряк", "Срабатывает замок", "Движется гермозатвор",
      "Совпадение контактов", "Работает бур", "Трескается броня")
EN = ("Access granted", "Lock rejects key", "Sensor trips", "Vault under attack", "Controller damaged",
      "Mounts engage", "Door opens", "Door closes", "Vault breached", "Power enabled", "Power disabled",
      "Engine starts", "Generator hums", "Engine spins down", "Breaker clicks",
      "Fuel rattles", "Battery takes over", "Equipment warns", "Work light loses power",
      "Crank turns", "Wind rotor spins up", "Door latch clicks", "Pressure gate moves",
      "Contacts align", "Borer drills", "Armour splits")

def main(codec):
    nii_cues.install()
    for lang, entries in (("ru_ru", RU), ("en_us", EN)):
        file = ASSETS/f"lang/{lang}.json"
        data = json.loads(file.read_text("utf-8"))
        for cue, text in zip(CUES, entries, strict=True):
            data["subtitles.frostbases."+cue] = text
        file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv)>1 else "ffmpeg")
