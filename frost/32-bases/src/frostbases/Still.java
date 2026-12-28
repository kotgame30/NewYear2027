package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import frostbases.api.ShelterEvents.Hazard;
import static frostbases.EquipmentSeries.Signal.*;

/** Converts recognised Minecraft brews to a fixed local effect. An outside potion
 * never sets the amplifier, duration, area or a custom callback on another player. */
final class Still implements IFluidHandler {
    static final int EMPTY=0, SNOW=1, AMBER=2, FRAIL=3, WHITE=4;
    static final int MEASURE=250;
    private static final String[] NAMES={"Пусто","Иней","Смола","Слабость","Дым"};
    private static final Hazard[] CAUSES={null,Hazard.MIST,Hazard.FATIGUE,Hazard.FRAILTY,Hazard.GLIMMER};
    private final Station f;
    private boolean pipe,manual,initialized,selfTest;
    boolean configured;
    private boolean fast,manualRelease;
    private int pressure;
    private boolean primed(){return f.enabled && f.live && !f.jam && f.mode!=0 && f.charge>0 &&
        pressure>=Rules.JET_PRIME.get() && f.clock()>=ready && !busy();}
    void firstArm(){
        // A newly placed dispenser paired to a sensor needs no menu ceremony.
        // A saved manual setup and any explicit mode choice always win.
        if(!configured && f.mode==0 && SignalLine.count(f,false)>0)f.mode=2;
        configured=true;
    }
    private FluidStack vial=FluidStack.EMPTY;
    private long ready,until,previous=-1;
    private int kind,packed;
    private final List<Plume> jets=new ArrayList<>();
    private long release,problemUntil;
    private String problem="";
    private final Set<UUID> treated=new HashSet<>();
    Still(Station f){this.f=f;}
    static String name(int kind){return NAMES[Math.clamp(kind,0,NAMES.length-1)];}
    private static int brew(PotionContents contents){
        if(contents==null)return EMPTY;
        int kind=EMPTY;
        for(var effect:contents.getAllEffects()){
            if(kind!=EMPTY || effect.getDuration()<=0)return EMPTY;
            var id=effect.getEffect();
            if(id==MobEffects.MOVEMENT_SLOWDOWN)kind=SNOW;
            else if(id==MobEffects.DIG_SLOWDOWN)kind=AMBER;
            else if(id==MobEffects.WEAKNESS)kind=FRAIL;
            else if(id==MobEffects.BLINDNESS || id==MobEffects.DARKNESS)kind=WHITE;
            else return EMPTY;
        }
        return kind;
    }
    private static int fluid(FluidStack s){
        if(s.isEmpty())return EMPTY;
        String id=BuiltInRegistries.FLUID.getKey(s.getFluid()).toString();
        return id.equals("create:potion")?brew(s.get(DataComponents.POTION_CONTENTS)):EMPTY;
    }
    private boolean canFill(int id,int amount){
        return id!=EMPTY && (kind==id || kind==EMPTY || f.charge==0 && !f.lit && vial.isEmpty()) &&
            f.charge+amount<=Rules.MIST_CAP.get() && !f.lit;
    }
    private void loadDose(int id,int yieldCount){
        f.revokeOrder();
        problemUntil=0;kind=id;f.charge+=yieldCount;f.angle=kind;
        f.n.persist();f.n.sound(FUEL);
    }
    boolean acceptsOrder(int id){
        return !pipe && vial.isEmpty() && canFill(id,Rules.MIST_DOSE.get());
    }
    static boolean externalVial(ItemStack held){
        if(held.isEmpty())return false;
        var key=BuiltInRegistries.ITEM.getKey(held.getItem());
        return key.getNamespace().equals("aspectalchemy") && switch(key.getPath()){
            case "potion_small","potion_medium","potion_large"->true;
            default->false;
        };
    }
    static int ingredient(ItemStack held){
        if(held.isEmpty())return EMPTY;
        int dry=FrostBases.dose(held);
        if(dry!=EMPTY)return held.getComponentsPatch().isEmpty()?dry:EMPTY;
        if(held.getCount()!=1)return EMPTY;
        if(held.is(Items.POTION))return brew(held.get(DataComponents.POTION_CONTENTS));
        if(!externalVial(held))return EMPTY;
        var vessel=held.copy().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
        if(vessel==null)return EMPTY;
        FluidStack amount=vessel.drain(MEASURE,FluidAction.SIMULATE);
        return amount.getAmount()==MEASURE?fluid(amount):EMPTY;
    }

    /** Hand delivery and the owner's magazine both use an actual inventory index.
     * Drain external flasks on a private copy. Commit the swap only after the
     * meter, effect, capacity and resulting container have all been verified. */
    boolean pour(ServerPlayer p,ItemStack held){return pour(p,held,EMPTY);}
    boolean pour(ServerPlayer p,ItemStack held,int request){
        int slot=held==p.getMainHandItem()?p.getInventory().selected:held==p.getOffhandItem()?40:-1;
        if(slot<0 || held.isEmpty() || request==EMPTY && !f.owner(p))return false;
        int id=ingredient(held);
        if(request!=EMPTY && id!=request)return false;
        if(id==EMPTY){
            if(!held.is(Items.POTION) && !held.is(Items.HONEY_BOTTLE) && !FrostBases.portion(held))return false;
            if(request==EMPTY)SupplyMenu.open(f,p);
            return true;
        }
        int before=f.charge;
        if(request==EMPTY && p.isShiftKeyDown())return false;
        serve(p,slot,request,false);
        if(request==EMPTY)f.hint(p,before!=f.charge?stock():busy()?"Идёт выпуск":
            !vial.isEmpty()?"Заправка · в мернике осталась жидкость":
            f.charge>0 && kind!=id?"Сначала смени смесь в заправке":"Недостаточно места в колбе");
        return true;
    }
    boolean serve(ServerPlayer p,int slot,int request,boolean batch){
        if(slot<0 || slot>40 || !vial.isEmpty() || busy() || request==EMPTY && !f.owner(p))return false;
        var bag=p.getInventory();
        var held=bag.getItem(slot);
        int id=ingredient(held);
        if(id==EMPTY || request!=EMPTY && request!=id)return false;
        boolean solid=FrostBases.portion(held);
        int quantity=solid && request==EMPTY?
            batch?Math.min(held.getCount(),Rules.MIST_CAP.get()-f.charge):1:Rules.MIST_DOSE.get();
        if(quantity<=0 || !canFill(id,quantity))return false;
        if(solid){
            if(held.getCount()<quantity)return false;
            if(!p.hasInfiniteMaterials()){
                held.shrink(quantity);
                packed+=quantity;
            }
        }else{
            ItemStack out;
            if(held.is(Items.POTION))out=new ItemStack(Items.GLASS_BOTTLE);
            else{
                var vessel=held.copy().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
                if(vessel==null)return false;
                var amount=vessel.drain(MEASURE,FluidAction.SIMULATE);
                if(amount.getAmount()!=MEASURE || fluid(amount)!=id)return false;
                var actual=vessel.drain(MEASURE,FluidAction.EXECUTE);out=vessel.getContainer();
                if(actual.getAmount()!=MEASURE || !FluidStack.isSameFluidSameComponents(actual,amount) ||
                    out.getCount()!=1 || ItemStack.matches(out,held) || bag.getItem(slot)!=held || !canFill(id,quantity))return false;
            }
            if(FieldTraining.points(FieldTraining.Task.BREW,p,f.at)>=3 && canFill(id,quantity+1))quantity++;
            if(!p.hasInfiniteMaterials())bag.setItem(slot,out);
        }
        loadDose(id,quantity);bag.setChanged();return true;
    }
    int mix(){return f.charge>0 || busy()?kind:fluid(vial);}
    int partial(){return vial.getAmount();}
    int recoverable(){return packed;}
    boolean unload(ServerPlayer p){
        if(!f.owner(p) || f.enabled || pipe || busy() || packed<=0 || packed>f.charge)return false;
        ItemStack stack=FrostBases.packet(kind);
        if(stack.isEmpty())return false;
        var left=packed;
        f.revokeOrder();f.charge-=left;packed=0;f.n.persist();f.n.sound(OFF);
        while(left>0){
            int n=Math.min(left,stack.getMaxStackSize());left-=n;
            Fittings.give(p,stack.copyWithCount(n));
        }
        return true;
    }
    boolean purge(ServerPlayer p){
        if(!f.owner(p) || f.enabled || pipe || busy() || f.charge==packed && vial.isEmpty())return false;
        f.revokeOrder();vial=FluidStack.EMPTY;f.charge=packed;
        if(packed==0){kind=EMPTY;f.angle=EMPTY;}
        f.n.persist();f.n.sound(OFF);return true;
    }
    // Only the top accepts fluid. Partial packets are preserved as a single sealed 250 mB measure.
    // Converted liquid can never be taken out as crafted charges.
    private boolean port() {
        return pipe && f.live && f.n.active && f.n.livePort() && f.n.owner()!=null &&
            !f.service().reserved(f.at) && !f.service().reserved(f.at.above()) &&
            f.here(f.at.above()) && !RaidPolicy.held(f.level(),f.at.above()) &&
            f.service().store.at(f.at)==f.service().store.at(f.at.above());
    }
    @Override public int getTanks(){return 1;}
    @Override public int getTankCapacity(int tank){return tank==0?MEASURE:0;}
    @Override public FluidStack getFluidInTank(int tank){return tank==0 && port()?vial.copy():FluidStack.EMPTY;}
    @Override public boolean isFluidValid(int tank,FluidStack input){return tank==0 && fluid(input)!=EMPTY;}
    @Override public int fill(FluidStack input,FluidAction action){
        if(!port() || !isFluidValid(0,input) || !vial.isEmpty() && !FluidStack.isSameFluidSameComponents(vial,input))return 0;
        int id=fluid(input),yieldCount=Rules.MIST_DOSE.get();
        if(!canFill(id,yieldCount))return 0;
        int accepted=Math.min(input.getAmount(),MEASURE-vial.getAmount());
        if(accepted<=0 || !action.execute())return Math.max(0,accepted);
        int amount=accepted+vial.getAmount();
        if(amount==MEASURE){vial=FluidStack.EMPTY;loadDose(id,yieldCount);}
        else {vial=input.copyWithAmount(amount);f.n.persist();}
        return accepted;
    }
    @Override public FluidStack drain(int amount,FluidAction action){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack input,FluidAction action){return FluidStack.EMPTY;}
    static EquipmentSeries.Signal releaseSound(int kind){
        return switch(kind){
            case WHITE -> PLUME_SMOKE;
            case SNOW -> PLUME_FROST;
            case AMBER -> PLUME_RESIN;
            default -> PLUME_WEAK;
        };
    }
    void togglePort(){f.revokeOrder();pipe=!pipe;f.n.persist();f.n.sound(CONTACT);}
    void closePort(){pipe=false;}
    void tap(ServerPlayer p){
        togglePort();
        f.hint(p,!pipe?"Вход закрыт · "+stock():
            f.enabled?"Вход открыт · "+stock():"Приём из трубы · выпуск закрыт");
    }
    boolean connected(){return pipe;}
    int gauge(){
        return (pipe?ControlFace.TAP_OPEN:0) | (vial.isEmpty()?0:ControlFace.PARTIAL) |
            (ready>0 && f.clock()<ready?ControlFace.COOLING:0) | (primed()?1<<22:0)
                | (Math.clamp(pressure*7/Rules.JET_PRIME.get(),0,7)<<29);
    }
    void save(CompoundTag root,HolderLookup.Provider lookup){
        root.putInt("packets",packed);
        if(!configured)root.putBoolean("newValve",true);
        root.putInt("brew",kind);root.putBoolean("pipe",pipe);root.putLong("settles",ready);
        if(!vial.isEmpty())root.put("measure",vial.save(lookup));
    }
    void load(CompoundTag root,HolderLookup.Provider lookup){
        configured=root.contains("post") && !root.getBoolean("newValve");
        kind=Math.clamp(root.getInt("brew"),0,WHITE);
        f.charge=kind==EMPTY?0:Math.min(f.charge,Rules.MIST_CAP.get());
        f.angle=kind;ready=root.getLong("settles");pipe=root.getBoolean("pipe");
        vial=FluidStack.parseOptional(lookup,root.getCompound("measure"));
        packed=FrostBases.packet(kind).isEmpty()?0:Math.clamp(root.getInt("packets"),0,f.charge);
        // Keep pre-upgrade partial liquid visible, but never mix or spend it as a valid dose.
        if(vial.getAmount()>=MEASURE)vial=FluidStack.EMPTY;
    }
    String stock(){
        return (f.charge>0?NAMES[kind]+" · "+f.charge+" порц.":"Колба пуста")+
            (vial.isEmpty()?"":" + "+vial.getAmount()*100/MEASURE+"%");
    }
    String checkNozzle(){
        if(f.clock()<ready)return status();
        return obstruction(AirRoute.find(f));
    }
    String guidance(){return Plume.character(f.charge==0 && !busy()?EMPTY:kind)+" Одно работающее сопло расходует одну порцию.";}
    // Shut the valve, not a cloud already paid for. Leave those parcels
    // for the physical extractor. Cancel a pending warning before debit.
    void closeForWash(){
        f.revokeOrder();pipe=false;pressure=0;configured=true;
        f.mode=0;manual=false;initialized=false;
        if(f.started>=0)idle();
        f.n.persist();f.n.sound(VALVE);
    }
    boolean readyToArm(ServerPlayer p){
        if(Escape.flushing(f)){f.hint(p,"Закрыто · идёт промывка");return false;}
        if(f.charge==0 && !pipe){f.hint(p,"Открой заправку и выбери смесь");return false;}
        if(f.charge==0)return true;
        var stop=obstruction(AirRoute.find(f));
        if(stop.isEmpty())return true;
        f.hint(p,stop);return false;
    }
    boolean interrupt(ServerPlayer p,ItemStack shears){
        if(!busy() || !f.cuttable(p,shears))return false;
        boolean charged=f.started<0;
        f.toggle();
        ready=Math.max(ready,f.service().store.until(140));
        f.cut(p,shears);
        f.hint(p,charged?"Распылитель закрыт":"Тяга срезана до выпуска");
        SignalLine.report(f,"Срезана тяга · "+f.zone());
        return true;
    }
    private void blocked(String text){
        problem=text;problemUntil=f.clock()+105;
        SignalLine.report(f,text);
    }
    private int warning(){
        if(fast)return Rules.JET_OPEN.get();
        return kind==WHITE?Rules.MIST_WARN.get():Math.max(16,Rules.MIST_WARN.get()*3/4);
    }
    String status(){
        if(Escape.flushing(f))return "Клапан закрыт · промывка";
        if(f.started>=0)return fast?"Сброс давления":"Отойди! "+Math.max(1,(warning()-(f.level().getGameTime()-f.started)+19)/20)+" с";
        if(problemUntil>f.clock())return problem;
        if(f.lit)return "Идёт выпуск · сопел "+jets.size();
        if(f.clock()<ready)return "Ожидание · "+((ready-f.clock()+19)/20)+" с";
        if(f.charge>0 && f.mode!=0 && f.live)return primed()?"Под давлением · "+NAMES[kind]:"Набор давления";
        return f.charge>0?NAMES[kind]:"Нужна заправка";
    }
    boolean busy(){return f.lit || f.started>=0;}
    void idle(){
        if(f.n.grid!=null)f.n.grid.clouds.remove(this);
        manual=false;initialized=false;selfTest=false;until=0;jets.clear();pressure=0;fast=false;
        treated.clear();f.started=-1;f.lit=false;f.severity=0;
    }
    boolean press(ServerPlayer p){
        if(!f.enabled || f.mode!=0 && !busy())return false;
        if(busy() || manual){f.toggle();f.hint(p,"Клапан закрыт");return true;}
        if(!f.live){f.hint(p,f.n.diagnosis());return true;}
        if(f.charge==0 || f.clock()<ready){f.hint(p,status());return true;}
        if(!readyToArm(p))return true;
        if(f.jam){f.hint(p,"Помеха · выпуск заблокирован");return true;}
        if(f.n.grid.clouds.size()>=Rules.MIST_LIMIT.get()){f.hint(p,"Дождись рассеивания облаков");return true;}
        manual=true;selfTest=f.practice(p);f.hint(p,"Выпуск через "+Math.max(1,(warning()+19)/20)+" с · "+(selfTest?"учебная проба на себе":"владелец защищён")+" · повторное нажатие отменит");return true;
    }
    boolean veil(BlockPos pos) {
        if(kind!=WHITE || !f.lit || f.started>=0 || !f.live || !f.n.active || f.n.isRemoved())return false;
        for(var jet:jets)if(jet.outlet.mouth().closerThan(pos,Rules.MIST_RADIUS.get()+2) &&
            jet.covers(pos.getCenter()))return true;
        return false;
    }
    /** Each parcel of a burst can be extracted once. Legacy plumes are a
     * geometrical spray, so they wear the filter but can never mint packets. */
    boolean reachable(Station extractor){
        return f.live && f.lit && f.started<0 && f.n.active && !f.n.isRemoved() &&
            Objects.equals(f.n.owner(),extractor.n.owner()) && f.service().store.at(f.at)==f.service().store.at(extractor.at);
    }
    boolean draw(Station extractor,BlockPos pos,boolean checkOnly){
        if(!reachable(extractor))return false;
        for(var jet:jets)if(jet.draw(pos,checkOnly))return true;
        return false;
    }
    void survey(ServerPlayer p){
        var path=AirRoute.find(f);
        for(var port:path.ports){
            var sketch=new Plume(f,kind==EMPTY?WHITE:kind,port);
            sketch.survey(p);
        }
    }
    private List<Plume> plan(AirRoute path){
        var list=new ArrayList<Plume>(path.ports.size());
        for(var port:path.ports){
            var jet=new Plume(f,kind,port);
            if(jet.blockage().isEmpty())list.add(jet);
        }
        return list;
    }
    private String obstruction(AirRoute path){
        if(path.overflow)return "Раздели сеть · до "+Rules.JET_PORTS.get()+" сопел";
        if(path.ports.isEmpty())return "Проверь сухой выход и заслонку";
        if(!plan(path).isEmpty())return "";
        return new Plume(f,kind,path.ports.getFirst()).blockage();
    }
    private boolean reaches(LivingEntity e){
        for(var jet:jets)if(kind==WHITE?jet.covers(e.getEyePosition()):jet.touches(e))return true;
        return false;
    }
    private void treat(LivingEntity e){
        if(treated.size()>=12 || treated.contains(e.getUUID()))return;
        if(AirContact.apply(f,e,kind,selfTest,()->f.lit && f.started<0 && reaches(e)))treated.add(e.getUUID());
    }
    private Set<UUID> inside(Plume jet){
        if(kind!=WHITE)return Set.of();
        var eyes=new HashSet<UUID>();
        for(var player:f.level().players()){
            if(!f.lit || !jets.contains(jet))break;
            if(player.isSpectator() || !jet.outlet.mouth().closerThan(player.blockPosition(),Rules.MIST_RADIUS.get()+3) ||
                !jet.covers(player.getEyePosition()))continue;
            // Opacity is public physics, even for the installer and visitors.
            eyes.add(player.getUUID());
            treat(player);
        }
        return eyes;
    }
    private void sweep(){
        if(kind==WHITE || treated.size()>=12)return;
        List<LivingEntity> candidates=new ArrayList<>(12);
        for(var jet:jets){
            f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),
                new AABB(jet.outlet.mouth()).inflate(Rules.MIST_RADIUS.get()+1),
                e->(e instanceof ServerPlayer || e instanceof Enemy) && !treated.contains(e.getUUID()) &&
                    !candidates.contains(e) && jet.touches(e),candidates,12);
            if(candidates.size()>=12)break;
        }
        for(var e:candidates){
            if(treated.size()>=12 || !f.lit)break;
            treat(e);
        }
    }
    private boolean hostileAtNozzle(AirRoute path){
        int range=Rules.MIST_RADIUS.get()+1;
        for(var port:path.ports){
            var centre=port.centre();var dir=Vec3.atLowerCornerOf(port.side().getNormal());
            var selected=new ArrayList<LivingEntity>(1);
            f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),new AABB(port.mouth()).inflate(range),
                e->AirContact.allowed(f,e,false) && e.getBoundingBox().getCenter().subtract(centre).normalize().dot(dir)>.35 &&
                    AirRoute.clear(f,centre,e.getBoundingBox().getCenter()) && Sensors.clear(f,centre,e.getBoundingBox().getCenter()),
                selected,1);
            if(!selected.isEmpty())return true;
        }
        return false;
    }
    private void paint(){
        for(var jet:List.copyOf(jets)){
            var eyes=inside(jet);
            if(f.lit && jets.contains(jet))jet.show(eyes);
        }
    }
    void step(long t){
        if(!f.enabled)return; // A powered inlet by itself must never fire.
        if((manual || f.started>=0) && Escape.flushing(f))closeForWash();
        if(previous+1!=t){boolean press=manual,trial=selfTest;idle();manual=press;selfTest=press && trial;}
        previous=t;
        if(f.jam || f.charge<=0)pressure=0;
        else if(f.mode!=0 && !busy() && pressure<Rules.JET_PRIME.get()){
            pressure++;
            if(pressure==Rules.JET_PRIME.get() && f.clock()>=ready)f.n.sound(PRESSURE_LOCK);
        }
        if(busy() && (!f.n.grid.clouds.contains(this) || f.jam || !f.n.livePort() || jets.isEmpty() ||
            f.service().reserved(f.at) || f.level().getServer().getPlayerList().getPlayer(f.n.owner())==null)){
            idle();return;
        }
        if(f.started>=0){
            if((t-f.started)%6==0){
                for(var jet:jets){
                    Vec3 mouth=jet.outlet.centre();
                    f.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,mouth.x,mouth.y,mouth.z,6,.12,.15,.12,.05);
                }
            }
            if(t-f.started>=warning()){
                if(f.charge==0){idle();return;}
                var path=AirRoute.find(f);
                jets.removeIf(jet->!path.ports.contains(jet.outlet) || !jet.blockage().isEmpty());
                if(jets.isEmpty() || jets.size()>f.charge){blocked("Выход закрыт · смесь сохранена");idle();return;}
                if(!manualRelease && f.mode==1 && !hostileAtNozzle(path)){idle();return;}
                f.charge-=jets.size();
                for(var jet:jets)path.flow(jet.outlet,f.clock(),1,kind);
                packed=Math.min(packed,f.charge); // use the open liquid first
                f.started=-1;release=t;until=t+(fast?Rules.JET_LIFE.get():Rules.MIST_LIFE.get());
                ready=f.service().store.until(fast?Rules.JET_RECOVERY.get():Rules.MIST_COOL.get());
                f.severity=2;f.n.persist();SignalLine.report(f,"Выпуск · "+NAMES[kind]);
                f.n.sound(releaseSound(kind));
                for(var jet:jets)jet.advance(0);
                paint();
                if(kind!=WHITE && f.lit)sweep();
            }
            return;
        }
        if(f.lit){
            if(t>=until){idle();return;}
            if((t-release)%2==0){
                var path=AirRoute.find(f);
                jets.removeIf(jet->jet.spent() || !path.ports.contains(jet.outlet));
                if(jets.isEmpty()){idle();return;}
                if((t-release)%4==0)for(var jet:jets)path.flow(jet.outlet,f.clock(),1,kind);
            }
            for(var jet:jets)jet.advance((int)(t-release));
            if((t-release)%4==0)paint();
            if(kind!=WHITE && (t-release)%2==0 && f.lit)sweep();
            return;
        }
        boolean signal=switch(f.mode){
            case 1->f.input();
            case 2->SignalLine.request(f);
            case 3->SignalLine.hits(f)>=2;
            default->false;
        };
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3 || f.mode>=2 && desk.mode==2))signal=false;
        boolean byHand=manual;
        boolean edge=byHand || initialized && signal && (!f.previous || f.mode>=2 && SignalLine.freshBeam(f,t));
        manual=false;f.previous=signal;initialized=true;
        if(!edge || f.charge<=0 || f.clock()<ready || f.jam || Escape.flushing(f) || f.service().reserved(f.at) || !f.n.livePort() ||
            f.level().getServer().getPlayerList().getPlayer(f.n.owner())==null)return;
        if(f.n.grid.clouds.size()>=Rules.MIST_LIMIT.get()){blocked("Дождись рассеивания");return;}
        var path=AirRoute.find(f);
        var stop=obstruction(path);
        if(!stop.isEmpty()){blocked(stop);return;}
        if(!byHand && f.mode==1 && !hostileAtNozzle(path))return;
        fast=!byHand && primed();pressure=0;
        manualRelease=byHand;
        jets.clear();
        for(var jet:plan(path)){
            if(jets.size()>=f.charge)break;
            jets.add(jet);
        }
        if(jets.isEmpty())return;
        problemUntil=0;
        f.n.grid.clouds.add(this);f.started=t;f.lit=true;f.severity=1;
        f.n.sound(MIST_PRIME);
    }
}
