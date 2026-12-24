package frostbases;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

/** With chalk in the off hand new work stays communal. A witness can be
 * surrendered, never acquired by marking somebody else's finished wall. */
final class Chalk extends Item {
    Chalk(){super(new Properties().stacksTo(1));}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("field.frostbases.chalk.hint").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("field.frostbases.chalk.shared").withStyle(ChatFormatting.GRAY));
    }
    @Override public InteractionResult onItemUseFirst(ItemStack item,UseOnContext ctx){
        if(ctx.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(ctx.getPlayer() instanceof ServerPlayer p){
            var w=p.serverLevel();
            var service=ShelterService.forLevel(w);var pos=ctx.getClickedPos();
            if(service==null || !service.player(p) || !p.canInteractWithBlock(pos,0) || !w.hasChunkAt(pos))return InteractionResult.FAIL;
            var base=service.store.at(pos);
            if(base==null || base.detached() || !p.getUUID().equals(base.owner()) || !service.online(base) || service.reserved(pos)){
                ShelterService.hint(p,"Нужна своя зарегистрированная база");return InteractionResult.SUCCESS;
            }
            var state=w.getBlockState(pos);
            var device=state.getBlock() instanceof PowerFoot?PowerFoot.resolve(w,state,pos):GateBlock.root(w,pos);
            if(device!=null)pos=device.getBlockPos();
            var record=BuildLedger.get(w,pos);
            if(record==null || !base.id().equals(record.base()) || record.part() || !w.getBlockState(pos).is(record.material()))
                ShelterService.hint(p,"Вне списка потерь · печать оставит на месте");
            else if(p.isShiftKeyDown()){
                if(BuildLedger.exclude(w,pos)){
                    ShelterService.hint(p,"Общая постройка · исключена из списка потерь");
                    w.playSound(null,pos,net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.BLOCKS,.52f,1.14f);
                }
            } else ShelterService.hint(p,"Личная постройка · Shift + ПКМ исключит до перестройки");
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
}
