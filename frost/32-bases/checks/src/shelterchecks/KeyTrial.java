package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class KeyTrial {
    static volatile boolean sneak,take;
    static void schedule(PowerTrial t){
        var m=new GuideTrial(t);
        var a=m.contact;
        var b=m.bell;
        t.run(()->{
            t.p.setGameMode(GameType.SURVIVAL);
            t.select(0);
            t.p.getInventory().clearContent();
            t.view(169.5,76,48.5,169,78,45);
            t.delay=16;
        });
        t.run(()->{
            m.setup();
            t.select(0);
            t.p.getInventory().add(t.kit("trip_standard"));
            t.p.getInventory().add(t.kit("bell_phineas"));
            var wire=t.kit("cable_standard");wire.setCount(4);t.p.getInventory().add(wire);
            t.p.getInventory().add(Part.SPANNER.stack());
            t.delay=12;
        });
        for(int i=0;i<4;i++){final int j=i;t.run(()->m.mount("cable",m.entry.above(2).east(j)));}
        t.run(()->m.mount("trip",a));
        t.run(()->m.mount("bell",b));
        t.run(()->{
            t.view(168.5,76,49,168.5,78.5,46.2);
            m.pick("");
            var tag=new ItemStack(Items.NAME_TAG);
            tag.set(DataComponents.CUSTOM_NAME,Component.literal("У ворот"));
            t.hand(tag);m.press(a,new Vec3(0,0,-.32));
            t.hand(ItemStack.EMPTY);m.pick("spanner");
            m.press(a,new Vec3(0,0,-.32));
            if(t.p.containerMenu instanceof FittingMenu f)check(f.clickMenuButton(t.p,FittingMenu.SETTINGS),"open switchboard");
            check(t.p.containerMenu instanceof StationMenu,"wrench entry");
            t.delay=7;
        });
        t.run(()->{
            check(t.p.containerMenu.clickMenuButton(t.p,SettingDial.LINE+3),"select fourth circuit");
            t.delay=9;
        });
        t.run(()->{
            check(reading.getString("zone").equals("4 · У ворот"),"label "+reading.getString("zone"));
            shot="ui-wrench-setting";
        });
        t.run(()->{take=true;t.delay=13;});
        t.run(()->{
            check(!take && t.p.containerMenu==t.p.inventoryMenu,"close source");
            t.p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SPRUCE_PLANKS,8));
            t.view(171.5,76,49,171.5,78.54,46.3);
            pointer=true;t.delay=8;
        });
        t.run(()->{shot="field-key-note";});
        t.run(()->{tap=true;t.delay=9;});
        t.run(()->{
            check(t.p.containerMenu==t.p.inventoryMenu && t.node(b).type()==PowerType.BELL,"no fitting or setting screen");
            check(!t.p.getMainHandItem().has(DataComponents.CUSTOM_DATA),"no private data in stack");
            pass("click on other series; no item components copied");
            sneak=true;t.delay=7;
        });
        t.run(()->{check(t.p.isShiftKeyDown(),"real sneak");useHeld=true;tap=true;t.delay=16;});
        t.run(()->{
            check(t.p.getOffhandItem().getCount()==8 && t.w.isEmptyBlock(b.south()),"offhand went through");
            check(t.node(b).type()==PowerType.BELL && t.p.containerMenu==t.p.inventoryMenu,"first cancel dismantled the bell");
            pass("held cancellation 16 ticks without removal or placement in either hand");
            useHeld=false;sneak=false;t.delay=12;
        });
        t.run(()->{tap=true;t.delay=10;});
        t.run(()->{
            pointer=false;
            if(t.p.containerMenu instanceof FittingMenu f)check(f.clickMenuButton(t.p,FittingMenu.SETTINGS),"target panel");
            check(t.p.containerMenu instanceof StationMenu,"second ordinary click");
            t.delay=8;
        });
        t.run(()->{
            check(reading.getString("zone").equals("4 · У ворот"),"copy arrived "+reading.getString("zone"));
            pass("only number and label copied · "+reading.getString("zone"));
            shot="ui-wrench-bell";
        });
        t.run(()->{t.p.closeContainer();t.p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);pointer=true;sneak=true;t.delay=9;});
        t.run(()->{tap=true;t.delay=9;});
        t.run(()->{
            check(t.w.isEmptyBlock(b) && t.node(a).type()==PowerType.TRIP,"deliberate new removal");
            pass("normal removal possible on a new click");
            sneak=false;pointer=false;
        });
    }
}
