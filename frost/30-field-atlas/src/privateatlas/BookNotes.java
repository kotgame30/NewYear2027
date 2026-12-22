package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import static privateatlas.Folio.*;
import static privateatlas.FolioScreen.*;
import static privateatlas.Stationery.*;

/** Entries and bearings use the same slip and never occupy an inventory slot. */
final class BookNotes {
    private final FolioScreen ui;
    private final FolioClient client;
    String search="",label="",seen="",guess="",answer="",pathName="";
    int filter=-1,kind,pinX,pinZ,selected,mode;
    boolean onlyStars,star,fresh,forging,extra,attach;
    UUID planLink=NONE;
    final ArrayList<Stop> stops=new ArrayList<>();
    BookNotes(FolioScreen ui){this.ui=ui;this.client=ui.client;}
    private net.minecraft.client.gui.Font font(){return Minecraft.getInstance().font;}
    String range(int x,int z){
        var p=Minecraft.getInstance().player;
        long d=Math.round(Math.hypot(p.getX()-x-.5,p.getZ()-z-.5));
        return d+" бл.";
    }
    void pin(UUID id,boolean center){
        var mark=ui.page().pins.get(id);if(mark==null)return;
        ui.pinSource=ui.pane;ui.pinScroll=ui.scroll;
        ui.pinId=id;ui.below=false;ui.pane(Pane.PIN);
        reveal(mark.x(),mark.z(),center);
    }
    void reveal(int x,int z,boolean center){
        var c=ui.land;
        int a=c.sx(x+.5),b=c.sy(z+.5);
        if(center||a<c.x+16||a>c.x+c.w-39||b<c.y+16||b>c.y+c.h-16
            ||c.w>=202&&a<c.x+48&&b<c.y+56)c.center(x+.5,z+.5);
    }
    void newPin(int x,int z){
        write(new Pin(UUID.randomUUID(),0,"",x,z,false,Ink.EMPTY,NONE),true,false);
    }
    void ink(Ink v){seen=v.seen();guess=v.guess();answer=v.answer();}
    Ink ink(){return new Ink(seen.strip(),guess.strip(),answer.strip());}
    void write(Pin m,boolean isNew,boolean fake){
        ui.pinId=m.id();forging=fake;fresh=isNew;kind=m.kind();pinX=m.x();pinZ=m.z();label=m.title();
        star=m.star();planLink=m.plan();ink(m.ink());extra=!guess.isBlank()||!answer.isBlank();
        ui.below=false;ui.pane(Pane.WRITE);
        reveal(pinX,pinZ,false);
    }
    void savePin(){
        if(ui.waiting)return;
        var mark=new Pin(ui.pinId,kind,label.isBlank()?KINDS[kind]:label.strip(),pinX,pinZ,star,forging?Ink.EMPTY:ink(),forging?NONE:planLink);
        if(!mark.valid()){ui.tell("Проверь подпись и заметку",true);return;}
        if(forging){ui.desk.draft=mark;ui.desk.returnDraft();return;}
        var t=mark.tag();t.putBoolean("new",fresh);ui.request("pin",t);
    }
    void route(UUID id){
        var path=ui.page().routes.get(id);if(path==null)return;
        ui.routeId=id;ui.below=false;ui.pane(Pane.ROUTE);
        if(!path.points().isEmpty()){
            var v=path.visible();ui.land.center(v.x()+.5,v.z()+.5);
            if(!path.sealed()&&path.points().size()>1){
                var page=new Page();page.routes.put(id,path);ui.land.fitPaper(page);
            }
        }
    }
    void plan(UUID key){
        var s=ui.page().plans.get(key);if(s==null)return;
        ui.planId=key;ui.below=ui.manual=ui.needsFit=true;ui.here=null;ui.pane(Pane.PLAN);
        ui.restorePlan();
    }
    void cell(BlockPos at){
        ui.here=at;var note=ui.plan().notes.getOrDefault(at,Ink.EMPTY);ink(note);
        if(ui.readOnly()&&note.empty()){ui.tell("На этом месте нет записи",false);return;}
        ui.pane(Pane.NOTE);ui.cave.center(at.getX()+.5,at.getZ()+.5);
    }
    void saveNote(){
        if(ui.here==null||ui.plan()==null)return;
        if(!ink().empty()){annotate(ink());return;}
        if(ui.plan().notes.containsKey(ui.here))erase("note",ui.planId);
        else ui.tell("Сначала запиши наблюдение",false);
    }
    private void annotate(Ink value){
        var t=ref(ui.planId);t.putLong("at",ui.here.asLong());value.write(t);ui.request("annotate",t);
    }
    void erase(String kind,UUID id){
        ui.eraseKind=kind;ui.eraseId=id;ui.prior=ui.pane;ui.pane(Pane.ERASE);
    }
    private String eraseTitle(){
        var page=ui.page();
        var key=ui.eraseId;
        if(ui.eraseKind.equals("pin")&&page.pins.containsKey(key))return page.pins.get(key).title();
        if(ui.eraseKind.equals("route")&&page.routes.containsKey(key))return page.routes.get(key).title();
        var plan=page.plans.get(key);
        if(plan==null)return "";
        if(ui.eraseKind.equals("note")){
            Ink old=plan.notes.getOrDefault(ui.here,Ink.EMPTY);
            return !old.seen().isBlank()?old.seen():!old.guess().isBlank()?old.guess():old.answer();
        }
        return plan.title;
    }
    private void guide(UUID id,boolean reverse){
        var t=ref(id);t.putBoolean("reverse",reverse);ui.client.send("guide",t);ui.map();
        if(!ui.client.sheet){
            var player=Minecraft.getInstance().player;
            ui.land.center(player.getX(),player.getZ());
        }
    }
    private Pin pointed;
    /** A journal row can refer to a pin inside a stack. Indicate the real place before selection. */
    private void point(){
        if(pointed==null||ui.below)return;
        var c=ui.land;var g=ui.g;
        int x=c.sx(pointed.x()+.5),y=c.sy(pointed.z()+.5);
        if(!c.contains(x,y)){
            if(!choosing())ui.tip="За краем карты · нажми, чтобы показать";
            return;
        }
        var p=Minecraft.getInstance().player;
        boolean underfoot=!ui.proof&&Math.hypot(x-c.sx(p.getX()),y-c.sy(p.getZ()))<18;
        g.enableScissor(c.x,c.y,c.x+c.w,c.y+c.h);
        if(!underfoot){
            circle(g,x,y,9,WHITE);circle(g,x,y,8,GOLD);circle(g,x,y,7,TYPES[pointed.kind()]);
            icon(g,pointed.kind(),x-4,y-4,WHITE);
        }
        // Opposed nibs are distinct from the dotted course or a step along a path.
        for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}){
            int a=x+i*11,b=y+j*11;
            g.fill(a-i*5,b-j,a+i,b+j,WHITE);g.fill(a-i,b-j*5,a+i,b+j,WHITE);
            g.fill(a-i*5,b,a+i,b+j,RED);g.fill(a,b-j*5,a+i,b+j,RED);
        }
        g.disableScissor();
    }
    void render(){
        pointed=null;
        switch(ui.pane){
            case BOOK -> book();
            case WRITE -> writePane();
            case JOURNAL -> journal();
            case GROUP -> group();
            case PIN -> pinPane();
            case PLANS -> plans();
            case PLAN -> planPane();
            case NOTE -> notePane();
            case ROUTES -> routes();
            case ROUTE -> routePane();
            case PATH -> pathPane();
            case BURN -> burn();
            case ERASE -> {
                boolean note=ui.eraseKind.equals("note");
                ui.panel(switch(ui.eraseKind){
                    case "plan" -> "Удалить план?";
                    case "route" -> "Удалить путь?";
                    case "pin" -> "Удалить метку?";
                    default -> "Удалить запись?";
                },20);
                String what=eraseTitle();
                if(!what.isBlank()){
                    ui.line("«"+what+"»",TEAL);
                    ui.rule();
                }
                ui.paragraph(note?"Исчезнет только запись в этой точке. Чертёж и другие заметки останутся.":
                    ui.eraseKind.equals("plan")?"Из книги исчезнут чертёж и все записи на нём. Отдельные копии сохранятся.":
                    "Эта запись исчезнет из книги. Отдельные копии останутся у их владельцев.",INK);
                ui.row("eraseYes","Удалить",20,2,"",()->{
                    if(note){annotate(Ink.EMPTY);return;}
                    var t=ref(ui.eraseId);t.putString("kind",ui.eraseKind);ui.request("erase",t);
                });
                ui.row("cancel","Оставить",-1,0,"",ui::onClose);
            }
            default -> throw new IllegalStateException();
        }
        ui.endPanel();point();
    }
    void book(){
        ui.panel(client.sheet?"Сведения о листе":"Переплёт",6);
        if(!ui.readOnly()){
            ui.line("Название книги",MUTED);
            ui.field("bookName","Полевой атлас",client.name,40,false,s->{});
            ui.row("rename","Подписать",18,0,"",()->{
                var t=new CompoundTag();t.putString("name",ui.fields.get("bookName").getValue());ui.request("rename",t);
            });
            ui.rule();
            ui.option("record","Собирать разведку",!client.archive,"Работает в руке и в обычном инвентаре",()->ui.request("survey"));
            ui.paragraph(client.archive?"Это архив. Карта заморожена.":"Разведка идёт в обычном инвентаре. В рюкзаке и сундуке запись остановится.",MUTED);
        }else ui.paragraph(ui.proof?"Предпросмотр":client.name,INK);
        ui.option("color","Цвет",MapPigments.enabled(),"Цветные биомы или тушь",MapPigments::toggle);
        if(MapPigments.enabled())ui.option("relief","Рельеф",MapRelief.enabled(),"Свет с северо-запада. Линии через 16 блоков, основные через 32. Короткие штрихи показывают спуск.",MapRelief::toggle);
        ui.rule();
        if(!ui.proof)ui.row("burn",client.sheet?"Уничтожить лист":"Уничтожить атлас",20,0,"Требуется удержание",()->{
            ui.prior=ui.pane;ui.pane(Pane.BURN);
        });
    }
    void burn(){
        ui.panel("Уничтожение",20);
        ui.paragraph("«"+client.name+"»",RED);
        ui.paragraph(client.sheet?"Лист исчезнет. Вклеить его уже не получится.":"Книга и все её страницы исчезнут. Отдельные архивы уцелеют.",INK);
        ui.paragraph("Отпусти для отмены. Удар прервёт действие.",MUTED);
        int iy=ui.iy;
        ui.row("destroy","Удерживай 2,5 с",20,2,"",()->{});
        if(ui.burning){
            int n=(int)Math.clamp((long)(ui.age-ui.burnStart)*ui.inner/50,0,ui.inner);
            ui.g.fill(ui.left(),iy+14,ui.left()+n,iy+17,GOLD);
        }
        ui.row("cancel","Отмена",22,0,"",ui::onClose);
    }
    void bits(boolean focus){
        boolean full=extra||ui.pane==Pane.NOTE;
        if(full)ui.line("Наблюдение",INK);
        ui.field("seen",full?"Что здесь видно":"Наблюдение",seen,160,focus,s->seen=s);
        if(ui.pane!=Pane.NOTE)ui.option("more","Версия и разгадка",extra,"Личные сведения",()->extra=!extra);
        if(full){
            ui.line("Версия · личное",MUTED);
            ui.field("guess","Что я предполагаю",guess,160,false,s->guess=s);
            ui.line("Разгадка · личное",TEAL);
            ui.field("answer","Что удалось узнать",answer,160,false,s->answer=s);
        }
    }
    void kinds(boolean filterMode){
        if(!ui.lineVisible(17)){ui.iy+=20;return;}
        int n=(ui.inner-5)/6;
        for(int i=0;i<6;i++){
            int j=i;boolean on=filterMode?filter==i:kind==i;
            ui.button("kind"+i,"",i,ui.left()+i*(n+1),ui.iy,n,17,on?1:0,KINDS[i],()->{
                if(filterMode){filter=filter==j?-1:j;ui.scroll=0;}else kind=j;
            });
        }
        ui.iy+=20;
    }
    void writePane(){
        ui.panel(forging?"Правка копии":fresh?"Новая метка":"Правка метки",kind);
        ui.field("label",KINDS[kind],label,80,true,s->label=s);
        kinds(false);
        ui.line(KINDS[kind]+" · "+range(pinX,pinZ),MUTED);
        ui.row("savePin",forging?"Только в копии":"Сохранить",18,1,"Enter",this::savePin);
        ui.row("movePin",ui.tool==Tool.READ?"Перенести":"Укажи на карте",12,0,"",()->ui.tool=forging?Tool.MOVE_COPY:Tool.MOVE_PIN);
        if(forging){
            ui.paragraph("Исходная отметка останется в книге. Личные записи и связь с планом на лист не попадут.",MUTED);return;
        }
        bits(false);
        ui.option("star","Важная метка",star,"Видна при отдалении",()->star=!star);
        if(!ui.page().plans.isEmpty()){
            var linked=ui.page().plans.get(planLink);
            ui.row("attach",linked==null?"Привязать план":linked.title,8,0,"Листать планы",()->{
                var ids=new ArrayList<>(ui.page().plans.keySet());ids.add(NONE);
                planLink=ids.get((ids.indexOf(planLink)+1)%ids.size());
            });
        }
    }
    void printInk(Ink v){
        if(!v.seen().isBlank())ui.paragraph(v.seen(),INK);
        if(!v.guess().isBlank())ui.paragraph("Версия · "+v.guess(),MUTED);
        if(!v.answer().isBlank())ui.paragraph("Разгадка · "+v.answer(),TEAL);
    }
    void pinPane(){
        var v=ui.page().pins.get(ui.pinId);
        ui.panel("Метка",v==null?0:v.kind());if(v==null)return;
        ui.paragraph(v.title(),INK);ui.line(KINDS[v.kind()]+" · "+range(v.x(),v.z()),MUTED);
        if(!ui.proof){
            boolean active=client.guide.equals(v.id());
            ui.row("guide",active?"Остановить":"Вести сюда",12,1,"Только направление",()->{
                if(active)client.send("stop");else guide(v.id(),false);
            });
        }
        if(!ui.readOnly()){
            ui.duo("edit","Изменить",()->write(v,false,false),"copyPin","На лист",()->ui.desk.pin(v));
        }
        if(!v.plan().equals(NONE)&&ui.page().plans.containsKey(v.plan()))ui.row("openPlan","Открыть план",8,0,"",()->plan(v.plan()));
        ui.rule();printInk(v.ink());
        if(!ui.readOnly())ui.row("delete","Удалить метку",15,0,"С подтверждением",()->erase("pin",v.id()));
    }
    // The title layout and matching set belong to this particular page. Keep them out of
    // the render loop, especially when a notebook holds hundreds of long Cyrillic entries.
    private Page source;
    private int revision=-1,width=-1,lastKind,epoch;
    private boolean lastStar;
    private String lastSearch;
    private final Map<UUID,List<net.minecraft.util.FormattedCharSequence>> titles=new HashMap<>();
    private final Map<UUID,String> contents=new HashMap<>();
    private final Set<UUID> visible=new HashSet<>();
    private final List<Survey> planResults=new ArrayList<>();
    private List<Pin> results=List.of();
    void invalidate(){source=null;}
    private String terms(Ink ink){return ink.seen()+" "+ink.guess()+" "+ink.answer();}
    private void refresh(){
        var page=ui.page();
        boolean dirty=page!=source||revision!=client.version;
        if(dirty||width!=ui.inner||epoch!=BookArt.epoch){width=ui.inner;epoch=BookArt.epoch;titles.clear();}
        if(!dirty&&filter==lastKind&&onlyStars==lastStar&&search.equals(lastSearch))return;
        if(dirty){
            contents.clear();source=page;revision=client.version;
            page.pins.forEach((key,pin)->contents.put(key,(pin.title()+" "+terms(pin.ink())).toLowerCase(Locale.ROOT)));
        }
        lastKind=filter;lastStar=onlyStars;lastSearch=search;
        String q=search.strip().toLowerCase(Locale.ROOT);
        results=page.pins.values().stream().filter(p->(filter<0||p.kind()==filter)&&(!onlyStars||p.star())
                &&(q.isEmpty()||contents.get(p.id()).contains(q)))
            .sorted(Comparator.comparing(Pin::star).reversed().thenComparing(Pin::title,String.CASE_INSENSITIVE_ORDER)).toList();
        visible.clear();results.forEach(pin->visible.add(pin.id()));
        planResults.clear();
        if(!q.isEmpty())for(var s:page.plans.values())if(s.title.toLowerCase(Locale.ROOT).contains(q)
                ||s.notes.values().stream().anyMatch(ink->terms(ink).toLowerCase(Locale.ROOT).contains(q)))planResults.add(s);
    }
    boolean matches(Pin m){refresh();return visible.contains(m.id());}

    void journal(){
        ui.listPanel("Журнал",9);
        ui.search("search","Поиск по записям",search,s->{search=s;ui.scroll=0;});
        kinds(true);
        refresh();var found=results;
        ui.option("important","Только важные",onlyStars,"Показывать только важные",()->{onlyStars=!onlyStars;ui.scroll=0;});
        ui.beginList();
        if(!ui.readOnly()&&ui.hasDraft()&&search.isBlank())
            ui.row("resume",ui.draftTitle(),8,0,"Вернуться на последний ярус",ui::openDraft);
        if(!ui.page().plans.isEmpty()){
            ui.row("plans","Планы · "+ui.page().plans.size(),8,0,"",()->ui.pane(Pane.PLANS));
            for(var s:planResults)
                ui.row("match"+s.id,s.title,8,0,"",()->plan(s.id));
        }
        if(found.isEmpty()&&planResults.isEmpty())ui.paragraph(ui.page().pins.isEmpty()?(ui.readOnly()?"Здесь нет меток.":"Нажми ПКМ на карте, чтобы отметить место."):"Совпадений нет. Проверь фильтр.",MUTED);
        entries(found);
    }
    void group(){
        ui.panel("Метки рядом",9);
        var found=ui.nearby.stream().map(ui.page().pins::get).filter(Objects::nonNull).toList();
        if(found.isEmpty())ui.paragraph("Этих меток уже нет на странице.",MUTED);
        entries(found);
    }
    private void entries(List<Pin> found){
        refresh();
        int n=0;
        for(var mark:found){
            var title=titles.computeIfAbsent(mark.id(),key->font().split(net.minecraft.network.chat.Component.literal(mark.title()),ui.inner-21));
            int ht=title.size()*10+15;
            if(ui.recordVisible(ht)){
                int a=ui.left(),b=ui.iy;
                boolean hot=ui.over(a,b,ui.inner,ht);
                if(hot){pointed=mark;cut(ui.g,a,b,ui.inner,ht,0xffe6ca94);}
                if(ui.fitsLine(b+5,9))icon(ui.g,mark.kind(),a+3,b+5,TYPES[mark.kind()]);
                int row=b+3;
                for(var line:title){if(ui.fitsLine(row,9))ui.g.drawString(font(),line,a+18,row,INK,false);row+=10;}
                if(ui.fitsLine(row+1,9))text(ui.g,font(),fit(font(),KINDS[mark.kind()]+" · "+range(mark.x(),mark.z())+(mark.star()?"  *":""),ui.inner-21),a+18,row+1,MUTED);
                var hint=ui.fitsLine(b,ht)?"":mark.title();
                if(choosing())ui.hit("stopPin"+n,a,b,ui.inner,ht,hint,()->pickStop(mark.id()));
                else ui.hit("entry"+n,a,b,ui.inner,ht,hint,()->pin(mark.id(),true));
            }
            ui.iy+=ht+1;n++;
        }
    }
    void plans(){
        ui.panel("Планы",8);
        if(!ui.readOnly()&&!ui.recording()&&!client.archive)
            ui.row("manualCave","План здесь",8,1,FolioScreen.LOCAL_HINT,ui::localPlan);
        if(!ui.readOnly()&&ui.hasDraft()){
            ui.row("resume",ui.draftTitle(),12,ui.recording()?1:0,
                ui.recording()?"Вернуться к следу":"Посмотреть без новых замеров",ui::openDraft);
            ui.row("finishTrip","Сохранить и завершить",9,0,"Сохранить план и начать новый след",()->{
                var t=new CompoundTag();t.putBoolean("finish",true);ui.request("savePlan",t);
            });
            ui.row("separate","Сохранить отдельно",18,0,"Новая страница этой вылазки",()->{
                var t=new CompoundTag();t.putBoolean("separate",true);ui.request("savePlan",t);
            });
        }
        if(!ui.readOnly()&&client.prior){
            ui.line("Черновики · "+client.drafts+" / "+Expedition.DRAFTS,client.drafts>=Expedition.DRAFTS?RED:TEAL);
            ui.line("Первый · "+client.oldCells+" кл.",MUTED);
            ui.row("prior","Сохранить первый",9,0,"Самый ранний черновик станет планом",()->{
                var t=new CompoundTag();t.putBoolean("prior",true);ui.request("savePlan",t);
            });
        }
        if(!ui.readOnly()&&(client.prior||ui.hasDraft()&&!ui.savedDraft())){
            if(client.drafts>=Expedition.DRAFTS)ui.paragraph("Ещё одна новая пещера вытеснит первый черновик.",RED);
            ui.paragraph("Сохрани черновики до выхода из игры, смены мира или передачи книги.",MUTED);
        }
        if(ui.page().plans.isEmpty())ui.paragraph("Сохранённые планы появятся здесь.",MUTED);
        int i=0;
        for(var plan:ui.page().plans.values()){
            ui.row("plan"+i++,plan.title,8,0,"Ярусов · "+plan.view().floors.size(),()->plan(plan.id));
        }
    }
    void planPane(){
        var s=ui.plan();ui.panel("План",8);if(s==null)return;
        if(!ui.readOnly()){
            ui.field("title","Название плана",s.title,80,false,v->{});
            ui.duo("titlePlan","Подписать",()->{
                var t=ref(s.id);t.putString("title",ui.fields.get("title").getValue().strip());ui.request("titlePlan",t);
            },"copyPlan","На лист",()->ui.desk.plan(s));
        }else ui.paragraph(s.title,INK);
        ui.line("Ярусов · "+s.view().floors.size()+"   Записей · "+s.notes.size(),MUTED);
        if(!ui.readOnly()&&client.live!=null&&s.overlap(client.live)>0){
            ui.row("extend","Дополнить план",13,0,"Добавить новые наблюдения",()->ui.request("savePlan",ref(s.id)));
        }
        if(!ui.readOnly())ui.paragraph("Нажми на участок плана, чтобы оставить запись.",TEAL);
        for(var e:s.notes.entrySet()){
            var v=e.getValue();var c=e.getKey();
            String title=!v.seen().isBlank()?v.seen():!v.guess().isBlank()?v.guess():v.answer();
            ui.row("note"+c.asLong(),title,9,0,title,()->{ui.cave.level=s.view().level(c.getY());cell(c);});
        }
        ui.row("plans","Все планы",8,0,"",()->ui.pane(Pane.PLANS));
        if(!ui.readOnly())ui.row("delete","Удалить план",15,0,"С подтверждением",()->erase("plan",s.id));
    }
    void notePane(){
        ui.panel("Запись на плане",9);
        if(ui.readOnly()){printInk(ink());return;}
        bits(true);ui.row("saveNote","Записать",18,1,"Сохранить в этом плане",this::saveNote);
        if(ui.plan()!=null&&ui.plan().notes.containsKey(ui.here))ui.row("eraseNote","Удалить запись",15,0,"С подтверждением",()->erase("note",ui.planId));
        ui.paragraph("На лист можно вынести только наблюдение.",MUTED);
    }
    void routes(){
        ui.panel("Маршруты",10);
        if(!ui.readOnly())ui.row("newRoute","Проложить путь",13,1,"Отметь точки на карте",()->editPath(null,false));
        if(!client.guide.equals(NONE)&&!ui.proof)ui.row("stop","Остановить",15,0,"Метки сохранятся",()->client.send("stop"));
        if(ui.page().routes.isEmpty())ui.paragraph(ui.readOnly()?"На листе нет пути.":"Выбирай ориентиры по порядку. Линия указывает направление. За проходимость отвечаешь ты.",MUTED);
        int i=0;
        for(var path:ui.page().routes.values()){
            ui.row("route"+i++,path.title(),path.sealed()?19:10,path.id().equals(client.guide)?1:0,path.title(),()->route(path.id()));
            if(path.sealed())ui.line(path.done()?"Завершён":"Печать "+(path.stage()+1)+" из "+path.total(),TEAL);
        }
    }
    void routePane(){
        ui.panel("Маршрут",10);
        var path=ui.page().routes.get(ui.routeId);if(path==null)return;
        ui.paragraph(path.title(),INK);
        if(path.sealed()){
            Bearing.progress(ui,path);
            if(!path.done())ui.line("Печать "+(path.stage()+1)+" из "+path.total(),RED);
            if(path.done()){
                if(ui.lineVisible(30)){
                    Bearing.wax(ui.g,ui.left()+13,ui.iy+14,0,true);
                    text(ui.g,font(),"Путь пройден",ui.left()+34,ui.iy+5,TEAL);
                    text(ui.g,font(),"Печати · "+path.total()+" / "+path.total(),ui.left()+34,ui.iy+17,INK);
                }
                ui.iy+=37;
            }else ui.paragraph(path.visible().title()+" · "+range(path.visible().x(),path.visible().z()),INK);
        }
        if(!ui.proof&&!path.done()){
            if(path.id().equals(client.guide))ui.row("stop","Остановить",15,1,"",()->client.send("stop"));
            else{
                ui.row("forward",path.sealed()?"Идти к печати":"Вести вперёд",10,1,"",()->guide(path.id(),false));
                if(!path.sealed())ui.row("reverse","В обратную сторону",22,0,"",()->guide(path.id(),true));
            }
        }
        if(!ui.readOnly()){
            if(!path.sealed())ui.duo("pathEdit","Изменить",()->editPath(path,false),"copyPath","На лист",()->ui.desk.route(path));
            ui.row("delete","Удалить путь",15,0,"С подтверждением",()->erase("route",path.id()));
        }
        if(!path.sealed()){
            ui.paragraph("Линия показывает курс. На пути могут быть препятствия.",MUTED);
            int i=1;for(var v:path.points())ui.row("way"+i,i+++" · "+v.title(),-1,0,range(v.x(),v.z()),()->ui.land.center(v.x()+.5,v.z()+.5));
        }else if(!path.done())ui.paragraph(path.stage()+1==path.total()?"Последняя печать. Войди в рамку, чтобы закончить путь.":"Войди в рамку с включённым ведением, чтобы открыть следующую печать.",MUTED);
    }
    void editPath(Route path,boolean copy){
        fresh=path==null;forging=copy;
        ui.routeId=fresh?UUID.randomUUID():path.id();pathName=fresh?"":path.title();
        stops.clear();if(path!=null)stops.addAll(path.points());
        ui.below=false;ui.pane(Pane.PATH);selected=0;
        if(fresh)ui.tool=Tool.ROUTE;
    }
    private List<UUID> candidates=List.of();
    boolean choosing(){return !candidates.isEmpty();}
    void dismiss(){candidates=List.of();}
    void closeChoice(){
        dismiss();ui.scroll=0;ui.clearInputs();
    }
    void mapStop(int x,int z,Callouts.Spot picked){
        if(picked!=null&&picked.members.size()>1){
            ui.clearInputs();ui.scroll=0;ui.noticeEnd=0;
            candidates=picked.members.stream().map(Pin::id).toList();
            return;
        }
        if(choosing())closeChoice();
        place(x,z,picked==null?null:picked.members.getFirst());
    }
    private void pickStop(UUID id){
        Pin pin=ui.page().pins.get(id);
        closeChoice();
        if(pin==null){ui.tell("Метки уже нет на странице",true);return;}
        place(pin.x(),pin.z(),pin);
    }
    private void place(int x,int z,Pin picked){
        int i=ui.tool==Tool.MOVE_STOP?selected:stops.size();
        if(i>=WAYPOINTS){ui.tell("Предел · "+WAYPOINTS+" точки",true);return;}
        String label=i<stops.size()?stops.get(i).title():"Ориентир "+(i+1);
        if(picked!=null){label=picked.title();x=picked.x();z=picked.z();}
        if(i>0&&stops.get(i-1).reached(x,z)||i+1<stops.size()&&stops.get(i+1).reached(x,z)){
            ui.tell("Разнеси соседние этапы по разным участкам",true);return;
        }
        var stop=new Stop(x,z,label);
        if(i==stops.size())stops.add(stop);else{stops.set(i,stop);ui.tool=Tool.READ;}
        selected=i;ui.clearInputs();
    }
    void endPath(){if(choosing())closeChoice();ui.tool=Tool.READ;ui.clearInputs();}
    void savePath(){
        var path=new Route(ui.routeId,pathName.isBlank()?"Поход":pathName.strip(),stops,-1,stops.size());
        if(!path.valid(false)){ui.tell("Разнеси соседние цели по разным участкам",true);return;}
        if(forging){ui.desk.draftRoute=path;ui.desk.returnDraft();return;}
        var t=path.tag(false);t.putBoolean("new",fresh);ui.request("route",t);
    }
    void changeStop(int delta){
        if(stops.isEmpty())return;
        selected=Math.floorMod(selected+delta,stops.size());var v=stops.get(selected);
        ui.land.center(v.x()+.5,v.z()+.5);ui.clearInputs();
    }
    void pathPane(){
        if(choosing()){
            ui.panel("Метка для пути",10);
            ui.paragraph("Какое место включить в путь?",TEAL);
            entries(candidates.stream().map(ui.page().pins::get).filter(Objects::nonNull).toList());
            return;
        }
        ui.panel(forging?"Копия пути":"Чертим путь",10);
        ui.field("routeName","Название похода",pathName,80,false,v->pathName=v);
        ui.row("addStop",ui.tool==Tool.ROUTE?"Закончить расстановку":"Добавить точки",13,0,"ЛКМ на карте",()->{
            if(ui.tool==Tool.ROUTE)endPath();else ui.tool=Tool.ROUTE;
        });
        if(stops.isEmpty()){ui.paragraph("Нажимай на карту по порядку. ПКМ завершит расстановку.",TEAL);return;}
        ui.row("savePath",forging?"Только в копии":"Записать путь",18,1,"",this::savePath);
        ui.rule();ui.duo("prevStop","<  "+(selected+1),()->changeStop(-1),"nextStop",stops.size()+"  >",()->changeStop(1));
        var v=stops.get(selected);
        ui.field("stop","Подсказка",v.title(),80,false,t->{
            var at=stops.get(selected);stops.set(selected,new Stop(at.x(),at.z(),t));
        });
        ui.duo("up","Раньше",()->{if(selected>0){Collections.swap(stops,selected,selected-1);changeStop(-1);}},
            "down","Позже",()->{if(selected+1<stops.size()){Collections.swap(stops,selected,selected+1);changeStop(1);}});
        ui.duo("moveStop","Перенести",()->ui.tool=Tool.MOVE_STOP,"removeStop","Убрать",()->{
            stops.remove(selected);selected=Math.max(0,selected-1);ui.clearInputs();ui.tool=Tool.READ;
        });
    }
}
