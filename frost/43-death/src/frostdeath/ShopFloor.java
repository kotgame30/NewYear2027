package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import static frostdeath.Blocking.*;
import static frostdeath.GarageCues.Cue;

/** Non-persistent set. A visit never reserves any item or workbench.
 * Keep visual focus stable while independent sessions continue for all six players. */
final class ShopFloor {
    final Shipping road;
    private GarageLayout layout;
    private final BayProp[] parts=new BayProp[BayProp.PARTS];
    private Path path=Path.initial(0);
    private UUID focus;
    // Looking at the closest passer-by is not a conversation. A counter click wins
    // over a glance, but two players with open orders never compete for the same pose.
    private boolean serving;
    private long release,until,lastScene,firstVisitor=-1,lastVisitor=-1,breakAfter,porchAfter;
    private boolean resting;
    private int index;
    private long roadTest,approachAfter;
    private Scene afterExit;
    private boolean failed;
    private final Random rng=new Random();
    ShopFloor(Shipping shipping){road=shipping;}
    BayProp root(){return active()?parts[0]:null;}
    boolean owns(BayProp f){return parts[f.part()]==f;}
    boolean active(){return layout!=null&&!failed;}
    private long now(){return road.game.server.overworld().getGameTime();}
    void bind(GarageLayout plan){
        clear();layout=plan!=null&&plan.template()>=4?plan:null;failed=false;
    }
    private void clear(){
        road.direction.detach();road.speech.reset();
        for(var piece:parts)if(piece!=null&&!piece.isRemoved())piece.discard();
        Arrays.fill(parts,null);focus=null;serving=false;index=0;until=release=lastScene=0;
        roadTest=now()+1040+rng.nextInt(1520);afterExit=null;
        firstVisitor=lastVisitor=-1;resting=false;approachAfter=0;breakAfter=Long.MAX_VALUE;
        porchAfter=now()+1040+rng.nextInt(2400);
        path=Path.initial(now());
    }
    private void fault(Throwable failure){
        failed=true;
        System.err.println("[FrostDeath] Временно отключён декор мастерской. "+failure.getClass().getSimpleName());
        clear();
    }
    private boolean nearby(ServerPlayer p){
        return p!=null&&p.serverLevel()==road.game.server.overworld()&&p.isAlive()&&!p.isSpectator()&&
            layout.safe().inflate(0,0,1.5).contains(p.position())&&road.garage.remaining(p)==0;
    }
    private boolean yieldToCustomer(ServerPlayer visitor,boolean explicit){
        if(focus==null||focus.equals(visitor.getUUID()))return true;
        var current=road.game.server.getPlayerList().getPlayer(focus);
        if(!nearby(current))return true;
        if(serving){
            if(release>now())return false;
            var menu=road.game.session(current);
            if(menu!=null&&menu.expires()>road.game.server.getTickCount())return false;
        }
        return explicit||release<=now();
    }
    void visit(ServerPlayer who){
        if(!active()||!nearby(who))return;
        try{
            if(!yieldToCustomer(who,true))return;
            boolean fresh=!who.getUUID().equals(focus);
            attention(who,108);serving=true;
            if(fresh||path.task().byEngine()||BenchBreak.active(path.task())||path.task()==Scene.SEAT||now()>until-8)
                move(road.bag(who.getUUID())==null?Scene.GREET:Scene.INSPECT);
        }catch(RuntimeException|LinkageError failure){fault(failure);}
    }
    private void attention(ServerPlayer p,int duration){
        if(!p.getUUID().equals(focus))serving=false;
        focus=p.getUUID();release=now()+duration;
        if(parts[0]!=null)parts[0].watch(p.getId());
    }
    private void move(Scene next){
        // The bill opens immediately. Only the visible actor queues the next
        // gesture while he puts down the keys, bottle, seal or moving hardware.
        var old=path.task();
        long age=now()-path.time()-path.travel();
        if(old.finishGesture(age)&&now()<until){
            afterExit=next;return;
        }
        var back=CabVisit.retake(path,now());
        if(back==null)back=PitStop.interrupt(path,now());
        if(back==null)back=BenchBreak.interrupt(path,now());
        if(back!=null){
            afterExit=next;path=back;until=path.time()+path.task().duration;lastScene=now();
            if(parts[0]!=null)parts[0].stage(path);
            return;
        }
        if(next==path.task()&&now()-lastScene<25)return;
        var pose=path.sample(now());
        path=new Path(next,now(),pose.feet(),(float)pose.yaw());
        until=now()+path.travel()+next.duration;
        lastScene=now();
        if(parts[0]!=null)parts[0].stage(path);
    }
    void reaction(ServerPlayer p,Cue cue){
        if(!active())return;
        try{
            road.speech.fact(p,cue);
            if(cue==Cue.STOP||cue==Cue.LEAVE){
                if(p.getUUID().equals(focus)&&!nearby(p))release=0;
                return;
            }
            if(!nearby(p))return;
            boolean deliberate=switch(cue){
                case DEAL,WORK_START,WORK_STEP,WORK_END,RETURN,REFUSAL,SHORT_OF_COINS -> true;
                default -> false;
            };
            if(!yieldToCustomer(p,deliberate))return;
            Scene next=switch(cue){
                case FIRST_VISIT,WELCOME->Scene.GREET;
                case INSPECT_SEAL,INTERCEPTION->Scene.INSPECT;
                case DEAL->Scene.RECEIVE;
                case WORK_START->Scene.DIRECT;
                case WORK_STEP->Scene.TEACH;
                case WORK_END,RETURN->Scene.HAND;
                case REFUSAL,SHORT_OF_COINS->Scene.REFUSE;
                default->null;
            };
            if(next==null)return;
            if((next==Scene.GREET||next==Scene.INSPECT)&&!path.task().byEngine()&&now()+20<until)return;
            attention(p,Math.clamp(next.duration+30,70,145));serving|=deliberate;
            move(next);
        }catch(RuntimeException|LinkageError failure){fault(failure);}
    }
    void tick(){
        if(!active())return;
        try{update();}catch(RuntimeException|LinkageError failure){fault(failure);}
    }
    boolean takingSip(){
        return root()!=null&&BenchBreak.occupied(path,now());
    }
    private void visitors(long t){
        if(focus!=null){
            lastVisitor=t;
            if(firstVisitor<0){
                firstVisitor=t;
                breakAfter=t+1180+rng.nextInt(460);
            }
        }else if(firstVisitor>=0&&t-lastVisitor>200&&!BenchBreak.active(path.task())){
            firstVisitor=-1;breakAfter=Long.MAX_VALUE;
            resting=false;
        }
    }
    // The safe zone starts too close for a mechanic to put down a tool and walk
    // around the car before the visitor reaches the desk. A visible approach can
    // start the walk, but never a transaction, dialogue, protection or a visit.
    private void meetAtDoor(long t){
        if(t<approachAfter||focus!=null||serving||layout.bind()||road.direction.busy()||
           afterExit!=null||!path.task().byEngine()&&path.task()!=Scene.SEAT)return;
        var level=road.game.server.overworld();
        var counter=layout.at(0.,2.55,-.45);
        for(var p:level.players()){
            if(!p.isAlive()||p.isRemoved()||p.isSpectator()||p.isInvisible()||p.isCrouching()||
               p.distanceToSqr(counter)>22*22)continue;
            var at=parts[0].relative(p.position());
            if(Math.abs(at.x)>4.4||Math.abs(at.y)>2.6||at.z<8.5||at.z>20.5)continue;
            var eye=p.getEyePosition();
            if(p.getLookAngle().dot(counter.subtract(eye).normalize())<.78)continue;
            var ray=new net.minecraft.world.level.ClipContext(eye,counter,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,p);
            if(level.clip(ray).getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
            approachAfter=t+240;
            move(Scene.WAIT);
            break;
        }
    }
    private void update(){
        var w=road.game.server.overworld();
        long t=now();
        if(t%10==0){
            boolean audience=false;
            for(var p:w.players())if(!p.isRemoved()&&p.distanceToSqr(layout.counter().getCenter())<96*96){audience=true;break;}
            if(!audience||!w.hasChunkAt(layout.counter())){
                if(parts[0]!=null)clear();
                return;
            }
            for(int i=0;i<parts.length;i++){
                var spot=BayProp.anchor(layout,i);
                if(parts[i]!=null&&!parts[i].isRemoved()&&parts[i].distanceToSqr(spot)<.001)continue;
                if(parts[i]!=null&&!parts[i].isRemoved())parts[i].discard();
                parts[i]=null;
                if(!w.hasChunkAt(net.minecraft.core.BlockPos.containing(spot)))continue;
                var e=FrostDeath.SCENE.get().create(w);
                if(e==null)continue;
                e.install(layout,i);
                if(i==0){
                    if(until==0){path=Path.initial(t);until=t+path.task().duration;}
                    e.stage(path);
                }
                parts[i]=e;
                if(!w.addFreshEntity(e))parts[i]=null;
            }
            if(parts[0]==null)return;
            var target=focus==null?null:road.game.server.getPlayerList().getPlayer(focus);
            if(serving&&target!=null&&t>=release){
                var menu=road.game.session(target);
                if(menu!=null&&menu.expires()>road.game.server.getTickCount())release=t+20;
            }
            if(!nearby(target)||t>=release){
                focus=null;serving=false;parts[0].watch(-1);
                var observer=w.players().stream().filter(this::nearby)
                    .min(Comparator.comparingDouble(p->p.distanceToSqr(layout.counter().getCenter()))).orElse(null);
                if(observer!=null)attention(observer,90);
            }else parts[0].watch(target.getId());
            visitors(t);
            meetAtDoor(t);
        }
        if(parts[0]==null)return;
        if(BenchBreak.elapsed(path,t)>=BenchBreak.DOWN)resting=true;
        parts[0].parked(resting);
        Contact.soundstage(w,layout,path,t);
        if(t>=until){
            // Short work sequences, no endlessly revving engine.
            var last=path.task();
            if(afterExit!=null){var planned=afterExit;afterExit=null;move(planned);}
            else if(last==Scene.ADJUST||last==Scene.TUNE)move(Scene.WIPE);
            else if(last==Scene.WIPE&&t>=roadTest&&!road.direction.busy()){
                int v=rng.nextInt(100);
                move(v<58?Scene.CRANK:v<88?Scene.BLIP:Scene.REV);
                roadTest=t+3600+rng.nextInt(3600);
            }
            else if(last==Scene.DIRECT)move(Scene.TEACH);
            else if(last==Scene.RECEIVE)move(Scene.SHOW);
            else if(last==Scene.GREET||last==Scene.INSPECT)move(Scene.WAIT);
            else if(t>porchAfter&&focus==null&&layout.template()>=5&&!layout.bind()){
                move(Scene.PORCH);porchAfter=t+2700+rng.nextInt(1600);
            }else if(t>=breakAfter&&focus!=null&&!layout.bind()&&!resting&&!road.speech.busy()&&!road.direction.busy()){
                breakAfter=Long.MAX_VALUE;
                move(Scene.DRINK);
            }else if(CabVisit.power(last)&&!layout.bind()){
                move(Scene.CLOSE);
            }else{
                int roll=rng.nextInt(100);
                Scene idle=roll<11&&!layout.bind()?Scene.SEAT:roll<15&&!layout.bind()?Scene.GLOVE:
                    roll<24?Scene.OPEN:roll<55?Scene.TUNE:Scene.ADJUST;
                if(road.direction.busy()&&CabVisit.door(idle))idle=Scene.ADJUST;
                if(index++==0)idle=Scene.TUNE;
                if(idle==last)idle=Scene.ADJUST;
                move(idle);
            }
        }
    }
}
