package fw.forestproof;
import static fw.forestproof.ForestProof.*;
import static fw.forestproof.Probe.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.item.*;
import net.minecraft.server.level.*;

final class Checks {
    static int errors,success,commands;
    static List<String> report=new ArrayList<>();
    static Deque<Runnable> jobs=new ArrayDeque<>();
    static boolean began=false;
    static int delay;
    static boolean back=MODE.equals("reload");
    static final String[] STAVES={"dawn","crown","night"};
    static void println(String s){report.add(s);log(s);}
    static void ck(boolean ok,String label){if(ok)success++;else errors++;println((ok?"OK ":"FAIL ")+label);}
    static void add(int ticks,Runnable job){jobs.add(()->{delay=ticks;job.run();});}
    static void area(String k){
        add(35,()->{var v=keys.get(k).center();
            p.setGameMode(GameType.SPECTATOR);fly(v.add(0,4,0),v);
        });
    }
    static void testPos(String k,int t){
        int actual=value(l,k);
        ck(actual==t,k+" = "+actual+" expected "+t);
        if(!keys.get(k).motion().isEmpty()){
            int miss=0,all=0;
            for(var pt:keys.get(k).motion()){
                var q=l.getBlockState(pt);all++;
                if(!q.hasProperty(BEAT)||q.getValue(BEAT)!=t)miss++;
            }
            ck(miss==0,k+" moving cells "+(all-miss)+"/"+all);
        }
    }
    static boolean open(String k){
        var v=keys.get(k).center();
        var box=new AABB(v.x-.2999,v.y+.003,v.z-.2999,v.x+.2999,v.y+1.79,v.z+.2999);
        if(k.equals("cascade")||k.equals("vigil")||k.equals("secret"))box=box.inflate(1.34,0,0);
        else box=box.inflate(0,0,1.34);
        return !l.getBlockCollisions(p,box).iterator().hasNext();
    }
    record Target(Vec3 stand,Vec3 at,BlockHitResult hit,double cost){}
    static Target target(String k){
        var key=keys.get(k);var v=key.center();
        Target best=null;List<Vec3> aims=new ArrayList<>();
        for(var s:click.entrySet()){
            if(!s.getValue().equals(k))continue;
            var at=BlockPos.of(s.getKey());
            var shape=l.getBlockState(at).getShape(l,at);
            if(shape.isEmpty())continue;
            aims.add(shape.bounds().getCenter().add(at.getX(),at.getY(),at.getZ()));
        }
        for(int x=(int)Math.floor(v.x)-4;x<=Math.floor(v.x)+4;x++)
        for(int z=(int)Math.floor(v.z)-4;z<=Math.floor(v.z)+4;z++){
            double d=Math.hypot(x+.5-v.x,z+.5-v.z);
            if(d<1.75||d>4.1)continue;
            for(double y=v.y-1.5;y<=v.y+1.51;y+=.5){
                Vec3 stand=new Vec3(x+.5,y,z+.5),eye=stand.add(0,1.62,0);
                if(Walk.solid(Walk.player(stand))||!Walk.solid(Walk.player(stand).move(0,-.013,0)))continue;
                if(l.getBlockState(BlockPos.containing(stand.add(0,-.05,0))).is(of("mount")))continue;
                for(Vec3 dest:aims){
                    if(eye.distanceTo(dest)>4.47)continue;
                    double angle=k.equals("secret")?Math.max(0,v.x-eye.x):k.startsWith("lock")?Math.max(0,v.z-eye.z):List.of(STAVES).contains(k)?Math.max(0,eye.z-v.z):0;
                    double cost=Math.abs(d-2.95)+2*Math.abs(y-v.y)+angle*3+Math.abs(dest.y-v.y-(k.startsWith("chest")?.57:1.28));
                    if(best!=null&&cost>=best.cost)continue;
                    var aim=l.clip(new ClipContext(eye,dest,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                    if(aim.getType()!=HitResult.Type.BLOCK||!k.equals(click.get(aim.getBlockPos().asLong())))continue;
                    best=new Target(stand,dest,aim,cost);
                }
            }
        }
        return best;
    }
    static void face(Vec3 eye,Vec3 aim){
        angle=71;fly(eye,aim);
    }
    static void reach(String k){
        survival();
        Target g=target(k);
        ck(g!=null,"floor ray "+k+(g!=null?" from "+g.stand+" to "+g.hit.getBlockPos():""));
        if(g==null)return;
        face(g.stand.add(0,p.getEyeHeight(),0),g.at);
        p.getAbilities().flying=false;p.onUpdateAbilities();
    }
    static void use(String k){
        var eye=p.getEyePosition();
        Target g=target(k);
        if(g==null){ck(false,"no hit "+k);return;}
        var hit=l.clip(new ClipContext(eye,g.at,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(!k.equals(click.get(hit.getBlockPos().asLong()))){ck(false,"off target "+k+" "+hit+" eye "+eye);return;}
        var outcome=p.gameMode.useItemOn(p,l,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        ck(outcome.consumesAction(),"gameMode.useItemOn "+k+" "+outcome);
    }
    static void pass(String k,int wait){
        add(6,()->reach(k));add(wait,()->use(k));
    }
    static void photo(String name,Vec3 eye,Vec3 aim,int wait){
        add(wait,()->{p.setGameMode(GameType.SPECTATOR);face(eye,aim);});
        add(2,()->frame=name);
    }
    static void chest(String name){
        area(name);add(4,()->reach(name));add(19,()->use(name));
        add(5,()->{
            testPos(name,15);
            boolean valid=p.containerMenu instanceof ChestMenu c&&c.getContainer() instanceof BarrelBlockEntity&&!c.getContainer().isEmpty();
            ck(valid,"open with inventory "+name);
            if(valid&&name.equals("chest0")){
                var box=((ChestMenu)p.containerMenu).getContainer();
                if(!back){box.removeItem(10,1);box.setChanged();}
                ck(box.getItem(10).getCount()==4,"loot saved once "+box.getItem(10));
            }
        });
        add(17,()->p.closeContainer());
        add(1,()->testPos(name,0));
    }
    static void survival(){
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable=true;
        p.getAbilities().flying=false;p.onUpdateAbilities();
    }
    static void jump(Vec3 v,boolean enter){
        add(27,()->{p.setGameMode(GameType.SPECTATOR);fly(v.add(0,p.getEyeHeight(),0),v.add(1,1,1));});
        if(enter)add(13,()->{survival();fly(v.add(0,p.getEyeHeight(),0),v.add(1,1,1));});
    }
    static void checkMark(String k,boolean on){
        add(1,()->ck(marked().contains(k)==on,"achievement "+k+" expected="+on+" "+marked()+" at="+p.position()));
    }
    static void hit(String k,boolean unlocked){
        jump(at(switch(k){case "mistress"->.5;case "hart"->153.5;default->218.5;},
                switch(k){case "mistress"->-15;case "hart"->48;default->44;},
                switch(k){case "mistress"->87.5;case "hart"->-14.5;default->-38.5;}),true);
        add(unlocked?114:8,()->{
            LivingEntity v=null;
            for(var it:l.getAllEntities())if(it instanceof LivingEntity g&&it.isAlive()&&it.getTags().contains(k)&&it.getTags().contains("whiteforest"))v=g;
            ck(v!=null,"real guard "+k);
            if(v==null)return;
            var hp=v.getHealth();
            boolean result=v.hurt(l.damageSources().playerAttack(p),unlocked?12000f:24f);
            ck(unlocked?!v.isAlive():!result&&v.getHealth()==hp,"damage gate "+k+" expected="+unlocked+" hp="+hp+" after="+v.getHealth()+" uid="+v.getUUID()+" pos="+v.position());
        });
    }
    static void plan(){
        ck(!p.getInventory().isEmpty(),"loadout carried");
        ck(marked().size()==(back?7:0),"personal on entry "+marked());
        if(!back){
            jump(at(.5,184,105.5),false);
            checkMark("threshold",false);
            jump(at(-2.5,184,104.5),true);
            checkMark("threshold",true);
            jump(at(21.5,78,-42.5),true);
            checkMark("memory",false);
            jump(at(143.5,72,-39.5),true);
            checkMark("cascade",false);
            jump(at(.5,-16.5,120.5),true);
            checkMark("vigil",false);
            hit("mistress",false);
            hit("apprentice",false);
        }
        chest("chest0");
        if(!back)for(String k:keys.keySet())if(k.startsWith("chest")&&!k.equals("chest0"))chest(k);
        area("secret");
        if(!back){
            add(1,()->ck(!open("secret"),"archive physically shut"));
            pass("secret",49);
        }
        add(2,()->{testPos("secret",15);ck(open("secret"),"passable hidden chamber");});
        photo("archiveOpen",at(52.32,77.64,-41.37),at(45,78,-41.45),15);
        jump(at(21.5,78,-42.5),true); checkMark("memory",true);
        area("lock2");
        if(!back){
            add(1,()->ck(!open("cascade"),"cascade physically shut"));
            pass("lock2",12);
            add(2,()->{testPos("lock2",0);testPos("cascade",0);});
            pass("lock1",42);
            add(2,()->{testPos("fill1",15);testPos("flow1",15);testPos("lock1",15);testPos("dial",7);testPos("cascade",0);});
            pass("lock2",83);
        }
        add(1,()->{
            for(String k:List.of("lock1","lock2","flow1","flow2","fill1","fill2","cascade","dial"))testPos(k,15);
            ck(open("cascade"),"cascade passage");
        });
        photo("water",at(120.9,81.56,-31.97),at(115.84,73.43,-39.46),13);
        photo("gate",at(129.83,73.62,-37.71),at(136.1,74.3,-38.28),16);
        jump(at(143.5,72,-39.5),true);checkMark("cascade",true);
        area("pupilgate");
        if(!back){
            add(2,()->ck(!open("pupilgate"),"duel sealed"));
            hit("hart",true);checkMark("hart",true);
            hit("apprentice",true);checkMark("apprentice",true);
        }
        add(1,()->{testPos("pupilgate",15);ck(open("pupilgate"),"duel exit");});
        area("crown");
        if(!back){
            add(1,()->ck(!open("vigil"),"lake physically shut"));
            pass("night",18);add(1,()->{testPos("night",0);testPos("vigil",0);});
            for(String v:STAVES)pass(v,18);
        }
        add(47,()->{for(String v:STAVES)testPos(v,15);});
        add(2,()->{testPos("vigil",15);ck(open("vigil"),"mask passage");});
        photo("staffs",at(85.16,7.63,133.41),at(75.31,9.43,138.39),22);
        jump(at(48.5,7,135.5),true);checkMark("vigil",true);
        area("mistress");
        if(!back){
            pass("mistress",6);
            add(5,()->ck(p.getY()<0&&!marked().contains("mistress")&&value(l,"mistress")==0,"monolith inert during encounter"));
            hit("mistress",true);checkMark("mistress",true);
        }
        add(2,()->{testPos("mistress",15);ck(marked().contains("mistress"),"victory signal");});
        photo("thaw",at(.06,-13.36,51.25),at(.5,-11.43,40.5),13);
        pass("mistress",6);
        add(8,()->ck(p.position().distanceTo(at(-5.5,184,122.5))<1.6,"monolith voluntary return"));
        add(17,()->{p.getAbilities().invulnerable=false;p.onUpdateAbilities();progress();ck(marked().size()==7,"all seven "+marked());});
    }
    static void tick()throws Exception{
        if(!began){began=true;if(MODE.equals("credit"))Credit.sequence();else plan();}
        if(!frame.isEmpty()||delay-->0)return;
        if(!jobs.isEmpty()){commands++;jobs.removeFirst().run();return;}
        println("RESULT "+success+" OK "+errors+" FAIL "+commands+" steps");
        Files.write(Path.of("circuits.txt"),report);exit("checks");
    }
}
