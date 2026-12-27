package fw.rimewild;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Server collision tests. The same geometry is used for warning paths and contacts. */
final class Combat {
    static float yaw(Vec3 v){return (float)Math.toDegrees(Math.atan2(-v.x,v.z));}
    static Vec3 flat(Vec3 v){return new Vec3(v.x,0,v.z);}
    static Vec3 side(Vec3 v){return new Vec3(v.z,0,-v.x);}
    static Vec3 chest(Entity e){return e.position().add(0,Math.min(e.getBbHeight()*.6,1.31),0);}
    static boolean valid(Player p){return p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator();}
    static boolean front(Denizen m,Vec3 p,double cosine){
        Vec3 line=flat(p.subtract(m.position())).normalize();
        Vec3 forward=m.busy()?m.forward():Vec3.directionFromRotation(0,m.getYRot());
        return line.dot(forward)>=cosine;
    }
    static BlockHitResult clip(Entity m,Vec3 a,Vec3 b){
        return m.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m));
    }
    static boolean clear(Entity m,Vec3 a,Vec3 b){
        return m.level().hasChunkAt(BlockPos.containing(b))&&clip(m,a,b).getType()==HitResult.Type.MISS;
    }
    static Vec3 shorten(Entity m,Vec3 a,Vec3 b){
        var r=clip(m,a,b);return r.getType()==HitResult.Type.MISS?b:r.getLocation().add(a.subtract(b).normalize().scale(.055));
    }
    static Vec3 floor(Entity e,Vec3 seek,double up,double down){
        if(!e.level().hasChunkAt(BlockPos.containing(seek)))return null;
        var hit=clip(e,seek.add(0,up,0),seek.add(0,-down,0));
        if(hit.getType()==HitResult.Type.MISS||hit.getDirection()!=net.minecraft.core.Direction.UP)return null;
        return hit.getLocation().add(0,.01,0);
    }
    static boolean frost(Level level,Vec3 v){
        var b=level.getBlockState(BlockPos.containing(v.add(0,-.071,0)));
        return b.is(Blocks.SNOW_BLOCK)||b.is(Blocks.SNOW)||b.is(Blocks.POWDER_SNOW);
    }
    static Vec3 nearest(Vec3 a,Vec3 b,Vec3 p){
        Vec3 line=b.subtract(a);
        return a.add(line.scale(Mth.clamp(p.subtract(a).dot(line)/Math.max(1.e-9,line.lengthSqr()),0,1)));
    }
    static Vec3 intersect(AABB box,Vec3 a,Vec3 b,double radius){
        var hit=box.inflate(radius);
        return hit.contains(a)?a:hit.clip(a,b).orElse(null);
    }
    static boolean hit(Denizen m,Player p,float power,Vec3 from,Vec3 point,double push,Set<UUID> ledger){
        return hit(m,p,power,from,point,push,ledger,null);
    }
    static boolean hit(Denizen m,Player p,float power,Vec3 from,Vec3 point,double push,Set<UUID> ledger,Lance projectile){
        if(m.copy()||!m.isAlive()||m.isRemoved()||!valid(p)||p.level()!=m.level()||power<=0)return false;
        if(!clear(m,from,point)||!clear(m,point,chest(p))||!ledger.add(p.getUUID()))return false;
        DamageSource source=projectile==null?m.damageSources().mobAttack(m):m.damageSources().mobProjectile(projectile,m);
        boolean blocked=p.isDamageSourceBlocked(source);
        boolean hurt=p.hurt(source,power);
        if(blocked){
            Flake.GUARD.emit(m.realm(),point,5,.075,.047);return false;
        }
        if(!hurt)return false;
        Flake.forKin(m.kin).emit(m.realm(),point,7,.087,.079);
        Rimewild.sound(m,"touch",point,.68f);
        if(push>0){
            Vec3 away=flat(p.position().subtract(from)).normalize();
            p.knockback(push,-away.x,-away.z);
            if(p instanceof ServerPlayer sp)sp.hurtMarked=true;
        }
        return true;
    }
    static void sweep(Denizen m,String plug,double radius,double push){
        // Sweep across subframes to avoid a fast thin blade skipping between player boxes.
        String name=m.action();
        int t=m.age();
        Vec3 centre=chest(m);
        Vec3 prev=null;
        Rig.Pose tmp=m.brain.castPose;
        for(int sub=0;sub<=3;sub++){
            float s=t-1+sub/3f;
            tmp.exact(name,s);
            Vec3 at=tmp.world(plug,m.position(),m.face());
            Vec3 hilt=switch(plug){
                case "bladetip"->tmp.world("handR",m.position(),m.face());
                case "rackL","rackR"->tmp.world("muzzle",m.position(),m.face());
                default->centre.lerp(at,.21);
            };
            for(var p:m.realm().players()){
                if(!valid(p)||m.distanceToSqr(p)>42 || m.struck.contains(p.getUUID()))continue;
                Vec3 contact=intersect(p.getBoundingBox(),hilt,at,radius);
                if(contact==null&&prev!=null)contact=intersect(p.getBoundingBox(),prev,at,radius);
                if(contact==null||!clear(m,centre,hilt)||!clear(m,hilt,contact))continue;
                if(hit(m,p,m.act().damage(),centre,contact,push,m.struck))m.resolve=true;
            }
            prev=at;
        }
    }
    static void disk(Denizen m,Vec3 at,double r,double dy,double push,double dot){
        for(var p:m.realm().players()){
            if(!valid(p)||Math.abs(at.y-p.getY())>dy||!front(m,p.position(),dot))continue;
            Vec3 q=flat(p.position().subtract(at));if(q.length()>r+.28)continue;
            Vec3 point=chest(p);
            if(!clear(m,chest(m),at.add(0,.22,0)))continue;
            if(hit(m,p,m.act().damage(),at.add(0,.22,0),point,push,m.struck))m.resolve=true;
        }
    }
    static boolean move(Denizen m,Vec3 delta){
        if(!m.level().hasChunkAt(BlockPos.containing(m.position().add(delta))))return false;
        Vec3 old=m.position();m.getNavigation().stop();m.setXxa(0);m.setZza(0);
        m.setDeltaMovement(0,m.isNoGravity()?0:m.getDeltaMovement().y,0);
        m.move(MoverType.SELF,delta);
        return m.position().subtract(old).dot(delta)>=delta.lengthSqr()*.68;
    }
    static boolean fit(Denizen m,Vec3 feet){
        return feet!=null && m.level().hasChunkAt(BlockPos.containing(feet)) &&
               m.level().getWorldBorder().isWithinBounds(BlockPos.containing(feet)) &&
               m.level().noCollision(m,m.getBoundingBox().move(feet.subtract(m.position())).deflate(.003));
    }
}
