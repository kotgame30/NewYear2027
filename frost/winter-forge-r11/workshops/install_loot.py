"""Private stage-five installation. Do not mix test worlds and the unplayed server source."""
from loot import *
from install_pair import snapshot
from apply import locked

def review():
    passed=work.parent/'tests'
    sandbox=temp/'sandboxes'
    server=(passed/'BooksDedicated/console.txt').read_text('utf8','replace')
    check('All dimensions are saved'in server and server.count('VERIFIED-WORKSHOP-')==24,'Server check')
    verify(sandbox/'dedloot/server/Frost1211',True)
    client=(passed/'BooksChestDemo/console.txt').read_text('utf8','replace')
    check(all(msg in client for msg in ['RIME DONE','LOOT PASS book picked up, read and blueprint opened',
          'LOOT PASS leaf picked up and cannot unlock chapter','All dimensions are saved']),'Client check')
    first=records()[0]
    played=sandbox/'booksloot/client/saves/RimeBooksChestDemo'
    looted=containers(n.File.parse(io.BytesIO(chunk(played,first))))
    check(len(looted)==2 and all(len(stacks(c))==2 and all(a.startswith('minecraft:')for a,b in stacks(c).values())for c in looted.values()),'Chest after pickup')
    verify(temp/'BooksServer')
    verify(temp/'BooksClient')
    for test,side in [('BooksDedicated','server'),('BooksChestDemo','client')]:
        receipt=json.loads((passed/test/'input.json').read_text('utf8'))
        jar='FrostEye-1.0.0.jar'
        check(receipt['installed'] and receipt['mods'][jar]==digest((lab/side/'mods'/jar).read_bytes()),side)
    print('Verification complete. Both items still absent after saving the test client.')
def deploy():
    review()
    originals={}
    for w in worlds:
        original=json.loads((stage/(w.name+'.json')).read_text())
        check(snapshot(stage/w.name)==original,'Backup mismatch')
        check(snapshot(w)==original,('Save drift',w))
        originals[w]=original
        edits=plan(w,package)
        check(len(edits)==12,w)
        source=temp/('BooksServer' if w.name=='Frost1211' else 'BooksClient')
        for f,(_,new)in edits.items():
            check((source/'region'/f.name).read_bytes()==new,'Unverified destination')
    backup=execute(worlds,package,work/'LootBackups',True)
    check((backup/'verified.txt').read_text()=='36','Incomplete installation')
    for d in json.loads((backup/'manifest.json').read_text('utf8')):
        check(digest((backup/d['copy']).read_bytes())==d['before'],'Original region')
        check(digest(Path(d['path']).read_bytes())==d['after'],'New region')
    paths={'region/'+a['region']for a in records()}
    for w in worlds:
        new=snapshot(w);old=originals[w]
        check(new.keys()==old.keys()and {k for k in old if old[k]!=new[k]}==paths,'Unexpected changes')
        for p in records():
            x,_,z=p['center'];f='region/'+p['region']
            a=(stage/w.name/f).read_bytes();b=(w/f).read_bytes()
            check([j for j in range(1024)if location(a,j)!=location(b,j)]==[x//16%32+32*(z//16%32)],w)
        verify(w)
        (backup/(w.name+'-after.json')).write_text(json.dumps(new))
    print('Verified 3 saves, 12 chunks per save.')
if __name__=='__main__':deploy()
