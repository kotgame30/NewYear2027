package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import fw.market.client.MarketScreen.Part;

/** An open billfold. The left side is a single balance broken down by location.
 * A completed server operation is the only thing that starts a coin moving. */
final class CoinFold {
    static final int W=334,H=202;
    private static final ResourceLocation PAPER=MarketScreen.art("coin_fold"), FLAP=MarketScreen.art("coin_flap"),
        COIN=ResourceLocation.fromNamespaceAndPath("frostmarket","textures/item/lucky_coin.png");
    private static final int TAN=0xffffd386, VANILLA=0xffffefd2,SEA=0xff9de3c7, INK=0xff412a20,LOW=0xff6a3829,FIR=0xff185045;
    private final long opened=Util.getMillis();
    private final Font font=Minecraft.getInstance().font;
    private final int total,n,other,loose,held,limit,delta;
    private final String slot,note;
    String hover="";
    CoinFold(JsonObject form){
        total=form.get("total").getAsInt();n=form.get("n").getAsInt();limit=form.get("limit").getAsInt();
        other=form.get("other").getAsInt();loose=form.get("loose").getAsInt();held=form.get("held").getAsInt();
        slot=form.get("slot").getAsString();delta=form.get("delta").getAsInt();note=form.get("note").getAsString();
    }
    static boolean close(int x,int y){return x>=296&&x<315&&y>=15&&y<33;}
    private void draw(GuiGraphics g,String t,int x,int y,int c){g.drawString(font,t,x,y,c,false);}
    private void centre(GuiGraphics g,String t,int x,int y,int w,int h,int c,float aim){
        float k=Math.min(aim,(float)w/Math.max(1,font.width(t)));
        var pose=g.pose();pose.pushPose();
        pose.translate(x+Math.round((w-font.width(t)*k)/2),y+Math.round((h-8*k)/2),0);
        pose.scale(k,k,1);draw(g,t,0,0,c);pose.popPose();
    }
    private void row(GuiGraphics g,int y,String t,int count,int col){
        draw(g,t,18,y,col);String m=""+count;
        draw(g,m,120-font.width(m),y,col);
    }
    private void coin(GuiGraphics g,int x,int y,int size){
        g.blit(COIN,x,y,size,size,0f,0f,16,16,16,16);
    }
    void render(GuiGraphics g,int mx,int my,boolean pending){
        hover="";
        g.blit(PAPER,0,0,W,H,0f,0f,W,H,W,H);
        coin(g,18,24,29);
        draw(g,"Доступно",52,24,SEA);
        centre(g,""+total,48,36,68,19,VANILLA,2);
        if(mx>=12&&mx<125&&my>=16&&my<=60)hover="Для покупок · россыпь и все кошельки\nОплата сначала россыпью";
        row(g,75,"Россыпью",loose,VANILLA);
        row(g,90,"В руке",n,TAN);
        row(g,105,"В других",other,VANILLA);
        if(held>0){
            row(g,118,"В резерве",held,0xffffb095);
            if(mx>=15&&mx<=122&&my>=118&&my<=132)hover="В резерве. В доступные деньги не входит.";
        }
        draw(g,slot,163,20,LOW);
        String amount=n+" / "+limit;
        draw(g,amount,287-font.width(amount),20,INK);
        int start=163,w=149;
        g.fill(start-1,43,start+w+1,51,0xffa77346);g.fill(start,44,start+w,50,0xff593429);
        int filled=n>0?Math.max(1,n*w/limit):0;
        if(filled>0){g.fill(start,44,start+filled,50,FIR);g.fill(start,44,start+filled,45,0xff65b995);}
        for(int i=1;i<8;i++){int a=start+w*i/8;g.fill(a,44,a+1,50,0xffb88952);}
        if(mx>=160&&mx<=315&&my>=37&&my<=53)hover="Вместится ещё "+(limit-n)+" мон.";
        g.fill(296,15,315,33,close(mx,my)?0xff993927:0xff683428);centre(g,"×",296,15,19,18,TAN,1);
        String message=pending?"Пересчёт…":note.isEmpty()?"Кошелёк удачи":note;
        String course=note.isEmpty()&&!pending?BearingPanel.pocket(g,font,mx,my):null;
        if(course==null)centre(g,message,158,165,158,18,pending||note.isEmpty()?TAN:delta!=0?SEA:0xffffb59c,1);
        else if(!course.isEmpty())hover=course;
        if(note.length()>21&&mx>=156&&mx<320&&my>=164&&my<184)hover=note;
        float age=(Util.getMillis()-opened)/370f;
        if(n>0){
            int count=n>=128?5:n>=16?3:n>=2?2:1;
            for(int i=0;i<count;i++)coin(g,58+(i%2==0?1:-1)*((i+1)/2)*16,(i%3==0?136:134),22);
        }
        if(delta!=0&&age<1&&age>=0){
            float a=delta>0?age:1-age;
            coin(g,42+Math.round(27*a),127+Math.round(a*a*29),15);
        }
        g.blit(FLAP,0,0,W,H,0f,0f,W,H,W,H);
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled,int amount){
        if(p.x()<132){
            int x=p.x(),y=p.y(),w=p.w();
            int lift=hot?-2:0;
            g.fill(x+1,y+2,x+w,y+20,0xff291517);
            g.fill(x,y+lift,x+w-1,y+18,0xff482626);
            g.fill(x+1,y+lift,x+w-2,y+16,hot?0xfff0cc95:0xffbf844d);
            g.fill(x+2,y+1+lift,x+w-3,y+15,hot?0xffffe8b8:0xfff1cf94);
            for(int i=0;i<6;i++)g.fill(x+4+i*4,y+1+lift,x+6+i*4,y+3+lift,0xff99472e);
            Postmark.letter(g,x+5,y+4+lift,hot);
            centre(g,p.text(),x+23,y+lift+1,w-26,15,INK,1f);
            if(hot)hover=p.tip();
            return;
        }
        boolean main=p.kind().equals("primary"),line=p.kind().equals("button");
        String label=line?"Все · "+p.text().substring(p.text().lastIndexOf(' ')+1):p.text();
        if(main)label+=" · "+(amount>0?Integer.toString(amount):"…");
        boolean chosen=p.kind().equals("preset")&&p.max()==amount;
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        int fill=disabled?0xffcbaf85:main?(hot?0xff2a7564:0xff155648):hot?0xfffcd989:chosen?0xff965235:0xffedc287;
        int rim=disabled?0xffb4976d:main?0xff143d34:0xff8e5839;
        if(line){
            if(hot)g.fill(x,y,x+w,y+h,0xffdbac76);
            g.fill(x+8,y+h-2,x+w-8,y+h-1,hot?LOW:0xffc69260);
        }else{
            g.fill(x+1,y,x+w-1,y+h,rim);g.fill(x,y+1,x+w,y+h-1,rim);
            g.fill(x+1,y+1,x+w-1,y+h-2,fill);
            if(!disabled)g.fill(x+2,y+1,x+w-2,y+2,main?0xff76ad93:0xfff6e4ae);
            if(hot)g.fill(x+3,y+h-3,x+w-3,y+h-2,0xffffd05a);
        }
        centre(g,label,x+1,y,w-2,h,disabled?0xff70553c:main||chosen&&!hot?VANILLA:INK,1);
    }
}
