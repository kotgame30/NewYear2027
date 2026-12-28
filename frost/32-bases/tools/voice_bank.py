"""Rebuild a local-only studio pack from a mastered base and optional
individual field takes. Never write weapon or hazard event overrides.
Manual auditions and scene-bound/stereo cuts are not random action routes.
"""
import argparse,array,hashlib,json,math,os,re,subprocess,sys,zipfile
from pathlib import Path
INDEX="voice_index/field15.json"
ROUTES="voice_routes/field15.json"
ALARM=("local_scene.alarm_start","local_scene.alarm_reply")
def bounds(opts):
    # Keep the effective settings identical to the client's, including clamps.
    v={}
    for k,lo,hi,d in [('chance',0.,1.,.45),('cooldown',12,12000,80),('offset',0,50,0),
                      ('gain',0.,1.,.55),('reach',2,14,6),('priority',0,3,1),('rotation',0,12000,0)]:
        n=type(d)(opts.get(k,d))
        if not math.isfinite(n): raise ValueError('Некорректное значение '+k)
        v[k]=min(hi,max(lo,n))
    for k in ('first','reply','face','lead'):
        v[k]=bool(opts.get(k,False))
    if opts.get("group"):v["group"]=str(opts["group"])[:80]
    return v
A='assets/frostbases/'
def dump(x):return (json.dumps(x,ensure_ascii=False,indent=2)+'\n').encode()
def jaw(samples):
    """20 amplitudes per second, mono 48 kHz. Small enough to keep beside the take.
    The client never opens a file or reads the microphone or output device."""
    power=[math.sqrt(sum(i*i for i in samples[j:j+2400])/2400)
           for j in range(0,min(len(samples),480000),2400)]
    if not power:return ''
    # Relative to the active part of the recording. Gate the floor, leave
    # gaps for pauses, and compress the vowels so syllables remain visible.
    ref=max(1.,sorted(power)[math.ceil(.92*len(power))-1])
    return ''.join(str(round(9*min(1.,max(0.,(x/ref-.085)/.915))**.61)) for x in power)

def one(path,ffmpeg,*,shout=False,motion=None):
    # Direct argv, no remote protocols, no output outside the new ZIP.
    flags=['-hide_banner','-v','error','-nostdin','-protocol_whitelist','file,pipe','-i',str(path.resolve()),'-vn','-sn','-dn','-map','0:a:0','-ac','1','-ar','48000']
    pcm=subprocess.run([ffmpeg,*flags,'-t','10.1','-f','s16le','pipe:1'],check=True,capture_output=True,timeout=20).stdout
    if not 9600<=len(pcm)<=960000:raise ValueError(f'Нужна запись от 0,1 до 10 секунд — {path.name}')
    # Preserve the person's take. Gentle constant gain, peak guard, no AI.
    samples=array.array('h',pcm)
    if sys.byteorder!='little':samples.byteswap()
    if motion is not None:motion.append(jaw(samples))
    peak=max(abs(i) for i in samples)
    if peak<120:raise ValueError('Тихий или пустой файл '+path.name)
    # The raw user clip and its trimmed packaged counterpart must sit
    # at the same level. Quiet leading pauses must not amplify a shout.
    # Measure strong 40 ms windows, target -27 dBFS (-22.5 behind a gun).
    frames=[math.sqrt(sum(i*i for i in samples[j:j+1920])/1920)
            for j in range(0,len(samples)-1919,1920)]
    frames.sort()
    active=frames[math.ceil(.95*len(frames))-1]
    gain=min(27500/peak,(2457 if shout else 1464)/max(1,active),6.)
    return subprocess.run([ffmpeg,'-loglevel','error','-f','s16le','-ac','1','-ar','48000','-i','pipe:0',
       '-map_metadata','-1','-af','volume='+str(gain),'-c:a','libvorbis','-q:a','5','-fflags','+bitexact',
       '-flags:a','+bitexact','-f','ogg','pipe:1'],input=pcm,capture_output=True,timeout=20,check=True).stdout

def seconds(blob):
    # Complete, single-stream Ogg Vorbis. Never interpret a loop length as
    # a limit on the second part of a spoken, one-shot call.
    head=blob[:64].find(b'\x01vorbis')
    if head<0 or blob[head+11]!=1:raise ValueError("Нужна запись рупора в моно")
    rate=int.from_bytes(blob[head+12:head+16],"little")
    i=0;serial=None
    while i<len(blob):
        page=blob[i:i+27]
        if len(page)!=27 or page[:4]!=b'OggS' or page[4]!=0:raise ValueError("Повреждён OGG")
        if serial is None:serial=page[14:18]
        if serial!=page[14:18]:raise ValueError("Несколько потоков в записи")
        skip=27+page[26]
        i+=skip+sum(blob[i+27:i+skip])
    if i!=len(blob) or not page[5]&4 or rate<8000:raise ValueError("Оборванный сигнал")
    return int.from_bytes(page[6:14],"little")/rate

def verify(parts):
    events=json.loads(parts[A+'sounds.json'])
    for k in events:
        if not re.fullmatch(r'(voice|local_scene)\.[a-z_0-9]+',k):
            raise ValueError("Личные реплики не могут подменять звуки устройств")
    for entry in events.values():
        for sample in entry['sounds']:
            ns,_,path=sample["name"].partition(':')
            if ns!="frostbases" or not re.fullmatch(r'(voice|local_scene)/[a-z_0-9]+',path) or A+'sounds/'+path+'.ogg' not in parts:
                raise ValueError("Нет записи в личном наборе")
    for k in (ROUTES,INDEX):
        for row in json.loads(parts[A+k]).values():
            if any(t["event"] not in events or t["event"] in ALARM and k==ROUTES for t in row["takes"]):
                raise ValueError("Недопустимый дубль для события")
    result=[]
    for key in ALARM:
        pool=events[key]["sounds"]
        if len(pool)!=1:raise ValueError("Тревога требует двух независимых записей")
        cue=pool[0]
        if cue.get("stream") or cue.get("pitch",1)!=1 or cue['attenuation_distance']!=32:
            raise ValueError("Изменены скорость или радиус рупора")
        path=A+'sounds/'+cue['name'].partition(':')[2]+'.ogg'
        result.append(seconds(parts[path]))
    if abs(result[0]-5.036)>.06 or abs(result[1]-6.167)>.06:raise ValueError("Проверь обе части сигнала")
    return result

def build(src,room,out,ffmpeg,russian=False):
    if src.resolve()==out.resolve():raise ValueError("Нужна отдельная копия")
    if not room.exists():room.mkdir(parents=True)
    spec=room/'actions.json'
    with zipfile.ZipFile(src) as z:
        parts={name:z.read(name) for name in z.namelist() if not name.endswith('/')}
    verify(parts)
    data=json.loads(parts[A+"sounds.json"])
    primary=json.loads(parts[A+ROUTES])
    shelf=json.loads(parts[A+INDEX])
    if not spec.exists():
        spec.write_bytes(dump({key:{**{k:v for k,v in row.items() if k!='takes'},
            "includeStock":True,"enabled":True} for key,row in primary.items()}))
    table=json.loads(spec.read_text('utf-8-sig'))
    if len(table)>512:raise ValueError("Слишком много привязок")
    routes={};new=0
    for key,base in primary.items():
        if not re.fullmatch('[a-z_]+/[a-z_]+/[a-z_0-9.]+',key):raise ValueError('Неизвестный путь '+key)
        label=shelf[key]["label"]
        folder=room/(label if russian else key)
        if room.resolve() not in folder.resolve().parents or folder.is_symlink():raise ValueError("Недопустимая папка")
        folder.mkdir(parents=True,exist_ok=True)
        settings={**base,**table.get(key,{})}
        opts=bounds(settings)
        item=dict(opts,label=label,enabled=bool(settings.get("enabled",True)),takes=[])
        original=shelf[key]
        shelf[key]=item
        if not item["enabled"]:continue
        samples=[]
        weights=settings.get("weights",{})
        for file in sorted(folder.iterdir()):
            if file.is_symlink() or not file.is_file() or file.suffix.lower() not in ('.wav','.mp3','.ogg','.flac','.m4a'):continue
            if len(samples)>=60:raise ValueError("Слишком много дублей")
            shout=key.endswith('/ratchet/burst')
            motion=[]
            audio=one(file,ffmpeg,shout=shout,motion=motion)
            digest=hashlib.sha256(audio).hexdigest()[:20]
            # A take may be shared by two actions with different ranges.
            # Share the audio, never the event or the caption.
            slot='voice.u'+digest+'_'+hashlib.sha256(key.encode()).hexdigest()[:12]
            dest='voice/u'+digest
            parts[A+'sounds/'+dest+'.ogg']=audio
            data[slot]=dict(replace=True,subtitle='subtitles.frostbases.voice_cry' if shout else 'subtitles.frostbases.voice',
                            sounds=[dict(name='frostbases:'+dest,attenuation_distance=max(opts["reach"],19 if shout else 9),volume=1.)])
            weight=max(1,min(100,int(weights.get(file.name,1))))
            if any(row['event']==slot for row in samples):continue
            samples.append(dict(event=slot,weight=weight,jaw=motion[0]))
            item['takes'].append(dict(event=slot,weight=weight,name=file.stem[:72]))
            new+=1
        if settings.get("includeStock",True):
            samples.extend(base["takes"])
            item["takes"].extend(original["takes"])
        if not samples:continue
        if len(samples)>64:raise ValueError("Слишком много дублей для "+label)
        routes[key]=dict(opts,takes=samples)
    parts[A+INDEX]=dump(shelf)
    parts[A+ROUTES]=dump(routes)
    parts[A+'sounds.json']=dump(data)
    verify(parts)
    out.parent.mkdir(parents=True,exist_ok=True)
    tmp=out.with_suffix('.'+str(os.getpid())+'.tmp')
    with zipfile.ZipFile(tmp,'w') as z:
        for path,body in sorted(parts.items()):
            item=zipfile.ZipInfo(path,(2026,12,27,0,0,0));item.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(item,body)
    with zipfile.ZipFile(tmp) as z:
        if z.testzip():raise ValueError("Ошибка упаковки")
        lengths=verify({name:z.read(name) for name in z.namelist()})
    try:os.replace(tmp,out)
    except PermissionError:
        print('Набор занят. Закрой игру и снова запусти обновление. Старый файл остался на месте.',file=sys.stderr)
        tmp.unlink(missing_ok=True)
        raise
    print('Готово.',len(routes),'действий с репликами,',new,'новых записей.')
    print('Рупор · %.3f + %.3f с'%tuple(lengths), '· SHA-256',hashlib.sha256(out.read_bytes()).hexdigest())
if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('--base',type=Path,required=True)
    args.add_argument('--clips',type=Path,required=True)
    args.add_argument('--out',type=Path,required=True)
    args.add_argument('--ffmpeg',default='ffmpeg')
    args.add_argument('--russian',action='store_true',help='Use the Russian folder names shown in F6')
    a=args.parse_args()
    build(a.base,a.clips,a.out,a.ffmpeg,a.russian)
