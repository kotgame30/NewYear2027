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

/** A paid, deliberate decision by a present human owner. Only a snapshot of
 * witnessed private placements ever becomes a work list. No chunk tickets, no
 * damage, drops, item lookup, signal input or replay after a replacement. */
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
        boolean irreversible,asleep;
        final ArrayDeque<Work> queue=new ArrayDeque<>();
        final ServerBossEvent beacon=new ServerBossEvent(Component.empty(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.NOTCHED_10);
        int notice=-1;
        boolean ready;
        void sleep(){
            if(!asleep){beacon.removeAllPlayers();asleep=true;notice=-1;}
        }
        void signal(ServerLevel w,Base b){
            if(w.getGameTime()%10!=0 && notice>=0)return;
            AABB box=new AABB(b.min()).minmax(new AABB(b.max())).inflate(Rules.SEAL_ALARM.get());
            for(var p:List.copyOf(beacon.getPlayers()))if(p.level()!=w || !box.contains(p.position()))beacon.removePlayer(p);
            for(var p:w.players())if(box.contains(p.position()) && !beacon.getPlayers().contains(p))beacon.addPlayer(p);
            int seconds=(Math.max(remain,wake)+19)/20;
            String name=loss>0?"Печать · пропало питание":wake>0?"Эвакуация · возобновление через "+seconds+" с":
                irreversible?"Распад убежища · отходите":"Самоуничтожение базы через "+seconds+" с · покиньте здание";
            beacon.setName(Component.literal(name));
            beacon.setProgress(Math.clamp(irreversible?(float)queue.size()/Math.max(1,total):
                (float)remain/(Rules.SEAL_WAIT.get()*20),0f,1f));
            if(notice!=seconds && (seconds<=10 || seconds%5==0 || notice<0)){
                w.playSound(null,at,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,1f,seconds>10?.61f:.87f);
            }
            notice=seconds;
            w.sendParticles(ParticleTypes.END_ROD,at.getX()+.5,at.getY()+.87,at.getZ()+.5,4,.17,.22,.17,.031);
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

    /** Unpaid draft is scoped to a single menu. Closing the menu does not start anything. */
    static final class Draft {
        private UUID owner,base,device;
        private int radius,height,slot,structures,machines;
        private long finish,timeout,touched=-100;
        private String fail="";
        private final ArrayList<Work> list=new ArrayList<>();
        private void reset(){list.clear();owner=base=device=null;finish=timeout=0;structures=machines=0;}
        private boolean reject(String reason){reset();fail=reason;return false;}
        private boolean site(Station f,Base home,ServerPlayer p){
            if(!f.owner(p) || f.type!=LAST_SEAL || !available(f.service(),home) ||
                !home.owner().equals(p.getUUID()) || f.service().reserved(f.at) || !f.n.livePort() ||
                f.level().getBlockEntity(f.at)!=f.n)return reject("Только хозяин на своей действующей базе");
            if(!f.live || f.jam)return reject("Подайте питание на печать");
            var proof=BuildLedger.get(f.level(),f.at);
            if(proof==null || proof.part() || !proof.base().equals(home.id()) || !f.n.getBlockState().is(proof.material()))
                return reject("Установите печать после регистрации");
            if(!present(f.level(),home))return reject("Часть базы вне работающих чанков");
            var hand=p.getMainHandItem();
            if(!hand.is(Items.ENDER_EYE) || !VaultActions.depositable(hand) || hand.getCount()<Rules.SEAL_PRICE.get())
                return reject("В основную руку · око Эндера × "+Rules.SEAL_PRICE.get());
            if(base!=null && (!owner.equals(p.getUUID()) || !device.equals(f.serial) || !base.equals(home.id()) ||
                radius!=home.radius() || height!=home.height() || p.getInventory().selected!=slot || f.clock()>timeout))
                return reject("Условия изменились · повторите осмотр");
            return true;
        }
        private boolean collect(Station f,Base b,ServerPlayer p){
            if(f.clock()-touched<30)return false;
            reset();touched=f.clock();fail="";
            if(!site(f,b,p))return false;
            var min=b.min();var max=b.max();
            var trim=new ArrayList<Work>();
            var gear=new ArrayList<Work>();
            var walls=new ArrayList<Work>();
            var panel=new ArrayList<Work>();
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++){
                var chunk=f.level().getChunkSource().getChunkNow(x,z);
                if(chunk==null)return reject("Подойдите к центру базы");
                BuildLedger.visit(chunk,b,(key,proof)->{
                    var item=new Work(key,proof.serial());
                    if(key==f.at.asLong())panel.add(item);
                    else if(proof.material() instanceof PowerBlock)gear.add(item);
                    else if(Dissolve.trim(proof.material()))trim.add(item);
                    else walls.add(item);
                });
            }
            list.addAll(trim);list.addAll(gear);list.addAll(walls);list.addAll(panel);
            if(panel.size()!=1 || list.size()<2 || list.size()>CAP)return reject("Нет других личных построек под печатью");
            structures=walls.size()+trim.size();machines=gear.size()+1;
            base=b.id();owner=b.owner();device=f.serial;slot=p.getInventory().selected;
            radius=b.radius();height=b.height();
            finish=f.service().store.until(Rules.SEAL_ARM.get()*20L);timeout=finish+300;
            f.sealActive=f.clock()+8;
            f.n.sound(EquipmentSeries.Signal.LATCH);
            return true;
        }
        boolean click(Station f,ServerPlayer p,int action){
            var ledger=at(f.level());var b=f.service().store.at(f.at);
            if(action==StationMenu.ABORT){
                if(ledger.active(b))return ledger.cancel(f,p,b);
                reset();fail="Подготовка отменена";return true;
            }
            if(ledger.active(b))return false;
            if(action==StationMenu.CENSUS)return collect(f,b,p);
            if(action!=StationMenu.ACCEPT || base==null || f.clock()<finish || !site(f,b,p))return false;
            var job=new Job();
            job.id=UUID.randomUUID();job.at=f.at;job.originId=b.id();job.owner=b.owner();job.seal=f.serial;
            job.radius=radius;job.height=height;job.queue.addAll(list);job.total=list.size();
            job.remain=Rules.SEAL_WAIT.get()*20;
            if(ledger.jobs.putIfAbsent(base,job)!=null)return false;
            ledger.setDirty();
            p.getMainHandItem().shrink(Rules.SEAL_PRICE.get());
            p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            reset();fail="";job.signal(f.level(),b);f.n.sound(EquipmentSeries.Signal.EVACUATION);
            f.hint(p,"Отсчёт начался · отмена по печати до нуля");
            return true;
        }
        void read(CompoundTag out,Station f,ServerPlayer p){
            var b=f.service().store.at(f.at);
            var ledger=at(f.level());
            if(b!=null && ledger.active(b) && b.owner().equals(p.getUUID())){
                var job=ledger.jobs.get(b.id());
                out.putInt("stage",job.irreversible?3:2);
                out.putInt("seconds",(Math.max(job.remain,job.wake)+19)/20);
                out.putInt("left",job.queue.size());out.putInt("all",job.total);
                out.putString("reason",job.asleep?"Приостановлено · нет людей или чанков":
                    job.loss>0?"Нет питания · возможна отмена":job.irreversible?"Точка отмены пройдена":"Покиньте объём убежища");
                reset();return;
            }
            if(base!=null && site(f,b,p)){
                f.sealActive=f.clock()+8;
                out.putInt("stage",1);out.putInt("walls",structures);out.putInt("gear",machines);
                out.putInt("seconds",Math.max(0,(int)((finish-f.clock()+19)/20)));
            }
            out.putString("reason",fail);
            out.putInt("price",Rules.SEAL_PRICE.get());out.putInt("evacuate",Rules.SEAL_WAIT.get());
            out.putInt("run",Rules.SEAL_RUN.get());
        }
    }

    private boolean cancel(Station f,ServerPlayer p,Base b){
        var job=jobs.get(b.id());
        if(job==null || job.irreversible || !b.owner().equals(p.getUUID()) || !f.owner(p) ||
            !job.seal.equals(f.serial) || !job.at.equals(f.at))return false;
        end(f.service(),job,"Самоуничтожение отменено · око не возвращается");
        f.n.sound(EquipmentSeries.Signal.OFF);
        return true;
    }
    private void end(ShelterService service,Job job,String reason){
        job.beacon.removeAllPlayers();job.ready=false;
        jobs.remove(job.originId,job);setDirty();
        var p=service.world().getServer().getPlayerList().getPlayer(job.owner);
        if(p!=null)ShelterService.hint(p,reason);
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
                end(service,job,"Печать погасла · границы недействительны");continue;
            }
            if(!available(service,b) || !present(w,b)){job.sleep();continue;}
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
                if(f==null || !f.live || !f.n.livePort() || f.jam || f.n.allocated<Rules.SEAL_RUN.get()){
                    if(++job.loss>Rules.SEAL_OUTAGE.get()){
                        end(service,job,"Печать сорвана · питание или прибор потеряны");continue;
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
                job.irreversible=true;
                if(!b.disabled()){service.store.put(b.disabled(true));service.reflectDevices(service.store.at(job.at));}
                w.playSound(null,job.at,SoundEvents.BEACON_DEACTIVATE,SoundSource.BLOCKS,1,.65f);
            }
            job.ready=true;ready.add(job);
        }
        // Count attempted roots too, including a stale or vetoed record. A crowded
        // server receives the same global budget as a solo world.
        int budget=Rules.SEAL_BUDGET.get();
        while(!ready.isEmpty() && budget-->0){
            Job job=ready.get(Math.floorMod(turn++,ready.size()));
            var b=service.store.at(job.at);
            if(!job.ready || b==null || !job.originId.equals(b.id()) || !available(service,b)){
                ready.remove(job);continue;
            }
            Work work=job.queue.peekFirst();
            if(work==null){ready.remove(job);end(service,job,"Распад завершён");continue;}
            if(!Dissolve.loaded(w,work.at())){ready.remove(job);job.sleep();continue;}
            int removed=Dissolve.take(service,b,work,job.id);
            job.queue.removeFirst();
            if(removed==0)job.skipped++;
            else job.removed+=removed;
            setDirty();
            if(job.queue.isEmpty()){
                ready.remove(job);
                end(service,job,"Утрачено блоков · "+job.removed+"   Исключено · "+job.skipped+"   Сейф и ядро сохранены");
            }
        }
    }
    static void step(Station f){
        var home=f.service().store.at(f.at);
        if(home==null || !home.owner().equals(f.n.owner())){f.lit=false;f.severity=0;return;}
        var current=at(f.level()).jobs.get(home.id());
        boolean mine=current!=null && current.seal.equals(f.serial) && current.at.equals(f.at);
        f.lit=mine || f.sealActive>f.clock();
        f.severity=mine?2:f.lit?1:0;
        f.angle=mine?Math.min(31,(current.remain+19)/20):0;
    }
    static void use(Station f,ServerPlayer p,ItemStack held){
        if(!f.owner(p)){f.hint(p,"Закрыто");return;}
        var b=f.service().store.at(f.at);
        if(b==null || !b.owner().equals(p.getUUID()) || b.detached()){f.hint(p,"Нужна своя зарегистрированная база");return;}
        var ledger=at(f.level());
        if(held.isEmpty() && !p.isShiftKeyDown() && ledger.active(b) && ledger.cancel(f,p,b))return;
        StationMenu.open(f,p);
    }
}
