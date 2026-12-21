package groundwork;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class AtlasScreen extends Screen {
    private static final int INK=0xff19242e, GOLD=0xfff3bd75, PAPER=0xfffaf3e6, SEA=0xff2a4e57;
    private static final int COVER=0xff243443, COVER_EDGE=0xff121b26, BRASS=0xff76838d, RULE=0xffaeb2aa;
    private static final int WAX=0xff80342f, COPY=0xff735138, LINK=0xff51476a, PALE_LINK=0xffe9e1eb;
    private static final int FRAME=0xff283a4b, FRAME_LITE=0xff526575, SHEET=0xffeee8d8, SCRIM=0xff202f3b, RAIL=0xffe3ddcf, LOW=0xff52606b;
    private static final int[] PINS={0,0xff287064,0xffa13b29,0xff375f86,0xff754f7b,0xff8c5a16};
    // One ink thumbnail per sign. The silhouettes remain distinct without relying on colour.
    private static final String[][] PIN_ART={
        {},
        {"    a    ","   aaa   ","  ababa  "," abbabba ","abbbbbbba","abccaabba","abccaabba","abbbbbaaa","aaaaaaaaa"},
        {"    a    ","    a    ","   aba   ","   aca   ","  abcba  ","  abcba  "," abbbbba "," abcbbba ","aaaaaaaaa"},
        {"    a    ","   aba   ","   aba   ","  abbba  "," abbbbba ","abccbbbba","abbcbbbba"," abbbbba ","  aaaaa  "},
        {" aaaaaaa ","aabbbbbba","abbbbbcba","abbbbcaba","aaaaccaaa","abbbcbbba","abbbbbbba","abbbbbbba"," aaaaaaa "},
        {"    a    ","   aba   ","  abcba  "," abcacba ","abcaabcba"," abcacba ","  abcba  ","   aba   ","    a    "}
    };
    private static final String[] NAMES={"","Лагерь","Опасность","Источник","Тайник","Путь"};
    private static final String[] LAND={"Чистый лист","Равнина","Лес","Вода","Горы","Снега","Песок","Болото","Тайга","Лёд"};
    private final UUID id,draftOriginal;
    private boolean draftEditing(){
        return draftOriginal!=null && minecraft!=null && minecraft.player!=null
            && draftOriginal.equals(AtlasItem.id(minecraft.player.getOffhandItem()));
    }
    private CompoundTag view;
    private AtlasPaper chart,preview,reviewPaper;
    private int reviewFirstX,reviewFirstZ,reviewSpan;
    private final long atlasOpened=System.nanoTime();
    private void discardPreview(){
        if(preview!=null){preview.close();preview=null;}
        if(reviewPaper!=null){reviewPaper.close();reviewPaper=null;}
    }
    private int x,y,side,size,firstX,firstZ,span=16;
    private AtlasLayout.Dungeon dungeonLayout;
    private int selectedX,selectedZ,kind=1,scroll;
    private boolean firstPinPlace,folded,foldDown;
    private static final net.minecraft.resources.ResourceLocation NORTH_CLOTH=
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("luckygroundwork","textures/gui/north_cloth.png");
    private static final net.minecraft.resources.ResourceLocation NORTH_LETTERS=
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("luckygroundwork","north_engraved");

    private void northTitle(GuiGraphics g,String value,int a,int b){
        var c=Component.literal(value).withStyle(style->style.withFont(NORTH_LETTERS));
        g.drawString(font,c,a,b,0xff293a3e,false);
    }

    private void northBinding(GuiGraphics g,int a,int b,int right,int bottom){
        g.blit(NORTH_CLOTH,a,b,right-a,bottom-b,0f,0f,64,64,64,64);
        g.renderOutline(a,b,right-a,bottom-b,0xff122b35);
        g.fill(a+1,b+3,a+2,bottom-3,0xff9d9275);
        for(int cy=b+26;cy<bottom-12;cy+=55){
            g.fill(a,cy,a+6,cy+3,0xff927f59);
            g.fill(a,cy,a+5,cy+1,0xffd5bf84);
            g.fill(a+2,cy+3,a+7,cy+4,0xff424842);
        }
    }
    private boolean dragging;
    private double anchorX,anchorY;
    private int baseX,baseZ;
    private EditBox label;
    private Button save,erase,copy,print,scope,allPins,bookmark,linkedNotes,legendBook,noteCopyMode,searchOpen,contrast,fold,zoomIn,zoomOut,playerHome,overviewControl;
    private Button panelSave,panelBack,panelDetach,markEraseConfirm,linkPrev,linkNext,linkJump,searchClear,searchPrev,searchNext,searchSchemes,searchKindButton,reviewConfirm,reviewFolios,reviewEdit,reviewNotes;
    private EditBox searchQuery;
    private static final int SEARCH_ROWS=5;
    private final Button[] searchResults=new Button[SEARCH_ROWS];
    private final java.util.List<CompoundTag> searchHits=new java.util.ArrayList<>();
    private boolean dungeonSearch,schemesOnly;
    private int searchIndex,searchFirst,copyRow=-1,searchRows=SEARCH_ROWS,searchKind;
    private static boolean highContrast,loadedPreferences;
    private boolean detachArmed,detachPending,reviewPending,activationDown,dismissDown,discardArmed,jumpDown,contrastDown;
    private enum Panel { NONE, NOTES, LEGEND, LEGEND_READ, SEARCH, REVIEW, DUNGEON, ROOM, ERASE_MARK }
    private record CopyReview(AtlasLibrary.Clip clip,long revision,int known,int mode,int seen,int guess,int answer,int links,
                              int rooms,int surveyBlocks,int availablePlans,boolean includeFolios){}
    private CopyReview review;
    private AtlasMarkErase eraseMark;
    private boolean eraseMarkPending;
    private static final String[] ROOM_TYPES={"","Комната","Дверь","Ловушка","Загадка"};
    private static final String[] ROOM_FIELDS={"Подпись","Наблюдение","Догадка","Разгадка"};
    private static final int ROOM_RADIUS=12,ROOM_DIAMETER=25;
    private final EditBox[] roomFields=new EditBox[4];
    private final Button[] roomKinds=new Button[4];
    private Button dungeon,dungeonCapture,dungeonEdit,dungeonPreviousFloor,dungeonNextFloor,roomSave,roomDelete;
    private Button dungeonLink,dungeonUnlink,dungeonLocate,dungeonJump,dungeonFind,dungeonSurvey,dungeonFit,dungeonCourse,roomDetach;
    private long rasterRevision=-1;
    private int rasterX,rasterZ,rasterFloor,rasterExtent,rasterU,rasterV,rasterSpan;
    private final AtlasDungeonViewport dungeonView=new AtlasDungeonViewport();
    private int roomPixel=-1;
    private int[] course=new int[0];
    private boolean dungeonDragging,openActiveSurvey,openTrip;
    private AtlasFloorRoute.Portal coursePassage;
    private int courseTransitions;
    private String courseStatus="";
    // This is a private client session, not a note. Never sync, save or copy the active destination.
    private record Trip(UUID book,java.lang.ref.WeakReference<Object> connection,
                        int ax,int az,AtlasFolio.Cell goal) {}
    private static Trip trip;
    private Trip currentTrip(){
        var connection=Minecraft.getInstance().getConnection();
        return trip!=null && connection!=null && trip.connection.get()==connection
            && id.equals(trip.book) && selectedX==trip.ax && selectedZ==trip.az?trip:null;
    }
    private double dragOriginX,dragOriginY;
    private int dragStartU,dragStartV;
    private byte[] raster=new byte[0];
    private int[] dungeonCursor;
    private long dungeonCursorUntil,reviewArmedAt;
    private boolean routePending,reviewSecretsArmed,reviewArmedEdit;
    private int dungeonU,dungeonV,dungeonFloor,roomAction,roomKind=1,linkFromU,linkFromV,linkFromFloor;
    private boolean dungeonSelected,roomPending,roomDeleteArmed,roomLinkArmed,roomUnlinkArmed,dungeonLocatePending,roomDetachArmed;
    private Panel panel=Panel.NONE;
    private final EditBox[] noteFields=new EditBox[3],legendFields=new EditBox[4];
    private final java.util.List<AbstractWidget> mapWidgets=new java.util.ArrayList<>();
    private static final String[] NOTE_KEYS={"seen","guess","answer"};
    private static final String[] NOTE_LABELS={"Наблюдение","Догадка","Разгадка"};
    private static final String[] COPY_LABELS={"Без записей","Без разгадок","Все записи","Наблюдения"};
    private static final String[] COPY_HINTS={
        "Копия содержит выбранные метки без связанных записей",
        "Копия содержит наблюдения и догадки, но без разгадок",
        "Копия содержит все записи выбранных меток, включая разгадки",
        "Копия содержит только наблюдения, без догадок и разгадок"
    };
    private int noteMode,panelX,panelY,panelWidth,panelHeight,panelRow,refDraft=-1,legendPage;
    private String panelTitle="";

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
    private static boolean sameMark(CompoundTag a,CompoundTag b){
        return sameCell(a,b) && a.getInt("kind")==b.getInt("kind") && a.getString("label").equals(b.getString("label"));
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
            if(data.contains("relief"))data.putByteArray("heightRaw",AtlasLibrary.decodeRelief(data.getByteArray("relief")));
        }
        if(data.contains("other")){
            var other=data.getCompound("other");
            if(!other.getUUID("id").equals(AtlasItem.id(client.player.getOffhandItem())))data.remove("other");
            else{
                other.putByteArray("terrain",AtlasLibrary.decode(other.getByteArray("chart")));
                other.remove("chart");
                if(other.contains("relief"))other.putByteArray("heightRaw",AtlasLibrary.decodeRelief(other.getByteArray("relief")));
            }
        }
        if(message.open()){
            if(data.contains("terrain"))client.setScreen(new AtlasScreen(message));
        }else if(client.screen instanceof AtlasScreen screen && screen.id.equals(message.id())){
            screen.apply(data);
        }
    }

    private void apply(CompoundTag data){
        if(data.getBoolean("surveyWalk") && panel==Panel.DUNGEON){
            onClose();
            return;
        }
        if(data.contains("surveyActive",Tag.TAG_INT_ARRAY))view.put("surveyActive",data.get("surveyActive"));
        var previousFocus=getFocused();
        Panel previousPanel=panel;
        boolean awaitingRoomEdit=panel==Panel.ROOM && roomPending;
        boolean awaitingDungeonLink=panel==Panel.DUNGEON && roomPending && !dungeonLocatePending;
        if(data.contains("receipt")){
            notice=data.getString("receipt");
            if(data.getBoolean("printed") || data.contains("terrain"))prepare(false);
        }else{
            var next=data.getList("pins",Tag.TAG_COMPOUND);
            notice=pins().equals(next)?"Без изменений":pins().size()>next.size()?"Метка удалена":"Метка записана";
        }
        if(data.contains("terrain")){
            chart.close();
            chart=new AtlasPaper(data.getByteArray("terrain"),null,data.getByteArray("heightRaw"),highContrast);
            view=data;
            areaX=-1;
        }else if(data.contains("pins")){
            view.put("pins",data.get("pins"));
            view.putLong("revision",data.getLong("revision"));
        }
        if(panel==Panel.ERASE_MARK && (eraseMarkPending || data.contains("pins"))){
            panel=Panel.NONE;
            eraseMark=null;
            eraseMarkPending=false;
        }
        if(data.contains("pins")){
            // A selection belongs to one particular ordering of the source notes.
            course=new int[0];
            mask=0;
            areaX=-1;
            select(selectedX,selectedZ);
            scroll=Math.min(scroll,Math.max(0,pins().size()-rows()));
        }
        detachPending=reviewPending=roomPending=false;
        roomDeleteArmed=roomDetachArmed=false;
        if(panel==Panel.DUNGEON && dungeonLocatePending){
            boolean resumeRoute=routePending;
            int[] cursor=data.getIntArray("roomCursor");
            if(cursor.length==3 && Math.abs((long)cursor[0])<=ROOM_RADIUS && Math.abs((long)cursor[1])<=ROOM_RADIUS && Math.abs((long)cursor[2])<=ROOM_RADIUS){
                dungeonCursor=cursor;
                int point=data.contains("roomPixel",Tag.TAG_INT)?data.getInt("roomPixel"):-1;
                roomPixel=point>=0 && point<AtlasSurvey.FLOOR_PIXELS*ROOM_DIAMETER
                    && AtlasSurvey.floor(point)==cursor[2]?point:-1;
                dungeonCursorUntil=System.currentTimeMillis()+12000;
                if(!resumeRoute && dungeonFloor!=cursor[2]){
                    dungeonFloor=cursor[2];
                    dungeonSelected=false;
                }
                if(!resumeRoute)ensureRoomVisible(cursor[0],cursor[1]);
                if(resumeRoute){
                    if(roomPixel<0)notice=courseStatus="Твой участок ещё не снят.";
                    else buildCourse();
                }
            }else if(resumeRoute){
                courseStatus=notice.isBlank()?"Не удалось определить этаж.":notice;
            }
        }
        routePending=dungeonLocatePending=false;
        if((panel==Panel.ROOM || panel==Panel.DUNGEON) && selectedPin()==null){
            panel=Panel.NONE;
            dungeonSelected=roomLinkArmed=roomUnlinkArmed=false;
            dungeonCursor=null;
        }else if((awaitingRoomEdit && panel==Panel.ROOM || awaitingDungeonLink && panel==Panel.DUNGEON)
                && data.getIntArray("roomFocus").length==3){
            int[] focus=data.getIntArray("roomFocus");
            dungeonU=focus[0];dungeonV=focus[1];dungeonFloor=focus[2];
            dungeonSelected=dungeonRoom(dungeonU,dungeonV,dungeonFloor)!=null;
            roomLinkArmed=roomUnlinkArmed=false;
            panel=Panel.DUNGEON;
        }else if(roomLinkArmed && linkSource()==null){
            roomLinkArmed=false;
        }
        if(panel==Panel.SEARCH)filterSearch(false);
        if(panel==Panel.NOTES && data.getBoolean("detached"))loadNoteDraft(selectedPin());
        if(sealed())focusGoal();
        controls();
        if(panel==Panel.DUNGEON && (previousPanel==Panel.ROOM || awaitingDungeonLink && data.contains("roomFocus")))
            setFocused(dungeonEdit.active?dungeonEdit:dungeonCapture);
        else if(panel==previousPanel && panel!=Panel.NONE && previousFocus instanceof AbstractWidget widget && widget.visible && widget.active)
            setFocused(widget);
        noticeUntil=System.currentTimeMillis()+2400;
    }

    private AtlasScreen(AtlasNetwork.View message) {
        super(Component.literal("Полевой атлас"));
        id=message.id();
        view=message.page();
        draftOriginal=view.hasUUID("draftOriginal")?view.getUUID("draftOriginal"):null;
        folded=editing() && draftOriginal==null && original().isEmpty();
        if(!loadedPreferences){
            highContrast=AtlasPreferences.load(Minecraft.getInstance().gameDirectory.toPath());
            loadedPreferences=true;
        }
        var player=Minecraft.getInstance().player;
        selectedX=Math.clamp(AtlasLibrary.cellX(player.getBlockX()),0,WORLD-1);
        selectedZ=Math.clamp(AtlasLibrary.cellZ(player.getBlockZ()),0,WORLD-1);
        int[] active=view.getIntArray("surveyActive");
        if(active.length==2 && active[0]>=0 && active[0]<WORLD && active[1]>=0 && active[1]<WORLD){
            selectedX=active[0];selectedZ=active[1];
            openActiveSurvey=selectedPin()!=null;
        }else if(trip!=null){
            var session=Minecraft.getInstance().getConnection();
            if(session==null || trip.connection.get()!=session)trip=null;
            else if(id.equals(trip.book)){
                int oldX=selectedX,oldZ=selectedZ;
                selectedX=trip.ax;selectedZ=trip.az;
                if(dungeonRoom(trip.goal.u(),trip.goal.v(),trip.goal.floor())!=null)openTrip=true;
                else{trip=null;selectedX=oldX;selectedZ=oldZ;}
            }
        }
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
    private int rows(){return Math.max(1,(size-(printing?(comparing?109:123):(sealed()?116:124)))/14);}
    private int clamp(int start){return Math.clamp(start,0,WORLD-span);}
    private void centre(int cx,int cz){ firstX=clamp(cx-span/2);firstZ=clamp(cz-span/2); }
    private int px(int cx){return x+(int)((cx-firstX+.5)*size/span);}
    private int py(int cz){return y+(int)((cz-firstZ+.5)*size/span);}
    private boolean over(double mx,double my){return mx>=x && mx<x+size && my>=y && my<y+size;}
    private int cell(double delta){return (int)Math.floor(delta*span/size);}

    private Button action(AtlasLayout.Rect rect,String title,Button.OnPress press,int colour){
        return action(rect.x(),rect.y(),rect.width(),rect.height(),title,press,colour);
    }

    private Button action(int left,int top,int width,String title,Button.OnPress press,int colour) {
        return action(left,top,width,16,title,press,colour);
    }

    private Button action(int left,int top,int width,int h,String title,Button.OnPress press,int colour) {
        return addRenderableWidget(new Button(left,top,width,h,Component.literal(title),press,supplier->supplier.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
                int bx=getX(),by=getY();
                int w=getWidth();
                int tone=this==reviewConfirm && review!=null && review.answer==0?SEA:
                    this==noteCopyMode?switch(noteMode){case 2->WAX;case 1->COPY;case 3->0xff375f86;default->SEA;}:
                    this==contrast && highContrast?0xff355540:
                    panel==Panel.ROOM && this==roomKinds[roomKind-1]?SEA:colour;
                boolean primary=this==save || this==reviewConfirm || this==dungeonCourse || this==dungeonSurvey;
                if((panel==Panel.NONE && !guiding && !sealed() || panel==Panel.DUNGEON) && !highContrast && this!=dungeonFit){
                    // Printed tabs and pen tools, instead of a wall of stone buttons.
                    boolean focus=isHoveredOrFocused();
                    int letter=!active?0xff746d55:tone==WAX?0xff833d2c:0xff2e4946;
                    if(primary && active){
                        for(int row=0;row<h-2;row++){
                            int inset=Math.abs(row-(h-3)/2)>(h-3)/2-2?2:0;
                            g.fill(bx+inset,by+row+1,bx+w-inset,by+row+2,focus?0xff496960:0xff304e48);
                        }
                        letter=0xffffedc5;
                    }else if(active && focus){
                        g.fill(bx,by+2,bx+w,by+h-2,0x354e6c5a);
                    }
                    int base=by+h-1;
                    if(active || isFocused())g.fill(bx+2,base,bx+w-2,base+1,focus?0xffa45b40:0xffa99872);
                    if(isFocused()){
                        g.fill(bx,by+1,bx+1,by+h-1,letter);
                        g.fill(bx+w-1,by+1,bx+w,by+h-1,letter);
                    }
                    int start=bx+(w-font.width(getMessage()))/2;
                    g.drawString(font,getMessage(),start,by+(h-8)/2,letter,false);
                    return;
                }
                int surface=active?(primary?tone:0xff354957):0xffc7c1b4;
                if(active && tone==WAX)surface=WAX;
                if(active && this==noteCopyMode && noteMode==2)surface=WAX;
                g.fill(bx,by,bx+w,by+h,active?COVER_EDGE:0xff929087);
                g.fill(bx+1,by+1,bx+w-1,by+h-1,surface);
                if(active && isHoveredOrFocused())g.fill(bx+1,by+1,bx+w-1,by+h-1,0x22fff1c8);
                if(active && primary)g.fill(bx+1,by+1,bx+3,by+h-1,tone==WAX?0xffffc1a8:GOLD);
                if(active && isFocused())g.renderOutline(bx,by,w,h,0xffffedbd);
                else if(active && isHoveredOrFocused())g.renderOutline(bx,by,w,h,0xffa1b3ac);
                int start=bx+(w-font.width(getMessage()))/2;
                g.drawString(font,getMessage(),start,by+(h-8)/2,active?PAPER:0xff4c4a43,false);
            }
        });
    }

    @Override protected void init(){
        var layout=AtlasLayout.forWindow(width,height,folded);
        dungeonLayout=layout.dungeon(ROOM_DIAMETER);
        size=layout.size();x=layout.x();y=layout.y();side=layout.side();
        panelWidth=layout.panelWidth();panelHeight=layout.panelHeight();
        panelX=layout.panelX();panelY=layout.panelY();
        searchRows=AtlasLayout.visibleSearchRows(panelHeight);
        if(chart==null)chart=new AtlasPaper(view.getByteArray("terrain"),null,view.getByteArray("heightRaw"),highContrast);
        String draft=label==null?null:label.getValue(),searchDraft=searchQuery==null?"":searchQuery.getValue();
        String[] oldNotes=fieldValues(noteFields),oldLegend=fieldValues(legendFields),oldRoom=fieldValues(roomFields);
        label=addRenderableWidget(new EditBox(font,side+4,y+50,108,11,Component.literal("Подпись метки")));
        label.setBordered(false);
        label.setMaxLength(22);
        label.setTextColor(PAPER);
        label.setHint(Component.literal("Название"));
        save=action(side,y+66,68,"Записать",b->send(kind),SEA);
        erase=action(side+70,y+66,46,"Стереть",b->openMarkErase(),WAX);
        zoomOut=action(x,y+size+4,14,"−",b->zoom(false,x+size/2.,y+size/2.),SEA);
        zoomIn=action(x+15,y+size+4,14,"+",b->zoom(true,x+size/2.,y+size/2.),SEA);
        boolean compactFooter=size<164;
        int homeX=x+32,homeWidth=compactFooter?23:39;
        playerHome=action(homeX,y+size+4,homeWidth,compactFooter?"Я":"К себе",b->{
            span=16;
            if(editing() && original().isEmpty())firstPinPlace=true;
            select(AtlasLibrary.cellX(minecraft.player.getBlockX()),AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
            centre(selectedX,selectedZ);
            controls();
        },SEA);
        playerHome.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("К своему месту на карте")));
        int overviewX=homeX+homeWidth+2,overviewWidth=compactFooter?32:39;
        overviewControl=action(overviewX,y+size+4,overviewWidth,compactFooter?"Весь":"Обзор",b->overview(),SEA);
        contrast=action(overviewX+overviewWidth+2,y+size+4,47,contrastLabel(),b->toggleContrast(),SEA);
        fold=action(x+size-48,y-20,48,folded?"Поля":"Лист",b->toggleFold(),SEA);
        fold.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            folded?"Вернуть поля и инструменты [F]":"Развернуть только карту [F]")));
        searchOpen=action(side+77,y+104,39,"Найти",b->openSearch(),SEA);
        searchOpen.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Ctrl+F: поиск · Shift+стрелки: курсор карты · 1–5: тип знака")));
        bookmark=action(side,y+104,74,"К району",b->{
            int[] area=view.getIntArray("area");
            span=area[2];firstX=area[0];firstZ=area[1];
        },SEA);
        linkedNotes=action(side,y+84,39,"Записи",b->openNotes(),SEA);
        legendBook=action(side+40,y+84,42,"Легенда",b->openLegend(),COPY);
        dungeon=action(side+83,y+84,33,"Данж",b->openDungeon(),LINK);
        dungeon.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Лист подземелья этой метки · Ctrl+D")) );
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
        print=action(side,y+size-17,116,"Проверить копию",b->openReview(),0xff86502c);
        seal=action(side,y+size-36,116,"Тайный путь",b->sendClip(true),0xff8b4433);
        combine=action(side,y+size-17,116,"Перенести",b->sendClip(false),SEA);
        noteCopyMode=action(side,y+53,116,COPY_LABELS[noteMode],b->{
            noteMode=switch(noteMode){case 0->3;case 3->1;case 1->2;default->0;};
            b.setMessage(Component.literal(COPY_LABELS[noteMode]));
        },0xff86502c);
        action(side+91,y+size+4,25,"×",b->onClose(),0xff8b4433);
        mapWidgets.clear();
        for(var child:children())if(child instanceof AbstractWidget widget)mapWidgets.add(widget);
        initPanel(oldNotes,oldLegend);
        initSearchReview(searchDraft);
        initDungeon(oldRoom);
        controls();
        select(selectedX,selectedZ);
        if(draft!=null)label.setValue(draft);
        if(openActiveSurvey){
            openActiveSurvey=false;
            openDungeon();
            if(dungeonLocate.active)locateDungeon();
        }else if(openTrip){
            openTrip=false;
            openDungeon();
            if(dungeonLocate.active)locateDungeon(true);
        }
        if(panel==Panel.SEARCH)setFocused(searchQuery);
        else if(panel==Panel.REVIEW || panel==Panel.ERASE_MARK)setFocused(panelBack);
        else if(panel==Panel.ROOM)setFocused(roomFields[0]);
        else if(panel==Panel.DUNGEON)setFocused(dungeonCapture.active?dungeonCapture:dungeonFit);
    }

    @Override public void resize(Minecraft client,int width,int height){
        var focus=getFocused();
        EditBox[] fields=switch(panel){
            case NOTES->noteFields; case LEGEND->legendFields; case ROOM->roomFields;
            case SEARCH->new EditBox[]{searchQuery};
            default->new EditBox[]{label};
        };
        int oldIndex=-1, cursor=0;
        for(int i=0;i<fields.length;i++)if(fields[i]!=null && fields[i]==focus){
            oldIndex=i;cursor=fields[i].getCursorPosition();break;
        }
        Panel oldPanel=panel;
        super.resize(client,width,height);
        if(oldIndex<0 || oldPanel!=panel)return;
        // Room/notes arrays get new widgets in init; surface and search use named fields.
        var restored=switch(panel){
            case NOTES->noteFields[oldIndex]; case LEGEND->legendFields[oldIndex]; case ROOM->roomFields[oldIndex];
            case SEARCH->searchQuery;
            default->label;
        };
        if(restored!=null && restored.visible && restored.active){
            restored.setCursorPosition(Math.min(cursor,restored.getValue().length()));
            restored.setHighlightPos(restored.getCursorPosition());
            setFocused(restored);
        }
    }

    private void sendClip(boolean secret){
        updateArea();
        var clip=new AtlasLibrary.Clip(firstX,firstZ,span,mask & areaPins);
        long revision=view.getLong("revision");
        if(comparing){
            var other=source();
            PacketDistributor.sendToServer(new AtlasNetwork.Trace(id,revision,other.getUUID("id"),other.getLong("revision"),clip));
        }else PacketDistributor.sendToServer(new AtlasNetwork.Print(id,revision,clip,secret,secret?0:noteMode));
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
        if(panel==Panel.REVIEW){panel=Panel.NONE;review=null;reviewPending=false;}
        copyRow=-1;
        mask=scroll=noteMode=0;
        areaX=-1;
        noticeUntil=0;
        setFocused(null);
        controls();
    }
    private void controls(){
        for(AbstractWidget widget:mapWidgets)widget.visible=panel==Panel.NONE;
        bookmark.visible=editing() && view.contains("area");
        label.visible=save.visible=erase.visible=editing();
        boolean books=AtlasItem.id(minecraft.player.getOffhandItem())!=null;
        copy.visible=editing() && !books;
        compare.visible=editing() && books && !draftEditing();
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
        legendBook.visible=editing();
        updatePinActions(selectedPin());
        searchOpen.visible=editing() && !original().isEmpty();
        contrast.setMessage(Component.literal(contrastLabel()));
        contrast.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(highContrast?
            "Повышенный контраст включён · H":"Включить высокий контраст · H")));
        noteCopyMode.visible=printing && !comparing;
        noteCopyMode.setMessage(Component.literal(COPY_LABELS[noteMode]));
        if(printing)updateArea();
        if(panel!=Panel.NONE)for(AbstractWidget widget:mapWidgets)widget.visible=false;
        else if(folded){
            for(AbstractWidget widget:mapWidgets)widget.visible=false;
            fold.visible=zoomOut.visible=zoomIn.visible=playerHome.visible=overviewControl.visible=contrast.visible=true;
        }else{
            fold.visible=editing();
            if(waitingForSpot())label.visible=save.visible=legendBook.visible=false;
        }
        panelControls();
        searchReviewControls();
        dungeonControls();
    }
    private boolean waitingForSpot(){return editing() && original().isEmpty() && !firstPinPlace;}

    private void toggleFold(){
        if(panel!=Panel.NONE || !editing() || getFocused()==label && label.isFocused())return;
        folded=!folded;
        setFocused(null);
        resize(minecraft,width,height);
        setFocused(fold);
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
            copyRow=-1;
            inkReady=false;
            var clip=new AtlasLibrary.Clip(firstX,firstZ,span,-1);
            var list=pins();
            for(int i=0;i<list.size();i++){
                if(!clip.includes(i,list.getCompound(i)))continue;
                if(comparing){
                    var incoming=list.getCompound(i);
                    if(original().stream().anyMatch(p->sameMark((CompoundTag)p,incoming)))continue;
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
        detachArmed=false;
        setFocused(null);
        var pin=selectedPin();
        if(pin!=null)kind=pin.getInt("kind");
        label.setValue(pin==null?"":pin.getString("label"));
        updatePinActions(pin);
    }

    private void updatePinActions(CompoundTag pin) {
        boolean marked=pin!=null;
        erase.active=linkedNotes.active=dungeon.active=marked;
        if(panel==Panel.NONE){
            erase.visible=linkedNotes.visible=dungeon.visible=editing() && marked;
        }
        save.active=marked || original().size()<32;
        save.setMessage(Component.literal(marked?"Сохранить":"Поставить"));
        dungeon.setMessage(Component.literal(marked && pin.contains("folio",Tag.TAG_COMPOUND)?"Схема":"Данж"));
    }

    private void send(int type) {
        if(type!=0)PacketDistributor.sendToServer(new AtlasNetwork.Edit(id,view.getLong("revision"),
            selectedX,selectedZ,type,label.getValue().strip()));
    }

    private void openMarkErase(){
        var pin=selectedPin();
        if(!editing() || panel!=Panel.NONE || pin==null)return;
        long revision=view.getLong("revision");
        int rooms=pin.getCompound("folio").getList("rooms",Tag.TAG_COMPOUND).size();
        int linked=0;
        for(var tag:original()){
            var other=(CompoundTag)tag;
            if(other.contains("ref",Tag.TAG_INT) && other.getInt("ref")==pinCell(pin))linked++;
        }
        eraseMark=new AtlasMarkErase(selectedX,selectedZ,revision,markName(pin),rooms,linked,
            pin.getCompound("folio").getIntArray(AtlasSurvey.KEY).length);
        eraseMarkPending=false;
        panel=Panel.ERASE_MARK;
        controls();
        setFocused(panelBack);
    }

    private boolean canEraseMark(){
        return panel==Panel.ERASE_MARK && eraseMark!=null && !eraseMarkPending
            && eraseMark.matches(selectedX,selectedZ,view.getLong("revision"),selectedPin()!=null);
    }

    private void confirmMarkErase(){
        if(!canEraseMark())return;
        eraseMarkPending=true;
        panelControls();
        PacketDistributor.sendToServer(new AtlasNetwork.Edit(id,eraseMark.revision(),eraseMark.x(),eraseMark.z(),0,""));
    }

    private CompoundTag selectedPin(){
        for(var tag:original()){
            var pin=(CompoundTag)tag;
            if(pin.getInt("x")==selectedX && pin.getInt("z")==selectedZ)return pin;
        }
        return null;
    }

    private static String[] fieldValues(EditBox[] fields){
        var values=new String[fields.length];
        for(int i=0;i<fields.length;i++)values[i]=fields[i]==null?"":fields[i].getValue();
        return values;
    }

    private EditBox panelField(int index,int maxLength,String caption,String value){
        var field=addRenderableWidget(new EditBox(font,panelX+16,panelY+panelFieldTop(index)+12,panelWidth-32,Math.min(15,panelRow-10)-2,Component.literal(caption)));
        field.setMaxLength(maxLength);
        field.setBordered(false);
        field.setTextColor(PAPER);
        field.setTextColorUneditable(0xffcfb987);
        field.setValue(value);
        field.moveCursorToStart(false);
        field.setResponder(ignored->{
            detachArmed=discardArmed=roomDeleteArmed=roomDetachArmed=false;
            panelControls();
            dungeonControls();
        });
        return field;
    }

    private int panelFieldTop(int index){return 43+index*panelRow;}

    private void initPanel(String[] oldNotes,String[] oldLegend){
        panelRow=Math.max(21,Math.min(26,(panelHeight-78)/4));
        for(int i=0;i<noteFields.length;i++)noteFields[i]=panelField(i,96,NOTE_LABELS[i],oldNotes[i]);
        for(int i=0;i<legendFields.length;i++)legendFields[i]=panelField(i,60,"Строка "+(i+1),oldLegend[i]);
        int footer=panelY+panelHeight-23,saveWidth=Math.min(96,(panelWidth-118)/2);
        panelSave=action(panelX+12,footer,saveWidth,"Записать",b->savePanel(),SEA);
        panelBack=action(panelX+panelWidth-94,footer,82,"Назад",b->requestClosePanel(),COPY);
        markEraseConfirm=action(panelX+12,footer,118,"Стереть метку",b->confirmMarkErase(),WAX);
        panelDetach=action(panelX+16+saveWidth,footer,panelWidth-114-saveWidth,"Вынести",b->detachNotes(),WAX);
        int linkY=panelY+panelFieldTop(3)+10;
        linkPrev=action(panelX+12,linkY,22,"‹",b->turnPanel(-1),SEA);
        linkNext=action(panelX+36,linkY,22,"›",b->turnPanel(1),SEA);
        linkJump=action(panelX+62,linkY,panelWidth-74,"Открыть связь",b->jumpToLink(),0xff86502c);
        linkPrev.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Предыдущая метка")));
        linkNext.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Следующая метка")));
        linkJump.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Перейти к связанной метке")));

    }

    private void initDungeon(String[] draft){
        dungeonPreviousFloor=action(dungeonLayout.previous(),"−",b->shiftDungeonFloor(-1),SEA);
        dungeonNextFloor=action(dungeonLayout.next(),"+",b->shiftDungeonFloor(1),SEA);
        dungeonCapture=action(dungeonLayout.tool(1),"Записать место",b->openRoom(0),SEA);
        dungeonLocate=action(dungeonLayout.tool(0),"Где я?",b->locateDungeon(),SEA);
        dungeonEdit=action(dungeonLayout.tool(2),"Открыть запись",b->openRoom(1),LINK);
        dungeonFind=action(dungeonLayout.find(),"Найти",b->openSearch(),SEA);
        dungeonSurvey=action(dungeonLayout.survey(),"Съёмка",b->startSurvey(),SEA);
        dungeonFit=action(dungeonLayout.fit(),"Обзор [V]",b->fitDungeon(),SEA);
        dungeonCourse=action(dungeonLayout.course(),"До точки",b->plotCourse(),SEA);
        dungeonJump=action(dungeonLayout.jump(),"К связи",b->jumpDungeonLink(),LINK);
        int segment=(panelWidth-24)/4;
        for(int i=0;i<roomKinds.length;i++){
            int next=i+1;
            roomKinds[i]=action(panelX+12+i*segment,panelY+24,segment-2,ROOM_TYPES[next],b->{
                roomKind=next;discardArmed=roomDeleteArmed=roomDetachArmed=false;
                panelControls();
                dungeonControls();
            },LINK);
        }
        for(int i=0;i<roomFields.length;i++)roomFields[i]=panelField(i,i==0?22:96,ROOM_FIELDS[i],draft[i]);
        roomSave=action(dungeonLayout.actionAt(12,56),"Записать",b->sendRoom(roomAction),SEA);
        roomDetach=action(dungeonLayout.actionAt(72,58),"Вынести",b->confirmRoomDetach(),LINK);
        roomDelete=action(dungeonLayout.actionAt(134,56),"Стереть",b->confirmRoomDelete(),WAX);
        roomDetach.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Нужны сохранённые заметки и чистая книга с пером во второй руке. Точка и проход останутся.")));
        dungeonLink=action(dungeonLayout.actionAt(12,93),"Проход",b->startOrCommitLink(),LINK);
        dungeonUnlink=action(dungeonLayout.actionAt(109,86),"Убрать связь",b->cancelOrClearLink(),COPY);
    }

    private ListTag dungeonRooms(){
        var pin=selectedPin();
        return pin==null?new ListTag():pin.getCompound("folio").getList("rooms",Tag.TAG_COMPOUND);
    }

    private int[] surveyed(){
        var pin=selectedPin();
        return pin==null?new int[0]:pin.getCompound("folio").getIntArray(AtlasSurvey.KEY);
    }

    private boolean surveyActive(){
        int[] active=view.getIntArray("surveyActive");
        return active.length==2 && active[0]==selectedX && active[1]==selectedZ;
    }

    private void startSurvey(){
        if(panel!=Panel.DUNGEON || !dungeonSurvey.active)return;
        roomPending=true;
        PacketDistributor.sendToServer(new AtlasNetwork.Room(id,view.getLong("revision"),selectedX,selectedZ,5,
            0,0,0,0,"","","",""));
        dungeonControls();
    }

    private boolean[] dungeonFloors(){
        var floors=new boolean[ROOM_DIAMETER];
        for(var tag:dungeonRooms())floors[((CompoundTag)tag).getInt("floor")+ROOM_RADIUS]=true;
        for(int p:surveyed())floors[AtlasSurvey.floor(p)+ROOM_RADIUS]=true;
        return floors;
    }

    private CompoundTag dungeonRoom(int u,int v,int floor){
        for(var tag:dungeonRooms()){
            var room=(CompoundTag)tag;
            if(room.getInt("u")==u && room.getInt("v")==v && room.getInt("floor")==floor)return room;
        }
        return null;
    }

    private CompoundTag dungeonTarget(){
        return dungeonSelected?dungeonRoom(dungeonU,dungeonV,dungeonFloor):null;
    }

    private java.util.List<CompoundTag> roomsOnFloor(){
        var rooms=new java.util.ArrayList<CompoundTag>();
        for(var tag:dungeonRooms()){
            var room=(CompoundTag)tag;
            if(room.getInt("floor")==dungeonFloor)rooms.add(room);
        }
        rooms.sort(java.util.Comparator.comparingInt(room->room.getInt("v")*ROOM_DIAMETER+room.getInt("u")));
        return rooms;
    }

    private void openDungeon(){
        if(!editing() || selectedPin()==null || panel!=Panel.NONE)return;
        dungeonFloor=dungeonU=dungeonV=0;
        dungeonView.reset();
        dungeonCursor=null;
        roomPixel=-1;
        course=new int[0];
        dungeonDragging=false;
        dungeonSelected=roomLinkArmed=roomUnlinkArmed=false;
        panel=Panel.DUNGEON;
        var floors=dungeonFloors();
        int nearest=Integer.MAX_VALUE;
        for(int i=0;i<floors.length;i++)if(floors[i] && Math.abs(i-ROOM_RADIUS)<Math.abs((long)nearest))nearest=i-ROOM_RADIUS;
        if(nearest!=Integer.MAX_VALUE){
            dungeonFloor=nearest;
            moveDungeonRoom(1);
            fitDungeon();
        }
        noticeUntil=0;
        controls();
        setFocused(dungeonCapture);
    }

    private void chooseDungeonRoom(CompoundTag room){
        course=new int[0];
        dungeonU=room.getInt("u");dungeonV=room.getInt("v");dungeonFloor=room.getInt("floor");
        dungeonSelected=true;
        ensureRoomVisible(dungeonU,dungeonV);
        roomUnlinkArmed=false;
        dungeonControls();
    }

    private void moveDungeonRoom(int step){
        var rooms=roomsOnFloor();
        if(rooms.isEmpty()){dungeonSelected=false;dungeonControls();return;}
        int index=step>0?-1:rooms.size();
        if(dungeonSelected)for(int i=0;i<rooms.size();i++){
            var room=rooms.get(i);
            if(room.getInt("u")==dungeonU && room.getInt("v")==dungeonV){index=i;break;}
        }
        chooseDungeonRoom(rooms.get(Math.clamp(index+step,0,rooms.size()-1)));
    }

    private void shiftDungeonFloor(int step){
        if(panel!=Panel.DUNGEON)return;
        int best=step>0?Integer.MAX_VALUE:Integer.MIN_VALUE;
        var floors=dungeonFloors();
        for(int i=0;i<floors.length;i++){
            int floor=i-ROOM_RADIUS;
            if(floors[i] && (step>0 && floor>dungeonFloor && floor<best
                    || step<0 && floor<dungeonFloor && floor>best))best=floor;
        }
        if(best!=Integer.MAX_VALUE && best!=Integer.MIN_VALUE){

            dungeonFloor=best;
            // Keep the active line when inspecting another floor; the renderer draws it only
            // on its true layer. Returning to the original floor must not cancel navigation.
            dungeonSelected=false;
            fitDungeon();
            int[] visibleCourse=course;
            moveDungeonRoom(1);
            course=visibleCourse;
            if(roomLinkArmed)setFocused(dungeonLink.active?dungeonLink:dungeonUnlink);
            else setFocused(dungeonEdit.active?dungeonEdit:dungeonCapture);
        }
    }

    private void openRoom(int action){
        if(panel!=Panel.DUNGEON || selectedPin()==null || roomLinkArmed || roomPending)return;
        var room=action==1?dungeonTarget():null;
        if(action==1 && room==null)return;
        roomKind=room==null?1:room.getInt("kind");
        roomAction=action;
        roomPending=roomDeleteArmed=roomDetachArmed=discardArmed=false;
        panel=Panel.ROOM;
        String[] keys={"label","seen","guess","answer"};
        for(int i=0;i<roomFields.length;i++){
            roomFields[i].setValue(room==null?"":room.getString(keys[i]));
            roomFields[i].moveCursorToStart(false);
        }
        noticeUntil=0;
        controls();
        setFocused(roomFields[0]);
    }

    private boolean roomDraftSaved(){
        if(roomAction==0){
            if(roomKind!=1)return false;
            for(var field:roomFields)if(!field.getValue().isBlank())return false;
            return true;
        }
        var room=dungeonTarget();
        if(room==null || roomKind!=room.getInt("kind"))return false;
        String[] keys={"label","seen","guess","answer"};
        for(int i=0;i<roomFields.length;i++)if(!roomFields[i].getValue().strip().equals(room.getString(keys[i])))return false;
        return true;
    }

    private void sendRoom(int action){
        if(panel!=Panel.ROOM || roomPending || selectedPin()==null || action!=0 && dungeonTarget()==null)return;
        roomPending=true;
        roomDeleteArmed=roomDetachArmed=discardArmed=false;
        PacketDistributor.sendToServer(new AtlasNetwork.Room(id,view.getLong("revision"),selectedX,selectedZ,action,
            action==0?0:dungeonU,action==0?0:dungeonV,action==0?0:dungeonFloor,roomKind,
            action>=2?"":roomFields[0].getValue().strip(),action>=2?"":roomFields[1].getValue().strip(),
            action>=2?"":roomFields[2].getValue().strip(),action>=2?"":roomFields[3].getValue().strip()));
        panelControls();
        dungeonControls();
    }

    private boolean canDetachRoom(){
        if(panel!=Panel.ROOM || roomAction!=1 || roomPending || minecraft.player==null
            || !AtlasLegend.blank(minecraft.player.getOffhandItem()) || !roomDraftSaved())return false;
        var room=dungeonTarget();
        if(room!=null)for(String key:NOTE_KEYS)if(!room.getString(key).isBlank())return true;
        return false;
    }

    private void confirmRoomDetach(){
        if(!canDetachRoom())return;
        if(roomDetachArmed)sendRoom(4);
        else{roomDetachArmed=true;roomDeleteArmed=discardArmed=false;noticeUntil=0;dungeonControls();}
    }

    private void confirmRoomDelete(){
        if(panel!=Panel.ROOM || roomAction!=1 || roomPending || dungeonTarget()==null || !roomDraftSaved())return;
        if(roomDeleteArmed)sendRoom(2);
        else{roomDeleteArmed=true;roomDetachArmed=discardArmed=false;noticeUntil=0;dungeonControls();}
    }

    private CompoundTag linkSource(){return dungeonRoom(linkFromU,linkFromV,linkFromFloor);}

    private CompoundTag linkedRoom(CompoundTag from){
        if(from==null)return null;
        int[] to=from.getIntArray("to");
        return to.length==3?dungeonRoom(to[0],to[1],to[2]):null;
    }

    private boolean linkTargetChosen(){
        return dungeonTarget()!=null && (dungeonU!=linkFromU || dungeonV!=linkFromV || dungeonFloor!=linkFromFloor);
    }

    private void startOrCommitLink(){
        if(panel!=Panel.DUNGEON || roomPending || dungeonTarget()==null)return;
        if(!roomLinkArmed){
            linkFromU=dungeonU;linkFromV=dungeonV;linkFromFloor=dungeonFloor;
            roomLinkArmed=true;roomUnlinkArmed=false;
            noticeUntil=0;
            dungeonControls();
            setFocused(dungeonUnlink);
            return;
        }
        if(linkSource()==null || !linkTargetChosen())return;
        sendRoomLink(linkFromU,linkFromV,linkFromFloor,false);
    }

    private void cancelRoomLink(){
        roomLinkArmed=roomUnlinkArmed=false;
        dungeonControls();
        setFocused(dungeonLink.active?dungeonLink:dungeonCapture);
    }

    private void cancelOrClearLink(){
        if(panel!=Panel.DUNGEON || roomPending)return;
        if(roomLinkArmed){cancelRoomLink();return;}
        if(linkedRoom(dungeonTarget())==null)return;
        if(!roomUnlinkArmed){
            roomUnlinkArmed=true;
            noticeUntil=0;
            dungeonControls();
        }else sendRoomLink(dungeonU,dungeonV,dungeonFloor,true);
    }

    private void sendRoomLink(int u,int v,int floor,boolean clear){
        roomPending=true;
        roomUnlinkArmed=false;
        PacketDistributor.sendToServer(new AtlasNetwork.RoomLink(id,view.getLong("revision"),selectedX,selectedZ,
            u,v,floor,clear?0:dungeonU,clear?0:dungeonV,clear?0:dungeonFloor,clear));
        dungeonControls();
    }

    private void locateDungeon(){locateDungeon(false);}

    private void locateDungeon(boolean forRoute){
        if(panel!=Panel.DUNGEON || !dungeonLocate.active)return;
        dungeonCursor=null;
        roomPixel=-1;
        course=new int[0];
        dungeonCursorUntil=0;
        routePending=forRoute;
        roomPending=dungeonLocatePending=true;
        PacketDistributor.sendToServer(new AtlasNetwork.Room(id,view.getLong("revision"),selectedX,selectedZ,3,
            0,0,0,0,"","","",""));
        dungeonControls();
    }

    private void fitDungeon(){
        int minU=ROOM_DIAMETER,minV=ROOM_DIAMETER,maxU=-1,maxV=-1;
        for(int p:surveyed())if(AtlasSurvey.floor(p)==dungeonFloor){
            int u=AtlasSurvey.x(p)/AtlasFolio.TILE,v=AtlasSurvey.z(p)/AtlasFolio.TILE;
            minU=Math.min(minU,u);minV=Math.min(minV,v);maxU=Math.max(maxU,u);maxV=Math.max(maxV,v);
        }
        for(var point:roomsOnFloor()){
            int u=point.getInt("u")+ROOM_RADIUS,v=point.getInt("v")+ROOM_RADIUS;
            minU=Math.min(minU,u);minV=Math.min(minV,v);maxU=Math.max(maxU,u);maxV=Math.max(maxV,v);
        }
        dungeonView.fit(minU,minV,maxU,maxV);
    }

    private AtlasFolio.Cell selectedRoomCell(){
        var room=dungeonTarget();
        return room==null?null:AtlasFolio.Cell.read(room);
    }

    private boolean hidingCourse(){
        var active=currentTrip();
        var selected=selectedRoomCell();
        return active!=null && (selected==null || active.goal.equals(selected));
    }

    private boolean canCourse(){
        return panel==Panel.DUNGEON && !roomPending && !roomLinkArmed && !roomUnlinkArmed
            && (hidingCourse() || selectedRoomCell()!=null && surveyed().length>0);
    }

    private boolean surveyedFloor(int floor){
        for(int p:surveyed())if(AtlasSurvey.floor(p)==floor)return true;
        return false;
    }

    private void buildCourse(){
        var active=currentTrip();
        course=new int[0];coursePassage=null;courseTransitions=0;
        if(active==null)return;
        var goal=active.goal;
        if(dungeonRoom(goal.u(),goal.v(),goal.floor())==null){
            trip=null;
            notice=courseStatus="Цель больше не отмечена.";
            return;
        }
        int startFloor=AtlasSurvey.floor(roomPixel);
        boolean floorChanged=dungeonFloor!=startFloor;
        dungeonFloor=startFloor;
        dungeonU=goal.u();dungeonV=goal.v();
        dungeonSelected=startFloor==goal.floor();
        if(floorChanged)fitDungeon();
        var exits=new java.util.ArrayList<AtlasFloorRoute.Portal>();
        for(var tag:dungeonRooms()){
            var from=(CompoundTag)tag;
            var dest=linkedRoom(from);
            if(dest!=null){
                exits.add(new AtlasFloorRoute.Portal(AtlasFolio.Cell.read(from),
                    AtlasFolio.Cell.read(dest),from.getString("label")));
            }
        }
        int[] pixels=surveyed();
        var path=AtlasFloorRoute.find(pixels,roomPixel,goal,exits);
        if(path==null){
            notice=courseStatus=java.util.Arrays.binarySearch(pixels,roomPixel)<0?"Твой участок ещё не снят."
                :!surveyedFloor(goal.floor())?"Сначала сними этаж цели."
                :startFloor!=goal.floor()?"Нет связного пути: проверь переходы."
                :"Нет пути по снятому полу.";
        }else{
            course=path.segment();coursePassage=path.first();courseTransitions=path.transitions();
            if(coursePassage!=null){
                String direction=coursePassage.to().floor()>startFloor?"Подъём":"Спуск";
                courseStatus=course.length==1?direction+" на этаж "+signedFloor(coursePassage.to().floor())+" · открой книгу снова":
                    "До перехода: "+(course.length-1)+" бл. · этаж "+signedFloor(coursePassage.to().floor());
            }else if(course.length==1){
                courseStatus="Ты у цели.";
                trip=null;
            }else courseStatus="Маршрут по этажу: "+(course.length-1)+" бл.";
            notice=courseStatus;
        }
    }

    private static String signedFloor(int floor){return floor>0?"+"+floor:Integer.toString(floor);}

    private void plotCourse(){
        if(!canCourse())return;
        if(hidingCourse()){
            trip=null;
            course=new int[0];coursePassage=null;courseTransitions=0;courseStatus="";
            notice="Маршрут скрыт.";
        }else{
            var connection=minecraft.getConnection();
            var goal=selectedRoomCell();
            if(connection==null || goal==null)return;
            trip=new Trip(id,new java.lang.ref.WeakReference<>(connection),selectedX,selectedZ,goal);
            courseStatus="Ищу маршрут…";coursePassage=null;courseTransitions=0;
            if(roomPixel>=0 && System.currentTimeMillis()<dungeonCursorUntil)buildCourse();
            else{locateDungeon(true);return;}
        }
        noticeUntil=System.currentTimeMillis()+3600;
        dungeonControls();
    }

    private void jumpDungeonLink(){
        if(panel!=Panel.DUNGEON || !dungeonJump.active)return;
        var target=linkedRoom(dungeonTarget());
        if(target==null)return;
        chooseDungeonRoom(target);
        setFocused(dungeonEdit.active?dungeonEdit:dungeonCapture);
    }

    private void dungeonControls(){
        if(dungeonUnlink==null)return;
        boolean map=panel==Panel.DUNGEON,editor=panel==Panel.ROOM;
        dungeonPreviousFloor.visible=dungeonNextFloor.visible=dungeonCapture.visible=dungeonEdit.visible=dungeonLocate.visible=map;
        dungeonFind.visible=dungeonSurvey.visible=dungeonFit.visible=dungeonCourse.visible=map;
        dungeonFit.active=map && !roomPending;
        dungeonCourse.active=canCourse();
        dungeonCourse.setMessage(Component.literal(hidingCourse()?"Скрыть":"Маршрут"));
        dungeonFind.active=map && !roomPending && !roomLinkArmed && !roomUnlinkArmed && !dungeonRooms().isEmpty();
        var mark=map?selectedPin():null;
        boolean hasPlan=mark!=null && mark.contains("folio",Tag.TAG_COMPOUND);
        dungeonLocate.active=hasPlan && !roomPending && !roomLinkArmed && !roomUnlinkArmed;
        dungeonSurvey.active=map && mark!=null && !roomPending && !roomLinkArmed && !roomUnlinkArmed;
        dungeonSurvey.setMessage(Component.literal(surveyActive()?"Стоп":"Снять план"));
        dungeonPreviousFloor.active=dungeonNextFloor.active=false;
        if(map){
            var floors=dungeonFloors();
            for(int i=0;i<floors.length;i++)if(floors[i]){
                if(i-ROOM_RADIUS<dungeonFloor)dungeonPreviousFloor.active=true;
                if(i-ROOM_RADIUS>dungeonFloor)dungeonNextFloor.active=true;
            }
        }
        dungeonCapture.active=!roomLinkArmed && !roomPending && selectedPin()!=null;
        dungeonEdit.active=!roomLinkArmed && !roomPending && dungeonTarget()!=null;
        var destination=map?linkedRoom(dungeonTarget()):null;
        dungeonJump.visible=destination!=null;
        dungeonJump.active=destination!=null && !roomPending && !roomLinkArmed && !roomUnlinkArmed;
        dungeonLink.visible=dungeonUnlink.visible=map;
        dungeonLink.active=map && !roomPending && dungeonTarget()!=null && (!roomLinkArmed || linkTargetChosen());
        dungeonUnlink.active=map && !roomPending && (roomLinkArmed || linkedRoom(dungeonTarget())!=null);
        dungeonLink.setMessage(Component.literal(roomLinkArmed?
            linkedRoom(linkSource())!=null?"Заменить":"Связать":"Проход"));
        dungeonUnlink.setMessage(Component.literal(roomLinkArmed?"Отмена":roomUnlinkArmed?"Убрать?":"Убрать связь"));
        roomSave.visible=editor;
        roomSave.active=editor && !roomPending && selectedPin()!=null && (roomAction==0 || dungeonTarget()!=null);
        roomDetach.visible=roomDelete.visible=editor && roomAction==1;
        roomDetach.active=canDetachRoom();
        if(!roomDetach.active)roomDetachArmed=false;
        roomDetach.setMessage(Component.literal(roomDetachArmed?"Вынести?":"Вынести"));
        roomDelete.active=roomDelete.visible && !roomPending && dungeonTarget()!=null && roomDraftSaved();
        roomDelete.setMessage(Component.literal(roomDeleteArmed?"Стереть?":"Стереть"));
        for(var mode:roomKinds){mode.visible=editor;mode.active=!roomPending;}
        for(var field:roomFields){field.visible=editor;field.setEditable(!roomPending);}
    }

    private int dungeonCell(){return dungeonLayout.cell();}
    private int dungeonLeft(){return dungeonLayout.grid().x();}
    private int dungeonTop(){return dungeonLayout.grid().y();}
    private int dungeonExtent(){return dungeonLayout.grid().width();}
    private int dungeonPixel(int tile,boolean x){return dungeonView.tileEdge(tile,dungeonExtent(),x);}
    private int dungeonTile(double p,boolean x){return dungeonView.tile(p,dungeonExtent(),x);}
    private boolean overDungeon(double mx,double my){
        return mx>=dungeonLeft() && mx<dungeonLeft()+dungeonExtent()
            && my>=dungeonTop() && my<dungeonTop()+dungeonExtent();
    }
    private void ensureRoomVisible(int u,int v){dungeonView.reveal(u,v);}
    private void zoomDungeon(boolean in,double mx,double my){
        dungeonView.zoom(in,(mx-dungeonLeft())/dungeonExtent(),(my-dungeonTop())/dungeonExtent());
    }

    private void initSearchReview(String draft){
        searchQuery=addRenderableWidget(new EditBox(font,panelX+12,panelY+24,panelWidth-55,18,Component.literal("Поиск меток")));
        searchQuery.setMaxLength(64);
        searchQuery.setHint(Component.literal("Подпись или тип метки"));
        searchQuery.setValue(draft);
        searchQuery.setResponder(ignored->filterSearch(true));
        searchClear=action(panelX+panelWidth-39,panelY+25,27,"×",b->{searchQuery.setValue("");setFocused(searchQuery);},COPY);
        searchSchemes=action(panelX+panelWidth-109,panelY+44,97,"Только схемы",b->{
            schemesOnly=!schemesOnly;
            filterSearch(true);
            setFocused(searchQuery);
        },LINK);
        searchKindButton=action(panelX+panelWidth-192,panelY+44,80,"Все типы",b->{
            searchKind=(searchKind+1)%(dungeonSearch?ROOM_TYPES.length:NAMES.length);
            filterSearch(true);
        },SEA);
        searchKindButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Нажми, чтобы показать только метки выбранного типа")));
        searchSchemes.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Список схем данжей этой книги. Поиск только по названиям меток.")));
        searchClear.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Очистить запрос")));
        for(int i=0;i<SEARCH_ROWS;i++){
            int row=i;
            searchResults[i]=action(panelX+12,panelY+62+18*i,panelWidth-24,"",b->acceptSearch(searchFirst+row),SEA);
        }
        int footer=panelY+panelHeight-23;
        searchPrev=action(panelX+12,footer,24,"‹",b->moveSearch(-searchRows),SEA);
        searchNext=action(panelX+39,footer,24,"›",b->moveSearch(searchRows),SEA);
        searchPrev.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Предыдущие метки")));
        searchNext.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Следующие метки")));

        int reviewWidth=panelWidth-24-82-8;
        int editWidth=Math.min(71,Math.max(39,(reviewWidth-4)*2/5));
        int printWidth=Math.max(26,reviewWidth-editWidth-4);
        reviewConfirm=action(panelX+12,footer,printWidth,"Печатать",b->confirmReview(false),WAX);
        reviewEdit=action(panelX+16+printWidth,footer,editWidth,"Черновик",b->confirmReview(true),SEA);
        reviewEdit.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Снять копию и открыть её для правки. Оригинал останется во второй руке.")));
        int notesWidth=(panelWidth-26)/2;
        int optionsY=panelY+AtlasLayout.copyOptionsY(panelHeight);
        reviewNotes=action(panelX+12,optionsY,notesWidth,"Без записей",b->toggleReviewNotes(),SEA);
        reviewNotes.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Какие записи уйдут вместе с метками. Нажми, чтобы сменить состав.")));
        reviewFolios=action(panelX+14+notesWidth,optionsY,panelWidth-26-notesWidth,"Схемы данжей: нет",b->toggleReviewFolios(),LINK);
        reviewFolios.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Включать схемы только выбранных наземных меток; записи ограничивает выбранный режим")));
        filterSearch(false);
    }

    private void openSearch(){openSearch(false);}

    private void openSearch(boolean onlySchemes){
        if(panel!=Panel.NONE && panel!=Panel.DUNGEON)return;
        if(!editing() || panel==Panel.DUNGEON && !dungeonFind.active)return;
        dungeonSearch=panel==Panel.DUNGEON;
        schemesOnly=onlySchemes && !dungeonSearch;
        searchKind=0;
        searchQuery.setHint(Component.literal(dungeonSearch?"Подпись или тип точки":"Подпись или тип метки"));
        panel=Panel.SEARCH;
        searchQuery.setValue("");
        filterSearch(true);
        controls();
        setFocused(searchQuery);
    }

    private void filterSearch(boolean reset){
        searchHits.clear();
        if(searchQuery!=null && !sealed()){
            var query=searchQuery.getValue();
            for(var tag:dungeonSearch?dungeonRooms():original()){
                var pin=(CompoundTag)tag;
                if(!dungeonSearch && schemesOnly && !pin.contains("folio",Tag.TAG_COMPOUND))continue;
                if(searchKind!=0 && searchKind!=pin.getInt("kind"))continue;
                if(AtlasSearch.matches(query,pin.getString("label"),
                    dungeonSearch?ROOM_TYPES[pin.getInt("kind")]:NAMES[pin.getInt("kind")]))searchHits.add(pin);
            }
            if(dungeonSearch)searchHits.sort(java.util.Comparator
                .comparingInt((CompoundTag room)->room.getInt("floor")).thenComparingInt(room->room.getInt("v"))
                .thenComparingInt(room->room.getInt("u")));
        }
        if(reset)searchIndex=searchFirst=0;
        locateSearchRow();
        searchReviewControls();
    }

    private void locateSearchRow(){
        searchIndex=Math.clamp(searchIndex,0,Math.max(0,searchHits.size()-1));
        if(searchIndex<searchFirst)searchFirst=searchIndex;
        if(searchIndex>=searchFirst+searchRows)searchFirst=searchIndex-searchRows+1;
        searchFirst=Math.clamp(searchFirst,0,Math.max(0,searchHits.size()-searchRows));
    }

    private void moveSearch(int amount){
        if(panel!=Panel.SEARCH || searchHits.isEmpty())return;
        searchIndex=Math.clamp(searchIndex+amount,0,searchHits.size()-1);
        locateSearchRow();
        searchReviewControls();
        if(getFocused()!=searchQuery)setFocused(searchResults[searchIndex-searchFirst]);
    }

    private String markName(CompoundTag pin){
        String title=pin.getString("label"),type=NAMES[pin.getInt("kind")];
        return title.isBlank()?type:title+" · "+type;
    }

    private void acceptSearch(int index){
        if(panel!=Panel.SEARCH || index<0 || index>=searchHits.size())return;
        var pin=searchHits.get(index);
        if(dungeonSearch){
            closePanel();
            chooseDungeonRoom(pin);
            setFocused(dungeonEdit);
            return;
        }
        boolean openScheme=schemesOnly && pin.contains("folio",Tag.TAG_COMPOUND);
        select(pin.getInt("x"),pin.getInt("z"));
        if(span>32)span=16;
        centre(selectedX,selectedZ);
        closePanel();
        if(openScheme)openDungeon();
        else if(linkedNotes.active)setFocused(linkedNotes);
    }

    private void openReview(){
        updateArea();
        if(!printing || comparing || !print.active || panel!=Panel.NONE)return;
        var clip=new AtlasLibrary.Clip(firstX,firstZ,span,mask & areaPins);
        discardPreview();
        reviewSecretsArmed=false;
        review=countReview(clip,view.getLong("revision"),known,noteMode,false);
        panel=Panel.REVIEW;
        noticeUntil=0;
        controls();
        setFocused(panelBack);
    }

    private CopyReview countReview(AtlasLibrary.Clip clip,long revision,int known,int mode,boolean includeFolios){
        int seen=0,guess=0,answer=0,links=0,rooms=0,surveyBlocks=0,availablePlans=0;
        var selected=new java.util.HashSet<Integer>();
        var source=original();
        for(int i=0;i<source.size();i++)if(clip.includes(i,source.getCompound(i)))selected.add(pinCell(source.getCompound(i)));
        for(int i=0;i<source.size();i++){
            var pin=source.getCompound(i);
            if(!clip.includes(i,pin))continue;
            if(mode!=0 && pin.contains("seen",Tag.TAG_STRING))seen++;
            if((mode==1 || mode==2) && pin.contains("guess",Tag.TAG_STRING))guess++;
            if(mode==2 && pin.contains("answer",Tag.TAG_STRING))answer++;
            if(mode!=0 && pin.contains("ref",Tag.TAG_INT) && selected.contains(pin.getInt("ref")))links++;
            var folio=pin.getCompound("folio").getList("rooms",Tag.TAG_COMPOUND);
            int surveyed=pin.getCompound("folio").getIntArray(AtlasSurvey.KEY).length;
            if(!folio.isEmpty() || surveyed>0)availablePlans++;
            if(includeFolios){
                rooms+=folio.size();
                surveyBlocks+=surveyed;
                if(mode!=0)for(var item:folio){
                    var room=(CompoundTag)item;
                    if(room.contains("seen",Tag.TAG_STRING))seen++;
                    if((mode==1 || mode==2) && room.contains("guess",Tag.TAG_STRING))guess++;
                    if(mode==2 && room.contains("answer",Tag.TAG_STRING))answer++;
                }
            }
        }
        return new CopyReview(clip,revision,known,mode,seen,guess,answer,links,rooms,surveyBlocks,availablePlans,includeFolios);
    }

    private void toggleReviewFolios(){
        if(panel!=Panel.REVIEW || review==null || !reviewFolios.active)return;
        reviewSecretsArmed=false;
        review=countReview(review.clip,review.revision,review.known,review.mode,!review.includeFolios);
        searchReviewControls();
    }

    private void toggleReviewNotes(){
        if(panel!=Panel.REVIEW || review==null || !reviewNotes.active)return;
        int next=switch(review.mode){case 0->3;case 3->1;case 1->2;default->0;};
        noteMode=next;
        reviewSecretsArmed=false;
        noticeUntil=0;
        review=countReview(review.clip,review.revision,review.known,next,review.includeFolios);
        searchReviewControls();
    }

    private boolean canConfirmReview(){
        return panel==Panel.REVIEW && review!=null && !reviewPending && printing && !comparing
                && view.getLong("revision")==review.revision && minecraft.player!=null
                && AtlasItem.clean(minecraft.player.getOffhandItem());
    }

    private void confirmReview(boolean editAfter){
        if(!canConfirmReview())return;
        if(review.answer>0 && (!reviewSecretsArmed || reviewArmedEdit!=editAfter)){
            reviewSecretsArmed=true;
            reviewArmedEdit=editAfter;
            reviewArmedAt=System.currentTimeMillis();
            noticeUntil=0;
            searchReviewControls();
            return;
        }
        if(review.answer>0 && System.currentTimeMillis()-reviewArmedAt<350)return;
        reviewSecretsArmed=false;
        reviewPending=true;
        int mode=review.mode | (editAfter?AtlasNetwork.EDIT_COPY:0);
        PacketDistributor.sendToServer(new AtlasNetwork.Print(id,review.revision,review.clip,false,mode,review.includeFolios));
        searchReviewControls();
    }

    private void searchReviewControls(){
        if(reviewFolios==null)return;
        boolean search=panel==Panel.SEARCH;
        searchQuery.visible=searchClear.visible=searchPrev.visible=searchNext.visible=search;
        searchSchemes.visible=search && !dungeonSearch;
        searchKindButton.visible=search;
        searchKindButton.setMessage(Component.literal(shortLabel(searchKind==0?"Все типы":
            (dungeonSearch?ROOM_TYPES:NAMES)[searchKind],searchKindButton.getWidth()-8)));
        searchSchemes.setMessage(Component.literal(schemesOnly?"Все метки":"Только схемы"));
        searchClear.active=!searchQuery.getValue().isBlank();
        searchPrev.active=searchIndex>0;
        searchNext.active=searchIndex+1<searchHits.size();
        for(int i=0;i<SEARCH_ROWS;i++){
            int index=searchFirst+i;
            Button row=searchResults[i];
            row.visible=search && i<searchRows && index<searchHits.size();
            if(row.visible){
                var result=searchHits.get(index);
                String label=result.getString("label");
                String mark=dungeonSearch?"Этаж "+result.getInt("floor")+" · "+ROOM_TYPES[result.getInt("kind")]
                    +(label.isBlank()?"":" · "+label):markName(result)
                        +(result.contains("folio",Tag.TAG_COMPOUND)?" · Схема":"");
                String prefix=index==searchIndex?"› ":"";
                row.setMessage(Component.literal(prefix+font.plainSubstrByWidth(mark,row.getWidth()-18)));
                row.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(mark)));
            }
        }
        reviewConfirm.visible=reviewFolios.visible=reviewEdit.visible=reviewNotes.visible=panel==Panel.REVIEW;

        reviewConfirm.active=reviewEdit.active=canConfirmReview();
        reviewNotes.active=reviewNotes.visible && review!=null && !reviewPending
            && view.getLong("revision")==review.revision;
        if(review!=null)reviewNotes.setMessage(Component.literal(shortLabel(COPY_LABELS[review.mode],reviewNotes.getWidth()-9)));
        reviewFolios.active=reviewFolios.visible && review!=null && !reviewPending && review.availablePlans>0
                && view.getLong("revision")==review.revision;
        String printName=review!=null && review.answer>0?(reviewSecretsArmed && !reviewArmedEdit?"Да, раскрыть":"С разгадками…"):"Печатать";
        reviewConfirm.setMessage(Component.literal(shortLabel(printName,reviewConfirm.getWidth()-7)));
        reviewEdit.setMessage(Component.literal(shortLabel(reviewSecretsArmed && reviewArmedEdit?"Создать":"Черновик",reviewEdit.getWidth()-6)));
        String planLabel=review==null || review.availablePlans==0?"Нет схем":review.includeFolios?"Схемы: с копией":"Схемы: не отдавать";
        reviewFolios.setMessage(Component.literal(shortLabel(planLabel,reviewFolios.getWidth()-9)));
    }

    private static String contrastLabel(){return highContrast?"Ч/Б: да":"Ч/Б: нет";}

    private void toggleContrast(){
        highContrast=!highContrast;
        chart.close();
        chart=new AtlasPaper(view.getByteArray("terrain"),null,view.getByteArray("heightRaw"),highContrast);
        discardPreview();
        AtlasPreferences.save(minecraft.gameDirectory.toPath(),highContrast);
        controls();
    }

    private void openNotes(){
        var pin=selectedPin();
        if(pin==null || !editing())return;
        String label=pin.getString("label");
        panelTitle=label.isBlank()?NAMES[pin.getInt("kind")]:label;
        panel=Panel.NOTES;
        loadNoteDraft(pin);
        noticeUntil=0;
        controls();
        setFocused(noteFields[0]);
    }

    private void loadNoteDraft(CompoundTag pin){
        refDraft=pinReference(pin);
        for(int i=0;i<noteFields.length;i++){
            noteFields[i].setValue(pin==null?"":pin.getString(NOTE_KEYS[i]));
            noteFields[i].moveCursorToStart(false);
        }
    }

    private void openLegend(){
        if(!editing())return;
        panel=heldLegend()==null?Panel.LEGEND:Panel.LEGEND_READ;
        legendPage=0;
        noticeUntil=0;
        controls();
        setFocused(panel==Panel.LEGEND?legendFields[0]:panelBack);
    }

    // A personal legend is displayed from the locally held physical item only.
    private WrittenBookContent heldLegend(){
        if(minecraft==null || minecraft.player==null)return null;
        var stack=minecraft.player.getOffhandItem();
        var content=stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if(!stack.is(Items.WRITTEN_BOOK) || content==null || content.pages().isEmpty()
                || !content.author().equals(AtlasLegend.AUTHOR)
                || !content.title().raw().equals(AtlasLegend.TITLE))return null;
        return content;
    }

    private boolean unsavedDraft(){
        return panel==Panel.NOTES && !detachPending && !draftIsSaved(selectedPin())
            || panel==Panel.LEGEND && !legendText().isBlank()
            || panel==Panel.ROOM && !roomPending && !roomDraftSaved();
    }

    private void requestClosePanel(){
        if(unsavedDraft() && !discardArmed){
            discardArmed=true;
            detachArmed=false;
            panelControls();
            setFocused(panelBack);
        }else closePanel();
    }

    private void closePanel(){
        Panel from=panel;
        if(from==Panel.SEARCH && dungeonSearch){
            dungeonSearch=false;
            panel=Panel.DUNGEON;
            controls();
            setFocused(dungeonFind.active?dungeonFind:dungeonCapture);
            return;
        }
        if(from==Panel.ROOM){
            panel=Panel.DUNGEON;
            roomPending=roomDeleteArmed=roomDetachArmed=discardArmed=false;
            noticeUntil=0;
            controls();
            setFocused(dungeonEdit.active?dungeonEdit:dungeonCapture);
            return;
        }
        panel=Panel.NONE;
        dungeonCursor=null;
        roomPixel=-1;
        course=new int[0];
        dungeonDragging=false;
        roomLinkArmed=roomUnlinkArmed=roomPending=dungeonLocatePending=routePending=false;
        detachArmed=detachPending=reviewPending=discardArmed=false;
        review=null;
        eraseMark=null;
        eraseMarkPending=false;
        if(from==Panel.LEGEND || from==Panel.LEGEND_READ)
            for(var field:legendFields)field.setValue("");
        noticeUntil=0;
        controls();
        Button focus=switch(from){
            case NOTES->linkedNotes;
            case LEGEND,LEGEND_READ->legendBook;
            case SEARCH->searchOpen;
            case REVIEW->print;
            case DUNGEON->dungeon;
            case ERASE_MARK->erase;
            default->null;
        };
        setFocused(focus!=null && focus.visible && focus.active?focus:null);
    }

    private String legendText(){
        return java.util.Arrays.stream(legendFields).map(EditBox::getValue).map(String::strip)
            .filter(value->!value.isEmpty()).collect(java.util.stream.Collectors.joining("\n"));
    }

    private static int pinCell(CompoundTag pin){return pin.getInt("z")*WORLD+pin.getInt("x");}
    private static int pinReference(CompoundTag pin){
        return pin!=null && pin.contains("ref",Tag.TAG_INT)?pin.getInt("ref"):-1;
    }

    private CompoundTag referencedPin(){
        if(refDraft<0)return null;
        for(var tag:original()){
            var pin=(CompoundTag)tag;
            if(pinCell(pin)==refDraft)return pin;
        }
        return null;
    }

    private void turnPanel(int step){
        if(panel==Panel.LEGEND_READ){
            var legend=heldLegend();
            if(legend!=null)legendPage=Math.clamp(legendPage+step,0,legend.pages().size()-1);
            panelControls();
        }else chooseLink(step);
    }

    private void chooseLink(int step){
        detachArmed=discardArmed=false;
        var options=new java.util.ArrayList<Integer>();
        options.add(-1);
        int source=selectedZ*WORLD+selectedX;
        for(var tag:original()){
            int cell=pinCell((CompoundTag)tag);
            if(cell!=source)options.add(cell);
        }
        int index=options.indexOf(refDraft);
        if(index<0)index=0;
        refDraft=options.get(Math.floorMod(index+step,options.size()));
        panelControls();
    }

    private boolean draftIsSaved(CompoundTag pin){
        if(pin==null || pinReference(pin)!=refDraft)return false;
        for(int i=0;i<noteFields.length;i++)
            if(!noteFields[i].getValue().strip().equals(pin.getString(NOTE_KEYS[i])))return false;
        return true;
    }

    private void jumpToLink(){
        var target=referencedPin();
        if(target==null || !draftIsSaved(selectedPin()))return;
        select(target.getInt("x"),target.getInt("z"));
        if(span>32)span=16;
        centre(selectedX,selectedZ);
        openNotes();
    }

    private boolean canDetach(){
        if(panel!=Panel.NOTES || detachPending || minecraft.player==null || !AtlasLegend.blank(minecraft.player.getOffhandItem()))return false;
        var pin=selectedPin();
        if(!draftIsSaved(pin))return false;
        for(String key:NOTE_KEYS)if(!pin.getString(key).isBlank())return true;
        return false;
    }

    private void updateDetach(){
        if(panelDetach==null)return;
        panelDetach.visible=panel==Panel.NOTES;
        panelDetach.active=canDetach();
        if(!panelDetach.active)detachArmed=false;
        String label=detachArmed?"Отдать?":"Вынести";
        if(!panelDetach.getMessage().getString().equals(label))panelDetach.setMessage(Component.literal(label));
    }

    private void detachNotes(){
        if(!canDetach()){
            updateDetach();
            return;
        }
        discardArmed=false;
        if(!detachArmed){
            detachArmed=true;
            noticeUntil=0;
        }else{
            detachArmed=false;
            detachPending=true;
            PacketDistributor.sendToServer(new AtlasNetwork.Detach(id,view.getLong("revision"),selectedX,selectedZ));
        }
        panelControls();
    }

    private void panelControls(){
        if(panelSave==null || linkJump==null)return;
        updateDetach();
        for(var field:noteFields){
            field.visible=panel==Panel.NOTES;
            field.setEditable(!detachPending);
        }
        for(var field:legendFields)field.visible=panel==Panel.LEGEND;
        panelSave.visible=panel==Panel.NOTES || panel==Panel.LEGEND;
        panelBack.visible=panel!=Panel.NONE;
        if(!unsavedDraft())discardArmed=false;
        panelBack.setMessage(Component.literal(panel==Panel.ERASE_MARK?(eraseMarkPending?"Закрыть":"Отмена"):discardArmed?"Не сохранять":"Назад"));
        markEraseConfirm.visible=panel==Panel.ERASE_MARK;
        markEraseConfirm.active=canEraseMark();
        markEraseConfirm.setMessage(Component.literal(eraseMarkPending?"Стираю…":"Стереть метку"));
        linkPrev.visible=linkNext.visible=panel==Panel.NOTES || panel==Panel.LEGEND_READ;
        linkJump.visible=panel==Panel.NOTES;
        boolean reading=panel==Panel.LEGEND_READ;
        var legend=reading?heldLegend():null;
        if(legend!=null)legendPage=Math.clamp(legendPage,0,legend.pages().size()-1);
        linkPrev.active=reading?legendPage>0:!detachPending && original().size()>1;
        linkNext.active=reading?legend!=null && legendPage+1<legend.pages().size():!detachPending && original().size()>1;
        linkPrev.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(reading?"Предыдущий лист":"Предыдущая метка")));
        linkNext.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(reading?"Следующий лист":"Следующая метка")));
        linkJump.active=!detachPending && referencedPin()!=null && draftIsSaved(selectedPin());
        linkJump.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(linkJump.active?
            "Перейти к связанной метке":"Сначала запиши изменения")));
        panelSave.setMessage(Component.literal(panel==Panel.LEGEND?"Сделать книгу":"Записать"));
        if(panel==Panel.NOTES)panelSave.active=!detachPending && selectedPin()!=null;
        else if(panel==Panel.LEGEND){
            String text=legendText();
            panelSave.active=minecraft.player!=null && AtlasLegend.blank(minecraft.player.getOffhandItem())
                && !text.isBlank() && text.length()<=AtlasLegend.MAX_TEXT;
        }
    }

    private void savePanel(){
        if(!panelSave.active)return;
        discardArmed=false;
        panelControls();
        long revision=view.getLong("revision");
        if(panel==Panel.NOTES && selectedPin()!=null){
            PacketDistributor.sendToServer(new AtlasNetwork.Annotate(id,revision,selectedX,selectedZ,
                noteFields[0].getValue().strip(),noteFields[1].getValue().strip(),noteFields[2].getValue().strip(),refDraft));
        }else if(panel==Panel.LEGEND){
            PacketDistributor.sendToServer(new AtlasNetwork.Legend(id,revision,legendText()));
        }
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
                !id.equals(AtlasItem.id(player.getMainHandItem()))){onClose();return;}
        if(panel==Panel.LEGEND_READ && heldLegend()==null)closePanel();
        else if(panel==Panel.LEGEND && heldLegend()!=null){
            panel=Panel.LEGEND_READ;
            legendPage=0;
            controls();
            setFocused(panelBack);
        }else if(panel==Panel.LEGEND)panelControls();
        else if(panel==Panel.NOTES)updateDetach();
        else if(panel==Panel.REVIEW)searchReviewControls();
        else if(panel==Panel.ROOM)dungeonControls();
        else if(panel==Panel.DUNGEON && dungeonCourse.active && !canCourse())dungeonCourse.active=false;
    }
    @Override public void removed(){
        discardPreview();
        if(chart!=null){chart.close();chart=null;}
        super.removed();
    }
    private static boolean enterKey(int key){return key==257 || key==335;}

    private void moveMapSelection(int step){
        var list=original();
        if(list.isEmpty())return;
        int index=step>0?-1:list.size();
        for(int i=0;i<list.size();i++){
            var pin=list.getCompound(i);
            if(pin.getInt("x")==selectedX && pin.getInt("z")==selectedZ){index=i;break;}
        }
        var mark=list.getCompound(Math.clamp(index+step,0,list.size()-1));
        select(mark.getInt("x"),mark.getInt("z"));
        if(span>32)span=16;
        centre(selectedX,selectedZ);
    }

    private void moveMapCursor(int key){
        int nextX=Math.clamp(selectedX+(key==262?1:key==263?-1:0),0,WORLD-1);
        int nextZ=Math.clamp(selectedZ+(key==264?1:key==265?-1:0),0,WORLD-1);
        select(nextX,nextZ);
        if(span>32){span=16;centre(nextX,nextZ);return;}
        if(nextX<firstX || nextX>=firstX+span || nextZ<firstZ || nextZ>=firstZ+span)centre(nextX,nextZ);
    }

    private void moveCopySelection(int step){
        updateArea();
        if(count==0)return;
        copyRow=Math.clamp((copyRow<0?(step>0?-1:count):copyRow)+step,0,count-1);
        if(copyRow<scroll)scroll=copyRow;
        if(copyRow>=scroll+rows())scroll=copyRow-rows()+1;
        setFocused(null);
    }

    @Override public boolean keyPressed(int key,int scan,int mods){
        boolean enter=enterKey(key),activate=enter || key==32;
        var focus=getFocused();
        if(activate && activationDown)return true;
        if(key==256 && dismissDown)return true;
        if(activate && focus instanceof Button)activationDown=true;
        if(panel==Panel.SEARCH){
            if(key==256){dismissDown=true;closePanel();return true;}
            if(key==264 || key==265){moveSearch(key==264?1:-1);return true;}
            if(enter && focus==searchQuery){
                activationDown=true;
                acceptSearch(searchIndex);
                return true;
            }
            return super.keyPressed(key,scan,mods);
        }
        if(panel==Panel.DUNGEON && (mods&3)==3 && key==68 && !roomPending){
            closePanel();
            openSearch(true);
            return true;
        }
        if(panel!=Panel.NONE){
            if(key==256){
                if(!dismissDown){
                    dismissDown=true;
                    if(panel==Panel.DUNGEON && (roomLinkArmed || roomUnlinkArmed))cancelRoomLink();
                    else requestClosePanel();
                }
                return true;
            }
            if(panel==Panel.DUNGEON && key==70 && (mods&2)!=0){
                openSearch();
                return true;
            }
            if(panel==Panel.DUNGEON && key==74 && mods==0){
                if(!jumpDown){jumpDown=true;jumpDungeonLink();}
                return true;
            }
            if(panel==Panel.DUNGEON && (key==61 || key==45 || key==334 || key==333)){
                zoomDungeon(key==61 || key==334,dungeonLeft()+dungeonExtent()/2.,dungeonTop()+dungeonExtent()/2.);
                return true;
            }
            if(panel==Panel.DUNGEON && key==86 && mods==0){fitDungeon();return true;}
            if(panel==Panel.DUNGEON && (mods&1)!=0 && key>=262 && key<=265){
                dungeonView.nudge(key==262?2:key==263?-2:0,key==264?2:key==265?-2:0);
                return true;
            }
            if(panel==Panel.DUNGEON && key==268){
                locateDungeon();
                return true;
            }
            if(panel==Panel.DUNGEON && key>=262 && key<=265){
                if(key==264 || key==265)shiftDungeonFloor(key==265?1:-1);
                else moveDungeonRoom(key==262?1:-1);
                if(roomLinkArmed && dungeonLink.active)setFocused(dungeonLink);
                else if(dungeonEdit.active)setFocused(dungeonEdit);
                return true;
            }
            if(roomUnlinkArmed && focus!=dungeonUnlink){roomUnlinkArmed=false;dungeonControls();}
            if(roomDeleteArmed && focus!=roomDelete){roomDeleteArmed=roomDetachArmed=false;dungeonControls();}
            if(roomDetachArmed && focus!=roomDetach){roomDetachArmed=false;dungeonControls();}
            if(detachArmed && focus!=panelDetach){
                detachArmed=false;
                updateDetach();
            }
            return super.keyPressed(key,scan,mods);
        }
        if(key==70 && mods==0 && focus!=label && editing()){
            if(!foldDown){foldDown=true;toggleFold();}
            return true;
        }
        if(folded){
            if(key==256){
                if(!dismissDown){dismissDown=true;if(waitingForSpot())onClose();else toggleFold();}
                return true;
            }
            return super.keyPressed(key,scan,mods);
        }
        if((mods&2)!=0 && key==70 && editing()){
            openSearch();
            return true;
        }
        if((mods&3)==3 && key==68 && editing()){
            openSearch(true);
            return true;
        }
        if((mods&2)!=0 && key==68 && editing() && selectedPin()!=null){
            openDungeon();
            return true;
        }
        boolean typing=focus instanceof EditBox;
        if(key==72 && !typing && (mods&(2|4|8))==0){
            if(!contrastDown){contrastDown=true;toggleContrast();}
            return true;
        }
        if((printing || guiding) && key==256){dismissDown=true;prepare(false);return true;}
        if(printing && (key==264 || key==265)){
            moveCopySelection(key==264?1:-1);
            return true;
        }
        if(printing && key==32 && copyRow>=0 && focus==null){
            updateArea();
            if(copyRow>=0 && copyRow<count){
                activationDown=true;
                mask^=areaPins & (1<<pinAt(copyRow));
                return true;
            }
        }
        if(key==258)copyRow=-1;
        if(editing() && !typing){
            if(key==261 && mods==0 && selectedPin()!=null){openMarkErase();return true;}
            if((mods&1)!=0 && key>=262 && key<=265){moveMapCursor(key);return true;}
            if(key>=49 && key<=53){kind=key-48;return true;}
            if(focus==null && (key==264 || key==265)){
                moveMapSelection(key==264?1:-1);
                return true;
            }
            if(focus==null && enter && linkedNotes.active){activationDown=true;openNotes();return true;}
        }
        if(editing() && enter && label.isFocused() && save.active){
            activationDown=true;
            send(kind);
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    @Override public boolean keyReleased(int key,int scan,int mods){
        if(enterKey(key) || key==32)activationDown=false;
        if(key==256)dismissDown=false;
        if(key==74)jumpDown=false;
        if(key==72)contrastDown=false;
        if(key==70)foldDown=false;
        return super.keyReleased(key,scan,mods);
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
        if(panel==Panel.DUNGEON && overDungeon(mx,my) && dy!=0){
            zoomDungeon(dy>0,mx,my);
            return true;
        }
        if(panel==Panel.SEARCH && mx>=panelX && mx<panelX+panelWidth && my>=panelY && my<panelY+panelHeight){
            moveSearch(dy<0?1:-1);
            return true;
        }
        if(panel!=Panel.NONE)return super.mouseScrolled(mx,my,dx,dy);
        if(over(mx,my)){zoom(dy>0,mx,my);return true;}
        if(mx>=side && mx<side+116 && my>=listTop() && my<y+size){
            scroll=Math.clamp(scroll+(dy<0?1:-1),0,Math.max(0,listSize()-rows()));
            return true;
        }
        return super.mouseScrolled(mx,my,dx,dy);
    }
    private int listTop(){return y+(printing?(comparing?70:73):(sealed()?111:124));}
    private int listSize(){return printing?count:pins().size();}
    private int pinAt(int i){return printing?inFrame[i]:i;}
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(panel!=Panel.NONE){
            if(panel==Panel.DUNGEON && button==1 && overDungeon(mx,my)){
                dungeonDragging=true;dragOriginX=mx;dragOriginY=my;
                dragStartU=dungeonView.u();dragStartV=dungeonView.v();
                return true;
            }
            if(panel==Panel.DUNGEON && button==0){
                if(overDungeon(mx,my)){
                    int u=dungeonTile(mx-dungeonLeft(),true),v=dungeonTile(my-dungeonTop(),false);
                    var room=dungeonRoom(u,v,dungeonFloor);
                    if(room!=null){
                        chooseDungeonRoom(room);
                        if(roomLinkArmed && dungeonLink.active)setFocused(dungeonLink);
                        else if(dungeonEdit.active)setFocused(dungeonEdit);
                    }
                    return true;
                }
            }
            if(roomUnlinkArmed && (button!=0 || !on(dungeonUnlink,(int)mx,(int)my))){
                roomUnlinkArmed=false;
                dungeonControls();
            }
            if(roomDetachArmed && (button!=0 || !on(roomDetach,(int)mx,(int)my))){
                roomDetachArmed=false;
                dungeonControls();
            }
            if(roomDeleteArmed && (button!=0 || !on(roomDelete,(int)mx,(int)my))){
                roomDeleteArmed=roomDetachArmed=false;
                dungeonControls();
            }
            if(discardArmed && (button!=0 || !on(panelBack,(int)mx,(int)my))){
                discardArmed=false;
                panelControls();
            }
            if(detachArmed && (button!=0 || !on(panelDetach,(int)mx,(int)my))){
                detachArmed=false;
                updateDetach();
            }
            return clickPanelWidgets(mx,my,button);
        }
        copyRow=-1;
        if(button==0 && over(mx,my)){
            dragging=true;anchorX=mx;anchorY=my;baseX=firstX;baseZ=firstZ;
            return true;
        }
        if(button==0 && !guiding && mx>=side && mx<side+116){
            if(editing() && !waitingForSpot() && my>=y+13 && my<y+30){kind=Math.min(5,1+(int)((mx-side)/24));return true;}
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
        return clickPanelWidgets(mx,my,button);
    }
    private boolean clickPanelWidgets(double mx,double my,int button){
        var before=panel;
        boolean handled=super.mouseClicked(mx,my,button);
        // Vanilla gives focus back to the clicked widget after its callback, even when
        // the callback hid it. Keep the newly opened search ready for typing and Enter.
        if(handled && before!=panel){
            if(panel==Panel.SEARCH)setFocused(searchQuery);
            else if(panel==Panel.DUNGEON && before==Panel.SEARCH)
                setFocused(dungeonEdit.active?dungeonEdit:dungeonCapture);
        }
        return handled;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(dungeonDragging && panel==Panel.DUNGEON && button==1){
            dungeonView.set(dragStartU+(int)Math.round((dragOriginX-mx)*dungeonView.span()/dungeonExtent()),
                dragStartV+(int)Math.round((dragOriginY-my)*dungeonView.span()/dungeonExtent()));
            return true;
        }
        if(dragging && button==0){
            firstX=clamp(baseX+(int)Math.round((anchorX-mx)*span/size));
            firstZ=clamp(baseZ+(int)Math.round((anchorY-my)*span/size));
            return true;
        }
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(dungeonDragging && button==1){dungeonDragging=false;return true;}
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
                    return true;
                }
                if(editing() && original().isEmpty())firstPinPlace=true;
                if(span>32){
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
                if(folded)toggleFold();
                else controls();
            }
            return true;
        }
        return super.mouseReleased(mx,my,button);
    }

    private void text(GuiGraphics g,String value,int x,int y,int colour){
        g.drawString(font,value,x,y,colour,false);
    }
    private static void pin(GuiGraphics g,int u,int v,int kind) {
        if(kind<1 || kind>=PIN_ART.length)return;
        if(highContrast){
            g.fill(u-5,v-5,u+6,v+6,0xfffcf4da);
            g.renderOutline(u-5,v-5,11,11,COVER_EDGE);
        }
        var rows=PIN_ART[kind];
        for(int i=0;i<rows.length;i++){
            String row=rows[i];
            int x=u-row.length()/2;
            for(int j=0;j<row.length();){
                char glyph=row.charAt(j);
                int end=j+1;
                while(end<row.length() && row.charAt(end)==glyph)end++;
                if(glyph!=' ')g.fill(x+j,v+i-4,x+end,v+i-3,glyph=='a'?COVER_EDGE:glyph=='b'?PINS[kind]:0xffffebba);
                j=end;
            }
        }
    }

    private static void cross(GuiGraphics g,int u,int v,int colour){
        g.fill(u-7,v,u-3,v+1,colour);
        g.fill(u+4,v,u+8,v+1,colour);
        g.fill(u,v-7,u+1,v-3,colour);
        g.fill(u,v+4,u+1,v+8,colour);
    }

    private static void brackets(GuiGraphics g,int u,int v,int r,int colour){
        g.fill(u-r,v-r,u-r+4,v-r+1,colour); g.fill(u+r-3,v-r,u+r+1,v-r+1,colour);
        g.fill(u-r,v+r,u-r+4,v+r+1,colour); g.fill(u+r-3,v+r,u+r+1,v+r+1,colour);
        g.fill(u-r,v-r,u-r+1,v-r+4,colour); g.fill(u+r,v-r,u+r+1,v-r+4,colour);
        g.fill(u-r,v+r-3,u-r+1,v+r+1,colour); g.fill(u+r,v+r-3,u+r+1,v+r+1,colour);
    }

    private int selectedReference(){
        return printing || sealed() || guiding?-1:pinReference(selectedPin());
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
                if(!highContrast && !printing && !sealed()){
                    g.fill(box.left+1,box.top,box.left+w-1,box.top+10,0xf2eee0bc);
                    g.fill(box.left,box.top+2,box.left+1,box.top+8,0xff795941);
                    g.fill(box.left+1,box.top+9,box.left+w-1,box.top+10,0xffa7885b);
                    text(g,shortName,box.left+2,box.top+1,INK);
                }else{
                    g.fill(box.left,box.top,box.left+w,box.top+10,0xdf412e21);
                    text(g,shortName,box.left+2,box.top+1,PAPER);
                }
                occupied.add(box);
                break;
            }
        }
    }
    // Connect hand-drawn waypoints in their writing order. Only visible notes enter the preview.
    private void routes(GuiGraphics g,ListTag list){
        int lastX=0,lastY=0,station=0;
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
                    g.fill(a-1,b-1,a+3,b+3,0xbbeedab0);
                    g.fill(a,b,a+2,b+2,0xff983d2d);
                }
            }
            station++;
            if(editing() && span<=48 && over(u,v)){
                String count=Integer.toString(station);
                int badgeLeft=u+8,badgeTop=v+4,badgeWidth=font.width(count)+5;
                g.fill(badgeLeft,badgeTop,badgeLeft+badgeWidth,badgeTop+10,0xffeee0bf);
                g.renderOutline(badgeLeft,badgeTop,badgeWidth,10,0xff69493e);
                text(g,count,badgeLeft+2,badgeTop+1,0xff773f31);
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
        g.fill(x-2,y-2,x+size+2,y+size+2,COVER_EDGE);
        g.renderOutline(x-2,y-2,size+4,size+4,BRASS);
        // Ink at the edges must come from the same clipped cells as the buyer's atlas.
        project(on(seal,mx,my) && seal.active);
        boolean clipPreview=printing && (secretPreview || comparing || span<WORLD);
        if(clipPreview && !dragging && preview==null){
            // Preview the exact clipped terrain and relief. A sealed path receives no landscape.
            byte[] own=view.getByteArray("terrain");
            byte[] data=comparing?own.clone():new byte[AtlasLibrary.CELLS];
            byte[] relief=new byte[AtlasLibrary.CELLS], before=view.getByteArray("heightRaw");
            byte[] source=source().getByteArray("terrain"), heights=source().getByteArray("heightRaw");
            if(comparing && before.length==AtlasLibrary.CELLS)
                System.arraycopy(before,0,relief,0,relief.length);
            for(int i=0;!secretPreview && i<span;i++){
                int start=(firstZ+i)*WORLD+firstX;
                for(int j=start;j<start+span;j++){
                    if(!comparing || data[j]==0)data[j]=source[j];
                    if(data[j]!=0 && data[j]==source[j] && relief[j]==0 && heights.length==AtlasLibrary.CELLS)
                        relief[j]=heights[j];
                }
            }
            preview=new AtlasPaper(data,comparing?own:null,relief,highContrast);
        }
        if(clipPreview && dragging){
            // A temporary blank trace as the frame moves, never the owner's full terrain.
            g.fill(x,y,x+size,y+size,0xffe6d5aa);
            for(int tick=12;tick<size;tick+=12){
                g.fill(x+tick,y+2,x+tick+1,y+5,0xffae9a74);
                g.fill(x+2,y+tick,x+5,y+tick+1,0xffae9a74);
            }
        }else (preview==null?chart:preview).render(g,x,y,size,firstX,firstZ,span);
        g.enableScissor(x,y,x+size,y+size);
        var pins=ink;
        int u=px(AtlasLibrary.cellX(minecraft.player.getBlockX()));
        int v=py(AtlasLibrary.cellZ(minecraft.player.getBlockZ()));
        routes(g,pins);
        if(span>32)clusters(g,mx,my,u,v);
        else{
            int reference=selectedReference();
            for(int i=0;i<pins.size();i++){
                var mark=pins.getCompound(i);
                int a=px(mark.getInt("x")),b=py(mark.getInt("z"));
                if(!over(a,b))continue;
                int kind=mark.getInt("kind"),markX=mark.getInt("x"),markZ=mark.getInt("z");
                if(!printing && !guiding && !sealed() && markX==selectedX && markZ==selectedZ){
                    g.fill(a-7,b-7,a+8,b+8,0xaaffedc1);
                    brackets(g,a,b,7,COVER_EDGE);
                }else if(reference>=0 && pinCell(mark)==reference){
                    g.fill(a-6,b-6,a+7,b+7,0xb0e5d7e8);
                    brackets(g,a,b,6,LINK);
                }
                pin(g,a,b,kind);
            }
            captions(g,mx,my,u,v);
        }
        if(printing){
            g.disableScissor();
            g.renderOutline(x-1,y-1,size+2,size+2,GOLD);
            return;
        }
        double yaw=Math.toRadians(minecraft.player.getYRot());
        // Readable over snow and dark forest: a directional nib, not another square pin.
        drawBearing(g,u,v,yaw);
        if(over(u,v) && span<=32 && Math.hypot(u-mx,v-my)<9){
            setTooltipForNextRenderPass(Component.literal("Ты здесь · носик показывает направление"));
        }
        if(span<=32 && !waitingForSpot() && (selectedPin()==null || guiding || sealed()))cross(g,px(selectedX),py(selectedZ),WAX);
        if(over(mx,my))cross(g,px(firstX+cell(mx-x)),py(firstZ+cell(my-y)),INK);
        g.disableScissor();
    }
    private static void drawBearing(GuiGraphics g,int ux,int uy,double yaw){
        double dx=-Math.sin(yaw),dy=Math.cos(yaw);
        for(int v=-11;v<=11;v++)for(int u=-11;u<=11;u++){
            double along=u*dx+v*dy, across=Math.abs(u*dy-v*dx);
            if(along>=-5 && along<=9 && across<=4.9*(10-along)/14){
                boolean core=along>=-3.5 && along<=7 && across<=2.9*(9-along)/13;
                g.fill(ux+u,uy+v,ux+u+1,uy+v+1,core?0xffffefb8:0xff203b42);
            }
        }
        g.fill(ux-1,uy-1,ux+2,uy+2,0xff26484e);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);
        if(panel==Panel.NONE)drawBook(g,mx,my);
        else drawPanel(g,mx,my);
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){}
    private void drawPanel(GuiGraphics g,int mx,int my){
        int right=panelX+panelWidth,bottom=panelY+panelHeight;

        g.fill(panelX-5,panelY-3,right+7,bottom+7,0xa0151c27);
        g.fill(panelX-3,panelY-3,right+3,bottom+3,FRAME);
        g.renderOutline(panelX-3,panelY-3,panelWidth+6,panelHeight+6,COVER_EDGE);
        g.fill(panelX,panelY,right,bottom,SHEET);
        boolean notes=panel==Panel.NOTES,read=panel==Panel.LEGEND_READ;
        g.fill(panelX,panelY,right,panelY+20,panel==Panel.ERASE_MARK?WAX:COVER_EDGE);
        g.fill(panelX,panelY+19,right,panelY+20,FRAME_LITE);
        g.fill(panelX,panelY,panelX+3,panelY+19,panel==Panel.ERASE_MARK?0xffef9b81:GOLD);
        int divider=bottom-(panel==Panel.DUNGEON || panel==Panel.REVIEW?24:26);
        g.fill(panelX+6,divider,right-6,divider+1,0xffb0ada2);
        String title=switch(panel){
            case SEARCH->dungeonSearch?"ПОИСК ПО ЭТАЖАМ":schemesOnly?"СХЕМЫ ДАНЖЕЙ":"НАЙТИ МЕТКУ";
            case REVIEW->"Что уйдёт с копией";
            case ERASE_MARK->"СТЕРЕТЬ МЕТКУ?";
            case DUNGEON->draftEditing()?"План копии":"План подземелья";
            case ROOM->draftEditing()?"Запись в копии":roomAction==0?"ЗАРИСОВКА НА МЕСТЕ":"ЗАПИСЬ ПОДЗЕМЕЛЬЯ";
            default->notes?"СВЯЗАННЫЕ ЗАПИСИ":"СЪЁМНАЯ ЛЕГЕНДА";
        };
        text(g,title,panelX+12,panelY+6,PAPER);
        pin(g,right-13,panelY+9,notes || panel==Panel.SEARCH?1:4);
        if(unsavedDraft())text(g,"ЧЕРНОВИК",right-30-font.width("ЧЕРНОВИК"),panelY+6,GOLD);
        if(panel==Panel.SEARCH){drawSearch(g);return;}
        if(panel==Panel.REVIEW){drawReview(g);return;}
        if(panel==Panel.ERASE_MARK){drawEraseMark(g);return;}
        if(panel==Panel.DUNGEON){drawDungeon(g,mx,my);return;}
        if(panel==Panel.ROOM){drawRoomEditor(g);return;}
        g.fill(panelX+12,panelY+39,right-12,panelY+40,RULE);
        String subtitle=notes?panelTitle:read?"Книга в левой руке • только чтение":"Значения знаков будут только в отдельной книге.";
        text(g,font.plainSubstrByWidth(subtitle,panelWidth-24),panelX+12,panelY+28,INK);
        if(read){
            drawHeldLegend(g);
            return;
        }
        int fields=notes?noteFields.length:legendFields.length;
        for(int i=0;i<fields;i++){
            String name=notes?NOTE_LABELS[i]:"Знак и значение "+(i+1);
            int caption=notes?switch(i){case 1->COPY;case 2->WAX;default->SEA;}:SEA;
            text(g,name,panelX+12,panelY+panelFieldTop(i),caption);
            int fieldTop=panelY+panelFieldTop(i)+10;
            var widget=notes?noteFields[i]:legendFields[i];
            int fieldBottom=fieldTop+widget.getHeight()+2;
            g.fillGradient(panelX+12,fieldTop,right-12,fieldBottom,0xff3d4642,COVER_EDGE);
            g.fill(panelX+10,fieldTop,panelX+12,fieldBottom,caption);
            if(widget.isFocused())g.renderOutline(panelX+12,fieldTop,panelWidth-24,fieldBottom-fieldTop,GOLD);
        }
        if(notes){
            var linked=referencedPin();
            String link=linked==null?(refDraft<0?"Без связи":"Метка удалена"):linked.getString("label");
            if(linked!=null && link.isBlank())link=NAMES[linked.getInt("kind")];
            text(g,font.plainSubstrByWidth("Связь: "+link,panelWidth-24),panelX+12,panelY+panelFieldTop(3),LINK);
        }
        String hint=notes?"Пустая строка удаляет запись.":
            minecraft.player!=null && AtlasLegend.blank(minecraft.player.getOffhandItem())?
            "Знаков: "+legendText().length()+" / "+AtlasLegend.MAX_TEXT:"Нужна чистая книга с пером во второй руке.";
        if(discardArmed)hint="Изменения пропадут. Нажми «Не сохранять» или Esc.";
        else if(detachArmed)hint="Записи уйдут в книгу. Метка останется.";
        else if(detachPending)hint="Переношу записи на отдельный лист.";
        else if(System.currentTimeMillis()<noticeUntil)hint=notice;
        text(g,font.plainSubstrByWidth(hint,panelWidth-24),panelX+12,bottom-34,detachArmed || discardArmed?WAX:INK);
    }

    private void drawSearch(GuiGraphics g){
        String summary=searchHits.isEmpty()?"Нет совпадений":"Найдено: "+searchHits.size();
        text(g,shortLabel(summary,searchKindButton.getX()-panelX-20),panelX+12,panelY+48,INK);
        if(searchHits.isEmpty())text(g,searchKind!=0?"Смени тип или сократи запрос.":
            schemesOnly?"В книге нет подходящих схем.":"Попробуй часть имени или тип метки.",panelX+12,panelY+72,INK);
        else text(g,(searchIndex+1)+" / "+searchHits.size(),panelX+70,panelY+panelHeight-19,INK);
    }

    private void reviewRow(GuiGraphics g,int row,String title,String value,int ink){
        int y=panelY+43+row*16,left=panelX+12,right=panelX+panelWidth-12;
        g.fill(left,y+13,right,y+14,0x45916e45);
        text(g,title,left,y,INK);
        String clipped=font.plainSubstrByWidth(value,Math.max(14,right-left-font.width(title)-7));
        text(g,clipped,right-font.width(clipped),y,ink);
    }

    private void drawEraseMark(GuiGraphics g){
        if(eraseMark==null)return;
        text(g,font.plainSubstrByWidth(eraseMark.title(),panelWidth-24),panelX+12,panelY+28,INK);
        reviewRow(g,0,"Содержимое метки",eraseMark.rooms()==0 && eraseMark.blocks()==0?"Метка и записи":"Метка, записи и схема",WAX);
        reviewRow(g,1,"Мест / блоков плана",eraseMark.rooms()+" / "+eraseMark.blocks(),WAX);
        reviewRow(g,2,"Ссылок на метку",Integer.toString(eraseMark.incoming()),LINK);
        int sx=panelX+12,sy=panelY+105;
        g.fill(sx,sy,sx+panelWidth-24,sy+28,0xffeed3ae);
        g.fill(sx,sy,sx+2,sy+28,WAX);
        text(g,"Исчезнет только из этой книги.",sx+7,sy+5,WAX);
        text(g,"Уже сделанные копии останутся.",sx+7,sy+16,INK);
        if(eraseMarkPending)text(g,"Ждём ответ сервера.",sx,panelY+panelHeight-34,INK);
    }

    private void drawReview(GuiGraphics g){
        if(review==null)return;
        int left=panelX+12,right=panelX+panelWidth-12;
        var clip=review.clip;
        int count=Integer.bitCount(clip.mask());
        text(g,clip.span()==WORLD?"Весь лист":"Участок · "+clip.span()*AtlasLibrary.STEP+" блоков",left,panelY+28,LOW);
        int options=AtlasLayout.copyOptionsY(panelHeight);
        boolean shortReview=options<113;
        int cardEnd=panelY+Math.min(118,options-3);
        int top=panelY+44, face=Math.min(left+73-left,Math.max(14,cardEnd-top-3));
        if(reviewPaper==null){
            byte[] land=view.getByteArray("terrain"),oldHeight=view.getByteArray("heightRaw");
            byte[] clipped=new byte[AtlasLibrary.CELLS],height=new byte[AtlasLibrary.CELLS];
            int loX=WORLD,loZ=WORLD,hiX=-1,hiZ=-1;
            for(int i=0;i<clip.span();i++){
                int z=clip.z()+i,start=z*WORLD+clip.x();
                System.arraycopy(land,start,clipped,start,clip.span());
                if(oldHeight.length==height.length)System.arraycopy(oldHeight,start,height,start,clip.span());
                for(int j=0;j<clip.span();j++)if(clipped[start+j]!=0){
                    int x=clip.x()+j;
                    loX=Math.min(loX,x);hiX=Math.max(hiX,x);loZ=Math.min(loZ,z);hiZ=Math.max(hiZ,z);
                }
            }
            var selected=original();
            for(int i=0;i<selected.size();i++){
                var mark=selected.getCompound(i);
                if(!clip.includes(i,mark))continue;
                int x=mark.getInt("x"),z=mark.getInt("z");
                loX=Math.min(loX,x);hiX=Math.max(hiX,x);loZ=Math.min(loZ,z);hiZ=Math.max(hiZ,z);
            }
            // On a whole-sheet print, show an enlarged view of the ink. The saved scope is unchanged.
            reviewSpan=hiX<0 || clip.span()!=WORLD?clip.span():
                Math.min(clip.span(),Math.max(8,Math.max(hiX-loX,hiZ-loZ)+5));
            reviewFirstX=reviewSpan==clip.span()?clip.x():
                Math.clamp((loX+hiX-reviewSpan)/2,clip.x(),clip.x()+clip.span()-reviewSpan);
            reviewFirstZ=reviewSpan==clip.span()?clip.z():
                Math.clamp((loZ+hiZ-reviewSpan)/2,clip.z(),clip.z()+clip.span()-reviewSpan);
            reviewPaper=new AtlasPaper(clipped,null,height,highContrast);
        }
        g.fill(left-2,top-2,left+face+2,top+face+2,0xff8b7651);
        reviewPaper.render(g,left,top,face,reviewFirstX,reviewFirstZ,reviewSpan);
        g.enableScissor(left,top,left+face,top+face);
        var selected=original();
        for(int i=0;i<selected.size();i++){
            var pin=selected.getCompound(i);
            if(!clip.includes(i,pin))continue;
            int u=left+((pin.getInt("x")-reviewFirstX)*face+face/2)/reviewSpan;
            int v=top+((pin.getInt("z")-reviewFirstZ)*face+face/2)/reviewSpan;
            int tone=PINS[pin.getInt("kind")];
            g.fill(u-2,v-2,u+3,v+3,0xff4c4434);
            g.fill(u-1,v-1,u+2,v+2,tone);
        }
        g.disableScissor();
        int summary=left+face+9,mid=left+(right-left)*56/100;
        g.fill(mid+4,panelY+43,right,cardEnd,0xfff5f0e2);
        text(g,reviewSpan<clip.span()?"Калька крупнее":"На кальке",summary,panelY+50,SEA);
        text(g,shortLabel("Меток: "+count,mid-summary-3),summary,panelY+63,INK);
        text(g,shortLabel("Снято: "+review.known,mid-summary-3),summary,panelY+76,INK);

        String plans=review.includeFolios?"На схемах: "+review.rooms+" мет.":"Подземелья не входят";
        if(!shortReview)text(g,shortLabel(plans,mid-summary-3),summary,panelY+96,LOW);
        text(g,"Получатель увидит",mid+11,panelY+50,SEA);
        var pins=original();
        int shown=0;
        for(int i=0;i<pins.size() && shown<(shortReview?2:3);i++){
            var pin=pins.getCompound(i);
            if(!review.clip.includes(i,pin))continue;
            int row=panelY+66+shown*12;
            pin(g,mid+14,row+4,pin.getInt("kind"));
            String name=pin.getString("label");
            text(g,shortLabel(name.isBlank()?NAMES[pin.getInt("kind")]:name,right-mid-30),mid+23,row,INK);
            shown++;
        }
        if(shown==0)text(g,"Ни одной метки",mid+11,panelY+67,LOW);
        if(count>shown)text(g,"И ещё "+(count-shown),mid+11,panelY+(shortReview?89:103),LOW);
        else if(shown<=2 && !shortReview && review.mode!=0){
            String records=(review.seen+review.guess)+" обычных записей";
            text(g,shortLabel(records,right-mid-15),mid+11,panelY+103,LOW);
        }
        int badgeLeft=mid+4,badgeY=panelY+24;
        g.fill(badgeLeft,badgeY,right,badgeY+16,review.answer>0?WAX:0xffd5e0d9);
        text(g,review.answer>0?"! Разгадки: "+review.answer:"Разгадки скрыты",badgeLeft+6,badgeY+4,review.answer>0?PAPER:SEA);
        String hint=reviewPending?"Печатаю…":view.getLong("revision")!=review.revision?
            "Лист изменился. Вернись к выбору.":!canConfirmReview()?"Возьми чистый Атлас во вторую руку.":
            review.answer>0?(reviewSecretsArmed?"Нажми ту же кнопку ещё раз.":"Вместе с листом уйдут разгадки."):
            "Оригинал останется у тебя.";
        if(System.currentTimeMillis()<noticeUntil)hint=notice;
        int hintY=panelY+AtlasLayout.copyHintY(panelHeight);
        if(panelHeight>=195 && canConfirmReview()){
            String custody="Сначала печать, потом передача";
            text(g,shortLabel(custody,panelWidth-24),left,hintY-13,SEA);
        }
        text(g,shortLabel(hint,panelWidth-24),left,hintY,review.answer>0?WAX:INK);
    }

    private byte[] surveyRaster(int size){
        long revision=view.getLong("revision");
        // Selected marker, floor and resolution are part of the render cache key.
        if(rasterRevision!=revision || rasterX!=selectedX || rasterZ!=selectedZ || rasterFloor!=dungeonFloor
                || rasterExtent!=size || rasterU!=dungeonView.u() || rasterV!=dungeonView.v() || rasterSpan!=dungeonView.span()){
            raster=AtlasSurveyArt.raster(surveyed(),dungeonFloor,size,dungeonView.u()*AtlasFolio.TILE,
                dungeonView.v()*AtlasFolio.TILE,dungeonView.span()*AtlasFolio.TILE);
            rasterRevision=revision;rasterX=selectedX;rasterZ=selectedZ;rasterFloor=dungeonFloor;rasterExtent=size;
            rasterU=dungeonView.u();rasterV=dungeonView.v();rasterSpan=dungeonView.span();
        }
        return raster;
    }

    private void drawSurvey(GuiGraphics g,int x,int y,int width,byte[] pixels){
        int fill=highContrast?0xfffdf4d5:0xffd0dbd9,edge=highContrast?0xffffdf7e:0xff78ada8;
        for(int row=0;row<width;row++)for(int c=0;c<width;){
            byte ink=pixels[row*width+c];
            int end=c+1;
            while(end<width && pixels[row*width+end]==ink)end++;
            if(ink!=0){
                int pigment=ink==1?fill:edge;
                if(!highContrast && ink==1 && row%5==1)pigment=0xffbdcbc9;
                g.fill(x+c,y+row,x+end,y+row+1,pigment);
            }
            c=end;
        }
    }

    private void drawDungeon(GuiGraphics g,int mx,int my){
        int left=dungeonLeft(),top=dungeonTop(),extent=dungeonExtent();
        int right=panelX+panelWidth-12,tools=left+extent+10;
        String anchor=selectedPin()==null?"":markName(selectedPin());
        var current=dungeonTarget();
        if(current!=null){
            String label=current.getString("label");
            anchor+=" • "+(label.isBlank()?ROOM_TYPES[current.getInt("kind")]:label);
        }else if(currentTrip()!=null){
            var goal=currentTrip().goal;
            var target=dungeonRoom(goal.u(),goal.v(),goal.floor());
            if(target!=null){
                String label=target.getString("label");
                anchor+=" → "+(label.isBlank()?ROOM_TYPES[target.getInt("kind")]:label);
            }
        }
        text(g,shortLabel(anchor,panelWidth-24),left,panelY+22,INK);
        int samples=0;
        for(int p:surveyed())if(AtlasSurvey.floor(p)==dungeonFloor)samples++;
        boolean actual=samples>0;
        int empty=actual?0xff213b48:highContrast?0xff253036:0xffe6ce9a;
        int grid=highContrast?0xff45545a:0xffc7aa72;
        g.fill(left,top,left+extent,top+extent,empty);
        if(actual){
            // Very quiet drafting grid: distinguishes the unknown from mapped, walkable ground.
            for(int i=1;i<dungeonView.span();i++){
                int edge=i*extent/dungeonView.span();
                g.fill(left+edge,top,left+edge+1,top+extent,0xff2a4b56);
                g.fill(left,top+edge,left+extent,top+edge+1,0xff2a4b56);
            }
            drawSurvey(g,left,top,extent,surveyRaster(extent));
        }
        else for(int i=1;i<dungeonView.span();i++){
            int u=left+extent*i/dungeonView.span(),v=top+extent*i/dungeonView.span();
            g.fill(u,top,u+1,top+extent,grid);
            g.fill(left,v,left+extent,v+1,grid);
        }
        g.renderOutline(left-2,top-2,extent+4,extent+4,BRASS);
        g.renderOutline(left-1,top-1,extent+2,extent+2,INK);
        g.enableScissor(left,top,left+extent,top+extent);
        if(!actual)for(var tag:dungeonRooms()){
            var from=(CompoundTag)tag;
            var target=linkedRoom(from);
            if(from.getInt("floor")==dungeonFloor && target!=null && target.getInt("floor")==dungeonFloor)
                drawRoomLink(g,from,target,highContrast?0xffefe2aa:LINK,false);
        }
        var pendingSource=roomLinkArmed?linkSource():null;
        var pendingTarget=roomLinkArmed && linkTargetChosen()?dungeonTarget():null;
        if(pendingSource!=null && pendingTarget!=null && pendingSource.getInt("floor")==dungeonFloor)
            drawRoomLink(g,pendingSource,pendingTarget,GOLD,true);
        int count=0;
        for(var tag:dungeonRooms()){
            var room=(CompoundTag)tag;
            if(room.getInt("floor")!=dungeonFloor)continue;
            int u=room.getInt("u"),v=room.getInt("v"),kind=room.getInt("kind");
            int px=left+dungeonPixel(u,true),py=top+dungeonPixel(v,false);
            int cell=Math.max(3,extent/dungeonView.span());
            if(!overDungeon(px+cell/2.,py+cell/2.))continue;
            int tone=switch(kind){case 2->0xff835533;case 3->WAX;case 4->LINK;default->SEA;};
            boolean selected=dungeonSelected && dungeonU==u && dungeonV==v;

            int icon=Math.min(9,Math.max(3,cell-1)),ix=px+(cell-icon)/2,iy=py+(cell-icon)/2;
            if(selected)g.renderOutline(ix-2,iy-2,icon+4,icon+4,GOLD);
            if(roomLinkArmed && u==linkFromU && v==linkFromV && dungeonFloor==linkFromFloor)
                g.renderOutline(ix-2,iy-2,icon+4,icon+4,highContrast?0xffffe480:LINK);
            g.fill(ix-1,iy-1,ix+icon+1,iy+icon+1,COVER_EDGE);
            g.fill(ix,iy,ix+icon,iy+icon,highContrast?0xfff4ead3:tone);
            int dot=highContrast?INK:PAPER,half=icon/2;
            if(kind==2)g.fill(ix+half,iy+1,ix+half+1,iy+icon-1,dot);
            else if(kind==3)g.fill(ix+1,iy+half,ix+icon-1,iy+half+1,dot);
            else if(kind==4){
                g.fill(ix+half,iy+1,ix+half+1,iy+icon-1,dot);
                g.fill(ix+1,iy+half,ix+icon-1,iy+half+1,dot);
            }else g.fill(ix+half,iy+half,ix+half+1,iy+half+1,dot);
            var destination=linkedRoom(room);
            if(destination!=null && destination.getInt("floor")!=dungeonFloor)g.fill(ix+icon-2,iy-2,ix+icon+1,iy+1,GOLD);
            if(mx>=px && mx<px+cell && my>=py && my<py+cell){
                String label=room.getString("label");
                String hint=ROOM_TYPES[kind]+(label.isBlank()?"":" · "+label);
                if(destination!=null && destination.getInt("floor")!=dungeonFloor)
                    hint+=" · Переход на этаж "+destination.getInt("floor");
                setTooltipForNextRenderPass(Component.literal(hint));
            }
            count++;
        }
        // Draw the route above note tiles so short approaches remain visible.
        if(course.length>0 && AtlasSurvey.floor(course[0])==dungeonFloor)drawCourse(g,left,top,extent);
        boolean cursorVisible=dungeonCursor!=null && System.currentTimeMillis()<dungeonCursorUntil;
        if(cursorVisible && dungeonCursor[2]==dungeonFloor){
            int px=left+(roomPixel>=0?dungeonView.blockCentre(AtlasSurvey.x(roomPixel),extent,true)
                :dungeonPixel(dungeonCursor[0],true)+extent/dungeonView.span()/2);
            int py=top+(roomPixel>=0?dungeonView.blockCentre(AtlasSurvey.z(roomPixel),extent,false)
                :dungeonPixel(dungeonCursor[1],false)+extent/dungeonView.span()/2);
            for(int i=-4;i<=4;i++){
                int edge=4-Math.abs(i);
                g.fill(px-edge-1,py+i,px-edge+2,py+i+1,INK);
                g.fill(px+edge-1,py+i,px+edge+2,py+i+1,INK);
                g.fill(px-edge,py+i,px-edge+1,py+i+1,0xffffffff);
                g.fill(px+edge,py+i,px+edge+1,py+i+1,0xffffffff);
            }
        }
        g.disableScissor();
        String floor="Этаж "+signedFloor(dungeonFloor);
        if(cursorVisible && dungeonCursor[2]==dungeonFloor)floor+=" · ты";
        text(g,actual?"Снятый пол: "+samples:"Набросок · "+count+" меток",tools,panelY+52,SEA);
        int railStart=tools+27,railEnd=right-27;
        boolean here=cursorVisible && dungeonCursor[2]==dungeonFloor;
        g.fill(railStart,panelY+64,railEnd,panelY+80,here?0xffcadcd3:RAIL);
        String floorName=shortLabel(floor,railEnd-railStart-7);
        text(g,floorName,railStart+(railEnd-railStart-font.width(floorName))/2,panelY+68,INK);
        int discovered=0;
        for(boolean knownFloor:dungeonFloors())if(knownFloor)discovered++;
        if(!actual && count==0 && !roomPending){
            String blank="План ещё не снят";
            g.fill(left+4,top+extent-16,left+extent-4,top+extent-4,0xe91c3036);
            text(g,shortLabel(blank,extent-12),left+6,top+extent-14,PAPER);
        }

        if(panelHeight>=201){
            String state=coursePassage!=null && course.length>0 && AtlasSurvey.floor(course[0])==dungeonFloor
                ?(coursePassage.label().isBlank()?"Отмеченный проход":coursePassage.label()):
                cursorVisible?"◇ Ты на этаже "+signedFloor(dungeonCursor[2]):"Колесо: приблизить";
            text(g,shortLabel(state,right-tools),tools,panelY+157,LOW);
        }
        String hint=dungeonLocatePending?(routePending?"Строю маршрут…":"Ищу тебя…"):
            !courseStatus.isBlank() && (currentTrip()!=null || course.length>0) && !roomPending && !roomLinkArmed && !roomUnlinkArmed
            ?courseStatus:roomPending?"Записываю проход…":roomUnlinkArmed?"Нажми «Убрать?» ещё раз.":roomLinkArmed?
            linkedRoom(linkSource())!=null?"Новое назначение заменит старое.":"Выбери другую точку и нажми «Связать».":cursorVisible?"◇ Ты на этаже "+signedFloor(dungeonCursor[2])+".":
            surveyActive()?"Съёмка идёт, пока держишь эту книгу.":course.length>0?
            "Маршрут: "+(course.length-1)+" бл.":actual?
            "Колесо: масштаб · ПКМ: сдвиг":"Нажми «Снять план» и пройди по данжу.";
        if(currentTrip()==null && course.length==0 && !roomPending && !roomLinkArmed && !roomUnlinkArmed){
            if(on(dungeonCapture,mx,my))hint="Отметить место, где стоишь.";
            else if(on(dungeonSurvey,mx,my))hint="План рисуется, пока идёшь.";
            else if(on(dungeonLocate,mx,my))hint="На 8 сек. покажет тебя на плане [Home].";
            else if(on(dungeonFit,mx,my))hint="Вписать этаж [V]. Правой кнопкой тяни план.";
            else if(on(dungeonFind,mx,my))hint="Поиск по всем этажам [Ctrl+F].";
            else if(on(dungeonEdit,mx,my))hint="Читать и править выбранную запись.";
            else if(on(dungeonJump,mx,my))hint="Открыть связанный проход [J].";
        }
        if(System.currentTimeMillis()<noticeUntil)hint=notice;
        int hintY=panelY+panelHeight-34;
        int hintWidth=dungeonLayout.hintWidth();
        if(coursePassage!=null && course.length>0 && AtlasSurvey.floor(course[0])==dungeonFloor
                && panelHeight>=188 && !roomLinkArmed && !roomPending){
            String nextFloor="Далее: этаж "+signedFloor(coursePassage.to().floor());
            int nextWidth=font.width(nextFloor)+13, nextLeft=right-nextWidth;
            if(nextLeft>tools+12){
                g.fill(nextLeft,hintY-2,right,hintY+9,0xffd5e0d9);
                text(g,nextFloor,nextLeft+6,hintY,SEA);
                hintWidth=Math.min(hintWidth,nextLeft-(panelX+12)-5);
            }
        }
        String line=shortLabel(hint,hintWidth);
        text(g,line,panelX+12,hintY,INK);
        if(mx>=panelX+12 && mx<panelX+12+hintWidth && my>=hintY && my<hintY+9){
            if(coursePassage!=null && hint.equals(courseStatus)){
                String name=coursePassage.label().isBlank()?"Отмеченный проход":coursePassage.label();
                setTooltipForNextRenderPass(Component.literal(name+" · переходов: "+courseTransitions
                    +" · после перехода открой Атлас снова"));
            }else if(!line.equals(hint))setTooltipForNextRenderPass(Component.literal(hint));
        }
    }

    private String shortLabel(String value,int width){
        return font.width(value)<=width?value:font.plainSubstrByWidth(value,Math.max(0,width-font.width("…")))+"…";
    }

    private void drawCourse(GuiGraphics g,int left,int top,int extent){
        int beforeX=0,beforeZ=0;
        for(int i=0;i<course.length;i++){
            int p=course[i];
            int x=left+dungeonView.blockCentre(AtlasSurvey.x(p),extent,true);
            int z=top+dungeonView.blockCentre(AtlasSurvey.z(p),extent,false);
            if(i>0){
                int xa=Math.min(x,beforeX),xb=Math.max(x,beforeX),za=Math.min(z,beforeZ),zb=Math.max(z,beforeZ);
                g.fill(xa-1,za-1,xb+2,zb+2,COVER_EDGE);
                g.fill(xa,za,xb+1,zb+1,0xffffdd71);
            }
            beforeX=x;beforeZ=z;
        }
        g.fill(beforeX-1,beforeZ-1,beforeX+2,beforeZ+2,0xffffe778);
        if(coursePassage!=null){
            brackets(g,beforeX,beforeZ,5,0xffffe778);
            boolean up=coursePassage.to().floor()>coursePassage.from().floor();
            int tip=beforeZ+(up?-3:3);
            g.fill(beforeX,tip,beforeX+1,tip+1,0xfffff1bd);
            g.fill(beforeX-1,tip+(up?1:-1),beforeX+2,tip+(up?2:0),0xfffff1bd);
        }
    }

    private void drawRoomLink(GuiGraphics g,CompoundTag from,CompoundTag to,int tone,boolean coarse){
        int half=dungeonExtent()/dungeonView.span()/2,left=dungeonLeft()+half,top=dungeonTop()+half;
        int x0=left+dungeonPixel(from.getInt("u"),true),y0=top+dungeonPixel(from.getInt("v"),false);
        int x1=left+dungeonPixel(to.getInt("u"),true),y1=top+dungeonPixel(to.getInt("v"),false);
        int n=Math.max(Math.abs(x1-x0),Math.abs(y1-y0));
        if(n==0)return;
        for(int i=1;i<n;i++){
            int period=coarse?7:4;
            if(i%period>=period/2)continue;
            int x=x0+(x1-x0)*i/n,y=y0+(y1-y0)*i/n;
            g.fill(x,y,x+1,y+1,tone);
        }
    }

    private void drawRoomEditor(GuiGraphics g){
        for(int i=0;i<roomFields.length;i++){
            int caption=panelY+panelFieldTop(i),right=panelX+panelWidth-12;
            int tone=switch(i){case 2->COPY;case 3->WAX;default->SEA;};
            text(g,ROOM_FIELDS[i],panelX+12,caption,tone);
            int fieldTop=caption+10,fieldBottom=fieldTop+roomFields[i].getHeight()+2;
            g.fillGradient(panelX+12,fieldTop,right,fieldBottom,0xff3d4642,COVER_EDGE);
            g.fill(panelX+10,fieldTop,panelX+12,fieldBottom,tone);
            if(roomFields[i].isFocused())g.renderOutline(panelX+12,fieldTop,panelWidth-24,fieldBottom-fieldTop,GOLD);
        }
        String hint=roomPending?"Записываю…":roomDeleteArmed?"Точка и её записи исчезнут. Нажми ещё раз.":
            roomDetachArmed?"Записи уйдут в книгу. Точка останется. Нажми ещё раз.":
            discardArmed?"Черновик исчезнет. Нажми «Не сохранять» или Esc.":
            roomAction==0?"На лист попадёт только место, где ты стоишь.":"Подпись и заметки записываешь ты, не игра.";
        if(!roomDeleteArmed && !roomDetachArmed && !discardArmed && System.currentTimeMillis()<noticeUntil)hint=notice;
        text(g,font.plainSubstrByWidth(hint,panelWidth-24),panelX+12,panelY+panelHeight-34,
            roomDeleteArmed || roomDetachArmed || discardArmed?WAX:INK);
    }

    private void drawHeldLegend(GuiGraphics g){
        var content=heldLegend();
        if(content==null)return;
        int lineY=panelY+48,navY=panelY+panelFieldTop(3)+10;
        int page=Math.clamp(legendPage,0,content.pages().size()-1);
        g.fillGradient(panelX+11,lineY-3,panelX+panelWidth-11,navY-5,0xfff8eaca,0xffecd4a0);
        g.renderOutline(panelX+11,lineY-3,panelWidth-22,navY-lineY-2,RULE);
        for(int row=lineY+11;row<navY-5;row+=11)g.fill(panelX+13,row,panelX+panelWidth-13,row+1,0x29896538);
        g.enableScissor(panelX+14,lineY,panelX+panelWidth-14,navY-5);
        for(var line:font.split(content.pages().get(page).raw(),panelWidth-32)){
            g.drawString(font,line,panelX+16,lineY+2,INK,false);
            lineY+=11;
        }
        g.disableScissor();
        text(g,"Лист "+(page+1)+" / "+content.pages().size(),panelX+64,navY+4,INK);
        String hint=System.currentTimeMillis()<noticeUntil?notice:"Оставь книгу дома, чтобы не выдать значения знаков.";
        text(g,font.plainSubstrByWidth(hint,panelWidth-24),panelX+12,panelY+panelHeight-34,SEA);
    }

    private void drawFold(GuiGraphics g,int mx,int my){
        northBinding(g,x-8,y-23,x+size+8,y+size+23);
        g.fill(x-5,y-21,x+size+5,y+size+20,0xffe6d9bb);
        g.fill(x-5,y-5,x+size+5,y-4,0xff9d9275);
        northTitle(g,"СЕВЕРНЫЙ ЛИСТ",x,y-14);
        drawMap(g,mx,my);
        g.fill(x-5,y+size+2,x+size+5,y+size+3,0xffa19b85);
        if(size>=240){
            String scale=span==WORLD?"Весь мир":"↔ "+(span*AtlasLibrary.STEP)+" бл.";
            text(g,scale,x+size-font.width(scale)-4,y+size+9,INK);
            if(waitingForSpot() && size>=270)
                text(g,"Нажми для метки",x+152,y+size+9,INK);
        }
    }

    private void drawBook(GuiGraphics g,int mx,int my){
        if(folded){drawFold(g,mx,my);return;}
        int right=side+125,bottom=y+size+24;
        int frameLeft=x-9,frameTop=y-22;
        boolean inked=editing() && !highContrast && !draftEditing() && !guiding && !printing;
        if(inked){
            // One leaf, with an unboxed field notebook margin.
            g.fill(frameLeft-2,frameTop+2,right+4,bottom+5,0xa8192729);
            northBinding(g,frameLeft-1,frameTop-1,right+2,bottom+2);
            g.fill(x-6,frameTop+2,right-3,bottom-3,0xffe6d5aa);
            g.fillGradient(x-6,frameTop+2,right-3,y-3,0xffdaca9e,0xffecdcb6);
            g.fill(x-5,y-3,right-4,y-2,0xff94815d);
            g.fillGradient(side-8,y-1,right-4,bottom-3,0xffeddeba,0xffe2cfa5);
            g.fill(side-7,y-1,side-6,y+size+1,0xffa38f68);
            for(int tick=y+17;tick<y+size-4;tick+=16)
                g.fill(side-9,tick,side-6,tick+1,0xffae9a74);
            g.fill(x-5,y+size+2,right-4,y+size+3,0xffac9973);
            northTitle(g,"Северный лист",x,y-14);
            float stroke=Math.clamp((System.nanoTime()-atlasOpened)/230000000f,0f,1f);
            int rule=Math.round((size+111)*(1-(1-stroke)*(1-stroke)));
            g.fill(x,y-3,x+rule,y-2,0xffa28758);
            text(g,"ПОЛЕВЫЕ ЗАПИСИ",side,y-15,0xff406056);
            String stamp="№"+AtlasLibrary.stamp(id);
            if(size>=240)text(g,stamp,x+size-64-font.width(stamp),y-15,0xff715d40);
        }else{
        g.fill(frameLeft-3,frameTop+3,right+6,bottom+7,0xb019212b);
        if(editing())northBinding(g,frameLeft,frameTop,right,bottom);
        else g.fill(frameLeft,frameTop,right,bottom,FRAME);
        g.renderOutline(frameLeft,frameTop,right-frameLeft,bottom-frameTop,COVER_EDGE);
        // A single folded sheet held by an edge rail, not independent dashboard cards.
        g.fill(frameLeft+1,frameTop+2,frameLeft+4,bottom-2,0xff867451);
        g.fill(frameLeft+4,frameTop+3,frameLeft+6,bottom-3,0xff564e3d);
        g.fill(x-4,bottom-3,right-4,bottom-2,0xffa19b85);
        g.fill(x-5,y-3,right-4,bottom-3,SHEET);
        int modeInk=sealed()?WAX:comparing?SEA:printing?COPY:COVER_EDGE;
        g.fill(x-6,y-19,right-3,y-4,editing()?0xffdfd1af:modeInk);
        g.fill(x-6,y-19,x-3,y-4,GOLD);
        g.fill(x-6,y-5,right-3,y-4,FRAME_LITE);
        g.fill(x-5,y+size+2,right-4,y+size+3,0xff999d96);
        String title=comparing?"СВЕРКА КАРТ":printing?(size<180?"КОПИЯ":"КОПИЯ  /  ПРОСМОТР"):
                sealed()?"ТАЙНЫЙ ПУТЬ":guiding?"ЭКСПЕДИЦИЯ":draftEditing()?"ПРАВКА КОПИИ":"ПОЛЕВОЙ АТЛАС";
        if(editing() && !draftEditing())northTitle(g,"СЕВЕРНЫЙ ЛИСТ",x,y-14);
        else text(g,title,x,y-15,editing()?INK:PAPER);
        if(size>=275 && (span>32 || comparing) && !editing()){
            String hint=comparing?"Штриховкой отмечено новое":printing?"Проверь метки":"Нажми, чтобы приблизить";
            text(g,hint,x+size-58-font.width(hint),y-15,PAPER);
        }
        String north=size<184?"↑":"↑ СЕВЕР";
        text(g,north,x+size-(editing()?54:4)-font.width(north),y-15,editing()?SEA:GOLD);
        text(g,draftEditing()?"КОПИЯ":"FROST WAR",side,y-15,editing()?SEA:PAPER);
        String stamp="№"+AtlasLibrary.stamp(id);
        text(g,stamp,side+116-font.width(stamp),y-15,editing()?0xff785a39:GOLD);
        g.fill(side-5,y-2,side+121,y+size+2,SHEET);
        g.fill(side-7,y-2,side-5,y+size+2,FRAME_LITE);
        g.fill(side+120,y,side+121,y+size+2,0xffb3af9a);
        for(int tick=y+9;tick<y+size-9;tick+=10)
            g.fill(side-5,tick,side-3,tick+2,0xffa69a80);
        if(editing() && !waitingForSpot() && size>158)g.fill(side,y+101,side+116,y+102,0xffb4ab92);
        }
        if(printing)updateArea();
        drawMap(g,mx,my);
        if(printing)drawPreview(g,mx,my);
        else if(guiding)drawJourney(g);
        else if(sealed())drawSeal(g);
        else if(!waitingForSpot())drawEditor(g,mx,my);
        if(!guiding){
            drawList(g,mx,my);
            drawLegend(g);
        }
        if(compare.visible && !compare.active && on(compare,mx,my))
            setTooltipForNextRenderPass(Component.literal("Открой атласы у стола картографа"));
        if(copy.visible && on(copy,mx,my))setTooltipForNextRenderPass(Component.literal("Сделать копию или запечатать путь. Во второй руке нужен чистый Атлас."));
        if(on(linkedNotes,mx,my))setTooltipForNextRenderPass(Component.literal(linkedNotes.active
            ?"Наблюдение, догадка и разгадка выбранной метки":"Сначала запиши метку на карте"));
        if(on(legendBook,mx,my))setTooltipForNextRenderPass(Component.literal(heldLegend()!=null?
            "Прочитай полевую легенду в левой руке":"Запиши расшифровку знаков в отдельную книгу с пером"));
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
        if(draftEditing() && !printing && !guiding && size>=196){
            String custody="Оригинал во второй руке";
            g.fill(x+2,y+size-14,x+font.width(custody)+10,y+size-1,0xe81c3032);
            text(g,custody,x+6,y+size-12,PAPER);
        }
        if(size>=196){
            int labelLeft=x+size-font.width(width);
            text(g,width,labelLeft,y+size+9,INK);
            if(size>=230){
                int lineRight=labelLeft-5,b=y+size+14;
                g.fill(lineRight-15,b,lineRight,b+1,INK);
                for(int d:new int[]{0,7,14})g.fill(lineRight-15+d,b-2,lineRight-14+d,b+3,INK);
            }
        }
        if(size>=270){
            int available=size-font.width(width)-188;
            text(g,shortLabel(terrain,available),x+164,y+size+9,INK);
        }
        if(System.currentTimeMillis()<noticeUntil){
            String line=shortLabel(notice,size+106);
            int w=font.width(line),left=x+(size+127-w)/2;
            g.fill(left-5,y+size-16,left+w+5,y+size,SEA);
            g.fill(left-5,y+size-16,left+w+5,y+size-15,GOLD);
            text(g,line,left,y+size-12,PAPER);
            if(!line.equals(notice) && mx>=left-5 && mx<=left+w+5 && my>=y+size-16 && my<y+size)
                setTooltipForNextRenderPass(Component.literal(notice));
        }
    }
    private void drawLegend(GuiGraphics g){
        int bottom=y+size-(printing?(comparing?36:56):2);
        if(bottom-listTop()-Math.max(2,listSize())*14<48)return;
        int u=side+20,v=bottom-22;
        g.fill(side,bottom-45,side+116,bottom-44,0xffba9763);
        // A copper-plate rose: directions read by shape, labels, and colour.
        for(int r:new int[]{11,13})for(int i=0;i<64;i++){
            double angle=i*Math.PI/32;
            int a=u+(int)Math.round(r*Math.cos(angle)),b=v+(int)Math.round(r*Math.sin(angle));
            g.fill(a,b,a+1,b+1,r==13?0xff766648:0xffb49a67);
        }
        for(int i=-7;i<=7;i++){
            g.fill(u+i,v+i,u+i+1,v+i+1,0xffa58754);
            g.fill(u+i,v-i,u+i+1,v-i+1,0xffa58754);
        }
        for(int i=0;i<15;i++){
            int arm=(14-i)/4;
            int north=i==14?INK:WAX,south=highContrast?INK:0xff4b6765;
            g.fill(u-arm,v-i,u+1,v-i+1,north);
            g.fill(u+1,v-i,u+arm+1,v-i+1,0xffc48a5d);
            g.fill(u-arm,v+i,u+1,v+i+1,south);
            g.fill(u+1,v+i,u+arm+1,v+i+1,0xff9aab94);
            if(i<=10){
                int cross=(10-i)/4;
                g.fill(u-i,v-cross,u-i+1,v+1,INK);
                g.fill(u+i,v,u+i+1,v+cross+1,INK);
            }
        }
        g.fill(u-1,v-1,u+2,v+2,0xffdac588);
        text(g,"С",u-2,v-22,WAX);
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
            text(g,"Точек: "+n,side+48,v-3,INK);
            text(g,"≈ "+Math.round(blocks/10)*10+" блоков",side+48,v+8,INK);
        }else{
            text(g,"МАСШТАБ",side+48,v-15,SEA);
            text(g,"Колесо мыши",side+48,v-3,INK);
            text(g,"Тяни за лист",side+48,v+8,INK);
        }
    }

    private static boolean on(Button b,int mx,int my){
        return b.visible && mx>=b.getX() && mx<b.getX()+b.getWidth() && my>=b.getY() && my<b.getY()+b.getHeight();
    }

    private void drawPreview(GuiGraphics g,int mx,int my){
        text(g,comparing?"НОВЫХ":secretPreview?"ПЕЧАТЬ":"В КОПИИ",side,y+2,INK);
        String cells=secretPreview?"1 / "+pathCount:(comparing?"+":"")+known+" кл.";
        if(!comparing && !secretPreview)cells=Integer.bitCount(mask)+" м. · "+cells;
        text(g,cells,side+116-font.width(cells),y+2,SEA);
        String n=Integer.bitCount(mask)+"/"+count;
        if(comparing){
            text(g,"ДОБАВИТЬ",side,y+56,INK);
            text(g,n,side+116-font.width(n),y+56,SEA);
        }else if(on(noteCopyMode,mx,my)){
            setTooltipForNextRenderPass(Component.literal(COPY_HINTS[noteMode]+" • меток "+n));
        }
        if(comparing){
            String hint=combine.active?"Из №"+AtlasLibrary.stamp(source().getUUID("id")):
                (known==0 && mask==0?"Нет новых данных":"Не хватает места");
            text(g,hint,side,y+size-30,combine.active?SEA:0xff893127);
            if(on(combine,mx,my))setTooltipForNextRenderPass(Component.literal("Дополнить основной атлас • свои записи сохранятся"));
            return;
        }
        String hint=!AtlasItem.clean(minecraft.player.getOffhandItem())?"Нужен чистый атлас":
            (known==0 && mask==0?"Пустой район":copyRow>=0?"↑ ↓ / Пробел":span==WORLD?"Рамка: весь лист":"Рамка ≈ "+span*AtlasLibrary.STEP+" бл.");
        text(g,hint,side,y+size-49,print.active?SEA:0xff893127);
        if(on(seal,mx,my))setTooltipForNextRenderPass(Component.literal(pathCount<2?
            "Выбери хотя бы два знака «Путь»":"Только точки пути • по одной, без рельефа"));
        if(on(print,mx,my))setTooltipForNextRenderPass(Component.literal("Выбранные метки • "+n+" • "+COPY_HINTS[noteMode]));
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
        text(g,selectedPin()!=null?"МЕТКА":firstPinPlace?"МЕТКА":"ПОЛЯ",side,y+2,SEA);
        text(g,NAMES[kind],side+116-font.width(NAMES[kind]),y+2,PINS[kind]);
        for(int i=1;i<=5;i++){
            int u=side+(i-1)*24;
            if(i==kind || highContrast)g.fill(u,y+13,u+20,y+30,i==kind?INK:0xffd7b97e);
            if(i==kind){
                g.fill(u+1,y+14,u+19,y+29,0xfffdf1d9);
                g.fill(u+1,y+28,u+19,y+29,SEA);
            }
            pin(g,u+10,y+21,i);
            if(mx>=u && mx<u+20 && my>=y+13 && my<y+30)
                setTooltipForNextRenderPass(Component.literal(i==5?"Путь • соедини несколько точек":NAMES[i]));
        }
        text(g,"ПОДПИСЬ",side,y+35,SEA);
        g.fillGradient(side,y+46,side+116,y+62,0xff394343,COVER_EDGE);
        g.renderOutline(side,y+46,116,17,label.isFocused()?GOLD:BRASS);
        if(!bookmark.visible){
            g.fill(side,y+103,side+75,y+104,0xffba9763);
            text(g,"МЕТКИ",side,y+109,INK);
            String count=Integer.toString(pins.size());
            text(g,count,side+74-font.width(count),y+109,INK);
        }
    }
    private void drawFirstPin(GuiGraphics g,int top){
        int bottom=y+size-4;
        String next=firstPinPlace?"Место выбрано":"Выбери место";
        if(bottom<top+32){
            text(g,shortLabel(next,116),side,top+3,SEA);
            return;
        }
        int cardEnd=top+Math.min(49,bottom-top);
        g.fill(side+7,top+1,side+36,top+2,0xffa58d63);
        if(firstPinPlace)g.fill(side,top+5,side+1,cardEnd-4,SEA);
        text(g,"ПЕРВАЯ МЕТКА",side+7,top+5,LOW);
        text(g,next,side+7,top+17,INK);
        text(g,firstPinPlace?"Имя необязательно":"Нажми на карту",side+7,top+29,SEA);
        if(firstPinPlace && cardEnd>=top+46)text(g,"Затем «Поставить»",side+7,top+40,INK);
    }

    private void drawList(GuiGraphics g,int mx,int my){
        int top=listTop();
        if(listSize()==0 && editing()){
            drawFirstPin(g,waitingForSpot()?y+18:top);
            return;
        }
        if(listSize()==0){
            text(g,printing?"Только местность":sealed()?"Маршрут ещё закрыт":"Выбери место на карте",side,top+4,INK);
            if(!printing && !sealed() && size>148)text(g,"Подпиши и поставь.",side,top+16,SEA);
            return;
        }
        int indent=printing?13:0,reference=selectedReference();
        for(int row=scroll;row<Math.min(listSize(),scroll+rows());row++,top+=14){
            int i=pinAt(row);
            var mark=pins().getCompound(i);
            boolean hover=mx>=side && mx<side+116 && my>=top && my<top+14;
            boolean selected=printing?has(i):mark.getInt("x")==selectedX && mark.getInt("z")==selectedZ;
            boolean linked=reference>=0 && pinCell(mark)==reference;
            if(row%2==0 && (printing || sealed()))g.fill(side,top,side+116,top+13,0x1b8c6b3b);
            if(selected || hover || linked){
                int background=selected?0xffc7d7c6:linked?PALE_LINK:0xffefd8a4;
                g.fill(side,top,side+116,top+13,background);
                if(selected || linked)g.fill(side,top+1,side+2,top+12,linked?LINK:SEA);
            }
            if(printing){
                if(row==copyRow)g.renderOutline(side,top,116,13,0xff563c24);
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
            int details=0;
            if(!sealed() && (!printing || (!comparing && !secretPreview && noteMode>0 && selected))){
                int types=printing?switch(noteMode){case 3->1;case 1->2;default->NOTE_KEYS.length;}:NOTE_KEYS.length;
                for(int field=0;field<types;field++)if(mark.contains(NOTE_KEYS[field],Tag.TAG_STRING))details++;
                if(mark.contains("ref",Tag.TAG_INT)){
                    if(!printing)details++;
                    else for(int candidate=0;candidate<pins().size();candidate++){
                        if(has(candidate) && pinCell(pins().getCompound(candidate))==mark.getInt("ref")){
                            details++;
                            break;
                        }
                    }
                }
            }
            String shortName=font.plainSubstrByWidth(name,98-indent-(details>0?10:0));
            text(g,shortName,side+14+indent,top+3,INK);
            if(details>0){
                int pill=printing && noteMode==2?WAX:linked?LINK:SEA;
                g.fill(side+102,top+2,side+113,top+12,pill);
                text(g,Integer.toString(details),side+105,top+3,PAPER);
            }
            if(hover && (details>0 || linked || !shortName.equals(name)))setTooltipForNextRenderPass(Component.literal(
                linked?name+" · Связанная метка":details>0?
                    name+(printing?" · Записей в копии: ":" · Связанных записей: ")+details:name));
        }
        if(listSize()>rows()){
            int h=rows()*14;
            g.fill(side+114,listTop(),side+116,listTop()+h,0xffcfb67e);
            int start=listTop()+scroll*h/listSize();
            g.fill(side+114,start,side+116,start+h*rows()/listSize(),SEA);
        }
    }
}
