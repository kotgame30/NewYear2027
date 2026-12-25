package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.Hydraulics.volume;

/** One discharge point per compartment. Survey in courses, from the bottom
 * upwards. Water already in the room is passive, including after redstone,
 * FE, owner presence or the loaded-chunk set changes. No tickets. */
final class Sluice {
    static final int MAX_ROWS=8, MAX_PUMPS=8;
    private static final int IDLE=0, PRIME=1, FILL=2, FULL=3, DRAIN=4, SURVEY=5;
    // Storage/scheduling guard only. 96 tanks of at most 512 buckets.
    private static final int MAX_CELLS=96*512, PROBES=64;
    private final Station f;
    private List<BlockPos> plan=new ArrayList<>();
    private final Set<BlockPos> issued=new HashSet<>();
    // A partly filled course has dry *interior* cells. Do not mistake
    // them for a second breach after the real hole has been patched.
    private Set<BlockPos> chamber=Set.of();
    private int keepRows;
    private int surface(){return placed==0?0:1+plan.get(placed-1).getY()-f.at.getY();}
    private int retained(){return phase==FULL?surface():rows;}
    private int rows=1,phase,placed,check,drained,lost;
    // Private reading of the last dry measurement. Never used as permission
    // to flood. The real valve probes again, even if the display is fresh.
    private int lastMeasure,pressure;
    private long measuredUntil;
    private String faultRow="";
    private UUID cycle;
    private boolean sampled,previous,complete;
    private long next,lock,report;
    private String note="",stall="";
    private Survey probe;
    private BlockPos leak;
    private Direction hole;
    Sluice(Station f){this.f=f;}
    int stored(){return f.water.stored();}
    int rows(){return rows;}
    boolean pipe(){return f.water.pipe();}
    boolean busy(){return phase!=IDLE;}
    boolean draining(){return phase==DRAIN;}
    boolean canReturn(){return pumping() || phase==FULL;}
    boolean pumping(){return phase==PRIME || phase==FILL;}
    boolean flowing(){return (phase==FILL && f.live || phase==DRAIN && placed>0) && stall.isEmpty();}
    boolean claims(UUID token){return token!=null && token.equals(cycle);}
    boolean owns(BlockPos at,UUID token){return claims(token) && issued.contains(at);}
    void save(CompoundTag t){
        t.putInt("levels",rows);t.putLong("relief",lock);
        if(placed>0 && cycle!=null){
            t.putUUID("cycle",cycle);
            t.putLongArray("recover",plan.stream().limit(placed).mapToLong(BlockPos::asLong).toArray());
            t.putBoolean("draining",draining());t.putBoolean("settled",complete);
            if(draining())t.putInt("retain",keepRows);
            if(placed<plan.size()){
                int y=plan.get(placed-1).getY();
                t.putLongArray("shelf",plan.stream().skip(placed).takeWhile(p->p.getY()==y)
                    .mapToLong(BlockPos::asLong).toArray());
            }
            t.putInt("lost",lost);
        }
    }
    void load(CompoundTag t){
        rows=Math.clamp(t.getInt("levels"),1,MAX_ROWS);
        lock=t.getLong("relief");
        plan.clear();issued.clear();chamber=new HashSet<>();cycle=null;placed=keepRows=0;phase=IDLE;
        // Never start a new release on load. Retain the actual metered cells,
        // including older 0.8 reservoirs. Resume an explicit return only.
        if(t.hasUUID("cycle")){
            cycle=t.getUUID("cycle");
            for(long raw:t.getLongArray("recover")){
                if(plan.size()>=MAX_CELLS)break;
                var pos=BlockPos.of(raw);
                int y=pos.getY()-f.at.getY();
                if(y<0 || y>=rows || Math.abs((long)pos.getX()-f.at.getX())>MAX_CELLS ||
                   Math.abs((long)pos.getZ()-f.at.getZ())>MAX_CELLS || !issued.add(pos))continue;
                plan.add(pos);
            }
            placed=plan.size();complete=t.getBoolean("settled");
            lost=Math.clamp(t.getInt("lost"),0,MAX_CELLS);
            if(placed>0){
                phase=t.getBoolean("draining")?DRAIN:FULL;
                if(draining())keepRows=Math.clamp(t.getInt("retain"),0,surface()-1);
                chamber.addAll(issued);
                for(long raw:t.getLongArray("shelf")){
                    if(plan.size()>=MAX_CELLS)break;
                    var pos=BlockPos.of(raw);
                    if(pos.getY()==plan.get(placed-1).getY() && chamber.add(pos))plan.add(pos);
                }
            }
            else cycle=null;
        }
        f.water.gauge();
    }
    String stock(){return f.water.stock();}
    String status(){
        if(draining())return !stall.isBlank()?stall:keepRows>0?"Снижение до "+keepRows+" бл.":"Возврат · в зале "+placed;
        if(phase==SURVEY)return "Замер · "+volume(probe.result.size());
        if(phase==FULL){
            if(leak!=null)return "Пролом · уходит вода";
            return complete?"Уровень держится":"Частичный залив · можно долить";
        }
        if(!f.enabled)return pumping()?"Подача приостановлена":"Отсечено";
        if(!f.live)return pumping()?"Пауза · нет тока":"Нет тока";
        if(f.clock()<lock)return "Выравнивание давления";
        if(f.jam)return "Помеха · проверь сигнал";
        if(pumping() && !stall.isBlank())return stall;
        if(phase==PRIME)return "Пуск через "+Math.max(1,(next-f.clock()+19)/20)+" с";
        if(phase==FILL)return "Залив · "+placed+" из "+plan.size();
        return f.mode==0?"Готов · вентиль":f.mode==1?"Жду редстоун":"Жду тревогу";
    }
    void read(CompoundTag tag,boolean owner){
        f.water.read(tag);
        tag.putInt("height",rows);
        tag.putBoolean("flood",busy());tag.putBoolean("drain",draining());
        tag.putBoolean("survey",phase==SURVEY);
        tag.putBoolean("full",phase==FULL);
        tag.putBoolean("refill",phase==FULL && !complete);
        tag.putBoolean("pumping",pumping());
        tag.putInt("surface",retained());
        tag.putInt("loss",lost);
        tag.putInt("wet",placed);tag.putInt("planned",plan.size());
        tag.putString("result",report>f.clock()?note:"");
        tag.putInt("power",Rules.FLOOD_RUN.get());
        if(!owner)return;
        if((!busy() || phase==FULL) && report>f.clock() && !faultRow.isBlank())tag.putString("rim",faultRow);
        if(phase==SURVEY)tag.putInt("surveyed",probe.result.size());
        int count=busy()?plan.size():lastMeasure;
        if(count>0 && (busy() || measuredUntil>f.clock())){
            int units=Math.min(MAX_PUMPS,tag.getInt("boosters"));
            int rate=Rules.PUMP_RATE.get()*(units+1);
            // Throughput is an installed maximum. Include the cold start
            // warning and the additional full probe rather than instant fill.
            int ticks=Rules.FLOOD_WARN.get()+count/PROBES+(count-1)/rate*3+2;
            tag.putInt("measure",count);
            tag.putInt("seconds",(ticks+19)/20);
            tag.putInt("peak",Rules.FLOOD_RUN.get()+units*Rules.PUMP_RUN.get());
            tag.putInt("delivery",pressure);
            if(!busy() && count>tag.getInt("volume")){
                int extra=count-tag.getInt("volume");
                tag.putInt("shortTanks",1+(extra-1)/Rules.CISTERN_CAP.get());
            }
        }
    }
    private void report(String text,ServerPlayer p){
        note=text;report=f.clock()+140;
        if(p!=null)f.hint(p,text);
    }
    private String unavailable(){
        var s=f.service();
        if(s==null || s.paused())return "Кампания на паузе";
        if(!f.enabled)return "Включи затвор";
        if(f.level().dimensionType().ultraWarm())return "Здесь вода испаряется";
        if(f.jam)return "Убери помеху";
        if(!f.live || !f.n.active || !f.n.livePort())return f.n.diagnosis();
        if(s.reserved(f.at))return "Участок зарезервирован";
        if(f.n.owner()==null)return "Затвор без владельца";
        var owner=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
        if(owner==null || !s.player(owner))return "Владелец вне мира";
        if(s.protectedPlayer(owner))return "Дождись конца защиты";
        var b=s.store.at(f.at);
        if(b!=null && (!b.owner().equals(f.n.owner()) || !s.online(b) || b.detached()))return "Нет доступа к участку";
        return null;
    }
    /** A cut in the wet room can only stop a running pump. To open
     * the return a raider must physically reach the dry-side bypass. */
    void relief(ServerPlayer p,ItemStack cutters,BlockHitResult hit){
        if(!f.cuttable(p,cutters))return;
        if(!canReturn()){f.hint(p,draining()?"Уже идёт возврат":"Нет давления в затворе");return;}
        var wheel=hit==null?null:ControlFace.pick(f.n,p.getEyePosition(),hit);
        if(wheel==null || !hitsValve(p,hit)){
            f.hint(p,"Подача спереди · аварийный сброс с тыла");return;
        }
        boolean rear=wheel.button()==ControlFace.RETURN;
        if(!rear && (!pumping() || !f.enabled)){
            f.hint(p,"Помпа стоит · для сброса нужен задний вентиль");return;
        }
        if(rear)startReturn("Вскрыт аварийный сброс");
        if(f.enabled)f.toggle();
        f.cut(p,cutters);
        String note=rear?"Аварийный слив":"Подача перекрыта";
        SignalLine.report(f,note+" · "+f.zone());
        report(note,p);
    }
    private boolean hitsValve(ServerPlayer p,BlockHitResult hit){
        if(!hit.getBlockPos().equals(f.at))return false;
        Vec3 eye=p.getEyePosition();
        Vec3 face=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        if(eye.subtract(Vec3.atCenterOf(f.at)).dot(face)<.5)return false;
        // Check the actual approach and sight line, not just the face from
        // the client. A click through the bulkhead cannot operate a bypass.
        var clipped=f.level().clip(new net.minecraft.world.level.ClipContext(eye,hit.getLocation().subtract(face.scale(.08)),
            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        return clipped.getType()==HitResult.Type.BLOCK && clipped.getBlockPos().equals(f.at) &&
            clipped.getDirection()==hit.getDirection() && ControlFace.pick(f.n,eye,clipped)!=null;
    }
    /** A drop is gravity-fed and returns only the upper course. Rising
     * needs fresh pressure, a complete survey and a new audible warning. */
    boolean adjust(ServerPlayer p,int delta){
        if(!f.owner(p) || phase!=FULL || placed==0 || cycle==null || !f.n.livePort())return false;
        int current=surface();
        if(delta<0){
            if(current<=1)return false;
            startReturn("Спуск на один ряд");
            keepRows=current-1;
            f.n.persist();
            return true;
        }
        if(delta==0 && complete)return false;
        int target=delta==0?rows:current+1;
        var why=unavailable();
        if(why!=null){report(why,p);return false;}
        if(leak!=null){report("Сначала устрани утечку",p);return false;}
        var rack=new Hydraulics.Rack(f);
        if(target>rack.head()){report("Нужен насос · напор до "+rack.head()+" бл.",p);return false;}
        survey(p,true,rack,target);return true;
    }
    void height(ServerPlayer p,int change){
        if(busy()){f.hint(p,"Сначала осуши помещение");return;}
        rows=Math.clamp(rows+change,1,new Hydraulics.Rack(f).head());f.water.gauge();f.n.persist();f.n.sound(CONTACT);
        review(p,false);
    }
    private boolean within(Base b,BlockPos pos){
        return f.here(pos) && !f.level().isOutsideBuildHeight(pos) && f.level().getWorldBorder().isWithinBounds(pos) &&
            f.service().store.at(pos)==b && (b==null || !b.anchor(pos)) && !f.service().reserved(pos);
    }
    private boolean mine(BlockPos pos){
        return f.level().getBlockEntity(pos) instanceof FloodWater.Cell cell && cell.from(f.at,cycle);
    }
    private boolean rim(BlockPos pos){
        if(pos.equals(f.at))return f.level().getBlockEntity(pos)==f.n;
        var s=f.level().getBlockState(pos);
        if(!s.getFluidState().isEmpty())return false;
        // A door frame is the sill of a pressure compartment. The moving
        // door leaf is an escape route, not a drain command.
        if(s.getBlock() instanceof GateBlock || s.getBlock() instanceof GateLeaf || s.getBlock() instanceof DoorBlock)return true;
        if(s.getBlock() instanceof PowerBlock)return f.level().getBlockEntity(pos) instanceof PowerNode n &&
            Objects.equals(n.owner(),f.n.owner()) && (n.type().hydraulic() || WallCover.lined(s));
        return !(s.getBlock() instanceof FallingBlock) && !(s.getBlock() instanceof Rubble) &&
            (!s.hasBlockEntity() || s.getBlock() instanceof BarrelBlock || s.getBlock() instanceof AbstractFurnaceBlock)
            && s.isCollisionShapeFullBlock(f.level(),pos);
    }
    private boolean protectedHere(BlockPos pos){
        for(var who:f.level().players()){
            if(who.isSpectator() || !who.getBoundingBox().intersects(new AABB(pos)))continue;
            if(!f.service().player(who) || f.service().protectedPlayer(who))return true;
            if(who.getUUID().equals(f.n.owner()))continue;
            var master=f.n.owner()==null?null:f.level().getServer().getPlayerList().getPlayer(f.n.owner());
            if(master==null || !f.service().player(master) || !who.getServer().isPvpAllowed() ||
               who.isInvulnerable() || who.getAbilities().invulnerable || master.isAlliedTo(who) ||
               !master.canHarmPlayer(who) || !who.canHarmPlayer(master))return true;
        }
        return false;
    }
    private static final Direction[] DIRECTIONS={Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST};
    private void mark(ServerPlayer p,BlockPos at,boolean pass){
        if(p==null || !f.here(at))return;
        f.level().sendParticles(p,pass?ParticleTypes.SPLASH:ParticleTypes.ANGRY_VILLAGER,false,
            at.getX()+.5,at.getY()+.38,at.getZ()+.5,pass?5:3,.2,.13,.2,.014);
    }

    /** Each layer starts from the water immediately below. A shelf or a
     * sealed column displaces volume instead of counting as a bucket. */
    private final class Survey {
        final UUID viewer;
        final boolean start;
        final UUID home;
        final int limit,target,prior;
        int touched;
        final List<BlockPos> result=new ArrayList<>();
        final Set<BlockPos> seen=new HashSet<>();
        ArrayDeque<BlockPos> queue=new ArrayDeque<>(),raised=new ArrayDeque<>();
        Survey(ServerPlayer p,boolean start,Hydraulics.Rack rack,int target){
            this.target=target;prior=surface();
            viewer=p==null?null:p.getUUID();this.start=start;
            var base=f.service().store.at(f.at);home=base==null?null:base.id();
            // The preview may measure a larger room before extra tanks are fitted.
            limit=start?Math.min(MAX_CELLS-placed,Math.max(1,rack.volume())):MAX_CELLS;
            var first=f.at.relative(f.n.front());
            seen.add(first);queue.add(first);
        }
        ServerPlayer audience(){
            var p=viewer==null?null:f.level().getServer().getPlayerList().getPlayer(viewer);
            return p!=null && f.owner(p)?p:null;
        }
        void reject(BlockPos pos,String reason){
            var p=audience();
            if(pos!=null){
                mark(p,pos,false);
                if(p!=null){
                    int y=pos.getY()-f.at.getY();
                    faultRow=y<0?"Проверь пол у нижнего ряда":y>=target?"Проверь потолок над водой":
                        "Проверь ряд "+(y+1)+" от пола";
                }
            }
            probe=null;phase=placed>0?FULL:IDLE;
            report(reason,p);
        }
        void step(){
            Base b=f.service().store.at(f.at);
            if(!Objects.equals(home,b==null?null:b.id()) || b!=null && (!b.owner().equals(f.n.owner()) ||
                    !f.service().online(b) || b.detached())){
                reject(null,"Нет доступа к участку");return;
            }
            if(start){
                String why=unavailable();
                if(why!=null){reject(null,why);return;}
            }
            for(int i=0;i<PROBES;i++){
                if(queue.isEmpty() && !raised.isEmpty()){
                    // Swap by cursor, without rechecking an entire completed layer.
                    var next=queue;queue=raised;raised=next;
                }
                if(queue.isEmpty()){ready();return;}
                var pos=queue.removeFirst();
                if(!within(b,pos)){reject(null,"Нужна комната в одной загруженной зоне");return;}
                var w=f.level();
                boolean filled=issued.contains(pos);
                if(filled?!mine(pos):!w.getBlockState(pos).isAir()){
                    reject(pos,"Освободи устье или проход для воды");return;
                }
                int level=pos.getY()-f.at.getY();
                var floor=pos.below();
                if(!within(b,floor) || (level==0 || !seen.contains(floor)) &&
                    (!rim(floor) || !w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP))){
                    reject(floor,"Нужен цельный сухой пол");return;
                }
                if(!filled && protectedHere(pos)){reject(null,"Защищённый игрок внутри");return;}
                var head=pos.above();
                if(!within(b,head) || !issued.contains(head) && (!w.getFluidState(head).isEmpty() ||
                        (level<target-1?!w.getBlockState(head).isAir():!w.getBlockState(head).getCollisionShape(w,head).isEmpty()))){
                    reject(head,"Оставь над водой ряд для воздуха");return;
                }
                if(filled)touched++;
                else if(level+1<prior){
                    reject(pos,"Изменился нижний ряд · сначала снизь воду");return;
                }else result.add(pos);
                if(result.size()>limit){
                    reject(pos,start?"Объём свыше "+volume(limit)+" · добавь баки или шлюз":"Раздели отсеки шлюзом");return;
                }
                if(level<target-1 && seen.add(head))raised.addLast(head);
                for(var d:DIRECTIONS){
                    var n=pos.relative(d);
                    if(seen.contains(n))continue;
                    if(!within(b,n)){reject(pos,"Оставь стены внутри участка");return;}
                    if(issued.contains(n) || w.getBlockState(n).isAir()){seen.add(n);queue.addLast(n);}
                    else if(!rim(n)){reject(n,"Заделай щель или поставь дверь");return;}
                }
            }
        }
        private void ready(){
            var p=audience();
            if(p!=null)for(int i=0;i<result.size();i+=Math.max(1,(result.size()+35)/36))mark(p,result.get(i),true);
            if(touched!=placed){reject(null,"Часть воды отрезана · проверь отсек");return;}
            phase=placed>0?FULL:IDLE;probe=null;
            int need=result.size();
            lastMeasure=need;measuredUntil=f.clock()+1200;
            var rack=new Hydraulics.Rack(f);
            if(target>rack.head()){report("Добавь насос для верхнего ряда",p);return;}
            if(need>rack.volume()){
                report("Нужно "+volume(need)+" · ещё баков × "+((need-rack.volume()+Rules.CISTERN_CAP.get()-1)/Rules.CISTERN_CAP.get()),p);
                return;
            }
            if(!start || need>rack.buckets()){
                report(need>rack.buckets()?"Долей "+volume(need-rack.buckets())+" · всего "+volume(need):
                    "Вместимость зала · "+volume(need),p);return;
            }
            if(placed==0){
                plan=result;cycle=UUID.randomUUID();lost=drained=0;
            }else{
                // Preserve both the token and reservations for every wet cell.
                // New cells form an ordered suffix starting at the waterline.
                plan.subList(placed,plan.size()).clear();
                plan.addAll(result);
            }
            chamber=seen;check=keepRows=0;rows=target;f.water.gauge();
            if(need==0){
                complete=true;phase=FULL;f.n.persist();report("Уровень уже достигнут",p);return;
            }
            phase=PRIME;complete=false;leak=null;stall="";next=f.clock()+Rules.FLOOD_WARN.get();
            f.n.sound(TRIP_WARNING);f.n.persist();
            report("Подача открыта · возврат с любого вентиля",p);
            SignalLine.report(f,"Затвор · "+f.zone());
        }
    }

    void review(ServerPlayer p,boolean start){
        if(busy()){
            if(start && !draining()){
                if(phase==SURVEY){probe.reject(null,"Замер отменён");return;}
                startReturn("Возврат воды в баки");
                if(p!=null)f.hint(p,placed==0?"Пуск отменён":"Вода уходит в баки");
            }else if(p!=null)f.hint(p,status()+" · "+stock());
            return;
        }
        if(start){
            var why=unavailable();
            if(why!=null){report(why,p);return;}
            if(f.clock()<lock){report("Идёт сброс · "+((lock-f.clock()+19)/20)+" с",p);return;}
        }
        faultRow="";lastMeasure=pressure=0;
        var rack=new Hydraulics.Rack(f);
        if(rows>rack.head()){report("Нужен насос · напор до "+rack.head()+" бл.",p);return;}
        survey(p,start,rack,rows);
    }
    private void survey(ServerPlayer p,boolean start,Hydraulics.Rack rack,int target){
        faultRow="";pressure=0;phase=SURVEY;
        probe=new Survey(p,start,rack,target);probe.step();
    }

    private boolean fillOne(Hydraulics.Rack rack,boolean effect){
        if(placed>=plan.size() || cycle==null)return false;
        var pos=plan.get(placed);
        var w=f.level();
        var area=f.service().store.at(f.at);
        if(!within(area,pos) || !within(area,pos.above()) || !within(area,pos.below())){
            stall="Часть зала вне доступа";return false;
        }
        if(!w.getBlockState(pos).isAir() || protectedHere(pos)){
            stall="Преграда на пути воды";return false;
        }
        if((issued.contains(pos.below())?!mine(pos.below()):!rim(pos.below())) ||
            !w.getBlockState(pos.above()).getCollisionShape(w,pos.above()).isEmpty()){
            stall="Изменился пол или потолок";return false;
        }
        if(!rack.debit(cycle)){stall="Долей воду в бак";return false;}
        if(!w.setBlock(pos,FrostBases.BASIN.get().defaultBlockState(),Dissolve.FLAGS) ||
                !(w.getBlockEntity(pos) instanceof FloodWater.Cell cell)){
            if(w.getBlockState(pos).is(FrostBases.BASIN.get()))FloodWater.recede(w,pos);
            rack.credit(cycle,true);stall="Участок закрыт для залива";return false;
        }
        cell.sign(f.at,cycle);
        placed++;issued.add(pos);f.n.persist();
        if(effect){
            w.sendParticles(ParticleTypes.SPLASH,pos.getX()+.5,pos.getY()+.86,pos.getZ()+.5,13,.27,.11,.27,.031);
        }
        return true;
    }
    private void startReturn(String why){
        if(!busy() || draining())return;
        if(placed==0){finish();report("Пуск отменён",null);return;}
        new Hydraulics.Rack(f).stop(cycle);
        phase=DRAIN;keepRows=0;next=0;stall="";leak=null;
        f.n.persist();f.n.sound(ESCAPE_TRIP);report(why,null);
    }
    // A disconnected controller cannot create a fresh edge or empty a flooded room.
    void suspend(){sampled=false;}
    private boolean take(Hydraulics.Rack rack,boolean recover){
        var pos=plan.get(placed-1);
        if(!f.here(pos)){stall="Часть зала не загружена";return false;}
        boolean actual=mine(pos);
        if(actual){
            if(recover && !rack.room(cycle)){
                stall="Нужен свободный бак для возврата";return false;
            }
            if(!FloodWater.recede(f.level(),pos)){stall="Выпуск перекрыт";return false;}
        }
        if(rack.credit(cycle,recover && actual) && recover && actual)drained++;
        else lost++;
        issued.remove(pos);placed--;f.n.persist();stall="";
        if(placed==0){finish();return false;}
        if(!recover)complete=false;
        if(draining() && keepRows>0 && surface()<=keepRows){
            rows=surface();keepRows=0;check=pressure=0;
            // Keep the old interior mask during this cycle. No cell from
            // the next level can be re-issued without another survey.
            plan.subList(placed,plan.size()).clear();
            phase=FULL;complete=true;f.water.gauge();
            f.n.persist();f.n.sound(LATCH);
            report("Уровень воды · "+rows+" бл.",null);return false;
        }
        return true;
    }
    private void finish(){
        if(cycle!=null)new Hydraulics.Rack(f).stop(cycle);
        if(f.n.getLevel() instanceof ServerLevel && !f.n.isRemoved())f.n.sound(LATCH);
        if(phase==DRAIN || leak!=null)
            report("Возврат · "+volume(drained)+(lost>0?" · утечка "+lost:""),null);
        phase=IDLE;plan=new ArrayList<>();issued.clear();cycle=null;placed=0;probe=null;leak=null;stall="";complete=false;
        chamber=Set.of();keepRows=lost=drained=0;lastMeasure=pressure=0;faultRow="";
        f.lit=false;f.severity=0;
        f.n.persist();
    }
    void failSafe(){
        // Removal does not credit a detached kit. Signed orphan cells clean
        // themselves up in staggered scheduled ticks, including across unloads.
        phase=IDLE;cycle=null;probe=null;chamber=Set.of();issued.clear();placed=0;plan=new ArrayList<>();
    }
    // A real breach vents the rows above its sill. Repair the hole to stop
    // the loss. Never place water on a neighbour's land. A moving door leaf
    // is still a valid sill. No time-based return, even at maximum depth.
    private boolean open(BlockPos pos,Direction out){
        var n=pos.relative(out);
        return f.here(pos) && f.here(n) && mine(pos) && !chamber.contains(n) &&
            (f.level().getBlockState(n).isAir() || !rim(n) && f.level().getBlockState(n).getCollisionShape(f.level(),n).isEmpty());
    }
    void boundary(BlockPos at,BlockPos near){
        if(phase!=FULL || leak!=null || !issued.contains(at))return;
        for(var d:PowerGrid.SIDES)if(d!=Direction.UP && at.relative(d).equals(near) && open(at,d)){
            leak=at;hole=d;break;
        }
    }
    private void inspect(long now){
        if(placed==0 || !f.n.livePort() || RaidPolicy.held(f.level(),f.at))return;
        // A rolling sample catches edits that did not send neighbour updates.
        // Never traverse the whole building in a tick.
        if(leak==null && now%5==0)for(int i=0;i<Math.min(5,placed);i++){
            var p=plan.get(check++%placed);
            for(var side:PowerGrid.SIDES)if(side!=Direction.UP && open(p,side)){leak=p;hole=side;break;}
            if(leak!=null)break;
            if(check>=placed)check=0;
        }
        if(leak==null || now%5!=0)return;
        if(!open(leak,hole) || plan.get(placed-1).getY()<leak.getY()){leak=null;return;}
        var p=leak.relative(hole);
        f.level().sendParticles(ParticleTypes.SPLASH,p.getX()+.5,p.getY()+.35,p.getZ()+.5,9,.3,.28,.3,.03);
        if(now%20==0)f.level().playSound(null,p,SoundEvents.BUCKET_EMPTY,SoundSource.BLOCKS,.61f,.93f);
        take(new Hydraulics.Rack(f),false);
    }
    private boolean input(){
        if(!f.live || f.group==null || f.jam)return false;
        var desk=f.group.desk(f);
        return switch(f.mode){
            case 1->f.input();
            case 2->SignalLine.request(f);
            case 3->SignalLine.hits(f)>=2 && (desk==null || desk.live && desk.mode!=3 && desk.mode!=2);
            default->false;
        };
    }

    private void supply(long t){
        if(t%3!=0)return;
        String reason=unavailable();
        if(reason!=null){stall=reason;return;}
        if(f.n.allocated<Rules.FLOOD_RUN.get()){stall="Не хватает тока под нагрузкой";return;}
        var rack=new Hydraulics.Rack(f);
        pressure=rack.run(cycle);stall="";
        if(rows>3+pressure){stall="Включи ещё насосов · "+(rows-3-pressure);return;}
        if(t<next)return;
        if(phase==PRIME){phase=FILL;f.n.sound(VALVE);}
        int count=Rules.PUMP_RATE.get()*(pressure+1);
        for(int i=0;i<count && placed<plan.size();i++)if(!fillOne(rack,i==0))return;
        if(placed==plan.size()){
            phase=FULL;complete=true;
            f.n.sound(LATCH);rack.stop(cycle);
            f.n.persist();
        }
    }
    void step(){
        long t=f.clock();
        boolean signal=input();
        if(phase==SURVEY)probe.step();
        if(!busy() && signal && !previous && sampled && t>=lock)review(null,true);
        previous=signal;sampled=f.live && !f.jam;
        if(pumping())supply(t);
        if(phase==FULL)inspect(t);
        if(draining() && t>=next && f.n.livePort()){
            var rack=new Hydraulics.Rack(f);
            int count=2*Rules.PUMP_RATE.get()+Math.min(6,rack.tanks());
            for(int i=0;i<count && draining();i++)if(!take(rack,true))break;
            next=t+2;
        }
        f.lit=busy() && phase!=SURVEY;f.severity=phase;
    }
}
