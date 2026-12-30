package fw.season.inject;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Filter generated coordinate lines immediately before the 0.9.16 atlas wraps the text.
 * The underlying pins and link continue to work. No custom data is sent to the server. */
@Pseudo
@Mixin(targets="northatlas.ForestPage", remap=false)
abstract class AtlasTips {
    @ModifyVariable(method="tip(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/util/List;II)V",
        at=@At("HEAD"), index=2, argsOnly=true, require=0)
    private static List<Component> season$trim(List<Component> lines) {
        var p=Minecraft.getInstance().player;
        if(p==null || !p.isReducedDebugInfo())return lines;
        var keep=new ArrayList<Component>(lines.size());
        for(var line:lines){
            String plain=ChatFormatting.stripFormatting(line.getString());
            if(plain!=null){
                if(plain.matches(".*\\bX -?[0-9]+ +(?:Y -?[0-9]+ +)?Z -?[0-9]+"))continue;
                if(plain.matches("Показать на карте +-?[0-9]+ +-?[0-9]+ +-?[0-9]+")){
                    keep.add(Component.literal("Показать на карте"));
                    continue;
                }
            }
            keep.add(line);
        }
        return keep;
    }
}
