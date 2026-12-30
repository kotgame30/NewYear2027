package fw.aware;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import static java.lang.Math.*;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static fw.aware.SteelPaint.*;

/** Tracking signals, alternating blade arcs, medical dressings and the travelling shield. */
final class FieldArt {
    final ChapterPaint s;
    final SteelPaint b;
    FieldArt(ChapterPaint s){this.s=s;b=s.b;}
    void track(){
        var v=s.flat();var side=side(v);
        var q=s.at.add(0,.026+.007*sin(s.now*.17),0);
        int color=s.n==2?0xff735b:s.n==1?IVORY:JADE;
        if(s.n==2&&s.id==THREAD){
            b.facet(q.add(0,.024,0),v.scale(.17),.057,0xff8673,0x6a231f,s.a);
            b.flash(q,.12,0xff5338,.29*s.a);
        }
        for(int i=-1;i<=1;i+=2){
            var end=q.add(side.scale(i*.144)).add(v.scale(.073));
            var rear=end.subtract(v.scale(.18));
            b.line(rear,end,.004,.014,color,.15*s.a,.88*s.a);
            b.line(end,q.add(v.scale(.212)),.014,.005,color,.88*s.a,.62*s.a);
        }
        if(s.id==AGE||s.id==FALSE_TRAIL)
            s.arc(q,X,ChapterPaint.Z,.216,.009,s.t*.12,5.1,14,color,s.a*.67);
    }
    void sight(){
        if(s.target==null||s.target.isRemoved())return;
        if(s.id==INSIGHT){if(s.target.isInvisible())return;}
        else if(s.id!=RESCUE&&s.id!=CHECK&&s.id!=GLOOM)return;
        var q=s.target.getPosition(s.dt).add(0,s.target.getBbHeight()+.28+.027*cos(s.now*.17),0);
        double size=clamp(b.eye.distanceTo(q)*.016,.13,.245);
        double progress=s.id==RESCUE?1-s.u:s.id==INSIGHT?(s.n&255)/(double)max(1,(s.n>>8)&255):1;
        s.arc(q,b.right,b.up,size,.018,-PI/2,TAU,20,INK,.7*s.a);
        s.arc(q,b.right,b.up,size,.011,PI/2,-TAU*progress,20,s.hi,s.a);
        if(s.id==INSIGHT)b.facet(q,b.up.scale(.19),.044,s.hi,s.lo,s.a);
        else if(s.id==GLOOM)b.star(q,.115,JADE,s.a,.39);
        else for(var axis:new Vec3[]{b.up,b.right}){
            var v=axis.scale(size*.54);
            s.line(q.subtract(v),q.add(v),.018,s.hi,s.a);
        }
    }
    void preview(){
        if(s.id==FEATHER){
            var q=s.at.add(0,.35+.08*sin(s.now*.17),0);
            b.facet(q,b.up.scale(.39).add(b.right.scale(.17)),.058,IVORY,JADE,s.a);
            s.arc(s.at.add(0,.039,0),X,ChapterPaint.Z,.36,.011,.1*s.t,4.35,12,JADE,s.a);
            return;
        }
        if(s.id==GLOOM){
            var p=s.at.add(0,.5+.04*sin(.13*s.now),0);
            b.star(p,.21,IVORY,s.a,.21);s.arc(p,b.right,b.up,.183,.013,PI/4,TAU,4,s.hi,.77*s.a);
            return;
        }
        for(int k=0;k<2;k++){
            var h=new Vec3(.20,0,k==0?.20:-.20);
            s.line(s.at.add(h),s.at.subtract(h),.034,INK,.77*s.a);
            s.line(s.at.add(h),s.at.subtract(h),.015,0xff9f64,s.a);
        }
    }
    void motion(){
        var at=s.at;var to=s.to;
        if(s.k==THREAT){
            b.line(at,to,.014,0,COPPER,s.a*.44,0);
            if(s.t<9)b.plume(at,to.subtract(at).normalize(),s.t,s.seed,5,.31,GOLD,RUST,false);
        }else if(s.k==SWING){
            if(s.id==PRECISION)return;
            int hand=s.actor instanceof LivingEntity e&&e.getMainArm()==HumanoidArm.LEFT?-1:1;
            var front=s.flat();var right=side(front);
            boolean full=s.id==REDSPIN;
            int sign=hand*s.n;
            double age=s.t+(s.id==SPIRAL&&s.n<0?19-s.f.duration()-8:0);
            double beat=s.id==RIPOSTE?4:6;
            double head=full?Whirl.phase(age+.4):ease((age-beat+2.7)/4.3);
            double tail=full?Whirl.phase(age-2.2):ease((age-beat+.2)/4.8);
            if(head<=tail)return;
            final double inset=s.local?.21:0;
            SteelPaint.Path curve=v->{
                double turn=full?(v*TAU-1.24):(-1.04+v*1.98);
                var dir=front.scale(cos(turn)).add(right.scale(-sign*sin(turn)));
                return s.foot.add(dir.scale((full?2.45:1.9)+.32*sin(v*PI)-inset))
                        .add(0,full?1.12-.33*v+.105*sin(v*TAU):1.23+(s.n<0?-1:1)*(.43-.86*v),0);
            };
            b.cut(curve,tail,head,full?.168:.116,s.hi,s.lo,.88,full?28:18);
            var point=curve.at(head);
            b.star(point,.111,s.hi,1-ease((head-.72)/.28),s.now*.21);
            for(int j=0;j<7;j++){
                double v=tail+(head-tail)*noise(j+s.seed+15);
                var u=curve.at(v).add(0,.17*(noise(j+s.seed)-.5),0);
                b.facet(u,curve.at(min(1,v+.015)).subtract(curve.at(v)),.013,s.hi,s.lo,s.a);
            }
        }else{
            var f=to.subtract(at).normalize();if(f.lengthSqr()<.01)return;
            var side=side(f);boolean shade=s.id==CROSSING||s.id==VANISH||s.id==TETHER;
            Vec3 edge=shade?to:s.actor!=null?s.foot:to;
            double head=shade?out(s.u*1.6):1;
            for(int j=0;j<(shade?5:3);j++){
                double h=.18+.24*j;
                int dir=j%2==0?1:-1;double width=shade?.124:.058;
                b.cut(x->at.lerp(edge,x).add(side.scale(dir*(.23+.13*sin(TAU*x+jseed(h))))).add(0,h+.14*x+.15*sin(PI*x),0),
                    ease((s.u-.33)/.7),head,width,s.hi,s.lo,.68*s.a,13);
            }
            if(shade)for(int j=0;j<3;j++){
                double l=s.u-j*.16;
                if(l<0||l>.73)continue;
                var point=at.lerp(to,l);
                b.facet(point.add(0,.74,0),Y.scale(1.37),.29,s.hi,s.lo,.24*s.a);
            }
            b.plume(at.add(0,.12,0),f.scale(-1),s.t,s.seed,8,.52,s.hi,s.lo,false);
        }
    }
    static double jseed(double h){return h*3.1;}
    void bind(){
        if(s.actor==null||s.target==null)return;
        var q=s.target.getPosition(s.dt);
        double length=s.id==RESCUE?.59:1.08;double spread=s.target.getBbWidth()*.68;
        int strips=s.id==RESCUE?4:2;
        for(int i=0;i<strips;i++){
            double sweep=out(s.u*strips-i+.05);
            if(sweep<.01)continue;
            var origin=q.add(0,length+i*.091,0);
            var last=origin.add(X.scale(spread));
            for(int n=1;n<=16;n++){
                double fraction=n*sweep/16,theta=TAU*fraction+(i%2==0?0:PI);
                var v=origin.add(spread*cos(theta),.076*fraction,spread*sin(theta));
                if(n>1){
                    var dy=Y.scale(.064);
                    b.quad(last,v,v.add(dy),last.add(dy),tint(0xbea885,.58*s.a),tint(WHITE,.81*s.a),tint(IVORY,.83*s.a),tint(IVORY,.92*s.a));
                    s.line(last,v,.009,JADE,.63*s.a);
                }
                last=v;
            }
            if(sweep<.99){
                var palm=s.body.add(s.facing.scale(.42)).add(s.face().scale(.32));
                s.braid(palm,last,-.11,.023,s.a,IVORY,GREEN,10);
                b.star(last,.12,JADE,s.a,s.u*3);
            }
        }
        s.dust(q,.5,1.3,8,21,s.a);
    }
    void paint(){
        switch(s.k){
            case CIRCLE->{
                var p=s.at.add(0,.05,0);
                double radius=s.id==REDSPIN?3:4;
                double r=radius*(.89+.11*out(s.t/6));
                s.sigil(p,r,s.id==FIELD?8:12,s.id==REDSPIN?-.09*s.t:.02*sin(s.t*.16),s.a*.77);
                if(s.id==FIELD){
                    for(int i=0;i<8;i++){
                        var v=X.yRot((float)(i*PI/4));
                        var q=p.add(v.scale(r));
                        // A suspended seal edged in indigo stays visible on snow.
                        double pulse=.5+.5*cos(s.t*.135-i*PI/4);
                        var tip=q.add(0,.58+.069*pulse,0);
                        s.line(q,tip,.023,INK,.63*s.a);
                        s.line(q,tip,.009,s.hi,.85*s.a);
                        b.facet(tip,Y.scale(.3),.084,s.hi,INK,.92*s.a);
                        var h=side(v).scale(.162);
                        var crown=tip.add(0,.206,0);var heel=tip.add(0,-.203,0);
                        for(int sign:new int[]{-1,1}){
                            var rim=tip.add(h.scale(sign));
                            s.line(rim,crown,.025,INK,.91*s.a);
                            s.line(rim,heel,.025,s.lo,.82*s.a);
                            s.line(rim,crown,.009,s.hi,.93*s.a);
                            if(s.near)s.line(q,q.add(h.scale(1.05*sign)).add(v.scale(.125)),.019,s.lo,.79*s.a);
                        }
                        if(s.near)b.star(tip,.062+.038*pulse,WHITE,s.a,.11);
                        var u=X.yRot((float)((i+1)*PI/4));
                        var end=p.add(u.scale(r));
                        s.panel(q,end,end.add(0,.34,0),q.add(0,.34,0),s.lo,s.a*(.058+.036*pulse));
                    }
                }else if(s.id==CONSECRATE){
                    for(int i=0;i<s.n;i++){
                        var q=p.add(X.yRot((float)(TAU*i/s.n+s.t*.046)).scale(2.5)).add(0,.21,0);
                        b.star(q,.14,IVORY,s.a*.97,s.now*.06);
                    }
                    s.dust(p,3.8,1.34,25,27,.73*s.a);
                }
            }
            case STANCE->{
                if(s.actor==null)return;
                if(s.id==AEGIS)barrier();
                else if(s.id==KEEP){
                    var cen=s.foot.add(0,.17,0);
                    for(int i=0;i<8;i++){
                        double phi=(i+.5)*PI/4;
                        var rad=X.yRot((float)phi);var q=cen.add(rad.scale(.75));
                        var side=side(rad).scale(.19);var peak=q.add(0,i%2==0?.34:.24,0);
                        s.panel(q.subtract(side),peak,q.add(side),q.add(0,-.12,0),s.lo,.37*s.a);
                        s.line(peak,q.subtract(side),.012,s.hi,.78*s.a);
                        s.line(peak,q.add(side),.012,s.hi,.78*s.a);
                    }
                }else if(s.id==ADVANCE){
                    for(int i=0;i<3;i++){
                        double phase=(s.t/9+i/3.)%1;
                        var tip=s.foot.add(0,.11,0).add(s.facing.scale(1-phase*1.45));
                        for(int sign:new int[]{1,-1})
                            b.line(tip,tip.add(s.face().scale(sign*.43)).subtract(s.facing.scale(.26)),.027,.001,s.hi,.86*s.a*sin(PI*phase),0);
                    }
                }
            }
            case GUARD->{
                if(s.id==AEGIS){
                    var tangent=s.face();
                    s.arc(s.at,tangent,Y,.12+.53*out(s.u),.021,PI*.25,TAU,8,IVORY,.83*s.a);
                    s.arc(s.at,tangent,Y,.12+.35*out(s.u),.017,PI*.25,TAU,4,GOLD,.86*s.a);
                    s.chips(s.at,s.n==0?24:11,s.n==0?1.31:.83,true);return;
                }
                if(s.id==CROSS){
                    var q=s.body.add(s.facing.scale(.71));var side=s.face().scale(.39);
                    for(int j:new int[]{1,-1}){
                        var h=side.add(0,.38*j,0);
                        s.line(q.add(h),q.subtract(h),.031,s.lo,.46*s.a);
                        s.line(q.add(h),q.subtract(h),.009,s.hi,.82*s.a);
                    }
                }else{
                    var center=s.id==BANNER&&s.target!=null?s.mid(s.target):s.body;
                    for(int i=0;i<3;i++)
                        s.arc(center.add(0,-.31+.25*i,0),X,ChapterPaint.Z,.63+.022*i,.018,s.t*.14+i*2.1,2.1,13,s.hi,.66*s.a);
                    if(s.t<8)s.chips(center,7,.54,false);
                }
            }
            case BUILD->{
                if(s.id==INSIGHT) {
                    var q=s.at.lerp(s.to,.09);
                    b.flash(q,.45*s.u,s.n==41?CYAN:COPPER,s.u);
                    s.arc(q,b.right,b.up,.31*(1-.76*s.u),.017,s.t*.19,5.75,20,s.n==41?CYAN:GOLD,s.a);
                    b.star(q,.17*s.u,IVORY,s.a,s.u*3.8);
                }else s.camp.bench();
            }
            case CUT->s.ribbon(s.at,s.to,.083,.05,true);
            case PLACE->{if(s.id==BANNER)s.camp.banner();}
            case LIGHT->{
                if(s.id==BREATH){
                    if(s.actor==null||s.local)return;
                    var q=s.actor.getEyePosition(s.dt).add(s.actor.getViewVector(s.dt).scale(.68));
                    double angle=max(0,s.actor.getViewVector(s.dt).dot(b.eye.subtract(q).normalize()));
                    double alpha=s.a*pow(angle,7)*(.82+.18*sin(s.t*.63));
                    double r=clamp(q.distanceTo(b.eye)*.012,.12,.43);
                    b.star(q,r,WHITE,alpha,.18);b.flash(q,r*1.6,GOLD,alpha*.4);
                }else s.camp.bench();
            }
            case AURA->{
                var p=s.actor!=null?s.foot:s.at;
                if(s.id==RESCUE){
                    double x=s.u*5%1;
                    s.sigil(p.add(0,.04,0),.66+.23*x,4,0,s.a*(1-ease(x)));
                    s.heal(p.add(0,.21,0));
                }else if(s.id==WILD){
                    for(int j:new int[]{-1,1}){
                        var h=p.add(s.face().scale(.28*j)).add(0,.57,0);
                        b.cut(v->h.add(s.face().scale(j*.154*sin(4*v+s.t*.23))).add(0,v*.83,0).subtract(s.facing.scale(v*.41)),
                            0,1,.072,s.hi,s.lo,.76*s.a,13);
                    }
                    s.dust(p,.41,1.45,11,13,s.a*.62);
                }else if(s.id==GLOOM){if(s.local&&s.t<10)s.dust(p,.62,1.21,6,9,.36*s.a);}
                else s.dust(p,.49,1.44,11,18,.81*s.a);
            }
            case BREAK->{
                if(s.id==LAST){
                    s.sigil(s.at.add(0,.08,0),.85*out(s.t/6),6,.1,s.a);
                    s.bloom(s.body,8,.8,s.a*.71,.12);
                }
                s.chips(s.at.add(0,s.id==FALSE_TRAIL?.03:.9,0),16,1.18,s.id!=LAST);
            }
            default->{}
        }
    }
    // The thin outline is always the exact 3 × 2.14 server plane. Hold down
    // the centre detail in first person to leave the reticle unobstructed.
    void barrier(){
        var f=s.facing;var r=side(f);var q=s.foot.add(0,1.08,0).add(f.scale(.86));
        double w=1.5*out(s.t/4.5),a=s.a;
        var base=q.add(0,-1.07,0);
        double wave=(s.now*.023)%1;
        double outer=s.local?.45:1;
        for(int i=0;i<6;i++){
            double x0=(i-3)*w/3,x1=(i-2)*w/3;
            var p=base.add(r.scale(x0));var n=base.add(r.scale(x1));
            int bottom=tint(0xffaa34,.21*a*outer),top=tint(0xf6bd60,.135*a*outer);
            var u=p.add(0,2.14,0);var v=n.add(0,2.14,0);
            b.quad(p,n,v,u,bottom,bottom,top,top);
            s.line(p,n,.012,s.hi,.67*a);s.line(u,v,.013,IVORY,.83*a);
            var point=p.lerp(n,.5).add(0,(i%2==0?.33:.19),0);
            var crest=u.lerp(v,.5).add(0,-(i%2==0?.21:.35),0);
            s.panel(p,point,n,p,GOLD,.27*a*outer);s.panel(u,crest,v,u,s.lo,.21*a*outer);
            for(var h:new Vec3[]{p,n})b.line(h,point,.013,.003,GOLD,.78*a,.5*a);
            for(var h:new Vec3[]{u,v})b.line(h,crest,.015,.006,IVORY,.81*a,.4*a);
            if(i==0||i==5){
                var h=i==0?p:n;
                s.line(h,h.add(0,2.14,0),.017,IVORY,.85*a);
                b.star(h.add(0,1.07+.84*sin(s.now*.145),0),.094,GOLD,a,.07);
            }
        }
        for(int sign:new int[]{-1,1}){
            var p=q.add(r.scale(w*.758*sign));
            Vec3 L=p.subtract(r.scale(.231)),R=p.add(r.scale(.231));
            var top=p.add(0,.41,0);var tip=p.add(0,-.41,0);
            s.panel(L,p,tip,L,0xe68c27,.36*a);
            s.panel(top,R,tip,top,GOLD,.42*a);
            for(var corner:new Vec3[]{L,R}){
                s.line(top,corner,.019,GOLD,.91*a);
                s.line(corner,tip,.019,IVORY,.9*a);
            }
            b.facet(p,Y.scale(.36),.074,IVORY,s.lo,.91*a);
            for(int j:new int[]{1,-1}){
                var edge=p.add(0,.41*j,0);
                var elbow=q.add(r.scale(w*.528*sign)).add(0,.66*j,0);
                var cap=q.add(r.scale(w*.336*sign)).add(0,.66*j,0);
                b.line(edge,elbow,.018,.009,GOLD,.84*a,.94*a);
                b.line(elbow,cap,.009,.012,IVORY,.85*a,.85*a);
                b.line(cap,q.add(0,.91*j,0),.011,.023,IVORY,.84*a,.93*a);
                b.star(edge,.054,IVORY,.88*a,0);
                b.star(elbow.lerp(cap,wave),.077,GOLD,sin(PI*wave)*a,.14);
            }
        }
        if(!s.local){
            var front=q.add(f.scale(.028));
            s.arc(front,r,Y,.44,.011,PI*.5,TAU,8,GOLD,a*.62);
            s.arc(front,r,Y,.38,.015,PI*.5,TAU,8,IVORY,a*.91);
            for(int i=0;i<8;i++){
                double phi=i*PI/4;
                var dir=r.scale(cos(phi)).add(Y.scale(sin(phi)));
                var across=Y.scale(cos(phi)).add(r.scale(-sin(phi)));
                var point=front.add(dir.scale(i%2==0?.306:.168));
                var c=front.add(across.scale(.064));
                var d=front.subtract(across.scale(.064));
                s.panel(front,c,point,front,GOLD,.77*a);
                s.panel(front,d,point,front,IVORY,.86*a);
            }
            b.star(front,.117,WHITE,a,.08);
        }
    }
}
