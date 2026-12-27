"""Fresh guest defaults, tested without accessing the human player's options."""
from pathlib import Path
import json, zipfile, re, tomllib, os
from lab import allowed, must
KEYS={'unload':'j','open_config':'n','crawl':'unknown','refit':'unknown','zoom':'unknown','fire_select':'unknown'}
def options(profile,guest,qa):
    f=allowed(guest/'options.txt')
    text=f.read_text('utf8') if qa else 'version:3955\nlang:ru_ru\ntutorialStep:none\nonboardAccessibility:false\n'
    packs=['vanilla','mod_resources','file/BlueWatch-Pixel.zip']
    if profile in ('combined','namesOnlyAB','firearms'):
        for action,key in KEYS.items():
            text+='key_key.tacz.'+action+'.desc:key.keyboard.'+key+'\n'
        text+='key_key.tacz.reload.desc:key.keyboard.r\nkey_key.tacz.melee.desc:key.keyboard.v\n'
        client=guest/'config/tacz-client.toml'
        # Keep hit feedback, reduce long-lived marks and doubled hit particles.
        client_defaults(client)
    if profile in ('combined','namesOnlyAB'):
        localize(guest,profile=='namesOnlyAB')
        packs.append('file/FrostWar-Controls-04.1.zip')
    text=re.sub(r'(?m)^resourcePacks:.*\n?','',text)
    f.write_text(text+'resourcePacks:'+json.dumps(packs,separators=(',',':'))+'\n','utf8')

def client_defaults(file):
    text=(Path(os.environ['FW041_AUDIT'])/'ui-guns/config/tacz-client.toml').read_text('utf8')
    for key,value in dict(BulletHoleParticleLife=90,HitExtraParticleEnable=False,HitParticleMaxDistance=32,
                          EnableTaczIdInTooltip=False).items():
        text,n=re.subn(r'(?m)^(\s*'+key+r'\s*=\s*)(true|false|[0-9]+)$',lambda m:m[1]+json.dumps(value),text)
        must(n==1,key)
    tomllib.loads(text)
    allowed(file).write_text(text,'utf8')

def localize(guest,names):
    p='text.autoconfig.bettercombat.option.client.'
    resources={'bettercombat':{
        p+'isSwingThruGrassSmart':'Удар через траву рядом с врагом',
        p+'isSwingThruGrassSmart.@Tooltip':'Пропускать траву при замахе, только если в пределах удара есть противник.',
        p+'isShowingWeaponTrails':'След от взмаха оружия',
        p+'isShowingWeaponTrails.@Tooltip':'Показывать след удара от первого и третьего лица.',
        p+'mineWithWeaponWhitelist':'Разрешить добычу этим оружием',
        p+'mineWithWeaponWhitelist.@Tooltip':'Оружие с подходящим идентификатором может ломать блоки, даже если добыча оружием отключена.'
    },'cloth-config2':{'text.cloth-config.search':'Поиск…','text.cloth-config.value':'Значение — %s'},
    'tacz':{'key.tacz.interact.desc':'Взаимодействие с оружием в руках',
            'tacz.gun.glock_17.desc':'Лёгкий пистолет. Быстро выхватывается, теряет урон вдали.',
            'tacz.gun.sks_tactical.desc':'Самозарядный карабин. Точнее всего при стрельбе с прицелом.',
            'tacz.gun.m870.desc':'Помповое ружьё. Девять дробин за выстрел. Быстро теряет убойную силу с расстоянием.'}}
    if names:
        resources['keepitsecret']={'keepitsecret.configuration.Keep It Secret Config':'Видимость имён',
           'keepitsecret.configuration.hideMobNames':'Скрывать имена существ за блоками',
           'keepitsecret.configuration.hidePlayerNames':'Скрывать имена игроков за блоками'}
    fn=guest/'resourcepacks/FrostWar-Controls-04.1.zip'
    with zipfile.ZipFile(fn,'x',zipfile.ZIP_DEFLATED)as z:
        def add(key,content):
            i=zipfile.ZipInfo(key,(2026,12,27,0,0,0))
            z.writestr(i,json.dumps(content,ensure_ascii=False).encode(),compress_type=zipfile.ZIP_DEFLATED)
        add('pack.mcmeta',{'pack':{'pack_format':34,'description':'FROST WAR · Оружие и управление'}})
        for key,values in resources.items():
            add('assets/'+key+'/lang/ru_ru.json',values)

        # Resolve six missing atlas tiles with existing texture sets. No atlas storage,
        # markers or coordinates are replaced.
        sets={'minecraft:lush_caves':'dense_forest','minecraft:dripstone_caves':'mountains_naked',
              'minecraft:deep_dark':'basalt_deltas','windswept:tundra':'snow',
              'windswept:lavender_fields':'forest_flowers','blueprint:original_source_marker':'plains'}
        with zipfile.ZipFile(guest/'mods/antique-atlas-8.0.1.jar')as atlas:
            for loc,tiles in sets.items():
                ns,biome=loc.split(':')
                target='assets/'+ns+'/atlas/tiles/'+biome+'.json'
                must(target not in atlas.namelist() and 'assets/antiqueatlas/atlas/texture_sets/'+tiles+'.json' in atlas.namelist(),'Tile map needs review')
                add(target,{'version':1,'texture_set':'antiqueatlas:'+tiles})
        # Weather2's three wind devices define geometry but point at a missing
        # parent. Supply a display-transform parent only for this known jar set.
        path='assets/forge/models/item/default.json'
        uses=[]
        for file in (guest/'mods').glob('*.jar'):
            with zipfile.ZipFile(file)as lib:
                must(path not in lib.namelist(),'Existing legacy parent')
                uses.extend(n for n in lib.namelist() if '/models/' in n and n.endswith('.json') and b'forge:item/default' in lib.read(n))
        must(set(uses)=={'assets/weather2/models/block/'+k+'.json'for k in ('anemometer','wind_turbine','wind_vane')},'Unexpected model set')
        add(path,{'parent':'minecraft:block/block'})
