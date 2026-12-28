package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class StreetTrial {
    final PowerTrial t;
    final ReleaseTrial r;
    final BlockPos entry=pt(-6,61,2),bell=pt(-4,63,1),drive=pt(-9,64,8);
    final BlockPos gun,decoy;
    static BlockPos pt(int x,int y,int z){return new BlockPos(144+x,y,z);}
    StreetTrial(PowerTrial t){
        this.t=t;r=new ReleaseTrial(t);
        boolean variant=java.nio.file.Files.isRegularFile(t.save.resolve("EAST-BAY"));
        gun=pt(variant?-4:-6,61,7);
        decoy=pt(variant?-6:-4,61,7);
    }
    void back(BlockPos pos){t.view(pos.getX()+.67,61,8.63,pos.getX()+.67,61.32,7.88);}
    void panel(BlockPos pos,int command){
        t.hand(ItemStack.EMPTY);
        r.operation(pos,new Vec3(0,.15,0),command);
        t.delay=8;
    }
    void prep(){
        t.run(()->{
            t.select(0);
            back(gun);
            t.delay=23;
        });
        t.run(()->{
            for(var at:new BlockPos[]{gun,decoy,drive,bell,pt(-6,63,3),gun.getX()==140?pt(-12,61,4):pt(-11,61,2)}){
                var n=t.node(at);
                System.out.println("FROSTBASES FORECOURT "+at+" "+n.type()+" "+n.face()+" "+n.status()+" "+n.dial());
            }
            check(t.w.getBlockState(entry).is(Blocks.SPRUCE_DOOR) && t.w.getBlockState(entry.above()).is(Blocks.SPRUCE_DOOR),"outer fir door");
            check(t.w.getBlockState(entry.above().north()).hasProperty(BlockStateProperties.FACING),"witness by the frame");
            t.hand(r.item("round",4));
            var h=r.pick(gun,new Vec3(.17,-.42,.25));
            var m=TurretHandle.pick(t.node(gun),t.p.getEyePosition(),h);
            check(m!=null && m.x()>8,"rear loader "+h.getLocation()+" "+h.getDirection());
            r.tap(h);
            check(t.p.getMainHandItem().isEmpty(),"empty loader");
            t.delay=8;
        });
        t.run(()->panel(gun,SettingDial.FUNCTION+2));
        t.run(()->panel(gun,StationMenu.SWITCH));
        t.run(()->{back(decoy);t.delay=7;});
        t.run(()->panel(decoy,StationMenu.SWITCH));
        t.run(()->{
            check((t.node(gun).dial()&3)==3 && (t.node(gun).dial()>>4&7)==4,"loaded and working "+t.node(gun).dial());
            check((t.node(decoy).dial()&3)==3,"decoy powered "+t.node(decoy).dial());
            pass("watch post installed by hand, guard and moving decoy armed");
            back(pt(1,61,7));t.delay=12;
        });
        var sentry=pt(1,61,7);
        t.run(()->{
            t.hand(r.item("round",3));
            r.tap(r.pick(sentry,new Vec3(.17,-.42,.25)));
            check(t.p.getMainHandItem().isEmpty(),"load 3 at the second line");
            t.delay=8;
        });
        t.run(()->panel(sentry,SettingDial.FUNCTION+2));
        t.run(()->panel(sentry,StationMenu.SWITCH));
        t.run(()->{
            check((t.node(sentry).dial()&3)==3 && (t.node(sentry).dial()>>4&7)==3,"battery and three rounds at the front arch");
            check(t.node(pt(-3,63,11)).type()==PowerType.HORN,"actual alarm inside the bunker");
            for(int j=0;j<3;j++)check(t.w.getBlockState(pt(-8,60-j,18+j)).is(Blocks.POLISHED_TUFF_STAIRS),"stairs above ice chamber "+j);
            for(int j=-5;j<=-1;j+=2){
                var store=t.w.getBlockEntity(pt(j,61,37));
                check(store instanceof net.minecraft.world.Container c && !c.getItem(6).isEmpty(),"hands-on stock "+j);
            }
            t.view(133.5,61,3.54,134.5,62.55,6.2);t.delay=25;
        });
        t.run(()->{
            float speed=t.rpm(pt(-10,63,6)),fan=t.rpm(pt(-10,64,8));
            System.out.println("FROSTBASES DRIVES press="+speed+" fan="+fan+" intake="+t.node(drive).dial());
            check(Math.abs(speed)>=16 && Math.abs(fan)>=64,"real spinning press and reversing fan");
            check((t.node(drive).dial()&(1<<19))!=0,"actual kinetic coupling");
            pass("front shift ready");
            t.hand(ItemStack.EMPTY);t.delay=10;
        });
    }
}
