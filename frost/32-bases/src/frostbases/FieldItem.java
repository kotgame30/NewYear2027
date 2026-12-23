package frostbases;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

class FieldItem extends Item {
    private final String key;
    FieldItem(String key) { super(new Properties().stacksTo(1)); this.key=key; }

    @Override public Component getName(ItemStack stack) {
        if (key.equals("pass")) {
            var data=stack.get(DataComponents.CUSTOM_DATA);
            if (data!=null) {
                String ink=AccessMenu.mark(data.copyTag().getInt("ink"));
                if (!ink.isEmpty()) return Component.translatable("door.frostbases.printed",ink);
            }
        }
        return super.getName(stack);
    }

    @Override public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        String mode=key.equals("pass") && s.has(DataComponents.CUSTOM_DATA)?"issued":key;
        lines.add(Component.translatable("door.frostbases."+mode+"_hint").withStyle(ChatFormatting.GOLD));
    }
}
