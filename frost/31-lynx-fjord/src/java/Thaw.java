package trace;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Optional light trail over C2. No state in the main lock chain and no occupied ice repairs. */
final class Thaw {
    private static final String DONE="basin_cache_v1";
    private static final int[][] WAY={{1,0},{1,-1},{0,-1},{-1,-1},{-1,0},{0,0}};
    private static final BlockPos HUB=new BlockPos(3910,98,-242);
    private final ServerLevel level;
    private final Trace.Progress progress;
    private final int run;
    private int index;
    private long deadline;
    private boolean lit;
    private final Set<UUID> seen=new HashSet<>();
    private boolean complete(){return progress.flags.containsKey(DONE);}
    // The six adjacent stops rotate on the existing 3x3 grid. The last,
    // load-bearing cell and the actual storage never move.
    static BlockPos tile(int i){return tile(i,1);}
    static BlockPos tile(int i,int run){
        int x=WAY[i][0],z=WAY[i][1];
        return switch((run-1)%4){
            case 0 -> HUB.offset(3*x,0,3*z);
            case 1 -> HUB.offset(-3*z,0,3*x);
            case 2 -> HUB.offset(-3*x,0,-3*z);
            default -> HUB.offset(3*z,0,-3*x);
        };
    }
    Thaw(ServerLevel l,Trace.Progress p,int run){
        level=l;progress=p;this.run=run;
    }
    boolean isCache(BlockPos at){return complete()&&HUB.equals(at);}
    boolean permanent(BlockPos pos){return complete()&&HUB.equals(pos);}
    private static boolean playable(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!p.isPassenger()&&!p.isFallFlying()&&!p.getAbilities().flying;
    }
    private void light(BlockPos p,boolean on){
        var b=level.getBlockState(p);
        if(on&&b.is(Blocks.PACKED_ICE))level.setBlockAndUpdate(p,Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        if(!on&&b.is(Blocks.OCHRE_FROGLIGHT))level.setBlockAndUpdate(p,Blocks.PACKED_ICE.defaultBlockState());
    }
    private void sound(BlockPos at,SoundEvent s,float tone){
        level.playSound(null,at,s,SoundSource.BLOCKS,.95f,tone);
    }
    void tick(){
        if(complete()||!level.hasChunkAt(HUB))return;
        for(int i=0;i<WAY.length;i++)if(!level.hasChunkAt(tile(i,run)))return;
        long now=level.getGameTime();
        if(!lit){
            for(int i=1;i<WAY.length;i++)light(tile(i,run),false);
            lit=true;
        }
        if(index>0&&now>deadline){
            light(tile(index,run),false);
            index=0;sound(tile(0,run),SoundEvents.GLASS_HIT,.52f);
        }
        BlockPos at=tile(index,run);
        light(at,true);
        for(ServerPlayer p:level.players()){
            if(!playable(p)||!HUB.closerToCenterThan(p.position(),14))continue;
            if(seen.add(p.getUUID()))Headworks.say(p,"Ледяной след · ступай на янтарные огни до оттепели");
            if(!p.onGround()||Math.abs(p.getY()-99)>.08||!new AABB(at.above()).contains(p.position()))continue;
            if(!level.getBlockState(at).is(Blocks.OCHRE_FROGLIGHT))continue;
            light(at,false);
            if(index==WAY.length-1){
                if(!reveal(at))return;
                fw.trials.Returns.discovery(fw.trials.Dungeon.LYNX,p);
                progress.flags.put(DONE,1);progress.setDirty();
                sound(at,SoundEvents.BELL_BLOCK,1.35f);
                Headworks.say(p,"Лёд отступил · под ногами тайник");
            }else{
                sound(at,SoundEvents.AMETHYST_BLOCK_CHIME,.69f+.18f*index);
                ++index;deadline=now+74;
                light(tile(index,run),true);
                Headworks.say(p,"Ледяной след · "+index+" / "+WAY.length);
            }
            return;
        }
    }
    private boolean reveal(BlockPos p){
        // The last tile is still load-bearing at this point. Its replacement
        // is lower and narrower, and never fills space occupied by a player.
        if(!level.getBlockState(p).is(Blocks.PACKED_ICE)||!level.getBlockState(p.below()).is(Blocks.SEA_LANTERN))return false;
        level.setBlockAndUpdate(p,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,net.minecraft.core.Direction.EAST));
        if(!(level.getBlockEntity(p) instanceof ChestBlockEntity c))return false;
        if(!fw.trials.Restock.reveal(level,p,c,fw.trials.Dungeon.LYNX)){
        c.setItem(11,new ItemStack(Items.GOLDEN_APPLE,2));
        c.setItem(13,new ItemStack(Items.SPECTRAL_ARROW,12));
        c.setItem(15,new ItemStack(Items.COOKED_BEEF,5));
        c.setChanged();
        }
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            BlockPos cell=p.offset(x,0,z);
            if(level.getBlockState(cell).is(Blocks.PACKED_ICE))level.removeBlock(cell,false);
        }
        return true;
    }
}
