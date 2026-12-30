package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Fixed focal lengths and identical physical loads for the two art passes.
 * Test only, all inputs are confined to a disposable world. */
final class StageTrial {
    final PowerTrial t;
    final ReleaseTrial r;
    final BlockPos base=new BlockPos(166,77,50);
    final BlockPos horn=base.west(4).above(),turbo=base.east(4),spare=base.east(8);
    StageTrial(PowerTrial t){this.t=t;r=new ReleaseTrial(t);}
    static void schedule(PowerTrial t,String mode){
        var s=new StageTrial(t);
        if(mode.equals("gear13"))s.gallery();else s.frames();
    }
    void facing(BlockPos at){t.view(at.getX()+.5,77,at.getZ()-2.35,at.getX()+.5,at.getY()+.5,at.getZ()+.5);}
    void place(BlockPos at,String id,String series){
        facing(at);
        t.hand(t.kit(id+"_"+series));
        var floor=at.below();
        t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
        if(id.equals("core")||id.equals("vault"))
            check(t.w.getBlockEntity(at) instanceof Node,"real "+id);
        else check(t.node(at).type().id().equals(id),"real "+id);
        t.hand(ItemStack.EMPTY);
    }
    void wall(boolean gallery){
        for(int x=-10;x<=13;x++)for(int z=-7;z<=5;z++){
            var floor=x%4==0?Blocks.POLISHED_DEEPSLATE:Blocks.POLISHED_ANDESITE;
            t.w.setBlockAndUpdate(base.offset(x,-1,z),floor.defaultBlockState());
            for(int y=0;y<6;y++){
                boolean strut=x%4==2 || x%4==-2;
                var tile=(z==4 || z==-6) && (x<-6 || x>=10 || y<5)?
                    strut?y==3?Blocks.OCHRE_FROGLIGHT:Blocks.DEEPSLATE_TILES:
                        y==4 || y==3 && (x&1)==0?Blocks.TINTED_GLASS:y==0?Blocks.POLISHED_TUFF:Blocks.WAXED_WEATHERED_CUT_COPPER:Blocks.AIR;
                t.w.setBlockAndUpdate(base.offset(x,y,z),tile.defaultBlockState());
            }
        }
        if(gallery)return;
        t.w.setBlockAndUpdate(horn.below(),Blocks.POLISHED_TUFF.defaultBlockState());
        t.w.setBlockAndUpdate(horn.west().below(),Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
        t.w.setBlockAndUpdate(horn.west(),Blocks.LEVER.defaultBlockState());
        for(var g:new BlockPos[]{base,turbo,spare}){
            place(g.south().east(),"battery","despicable");
            place(g.south(),"cable","despicable");
            place(g,g==turbo?"turbo":"generator","despicable");
        }
        place(horn.south().below(),"cable","despicable");
        place(horn.south(),"cable","despicable");
        place(horn,"horn","despicable");
        for(int x=1;x<4;x++)place(horn.south().below().east(x),"cable","despicable");
    }
    void start(BlockPos at){
        facing(at);t.select(0);
        t.p.getInventory().setItem(3,new ItemStack(Items.COAL,6));
        t.p.setShiftKeyDown(true);
        try{t.use(at);}finally{t.p.setShiftKeyDown(false);}
        check(t.p.containerMenu instanceof PowerMenu,"fuel");
        var m=(PowerMenu)t.p.containerMenu;
        int coal=m.slots.stream().filter(s->s.getItem().is(Items.COAL)).findFirst().orElseThrow().index;
        m.clicked(coal,0,ClickType.PICKUP,t.p);m.clicked(0,0,ClickType.PICKUP,t.p);
        check(m.getCarried().isEmpty() && m.getSlot(0).getItem().getCount()==6,"load from bag");
        check(m.clickMenuButton(t.p,0),"ignition");t.p.closeContainer();
    }
    void point(double x,double y,double z,double tx,double ty,double tz){
        t.view(x,y-t.p.getEyeHeight(),z,tx,ty,tz);
    }
    void lens(String id,double x,double y,double z,double tx,double ty,double tz){
        t.run(()->{point(x,y,z,tx,ty,tz);shot=id;t.delay=3;});
    }
    void trigger(BlockPos at){
        var node=t.w.getBlockEntity(at);
        var cap=InatorButton.fitting(node);
        var eye=t.p.getEyePosition();
        var tip=Vec3.atLowerCornerOf(at).add(1-cap.x()/16,cap.y()/16,(cap.z()-1.89*cap.size())/16);
        var pt=eye.lerp(tip,(at.getZ()-eye.z)/(tip.z-eye.z));
        var h=new BlockHitResult(pt,Direction.NORTH,at,false);
        check(InatorButton.pointsAt(node,eye,h),"cap alignment");
        t.p.gameMode.useItemOn(t.p,t.w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,h);
        check(t.p.containerMenu==t.p.inventoryMenu,"the cap did not open a real panel");
    }
    void gallery(){
        t.run(()->{
            t.p.setGameMode(GameType.CREATIVE);
            t.p.getAbilities().flying=true;t.p.onUpdateAbilities();
            t.p.getInventory().clearContent();t.select(0);facing(base);
            t.delay=23;
        });
        t.run(()->{
            wall(true);
            place(base.west(4),"core","despicable");
            place(base,"core","phineas");
            place(turbo,"vault","despicable");
            place(spare,"vault","phineas");
            place(base.west(8),"hatch","despicable");
            point(161.6,79.7,45.4,162.41,77.85,50.2);
            t.delay=26;
        });
        lens("art-core-3",161.64,78.73,47.51,162.5,78.07,50.45);
        lens("snap-art-core",162.32,78.54,48.88,162.47,78.49,50.36);
        lens("art-core-work",162.94,78.65,48.99,162.52,78.51,50.34);
        lens("art-core-back",162.22,78.73,52.92,162.5,78.42,50.64);
        lens("art-tower",165.61,78.68,47.67,166.48,78.08,50.42);
        lens("art-guest",166.5,77.67,48.65,166.5,77.53,50.43);
        t.run(()->{trigger(base);t.delay=12;});
        t.run(()->{shot="snap-guest";t.delay=14;});
        t.run(()->{shot="snap-guest-hat";t.delay=20;});
        t.run(()->{shot="snap-guest-after";t.delay=20;});
        lens("art-tower-back",166.5,78.75,52.59,166.51,78.72,50.51);
        lens("art-box",168.91,78.71,47.95,170.07,77.96,50.27);
        lens("art-box-back",170.4,78.78,53.01,170,77.85,50.52);
        lens("art-secretary",173.2,78.67,47.85,174.07,78.02,50.24);
        t.run(()->{trigger(spare);t.delay=17;});
        t.run(()->{shot="snap-secretary";t.delay=22;});
        lens("art-bolt",158.47,78.59,48.48,158.53,78.05,50.42);
        t.run(()->{t.use(base.west(8));t.delay=10;});
        t.run(()->{shot="snap-bolt";t.delay=9;});
    }
    void frames(){
        t.run(()->{
            t.p.setGameMode(GameType.CREATIVE);
            t.p.getAbilities().flying=true;t.p.onUpdateAbilities();
            t.p.getInventory().clearContent();t.select(0);facing(base);
            t.delay=23;
        });
        t.run(()->{wall(false);t.delay=12;});
        lens("art-off",162.02,78.93,48.76,162.49,78.56,50.4);
        for(var p:new BlockPos[]{base,turbo,spare})t.run(()->{start(p);t.delay=10;});
        t.run(()->{
            pass("powering cabinets "+t.node(base).localRate()+" "+t.node(turbo).localRate()+" "+t.node(spare).localRate());
            check(t.node(base).moving() && t.node(turbo).moving() && t.node(spare).moving(),"motors delivering");
            t.p.getAbilities().flying=true;t.p.onUpdateAbilities();
            t.delay=12;
        });
        lens("art-engine",166,78.64,48.94,166,77.53,50.4);
        lens("art-engine-34",165.41,78.64,48.96,166.04,77.59,50.29);
        lens("art-engine-3",166,78.53,47.26,166,77.46,50.42);
        lens("art-engine-back",166.5,79.18,52.94,166.15,77.54,50.64);
        lens("art-turbo",170.6,78.64,48.97,170.1,77.58,50.35);
        lens("art-turbo-3",169.23,78.63,47.27,170.1,77.46,50.47);
        lens("art-second",174.21,78.64,48.88,174,77.52,50.51);
        lens("art-aisle",161.16,78.89,45.46,167.52,77.49,50.48);
        lens("art-horn",162.46,78.81,48.87,162.5,78.52,50.44);
        t.run(()->{
            t.w.setBlockAndUpdate(horn.west(),Blocks.LEVER.defaultBlockState().setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED,true));
            t.delay=9;
        });
        t.run(()->{check((t.node(horn).dial()&4)!=0,"live horn "+t.node(horn).dial());shot="snap-beacons";t.delay=10;});
        t.run(()->{shot="snap-beacons-on";t.delay=21;});
        t.run(()->{t.w.setBlockAndUpdate(horn.west(),Blocks.LEVER.defaultBlockState());t.delay=26;});
        t.run(()->{check((t.node(horn).dial()&4)==0,"horn stops");shot="art-horn-stop";});
        t.run(()->{
            check(t.node(base).weightRaised(),"hot latch");
            facing(base);t.p.setShiftKeyDown(true);
            try{t.use(base);}finally{t.p.setShiftKeyDown(false);}
            check(t.p.containerMenu instanceof PowerMenu && t.p.containerMenu.clickMenuButton(t.p,0),"stop");
            t.p.closeContainer();t.delay=11;
        });
        t.run(()->{
            check(!t.node(base).moving() && t.node(base).weightRaised(),"the valve lingers");
            point(163.87,78.64,50.2,165.09,77.55,50.42);shot="warm-link";t.delay=158;
        });
        t.run(()->{
            check(!t.node(base).weightRaised(),"pressure released");
            pass("loaded motor first, stopped but latched, then weight and chain settled");shot="cold-link";
        });
    }
}
