"""Non-vocal mechanism, valve and material Foley for FrostBases.
No input clips. Requires Python 3, numpy and FFmpeg with libvorbis.
Run after the other sound generators. Output is mono positional Vorbis."""
from pathlib import Path
import json
import subprocess
import sys
import numpy as np
from math import pi

ART=Path(__file__).resolve().parents[1]/"resources/assets/frostbases"
RATE=24000
FAMILIES=("standard","despicable","phineas")
# Distance, duration, subtitle. One loop per gate irrespective of tank size.
TYPES={
    "sluice_fill":(13,2.4,"Шумит напорная труба","Supply pipe rushes"),
    "sluice_return":(12,2.4,"Вода уходит в бак","Water returns to tank"),
    "valve":(10,.67,"Открывается затвор","Gate valve unlocks"),
    "solder":(7,.47,"Паяльник отпускает деталь","Soldering jig releases parts"),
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
    def bubbles(amount,base,gain,a=0,b=1,periodic=False):
        for _ in range(amount):
            u=rng.uniform(a,b)
            at=int(u*n)
            length=int(rng.uniform(.012,.065)*RATE)
            x=t[:length]
            hz=scale*base*rng.uniform(.55,1.87)
            grit=np.sin(2*pi*(hz*x+hz*7.9*x*x))*np.exp(-x*4.4*RATE/length)
            grit*=np.minimum(1,x*930)*rng.uniform(.5,1.3)*gain
            idx=np.arange(at,at+length)
            if periodic:y[idx%n]+=grit
            else:y[idx[idx<n]]+=grit[:n-at]
    if name=="contact_bell":
        # A spring unwinds against a steel stop. The same three impacts at
        # 1/7/15 ticks drive the visible hammer. One sound request preserves
        # local overrides and does not repeat long user clips three times.
        pitch=(1.,1.09,.92)[style]
        hit(.003,.32,218,.032)
        for at,energy in ((.05,1.),(.35,.91),(.75,.82)):
            hit(at-.018,.22,343,.034)
            hit(at,.63,688,.030,1.35)
            u=np.maximum(0,t-at)
            # Two nearly degenerate modes of the bowl beat against each other.
            for hz,level,decay in ((709,.16,.31),(1103,.48,.42),(1107,.23,.38),
                                   (1823,.32,.28),(2759,.24,.18),(4193,.18,.09),(5723,.085,.046)):
                y+=energy*level*np.sin(2*pi*hz*pitch*u)*np.exp(-u/decay)*(1-np.exp(-u/.001))
            hit(at+.064,.083,312,.032)
        y*=gate(0,seconds,.001,.18)
    elif name.startswith('sluice_'):
        down=name.endswith("return")
        pressure=.83+.12*np.sin(2*pi*phase*(10 if down else 15))+.06*np.sin(2*pi*3*phase)
        y+=pressure*(.23*noise(69,510)+.11*noise(515 if down else 960,3110))
        y+=.043*noise(2200,8000)*np.clip(.71+.31*noise(3,27),0,1.7)
        if down:
            for i in range(7):
                x=(phase-rng.random())%1
                y+=np.exp(-x*18)*np.sin(x*2*pi*(400-240*x))*.18
        else:
            y+=.094*np.cos(2*pi*phase*(198+style*17)+.25*np.sin(phase*6*pi))
        bubbles(216 if down else 120,307 if down else 527,.18 if down else .11,periodic=True)
    elif name.startswith("plume_") or name=="mist_prime":
        hit(.009,.8,233);hit(.065,.63,592,.041)
        if name=="mist_prime":
            spray(.055,.71,101,1080,.117)
            y+=gate(.06,.68,.39,.09)*noise(1000,3100)*.20
            bubbles(39,246,.23,.09,.83);hit(.731,.4,438,.042)
        elif name=="plume_smoke":
            spray(.063,1.23,116,1720,.27)
            spray(.097,1.22,964,5620,.109)
            y*=np.clip(1.3-.9*phase,.1,1.2)
        elif name=="plume_resin":
            spray(.065,1.05,64,1140,.25)
            y*=np.clip(.76+.26*noise(2,12),.03,1.1)
            bubbles(116,214,.34,.06,.87)
        elif name=="plume_frost":
            spray(.068,1.18,1270,8600,.135)
            spray(.06,.68,124,800,.15)
            for _ in range(49):hit(rng.uniform(.09,1.18),rng.uniform(.06,.21),rng.uniform(1324,5305),.035,.13)
        else:
            spray(.071,.92,362,4065,.19)
            bubbles(82,424,.31,.05,.80)
    elif name=="paper_cut":
        hit(.012,.61,274);hit(.106,.35,1517)
        gate_on=gate(.053,.873,.1,.15)
        y+=gate_on*noise(150,520)*.106
        y+=gate_on*noise(1567,8100)*np.maximum(0,.086+.051*noise(13,54))
        for i in range(24):hit(.13+i*.027+rng.uniform(-.005,.005),rng.uniform(.12,.29),rng.uniform(257,461),.01,.26)
        y+=.123*gate_on*np.sin(2*pi*scale*(131*t+56*t*t-49*t**3))
        hit(.921,.66,252,.046)
    elif name=="radio_lock":
        spray(.01,.179,481,3296,.18);spray(.204,.074,600,3923,.089)
        hit(.052,.37,614,.029);hit(.236,.49,316,.031)
        y+=gate(.172,.063,.003,.026)*np.sin(2*pi*1550*scale*t)*.088
    elif name=="valve":
        hit(.012,.82,133,.146);spray(.08,.51,180,1892,.093)
        for i in range(5):hit(.081+.056*i,.27,286,.031)
        hit(.419,.77,172,.152);hit(.452,.32,491,.053)
    elif name=="solder":
        spray(.011,.174,2750,8000,.074)
        hit(.028,.39,634,.017);hit(.169,.66,209,.052)
        hit(.199,.31,869,.023);hit(.307,.33,951,.019)
    elif name=="cartridge":
        hit(.008,.48,212);spray(.037,.331,324,1899,.115)
        for i in range(6):hit(.038+i*.044,.34,162,.022)
        hit(.344,1,152,.116);hit(.392,.74,328,.069)
    elif name=="charged":
        hit(.033,.52,391,.062);hit(.089,.71,632,.11)
        y+=gate(.112,.319,.018,.23)*.082*np.sin(2*pi*1322*scale*t)
    else:raise KeyError(name)
    if not name.startswith("sluice_") and name!="contact_bell":
        # Different housings ring and settle differently. Distinguish the
        # operation first. The family flourish never covers the warning.
        if style==1:
            k=seconds*.37
            x=t-k
            y+=gate(k,.096,.008,.055)*.099*np.sin(2*pi*(660*x+4160*x*x))
        if style==2:
            hit(seconds*.49,.29,154,.06)
            hit(seconds*.58,.15,1013,.11)
        y*=gate(0,seconds,.001,.067)
    y-=y.mean()
    gain=(.216/np.std(y) if name=="contact_bell" else min(.17/np.std(y),.91/np.max(np.abs(y))))
    return np.round(32767*np.tanh(y*gain)).astype("<i2").tobytes()

def build(codec,only=None):
    manifest=ART/"sounds.json"
    d=json.loads(manifest.read_text("utf8"))
    for j,fam in enumerate(FAMILIES):
        for name,(distance,duration,*_) in TYPES.items():
            if only and name!=only:continue
            stem="engineering/"+fam+"/"+name
            dest=ART/"sounds"/(stem+".ogg")
            dest.parent.mkdir(exist_ok=True,parents=True)
            subprocess.run([codec,"-v","error","-nostdin","-y","-f","s16le","-ar",str(RATE),"-ac","1","-i","pipe:0",
                "-c:a","libvorbis","-q:a","4","-fflags","+bitexact","-flags:a","+bitexact",str(dest)],
                input=take(j,name,duration),check=True)
            d["device."+fam+"."+name]=dict(subtitle="subtitles.frostbases."+name,
                sounds=[dict(name="frostbases:"+stem,attenuation_distance=distance)])
    def write(path,obj):
        path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+"\n",encoding="utf8",newline="\n")
    write(manifest,d)
    for i,language in enumerate(("ru_ru","en_us")):
        path=ART/"lang"/(language+".json")
        labels=json.loads(path.read_text(encoding="utf8"))
        for key,row in TYPES.items():
            if not only or key==only:labels["subtitles.frostbases."+key]=row[2+i]
        write(path,labels)

if __name__=="__main__":build(sys.argv[1] if len(sys.argv)>1 else "ffmpeg")
