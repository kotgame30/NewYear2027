package fw.aware;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import java.util.*;
import static fw.aware.SkillBook.*;

/** The two scales of the same native map. A closed volume never exposes a purchasable node. */
final class ChapterPage {
    private static final Layout[] seals=new Layout[Chapters.CAP];
    private static final Link[][] routes=new Link[Chapters.CAP][];
    private static final int GOLD=0xffffdc8c,INK=0xff412510,SEA=0xff175347;
    private static final String[] TIERS={"Легендарные","Эпические","Редкие","Необычные"};
    private static final int[] TONES={0xfffbc951,0xffddb4fc,0xff9eddfb,0xffb6ea9c};
    private final SkillBook b;
    private final int[] memory=new int[Chapters.CAP];
    int rowStep=49;
    boolean inside;
    ChapterPage(SkillBook b){this.b=b;}

    static void install(){
        var x=all[38];
        all[38]=new Entry(38,"Осмотр обвесов",x.b(),x.school(),x.ix(),x.x(),x.y(),x.hint(),x.desc(),x.type(),x.cost(),x.stats(),x.gate(),x.extra(),x.req());
        for(var v:Chapters.books){
            seals[v.id()]=new Layout(v.id(),v.x(),v.y(),94,null,new Link[0],v.kind(),v.kind());
            var lines=new ArrayList<Link>();
            for(var n:v.nodes()){
                int i=n.id();
                all[i]=new Entry(i,n.name(),10,-1,n.number(),n.x(),n.y(),"","",n.type(),n.cost(),new String[0],i==n.chapter()?v.gate():0,n.extra(),n.req());
                for(var e:n.edges())lines.add(new Link(e.from(),e.to(),e.xy(),false));
                layout[i]=new Layout(i,n.x(),n.y(),n.size(),null,new Link[0],v.kind(),n.type());
                cards[i]=new Card(Arrays.stream(n.rows()).map(r->new Row(r.x(),r.y(),r.w(),r.h(),r.heroH(),r.bottomY())).toArray(Row[]::new));
                aspect[i]=500./246;
            }
            routes[v.id()]=lines.toArray(Link[]::new);
        }
    }
    Layout seal(int id){return seals[id];}
    double aspect(int id){return Chapters.owner(id).aspect();}
    float anchor(int id){return switch(id){case 143,147,150,151,154,158->.09f;case 145,152,153,155->.02f;default->.21f;};}
    void exit(){inside=false;}
    void select(int id){
        if(!Chapters.root(id))inside=true;
        if(inside)memory[Chapters.node(id).chapter()]=id;
    }
    void enter(int root){
        if(!known.contains(root))return;
        inside=true;
        b.select(memory[root]>0?memory[root]:root);
        b.transition=time();
    }
    void shelf(){
        int root=Chapters.node(b.pick).chapter();
        inside=false;b.back=-1;b.history.clear();b.select(root);b.transition=time();
    }
    void cycle(int d){
        int n=Chapters.owner(b.pick).number()-1;
        for(int i=1;i<Chapters.books.length;i++){
            int next=Chapters.books[Math.floorMod(n+d*i,Chapters.books.length)].id();
            if(known.contains(next)){b.back=-1;b.history.clear();enter(next);return;}
        }
    }
    int hit(int x,int y){
        if(inside){
            for(var n:Chapters.owner(b.pick).nodes()){
                int dy=y-b.flow(n.y()),dx=Math.abs(x-n.x());
                if(dx<=n.size()/2&&Math.abs(dy)<=n.size()/2||
                    dx<=labelWidth(n)/2&&dy>=n.size()/2-3&&dy<n.size()/2+29)return n.id();
            }
        }else for(var v:Chapters.books)if(Math.abs(x-v.x())<=52&&Math.abs(y-b.flow(v.y()))<=52)return v.id();
        return -1;
    }
    boolean forgeLink(){return Chapters.owner(b.pick)!=null&&!b.unknown(b.pick);}
    boolean click(int x,int y){
        boolean preview=!inside&&b.unknown(b.pick)&&Chapters.owner(b.pick)!=null&&previewHit(x,y);
        if(preview||forgeLink()&&(inside?x>=1173&&x<1349&&y>=114&&y<156:x>=148&&x<341&&y>=95&&y<146)){
            int number=Chapters.owner(b.pick).number();
            b.s.onClose();
            ForgeWire.Request.send(6,number,0);
            return true;
        }
        if(inside){
            if(x>=147&&x<372&&y>=92&&y<151||x>=1485&&x<1646&&y>=110&&y<157){shelf();return true;}
            if(y>=94&&y<152&&known.size()>1){
                if(x>=366&&x<423){cycle(-1);return true;}
                if(x>=877&&x<925){cycle(1);return true;}
            }
            return false;
        }
        int i=hit(x,y);
        if(i>=0){
            b.back=-1;b.history.clear();
            if(b.pick==i&&!b.unknown(i))enter(i);else b.select(i);
            return true;
        }
        if(x<1140||b.unknown(b.pick))return false;
        if(x>1165&&x<1466&&y>=842+b.extra()&&y<921+b.extra())enter(b.pick);
        else if(y>=b.viewY&&y<b.viewEnd)for(var req:b.requirements)if(y+b.scroll>=req.top()&&y+b.scroll<req.top()+rowStep-1){
            b.back=b.pick;b.select(req.skill());break;
        }
        return true;
    }
    boolean previewHit(int x,int y){
        int top=830+b.extra();
        return x>=1171&&x<1641&&y>=top&&y<top+81;
    }
    void sealed(GuiGraphics g,int x,int y){
        var v=Chapters.owner(b.pick);
        var plan=NorthArms.plan(v.number());
        int delta=b.extra(),mid=1406,bronze=0xff895222;
        b.paper(g,"paper");
        b.slice(g,"sealedcard",1140,80,532,861,0,275,275);
        String rarity=switch(v.kind()){
            case "legendary"->"Легендарная";
            case "epic"->"Эпическая";
            case "rare"->"Редкая";
            default->"Необычная";
        };
        b.text(g,rarity+" книга",1176,375,2.1f,bronze,290,false);
        b.text(g,"Не прочитана",1550,375,2.05f,bronze,166,true);
        g.fill(1176,404,1637,406,0xffb48647);
        b.text(g,v.name(),mid,430,3.2f,INK,458,true);
        int y1=495+delta/3;
        g.fill(1171,y1,1641,y1+117,0xffbb894c);
        g.fill(1174,y1+3,1638,y1+114,0xfff1d49a);
        b.text(g,"Чертёж оружия",mid,y1+20,2.1f,bronze,415,true);
        b.text(g,"«"+plan.name()+"»",mid,y1+62,2.8f,SEA,428,true);
        int y2=656+delta*2/3;
        b.text(g,"Возьми эту книгу в руку",mid,y2,2.35f,INK,455,true);
        b.text(g,"и нажми ПКМ. Откроются",mid,y2+34,2.35f,INK,455,true);
        b.text(g,"специализация и чертёж.",mid,y2+68,2.35f,INK,455,true);
        dark(g,1171,830+delta,470,81);
        if(previewHit(x,y))g.fill(1174,833+delta,1638,908+delta,0xff216350);
        b.text(g,"Посмотреть оружие  ›",mid,857+delta,2.76f,GOLD,417,true);
    }
    void dark(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xffb5833d);g.fill(x+2,y+2,x+w-2,y+h-2,0xf51b263e);
    }
    void header(GuiGraphics g){
        if(!inside&&forgeLink()){
            dark(g,148,95,193,51);
            b.text(g,"Чертёж  ›",244,110,2.52f,GOLD,163,true);
        }
        if(inside){
            dark(g,148,95,193,51);b.text(g,"‹  Все книги",243,110,2.4f,0xffffefc4,169,true);
            if(known.size()>1){
                b.text(g,"‹",393,110,3.8f,GOLD,27,true);b.text(g,"›",898,110,3.8f,GOLD,27,true);
            }
            b.text(g,Chapters.owner(b.pick).name(),641,109,3.55f,0xffffe8be,465,true);
        }else{
            pic(g,"title10",400,80,467,82);
            int k=0;
            for(int y:new int[]{242,404,564,724}){
                int ty=b.flow(y)-91,c=TONES[k];
                int span=Math.max(77,(int)(b.font.width(TIERS[k])*1.14)+21);
                int l=628-span,r=628+span;
                g.fill(352,ty+10,l-5,ty+12,0x99ffffff&c);g.fill(r+5,ty+10,904,ty+12,0x99ffffff&c);
                g.fill(l+5,ty-6,r-5,ty+23,0xda12162f);
                for(int px:new int[]{l,r}){
                    g.fill(px-4,ty+8,px+4,ty+14,c);g.fill(px-2,ty+6,px+2,ty+16,c);
                }
                b.text(g,TIERS[k++],628,ty,2.25f,c,258,true);
            }
        }
    }
    int labelWidth(Chapters.Node n){return Math.min(293,b.font.width(n.name())*2+21);}
    void label(GuiGraphics g,int i,int x,int y){
        var n=Chapters.node(i);int w=labelWidth(n);
        int yy=y+n.size()/2-2;
        g.fill(x-w/2,yy,x+(w+1)/2,yy+29,0xee101528);
        if(i==b.pick)g.fill(x-w/2,yy+28,x+(w+1)/2,yy+30,0xffdfac54);
        b.text(g,n.name(),x,yy+6,2.02f,i==b.pick?GOLD:0xffffedc5,w-14,true);
    }
    void map(GuiGraphics g,long now,double t){
        if(inside){
            var v=Chapters.owner(b.pick);
            for(var e:routes[v.id()])b.line(g,e,b.rank(e.to())>0&&b.rank(e.from())>0?"met":b.pick==e.from()||b.pick==e.to()?"path":"normal",t);
            for(var n:v.nodes())b.drawNode(g,n.id(),now);
        }else for(var v:Chapters.books){
            int i=v.id(),x=v.x(),y=b.flow(v.y());
            boolean on=i==b.pick&&b.opening<0;
            boolean visible=!b.unknown(i);
            int tone=TONES[switch(v.kind()){case "legendary"->0;case "epic"->1;case "rare"->2;default->3;}];
            int sz=i==b.hot&&b.opening<0?158:151;
            if(on||visible){
                tint(on?0xffbe55:tone,on?.70:.24+.06*Math.sin(t*2+i));center(g,"spark",x,y,sz+26);white();
            }
            if(!visible)center(g,"book",x,y,round(sz*.89));
            else{
                center(g,"node"+v.kind()+(on?"on":""),x,y+(on?0:4),sz);
                tex(g,"chapters/book"+i,x-36,y-36,72,72);
            }
            if(on||visible){
                tint(on?0xffefbf:tone,on?.92:.67+.22*Math.sin(t*2.7+i));
                for(int s=0;s<4;s++){
                    double a=s*Math.PI/2+(on?0:.066*Math.sin(t+i));
                    center(g,"star",x+round(51*Math.cos(a)),y+round(51*Math.sin(a)),on?19:10);
                }white();
            }
        }
    }
    void infoButton(GuiGraphics g){
        if(forgeLink()){
            dark(g,1173,114,176,42);
            b.text(g,"Чертёж  ›",1261,126,2.23f,GOLD,150,true);
        }
        dark(g,1498,114,141,42);b.text(g,"О книге",1568,126,2.13f,0xffffe8bc,124,true);
    }
    void requirement(GuiGraphics g,int id,int needed,int level,int y,boolean met){
        requirement(g,id,needed,level,y,met,59);
    }
    void requirement(GuiGraphics g,int id,int needed,int level,int y,boolean met,int step){
        int hh=step-4,cy=y+hh/2;
        g.fill(1173,y,1639,y+hh,met?0x38298b66:0x26a46120);
        g.fill(1173,y+hh-1,1639,y+hh,0xffbb8750);
        icon(g,id,1202,cy,Math.min(43,hh-4));
        var title=all[id].name()+(needed>1?"  II":"");
        b.text(g,title,1233,cy-8,2.07f,met?SEA:INK,met?360:231,false);
        if(met)b.text(g,"✓",1615,cy-10,2.5f,SEA,30,true);
    }
    int paragraph(GuiGraphics g,String raw,int y,int col,float size,boolean render){
        var lines=b.font.getSplitter().splitLines(raw,(int)(458/size),Style.EMPTY);
        for(var line:lines){
            if(render)b.text(g,line.getString(),1176,y-b.scroll,size,col,460,false);
            y+=round(12.1*size);
        }
        return y+9;
    }
    int coverText(GuiGraphics g,Chapters.Book v,boolean render){
        int y=b.viewY;
        if(render)b.text(g,v.name(),1405,y+6-b.scroll,3.22f,INK,465,true);
        if(render&&forgeLink())b.text(g,"Чертёж открыт · «"+NorthArms.plan(v.number()).name()+"»",1405,y+46-b.scroll,2.08f,SEA,460,true);
        y=paragraph(g,v.intro(),y+(forgeLink()?77:48),INK,2.07f,render);
        if(render)b.text(g,"Условия первого ранга",1405,y+2-b.scroll,2.4f,0xff895222,460,true);
        y+=39;
        if(render){
            b.text(g,v.id()==143?"Вложить в алхимию":"Вложить в основные навыки",1177,y-b.scroll,2.02f,INK,325,false);
            int points=b.spent(true),gate=v.gate();
            b.text(g,points>=gate?gate+" ◆  ✓":points+" / "+gate,1580,y-b.scroll,2.15f,points>=gate?SEA:INK,118,true);
        }
        y+=32;
        var n=v.nodes()[0];
        for(var group:new int[][][]{n.req()[0],n.extra()}){
            if(group.length==0)continue;
            if(group==n.extra()){
                if(render)b.text(g,"Дополнительно для II ранга",1177,y-b.scroll,2f,INK,436,false);y+=31;
            }
            for(var condition:group){
                if(render){
                    int id=condition[0],rank=b.rank(id);
                    b.requirements.add(new Need(id,condition[1],y));
                    requirement(g,id,condition[1],rank,y-b.scroll,rank>=condition[1],rowStep);
                    if(rank<condition[1])b.text(g,"Открыть ›",1570,y+rowStep/2-10-b.scroll,2.05f,SEA,130,true);
                }
                y+=rowStep;
            }
        }
        return y;
    }
    void cover(GuiGraphics g,long now,int x,int y){
        var book=Chapters.owner(b.pick);
        b.paper(g,"paper");int h=228+b.heroSpace();
        b.viewY=106+h;b.viewEnd=823+b.extra();rowStep=52;
        var root=book.nodes()[0];
        int rows=root.req()[0].length+root.extra().length;
        int need=coverText(g,book,false)-b.viewEnd+5;
        if(need>0){
            rowStep=Math.max(40,52-(need+rows-1)/rows);
            h-=Math.clamp(need-(52-rowStep)*rows,0,45);
            b.viewY=106+h;
        }
        b.hero(g,b.pick,h,now);
        b.scrollLimit=Math.max(0,coverText(g,book,false)-b.viewEnd+5);b.scroll=Math.clamp(b.scroll,0,b.scrollLimit);
        var scale=b.scale();
        g.enableScissor(round(b.origin()+1161*scale),round(b.top()+b.viewY*scale),round(b.origin()+1651*scale),round(b.top()+b.viewEnd*scale));
        coverText(g,book,true);g.disableScissor();
        if(b.scrollLimit>0){
            int len=b.viewEnd-b.viewY,hh=len*len/(len+b.scrollLimit),pos=b.viewY+(len-hh)*b.scroll/b.scrollLimit;
            g.fill(1646,b.viewY,1650,b.viewEnd,0x44643625);g.fill(1646,pos,1650,pos+hh,0xbb864f24);
        }
        int extra=b.extra();g.fill(1171,extra+828,1640,extra+830,0xffac7642);
        g.fill(1167,extra+844,1466,extra+920,0xff82532a);g.fill(1170,extra+847,1463,extra+917,0xffffdb90);
        g.fill(1173,extra+850,1460,extra+914,y>=extra+844&&y<extra+920&&x>=1167&&x<1466?0xff216350:0xff19473f);
        b.text(g,"Открыть древо  ›",1319,extra+871,2.52f,0xffffeed2,251,true);
        dark(g,1479,extra+844,166,76);
        b.text(g,"Все ранги",1562,extra+861,1.96f,0xffffedc5,144,true);
        b.text(g,"◆ "+book.price(),1562,extra+885,2.34f,GOLD,109,true);
    }
}
