package frostdeath;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Sites {
    private final Map<UUID,BlockPos> lastDry=new HashMap<>();
    private final Ledger ledger;
    private Set<BlockPos> batch=Set.of();
    Sites(Ledger ledger){this.ledger=ledger;}
    void remember(ServerPlayer p){
        if(p.onGround()&&!p.isOnFire()&&Campaign.present(p)&&ground(p.serverLevel(),p.blockPosition()))
            lastDry.put(p.getUUID(),p.blockPosition().immutable());
    }
    void leave(ServerPlayer p){lastDry.remove(p.getUUID());}
    static boolean ground(ServerLevel w,BlockPos p) {
        if(w.isOutsideBuildHeight(p)||w.isOutsideBuildHeight(p.above())||w.isOutsideBuildHeight(p.below())
               ||!w.getWorldBorder().isWithinBounds(p.getX()+.5,p.getZ()+.5,-.31)||!w.hasChunkAt(p))return false;
        var floor=w.getBlockState(p.below());
        return floor.getFluidState().isEmpty()&&!floor.is(Blocks.MAGMA_BLOCK)&&!floor.is(Blocks.CAMPFIRE)
            &&!floor.is(Blocks.SOUL_CAMPFIRE)&&!floor.is(Blocks.CACTUS)
            &&(floor.isFaceSturdy(w,p.below(),Direction.UP)||floor.is(Blocks.SNOW));
    }
    private static boolean approach(ServerLevel w,BlockPos p) {
        for(Direction d:Direction.Plane.HORIZONTAL){
            var n=p.relative(d);
            if(!w.hasChunkAt(n))continue;
            for(int y:new int[]{0,1,-1}){
                var q=n.offset(0,y,0);
                var feet=w.getBlockState(q);
                if(ground(w,q)&&(feet.isAir()||feet.is(FrostDeath.CAIRN.get()))&&w.getBlockState(q.above()).isAir())return true;
            }
        }
        return false;
    }
    private boolean good(ServerLevel w,BlockPos p) {
        return ground(w,p)&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir()
            &&!ledger.reserved(p)&&!batch.contains(p)&&approach(w,p)&&!Campaign.held(w,p);
    }
    private BlockPos nearest(ServerLevel w,BlockPos around,int radius,int height){
        return nearest(w,around,radius,height,q->true);
    }
    // A voluntary drop must be reachable. A wall or the garage may rule out just the first candidate.
    BlockPos cache(ServerPlayer p,net.minecraft.world.phys.AABB garage){
        return nearest(p.serverLevel(),p.blockPosition(),5,4,
            q->!garage.contains(q.getCenter())&&near(p,q)&&sight(p,q));
    }
    private BlockPos nearest(ServerLevel w,BlockPos around,int radius,int height,java.util.function.Predicate<BlockPos> accept){
        // Bounded local scan. No chunk loads during a scan, even at the world border.
        for(int ring=0;ring<=radius;ring++){
            for(int dy=0;dy<=Math.min(height,ring);dy++){
                for(int dx=-ring;dx<=ring;dx++)for(int dz=-ring;dz<=ring;dz++){
                    if(Math.max(dy,Math.max(Math.abs(dx),Math.abs(dz)))!=ring)continue;
                    var p=around.offset(dx,dy,dz);
                    if(good(w,p)&&accept.test(p))return p;
                    if(dy>0&&good(w,p=around.offset(dx,-dy,dz))&&accept.test(p))return p;
                }
            }
        }
        return null;
    }
    private BlockPos surface(ServerLevel w,BlockPos center) {
        for(int r=0;r<=24;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var at=center.offset(x,0,z);
            if(!w.hasChunkAt(at))continue;
            var top=w.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,at);
            if(good(w,top))return top;
        }
        return null;
    }
    BlockPos beside(ServerPlayer p,Set<BlockPos> held){
        batch=held;
        try{return locate(p);}finally{batch=Set.of();}
    }
    BlockPos locate(ServerPlayer p){
        ServerLevel w=p.serverLevel();
        var b=w.getWorldBorder();
        var c=b.clampToBounds(p.position());
        c=c.atY(Math.clamp(c.getY(),w.getMinBuildHeight()+1,w.getMaxBuildHeight()-2));
        if(!w.hasChunkAt(c))w.getChunkAt(c);
        BlockPos result=nearest(w,c,7,5);
        var dry=lastDry.get(p.getUUID());
        if(result==null&&dry!=null&&dry.distSqr(c)<1024)result=nearest(w,dry,4,3);
        if(result==null)result=surface(w,c);
        if(result==null&&dry!=null)result=nearest(w,dry,4,3);
        if(result!=null)return result;
        var home=b.clampToBounds(w.getSharedSpawnPos());
        w.getChunkAt(home);
        result=surface(w,home);
        // Even a completely filled world keeps a private, local retrieval path via the compass.
        return result==null?home:result;
    }
    void restore(ServerPlayer p,Lot l) {
        if(Dispatch.ground(l)||!ledger.shows(l)||p.serverLevel()!=ledger.server.overworld()||!p.serverLevel().hasChunkAt(l.place)||
            p.distanceToSqr(Vec3.atCenterOf(l.place))>16*16)return;
        var w=p.serverLevel();
        var state=w.getBlockState(l.place);
        boolean safe=ground(w,l.place)&&w.getBlockState(l.place.above()).isAir()&&
            !Campaign.held(w,l.place)&&approach(w,l.place);
        if(state.is(FrostDeath.CAIRN.get())&&safe){
            // A crash can save the signed lot before Minecraft saves the visual block state.
            var visible=ledger.at(l.place);
            if(visible!=null&&(state.getValue(Cairn.SACK)!=Dispatch.ground(visible)||
                state.getValue(Cairn.DISPATCH)!=(Dispatch.phase(visible)==Dispatch.READY)))mark(w,visible);
            return;
        }
        if(state.isAir()&&safe){
            mark(w,l);return;
        }
        // Never overwrite a placed block, a new base or the defence of an absent owner.
        var moved=nearest(w,l.place,6,4);
        if(moved==null)moved=surface(w,l.place);
        if(moved!=null){
            var next=ledger.edit(l);next.place=moved.immutable();ledger.commit(null,null,next);
        }
    }
    BlockPos dropped(ServerLevel w,BlockPos target){
        if(!w.hasChunkAt(target))return null;
        return nearest(w,target,5,4);
    }
    /** A cache stays behind the wall even when its approach is sealed. No chunk tickets. */
    boolean maintain(ServerLevel w,Lot l){
        if(!Dispatch.ground(l)||!w.hasChunkAt(l.place))return true;
        var state=w.getBlockState(l.place);
        if(w.isOutsideBuildHeight(l.place)||!w.getWorldBorder().isWithinBounds(l.place)||
                state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)||state.is(Blocks.FIRE)||state.is(Blocks.SOUL_FIRE))
            return false;
        if(state.is(FrostDeath.CAIRN.get())){
            if(!state.getValue(Cairn.SACK)&&ledger.at(l.place)==l)mark(w,l);
            return true;
        }
        if(state.isAir()&&ground(w,l.place)){
            mark(w,l);
            return true;
        }
        // When someone replaces the actual package (not the roof), use a small adjacent spot.
        if(!state.isAir()||!ground(w,l.place)){
            for(var side:Direction.values()){
                var q=l.place.relative(side);
                if(ground(w,q)&&w.isEmptyBlock(q)&&!ledger.reserved(q)&&!Campaign.held(w,q)){
                    var copy=ledger.edit(l);copy.place=q.immutable();ledger.commit(null,null,copy);break;
                }
            }
        }
        return true;
    }
    static void mark(ServerLevel w,Lot lot){
        if(w.hasChunkAt(lot.place))mark(w,lot.place,Dispatch.ground(lot),Dispatch.phase(lot)==Dispatch.READY);
    }
    static void mark(ServerLevel w,BlockPos pos){mark(w,pos,false,false);}
    private static void mark(ServerLevel w,BlockPos pos,boolean sack,boolean waiting){
        if(ground(w,pos)&&(w.isEmptyBlock(pos)||w.getBlockState(pos).is(FrostDeath.CAIRN.get()))&&!Campaign.held(w,pos))
            w.setBlockAndUpdate(pos,FrostDeath.CAIRN.get().defaultBlockState().setValue(Cairn.SACK,sack).setValue(Cairn.DISPATCH,waiting));
    }
    static void clear(ServerLevel w,BlockPos pos){
        if(w.hasChunkAt(pos)&&w.getBlockState(pos).is(FrostDeath.CAIRN.get()))w.removeBlock(pos,false);
    }
    static boolean sight(ServerPlayer p,BlockPos pos) {
        var hit=p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getBlockPos().equals(pos);
    }
    static boolean accessible(ServerPlayer p,BlockPos pos){
        return near(p,pos)&&sight(p,pos)&&!Campaign.held(p.level(),pos);
    }
    static boolean near(ServerPlayer p,BlockPos pos) {
        return p.level()==p.server.overworld()&&p.serverLevel().hasChunkAt(pos)
            &&p.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos))<=20.25;
    }
}
