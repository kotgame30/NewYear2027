"""Read-only validation of a started 0.9.16 client or server. Run without -O."""
from pathlib import Path
import hashlib,json,sys,zipfile,tomllib,re
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parent/'41-skill-trial'))
import arsenal as a
manifest,root=map(Path,sys.argv[1:])
m=json.loads(manifest.read_bytes())
assert m['version']=='0.9.16' and len(m['mods'])==32
for mod in m['mods']:
    with (root/'mods'/mod['file']).open('rb') as f:
        assert hashlib.file_digest(f,'sha256').hexdigest()==mod['sha256'].lower(),mod['file']
pin=a.LOCK['bothSides']['ynVt8gti']
pack=root/'tacz/tacz_default_gun'
seen=set()
with zipfile.ZipFile(root/'mods'/pin['file'])as z:
    for path in z.namelist():
        if not path.startswith(a.PREFIX) or path.endswith('/'):continue
        k=path[len(a.PREFIX):]
        if not a.keep(k):continue
        seen.add(k)
        raw=z.read(path)
        got=(pack/k).read_bytes()
        if k==a.DRAW:raw=a.draw_sound(raw)
        if k.startswith('data/tacz/data/guns/'):
            expected=a.tune(a.parse(raw),Path(k).stem.removesuffix('_data'))
        elif k.startswith('compat_1_21_1/data/tacz/data/blocks/'):
            expected=a.table(a.parse(raw),Path(k).stem)
        elif k=='data/tacz/recipe_filters/default.json':
            expected=dict(whitelist=['tacz:'+x for x in sorted(a.RECIPES)],blacklist=[])
        else:
            assert raw==got,k
            continue
        assert json.loads(got)==expected,k
assert seen=={f.relative_to(pack).as_posix()for f in pack.rglob('*')if f.is_file()}
assert {f.stem for f in (pack/'data/tacz/index/guns').glob('*.json')}==a.GUNS
for name in ['tacz-pre.toml','tacz-common.toml','tacz-server.toml']:
    expected=tomllib.loads((D/'combat'/name).read_text('utf8'))
    actual=tomllib.loads((root/'config'/name).read_text('utf8'))
    for section,values in expected.items():
        for key,value in values.items():assert actual[section][key]==value,(name,key)
text=(root/'config/bettercombat/server.json5').read_text('utf8')
for key,v in a.LOCK['betterCombatTrial'].items():
    assert re.search('"'+key+r'"\s*:\s*'+json.dumps(v),text),key
print('PASS',len(seen),'pack entries, 32 mods, combat config,',sorted(a.GUNS))
