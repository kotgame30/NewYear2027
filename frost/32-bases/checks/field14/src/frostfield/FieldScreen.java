package frostfield;

import frostbases.client.Handbook;
import frostbases.client.TheatreCues;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import com.mojang.blaze3d.platform.InputConstants;

import static frostfield.Stops.*;

/** Portable enamel directory. The numbers match physical lane signs.
 * Player-initiated transport only. Escape closes without changing anything. */
public final class FieldScreen extends Screen {
    private static final int PAPER=0xFFEEE5CC,INK=0xFF172E32,TRIM=0xFFC68745,SEAL=0xFFF9C574,
        CREAM=0xFFFFF3D0,COAT=0xFF205052,PALE=0xFFB7D6CB;
    private static final int[] STYLES={COAT,0xFF23685F,0xFF854719,0xFF563971};
    private static final String[] TABS={"Модели","Схемы","Фонотека","Полигон","Сценки"};
    private static final String[] FINISH={"Весь ряд","НИИ","Грю","Фуфел"};
    private static final Map<String,ItemStack> icons=new HashMap<>();
    private static final ItemStack BOOK=new ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
    private static int tab;
    private static final int[] chapter=new int[4],offset=new int[4];
    private static Stop current,focus;
    private static int currentStyle;
    private static String term="";
    private SoundInstance sample;
    private int age;
    private String message="";
    private EditBox search;
    private int left,top,w,h,body,foot,aside,usable,table,pageSize=6,mx,my;
    private GuiGraphics g;
    private String tip;
    private Stop over;
    private final List<Target> buttons=new ArrayList<>();
    private record Target(int x,int y,int w,int h,String id,Runnable action){
        boolean has(double u,double v){return u>=x && u<x+w && v>=y && v<y+h;}
    }
    public FieldScreen(){super(Component.literal("Испытательное поле"));}
    FieldScreen(int section,Stop pick){
        this();
        tab=section;term="";
        if(pick!=null && pick.section()==section){
            if(pick.audio())focus=pick;else current=pick;
            chapter[tab]=Math.max(0,groups(section).indexOf(pick.group()));
            var group=ALL.stream().filter(r->r.section()==section && r.group().equals(pick.group())).toList();
            offset[tab]=Math.max(0,group.indexOf(pick)-1);
        }
    }
    static void forget(){
        current=focus=null;currentStyle=0;tab=0;term="";
        java.util.Arrays.fill(chapter,0);java.util.Arrays.fill(offset,0);icons.clear();
    }
    private static Component c(String s){return Component.literal(s);}
    static ItemStack icon(Stop row,int series){
        return icons.computeIfAbsent(row.key()+":"+series,id->{
            var kit=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("frostbases",row.key())));
            if(!kit.isEmpty())kit.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(series));
            return kit;
        });
    }
    @Override protected void init(){
        TestField.entered();
        w=Math.min(582,width-8);h=Math.min(348,height-8);
        left=(width-w)/2;top=(height-h)/2;
        body=top+51;foot=top+h-57;aside=Math.min(123,Math.max(83,w/5));
        table=left+aside+13;usable=left+w-7-table;
        int sw=Math.min(205,w-172);
        search=new EditBox(font,left+w-sw-30,top+7,sw,15,c("Поиск по разделу"));
        search.setHint(c(tab==AUDIO?"Найти запись…":tab==VISIT?"Найти схему…":"Найти прибор…"));
        search.setMaxLength(52);search.setValue(term);
        search.setResponder(s->{term=s;offset[tab]=0;});
        addRenderableWidget(search);
    }
    // The local game is paused during navigation, including in the firing lanes.
    @Override public boolean isPauseScreen(){return true;}
    private void rect(int x,int y,int w,int h,int col){if(w>0 && h>0)g.fill(x,y,x+w,y+h,col);}
    private void text(int x,int y,String s,int color){g.drawString(font,s,x,y,color,false);}
    private void center(int x,int y,int width,String s,int color){
        FieldFace.line(g,font,x+2,y,width-4,s,color,true);
    }
    private boolean hover(int x,int y,int width,int height){return mx>=x && mx<x+width && my>=y && my<y+height;}
    private boolean button(int x,int y,int bw,int bh,String id,String name,String desc,int color,Runnable run){
        buttons.add(new Target(x,y,bw,bh,id,run));
        boolean hot=hover(x,y,bw,bh);
        if(color==PAPER)FieldFace.paper(g,x,y,bw,bh,false,hot);
        else FieldFace.cap(g,x,y,bw,bh,color,hot || color==SEAL);
        center(x,y+(bh-8)/2,bw,name,hot || color==PAPER || color==SEAL?INK:CREAM);
        if(hot && desc!=null && !desc.isBlank())tip=desc;
        return hot;
    }
    private void switchTo(int section){
        stop();
        tab=section;term="";message="";focus=null;java.util.Arrays.fill(offset,0);
        search.setValue("");setFocused(null);
        search.setHint(c(tab==AUDIO?"Найти запись…":tab==VISIT?"Найти схему…":"Найти прибор…"));
    }
    private void group(int id){
        stop();chapter[tab]=id;offset[tab]=0;focus=null;message="";
        search.setValue("");setFocused(null);
    }
    private void outside(Runnable next){onClose();next.run();}
    private void travel(Stop row,int style){
        if(row.audio()){listen(row);return;}
        if(Exercises.ENABLED && row.section()==VISIT){
            minecraft.setScreen(new BenchScreen(row,style>0?style:Exercises.read().series()));return;
        }
        current=row;currentStyle=style;
        outside(()->FieldTravel.visit(row,style));
    }
    static void fromBooth(Stop stand,int series){
        if(stand==null || !stand.exhibit())return;
        tab=CATALOGUE;
        current=stand;
        currentStyle=series;
        chapter[tab]=groups(tab).indexOf(stand.group());
        offset[tab]=0;
        term="";
        FieldTravel.visit(stand,series);
    }
    private void scheme(Stop row){
        if(Exercises.ENABLED){
            minecraft.setScreen(new BenchScreen(row,currentStyle>0?currentStyle:Exercises.read().series()));return;
        }
        switchTo(VISIT);
        chapter[VISIT]=groups(VISIT).indexOf(row.group());
        travel(row,0);
    }
    private void adjacent(int step){
        var keys=ALL.stream().filter(r->r.section()==tab).toList();
        if(keys.isEmpty())return;
        int index=keys.indexOf(current);
        if(index<0)index=keys.indexOf(visible().getFirst());
        var next=keys.get(Math.floorMod(index+step,keys.size()));
        chapter[tab]=groups(tab).indexOf(next.group());offset[tab]=0;term="";
        travel(next,next.exhibit()?currentStyle:0);
    }
    private void stop(){
        if(sample!=null){Minecraft.getInstance().getSoundManager().stop(sample);sample=null;}
    }
    private void listen(Stop row){
        boolean same=sample!=null && row.equals(focus);
        stop();focus=row;message="";
        if(same && !Exercises.ENABLED)return;
        var sounds=minecraft.getSoundManager();
        var track=sounds.getSoundEvent(row.sound());
        if(track==null || track.getWeight()<=0){
            message="Для этой записи включи личный набор звуков в списке ресурсов.";
            return;
        }
        if(minecraft.options.getSoundSourceVolume(SoundSource.MASTER)<=0){
            message="Общая громкость в игре выключена.";return;
        }
        // Preview is personal, exactly one clip. Cancels as soon as the directory closes.
        sample=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(row.sound()),1f,row.effect()?.53f:1f);
        age=0;sounds.play(sample);
    }
    @Override public void tick(){
        if(!FieldTravel.available(minecraft)){onClose();return;}
        if(sample!=null && ++age>6 && !minecraft.getSoundManager().isActive(sample))stop();
    }
    @Override public void removed(){stop();super.removed();}
    private List<Stop> visible(){
        if(tab==TOOLS)return List.of();
        String section=groups(tab).get(chapter[tab]);
        var q=norm(term);
        return ALL.stream().filter(r->r.section()==tab && (q.isEmpty()?r.group().equals(section):r.find().contains(q))).toList();
    }
    private void page(int step){
        if(tab==TOOLS)return;
        var data=visible();
        int a=offset[tab]+step*pageSize;
        if(!term.isBlank() || a>=0 && a<data.size()){
            int cap=Math.max(0,(data.size()-1)/pageSize*pageSize);
            offset[tab]=Math.clamp(a,0,cap);
            return;
        }
        group(Math.floorMod(chapter[tab]+step,groups(tab).size()));
        if(step<0)offset[tab]=Math.max(0,(visible().size()-1)/pageSize*pageSize);
    }
    private void sidebar(){
        var groups=groups(tab);
        int height=foot-body-2;
        for(int i=0;i<groups.size();i++){
            int index=i;
            int y=body+height*i/groups.size(),last=body+height*(i+1)/groups.size();
            int col=i==chapter[tab] && term.isBlank()?0xFF37756D:0xFF243E40;
            String group=groups.get(i);
            String display=font.width(group)>aside-5?group.replace("Фуфелшмертц","Фуфел"):group;
            button(left+6,y,aside,last-y-1,"group"+i,display,font.width(display)>aside-4?group:null,col,()->group(index));
            if(i==chapter[tab] && term.isBlank())rect(left+6,y,2,last-y-2,SEAL);
        }
    }
    private void list(){
        sidebar();
        var data=visible();
        int y=body+15,space=foot-y-3;
        pageSize=Math.min(6,Math.max(3,space/17));
        if(offset[tab]>=data.size())offset[tab]=Math.max(0,(data.size()-1)/pageSize*pageSize);
        int size=Math.min(pageSize,data.size()-offset[tab]);
        int bw=w<389?23:w<495?34:49;
        int book=w<389?22:w<470?30:44;
        int demo=w<389?29:w<470?39:56;
        int headings=tab==CATALOGUE?3*bw+book+demo:tab==AUDIO?53:0;
        String label=term.isBlank()?groups(tab).get(chapter[tab]):"Найдено "+data.size();
        if(data.size()>pageSize)label+="   "+(offset[tab]/pageSize+1)+"/"+((data.size()+pageSize-1)/pageSize);
        if(tab==AUDIO && Exercises.ENABLED){
            button(table,body,64,13,"replies","Реплики","Прослушать дубли по приборам и узнать, когда их можно услышать",0xFF8A5528,
                ()->minecraft.setScreen(new ReplyShelf(this)));
            FieldFace.line(g,font,table+68,body+3,usable-184,label,SEAL,false);
        }else FieldFace.line(g,font,table+1,body+3,usable-headings-1,label,SEAL,false);
        if(tab==CATALOGUE){
            center(table+usable-headings,body+3,book,w<470?"?":"Книга",PALE);
            center(table+usable-headings+book,body+3,demo,w<470?"Опыт":"В работе",PALE);
            for(int j=1;j<=3;j++)center(table+usable-(4-j)*bw,body+3,bw,j==3 && bw<28?"Ф.":FINISH[j],PALE);
        }
        if(tab==AUDIO){
            if(focus!=null && focus.audio())button(table+usable-113,body,58,13,"again","Ещё раз",null,COAT,()->listen(focus));
            button(table+usable-53,body,53,13,"halt","Стоп",null,0xFF84442D,()->{stop();message="";});
        }
        if(size==0){
            center(table,body+29,usable,"Ничего не нашлось",PALE);
            button(table+10,body+48,usable-20,20,"clear","Сбросить поиск",null,COAT,()->group(0));
            return;
        }
        for(int j=0;j<size;j++){
            var row=data.get(j+offset[tab]);
            int yy=y+space*j/pageSize,hh=y+space*(j+1)/pageSize-yy-1,bar=table+usable-headings;
            int cw=bar-table;
            boolean hot=hover(table,yy,cw,hh);
            boolean selected=row.equals(row.audio()?focus:current);
            boolean playing=selected && sample!=null;
            boolean glow=hover(table,yy,usable,hh);
            if(glow)over=row;
            rect(table,yy,cw,hh,hot?SEAL:selected?0xFFB6DAC1:PAPER);
            int center=yy+(hh-8)/2;
            if(row.audio()){
                int badge=row.effect()?COAT:row.code().equals("+")?0xFF80411C:0xFF4F3B61;
                rect(table,yy,22,hh,badge);
                var event=minecraft.getSoundManager().getSoundEvent(row.sound());
                boolean found=event!=null && event.getWeight()>0;
                center(table,center,22,!found?"—":playing?"♪":"▶",found?CREAM:SEAL);
                if(!found && glow)tip="Записи нет в выбранном наборе ресурсов";
            }else{
                rect(table,yy,22,hh,selected?0xFF476052:0xFF805734);
                center(table,center,22,row.code(),CREAM);
            }
            int labelWidth=cw-30;
            if(row.audio() && w>=395){
                var d=row.aliases();int max=Math.min(101,cw/3);
                FieldFace.line(g,font,bar-max,center,max-3,d,COAT,false);labelWidth-=max;
            }
            FieldFace.line(g,font,table+26,center,labelWidth,row.title(),INK,false);
            if(hot && font.width(row.title())>labelWidth)tip=row.title();
            buttons.add(new Target(table,yy,cw,hh,"row"+j,()->travel(row,0)));
            if(row.audio()){
                button(bar+1,yy,52,hh,"show"+j,"Смотреть","Открыть эпизод с моделью и звуком",COAT,
                    ()->minecraft.setScreen(new BoothScreen(Takes.forSound(row))));
            }
            if(row.exhibit()){
                boolean help=hover(bar+1,yy,book-1,hh);
                rect(bar+1,yy,book-1,hh,help?SEAL:0xFF3B5E5D);
                if(hh>=16)g.renderItem(BOOK,bar+(book-16)/2,yy+(hh-16)/2);
                else center(bar+1,center,book-1,"?",help?INK:CREAM);
                if(help)tip="Читать в книге · "+row.title();
                buttons.add(new Target(bar+1,yy,book-1,hh,"read"+j,()->Handbook.open(row.key())));
                var target=example(row);
                if(target!=null){
                    button(bar+book+1,yy,demo-1,hh,"demo"+j,w>=470?"В работе":target.code(),
                        "К схеме «"+target.title()+"»",0xFF356860,()->scheme(target));
                }else{
                    rect(bar+book+1,yy,demo-1,hh,0xFF1F393A);
                    center(bar+book+1,center,demo-1,"—",0xFF8DAFAB);
                    if(hover(bar+book+1,yy,demo-1,hh))tip="Отдельного примера на поле нет. Устройство есть в наборах Р1–Р3.";
                }
            }
            if(row.exhibit())for(int series=1;series<=3;series++){
                int pos=bar+book+demo+(series-1)*bw+1;int fin=series;
                boolean highlight=hover(pos,yy,bw-1,hh);
                rect(pos,yy,bw-1,hh,highlight?SEAL:STYLES[series]);
                var item=icon(row,series);
                if(!item.isEmpty() && hh>=16)g.renderItem(item,pos+(bw-17)/2,yy+(hh-16)/2);
                else center(pos,center,bw-1,FINISH[series],CREAM);
                if(highlight)tip=FINISH[series]+"  ·  "+row.title();
                buttons.add(new Target(pos,yy,bw-1,hh,"look"+j+"-"+series,()->travel(row,fin)));
            }
        }
    }
    private void tools(){
        int width=w-14,x=left+7;
        String[] name={"Старт","Последнее место", "Сменить роль",minecraft.player.isCreative()?"В выживание":"Свободный полёт",
                       "Передышка", "Книга механика"};
        String[] desc={"Вернуться к ряду ядер в центре поля.","Перейти на предыдущую безопасную позицию.",
            "Хозяин или нарушитель. Жетон в восьмой ячейке меняет роль и без меню.",
            "Построй свою схему. Для проверки охраны вернись в выживание.",
            "Восстанавливает здоровье, сытость и снимает эффекты на полигоне.",
            "Руководство по устройствам, производству и выживанию."};
        Runnable[] act={FieldTravel::home, FieldTravel::previous,FieldTravel::role,FieldTravel::flight,
                        FieldTravel::rest,()->Handbook.open("")};
        int space=foot-body-4;
        for(int i=0;i<name.length;i++){
            int y=body+space*i/name.length,bh=body+space*(i+1)/name.length-y-1;
            var id=i;
            int bw=Math.min(139,width/3+5);
            button(x,y,bw,bh,"tool"+i,name[i],desc[i],i==2?0xFF85512B:COAT,()->outside(act[id]));
            rect(x+bw+1,y,width-bw-1,bh,PAPER);
            var paragraphs=font.split(c(desc[i]),width-bw-10);
            if(hover(x+bw+1,y,width-bw-1,bh))tip=desc[i];
            if(bh<20 || paragraphs.size()>2)FieldFace.line(g,font,x+bw+5,y+(bh-8)/2,width-bw-9,desc[i],INK,false);
            else for(int j=0;j<paragraphs.size();j++)
                g.drawString(font,paragraphs.get(j),x+bw+5,y+(bh-paragraphs.size()*9)/2+9*j,INK,false);
        }
    }
    private void status(){
        String s;
        var item=over!=null?over:tab==AUDIO?focus:current;
        if(!message.isEmpty())s=message;
        else if(item!=null && item.section()==tab){
            s=item.note();
        }else s=switch(tab){
            case CATALOGUE->"Название ведёт ко всему ряду, значок серии — к прибору. Книга открывает его статью. Открой «В работе», чтобы испытать прибор в собранной схеме.";
            case VISIT->"Выбери собранную схему. Перед стартом можно сменить серию и роль.";
            case AUDIO->"Нажми на название для прослушивания. Нажми «Смотреть», чтобы разглядеть движение в момент звука. Наведи курсор на строку, чтобы узнать, когда он звучит в игре.";
            default->"Это отдельный мир для опытов. Пробуй схемы по одной. Изменения сохраняются только в этой копии.";
        };
        rect(left+6,foot,w-12,30,0xFF102427);
        if(tip!=null)s=tip+"  ·  "+s;
        var lines=font.split(c(s),w-22);
        for(int i=0;i<Math.min(lines.size(),3);i++){
            g.drawString(font,lines.get(i),left+11,foot+3+i*9,i==0 && tip!=null?SEAL:PALE,false);
        }
        if(lines.size()>3 && over!=null){
            g.renderComponentTooltip(font,List.of(c(tip==null?over.title():tip),c(over.note())),mx,my);
        }
    }
    private void lower(){
        int x=left+6,y=foot+32,span=w-12;
        button(x,y,38,19,"first","К делу","Попробовать в деле",COAT,()->{if(Exercises.ENABLED)minecraft.setScreen(new BenchScreen());else outside(FieldTravel::home);});
        button(x+40,y,45,19,"back","Назад","К предыдущей позиции",COAT,()->outside(FieldTravel::previous));
        int end=x+span;
        button(end-49,y,49,19,"exit","Закрыть",null,0xFF743F2C,this::onClose);
        if(tab==TOOLS)return;
        button(x+88,y,20,19,"prev","‹","Предыдущая страница",COAT,()->page(-1));
        button(x+109,y,20,19,"next","›","Следующая страница",COAT,()->page(1));
        int room=span-184;
        if(tab==AUDIO){
            String flag=TheatreCues.rehearsal()?"Повторы вкл.":"Повторы выкл.";
            button(x+132,y,room,19,"repeat",flag,"В личном мире можно повторять сценки без долгой паузы.",COAT,()->{
                TheatreCues.rehearsal(!TheatreCues.rehearsal());
                message=TheatreCues.rehearsal()?"У приборов можно повторять сценки. В кампании сохраняются обычные паузы.":"Снова действуют обычные паузы между шутками.";
            });
        }else if(!visible().isEmpty()){
            int bh=(room-2)/2;
            button(x+132,y,bh,19,"lastrow",bh>69?"← Предыдущий":"← Прибор","К предыдущему образцу",COAT,()->adjacent(-1));
            button(x+134+bh,y,room-2-bh,19,"nextrow",bh>69?"Следующий →":"Вперёд →","К следующему образцу",COAT,()->adjacent(1));
        }
    }
    @Override public void render(GuiGraphics gg,int x,int y,float delta){
        g=gg;mx=x;my=y;tip=null;over=null;buttons.clear();
        rect(0,0,width,height,0x81071720);rect(left+2,top+3,w,h,0x94000000);
        FieldFace.frame(g,left,top,w,h);
        int sx=left+9,sy=top+8;
        rect(sx,sy,19,14,SEAL);center(sx,sy+3,19,Exercises.ENABLED?"15":"14",INK);
        text(sx+25,sy+3,w<375?"ПОЛЕ":"ИСПЫТАТЕЛЬНОЕ ПОЛЕ",CREAM);
        if(tab!=TOOLS){
            search.render(g,x,y,delta);
            button(left+w-26,top+6,19,17,"clear","×","Сбросить поиск",COAT,()->group(0));
        }else text(left+w-92,sy+3,"Одиночный мир",PALE);
        int n=(w-12)/5;
        int dx=left+6;
        for(int id:new int[]{0,1,4,2,3}){
            boolean stage=id==4;
            button(dx,top+27,n-1,19,"tab"+id,TABS[id],stage?"Разыграть любой эпизод вблизи, с поворотом и звуком":null,
                stage?0xFF91552C:id==tab?0xFF3B7972:0xFF294245,()->{
                    if(id==4)minecraft.setScreen(new BoothScreen());
                    else if(id==3 && Exercises.ENABLED && tab!=TOOLS)minecraft.setScreen(new BenchScreen());
                    else switchTo(id);
                });
            if(id==tab)rect(dx,top+44,n-1,2,SEAL);
            dx+=n;
        }
        if(tab==TOOLS)tools();else list();
        lower();status();
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0)for(var target:buttons)if(target.has(x,y)){
            setFocused(null);
            target.action().run();return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double down){
        if(down!=0)page(down<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==InputConstants.KEY_ESCAPE || TestField.OPEN.matches(key,scan)){onClose();return true;}
        if(key==InputConstants.KEY_RETURN && tab!=TOOLS && !visible().isEmpty()){
            travel(visible().get(Math.min(offset[tab],visible().size()-1)),0);return true;
        }
        if(tab!=TOOLS && (key==InputConstants.KEY_PAGEUP || key==InputConstants.KEY_PAGEDOWN)){
            page(key==InputConstants.KEY_PAGEUP?-1:1);return true;
        }
        if(tab!=TOOLS && !search.isFocused() && key==InputConstants.KEY_F && hasControlDown()){
            setFocused(search);return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    // Real UI target geometry used only by the separate, opt-in capture fixture.
    public boolean choose(String id){
        if(!Boolean.getBoolean("frostbases.clientCheck"))return false;
        for(var b:buttons)if(b.id().equals(id))return mouseClicked(b.x()+b.w()/2.,b.y()+b.h()/2.,0);
        return false;
    }
}
