"""Final overlay after workbench_finish.py. Do not copy Create assets into this module."""
import json
from pathlib import Path
from copy import deepcopy

R=Path(__file__).resolve().parents[1]/'resources'
ART=R/'assets/frostbases'
DATA=R/'data/frostbases'
SERIES=('standard','despicable','phineas')

def get(file):return json.loads(file.read_bytes())
def put(file,data):
    file.parent.mkdir(parents=True,exist_ok=True)
    file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')

# A single pigment slot on every device. Load the original alternatives, including winter substitutes.
NAMES={
    'drop_floor':('Провальный настил','Настил «Свободная смена»','Настил «Подвалинатор»','Drop floor','Встрой вместо пола над пустотой. Возьми доску или камень, чтобы подобрать облицовку.','Fit over a void. Use a plank or stone to match the surface.'),
    'shove':('Боковой толкатель','Толкатель «По одному»','Толкатель «Вон-из-угла»','Side ram','Поставь сбоку от узкого пути. Плита толкает от стены.','Fit next to a narrow path. The ram pushes away from the wall.'),
    'cut_gate':('Отсечная решётка','Решётка «По списку»','Решётка «Разлучинатор»','Drop grille','Поставь в проём высотой два блока. Скоба поднимает решётку с любой стороны.','Fit in a two-block gap. Pull either handle to raise the bars.'),
    'paint_jet':('Красильная форсунка','Форсунка «Грязная смена»','Форсунка «Наслединатор»','Dye nozzle','Направь поперёк прохода на уровне обуви. Заправь обычным красителем.','Aim across the doorway at boot height. Fill with ordinary dye.'),
    'tines':('Выдвижная гребёнка','Гребёнка «Без очереди»','Гребёнка «Подпрыгиватор»','Rising tines','Положи на пол у порога. Зубья покажутся в прорезях до удара.','Lay across a threshold. The tips show through the slots before rising.'),
    'lancer':('Заслон','Контрольный талон','Непропускатор','Sentry rail','Одиночный выстрел. Вблизи тумба не достаёт до цели.','One deliberate shot. Has a blind spot at close range.'),
    'ratchet':('Трещотка','Вторая смена','Повторятор','Twin ratchet','Два выстрела по одному нарушителю. После двух очередей нужен перерыв.','Two shots at the same intruder, then a cooling window after two bursts.'),
    'torchjet':('Огнемёт','Жаровня Грю','Поджариватор','Flame turret','Поставь у входа и подай огненные заряды в правый лоток с тыла. Вода обрывает струю.','Feed fire charges from the rear right. A water curtain cuts off the flame.'),
    'railgun':('Рельсотрон','Двойной разряд','Мостозапиратор','Railgun','Установи вдоль прямого прохода. Подведи ток от шкафа. Перед выстрелом ствол застывает. После щелчка уйди за опору.','Feed from a buffer bank. The rails lock before firing down a long, clear lane.'),
    'squall':('Метель','Сдуватель премий','Выдворинатор','Squall','Короткий порыв сдвигает цель. При продувке цеха уходит только дым.','Push intruders or clear smoke in utility mode.'),
    'dummy':('Учебный макет','Обеденный пост','Блефинатор','Decoy sentry','Пугает движением по сигналу. Магазина у макета нет.','Turns on signal. It has no ammunition feed.'),
    'blower':('Тяговая машина','Бригадный сквозняк','Тягоперевёртыш','Reversible blower','Пустая машина вытягивает дым. Раструб выпускает смесь только по команде.','Start with extraction. Supply needs a mixture and an explicit command.'),
    'duct':('Воздуховод','Служебный ход','Тайный тоннель','Service duct','Соседние секции стыкуются автоматически. Выведи ветку к решётке.','Ducts join automatically. Fit a grille at the end.'),
    'damper':('Заслонка','Поворотная створка','Отсекатор','Damper','Рукоять перекрывает ветку. Сигнал меняет её положение.','Close one branch with its handle. Redstone inverts the position.'),
    'grille':('Решётка','Смотровая решётка','Выходинатор','Access grille','Закрепи со стороны комнаты. Через открытую рамку можно проползти.','Mount towards the room. Crouch to crawl through the open frame.'),
}
PARTS={
    'round':('Станочный заряд','Magazine charge','Одна ячейка «Заслона» или пара импульсов «Трещотки».','One rail shot or one twin volley.'),
    'escapement':('Кулачковый привод','Knocking cam','Ставится на звонок. При импульсе приводит в движение второй боёк.','Fit to the bell to operate a second hammer on a pulse.'),
    'respirator':('Полевой респиратор','Field respirator','Надень на голову. Фильтр задерживает взвесь, но смола прилипает к обуви.','Wear on the head. Floor effects still apply.'),
    'air_filter':('Сменный фильтр','Air filter','Сменный элемент респиратора и вытяжки.','Replacement for the mask and extractor.')
}
MAT={
    'R':'redstone','I':'iron_ingot','J':'iron_nugget','C':'copper_ingot','N':'string','H':'tripwire_hook',
    'P':'#c:plates/copper','T':'#c:plates/iron','Z':'#c:plates/brass','S':'frostbases:servo','B':'frostbases:board',
    'X':'crossbow','D':'dispenser','A':'create:andesite_alloy','G':'glass','L':'lever','F':'frostbases:winding',
    'Q':'create:cogwheel','O':'frostbases:optic','M':'create:precision_mechanism','U':'create:shaft',
    'p':'#minecraft:planks','V':'create:propeller','Y':'frostbases:driver','E':'iron_bars','K':'charcoal','j':'flint',
    'f':'frostbases:air_filter','g':'glass_pane','r':'leather','a':'create:andesite_casing','b':'bow'
}
DEVICES={
    'drop_floor':(['pHp','CWC','AQA'],2,'create:andesite_alloy'),
    'paint_jet':([' G ','CWC','HRA'],1,'create:andesite_alloy'),
    'shove':(['TTT','SWS','AUB'],1,'frostbases:servo'),
    'cut_gate':(['QSQ','EWE','ABA'],1,'frostbases:servo'),
    'tines':(['III','TWT','QAQ'],1,'create:iron_sheet'),
    # A basic snow post deliberately uses a bow and a mechanical latch, not a precision mechanism.
    'sentry':([' b ','CWQ','ARA'],1,'create:andesite_alloy'),
    'lancer':(['OXT','SWS','ABA'],1,'frostbases:servo'),
    'ratchet':(['DOD','SWS','YMZ'],1,'create:precision_mechanism'),
    'torchjet':(['PDP','SWS','ABK'],1,'frostbases:servo'),
    'railgun':(['TOT','FWF','SYS'],1,'frostbases:driver'),
    'squall':(['TVT','SWS','ABQ'],1,'create:propeller'),
    'dummy':(['pHp','CWL','ppp'],1,'minecraft:tripwire_hook'),
    'blower':(['TVT','FWU','ABA'],1,'create:propeller'),
    'duct':(['TTT',' W ','TTT'],8,'create:iron_sheet'),
    'damper':(['TQT','LWT','TUT'],2,'create:cogwheel'),
    'grille':(['EEE','JWH','EEE'],2,'minecraft:iron_bars')
}
CONSUMABLES={
    'round':(['Tj','AP'],4,'create:iron_sheet'),
    'escapement':([' H ','JpJ',' N '],1,'minecraft:tripwire_hook'),
    'respirator':(['rgr','PKP',' N '],1,'minecraft:leather'),
    'air_filter':(['NNN','CKC','NNN'],3,'minecraft:charcoal')
}

def recipes():
    def material(c):
        value=MAT[c]
        if value.startswith('#'):return {'tag':value[1:]}
        return {'item':value if ':' in value else 'minecraft:'+value}
    trims=[get(DATA/f'recipe/bell_{style}.json')['key']['W'] for style in SERIES]
    for name,(pattern,size,unlock) in {**DEVICES,**CONSUMABLES}.items():
        ids=[]
        group='frostbases:'+name
        for i,style in enumerate(SERIES if name in DEVICES else ('',)):
            stem=name+('_'+style if style else '')
            ids.append('frostbases:'+stem)
            result={'id':group,'count':size}
            if style:
                result['components']={'minecraft:block_state':{'series':style},'minecraft:custom_model_data':i+1}
            key={c:(trims[i] if c=='W' else material(c)) for c in sorted(set(''.join(pattern)) - {' '})}
            assert ''.join(pattern).count('W')==int(bool(style))
            put(DATA/f'recipe/{stem}.json',dict(type='minecraft:crafting_shaped',category='redstone',pattern=pattern,key=key,result=result,group=group))
        put(DATA/f'advancement/recipes/{name}.json',dict(parent='minecraft:recipes/root',criteria={
            'material':dict(trigger='minecraft:inventory_changed',conditions={'items':[{'items':unlock}]})},rewards=dict(recipes=ids)))
    # Include the B14 family. A placed machine must never become loose cargo with copied inventory.
    for stem in ('create/tags/block/non_movable','minecraft/tags/block/mineable/pickaxe'):
        path=R/('data/'+stem+'.json')
        tag=get(path)
        keys=[q.stem[:-9] for q in sorted((DATA/'recipe').glob('*_standard.json'))]
        for k in keys:
            if k in ('timber','core','vault'):continue
            if (ART/f'blockstates/{k}.json').exists() or k in NAMES:
                if 'frostbases:'+k not in tag['values']:tag['values'].append('frostbases:'+k)
        put(path,tag)

def language():
    for locale in ('ru_ru','en_us'):
        ru=locale=='ru_ru'
        file=ART/f'lang/{locale}.json'
        data=get(file)
        for key,row in NAMES.items():
            name='block.frostbases.'+key
            data[name]=row[0 if ru else 3]
            for i,style in enumerate(SERIES):
                data[name+'.'+style]=row[i] if ru else ('','Shift ','Lab ')[i]+row[3]
            data['power.frostbases.use.'+key]=row[4 if ru else 5]
            data['power.frostbases.port.'+key]=(('Провод подключается сзади или снизу.' if ru else 'Connect behind or below.')
                if key not in ('duct','grille','damper') else ('Присоедини к воздуховоду.' if ru else 'Connect to a duct.'))
        for key,row in PARTS.items():
            data['item.frostbases.'+key]=row[0 if ru else 1]
            data['part.frostbases.'+key]=row[2 if ru else 3]
        data.update({
            'death.attack.frostbases.turret':'%1$s попал под огонь установки' if ru else '%1$s was hit by a turret',
            'death.attack.frostbases.turret.player':'%1$s попал под огонь установки в бою с %2$s' if ru else '%1$s was hit by a turret while fighting %2$s',
            'key.categories.frostbases':'FrostBases',
            'key.frostbases.guide':'Открыть книгу механика' if ru else 'Open mechanic’s handbook'
        })
        from nii_cues import SUBTITLES
        hints={
            'gun_round':('%s · подать заряд','%s · feed a round'),
            'gun_fuel':('%s · вложить огненный заряд','%s · insert a fire charge'),
            'gun_tray':('Лоток справа · %s','Feed from the right · %s'),
            'gun_safe':('Сначала сними с охраны · %s пустой рукой','Disarm first · %s with empty hand'),
            'pull_grille':('Держи %s · поднять решётку','Hold %s to lift the grille'),
            'lift_leaf':('%s · открыть настил снизу','%s · lift the floor from below'),
            'trap_turn':('%s · повернуть привод','%s · turn housing'),
            'trap_stop':('Сначала сними с охраны · %s пустой рукой','Disarm first · %s with empty hand'),
            'ink_box':('%s · заправить форсунку','%s · fill nozzle'),
            'floor_skin':('%s · взять рисунок пола','%s · match flooring')
        }
        data.update({'power.frostbases.aim.'+key:pair[0 if ru else 1] for key,pair in hints.items()})
        data.update({'subtitles.frostbases.'+key:pair[0 if ru else 1] for key,pair in SUBTITLES.items()})
        for key in ('drop_floor','cut_gate'):
            data['power.frostbases.port.'+key]='Подай питание к основанию с любой стороны или снизу.' if ru else 'Connect to any side of the base or below.'
        data['power.frostbases.port.tines']='Подай питание с торца полосы или снизу.' if ru else 'Connect at either end of the strip or below.'
        data['power.frostbases.space.cut_gate']='Освободи ещё один блок сверху для кассеты.' if ru else 'Leave one more block above for the cassette.'
        data['death.attack.frostbases.teeth']='%1$s наступил на выдвижную гребёнку' if ru else '%1$s stepped on rising tines'
        data['death.attack.frostbases.teeth.player']='%1$s наступил на гребёнку, уходя от %2$s' if ru else '%1$s stepped on rising tines while escaping %2$s'
        for key,title in tuple(data.items()):
            if key.endswith('.standard'):
                data[key]=title.replace('Северная экспедиция','НИИ «Мороз»').replace('«Север»','НИИ «Мороз»').replace('Northern Expedition','Moroz Institute').replace(' · North',' · Moroz')
        put(file,data)

if __name__=='__main__':
    recipes();language()
