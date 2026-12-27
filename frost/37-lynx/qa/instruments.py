"""Learn the control logic from the same BlueTrace JAR as the installer.
Use no client hooks, inventory, world, player data or scheduled server calls.
"""
from common import *
import collections,re,tempfile
from verify import digest

def tables():
    jars=sorted((RUN/'stage').glob('*.jar'))
    assert len(jars)==4
    links=[*jars,*(j for j in cp() if j.name not in {f.name for f in jars})]
    with tempfile.TemporaryDirectory(dir=RUN) as scratch:
        d=P(scratch)
        compile_java(HERE/'instruments',d,classpath=links)
        arg=d/'args.txt'
        arg.write_text('-cp "'+os.pathsep.join(p.as_posix() for p in (d,*links))+'"','utf8')
        output=sp.check_output(['java','-XX:ActiveProcessorCount=2','@'+str(arg),'trace.Instruments'],
                               cwd=d,creationflags=sp.CREATE_NO_WINDOW).decode('utf8',errors='replace')
    steps=dict(pressure={},balance={})
    starts=[]; lamps=[[]for _ in range(4)]
    for line in output.splitlines():
        if not re.match('^(round|pressure|balance|echo) ',line):continue
        mode,*words=line.split()
        i,*values=map(int,words)
        if mode=='round':
            assert i==len(starts)+1
            starts.append([values[0],0,values[1]])
        elif mode=='echo':
            n,side,a,b=values
            assert n==len(lamps[i-1])and [a,b][int(side>0)]==n+1 and [a,b][int(side<0)]==0
            lamps[i-1].append(dict(side=side,go=[a,b]))
        else:steps[mode][i]=values
    assert len(starts)==4 and all(len(q)==4 for q in lamps)
    assert set(steps['pressure'])==set(range(8)) and set(steps['balance'])==set(range(-3,4))
    # Solve from every possible current state, including wrong first moves.
    def paths(key,goal):
        moves=steps[key]
        hint={}
        for start in moves:
            todo=collections.deque([(start,[])])
            seen=set()
            while todo:
                state,chain=todo.popleft()
                if state in seen:continue
                if state==goal:
                    hint[start]=chain;break
                seen.add(state)
                for i,n in enumerate(moves[state]):todo.append((n,chain+[i]))
            assert start in hint and len(hint[start])<=6
        return hint
    solution=[paths('pressure',7),None,paths('balance',0)]
    assert len({tuple(s)for s in starts})==4
    return dict(starts=starts,lamps=lamps,steps=steps,solution=solution,
                sha256=digest((RUN/'stage/BlueTrace.jar').read_bytes()))
def page(target):
    raw=tables()
    frame=(HERE/'instruments.html').read_text('utf8')
    content=frame.replace('@@TABLES@@',json.dumps(raw,separators=(',',':')))
    assert '@@'not in content
    for name in ('C5a','D1b','D7a'):
        assert (target.parent/'after'/(name+'.png')).stat().st_size>10000
    target.mkdir(exist_ok=True)
    (target/'instruments.html').write_text(content,'utf8')
    (target/'instruments.json').write_text(json.dumps(raw,indent=2)+'\n','ascii')
    print('PASS 8 pressure states, 7 weight positions and four rotation patterns. Derived from',raw['sha256'])
if __name__=='__main__':print(tables()['starts'])
