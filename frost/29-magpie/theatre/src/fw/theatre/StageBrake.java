package fw.theatre;

import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static net.minecraft.world.level.block.Blocks.*;

/** Optional tactical detour from the fourth floor. A carriage already sliding
 * must finish its return before the brake can latch. No ticking display entities. */
final class StageBrake {
    static final int HOLD=480;
    static final BlockPos HUB=SnowPlay.at(92,4,79),HANDLE=HUB.south();
    private final ServerLevel level;
    private Method rpm;
    private UUID winding;
    private int spin,hold;
    private boolean requested,marked,queued,resetTrack=true;

    StageBrake(ServerLevel w){
        level=w;
        w.getChunkAt(HUB);
        for(int i=-1;i<=1;i++){
            put(HUB.offset(i,-1,0),POLISHED_DEEPSLATE.defaultBlockState());
            put(HUB.offset(i,1,0),WAXED_CUT_COPPER.defaultBlockState());
        }
        if(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("create:hand_crank"))){
            try{
                var wheel=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:cogwheel"))
                    .defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Z);
                var crank=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:hand_crank"))
                    .defaultBlockState().setValue(BlockStateProperties.FACING,Direction.SOUTH);
                for(int i=-1;i<=1;i++)put(HUB.offset(i,0,0),wheel);
                put(HANDLE,crank);
                var driven=w.getBlockEntity(HUB.west());
                if(driven!=null)rpm=driven.getClass().getMethod("getSpeed");
            }catch(RuntimeException|ReflectiveOperationException ex){
                Theatre.LOG.warn("Stage brake using mechanical lever",ex);
            }
        }
        if(rpm==null)manual();
        lamps(0);
        Theatre.LOG.info("STAGE BRAKE drive={}",rpm==null?"lever":"Create");
    }
    private void put(BlockPos p,BlockState b){
        var old=level.getBlockState(p);
        if(old==b)return;
        // Never replace a foreign container at the booth.
        if(old.hasBlockEntity()&&!BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString().equals("create:cogwheel")
            &&!BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString().equals("create:hand_crank"))return;
        level.setBlock(p,b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
    }
    private void manual(){
        rpm=null;
        for(int i=-1;i<=1;i++)put(HUB.offset(i,0,0),CHISELED_COPPER.defaultBlockState());
        put(HANDLE,LEVER.defaultBlockState().setValue(LeverBlock.FACING,Direction.SOUTH));
    }
    private void lamps(int n){
        if(!level.hasChunkAt(HUB))return;
        for(int i=0;i<3;i++)put(HUB.offset(i-1,1,0),(i<n?SEA_LANTERN:WAXED_CUT_COPPER).defaultBlockState());
    }
    private boolean trackLights(Block lamp){
        if(!level.hasChunkAt(SnowPlay.at(69,3,57)))return false;
        for(int x:new int[]{65,71})for(int d:new int[]{54,60})
            put(SnowPlay.at(x,7,d),lamp.defaultBlockState());
        return true;
    }
    private void latch(boolean powered){
        BlockState b=level.getBlockState(HANDLE);
        if(b.is(LEVER))put(HANDLE,b.setValue(LeverBlock.POWERED,powered));
    }
    private static void hint(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal(text),true);
    }
    void click(PlayerInteractEvent.RightClickBlock e,ServerPlayer p){
        if(e.getHand()==InteractionHand.MAIN_HAND&&!groundwork.Integrated.freezes(level)&&
           !p.isCreative()&&p.canInteractWithBlock(HANDLE,0)){
            var eye=p.getEyePosition();
            var d=e.getHitVec().getLocation().subtract(eye);
            var pick=level.clip(new ClipContext(eye,eye.add(d).add(d.normalize().scale(.012)),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(pick.getType()==HitResult.Type.BLOCK&&pick.getBlockPos().equals(HANDLE)){
                if(hold>0)hint(p,"Тормоз грузов · осталось "+((hold+19)/20)+" с");
                else if(requested)hint(p,"Уже взведён · дождись возврата тележки");
                else if(!SnowPlay.done("masks"))hint(p,"Сначала открой спуск к рельсам");
                else if(rpm!=null){
                    winding=p.getUUID();spin=14;
                    e.setUseItem(TriState.FALSE);
                    return;
                }else request(p);
            }
        }
        e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);
    }
    private void request(ServerPlayer p){
        requested=true;
        hint(p,"Тормоз взведён · белые фонари разрешают проход на 24 с");
        if(rpm==null)latch(true);
    }
    /** True suspends the train clock at home. No mid-stroke cancellation. */
    boolean brake(int time,boolean occupied){
        if(winding!=null){
            ServerPlayer p=level.players().stream().filter(q->q.getUUID().equals(winding)).findFirst().orElse(null);
            if(--spin<=0||p==null||!p.isAlive()||p.isSpectator()||!p.canInteractWithBlock(HANDLE,0)){
                winding=null;
            }else try{
                var wheel=level.getBlockEntity(HUB.west());
                if(wheel!=null&&Math.abs(((Number)rpm.invoke(wheel)).doubleValue())>.01){
                    winding=null;request(p);
                }
            }catch(RuntimeException|ReflectiveOperationException ex){
                winding=null;manual();
                Theatre.LOG.warn("Stage brake switched to lever",ex);
            }
        }
        if(requested&&time==0){
            hold=HOLD;requested=false;
            queued=true;marked=false;
            Theatre.LOG.info("STAGE BRAKE held for {} ticks",hold);
        }
        if(hold>0){
            if(hold%20==0)lamps((hold+159)/160);
            resetTrack=true;
            if(occupied||level.hasChunkAt(SnowPlay.at(69,3,57))){
                if(!marked||hold==80){
                    marked=trackLights(hold<=80?SHROOMLIGHT:SEA_LANTERN);
                }
            }else marked=false;
            if(hold==80)level.playSound(null,SnowPlay.at(69,3,57),SoundEvents.CHAIN_PLACE,SoundSource.BLOCKS,1f,1.53f);
            --hold;
            return true;
        }
        if(queued){
            if(level.hasChunkAt(HUB)){
                lamps(0);
                if(rpm==null)latch(false);
                queued=false;
            }
        }
        // The winch and the track can unload independently. Clear a saved white
        // signal on the first loaded tick, including after a server restart.
        if(resetTrack&&time==0&&trackLights(REDSTONE_LAMP)){
            resetTrack=false;marked=false;
        }
        return false;
    }
}
