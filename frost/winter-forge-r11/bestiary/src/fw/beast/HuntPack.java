package fw.beast;

import java.util.*;
import fw.tracks.Tracks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** A real footprint can lead the pack around a corner. A false trail laid
 * through FrostTracks can divert it too. No additional spiders are spawned. */
final class HuntPack {
    private final Hunt h;
    private final ServerLevel l;
    private final Mob mob;
    private int decide, flank, biteAt, leapAt, end, next, quarry=-1, scentUntil;
    private Vec3 track;
    private long followed=-1;
    private int leapDir;
    private record Prints(long time,List<Tracks.Print> entries){}
    private static final Map<ServerPlayer,Prints> cache=new WeakHashMap<>();
    HuntPack(Hunt hunt){
        h=hunt;l=h.level;mob=h.mob;
    }
    void reset(){biteAt=leapAt=end=0;track=null;followed=-1;quarry=-1;}
    private void read(ServerPlayer p){
        long now=l.getGameTime();
        Prints prints=cache.get(p);
        if(prints==null || prints.time>now || now-prints.time>=7){
            prints=new Prints(now,Tracks.near(p,23));
            cache.put(p,prints);
        }
        // Follow the freshest nearby steps, including the player's decoys.
        Tracks.Print best=null;
        for(var f:prints.entries){
            if(now-f.born()>135 || now-f.born()>=f.life() || f.born()<=followed ||
                !(p.getUUID().equals(f.chain())||p.getUUID().equals(f.decoy())))continue;
            double distance=mob.distanceToSqr(f.pos());
            if(distance>100 || distance<1.6 || Math.abs(f.pos().y-mob.getY())>4)continue;
            if(best==null||f.born()>best.born())best=f;
        }
        if(best!=null){
            followed=best.born(); track=best.pos();scentUntil=mob.tickCount+66;
        }else if(track!=null&&(mob.tickCount>=scentUntil||mob.distanceToSqr(track)<1.9))track=null;
        int ahead=0;
        for(Mob companion:l.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(13,4,13),
              entity -> entity.getType()==EntityType.SPIDER && entity.getId()<mob.getId() &&
                        entity.isAlive() && "rimewolf".equals(Bestiary.kind(entity))))ahead++;
        flank=ahead==0?0:(ahead%2==1?-1:1);
    }
    void tick(ServerPlayer p){
        int now=mob.tickCount;
        if(p.getId()!=quarry){
            reset();quarry=p.getId();decide=0;
        }
        double d2=mob.distanceToSqr(p);
        boolean sight=mob.hasLineOfSight(p);
        if(sight)h.face(p);
        if(leapAt>0&&now>=leapAt){
            leapAt=0;
            if(mob.onGround()&&sight){
                Vec3 toward=p.position().subtract(mob.position()).multiply(1,0,1).normalize();
                Vec3 leap=toward.scale(.476).add(-.081*leapDir*toward.z,.365,.081*leapDir*toward.x);
                mob.setDeltaMovement(mob.getDeltaMovement().scale(.12).add(leap));
                mob.hasImpulse=true;
                h.fx(ParticleTypes.SNOWFLAKE,mob.position(),9,.32,.034);
            }
        }
        if(biteAt>0&&now>=biteAt){
            biteAt=0;
            if(h.hit(p,2.38))h.sound(SoundEvents.WOLF_GROWL,.74f,.95f);
        }
        if(now<end)return;
        if(sight&&now>=next&&(d2<4.2||d2>8&&d2<24&&mob.onGround())){
            h.halt();
            if(d2<4.2){
                h.play("bite",22);biteAt=now+9;end=now+20;next=now+29;
            }else{
                h.play("pounce",26);leapDir=flank;leapAt=now+6;
                biteAt=now+14;end=now+25;next=now+45;
                h.sound(SoundEvents.WOLF_GROWL,.92f,.74f);
            }
            return;
        }
        if(now<decide)return;
        decide=now+10;
        read(p);
        if(!sight&&track==null){
            h.halt();
            h.loop("listen",48);return;
        }
        Vec3 dest=p.position();
        if(track!=null && (!sight || d2>49&&flank==0)){
            dest=track;
            h.loop("scent",58);
            h.fx(ParticleTypes.SNOWFLAKE,track.add(0,.1,0),3,.14,.012);
        }else if(flank!=0 && d2>=26){
            Vec3 forward=p.getDeltaMovement().multiply(1,0,1);
            if(forward.lengthSqr()<.005)forward=p.getViewVector(1).multiply(1,0,1);
            forward=forward.normalize();
            Vec3 side=dest.add(forward.scale(1.7)).add(-forward.z*flank*2.9,0,forward.x*flank*2.9);
            if(l.hasChunkAt(net.minecraft.core.BlockPos.containing(side)))dest=side;
            h.loop("stalk",40);
        }else h.loop("run",16);
        h.move(dest,sight?1.14:1.04);
    }
}
