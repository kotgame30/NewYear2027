package frostbases.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import frostbases.ShotVisual;
import frostbases.ShotVisual.End;
import frostbases.ShotVisual.Form;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Hand-built solids, filaments and swept ribbons. Local +Z points down
 * the bore. Nothing here queries entities, simulates a hit or sends data. */
final class ShotMesh {
    private static final double TURN=2*Math.PI;
    private static final int IVORY=0xfff3cf,ICE=0x9beaff,WHITE=0xf2ffff,BLUE=0x4398ff,
        CYAN=0x39e6f4,RED=0xff391b,GOLD=0xffaa2b,HOT=0xff761c,STEEL=0x5b7183;
    private final VertexConsumer out;
    private final boolean light,tint;
    private Matrix4f frame;
    private double age,len,time;
    private int accent,trim,lane,detail;
    private End end;
    ShotMesh(VertexConsumer out,int pass){this.out=out;light=pass!=0;tint=pass==1;}
    void draw(Matrix4f model,Vec3 eye,double now,ShotVisual s,double length,double age,boolean head,int detail){
        var p=s.at();var axis=s.delta();
        frame=model;
        this.detail=detail;this.age=age;len=length;time=now;
        lane=s.lane();end=s.end();
        accent=switch(s.series()){
            case STANDARD->0xf55930;
            case DESPICABLE->0xffce29;
            case PHINEAS->0x9aff71;
        };
        trim=switch(s.series()){
            case STANDARD->0x364956;
            case DESPICABLE->0x2764b2;
            case PHINEAS->0x9e48e2;
        };
        if(tint){edge(s.form());return;}
        switch(s.form()){
            case DART,PAIR,ICE->flight(s.form(),head,eye.distanceToSqr(p.add(axis.scale(Math.min(1,age)))));
            case SIGHT->sight();
            case RAIL->rail();
            case MUZZLE->flash();
            case BLANK->blank();
            case LATCH,CAUTION->lock(s.form()==Form.CAUTION);
            case VENT->steam(0,age);
            case FLAME->flame();
            case GALE->wind();
        }
    }
    private static double sat(double x){return Math.clamp(x,0.,1.);}
    private static int a(int rgb,double opacity){return (int)(sat(opacity)*255)<<24 | rgb&0xffffff;}
    private static int shade(int rgb,double amount){
        return Math.min(255,(int)((rgb>>16&255)*amount))<<16 |
            Math.min(255,(int)((rgb>>8&255)*amount))<<8 | Math.min(255,(int)((rgb&255)*amount));
    }
    private void v(double x,double y,double z,int color){
        out.addVertex(frame,(float)x,(float)y,(float)z).setColor(color);
    }
    // A hollow taper. A radius of zero closes either cap. Solid sides are
    // shaded individually so the rotating facets stay legible head-on.
    private void turn(double z0,double z1,double r0,double r1,int c0,int c1,int sides,double spin){
        double x=Math.cos(spin),y=Math.sin(spin);
        double co=Math.cos(TURN/sides),si=Math.sin(TURN/sides);
        for(int i=0;i<sides;i++){
            double u=x*co-y*si,w=x*si+y*co;
            int first=c0,last=c1;
            if(!light){
                double k=.80+.18*(y+w)-.10*(x+u);
                first=a(shade(c0,k),1);last=a(shade(c1,k),1);
            }
            v(x*r0,y*r0,z0,first);v(u*r0,w*r0,z0,first);
            v(u*r1,w*r1,z1,last);v(x*r1,y*r1,z1,last);
            x=u;y=w;
        }
    }
    private void metal(double z0,double z1,double r0,double r1,int rgb,double spin){
        turn(z0,z1,r0,r1,rgb,rgb,8,spin);
    }
    private void tube(double z0,double z1,double r0,double r1,int c0,int c1){
        if(z1<=z0 || (c0>>>24)==0 && (c1>>>24)==0)return;
        turn(z0,z1,r0,r1,c0,c1,detail>0?6:4,0);
    }
    private void collar(double z,double radius,double width,int rgb,double alpha,double spin){
        if(alpha<=.005 || radius<=0)return;
        turn(z,z,Math.max(0,radius-width),radius,a(rgb,alpha),a(rgb,alpha*.24),8,spin);
    }
    // Two crossing planes form a thin luminous filament with a bright
    // centre at every viewing angle, even along the barrel.
    private void streak(double x,double y,double z,double X,double Y,double Z,double w,double W,int c,int C){
        v(x-w,y,z,c);v(x+w,y,z,c);v(X+W,Y,Z,C);v(X-W,Y,Z,C);
        v(x,y-w,z,c);v(x,y+w,z,c);v(X,Y+W,Z,C);v(X,Y-W,Z,C);
        if(Math.abs(Z-z)<.08){
            v(x,y,z-w,c);v(x,y,z+w,c);v(X,Y,Z+W,C);v(X,Y,Z-W,C);
        }
    }
    private void helix(double start,double stop,double radius,double pitch,double angle,double width,int col,double alpha){
        if(alpha<.005 || stop<=start)return;
        int n=Math.clamp((int)Math.ceil((stop-start)*Math.abs(pitch)*1.32),3,86);
        double x=radius*Math.cos(angle),y=radius*Math.sin(angle),z=start;
        for(int i=1;i<=n;i++){
            double q=i/(double)n,Z=start+(stop-start)*q,t=angle+(Z-start)*pitch;
            double X=radius*Math.cos(t),Y=radius*Math.sin(t);
            streak(x,y,z,X,Y,Z,width,width,a(col,alpha*(.28+.72*q)),a(col,alpha));
            x=X;y=Y;z=Z;
        }
    }
    private void flight(Form form,boolean head,double eyeDistance){
        boolean cold=form==Form.ICE,small=form==Form.PAIR;
        double front=len*sat(age),spin=time*(cold?.43:small?lane*1.17:.96);
        double size=(small?.78:1)*sat(Math.sqrt(eyeDistance)*2.7)*sat((end==End.AIR?2.45:1.37)-age+.5);
        if(!light){
            if(!head || size<.06 || len<.01 || age>1.18 && end!=End.AIR)return;
            if(cold){
                // Packed ice with a blue equator, ridged white crown and
                // a second set of facets rather than a spinning item icon.
                metal(front-.29*size,front-.22*size,0,.117*size,0x6799bd,spin);
                metal(front-.22*size,front-.157*size,.117*size,.141*size,0xc0e5f6,spin);
                metal(front-.157*size,front-.101*size,.141*size,.145*size,0x8ddbf1,spin);
                metal(front-.101*size,front-.045*size,.145*size,.109*size,WHITE,spin);
                metal(front-.045*size,front,.109*size,0,0xe3fbff,spin);
                return;
            }
            // Turned brass, steel jacket, two driving bands and a painted
            // cap. The paired barrels carry opposite-handed stabilisers.
            double q=size;
            metal(front-.5*q,front-.47*q,0,.077*q,0xffcf70,spin);
            metal(front-.47*q,front-.41*q,.077*q,.089*q,trim,spin);
            metal(front-.41*q,front-.41*q,.089*q,.096*q,0xffcc66,spin);
        metal(front-.41*q,front-.37*q,.096*q,.096*q,0xffcc66,spin);
        metal(front-.37*q,front-.37*q,.096*q,.089*q,0xc58237,spin);
            metal(front-.37*q,front-.232*q,.089*q,.089*q,STEEL,spin);
            metal(front-.232*q,front-.232*q,.089*q,.092*q,GOLD,spin);
        metal(front-.232*q,front-.201*q,.092*q,.092*q,0xf7a644,spin);
        metal(front-.201*q,front-.201*q,.092*q,.089*q,0xf6c244,spin);
            metal(front-.201*q,front-.132*q,.089*q,.073*q,trim,spin);
            metal(front-.132*q,front-.05*q,.073*q,.04*q,accent,spin);
            metal(front-.05*q,front,.04*q,0,IVORY,spin);
            for(int i=0;i<4;i++){
                double t=spin+i*TURN/4,x=Math.cos(t)*q,y=Math.sin(t)*q;
                int edge=a(i%2==0?accent:0xe9ebea,1);
                v(.081*x,.081*y,front-.22*q,edge);
                v(.146*x,.146*y,front-.41*q,a(trim,1));
                v(.15*x-.019*y,.15*y+.019*x,front-.488*q,edge);
                v(.08*x-.026*y,.08*y+.026*x,front-.43*q,a(STEEL,1));
            }
            return;
        }
        int tail=cold?BLUE:small?(lane<0?HOT:GOLD):0xff6224;
        int core=cold?ICE:IVORY;
        double fade=sat((2.55-age)*.55),rear=len*sat((age-1.1)*.86);
        if(front>rear){
            tube(rear,front,.011,.029,a(tail,.18*fade),a(core,.72*fade));
            tube(rear,front,.024,.094,a(tail,0),a(tail,.24*fade));
            if(cold && detail>0)helix(rear,front,.082,6,spin,.016,ICE,.74*fade);
        }
        if(head && age<1.22 && size>.04){
            double at=front-(cold?.15:.31)*size;
            collar(at,(cold?.178:.138)*size,.08*size,tail,.95,spin);
            collar(front+.001,.053*size,.055*size,core,.85,spin);
            tube(at-.38*size,at,.01,.095*size,a(tail,0),a(tail,.53));
            if(cold && detail>0)for(int i=0;i<5;i++){
                double t=i*TURN/5+spin;
                streak(0,0,at,.24*Math.cos(t),.24*Math.sin(t),at-.23,.019,.006,a(ICE,.75),a(WHITE,0));
            }
        }
        if(age>=.93 && end!=End.AIR)impact(age-.93,cold,false);
    }
    private void edge(Form form){
        if(len<=.025)return;
        switch(form){
            case SIGHT->{
                double k=sat(3.65-age);
                for(double z=.23;z<len;z+=.88){
                    double endZ=Math.min(len,z+.255);
                    tube(z,endZ,.017,.024,a(0x61161e,.36*k),a(0xd11318,.72*k));
                }
                if(len>.18 && end!=End.FADE)collar(len-.035,.13+.025*Math.sin(time*.7),.053,0xad111b,k,time*.17);
            }
            case RAIL->{
                double flash=sat(1.38-.46*age),glow=sat(1-age/8.7);
                tube(0,len,.058+.097*flash,.049+.087*flash,a(0x124ab5,.48*glow),a(0x37359a,.58*glow));
                if(detail>0)helix(0,len,.074+.16*(1-glow),3.8,age*.82+Math.PI,.031,0x3530a1,.75*glow);
            }
            case FLAME->tongues();
            case GALE->current();
            default->{}
        }
    }
    // A curled jet is built from offset polygon rings, not camera-facing
    // sheets. The tip fades back toward the real axis at a clipped end.
    private void lobe(double x,double y,double z,double X,double Y,double Z,double r,double R,int c,int C,double roll){
        if(Z<=z)return;
        double u=Math.cos(roll),v=Math.sin(roll);
        for(int i=0;i<6;i++){
            double U=u*.5-v*.8660254,V=v*.5+u*.8660254;
            v(x+u*r,y+v*r,z,c);v(x+U*r,y+V*r,z,c);
            v(X+U*R,Y+V*R,Z,C);v(X+u*R,Y+v*R,Z,C);
            u=U;v=V;
        }
    }
    private void tongues(){
        boolean core=lane==0;
        double k=sat((4.1-age)/1.7);
        if(k<=0)return;
        int n=Math.max(3,(int)Math.ceil(len*(detail>0?2.54:1.55)));
        double spin=time*.59+lane*1.71;
        double x=0,y=0,z=0,r=core?.057:.018;
        int c=a(core?0x1759bc:0xc9260c,core?.5*k:0);
        for(int i=1;i<=n;i++){
            double q=i/(double)n,Z=len*q,t=Z*2.7-spin;
            double pulse=.67+.22*Math.sin(t)+.14*Math.sin(t*1.76);
            double swell=(core?.118:.078)+q*(core?.31:.24);
            double X=swell*.32*Math.cos(t*1.21),Y=swell*.4*Math.sin(t)+.085*q;
            double R=swell*pulse*(.5+.5*sat((1-q)*7));
            int C=a(q<.18?0xed7118:q<.62?0xde380b:0xae2314,k*(core?.61:.47)*(.6+.4*pulse)*sat((1-q)*5));
            lobe(x,y,z,X,Y,Z,r,R,c,C,spin*.25);
            x=X;y=Y;z=Z;r=R;c=C;
        }
        if(detail==0)return;
        // Detached rolling tongues. Each follows the same moving wave as
        // the stream, breaking the straight outline at its cool orange rim.
        int count=core?8:5;
        for(int i=0;i<count;i++){
            double u=(i/(double)count+time*.083+lane*.148+1)%1;
            double a=lane*1.3+i*2.4+u*3.1;
            double Z=len*u,start=Math.max(0,Z-.71),stop=Math.min(len,Z+.48);
            double heat=k*sat((u-.04)*6)*sat((1-u)*5);
            if(heat<.02)continue;
            double radius=(core?.094:.063)+u*(core?.18:.125);
            double X=Math.cos(a)*radius*1.18,Y=(Math.sin(a)+.32)*radius*1.15;
            int hot=a(0xff9d19,.58*heat),warm=a(0xec4806,.74*heat);
            lobe(.19*X,.19*Y,start,X,Y,Z,.01,radius*.92,hot,warm,a);
            lobe(X,Y,Z,X*1.63+radius*.24,Y*1.51+radius*.48,stop,
                radius*.92,.003,warm,a(0x9c1404,0),a);
        }
    }
    private void current(){
        // Off-axis pressure curls spread across the fan and roll over in
        // the last third. Keep the centre line free for the pressure rings.
        if(Math.abs(lane)%2!=0 || detail==0 && lane!=0)return;
        double fade=sat(1-age/7);
        int count=lane==0?3:2;
        for(int i=0;i<count;i++){
            double spin=lane*1.1+i*TURN/count+time*.14;
            double front=(i/(double)count+age*.136+Math.abs(lane)*.073)%1;
            double stop=len*front,start=Math.max(0,stop-2.24);
            if(stop-start<.07)continue;
            double x=0,y=0,z=start,w=0;
            int c=a(0x3d7fc2,0);
            for(int j=1;j<=9;j++){
                double q=j/9.,Z=start+(stop-start)*q,t=spin+q*(2.18+3.43*q);
                double r=(.092+.18*front)*(.32+.68*q);
                double X=Math.cos(t)*r,Y=Math.sin(t)*r;
                double W=.037*Math.sin(q*Math.PI)*(.88+front*.72);
                int C=a(q<.55?0x3479a5:0x82cffb,fade*.56*Math.sin(q*Math.PI));
                streak(x,y,z,X,Y,Z,w,W,c,C);
                x=X;y=Y;z=Z;w=W;c=C;
            }
        }
    }
    private void sight(){
        double fading=sat(3.65-age);
        double run=Math.min(.23,len);
        for(double z=run;z<len;z+=.88){
            tube(z,Math.min(z+.255,len),.012,.013,a(RED,.18*fading),a(0xff5940,.74*fading));
        }
        // End stops at the last visible sample. No target overlay.
        if(len>.18 && end!=End.FADE)collar(len-.035,.115+.025*Math.sin(time*.7),.032,RED,fading,time*.17);
    }
    private void rail(){
        double flash=sat(1.38-.46*age),glow=sat(1-age/8.7);
        if(len>.005){
            tube(0,len,.026+.032*flash,.021+.029*flash,a(WHITE,flash),a(WHITE,flash));
            tube(0,len,.056+.119*flash,.047+.107*flash,a(0x397dff,.3*glow),a(CYAN,.26*glow));
            tube(0,len,.016,.019,a(ICE,.79*glow),a(WHITE,.88*glow));
            if(detail>0){
                double radius=.074+.16*(1-glow);
                helix(0,len,radius,3.8,age*.82,.017,CYAN,.61*glow);
                helix(0,len,radius,3.8,age*.82+Math.PI,.014,0x8976fc,.66*glow);
                for(double z=.62;z<len;z+=1.95){
                    double local=age-z*.066;
                    if(local<0)continue;
                    double radiusAt=.123+local*.056;
                    collar(z,radiusAt,.047,ICE,sat(1-local/5.5),z+age*.13);
                    if(z+.092<len)collar(z+.092,radiusAt*.8,.023,BLUE,sat(1-local/5.),z+age*.13);
                }
            }
        }
        if(end!=End.AIR && end!=End.FADE)impact(age,false,true);
    }
    private void impact(double t,boolean cold,boolean rail){
        boolean shield=end==End.GUARD;
        if(t<0 || t>=8 || end==End.FADE)return;
        int color=shield?0x74ffec:cold?ICE:rail?CYAN:end==End.STOP?GOLD:HOT;
        double fade=sat(1-t/7.6),flash=sat(1-t/2.5);
        double z=len-.014;
        collar(z,(shield?.24:.12)+(rail?.20:.13)*t,.05+flash*.075,color,flash,t*.31);
        if(shield){
            collar(z-.044,.19+t*.1,.057,WHITE,sat(1-t/4.5),-t*.17);
            collar(z-.1,.28+t*.083,.028,BLUE,fade,t*.28);
        }
        tube(z-.185*flash,z-.005,.018,.17*flash,a(color,0),a(WHITE,.84*flash));
        int count=(shield || rail?7:4)+detail*4;
        for(int i=0;i<count;i++){
            double angle=i*2.39996+.15*lane;
            double vx=Math.cos(angle),vy=Math.sin(angle);
            double f=.48+.51*Math.abs(Math.sin(i*12.67+1)),age0=Math.max(0,t-.65);
            double speed=(cold?.115:rail?.205:.145)*f;
            double r0=.025+age0*speed,r=.075+t*speed;
            double back=(shield?.21:.055)*(.35+f);
            streak(r0*vx,r0*vy-.012*age0*age0,z-back*age0,
                r*vx,r*vy-.012*t*t,z-back*(t+.14),
                (cold?.048:.017)*fade,.006,a(color,.16*fade),a(i%3==0?WHITE:color,fade));
        }
    }
    private void lock(boolean personal){
        double t=age/(personal?5:3.65),fade=sat(1-t);
        int color=personal?(lane==1?0xff4720:GOLD):lane==3?CYAN:GOLD;
        double r=personal?.112+.095*fade:.109+.086*fade;
        for(int i=0;i<4;i++){
            double a=TURN*i/4+(personal?.7854:time*.26);
            double x=Math.cos(a)*r,y=Math.sin(a)*r;
            streak(x,y,0,x*1.22-y*.17,y*1.22+x*.17,.01,.009,.006,a(color,fade),a(color,fade*.33));
            streak(x,y,0,x*1.22+y*.17,y*1.22-x*.17,.01,.009,.006,a(color,fade),a(color,fade*.33));
        }
        if(!personal)collar(.054,r,.043,color,fade,time*.225);
    }
    private void flash(){
        boolean ice=lane==3,rail=lane==2;
        double k=sat(1-age/3.3),r=(lane==0?.23:rail?.34:.17)*k;
        int color=ice?ICE:rail?CYAN:HOT;
        if(r>.001){
            tube(-.035,.13,.06,r*.71,a(color,.74*k),a(WHITE,.98*k));
            tube(.13,.135+(rail?.67:.43)*k,r*.71,.006,a(ice?WHITE:IVORY,.83*k),a(color,0));
            collar(.094,.112+.134*age,.102,color,.97*k,time*.34);
            int n=rail?8:6;
            for(int i=0;i<n;i++){
                double w=i*TURN/n+lane*.64;
                double reach=r*(i%2==0?1.57:1.04);
                streak(0,0,.088,Math.cos(w)*reach,Math.sin(w)*reach,.12+.17*(i%2),.067*k,.001,
                    a(WHITE,k),a(color,.07*k));
            }
        }
        if(detail>0 && !ice && !rail){
            // Two short side vents clear of the line of fire.
            for(int i=-1;i<=1;i+=2){
                double d=.11+age*.089;
                streak(d*.6*i,d*.2,.04,d*i,d*.39,.065,.028,.012,a(GOLD,0),a(accent,.68*sat(1-age/5)));
            }
        }
    }
    private void blank(){
        // No streak and no impact at a distance for a training blank.
        double k=sat(1-age/8.7),d=Math.min(.28,.04+age*.038);
        collar(d,.097+age*.048,.085,IVORY,k,age*.15);
        if(lane!=0 || detail<=0)return;
        for(int i=0;i<9;i++){
            double a=TURN*i/9;
            double x=Math.cos(a)*(.12+age*.059),y=.11+Math.abs(Math.sin(a))*(.084+age*.14)-age*age*.013;
            int c=i%3==0?trim:i%3==1?accent:IVORY;
            streak(x,y,d-.084,x+Math.cos(a+time)*.064,y+.064,d,.029,.016,a(c,k*.9),a(c,k));
        }
    }
    private void steam(double z,double t){
        double k=sat(1-t/8);
        for(int i=-1;i<=1;i++){
            double s=i*.07+Math.sin(time*.56+i)*.037;
            streak(s,t*.061,z-.018,s*1.3,t*.091+.085,z-.103,.08*k,.14*k,a(ICE,k*.5),a(WHITE,0));
        }
    }
    private void flame(){
        // Four independent paths are clipped by the actual spray model.
        // Taper their flanks locally. No client ray crosses a water stop.
        double k=sat((4.1-age)/1.7);
        boolean core=lane==0;
        double speed=time*.59+lane*1.71;
        if(k>0 && len>.025){
            if(core){
                tube(0,Math.min(.52,len),.048,.108,a(0x3977ff,k),a(CYAN,.52*k));
                tube(0,len,.045,.19,a(IVORY,.43*k),a(HOT,0));
                if(detail>0)collar(.045,.15,.057,BLUE,k,speed);
            }
            int n=Math.max(3,(int)Math.ceil(len*(detail>0?2.45:1.44)));
            for(int i=0;i<n;i++){
                double z=len*i/n,Z=len*(i+1)/n,u=z/len,v=Z/len;
                double t=z*2.7-speed,T=Z*2.7-speed;
                double r=.015+u*(core?.11:.069),R=.015+v*(core?.11:.069);
                double x=Math.cos(t)*r,y=Math.sin(t*1.24)*r;
                double X=Math.cos(T)*R,Y=Math.sin(T*1.24)*R;
                double p=.67+.22*Math.sin(t)+.14*Math.sin(t*1.76),P=.67+.22*Math.sin(T)+.14*Math.sin(T*1.76);
                double w=(core?.111:.04)+u*(core?.31:.21),W=(core?.111:.04)+v*(core?.31:.21);
                int hot=core && u<.48?0xffe086:HOT;
                streak(x,y,z,X,Y,Z,w*p*.78,W*P*.77,a(hot,k*(.39-u*.25)),a(u<.5?HOT:RED,k*(.44-v*.4)));
                if(detail>0)streak(x*.43,y*.43,z,X*.43,Y*.43,Z,w*p*.44,W*P*.49,
                    a(core?IVORY:GOLD,k*p*(.72-u*.54)),a(core?GOLD:RED,k*P*(.75-v*.68)));
            }
            if(detail>0)for(int i=0;i<4;i++){
                double f=(i*.232+time*.113+lane*.548)%1;
                if(f<0)f++;
                double z=len*f,r=f*(core?.31:.19),x=Math.sin(i*1.85+lane)*r;
                streak(x,r*.55,Math.max(0,z-.27),x*1.09,r,z,.012,.02,a(RED,0),a(GOLD,k));
            }
        }
        if(end==End.STEAM)steam(len,age);
        else if(end==End.STOP && detail>0)collar(len-.046,.06+.064*age,.049,RED,k*.44,time*.35);
    }
    private void wind(){
        if(len<.03)return;
        double k=sat(1-age/7);
        // Keep the pressure front in sync with the instantaneous knockback.
        // The secondary pale curls travel within the already swept volume.
        double phase=age*.98+lane*.72;
        tube(0,len,.009,.021,a(CYAN,.032*k),a(ICE,.21*sat(1-age/2.6)));
        if(lane==0 || Math.abs(lane)==2){
            for(int i=0;i<3;i++){
                double u=(i*.34+age*.148)%1;
                collar(len*u,.1+.26*u,.038,ICE,.73*k,phase);
            }
        }
        int count=detail==0?2:4;
        for(int i=0;i<count;i++){
            double q=(i/(double)count+age*.146+Math.abs(lane)*.187)%1;
            double z=len*q,r=.16*q,dx=Math.sin(phase+i)*r,dy=Math.cos(phase+i)*r;
            streak(dx,dy,Math.max(0,z-.76),dx*.45,dy*.48,z,.004,.021,a(BLUE,0),a(i%2==0?WHITE:ICE,k*.85));
            if(detail>0 && i%2==0)streak(dx,dy,z,dx+.052,dy+.078,Math.max(0,z-.132),.026,0,a(WHITE,k*.89),a(CYAN,.02));
        }
        if(end==End.STOP && detail>0)collar(len-.018,.075+.049*age,.055,ICE,.49*k,phase);
    }
}
