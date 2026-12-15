
package groundwork;
import java.util.function.IntPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;
public final class BeaverMenu extends AbstractContainerMenu {
 private static final DeferredRegister<MenuType<?>> TYPES=DeferredRegister.create(Registries.MENU,"luckygroundwork");
 public static final DeferredHolder<MenuType<?>,MenuType<BeaverMenu>> TYPE=TYPES.register("beaver_dialog",()->IMenuTypeExtension.create((id,inv,buf)->new BeaverMenu(id,null)));
 private final IntPredicate choose;
 public static void register(IEventBus bus){TYPES.register(bus);}
 BeaverMenu(int id,IntPredicate choose){super(TYPE.get(),id);this.choose=choose;}
 @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
 @Override public boolean stillValid(Player p){return p.isAlive();}
 @Override public boolean clickMenuButton(Player p,int id){return id>=0&&id<3&&choose!=null&&choose.test(id);}
}
