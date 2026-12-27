"""Cross-check real client container menus against a closed QA world. No inventory writes."""
import re
from pathlib import Path as P
import nbtlib
from verify import typed,compare
import json

root=P(__file__).resolve().parents[1]
def inspect(data,saved,folder):
    targets={}
    for line in (root/'qa/stores.txt').read_text('utf8').splitlines():
        ix,x,y,z,*_=line.split()
        if int(ix):targets['box'+ix]=(int(x),int(y),int(z))
    original=json.loads((root/'baseline.json').read_text('utf8'))['raw']
    assert len(targets)==11 and targets['box11']==(2095,104,-2827)
    assert set(targets.values())=={tuple(r['pos']) for r in original}|{targets['box11']}
    actual={tuple(r['pos']):r for r in saved}
    assert len(actual)==len(saved)==11 and actual.keys()==set(targets.values())
    first=json.loads((root/'checks/W11-steam.json').read_text('utf8'))
    compare([v for v in first if tuple(v['pos'])==targets['box11']],[actual[targets['box11']]])
    opened=re.findall(r'^D03 BOX VIEW (box\d+) slots=(\d+) menu=(\d+)$',data,re.M)
    assert [r[0] for r in opened]==list(targets) and len({r[2] for r in opened})==11
    result={}
    for key,count,menu in opened:
        pos=targets[key]
        picks=re.findall(r'^D03 BOX PICK '+key+r' target=([0-9,-]+) range=([.\d]+) face=(\w+) result=(\w+)$',data,re.M)
        assert picks and all(tuple(map(int,p[0].split(',')))==pos and 0<float(p[1])<4.51 for p in picks)
        assert picks[-1][-1] in ('SUCCESS','CONSUME','SUCCESS_NO_ITEM_USED'),picks
        items=[nbtlib.parse_nbt(v) for v in re.findall(r'^D03 BOX ITEM '+key+r' (.+)$',data,re.M)]
        n=nbtlib.parse_nbt(actual[pos]['nbt'])
        assert n['id']=='minecraft:barrel' and 'LootTable' not in n and 'LootTableSeed' not in n
        slots=lambda values:{int(s['Slot']):typed(s) for s in values}
        assert len(slots(items))==len(items)==len(n['Items'])==int(count)
        assert slots(items)==slots(n['Items']),(key,items,n)
        for label in ('approach-','menu-'):assert (folder/(label+key+'.png')).stat().st_size>10000
        result[key]=dict(pos=list(pos),distance=float(picks[-1][1]),face=picks[-1][2],slots=len(items),menu=int(menu))
    return result
