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
    'standard':material('green_wool','white_wool','green_dye'),
    'despicable':material('yellow_wool','yellow_dye'),
    'phineas':material('purple_wool','purple_dye'),
}
planks=material(*(wood+'_planks' for wood in ('spruce','oak','birch','dark_oak','acacia','mangrove','cherry','jungle','bamboo')))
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
        slots['S']=material('sticky_piston','piston')
    if part=='lens':
        recipe['pattern']=[' I ','UWG','CRC']
        slots['G']=material('glass','spyglass')
    if part=='viewer':
        recipe['pattern']=['GGG','rWR','ICI']
        slots['R']=material('redstone','repeater')
    if style in styles or file.stem=='timber':
        file.write_text(json.dumps(recipe,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

for language in ('ru_ru','en_us'):
    path=root.parents[2]/'assets/frostbases/lang'/(language+'.json')
    strings=json.loads(path.read_text('utf8'))
    for op,phrase in {
        'splice':'Изолировать или вернуть стык',
        'trace':'Найти разрыв линии',
        'branch':'Нагрузка · медью ищи обрыв',
        'melt':'Растопить снег в баке',
        'sheathe':'Зашить · образец можно взять во вторую руку',
        'unsheathe':'Снять обшивку',
        'takein':'Принимать ток от машины',
        'sendout':'Подать ток на машину',
        'patrol':'Журнал и связи',
    }.items():
        strings['power.frostbases.aim.'+op]='%s  ·  '+phrase
    path.write_text(json.dumps(strings,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
