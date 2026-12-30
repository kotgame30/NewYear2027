package fw.market.client;

import com.google.gson.JsonObject;
import fw.market.Wire;
import fw.market.Foma;
import fw.market.CatalogIcon;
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
    private static final ResourceLocation WAYBILL=art("waybill");
    private static final ResourceLocation PAPER=art("lodge");
    private static final List<String> DESKS=List.of("wallet","exchange","trade","notices","demand","contract","mail","letter");
    private static final List<String> SIGNS=List.of("Подарки","У очага","Находки","Улов","Механизмы","Пошив");
    private static final ResourceLocation PORTRAITS=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/quest_portraits.png");
    private static final ResourceLocation TAILOR=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/sable_portrait.png");
    private static final List<String> FACES=List.of("grinch","yeti","crow","walrus","beaver","sable");
    private static final ResourceLocation COIN=itemArt("lucky_coin");
    private static final ResourceLocation EMPTY_PURSE=itemArt("billfold_0");
    private static final Map<String,ResourceLocation> PAYMENTS=Map.of(
        "frostmarket:coin",COIN, "frostmarket:advance",art("advance"),
        "frostmarket:pledge",art("pledge"), "frostmarket:reserve",art("reserve"));
    private static ResourceLocation itemArt(String key) {
        return ResourceLocation.fromNamespaceAndPath("frostmarket","textures/item/"+key+".png");
    }
    static ResourceLocation art(String key) {
        return ResourceLocation.fromNamespaceAndPath("frostmarket","textures/gui/"+key+".png");
    }

    static String local(String input){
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
    record Part(String kind,int x,int y,int w,int h,String text,String tip,int color,String key,int max,int action,String delta) {
        Part(JsonObject p) {
            this(p.get("kind").getAsString(),p.get("x").getAsInt(),p.get("y").getAsInt(),
                p.get("w").getAsInt(),p.get("h").getAsInt(),local(p.get("text").getAsString()),
                local(p.get("tip").getAsString()),p.get("color").getAsInt(),p.get("key").getAsString(),
                p.get("max").getAsInt(),p.get("action").getAsInt(),p.has("delta")?local(p.get("delta").getAsString()):"");
        }
        Part at(int a,int b,int c,int d){return new Part(kind,a,b,c,d,text,tip,color,key,max,action,delta);}
        boolean contains(int mx,int my) {
            return mx>=x&&my>=y&&mx<x+w&&my<y+h;
        }
        boolean quick(){return kind.equals("adjust")||kind.equals("preset");}
        boolean button(){return kind.equals("sample")||quick()||kind.equals("hand")||kind.equals("button")||kind.equals("primary")||kind.equals("seal")||kind.equals("offer");}
    }

    private final CargoSheet cargo;
    private final CoinFold fold;
    private final Papers papers;
    private final AtelierPanel atelier;
    private final WinchPanel winch;
    private final PostPanel post;
    private final long page;
    private final String face,subtitle,skin;
    private final long flow;
    private String hint;
    private boolean stale,peerSealed;
    private long noticeAt;
    private int reading,readMax,wing;
    private final ResourceLocation desk;
    private ResourceLocation purseArt=EMPTY_PURSE;
    private List<FormattedCharSequence> readLines;
    private boolean digits(Part p){
        return face.equals("foma")&&p.key.equals("bid")||
            flow!=0&&(p.key.equals("coins")||p.key.equals("count"))||
            face.equals("wallet")&&p.key.equals("count");
    }
    private String inspected="";
    public void notice(JsonObject patch){
        if(page!=patch.get("id").getAsLong())return;
        hint=local(patch.get("notice").getAsString());noticeAt=Util.getMillis();
        if(patch.has("peerSealed"))peerSealed=true;
        else stale=true;
        if(patch.has("inspection"))inspected=patch.get("inspection").getAsString();
    }
    private final List<Part> parts=new ArrayList<>(), focusOrder=new ArrayList<>();
    private final Map<String,EditBox> fields=new LinkedHashMap<>();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private int focus=-1, scroll, maxScroll, dragAnchor=-1, portrait=-1;
    private long busyUntil;
    // A wallet reply always replaces the sheet. Until it arrives the previous
    // controls must not accept digits that would then disappear on refresh.
    private boolean pursePending;
    private static long lastPress;
    private static int pressX=-1,pressY=-1;
    private final long displayed=Util.getMillis();
    private Foma trader;
    private float scale,ox,oy;
    private String hover="",previousHover="";
    private List<FormattedCharSequence> tipLines=List.of();

    public MarketScreen(JsonObject data) {
        super(Component.literal(data.get("title").getAsString()));
        page=data.get("id").getAsLong();
        face=data.get("face").getAsString();
        subtitle=local(data.get("subtitle").getAsString());
        skin=data.has("skin")?data.get("skin").getAsString():face;
        desk=DESKS.contains(skin)||FACES.contains(skin)?art("desk_"+skin):PAPER;
        flow=data.has("flow")?data.get("flow").getAsLong():0;
        hint=local(data.get("hint").getAsString());
        for (var el:data.getAsJsonArray("parts")) {
            Part p=new Part(el.getAsJsonObject());
            parts.add(p);
            if(face.equals("wallet")&&p.kind.equals("art")&&p.key.matches("billfold_[0-4]"))purseArt=itemArt(p.key);
        }
        winch=skin.equals("winch")?new WinchPanel(title.getString(),subtitle,data.getAsJsonObject("form")):null;
        post=skin.equals("ribbon")||skin.equals("stationery")?
            new PostPanel(skin,title.getString(),subtitle,data.getAsJsonObject("form")):null;
        atelier=winch==null&&post==null?AtelierPanel.make(face,skin,title.getString(),subtitle,parts,data):null;
        papers=switch(skin){
            case "pinboard","barter_mats","way_contract"->new Papers(skin,title.getString(),subtitle);
            default->null;
        };
        fold=skin.equals("coin_fold")&&data.has("form")?new CoinFold(data.getAsJsonObject("form")):null;
        cargo=skin.equals("tailgate")&&data.has("form")?new CargoSheet(data.getAsJsonObject("form"),parts):null;
        arrange();
    }
    private void arrange(){
        focusOrder.clear();
        for(int i=0;i<parts.size();i++){
            Part p=parts.get(i);
            if(cargo!=null){p=cargo.at(p);parts.set(i,p);}
            if(p.kind.equals("input")||p.quick()||p.button()&&p.action>=0)focusOrder.add(p);
        }
    }
    // Only the original conversation opened from this counter is represented
    // inside it. All other atlas screens and conversations remain untouched.
    boolean localConversation(){return atelier!=null||post!=null||winch!=null;}
    public void restore(MarketScreen old){
        if(cargo==null||old==null||old.cargo==null)return;
        Part from=old.current();
        boolean same=cargo.same(old.cargo);
        if(same&&fields.containsKey("bid")&&old.fields.containsKey("bid")){
            var src=old.fields.get("bid");
            fields.get("bid").setValue(src.getValue());
        }
        if(from==null)return;
        for(int i=0;i<focusOrder.size();i++){
            Part p=focusOrder.get(i);
            if(p.key.equals(from.key)&&(same||p.kind.equals("sample")&&from.text.equals(p.text))){
                focusPart(i);
                if(p.kind.equals("input")){var b=fields.get(p.key);b.moveCursorToEnd(false);b.setHighlightPos(0);}
                return;
            }
        }
        for(int i=0;i<focusOrder.size();i++)if(focusOrder.get(i).kind.equals("sample")&&focusOrder.get(i).color==1){
            focusPart(i);break;
        }
    }

    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {
        Wire.click(page,-1,flow==0?Map.of():Map.of("leave",""+flow));
        super.onClose();
    }
    @Override protected void init() {
        // Prefer a whole number of physical pixels per texel at everyday GUI sizes.
        double gui=minecraft.getWindow().getGuiScale();
        wing=FACES.contains(face)&&width*gui>=670&&height*gui>=347?112:0;
        double fit=Math.min((width-6.0)/(W+wing),(height-6.0)/H);
        double target=Math.min(fit,Math.max(1.0,Math.min(width/(wing==0?560.0:645.0),height/350.0)));
        double snapped=Math.min(Math.round(target*gui),Math.floor(fit*gui+1e-4))/gui;
        scale=(float)Math.max(.05,snapped>target*.90?snapped:target);
        ox=(float)(Math.round(gui*(width-(W-wing)*scale)/2)/gui);
        oy=(float)(Math.round(gui*(height-H*scale)/2)/gui);
        if(face.equals("foma")){
            double pixels=Math.min((width-6)*gui/512,(height-8)*gui/H);
            double z=Math.floor(pixels);
            if(z<pixels*.80)z=pixels*.94;
            scale=(float)(Math.max(.15,z)/gui);
            ox=(float)(Math.round(gui*((width-512*scale)*.68+112*scale))/gui);
            oy=(float)(Math.round(gui*(height-H*scale)*.54)/gui);
            if(minecraft.player!=null&&minecraft.level!=null)
                trader=minecraft.level.getEntitiesOfClass(Foma.class,minecraft.player.getBoundingBox().inflate(14)).stream().findFirst().orElse(null);
        }
        if(book()){
            double roomX=(width-5)*gui/CargoSheet.width,roomY=(height-6)*gui/CargoSheet.height;
            double room=Math.min(roomX,roomY);
            double aim=Math.min(room,Math.max(1,height*gui/340));
            double px=Math.floor(aim+.25);
            if(px<1||px>room)px=aim;
            scale=(float)(px/gui);
            ox=(float)(Math.round(gui*(Math.min(width*.026,(width-CargoSheet.width*scale)/2)))/gui);
            oy=(float)(Math.round(gui*((height-CargoSheet.height*scale)*.42))/gui);
            if(cargo!=null){cargo.layout();arrange();}
        }
        if(atelier!=null){
            centreDesk(606,282,gui,334);
            ox+=174*scale;oy+=15*scale;
        }
        if(winch!=null||post!=null)centreDesk(W,H,gui,313);
        if(papers!=null)centreDesk(W,H,gui,315);
        if(fold!=null)centreDesk(CoinFold.W,CoinFold.H,gui,302);
        portrait=winch==null&&post==null?FACES.indexOf(face):-1;
        if(portrait>=0&&minecraft.getResourceManager().getResource(portrait==5?TAILOR:PORTRAITS).isEmpty())portrait=-1;
        if(fields.isEmpty()) for(var p:parts) if(p.kind.equals("input")) {
            int w=Math.max(2,p.w-10);
            EditBox box=new EditBox(font,p.x+5,p.y+(p.h-8)/2,w,10,Component.literal(p.tip));
            box.setMaxLength(Math.clamp(p.max,1,240));
            box.setFilter(v->(!digits(p)||v.matches("[0-9]*"))&&v.codePoints().noneMatch(c->c==167||Character.isISOControl(c)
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
    private void centreDesk(int w,int h,double gui,int targetHeight){
        double room=Math.min((width-6)*gui/w,(height-6)*gui/h);
        double aim=Math.min(room,Math.max(1,height*gui/targetHeight));
        double px=Math.floor(aim+.5);
        if(px<1||px>room)px=aim;
        scale=(float)(px/gui);
        ox=(float)(Math.round(gui*(width-w*scale)*.5)/gui);
        oy=(float)(Math.round(gui*(height-h*scale)*.47)/gui);
    }
    boolean book(){return cargo!=null||skin.equals("waybill");}
    private boolean closeHit(int x,int y) {return papers!=null?x>=369&&x<387&&y>=14&&y<32:fold!=null?CoinFold.close(x,y):book()?x>=167&&x<184&&y>=12&&y<28:x>=370&&x<388&&y>=13&&y<32;}
    private Part current() {return focus>=0?focusOrder.get(focus):null;}
    private boolean rowAction(Part p,int x,int y){
        if(atelier!=null&&atelier.hit(p,x,y))return true;
        if(papers!=null)return papers.hit(p,x,y);
        return skin.equals("waybill")&&p.button()&&p.x==132&&p.w==47&&
            x>=14&&x<180&&y>=p.y-11&&y<p.y+14;
    }
    private void focusPart(int i) {
        focus=i;
        dragAnchor=-1;
        for(var e:fields.entrySet()) e.getValue().setFocused(i>=0&&e.getKey().equals(current().key)&&current().kind.equals("input"));
    }
    private int value(String key){
        try{return Integer.parseInt(fields.get(key).getValue());}catch(NumberFormatException e){return -1;}
    }
    private void adjust(Part p){
        var box=fields.get(p.key);
        if(box==null)return;
        int n=p.max;
        if(p.kind.equals("adjust")){
            int min=p.key.equals("count")?1:0;
            n=Math.clamp((long)Math.max(0,value(p.key))+p.color,min,Math.max(min,p.max));
        }
        box.setValue(""+n);box.moveCursorToEnd(false);box.setHighlightPos(0);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,1.35f,.13f));
    }
    private boolean guarded(Part p){
        return p.kind.equals("seal")&&(stale||Util.getMillis()-displayed<410);
    }
    private void submit(Part p) {
        if(pursePending)return;
        if(p.quick()){adjust(p);return;}
        if(guarded(p))return;
        long now=Util.getMillis();
        if(p.action<0||now<busyUntil)return;
        if(cargo!=null&&p.key.equals("checkout")&&cargo.complete()&&now-displayed<410)return;
        // Two mouse-downs on successive page ids must not turn a review into a purchase.
        if(!p.kind.equals("sample")&&now-lastPress<265&&p.contains(pressX,pressY)&&p.w>36)return;
        pressX=p.x+p.w/2;pressY=p.y+p.h/2;lastPress=now;
        busyUntil=now+380;
        var values=new LinkedHashMap<String,String>();
        fields.forEach((name,box)->values.put(name,box.getValue()));
        var sound=p.kind.equals("seal")?SoundEvents.BOOK_PUT:SoundEvents.BOOK_PAGE_TURN;
        if(winch!=null)minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK,p.kind.equals("primary")?.88f:1.28f,.22f));
        else if(face.equals("foma"))minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(),p.kind.equals("primary")?.88f:1.04f,.22f));
        else if(!face.equals("wallet"))minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound,p.kind.equals("primary")?.98f:1.16f,.17f));
        if(face.equals("wallet")){
            pursePending=true;focusPart(-1);
            hint="Кошелёк · жду подтверждения суммы…";noticeAt=now;
        }
        Wire.click(page,p.action,values);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0)return false;
        int mx=localX(x),my=localY(y);
        if(closeHit(mx,my)){onClose();return true;}
        if(pursePending)return true;
        if(cargo!=null)cargo.aim(width,height,ox,oy,scale,mx,my);
        for(int i=focusOrder.size()-1;i>=0;i--) {
            var p=focusOrder.get(i);
            if(!p.contains(mx,my)&&!rowAction(p,mx,my)&&(cargo==null||!cargo.hit(p)))continue;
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
        if(cargo!=null&&dy!=0&&maxScroll==0){
            List<Part> slots=focusOrder.stream().filter(p->p.kind.equals("sample")).toList();
            for(int i=0;i<slots.size();i++)if(slots.get(i).color==1){
                submit(slots.get(Math.floorMod(i+(dy>0?-1:1),slots.size())));return true;
            }
        }
        if(readMax>0&&dy!=0&&parts.stream().anyMatch(p->p.kind.equals("read")&&p.contains(localX(x),localY(y)))){
            reading=Math.clamp(reading+(dy>0?-2:2),0,readMax);return true;
        }
        if(!previousHover.isEmpty()&&maxScroll>0&&dy!=0) {
            scroll=Math.clamp(scroll+(dy>0?-2:2),0,maxScroll);
            return true;
        }
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==GLFW.GLFW_KEY_ESCAPE) {onClose();return true;}
        if(pursePending)return true;
        if(readMax>0&&(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN)){
            reading=Math.clamp(reading+(key==GLFW.GLFW_KEY_PAGE_UP?-5:5),0,readMax);return true;
        }
        if(key==GLFW.GLFW_KEY_TAB&&!focusOrder.isEmpty()){
            int n=focusOrder.size();
            focusPart(Math.floorMod(focus<0?(hasShiftDown()?n-1:0):focus+(hasShiftDown()?-1:1),n));
            return true;
        }
        if(cargo!=null&&(current()==null||!current().kind.equals("input"))){
            var slots=focusOrder.stream().filter(p->p.kind.equals("sample")).toList();
            int idx=key-GLFW.GLFW_KEY_1;
            if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)
                for(int i=0;i<slots.size();i++)if(slots.get(i).color==1)idx=Math.floorMod(i+(key==GLFW.GLFW_KEY_LEFT?-1:1),slots.size());
            if(idx>=0&&idx<slots.size()){
                var slot=slots.get(idx);focusPart(focusOrder.indexOf(slot));submit(slot);return true;
            }
        }
        if(focus>=0) {
            var p=current();
            if(p.kind.equals("input")){
                if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER) {
                    if(flow!=0){
                        var publish=focusOrder.stream().filter(a->a.kind.equals("primary")).findFirst();
                        if(publish.isPresent()){submit(publish.get());return true;}
                    }
                    if(face.equals("foma")&&p.key.equals("bid")){
                        var bid=focusOrder.stream().filter(a->a.button()&&a.text.equals("Предложить")).findFirst();
                        if(bid.isPresent()){submit(bid.get());return true;}
                    }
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
        return !pursePending&&focus>=0&&current().kind.equals("input")&&fields.get(current().key).charTyped(c,mods);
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
    private void resident(GuiGraphics g){
        if(wing==0)return;
        g.blit(art("wing_"+face),-112,0,112,H,0f,0f,112,H,112,H);
        if(portrait>=0&&portrait<5){
            int u=portrait%2*512,v=portrait/2*512;
            g.blit(PORTRAITS,-97,18,82,86,u+11f,v,489,512,1024,1536);
        }else if(portrait==5)g.blit(TAILOR,-97,18,82,86,24f,0,976,1024,1024,1024);
        String sign=SIGNS.get(FACES.indexOf(face));
        g.drawString(font,sign,-56-font.width(sign)/2,223,CREAM,true);
    }
    private void drawTitle(GuiGraphics g,int mx,int my){
        cut(g,13,9,29,27,0xff744328);
        cut(g,14,9,27,26,0xfff8cf78);
        g.fill(15,10,40,34,0xff193546);
        if(face.equals("foma")){
            g.fill(17,15,39,30,0xff0f171d);
            g.fill(19,12,37,19,0xff53636b);
            g.fill(20,13,36,18,0xff253543);
            for(int i=0;i<4;i++)g.fill(24,20+2*i,32,21+2*i,0xff9fabb2);
            for(int a:new int[]{18,33}){
                cut(g,a,20,5,5,0xffffbf63);cut(g,a+1,21,3,3,0xffffffe3);
                g.fill(a,29,a+5,32,0xff0f171d);
            }
            g.fill(23,27,33,29,0xffc7cfcd);
        }else if(wing>0){
            String key=switch(face){
                case "beaver"->"minecraft:iron_pickaxe";
                case "sable"->"minecraft:shears";
                case "walrus"->"minecraft:fishing_rod";
                case "yeti"->"minecraft:campfire";
                case "crow"->"minecraft:amethyst_shard";
                default->"minecraft:chest";
            };
            icon(g,new Part("icon",18,13,19,19,key,"",0,"",0,-1,""),false);
        }else if(portrait>=0&&portrait<5){
            int u=portrait%2*512,v=portrait/2*512;
            g.blit(PORTRAITS,15,10,25,24,u+6f,v+10f,500,481,1024,1536);
        } else if(portrait==5) {
            g.blit(TAILOR,15,10,25,24,4f,22f,1016,976,1024,1024);
        } else {
            var id=switch(face){
                case "wallet"->purseArt;
                case "board"->itemArt("board");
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
        String detail=inspected.isBlank()?subtitle:inspected;
        String note=shortLine(detail,315);
        if(!face.equals("foma")&&font.width(bold)<258){
            int glow=(int)(125+85*Math.sin(Util.getMillis()*.0018));
            int c=glow<<24|0xffedb0;
            g.fill(313,13,316,14,c);g.fill(314,11,315,16,c);
        }
        if(font.width(bold)>194)cut(g,242,11,font.width(bold)-191,11,0x971a2a3a);
        if(font.width(note)>194)cut(g,242,23,font.width(note)-191,11,0xa21a2a3a);
        g.drawString(font,bold,48,13,0xffffda8a,true);
        g.drawString(font,note,48,25,inspected.isBlank()?0xfff2edd3:0xffffbb7a,true);
        if(!note.equals(detail)&&mx>=47&&mx<364&&my>=24&&my<37)hover=detail;
        boolean hot=closeHit(mx,my);
        cut(g,370,14,17,17,0xffdcaf61);cut(g,371,15,15,15,hot?0xffa43527:0xff613233);
        for(int i=0;i<7;i++){
            g.fill(375+i,19+i,377+i,20+i,CREAM);g.fill(381-i,19+i,383-i,20+i,CREAM);
        }
        if(hot)hover="Закрыть · Esc";
        if(noticeAt>0&&Util.getMillis()-noticeAt<4000)cut(g,26,219,362,20,0xff78452b);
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
        boolean disabled=pursePending||(!p.quick()&&p.action<0)||guarded(p),primary=p.kind.equals("primary")||p.kind.equals("seal"),focus=current()==p;
        boolean active=!disabled&&(hot||focus);
        if(post!=null){
            post.button(g,p,active,disabled);
            if(!post.hover.isBlank())hover=post.hover;
            return;
        }
        if(winch!=null){
            winch.button(g,p,active,disabled);
            if(!winch.hover.isBlank())hover=winch.hover;
            return;
        }
        if(atelier!=null){
            atelier.button(g,p,active,disabled);
            if(!atelier.hover.isBlank())hover=atelier.hover;
            return;
        }
        if(papers!=null){
            papers.button(g,p,active,disabled);
            if(active&&!p.tip.isBlank()&&hover.isBlank())hover=p.tip;
            return;
        }
        if(fold!=null){
            fold.button(g,p,active,disabled,value("count"));
            if(active)hover=p.tip;
            return;
        }
        if(face.equals("foma")){
            if(cargo!=null)cargo.button(g,p,active);
            else roadButton(g,p,disabled,primary,active);
            if(active)hover=p.tip.isBlank()&&font.width(p.text)>w-10?p.text:p.tip;
            return;
        }
        if(skin.equals("demand")&&p.text.isBlank()){
            note(g,p);
            if(active)g.fill(x+6,y+1,x+w-1,y+h-1,0x33edac39);
            return;
        }
        if(active)cut(g,x-1,y-1,w+2,h+2,primary?0xffe6ad58:0xff9d561d);
        int rim=disabled?0xffb6a387:primary?0xff11323c:0xff83512c;
        cut(g,x,y,w,h,rim);
        int top=disabled?0xffe1ceb0:primary?(active?0xff327b76:0xff266460):(active?0xffffecb5:0xffefd397);
        int bottom=disabled?0xffd0bc9d:primary?(active?0xff175452:0xff123e44):(active?0xffe0b56d:0xffd4a366);
        if(primary&&!disabled&&!active){
            switch(face){
                case "grinch" -> {top=0xff34704c;bottom=0xff183c30;}
                case "beaver" -> {top=0xff386783;bottom=0xff163a4e;}
                case "walrus" -> {top=0xff266c81;bottom=0xff0f3e52;}
                case "sable" -> {top=0xff8a4c67;bottom=0xff532a3a;}
                case "crow" -> {top=0xff684774;bottom=0xff332541;}
                case "wallet","yeti" -> {top=0xff97482b;bottom=0xff5d2f28;}
            }
        }
        g.fillGradient(x+1,y+1,x+w-1,y+h-1,top,bottom);
        g.fill(x+2,y+1,x+w-2,y+2,disabled?0xffebdfc4:primary?(active?0xffffdc7e:0xff6fa892):0xffffedbf);
        g.fill(x+2,y+h-2,x+w-2,y+h-1,disabled?0xffc7b69a:primary?0xff122e35:0xffb98042);
        String caption=p.text;
        if(face.equals("wallet")&&primary&&fields.containsKey("count")){
            int n=value("count");
            caption+=" · "+(n>0?Integer.toString(n):"…");
        }
        int raw=font.width(caption);
        if(raw>0){
            int available=Math.max(1,w-5);
            // Real actions are always readable. On small controls use two lines before shrinking.
            if(raw>available&&h>=20) {
                List<FormattedCharSequence> lines=font.split(Component.literal(caption),available);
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
                    if(hot||focus&&hover.isBlank())hover=p.tip.isBlank()?caption:lines.size()==2?p.tip:caption+"\n"+p.tip;
                    return;
                }
            }
            String visible=raw>available*1.25f?shortLine(caption,available):caption;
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
            if(raw>w-5)hover=caption+(p.tip.isBlank()?"":"\n"+p.tip);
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
            else if(font.width(p.tip)>w-10&&v.isBlank())hover=p.tip;
        }
    }
    private void icon(GuiGraphics g,Part p,boolean hot){
        if(hot&&!p.tip.isBlank())hover=p.tip;
        if(p.text.equals("frostmarket:sealed_sheet")){
            g.blit(art("closed"),p.x,p.y,p.w,p.h,0f,0f,32,32,32,32);return;
        }
        var symbol=PAYMENTS.get(p.text);
        if(symbol!=null) {
            g.blit(symbol,p.x,p.y,p.w,p.h,0f,0f,16,16,16,16);
            return;
        }
        // Never reconstruct the offered stack, load a map or ask the client for item tooltips.
        var icon=icons.computeIfAbsent(p.kind.equals("fabric")?"fabric/"+p.color:p.text,k->{
            if(p.kind.equals("fabric")){
                var sample=CatalogIcon.stack(p.text).copy();
                if(!sample.isEmpty())sample.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
                    new net.minecraft.world.item.component.DyedItemColor(p.color,true));
                return sample;
            }
            if(face.equals("foma")||k.indexOf('#')>=0)return CatalogIcon.stack(k);
            ResourceLocation key=ResourceLocation.tryParse(k);
            return key==null?ItemStack.EMPTY:new ItemStack(BuiltInRegistries.ITEM.get(key));
        });
        if(!icon.isEmpty()){
            if(p.w==16)g.renderItem(icon,p.x,p.y);
            else{
                var pose=g.pose();pose.pushPose();pose.translate(p.x,p.y,0);
                pose.scale(p.w/16f,p.h/16f,1);g.renderItem(icon,0,0);pose.popPose();
            }
        }
        else g.drawString(font,"?",p.x+5,p.y+4,INK,false);
    }
    private void gear(GuiGraphics g,Part p){
        var pose=g.pose();pose.pushPose();
        pose.translate(p.x+p.w/2f,p.y+p.h/2f,0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((Util.getMillis()%6000)*.06f*p.color+(p.color<0?22.5f:0)));
        icon(g,new Part("icon",-p.w/2,-p.h/2,p.w,p.h,p.text,p.tip,0,"",0,-1,""),false);
        pose.popPose();
    }
    private void roadButton(GuiGraphics g,Part p,boolean disabled,boolean primary,boolean active){
        int x=p.x,y=p.y,w=p.w,h=p.h;
        {
            boolean tab=y==211;
            int edge=disabled?0xff8a7965:primary?0xff0f2929:0xff62301c;
            int high=disabled?0xffccbfa9:primary?active?0xff478177:0xff28564f:active?0xffffe39b:0xffedc47f;
            int low=disabled?0xffb7a792:primary?0xff132c2c:0xffd69a58;
            cut(g,x,y,w,h,edge);
            g.fillGradient(x+1,y+1,x+w-1,y+h-1,high,low);
            g.fill(x+2,y+1,x+w-2,y+2,primary?0xff76aaa0:0xffffe4a6);
            if(w>75){
                for(int i=6;i<w-6;i+=6)g.fill(x+i,y+h-3,x+i+3,y+h-2,primary?0xffc7ad7b:0xffb37a48);
                if(tab&&primary)g.fill(x+3,y+h-2,x+w-3,y+h,0xffedb45e);
            }
            if(active)g.fill(x+1,y+2,x+3,y+h-2,0xffffeea5);
        }
        float k=Math.min(1f,(float)(w-5)/Math.max(1,font.width(p.text)));
        var pose=g.pose();pose.pushPose();
        pose.translate(x+(w-k*font.width(p.text))/2,y+(h-k*8)/2-(active?1:0),0);
        pose.scale(k,k,1);
        g.drawString(font,p.text,0,0,disabled?0xff584636:!primary?INK:CREAM,false);
        pose.popPose();
    }
    private void large(GuiGraphics g,Part p){
        float factor=Math.min(1.38f,p.w/(float)Math.max(1,font.width(p.text)));
        var pose=g.pose();pose.pushPose();pose.translate(p.x,p.y,0);pose.scale(factor,factor,1);
        g.drawString(font,p.text,0,0,p.color|0xff000000,false);
        pose.popPose();
    }
    private void meter(GuiGraphics g,Part p){
        cut(g,p.x,p.y,p.w,p.h,0xff361c23);
        int n=(int)Math.round((p.w-2)*Math.clamp(p.color/(double)Math.max(1,p.max),0,1));
        if(n>0)g.fillGradient(p.x+1,p.y+1,p.x+n+1,p.y+p.h-1,0xfffee78d,0xffc98433);
        for(int i=1;i<=7;i++){int x=p.x+p.w*i/8;g.fill(x,p.y+1,x+1,p.y+4,0x77533222);}
    }
    private void note(GuiGraphics g,Part p){
        int x=p.x,y=p.y,w=p.w,h=p.h;
        int accent=switch(p.key){
            case "stock" -> 0xffb77935;
            case "order" -> 0xff9d372b;
            case "personal","out" -> 0xff287269;
            case "supply" -> 0xffa66d21;
            case "in" -> 0xffac5834;
            default -> 0xff716348;
        };
        cut(g,x+1,y+1,w,h,0x82170f13);
        cut(g,x,y,w,h,0xffbb894e);
        cut(g,x+1,y+1,w-2,h-2,p.key.equals("out")?0xffefe3c1:p.key.equals("personal")?0xffe6e9cc:0xffffebc7);
        g.fill(x+3,y+1,x+5,y+h-1,accent);
        g.fill(x+6,y+h-3,x+w-2,y+h-2,0x35bb8241);
        g.fill(x+w-4,y+1,x+w-1,y+4,0xffdfb775);
        if(skin.equals("notices"))g.blit(art("pin"),x-3,y+1,10,10,0f,0f,16,16,16,16);
    }
    private void read(GuiGraphics g,Part p){
        if(readLines==null)readLines=font.split(Component.literal(p.text),p.w-10);
        int lines=p.h/10;
        readMax=Math.max(0,readLines.size()-lines);
        reading=Math.min(reading,readMax);
        for(int i=0;i<lines&&i+reading<readLines.size();i++)
            g.drawString(font,readLines.get(i+reading),p.x,p.y+i*10,i+reading==0?0xff20574f:INK,false);
        if(readMax>0){
            int x=p.x+p.w-5,h=Math.max(9,lines*p.h/readLines.size());
            cut(g,x,p.y,4,p.h,0x40563622);
            cut(g,x,p.y+(p.h-h)*reading/readMax,4,h,0xff367068);
        }
    }
    private void estimate(GuiGraphics g,Part p){
        int n=value(p.key);
        boolean valid=n>=0&&n<=p.max;
        String s;
        if(p.kind.equals("remaining")){
            s=n>0&&valid?"Останется · "+(p.max-n)+" шт.":"Выбери от 1 до "+p.max;
        }else if(!valid)s="Укажи от 0 до "+p.max;
        else if(n==0)s="Монеты списаны не будут.";
        else{
            int loose=Math.min(n,p.color),hand=Math.min(n-loose,Integer.parseInt(p.text)),purse=n-hand-loose;
            var parts=new ArrayList<String>();
            if(loose>0)parts.add("сумка "+loose);
            if(hand>0)parts.add("вторая рука "+hand);
            if(purse>0)parts.add("кошельки "+purse);
            s="К оплате · "+String.join(" · ",parts);
        }
        var lines=font.split(Component.literal(s),p.w);
        for(int i=0;i<Math.min(lines.size(),p.h/10);i++)
            g.drawString(font,lines.get(i),p.x,p.y+i*10,valid?0xff22594a:0xff932d21,false);
    }
    private void badge(GuiGraphics g,Part p){
        boolean sealed=p.color==1||peerSealed&&p.key.equals("peer");
        if(sealed)g.blit(art("wax"),p.x+8,p.y-2,19,19,0f,0f,32,32,32,32);
        var text=shortLine(sealed?"Согласен":p.text,p.w-30);
        g.drawString(font,text,p.x+p.w-font.width(text)-5,p.y+4,papers!=null?(sealed?0xffaddebe:0xffedd9b8):sealed?0xff165748:0xff795032,false);
    }
    private void hand(GuiGraphics g,Part p,boolean hot){
        if(p.key.isEmpty()){button(g,p,hot);return;}
        boolean focus=current()==p;
        button(g,new Part("button",p.x,p.y,p.w,p.h,"",p.tip,0,"",0,p.action,""),hot||focus);
        icon(g,new Part("icon",p.x+3,p.y+2,16,16,p.key,"",0,"",0,-1,""),false);
        int w=p.w-21;
        var name=shortLine(p.text,w);
        g.drawString(font,name,p.x+19+(w-font.width(name))/2,p.y+6,p.action>=0?INK:0xff6c5e4d,false);
    }
    private void offer(GuiGraphics g,Part p,boolean hot){
        int x=p.x,y=p.y,right=x+p.w;
        boolean active=hot||current()==p;
        if(active)cut(g,x,y,p.w,18,0x80e7b359);
        else if(!p.delta.isBlank())cut(g,x,y,p.w,18,0xbfefbd66);
        g.fill(x+21,y+18,right-2,y+19,0x27624027);
        icon(g,new Part("icon",x+2,y+1,16,16,p.key,"",0,"",0,-1,""),false);
        var amount=""+p.max;
        int w=font.width(amount)+10;
        cut(g,right-w-2,y+2,w,14,0xff27554e);
        g.drawString(font,amount,right-w+3,y+5,CREAM,false);
        int last=right-w-6;
        if(!p.delta.isBlank()){
            int before=font.width(p.delta);
            g.drawString(font,p.delta,last-before,y+5,0xff82331d,false);
            last-=before+4;
        }
        int available=Math.max(12,last-x-23);
        if(font.width(p.text)<=available)g.drawString(font,p.text,x+22,y+5,INK,false);
        else {
            var lines=font.split(Component.literal(p.text),available);
            if(lines.size()>2)lines=font.split(Component.literal(p.text),Math.max(10,available-8));
            if(!lines.isEmpty())g.drawString(font,lines.getFirst(),x+22,y+1,INK,false);
            if(lines.size()==2)g.drawString(font,lines.get(1),x+22,y+10,INK,false);
            if(lines.size()>2){
                g.drawString(font,lines.get(1),x+22,y+10,INK,false);
                g.drawString(font,"…",last-8,y+10,INK,false);
            }
        }
        if(active)hover=p.tip;
    }
    private void tip(GuiGraphics g,int mx,int my) {
        if(!previousHover.equals(hover)) {
            scroll=0;previousHover=hover;
            int span=book()?Math.clamp((int)(width-ox-CargoSheet.width*scale)-29,80,209):Math.min(236,width-38);
            tipLines=font.split(Component.literal(hover),Math.max(40,span));
        }
        if(hover.isBlank()||tipLines.isEmpty())return;
        int ceiling=Math.clamp((int)(oy+180*scale),66,height);
        int n=Math.min(Math.max(2,(ceiling-36)/11),tipLines.size());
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
        if(book())x=Math.clamp((int)(ox+CargoSheet.width*scale)+6,3,Math.max(3,width-w-3));
        y=Math.min(y,Math.max(3,ceiling-h-3));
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
        if(atelier!=null)g.fillGradient(0,0,width,height,0x86101a20,0xb0131618);
        else if(!face.equals("foma")&&fold==null&&papers==null)g.fillGradient(0,0,width,height,0x7d091c29,0xbd08161d);
        var pose=g.pose();pose.pushPose();pose.translate(ox,oy,0);pose.scale(scale,scale,1);
        if(post!=null){
            post.render(g,x,y,closeHit(x,y));
            hover=post.hover;
        }else if(winch!=null){
            winch.render(g,x,y,closeHit(x,y));
            hover=winch.hover;
        }else if(atelier!=null){
            atelier.render(g,x,y,hint,closeHit(x,y));
            hover=atelier.hover;
        }else if(papers!=null){
            papers.render(g,x,y,hint,closeHit(x,y),stale||noticeAt!=0&&Util.getMillis()-noticeAt<3500);
            hover=papers.hover;
        }else if(fold!=null){
            fold.render(g,x,y,pursePending);hover=fold.hover;
        }else if(cargo!=null){
            cargo.aim(width,height,ox,oy,scale,x,y);
            cargo.render(g,x,y,trader);hover=cargo.hover;
        }else if(book()){
            g.blit(WAYBILL,0,0,CargoSheet.width,CargoSheet.height,0f,0f,CargoSheet.width,CargoSheet.height,CargoSheet.width,CargoSheet.height);
            g.fill(167,12,184,28,closeHit(x,y)?0xff963521:0xff452727);
            g.drawString(font,"×",173,16,CREAM,false);
        }else{
            cut(g,1,3,W,H,0x6608151f);
            g.blit(desk,0,0,W,H,0f,0f,W,H,W,H);
            resident(g);
            drawTitle(g,x,y);
        }
        for(var p:parts) {
            boolean hot=p.contains(x,y)||rowAction(p,x,y)||cargo!=null&&cargo.hit(p);
            switch(p.kind) {
                case "text" -> label(g,p,hot);
                case "gear" -> gear(g,p);
                case "sample" -> {
                    if(cargo!=null){cargo.sample(g,p,hot||current()==p);if(hot&&!cargo.label(g,p,width,ox,oy,scale))hover=p.tip;}
                }
                case "strike" -> {label(g,p,hot);g.fill(p.x,p.y+4,p.x+Math.min(p.w,font.width(p.text)),p.y+5,0xffa43e2d);}
                case "wrap" -> wrap(g,p,hot);
                case "panel" -> panel(g,p);
                case "button","primary","adjust","preset","seal" -> button(g,p,hot);
                case "remaining","sources" -> estimate(g,p);
                case "offer" -> offer(g,p,hot);
                case "hand" -> hand(g,p,hot);
                case "art" -> g.blit(art(p.key),p.x,p.y,p.w,p.h,0f,0f,128,128,128,128);
                case "badge" -> badge(g,p);
                case "read" -> read(g,p);
                case "note" -> {if(atelier!=null)atelier.note(g,p);else if(papers!=null)papers.note(g,p);else note(g,p);}
                case "large" -> large(g,p);
                case "meter" -> meter(g,p);
                case "input" -> input(g,p,x,y,delta);
                case "fabric" -> {
                    if(atelier==null)cut(g,p.x-7,p.y-2,p.w+14,p.h+4,0xff000000|p.color);
                    icon(g,p,hot);
                }
                case "icon" -> icon(g,p,hot);
            }
        }
        pose.popPose();
        if(focus<0||face.equals("foma")||flow!=0){
            // Opening a page centres the pointer over the middle offer. Wait for
            // deliberate movement before covering the dialogue with an item tip.
            if(pointerX<0){pointerX=mx;pointerY=my;}
            if(Math.abs(pointerX-mx)+Math.abs(pointerY-my)>1)pointing=true;
            if(!pointing)return;
        }
        tip(g,mx,my);
    }
    private int pointerX=-1,pointerY;
    private boolean pointing;
}
