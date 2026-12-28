package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** Disposable Yard 13. Only the small purpose-built line is new. Signals
 * come from ordinary block actions, a powered horn and a real paper debit. */
final class PrivateTrial {
    // The test client alone can open a brief gap in vanilla background music.
    static volatile boolean beforeOpening;
    static volatile int themes,interruptions,replies,prints;
    private static final BlockPos HOME=new BlockPos(147,61,17);
    private static final BlockPos TV=new BlockPos(142,72,19),LENS=TV.east(3),
        DESK=TV.east(4),HORN=TV.east(5),CONTACT=TV.east(6);
    private final PowerTrial t;
    private final Item photo=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:impression"));
    private int paper,images;
    private PrivateTrial(PowerTrial t){this.t=t;}
    static void schedule(PowerTrial t){new PrivateTrial(t).sequence();}

    private void face(BlockPos at){
        t.view(at.getX()+.5,at.getY(),at.getZ()-2.35,at.getX()+.5,at.getY()+(at==HOME?.94:.5),at.getZ()+.5);
    }
    private void install(BlockPos at,String name){
        face(at);
        var item=t.kit(name+"_despicable");
        if(name.equals("battery"))CustomData.update(DataComponents.CUSTOM_DATA,item,n->n.putInt("remaining_fe",150000));
        t.hand(item);
        var floor=at.below();
        var result=t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
        check(result.consumesAction() && t.node(at).type().id().equals(name),"mount "+name);
    }
    private void bench(){
        for(int x=139;x<=149;x++)for(int z=10;z<=21;z++){
            var at=new BlockPos(x,71,z);
            check(t.w.hasChunkAt(at) && t.w.getBlockState(at).isAir() && t.w.getBlockState(at.above()).isAir(),
                "free space for temporary line "+at);
            t.w.setBlockAndUpdate(at,(x%3==0?Blocks.POLISHED_ANDESITE:Blocks.POLISHED_TUFF).defaultBlockState());
        }
        install(TV.west(2).south(),"battery");
        for(int i=-1;i<=5;i++)install(TV.south().east(i),"cable");
        install(TV,"viewer");install(LENS,"lens");install(DESK,"patrol");install(HORN,"horn");
        t.w.setBlockAndUpdate(LENS.north(7),Blocks.COPPER_BLOCK.defaultBlockState());
        t.w.setBlockAndUpdate(LENS.north(7).east(),Blocks.SEA_LANTERN.defaultBlockState());
        t.hand(ItemStack.EMPTY);face(HOME);beforeOpening=true;t.delay=34;
    }
    private void owner(){
        t.use(HOME);
        check(t.p.containerMenu instanceof Panel view && view.view().style()==Panel.Style.HOME &&
            view.view().lines().stream().anyMatch(x->x.mark()==Panel.Mark.KEY && x.enabled()),"owner's controller");
    }
    private void contact(boolean high){
        check(high?t.w.isEmptyBlock(CONTACT):t.w.getBlockState(CONTACT).is(Blocks.REDSTONE_BLOCK),"switching test contact");
        t.w.setBlockAndUpdate(CONTACT,(high?Blocks.REDSTONE_BLOCK:Blocks.AIR).defaultBlockState());
    }

    private void sequence(){
        t.run(()->{
            check(!t.p.isCreative(),"survival trial");
            t.select(0);t.hand(ItemStack.EMPTY);face(HOME);
            t.delay=27;
        });
        t.run(this::bench);
        t.run(()->{
            for(var at:new BlockPos[]{TV,LENS,DESK,HORN})
                check((t.node(at).dial()&3)==3 && t.node(at).series()==EquipmentSeries.DESPICABLE,"powered "+at);
            check(t.w.getBlockEntity(HOME) instanceof Node n && n.core() &&
                n.series()!=EquipmentSeries.STANDARD && n.display()==Node.Display.NORMAL,"active themed core");
            beforeOpening=false;
            owner();pass("first explicit owner opening");t.delay=21;
        });
        t.run(()->{contact(true);t.delay=23;});
        t.run(()->{
            int bits=t.node(HORN).dial();
            check((bits&7)==7 && (bits>>>11&7)==1,"actual alarm from a live powered input "+bits);
            pass("independent redstone alarm over owner's opening");
            contact(false);t.p.closeContainer();t.delay=89;
        });
        t.run(()->{
            check((t.node(HORN).dial()&4)==0,"alarm reset");
            owner();pass("second owner opening, no delayed or repeated theme");t.delay=20;
        });
        t.run(()->{
            face(TV);
            var bag=t.p.getInventory();
            bag.setItem(12,new ItemStack(Items.PAPER,2));bag.setItem(13,ItemStack.EMPTY);
            t.p.inventoryMenu.broadcastChanges();
            paper=bag.countItem(Items.PAPER);images=bag.countItem(photo);
            t.delay=15;
        });
        t.run(()->{
            t.use(TV);
            check(t.p.containerMenu instanceof StationMenu desk && desk.type==PowerType.VIEWER,"owner's monitor");
            t.p.containerMenu.broadcastChanges();t.delay=21;
        });
        t.run(()->{
            var desk=t.p.containerMenu;
            check(desk instanceof StationMenu && desk.clickMenuButton(t.p,StationMenu.PRINT),"print real exposed frame");
            check(!desk.clickMenuButton(t.p,StationMenu.PRINT),"no second debit or sound on replay");
            var bag=t.p.getInventory();
            check(bag.countItem(Items.PAPER)==paper-1 && bag.countItem(photo)==images+1,"one developed paper photo");
            pass("manual print accepted once");shot="ui-private-proof";t.delay=46;
        });
        t.run(()->{face(DESK);t.delay=12;});
        t.run(()->{
            t.use(DESK);
            check(t.p.containerMenu instanceof StationMenu desk && desk.type==PowerType.PATROL,"live patrol desk");
            t.delay=9;
        });
        t.run(()->{
            check(t.p.containerMenu.clickMenuButton(t.p,StationMenu.TEST),"test horn through owner control");
            face(HORN);t.delay=20;
        });
        t.run(()->{
            int bits=t.node(HORN).dial();
            check((bits&7)==7 && (bits>>>11&7)==4,"live training call "+bits);
            pass("audible drill after cancelled alarm");
            t.delay=37;
        });
        t.run(()->{
            check((t.node(HORN).dial()&4)==0,"training call ended");
            face(HOME);t.delay=14;
        });
        t.run(()->{
            var mode=System.getProperty("frostbases.sceneCheck","");
            if(mode.isEmpty() || !Boolean.getBoolean("frostbases.clientCheck"))return;
            boolean local="local".equals(mode);
            pass("heard intros "+themes+", interrupted "+interruptions+", photos "+prints+", drill replies "+replies);
            check(themes==(local?1:0) && interruptions==(local?1:0),"first theme, fade, quiet on second opening");
            check(replies==(local?1:0),"single optional drill response");
            if(Boolean.getBoolean("frostbases.forcePrint"))check(prints==(local?1:0),"single optional laugh");
        });
    }
}
