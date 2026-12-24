"""Compare the release files, the local W11 pair and each disposable QA profile."""
from pathlib import Path
from zipfile import ZipFile
from collections import Counter
import hashlib
import json
import re

HERE = Path(__file__).resolve().parent
PINS = json.loads((HERE/'profiles.json').read_bytes())
ATLAS = 'FrostNorthernAtlas.jar'
CLASS = 'northatlas/SkillData.class'
PATCH_HASH = '9d20430bbc8c12b43216242266aeb2485e9c593ce29f40035f3ac128df60e996'


def require(ok, label):
    if not ok:
        raise ValueError(label)


def sha(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha512').hexdigest()


def unique(rows):
    entries = {}
    for key, value in rows:
        require(key not in entries and Path(key).name == key, 'Duplicate or non-local file '+key)
        entries[key] = value
    return entries


def bundle(folder):
    client, = folder.glob('*.mrpack')
    server, = folder.glob('*Setup.zip')
    with ZipFile(client) as z:
        meta = json.loads(z.read('modrinth.index.json'))
        require(meta['dependencies']['neoforge'] == PINS['neoforge'] and
                meta['dependencies']['minecraft'] == PINS['mc'], 'Loader mismatch')
        shipped = unique((r['path'][5:], r['hashes']['sha512']) for r in meta['files']
                         if r['path'].startswith('mods/') and r['path'].endswith('.jar'))
        embedded = unique((n.rsplit('/',1)[1], hashlib.sha512(z.read(n)).hexdigest())
                          for n in z.namelist() if n.startswith('overrides/mods/') and n.endswith('.jar'))
    with ZipFile(server) as z:
        lock = json.loads(z.read('mods.lock.json'))
        remote = unique((r['file'],r['sha512']) for r in lock)
        jars = unique((n, hashlib.sha512(z.read(n)).hexdigest()) for n in z.namelist()
                      if n.endswith('.jar') and '/' not in n)
    require(remote == shipped and len(remote) == 10, 'Download list differs')
    require(embedded == jars and len(jars) == 14, 'Embedded module mismatch')
    require(not (jars.keys() & remote.keys()), 'Duplicated module')
    return {'client':client.name, 'server':server.name, 'downloaded':remote, 'included':jars}


def skills(jar):
    with ZipFile(jar) as z:
        return {name:hashlib.sha256(z.read(name)).hexdigest() for name in sorted(z.namelist())
                if name.startswith('northatlas/') and name.endswith('.class')
                and name.rsplit('/',1)[1].startswith('Skill')}


CREDIT_CLASS = 'northatlas/SkillEffects.class'
CREDIT_HASH = '86eaf19685bda2754bc8600c5c1a18a6d5e39d36e2516a530b7514eb5876c5ad'


def check_profile(folder, base, profile, client, experience=False):
    expected = base['downloaded'] | base['included']
    for version in profile['both'] + (profile['client'] if client else []):
        dep = PINS['packages'][version]
        expected[dep['file']] = dep['sha512']
    actual = {f.name:sha(f) for f in (folder/'mods').glob('*.jar') if f.name != 'SkillCheck.jar'}
    runtime = folder/'mods'/ATLAS
    if experience:
        before = folder/'before-xp.jar'
        with ZipFile(before) as a, ZipFile(runtime) as b:
            require(a.namelist()==b.namelist(), 'XP patch changed file list')
            changes = [n for n in b.namelist() if a.read(n) != b.read(n)]
            require(changes == [CREDIT_CLASS] and hashlib.sha256(b.read(CREDIT_CLASS)).hexdigest()==CREDIT_HASH,
                    'Unexpected XP patch delta')
        actual[ATLAS] = sha(before)
        runtime = before
    if profile['guard']:
        before = folder/'before-guard.jar'
        actual[ATLAS] = sha(before)
        with ZipFile(before) as a, ZipFile(runtime) as b:
            require(Counter(a.namelist()) == Counter(b.namelist()), 'Guard changed file list')
            changes = [n for n in b.namelist() if a.read(n) != b.read(n)]
            require(changes == [CLASS] and hashlib.sha256(b.read(CLASS)).hexdigest() == PATCH_HASH,
                    'Unexpected guard delta')
    require(actual == expected, str(folder.name)+' differs: '+str(sorted(n for n in actual.keys() | expected.keys()
                                                                    if actual.get(n) != expected.get(n))))
    return len(actual)


def language(path):
    # Count matching keys per bundle, not translated sentences or a quality estimate.
    total = shared = 0
    with ZipFile(path) as z:
        for en in z.namelist():
            if not (en.startswith('assets/') and en.endswith('/lang/en_us.json')):
                continue
            ru = en[:-10]+'ru_ru.json'
            keys = set(json.loads(z.read(en).decode('utf-8-sig')))
            local = set(json.loads(z.read(ru).decode('utf-8-sig'))) if ru in z.namelist() else set()
            total += len(keys)
            shared += len(keys & local)
    return [shared,total]


def audit(root, stock, w11):
    releases = {'orig':bundle(stock),'control':bundle(w11)}
    active = {}
    for key, p in PINS['profiles'].items():
        sides = ['srv'] if key == 'crossfix' else ['srv','ui']
        active[key] = {k:check_profile(root/(k+'-'+key),releases[p['base']],p,k=='ui') for k in sides}
    a, b = [skills(root/('srv-'+k)/'mods'/ATLAS) for k in releases]
    require(a == b and len(a) == 15, 'Skill class list or bytecode differs')
    languages = {}
    for key, dep in PINS['packages'].items():
        path = root/'modules'/dep['file']
        require(sha(path)==dep['sha512'], 'Unknown dependency '+key)
        languages[key] = language(path)
    return {'bundles':releases,'skills':a,'verified':active,'language':languages,
            'guarded':PATCH_HASH,'delta':sorted(name for name,v in releases['orig']['included'].items()
                                               if releases['control']['included'].get(name)!=v)}


def inventory(folder, stock, w11):
    import tomllib
    def jars(path):
        result = {}
        for file in sorted(path.glob('*.jar')):
            if file.name == 'SkillCheck.jar':
                continue
            with ZipFile(file) as z:
                toml, = [k for k in z.namelist() if k.lower() in ('meta-inf/neoforge.mods.toml','meta-inf/mods.toml')]
                mods = tomllib.loads(z.read(toml).decode('utf-8-sig'))['mods']
                result[file.name] = {m['modId']:m.get('version','') for m in mods}
        return result
    versions = {k:jars(folder/('srv-'+k)/'mods') for k in ['orig','control']}
    patterns = {
        'skill':rb'groundwork/SkillBridge|northatlas/Skill|northatlas/ExpeditionPoints',
        'damage':rb'/AttackEntityEvent|/LivingIncomingDamageEvent|/LivingDamageEvent|/ArrowLooseEvent|/LivingExperienceDropEvent',
        'use':rb'/PlayerInteractEvent|/BreakSpeed|/LivingEntityUseItemEvent|/ItemCraftedEvent|/AnvilUpdateEvent',
        'tick':rb'/PlayerTickEvent',
        'input':rb'/KeyMapping|/RegisterKeyMappingsEvent',
    }
    urls = {}
    with ZipFile(next(w11.glob('*Setup.zip'))) as z:
        for record in json.loads(z.read('mods.lock.json')):
            release = re.search('/versions/([^/]+)/',record['url'])
            if release:
                urls[record['file']] = 'https://modrinth.com/mod/'+record['slug']+'/version/'+release[1]
            elif record['slug']=='antique-atlas':
                urls[record['file']] = 'https://www.curseforge.com/minecraft/mc-mods/antique-atlas/files/6849155'
    groups = []
    for key in versions['control']:
        with ZipFile(folder/'srv-control/mods'/key) as z:
            classes = [n for n in z.namelist() if n.endswith('.class')]
            matches = Counter()
            for cls in classes:
                content=z.read(cls)
                for topic,regex in patterns.items():
                    if re.search(regex,content):
                        matches[topic]+=1
            groups.append({'file':key,'source':urls.get(key),'classes':len(classes),'references':matches,
                           'versions':{k:v[key] for k,v in versions.items()}})
    return groups
