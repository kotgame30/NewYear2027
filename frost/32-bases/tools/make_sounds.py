"""Original non-vocal hardware cues. Rebuild with FFmpeg + libvorbis, no source recordings."""
from pathlib import Path
from math import sin, exp, pi, tanh
from random import Random
from array import array
import json
import subprocess
import sys
from prepare_audio_pack import CUES

ASSETS = Path(__file__).resolve().parents[1] / "resources/assets/frostbases"
RATE = 24000
RU = ("Доступ разрешён", "Замок отверг ключ", "Датчик сработал", "Вскрывают сейф", "Ядро повреждено",
      "Крепления защёлкнулись", "Сейф открывается", "Сейф закрывается", "Сейф вскрыт", "Ядро включено", "Ядро отключено")
EN = ("Access granted", "Lock rejects key", "Sensor trips", "Vault under attack", "Controller damaged",
      "Mounts engage", "Vault opens", "Vault closes", "Vault breached", "Controller online", "Controller offline")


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
    if cue in ("open","close"):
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
    if series==1:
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
    sounds = {}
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
