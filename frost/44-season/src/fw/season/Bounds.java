package fw.season;

import groundwork.Integrated;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** W07. The stock border is authoritative. Never treat a temporary room as a survival destination. */
public final class Bounds {
    private static volatile MinecraftServer campaign;
    private record Landing(Vec3 feet,UUID mount,Vec3 at){}
    private final Map<UUID,Landing> last=new HashMap<>();
    private boolean returning;
    static void install(){
        var handler=new Bounds();
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,handler::start);
        bus.addListener(EventPriority.LOWEST,handler::stop);
        bus.addListener(EventPriority.HIGHEST,handler::tick);
        bus.addListener(EventPriority.HIGHEST,handler::spawn);
        bus.addListener(EventPriority.HIGHEST,handler::travel);
        bus.addListener(EventPriority.HIGHEST,handler::projectile);
        bus.addListener(EventPriority.HIGHEST,handler::join);
        bus.addListener(EventPriority.HIGHEST,handler::logout);
        bus.addListener(EventPriority.HIGHEST,handler::respawn);
        bus.addListener(EventPriority.HIGHEST,handler::changed);
        bus.addListener(EventPriority.HIGHEST,handler::anchor);
        bus.addListener(EventPriority.HIGHEST,handler::frame);
        bus.addListener(EventPriority.LOWEST,handler::teleport);
    }
    private void start(ServerStartedEvent e){
        MinecraftServer s=e.getServer();
        if(!s.isDedicatedServer()||Boolean.getBoolean("frost.lodge")||Boolean.getBoolean("frost.season.off")||
            !Integrated.privateAwards())return;
        campaign=s;
        privacy(s);
        System.out.println("FW30 W07 READY");
    }
    private void privacy(MinecraftServer s){
        var rules=s.overworld().getGameRules();
        if(!rules.getBoolean(GameRules.RULE_REDUCEDDEBUGINFO))rules.getRule(GameRules.RULE_REDUCEDDEBUGINFO).set(true,s);
        if(rules.getBoolean(GameRules.RULE_ANNOUNCE_ADVANCEMENTS))rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false,s);
    }
    private void stop(ServerStoppingEvent e){
        if(campaign==e.getServer())campaign=null;
        last.clear();
    }
    public static boolean campaign(Level level){
        return level instanceof ServerLevel world && world.getServer()==campaign;
    }
    private static boolean closed(ResourceKey<Level> key){return key==Level.NETHER||key==Level.END;}
    public static boolean guardPortal(Level level,Portal portal){
        return campaign(level)&&(portal==Blocks.NETHER_PORTAL||portal==Blocks.END_PORTAL);
    }
    private static Limits box(ServerLevel level){
        var b=level.getWorldBorder();
        return new Limits(b.getMinX(),b.getMaxX(),b.getMinZ(),b.getMaxZ(),level.getMinBuildHeight(),level.getMaxBuildHeight());
    }
    public static boolean deny(ServerLevel level,double x,double y,double z,double width){
        if(!campaign(level))return false;
        if(closed(level.dimension()))return true;
        return level.dimension()==Level.OVERWORLD&&!box(level).target(x,y,z,Math.max(.3,width*.5));
    }
    private void spawn(BlockEvent.PortalSpawnEvent e){
        if(e.getLevel() instanceof ServerLevel world && campaign(world) && world.dimension()==Level.OVERWORLD)e.setCanceled(true);
    }
    private void travel(EntityTravelToDimensionEvent e){
        if(campaign(e.getEntity().level()) && closed(e.getDimension()))e.setCanceled(true);
    }
    private void frame(PlayerInteractEvent.RightClickBlock e){
        if(e.getLevel() instanceof ServerLevel world && campaign(world) && world.dimension()==Level.OVERWORLD &&
           e.getItemStack().is(Items.ENDER_EYE)&&world.getBlockState(e.getPos()).is(Blocks.END_PORTAL_FRAME)){
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
        }
    }
    private void anchor(PlayerSetSpawnEvent e){
        if(!campaign(e.getEntity().level())||e.getNewSpawn()==null)return;
        if(invalidHome(e.getSpawnLevel(),e.getNewSpawn()))e.setCanceled(true);
    }
    private boolean invalidHome(ResourceKey<Level> level,BlockPos pos){
        return closed(level)||level==Level.OVERWORLD && pos!=null &&
            !box(campaign.overworld()).target(pos.getX()+.5,pos.getY(),pos.getZ()+.5,.3);
    }
    private void projectile(ProjectileImpactEvent e){
        if(!(e.getProjectile() instanceof ThrownEnderpearl pearl)||!(pearl.level() instanceof ServerLevel l)||
            !campaign(l)||l.dimension()!=Level.OVERWORLD)return;
        Vec3 at=e.getRayTraceResult().getLocation();
        if(deny(l,at.x,at.y,at.z,.60)){
            e.setCanceled(true);
            pearl.discard();
        }
    }
    private void teleport(EntityTeleportEvent e){
        Entity who=e.getEntity();
        if(!(who.level() instanceof ServerLevel level)||!campaign(level)||level.dimension()!=Level.OVERWORLD)return;
        if((who instanceof ServerPlayer || who.isVehicle())&&
           deny(level,e.getTargetX(),e.getTargetY(),e.getTargetZ(),who.getBbWidth()))e.setCanceled(true);
    }
    private void join(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)entered(p);}
    private void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)entered(p);}
    private void changed(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)entered(p);}
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){last.remove(e.getEntity().getUUID());}
    private void entered(ServerPlayer p){
        if(!campaign(p.level())||returning)return;
        last.remove(p.getUUID());
        if(invalidHome(p.getRespawnDimension(),p.getRespawnPosition()))
            p.setRespawnPosition(Level.OVERWORLD,null,0,false,false);
        if(p.connection!=null&&p.isAlive())ensure(p,box(campaign.overworld()));
    }
    private static boolean loaded(ServerLevel w,BlockPos b){
        return w.getChunkSource().hasChunk(b.getX()>>4,b.getZ()>>4);
    }
    private static boolean safe(ServerLevel w,Vec3 v,Entity body,boolean water){
        BlockPos at=BlockPos.containing(v);
        if(!loaded(w,at)||!w.isInWorldBounds(at.above(2)))return false;
        double r=body.getBbWidth()*.5;
        var bb=new AABB(v.x-r,v.y,v.z-r,v.x+r,v.y+body.getBbHeight()+.02,v.z+r);
        if(!loaded(w,BlockPos.containing(bb.minX,v.y,bb.minZ))||!loaded(w,BlockPos.containing(bb.maxX,v.y,bb.maxZ)))return false;
        var floor=at.below();
        var state=w.getBlockState(floor);
        if(!(water&&!state.getFluidState().isEmpty()&&state.is(Blocks.WATER)) &&
           (!state.isFaceSturdy(w,floor,Direction.UP)||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)||
            state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE)||!state.getFluidState().isEmpty()))return false;
        if(!water && (!w.isEmptyBlock(at)||!w.isEmptyBlock(at.above())))return false;
        if(water){
            // A rollback target on water must be at the surface. Block-centred coordinates
            // below the waterline gradually sink a client-steered boat under repeated contact.
            if(!w.getFluidState(at.above()).isEmpty() || w.getBlockState(at).is(Blocks.LAVA))return false;
            if(!w.getFluidState(at).isEmpty() && (!state.is(Blocks.WATER) || v.y-at.getY()<.4))return false;
        }
        return !w.getBlockCollisions(body,bb).iterator().hasNext();
    }
    private static Vec3 nearby(ServerLevel w,Limits limit,Entity body,Vec3 origin,int radius){
        double r=body.getBbWidth()*.5;
        var mid=BlockPos.containing(limit.keepX(origin.x,r),Math.clamp(origin.y,limit.bottom()+1,limit.top()-3),limit.keepZ(origin.z,r));
        for(int d=0;d<=radius;d++)for(int x=-d;x<=d;x++)for(int z=-d;z<=d;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=d)continue;
            for(int y:new int[]{0,1,-1,2,-2}){
                Vec3 dest=Vec3.atBottomCenterOf(mid.offset(x,y,z));
                if(limit.target(dest.x,dest.y,dest.z,r)&&safe(w,dest,body,body instanceof Boat))return dest;
            }
        }
        return null;
    }
    private void tick(ServerTickEvent.Post e){
        if(e.getServer()!=campaign)return;
        if(campaign.getTickCount()%200==0)privacy(campaign);
        Limits lim=box(campaign.overworld());
        for(var p:List.copyOf(campaign.getPlayerList().getPlayers()))
            if(p.isAlive()&&!p.isRemoved()&&!p.hasDisconnected())ensure(p,lim);
    }
    private void ensure(ServerPlayer p,Limits lim){
        if(returning)return;
        boolean old=closed(p.level().dimension());
        if(!old && p.level().dimension()!=Level.OVERWORLD)return;
        ServerLevel w=campaign.overworld();
        Entity root=p.getRootVehicle();
        double margin=root.getBbWidth()*.5;
        boolean rider=root!=p;
        if(!old && lim.covers(p.getX(),p.getZ(),.30)&&lim.covers(root.getX(),root.getZ(),margin)){
            if((p.tickCount%5)==0 && (root.onGround()||root instanceof Boat&&root.isInWater()) &&
                lim.covers(root.getX(),root.getZ(),margin+.5) && safe(w,root.position(),root,rider&&root instanceof Boat))
                last.put(p.getUUID(),new Landing(p.position(),rider?root.getUUID():null,root.position()));
            return;
        }
        returning=true;
        try{
            Landing previous=last.remove(p.getUUID());
            Vec3 v=null;
            boolean usable=!old && previous!=null && previous.at.distanceToSqr(root.position())<32*32 &&
                lim.covers(previous.at.x,previous.at.z,margin) && safe(w,previous.at,root,rider&&root instanceof Boat);
            if(!old&&rider&&root instanceof Boat){
                // Clamp only the offending axis. Keep the fractional height of a floating hull.
                Vec3 here=root.position();
                var slide=new Vec3(lim.keepX(here.x,margin),here.y,lim.keepZ(here.z,margin));
                if(lim.target(slide.x,slide.y,slide.z,margin)&&here.distanceToSqr(slide)<=16&&safe(w,slide,root,true))v=slide;
            }
            if(v==null && usable && (rider?root.getUUID().equals(previous.mount):previous.mount==null))v=previous.at;
            if(v==null&&!old)v=nearby(w,lim,root,root.position(),4);
            if(rider&&v!=null){
                root.setDeltaMovement(Vec3.ZERO);
                root.teleportTo(v.x,v.y,v.z);
                for(var passenger:root.getPassengers())root.positionRider(passenger);
                // The driver predicts motion independently. Correct the controller too,
                // or its next packet carries the vehicle straight past the border again.
                if(root.getControllingPassenger() instanceof ServerPlayer driver && driver.connection!=null){
                    driver.connection.send(new ClientboundSetEntityMotionPacket(root));
                    driver.connection.send(new ClientboundMoveVehiclePacket(root));
                }
                if(p.isPassenger()&&lim.covers(p.getX(),p.getZ(),.3))return;
            }
            if(rider)p.stopRiding();
            if(v==null||rider&&!safe(w,v,p,false)){
                BlockPos home=w.getSharedSpawnPos();
                w.getChunkAt(home);
                v=nearby(w,lim,p,Vec3.atBottomCenterOf(home),7);
            }
            if(v==null){
                p.connection.disconnect(Component.literal("На площади нет безопасного места. Сообщи организатору."));
                Season.warn("B04");
                return;
            }
            if(p.teleportTo(w,v.x,v.y,v.z,Set.of(),p.getYRot(),p.getXRot())){
                p.setDeltaMovement(Vec3.ZERO);
                p.resetFallDistance();
                p.setPortalCooldown();
                p.displayClientMessage(Component.literal("Ты снова в пределах карты."),true);
            }else Season.warn("B05");
        }finally{returning=false;}
    }
}
