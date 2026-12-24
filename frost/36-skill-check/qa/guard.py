"""Rehearse excluding automation from the existing personal skill grants, only on an unused QA copy."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess as sp
import tempfile
import zipfile

from check import HERE, check_root, compile_probe

SOURCE = HERE.parents[1] / '21-wide-atlas' / 'atlas' / 'src' / 'SkillData.java'
OLD = 'return p!=null&&!p.hasDisconnected()'
NEW = 'return p!=null&&!p.isFakePlayer()&&!p.hasDisconnected()'


def edit_single(root, libraries, client, source_path, transform, backup_name):
    binary = 'northatlas/'+source_path.stem+'.class'
    check_root(root, client)
    path = root/'mods/FrostNorthernAtlas.jar'
    backup = root/backup_name
    if backup.exists() or path.is_symlink() or path.stat().st_nlink != 1:
        raise ValueError('Use a new private copy')
    compile_probe(root, Path(os.environ['APPDATA'])/'.minecraft/libraries', client, libraries)
    text = source_path.read_text('utf8')
    with tempfile.TemporaryDirectory(dir=root) as tmp:
        folder = Path(tmp)
        def compile_data(body):
            source = folder/source_path.name
            source.write_text(body, 'utf8')
            sp.run(['javac','--release','21','-encoding','UTF-8','-proc:none',
                    '@'+str(root/'classpath.txt'),'-d',folder,source],check=True)
            return (folder/binary).read_bytes()
        original = compile_data(text)
        guarded = compile_data(transform(text))
        updated = folder/'Atlas.jar'
        with zipfile.ZipFile(path) as old, zipfile.ZipFile(updated,'w') as new:
            if old.read(binary)!=original:
                raise ValueError('Source and runtime differ')
            for n in old.namelist():
                if n.upper().endswith(('.RSA','.DSA','.SF','.EC')):
                    raise ValueError('Refusing to edit a signed module')
                new.writestr(n,guarded if n==binary else old.read(n),compress_type=zipfile.ZIP_DEFLATED)
        with zipfile.ZipFile(path) as old, zipfile.ZipFile(updated) as new:
            diff = [n for n in old.namelist() if old.read(n)!=new.read(n)]
            if old.namelist()!=new.namelist() or diff!=[binary]:
                raise ValueError('Unexpected resource change')
        with backup.open('xb') as copy:
            copy.write(path.read_bytes())
        updated.replace(path)
        print('Only '+source_path.stem+' changed', hashlib.sha256(original).hexdigest(),
              hashlib.sha256(guarded).hexdigest(), flush=True)


def build(root, libraries, client):
    def edit(text):
        if text.count(OLD) != 1:
            raise ValueError('Unexpected skill implementation')
        return text.replace(OLD, NEW)
    edit_single(root, libraries, client, SOURCE, edit, 'before-guard.jar')


if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    a.add_argument('root',type=Path)
    a.add_argument('--client',action='store_true')
    a.add_argument('--libraries',type=Path)
    args = a.parse_args()
    build(args.root.resolve(),args.libraries or args.root.resolve()/'libraries',args.client)
