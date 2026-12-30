package fw.season;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;

/** Read-only checks on the server thread, only for a proposed break. No client receives
 * the reason for another player's veto. Unknown integration shapes fail closed. */
final class BreakSafety {
    private BreakSafety(){}
    private static boolean present(String id){return ModList.get().isLoaded(id);}
    // A party cannot tell whether an individual has cargo. The operator can distinguish
    // an unbound counter from a correctly configured but currently busy campaign.
    static String desk(MinecraftServer server){
        if(!present("frostdeath"))return "ABSENT";
        if(!server.isSameThread())return "CHECK";
        try{
            var link=Class.forName("frostdeath.Contraband",false,BreakSafety.class.getClassLoader());
            if(Cargo.legacy())return "LEGACY";
            var found=link.getMethod("find",MinecraftServer.class).invoke(null,server);
            if(found instanceof Optional<?> value)return value.isPresent()?"READY":"PENDING";
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){
            return "CHECK";
        }
        return "CHECK";
    }
    static boolean clear(MinecraftServer server,List<ServerPlayer> players){
        if(!server.isSameThread() || players.size()!=6 || !Season.running(server) ||
            groundwork.CampaignLine.occupied(server) || Season.conflicts(1500))return false;
        for(var p:players)if(!player(p))return false;
        try {
            if(present("travelersbackpack")&&!PackSlot.supported())return false;
            if(present("frostmarket")&&!Market.free(server,players))return false;
            if(present("frostdeath")&&!Cargo.free(players))return false;
            if(present("frostbases")&&!Shelters.free(server,players))return false;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){
            Season.warn("T10");
            return false;
        }
        return true;
    }
    private static boolean player(ServerPlayer p){
        if(!Season.active(p) || p.isSleeping() || p.isPassenger() || p.isVehicle() || p.isChangingDimension() ||
            p.isOnPortalCooldown() || p.portalProcess!=null || p.isUsingItem() || p.isOnFire() || p.isInPowderSnow ||
            p.getTicksFrozen()>0 || p.hurtTime>0 || !p.onGround() || p.getHealth()<8 || p.getFoodData().getFoodLevel()<3 ||
            p.getAirSupply()<p.getMaxAirSupply() || p.isInWaterOrBubble() || p.isInLava() || p.fallDistance>0 ||
            p.hasEffect(MobEffects.WITHER) || p.hasEffect(MobEffects.POISON) || p.hasEffect(MobEffects.LEVITATION) ||
            p.hasEffect(MobEffects.RAID_OMEN) || p.isFallFlying() || p.isAutoSpinAttack() ||
            p.containerMenu!=p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty())return false;
        var level=p.serverLevel();
        if(level.isRaided(p.blockPosition()) || RouteGuard.closedRoute(level,p.position()) || !safeExit(level,p.position()))return false;
        if(!level.getEntitiesOfClass(Monster.class,p.getBoundingBox().inflate(20),
            m->m.isAlive() && (m.getTarget()==p || m.distanceToSqr(p)<25)).isEmpty())return false;
        if(!level.getEntitiesOfClass(ThrownEnderpearl.class,p.getBoundingBox().inflate(96),q->q.getOwner()==p).isEmpty())return false;
        return true;
    }
    private static boolean hazard(ServerLevel w,BlockPos pos){
        var b=w.getBlockState(pos);
        return !b.getFluidState().isEmpty() || b.is(Blocks.CACTUS) || b.is(Blocks.MAGMA_BLOCK) ||
            b.is(Blocks.POWDER_SNOW) || b.is(Blocks.FIRE) || b.is(Blocks.SOUL_FIRE) ||
            b.is(Blocks.WITHER_ROSE) || b.is(Blocks.SWEET_BERRY_BUSH) || b.is(Blocks.END_GATEWAY) ||
            b.is(Blocks.NETHER_PORTAL) || b.is(Blocks.END_PORTAL) || CampfireBlock.isLitCampfire(b);
    }
    static boolean safeExit(ServerLevel level,Vec3 v){
        var pos=BlockPos.containing(v);
        var floor=BlockPos.containing(v.x,v.y-.05,v.z);
        var feet=new AABB(v.x-.299,v.y-.10,v.z-.299,v.x+.299,v.y+.01,v.z+.299);
        if(level!=level.getServer().overworld() || !level.isInWorldBounds(pos.above()) ||
            !level.getWorldBorder().isWithinBounds(feet) || hazard(level,pos) || hazard(level,pos.above()) ||
            hazard(level,floor) || !level.getBlockCollisions(null,feet).iterator().hasNext())return false;
        if(level.isRaided(pos))return false;
        if(!level.getEntitiesOfClass(Monster.class,feet.inflate(5,3,5),m->m.isAlive()&&m.distanceToSqr(v)<25).isEmpty())return false;
        return !RouteGuard.closedRoute(level,v) || !level.canSeeSky(pos.above());
    }

    // The pinned companion builds expose only part of their readiness state publicly.
    // These are exact, read-only adapters to those builds. A missing member vetoes the break.
    private static Object field(Object owner,String name)throws ReflectiveOperationException {
        Class<?> type=owner instanceof Class<?> c ? c : owner.getClass();
        Field field=type.getDeclaredField(name);
        if(!field.trySetAccessible())throw new IllegalAccessException(name);
        return field.get(owner instanceof Class<?>?null:owner);
    }
    private static Object call(Object owner,String name,Class<?> parameter,Object value)throws ReflectiveOperationException {
        Class<?> type=owner instanceof Class<?> c ? c : owner.getClass();
        Method method=parameter==null?type.getDeclaredMethod(name):type.getDeclaredMethod(name,parameter);
        if(!method.trySetAccessible())throw new IllegalAccessException(name);
        return method.invoke(owner instanceof Class<?>?null:owner,parameter==null?new Object[0]:new Object[]{value});
    }
    private static Object get(Object owner,String name)throws ReflectiveOperationException{return call(owner,name,null,null);}
    private static boolean empty(Object owner,String name)throws ReflectiveOperationException{
        var v=field(owner,name);
        return (v instanceof Map<?,?> m&&m.isEmpty())||(v instanceof Collection<?> c&&c.isEmpty());
    }
    private static final class Market {
        static boolean free(MinecraftServer server,List<ServerPlayer> players)throws ReflectiveOperationException {
            var cash=fw.market.MarketCash.find(server);
            if(cash==null)return false;
            var trade=Class.forName("fw.market.Trade");
            var page=Class.forName("fw.market.Page");
            if(!empty(trade,"active") || !empty(trade,"requests"))return false;
            for(var p:players)if(!cash.ready(p.getUUID()) || (boolean)call(page,"busy",ServerPlayer.class,p))return false;
            return true;
        }
    }
    private static final class Cargo {
        static boolean legacy(){
            return ModList.get().getModContainerById("frostdeath")
                .map(c->"0.8.0-A".equalsIgnoreCase(c.getModInfo().getVersion().toString())).orElse(false);
        }
        static boolean free(List<ServerPlayer> players)throws ReflectiveOperationException {
            // Newer companion builds expose a read-only public mask. Any bit, including unknown
            // flags from a later version, means the party is not ready to leave survival.
            var contract=Class.forName("frostdeath.Contraband");
            try {
                var state=contract.getMethod("activity",ServerPlayer.class);
                if(state.getReturnType()!=int.class || !Modifier.isStatic(state.getModifiers()))return false;
                for(var p:players)if((int)state.invoke(null,p)!=0)return false;
                return true;
            }catch(NoSuchMethodException absent){
                // Only 0.8.0-A was certified with the original field adapter.
                if(!legacy())throw absent;
            }
            var service=field(Class.forName("frostdeath.FrostDeath"),"current");
            if(service==null)return false;
            var ledger=field(service,"ledger");
            var road=field(service,"shipping");
            if(!(boolean)get(ledger,"ready") || (boolean)get(ledger,"active") ||
                !empty(field(road,"workshop"),"running") || (boolean)get(field(road,"move"),"blocked"))return false;
            var dispatch=Class.forName("frostdeath.Dispatch");
            for(var lot:(Collection<?>)get(ledger,"all")){
                if((boolean)call(dispatch,"pending",lot.getClass(),lot) ||
                    (int)call(dispatch,"phase",lot.getClass(),lot)==9)return false;
            }
            var garage=field(road,"garage");
            for(var p:players)if(call(service,"session",ServerPlayer.class,p)!=null ||
                (long)call(garage,"remaining",ServerPlayer.class,p)>0)return false;
            return true;
        }
    }
    private static final class Shelters {
        static boolean free(MinecraftServer server,List<ServerPlayer> players)throws ReflectiveOperationException {
            var state=call(Class.forName("frostbases.ShelterService"),"forLevel",Level.class,server.overworld());
            if(state==null || (boolean)get(state,"paused") || !empty(field(state,"vaults"),"attempts"))return false;
            var store=field(state,"store");
            for(var p:players){
                var base=call(store,"at",BlockPos.class,p.blockPosition());
                if(base!=null&&!p.getUUID().equals(get(base,"owner")))return false;
            }
            return true;
        }
    }
}
