package northatlas;

import net.minecraft.client.gui.GuiGraphics;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class QuestDialog extends Screen {
    private final int npc,entity;
    private int x,y,w,h,quest=-1;
    private int chatX,chatY,chatR,chatEnd,historyOffset,maxHistoryOffset,lastCount,lastHeight;
    QuestDialog(int npc,int entity){super(Component.literal(QuestDef.npcName(npc)));this.npc=npc;this.entity=entity;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        w=Math.min(430,width-26);h=Math.min(232,height-18);x=(width-w)/2;y=(height-h)/2;
        if(quest<0)quest=preferred();
    }
    private int preferred(){
        int best=-1,priority=-1;
        for(int i=0;i<QuestDef.ALL.length;i++)if(QuestDef.ALL[i].npc()==npc){
            int s=QuestPackets.status(i),p=switch(s){case 2->4;case 0->3;case 1->2;case 4->1;default->0;};
            if(p>priority){best=i;priority=p;}
        }
        return best;
    }
    private int firstChoice(){for(int i=0;i<QuestDef.ALL.length;i++)if(QuestDef.ALL[i].npc()==npc)return i;return -1;}
    private int secondChoice(){int first=firstChoice();for(int i=first+1;i<QuestDef.ALL.length;i++)if(QuestDef.ALL[i].npc()==npc)return i;return -1;}
    private int[] choices(){return java.util.stream.IntStream.range(0,QuestDef.ALL.length).filter(i->QuestDef.ALL[i].npc()==npc).toArray();}
    private int contentX(){return x+Math.min(126,w/3);}
    private int footerSlots(){return npc==5?4:3;}
    private int each(){return Math.max(1,(x+w-11-contentX()-4*(footerSlots()-1))/footerSlots());}
    private boolean choosing(){
        return quest>=0&&npc==5&&QuestPackets.status(quest)==QuestPackets.ACTIVE&&
            (quest==QuestDef.SEAM||quest==QuestDef.HAUL&&QuestPackets.haulRoute()==0);
    }
    private int choiceY(){return Math.max(y+40+(secondChoice()>=0?25:0)+38,y+h-78)-24;}
    private int choiceWidth(){return Math.max(1,(x+w-11-contentX()-8)/3);}
    private static final String[] SEAMS={"Дно","Карман","Шов у лямки"};
    private static final String[] OUTINGS={"В шахту","Припасы","На удачу"};
    private void button(GuiGraphics g,String text,int a,int b,int r,int mx,int my,boolean enabled,boolean primary){
        boolean hover=enabled&&QuestPage.hit(mx,my,a,b,r,b+19);
        int face=!enabled?0xffb49b77:primary?(hover?0xff386a76:QuestPage.TEAL):(hover?0xffd9ba84:0xffcfb280);
        QuestPage.frame(g,a,b,r,b+19,QuestPage.BROWN,face);
        String s=font.plainSubstrByWidth(text,Math.max(1,r-a-8));
        g.drawString(font,s,(a+r-font.width(s))/2,b+6,!enabled?QuestPage.FADED:primary?0xffffefce:QuestPage.INK,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.fill(0,0,width,height,0x990c1020);
        QuestPage.frame(g,x,y,x+w,y+h,QuestPage.GOLD,QuestPage.PAPER);
        QuestPage.frame(g,x+3,y+3,x+w-3,y+31,QuestPage.GOLD,QuestPage.NAVY);
        QuestPage.corners(g,x+3,y+3,x+w-3,y+31);
        g.drawCenteredString(font,title,x+w/2,y+11,0xffffedc0);
        if(npc==5){
            var shop=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/sable_shop.png");
            g.blit(shop,x+12,y+7,20,20,0f,0f,1024,1024,1024,1024);
        }
        int a=contentX(),r=x+w-11,b=y+40,end=y+h-34,photoR=a-9,photoL=x+11;
        QuestPage.frame(g,photoL,b,photoR,end,QuestPage.BROWN,0xff43515b);
        QuestArt.portrait(g,npc,photoL+3,b+3,photoR-photoL-6,end-b-6);
        QuestPage.corners(g,photoL+2,b+2,photoR-2,end-2);
        int first=firstChoice(),second=secondChoice();
        if(second>=0){
            int[] ids=choices();
            for(int j=0;j<ids.length;j++){
                int l=a+(r-a)*j/ids.length,u=a+(r-a)*(j+1)/ids.length;
                int id=ids[j];String label=QuestDef.ALL[id].name();
                if(font.width(label)>u-l-8)label=font.plainSubstrByWidth(label,u-l-13)+"…";
                button(g,label,l+1,b,u-1,mx,my,true,quest==id);
            }
            b+=25;
        }
        if(quest>=0){
            var d=QuestDef.ALL[quest];int state=QuestPackets.status(quest);
            int rewardY=Math.max(b+37,end-44);
            QuestPage.frame(g,a,b,r,rewardY-4,QuestPage.BROWN,0xfff3e0ba);
            int historyBottom=choosing()?choiceY()-3:rewardY-4;
            if(historyBottom-b>12)renderHistory(g,a,b,r,historyBottom,d,state);
            if(choosing()){
                var options=quest==QuestDef.SEAM?SEAMS:OUTINGS;int cw=choiceWidth(),cy=choiceY();
                for(int i=0;i<3;i++){int left=a+i*(cw+4);button(g,options[i],left,cy,left+cw,mx,my,true,true);}
            }
            QuestPage.frame(g,a,rewardY,r,end,QuestPage.GOLD,QuestPage.TEAL);
            QuestPage.gem(g,a+7,rewardY+8);
            int lhs=a+22;
            g.drawString(font,font.plainSubstrByWidth(d.name(),Math.max(1,r-lhs-6)),lhs,rewardY+6,0xffffefce,false);
            String reward=switch(state){
                case 2->"Цель выполнена. Награда: "+d.reward();
                case 3->"Награда получена";
                case 4->quest==QuestDef.HAUL?"Сначала купи рюкзак":d.requires()>=0?"Сначала выполни «"+QuestDef.ALL[d.requires()].name()+"»":"Пока недоступно";
                case 1->"Прогресс: "+QuestPackets.progress(quest)+"/"+d.target()+" · "+d.reward();
                default->"Награда: "+d.reward();
            };
            QuestPage.fit(g,font,reward,lhs,rewardY+18,r-lhs-8,end-rewardY-22,0xffead9b5);
        }
        int sy=y+h-26,u=each(),state=quest<0?-1:QuestPackets.status(quest);
        button(g,state==2?"Сдать квест":state==3?"Выполнен":"Взять квест",a,sy,a+u,mx,my,state==0||state==2,true);
        button(g,QuestDef.serviceName(npc),a+u+4,sy,a+2*u+4,mx,my,true,false);
        if(npc==5)button(g,"Расширить",a+2*u+8,sy,a+3*u+8,mx,my,QuestPackets.status(QuestDef.HAUL)==QuestPackets.COMPLETE,false);
        button(g,"Уйти",a+(footerSlots()-1)*(u+4),sy,r,mx,my,true,false);
        // No Screen.render pass: its background blur would blur the quest UI we just drew.
    }
    private void renderHistory(GuiGraphics g,int a,int b,int r,int end,QuestDef selected,int state){
        chatX=a;chatY=b;chatR=r;chatEnd=end;
        int[] codes=QuestPackets.history(npc);
        var rows=new java.util.ArrayList<java.util.List<net.minecraft.util.FormattedCharSequence>>();
        int inner=Math.max(16,r-a-31),deep=0;
        if(codes.length==0){
            var row=font.split(Component.literal(selected.reply(state)),inner);
            rows.add(row);deep+=(row.size()*11+13);
        }else{
            for(int code:codes){
                String text=QuestDef.historyText(npc,code);
                if(text==null)continue;
                var row=font.split(Component.literal(text),inner);
                rows.add(row);deep+=(row.size()*11+13);
            }
        }
        if(historyOffset>0&&codes.length>lastCount)historyOffset+=Math.max(0,deep-lastHeight);
        lastCount=codes.length;lastHeight=deep;
        int visible=Math.max(1,end-b-13);
        maxHistoryOffset=Math.max(0,deep-visible);
        historyOffset=Math.clamp(historyOffset,0,maxHistoryOffset);
        int y=b+6-maxHistoryOffset+historyOffset;
        g.enableScissor(a+4,b+4,r-6,end-4);
        try {
            for(var lines:rows){
                int height=lines.size()*11+9;
                if(y+height>=b&&y<end){
                    QuestPage.frame(g,a+7,y,r-12,y+height,0xffb89564,0xfff4e4c6);
                    for(int i=0;i<lines.size();i++)g.drawString(font,lines.get(i),a+14,y+5+i*11,QuestPage.INK,false);
                }
                y+=height+4;
            }
        } finally {g.disableScissor();}
        if(maxHistoryOffset>0&&end-b>20){
            int height=end-b-12,thumb=Math.max(7,height*visible/Math.max(1,deep));
            int railY=b+6+(height-thumb)*(maxHistoryOffset-historyOffset)/maxHistoryOffset;
            g.fill(r-8,b+6,r-6,end-6,0xffd5bb8c);
            g.fill(r-8,railY,r-6,railY+thumb,QuestPage.BROWN);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(dy!=0&&QuestPage.hit(x,y,chatX,chatY,chatR,chatEnd)){
            historyOffset=Math.clamp(historyOffset+(dy>0?26:-26),0,maxHistoryOffset);
            return true;
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return super.mouseClicked(mx,my,button);
        int a=contentX(),r=x+w-11,b=y+40,mid=(a+r)/2,second=secondChoice();
        if(second>=0&&QuestPage.hit(mx,my,a,b,r,b+19)){
            int[] ids=choices();quest=ids[Math.clamp((int)((mx-a)*ids.length/(r-a)),0,ids.length-1)];
            QuestPackets.choose(npc,entity,quest,3);
            return true;
        }
        if(choosing()){
            int cy=choiceY(),cw=choiceWidth();
            for(int i=0;i<3;i++){int left=a+i*(cw+4);
                if(QuestPage.hit(mx,my,left,cy,left+cw,cy+19)){
                    QuestPackets.choose(npc,entity,i+1,quest==QuestDef.SEAM?6:7);
                    return true;
                }
            }
        }
        int sy=y+h-26,u=each();
        if(QuestPage.hit(mx,my,a,sy,a+u,sy+19)&&quest>=0){
            int s=QuestPackets.status(quest);
            if(s==0||s==2)QuestPackets.choose(npc,entity,quest,s==0?0:1);
            return true;
        }
        if(QuestPage.hit(mx,my,a+u+4,sy,a+2*u+4,sy+19)){if(npc>=1&&npc<=3)QuestPackets.choose(npc,entity,-1,4);else {onClose();QuestPackets.choose(npc,entity,-1,2);}return true;}
        if(npc==5&&QuestPage.hit(mx,my,a+2*u+8,sy,a+3*u+8,sy+19)){
            if(QuestPackets.status(QuestDef.HAUL)==QuestPackets.COMPLETE){onClose();QuestPackets.choose(npc,entity,-1,5);}
            return true;
        }
        if(QuestPage.hit(mx,my,a+(footerSlots()-1)*(u+4),sy,r,sy+19)){onClose();return true;}
        return super.mouseClicked(mx,my,button);
    }
}
