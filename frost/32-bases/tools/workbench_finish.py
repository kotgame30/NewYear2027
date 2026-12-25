"""Apply the 0.8 workshop pass last, also after a fresh run of the older art tools.
No new tiers. Keep old identifiers, output components and all three skin slots."""
from pathlib import Path
import json

root=Path(__file__).resolve().parents[1]/'resources/data/frostbases/recipe'
def material(*items):
    return [{'item':'minecraft:'+name} for name in items]
def one(name):
    return material(name)[0]
styles={
    'standard':material('snow_block','white_wool','green_wool','green_dye'),
    'despicable':material('yellow_wool','yellow_dye','gold_nugget'),
    'phineas':material('purple_wool','purple_dye','lapis_lazuli'),
}
wood=('spruce','oak','birch','dark_oak','acacia','mangrove','cherry','jungle','bamboo')
planks=material(*(tree+'_planks' for tree in wood))
dyes='white gray black light_gray brown green lime cyan blue light_blue purple magenta pink red orange yellow'.split()
def tinted(*prefix,sort):
    return material(*prefix,*(hue+'_'+sort for hue in dyes))

def write(file,data):
    file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
def consumable(name,pattern,count,**ingredients):
    key={s:material(*item) if isinstance(item,tuple) else one(item) for s,item in ingredients.items()}
    write(root/(name+'.json'),dict(type='minecraft:crafting_shaped',category='misc',pattern=pattern,
        key=key,result=dict(id='frostbases:'+name,count=count)))
    trigger=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items='minecraft:charcoal')]))
    write(root.parent/'advancement/recipes'/(name+'.json'),dict(parent='minecraft:recipes/root',
        criteria=dict(material=trigger),rewards=dict(recipes=['frostbases:'+name])))
consumable('mist_dose',[' S ','SCS',' S '],1,C='charcoal',S='snowball')
consumable('resin_dose',['LSL',' C '],2,L=('spruce_log','birch_log'),
           S=('spruce_sapling','birch_sapling'),C='charcoal')

for file in sorted(root.glob('*.json')):
    part,_,style=file.stem.rpartition('_')
    recipe=json.loads(file.read_text('utf8'))
    slots=recipe['key']
    if style in styles:
        assert sum(row.count('W') for row in recipe['pattern'])==1,file
        slots['W']=styles[style]
        # One entry per function in the recipe book. All finishes remain craftable.
        recipe['group']='frostbases:'+part
    if part=='core':
        slots['S']=material('stone','smooth_stone')
    if part=='trip':
        slots['R']=material('stick','redstone')
    if part=='bell':
        slots['K']=material('stone_button','oak_button','spruce_button','birch_button')
    if part=='crank':
        slots['S']=material('cobblestone','stone')
    if part=='cable':
        slots['R']=material('string','redstone')
    if part in ('hatch','secret') or file.stem=='timber':
        slots['P']=planks
    if part=='hatch':
        slots['B']=material('iron_nugget','iron_bars')
    if part=='secret':
        slots['S']=material('piston','sticky_piston')
    if part=='lens':
        recipe['pattern']=[' I ','UWG','CRC']
        slots['U']=material('gold_ingot','spyglass')
        slots['G']=material('glass','spyglass')
    if part=='viewer':
        recipe['pattern']=['GGG','rWR','ICI']
        slots['R']=material('redstone','repeater')
    # The low-tech line has an overworld bill of materials, including
    # one use of each safety release. Automation still requires redstone.
    if part in ('snare','notices'):
        slots['p']=planks
    if part=='notices':
        slots['a']=material('paper','spruce_sign','birch_sign')
    if file.stem=='cladding':slots['P']=planks
    if file.stem=='baffle':
        slots['P']=material(*(tree+'_slab' for tree in wood))
        slots['W']=tinted(sort='wool')
    if file.stem=='pass':slots['P']=material('paper','spruce_slab','birch_slab')
    if file.stem=='builders_chalk':slots['P']=material('paper','string')
    if file.stem=='mechanics_journal':slots['B']=material('book','spruce_sign','birch_sign')
    if part=='wind':slots['A']=tinted(sort='banner')
    if part=='escape':
        recipe['pattern']=[' L ','CWC','BRB']
        recipe['key']={'L':one('lever'),'C':one('copper_ingot'),'W':slots['W'],
                       'B':one('iron_bars'),'R':one('redstone')}
    if part=='inlet':slots['H']=one('lightning_rod')
    if part=='beam':slots['M']=material('gold_ingot','amethyst_shard')
    if part=='patrol':slots['Z']=material('redstone_torch','clock')
    if part=='diffuser':slots['M']=material('piston','amethyst_shard')
    if part=='sluice':
        recipe['pattern']=['PBP','GWG','CRC']
        recipe['key']={'P':one('piston'),'B':one('bucket'),'G':one('glass'),'W':slots['W'],
                       'C':one('copper_ingot'),'R':one('redstone')}
    if part=='geophone':slots['M']=material('repeater','amethyst_shard')
    if part in ('dispatch','moth'):slots['M']=material('gold_ingot','amethyst_shard')
    if file.stem=='finder':
        slots['M']=material('glass','amethyst_shard')
        slots['I']=one('iron_nugget')
    if file.stem=='mark':
        slots['D']=one('compass')
        slots['M']=material('redstone_torch','amethyst_shard')
    # One two-wide shutter replaces two personal locks. A panel of steel
    # should consume metal, not destroy a pair of workshop machines.
    if part=='shutter':
        recipe['pattern']=['IPI','OWO','rHr']
        recipe['key']={'I':one('iron_ingot'),'P':one('piston'),'O':one('obsidian'),
                       'W':slots['W'],'r':one('repeater'),'H':one('iron_block')}
    if file.stem=='steel':
        recipe['pattern']=['IRI','ICI','IRI']
        slots.pop('B',None)
    if file.stem=='concrete':
        recipe['pattern']=['BBB','IRI','GGG']
        slots['B']=tinted('smooth_stone',sort='concrete')
        slots['G']=tinted('gravel',sort='concrete')
    if part=='last_seal':slots['M']=material('redstone_block','amethyst_shard')
    # An optical build and a sentry should be expensive without requiring
    # a geode inside the campaign border. A moving periscope still needs
    # two good lenses and two pistons.
    if part=='watch':
        slots['U']=material('gold_ingot','spyglass')
        slots['M']=material('glass','amethyst_shard')
    if part=='periscope':
        slots['U']=material('gold_ingot','spyglass')
        slots['J']=one('glass')
    if part=='sentry':slots['M']=material('dispenser','amethyst_shard')
    if file.stem=='wedge':slots['S']=material('repeater','amethyst_shard')
    if part=='solar':slots['Q']=material('lapis_block','amethyst_shard','daylight_detector')
    assert set(recipe['key'])==set(''.join(recipe['pattern']))-{' '},file
    if json.loads(file.read_text('utf8'))!=recipe:write(file,recipe)

# Stagger the vanilla book by familiar parts. The former pile of copper
# unlocks hid the simple doorbell. The starter devices and journal stay
# visible with the first copper. These are hints, not crafting gates.
unlocks={
    'mark':'compass','pass':'copper_ingot','concrete':'iron_bars','baffle':'white_wool',
    'wind':'white_wool','turbo':'blast_furnace','bank':'diamond','last_seal':'obsidian',
    'solar':'lapis_lazuli','beam':'glass','lens':'glass','viewer':'repeater',
    'watch':'redstone','inlet':'lightning_rod','diffuser':'glass_bottle',
    'sluice':'bucket','periscope':'piston','sentry':'crossbow','snare':'tripwire_hook',
    'sequencer':'clock','patrol':'repeater','dispatch':'lightning_rod','horn':'note_block',
    'moth':'redstone','notices':'spruce_planks','geophone':'redstone',
    'cell':'redstone','distributor':'lever','meter':'glass','generator':'furnace',
    'battery':'redstone','shutter':'obsidian','secret':'piston'}
for name,item in unlocks.items():
    file=root.parent/'advancement/recipes'/(name+'.json')
    data=json.loads(file.read_text('utf8'))
    sources={'notices':('spruce_planks','birch_planks'),
             'wind':tuple(hue+'_wool' for hue in dyes),'baffle':tuple(hue+'_wool' for hue in dyes)}.get(name,(item,))
    ids=['minecraft:'+v for v in sources]
    trigger=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=ids[0] if len(ids)==1 else ids)]))
    data['criteria']=dict(material=trigger)
    write(file,data)

for language in ('ru_ru','en_us'):
    path=root.parents[2]/'assets/frostbases/lang'/(language+'.json')
    strings=json.loads(path.read_text('utf8'))
    strings['power.frostbases.use.last_seal']='Только хозяин. Осмотр бесплатный. Сверка с алмазами или оком Эндера. Пустая рука отменяет отсчёт до нуля.'
    strings['power.frostbases.use.sluice']='Ведро или снег в бак. Медь проверит зал. Shift + ПКМ меняет глубину. Вентиль запускает воду.'
    strings['item.frostbases.resin_dose']='Смоляная порция' if language=='ru_ru' else 'Resin dose'
    strings['item.frostbases.mist_dose']='Дымовая порция' if language=='ru_ru' else 'Mist dose'
    for op,phrase in {
        'splice':'Изолировать или вернуть стык',
        'trace':'Найти разрыв линии',
        'branch':'Нагрузка · медью ищи обрыв',
        'dose':'Вложить одну порцию',
        'melt':'Растопить снег в баке',
        'sheathe':'Зашить · образец можно взять во вторую руку',
        'unsheathe':'Снять обшивку',
        'takein':'Принимать ток от машины',
        'sendout':'Подать ток на машину',
        'patrol':'Журнал и связи',
    }.items():
        strings['power.frostbases.aim.'+op]='%s  ·  '+phrase
    path.write_text(json.dumps(strings,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

# Two tiny, hand-drawn inventory sprites. Same copper crimp, different
# silhouette, wax and stamp so they remain distinct without colour.
def refills():
    import struct,zlib
    palette={
        '.':'00000000','k':'201920','a':'422c2a','b':'79402b','c':'ba6744','d':'ea9a67',
        'g':'ffdc97','w':'fff8db','s':'f8faf2','l':'b5e5ea','m':'6fb2c7','n':'3d798f',
        't':'275465','f':'243243','o':'952e18','u':'d85317','v':'ff9128','y':'ffc442',
        'e':'655a4a','h':'ccab79','i':'fff2bd','q':'5b271b','x':'155f54','j':'2d9a85'}
    icons={
        'mist_dose':[
        '................',
        '....kkkkkkkk....',
        '...kswllllmmk...',
        '..ksmlsmmllnnk..',
        '..klmswmnmlnnk..',
        '.kaagggddddbbak.',
        '.kggdcttttcdbbk.',
        '.kdcntlsmmtntbk.',
        '.kbctmlwlmtnfak.',
        '.kabnwswswntfak.',
        '..kntmlwlmntfk..',
        '..kmtmlslmttfk..',
        '...kntmmnntfk...',
        '....kftttffk....',
        '.....kkkkkk.....',
        '................'],
        'resin_dose':[
        '................',
        '.......kkk......',
        '.....kkjyxkk....',
        '....kjxijkxjk...',
        '.....kacdcbk....',
        '....kkbdggbkk...',
        '...kiykkkqoyok..',
        '..kiyyvyvvuuyok.',
        '..kyyvqqvqouuok.',
        '.kiyvqvyiqqouok.',
        '.kyvqiiyyvqqook.',
        '.kvqyyvvuuoqqkk.',
        '..kqoouooqoqkk..',
        '...kqqoqqqkkk...',
        '....kkkkkkk.....',
        '................']}
    assets=root.parents[2]/'assets/frostbases'
    for name,pixels in icons.items():
        assert len(pixels)==16 and all(len(r)==16 for r in pixels),name
        def chunk(name,data):
            return struct.pack('>I',len(data))+name+data+struct.pack('>I',zlib.crc32(name+data))
        rgba=bytes.fromhex(''.join('00'+''.join((palette[p]+'ff')[:8] for p in row) for row in pixels))
        data=bytes.fromhex("89504e470d0a1a0a")+chunk(b'IHDR',struct.pack('>2I5B',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(rgba,9))+chunk(b'IEND',b'')
        (assets/'textures/item'/(name+'.png')).write_bytes(data)
        model={'parent':'minecraft:item/generated','textures':{'layer0':'frostbases:item/'+name}}
        (assets/'models/item'/(name+'.json')).write_text(json.dumps(model,indent=2)+'\n','utf8')
refills()
