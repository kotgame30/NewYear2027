package trace;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.*;

/** D7. A two-tooth hoist and a three-tooth release act on the SAME cable.
 * Only the left load's signed offset is saved. The other end always mirrors it. */
final class Counterpoise {
    private static final String KEY="hoist_v1";
    private static final BlockPos FRAME=new BlockPos(4136,83,-194);
    private final ServerLevel level;
    private final Trace.Progress data;
    private final Objective objective;
    private long busy;

    Counterpoise(ServerLevel level,Trace.Progress data,Objective objective){
        this.level=level;this.data=data;this.objective=objective;
        if(!data.flags.containsKey(KEY)){
            data.flags.put(KEY,data.flags.containsKey("weight")?4:3);
            data.setDirty();
        }
        install();
        publish();
    }
    static int step(int left,int side){
        if(side!=-1&&side!=1)throw new IllegalArgumentException("Unknown drum");
        int to=left+(side<0?2:-3);
        return Math.abs(to)>3?left:to;
    }
    private int offset(){return data.flags.get(KEY)-4;}
    boolean ready(){return offset()==0&&level.getGameTime()>=busy;}
    private static BlockPos brake(int side){return FRAME.offset(side*4,1,1);}
    static int which(BlockPos p){
        return p.equals(brake(-1))?-1:p.equals(brake(1))?1:0;
    }
    private void set(BlockPos p,BlockState state){
        if(level.getBlockState(p)!=state&&level.getBlockEntity(p)==null)
            level.setBlock(p,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
    }
    private void install(){
        var beam=Fjord.parse("minecraft:spruce_log[axis=x]");
        var sill=Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        var copper=Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState();
        for(int x=-4;x<=4;x++){
            set(FRAME.offset(x,6,0),beam);
            set(FRAME.offset(x,7,0),Blocks.SNOW.defaultBlockState());
        }
        for(int side:new int[]{-1,1}){
            int x=side*3;
            for(int y=0;y<6;y++){
                for(int wall:new int[]{x-1,x+1}){
                    var block=y==0?sill:y==3||y==5?copper:Blocks.SPRUCE_LOG.defaultBlockState();
                    set(FRAME.offset(wall,y,0),block);
                }
                set(FRAME.offset(x,y,-1),y==3?Blocks.CHISELED_COPPER.defaultBlockState():sill);
            }
            set(FRAME.offset(x,0,0),sill);
            // Recessed load well. Keep real blocks at the lip and behind the moving weight.
            for(int y=0;y<2;y++)set(FRAME.offset(x,y,1),y==0?sill:
                Fjord.parse("minecraft:iron_bars[east=true,west=true]"));
            set(FRAME.offset(side*2,4,1),Fjord.parse("minecraft:chain[axis=y]"));
            set(FRAME.offset(side*2,5,1),Blocks.WAXED_CUT_COPPER.defaultBlockState());
            set(FRAME.offset(side*2,3,1),Fjord.parse("minecraft:lantern[hanging=true]"));
            if(!level.getBlockState(brake(side)).is(Blocks.LEVER))
                set(brake(side),Fjord.parse("minecraft:lever[face=wall,facing=south,powered=false]"));
        }
    }
    private void publish(){
        level.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(KEY),objective).set(offset()+4);
        for(int side:new int[]{-1,1})
            set(FRAME.offset(side*4,3,0),(offset()==0?Blocks.SEA_LANTERN:Blocks.CHISELED_COPPER).defaultBlockState());
    }
    void pull(ServerPlayer p,int side){
        if(!data.flags.containsKey("sluice")){Headworks.say(p,"Сначала открой заслонку водосброса");return;}
        long now=level.getGameTime();
        if(now<busy)return;
        if(offset()==0){Headworks.say(p,"Грузы на одной высоте · отпусти центральный стопор");return;}
        int to=step(offset(),side);
        BlockPos at=brake(side);
        if(to==offset()){
            Headworks.say(p,"Упор · попробуй другой барабан");
            level.playSound(null,at,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.64f,.68f);
            busy=now+5;return;
        }
        busy=now+12;
        var lever=level.getBlockState(at);
        if(lever.is(Blocks.LEVER))set(at,lever.cycle(LeverBlock.POWERED));
        data.flags.put(KEY,to+4);data.setDirty();publish();
        level.playSound(null,at,to==0?SoundEvents.BELL_BLOCK:SoundEvents.CHAIN_PLACE,SoundSource.BLOCKS,1f,side<0?1.26f:.72f);
        Headworks.say(p,to==0?"Грузы вровень · отпусти центральный стопор":
            "Левый груз · подъём на 2, спуск на 3 · до риски "+(to<0?"↑ ":"↓ ")+Math.abs(to));
    }
}
