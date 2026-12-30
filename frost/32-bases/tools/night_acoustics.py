"""One-shot mono Foley for working machinery. No private samples in this file.
Run with Python, numpy and FFmpeg. Use --index to refresh the resource tables only.
"""
from pathlib import Path
import subprocess as sp
import sys, json, os

ART=Path(__file__).resolve().parents[1]/'resources/assets/frostbases'
STYLES=('standard','despicable','phineas')
RATE=48000
# Seconds, game attenuation radius, event captions.
BANK={
 'watch_alarm':(1.69,32,'Рупор подаёт тревогу','Alarm horn calls'),
 'rail_charge':(.336,26,'Катушки набирают заряд','Rails charge'),
 'rail_shot':(.815,29,'Рельсотрон разряжается','Railgun discharges'),
 'jet_valve':(.486,15,'Открывается клапан огнемёта','Jet valve opens'),
 'jet_burst':(.283,16,'Огнемёт выпускает струю','Flame jet fires'),
 'air_reverse':(.721,12,'Вентилятор меняет направление','Fan reverses'),
 'air_stop':(.254,8,'Створка дошла до упора','Damper reaches stop'),
 'reserve':(.436,16,'Включается резерв','Reserve engages'),
 'line_fault':(.526,10,'Пост потерял связь','Line interrupted'),
 'line_live':(.295,9,'Пост снова видит линию','Line restored'),
 'aim':(.322,17,'Привод берёт цель','Turret starts tracking'),
 'empty_feed':(.299,10,'Подача пуста','Feed clicks empty'),
 'reload':(.371,9,'Магазин защёлкнулся','Magazine seats'),
 'cool':(.545,11,'Открываются жалюзи охлаждения','Cooling shutters open'),
 'burst':(.294,19,'Очередь «Трещотки»','Ratchet fires'),
 'safe_unlock':(.515,16,'Ригели уходят в корпус','Safe bolts retract'),
 'safe_close':(.456,16,'Ригели заперты','Safe bolts lock'),
 'latch':(.192,16,'Защёлка опускается','Latch drops'),
'watch_answer':(1.36,32,'Повторный сигнал тревоги','Alarm horn repeats'),
'grate_pull':(.438,10,'Скоба тянет цепь','Gate chain strains'),
'pressure_lock':(.51,13,'Взведён клапан ловушки','Sprayer pressurises'),
'noose_draw':(.538,12,'Петля затягивается','Snare cinches'),
'ram_hit':(.351,12,'Плита выбивает из равновесия','Ram strikes'),
'grate_free':(.48,12,'Стопор решётки отпущен','Grille latch releases'),
'ink_step':(.198,5,'След краски на полу','Wet boot prints'),
'watch_clear':(.568,18,'Отбой тревоги','Alarm cleared'),
'filter_rest':(.623,10,'Вытяжка перешла на чистый воздух','Filter returns to idle')
}
def render(name,s):
    import numpy as np
    duration=BANK[name][0]
    t=np.arange(round(RATE*duration))/RATE
    rng=np.random.default_rng(1477+97*list(BANK).index(name)+s)
    q=[.89,1.08,1.0][s]
    def env(start,span,att=.003,out=.024):
        return np.clip((t-start)/att,0,1)*np.clip((start+span-t)/out,0,1)
    def rotor(f):
        return np.sin(2*np.pi*np.cumsum(np.broadcast_to(f,t.shape))/RATE)
    def noise(hz,spread):
        f=np.fft.rfftfreq(len(t),1/RATE)
        curve=np.exp(-.5*((f-hz)/spread)**2)*np.minimum(f/60,1)
        v=np.fft.irfft(np.fft.rfft(rng.normal(size=len(t)))*curve,n=len(t))
        return v/(np.std(v)+1e-8)
    def strike(at,f=560,life=.046,bright=.36):
        dt=np.maximum(0,t-at)
        tail=np.exp(-dt/life)
        metal=(rotor(f*q)+.55*rotor(f*q*1.418)+.41*rotor(f*2.813*q)+bright*rotor(4310*q))*.33
        grit=noise(2490,1580)*np.exp(-dt/.009)*.57
        return (tail*metal+grit)*env(at,life*5,.00075,.016)
    def drop(at,span,base):
        u=(t-at)/span
        return (rotor(base*q*(.72+1.51*np.exp(-np.maximum(u,0)*7)))+.29*noise(244,114))*env(at,span,.002,span*.83)
    def ratchet(at,span,n):
        return sum(strike(at+span*(i/n)**.74,824+75*i,.011)*(.85-i*.42/n) for i in range(n))
    if name=='watch_alarm':
        # Series share the onset. Standard is an interrupter bell,
        # crew uses a pneumatic emergency whistle, lab a relay and coil.
        v=.85*strike(.002,241,.046)+.52*drop(.009,.17,107)
        if s==0:
            for i in range(13):
                at=.037+i*.113
                v+=.65*strike(at,674,.089,.42)
                v+=(.43*rotor(1130+.72*i)+.226*rotor(1866)+.13*rotor(2681))*env(at,.162,.003,.141)
            v+=.096*rotor(94+7*rotor(8))*env(.03,1.49)
        elif s==1:
            for at in (.015,.819):
                u=np.maximum(0,t-at)
                freq=480+310*np.exp(-u*3)+144*np.exp(-np.maximum(.36-u,0)*38)+7*rotor(23)
                v+=(.56*rotor(freq)+.23*rotor(freq*2.03)+.084*noise(1297,117))*env(at,.695,.018,.130)
        else:
            v+=.61*strike(.065,367)+.42*ratchet(.04,.129,5)
            freq=267+475*(np.sin(2*np.pi*(t*2.61+t**1.95*.47))*.5+.5)+67*np.minimum(1,t*8)
            v+=(.46*rotor(freq)+.231*rotor(1.963*freq)+.16*rotor(3.02*freq))*env(.021,1.537,.054,.149)
    elif name=='watch_answer':
        v=.69*strike(.004,282)+.35*drop(.022,.116,98)
        if s==0:
            # An interrupted return stroke: the armature rattles down.
            for at in (.02,.13,.24,.35,.46,.74,.85,.96,1.07,1.18):
                v+=.56*strike(at,674,.094,.36)
                v+=(.51*rotor(1128+3*rotor(4))+.18*rotor(1869))*env(at,.19,.003,.149)
        elif s==1:
            for at in (.016,.46,.90):
                dt=np.maximum(0,t-at)
                freq=510+306*np.exp(-dt*5)+13*rotor(28)
                v+=(.58*rotor(freq)+.23*rotor(freq*2.03)+.097*noise(1434,197))*env(at,.406,.016,.099)
        else:
            hz=217+(413+87*rotor(4.5))*np.clip(1.22-t,0,1)+27*rotor(18)
            v+=(.52*rotor(hz)+.21*rotor(hz*2.017)+.126*rotor(hz*2.99))*env(.013,1.26,.045,.24)
            v+=.59*ratchet(1.099,.19,4)
    elif name=='grate_pull':
        v=.58*ratchet(.01,.291,5)+.46*strike(.327,378,.034)
        v+=.18*noise(1085,671)*env(.018,.285,.022,.069)+.38*drop(.27,.148,91)
        v+=.109*rotor(q*(232+217*t+6*rotor(13)))*env(.019,.213,.043,.069)
    elif name=='pressure_lock':
        v=.74*strike(.003,404)+.65*strike(.346,763)+.46*drop(.363,.127,122)
        v+=.25*noise(1140,478)*env(.014,.363,.045,.186)
        v+=.16*rotor(q*(161+495*t))*env(.013,.42,.089,.126)
    elif name=='noose_draw':
        # Tension builds in the hemp. The pin slaps down after the twang.
        v=.46*ratchet(.005,.124,4)+.47*strike(.157,361,.031)
        v+=.36*rotor(q*(158+793*t+19*rotor(19)))*env(.021,.34,.059,.19)
        v+=.18*noise(1950,920)*env(.007,.202,.069,.083)+.64*drop(.157,.194,97)
        v+=.37*strike(.289,784,.043)
        if s==1:v+=.22*rotor(560-840*t)*env(.2,.25,.033,.1)
        if s==2:v+=.18*noise(3181,417)*env(.14,.28,.008,.23)
    elif name=='ram_hit':
        # A separate dull impact lets the owner hear an empty stroke.
        v=.98*drop(.001,.202,82)+.61*drop(.049,.274,51)
        v+=.57*noise(443,321)*env(.002,.126,.002,.112)+.40*strike(.024,204,.023,.1)
        if s==0:v+=.35*strike(.106,782,.039)
        if s==1:v+=.27*rotor(515*np.exp(-t*9)+97)*env(.058,.21,.012,.124)
        if s==2:v+=.23*ratchet(.107,.102,3)
    elif name=='grate_free':
        v=.63*strike(.005,879,.023)+.88*drop(.039,.33,108)+.69*strike(.082,318,.049)
        v+=.45*ratchet(.122,.218,4+s)+.14*noise(645,373)*env(.07,.283,.009,.165)
    elif name=='ink_step':
        # Small non-tonal sole peel. Only the first few strides sound.
        v=.42*drop(.001,.088,166)+.31*noise(662,335)*env(.012,.148,.019,.099)
        v+=.27*rotor((688+3440*t)*q)*env(.053,.081,.013,.046)
        v+=.21*noise(2173,795)*env(.017,.087,.011,.078)
    elif name=='watch_clear':
        # Return relay and falling motor, distinct from evacuation.
        v=.81*strike(.002,662,.042)+.55*strike(.118,251,.031)+.4*drop(.227,.23,92)
        v+=.14*noise(811,514)*env(.006,.348,.036,.237)
        v+=.23*rotor((110+q*1020*np.exp(-t*(4+s))))*env(.014,.455,.021,.325)
        if s==1:v+=.34*strike(.311,817,.038)
        if s==2:v+=.35*ratchet(.222,.142,3)
    elif name=='filter_rest':
        v=.40*strike(.018,309,.029)+.63*drop(.385,.182,77)
        v+=.26*noise(732,443)*env(.009,.384,.056,.217)
        v+=.19*rotor((414-342*t)*q+8*rotor(31))*env(.01,.439,.017,.217)
        v+=.48*strike(.391,371,.033)+.29*strike(.482,732,.02)
    elif name=='rail_charge':
        f=(145+107*t/duration)*q
        v=(rotor(f)+.53*rotor(f*1.058)+.36*rotor(f*4)+.15*noise(764,77))*env(0,duration,.027,.072)
        v+=.25*strike(.055,1647,.064)
    elif name in ('rail_shot','burst'):
        short=name=='burst'
        v=1.18*drop(.002,.134 if short else .324,93 if short else 67)
        v+=.78*noise(1650,1192)*env(.001,.071 if short else .173,.0015,.15)
        v+=.55*noise(460,245)*env(.018,.19 if short else .61,.005,.50)
        v+=.56*strike(.047,395,.031)+.35*strike(.107 if short else .235,612,.043)
        if not short:
            v+=.39*rotor(q*1820*np.exp(-t*6.3))*env(.013,.41,.002,.27)
            v+=.2*noise(355,172)*env(.24,.57,.047,.438)
    elif name=='jet_valve':
        v=.91*strike(.002,325)+.82*strike(.082,665)+.39*ratchet(.036,.16,4)
        v+=.35*noise(3350,952)*env(.081,.37,.025,.113)
        v+=.15*rotor(q*(752-901*t))*env(.123,.306)
    elif name=='jet_burst':
        v=(.91*noise(165,69)+.33*noise(467,196)+.073*noise(2260,1660))*env(0,duration,.017,.041)
        v+=.318*drop(.019,.22,127)
    elif name=='air_reverse':
        freq=71+q*318*np.abs(.45-t/duration)**.74
        v=(.4*rotor(freq)+.122*rotor(freq*4)+.12*noise(518,263))*(1+.35*rotor(freq*.17))*env(0,duration,.049,.18)
        v+=.64*strike(.29,339)+.51*strike(.39,374)
    elif name=='air_stop':
        v=.3*noise(1365,560)*env(0,.085)+.85*strike(.048,404,.032)+.9*drop(.057,.133,88)+.46*strike(.108,1048,.01)
    elif name in ('line_fault','line_live','reserve'):
        v=.91*strike(.002,459,.031)+.53*strike(.072,333,.041)
        if name=='reserve':
            v+=.67*drop(.092,.216,96)+.25*rotor(122+3*rotor(17))*env(.103,.329,.04,.16)+strike(.17,198,.028)
        elif name=='line_fault':
            v+=.42*noise(1671,616)*env(.031,.153,.008,.113)+.315*rotor(434-91*t+16*rotor(50))*env(.127,.272)
            v+=.43*strike(.246,278)
        else:
            v+=.54*strike(.092,1246,.041)+.42*drop(.029,.11,156)
    elif name=='aim':
        f=q*(157+149*np.sin(t/duration*np.pi))
        v=(.38*rotor(f)+.173*rotor(3.23*f)+.11*noise(760,280))*env(0,duration,.039,.037)
        v+=.52*strike(.004,355)+.81*strike(.242,565,.021)
    elif name=='cool':
        v=.19*ratchet(0,.103,6)+.66*strike(.072,377,.019)
        v+=.24*noise(3107,1397)*env(.082,.426,.025,.338)+.115*noise(818,330)*env(.082,.438,.056,.243)
    elif name=='empty_feed':
        v=.6*strike(.002,788,.021,.64)+.7*strike(.114,1351,.03,.87)+.33*strike(.16,1120,.023)
    elif name=='reload':
        v=.51*strike(.004,541)+.25*noise(1054,644)*env(.016,.192,.045,.02)
        v+=.76*drop(.152,.163,151)+.9*strike(.168,412,.033)+.4*strike(.273,861,.018)
    elif name in ('safe_unlock','safe_close'):
        direction=1 if name=='safe_unlock' else -1
        f=q*(133+direction*162*(t-.183))
        v=.74*strike(.004,296)+.325*ratchet(.06,.206,6)
        v+=(.19*rotor(f)+.11*noise(555,384))*env(.032,.246,.059,.054)
        v+=.91*drop(.256,.165,94)+.85*strike(.268,185,.057)+.85*strike(.347,313,.041)
    else:v=strike(.001,463,.023)+.821*drop(.038,.096,186)+.55*strike(.101,1102,.014)
    # A short early reflection, conservative headroom. Mechanical one-shots
    # never require a constantly running ambience.
    delay=int((.014+.005*s)*RATE)
    v[delay:]+=.13*v[:-delay].copy()
    v=np.tanh(v*1.21)*env(0,duration,.001,.012)
    v-=np.mean(v)
    goal=.130 if name in ('rail_shot','watch_alarm','watch_answer','jet_valve','burst') else .093
    v*=min(.84/np.max(np.abs(v)),goal/np.std(v))
    return np.int16(v*32767).tobytes()

def build():
    codec=os.environ.get('FROST_FFMPEG','ffmpeg')
    import nii_cues
    for i,series in enumerate(STYLES):
        for name,(seconds,radius,ru,en) in BANK.items():
            fn=ART/'sounds/field'/series/(name+'.ogg')
            if '--index' not in sys.argv and ('--street' not in sys.argv or list(BANK).index(name)>=list(BANK).index('watch_answer')):
                fn.parent.mkdir(parents=True,exist_ok=True)
                payload=render(name,i)
                op=sp.run([codec,'-loglevel','error','-y','-f','s16le','-ar',str(RATE),'-ac','1','-i','pipe:0',
                           '-af','aresample=48000','-map_metadata','-1','-c:a','libvorbis','-q:a','5',
                           '-fflags','+bitexact','-flags:a','+bitexact','-f','ogg','pipe:1'],input=payload,capture_output=True,check=True)
                if not fn.exists() or fn.read_bytes()!=op.stdout:fn.write_bytes(op.stdout)
            assert fn.is_file()
    def dump(fn,data):fn.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8',newline='\n')
    # A single manifest owns both recorded effects and the field additions.
    nii_cues.install()
    for lang in ('ru_ru','en_us'):
        path=ART/'lang'/(lang+'.json')
        words=json.loads(path.read_bytes())
        words['subtitles.frostbases.burst_follow']=BANK['burst'][2 if lang=='ru_ru' else 3]
        for key,row in BANK.items():words['subtitles.frostbases.'+key]=row[2 if lang=='ru_ru' else 3]
        dump(path,words)
    print(len(BANK)*3,'mono one-shots linked to',len(nii_cues.manifest()),'total events')
if __name__=='__main__':build()
