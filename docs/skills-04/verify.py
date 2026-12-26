"""Read-only checks for the stage 04 decision. Python 3.11+. No game or network access."""
from pathlib import Path
import argparse, collections, csv, hashlib, io, json, re, tomllib, zipfile

HERE = Path(__file__).resolve().parent
AUDIT = HERE.parents[1] / 'frost/36-skill-check'
SPEC = HERE.parent / 'specs/FROST-WAR-PROGRESSION-ROMA.md'
LOCK = json.loads((HERE / 'selection.json').read_text('utf8'))


def require(ok, message):
    if not ok:
        raise ValueError(message)


def table(file):
    with file.open(encoding='utf-8-sig', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def mapping(lock=LOCK):
    spec = SPEC.read_text('utf-8-sig')
    require(hashlib.sha256(spec.encode()).hexdigest() == lock['specLF'], 'Review the revised specification')
    originals = table(AUDIT / 'coverage.tsv')
    special = table(AUDIT / 'special.tsv')
    actual = []
    for line in spec.splitlines():
        if m := re.match(r'^### 4\.(\d+)\. ', line):
            branch, i = int(m[1]), 0
        if m := re.match(r'^- \[([АПСК])\] ([^:]+): (.*)', line):
            i += 1
            actual.append((f'4.{branch}.{i}', m[1], m[2], m[3]))
    require(len(actual) == 127 and [x[:3] for x in actual] == [
        (r['ref'], r['type'], r['name']) for r in originals], 'Mismatch in §4 and P01')
    secrets = re.findall(r'^\*\*(\d\d)\. (.*?)\.\*\* Новое правило:', spec, re.M)
    require(len(secrets) == 16 and [f'5.2.{i}' for i, _ in secrets] == [x['ref'] for x in special], 'Mismatch in §5')
    routes = table(HERE / 'routes.tsv')
    require([r['ref'] for r in routes] == [r['ref'] for r in originals+special], 'Missing, duplicate or reordered entries')
    require([r['name'] for r in routes] == [x[2] for x in actual]+[x[1] for x in secrets], 'Name or reference mismatch')
    legacy = table(HERE / 'legacy.tsv')
    prior = table(AUDIT / 'legacy.tsv')
    require(len(legacy)==16 and [(r['code'], r['title']) for r in legacy]==[
        (r['code'], r['title']) for r in prior], 'Review the existing cards')
    legacy_links = {r['code']: r['ref'] for r in legacy}
    require(legacy_links['SCOUT']=='4.9.1' and legacy_links['BOW']=='—', 'Ambiguous name or weapon match')
    require(all((r['ref']=='—' or r['ref'] in {s[0] for s in actual}) and r['decision'] and r['check']
                for r in legacy), 'Incomplete legacy checks')
    for r in routes:
        require(None not in r and all(x and x.strip() for x in r.values()), 'Invalid row '+r['ref'])
        require(r['strategy'] in ('основа', 'своё', 'связка', 'замена', 'стык'), 'Unknown strategy')
        require(not re.search('Ars Nouveau|Curios|Better Brewing|Simply Swords|SecurityCraft|KeepItSecret',r['provider']), 'Excluded mod required')
    magic = [r for r in routes if r['ref'].startswith('4.4.')]
    require(len(magic) == lock['magicCandidates'] == 13 and lock['magic']=='FROST WAR', 'Wrong magic list')
    require(all('TaCZ' in r['provider'] for r in routes if r['ref'].startswith('4.3.')), 'Review the firearm branch')
    require(lock['stage']=='04' and lock['status']=='approved-for-isolated-tests-only', 'Trial scope changed')
    require(lock['input'] == ['attack', 'I', 'II', 'III'], 'Slot contract')
    require(lock['recommendedFirstSpecialties']==['5.2.11','5.2.09'], 'Review first specialties')
    seen = set()
    tree = {r['ref']:r for r in originals}
    combos = table(HERE / 'pairings.tsv')
    for row in combos:
        a, b = row['base'], row['extension']
        require(a in tree and b in tree and a != b and a not in seen and b not in seen, 'Duplicate grouping '+a)
        require(tree[a]['branch']==tree[b]['branch'] and tree[b]['type'] in 'ПК' and row['idea'], 'Incompatible grouping '+b)
        seen.update((a,b))
    require(len(combos)==27 and len(routes)-len(combos)==116, 'Review grouping count')
    profiles = json.loads((AUDIT/'qa/profiles.json').read_text('utf8'))
    pins, tests = lock['bothSides'], lock['compare']
    combat, gun, names = ['VhIOvcXP','HJZB6bmA','hKRoaPL6'], ['ynVt8gti'], ['PJjgzyOy']
    require(tests == dict(stock=[],tuned=combat,firearms=gun,combined=combat+gun,namesOnlyAB=combat+gun+names), 'Unapproved composition')
    require(set(pins)==set(tests['namesOnlyAB']), 'Unexpected file')
    require(lock['platform']=={'minecraft':profiles['mc'],'neoforge':profiles['neoforge'],'java':profiles['java']}, 'Platform mismatch')
    require(lock['betterCombatTrial']==profiles['profiles']['tuned']['config'], 'Tuning mismatch')
    for k,p in pins.items():
        require(all(p.get(key)==v for key,v in profiles['packages'][k].items()), 'Pin mismatch '+k)
        require(Path(p['file']).name==p['file'] and p['size']>0, 'Invalid artifact')
    for profile, keys in tests.items():
        have={pins[k]['project'] for k in keys}
        require(all(set(pins[k]['requiredProjects'])<=have for k in keys), 'Dependency missing in '+profile)
    omit=lock['notInCombined']
    excluded=sum(omit.values(),[])
    require(len(excluded)==len(set(excluded)) and set(excluded)==set(profiles['packages'])-set(tests['combined']), 'Unaccounted packages')
    require(omit['separateAB']==names and set(omit['comparisonOnly'])=={'QdnXYimH','8lywiRts'}, 'Wrong comparison')
    require(lock['firearms']=={r:{'gun':'tacz:'+g,'ammo':'tacz:'+a} for r,g,a in [
        ('pistol','glock_17','9mm'), ('carbine','sks_tactical','762x39'), ('close','m870','12g')]}, 'Unapproved arsenal')
    return routes,actual,secrets,combos


def sha(path, alg='sha512'):
    with path.open('rb') as f:
        return hashlib.file_digest(f,alg).hexdigest()


def modids(path):
    with zipfile.ZipFile(path) as jar:
        meta = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8-sig'))
        return {m['modId'] for m in meta['mods']}


def arsenal(path):
    prefix='assets/tacz/custom/tacz_default_gun/data/tacz/'
    with zipfile.ZipFile(path) as z:
        def paths(s):
            return [p for p in z.namelist() if p.startswith(prefix+s+'/') and p.endswith('.json')]
        def data(f):
            # The selected files use line comments.
            return json.loads(re.sub(r'(?m)\s*//.*$', '', z.read(prefix+f+'.json').decode('utf-8-sig')))
        require(len([n for n in z.namelist() if n.startswith('data/tacz/recipe/') and n.endswith('.json')])==18,
                'Recheck vanilla recipe count')
        ru = json.loads(z.read('assets/tacz/custom/tacz_default_gun/assets/tacz/lang/ru_ru.json').decode('utf-8-sig'))
        expected = {'glock_17': (400, 7, 0, 50), 'sks_tactical': (510, 12, 0.25, 35), 'm870': (180, 36, 0.25, 18)}
        require([len(paths('recipes/'+k))for k in ('gun','ammo','attachments')]==[70,25,104], 'Gun pack changed')
        require(len(paths('index/guns'))==70,'Gun index changed')
        for role, record in LOCK['firearms'].items():
            gun, ammo = [record[k].split(':')[1] for k in ('gun','ammo')]
            spec = data('data/guns/'+gun+'_data')
            require(spec['ammo']==record['ammo'] and spec['fire_mode']==['semi'], 'Mismatched ammo/mode '+gun)
            require(spec['bullet']['bullet_amount']==(9 if role=='close' else 1), 'Projectile count changed')
            require(ru.get('tacz.gun.'+gun+'.name') and ru.get('tacz.ammo.'+ammo+'.name'), 'Check RU names')
            extra = spec['bullet']['extra_damage']
            actual = (spec['rpm'], extra['damage_adjust'][0]['damage'], extra['armor_ignore'],
                      data('recipes/ammo/'+ammo)['result']['count'])
            require(actual==expected[gun], 'Recheck trial assumptions on '+gun)
            require(data('recipes/gun/'+gun)['result']['id']==record['gun'], 'Missing gun')
            require(data('recipes/ammo/'+ammo)['result']['id']==record['ammo'], 'Missing ammo')
        require(len(paths('data/blocks'))==3 and all(b'tacz:default' in z.read(p) for p in paths('data/blocks')), 'Recheck bench filters')
        require(data('recipe_filters/default')['whitelist']==['^.*$'], 'New default weapon filter')
        require(any(b'tacz:taurus943' in z.read(p) and b'spawn_bonus_chest' in z.read(p) for p in paths('tacz_loot_injectors')), 'Recheck loot')
        require('data/tacz/recipe/gunpowder.json' in z.namelist(), 'Recheck economy')
    print('TaCZ defaults: 70 guns, 25 ammo, 104 attachments. Three valid pairs, three benches, bonus chest rule.')


def locale(path, key):
    expected = {'VhIOvcXP':(43,49), 'ynVt8gti':(798,829), 'HJZB6bmA':(0,0),
                'hKRoaPL6':(49,51), 'PJjgzyOy':(0,3)}
    counts=[0,0]
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if name.endswith('/lang/en_us.json'):
                rname = name.replace('en_us.json','ru_ru.json')
                en = json.loads(z.read(name).decode('utf-8-sig'))
                ru = json.loads(z.read(rname).decode('utf-8-sig')) if rname in z.namelist() else {}
                counts[0] += len(en.keys() & ru.keys())
                counts[1] += len(en)
    require(tuple(counts)==expected[key], 'Review language entries '+key)


def candidate_files(modules):
    primary={'VhIOvcXP':'bettercombat','HJZB6bmA':'playeranimator','hKRoaPL6':'cloth_config',
             'ynVt8gti':'tacz','PJjgzyOy':'keepitsecret'}
    allpins=json.loads((AUDIT/'qa/profiles.json').read_text('utf8'))['packages']
    checked=0
    for key,p in allpins.items():
        path=modules/p['file']
        require(path.is_file(), 'Missing candidate '+key)
        require(sha(path)==p['sha512'], 'File checksum mismatch '+key)
        checked+=1
        if key not in primary:
            continue
        locale(path,key)
        require(path.stat().st_size==LOCK['bothSides'][key]['size'] and primary[key] in modids(path), 'Wrong binary '+key)
        with zipfile.ZipFile(path) as z:
            meta=tomllib.loads(z.read('META-INF/neoforge.mods.toml').decode('utf-8-sig'))
            deps={v['modId'] for v in meta.get('dependencies',{}).get(primary[key],[]) if v.get('type','required').lower()=='required'}
            require(deps-{'minecraft','neoforge'}==({'playeranimator','cloth_config'}if key=='VhIOvcXP'else set()), 'Changed loader dependencies '+key)
        if key=='ynVt8gti':
            arsenal(path)
    print(f'{checked} candidate files verified by SHA-512, locale counts checked for the five trial packages.')



def base_check(bundle, stock, installed):
    hashes=LOCK['baseline']['sha256']
    for file,expected in hashes.items():
        require(sha(bundle/file,'sha256')==expected, 'Unknown White Forest build '+file)
    baseline=json.loads((AUDIT/'results.json').read_text('utf8'))['integrity']['bundles']['orig']
    old={**baseline['included'],**baseline['downloaded']}
    def files(path):
        return {p.name:sha(p) for p in path.glob('*.jar')}
    require(files(stock)==old, 'Old 0.9.13 cache differs from P01')
    paths=[bundle/name for name in hashes]
    with zipfile.ZipFile(next(p for p in paths if p.suffix=='.mrpack')) as c, zipfile.ZipFile(next(p for p in paths if p.suffix=='.zip')) as s:
        meta=json.loads(c.read('modrinth.index.json'))
        require(meta['dependencies']==dict(minecraft='1.21.1',neoforge='21.1.268') and meta['versionId']==LOCK['baseline']['release'], 'Client version mismatch')
        def jars(z,prefix):
            return {f[len(prefix):]:hashlib.sha512(z.read(f)).hexdigest() for f in z.namelist() if f.startswith(prefix) and f.endswith('.jar')}
        local=jars(c,'overrides/mods/')
        require(len(local)==17 and local==jars(s,''), 'Included client/server files differ')
        external={x['path'].split('/')[-1]:x['hashes']['sha512'] for x in meta['files']}
        require(len(external)==10 and external=={x['file']:x['sha512'] for x in json.loads(s.read('mods.lock.json'))}, 'External files differ')
        total={**local,**external}
        require(total==files(installed) and len(total)==27, 'Prepared server mismatch')
        require(set(total)-set(old)=={'Snowroot.jar','Rimewild.jar','FrostWitch.jar'}, 'New JAR list changed')
        book='FrostNorthernAtlas.jar'
        require({f for f in old if old[f]!=total.get(f)}=={book}, 'Archive delta changed')
        with zipfile.ZipFile(stock/book) as prev, zipfile.ZipFile(io.BytesIO(s.read(book))) as now:
            def skills(z):
                return {n:z.read(n) for n in z.namelist() if n.startswith('northatlas/') and 'Skill' in n and n.endswith('.class')}
            require(len(skills(prev))==15 and skills(prev)==skills(now), 'Re-test prior skill classes')
        ids=set()
        for f in total:
            jar=installed/f
            with zipfile.ZipFile(jar)as z:
                if 'META-INF/neoforge.mods.toml' in z.namelist():
                    ids.update(modids(jar))
        require(not ids & {'tacz','bettercombat','playeranimator','cloth_config','keepitsecret'}, 'Top-level dependency already present')
    print('White Forest: 17 bundled + 10 external. 23 old JARs unchanged, 15/15 skill classes equal, no selected top-level ID already present.')


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ['modules','bundle','stock','installed']:
        parser.add_argument('--'+name, type=Path)
    opt=parser.parse_args()
    routes,actual,secrets,combos=mapping()
    print('Spec:',len(actual),'regular,',len(secrets),'hidden. Optional groups:',len(combos))
    print('16 existing cards checked separately. No rank transfers.')
    print('Kinds:',dict(collections.Counter(r[1] for r in actual)))
    if opt.modules:
        candidate_files(opt.modules)
    if any([opt.bundle,opt.stock,opt.installed]):
        require(all([opt.bundle,opt.stock,opt.installed]),'Pass --bundle, --stock and --installed together')
        base_check(opt.bundle,opt.stock,opt.installed)
    print('PASS: static checks only. No installation or runtime tests.')


if __name__=='__main__':
    main()
