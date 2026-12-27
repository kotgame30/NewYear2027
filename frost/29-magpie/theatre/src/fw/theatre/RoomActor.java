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
    final Footwork footwork=new Footwork();
    abstract boolean trialOwner(UUID id);
    private UUID focus;
    private long impact=-1000;
    private boolean heavy;
    private int unseen;
    private long returningSince=-1;
    final boolean returning(){return returningSince>=0;}
    final boolean conflicts(ServerPlayer guest,long tick,boolean power){
        return isAlive()&&impact>=0&&guest.getUUID().equals(focus)&&!CallSheet.clear(tick-impact,power,heavy);
    }

    /** Spread out only the windups aimed at the same guest. A committed swing
     * resolves normally even if another guest steps into it. No shared immunity. */
    final boolean windup(ServerPlayer guest,int lead,boolean power){
        if(slot==null)return true;
        long tick=guest.serverLevel().getGameTime()+lead;
        if(!RoomFights.clearToAttack(this,guest,tick,power))return false;
        impact=tick;heavy=power;
        return true;
    }

    RoomActor(EntityType<? extends PathfinderMob> type, Level level){super(type,level);}
    /** The model is already present while the room is dormant. No path search, push or combat tick. */
    final boolean dormant(){
        return slot!=null&&!slot.room.running&&!pursuing()&&!returning()&&isAlive()&&!level().isClientSide;
    }
    final boolean pursuing(){return focus!=null;}
    final void restAtDoor(){
        focus=null;impact=-1000;unseen=0;returningSince=-1;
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
        if(slot!=null)return slot.room.contains(p) || ((p.getUUID().equals(focus)||returning()&&distanceToSqr(p)<81)
            && p.level()==level() && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative()
            && onRoute(p));
        return p.level()==Theatre.world && p.isAlive() && !p.isSpectator() && !p.isCreative()
            && Ragling.ROOM.contains(p.position());
    }
    final boolean accepts(ServerPlayer p,UUID trialOwner){
        if(!eligible(p) || groundwork.Integrated.freezes(p.serverLevel()))return false;
        if(slot==null)return p.getUUID().equals(trialOwner);
        if(!p.hasLineOfSight(this))return false;
        if(returning()){returningSince=-1;focus=p.getUUID();unseen=0;setNoAi(false);}
        return true;
    }

    private boolean onRoute(ServerPlayer player){
        // Doors are never leashes. Pursuit is valid in corridors, on stairs and in adjoining rooms.
        if(!SnowPlay.inside(player.blockPosition()) || Theatre.inBossBounds(player))return false;
        Vec3 origin=slot.room.origin;
        return Math.abs(origin.y-player.getY())<13 && origin.distanceToSqr(player.position())<46*46;
    }
    private void release(ServerLevel level){
        restAtDoor();
        if(!slot.room.box.contains(position())){
            returningSince=level.getGameTime();
            setNoAi(false);
        }else if(slot.room.running)setNoAi(false);
    }
    // Called even for a loaded actor just outside the entity-ticking radius. No ticket, no forced load.
    final void checkReturn(ServerLevel w){
        if(!returning()){
            if(focus!=null&&w.getEntity(focus) instanceof ServerPlayer p&&eligible(p)
                    && Math.abs(getY()-slot.mark.y)<14)return;
            release(w);
        }
        if(!returning()||w.getGameTime()-returningSince<48||!RoomFights.Slot.loaded(w,slot.mark))return;
        // Inactive rooms already call this on (time + room hash) % 8 == 0.
        // A second modulo check on the entity id would permanently starve most actors.
        if(slot.room.running&&((w.getGameTime()+getId())&7)!=0)return;
        // Don't pop out in front of someone, or appear behind a player in a doorway.
        for(var p:w.players())if(!p.isSpectator()&&p.isAlive() && (
            p.distanceToSqr(slot.mark)<3.5*3.5 || p.distanceToSqr(this)<22*22&&p.hasLineOfSight(this)))return;
        Vec3 at=slot.spot(w,this);
        if(at==null)return;
        moveTo(at.x,at.y,at.z,getYRot(),getXRot());fallDistance=0;
        restAtDoor();
        if(slot.room.running)setNoAi(false);
    }
    final boolean returningStep(ServerLevel level){
        if(!returning())return false;
        if(slot.room.box.contains(position())){
            restAtDoor();if(slot.room.running)setNoAi(false);
            return true;
        }
        if((tickCount+getId())%10==0 && RoomFights.Slot.loaded(level,slot.mark)){
            var mark=slot.mark;
            getNavigation().moveTo(mark.x,mark.y,mark.z,.96);
        }
        String move=getNavigation().isDone()?"idle":"walk";
        if(this instanceof Ragling m&&!move.equals(m.activeClip()))m.state(move);
        if(this instanceof StageMob m&&!move.equals(m.activeClip()))m.state(move);
        if(this instanceof Threader m&&!move.equals(m.activeClip()))m.state(move);
        return true;
    }
    final ServerPlayer pickTarget(ServerLevel level,UUID trialOwner){
        if(slot==null)return trialOwner==null?null:level.getServer().getPlayerList().getPlayer(trialOwner);
        if(focus!=null){
            if(level.getEntity(focus) instanceof ServerPlayer last && eligible(last)){
                if(slot.room.contains(last)||hasLineOfSight(last))unseen=0;
                else unseen++;
                if(unseen<=120)return last;
            }
            // Cancel committed lines before reacquiring. Keep health and walk back in view.
            release(level);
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
        if(slot!=null && !pursuing() && !returning() && !level().isClientSide){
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
