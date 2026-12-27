"""Original procedural Foley, mono for positional playback. No music, recordings or network."""
from pathlib import Path
import numpy as np, soundfile as sf, json, hashlib, struct
from math import pi
ROOT=Path(__file__).resolve().parents[3]
import os
OUT=Path(os.environ.get('LYNX_GENERATED',ROOT/'runs/generated'))/'BlueTrace/assets/bluetrace'
SR=32000
labels={}
rng=np.random.default_rng(20261227)
def start(n):
    global t,y
    t=np.arange(round(SR*n))/SR;y=np.zeros_like(t)
def env(at,a,b):
    x=np.maximum(t-at,0)
    return (1-np.exp(-x/a))*np.exp(-x/b)
def swish(lo,hi):
    f=np.fft.rfftfreq(len(t),1/SR)
    w=rng.standard_normal(f.shape)+1j*rng.standard_normal(f.shape)
    w*=np.minimum(1,np.maximum(0,(f-lo)/max(10,lo*.3)))*np.minimum(1,np.maximum(0,(hi-f)/max(15,hi*.2)))
    z=np.fft.irfft(w,n=len(t))
    return z/np.std(z)
def wave(hz):return np.sin(np.cumsum(np.broadcast_to(hz,t.shape))*2*pi/SR)
def clang(at,base,strength,decay):
    global y
    for i,ratio in enumerate([1,1.5331,2.617,3.892,5.291,6.937]):
        y+=strength/(1+i*.7)*env(at,.0013,decay/(1+i*.46))*wave(base*ratio)
    y+=strength*env(at,.0009,.019)*swish(770,6100)*.46
def rattle(at,n,speed,size,amp):
    for j in range(n):
        pos=at+j*speed+rng.uniform(0,.011)
        clang(pos,rng.uniform(740,1690)*size,rng.uniform(.25,.55)*amp,.095)
        clang(pos+.022,rng.uniform(470,980)*size,.21*amp,.064)
def ir(delay,amount):
    global y
    shift=int(delay*SR);y[shift:]+=y[:-shift]*amount
def fix_serial(p):
    # libsndfile randomises the Ogg serial. Normalise pages so a rebuild hashes identically.
    data=bytearray(p.read_bytes());serial=hashlib.sha256(p.name.encode()).digest()[:4];i=0
    table=[]
    for j in range(256):
        crc=j<<24
        for _ in range(8):crc=((crc<<1)^(0x04c11db7 if crc&0x80000000 else 0))&0xffffffff
        table.append(crc)
    while i<len(data):
        assert data[i:i+4]==b'OggS'
        n=data[i+26];end=i+27+n+sum(data[i+27:i+27+n])
        data[i+14:i+18]=serial;data[i+22:i+26]=bytes(4)
        crc=0
        for x in data[i:end]:crc=((crc<<8)&0xffffffff)^table[(crc>>24)^x]
        data[i+22:i+26]=struct.pack('<I',crc);i=end
    p.write_bytes(data)
def save(key,ru,en,level=.77):
    ir(.044,.12);ir(.087,.073)
    v=np.tanh(y/np.max(np.abs(y))*1.41)*level
    v*=np.minimum(1,t/.003)*np.clip((t[-1]-t)/.066,0,1)
    p=OUT/'sounds'/(key+'.ogg');p.parent.mkdir(parents=True,exist_ok=True)
    sf.write(p,v,SR,format='OGG',subtype='VORBIS');fix_serial(p)
    u,rate=sf.read(p)
    assert rate==SR and len(u)==len(t) and u.ndim==1 and np.max(np.abs(u))<1.01
    labels[key]=(ru,en)
start(.7)
for delay,k in [(0,1),(.215,.71)]:
    x=np.maximum(t-delay,0);base=166+146*np.exp(-((x-.052)/.047)**2)-67*np.clip(x/.21,0,1)+6*swish(20,61)
    growl=sum(wave(base*n)/n**.68 for n in range(1,10))
    y+=k*(growl+.48*swish(380,1900))*env(delay,.014,.078)*(1+.22*wave(39))
save('hound','Гончий берёт след','Hound scents prey')
start(.77);rattle(0,5,.062,.92,1);clang(.276,477,.75,.22)
save('guard','Звенит цепь Дозорного','Watchman lifts his chain')
start(.76)
for i in range(3):
    y+=swish(1100,5300)*env(.11*i,.012,.073)*.32
    clang(i*.108,1530+133*i,.25,.085)
y+=wave(860+145*wave(4.5))*env(.08,.091,.153)*.21
save('claw','Скребут ледяные когти','Hooks scrape ice')
start(.97)
y+=(swish(430,2900)*.52+swish(164,463)*.47)*env(0,.106,.251)*(.48+.4*wave(17+15*t))
y+=swish(3720,7800)*env(.41,.084,.173)*.18
save('veil','Шуршат крылья Метельника','Blizzard moth flutters')
start(.81)
y+=.36*swish(67,520)*env(0,.008,.21)
for i in range(12):
    a=rng.uniform(0,.45);y+=wave(rng.uniform(110,390)*(1+8*np.maximum(0,t-a)))*env(a,.003,.026)*.5
y+=wave(103+30*wave(14))*env(.021,.055,.17)*.71
save('sluice','Булькает горло Шлюзника','Sluice toad gulps')
start(1.05);rattle(0,7,.055,.73,1.1);y+=swish(100,820)*env(.09,.18,.196)*.37
clang(.426,287,.72,.24)
save('rush','Рысь раскручивает фонарь','Lantern chain unwinds')
start(1.7);clang(0,271,.88,.57);clang(.018,274,.37,.31);y+=.2*swish(63,171)*env(.01,.014,.29)
save('gong','Гудит сигнальный колокол','Watch bell resonates')
start(1.07);rattle(0,3,.047,1,.62);clang(.12,600,.71,.37);clang(.137,913,.46,.31)
y+=swish(310,4100)*env(.12,.009,.114)*.41
save('release','Замок цепи сорван','Chain lock breaks')
start(1.54)
for j in range(7):
    clang(j*.122,174+8*(j%3),.4,.17)
    y+=.4*swish(81,820)*env(j*.122,.006,.054)
rattle(.14,6,.145,.49,.48);clang(1.02,114,.9,.16)
save('gears','Поворачивается ворот','Winch turns')
start(3.84)
y+=swish(90,485)*env(0,.22,.93)*.65+swish(380,1630)*env(.11,.42,.99)*.28
y+=wave(447+8*wave(.63)+1*swish(20,31))*env(.09,.52,.78)*.19
y+=swish(720,5200)*env(1.37,.29,.45)*.13
save('wind','Свистит ветер в тросах','Wind whistles in the cables',.58)
start(3.1)
y+=swish(63,409)*env(.01,.32,.88)*.21
for i in range(9):
    a=rng.uniform(.05,2.27);y+=wave(rng.uniform(460,920)*(1+4*np.maximum(0,t-a)))*env(a,.002,.037)*.63
ir(.177,.37);ir(.237,.22)
save('cistern','Эхо капель подо льдом','Water echoes under the ice',.67)
start(2.4)
for i in range(4):clang(.278*i,88+i*9,.25,.28)
y+=swish(74,346)*env(.05,.21,.65)*.34
y+=wave(214+21*wave(1.44)+2*wave(13))*env(.18,.39,.38)*.17
save('timber','Скрипят балки дозора','Timbers creak',.54)
# Specific warning cues for the two officers. The muted low strike is
# deliberately distinct from a chain winding up at the end of the dungeon.
start(.74)
y+=swish(86,519)*env(.006,.042,.127)*.59
y+=swish(590,2129)*env(.02,.031,.087)*.24
rattle(.09,3,.047,.43,.48)
clang(.264,184,.75,.19);clang(.297,268,.51,.159)
y+=wave(100+52*np.exp(-np.maximum(t-.26,0)*47))*env(.26,.002,.081)
save('brace','Фонарщик поднимает щит','Lamplighter raises his shield')
start(.47)
y+=wave(59+123*np.exp(-t*40))*env(0,.002,.07)*1.31
y+=swish(105,730)*env(.006,.001,.076)*1.11
y+=swish(673,2490)*env(.018,.004,.03)*.63
clang(.022,254,.57,.13);clang(.073,368,.39,.083)
save('shield','Удар о щит','Shield impact')
start(1.43)
y+=swish(58,461)*env(.004,.016,.32)*(1+.31*wave(16))*.78
y+=swish(486,2030)*env(.063,.135,.26)*.51
for j in range(17):
    a=rng.uniform(.069,.78);d=np.maximum(0,t-a)
    y+=env(a,.003,.026)*wave(rng.uniform(281,1090)*(1+6*d))*.61
ir(.096,.26);ir(.173,.21)
save('surge','По настилу прокатывается волна','Cold wave rolls over the floor')
start(.44)
y+=swish(126,687)*env(.01,.003,.047)
clang(.012,511,.441,.067);clang(.092,892,.68,.179)
y+=wave(102+176*np.exp(-t*34))*env(.026,.002,.087)*.94
save('detent','Защёлка реле щёлкает','Relay catch clicks')
def dump(path,d):
    f=OUT/path;f.parent.mkdir(exist_ok=True)
    f.write_bytes((json.dumps(d,ensure_ascii=False,indent=2)+'\n').encode())
dump('sounds.json',{k:{'sounds':['bluetrace:'+k],'subtitle':'subtitles.bluetrace.'+k}for k in labels})
for i,lang in enumerate(('ru_ru','en_us')):dump('lang/'+lang+'.json',{'subtitles.bluetrace.'+k:v[i]for k,v in labels.items()})
print(len(labels),'procedural sounds verified')
