"""Replay a synthetic 0.9.13 profile across W11, guard and restart in a separate disposable copy."""
from pathlib import Path
import argparse
import shutil
import check
import guard
from integrity import bundle, check_profile, PINS, sha, require

LABELS = ['bridge-before','bridge-up','bridge-guard','bridge-restart']


def launch(root, server, stage, stock, w11):
    dest = root/'bridge'
    require(not dest.exists() and root.is_dir(), 'Use a new rehearsal folder')
    a,b = bundle(stock),bundle(w11)
    check.replay.PORT = 39566
    check.replay.prepare(server,server/'mods',dest)
    check.check_root(dest,False)
    check_profile(dest,a,PINS['profiles']['orig'],False)
    check.play(dest,LABELS[0],False,dest/'libraries')
    for jar,digest in b['included'].items():
        if digest == a['included'].get(jar):
            continue
        target = dest/'mods'/jar
        require(target.resolve().parent==dest/'mods' and target.stat().st_nlink==1 and
                sha(stage/jar)==digest, 'Isolated W11 build expected')
        shutil.copy2(stage/jar,target)
    check_profile(dest,b,PINS['profiles']['control'],False)
    check.play(dest,LABELS[1],False,dest/'libraries')
    guard.build(dest,dest/'libraries',False)
    check_profile(dest,b,PINS['profiles']['fix'],False)
    for label in LABELS[2:]:
        check.play(dest,label,False,dest/'libraries')


if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    for arg in ('root','server','stage','stock','w11'):
        a.add_argument(arg,type=lambda value:Path(value).resolve())
    launch(**vars(a.parse_args()))
