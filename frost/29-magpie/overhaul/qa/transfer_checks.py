"""Read the pinned reference and exercise rejects in memory or in a private temporary directory."""
from build import OUT,HERE
from relocation import check_entity,verify_sites,REFERENCE,json
from migrate import (Footprint,nbt,BEFORE,GROVE,verify,check_build,
                     check_visitors,ground,TERRAIN_CELLS)
from pathlib import Path
import tempfile,sys

def refused(message,func,*args):
    try:func(*args)
    except (AssertionError,ValueError) as err:
        assert message in str(err),err
        print('REJECT',message)
    else:raise AssertionError(message)

def visitors(tmp):
    folder=tmp/'playerdata'
    folder.mkdir()
    def set_player(x,y,z,dim='minecraft:overworld'):
        f=nbt.File({'Dimension':nbt.String(dim),'Pos':nbt.List[nbt.Double]([x,y,z])})
        f.save(folder/'test.dat')
    for pos in (BEFORE,GROVE):
        set_player(*pos)
        refused('Take every character outside',check_visitors,tmp)
        set_player(*pos,dim='minecraft:the_nether')
        check_visitors(tmp)
    set_player(1680,66,-1571)
    check_visitors(tmp)
    bed=nbt.load(folder/'test.dat')
    for axis,value in zip('XYZ',GROVE):bed['Spawn'+axis]=nbt.Int(value)
    bed.save(folder/'test.dat')
    refused('Take every character outside',check_visitors,tmp)
    set_player(1680,66,-1571)
    check_visitors(tmp)
    print('PASS unchanged spawn outside the work area')
    for pos in (BEFORE,GROVE):
        cart={'Pos':pos,'id':'minecraft:chest_minecart','LootTable':'unchanged'}
        refused('Saved vehicle',check_entity,cart,pos)
        check_entity({**cart,'Pos':[1680,66,-1571]},pos)
    refused('Saved vehicle',check_entity,{'Pos':GROVE,'id':'minecraft:wolf','Owner':[7]},GROVE)
    for kind in ('minecart','boat'):
        refused('Saved vehicle',check_entity,{'Pos':BEFORE,'id':'minecraft:'+kind},BEFORE)
    loose={'Pos':BEFORE,'id':'minecraft:item','Item':{'id':'minecraft:lantern','count':1}}
    check_entity(loose,BEFORE)
    refused('Saved vehicle',check_entity,{**loose,'Thrower':[7]},BEFORE)
    refused('Saved vehicle',check_entity,{**loose,'Item':{'components':{'minecraft:custom_name':'Y'}}},BEFORE)
    stamps=json.loads(REFERENCE.read_bytes())
    verify_sites(stamps.items())
    refused('Changed forest',verify_sites,[(next(iter(stamps)),'0'*64)])

def main():
    source=Path(sys.argv[1]) if len(sys.argv)>1 else Path.home()/'Documents/FW-Return/pairFinal-check/runtime-return/Frost1211'
    assert OUT.is_dir() and OUT.resolve()==HERE.parents[3]/'runs/build'
    assert ground().cell_hash()==TERRAIN_CELLS
    ref=Footprint(source)
    scratch=verify(source,ref)
    assert scratch.fingerprint()==ref.fingerprint()
    # Modify only our parsed array. Nothing in the input world is opened for writing.
    j=len(scratch.values)//2
    orig=scratch.values[j]
    scratch.values[j]=len(scratch.names)
    scratch.names.append('minecraft:diamond_block')
    refused('Refusing to erase unknown construction',check_build,ref,scratch)
    scratch.values[j]=orig
    saved=next(iter(scratch.inventories))
    prop=scratch.block_entities.pop(saved)
    refused('Missing or unexpected inventory',check_build,ref,scratch)
    scratch.block_entities[saved]=prop
    scratch.block_entities[123,9,-91]=nbt.Compound({'id':nbt.String('minecraft:barrel')})
    refused('Unexpected block entities',check_build,ref,scratch)
    del scratch.block_entities[123,9,-91]
    check_build(ref,scratch)
    with tempfile.TemporaryDirectory(dir=OUT) as temp:visitors(Path(temp))
    print('PASS W11 reference, terrain and all fourteen rejections')

if __name__=='__main__':main()
