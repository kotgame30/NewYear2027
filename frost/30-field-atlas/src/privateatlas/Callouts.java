package privateatlas;

import java.util.ArrayList;
import java.util.List;
import static privateatlas.Stationery.*;

/** Keep the true survey position for picking, distance and course. Move only a badge that
 * would be hidden by the reader, a step, another badge or the binding. */
final class Callouts {
    private static final int[][] RAYS={{17,-17},{-17,-17},{17,17},{-17,17},{24,0},{-24,0},{0,-24},{0,24}};
    static class Dot {
        final int ax,ay;
        int x,y;
        Dot(int a,int b){x=ax=a;y=ay=b;}
        boolean moved(){return x!=ax||y!=ay;}
        double distance(double u,double v){
            double d=Math.hypot(u-x,v-y);
            return moved()?Math.min(d,Math.hypot(u-ax,v-ay)):d;
        }
    }
    static final class Spot extends Dot {
        final List<Folio.Pin> members=new ArrayList<>();
        Spot(int a,int b){super(a,b);}
    }
    private final List<Dot> fixed=new ArrayList<>();
    final List<Dot> way=new ArrayList<>();
    final List<Spot> spots=new ArrayList<>();
    Dot draft;
    private Chart chart;
    private boolean player;
    private int px,py;
    void clear(){fixed.clear();way.clear();spots.clear();draft=null;}
    // Group on the projected paper, never in the ledger. A selection keeps its own anchor.
    // Count only visible marks so a distant archive cannot hide a local group.
    boolean crowded;
    void group(FolioScreen ui,List<Folio.Pin> sorted){
        var c=ui.land;
        sorted.removeIf(p->!c.contains(c.sx(p.x()+.5),c.sy(p.z()+.5)));
        int count=sorted.size(),area=c.w*c.h;
        int radius=count<25||count*2500<area?17:count*1600<area?29:count*960<area?37:48;
        crowded=radius>17;
        for(var pin:sorted){
            int a=c.sx(pin.x()+.5),b=c.sy(pin.z()+.5);
            Spot best=null;int min=radius*radius;
            for(var pt:spots){
                int dx=a-pt.ax,dy=b-pt.ay,d=dx*dx+dy*dy;
                if(d>=min)continue;
                var first=pt.members.getFirst();
                if(d>=17*17&&(important(ui,first)||important(ui,pin)))continue;
                min=d;best=pt;
            }
            if(best==null){best=new Spot(a,b);spots.add(best);}
            best.members.add(pin);
        }
        // Centre dense stacks on a real member, but never move into the next stack.
        if(!crowded)return;
        for(int i=0;i<spots.size();i++){
            var orig=spots.get(i);
            if(orig.members.size()<2||important(ui,orig.members.getFirst()))continue;
            double x=0,y=0;
            for(var pin:orig.members){x+=pin.x();y+=pin.z();}
            x/=orig.members.size();y/=orig.members.size();
            int a=orig.ax,b=orig.ay;
            double best=Double.POSITIVE_INFINITY;
            for(var pin:orig.members){
                int u=c.sx(pin.x()+.5),v=c.sy(pin.z()+.5);
                double d=(pin.x()-x)*(pin.x()-x)+(pin.z()-y)*(pin.z()-y);
                if(d>=best||u<c.x+10||v<c.y+10||u>c.x+c.w-11||v>c.y+c.h-11)continue;
                boolean near=false;
                for(var s:spots)if(s!=orig&&(s.ax-u)*(s.ax-u)+(s.ay-v)*(s.ay-v)<radius*radius/2){near=true;break;}
                if(!near){best=d;a=u;b=v;}
            }
            if(a!=orig.ax||b!=orig.ay){
                var centered=new Spot(a,b);centered.members.addAll(orig.members);
                spots.set(i,centered);
            }
        }
    }
    private boolean important(FolioScreen ui,Folio.Pin pin){
        return pin.star()||pin.id().equals(ui.pinId)||!ui.proof&&pin.id().equals(ui.client.guide);
    }
    private void stackHints(FolioScreen ui,Spot s){
        // Point out the real locations on hover, with no permanent web of leader lines.
        for(var pin:s.members){
            int x=chart.sx(pin.x()+.5),y=chart.sy(pin.z()+.5);
            circle(ui.g,x,y,3,WHITE);circle(ui.g,x,y,2,TYPES[pin.kind()]);
        }
    }
    private boolean clear(int x,int y){
        var c=chart;
        if(x<c.x+10||y<c.y+10||x>c.x+c.w-11||y>c.y+c.h-11)return false;
        if(y<c.y+111&&x>=c.x+c.w-34||y<c.y+60&&x<=c.x+46&&c.w>=202)return false;
        if(player&&Math.abs(x-px)<23&&Math.abs(y-py)<23&&Math.hypot(x-px,y-py)<22)return false;
        for(var d:fixed){
            int dx=Math.abs(d.x-x),dy=Math.abs(d.y-y);
            if(dx<17&&dy<17&&dx*dx+dy*dy<17*17)return false;
        }
        return true;
    }
    private void layout(Dot dot){
        if(!chart.contains(dot.ax,dot.ay))return;
        if(!clear(dot.x,dot.y)){
            // Prefer a short, outward leader, especially at the player's feet.
            int best=Integer.MAX_VALUE;
            for(int r=1;r<=3;r++){
                for(var ray:RAYS){
                    int x=dot.ax+ray[0]*r,y=dot.ay+ray[1]*r;
                    if(!clear(x,y))continue;
                    int score=0;
                    if(player&&Math.abs(px-dot.ax)<22&&Math.abs(py-dot.ay)<22){
                        score=-((dot.ax-px)*ray[0]+(dot.ay-py)*ray[1]);
                    }
                    if(score<best){best=score;dot.x=x;dot.y=y;}
                }
                if(best!=Integer.MAX_VALUE)break;
            }
        }
        fixed.add(dot);
    }
    void place(FolioScreen ui,List<Folio.Stop> stops,boolean numbered,boolean writing){
        var c=chart=ui.land;
        var p=net.minecraft.client.Minecraft.getInstance().player;
        px=c.sx(p.getX());py=c.sy(p.getZ());
        player=!ui.proof&&!ui.client.away&&c.contains(px,py);
        if(player){
            int x=c.readableX(px,py),y=c.readableY(px,py);
            if(x!=px||y!=py)fixed.add(new Dot(px,py));
            px=x;py=y;ui.labels.add(new int[]{px-13,py-13,px+13,py+13});
        }
        if(writing){
            draft=new Dot(c.sx(ui.notes.pinX+.5),c.sy(ui.notes.pinZ+.5));
            layout(draft);
        }
        for(var s:stops){
            var v=new Dot(c.sx(s.x()+.5),c.sy(s.z()+.5));
            way.add(v);
            if(numbered)layout(v);
        }
        // Reserve marks which already fit. One displaced pin by the cover must not
        // push an entire line of other pins away from the places they represent.
        List<Spot> blocked=new ArrayList<>();
        for(var spot:spots){
            if(clear(spot.x,spot.y))fixed.add(spot);
            else blocked.add(spot);
        }
        for(var spot:blocked)layout(spot);
        for(var spot:spots)if(spot.members.size()>1&&spot.distance(ui.mx,ui.my)<10){
            stackHints(ui,spot);break;
        }
        for(var v:fixed){
            ui.labels.add(new int[]{v.x-10,v.y-10,v.x+10,v.y+10});
            if(!v.moved())continue;
            line(ui.g,v.ax,v.ay,v.x,v.y,3f,WHITE);
            line(ui.g,v.ax,v.ay,v.x,v.y,1f,DARK);
            circle(ui.g,v.ax,v.ay,2,WHITE);circle(ui.g,v.ax,v.ay,1,DARK);
        }
    }
    Spot nearest(double u,double v){
        Spot best=null;double dist=10;
        for(var spot:spots){
            double d=spot.distance(u,v);
            if(d<dist){dist=d;best=spot;}
        }
        return best;
    }
}
