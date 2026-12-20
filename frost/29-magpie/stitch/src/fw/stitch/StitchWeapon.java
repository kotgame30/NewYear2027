package fw.stitch;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;

public final class StitchWeapon extends SwordItem {
    public StitchWeapon() {
        // Same reach, charge, durability and melee attributes as an iron sword.
        super(Tiers.IRON, new Item.Properties().attributes(createAttributes(Tiers.IRON, 3, -2.4f)));
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                           List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.literal("Полный удар оставит петлю на 4 с.").withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("Снова заряди и ударь сбоку: +3 урона до брони.").withStyle(ChatFormatting.YELLOW));
    }
}
