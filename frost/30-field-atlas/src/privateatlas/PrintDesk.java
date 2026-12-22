package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import static privateatlas.Folio.*;
import static privateatlas.FolioScreen.*;
import static privateatlas.Stationery.*;

/** One flow for excerpts, map windows, field notes, plans, ordinary routes and seals. */
final class PrintDesk {
    final FolioScreen ui;
    final FolioClient client;
    Bounds area;
    final Redactions redactions=new Redactions();
    Redactions.Cut pendingCut;
    final Set<UUID> marks=new LinkedHashSet<>(),plans=new LinkedHashSet<>();
    boolean allMarks,allPlans,sealed,replace;
    Pin draft;
    Route draftRoute;
    CompoundTag courseEdit;
    boolean plain,passages;
    UUID route=NONE;
    UUID destination=NONE;
    String archiveName="";
    CompoundTag summary;
    double oldX,oldZ,oldScale;
    PrintDesk(FolioScreen ui){this.ui=ui;this.client=ui.client;}
    void reset(){
        redactions.cuts.clear();pendingCut=null;area=null;marks.clear();plans.clear();allMarks=allPlans=sealed=plain=passages=false;courseEdit=null;
        included.clear();available.clear();listed=-1;
        draft=null;draftRoute=null;route=NONE;destination=NONE;archiveName="";ui.proof=false;client.proof=null;
    }
    void open(){reset();ui.pane(Pane.COPIES);}
    void startArea(){
        reset();ui.mapTab();ui.pane(Pane.MAP);ui.tool=Tool.AREA;
        ui.tell("Зажми ЛКМ и обведи район",false);
    }
    void select(double x,double y){
        int a=ui.land.blockX(ui.pressedX)>>4,b=ui.land.blockZ(ui.pressedY)>>4;
        int c=ui.land.blockX(Math.clamp(x,ui.land.x,ui.land.x+ui.land.w-1))>>4;
        int d=ui.land.blockZ(Math.clamp(y,ui.land.y,ui.land.y+ui.land.h-1))>>4;
        area=new Bounds(Math.min(a,c),Math.min(b,d),Math.abs(a-c)+1,Math.abs(b-d)+1);
    }
    void pin(Pin m){
        reset();marks.add(m.id());ui.pane(Pane.CUT);
    }
    void plan(Survey s){reset();plans.add(s.id);ui.pane(Pane.CUT);}
    void route(Route r){reset();route=r.id();ui.pane(Pane.CUT);}
    void returnDraft(){listed=-1;ui.notes.forging=false;ui.pane(Pane.CUT);}
    void initView(){
        var p=ui.page();ui.below=false;ui.pinId=ui.routeId=ui.planId=NONE;
        if(!p.plans.isEmpty()&&p.land.isEmpty()&&p.pins.isEmpty()&&p.routes.isEmpty()){
            ui.planId=p.plans.keySet().iterator().next();ui.below=true;ui.needsFit=true;
        }
    }
    void back(){
        client.send("cancel");ui.proof=false;client.proof=null;client.preview=0;
        ui.below=false;ui.planId=ui.pinId=ui.routeId=NONE;
        ui.land.center(oldX,oldZ);ui.land.scale=oldScale;ui.pane(Pane.CUT);
        if(area!=null&&area.valid())ui.land.fitArea(area,oldScale);
    }
    void preview(){
        oldX=ui.land.cx;oldZ=ui.land.cz;oldScale=ui.land.scale;
        var t=new CompoundTag();if(area!=null)t.put("area",area.tag());
        updateChoices();Observation.select(t,ui.page(),included);
        t.putBoolean("allPins",allMarks);t.putBoolean("allPlans",allPlans);
        Transfers.select(t,"pins",marks);Transfers.select(t,"plans",plans);
        if(draft!=null&&marks.contains(draft.id()))t.put("edit",draft.tag());
        if(!route.equals(NONE)){
            t.putUUID("route",route);t.putBoolean("seal",sealed);
            if(courseEdit!=null)t.put("courseEdit",courseEdit);
            else if(draftRoute!=null)t.put("routeEdit",draftRoute.tag(false));
            t.putBoolean("plain",plain);t.putBoolean("passages",passages&&!sealed);
        }
        redactions.write(t);ui.request("print",t);
    }
    void chooseBook(boolean replace){
        this.replace=replace&&!client.sheet;destination=NONE;
        archiveName=this.replace?"Архив базы":"";
        ui.pane(Pane.DEST);
    }
    void propose(UUID id,int slot){
        destination=id;var t=ref(id);t.putInt("slot",slot);
        t.putString("name",archiveName);t.putBoolean("replace",replace);
        ui.request("merge",t);
    }
    void confirm(){
        var t=new CompoundTag();t.putLong("nonce",client.preview);ui.request("confirm",t);
    }
    void render(){
        switch(ui.pane){
            case COPIES -> options();
            case CUT -> cut();
            case HIDE -> conceal();
            case OBSERVATIONS -> observations();
            case PROOF -> proof();
            case DEST -> destination();
            case REVIEW -> review();
            default -> throw new IllegalStateException();
        }
        ui.endPanel();
    }
    void options(){
        ui.panel("Копии",11);
        ui.row("area","Обвести район",7,1,"Рамка на карте",this::startArea);
        ui.row("select","Выбрать записи",9,0,"Метки, планы и путь",()->ui.pane(Pane.CUT));
        ui.line(SheetPaper.available(Minecraft.getInstance().player)?"Лист · 1 бумага":"Для листа нужна бумага",MUTED);
        ui.rule();
        ui.row("archive","Снять архив",6,1,"Полная копия во вторую книгу",()->chooseBook(true));
        ui.row("combine","Дополнить книгу",13,0,"Сохранить прежние записи",()->chooseBook(false));
        ui.paragraph("Возьми второй атлас. В архив войдут и личные записи.",MUTED);
    }
    // A widening selection is never permission to disclose additional text.
    final Set<Observation> included=new LinkedHashSet<>();
    final List<Observation> available=new ArrayList<>();
    private int listed=-1;
    private void updateChoices(){
        if(listed==client.version)return;
        listed=client.version;available.clear();wrappedWidth=-1;
        for(var row:Observation.rows(ui.page())){
            if(area!=null&&!area.contains(row.x(),row.z()))continue;
            if(row.cell()==null){
                if(!allMarks&&!marks.contains(row.owner())||draft!=null&&row.owner().equals(draft.id()))continue;
            }else if(!allPlans&&!plans.contains(row.owner()))continue;
            available.add(row);
        }
        included.retainAll(new HashSet<>(available));
    }
    private void changeContents(){listed=-1;updateChoices();}
    private void disclosure(){
        updateChoices();
        if(available.isEmpty())return;
        int n=available.size(),k=included.size();
        String label=n==1?"Наблюдение":k==0||k==n?"Все наблюдения · "+n:"Наблюдения · "+k+" из "+n;
        String clue=n==1?available.getFirst().text():"Только тексты наблюдений. Версии и разгадки останутся в книге";
        boolean partial=k>0&&k<n;
        ui.option("notes",label,n==k,partial,partial?"Нажми, чтобы убрать все наблюдения":clue,()->{
            if(!included.isEmpty())included.clear();else included.addAll(available);
        });
        if(n>1)ui.row("chooseNotes","Выбрать отдельно",9,0,"Укажи, какие записи можно читать",()->{filter="";ui.pane(Pane.OBSERVATIONS);});
    }
    private record Row(Observation key,String label,String search,List<net.minecraft.util.FormattedCharSequence> lines){}
    private final List<Row> rows=new ArrayList<>();
    private int wrappedWidth=-1,epoch;
    private String filter="";
    private void observations(){
        updateChoices();
        ui.listPanel("Наблюдения",9);
        ui.row("returnNotes","Готово · "+included.size()+" из "+available.size(),13,1,"К составу листа",ui::onClose);
        if(available.size()>6)ui.search("findNote","Место или текст",filter,s->{filter=s;ui.scroll=0;});
        ui.beginList();
        ui.paragraph("Отметь, что можно прочесть. Версии и разгадки останутся в книге.",MUTED);
        var font=Minecraft.getInstance().font;
        if(wrappedWidth!=ui.inner||epoch!=BookArt.epoch){
            epoch=BookArt.epoch;
            rows.clear();wrappedWidth=ui.inner;
            for(var key:available){
                String owner=(key.cell()==null?"Метка · ":"План · ")+key.title();
                var lines=font.split(net.minecraft.network.chat.Component.literal(key.text()),ui.inner-17);
                rows.add(new Row(key,owner,(key.title()+" "+key.text()).toLowerCase(Locale.ROOT),lines));
            }
        }
        int n=0;String q=filter.strip().toLowerCase(Locale.ROOT);
        for(var row:rows){
            if(!q.isEmpty()&&!row.search.contains(q))continue;
            int height=19+row.lines.size()*11;
            if(ui.recordVisible(height)){
                int x=ui.left(),y=ui.iy;
                boolean checked=included.contains(row.key);
                if(ui.over(x,y,ui.inner,height-1))Stationery.cut(ui.g,x,y,ui.inner,height-1,0x53be9245);
                if(ui.fitsLine(y+2,12)){
                    ui.checkBox(x+2,y+2,checked,false);
                    text(ui.g,font,fit(font,row.label,ui.inner-18),x+17,y+4,checked?TEAL:MUTED);
                }
                int top=y+16;
                for(var line:row.lines){if(ui.fitsLine(top,9))ui.g.drawString(font,line,x+17,top,INK,false);top+=11;}
                ui.hit("include"+n,x,y,ui.inner,height-1,font.width(row.label)>ui.inner-18?row.label:"",()->{
                    if(!included.remove(row.key))included.add(row.key);
                });
            }
            ui.iy+=height;n++;
        }
        if(n==0)ui.paragraph("Совпадений нет. Измени запрос.",MUTED);
    }
    private void conceal(){
        ui.panel("Скрыть на листе",18);
        int n=redactions.cuts.size();
        ui.paragraph("Обведи мышью тайную комнату или проход. Правая кнопка убирает последнее выделение.",INK);
        ui.row("applyCuts","К составу листа",11,1,"Проверь результат перед печатью",this::returnDraft);
        if(n>0){
            ui.row("undoCut","Отменить последнее",22,0,"",this::undoCut);
            ui.row("clearCuts","Показать всё",15,0,"",()->redactions.cuts.clear());
        }
        ui.rule();
        ui.line("Скрыто участков · "+n+" / "+Redactions.MAX,TEAL);
        ui.paragraph("На всех этажах исчезнут постройки, проходы, метки и заметки. Рельеф останется.",MUTED);
        ui.paragraph("Разметка видна только тебе. Проверь названия и текст подсказок.",MUTED);
    }
    private void startCut(){
        ui.below=false;ui.pane(Pane.HIDE);
        if(plans.size()==1){
            var s=ui.page().plans.get(plans.iterator().next());
            if(s!=null)GuideInk.fitPlan(ui.land,s);
        }else if(area!=null)ui.land.fitArea(area,6);
        else if(draftRoute!=null&&draftRoute.exact())GuideInk.fit(ui.land,draftRoute.course(),0,draftRoute.course().last(),0,0,0);
    }
    void undoCut(){if(!redactions.cuts.isEmpty())redactions.cuts.removeLast();}
    void dragCut(double x,double y){
        var c=ui.land;
        int a=c.blockX(ui.pressedX),b=c.blockZ(ui.pressedY);
        int u=c.blockX(Math.clamp(x,c.x,c.x+c.w-1)),v=c.blockZ(Math.clamp(y,c.y,c.y+c.h-1));
        if(!position(a,b)||!position(u,v))return;
        pendingCut=new Redactions.Cut(Math.min(a,u),Math.min(b,v),Math.max(a,u),Math.max(b,v));
    }
    void endCut(){
        if(pendingCut==null)return;
        if(redactions.cuts.size()>=Redactions.MAX)ui.tell("Можно скрыть до "+Redactions.MAX+" участков",true);
        else redactions.cuts.add(pendingCut);
        pendingCut=null;
    }
    void drawCuts(){
        for(var cut:redactions.cuts)drawCut(cut);
        if(pendingCut!=null)drawCut(pendingCut);
    }
    private void drawCut(Redactions.Cut cut){
        var c=ui.land;var g=ui.g;
        int a=c.sx(cut.x()),b=c.sy(cut.z()),u=Math.max(a+1,c.sx(cut.endX()+1)),v=Math.max(b+1,c.sy(cut.endZ()+1));
        if(u<=c.x||a>=c.x+c.w||v<=c.y||b>=c.y+c.h)return;
        g.fill(a,b,u,v,0x94f7dfb5);outline(g,a,b,u-a,v-b,RED);
        int x1=Math.max(a,c.x),x2=Math.min(u,c.x+c.w),y1=Math.max(b,c.y),y2=Math.min(v,c.y+c.h);
        for(int k=x1-y2;k<x2-y1;k+=6){
            int start=Math.max(x1,k+y1),end=Math.min(x2,k+y2);
            line(g,start,start-k,end,end-k,1,0x998e4431);
        }
    }
    private void cut(){
        ui.panel("Что попадёт на лист",11);
        var page=ui.page();
        boolean any=area!=null||!marks.isEmpty()||!plans.isEmpty()||!route.equals(NONE);
        if(area!=null){
            ui.line("Район · "+area.w()*16+" × "+area.h()*16+" бл.",TEAL);
            ui.option("allPins","Метки в рамке",allMarks,"Только внутри района",()->{allMarks=!allMarks;marks.clear();draft=null;changeContents();});
            ui.option("allPlans","Фрагменты планов",allPlans,"Обрезаются по границе",()->{allPlans=!allPlans;plans.clear();changeContents();});
        }
        var selected=page.routes.get(route);
        boolean exact=selected!=null&&selected.exact();
        if(selected!=null)ui.option("seal","Под печатью",sealed,"Следующий отрезок откроется по прибытии",()->{sealed=!sealed;if(sealed)passages=false;});
        if(exact){
            var path=draftRoute==null?selected:draftRoute;
            ui.line(path.course().size()+" шагов · "+(plain?0:path.course().signs.size())+" поясн.",TEAL);
            ui.option("directions","С пояснениями",!plain,"Подписи остановок и описание",()->plain=!plain);
            if(!sealed&&(courseEdit==null||courseEdit.getInt("dx")==0&&courseEdit.getInt("dz")==0))
                ui.option("passages","План вдоль пути",passages,"Только известный пол рядом со следом, без чужих заметок",()->passages=!passages);
            if(sealed)ui.line("Видно по одному участку",MUTED);
        }
        if(sealed&&!route.equals(NONE)&&(area!=null||!marks.isEmpty()||!plans.isEmpty()))
            ui.paragraph("Печать скрывает только следующие шаги. Остальной лист виден сразу.",RED);
        disclosure();
        ui.row("preview","Посмотреть лист",11,1,any?"Проверить перед печатью":"Выбери хотя бы одну запись",any?this::preview:null);
        if(area!=null||!plans.isEmpty()||passages||!redactions.cuts.isEmpty())
            ui.row("omit",redactions.cuts.isEmpty()?"Скрыть участок":"Скрыто · "+redactions.cuts.size(),18,0,"Спрятать комнату или проход только в копии",this::startCut);
        if(marks.size()==1&&!allMarks){
            var original=page.pins.get(marks.iterator().next());
            if(original!=null)ui.row("alter","Изменить копию",18,0,"Перенеси точку или измени подпись только на листе",()->ui.notes.write(draft==null?original:draft,false,true));
        }
        if(selected!=null)ui.row("alterRoute","Изменить путь",10,0,"Только в копии",()->{if(exact)ui.walk.begin(selected,true);else ui.notes.editPath(draftRoute==null?selected:draftRoute,true);});
        if(draft!=null||draftRoute!=null)ui.row("undo","Вернуть исходное",22,0,"",()->{draft=null;draftRoute=null;courseEdit=null;changeContents();});
        if(area!=null)ui.row("frame","Выбрать заново",7,0,"",this::startArea);
        ui.rule();
        int n=0;
        if(!allMarks)for(var v:page.pins.values()){
            if(area!=null&&!area.contains(v.x(),v.z()))continue;
            ui.option("pickPin"+n++,v.title(),marks.contains(v.id()),v.title(),()->{
                if(!marks.remove(v.id()))marks.add(v.id());else if(draft!=null&&draft.id().equals(v.id()))draft=null;
                changeContents();
            });
        }
        if(!allPlans)for(var v:page.plans.values()){
            if(area!=null&&v.cells.keySet().stream().noneMatch(c->area.contains(c.getX(),c.getZ())))continue;
            ui.option("pickPlan"+n++,"План · "+v.title,plans.contains(v.id),v.title,()->{if(!plans.remove(v.id))plans.add(v.id);changeContents();});
        }
        for(var r:page.routes.values()){
            if(r.sealed())continue;
            if(area!=null&&r.points().stream().anyMatch(stop->!area.contains(stop.x(),stop.z())))continue;
            ui.option("pickRoute"+n++,"Путь · "+r.title(),r.id().equals(route),r.title(),()->{
                route=route.equals(r.id())?NONE:r.id();draftRoute=null;sealed=passages=plain=false;courseEdit=null;
            });
        }
        if(n==0&&!any)ui.paragraph("Отметь место или исследуй постройку с книгой.",MUTED);
    }
    private void proof(){
        var page=ui.page();boolean incoming=client.sheet;
        ui.panel(incoming?"Лист разведки":"Предпросмотр",11);
        ui.paragraph(incoming?client.name:client.proofTitle,TEAL);
        if(client.away){ui.paragraph("Этот лист из другого измерения. Открой его там.",RED);return;}
        if(page.bounds!=null)ui.line(page.bounds.w()*16+" × "+page.bounds.h()*16+" бл. · "+page.land.size()+" уч.",MUTED);
        if(incoming){
            for(var path:page.routes.values())if(path.exact()&&!path.done()){
                if(path.id().equals(client.guide))ui.row("details","Управление путём",10,1,"",()->ui.notes.route(path.id()));
                else ui.row("forward","Идти по пути",10,1,path.title(),()->ui.walk.start(path,false,-1));
            }
            ui.row("paste","Вклеить в атлас",13,0,"Выбери книгу",()->chooseBook(false));
        }
        else{
            boolean paper=SheetPaper.available(Minecraft.getInstance().player);
            ui.row("confirm","Печать · 1 бумага",11,1,paper?"Получишь один лист":"Возьми обычную бумагу в инвентарь",paper?this::confirm:null);
            if(!paper)ui.paragraph("Нужна обычная бумага в инвентаре.",RED);
            ui.row("revise","Изменить состав",22,0,"",this::back);
        }
        ui.rule();
        if(ui.below&&(!page.land.isEmpty()||!page.pins.isEmpty()))ui.row("surface","Район",7,0,"",ui::mapTab);
        int n=0;
        for(var path:page.routes.values()){
            ui.row("route"+n++,path.title(),path.sealed()?19:10,0,path.title(),()->ui.notes.route(path.id()));
            if(path.exact()&&!path.sealed())ui.line(path.course().size()+" шагов · "+path.course().signs.size()+" поясн.",TEAL);
            if(path.sealed()){
                Bearing.progress(ui,path);
                ui.paragraph(path.done()?"Печати открыты":"Печать "+(path.stage()+1)+" из "+path.total()+" · "+path.visible().title(),RED);
                ui.paragraph(path.done()?"Путь завершён.":incoming?path.exact()?"Дойди до знака на нужном этаже.":"Нажми на печать и выбери «Идти к печати».":"Другие точки откроются по очереди в пути.",MUTED);
            }
        }
        for(var p:page.plans.values())ui.row("plan"+n++,p.title,8,0,p.title,()->ui.notes.plan(p.id));
        for(var p:page.pins.values()){
            ui.row("mark"+n++,p.title(),p.kind(),0,p.title(),()->ui.notes.pin(p.id(),true));
            if(page.pins.size()==1&&page.routes.isEmpty()){
                ui.line(KINDS[p.kind()]+(incoming?" · "+ui.notes.range(p.x(),p.z()):""),MUTED);
                if(!p.ink().seen().isBlank())ui.notes.printInk(p.ink());
                else if(page.land.isEmpty())ui.paragraph("Только положение метки. Окрестности на лист не нанесены.",MUTED);
            }
        }
        if(incoming)ui.row("burn","Уничтожить лист",20,0,"Требуется удержание",()->{ui.prior=Pane.PROOF;ui.pane(Pane.BURN);});
    }
    private void destination(){
        ui.panel(client.sheet?"Куда вклеить":replace?"Домашний архив":"Куда добавить",6);
        if(replace)ui.field("archiveName","Название архива",archiveName,40,false,s->archiveName=s);
        var p=Minecraft.getInstance().player;int found=0;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            if(i>=36&&i!=40)continue;
            ItemStack item=inv.getItem(i);
            boolean blank=PrivateAtlas.blank(item);
            if(!PrivateAtlas.book(item)&&!blank)continue;
            UUID id=PrivateAtlas.key(item);int slot=i;
            if(id.equals(NONE)&&!blank||id.equals(client.id))continue;
            String name=blank?(item.getCount()>1?"Пустой · 1 из "+item.getCount():"Пустой атлас"):item.getHoverName().getString();
            ui.row("dest"+found++,name,6,0,name,()->propose(id,slot));
            ui.line(i==40?"Левая рука":i<9?"Пояс · "+(i+1):"Инвентарь · "+(i-8),MUTED);
        }
        if(found==0)ui.paragraph("Нужен второй атлас в инвентаре. Подойдёт и пустой. Если он в рюкзаке, достань его.",RED);
        else ui.paragraph(client.sheet?"После вклейки лист останется только в книге.":replace?"Все страницы с личными записями. Проверь книгу перед заменой.":"Обе книги останутся у тебя.",MUTED);
    }
    private void review(){
        ui.panel(replace?"Снимок книги":"Сверка записей",6);
        var t=summary;
        if(t==null)return;
        ui.paragraph(replace?"Новый архив «"+t.getString("name")+"»":"В «"+t.getString("to")+"»",INK);
        boolean overwrite=replace&&!t.getBoolean("empty");
        if(overwrite)ui.paragraph("Вместо «"+t.getString("to")+"»",RED);
        int pins=t.getInt("pins"),plans=t.getInt("plans"),routes=t.getInt("routes"),land=t.getInt("land");
        ui.rule();
        ui.line(replace?"Состав снимка":"Добавится в книгу",TEAL);
        ui.line("Участки · "+land+"   Метки · "+pins,INK);
        ui.line("Планы · "+plans+"   Пути · "+routes,INK);
        int conflicts=t.getInt("conflicts");
        if(replace&&!t.getBoolean("empty"))ui.paragraph("Все прежние страницы этой книги будут заменены.",RED);
        if(!replace){
            ui.line("Уже известно · "+t.getInt("known"),MUTED);
            if(t.getInt("advanced")>0)ui.line("Продолжено путей · "+t.getInt("advanced"),TEAL);
            if(conflicts>0)ui.paragraph("Совпадения · "+conflicts+". «"+t.getString("sample")+"». Обе версии сохранятся.",RED);
        }
        if(client.sheet)ui.line("Лист вклеится и исчезнет из сумки",RED);
        boolean duplicate=pins+plans+routes+land==0;
        String action=replace?overwrite?"Заменить архив":"Создать архив":
            duplicate?"Убрать повтор":conflicts>0?"Сохранить обе версии":client.sheet?"Вклеить":"Дополнить";
        if(duplicate)ui.paragraph(client.sheet?"Всё уже известно. Можно убрать лист или оставить его себе.":"Всё уже записано.",TEAL);
        if(client.sheet||replace||!duplicate)ui.row("confirm",action,replace?6:13,overwrite?2:1,"",this::confirm);
        ui.row("cancel","Отмена",22,0,"",ui::onClose);
    }
}
