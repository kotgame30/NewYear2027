package frostbases;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.CombatRay.*;

/** A one-block, finite, hand-serviced instrument. The bolt, power demand,
 * public dials and operator controls all refer to the same server carriage. */
final class Combat {
    private static final int DRILL_MODE=0, MOB_MODE=1, WATCH_MODE=2, STRICT_MODE=3, SPECIAL_MODE=4;
    static final int MISS=1,BLOCKED=2,USED=3,SEVERED=4,BYPASSED=5;
    final Station f;
    final WhitePass pass;
    final TurretDrive drive;
    private UUID home,installer;
    private int stop;
    private long ready,heat,locker;
    private int missingFE;
    private int capacitor;
    private long retryAt;
    private boolean exhausted;
    private int trace;
    private long evidenceUntil;
    private Vec3 spot;
    private long nextInspect,inspectEnd;
    private UUID inspecting;

    // Optional single-lane instrument. No history, packets, saved data or
    // target pointer on a normal defence. Observations never drive aiming.
    static final class Bench {
        private final UUID target;
        long seen=-1;
        int shots,hits,blanks;
        float loss;
        private Bench(LivingEntity e){target=e.getUUID();}
        private boolean watches(LivingEntity e){return e!=null && target.equals(e.getUUID());}
    }
    private Bench bench;
    Bench measure(LivingEntity entity){return bench=entity==null?null:new Bench(entity);}
    void detected(LivingEntity e,long time){
        if(bench!=null && bench.seen<0 && bench.watches(e))bench.seen=time;
    }
    // The decoy has no target. A spring strike is a separate
    // observation, never credited as a projectile or a hit.
    void blank(){if(bench!=null && f.type==DUMMY)bench.blanks++;}
    void fired(LivingEntity e){if(bench!=null && bench.watches(e) && !practice())bench.shots++;}
    void landed(LivingEntity e,float before){
        if(bench!=null && bench.watches(e)){
            bench.hits++;
            bench.loss+=Math.max(0,before-e.getHealth());
        }
    }

    Combat(Station post){
        f=post;
        f.enabled=false;
        pass=new WhitePass(this,post);
        drive=new TurretDrive(this);
    }
    static String[] choices(PowerType type){
        return switch(type){
            case DUMMY -> new String[]{"Сигнал"};
            case LANCER -> new String[]{"Учение","Мобы","Охрана","Только при взломе","Пост вручную"};
            case SQUALL -> new String[]{"Учение","Мобы","Охрана","Только при взломе","Продувка"};
            default -> new String[]{"Учение","Мобы","Охрана","Только при взломе"};
        };
    }
    static int draw(PowerType type,boolean busy){
        if(type==DUMMY)return busy?2:1;
        return Rules.TURRET_IDLE.get()+(busy?Rules.TURRET_TRACK.get()+
            (type==RAILGUN?Rules.RAIL_FE.get():Rules.TURRET_SHOT.get()):0);
    }
    private int trackingDraw(){return draw(f.type,false)+Rules.TURRET_TRACK.get();}
    int railCapacity(){return Rules.RAIL_FE.get()*Rules.RAIL_WIND.get();}
    int railFE(){return Math.min(capacitor,railCapacity());}
    boolean poweredToFire(){
        return f.type==RAILGUN?railFE()==railCapacity() && f.n.allocated>=trackingDraw():
            f.n.allocated>=draw(f.type,true);
    }
    void discharge(){
        if(capacitor>0){capacitor=0;f.n.persist();}
    }
    // Capacity is energy already delivered by PowerFlow. A chunk reload can
    // retain it, never a victim, a direction, or a shorter warning.
    void chargeRails(){
        if(f.type!=RAILGUN || capacitor>=railCapacity())return;
        int paid=Math.clamp(f.n.allocated-trackingDraw(),0,Rules.RAIL_FE.get());
        if(paid>0){capacitor=Math.min(railCapacity(),capacitor+paid);f.n.persist();}
    }
    int cost(){
        if(f.type==DUMMY)return draw(f.type,drive.phase!=0);
        // After a failed transition rest on the idle load first. Then leave
        // ONE exact request latched in the grid until it really clears.
        // PowerFlow rolls incomplete requests back without spending FE.
        if(missingFE>0)return f.clock()<retryAt?draw(f.type,false):missingFE;
        if(f.type==RAILGUN && drive.fullPower())
            return trackingDraw()+Math.min(Rules.RAIL_FE.get(),railCapacity()-railFE());
        return drive.fullPower()?draw(f.type,true):
            draw(f.type,false)+(drive.tracking()?Rules.TURRET_TRACK.get():0);
    }
    static boolean support(Level w,BlockPos at){
        var below=at.below();
        if(w==null || w.isOutsideBuildHeight(below) || !w.hasChunkAt(below))return false;
        var state=w.getBlockState(below);
        return state.isFaceSturdy(w,below,Direction.UP) || state.getBlock() instanceof PowerBlock wire && wire.type==CABLE;
    }
    static VoxelShape shape(PowerType type,Direction face){return CombatRay.shape(type,face);}
    static boolean trigger(ServerPlayer p){return TurretDrive.trigger(p);}
    static void breach(ServerPlayer p,Base b){CombatSafety.breach(p,b);}
    static void tamper(ServerPlayer p,BlockPos at){CombatSafety.tamper(p,at);}
    static void control(Station f,LivingEntity e){CombatSafety.control(f,e);}
    static boolean covered(Station f,LivingEntity e){return CombatSafety.covered(f,e);}
    static boolean passage(Station f,ServerPlayer p){return p!=null && p.level()==f.n.getLevel() && passage(f,YardPractice.actor(p));}
    static boolean passage(Station f,UUID id){return WhitePass.allows(f,id);}
    boolean mayGrant(){return pass.available();}
    void grant(ServerPlayer p){pass.grant(p);}
    void revoked(){pass.revoke();}
    boolean practice(){return f.type!=DUMMY && f.mode==DRILL_MODE;}
    boolean monsters(){return f.mode==MOB_MODE;}
    boolean strict(){return f.mode==STRICT_MODE;}
    boolean manual(){return f.type==LANCER && f.mode==SPECIAL_MODE;}
    boolean purge(){return f.type==SQUALL && f.mode==SPECIAL_MODE;}
    boolean humans(){return f.type!=DUMMY && (f.mode==WATCH_MODE || strict() || manual());}
    int range(){return switch(f.type){
        case RATCHET->Rules.PAIR_RANGE.get();
        case SQUALL->Rules.GUST_RANGE.get();
        case TORCHJET->Rules.JET_RANGE.get();
        case RAILGUN->Rules.RAIL_RANGE.get();
        default->14;
    };}
    int arc(){
        int width=switch(f.type){case RATCHET->52;case SQUALL->40;case TORCHJET->48;case RAILGUN->36;default->32;};
        return stop==0?width:stop==1?width*3/4:width/2;
    }
    double dead(){return f.type==RAILGUN?5:f.type==LANCER || f.type==DUMMY?2:f.type==RATCHET?.95:.82;}
    int capacity(){return f.type==LANCER || f.type==TORCHJET?4:f.type==RATCHET?3:0;}
    int wind(){return switch(f.type){
        case LANCER -> Rules.LANCER_WIND.get();
        case RATCHET -> Rules.RATCHET_WIND.get();
        case TORCHJET -> Rules.JET_WIND.get();
        case RAILGUN -> Rules.RAIL_WIND.get();
        default -> Rules.SQUALL_WIND.get();
    };}
    boolean inside(LivingEntity e){
        Vec3 ray=e.getBoundingBox().getCenter().subtract(pivot(f));
        double dist=ray.lengthSqr();
        return dist<=range()*range() && ray.horizontalDistance()>=dead() && Math.abs(yaw(f,ray))<=arc() &&
            pitch(ray)>=CombatRay.LOW && pitch(ray)<=HIGH;
    }
    boolean bound(Base b){
        return installer!=null && installer.equals(f.n.owner()) && (b==null?!humans() && home==null:
            b.id().equals(home) && installer.equals(b.owner()) && !b.detached() && f.service().online(b) &&
                (!humans() || !b.disabled() && !b.switchedOff()));
    }
    boolean arm(ServerPlayer p){
        if(!f.owner(p) || !f.n.livePort() || f.service().reserved(f.at))return false;
        var b=PracticeBench.range(f,f.at);
        if(humans() && (b==null || b.disabled() || b.switchedOff()) || b!=null &&
            (b.detached() || !b.owner().equals(p.getUUID()) || !f.service().online(b))){
            f.hint(p,"Нужно своё убежище с включённым ядром");
            return false;
        }
        if(!practice() && capacity()>0 && f.charge<=0){
            f.hint(p,feedName()+" · в правый лоток с тыла");
            return false;
        }
        if(humans() && !f.level().getServer().isPvpAllowed()){
            f.hint(p,"Бой с игроками на этом сервере отключён");
            return false;
        }
        home=b==null?null:b.id();
        installer=f.n.owner();
        drive.clear();
        if(practice())f.hint(p,drillNote());
        else if(manual())f.hint(p,"Монтажный ключ в руку · сзади нажми «За рычаги»");
        return true;
    }

    String drillNote(){
        return switch(f.type){
            case RAILGUN -> "Учение · холостой разряд катушек, "+railCapacity()+" FE";
            case SQUALL -> "Учение · без толчка и расчистки дыма";
            default -> "Учение · холостой ход, без расхода зарядов";
        };
    }

    private long now(){return f.n.getLevel()==null || f.service()==null?0:f.clock();}
    boolean ready(){return missingFE==0 && f.clock()>=ready && f.clock()>=locker;}
    boolean empty(){return !practice() && capacity()>0 && f.charge<=0;}
    private int coolingTime(){return f.type==TORCHJET?Rules.JET_WAIT.get():Rules.RAIL_WAIT.get();}
    boolean cooling(){return heat>0 && heat==ready && now()<ready &&
        (f.type!=TORCHJET || !drive.discharging());}
    void paid(){
        if(f.type==RAILGUN)discharge();
        if(practice()){
            ready=Math.max(ready,f.service().store.until(48));
            f.n.persist();
            return;
        }
        if(capacity()>0){
            f.charge--;
            exhausted=f.charge==0;
        }
        if(f.type==RATCHET){
            if(heat>f.clock()){
                ready=f.service().store.until(Rules.RATCHET_WAIT.get());
                heat=ready;
            }else{
                ready=f.service().store.until(33);
                heat=f.service().store.until(160);
            }
        }else if(f.type==TORCHJET || f.type==RAILGUN){
            int open=f.type==TORCHJET?Rules.JET_RUN.get():0;
            heat=ready=f.service().store.until(open+coolingTime());
        }else{
            ready=f.service().store.until(f.type==SQUALL?Rules.SQUALL_WAIT.get():Rules.LANCER_WAIT.get());
            if(f.type==SQUALL)heat=ready;
        }
        f.n.persist();
    }
    void trace(int kind,Vec3 at){
        if(f.type==DUMMY || f.n.isRemoved())return;
        trace=kind;
        evidenceUntil=f.service().store.until(1200L*3);
        spot=kind==MISS?at:null;
        f.n.persist();
    }
    void override(){trace(BYPASSED,null);}
    private String clue(){
        if(evidenceUntil<=now())return "Следов нет";
        return switch(trace){
            case MISS -> "Зарубка на кладке";
            case BLOCKED -> "Косой след щита";
            case USED -> f.type==SQUALL?"Иней на жалюзи":f.type==TORCHJET?"Закопчено сопло":
                f.type==RAILGUN?"Потемнели контакты":"Сработала подача";
            case SEVERED -> "Срезана клемма";
            case BYPASSED -> "Сдвинут шунт";
            default -> "Следов нет";
        };
    }
    private void wipe(){
        trace=0;evidenceUntil=0;spot=null;
        f.n.persist();
    }

    /** Coarse pose only. No actor, line, verdict or target is sent here. */
    int dial(){
        long now=now();
        boolean heavy=f.type==RAILGUN || f.type==TORCHJET;
        int scale=f.type==RAILGUN?drive.railProgress():f.charge&7;
        int mark=heavy?cooling()?Math.clamp((int)((ready-now)*7+coolingTime()-1)/coolingTime(),1,7):0:
            evidenceUntil>now?trace:0;
        return (f.enabled && !f.sabotaged()?1:0) | (f.live?2:0) | (f.lit?4:0) | (f.fault() || missingFE>0?8:0) |
            scale<<4 | (drive.phase&7)<<7 | ((heavy?drive.discharging():drive.second)?1<<10:0) |
            ((int)Math.round(drive.yaw)+128)<<11 | ((int)Math.round(drive.pitch)+64)<<19 |
            ((f.type==DUMMY?drive.handShow():cooling())?1<<26:0) | mark<<27 |
            (exhausted?1<<30:0) | (locker>now?1<<31:0);
    }

    void clear(){
        if(!f.enabled)missingFE=0;
        else if(missingFE==0 && f.type!=DUMMY && !f.live && (drive.tracking() || drive.fullPower()) &&
            f.n.active && !f.n.isRemoved() && f.n.grid!=null && f.n.grid.current() && f.n.livePort() &&
            !f.sabotaged() && f.n.allocated<cost()){
            missingFE=cost();
            retryAt=f.clock()+100;
        }
        drive.clear();
        inspecting=null;
        inspectEnd=0;
    }
    void step(long time){
        if(f.guestRole==GuestRole.PASS)pass.step();
        if(inspecting!=null && time>=nextInspect){
            var p=f.level().getServer().getPlayerList().getPlayer(inspecting);
            if(time>=inspectEnd || p==null || !f.owner(p))inspecting=null;
            else{
                nextInspect=time+8;
                mark(p,false,(int)((time/8)%3));
            }
        }
        if(trace!=0){
            if(f.clock()>=evidenceUntil)wipe();
            else if(spot!=null && Math.floorMod(time+f.at.hashCode(),23)==0 &&
                safeCell(f,PracticeBench.range(f,f.at),BlockPos.containing(spot))){
                f.level().sendParticles(ParticleTypes.ASH,spot.x,spot.y,spot.z,4,.07,.07,.07,.002);
            }
        }
        if(missingFE>0){
            if(f.live && f.clock()>=retryAt && f.n.allocated>=missingFE)missingFE=0;
            return;
        }
        if(!f.live || !f.enabled || f.group==null || f.jam){
            if(drive.active())drive.clear();
            if(f.jam)discharge();
            return;
        }
        drive.step(time);
    }

    private String stock(){
        return switch(f.type){
            case LANCER -> "Заряды · "+f.charge+" / 4";
            case RATCHET -> "Пары · "+f.charge+" / 3";
            case TORCHJET -> "Огненные заряды · "+f.charge+" / "+capacity();
            case RAILGUN -> "Батарея катушек · "+railFE()+" / "+railCapacity()+" FE";
            case SQUALL -> "Воздух · без зарядов";
            default -> "Механическая пружина";
        };
    }
    String status(){
        if(!f.enabled)return "Снята";
        if(f.sabotaged())return "Обход · нет контакта";
        if(missingFE>0)return (missingFE>trackingDraw()?f.type==RAILGUN?"Заряд":"Фиксация":"Поворот")+" требует "+missingFE+
            " FE/т · "+(f.clock()<retryAt?"замер через "+((retryAt-f.clock()+19)/20)+" с":"проверь мощность линии");
        if(!f.live)return "Нет тока · проверь провод";
        if(f.jam)return "Помеха · обзор потерян";
        if(f.type==DUMMY)return drive.phase==0?"Жду сигнал":drive.second?"Холостой выстрел":"Ход пружины";
        if(!bound(PracticeBench.range(f,f.at)))return "Проверь ядро и взведи снова";
        if(f.group!=null && !practice() && !purge()){
            var desk=f.group.desk(f);
            if(desk!=null && (!desk.live || desk.jam || desk.mode==3))return "На посту нет дежурного";
        }
        if(!practice() && f.type==TORCHJET){
            if(drive.phase==1)return "Открывается клапан";
            if(drive.phase==2)return "Сопло зафиксировано";
            if(drive.phase==3)return "Идёт подача · уйди за косяк";
        }
        if(!practice() && f.type==RAILGUN){
            if(drive.phase==1)return "Накопление · "+cost()+" FE/т";
            if(drive.phase==2)return "Направляющие зафиксированы";
            if(drive.phase==3)return "Разряд";
        }
        if(drive.phase==2)return manual()?"Цель на линии · ПКМ":"Фиксация";
        if(drive.phase==1)return "Наведение";
        if(drive.phase==3 || drive.phase==4)return practice()?"Учебный ход":"Рабочий ход";
        if(!ready())return (cooling()?"Охлаждение · ":"Возврат · ")+((Math.max(ready,locker)-f.clock()+19)/20)+" с";
        if(empty())return "Сними охрану и заряди с тыла";
        if(manual())return drive.manned()?"Удерживай цель на прицеле":"Ручной пост · рычаги свободны";
        if(purge())return "Готова к продувке";
        if(practice())return "Готова · без выстрела";
        return strict()?"Жду попытку взлома":"Дежурство";
    }
    private String guide(){
        if(f.type==DUMMY)return "Макет стреляет вхолостую по сигналу датчика той же линии или новому импульсу красной пыли. Для пробы взведи пружину.";
        if(f.type==TORCHJET && !f.enabled && f.charge<capacity())
            return "ПКМ огненным зарядом по правому гнезду с тыла. Не приседай.";
        if(f.type==RAILGUN && !f.enabled)
            return "Вход снизу или с тыла · "+draw(f.type,true)+" FE/т на заряд. Боеприпасы не нужны.";
        if(practice() && f.type==RAILGUN)
            return "Поставь стойку за 5 м. Даже холостой ход разряжает катушки.";
        if(practice() && f.type==SQUALL)
            return "Поставь стойку для брони. На учении нет толчка и дым остаётся.";
        if(!practice() && f.type==TORCHJET)
            return "Струя держит проход. Вода гасит пламя. После струи клапан остывает.";
        if(!practice() && f.type==RAILGUN)
            return "Вблизи не бьёт. После щелчка ствол уже не меняет направление.";
        String hint=practice()?"Поставь стойку для брони перед установкой или запусти холостой ход. Заряды остаются в лотке.":
            monsters()?"Под огнём только враждебные мобы. Человек в проёме перекроет линию.":
            strict()?"Охрана срабатывает на того, кто сам начал взлом или повредил прибор хозяина. Уйдя из поля зрения, он срывает захват.":
            manual()?"Установкой управляет хозяин с монтажным ключом за тумбой.":
            purge()?"В «Сервисе» нажми «Продувка». Поток рассеет дым перед жалюзи и оставит людей на месте.":
            "Внутри своей базы установка предупредит чужого и даст время уйти. Гостю выдай «Белый проход». Ключ от двери не защищает от огня.";
        if(capacity()>0)hint+=" Для загрузки сними охрану и нажми зарядом на правый лоток с тыла.";
        if(cooling())hint+=" До конца охлаждения привод заблокирован.";
        return hint;
    }
    void read(CompoundTag tag,ServerPlayer p){
        if(missingFE>0){
            tag.putString("status",status());
            tag.putBoolean("warn",true);
        }
        tag.putString("stock",stock());
        tag.putInt("capacity",capacity());
        tag.putString("arc",2*arc()+"° · "+(f.type==RAILGUN?"от 5 до ":"до ")+range()+" м");
        tag.putBoolean("rear",behind(p));
        tag.putString("trace",clue());
        tag.putString("guidance",missingFE>0?"Поворот · "+trackingDraw()+" FE/т, пуск · "+draw(f.type,true)+
            " FE/т. Подключи накопитель или сними часть нагрузки.":
            manual() && f.owner(p)?drive.controls(p):guide());
    }

    boolean behind(ServerPlayer p){
        if(p==null || p.level()!=f.n.getLevel() || !f.n.inReach(p))return false;
        Vec3 eye=p.getEyePosition();
        Vec3 back=Sensors.front(f).scale(-1);
        Vec3 centre=Vec3.atCenterOf(f.at);
        if(eye.subtract(centre).dot(back)<.43)return false;
        var end=centre.add(back.scale(.36)).add(0,-.17,0);
        var hit=f.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS || hit.getBlockPos().equals(f.at) ||
            TurretHandle.reaches(f.n,p,Math.min(Rules.REACH.get(),p.blockInteractionRange()+.5));
    }
    private ControlFace.Target rear(ServerPlayer p,BlockHitResult hit){
        if(hit==null || !behind(p))return null;
        var point=hit.getLocation();
        var offset=point.subtract(f.at.getCenter());
        if(Math.abs(offset.x)>.501 || Math.abs(offset.y)>.501 || Math.abs(offset.z)>.501)return null;
        Vec3 eye=p.getEyePosition();
        Vec3 ray=point.subtract(eye);
        if(ray.lengthSqr()>Math.pow(Math.min(Rules.REACH.get(),p.blockInteractionRange()+.5),2))return null;
        var found=f.level().clip(new ClipContext(eye,point.add(ray.normalize().scale(.08)),ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE,p));
        if(found.getType()!=HitResult.Type.BLOCK || !found.getBlockPos().equals(f.at) ||
            found.getLocation().distanceToSqr(point)>.025)return null;
        return TurretHandle.pick(f.n,eye,found);
    }
    boolean terminal(ServerPlayer p,BlockHitResult hit){
        var target=rear(p,hit);
        return target!=null && target.x()<8;
    }
    boolean tray(ServerPlayer p,BlockHitResult hit){
        var target=rear(p,hit);
        return target!=null && target.x()>=8;
    }
    String feedName(){return f.type==TORCHJET?"Огненные заряды":"Заряды";}
    private ItemStack cartridge(){return f.type==TORCHJET?new ItemStack(Items.FIRE_CHARGE):Part.ROUND.stack();}
    void feed(ServerPlayer p,ItemStack held){
        if(capacity()==0 || held!=p.getMainHandItem() || held.isEmpty() ||
            !ItemStack.isSameItemSameComponents(held,cartridge()) ||
            p.isShiftKeyDown() || f.enabled || f.charge>=capacity() || !f.n.livePort() || !behind(p) ||
            !p.containerMenu.getCarried().isEmpty() || !f.owner(p) && !(f.guestRole==GuestRole.ROUNDS && f.invited(p)))return;
        int n=Math.min(held.getCount(),capacity()-f.charge);
        if(n<=0)return;
        held.consume(n,p);
        f.charge+=n;
        exhausted=false;
        locker=f.service().store.until(20);
        f.revokeOrder();
        f.n.persist();f.n.sound(RELOAD);
        if(f.type==RATCHET || f.n.series()==EquipmentSeries.DESPICABLE)WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.FED);
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        f.finish();
    }
    private boolean unload(ServerPlayer p){
        if(f.enabled || capacity()==0 || f.charge<=0 || !behind(p)){
            f.hint(p,"Сними охрану и подойди к лотку сзади");return false;
        }
        var ammo=cartridge().copyWithCount(f.charge);
        f.charge=0;exhausted=false;
        locker=f.service().store.until(20);
        f.revokeOrder();
        f.n.persist();
        f.n.sound(RELOAD);
        Fittings.give(p,ammo);
        return true;
    }
    private void cut(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(held!=p.getMainHandItem() || !f.cuttable(p,held) || !f.n.maySabotage(p))return;
        if(!terminal(p,hit)){f.hint(p,"Найди открытую клемму слева на задней панели");return;}
        if(!f.enabled || f.sabotaged()){f.hint(p,"Цепь разомкнута");return;}
        if(!f.n.interference(p,194,44,"Разрыв клеммы"))return;
        if(!f.cuttable(p,held) || !terminal(p,hit) || !Part.CUTTERS.is(held))return;
        if(f.live)SignalLine.report(f,"Разрыв клеммы");
        f.cut(p,held);
        f.toggle();
        trace(SEVERED,null);
        f.hint(p,"Клемма срезана · привод остановлен");
    }
    void use(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(!p.containerMenu.getCarried().isEmpty() || f.service()==null || !f.service().player(p) ||
            f.service().reserved(f.at) || !f.n.livePort() || !f.n.inReach(p))return;
        boolean owner=f.owner(p);
        if(!owner && Part.CUTTERS.is(held)){cut(p,held,hit);return;}
        if(!owner && SabotageMenu.tool(held)){
            if(!f.sabotage(p,held,hit))f.hint(p,"Подключи модуль к левой клемме с тыла");
            else if(p.containerMenu instanceof SabotageMenu)tamper(p,f.at);
            return;
        }
        if(PhysicalPanel.repeating(f.n,p,61))return;
        if(!f.canRead(p)){
            if(f.guestRole==GuestRole.PASS && p.getUUID().equals(f.guest) && f.guestEnd>f.clock()){
                survey(p,true);
                f.hint(p,"Белый проход только в секторе · ещё "+((f.guestEnd-f.clock()+19)/20)+" с");
            }else f.hint(p,"Пульт закрыт");
            return;
        }
        if(!owner){StationMenu.open(f,p);return;}
        if(Part.ROUND.is(held) || held.is(Items.FIRE_CHARGE)){
            if(capacity()==0){f.hint(p,stock());return;}
            var target=rear(p,hit);
            if(!ItemStack.isSameItemSameComponents(held,cartridge())){
                f.hint(p,"Нужен "+(f.type==TORCHJET?"огненный":"станочный")+" заряд без меток");return;
            }
            if(f.enabled){f.hint(p,"Сначала сними охрану");return;}
            if(f.charge>=capacity()){f.hint(p,"Лоток заполнен");return;}
            if(target==null || target.x()<8){f.hint(p,"Подай заряд в правый лоток на задней панели");return;}
            int was=f.charge;
            feed(p,held);
            f.hint(p,was==f.charge?"Заряд в основной руке · не приседай":stock());return;
        }
        if(PhysicalPanel.selector(held)){
            survey(p,false);
            f.hint(p,(missingFE==0 && f.enabled && !f.live?f.n.diagnosis():f.status())+" · "+stock()+" · "+clue());
            return;
        }
        if(held.isEmpty() && !p.isShiftKeyDown() && terminal(p,hit)){
            if(f.switchBy(p))f.hint(p,(f.enabled?f.choices()[f.mode]:"Снята")+" · "+stock());
            return;
        }
        if(Part.wrench(held))survey(p,false);
        StationMenu.open(f,p);
    }

    boolean button(ServerPlayer p,int id){
        if(!f.owner(p) || !f.n.livePort() || f.service().reserved(f.at) || !p.containerMenu.getCarried().isEmpty())return false;
        if(id==StationMenu.TEST){survey(p,false);return true;}
        if(id==StationMenu.SUPPLY)return unload(p);
        if(id==StationMenu.RESET){
            if(trace==0)return false;
            f.hint(p,clue()+" · флажок на месте");
            wipe();f.n.sound(CONTACT);return true;
        }
        if(id==StationMenu.DRIVE)return drive.operate(p);
        if(id==StationMenu.PUFF)return drive.request(p);
        if(f.enabled){f.hint(p,"Перед поворотом сними охрану");return false;}
        if(id!=StationMenu.TILT && id!=StationMenu.LEFT && id!=StationMenu.RIGHT)return false;
        if(f.guestRole==GuestRole.PASS && f.guestEnd>f.clock()){
            f.hint(p,"Сначала отзови белый проход");return false;
        }
        if(id==StationMenu.TILT)stop=(stop+1)%3;
        else{
            var side=id==StationMenu.LEFT?f.n.front().getCounterClockWise():f.n.front().getClockWise();
            var state=f.n.getBlockState().setValue(Equipment.FACING,side);
            if(!f.level().setBlock(f.at,state,Block.UPDATE_ALL))return false;
            if(f.n.grid!=null)f.n.grid.dirty();
            f.level().invalidateCapabilities(f.at);
        }
        f.revokeOrder();
        f.n.persist();
        f.n.sound(ROTOR);
        survey(p,false);
        f.hint(p,"Сектор "+(2*arc())+"° · до "+range()+" м");
        return true;
    }

    void survey(ServerPlayer p,boolean guest){
        if(!guest){
            inspecting=p.getUUID();
            long time=f.level().getGameTime();
            inspectEnd=time+68;
            nextInspect=time+8;
        }
        mark(p,guest,0);
    }
    /** A short, private section through the real envelope. Pale stakes end at
     * the first opaque shape. The centre and elevation limits alternate. */
    void mark(ServerPlayer p,boolean guest,int plane){
        if(p.level()!=f.n.getLevel() || !p.isAlive() || p.isRemoved())return;
        var b=PracticeBench.range(f,f.at);
        Vec3 from=pivot(f);
        for(int slice=-2;slice<=2;slice++){
            if(guest && Math.abs(slice)!=2)continue;
            double elev=guest || plane==0?0:plane==1?CombatRay.LOW:HIGH;
            var axis=unit(f,arc()*slice/2.,elev);
            var end=from.add(axis.scale(range()));
            var ray=f.type==TORCHJET && !guest?spray(f,b,from,end,false):scan(f,b,from,end,true,false);
            double distance=from.distanceTo(ray.at());
            double inner=guest?.65:dead()/axis.horizontalDistance();
            if(Math.abs(slice)==2 || slice==0)for(double d=inner;d<distance-.3;d+=1.46)
                Sensors.mark(f,p,from.add(axis.scale(d)));
            var dot=from.add(axis.scale(Math.max(.01,distance-.08)));
            if(ray.clear() && distance>=inner)Sensors.mark(f,p,dot);
            else if(!guest && ray.kind()==Kind.WALL)
                f.level().sendParticles(p,ParticleTypes.WAX_OFF,false,dot.x,dot.y,dot.z,2,.02,.02,.02,.006);
            else if(!guest && ray.kind()==Kind.WATER)
                f.level().sendParticles(p,ParticleTypes.SPLASH,false,dot.x,dot.y,dot.z,2,.02,.02,.02,.006);
        }
    }

    /** Only an owner's direct dismantle returns the live magazine. Breaking
     * the pedestal or its support in a raid salvages the cold metal only.
     * Always retain the absolute active-time cooldown, even on an empty kit. */
    static List<ItemStack> drops(PowerNode n,Entity actor){
        boolean own=actor instanceof ServerPlayer p && YardPractice.owns(p,n.owner());
        var kit=n.kit(false);
        n.station.combat.pack(kit,own);
        return List.of(kit);
    }
    void pack(ItemStack kit){pack(kit,true);}
    private void pack(ItemStack kit,boolean preserve){
        var t=new CompoundTag();
        if(preserve && f.charge>0)t.putInt("stock",f.charge);
        if(preserve && f.type==RAILGUN && railFE()>0)t.putInt("railFE",railFE());
        long now=now();
        if(ready>now)t.putLong("return",ready);
        if(heat>now)t.putLong("heat",heat);
        if(locker>now)t.putLong("tray",locker);
        if(!t.isEmpty())CustomData.update(DataComponents.CUSTOM_DATA,kit,data->data.put("supply",t));
    }
    void unpack(ItemStack kit){
        var data=kit.get(DataComponents.CUSTOM_DATA);
        if(data!=null)restore(data.copyTag().getCompound("supply"));
        f.enabled=false;
        f.n.persist();
    }
    private void restore(CompoundTag t){
        f.charge=Math.clamp(t.getInt("stock"),0,capacity());
        capacitor=f.type==RAILGUN?Math.clamp(t.getInt("railFE"),0,railCapacity()):0;
        ready=Math.max(0,t.getLong("return"));
        heat=Math.max(0,t.getLong("heat"));
        locker=Math.max(0,t.getLong("tray"));
    }
    void save(CompoundTag t){
        t.putInt("mountVersion",1);
        if(f.type==RAILGUN && railFE()>0)t.putInt("railFE",railFE());
        t.putInt("stops",stop);
        if(installer!=null)t.putUUID("mountBy",installer);
        if(home!=null)t.putUUID("mountAt",home);
        t.putLong("return",ready);t.putLong("heat",heat);
        t.putLong("tray",locker);
        if(exhausted)t.putBoolean("flag",true);
        if(trace!=0){
            t.putInt("scar",trace);t.putLong("scarUntil",evidenceUntil);
            if(spot!=null){t.putDouble("dx",spot.x);t.putDouble("dy",spot.y);t.putDouble("dz",spot.z);}
        }
        pass.save(t);
    }
    void load(CompoundTag t){
        restore(t);
        stop=Math.clamp(t.getInt("stops"),0,2);
        home=t.hasUUID("mountAt")?t.getUUID("mountAt"):null;
        installer=t.hasUUID("mountBy")?t.getUUID("mountBy"):null;
        exhausted=f.charge==0 && capacity()>0 && t.getBoolean("flag");
        trace=Math.clamp(t.getInt("scar"),0,5);
        evidenceUntil=t.getLong("scarUntil");
        if(trace==MISS && t.contains("dx")){
            Vec3 v=new Vec3(t.getDouble("dx"),t.getDouble("dy"),t.getDouble("dz"));
            if(v.distanceToSqr(f.at.getCenter())<Math.pow(range()+1.,2))spot=v;
        }
        pass.load(t);
        if(t.getInt("mountVersion")!=1 || installer==null || humans() && home==null ||
            t.getInt("mode")!=f.mode || !Objects.equals(f.n.owner(),installer))f.enabled=false;
        // Never reconstruct a target, a hand on a trigger, a pending puff,
        // a partly fired pair or a flight from disk.
        drive.clear();
    }
}
