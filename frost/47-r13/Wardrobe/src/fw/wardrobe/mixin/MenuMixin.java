package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(InventoryMenu.class)
abstract class MenuMixin extends AbstractContainerMenu implements Clothes.Owner {
    @Unique private Clothes frostwardrobe$clothes;
    protected MenuMixin(){super(null,0);}

    // 0..45 stay exactly where the protocol expects. Only the shield's GUI x changes.
    @ModifyConstant(method="<init>",constant=@Constant(intValue=77),require=1,allow=1)
    private static int frostwardrobe$shieldX(int original){return Clothes.SHIELD_X;}

    @Inject(method="<init>",at=@At("TAIL"))
    private void frostwardrobe$slots(Inventory inv, boolean active, Player owner, CallbackInfo ci) {
        frostwardrobe$clothes = new Clothes(owner,slots.size());
        for(int i=0;i<Clothes.COUNT;i++) addSlot(new Clothes.GarmentSlot(frostwardrobe$clothes,i));
    }
    @Override public Clothes frostwardrobe$clothes(){return frostwardrobe$clothes;}

    @Inject(method="quickMoveStack",at=@At("HEAD"),cancellable=true)
    private void frostwardrobe$quickMove(Player player,int index,CallbackInfoReturnable<ItemStack> cir){
        if(index<0||index>=slots.size()) return;
        Slot source=slots.get(index);
        ItemStack stack=source.getItem();
        int part=Clothes.part(stack);
        boolean fromWardrobe=source instanceof Clothes.GarmentSlot;
        if(!fromWardrobe && (part<0 || index<9 || index>InventoryMenu.SHIELD_SLOT)) return;
        cir.setReturnValue(ItemStack.EMPTY);
        if(stack.isEmpty()||!source.mayPickup(player)) return;
        int from=fromWardrobe?9:frostwardrobe$clothes.slotId(part);
        int to=fromWardrobe?45:from+1;
        if(!fromWardrobe && slots.get(from).hasItem()) return;
        ItemStack old=stack.copy();
        if(!moveItemStackTo(stack,from,to,false))return;
        if(stack.isEmpty())source.setByPlayer(ItemStack.EMPTY,old);
        else source.setChanged();
        source.onTake(player,stack);
        cir.setReturnValue(old);
    }
}
