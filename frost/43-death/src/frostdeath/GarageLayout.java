package frostdeath;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;

/** Versioned, empty scenery. The anchor is the floor block directly under the counter.
 * At 0 degrees the clear approach is from the south. All poses are in that same frame. */
record GarageLayout(BlockPos origin,int turn,boolean bind,int template) {
    static final int TEMPLATE=7;
    GarageLayout(BlockPos origin,int turn,boolean bind){this(origin,turn,bind,TEMPLATE);}
    static final String KEY="garage";
    GarageLayout {
        origin=origin.immutable();
        if(template<1||template>TEMPLATE)throw new IllegalArgumentException("Неизвестный шаблон.");
        if(turn<0||turn>270||turn%90!=0)throw new IllegalArgumentException("Поворот 0, 90, 180 или 270.");
    }
    Rotation rotation(){return Rotation.values()[turn/90];}
    BlockPos at(int x,int y,int z){return origin.offset(new BlockPos(x,y,z).rotate(rotation()));}
    Vec3 at(double x,double y,double z){
        return Vec3.atBottomCenterOf(origin).add(new Vec3(x,y,z).yRot((float)-Math.toRadians(turn)));
    }
    AABB bounds(int x,int y,int z,int xx,int yy,int zz){
        return AABB.encapsulatingFullBlocks(at(x,y,z),at(xx,yy,zz));
    }
    AABB safe(){return bounds(-9,0,-6,9,8,8);}
    AABB area(){return bounds(-9,-1,-6,9,8,10);}
    AABB driveway(){return bounds(2,1,-2,6,3,8);}
    BlockPos counter(){return at(0,1,0);}
    BlockPos sleeve(){return at(-6,1,0);}
    BlockPos press(){return at(-5,1,0);}
    BlockPos lever(){return at(-4,1,0);}
    private Vec3 floor(Vec3 pos){return at(pos.x,pos.y+1.,pos.z);}
    GarageCues.Pose pose(){
        if(template>=4)return new GarageCues.Pose(floor(Blocking.COUNTER),turn,at(.26,2.1,-.38),at(-.26,2.1,-.38),
            at(0.,1.98,0.),floor(Blocking.car(0,0,0)),at(0.,2.55,3.8),driveway(),
            List.of(floor(Blocking.COUNTER),floor(Blocking.PASS),floor(Blocking.MECHANIC),floor(Blocking.BENCH)));
        return new GarageCues.Pose(at(0.,1.,-1.6),turn,at(.26,2.1,-1.2),at(-.26,2.1,-1.2),
            at(0.,1.9,0.),at(3.9,1.,.5),at(0.,2.55,3.8),driveway(),List.of(at(0.,1.,-1.6),at(-3.,1.,-1.6),at(-5.,1.,-1.6)));
    }
    Contraband.Site site(){
        return new Contraband.Site(KEY,ResourceLocation.withDefaultNamespace("overworld"),counter(),safe(),at(-8,1,10));
    }
    String describe(){
        var a=area();
        return KEY+" v"+template+" "+(bind?"bind":"build")+" "+turn+"° · "+origin.toShortString()+
            " · границы "+BlockPos.containing(a.minX,a.minY,a.minZ).toShortString()+" — "+
            BlockPos.containing(a.maxX-1,a.maxY-1,a.maxZ-1).toShortString();
    }
    CompoundTag tag(){
        var tag=new CompoundTag();tag.putString("key",KEY);tag.putString("dimension","minecraft:overworld");
        tag.putInt("template",template);tag.putLong("anchor",origin.asLong());tag.putInt("turn",turn);tag.putBoolean("bind",bind);return tag;
    }
    static GarageLayout read(CompoundTag t){
        if(t.getInt("template")<1||t.getInt("template")>TEMPLATE||!KEY.equals(t.getString("key"))||
            !"minecraft:overworld".equals(t.getString("dimension"))||!t.contains("anchor"))
            throw new IllegalStateException("Неизвестный шаблон гаража. Сохраните исходные файлы.");
        return new GarageLayout(BlockPos.of(t.getLong("anchor")),t.getInt("turn"),t.getBoolean("bind"),t.getInt("template"));
    }
    BlockState facing(Block b,Direction d){return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,d);}
    private final class Builder {
        final Map<BlockPos,BlockState> map=new LinkedHashMap<>();
        void set(int x,int y,int z,BlockState state){
            if(state.hasBlockEntity()||!state.getFluidState().isEmpty())throw new IllegalArgumentException("Только пустой декор");
            map.put(at(x,y,z),state.rotate(rotation()));
        }
        void set(int x,int y,int z,Block type){set(x,y,z,type.defaultBlockState());}
        void fill(int x,int y,int z,int x2,int y2,int z2,Block b){
            for(int j=y;j<=y2;j++)for(int i=x;i<=x2;i++)for(int k=z;k<=z2;k++)set(i,j,k,b);
        }
    }
    private void workshop(Builder b){
        var wood=Blocks.STRIPPED_DARK_OAK_LOG;
        var wall=Blocks.MUD_BRICKS;
        var lower=Blocks.DEEPSLATE_BRICKS;
        var concrete=Blocks.SMOOTH_STONE;
        var glass=Blocks.LIGHT_GRAY_STAINED_GLASS;
        // Two drive-through openings, one uninterrupted six-wide mounting lane.
        b.fill(-8,0,-5,8,0,5,Blocks.POLISHED_ANDESITE);
        b.fill(-7,0,-4,-3,0,3,Blocks.SPRUCE_PLANKS);
        b.fill(2,0,-4,7,0,5,concrete);
        for(int i=-8;i<=8;i++)b.set(i,0,6,facing(Blocks.POLISHED_ANDESITE_STAIRS,Direction.NORTH));
        for(int i=-8;i<=8;i++){
            boolean beam=(i+8)%4==0;
            b.fill(i,1,-5,i,4,-5,beam?wood:wall);
            b.set(i,1,-5,lower);
            if(!beam&&i!=-6&&i!=-5&&i!=-7&&i!=-1)b.fill(i,2,-5,i,3,-5,glass);
        }
        for(int side:new int[]{-1,1}){
            int x=8*side;
            b.fill(x,1,-5,x,4,5,Blocks.SPRUCE_PLANKS);
            b.fill(x,1,-5,x,1,5,lower);
            for(int z:new int[]{-5,-1,3,5})b.fill(x,1,z,x,5,z,wood);
            for(int z:new int[]{-4,-3,-2,0,1,2})b.fill(x,2,z,x,3,z,glass);
            for(int z=-5;z<=5;z++)if(Math.abs(z)<4)b.set(x,5,z,Blocks.DARK_OAK_PLANKS);
            for(int z=-3;z<=3;z++)b.set(x,6,z,Blocks.SPRUCE_PLANKS);
            // Real opening with a raised lintel. No mutable door state to interfere with relocation.
            if(side<0){
                for(int y=1;y<=3;y++)b.map.remove(at(x,y,2));
                for(int y=1;y<=3;y++)b.map.remove(at(x,y,1));
                b.fill(x,4,1,x,4,2,wood);
                for(int z=1;z<=2;z++)b.set(-9,0,z,facing(Blocks.STONE_BRICK_STAIRS,Direction.EAST));
            }
        }
        // Ridged snowy roof. Each eave overlaps the wood lining by one full voxel.
        for(int z=-5;z<=6;z++){
            int roof=Math.abs(z)<=1?7:Math.abs(z)<=3?6:5;
            b.fill(-8,roof,z,8,roof,z,Blocks.DEEPSLATE_TILES);
            if(z<5)for(int x=-8;x<=8;x++)
                b.set(x,roof+1,z,Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,1+Math.floorMod(7*x+13*z,3)));
            if(Math.abs(z)==2||Math.abs(z)==4)b.fill(-8,roof-1,z,8,roof-1,z,wood);
        }
        for(int z:new int[]{-4,4})for(int x:new int[]{-5,0,5})b.set(x,4,z,Blocks.OCHRE_FROGLIGHT);
        for(int x:new int[]{-6,-1,5})b.set(x,6,0,Blocks.OCHRE_FROGLIGHT);
        for(int x:new int[]{-8,-2,8}){
            b.fill(x,1,5,x,4,5,Blocks.STRIPPED_SPRUCE_LOG);
            b.set(x,1,5,lower);b.set(x,2,5,Blocks.RED_TERRACOTTA);
            b.set(x,4,6,Blocks.LANTERN);
        }
        b.fill(-8,5,5,8,5,5,Blocks.DARK_OAK_PLANKS);
        for(int i=0;i<9;i++)b.set(-6+5*(i/3)+i%3,5,5,FrostDeath.SIGN.get().defaultBlockState().setValue(GarageSign.TILE,i));
        // A fascia needs daylight clearance. The short awning ends above the letters.
        for(int x=-8;x<=8;x++){
            b.map.remove(at(x,5,6));
            b.set(x,6,6,Blocks.DEEPSLATE_TILE_SLAB);
            b.set(x,6,5,Blocks.DEEPSLATE_TILES);
            if(x!=0&&x%3!=0)b.set(x,7,5,Blocks.SNOW);
        }
        for(int x:new int[]{-8,-2,8}){
            b.set(x,5,6,wood);b.set(x,4,6,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        }
        for(int side:new int[]{-1,1}){
            for(int z=7;z<=9;z++)b.set(8*side,0,z,Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,2+Math.floorMod(z+side,4)));
            int x=side*7;
            b.set(x,0,8,Blocks.POLISHED_BLACKSTONE_BRICKS);b.set(x,1,8,Blocks.SPRUCE_FENCE);b.set(x,2,8,Blocks.LANTERN);
            b.set(x,0,9,Blocks.SPRUCE_FENCE);
        }
        b.fill(-7,1,-4,-5,1,-4,Blocks.DARK_OAK_PLANKS);
        b.fill(-7,1,0,-3,1,0,Blocks.DARK_OAK_PLANKS);
        b.set(-6,1,0,facing(Blocks.STONECUTTER,Direction.SOUTH));
        b.set(-5,1,0,facing(Blocks.GRINDSTONE,Direction.SOUTH).setValue(BlockStateProperties.ATTACH_FACE,AttachFace.FLOOR));
        b.set(-4,0,0,Blocks.IRON_BLOCK);
        if(template>=7){
            var tool=FrostDeath.PRESS.get().defaultBlockState();
            b.set(-4,1,0,tool);
            b.set(-4,2,0,tool.setValue(Arbor.PART,Arbor.Part.HEAD));
            b.set(-3,2,0,tool.setValue(Arbor.PART,Arbor.Part.TRAY));
        }else if(template==6){
            // The first press had no facing. Decoded old states receive the
            // default (south) regardless of the orientation of the building.
            b.map.put(lever(),FrostDeath.PRESS.get().defaultBlockState());
        }
        else b.set(-4,1,0,facing(Blocks.LEVER,Direction.SOUTH).setValue(BlockStateProperties.ATTACH_FACE,AttachFace.FLOOR));
        b.set(-7,2,0,Blocks.LANTERN);
        b.fill(-1,1,0,1,1,0,Blocks.DARK_OAK_PLANKS);
        b.set(0,1,0,FrostDeath.COUNTER.get());
        b.set(-1,2,0,Blocks.LANTERN);
        b.fill(6,1,-4,7,1,-4,Blocks.RED_CONCRETE);
        b.set(7,2,-4,Blocks.LANTERN);
        if(template<5)return;
        // A non-ticking snowy trim stays put beside work lamps and in a thaw. Retiring a
        // template still requires equality of every authored block, including its state.
        b.map.replaceAll((point,state)->state.is(Blocks.SNOW)?drift(state.getValue(SnowLayerBlock.LAYERS)):state);
        for(int x=-8;x<=8;x++){
            b.set(x,7,5,drift(1+Math.floorMod(x+4,3)));
            if(Math.abs(x)>5)b.set(x,7,4,drift(3+Math.floorMod(x+2,3)));
        }
        // Physical cupboards behind the mechanic, breakfast table and refrigerator.
        b.fill(-4,1,-4,-3,1,-4,Blocks.DARK_OAK_SLAB);
        b.fill(-2,1,-4,-2,2,-4,Blocks.WHITE_TERRACOTTA);
        b.fill(-7,1,-3,-5,1,-3,Blocks.DARK_OAK_PLANKS);
        b.fill(1,1,-4,2,1,-4,Blocks.RED_TERRACOTTA);
        b.fill(6,1,-3,7,1,-3,Blocks.DARK_OAK_SLAB);
        // Keep the walk-up clear of block entities and inventory-carrying scenery.
        for(int x:new int[]{-8,8})for(int z=6;z<10;z++){
            b.set(x,0,z,z<9?Blocks.SNOW_BLOCK.defaultBlockState():drift(6));
            if(z<9)b.set(x,1,z,drift(2+Math.floorMod(2*x+z,5)));
        }
        b.set(-6,0,9,drift(2));
        b.set(8,0,10,drift(3));b.set(-8,0,10,drift(4));
    }
    private BlockState drift(int layers){
        return FrostDeath.DRIFT.get().defaultBlockState().setValue(SnowLayerBlock.LAYERS,layers);
    }
    Map<BlockPos,BlockState> blocks(){
        if(bind)return Map.of(); // zero modifications to a hand-built map
        Builder b=new Builder();
        if(template>=4){workshop(b);return Collections.unmodifiableMap(b.map);}
        b.fill(-8,0,-5,8,0,5,Blocks.POLISHED_ANDESITE);
        b.fill(-8,0,-5,-2,0,4,Blocks.DARK_OAK_PLANKS);
        b.fill(-8,0,-5,8,0,-5,Blocks.DEEPSLATE_TILES);
        for(int x=-8;x<=8;x++)b.set(x,0,6,facing(Blocks.POLISHED_ANDESITE_STAIRS,Direction.NORTH));
        for(int z=-4;z<=5;z++){
            for(int x:new int[]{2,6})b.set(x,0,z,z%3==0?Blocks.SMOOTH_STONE:Blocks.YELLOW_TERRACOTTA);
            b.set(0,0,z,z%3==0?Blocks.YELLOW_TERRACOTTA:Blocks.SMOOTH_STONE);
        }
        // Tall saw-tooth roof on dark timber trusses. The vehicle bay is intentionally empty.
        b.fill(-8,1,-5,8,4,-5,Blocks.CYAN_TERRACOTTA);
        for(int x=-8;x<=8;x+=4){
            b.fill(x,1,-5,x,5,-5,Blocks.STRIPPED_DARK_OAK_LOG);
            if(x!=8)b.fill(x+1,2,-5,x+3,3,-5,Blocks.LIGHT_BLUE_STAINED_GLASS);
        }
        for(int x:new int[]{-8,8}){
            b.fill(x,1,-4,x,4,4,Blocks.CYAN_TERRACOTTA);
            b.fill(x,2,-3,x,3,2,Blocks.LIGHT_BLUE_STAINED_GLASS);
            b.fill(x,1,4,x,5,4,Blocks.STRIPPED_DARK_OAK_LOG);
            b.fill(x,1,0,x,5,0,Blocks.STRIPPED_DARK_OAK_LOG);
            for(int y=1;y<=4;y++)b.set(x,y,5,y%2==0?Blocks.BLACK_CONCRETE:Blocks.YELLOW_CONCRETE);
        }
        for(int z=-5;z<=5;z++){
            int top=5+(z>=-2&&z<=2?1:0);
            b.fill(-8,top,z,8,top,z,Blocks.DEEPSLATE_TILES);
            if(z==0)b.fill(-7,top,z,7,top,z,Blocks.LIGHT_BLUE_STAINED_GLASS);
            if(z==-3||z==3)b.fill(-8,top+1,z,8,top+1,z,Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB);
            if(z==-4||z==4)b.fill(-8,4,z,8,4,z,Blocks.DARK_OAK_PLANKS);
        }
        b.fill(-8,5,5,8,5,5,Blocks.WAXED_WEATHERED_CUT_COPPER);
        b.fill(-2,5,5,2,5,5,Blocks.ORANGE_TERRACOTTA);
        for(int x:new int[]{-6,-3,0,3,6})for(int z:new int[]{-4,4})b.set(x,4,z,Blocks.OCHRE_FROGLIGHT);
        for(int x:new int[]{-7,-3,1,7})b.set(x,5,5,Blocks.SEA_LANTERN);
        for(int x:new int[]{-8,8})for(int z:new int[]{7,10}){
            b.set(x,0,z,Blocks.POLISHED_BLACKSTONE_BRICKS);
            b.set(x,1,z,Blocks.WAXED_CUT_COPPER);
            b.set(x,2,z,Blocks.LANTERN);
        }
        b.fill(-7,1,-4,-4,1,-4,Blocks.SPRUCE_PLANKS);
        b.fill(-7,2,-4,-4,2,-4,Blocks.DARK_OAK_SLAB);
        b.fill(-7,1,0,-3,1,0,Blocks.WAXED_EXPOSED_CUT_COPPER);
        b.set(-6,1,0,facing(Blocks.STONECUTTER,Direction.SOUTH));
        b.set(-5,1,0,facing(Blocks.GRINDSTONE,Direction.SOUTH).setValue(BlockStateProperties.ATTACH_FACE,AttachFace.FLOOR));
        b.set(-4,0,0,Blocks.IRON_BLOCK);
        b.set(-4,1,0,facing(Blocks.LEVER,Direction.SOUTH).setValue(BlockStateProperties.ATTACH_FACE,AttachFace.FLOOR));
        b.fill(-1,1,0,1,1,0,Blocks.STRIPPED_SPRUCE_LOG);
        b.set(0,1,0,FrostDeath.COUNTER.get());b.set(1,2,0,Blocks.LANTERN);
        b.fill(-2,1,-4,1,1,-4,Blocks.DARK_OAK_PLANKS);
        b.set(-2,2,-4,Blocks.LANTERN);
        b.set(-1,2,-4,Blocks.BOOKSHELF);
        b.set(0,2,-4,Blocks.BOOKSHELF);
        b.set(1,2,-4,Blocks.WAXED_CUT_COPPER);
        for(int x:new int[]{2,6})b.set(x,1,-4,Blocks.RED_CONCRETE);
        b.set(7,1,-3,Blocks.POLISHED_BLACKSTONE);b.set(7,2,-3,Blocks.LANTERN);
        if(template>=2){
            // Distinguish the three bays in the world before approaching any screen.
            for(int part=0;part<9;part++){
                int x=-6+5*(part/3)+part%3;
                b.set(x,5,5,FrostDeath.SIGN.get().defaultBlockState().setValue(GarageSign.TILE,part));
            }
            for(int x:new int[]{-7,-3,2,7})b.set(x,5,5,Blocks.SEA_LANTERN);
            for(int x:new int[]{-2,template==2?6:3})b.set(x,5,5,Blocks.STRIPPED_DARK_OAK_LOG);
            for(int x:new int[]{-8,8})b.fill(x,5,5,x,6,5,Blocks.WAXED_OXIDIZED_CUT_COPPER);
            b.fill(-7,6,5,7,6,5,Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB);
            b.fill(-2,6,4,2,6,4,Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
            for(int z=2;z<=5;z++){
                b.set(-5,0,z,z%2==0?Blocks.WAXED_OXIDIZED_CUT_COPPER:Blocks.WAXED_WEATHERED_CUT_COPPER);
                b.set(0,0,z,z%2==0?Blocks.WAXED_EXPOSED_CUT_COPPER:Blocks.ORANGE_TERRACOTTA);
            }
            b.set(-6,0,0,Blocks.IRON_BLOCK);
            b.set(-5,0,0,Blocks.IRON_BLOCK);
            for(int x:new int[]{-7,-3}){
                b.set(x,1,0,Blocks.WAXED_OXIDIZED_CUT_COPPER);
                b.set(x,2,0,Blocks.SOUL_LANTERN);
            }
            for(int x:new int[]{-1,1})b.set(x,1,0,Blocks.WAXED_EXPOSED_CUT_COPPER);
            b.set(-1,2,0,Blocks.LANTERN);
        }
        return Collections.unmodifiableMap(b.map);
    }
}
