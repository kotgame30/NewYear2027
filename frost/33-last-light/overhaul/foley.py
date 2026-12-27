"""Original non-musical mono game effects. Regenerate with numpy + FFmpeg/libvorbis.
The built-in assets keep builds independent of the encoder version."""
import subprocess,sys,json
from pathlib import Path
import numpy as np
from numpy import exp,sin,pi
root=Path(__file__).parent/'resources/assets/fwnocturne'
(root/'sounds').mkdir(parents=True,exist_ok=True)
sr=44100
rng=np.random.default_rng(45105)
samples={}
def sound(name,duration,subtitle):
    global t,mix
    t=np.arange(int(sr*duration))/sr
    mix=np.zeros_like(t)
    samples[name]=(mix,subtitle)
def ring(start,hz,decay,gain,metal=1,slide=0,attack=.002):
    u=np.maximum(0,t-start)
    for i,ratio in enumerate((1,1.532,2.411,3.98,5.107,6.956)):
        amp=1 if i==0 else metal/(1+i*.7)
        phase=2*pi*hz*ratio*(u+slide*.048*(1-exp(-u/.048)))
        mix[:]+=gain*amp*(1-exp(-u/attack))*sin(phase)*exp(-u*(1+i*.36)/decay)
def friction(start,cut,width,attack,decay,gain):
    u=np.maximum(0,t-start)
    n=rng.normal(size=len(t))
    x=np.arange(-max(4,int(sr/width)*2),max(4,int(sr/width)*2)+1)
    window=np.exp(-.5*(x*width*4/sr)**2)*np.cos(cut*x*2*pi/sr)
    filtered=np.convolve(n,window,'same')/np.linalg.norm(window)
    mix[:]+=gain*filtered*(1-exp(-u/attack))*exp(-u/decay)
def glass(start,f,g):
    ring(start,f,.28,g,.58)
    ring(start+.004,f*1.013,.48,g*.44,.2)
    friction(start,3800,2900,.0007,.009,g*.32)
def teeth(start,n,spacing):
    for i in range(n):
        at=start+i*spacing
        ring(at,rng.uniform(360,580),.013,.27,1,-.28)
        friction(at,1350,1000,.0009,.025,.18)
sound('bloom',1.65,'Раскрывается стеклянный цветок')
glass(0,991,.4);glass(.067,1483,.29);ring(.02,472,.42,.29,.26,.12,.064)
friction(0,2780,1100,.07,.29,.064)
sound('ratchet',1.36,'Вентиляция набирает ход')
teeth(.04,8,.073);ring(.61,115,.23,.7,.74,.38);friction(.09,485,415,.21,.76,.19)
sound('furnace',2.24,'В топке вспыхивает пламя')
friction(0,105,145,.08,.51,.73);friction(.08,1230,730,.12,.45,.17)
ring(.03,84,.34,.35,.4,.7)
for a in rng.uniform(.22,1.8,29):friction(a,2950,2500,.0008,.008,.28)
sound('rack',.68,'Сцепляются оправы зеркал')
teeth(.02,3,.064);ring(.19,201,.095,.64,.8,-.35);glass(.227,1288,.18)
sound('lift',1.44,'Тросы кабины натягиваются')
friction(.06,265,87,.03,.44,.28);ring(0,102,.22,.52,.56,.63);teeth(.21,6,.081);ring(.81,88,.13,.61,1)
sound('snap',.57,'Щёлкун раскрывает челюсти')
friction(.01,1807,1544,.023,.109,.15);teeth(.03,2,.071);glass(.109,1780,.11)
sound('pot',.93,'Горшечник пускает корни')
for a in (0,.074,.134,.206):ring(a,rng.uniform(139,173),.158,.44,1,.3)
friction(.021,573,465,.048,.3,.22)
sound('bird',.87,'Клёст пикирует')
ring(0,738,.18,.47,.32,1.08,.025);friction(.04,2081,990,.08,.26,.16);glass(.09,1864,.074)
sound('ink',.91,'Клякса вытягивается')
for j in range(13):
    ring(rng.uniform(0,.27),rng.uniform(120,390),.046,.23,.18,-.71)
friction(.08,640,390,.074,.164,.18)
sound('prism',1.38,'Витражница собирает свет')
ring(0,667,.42,.24,.31,-.069,.157);ring(.009,686,.42,.19,.3,-.069,.13)
friction(.011,2500,1350,.23,.37,.075);glass(.62,1573,.22)
sound('edge',.84,'Стекольщик заносит резец')
friction(0,1638,820,.045,.147,.2);ring(.01,349,.19,.44,1,-.12);ring(.02,811,.17,.16,.4,.27)
sound('lens',1.59,'Луч наведён на зеркало')
ring(0,377,.41,.35,.7,-.24,.033);ring(.01,386,.43,.27,.68,-.24,.041)
glass(.295,1424,.25);friction(.106,3564,1603,.09,.19,.09)
sound('crack',1.7,'Трескается серебряная грань')
ring(0,95,.29,.68,.77,.44);friction(.007,2100,2300,.001,.1,.32)
for j in range(16):glass(.04+rng.random()**2*.56,rng.uniform(930,2570),rng.uniform(.034,.12))
sound('dome',4.1,'Под куполом скрипит стекло')
friction(0,307,218,.36,.95,.25);friction(.8,734,355,.37,.81,.1)
ring(.17,469,1.22,.13,.26,-.04,.42);glass(1.11,1501,.067);glass(1.3,1468,.028)
sound('pipe',3.3,'В трубах гудит пар')
friction(.02,157,79,.53,.73,.38);friction(.17,1567,477,.47,.76,.09)
ring(.19,124,.84,.42,.92,-.13,.14);ring(1.12,117,.57,.17,1,.22)
sound('whistle',1.69,'Свистит клапан в полу')
friction(.003,1824,1510,.05,.32,.32)
ring(.018,1230,.33,.2,.26,.23,.076);ring(.02,613,.27,.12,.19,.33,.061)
ring(.71,188,.1,.24,.14,-.26)
friction(1.194,760,710,.011,.141,.56)
friction(1.207,2880,2190,.005,.117,.21)
for name,(data,sub) in samples.items():
    data*=np.minimum(1,np.arange(len(data))[::-1]/(sr*.095))
    data=.79*data/max(abs(data))
    subprocess.run([sys.argv[1],'-v','error','-y','-f','f32le','-ar',str(sr),'-ac','1','-i','-','-map_metadata','-1','-flags:a','+bitexact','-fflags','+bitexact','-c:a','libvorbis','-q:a','5',root/'sounds'/(name+'.ogg')],input=data.astype('<f4').tobytes(),check=True)
(root/'lang').mkdir(exist_ok=True)
def write(path,d):path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
write(root/'sounds.json',{name:{'subtitle':'d03.sub.'+name,'sounds':['fwnocturne:'+name]} for name in samples})
write(root/'lang/ru_ru.json',{'d03.sub.'+n:sub for n,(_,sub) in samples.items()})
eng=['Glass flower opens','Ventilator starts','Furnace ignites','Mirror rack engages','Lift cables strain','Jaws open','Roots uncoil','Crossbill dives','Ink stretches','Stained glass focuses','Glass cutter swings','Mirror locks on','Silver facet cracks','Glass dome creaks','Steam pipes rumble','Steam valve whistles']
write(root/'lang/en_us.json',{'d03.sub.'+n:sub for n,sub in zip(samples,eng,strict=True)})
