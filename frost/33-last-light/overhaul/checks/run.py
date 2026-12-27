from pathlib import Path as P
import os,sys,subprocess as sp,tempfile
here=P(__file__).resolve().parent
sys.path.insert(0,str(here.parent))
from build_d03 import cp,compile_java
root=here.parents[2]
rt,patch=[P(i).resolve() for i in sys.argv[1:3]]
suite=[root/'34-three-trials/checks/AfterLight.java',root/'35-return/checks/ReturnGlass.java',*sorted(here.glob('*.java'))]
with tempfile.TemporaryDirectory(dir=patch) as tmp:
    d=P(tmp)
    args=compile_java(suite,[d,*sorted(patch.glob('*.jar')),*cp(rt,P(os.environ['APPDATA'])/'.minecraft/libraries')],d)
    for f in suite:
        cls=('fw.orangery.' if f.stem=='GlassAssets' else 'fw.ll.')+f.stem
        sp.run(['java','-ea','@'+str(args),cls],cwd=d,check=True)
        print(cls,'passed',flush=True)
