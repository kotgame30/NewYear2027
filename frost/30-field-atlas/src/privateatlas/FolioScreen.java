package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ChunkPos;
import org.lwjgl.glfw.GLFW;
import static privateatlas.Folio.*;
import static privateatlas.Stationery.*;

/** A single responsive spread. A contextual slip narrows the map instead of covering the picked point. */
final class FolioScreen extends Screen {
    enum Pane { MAP,COURSE,STAMP,BOOK,JOURNAL,GROUP,PIN,WRITE,ROUTES,ROUTE,PATH,PLANS,PLAN,NOTE,COPIES,CUT,HIDE,OBSERVATIONS,PROOF,DEST,REVIEW,ERASE,BURN }
    enum Tool { READ,PROFILE,TRACE,AREA,ROUTE,MOVE_PIN,MOVE_COPY,MOVE_STOP }
    record Hit(String id,int x,int y,int w,int h,String tip,Runnable act){
        boolean has(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    final FolioClient client;
    final Chart land=new Chart(false),cave=new Chart(true);
    final BookNotes notes;
    final PrintDesk desk;
    final GuideDesk walk;
    final Section section=new Section();
    final TrailProfile trace=new TrailProfile();
    final ArrayList<Hit> hits=new ArrayList<>();
    final Map<String,EditBox> fields=new LinkedHashMap<>();
    final List<EditBox> activeFields=new ArrayList<>();
    final List<int[]> labels=new ArrayList<>();
    GuiGraphics g;
    Pane pane=Pane.MAP;
    Tool tool=Tool.READ;
    boolean overview;
    boolean below,manual,proof,follow=true,needsFit,initialized,waiting;
    UUID planId=NONE,pinId=NONE,routeId=NONE;
    int x,y,w,h,top,body,pw,px,py,inner,iy,scroll,maxScroll,mx,my;
    int age,timeout,burnStart=-1,noticeEnd,focusIndex=-1;
    boolean burnHeld,burning,finishSent,preparing,reviewing;
    long ticket;
    String notice="",tip="",hovered="";
    boolean error;
    double pressedX,pressedY,anchorX,anchorZ;
    int dragged=-1;
    boolean moved;
    Hit pressed;
    private final Callouts symbols=new Callouts();
    final Crossings crossings=new Crossings();
    final List<Callouts.Spot> spots=symbols.spots;
    List<UUID> nearby=List.of();
    Pane pinSource=Pane.MAP;
    int pinScroll;
    BlockPos here;
    String eraseKind;
    UUID eraseId=NONE;
    Pane prior=Pane.MAP;
    boolean inPanel,cameraSaved;
    double restoreX,restoreZ,restoreScale;
    private static final String[] TABS={"Карта","План","Журнал","Пути","Копии"};
    static final String LOCAL_HINT="Осмотреть местность крупным планом";
    private int localRequest;
    private static final int[] SYMBOL={7,8,9,10,11};
    FolioScreen(FolioClient v){
        super(Component.literal(v.name));client=v;notes=new BookNotes(this);desk=new PrintDesk(this);walk=new GuideDesk(this);
    }
    Chart chart(){return below?cave:land;}
    FolioClient.Layer layer(){return proof&&client.proof!=null?client.proof:client.page;}
    Page page(){return layer().content;}
    boolean readOnly(){return proof||client.sheet;}
    boolean isLive(){return !readOnly()&&planId.equals(NONE);}
    boolean recording(){return !client.archive&&(client.automatic||client.manual);}
    boolean hasDraft(){return client.live!=null&&!client.live.cells.isEmpty();}
    boolean savedDraft(){return !readOnly()&&page().plans.containsKey(client.savedPlan);}
    String draftTitle(){return recording()?"План рядом":"Последний план";}
    private BlockPos readerBand(){
        var player=minecraft.player;
        return isLive()&&recording()?client.liveBand(player):Survey.band(player.blockPosition());
    }
    Survey plan(){return isLive()?(localRequest==0?client.live:null):page().plans.get(planId);}
    private int readerLevel(){
        int band=readerBand().getY();
        var s=plan();
        return s==null?band:s.view().level(band);
    }
    private List<Integer> floors(){
        var s=plan();
        return s==null?List.of():s.view().floors;
    }
    boolean narrow(){return w<485;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int a,int b,float f){}
    @Override protected void init(){
        notes.invalidate();
        // Minecraft detaches widgets before reinitialising. Keep the actual draft and restore focus.
        if(initialized){
            var focused=getFocused();releaseFire();pressed=null;dragged=-1;grip=-1;
            for(var box:fields.values())addWidget(box);
            if(focused instanceof EditBox box&&fields.containsValue(box))setFocused(box);
        }
        int gutter=Math.clamp(width/24,14,55);
        x=gutter;y=Math.clamp(height/10,24,46);w=width-2*x;h=height-y-Math.clamp(height/16,14,36);
        top=y+5;body=h-25;
        if(!initialized){
            initialized=true;
            manual=client.manual||client.preferSurface;
            below=recording()&&!client.preferSurface&&!client.sheet;
            var player=minecraft.player;
            land.center(player.getX(),player.getZ());cave.center(player.getX(),player.getZ());
            cave.level=readerLevel();
            if(client.sheet){pane=Pane.PROOF;desk.initView();}
            layout();
            double k=Math.min(w,body*1.35)/300.0;
            int n=page().land.size();
            land.scale=n<=100?k>=1?2.75:2.25:n<250?1.875:1.5;
            if(client.atlasScale>0)land.scale=client.atlasScale;
            if(client.sheet)land.fitPaper(page());
            else if(client.preferSurface&&recording()&&hasDraft())client.live.footprint().include(land);
            needsFit=below;
            if(below&&isLive()&&hasDraft()&&player.blockPosition().equals(client.lastReadAt)){
                var view=client.bookmarks.view(client.live,null);
                // Reopen a recent view while standing still. A new location needs its own floor.
                if(view!=null&&view.level()==readerLevel()){
                    view.apply(cave);needsFit=false;
                }
            }
        }
        else{
            layout();
            if(tool==Tool.PROFILE&&!below)section.reframe(land);
            if((pane==Pane.CUT||pane==Pane.OBSERVATIONS)&&desk.area!=null&&desk.area.valid())land.fitArea(desk.area,land.scale);
            if(pane==Pane.PROOF&&!below&&page().bounds!=null)land.fitPaper(page());
        }
    }
    void layout(){
        pw=pane==Pane.MAP?0:Math.min(Math.max(168,(int)(w*.365)),Math.min(246,w-110));
        px=x+w-pw;py=top+2;
        // Keep the bottom ribbons off the surveyed ground, even when the map is panned.
        int ribbon=pane==Pane.MAP&&tool==Tool.READ&&!readOnly()&&(!below||isLive())?27:0;
        land.frame(x+4,top,w-pw-8,body-(below?0:ribbon));
        cave.frame(x+4,top,w-pw-8,body-(below?ribbon:0));
        if(tool==Tool.TRACE&&below)trace.layout(cave,body);
        inner=pw-22;
    }
    void clearInputs(){
        setFocused(null);fields.clear();activeFields.clear();clearWidgets();
    }
    void remember(){
        if(cameraSaved||below||readOnly())return;
        restoreX=land.cx;restoreZ=land.cz;restoreScale=land.scale;cameraSaved=true;
    }
    void restore(){
        if(!cameraSaved)return;
        land.center(restoreX,restoreZ);land.scale=restoreScale;cameraSaved=false;
    }
    void pane(Pane next){
        if(next!=Pane.MAP)overview=false;
        if(localRequest!=0){localRequest=0;manual(false);}
        if(preparing||reviewing){
            preparing=reviewing=waiting=false;client.send("cancel");client.proof=null;client.preview=0;
        }
        if(pane==Pane.MAP&&next!=Pane.MAP&&tool!=Tool.AREA)remember();
        if(next==Pane.MAP)restore();
        if(pane==Pane.BURN&&next!=pane)releaseFire();
        if(next!=pane)noticeEnd=0;
        clearInputs();scroll=0;maxScroll=0;grip=-1;focusIndex=-1;
        notes.dismiss();pane=next;tool=Tool.READ;layout();hits.clear();symbols.clear();crossings.signs.clear();
    }
    void map(){
        if(readOnly()){pane(Pane.PROOF);return;}
        pane(Pane.MAP);pinId=routeId=NONE;
    }
    void mapTab(){
        bookmark();
        boolean fromLive=below&&isLive()&&recording()&&hasDraft();
        if(!readOnly())client.preferSurface=recording();
        below=false;planId=NONE;manual=true;map();
        if(fromLive&&client.atlasScale==0){
            land.scale=Math.max(3.5,land.scale);
            client.live.footprint().include(land);
            if(land.scale<2.25&&land.h>220)land.scale=2.25;
        }
    }
    void caveTab(){
        if(readOnly()){
            if(below&&!page().plans.isEmpty())pane(Pane.PLANS);
            else if(!page().plans.isEmpty())notes.plan(page().plans.keySet().iterator().next());
            else tell("На этом листе нет планов",true);
            return;
        }
        if(hasDraft()&&!client.archive){
            if(below&&isLive()&&pane==Pane.MAP){follow=true;needsFit=true;}
            else openDraft();
            return;
        }
        if(!page().plans.isEmpty()){
            notes.plan(client.bookmarks.recent(null,page().plans).id);
            return;
        }
        if(!client.archive){localPlan();return;}
        pane(Pane.PLANS);
    }
    private void bookmark(){
        if(overview||!below||readOnly()||needsFit||tool!=Tool.READ||pane!=Pane.MAP&&pane!=Pane.PLAN)return;
        client.bookmarks.remember(plan(),cave);
    }
    /** Starts a real survey at the player's feet. Never show a remote draft while
     * the server is deciding whether this is still the same expedition. */
    void localPlan(){
        if(readOnly()||client.archive||localRequest!=0)return;
        bookmark();client.preferSurface=false;below=manual=follow=true;planId=NONE;here=null;map();
        localRequest=age+100;needsFit=true;manual(true);
    }
    void surveyUpdated(boolean replaced){
        if(!below||!isLive())return;
        if(localRequest!=0){
            if(!client.manual)return;
            localRequest=0;
            var p=minecraft.player;
            cave.level=readerLevel();cave.center(p.getX(),p.getZ());
            cave.scale=Math.clamp(Math.floor((cave.h-42)/17.0),5,16);
            needsFit=false;
        }else if(replaced){
            needsFit=follow=true;here=null;trace.reset();
        }
    }
    void openDraft(){
        if(readOnly()||!hasDraft())return;
        client.preferSurface=false;
        below=manual=true;planId=NONE;here=null;map();follow=false;
        restorePlan();
        if(recording()&&!needsFit&&(cave.level!=readerLevel()||
            !cave.contains(cave.sx(minecraft.player.getX()),cave.sy(minecraft.player.getZ())))){
            follow=true;needsFit=true;
        }
    }
    void restorePlan(){
        var s=plan();needsFit=true;
        if(s==null||readOnly())return;
        var view=client.bookmarks.view(s,null);
        if(view!=null&&floors().contains(view.level())){
            view.apply(cave);needsFit=false;
        }
    }
    void manual(boolean enable){var t=new CompoundTag();t.putBoolean("on",enable);client.send("manual",t);}
    void auto(){
        client.preferSurface=false;
        if(client.manual)manual(false);
        manual=false;below=client.automatic;follow=true;needsFit=below;planId=NONE;map();self();
    }
    void self(){
        if(overview&&plan()!=null)cave.scale=client.chosenScale.getOrDefault(plan().id,Math.clamp((cave.h-35)/25.0,6,15));
        overview=false;cameraSaved=false;
        if(pane==Pane.COURSE){walk.fit();return;}
        if(client.sheet&&!proof&&client.following()!=null){
            chart().center(minecraft.player.getX(),minecraft.player.getZ());chart().scale=6;return;
        }
        if(readOnly()){if(below)needsFit=true;else land.fitPaper(page());return;}
        if(tool==Tool.TRACE)trace.reset();
        var p=minecraft.player;var c=chart();follow=true;
        if(below){
            int level=readerLevel();
            if((!isLive()||!recording())&&plan()!=null&&!plan().cells.containsKey(readerBand())){
                tell("Ты за пределами этого плана",false);return;
            }
            c.level=level;
        }
        c.center(p.getX(),p.getZ());
    }
    void level(int dir){
        overview=false;
        var s=plan();if(s==null)return;
        var floors=floors();int i=floors.indexOf(cave.level)+dir;
        if(i>=0&&i<floors.size()){
            bookmark();
            int level=floors.get(i);
            var last=readOnly()?null:client.bookmarks.view(s,level);
            if(last==null)cave.fitSurvey(s,level);else last.apply(cave);
            follow=false;here=null;needsFit=false;
        }
    }
    void focusFoot(boolean old){
        if(!below||!isLive()||plan()==null)return;
        var trail=old?client.faded:client.steps;
        if(trail.isEmpty())return;
        var at=Survey.band(old?trail.getLast():trail.getFirst());
        if(!plan().cells.containsKey(at)){tell("На этом ярусе нет замера пола",true);return;}
        bookmark();follow=needsFit=false;here=null;
        cave.level=plan().view().level(at.getY());cave.center(at.getX()+.5,at.getZ()+.5);
        cave.scale=Math.max(8,cave.scale);
    }
    void tell(String message,boolean bad){notice=message;noticeEnd=age+(bad?95:58);error=bad;}
    void request(String op,CompoundTag t){
        if(waiting)return;
        if(op.equals("print")){
            try{
                var bytes=new java.io.ByteArrayOutputStream();
                t.write(new java.io.DataOutputStream(bytes));
                if(bytes.size()>30500){tell("Не помещается на лист. Выбери меньше записей",true);return;}
            }catch(java.io.IOException err){tell("Не удалось подготовить лист",true);return;}
        }
        preparing=op.equals("print");reviewing=op.equals("merge");
        client.send(op,t);ticket=client.seq;waiting=true;timeout=age+110;
    }
    void request(String op){request(op,new CompoundTag());}
    void response(String op,CompoundTag t){
        if(op.equals("focus")||op.equals("index")||op.equals("plan"))return;
        if(op.equals("ready")&&(!preparing||pane!=Pane.CUT||client.proof==null||client.preview!=t.getLong("nonce")))return;
        if(op.equals("summary")&&(!reviewing||pane!=Pane.DEST||ticket!=t.getLong("request")))return;
        if(op.equals("ready")||op.equals("summary")||op.equals("error"))preparing=reviewing=false;
        waiting=false;
        switch(op){
            case "error" -> {
                if(localRequest!=0)mapTab();
                burnHeld=burning=false;burnStart=-1;tell(t.getString("text"),true);
            }
            case "ok" -> tell(t.getString("text"),false);
            case "pinned" -> {notes.pin(id(t,"id"),false);tell("Метка сохранена",false);}
            case "inscribed" -> {map();tell("Отметка в пути",false);}
            case "routed" -> {notes.route(id(t,"id"));tell("Путь записан",false);}
            case "saved" -> {notes.plan(id(t,"id"));tell("Оттиск в журнале",false);}
            case "noted" -> {pane(Pane.PLAN);tell(t.getString("text"),false);}
            case "erased" -> {if(t.getString("kind").equals("plan")){below=false;planId=NONE;}map();tell(t.getString("text"),false);}
            case "ready" -> {proof=true;pane(Pane.PROOF);desk.initView();land.fitPaper(page());}
            case "summary" -> {client.preview=t.getLong("nonce");desk.summary=t;pane(Pane.REVIEW);}
            case "printed","merged" -> {desk.reset();below=false;map();self();tell(t.getString("text"),false);}
            case "burn" -> {if(burnHeld){burning=true;burnStart=age;finishSent=false;}}
            case "hold" -> finishSent=false;
        }
    }
    void tickBurn(){
        if(!burning||!burnHeld)return;
        if((age-burnStart)%4==0)client.send("holding");
        if(age-burnStart>=50&&!finishSent){client.send("finish");finishSent=true;}
    }
    void releaseFire(){
        if(burnHeld||burning)client.send("letgo");
        burning=burnHeld=false;burnStart=-1;
    }
    @Override public void tick(){
        if(!client.valid()){minecraft.setScreen(null);return;}
        age++;tickBurn();
        if(localRequest!=0&&age>localRequest){mapTab();tell("Нет ответа на запрос плана. Попробуй ещё раз",true);}
        if(tool==Tool.TRACE&&(!below||!isLive()||client.steps.size()<2&&client.faded.size()<2||!manual&&!client.automatic)){
            trace.reset();tool=Tool.READ;layout();needsFit=below;
        }
        if(waiting&&age>timeout){if(preparing||reviewing){preparing=reviewing=false;client.send("cancel");client.proof=null;client.preview=0;}waiting=false;tell("Нет ответа. Открой книгу ещё раз",true);}
        if(!manual&&!readOnly()&&pane==Pane.MAP&&tool==Tool.READ&&below!=client.automatic){
            below=client.automatic;planId=NONE;needsFit=below;follow=true;self();
        }
        if(needsFit&&below&&plan()!=null&&!plan().cells.isEmpty()){
            var floors=floors();int current=readerLevel();
            cave.fitSurvey(plan(),floors.contains(current)?current:floors.getFirst());
            if(isLive()&&recording()&&floors.contains(current)&&pane==Pane.MAP){
                var p=minecraft.player;
                double close=Math.clamp(Math.floor((cave.h-35)/25.0),6,15);
                cave.scale=client.chosenScale.getOrDefault(plan().id,Math.max(close,cave.scale));
                // Frame actual nearby rooms. Keep the reader in the central third,
                // even at the end of a very long stair or at the gate of a large court.
                double dx=cave.w*.15/cave.scale,dz=cave.h*.17/cave.scale;
                cave.center(Math.clamp(cave.cx,p.getX()-dx,p.getX()+dx),Math.clamp(cave.cz,p.getZ()-dz,p.getZ()+dz));
            }
            needsFit=false;
        }
        if(below&&isLive()&&recording()&&follow&&pane==Pane.MAP&&plan()!=null&&!needsFit&&dragged<0){
            var p=minecraft.player;
            int level=readerLevel();
            if(cave.level!=level&&plan().cells.containsKey(readerBand()))cave.level=level;
            int u=cave.sx(p.getX()),v=cave.sy(p.getZ());
            int rim=floors().size()>1?Math.clamp(cave.h/6,20,36):15;
            if(u<cave.x+19||u>cave.x+cave.w-19||v<cave.y+rim||v>cave.y+cave.h-rim)cave.center(p.getX(),p.getZ());
        }
        bookmark();
    }
    @Override public void removed(){
        bookmark();
        if(below&&isLive()&&minecraft.player!=null)client.lastReadAt=minecraft.player.blockPosition();
        land.terrain.close();releaseFire();client.close();
    }
    @Override public void onClose(){
        if(notes.choosing()){notes.closeChoice();return;}
        if(tool!=Tool.READ){
            if(tool==Tool.PROFILE){section.reset();tool=Tool.READ;noticeEnd=0;return;}
            if(tool==Tool.TRACE){trace.reset();tool=Tool.READ;noticeEnd=0;layout();return;}
            if(tool==Tool.AREA)desk.area=null;
            if(tool==Tool.ROUTE){notes.endPath();return;}
            tool=Tool.READ;if(pane==Pane.MAP)map();return;
        }
        if(pane==Pane.MAP||client.sheet&&pane==Pane.PROOF){minecraft.setScreen(null);return;}
        switch(pane){
            case PROOF -> desk.back();
            case COURSE -> walk.back();
            case ROUTE -> {if(readOnly())pane(Pane.PROOF);else pane(Pane.ROUTES);}
            case PLANS,ROUTES -> {if(readOnly())pane(Pane.PROOF);else pane(Pane.JOURNAL);}
            case PIN -> {
                if(pinSource==Pane.JOURNAL||pinSource==Pane.GROUP){
                    pinId=NONE;pane(pinSource);scroll=pinScroll;
                }else map();
            }
            case REVIEW -> {client.send("cancel");pane(Pane.DEST);}
            case DEST -> {client.send("cancel");pane(client.sheet?Pane.PROOF:Pane.COPIES);}
            case NOTE -> pane(Pane.PLAN);
            case PATH -> {if(notes.forging)desk.returnDraft();else pane(Pane.ROUTES);}
            case ERASE,BURN -> pane(prior);
            case WRITE -> {if(notes.forging)desk.returnDraft();else map();}
            case OBSERVATIONS,HIDE -> pane(Pane.CUT);
            case CUT -> pane(Pane.COPIES);
            case PLAN -> {bookmark();below=false;planId=NONE;map();}
            default -> map();
        }
    }
    boolean over(int a,int b,int u,int v){
        return (!inPanel||my>=firstLine&&my<top+body-2)&&mx>=a&&mx<a+u&&my>=b&&my<b+v;
    }
    void hit(String id,int a,int b,int width,int height,String help,Runnable click){
        if(inPanel){
            int end=Math.min(b+height,top+body-2);
            b=Math.max(b,firstLine);height=end-b;
            if(height<=0)return;
        }
        boolean hot=over(a,b,width,height);
        if(hot){hovered=id;if(!help.isEmpty())tip=help;}
        if(focusIndex==hits.size())outline(g,a-1,b-1,width+2,height+2,GOLD);
        hits.add(new Hit(id,a,b,width,height,help,click));
    }
    void button(String id,String label,int sym,int a,int b,int width,int height,int style,String hint,Runnable click){
        boolean full=Lettering.control(this,id,label,sym,a,b,width,height,style,click!=null);
        hit(id,a,b,width,height,full?hint:label+(hint.isEmpty()?"":" · "+hint),click);
    }
    void panel(String title,int sym){
        Lettering.slip(this,title,sym);
        button("back","",pane==Pane.PROOF&&client.sheet?15:22,px+pw-27,py+1,17,15,0,"Назад · Esc",this::onClose);
        g.enableScissor(px+4,py+22,px+pw-4,top+body-2);
        inPanel=true;firstLine=py+22;longest=1;count=0;iy=py+24-scroll;
    }
    void endPanel(){
        inPanel=false;
        if(getFocused() instanceof EditBox box&&!activeFields.contains(box))setFocused(null);
        for(var box:fields.values())if(!activeFields.contains(box))box.visible=false;
        int limit=top+body-3;
        maxScroll=Math.max(0,iy+scroll-limit+2);
        Lettering.end(this,limit);
        scroll=aligned(Math.min(scroll,maxScroll));
        g.disableScissor();
        if(maxScroll>0)index(limit);
    }
    // The coloured fore-edge marker doubles as a draggable index for long notebooks.
    private int grip=-1;
    private int trackHeight(){return top+body-3-py-22;}
    private int thumbHeight(){
        int span=trackHeight();
        return Math.max(13,span*span/(span+maxScroll));
    }
    private int thumbTop(){return py+22+(trackHeight()-thumbHeight())*scroll/Math.max(1,maxScroll);}
    private boolean atIndex(double a,double b){
        return pw>0&&maxScroll>0&&a>=px+pw-11&&a<px+pw-2&&b>=py+22&&b<top+body-2;
    }
    private void indexPosition(double b){
        int space=Math.max(1,trackHeight()-thumbHeight());
        scroll=aligned((int)Math.clamp(Math.round((b-grip-py-22)*maxScroll/space),0,maxScroll));
    }
    private void index(int limit){
        int a=thumbTop(),n=thumbHeight(),x=px+pw-7;
        boolean hot=grip>=0||atIndex(mx,my);
        g.fill(x,py+22,x+1,limit,0xffa7906a);
        g.fill(x+1,py+22,x+2,limit,0x71fff2c7);
        g.fill(x-2,a,x+3,a+n-2,Lettering.ink(this));
        g.fill(x-2,a+n-2,x,a+n,Lettering.ink(this));g.fill(x+1,a+n-2,x+3,a+n,Lettering.ink(this));
        int shade=hot?WHITE:GOLD;
        for(int i=0;i<3;i++)g.fill(x-1,a+3+i*2,x+2,a+4+i*2,shade);
        if(hot&&grip<0)tip="Перетяни закладку, чтобы листать";
        if(scroll<maxScroll)g.fillGradient(px+7,limit-7,px+pw-10,limit,0x00eddbb6,0xbbeddbb6);
    }
    int left(){return px+10;}

    // The lines above a long list stay on the leaf. The edge ribbon moves
    // through the entries below, without scrolling search or consent away.
    private int firstLine,longest;
    void listPanel(String title,int sym){
        panel(title,sym);
        iy+=scroll;
    }
    void beginList(){
        firstLine=iy;longest=1;iy-=scroll;
        g.disableScissor();
        g.enableScissor(px+4,firstLine,px+pw-4,top+body-2);
    }
    private int span(){return top+body-2-firstLine;}
    private int pageStride(){return Math.max(12,span()-Math.max(20,longest));}
    boolean fitsLine(int y,int n){return y>=firstLine&&y+n<=top+body-2;}
    boolean lineVisible(int n){
        longest=Math.max(longest,n);
        return fitsLine(iy,n);
    }
    // Each entry is one stop. A large typeface can leave room for only one
    // five-line title. A fixed pixel stride could then land between two records.
    private int[] starts=new int[32];
    private int count;
    private void stopAt(int offset){
        if(count==starts.length)starts=java.util.Arrays.copyOf(starts,2*count);
        starts[count++]=offset;
    }
    private int atOrBefore(int value){
        int i=java.util.Arrays.binarySearch(starts,0,count,value);
        return i>=0?i:-i-2;
    }
    private int aligned(int value){
        if(count==0||value<=starts[0]||value>=maxScroll)return value;
        int i=atOrBefore(value),a=starts[i],b=i+1<count?Math.min(maxScroll,starts[i+1]):maxScroll;
        return value-a<=b-value?a:b;
    }
    private void turn(int dir,boolean page){
        focusIndex=-1;
        if(count==0||scroll<starts[0]||scroll==starts[0]&&dir<0){
            int by=page?pageStride():Math.min(29,pageStride());
            scroll=Math.clamp(scroll+dir*by,0,count==0?maxScroll:Math.min(maxScroll,starts[0]));
            return;
        }
        int reach=span()-11;
        if(dir>0){
            int i=atOrBefore(scroll)+1;
            if(page)while(i+1<count&&starts[i+1]<=scroll+reach&&starts[i+1]<=maxScroll)i++;
            scroll=i<count?Math.min(starts[i],maxScroll):maxScroll;
        }else{
            int i=atOrBefore(scroll-1);
            int edge=i+1<count?starts[i+1]:scroll;
            if(page)while(i>0&&starts[i-1]>=edge-reach)i--;
            scroll=i<0?0:starts[i];
        }
    }
    boolean recordVisible(int n){
        int offset=iy+scroll-firstLine;
        stopAt(offset<=2?0:offset);
        if(n>span()-12)for(int y=11;y<n-11;y+=11)stopAt(offset+y);
        // A very tall note still needs a way to travel through a narrow window.
        // Partial notes are drawn one complete line at a time.
        if(n<=span()-12)return lineVisible(n);
        longest=Math.max(longest,Math.min(45,span()-12));
        return iy+n-5>firstLine+9&&iy+14<top+body-2;
    }
    void line(String s,int ink){
        if(lineVisible(11)){
            text(g,font,fit(font,s,inner),left(),iy,ink);
            if(font.width(s)>inner&&over(left(),iy,inner,11))tip=s;
        }
        iy+=12;
    }
    void paragraph(String s,int ink){
        var rows=font.split(Component.literal(s),inner);
        for(var row:rows){if(lineVisible(10))g.drawString(font,row,left(),iy,ink,false);iy+=11;}
        iy+=3;
    }
    void rule(){iy+=3;g.fill(left(),iy,left()+inner,iy+1,0x998e805d);iy+=6;}
    void row(String id,String label,int sym,int style,String hint,Runnable act){
        if(lineVisible(17))button(id,label,sym,left(),iy,inner,17,style,hint,act);iy+=20;
    }
    void checkBox(int x,int y,boolean on,boolean partial){
        // An ink check, a short stroke for partial disclosure, or an untouched square.
        int stroke=on||partial?TEAL:0xff9a8056;
        g.fill(x+1,y+1,x+10,y+10,0x80fff0c4);
        g.fill(x,y+1,x+1,y+11,stroke);g.fill(x+10,y+1,x+11,y+10,stroke);
        g.fill(x+1,y,x+10,y+1,stroke);g.fill(x+1,y+10,x+11,y+11,stroke);
        if(on){
            for(int i=0;i<4;i++)g.fill(x+2+i,y+4+i,x+4+i,y+6+i,TEAL);
            for(int i=0;i<7;i++)g.fill(x+5+i,y+7-i,x+7+i,y+9-i,TEAL);
        }else if(partial)g.fill(x+2,y+4,x+9,y+7,TEAL);
    }
    void option(String id,String label,boolean on,String hint,Runnable act){
        option(id,label,on,false,hint,act);
    }
    void option(String id,String label,boolean on,boolean partial,String hint,Runnable act){
        if(lineVisible(15)){
            boolean hot=over(left(),iy,inner,15);
            if(hot)cut(g,left(),iy,inner,15,0x53be9245);
            checkBox(left()+2,iy+2,on,partial);
            text(g,font,fit(font,label,inner-18),left()+17,iy+4,on||partial?TEAL:INK);
            hit(id,left(),iy,inner,15,hint,act);
        }iy+=16;
    }
    void duo(String id1,String s1,Runnable a1,String id2,String s2,Runnable a2){
        if(lineVisible(16)){
            int a=(inner-4)/2;
            button(id1,s1,-1,left(),iy,a,16,0,"",a1);button(id2,s2,-1,left()+a+4,iy,inner-a-4,16,0,"",a2);
        }iy+=19;
    }
    void search(String key,String hint,String value,java.util.function.Consumer<String> edit){
        int width=inner,y=iy;
        boolean clear=!value.isEmpty();
        if(clear)inner-=20;
        try{field(key,hint,value,80,false,edit);}
        finally{inner=width;}
        if(clear&&fitsLine(y,17)){
            button("clear"+key,"",15,left()+width-17,y,17,17,0,"Очистить поиск",()->{
                var box=fields.get(key);
                box.setValue("");setFocused(box);
            });
        }
    }
    void field(String key,String hint,String value,int max,boolean focus,java.util.function.Consumer<String> edit){
        var box=fields.get(key);
        if(box==null){
            box=new EditBox(font,0,0,inner-8,12,Component.literal(hint));
            box.setMaxLength(max);box.setTextColor(INK);box.setTextColorUneditable(MUTED);
            box.setBordered(false);box.setTextShadow(false);box.setValue(value);box.moveCursorToStart(false);
            box.setHint(Component.literal(hint).withStyle(s->s.withColor(0x756851)));
            box.setResponder(edit);fields.put(key,box);addWidget(box);
            if(focus){setFocused(box);box.moveCursorToEnd(false);}
        }
        box.setX(left()+4);box.setY(iy+5);box.setWidth(inner-8);
        box.visible=lineVisible(17);
        if(box.visible){
            activeFields.add(box);
            g.fillGradient(left(),iy,left()+inner,iy+17,0x14fffae7,0x91fff2cc);
            int color=box.isFocused()?Lettering.ink(this):RULE;
            g.fill(left(),iy+14,left()+1,iy+17,color);
            g.fill(left()+inner-1,iy+14,left()+inner,iy+17,color);
            g.fill(left(),iy+16,left()+inner,iy+17,color);
            box.render(g,mx,my,0);
            if(over(left(),iy,inner,17)&&font.width(box.getValue())>inner-9&&!box.isFocused())tip=box.getValue();
        }
        iy+=20;
    }
    void tabs(){
        int a=x+3,b=y-18;
        int[] widths={61,62,69,55,61};
        boolean simple=w<420;
        for(int i=0;i<5;i++){
            int idx=i;
            if(i==1||i==3||readOnly()&&i==4)continue;
            String name=TABS[i];int size=simple?Math.min(68,(w-60)/3):widths[i]+8;
            boolean active=switch(i){
                case 0 -> pane==Pane.MAP||pane==Pane.PROOF||pane==Pane.NOTE||pane==Pane.STAMP;
                case 2 -> pane==Pane.JOURNAL||pane==Pane.GROUP||pane==Pane.PIN||pane==Pane.WRITE||pane==Pane.ROUTES||
                    pane==Pane.PATH||pane==Pane.ROUTE||pane==Pane.PLANS||pane==Pane.PLAN||pane==Pane.COURSE;
                default -> pane==Pane.COPIES||pane==Pane.CUT||pane==Pane.HIDE||pane==Pane.OBSERVATIONS||pane==Pane.DEST||pane==Pane.REVIEW;
            };
            boolean hot=over(a,b,size,21);int y1=b+(active?0:hot?1:3);
            BookArt.tab(g,i,a,y1,size-1,active,hot,simple);
            int ink=active?BookArt.DYE[i]:WHITE;
            if(simple)center(g,font,name,a+size/2,y1+7,ink);
            else{icon(g,SYMBOL[i],a+7,y1+5,active?WHITE:0xffffd78b);text(g,font,name,a+21,y1+6,ink);}
            Runnable action=switch(idx){
                case 0 -> readOnly()?this::mapTab:this::auto;
                case 1 -> this::caveTab;
                case 2 -> ()->{notes.filter=-1;notes.search="";pane(Pane.JOURNAL);};
                case 3 -> ()->pane(Pane.ROUTES);
                default -> desk::open;
            };
            hit("tab"+idx,a,b,size,21,idx==2?"Места, пути и планы · I":idx==4?"Печать и архив":"К своему месту",action);
            a+=size+2;
        }
        int end=x+w-3;
        button("exit","",15,end-17,b+1,17,16,1,"Закрыть книгу",()->minecraft.setScreen(null));
        int available=end-21-a;
        if(available>=14){
            String name=proof?"Оттиск":client.name;
            int n=available<72?Math.min(19,available):Math.min(available,Math.clamp(font.width(name)+38,99,178));
            int bx=end-21-n;
            if(bx-a>28){
                g.fill(a+7,b+14,bx-7,b+15,0xffac9060);
                circle(g,(a+bx)/2,b+14,3,0xff5d2f1e);circle(g,(a+bx)/2,b+14,1,GOLD);
            }
            button("book",available<72?"":name,6,bx,b+1,n,16,1,proof?"Предпросмотр":client.sheet?"Сведения о листе":client.archive?"Архив · оформление и хранение":"Активная книга · оформление и хранение",()->pane(Pane.BOOK));
        }
    }
    /** Place a complete caption or leave an uncluttered symbol with a full hover label. */
    void label(Pin pin,Chart c,int a,int b,boolean selected){
        var rows=font.split(Component.literal(pin.title()),Math.min(168,c.w-30));
        if(rows.isEmpty()||rows.size()>(selected?3:2))return;
        int len=0;for(var line:rows)len=Math.max(len,font.width(line));
        len+=7;int ht=rows.size()*10+3;
        var p=minecraft.player;
        int playerX=c.sx(p.getX()),playerY=c.sy(p.getZ());
        for(int side=0;side<4;side++){
            int gap=!proof&&pin.id().equals(client.guide)?19:12;
            int u=side==0?a+gap:side==1?a-len-gap:a-len/2;
            int v=side==2?b-gap-ht:side==3?b+gap:b-ht/2;
            if(u<=c.x||v<=c.y||v+ht>=c.y+c.h||u+len>=c.x+c.w)continue;
            if(v<c.y+52&&u<c.x+40||v<c.y+106&&u+len>c.x+c.w-28)continue;
            if(!proof&&playerX>=u-13&&playerX<=u+len+13&&playerY>=v-13&&playerY<=v+ht+13)continue;
            boolean ok=true;
            for(var r:labels)if(u<r[2]+1&&u+len>r[0]-1&&v<r[3]+1&&v+ht>r[1]-1){ok=false;break;}
            if(!ok)continue;
            for(var other:page().pins.values()){
                int sx=c.sx(other.x()+.5),sy=c.sy(other.z()+.5);
                if(sx>u-10&&sx<u+len+10&&sy>v-10&&sy<v+ht+10){ok=false;break;}
            }
            if(!ok)continue;
            labels.add(new int[]{u,v,u+len,v+ht});
            cut(g,u,v,len,ht,selected?DARK:0xe9f9e9c7);
            int y=v+3;
            for(var line:rows){g.drawString(font,line,u+4,y,selected?WHITE:INK,false);y+=10;}
            break;
        }
    }
    /** Paper stack and multiplication sign distinguish a count from a red numbered step. */
    private void bundle(int a,int b,int size){
        String count=size<10?"×"+size:size>99?"99+":String.valueOf(size);
        int width=Math.max(15,font.width(count)+3);
        int u=a-width/2;
        cut(g,u+2,b-9,width,14,DARK);
        cut(g,u+2,b-8,width-1,12,WHITE);
        cut(g,u,b-7,width,14,DARK);
        cut(g,u,b-6,width,14,WHITE);
        cut(g,u+1,b-5,width-2,12,TEAL);
        center(g,font,count,a+1,b-3,WHITE);
    }
    Route visiblePath(){
        if(pane==Pane.COURSE)return null;
        if(tool==Tool.ROUTE||tool==Tool.MOVE_STOP||pane==Pane.PATH)return null;
        var page=page();
        if(pane==Pane.ROUTE&&page.routes.containsKey(routeId))return page.routes.get(routeId);
        if(readOnly()&&page.routes.size()==1)return page.routes.values().iterator().next();
        return proof?null:client.path();
    }
    private Stop blankBearing(){
        if(below||!readOnly()||!page().land.isEmpty()||page().bounds!=null)return null;
        var path=visiblePath();
        if(path!=null&&!path.exact()&&path.points().size()==1&&page().pins.isEmpty())return path.visible();
        if(path==null&&page().pins.size()==1){
            var p=page().pins.values().iterator().next();return new Stop(p.x(),p.z(),p.title());
        }
        return null;
    }
    private void signs(){
        var c=land;var marks=page().pins.values();
        labels.clear();symbols.clear();
        // Draw the selection under the ink, keeping its four corner handles clear of captions.
        var box=desk.area;
        if(box!=null&&(pane==Pane.CUT||pane==Pane.OBSERVATIONS||tool==Tool.AREA)){
            c.box(g,box,!box.valid());
            for(int x:new int[]{box.x(),box.x()+box.w()})for(int z:new int[]{box.z(),box.z()+box.h()}){
                int u=c.sx(x*16),v=c.sy(z*16);
                labels.add(new int[]{u-4,v-4,u+4,v+4});
            }
        }
        var path=visiblePath();var pole=blankBearing();
        if(pole!=null)Bearing.compass(g,c,pole,path!=null&&path.sealed(),labels);
        var goal=proof||pane==Pane.COURSE||client.following()!=null?null:client.goal();
        boolean sealed=path!=null&&path.sealed();
        boolean drafting=tool==Tool.ROUTE||tool==Tool.MOVE_STOP||pane==Pane.PATH;
        boolean numbered=drafting||readOnly()||pane==Pane.ROUTE;
        var stops=drafting?notes.stops:path==null||sealed||path.exact()?List.<Stop>of():path.points();
        c.legs(g,stops,true);
        for(var stop:stops){
            int u=c.sx(stop.x()+.5),v=c.sy(stop.z()+.5);
            labels.add(new int[]{u-12,v-12,u+12,v+17});
        }
        if(goal!=null){
            c.course(g,goal);
            int u=c.sx(goal.x()+.5),v=c.sy(goal.z()+.5);
            labels.add(new int[]{u-16,v-16,u+16,v+16});
        }
        boolean writing=pane==Pane.WRITE||tool==Tool.MOVE_COPY||tool==Tool.MOVE_PIN;
        var sorted=new ArrayList<>(marks);
        if(writing)sorted.removeIf(m->m.id().equals(pinId));
        if(pane==Pane.JOURNAL)sorted.removeIf(m->!notes.matches(m));
        sorted.sort(Comparator.comparingInt(m->m.id().equals(pinId)?0:!proof&&m.id().equals(client.guide)?1:m.star()?2:3));
        symbols.group(this,sorted);
        symbols.place(this,stops,numbered,writing);
        for(var spot:spots){
            int a=spot.x,b=spot.y;
            var pin=spot.members.getFirst();
            boolean hot=spot.distance(mx,my)<10,selected=pin.id().equals(pinId)||!proof&&pin.id().equals(client.guide);
            if(hot||selected)circle(g,a,b,10,GOLD);
            int size=spot.members.size();
            if(size>1&&!selected){
                bundle(a,b,size);
                if(hot)tip="Рядом меток · "+size+". Нажми для выбора";
            }else{
                circle(g,a,b,8,pin.star()?GOLD:WHITE);circle(g,a,b,7,TYPES[pin.kind()]);
                icon(g,pin.kind(),a-4,b-4,WHITE);
                if(hot)tip=KINDS[pin.kind()]+" · "+pin.title()+(size>1?" · ещё "+(size-1)+" рядом":"");
                else if(selected||pin.star()&&land.scale>=.5||!symbols.crowded&&(land.scale>=1.15||pane==Pane.JOURNAL&&!notes.search.isBlank()))
                    label(pin,c,a,b,selected);
            }
        }
        c.waypoints(g,symbols.way,true,numbered);
        if(symbols.draft!=null){
            int a=symbols.draft.x,b=symbols.draft.y;
            circle(g,a,b,10,GOLD);circle(g,a,b,8,TYPES[notes.kind]);icon(g,notes.kind,a-4,b-4,WHITE);
        }
        if(sealed&&!path.exact())Bearing.seal(g,c,path,path.id().equals(client.guide));
        if(path!=null&&!path.exact())for(int i=0;i<path.points().size();i++){
            var stop=path.points().get(i);
            int u=c.sx(stop.x()+.5),v=c.sy(stop.z()+.5);
            if(c.contains(u,v)&&(sealed?over(u-10,v-10,21,21):symbols.way.get(i).distance(mx,my)<10))
                tip=(sealed?"Печать "+(path.stage()+1)+" · ":"")+stop.title();
        }
        if(goal!=null){
            boolean symbol=page().pins.containsKey(client.guide)||!stops.isEmpty()&&stops.contains(goal);
            c.goal(g,goal,sealed&&path.id().equals(client.guide),symbol);
        }
        if(!proof&&!client.away){
            if(!client.sheet)c.offscreen(g,goal);
            c.self(g);
        }
    }
    void chip(String s,int mid,int ty,int col){
        if(chart().w<54)return;
        String t=fit(font,s,chart().w-28);
        int n=font.width(t)+12;
        BookArt.plate(g,mid-n/2,ty,n,15,col);center(g,font,t,mid,ty+4,WHITE);
    }
    private void toggleOverview(){
        var s=plan();if(s==null)return;
        follow=false;needsFit=false;overview=!overview;
        if(overview)GuideInk.fitPlan(cave,s);
        else{cave.scale=client.chosenScale.getOrDefault(s.id,Math.clamp((cave.h-35)/25.0,6,15));self();}
    }
    private void planRibbons(int left,int y){
        int room=chart().w-14;
        boolean guide=!client.guide.equals(NONE),walked=walk.ready();
        boolean home=below||hasDraft()&&recording();
        boolean tiny=room<350;
        String first=below?"Карта мира":hasDraft()&&recording()?"План":"Вблизи";
        int a=tiny?Math.min(76,room/4):font.width(first)+28;
        button("view",first,below?7:8,left,y,a,17,0,below?"Окрестности и постройки":LOCAL_HINT,
            below?this::mapTab:home||client.archive?this::caveTab:this::localPlan);
        left+=a+4;room-=a+4;
        if(below&&plan()!=null&&chart().w>=482){
            String label=overview?"К себе":"Весь план";
            int n=font.width(label)+26;
            button("whole",label,8,left,y,n,17,overview?1:0,"Комплекс и соседние ярусы",this::toggleOverview);
            left+=n+4;room-=n+4;
        }
        if(guide||walked&&home){
            String label=guide?"Ведение":"К входу";
            int b=tiny?Math.min(room/3,65):font.width(label)+26;
            button("trail",label,guide?10:FLAG,left,y,b,17,guide?1:0,guide?"Открыть путь":"Вести назад по известным проходам",()->{
                if(!guide)walk.goBack(-1);
                else if(page().routes.containsKey(client.guide))notes.route(client.guide);
                else if(page().pins.containsKey(client.guide))notes.pin(client.guide,true);
                else self();
            });
            left+=b+4;room-=b+4;
        }
        if(walked){
            int b=Math.min(room-26,font.width("Сохранить путь")+26);
            button("saveWalk","Сохранить путь",10,left,y,b,17,0,"Сделать путеводитель по пройденному следу",walk::begin);
            left+=b+4;room-=b+4;
        }
        if(!client.archive&&page().journal.size()>0){
            boolean fits=room>=font.width("Знак здесь")+24;
            button("stamp",fits?"Знак здесь":"",9,left,y,fits?font.width("Знак здесь")+24:19,17,0,"Добавить пояснение к этому шагу",walk::stamp);
        }
    }
    private void zoomChart(int dir,double x,double y){
        var c=chart();c.zoom(dir,x,y);follow=false;
        if(readOnly()||overview||pane!=Pane.MAP)return;
        if(below&&plan()!=null)client.chosenScale.put(plan().id,c.scale);
        else if(!below)client.atlasScale=c.scale;
    }
    void tools(){
        var c=chart();int a=c.x+7,b=c.y+7;
        int right=c.x+c.w-23;
        var pole=blankBearing();
        if(c.w>=202&&(pole==null||!c.contains(c.sx(pole.x()+.5),c.sy(pole.z()+.5))||c.h<130)){
            Chart.compass(g,a+13,b+22);
        }
        button("plus","",13,right,b,17,17,0,"Приблизить",()->zoomChart(1,c.x+c.w/2,c.y+c.h/2));
        button("minus","",14,right,b+19,17,17,0,"Отдалить",()->zoomChart(-1,c.x+c.w/2,c.y+c.h/2));
        button("home","",12,right,b+39,17,17,1,readOnly()?"Весь лист":"К себе",this::self);
        if(!below&&!readOnly()&&pane==Pane.MAP&&(tool==Tool.READ||tool==Tool.PROFILE)){
            if(tool==Tool.READ)planRibbons(a,c.y+body-23);
            button("mark","",18,right,b+61,17,17,0,"Поставить метку здесь или ПКМ на карте",
                ()->notes.newPin(minecraft.player.getBlockX(),minecraft.player.getBlockZ()));
            boolean on=tool==Tool.PROFILE;
            button("profile","",24,right,b+80,17,17,on?1:0,on?"Закрыть разрез":layer().heights.size()>0?
                "Разрез · выбери две точки."+(MapPigments.enabled()&&MapRelief.enabled()?" Штрихи на линиях высоты показывают спуск.":""):"В книге ещё нет высот",
                layer().heights.size()==0?null:()->{section.reset();tool=on?Tool.READ:Tool.PROFILE;noticeEnd=0;});
        }
        if(below){
            var s=plan();int current=readerLevel();
            if(s==null||s.cells.isEmpty()){
                chip(localRequest!=0?"Осматриваюсь…":client.archive?"Включи разведку в книге":"Встань на твёрдый пол",c.x+c.w/2,c.y+c.h/2-9,BLUE);
            }else{
                var fs=floors();int i=fs.indexOf(c.level);
                if(!overview&&fs.size()>1&&c.w>=140){
                    int fx=c.x+c.w/2-53-(c.w<165?10:0);
                    button("floorDown","",17,fx,b,16,16,0,"Ниже",i>0?()->level(-1):null);
                    String floorName=overview?"Все ярусы":"Ярус "+(i+1)+" / "+fs.size();
                    chipInner(floorName,fx+53,b,70,DARK);
                    button("floorUp","",16,fx+90,b,16,16,0,"Выше",i+1<fs.size()?()->level(1):null);
                }
                else if(!overview&&fs.size()>1){
                    int span=c.w-34;
                    button("floorDown","",17,a,b,16,16,0,"Ниже",i>0?()->level(-1):null);
                    chipInner((i+1)+"/"+fs.size(),a+span/2,b,span-34,DARK);
                    button("floorUp","",16,a+span-16,b,16,16,0,"Выше",i+1<fs.size()?()->level(1):null);
                }
                String status="";
                if(!overview&&!proof&&!client.away){
                    if(c.level!=current){
                        int actual=fs.indexOf(current);
                        status=actual<0?(c.level>current?"Ты ниже":"Ты выше"):"Ты на "+(actual+1)+"-м";
                    }else if(!client.sheet&&!s.cells.containsKey(readerBand())&&(!isLive()||!recording()))
                        status="Ты вне плана";
                }
                if(!status.isEmpty()){
                    int mid=c.x+c.w/2-(c.w<170?10:0),side=mid+60+(font.width(status)+12)/2;
                    boolean beside=c.w>=230&&side+(font.width(status)+12)/2<right-3;
                    int cx=beside?side:mid,cy=beside?b:b+21;
                    chip(status,cx,cy,RED);
                    if(!readOnly()&&c.level!=current&&s.cells.containsKey(readerBand())){
                        int w=font.width(status)+12;
                        hit("myFloor",cx-w/2,cy,w,15,"Показать мой ярус",this::self);
                    }
                }
            }
            if(pane==Pane.MAP&&isLive()){
                int v=c.y+body-23;
                if((client.steps.size()>=2||client.faded.size()>=2)&&s!=null&&(c.h>147||c.w>=482)){
                    boolean on=tool==Tool.TRACE;
                    button("traceProfile","",24,right,b+61,17,17,on?1:0,on?"Закрыть профиль следа":"Высота пути · выбери шаг на графике",()->{
                        trace.reset();tool=on?Tool.READ:Tool.TRACE;noticeEnd=0;layout();
                        if(!on)cave.fitSurvey(s,cave.level);
                    });
                }
                if(s!=null&&client.steps.size()>=2&&c.h>=111)
                    button("origin","",FLAG,right,b+80,17,17,0,"Показать начало золотого следа",()->focusFoot(false));
                if(tool==Tool.READ)planRibbons(a,v);
                if(s!=null&&c.w<482)button("whole","",8,right,b+(c.h>147?100:61),17,17,0,"Весь комплекс · все ярусы",this::toggleOverview);
            }
        }
        if(pane==Pane.COURSE)GuideInk.ribbon(this);
        if(tool==Tool.AREA&&desk.area!=null){
            var r=desk.area;chip(r.w()*16+" × "+r.h()*16+" бл."+(r.valid()?"":" · предел 512"),c.x+c.w/2,c.y+c.h-24,r.valid()?TEAL:RED);
        }
    }
    void chipInner(String s,int a,int b,int w,int bg){
        BookArt.plate(g,a-w/2,b,w,16,bg);center(g,font,fit(font,s,w-6),a,b+4,WHITE);
    }
    private String trailHint(){
        if(localRequest!=0)return "Осматриваюсь…";
        if(overview)return "Весь комплекс · нажми на помещение";
        if(!client.caution.isBlank()&&client.back)return client.caution;
        return floors().size()>1?"Стрелки · сменить ярус    Домой · к себе":"Нажми на место для заметки";
    }
    private void footer(){
        int v=y+h-19;
        g.fill(x+5,v,x+w-5,v+1,RULE);
        int start=x+9,end=x+w-8;
        if(!readOnly()&&manual&&pane==Pane.MAP){
            String msg="К себе";int size=font.width(msg)+17;
            button("auto",msg,-1,end-size,v+2,size,15,0,"Показывать своё место",this::auto);end-=size+5;
        }
        var target=proof?null:client.goal();
        if(target!=null&&(pane==Pane.MAP||client.sheet&&pane==Pane.PROOF)){
            int n=w<445?20:52;
            button("stopHere",n==20?"":"Стоп",15,end-n,v+2,n,15,0,"Остановить ведение",()->client.send("stop"));
            end-=n+5;
        }
        if(w>=347){
            chart().ruler(g,start,v+6,INK);
            start+=111;
        }
        String s;
        if(preparing)s="Собираю лист…";
        else if(waiting)s="Жду ответа…";
        else if(noticeEnd>age)s=notice;
        else if(tool==Tool.PROFILE)s=section.hint(this);
        else if(tool==Tool.TRACE)s=!client.faded.isEmpty()?(narrow()?"Серый след · до разрыва":"Серый след · до разрыва     Нажми на шаг, чтобы найти его на плане"):
            narrow()?"Нажми на шаг · конец справа":"Выбери шаг на графике · справа конец следа";
        else if(tool==Tool.AREA)s="Выдели участок мышью · до 512 × 512 бл.";
        else if(notes.choosing())s="Выбери метку для пути · Esc отменит выбор";
        else if(tool==Tool.MOVE_STOP||tool==Tool.MOVE_PIN||tool==Tool.MOVE_COPY)s="Укажи новое место на карте";
        else if(tool==Tool.ROUTE)s="ЛКМ · добавить точку   ПКМ · закончить";
        else if(pane==Pane.DEST||pane==Pane.REVIEW)s="Проверь, в какую книгу попадут записи";
        else if(pane==Pane.BURN||pane==Pane.ERASE)s="Независимые копии сохранятся";
        else if(pane==Pane.HIDE)s="ЛКМ · скрыть   ПКМ · отменить   Колесо · масштаб";
        else if(pane==Pane.OBSERVATIONS)s="На лист попадут только отмеченные записи";
        else if(pane==Pane.COPIES||pane==Pane.CUT)s="Сначала проверь состав копии";
        else if(pane==Pane.COURSE)s=walk.shifting?"Укажи новое место шага":"Выбери шаг на карте или ленте высот";
        else if(proof)s="Получатель увидит только это";
        else if(client.following()!=null&&pane==Pane.MAP)s=GuideInk.hint(client);
        else if(client.sheet&&target!=null)s=notes.range(target.x(),target.z())+" · "+target.title();
        else if(client.sheet)s=client.away?"Открой в исходном измерении":"Картографический лист";
        else if(below&&isLive()&&pane==Pane.MAP)s=trailHint();
        else if(pane==Pane.NOTE)s="Enter · записать    Esc · отменить";
        else if(below)s="Нажми на участок для заметки";
        else if(pane==Pane.ROUTE&&page().routes.containsKey(routeId)){
            var r=page().routes.get(routeId);
            s=r.done()?"Все печати открыты":r.exact()?"Линия повторяет шаги автора":r.sealed()?"Рамка · участок печати 16 × 16":"Пунктир · направление по прямой";
        }
        else if(pane==Pane.WRITE)s="Esc · отменить запись";
        else if(pane==Pane.PATH)s="Проложи путь по карте";
        else if(client.archive)s="Архив · разведка на паузе";
        else if(target!=null)s=notes.range(target.x(),target.z())+" · "+target.title();
        else if(client.remaining>0)s="Читаю карту…";
        else if(maxScroll>0&&pane!=Pane.MAP)s="Листай колесом или тяни закладку";
        else if(pane!=Pane.MAP)s="Esc · назад к карте";
        else if(hasDraft())s="Нажми на постройку, чтобы открыть план";
        else if(page().pins.isEmpty())s="ПКМ · поставить первую метку";
        else s="ПКМ · метка   Колесо · масштаб";
        if(end>start+8){
            text(g,font,fit(font,s,end-start),start,v+6,noticeEnd>age&&error?RED:TEAL);
            if(font.width(s)>end-start&&over(start,v,end-start,16))tip=s;
        }
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta){
        if(!client.valid())return;
        this.g=graphics;mx=mouseX;my=mouseY;hits.clear();activeFields.clear();symbols.clear();tip="";hovered="";
        layout();var c=chart();
        g.fillGradient(0,0,width,height,0xb9112329,0xac0d141a);
        BookArt.binding(g,x,y,w,h);
        paper(g,x,y,w,h,false);
        g.enableScissor(c.x,c.y,c.x+c.w,c.y+c.h);
        if(below){
            paper(g,c.x,c.y,c.w,body,true);
            if(tool==Tool.TRACE){
                g.disableScissor();
                paper(g,c.x,c.y+c.h,c.w,body-c.h,true);
                g.enableScissor(c.x,c.y,c.x+c.w,c.y+c.h);
            }
            if(overview)GuideInk.overview(this);else Blueprint.draw(g,c,plan(),client,isLive(),here);
            GuideInk.draw(this);
            crossings.layout(c,plan(),floors(),isLive()?client:null);
            var next=crossings.hit(mx,my,isLive());
            if(!overview)crossings.draw(g,next);
            if(!overview&&plan()!=null&&c.contains(mx,my)&&(tool==Tool.READ||tool==Tool.TRACE)){
                if(next!=null)tip=next.hint();
                else if(c.scale>=5){
                    var pos=plan().view().source(new BlockPos(c.blockX(mx),c.level,c.blockZ(my)));
                    int bits=plan().cells.getOrDefault(pos,0);
                    var ink=plan().notes.get(pos);
                    if(ink!=null)tip=ink.seen().isBlank()?"Открыть запись":ink.seen();
                    else if((plan().features.getOrDefault(pos,(byte)0)&15)!=0)tip="Дверь или ворота";
                    else if((Byte.toUnsignedInt(plan().features.getOrDefault(pos,(byte)0))>>4)>=1
                        &&(Byte.toUnsignedInt(plan().features.getOrDefault(pos,(byte)0))>>4)<=4)
                        tip="Лестница · вверх на "+new String[]{"север","восток","юг","запад"}[(Byte.toUnsignedInt(plan().features.get(pos))>>4)-1];
                    else if((bits&Survey.DROP)!=0)tip="Обрыв · глубина неизвестна";
                    else if((bits&Survey.LAVA)!=0)tip="Лава";
                    else if((bits&Survey.WATER)!=0)tip="Вода";
                    else if((bits&Survey.STEP)!=0)tip="Уступ · неровный пол";
                }
            }
            if(!overview&&isLive()&&client.following()==null&&client.cut)crossings.endpoints(this);
            if(!proof&&!client.away&&(overview||readerLevel()==c.level)){
                if(isLive()&&client.next()!=null)Blueprint.bearing(g,c,client);
                if(!client.sheet&&plan()!=null&&plan().cells.containsKey(readerBand()))
                    c.offscreen(g,null);
                c.self(g);
            }
        }else{
            c.terrain.render(g,c,layer());
            if(readOnly()&&page().bounds!=null)c.impression(g,page().bounds);
            if(tool==Tool.PROFILE){c.offscreen(g,null);c.self(g);section.render(this);}
            else{
                PlanFootprint.draw(this);
                StreetsArt.draw(this);
                GuideInk.draw(this);
                if(pane!=Pane.COURSE)signs();
                if(pane==Pane.HIDE||pane==Pane.CUT)desk.drawCuts();

            }
        }
        fold(g,x+w/2,top,body);
        g.disableScissor();outline(g,c.x-1,c.y-1,c.w+2,body+2,below?BLUE:RULE);
        if(tool==Tool.TRACE&&below)trace.render(this);
        if(tool==Tool.PROFILE&&!below)section.paper(this);
        tools();tabs();
        switch(pane){
            case MAP -> {}
            case COPIES,CUT,HIDE,OBSERVATIONS,PROOF,DEST,REVIEW -> desk.render();
            default -> notes.render();
        }
        footer();
        if(!tip.isBlank()&&dragged<0&&pressed==null){
            var rows=font.split(Component.literal(tip),Math.min(190,width-20));
            int len=0;for(var row:rows)len=Math.max(len,font.width(row));
            int left=Math.clamp(mx+10,4,width-len-14);
            int ht=rows.size()*11+6;
            // Keep the footer and live survey actions readable while the cursor rests on a ribbon.
            int limit=Math.min(top+body,y+h-19)-3;
            if(pane==Pane.MAP&&!readOnly()&&(below&&isLive()||!below&&tool==Tool.READ))limit-=26;
            int ty=my+15;
            if(ty+ht>limit)ty=Math.max(3,Math.min(my-ht-11,limit-ht));
            cut(g,left+1,ty+1,len+10,ht,0x81321f12);
            cut(g,left,ty,len+10,ht,0xff4b3224);
            cut(g,left+1,ty+1,len+8,ht-2,0xffffedc6);
            g.fill(left+1,ty+3,left+3,ty+ht-3,Lettering.ink(this));
            int v=ty+4;
            for(var row:rows){g.drawString(font,row,left+5,v,INK,false);v+=11;}
        }
    }
    private Hit find(double u,double v){
        for(int i=hits.size()-1;i>=0;i--){
            var h=hits.get(i);
            if(!h.has(u,v))continue;

            return h;
        }
        return null;
    }
    @Override public boolean mouseClicked(double a,double b,int button){
        if(!client.valid())return false;
        focusIndex=-1;var c=chart();
        if(button==0&&pressed==null&&dragged<0&&atIndex(a,b)){
            setFocused(null);
            int k=(int)b-thumbTop();
            grip=k>=0&&k<thumbHeight()?k:thumbHeight()/2;
            indexPosition(b);return true;
        }
        if(pw>0&&a>=px&&b>=py+22&&b<top+body){
            for(var box:activeFields)if(a>=box.getX()-4&&a<box.getX()+box.getWidth()+4&&b>=box.getY()-5&&b<box.getY()+12){
                setFocused(box);
                box.mouseClicked(Math.clamp(a,box.getX(),box.getX()+box.getWidth()-1),Math.max(b,box.getY()),button);
                return true;
            }
        }
        setFocused(null);
        var hit=find(a,b);
        if(hit!=null){
            if((preparing||reviewing)&&!hit.id.equals("back")&&!hit.id.equals("exit")&&!hit.id.startsWith("tab"))return true;
            if(button==0){
                if(hit.act==null){tell(hit.tip.isEmpty()?"Недоступно":hit.tip,true);return true;}
                pressed=hit;
                if(hit.id.equals("destroy")){burnHeld=true;client.send("burn");}
            }
            return true;
        }
        if(!c.contains(a,b))return false;
        pressedX=a;pressedY=b;anchorX=c.cx;anchorZ=c.cz;dragged=button;moved=false;
        if(tool==Tool.AREA&&button==0)desk.select(a,b);
        if(pane==Pane.HIDE&&button==0)desk.dragCut(a,b);
        return true;
    }
    @Override public boolean mouseDragged(double a,double b,int button,double dx,double dy){
        if(grip>=0&&button==0){indexPosition(b);return true;}
        if(pressed!=null){
            if(burnHeld&&!pressed.has(a,b))releaseFire();
            if(pane==Pane.COURSE&&pressed.id.equals("ordinal"))GuideInk.scrub(this,a);
            return true;
        }
        if(dragged!=button)return false;
        if(Math.hypot(a-pressedX,b-pressedY)>2)moved=true;
        if(moved){
            if(tool==Tool.AREA&&button==0)desk.select(a,b);
            else if(pane==Pane.HIDE&&button==0)desk.dragCut(a,b);
            else{var c=chart();follow=false;c.center(anchorX-(a-pressedX)/c.scale,anchorZ-(b-pressedY)/c.scale);}
        }
        return true;
    }
    @Override public boolean mouseReleased(double a,double b,int button){
        if(grip>=0&&button==0){indexPosition(b);grip=-1;return true;}
        if(pressed!=null){
            var hit=pressed;pressed=null;
            if(hit.id.equals("destroy")){releaseFire();return true;}
            if(pane==Pane.COURSE&&hit.id.equals("ordinal")){GuideInk.scrub(this,a);return true;}
            if(button==0&&hit.has(a,b)&&find(a,b)!=null&&find(a,b).id.equals(hit.id)&&hit.act!=null&&client.valid()){
                minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN,.28f,1.25f);
                hit.act.run();
            }
            return true;
        }
        int original=dragged;dragged=-1;
        if(original!=button)return false;
        if(pane==Pane.HIDE){
            if(button==0){desk.dragCut(a,b);desk.endCut();}
            else if(button==1&&!moved)desk.undoCut();
            return true;
        }
        if(tool==Tool.AREA&&button==0){
            desk.select(a,b);if(desk.area.valid()){
                pane(Pane.CUT);noticeEnd=0;
                // The first inspection brings a distant small selection up to reading size.
                // Revising it or resizing afterwards still respects the reader's zoom.
                double size=16.0*Math.max(desk.area.w(),desk.area.h());
                double inspect=Math.min(land.w,land.h)*.66/size;
                land.fitArea(desk.area,Math.max(land.scale,inspect));
            }
            else tell("Участок больше 512 × 512 блоков",true);
            return true;
        }
        if(moved||Math.hypot(a-pressedX,b-pressedY)>2||!chart().contains(a,b))return true;
        return choose(a,b,button);
    }
    private boolean choose(double a,double b,int button){
        int u=chart().blockX(a),v=chart().blockZ(b);
        if(pane==Pane.COURSE){walk.pick(a,b);return true;}
        if(pane==Pane.STAMP)return true;
        if(pane==Pane.REVIEW||pane==Pane.DEST||pane==Pane.BURN||pane==Pane.ERASE||pane==Pane.OBSERVATIONS||pane==Pane.CUT&&tool==Tool.READ)return true;
        if(pane==Pane.NOTE&&!readOnly()){tell("Запиши заметку или нажми Esc",false);return true;}
        if(below){
            var s=plan();if(s==null)return true;
            if(overview){GuideInk.pickFloor(this,u,v);return true;}
            var at=s.view().source(new BlockPos(u,cave.level,v));
            if(crossings.pick(this,a,b))return true;
            if(s.cells.containsKey(at)){
                if(isLive()){if(!page().plans.containsKey(s.id))return true;planId=s.id;manual=true;}
                notes.cell(at);
            }
            return true;
        }
        if(tool==Tool.PROFILE){
            if(button==1)onClose();
            else if(!section.onPaper(a,b))section.place(this,u,v);
            return true;
        }
        if(tool==Tool.MOVE_PIN||tool==Tool.MOVE_COPY){
            notes.pinX=u;notes.pinZ=v;notes.reveal(u,v,false);tool=Tool.READ;return true;
        }
        if(tool==Tool.ROUTE||tool==Tool.MOVE_STOP){
            if(button==1){if(notes.choosing())notes.closeChoice();else notes.endPath();return true;}
            var at=symbols.nearest(a,b);
            notes.mapStop(u,v,at);return true;
        }
        if(pane==Pane.WRITE){tell("Для новой позиции выбери «Перенести»",false);return true;}
        if(button==1&&!readOnly()){notes.newPin(u,v);return true;}
        if(button==0){
            var path=visiblePath();
            if(path!=null&&pane!=Pane.ROUTE&&page().routes.containsKey(path.id()))for(int i=0;i<path.points().size();i++){
                var pt=path.points().get(i);
                if((i<symbols.way.size()?symbols.way.get(i).distance(a,b):Math.hypot(a-land.sx(pt.x()+.5),b-land.sy(pt.z()+.5)))<11){
                    notes.route(path.id());return true;
                }
            }
            var best=symbols.nearest(a,b);
            if(best!=null){
                if(best.members.size()==1)notes.pin(best.members.getFirst().id(),false);
                else{
                    nearby=best.members.stream().map(Pin::id).toList();
                    var m=best.members.getFirst();pane(Pane.GROUP);land.center(m.x()+.5,m.z()+.5);
                }
            }else{
                var target=PlanFootprint.at(this,a,b);
                if(target==client.live&&target!=null)openDraft();
                else if(target!=null)notes.plan(target.id);
            }
        }
        return true;
    }
    @Override public boolean mouseScrolled(double a,double b,double horizontal,double dy){
        if(dy==0)return false;
        if(pressed!=null||dragged>=0||grip>=0)return true;
        if(pw>0&&a>=px){
            turn(dy>0?-1:1,false);
            return true;
        }
        if(chart().contains(a,b)){zoomChart(dy>0?1:-1,a,b);return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(key==GLFW.GLFW_KEY_TAB){
            if(!activeFields.isEmpty()){
                int i=activeFields.indexOf(getFocused());setFocused(activeFields.get(Math.floorMod(i+(hasShiftDown()?-1:1),activeFields.size())));
            }else if(!hits.isEmpty())focusIndex=Math.floorMod(focusIndex+(hasShiftDown()?-1:1),hits.size());
            return true;
        }
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){
            if(focusIndex>=0&&focusIndex<hits.size()){
                var hit=hits.get(focusIndex);if(hit.act!=null&&!hit.id.equals("destroy"))hit.act.run();
            }else if(pane==Pane.WRITE)notes.savePin();
            else if(pane==Pane.NOTE&&!readOnly())notes.saveNote();
            else setFocused(null);
            return true;
        }
        if(maxScroll>0&&(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN)){
            setFocused(null);
            turn(key==GLFW.GLFW_KEY_PAGE_UP?-1:1,true);
            return true;
        }
        if(getFocused() instanceof EditBox)return super.keyPressed(key,scan,mods);
        if(pane==Pane.COURSE&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)){
            walk.select(walk.index+(key==GLFW.GLFW_KEY_LEFT?-1:1)*(hasShiftDown()?10:1),true);return true;
        }
        if(key==GLFW.GLFW_KEY_J)caveTab();
        else if(key==GLFW.GLFW_KEY_I){notes.search="";notes.filter=-1;pane(Pane.JOURNAL);}
        else if(key==GLFW.GLFW_KEY_K){if(tool==Tool.ROUTE)notes.endPath();else pane(Pane.ROUTES);}
        else if(key==GLFW.GLFW_KEY_L&&!readOnly())desk.startArea();
        else if(key==GLFW.GLFW_KEY_HOME)self();
        else if(key==GLFW.GLFW_KEY_EQUAL||key==GLFW.GLFW_KEY_MINUS){
            var c=chart();zoomChart(key==GLFW.GLFW_KEY_EQUAL?1:-1,c.x+c.w/2,c.y+c.h/2);
        }else return super.keyPressed(key,scan,mods);
        return true;
    }
}
