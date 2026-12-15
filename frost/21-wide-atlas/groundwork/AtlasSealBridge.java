package groundwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
public final class AtlasSealBridge {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("frostwar","northern_atlas");
    private AtlasSealBridge() {}
    public static boolean northernBook(ItemStack stack) {
        return !stack.isEmpty() && ATLAS.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
    public static boolean northernBookSealed(ServerPlayer player) {
        for(int i=0;i<2;i++)if(northernBook(Talisman.read(player,i).item()))return true;
        return false;
    }
}