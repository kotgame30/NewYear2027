package shelterchecks;

import frostbases.*;
import static frostbases.StationMenu.*;
import static shelterchecks.PowerTrial.check;
import static shelterchecks.PowerTrial.pass;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Disposable private yard. A real powered beam and lens, a physical print
 * and a local role change. The camera API never supplies the intruder pixels. */
final class PhotoTrial {
    private static final BlockPos TV=new BlockPos(142,72,19), LENS=TV.east(3), BEAM=LENS.east(), CUT=LENS.south();
    private final PowerTrial t;
    private final ServerPlayer p;
    private final Item photo=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:impression"));
    private PhotoTrial(PowerTrial t){this.t=t;p=t.p;}
    static void schedule(PowerTrial t,String mode){
        check(mode.equals("buyer13"),"private print scenario");
        new PhotoTrial(t).run();
    }
    private void face(BlockPos a){
        t.view(a.getX()+.5,72,a.getZ()-2.35,a.getX()+.5,a.getY()+.5,a.getZ()+.5);
    }
    private void put(BlockPos at,String name){
        face(at);
        var item=t.kit(name+"_standard");
        if(name.equals("battery"))CustomData.update(DataComponents.CUSTOM_DATA,item,n->n.putInt("remaining_fe",150000));
        t.hand(item);
        var floor=at.below();
        var action=p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
        check(action.consumesAction() && t.w.getBlockEntity(at) instanceof PowerNode,"installation "+name);
    }
    private void mount(){
        t.select(0);
        // The furnished campaign copy already contains a starter supply.
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(Items.PAPER))inv.removeItemNoUpdate(i);
        for(int x=139;x<=149;x++)for(int z=10;z<=21;z++){
            var at=new BlockPos(x,71,z);
            check(t.w.hasChunkAt(at) && t.w.getBlockState(at).isAir() && t.w.getBlockState(at.above()).isAir(),"free floor "+at);
            t.w.setBlockAndUpdate(at,Blocks.POLISHED_TUFF.defaultBlockState());
        }
        put(TV.west(2).south(),"battery");
        for(int i=-1;i<=4;i++)put(TV.south().east(i),"cable");
        put(TV,"viewer");put(LENS,"lens");put(BEAM,"beam");
        t.w.setBlockAndUpdate(BEAM.north(8),Blocks.POLISHED_ANDESITE.defaultBlockState());
        t.hand(ItemStack.EMPTY);face(TV);t.delay=23;
    }
    private void show(){
        face(TV);
        t.use(TV);
        check(p.containerMenu instanceof StationMenu,"physical monitor "+p.containerMenu);
        p.containerMenu.broadcastChanges();t.delay=12;
    }
    private boolean key(int id){
        return p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,id);
    }
    private CompoundTag state(){return t.node(TV).saveWithoutMetadata(t.w.registryAccess()).getCompound("post");}
    private int count(Item kind){return p.getInventory().countItem(kind);}
    private void cross(){
        t.badge(true);
        t.view(146.5,72,14.5,145.5,72.5,19.5);t.delay=14;
    }
    private void crouch(){
        p.setShiftKeyDown(true);
        var to=TV.getCenter().add(0,-.27,-.4375);
        p.lookAt(Anchor.EYES,to);
        var hit=t.w.clip(new ClipContext(p.getEyePosition(),to.add(0,0,.03),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(TV),"physical lip "+hit);
        p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        t.delay=0;
    }
    private void hold(int ticks){
        for(int i=0;i<ticks;i++)t.run(()->{
            if(p.getMainHandItem().isEmpty())crouch();
            t.delay=0;
        });
    }
    private void run(){
        t.run(this::mount);
        t.run(()->{
            for(var at:new BlockPos[]{TV,LENS,BEAM})
                check(t.node(at).front()==Direction.NORTH && (t.node(at).dial()&3)==3,"live north device "+at);
            show();
        });
        t.run(()->{
            check(count(Items.PAPER)==0 && !key(EXPOSE) && !state().getBoolean("trayPaper"),"empty tray blocks exposure");
            p.getInventory().setItem(12,new ItemStack(Items.PAPER));t.delay=12;
        });
        t.run(()->{
            check(key(EXPOSE) && state().getBoolean("trayPaper") && count(Items.PAPER)==0,"exactly one reserved paper");
            p.closeContainer();t.w.removeBlock(CUT,false);t.delay=17;
        });
        t.run(()->{
            check(state().getBoolean("trayPaper") && !state().hasUUID("trayPhoto"),"no phantom print");
            put(CUT,"cable");t.hand(ItemStack.EMPTY);t.delay=19;
        });
        t.run(this::cross);
        t.run(()->{
            check((t.node(BEAM).dial()&4)!=0 && state().getBoolean("trayPaper") && !state().hasUUID("trayPhoto"),
                "new beam after reconnect cannot replay the cancelled order");
            t.badge(false);show();
        });
        t.run(()->{
            check(key(EJECT) && count(Items.PAPER)==1 && !state().getBoolean("trayPaper"),"exact refund");
            pass("no stock or broken link, no capture, physical blank returned once");
            t.delay=58;
        });
        t.run(()->{
            check(key(EXPOSE) && count(Items.PAPER)==0,"rearmed after actual refund");
            p.closeContainer();t.delay=9;
        });
        t.run(this::cross);
        t.run(()->{
            var hidden=state();
            var publicTag=t.node(TV).getUpdateTag(t.w.registryAccess());
            check(hidden.hasUUID("trayPhoto") && !hidden.getBoolean("trayPaper") && !hidden.contains("rgb") &&
                !publicTag.contains("trayPhoto") && !publicTag.contains("rgb") &&
                (publicTag.getInt("instrument")&(1<<22))!=0,"one opaque output token and public paper indicator "+hidden);
            check(count(photo)==0 && count(Items.PAPER)==0,"no copy sent to the owner");
            face(TV);PowerTrial.shot="auto-print-tray";t.delay=11;
        });
        hold(12);
        t.run(()->{
            t.view(143.06,72,16.65,142.5,72.23,19.0625);
            crouch();
        });
        hold(11);
        t.run(()->{
            check(count(photo)==0 && state().hasUUID("trayPhoto"),"movement interrupted seizure");
            pass("one real call, no pixels before pickup, movement interrupts an unfinished pull");
            t.delay=0;
        });
        hold(16);
        t.run(()->{
            p.setShiftKeyDown(false);
            check(count(photo)==1 && p.getMainHandItem().is(photo) && !state().hasUUID("trayPhoto"),
                "physical photograph in raider hand "+p.getMainHandItem());
            var tag=p.getMainHandItem().get(DataComponents.CUSTOM_DATA).copyTag();
            check(tag.size()==1 && !tag.contains("rgb"),"one opaque reference, no pixels or author");
            p.gameMode.useItem(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
            check(p.containerMenu instanceof PrintMenu && p.containerMenu.stillValid(p),"physical sheet opens");
            PowerTrial.shot="ui-auto-print";t.delay=13;
        });
        t.run(()->{
            var ui=p.containerMenu;
            var bag=p.getInventory();
            bag.setItem(15,bag.removeItemNoUpdate(bag.selected));
            check(ui instanceof PrintMenu && !ui.stillValid(p),"moving the paper invalidates the reader");
            p.closeContainer();t.badge(false);show();
        });
        t.run(()->{
            check(!key(EJECT) && count(photo)==1,"no second copy after the race");
            p.getInventory().setItem(12,new ItemStack(Items.PAPER));t.delay=15;
        });
        t.run(()->{
            check(key(PRINT) && count(photo)==2 && count(Items.PAPER)==0,"existing manual exposure remains paid");
            pass("physical raider pickup, stale reader closes, owner cannot claim again, manual print still works");
            var bag=p.getInventory();
            int spare=bag.getFreeSlot();
            check(spare>=0,"one fixture slot");
            bag.setItem(spare,new ItemStack(Items.PAPER,2));
            for(int i=0;i<36;i++)if(bag.getItem(i).isEmpty())bag.setItem(i,new ItemStack(Items.COBBLESTONE));
            p.inventoryMenu.broadcastChanges();t.delay=14;
        });
        t.run(()->{
            check(p.getInventory().getFreeSlot()<0 && key(EXPOSE) && count(Items.PAPER)==1,
                "reservation from a stack in a full inventory");
            t.delay=9;
        });
        t.run(()->{
            check(key(EJECT) && count(Items.PAPER)==2 && count(photo)==2 && !state().getBoolean("trayPaper"),
                "clean paper merged without dropping the two prints");
            p.closeContainer();
            pass("single blank returned to its plain stack even in a full inventory");
        });
    }
}
