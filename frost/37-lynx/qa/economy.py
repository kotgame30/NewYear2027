"""Instruction-level checks of W11 award paths inside otherwise changed classes.
The normal verifier also checks the unchanged tables, files and saved chests.
"""
from common import *
import re

WATCH='fw.lynx.Watch'
CLASSES={WATCH:['eligible','win','importPrevious','restart','tick'],
         'fw.lynx.Lynx':['die'],'fw.lynxlab.Patrol':['die'],'fw.lynxlab.SnowHound':['die']}
def dump(folder):
    files=os.pathsep.join(str(folder/f)for f in ('FrostLynxLab.jar','FrostLynx.jar'))
    out=sp.check_output(['javap','-J-Dstdout.encoding=UTF-8','-J-Dfile.encoding=UTF-8','-p','-c','-classpath',files,*CLASSES])
    text=out.decode('utf8',errors='strict').replace('\r\n','\n')
    methods={}
    for name in CLASSES:
        owner=re.search(r'(?m)^.*? class '+re.escape(name)+r'[^\n]*\n([\s\S]*?)^}',text)
        if not owner:raise ValueError(name)
        for key in CLASSES[name]:
            header=re.escape(key)
            m=re.findall(r'(?m)^  \S[^\n]* '+header+r'\([^\n]*\);\n    Code:\n([\s\S]*?)(?=^  \S|\Z)',owner[1])
            assert len(m)==1,(name,key,len(m))
            body=[]
            for row in m[0].strip().splitlines():
                line,_,operand=row.strip().partition('//')
                if not line.strip():continue
                if '#'in line:
                    # Constant pool positions vary after adding fields/methods.
                    # Retain their full resolved class, method, field or value.
                    assert operand.strip(),line
                    line=re.sub(r'#\d+','#',line)
                body.append(' '.join(line.split())+' '+operand.strip())
                if name==WATCH and key=='tick' and line.endswith('return')and any('prize delivered'in s for s in body):break
            content='\n'.join(body)
            assert body and 'return'in content
            if key=='tick':
                assert all(s in content for s in ('Stash.reward','trace_lynx_paid','prize delivered'))
                key='tick.journalDelivery'
            methods[name+'.'+key]=content
    return methods
def verify(stage,save=None):
    original=dump(BASE/'mods')
    installed=dump(stage)
    results={}
    for key,text in original.items():
        assert installed[key]==text,('W11 award/death method changed',key)
        results[key]=dict(instructions=len(text.splitlines()),sha256=hashlib.sha256(text.encode()).hexdigest())
    for module in ('FrostLynx','BlueTrace','FrostNorth','FrostLynxLab'):
        filename=module+'.jar'
        with zipfile.ZipFile(BASE/'mods'/filename)as ref,zipfile.ZipFile(stage/filename)as actual:
            for k in set(ref.namelist())|set(actual.namelist()):
                record=re.search(r'loot|treasure|supplies|thaw|watch\$record|stash|reward|chest|restock|payout|returns|journal',k,re.I)
                if record or k.startswith('data/')or '/loot_table' in k or '/loot_tables/' in k:
                    assert k in ref.namelist()and ref.read(k)==actual.read(k),(module,k)
    if save:save.write_text(json.dumps(results,indent=2,sort_keys=True)+'\n','ascii')
    print('PASS W11',len(results),'reward and death paths, unchanged game data in all four modules')
if __name__=='__main__':verify(RUN/'stage',RUN/'economy.json')
