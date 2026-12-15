package northatlas;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
final class SkillPage{
    private static final int INK=0xff332016, DIM=0xff5e4129, BRASS=0xff734425, GOLD=0xffd0a356, PAPER=0xffedd5a5;
    private static final int[] DISPLAY={0,12,1,2,3,4,5,6,7,8,9,10,11,13,14,15};
    private static final ResourceLocation ART=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/skills_illustrations.png");
    private static final String[] HEX={"....#####....","..#########..",".###########.","#############","#############","#############","#############","#############",".###########.","..#########..","....#####...."};

    private int x,y,w,h,top,card,gap;
    private int scroll;
    private static final int COLUMNS=2, VISIBLE_ROWS=2, COLUMN_GAP=8;
    private static final int TOTAL_ROWS=(DISPLAY.length+COLUMNS-1)/COLUMNS;
    private int cardLeft(int col){return x+col*((w-15+COLUMN_GAP)/COLUMNS);}
    private int cardRight(int col){return col==COLUMNS-1?x+w-15:cardLeft(col+1)-COLUMN_GAP;}
    private int skillAt(double px,double py){
        if(card<=0)return -1;
        for(int row=0;row<VISIBLE_ROWS;row++){
            int b=top+row*(card+gap);
            for(int col=0;col<COLUMNS;col++){
                int index=(scroll+row)*COLUMNS+col;
                if(index<DISPLAY.length&&hit(px,py,cardLeft(col),b,cardRight(col),b+card))return DISPLAY[index];
            }
        }
        return -1;
    }
    void render(GuiGraphics g,Font f,int x0,int y0,int w0,int h0,int px,int py){
        x=x0;y=y0;w=w0;h=h0;top=y+29;gap=10;
        card=Math.min(104,(h-36-gap)/VISIBLE_ROWS);
        scroll=Math.clamp(scroll,0,TOTAL_ROWS-VISIBLE_ROWS);
        g.drawString(f,"Очки навыков: "+SkillPackets.points,x+3,y+8,DIM,false);
        if(card<30||w<100)return;
        int right=x+w-5, trackEnd=top+card*VISIBLE_ROWS+gap*(VISIBLE_ROWS-1);
        g.fill(right,top,right+2,trackEnd,0xffccb082);
        int rail=Math.max(12,(trackEnd-top)*VISIBLE_ROWS/TOTAL_ROWS);
        int offset=(trackEnd-top-rail)*scroll/Math.max(1,TOTAL_ROWS-VISIBLE_ROWS);
        g.fill(right-1,top+offset,right+3,top+offset+rail,0xffaa7f52);
        int hovered=skillAt(px,py), hoverY=0;
        for(int row=0;row<VISIBLE_ROWS;row++){
            int b=top+row*(card+gap);
            for(int col=0;col<COLUMNS;col++){
                int index=(scroll+row)*COLUMNS+col;
                if(index>=DISPLAY.length)continue;
                int id=DISPLAY[index],left=cardLeft(col),rightEdge=cardRight(col),cw=rightEdge-left;
                var def=Skill.ALL[id]; int rank=SkillPackets.levels[id]; boolean hover=id==hovered;
                frame(g,left,b,rightEdge,b+card,hover?0xffbe8642:BRASS,0xffd1ab70,PAPER);
                int icon=Math.max(10,Math.min(card-20,(int)(cw*.38f)));
                int ax=left+9, ay=b+(card-icon)/2;
                icon(g,id,ax,ay,icon);
                int divider=ax+icon+6;
                g.fill(divider,b+9,divider+1,b+card-9,0xffbe9865);
                int titleX=divider+7,titleWidth=Math.max(1,rightEdge-8-titleX);
                float titleScale=Math.min(1.35f,titleWidth/(float)Math.max(1,f.width(def.name())));
                int sealGap=4, cell=Math.max(4,Math.min(21,Math.min((titleWidth-2*sealGap)/3,card/3)));
                int titleY=b+(card-(int)(9*titleScale)-7-cell)/2;
                g.pose().pushPose();g.pose().translate(titleX,titleY,0);g.pose().scale(titleScale,titleScale,1);
                g.drawString(f,def.name(),0,0,INK,false);g.pose().popPose();
                int sealY=titleY+(int)Math.ceil(9*titleScale)+7;
                if(def.max()>1){
                    int start=titleX+cell/2,end=start+(def.max()-1)*(cell+sealGap),lineY=sealY+cell/2;
                    g.fill(start,lineY,end,lineY+3,0xff87603f);
                    g.fill(start,lineY,end,lineY+1,0xffcba36e);
                }
                for(int k=0;k<def.max();k++)seal(g,titleX+k*(cell+sealGap),sealY,cell,k<rank);
                if(hover)hoverY=b;
            }
        }
        if(hovered>=0)tooltip(g,f,hovered,hoverY,px);
    }
    private void tooltip(GuiGraphics g,Font f,int id,int rowY,int mx){
        int rank=SkillPackets.levels[id];var d=Skill.ALL[id];var lines=new ArrayList<String>();var colors=new ArrayList<Integer>();
        if(rank>0){
            String label=rank==d.max()?"Максимальный уровень: ":"Сейчас: ";
            lines.add(label+Skill.effect(id,rank));colors.add(0xfffff2d2);
        }
        if(rank<d.max()){
            int cost=rank+1;
            lines.add("Дальше: "+Skill.effect(id,rank+1));colors.add(0xfffff2d2);
            lines.add("Цена: "+cost+(cost==1?" очко":" очка")+(SkillPackets.points<cost?" · не хватает":""));
            colors.add(SkillPackets.points>=cost?0xffe0b166:0xffed9983);
        }
        int tw=Math.min(w-8,lines.stream().mapToInt(f::width).max().orElse(100)+24);
        var wrapped=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        var wrappedColors=new ArrayList<Integer>();
        for(int i=0;i<lines.size();i++)for(var line:f.split(Component.literal(lines.get(i)),tw-22)){
            wrapped.add(line);wrappedColors.add(colors.get(i));
        }
        int th=15+wrapped.size()*11;
        int tx=Math.clamp(mx-16,x+4,x+w-tw-4),ty=rowY+card+5;
        if(ty+th>y+h)ty=rowY-th-3;
        ty=Math.max(y+1,ty);
        g.pose().pushPose();g.pose().translate(0,0,350);
        frame(g,tx,ty,tx+tw,ty+th,0xff936137,0xffe0b166,0xff202437);
        for(int i=0;i<wrapped.size();i++)g.drawString(f,wrapped.get(i),tx+11,ty+8+i*11,wrappedColors.get(i),false);
        g.pose().popPose();
    }
    private void icon(GuiGraphics g,int id,int x,int y,int n){
        frame(g,x-2,y-2,x+n+2,y+n+2,0xff734425,0xff9f744b,0xff594741);
        int row=id/4, col=id%4;
        int u=col*1254/4+2, v=row*1254/4+2;
        int sw=(col+1)*1254/4-2-u, sh=(row+1)*1254/4-2-v;
        g.blit(ART,x,y,n,n,(float)u,(float)v,sw,sh,1254,1254);
    }
    boolean click(double a,double b,int button){
        if(button!=0)return false;
        int id=skillAt(a,b);
        if(id<0)return false;
        int rank=SkillPackets.levels[id];
        if(rank<Skill.ALL[id].max()&&SkillPackets.points>=rank+1){
            PacketDistributor.sendToServer(new SkillPackets.Buy(id,rank));
        }
        return true;
    }
    boolean scroll(double a,double b,double dy){
        if(dy==0||!hit(a,b,x,y,x+w,y+h))return false;
        scroll=Math.clamp(scroll+(dy>0?-1:1),0,TOTAL_ROWS-VISIBLE_ROWS);return true;
    }
    private static boolean hit(double x,double y,int a,int b,int c,int d){return x>=a&&x<c&&y>=b&&y<d;}
    private static void frame(GuiGraphics g,int x,int y,int r,int b,int outer,int rim,int fill){
        g.fill(x+5,y,r-5,b,outer);g.fill(x,y+5,r,b-5,outer);g.fill(x+2,y+2,r-2,b-2,outer);
        g.fill(x+4,y+4,r-4,b-4,rim);g.fill(x+4,y+6,r-4,b-5,fill);
    }
    private static void seal(GuiGraphics g,int x,int y,int size,boolean on){
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size/13f,size/11f,1);
        for(int row=0;row<HEX.length;row++)for(int col=0;col<HEX[row].length();col++)if(HEX[row].charAt(col)=='#'){
            boolean rim=row==0||row==10||col==0||col==12||HEX[row].charAt(col-1)=='.'||HEX[row].charAt(col+1)=='.';
            boolean inner=row==1||row==9||col==1||col==11||(row==2||row==8)&&(col==2||col==10);
            int c=rim?(on?0xff925b23:0xff926c47):inner?(on?0xffd1a153:0xffb68d5b):(on?0xff194a3d:0xffd7b680);
            if(on&&(Math.abs(row-5)+Math.abs(col-6)<=1||row==5&&Math.abs(col-6)<=3||col==6&&Math.abs(row-5)<=3))c=0xfff4d378;
            if(on&&row==5&&col==6)c=0xfffff2a0;
            g.fill(col,row,col+1,row+1,c);
        }
        g.pose().popPose();
    }
}
