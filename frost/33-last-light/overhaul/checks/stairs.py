"""Audit the exact changes needed to register the W11 approach hooks."""
from pathlib import Path as P
from zipfile import ZipFile
from hashlib import sha256
import json
descriptor='META-INF/neoforge.mods.toml'
config='fwnocturne.approach.json'
append=b'\n[[mixins]]\nconfig="fwnocturne.approach.json"\n'
slope={'fw/ll/GlassBoundary.class':'f29e412c05c4f29bcd3c123b6135c5fe5753c0d7f0f47c736250aa772849d527',
       'fw/ll/approach/StairEmber.class':'c0082cfc978efed02c8bd2df35af0904c213d85975298d588047e47f071b5a19',
       'fw/ll/approach/StairFall.class':'f24683819a8a85ed1f2c22a2c3554107759fac8ce3a961abd257d2f73be7af91',
       'fw/ll/approach/StairFlow.class':'803c8030dd282186d03aceca24a2e818e9cb5b2c4ce46ab6d17ed325a6d7b69c',
       'fw/ll/approach/StairPour.class':'1795d40fc4bad2352db324d2b6d220818755bf57bb59e916cfe34ec684952e4d',
       'fw/ll/approach/StairPowder.class':'2b51737a797ca4521ebccd481c7051d2359386f2a7bc713f077acf60356c24fd',
       'fw/ll/approach/StairSpark.class':'8160029b415a83d74e09408590b759c0bc855661643fff99e23ab320fb0977b9',
       config:'5d92514de2cc919e8ce209d2ea8c562efe3b6692f8fac917a3c394c99b901c65'}

def check(old,new,pin=False):
    assert old.read(descriptor)+append==new.read(descriptor)
    parsed=json.loads(new.read(config))
    registered={parsed['package'].replace('.','/')+'/'+c+'.class' for c in parsed['mixins']}
    assert registered==set(slope)-{config,'fw/ll/GlassBoundary.class'}
    assert parsed['injectors']=={'defaultRequire':1} and parsed['required']
    for name,pinned in slope.items():
        assert name in new.namelist()
        if pin:assert sha256(new.read(name)).hexdigest()==pinned,name
    return set(slope)|{descriptor}

def delta(original,release):
    src=original/'Nocturne.jar'
    dest=release/'Nocturne.jar'
    assert sha256(src.read_bytes()).hexdigest()=='cb4ce7f69022cd0f27050c5d54f50f64b79a3eb116eb52ba43f8276a554ceddf'
    assert (original/'FrostLastLightDecor.jar').read_bytes()==(release/'FrostLastLightDecor.jar').read_bytes()
    with ZipFile(src) as orig,ZipFile(dest) as out:
        reviewed=check(orig,out,True)
        assert not set(orig.namelist())-set(out.namelist())
        assert {k for k in out.namelist() if k not in orig.namelist() or orig.read(k)!=out.read(k)}==reviewed
        return dict(previous=sha256(src.read_bytes()).hexdigest(),current=sha256(dest.read_bytes()).hexdigest(),
                    identical=len(out.namelist())-len(reviewed),changes=sorted(reviewed))

if __name__=='__main__':
    import sys
    result=delta(P(sys.argv[1]),P(sys.argv[2]))
    if len(sys.argv)>3:P(sys.argv[3]).write_text(json.dumps(result,indent=2)+'\n','utf8')
    print(result)
