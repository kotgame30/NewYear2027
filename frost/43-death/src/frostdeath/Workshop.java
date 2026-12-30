package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.Blocks;

/** Bench progress belongs to the reserved receipt, never to the block, animation or client.
 * A press cycle is finite. Every following cycle needs a new, correctly placed action. */
final class Workshop {
    private final Shipping road;
    private final Map<UUID,Run> running=new HashMap<>();
    private final Map<UUID,UUID> selected=new HashMap<>();
    private final Map<UUID,String> observed=new HashMap<>();
    private final Map<UUID,Integer> struck=new HashMap<>();
    private final List<BlockPos> tools=new ArrayList<>(3);
    private record Run(UUID lot,int revision,int part,int remaining,int duration,long placement,int credit,int station){}
    Workshop(Shipping road){this.road=road;}

    void bind(BlockPos sleeve,BlockPos press,BlockPos handle){
        for(var who:List.copyOf(running.keySet()))stop(who);
        tools.clear();tools.addAll(List.of(sleeve,press,handle));struck.clear();
    }
    void leave(UUID who){stop(who);selected.remove(who);struck.remove(who);}
    // Each player sees their own press handle. The server block stays inert, so the workshop
    // cannot activate someone else's wiring or power a machine on an authored map.
    private void handle(ServerPlayer p,boolean down){
        if(p==null||p.serverLevel()!=road.game.server.overworld()||tools.size()!=3||
            !p.connection.isAcceptingMessages())return;
        var pos=tools.get(2);
        if(!p.serverLevel().hasChunkAt(pos)||p.distanceToSqr(pos.getCenter())>4096)return;
        var state=p.serverLevel().getBlockState(pos);
        if(!state.is(Blocks.LEVER))return;
        var view=down?state.cycle(net.minecraft.world.level.block.LeverBlock.POWERED):state;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(pos,view));
    }
    private void stop(UUID who){
        var run=running.remove(who);
        if(run!=null&&run.station==2)handle(road.game.server.getPlayerList().getPlayer(who),false);
    }
    static CompoundTag job(Lot l){return l.policy.getCompound("job28");}
    static boolean held(Lot l){return job(l).getBoolean("held")&&!job(l).getBoolean("cancel")&&
        !job(l).getBoolean("done")&&!job(l).getBoolean("conflict");}
    static boolean owns(Lot l,UUID who){
        return l!=null&&Dispatch.pending(l)&&l.policy.getCompound("pending").getUUID("actor").equals(who);
    }
    void held(Lot l,Invoice invoice){if(!job(l).getBoolean("held"))observed.put(l.id,"held");}
    void conflict(Lot l){if(!job(l).getBoolean("conflict"))observed.put(l.id,"conflict");}
    boolean changed(Lot l){return observed.containsKey(l.id);}
    void apply(Lot next){
        var flag=observed.remove(next.id);
        if(flag==null)return;
        var job=job(next);job.putBoolean(flag,true);next.policy.put("job28",job);
        var who=next.policy.getCompound("pending").getUUID("actor");
        if(flag.equals("held")){
            if(JobPlan.full(road.move.current())){
                var occupied=road.store.all().stream().filter(l->!l.id.equals(next.id)&&held(l)&&JobPlan.assigned(l)).toList();
                long atRack=occupied.stream().filter(l->JobPlan.of(l).dock()).count();
                boolean unload=2*atRack==occupied.size()?((next.id.hashCode()&1)==0):2*atRack<occupied.size();
                boolean car=Math.floorMod(next.id.hashCode()>>>5,5)==0;
                JobPlan.start(next,unload,car);
            }
            selected.put(who,next.id);
            Dispatch.event(next,road.clock.now(),"work_held",who);
            TrailEvents.add(next,next.policy.getCompound("pending").getUUID("operation"),who,"work.started","",1,"held");
        }
    }
    void clear(Lot next){
        next.policy.remove("job28");observed.remove(next.id);
        selected.values().removeIf(next.id::equals);
        for(var who:List.copyOf(running.keySet()))if(running.get(who).lot().equals(next.id))stop(who);
    }
    private static CompoundTag terms(Lot l){return l.policy.getCompound("pending").getCompound("request").getCompound("cash28");}
    static int elapsed(Lot l){return job(l).getInt("seconds");}
    static int remaining(Lot l){return Math.max(0,terms(l).getInt("seconds")-elapsed(l));}
    static int step(Lot l){return job(l).getInt("stage");}
    static boolean modern(Lot l){
        return JobPlan.assigned(l)&&FrostDeath.current!=null&&JobPlan.full(FrostDeath.current.shipping.move.current());
    }
    private static int tool(Lot l){return modern(l)?JobPlan.of(l).station():Math.floorMod(step(l),3);}
    static String nextAction(Lot l){return modern(l)?JobPlan.of(l).task():Fitting.label(l);}
    String bearing(ServerPlayer p,Lot job){
        var run=running.get(p.getUUID());
        if(run==null||!run.lot().equals(job.id))return nextAction(job)+" · "+Wire.duration(remaining(job));
        int left=(run.remaining()+19)/20;
        String tool=modern(job)?JobPlan.of(job).place():tool(job)==0?Fitting.chosen(job).cut:
            tool(job)==1?"Кромка":Fitting.chosen(job).press;
        return tool+" · "+left+" с · "+(run.credit>run.duration/20?"точно, ":"")+"зачёт "+run.credit+" с";
    }
    private static int duration(Lot l){
        if(modern(l))return JobPlan.of(l).seconds(l);
        var seal=terms(l);
        int prep=seal.getInt("base"),done=elapsed(l);
        int stepSize=done<prep?Math.min((prep+2)/3,prep-done):Math.max(1,seal.getInt("unit"));
        return Math.min(remaining(l),Math.min(10,stepSize));
    }
    static Wire.MachiningSlip progress(Lot order){
        if(!held(order)||remaining(order)<1)return null;
        return new Wire.MachiningSlip(Fitting.chosen(order).ordinal(),step(order),elapsed(order),elapsed(order)+remaining(order),
            duration(order),modern(order)?tool(order):-1,modern(order)?JobPlan.of(order).credit(order,true):duration(order));
    }
    String label(Lot l){
        if(job(l).getBoolean("conflict"))return "Не совпали условия чека. Вещи сохранены до сверки.";
        if(job(l).getBoolean("cancel"))return "Отмена принята. Если для монет нет места, освободи ячейку.";
        if(job(l).getBoolean("done"))return "Работа выполнена. Касса подтверждает выдачу.";
        if(held(l))return nextAction(l)+" · осталось "+Wire.duration(remaining(l))+".";
        return "Сверяем чек. У стойки можно проверить статус или отменить запрос.";
    }
    private boolean valid(ServerPlayer p,Lot l){
        return owns(l,p.getUUID())&&held(l)&&l.owner.equals(p.getUUID())&&Dispatch.phase(l)==Dispatch.BUYBACK&&
            road.clock.personal(l.owner)<l.policy.getLong("buy_until")&&Campaign.present(p)&&road.enabled&&
            road.partner instanceof Reception&&road.garage.remaining(p)==0&&road.site.safe().contains(p.position())&&
            p.containerMenu==p.inventoryMenu&&p.containerMenu.getCarried().isEmpty()&&road.store.ready();
    }
    BlockPos target(Lot l){
        if(modern(l))return JobPlan.of(l).target(road.move.current());
        return tools.size()==3?tools.get(tool(l)):null;
    }
    private boolean crown(BlockPos pos){
        if(tools.size()!=3||!tools.get(2).above().equals(pos))return false;
        var l=road.move.current();
        var w=road.game.server.overworld();
        return l!=null&&!l.bind()&&l.template()>=7&&w.hasChunkAt(pos)&&Arbor.has(w.getBlockState(pos),Arbor.Part.HEAD);
    }
    private boolean rack(BlockPos pos){return JobPlan.dockSlot(road.move.current(),pos)>=0;}
    boolean isTool(BlockPos pos){
        return road.enabled&&(tools.contains(pos)||crown(pos)||rack(pos)||Fitting.tray(road,pos));
    }
    private boolean toolOk(ServerPlayer p,Lot l){
        var pos=target(l);
        if(pos==null||road.move.blocked())return false;
        int n=tool(l);
        var world=p.serverLevel();
        if(n>=JobPlan.WHEEL)return wheelAccess(p,JobPlan.of(l));
        if(!Sites.accessible(p,pos)&&!(n==2&&crown(pos.above())&&Sites.accessible(p,pos.above())))return false;
        var state=world.getBlockState(pos);
        return switch(n){
            case 0->state.is(Blocks.STONECUTTER);case 1->state.is(Blocks.GRINDSTONE);
            case 2->state.is(Blocks.LEVER)||Arbor.has(state,Arbor.Part.PRESS);
            case JobPlan.TRAY->Fitting.tray(road,pos);
            default->rack(pos)&&(state.is(Blocks.STRIPPED_DARK_OAK_LOG)||state.is(Blocks.SPRUCE_PLANKS)||state.is(Blocks.DEEPSLATE_BRICKS));
        };
    }
    private boolean wheelAccess(ServerPlayer p,JobPlan plan){
        var display=road.floor.root();
        if(display==null||display.isRemoved()||display.bare()||!display.furnished())return false;
        var at=display.local(plan.wheel());
        var local=Blocking.rot(display.relative(p.position()).subtract(Blocking.car(0,0,0)),-Blocking.CAR_YAW);
        return local.x*plan.side()>1.01&&p.getEyePosition().distanceToSqr(at)<=11.56&&
            Sites.sight(p,BlockPos.containing(at))&&!Campaign.held(p.level(),BlockPos.containing(at));
    }
    boolean running(UUID who){return running.containsKey(who);}
    Lot peek(UUID who){
        var chosen=selected.get(who);
        if(chosen!=null){
            var lot=road.store.get(chosen);
            if(owns(lot,who)&&held(lot))return lot;
        }
        for(var l:road.store.all())if(owns(l,who)&&held(l))return l;
        return null;
    }
    Lot find(UUID who){
        var picked=selected.get(who);
        if(picked!=null){
            var lot=road.store.get(picked);
            if(owns(lot,who)&&held(lot))return lot;
        }
        for(var l:road.store.all())if(owns(l,who)&&held(l)){selected.put(who,l.id);return l;}
        return null;
    }
    String choose(ServerPlayer p,Lot l){
        if(!owns(l,p.getUUID())||!road.here(p))return "Подойди к стойке.";
        if(!held(l)){road.desk.recover(l);var next=road.store.get(l.id);
            if(!owns(next,p.getUUID()))return "Сверка окончена. Открой результат у стойки.";
            l=next;
        }
        if(held(l)){selected.put(p.getUUID(),l.id);road.game.follow(p,l.id);spark(p,l);}
        return label(l);
    }
    String cancel(ServerPlayer p,Lot l){
        if(!owns(l,p.getUUID())||!road.here(p)||!(road.partner instanceof Reception))return "Отмена недоступна.";
        if(job(l).getBoolean("done")||job(l).getBoolean("conflict"))return label(l);
        var next=road.store.edit(l);var job=job(next);
        job.putBoolean("cancel",true);next.policy.put("job28",job);
        stop(p.getUUID());update(p,null,null);road.clock.save();road.store.commit(null,null,next);
        road.desk.recover(next);
        var latest=road.store.history(l.id);
        if(Dispatch.pending(latest))return label(latest);
        var proof=Invoice.find(latest,l.policy.getCompound("pending").getUUID("operation"));
        return proof==null?"Проверь результат у стойки.":Invoice.result(proof).committed()?
            "Чек уже проведён. Получи вещи у стойки.":"Отменено. Взнос возвращён полностью.";
    }
    private void spark(ServerPlayer p,Lot l){
        BlockPos at=target(l);
        if(road.floor.root()!=null&&road.floor.root().furnished()){update(p,l,running.get(p.getUUID()));return;}
        if(at!=null&&p.distanceToSqr(at.getCenter())<100)p.serverLevel().sendParticles(p,ParticleTypes.ELECTRIC_SPARK,false,
            at.getX()+.5,at.getY()+.94,at.getZ()+.5,5,.12,.08,.12,.015);
    }
    private void action(ServerPlayer p,String message){p.displayClientMessage(Component.literal(message),true);}
    private void update(ServerPlayer p,Lot l,Run run){
        if(p==null||!p.isAlive()||p.serverLevel()!=road.game.server.overworld())return;
        var base=road.floor.root();
        if(base==null||base.bare()||!base.furnished())return;
        Wire.send(p,new Wire.Cycle(base.getId(),l==null?-1:tool(l),l==null?0:Fitting.chosen(l).ordinal(),
            l==null?0:step(l),p.level().getGameTime(),run==null?0:run.duration,
            run==null?0:run.remaining,l==null?0:remaining(l)));
    }
    void select(ServerPlayer p,BlockPos block,net.minecraft.world.phys.Vec3 v){
        if(!Fitting.tray(road,block)||!Campaign.present(p)||!Sites.accessible(p,block)||road.move.blocked())return;
        var id=p.getUUID();
        if(running.containsKey(id)){action(p,"Деталь зажата. Сменить её можно между циклами.");return;}
        var picked=Fitting.hit(road,block,v);
        if(picked==null)return;
        var l=find(id);
        if(l==null){action(p,picked.name+" · выбери отработку на приёмке, чтобы взять заготовку.");return;}
        if(!valid(p,l))return;
        int now=road.game.server.getTickCount();
        if(now-struck.getOrDefault(id,-20)<6)return;
        struck.put(id,now);
        if(Fitting.chosen(l)!=picked){
            var edit=road.store.edit(l);
            var held=job(edit);held.putInt("jig",picked.ordinal());edit.policy.put("job28",held);
            road.clock.save();road.store.commit(null,null,edit);
            l=edit;
            Contact.SOCKET.only(p,road.speech.talkingTo(p.getUUID())?.24f:.55f);
        }
        road.game.follow(p,l.id);
        update(p,l,null);
        action(p,"В лотке · "+picked.name+". "+Fitting.label(l)+".");
    }
    boolean onCar(ServerPlayer p,BayProp part,Vec3 at){
        if(!Campaign.present(p)||!road.floor.owns(part)||part.part()==0||part.bare()||road.move.blocked())return false;
        var l=find(p.getUUID());
        if(l==null||!valid(p,l)||!modern(l)||!JobPlan.of(l).car())return false;
        var plan=JobPlan.of(l);
        if(running(p.getUUID()))return true;
        if(!Double.isFinite(at.lengthSqr())||!part.getBoundingBox().inflate(.12).contains(at)||
           p.getEyePosition().distanceToSqr(at)>12.25)return false;
        if((plan.front()?2:1)!=part.part()||!wheelAccess(p,plan)){
            action(p,plan.task()+". Встань сбоку.");return true;
        }
        var wheel=road.floor.root().local(plan.wheel());
        begin(p,l,at.distanceToSqr(wheel)<.47);
        return true;
    }
    private void wrong(ServerPlayer p,Lot l){
        var who=p.getUUID();
        if(running(who))return;
        if(!JobPlan.of(l).mistake()){
            var edited=road.store.edit(l);
            job(edited).putBoolean("missed",true);
            road.clock.save();road.store.commit(null,null,edited);l=edited;
            road.speech.mistake(p);Contact.CATCH.only(p,.42f);
        }
        action(p,nextAction(l)+". Зачёт без ускорения.");
        road.game.follow(p,l.id);spark(p,l);
    }
    void use(ServerPlayer p,BlockPos pos){use(p,pos,pos.getCenter());}
    void use(ServerPlayer p,BlockPos pos,Vec3 hit){
        var id=p.getUUID();
        if(!isTool(pos)||!Campaign.present(p)||!Sites.accessible(p,pos)||road.move.blocked()||
            !Double.isFinite(hit.lengthSqr())||Math.abs(hit.x-pos.getX()-.5)>.501||
            Math.abs(hit.y-pos.getY()-.5)>.501||Math.abs(hit.z-pos.getZ()-.5)>.501)return;
        if(running.containsKey(id)){var held=peek(id);if(held!=null)action(p,bearing(p,held));return;}
        var l=find(id);
        boolean tray=Fitting.tray(road,pos);
        if(l==null){
            if(tray)select(p,pos,hit);
            else action(p,rack(pos)?"Разгрузка. Наряд выдают у стойки.":"Сначала выбери вещи для отработки на стойке.");
            return;
        }
        if(!valid(p,l)){action(p,"Проверь свой заказ у стойки.");return;}
        if(!modern(l)&&tray){select(p,pos,hit);return;}
        var contact=crown(pos)?pos.below():tray?Fitting.tray(road).above():pos;
        var tick=road.game.server.getTickCount();
        if(tick-struck.getOrDefault(id,-20)<5)return;
        struck.put(id,tick);
        if(modern(l)){
            if(!contact.equals(target(l))||tray&&Fitting.hit(road,pos,hit)!=Fitting.chosen(l)){wrong(p,l);return;}
            if(!toolOk(p,l)){action(p,"Подойди к рабочему месту со стороны прохода.");return;}
            if(rack(contact)){
                var rel=Blocking.rot(hit.subtract(contact.getCenter()),road.move.current().turn());
                if(rel.x<.49){action(p,"Встань перед шкафом внутри гаража.");return;}
            }
            boolean good=true;
            if(tool(l)==JobPlan.PRESS){
                double x=Blocking.rot(hit.subtract(contact.getCenter()),road.move.current().turn()).x;
                good=pos.equals(contact)&&Math.abs(x-(Fitting.chosen(l).ordinal()-1)*.278)<.154;
            }
            begin(p,l,good);return;
        }
        if(!contact.equals(target(l))||!toolOk(p,l)){road.speech.mistake(p);action(p,label(l));spark(p,l);return;}
        begin(p,l,true);
    }
    private void begin(ServerPlayer p,Lot l,boolean precise){
        var id=p.getUUID();
        int station=tool(l);
        int time=duration(l)*20;
        if(time<=0||running.containsKey(id)||!valid(p,l)||!toolOk(p,l))return;
        int score=modern(l)?JobPlan.of(l).credit(l,precise):time/20;
        running.put(id,new Run(l.id,l.revision,step(l),time,time,road.placement,score,station));
        road.game.follow(p,l.id);
        if(station==2)handle(p,true);
        update(p,l,running.get(id));
        Contact sound=switch(station){
            case 0,1->Contact.tool(station);case 2->Contact.CLASP;
            case JobPlan.IN->Contact.SLING;case JobPlan.TRAY->Contact.SOCKET;
            case 4,5,6->Contact.HANDLE;default->Contact.SPANNER;
        };
        sound.only(p,road.speech.talkingTo(id)?.23f:.5f);
        if(!precise)action(p,"Мимо метки. Деталь готовится без ускорения.");
        else if(step(l)==0)action(p,"Побудь рядом до конца операции.");
    }
    void tick(){
        int tick=road.game.server.getTickCount();
        for(var who:List.copyOf(running.keySet())){
            var run=running.get(who);
            if(run==null)continue;
            var l=road.store.get(run.lot);
            var p=road.game.server.getPlayerList().getPlayer(who);
            if(p==null||l==null||l.revision!=run.revision||run.placement!=road.placement||
                step(l)!=run.part||tool(l)!=run.station||!valid(p,l)||!toolOk(p,l)){
                stop(who);update(p,null,null);
                if(p!=null&&Campaign.present(p))action(p,"Цикл прерван. Готовые этапы и взнос сохранены.");
                continue;
            }
            if(run.remaining>1){
                int elapsed=run.duration-run.remaining;
                boolean impact=tool(l)==2&&elapsed%64==31;
                if(impact){
                    var part=Fitting.chosen(l);
                    (part==Fitting.COG?Contact.SOCKET:part==Fitting.COLLAR?Contact.STAMP:Contact.PRESS).only(p,road.speech.talkingTo(who)?.217f:.42f);
                }
                if(run.station>=JobPlan.WHEEL&&elapsed%33==11)
                    Contact.SOCKET.only(p,road.speech.talkingTo(who)?.19f:.38f);
                if(run.station>=JobPlan.IN&&run.station<JobPlan.TRAY&&elapsed==run.duration/2)
                    Contact.CATCH.only(p,road.speech.talkingTo(who)?.2f:.44f);
                if((impact||tool(l)!=2&&elapsed%45==21)&&p.getMainHandItem().isEmpty())
                    p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
                running.put(who,new Run(l.id,l.revision,run.part,run.remaining-1,run.duration,run.placement,run.credit,run.station));
                if(run.remaining%20==0){
                    spark(p,l);
                    if(tool(l)<2&&(elapsed==60||elapsed==140)){
                        Contact.tool(tool(l)).only(p,road.speech.talkingTo(who)?.165f:.32f);
                    }
                    if(!road.game.tracking(p,l.id))
                        action(p,bearing(p,l));
                }
                continue;
            }
            stop(who);
            var next=road.store.edit(l);
            var job=job(next);
            job.putInt("seconds",elapsed(l)+run.credit);job.putInt("stage",step(l)+1);
            if(modern(l))JobPlan.of(l).advance(next);
            boolean end=remaining(next)==0;
            if(end)job.putBoolean("done",true);
            Dispatch.event(next,road.clock.now(),end?"work_done":"work_stage",who);
            var op=l.policy.getCompound("pending").getUUID("operation");
            TrailEvents.add(next,op,who,"work.stage","",step(next),end?"final":"complete");
            road.clock.save();road.store.commit(null,null,next);
            (end?Contact.STAMP:Contact.CLASP).only(p,(end?.69f:.54f)*(road.speech.talkingTo(p.getUUID())?.54f:1f));
            update(p,end?null:next,null);
            if(!end){
                spark(p,next);
                action(p,"Зачтено "+run.credit+" с · "+nextAction(next));
                continue;
            }
            road.desk.recover(next);
            var result=road.desk.status(p,op);
            if(result.right()!=null)road.game.follow(p,result.right());
            if(!result.committed())road.note(who,result.note());
            else action(p,"Наряд закрыт. Вещи ждут на стойке.");
        }
        if(tick%30==0)for(var p:road.game.server.getPlayerList().getPlayers()){
            if(!Campaign.present(p)||!road.site.safe().contains(p.position())||running.containsKey(p.getUUID()))continue;
            var l=find(p.getUUID());
            if(l!=null&&valid(p,l)){spark(p,l);if(tick%360==0&&!road.game.tracking(p,l.id))action(p,label(l));}
        }
    }
}
