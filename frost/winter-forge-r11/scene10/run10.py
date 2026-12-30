"""Isolated Scene 10 smoke checks. Run with tools on PYTHONPATH and WINTER_RELEASE=13.

    python -B scene10/run10.py client view 1728 1080
    python -B scene10/run10.py server boot

Each name is used once. A new name stages a fresh copy; view and boot can be pre-staged.
"""
import argparse
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import time
import zipfile

from build import classpath, compile_java, eye, js, lab, package, record, release, sha, stage
from trial import options, place

work = stage / 'Scene10'
home = work / 'sandboxes'
candidate = work / eye
probe = Path(__file__).resolve().parent / 'probe' / 'VolumeCheck.java'
shots = [rarity + '-' + phase for rarity in ('uncommon', 'rare', 'epic', 'legendary')
         for phase in ('pickup', 'read', 'learned')] + [
             'chest', 'craft', 'rare-start', 'rare-turn', 'legendary-turn', 'known']


def profile(side, job):
    assert release == '13' and work == Path('D:/NewYear2027-ForgeLab/R11/Scene10')
    assert home.resolve() == home == Path(os.environ['WINTER_SANDBOX']).resolve()
    assert lab == Path('E:/NewYear2027/TracksLab')
    assert re.fullmatch('[a-zA-Z0-9_]{1,48}', job) and side in ('client', 'server')
    env, results = home / job / side, work / 'runs' / job
    assert env.resolve() == env and results.resolve() == results
    assert not results.exists(), f'Choose a new job name, {results} is already in use'
    if not env.exists():
        staged = place(side, job)
        assert staged == env
    assert not (env / 'logs').exists(), f'Profile already launched: {env}'
    source = lab / ('client/saves/Demo_World' if side == 'client' else 'server/Frost1211')
    world = (env / 'saves' if side == 'client' else env) / ('Scene' + job)
    assert world.resolve() == world
    if not world.exists():
        shutil.copytree(source, world, ignore=shutil.ignore_patterns('*.old', 'session.lock'))
    assert (world / 'level.dat').is_file() and not (world / 'session.lock').exists()
    assert sha(world / 'level.dat') == sha(source / 'level.dat')
    return env, results, world


def prepare(side, job):
    assert candidate.resolve() == candidate and candidate.is_file()
    digest = sha(candidate)
    assert js(work / 'build.json')['sha256'] == digest
    with zipfile.ZipFile(candidate) as jar:
        assert {'fw/aware/AtlasShelf.class', 'fw/aware/VolumeScene.class'} <= set(jar.namelist())
        assert not any(name.startswith(('fw/aware/VolumeCheck', 'fw/aware/AtlasCheck')) for name in jar.namelist())
    env, results, world = profile(side, job)
    mods = env / 'mods'
    target = mods / eye
    assert target.resolve() == target and target.stat().st_nlink == 1
    expected = js(work / 'baseline.json')[side]
    original = expected.pop(eye)
    assert sha(target) in (original, digest)
    assert {p.name: sha(p) for p in mods.glob('*.jar') if p.name != eye} == expected
    results.mkdir(parents=True)
    if side == 'client':
        deps = [candidate, *(jar for jar in classpath(mods) if jar.name != eye and jar.is_file())]
        mc = Path(os.environ.get('WINTER_MC', Path(os.environ['APPDATA']) / '.minecraft/libraries'))
        for key in ('it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar',
                    'org/openjdk/nashorn/nashorn-core/15.4/nashorn-core-15.4.jar'):
            if (mc / key).is_file() and mc / key not in deps:
                deps.append(mc / key)
        classes = compile_java([probe], results / 'classes', deps)
        assert 'fw/aware/VolumeCheck.class' in classes
        assert all(k.startswith('fw/aware/VolumeCheck') for k in classes)
        package(target, classes, candidate)
        (results / 'screenshots').mkdir()
    else:
        shutil.copyfile(candidate, target)
        assert sha(target) == digest
    record(results / 'info.json', dict(side=side, candidate=digest, tested=sha(target), world=world.name,
                                       mods=expected, probe=sha(probe) if side == 'client' else None))
    print('Testing', side, job, digest, 'in', env, flush=True)
    return env, results, world


def client(job, width, height):
    env, results, _ = prepare('client', job)
    args = (lab / 'client/demo.args').read_text('utf-8-sig').split('"--demo"')[0]
    assert '--launchTarget' in args and 'accessToken' not in args and '--gameDir' not in args
    config = (lab / 'client/options.txt').read_text('utf-8-sig')
    reset = dict(renderDistance=5, simulationDistance=5, maxFps=64, biomeBlendRadius=0,
                 guiScale=int(os.environ.get("ATLAS_SCALE", "3")), fullscreen='false', enableVsync='false', gamma='0.79', renderClouds='"false"',
                 soundCategory_master=1.0, soundDevice='""',
                 pauseOnLostFocus='false', onboardAccessibility='false', hideServerAddress='true',
                 fov='-0.29', bobView='false', entityShadows='true', particles=0, graphicsMode=1,
                 entityDistanceScaling=1.0, fovEffectScale=0.0)
    lines = [s for s in config.splitlines() if s.split(':')[0] not in reset
             and not s.startswith(('lastServer:', 'soundCategory_'))]
    lines += [f'{key}:{value}' for key, value in reset.items()]
    (env / 'options.txt').write_text('\n'.join(lines) + '\n', 'utf8')
    launch = ['--demo', '--username', 'AtlasView', '--accessToken', '0', '--version', 'neoforge-21.1.268',
              '--gameDir', env.as_posix(), '--assetsDir', (Path(os.environ['APPDATA']) / '.minecraft/assets').as_posix(),
              '--assetIndex', '17', '--width', str(width), '--height', str(height)]
    (env / 'forge.args').write_text(args + '\n' + ''.join(f'"{arg}"\n' for arg in launch), 'utf8')
    cmd = ['java', *options(), '-Dscene.dir=' + str(results), '-Dscene.job=' + job, '@forge.args']
    log = results / 'console.txt'
    with log.open('wb') as stream:
        proc = subprocess.Popen(cmd, cwd=env, stdout=stream, stderr=subprocess.STDOUT,
                                env={**os.environ, 'ALSOFT_DRIVERS': 'null'}, creationflags=subprocess.CREATE_NO_WINDOW)
        (results / 'pid').write_text(str(proc.pid))
        try:
            proc.wait(420)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
            trace = log.read_text('utf8', 'replace')
            print('\n'.join(s[-270:] for s in trace.splitlines()
                            if re.search('SCENE10 |Exception: |Error: |/FATAL', s))[-3200:])
    assert proc.returncode == 0 and 'SCENE10 DONE' in trace and 'SCENE10 FAIL' not in trace, log
    expected_shots = ([str(i)+'-'+action for i in [*range(140,159),171,172] for action in ('pickup','read')]
                      if job.startswith('library') else shots)
    for name in expected_shots:
        image = results / 'screenshots' / (name + '.png')
        assert image.stat().st_size > 1000, image
    print('Verified', len(expected_shots), 'screenshots in', results / 'screenshots')


def server(job):
    env, results, world = prepare('server', job)
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    (env / 'server.properties').write_text(f"""server-ip=127.0.0.1
server-port={port}
online-mode=true
enforce-secure-profile=true
enable-query=false
enable-rcon=false
level-name={world.name}
view-distance=3
simulation-distance=3
difficulty=easy
max-tick-time=180000
""", 'ascii')
    flags = ['-Dfrost.' + key + '=true' for key in
             'fjord market.place greenMerchant banya crowTower walrus beaver expand5500 magpie snowTheatre'.split()]
    cmd = ['java', '-Xms1G', '-Xmx5G', *options(), *flags,
           '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt', 'nogui']
    start = time.monotonic()
    log = results / 'console.txt'
    with log.open('wb') as stream:
        proc = subprocess.Popen(cmd, cwd=env, stdin=subprocess.PIPE, stdout=stream,
                                stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
        (results / 'pid').write_text(str(proc.pid))
        try:
            while time.monotonic() - start < 240 and proc.poll() is None:
                time.sleep(.5)
                if 'W11 glass round=' in log.read_text('utf8', 'replace'):
                    break
        finally:
            if proc.poll() is None:
                try:
                    proc.communicate(b'wanderers status\nsave-all flush\nstop\n', timeout=100)
                except subprocess.TimeoutExpired:
                    proc.kill()
                    proc.wait()
                    raise
            trace = log.read_text('utf8', 'replace')
            print('\n'.join(s[-270:] for s in trace.splitlines() if re.search(
                'W11 clear |W11 .*round=|/FATAL|Caused by:|InjectionError|AssertionError|All dimensions are saved', s))[-1920:])
    assert proc.returncode == 0 and 'All dimensions are saved' in trace and 'W11 glass round=' in trace, log
    assert not any('/FATAL]' in s or '/ERROR]' in s and re.search('frosteye|fw[.]aware|scene10', s, re.I)
                   for s in trace.splitlines()), log
    print('Verified clean server stop', job, round(time.monotonic() - start, 1), 'seconds')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('side', choices=('client', 'server'))
    parser.add_argument('job')
    parser.add_argument('width', nargs='?', type=int, default=1728)
    parser.add_argument('height', nargs='?', type=int, default=1080)
    arguments = parser.parse_args()
    if arguments.side == 'client':
        client(arguments.job, arguments.width, arguments.height)
    else:
        server(arguments.job)
