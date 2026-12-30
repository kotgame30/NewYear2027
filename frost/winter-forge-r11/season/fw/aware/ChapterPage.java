package fw.aware;

import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import static fw.aware.SkillBook.*;

/** The two scales of the same native map. A closed volume never exposes a purchasable node. */
final class ChapterPage {
    private static final Layout[] seals=new Layout[Chapters.CAP];
    private static final Link[][] routes=new Link[Chapters.CAP][];
    private static final int GOLD=0xffffdc8c,INK=0xff412510,SEA=0xff175347;
    static final String[] TIERS={"Легендарные","Эпические","Редкие","Необычные"};
    static final int[] TONES={0xfffbc951,0xffddb4fc,0xff9eddfb,0xffb6ea9c};
    private final SkillBook b;
    private final int[] memory=new int[Chapters.CAP];
    boolean inside;
    boolean hunting,smith;
    int overview=-1;
    private final int[] parts=new int[Chapters.CAP];
    private final boolean[] held=new boolean[Chapters.CAP];
    private long checked=Long.MIN_VALUE;
    private final AtlasShelf page;
    ChapterPage(SkillBook b){this.b=b;page=new AtlasShelf(b,this);}
    boolean index(){return !inside&&!hunting&&!smith&&overview<0;}
    int mask(int root){return parts[root];}
    boolean held(int root){return held[root];}

    // Count physical copies in the local player's synced inventory, including the offhand.
    // These are hints. Only the server's book mask and rank packet grant access.
    void supplies(){
        var player=net.minecraft.client.Minecraft.getInstance().player;
        long tick=player==null?-1:player.tickCount;
        if(tick==checked)return;
        checked=tick;
        Arrays.fill(parts,0);Arrays.fill(held,false);
        if(player==null)return;
        var bag=player.getInventory();
        for(int i=0;i<bag.getContainerSize();i++){
            var stack=bag.getItem(i);
            if(stack.isEmpty())continue;
            if(stack.getItem() instanceof Bindings.Leaf f)parts[f.root]|=1<<(f.part-1);
            else{
                int root=Codex.volumeId(stack);
                if(root>0&&Chapters.root(root))held[root]=true;
            }
        }
        if(b.pick>=0&&b.pick<held.length){
            if(b.unknown(b.pick)){smith=false;overview=-1;}else hunting=false;
        }
    }
    int start(){
        supplies();
        int best=145,score=0;
        for(var v:Chapters.books){
            int id=v.id();
            if(known.contains(id))continue;
            int value=held[id]?4:Integer.bitCount(parts[id]);
            if(value>score){best=id;score=value;}
        }
        return best;
    }
    static int centerY(int y){
        return switch(y){case 242->261;case 404->435;case 564->609;case 724->783;default->y;};
    }
    void closePanel(){
        overview=-1;hunting=smith=false;b.scroll=b.scrollLimit=0;b.requirements.clear();
    }
    void toggle(boolean forge){
        boolean was=forge?smith:hunting;
        closePanel();
        if(!was){smith=forge;hunting=!forge;}
        b.hot=-1;b.transition=time();b.sound("click");
    }
    void skills(){
        boolean was=overview>=0;
        closePanel();
        if(!was&&forgeLink())overview=memory[b.pick]>0?memory[b.pick]:b.pick;
        b.hot=-1;b.transition=time();b.sound("click");
    }
    void returnIndex(){
        if(overview>=0)skills();else toggle(smith);
    }
    void focus(int node){
        if(!forgeLink()||node<0||Chapters.owner(node)!=Chapters.owner(b.pick))return;
        memory[b.pick]=node;
        enter(b.pick);
    }
    void forge(){
        if(!forgeLink())return;
        int n=Chapters.owner(b.pick).number();
        b.s.onClose();ForgeWire.Request.send(6,n,0);
    }
    boolean summaryClick(int x,int y){
        if(!index()&&x>=147&&x<373&&y>=92&&y<152){returnIndex();return true;}
        if(index()){
            int i=hit(x,y);
            if(i>=0){
                b.back=-1;b.history.clear();
                if(b.pick==i&&!b.unknown(i))enter(i);else b.select(i);
                return true;
            }
        }
        if(overview>=0){
            int node=page.treeHit(x,y);
            if(node>=0){focus(node);return true;}
            if(x>=155&&x<1100&&y>=739+b.extra()&&y<915+b.extra()){focus(overview);return true;}
        }
        int sy=y-b.extra();
        if(x>=1171&&x<1641&&sy>=838&&sy<919){
            if(!forgeLink())toggle(false);
            else if(x<1400)skills();
            else if(x>=1412)toggle(true);
        }else if(forgeLink()&&x>=1171&&x<1641&&sy>=712&&sy<824)forge();
        else if(smith&&x>=155&&x<1100&&sy>=830&&sy<=915)forge();
        return true;
    }
    boolean forgeLink(){return Chapters.owner(b.pick)!=null&&!b.unknown(b.pick);}
    boolean click(int x,int y){
        if(!inside)return summaryClick(x,y);
        if(forgeLink()&&x>=1173&&x<1349&&y>=114&&y<156){forge();return true;}
        if(x>=147&&x<372&&y>=92&&y<151||x>=1485&&x<1646&&y>=110&&y<157){shelf();return true;}
        if(y>=94&&y<152&&known.size()>1){
            if(x>=366&&x<423){cycle(-1);return true;}
            if(x>=877&&x<925){cycle(1);return true;}
        }
        return false;
    }
    void dark(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xffb5833d);g.fill(x+2,y+2,x+w-2,y+h-2,0xf51b263e);
    }
    void header(GuiGraphics g){
        if(!inside){page.heading(g);return;}
        dark(g,148,95,193,51);b.text(g,"‹  Все книги",243,110,2.4f,0xffffefc4,169,true);
        if(known.size()>1){
            b.text(g,"‹",393,110,3.8f,GOLD,27,true);b.text(g,"›",898,110,3.8f,GOLD,27,true);
        }
        b.text(g,Chapters.owner(b.pick).name(),641,109,3.55f,0xffffe8be,465,true);
    }
    static void install(){
        var x=all[38];
        all[38]=new Entry(38,"Осмотр обвесов",x.b(),x.school(),x.ix(),x.x(),x.y(),x.hint(),x.desc(),x.type(),x.cost(),x.stats(),x.gate(),x.extra(),x.req());
        for(var v:Chapters.books){
            seals[v.id()]=new Layout(v.id(),v.x(),centerY(v.y()),94,null,new Link[0],v.kind(),v.kind());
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
    void exit(){inside=false;closePanel();}
    void select(int id){
        closePanel();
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
        if(overview>=0)return page.treeHit(x,y);
        if(inside){
            for(var n:Chapters.owner(b.pick).nodes()){
                int dy=y-b.flow(n.y()),dx=Math.abs(x-n.x());
                if(dx<=n.size()/2&&Math.abs(dy)<=n.size()/2||
                    dx<=labelWidth(n)/2&&dy>=n.size()/2-3&&dy<n.size()/2+29)return n.id();
            }
        }else if(index())for(var v:Chapters.books)if(Math.abs(x-v.x())<=55&&Math.abs(y-b.flow(seals[v.id()].y()))<=57)return v.id();
        return -1;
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
        }else page.draw(g,t);
    }
    void cover(GuiGraphics g,long now,int x,int y){page.card(g,now,x,y);}
    void tooltip(GuiGraphics g,int id){page.tooltip(g,id);}
    void infoButton(GuiGraphics g){
        if(forgeLink()){
            dark(g,1173,114,176,42);
            b.text(g,"Чертёж  ›",1261,126,2.23f,GOLD,150,true);
        }
        dark(g,1498,114,141,42);b.text(g,"О книге",1568,126,2.13f,0xffffe8bc,124,true);
    }
    void requirement(GuiGraphics g,int id,int needed,int level,int y,boolean met){
        int hh=55,cy=y+hh/2;
        g.fill(1173,y,1639,y+hh,met?0x38298b66:0x26a46120);
        g.fill(1173,y+hh-1,1639,y+hh,0xffbb8750);
        icon(g,id,1202,cy,Math.min(43,hh-4));
        var title=all[id].name()+(needed>1?"  II":"");
        b.text(g,title,1233,cy-8,2.07f,met?SEA:INK,met?360:231,false);
        if(met)b.text(g,"✓",1615,cy-10,2.5f,SEA,30,true);
    }
}
