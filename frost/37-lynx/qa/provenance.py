"""Verify the exact build of each take. Never relabel a take as a later build."""
from common import *
from verify import digest
from functools import lru_cache
import zipfile

FILES=('BlueTrace.jar','FrostNorth.jar','FrostLynxLab.jar','FrostLynx.jar')
ALLOWED=('assets/fwnorth/distant.bin','assets/fwnorth/distant.csv')
VERSIONS={'36':'faces36/stage','38':'posts38/stage','39':'stage'}
PINS={'36':'c1e5d23240a9729795581c04a6abc88bf807832690eeb52f922c1f988d98e677',
      '38':'b78f2a22c37f335b3a23a7ba7d033c11d9629c2d06c5b2cb0f61af36ac91259f',
      '39':'09aaba7761d0737afde4e56c93bb219fb56b54e80dd971f615940b0ab9108309'}

@lru_cache(None)
def verify(version):
    folder=RUN/VERSIONS[version]
    final=RUN/'stage'
    hashes={n:digest((folder/n).read_bytes())for n in FILES}
    assert hashes['FrostNorth.jar']==PINS[version]
    for n in FILES:
        if n!='FrostNorth.jar':
            assert hashes[n]==digest((final/n).read_bytes())
    with zipfile.ZipFile(folder/'FrostNorth.jar')as a,zipfile.ZipFile(final/'FrostNorth.jar')as b:
        assert sorted(a.namelist())==sorted(set(a.namelist()))==sorted(b.namelist())
        entries={k:digest(a.read(k))for k in sorted(a.namelist())}
        diff=[k for k in entries if a.read(k)!=b.read(k)]
        assert diff==([]if version=='39'else list(ALLOWED)),diff
    return dict(modules=hashes,north_entries=entries,delta_to_39=diff)

def matched(stamp,accepted=('39','38','36')):
    rows=stamp.read_text('ascii').splitlines()
    for v in accepted:
        if PINS[v]+'  FrostNorth.jar'not in rows:continue
        record=verify(v)
        assert rows==[h+'  '+n for n,h in record['modules'].items()],stamp
        return v
    raise AssertionError(stamp)

def publish(folder,tests):
    result={'builds':{},'sessions':{}}
    for f in sorted(list((folder/'survey').glob('*.sha256'))+[folder/(t+'.sha256') for t in tests]):
        tag=f.stem
        if f.read_bytes().splitlines()==(RUN/'awardsW11.sha256').read_bytes().splitlines():
            v='W11'
        else:
            v=matched(f)
            result['builds'][v]=verify(v)
        result['sessions'][tag]={'version':v,'log':digest((RUN/(tag+'.log')).read_bytes()),
                                 'stamp':digest(f.read_bytes())}
    assert result['sessions']['tourDawn']['version']=='39'
    assert result['sessions']['soloDawn']['version']=='38'
    assert result['sessions']['soloReturn']['version']=='36'
    (folder/'revisions.json').write_text(json.dumps(result,indent=2,sort_keys=True)+'\n','ascii')
    print('Verified versions of',len(result['sessions']),'captures and runs')

def geometry(tags):
    import swept,clearance
    builds={t:matched(RUN/t/'client.sha256') for t in tags}
    static=clearance.inspect(clearance.path(RUN),tags)
    moving=swept.audit(tags,False)
    assert len(static['posts'])==6 and len(static['trim'])==17
    assert max(r[-1]for r in static['trim'])<=.055
    margins=moving['deck_and_banners']['margins']
    assert len(margins)==36 and min(margins.values())>.025
    assert moving['counts']['placements']==294 and moving['counts']['animated']==55 and moving['counts']['alternates']==21
    for name,report in [('clearance',static),('swept',moving)]:
        report.update(recorded_on=builds,projected_on='39',contact_free=not report['contacts'])
        print(name,len(report['contacts']),'intersections of player box with visual geometry')
        (RUN/(name+'.json')).write_text(json.dumps(report,indent=2)+'\n','ascii')

if __name__=='__main__':geometry(sys.argv[1:] or ['soloReturn','tourReturn','soloDawn','tourDawn'])
