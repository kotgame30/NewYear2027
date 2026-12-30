"""Fast class check with optional QA classes, never modifies active installations."""
from build import *
c=stage/'compile'
c.mkdir(exist_ok=True)
paths=['java',*sys.argv[1:]]
support=[]
if 'qa'in paths:
    from trial import harness
    support=harness()
assert set(paths) <= {'java','qa','client-test','network-test','qa-season'}
with tempfile.TemporaryDirectory(dir=c,prefix='check-') as t:
    data=compile_java([*code(),*support,*[x for k in paths if k!='java' for x in sorted((src/k).rglob('*.java'))if x not in support]],Path(t)/'check')
    print(len(data),'classes compiled')
