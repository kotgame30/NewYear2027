package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static frostbases.TrapGeometry.*;

/** A real survival kit, with a service passage prepared by the test builder.
 * Positions are local to a discarded copy of the owner's practice house. */
final class FloorTrial {
    final PowerTrial t;
    final ReleaseTrial r;
    final BlockPos a=new BlockPos(145,60,24), b=a.south();
    final Vec3 top=new Vec3(0,.45,0);
    FloorTrial(PowerTrial t){this.t=t;r=new ReleaseTrial(t);}
    int motion(BlockPos at){return TrapGeometry.phase(t.node(at).dial());}
    void state(int expected){
        int l=t.node(a).dial(),h=t.node(b).dial();
        check(motion(a)==expected && motion(b)==expected,
                "linked floor expected "+expected+" got "+l+" / "+h+" player "+t.p.position()+" onGround="+t.p.onGround());
    }
    void stand(double z){t.view(145.5,61,z,145.5,60.87,z+2);}
    void clear(){
        for(int x=143;x<=148;x++)for(int z=22;z<=29;z++){
            for(int y=61;y<=64;y++)t.w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            t.w.setBlockAndUpdate(new BlockPos(x,60,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
            for(int y=57;y<60;y++)t.w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.DEEPSLATE_TILES.defaultBlockState());
        }
        for(var pos:new BlockPos[]{a,b})t.w.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        r.install(a.west(),"cell",Direction.SOUTH);
        r.install(b.west(),"cable",Direction.SOUTH);
        for(int z=23;z<=26;z++){
            t.w.setBlockAndUpdate(new BlockPos(144,61,z),Blocks.SPRUCE_FENCE.defaultBlockState());
            t.w.setBlockAndUpdate(new BlockPos(146,61,z),Blocks.SPRUCE_FENCE.defaultBlockState());
        }
    }
    void prepare(){
        for(int x=145;x<=146;x++)for(int z=23;z<=26;z++)for(int y=57;y<=59;y++)
            t.w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        t.w.setBlockAndUpdate(new BlockPos(146,58,24),Blocks.SEA_LANTERN.defaultBlockState());
    }
    void openBelow(){
        t.hand(ItemStack.EMPTY);
        r.tap(r.pick(a,top));
    }
    void sequence(){
        t.run(()->{
            t.p.setGameMode(GameType.SURVIVAL);
            t.select(0);t.hand(ItemStack.EMPTY);t.view(145.5,61,22.96,145.5,60,24.5);t.delay=28;
        });
        t.run(()->{clear();stand(23.43);t.delay=8;});
        t.run(()->{
            var kit=t.kit("drop_floor_standard");
            check(kit.getCount()==2,"single matching recipe");
            t.hand(kit);
            for(var pos:new BlockPos[]{b,a}){
                r.tap(r.pick(pos.below(),new Vec3(0,.42,0)));
                check(t.node(pos).type()==PowerType.DROP_FLOOR,"survival position");
                check((t.node(pos).dial()&1)==0,"safe on placement");
            }
            check(t.p.getMainHandItem().isEmpty(),"placed two with one batch");t.delay=12;
        });
        t.run(()->{
            r.tap(r.pick(a,top));
            check(t.p.containerMenu instanceof StationMenu,"floor controls");
            check(!t.p.containerMenu.clickMenuButton(t.p,StationMenu.SWITCH),"solid lower support rejected");
            t.p.closeContainer();
            prepare();t.delay=10;
        });
        t.run(()->{
            t.hand(new ItemStack(Items.SPRUCE_PLANKS));
            for(var p:new BlockPos[]{a,b}){
                r.tap(r.pick(p,top));
                check(t.node(p).swatch().is(Blocks.SPRUCE_PLANKS),"floor actually skinned");
            }
            t.hand(ItemStack.EMPTY);
            r.operation(a,top,StationMenu.SWITCH);r.operation(b,top,StationMenu.SWITCH);
            t.delay=22;
        });
        t.run(()->{
            state(REST);
            for(var p:new BlockPos[]{a,b})check((t.node(p).dial()&3)==3,"floor armed and paid "+t.node(p).dial());
            pass("survival: one recipe, two panels, denied on solid ground, new finish, powered and armed");
            shot="floor-grain";
        });
        t.run(()->{stand(24.52);t.delay=18;});
        t.run(()->{
            state(REST);check(Math.abs(t.p.getY()-61)<.04,"owner safe");
            stand(22.8);t.delay=10;
        });
        t.run(()->{t.badge(true);t.delay=9;});
        t.run(()->{stand(24.52);t.delay=4;});
        t.run(()->{state(WIND_UP);pass("both latches before losing support");t.delay=13;});
        t.run(()->{
            state(STRIKE);check(t.p.getY()<59.9,"real floor dropped player "+t.p.position());
            check(t.p.getHealth()>=17,"no extra damage");t.delay=5;
        });
        t.run(()->{t.view(145.5,57,23.41,145.5,60.85,24.75);t.delay=6;});
        t.run(()->{shot="floor-hinges";t.delay=49;});
        t.run(()->{
            state(REST);openBelow();check(motion(a)==STRIKE,"lower escape latch");
            pass("gravity and spring return; intruder can lift from the cellar");t.delay=4;
        });
        t.run(()->{t.view(145.5,57,23.4,145.48,60.81,24.6);t.delay=5;});
        t.run(()->{shot="floor-under";t.delay=65;});
        t.run(()->{state(REST);stand(23.31);t.delay=52;});
        t.run(()->{stand(23.93);t.delay=4;});
        t.run(()->{state(WIND_UP);stand(23.15);t.delay=14;});
        t.run(()->{
            state(STRIKE);check(t.p.getY()>60.99,"escaped without being pulled back");
            pass("paired span drops empty after retreat");shot="floor-bait";t.delay=16;
        });
        t.run(()->{t.badge(false);t.delay=53;});
        t.run(()->{state(REST);pass("self closing when clear");});
    }
}
