package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.Still.*;

/** Local mechanism. A command authorises a bounded amount already present when
 * it is given. A delivery, restored cable or hot input cannot issue a command.
 * Whole dry packets, residual cell-volume and filter wear travel independently. */
final class AirUnit {
    final Station f;
    Direction breach;
    private int kind,volume,packets,filter,reclaim,reclaimKind;
    private int limit=1,order,overrideDose,offset;
    private boolean recover=true,fitted,initialized,inverted,forcedOpen,forcedSupply;
    private long bypass,heldUntil,lastFlow,lastHiss,snowAfter,weatherAfter,lastStroke=-1,lastTurn=-1,exhaustLoad;
    private UUID bypassActor,bypassOwner,bypassHome;
    private boolean localPractice;
    private int sense,rate,ports,flowKind;
    private String obstruction="";
    private AirDrive drive=AirDrive.ELECTRIC;
    private boolean pastSupply,pastFlow;
    private long plumeUntil,plumeReady;
    // End stops and shaft transitions are short-lived physical events. Neither
    // a reload nor a client walking into range should repeat one of them.
    private long seatAt=-1,shaftSeen=-1,reversedAt=-1;
    private boolean seatOpen;
    private int shaftSign,feed,branches;
    AirUnit(Station f){this.f=f;}
    private int portion(){return Rules.AIR_DOSE.get();}
    private int capacity(){return Rules.MIST_CAP.get()*portion();}
    private int allowance(){return Math.min(volume,limit==0?capacity():limit*portion());}
    private void updateStock(){
        f.charge=(volume+portion()-1)/portion();
        packets=Math.min(packets,volume/portion());
        if(volume==0)kind=EMPTY;
        f.n.persist();
    }
    private void contents(CompoundTag t){
        t.putInt("mix",kind);t.putInt("cells",volume);t.putInt("sealed",packets);
        t.putInt("filter",filter);t.putInt("residue",reclaim);t.putInt("substance",reclaimKind);
    }
    private void restore(CompoundTag t){
        kind=Math.clamp(t.getInt("mix"),EMPTY,WHITE);
        volume=kind==EMPTY?0:Math.clamp(t.getInt("cells"),0,24*192);
        if(volume==0)kind=EMPTY;
        packets=FrostBases.packet(kind).isEmpty()?0:Math.clamp(t.getInt("sealed"),0,volume/portion());
        f.charge=(volume+portion()-1)/portion();
        filter=Math.clamp(t.getInt("filter"),0,Respirator.CAPACITY);
        reclaimKind=Math.clamp(t.getInt("substance"),EMPTY,WHITE);
        reclaim=reclaimKind==EMPTY?0:Math.clamp(t.getInt("residue"),0,Rules.AIR_RECOVER.get()*portion()-1);
    }
    void save(CompoundTag t){
        if(snowAfter>0)t.putLong("airSnow",snowAfter);
        if(f.type==BLOWER){
            var tank=new CompoundTag();contents(tank);
            tank.putInt("quota",limit);tank.putBoolean("recover",recover);
            tank.putBoolean("shaft",fitted);
            t.put("air",tank);
        }else if(f.type==DUCT && breach!=null)t.putInt("split",breach.ordinal()+1);
    }
    void load(CompoundTag t){
        snowAfter=Math.max(0,t.getLong("airSnow"));
        if(f.type==BLOWER){
            var tank=t.getCompound("air");restore(tank);
            limit=switch(tank.getInt("quota")){case 0,1,2,4->tank.getInt("quota");default->1;};
            recover=tank.getBoolean("recover");fitted=tank.getBoolean("shaft");
            snowAfter=Math.max(snowAfter,tank.getLong("snow"));
            // No pending alarm, raid override or unfinished release crosses a reload.
            order=0;
            if(!t.contains("air") || f.mode==1){f.enabled=false;f.mode=0;}
            if(!tank.contains("quota"))limit=1;
        }else{
            f.enabled=true;
            int side=t.getInt("split")-1;
            breach=f.type==DUCT && side>=0 && side<6?PowerGrid.SIDES[side]:null;
        }
    }
    void pack(ItemStack kit){
        if(snowAfter>0 && f.service()!=null && snowAfter>f.clock())
            CustomData.update(DataComponents.CUSTOM_DATA,kit,t->t.putLong("airSnow",snowAfter));
        if(f.type==DUCT && breach!=null)
            CustomData.update(DataComponents.CUSTOM_DATA,kit,t->t.putInt("split",breach.ordinal()+1));
        if(f.type!=BLOWER || volume+filter+reclaim==0)return;
        var tank=new CompoundTag();contents(tank);
        CustomData.update(DataComponents.CUSTOM_DATA,kit,t->t.put("air",tank));
    }
    void unpack(ItemStack kit){
        var data=kit.get(DataComponents.CUSTOM_DATA);
        if(data!=null){
            var tag=data.copyTag();
            if(f.type==BLOWER)restore(tag.getCompound("air"));
            if((f.type==BLOWER || f.type==GRILLE) && f.service()!=null)
                snowAfter=Math.clamp(tag.getLong("airSnow"),0L,f.service().store.until(12000));
            int split=tag.getInt("split")-1;
            if(f.type==DUCT && split>=0 && split<6)breach=PowerGrid.SIDES[split];
        }
        if(f.type!=BLOWER)return;
        f.enabled=false;f.mode=0;f.n.persist();
    }
    static void tooltip(PowerType type,CustomData data,List<Component> out){
        String line=switch(type){
            case BLOWER->"Рычаг запускает и останавливает тягу. Режимы на корпусе";
            case GRILLE->"Открой за верхнюю ручку. Присядь и ползи вперёд";
            case DAMPER->"Боковой рычаг перекрывает ветку и лаз";
            default->"Соединяется по граням. Открытый конец теряет смесь";
        };
        out.add(Component.literal(line).withStyle(ChatFormatting.AQUA));
        if(type==DUCT)
            out.add(Component.literal("Кладка с четырёх сторон уплотняет стык.").withStyle(ChatFormatting.GRAY));
        if(type==DUCT && data!=null && data.getUnsafe().getInt("split")>0)
            out.add(Component.literal("Разошёлся шов · после установки затяни ключом").withStyle(ChatFormatting.GOLD));
        if(type!=BLOWER)return;
        out.add(Component.literal("Общая порция на все выходы · вентилятор Create сзади").withStyle(ChatFormatting.GRAY));
        out.add(Component.literal("Брось лист бумаги перед решёткой, чтобы проверить тягу.").withStyle(ChatFormatting.GRAY));
        if(data==null)return;
        var t=data.copyTag().getCompound("air");
        if(t.getInt("cells")>0)out.add(Component.literal(Still.name(t.getInt("mix"))+" · "+t.getInt("cells")+" яч. · выпуск закрыт").withStyle(ChatFormatting.GREEN));
        if(t.getInt("filter")>0)out.add(Component.literal("Фильтр · "+Respirator.percent(t.getInt("filter"))+" %").withStyle(ChatFormatting.GREEN));
    }
    boolean overridden(){return bypass>0 && f.service()!=null && f.clock()<bypass;}
    private boolean actor(ServerPlayer p){
        if(p==null || !f.n.maySabotage(p))return false;
        var s=f.service();var b=s.store.at(f.at);
        var owner=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
        return b!=null && b.owner().equals(f.n.owner()) && !b.detached() && s.online(b) &&
            owner!=null && !s.protectedPlayer(owner) && !s.reserved(p.blockPosition()) &&
            !RaidPolicy.held(f.level(),p.blockPosition()) && p.getServer().isPvpAllowed() &&
            (YardPractice.raiding(p) || owner.canHarmPlayer(p) && p.canHarmPlayer(owner) && !owner.isAlliedTo(p) && !p.isAlliedTo(owner));
    }
    private record Grip(BlockHitResult hit,long end){}
    private Map<ServerPlayer,Grip> grips;
    boolean reachable(ServerPlayer p){
        var grip=grips==null?null:grips.get(p);
        return grip!=null && grip.end()>=f.clock() && (actor(p) || f.practice(p)) &&
            AirControls.visible(f.n,p,grip.hit());
    }
    boolean terminal(ServerPlayer p,BlockHitResult hit){
        boolean ok=(actor(p) || f.practice(p)) && AirControls.visible(f.n,p,hit);
        if(ok){
            if(grips==null)grips=new WeakHashMap<>();
            grips.put(p,new Grip(hit,f.clock()+365));
        }else f.hint(p,"Нужна доступная клемма на рукояти");
        return ok;
    }
    void override(ServerPlayer p){
        if(!reachable(p) || overridden())return;
        bypass=f.service().store.until(Rules.AIR_OVERRIDE.get());
        bypassActor=p.getUUID();bypassOwner=f.n.owner();localPractice=f.practice(p);
        var home=f.service().store.at(f.at);bypassHome=home==null?null:home.id();
        forcedOpen=f.type==DAMPER && !open();
        forcedSupply=f.type==BLOWER && !(drive.fitted()?drive.supply():f.mode==1 || order>0);
        overrideDose=forcedSupply?Math.min(allowance(),portion()):0;
        f.n.sound(CONTACT);f.n.persist();
        if(f.type==DAMPER)moveGate();
        SignalLine.report(f,"Перемычка · "+f.zone());
        f.hint(p,(f.type==DAMPER?(forcedOpen?"Заслонка открыта":"Заслонка закрыта"):
            forcedSupply?"Тяга наружу":"Вытяжка")+" · "+((Rules.AIR_OVERRIDE.get()+19)/20)+" с");
    }
    private void clearOverride(){
        bypass=0;bypassActor=bypassOwner=bypassHome=null;localPractice=false;overrideDose=0;
    }
    private boolean legitimate(ServerPlayer p){
        if(p==null || !f.service().player(p) || p.isCreative() || !p.mayBuild() || f.service().protectedPlayer(p) ||
            !Objects.equals(bypassOwner,f.n.owner()) || !f.n.livePort() || !AirRoute.same(f,f.at))return false;
        var home=f.service().store.at(f.at);
        if(!Objects.equals(bypassHome,home==null?null:home.id()))return false;
        var server=p.serverLevel().getServer();
        if(localPractice)return !server.isDedicatedServer() && !server.isPublished() &&
            server.isSingleplayerOwner(p.getGameProfile()) && p.getTags().contains("frostbases_playground");
        var owner=server.getPlayerList().getPlayer(bypassOwner);
        return owner!=null && !f.service().protectedPlayer(owner) && server.isPvpAllowed() &&
            (YardPractice.raiding(p) || !YardPractice.owns(p,bypassOwner) && owner.canHarmPlayer(p) &&
                p.canHarmPlayer(owner) && !owner.isAlliedTo(p) && !p.isAlliedTo(owner));
    }
    void serviceOverride(){
        if(bypass==0)return;
        var player=bypassActor==null?null:f.level().getServer().getPlayerList().getPlayer(bypassActor);
        if(f.clock()<bypass && legitimate(player)){
            if(bypass-f.clock()==40 && player.distanceToSqr(f.at.getCenter())<16*16)
                f.hint(player,"Перемычка отпустит через 2 секунды");
            return;
        }
        clearOverride();
        if(f.type!=DAMPER)f.n.sound(AIR_FLAP);
        SignalLine.report(f,"Управление восстановлено · "+f.zone());
        if(f.type==DAMPER)moveGate();
    }
    private boolean open(){return f.n.getBlockState().getValue(BlockStateProperties.OPEN);}
    private boolean wantedOpen(){
        return overridden()?forcedOpen:f.type==DAMPER?(f.mode==0)^inverted:f.mode==1;
    }
    void moveGate(){
        if(f.type!=DAMPER && f.type!=GRILLE)return;
        if(f.type==DAMPER)inverted=input();
        boolean next=wantedOpen();
        if(open()==next){f.damaged=false;return;}
        if(!f.n.active || !f.n.livePort() || !AirRoute.same(f,f.at))return;
        if(!next && (AirBlock.occupied(f) || !f.level().getEntitiesOfClass(LivingEntity.class,new AABB(f.at).inflate(.16),
                e->e.isAlive() && !e.isSpectator()).isEmpty())){
            f.damaged=true;return;
        }
        f.damaged=false;
        var state=f.n.getBlockState().setValue(BlockStateProperties.OPEN,next);
        if(f.level().setBlock(f.at,state,Block.UPDATE_ALL)){
            f.n.sound(AIR_FLAP);
            if(f.type==DAMPER){
                if(!next){lastFlow=heldUntil=0;flowKind=EMPTY;}
                seatOpen=next;
                seatAt=f.clock()+AirControls.SWING;
            }
        }
    }
    void settle(){
        if(seatAt<0 || f.clock()<seatAt)return;
        long deadline=seatAt;
        seatAt=-1;
        if(f.clock()==deadline && f.type==DAMPER && f.n.livePort() &&
            seatOpen==open() && seatOpen==wantedOpen() && AirRoute.same(f,f.at))f.n.sound(AIR_STOP);
    }
    private void shaft(long t){
        if(!drive.fitted() || drive.fault()){shaftSeen=-1;return;}
        if(drive.rpm()==0)return;
        int direction=drive.supply()?1:-1;
        // A gearshift can spend a few ticks at zero while Create reconnects
        // the kinetic network. A later cold start is a start, not a reversal.
        if(shaftSeen>=0 && t-shaftSeen<=20 && direction!=shaftSign){
            f.n.sound(AIR_REVERSE);
            reversedAt=t;
        }
        shaftSeen=t;shaftSign=direction;
    }
    private void shut(){
        f.enabled=false;f.mode=0;f.stop();f.n.persist();f.n.sound(OFF);
    }
    boolean switchBy(ServerPlayer p){
        if(!f.owner(p) || !f.n.livePort() || !AirRoute.same(f,f.at))return false;
        if(f.type==DUCT)return false;
        if(f.type!=BLOWER){configure(f.mode+1);f.hint(p,status());return true;}
        if(f.enabled){shut();f.hint(p,"Машина остановлена");}
        else {configure(0);f.hint(p,drive.fitted()?"Мотор включён · проверь вал":"Вытяжка включена · проверь ленту");}
        return true;
    }
    // A real manual handle only changes commands. The next normal power
    // pass must feed the motor. A stalled or reversed Create shaft, a sealed
    // outlet and a physical override remain faults for the operator to fix.
    private long cleared=-1;
    private boolean extracted;
    private int emptySamples;
    private void settling(){
        cleared=f.clock();
        // One change of pitch after a genuine extraction. A running
        // blower in a clean room must never tick or chime every cycle.
        if(extracted && ++emptySamples>=2){
            extracted=false;
            f.n.sound(FILTER_REST);
        }
    }
    void exhaust(){
        if(f.type!=BLOWER)return;
        order=overrideDose=0;initialized=false;cleared=-1;lastStroke=-1;
        f.previous=true;f.mode=0;f.enabled=true;f.revokeOrder();
        f.lit=false;f.damaged=false;rate=0;obstruction="";
        drive=AirDrive.read(f);fitted=drive.fitted();
        f.n.persist();f.n.sound(AIR_FLAP);
    }
    boolean pulling(){
        return f.live && f.enabled && f.lit && !f.damaged && !f.jam && sense<0 && ports>0;
    }
    boolean checkShaft(){
        var motor=AirDrive.read(f);
        return motor.fitted() && (motor.fault() || motor.rpm()==0 || motor.supply());
    }
    boolean clearSince(long ordered){
        return pulling() && cleared>=ordered && f.clock()-cleared<=7;
    }
    void configure(int value){
        if(!f.n.livePort() || !AirRoute.same(f,f.at) || f.type==DUCT)return;
        int mode=Math.floorMod(value,f.choices().length);
        if(f.type==BLOWER){
            if(mode!=0 && Escape.flushing(f)){
                obstruction="Сначала подними рычаг промывки";return;
            }
            if(mode==1 && volume==0){obstruction="Сначала заправь бак";f.damaged=true;return;}
            drive=AirDrive.read(f);fitted=drive.fitted();
            if(mode==1 && fitted && !drive.supply()){
                obstruction=drive.fault()?"Проверь вентилятор сзади":drive.rpm()==0?"Запусти вал Create":"Разверни вал на подачу";
                return;
            }
            f.mode=mode;f.enabled=true;initialized=false;lastStroke=-1;
            order=mode==1?allowance():0;
            obstruction="";f.damaged=false;
            f.n.sound(CONTACT);
        }else{
            f.enabled=true;f.mode=mode;
            moveGate();
        }
        f.n.persist();
    }
    void idle(){
        clearOverride();initialized=false;order=0;sense=rate=ports=0;lastStroke=-1;exhaustLoad=0;
        lastFlow=0;cleared=-1;obstruction="";pastFlow=extracted=false;emptySamples=0;
        shaftSeen=reversedAt=seatAt=-1;heldUntil=plumeUntil=0;flowKind=EMPTY;
        if(f.type==BLOWER && f.mode==1){f.mode=0;f.enabled=false;f.n.persist();}
    }
    private String stock(){
        if(volume<=0)return "Бак пуст";
        int units=volume/portion(),left=volume%portion();
        return Still.name(kind)+" · "+units+" порц."+(left==0?"":" + "+left+" яч.");
    }
    private void load(ServerPlayer p,ItemStack held){
        if(held==null || held.isEmpty() || held!=p.getMainHandItem() && held!=p.getOffhandItem())return;
        if(held.getItem() instanceof Respirator.Cartridge){
            if(!Respirator.clean(held) || Respirator.left(held)<=filter){
                f.hint(p,"Нужен более свежий фильтр");return;
            }
            int old=filter;filter=Respirator.left(held);
            held.consume(1,p);
            if(old>0 && !p.hasInfiniteMaterials())Fittings.give(p,Respirator.cartridge(old));
            if(f.n.series()==EquipmentSeries.DESPICABLE)WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.FILTERED);
            f.hint(p,"Фильтр · "+Respirator.percent(filter)+" %");
        }else{
            int id=Still.ingredient(held);
            boolean dry=FrostBases.portion(held);
            int count=dry?1:Rules.MIST_DOSE.get();
            if(id==EMPTY || !dry && !held.is(Items.POTION)){f.hint(p,"Нужна порция смеси или флакон зелья");return;}
            if(volume!=0 && id!=kind){f.hint(p,"В баке "+Still.name(kind)+" · смеси нельзя соединять");return;}
            if(volume+count*portion()>capacity()){f.hint(p,"В баке нет места");return;}
            held.consume(1,p);
            if(!p.hasInfiniteMaterials()){
                if(dry)packets++;else Fittings.give(p,new ItemStack(Items.GLASS_BOTTLE));
            }
            kind=id;volume+=count*portion();updateStock();
            if(f.n.series()==EquipmentSeries.DESPICABLE)WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.LOADING);
            f.hint(p,stock()+" · подачу включи на корпусе");
        }
        p.getInventory().setChanged();f.revokeOrder();f.n.persist();f.n.sound(FUEL);
    }
    boolean action(ServerPlayer p,int id){
        if(!f.owner(p) || !f.n.livePort() || !AirRoute.same(f,f.at) || f.type!=BLOWER ||
            !p.containerMenu.getCarried().isEmpty())return false;
        switch(id){
            case 101 -> limit=switch(limit){case 1->2;case 2->4;case 4->0;default->1;};
            case 102 -> {recover=!recover;if(!recover){reclaim=0;reclaimKind=EMPTY;}}
            case 103 -> {
                if(filter<=0 || f.enabled){f.hint(p,"Выключи мотор перед снятием фильтра");return false;}
                var item=Respirator.cartridge(filter);filter=0;f.n.persist();Fittings.give(p,item);
            }
            case 104 -> {
                if(f.enabled || packets<=0){f.hint(p,"Выключи мотор · можно вернуть целые сухие порции");return false;}
                var stack=FrostBases.packet(kind);
                if(stack.isEmpty())return false;
                int count=packets;volume-=count*portion();packets=0;updateStock();
                while(count>0){int amount=Math.min(count,stack.getMaxStackSize());count-=amount;Fittings.give(p,stack.copyWithCount(amount));}
            }
            case 105 -> {
                clearOverride();configure(0);
                var shaft=AirDrive.read(f);
            f.hint(p,!shaft.fitted()?"Подача закрыта · вытяжка":shaft.fault()?"Проверь вентилятор сзади":
                shaft.rpm()==0?"Смесь закрыта · вал стоит":shaft.supply()?"Смесь закрыта · разверни вал на вытяжку":
                "Смесь закрыта · вал на вытяжке");return true;
            }
            default -> {return false;}
        }
        order=Math.min(order,allowance());
        f.n.sound(CONTACT);f.n.persist();return true;
    }
    void use(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(!p.containerMenu.getCarried().isEmpty() || !f.n.livePort() || !AirRoute.same(f,f.at))return;
        boolean owner=f.owner(p);
        if(!owner && !actor(p) && !f.canRead(p))return;
        boolean lever=AirControls.visible(f.n,p,hit);
        if(Part.CUTTERS.is(held) && (f.type==GRILLE || f.type==DUCT)){
            if(!lever || !f.cuttable(p,held) || !owner && !actor(p)){
                f.hint(p,"Ищи крепёж у ручки или шов секции");return;
            }
            if(f.type==GRILLE && open() || f.type==DUCT && breach!=null)return;
            if(!owner && !f.n.interference(p,76,36,"Снятие скобы"))return;
            if(f.type==GRILLE)configure(1);
            else {breach=hit.getDirection();f.n.persist();}
            f.cut(p,held);f.n.sound(AIR_SCRAPE);
            SignalLine.report(f,f.type==GRILLE?"Снята скоба решётки":"Разошёлся шов трубы");
            f.hint(p,f.type==GRILLE?"Присядь и ползи вперёд":"Воздух уходит в разрыв");return;
        }
        if(!owner){if(f.canRead(p))StationMenu.open(f,p);else f.hint(p,"Пульт закрыт");return;}
        if(PhysicalPanel.repeating(f.n,p,75))return;
        if(PhysicalPanel.selector(held)){
            if(f.type==BLOWER){
                var route=AirRoute.find(f);
                for(var mouth:route.ports)if(p.getEyePosition().distanceToSqr(mouth.centre())<100 &&
                    Sensors.open(f,p.getEyePosition(),mouth.centre(),net.minecraft.world.level.ClipContext.Fluid.ANY))
                    Sensors.mark(f,p,mouth.centre());
                f.hint(p,status()+" · "+stock()+" · выпусков "+route.ports.size());
            }else f.hint(p,status());
            return;
        }
        if(Part.wrench(held) && f.type==DUCT && breach!=null){
            breach=null;f.n.persist();f.n.sound(CONTACT);f.hint(p,"Шов затянут");return;
        }
        switch(AirControls.touch(f.type,held,lever,p.isShiftKeyDown())){
            case GRIP->{switchBy(p);return;}
            case FILTER,DOSE,POTION->{load(p,held);return;}
            case INVALID->{f.hint(p,"Нужна готовая порция или обычное зелье с одним подходящим эффектом");return;}
            case PANEL->{}
        }
        if(f.type==DUCT){f.hint(p,status());return;}
        StationMenu.open(f,p);
    }

    int demand(){
        if(f.type!=BLOWER || !f.enabled)return 0;
        var motor=AirDrive.read(f);
        if(motor.fitted())return 0;
        return f.type.operatingDraw(order>0 || overridden() && forcedSupply || exhaustLoad>f.clock());
    }
    void stroke(AirWorks works,long t){
        if(f.type!=BLOWER || !f.enabled || !f.live || f.jam || !f.n.active || !f.n.livePort() ||
            f.group==null || !AirRoute.same(f,f.at))return;
        if(lastStroke>=0 && t-lastStroke!=1){initialized=false;order=0;}
        lastStroke=t;
        drive=AirDrive.read(f);
        shaft(t);
        if(fitted!=drive.fitted()){
            if(fitted){clearOverride();f.mode=0;order=0;initialized=false;}
            fitted=drive.fitted();f.n.persist();
        }
        // A shaft controls air direction, not the metering valve. A stop
        // or reversal must not save a charge for the next person at the gearshift.
        if(fitted && !drive.supply()){
            order=0;
            if(f.mode==1)idleValve();
        }
        if(fitted && (drive.fault() || drive.rpm()==0)){
            initialized=false;
            if(f.mode>=2)order=0;
            f.lit=false;rate=0;f.damaged=drive.fault();pastFlow=false;
            obstruction=drive.fault()?"Проверь вентилятор сзади":"Вал стоит";return;
        }
        if((order>0 || overrideDose>0) && Escape.flushing(f))exhaust();
        if(f.mode>=2){
            var desk=f.group.desk(f);
            boolean valid=desk==null || desk.live && desk.mode!=3 && (f.mode!=2 || desk.mode!=2);
            boolean signal=valid && (f.mode==2?SignalLine.request(f):input());
            if(!overridden() && initialized && signal && !f.previous && order<=0 && volume>0 && (!fitted || drive.supply()) &&
                !Escape.flushing(f) && works.hostile(f,AirRoute.find(f)))order=allowance();
            f.previous=signal;initialized=true;
            if(!valid)order=0;
        }
        boolean supply=overridden()?forcedSupply:fitted?drive.supply():f.mode==1 || order>0;
        if(f.mode>=2 && order<=0 && !overridden() && !fitted){rate=0;f.lit=false;return;}
        if(f.mode==1 && !overridden() && order<=0){
            idleValve();
            if(!fitted)return;
        }
        if(Math.floorMod(t+f.at.hashCode(),5)!=0)return;
        var route=AirRoute.find(f);ports=route.ports.size();
        if(route.overflow || ports==0){
            obstruction=route.overflow?"Раздели сеть на две ветки":"Проверь выход и заслонку";
            f.damaged=true;f.lit=false;rate=0;pastFlow=false;return;
        }
        if(f.mode>=2 && order>0 && !overridden() && !works.hostile(f,route))order=0;
        int available=overridden()?overrideDose:order;
        int breathe=drive.rate();
        boolean inject=supply && available>0 && volume>0;
        if(!fitted && inject && f.n.allocated<Rules.AIR_RUN.get())return;
        if(inject && !safeSource()){
            f.damaged=true;f.lit=false;obstruction="Подача заблокирована";return;
        }
        if(!pastFlow || supply!=pastSupply){
            if(reversedAt<0 || t-reversedAt>=5)f.n.sound(inject?VALVE:AIR_CHANGE);
            if(lastTurn>=0 && t-lastTurn<100 && supply!=pastSupply && breathe>=Rules.AIR_RATE.get())firstSnow(route,supply);
        }
        lastTurn=t;pastFlow=true;pastSupply=supply;
        f.lit=true;f.damaged=false;obstruction="";sense=supply?1:-1;
        flowKind=EMPTY;
        for(var port:route.ports){
            // A stopped release may still carry clean air. Actual transfer
            // colours only those branches that moved a cell (AirWorks).
            route.flow(port,f.clock(),sense,EMPTY);
        }
        AirCurrent.breathe(f,route,supply,breathe,t);
        rate=breathe;
        if(supply && !inject){obstruction="Чистый воздух · подача закрыта";return;}
        if(supply){extracted=false;emptySamples=0;}
        if(!supply && !works.dirty(f)){rate=0;settling();return;}
        int allowed=supply?Math.min(breathe,Math.min(available,volume)):2*breathe;
        boolean checkOnly=!fitted && !supply && f.n.allocated<Rules.AIR_RUN.get();
        int captured=works.exchange(this,route,supply,kind,allowed,offset++,checkOnly);
        if(!supply){
            if(captured==0)settling();
            else{
                cleared=-1;emptySamples=0;
                if(captured>0 && !checkOnly)extracted=true;
            }
        }
        if(!supply && captured>0)exhaustLoad=f.clock()+8;
        if(checkOnly){rate=0;return;}
        rate=Math.max(0,captured);
        if(captured<0){
            obstruction=captured==-1?"Раздели объём на отсеки":"Жду рассеивания";
            f.damaged=true;return;
        }
        if(supply && captured>0){
            // A valve can open against an obstruction. The material noise only
            // follows the first paid stroke of a real discharge.
            // The shelter clock may pause independently of world time. Use
            // that same clock for the sound window and the replicated dial.
            long now=f.clock();
            flowKind=kind;
            if(now>=plumeUntil && now>=plumeReady){
                f.n.sound(Still.releaseSound(kind));
                plumeReady=now+28;
            }
            plumeUntil=now+6;
            volume-=captured;
            if(overridden())overrideDose-=captured;else order-=captured;
            updateStock();
            if(order==0 && f.mode==1 && !overridden())idleValve();
        }else if(supply)obstruction="Нет свободного объёма";
    }
    private void idleValve(){
        if(!fitted){shut();return;}
        f.mode=0;
        f.n.persist();
    }
    private boolean input(){
        for(Direction side:PowerGrid.SIDES){
            var at=f.at.relative(side);
            if(!f.here(at))continue;
            var state=f.level().getBlockState(at);
            if(!state.isSignalSource() || !AirRoute.same(f,at))continue;
            if(state.getBlock() instanceof PowerBlock && (!(f.level().getBlockEntity(at) instanceof PowerNode node) ||
                !Objects.equals(f.n.owner(),node.owner())))continue;
            if(state.getSignal(f.level(),at,side)>0)return true;
        }
        return false;
    }
    boolean safeSource(){
        var s=f.service();
        if(s==null || s.paused() || f.n.owner()==null || !f.n.livePort() || !AirRoute.same(f,f.at))return false;
        var owner=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
        return owner!=null && owner.connection!=null && owner.connection.getConnection().isConnected() &&
            !s.protectedPlayer(owner) && (s.store.at(f.at)!=null || s.player(owner));
    }
    void capture(int total,int composition){
        int trapped=Math.min(filter,total);
        if(trapped<=0)return;
        filter-=trapped;
        if(!recover || composition<=EMPTY || volume>0 && composition!=kind){
            reclaim=0;reclaimKind=EMPTY;
        }else{
            if(reclaimKind!=composition){reclaim=0;reclaimKind=composition;}
            int cost=Rules.AIR_RECOVER.get()*portion();
            reclaim+=trapped;
            while(reclaim>=cost){
                reclaim-=cost;
                if(volume+portion()<=capacity()){kind=composition;volume+=portion();}
            }
        }
        updateStock();
        if(filter==0){
            f.n.sound(LINE_FAULT);SignalLine.report(f,"Замени фильтр · "+f.zone());
            WorkshopBeat.operator(f,WorkshopBeat.Moment.SERVICE);
        }
    }
    private boolean litRoom(BlockPos pos){
        var w=f.level();
        if(w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,pos)<7)return false;
        for(var p:BlockPos.betweenClosed(pos.offset(-3,-2,-3),pos.offset(3,3,3))){
            if(!f.here(p))continue;
            var state=w.getBlockState(p);
            if(!state.is(Blocks.LANTERN) && !state.is(Blocks.SOUL_LANTERN) && !state.is(Blocks.SEA_LANTERN) &&
                !state.is(Blocks.REDSTONE_LAMP) && !(state.getBlock() instanceof PowerBlock lamp && lamp.type==LAMP))continue;
            if(state.getLightEmission(w,p)>0 && AirRoute.same(f,p))return true;
        }
        return false;
    }
    private void firstSnow(AirRoute route,boolean supply){
        if(f.clock()<Math.max(snowAfter,weatherAfter) || !f.level().dimensionType().hasSkyLight())return;
        weatherAfter=f.clock()+32;
        var w=f.level();
        AirRoute.Port outdoor=null,inside=null;
        for(var port:route.ports){
            var pos=port.mouth();
            if(port.leak() || port.collar().equals(f.at) || !AirRoute.same(f,pos.above()) || !AirRoute.same(f,pos.below()))continue;
            boolean sky=w.canSeeSky(pos.above()) &&
                w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())<=pos.getY();
            if(sky){
                boolean frost=w.getBiome(pos).value().coldEnoughToSnow(pos);
                var sill=w.getBlockState(pos.below());
                boolean snow=sill.is(Blocks.SNOW_BLOCK) || sill.is(Blocks.SNOW);
                boolean ice=snow && !w.isRaining() && AirRoute.same(f,pos.below(2)) &&
                    w.getBlockState(pos.below(2)).is(net.minecraft.tags.BlockTags.ICE);
                if(frost && (w.isRaining() || snow) || ice)outdoor=port;
            }
            if(!sky && inside==null && litRoom(pos))inside=port;
        }
        if(outdoor==null || inside==null || !(w.getBlockEntity(outdoor.collar()) instanceof PowerNode grille) ||
            grille.station.air==null || f.clock()<grille.station.air.snowAfter)return;
        grille.station.air.snowAfter=f.service().store.until(12000);
        grille.persist();
        snowAfter=f.service().store.until(12000);
        f.n.persist();
        Vec3 mouth=inside.centre(),dir=Vec3.atLowerCornerOf(inside.side().getNormal());
        Vec3 cross=inside.side().getAxis()==Direction.Axis.Y?new Vec3(1,0,0):new Vec3(-dir.z,0,dir.x);
        Vec3 lift=cross.cross(dir);
        for(int i=0;i<13;i++){
            double a=6.28*i/12;
            Vec3 at=mouth.add(dir.scale(.16+.042*i)).add(cross.scale(.18*Math.cos(a))).add(lift.scale(.18*Math.sin(a)));
            Vec3 push=dir.scale(supply?.044:-.044).add(cross.scale(.018*Math.sin(a))).add(lift.scale(.018*Math.cos(a)));
            w.sendParticles(ParticleTypes.SNOWFLAKE,at.x,at.y,at.z,0,push.x,push.y,push.z,1);
        }
        Vec3 star=mouth.add(dir.scale(supply?.23:.79));
        MistPuffs.paper(f,star,dir.scale(supply?1:-1));
    }
    void flow(long now,int direction,int mix,Direction upstream,Direction downstream){
        int inlet=upstream.ordinal()+1;
        if(lastFlow!=now+7 || sense!=direction || feed!=inlet){
            branches=0;flowKind=EMPTY;
        }
        feed=inlet;branches|=1<<downstream.ordinal();
        if(mix!=EMPTY)flowKind=mix;
        sense=direction;lastFlow=now+7;
    }
    private Direction leaking;
    void leak(long now,Direction side){
        boolean opened=now>=heldUntil || leaking!=side;
        leaking=side;heldUntil=now+7;
        if(opened && now>=lastHiss){f.n.sound(AIR_HISS);lastHiss=now+43;}
    }
    int dial(int bits){
        boolean blower=f.type==BLOWER;
        boolean flow=blower?f.lit:lastFlow>f.clock();
        Direction crack=breach!=null?breach:heldUntil>f.clock()?leaking:null;
        int shaftSpeed=blower && flow && fitted?Math.min(127,(drive.rpm()+1)/2):0;
        int path=!blower && flow && feed!=0 && branches!=0?
            feed<<4 | (Integer.numberOfTrailingZeros(branches)+1)<<7 | (Integer.bitCount(branches)>1?1<<10:0):0;
        // A pipe has no stock gauge. Reuse its six public segments for
        // actual outlet arms, so a T cannot point at a closed fourth side.
        int gauge=f.type==DUCT?(flow?branches:0):Math.min(f.charge,63);
        return (bits&15&~4) | (shaftSpeed<<4) | path | (flow?4:0) | (flow && sense>0?1<<11:0) |
            (overridden()?1<<12:0) | (filter>0?1<<13:0) | ((blower?kind:flow?flowKind:0)&7)<<14 |
            (flow && sense>0 && flowKind!=EMPTY && (!blower || f.clock()<plumeUntil)?1<<17:0) | (blower?Math.clamp((volume*7+capacity()-1)/capacity(),0,7)<<29:0) |
            (breach!=null || blower && fitted && flow && drive.supply()?1<<18:0) | (fitted?1<<19:0) | (crack==null?0:(crack.ordinal()+1)<<20) | (gauge<<23);
    }
    String status(){
        if(f.type==DUCT)return breach!=null?"Разрыв · затяни ключом":heldUntil>f.clock()?"Утечка · закрой решёткой":
            lastFlow>f.clock()?(sense>0?"Подача":"Вытяжка"):"Тяги нет";
        if(f.type!=BLOWER){
            if(f.damaged)return "Лаз занят · закрытие отложено";
            return (open()?"Открыто":"Закрыто")+(overridden()?" · обход "+((bypass-f.clock()+19)/20)+" с":inverted?" · по сигналу":"");
        }
        if(!f.enabled)return "Выключено";
        if(!f.live)return f.n.physical()==0?"Провод снизу или сзади":"Нужно "+demand()+" FE/т · проверь источник";
        if(f.jam)return "Помеха · выпуск закрыт";
        if(Escape.flushing(f))return overridden()?"Обход · выпуск перекрыт":checkShaft()?"Для промывки разверни вал":
            pulling()?"Промывка · вытяжка":"Промывка · проверь выход";
        if(overridden())return "Обход · "+(forcedSupply?"подача":"вытяжка")+" · "+((bypass-f.clock()+19)/20)+" с";
        if(!obstruction.isEmpty())return obstruction;
        if(f.mode>=2 && order==0 && !fitted)return "Жду новый сигнал";
        if(f.lit && sense<0 && rate==0 && cleared>=0)return "Вытяжка · чистый воздух";
        if(f.lit)return sense>0?"Подача · "+rate+" яч./такт":"Вытяжка · "+rate+" яч./такт";
        return "Проверяю выход";
    }
    void read(CompoundTag t,boolean owner){
        t.putString("status",status());
        if(f.type!=BLOWER)return;
        t.putString("stock",stock());
        var motor=AirDrive.read(f);
        t.putString("airDrive",!motor.fitted()?"Электричество · "+demand()+" FE/т":motor.fault()?"Проверь сторону Create":
            motor.rpm()==0?"Вал остановлен":"Create · "+motor.rpm()+" об/мин · "+(motor.supply()?"дует":"тянет"));
        t.putString("airRoute",!obstruction.isEmpty()?obstruction:"Выпусков "+ports+" · "+rate+" яч. за ¼ с");
        t.putString("airFilter",filter>0?"Фильтр "+Respirator.percent(filter)+" % · "+(recover?"возврат 1/"+Rules.AIR_RECOVER.get():"без возврата"):"Без фильтра · без возврата");
        t.putBoolean("shaft",motor.fitted());
        t.putBoolean("shaftFeeds",motor.supply());
        t.putBoolean("shaftReady",!motor.fault() && motor.rpm()>0);
        t.putBoolean("airFlush",Escape.flushing(f));
        t.putInt("airLimit",limit);t.putInt("airCells",volume);t.putInt("airRate",rate);
        t.putInt("airFilterLeft",filter);t.putBoolean("airRecover",recover);
        t.putInt("airCount",f.n.grid==null?0:f.n.grid.air.count(this));
        t.putInt("airDose",portion());t.putInt("capacity",Rules.MIST_CAP.get());
        if(owner){t.putInt("airPackets",packets);t.putInt("airOrder",order);}
    }
}
