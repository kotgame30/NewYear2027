"""Copy an artificial baseline world to combined once. Reopen combined without reseeding."""
from bench import *
def main():
    clean=QA/'srv-stock-memory'
    if not clean.exists():
        mk('stock','srv','-memory')
    if not (clean/'bridge-before.ndjson').exists():
        java_set(clean,'bridge-before',['Transfer'])
    check.check_root(clean,False)
    must('P01 END bridge-before' in (clean/'bridge-before.log').read_text('utf8','ignore'),'Baseline not cleanly saved')
    used=QA/'srv-combined-memory'
    if not used.exists():
        used=prepare_fixed('combined','srv','-memory')
        (used/'Frost1211').rename(allowed(used/'new-pristine'))
        shutil.copytree(clean/'Frost1211',used/'Frost1211',ignore=shutil.ignore_patterns('session.lock'))
        shutil.copytree(used/'new-pristine/datapacks/fw041',used/'Frost1211/datapacks/fw041')
    for label in ('bridge-up','bridge-back'):
        if not (used/(label+'.ndjson')).exists():
            java_set(used,label,['Transfer'])
    rows=[]
    for directory,key in [(clean,'bridge-before'),(used,'bridge-up'),(used,'bridge-back')]:
        rows.append([json.loads(x)for x in (directory/(key+'.ndjson')).read_text('utf8').splitlines() if json.loads(x)['test'] in ('inventorySave','handover')])
    must(len(rows[0])==2 and rows[0]==rows[1]==rows[2],'Unexpected change in migration')
    print('Save comparison OK')
if __name__=='__main__':main()
