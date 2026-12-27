package bench;

import fw.ll.Rekindle;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Dedicated QA world only. Use engine explosions, gravity and dispenser behaviours.
 * No event posting, access to loot, interventions inside the protected strip or
 * destructive tests on the game server. The witness for gravity falls on normal snow.
 */
final class Weathering {
    static final BlockPos rail=new BlockPos(2171,124,-2748);
    static final BlockPos lantern=new BlockPos(2171,107,-2726);
    static final BlockPos shelf=new BlockPos(2168,113,-2738);
    static final BlockPos control=new BlockPos(2182,117,-2738);
    static final BlockPos stream=new BlockPos(2167,86,-2704);
    static final BlockPos ordinary=new BlockPos(2182,108,-2726);
    final Map<BlockPos,BlockState> survey=new LinkedHashMap<>();
    final Rekindle site=new Rekindle();
    int wet,hot,fall,changes;
    boolean fire,blasted;
    void placed(GlassBench b,BlockPos v,BlockState block){
        if(site.inside(v)||!b.w.getBlockState(v).isAir()||!b.w.setBlockAndUpdate(v,block))
            throw new AssertionError("invalid test placement outside approach "+v);
    }
    void spout(GlassBench b,BlockPos dispenser,Item item){
        placed(b,dispenser,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.DOWN));
        var device=(DispenserBlockEntity)b.w.getBlockEntity(dispenser);
        device.setItem(0,new ItemStack(item));
        placed(b,dispenser.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        b.check(b.w.hasNeighborSignal(dispenser),"powered external dispenser "+item+" at "+dispenser);
    }
    void survey(GlassBench b){
        for(int z=-2770;z<=-2682;z++){
            int u=z+2770,g=140-((u/11)*9+Math.min(9,u%11));
            for(int x=2165;x<=2171;x++)for(int y=g-2;y<=g+4;y++){
                var v=new BlockPos(x,y,z);
                if(!site.inside(v))throw new AssertionError("unprotected stair "+v);
                survey.put(v,b.w.getBlockState(v));
            }
        }
        b.check(survey.size()==4361&&survey.get(rail.above()).is(Blocks.LANTERN)&&survey.get(lantern).is(Blocks.LANTERN)&&
            survey.get(shelf).is(Blocks.SPRUCE_PLANKS)&&survey.get(stream).is(Blocks.STONE_BRICK_STAIRS),"4361 protected cells surveyed");
        b.check(!site.inside(control)&&b.w.getBlockState(control).is(Blocks.SNOW_BLOCK),"outside snow is present");
    }
    final boolean extra=Boolean.getBoolean("d03.weather.long");
    static final BlockPos drop=new BlockPos(2168,137,-2759);
    static final BlockPos spill=new BlockPos(2168,83,-2693);
    static final BlockPos powder=new BlockPos(2167,100,-2715);
    int loose(GlassBench b,BlockPos v,Item item){
        return b.w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(v).inflate(3)).stream().map(e->e.getItem())
                .filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    void fireCheck(GlassBench b)throws ReflectiveOperationException{
        var w=b.w;
        BlockPos witness=new BlockPos(2183,124,-2738);
        placed(b,witness,Blocks.SPRUCE_PLANKS.defaultBlockState());
        b.check(BaseFireBlock.canBePlacedAt(w,witness.above(),Direction.UP)&&
                !BaseFireBlock.canBePlacedAt(w,shelf.above(),Direction.UP),"ignition permitted on outside control only");
        var test=FireBlock.class.getDeclaredMethod("checkBurnOut",Level.class,BlockPos.class,int.class,
                net.minecraft.util.RandomSource.class,int.class,Direction.class);
        test.setAccessible(true);
        // Same engine burn trial, with the roll set to 1 to make ignition deterministic.
        for(var pos:List.of(shelf,witness))test.invoke(Blocks.FIRE,w,pos,1,net.minecraft.util.RandomSource.create(24),5,Direction.UP);
        b.check(w.getBlockState(shelf)==survey.get(shelf)&&!w.getBlockState(witness).is(Blocks.SPRUCE_PLANKS),
                "native burn consumed only the outside plank");
    }
    void tick(GlassBench b)throws Exception{
        int t=b.tick;
        ServerLevel w=b.w;
        if(t==18){
            for(int z=-2768;z<=-2672;z+=16)b.load(2170,z,1);
            b.move(2168.5,114,-2734.5);
        }
        if(t==50){
            survey(b);
            var witness=rail.above().east(2);
            placed(b,witness,Blocks.GLASS.defaultBlockState());
            var explosion=w.explode(null,witness.getX()-.5,witness.getY()+.5,witness.getZ()+.5,4f,false,Level.ExplosionInteraction.TNT);
            b.check(w.getBlockState(witness).isAir()&&!explosion.getToBlow().isEmpty(),"engine blast destroyed external witness");
            blasted=w.getBlockState(rail)!=survey.get(rail)||w.getBlockState(rail.above())!=survey.get(rail.above());
            b.check(!blasted&&explosion.getToBlow().stream().noneMatch(site::inside),"blast spared stair masonry and fixture");
            placed(b,shelf.above(7),Blocks.SAND.defaultBlockState());
            placed(b,control.above(7),Blocks.SAND.defaultBlockState());
            spout(b,stream.above(5),Items.WATER_BUCKET);
            spout(b,lantern.above(2),Items.LAVA_BUCKET);
            spout(b,ordinary,Items.WATER_BUCKET);
            if(extra){
                b.check(!site.inside(drop.below())&&!site.inside(spill.below())&&site.inside(drop.below(2))&&site.inside(spill.below(2)),
                        "indirect sources are outside the volume");
                spout(b,drop,Items.WATER_BUCKET);
                spout(b,spill,Items.LAVA_BUCKET);
                spout(b,powder,Items.POWDER_SNOW_BUCKET);
            }
        }
        if(t==56){
            b.check(w.getBlockState(ordinary.below()).is(Blocks.WATER),"ordinary dispenser outside supplied water");
            if(extra){
                b.check(w.getBlockState(drop.below()).is(Blocks.WATER)&&w.getBlockState(spill.below()).is(Blocks.LAVA),
                        "both higher outside sources produced liquid");
                b.check(loose(b,stream.above(4),Items.WATER_BUCKET)==1&&loose(b,lantern.above(),Items.LAVA_BUCKET)==1&&
                    loose(b,powder.below(),Items.POWDER_SNOW_BUCKET)==1&&w.getBlockState(powder.below()).isAir(),
                    "three unemptied dispenser buckets present exactly once");
            }
            for(var p:List.of(stream.above(5),lantern.above(2),ordinary)){
                var device=(DispenserBlockEntity)w.getBlockEntity(p);
                System.out.println("BENCH DISPENSER "+p+" slot="+device.getItem(0)+" target="+w.getBlockState(p.below()));
            }
        }
        if(t==83&&extra){
            b.check(loose(b,shelf.above(),Items.SAND)==1&&w.getBlockState(shelf.above()).isAir(),
                "one recovered sand item and no misplaced block");
            fireCheck(b);
        }
        if(t>=50&&t<=260&&t%2==0){
            int water=0,lava=0,sand=0,different=0;
            for(var entry:survey.entrySet()){
                var v=entry.getKey();
                var actual=w.getBlockState(v);
                if(actual==entry.getValue())continue;
                if(actual.is(Blocks.SAND))sand++;
                if(actual.is(Blocks.WATER)||actual.getFluidState().is(net.minecraft.tags.FluidTags.WATER))water++;
                if(actual.is(Blocks.LAVA))lava++;
                if(actual.is(Blocks.FIRE))fire=true;
                if(actual.getBlock()!=entry.getValue().getBlock()&&!entry.getValue().isAir()&&!entry.getValue().is(Blocks.SNOW))different++;
            }
            wet=Math.max(wet,water);hot=Math.max(hot,lava);fall=Math.max(fall,sand);changes=Math.max(changes,different);
        }
        if(t==260){
            b.check(w.getBlockState(control.above()).is(Blocks.SAND),"ordinary sand settled outside");
            b.check(w.getBlockState(shelf.above(7)).isAir(),"sand was actually released over landing");
            System.out.printf("BENCH WEATHER blast=%b fall=%d water=%d lava=%d fire=%b altered=%d lamp=%s%n",
                blasted,fall,wet,hot,fire,changes,w.getBlockState(lantern));
            if(extra)b.check(w.getBlockState(drop.below()).is(Blocks.WATER)&&w.getBlockState(spill.below()).is(Blocks.LAVA)&&
                    w.getBlockState(drop.below(2)).isAir()&&w.getBlockState(spill.below(2)).isAir(),
                    "external fluid sources did not drain into stairwell");
            if(b.mode.equals("weatherSafe"))b.check(!blasted&&fall==0&&wet==0&&hot==0&&!fire&&changes==0,"no intrusion from gravity or fluids");
            b.stores();b.end();
        }
    }
}
