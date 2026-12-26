package frostbases;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
        if(YardPractice.badge(s)){
            lines.add(Component.literal("ПКМ · сменить сторону").withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("Хозяин проходит свободно. Нарушитель оставляет следы.").withStyle(ChatFormatting.GRAY));
            return;
        }
        String mode=key.equals("pass") && s.has(DataComponents.CUSTOM_DATA)?"issued":key;
        BenchNotes.detail(lines,mode,null);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(!YardPractice.badge(stack))return super.use(level,player,hand);
        if(player instanceof ServerPlayer p)YardPractice.flip(p);
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
