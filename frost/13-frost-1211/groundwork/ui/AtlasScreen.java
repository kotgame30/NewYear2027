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
    private AtlasPaper chart,preview;
    private void discardPreview(){
        if(preview!=null){preview.close();preview=null;}
    }
    private int x,y,side,size,firstX,firstZ,span=16;
    private int selectedX,selectedZ,kind=1,scroll;
    private boolean dragging;
    private double anchorX,anchorY;
    private int baseX,baseZ;
    private EditBox label;
    private Button save,erase,copy,print,scope,allPins,bookmark;
    private static final int WORLD=AtlasLibrary.SIZE;
    private boolean printing,comparing,guiding;
    private Button guide,forward,backward,direct,stopGuide,seal,compare,combine,goal;
    private int pathCount,conflicts;
    private ListTag ink=new ListTag();
    private int inkMask;
    private boolean inkReady,secretPreview;
    private boolean sealed(){return view.getInt("stage")>0;}
    private boolean editing(){return !sealed() && !printing && !guiding;}
    private CompoundTag source(){return comparing?view.getCompound("other"):view;}
    private ListTag original(){return view.getList("pins",Tag.TAG_COMPOUND);}
    private static boolean sameCell(CompoundTag a,CompoundTag b){
        return a.getInt("x")==b.getInt("x") && a.getInt("z")==b.getInt("z");
    }
    private int mask,areaPins;
    private int areaX=-1,areaZ,areaSpan,known;
    private final int[] inFrame=new int[32];
    private record Tab(int u,int v,int index) {}
    private final java.util.List<Tab> tabs=new java.util.ArrayList<>();
    private int count;
    private boolean has(int index){return !printing || (mask & 1<<index)!=0;}
    private String notice="";
    private long noticeUntil;

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> AtlasNetwork.receive=AtlasScreen::receive);
    }

    private static void receive(AtlasNetwork.View message) {
        Minecraft client=Minecraft.getInstance();
        var data=message.page();
        if(client.player==null || data==null || !message.id().equals(AtlasItem.id(client.player.getMainHandItem())))return;
        if(data.contains("chart")){
            data.putByteArray("terrain", AtlasLibrary.decode(data.getByteArray("chart")));
            data.remove("chart");
        }
        if(data.contains("other")){
            var other=data.getCompound("other");
            if(!other.getUUID("id").equals(AtlasItem.id(client.player.getOffhandItem())))data.remove("other");
            else{
                other.putByteArray("terrain",AtlasLibrary.decode(other.getByteArray("chart")));
                other.remove("chart");
            }
        }
        if(message.open()){
            if(data.contains("terrain"))client.setScreen(new AtlasScreen(message));
        }else if(client.screen instanceof AtlasScreen screen && screen.id.equals(message.id())){
            screen.apply(data);
        }
    }

    private void apply(CompoundTag data){
        if(data.contains("receipt")){
            notice=data.getString("receipt");
            if(data.getBoolean("printed") || data.contains("terrain"))prepare(false);
        }else{
            var next=data.getList("pins",Tag.TAG_COMPOUND);
            notice=pins().equals(next)?"Без изменений":pins().size()>next.size()?"Метка удалена":"Метка записана";
        }
        if(data.contains("terrain")){
            chart.close();
            chart=new AtlasPaper(data.getByteArray("terrain"));
            view=data;
            areaX=-1;
        }else if(data.contains("pins")){
            view.put("pins",data.get("pins"));
            view.putLong("revision",data.getLong("revision"));
        }
        if(data.contains("pins")){
            // A selection belongs to one particular ordering of the source notes.
            mask=0;
            areaX=-1;
            select(selectedX,selectedZ);
            scroll=Math.min(scroll,Math.max(0,pins().size()-rows()));
        }
        if(sealed())focusGoal();
        controls();
        noticeUntil=System.currentTimeMillis()+2400;
    }

    private AtlasScreen(AtlasNetwork.View message) {
        super(Component.literal("Полевой атлас"));
        id=message.id();
        view=message.page();
        var player=Minecraft.getInstance().player;
        selectedX=Math.clamp(AtlasLibrary.cellX(player.getBlockX()),0,WORLD-1);
        selectedZ=Math.clamp(AtlasLibrary.cellZ(player.getBlockZ()),0,WORLD-1);
        centre(selectedX,selectedZ);
        if(sealed())focusGoal();
    }
    private void focusGoal(){
        var mark=original().getCompound(original().size()-1);
        selectedX=mark.getInt("x");selectedZ=mark.getInt("z");
        // This is also called by the constructor, before Screen.init assigns minecraft.
        var player=Minecraft.getInstance().player;
        int cx=AtlasLibrary.cellX(player.getBlockX()),cz=AtlasLibrary.cellZ(player.getBlockZ());
        int delta=Math.max(Math.abs(selectedX-cx),Math.abs(selectedZ-cz));
        span=16;
        while(span<WORLD && span<delta+5)span=Math.min(WORLD,span*2);
        centre((selectedX+cx)/2,(selectedZ+cz)/2);
    }
    private ListTag pins(){ return source().getList("pins",Tag.TAG_COMPOUND); }
    private int rows(){return Math.max(1,(size-(printing?(comparing?109:129):116))/14);}
    private int clamp(int start){return Math.clamp(start,0,WORLD-span);}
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
        size=Math.max(140,Math.min(384,Math.min(width-156,height-54)));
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
            span=16;
            select(AtlasLibrary.cellX(minecraft.player.getBlockX()),AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
            centre(selectedX,selectedZ);
        },SEA);
        action(x+92,y+size+4,48,"Обзор",b->overview(),SEA);
        bookmark=action(side,y+88,74,"К району",b->{
            int[] area=view.getIntArray("area");
            span=area[2];firstX=area[0];firstZ=area[1];
        },SEA);
        guide=action(side,y+size+4,42,"Поход",b->{
            if(printing || guiding)prepare(false);
            else{guiding=true;setFocused(null);controls();}
        },SEA);
        copy=action(side+44,y+size+4,45,"Копия",b->prepare(true),0xff86502c);
        compare=action(side+44,y+size+4,45,"Сверка",b->{comparing=true;prepare(true);},0xff86502c);
        goal=action(side+44,y+size+4,45,"К цели",b->focusGoal(),0xff8b4433);
        forward=action(side,y+19,116,"По маршруту",b->navigate(sealed()?3:1),SEA);
        backward=action(side,y+39,116,"Обратный путь",b->navigate(-1),SEA);
        direct=action(side,y+59,116,"К перекрестию",b->navigate(2),0xff86502c);
        stopGuide=action(side,y+79,116,"Убрать компас",b->navigate(0),0xff8b4433);
        scope=action(side,y+15,116,"Весь лист",b->overview(),SEA);
        allPins=action(side,y+34,116,"Все метки",b->{ updateArea();mask=(mask==areaPins?0:areaPins); },SEA);
        print=action(side,y+size-17,116,"Снять копию",b->sendClip(false),0xff86502c);
        seal=action(side,y+size-36,116,"Тайный путь",b->sendClip(true),0xff8b4433);
        combine=action(side,y+size-17,116,"Перенести",b->sendClip(false),SEA);
        controls();
        action(side+91,y+size+4,25,"×",b->onClose(),0xff8b4433);
        select(selectedX,selectedZ);
        if(draft!=null)label.setValue(draft);
    }

    private void sendClip(boolean secret){
        updateArea();
        var clip=new AtlasLibrary.Clip(firstX,firstZ,span,mask & areaPins);
        long revision=view.getLong("revision");
        if(comparing){
            var other=source();
            PacketDistributor.sendToServer(new AtlasNetwork.Trace(id,revision,other.getUUID("id"),other.getLong("revision"),clip));
        }else PacketDistributor.sendToServer(new AtlasNetwork.Print(id,revision,clip,secret));
    }
    private void navigate(int direction){
        PacketDistributor.sendToServer(new AtlasNetwork.Navigate(id,view.getLong("revision"),direction,selectedX,selectedZ));
        onClose();
    }
    private void prepare(boolean enable){
        discardPreview();
        printing=enable;
        guiding=false;
        if(!enable)comparing=false;
        mask=scroll=0;
        areaX=-1;
        noticeUntil=0;
        setFocused(null);
        controls();
    }
    private void controls(){
        bookmark.visible=editing() && view.contains("area");
        label.visible=save.visible=erase.visible=editing();
        boolean books=AtlasItem.id(minecraft.player.getOffhandItem())!=null;
        copy.visible=editing() && !books;
        compare.visible=editing() && books;
        compare.active=view.contains("other");
        guide.setMessage(Component.literal(printing || guiding?"Назад":"Поход"));
        goal.visible=sealed() && !guiding;
        forward.visible=stopGuide.visible=guiding;
        direct.visible=backward.visible=guiding && !sealed();
        forward.setMessage(Component.literal(sealed()?"Вести к печати":"По маршруту"));
        forward.active=backward.active=original().stream().anyMatch(p->((CompoundTag)p).getInt("kind")==5);
        scope.visible=allPins.visible=printing;
        print.visible=seal.visible=printing && !comparing;
        combine.visible=comparing;
        if(printing)updateArea();
    }
    private void overview(){
        span=span==WORLD?16:WORLD;
        centre(selectedX,selectedZ);
    }
    private void updateArea(){
        if(firstX!=areaX || firstZ!=areaZ || span!=areaSpan){
            discardPreview();
            areaX=firstX;areaZ=firstZ;areaSpan=span;
            scroll=count=areaPins=known=conflicts=0;
            inkReady=false;
            var clip=new AtlasLibrary.Clip(firstX,firstZ,span,-1);
            var list=pins();
            for(int i=0;i<list.size();i++){
                if(!clip.includes(i,list.getCompound(i)))continue;
                if(comparing){
                    var incoming=list.getCompound(i);
                    if(original().contains(incoming))continue;
                    if(original().stream().anyMatch(p->sameCell((CompoundTag)p,incoming)))conflicts|=1<<i;
                }
                inFrame[count++]=i;
                if((conflicts & 1<<i)==0)areaPins|=1<<i;
            }
            mask&=areaPins;
            byte[] terrain=source().getByteArray("terrain"),own=view.getByteArray("terrain");
            for(int row=firstZ;row<firstZ+span;row++)
                for(int col=firstX;col<firstX+span;col++){
                    int i=row*WORLD+col;
                    if(terrain[i]!=0 && (!comparing || own[i]==0))known++;
                }
            scope.setMessage(Component.literal(span==WORLD?"К району":"Весь лист"));
        }
        allPins.active=areaPins!=0;
        pathCount=0;
        ListTag notes=pins();
        for(int i=0;i<notes.size();i++)if(has(i) && notes.getCompound(i).getInt("kind")==5)pathCount++;
        seal.active=pathCount>=2 && AtlasItem.clean(minecraft.player.getOffhandItem());
        combine.active=(known>0 || mask!=0) && Integer.bitCount(mask)+original().size()<=32;
        String caption=areaPins!=0 && mask==areaPins?"Убрать все метки":"Все метки в рамке";
        if(!allPins.getMessage().getString().equals(caption))allPins.setMessage(Component.literal(caption));
        print.active=AtlasItem.clean(minecraft.player.getOffhandItem()) && (known>0 || mask!=0);
    }

    private void select(int cx,int cz) {
        selectedX=Math.clamp(cx,0,WORLD-1);selectedZ=Math.clamp(cz,0,WORLD-1);
        setFocused(null);
        var pins=original();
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
        PacketDistributor.sendToServer(new AtlasNetwork.Edit(id,view.getLong("revision"),selectedX,selectedZ,type,label.getValue().strip()));
    }

    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        var player=minecraft.player;
        if(player!=null && view.contains("other") && !view.getCompound("other").getUUID("id").equals(AtlasItem.id(player.getOffhandItem()))){
            view.remove("other");
            prepare(false);
        }
        if(player==null || !player.isAlive() || player.level().dimension()!=Level.OVERWORLD ||
                !player.level().getWorldBorder().isWithinBounds(player.blockPosition()) ||
                !id.equals(AtlasItem.id(player.getMainHandItem())))onClose();
    }
    @Override public void removed(){
        discardPreview();
        if(chart!=null){chart.close();chart=null;}
        super.removed();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if((printing || guiding) && key==256){prepare(false);return true;}
        if(editing() && (key==257 || key==335) && label.isFocused() && save.active){send(kind);return true;}
        return super.keyPressed(key,scan,mods);
    }

    private void zoom(boolean closer,double mx,double my){
        int next=closer?(span==WORLD?256:Math.max(8,span/2)):Math.min(WORLD,span*2);
        double fx=(mx-x)/size, fz=(my-y)/size;
        int change=span-next;
        span=next;
        firstX=clamp(firstX+(int)Math.round(fx*change));
        firstZ=clamp(firstZ+(int)Math.round(fz*change));
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(over(mx,my)){zoom(dy>0,mx,my);return true;}
        if(mx>=side && mx<side+116 && my>=listTop() && my<y+size){
            scroll=Math.clamp(scroll+(dy<0?1:-1),0,Math.max(0,listSize()-rows()));
            return true;
        }
        return super.mouseScrolled(mx,my,dx,dy);
    }
    private int listTop(){return y+(printing?70:111);}
    private int listSize(){return printing?count:pins().size();}
    private int pinAt(int i){return printing?inFrame[i]:i;}
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0 && over(mx,my)){
            dragging=true;anchorX=mx;anchorY=my;baseX=firstX;baseZ=firstZ;
            return true;
        }
        if(button==0 && !guiding && mx>=side && mx<side+116){
            if(editing() && my>=y+13 && my<y+30){kind=Math.min(5,1+(int)((mx-side)/24));return true;}
            if(my>=listTop() && my<listTop()+rows()*14){
                int index=scroll+(int)(my-listTop())/14;
                if(index<listSize()){
                    if(printing){mask^=areaPins & (1<<pinAt(index));return true;}
                    var pin=pins().getCompound(index);
                    select(pin.getInt("x"),pin.getInt("z"));
                    if(span>32)span=16;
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
            if(over(mx,my) && Math.hypot(anchorX-mx,anchorY-my)<4){
                if(printing){
                    if(span>32)return true;
                    updateArea();
                    int best=-1;
                    double distance=7;
                    for(int i=0;i<count;i++){
                        var p=pins().getCompound(inFrame[i]);
                        double d=Math.hypot(mx-px(p.getInt("x")),my-py(p.getInt("z")));
                        if(d<distance){distance=d;best=inFrame[i];}
                    }
                    if(best>=0)mask^=areaPins & (1<<best);
                }else if(span>32){
                    int cx=firstX+cell(mx-x),cz=firstZ+cell(my-y);
                    double distance=9;
                    for(int i=0;i<pins().size();i++){
                        var p=pins().getCompound(i);
                        int u=px(p.getInt("x")),v=py(p.getInt("z"));
                        if(!over(u,v))continue;
                        double d=Math.hypot(u-mx,v-my);
                        if(d<distance){distance=d;cx=p.getInt("x");cz=p.getInt("z");}
                    }
                    for(Tab tab:tabs){
                        if(Math.abs(tab.u-mx)>8 || Math.abs(tab.v-my)>6)continue;
                        var mark=pins().getCompound(tab.index);
                        cx=mark.getInt("x");cz=mark.getInt("z");
                        break;
                    }
                    span=16;
                    select(cx,cz);
                    centre(cx,cz);
                }else select(firstX+cell(mx-x),firstZ+cell(my-y));
            }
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
        if(!printing)occupied.add(new Box(playerX-7,playerY-7,15,15));
        var pins=ink;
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
    // Connect hand-drawn waypoints in their writing order. Only visible notes enter the preview.
    private void routes(GuiGraphics g,ListTag list){
        int lastX=0,lastY=0;
        boolean start=true;
        for(int i=0;i<list.size();i++){
            var p=list.getCompound(i);
            if(p.getInt("kind")!=5)continue;
            int u=px(p.getInt("x")),v=py(p.getInt("z"));
            if(!start){
                int dx=u-lastX,dy=v-lastY;
                boolean horizontal=Math.abs(dx)>=Math.abs(dy);
                int run=horizontal?dx:dy,origin=horizontal?lastX:lastY,min=horizontal?x:y;
                int low=Math.max(min,Math.min(origin,origin+run));
                int high=Math.min(min+size,Math.max(origin,origin+run));
                for(int at=low;run!=0 && at<high;at++){
                    if(Math.abs(at-origin)%7>3)continue;
                    float t=(float)(at-origin)/run;
                    int a=lastX+Math.round(t*dx),b=lastY+Math.round(t*dy);
                    if(!over(a,b))continue;
                    g.fill(a-1,b-1,a+2,b+2,0x88ffecb3);
                    g.fill(a,b,a+1,b+1,0xff963928);
                }
            }
            lastX=u;lastY=v;start=false;
        }
    }

    // On the world sheet a group becomes a numbered tab. A click reopens a local sheet.
    private void clusters(GuiGraphics g,int mx,int my,int playerU,int playerV){
        var list=ink;
        tabs.clear();
        long used=0;
        for(int i=0;i<list.size();i++){
            if((used & 1L<<i)!=0)continue;
            var mark=list.getCompound(i);
            int u=px(mark.getInt("x")),v=py(mark.getInt("z"));
            if(!over(u,v))continue;
            int n=1;
            for(int j=i+1;j<list.size();j++){
                if((used & 1L<<j)!=0)continue;
                var other=list.getCompound(j);
                int ox=px(other.getInt("x")),oy=py(other.getInt("z"));
                if(over(ox,oy) && Math.abs(ox-u)<=16 && Math.abs(oy-v)<=14){
                    used|=1L<<j;
                    n++;
                }
            }
            int a=Math.clamp(u,x+8,x+size-9),b=Math.clamp(v,y+6,y+size-7);
            if(!printing && Math.abs(a-playerU)<15 && Math.abs(b-playerV)<14){
                b=playerV+(playerV>y+18?-16:16);
                g.fill(a,Math.min(v,b),a+1,Math.max(v,b),INK);
            }
            tabs.add(new Tab(a,b,i));
            if(n==1)pin(g,a,b,mark.getInt("kind"));
            else{
                String number=Integer.toString(n);
                g.fill(a-8,b-6,a+9,b+6,INK);
                g.fill(a-7,b-5,a+8,b+5,0xff963928);
                text(g,number,a-font.width(number)/2,b-4,PAPER);
            }
            if(Math.abs(mx-a)<=8 && Math.abs(my-b)<=6){
                String name=mark.getString("label");
                String hint=n>1?"Меток рядом • "+n:(name.isBlank()?NAMES[mark.getInt("kind")]:name);
                setTooltipForNextRenderPass(Component.literal(hint+(printing?" • выбери в списке":" • приблизить")));
            }
        }
    }

    // Compose the actual pin order once per selection. Existing route legs precede imported ones.
    private void project(boolean hidden){
        if(!printing){ink=original();inkReady=false;secretPreview=false;return;}
        if(inkReady && inkMask==mask && secretPreview==hidden)return;
        if(hidden!=secretPreview)discardPreview();
        secretPreview=hidden;
        inkReady=true;
        inkMask=mask;
        ink=new ListTag();
        if(comparing)ink.addAll(original());
        var notes=pins();
        for(int i=0;i<notes.size();i++){
            if(!has(i))continue;
            var mark=notes.getCompound(i);
            if(hidden && mark.getInt("kind")!=5)continue;
            ink.add(mark);
            if(hidden)break;
        }
    }

    private void drawMap(GuiGraphics g,int mx,int my){
        g.fill(x-2,y-2,x+size+2,y+size+2,INK);
        // Ink at the edges must come from the same clipped cells as the buyer's atlas.
        project(on(seal,mx,my) && seal.active);
        if(printing && (secretPreview || comparing || span<WORLD) && !dragging && preview==null){
            byte[] data=comparing?view.getByteArray("terrain").clone():new byte[AtlasLibrary.CELLS];
            byte[] source=source().getByteArray("terrain");
            for(int i=0;!secretPreview && i<span;i++){
                int start=(firstZ+i)*WORLD+firstX;
                if(comparing){
                    for(int j=start;j<start+span;j++)if(data[j]==0)data[j]=source[j];
                }else System.arraycopy(source,start,data,start,span);
            }
            preview=new AtlasPaper(data,comparing?view.getByteArray("terrain"):null);
        }
        (preview==null?chart:preview).render(g,x,y,size,firstX,firstZ,span);
        g.enableScissor(x,y,x+size,y+size);
        var pins=ink;
        int u=px(AtlasLibrary.cellX(minecraft.player.getBlockX()));
        int v=py(AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
        routes(g,pins);
        if(span>32)clusters(g,mx,my,u,v);
        else{
            for(int i=0;i<pins.size();i++){
                var mark=pins.getCompound(i);
                int a=px(mark.getInt("x")),b=py(mark.getInt("z"));
                if(!over(a,b))continue;
                pin(g,a,b,mark.getInt("kind"));
            }
            captions(g,mx,my,u,v);
        }
        if(printing){
            g.disableScissor();
            g.renderOutline(x-1,y-1,size+2,size+2,GOLD);
            return;
        }
        double yaw=Math.toRadians(minecraft.player.getYRot());
        g.renderOutline(u-5,v-5,11,11,0xfffff4d0);
        g.renderOutline(u-6,v-6,13,13,SEA);
        int facingX=u-(int)Math.round(8*Math.sin(yaw)),facingZ=v+(int)Math.round(8*Math.cos(yaw));
        g.fill(facingX-2,facingZ-2,facingX+3,facingZ+3,SEA);
        g.fill(facingX-1,facingZ-1,facingX+2,facingZ+2,0xfffff4d0);
        if(span<=32)cross(g,px(selectedX),py(selectedZ),0xffa83321);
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
        for(int i=y+4;i<y+size;i+=7)g.fill(x-6,i,x-5,i+4,0xff8a623b);
        String title=comparing?"СВЕРКА КАРТ":printing?(size<180?"КОПИЯ":"КОПИЯ  /  ПРОСМОТР"):
                sealed()?"ТАЙНЫЙ ПУТЬ":guiding?"ЭКСПЕДИЦИЯ":"ПОЛЕВОЙ АТЛАС";
        text(g,title,x,y-15,PAPER);
        if(size>=275 && (span>32 || comparing)){
            String hint=comparing?"Бирюзой • новое":printing?"Метки в списке":"Нажми для приближения";
            text(g,hint,x+size-58-font.width(hint),y-15,PAPER);
        }
        text(g,"↑ СЕВЕР",x+size-46,y-15,GOLD);
        text(g,"FROST WAR",side,y-15,PAPER);
        String stamp="№"+AtlasLibrary.stamp(id);
        text(g,stamp,side+116-font.width(stamp),y-15,GOLD);
        g.fill(side-5,y-2,side+121,y+size+2,PAPER);
        g.fill(side-7,y-3,side-6,y+size+2,0xff886343);
        if(printing)updateArea();
        drawMap(g,mx,my);
        if(printing)drawPreview(g,mx,my);
        else if(guiding)drawJourney(g);
        else if(sealed())drawSeal(g);
        else drawEditor(g,mx,my);
        if(!guiding){
            drawList(g,mx,my);
            drawLegend(g);
        }
        if(compare.visible && !compare.active && on(compare,mx,my))
            setTooltipForNextRenderPass(Component.literal("Открой атласы у стола картографа"));
        if(copy.visible && on(copy,mx,my))setTooltipForNextRenderPass(Component.literal("Копия или тайный путь • чистый атлас во второй руке"));
        if(guiding && on(direct,mx,my))setTooltipForNextRenderPass(Component.literal("Выбери место на листе левой кнопкой"));
        if(guiding && on(backward,mx,my))setTooltipForNextRenderPass(Component.literal("От последнего знака «Путь» к первому"));
        if(guide.visible && !printing && !guiding && on(guide,mx,my))
            setTooltipForNextRenderPass(Component.literal("Выбери путь или цель и включи компас"));
        int cellX=over(mx,my)?firstX+cell(mx-x):selectedX;
        int cellZ=over(mx,my)?firstZ+cell(my-y):selectedZ;
        int index=cellZ*WORLD+cellX;
        int cell=secretPreview?0:view.getByteArray("terrain")[index];
        if(comparing && cell==0 && over(mx,my))cell=source().getByteArray("terrain")[index];
        String terrain=LAND[cell];
        String width=span==WORLD?"Весь мир":"≈ "+span*AtlasLibrary.STEP+" бл.";
        if(size>=196)text(g,width,x+size-font.width(width),y+size+9,INK);
        if(size>=270)text(g,terrain,x+146,y+size+9,INK);
        if(System.currentTimeMillis()<noticeUntil){
            int w=font.width(notice),left=x+(size+127-w)/2;
            g.fill(left-5,y+size-15,left+w+5,y+size,SEA);
            text(g,notice,left,y+size-12,PAPER);
        }
    }
    private void drawLegend(GuiGraphics g){
        int bottom=y+size-(printing?(comparing?36:56):2);
        if(bottom-listTop()-Math.max(2,listSize())*14<48)return;
        int u=side+20,v=bottom-22;
        g.fill(side,bottom-45,side+116,bottom-44,0xffba9763);
        // Engraved compass and a rough length for the path actually drawn on this sheet.
        for(int i=0;i<32;i++){
            double angle=i*Math.PI/16;
            int a=u+(int)Math.round(12*Math.cos(angle)),b=v+(int)Math.round(12*Math.sin(angle));
            g.fill(a,b,a+1,b+1,0xffb89962);
        }
        for(int i=-7;i<=7;i++){
            g.fill(u+i,v+i,u+i+1,v+i+1,0xffa88148);
            g.fill(u+i,v-i,u+i+1,v-i+1,0xffa88148);
        }
        for(int i=-13;i<=13;i++){
            int w=(13-Math.abs(i))/3;
            g.fill(u-w,v+i,u+w+1,v+i+1,i<0?0xff983b29:SEA);
            g.fill(u+i,v-w,u+i+1,v+w+1,INK);
            g.fill(u+i,v-w,u+i+1,v,0xffb28a44);
        }
        g.fill(u-1,v-1,u+2,v+2,GOLD);
        text(g,"С",u-2,v-22,INK);
        text(g,"З",u-20,v-3,INK);
        text(g,"В",u+15,v-3,INK);
        text(g,"Ю",u-3,v+14,INK);
        int n=0,cx=0,cz=0;
        double blocks=0;
        var list=ink;
        for(int i=0;i<list.size();i++){
            var p=list.getCompound(i);
            if(p.getInt("kind")!=5)continue;
            int a=p.getInt("x"),b=p.getInt("z");
            if(n++>0)blocks+=Math.hypot(a-cx,b-cz)*AtlasLibrary.STEP;
            cx=a;cz=b;
        }
        if(n>=2){
            text(g,"МАРШРУТ",side+48,v-15,SEA);
            text(g,"Точек • "+n,side+48,v-3,INK);
            text(g,"≈ "+Math.round(blocks/10)*10+" бл.",side+48,v+8,INK);
        }else{
            text(g,"МАСШТАБ",side+48,v-15,SEA);
            text(g,"Колесо мыши",side+48,v-3,INK);
            text(g,"Тяни за лист",side+48,v+8,INK);
        }
    }

    private static boolean on(Button b,int mx,int my){
        return b.visible && mx>=b.getX() && mx<b.getX()+b.getWidth() && my>=b.getY() && my<b.getY()+16;
    }

    private void drawPreview(GuiGraphics g,int mx,int my){
        text(g,comparing?"НОВЫХ":secretPreview?"ПЕЧАТЬ":"В КОПИИ",side,y+2,INK);
        String cells=secretPreview?"1 / "+pathCount:(comparing?"+":"")+known+" кл.";
        text(g,cells,side+116-font.width(cells),y+2,SEA);
        text(g,comparing?"ДОБАВИТЬ":"ВЫБЕРИ МЕТКИ",side,y+56,INK);
        String n=Integer.bitCount(mask)+"/"+count;
        text(g,n,side+116-font.width(n),y+56,SEA);
        if(comparing){
            String hint=combine.active?"Из №"+AtlasLibrary.stamp(source().getUUID("id")):
                (known==0 && mask==0?"Нет новых данных":"Не хватает места");
            text(g,hint,side,y+size-30,combine.active?SEA:0xff893127);
            if(on(combine,mx,my))setTooltipForNextRenderPass(Component.literal("Дополнить основной атлас • свои записи сохранятся"));
            return;
        }
        String hint=!AtlasItem.clean(minecraft.player.getOffhandItem())?"Нужен чистый атлас":
            (known==0 && mask==0?"Пустой район":pathCount>=2?"Печатей • "+pathCount:"Копия по рамке");
        text(g,hint,side,y+size-49,print.active?SEA:0xff893127);
        if(on(seal,mx,my))setTooltipForNextRenderPass(Component.literal(pathCount<2?
            "Выбери хотя бы два знака «Путь»":"Только точки пути • по одной, без рельефа"));
        if(on(print,mx,my))setTooltipForNextRenderPass(Component.literal("Весь район и выбранные метки сразу"));
    }

    private void drawSeal(GuiGraphics g){
        int n=view.getInt("stage"),total=view.getInt("stages");
        var target=original().getCompound(n-1);
        text(g,"ПЕЧАТЬ",side,y+4,0xff882f22);
        String step=n+" / "+total;
        text(g,step,side+116-font.width(step),y+4,INK);
        g.fill(side,y+17,side+116,y+20,0xffcbab76);
        g.fill(side,y+17,side+116*(n-1)/total,y+20,SEA);
        g.fill(side+116*(n-1)/total,y+16,side+116*n/total,y+21,0xffa43e2c);
        int u=side+16,v=y+42;
        for(int i=-12;i<=12;i++){
            int w=(int)Math.sqrt(156-i*i);
            g.fill(u-w,v+i+2,u+w+1,v+i+3,0xff915736);
            g.fill(u-w,v+i,u+w+1,v+i+1,0xff7c2d22);
            if(w>2)g.fill(u-w+2,v+i,u+w-1,v+i+1,i<0?0xffbe5130:0xffa03b2a);
        }
        pin(g,u,v,5);
        text(g,"Дойди до",side+35,y+32,INK);
        text(g,"этой точки",side+35,y+44,INK);
        String name=target.getString("label");
        text(g,font.plainSubstrByWidth(name.isBlank()?"Точка "+n:name,115),side,y+63,SEA);
        text(g,"Поход • компас",side,y+79,INK);
        g.fill(side,y+92,side+116,y+93,0xffba9763);
        text(g,"ОТКРЫТО",side,y+98,INK);
    }

    private void drawJourney(GuiGraphics g){
        text(g,"КОМПАС",side,y+4,SEA);
        g.fill(side,y+14,side+116,y+15,0xffba9763);
        if(sealed()){
            text(g,"До печати",side,y+43,INK);
            text(g,view.getInt("stage")+" / "+view.getInt("stages"),side+75,y+43,0xff882f22);
            text(g,"Цель сменится",side,y+55,INK);
            text(g,"на месте",side,y+66,INK);
        }
        text(g,"Держи книгу",side,y+103,INK);
        text(g,"в основной руке",side,y+115,INK);
        if(size<164)return;
        g.fill(side,y+130,side+116,y+131,0xffba9763);
        var list=original();
        int n=0;
        for(int i=0;i<list.size();i++){
            var p=list.getCompound(i);
            if(p.getInt("kind")!=5)continue;
            int top=y+141+14*n++;
            if(top+11>=y+size)break;
            String name=p.getString("label");
            text(g,""+n,side,top,0xff8a5635);
            pin(g,side+19,top+4,5);
            text(g,font.plainSubstrByWidth(name.isBlank()?"Точка":name,87),side+28,top,INK);
        }
        if(n==0){
            text(g,"Для маршрута",side,y+140,INK);
            text(g,"ставь знаки «Путь»",side,y+152,INK);
        }
        if(size>222+14*n && !sealed())profile(g);
    }

    // Sample only the ink already on the page. Unknown cells never query the client world.
    private void profile(GuiGraphics g){
        int cx=AtlasLibrary.cellX(minecraft.player.getBlockX()),cz=AtlasLibrary.cellZ(minecraft.player.getBlockZ());
        if(cx<0 || cz<0 || cx>=WORLD || cz>=WORLD)return;
        int dx=selectedX-cx,dz=selectedZ-cz;
        byte[] terrain=view.getByteArray("terrain");
        int[] colours={0xffac9068,0xff97ab62,0xff487450,0xff357d98,0xff765539,0xffeeeede,0xffd79240,0xff8ca78f,0xff47776a};
        int top=y+size-55;
        g.fill(side,top,side+116,top+1,0xffba9763);
        text(g,"К ПЕРЕКРЕСТИЮ",side,top+6,INK);
        g.fill(side,top+18,side+116,top+29,INK);
        int water=0,unknown=0;
        for(int i=0;i<114;i++){
            int a=cx+Math.round(i*dx/113f),b=cz+Math.round(i*dz/113f);
            int k=terrain[b*WORLD+a];
            if(k==3)water++;
            if(k==0)unknown++;
            g.fill(side+1+i,top+19,side+2+i,top+28,colours[k]);
        }
        String distance="≈ "+Math.round(Math.hypot(dx,dz)*AtlasLibrary.STEP/10)*10+" бл.";
        text(g,distance,side,top+34,SEA);
        text(g,unknown>0?"Есть белые пятна":water>0?"На пути вода":"По прямой",side,top+45,INK);
    }
    private void drawEditor(GuiGraphics g,int mx,int my){
        var pins=pins();
        text(g,"ЗНАК",side,y+2,INK);
        text(g,NAMES[kind],side+116-font.width(NAMES[kind]),y+2,PINS[kind]);
        for(int i=1;i<=5;i++){
            int u=side+(i-1)*24;
            g.fill(u,y+13,u+20,y+30,i==kind?INK:0xffd7b97e);
            if(i==kind)g.fill(u+1,y+14,u+19,y+29,0xffffedc4);
            pin(g,u+10,y+21,i);
            if(mx>=u && mx<u+20 && my>=y+13 && my<y+30)
                setTooltipForNextRenderPass(Component.literal(i==5?"Путь • соедини несколько точек":NAMES[i]));
        }
        text(g,"ПОДПИСЬ",side,y+35,INK);
        g.fill(side,y+46,side+116,y+62,0xff463b2c);
        g.fill(side,y+62,side+116,y+63,label.isFocused()?SEA:0xffac8855);
        if(!bookmark.visible){
            g.fill(side,y+90,side+116,y+91,0xffba9763);
            text(g,"МЕТКИ",side,y+97,INK);
        }
        String count=pins.size()+" / 32";
        text(g,count,side+116-font.width(count),y+97,INK);
    }
    private void drawList(GuiGraphics g,int mx,int my){
        int top=listTop();
        if(listSize()==0){
            text(g,printing?"Только местность":"Нажми на карту",side,top+4,0xff805d3c);
            if(!printing && size>148)text(g,"и выбери знак",side,top+16,0xff805d3c);
            return;
        }
        int indent=printing?13:0;
        for(int row=scroll;row<Math.min(listSize(),scroll+rows());row++,top+=14){
            int i=pinAt(row);
            var mark=pins().getCompound(i);
            boolean hover=mx>=side && mx<side+116 && my>=top && my<top+14;
            boolean selected=printing?has(i):mark.getInt("x")==selectedX && mark.getInt("z")==selectedZ;
            if(selected || hover)g.fill(side,top,side+116,top+13,selected?0xffddbf88:0xffe6ce97);
            if(printing){
                if((conflicts & 1<<i)!=0){
                    text(g,"×",side+4,top+3,0xff982d1f);
                    if(hover)setTooltipForNextRenderPass(Component.literal("Здесь уже есть твоя метка"));
                }else g.renderOutline(side+2,top+2,9,9,INK);
                if(selected)g.fill(side+4,top+4,side+9,top+9,SEA);
            }
            int type=mark.getInt("kind");
            pin(g,side+6+indent,top+6,type);
            String name=mark.getString("label");
            if(name.isBlank())name=NAMES[type];
            String shortName=font.plainSubstrByWidth(name,98-indent);
            text(g,shortName,side+14+indent,top+3,INK);
            if(hover && !shortName.equals(name))setTooltipForNextRenderPass(Component.literal(name));
        }
        if(listSize()>rows()){
            int h=rows()*14;
            g.fill(side+114,listTop(),side+116,listTop()+h,0xffcfb67e);
            int start=listTop()+scroll*h/listSize();
            g.fill(side+114,start,side+116,start+h*rows()/listSize(),SEA);
        }
    }
}
