package frostbases.client;

import frostbases.*;
import static frostbases.client.ManualIndex.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.LinkedHashSet;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.blaze3d.platform.InputConstants;

/** Reflowable illustrated handbook. World and container state stay on the
 * layer underneath; navigation never executes a station menu action. */
public final class ManualScreen extends Screen {
    static final int PAPER=0xffead9ab, PALE=0xfffaebc5, SHADE=0xffd5bd90, DARK=0xff182a2c,
        TEXT=0xff2e302b, SOFT=0xff5d513d, COPPER=0xffa8532b, RED=0xff852e21, GOLD=0xffefb565,
        TEAL=0xff165350, MINT=0xffa2dacc, CYAN=0xff72cfdf, ROPE=0xffb18454, IRON=0xff405551;
    private static Supplier<String> lessonKey;
    private static BooleanSupplier lessonDown;
    private static java.util.function.Predicate<String> canPlay;
    private static BiFunction<String,String,Screen> lessonView;
    private int held=-1;
    public static void lessons(Supplier<String> key,BooleanSupplier down,java.util.function.Predicate<String> has,
                               BiFunction<String,String,Screen> open){
        lessonKey=key;lessonDown=down;canPlay=has;lessonView=open;
    }
    private record Place(String id,String query,int page,boolean rear,int y){}
    private record Hit(int x,int y,int w,int h,boolean content,Runnable action){}
    private final ManualIndex data=new ManualIndex();
    private final ArrayDeque<Place> history=new ArrayDeque<>();
    private final List<Hit> hits=new ArrayList<>();
    private String id,query="";
    private List<String> results=List.of();
    private int variant,offset,extent,oldMax,oldY;
    private boolean rear,restoring,inBody,sliding;
    private int anchorX,anchorY;
    private boolean moved=true;
    private int left,top,w,h,bx,bw,by,bh,cursor,mx,my,scrollX,thumbH,grab;
    private EditBox search;
    private GuiGraphics g;
    private List<Component> tooltip;
    private final String origin;
    private EquipmentPlate plate;
    private final List<String> reading;
    public ManualScreen(String first){
        super(Component.literal("Книга механика"));
        origin=id=data.known(first)?first:"";
        reading=context(Minecraft.getInstance().screen);
    }
    /** Snapshot of the *already visible* menu text, taken when the reader
     * opens the ribbon. No lookup of blocks or identities under a closed UI. */
    private static List<String> context(Screen panel){
        var rows=new LinkedHashSet<String>();
        if(panel instanceof AbstractContainerScreen<?> sheet){
            if(sheet.getMenu() instanceof Panel page){
                var v=page.view();
                rows.add(v.summary());rows.add(v.note());
                if(v.style()==Panel.Style.HOME){
                    rows.add("В резерве "+page.charge()+" из "+v.capacity()+" FE.");
                    if(page.standby()==-2)rows.add("К кабелю подключена чужая сеть. Отдели линию аварийного питания.");
                    else if(page.standby()<0)rows.add("Подведи собственный кабель под ядро.");
                    else if(page.standby()>0)rows.add("Ядро отдаёт "+page.standby()+" FE за такт. При таком расходе резерва хватит примерно на "+Math.max(1,page.charge()/page.standby()/20)+" с.");
                }
                if(v.style()!=Panel.Style.GRID && v.style()!=Panel.Style.RAID)
                    for(var row:v.lines())if(!row.text().isBlank())rows.add(row.text());
            }else if(sheet instanceof StationScreen device)device.describe(rows);
        }
        rows.removeIf(String::isBlank);
        return List.copyOf(rows);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.popGuiLayer();}
    @Override protected void init(){
        oldMax=Math.max(0,extent-bh);oldY=offset;
        w=Math.min(width-10,574);h=Math.min(height-8,367);
        left=(width-w)/2;top=(height-h)/2;
        bx=left+(w>=458?21:17);bw=w-(bx-left)-19;
        by=top+35;bh=h-63;scrollX=left+w-11;
        int field=Math.min(175,Math.max(86,w-249));
        search=new EditBox(font,left+w-field-25,top+14,field-8,11,Component.literal("Поиск по книге механика"));
        search.setBordered(false);
        search.setMaxLength(56);search.setValue(query);
        search.setHint(Component.literal(field<133?"Поиск":"Найти «аккумулятор»").withColor(0xa6c0b9));
        search.setTextColor(PALE);search.setTextColorUneditable(PALE);
        search.setResponder(this::find);
        addRenderableWidget(search);
        if(id.equals("?"))results=data.search(query);
    }
    private void save(){
        if(history.size()>=60)history.removeLast();
        history.push(new Place(id,query,variant,rear,offset));
    }
    private void sound(){minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,.97f,.46f));}
    private void show(Place p){
        id=p.id;query=p.query;variant=p.page;rear=p.rear;offset=p.y;
        oldMax=0;sliding=false;
        restoring=true;search.setValue(query);restoring=false;
        if(id.equals("?"))results=data.search(query);
        setFocused(null);search.setFocused(false);
        anchorX=mx;anchorY=my;moved=false;
        hits.clear();sound();
    }
    private void find(String q){
        if(restoring)return;
        if(!id.equals("?"))save();
        id="?";query=q;results=data.search(q);
        oldMax=0;offset=0;
    }
    private void nav(String to){
        if(to.equals(id)){offset=0;return;}
        save();show(new Place(to,"",0,false,0));
    }
    private void previous(){
        if(!history.isEmpty())show(history.pop());
        else if(!id.isEmpty())show(new Place("","",0,false,0));
        else onClose();
    }
    private void recipe(String part){nav("~"+part);}
    private void inspect(String part){
        if(part.isBlank())return;
        if(part.startsWith("~")){nav(part);return;}
        if(part.startsWith("#") || !part.contains(":") && data.known(part))nav(part);else recipe(part);
    }
    private String subject(){return id.startsWith("~")||id.startsWith("=")?id.substring(1):id;}
    private String icon(){return data.icon(subject());}
    private boolean hover(int x,int y,int width,int height){
        return mx>=x && mx<x+width && my>=y && my<y+height && (!inBody || my>=by && my<by+bh);
    }
    private boolean target(int x,int y,int width,int height,Runnable action,String hint){
        if(inBody && (y>=by+bh || y+height<=by))return false;
        hits.add(new Hit(x,y,width,height,inBody,action));
        boolean hot=hover(x,y,width,height);
        if(hot && hint!=null && !hint.isBlank())tooltip=List.of(Component.literal(hint));
        return hot;
    }
    private void bar(int x,int y,int width,int high,int color){g.fill(x,y,x+width,y+high,color);}
    private void txt(String v,int x,int y,int color){g.drawString(font,v,x,y,color,false);}
    private void mid(String v,int x,int y,int color){txt(v,x-font.width(v)/2,y,color);}
    private void link(int x,int y,int width,int height,String label,String hint,Runnable action){
        boolean over=target(x,y,width,height,action,hint);
        Folio.tab(g,x,y,width,height,over);
        Dials.line(g,font,label,x+4,y+(height-font.lineHeight)/2,width-8,over?0xffffffff:PALE,true);
    }
    private int line(){return font.lineHeight+3;}
    private List<FormattedCharSequence> wrap(String v,int width){return font.split(Component.literal(v),Math.max(4,width));}
    private int lines(List<FormattedCharSequence> lines,int x,int y,int color){
        for(var line:lines){
            if(!inBody || y<by+bh && y+font.lineHeight>=by)g.drawString(font,line,x,y,color,false);
            y+=line();
        }
        return y;
    }
    private void para(String text){
        cursor=lines(wrap(text,bw-6),bx+2,cursor,TEXT)+5;
    }
    private void sub(String text,int color){
        cursor+=4;
        var rows=wrap(text,bw-15);
        bar(bx,cursor-2,3,rows.size()*line()+1,color);
        cursor=lines(rows,bx+9,cursor,color)+4;
    }
    private void heading(String title,String part){
        int y=cursor;
        if(!part.isEmpty()){
            Folio.badge(g,bx,y,22,false,false);
            g.renderItem(item(part),bx+4,y+3);
        }
        int off=part.isEmpty()?0:29;
        var rows=font.split(Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD),bw-off-3);
        int bottom=lines(rows,bx+off,y+Math.max(2,12-rows.size()*line()/2),TEAL);
        cursor=Math.max(y+25,bottom+1);
        bar(bx,cursor,bw,1,ROPE);cursor+=7;
    }
    private void textBlock(String s){
        switch(s.charAt(0)){
            case '='->sub(s.substring(1),COPPER);
            case '!'->sub(s.substring(1),RED);
            case '+'->sub(s.substring(1),TEAL);
            default->para(s);
        }
    }
    private void cover(){
        var first=data.first();
        int cols=bw>=355?3:2;
        int rows=(first.size()+cols-1)/cols;
        int slot=(bw+4)/cols;
        int rowH=Math.max(45,Math.min(78,(bh-53)/rows));
        int available=slot-34;
        boolean roomy=slot>143 && rowH>61;
        txt("С чего начнём?",bx+1,cursor+1,TEAL);
        String catalogue="Все приборы  +";
        if(target(bx+bw-font.width(catalogue)-6,cursor-1,font.width(catalogue)+6,16,()->nav("?"),"Алфавитный указатель")){
            bar(bx+bw-font.width(catalogue)-5,cursor-2,font.width(catalogue)+5,14,PALE);
        }
        txt(catalogue,bx+bw-font.width(catalogue)-3,cursor+1,COPPER);
        cursor+=17;
        if(data.known("#first"))listLink("#first",data.name("#first"));
        int index=0;
        for(int row=0;row<rows;row++){
            int end=Math.min(first.size(),index+cols),high=rowH-4;
            for(int j=index;j<end;j++){
                var title=data.name(first.get(j));
                high=Math.max(high,wrap(title,available).size()*line()+9+(roomy?12:0));
            }
            for(int i=0;index<end;index++,i++){
                var ref=first.get(index);var p=data.page(ref);
                int x=bx+i*slot,y=cursor,cw=slot-4;
                boolean hot=target(x,y,cw,high,()->nav(ref),null);
                if(y>=by+bh || y+high<=by)continue;
                Folio.slip(g,x,y,cw,high,hot);
                int accent=index==8?RED:row%2==0?TEAL:COPPER;
                bar(x+1,y+3,2,high-7,hot?COPPER:accent);
                Folio.badge(g,x+4,y+high/2-10,19,hot,false);
                g.renderItem(item(p.icon()),x+6,y+high/2-8);
                if(high>=54)Dials.line(g,font,(index<9?"0":"")+(index+1),x+4,y+high-13,19,accent,true);
                var words=wrap(p.title(),available);
                int py=y+Math.max(4,(high-words.size()*line()-(roomy?12:0))/2);
                if(roomy){
                    String[] headings={"Вход","Имущество","Энергия","Create","Разведка","Доступ","Оборона","Инженерия","Диагностика"};
                    txt(index<headings.length?headings[index]:"Раздел "+(index+1),x+28,py,accent);py+=13;
                }
                lines(words,x+28,py,hot?RED:TEXT);
            }
            cursor+=high+4;
        }
        if(Handbook.yardAvailable() && data.known("#yard"))listLink("#yard","Маршруты учебного двора");
    }
    private void listLink(String to,String name){
        var rows=wrap(name,bw-45);
        int y=cursor,dh=Math.max(23,rows.size()*line()+7);
        boolean hot=target(bx,y,bw,dh,()->inspect(to),null);
        if(y>=by+bh || y+dh<=by){cursor+=dh+2;return;}
        Folio.slip(g,bx,y,bw,dh,hot);
        g.renderItem(item(data.icon(to)),bx+4,y+dh/2-8);
        lines(rows,bx+26,y+(dh-rows.size()*line())/2,hot?COPPER:TEXT);
        txt(">",bx+bw-13,y+dh/2-4,TEAL);
        cursor+=dh+2;
    }
    private void searchResults(){
        sub(query.isBlank()?"Указатель предметов":"Найдено в книге · "+results.size(),TEAL);
        if(results.isEmpty()){
            para("Попробуй другое слово. Например, «сигнализация», «аккумулятор» или «кто-то открыл дверь».");
            listLink("#fault","Найти причину по признакам");
        }else for(var ref:results)listLink(ref,data.name(ref));
    }
    private void chapter(Page p){
        heading(p.title(),p.icon());
        para(p.body().getFirst());
        if(p.id().equals("#first")){
            for(var ref:List.of("#connect","#coins","#quiet","#breakin"))
                if(data.known(ref))listLink(ref,data.name(ref));
            cursor+=5;
        }
        boolean welcome=p.id().equals("#yard");
        if(welcome)for(String route:List.of("#yardenter","#yardbuild","#yardexit"))
            if(data.known(route))listLink(route,data.name(route));
        if(!p.diagram().isEmpty()){
            int launch=cursor;
            final String plan="="+p.id();
            boolean hot=target(bx,launch,bw,28,()->nav(plan),"Открыть чертёж и посмотреть обратную сторону");
            Folio.board(g,bx,launch,bw,27);
            if(hot)bar(bx+3,launch+24,bw-6,1,GOLD);
            txt("Схема",bx+7,launch+9,GOLD);
            var items=p.materials();
            int amount=Math.min(items.size(),Math.max(1,(bw-106)/32));
            for(int j=0;j<amount;j++){
                int x=bx+56+j*32;
                if(j>0)txt("›",x-10,launch+9,MINT);
                g.renderItem(items.get(j),x,launch+5);
            }
            txt(">>",bx+bw-20,launch+9,PALE);cursor+=33;
        }
        if(!p.materials().isEmpty()){
            sub("yard".equals(p.section())?"Что взять":"Что подготовить",TEAL);
            gather(p.materials());
        }
        for(var s:p.body().subList(1,p.body().size()))textBlock(s);
        nextLinks(welcome?p.related().stream()
                .filter(ref->!List.of("#yardenter","#yardbuild","#yardexit").contains(ref)).toList():p.related());
    }
    private void nextLinks(List<String> refs){
        if(refs.isEmpty())return;
        sub("Открыть дальше",TEAL);
        for(var ref:refs)if(!ref.equals(id) && data.known(ref))listLink(ref,data.name(ref));
    }
    private void gather(List<ItemStack> stacks){
        int columns=bw>440?3:bw>=307?2:1;
        int cw=(bw+4)/columns;
        for(int i=0;i<stacks.size();i+=columns){
            int end=Math.min(i+columns,stacks.size()),height=24;
            for(int j=i;j<end;j++){
                var stack=stacks.get(j);
                height=Math.max(height,wrap(stack.getHoverName().getString(),cw-53).size()*line()+6);
            }
            for(int j=i;j<end;j++){
                var stack=stacks.get(j);var ref=key(stack);
                int x=bx+(j-i)*cw,y=cursor;
                var rows=wrap(stack.getHoverName().getString(),cw-53);
                boolean hot=target(x,y,cw-4,height,()->recipe(ref),"Открыть рецепт · "+stack.getHoverName().getString());
                bar(x,y,cw-4,height,hot?0xffffedc0:0xffe1c99a);
                bar(x+1,y+1,19,height-2,hot?GOLD:SHADE);
                if(y<by+bh && y+height>=by)g.renderItem(stack,x+3,y+(height-16)/2);
                lines(rows,x+24,y+(height-rows.size()*line())/2,hot?RED:TEXT);
                String count="×"+stack.getCount();
                txt(count,x+cw-9-font.width(count),y+(height-9)/2,TEAL);
            }
            cursor+=height+3;
        }
        cursor+=2;
    }
    private void device(){
        String part=subject();
        heading(data.name(part),part);
        if(id.equals(origin) && !reading.isEmpty()){
            sub("При открытии панели",COPPER);
            for(String s:reading)para(s);
            sub("Как пользоваться",TEAL);
        }
        var facts=BenchNotes.card(part);
        if(plate==null || !plate.key.equals(part))plate=new EquipmentPlate(part);
        if(!facts.isEmpty())para(facts.getFirst());
        if(!plate.samples.isEmpty())cursor+=plate.show(g,font,bx,cursor,bw,bh,(x,y,a,b,hint,i)->
            target(x,y,a,b,()->{
                var ref=plate.samples.get(i).ref();
                if(!plate.family && !ref.equals(part)){inspect(ref);return;}
                plate.focus=plate.focus==i?-1:i;
                if(plate.focus>=0)offset=Math.max(0,offset+y-by-6);
                anchorX=mx;anchorY=my;moved=false;sound();
            },hint));
        String hint=ManualAdvice.text(part);
        if(!hint.isBlank())para(hint);
        if(facts.size()>1){
            sub("У прибора",TEAL);
            for(String fact:facts.subList(1,facts.size()))para(fact);
        }
        if(!data.recipes(part).isEmpty()){
            listLink("~"+part,"Рецепт и материалы");
        }
        nextLinks(data.adjacent(part));
    }
    private ItemStack example(ItemStack[] alternatives){
        if(alternatives.length==0)return ItemStack.EMPTY;
        int t=minecraft.player==null?0:minecraft.player.tickCount;
        int count=Math.min(12,alternatives.length);
        return alternatives[Math.floorMod(t/45,count)];
    }
    private void cell(ItemStack[] items,int x,int y,int high,boolean output){
        var example=example(items);
        boolean empty=example.isEmpty();
        var key=key(example);
        boolean hot=!empty && target(x,y,high,high,()->{if(output)inspect(key);else recipe(key);},null);
        Folio.badge(g,x,y,high,hot,output);
        if(!empty){
            int a=x+(high-16)/2,b=y+(high-16)/2;
            g.renderItem(example,a,b);
            g.renderItemDecorations(font,example,a,b);
            if(hot){
                var tips=new ArrayList<Component>();tips.add(example.getHoverName());
                if(items.length>1)tips.add(Component.literal("Подходящих вариантов · "+items.length));
                if(!output)tips.add(Component.literal("Нажми, чтобы посмотреть изготовление"));
                tooltip=tips;
            }
        }
    }
    private void fabrication(){
        String ref=subject();
        var choices=data.recipes(ref);
        heading(data.name(ref),ref);
        if(choices.isEmpty()){
            var hint=ManualAdvice.text(ref);
            if(!hint.isBlank())para(hint);
            else if(ref.startsWith("minecraft:"))para("Это обычный материал. Если у него нет сетки верстака, ищи его в мире или получай обработкой сырья.");
            else if(ref.startsWith("create:"))para("Посмотри обработку в Create. Обрати внимание на способ подачи, нагрев и направление вращения.");
            else para("У этого предмета нет открытой сетки верстака в текущем мире.");
            if(!ref.contains(":"))listLink(ref,"Как пользоваться");
            nextLinks(data.adjacent(ref));return;
        }
        variant=Math.floorMod(variant,choices.size());
        var r=choices.get(variant);
        int y=cursor;
        int high=22;
        int rows=Math.max(1,(r.cells().size()+r.width()-1)/r.width());
        int cardH=Math.max(80,rows*high+12);
        int min=bx+8;
        int desk=126;
        var method=wrap(r.method(),bw-desk-10);
        var extra=wrap("Выход за раз · "+r.output().getCount(),bw-desk-10);
        cardH=Math.max(cardH,(method.size()+extra.size())*line()+32);
        Folio.board(g,bx,y,bw,cardH);
        for(int i=0;i<r.cells().size();i++)cell(r.cells().get(i),min+i%r.width()*high,
            y+(cardH-rows*high)/2+i/r.width()*high,high,false);
        txt(">",min+70,y+cardH/2-4,GOLD);
        cell(new ItemStack[]{r.output()},min+83,y+cardH/2-14,28,true);
        int ty=lines(method,bx+desk,y+8,GOLD);
        lines(extra,bx+desk,ty+1,PALE);
        if(choices.size()>1){
            link(bx+desk,y+cardH-24,21,17,"<","Предыдущий вариант",()->variant=Math.floorMod(variant-1,choices.size()));
            txt((variant+1)+" / "+choices.size(),bx+desk+27,y+cardH-19,PALE);
            link(bx+desk+84,y+cardH-24,21,17,">","Следующий вариант",()->variant=(variant+1)%choices.size());
        }
        cursor+=cardH+6;
        if(!r.instruction().isBlank())para(r.instruction());
        sub("Нажми на деталь, чтобы узнать её рецепт",TEAL);
        var list=new ArrayList<ItemStack>();
        var families=new ArrayList<ItemStack[]>();
        for(var family:r.cells()){
            if(family.length==0)continue;
            int idx=-1;
            for(int i=0;i<families.size();i++)if(same(family,families.get(i))){idx=i;break;}
            if(idx<0){families.add(family);list.add(family[0].copyWithCount(1));}
            else list.get(idx).grow(1);
        }
        gather(list);
        if(families.stream().anyMatch(a->a.length>1))para("Если картинка в ячейке меняется, можно взять любой из показанных материалов. Для подсчёта ниже выбран один подходящий пример.");
        if(!ref.contains(":"))listLink(ref,"Как пользоваться");
        nextLinks(data.adjacent(ref));
    }
    private boolean same(ItemStack[] a,ItemStack[] b){
        if(a.length!=b.length)return false;
        for(int i=0;i<a.length;i++)if(!ItemStack.isSameItemSameComponents(a[i],b[i]))return false;
        return true;
    }
    private void diagram(Page p){
        heading(p.title(),p.icon());
        cursor=ManualSketch.draw(g,font,p.diagram(),rear,bx,cursor,bw,
            (part,x,y,label)->target(x,y,20,20,()->recipe(part),"Рецепт · "+label));
        sub("Компоненты этой схемы",TEAL);
        gather(p.materials());
        for(String s:p.body())textBlock(s);
    }
    private void body(){
        inBody=true;cursor=by-offset+2;
        g.enableScissor(bx-1,by,bx+bw+1,by+bh);
        if(id.isEmpty())cover();
        else if(id.equals("?"))searchResults();
        else if(id.startsWith("~"))fabrication();
        else if(id.startsWith("="))diagram(data.page(id.substring(1)));
        else if(data.page(id)!=null)chapter(data.page(id));
        else device();
        g.disableScissor();
        extent=cursor+offset-by+4;
        inBody=false;
    }
    private int maximum(){return Math.max(0,extent-bh);}
    private void scroll(int value){offset=Math.clamp(value,0,maximum());}
    private void slider(){
        int max=maximum();
        bar(scrollX,by,4,bh,0xffc7aa77);
        thumbH=max>0?Math.max(12,bh*bh/extent):bh;
        int y=by+(max>0?(bh-thumbH)*offset/max:0);
        bar(scrollX-1,y,6,thumbH,max>0?TEAL:0xffb39463);
        if(max>0){
            bar(scrollX,y+2,4,1,GOLD);
            bar(scrollX,y+thumbH-3,4,1,GOLD);
            if(offset>0)bar(bx,by,bw,1,ROPE);
            if(offset<max)bar(bx,by+bh-1,bw,1,ROPE);
        }
    }
    @Override public void tick(){
        super.tick();
        if(lessonDown==null || minecraft.screen!=this)return;
        if(!lessonDown.getAsBoolean()){held=0;return;}
        if(search.isFocused() || demo()==null){held=-1;return;}
        if(held>=0 && ++held==9)play();
    }
    private Lesson demo(){
        var own=data.lesson(id);
        if(own!=null || canPlay==null)return own;
        String ref=icon();
        if(!(ref.startsWith("create:") || ref.startsWith("create_new_age:")) || !canPlay.test(ref))return null;
        return new Lesson("",data.name(ref),new String[]{ref});
    }
    private void play(){
        var demo=demo();
        if(lessonView==null || demo==null)return;
        held=-1;
        Screen target=lessonView.apply(demo.parts()[0],demo.id());
        if(target!=null)minecraft.pushGuiLayer(target);
    }
    private void foot(){
        int x=left+8,y=top+h-22,end=left+w-7;
        link(end-39,y,18,16,"↑","Вверх",()->scroll(offset-bh+20));
        link(end-19,y,18,16,"↓","Вниз",()->scroll(offset+bh-20));
        String number=maximum()==0?"":(offset*100/maximum())+"%";
        txt(number,end-45-font.width(number),y+4,MINT);
        if(id.isEmpty() || id.equals("?")){
            link(x,y,73,16,"Все вещи","Алфавитный указатель",()->nav("?"));x+=77;
            link(x,y,86,16,"Диагностика","Выбрать неисправность",()->nav("#fault"));x+=90;
            if(data.known("#yard"))link(x,y,57,16,"Двор 13","Маршруты учебного двора",()->nav("#yard"));
            else if(w>388)txt("Нажми на нужную главу",x+5,y+4,PALE);
            return;
        }
        if(id.startsWith("=")){
            link(x,y,132,16,rear?"Смотреть спереди":"С другой стороны","Перевернуть схему",()->{anchorX=mx;anchorY=my;moved=false;rear=!rear;offset=0;sound();});
            x+=136;
            link(x,y,80,16,"К шагам","Вернуться к тексту",this::previous);
            return;
        }
        var p=data.page(id);
        if(p!=null && !p.diagram().isEmpty()){
            link(x,y,61,16,"Схема","Посмотреть соединения",()->nav("="+p.id()));x+=65;
        }
        if(!id.startsWith("~")){
            link(x,y,61,16,"Рецепт","Рецепт основного прибора",()->recipe(icon()));x+=65;
        }else if(WorkshopHelp.available()){
            link(x,y,60,16,"В JEI","Все варианты в JEI",()->WorkshopHelp.open(item(icon())));x+=64;
        }
        var demo=demo();
        if(demo!=null && lessonView!=null){
            String key=lessonKey.get();
            if(key.isBlank())key="…";
            String label="Показ · "+key;
            if(x+font.width(label)+18>end-83)label="Показ";
            int span=font.width(label)+15;
            link(x,y,span,16,label,demo.title()+". Нажми здесь или удерживай "+key+". Esc вернёт тебя на это место.",this::play);
            if(held>0)bar(x+1,y+14,(span-2)*held/9,2,GOLD);
        }
    }
    @Override public void render(GuiGraphics gg,int x,int y,float delta){
        g=gg;mx=x;my=y;tooltip=null;hits.clear();
        // Opaque cover keeps the parent's widgets from looking interactive.
        bar(0,0,width,height,0x990c161b);
        Folio.binding(g,left,top,w,h);
        int x0=left+8;
        link(x0,top+8,18,19,"<","Назад",this::previous);
        boolean home=target(x0+21,top+8,23,19,()->nav(""),"Оглавление");
        Folio.tab(g,x0+21,top+8,23,19,home);Handbook.book(g,x0+25,top+12);
        String label=id.isEmpty()?"Книга механика":id.startsWith("=")?"Чертёж":id.startsWith("~")?"Изготовление":
            id.startsWith("#")?"Руководство":id.equals("?")?"Указатель":"Оборудование";
        int sound=search.getX()-30;
        Dials.line(g,font,label,x0+51,top+14,sound-x0-55,PALE,false);
        if(sound-x0-55-font.width(label)>=87)Folio.impression(g,sound-84,top+7);
        boolean voice=LocalSound.enabled();
        int sy=top+8;
        boolean hot=target(sound,sy,21,19,LocalSound::toggle,voice?"Отключить шуточные звуки. Предупреждения останутся.":"Включить звуки сценок в мастерской");
        Folio.tab(g,sound,sy,21,19,hot);
        int c=voice?GOLD:PALE;
        bar(sound+4,sy+8,4,5,c);
        for(int i=0;i<4;i++)bar(sound+7+i,sy+7-i,1,7+i*2,c);
        if(voice){
            bar(sound+13,sy+8,1,5,c);bar(sound+16,sy+7,1,7,c);
        }else for(int i=0;i<5;i++){
            bar(sound+13+i,sy+8+i,1,1,c);bar(sound+17-i,sy+8+i,1,1,c);
        }
        link(left+w-25,top+8,18,19,"×","Закрыть книгу",this::onClose);
        body();
        if(oldMax>0){scroll((int)Math.round((double)oldY*maximum()/oldMax));oldMax=0;}
        else if(offset>maximum())offset=maximum();
        slider();foot();
        // Calling Screen.render here would blur the already typeset pages.
        int sx=search.getX(),sw=search.getWidth();
        bar(sx-4,top+9,sw+8,18,search.isFocused()?GOLD:0xff8a9e85);
        bar(sx-3,top+10,sw+6,16,0xff102323);
        search.render(g,x,y,delta);
        if(x!=anchorX || y!=anchorY)moved=true;
        if(moved && tooltip!=null)g.renderComponentTooltip(font,tooltip,x,y);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1 || button==3){previous();return true;}
        if(button==0 && Math.abs(x-scrollX-2)<=6 && y>=by && y<by+bh && maximum()>0){
            int ty=by+(bh-thumbH)*offset/maximum();
            grab=y>=ty && y<=ty+thumbH?(int)y-ty:thumbH/2;
            sliding=true;drag(y);return true;
        }
        if(button==0)for(int i=hits.size()-1;i>=0;i--){
            Hit hit=hits.get(i);
            if(x>=hit.x && y>=hit.y && x<hit.x+hit.w && y<hit.y+hit.h &&
               (!hit.content || y>=by && y<by+bh)){
                hit.action.run();return true;
            }
        }
        if(button==0 && !search.isMouseOver(x,y) && x>=search.getX()-4 && x<search.getX()+search.getWidth()+4 &&
            y>=top+9 && y<top+27){
            setFocused(search);search.setFocused(true);
            return true;
        }
        if(!search.isMouseOver(x,y)){setFocused(null);search.setFocused(false);}
        return super.mouseClicked(x,y,button);
    }
    private void drag(double y){scroll((int)Math.round((y-by-grab)*maximum()/Math.max(1,bh-thumbH)));}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(sliding){drag(y);return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        sliding=false;return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double h,double down){
        scroll(offset-(int)Math.round(32*down));return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==InputConstants.KEY_ESCAPE || !search.isFocused() && Handbook.OPEN.matches(key,scan)){
            onClose();return true;
        }
        if(key==InputConstants.KEY_RETURN && id.equals("?") && !results.isEmpty()){
            inspect(results.getFirst());return true;
        }
        if(key==InputConstants.KEY_F && hasControlDown()){
            setFocused(search);search.setFocused(true);
            search.setCursorPosition(search.getValue().length());search.setHighlightPos(0);return true;
        }
        if(!search.isFocused())switch(key){
            case InputConstants.KEY_BACKSPACE,InputConstants.KEY_LEFT->{previous();return true;}
            case InputConstants.KEY_HOME->{scroll(0);return true;}
            case InputConstants.KEY_END->{scroll(maximum());return true;}
            case InputConstants.KEY_PAGEUP->{scroll(offset-bh+20);return true;}
            case InputConstants.KEY_PAGEDOWN,InputConstants.KEY_SPACE->{scroll(offset+bh-20);return true;}
            case InputConstants.KEY_UP->{scroll(offset-line());return true;}
            case InputConstants.KEY_DOWN->{scroll(offset+line());return true;}
        }
        return super.keyPressed(key,scan,mods);
    }
}
