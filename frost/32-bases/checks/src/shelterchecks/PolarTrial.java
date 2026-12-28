package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** The same ordinary daylight, eye height, view and active load on both versions. */
final class PolarTrial {
    static StageTrial install(PowerTrial t){
        var s=new StageTrial(t);
        var motor=s.base.east(3);var core=s.base.west(2);var safe=s.base.east();
        t.run(()->{
            t.p.setGameMode(GameType.CREATIVE);
            t.p.getAbilities().flying=true;t.p.onUpdateAbilities();
            t.p.getInventory().clearContent();t.select(0);
            s.facing(s.base);t.delay=28;
        });
        t.run(()->{
            s.wall(true);
            s.place(core,"core","standard");
            s.place(safe,"vault","standard");
            s.place(motor.south().east(),"battery","standard");
            s.place(motor.south(),"cable","standard");
            s.place(motor,"generator","standard");
            var lock=s.base.west(6);
            for(var at:new net.minecraft.core.BlockPos[]{lock.below(),lock.south().below()}){
                t.w.setBlockAndUpdate(at.below(),net.minecraft.world.level.block.Blocks.POLISHED_TUFF.defaultBlockState());
                t.w.setBlockAndUpdate(at,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                s.place(at,"cable","standard");
            }
            s.place(lock,"lock","standard");
            s.place(s.base.east(7),"turbo","standard");
            for(int i=-4;i<5;i++)s.place(core.south().east(i),"cable","standard");
            t.p.setGameMode(GameType.SURVIVAL);
            t.hand(ItemStack.EMPTY);t.delay=10;
        });
        return s;
    }
    static void schedule(PowerTrial t){
        var s=install(t);
        var motor=s.base.east(3);var safe=s.base.east();
        s.lens("pole-rest",164.12,78.62,45.55,166.56,77.97,50.43);
        t.run(()->{s.start(motor);t.delay=12;});
        t.run(()->{check(t.node(motor).moving(),"motor runs");pass("loaded generator "+t.node(motor).localRate());});
        s.lens("pole-run",164.12,78.62,45.55,166.56,77.97,50.43);
        s.lens("pole-aisle",169.12,78.62,45.38,166.55,77.87,50.42);
        s.lens("pole-core",163.81,78.62,48.32,164.46,78.07,50.46);
        s.lens("pole-panel",164.38,78.62,49.05,164.46,78.27,50.41);
        s.lens("pole-back",163.82,78.62,53.42,164.51,78.15,50.4);
        s.lens("pole-engine",168.13,78.62,48.34,169,77.57,50.35);
        s.lens("pole-reverse",167.97,78.62,52.89,169.06,77.64,50.6);
        s.lens("pole-heavy",172.17,78.62,48.08,173,77.71,50.37);
        s.lens("pole-safe",165.72,78.62,48,167.04,77.96,50.4);
        t.run(()->{t.use(safe);t.delay=14;});
        t.run(()->{shot="snap-pole-open";t.delay=9;});
        s.lens("snap-pole-edge",168.69,78.62,48.38,167,77.96,50.44);
        s.lens("pole-door",159.91,78.62,48.61,160.51,78.02,50.5);
        s.lens("pole-other",160.97,78.62,52.77,160.51,77.96,50.45);
    }
}
