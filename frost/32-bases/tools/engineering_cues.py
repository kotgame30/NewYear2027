"""Additional non-vocal mechanism and reaction Foley.
Requires Python 3, numpy and FFmpeg with libvorbis.
The CC0 masters are already packaged. See nii_cues for optional re-editing."""
from pathlib import Path
import json
import subprocess
import sys
import numpy as np
from math import pi
import nii_cues

ART=Path(__file__).resolve().parents[1]/"resources/assets/frostbases"
RATE=24000
FAMILIES=("standard","despicable","phineas")
# Distance, duration, subtitle. One loop per gate irrespective of tank size.
TYPES={
    "sluice_fill":(13,2.4,"Шумит напорная труба","Supply pipe rushes"),
    "sluice_return":(12,2.4,"Вода уходит в бак","Water returns to tank"),
    "valve":(10,.67,"Открывается затвор","Gate valve unlocks"),
    "solder":(7,.47,"Жало касается контакта","Soldering tip makes contact"),
    "charged":(7,.56,"Зажим закончил зарядку","Charging dock finishes"),
    "paper_cut":(9,1.08,"Ножи режут бумагу","Blades shred paper"),
    "cartridge":(8,.63,"Защёлкивается кассета","Cartridge clicks into place"),
    "radio_lock":(6,.50,"Приёмник ловит сигнал","Radio finds its carrier"),
    "mist_prime":(10,.87,"Растёт давление в колбе","Atomizer builds pressure"),
    "plume_smoke":(11,1.37,"Распылитель выпускает дым","Smoke vents"),
    "plume_resin":(11,1.23,"Разбрызгивается смола","Resin sputters"),
    "plume_frost":(11,1.42,"Звенит ледяная взвесь","Frost crackles"),
    "plume_weak":(11,1.16,"Распылитель выпускает зелье","Potion sprays"),
    "contact_bell":(20,1.96,"Звенит дверной звонок","Door bell rings"),
    "aim":(17,0.86,"Поворачивается установка","Turret turns"),
    "fix":(18,0.49,"Защёлка фиксирует прицел","Slide locks on"),
    "fire":(23,0.92,"Установка стреляет","Turret fires"),
    "burst":(19,0.44,"Срабатывает подающий лоток","Feeder strikes"),
    "shield":(15,0.61,"Заряд ударяет в щит","Round strikes a shield"),
    "impact":(14,0.45,"Заряд крошит кладку","Round hits masonry"),
    "empty_feed":(10,0.57,"Щёлкает пустой магазин","Empty rack clicks"),
    "cool":(11,1.49,"Открываются створки охлаждения","Cooling shutters vent"),
    "gust":(13,1,"Крыльчатка разгоняет воздух","Blades blow a gust"),
    "air_change":(12,1.11,"Меняется тяга","Fan reverses"),
    "air_hiss":(9,1.28,"Свистит стык воздуховода","Duct leaks"),
    "air_scrape":(8,0.55,"Скрипит обшивка шахты","Duct creaks"),
    "air_flap":(11,0.63,"Движется заслонка","Damper swings"),
    "footfall":(12,1.94,"За стеной глухо стучит","Dull knocks behind a wall"),
    "pawl":(9,1.18,"Стук и звон цепочки","Thud and chain jingle"),
    "spring":(8,0.87,"Срывается пружина","Spring pops"),
    "canopy":(8,1.22,"Опускается колпак","Cover slides down"),
    "final_call":(21,0.73,"Срабатывает реле эвакуации","Evacuation relay trips"),
    "settle":(22,2.1,"Оседают обломки","Rubble settles"),
    "beacons":(6,0.54,"Поднимаются маячки","Beacons pop up"),
    "cheer":(6,0.46,"Звенит маленький ключ","Little spanner rattles"),
    "scan":(6,0.51,"Сканер считывает метку","Reader confirms a pass"),
    "laundry":(5,0.48,"Щёлкает прищепка","Clothespin snaps"),
    "puff":(7,0.64,"Хлопает пробка","Cork pops"),
    "bulb":(7,0.69,"Загорается лампочка","Light bulb clicks on"),
    "freeze":(8,0.55,"Шуршит иней в сопле","Ice flakes off the nozzle"),
    "panic":(7,0.73,"Захлопывается служебный люк","Service hatch shuts"),
    "hat":(7,0.8,"Приподнимается шляпа","Hat tips"),
    "revenge":(7,0.79,"Съезжает табличка","Placard slips"),
    "welcome":(8,1.05,"Раскрывается вывеска","Signboard unfolds"),
    "transformer":(7,4.0,"Гудит обмотка","Coil hums"),
}
SOLO={"beacons":"despicable","cheer":"despicable","scan":"despicable","laundry":"despicable","puff":"despicable","bulb":"despicable","freeze":"despicable","panic":"despicable","hat":"phineas","revenge":"phineas","welcome":"phineas"}

# dB relative to each existing synthesized take. Keep functional transients above
# ambient hum and leave space for the new warnings. Reaction trims assume Cue.volume
# at source, and never apply to a player's own replacement recording.
TRIM={
    "fix":(-2.4, -5.3, -2.2),
    "burst":(-2.2, -2.3, 0.0),
    "shield":(-2.4, -4.2, -2.3),
    "impact":(-6.4, -2.5, -4.2),
    "empty_feed":(-3.1, -0.7, 0.0),
    "cool":(-11.1, -10.6, -10.9),
    "gust":(-7.8, -7.7, -7.7),
    "air_change":(-8.6, -9.1, -9.1),
    "air_hiss":(-15.0, -14.5, -14.4),
    "air_scrape":(-8.6, -9.4, -9.1),
    "air_flap":(-6.1, -8.2, -6.6),
    "footfall":(-7.4, -7.6, -7.3),
    "spring":(-5.6, -5.8, -5.1),
    "canopy":(-5.5, -5.8, -6.8),
    "final_call":(-3.5, -4.7, -3.1),
    "settle":(-9.1, -9.2, -9.0),
    "pawl":(-5.2, -6.9, -4.4),
}
REACTION_TRIM={
    "beacons":-7.7,
    "cheer":-7.5,
    "scan":-8.2,
    "laundry":-11.2,
    "puff":-11.8,
    "bulb":-6.8,
    "freeze":-10.7,
    "panic":-7.4,
    "hat":-10.0,
    "revenge":-8.2,
    "welcome":-11.6,
}

def take(style,name,seconds):
    rng=np.random.default_rng(20261225+style*201+list(TYPES).index(name)*7)
    n=round(seconds*RATE)
    t=np.arange(n)/RATE
    phase=t/seconds
    y=np.zeros(n)
    scale=(1,1.31,.84)[style]
    def noise(lo,hi):
        # A smooth pass band on periodic white noise. The boundary of the
        # pressure loops is continuous, including all of their resonances.
        spec=np.fft.rfft(rng.normal(size=n))
        freq=np.fft.rfftfreq(n,1/RATE)
        spec/=np.sqrt(1+(freq/hi)**6)
        spec*=1-1/np.sqrt(1+(freq/lo)**4)
        band=np.fft.irfft(spec,n)
        return band/max(1e-10,band.std())
    def hit(at,amt,base=315,tail=.065,bright=1):
        a=int(at*RATE)
        length=min(int(6*tail*RATE),n-a)
        if length<=0:return
        x=t[:length]
        wave=rng.normal(size=length)*np.exp(-410*x)*bright*.32
        for ratio,g in ((1.,.52),(1.72,.23),(3.34,.12),(6.09,.075)):
            hz=min(9200,base*scale*ratio)
            wave+=g*np.sin(2*pi*hz*x+np.exp(-x/.009)*.94)*np.exp(-x*(ratio**.55)/tail)
        y[a:a+length]+=wave*(1-np.exp(-x/.00034))*amt
    def gate(a,d,r=.015,fall=.083):
        return np.clip((t-a)/r,0,1)*np.clip((a+d-t)/fall,0,1)
    def spray(a,d,low,high,amp):
        y[:]+=amp*noise(low,high)*gate(a,d)*np.clip(.73+.13*noise(4,42),.13,1.2)
    def bubbles(amount,base,gain,a,b):
        for _ in range(amount):
            u=rng.uniform(a,b)
            at=int(u*n)
            length=int(rng.uniform(.012,.065)*RATE)
            x=t[:length]
            hz=scale*base*rng.uniform(.55,1.87)
            grit=np.sin(2*pi*(hz*x+hz*7.9*x*x))*np.exp(-x*4.4*RATE/length)
            grit*=np.minimum(1,x*930)*rng.uniform(.5,1.3)*gain
            idx=np.arange(at,at+length)
            y[idx[idx<n]]+=grit[:n-at]
    if name=="transformer":
        # Four seconds of loaded coil hum. Every component, including the
        # low-amplitude cabinet noise, has an integral number of periods.
        hz=50 if style==1 else 60
        a=2*pi*hz*t
        y=(.021*np.sin(2*a)+.013*np.sin(4*a+.24)+.006*np.sin(8*a+.1)
           +.004*np.sin(11*a+.75)+.0023*noise(200,720))
        y*=1+.033*np.sin(2*pi*.75*t)
        return np.round(32767*y).astype("<i2").tobytes()
    if name=="fix":
        # Two hard contacts, with a bright, short clack on the second pawl.
        hit(.007,.94,452,.048,1.15);hit(.093,1.32,843,.088,1.46);hit(.123,.33,176,.045)
        spray(.074,.131,2412,7700,.16)
    elif name=="burst":
        hit(.005,1.05,323,.084,1.33)
        y+=gate(.006,.13,.001,.12)*(
            noise(86,921)*.5+noise(1390,7090)*.215+.48*np.sin(2*pi*(135*t+2.6*(1-np.exp(-68*t)))))
        hit(.077,.57,320,.07)
        hit(.147,.52,183,.043)
    elif name=="shield":
        hit(.004,.76,112,.124);hit(.011,1.05,380,.16);hit(.025,.69,1136,.09)
        for i in range(3):hit(.088+i*.034,.29-.057*i,543+i*292,.056)
        spray(.01,.118,686,6161,.168)
    elif name=="impact":
        hit(.004,.83,264,.041)
        spray(.002,.137,604,5471,.354)
        for i in range(23):hit(rng.uniform(.028,.333),rng.uniform(.034,.191),rng.uniform(500,2710),.014)
    elif name=="empty_feed":
        hit(.007,.86,564,.028,1.7);hit(.082,.27,165,.057)
        if style==1:
            for i in range(3):hit(.213+.096*i,.27-.058*i,733,.039)
    elif name in ("cool","gust","air_change"):
        hit(.006,.39,196,.082)
        a=phase
        shape=(1-a)**1.42 if name=="cool" else np.sin(pi*a)**.63 if name=="gust" else np.abs(np.cos(pi*a))
        y+=shape*(.25*noise(78,352)+.13*noise(338,1799)+.041*noise(1290,4750))
        y+=.072*shape*np.sin(2*pi*np.cumsum(54+scale*132*shape)/RATE)
        if name=="air_change":
            hit(.505,.68,248);hit(.586,.47,520,.044)
        if name=="cool":spray(.025,1.145,1722,6850,.175)
        if name=="gust":
            hit(.049,.75,123,.114);spray(.015,.54,235,1184,.224)
    elif name=="air_flap":
        hit(.013,.41,330);spray(.066,.312,490,2772,.112)
        hit(.335,.9,118,.085);hit(.371,.43,494,.064)
    elif name=="air_hiss":
        w=.73+.19*noise(1,7)
        y+=gate(.003,1.22,.059,.21)*w*(.14*noise(514,4412)+.09*noise(2780,9600)
            +.056*np.sin(2*pi*np.cumsum(1192+22*w+112*style)/RATE))
    elif name=="air_scrape":
        spray(.022,.39,305,2266,.154)
        for i in range(7):hit(.031+.027*i+.002*i*i,.28-.018*i,422-i*31,.037)
        hit(.284,.48,168,.068)
    elif name=="footfall":
        for i,a in enumerate((.007,.418,.813,1.413)):
            hit(a,.94-(i%2)*.21,97+19*(i%2),.11,.22)
            hit(a+.075,.44,168,.041,.31)
            spray(a+.012,.291,41,869,.169);spray(a+.15,.125,628,2120,.056)
        hit(1.71,.19,692,.038,.49)
    elif name=="pawl":
        hit(.012,.43,510,.022)
        spray(.011,.25,134,700,.064)
        hit(.126,.20,772,.026)
        hit(.243,.96,94,.12,.17)
        hit(.256,.58,211,.088,.32)
        for i,k in enumerate((.293,.38,.528,.647,.737,.909)):
            hit(k,.49*.73**i,1413+(i%2)*391,.044,.18)
            hit(k+.012,.25*.68**i,2310+(i%2)*562,.033)
    elif name=="spring":
        hit(.006,.79,296,.048)
        y+=gate(.037,.735,.008,.59)*.195*np.sin(2*pi*scale*(241*t-55*t*t+2.29*np.sin(t*35)*np.exp(-2.87*t)))
        hit(.668,.27,477,.036)
    elif name=="canopy":
        hit(.011,.62,202);spray(.04,.461,166,1540,.094)
        for i in range(9):hit(.027+.057*i,.14,390,.033)
        hit(.585,.8,141,.139);hit(.669,.33,582,.049)
        hit(.923,.58,694,.059);hit(.947,.12,233,.093)
    elif name=="final_call":
        hit(.008,.96,131,.109);hit(.068,.84,322,.062)
        for hz in (501,737,1038):
            y+=.118*np.sin(2*pi*hz*scale*t)*gate(.103,.449,.007,.32)
        hit(.511,.53,172,.09)
    elif name=="settle":
        for at,amp in ((.006,.9),(.195,.52),(.632,.64),(1.32,.27)):
            hit(at,amp,91,.176,.32)
            spray(at,.65,51,277,amp*.349)
            for i in range(23):hit(at+rng.uniform(.008,.592),amp*rng.uniform(.03,.22),rng.uniform(152,2417),.018)

    elif name=="beacons":
        # Twin lenses pop out at slightly different times; no siren imitation.
        hit(.023,.8,173,.075);spray(.031,.153,291,1432,.14)
        hit(.135,.35,794,.054);hit(.281,.53,382,.032);hit(.299,.57,1102,.055)
    elif name=="cheer":
        for i,k in enumerate((.019,.067,.095,.264,.321)):
            hit(k,.56/(1+i*.36),[480,813,631,1954,1673][i],.037)
    elif name=="scan":
        hit(.01,.5,386,.055)
        y+=.29*gate(.033,.32,.053,.092)*np.sin(2*pi*(1280*t-1230*t*t))
        hit(.352,.58,791,.08)
    elif name=="laundry":
        hit(.03,.54,334,.04);hit(.066,.6,182,.068)
        spray(.078,.28,1170,3938,.084)
        hit(.254,.34,502,.033)
    elif name=="puff":
        hit(.019,.63,119,.032);spray(.064,.41,105,841,.22)
        p=t-.031
        y+=.45*gate(.031,.42,.003,.138)*np.sin(2*pi*(168*p-147*p*p+.31*np.sin(p*146)))
        bubbles(10,466,.074,.39,.84)
    elif name=="bulb":
        hit(.011,.64,217,.06);hit(.144,.56,677,.063);hit(.17,.17,3548,.19)
    elif name=="freeze":
        spray(.055,.327,1830,6800,.24)
        for i in range(13):hit(.059+.024*i,.28,1148+rng.uniform(-394,1490),.018)
    elif name=="panic":
        for a,b in ((.013,481),(.093,639),(.183,934),(.226,697),(.391,167)):
            hit(a,.43,b,.04)
        spray(.289,.246,86,889,.153);hit(.528,.67,147,.077)
    elif name=="hat":
        spray(.042,.271,565,1740,.131)
        hit(.318,.31,871,.059);hit(.623,.55,353,.036);hit(.631,.27,982,.044)
    elif name=="revenge":
        hit(.012,.43,357,.06)
        for a in range(7):hit(.031+.061*a-.0034*a*a,.21,517,.032)
        spray(.293,.178,73,977,.21);hit(.429,.62,300,.093)
        hit(.507,.47,318,.053);hit(.574,.18,307,.037)
    elif name=="welcome":
        hit(.009,.6,127,.069);spray(.046,.511,86,963,.18)
        for i in range(8):hit(.063+.042*i+.002*i*i,.13,179,.039)
        hit(.59,.53,293,.061);hit(.673,.31,741,.061);hit(.849,.4,579,.054)
    else:raise KeyError(name)
    # Distinguish the operation first. The family flourish never covers the warning.
    if style==1:
        k=seconds*.37
        x=t-k
        y+=gate(k,.096,.008,.055)*.099*np.sin(2*pi*(660*x+4160*x*x))
    if style==2:
        hit(seconds*.49,.29,154,.06)
        hit(seconds*.58,.15,1013,.11)
    y*=gate(0,seconds,.001,.067)
    y-=y.mean()
    gain=min(.17/np.std(y),.91/np.max(np.abs(y)))
    db=REACTION_TRIM[name] if name in SOLO else TRIM[name][style]
    return np.round(32767*np.tanh(y*gain)*10**(db/20)).astype("<i2").tobytes()

def build(codec,only=None,labels=True):
    for j,fam in enumerate(FAMILIES):
        for name,(distance,duration,*_) in TYPES.items():
            if only and name!=only:continue
            if name in SOLO and fam!=SOLO[name]:continue
            if nii_cues.voice(fam,name) is not None:continue
            stem="engineering/"+fam+"/"+name
            dest=ART/"sounds"/(stem+".ogg")
            dest.parent.mkdir(exist_ok=True,parents=True)
            subprocess.run([codec,"-v","error","-nostdin","-y","-f","s16le","-ar",str(RATE),"-ac","1","-i","pipe:0",
                "-c:a","libvorbis","-q:a","4","-fflags","+bitexact","-flags:a","+bitexact",str(dest)],
                input=take(j,name,duration),check=True)
    nii_cues.install()
    if not labels:return
    def write(path,obj):
        path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+"\n",encoding="utf8",newline="\n")
    for i,language in enumerate(("ru_ru","en_us")):
        path=ART/"lang"/(language+".json")
        labels=json.loads(path.read_text(encoding="utf8"))
        for key,row in TYPES.items():
            if not only or key==only:labels["subtitles.frostbases."+key]=row[2+i]
        for key,pair in nii_cues.SUBTITLES.items():
            if not only or key==only:labels["subtitles.frostbases."+key]=pair[i]
        write(path,labels)

if __name__=="__main__":build(sys.argv[1] if len(sys.argv)>1 else "ffmpeg")
