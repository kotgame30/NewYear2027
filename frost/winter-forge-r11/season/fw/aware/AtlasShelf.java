package fw.aware;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import static fw.aware.SkillBook.*;

/** Client-only view of the R13 catalogue. The server owns every unlock, purchase and craft. */
final class AtlasShelf {
    private static final int CREAM=0xffffedc5,GOLD=0xffffd78a,FOG=0xffb3d3f0,
        INK=0xff422814,RUST=0xff86431a,SEA=0xff11584f,LINE=0xffb08247;
    private static final int[] rows={261,435,609,783};
    private final SkillBook b;
    private final ChapterPage c;
    AtlasShelf(SkillBook owner,ChapterPage page){b=owner;c=page;}

    private void text(GuiGraphics g,String s,int x,int y,float scale,int color,int w){
        b.text(g,s,x,y,scale,color,w,false);
    }
    private void mid(GuiGraphics g,String s,int x,int y,float scale,int color,int w){
        b.text(g,s,x,y,scale,color,w,true);
    }
    private void paragraph(GuiGraphics g,String s,int x,int y,int w,int h,float scale,int color){
        var lines=b.font.getSplitter().splitLines(s,(int)(w/scale),Style.EMPTY);
        while(lines.size()*round(12*scale)>h&&scale>1.5f){
            scale-=.08f;
            lines=b.font.getSplitter().splitLines(s,(int)(w/scale),Style.EMPTY);
        }
        for(var line:lines){
            text(g,line.getString(),x,y,scale,color,w);
            y+=round(12*scale);
        }
    }
    private static void sprite(GuiGraphics g,String k,int x,int y,int size){
        tex(g,"atlas9/"+k,x-size/2,y-size/2,size,size);
    }
    private static void volume(GuiGraphics g,int id,int x,int y,int size,float turn){
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        tint(0x140a23,.56);sprite(g,"cover"+id,4,5,size);white();
        sprite(g,"cover"+id,0,0,size);g.pose().popPose();
    }
    private static void diamond(GuiGraphics g,int x,int y,int color){
        g.fill(x-6,y-2,x+6,y+2,color);
        g.fill(x-4,y-4,x+4,y+4,color);
        g.fill(x-2,y-6,x+2,y+6,color);
    }
    private static void dots(GuiGraphics g,int x,int y,int bits){
        g.fill(x-29,y-10,x+29,y+10,0xff7a8598);
        g.fill(x-28,y-9,x+28,y+9,0xff17203a);
        for(int j=0;j<3;j++)diamond(g,x+16*(j-1),y,(bits&(1<<j))!=0?0xff7bf2ff:0xff50536d);
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xff987b5a);
        g.fill(x+2,y+2,x+w-2,y+h-2,0xff37354c);
        g.fill(x+4,y+4,x+w-4,y+h-4,0xff191d37);
    }
    void heading(GuiGraphics g){
        if(c.index()){
            volume(g,b.pick,180,123,48,-6);
            text(g,known.size()+" / "+Chapters.books.length,211,111,2.7f,CREAM,146);
            pic(g,"title10",400,80,467,82);
        }else{
            c.dark(g,148,95,210,51);
            mid(g,"‹ Все книги",253,110,2.44f,CREAM,184);
            mid(g,c.smith?"Северная кузница":c.overview>=0?"Дерево навыков":"Где искать книгу",628,108,3.38f,GOLD,510);
        }
    }
    void draw(GuiGraphics g,double t){
        if(c.hunting){sources(g,t);return;}
        if(c.smith){smith(g,t);return;}
        if(c.overview>=0){skills(g,t);return;}
        for(int k=0;k<rows.length;k++){
            String label=ChapterPage.TIERS[k];
            int y=b.flow(rows[k])-96-Math.min(32,b.extra()/(k==0?14:7)),color=ChapterPage.TONES[k];
            int dx=b.font.width(label)*14/10+22;
            int l=628-dx,r=628+dx;
            g.fill(258,y+10,l-5,y+12,0xafffffff&color);
            g.fill(r+5,y+10,998,y+12,0xafffffff&color);
            g.fill(l+6,y-5,r-5,y+26,0xc412172f);
            diamond(g,l,y+11,color);diamond(g,r,y+11,color);
            mid(g,label,628,y,2.8f,color,305);
        }
        for(var v:Chapters.books){
            int id=v.id(),x=v.x(),y=b.flow(c.seal(id).y());
            boolean selected=id==b.pick&&b.opening<0,hover=id==b.hot&&b.opening<0;
            boolean read=!b.unknown(id),small=v.kind().equals("epic");
            int sz=(small?143:164)+(hover?9:0),edge=small?46:52;
            if(selected||hover){
                tint(selected?0xffda73:0x9be2fc,(selected?.8:.46)+.1*Math.sin(t*3));
                center(g,"spark",x,y,sz+49);white();
            }
            center(g,"node"+v.kind()+(selected?"on":""),x,y,sz);
            if(!read&&!selected&&!hover)tint(0xb4b3ce,.91);
            spriteFace(g,id,x,y,round(sz*.56));white();
            if(selected){
                tint(0xffefb5,.86+.13*Math.sin(t*3));
                for(int s=0;s<4;s++){
                    double a=s*Math.PI/2;
                    center(g,"star",x+round((edge+2)*Math.cos(a)),y+round((edge+2)*Math.sin(a)),24);
                }
                white();
            }
            sprite(g,read?"done":"lock",x+edge-5,y+edge-6,32);
            if(!read&&v.kind().equals("rare"))dots(g,x,y+55,c.mask(id));
        }
        int y=892+b.extra();
        g.fill(226,y-26,1030,y+26,0xcf11152d);
        sprite(g,"lock",372,y,25);text(g,"Закрыто",393,y-10,2.29f,CREAM,136);
        dots(g,563,y,5);text(g,"Фрагменты",605,y-10,2.29f,CREAM,154);
        sprite(g,"done",797,y,25);text(g,"Изучено",818,y-10,2.29f,CREAM,136);
    }
    void tooltip(GuiGraphics g,int id){
        var v=Chapters.owner(id);
        boolean closed=b.unknown(id);
        String status=!closed?"Книга прочитана":c.held(id)?"Книга в инвентаре":
            v.kind().equals("rare")?"Фрагментов  "+Integer.bitCount(c.mask(id))+" / 3":"Книга не прочитана";
        int w=Math.clamp(round(b.font.width(v.name())*2.52)+50,295,443);
        int x=Math.clamp(v.x()-w/2,148,1135-w),y=b.flow(c.seal(id).y())-172;
        panel(g,x,y,w,97);
        mid(g,v.name(),x+w/2,y+19,2.55f,CREAM,w-29);
        mid(g,status,x+w/2,y+59,2.13f,closed?FOG:0xff9aefbf,w-24);
    }
    private static void spriteFace(GuiGraphics g,int root,int x,int y,int size){
        tex(g,"chapters/book"+root,x-size/2,y-size/2,size,size);
    }
    private void sources(GuiGraphics g,double t){
        int id=b.pick,d=b.extra();
        String kind=Chapters.owner(id).kind();
        boolean rare=kind.equals("rare"),legend=kind.equals("legendary"),epic=kind.equals("epic");
        var list=AtlasCatalog.sources(id);
        int start=(legend?345:epic?486:440)+d*2/3;
        int cy=(start+152)/2+round(3*Math.sin(t*1.6));
        tint(0xffdab5,.59);center(g,"spark",628,cy,408);white();
        volume(g,id,628,cy,Math.min(250,start-182),-9);
        panel(g,155,start,945,915+d-start);
        text(g,legend?"Боссы данжей":epic?"Блуждающий мини-босс":"Заброшенные мастерские",183,start+26,2.95f,GOLD,882);
        int top=start+74;
        g.fill(183,top,1072,top+2,0xff756578);
        if(epic){
            text(g,list[0],183,top+28,3.13f,CREAM,880);
            paragraph(g,"За пределами лагеря ищи подсказку «Свежий след». Победи мини-босса и подбери его книгу.",183,top+86,877,87,2.53f,FOG);
            text(g,"В бою",183,top+186,2.65f,GOLD,850);
            paragraph(g,list[1],183,top+236,877,101,2.57f,0xffe6e2fc);
            return;
        }
        int n=legend?4:3,step=(838+d-top)/n;
        for(int j=0;j<n;j++){
            int y=top+j*step,ty=y+step/2;
            if(j>0)g.fill(183,y,1072,y+1,0xff77647b);
            if(rare){
                boolean got=(c.mask(id)&(1<<j))!=0;
                if(!got)tint(0x9898b2,.47);
                sprite(g,"part"+id+"_"+(j+1),212,ty,64);white();
                text(g,"Фрагмент "+Bindings.NUM[j]+" · "+list[j],257,ty-28,2.63f,CREAM,758);
                text(g,got?"В инвентаре":c.held(id)?"Книга уже собрана":"Нужно найти",257,ty+10,2.2f,FOG,708);
                if(got)sprite(g,"done",1054,ty,31);
            }else{
                text(g,legend?AtlasCatalog.bosses[j]:list[j],183,ty-28,2.68f,CREAM,878);
                text(g,legend?AtlasCatalog.places[j]:"Сундук мастерской",183,ty+10,2.23f,FOG,878);
            }
        }
        String note=rare?"Сложи три разных фрагмента в ячейках крафта в любом порядке.":
            legend?"Шанс получить эту книгу у каждого босса — 20 %. Книга может выпасть повторно.":
            "В одном из этих сундуков ищи целую книгу. Возьми её в руку и нажми ПКМ.";
        paragraph(g,note,183,851+d,880,58,2.32f,0xffe6e2fc);
    }
    // The compact tree uses the same IDs, edges and gate data as the full, interactive rank view.
    private int treeY(int y){
        int d=b.extra();
        return 216+d/10+round((y-225)*(426.+d-d/10)/477);
    }
    int treeHit(int x,int y){
        for(var n:Chapters.owner(b.pick).nodes()){
            int dx=Math.abs(n.x()-x),dy=y-treeY(n.y());
            if(dx<=54&&Math.abs(dy)<=53||dx<=c.labelWidth(n)/2&&dy>=49&&dy<82)return n.id();
        }
        return -1;
    }
    private void edge(GuiGraphics g,Chapters.Node from,Chapters.Node to){
        int x=from.x(),y=treeY(from.y()),dx=to.x()-x,dy=treeY(to.y())-y;
        int length=round(Math.hypot(dx,dy));
        boolean met=b.rank(from.id())>0&&b.rank(to.id())>0;
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(Math.atan2(dy,dx))));
        if(met)g.fill(32,-2,length-32,2,0xff85e4cd);
        else for(int i=38;i<length-38;i+=17)g.fill(i,-2,i+9,2,0xb89c9cca);
        g.pose().popPose();
    }
    private void skills(GuiGraphics g,double t){
        var v=Chapters.owner(b.pick);
        if(b.hot>=0&&Chapters.owner(b.hot)==v)c.overview=b.hot;
        for(var n:v.nodes())for(var e:n.edges())edge(g,Chapters.node(e.from()),Chapters.node(e.to()));
        for(var n:v.nodes()){
            int x=n.x(),y=treeY(n.y()),i=n.id(),w=c.labelWidth(n);
            boolean selected=c.overview==i;
            if(selected){
                tint(0xffda73,.75+.14*Math.sin(t*3));
                center(g,"spark",x,y,177);white();
            }
            center(g,"node"+v.kind()+(selected?"on":""),x,y,143);
            icon(g,i,x,y,80);
            if(selected){
                tint(0xffffb9,1);
                for(int s=0;s<4;s++)center(g,"star",x+round(48*Math.cos(s*Math.PI/2)),y+round(48*Math.sin(s*Math.PI/2)),20);
                white();
            }
            if(b.rank(i)>0)sprite(g,"done",x+38,y+34,27);
            g.fill(x-w/2,y+49,x+(w+1)/2,y+80,0xed11162f);
            mid(g,n.name(),x,y+56,2.1f,selected?GOLD:CREAM,w-12);
        }
    }
    private void skillDetails(GuiGraphics g,int mx,int my){
        var n=Chapters.node(c.overview);
        int y=739+b.extra(),rank=b.rank(n.id()),max=n.cost().length;
        panel(g,155,y,945,176);
        text(g,n.name(),183,y+26,2.97f,GOLD,730);
        mid(g,rank+" / "+max,1021,y+26,2.55f,CREAM,104);
        String cost=rank>=max?"Максимальный ранг":"Стоимость следующего ранга · "+n.cost()[rank]+" очк"+switch(n.cost()[rank]){case 1->"о";case 2,3,4->"а";default->"ов";};
        text(g,cost,183,y+78,2.36f,0xffe6e2fc,538);
        String note;
        if(n.id()==b.pick)note="Начало ветки · "+Chapters.owner(b.pick).name();
        else{
            var link=new java.util.StringJoiner(" + ");
            for(int[] step:b.path(n.id()))link.add(all[step[0]].name()+(step[1]>1?" × "+step[1]:""));
            note=link.length()>0?"Нужно · "+link:"Ветка · "+Chapters.owner(b.pick).name();
        }
        text(g,note,183,y+123,2.33f,FOG,544);
        action(g,"К навыку  ›",mx,my,764,y+80,307,70,true);
    }
    private void smith(GuiGraphics g,double t){
        int id=b.pick,d=b.extra(),shift=d/2;
        var p=NorthArms.plan(Chapters.owner(id).number());
        int cy=258+shift/2+round(3*Math.sin(t*1.65));
        tint(0xffcc88,.58);center(g,"spark",628,cy,393);white();
        sprite(g,"weapon"+id,628,cy,Math.min(265,204+shift));
        mid(g,p.name(),628,375+shift,3.55f,CREAM,880);
        mid(g,p.type(),628,420+shift,2.38f,0xffeee0ef,873);
        int start=464+shift;
        panel(g,155,start,945,693+d-start);
        text(g,p.passive(),183,start+18,2.82f,GOLD,880);
        paragraph(g,p.tip(),183,start+54,889,81+d/4,2.55f,0xffede9ff);
        int y=start+143+d/4;
        text(g,"Пробуждение · "+p.awakening(),183,y,2.56f,GOLD,885);
        paragraph(g,p.plus(),183,y+34,890,49+d/4,2.47f,0xffede9ff);
        y=705+d;
        panel(g,155,y,945,112);
        text(g,"Ковка",182,y+18,2.39f,GOLD,180);
        text(g,"Железо × "+p.iron()+"    Осколки аметиста × "+p.shards()+"    "+p.focus().getDescription().getString()+" × "+p.count(),368,y+18,2.18f,CREAM,703);
        g.fill(183,y+53,1072,y+54,0xff756578);
        text(g,"Пробуждение",182,y+70,2.37f,GOLD,177);
        text(g,"Алмазы × "+p.diamonds()+"    Золото × "+p.gold()+"    Осколки аметиста × "+p.shards(),368,y+70,2.18f,CREAM,703);
    }
    private void action(GuiGraphics g,String label,int mx,int my,int x,int y,int width,int h,boolean green){
        boolean over=mx>=x&&mx<x+width&&my>=y&&my<y+h;
        g.fill(x,y,x+width,y+h,0xff492819);
        g.fill(x+2,y+2,x+width-2,y+h-2,over?0xffffe7a9:0xffaf7736);
        g.fillGradient(x+4,y+4,x+width-4,y+h-4,green||over?0xff236365:0xff2e3653,green||over?0xff133841:0xff191f35);
        mid(g,label,x+width/2,y+h/2-12,2.85f,over?0xffffffff:CREAM,width-21);
    }
    private void gauge(GuiGraphics g,String label,int y,int value,int total){
        text(g,label,1175,y,2.38f,INK,348);
        mid(g,value+" / "+total,1594,y,2.26f,SEA,91);
        for(int i=0;i<total;i++){
            int x=1175+i*468/total,r=1175+(i+1)*468/total-4;
            g.fill(x,y+34,r,y+45,i<value?0xff227663:0x42694724);
        }
    }
    private void fragments(GuiGraphics g,int id,int y){
        int bits=c.mask(id),n=Integer.bitCount(bits),space=Math.min(45,b.extra()/5);
        text(g,"Фрагменты книги",1175,y,2.55f,RUST,342);
        mid(g,n+" из 3",1596,y,2.43f,INK,85);
        for(int j=0;j<3;j++){
            boolean got=(bits&(1<<j))!=0;
            int x=1175+j*158,cy=y+74+space/4;
            g.fill(x,cy-34,x+148,cy+34,got?LINE:0x885d3e2e);
            g.fill(x+2,cy-32,x+146,cy+32,got?0xfff0cf93:0xffe6c892);
            if(!got)tint(0x756449,.47);
            sprite(g,"part"+id+"_"+(j+1),x+(got?48:57),cy,56);white();
            mid(g,Bindings.NUM[j],x+(got?85:98),cy-10,2.28f,INK,37);
            if(got)sprite(g,"done",x+119,cy,23);
        }
        String hint=n==3?"Сложи I, II и III в ячейках крафта в любом порядке.":n==2?
            "Ищи фрагмент "+Bindings.NUM[Integer.numberOfTrailingZeros(7^bits)]+" в сундуке заброшенной мастерской.":
            "Ищи недостающие части в сундуках заброшенных мастерских.";
        paragraph(g,hint,1175,y+120+space/2,463,59+space/2,2.26f,INK);
    }
    private void hint(GuiGraphics g,Chapters.Book v,int y){
        int id=v.id();
        if(c.held(id)){
            text(g,"Книга в инвентаре",1175,y+7,2.6f,SEA,455);
            paragraph(g,"Возьми её в основную руку и нажми ПКМ. Откроются специализация и чертёж оружия.",1175,y+56,461,117,2.28f,INK);
            return;
        }
        if("rare".equals(v.kind())){fragments(g,id,y);return;}
        boolean epic="epic".equals(v.kind()),legend="legendary".equals(v.kind());
        text(g,epic?"Блуждающий мини-босс":legend?"Четыре данжа":"Заброшенные мастерские",1175,y,2.55f,RUST,463);
        text(g,epic?AtlasCatalog.sources(id)[0]:legend?"Любой финальный босс":"Сундук мастерской",1175,y+42,2.42f,INK,462);
        String msg=epic?"Ищи «Свежий след» за пределами лагеря. Победи странника и подбери книгу.":
            legend?"За победу выпадает одна книга из пяти. Шанс получить эту — 20 %.":
            "В сундуке лежит целая книга. Возьми её в руку и нажми ПКМ.";
        paragraph(g,msg,1175,y+82,464,95+Math.min(45,b.extra()/5),2.3f,INK);
    }
    void card(GuiGraphics g,long now,int x,int y){
        b.viewY=b.viewEnd=b.scrollLimit=b.scroll=0;
        int id=b.pick,d=b.extra(),h=195+Math.min(83,d*54/100),start=124+h;
        var v=Chapters.owner(id);
        var p=NorthArms.plan(v.number());
        boolean read=c.forgeLink();
        b.paper(g,"paper");
        b.hero(g,id,h,now);
        text(g,v.name(),1174,start+3,3.92f,INK,385);
        sprite(g,read?"done":"lock",1185,start+61,24);
        text(g,read?"Книга прочитана":"Книга не прочитана",1205,start+52,2.19f,read?SEA:RUST,327);
        volume(g,id,1606,start+38,83,-6);
        g.fill(1175,start+90,1639,start+92,LINE);
        int gap=Math.min(45,d/5);
        paragraph(g,AtlasCatalog.summary(id),1175,start+110,464,525+d-gap-start-118,2.47f,INK);
        int wy=712+d;
        if(read){
            int learned=0,ranks=0;
            for(var skill:v.nodes()){
                int n=b.rank(skill.id());
                if(n>0)learned++;
                ranks+=n;
            }
            gauge(g,"Навыки для ковки",wy-157-gap,Math.min(learned,p.need()),p.need());
            gauge(g,"Ранги для пробуждения",wy-91-gap*2/3,Math.min(ranks,p.requiredRanks()),p.requiredRanks());
        }else hint(g,v,wy-187-gap);
        boolean over=read&&x>=1171&&x<1641&&y>=wy&&y<wy+112;
        g.fill(1171,wy,1641,wy+112,over?SEA:LINE);
        g.fill(1173,wy+2,1639,wy+110,0xffffe8b6);
        g.fill(1175,wy+4,1637,wy+108,over?0xfff5daa3:0xffebcc96);
        sprite(g,(read?"weapon":"shadow")+id,1225,wy+55,89);
        text(g,read?"Чертёж открыт":"Чертёж оружия",1281,wy+25,2.2f,RUST,339);
        text(g,p.name(),1281,wy+57,2.73f,SEA,over?318:349);
        if(over)mid(g,"›",1618,wy+45,3.2f,SEA,22);
        if(!read)action(g,c.hunting?"К специализациям  ›":"Где искать книгу  ›",x,y,1171,838+d,470,81,false);
        else{
            if(c.overview>=0)skillDetails(g,x,y);
            action(g,c.overview>=0?"Навыки  ‹":"Навыки  ›",x,y,1171,838+d,229,81,true);
            action(g,c.smith?"Кузница  ‹":"Кузница  ›",x,y,1412,838+d,229,81,c.smith);
            if(c.smith)action(g,"Открыть чертёж в кузнице  ›",x,y,155,830+d,945,85,false);
        }
    }
}
