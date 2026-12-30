package shelterchecks;

import frostbases.*;
import static frostbases.ReceiverMenu.*;
import static shelterchecks.PowerTrial.check;
import static shelterchecks.PowerTrial.pass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/** One disposable private yard. Real equipment, paid scan, hand transfer,
 * closed chest cart and a moving vanilla rail car with one visible item. */
final class CarrierTrial {
    private static final BlockPos START=new BlockPos(145,83,19);
    private final PowerTrial t;
    private final ServerPlayer p;
    private Minecart cart;
    private MinecartChest chest;
    private String original;
    private int lifetime,power,channel=2;
    private ItemEntity bait;
    private FieldPing near;
    private CarrierTrial(PowerTrial t){this.t=t;p=t.p;}
    static void schedule(PowerTrial t,String mode){
        check(mode.equals("market13"),"private carrier scenario");
        var c=new CarrierTrial(t);
        t.run(c::track);t.run(c::prepare);t.run(c::detach);t.run(c::reassign);
        t.run(c::recover);t.run(c::seat);t.run(c::launch);t.run(c::distance);
    }
    private ReceiverMenu open(){
        p.gameMode.useItem(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
        check(p.containerMenu instanceof ReceiverMenu,"receiver or clip screen "+p.containerMenu);
        return (ReceiverMenu)p.containerMenu;
    }
    private void hit(int id){
        check(p.containerMenu instanceof ReceiverMenu m && m.clickMenuButton(p,id),"receiver action "+id);
    }
    private FieldPing signal(){
        try{
            var listen=Class.forName("frostbases.Radio").getDeclaredMethod("listen",ServerPlayer.class,int.class,boolean.class);
            listen.setAccessible(true);
            return (FieldPing)listen.invoke(null,p,channel,false);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private void track(){
        t.select(0);
        for(int x=-1;x<=61;x++)for(int z=0;z<=(x<4?3:0);z++){
            var pos=START.east(x).south(z);
            check(t.w.hasChunkAt(pos) && t.w.getBlockState(pos.below()).isAir() && t.w.getBlockState(pos).isAir(),
                "free space for test track "+pos);
            t.w.setBlockAndUpdate(pos.below(),Blocks.POLISHED_TUFF.defaultBlockState());
        }
        t.w.setBlockAndUpdate(START.west(),Blocks.STONE_BRICKS.defaultBlockState());
        t.w.setBlockAndUpdate(START.east(61),Blocks.STONE_BRICKS.defaultBlockState());
        for(int x=0;x<=60;x++)t.w.setBlockAndUpdate(START.east(x),
            Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE,RailShape.EAST_WEST));
        cart=new Minecart(t.w,145.5,83.0625,19.5);
        chest=new MinecartChest(t.w,147.5,83,21.5);
        check(t.w.addFreshEntity(cart) && t.w.addFreshEntity(chest),"two physical carts");
        t.view(145.5,83,21.5,145.5,83.35,19.5);
        t.delay=14;
    }
    private void prepare(){
        var pack=Part.PACK.stack();
        var battery=pack.getCapability(Capabilities.EnergyStorage.ITEM);
        check(battery!=null && battery.receiveEnergy(18000,false)>0,"portable battery");
        t.hand(pack);
        var inv=p.getInventory();
        inv.setItem(18,t.kit("finder"));open();hit(SELECT+18);hit(TRANSFER);p.closeContainer();
        inv.setItem(16,inv.removeItemNoUpdate(inv.selected));
        // The yard has a pre-tuned spyglass and cutters of its own.
        t.hand(inv.removeItemNoUpdate(18));
        var m=open();
        while(channel<m.total()+2 && m.used(channel))channel++;
        check(channel<m.total()+2,"one free wave in the private yard");
        p.closeContainer();inv.setItem(18,inv.removeItemNoUpdate(inv.selected));
        for(int i=0;i<inv.getContainerSize();i++)if(Part.CUTTERS.is(inv.getItem(i)))inv.removeItemNoUpdate(i);
        var gift=new ItemStack(Items.DIAMOND_PICKAXE);
        gift.setDamageValue(17);
        inv.setItem(12,gift);
        inv.setItem(13,new ItemStack(Items.WOODEN_SHOVEL));
        inv.setItem(14,Part.CUTTERS.stack());
        t.hand(t.kit("mark"));
        open();hit(SELECT+12);hit(FIT);
        check(p.getMainHandItem().isEmpty(),"one consumed clip");
        t.hand(inv.removeItemNoUpdate(18));
        t.delay=20;
    }
    private void takeLoose(){
        var inv=p.getInventory();
        var item=t.kit("mark").getItem();
        check(inv.countItem(item)==1,"one loose clip");
        int slot=0;
        while(!inv.getItem(slot).is(item))slot++;
        inv.setItem(18,inv.removeItemNoUpdate(inv.selected));
        t.hand(inv.removeItemNoUpdate(slot));
    }
    private void detach(){
        var m=open();hit(BAND+channel);
        original=m.target(channel);lifetime=m.seconds();
        check(m.used(channel) && lifetime>0 && signal().bars()==4,"first tuning "+channel+" "+signal());
        int fe=m.charge();
        hit(BAG);hit(SCAN);
        check(m.found(12) && m.charge()==fe-m.scanCost(),"paid disclosure");
        hit(SELECT+12);hit(REMOVE);p.closeContainer();
        var gift=p.getInventory().getItem(12);
        check(!gift.has(DataComponents.CUSTOM_DATA) && gift.getDamageValue()==17,"gift intact");
        takeLoose();t.delay=22;
    }
    private void reassign(){
        var m=open();
        check(m.bait() && !m.accepts(18),"only ordinary equipment");
        hit(SELECT+13);
        var inv=p.getInventory();
        var tool=inv.removeItemNoUpdate(13);
        inv.setItem(13,new ItemStack(Items.WOODEN_AXE));
        hit(REFIT);
        check(!inv.getItem(13).has(DataComponents.CUSTOM_DATA) && !p.getMainHandItem().isEmpty(),"stale target rejected");
        inv.setItem(13,tool);hit(SELECT+13);hit(REFIT);
        check(p.containerMenu==p.inventoryMenu && p.getMainHandItem().isEmpty() && tool.has(DataComponents.CUSTOM_DATA),
            "old clip physically moved to new tool");
        t.hand(inv.removeItemNoUpdate(18));
        t.delay=24;
    }
    private void recover(){
        var m=open();hit(BAND+channel);
        check(m.used(channel) && m.target(channel).equals(original) && m.seconds()<lifetime &&
            signal().bars()==4,"same original frequency and shorter remaining time");
        hit(BAG);hit(SCAN);
        check(m.found(13) && !m.found(12),"only new carrier found");
        hit(SELECT+13);hit(REMOVE);p.closeContainer();takeLoose();
        check(!p.getInventory().getItem(13).has(DataComponents.CUSTOM_DATA) &&
            p.getInventory().getItem(14).getDamageValue()==2,"one paid extraction each");
        chest.setItem(0,p.getInventory().removeItemNoUpdate(p.getInventory().selected));
        pass("physical refit, no stale write, old frequency and deadline preserved, no copy");
        t.delay=18;
    }
    private void seat(){
        check(signal().bars()==0 && !chest.getItem(0).isEmpty(),"closed minecart stays silent");
        t.hand(chest.removeItemNoUpdate(0));
        check(cart.isOnRails() && !cart.isVehicle(),"empty stationary cart on track");
        p.setShiftKeyDown(true);
        var action=p.interactOn(cart,InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        check(action.consumesAction() && p.getMainHandItem().isEmpty() && cart.getFirstPassenger() instanceof ItemEntity,
            "actual shift-use puts a clip aboard "+action+" at "+cart.position()+" item "+p.getMainHandItem());
        bait=(ItemEntity)cart.getFirstPassenger();
        check(bait.getItem().getCount()==1 && cart.getPassengers().size()==1,"single visible lure");
        t.hand(p.getInventory().removeItemNoUpdate(18));t.delay=9;
    }
    private void launch(){
        near=signal();
        check(near.bars()==4 && near.sector()>=0,"near physical lure "+near);
        var m=open();hit(BAND+channel);power=m.charge();hit(LISTEN);
        for(int x=0;x<=56;x+=8)t.w.setBlockAndUpdate(START.east(x).below(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        t.delay=151;
    }
    private void distance(){
        var far=signal();
        check(bait.isAlive() && bait.getVehicle()==cart && cart.getX()>194 &&
            far.bars()>0 && far.bars()<near.bars() && far.sector()!=near.sector(),"moving source "+cart.position()+" "+near+" -> "+far);
        var m=open();
        check(m.charge()<power && m.seconds()<lifetime && m.target(channel).equals(original),"real paid listening");
        hit(RELEASE);hit(CONFIRM);p.closeContainer();
        check(signal().bars()==0 && bait.isAlive() && cart.getFirstPassenger()==bait,"release stops signal, leaves the physical item");
        pass("closed cart silent, one exposed clip moves by powered rail, signal "+near.bars()+" to "+far.bars()+", then released");
    }
}
