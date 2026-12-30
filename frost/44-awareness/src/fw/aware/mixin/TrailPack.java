package fw.aware.mixin;

import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackItemMenu;
import fw.aware.TrailPocket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(value=BackpackBaseMenu.class,remap=false)
abstract class TrailPack extends AbstractContainerMenu {
    protected TrailPack(MenuType<?> type,int id){super(type,id);}

    // Append fixed slot IDs before the mod's removable upgrades. Rank changes must never
    // change the wire layout or shift an upgrade's index on either side.
    @Inject(method="addSlots",at=@At(value="INVOKE",target="Lcom/tiviacz/travelersbackpack/inventory/menu/BackpackBaseMenu;addUpgradeListeners()V"))
    private void frosteye$pocket(CallbackInfo ci){
        if(!((Object)this instanceof BackpackItemMenu menu)||menu.getWrapper().getScreenID()!=2)return;
        var bag=new TrailPocket(menu);var anchor=slots.get(menu.PLAYER_INV_START);
        for(int i=0;i<TrailPocket.SIZE;i++)addSlot(bag.new Cell(i,anchor.x-69+18*(i%3),anchor.y+18*(i/3)));
        menu.unmodifiableSlotCount=slots.size();
    }

    @Inject(method="quickMoveStack",at=@At("HEAD"),cancellable=true)
    private void frosteye$withdraw(Player p,int index,CallbackInfoReturnable<ItemStack> cir){
        if(index<0||index>=slots.size()||!(slots.get(index) instanceof TrailPocket.Cell cell))return;
        cir.setReturnValue(ItemStack.EMPTY);
        if(!cell.hasItem()||!cell.mayPickup(p))return;
        var menu=(BackpackBaseMenu)(Object)this;
        var stack=cell.getItem();var prior=stack.copy();
        if(!moveItemStackTo(stack,menu.PLAYER_INV_START,menu.PLAYER_HOT_END,true)||stack.getCount()==prior.getCount())return;
        if(stack.isEmpty())cell.set(ItemStack.EMPTY);else cell.setChanged();
        cell.onTake(p,stack);cir.setReturnValue(prior);
    }
    // Preserve the backpack's own filters, tool and memory slots. Only try the extra
    // rows after the normal shift transfer failed, never merge into a locked cell.
    @Inject(method="quickMoveStack",at=@At("RETURN"),cancellable=true)
    private void frosteye$overflow(Player p,int index,CallbackInfoReturnable<ItemStack> cir){
        if(!cir.getReturnValue().isEmpty()||!((Object)this instanceof BackpackItemMenu m)
            ||index<m.PLAYER_INV_START||index>=m.PLAYER_HOT_END||m.PLAYER_HOT_END>=slots.size()
            ||!(slots.get(m.PLAYER_HOT_END) instanceof TrailPocket.Cell first)||!first.mayPickup(p))return;
        var source=slots.get(index);var stack=source.getItem();
        if(!source.mayPickup(p))return;
        var prior=stack.copy();
        var bag=(TrailPocket)first.container;
        int i=m.PLAYER_HOT_END+TrailPocket.BASE;
        if(bag.extra()>0&&slots.get(i).mayPlace(stack))moveItemStackTo(stack,i,i+bag.extra(),false);
        if(!stack.isEmpty()&&first.mayPlace(stack))moveItemStackTo(stack,m.PLAYER_HOT_END,m.PLAYER_HOT_END+bag.capacity(),false);
        if(prior.getCount()==stack.getCount())return;
        if(stack.isEmpty())source.set(ItemStack.EMPTY);else source.setChanged();
        source.onTake(p,stack);cir.setReturnValue(prior);
    }
}
