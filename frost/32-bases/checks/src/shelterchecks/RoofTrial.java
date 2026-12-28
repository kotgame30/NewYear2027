package shelterchecks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import static shelterchecks.PowerTrial.*;

/** Open-air daylight check in the same disposable world as StageTrial.
 * Six real generators under load. The back wall is a separate, unpowered
 * optical check of the fixtures in afternoon light and at the default FOV. */
final class RoofTrial {
    private static final String[] WORKS={"standard","despicable","phineas"};
    private static final String[] TOP={"trip","beam","watch","geophone","moth","horn"};
    private static final String[] DESK={"escape","sequencer","dispatch","patrol","viewer","last_seal"};

    private RoofTrial(){}

    static void schedule(PowerTrial t){
        StageTrial s=new StageTrial(t);
        BlockPos b=s.base;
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
            // Remove the near backdrop so that no wall shadows the rotors.
            for(int x=-10;x<=13;x++){
                for(int y=0;y<6;y++)t.w.setBlockAndUpdate(b.offset(x,y,-6),Blocks.AIR.defaultBlockState());
                t.w.setBlockAndUpdate(b.offset(x,-1,-8),Blocks.POLISHED_ANDESITE.defaultBlockState());
            }
            for(int i=0;i<WORKS.length;i++){
                String series=WORKS[i];
                BlockPos centre=b.east(7*(i-1));
                for(int j=0;j<TOP.length;j++){
                    BlockPos plinth=centre.offset(j-3,0,3);
                    t.w.setBlockAndUpdate(plinth,Blocks.POLISHED_TUFF.defaultBlockState());
                    s.place(plinth.above(),TOP[j],series);
                    s.place(plinth.north(),DESK[j],series);
                }
                BlockPos mast=centre.north(3).west(),panel=mast.east(2);
                for(BlockPos at:new BlockPos[]{mast,panel}){
                    // Keep the two loads on independent lines. Each northern
                    // collector feeds the SIDE of a cell through a rear elbow.
                    s.place(at.south().east(at.equals(mast)?-1:1),"cell",series);
                    s.place(at.south(),"cable",series);
                    s.place(at,at.equals(mast)?"wind":"solar",series);
                }
            }
            s.point(166,81.4,37.91,166,78.74,47.9);
            t.delay=41;
        });
        t.run(()->{
            for(int i=0;i<WORKS.length;i++){
                BlockPos mast=b.east(7*(i-1)).north(3).west();
                for(BlockPos at:new BlockPos[]{mast,mast.east(2)}){
                    var n=t.node(at);
                    check(n.localRate()>0,WORKS[i]+" "+n.type()+" "+n.status()+" "+n.localRate());
                    check(t.node(at.south().east(at.equals(mast)?-1:1)).charge()>0,
                        WORKS[i]+" "+n.type()+" charges its own cell");
                }
            }
            shot="roof-works";
            t.delay=5;
        });
        for(int i=0;i<WORKS.length;i++){
            String name=WORKS[i];
            double x=b.getX()+7*(i-1);
            s.lens("roof-"+name,x+1.24,79.8,43.04,x,78.97,47.47);
            s.lens("rotor-"+name,x-.21,80.6,45.07,x-.5,80.32,47.51);
            s.lens("solar-"+name,x+2.01,78.43,45.99,x+1.47,77.56,47.48);
            s.lens("wall-"+name,x+.12,78.57,50.28,x,78.09,53.01);
            s.lens("sensors-"+name,x-1.6,78.67,51.61,x-1.5,78.48,53.69);
            s.lens("alarm-"+name,x+1.48,78.74,51.61,x+1.5,78.46,53.67);
            s.lens("rack-"+name,x-1.24,77.84,50.54,x-1.49,77.5,52.37);
            s.lens("desk-"+name,x+1.22,77.88,50.51,x+1.48,77.54,52.36);
        }
        t.run(()->pass("three working masts and solar collectors under load, 36 wall fixtures"));
    }
}
