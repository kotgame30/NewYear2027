"""Build a private three-model 1.21.1 pack from the pinned local installation.
No foreign jar is repacked. The official assets stay on the user's machine.
"""
from pathlib import Path, PurePosixPath
import json, re, zipfile, shutil, tomllib, hashlib, os

HERE=Path(__file__).resolve().parent
LOCK=json.loads((HERE.parents[1]/'docs/skills-04/selection.json').read_text('utf8'))
BAL=json.loads((HERE/'balance.json').read_text('utf8'))
GUNS=set(BAL)
AMMO={g['ammo'] for g in BAL.values()}
RECIPES={kind+'/'+item for kind,items in (('gun',GUNS),('ammo',AMMO)) for item in items}
PREFIX='assets/tacz/custom/tacz_default_gun/'
STOCKS={'oem_stock_heavy'}
def require(condition,error):
    if not condition:
        raise ValueError(error)
def encode(data):
    return json.dumps(data,ensure_ascii=False,indent=2)+'\n'
def parse(data):
    return json.loads(re.sub(r'(?m)\s*//.*$', '', data.decode('utf-8-sig')))
def keep(s):
    # Skip unused indices rather than hiding their icons. A stale non-whitelisted
    # weapon should have no server-side gun data, even after a transfer.
    if s.startswith('compat_1_21_1/'):
        s=s[len('compat_1_21_1/'):]
    if not s.startswith('data/tacz/'):
        return True
    s=s[len('data/tacz/'):]
    for k in ('advancements/','advancement/','recipes/','tacz_loot_injectors/'):
        if s.startswith(k):
            return False
    if s.startswith('recipe/'):
        return s[len('recipe/'):-5] in RECIPES
    if s.startswith('tacz_tags/attachments/'):
        return False
    for cat,ids in [('guns',GUNS),('ammo',AMMO),('attachments',STOCKS),('slot_adapters',set())]:
        if s.startswith('index/'+cat+'/'):
            return PurePosixPath(s).stem in ids
        if s.startswith('data/'+cat+'/'):
            return PurePosixPath(s).stem.removesuffix('_data') in ids
    return True

def tune(b,model):
    setting=BAL[model]
    require(b['ammo']=='tacz:'+setting['ammo'] and b['fire_mode']==['semi'],'Unexpected gun')
    b['rpm']=setting['rpm']
    hit=b['bullet']
    hit['damage']=setting['damage'][0][1]
    extra=hit['extra_damage']
    extra['armor_ignore']=setting['armor']
    extra['head_shot_multiplier']=setting['head']
    extra['damage_adjust']=[dict(distance=d,damage=x) for d,x in setting['damage']]
    b['allow_attachment_types']=[]
    if model=='sks_tactical':
        # The SKS model needs a fixed rear stock. No optional upgrades.
        b['builtin_attachments']['stock']['attachments']=['tacz:oem_stock_heavy']
    return b

def table(d,kind):
    d['filter']='tacz:default'
    opts={'pistol':'glock_17','dmr':'sks_tactical','shotgun':'m870'} if kind=='gun_smith_table' else {
         'pd_cartridges':'9mm','ifp_rifle_cartridges':'762x39','shotgun_shells':'12g'}
    if kind=='attachment_workbench':
        return d
    tabs=[x for x in d['tabs'] if x['id'].split(':')[1] in opts]
    require(len(tabs)==3,kind)
    for t in tabs:
        k='GunId' if kind=='gun_smith_table' else 'AmmoId'
        t['icon']['components']['minecraft:custom_data']='{'+k+':"tacz:'+opts[t['id'].split(':')[1]]+'"}'
    d['tabs']=tabs
    return d

CONTROLS=['snowroot:mount','minecraft:barrier','frosttheatre:stage_prop','frosttheatre:prop_cell',
          'create:hand_crank','frostlynx:lynx_stash']
def controls(datapack):
    """Keep RMB available for aim. Let the dedicated interaction key forward an
    ordinary vanilla use to campaign control blocks, including the proxy cells."""
    f=datapack/'data/tacz/tags/block/interact_key/whitelist.json'
    f.parent.mkdir(parents=True,exist_ok=True)
    f.write_text(encode(dict(replace=False,values=CONTROLS)),'utf8')
    return f

# EntityUtil checks the first ray contact relative to the mob's feet.
# In the fallback eyeHeight +/- .25 even a center shot at these small bodies
# is a critical. No head on the putty blob. Give the other three a top band.
HEADS=['fwnocturne:ink [0,0,0,0,0,0]',
       'fwnocturne:bird [-0.31,0.65,-0.31,0.31,0.88,0.31]',
       'frostlynxlab:ice [-0.49,0.68,-0.49,0.49,0.89,0.49]',
       'rimewild:rustle [-0.39,0.60,-0.39,0.39,0.80,0.39]']
def critical_zones(text):
    text,n=re.subn(r'(?m)^(\s*HeadShotAABB\s*=\s*)\[\]$',lambda m:m[1]+json.dumps(HEADS),text)
    require(n==1 and tomllib.loads(text)['misc']['HeadShotAABB']==HEADS,'Unexpected TaCZ headshot schema')
    return text

def configure(dst):
    template=Path(os.environ['FW041_AUDIT'])/'srv-guns/config'
    for fn,options in [('tacz-pre',dict(DefaultPackDebug=True)),
        ('tacz-common',dict(ExplosiveAmmoDestroysBlock=False,ExplosiveAmmoFire=False,
              DestroyGlass=False,IgniteBlock=False,EnableBulletDamageIgnoreList=True)),
        ('tacz-server',dict(EnableCrawl=False,EnableCrawlWithoutGun=False,
              EnableDefaultGunSmithTableFilter=True,ServerShootNetworkCheck=True,ServerShootCooldownCheck=True))]:
        text=(template/(fn+'.toml')).read_text('utf8')
        for key,value in options.items():
            text,n=re.subn(r'(?m)^(\s*'+key+r'\s*=\s*)(true|false)$',lambda m:m[1]+json.dumps(value),text)
            require(n==1,key)
        if fn=='tacz-server':text=critical_zones(text)
        tomllib.loads(text)
        (dst/'config'/(fn+'.toml')).write_text(text,'utf8')
    configure_world(dst)

def configure_world(dst,mods=None):
    world=dst/('Frost1211' if (dst/'server.properties').exists() else 'saves/Demo_World')
    if world.is_dir():
        # Leave vanilla drops and other mods' recipes intact.
        datapack=world/'datapacks/fw041'
        controls(datapack)
        recipes=datapack/'data/tacz/recipe'
        recipes.mkdir(parents=True,exist_ok=True)
        (datapack/'pack.mcmeta').write_text(encode({'pack':{'pack_format':48,'description':'FROST WAR · Ограниченный арсенал'}}),'utf8')
        # Blueprint 8.2.4 ships one unmapped example dimension. Replace this map
        # only for this exact input, where no other mod contributes entries.
        path='data/blueprint/data_maps/dimension/modded_biome_slice_sizes.json'
        sources=[]
        for entry in (mods or dst/'mods').glob('*.jar'):
            with zipfile.ZipFile(entry) as z:
                if path in z.namelist():
                    sources.append(json.loads(z.read(path)))
        if sources==[{'values':{'modid:example':8}}]:
            # The loader resolves keys before merging. Mask the single template file by path.
            meta=datapack/'pack.mcmeta'
            m=json.loads(meta.read_text('utf8'))
            m['filter']={'block':[{'namespace':'blueprint','path':'data_maps/dimension/modded_biome_slice_sizes[.]json'}]}
            meta.write_text(encode(m),'utf8')
        for r in ('gunpowder','attachment_workbench','misc/blood_strike_1'):
            (recipes/r).parent.mkdir(parents=True,exist_ok=True)
            (recipes/(r+'.json')).write_text(encode({'neoforge:conditions':[{'type':'neoforge:false'}]}),'utf8')

DRAW='assets/tacz/animations/glock_17.animation.json'
def draw_sound(data):
    # This animation referred to an absent, unqualified sound. Use the same
    # local draw cue as its own display record. No change to pose or timing.
    old=b'"p24_pi_golf17_stockskel_raise"'
    new=b'"tacz:glock_17/glock17_draw"'
    require(data.count(old)+data.count(new)==1,'Unknown Glock draw animation')
    return data.replace(old,new)

def apply(dst):
    root=Path(os.environ['FW041_ROOT']).resolve()
    require(root in dst.resolve().parents and (dst/'config').is_dir(),'Test destination only')
    pin=LOCK['bothSides']['ynVt8gti']
    jar=dst/'mods'/pin['file']
    with jar.open('rb') as f:
        require(hashlib.file_digest(f,'sha512').hexdigest()==pin['sha512'],'Incorrect archive')
    require({'tacz:'+g:'tacz:'+BAL[g]['ammo'] for g in GUNS}=={x['gun']:x['ammo'] for x in LOCK['firearms'].values()},'Not approved')
    pack=dst/'tacz/tacz_default_gun'
    require(not pack.exists(),'Fresh copy only')
    with zipfile.ZipFile(jar)as z:
        for path in z.namelist():
            if not path.startswith(PREFIX) or path.endswith('/'):
                continue
            s=path[len(PREFIX):]
            if not keep(s):
                continue
            f=(pack/s).resolve()
            require(pack.resolve() in f.parents,'Bad entry')
            f.parent.mkdir(parents=True,exist_ok=True)
            data=z.read(path)
            if s==DRAW:
                data=draw_sound(data)
            if s.startswith('data/tacz/data/guns/'):
                data=encode(tune(parse(data),f.stem.removesuffix('_data'))).encode()
            if s.startswith('compat_1_21_1/data/tacz/data/blocks/'):
                data=encode(table(parse(data),f.stem)).encode()
            if s=='data/tacz/recipe_filters/default.json':
                data=encode(dict(whitelist=['tacz:'+k for k in sorted(RECIPES)],blacklist=[])).encode()
            f.write_bytes(data)
    recipes=pack/'compat_1_21_1/data/tacz/recipe'
    require({x.relative_to(recipes).as_posix()[:-5] for x in recipes.rglob('*.json')}==RECIPES,'Unexpected recipe list')
    configure(dst)
