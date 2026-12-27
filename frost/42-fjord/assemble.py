"""W18. Inputs: White Forest distribution, clean installed runtime, three reviewed builds, W11, new staging directory."""
from pathlib import Path
import tempfile,sys,os,json,subprocess,hashlib,zipfile,shutil,types,io
here=Path(__file__).resolve().parent
forest=here.parent/'40-white-forest'
sys.path.insert(0,str(forest/'tools'))
import build,book
from package import merge,sha
def overlay(w):
    # Apply the forest UI adjustments to the W11 screen, retaining its journal callbacks.
    code=(forest/'tools/book.py').read_text('utf8')
    code=code[:code.index("    splice('        else {")]+code[code.index("    sub('    private final int[][] entrances="):]
    scope={'__file__':str(forest/'tools/book.py')}
    exec(compile(code,'book.py','exec'),scope)
    scope['screen'](w)
    f=w/'AtlasScreen.java'
    s=f.read_text('utf8')
    def swap(a,b):
        nonlocal s
        assert s.count(a)==1,a
        s=s.replace(a,b)
    swap('private final ForestPage forest=', 'private boolean forestTab;\n    private final ForestPage forest=')
    swap('else expeditions.render(', 'else if(forestTab)forest.draw(g,font,x+14,top+9,w-28,h-42,px,py);\n        else expeditions.render(')
    swap('tab==2&&forest.link','tab==2&&forestTab&&forest.link')
    swap('tab==2&&expeditions.key','tab==2&&!forestTab&&expeditions.key')
    swap('if(tab==2&&expeditions.click', '''if(tab==2&&button==0&&hit(a,b,x+30,y+3,x+w-12,y+19)){
            boolean choice=a>=x+w/2;
            if(!choice&&forestTab)expeditions.open();
            forestTab=choice;
            return true;
        }
        if(tab==2&&!forestTab&&expeditions.click''')
    swap('if(i==2)expeditions.open();','if(i==2&&!forestTab)expeditions.open();')
    start=s.index('        g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель"')
    end=s.index('\n',s.index('g.drawString(font,TABS[tab]',start))
    s=s[:start]+'''        if(tab==2){
            for(int i=0;i<2;i++){
                int a=i==0?x+30:x+w/2, b=i==0?x+w/2:x+w-12;
                boolean selected=forestTab==(i==1);
                int tone=selected?0xffffda8f:0xffe6d7bd;
                g.fill(a+1,y+3,b-1,y+19,selected?0xff20505b:hit(px,py,a,y+3,b,y+19)?0xff625242:0xff453628);
                if(selected)g.fill(a+1,y+18,b-1,y+19,tone);
                g.drawCenteredString(font,i==0?"Походы":"Белый лес",(a+b)/2,y+7,tone);
            }
        }else{
'''+s[start:end]+'\n        }'+s[end:]
    assert '-429,68,-3308' in s
    f.write_text(s,'utf8')
def assemble(W,B,A,D,G,J,out):
    out.mkdir(exist_ok=False,parents=True)
    for name in ('BlueTrace','FrostNorth','FrostLynxLab','FrostLynx','FrostTrials','FrostTheatre','FrostLastLightDecor','Nocturne'):
        src=A if name.startswith(('Blue','FrostNorth','FrostLynx')) else D if name in ('FrostTrials','FrostTheatre') else G
        shutil.copyfile(src/(name+'.jar'),out/(name+'.jar'))
    with zipfile.ZipFile(next(J.glob('*Setup.zip')))as j,zipfile.ZipFile(next(W.glob('*Setup.zip')))as z:
        def entries(data):
            with zipfile.ZipFile(io.BytesIO(data))as jar:return {k:jar.read(k) for k in jar.namelist() if not k.endswith('/')}
        name='FrostNorthernAtlas.jar'
        data=entries(z.read(name))
        old=entries(j.read(name))
        assert {k for k in old if old[k]!=data.get(k)}=={'northatlas/AtlasScreen.class','northatlas/ExpeditionPoints.class','frostwar-skills.mixins.json'}
        data['northatlas/ExpeditionPoints.class']=old['northatlas/ExpeditionPoints.class']
        q=entries(j.read('FrostTrials.jar'))
        t=entries((out/'FrostTrials.jar').read_bytes())
        assert q.keys()==t.keys() and {k for k in q if t[k]!=q[k]}=={'fw/trials/Dungeon.class'}
        with tempfile.TemporaryDirectory(dir=out)as tmp:
            w=Path(tmp);overlay(w)
            cp=build.classpath(types.SimpleNamespace(minecraft=Path(os.environ['APPDATA'])/'.minecraft',base=B/'mods',libraries=B/'libraries'))
            arg=w/'compile.txt';arg.write_text('-cp "'+cp+os.pathsep+str((out/'FrostTrials.jar').resolve().as_posix())+'"','utf8')
            subprocess.run(['javac','--release','21','-proc:none','-encoding','UTF-8','-d',str(w),'@'+str(arg),str(w/'AtlasScreen.java')],check=True)
            data.update(build.entries(w/'northatlas') and {'northatlas/'+k:v for k,v in build.entries(w/'northatlas').items()})
            build.write(out/name,data)
    print({f.name:sha(f)[:12]for f in out.glob('*.jar')})
if __name__=='__main__':assemble(*map(Path,sys.argv[1:]))
