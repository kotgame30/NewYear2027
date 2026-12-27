"""Materialize the clean W11 input in the isolated QA server, with no imported player state."""
from build import *
import socket,shutil
disposable()
pack=Path(sys.argv[1]) if len(sys.argv)>1 else Path.home()/'Documents/FW-Return/pairFinal-check'
assert RT.resolve()==HERE.parents[3]/'runs/server'
with socket.socket() as test:test.bind(('127.0.0.1',PORT))
archive=pack/'Frost1211.zip'
assert sha(archive)=='a4a352010ffd63c53158869b6742e055c9bfdab2ada85f2d8a64be3c7b577ffd'
dst=RT/'Frost1211'
assert not dst.exists()
with zipfile.ZipFile(archive) as z:
    for name in z.namelist():
        assert name.startswith('Frost1211/') and (RT/name).resolve().is_relative_to(dst)
        z.extract(name,RT)
shutil.copy2(pack/'r.4.-6.mca',dst/'region')
shutil.copytree(pack/'aurora',dst/'datapacks/aurora')
path=dst/'frost-outer-lucky.tsv'
lines=path.read_text().splitlines()
for line in (pack/'lucky-moved.tsv').read_text().splitlines():
    parts=line.split('\t')
    key='\t'.join(parts[:4]);assert lines.count(key)==1
    lines[lines.index(key)]='\t'.join([parts[0],*parts[4:]])
path.write_text('\n'.join(lines)+'\n',encoding='ascii')
(dst/'fjord.campaign').write_text('fjord-v1\n',encoding='ascii')
print('Prepared',dst)
