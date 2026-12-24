"""Prepare a private W11 or 0.9.13 test copy using local inputs."""
import shutil
import re

PORT = 39486
MODS = {'BlueTrace', 'FrostLynx', 'FrostLynxLab', 'FrostNorth', 'FrostTheatre',
        'FrostLastLightDecor', 'Nocturne', 'FrostTrials', 'FrostNorthernAtlas'}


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
    require((world/'level.dat').is_file() and (world/'fjord.campaign').exists(), 'Initialize and stop a fresh 0.9.13 test first')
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
    require(len(list((dst/'mods').glob('*.jar'))) == 24, 'Expected exactly 24 production modules')
    (dst/'.qa-allow').touch()
