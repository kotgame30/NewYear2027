package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import static privateatlas.Folio.*;
import static privateatlas.FolioScreen.*;
import static privateatlas.Stationery.*;

/** Everything in this slip is pinned to a walk and an ordinal, never to the nearest XZ alone. */
final class GuideDesk {
    final FolioScreen ui;
    final FolioClient client;
    Trail source=Trail.EMPTY;
    final TreeMap<Integer,Trail.Sign> signs=new TreeMap<>();
    UUID original=NONE;
    long serial;
    int index,from,to,entry,dx,dz,kind;
    boolean tidy,copy,shifting;
    String title="",about="",message="";
    GuideDesk(FolioScreen ui){this.ui=ui;client=ui.client;}

    boolean ready(){return !ui.readOnly()&&ui.page().journal.size()>1;}
    void begin(){begin(null,false);}
    void begin(Route route,boolean sheet){
        var journal=ui.page().journal;
        if(route==null&&!ready()){ui.tell("Пройди несколько шагов с книгой",false);return;}
        copy=sheet;shifting=tidy=false;dx=dz=0;
        source=route==null?journal.trail():route.course();
        serial=journal.first();original=route==null?NONE:route.id();
        title=route==null?"Путь "+(ui.page().routes.size()+1):route.title();
        about=route==null?"":route.description();
        signs.clear();signs.putAll(source.signs);
        entry=route==null?journal.entry():0;
        if(entry>=source.last())entry=0;
        if(route==null&&entry==0)for(int i=source.last()-1;i>0;i--)
            if(source.steps.get(i).edge()==Trail.BREAK){entry=i;break;}
        from=entry;to=source.last();
        if(copy&&ui.desk.courseEdit!=null){
            var edit=ui.desk.courseEdit;
            title=edit.getString("title");about=edit.getString("about");from=edit.getInt("from");to=edit.getInt("to");
            dx=edit.getInt("dx");dz=edit.getInt("dz");tidy=edit.getBoolean("tidy");
            signs.clear();signs.putAll(Trail.readSigns(edit,source.size()));
        }
        ui.below=false;ui.pane(Pane.COURSE);
        select(from,false);fit();
    }
    void back(){
        if(copy)ui.desk.returnDraft();
        else if(!original.equals(NONE))ui.notes.route(original);
        else ui.map();
    }
    void fit(){GuideInk.fit(ui.land,source,from,to,dx,dz,24);}
    void select(int i,boolean reveal){
        index=Math.clamp(i,0,source.last());
        var sign=signs.get(index);kind=sign==null?0:sign.type();message=sign==null?"":sign.text();
        ui.clearInputs();
        if(reveal){var p=source.point(index);ui.notes.reveal(p.getX()+dx,p.getZ()+dz,false);}
    }
    void pick(double x,double y){
        var c=ui.land;
        if(shifting){
            var p=source.point(index);
            dx=Math.clamp(c.blockX(x)-p.getX(),-8192,8192);dz=Math.clamp(c.blockZ(y)-p.getZ(),-8192,8192);
            shifting=false;fit();return;
        }
        int best=-1;double distance=Math.max(9,c.scale*1.4);
        // Cycle repeated visits, including an upstairs and downstairs passage over the same tile.
        for(int n=1;n<=source.size();n++){
            int i=(index+n)%source.size();var p=source.point(i);
            double d=Math.hypot(x-c.sx(p.getX()+dx+.5),y-c.sy(p.getZ()+dz+.5));
            if(d<distance){distance=d;best=i;}
        }
        if(best>=0)select(best,false);
        else ui.tell("Нажми на след или выбери шаг на ленте высот",false);
    }
    private boolean mark(boolean keep){
        if(!keep&&message.isBlank()&&!signs.containsKey(index))return true;
        if(!clean(message,88)){ui.tell("Убери специальные символы",true);return false;}
        if(signs.size()>=Trail.SIGNS&&!signs.containsKey(index)){ui.tell("До "+Trail.SIGNS+" пояснений",true);return false;}
        signs.put(index,new Trail.Sign(kind,message.strip()));return true;
    }
    private void save(){
        if(!name(title.strip())){ui.tell("Дай пути название",true);return;}
        if(!clean(about,120)){ui.tell("Убери специальные символы из описания",true);return;}
        if(!mark(false))return;
        var t=ref(original);
        t.putBoolean("new",original.equals(NONE));t.putLong("first",serial);t.putInt("count",source.size());
        t.putString("title",title.strip());t.putString("about",about.strip());
        t.putInt("from",from);t.putInt("to",to);t.putBoolean("tidy",tidy);
        t.putInt("dx",dx);t.putInt("dz",dz);Trail.writeSigns(t,signs);
        if(copy){
            try{
                ui.desk.draftRoute=ui.page().routes.get(original).redact(original,t,true);
                ui.desk.courseEdit=t;
                if(dx!=0||dz!=0)ui.desk.passages=false;
                ui.desk.returnDraft();
            }catch(IllegalArgumentException|Transfers.Refusal ex){ui.tell("Проверь границы отрезка",true);}
        }else ui.request("capture",t);
    }
    void stamp(){
        var j=ui.page().journal;
        if(j.size()==0){ui.tell("Сначала сделай шаг с книгой",false);return;}
        serial=j.end()-1;
        var sign=j.trail().signs.get(j.size()-1);
        message=sign==null?"":sign.text();kind=sign==null?0:sign.type();
        ui.pane(Pane.STAMP);
    }
    private void inscribe(boolean remove){
        var t=new CompoundTag();t.putLong("serial",serial);t.putInt("kind",kind);
        t.putString("text",message.strip());t.putBoolean("remove",remove);ui.request("travelNote",t);
    }
    private void glyphs(boolean live){
        if(ui.lineVisible(18))for(int n=0;n<Trail.ICONS.length;n++){
            int i=n,a=ui.inner*i/7,b=ui.inner*(i+1)/7;
            ui.button("sign"+i,"",Trail.ICONS[i],ui.left()+a,ui.iy,b-a,17,
                i==kind&&(live||signs.containsKey(index))?1:0,Trail.LEGEND[i],()->{kind=i;if(!live)mark(true);ui.clearInputs();});
        }
        ui.iy+=20;
        ui.field("instruction",Trail.LEGEND[kind]+" · пояснение",message,88,false,v->{message=v;if(!live)mark(false);});
    }
    void stampPanel(){
        ui.panel("Здесь",Trail.ICONS[kind]);glyphs(true);
        ui.row("inscribe","Отметить в пути",9,1,"Останется в истории этой книги",()->inscribe(false));
        var j=ui.page().journal;
        if(j.trail().signs.containsKey((int)(serial-j.first())))ui.row("removeSign","Стереть знак",15,0,"",()->inscribe(true));
        ui.paragraph("Знак останется на этом шаге. Позже его можно включить в путеводитель.",MUTED);
    }
    private void range(int a,int b){
        if(a>=b){ui.tell("Конец должен идти после начала",true);return;}
        from=a;to=b;fit();
    }
    void panel(){
        ui.panel(copy?"Путь на листе":"Сохранить путь",10);
        ui.field("title","Название пути",title,80,false,v->title=v);
        ui.row("capture",copy?"Применить к листу":original.equals(NONE)?"Сохранить путь":"Сохранить изменения",9,1,"Только выделенный отрезок",this::save);
        var p=source.point(index);
        ui.line("Шаг "+(index+1)+" / "+source.size()+"   ·   Y "+p.getY(),TEAL);
        ui.duo("prevStep","‹ Назад",()->select(index-1,true),"nextStep","Дальше ›",()->select(index+1,true));
        glyphs(false);
        if(signs.containsKey(index))ui.row("unmark","Снять · "+Trail.LEGEND[kind],15,0,"Удалить пояснение",()->{signs.remove(index);select(index,false);});
        var edge=Trail.warning(source.steps.get(index).edge());
        if(!edge.isBlank())ui.line(edge,RED);
        ui.rule();
        ui.line("Шаги "+(from+1)+" — "+(to+1)+" · знаков "+signs.subMap(from,true,to,true).size(),INK);
        ui.duo("setFrom","Отсюда",()->range(index,to),"setTo","Досюда",()->range(from,index));
        ui.duo("full","Весь след",()->range(0,source.last()),"fitCourse","Вписать",this::fit);
        if(entry>0)ui.row("entrance","С последнего входа",8,0,"",()->{range(entry,source.last());select(entry,false);});
        ui.option("tidy","Убрать петли",tidy,"Только возвраты на тот же блок. Ветки со знаками останутся.",()->tidy=!tidy);
        ui.field("about","Описание пути",about,120,false,v->about=v);
        if(copy){
            ui.row("shift",shifting?"Отменить перенос":"Сдвинуть путь",18,shifting?1:0,"На карте укажи новое место выбранного шага",()->{shifting=!shifting;if(shifting)ui.tell("Укажи новое место шага на карте",false);});
            if(dx!=0||dz!=0)ui.row("unshift","Вернуть на место",22,0,"",()->{dx=dz=0;fit();});
        }else if(original.equals(NONE))
            ui.row("returnHere","Вернуться сюда",22,0,"Вести к выбранному шагу",()->goBack(serial+index));
        ui.paragraph("Выбирай шаг на следе или ленте высот. Повторное нажатие выбирает следующее посещение.",MUTED);
        for(var e:signs.entrySet()){
            int k=e.getKey();var s=e.getValue();
            ui.row("goto"+k,(k+1)+" · "+s.caption(),Trail.ICONS[s.type()],k==index?1:0,s.caption(),()->select(k,true));
        }
    }
    void visited(int x,int z,Integer band){
        if(!ready())return;
        var j=ui.page().journal;var path=j.trail();int best=-1,range=5;
        for(int i=path.last();i>=0;i--){
            var p=path.point(i);if(band!=null&&Survey.floor(p.getY())!=band)continue;
            int dx=Math.abs(p.getX()-x),dz=Math.abs(p.getZ()-z);
            if(dx>2||dz>2)continue;
            int d=dx*dx+dz*dz;
            if(d<range){best=i;range=d;if(d==0)break;}
        }
        if(best<0||best==path.last()||path.point(best).equals(path.point(path.last())))return;
        long target=j.first()+best;
        ui.row("byTrail",range==0?"Сюда по следу":"По следу поближе",10,0,
            "Вернуться к месту из истории · Y "+path.point(best).getY(),()->goBack(target));
    }
    void goBack(long serial){
        var t=new CompoundTag();if(serial>=0)t.putLong("serial",serial);
        client.send("return",t);ui.map();
        if(ui.recording())ui.auto();else ui.self();
    }
    void start(Route r,boolean reverse,int at){
        var t=ref(r.id());t.putBoolean("reverse",reverse);if(at>=0)t.putInt("start",at);
        client.send("guide",t);
        ui.pane(Pane.MAP);ui.routeId=NONE;ui.pinId=NONE;
        if(!ui.readOnly()&&ui.recording())ui.auto();else ui.self();
    }
    void nudge(int dir){
        var t=ref(client.guide);t.putInt("delta",dir);client.send("adjust",t);
    }
    void detail(Route r){
        var trail=r.course();boolean active=r.id().equals(client.guide)&&!ui.proof;
        if(!r.description().isBlank())ui.paragraph(r.description(),INK);
        if(r.sealed()){
            Bearing.progress(ui,r);ui.line(r.done()?"Путь пройден":"Печать "+(r.stage()+1)+" из "+r.total(),RED);
        }else ui.line(trail.size()+" шагов · "+trail.signs.size()+" поясн.",TEAL);
        if(!ui.proof&&!r.done()){
            if(active){
                if(!r.sealed()){
                    ui.duo("adjustBack","‹ На шаг",()->nudge(-1),"adjustNext","На шаг ›",()->nudge(1));
                    if(!trail.signs.isEmpty())ui.duo("priorSign","‹ К знаку",()->nudge(-2),"nextSign","К знаку ›",()->nudge(2));
                }else ui.row("adjustBack","Вернуться на шаг",22,0,"В пределах открытого отрезка",()->nudge(-1));
                ui.row("stop","Остановить",15,0,"",()->client.send("stop"));
            }else{
                ui.row("forward",r.sealed()?"Идти к печати":"Идти по пути",10,1,"Ведение с подсказками",()->start(r,false,-1));
                if(!r.sealed())ui.row("reverse","Пройти обратно",22,0,"",()->start(r,true,-1));
            }
        }
        if(!ui.readOnly()){
            if(!r.sealed())ui.duo("pathEdit","Изменить",()->begin(r,false),"copyPath","На лист",()->ui.desk.route(r));
            ui.row("delete","Удалить путь",15,0,"С подтверждением",()->ui.notes.erase("route",r.id()));
        }
        for(var e:trail.signs.entrySet()){
            int i=e.getKey();var sign=e.getValue();var p=trail.point(i);
            ui.rule();ui.row("show"+i,Trail.LEGEND[sign.type()]+" · Y "+p.getY(),Trail.ICONS[sign.type()],0,
                "Показать на карте",()->{ui.land.center(p.getX()+.5,p.getZ()+.5);ui.land.scale=6;});
            if(!sign.text().isBlank())ui.paragraph(sign.text(),INK);
            if(!ui.proof&&!r.sealed())ui.row("start"+i,"Идти отсюда",10,0,"",()->start(r,false,i));
        }
    }
}
