"""A matched pair of local client fixtures, after the official dedicated world bootstrap.
Keep the playable copy, the launcher and the stock control free of QA code."""
from bench import *
from kit import bindcheck
def prepare(kind,label='-campaign'):
    source=USE/'Server'
    check_props(source)
    port=int(re.search(r'(?m)^server-port=(\d+)$',(source/'server.properties').read_text('utf8')).group(1))
    bindcheck(port)
    world=source/'Frost1211'
    must((world/'data/frost_snow_play.dat').is_file() and not any((world/'playerdata').glob('*')),'Need unused dedicated world')
    assert kind in ('stock','combined')
    q=mk(kind,'ui',label)
    r=q/'saves/Demo_World'
    # Pristine template is kept aside. Use a copy of the exact same saved
    # terrain on both sides, with the per-test recipe filter only for TaCZ.
    r.rename(allowed(q/'pre-bootstrap'))
    excluded=['session.lock','playerdata','advancements','stats']
    if kind=='stock':excluded+=['fw041']
    shutil.copytree(world,r,ignore=shutil.ignore_patterns(*excluded))
    if kind=='combined':
        cp(USE/'Guest/servers.dat',q/'servers.dat')
        cp(USE/'Guest/mods/FrostNorthernAtlas.jar',q/'mods/FrostNorthernAtlas.jar')
    must(len(list((q/'mods').glob('*.jar')))==(31 if kind=='combined' else 27),'QA mod must be separate')
    return q
if __name__=='__main__':
    for profile in sys.argv[1:]: prepare(*profile.split(':',1))
