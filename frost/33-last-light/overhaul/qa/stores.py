"""Stopped test client only. Save the contents of a single run before retiring its copy."""
from pathlib import Path as P
import argparse, sys, json, re
qa=P(__file__).parent.resolve()
sys.path.insert(0,str(qa.parent))
from audit import inventory
from verify import compare
from build_d03 import digest

def record(lab,tag,reference=None):
    out=lab/'proof'/tag
    build=json.loads((out/'build.json').read_text('utf8'))
    data=(out/'run.log').read_text('utf8',errors='ignore')
    mode=build['mode']
    game=lab/'client'
    if mode.startswith('secondclock'):
        from rest import keyOf
        stamp=json.loads((out/'clock.json').read_text('utf8'))
        key=keyOf(lab,stamp['tag'])
        assert stamp.get('profile','restClient')==key
        game=lab/key
    save=game/'saves/Demo_World'
    assert (save/'.d03-test').is_file() and ('D03 END ' in data) and 'D03 FAIL' not in data
    assert 'All dimensions are saved' in data and re.search(r'^D03 (COMPLETE|RESPAWN|DISCONNECT) ',data,re.M)
    assert not (out/'inventory.json').exists(),'Evidence for this run was already recorded'
    for jar in ('FrostLastLightDecor.jar','Nocturne.jar'):
        assert build['mods'][jar]==digest(game/'mods'/jar)
    current=inventory(save)
    from checks.companion import ledger
    ledger(save,out,build)
    baseline=json.loads((qa.parent/'baseline.json').read_text('utf8'))['raw']
    original=json.loads((qa.parent/'checks/W11-steam.json').read_text('utf8'))
    bonus=[2095,104,-2827]
    only10=lambda rows:[c for c in rows if c['pos']!=bonus]
    if 'caches' in mode:
        from checks.views import inspect
        views=inspect(data,current,out)
        assert 'D03 COMPLETE ' in data
        (out/'menus.json').write_text(json.dumps(views,indent=2)+'\n','utf8')
        (out/'inventory.json').write_text(json.dumps(current,indent=2,ensure_ascii=False)+'\n','utf8')
        print(tag,'All 10+1 container menus match saved slot NBT',sum(v['slots'] for v in views.values()),'stacks')
        return
    compare(baseline,only10(current))
    want=11 if 'steam' in mode or 'drain=1' in data else 10
    assert len(current)==want,(tag,want,len(current))
    if mode.startswith('second'):
        assert 'D03 ROUND2 ' in data and ('D03 ELAPSED loaded=' if mode.startswith('secondclock') else 'D03 CLOSED round=1') in data
        assert build['stock'] or reference,'Round 2 needs the stock round 2 reference'
        if reference:
            other=lab/'proof'/reference
            rb=json.loads((other/'build.json').read_text('utf8'))
            assert rb['stock'] and rb['mode'].startswith('second')
            compare(json.loads((other/'inventory.json').read_text('utf8')),current)
    else:compare(original if want==11 else baseline,current)
    (out/'inventory.json').write_text(json.dumps(current,indent=2,ensure_ascii=False)+'\n','utf8')
    if mode.endswith('leave'):
        from checks.resume import seal
        seal(save,out)
    print(tag,'NBT PASS',len(current),'containers and',sum(len(r['Items']) for r in current),'stacks',reference or 'W11')

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('tag')
    a.add_argument('--reference')
    record(**vars(a.parse_args()))
