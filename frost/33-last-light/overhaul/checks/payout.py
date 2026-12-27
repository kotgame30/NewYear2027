"""Read disassemblies of the QA target and W11. Compare the entire death/credit path
and the post filters after normalising constant-pool addresses and jump targets."""
from pathlib import Path as P
import re,subprocess as sp,sys,collections

def inspect(jar,cls):
    out=sp.check_output(['javap','-J-Dfile.encoding=UTF-8','-J-Dstdout.encoding=UTF-8','-p','-c','-classpath',jar,'fw.ll.'+cls]).decode('utf8',errors='strict').replace('\r\n','\n')
    sections={}
    for name,body in re.findall(r'(?ms)^  (\S[^\n]+?\([^()\n]*\);)\s*\n    Code:\n(.*?)(?=^  \S|^\}|\Z)',out):
        bytecode=re.findall(r'^\s*(\d+): (.+)$',body,re.M)
        anchor={int(pc):idx for idx,(pc,op) in enumerate(bytecode)}
        values=[]
        for pc,command in bytecode:
            op=re.sub(r'#\d+','#',command)
            op=re.sub(r'\bldc_w\b','ldc',op)
            op=' '.join(op.split())
            parts=op.split()
            if parts[0].startswith(('if','goto')):
                op=parts[0]+' @'+str(anchor[int(parts[1])])
            values.append(op)
        sections[name]=values
    return sections

def verify(rt,patch):
    for cls,names in [('Actor',['die','target','actuallyHurt','receive','hurt','tickDeath']),('Nocturne',['member'])]:
        before,after=[inspect(d/'Nocturne.jar',cls) for d in (rt/'mods',patch)]
        for name in names:
            keys=[key for key in before if ' '+name+'(' in key]
            assert keys and all(before[key] and before[key]==after[key] for key in keys),keys
            if name=='die':assert sum('Returns.victory:' in line for key in keys for line in before[key])==1
            print('PASS',cls+'.'+name,sum(len(before[k]) for k in keys),'instructions')
        if cls=='Actor':
            def grant(code):
                block=[v for k,v in code.items() if ' blockedBy(' in k]
                assert len(block)==1
                body=block[0]
                calls=[i for i,line in enumerate(body) if 'fw/trials/Participation.assist:' in line]
                assert len(calls)==1
                end=calls[0]
                start=next(i for i,s in enumerate(body) if '// Field kind:I' in s)-1
                assert start==0 or (start==6 and 'guarded:' in body[1] and 'java/util/Set.add:' in body[4])
                region=body[start:end+1]
                exits=[int(s.split('@')[1]) for s in region if s.startswith('if')]
                assert len(exits)==3 and len(set(exits))==1 and exits[0]>end
                assert not any('fw/trials/' in s for s in body[end+1:])
                return [re.sub('@[0-9]+','@skip',op) for op in region]
            credit=grant(before)
            assert len(credit)==20 and credit==grant(after)
            print('PASS Actor.blockedBy',len(credit),'instructions for assisted credit, three original exits')
        def uses(table):
            return collections.Counter(s.split('//')[-1] for vals in table.values() for s in vals if 'fw/trials/' in s and '//' in s)
        assert uses(before)==uses(after),cls
    print('PASS identical references to the W11 trials and participation API')

if __name__=='__main__':verify(*map(P,sys.argv[1:3]))
