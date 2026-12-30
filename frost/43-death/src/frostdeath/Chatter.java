package frostdeath;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;

import static frostdeath.GarageCues.Cue;
import static frostdeath.Repertoire.*;

/** One voice for the workshop. Neither an acknowledgement nor an unavailable
 * sound pack is ever a condition for acting, taking an item or receiving wages. */
final class Chatter {
    private final Shipping road;
    private final Path file;
    private Repertoire book;
    private final Map<UUID,Visit> visits=new LinkedHashMap<>();
    private final Set<UUID> equipped=new HashSet<>();
    private final Map<UUID,Long> combat=new HashMap<>();
    private final Random dice=new Random();
    private Play active;
    private BayProp source;
    private long blocked;
    private int crowd;
    private static final class Visit {
        boolean inside,old,cargo,paid,started,story,inspected,skip;
        int engineWatch,shortCount,errors,tries,looks,orders;
        long arrival,idle,last,firstMenu,stall,ride,atBench;
        int handsOn;
        UUID working;
        final Set<String> spent=new HashSet<>();
        final List<Offer> queue=new ArrayList<>();
    }
    private record Offer(String reason,int priority,long from,long until,boolean shared,String[] tags){}
    private static final class Play {
        final UUID id,who;
        final Set<UUID> sent,heard=new HashSet<>();
        final Line line;
        final long start;
        boolean noted;
        Play(UUID id,UUID who,Collection<UUID> targets,Line line,long now){
            this.id=id;this.who=who;this.line=line;sent=new HashSet<>(targets);start=now;
        }
    }
    Chatter(Shipping r){
        road=r;
        file=Hearing.folder(r).resolve("mechanic-hearing.nbt");
        try{book=Hearing.restore(file,Hearing.folder(r).resolve("mechanic-voice.properties"));}
        catch(IOException|RuntimeException failure){fault(failure);}
    }
    private void fault(Exception failure){
        book=null;
        System.err.println("[FrostDeath] Озвучка приостановлена до перезапуска, проверьте mechanic-hearing.nbt и mechanic-voice.properties ("+
            failure.getClass().getSimpleName()+"). Права на вещи не затронуты.");
        reset();
    }
    private void save(){
        if(book!=null)try{Hearing.persist(book,file);}catch(IOException|RuntimeException ex){fault(ex);}
    }
    private long now(){return road.clock.now();}
    private ServerPlayer player(UUID id){return road.game.server.getPlayerList().getPlayer(id);}
    private static void send(ServerPlayer p,UUID id,int entity,String line){
        if(p!=null&&p.connection!=null&&p.connection.isAcceptingMessages())
            Wire.send(p,new Wire.Saying(id,entity,line));
    }
    private void stop(UUID listener){
        if(active!=null&&active.sent.remove(listener))send(player(listener),active.id,-1,"");
        if(active!=null&&active.sent.isEmpty())active=null;
    }
    void hush(int ticks){
        blocked=Math.max(blocked,now()+ticks);
        if(active!=null)for(var id:List.copyOf(active.sent))stop(id);
        for(var visit:visits.values())visit.queue.clear();
    }
    void reset(){hush(0);source=null;visits.clear();crowd=0;}
    void leave(UUID id){equipped.remove(id);stop(id);visits.remove(id);}
    void skip(UUID id){
        var v=visits.get(id);
        if(v!=null){v.queue.clear();v.skip=true;v.story=true;}
        stop(id);
    }
    boolean busy(){return active!=null;}
    boolean talkingTo(UUID id){return active!=null&&active.sent.contains(id);}
    void quiet(UUID id,boolean muted){
        if(book==null)return;
        if(muted){skip(id);book.muted.add(id);}
        else{book.muted.remove(id);visits.remove(id);}
        save();
    }
    void ear(ServerPlayer p,Wire.Ear packet){
        if(book==null)return;
        var id=p.getUUID();
        if(packet.status()==Wire.Ear.READY){equipped.add(id);return;}
        if(packet.status()==Wire.Ear.NO_PACK){leave(id);return;}
        if(packet.status()==Wire.Ear.SKIP){skip(id);return;}
        var a=active;
        if(packet.status()!=Wire.Ear.STARTED||a==null||!a.id.equals(packet.sequence())||!a.sent.contains(id)||
            !equipped.contains(id)||!a.heard.add(id))return;
        if(!a.noted){book.broadcast(a.line,a.start);a.noted=true;}
        book.personal(id).remember(a.line,a.start);
        var visit=visits.get(id);
        if(visit!=null){
            if(a.line.story())visit.story=true;
            else visit.shortCount++;
        }
        // Persist the first acceptance as well as late peers. A restart during a long
        // line cannot replay the first half to the same group.
        save();
    }
    private void add(Visit v,String reason,int priority,long delay,long ttl,boolean shared,String... tags){
        if(v==null||v.skip||tags.length==0||v.spent.contains(reason))return;
        for(var q:v.queue)if(q.reason.equals(reason))return;
        var t=now();
        v.queue.add(new Offer(reason,priority,t+delay,t+ttl,shared,tags));
        v.queue.sort(Comparator.comparingInt(Offer::priority).reversed());
        if(v.queue.size()>9)v.queue.removeLast();
    }
    private void cue(Visit v,String reason,int priority,boolean shared,String... tags){
        add(v,reason,priority,0,priority>=6?124:72,shared,tags);
    }
    void mood(ServerPlayer p,String reason,int rank,String... tags){
        cue(visits.get(p.getUUID()),reason,rank,false,tags);
    }
    void menu(ServerPlayer p){
        var v=visits.get(p.getUUID());if(v==null)return;
        if(v.firstMenu==0)v.firstMenu=now();
        if(++v.looks==1&&now()-v.arrival>200)cue(v,"desk",2,true,"GREETING");
    }
    void review(ServerPlayer p,int cost,int work,boolean enough,boolean last){
        var v=visits.get(p.getUUID());if(v==null)return;
        ++v.tries;
        if(!enough){
            if(dice.nextInt(8)==0)cue(v,"money",7,false,"COINS","LOW_CASH");
            else cue(v,"money",7,false,"LOW_CASH");
            return;
        }
        if(work>0&&v.tries>1)cue(v,"change",4,false,"RETHINK");
        if(cost>=6)add(v,"big",3,24,80,false,last?new String[]{"CONFIRM","BID"}:new String[]{"BID"});
        else if(v.tries>=3)add(v,"agree",3,36,82,false,"DOUBT");
    }
    void mistake(ServerPlayer p){
        var v=visits.get(p.getUUID());
        if(v==null||now()-v.stall<50&&v.errors>0)return;
        v.stall=now();
        switch(++v.errors){
            case 1->cue(v,"wrong",5,false,"BAD");
            case 2->cue(v,"twice",4,false,"MISTAKE");
            case 3->cue(v,"stuck",3,false,"MANY");
            case 4->{if(dice.nextInt(9)==0)cue(v,"tease",2,false,"RARE");}
            default->{}
        }
    }
    void fact(ServerPlayer p,Cue c){
        if(book==null||c==Cue.STOP||c==Cue.LEAVE)return;
        var v=visits.get(p.getUUID());if(v==null||!v.inside)return;
        switch(c){
            case INSPECT_SEAL->{v.cargo=true;cue(v,"pack",7,false,"BAG","INTERCEPT");}
            case INTERCEPTION->{v.cargo=true;cue(v,"checked",8,false,"INTERCEPT","BAG");}
            case DEAL->{
                v.paid=true;v.orders++;v.queue.removeIf(q->q.priority<8);
                cue(v,"deal",8,false,v.orders>1?new String[]{"RARE_DEAL","DEAL"}:
                    v.cargo?new String[]{"DEAL","SEALED","HOME"}:new String[]{"DEAL","HOME"});
                v.cargo=false;
            }
            case WORK_START->{
                v.started=true;v.queue.removeIf(q->q.priority<=6);
                cue(v,"start",8,false,v.old&&dice.nextInt(4)==0?new String[]{"OFTEN","START"}:new String[]{"START","LONG_TASK"});
            }
            case WORK_STEP->{
                var lot=road.workshop.peek(p.getUUID());
                if(lot!=null&&Workshop.remaining(lot)<=10)cue(v,"last",5,false,"LAST");
                else if(v.errors>0)cue(v,"help",2,false,"STEP");
            }
            case WORK_END->{
                v.paid=true;v.started=false;v.queue.clear();
                cue(v,"end",9,false,v.errors>0?new String[]{"FINISH","PAST","RARE_HELP"}:new String[]{"FINISH","PAST"});
            }
            case RETURN->{
                v.paid=true;v.queue.clear();
                cue(v,"take",9,false,crowd>1?new String[]{"CLAIM","TEAM","HOME"}:new String[]{"CLAIM","HOME"});
            }
            case REFUSAL->cue(v,"no",5,false,v.tries>2?new String[]{"REFUSE","REJECT"}:new String[]{"REJECT"});
            case SHORT_OF_COINS->cue(v,"money",7,false,"LOW_CASH");
            default->{}
        }
    }
    private boolean ok(ServerPlayer p){
        return p!=null&&Campaign.present(p)&&p.serverLevel()==road.game.server.overworld()&&
            !p.isSpectator()&&p.distanceToSqr(source.position())<23*23;
    }
    private boolean canHear(ServerPlayer p){
        return equipped.contains(p.getUUID())&&!book.muted.contains(p.getUUID())&&
            !p.getPersistentData().getBoolean("frost_death_quiet");
    }
    private boolean inRange(ServerPlayer p){
        var pose=source.motion().sample(source.level().getGameTime());
        var point=source.local(pose.feet().add(0,1.66,0));
        return p.distanceToSqr(point)<13*13;
    }
    private void enter(ServerPlayer p,Visit v,long t){
        v.inside=true;v.arrival=v.last=t;
        var id=p.getUUID();
        v.old=!book.personal(id).counts.isEmpty();
        if(p.getVehicle() instanceof AbstractHorse||t-v.ride<160&&v.ride>0){
            String key=book.personal(id).counts.containsKey("horse")?"RIDE_AGAIN":"RIDE";
            add(v,"horse",8,5,80,true,key);
        }
        if(p.getHealth()<p.getMaxHealth()*.43)cue(v,"hurt",7,false,"LOW");
        if(road.workshop.peek(id)!=null){v.started=true;cue(v,"resume",7,false,"OLD_JOB");}
        var bags=road.bags(id);
        if(!bags.isEmpty()){
            v.cargo=true;
            var intercept=bags.stream().anyMatch(b->b.policy.getCompound("awarded").contains(id.toString()));
            add(v,"pack",6,10,78,false,intercept?new String[]{"INTERCEPT","BAG"}:new String[]{"BAG","INTERCEPT"});
        }
        if(p.level().isRaining())add(v,"winter",3,16,92,true,"WINTER");
        String[] greeting=!v.old?new String[]{"GREETING","STOOD"}:
            t-book.personal(id).cooldown>7200?new String[]{"RETURNING","GREETING","RETURN"}:
                new String[]{"RETURN","GREETING","STOOD"};
        add(v,"greet",2,17,93,true,greeting);
    }
    private void order(ServerPlayer p,Visit v,long t,Lot order){
        var id=p.getUUID();
        if(!order.id.equals(v.working)){v.working=order.id;v.idle=t;v.atBench=t;v.handsOn=0;}
        if(!road.workshop.running(id)){
            if(t-v.idle>=460)cue(v,"idle",2,false,"IDLE");
            return;
        }
        // Count only time actually spent working, not bonus seconds on a receipt.
        v.handsOn+=(int)Math.clamp(t-v.atBench,0,5);
        v.atBench=t;v.idle=t;
        if(v.story||v.handsOn<180||t<book.nextStory||t<book.room.cooldown)return;
        int left=Workshop.modern(order)?JobPlan.of(order).estimatedTicks(order):Workshop.remaining(order)*20;
        if(left<120)return;
        var tags=new ArrayList<String>();
        if(left>=650&&combat.getOrDefault(id,0L)>t)tags.add("LONG_VALOR");
        if(left>=666&&crowd>1)tags.add("LONG_KEYS");
        if(p.level().isRaining()&&p.level().isThundering())tags.add("STORM");
        if(p.level().isNight()&&crowd>1)tags.add("NIGHT_STORY");
        if(left>=970)tags.add("LONG_SHIFT");
        if(crowd>1)tags.add("CROWD_STORY");
        if(left>=560)tags.add("QUIET_STORY");
        if(v.inspected&&left>=238)tags.add("CAR_STORY");
        if(crowd==1)tags.add("SOLO_STORY");
        if(source.motion().task().byEngine())tags.add("MOTOR_LONG");
        if(left>=376&&p.level().isNight()&&crowd>=3)tags.add("DUSK");
        if(left>=302&&crowd>=3)tags.add("NOISY_STORY");
        if(left>=238&&tags.size()>1&&dice.nextInt(3)==0)Collections.shuffle(tags,dice);
        if(!tags.isEmpty())add(v,"shift",10,0,10,true,tags.toArray(String[]::new));
    }
    private void notice(ServerPlayer p,Visit v,long t,boolean group){
        UUID id=p.getUUID();
        if(group&&crowd>=2){
            if(crowd==5)add(v,"five",8,12,80,true,"FIVE");
            if(crowd>=6)add(v,"all",11,12,120,true,"SUPPER","MERGE");
            if(crowd>=3)add(v,"company",4,12,90,true,"HERD");
            if(p.getArmorValue()==0&&crowd>=2&&dice.nextInt(16)==0)
                add(v,"gear",1,14,50,true,"BARE_GROUP");
        }
        if(!v.inside||v.skip)return;
        var order=road.workshop.peek(id);
        if(order!=null){order(p,v,t,order);return;}
        if(v.shortCount>=3||t-v.arrival<150||t%10!=0)return;
        var spot=source.relative(p.position());
        if(spot.z>6.05&&t-v.arrival>360&&p.getDeltaMovement().lengthSqr()>.0001){
            if(v.paid&&p.level().isRaining())cue(v,"out",5,false,"COOL","CARE");
            else cue(v,"out",5,false,v.paid?"CARE":"LEAVE");
            return;
        }
        var focus=source.local(Blocking.ENGINE);
        boolean looking=p.distanceToSqr(focus)<4.2*4.2&&p.getLookAngle().dot(focus.subtract(p.getEyePosition()).normalize())>.78;
        if(looking){ // count deliberate inspection, not a walk past the car
            if(v.inspected){cue(v,"car",3,true,"CAR","MOTOR");}
            else if(++v.engineWatch>=6)v.inspected=true;
        }else v.engineWatch=0;
        var session=road.game.session(p);
        if(session!=null&&v.firstMenu>0&&t-v.firstMenu>525&&v.tries==0&&
            (session.mode()==Wire.PRICE||session.mode()==Wire.REDEEM||session.mode()==Wire.PUBLIC))
            cue(v,"choice",2,false,"CHOICE");
        if(t-v.arrival>180&&t-v.arrival<340&&p.getArmorValue()==0&&dice.nextInt(110)==0)
            cue(v,"bare",1,false,"BARE");
        if(t-v.arrival>220&&t-v.arrival<600&&
            BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getNamespace().equals("tacz")&&
            BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath().contains("gun")&&dice.nextInt(50)==0)
            cue(v,"arm",1,false,"ARMED");
        if(t-v.arrival>300&&crowd>1&&t%60==0&&
            visits.keySet().stream().anyMatch(o->!o.equals(id)&&road.workshop.running(o)))
            cue(v,"watch",2,false,"HOLD");
        var motion=source.motion();
        if(motion.task()==Blocking.Scene.DRINK&&t-v.arrival>700&&motion.sample(source.level().getGameTime()).age()>35)
            cue(v,"bottle",3,true,"PUB");
        else if(v.inspected&&motion.task().byEngine()&&t-v.arrival>590&&dice.nextInt(12)==0)
            cue(v,"motor",1,true,"MOTOR");
    }
    private void updateActive(long t){
        var a=active;if(a==null)return;
        if(t>a.start+a.line.ticks()+5){active=null;return;}
        for(UUID ear:List.copyOf(a.sent)){
            var p=player(ear);
            if(!ok(p)||!canHear(p)||!road.site.safe().inflate(.6).contains(p.position())||
                road.garage.remaining(p)>0||p.distanceToSqr(source.position())>18*18)stop(ear);
        }
        if(t-a.start>32&&!a.noted){blocked=t+40;for(UUID ear:List.copyOf(a.sent))stop(ear);}
    }
    void tick(BayProp root){
        if(book==null)return;
        try{
            if(root==null||root.isRemoved()){
                if(source!=null)reset();
                return;
            }
            if(source!=null&&root!=source)reset();
            source=root;
            long t=now();
            if(t%5!=0||t==seenTick)return;
            seenTick=t;
            updateActive(t);
            if(equipped.isEmpty())return;
            int last=crowd;crowd=0;
            List<UUID> hearing=new ArrayList<>();
            for(var p:road.game.server.overworld().players()){
                var id=p.getUUID();
                if(!ok(p)){visits.remove(id);continue;}
                boolean hot=road.garage.remaining(p)>0;
                if(hot){
                    combat.put(id,t+4*1200L);
                    if(road.site.safe().inflate(2).contains(p.position()))hush(35);
                }
                boolean near=road.site.safe().contains(p.position())&&!hot;
                if(near)crowd++;
                var v=visits.get(id);
                if(!canHear(p)){visits.remove(id);continue;}
                if(p.getVehicle() instanceof AbstractHorse&&road.site.safe().inflate(4).contains(p.position())){
                    v=visits.computeIfAbsent(id,k->new Visit());v.ride=t;
                }
                if(!near){
                    if(v!=null&&v.inside){v.last=t;v.inside=false;v.queue.clear();}
                    if(v!=null&&(hot||t-Math.max(v.last,v.ride)>140))visits.remove(id);
                    continue;
                }
                if(v==null){v=new Visit();visits.put(id,v);}
                if(!v.inside){
                    if(v.arrival==0)enter(p,v,t);else v.inside=true;
                }
                if(!v.skip&&inRange(p))hearing.add(id);
            }
            if(hearing.isEmpty())return;
            for(var id:hearing)notice(player(id),visits.get(id),t,last!=crowd);
            if(active!=null||t<book.room.cooldown||blocked>t||road.floor.takingSip())return;
            var options=new ArrayList<Map.Entry<UUID,Offer>>();
            for(var id:hearing){
                var v=visits.get(id);
                v.queue.removeIf(o->o.until<t);
                for(var o:v.queue)if(o.from<=t)options.add(Map.entry(id,o));
            }
            options.sort(Comparator.comparingInt(entry->-entry.getValue().priority));
            for(var item:options){
                UUID id=item.getKey();
                var v=visits.get(id);var o=item.getValue();
                if(o.reason.equals("five")&&crowd!=5||o.reason.equals("all")&&crowd<6||
                    o.reason.equals("shift")&&!road.workshop.running(id))continue;
                Collection<UUID> ears=o.shared?hearing:List.of(id);
                var l=book.choose(ears,t,dice,o.tags);
                if(l==null)continue;
                int limit=o.priority>=8?5:o.priority>=5?4:3;
                if(ears.stream().anyMatch(k->l.story()?visits.get(k).story:visits.get(k).shortCount>=limit))continue;
                if(l.story()&&!l.dinner()&&(!o.reason.equals("shift")||!road.workshop.running(id)))continue;
                if(l.dinner()&&hearing.size()!=crowd)continue;
                var a=new Play(UUID.randomUUID(),id,ears,l,t);
                active=a;
                for(var peer:ears){
                    var data=visits.get(peer);
                    data.queue.clear();data.spent.add(o.reason);
                    send(player(peer),a.id,source.getId(),l.id());
                }
                return;
            }
        }catch(RuntimeException ex){fault(ex);}
    }
    private long seenTick=-1;
}
