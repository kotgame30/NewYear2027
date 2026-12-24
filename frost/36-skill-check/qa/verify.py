"""Verify the frozen observations and collect only anonymous technical measurements.
Any false condition stops the export. An observed incompatibility is not a pass for shipment.
"""
import argparse
import hashlib
import json
import re
from collections import Counter, defaultdict
from pathlib import Path
from integrity import audit, require, HERE, PINS, inventory, check_profile, CREDIT_HASH

CAPS = [3,3,1,3,2,2,3,3,3,1,3,1,3,3,3,3]


def recorded(root, folder, label):
    path = root/folder/label
    log = path.with_suffix('.log').read_text('utf8', errors='replace')
    require('P01 END '+label in log and 'All dimensions are saved' in log
            and 'P01 FAIL' not in log, label+' did not complete')
    lines = path.with_suffix('.ndjson').read_bytes()
    out = defaultdict(list)
    for line in lines.splitlines():
        p = json.loads(line)
        out[p.pop('test')].append(p)
    out['_run'] = {'label':label, 'rows':len(lines.splitlines()),
                   'sha256':hashlib.sha256(lines).hexdigest()}
    out['_run']['issues'] = {
        'recipes':sorted(set(re.findall(r'Parsing error loading recipe ([\w:./-]+)',log))),
        'biomes':sorted(set(re.findall(r"Failed to auto-register a standard texture set for the biome '([\w:.\-]+)'",log))),
        'example':'Object with ID modid:example' in log,
        'anemometer':"Unable to load model: 'forge:item/default' referenced from: weather2:block/anemometer" in log,
    }
    return out


def one(rows, test):
    require(len(rows[test])==1, test+': expected one record')
    return rows[test][0]


def index(rows, test, key):
    r = {t[key]:t for t in rows[test]}
    require(r and len(r)==len(rows[test]), test+' duplicate or missing key')
    return r


def values(rows, test, prop):
    return [t[prop] for t in rows[test]]


def skills(r, settings):
    def check(ok, case):
        require(ok, r['_run']['label']+' / '+case)

    env = one(r,'env')
    check(env['active'] and env['pvp'] and env['caps']==CAPS, 'skill indices')
    saved = one(r,'persistence')
    check(saved['other']==0 and saved['final']==2 and saved['quests']==3 and
          not any(saved[k] for k in ('duplicate','insufficient','cap','invalid')), 'persistence')
    check(saved['prior'] in (0,2) and saved['accepted']==saved['next']==(saved['prior']==0),'rank gating')
    modes = index(r,'mode','mode')
    check({key:t['active'] for key,t in modes.items()} ==
          dict(survival=True,adventure=False,creative=False,spectator=False), 'game mode')
    check(one(r,'border')=={'outside':True,'bonus':0},'border')
    check(one(r,'private')==dict(samePage=False,sameCells=False,sameMarks=False),'atlas privacy')
    check(values(r,'scout','radius')==[52,65,80,100], '0 / survey')
    check(abs(one(r,'winter')['ratio']-.65)<.001 and one(r,'winter')['notice'], '1 / winter')
    check(one(r,'weather')==dict(manager=True,stormSize=250,still=0,approach=1,withRepeat=1,east=True),'2 / storm')
    check(values(r,'protection','amount')==[10,7] and values(r,'protection','control')==[10,10],'3 / fall')
    check(values(r,'protection','shieldTicks')==[100,80],'4 / shield')
    check(values(r,'ranged','charge')==[10,11] and values(r,'ranged','crossbowDraw')==[25,25]
          and values(r,'ranged','consumed')==[1,1] and values(r,'ranged','arrows')==[1,1]
          and values(r,'ranged','bolts')==[1,1] and values(r,'ranged','otherEvent')==[10,10],
          '5 / bow')
    traces = index(r,'trace','action')
    check(all(traces[f'{weapon}-{k}']['loose']==1 for weapon in ['bow','crossbow'] for k in (0,2)),'loose filters')
    wear = one(r,'wear')
    check(wear['plain']==wear['axe']==wear['nullPlayer']==5000
          and all(3900 < wear[k] < 4600 for k in ['pick','shovel','hoe']), '6 / tools')
    check(one(r,'freeze')==dict(gains=100,result=55),'7 / frost')
    check(one(r,'wood')==dict(input=10,log=13,planks=10,wrongTool=10),'8 / wood')
    check(one(r,'food')==dict(plain=32,buffed=26,golden=32,enchanted=32,potion=32)
          and values(r,'protection','breadInCombat')==[32,32],'9 / food')
    check(one(r,'fire')==dict(inFire=200,afterExit=110,afterSecond=110),'10 / fire')
    bc = 'VhIOvcXP' in settings['both']
    tuned = bool(settings.get('config'))
    vanilla = int(not bc or tuned)
    check(values(r,'sweep','ally')==[vanilla,0] and values(r,'sweep','other')==[vanilla,vanilla]
          and values(r,'sweep','primary')==[7,7] and one(r,'direct')['ally']==7,'11 / sweep')
    check(one(r,'smelt')==dict(plain=200,one=155,two=155,blast=100,away=200),'12 / furnace')
    xp = index(r,'xp','reason')
    check(xp['COMMAND']['drop']==12 and all(xp[k]['drop']==10 and xp[k]['tagged']
          for k in ('SPAWNER','TRIAL_SPAWNER')) and all(z['other']==10 for z in xp.values()), '13 / xp')
    check(values(r,'enchant','anvil')==[5,3] and values(r,'enchant','table3')==[3,2]
          and values(r,'enchant','table2')==[2,2], '14 / enchant')
    check(one(r,'luck')==dict(bridge=[0,5,10,15],pointRollHits=4,outOf=100,other=0),'15 / luck')
    robot = one(r,'create')
    on = not settings['guard']
    check(robot['ownerId'] and robot['fake'] and robot['ownerBonus']==30 and robot['active']==on
          and robot['machineBonus']==30*on and robot['axeSpeed']==10+3*on,'deployer')
    if 'owner' in r:
        owner = one(r,'owner')
        check(owner['levels']==CAPS and owner['machine']==(CAPS if on else [0]*16)
              and owner['ownerLuck']==15 and owner['luck']==15*on,'16 ranks on machine')
    check(one(r,'backpack') == dict(size=27,rejected=0,nestedUse=False,saved=True,
          inHand=True,second=0,rank=3,other=0),'backpack')
    check(one(r,'quests')==dict(total=10,paying=6,expected=8,duplicates=0,granted=8),'quest replay')
    check(not one(r,'mining')['cancelled'] and traces['block']['attack']==0,'mining')
    alchemy = one(r,'alchemy')
    check(alchemy['wasInvisible'] and not alchemy['invisibleAfterMilk'] and not alchemy['slowAfterMilk']
          and alchemy['scoutAfterMilk']==100 and abs(alchemy['visibilityBare']-.07)<.001
          and abs(alchemy['visibilityArmored']-.70)<.001,'invisibility and milk')
    brew = index(r,'brew','item')
    addon = 'o8Df6ZVU' in settings['both']
    check(brew['minecraft:amethyst_shard']['effects']==(['minecraft:haste'] if addon else [])
          and brew['minecraft:sugar']['effects']==['minecraft:speed']
          and brew['minecraft:blaze_powder']['effects']==['minecraft:strength']
          and one(r,'levitate')['requiresShell']==addon,'brewing')
    blocks = index(r,'defense','block')
    check(blocks['frostbases:composite']['hardness']==128
          and not blocks['create:mechanical_press']['fe']
          and len(blocks['frostbases:battery']['fe'])==4 and len(blocks['frostbases:generator']['fe'])==2,'systems')
    if 'X9nq0PvS' in settings['both']:
        check(all(blocks['securitycraft:'+k]['hardness']==-1 for k in ['keypad','reinforced_stone']),'security')
    if bc and 'pair' not in r:
        check(values(r,'combo','off')==[False,True,False,True] and values(r,'combo','ally')==[True]*4,'alternating hands')
        check(values(r,'dual','mainDurability')==[1,1,2,2] and values(r,'dual','offDurability')==[0,1,1,2]
              and values(r,'dual','ally')==[vanilla,vanilla,0,0]
              and values(r,'dual','target')==([7,6] if tuned else [6.125,5.25])*2,'dual hit')
        weap = index(r,'weapon','item')
        check(weap['minecraft:diamond_sword']['dual'] and not weap['minecraft:bow']['dual']
              and not weap['minecraft:shield']['dual'],'item profiles')
        if 'nS0Yahr5' in settings['both']:
            check(weap['simplyswords:diamond_rapier']['dual'] and all(weap['simplyswords:'+k]['heavy']
                  and not weap['simplyswords:'+k]['dual'] for k in ['diamond_claymore','diamond_greathammer']),
                  'heavy weapons')
    if 'QdnXYimH' in settings['both'] and 'pair' not in r:
        spells = index(r,'ars','kind')
        check(values(r,'ars','spent')==[20,0,0,105,25,25,25,25,25]
              and values(r,'ars','target')==[5,0,0,0,5,0,0,0,0]
              and values(r,'ars','post')==[1,0,0,0,1,0,1,0,0]
              and spells['control']['effects']==['ars_nouveau:snared']
              and spells['intercept']['other']==5 and spells['veto']['pre']==1
              and spells['intercept']['damaged']==['interceptor']
              and values(r,'ars','damaged')==values(r,'ars','spellTargets'),'magic')
    if 'ynVt8gti' in settings['both'] and 'pair' not in r:
        gun = index(r,'tacz','kind')
        ack = index(r,'confirm','kind')
        positive = {'first','after','body','diamond'}
        check(set(ack)==set(gun) and len(ack)==11 and
              all(n['credits']==int(k in positive) for k,n in ack.items()),'credited hits')
        intercepted = one(r,'bulletIntercept')
        check(intercepted['other']>0 and intercepted['target']==0 and intercepted['targetCredits']==0,
              'interception')
        check(gun['first']['repeat']=='COOL_DOWN' and gun['empty']['result']=='NO_AMMO'
              and gun['cancel']['result']=='FORGE_EVENT_CANCEL'
              and values(r,'reload','loaded')==[0,0,12] and r['reload'][1]['result']=='IS_RELOADING',
              'reload')
        check(all(v['initial']-v['remaining']==int(k not in ('empty','cancel')) for k,v in gun.items())
              and all((v['target']>0)==(k in positive) for k,v in gun.items()),'ammo and target')
        check(gun['body']['target']==7 and abs(gun['diamond']['target']-1.89)<.01
              and all(ack[k]['taCZ']==1 and ack[k]['damageParts']==0 for k in ['shield','denied']),
              'shield and veto')


def interface(r):
    label = r['_run']['label']
    def check(ok, case):
        require(ok, label+' / '+case)
    check(not r.get('extra-input'),'unexpected mouse activity')
    check(one(r,'server')=={'active':True,'atlas':True} and one(r,'atlas')['use']=='SUCCESS'
          and one(r,'screen')['id']=='northatlas.AtlasScreen', 'open atlas')
    state = index(r,'packet','phase')
    check(one(r,'click')['ok'] and values(r,'card','index')==list(range(1,16))
          and all(values(r,'card','ok')), '16 button presses')
    check(state['before']['levels']==[0]*16 and state['before']['points']==64,'seed')
    check(state['accepted']['levels']==[1]+[0]*15 and state['accepted']['points']==63
          and state['accepted']['status']==1,'first buy')
    check(state['repeat']['levels']==state['accepted']['levels']
          and state['repeat']['points']==63 and state['repeat']['status']==2,'stale purchase')
    check([state['page'+str(n)]['points'] for n in range(4)]==[60,56,52,48]
          and state['page3']['levels']==[1]*16,'4 pages')
    check(one(r,'hand')['stick'] and state['no-atlas']['points']==48
          and state['no-atlas']['levels']==[1]*16,'unequipped')
    check(one(r,'authoritative')=={'ranks':[1]*16,'active':True}, 'server confirmation')
    if 'names' in r:
        check(values(r,'names','server')==[True]*4 and
              values(r,'names','players')==values(r,'names','mobs')==[False,False,True,True],'name tags')
    layout = one(r,'layout')
    expected = (454,270,373,83) if label.startswith('compact-') else (680,405,404,104)
    check(tuple(layout[k] for k in ('w','h','width','row'))==expected,'GUI geometry')
    return {**r['_run'],'remaining':state['no-atlas']['points'],'ranks':state['page3']['levels'],
            'repeat':state['repeat']['status'],'serverRanks':'authoritative' in r,
            'keys':len(one(r,'keys')['entries']),'names':r.get('names',[]),
            'scale':[layout['w'],layout['h']],'geometry':[layout['width'],layout['row']]}


def drills(r):
    rows = r['pair']
    require(len(rows)==18, 'Incomplete encounter set')
    for flip in [False,True]:
        by_name = {v['kind']:v for v in rows if v['flip']==flip}
        require(len(by_name)==9 and all(v['healthStart']==20 for v in by_name.values()), 'Invalid mirroring')
        for k in ['open','shield','diamond','cover']:
            require(by_name[k]['shots']==3 and by_name[k]['calls']==3, k+' ammunition')
        for k in ['shield','cover']:
            require(by_name[k]['minimum']==20 and by_name[k]['counter']>0, k+' defense')
        require(by_name['snare']['snared'] and by_name['snare']['close']==-1
                and by_name['milk']['milk']==1 and by_name['milk']['close']>0, 'Control / antidote')
        require(all(by_name[k]['mana']==v for k,v in
                    dict(sorcery=50,snare=110,gap=110,milk=110,hybrid=25).items()), 'mana')
        require(by_name['diamond']['armor']==20 and by_name['diamond']['counter']>0, 'armor')
    return {'run':r['_run'], 'outcomes':rows,'hits':r['pairedHit'],
            'geometry':[v for v in r['next'] if v['kind'] in ('snare','gap') and (v['originInside'] or v['clip'])]}


def key_summary(r):
    by_key = defaultdict(list)
    for k in one(r,'keys')['entries']:
        by_key[k['binding']].append({'action':k['name'],'modifier':k['modifier'],
            'same':k['conflicts'],'active':k['active'],'default':k['default']})
    return dict(by_key)


def handover(root):
    result = []
    rank = [3,1,1,2,1,2,1,2,3,1,1,1,2,3,1,2]
    for i,tag in enumerate(['before','up','guard','restart']):
        data = recorded(root,'bridge','bridge-'+tag)
        v = one(data,'handover')
        require(v['ranks']==rank and v['map']==[6,4,3] and v['marker'] and v['private']
                and v['seen']==v['skillSeen']==3 and v['phase']==[1,2,3] and v['history']==[1],
                'Atlas save regression '+tag)
        require(v['spent']==41 and v['receipts']==(43 if i else 40)
                and v['before']==(4 if i>1 else 1) and v['after']==(4 if i else 1)
                and v['otherBefore']==v['otherAfter']==0, 'Skill save regression '+tag)
        if i:
            require(v['full'] and v['sources']==['theatre','watch','glass'] and v['replays']==[0]*3
                    and v['consumed']==[True]*6 and v['gains']==[int(i==1)]*3, 'Delivery '+tag)
        result.append({**data['_run'],**v})
    return result


def campaign(root,key):
    r = recorded(root,'srv-'+key,'lifecycle-'+key)
    row = one(r,'campaign')
    require(row==dict(balance=2,neighbor=0,buy=True,frozen=True,pauseBuy=False,pauseBonus=0,
                      pausedArrow=20,normalArrow=21,restored=5,deadActive=False,deadBuy=False,
                      deadBonus=0,remaining=1,recovered=5), 'Paused or dead player / '+key)
    return {**r['_run'],**row}


def check_mechanics(root, profile, label):
    r = recorded(root,'srv-'+profile,label+'-'+profile)
    folio = one(r,'folio')
    require(folio == dict(item='antiqueatlas:antique_atlas',distinct=True,own=40,other=-1,duplicate=-1,
                          afterGive=-1,afterTake=40,second=0,rankSender=3,rankReceiver=0), 'book transfer '+profile)
    camp = one(r,'camp')
    require(camp == dict(fresh=True,repeat=False,bag=True,result='CONSUME',block='entracte:tent',cells=27,
                         pitched=True,left=0,sameBook=True,rank=3),'camp and atlas '+profile)
    require(one(r,'afterActors')==dict(owner=True, other=0),'rank mutation '+profile)
    actors = r['actor']
    by = {k:{m['key']:m for m in actors if m['reason']==k} for k in ['COMMAND','SPAWNER','NATURAL']}
    counts = dict(naturalist=48,frosttheatre=8,fwnocturne=6,frostlynxlab=5,windswept=2,frostlynx=1,minecraft=1)
    require(len(actors)==193 and by['COMMAND'].keys()==by['SPAWNER'].keys() and
            Counter(k.split(':')[0] for k in by['COMMAND'])==counts, 'mob registry '+profile)
    require(set(by['NATURAL'])=={k for k in by['COMMAND'] if k.split(':')[0] in ('minecraft','windswept','naturalist')},
            'natural candidates '+profile)
    for reason,group in by.items():
        for key,m in group.items():
            task = profile+' '+reason+' '+key
            dungeon = key.split(':')[0] in ('frosttheatre','frostlynx','frostlynxlab','fwnocturne')
            require(m['seed0']==0 and m['other']==10 and m['tagged']==(reason=='SPAWNER'),task)
            require(m['seed10']==(12 if m['credited'] and not m['tagged'] else 10), task+' gate')
            require(not dungeon or m['native']==0,task+' dungeon')
            require(m['added'] or (key=='minecraft:zombie' and reason=='NATURAL'),task+' added')
            require(m['hit']==m['credited']==m['changed'],task+' credit')
    require(sum(v['credited'] for v in by['COMMAND'].values())==60 and
            sum(v['credited'] for v in by['NATURAL'].values())==49, 'reference actors '+profile)
    require(len(r['deathXp'])==6 and all(q['events']==1 and q['orbs']==q['drop']==q['original']==5
            for q in r['deathXp']),'initial death test '+profile)
    return {**r['_run'],'folio':folio,'camp':camp,'actor':actors,'deathXp':r['deathXp']}


def check_finishes(rows, fixed):
    label = rows['_run']['label']
    cases = dict(first='none',repeat='A',assist='B',arrow='none',indirect='none',fall='A')
    combinations = {(s,b,t) for s in ('COMMAND','SPAWNER','TRIAL_SPAWNER') for b in (True,False) for t in cases}
    observed = rows['deathXp']
    require(len(observed)==36 and {(v['reason'],v['ranked'],v['case']) for v in observed}==combinations,
            'finish cases '+label)
    for v in observed:
        route = v['case']
        expected = 5+int(v['reason']=='COMMAND' and v['ranked'] and (
            route!='fall' if fixed else route in ('repeat','fall')))
        require(v['hit'] and v['dead'] and v['previous']==cases[route] and v['events']==1
                and v['original']==5 and v['orbs']==v['drop']==expected,label+' finishing hit '+route)
    return {**rows['_run'],'deaths':observed}


def live_kills(rows, fixed):
    label = rows['_run']['label']
    observed = rows['liveXp']
    use = {'sword':'swing','glock':'SUCCESS','bow':'fired','harm':'cast'}
    require(len(observed)==12 and {(r['route'],r['reason'],r['ranked']) for r in observed}==
            {(route,kind,ranked) for route in use for kind,ranked in [
                ('COMMAND',False),('COMMAND',True),('SPAWNER',True)]},'projectile matrix '+label)
    for r in observed:
        expected = 5+int(fixed and r['reason']=='COMMAND' and r['ranked'])
        require(r['dead'] and r['previous']=='none' and r['events']==1 and r['original']==5
                and r['drop']==r['orbs']==expected and r['use']==use[r['route']]
                and 0<=r['orbTick']<=15,'orbs '+label+' '+r['route'])
    return {**rows['_run'],'kills':observed}


def folios(issued, loaded):
    records, checks = issued['folio'], loaded['readback']
    require([v['site'] for v in records]==[0,1,2]==[v['site'] for v in checks],
            'Incomplete folio transfer')
    for v,new in zip(records,checks):
        require(all(v[k] is True for k in ('privateSeal','inspected','paused','personal','single',
                                           'canPass','swapped','noFreeRanks')),
                'Folio contents or transfer')
        require(v['actions']==['CONSUME','FAIL','CONSUME','FAIL','CONSUME'] and
                v['supply']==[0,4,0]==new['supply'],'Folio action or draw')
        require(new['known']==[True,True,False] and new['spent']==[True,True]
                and new['usedSeal']=='FAIL' and new['noFreeRanks'] is True,'Folio restart')
    return {'sessions':[issued['_run'],loaded['_run']], 'folio':records,'readback':checks}


def saved_ui(folder):
    """Last clean stop per Demo copy. Ignore other rows, do not export UUIDs."""
    import nbtlib
    source = folder/'saves/Demo_World/data/frostwar_northern_skills_v1.dat'
    expected = {'qa.skill.'+str(i) for i in range(64)}
    rows = [r for r in nbtlib.load(source)['data']['users']
            if len(r['quests'])==64 and set(map(str,r['quests']))==expected]
    require(len(rows)==1, 'Expected one seeded demo player / '+folder.name)
    user = rows[0]
    levels = list(map(int,user['levels']))
    require(levels==[1]*16 and int(user['seen'])==int(user['legacySpent'])==0,
            'Saved demo ranks / '+folder.name)
    return dict(quests=len(user['quests']), levels=levels, spent=sum(n*(n+1)//2 for n in levels))


def experience(root, products):
    result = {'patch':CREDIT_HASH, 'before':{}, 'after':{}, 'ui':[], 'regression':{}, 'live':{}}
    for key in ['orig','control','pilot','combat']:
        spec = PINS['profiles'][key]
        base = products['bundles'][spec['base']]
        check_profile(root/('xp-srv-'+key),base,spec,False,experience=True)
        regression = recorded(root,'xp-srv-'+key,'skills-xp-'+key)
        skills(regression,spec)
        require('owner' in regression, 'No owner record for XP variant')
        result['regression'][key] = regression['_run']
        for side in ['before','after']:
            run = recorded(root,('' if side=='before' else 'xp-')+'srv-'+key,'finishes-1-'+key)
            result[side][key] = check_finishes(run,side=='after')
            if key=='combat':
                live = recorded(root,('' if side=='before' else 'xp-')+'srv-combat','kills-2-combat')
                result['live'][side] = live_kills(live,side=='after')
    spec = PINS['profiles']['pilot']
    check_profile(root/'xp-ui-pilot',products['bundles'][spec['base']],spec,True,experience=True)
    for label in ('xp-ui-pilot','compact-xp-pilot'):
        result['ui'].append(interface(recorded(root,'xp-ui-pilot',label)))
    require(all(v['serverRanks'] for v in result['ui']),'XP UI confirmation')
    result['saveCheck']=saved_ui(root/'xp-ui-pilot')
    return result


def build(root, stock, w11, schedule):
    products = audit(root, stock, w11)
    result = {'schema':1,'pins':PINS,'integrity':products,'profiles':{},'drills':{},'keys':{}}
    idle = set('abcdefghijklmnopqrstuvwxyz')
    profiles = PINS['profiles']
    require(set(profiles)==set(schedule), 'Profile list mismatch')
    for key, plan in schedule.items():
        sv = 'srv-'+key
        ui = 'ui-'+key
        settings = profiles[key]
        for prop,flag in settings.get('config',{}).items():
            for d in [sv,ui]:
                cfg = (root/d/'config/bettercombat/server.json5').read_text('utf8')
                require(re.search('"'+prop+r'"\s*:\s*'+json.dumps(flag)+r'\b',cfg),d+' '+prop)
        if 'pairs' in plan:
            for prefix in plan['pairs']:
                q = recorded(root,sv,prefix+'-'+key)
                skills(q,settings)
                result['drills'][q['_run']['label']] = drills(q)
        if 'server' not in plan:
            continue
        data = recorded(root,sv,plan['server']+'-'+key)
        skills(data,settings)
        require('owner' in data, 'Missing owner trace')
        summary = {'server':data['_run'],'persistence':one(data,'persistence'),
                   'owner':one(data,'owner'), 'robot':one(data,'create'),'sweep':data['sweep'],
                   'registry':one(data,'registry'),'ui':[]}
        for test in ['weapon','combo','dual','ars','reload','tacz','confirm','bulletIntercept']:
            if test in data:
                summary[test] = data[test]
        summary['traces'] = [t for t in data['trace'] if t['action'].startswith(('dual-','ars-','tacz-'))]
        if key=='control':
            result['base'] = {k:v for k,v in data.items() if k not in ('env','_run','registry')}
        if key=='guard':
            result['security'] = data['defense']
        if key=='brew':
            result['brewing'] = data['brew'] + data['levitate']
        if plan.get('cold'):
            cold = recorded(root,sv,plan['cold']+'-'+key)
            first = one(cold,'persistence')
            require(first['prior']==0 and first['accepted'] and first['next'] and first['final']==2
                    and first['quests']==3 and first['other']==0
                    and not any(first[k] for k in ('duplicate','insufficient','cap','invalid'))
                    and one(data,'persistence')['prior']==2, 'Restart '+key)
            summary['initial'] = {**cold['_run'],**first}
        for variant in plan['client']:
            view = recorded(root,ui,variant+'-'+key)
            summary['ui'].append(interface(view))
            keys = key_summary(view)
            if key in result['keys']:
                recorded_keys = result['keys'][key]
                def bindings(group):
                    return sorted((k,i['action'],i['modifier']) for k,v in group.items() for i in v)
                require(bindings(recorded_keys)==bindings(keys),'Key layout changed '+key)
            else:
                result['keys'][key]=keys
            for binding in keys:
                if binding.startswith('key.keyboard.'):
                    idle.discard(binding[len('key.keyboard.'):])
        require(len(summary['ui'])==2 and all(v['serverRanks'] for v in summary['ui']),'Missing final server state '+key)
        require(all(len(v['names'])==(4 if 'PJjgzyOy' in settings['both'] else 0) for v in summary['ui']),
                'Visibility samples '+key)
        summary['saveCheck']=saved_ui(root/ui)
        result['profiles'][key] = summary
    result['inventory'] = inventory(root,stock,w11)
    result['transition'] = handover(root)
    result['campaign'] = {key:campaign(root,key) for key in ['orig','control','fix','pilot']}
    result['mechanics'] = {key:check_mechanics(root,key,'mods-2') for key in ['orig','control','pilot']}
    result['experience'] = experience(root, products)
    result['books'] = {
        folder:folios(*(recorded(root,folder,'books-1-'+stage+'-'+folder) for stage in ('send','read')))
        for folder in ('srv-control','srv-combat','xp-srv-pilot')}
    result['unused'] = sorted(idle)
    return result


if __name__ == '__main__':
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('root',type=Path)
    args.add_argument('stock',type=Path)
    args.add_argument('w11',type=Path)
    args.add_argument('output',type=Path)
    args.add_argument('--schedule',type=Path,default=HERE/'runs.json')
    opts = args.parse_args()
    res = build(opts.root,opts.stock,opts.w11,json.loads(opts.schedule.read_bytes()))
    opts.output.write_bytes((json.dumps(res,ensure_ascii=False,sort_keys=True,separators=(',',':'))+'\n').encode())
    print('Verified',len(res['profiles']),'server profiles,',
          sum(len(t['ui']) for t in res['profiles'].values())+len(res['experience']['ui']),'UI runs, 16 saved copies,',
          sum(len(t['outcomes']) for t in res['drills'].values()),'approaches, 288 XP cases, 24 live finishing hits')
