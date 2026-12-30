package fw.aware.mixin;

import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import fw.aware.TrailPocket;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(value=BackpackScreen.class,remap=false)
abstract class TrailPackScreen {
    @Unique private TrailPocket.Cell frosteye$first(){
        var m=((BackpackScreen)(Object)this).getMenu();
        return m.PLAYER_HOT_END<m.slots.size()&&m.slots.get(m.PLAYER_HOT_END) instanceof TrailPocket.Cell c?c:null;
    }
    @Unique private int frosteye$rows(TrailPocket.Cell first){
        if(first==null)return 0;
        var cells=(TrailPocket)first.container;
        return cells.shown()/3+cells.extrasShown()/2;
    }
    // The mod moves the actual inventory when it hides oversized storage rows or
    // expands a tank. Anchor to the final client positions, never the menu's raw row count.
    @Unique private void frosteye$align(TrailPocket.Cell first,int left,int top){
        var screen=(BackpackScreen)(Object)this;
        var m=screen.getMenu();var target=m.getSlot(m.PLAYER_INV_START);
        int x=Math.max(7-left,target.x-69);
        int y=Math.min(screen.height-18*frosteye$rows(first)-8-top,target.y+(m.getWrapper().isExtended()?6:0));
        int normal=((TrailPocket)first.container).shown()/3;
        for(int i=0;i<TrailPocket.SIZE;i++){
            var cell=(TrailCellPos)(Object)m.getSlot(m.PLAYER_HOT_END+i);
            int extra=i-TrailPocket.BASE;
            cell.frosteye$x(extra<0?x+i%3*18:x+9+extra%2*18);
            cell.frosteye$y(extra<0?y+i/3*18:y+18*(normal+extra/2));
        }
    }
    @Inject(method="hasClickedOutside",at=@At("HEAD"),cancellable=true)
    private void frosteye$hit(double mx,double my,int left,int top,int button,CallbackInfoReturnable<Boolean> cir){
        var c=frosteye$first();int rows=frosteye$rows(c);
        if(rows==0)return;
        double x=mx-left-c.x,y=my-top-c.y;
        if(x>=-6&&x<59&&y>=-13&&y<18*rows+5)cir.setReturnValue(false);
    }
    @Inject(method="renderScreen",at=@At("TAIL"))
    private void frosteye$side(GuiGraphics g,int left,int top,int mx,int my,float dt,CallbackInfo ci){
        var c=frosteye$first();int rows=frosteye$rows(c);
        if(rows==0)return;
        frosteye$align(c,left,top);
        int x=left+c.x,y=top+c.y,h=18*rows,open=((TrailPocket)c.container).capacity();
        // Stitched leather flap, bronze clasp and neutral vanilla recesses. Red backing means withdrawal only.
        for(int strap=0;strap<(rows>1?2:1);strap++){
            int b=y+(strap==0?4:h-13);
            g.fill(x+54,b-1,x+65,b+7,0xff291b20);
            g.fill(x+55,b,x+65,b+6,0xff865035);
            g.fill(x+56,b,x+65,b+1,0xffcc8e55);
            g.fill(x+60,b+2,x+62,b+4,0xfff1bc64);
        }
        g.fill(x-6,y-9,x+58,y+h+3,0xff201720);
        g.fill(x-4,y-11,x+56,y+h+5,0xff201720);
        g.fill(x-5,y-8,x+57,y+h+2,0xff875337);
        g.fill(x-3,y-10,x+55,y+h+4,0xffa46e42);
        g.fill(x-3,y-10,x+55,y-8,0xffd69a58);
        g.fill(x-4,y-5,x+56,y+h+2,0xff57332a);
        g.fill(x-3,y-3,x+55,y+h+1,0xffbf8855);
        for(int i=0;i<11;i++)g.fill(x+i*5,y-7,x+i*5+2,y-6,0xffedbb7b);
        g.fill(x+21,y-11,x+31,y-3,0xff432929);
        g.fill(x+22,y-10,x+30,y-4,0xffe6a845);
        g.fill(x+23,y-10,x+29,y-9,0xffffedaa);
        g.fill(x+24,y-8,x+28,y-6,0xff563123);
        var bag=(TrailPocket)c.container;
        for(int i=0;i<bag.extrasShown();i++){
            int u=x+9+18*(i%2),v=y+18*(bag.shown()/3+i/2);
            g.fill(u-1,v-1,u+17,v+17,0xff293c30);
            g.fill(u,v,u+17,v+17,i<bag.extra()?0xffe6efb6:0xff9f5646);
            g.fill(u,v,u+16,v+16,i<bag.extra()?0xff415d51:0xff582b2b);
            if(i%2==0){
                g.fill(x+1,v+6,x+6,v+11,0xff2e5144);g.fill(x+3,v+4,x+7,v+8,0xffb7d77c);
                g.fill(x+2,v+9,x+5,v+10,0xff8fb86b);
            }
        }
        for(int i=0;i<bag.shown();i++){
            int u=x+18*(i%3),v=y+18*(i/3);
            g.fill(u-1,v-1,u+17,v+17,0xff392726);
            g.fill(u,v,u+17,v+17,i<open?0xffefe3c9:0xff9f5646);
            g.fill(u,v,u+16,v+16,i<open?0xff77665b:0xff582b2b);
        }
    }
}
