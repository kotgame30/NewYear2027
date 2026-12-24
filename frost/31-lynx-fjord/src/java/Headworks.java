package trace;

import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** Three pressure lines. Only a verified turn at the pump may change the middle manifold. */
final class Headworks {
    static final BlockPos HUB=new BlockPos(3929,78,-170);
    static final int ALL=7;
    private static final String STATE="pressure_v1";
    private final Trace.Progress data;
    private final ServerLevel level;
    private boolean gears;
    private Method rpm;
    private long next,turnUntil;
    private UUID operator;
    private boolean spinning;

    Headworks(ServerLevel l,Trace.Progress p){
        data=p;
        level=l;
        if(!data.flags.containsKey(STATE)){
            data.flags.put(STATE,data.flags.containsKey("sluice")?8:6); // store mask + 1
            data.setDirty();
        }
        install();
    }
    static int rotate(int mask,int input){
        return mask^switch(input){case -1->3;case 0->7;case 1->6;default->throw new IllegalArgumentException();};
    }
    int state(){return data.flags.get(STATE)-1;}
    boolean ready(){return state()==ALL;}
    private static BlockPos knob(int i){return HUB.offset(2*i,0,1);}
    static int which(BlockPos at){
        for(int i=-1;i<=1;i++)if(at.equals(knob(i)))return i;
        return 2;
    }
    private void set(BlockPos p,BlockState b){
        BlockState old=level.getBlockState(p);
        if(old==b)return;
        if(old.hasBlockEntity()){
            String id=BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString();
            if(!id.equals("create:hand_crank")&&!id.equals("create:cogwheel"))return;
        }
        level.setBlock(p,b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
    }
    private void install(){
        level.getChunkAt(HUB);
        // Keep a cartridge separate from the existing wheel's three-by-five pick volume.
        for(int i=-2;i<=2;i++){
            boolean edge=Math.abs(i)==2;
            set(HUB.offset(i,-1,0),(edge?Blocks.CHISELED_DEEPSLATE:Blocks.POLISHED_DEEPSLATE).defaultBlockState());
            set(HUB.offset(i,0,-1),Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
            if(edge){
                set(HUB.offset(i,0,0),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                set(HUB.offset(i,1,0),Blocks.WAXED_CUT_COPPER.defaultBlockState());
            }
            set(HUB.offset(i,2,0),Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        }
        if(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("create:hand_crank"))){
            try{
                var wheel=Fjord.parse("create:cogwheel[axis=z]");
                var crank=Fjord.parse("create:hand_crank[facing=south]");
                for(int i=-1;i<=1;i++)set(HUB.offset(i,0,0),wheel);
                set(knob(0),crank);
                var driven=level.getBlockEntity(HUB.east());
                rpm=driven.getClass().getMethod("getSpeed");
                gears=true;
            }catch(ReflectiveOperationException|RuntimeException ex){
                com.mojang.logging.LogUtils.getLogger().warn("Headworks: manual drive selected",ex);
            }
        }
        if(!gears)manual();
        for(int side:new int[]{-1,1})lever(knob(side));
        light();
        com.mojang.logging.LogUtils.getLogger().info("Headworks drive={} mask={}",gears?"Create":"manual",state());
    }
    private void manual(){
        gears=false;
        for(int i=-1;i<=1;i++)set(HUB.offset(i,0,0),(i==0?Blocks.WAXED_CUT_COPPER:Blocks.CHISELED_DEEPSLATE).defaultBlockState());
        lever(knob(0));
    }
    private void lever(BlockPos p){
        if(!level.getBlockState(p).is(Blocks.LEVER))
            set(p,Fjord.parse("minecraft:lever[face=wall,facing=south,powered=false]"));
    }
    private void light(){
        for(int i=0;i<3;i++)set(HUB.offset(i-1,1,0),((state()&(1<<i))!=0?Blocks.SEA_LANTERN:Blocks.GRAY_CONCRETE).defaultBlockState());
    }
    static void say(ServerPlayer player,String message){
        player.displayClientMessage(Component.literal("§b◆ §f"+message),true);
    }
    // true delegates the turn to Create. No rotation means no progress.
    boolean interact(ServerPlayer player,int i){
        if(ready()){say(player,"Давление выровнено · поверни штурвал");return false;}
        if(!data.flags.containsKey("handle")){say(player,"Нет рукояти со склада");return false;}
        if(level.getGameTime()<next)return false;
        if(i==0&&gears){
            com.mojang.logging.LogUtils.getLogger().debug("Headworks crank requested");
            operator=player.getUUID();
            turnUntil=level.getGameTime()+12;
            return true;
        }
        change(player,i);
        return false;
    }
    private void change(ServerPlayer p,int i){
        if(ready()||level.getGameTime()<next)return;
        int mask=rotate(state(),i);
        data.flags.put(STATE,mask+1);data.setDirty();
        next=level.getGameTime()+8;
        var k=knob(i);var b=level.getBlockState(k);
        if(b.is(Blocks.LEVER))set(k,b.cycle(LeverBlock.POWERED));
        light();
        level.playSound(null,k,ready()?SoundEvents.BELL_BLOCK:SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.8f,.70f+.18f*Integer.bitCount(mask));
        say(p,ready()?"Все линии под давлением · поверни штурвал":
              "Горят "+Integer.bitCount(mask)+" / 3 · крайние меняют пару, центр — все три");
    }
    void tick(){
        if(!gears||ready()||!level.hasChunkAt(HUB)||(!spinning&&operator==null))return;
        try{
            var axle=level.getBlockEntity(HUB.east());
            boolean turning=axle!=null&&Math.abs(((Number)rpm.invoke(axle)).doubleValue())>.01;
            if(turning&&!spinning&&operator!=null&&level.getGameTime()<=turnUntil){
                ServerPlayer p=level.getServer().getPlayerList().getPlayer(operator);
                if(p!=null&&p.level()==level&&p.isAlive()&&!p.isSpectator()&&p.canInteractWithBlock(knob(0),0)){
                    change(p,0);
                    com.mojang.logging.LogUtils.getLogger().info("Headworks driven gear {} rpm",rpm.invoke(axle));
                }
                operator=null;
            }
            spinning=turning;
            if(level.getGameTime()>turnUntil)operator=null;
        }catch(ReflectiveOperationException|RuntimeException ex){
            com.mojang.logging.LogUtils.getLogger().warn("Headworks drive unavailable",ex);
            manual();
        }
    }
}
