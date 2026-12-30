"""Apply the last source overlay to the disposable Build-Beaver tree. No Git operations."""
from pathlib import Path
import json,sys
HERE=Path(__file__).resolve().parent

def apply(layer):
    root=Path(layer).resolve()/'groundwork'
    if not (root/'neoforge.mods.toml').is_file() or 'version="0.9.8"' not in (root/'neoforge.mods.toml').read_text('utf8'):
        raise ValueError('FW30 unexpected layer. Reconcile LuckyGroundwork first.')
    if root.is_relative_to(HERE.parent) or root.is_symlink():raise ValueError("Use a disposable source tree")
    new={}
    for rel,patches in json.loads((HERE/'hooks.json').read_text('utf8')).items():
        if not rel.isidentifier():raise ValueError("Bad file id")
        dest=root/(rel+'.java')
        if dest.is_symlink():raise ValueError("Unexpected link")
        s=dest.read_text('utf-8-sig')
        for n,(before,after) in enumerate(patches,1):
            if s.count(before)!=1:raise ValueError('FW30 mismatch '+rel+' #'+str(n))
            s=s.replace(before,after)
        new[dest]=s
    for f in (HERE/'overlay/groundwork').glob('*.java'):
        if not f.stem.isidentifier() or f.is_symlink():raise ValueError("Invalid source name")
        dest=root/f.name
        if dest in new or dest.exists():raise ValueError('Existing class '+f.name)
        new[dest]=f.read_text('utf-8-sig')
    for f,value in new.items():f.write_bytes(value.encode('utf8'))
    print('FW30 source overlay OK',len(new))

if __name__=='__main__':apply(sys.argv[1])
