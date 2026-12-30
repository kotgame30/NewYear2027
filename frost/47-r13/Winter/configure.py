"""Create the Winter overlays from the generated configs of the pinned distributions."""
from pathlib import Path
import re, json, zipfile, tomllib
base=Path(__file__).resolve().parent
sample=base/'tests/base/client/config'
def put(folder,key,text):
    path=base/folder/'config'/key
    path.parent.mkdir(exist_ok=True,parents=True)
    tomllib.loads(text)
    path.write_text(text,'utf8',newline='\n')
def edit(key,options,folder='overlay',insert=None):
    raw=(sample/key).read_text('utf8')
    for k,v in options.items():
        raw,n=re.subn(r'(?m)^([ \t]*"?'+re.escape(k)+r'"? = ).+$',lambda m:m[1]+json.dumps(v,ensure_ascii=False),raw)
        assert n==1,(k,n)
    if insert: raw=insert(raw)
    put(folder,key,raw)
actions={'super_sprint','vault','crawl','slide','hang_on','climb_up'}
def select(raw):
    sections=re.split(r'(?=\[action\.parcool\.)',raw)
    assert len(sections)==26
    for i,group in enumerate(sections):
        if not i:continue
        name=group.split(']')[0].split('.')[-1]
        if name not in actions:group=group.replace('available = true','available = false')
        else:group=group.replace('need_learning = true','need_learning = false')
        sections[i]=group
    return ''.join(sections)
edit('parcool-server.toml',dict(enable_skill_tree=False,enable_skill_tree_ui=False,damage_without_glove=False,stamina_type='parcool:none'),insert=select)
edit('parcool-client.toml',dict(enable_actions_with_sprint=True,show_status_indicator=False,show_target_indicator=False),'client')
anim={'crawl','hang_on','climb_up','climb_up_jump','slide','vault_forward','vault_side'}
edit('parcool-animation.toml',dict(enable_camera_animation=False,enable_first_person_view_animation=False),'client',
     lambda s:re.sub(r'"parcool:(\w+)" = true',lambda m:m[0] if m[1] in anim else m[0].replace('true','false'),s))
edit('coldsweat/main.toml',{'Minimum Habitable Temperature':0.1,'Rate Multiplier':0.65,'Temperature Damage':1.0,
    'Temperature Hurt Interval':80,'Max Frozen Health Percentage':0.15,'Freezing Knockback Reduction':0.0,
    'Freezing Sluggishness':0.1,'Freezing Mining Impairment':0.1})
edit('coldsweat/client.toml',{'Celsius':True,'Custom hotbar layout':False,'Icon Bobbing':False,
    'Body Temperature Icon Offset':[0,-23],'Body Temperature Readout Offset':[0,-23],
    'Freezing Overlay Opacity':0.55,'Shiver Intensity':0.0,'Heatstroke Blur Strength':0.15,
    'Heatstroke Sway Amount':0.0,'Pose Soulspring Lamp':False,'Enable Creative Mode Warning':False},'client')
def world(s):
    # The existing snow map is playable by day. Blizzards drive the steepest drops.
    for biome in ['snowy_plains','snowy_taiga','snowy_beach']:
        key='["minecraft:'+biome+'", 8, 30, "F"]'
        assert key in s
        s=s.replace(key,key.replace('8, 30','21, 41'))
    # Primary biome in the FROST WAR campaign, otherwise Cold Sweat uses
    # the modded biome's very cold climate fallback.
    s=s.replace('"Biome Temperatures" = [','"Biome Temperatures" = [\n\t    ["windswept:snowy_pine_barrens", 21, 41, "F"],\n\t    ["windswept:tundra", 18, 38, "F"],')
    line='["#minecraft:campfires", 25, 7, "f", 50, "lit=true", " ", 400],'
    assert line in s
    return s.replace(line,line+'\n\t    ["farmersdelight:stove", 18, 5, "f", 36, "lit=true", "", 100],')
edit('coldsweat/world.toml',{},insert=world)
meals=['farmersdelight:'+n for n in ('chicken_soup','vegetable_soup','noodle_soup','pumpkin_soup',
    'fish_stew','beef_stew','baked_cod_stew','onion_soup','hot_cocoa')] + ['minecraft:mushroom_stew','minecraft:rabbit_stew','minecraft:beetroot_soup']
def food(s):
    key='"Temperature-Affecting Foods" = ['
    assert key in s
    return s.replace(key,key+''.join('\n\t    ["'+item+'", 12, "{}", 1200, 1],' for item in meals))
edit('coldsweat/item.toml',{},insert=food)
keys='fast_move crawl hang slide_down dodge breakfall horizontal_wall_run hide_in_block open_setting_skilltree enable'.split()
bindings={k:{'crawl':'grave.accent'}.get(k,'unknown') for k in keys}
(base/'bindings.txt').write_text(''.join(f'key_key.parcool.{k}:key.keyboard.{v}\n' for k,v in bindings.items()),'utf8',newline='\n')
