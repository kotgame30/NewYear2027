"""Original non-vocal hardware cues. Rebuild with FFmpeg + libvorbis, no source recordings."""
from pathlib import Path
from math import sin, exp, pi, tanh
from random import Random
from array import array
import json
import subprocess
import sys
from prepare_audio_pack import CUES as ALL_CUES
# This generator owns the first family of hardware recordings only.
CUES = ALL_CUES[:26]

ASSETS = Path(__file__).resolve().parents[1] / "resources/assets/frostbases"
RATE = 24000
RU = ("Доступ разрешён", "Замок отверг ключ", "Датчик сработал", "Вскрывают сейф", "Ядро повреждено",
      "Крепления защёлкнулись", "Сейф открывается", "Сейф закрывается", "Сейф вскрыт", "Питание включено", "Питание отключено",
      "Запускается двигатель", "Гудит генератор", "Затихает двигатель", "Щёлкает рубильник",
      "Засыпано топливо", "Включился резерв", "Прибор предупреждает", "Гаснет светильник",
      "Вращается рукоятка", "Раскручивается ветряк", "Срабатывает замок", "Движется гермозатвор",
      "Совпадение контактов", "Работает бур", "Трескается броня")
EN = ("Access granted", "Lock rejects key", "Sensor trips", "Vault under attack", "Controller damaged",
      "Mounts engage", "Vault opens", "Vault closes", "Vault breached", "Power enabled", "Power disabled",
      "Engine starts", "Generator hums", "Engine spins down", "Breaker clicks",
      "Fuel rattles", "Battery takes over", "Equipment warns", "Work light loses power",
      "Crank turns", "Wind rotor spins up", "Door latch clicks", "Pressure gate moves",
      "Contacts align", "Borer drills", "Armour splits")


def hardware(series, cue):
    samples = [0.] * RATE * 2
    rng = Random(3401+series*79+CUES.index(cue)*213)
    def note(start, duration, frequency, end, gain, decay=4, noise=0, wobble=0):
        phase = 0
        value = 0
        for j in range(int(duration*RATE)):
            t = j / RATE
            f = t/duration
            hz = frequency + (end-frequency)*f + wobble*sin(t*pi*22)*(1-f)
            phase += hz*2*pi/RATE
            value = .62*value + .38*rng.uniform(-1, 1)
            partials = sin(phase) + .19*sin(phase*2.06) + .1*sin(phase*3.14)
            env = min(1., j/48, (1-f)*13) * exp(-decay*f)
            samples[int(start*RATE)+j] += gain*env*((1-noise)*partials + noise*2*value)

    def click(t, size=1.):
        note(t, .14, 1800/size, 710/size, .32, 8, .6)
        note(t+.005, .19, 406/size, 219/size, .16, 7)
    def thud(t):
        note(t, .35, 118, 47, .65, 7, .26)
        note(t+.013, .18, 590, 232, .34, 6, .65)
        note(t, .54, 315, 315, .1, 6)
    mode = (1, 1.38, .82)[series]
    if cue == "crank":
        for i in range(7):
            click(.01+.065*i, (1.55-.09*i)/mode)
        note(.04,.44,81*mode,270*mode,.21,1,.4,9)
    elif cue == "rotor":
        for i in range(4):
            note(.01+.28*i,.27,80*mode,144*mode,.2,2,.81,4)
        note(.042,1.12,56,169*mode,.11,1,.41,9)
    elif cue == "latch":
        click(.008,1.35/mode)
        note(.04,.23,91,46,.37,4,.35)
        click(.15,1.65/mode)
    elif cue == "seal":
        note(.03,.47,315*mode,128*mode,.29,2.4,.91)
        note(.04,.57,94*mode,51,.38,1.5,.16,4)
        thud(.46)
        click(.56,1.57/mode)
    elif cue == "link":
        for i in range(2):
            note(.015+.074*i,.17,(418+160*i)*mode,(458+160*i)*mode,.19,2,.06,2)
    elif cue == "drill":
        for i in range(9):
            note(.011+.045*i,.075,265*mode,45,.4,2,.76)
        note(.01,.42,199*mode,313*mode,.3,.46,.39,63)
        note(.01,.43,71,55,.24,.68,.32,11)
    elif cue == "split":
        thud(.005)
        for i in range(11):
            click(.04+i*.034,rng.uniform(.85,2.12)/mode)
        note(.02,.42,156,62,.41,2,.83)
    elif cue.startswith("engine_"):
        # A bass diesel, a rubber pump on loose mounts, or a charged, stepped oscillator.
        fundamental = (82, 102, 91)[series]
        if cue == "engine_start":
            click(.008, 1.33)
            for i in range(3):
                note(.04 + i*.12,.16,99,36,.48,5,.31)
            note(.22,.74,31,fundamental,.32,1.4,.15,9)
            note(.23,.76,60,2*fundamental,.12,1.5,.4)
            if series == 1:
                note(.18,.26,239,676,.19,2,.08,43)
                note(.39,.24,420,187,.23,2,.14,37)
            elif series == 2:
                for i, f in enumerate((242,363,484,726)):
                    note(.26+.085*i,.32,f,f*1.04,.105,3,.04,10)
        elif cue == "engine_work":
            # Soft cadence, not a repeatedly triggered startup cue. One shared range.
            for i in range(14):
                note(.025+i*.129,.15,fundamental+12,fundamental*.79,.135,3.8,.22)
                if i % 2 == 0:
                    note(.046+i*.129,.12,360+series*150,145,.085,6,.63)
            note(.005,1.94,fundamental,fundamental,.155,.65,.14,1.4)
            note(.01,1.92,fundamental*2.013,fundamental*2,.087,.76,.16,2)
            if series == 1:
                for i in (0,1):
                    note(.24+.87*i,.35,158,379,.082,2,.5,9)
                    note(.41+.87*i,.32,349,109,.075,2,.61,9)
            if series == 2:
                for i in range(5):
                    note(i*.325,.32,417+i%3*70,381,.055,2,.07,21)
        else:
            note(.003,.83,fundamental*1.11,21,.35,1.65,.21,3)
            note(.008,.71,367+series*182,53,.155,2,.28,9)
            for i in range(3):
                click(.1+.13*i+.028*i*i,1.25+i*.29)
            thud(.6)
    elif cue in ("contact","fuel","reserve","low","load_lost"):
        if cue == "fuel":
            for k in range(10):
                click(.017+k*.026,rng.uniform(.75,1.7))
            note(.02,.4,219,66,.22,2.1,.64)
        elif cue == "contact":
            click(.008,.95+series*.12)
            click(.065,1.49)
            note(.045,.15,183,91,.31,4,.28)
        else:
            rising = cue == "reserve"
            click(.004,1.23)
            if series == 0:
                note(.02,.36,455 if rising else 272,464 if rising else 191,.205,4,.1)
            elif series == 1:
                note(.04,.31,250 if rising else 572,752 if rising else 104,.24,2.67,.04,35)
                note(.04,.3,125 if rising else 286,376 if rising else 52,.15,3,.05,12)
            else:
                for i in range(3):
                    hz = (263,397,528)[i if rising else 2-i]
                    note(.025+.074*i,.255,hz,hz*.92,.17,3,.06,8)
    elif cue in ("open","close"):
        opening = cue=="open"
        click(0, 1.35)
        for k in range(4):
            click(.052+k*.042+(.34 if not opening else 0), .71+.11*k)
        note(.23 if opening else .05, .47, 121 if opening else 217, 219 if opening else 115, .25, 1.1, .36, 9)
        note(.24 if opening else .04, .4, 570, 1120 if opening else 291, .17, 1, .8)
        thud(.655 if opening else .567)
    elif cue in ("alarm","breached","power_lost"):
        for k in range(2 if cue != "alarm" else 3):
            note(k*.225, .19, 705-series*120, 399 if cue!="breached" else 1067, .23, 1.4, .13, 25)
        thud(.37 if cue=="breached" else .01)
    elif cue=="install":
        thud(.005)
        click(.11)
        click(.18, 1.38)
    elif cue in ("on","off"):
        note(0, .53, 110 if cue=="on" else 423, 417 if cue=="on" else 53, .29, 2, .14)
        click(.03)
        click(.32, 1.8)
    elif cue=="access_denied":
        note(0,.26,156,84,.32,3,.22)
        click(.018,1.65)
    else:
        click(.002)
        note(.04, .24, 693, 710, .17, 5)
    # Timing and attenuation remain comparable. No samples or speech synthesis.
    t = .12 if cue in ("open","close") else .005
    good = cue in ("open","on","install","access_granted","sensor_trip")
    if cue in CUES[11:]:
        pass
    elif series==1:
        note(t+.012,.17,318,939 if good else 172,.32,3,0,73)
        note(t+.113,.21,510,1220 if good else 111,.27,3,0,96)
    elif series==2:
        for j, hz in enumerate((302, 454, 641) if good else (720, 416, 200)):
            note(t+.05*j,.43,hz,hz*(1.35 if good else .48),.205,4,.04,27)
    else:
        note(t+.018,.29,1040 if good else 228,1040 if good else 215,.12,6)
    end = max(i for i,v in enumerate(samples) if abs(v) > .00015) + 200
    out = array("h", (round(tanh(v*1.5)*26600) for v in samples[:end]))
    if sys.byteorder != "little":
        out.byteswap()
    return out.tobytes()


def main(codec):
    manifest=ASSETS/"sounds.json"
    sounds=json.loads(manifest.read_text("utf8")) if manifest.is_file() else {}
    for j, name in enumerate(("standard", "despicable", "phineas")):
        for i, cue in enumerate(CUES):
            stem = f"hardware/{name}/{cue}"
            target = ASSETS / f"sounds/{stem}.ogg"
            target.parent.mkdir(parents=True, exist_ok=True)
            subprocess.run([codec, "-v", "error", "-y", "-f", "s16le", "-ar", str(RATE),
                            "-ac", "1", "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "4",
                            "-fflags", "+bitexact", "-flags:a", "+bitexact", str(target)],
                           input=hardware(j, cue), check=True)
            sounds[f"device.{name}.{cue}"] = dict(subtitle="subtitles.frostbases."+cue,
                sounds=[dict(name="frostbases:"+stem, attenuation_distance=16)])
    def write(path, data):
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2)+"\n", encoding="utf-8", newline="\n")
    write(ASSETS/"sounds.json", sounds)
    for lang, entries in (("ru_ru", RU), ("en_us", EN)):
        file = ASSETS/f"lang/{lang}.json"
        data = json.loads(file.read_text("utf-8"))
        for cue, text in zip(CUES, entries, strict=True):
            data["subtitles.frostbases."+cue] = text
        write(file, data)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv)>1 else "ffmpeg")
