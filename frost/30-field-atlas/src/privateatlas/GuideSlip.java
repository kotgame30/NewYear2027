package privateatlas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static privateatlas.Stationery.*;

/** A margin note on an actively held guide. No text is sent through the hotbar or global chat. */
final class GuideSlip {
    static void render(GuiGraphics g){
        var mc=Minecraft.getInstance();var v=FolioClient.current;
        if(v==null||mc.player==null||mc.screen!=null||mc.options.hideGui||!mc.options.getCameraType().isFirstPerson()
            ||!FolioClient.held()||!v.present()||v.following()==null&&!v.advising())return;
        var trail=v.following();
        boolean memo=v.advising();
        String caption=memo?v.advice.caption():GuideInk.hint(v);
        int limit=Math.min(v.sheet?178:216,g.guiWidth()/2-7);
        int width=memo?limit:Math.min(limit,Math.max(152,mc.font.width(caption)+29));
        if(width<78||caption.isBlank())return;
        var rows=mc.font.split(Component.literal(caption),width-25);
        int lines=Math.min(3,rows.size()),h=lines*10+8;
        boolean left=v.slot==40;
        int x=left?7:g.guiWidth()-width-7,y=g.guiHeight()-h-55;
        if(v.sheet&&trail!=null)map(g,v,x,y-66,width,62);
        g.fill(x+2,y+2,x+width+2,y+h+2,0x6037231b);
        g.fill(x,y,x+width,y+h,0xf4ead1a0);
        g.fill(x+1,y+1,x+width-1,y+h-1,0xfbf1dfb8);
        g.fill(x+2,y+1,x+4,y+h-1,memo?RED:TEAL);
        int a=x+12,b=y+h/2;
        if(memo)icon(g,Trail.ICONS[v.advice.type()],a-4,b-4,RED);
        else{
            var point=trail.point(v.step);
            double dx=point.getX()+.5-mc.player.getX(),dz=point.getZ()+.5-mc.player.getZ();
            double theta=Math.atan2(dz,dx)-Math.toRadians(mc.player.getYRot())-Math.PI/2;
            if(Math.hypot(dx,dz)<.75&&point.getY()!=mc.player.getBlockY())theta=point.getY()>mc.player.getBlockY()?0:Math.PI;
            arrow(g,a,b,theta,.67f,DARK,RED);
        }
        for(int i=0;i<lines;i++)g.drawString(mc.font,rows.get(i),x+21,y+5+10*i,memo?RED:INK,false);
    }
    private static void map(GuiGraphics g,FolioClient v,int x,int y,int w,int h){
        var p=Minecraft.getInstance().player;var trail=v.following();
        g.fill(x,y,x+w,y+h,0xdd443424);g.fill(x+1,y+1,x+w-1,y+h-1,0xefd9bf8a);
        g.fill(x+3,y+3,x+w-3,y+h-3,0xf9f1dfba);
        for(int sign:new int[]{-1,1})for(int flip:new int[]{-1,1}){
            int a=sign<0?x+2:x+w-3,b=flip<0?y+2:y+h-3;
            g.fill(Math.min(a,a-sign*10),b,Math.max(a,a-sign*10)+1,b+1,0xff875837);
            g.fill(a,Math.min(b,b-flip*8),a+1,Math.max(b,b-flip*8)+1,0xff875837);
            circle(g,a,b,1,GOLD);
        }
        g.enableScissor(x+3,y+3,x+w-3,y+h-3);
        int u=x+w/2,t=y+h/2;
        for(int j=Math.max(1,v.step-26);j<=Math.min(trail.last(),v.step+26);j++){
            var a=trail.point(j-1);var b=trail.point(j);var s=trail.steps.get(j);
            if(s.edge()==Trail.BREAK||Math.abs(a.getY()-p.getBlockY())>3||Math.abs(b.getY()-p.getBlockY())>3)continue;
            int ax=u+(int)Math.round((a.getX()+.5-p.getX())*5),ay=t+(int)Math.round((a.getZ()+.5-p.getZ())*5);
            int bx=u+(int)Math.round((b.getX()+.5-p.getX())*5),by=t+(int)Math.round((b.getZ()+.5-p.getZ())*5);
            if(Math.abs(bx-u)>w||Math.abs(by-t)>h)continue;
            int ink=(v.heading()>0?j<v.step:j>v.step+1)?0xffa89673:s.uncertain()?0xffbe5d2d:TEAL;
            line(g,ax,ay,bx,by,2,ink);
            if(trail.signs.containsKey(j))circle(g,bx,by,3,RED);
        }
        var next=trail.point(v.step);
        double dx=(next.getX()+.5-p.getX())*5,dz=(next.getZ()+.5-p.getZ())*5;
        double k=Math.min(1,Math.min((w/2-10)/Math.max(1,Math.abs(dx)),(h/2-9)/Math.max(1,Math.abs(dz))));
        int a=u+(int)(k*dx),b=t+(int)(k*dz);
        if(k<1)arrow(g,a,b,Math.atan2(dz,dx)+Math.PI/2,.64f,RED,GOLD);
        else{circle(g,a,b,4,RED);circle(g,a,b,2,GOLD);}
        arrow(g,u,t,Math.toRadians(p.getYRot())+Math.PI,.83f,DARK,WHITE);
        text(g,Minecraft.getInstance().font,"С",x+6,y+6,RED);
        g.disableScissor();
    }
}
