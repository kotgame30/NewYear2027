"""Accelerate only an expired cooldown fixture inside the private, stopped QA server."""
from migrate import book,Footprint,RT,target,nbt,socket,BEFORE,GROVE
import json,sys,time
def expire():
    from build import disposable,PORT
    disposable()
    if not __debug__:raise SystemExit('Run Python without -O')
    assert (RT/'magpie.qa').exists() and target.resolve()==RT/'Frost1211'
    with socket.socket() as test:test.bind(('127.0.0.1',PORT))
    assert 'victory' in book(target)['Done']
    file=target/'data/frost_expeditions.dat'
    a=nbt.load(file)
    site=a['data']['theatre']
    assert int(site['round'])==1 and site['at']>0
    print('QA theatre fixture deadline delta',round(int(site['at'])/1000-time.time(),2),'s')
    site['at']=nbt.Long(int(time.time()*1000)-1500)
    a.save()
def compare(name,base):
    entries=Footprint(target,base).inventories
    assert len(entries)==30
    path=RT.parent/'second-round.json'
    allrows={','.join(map(str,k)):v for k,v in entries.items()}
    if name=='base':
        path.write_text(json.dumps(allrows,sort_keys=True,ensure_ascii=False,indent=2),encoding='utf8')
    else:
        expected=json.loads(path.read_text(encoding='utf8'))
        assert allrows==expected,[k for k in allrows if allrows[k]!=expected[k]]
    print(name,'Round II',len(entries),'stocks PASS')
if __name__=='__main__':
    if sys.argv[1]=='expire':expire()
    else:compare(sys.argv[1],BEFORE if sys.argv[1]=='base' else GROVE)
