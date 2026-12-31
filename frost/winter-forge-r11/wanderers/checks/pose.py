"""Isolated test of the actual Java motion curves, without a game window.
Extract the numerical part of the production sources and run it against
the real lists of joint names. Missing joints, NaNs and unbounded values fail.
"""
from pathlib import Path
import os,json,subprocess,re,importlib,sys,math
from pack import kinds
folder=Path(__file__).resolve().parents[1]
src=folder/'src/fw/wander'
work=Path(os.environ['WAND_WORK'])/'swatch/anim'
def prepare():
    work.mkdir(parents=True,exist_ok=True)
    performance=(src/'client/Performance.java').read_text('utf8')
    performance=performance[:performance.index('    static void pose(')]+performance[performance.index('    final Rig rig;'):]
    rig=(src/'client/Rig.java').read_text('utf8')
    rig=rig[rig.index('        float x,y,z'):rig.index('        void draw(PoseStack stack')]
    rig=rig[:rig.index('        Bone(String')]+rig[rig.index('        void reset()'):]
    move=(src/'Move.java').read_text('utf8')
    code='''package fw.wander.client;
import java.util.*;
import static java.lang.Math.*;
import static fw.wander.client.Move.*;
import static fw.wander.client.Performance.*;
'''+performance[performance.index('final class Performance'):]+move[move.index('public enum'):].replace('public enum','enum')+'''
enum Kind {'''+','.join(k.upper()for k in kinds)+'''}
class Rig{
    Map<String,Bone> parts=new LinkedHashMap<>();
    static class Bone{
        float tx,ty,tz,ax,ay,az;
        Bone parent;
'''+rig+'''
    }
    Bone b(String k){return Objects.requireNonNull(parts.get(k),k);}
    public static void main(String[] args)throws Exception{
        Scanner scan=new Scanner(System.in);
        Rig r=new Rig();
        var kind=Kind.valueOf(args[0]);
        int count=Integer.parseInt(scan.nextLine());
        while(count-->0){
            String[] entry=scan.nextLine().split(" ");
            Bone b=new Bone();
            b.parent=r.parts.get(entry[1]);
            b.tx=Float.parseFloat(entry[2]);b.ty=Float.parseFloat(entry[3]);b.tz=Float.parseFloat(entry[4]);
            b.ax=Float.parseFloat(entry[5]);b.ay=Float.parseFloat(entry[6]);b.az=Float.parseFloat(entry[7]);
            r.parts.put(entry[0],b);
        }
        while(scan.hasNextLine()){
            String[] s=scan.nextLine().split(" ");
            r.parts.values().forEach(Bone::reset);
            var anim=new Performance(r,Move.valueOf(s[0]),Double.parseDouble(s[1]),Double.parseDouble(s[2]),Double.parseDouble(s[3]),Double.parseDouble(s[4]),0,0,Double.parseDouble(s[5]),Integer.parseInt(s[6]),Integer.parseInt(s[7]),Boolean.parseBoolean(s[8]));
            anim.animate(kind,0,0,0);
            StringJoiner str=new StringJoiner(",","{","}");
            r.parts.forEach((name,b)->str.add("\\""+name+"\\":[["+b.x+","+b.y+","+b.z+"],["+b.sx+","+b.sy+","+b.sz+"],["+b.rx+","+b.ry+","+b.rz+"],"+(b.hidden?0:b.opacity)+","+b.color+"]"));
            System.out.println(str);
        }
    }
}
'''
    # Include the specialized animation evaluators used by Performance.pose.
    for motion in ('GrouseMotion','BellMotion','DancerMotion','WidowMotion','LynxMotion','SmithMotion','StagMotion','OwlMotion'):
        body=(src/'client'/(motion+'.java')).read_text('utf8')
        code+='\n'+body[body.index('final class '+motion):]
    p=work/'MotionCheck.java'
    if not p.exists()or code!=p.read_text('utf8')or not(work/'fw/wander/client/Rig.class').exists():
        p.write_text(code,encoding='utf8')
        subprocess.run(['javac','-encoding','UTF-8','-d',str(work),str(p)],check=True)
def pose(k,frames,with_color=False):
    prepare()
    r=importlib.import_module('art.'+k).make()
    q=str(len(r.bones))+'\n'+'\n'.join(' '.join(map(str,[b.key,b.parent.key if b.parent else 'none',*b.org,*b.rot]))for b in r.bones)+'\n'+'\n'.join(' '.join(map(str,f))for f in frames)+'\n'
    s=subprocess.run(['java','-cp',str(work),'fw.wander.client.Rig',k.upper()],input=q,text=True,stdout=subprocess.PIPE,check=True)
    out=[json.loads(line) for line in s.stdout.splitlines()]
    assert len(out)==len(frames)
    for p in out:
        for name,(xyz,scale,rot,alpha,color) in p.items():
            assert 0<=color<=0xffffff
            if not with_color:p[name].pop()
            assert all(math.isfinite(x)and abs(x)<6000 for x in xyz+scale+rot+[alpha]),(name,p[name])
            assert min(scale)>=0 and 0<=alpha<=1,(name,p[name])
    return out
if __name__=='__main__':
    from swatch import inspect
    k=sys.argv[1]
    frames=[];angles=[]
    for s in sys.argv[2:]:
        move,f,yaw,*extra=s.split(':')
        angles.append(float(yaw))
        frames.append((move.upper(),22+float(f),f,*([0,2,0,0,0,'false'] if not extra else extra+[0,2,0,0,0,'false'][len(extra):])))
    inspect(k,angles,545,pose(k,frames))
