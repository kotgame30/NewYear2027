package fw.aware.mixin;

import fw.aware.Trail;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import northatlas.SurvivalSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=AnvilScreen.class,remap=false)
abstract class TrailPrice {
    // At GUI scale 3 the Russian cost and inventory labels overlap. Keep the
    // vanilla affordability colour, level cost and 'too expensive' message.
    @Redirect(method="renderLabels",at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"),require=0)
    private MutableComponent frosteye$price(String key,Object[] args){
        var label=Component.translatable(key,args);
        var mc=Minecraft.getInstance();
        if(!key.equals("container.repair.cost")||args.length!=1||!"ru_ru".equals(mc.getLanguageManager().getSelected())
            ||mc.font.width(label)<100||Trail.active(mc.player,SurvivalSkills.REPAIR)==0)return label;
        var menu=((AnvilScreen)(Object)this).getMenu();
        var left=menu.getSlot(0).getItem();var material=menu.getSlot(1).getItem();
        if(left.isEmpty()||material.isEmpty()||!left.getItem().isValidRepairItem(left,material))return label;
        return Component.literal("Цена  "+args[0]+" ур.");
    }
}
