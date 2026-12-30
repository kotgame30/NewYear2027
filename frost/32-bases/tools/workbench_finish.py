"""Generate all engineering recipes as an overlay in the frostbases namespace.
No replacement data or alternate recipes for Create's own products.
The single W is the finish, never a part of the production cost."""
from pathlib import Path
import json

root=Path(__file__).resolve().parents[1]/'resources/data/frostbases/recipe'
def write(file,data):
    file.parent.mkdir(exist_ok=True,parents=True)
    file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')

def ident(name):
    if name.startswith('+'):return 'create:'+name[1:]
    if name.startswith('@'):return 'frostbases:'+name[1:]
    return name if ':' in name else 'minecraft:'+name
def obj(name):
    if isinstance(name,tuple):return [obj(x) for x in name]
    if name.startswith('#'):return {'tag':name[1:]}
    # An unmodified nugget is trim. Coins use the same item with a component patch.
    if ident(name)=='minecraft:gold_nugget':
        return dict(type='neoforge:components',items='minecraft:gold_nugget',components={},strict=True)
    return {'item':ident(name)}
def mc(name,n=1):return dict(id=ident(name),count=n)
styles={
    'standard':('snow_block','white_wool','green_wool','green_dye'),
    'despicable':('yellow_wool','yellow_dye','gold_nugget'),
    'phineas':('purple_wool','purple_dye','lapis_lazuli'),
}
rows={}
def recipe(name,shape,discovery='copper_ingot',qty=1,**parts):
    pattern=shape.split('/')
    common=dict(I='iron_ingot',H='#c:plates/iron',C='copper_ingot',P='#c:plates/copper',R='redstone',G='glass',
        T='redstone_torch',N='iron_nugget',B='@board',A='+andesite_alloy',S='@servo',O='@optic',
        F='@winding',D='@driver',Z='#c:plates/brass',U='@radio',M='+precision_mechanism')
    symbols=set(''.join(pattern))-{' '}
    assert not set(parts)-symbols,name
    assert len({len(row) for row in pattern})==1 and max(map(len,pattern))<=3 and len(pattern)<=3,name
    assert 'W' not in symbols or shape.count('W')==1,name
    ids=[]
    for i,series in enumerate(styles if 'W' in symbols else (None,)):
        table={**common,**parts}
        if series:table['W']=styles[series]
        key={c:obj(table[c]) for c in sorted(symbols)}
        item=mc('@'+name,qty)
        result=dict(type='minecraft:crafting_shaped',category='redstone',pattern=pattern,key=key,result=item)
        if series:
            result["group"]='frostbases:'+name
            item["components"]={"minecraft:block_state":{"series":series},"minecraft:custom_model_data":i+1}
        stem=name+'_'+series if series else name
        ids.append('frostbases:'+stem)
        assert stem not in rows
        rows[stem]=result
        write(root/(stem+'.json'),result)
    unlock=[ident(x) for x in discovery] if isinstance(discovery,tuple) else ident(discovery)
    trigger=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=unlock)]))
    write(root.parent/'advancement/recipes'/(name+'.json'),dict(parent='minecraft:recipes/root',
        criteria=dict(material=trigger),rewards=dict(recipes=ids)))

def process(kind,name,parts,out,qty,**kw):
    write(root/kind/(name+'.json'),dict(type='create:'+kind,ingredients=[obj(p) if isinstance(p,str) else p for p in parts],
         results=[mc('@'+out,qty)],**kw))

wood=('spruce','oak','birch','dark_oak','acacia','mangrove','cherry','jungle','bamboo')
planks=tuple(tree+'_planks' for tree in wood)
colours='white gray black light_gray brown green lime cyan blue light_blue purple magenta pink red orange yellow'.split()
def tinted(*prefix,sort):return (*prefix,*(hue+'_'+sort for hue in colours))
# Hand tools and the first shelter need no powered workshop.
recipe('core','IRI/CWC/IXI',X=('stone','smooth_stone'))
recipe('vault','III/CWC/IXI',X='chest')
recipe('builders_chalk','X/Y/C',X='bone_meal',Y=('paper','string'))
# Journal output is a written book with navigation and a generation mark.
from mechanics_journal import emit
emit()
recipe('notices','pYp/aWa/pIp',('spruce_planks','birch_planks'),p=planks,Y='string',a=('paper','spruce_sign','birch_sign'))
recipe('spanner','I I/ C / I ','iron_ingot')
recipe('cutters','I I/ N /L L','iron_ingot',L='stick')
recipe('lock_probe',' I /CIC/ RI','iron_ingot')
recipe('tester','NTN/CGC/ R ','redstone')
recipe('repair_kit','INN/CRL','iron_ingot',2,L='string')
recipe('hatch','pIp/nWn/pIp',p=planks,n=('iron_nugget','iron_bars'))
recipe('trip',' X /CWC/ Y ',qty=2,X='tripwire_hook',Y=('stick','redstone'))
recipe('bell',' C /CWC/ K ',K=('stone_button','oak_button','spruce_button','birch_button'))
recipe('snare','XYX/YWI/pCp','tripwire_hook',X='tripwire_hook',Y='string',p=planks)
recipe('escape',' L /CWC/bRb',L='lever',b='iron_bars')
recipe('call',' K /CWC/ X ',K='stone_button',X='note_block')
recipe('pass','pp/NC',p=('paper','spruce_slab','birch_slab'))
recipe('cable','CWC/ y ',qty=12,y=('string','redstone'))
recipe('crank',' L /CWC/ x ',L='lever',x=('cobblestone','stone'))
recipe('lamp',' G /GWG/ C ',qty=2)
recipe('distributor','LLL/CWC/IRI','lever',L='lever')
recipe('cell',' C /RWR/ C ','redstone')
recipe('meter',' G /CWC/ R ','glass')
# Press, basin and sandpaper. A ceramic insulator under a copper sheet,
# a winding on an axle, a ground optical element. No unheated brass.
process('compacting','substrate',['brick','#c:plates/copper','redstone'],'substrate',2)
process('sandpaper_polishing','optic',['glass'],'optic',1)
recipe('winding',' P /PaP/ P ','+copper_sheet',4,a='+shaft')
recipe('fabricator','TPT/HWH/AFR','+copper_sheet')
recipe('generator','HFH/xWx/ARA','furnace',x='furnace')
recipe('charger',' P /FWF/HRH','@winding')
recipe('battery','HFH/rWr/HPH','@winding',r='redstone_block')
recipe('inlet','HPH/lWl/FRF','lightning_rod',l='lightning_rod')
recipe('wind','yAy/FWF/HSH','white_wool',y=tinted(sort='banner'))
recipe('secret','pIp/SpW/pIp','@servo',p=planks)
recipe('lock','HBH/bWb/HSH','@servo',b='iron_bars')
recipe('remote',' l /PWP/ B ','@board',l='lever')
recipe('tuner',' G /NBN/PCP','@board')
recipe('horn',' Xa/PWP/ B ','note_block',X='note_block',a='+andesite_alloy')
recipe('watch',' O /PWP/ B ','@board')
recipe('beam','OTO/PWP/ B ','@board')
recipe('geophone',' x /FWF/HBH','@board',x='stone_pressure_plate')
recipe('sequencer','rqr/PWP/HBH','@board',q='clock',r='repeater')
recipe('shredder','hSh/HWH/ B ','@servo',h='iron_trapdoor')
recipe('lens',' O /GWS/PBP','@optic')
recipe('viewer','GGG/BWB/HPH','@board')
recipe('shutter','HSH/oWo/BbB','@servo',o='obsidian',b='iron_block')
recipe('sluice','xFx/GWG/HBH','bucket',x='+mechanical_pump')
recipe('cistern','HhH/GWG/HhH','+fluid_tank',h='+fluid_tank')
recipe('booster','hFh/ZWZ/xSx','+mechanical_pump',x='+mechanical_pump',h='+fluid_pipe')
write(root/'mixing'/'melt_water.json',dict(type='create:mixing',heat_requirement='heated',
    ingredients=[obj('snow_block')],results=[dict(id='minecraft:water',amount=1000)]))
recipe('diffuser','vtv/SWS/HPB','glass_bottle',v='glass_bottle',t='+fluid_tank')
recipe('mark',' N /PUP/ R ','@radio')
recipe('finder',' lG/HUK/BFH','@radio',l='lightning_rod',K='compass')
recipe('moth',' T /PWP/NUN','@radio')
recipe('dispatch',' l /BWB/PUF','@radio',l='lightning_rod')
recipe('patrol','GqG/BWB/HPH','@board',q='clock')
# Precision line. Existing Create components retain their own production,
# resource and heating requirements. Assembly is the last operation only.
recipe('aerial','ZXZ/ F / U ','+brass_ingot',X='+shaft')
recipe('periscope','OGO/SWS/ZMZ','+precision_mechanism')
recipe('sentry','OXH/SWS/DMZ','+precision_mechanism',X='crossbow')
recipe('last_seal','ZLZ/DWD/oMo','+precision_mechanism',L='lever',o='obsidian')
recipe('solar','GGG/dWd/PDP','daylight_detector',d='daylight_detector')
recipe('turbo','xYx/FWF/HDH','+steam_engine',x='blast_furnace',Y='+steam_engine')
recipe('bank','HcH/DWD/HcH','@driver',c='copper_block')
recipe('drill','XAH/FMH/ LD','+precision_mechanism',X='diamond',L='lever')
recipe('wedge','HSH/ISI/HRH','@servo')
recipe('cladding','ppp/INI','spruce_planks',6,p=planks)
recipe('baffle','yyy/ppp','white_wool',4,p=tuple(tree+'_slab' for tree in wood),y=tinted(sort='wool'))
recipe('steel','HrH/ICI/HrH','+iron_sheet',8,r='iron_bars')
recipe('concrete','xxx/IrI/yyy','iron_bars',8,x=tinted('smooth_stone',sort='concrete'),r='iron_bars',y=tinted('gravel',sort='concrete'))
recipe('composite','HHH/oZo/HHH','+brass_sheet',6,o='obsidian')
recipe('blast_panel','HoH/HZH','+brass_sheet',4,o='obsidian')
# For operators with other machinery already installed. Output per operation
# is lower than a specialised jig or equivalent to the matching press path.
def optional(mod,name,data):
    data['neoforge:conditions']=[{'type':'neoforge:mod_loaded','modid':mod}]
    write(root/'integration'/(name+'.json'),data)
optional('mekanism','infused_board',dict(type='mekanism:metallurgic_infusing',
        chemical_input={'amount':20,'tag':'mekanism:redstone'},
        item_input={'count':1,'item':'frostbases:substrate'},output=mc('@board',2),per_tick_usage=False))
optional('immersiveengineering','wound_shaft',dict(type='minecraft:crafting_shaped',category='redstone',
        pattern=[' x ','xax',' x '],key={'x':obj('immersiveengineering:wire_copper'),'a':obj('+shaft')},
        result=mc('@winding',2)))

# The basin receives a liquid as well as solid reactants. No material is
# interpreted as a potion merely because it was clicked on a diffuser.
def compound(recipe,item,count,solids,fluid='minecraft:water',heat=True):
    mix=dict(type='create:mixing',
        ingredients=[obj(s) for s in solids]+[dict(type='neoforge:single',amount=250,fluid=fluid)],
        results=[mc('@'+item,count)])
    if heat:mix['heat_requirement']='heated'
    write(root/(recipe+'.json'),mix)
compound('mist_dose','mist_dose',4,['charcoal','+wheat_flour','paper'])
compound('resin_dose','resin_dose',3,['#minecraft:spruce_logs','spruce_sapling'])
compound('mixing/bound_resin','resin_dose',6,['#minecraft:spruce_logs','spruce_sapling'],'create:honey')
compound('frost_dose','frost_dose',4,['snowball','ice'],heat=False)

# Three tiny, hand-drawn inventory sprites. Same copper crimp, different
# silhouette, wax and stamp so they remain distinct without colour.
def refills():
    import struct,zlib
    palette={
        '.':'00000000','k':'201920','a':'422c2a','b':'79402b','c':'ba6744','d':'ea9a67',
        'g':'ffdc97','w':'fff8db','s':'f8faf2','l':'b5e5ea','m':'6fb2c7','n':'3d798f',
        't':'275465','f':'243243','o':'952e18','u':'d85317','v':'ff9128','y':'ffc442',
        'e':'655a4a','h':'ccab79','i':'fff2bd','q':'5b271b','x':'155f54','j':'2d9a85'}
    icons={
        'frost_dose':[
        '................',
        '.....kkkkkk.....',
        '....kadggcbk....',
        '....kcbbbbak....',
        '....knwllnnk....',
        '...klwsmlmntk...',
        '..klwmmmmmmntk..',
        '..kwnswmswsmtk..',
        '..klmnsssmmntk..',
        '..klssswsssmnk..',
        '..kmnmsssnnntk..',
        '..kntswnswsmfk..',
        '..ktnmnsmnntfk..',
        '...ktttttttfk...',
        '....kkkkkkkk....',
        '................'],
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
