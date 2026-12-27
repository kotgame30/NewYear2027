"""Supplementary Foley for the D03 short film only. No microphone or system capture.
Air, footfalls and armour contacts are synthesized here. Do not copy to game assets.
"""
import re,math
import numpy as np
from pathlib import Path as P

def contact_log(folder):
    log=(P(folder)/'run.log').read_text('utf8',errors='replace')
    stamps=[(int(f),int(t)) for f,t in re.findall(r'^D03 VIDEO frame=(\d+) scene=\S+ age=\d+ time=(\d+)$',log,re.M)]
    events=[]
    before=None
    pending=[]
    def anchor(t):
        nonlocal before
        # Damage traces are ordered by server dispatch. Bound an unclocked line by
        # its neighbouring ticks. Omit ambiguous events rather than invent a time.
        for key in pending:
            if before is None or t-before>5 or before-t>1:continue
            u=(before+t+1)//2
            f,s=min(stamps,key=lambda pair:abs(pair[1]-u))
            events.append((f+u-s,key))
        pending.clear()
        before=t
    for line in log.splitlines():
        if line.startswith('NOCTURNE damaged '):pending.append('blade')
        elif line.startswith('D03 SHIELD '):pending.append('shield')
        elif line.startswith('D03 HURT '):
            v=int(re.search(r'tick=(\d+)',line).group(1))
            anchor(v)
            if 'src=fwnocturne:' in line:pending.append('hit')
        elif line.startswith('NOCTURNE '):
            m=re.search(r' t=(\d+)',line)
            if m:anchor(int(m.group(1)))
    return events

def mix_room(mix,clips,films,rate,fps):
    rng=np.random.default_rng(358373)
    dt=rate//fps
    def noise(n,f,width):
        # Frequency-shaped noise. A distinct random realization for every event.
        bins=np.fft.rfftfreq(n,1/rate)
        envelope=np.exp(-.5*((bins-f)/width)**2)*np.minimum(1,bins/55)
        a=np.fft.irfft(np.fft.rfft(rng.normal(size=n))*envelope,n)
        return a/(np.std(a)+1e-8)
    def insert(offset,kind,level,pan):
        at=round(offset*dt)
        n=min(int(rate*.67),mix.length-at)
        if at<0 or n<100:return
        t=np.arange(n)/rate
        wave=np.zeros_like(t)
        def rub(pos,mid,width,attack,decay,gain):
            u=np.clip(t-pos,0,None)
            wave[:]+=gain*(1-np.exp(-u/attack))*np.exp(-u/decay)*noise(n,mid,width)
        def ring(pos,f,decay,level,slide):
            u=np.clip(t-pos,0,None)
            wave[:]+=level*np.sin(2*np.pi*f*(u+.012*slide*(1-np.exp(-u/.012))))*(1-np.exp(-u/.0007))*np.exp(-u/decay)
        d=rng.uniform(.91,1.08)
        if kind in ('step','soft'):
            rub(0,164,92,.003,.051,.23)
            rub(.01,2800,1600,.0013,.025,.075)
            rub(.039,636*d,370,.004,.046,.039)
            ring(.003,83*d,.036,.32,.52)
            if kind=='soft':rub(.024,1510,1130,.011,.094,.045)
            rub(.086,398,311,.003,.03,.075)
        elif kind=='shield':
            rub(0,2250,1310,.0003,.028,.12)
            rub(0,209,82,.002,.075,.22)
            ring(0,116*d,.079,.39,.87)
            for ratio in [1,1.773,2.553]:ring(.008,530*d*ratio,.22/ratio,.084/ratio,.10)
            rub(.031,760,410,.004,.062,.15)
        else:
            rub(0,195,73,.0004,.051,.23)
            rub(0,1910,1331,.001,.025,.14)
            ring(.003,104*d,.067,.5,.85)
            if kind=='blade':
                ring(.007,728*d,.102,.069,.36)
                rub(.012,3370,1850,.001,.037,.06)
                rub(.045,890,245,.008,.063,.078)
                ring(.046,1649*d,.14,.037,-.06)
            else:rub(.021,574,426,.007,.08,.096)
        wave*=level*min(1,.83/(np.max(np.abs(wave))+1e-4))
        for c,sign in enumerate([-1,1]):mix.master[at:at+n,c]+=wave*math.sqrt(1+pan*sign)
        mix.events.append([int(round(offset)),kind,round(level,3),1,'post'])
    contacts={name:contact_log(f.src) for name,f in films.items() if not f.tour}
    for clip in clips:
        start,offset,count=clip['start'],clip['offset'],clip['frames']
        for moment,kind in contacts.get(clip['take'],[]):
            if start<=moment<start+count:
                peak={'shield':.51,'blade':.272,'hit':.295}[kind]
                insert(offset+moment-start,kind,peak*rng.uniform(.79,1.06),rng.uniform(-.26,.26))
        # Non-diegetic edit cues only on selected visible steps, never idle tour shots.
        steps=[f for f in clip.get('steps',()) if f<count]
        assert not steps or clip['take'] in contacts
        for i,t in enumerate(steps):
            insert(offset+t,'soft' if clip['scene']=='stairs' else 'step',.14*rng.uniform(.81,1.04),.13*(-1)**i)
    # Early wall returns are unpitched. No score, percussion loop or melodic source.
    dry=mix.master.copy()
    for i,delay in enumerate([.033,.048,.067,.098,.124,.147,.233,.275,.342,.413,.567,.723]):
        s=int(delay*rate)
        gain=(.073 if i!=1 else .059)*np.exp(-delay/.235)
        mix.master[s:]+=dry[:-s,::(-1 if i%2 else 1)]*gain
    del dry
    # Stereo space in sections of eight seconds with a two-second equal-power overlap.
    # Increase the low steam noise around the boiler, and the diffuse air up at the dome.
    furnace=next(c['offset'] for c in clips if c['scene'] in ('lampTrue','lampGallery'))*dt
    end=next(c['offset'] for c in clips if c['scene']=='gate' and films[c['take']].tour)*dt
    step=rate*6
    m=rate*8
    for start in range(-step,mix.length,step):
        left=max(0,start)
        right=min(start+m,mix.length)
        if right<=left:continue
        pos=np.arange(left,right)
        local=pos-start
        blend=np.sin(np.clip(np.minimum(local,m-local)/(rate*2),0,1)*np.pi/2)
        hot=np.clip(np.minimum(pos-furnace,end-pos)/(rate*.9),0,1)
        low=noise(m,rng.uniform(121,188),71)[local]
        low*=.83+.19*np.sin(local/rate*rng.uniform(.46,.93)+rng.normal())
        for c in (0,1):
            high=noise(m,rng.uniform(810,1120),518)[local]
            mid=noise(m,rng.uniform(288,462),151)[local]
            wind=(.0032+hot*.0020)*low+(.00155+hot*.0006)*mid+(.00083+hot*.00032)*high
            mix.master[left:right,c]+=wind*blend
    mix.events.sort(key=lambda e:e[0])
