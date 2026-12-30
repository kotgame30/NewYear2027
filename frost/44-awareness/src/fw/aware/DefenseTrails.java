package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static fw.aware.DefenseView.beat;
import static northatlas.DefenseSkills.*;

/** Short analytic trails, no particle entities. All variations have a fixed
 * seed per contact, so replaying a frame cannot make the highlights jump. */
final class DefenseTrails {
    final SteelPaint b;
    final ClientLevel world;
    final float dt;
    final double now;
    static final int PLUM=0x8e46f6,LILAC=0xd799ff,ICE=0x85e6ff,ROSE=0xff4a50,AMBER=0xffad39;
    DefenseTrails(SteelPaint brush,ClientLevel world,float dt,double t){this.b=brush;this.world=world;this.dt=dt;now=t;}
    static int tone(int id){return switch(id){
        case SKIN->0xc4deff;case SHOT->0x76bdff;case HEAT->0xff9839;
        case SPELL->0xa98dff;case BLOOD->0x9fe366;case BLAST->0xffcf72;
        case SPINES->0xff7085;case NULLIFY->LILAC;case HORN,REAR->GOLD;case BOOK->0xffdb9c;default->CYAN;};}
    static boolean first(Entity entity){
        var mc=Minecraft.getInstance();return entity==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson();
    }
    void arc(Vec3 c,Vec3 u,Vec3 v,double r,double from,double to,double width,int rgb,double fade,int steps){
        if(fade<.005||r<.005)return;
        Vec3 prev=null;double last=0;
        for(int i=0;i<=steps;i++){
            double t=i/(double)steps,a=from+(to-from)*t,k=sin(PI*t);
            var q=c.add(u.scale(r*cos(a))).add(v.scale(r*sin(a)));
            if(prev!=null){
                b.line(prev,q,width*last,width*k,rgb,last*fade,k*fade);
                if(width>.009)b.line(prev,q,width*last*2.7,width*k*2.7,rgb,.22*last*fade,.22*k*fade);
            }
            prev=q;last=k;
        }
    }
    void rune(Vec3 c,Vec3 f,Vec3 w,double size,double alpha,int hue){
        Vec3 a=c.add(f.scale(size)),d=c.subtract(f.scale(size));
        Vec3 u=c.add(w.scale(size*.64)),v=c.subtract(w.scale(size*.64));
        b.quad(a,u,d,v,tint(hue,.48*alpha),tint(INK,.1*alpha),tint(hue,.48*alpha),tint(INK,.1*alpha));
        double r=size*.088;
        b.line(a,u,r,r,hue,alpha,.6*alpha);b.line(u,d,r,r,hue,.6*alpha,alpha);
        b.line(d,v,r,r,hue,alpha,.6*alpha);b.line(v,a,r,r,hue,.6*alpha,alpha);
    }
    void ward(int owner,DefenseView.Move m){
        var x=world.getEntity(owner);if(!(x instanceof LivingEntity p)||!p.isAlive()||p.isInvisible()||x.distanceToSqr(b.eye)>32*32)return;
        double age=now-m.start(),power=ease(age/4)*ease((m.end()-now)/6);
        if(power<.003)return;
        boolean fp=first(p);var front=fp?b.up.cross(b.right):Vec3.directionFromRotation(0,p.yBodyRot);
        Vec3 left=fp?b.right.scale(-1):front.cross(Y),up=fp?b.up:Y;
        Vec3 c=fp?b.eye.add(front.scale(.84)).add(up.scale(-.19)):x.getPosition(dt).add(0,x.getBbHeight()*.61,0).add(front.scale(.43));
        double q=.016*sin(age*.31),rad=fp?.48:.615;
        for(int i=0;i<2;i++){
            double side=i==0?-1:1;
            var point=c.add(left.scale((rad+q)*side)).add(up.scale(.025*sin(age*.19+i*PI)));
            var dir=up.scale(.97).add(left.scale(.15*side));
            double f=power*(fp?.55:.85);
            rune(point,dir,left,fp?.058:.112,f,LILAC);
            b.facet(point,up.scale(fp?.049:.096),fp?.011:.023,ICE,PLUM,f);
            b.flash(point,fp?.099:.2,PLUM,.32*f);
            for(int j=0;j<3;j++){
                double a=(.92+.19*j)*sin(age*.075+.44*j+.5*i);
                var from=c.add(left.scale(side*(rad+.014*j)*cos(a))).add(up.scale(rad*sin(a)));
                var to=from.add(up.scale(.04+j*.012)).add(left.scale(-side*.016*sin(a)));
                b.line(from,to,.002,.001,LILAC,f,.04*f);
            }
        }
        if(!fp)for(int j=0;j<3;j++){
            double a=age*.047+j*2*PI/3;
            arc(c,left,up,rad,a-.82,a+.86,.009,PLUM,power*.76,12);
            arc(c,left,up,rad+.032,a-.67,a+.57,.003,ICE,power*.68,10);
        }
    }
    void plate(int owner,DefenseView.Move m){
        var x=world.getEntity(owner);if(x==null||x.isInvisible()||first(x)||x.distanceToSqr(b.eye)>28*28)return;
        double g=DefenseView.thorn(m,now);
        if(g<=.01)return;
        var c=x.getPosition(dt).add(0,x.getBbHeight()*.56,0);
        for(int j=0;j<5;j++){
            double a=now*.064+j*PI*.4,r=.51+.025*sin(now*.3+j);
            Vec3 n=new Vec3(cos(a),0,sin(a)),w=n.cross(Y);
            Vec3 pos=c.add(n.scale(r)).add(0,.29*sin(a*2),0);
            b.facet(pos,n.add(Y).scale(.103*g),.019,IVORY,ROSE,.65*g);
            b.line(pos,pos.add(w.scale(.18)),.008,.001,ROSE,.5*g,0);
        }
    }
    void draw(DefenseView.Cue c){
        double t=now-c.start();if(t<0||t>=29)return;
        var fx=c.fx();int id=fx.skill(),v=fx.variant(),seed=c.seed();
        var user=world.getEntity(fx.owner());
        if(user!=null&&user.isInvisible())return;
        var at=fx.at();if(at.distanceToSqr(b.eye)>40*40)return;
        Vec3 dir=fx.facing().normalize();if(dir.lengthSqr()<.5)dir=X;
        if(v==-2){contact(at,dir,t,seed);return;}
        switch(id){
            case REPULSE -> push(at,dir,t,seed);
            case HORN -> sound(at,dir,t,seed,user);
            case NULLIFY -> {
                if(v<0)shatter(at,dir,t,seed,user);
                else gather(at,dir,t,seed,user);
            }
            case SPINES -> {
                if(v>0)forge(at,t,seed,user);
                else recoil(at,dir,t,seed);
            }
            case BOOK -> rise(at,dir,t,seed,user);
            case REAR -> {if(user==null||!first(user))sense(at,dir,t);}
            default -> {
                if(user!=null&&first(user))catchLight(id,dir,t,seed);
                else resist(id,at,dir,t,seed);
            }
        }
    }
    void push(Vec3 at,Vec3 dir,double t,int seed){
        if(t>14)return;
        for(int k=0;k<8;k++){
            double a=k*PI*.25+.1,q=sat((t-.52*noise(seed+k))/8.1);
            double radius=.48+2.72*(1-(1-q)*(1-q));
            double fade=beat(t,0,.98,3.8,10.6);
            var u=dir.yRot((float)a);var w=u.cross(Y);
            Vec3 pos=at.add(0,.25+.45*(1-q)+.08*sin(k*2),0);
            arc(pos,u,w,radius,-.43,.44,.037,ICE,fade,9);
            arc(pos.add(0,.14,0),u,w,radius-.16,-.30,.42,.012,WHITE,.89*fade,7);
            arc(pos.add(0,.31,0),u,w,radius-.38,-.28,.21,.019,BLUE,fade*.71,6);
            var point=pos.add(u.scale(radius));
            double alpha=.48*fade;
            for(int j=0;j<2;j++){
                var wing=point.add(w.scale(j==0?.122:-.122)).subtract(u.scale(.18));
                b.line(wing,point,.002,.029,WHITE,.1*alpha,alpha);
            }
        }
        for(int k=0;k<38;k++){
            int r=seed+11*k;double q=sat((t-2.85*noise(r))/10.8);
            var d=dir.yRot(k*2.39996f);double speed=1.84+noise(r+1)*1.13;
            Vec3 pos=at.add(d.scale(.42+speed*out(q))).add(0,.08+.14*noise(r+4)+(.31+.76*noise(r+2))*4*q*(1-q),0);
            double a=sin(q*PI);
            if(a>0)b.facet(pos,d.scale(.045+.144*(1-q)).add(0,.078*(1-2*q),0),.014+.019*noise(r+3),WHITE,k%5==0?GOLD:CYAN,a*.81);
        }
    }
    void sound(Vec3 at,Vec3 dir,double t,int seed,Entity x){
        if(t>24)return;
        // The circular sound front moves horizontally; the bright, tilted
        // harmonics originate at the horn, clear of the player's sightline.
        Vec3 origin=at.add(dir.scale(.62)).add(0,1.56,0);
        if(x!=null)origin=x.getPosition(dt).add(dir.scale(.61)).add(0,x.getBbHeight()*.91,0);
        var w=dir.cross(Y);boolean fp=x!=null&&first(x);
        for(int i=0;i<3;i++){
            double k=t-i*2.85,q=sat(k/14),f=beat(k,0,1.2,3.3,14);
            if(f<=0)continue;
            double radius=.153+1.025*out(q),d=.36+q*2.32;
            var center=origin.add(dir.scale(d)).add(w.scale(.295));
            if(!fp||i==0){
                arc(center,w,Y,radius,-.12,2.52,.022,IVORY,.83*f,16);
                arc(center,w,Y,radius+.035,2.70,5.51,.012,AMBER,.68*f,16);
            }
            for(int j=0;j<5;j++){
                var n=dir.yRot((float)(j*1.257+q*.17));
                arc(at.add(0,.34+.21*i,0),n,n.cross(Y),.43+out(q)*5.57,-.5,.51,.024,GOLD,f*(.77-.17*i),11);
            }
        }
        for(int i=0;i<9;i++){
            int r=seed+17*i;double k=t-noise(r)*4,q=sat(k/15.);
            var n=dir.yRot((float)(1.24*noise(r+2)-.62));
            var pos=origin.add(n.scale(.36+out(q)*2.67)).add(0,.48*sin(i)+q*noise(r+1),0);
            b.star(pos,.024+.033*noise(r+5),GOLD,sin(PI*q)*.86,q);
        }
    }
    void call(int id,DefenseView.Move m){
        if(!(world.getEntity(id) instanceof Mob x)||!x.isAlive()||x.isInvisible()||x.distanceToSqr(b.eye)>32*32)return;
        double t=now-m.start(),flare=1-ease((t-4)/8),wave=sin(t*.19);
        double f=ease((t+.3)/2)*ease((m.end()-now)/6);
        if(f<=.005)return;
        var pos=x.getPosition(dt).add(0,x.getBbHeight()+.28+.035*wave-.11*(1-out(t/6)),0);
        // An orbiting third-person camera may sweep just above a target.
        // Fade before the near plane and bound the angular size of the marker.
        double distance=pos.distanceTo(b.eye);
        f*=ease((distance-.66)/1.16);
        if(f<=.005)return;
        double scale=min(1,distance/2.63),size=(.101+.042*flare+.006*wave)*scale;
        rune(pos,Y,b.right,size,f,GOLD);
        b.star(pos,(.04+.041*flare)*scale,IVORY,f,.12);
        for(int i=-1;i<=1;i+=2){
            var edge=pos.add(b.right.scale(i*size*.75)).add(0,.026*scale,0);
            b.line(edge,edge.add(b.right.scale(i*size*.91)).add(0,(.081+.034*flare)*scale,0),.014*scale,0,GOLD,.88*f,.25*f);
        }
    }
    void contact(Vec3 at,Vec3 dir,double t,int seed){
        if(t>8)return;
        double a=beat(t,-.33,1.3,1.7,7.8);
        b.flash(at,.42,CYAN,.41*a);b.star(at,.152,WHITE,a,.42);
        for(int k=0;k<8;k++){
            var d=dir.yRot((float)(noise(seed+k)*1.3-.65)).add(0,noise(seed+k+11)-.53,0);
            var pt=at.add(d.scale(out(t/8)*1.31));
            b.line(pt,pt.subtract(d.scale(.4)),.017,0,CYAN,a,.043*a);
        }
    }
    void gather(Vec3 at,Vec3 dir,double t,int seed,Entity x){
        if(t>=12)return;
        boolean fp=x!=null&&first(x);
        Vec3 center=at.add(dir.scale(.73)).add(0,1.21,0);
        if(fp)center=b.eye.add(dir.scale(.85)).add(0,-.19,0);
        double a=beat(t,0,1.5,4,11);
        for(int i=0;i<12;i++){
            int r=seed+i*7;
            double q=sat((t-noise(r)*2.1)/8),angle=i*PI/6+1.6*(1-out(q));
            Vec3 n=dir.cross(Y).scale(cos(angle)).add(Y.scale(sin(angle)));
            var dot=center.add(n.scale(.38+.55*(1-out(q))));
            b.facet(dot,n.scale(.125*(1-q)),.029,LILAC,PLUM,a);
            b.line(dot,dot.add(n.scale(.27)),.008,.001,ICE,.72*a,0);
        }
    }
    void shatter(Vec3 at,Vec3 dir,double t,int seed,Entity x){
        if(t>16)return;
        boolean fp=x!=null&&first(x);
        Vec3 center=at.add(dir.scale(.21)).add(0,.172,0);
        if(fp)center=b.eye.add(dir.scale(1.03)).add(0,-.079,0);
        Vec3 w=dir.cross(Y);
        var slash=w.add(Y).normalize();double q=out(t/4.7);
        double a=beat(t,-.62,1.4,2.1,7);
        Vec3 lo=center.subtract(slash.scale(.84*(1-ease((t-2.6)/4))));
        Vec3 hi=center.add(slash.scale(1.72*q-.84));
        b.line(lo,hi,.052,.009,CYAN,.61*a,.1*a);
        b.line(lo,hi,.017,.007,WHITE,a,.79*a);
        b.star(hi,.16,ICE,a,.8);b.flash(center,.65,PLUM,.32*a);
        for(int i=0;i<14;i++){
            int r=seed+11*i;
            double f=sat((t-.8*noise(r))/13),angle=2*PI*i/14.;
            Vec3 out=w.scale(cos(angle)).add(Y.scale(sin(angle)));
            Vec3 tang=Y.scale(cos(angle)).subtract(w.scale(sin(angle)));
            var pos=center.add(out.scale(.231+(.38+noise(r+1)*.52)*out(f)))
                .add(dir.scale(f*(.16+.38*noise(r+2)))).add(0,-.82*f*f,0);
            var tilt=tang.scale(cos(f*8)).add(out.scale(sin(f*8)));
            double power=1-ease((f-.25)/.72);
            b.facet(pos,tilt.scale(.095+.11*noise(r+3)),.016+.041*(1-f),i%3==0?ICE:LILAC,PLUM,power*.94);
            b.line(pos,pos.subtract(out.scale(.29*(1-f))),.013,0,ICE,.61*power,0);
        }
    }
    void forge(Vec3 at,double t,int seed,Entity x){
        if(t>14)return;
        if(x!=null)at=x.getPosition(dt);
        for(int j=0;j<20;j++){
            double q=sat((t-2*noise(seed+j))/10.8),a=j*2.39996+q*.5;
            var n=new Vec3(cos(a),0,sin(a));Vec3 pos=at.add(n.scale(.35+.56*q)).add(0,.55+1.08*(1-q),0);
            b.facet(pos,n.add(Y).scale(.105),.024,WHITE,j%2==0?RED_TINT:0x9ea6de,sin(PI*q));
        }
    }
    static final int RED_TINT=0x9c1838;
    void recoil(Vec3 at,Vec3 dir,double t,int seed){
        if(t>11)return;
        double power=beat(t,-.33,1.4,3.8,10),q=out(t/6);
        b.flash(at,.32,ROSE,.59*power);
        for(int i=0;i<5;i++){
            var n=dir.yRot(i*.27f-.54f).add(0,(i%3-1)*.257,0).normalize();
            var pos=at.subtract(n.scale(.67-.75*q)).add(0,.16*(i%2),0);
            b.facet(pos,n.scale(.42),.047,i%2==0?WHITE:IVORY,ROSE,power);
            b.line(pos,pos.subtract(n.scale(.38)),.017,.002,ROSE,power,.06*power);
        }
        b.star(at,.177,IVORY,power,.5);
    }
    void rise(Vec3 at,Vec3 dir,double t,int seed,Entity user){
        if(t>=28)return;
        if(user!=null)at=user.getPosition(dt);
        double pulse=beat(t,-.5,2.8,4,14);
        for(int k=0;k<4;k++){
            double a=PI*.5*k+out(t/12)*.44;
            var n=dir.yRot((float)a);
            arc(at.add(0,.09+.4*out(t/13),0),n,n.cross(Y),.37+.51*out(t/14),-.65,.65,.031,IVORY,pulse,12);
        }
        for(int k=0;k<27;k++){
            int r=seed+31*k;double q=sat((t-7*noise(r))/19.6),a=2.39996*k+q;
            var n=dir.yRot((float)a);double rad=.41+noise(r+3)*.51;
            Vec3 pos=at.add(n.scale(rad)).add(0,.21+q*(1.6+.91*noise(r+2)),0);
            double f=sin(PI*q);
            b.line(pos,pos.subtract(Y.scale(.083+.36*noise(r+1))),.012,.002,k%4==0?ROSE:GOLD,f,0);
            if(k%2==0)b.star(pos,.031+.035*noise(r+4),IVORY,f,.1);
        }
    }
    void sense(Vec3 at,Vec3 dir,double t){
        if(t>14)return;
        var c=at.add(0,.18+.13*out(t/12),0);
        double a=beat(t,-.25,1.18,4,12);
        var u=dir.cross(Y);
        for(int s:new int[]{1,-1})arc(c,u.scale(.36),Y.scale(.166),1,s*.14,s*(PI-.14),.023,ICE,a,12);
        rune(c,Y,u,.107,a,GOLD);b.star(c,.078,GOLD,a,0);
    }
    // Never draw the full world contact inside the victim's camera. Keep
    // short fragments at the periphery, with a different motion for each family.
    void catchLight(int id,Vec3 dir,double t,int seed){
        if(t>12)return;
        var front=b.up.cross(b.right);int hue=tone(id);
        double q=sat(t/11.),f=beat(t,-.2,1.35,2.6,11.6);
        if(f<.025)return;
        Vec3 pivot=b.eye.add(front.scale(.95));
        double dx=dir.dot(b.right);
        double sign=abs(dx)<.1?(seed%2==0?1:-1):signum(dx);
        for(int i=-1;i<2;i+=2){
            double gain=(i==sign||id==BLAST||id==BLOOD||id==HEAT?.86:.33)*f;
            Vec3 outward=b.right.scale(i);
            Vec3 center=pivot.add(outward.scale(.426+.115*out(q))).add(b.up.scale(-.15+.032*sin(t*.4)));
            switch(id){
                case SKIN -> {
                    // overlapping, beveled edges of two steel plates meeting
                    double d=.11*ease((t-1)/7);
                    for(int j=0;j<2;j++){
                        double a=j==1?-.06:.06;
                        Vec3 c=center.add(outward.scale(.089*j+d)).add(b.up.scale(a));
                        var hi=c.add(b.up.scale(.082)).add(outward.scale(.042));
                        var lo=c.subtract(b.up.scale(.082)).add(outward.scale(.042));
                        b.line(hi,c,0,.009,ICE,.17*gain,gain);
                        b.line(c,lo,.009,0,WHITE,gain,.17*gain);
                    }
                    b.star(center,.037,WHITE,gain,.12);
                }
                case SHOT -> {
                    var p=center.add(outward.scale(.17*q)).add(b.up.scale(.43*q-.04));
                    var axis=outward.scale(.55).add(b.up.scale(.84));
                    b.line(p.subtract(axis.scale(.16)),p,.001,.006,hue,.06*gain,gain);
                    b.facet(p,axis.scale(.048),.011,WHITE,hue,gain);
                    b.star(center,.049,ICE,gain*(1-q),.59);
                }
                case SPELL -> {
                    double a=.71*q*i;
                    arc(center,b.right,b.up,.098+.047*q,a,a+4.4,.007,LILAC,gain,11);
                    rune(center,b.up,outward,.068+.034*q,gain,ICE);
                    b.flash(center,.116,hue,.38*gain);
                }
                case HEAT,BLOOD -> {
                    boolean ember=id==HEAT;
                    for(int j=0;j<6;j++){
                        double speed=.34+.17*noise(seed+j);
                        var v=center.add(outward.scale(.27*noise(seed+4*j)-.11))
                                .add(b.up.scale((ember?1:-1)*(-.22+speed*q+.15*noise(seed-j))));
                        if(ember){
                            b.line(v,v.subtract(b.up.scale(.05+.084*noise(seed+3*j))),.004,.0003,hue,gain,0);
                            b.star(v,.015+.009*noise(seed+j),GOLD,gain,.17);
                        }else b.facet(v,b.up.scale(.039),.013,0xedffa4,0x68b63e,gain);
                    }
                }
                case BLAST -> {
                    for(int j=0;j<7;j++){
                        double a=j*.34-1;
                        var n=outward.scale(cos(a)).add(b.up.scale(sin(a)));
                        var pos=pivot.add(n.scale(.31+.48*out(q)));
                        b.line(pos,pos.subtract(n.scale(.17*(1-q))),.007,.001,j%2==1?AMBER:IVORY,gain,.03*gain);
                    }
                }
            }
        }
    }
    void resist(int id,Vec3 at,Vec3 dir,double t,int seed){
        if(t>12)return;
        double a=beat(t,-.21,1.2,2.4,10.8),q=sat(t/11);int hue=tone(id);
        var w=dir.cross(Y);boolean burn=id==HEAT,venom=id==BLOOD;
        b.flash(at,.216,hue,.34*a);
        if(id==SKIN||id==SPELL||id==SHOT){
            for(int i=0;i<3;i++){
                double r=.12+.21*out(q)-.036*i;
                arc(at.add(dir.scale(.04*i)),w,Y,r,1.03+i*2.1,2.93+i*2.1,.014,hue,a,7);
            }
            if(id==SPELL)rune(at,Y,w,.147,a,CYAN);
            else b.star(at,.108,WHITE,a,id==SHOT?.7:.15);
        }
        for(int i=0;i<(id==BLAST?18:8);i++){
            int r=seed+7*i;
            double theta=i*2.39996,q1=sat(q*(1+.33*noise(r)));
            Vec3 axis=w.scale(cos(theta)).add(Y.scale(sin(theta)));
            Vec3 point=at.add(axis.scale(.11+(.12+.26*noise(r+1))*out(q1))).add(dir.scale(.09*q1));
            if(burn||venom)point=point.add(0,(venom?-.53:.51)*q1,0);
            else point=point.add(0,-.262*q1*q1,0);
            if(venom)b.facet(point,Y.scale(.093),.028,0xddf79f,0x459845,a);
            else b.line(point,point.subtract((burn?Y:axis).scale(.118+.091*noise(r+3))),.012,0,hue,a,0);
        }
    }
}
