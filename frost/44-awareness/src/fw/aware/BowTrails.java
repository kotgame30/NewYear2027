package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static fw.aware.BowSignal.*;
import static northatlas.ArcherySkills.*;

/** All world-space details share one depth-tested batch. Sizes are in blocks.
 * Stitched sights are local. Actual shafts follow the tracked projectile. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class BowTrails {
    private static final Vec3 Z=new Vec3(0,0,1);
    private static final double TAU=2*PI;
    static Vec3 radial(Vec3 a,Vec3 b,double t){return a.scale(cos(t)).add(b.scale(sin(t)));}
    static void arc(SteelPaint b,Vec3 c,Vec3 u,Vec3 v,double r,double start,double turn,double width,int hue,double power,int n){
        if(power<.01||r<.001)return;
        Vec3 last=c.add(radial(u,v,start).scale(r));double a=0;
        for(int i=1;i<=n;i++){
            double t=i/(double)n,c1=sin(PI*t);
            var next=c.add(radial(u,v,start+turn*t).scale(r));
            b.line(last,next,width*(.2+.8*a),width*(.2+.8*c1),hue,power*a,power*c1);
            last=next;a=c1;
        }
    }
    static void tail(SteelPaint b,BowSignal s,float dt,double now){
        var m=Minecraft.getInstance();
        if(!(m.level.getEntity(s.actor()) instanceof AbstractArrow a)||a.isRemoved()
            ||ArrowFlight.access(a).frosteye$lodged()||a.isInvisibleTo(m.player))return;
        Vec3 v=a.getDeltaMovement(),at=a.getPosition(dt);
        if(v.lengthSqr()<.025||at.distanceToSqr(b.eye)>64*64||at.distanceToSqr(b.eye)<.68||BowSight.obscured(b.eye,at,now))return;
        Vec3 axis=v.normalize();
        double len=min(s.at().distanceTo(at),min(v.length()*(s.mode()==RAIN?3.5:2.08),s.mode()==PIERCE?5.4:s.mode()==RAIN?4.6:4.2));
        if(len<.2)return;
        // Avoid projecting a line from inside the camera's near plane.
        double along=at.subtract(b.eye).dot(axis);
        if(along>0&&at.subtract(axis.scale(along)).distanceToSqr(b.eye)<1.9)
            len=min(len,along-1.42);
        if(len<.32)return;
        Vec3 tip=at.subtract(axis.scale(.11)),back=at.subtract(axis.scale(len));
        int hue=BowRig.light(s.mode());
        double strength=s.mode()==0?.64:s.mode()==RAIN?.99:.97;
        double w=(.012+.0005*min(28,b.eye.distanceTo(at)))*ease((b.eye.distanceTo(at)-.76)/3.)*(s.mode()==PIERCE?1.26:1);
        if(s.mode()==RAIN){
            w*=1.83;
            // Cool edge against daylight snow, warm broadhead against trees.
            b.line(back,tip,0,w*1.52,0x263855,.04,.96);
            b.facet(tip,axis.scale(.55),.087,IVORY,0x76511d,.96);
            b.line(back,tip,0,w*4.4,hue,.03,.35);
            b.star(tip,.14,GOLD,.93,.12*now);
            b.line(tip.add(axis.scale(-.34)),tip,.021,.033,GOLD,.78,.96);
        }else if(s.mode()!=0){
            w*=1.37;
            b.line(back,tip,0,w*1.7,0x1e3146,.08,.91);
        }
        b.line(back,tip,0,3.8*w,hue,0,.24*strength);
        b.line(back,tip,.05*w,w,hue,.03,.87*strength);
        b.line(back.lerp(tip,.39),tip,.1*w,w*.47,WHITE,.07,.95*strength);
        if(s.mode()==0)return;
        b.star(tip,.061,hue,strength*.87,now*.1);
        if(at.distanceToSqr(b.eye)>9&&(s.mode()==PIERCE||s.mode()==LURE||s.mode()==RAPID)){
            Vec3 u=side(axis),r=u.cross(axis);
            for(int i:new int[]{1,-1}){
                Vec3 end=tip;
                for(int j=1;j<=9;j++){
                    double f=j/9.,radius=.11*sin(PI*f);
                    Vec3 pt=tip.lerp(back,f).add(radial(u,r,f*4.86+now*.36).scale(radius*i));
                    b.line(end,pt,.011,.010,hue,.68*(1-f),.49*(1-f));end=pt;
                }
            }
        }
    }
    static void ripple(SteelPaint b,BowSignal s,double t,double u){
        var pos=s.at().add(0,.075,0);double power=1-ease((u-.35)/.65);
        int hue=BowRig.light(LURE);
        if(t<10)b.plume(pos,Y,t,s.actor(),9,.86,hue,GREEN,true);
        // The call is an expanding wave at the strike point, never a line to the listener.
        for(int j=0;j<3;j++){
            double p=(t-j*5)/21.;
            if(p<0||p>=1)continue;
            double radius=.07+out(p)*1.83,glow=sin(p*PI)*power;
            Vec3 at=pos.add(0,p*(.68+j*.33),0);
            for(int k=0;k<3;k++){
                double a=k*TAU/3+.066*t+j*1.1;
                arc(b,at,X,Z,radius,a,2.01,.042,0x0d6258,.93*glow,10);
                arc(b,at,X,Z,radius,a,2.01,.011,IVORY,glow,10);
            }
            for(int k:new int[]{-1,1}){
                Vec3 middle=pos.add(0,.48,0);
                double wave=.22+j*.22+.22*p;
                arc(b,middle,b.right.scale(k),b.up,wave,-.91,1.82,.049,0x123531,glow,11);
                arc(b,middle,b.right.scale(k),b.up,wave,-.91,1.82,.025,hue,glow,11);
            }
        }
        b.star(pos,.23*power,IVORY,.9*power,.5*t);
        b.line(pos,pos.add(0,.75*power,0),.035,.001,hue,.96*power,0);
    }
    static void impact(SteelPaint b,BowSignal s,double t,double u){
        var axis=s.other().normalize();
        boolean stone=s.kind()==MISSED,head=s.kind()==HEAD;
        var normal=stone&&s.mode()==RAIN?Vec3.atLowerCornerOf(net.minecraft.core.Direction.from3DDataValue(s.value()).getNormal()):
                stone?axis:axis.reverse();
        double power=1-ease((u-.085)/.65);
        var at=s.at().add(normal.scale(.025));
        int hue=head?GOLD:BowRig.light(s.mode()),shade=head?RUST:s.mode()==RAIN?BLUE:0x266896;
        if(stone&&s.mode()==RAIN){
            // The broadhead has struck the *real* surface. The vane trembles
            // against its direction of travel, then sheds light into the snow.
            double q=1-ease((u-.38)/.62),spec=sin(PI*sat(t/3.2));
            Vec3 shaft=axis.reverse(),cross=side(shaft);
            Vec3 quill=at.add(shaft.scale(.79-.21*ease(t/1.35)))
                         .add(cross.scale(.068*sin(t*3.4)*exp(-t*.46)));
            b.line(at,quill,.016,.018,0x263855,.86*q,.93*q);
            b.line(at,quill,.006,.007,0xf2bd68,.87*q,.94*q);
            Vec3 base=at.lerp(quill,.69);
            for(int sign:new int[]{-1,1}){
                Vec3 rim=quill.add(cross.scale(.047*sign));
                b.line(base,rim,.006,.023,sign>0?0xd5ecf7:0x507bc0,.87*q,.96*q);
                b.line(quill,rim,.006,.013,IVORY,.83*q,.93*q);
            }
            b.star(quill,.068+.073*spec,IVORY,q*(.35+.57*spec),.25*t);
            b.plume(at,normal,t,s.actor(),8,.86,IVORY,0xd78e33,false);
            var side=side(normal); var lift=normal.cross(side);
            double f=out(t/8),r=.085+.34*f;
            for(int j=0;j<2;j++)
                arc(b,at,side,lift,r,j*PI+f*.9,2.77,.018,0x5088ae,power,9);
            b.flash(at,.19,power>.55?WHITE:GOLD,power*.72);
            return;
        }
        double size=stone?.66:head?1.1:.89;
        b.plume(at,normal,t,s.actor()+s.value()*53,stone?6:head?17:11,size,hue,shade,s.mode()==PIERCE);
        if(power<.01)return;
        if(!stone&&s.mode()!=0){
            // Short follow-through behind an actual impact. Never extend
            // past it, even when the network removed the projectile first.
            double dist=at.distanceTo(b.eye);
            double l=min(3.35,max(.0,dist-.57));
            Vec3 start=at.add(normal.scale(l));
            b.line(start,at,0,.045,0x1f3552,0,power*.76);
            b.line(start,at,0,.032,hue,0,power);
            b.line(start,at,0,.015,IVORY,0,power);
        }
        b.flash(at,.45*size,hue,.49*power);
        b.star(at,(.21+.18*power)*size,IVORY,.93*power,.28+.06*t);
        if(head||s.mode()==PIERCE){
            double r=(.125+.31*out(u*2.7))*size;
            for(int j=0;j<4;j++){
                double angle=j*PI*.5+t*.071;
                arc(b,at,b.right,b.up,r,angle,.98,.014,hue,power,7);
                b.facet(at.add(radial(b.right,b.up,angle+.49).scale(r)),radial(b.right,b.up,angle+.49).scale(.11),.027,IVORY,hue,power);
            }
        }
    }
    static void gust(SteelPaint b,BowSignal s,double t,double u){
        Vec3 v=s.other().normalize(),r=side(v),lift=r.cross(v).normalize();
        double power=1-ease((u-.13)/.68);
        for(int j=0;j<2;j++){
            double f=sat((t-1.42*j)/9.);
            if(f<=0||f>=1)continue;
            Vec3 at=s.at().add(v.scale(.13+s.value()*out(f)));
            for(int k=0;k<3;k++){
                double angle=k*TAU/3+t*.09;
                arc(b,at,r,lift,.17+out(f)*.49,angle,1.81,.035,0x6799ab,power*.69,9);
                arc(b,at,r,lift,.17+out(f)*.49,angle,1.81,.018,IVORY,power,9);
            }
        }
    }
    static void staple(SteelPaint b,BowSignal s,double t,double u){
        Vec3 axis=s.other().normalize(),side=side(axis),up=side.cross(axis).normalize();
        var c=s.at().add(axis.scale(.04));
        double power=(1-ease((u-.6)/.4));
        for(int j=0;j<4;j++){
            double a=TAU*(j+.5)/4;
            var d=radial(side,up,a);
            Vec3 tip=c.add(d.scale(.62+.25*(1-out(t/5))));
            b.star(tip,.10,GOLD,power,.28);
            b.facet(tip,d.scale(-.23),.056,GOLD,RUST,power);
            b.line(c.add(d.scale(.12)),tip,.003,.022,0xf6c783,.12,power*.72);
        }
        for(int sign:new int[]{-1,1}){
            Vec3 a=c.add(side.scale(.43*sign));
            Vec3 z=c.add(s.other().scale(.9)).add(side.scale(.20*sign));
            Vec3 edge=c.add(s.other()).add(side.scale(.42*sign));
            b.line(a,edge,.028,.018,INK,power*.71,power*.44);
            b.line(a,edge,.015,.013,GOLD,power*.91,power*.83);
            b.facet(edge,side.scale(.29*sign),.064,IVORY,RUST,power);
            b.line(a,z,.016,.011,INK,power*.71,power*.44);
            b.line(a,z,.009,.006,GOLD,power,power*.49);
        }
        if(t<12)b.plume(c,axis,t,s.actor(),10,.94,IVORY,RUST,false);
    }

    static void stain(SteelPaint b,BowSignal s,double t,double u){
        Vec3 heading=s.other().lengthSqr()<.8?Z:s.other(),side=side(heading);
        int seed=s.actor()+(int)(s.at().x*313+s.at().z*31);
        double fade=(1-ease((u-.61)/.39))*ease((t+.6)*.61);
        if(fade<.025||s.at().distanceToSqr(b.eye)>32*32)return;
        for(int i=0;i<4;i++){
            int k=seed+171*i;
            Vec3 centre=s.at().add(0,.006,0).add(heading.scale(.06*i-.06)).add(side.scale((noise(k)-.5)*.24));
            double r=(i==0?.071:.016+noise(k+8)*.026)*(.84+.16*fade);
            Vec3 a=side.scale(r),h=heading.scale(r*.71);
            int dark=tint(0x67142c,fade*.95),red=tint(0xb72d31,fade*.91);
            b.quad(centre.add(a),centre.add(h.scale(1.7)),centre.subtract(a),centre.subtract(h),dark,red,red,dark);
            b.quad(centre.add(a.scale(.6)).add(h.scale(.5)),centre.add(h.scale(1.9)),centre.subtract(a.scale(.5)).add(h.scale(.72)),centre,red,dark,red,dark);
        }
    }
    static void anchor(SteelPaint b,Vec3 at,Vec3 axis,double power){
        var side=side(axis);Vec3 lift=axis.cross(side).normalize();
        for(int j=0;j<4;j++){
            double f=j*PI*.5;
            arc(b,at,side,lift,.116,f,1.43,.026,INK,power,5);
            arc(b,at,side,lift,.116,f,1.43,.012,GOLD,power,5);
        }
        b.star(at,.062,IVORY,power,.8);
    }
    static Vec3 sag(Vec3 start,Vec3 span,double u,double t,double snap){
        double y=sin(PI*u)*(-.015-.042*exp(-t*.23)*sin(t*1.6)+snap*u*sin(PI*u));
        return start.add(span.scale(u)).add(0,y,0);
    }
    static void cord(SteelPaint b,BowSignal s,double t,double u){
        var a=s.at();var span=s.other();double power=1-ease((u-.97)/.03);
        if(s.kind()==FIRST){
            anchor(b,a,span,power);
            double p=.5+.5*sin(t*.24);
            arc(b,a,side(span),Y,.18+.06*p,.09*t,TAU-.08,.012,IVORY,.67,22);
            return;
        }
        if(span.lengthSqr()<.003){b.plume(a,Y,t,s.actor(),5,.76,GOLD,COPPER,false);return;}
        boolean torn=s.kind()!=STRING;
        double split=torn&&s.value()>0?min(.996,max(.004,s.value()*.0001)):.5;
        Vec3 z=a.add(span),centre=a.lerp(z,split);
        if(torn){
            power=1-ease((u-.17)/.84);
            boolean snared=s.kind()==CAUGHT;
            b.plume(centre,Y,t,s.actor(),snared?21:8,snared?1.18:.8,GOLD,COPPER,false);
            if(snared){
                for(int i=0;i<3;i++){
                    double r=.46-.32*ease(u*.97);
                    arc(b,centre.add(0,.34*i-.39+.14*ease(3*u),0),X,Z,r,.783*i+t*.36,4.72,.026,COPPER,power,19);
                }
            }
        }
        Vec3 axis=span.normalize();
        for(int i=0;i<2;i++){
            Vec3 origin=i==0?a:z,v=centre.subtract(origin);
            anchor(b,origin,axis,power);
            double shrink=torn?1-ease(1.56*u):1;
            var last=origin;
            for(int j=1;j<=16;j++){
                double f=j/16.;
                Vec3 end=sag(origin,v.scale(shrink),f,t,torn?(i==0?.6:-.6)*sin(PI*u):0);
                if(torn)end=end.add(0,-.44*u*u*f,0);
                b.line(last,end,.019,.019,0x38212a,.82*power,.82*power);
                b.line(last,end,.009,.009,j%2==0?0xf9bd65:0xc7713f,power,power);
                last=end;
            }
        }
        if(!torn){
            double f=(t%42)/42;
            b.star(a.lerp(z,f),.071,GOLD,sin(PI*f)*.9,.26*t);
            if(t<12)b.plume(centre,Y,t,s.actor(),6,.66,GOLD,COPPER,false);
        }
    }
    static void salute(SteelPaint b,BowSignal s,double t){
        if(t<8.95)return;
        double f=t-8.95;
        var axis=s.other().multiply(1,0,1).normalize();
        Vec3 base=s.at().add(axis.scale(.46)).add(0,.43,0);
        Vec3 high=base.add(0,min(8.7,1.68*f),0),low=base.add(0,max(0,(f-4.1)*1.48),0);
        if(f<7&&high.y>low.y){
            b.line(low,high,.015,.11,0x85c7ff,0,.54);
            b.line(low,high,0,.037,IVORY,.13,1);
            b.star(high,.23,WHITE,1,.22*t);
        }
        if(f>4.7){
            var apex=base.add(0,8.7,0);
            b.plume(apex,Y,f-4.7,s.actor(),23,1.38,0xc0eaff,GOLD,true);
            b.flash(apex,.84,0x88ccff,.67*(1-ease((f-4.7)/5)));
        }
    }
    static void shadow(SteelPaint b,BowSignal s,double t,double u){
        var at=s.at();
        double v=ease(u),power=ease((t+.6)/2)*(.67+.33*v);
        double r=.17+.16*v;
        // A small dark feather closes into a point; light rim is visible on stone too.
        int inner=tint(0x171831,.67*power),edge=tint(0x263344,.04*power);
        Vec3 last=at.add(X.scale(r*1.16));
        for(int i=1;i<=14;i++){
            Vec3 p=at.add(radial(X,Z,TAU*i/14).scale(r*1.16));
            b.quad(at,last,p,at,inner,edge,edge,inner);
            last=p;
        }
        Vec3 f=s.other().multiply(1,0,1).normalize();
        var side=side(f);
        b.line(at.add(f.scale(-.38+.23*v)),at.add(f.scale(.12+.08*v)),.026,.009,0x1f2443,power,power);
        for(int j:new int[]{1,-1}){
            b.line(at.add(f.scale(-.33+.21*v)).add(side.scale(j*.084)),at.add(f.scale(-.13+.095*v)),.018,.012,0x17223f,power,power);
            double angle=1.0-v+j*PI;
            arc(b,at,X,Z,.33-.13*v,angle,2.83,.026,0x26314f,power,9);
            arc(b,at,X,Z,.33-.13*v,angle,2.83,.013,v>.69?GOLD:0xabdcff,power,9);
        }
        if(v>.5){
            b.line(at,at.add(0,.22,0),.033,.001,0x67452b,power,0);
            b.line(at,at.add(0,.20,0),.019,.001,GOLD,power,0);
        }
        if(v>.66)b.star(at,.15,GOLD,(v-.66)*2.8,.66);
    }

    static final int DIVISIONS=80;
    static final java.util.Map<BowSignal,Vec3[]> rims=new java.util.WeakHashMap<>();
    static Vec3[] terrain(BowSignal s){
        var m=Minecraft.getInstance();
        Vec3[] r=new Vec3[DIVISIONS];
        for(int i=0;i<r.length;i++){
            Vec3 a=s.at().add(radial(X,Z,TAU*i/r.length).scale(s.value()<70?3:5));
            var hit=m.level.clip(new ClipContext(a.add(0,3.8,0),a.add(0,-3.6,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m.player));
            if(hit.getType()==HitResult.Type.BLOCK)r[i]=hit.getLocation().add(0,.034,0);
        }
        return r;
    }
    static void weather(SteelPaint b,BowSignal s,double t,double u){
        Vec3[] rim=rims.computeIfAbsent(s,BowTrails::terrain);
        double show=ease(t/5)*(1-ease((u-.90)/.10));
        for(int i=0;i<DIVISIONS;i++){
            var a=rim[i];var z=rim[(i+1)%DIVISIONS];
            // Leave an honest gap over ledges instead of bridging empty air.
            if(a==null||z==null||abs(z.y-a.y)>.21||i%10==8)continue;
            double pulse=pow(max(0,cos(TAU*i/20-.23*t)),5);
            double intensity=show*(.53+.47*pulse);
            b.line(a,z,.037,.037,0x263855,intensity*.86,intensity*.86);
            b.line(a,z,.018,.018,0xa9d7ff,intensity,intensity);
            if(i%10==0){
                Vec3 toward=s.at().subtract(a).multiply(1,0,1).normalize();
                b.facet(a,toward.scale(.36),.076,GOLD,0x7d461e,show);
                b.star(a,.076+pulse*.11,IVORY,show*.92,.12*t);
            }
        }
        if(t<14){
            double f=out(t/14);
            var centre=s.at().add(0,.07,0);
            for(int j=0;j<5;j++){
                double angle=j*TAU/5+.7*f;
                arc(b,centre,X,Z,.24+3.1*f,angle,1.14,.026,0x94cfff,(1-f)*.94,8);
            }
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||BowView.cues.isEmpty()&&
           (BowView.rank(ARC)==0||!mc.player.isUsingItem()||!Archery.bow(mc.player.getUseItem())))return;
        var b=new SteelPaint(e);
        double time=BowView.clock();
        float dt=mc.getTimer().getGameTimeDeltaPartialTick(false);
        BowSight.guide(b,dt,time);
        for(var c:BowView.cues){
            BowSignal s=c.signal();
            double t=time-c.start(),u=t/c.life();
            if(t<0||u>=1||s.at().distanceToSqr(b.eye)>72*72)continue;
            if(s.kind()!=NOTCH&&s.kind()!=WEATHER&&BowSight.obscured(b.eye,s.at(),time))continue;
            switch(s.kind()){
                case NOTCH->tail(b,s,dt,time);
                case HEAD,IMPACT,MISSED->impact(b,s,t,u);
                case PUSH->gust(b,s,t,u);
                case PINNED->staple(b,s,t,u);
                case FIRST,STRING,CUT,CAUGHT->cord(b,s,t,u);
                case BLOOD->stain(b,s,t,u);
                case WHISTLE->ripple(b,s,t,u);
                case SALUTE->salute(b,s,t);
                case WEATHER->weather(b,s,t,u);
                case SHADOW->shadow(b,s,t,u);
            }
        }
        b.finish(e);
    }
}
