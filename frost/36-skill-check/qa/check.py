"""Disposable P01 tests on NeoForge 21.1.268. Never deploy the probe."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess as sp
import sys
import time



HERE = Path(__file__).resolve().parent
BASE = HERE.parents[1] / '35-return' / 'qa'
sys.path.insert(0, str(BASE))
import replay
JVM = [
    '-Dfrost.lodge=false', '-Dfrost.magpie=true', '-Dfrost.snowTheatre=true', '-Dfrost.fjord=true',
    '-Dfrost.greenMerchant=true', '-Dfrost.banya=true', '-Dfrost.crowTower=true',
    '-Dfrost.walrus=true', '-Dfrost.beaver=true', '-Dfrost.expand5500=true',
    '-Xms512m', '-Xmx6g', '-XX:ActiveProcessorCount=6', '-Dfile.encoding=UTF-8',
    '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt', 'nogui',
]

def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def compile_probe(root, lib, client, libraries):
    nf = lib/'net/neoforged/neoforge/21.1.268'
    cp = [nf/'neoforge-21.1.268-client.jar', nf/'neoforge-21.1.268-universal.jar',
          lib/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    cp.extend(j for j in sorted(libraries.rglob('*.jar'))
              if not any(k in j.as_posix() for k in ('net/minecraft/server/', 'neoforged/neoforge/21.1.268')))
    cp.extend(j for j in sorted((root/'mods').glob('*.jar')) if j.name != 'SkillCheck.jar')
    if client:
        cp.extend(p for p in (lib/'org/lwjgl').rglob('*.jar') if 'natives' not in p.name)
    require(all(j.is_file() for j in cp), 'Check the NeoForge 21.1.268 libraries')
    args = root/'classpath.txt'
    args.write_text('-cp "' + os.pathsep.join(p.as_posix() for p in cp) + '"', 'utf8')
    extra = []
    if not client:
        for pattern, source in [('tacz-*.jar','Shots'), ('ars_nouveau-*.jar','Spells'),
                                ('bettercombat-*.jar','Melee')]:
            if any((root/'mods').glob(pattern)):
                extra.append(HERE/(source+'.java'))
        if len(extra)==3:
            extra.extend([HERE/'Pairs.java', HERE/'FinalBlow.java'])
        extra.extend([HERE/'Handover.java', HERE/'Interactions.java', HERE/'Books.java'])
    classes = root/'qa-classes'/str(time.time_ns())
    sp.run(['javac', '--release', '21', '-encoding', 'UTF-8', '-proc:none', '@'+str(args),
            '-d', classes, HERE/'Probe.java', HERE/('Display.java' if client else 'Trial.java'), *extra], check=True)
    sp.run(['jar', '--create', '--file', root/'mods/SkillCheck.jar', '-C', classes, '.',
            '-C', HERE/'resources', '.'], check=True)


def demo_args(game, mc):
    lib = mc / "libraries"
    def version(k):return json.loads((mc/'versions'/k/(k+'.json')).read_bytes())
    nf=version('neoforge-21.1.268');mc1=version('1.21.1')
    cp=[];seen=set()
    for v in (nf,mc1):
     for a in v['libraries']:
      if 'rules' in a and any(b.get('os',{}).get('name','windows')!='windows' and b['action']=='allow' for b in a['rules']):continue
      path=a['downloads']['artifact']['path']
      if 'natives-' in path and ('natives-windows' not in path or 'arm64' in path or 'x86' in path):continue
      pair=a['name'].split(':');key=tuple(pair[:2]+pair[3:])
      if key in seen:continue
      seen.add(key)
      if not (lib/path).is_file():print('Missing',path);continue
      cp.append(str(lib/path))
    jvm=[a.replace('${library_directory}',str(lib)).replace('${classpath_separator}',';').replace('${version_name}',nf['id']) for a in nf['arguments']['jvm']]
    return [*JVM[:-2],*jvm,'-cp',';'.join(cp),nf['mainClass'],*nf['arguments']['game'],'--demo','--username','SkillDemo','--accessToken','0','--version',nf['id'],'--gameDir',str(game),'--assetsDir',str(mc/'assets'),'--assetIndex',mc1['assetIndex']['id'],'--width','1360','--height','810']


def check_root(root, client):
    require((root/'.qa-allow').is_file(), 'Not a test runtime')
    if client:
        require((root/'saves/Demo_World/level.dat').is_file() and not (root/'versions').exists(),
                'Only a disposable demo is supported')
        opts = (root/'options.txt').read_text('utf-8-sig')
        require('soundCategory_master:0.0' in opts.splitlines(), 'Use a muted copy')
    else:
        props = (root/'server.properties').read_text('utf-8-sig').splitlines()
        required = {'server-ip=127.0.0.1', 'online-mode=true', 'enforce-secure-profile=true',
                    'enable-rcon=false', 'enable-query=false', 'level-name=Frost1211'}
        require(required <= set(props) and not any((root/'Frost1211/playerdata').glob('*.dat')),
                'Empty authenticated test copy required')
        with socket.socket() as test:
            test.bind(('127.0.0.1', int(next(v.split('=')[1] for v in props if v.startswith('server-port=')))))


def play(root, name, client, libraries):
    check_root(root, client)
    require(re.fullmatch('[a-zA-Z0-9-]+', name), 'Invalid label')
    log = root/(name+'.log')
    require(not log.exists() and not (root/(name+'.ndjson')).exists(), 'Use a fresh label')
    mc = Path(os.environ['APPDATA'])/'.minecraft'
    compile_probe(root, mc/'libraries', client, libraries)
    cmd = ['java', '-Dfw.test.copy='+str(root), '-Dfw.audit='+name]
    cmd.extend(demo_args(root, mc) if client else JVM)
    print('Running', name, flush=True)
    with log.open('xb') as f:
        p = sp.Popen(cmd, cwd=root, stdin=sp.PIPE, stdout=f, stderr=sp.STDOUT,
                     creationflags=getattr(sp, 'CREATE_NO_WINDOW', 0))
        try:
            until = time.monotonic() + 360
            with log.open('rb') as stream:
                while p.poll() is None and time.monotonic() < until:
                    if b'P01 END ' in stream.read() or (root/'stop.qa').exists():
                        break
                    time.sleep(.5)
        finally:
            if p.poll() is None and not client:
                p.stdin.write(b'stop\n')
                p.stdin.flush()
            if p.poll() is None and client and time.monotonic() >= until:
                (root/'stop.qa').touch()
            p.wait(timeout=180)
    output = log.read_text('utf8', errors='replace')
    require(not p.returncode and 'P01 FAIL' not in output and 'P01 END '+name in output
            and 'All dimensions are saved' in output, 'Check '+str(log))

    print('QA done', name, flush=True)


if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    a.add_argument('root', type=Path)
    a.add_argument('label')
    a.add_argument('--client', action='store_true')
    a.add_argument('--libraries', type=Path)
    a.add_argument('--prepare', type=Path, help='Unused isolated test runtime as source')
    a.add_argument('--stage', type=Path)
    a.add_argument('--port', type=int, default=39536)
    args = a.parse_args()
    root = args.root.resolve()
    if args.prepare:
        replay.PORT = args.port
        replay.prepare(args.prepare.resolve(), args.stage.resolve(), root)
    play(root, args.label, args.client, args.libraries or root/'libraries')
