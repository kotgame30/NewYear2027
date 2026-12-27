"""Read only. Produce an offline index only after a byte-for-byte four-way comparison."""
import json,sys,nbtlib
from common import HERE,RUN
from verify import inv,digest,W11

ROOM={
 'arsenal':('A4','Оружейная','Сундук у западной стены'),
 'hatch':('B7','Погреб','Люк оставлен пустым, как в W11'),
 'locker':('B3','Спальный корпус','Сундук у коек'),
 'closet':('B6','Кладовая','Сундук у полок'),
 'basin_cache_v1':('C2','Замёрзший резервуар','Сундук после шести огней'),
 'relic':('C4','Насосная','Боковой отсек с припасами')}
def scan(test='stockReturn'):
    assert test.isalnum()
    start=RUN/'before'
    def same(file):
        raw=(start/file).read_bytes()
        assert raw==(RUN/'after'/file).read_bytes(),file
        if file in W11:assert digest(raw)==W11[file]
        return json.loads(raw)
    world=same('storage.json')
    luck=same('lucky.json')
    presets=same('deferred.json')
    assert set(presets)==set(ROOM)
    stock=(RUN/'stockW11.snbt').read_bytes()
    inv(start,stock)
    assert digest(stock)==W11['stockW11.snbt']
    for name in ('stockW11b',test,test+'b'):
        assert stock==(RUN/(name+'.snbt')).read_bytes(),name
    openings={}
    for line in stock.decode().splitlines():
        obj=nbtlib.parse_nbt(line)
        openings[tuple(int(obj[k])for k in 'xyz')]=obj,line
    named=[]
    for key,(tag,name,desc) in ROOM.items():
        x,y,z,items=presets[key]
        compound,line=openings.pop((x,y,z))
        assert not any(k in compound for k in ('LootTable','LootTableSeed'))
        assert {k for k in compound}==set('xyz')|{'Items','id'}
        named.append(dict(tag=tag,name=name,note=desc,pos=[x,y,z],id=str(compound['id']),
                          kind=key,items=items,nbt=line,seed=None,table=None))
    assert not openings
    for entry in world:
        obj=nbtlib.parse_nbt(entry['nbt'])
        assert entry['id']==str(obj['id'])
        if 'LootTableSeed'in obj:
            assert entry['seed']==int(obj['LootTableSeed'])
            # JS Number must never round 64-bit seeds or turn missing into zero.
            entry['seed']=str(entry['seed'])
        else:assert entry['seed']is None
        assert entry['table']==(str(obj['LootTable'])if 'LootTable'in obj else None)
        assert entry['items'] in ('[]',None) and ('Items'in obj)==(entry['items']is not None)
        if 'Items' in obj:assert len(obj['Items'])==0
    lucky=[dict(pos=p[:3],id=p[3],kind='block')for p in luck]
    assert (len(named),len(world),len(lucky))==(6,92,19)
    content=dict(pages=[named,world,lucky],signatures=[W11[k]for k in ('stockW11.snbt','storage.json','lucky.json')])
    if (RUN/'repeat.json').exists():
        from retention import inspect,position,slots
        evidence=inspect()
        second={}
        for raw in (RUN/'savedLynx.snbt').read_text('utf8').splitlines():
            obj=nbtlib.parse_nbt(raw)
            assert 'LootTable'not in obj and 'LootTableSeed'not in obj
            after={str(i):[str(v['id']).split(':')[-1],int(v['count'])]for i,v in slots(obj).items()}
            second[position(obj)]=(after,raw)
        cards=[]
        for panel in named:
            items,line=second[tuple(panel['pos'])]
            diff=evidence['containers'][panel['kind']]
            cards.append(dict(panel,items=items,nbt=line,new=diff['added_by_w11']))
        content['round2']=dict(named=cards,digest=evidence['second_sha256'],held=evidence['slots_held'],filled=evidence['w11_filled'])
    return content
def make(test='stockReturn',destination=None):
    data=scan(test)
    html=(HERE/'inventory.html').read_text('utf8')
    content=html.replace('__DATA__',json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('</','<\\/'))
    target=destination or RUN/'FrostWar-Lynx-Loot.html'
    target.write_text(content,'utf8')
    print('PASS 6 + 92 + 19. All four openings and both inventories match W11.',target)
if __name__=='__main__':make(*sys.argv[1:])
