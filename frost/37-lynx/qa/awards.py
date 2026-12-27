"""First-clear membership, delivery and non-duplication, W11 vs the isolated build."""
from common import *
from telemetry import source
from verify import digest
import re

ROLES={'lead','last','full','absent','idle','left'}
def check(tag,original):
    log=source(tag)
    stamp=(RUN/(tag+'.sha256')).read_text('ascii').splitlines()
    assert len(stamp)==4
    for line in stamp:
        sha,name=line.split('  ')
        assert digest(((BASE/'mods'if original else RUN/'stage')/name).read_bytes())==sha
    assert 'LYS COMPLETE awards'in log and 'LYS FAILED'not in log and 'All dimensions are saved'in log
    assert log.count('BLUE TRACE E1 admitted')==6
    assert log.count('BLUE TRACE E2 victory recorded')==1 and log.count('BLUE TRACE E2 active')==1
    assert len(re.findall(r'W11 clear watch round=1 shares=4 first=true',log))==1
    assert 'full backpack intact until free space'in log
    assert 'only top contributor receives bonus'in log
    hits=re.findall(r'AWARD_HIT FjordTest(\d+) ',log)
    assert hits[:3]==['46','44','43'] and set(hits[3:])=={'11','12'} and hits[-1]=='12',hits
    income={'first':{},'stable':{}}
    for owner,when,bundle in re.findall(r' SHARE (\w+) (first|stable) \{([^}]*)\}',log):
        assert owner not in income[when]and owner in ROLES
        counts={key:int(n)for key,n in re.findall(r'([\w:.-]+)=(\d+)',bundle)}
        income[when][owner]=counts
        if owner in ('idle','left'):assert not counts
        else:
            assert counts['minecraft:golden_carrot']==6 and counts['minecraft:potion']==1
            assert counts['minecraft:spectral_arrow']==18
            assert counts.get('minecraft:diamond',0)==(2 if owner=='lead'else 0)
            assert counts.get('frostlynx:lynx_stash',0)==(1 if owner=='lead'else 0)
            assert counts.get('minecraft:cobblestone',0)==(27*64 if owner=='full'else 0)
    assert income['first']==income['stable'] and set(income['stable'])==ROLES
    return {'tag':tag,'sha256_log':digest((RUN/(tag+'.log')).read_bytes()),'hits':hits,'players':income['first']}

def fixed(test):
    # A sealed folio is a random per-person roll in W11. Retain the result
    # in the report. Compare guaranteed counts for every eligible recipient.
    return {role:{k:v for k,v in bag.items() if not k.endswith(':sealed_folio')}
            for role,bag in test['players'].items()}

def compare(before='awardsW11',after='awardsNew'):
    plain=check(before,True);candidate=check(after,False)
    assert fixed(plain)==fixed(candidate)
    report={'W11':plain,'Lynx':candidate,'comparable':fixed(plain),'variable':'sealed_folio'}
    (RUN/'awards.json').write_text(json.dumps(report,indent=2,sort_keys=True)+'\n','ascii')
    print('PASS 6 admitted, 4 personal shares, one top contributor, one delayed kit and one disconnected recipient, no duplicate')
if __name__=='__main__':compare(*sys.argv[1:])
