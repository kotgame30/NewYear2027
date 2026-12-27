"""Run the supplied theatre checks with the exact staged play binary."""
from build import *
import re
def run():
    assert OUT.is_dir() and 'runs' in OUT.parts
    suite=sorted((BASE/'checks').glob('*.java'))+sorted((HERE/'checks').glob('*.java'))
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        target=Path(tmp)/'test-bin'
        args=compile_java(suite,target,[target,OUT/ORIG.name,OUT/'FrostTrials.jar'])
        failed=[];runs=0
        for f in suite:
            body=f.read_text('utf8')
            if not re.search(r'static void main\s*\(',body):continue
            klass=re.search(r'package ([\w.]+);',body)[1]+'.'+f.stem
            print('test',klass,flush=True)
            task=subprocess.run(['java','-Dfile.encoding=UTF-8','-XX:ActiveProcessorCount=2','-ea','@'+str(args),klass])
            if task.returncode:failed.append(klass)
            runs+=1
        print('Theatre tests:',runs,'executed',len(failed),'failed',failed,flush=True)
        if failed:raise SystemExit(1)
    subprocess.run([sys.executable,'-B',BASE/'checks/RoomSites.py'],check=True)
if __name__=='__main__':run()
