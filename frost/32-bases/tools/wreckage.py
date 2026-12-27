"""Passive voxel wreckage for the last seal. Uses vanilla material references,
no copied textures or collectible equipment. Run after changing the shapes."""
from pathlib import Path
import json
assets=Path(__file__).resolve().parents[1]/'resources/assets/frostbases'

def write(name,value):
    target=assets/(name+'.json')
    target.parent.mkdir(parents=True,exist_ok=True)
    target.write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
palettes=[
    ['cracked_deepslate_bricks','cracked_stone_bricks','deepslate_tiles','tuff','copper_block'],
    ['stripped_dark_oak_log','blackstone','spruce_log','coal_block','stripped_spruce_log'],
    ['polished_blackstone','weathered_copper','anvil','deepslate','copper_block'],
    ['polished_deepslate','light_blue_terracotta','dark_prismarine','cyan_terracotta','oxidized_copper'],
]
states=[]
for mat,palette in enumerate(palettes):
    for h in range(3):
        prefix=f'rubble_{mat}_{h}'
        parts=[]
        def cube(x,y,z,X,Y,Z,key):
            assert 0<=x<X<=16 and 0<=z<Z<=16 and 0<=y<Y<=16
            parts.append(dict(**{'from':[x,y,z],'to':[X,Y,Z]},faces={k:{'texture':'#p'+str(key)}
                           for k in ('north','south','east','west','up','down')}))
        if h==0:
            cube(.6,0,.7,15.2,1.1,14.7,0)
            cube(1,1.1,2.4,6.7,2.2,8,2)
            cube(7,1.1,1.8,14.5,2.6,6.8,1)
            cube(1.7,1.1,8.5,9.3,3.8,13.4,3)
            cube(10,1.1,9,13,2.3,13.7,2)
            if mat==2:
                cube(7.5,2.6,2.1,8.5,5.4,5.9,4)
                cube(8.5,4.2,2.1,13.5,5.4,3.1,4)
                cube(12.3,2.6,4.1,13.5,6.3,5.2,0)
            elif mat==1:
                cube(2.2,3.8,9,8.1,4.6,10.8,4)
                cube(4.3,2.2,2.9,5.8,5.1,6.2,3)
            elif mat==3:
                cube(2,2.2,4.7,4.7,3.9,5.2,1)
                cube(9,2.6,4.8,13,4.5,5.4,4)
            else:
                cube(9.2,2.6,2,13,4.7,5.1,2)
                cube(6.5,0,14.8,10.4,2,15.7,3)
        else:
            top=4 if h==1 else 12
            cube(0,0,0,16,top,16,0)
            cube(.1,top,.06,7.64,top+3,6.1,1)
            cube(.24,top,6.5,7.1,top+3.99,15.91,2)
            cube(8.04,top,4.25,15.84,top+3.6,15.87,3)
            cube(8.2,top,.36,13.4,top+1.35,3.9,0)
            if h==1:
                cube(2.1,7.99,7.8,5.6,10.2,12.3,1)
                cube(2.9,7,3.2,4,11.3,4.3,4)
                cube(8.8,7.6,6,14.2,9.4,9,2)
            if mat==2 or mat==1:
                cube(13.55,top,1.7,14.9,top+3.5,2.78,4)
        write('models/block/'+prefix,dict(parent='minecraft:block/block',
            textures=dict(particle='#p0',**{'p'+str(i):'minecraft:block/'+v for i,v in enumerate(palette)}),
            elements=parts))
        for d,face in enumerate(['north','east','south','west']):
            states.append({'when':dict(remnant=str(mat),profile=str(h),facing=face),
                           'apply':dict(model='frostbases:block/'+prefix,y=d*90)})
write('blockstates/rubble',dict(multipart=states))

for style in ('standard','despicable','phineas'):
    write('models/block/power/'+style+'_lamp_alarm',{
        'parent':'frostbases:block/power/'+style+'_lamp_fire',
        'textures':{'skin':'minecraft:block/redstone_block','print':'minecraft:block/red_concrete'},
    })
for locale in ('ru_ru','en_us'):
    path=assets/('lang/'+locale+'.json')
    lang=json.loads(path.read_text('utf8'))
    lang.update({
        'block.frostbases.rubble':'Обломки убежища',
        'death.attack.frostbases.collapse':'%1$s не успел покинуть рушащееся убежище',
        'death.attack.frostbases.collapse.player':'%1$s остался под обломками убежища',
        'death.attack.frostbases.collapse.item':'%1$s остался под обломками убежища',
    })
    write('lang/'+locale,lang)
