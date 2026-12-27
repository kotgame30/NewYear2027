"""Negative boot test on an empty disposable W11 lab. No mutations to the input campaign.
A good run intentionally fails two server starts, before decoding the new build.
"""
import json,sys
from pathlib import Path
from build import RT,OUT,HERE,ORIG,disposable,sha
from server import run
from reset import restore
from snapshot import snapshot
from footprint import Footprint
from stage import guard

world=RT/'Frost1211'

def refuse(tag,expected):
    log=RT.parent/(tag+'.log')
    if log.exists():raise FileExistsError(log)
    try:run(tag)
    except SystemExit as error:
        if error.code!=1:raise
    else:raise AssertionError('The accidental second installation was not prevented')
    text=log.read_text('utf8',errors='replace')
    assert expected in text
    assert not any(token in text for token in ('SNOW MASK decoded','SNOW BUILD ','SNOW FINISH ','SNOW THEATRE READY'))
    assert sha(OUT/ORIG.name)==sha(RT/'mods'/ORIG.name)
    print(tag,'correctly refused, no new mask or writes',flush=True)

def equal(world):
    original=json.loads((HERE.parent/'initial.json').read_bytes())
    assert json.loads(json.dumps(snapshot(world)))==original
    assert len(Footprint(world).inventories)==30
    print('Old site still complete. 30 StageInventory and 2 natural chests identical.',flush=True)

def main():
    guard()
    disposable()
    assert not world.exists(),'Use a new empty QA profile'
    assert len(sys.argv)==4 and sys.argv[3]=='clean' and sys.argv[1].isalnum()
    source=Path(sys.argv[2]).resolve(strict=True)
    tag=sys.argv[1]
    restore(source,world)
    refuse('badanchor'+tag,'Theatre at another site')
    equal(world)
    restore(source,world)
    record=world/'data/frost_snow_play.dat'
    saved=RT/('removed-'+tag+'.dat')
    if saved.exists():raise FileExistsError(saved)
    # Rename only the QA copy. A second boot must still see the physical originals.
    record.rename(saved)
    try:
        refuse('badrecord'+tag,'Theatre still present at')
        assert not record.exists() and sha(saved)==sha(source/'data/frost_snow_play.dat')
    finally:
        if not record.exists():saved.rename(record)
    equal(world)
    print('PASS wrong anchor + missing state')

if __name__=='__main__':main()
