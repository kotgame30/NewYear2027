package fw.theatre;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Copper hoist. Solid full / bottom-half blocks form both the visible platform and its collider.
 * No mounts, floating entities, effects, grants or offline passenger lists. Both landings connect
 * to the staircase. A partial saved run parks at the nearest stop on the first loaded tick.
 */
final class SnowLift {
    private static final int TOP=42;                  // half steps above the lower landing
    private static final int BEAT=3;                  // game ticks per half step
    private static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState FULL=Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private static final BlockState SLAB=Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState()
        .setValue(BlockStateProperties.SLAB_TYPE,SlabType.BOTTOM);
    private static final BlockState GATE=Blocks.WAXED_COPPER_GRATE.defaultBlockState();
    private static final BlockState AIR=Blocks.AIR.defaultBlockState();
    private static SnowLift running;
    private final ServerLevel level;
    private final BlockPos low;
    private final Vec3 center;
    private final AABB shaft;
    private final List<ServerPlayer> riders=new ArrayList<>(4);
    private int step,goal,wait;
    private boolean ready,invalid;

    private SnowLift(ServerLevel level){
        this.level=level;
        low=SnowPlay.at(24,-18,57);
        center=Vec3.atBottomCenterOf(low);
        shaft=new AABB(center.x-1.5,center.y-.5,center.z-1.5,center.x+1.5,center.y+TOP/2+5,center.z+1.5);
    }
    private static SnowLift lift(ServerLevel w){
        if(running==null||running.level!=w)running=new SnowLift(w);
        return running;
    }
    static void clear(){running=null;}
    static void park(ServerLevel w){
        var lift=new SnowLift(w);
        running=lift;
        if(!lift.start()||lift.step==TOP)return;
        if(!lift.gate(0,false)||!lift.row(TOP,FULL)||!lift.gate(TOP,true))return;
        lift.step=lift.goal=TOP;
    }
    static void tick(ServerLevel w){
        if(w==null || w!=Theatre.world || groundwork.Integrated.freezes(w))return;
        lift(w).animate();
    }
    static boolean use(ServerPlayer player,boolean descend){
        ServerLevel w=player.serverLevel();
        if(w!=Theatre.world || !player.isAlive() || player.isSpectator() || player.isPassenger()
                || player.isSleeping() || groundwork.Integrated.freezes(w))return false;
        return lift(w).request(player,descend?TOP:0);
    }
    private static void hint(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal("§6Подъёмник §f· "+text),true);
    }
    private void bell(BlockPos p){
        level.playSound(null,p,SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.BLOCKS,.74f,1.27f);
    }
    private BlockPos stop(int stop){return low.above(stop/2);}
    private BlockPos gate(int stop){return stop(stop).east(2);}
    private BlockPos row(int s){return low.above(Math.floorDiv(s-1,2));}
    private double height(int s){return center.y+s*.5;}
    private static boolean copper(BlockState state){return state==FULL || state==SLAB;}
    private boolean loaded(){
        return level.hasChunkAt(low.offset(-1,0,-1))&&level.hasChunkAt(low.offset(4,0,1));
    }
    private boolean fail(BlockPos p){
        if(!invalid)Theatre.LOG.warn("SNOW_LIFT suspended, unexpected obstruction at {}; staircase remains open",p);
        invalid=true;
        return false;
    }
    private boolean change(BlockPos p,BlockState next,boolean gate){
        var old=level.getBlockState(p);
        if(old==next)return true;
        if(!old.isAir() && !(gate?old==GATE:copper(old)))return fail(p);
        return level.setBlock(p,next,FLAGS) || fail(p);
    }
    private boolean row(int s,BlockState next){
        if(s==0)return true; // permanent lower deck is part of the authored room
        var mid=row(s);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(!change(mid.offset(x,0,z),next,false))return false;
        return true;
    }
    private boolean gate(int landing,boolean open){
        BlockPos at=gate(landing);
        for(int y=0;y<2;y++)for(int z=-1;z<=1;z++)
            if(!change(at.offset(0,y,z),open?AIR:GATE,true))return false;
        return true;
    }
    private boolean gateOccupied(int landing,ServerPlayer except){
        BlockPos at=gate(landing);
        AABB aperture=new AABB(at).expandTowards(0,1,1).expandTowards(0,0,-1);
        return !level.getEntitiesOfClass(LivingEntity.class,aperture,
            e->e!=except&&!e.isSpectator()&&e.isAlive()).isEmpty();
    }
    private boolean start(){
        if(invalid || !loaded())return false;
        if(ready)return true;
        int parked=-1;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var base=low.offset(x,0,z);
            var floor=base.below();
            if(!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP))return fail(floor);
            for(int y=0;y<TOP/2+4;y++){
                var p=base.above(y);
                var state=level.getBlockState(p);
                if(state.isAir())continue;
                if(y>=TOP/2 || !copper(state))return fail(p);
                parked=Math.max(parked,y*2+(state==SLAB?1:2));
            }
        }
        for(int n:new int[]{0,TOP})for(int y=0;y<2;y++)for(int z=-1;z<=1;z++){
            var p=gate(n).offset(0,y,z);
            var state=level.getBlockState(p);
            if(!state.isAir()&&state!=GATE)return fail(p);
        }
        boolean down=parked<0?level.getBlockState(gate(TOP))==GATE:parked<TOP/2;
        goal=step=down?0:TOP;
        if(gateOccupied(TOP-step,null))return false;
        // A restart never repeats a journey or opens both ends of a drop.
        if(!gate(TOP-step,false))return false;
        for(var p:level.players())if(inside(p) && Math.abs(p.getY()-height(step))>.3)rescue(p);
        for(int s=2;s<=TOP;s+=2)if(s!=step&&!row(s,AIR))return false;
        if(!row(step,FULL)||!gate(step,true))return false;
        ready=true;
        Theatre.LOG.info("SNOW_LIFT ready step={} recovered={} travelTicks={}",step,parked,TOP*BEAT);
        return true;
    }

    private boolean request(ServerPlayer p,int from){
        BlockPos button=gate(from).offset(0,1,2);
        if(p.position().distanceToSqr(Vec3.atCenterOf(button))>36 || Math.abs(p.getY()-height(from))>2.5)return false;
        if(!start()){hint(p,"путь закрыт, воспользуйся лестницей");return false;}
        if(goal!=step){hint(p,"платформа в пути");return false;}
        boolean calling=step!=from;
        if(gateOccupied(step,calling?null:p)){
            hint(p,"освободи медную решётку");
            return false;
        }
        for(var e:level.getEntitiesOfClass(LivingEntity.class,shaft,t->t.isAlive()&&!t.isSpectator())){
            if(calling || !(e instanceof ServerPlayer) || e.isPassenger()){
                hint(p,"платформа занята");
                return false;
            }
        }
        if(!calling&&!aboard(p)){
            if(!board(p)){hint(p,"нет места на платформе");return false;}
        }
        if(!gate(step,false))return false;
        goal=TOP-step;
        wait=BEAT;
        bell(gate(from));
        hint(p,calling?"вызван · дождись звонка и нажми ещё раз":goal==0?"вниз, к оркестру":"наверх, к лебёдке");
        Theatre.LOG.info("SNOW_LIFT {} {} -> {}",calling?"call":"ride",step,goal);
        return true;
    }
    private boolean board(ServerPlayer p){
        for(int radius=0;radius<=1;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            var v=center.add(dx,step*.5,dz);
            AABB body=p.getBoundingBox().move(v.subtract(p.position()));
            if(level.noCollision(p,body)&&level.getEntitiesOfClass(LivingEntity.class,body,
                e->e!=p&&e.isAlive()&&!e.isSpectator()).isEmpty()){
                move(p,v.x,v.y,v.z);
                return true;
            }
        }
        return false;
    }
    private boolean inside(ServerPlayer p){
        return p.isAlive() && !p.isSpectator() && shaft.contains(p.position());
    }
    private boolean aboard(ServerPlayer p){
        return inside(p) && Math.abs(p.getX()-center.x)<1.17 && Math.abs(p.getZ()-center.z)<1.17
            && Math.abs(p.getY()-height(step))<.2;
    }
    private void move(ServerPlayer p,double x,double y,double z){
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(x,y,z);
        p.connection.resetPosition();
    }
    private void rescue(ServerPlayer p){
        int near=p.getY()-center.y>TOP*.25?TOP:0;
        for(int landing:new int[]{near,TOP-near})for(int dx=3;dx<=5;dx++)for(int dz=-1;dz<=1;dz++){
            BlockPos path=stop(landing).offset(dx,0,dz);
            Vec3 v=Vec3.atBottomCenterOf(path);
            if(level.getBlockState(path.below()).isFaceSturdy(level,path.below(),Direction.UP)
                &&level.noCollision(p,p.getBoundingBox().move(v.subtract(p.position())))){
                move(p,v.x,v.y,v.z);
                hint(p,"возврат на площадку");
                return;
            }
        }
        // Never send a player to an unverified destination.
        p.fallDistance=0;
    }
    private void animate(){
        if(!start()){
            if(invalid)for(var p:level.players())if(inside(p))rescue(p);
            return;
        }
        riders.clear();
        for(var p:level.players())if(inside(p)){
            double dy=p.getY()-height(step);
            if(dy<-.15 || dy>2.0){rescue(p);continue;}
            p.fallDistance=0;
            if(goal!=step)riders.add(p);
        }
        if(goal==step||--wait>0)return;
        wait=BEAT;
        int next=step+Integer.signum(goal-step);
        if(next>step)carry(next);
        if(!row(next,(next&1)==0?FULL:SLAB))return;
        if(!row(next).equals(row(step)) && !row(step,AIR))return;
        if(next<step)carry(next);
        step=next;
        if(goal==step){
            if(!gate(goal,true))return;
            bell(gate(goal));
            Theatre.LOG.info("SNOW_LIFT arrived={} passengers={}",goal,riders.size());
        }else if(step%6==0)level.playSound(null,row(step),SoundEvents.CHAIN_STEP,SoundSource.BLOCKS,.38f,.76f);
    }
    private void carry(int next){
        for(ServerPlayer p:riders)move(p,p.getX(),height(next),p.getZ());
    }
}
