package fw.market.client;

import com.google.gson.JsonObject;
import fw.market.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** The player receives only display text, plain icon IDs and server-assigned actions. */
public final class MarketScreen extends Screen {
    private static final int W=400,H=246;
    private static final int INK=0xff362621, CREAM=0xfffff1cf, MINT=0xff98e8d2;
    private static final ResourceLocation PAPER=art("lodge");
    private static final ResourceLocation PORTRAITS=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/quest_portraits.png");
    private static final ResourceLocation TAILOR=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/sable_portrait.png");
    private static final List<String> FACES=List.of("grinch","yeti","crow","walrus","beaver","sable");
    private static final Map<String,ResourceLocation> PAYMENTS=Map.of(
        "frostmarket:coin",art("coin"), "frostmarket:advance",art("advance"),
        "frostmarket:pledge",art("pledge"), "frostmarket:reserve",art("reserve"));
    private static ResourceLocation art(String key) {
        return ResourceLocation.fromNamespaceAndPath("frostmarket","textures/gui/"+key+".png");
    }

    private static String local(String input){
        if(input.indexOf(1)<0)return input;
        StringBuilder out=new StringBuilder();
        int pos=0,from;
        while((from=input.indexOf(1,pos))>=0){
            out.append(input,pos,from);
            int mid=input.indexOf(2,from),end=input.indexOf(3,mid+1);
            if(mid<0||end<0)return out.append('…').toString();
            String key=input.substring(from+1,mid);
            out.append(I18n.exists(key)?I18n.get(key):input.substring(mid+1,end));
            pos=end+1;
        }
        return out.append(input,pos,input.length()).toString();
    }
    private record Part(String kind,int x,int y,int w,int h,String text,String tip,int color,String key,int max,int action) {
        Part(JsonObject p) {
            this(p.get("kind").getAsString(),p.get("x").getAsInt(),p.get("y").getAsInt(),
                p.get("w").getAsInt(),p.get("h").getAsInt(),local(p.get("text").getAsString()),
                local(p.get("tip").getAsString()),p.get("color").getAsInt(),p.get("key").getAsString(),
                p.get("max").getAsInt(),p.get("action").getAsInt());
        }
        boolean contains(int mx,int my) {
            return mx>=x&&my>=y&&mx<x+w&&my<y+h;
        }
        boolean button() {return kind.equals("button")||kind.equals("primary");}
    }

    private final long page;
    private final String face,subtitle,hint;
    private final List<Part> parts=new ArrayList<>(), focusOrder=new ArrayList<>();
    private final Map<String,EditBox> fields=new LinkedHashMap<>();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private int focus=-1, scroll, maxScroll, dragAnchor=-1, portrait=-1;
    private long busyUntil;
    private float scale,ox,oy;
    private String hover="",previousHover="";
    private List<FormattedCharSequence> tipLines=List.of();

    public MarketScreen(JsonObject data) {
        super(Component.literal(data.get("title").getAsString()));
        page=data.get("id").getAsLong();
        face=data.get("face").getAsString();
        subtitle=data.get("subtitle").getAsString();
        hint=data.get("hint").getAsString();
        for (var el:data.getAsJsonArray("parts")) {
            Part p=new Part(el.getAsJsonObject());
            parts.add(p);
            if (p.kind.equals("input")||p.button()&&p.action>=0) focusOrder.add(p);
        }
    }

    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {
        Wire.click(page,-1,Map.of());
        super.onClose();
    }
    @Override protected void init() {
        // Prefer a whole number of physical pixels per texel at everyday GUI sizes.
        double gui=minecraft.getWindow().getGuiScale();
        double fit=Math.min((width-6.0)/W,(height-6.0)/H);
        double target=Math.min(fit,Math.max(1.0,Math.min(width/560.0,height/350.0)));
        double snapped=Math.min(Math.round(target*gui),Math.floor(fit*gui+1e-4))/gui;
        scale=(float)Math.max(.05,snapped>target*.90?snapped:target);
        ox=(float)(Math.round(gui*(width-W*scale)/2)/gui);
        oy=(float)(Math.round(gui*(height-H*scale)/2)/gui);
        portrait=FACES.indexOf(face);
        if(portrait>=0&&minecraft.getResourceManager().getResource(portrait==5?TAILOR:PORTRAITS).isEmpty())portrait=-1;
        if(fields.isEmpty()) for(var p:parts) if(p.kind.equals("input")) {
            int w=Math.max(2,p.w-10);
            EditBox box=new EditBox(font,p.x+5,p.y+(p.h-8)/2,w,10,Component.literal(p.tip));
            box.setMaxLength(Math.clamp(p.max,1,240));
            box.setFilter(v->v.codePoints().noneMatch(c->c==167||Character.isISOControl(c)
                ||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE));
            box.setBordered(false);
            box.setTextColor(CREAM);
            box.setTextShadow(false);
            box.setValue(p.text);
            fields.put(p.key,box);
        }
        previousHover="";
    }

    private int localX(double x) {return (int)Math.floor((x-ox)/scale);}
    private int localY(double y) {return (int)Math.floor((y-oy)/scale);}
    // GuiGraphics in 1.21.1 uses untransformed screen coordinates for scissoring.
    private void clip(GuiGraphics g,int x,int y,int right,int bottom) {
        g.enableScissor((int)Math.floor(ox+scale*x),(int)Math.floor(oy+scale*y),
            (int)Math.ceil(ox+scale*right),(int)Math.ceil(oy+scale*bottom));
    }
    private static boolean closeHit(int x,int y) {return x>=370&&x<388&&y>=13&&y<32;}
    private Part current() {return focus>=0?focusOrder.get(focus):null;}
    private void focusPart(int i) {
        focus=i;
        dragAnchor=-1;
        for(var e:fields.entrySet()) e.getValue().setFocused(i>=0&&e.getKey().equals(current().key)&&current().kind.equals("input"));
    }
    private void submit(Part p) {
        if(p.action<0||Util.getMillis()<busyUntil)return;
        busyUntil=Util.getMillis()+380;
        var values=new LinkedHashMap<String,String>();
        fields.forEach((name,box)->values.put(name,box.getValue()));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,p.kind.equals("primary")?.88f:1.04f));
        Wire.click(page,p.action,values);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0)return false;
        int mx=localX(x),my=localY(y);
        if(closeHit(mx,my)){onClose();return true;}
        for(int i=focusOrder.size()-1;i>=0;i--) {
            var p=focusOrder.get(i);
            if(!p.contains(mx,my)) continue;
            if(p.button()) submit(p);
            else {
                EditBox field=fields.get(p.key);
                boolean amount=!field.isFocused()&&!field.getValue().isBlank()&&field.getValue().chars().allMatch(Character::isDigit);
                focusPart(i);
                field.onClick(Math.clamp(mx,p.x+5,p.x+p.w-5),my);
                dragAnchor=field.getCursorPosition();
                if(amount){field.moveCursorToEnd(false);field.setHighlightPos(0);}
            }
            return true;
        }
        focusPart(-1);return false;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button!=0||dragAnchor<0)return false;
        var p=current();
        EditBox field=fields.get(p.key);
        field.onClick(Math.clamp(localX(x),p.x+5,p.x+p.w-5),localY(y));
        field.setHighlightPos(dragAnchor);
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        if(button==0&&dragAnchor>=0){dragAnchor=-1;return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!previousHover.isEmpty()&&maxScroll>0&&dy!=0) {
            scroll=Math.clamp(scroll+(dy>0?-2:2),0,maxScroll);
            return true;
        }
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==GLFW.GLFW_KEY_ESCAPE) {onClose();return true;}
        if(key==GLFW.GLFW_KEY_TAB&&!focusOrder.isEmpty()){
            int n=focusOrder.size();
            focusPart(Math.floorMod(focus<0?(hasShiftDown()?n-1:0):focus+(hasShiftDown()?-1:1),n));
            return true;
        }
        if(focus>=0) {
            var p=current();
            if(p.kind.equals("input")){
                if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER) {
                    focusPart((focus+1)%focusOrder.size());
                    return true;
                }
                return fields.get(p.key).keyPressed(key,scan,mods);
            }
            if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key==GLFW.GLFW_KEY_SPACE){
                submit(p);return true;
            }
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods){
        return focus>=0&&current().kind.equals("input")&&fields.get(current().key).charTyped(c,mods);
    }

    private static void cut(GuiGraphics g,int x,int y,int w,int h,int c){
        if(w<3||h<3) {g.fill(x,y,x+w,y+h,c);return;}
        g.fill(x+1,y,x+w-1,y+h,c);
        g.fill(x,y+1,x+1,y+h-1,c);g.fill(x+w-1,y+1,x+w,y+h-1,c);
    }
    private static void panel(GuiGraphics g,Part p){
        int x=p.x,y=p.y,w=p.w,h=p.h;
        cut(g,x,y,w,h,0x557c4e27);
        cut(g,x+1,y+1,w-2,h-2,0xc0fff0d0);
        g.fill(x+2,y+2,x+w-2,y+h-1,0x17a6692c);
        g.fill(x+1,y+2,x+2,y+h-2,0xffdba968);
        g.fill(x+4,y+h-1,x+w-4,y+h,0x88451b06);
    }
    private String shortLine(String s,int w) {
        if(font.width(s)<=w)return s;
        return font.plainSubstrByWidth(s,Math.max(1,w-font.width("…")))+"…";
    }
    private void drawTitle(GuiGraphics g,int mx,int my){
        cut(g,13,9,29,27,0xff744328);
        cut(g,14,9,27,26,0xfff8cf78);
        g.fill(15,10,40,34,0xff193546);
        if(portrait>=0&&portrait<5){
            int u=portrait%2*512,v=portrait/2*512;
            g.blit(PORTRAITS,15,10,25,24,u+6f,v+10f,500,481,1024,1536);
        } else if(portrait==5) {
            g.blit(TAILOR,15,10,25,24,4f,22f,1016,976,1024,1024);
        } else {
            var id=switch(face){
                case "wallet","board"->ResourceLocation.fromNamespaceAndPath("frostmarket","textures/item/"+face+".png");
                case "trade"->art("trade");
                default->art("letter");
            };
            g.blit(id,16,10,23,23,0f,0f,32,32,32,32);
        }
        String label=title.getString();
        var bold=Component.literal(label).withStyle(ChatFormatting.BOLD);
        if(font.width(bold)>315){
            bold=Component.literal(font.substrByWidth(bold,306).getString()+"…").withStyle(ChatFormatting.BOLD);
            if(mx>=47&&mx<364&&my>=11&&my<24)hover=label;
        }
        String note=shortLine(subtitle,315);
        if(font.width(bold)<258){
            int glow=(int)(125+85*Math.sin(Util.getMillis()*.0018));
            int c=glow<<24|0xffedb0;
            g.fill(313,13,316,14,c);g.fill(314,11,315,16,c);
        }
        if(font.width(bold)>194)cut(g,242,11,font.width(bold)-191,11,0x971a2a3a);
        if(font.width(note)>194)cut(g,242,23,font.width(note)-191,11,0xa21a2a3a);
        g.drawString(font,bold,48,13,0xffffda8a,true);
        g.drawString(font,note,48,25,0xfff2edd3,true);
        if(!note.equals(subtitle)&&mx>=47&&mx<364&&my>=24&&my<37)hover=subtitle;
        boolean hot=closeHit(mx,my);
        cut(g,370,14,17,17,0xffdcaf61);cut(g,371,15,15,15,hot?0xffa43527:0xff613233);
        for(int i=0;i<7;i++){
            g.fill(375+i,19+i,377+i,20+i,CREAM);g.fill(381-i,19+i,383-i,20+i,CREAM);
        }
        if(hot)hover="Закрыть · Esc";
        if(font.width(hint)<=352)g.drawString(font,hint,32,225,0xffebebce,false);
        else {
            var lines=font.split(Component.literal(hint),352);
            if(lines.size()==2) {
                g.drawString(font,lines.getFirst(),32,221,0xffebebce,false);
                g.drawString(font,lines.getLast(),32,230,0xffebebce,false);
            } else {
                g.drawString(font,shortLine(hint,352),32,225,0xffebebce,false);
                if(mx>=10&&mx<390&&my>=220&&my<238)hover=hint;
            }
        }
    }
    private void label(GuiGraphics g,Part p,boolean hot) {
        int c=p.color==0?INK:p.color|0xff000000;
        String t=shortLine(p.text,p.w);
        g.drawString(font,t,p.x,p.y,c,false);
        if(hot&&!t.equals(p.text))hover=p.text;
    }
    private void wrap(GuiGraphics g,Part p,boolean hot){
        int c=p.color==0?INK:p.color|0xff000000;
        var lines=font.split(Component.literal(p.text),Math.max(1,p.w));
        int max=Math.max(1,p.h/10);
        for(int i=0;i<Math.min(lines.size(),max);i++){
            int y=p.y+i*10;
            if(lines.size()>max&&i==max-1) {
                clip(g,p.x,y,p.x+p.w-9,y+10);
                try {g.drawString(font,lines.get(i),p.x,y,c,false);}
                finally {g.disableScissor();}
                g.drawString(font,"…",p.x+p.w-8,y,c,false);
            } else g.drawString(font,lines.get(i),p.x,y,c,false);
        }
        if(hot&&lines.size()>max)hover=p.text;
    }
    private void button(GuiGraphics g,Part p,boolean hot) {
        int x=p.x,y=p.y,w=p.w,h=p.h;
        boolean disabled=p.action<0,primary=p.kind.equals("primary"),focus=current()==p;
        boolean active=!disabled&&(hot||focus);
        if(active)cut(g,x-1,y-1,w+2,h+2,primary?0xffe6ad58:0xff9d561d);
        int rim=disabled?0xffb6a387:primary?0xff11323c:0xff83512c;
        cut(g,x,y,w,h,rim);
        int top=disabled?0xffe1ceb0:primary?(active?0xff327b76:0xff266460):(active?0xffffecb5:0xffefd397);
        int bottom=disabled?0xffd0bc9d:primary?(active?0xff175452:0xff123e44):(active?0xffe0b56d:0xffd4a366);
        g.fillGradient(x+1,y+1,x+w-1,y+h-1,top,bottom);
        g.fill(x+2,y+1,x+w-2,y+2,disabled?0xffebdfc4:primary?(active?0xffffdc7e:0xff6fa892):0xffffedbf);
        g.fill(x+2,y+h-2,x+w-2,y+h-1,disabled?0xffc7b69a:primary?0xff122e35:0xffb98042);
        int raw=font.width(p.text);
        if(raw>0){
            int available=Math.max(1,w-5);
            // Real actions are always readable. On small controls use two lines before shrinking.
            if(raw>available&&h>=20) {
                List<FormattedCharSequence> lines=font.split(Component.literal(p.text),available);
                if(lines.size()>=2) {
                    for(int i=0;i<2;i++) {
                        var s=lines.get(i);
                        int yy=y+(h-16)/2+i*9;
                        int ink=disabled?0xff70624e:primary?CREAM:INK;
                        if(i==1&&lines.size()>2) {
                            clip(g,x+3,yy,x+w-10,yy+9);
                            try {g.drawString(font,s,x+3,yy,ink,primary&&!disabled);}
                            finally {g.disableScissor();}
                            g.drawString(font,"…",x+w-9,yy,ink,primary&&!disabled);
                        } else g.drawString(font,s,x+(w-font.width(s))/2,yy,ink,primary&&!disabled);
                    }
                    if(hot||focus&&hover.isBlank())hover=p.tip.isBlank()?p.text:lines.size()==2?p.tip:p.text+"\n"+p.tip;
                    return;
                }
            }
            String visible=raw>available*1.25f?shortLine(p.text,available):p.text;
            int drawn=font.width(visible);
            float shrink=Math.min(1f,(float)available/Math.max(1,drawn));
            var pose=g.pose();pose.pushPose();
            pose.translate(x+(w-drawn*shrink)*.5f,y+(h-8*shrink)*.5f,0);
            pose.scale(shrink,shrink,1);
            g.drawString(font,visible,0,0,disabled?0xff70624e:primary?CREAM:INK,primary&&!disabled);
            pose.popPose();
            if(primary&&!disabled&&w-raw>=26){
                for(int tx:new int[]{x+6,x+w-8}){
                    g.fill(tx,y+h/2-1,tx+3,y+h/2,0xffffd681);
                    g.fill(tx+1,y+h/2-2,tx+2,y+h/2+1,0xffffd681);
                }
            }
        }
        if(hot||focus&&hover.isBlank()){
            if(!p.tip.isBlank())hover=p.tip;
            if(raw>w-5)hover=p.text+(p.tip.isBlank()?"":"\n"+p.tip);
        }
    }
    private void input(GuiGraphics g,Part p,int mx,int my,float delta){
        int x=p.x,y=p.y,w=p.w,h=p.h;
        var field=fields.get(p.key);
        boolean focused=field.isFocused(),hot=p.contains(mx,my);
        cut(g,x,y,w,h,focused?0xffc78223:hot?0xff977442:0xff785c41);
        cut(g,x+1,y+1,w-2,h-2,focused?0xff113443:0xff263c45);
        g.fill(x+2,y+h-2,x+w-2,y+h-1,focused?0xfff9c861:0xff617676);
        if(field.getValue().isBlank()&&!focused){
            g.drawString(font,shortLine(p.tip,w-10),x+5,y+(h-8)/2,0xffd0d5c9,false);
        } else {
            clip(g,x+2,y+1,x+w-2,y+h-1);
            try {field.render(g,mx,my,delta);}
            finally {g.disableScissor();}
        }
        if(hot&&!focused) {
            var v=field.getValue();
            if(font.width(v)>w-10)hover=v;
            else if(font.width(p.tip)>w-10||!v.isBlank())hover=p.tip;
        }
    }
    private void icon(GuiGraphics g,Part p,boolean hot){
        if(hot&&!p.tip.isBlank())hover=p.tip;
        var symbol=PAYMENTS.get(p.text);
        if(symbol!=null) {
            g.blit(symbol,p.x,p.y,16,16,0f,0f,16,16,16,16);
            return;
        }
        // Never reconstruct the offered stack, load a map or ask the client for item tooltips.
        var icon=icons.computeIfAbsent(p.text,k->{
            ResourceLocation key=ResourceLocation.tryParse(k);
            return key==null?ItemStack.EMPTY:new ItemStack(BuiltInRegistries.ITEM.get(key));
        });
        if(!icon.isEmpty())g.renderItem(icon,p.x,p.y);
        else g.drawString(font,"?",p.x+5,p.y+4,INK,false);
    }
    private void tip(GuiGraphics g,int mx,int my) {
        if(!previousHover.equals(hover)) {
            scroll=0;previousHover=hover;
            tipLines=font.split(Component.literal(hover),Math.max(40,Math.min(236,width-38)));
        }
        if(hover.isBlank()||tipLines.isEmpty())return;
        int n=Math.min(Math.max(2,(height-36)/11),tipLines.size());
        maxScroll=Math.max(0,tipLines.size()-n);
        scroll=Math.clamp(scroll,0,maxScroll);
        int w=Math.max(maxScroll>0?142:0,tipLines.stream().mapToInt(font::width).max().orElse(0))+16;
        int h=n*11+11+(maxScroll>0?12:0);
        int x=Math.clamp(mx+w+15<width?mx+10:mx-w-8,3,Math.max(3,width-w-3));
        int y=Math.clamp(my-6,3,Math.max(3,height-h-3));
        if(mx>=x-3&&mx<=x+w+3) {
            if(my+h+15<height)y=my+11;
            else if(my-h>=13)y=my-h-10;
        }
        var pose=g.pose();pose.pushPose();pose.translate(0,0,410);
        cut(g,x+1,y+2,w,h,0x73211918);
        cut(g,x,y,w,h,0xffd7a250);cut(g,x+1,y+1,w-2,h-2,0xff122b39);
        for(int i=0;i<n;i++)g.drawString(font,tipLines.get(scroll+i),x+8,y+6+11*i,i==0&&scroll==0?0xffffd58c:CREAM,false);
        if(maxScroll>0)g.drawString(font,"Колесо мыши · "+(scroll+1)+"–"+(scroll+n)+" / "+tipLines.size(),x+8,y+6+11*n,MINT,false);
        pose.popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        int x=localX(mx),y=localY(my);
        hover="";
        g.fillGradient(0,0,width,height,0x7d091c29,0xbd08161d);
        var pose=g.pose();pose.pushPose();pose.translate(ox,oy,0);pose.scale(scale,scale,1);
        cut(g,1,3,W,H,0x6608151f);
        g.blit(PAPER,0,0,W,H,0f,0f,W,H,W,H);
        drawTitle(g,x,y);
        for(var p:parts) {
            boolean hot=p.contains(x,y);
            switch(p.kind) {
                case "text" -> label(g,p,hot);
                case "wrap" -> wrap(g,p,hot);
                case "panel" -> panel(g,p);
                case "button","primary" -> button(g,p,hot);
                case "input" -> input(g,p,x,y,delta);
                case "icon" -> icon(g,p,hot);
            }
        }
        pose.popPose();
        tip(g,mx,my);
    }
}
