"""W11 integration suite for Fjord Four. See ../CHECKS.md. Never launches the supplied runtime."""
import argparse
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess as sp
import sys
import time

import nbtlib as n

HERE = Path(__file__).resolve().parent
PORT = 39486
JVM = [
    '-Dfrost.market.place=true',
    '-Dfrost.lodge=false', '-Dfrost.magpie=true', '-Dfrost.snowTheatre=true', '-Dfrost.fjord=true',
    '-Dfrost.greenMerchant=true', '-Dfrost.banya=true', '-Dfrost.crowTower=true',
    '-Dfrost.walrus=true', '-Dfrost.beaver=true', '-Dfrost.expand5500=true',
    '-Xms512m', '-Xmx6g', '-XX:ActiveProcessorCount=6', '-Dfile.encoding=UTF-8',
    '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt', 'nogui',
]
MODS = {'BlueTrace', 'FrostLynx', 'FrostLynxLab', 'FrostNorth', 'FrostTheatre',
        'FrostLastLightDecor', 'Nocturne', 'FrostTrials', 'FrostNorthernAtlas'}
SITES = ('theatre', 'watch', 'glass')


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def prepare(src, stage, dst):
    require(not dst.exists() and dst.parent.is_dir(), 'Use a new empty QA location')
    require(src not in dst.parents and stage not in dst.parents, 'Use an isolated sibling')
    properties = (src / 'server.properties').read_text('utf-8-sig')
    controls = {'server-ip=127.0.0.1', 'online-mode=true', 'enforce-secure-profile=true',
                'level-name=Frost1211', 'enable-rcon=false', 'enable-query=false'}
    require(controls <= set(properties.splitlines()), 'Expected the test runtime with loopback and authentication')
    world = src/'Frost1211'
    require((world/'level.dat').is_file() and (world/'fjord.campaign').exists(), 'Initialize and stop a fresh Fjord Four test first')
    require(not any((world/'playerdata').glob('*.dat')) and not (world/'data/frost_expeditions.dat').exists(),
            'Only an unused test world is supported')
    require(all((stage/(name+'.jar')).is_file() for name in MODS), 'Incomplete build')
    ignore = shutil.ignore_patterns('logs', 'usercache.json', 'session.lock', 'ops.json', 'banned-*.json',
                                    'whitelist.json', 'crash-reports', 'playerdata', 'stats', 'advancements')
    shutil.copytree(src, dst, ignore=ignore)
    properties, count = re.subn(r'(?m)^server-port=\d+$', 'server-port='+str(PORT), properties)
    require(count == 1, 'Unexpected test properties')
    (dst/'server.properties').write_text(properties, 'utf8')
    for name in MODS:
        shutil.copy2(stage/(name+'.jar'), dst/'mods')
    require(len(list((dst/'mods').glob('*.jar'))) == 27 + int((dst/'mods/FrostMarket.jar').exists()) + 4 * int(any((dst/'mods').glob('tacz-*.jar'))), 'Unexpected production module count')
    (dst/'.qa-allow').touch()


def compile_probe(root, lib):
    nf = lib/'net/neoforged/neoforge/21.1.268'
    cp = [nf/'neoforge-21.1.268-client.jar', nf/'neoforge-21.1.268-universal.jar',
          lib/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    cp.extend(j for j in sorted((root/'libraries').rglob('*.jar'))
              if not any(k in j.as_posix() for k in ('net/minecraft/server/', 'neoforged/neoforge/21.1.268')))
    cp.extend(sorted((root/'mods').glob('*.jar')))
    require(all(j.is_file() for j in cp), 'Check the NeoForge 21.1.268 libraries')
    args = root/'classpath.txt'
    args.write_text('-cp "' + os.pathsep.join(p.as_posix() for p in cp) + '"', 'utf8')
    classes = root/'probe'
    sp.run(['javac', '--release', '21', '-encoding', 'UTF-8', '-proc:none', '@'+str(args),
            '-d', classes, HERE/'Rehearse.java'], check=True)
    sp.run(['jar', '--create', '--file', root/'mods/Rehearse.jar', '-C', classes, '.',
            '-C', HERE/'resources', '.'], check=True)


def play(root, name):
    require((root/'.qa-allow').is_file(), 'Not a test runtime')
    log = root/(name+'.log')
    with socket.socket() as test:
        test.bind(('127.0.0.1', PORT))
    cmd = ['java', '-Dfw.test.copy='+str(root), '-Drehearse='+name, *JVM]
    print('Running', name, flush=True)
    with log.open('xb') as f:
        p = sp.Popen(cmd, cwd=root, stdin=sp.PIPE, stdout=f, stderr=sp.STDOUT,
                     creationflags=getattr(sp, 'CREATE_NO_WINDOW', 0))
        try:
            until = time.monotonic() + (1800 if name == 'series' else 300)
            with log.open('rb') as stream:
                while p.poll() is None and time.monotonic() < until:
                    if b'W11QA END ' in stream.read() or (root/'stop.qa').exists():
                        break
                    time.sleep(.5)
        finally:
            if p.poll() is None:
                p.stdin.write(b'stop\n')
                p.stdin.flush()
            p.wait(timeout=180)
    output = log.read_text('utf8', errors='replace')
    require(not p.returncode and 'W11QA FAIL' not in output and 'W11QA END '+name in output
            and 'All dimensions are saved' in output, 'Check '+str(log))
    shutil.copytree(root/'Frost1211/data', root/('after-'+name))


def read(root, key):
    return n.load(root/'Frost1211/data'/(key+'.dat'))


def unlock(root):
    # Skip travel in QA. Final arena crossings and all three victory handlers remain real.
    a = read(root, 'frost_snow_play')
    a['data']['Done'] = n.List[n.String](['jump','light1','light2','lights','masks','guard','rest'])
    a['data']['Step'] = n.Int(3)
    a.save()
    a = read(root, 'bluetrace_route')
    for key in ('signal', 'handle', 'cellar', 'sluice', 'weight', 'short', 'wheel', 'pump'):
        a['data'][key] = n.Int(1)
    for key, value in [('hoist_v1',4), ('pressure_v1',8)]:
        a['data'][key] = n.Int(value)
    a.save()
    a = read(root, 'scoreboard')
    scores = a['data']['PlayerScores']
    for key, value in dict(vent=1, heat=1, solved=1, gateTravel=36, mirror1=2, mirror2=3).items():
        for entry in scores:
            if entry['Name'] == key and entry['Objective'] == 'llglass':
                entry['Score'] = n.Int(value)
                break
        else:
            scores.append(n.Compound({'Name':n.String(key), 'Objective':n.String('llglass'),
                                      'Locked':n.Byte(1), 'Score':n.Int(value)}))
    a.save()


def expire(root):
    a = read(root, 'frost_expeditions')
    for key in SITES:
        require(a['data'][key]['at'] > 0, 'Missing timer')
        a['data'][key]['at'] = n.Long(int(time.time()*1000)-15000)
    a.save()


def audit(root, expected):
    a = read(root, 'frost_expeditions')['data']
    pts = read(root, 'frostwar_northern_skills_v1')['data']
    receipt = {int(z['id'][-1]): [k for k in z['quests'] if k.startswith('expedition/')] for z in pts['users']}
    for key in SITES:
        d = a[key]
        require(int(d['first'][-1]) == 1 and d['at'] > 0, 'Champion or cooldown changed')
        clears = {int(m['id'][-1]):int(m['clears']) for m in d['members'] if m['clears'] > 0}
        require(clears == expected, 'Unexpected participation')
        if expected[1] >= 3:
            require(any(int(m['id'][-1]) == 1 and 'edition' in m for m in d['members']), 'Third clear should have an edition')
    for i in expected:
        require(sorted(receipt[i]) == sorted('expedition/'+key for key in SITES), 'Missing or repeated point')
    require(not receipt.get(3), 'Spectator received a point')
    require(bool(a['mail']) == (expected[1] == 1), 'Unexpected unclaimed mail')
    print('Verified private victories and points', expected, flush=True)


def group(src, stage, root, six):
    prepare(src, stage, six)
    shutil.copy2(root/'mods/Rehearse.jar', six/'mods')
    unlock(six)
    play(six, 'crew')
    saved = read(six, 'frost_expeditions')['data']
    who = {int(m['id'][-1]) for m in saved['watch']['members'] if m['clears']}
    require(who == {1, 2, 4, 5} and not saved['mail'], 'Unexpected six-player payout')
    users = read(six, 'frostwar_northern_skills_v1')['data']['users']
    got = {int(z['id'][-1]) for z in users if 'expedition/watch' in z['quests']}
    require(got == who, 'Unexpected six-player points')


def migration(src, stage, root, old):
    prepare(src, stage, old)
    shutil.copy2(root/'mods/Rehearse.jar', old/'mods')
    for name in ('theatre_prizes', 'frostlynx_trace', 'frost_snow_play', 'bluetrace_route', 'scoreboard'):
        shutil.copy2(root/'after-clear'/(name+'.dat'), old/'Frost1211/data')
    a = read(old, 'frostlynx_trace')
    a['data']['paid'] = n.Byte(0)
    a.save()
    a = read(old, 'theatre_prizes')
    a['data']['Victories'][0]['Delivered'] = n.Byte(1)
    a.save()
    play(old, 'legacy')
    unlock(old)
    play(old, 'legacy-restart-late')


def series(src, stage, root, dst, client):
    prepare(src, stage, dst)
    compile_probe(dst, client)
    shutil.copytree(root/'after-clear', dst/'Frost1211/data', dirs_exist_ok=True)
    expire(dst)
    before = read(dst, 'frost_expeditions')['data']
    play(dst, 'series')
    after = read(dst, 'frost_expeditions')['data']
    for key in SITES:
        require(after[key]['round'] == 61 and after[key]['at'] == 0, 'Series ended out of step')
        for field in ('first', 'members'):
            require(before[key][field] == after[key][field], 'Restoration changed '+field)
    require(before['mail'] == after['mail'], 'Restoration changed pending loot')
    print('60 restores per site, credited players and pending mail unchanged', flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('runtime', type=Path)
    parser.add_argument('stage', type=Path)
    parser.add_argument('out', type=Path)
    parser.add_argument('--client', type=Path, default=Path(os.environ.get('APPDATA','~'))/'.minecraft/libraries')
    parser.add_argument('--series', action='store_true', help='also run 60 accelerated resets of each dungeon')
    args = parser.parse_args()
    src, stage, out = [p.resolve() for p in (args.runtime, args.stage, args.out)]
    require(not out.exists() and src not in out.parents and stage not in out.parents, 'Use a new QA directory')
    out.mkdir(parents=True)
    root = out/'three'
    prepare(src, stage, root)
    compile_probe(root, args.client.resolve())
    unlock(root)
    play(root, 'clear')
    audit(root, {1:1, 2:1})
    expire(root)
    a = read(root, 'bluetrace_route')
    a['data']['basin_cache_v1'] = n.Int(1)
    a.save()
    play(root, 'recovery')
    unlock(root)
    play(root, 'repeat')
    audit(root, {1:2, 2:1, 4:1})
    expire(root)
    play(root, 'census')
    unlock(root)
    play(root, 'solo')
    audit(root, {1:3, 2:1, 4:1})
    migration(src, stage, root, out/'migration')
    group(src, stage, root, out/'six')
    puzzle = out/'puzzles'
    prepare(src, stage, puzzle)
    shutil.copy2(root/'mods/Rehearse.jar', puzzle/'mods')
    shutil.copytree(root/'after-clear', puzzle/'Frost1211/data', dirs_exist_ok=True)
    expire(puzzle)
    play(puzzle, 'mechanisms')
    if args.series:
        series(src, stage, root, out/'series', args.client.resolve())
    print('W11 PASS', flush=True)


if __name__ == '__main__':
    main()
