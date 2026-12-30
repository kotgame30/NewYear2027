package fw.honors.mixin;

import fw.honors.MedalBook;
import fw.trials.ExpeditionPane;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import northatlas.AtlasScreen;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the book, its ribbon, map and both campaign pages intact. */
@Mixin(value=AtlasScreen.class,remap=false)
abstract class AtlasBookMixin extends Screen {
    @Shadow private int x,y,w,h,top,tab;
    @Shadow private boolean forestTab;
    @Shadow @Final private ExpeditionPane expeditions;
    @Shadow @Final private static String[] TABS;
    @Shadow private void tabs(GuiGraphics g,int mx,int my){throw new AssertionError();}
    @Shadow private boolean tabHit(double mx,double my,int index){throw new AssertionError();}
    @Unique private final MedalBook honors$book=new MedalBook();
    @Unique private boolean honors$personal=true;
    protected AtlasBookMixin(Component title){super(title);}

    // On the personal page, stop before vanilla campaign header, draw in the
    // exact paper bounds used by ForestPage, and leave the right ribbon active.
    @Inject(method="render",at=@At(value="INVOKE",target="Lnorthatlas/AtlasScreen;drawBook(Lnet/minecraft/client/gui/GuiGraphics;)V",shift=At.Shift.AFTER),cancellable=true)
    private void honors$personalPage(GuiGraphics g,int mx,int my,float dt,CallbackInfo ci){
        if(tab!=2||!honors$personal)return;
        MedalBook.header(g,font,x,y,w,0,mx,my);
        tabs(g,mx,my);
        honors$book.render(g,font,x+14,top+9,w-28,h-42,mx,my);
        for(int i=0;i<TABS.length;i++) if(tabHit(mx,my,i)){
            g.renderTooltip(font,Component.literal(i==3?"Квесты и награды":TABS[i]),mx,my);
            break;
        }
        ci.cancel();
    }

    // The original two labels use the font's z-offset. Suppress that call
    // instead of painting another label over it at the same depth.
    @WrapWithCondition(method="render",at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
    private boolean honors$labels(GuiGraphics g,Font f,String label,int cx,int cy,int color){
        return tab!=2;
    }

    @Inject(method="render",at=@At(value="INVOKE",target="Lnorthatlas/AtlasScreen;tabs(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void honors$campaignHeader(GuiGraphics g,int mx,int my,float dt,CallbackInfo ci){
        if(tab==2 && !honors$personal)MedalBook.header(g,font,x,y,w,forestTab?2:1,mx,my);
    }

    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void honors$click(double mx,double my,int button,CallbackInfoReturnable<Boolean> cir){
        // Re-selecting the cup returns to the personal index. The original
        // forest flag suppresses the automatic expedition request on entry.
        if(button==0 && tabHit(mx,my,2)){
            honors$personal=true;
            forestTab=true;
            honors$book.index();
            return;
        }
        if(tab!=2)return;
        for(int i=0;i<TABS.length;i++)if(tabHit(mx,my,i))return;
        int choice=MedalBook.headerAt(x,y,w,mx,my);
        if(button==0&&choice>=0){
            if(choice==1&&(honors$personal||forestTab))expeditions.open();
            honors$personal=choice==0;
            forestTab=choice!=1;
            honors$book.index();
            cir.setReturnValue(true);
        }else if(honors$personal){
            cir.setReturnValue(honors$book.click(mx,my,button));
        }
    }

    @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
    private void honors$wheel(double mx,double my,double dx,double dy,CallbackInfoReturnable<Boolean> cir){
        if(tab==2 && honors$personal && honors$book.scroll(mx,my,dy))cir.setReturnValue(true);
    }

    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void honors$key(int key,int scancode,int modifiers,CallbackInfoReturnable<Boolean> cir){
        if(tab==2&&honors$personal&&honors$book.key(key))cir.setReturnValue(true);
    }
}
