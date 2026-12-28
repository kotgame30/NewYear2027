package shelterchecks;

import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** A short daylight pass over the polar instruments. No injected block state
 * or display values. Every model in this pass is placed from its own recipe. */
final class PolarDetails {
    private PolarDetails() {}

    static void schedule(PowerTrial t) {
        var s=new StageTrial(t);
        var b=s.base;
        t.run(()->{
            t.p.setGameMode(GameType.CREATIVE);
            t.p.getAbilities().flying=true;
            t.p.onUpdateAbilities();
            t.p.getInventory().clearContent();
            t.select(0);
            t.w.setDayTime(7300);
            t.w.setWeatherParameters(12000,0,false,false);
            s.facing(b);
            t.delay=27;
        });
        t.run(()->{
            s.wall(true);
            for (int x=-10;x<=13;x++) {
                for (int y=0;y<6;y++)t.w.setBlockAndUpdate(b.offset(x,y,-6),Blocks.AIR.defaultBlockState());
                t.w.setBlockAndUpdate(b.offset(x,-1,-8),Blocks.POLISHED_ANDESITE.defaultBlockState());
            }
            row(s,b.offset(-9,1,3),"horn","bell","geophone");
            row(s,b.offset(-5,1,3),"lens","periscope","watch");
            row(s,b.offset(-1,0,3),"last_seal","escape");
            row(s,b.offset(3,0,3),"fabricator","charger","shredder");
            row(s,b.offset(7,0,3),"booster","cistern","sluice","diffuser");
            row(s,b.offset(11,0,3),"battery","cell");
            t.delay=4;
        });
        t.run(()->{
            row(s,b.offset(-9,0,-3),"lancer","ratchet","squall","dummy");
            row(s,b.offset(-4,0,-3),"blower","duct");
            for (var id:new String[]{"damper","grille","lamp"}) {
                var at=b.offset(id.equals("damper")?-2:id.equals("grille")?-1:0,0,-3);
                var back=at.south();
                t.w.setBlockAndUpdate(back,Blocks.POLISHED_TUFF.defaultBlockState());
                s.facing(at);
                t.hand(t.kit(id+"_standard"));
                t.use(back);
                check(t.node(at).front()==Direction.NORTH,"north-facing "+id);
                t.hand(ItemStack.EMPTY);
            }
            for (int i=1;i<=3;i++)
                t.w.setBlockAndUpdate(b.offset(i,0,-2),Blocks.POLISHED_TUFF.defaultBlockState());
            row(s,b.offset(1,0,-3),"distributor","meter","inlet");
            for (var id:new String[]{"wind","solar"}) {
                boolean wind=id.equals("wind");
                var at=b.offset(wind?7:9,0,-3);
                s.place(at.south().east(wind?-1:1),"cell","standard");
                s.place(at.south(),"cable","standard");
                s.place(at,id,"standard");
            }
            t.hand(ItemStack.EMPTY);
            s.point(158,78.83,51.58,158.44,78.53,53.42);
            t.delay=24;
        });
        s.lens("polar-bell",157.76,78.83,51.58,158.44,78.48,53.57);
        s.lens("polar-glass",163.28,78.77,51.64,162.41,78.51,53.49);
        s.lens("polar-seal",165.44,77.97,51.97,166.04,77.54,53.48);
        s.lens("polar-shop",169.72,78.48,51.66,170.43,77.54,53.42);
        s.lens("polar-water",175.83,78.25,51.22,175.01,77.49,53.48);
        s.lens("polar-pack",179.13,78.57,51.69,177.94,77.91,53.48);
        s.lens("polar-pair",156.39,78.15,45.71,158.11,77.59,47.31);
        s.lens("polar-ice",160.47,78.25,45.69,159.82,77.55,47.43);
        s.lens("polar-air",163.27,78.18,44.85,164.23,77.55,47.38);
        s.lens("polar-relay",169.09,78.01,45.56,168.35,77.58,47.45);
        s.lens("polar-roof",176.11,79.97,43.89,174.21,78.91,47.51);
        s.lens("polar-sun",176.32,78.97,46.14,175.53,77.56,47.43);
        s.lens("polar-vane",175.68,80.52,49.12,173.55,80.19,47.92);
        t.run(()->pass("polar equipment from recipes at normal scale"));
    }

    private static void row(StageTrial s,BlockPos start,String... ids) {
        for (int i=0;i<ids.length;i++) {
            var at=start.east(i);
            if (at.getY()>s.base.getY())
                s.t.w.setBlockAndUpdate(at.below(),Blocks.POLISHED_TUFF.defaultBlockState());
            s.place(at,ids[i],"standard");
        }
    }
}
