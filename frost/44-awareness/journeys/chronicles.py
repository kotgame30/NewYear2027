"""Reapply only the four achievement chapters to W18. Existing controller classes are byte-identical."""
import os, json, hashlib, subprocess, sys, tempfile, zipfile
from pathlib import Path
src=Path(__file__).resolve().parent
frost=src.parents[1]
specs=json.loads((src/'marks.json').read_text('utf-8'))
assert [x['key'] for x in specs]==['theatre','watch','glass'] and {len(x['tasks']) for x in specs}=={7}
def quote(s):return json.dumps(s,ensure_ascii=False)
def seq(it):return '{'+','.join(it)+'}'
def gen(p,server):
    fields='package '+('fw.trials' if server else 'northatlas')+';\nimport net.minecraft.resources.ResourceLocation;\n'
    name='RouteKeys' if server else 'TripData'
    if not server:fields+='import net.minecraft.world.item.*;\n'
    fields+='final class '+name+' {\n'
    def add(t,n,v):
        nonlocal fields
        fields+='    static final '+t+' '+n+'='+seq(v)+';\n'
    add('ResourceLocation[][]','KEYS',(seq('ResourceLocation.fromNamespaceAndPath("frosttrials","'+b['key']+'/'+a[0]+'")' for a in b['tasks']) for b in specs))
    if not server:
        for key in ('title','boss','route'):add('String[]',key.upper(),(quote(b[key]) for b in specs))
        for key in ('ink','sky','accent'):add('int[]','ICE' if key=='accent' else key.upper(),(b[key] for b in specs))
        for i,k in ((1,'LABEL'),(2,'GOAL'),(4,'PLACE')):add('String[][]',k,(seq(quote(a[i]) for a in b['tasks']) for b in specs))
        add('ItemStack[][]','ICON',(seq('new ItemStack(Items.'+a[3].upper()+')' for a in b['tasks']) for b in specs))
        add('ResourceLocation[]','FACE',('ResourceLocation.fromNamespaceAndPath("frosttrials","textures/gui/'+b['key']+'.png")' for b in specs))
    (p/(name+'.java')).write_text(fields+'}\n',encoding='utf-8')
def ui(dest):
    # Execute just the source assembler, no deployment, pack downloads or old world builds.
    code=(frost/'42-fjord/assemble.py').read_text('utf8')
    ns={'forest':frost/'40-white-forest'}
    exec(code[code.index('def overlay('):code.index('def assemble(')],ns)
    ns['overlay'](dest)
    path=dest/'AtlasScreen.java'
    s=path.read_text('utf8')
    def part(a,b,t):
        nonlocal s
        start=s.index(a);end=s.index(b,start+len(a));s=s[:start]+t+s[end:]
    def change(a,b):
        nonlocal s
        assert s.count(a)==1,a
        s=s.replace(a,b)
    change('private final fw.trials.ExpeditionPane expeditions=new fw.trials.ExpeditionPane();','private final TripPage journeys=new TripPage();')
    part('        if(tab==2){\n            for(int i=0;i<2;i++){','        g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель"', '        if(tab==2)journeys.tabs(g,font,x,y,w,px,py);\n        else{\n')
    part('        else if(forestTab)forest.draw(', '        for(int i=0;i<5;i++)if(tabHit','        else journeys.draw(g,font,x+14,top+9,w-28,h-42,px,py,entrances);\n')
    part('    private boolean forestTab;', '    private final int[][] entrances=', '')
    change('tab==2&&!forestTab&&expeditions.key(key)','tab==2&&journeys.key(key)')
    part('        if(tab==2&&button==0&&hit(', '        if(tab==3&&quests.click', '        if(tab==2&&journeys.click(a,b,button,x,y,w))return true;\n')
    change('if(i==2&&!forestTab)expeditions.open();','')
    change('tab==2&&forestTab&&forest.link(a,b)','tab==2&&journeys.link(a,b)')
    change('tab==2?3:dungeonAt(a,b)','tab==2?journeys.mapIndex():dungeonAt(a,b)')
    change('                info.add(Component.literal("§7Достижения   §b"+ForestPage.count()+" / "+ForestRecord.IDS.length));\n            }','            }\n            info.add(Component.literal("§7Достижения   §b"+TripPage.countOnMap(dungeon)+" / 7"));')
    assert all(v in s for v in ['-429,68,-3308','3856,124,-64','2168,141,-2783','ForestRecord.ENTRY'])
    path.write_text(s,'utf8')
def payload(b):
    for i,(ident,title,text,icon,_) in enumerate(b['tasks']):
        obj={'criteria':{'visit':{'trigger':'minecraft:impossible'}},'display':{'title':{'text':title},'description':{'text':text},'icon':{'id':'minecraft:'+icon},'show_toast':True,'announce_to_chat':False,'hidden':False,'frame':'challenge' if i==6 else 'goal' if i in (3,4) else 'task'}}
        if i:
            parent=2 if b['key']=='glass' and i==4 else i-1
            obj['parent']='frosttrials:'+b['key']+'/'+b['tasks'][parent][0]
        else:obj['display']['background']='minecraft:textures/block/deepslate_tiles.png'
        yield 'data/frosttrials/advancement/'+b['key']+'/'+ident+'.json',json.dumps(obj,ensure_ascii=False,indent=2).encode()
def build(lab,trials):
    with tempfile.TemporaryDirectory(dir=lab) as tmp:
        tmp=Path(tmp);ui(tmp);gen(tmp,False);gen(tmp,True)
        cp=(lab/'compile.cp').read_text('utf-8-sig').replace('-cp "','-cp "'+trials.resolve().as_posix()+os.pathsep)
        (tmp/'cp').write_text(cp,'utf8')
        for branch,files in [('northatlas',['AtlasScreen','TripPage','TripData']),('fw',['RouteAchievements','RouteKeys'])]:
            sources=[str((src if f in ('RouteAchievements','TripPage') else tmp)/(f+'.java')) for f in files]
            subprocess.run(['javac','--release','21','-proc:none','-encoding','UTF-8','-d',str(lab/'patch' if branch=='northatlas' else tmp),'@'+str(tmp/'cp')]+sources,check=True)
        new={'fw/'+f.relative_to(tmp/'fw').as_posix():f.read_bytes() for f in (tmp/'fw').rglob('*.class')}
        for b in specs:new.update(payload(b))
        assert sum(k.endswith(".json") for k in new)==21 and "fw/trials/RouteAchievements.class" in new and "fw/trials/RouteKeys.class" in new
        with zipfile.ZipFile(trials) as z:
            prev={f.filename:z.read(f) for f in z.infolist() if f.filename not in new}
        if 'fw/trials/RunLedger.class' not in prev:raise ValueError('Missing W11 ledger')
        target=lab/'FrostTrials.jar'
        with zipfile.ZipFile(target,'w',compression=zipfile.ZIP_DEFLATED) as z:
            for k,v in {**prev,**new}.items():z.writestr(k,v)
        with zipfile.ZipFile(target) as z:assert all(z.read(k)==v for k,v in prev.items())
        print('Four native achievement chapters. Added 21 personal goals. Existing entries unchanged:',len(prev))
if __name__=='__main__':build(Path(sys.argv[1]),Path(sys.argv[2]))
