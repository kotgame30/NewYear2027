"""Reproduce the original W11 build input. No game launches or acceptance changes."""
from pathlib import Path as P
import argparse, json, shutil, subprocess as sp, zipfile
from stage import digest, pins, require

def prepare(dist,source,lab):
    target=lab/'setup'
    require(not target.exists() and all(d not in target.parents for d in (source,dist)),'Use a new private workspace')
    for f,h in pins.items():require(digest(dist/f)==h,'Expected original W11 file '+f)
    require('eula=true' in (source/'eula.txt').read_text('utf-8-sig').splitlines(),'Local W11 acceptance not found')
    java=shutil.which('java.exe')
    shell=shutil.which('pwsh.exe')
    require(java and shell,'PowerShell 7 and JDK 21 must be on PATH')
    name=next(f for f in pins if f.endswith('.zip'))
    target.mkdir(parents=True)
    with zipfile.ZipFile(dist/name) as z:z.extractall(target)
    runtime=target/'runtime-return'
    runtime.mkdir()
    for name in ('eula.txt','frost-1211.marker'):shutil.copyfile(source/name,runtime/name)
    shutil.copytree(source/'libraries',runtime/'libraries')
    (runtime/'mods').mkdir()
    for row in json.loads((target/'mods.lock.json').read_bytes()):
        jar=source/'mods'/row['file']
        require(jar.parent==source/'mods' and digest(jar,'sha512')==row['sha512'],'Missing W11 dependency '+jar.name)
        shutil.copyfile(jar,runtime/'mods'/jar.name)
    sp.run([shell,'-NoProfile','-NonInteractive','-File','./Start-DeepWinter.ps1','-Magpie','-JavaExe',
            java,'-Port','59313','-PrepareOnly'],cwd=target,check=True)
    require(len(list((runtime/'mods').glob('*.jar')))==24,'Incomplete W11 runtime')
    expected=json.loads((P(__file__).parent/'baseline.json').read_text('utf8'))['hashes']
    for name,h in expected.items():require(digest(runtime/name)==h,'W11 mismatch '+name)
    print('W11 prepared',runtime,len(expected),'checksums')

if __name__=='__main__':
    args=argparse.ArgumentParser()
    for name in ('dist','source','lab'):args.add_argument(name,type=P)
    a=args.parse_args()
    prepare(a.dist.resolve(),a.source.resolve(),a.lab.resolve())
