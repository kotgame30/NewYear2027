package fw.aware;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static fw.aware.SteelPaint.*;
import static java.lang.Math.*;

/** All world space chapter art shares two batches: solid dressed objects and translucent,
 * depth-tested magic. Direction, end points, timing and damage come from the server. */
final class ChapterPaint {
    static final Vec3 Z=new Vec3(0,0,1);
    final SteelPaint b,solid;
    final ClientLevel level;
    final float dt;
    final double now;
    final Entity camera;
    final boolean first;
    final FieldArt field;
    final RiteArt rite;
    final CampArt camp;
    ChapterView.Cue cue;
    ChapterFX f;
    int id,k,n,hi,lo,seed;
    double t,u,a,d;
    boolean local,near;
    Entity actor,target;
    Vec3 at,to,foot,facing,body;
    ChapterPaint(SteelPaint b,SteelPaint solid,ClientLevel level,float dt,double now,Entity camera,boolean first){
        this.b=b;this.solid=solid;this.level=level;this.dt=dt;this.now=now;this.camera=camera;this.first=first;
        field=new FieldArt(this);rite=new RiteArt(this);camp=new CampArt(this);
    }
    void draw(ChapterView.Cue c){
        cue=c;f=c.f;id=f.skill();k=f.phase();n=f.value();
        if(k==GAUGE||k==SCOPE||k==HINT||now>c.until||id==RELOAD&&k==WEAPON)return;
        at=f.from();to=f.to();d=min(at.distanceToSqr(b.eye),to.distanceToSqr(b.eye));
        if(d>10000||d>48*48&&k!=LIGHT||d>29*29&&(k==CAST||k==TRACK))return;
        near=d<19*19;
        seed=c.seed;t=c.age(now);u=c.u(now);
        a=c.a(now,min(3,f.duration()*.18),min(8,f.duration()*.25));
        hi=ChapterView.tone(id);lo=ChapterView.low(id);
        actor=level.getEntity(f.actor());target=f.target()==-1?null:level.getEntity(f.target());
        local=actor==camera&&first;
        foot=actor==null?at:actor.getPosition(dt);
        body=actor==null?foot.add(0,1,0):mid(actor);
        facing=actor==null?to.subtract(at).multiply(1,0,1).normalize():Vec3.directionFromRotation(0,actor.getViewYRot(dt));
        if(k==TRACK){field.track();return;}
        if(k==SIGHT){field.sight();return;}
        if(k==MARKER){field.preview();return;}
        if(k==HIT){
            if(id==CITADEL){chips(to,10,.64,true);return;}
            if(id==VOW&&n==1){ribbon(at,to,.06,.33,true);return;}
            Vec3 hit=target==camera&&first?body.add(facing.scale(.55)):to;
            if(id==CHECK||id==SATCHEL||id==RESCUE||id==WRAP||id==VIGIL||id==PULSE||id==CUP||id==BANNER){
                heal(hit);return;
            }
            if(id==PRECISION||id==CADENCE||id==SEVER||id==CROSS||id==RIPOSTE||id==FOCUS||id==ECHO)
                slash(hit,to.subtract(at).normalize());
            chips(hit,near?10:4,id==BREACH||id==SPLINTER?1.18:.78,id==PRECISION||id==SPLINTER||id==CATCH||id==PAW);
            return;
        }
        if(k==CAST){
            if(actor==null||id==DANCE||id==SPIRAL||id==REDSPIN||id==CROSS||id==COPY||id==VANISH)return;
            wind();return;
        }
        if(k==SWING||k==STEP||k==THREAT){field.motion();return;}
        if(k==CAMP||id==CANVAS||id==POT){camp.paint();return;}
        if(k==LINK){
            if(id==WRAP||id==RESCUE){field.bind();return;}
            Vec3 start=at,end=target==null?to:mid(target);
            if(id==VOW)start=body;
            if(id==TETHER||id==PAW||id==VOW){
                if(target==null||!target.isAlive()||start.distanceToSqr(end)>27*27)return;
                int color=id==TETHER&&n==0?0xaf839b:hi;
                braid(start,end,.14,.012,id==VOW?.6*a:.42*a,color,lo,10);
                if(id==VOW)for(int j=0;j<3;j++){
                    var v=curve(start,end,(j/3.+t*.024)%1,.14,.04);
                    b.star(v,.042,hi,.72*a,.13);
                }
            }else ribbon(start,end,.044,.38,false);
            return;
        }
        if(k==RIBBON||k==SWAP){ribbon(at,to,k==SWAP?.112:.083,k==SWAP?.15:.37,true);return;}
        if(k==END)return;
        if(owner(id).number()>=13&&owner(id).number()<=20){rite.paint();return;}
        field.paint();
    }
    Vec3 mid(Entity x){return x.getPosition(dt).add(0,x.getBbHeight()*.58,0);}
    Vec3 face(){return side(facing);}
    Vec3 flat(){return to.subtract(at).multiply(1,0,1).normalize();}
    void line(Vec3 p,Vec3 q,double w,int color,double alpha){b.line(p,q,w,w,color,alpha,alpha);}
    void panel(Vec3 p,Vec3 q,Vec3 r,Vec3 s,int color,double alpha){
        int c=tint(color,alpha);b.quad(p,q,r,s,c,c,c,c);
    }
    void chips(Vec3 center,int count,double scale,boolean crystal){
        Vec3 normal=to.subtract(at).normalize();if(normal.lengthSqr()<.1)normal=facing;
        b.plume(center,normal,t,seed,count,scale,hi,lo,crystal);
    }
    // A band perpendicular to the surface or screen. Both rims are independent;
    // no overlapping transparent disc underneath the target.
    void arc(Vec3 p,Vec3 axis,Vec3 up,double radius,double w,double angle,double len,int steps,int color,double alpha){
        if(alpha<.005||radius<.001)return;
        Vec3 last=null;
        for(int i=0;i<=steps;i++){
            double theta=angle+len*i/steps;
            var next=p.add(axis.scale(cos(theta)*radius)).add(up.scale(sin(theta)*radius));
            if(i>0)line(last,next,w,color,alpha);
            last=next;
        }
    }
    void sigil(Vec3 at,double r,int rays,double phase,double power){
        if(power<=.005)return;
        for(int i=0;i<rays;i++){
            double theta=phase+i*TAU/rays;
            var v=new Vec3(cos(theta),0,sin(theta));
            var h=side(v);
            var p=at.add(v.scale(r));
            double f=(i%2==0?1:.6)*min(1,r*.97);
            if(id==FIELD||id==SIGNAL)
                arc(at.add(0,-.006,0),X,Z,r,.042*f,theta+.115/rays*4,4.65/rays,near?7:4,INK,power*.8);
            arc(at,X,Z,r,.023*f,theta+.14/rays*4,4.4/rays,near?7:4,lo,power*.77);
            arc(at.add(0,.007,0),X,Z,r,.009*f,theta+.17/rays*4,3.8/rays,near?7:4,hi,power);
            if(i%2==0){
                var tip=p.subtract(v.scale(.22*f));
                line(tip,p.add(h.scale(.08*f)),.014,hi,power);line(tip,p.subtract(h.scale(.08*f)),.014,hi,power);
                b.facet(p,v.scale(.26*f),.042*f,hi,lo,power);
            }
        }
    }
    void bloom(Vec3 p,int rays,double width,double strength,double phase){
        if(strength<.004)return;
        for(int j=0;j<rays;j++){
            double l=phase+TAU*j/rays;
            var v=b.up.scale(cos(l)).add(b.right.scale(sin(l)));
            b.line(p,p.add(v.scale(width*(j%2==0?1:.6))),width*.12,0,hi,.98*strength,0);
        }
        b.flash(p,width*.8,lo,.33*strength);b.star(p,width*.44,WHITE,strength,phase);
    }
    void dust(Vec3 p,double width,double height,int count,double life,double alpha){
        if(alpha<=.005)return;
        if(!near)count=min(4,count);
        for(int i=0;i<count;i++){
            double u=(i/(double)count+t/life)%1,theta=noise(seed+i)*TAU+.87*u;
            var v=new Vec3(sin(theta),0,cos(theta)).scale(width*(.64+.35*noise(seed+11+i))*(1-.31*u));
            var point=p.add(v).add(0,height*u,0);
            b.star(point,.014+.025*noise(seed+31+i),i%4==0?WHITE:hi,alpha*sin(PI*u),u+theta);
        }
    }
    Vec3 curve(Vec3 a,Vec3 end,double u,double height,double width){
        return a.lerp(end,u).add(0,height*sin(PI*u),0).add(side(end.subtract(a)).scale(width*sin(u*TAU)));
    }
    void braid(Vec3 start,Vec3 end,double height,double w,double alpha,int bright,int base,int steps){
        Vec3 last=start;
        for(int j=1;j<=steps;j++){
            double q=j/(double)steps;
            var v=curve(start,end,q,height,.05*sin(now*.16));
            line(last,v,w*2.7,base,alpha*.3);
            line(last,v,w,bright,alpha*(.7+.3*sin(6*q-now*.34)));last=v;
        }
    }
    void ribbon(Vec3 start,Vec3 end,double width,double height,boolean flare){
        double head=min(1,u*1.35),tail=max(0,(u-.32)/.68);
        b.cut(x->curve(start,end,x,height,.15),tail,head,width,hi,lo,.87,near?19:9);
        var spark=curve(start,end,head,height,.15);
        b.star(spark,.122,WHITE,a,.19+t*.12);b.flash(spark,width*3.2,hi,.56*a);
        if(flare&&near){
            b.cut(x->curve(start,end,x,height*.43,-.14),tail,head,width*.42,WHITE,hi,.72,13);
            if(u>.65)b.plume(end,end.subtract(start).normalize(),(u-.65)*30,seed,6,.68,hi,lo,true);
        }
    }
    void slash(Vec3 p,Vec3 out){
        var r=side(out);
        double turn=.5+(seed&7)*.09;
        for(int j=0;j<2;j++){
            var dir=r.scale(j==0?1:-1).add(0,turn,0).normalize().scale(.42*SteelPaint.out(t/4));
            b.line(p.subtract(dir),p,.001,.025,hi,0,a);
            b.line(p,p.add(dir),.025,.001,WHITE,a,0);
        }
    }
    void heal(Vec3 p){
        double h=sat(t/11);var center=p.add(0,.1+.48*out(h),0);
        if(t<7)b.flash(center,.29,hi,.4*a);
        for(int i=0;i<3;i++){
            var v=center.add(b.right.scale((i-1)*.245)).add(0,i==1?.04:-.1+.05*sin(i+now*.36),0);
            double z=i==1?.133:.069;
            for(var axis:new Vec3[]{b.right,b.up}){
                line(v.subtract(axis.scale(z)),v.add(axis.scale(z)),z*.39,lo,.68*a);
                line(v.subtract(axis.scale(z*.96)),v.add(axis.scale(z*.96)),z*.24,hi,a);
            }
        }
        dust(p,.42,.8,8,16,a);
    }
    void wind(){
        if(!near)return;
        var lead=foot.add(facing.scale(.35)).add(0,.92,0);
        for(int i=0;i<2;i++){
            var palm=lead.add(face().scale((i==0?1:-1)*.35)).add(0,.15*sin(PI*u),0);
            if(!local)b.star(palm,.098,hi,.62*a,sin(u*PI));
            else if(id!=AEGIS&&id!=BREACH&&id!=ADVANCE&&id!=PRESSURE)
                b.star(palm.add(0,.26,0).add(facing.scale(.22)),.035,hi,.42*a,u);
        }
    }
}
