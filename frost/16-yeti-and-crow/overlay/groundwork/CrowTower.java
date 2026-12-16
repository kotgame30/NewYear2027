
package groundwork;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.saveddata.SavedData;

final class CrowTower {
    static final UUID CROW_ID=UUID.fromString("6d27cfa0-574e-4798-b91c-3a80fe96bdd6");
    static final UUID COUNTER_ID=UUID.fromString("288d123c-6967-408c-a74b-49440333e64c");
    static final BlockPos CROW=new BlockPos(1679,77,-1602), COUNTER=new BlockPos(1679,77,-1599);
    private static final String DATA="frost_crow_lookout_v1";
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load);
    private static final class State extends SavedData{
        boolean built;
        static State load(CompoundTag tag,HolderLookup.Provider lookup){
            var s=new State();s.built=tag.getBoolean("built");return s;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){tag.putBoolean("built",built);return tag;}
    }
    private static BlockPos p(int u,int v,int y){return new BlockPos(1679+u,y,-1600+v);}
    private static final BlockPos SIGN=p(0,3,69), OPENING=p(1,2,76);
    private static void place(Map<BlockPos,BlockState> map,BlockPos pos,Block block){map.put(pos,block.defaultBlockState());}
    private static void fence(Map<BlockPos,BlockState> map,BlockPos pos,boolean north,boolean south,boolean east,boolean west){
        map.put(pos,Blocks.DARK_OAK_FENCE.defaultBlockState().setValue(FenceBlock.NORTH,north)
              .setValue(FenceBlock.SOUTH,south).setValue(FenceBlock.EAST,east).setValue(FenceBlock.WEST,west));
    }
    private static boolean replaceable(BlockState b,int y){
        return b.isAir()||b.is(Blocks.SNOW)||b.getBlock() instanceof LeavesBlock||b.getBlock() instanceof BushBlock
            ||BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString().equals("windswept:pinecone")||
            (y<=68&&(b.is(Blocks.GRASS_BLOCK)||b.is(Blocks.DIRT)||b.is(Blocks.STONE)||b.is(Blocks.COARSE_DIRT)
                ||b.is(Blocks.GRAVEL)||b.is(Blocks.PODZOL)||b.is(Blocks.SNOW_BLOCK)));
    }
    private static Map<BlockPos,BlockState> build(){
        var m=new LinkedHashMap<BlockPos,BlockState>();
        for(int u:new int[]{-3,3})for(int v:new int[]{-3,3}){
            for(int y=65;y<=68;y++)place(m,p(u,v,y),y<67?Blocks.COBBLESTONE:Blocks.MOSSY_COBBLESTONE);
            for(int y=69;y<=80;y++)place(m,p(u,v,y),Blocks.DARK_OAK_LOG);
        }
        for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){
            var deck=p(x,z,76);
            if(!deck.equals(OPENING))place(m,deck,(Math.abs(x)==3||Math.abs(z)==3)?Blocks.DARK_OAK_PLANKS:Blocks.SPRUCE_PLANKS);
            if(Math.abs(x)<=2&&Math.abs(z)<=2)for(int y=77;y<=80;y++)place(m,p(x,z,y),Blocks.AIR);
            if(Math.abs(z)==3&&Math.abs(x)<3)fence(m,p(x,z,77),false,false,true,true);
            if(Math.abs(x)==3&&Math.abs(z)<3)fence(m,p(x,z,77),true,true,false,false);
        }
        for(int u=-2;u<=2;u++){
            place(m,p(u,-3,77),Blocks.STRIPPED_DARK_OAK_LOG);
            if(u%2==0)place(m,p(u,-3,78),Blocks.SPRUCE_PLANKS);
        }
        for(int j=0;j<4;j++)for(int side:new int[]{-1,1}){
            place(m,p(side*3,-3+j,75-j),Blocks.DARK_OAK_LOG);
            if(j<3)place(m,p(side*3,3-j,75-j),Blocks.STRIPPED_DARK_OAK_LOG);
        }
        for(int y=67;y<=77;y++){
            place(m,p(2,2,y),y<69?Blocks.COBBLESTONE:Blocks.STRIPPED_SPRUCE_LOG);
            if(y>=69)m.put(p(1,2,y),Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.WEST));
        }
        for(int z=2;z<=3;z++)for(int x=0;x<=1;x++){
            place(m,p(x,z,68),Blocks.COBBLESTONE);
            if(z==3&&x==1)m.put(p(x,z,69),Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
        }
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++){
            int y=81+(4-Math.abs(x))/2;
            if(z==-3||z==3)for(int y2=81;y2<y;y2++)place(m,p(x,z,y2),Blocks.STRIPPED_SPRUCE_LOG);
            place(m,p(x,z,y),Math.abs(x)==4||Math.abs(z)==4?Blocks.DARK_OAK_PLANKS:Blocks.SPRUCE_PLANKS);
            if((x+z+9)%3!=0)m.put(p(x,z,y+1),Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,1+(Math.abs(x+z)%2)));
        }
        // Nest and exchange counter are separate from the tower walls and the climb.
        for(int u=-1;u<=1;u++)m.put(p(u,-2,77),Blocks.DARK_OAK_SLAB.defaultBlockState());
        for(int u:new int[]{-1,1}){
            m.put(p(u,-1,77),Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF,Half.BOTTOM));
            m.put(p(u,-2,80),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
            place(m,p(u,-2,81),Blocks.DARK_OAK_PLANKS);
        }
        m.put(p(-2,3,80),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        place(m,p(-2,3,81),Blocks.DARK_OAK_PLANKS);
        m.put(SIGN,Blocks.SPRUCE_SIGN.defaultBlockState());
        return m;
    }
    private static void writeExchangeSign(ServerLevel level,boolean fresh){
        if(!level.getBlockState(SIGN).is(Blocks.SPRUCE_SIGN)||!(level.getBlockEntity(SIGN) instanceof SignBlockEntity sign))return;
        var front=sign.getFrontText();
        if(!fresh){
            // Only retitle the generated legacy face; keep custom, filtered, styled or unrelated text.
            var former=new String[]{"","Вышка вороны","Обмен: аметист",""};
            for(int i=0;i<4;i++){
                var expected=Component.literal(former[i]);
                if(!front.getMessage(i,false).equals(expected)||!front.getMessage(i,true).equals(expected))return;
            }
        }
        var lines=new String[]{"Вышка вороны","Аметист (оск.)","Золотой слиток","Лазурит"};
        for(int i=0;i<4;i++)front=front.setMessage(i,Component.literal(lines[i]));
        sign.setText(front,true);
        sign.setChanged();
        level.sendBlockUpdated(SIGN,sign.getBlockState(),sign.getBlockState(),Block.UPDATE_CLIENTS);
    }
    static boolean ensure(ServerLevel level){
        level.getChunkAt(CROW);
        level.getChunkAt(COUNTER);
        if(!level.areEntitiesLoaded(ChunkPos.asLong(CROW))||!level.areEntitiesLoaded(ChunkPos.asLong(COUNTER)))return false;
        var state=level.getDataStorage().computeIfAbsent(FACTORY,DATA);
        if(!state.built){
            var writes=build();
            for(var entry:writes.entrySet()){
                var pos=entry.getKey();var existing=level.getBlockState(pos);
                if(Groundwork.protects(level,pos)||level.getBlockEntity(pos)!=null)
                    throw new IllegalStateException("Crow tower site protected at "+pos);
                if(!existing.equals(entry.getValue())&&!replaceable(existing,pos.getY()))
                    throw new IllegalStateException("Crow tower site obstructed: "+pos+" "+existing);
            }
            writes.forEach((pos,b)->level.setBlock(pos,b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
            writeExchangeSign(level,true);
            state.built=true;state.setDirty();
        }else writeExchangeSign(level,false);
        var a=level.getEntity(CROW_ID);
        if(a==null){
            var crow=CrowHoarder.TYPE.get().create(level);
            if(crow==null)throw new IllegalStateException("Crow could not be made");
            crow.setUUID(CROW_ID);
            crow.setCustomName(Component.literal("Ворона-барахольщица"));
            crow.setCustomNameVisible(false);
            crow.moveTo(1679.5,77.49,-1601.60,0,0);
            if(!level.addFreshEntity(crow))throw new IllegalStateException("Crow spawn rejected");
        }else if(!(a instanceof CrowHoarder))throw new IllegalStateException("Crow UUID conflict");
        var b=level.getEntity(COUNTER_ID);
        if(b==null){
            var chest=CrowCounter.TYPE.get().create(level);
            if(chest==null)throw new IllegalStateException("Counter could not be made");
            chest.setUUID(COUNTER_ID);
            chest.moveTo(1679.5,77.0,-1599.73,0,0);
            if(!level.addFreshEntity(chest))throw new IllegalStateException("Counter spawn rejected");
        }else if(!(b instanceof CrowCounter))throw new IllegalStateException("Counter UUID conflict");
        System.out.printf("FROST CROW TOWER READY crow=%s counter=%s ladder=%s%n",CROW,COUNTER,OPENING);
        return true;
    }
}
