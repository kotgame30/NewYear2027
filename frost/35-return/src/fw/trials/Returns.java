package fw.trials;

import com.mojang.logging.LogUtils;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The common loop is server-thread only. One independent clock per location. */
public final class Returns {
    static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static Returns live;
    final ServerLevel world;
    final RunLedger data;
    final EnumMap<Dungeon,Site> sites=new EnumMap<>(Dungeon.class);
    private final EnumSet<Dungeon> mounted=EnumSet.noneOf(Dungeon.class);
    final EnumMap<Dungeon,RestoreJob> jobs=new EnumMap<>(Dungeon.class);
    final Map<UUID,Long> fallen=new HashMap<>();
    private final Map<UUID,Dungeon> last=new HashMap<>();
    // Session-local. A visitor who found a resting dungeon can keep playing
    // elsewhere without polling its timer or subscribing the whole server.
    private final Map<UUID,EnumSet<Dungeon>> interested=new HashMap<>();
    private final Map<UUID,Dungeon> insideResting=new HashMap<>();
    private long nextDelivery;

    private Returns(ServerLevel world){
        this.world=world;
        data=RunLedger.of(world);
        for(Site site:List.of(new fw.theatre.Encore(),new trace.FreshSnow(),new fw.ll.Rekindle())){
            sites.put(site.dungeon(),site);
            jobs.put(site.dungeon(),new RestoreJob());
        }
    }
    static void register(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,Returns::start);
        bus.addListener(EventPriority.LOWEST,Returns::tick);
        bus.addListener((ServerStoppedEvent e)->live=null);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&active(p.serverLevel()))live.arrive(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(live!=null&&e.getEntity() instanceof ServerPlayer p){
                if(active(p.serverLevel()))live.stamp(p);
                live.last.remove(p.getUUID());
                live.interested.remove(p.getUUID());
                live.insideResting.remove(p.getUUID());
            }
        });
        bus.addListener(EventPriority.LOWEST,(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent e)->{
            if(e.getBlocked()&&e.getBlockedDamage()>0&&e.getEntity() instanceof ServerPlayer p&&active(p.serverLevel())
                &&e.getDamageSource().getEntity() instanceof Guarded boss)boss.blockedBy(p);
        });
        bus.addListener((LivingDeathEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&active(p.serverLevel()))
                live.fallen.put(p.getUUID(),live.world.getGameTime());
        });
    }
    static Returns current(){return live;}
    public static boolean active(ServerLevel level){return live!=null&&live.world==level;}
    public static int round(ServerLevel w,Dungeon d){return RunLedger.of(w).entries.get(d).round.number;}
    private static void start(ServerStartedEvent e){
        live=null;
        if(!Boolean.getBoolean("frost.fjord")||!Boolean.getBoolean("frost.snowTheatre"))return;
        live=new Returns(e.getServer().overworld());
        live.mount();
    }
    boolean online(Dungeon d){return mounted.contains(d);}
    // Launch flags alone are not proof that the campaign controller exists.
    // In particular, Snow Theatre runs only on the dedicated campaign server.
    // The glasshouse scoreboard can become available on the first pack tick.
    private void mount(){
        for(var site:sites.values()){
            if(online(site.dungeon())||!site.loaded(world))continue;
            mounted.add(site.dungeon());
            site.importPrevious(world);
            var h=data.entries.get(site.dungeon());
            LOG.info("W11 {} round={} resting={} entries={}",site.dungeon().key,h.round.number,h.round.closed(),h.pages.size());
        }
    }
    /** Pre-W11 saves have no reliable time. Give the cleared site a single
     * empty check, never reissue its existing server trophy. */
    public static void legacy(ServerLevel w,Dungeon d,UUID winner,ItemStack owed){
        if(!active(w))return;
        var db=live.data;
        var h=db.entries.get(d);
        if(h.round.number!=1||!h.round.close(1))return;
        h.historic=true;
        h.champion=winner;
        if(winner!=null){
            var page=h.member(winner);
            page.clears=1;page.pendingPoint=true;
            if(!owed.isEmpty())db.queue(winner,owed);
        }
        db.setDirty();
    }
    /** Optional local discovery. Applies to eligible boss participants only. */
    public static void discovery(Dungeon d,ServerPlayer p){
        if(!active(p.serverLevel())||!live.online(d)||p.isCreative()||p.isSpectator()||!p.isAlive())return;
        var h=live.data.entries.get(d);
        if(h.extra||h.round.closed())return;
        h.extra=true;live.data.setDirty();
        p.sendSystemMessage(Component.literal("§6Тайник найден §8· §fУчастников победы ждёт дополнительная добыча."));
    }
    private ServerPlayer player(UUID id){
        for(var p:world.players())if(id.equals(p.getUUID()))return p;
        return null;
    }
    /** Only the three existing terminal boss transitions call this method. */
    public static boolean victory(Dungeon d,ServerPlayer finisher,Participation team,Predicate<ServerPlayer> admitted){
        if(!active(finisher.serverLevel())||!live.online(d))return false;
        Returns loop=live;
        if(!admitted.test(finisher)||!finisher.isAlive())return true;
        var h=loop.data.entries.get(d);
        if(h.round.closed())return true;
        long tick=loop.world.getGameTime();
        var party=team.rank(finisher.getUUID(),tick,id->{
            ServerPlayer p=loop.player(id);
            return p!=null&&admitted.test(p);
        },id->{
            var p=loop.world.getServer().getPlayerList().getPlayer(id);
            if(p==null)p=loop.player(id);
            return p==null||p.serverLevel()==loop.world&&!p.isSpectator()&&!p.isCreative()
                &&(!p.isAlive()||tick-loop.fallen.getOrDefault(id,-1000L)<=Participation.GRACE);
        });
        if(party.isEmpty()||!h.round.close(System.currentTimeMillis()+d.delay()))return true;
        // The pre-W11 glasshouse had no trophy and recorded no player identity.
        boolean first=h.champion==null&&(!h.historic||d==Dungeon.GLASS);
        if(first)h.champion=party.getFirst();
        for(UUID id:party){
            boolean high=first&&id.equals(h.champion);
            var page=h.member(id);
            boolean discovery=++page.clears==1;
            if(discovery)page.pendingPoint=true;
            Spoils.reserve(loop.world,loop.data,d,id,page,high);
            var p=loop.player(id);
            if(p!=null){
                if(d==Dungeon.LYNX)p.addTag("trace_lynx_won");
                loop.follow(id,d);
                p.sendSystemMessage(Component.literal("§6"+d.boss+" §8· §fПобеда №"+page.clears+
                    (high?" §6· Трофей первой группы":"")+(discovery?" §b· +1 очко навыков":"")));
                p.sendSystemMessage(Component.literal("§7Возвращение через "+d.minutes+" мин, когда все выйдут. §f/dungeons"));
            }
        }
        loop.data.setDirty();
        // Persist the encounter and all outstanding mail before attempting delivery.
        loop.world.getDataStorage().save();
        loop.nextDelivery=tick+1;
        LOG.info("W11 clear {} round={} shares={} first={}",d.key,h.round.number,party.size(),first);
        return true;
    }
    private void stamp(ServerPlayer p){
        if(p.isSpectator()||p.isCreative()||!p.isAlive())return;
        for(var site:sites.values())if(online(site.dungeon())&&site.inside(p.blockPosition())){
            var d=site.dungeon();
            p.getPersistentData().putInt("fw_visit_"+d.key,data.entries.get(d).round.number);
        }
    }
    private void arrive(ServerPlayer p){
        if(p.isSpectator()||p.isCreative()||!p.isAlive())return;
        for(var site:sites.values()){
            Dungeon d=site.dungeon();
            if(!online(d))continue;
            int number=data.entries.get(d).round.number;
            if(number<=1||!site.inside(p.blockPosition())||p.getPersistentData().getInt("fw_visit_"+d.key)==number)continue;
            // Do not trap a reconnect inside a reclosed gate or behind its lock.
            if(relocate(p,d)){
                p.getPersistentData().putInt("fw_visit_"+d.key,number);
                last.put(p.getUUID(),d);
                p.sendSystemMessage(Component.literal("§b"+d.boss+" §7· Начался заход "+number+". Ты снова у входа. §f/dungeons"));
            }
            break;
        }
    }
    private boolean relocate(ServerPlayer p,Dungeon d){
        for(int r=0;r<=5;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            for(int dy:new int[]{0,1,-1,2,-2}){
                var pos=new BlockPos(d.x+x,d.y+dy,d.z+z);
                var b=pos.below();
                if(!world.getBlockState(b).isFaceSturdy(world,b,net.minecraft.core.Direction.UP))continue;
                double nx=pos.getX()+.5,ny=pos.getY()+.01,nz=pos.getZ()+.5;
                var area=p.getBoundingBox().move(nx-p.getX(),ny-p.getY(),nz-p.getZ());
                if(!world.noCollision(p,area)||world.containsAnyLiquid(area))continue;
                p.stopRiding();p.stopFallFlying();p.resetFallDistance();
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                p.teleportTo(world,nx,ny,nz,180,d==Dungeon.THEATRE?6:0);
                return true;
            }
        }
        return false;
    }
    private void follow(UUID id,Dungeon d){
        interested.computeIfAbsent(id,k->EnumSet.noneOf(Dungeon.class)).add(d);
    }
    private void notifyVisitors(Dungeon d,int number){
        for(ServerPlayer p:world.players()){
            var set=interested.get(p.getUUID());
            if(set==null||!set.remove(d))continue;
            if(set.isEmpty())interested.remove(p.getUUID());
            if(!p.isAlive()||p.isSpectator()||p.isCreative())continue;
            p.sendSystemMessage(Component.literal("§6"+d.title+" §8· §aЗаход "+number+" открыт §8· §f/dungeons"));
        }
    }
    private void observe(ServerPlayer p,long now){
        if(!p.isAlive()||p.isRemoved()||p.isSpectator())return;
        stamp(p);
        Dungeon near=null,resting=null;
        UUID id=p.getUUID();
        for(var site:sites.values()){
            Dungeon d=site.dungeon();
            if(!online(d))continue;
            if(p.distanceToSqr(d.x+.5,d.y,d.z+.5)<=12*12)near=d;
            if(data.entries.get(d).round.closed()&&site.inside(p.blockPosition()))resting=d;
        }
        if(resting!=null){
            insideResting.put(id,resting);
            follow(id,resting);
        }else{
            Dungeon previous=insideResting.remove(id);
            if(previous!=null&&data.entries.get(previous).round.closed())
                p.displayClientMessage(Component.literal("§aТы снаружи §8· §f"+previous.title),true);
        }
        if(near==null){last.remove(p.getUUID());return;}
        if(last.put(p.getUUID(),near)!=near){
            var r=data.entries.get(near).round;
            p.sendSystemMessage(Component.literal("§6"+near.title+" §8· §f"+state(near,now)+" §8· §7/dungeons"));
            if(r.closed()){
                follow(id,near);
                if(resting==near)p.sendSystemMessage(Component.literal("§7Для обновления выйдите за пределы подземелья."));
            }
        }
    }
    String state(Dungeon site,long now){
        if(!online(site))return "Вне кампании";
        var r=data.entries.get(site).round;
        if(!r.closed())return "Заход "+r.number+" открыт";
        int t=r.seconds(now);
        if(t>0)return "Отдых · "+t/60+" мин "+t%60+" с";
        return occupied(site)?"Все должны выйти":"Подготовка захода "+(r.number+1);
    }
    boolean occupied(Dungeon d){
        var adapter=sites.get(d);
        for(var p:world.players())if(adapter.inside(p.blockPosition()))return true;
        return false;
    }
    private static void tick(ServerTickEvent.Post e){
        if(live==null||live.world!=e.getServer().overworld()||groundwork.Integrated.freezes(live.world))return;
        live.advance(System.currentTimeMillis());
    }
    private void advance(long now){
        long tick=world.getGameTime();
        if(tick%20==0){
            if(mounted.size()!=sites.size())mount();
            fallen.values().removeIf(t->tick-t>Participation.GRACE);
            for(ServerPlayer p:world.players())observe(p,now);
        }
        if(tick>=nextDelivery){
            nextDelivery=tick+20;
            boolean save=false;
            for(ServerPlayer p:world.players())if(Spoils.deliver(p,data))save=true;
            if(save){
                // Save the inventory and its matching receipt first. If interrupted,
                // the older world queue can safely discard the already-credited serial.
                world.getServer().getPlayerList().saveAll();
                world.getDataStorage().save();
            }
        }
        for(var site:sites.values()){
            Dungeon d=site.dungeon();
            if(!online(d))continue;
            var r=data.entries.get(d).round;
            if(!r.closed())continue;
            var job=jobs.get(d);
            if(!r.mayTurn(now,occupied(d))){
                if(job.preparing())job.cancel(world);
                continue;
            }
            if(!job.ready(world,site))continue;
            try{
                if(occupied(d))continue;
                site.restore(world,r.number+1);
                data.entries.get(d).extra=false;
                r.reopen();
                data.setDirty();
                world.getDataStorage().save();
                notifyVisitors(d,r.number);
                LOG.info("W11 ready {} round={}",d.key,r.number);
            }finally{job.cancel(world);}
            break;
        }
    }
}
