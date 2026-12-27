"""Summarise measured cases only. All user data and raw captures stay outside git."""
from lab import *
import collections, math, statistics as stats
from kit import inspect,sha
from arsenal import CONTROLS, BAL, AMMO, RECIPES, HEADS
CV='srv-combined-verify/'
UV='ui-combined-puzzle/'
TRACK=set()
LOGS={}
GUNS=list(BAL)
def load(ref):
    folder,key=ref.split('/')
    file=allowed(QA/folder/(key+'.ndjson'))
    text=file.with_suffix('.log').read_text('utf8','replace')
    must('P01 END '+key in text and 'P01 FAIL' not in text and 'All dimensions are saved' in text and
        '/FATAL' not in text,'Incomplete: '+ref)
    TRACK.add(ref)
    LOGS[ref]=text.count('/ERROR')
    return [json.loads(line)for line in file.read_text('utf8').splitlines() if line.strip()]
def select(rows,test,**criteria):
    return [r for r in rows if r['test']==test and all(r.get(k)==v for k,v in criteria.items())]
def one(rows,test,**criteria):
    x=select(rows,test,**criteria)
    must(len(x)==1,'Expected single '+test+' '+str(criteria))
    return x[0]
def ok(value,reason):
    must(bool(value),reason)
def near(a,b):
    return abs(a-b)<.002

def controls():
    runs={
        'stock':['srv-stock/stock-base','srv-stock/stock-again','ui-stock/client-stock'],
        'tuned':['srv-tuned/swords-base','srv-tuned/swords-again','ui-tuned/client-swords'],
        'firearms':['srv-firearms/first-tacz','srv-firearms/mods-ranged','ui-firearms/client-tacz'],
        'combined':[CV+'all-current',CV+'mods-current','ui-combined-verify/poster-one'],
        'namesOnlyAB':['srv-namesOnlyAB/names-base','srv-namesOnlyAB/names-again','ui-namesOnlyAB/names-hider']
    }
    out={}
    options={'tacz','bettercombat','playeranimator','cloth_config','keepitsecret'}
    modids=dict(zip(['HJZB6bmA','PJjgzyOy','VhIOvcXP','hKRoaPL6','ynVt8gti'],['playeranimator','keepitsecret','bettercombat','cloth_config','tacz']))
    for k,jobs in runs.items():
        mods={modids[pin] for pin in LOCK['compare'][k]}
        first,restart,client=[load(j)for j in jobs]
        for r in (first,restart):
            env=one(r,'env');actual=set(env['modules'])
            ok(actual.intersection(options)==mods and env['active'] and len(env['caps'])==16,k+' loadout')
            ok(not actual.intersection({'ars_nouveau','curios','simplyswords','securitycraft','betterbrewing'}),'Wrong trial')
            ok({'create','frostbases','snowroot','fwnocturne','frostlynx','frosttheatre'}<=actual,'Missing original mod')
        active=one(client,'authoritative')
        ok(active['ranks']==[1]*16 and active['active'],k+' atlas')
        out[k]=dict(mods=27+len(mods),addons=sorted(mods),ranks=16)
    return out

def transfer():
    copies=[]
    for ref in ('srv-stock-memory/bridge-before','srv-combined-memory/bridge-up','srv-combined-memory/bridge-back'):
        rows=load(ref)
        copies.append([one(rows,'handover'),one(rows,'inventorySave')])
    ok(copies[0]==copies[1]==copies[2],'Save comparison')
    h,b=copies[0]
    ok(h['before']==h['after']==1 and len(h['ranks'])==16 and h['private'] and h['marker'] and
        b['holder']==0 and b['other']==-1 and b['shield'] and b['iron']==18 and b['wear']==213 and b['bread']==7,'Restored inventory')
    return dict(stages=3,ranks=16,points=h['after'],spent=h['spent'],receipts=h['receipts'],tiles=b['tiles'],wear=b['wear'])

def skills():
    vanilla=load('srv-combined/combination-raw')
    r=load(CV+'all-current')
    owner=one(r,'owner');fake=one(r,'create');base=one(vanilla,'owner')
    ok(base['levels']==base['machine'] and owner['levels']==base['levels'] and all(owner['levels'])
       and owner['machine']==[0]*16 and fake['machineBonus']==fake['machineXp']==0 and
       not fake['active'] and fake['ownerBonus']==30 and fake['ownerId'],'Create ranks')
    ok(one(r,'quests')['granted']==one(r,'quests')['expected']==8 and one(r,'quests')['duplicates']==0,'Quests')
    ok(one(r,'backpack')['saved'] and not one(r,'backpack')['nestedUse'],'Backpack')
    ok({x['item']for x in select(r,'brew',valid=True)}=={'minecraft:sugar','minecraft:blaze_powder'}
       and not one(r,'brew',item='minecraft:amethyst_shard')['valid'],'Brewing')
    ok(not one(r,'alchemy')['invisibleAfterMilk'],'Milk')
    registry=one(r,'registry')
    ok(registry['recipes']['frostbases']==91 and registry['recipes']['create']>1500,'Registry')
    ok(one(r,'defense',block='frostbases:battery')['fe'] and one(r,'defense',block='frostbases:generator')['fe'],'FE')
    ok(one(r,'bulletIntercept')['targetCredits']==0 and one(r,'bulletIntercept')['other']>0,'Intercept')
    for kind in ['cancel','denied','shield','empty','miss','wall']:
        ok(not one(r,'confirm',kind=kind)['credits'],'Hit filter '+kind)
    ok(one(r,'reload',phase='during')['result']=='IS_RELOADING','Reload lock')
    dual=select(r,'dual')
    ok([(x['mainDurability'],x['offDurability'])for x in dual]==[(1,0),(1,1),(2,1),(2,2)] and
        [x['ally']for x in dual]==[1,1,0,0] and [x['target']for x in dual]==[7,6,7,6],'Dual')
    ok(one(r,'direct')['ally']==7,'Direct hit pact')
    a=select(load('srv-tuned/blade-two'),'steel')
    b=select(load(CV+'blade-checked'),'steel')
    ok(len(a)==len(b)==18,'Steel sample')
    for x,y in zip(a,b):
        ok(all(x[k]==y[k]for k in ('d','off','style','blocked','damage','main','left')),'Steel drift')
        expected=0 if x['d']>=5 or x['style']=='front' else 6 if x['off'] else 7
        ok(x['damage']==expected and x['main']+x['left']==int(expected!=0),'Steel range')
    exp=select(load(CV+'finishes-current'),'deathXp')
    old=select(load('srv-combined/finishes-raw'),'deathXp')
    ok(len(exp)==len(old)==36,'Experience count')
    for x in exp:
        plus=x['ranked'] and x['case']!='fall' and x['reason']=='COMMAND'
        ok(x['events']==1 and x['orbs']==x['drop']==x['original']+int(plus),'Experience '+x['case'])
    actors=load(CV+'mods-current');monsters=select(actors,'actor')
    ok(len(monsters)>=200 and all(x['seed0']==0 and x['other']==10 for x in monsters),'Actor leakage')
    ok(not any(x['credited']for x in monsters if 'ice_reflection' in x['key']),'Reflection')
    ok(one(actors,'folio')['afterTake']==40 and one(actors,'folio')['afterGive']==-1 and
        one(actors,'camp')['pitched'] and one(actors,'camp')['sameBook'],'Atlas & camp')
    return dict(swing=[x['target']for x in dual],sweep=[x['ally']for x in dual],steel=len(a),
        exp=len(exp),erasedFalseBonuses=sum(x['drop']>y['drop']for x,y in zip(old,exp)),
        addedBonuses=sum(x['drop']<y['drop']for x,y in zip(old,exp)),actors=len(monsters),
        added=sum(x['added']for x in monsters),withHit=sum(x['hit']for x in monsters),
        battery=bool(one(r,'defense',block='frostbases:battery')['fe']),recipes=registry['recipes'])


def shots():
    sampleRuns=[select(load(ref),'range')for ref in ('srv-combined/long-r3',CV+'long-checked')]
    ok(all(len(x)==138 for x in sampleRuns),'Bench sample')
    rows=sum(sampleRuns,[])
    motion=select(load('srv-combined/motion-one'),'range')
    ok(len(motion)==162 and all(x['result']=='SUCCESS' for x in motion),'Moving shooter')
    close=select(load('srv-combined/approach-b'),'approach')+select(load(CV+'approach-checked'),'approach')
    prior=select(load('srv-combined-fix/approach-a'),'approach')
    ok(len(close)==2*len(prior)==136,'Closing sample')
    ok(all(x['shots']==x['ammo'] for x in close),'Ammo accounting')
    table={}
    for g in GUNS:
        def series(mode):
            return [x for x in rows if x['gun']==g and x['mode']==mode]
        def stat(mode,d):
            test=[x for x in series(mode)if x['d']==d]
            ok(len(test)==8 and all(x['initial']==x['left']+1 and x['shots'] and x['result']=='SUCCESS'for x in test),'Range '+g)
            vals=[x['sum']for x in test]
            return dict(mean=round(stats.mean(vals),3),maximum=round(max(vals),3),minimum=round(min(vals),3),
                        contact=sum(x['positive']for x in test),projectiles=sum(x['spawn']for x in test))
        by={m:{str(d):stat(m,d)for d in [3,10,25]}for m in ['body','head','iron']}
        hit=by['body']['3']['mean']
        ok(near(hit,BAL[g]['damage'][0][1]) and by['head']['3']['maximum']<=1.25*hit+.001,'Body and head '+g)
        if g=='m870':
            ok(by['body']['10']['maximum']<=5 and all(x['spawn']==9 and x['creditedShots']<=1 for x in series('body')),'Pump')
        for mode in ('shield','wall','cancel','miss','deny'):
            for v in series(mode):
                ok(v['sum']==v['creditedShots']==0 and v['left']==v['initial']-int(mode!='cancel'),g+' '+mode)
        ok(all(near(v['sum'],hit) for v in series('back')),'Back of shield '+g)
        for pace in series('pace'):
            ok(pace['lethal']>=20 and pace['sum']>=19.999 and pace['creditedShots']==len(pace['shots']),'Pace '+g)
        pace=min(series('pace'),key=lambda v:v['lethal'])
        move={}
        for stance in ['AIM','STAND','MOVE']:
            sample=[t for t in motion if t['gun']==g and t['spread']==stance]
            ok(len(sample)==18 and all((abs(t['vx'])>.05)==(stance=='MOVE') for t in sample),'Stance '+stance)
            move[stance]=[sum(t['d']==d and t['sum']>0 for t in sample) for d in [3,10,25]]
        approach={}
        for mode in ['p01','open','walk','cover','shield','diamond','iron','late']:
            sample=[v for v in close if v['gun']==g and v['mode']==mode]
            if not sample:continue
            if mode in ('shield','cover'):
                ok(all(not any(t<13 for t in v['contacts']) for v in sample),'Early hit through shield or cover')
            approach[mode]=dict(n=len(sample),died=sum(v['death']>=0 for v in sample),counter=sum(v['counter']>0 for v in sample),
                remaining=round(stats.mean(v['hp'] for v in sample),2),shots=round(stats.mean(v['shots'] for v in sample),2))
        ok(approach['open']['died']==0 and approach['open']['counter']==16,'Melee response '+g)
        table[g]=dict(rpm=BAL[g]['rpm'],damage=by,diamond=round(stats.mean(s['sum']for s in series('diamond')),3),partial=[round(s['sum'],3) for s in series('partial')],
           paceSamples=[s['lethal'] for s in series('pace')],
           pace=pace['lethal'],elapsedMs=pace['ms'],intervals=[b-a for a,b in zip(pace['shots'],pace['shots'][1:])],
           shots=len(pace['shots']),distance=approach,accuracy=move)
    old=sum(x['mode']=='open' and x['gun']=='sks_tactical' and x['death']>=0 for x in prior)
    ok(old==8 and table['glock_17']['distance']['p01']['died']==0,'Old/new cadence')
    solo=select(load(CV+'approach-solo'),'approach')
    openRun=[x for x in solo if x['mode']=='open']
    ok(len(solo)==68 and len(openRun)==24 and all(s['counter']>0 and s['death']==-1 for s in openRun),'Solo repeat')
    lag={}
    for ref in ('approach-checked','approach-solo'):
        t=(QA/(CV+ref+'.log')).read_text('utf8','ignore')
        lag[ref]=[int(x)for x in re.findall(r'Running (\d+)ms or \d+ ticks behind',t)]
    ok(not lag['approach-solo'],'Solo run lost ticks')
    return dict(models=table,range=len(rows),accuracy=len(motion),approaches=len(close),oldSKS=old,
                solo=len(solo),soloResponses=len(openRun),stallMs=lag)
def salvo():
    records=load(CV+'salvo-current')
    pairs=select(records,'salvo')
    ok(len(pairs)==11,'Salvo count')
    for s in pairs:
        ok(s['result']==['SUCCESS','SUCCESS'] and len(set(s['ticks']))==1 and not s['unbound'],'Salvo shots')
        ok(s['distinct']=={'one':2,'two':2,'split':4,'veto':1,'miss':0}[s['case']],'Salvo count '+s['case'])
        ok(near(s['health'],s['actual']),'Salvo HP')
    xp=select(records,'liveXp')
    ok(len(xp)==20 and len({(x['route'],x['ranked'],x['reason']) for x in xp})==20,'XP cases')
    for x in xp:
        amount=5+int(x['reason']=='COMMAND' and x['ranked'])
        ok(x['dead'] and x['events']==1 and x['orbs']==x['drop']==amount and not x['points'],'XP '+x['route'])
    p=next(x for x in pairs if x['case']=='one' and x['guns']==['m870','m870'])
    return dict(pairs=len(pairs),xp=len(xp),pellets=p['projectiles'],credits=p['distinct'])
def safe():
    glass=('glass','tinted','pane')
    before=select(load('srv-firearms/glass-control'),'shelter')
    after=select(load(CV+'cover-current'),'shelter')
    armour=load(CV+'fort-checked')
    fort=select(armour,'shelter')
    ok(sum(v['lost'] for v in before if v['mode'] in glass)==9,'Glass baseline')
    ok(len(after)==30 and len(fort)==15 and not any(v['lost']for v in after+fort),'Barricades')
    for x in after+fort:
        ok((x['hp']>0)==(x['mode']=='enemy'),'Unexpected damage '+x['mode'])
        if x['mode'] in ['swap','retired']:
            ok(x['spawn']==x['fire']==0 and x['ammo']==3,'Unfired residue')
        else:
            ok(x['outcome']=='SUCCESS' and x['fire']==1,'Genuine shot')
    ok(all(x['kept'] and not x['salvage']for x in select(armour,'handOff')),'Retired transfer')
    ok(all(x['mode']=='retired' or x['wall'].startswith('Block{frostbases:') for x in fort),'FrostBases')
    return dict(before=9,after=0,passedBefore=round(max(x['hp']for x in before if x['mode']in glass),3),
                covers=18,fort=12,retired=3)
def craft():
    rows=load(CV+'tables-final');cat=one(rows,'catalog')
    ok(cat==one(load(CV+'recipe-current'),'catalog'),'Bench list after restart')
    ok(not cat['powder'] and not cat['attachmentBench'] and cat['gunBench'] and cat['ammoBench'],'Bench filters')
    ok(set(cat['recipes'])=={'tacz:'+g for g in RECIPES} and set(cat['guns'])=={'tacz:'+g for g in GUNS}
       and set(cat['ammo'])=={'tacz:'+a for a in AMMO} and cat['parts']==['tacz:oem_stock_heavy'],'Whitelist')
    trials=select(rows,'workbench');ok(len(trials)==30,'Bench use count')
    ok(all(bool(x['dropped'])==(x['allowed'] and x['sufficient']) for x in trials),'Bench gate')
    uses={}
    for x in trials:
        if not x['dropped']:continue
        use={s.split(':')[-1]:64-int(s.split('x')[0])for s in x['after'] if not s.startswith('64x')}
        uses[x['key'].split('/')[-1]]=use
    ok(len(uses)==6,'Recipe outputs')
    portions={}
    for x in trials:
        name=x['key'].split('/')[-1]
        ok(x['count']==0 if not x['dropped'] else x['dropped']==['tacz:'+name],'Craft output')
        if x['dropped']:portions[name]=x['count']
    ok(portions=={'12g':18,'762x39':35,'9mm':50,**{g:1 for g in GUNS}},'Amounts')
    baseline=load('srv-stock/supplies-stock')
    ok(len(select(rows,'supply'))==4 and all(s['expected']==s['actual'] and s['count']==1 for s in select(rows,'supply')),'Tool chain')
    ok(one(rows,'supply',expected='minecraft:tnt')==one(baseline,'supply',expected='minecraft:tnt'),'TNT drift')
    sources=[one(r,'creepers') for r in (baseline,rows)]
    ok(all(x['killed']==32 and x['loot'] and x['mobSpawn'] and x['powder']>0 for x in sources),'Survival powder')
    return dict(cases=len(trials),products=uses,portions=portions,powder=[x['powder'] for x in sources])


def client():
    entries=load(UV+'hands-zones')
    ok(one(entries,'zones')['registered']==[s.split(' ')[0]for s in HEADS],'Client critical data')
    ok(len(select(entries,'clientHit'))>4 and sum(x['hp']>0 for x in select(entries,'clientHit'))>=3,'Client target hits')
    info=one(entries,'i18n')
    ok(info['guns']==sorted('tacz:'+g for g in GUNS) and
       all(re.search('[А-Яа-я]',s) for s in info['keys']) and
       'file/FrostWar-Controls-04.1.zip' in info['packs'],'Active translations')
    for test in ('clientFire','clientReload'):
        ok(all(len(select(entries,test,client=flag))==3 for flag in (False,True)),test)
    mags={}
    for g in GUNS:
        def view(suffix=''):
            return one(entries,'handView',stage=g+suffix)
        n=view()['current']
        ok(n=={'glock_17':17,'sks_tactical':10,'m870':5}[g] and view()['spare']==24 and
           view('-ads')['aim']==1 and view('-shot')['current']==n-1 and view('-rest')['current']==n+1 and
           view('-rest')['spare']==22 and view('-unload')['current']==0 and view('-unload')['spare']==n+23,'Magazine '+g)
        mags[g]=n
    last=one(entries,'handView',stage='final')
    ok(last['food']==18 and last['arrows']==14 and not last['using'],'Food, bow & crossbow')
    requirements={'backpack':'BackpackScreen','northern':'AtlasScreen','survey':'FolioScreen',
        'weapons':'GunSmithTableScreen','cartridges':'GunSmithTableScreen','options':'GlobalizedClothConfigScreen'}
    keymap={'reload':'r','unload':'j','melee':'v','interact':'o','open_config':'n'}
    scales=[]
    for test in ('keys-final','small-final'):
        r=load(UV+test)
        keys={x['name']:x for x in one(r,'keys')['entries']}
        expected={'key.tacz.'+k+'.desc':v for k,v in keymap.items()}
        expected.update({'key.travelersbackpack.inventory':'b','qa.press.1':'g','qa.press.2':'y','qa.press.3':'m'})
        for k,b in expected.items():
            ok(keys[k]['binding']=='key.keyboard.'+b and not keys[k]['conflicts'],'Key '+k)
        ok([v['actions'] for v in select(r,'testSlot')]==[[1,0,0],[0,1,0],[0,0,1]],'Test slot events')
        ok(one(r,'mine')['air'] and one(r,'mine')['wear']==1 and
           one(r,'handView',stage='sword-to-gun')['current']==17,'Mining & swap')
        ok(one(r,'openGui',title='swap')['off']==one(r,'openGui',title='unswap')['stack']=='Щит','Off hand')
        for k,cls in requirements.items():
            screen=one(r,'openGui',title=k)
            ok(screen['screen'].endswith('.'+cls),k+' screen')
        scales.append([screen['width'],screen['height']])
    ok(scales==[[680,405],[454,270]],'Screen resolutions')
    names=load('ui-namesOnlyAB/labels-both')
    for case in ('clear','off','on','clear-on'):
        x=one(names,'namesAB',scene=case)
        ok(x['server'] and x['valid'] and x['allied'] and not x['other'] and
           x['wall']==(case in ('off','on')) and x['sight']!=x['wall'] and
           x['mobs']==x['players']==case.endswith('on'),'Label scene '+case)
    for ref in ('turn-final','hands-f5'):
        slides=load(UV+ref)
        for test in ('clientFire','clientReload'):
            ok(all(len(select(slides,test,client=flag))==3 for flag in (False,True)),ref+' '+test)
        for idx,g in enumerate(GUNS):
            def camera(tag):
                return one(slides,'gearView',slot=idx,slug=tag)
            def actor(tag):
                return one(slides,'gearServer',slot=idx,slug=tag)
            for tag in ('ready','aim','recoil','defend','rearm','after'):
                c,a=camera(tag),actor(tag)
                ok(a['survival'] and c['pack'] and c['screen']=='-' and c['tick']==a['tick'] and
                   a['hand']==c['hand']==('minecraft:iron_sword' if tag in ('defend','after') else 'tacz:modern_kinetic_gun') and
                   c['off']==a['off']=='minecraft:shield' and c['shield']==a['shield']==(tag=='defend'),g+' guard '+tag)
                ok(c['view']==('THIRD_PERSON_BACK' if tag in ('rearm','after') else 'THIRD_PERSON_FRONT') and
                   c['ads']==(1 if tag in ('aim','recoil') else 0),g+' camera '+tag)
                ok(a['spare']==24 and a['mag']==mags[g]-(tag not in ('ready','aim')),g+' magazine '+tag)
            ok(actor('ready')['hp']>actor('recoil')['hp']==actor('after')['hp'],g+' target')
        ok(all(camera('slash-'+str(t))['hand']=='minecraft:iron_sword' for t in (28,31,39)),'Swing')
    repeat=load(UV+'view-final')
    for test in ('clientFire','clientReload'):
        ok(all(len(select(repeat,test,client=flag))==3 for flag in (False,True)),'Repeated '+test)
    for g in GUNS:
        for suff in ('','-shot','-rest','-unload'):
            for k in ('current','spare'):
                ok(one(repeat,'handView',stage=g+suff)[k]==one(entries,'handView',stage=g+suff)[k],'Magazine repeat')
    carry=[load(UV+x) for x in ('carry-fill','carry-read-again')]
    def inventory(entries,at):
        result=[]
        for i,g in enumerate(GUNS):
            states=[]
            for side in (True,False):
                a=one(entries,'carry',stage=at,client=side,slot=i)
                ok(a['id']=='tacz:'+g and a['pack'] and a['shield'] and a['blade'] and a['arrows']==14,
                   'Lost loadout after restart')
                states.append([a['loaded'],int(a['chamber']),a['spare']])
            ok(states[0]==states[1] and sum(states[0])>0,'Local state drift')
            result.append(states[0])
        return result
    unloaded=inventory(carry[0],'login')
    loaded=inventory(carry[0],'finish')
    used=inventory(carry[1],'finish')
    ok(loaded==inventory(carry[1],'login'),'Round trip including chamber')
    for i,g in enumerate(GUNS):
        ok(unloaded[i]==[0,0,one(repeat,'handView',stage=g+'-unload')['spare']],'Empty loadout')
        ok(loaded[i][1]==1 and loaded[i][0]>0 and sum(unloaded[i])==sum(loaded[i]),'Chamber after load')
        ok(sum(used[i])==sum(loaded[i])-1 and used[i][2]==loaded[i][2],'Shot after re-entry')
    return dict(magazines=mags,scales=scales,bindings=keymap,gui=list(requirements),shots=3,labels=4,
        reentry=dict(order=GUNS,columns=['magazine','chamber','spare'],unloaded=unloaded,loaded=loaded,afterShot=used),
        transitions=dict(shield=6,interruptedReload=6,inputs=18,fired=6))

def campaign():
    runs=load(CV+'gates-current')
    gate=one(runs,'gates')
    ok(gate['stage']==gate['lynx']==[15] and gate['witch']==[7] and gate['walk']=='ADMITTED' and
       gate['skip']==gate['sealed']==gate['above']=='EXIT' and gate['glass'] and
       not gate['glassGap'] and not gate['glassAir'],'Progress gates')
    actors=select(runs,'protected')
    for g in GUNS:
        sample=[s for s in actors if s['gun']==g]
        ok(len(sample)==6 and all(not x['death'] and not x['drops'] and not x['xp'] and x['owned']
                               and x['spawned']==(9 if g=='m870' else 1) for x in sample),'Damage origin')
        for actor in ('frostlynx:lamplighter','fwnocturne:glazier','frosttheatre:magpie','frostwitchvisual:frost_witch'):
            t=one(runs,'protected',key=actor,gun=g)
            ok(not t['loss'] and not t['removed'] and not t['result'],'Boss hit '+actor)
        ok(one(runs,'protected',key='frostwitchvisual:ice_reflection',gun=g)['removed']
           and one(runs,'protected',key='minecraft:husk',gun=g)['loss']>0,'Clone & control')
    r=load('srv-combined-fix/route-pair')
    used=select(r,'use')
    ok(len(used)==14 and all(x['result'] in ('SUCCESS','CONSUME') for x in used),'Mechanism response')
    ok(all(not x['after'] and 'охран' in str(x['message']) for x in used if x['key']=='light1'),'Stage lock')
    saved=one(r,'savedRoute',stage='leave')['states']
    ok(saved==one(load('srv-combined-fix/route-read-pair'),'savedRoute')['states'] and
       all(saved[k] for k in ('signal','handle','lock1','lock2')),'Server reboot')
    visit=load('ui-combined-gates/visit-use')
    later=load('ui-combined-gates/visit-back')
    for s in (visit,later):
        ok(one(s,'addressBook')['address'] and one(s,'addressBook')['size']==1,'Server list')
    ok(not one(visit,'visit',stage='loaded')['achievement'] and one(visit,'visit',stage='gate')['achievement'],'Threshold')
    camp=one(visit,'visit',stage='camp');back=one(visit,'visit',stage='respawn')
    again=one(later,'visit',stage='loaded')
    ok(again['first'] and again['second'] and all(again[k]==camp[k]==back[k] for k in ('x','y','z','room','achievement','valid','alive'))
       and back['alive'] and back['room']=='16','Respawn & return')
    before=load('ui-combined-campaign/visit-gate')
    ok([x['active']for x in select(before,'postClick')]==[False,False,True,False,True] and
        [x['active']for x in select(visit,'postClick')]==[False,True,True,True,True],'Interaction fix')
    cold=load(UV+'switches-run');hot=load(UV+'switches-hot-two')
    ok(all(x['ok'] and x['input'] and (x['allowed'] or x['entity']=='entity.minecraft.interaction')
           for x in select(cold+hot,'aim')) and
        all(x['left']==3 and x['valid'] for x in select(cold+hot,'postClick')),'Control focus')
    ok([x['active']for x in select(cold,'postClick')]==[False,True,True,True,False,False,True],'Cold sequence')
    raised,opened,repeated=select(hot,'steam')
    ok(raised['time']>0 and not raised['opened'] and opened['opened'] and repeated['opened'] and
       opened['items']==repeated['items']>0,'Heated outcome')
    return dict(protected=12,clones=3,control=3,mechanisms=len(used),room=int(back['room']),
                warmChecks=3,steamItems=opened['items'],clientInteractions=len(select(visit+cold+hot,'postClick')))


def measure():
    views=['ui-stock-campaign/stock-pre','ui-combined-campaign/combined-pre',
           'ui-combined-campaign/combined-post','ui-stock-campaign/stock-post']
    servers=['srv-stock/rate-before','srv-combined-fix/rate-before',
           'srv-combined-fix/rate-after','srv-stock/rate-after']
    def summarise(items):
        data=sorted(t for item in items for t in item['us'])
        ok(len(data)>0 and all(i['n']==len(i['us'])for i in items),'Benchmark size')
        return dict(n=len(data),p50=round(stats.median(data)/1000,3),
            p95=round(data[math.ceil(.95*len(data))-1]/1000,3),peak=round(data[-1]/1000,3),
            over50=sum(t>50000 for t in data),peakHeapSample=max(i['heapUsedMiB']for i in items))
    results={}
    refs=None;meta=None
    for name,pair in [('stock',(0,3)),('combined',(1,2))]:
        parts=collections.defaultdict(list);scenes=collections.defaultdict(list)
        for i in pair:
            r=load(views[i])
            screen=dict(one(r,'viewport'));del screen['packs'],screen['test']
            shots=[tuple(c[k]for k in ('scene','x','y','z','yaw','pitch')) for c in select(r,'camera')]
            if refs is None:refs=shots;meta=screen
            ok(refs==shots and len(shots)==4 and screen==meta and
               all(c['active'] and c['status']=='world' and c['sections']>200 for c in select(r,'camera')),'Camera mismatch')
            ok(len(select(r,'perf'))==8,'Camera record missing')
            for sample in select(r,'perf'):
                parts[sample['side']].append(sample)
                if sample['side']=='frame':scenes[sample['scene']].append(sample)
            server=one(load(servers[i]),'meter')
            ok(not server['clients'] and server['n']>400,'Dedicated probe')
            parts['dedicated'].append(server)
        results[name]={side:summarise(data)for side,data in parts.items()}
        results[name]['scenes']={scene:summarise(data) for scene,data in scenes.items()}
    return dict(viewport=meta,order='ABBA',**results)

def shipping():
    manifest=inspect()
    ok(manifest==json.loads((USE/'checked.json').read_text('utf8')),'Kit drift')
    versions=[]
    for run in ('boot-9','boot-10'):
        event=json.loads((QA/(run+'-ping.json')).read_text('utf8'))
        ok(event['local'] and event['signed'] and event['online']==0 and event['pong'] and
           event['port']==manifest['port'] and event['protocol']==767,'Status check')
        text=(QA/(run+'.log')).read_text('utf8','ignore')
        ok('All dimensions are saved' in text and 'THEATRE CAMPAIGN READY' in text and
           'FROST WALRUS READY' in text and 'SkillCheck' not in text and
           '/ERROR' not in text and '/FATAL' not in text,'Clean shutdown')
        versions.append(event['version'])
    for side in ('Server','Guest'):
        root=USE/side
        for g in GUNS:
            value=json.loads((root/'tacz/tacz_default_gun/data/tacz/data/guns'/(g+'_data.json')).read_text('utf8'))
            x=value['bullet']['extra_damage']
            ok(value['rpm']==BAL[g]['rpm'] and value['allow_attachment_types']==[] and
               x['armor_ignore']==0 and x['head_shot_multiplier']==BAL[g]['head'] and
               [[item['distance'],item['damage']]for item in x['damage_adjust']]==BAL[g]['damage'],'Balance drift')
        settings='\n'.join((root/'config'/f'tacz-{part}.toml').read_text('utf8') for part in ('common','server'))
        ok(re.search(r'(?m)^\s*DefaultPackDebug = true$',(root/'config/tacz-pre.toml').read_text('utf8')),'Custom pack needs persistence')
        import tomllib
        ok(tomllib.loads((root/'config/tacz-server.toml').read_text('utf8'))['misc']['HeadShotAABB']==HEADS,'Missing critical zones')
        for k,b in {'DestroyGlass':False,'IgniteBlock':False,'ServerShootNetworkCheck':True,
               'ServerShootCooldownCheck':True,'EnableCrawl':False,'EnableCrawlWithoutGun':False}.items():
            ok(re.search(r'(?m)^\s*'+k+' = '+str(b).lower()+'$',settings),k)
        bc=(root/'config/bettercombat/server.json5').read_text('utf8')
        for k,b in LOCK['betterCombatTrial'].items():
            ok(re.search('"'+k+r'"\s*:\s*'+str(b).lower(),bc),k)
    controlTags=USE/'Server/Frost1211/datapacks/fw041/data/tacz/tags/block/interact_key/whitelist.json'
    ok(json.loads(controlTags.read_text('utf8'))==dict(replace=False,values=CONTROLS),'Missing delegated key')
    return dict(profile=manifest['profile'],base=manifest['base'],mods=len(manifest['mods']),assets=manifest['sharedAssets'],
        port=manifest['port'],boot=len(versions),version=versions[0],protocol=767,signed=True,players=0)


def baseline():
    old=json.loads((AUDIT/'results.json').read_text('utf8'))['drills']
    rows=[r for k in ('pairs-4-combat','pairs-4-crossfix','pairs-5-combat','pairs-5-crossfix')
          for r in old[k]['outcomes'] if r['kind']=='open']
    ok(len(rows)==8 and all(x['range']==10 and x['healthStart']==20 and x['armor']==0 and x['calls']==3 for x in rows),'P01 baseline')
    lost=sum(1 for x in rows if x['death']>=0)
    ok(lost==7,'P01 result')
    return dict(n=len(rows),died=lost)

def foes():
    raw=load('srv-combined-fix/foe-kit')
    delivered=select(raw,'giveItem')
    ok(len(delivered)==6 and {x['id']for x in delivered}==set(GUNS)|AMMO,'Commands')
    first=select(raw,'foe')
    ok(len(first)==108 and len({(x['key'],x['gun']) for x in first})==108,'Actor comparison')
    ok(all(x['shot']==('fired' if x['gun']=='bow' else 'SUCCESS') for x in first),'Missing projectile')
    control=[x for x in first if x['key'].startswith('frosttheatre:')]
    ok(len(control)==28 and all(not x['loss'] for x in control),'Inactive actor hit')
    eligible=[x for x in first if not x['key'].startswith('frosttheatre:') and x['gun']!='bow']
    ok(len(eligible)==60 and all(x['loss']>0 and x['owned'] and x['fired']==1 for x in eligible),'Active actor sample')
    zones={}
    sample=[load('srv-combined-fix/hitbox-'+s) for s in ('original','tuned','restart')]
    for box in HEADS:
        key=box.split(' ')[0]
        def impact(rows,weapon='glock_17',upper=False):
            return one(rows,'foe',key=key,high=upper,gun=weapon)
        for weapon in ['glock_17','sks_tactical']:
            val=BAL[weapon]['damage'][0][1]
            was=impact(sample[0],weapon)
            ok(not was['custom'] and near(was['loss'],1.25*val) and was['heads']==1,'Original crit')
            for rows in sample[1:]:
                normal=impact(rows,weapon)
                high=impact(rows,weapon,True)
                ok(normal['custom'] and normal['heads']==0 and near(normal['loss'],val) and
                   high['custom'] and near(high['loss'],val if key=='fwnocturne:ink' else 1.25*val),'Adjusted crit '+key)
                ok(impact(rows,'m870')['heads']<impact(rows,'m870')['hits'],'Center pellet spread')
                if key=='fwnocturne:ink':
                    ok(impact(rows,'m870')['heads']==impact(rows,'m870',True)['heads']==0,'Headless pellet')
        zones[key]=dict(before=impact(sample[0])['loss'],body=impact(sample[2])['loss'],top=impact(sample[2],upper=True)['loss'])
    theatre=load(CV+'in-halls')
    cases=select(theatre,'inTheatre')
    ok(len(cases)==len({(x['model'],x['gun']) for x in cases})==24 and
       all(x['inside'] and not x['freeze'] and x['shot'] in ('fired','SUCCESS') for x in cases),'Active theatre')
    hits={g:sum(x['gun']==g and x['loss']>0 and x['owner'] for x in cases)for g in GUNS+['bow']}
    ok(all(hits.values()) and len({x['model']for x in cases if x['gun']!='bow' and x['loss']>0})==6,'Indoor projectile')
    return dict(theatre=hits,first=len(first),active=len(eligible),bows=sum(x['gun']=='bow' and x['loss']>0 for x in first),
        inactive=len(control),zoneCases=sum(len(select(s,'foe'))for s in sample),zones=zones)

def sources():
    base=USE/'Server'; hits=[]
    mods=list((base/'mods').glob('*.jar'))
    for f in mods:
        if f.name==LOCK['bothSides']['ynVt8gti']['file']:continue
        with zipfile.ZipFile(f)as z:
            for n in z.namelist():
                if n.endswith(('.class','.toml','.snbt','.json','.mcfunction','.csv','.tsv','.zs','.js')):
                    data=z.read(n)
                    if any(term in data for term in (b'tacz:',b'com/tacz/',b'com.tacz.')):hits.append(n)
    ok(hits==['assets/weather2/config/tornado-block-grab-list.json'],'Check new external TaCZ reference')
    dp=[f for f in (base/'Frost1211/datapacks').rglob('*') if f.is_file()and f.suffix in('.json','.mcfunction','.js')]
    ok(not any(b'tacz:' in f.read_bytes() for f in dp),'Campaign item data requires review')
    pack=base/'tacz/tacz_default_gun'
    ok(not list(pack.rglob('tacz_loot_injectors/*json')),'Bonus chest rule present')
    store=load(CV+'suppliers')
    merchants=one(store,'trade');displays=select(store,'display')
    ok(merchants['offers']>=200 and not merchants['tacz'],'Unexpected trade')
    ok(len({(r['block'],r['key'])for r in displays})==18 and all(r['same'] and r['count']==1 and
        not r['overwrite'] and r['usable']==(r['key'] in GUNS) for r in displays),'Display changed loadout')
    return dict(jars=len(mods)-1,scriptFiles=len(dp),references=hits,merchants=merchants['merchants'],
                offers=merchants['offers'],display=len(displays))

def package():
    validate()
    result=dict(schema='frostwar.local.04.1.v1',profiles=controls(),progress=transfer(),skills=skills(),baseline=baseline(),foes=foes(),sources=sources(),
        range=shots(),salvo=salvo(),barriers=safe(),craft=craft(),client=client(),routes=campaign(),performance=measure(),
        kit=shipping())
    final=[k for k in sorted(TRACK) if k.startswith((CV,UV,'ui-combined-verify/','srv-combined-fix/hitbox-'))]
    ok(all(LOGS[k]==0 for k in final),'Errors on reviewed combined build')
    def cosmetics(ref):
        text=(QA/(ref+'.log')).read_text('utf8','ignore')
        attempts=text.count('HTTP response code: 402')
        hits=len(re.findall(r'com\.stereowalker\.unionlib\.supporter\.Cosmetics\.lambda\$obtain(?:All)?Cosmetics\$',text))
        ok(attempts==hits,'Unexpected HTTP warning in '+ref)
        return attempts
    result['evidence']=dict(runs=sorted(TRACK),final=final,
        unionlibCosmeticsHTTP402={'stock':cosmetics('ui-stock/client-stock'),'combined':cosmetics(UV+'view-final')},
        stockClientErrorLines=LOGS['ui-stock/client-stock'],stockServerErrorLines=LOGS['srv-stock/stock-base'],
        finalErrorLines=sum(LOGS[k] for k in final))
    where=allowed(ROOT/'results.json')
    where.write_text(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True)+'\n','utf8')
    print(len(TRACK),'instrumented run logs checked,',len(final),'final clean runs + 2 normal starts')

if __name__=='__main__':package()
