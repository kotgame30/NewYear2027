package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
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
    private record Run(UUID lot,int revision,int part,int remaining,int duration,long placement){}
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
        if(run!=null&&run.part>=2)handle(road.game.server.getPlayerList().getPlayer(who),false);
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
    private static int tool(Lot l){return Math.min(2,step(l));}
    static String nextAction(Lot l){return Fitting.label(l);}
    String bearing(ServerPlayer p,Lot job){
        var run=running.get(p.getUUID());
        if(run==null||!run.lot().equals(job.id))return nextAction(job)+" · "+Wire.duration(remaining(job));
        int left=(run.remaining()+19)/20;
        String tool=run.part()==0?Fitting.chosen(job).cut:run.part()==1?"Кромка":Fitting.chosen(job).press;
        int total=remaining(job)-run.duration()/20+left;
        return tool+" · цикл "+left+" с · всего "+Wire.duration(total);
    }
    private static int duration(Lot l){
        var seal=terms(l);
        int prep=seal.getInt("base"),done=elapsed(l);
        int stepSize=done<prep?Math.min((prep+2)/3,prep-done):Math.max(1,seal.getInt("unit"));
        return Math.min(remaining(l),Math.min(10,stepSize));
    }
    static Wire.MachiningSlip progress(Lot order){
        if(!held(order)||remaining(order)<1)return null;
        return new Wire.MachiningSlip(Fitting.chosen(order).ordinal(),step(order),elapsed(order),elapsed(order)+remaining(order),duration(order));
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
    BlockPos target(Lot l){return tools.size()==3?tools.get(tool(l)):null;}
    private boolean crown(BlockPos pos){
        if(tools.size()!=3||!tools.get(2).above().equals(pos))return false;
        var l=road.move.current();
        var w=road.game.server.overworld();
        return l!=null&&!l.bind()&&l.template()>=7&&w.hasChunkAt(pos)&&Arbor.has(w.getBlockState(pos),Arbor.Part.HEAD);
    }
    boolean isTool(BlockPos pos){return road.enabled&&(tools.contains(pos)||crown(pos));}
    private boolean toolOk(ServerPlayer p,Lot l){
        var pos=target(l);
        if(pos==null||!Sites.accessible(p,pos)&&!(tool(l)==2&&crown(pos.above())&&Sites.accessible(p,pos.above())))return false;
        var state=p.serverLevel().getBlockState(pos);
        return switch(tool(l)){
            case 0->state.is(Blocks.STONECUTTER);case 1->state.is(Blocks.GRINDSTONE);
            default->state.is(Blocks.LEVER)||Arbor.has(state,Arbor.Part.PRESS);
        };
    }
    boolean running(UUID who){return running.containsKey(who);}
    int workTicks(UUID who,Lot l){
        var run=running.get(who);
        return elapsed(l)*20+(run==null||!run.lot.equals(l.id)?0:run.duration-run.remaining);
    }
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
    void use(ServerPlayer p,BlockPos pos){
        var id=p.getUUID();
        if(!isTool(pos)||!Campaign.present(p)||!Sites.accessible(p,pos))return;
        if(crown(pos))pos=pos.below();
        if(running.containsKey(id)){var held=peek(id);if(held!=null)action(p,bearing(p,held));return;}
        var l=find(id);
        if(l==null){action(p,"Сначала выбери вещи для отработки на стойке.");return;}
        if(!valid(p,l)){action(p,"Проверь свой заказ у стойки.");return;}
        if(!pos.equals(target(l))||!toolOk(p,l)){road.speech.mistake(p);action(p,label(l));spark(p,l);return;}
        var tick=road.game.server.getTickCount();
        if(tick-struck.getOrDefault(id,-20)<5)return;
        struck.put(id,tick);
        int time=duration(l)*20;
        if(time<=0)return;
        running.put(id,new Run(l.id,l.revision,step(l),time,time,road.placement));
        road.game.follow(p,l.id);
        if(tool(l)==2)handle(p,true);
        update(p,l,running.get(id));
        if(tool(l)!=2)Contact.tool(tool(l)).only(p,road.speech.talkingTo(p.getUUID())?.26f:.52f);
        else Contact.CLASP.only(p,road.speech.talkingTo(p.getUUID())?.19f:.37f);
        if(step(l)==0)action(p,"Оставайся рядом до конца цикла.");
    }
    void tick(){
        int tick=road.game.server.getTickCount();
        for(var who:List.copyOf(running.keySet())){
            var run=running.get(who);
            if(run==null)continue;
            var l=road.store.get(run.lot);
            var p=road.game.server.getPlayerList().getPlayer(who);
            if(p==null||l==null||l.revision!=run.revision||run.placement!=road.placement||
                step(l)!=run.part||!valid(p,l)||!toolOk(p,l)){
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
                if((impact||tool(l)!=2&&elapsed%45==21)&&p.getMainHandItem().isEmpty())
                    p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
                running.put(who,new Run(l.id,l.revision,run.part,run.remaining-1,run.duration,run.placement));
                if(run.remaining%20==0){
                    spark(p,l);
                    if(tool(l)!=2&&(elapsed==60||elapsed==140)){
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
            job.putInt("seconds",elapsed(l)+run.duration/20);job.putInt("stage",step(l)+1);
            boolean end=remaining(next)==0;
            if(end)job.putBoolean("done",true);
            Dispatch.event(next,road.clock.now(),end?"work_done":"work_stage",who);
            var op=l.policy.getCompound("pending").getUUID("operation");
            TrailEvents.add(next,op,who,"work.stage","",step(next),end?"final":"complete");
            road.clock.save();road.store.commit(null,null,next);
            (end?Contact.STAMP:Contact.CLASP).only(p,(end?.69f:.54f)*(road.speech.talkingTo(p.getUUID())?.54f:1f));
            update(p,end?null:next,null);
            if(!end){spark(p,next);continue;}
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
