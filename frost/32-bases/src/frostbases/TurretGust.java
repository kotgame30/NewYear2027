package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static frostbases.CombatRay.*;

/** A fan impulse is local. The clean-air job never enumerates victims.
 * Only the warned, still eligible target may be displaced. */
final class TurretGust {
    private TurretGust(){}
    static void puff(Combat c,Base home,Vec3 axis,LivingEntity target,CombatSafety.Operation op){
        Station f=c.f;
        Vec3 mouth=muzzle(f,axis,false);
        if(!safeCell(f,home,BlockPos.containing(mouth)))return;
        if(!c.practice())f.n.grid.air.gust(f,mouth,axis,c.range()-7/16.);
        Vec3 side=right(axis).normalize();
        for(int i=-4;i<=4;i++){
            Vec3 dir=axis.add(side.scale(i*.135)).normalize();
            var hit=scan(f,home,mouth,mouth.add(dir.scale(c.range()-.46)),false,false);
            ShotVisual.sweep(f,ShotVisual.Form.GALE,mouth,hit.at(),
                hit.kind()==Kind.WALL?ShotVisual.End.STOP:ShotVisual.End.AIR,i);
        }
        if(op==null || target==null || c.practice() || c.purge() ||
            CombatSafety.decide(c,home,target,true,true)==CombatSafety.Verdict.DENY)return;
        if(target.isPassenger() || target.isVehicle() || !target.onGround() || target.isInWater() ||
            target.isInLava() || target.isFallFlying() || target.getBoundingBox().getXsize()>1.4)return;
        var delta=target.getBoundingBox().getCenter().subtract(mouth);
        Vec3 along=new Vec3(delta.x,0,delta.z).normalize();
        if(along.dot(axis)<.868 || !scan(f,home,mouth,target.getBoundingBox().getCenter(),true,true).sees(target))return;
        boolean brace=target.isBlocking() && target.getLookAngle().dot(along)<-.25;
        boolean low=target.isCrouching() || target.isShiftKeyDown();
        double maximum=brace?(low?0:.24):low?.44:
            (target.isSprinting()?1.08:.93)*Rules.GUST_REACH.get()/100.;
        if(maximum==0)return;
        // Check the whole swept hull and a small extra strip in front of it.
        // On steps, water or a missing ledge the air is purely visual.
        Vec3 move=Vec3.ZERO;
        for(double d=maximum;d>=.16;d-=.15){
            var by=along.scale(d);
            var swept=target.getBoundingBox().expandTowards(by).deflate(.0001);
            if(!floor(f,home,swept.expandTowards(along.scale(.24))))continue;
            if(f.level().noCollision(target,swept)){move=by;break;}
        }
        if(move.lengthSqr()<.01 || CombatSafety.decide(c,home,target,true,true)==CombatSafety.Verdict.DENY)return;
        Vec3 was=target.position();
        target.move(MoverType.SELF,move);
        if(target.position().distanceToSqr(was)<.001)return;
        c.landed(target,target.getHealth());
        // Synchronise the collision-resolved movement once. There is no
        // added velocity that could carry somebody off a cliff next tick.
        if(target instanceof ServerPlayer p)p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
        CombatSafety.displaced(f,target);
        op.finish(true);
    }
    private static boolean floor(Station f,Base home,AABB hull){
        if(Math.abs(hull.minY-Math.rint(hull.minY))>.005)return false;
        int feet=(int)Math.round(hull.minY);
        for(int x=(int)Math.floor(hull.minX);x<=Math.floor(hull.maxX);x++)
            for(int z=(int)Math.floor(hull.minZ);z<=Math.floor(hull.maxZ);z++){
                var below=new BlockPos(x,feet-1,z);
                if(!safeCell(f,home,below))return false;
                var floor=f.level().getBlockState(below);
                if(!floor.isFaceSturdy(f.level(),below,Direction.UP) || floor.is(Blocks.MAGMA_BLOCK) ||
                    floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE))return false;
                for(int y=feet;y<=Math.floor(hull.maxY);y++){
                    var cell=new BlockPos(x,y,z);
                    if(!safeCell(f,home,cell))return false;
                    var state=f.level().getBlockState(cell);
                    if(!state.getFluidState().isEmpty() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) ||
                        state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.NETHER_PORTAL) ||
                        state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY))return false;
                }
            }
        return true;
    }
}
