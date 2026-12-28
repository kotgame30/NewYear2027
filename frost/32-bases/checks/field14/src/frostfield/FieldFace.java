package frostfield;

import frostbases.EquipmentSeries;
import frostbases.FrostBases;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import java.util.HashMap;

/** Hardware shared by the exhibition's sign index, projection desk and sound booth. */
final class FieldFace {
    private static final ResourceLocation SHEET=ResourceLocation.fromNamespaceAndPath("frostbases_field","textures/gui/street17.png");
    private FieldFace(){}
    private static void piece(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh){
        if(w>0 && h>0)g.blit(SHEET,x,y,w,h,(float)u,(float)v,sw,sh,256,256);
    }
    private static void strip(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh,int trim){
        int n=Math.min(trim,w/2);
        piece(g,x,y,n,h,u,v,n,sh);
        piece(g,x+n,y,w-2*n,h,u+n,v,sw-2*n,sh);
        piece(g,x+w-n,y,n,h,u+sw-n,v,n,sh);
    }
    static void frame(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x+3,y+3,x+w+1,y+h+1,0x77031114);
        strip(g,x,y,w,42,0,0,168,42,12);
        strip(g,x,y+42,w,h-84,0,42,168,28,12);
        strip(g,x,y+h-42,w,42,0,70,168,42,12);
    }
    static void recess(GuiGraphics g,int x,int y,int w,int h){
        strip(g,x,y,w,h,135,226,116,29,6);
    }
    static void cap(GuiGraphics g,int x,int y,int w,int h,int color,boolean hot){
        int i=hot?3:color==0xff172e32 || color==0xff243e40?0:
            color==0xff9a462a || color==0xff833d2e || color==0xff89472d?2:
            color==0xff563971?4:color==0xff142d32 || color==0xff12262d?5:1;
        strip(g,x,y,w,h,i%2*88,114+i/2*22,86,21,6);
    }
    static void paper(GuiGraphics g,int x,int y,int w,int h,boolean selected,boolean hot){
        strip(g,x,y,w,h,0,181+(hot?2:selected?1:0)*25,128,24,7);
    }
    static void lamp(GuiGraphics g,int x,int y,int d,int hue){
        piece(g,x,y,d,d,170+18*hue,55,16,16);
    }
    static void speaker(GuiGraphics g,int x,int y,int w,int h){
        piece(g,x,y,w,h,177,115,78,33);
    }
    static void reel(GuiGraphics g,int x,int y,int d,boolean second){
        piece(g,x,y,d,d,second?217:177,75,38,38);
    }
    static void line(GuiGraphics g,Font f,int x,int y,int w,String s,int color,boolean centre){
        if(w<1 || s==null || s.isBlank())return;
        int n=f.width(s);
        if(n<=w){
            g.drawString(f,s,x+(centre?(w-n)/2:0),y,color,false);
            return;
        }
        var p=g.pose();p.pushPose();p.translate(x,y,0);
        p.scale((float)w/n,1,1);
        g.drawString(f,s,0,0,color,false);p.popPose();
    }
    static final class Plates {
        private final Map<String,ItemStack> icons=new HashMap<>();
        static String topic(Street.Bay b){
            return switch(b.key()){
                case "works" -> "generator";
                case "ambuscade" -> "ratchet";
                case "smoke" -> "mist_dose";
                case "gauntlet" -> "cassette";
                case "tag" -> "mark";
                case "search" -> "finder";
                case "boring" -> "drill";
                case "solder" -> "repair_kit";
                case "breach","shunt" -> "tuner";
                case "wire" -> "tester";
                case "mobile" -> "pack";
                default -> b.comparison()?b.key().substring(8):b.key();
            };
        }
        private ItemStack sample(Street.Bay b,int style){
            String key=topic(b);
            return icons.computeIfAbsent(key+"/"+style,unused->{
                var kit=FrostBases.illustration(key,EquipmentSeries.values()[style-1]);
                if(!kit.isEmpty())return kit;
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,key));
                return item.getDefaultInstance();
            });
        }
        void draw(GuiGraphics g,Street.Bay b,int style,int x,int y,int size){
            var kit=sample(b,style);
            if(kit.isEmpty())return;
            piece(g,x,y,size,size,132+(style-1)*41,181,40,40);
            float scale=(size-4)/16f;
            var p=g.pose();p.pushPose();p.translate(x+2,y+2,0);p.last().pose().scale(scale,scale,1);
            g.renderFakeItem(kit,0,0);
            p.popPose();
        }
    }
}
