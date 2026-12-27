"""Audit the transition from the actual archived movie shoot to the delivery.
Pin both versions of the shatter clock classes, compare per-method disassemblies
and check that the only decor change is the two camera exclusion constants.
"""
import json,sys,zipfile,hashlib,struct
from pathlib import Path as P

def digest(file):
    with open(file,'rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
# Verified local W11+D03 builds, same JDK and same QA campaign data.
retiming={
 'Actor':('402c55a8ff285f00d96e0b7f09165e4de5c3f58c6537144e8a7be7de17167bf4','b0a4f3c8274ed080707c27537b5251807f6b4efad4d061b26c44aef701fde4cc',['frame']),
 'Hunt':('490f3e880fbb0e2b2ae9002c7c0cffc1ca8793ec6244dbf856111da3d7602356','732ab6e771eeaf6d151ed69ea49ec344735f2cb32d9ab35f1ca501e5cf8a6a8c',['afterShatter','frame']),
 'Hunt$1':('6e7d448efb4849d43e0ef479cbebb572cda7511672c6abf38c7c1dc48e3d8ab1','54a81d0e5fed6443d203b6d6f031203c688439fca6f1804960ff7edfd83e533e',[]),
 'Visual':('0efa491e7f995c0dfdc04a078c91e0f8db382d4a44309ba65406029678b07377','d3c9fee4781136dfa192a04f4ac90d2d94ba18384281c224304870c836562458',['render'])}
def changed_clock(old,new,key,raw,target):
    sys.path.insert(0,str(P(__file__).parent.resolve()))
    from payout import inspect
    name=P(key).stem
    before,after,methods=retiming[name]
    assert key=='fw/ll/'+name+'.class'
    assert hashlib.sha256(raw).hexdigest()==before and hashlib.sha256(target).hexdigest()==after
    a,b=inspect(old,name),inspect(new,name)
    assert a and not set(a)-set(b)
    changed=sorted(k for k in b if a.get(k)!=b[k])
    assert sorted(k.split('(')[0].split()[-1] for k in changed)==methods
    return dict(pre=before,post=after,methods=changed)
def compare_versions(capture,release):
    results={}
    for name in ['Nocturne.jar','FrostLastLightDecor.jar']:
        old,new=capture/name,release/name
        expected={'fw/ll/GlassBoundary.class'} if name=='Nocturne.jar' else set()
        with zipfile.ZipFile(old) as left,zipfile.ZipFile(new) as right:
            a,b=set(left.namelist()),set(right.namelist())
            sys.path.insert(0,str(P(__file__).parent.resolve()))
            import stairs
            approach=bool(expected and stairs.config in b)
            if approach:expected=stairs.check(left,right,True)-{stairs.descriptor}
            assert len(a)==len(left.namelist()) and len(b)==len(right.namelist())
            assert a and not a-b and b-a==expected
            corrected={};clock={}
            for key in a:
                raw,target=left.read(key),right.read(key)
                if raw==target:continue
                if approach and key==stairs.descriptor:continue
                if expected:
                    clock[key]=changed_clock(old,new,key,raw,target)
                    continue
                assert not expected and key=='fw/orangery/Afterglow.class',(name,key)
                # Compare the entire compiled class, allowing exactly two double values.
                values=[(33.,16.),(-2694.,-2642.)]
                for src,dst in values:
                    x=struct.pack('>d',src)
                    assert raw.count(x)==1
                    raw=raw.replace(x,struct.pack('>d',dst))
                assert raw==target
                corrected[key]=values
            if clock:assert len(clock)==len(retiming)
            if not expected and not corrected:assert digest(old)==digest(new)
            results[name]=dict(capture=digest(old),release=digest(new),identicalEntries=len(a)-len(corrected)-len(clock)-int(approach),approach=approach,added=sorted(expected),clipLimits=corrected,shatterClock=clock)
    return results

if __name__=='__main__':
    data=compare_versions(P(sys.argv[1]),P(sys.argv[2]))
    if len(sys.argv)>3:P(sys.argv[3]).write_text(json.dumps(data,indent=2)+'\n','utf8')
    for jar,v in data.items():print(jar,v['identicalEntries'],'identical entries. Added',v['added'],'Culling',v['clipLimits'],'Clock',sorted(v['shatterClock']))
