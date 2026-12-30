package frostbases;

import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import frostbases.api.ShelterEvents.Hazard;
import static frostbases.PowerType.*;
import static frostbases.TrapGeometry.*;
import static frostbases.EquipmentSeries.Signal.*;

/** One replaceable, normally safe assembly on the existing security line.
 * A contact requests a stroke. It never certifies a target, stores a route or
 * grants a licence for a later stroke. No extra block ticker or chunk tickets. */
final class Ambush {
    static final int MAGAZINE=TrapGeometry.PAINT_CAPACITY;
    private static final ResourceKey<DamageType> TEETH=ResourceKey.create(Registries.DAMAGE_TYPE,FrostBases.key("teeth"));
    private static final int LINE=1, REDSTONE=2;
    private static final Map<ServerPlayer,Long> PRICKED=new WeakHashMap<>();
    // Both ends of a vestibule may drop on the same wired pulse. A row of
    // independent gates must not imprison a visitor again on every step.
    private record Split(UUID home,int channel,long when,long until){}
    private static final Map<ServerPlayer,Split> SPLIT=new WeakHashMap<>();
    static void freshRun(ServerPlayer p){PRICKED.remove(p);SPLIT.remove(p);}
    private final Station f;
    private final PowerType type;
    private UUID site;
    private WeakReference<ServerPlayer> cause;
    private long ready, expiry, lastTick=Long.MIN_VALUE, gripAt, gripLast, nextPull;
    private int phase=REST, descent;
    long motion;
    private BlockPos pair;
    private UUID grip;
    private int dye=DyeColor.BLUE.getId();
    private boolean latched=true,localHeld,heldSignal,badBase;
    private long nextInspection;
    // One result per physical stroke. A pre-trigger alone is never a hit.
    private boolean resolved;
    private double approach;
    private void outcome(ServerPlayer p,WorkshopBeat.Moment result){
        if(resolved || !valid(p))return;
        resolved=true;
        // A board in the private street follows the real outcome,
        // including the plain series and silent/covered mechanisms.
        PracticeBench.scored(f,p,switch(result){
            case PUSHED->PracticeBench.Result.PUSHED;
            case FALLEN->PracticeBench.Result.FALLEN;
            case PAINTED->PracticeBench.Result.PAINTED;
            case SHUT_IN->PracticeBench.Result.CLOSED;
            case STRUCK->PracticeBench.Result.HURT;
            default->PracticeBench.Result.MISSED;
        });
        WorkshopBeat.tell(f.n,p,result);
    }
    private void missed(){
        if(!resolved && cause!=null)outcome(cause.get(),WorkshopBeat.Moment.MISSED);
    }
    private double side(ServerPlayer p){
        return p.position().subtract(f.at.getCenter()).dot(Sensors.front(f));
    }
    private final Set<UUID> grazed=new HashSet<>();
    private WallCover swatch=WallCover.FALLBACK;
    private String issue="";
    private long issueUntil;
    Ambush(Station station){
        f=station;type=station.type;f.enabled=false;
    }
    static int draw(PowerType type,boolean busy){
        if(!busy)return 1;
        return switch(type){case DROP_FLOOR->3;case PAINT_JET->2;case SHOVE,CUT_GATE->6;default->4;};
    }
    int cost(){return draw(type,phase==WIND_UP || phase==STRIKE || phase==DOWN);}
    static String[] choices(PowerType type){
        String local=switch(type){
            case DROP_FLOOR->"Шаг по полу";case SHOVE->"У плиты";
            case CUT_GATE->"У прохода";case PAINT_JET->"У сопла";default->"На пороге";
        };
        return new String[]{local,"По тревоге","Редстоун"};
    }
    private long now(){return f.level().getGameTime();}
    private Base home(){return PracticeBench.range(f,f.at);}
    private boolean bound(){
        Base b=home();
        if(b==null || !b.id().equals(site) || b.detached() || !b.owner().equals(f.n.owner()) || !f.service().online(b) ||
            !f.enabled || !f.live || f.jam || f.group==null || !f.n.active || !f.n.livePort() || f.n.grid==null ||
            !f.n.grid.current() || f.service().reserved(f.at))return false;
        Station desk=f.group.desk(f);
        return desk==null || desk.live && !desk.jam && desk.mode!=3;
    }
    private boolean valid(ServerPlayer p){
        return p!=null && p.level()==f.level() && !p.isRemoved() && p.isAlive() &&
            CombatSafety.trap(f,home(),p) && !Sensors.trusted(f,p);
    }
    private boolean readyFor(ServerPlayer p){
        if(!valid(p))return false;
        if(type==PAINT_JET)return DyeTrail.canMark(p);
        // A slow effect must not silently disarm a floor, gate or paint
        // nozzle. Give each physical effect its own short repeat guard.
        return switch(type){
            case CUT_GATE->{
                var old=SPLIT.get(p);
                yield old==null || old.until<=f.clock() || (f.clock()-old.when<=2 &&
                    old.channel==f.channel && Objects.equals(old.home,site));
            }
            case SHOVE->!CombatSafety.settling(f,p);
            case TINES->PRICKED.getOrDefault(p,0L)<=f.clock();
            default->true;
        };
    }
    private boolean stillHere(){
        var p=cause==null?null:cause.get();
        return bound() && valid(p) && f.at.closerToCenterThan(p.position(),8);
    }
    private boolean foundation(){
        if(type==DROP_FLOOR){
            var below=f.at.below();
            return f.here(below) && !f.level().isOutsideBuildHeight(below) &&
                f.level().getBlockState(below).getCollisionShape(f.level(),below).isEmpty();
        }
        if(type==CUT_GATE || type==TINES)return Combat.support(f.level(),f.at);
        if(type==SHOVE || type==PAINT_JET)return PowerBlock.cameraMount(f.level(),f.at,f.n.front())!=null;
        return true;
    }
    private String obstacle(){
        return switch(type){
            case DROP_FLOOR->"Под створками сплошной пол. Освободи место снизу.";
            case CUT_GATE->"Стойкам нужен прочный пол или кабель.";
            case TINES->"Уложи порог на пол или кабель.";
            default->"Закрепи корпус на стене, полу или потолке.";
        };
    }
    boolean arm(ServerPlayer p){
        if(!f.owner(p) || phase!=REST)return false;
        if(!foundation()){f.hint(p,obstacle());return false;}
        var b=home();
        if(b==null || b.detached() || !p.getUUID().equals(b.owner()) ||
                type==CUT_GATE && !b.contains(f.at.above())){
            f.hint(p,"Закрепи прибор внутри своего зарегистрированного убежища.");return false;
        }
        if(type==PAINT_JET && f.charge==0){f.hint(p,"Сначала заправь форсунку красителем.");return false;}
        site=b.id();latched=true;localHeld=false;heldSignal=false;badBase=false;issueUntil=0;
        return true;
    }
    void placed(ServerPlayer p){
        if(type==DROP_FLOOR){
            var sample=WallCover.nearby(f.n);
            if(sample!=null)skin(sample.lower());
        }
        if(!foundation()){f.hint(p,obstacle());return;}
        f.hint(p,type==PAINT_JET?"Поднеси краситель к соплу. Для взвода открой панель пустой рукой.":
                type==DROP_FLOOR?"ПКМ материалом сменит настил. Пустая рука откроет защёлку взвода.":
                "Снято с охраны. ПКМ откроет панель, монтажный ключ повернёт прибор.");
    }
    private void skin(BlockState next){
        swatch=new WallCover(next,next);
        f.n.persist();
        var state=f.n.getBlockState();f.level().sendBlockUpdated(f.at,state,state,Block.UPDATE_CLIENTS);
    }
    private void turn(ServerPlayer p){
        if(f.enabled || phase!=REST){f.hint(p,"Сначала сними с охраны и дождись возврата.");return;}
        var state=f.n.getBlockState();
        var next=state.setValue(Equipment.FACING,f.n.front().getClockWise());
        var w=f.level();
        if((type==SHOVE || type==PAINT_JET) && PowerBlock.cameraMount(w,f.at,next.getValue(Equipment.FACING))==null){
            f.hint(p,obstacle());return;
        }
        if(type==CUT_GATE && !w.setBlock(f.at.above(),PowerFoot.part(next,1),Block.UPDATE_CLIENTS))return;
        if(!w.setBlock(f.at,next,Block.UPDATE_ALL)){
            if(type==CUT_GATE)w.setBlock(f.at.above(),PowerFoot.part(state,1),Block.UPDATE_CLIENTS);
            return;
        }
        if(f.n.grid!=null)f.n.grid.dirty();
        f.n.sound(CONTACT);f.n.persist();survey(p);
    }
    boolean unload(ServerPlayer p){
        if(type!=PAINT_JET || f.enabled || !f.owner(p) || f.charge<=0 || phase!=REST)return false;
        int n=f.charge;f.charge=0;f.n.persist();
        Fittings.give(p,new ItemStack(DyeItem.byColor(DyeColor.byId(dye)),n));f.n.sound(RELOAD);return true;
    }
    private void fill(ServerPlayer p,ItemStack held,DyeItem ink){
        if(f.enabled || phase!=REST){f.hint(p,"Перед заправкой сними с охраны.");return;}
        if(!held.getComponentsPatch().isEmpty()){f.hint(p,"Нужен обычный краситель без меток.");return;}
        if(f.charge>0 && ink.getDyeColor().getId()!=dye){f.hint(p,"Сначала забери прежнюю краску на панели.");return;}
        int count=Math.min(held.getCount(),MAGAZINE-f.charge);
        if(count>0){
            dye=ink.getDyeColor().getId();held.consume(count,p);f.charge+=count;
            f.n.persist();f.n.sound(RELOAD);
        }
        f.hint(p,stock());
    }
    private static final String[] PIGMENT={"Белая","Оранжевая","Пурпурная","Голубая","Жёлтая","Лаймовая","Розовая","Серая",
            "Светло-серая","Бирюзовая","Фиолетовая","Синяя","Коричневая","Зелёная","Красная","Чёрная"};
    String stock(){return f.charge<=0?"Без краски":PIGMENT[dye]+" краска · "+f.charge+" / "+MAGAZINE;}
    void use(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(f.service()==null || !f.service().player(p) || f.service().paused() || !f.n.inReach(p) ||
            f.service().reserved(f.at) || !p.containerMenu.getCarried().isEmpty())return;
        if(held.isEmpty() && type==CUT_GATE && (phase==WIND_UP || phase==STRIKE || phase==DOWN)){
            release(p);return;
        }
        if(held.isEmpty() && type==DROP_FLOOR && p.getEyeY()<f.at.getY()+.8){below(p);return;}
        if(!f.owner(p)){
            if(f.canRead(p))StationMenu.open(f,p);
            else if(type==CUT_GATE)f.hint(p,"Если прутья пошли вниз, удерживай ПКМ пустой рукой.");
            return;
        }
        if(held.getItem() instanceof DyeItem ink && type==PAINT_JET){fill(p,held,ink);return;}
        if(Part.wrench(held) && !p.isShiftKeyDown()){
            if(!PhysicalPanel.repeating(f.n,p,92))turn(p);return;
        }
        if(type==DROP_FLOOR && !p.isShiftKeyDown() && WallCover.material(held)!=null){
            if(f.enabled || phase!=REST){f.hint(p,"Перед сменой настила сними с охраны.");return;}
            skin(WallCover.material(held));f.n.sound(CONTACT);return;
        }
        if(PhysicalPanel.selector(held) && !p.isShiftKeyDown()){survey(p);return;}
        if(held.has(DataComponents.CUSTOM_NAME) && held.is(Items.NAME_TAG)){
            f.rename(held.getHoverName().getString());return;
        }
        StationMenu.open(f,p);
    }
    String status(){
        if(!foundation())return obstacle();
        if(issueUntil>now())return issue;
        if(phase==WIND_UP)return type==SHOVE?"В цилиндре растёт давление. Отойди.":"Защёлка отпущена. Отойди.";
        if(phase==WAIT)return "Створка ждёт свободного проёма.";
        if(phase==RETURN || phase==BOUNCE)return "Возврат пружины";
        if(phase==DOWN)return "Подъём через "+Math.max(1,(expiry-now()+19)/20)+" с · скоба снизу";
        if(phase==STRIKE)return type==DROP_FLOOR?"Настил открыт":"Рабочий ход";
        if(!f.enabled)return "Предохранитель закрыт";
        if(type==PAINT_JET && f.charge<=0)return "Краситель закончился";
        if(!f.live)return "Нет питания";
        if(!bound())return "Охрана приостановлена";
        if(ready>f.clock())return "К взводу через "+((ready-f.clock()+19)/20)+" с";
        if(latched)return f.mode!=0?"Сними сигнал и освободи проход":switch(type){
            case PAINT_JET->"Для взвода отойди от сопла";
            case DROP_FLOOR->"Сойди со створок для взвода";
            case CUT_GATE->"Для взвода отойди от стоек";
            case SHOVE->"Отойди от плиты для взвода";
            default->"Для взвода сойди с порога";
        };
        if(f.mode==LINE && SignalLine.count(f,true)==0 && f.group.desk(f)==null)return "На линии нет датчика";
        return f.mode==0?"Жду шаг":f.mode==LINE?"Жду тревогу":"Жду импульс";
    }
    void read(CompoundTag tag){
        tag.putString("trap",status());
        tag.putInt("phase",phase);
        tag.putInt("driveCost",draw(type,true));
        tag.putString("exit",switch(f.n.front()){
            case NORTH->"на север";case SOUTH->"на юг";case WEST->"на запад";default->"на восток";
        });
        tag.putBoolean("pair",type==DROP_FLOOR && mate()!=null);
        tag.putBoolean("foundation",foundation());
        if(type==CUT_GATE){
            tag.putInt("holdSeconds",Rules.GRATE_HOLD.get());
            tag.putInt("pullTicks",Rules.GRATE_LIFT.get());
        }
        if(type==PAINT_JET){
            tag.putInt("printLife",Rules.INK_LIFE.get());
            tag.putInt("soleSeconds",Rules.INK_WET.get());
            tag.putInt("steps",Rules.INK_STEPS.get());
        }
        if(type==PAINT_JET){tag.putString("stock",stock());tag.putInt("capacity",MAGAZINE);}
    }
    void survey(ServerPlayer p){
        var bounds=region(type==CUT_GATE?1:0);
        for(int i=0;i<4;i++){
            double y=bounds.minY+.12;
            for(int j=0;j<=8;j++){
                double q=j/8.;
                double x=i==0 || i==2 ? bounds.minX+(bounds.maxX-bounds.minX)*q:i==1?bounds.maxX:bounds.minX;
                double z=i==1 || i==3 ? bounds.minZ+(bounds.maxZ-bounds.minZ)*q:i==0?bounds.minZ:bounds.maxZ;
                f.level().sendParticles(p,net.minecraft.core.particles.ParticleTypes.END_ROD,false,x,y,z,1,0,0,0,0);
            }
        }
        f.hint(p,status()+" · "+f.choices()[f.mode]+" · "+f.line());
    }

    // The local contact and the stroke occupy different volumes. Stepping
    // out after the click can leave a perfectly ordinary, paid miss.
    private AABB oriented(double across,double bottom,double top,double start,double end){
        var a=Vec3.atBottomCenterOf(f.at);
        var u=Sensors.front(f);
        var v=Vec3.atLowerCornerOf(f.n.front().getClockWise().getNormal());
        return new AABB(a.add(u.scale(start)).add(v.scale(-across)).add(0,bottom,0),
                a.add(u.scale(end)).add(v.scale(across)).add(0,top,0));
    }
    // Only the mechanism's geometry survives a tick. The orientation may
    // change in place. Never cache occupants, access or line of sight.
    private Direction facing;
    private AABB contactArea,strikeArea,safetyArea,shaftArea;
    private void measure(){
        var front=f.n.front();
        if(facing==front)return;
        strikeArea=area(0);
        contactArea=type==DROP_FLOOR?strikeArea:area(1);
        safetyArea=type==DROP_FLOOR?strikeArea.expandTowards(0,.61,0):
            type==CUT_GATE?oriented(.49,0,1.98,-1.05,1.05):strikeArea;
        if(type==DROP_FLOOR)shaftArea=oriented(.49,.003,1.001,-.496,.496);
        facing=front;
    }
    private AABB region(int contact){measure();return contact==1?contactArea:strikeArea;}
    private AABB safety(){measure();return safetyArea;}
    private AABB area(int contact){
        return switch(type){
            case DROP_FLOOR -> oriented(.495,.82,1.08,-.495,.495);
            case TINES -> oriented(.423,0,contact==1?.17:.393,contact==1?-.42:-.17,contact==1?.42:.17);
            case CUT_GATE -> oriented(.49,0,1.98,contact==1?-4.65:-.196,contact==1?4.65:.196);
            case PAINT_JET -> oriented(contact==1?.22:.06,.125,.256,.502,3.54);
            default -> oriented(contact==1?.51:.47,.13,.98,.501,contact==1?1.65:1.55);
        };
    }
    private AABB shaft(){measure();return shaftArea;}
    private static boolean standing(LivingEntity p){return p.isAlive() && !p.isRemoved() && !p.isSpectator();}
    private boolean occupied(AABB volume){
        return !f.level().getEntitiesOfClass(LivingEntity.class,volume,Ambush::standing).isEmpty();
    }
    private boolean visible(ServerPlayer p){
        if(type!=SHOVE && type!=PAINT_JET && type!=CUT_GATE)return true;
        Vec3 mouth=Vec3.atBottomCenterOf(f.at).add(0,type==PAINT_JET?.185:.56,0)
                .add(Sensors.front(f).scale(type==CUT_GATE?0:.505));
        var b=p.getBoundingBox();
        var end=new Vec3(Math.clamp(mouth.x,b.minX,b.maxX),Math.clamp(mouth.y,b.minY,b.maxY),
                Math.clamp(mouth.z,b.minZ,b.maxZ));
        return mouth.distanceToSqr(end)<.0025 || Sensors.open(f,mouth,end);
    }
    private static boolean inside(ServerPlayer p,AABB area){
        return p.getBoundingBox().intersects(area) && standing(p);
    }
    private List<ServerPlayer> players(AABB area){
        // Snapshot real victims before invoking hooks that can move or
        // remove them. Most armed mechanisms have no one in their lane.
        ArrayList<ServerPlayer> result=null;
        for(var p:f.level().players())if(inside(p,area)){
            if(result==null)result=new ArrayList<>(2);
            result.add(p);
        }
        return result==null?List.of():result;
    }
    private ArrayList<ServerPlayer> contact(ArrayList<ServerPlayer> result){
        var area=region(1);
        for(var p:f.level().players()){
            if(!inside(p,area))continue;
            if(type==DROP_FLOOR && (!p.onGround() || Math.abs(p.getY()-area.minY-.18)>.08))continue;
            if(!visible(p))continue;
            if(result==null)result=new ArrayList<>(1);
            if(!result.contains(p))result.add(p);
        }
        return result;
    }
    private boolean safeNow(){
        if(type==DROP_FLOOR && !foundation())return false;
        // A bystander on the very edge still loses support. Include feet,
        // low jump arcs and people descending from above. Ignore only ghosts.
        AABB volume=safety();
        for(var p:f.level().players())
            if(inside(p,volume) && !readyFor(p) && (type==DROP_FLOOR || type==CUT_GATE || visible(p)))return false;
        return true;
    }
    private Ambush other(BlockPos at){
        if(at==null || !f.here(at) || !(f.level().getBlockEntity(at) instanceof PowerNode node) ||
                node.type()!=DROP_FLOOR || node.isRemoved() || node.front()!=f.n.front())return null;
        var s=node.station;
        return s!=null && s.channel==f.channel && s.mode==f.mode && Objects.equals(s.n.owner(),f.n.owner())?s.trap:null;
    }
    // A unique neighbour on the same wired line makes a two-leaf span.
    // Longer strips are separate mechanisms unless deliberately split by channel.
    private Ambush neighbour(){
        Ambush found=null;
        for(var d:Direction.Plane.HORIZONTAL){
            var t=other(f.at.relative(d));
            if(t==null || !t.f.enabled || !f.linked(t.f))continue;
            if(found!=null)return null;
            found=t;
        }
        return found;
    }
    private Ambush mate(){
        if(type!=DROP_FLOOR)return null;
        var m=neighbour();
        return m!=null && m.neighbour()==this?m:null;
    }
    private boolean synced(Ambush m){
        return m!=null && f.at.equals(m.pair) && m.f.at.equals(pair) && m.phase==phase;
    }
    private void state(int next){
        if(phase==next)return;
        phase=next;motion=now();f.lit=next==WIND_UP || next==STRIKE || next==DOWN;
        f.n.persist();f.finish();
    }
    private void note(String reason){
        issue=reason;issueUntil=now()+42;
    }
    private void warning(Ambush m,ServerPlayer target){
        expiry=now()+lead(type);
        ready=f.service().store.until(type==CUT_GATE?218:type==SHOVE?136:112);
        cause=new WeakReference<>(target);
        resolved=false;approach=side(target);
        pair=m==null?null:m.f.at;
        grip=null;grazed.clear();issueUntil=0;latched=true;
        state(WIND_UP);
    }
    private void attempt(Ambush m){
        var feet=contact(null);
        if(m!=null)feet=m.contact(feet);
        boolean signal=switch(f.mode){
            case LINE->SignalLine.request(f) || (m!=null && SignalLine.request(m.f));
            case REDSTONE->f.input() || (m!=null && m.f.input());
            default->false;
        };
        boolean occupied=feet!=null;
        // A beam may be up the hall. A live external request arms the
        // contact until the first eligible crossing, not just for a tick.
        boolean edge=f.mode==0?occupied && !localHeld:signal && (!heldSignal || !localHeld);
        localHeld=occupied;heldSignal=signal;
        if(!signal && !occupied)latched=false;
        if(m!=null){
            if(!signal && !occupied)m.latched=false;
            m.localHeld=occupied;m.heldSignal=signal;
            if(m.latched || m.ready>m.f.clock() || m.phase!=REST || !m.bound())return;
        }
        if(!edge || !occupied || latched || ready>f.clock() || type==PAINT_JET && f.charge==0)return;
        ServerPlayer who=null;
        for(var foot:feet)if(readyFor(foot)){who=foot;break;}
        latched=true;
        if(who==null || !safeNow() || m!=null && !m.safeNow())return;
        warning(m,who);if(m!=null)m.warning(this,who);
        f.n.sound(switch(type){
            case SHOVE->TRAP_COMPRESS;case CUT_GATE->TRAP_GATE_WARN;case PAINT_JET->CONTACT;
            default->TRAP_CATCH;
        });
    }
    /** The lower edge is a manual release for a trapped person. Pulling it
     * only opens an empty hatch. It cannot be used to drop somebody else. */
    private void below(ServerPlayer p){
        if(!f.n.editableFootprint() || !p.mayBuild() || f.n.isRemoved() || RaidPolicy.frozen(f.level(),f.at))return;
        if(phase==STRIKE || phase==WAIT){
            expiry=Math.max(expiry,now()+55);
            var mate=other(pair);if(synced(mate))mate.expiry=expiry;
            f.hint(p,"Створки удержаны. Поднимайся.");return;
        }
        if(phase!=REST || !foundation())return;
        if(occupied(region(0).expandTowards(0,1.2,0))){f.hint(p,"На настиле кто-то стоит.");return;}
        expiry=now()+63;latched=true;pair=null;cause=null;resolved=true;
        ready=f.service().store.until(112);state(STRIKE);f.n.sound(TRAP_FLOOR);
        f.hint(p,"Настил открыт снизу. Поднимайся.");
    }
    private void release(ServerPlayer p){
        if(f.owner(p)){
            if(phase==DOWN)rewind();else bounce();
            f.hint(p,"Скоба поднята.");return;
        }
        if(phase!=DOWN){f.hint(p,"Отойди от прутьев. Затем тяни скобу пустой рукой.");return;}
        long time=now();
        if(!p.getUUID().equals(grip) || time-gripLast>6){
            grip=p.getUUID();gripAt=time;nextPull=time;
        }
        if(gripLast==time)return;
        gripLast=time;
        int required=Rules.GRATE_LIFT.get();
        if(time-gripAt>=required){
            rewind();f.n.sound(GRATE_FREE);PracticeBench.scored(f,p,PracticeBench.Result.LIFTED);
            f.hint(p,"Проход свободен.");return;
        }
        if(time>=nextPull){nextPull=time+13;f.n.sound(GRATE_PULL);}
        int filled=Math.clamp((time-gripAt)*8/required,0,7);
        f.hint(p,"Тяни скобу пустой рукой  "+"▰".repeat(filled)+"▱".repeat(8-filled));
    }
    private void reset(){
        cause=null;pair=null;grip=null;grazed.clear();latched=true;
        localHeld=false;heldSignal=false;state(REST);
    }
    private boolean hole(){return type==DROP_FLOOR && (phase==STRIKE || phase==WAIT || phase==RETURN);}
    private void rewind(){
        if(phase==RETURN || phase==REST)return;
        cause=null;grip=null;
        if(hole() && occupied(shaft())){state(WAIT);return;}
        expiry=now()+reverse(type);state(RETURN);
        if(type==PAINT_JET)return;
        if(type==DROP_FLOOR && pair!=null && f.at.compareTo(pair)>0)return;
        f.n.sound(type==CUT_GATE?TRAP_WINCH:type==DROP_FLOOR?TRAP_LIFT:TRAP_RETRACT);
    }
    private void bounce(){
        descent=phase==STRIKE?Math.clamp(now()-motion,0,travel(CUT_GATE)):0;
        note("Проём занят. Скоба поднята.");
        cause=null;grip=null;expiry=now()+6;state(BOUNCE);f.n.sound(TRAP_WINCH);
    }
    private void transfer(){
        // A single knock can affect several trespassers, never a protected
        // neighbour. Vetoes run before the first support/pressure change.
        Ambush m=other(pair);
        if(pair!=null && (!synced(m) || !m.stillHere() || !f.linked(m.f) || !m.safeNow()) ||
                !stillHere() || !foundation() || !safeNow()){
            if(synced(m))m.reset();
            reset();return;
        }
        switch(type){
            case DROP_FLOOR->{
                var victims=new LinkedHashSet<>(players(safety()));
                if(m!=null)victims.addAll(m.players(m.safety()));
                var ops=new ArrayList<CombatSafety.Operation>();
                boolean go=true;
                for(var p:victims){
                    var op=new CombatSafety.Operation(f,home(),p,Hazard.DROP_FLOOR);
                    if(!op.start()){go=false;break;}ops.add(op);
                }
                if(!go || !stillHere() || !safeNow() || m!=null && (!m.stillHere() || !m.safeNow() || !f.linked(m.f))){
                    for(var op:ops)op.finish(false);
                    if(m!=null)m.reset();reset();return;
                }
                expiry=now()+84;
                state(STRIKE);
                if(m!=null){m.expiry=expiry;m.state(STRIKE);}
                f.n.sound(TRAP_FLOOR);
                for(var op:ops)op.finish(true);
            }
            case CUT_GATE->{
                if(occupied(region(0))){bounce();return;}
                expiry=now()+travel(type);state(STRIKE);f.n.sound(TRAP_GATE);
            }
            case SHOVE->{
                expiry=now()+travel(type)+4;state(STRIKE);f.n.sound(TRAP_RAM);
            }
            case TINES->{
                expiry=now()+25;state(STRIKE);f.n.sound(TRAP_SPIKES);
            }
            case PAINT_JET->{
                if(f.charge<=0){reset();return;}
                f.charge--;f.n.persist();expiry=now()+4;state(STRIKE);
                f.n.sound(TRAP_PAINT);if(spray())expiry=now()+1;
            }
            default->throw new IllegalStateException();
        }
    }

    private void shove(){
        var v=Sensors.front(f);
        for(var p:players(region(0))){
            if(!visible(p) || !readyFor(p))continue;
            var op=new CombatSafety.Operation(f,home(),p,Hazard.SHOVE);
            if(!op.start())continue;
            boolean deliver=bound() && readyFor(p) && safeNow() && visible(p) && region(0).intersects(p.getBoundingBox());
            if(deliver){
                double resistance=Math.clamp(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),0,1);
                var velocity=p.getDeltaMovement();
                // A shield has to face the ram and already be raised. Crouching
                // alone is no immunity. All displacement uses vanilla collision.
                boolean brace=p.isBlocking() && p.getLookAngle().dot(v)<-.38;
                double power=Rules.RAM_FORCE.get()/100.*(brace?(p.isShiftKeyDown()?.12:.46):1);
                double impulse=Math.max(0,power-Math.max(0,velocity.dot(v)))*(1-resistance);
                if(impulse>0){
                    p.push(v.x*impulse,p.onGround() && !brace?.065*(1-resistance):0,v.z*impulse);
                    p.hurtMarked=true;
                    f.n.sound(brace?SHIELD:RAM_HIT);
                    if(!brace && impulse>.08)outcome(p,WorkshopBeat.Moment.PUSHED);
                    else{
                        if(brace)PracticeBench.scored(f,p,PracticeBench.Result.BRACED);
                        resolved=true;
                    }
                    CombatSafety.displaced(f,p);
                }else deliver=false;
            }
            op.finish(deliver);
        }
    }
    private void prick(){
        for(var p:players(region(0))){
            if(!readyFor(p) || grazed.contains(p.getUUID()))continue;
            var op=new CombatSafety.Operation(f,home(),p,Hazard.TINES);
            if(!op.start())continue;
            boolean dealt=false;
            if(phase==STRIKE && bound() && region(0).intersects(p.getBoundingBox()) && readyFor(p)){
                grazed.add(p.getUUID());
                var kind=f.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TEETH);
                dealt=p.hurt(new DamageSource(kind),(float)Rules.TINE_DAMAGE.get());
                if(dealt){
                    PRICKED.put(p,f.service().store.until(30));
                    outcome(p,WorkshopBeat.Moment.STRUCK);
                }
            }
            op.finish(dealt);
        }
    }
    private void lower(){
        if(!stillHere() || !safeNow() || occupied(region(0))){bounce();return;}
        var p=cause.get();
        var op=new CombatSafety.Operation(f,home(),p,Hazard.CUT_GATE);
        if(!op.start()){bounce();return;}
        if(!stillHere() || !safeNow() || occupied(region(0))){op.finish(false);bounce();return;}
        int hold=Rules.GRATE_HOLD.get()*20;
        expiry=now()+hold;
        ready=f.service().store.until(hold+65);
        var first=SPLIT.get(p);
        var seal=new Split(site,f.channel,f.clock(),f.service().store.until(hold+42));
        for(var visitor:players(region(1)))if(valid(visitor) && visible(visitor))SPLIT.put(visitor,seal);
        SPLIT.put(p,seal);
        if(first==null || first.until<=f.clock())
            f.hint(p,"Решётка закрыта на "+(hold/20)+" с. Удерживай ПКМ пустой рукой на прутьях.");
        state(DOWN);f.n.sound(TRAP_GATE_STOP);op.finish(true);
        // Same side of the grille as at the trigger, still in its approach.
        // The second gate in an airlock may have an entirely different result.
        if(approach*side(p)>0 && region(1).intersects(p.getBoundingBox()) && visible(p))
            outcome(p,WorkshopBeat.Moment.SHUT_IN);
        else if(first==null || first.until<=f.clock())missed();
    }
    private boolean spray(){
        var vector=Sensors.front(f);
        var tip=Vec3.atBottomCenterOf(f.at).add(0,.19,0).add(vector.scale(.506));
        // The beam is axis aligned. Keep the original sixteenth-block
        // end point but check the claim and reservation once per cell.
        var site=home();
        var cursor=new BlockPos.MutableBlockPos();
        long last=Long.MIN_VALUE;
        int length=0;
        for(int i=1;i<=48;i++){
            cursor.set(tip.x+vector.x*i/16.,tip.y+vector.y*i/16.,tip.z+vector.z*i/16.);
            if(last!=cursor.asLong()){
                var cell=cursor.immutable();
                if(!f.here(cell) || f.service().reserved(cell) || PracticeBench.range(f,cell)!=site)break;
                last=cursor.asLong();
            }
            length=i;
        }
        Vec3 end=tip.add(vector.scale(length/16.));
        var hit=f.level().clip(new net.minecraft.world.level.ClipContext(tip,end,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.ANY,
            net.minecraft.world.phys.shapes.CollisionContext.empty()));
        Vec3 point=hit.getLocation();
        ServerPlayer victim=null;
        for(var p:players(region(0))){
            var box=p.getBoundingBox();
            var crossing=box.contains(tip)?tip:box.clip(tip,point).orElse(null);
            if(crossing==null)continue;
            point=crossing;victim=p;
        }
        boolean marked=false;
        if(victim!=null && readyFor(victim)){
            var op=new CombatSafety.Operation(f,home(),victim,Hazard.PAINT_JET);
            if(op.start()){
                marked=bound() && readyFor(victim) && victim.getBoundingBox().inflate(.005).contains(point) &&
                    visible(victim) && DyeTrail.mark(victim,dye,f.n.series());
                if(marked)outcome(victim,WorkshopBeat.Moment.PAINTED);
                op.finish(marked);
            }
        }
        boolean splash=marked || hit.getType()==HitResult.Type.BLOCK && victim==null && now()==motion;
        DyeTrail.splash(f.level(),tip,point,dye,splash);
        if(splash)DeviceSound.splat(f,point);
        return victim!=null;
    }
    // A gate has a spring return. A floor that has lost power waits below a
    // climber and uses scheduled ticks even when disconnected from the grid.
    private void schedule(){
        if(!f.n.isRemoved() && f.level().hasChunkAt(f.at))f.level().scheduleTick(f.at,f.n.getBlockState().getBlock(),4);
    }
    void spring(){
        if(hole())advanceFloor(now());
    }
    private void advanceFloor(long time){
        var m=other(pair);
        if(!synced(m)){pair=null;m=null;}
        if(m!=null && f.at.compareTo(pair)>0){schedule();return;}
        if(phase==STRIKE && !resolved && cause!=null){
            // Opening is not falling. Test the original visitor's actual feet
            // under the paired leaves for a few ticks. No scanning the floor.
            var p=cause.get();
            if(p==null || !valid(p))resolved=true;
            else if(p.getY()<f.at.getY()+.89 && p.getY()>f.at.getY()-1.36 &&
                    (shaft().expandTowards(0,-1.4,0).contains(p.position()) ||
                     m!=null && m.shaft().expandTowards(0,-1.4,0).contains(p.position()))){
                outcome(p,WorkshopBeat.Moment.FALLEN);
            }else if(time-motion>=11)missed();
        }
        if(phase!=RETURN && time<expiry && phase!=WAIT){schedule();return;}
        if(occupied(shaft()) || m!=null && m.occupied(m.shaft())){
            if(phase==RETURN || phase==STRIKE){
                state(WAIT);if(m!=null)m.state(WAIT);
            }
        }else if(phase!=RETURN){
            rewind();if(m!=null)m.rewind();
        }else if(time>=expiry){
            reset();if(m!=null)m.reset();return;
        }
        schedule();
    }
    void tick(long time){
        if(hole()){advanceFloor(now());return;}
        if(!f.live || f.jam || !f.enabled || f.group==null || !f.n.active){
            if(phase!=REST)stop();return;
        }
        if(phase==RETURN || phase==BOUNCE){
            if(now()>=expiry)reset();return;
        }
        if(phase!=REST && (lastTick!=now()-1 && motion!=now() || !bound())){stop();return;}
        lastTick=now();
        if(phase==REST){
            if(now()<nextInspection)return;
            if(!bound()){latched=true;nextInspection=now()+5;return;}
            if(badBase || Math.floorMod(now()+f.at.hashCode(),10)==0){
                badBase=!foundation();
                if(badBase){latched=true;nextInspection=now()+8;return;}
            }
            var m=mate();
            if(m==null || f.at.compareTo(m.f.at)<0)attempt(m);
            return;
        }
        if(phase==WIND_UP){
            var m=other(pair);
            if(!stillHere() || pair!=null && (!synced(m) || !m.stillHere() || !f.linked(m.f))){
                if(synced(m))m.reset();reset();return;
            }
            if(now()>=expiry && (m==null || f.at.compareTo(m.f.at)<0))transfer();
            return;
        }
        if(phase==DOWN){
            // Walking away does not release a latched grille. Revoking power,
            // service mode and offline protection are still checked above.
            if(now()>=expiry || !foundation() || cause==null || !valid(cause.get()))rewind();
            return;
        }
        if(phase==STRIKE){
            if(type==CUT_GATE){
                if(!stillHere() || occupied(region(0)) || !safeNow()){bounce();return;}
                if(now()>=expiry)lower();
                return;
            }
            if(now()>=expiry){if(stillHere())missed();rewind();return;}
            if(type==SHOVE && now()>=motion+travel(type)){
                if(!stillHere() || !foundation()){rewind();return;}
                if(safeNow())shove();
                return;
            }
            if(type==PAINT_JET){
                if(!stillHere() || !foundation() || !safeNow() || spray())rewind();
                return;
            }
            if(type==TINES && now()>=motion+travel(type)){
                if(!stillHere() || !foundation()){rewind();return;}
                prick();
            }
        }
    }
    void stop(){
        cause=null;grip=null;grazed.clear();latched=true;
        localHeld=false;heldSignal=false;
        if(hole()){
            if(phase==STRIKE)expiry=Math.min(expiry,now()+3);
            schedule();return;
        }
        if(phase!=REST)reset();
    }
    void leave(){
        cause=null;grip=null;grazed.clear();latched=true;pair=null;
        phase=hole()?WAIT:REST;motion=0;expiry=0;
    }
    void arrive(){
        latched=true;
        if(hole())schedule();
    }
    private void paintTag(CompoundTag t){
        if(type==PAINT_JET){t.putInt("colour",dye);t.putInt("stock",f.charge);}
        if(type==DROP_FLOOR)swatch.write(t);
    }
    private void readPaint(CompoundTag t){
        if(type==PAINT_JET){dye=Math.clamp(t.getInt("colour"),0,15);f.charge=Math.clamp(t.getInt("stock"),0,MAGAZINE);}
        if(type==DROP_FLOOR)swatch=WallCover.read(t);
    }
    void pack(ItemStack item){
        if(type!=PAINT_JET || f.charge==0)return;
        var bag=new CompoundTag();paintTag(bag);
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.put("supply",bag));
    }
    void unpack(ItemStack item){
        if(type!=PAINT_JET)return;
        var custom=item.get(DataComponents.CUSTOM_DATA);if(custom==null)return;
        readPaint(custom.copyTag().getCompound("supply"));
        f.enabled=false;f.n.persist();
    }
    void save(CompoundTag t){
        if(site!=null)t.putUUID("trapHome",site);
        t.putLong("nextStroke",ready);
        paintTag(t);
        if(hole())t.putBoolean("openFloor",true);
    }
    void load(CompoundTag t){
        site=t.hasUUID("trapHome")?t.getUUID("trapHome"):null;
        f.enabled=site!=null && f.enabled;
        ready=Math.max(0,t.getLong("nextStroke"));readPaint(t);
        phase=type==DROP_FLOOR && t.getBoolean("openFloor")?WAIT:REST;
        latched=true;f.dial=dial();
    }
    int dial(){
        // Only the ratchet notch is public. Releasing the handle or leaving
        // it untouched for six ticks clears the reading. No player data.
        int notch=phase==DOWN && type==CUT_GATE && grip!=null &&
                now()>=gripLast && now()-gripLast<=6
                ?Math.clamp(1+(gripLast-gripAt)*8/Rules.GRATE_LIFT.get(),1,8):0;
        return (f.enabled?1:0) | (f.live?2:0) | (f.lit?4:0) | (badBase || f.jam?8:0) | f.channel<<4 |
            phase<<7 | (dye&15)<<10 | (f.charge&15)<<14 | (f.mode&3)<<18 | (phase==BOUNCE?descent:0)<<20 | notch<<23;
    }
    BlockState surface(){return swatch.lower();}
    void send(CompoundTag tag){
        if(motion!=0 && phase!=REST)tag.putLong("stroke",motion);
        if(type==DROP_FLOOR)swatch.write(tag);
    }
    void receive(CompoundTag tag){
        motion=tag.getLong("stroke");
        if(type==DROP_FLOOR)swatch=WallCover.read(tag);
    }
}
