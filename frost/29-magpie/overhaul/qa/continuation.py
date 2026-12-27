"""Validate finishing a previously looted W11 playthrough. Both inputs must be closed."""
from migrate import book,Footprint,RT,target,BEFORE,GROVE,TERRAIN_CELLS,ground
from build import HERE,sha
from ledger import canary
from snapshot import snapshot
import sys,json,re,nbtlib,hashlib
from pathlib import Path
LAB=RT.parent
PRE=HERE.parent/'initial.json'
def contents(root):
    return json.loads(json.dumps(snapshot(root)))
def digest(data):
    return hashlib.sha256(json.dumps(data,sort_keys=True,ensure_ascii=False).encode()).hexdigest()
def compare(source,dest,tag):
    assert tag.isalnum() and tag.startswith('resume')
    with PRE.open('r',encoding='utf8') as f:initial=json.load(f)
    a,b=book(source),book(dest)
    assert int(a['Anchor'])==((1662<<38)|((-1597&0x3ffffff)<<12)|68)
    assert int(b['Anchor'])==((-429<<38)|((-3308&0x3ffffff)<<12)|68)
    before,after=contents(source),contents(dest)
    assert before==after and len(after['containers'])==32
    assert before['seed']==initial['seed']
    changes=[(v,w) for v,w in zip(initial['containers'],before['containers'],strict=True) if v!=w]
    (layout,played),=changes
    assert layout['pos']==[1698,47,-1637] and layout['source'][0]=='springs'
    assert dict(layout,inventory=played['inventory'])==played
    inventory=nbtlib.parse_nbt(layout['inventory'])
    items=inventory['Items']
    removed,=[item for item in items if item['Slot']==4]
    assert int(removed['count'])==2 and removed['id']=='minecraft:lapis_lazuli'
    items.remove(removed)
    assert inventory.snbt()==played['inventory']
    assert len(set(a['Done']))==154 and int(a['Step'])==1 and 'masks' not in a['Done']
    assert len(set(b['Done']))==259 and int(b['Step'])==3 and 'victory' in b['Done']
    assert set(a['Done'])<set(b['Done'])
    assert Footprint(source,BEFORE).inventories==Footprint(dest,GROVE).inventories
    old=Footprint(dest,BEFORE)
    assert old.cell_hash()==TERRAIN_CELLS and not old.inventories and not old.block_entities
    assert not ground().compare(old)
    pledge=nbtlib.load(dest/'data/theatre_prizes.dat')['data']['Victories']
    assert len(pledge)==1 and pledge[0]['Delivered']
    canary(dest)
    trace=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
    final=re.findall(r'^PILOT END route (.*)$',trace,re.M)
    assert len(final)==1 and ' stops=69 ' in final[0] and ' deaths=0 ' in final[0]
    assert trace.count('THEATRE CLEAR victory')==trace.count('W11 clear theatre round=1 shares=1 first=true')==1
    assert set(re.findall(r'SNOW SOLVED (\S+)',trace))==set(b['Done'])-set(a['Done'])
    data=dict(id=tag,sourceNBT=sha(PRE),previousFlags=sorted(a['Done']),afterFlags=sorted(b['Done']),
              maskStep=[1,3],atSpawn=layout['pos'],atGrove=[-393,47,-3348],
              beforePlay=layout['inventory'],takenOnce=removed.snbt(),beforeMove=played['inventory'],
              afterExit=played['inventory'],trace=sha(LAB/(tag+'.log')),stockHash=digest(before),
              afterHash=digest(after),terrain=TERRAIN_CELLS)
    report=LAB/'verified'/(tag+'-save.json')
    text=json.dumps(data,indent=2,ensure_ascii=False)+'\n'
    if report.exists():assert report.read_text('utf8')==text
    else:report.write_text(text,'utf8',newline='\n')
    print('Resumed from Step 1, all 259 flags, Step 3, 30 inventory records match the played W11 save')
if __name__=='__main__':
    compare(Path(sys.argv[1]),Path(sys.argv[3]) if len(sys.argv)>3 else target,sys.argv[2])
