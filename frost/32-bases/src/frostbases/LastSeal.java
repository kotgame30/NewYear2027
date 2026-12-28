package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import static frostbases.Dissolve.Work;
import static frostbases.PowerType.LAST_SEAL;

/** A deliberate decision by a present human owner. Only a snapshot of
 * witnessed private placements ever becomes a work list. No chunk tickets, no
 * inventory access, real explosions, remote activation or replay after a replacement. */
final class LastSeal extends SavedData {
    private static final Factory<LastSeal> FACTORY=new Factory<>(LastSeal::new,LastSeal::load);
    static LastSeal at(ServerLevel w){return w.getDataStorage().computeIfAbsent(FACTORY,"frostbases_last_seal");}
    private final Map<UUID,Job> jobs=new LinkedHashMap<>();
    private int turn;
    private static final int CAP=49*33*49;
    boolean active(Base b){return b!=null && jobs.containsKey(b.id());}
    private static final class Job {
        UUID id,owner,originId,seal;
        BlockPos at;
        int radius,height,remain,total,skipped,removed,loss,wake;
        boolean irreversible,asleep,impact,waves;
        int elapsed,frameEnd,nextBurst,emitted;
        final Set<UUID> struck=new HashSet<>();
        final Collapse collapse=new Collapse();
        final SealCircuit wire=new SealCircuit();
        EquipmentSeries series=EquipmentSeries.STANDARD;
        boolean finalCall;
        int ceiling;
        final byte[] map=new byte[81],expected=new byte[81],blocked=new byte[81];
        boolean projected;
        int alarm(){
            if(asleep || irreversible || wake>0)return 0;
            return remain<=100?3:remain<=300?2:1;
        }
        // Throttle even a tiny site; the per-server budget still bounds large jobs.
        boolean frame(){
            emitted=0;
            int ticks=Rules.SEAL_SCENE.get()*20;
            elapsed=Math.min(12000,elapsed+1);
            frameEnd=(int)Math.min(total,(long)total*elapsed/ticks);
            return total-queue.size()<frameEnd;
        }
        final ArrayDeque<Work> queue=new ArrayDeque<>();
        final ServerBossEvent beacon=new ServerBossEvent(Component.empty(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.NOTCHED_10);
        int notice=-1;
        private long nextBeat;
        /** Follow the active countdown, including a real pause or resume. No
         * queued timers survive cancellation. The short evacuation take is
         * 8 ticks, and the final relay gets a full 20 ticks to decay. */
        private void pulse(ServerLevel w){
            int ticks=Math.max(remain,wake);
            if(ticks<=0 || loss!=0 || w.getGameTime()<nextBeat)return;
            int period=ticks>300?100:ticks>100?40:10;
            boolean relay=!irreversible && !finalCall && ticks<=100;
            if(!relay && notice>=0 && (period==40?ticks-100:ticks)%period!=0)return;
            if(w.getBlockEntity(at) instanceof PowerNode unit && unit.type()==LAST_SEAL &&
                seal.equals(unit.station.serial) && owner.equals(unit.owner())){
                unit.sound(relay?EquipmentSeries.Signal.FINAL_CALL:EquipmentSeries.Signal.EVACUATION);
                if(relay)finalCall=true;
            }else if(irreversible && wake>0){
                w.playSound(null,at,DeviceSound.event(series,EquipmentSeries.Signal.EVACUATION),
                    SoundSource.BLOCKS,.63f,1f);
            }
            nextBeat=w.getGameTime()+(relay?16:10);
        }
        boolean ready;
        void sleep(){
            collapse.reset();wire.clear();
            if(!asleep){beacon.removeAllPlayers();asleep=true;notice=-1;}
        }
        void signal(ServerLevel w,Base b){
            pulse(w);
            if(w.getGameTime()%10!=0 && notice>=0)return;
            AABB box=new AABB(b.min()).minmax(new AABB(b.max())).inflate(Rules.SEAL_ALARM.get());
            for(var p:List.copyOf(beacon.getPlayers()))if(p.level()!=w || !box.contains(p.position()))beacon.removePlayer(p);
            for(var p:w.players())if(box.contains(p.position()) && !beacon.getPlayers().contains(p))beacon.addPlayer(p);
            int seconds=(Math.max(remain,wake)+19)/20;
            beacon.setColor(loss>0 || wake>0?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.RED);
            String name=loss>0?"Потеря питания · отсчёт остановлен":wake>0?"Обрушение продолжится через "+seconds+" с":
                irreversible?"Обвал · прочь от стен":seconds<=5?"Уходи от стен! До обвала "+seconds+" с":
                    "Эвакуация · самоуничтожение через "+seconds+" с";
            beacon.setName(Component.literal(name));
            beacon.setProgress(Math.clamp(irreversible?(float)queue.size()/Math.max(1,total):
                (float)remain/(Rules.SEAL_WAIT.get()*20),0f,1f));
            if(irreversible && wake==0)return;
            if(loss==0 && notice!=seconds && (seconds<=10 || seconds%5==0 || notice<0)){
                if(seconds==10 || seconds==5 || seconds==2)
                    for(var p:beacon.getPlayers())if(b.contains(p.blockPosition()))
                        p.displayClientMessage(Component.literal("Выходи наружу · укрытие смягчит удар"),true);
            }
            notice=seconds;
            double x=at.getX()+.5,y=at.getY()+.92,z=at.getZ()+.5;
            if(seconds<=12 && loss==0){
                w.sendParticles(ParticleTypes.LARGE_SMOKE,x,y,z,seconds<=5?8:3,.21,.25,.21,.045);
                w.sendParticles(ParticleTypes.ELECTRIC_SPARK,x,y,z,seconds<=5?18:6,.32,.28,.32,.18);
            } else w.sendParticles(ParticleTypes.SMOKE,x,y,z,3,.17,.22,.17,.031);
        }
    }

    private static LastSeal load(CompoundTag root,HolderLookup.Provider lookup){
        var ledger=new LastSeal();
        if(root.getInt("format")!=1)return ledger;
        for(var raw:root.getList("operations",Tag.TAG_COMPOUND)){
            var tag=(CompoundTag)raw;
            if(!tag.hasUUID("operation") || !tag.hasUUID("owner") || !tag.hasUUID("home") ||
                !tag.hasUUID("seal") || !tag.contains("point",Tag.TAG_LONG))continue;
            var ids=tag.getLongArray("todo");
            if(ids.length%2!=0 || ids.length==0 || ids.length>CAP*2)continue;
            var job=new Job();
            job.id=tag.getUUID("operation");job.owner=tag.getUUID("owner");job.originId=tag.getUUID("home");job.seal=tag.getUUID("seal");
            job.at=BlockPos.of(tag.getLong("point"));job.radius=tag.getInt("wide");job.height=tag.getInt("high");
            job.total=tag.getInt("size");job.removed=tag.getInt("gone");job.skipped=tag.getInt("saved");
            job.irreversible=tag.getBoolean("committed");job.remain=tag.getInt("notice");job.loss=tag.getInt("outage");
            if(job.remain<0 || job.remain>3600 || job.total>CAP || job.total<ids.length/2 ||
                job.irreversible!=(job.remain==0))continue;
            for(int i=0;i<ids.length;i+=2)job.queue.addLast(new Work(ids[i],ids[i+1]));
            job.elapsed=Math.clamp(tag.getInt("elapsed"),0,12000);
            job.finalCall=tag.getBoolean("finalCall");
            for(var variant:EquipmentSeries.values())
                if(variant.getSerializedName().equals(tag.getString("series")))job.series=variant;
            // Old already-paid operations keep their original no-damage contract.
            job.impact=tag.getBoolean("impact");
            job.waves=job.impact && tag.getBoolean("waves");
            // Legacy paid jobs used the old, lower ceiling. A server may always reduce it.
            job.ceiling=tag.contains("ceiling")?Math.clamp(tag.getInt("ceiling"),0,job.waves?80:18):8;
            for(Tag entry:tag.getList("struck",Tag.TAG_INT_ARRAY))
                if(entry instanceof IntArrayTag a && a.getAsIntArray().length==4)job.struck.add(NbtUtils.loadUUID(entry));
            byte[] map=tag.getByteArray("map");
            if(map.length==job.map.length)System.arraycopy(map,0,job.map,0,map.length);
            byte[] expected=tag.getByteArray("likely"),blocked=tag.getByteArray("retained");
            if(expected.length==81 && blocked.length==81){
                job.projected=true;
                System.arraycopy(expected,0,job.expected,0,81);
                System.arraycopy(blocked,0,job.blocked,0,81);
            }
            job.asleep=true;
            ledger.jobs.putIfAbsent(job.originId,job);
        }
        return ledger;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookup){
        ListTag list=new ListTag();
        for(var job:jobs.values()){
            CompoundTag t=new CompoundTag();
            t.putUUID("operation",job.id);t.putUUID("owner",job.owner);t.putUUID("home",job.originId);t.putUUID("seal",job.seal);
            t.putLong("point",job.at.asLong());t.putInt("wide",job.radius);t.putInt("high",job.height);t.putInt("size",job.total);
            t.putInt("gone",job.removed);t.putInt("saved",job.skipped);t.putBoolean("committed",job.irreversible);
            t.putInt("notice",job.remain);t.putInt("outage",job.loss);
            t.putBoolean("finalCall",job.finalCall);t.putString("series",job.series.getSerializedName());
            t.putInt("elapsed",job.elapsed);t.putBoolean("impact",job.impact);t.putBoolean("waves",job.waves);t.putInt("ceiling",job.ceiling);
            var hits=new ListTag();
            for(var id:job.struck)hits.add(NbtUtils.createUUID(id));
            t.put("struck",hits);t.putByteArray("map",job.map);
            if(job.projected){t.putByteArray("likely",job.expected);t.putByteArray("retained",job.blocked);}
            long[] remaining=new long[job.queue.size()*2];
            int i=0;
            for(var w:job.queue){remaining[i++]=w.packed();remaining[i++]=w.serial();}
            t.putLongArray("todo",remaining);list.add(t);
        }
        root.putInt("format",1);root.put("operations",list);return root;
    }

    private static boolean present(ServerLevel w,Base home){
        var min=home.min();var max=home.max();
        for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
            if(w.getChunkSource().getChunkNow(x,z)==null || !w.shouldTickBlocksAt(ChunkPos.asLong(x,z)))return false;
        return true;
    }
    private static boolean available(ShelterService service,Base home) {
        if(home==null || home.detached() || !service.online(home))return false;
        var owner=service.world().getServer().getPlayerList().getPlayer(home.owner());
        return owner!=null && !owner.isSpectator() && owner.isAlive() && !service.protectedPlayer(owner) &&
            service.world().getServer().isPvpAllowed();
    }

    // A removable module lives on the console. The safety catch and the
    // immutable plan belong to one local session. Closing the panel disarms.
    static final class Draft {
        private UUID owner,base,device;
        private int radius,height,structures,machines;
        private long timeout,releaseAt,retry;
        private boolean inspected,armed;
        private String fail="";
        private final byte[] map=new byte[81],blocked=new byte[81],expected=new byte[81];
        private final ArrayList<Work> list=new ArrayList<>();
        private final SealCircuit wire=new SealCircuit();
        private int examined,spared,clear;
        private void reset(){
            list.clear();owner=base=device=null;armed=inspected=false;timeout=releaseAt=0;structures=machines=0;
            wire.clear();examined=spared=clear=0;
            Arrays.fill(map,(byte)0);Arrays.fill(blocked,(byte)0);Arrays.fill(expected,(byte)0);
        }
        // Meter only supported placements from the private snapshot. A large
        // house can be read in slices; signing still rechecks the full plan.
        private void survey(Station f,Base b,CompoundTag out){
            wire.inspect(f,b);wire.read(out);
            for(int budget=96;budget>0 && examined<list.size();budget--){
                Work item=list.get(examined++);
                int i=pixel(b,item.at());
                if(Dissolve.preview(f.service(),b,item)){
                    clear++;
                    if(expected[i]<9)expected[i]++;
                }else if(blocked[i]<9)blocked[i]++;
            }
            out.putByteArray("blocked",blocked.clone());out.putByteArray("expected",expected.clone());
            out.putInt("excluded",spared+examined-clear);out.putInt("examined",examined);
            out.putInt("expectedCount",clear);out.putInt("all",list.size());
        }
        private boolean reject(String reason){reset();inspected=true;fail=reason;return false;}
        private boolean site(Station f,Base home,ServerPlayer p,boolean activating){
            if(!f.owner(p) || !f.service().player(p) || f.type!=LAST_SEAL || home==null || home.detached() || !f.service().online(home) ||
                !home.owner().equals(p.getUUID()) || f.service().reserved(f.at) || !f.n.livePort() ||
                f.level().getBlockEntity(f.at)!=f.n)return reject("Нужен пульт на своей базе");
            if(activating && PracticeBench.previewSeal(p))return reject("Для подрыва открой отдельную копию «Авария»");
            if(activating && !available(f.service(),home))return reject("Запуск блокирует защита игроков");
            if(activating && (!f.live || f.jam))return reject(f.jam?"Радиопомехи":"Нет питания");
            if(activating && !f.cassette)return reject("Вставь подрывную кассету");
            var proof=BuildLedger.get(f.level(),f.at);
            if(proof==null || proof.part() || !proof.base().equals(home.id()) || !f.n.getBlockState().is(proof.material()))
                return reject("Установи пульт после регистрации базы");
            if(!present(f.level(),home))return reject("Часть базы за пределами загрузки");
            if(base!=null && (!owner.equals(p.getUUID()) || !device.equals(f.serial) || !base.equals(home.id()) ||
                radius!=home.radius() || height!=home.height() || f.clock()>timeout))return reject("План устарел. Открой пульт заново");
            return true;
        }
        private static int pixel(Base b,BlockPos at){
            int span=2*b.radius()+1;
            return (at.getX()-b.min().getX())*9/span+9*((at.getZ()-b.min().getZ())*9/span);
        }
        private boolean collect(Station f,Base b,ServerPlayer p){
            reset();inspected=true;retry=f.clock()+20;fail="";
            if(!site(f,b,p,false))return false;
            var min=b.min();var max=b.max();
            var trim=new ArrayList<Work>();
            var electric=new ArrayList<Work>();
            var gear=new ArrayList<Work>();
            var doors=new ArrayList<Work>();
            var walls=new ArrayList<Work>();
            var panel=new ArrayList<Work>();
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++){
                var chunk=f.level().getChunkSource().getChunkNow(x,z);
                if(chunk==null)return reject("Подойдите к центру базы");
                BuildLedger.spared(chunk,b,pos->{
                    int i=pixel(b,pos);
                    if(blocked[i]<9)blocked[i]++;
                    spared++;
                });
                BuildLedger.visit(chunk,b,(key,proof)->{
                    var item=new Work(key,proof.serial());
                    int i=pixel(b,item.at());
                    if(map[i]<9)map[i]++;
                    if(key==f.at.asLong())panel.add(item);
                    else if(proof.material() instanceof PowerBlock block){
                        var t=block.type;
                        if(t.door())doors.add(item);
                        else if(t==PowerType.DISTRIBUTOR || t==PowerType.CABLE || t==PowerType.LAMP ||
                            t==PowerType.INLET || t==PowerType.HORN)electric.add(item);
                        else gear.add(item);
                    }
                    else if(Dissolve.trim(proof.material()))trim.add(item);
                    else walls.add(item);
                });
            }
            // Contacts first, then drives, leaves, roof and supports. Nearby
            // sections fail first within each family, with a stable tie break.
            var distance=Comparator.comparingLong((Work a)->a.at().distManhattan(f.at))
                .thenComparingLong(Work::packed);
            electric.sort(distance);gear.sort(distance);doors.sort(distance);trim.sort(distance);
            // Roof from the top, then the lower walls
            // by distance from the seal. Columns are broken from their foot up.
            int eave=b.origin().getY()+2;
            walls.sort(Comparator.comparingInt((Work a)->{
                int y=BlockPos.getY(a.packed());
                return y>=eave?eave-y:1;
            }).thenComparingLong(a->{
                int dx=BlockPos.getX(a.packed())-f.at.getX(),dz=BlockPos.getZ(a.packed())-f.at.getZ();
                return dx*dx+dz*dz;
            }).thenComparingInt(a->BlockPos.getY(a.packed())));
            list.addAll(electric);list.addAll(gear);list.addAll(doors);
            list.addAll(trim);list.addAll(walls);list.addAll(panel);
            if(panel.size()!=1 || list.size()<2 || list.size()>CAP)return reject("Нет своих построек рядом с пультом");
            structures=walls.size()+trim.size();machines=electric.size()+gear.size()+doors.size()+1;
            base=b.id();owner=b.owner();device=f.serial;
            radius=b.radius();height=b.height();timeout=f.service().store.until(2400);
            return true;
        }
        static int stock(ServerPlayer p){
            for(int i=0;i<36;i++)if(Part.CASSETTE.clean(p.getInventory().getItem(i)))return i;
            return -1;
        }
        boolean click(Station f,ServerPlayer p,int action){
            var ledger=at(f.level());var b=f.service().store.at(f.at);
            if(action==StationMenu.BOUNDS && b!=null && b.owner().equals(p.getUUID()) && !b.detached() && !ledger.active(b)){
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new Survey(b.origin(),b.radius(),b.height(),260));
                reset();p.closeContainer();return true;
            }
            if(action==StationMenu.ABORT){
                if(ledger.active(b))return ledger.cancel(f,p,b);
                if(!armed)return false;
                armed=false;releaseAt=f.sealActive=0;fail="";
                f.n.sound(EquipmentSeries.Signal.OFF);return true;
            }
            if(ledger.active(b))return false;
            if(action==StationMenu.CARTRIDGE){
                if(PracticeBench.previewSeal(p)){
                    fail="Кассета доступна на отдельной копии «Авария»";return false;
                }
                if(armed || !site(f,b,p,false))return false;
                if(f.cassette){
                    f.cassette=false;
                    Fittings.give(p,Part.CASSETTE.stack());
                }else{
                    int slot=stock(p);
                    if(slot<0)return false;
                    p.getInventory().removeItem(slot,1);f.cassette=true;
                }
                f.n.persist();f.n.sound(EquipmentSeries.Signal.CARTRIDGE);
                collect(f,b,p);return true;
            }
            if(action==StationMenu.CENSUS){
                if(armed || !collect(f,b,p) || !site(f,b,p,true))return false;
                armed=true;releaseAt=f.clock()+4;f.sealActive=f.clock()+8;
                f.n.sound(EquipmentSeries.Signal.LATCH);return true;
            }
            if(action!=StationMenu.ACCEPT || !armed || f.clock()<releaseAt || base==null || !site(f,b,p,true))return false;
            // Do not start a timer on an under-sized circuit.
            if(f.n.allocated<Rules.SEAL_RUN.get()){fail="Нужно "+Rules.SEAL_RUN.get()+" FE/т под нагрузкой";return false;}
            var job=new Job();
            job.id=UUID.randomUUID();job.at=f.at;job.originId=b.id();job.owner=b.owner();job.seal=f.serial;
            job.radius=radius;job.height=height;job.queue.addAll(list);job.total=list.size();
            job.series=f.n.series();job.wire.inspect(f,b);
            job.remain=Rules.SEAL_WAIT.get()*20;job.impact=true;job.waves=true;job.ceiling=Rules.SEAL_IMPACT.get();
            System.arraycopy(map,0,job.map,0,map.length);
            System.arraycopy(blocked,0,job.blocked,0,blocked.length);
            System.arraycopy(expected,0,job.expected,0,expected.length);
            job.projected=true;
            if(ledger.jobs.putIfAbsent(base,job)!=null)return false;
            ledger.setDirty();
            reset();fail="";job.signal(f.level(),b);return true;
        }
        void read(CompoundTag out,Station f,ServerPlayer p){
            var b=f.service().store.at(f.at);
            var ledger=at(f.level());
            if(b!=null && b.owner().equals(p.getUUID()) && !b.detached()){
                out.putInt("span",b.radius()*2+1);out.putInt("depth",b.height()*2+1);
                out.putInt("here",pixel(b,f.at));out.putInt("core",pixel(b,b.origin()));
                out.putInt("safe",b.vault()==null?-1:pixel(b,b.vault().pos()));
            }
            if(b!=null && ledger.active(b) && b.owner().equals(p.getUUID())){
                var job=ledger.jobs.get(b.id());
                out.putByteArray("map",job.map);
                if(job.projected){
                    out.putByteArray("blocked",job.blocked);
                    out.putByteArray("expected",job.expected);
                }
                job.wire.read(out);
                out.putBoolean("ownConsole",job.seal.equals(f.serial) && job.at.equals(f.at));
                out.putInt("outage",job.loss>0?Math.max(1,Rules.SEAL_OUTAGE.get()-job.loss+1):0);
                out.putInt("evacuate",Rules.SEAL_WAIT.get());
                out.putBoolean("loaded",f.cassette);
                out.putInt("stage",job.irreversible?3:2);
                out.putInt("seconds",(Math.max(job.remain,job.wake)+19)/20);
                out.putInt("left",job.queue.size());out.putInt("all",job.total);
                out.putString("reason",job.asleep?"Пауза · хозяин или часть дома далеко":
                    job.loss>0?"Нет питания · возможна отмена":job.irreversible?"Отменить уже нельзя":"Покинь убежище");
                reset();return;
            }
            if(!inspected || base==null && f.clock()>=retry)collect(f,b,p);
            if(base!=null && site(f,b,p,armed)){
                out.putByteArray("map",map.clone());
                survey(f,b,out);
                if(armed)f.sealActive=f.clock()+8;
                out.putBoolean("released",armed && f.clock()>=releaseAt);
                if(armed && f.n.allocated>=Rules.SEAL_RUN.get())fail="";
                out.putInt("stage",armed?1:f.cassette?4:0);
                out.putInt("walls",structures);out.putInt("gear",machines);
                out.putBoolean("ready",f.live && !f.jam && f.cassette && available(f.service(),b));
                out.putBoolean("current",f.n.allocated>=Rules.SEAL_RUN.get());
            }
            if(PracticeBench.previewSeal(p) && fail.isEmpty())out.putString("reason","Для пуска открой отдельную копию «Авария»");
            else out.putString("reason",fail);
            out.putBoolean("loaded",f.cassette);
            out.putBoolean("spare",stock(p)>=0);
            out.putInt("evacuate",Rules.SEAL_WAIT.get());
            out.putInt("run",Rules.SEAL_RUN.get());
        }
    }

    private boolean cancel(Station f,ServerPlayer p,Base b){
        var job=jobs.get(b.id());
        if(job==null || job.irreversible || !b.owner().equals(p.getUUID()) || !f.owner(p) ||
            !job.seal.equals(f.serial) || !job.at.equals(f.at))return false;
        f.sealActive=0;f.reset();
        end(f.service(),job,"Самоуничтожение отменено");
        f.n.sound(EquipmentSeries.Signal.OFF);
        return true;
    }
    private void end(ShelterService service,Job job,String reason){
        job.beacon.removeAllPlayers();job.ready=false;job.wire.clear();
        jobs.remove(job.originId,job);setDirty();
        var p=service.world().getServer().getPlayerList().getPlayer(job.owner);
        if(p!=null)ShelterService.hint(p,reason);
    }
    // Once the charge went off, the owner's death must not freeze the ceiling
    // mid-fall. A disconnect or a campaign pause still freezes every change.
    private boolean continuing(ShelterService s,Base b,Job job){
        if(b==null || b.detached() || !b.id().equals(job.originId) || !b.owner().equals(job.owner) ||
            b.radius()!=job.radius || b.height()!=job.height || s.reserved(job.at) || s.store.at(job.at)!=b)return false;
        return job.waves && job.irreversible?s.online(b) && s.world().getServer().isPvpAllowed():available(s,b);
    }
    void sleep(){for(var job:jobs.values())job.sleep();}
    void tick(ShelterService service){
        if(jobs.isEmpty())return;
        var w=service.world();
        List<Job> ready=new ArrayList<>(jobs.size());
        for(var job:List.copyOf(jobs.values())){
            job.ready=false;
            Base b=service.store.at(job.at);
            if(b==null || b.detached() || !b.id().equals(job.originId) || !b.owner().equals(job.owner) ||
                b.radius()!=job.radius || b.height()!=job.height || service.reserved(job.at)){
                end(service,job,"Пуск отменён · границы изменились");continue;
            }
            if(!continuing(service,b,job) || !present(w,b)){job.sleep();continue;}
            if(job.asleep){
                job.asleep=false;
                if(job.irreversible)job.wake=Rules.SEAL_RESUME.get()*20;
                else job.remain=Math.max(job.remain,Rules.SEAL_RESUME.get()*20);
            }
            Station f=null;
            if(w.getBlockEntity(job.at) instanceof PowerNode node && node.type()==LAST_SEAL &&
                job.seal.equals(node.station.serial) && job.owner.equals(node.owner()))f=node.station;
            if(f!=null)f.sealActive=f.clock()+6;
            if(!job.irreversible){
                if(f==null || job.waves && !f.cassette || !f.live || !f.n.livePort() || f.jam || f.n.allocated<Rules.SEAL_RUN.get()){
                    if(++job.loss>Rules.SEAL_OUTAGE.get()){
                        if(f!=null){f.sealActive=0;f.reset();}
                        end(service,job,"Пуск отменён · нет питания или пульта");continue;
                    }
                    if(job.loss==1)job.notice=-1;
                    job.signal(w,b);setDirty();continue;
                }
                job.loss=0;
            }
            job.signal(w,b);
            if(job.wake>0){job.wake--;continue;}
            if(!job.irreversible){
                job.remain--;setDirty();
                if(job.remain>0)continue;
                // The anchor, its energy-independent offline rule, mandates and loot
                // ledger survive. The core itself needs an ordinary repair.
                if(job.waves){
                    // Physical commit point. Before zero a cancellation leaves the cartridge seated.
                    f.cassette=false;
                    f.n.persist();
                }
                job.irreversible=true;
                if(!b.disabled()){service.store.put(b.disabled(true));service.reflectDevices(service.store.at(job.at));}
                Collapse.onset(w,job.at,job.series);
                if(job.waves && job.ceiling>0)job.collapse.sample(service,service.store.at(job.at),job.struck,job.at,1,true,true);
                job.notice=-1;
                job.signal(w,b);
            }
            job.collapse.resolve(service,service.store.at(job.at),job.id,job.seal,job.struck,job.ceiling,false,job.waves);
            if(job.frame()){job.ready=true;ready.add(job);}
            setDirty();
        }
        // Count attempted roots too, including a stale or vetoed record. A crowded
        // server receives the same global budget as a solo world.
        int budget=Rules.SEAL_BUDGET.get();
        while(!ready.isEmpty() && budget-->0){
            Job job=ready.get(Math.floorMod(turn++,ready.size()));
            var b=service.store.at(job.at);
            if(!job.ready || b==null || !job.originId.equals(b.id()) || !continuing(service,b,job)){
                ready.remove(job);continue;
            }
            Work work=job.queue.peekFirst();
            if(work==null){ready.remove(job);end(service,job,"Распад завершён");continue;}
            if(!Dissolve.loaded(w,work.at())){ready.remove(job);job.sleep();continue;}
            boolean burst=job.elapsed>=job.nextBurst;
            double weight=job.waves?Collapse.mass(w.getBlockState(work.at()).getBlock()):0;
            int removed=Dissolve.take(service,b,work,job.id,job.emitted<3,burst);
            if(removed==0 && !continuing(service,b,job)){
                ready.remove(job);job.sleep();continue;
            }
            job.queue.removeFirst();
            if(removed==0)job.skipped++;
            else{
                job.emitted++;job.removed+=removed;
                if(burst)job.nextBurst=job.elapsed+7;
                if(job.impact && job.ceiling>0)job.collapse.sample(service,b,job.struck,work.at(),weight,job.waves,false);
            }
            if(job.total-job.queue.size()>=job.frameEnd)ready.remove(job);
            setDirty();
            if(job.queue.isEmpty()){
                if(job.elapsed>80 && job.removed>0 && continuing(service,b,job) && Dissolve.loaded(w,job.at)){
                    w.playSound(null,job.at,DeviceSound.event(job.series,EquipmentSeries.Signal.SETTLE),
                        SoundSource.BLOCKS,.74f,1f);
                }
                job.collapse.resolve(service,b,job.id,job.seal,job.struck,job.ceiling,true,job.waves);
                ready.remove(job);
                end(service,job,"Ядро повреждено · сейф сохранён");
            }
        }
    }
    static int lamp(PowerNode n,int alarm){
        if(alarm<=0 || !(n.getLevel() instanceof ServerLevel w))return 0;
        var s=ShelterService.forLevel(w);
        var b=s==null?null:s.store.at(n.getBlockPos());
        if(b==null || !b.owner().equals(n.owner()))return 0;
        var job=at(w).jobs.get(b.id());
        return job!=null && job.alarm()>0?job.wire.lamp(n,alarm):0;
    }
    static int alert(Station seal){
        if(!seal.live || !seal.lit || seal.severity!=2 || seal.jam)return 0;
        var home=seal.service().store.at(seal.at);
        if(home==null)return 0;
        var current=at(seal.level()).jobs.get(home.id());
        return current!=null && current.seal.equals(seal.serial)?current.alarm():0;
    }
    static void step(Station f){
        var home=f.service().store.at(f.at);
        if(home==null || !home.owner().equals(f.n.owner())){f.lit=false;f.severity=0;return;}
        var current=at(f.level()).jobs.get(home.id());
        boolean mine=current!=null && current.seal.equals(f.serial) && current.at.equals(f.at);
        if(mine && !current.asleep && !current.irreversible)current.wire.inspect(f,home);
        f.lit=mine || f.sealActive>f.clock();
        f.severity=mine?2:f.lit?1:0;
        f.sealPaused=mine && (current.loss>0 || current.asleep);
        f.angle=mine?Math.min(31,(Math.max(current.remain,current.wake)+19)/20):0;
    }
    static void use(Station f,ServerPlayer p,ItemStack held){
        if(!f.owner(p)){f.hint(p,"Закрыто");return;}
        var b=f.service().store.at(f.at);
        if(b==null || !b.owner().equals(p.getUUID()) || b.detached()){f.hint(p,"Нужна своя зарегистрированная база");return;}
        var ledger=at(f.level());
        if(held.isEmpty() && !p.isShiftKeyDown() && ledger.active(b) && ledger.cancel(f,p,b))return;
        if(!PracticeBench.previewSeal(p) && !ledger.active(b) && !f.cassette && Part.CASSETTE.clean(held) && held==p.getMainHandItem() && f.n.livePort()){
            held.shrink(1);p.getInventory().setChanged();f.cassette=true;f.n.persist();
            f.n.sound(EquipmentSeries.Signal.CARTRIDGE);
        }
        StationMenu.open(f,p);
    }
}
