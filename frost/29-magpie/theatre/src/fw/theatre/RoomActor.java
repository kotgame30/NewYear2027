package fw.theatre;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Trial mobs are deliberately unbound. A bound actor never consults the trial coordinates or loan kit. */
abstract class RoomActor extends PathfinderMob {
    RoomFights.Slot slot;
    abstract boolean trialOwner(UUID id);
    private UUID focus;
    private long impact=-1000;
    private boolean heavy;

    /** Spread out only the windups aimed at the same guest. A committed swing
     * resolves normally even if another guest steps into it. No shared immunity. */
    final boolean windup(ServerPlayer guest,int lead,boolean power){
        if(slot==null)return true;
        long tick=guest.serverLevel().getGameTime()+lead;
        for(var other:slot.room.cast){
            if(other==slot||!(other.actor instanceof RoomActor m)||!m.isAlive()||
               !guest.getUUID().equals(m.focus))continue;
            if(!CallSheet.clear(tick-m.impact,power,m.heavy))return false;
        }
        impact=tick;heavy=power;
        return true;
    }

    RoomActor(EntityType<? extends PathfinderMob> type, Level level){super(type,level);}
    /** The model is already present while the room is dormant. No path search, push or combat tick. */
    final boolean dormant(){
        return slot!=null&&!slot.room.running&&!pursuing()&&isAlive()&&!level().isClientSide;
    }
    final boolean pursuing(){return focus!=null;}
    final void restAtDoor(){
        focus=null;impact=-1000;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setNoAi(true);
        // Keep injury and position on departure. Cancel any attack before a new visitor enters.
        int delay=slot.part.delay();
        if(this instanceof Ragling m){m.state("idle");m.wait=Math.max(m.wait,delay);}
        if(this instanceof StageMob m){m.state("idle");m.wait=Math.max(m.wait,delay);}
        if(this instanceof Threader m){m.state("idle");m.wait=Math.max(m.wait,delay);}
    }
    @Override public boolean isPushable(){return !dormant() && super.isPushable();}
    @Override public boolean removeWhenFarAway(double dist){return slot==null&&super.removeWhenFarAway(dist);}
    final AABB bounds(){return slot==null?Ragling.ROOM:slot.room.box;}
    final boolean eligible(ServerPlayer p){
        if(slot!=null)return slot.room.contains(p) || (p.getUUID().equals(focus)
            && p.level()==level() && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative());
        return p.level()==Theatre.world && p.isAlive() && !p.isSpectator() && !p.isCreative()
            && Ragling.ROOM.contains(p.position());
    }
    final boolean accepts(ServerPlayer p,UUID trialOwner){
        if(!eligible(p) || groundwork.Integrated.freezes(p.serverLevel()))return false;
        return slot==null?p.getUUID().equals(trialOwner):p.hasLineOfSight(this);
    }

    final ServerPlayer pickTarget(ServerLevel level,UUID trialOwner){
        if(slot==null)return trialOwner==null?null:level.getServer().getPlayerList().getPlayer(trialOwner);
        if(focus!=null){
            if(level.getEntity(focus) instanceof ServerPlayer last && eligible(last))return last;
            // Spend one idle tick to cancel the previous target's locked attack before reacquiring.
            focus=null;
            if(!slot.room.box.contains(position()) && RoomFights.Slot.loaded(level,slot.mark)){
                Vec3 home=slot.spot(level,this);
                if(home!=null)moveTo(home.x,home.y,home.z,getYRot(),getXRot());
            }
            if(!slot.room.running)restAtDoor();
            return null;
        }
        ServerPlayer best=null;
        double cost=Double.POSITIVE_INFINITY;
        for(var player:level.players()){
            if(!slot.room.contains(player)||!hasLineOfSight(player))continue;
            double distance=distanceToSqr(player);
            if(distance<cost){best=player;cost=distance;}
        }
        if(best!=null)focus=best.getUUID();
        return best;
    }

    @Override public void move(MoverType type,Vec3 delta){
        if(slot!=null && !pursuing() && !level().isClientSide){
            // Keep idle actors on their marks; an alerted actor uses normal block collision.
            var room=slot.room;
            double margin=getBbWidth()*.5+.02;
            double dx=room.plan.dx(getX()-room.origin.x,delta.x,margin);
            double dz=room.plan.dz(getZ()-room.origin.z,delta.z,margin);
            if(!room.supported(getX()+dx,getZ()+dz)){dx=0;dz=0;}
            delta=new Vec3(dx,delta.y,dz);
        }
        super.move(type,delta);
    }
    @Override public void die(DamageSource source){
        super.die(source);
        if(slot!=null && isDeadOrDying())slot.killed(this,source);
    }
}
