package frostdeath;

import static frostdeath.WinterPlate.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.alchemy.PotionContents;

/** Screen-space controls. The hit box and drawing share the same coordinates on every GUI scale. */
abstract class FolioScreen extends Screen {
    GuiGraphics g;
    private double mouseX,mouseY;
    private String tooltip="";
    private boolean fresh=true,moved;
    private long still,lastPress;
    private double pressX,pressY;
    private String previous="",focusKey="";
    private int tipFloor,tipCeiling,tipLeft,tipRight;
    boolean focusedControl(){return !focusKey.isEmpty();}
    @Override protected void init(){super.init();enterPage();}
    void hideHover(){moved=false;tooltip="";}
    void enterPage(){fresh=true;moved=false;focusKey="";}
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final List<Hit> hits=new ArrayList<>();
    boolean sent;
    int x,y,w,h,top,bottom,foot;
    record Hit(String action,int x,int y,int w,int h,Runnable fn){
        boolean over(double mx,double my){return mx>=x&&my>=y&&mx<x+w&&my<y+h;}
    }
    FolioScreen(Component title){super(title);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
    void reset(){hits.clear();tooltip="";}
    void start(GuiGraphics g,int mx,int my,int panelH){start(g,mx,my,panelH,false);}
    void prepare(GuiGraphics g,int mx,int my){
        tipFloor=tipCeiling=tipLeft=0;tipRight=width;
        reset();this.g=g;
        if(fresh||mouseX!=mx||mouseY!=my){
            if(!fresh)moved=true;
            fresh=false;still=System.nanoTime();mouseX=mx;mouseY=my;
        }
    }
    void tipColumn(int left,int right){tipLeft=left;tipRight=right;}
    void tipSpace(int from,int through){tipFloor=from;tipCeiling=through;}
    void start(GuiGraphics g,int mx,int my,int panelH,boolean field){
        prepare(g,mx,my);
        w=Math.min(field?Math.clamp(width/2,272,312):panelH<=150?368:524,width-10);h=Math.min(panelH,height-10);
        x=field?Math.min(16,(width-w)/3):(width-w)/2;y=(height-h)/2;
        top=y+34;bottom=y+h-10;foot=bottom-24;
        if(field)g.fillGradient(0,0,width,height,0x19111e26,0x360b161c);
        else g.fillGradient(0,0,width,height,0x85111e26,0xb70b161c);
        chassis(g,x,y,w,h);
    }
    void end(){
        if(!focusKey.isEmpty())for(var t:hits)if(focusKey.equals(t.action())){
            g.renderOutline(t.x-1,t.y-1,t.w+2,t.h+2,SNOW);break;
        }
        if(!moved||tooltip.isEmpty()||sent||System.nanoTime()-still<350000000L)return;
        // Keep the receipt and the final button free. If the note belongs to
        // a row, grow it away from that row. Nothing here owns a click target.
        int left=tipLeft+3,right=tipRight-3,low=tipFloor+3,high=tipCeiling-3;
        int margin=width-x-w;
        if(tipCeiling==0){
            low=5;high=Math.min(height-5,foot-5);
            if(margin>173){left=x+w+6;right=width-5;}
            else{left=x+6;right=x+w/2-5;}
        }
        int cap=Math.max(54,Math.min(right-left-16,274));
        var lines=font.split(Component.literal(tooltip),cap);
        int mx=(int)mouseX,my=(int)mouseY,th=lines.size()*10+11;
        if((high-low<th||my>low&&my<high&&Math.max(high-my,my-low)<th+6)&&margin>=170){
            left=x+w+6;right=width-5;low=6;high=height-6;
            cap=Math.min(245,right-left-16);
            lines=font.split(Component.literal(tooltip),cap);
        }
        int room=(high-low-11)/10;
        if(room<1||right-left<38)return;
        boolean tail=lines.size()>room;
        if(tail)lines=lines.subList(0,room);
        int tw=0;
        for(var line:lines)tw=Math.max(tw,font.width(line));
        tw=Math.min(right-left,tw+16);th=lines.size()*10+11;
        int tx=Math.clamp(mx-tw/2,left,Math.max(left,right-tw));
        int top=my-6,bottom=my+6;
        // A button or an item cell may be wider than the cursor. Keep the whole
        // small target visible, even when the pointer rests against its edge.
        for(var t:hits)if(t.h()<=32&&t.over(mx,my)&&tx<t.x()+t.w()&&tx+tw>t.x()){
            top=Math.min(top,t.y()-3);bottom=Math.max(bottom,t.y()+t.h()+3);
        }
        int ty;
        if(top-th>=low)ty=Math.min(high-th,top-th);
        else if(bottom+th<=high)ty=Math.max(low,bottom);
        else if(mx-tw-12>=left||mx+12+tw<=right){
            tx=mx-tw-12>=left?Math.min(mx-tw-12,right-tw):Math.max(left,mx+12);
            ty=Math.clamp(my-th/2,low,high-th);
        }else ty=top-low>high-bottom?low:high-th;
        g.pose().pushPose();g.pose().translate(0,0,480);
        g.fill(tx+3,ty+3,tx+tw+2,ty+th+2,0xbc0b0c0b);
        tile(g,tx,ty,tw,th,0xff142327,0xff070e0d);
        g.fill(tx+1,ty+1,tx+tw-1,ty+2,0xff987747);
        g.fill(tx+2,ty+2,tx+3,ty+th-2,0xff536566);
        g.fill(tx+2,ty+4,tx+3,ty+13,0xffe6aa61);
        int i=0;
        for(var line:lines){
            g.drawString(font,line,tx+8,ty+6+i*10,i==0?GOLD:SNOW,false);i++;
        }
        if(tail)g.fill(tx+tw-11,ty+th-3,tx+tw-4,ty+th-2,BRASS);
        g.pose().popPose();
    }
    void hit(String action,int x,int y,int w,int h,Runnable f){
        hits.add(new Hit(action,x,y,w,h,f));
    }
    boolean over(int x,int y,int w,int h){
        return moved&&mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;
    }
    void explain(String t){if(t!=null&&!t.isBlank())tooltip=t;}
    void help(int x,int y,int w,int h,String t){if(over(x,y,w,h))explain(t);}
    int len(String t){return font.width(t);}
    int rarity(Wire.Line v){
        return switch(v.tone()){case 1->SNOW;case 2->MINT;case 3->0xff97d8ff;case 4->0xffe6c1ff;default->MUTE;};
    }
    ItemStack icon(Wire.Line row){
        return icons.computeIfAbsent(row.icon(),k->{
            if(k.equals("minecraft:gold_nugget@lucky_coin"))return Assay.coinShape();
            var parts=k.split("@",2);
            var id=ResourceLocation.tryParse(parts[0]);
            var stack=new ItemStack(id==null?Items.PAPER:BuiltInRegistries.ITEM.getOptional(id).orElse(Items.PAPER));
            if(parts.length==2){
                String parameter=parts[1];
                if(parts[0].startsWith("tacz:")){
                    var field=switch(parts[0]){case "tacz:ammo"->"AmmoId";case "tacz:attachment"->"AttachmentId";default->"GunId";};
                    CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putString(field,parameter));
                }else if(parts[0].startsWith("minecraft:")&&ResourceLocation.tryParse(parameter)!=null){
                    BuiltInRegistries.POTION.getHolder(ResourceLocation.parse(parameter)).ifPresent(v->stack.set(DataComponents.POTION_CONTENTS,new PotionContents(v)));
                }
            }
            return stack;
        });
    }
    String name(Wire.Line row){return row.name().isBlank()?icon(row).getHoverName().getString():row.name();}
    void text(String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
    void right(String s,int edge,int y,int color){text(s,edge-len(s),y,color);}
    void center(String s,int mid,int ty,int color){text(s,mid-len(s)/2,ty,color);}
    void label(String s,int x,int y,int max,int color){
        if(max<=0)return;
        if(len(s)>max){
            help(x,y,max,10,s);
            s=font.plainSubstrByWidth(s,Math.max(1,max-len("…")))+"…";
        }
        text(s,x,y,color);
    }
    int wrap(String value,int x,int y,int width,int lines,int color){
        if(lines<1||width<1||value.isEmpty())return y;
        var split=font.split(Component.literal(value),width);
        int count=Math.min(lines,split.size());
        for(int i=0;i<count;i++){
            boolean tail=i==count-1&&split.size()>lines;
            if(tail){
                g.enableScissor(x,y+i*10,x+width-8,y+i*10+10);
                g.drawString(font,split.get(i),x,y+i*10,color,false);g.disableScissor();
                text("…",x+width-7,y+i*10,color);
            }else g.drawString(font,split.get(i),x,y+i*10,color,false);
        }
        if(split.size()>lines)help(x,y,width,count*10,value);
        return y+count*10;
    }
    void button(String key,int x,int y,int w,int h,String value,boolean primary,boolean enabled,Runnable run){
        value=WhiteText.label(value);
        enabled=enabled&&!sent;
        boolean hover=over(x,y,w,h);
        int state=!enabled?4:primary?(hover?3:2):(hover?1:0);
        Kit.key(g,x,y,w,h,state,len(value));
        int offset=Math.max(2,(w-len(value))/2);
        label(value,x+offset,y+(h-9)/2,w-2*offset+1,!enabled?0xff9caeae:primary?0xff251b15:SNOW);
        if(enabled)hit(key,x,y,w,h,run);
    }
    void caption(String title,String tag,int ticks,Runnable close){
        caption(title,tag,ticks,close,"До закрытия замка. Выйдешь из меню — выбор прервётся.");
    }
    void caption(String title,String tag,int ticks,Runnable close,String clockHint){
        title=WhiteText.label(title);tag=WhiteText.label(tag);
        g.renderItem(new ItemStack(Items.LANTERN),x+9,y+7);
        int r=x+w-35;
        if(ticks>0){
            int sec=(ticks+19)/20;
            String value=Wire.time(ticks);
            int n=len(value)+18;
            tile(g,r-n,y+8,n,15,WELL,LIP);blink(g,r-n+6,y+15,sec<60?BAD:MINT);
            right(value,r-4,y+11,sec<60?BAD:SNOW);
            help(r-n,y+8,n,15,clockHint);
            r-=n+6;
        }
        if(!tag.isEmpty()&&len(title)+len(tag)+56<r-x){
            right(tag,r,y+11,GOLD);r-=len(tag)+11;
        }
        label(title,x+29,y+11,r-x-32,SNOW);
        button("close",x+w-26,y+7,17,17,"×",false,true,close);
        help(x+w-26,y+7,17,17,WhiteText.label("Закрыть · Esc"));
    }
    void ticketHeader(int x,int y,int width,Wire.Line v){
        tile(g,x+7,y+5,20,20,NIGHT,BRASS);
        g.renderItem(icon(v),x+9,y+7);
        String mark=name(v);
        // Keep the distinguishing suffix of long player-written names in view.
        // Hover still exposes the full public label or the owner's private inscription.
        String shown=mark;
        if(v.has(Wire.PACK)&&v.name().isBlank()&&len(mark)>width-39)shown="Рюкзак";
        if(font.split(Component.literal(shown),width-39).size()>2){
            String tail=font.plainSubstrByWidth(shown,Math.max(1,width-39-len("…")),true);
            int i=tail.indexOf(' ');
            if(i>=0&&i<tail.length()/3)tail=tail.substring(i+1);
            String top=font.plainSubstrByWidth(shown,width-39).stripTrailing();
            int gap=top.lastIndexOf(' ');
            if(gap>top.length()/2)top=top.substring(0,gap);
            shown=top+"\n…"+tail;
        }
        if(len(shown)<=width-39&&!shown.contains("\n"))label(shown,x+31,y+12,width-38,INK);
        else wrap(shown,x+31,y+6,width-38,2,INK);
        help(x+5,y+3,width-10,23,mark+"  ×"+v.count()+"\n"+v.detail());
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(!hits.isEmpty()&&!sent){
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_TAB){
                int j=-1;
                for(int i=0;i<hits.size();i++)if(hits.get(i).action().equals(focusKey)){j=i;break;}
                int direction=hasShiftDown()?-1:1;
                if(j<0&&direction<0)j=0;
                focusKey=hits.get(Math.floorMod(j+direction,hits.size())).action();return true;
            }
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER||key==org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER||key==org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE){
                for(var t:List.copyOf(hits))if(t.action().equals(focusKey)){
                    focusKey="";return mouseClicked(t.x()+t.w()*.5,t.y()+t.h()*.5,0);
                }
            }
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        focusKey="";
        if(b==0)for(var target:List.copyOf(hits))if(target.over(x,y)){
            long now=System.nanoTime();
            if(now-lastPress<220_000_000L&&Math.abs(x-pressX)<5&&Math.abs(y-pressY)<5&&
                (!target.action.equals(previous)||target.action.equals("confirm")||target.action.equals("quick")||target.action.equals("take")))return true;
            previous=target.action;pressX=x;pressY=y;
            if(!target.over(mouseX,mouseY))hideHover();lastPress=now;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,.94f));
            target.fn.run();
            reset();
            return true;
        }
        return super.mouseClicked(x,y,b);
    }
}
