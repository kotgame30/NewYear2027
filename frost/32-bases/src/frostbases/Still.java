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
    private static final String[] NAMES={"Пусто","Иней","Янтарь","Хрупкость","Пелена"};
    private static final Hazard[] CAUSES={null,Hazard.MIST,Hazard.FATIGUE,Hazard.FRAILTY,Hazard.GLIMMER};
    private final Station f;
    private boolean pipe,manual,initialized;
    private FluidStack vial=FluidStack.EMPTY;
    private long ready,until,previous=-1;
    private int kind;
    private Plume plume;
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
            else if(id==MobEffects.NIGHT_VISION || id==MobEffects.BLINDNESS || id==MobEffects.DARKNESS)kind=WHITE;
            else return EMPTY;
        }
        return kind;
    }
    private static int fluid(FluidStack s){
        if(s.isEmpty())return EMPTY;
        String id=BuiltInRegistries.FLUID.getKey(s.getFluid()).toString();
        if(id.equals("create:honey"))return AMBER;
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
    private boolean flask(ServerPlayer p,ItemStack held,int request){
        // Optional Aspect Alchemy hand input. Drain a private copy and exchange it
        // only after the actual dose and the replacement container have been checked.
        var key=BuiltInRegistries.ITEM.getKey(held.getItem());
        if(!"aspectalchemy".equals(key.getNamespace()) || held.getCount()!=1 ||
            !key.getPath().matches("(potion|honey_bottle)_(small|medium|large)"))return false;
        var vessel=held.copy().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
        if(vessel==null)return false;
        FluidStack amount=vessel.drain(MEASURE,FluidAction.SIMULATE);
        int id=fluid(amount),count=Rules.MIST_DOSE.get();
        if(request!=EMPTY && id!=request)return false;
        if(id==EMPTY || amount.getAmount()!=MEASURE || !vial.isEmpty() || !canFill(id,count)){
            f.hint(p,"Нужна совместимая порция · "+stock());return true;
        }
        if(FieldTraining.points(FieldTraining.Task.BREW,p,f.at)>=3 && canFill(id,count+1))count++;
        FluidStack actual=vessel.drain(MEASURE,FluidAction.EXECUTE);
        var out=vessel.getContainer();
        if(actual.getAmount()!=MEASURE || !FluidStack.isSameFluidSameComponents(actual,amount) || out.getCount()!=1 ||
            ItemStack.matches(out,held) || !canFill(id,count))return true;
        if(!p.hasInfiniteMaterials())p.setItemInHand(p.getMainHandItem()==held?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND,out);
        loadDose(id,count);if(request==EMPTY)f.hint(p,stock());return true;
    }
    boolean pour(ServerPlayer p,ItemStack held){return pour(p,held,EMPTY);}
    boolean pour(ServerPlayer p,ItemStack held,int request){
        if(!held.isEmpty() && FrostBases.portion(held)){
            if(held!=p.getMainHandItem() && held!=p.getOffhandItem())return false;
            int id=held.is(Items.SNOW_BLOCK)?SNOW:held.is(Items.SPIDER_EYE)?FRAIL:FrostBases.resin(held)?AMBER:WHITE;
            if(request==EMPTY?!f.owner(p):id!=request)return false;
            if(!ItemStack.isSameItemSameComponents(held,held.getItem().getDefaultInstance())){
                f.hint(p,"Нужна обычная порция без меток");return true;
            }
            int amount=request==EMPTY?1:Rules.MIST_DOSE.get();
            if(held.getCount()<amount || !vial.isEmpty() || !canFill(id,amount)){
                if(request==EMPTY)f.hint(p,f.lit?"Дождись конца выпуска":!vial.isEmpty()?"Сначала закончи подачу жидкости":
                    id!=kind?"Израсходуй «"+name(kind)+"» перед сменой смеси":"Колба полна");
                return true;
            }
            if(!p.hasInfiniteMaterials())held.shrink(amount);
            loadDose(id,amount);
            if(request==EMPTY)f.hint(p,stock());
            return true;
        }
        if(!held.isEmpty() && flask(p,held,request))return true;
        if(!held.is(Items.HONEY_BOTTLE) && !held.is(Items.POTION))return false;
        int id=held.is(Items.HONEY_BOTTLE)?AMBER:brew(held.get(DataComponents.POTION_CONTENTS));
        if(request!=EMPTY && id!=request)return false;
        if(id==EMPTY){
            f.hint(p,"Для колбы подойдут мёд, подходящее зелье или сухая порция");return true;
        }
        int count=Rules.MIST_DOSE.get();
        if(!vial.isEmpty() || !canFill(id,count)){
            f.hint(p,f.lit?"Дождись конца выпуска":!vial.isEmpty()?"Заполни мерник или сбрось остаток ножницами":
                kind!=id?"Сначала израсходуй "+NAMES[kind]:"В колбе нет места на "+count+" порц.");return true;
        }
        if(FieldTraining.points(FieldTraining.Task.BREW,p,f.at)>=3 && canFill(id,count+1))count++;
        var hand=p.getMainHandItem()==held?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        p.setItemInHand(hand,ItemUtils.createFilledResult(held,p,new ItemStack(Items.GLASS_BOTTLE)));
        loadDose(id,count);if(request==EMPTY)f.hint(p,stock());return true;
    }
    // Only the top accepts fluid. Partial packets are preserved as a single sealed 250 mB measure.
    // Once converted there is no extraction API for either the liquid or completed servings.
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
    void togglePort(){f.revokeOrder();pipe=!pipe;f.n.persist();f.n.sound(CONTACT);}
    void closePort(){pipe=false;}
    void tap(ServerPlayer p){
        togglePort();
        f.hint(p,!pipe?"Вход закрыт · "+stock():
            f.enabled?"Вход открыт · "+stock():"Только заправка · нужен ток · выпуск выключен");
    }
    boolean connected(){return pipe;}
    int gauge(){
        return (pipe?ControlFace.TAP_OPEN:0) | (vial.isEmpty()?0:ControlFace.PARTIAL) |
            (ready>0 && f.clock()<ready?ControlFace.COOLING:0);
    }
    boolean flush(ServerPlayer p){
        if(vial.isEmpty())return false;
        vial=FluidStack.EMPTY;pipe=false;f.n.persist();f.n.sound(OFF);f.hint(p,"Мерник опустошён, подача закрыта");return true;
    }
    void save(CompoundTag root,HolderLookup.Provider lookup){
        root.putInt("brew",kind);root.putBoolean("pipe",pipe);root.putLong("settles",ready);
        if(!vial.isEmpty())root.put("measure",vial.save(lookup));
    }
    void load(CompoundTag root,HolderLookup.Provider lookup){
        kind=Math.clamp(root.getInt("brew"),0,WHITE);
        f.charge=kind==EMPTY?0:Math.min(f.charge,Rules.MIST_CAP.get());
        f.angle=kind;ready=root.getLong("settles");pipe=root.getBoolean("pipe");
        vial=FluidStack.parseOptional(lookup,root.getCompound("measure"));
        if(fluid(vial)==EMPTY || vial.getAmount()>=MEASURE)vial=FluidStack.EMPTY;
    }
    String stock(){
        return (f.charge>0?NAMES[kind]+" · "+f.charge+" порц.":"Колба пуста")+
            (vial.isEmpty()?"":" + "+vial.getAmount()*100/MEASURE+"%");
    }
    String checkNozzle(){
        if(f.clock()<ready)return status();
        return new Plume(f,kind).blockage();
    }
    String guidance(){return Plume.character(f.charge==0 && !busy()?EMPTY:kind);}
    boolean readyToArm(ServerPlayer p){
        if(f.charge==0 && !pipe){f.hint(p,"Вложи сухую порцию, налей мёд или зелье");return false;}
        if(f.charge==0)return true;
        var stop=new Plume(f,kind).blockage();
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
    String status(){
        if(f.started>=0)return "Отойди! "+Math.max(1,(Rules.MIST_WARN.get()-(f.level().getGameTime()-f.started)+19)/20)+" с";
        if(problemUntil>f.clock())return problem;
        if(f.lit)return "Идёт выпуск";
        if(f.clock()<ready)return "Ожидание · "+((ready-f.clock()+19)/20)+" с";
        return f.charge>0?NAMES[kind]:"Нужна заправка";
    }
    boolean busy(){return f.lit || f.started>=0;}
    void idle(){
        if(f.n.grid!=null)f.n.grid.clouds.remove(this);
        manual=false;initialized=false;until=0;plume=null;
        treated.clear();f.started=-1;f.lit=false;f.severity=0;
    }
    boolean press(ServerPlayer p){
        if(!f.enabled || f.mode!=0 && !busy())return false;
        if(busy()){f.toggle();f.hint(p,"Клапан закрыт");return true;}
        if(!f.live){String why=f.n.diagnosis();f.toggle();f.hint(p,why+" · клапан закрыт");return true;}
        if(f.charge==0 || f.clock()<ready){f.hint(p,status());return true;}
        if(!readyToArm(p))return true;
        if(f.jam){f.hint(p,"Помеха · выпуск заблокирован");return true;}
        if(f.n.grid.clouds.size()>=Rules.MIST_LIMIT.get()){f.hint(p,"Дождись рассеивания облаков");return true;}
        manual=true;f.hint(p,"Отойди за угол или нажми снова");return true;
    }
    boolean veil(BlockPos pos) {
        return kind==WHITE && f.lit && f.started<0 && f.live && plume!=null && f.n.active && !f.n.isRemoved() &&
            f.at.closerThan(pos,Rules.MIST_RADIUS.get()+1.5) && plume.covers(pos.getCenter());
    }
    void survey(ServerPlayer p){
        var sketch=new Plume(f,kind==EMPTY?WHITE:kind);
        sketch.survey(p);
    }
    private Set<UUID> inside(){
        if(kind!=WHITE)return Set.of();
        var home=f.service().store.at(f.at);
        if(home==null)return Set.of();
        var eyes=new HashSet<UUID>();
        for(var p:f.level().players()){
            if(plume==null || !f.lit)break;
            var id=p.getUUID();
            if(!f.at.closerThan(p.blockPosition(),Rules.MIST_RADIUS.get()+3) || !plume.covers(p.getEyePosition()) ||
                !Guard.boundary(f,home,p,true))continue;
            if(!treated.contains(id)){
                if(treated.size()>=12 || Guard.resting(f,p))continue;
                UUID op=UUID.randomUUID();
                if(!Guard.allowed(f,p,CAUSES[kind],op,false) || !Guard.boundary(f,home,p,true) ||
                    !f.lit || plume==null || !plume.covers(p.getEyePosition()))continue;
                treated.add(id);
                Guard.protect(f,p);Guard.allowed(f,p,CAUSES[kind],op,true);
            }
            if(!f.lit || plume==null)break;
            eyes.add(id);
        }
        return eyes;
    }
    private void sweep(){
        // A maximum of twelve distinct recipients. Doors and distance are checked at
        // contact, not at arming. A sealed room cannot spill through a shared wall.
        if(kind==WHITE || treated.size()>=12)return;
        var home=f.service().store.at(f.at);
        List<LivingEntity> candidates=new ArrayList<>(12);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),new AABB(f.at).inflate(Rules.MIST_RADIUS.get()+1),
            e->(e instanceof ServerPlayer || e instanceof Enemy) && !treated.contains(e.getUUID()) && plume.touches(e),
            candidates,12);
        for(var e:candidates){
            if(treated.size()>=12)break;
            if(Guard.resting(f,e) || !Guard.boundary(f,home,e,true))continue;
            treated.add(e.getUUID());
            UUID op=UUID.randomUUID();
            if(!Guard.allowed(f,e,CAUSES[kind],op,false) || !Guard.boundary(f,home,e,true) || !f.lit)continue;
            var effect=kind==AMBER?MobEffects.DIG_SLOWDOWN:kind==FRAIL?MobEffects.WEAKNESS:MobEffects.MOVEMENT_SLOWDOWN;
            if(e.addEffect(new MobEffectInstance(effect,Rules.MIST_TIME.get(),0,false,true))){
                Guard.protect(f,e);Guard.allowed(f,e,CAUSES[kind],op,true);
            }
        }
    }
    void step(long t){
        if(!f.enabled)return; // A powered inlet by itself must never fire.
        if(previous+1!=t){boolean press=manual;idle();manual=press;}
        previous=t;
        if(busy() && (!f.n.grid.clouds.contains(this) || f.jam || !f.n.livePort() || plume==null ||
            f.service().reserved(f.at) || f.level().getServer().getPlayerList().getPlayer(f.n.owner())==null)){
            idle();return;
        }
        if(f.started>=0){
            if((t-f.started)%6==0){
                Vec3 mouth=Sensors.origin(f);
                f.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,mouth.x,mouth.y,mouth.z,6,.12,.15,.12,.05);
            }
            if(t-f.started>=Rules.MIST_WARN.get()){
                if(f.charge==0){idle();return;}
                var stop=plume.blockage();
                if(!stop.isEmpty()){blocked(stop);idle();return;}
                f.charge--;f.started=-1;release=t;until=t+Rules.MIST_LIFE.get();
                ready=f.service().store.until(Rules.MIST_COOL.get());
                f.severity=2;f.n.persist();SignalLine.report(f,"Выпуск · "+NAMES[kind]);
                f.n.sound(RELOAD);
                f.level().playSound(null,f.at,SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,.52f,
                    switch(kind){case WHITE->.66f;case SNOW->1.47f;case AMBER->.94f;default->1.21f;});
            }
            return;
        }
        if(f.lit){
            if(t>=until){idle();return;}
            if((t-release)%4==0){
                plume.advance((int)(t-release));
                var eyes=inside();
                if(plume!=null && f.lit){plume.show(eyes);sweep();}
            }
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
        boolean edge=manual || initialized && signal && !f.previous;
        manual=false;f.previous=signal;initialized=true;
        if(!edge || f.charge<=0 || f.clock()<ready || f.jam || f.service().reserved(f.at) || !f.n.livePort() ||
            f.level().getServer().getPlayerList().getPlayer(f.n.owner())==null)return;
        if(f.n.grid.clouds.size()>=Rules.MIST_LIMIT.get()){blocked("Дождись рассеивания");return;}
        var spray=new Plume(f,kind);
        var stop=spray.blockage();
        if(!stop.isEmpty()){blocked(stop);return;}
        plume=spray;problemUntil=0;
        f.n.grid.clouds.add(this);f.started=t;f.lit=true;f.severity=1;
        f.n.sound(MIST_PRIME);
        f.level().playSound(null,f.at,SoundEvents.BREWING_STAND_BREW,SoundSource.BLOCKS,.85f,.88f);
    }
}
