package groundwork;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class AtlasScreen extends Screen {
    private static final int INK=0xff412e21, GOLD=0xffe6bf72, PAPER=0xfff1deaf, SEA=0xff214747;
    private static final int[] PINS={0,0xff20716a,0xffb4482e,0xff516c99,0xff955482,0xffa77716};
    private static final String[] NAMES={"","Лагерь","Опасность","Источник","Тайник","Путь"};
    private static final String[] LAND={"Чистый лист","Равнина","Лес","Вода","Горы","Снега","Песок","Болото","Тайга"};
    private final UUID id;
    private CompoundTag view;
    private AtlasPaper chart;
    private int x,y,side,size,firstX,firstZ,span=16;
    private int selectedX,selectedZ,kind=1,scroll;
    private boolean dragging;
    private double anchorX,anchorY;
    private int baseX,baseZ;
    private EditBox label;
    private Button save,erase;
    private String notice="";
    private long noticeUntil;

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> AtlasNetwork.receive=AtlasScreen::receive);
    }

    private static void receive(AtlasNetwork.View message) {
        Minecraft client=Minecraft.getInstance();
        if(client.player==null || message.page()==null || message.page().getByteArray("terrain").length!=128*128
                || !message.id().equals(AtlasItem.id(client.player.getMainHandItem())))return;
        if(message.open()){
            client.setScreen(new AtlasScreen(message));
        }else if(client.screen instanceof AtlasScreen screen && screen.id.equals(message.id())){
            var old=screen.pins().copy();
            if(!java.util.Arrays.equals(screen.view.getByteArray("terrain"),message.page().getByteArray("terrain"))){
                screen.chart.close();
                screen.chart=new AtlasPaper(message.page().getByteArray("terrain"));
            }
            screen.view=message.page();
            screen.scroll=Math.min(screen.scroll,Math.max(0,screen.pins().size()-screen.rows()));
            screen.select(screen.selectedX,screen.selectedZ);
            screen.notice=old.equals(screen.pins())?"Без изменений":old.size()>screen.pins().size()?"Метка удалена":"Метка записана";
            screen.noticeUntil=System.currentTimeMillis()+1800;
        }
    }

    private AtlasScreen(AtlasNetwork.View message) {
        super(Component.literal("Полевой атлас"));
        id=message.id();
        view=message.page();
        var player=Minecraft.getInstance().player;
        selectedX=Math.clamp(AtlasLibrary.cellX(player.getBlockX()),0,127);
        selectedZ=Math.clamp(AtlasLibrary.cellZ(player.getBlockZ()),0,127);
        centre(selectedX,selectedZ);
    }
    private ListTag pins(){ return view.getList("pins",Tag.TAG_COMPOUND); }
    private int rows(){return Math.max(1,(size-122)/14);}
    private int clamp(int start){return Math.clamp(start,0,128-span);}
    private void centre(int cx,int cz){ firstX=clamp(cx-span/2);firstZ=clamp(cz-span/2); }
    private int px(int cx){return x+(int)((cx-firstX+.5)*size/span);}
    private int py(int cz){return y+(int)((cz-firstZ+.5)*size/span);}
    private boolean over(double mx,double my){return mx>=x && mx<x+size && my>=y && my<y+size;}
    private int cell(double delta){return (int)Math.floor(delta*span/size);}

    private Button action(int left,int top,int width,String title,Button.OnPress press,int colour) {
        return addRenderableWidget(new Button(left,top,width,16,Component.literal(title),press,supplier->supplier.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
                int bx=getX(),by=getY();
                g.fill(bx,by,bx+getWidth(),by+16,INK);
                g.fill(bx+1,by+1,bx+getWidth()-1,by+15,active?colour:0xffa18d6b);
                if(active && isHoveredOrFocused())g.fill(bx+1,by+1,bx+getWidth()-1,by+15,0x33ffffff);
                int start=bx+(getWidth()-font.width(getMessage()))/2;
                g.drawString(font,getMessage(),start,by+4,active?0xffffedc4:0xff524734,false);
            }
        });
    }

    @Override protected void init(){
        size=Math.max(140,Math.min(300,Math.min(width-156,height-54)));
        x=(width-size-146)/2+9;
        y=(height-size-46)/2+22;
        side=x+size+11;
        if(chart==null)chart=new AtlasPaper(view.getByteArray("terrain"));
        String draft=label==null?null:label.getValue();
        label=addRenderableWidget(new EditBox(font,side+4,y+50,108,11,Component.literal("Подпись метки")));
        label.setBordered(false);
        label.setMaxLength(22);
        label.setTextColor(PAPER);
        label.setHint(Component.literal("Название"));
        save=action(side,y+66,68,"Записать",b->send(kind),SEA);
        erase=action(side+70,y+66,46,"Стереть",b->send(0),0xff8b4433);
        action(x,y+size+4,17,"−",b->zoom(false,x+size/2.,y+size/2.),SEA);
        action(x+19,y+size+4,17,"+",b->zoom(true,x+size/2.,y+size/2.),SEA);
        action(x+38,y+size+4,52,"К себе",b->{
            select(AtlasLibrary.cellX(minecraft.player.getBlockX()),AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
            centre(selectedX,selectedZ);
        },SEA);
        action(side+91,y+size+4,25,"×",b->onClose(),0xff8b4433);
        select(selectedX,selectedZ);
        if(draft!=null)label.setValue(draft);
    }

    private void select(int cx,int cz) {
        selectedX=Math.clamp(cx,0,127);selectedZ=Math.clamp(cz,0,127);
        setFocused(null);
        var pins=pins();
        for(int i=0;i<pins.size();i++){
            var pin=pins.getCompound(i);
            if(pin.getInt("x")==selectedX && pin.getInt("z")==selectedZ){
                kind=pin.getInt("kind");
                label.setValue(pin.getString("label"));
                erase.active=true;
                save.active=true;
                return;
            }
        }
        label.setValue("");
        erase.active=false;
        save.active=pins.size()<32;
    }

    private void send(int type) {
        PacketDistributor.sendToServer(new AtlasNetwork.Edit(id,selectedX,selectedZ,type,label.getValue().strip()));
    }

    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        var player=minecraft.player;
        if(player==null || !player.isAlive() || player.level().dimension()!=Level.OVERWORLD ||
                !player.level().getWorldBorder().isWithinBounds(player.blockPosition()) ||
                !id.equals(AtlasItem.id(player.getMainHandItem())))onClose();
    }
    @Override public void removed(){
        if(chart!=null){chart.close();chart=null;}
        super.removed();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if((key==257 || key==335) && label.isFocused() && save.active){send(kind);return true;}
        return super.keyPressed(key,scan,mods);
    }

    private void zoom(boolean closer,double mx,double my){
        int next=closer?Math.max(8,span/2):Math.min(128,span*2);
        double fx=(mx-x)/size, fz=(my-y)/size;
        int change=span-next;
        span=next;
        firstX=clamp(firstX+(int)Math.round(fx*change));
        firstZ=clamp(firstZ+(int)Math.round(fz*change));
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(over(mx,my)){zoom(dy>0,mx,my);return true;}
        if(mx>=side && mx<side+116 && my>=y+107 && my<y+size){
            scroll=Math.clamp(scroll+(dy<0?1:-1),0,Math.max(0,pins().size()-rows()));
            return true;
        }
        return super.mouseScrolled(mx,my,dx,dy);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0 && over(mx,my)){
            dragging=true;anchorX=mx;anchorY=my;baseX=firstX;baseZ=firstZ;
            return true;
        }
        if(button==0 && mx>=side && mx<side+116){
            if(my>=y+13 && my<y+30){kind=Math.min(5,1+(int)((mx-side)/24));return true;}
            if(my>=y+111 && my<y+111+rows()*14){
                int index=scroll+(int)(my-y-111)/14;
                if(index<pins().size()){
                    var pin=pins().getCompound(index);
                    select(pin.getInt("x"),pin.getInt("z"));
                    centre(selectedX,selectedZ);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(dragging && button==0){
            firstX=clamp(baseX+(int)Math.round((anchorX-mx)*span/size));
            firstZ=clamp(baseZ+(int)Math.round((anchorY-my)*span/size));
            return true;
        }
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(dragging && button==0){
            dragging=false;
            if(over(mx,my) && Math.hypot(anchorX-mx,anchorY-my)<4)
                select(firstX+cell(mx-x),firstZ+cell(my-y));
            return true;
        }
        return super.mouseReleased(mx,my,button);
    }

    private void text(GuiGraphics g,String value,int x,int y,int colour){
        g.drawString(font,value,x,y,colour,false);
    }
    private static void pin(GuiGraphics g,int u,int v,int kind) {
        for(int i=-4;i<=4;i++){
            int dx=switch(kind){
                case 1 -> i<0?i+4:i==0?4:3;
                case 2 -> (i+1+4)/2;
                case 3 -> i<0?(i+5)/2:i<3?3:6-i;
                case 4 -> Math.abs(i)==4?2:4;
                default -> 4-Math.abs(i);
            };
            boolean edge=Math.abs(i)==4;
            g.fill(u-dx,v+i,u+dx+1,v+i+1,INK);
            if(dx>0 && !edge)g.fill(u-dx+1,v+i,u+dx,v+i+1,PINS[kind]);
        }
        if(kind==2){
            g.fill(u,v-1,u+1,v+1,PAPER);
            g.fill(u,v+2,u+1,v+3,PAPER);
        }else if(kind==4){
            g.fill(u-3,v-1,u+4,v,INK);
            g.fill(u-1,v-1,u+1,v+2,GOLD);
        }else if(kind==1)g.fill(u-1,v+1,u+1,v+4,PAPER);
        else g.fill(u-1,v-1,u+1,v+1,0xffffefc3);
    }
    private static void cross(GuiGraphics g,int u,int v,int colour){
        for(int i:new int[]{-1,1}){
            g.fill(u+3*i,v,u+7*i,v+1,colour);
            g.fill(u,v+3*i,u+1,v+7*i,colour);
        }
    }
    private record Box(int left,int top,int width,int height) {
        boolean overlaps(Box b) {
            return left<=b.left+b.width && b.left<=left+width &&
                top<=b.top+b.height && b.top<=top+height;
        }
    }

    // At small scales reserve the pins first. Hide a crowded caption until it is hovered.
    private void captions(GuiGraphics g,int mx,int my,int playerX,int playerY) {
        var occupied=new java.util.ArrayList<Box>();
        occupied.add(new Box(playerX-7,playerY-7,15,15));
        var pins=pins();
        int hover=-1;
        double closest=7;
        for(int i=0;i<pins.size();i++){
            var p=pins.getCompound(i);
            int u=px(p.getInt("x")),v=py(p.getInt("z"));
            if(!over(u,v))continue;
            occupied.add(new Box(u-4,v-4,9,9));
            double distance=Math.hypot(mx-u,my-v);
            if(distance<closest){hover=i;closest=distance;}
        }
        for(int i=0;i<pins.size();i++){
            var p=pins.getCompound(i);
            int u=px(p.getInt("x")),v=py(p.getInt("z"));
            if(!over(u,v))continue;
            String full=p.getString("label");
            if(full.isBlank())continue;
            if(i==hover){
                setTooltipForNextRenderPass(Component.literal(full));
                continue;
            }
            if(span>32)continue;
            String shortName=font.plainSubstrByWidth(full,size-4);
            int w=font.width(shortName)+4, left=Math.clamp(u-w/2,x,x+size-w);
            for(Box box:new Box[]{new Box(left,v-20,w,10),new Box(left,v+11,w,10),
                    new Box(u+11,v-5,w,10),new Box(u-w-10,v-5,w,10)}){
                if(box.top<y || box.top+10>y+size || box.left<x || box.left+w>x+size)continue;
                if(occupied.stream().anyMatch(box::overlaps))continue;
                g.fill(box.left,box.top,box.left+w,box.top+10,0xdf412e21);
                text(g,shortName,box.left+2,box.top+1,PAPER);
                occupied.add(box);
                break;
            }
        }
    }
    private void drawMap(GuiGraphics g,int mx,int my){
        g.fill(x-2,y-2,x+size+2,y+size+2,INK);
        chart.render(g,x,y,size,firstX,firstZ,span);
        g.enableScissor(x,y,x+size,y+size);
        var pins=pins();
        for(int i=0;i<pins.size();i++){
            var mark=pins.getCompound(i);
            int u=px(mark.getInt("x")),v=py(mark.getInt("z"));
            if(!over(u,v))continue;
            pin(g,u,v,mark.getInt("kind"));
        }
        int u=px(AtlasLibrary.cellX(minecraft.player.getBlockX()));
        int v=py(AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
        captions(g,mx,my,u,v);
        double yaw=Math.toRadians(minecraft.player.getYRot());
        g.renderOutline(u-5,v-5,11,11,0xfffff4d0);
        g.renderOutline(u-6,v-6,13,13,SEA);
        int facingX=u-(int)Math.round(8*Math.sin(yaw)),facingZ=v+(int)Math.round(8*Math.cos(yaw));
        g.fill(facingX-2,facingZ-2,facingX+3,facingZ+3,SEA);
        g.fill(facingX-1,facingZ-1,facingX+2,facingZ+2,0xfffff4d0);
        cross(g,px(selectedX),py(selectedZ),0xffa83321);
        if(over(mx,my))cross(g,px(firstX+cell(mx-x)),py(firstZ+cell(my-y)),INK);
        g.disableScissor();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);
        drawBook(g,mx,my);
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){}
    private void drawBook(GuiGraphics g,int mx,int my){
        int right=side+125,bottom=y+size+24;
        g.fill(x-6,y-19,right+3,bottom+3,0x80000000);
        g.fill(x-9,y-22,right,bottom,INK);
        g.fill(x-7,y-20,right-2,bottom-2,0xffd5af72);
        g.fill(x-6,y-19,right-3,y-4,SEA);
        text(g,"ПОЛЕВОЙ АТЛАС",x,y-15,PAPER);
        text(g,"↑ СЕВЕР",x+size-46,y-15,GOLD);
        text(g,"FROST WAR",side,y-15,PAPER);
        String stamp="№"+AtlasLibrary.stamp(id);
        text(g,stamp,side+116-font.width(stamp),y-15,GOLD);
        g.fill(side-5,y-2,side+121,y+size+2,PAPER);
        g.fill(side-7,y-3,side-6,y+size+2,0xff886343);
        drawMap(g,mx,my);
        var pins=pins();
        text(g,"ЗНАК",side,y+2,INK);
        text(g,NAMES[kind],side+116-font.width(NAMES[kind]),y+2,PINS[kind]);
        for(int i=1;i<=5;i++){
            int u=side+(i-1)*24;
            g.fill(u,y+13,u+20,y+30,i==kind?INK:0xffd7b97e);
            if(i==kind)g.fill(u+1,y+14,u+19,y+29,0xffffedc4);
            pin(g,u+10,y+21,i);
        }
        text(g,"ПОДПИСЬ",side,y+35,INK);
        g.fill(side,y+46,side+116,y+62,0xff463b2c);
        g.fill(side,y+62,side+116,y+63,label.isFocused()?SEA:0xffac8855);
        g.fill(side,y+90,side+116,y+91,0xffba9763);
        text(g,"МЕТКИ",side,y+97,INK);
        String count=pins.size()+" / 32";
        text(g,count,side+116-font.width(count),y+97,INK);
        if(pins.isEmpty()){
            text(g,"Нажми на карту",side,y+115,0xff805d3c);
            if(size>148)text(g,"и выбери знак",side,y+127,0xff805d3c);
        }
        for(int i=scroll;i<Math.min(pins.size(),scroll+rows());i++){
            var mark=pins.getCompound(i);
            int top=y+111+(i-scroll)*14;
            if(mark.getInt("x")==selectedX && mark.getInt("z")==selectedZ)
                g.fill(side,top,side+116,top+13,0xffddbf88);
            int type=mark.getInt("kind");
            pin(g,side+6,top+6,type);
            String name=mark.getString("label");
            text(g,font.plainSubstrByWidth(name.isBlank()?NAMES[type]:name,99),side+14,top+3,INK);
        }
        if(pins.size()>rows())text(g,"↕",side+108,y+size-9,INK);
        int cellX=over(mx,my)?firstX+cell(mx-x):selectedX;
        int cellZ=over(mx,my)?firstZ+cell(my-y):selectedZ;
        text(g,LAND[view.getByteArray("terrain")[cellZ*128+cellX]],x+94,y+size+9,INK);
        text(g,System.currentTimeMillis()<noticeUntil?notice:"Тяни мышью",side,y+size+9,INK);
    }
}
