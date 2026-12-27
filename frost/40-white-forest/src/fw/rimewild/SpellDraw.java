package fw.rimewild;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** All essential tells use world geometry, independent of the client's particle density. */
final class SpellDraw {
    static final ResourceLocation[] T={tex("solid"),tex("slash"),tex("braid"),tex("frost"),tex("whisper"),tex("ray")};
    static final int SOLID=0,SLASH=1,BRAID=2,FROST=3,WHISPER=4,RAY=5;
    static final int ICE=0x8addff,SNOW=0xeeffff,DEEP=0x377bba,MOON=0xbdcafa,GOLD=0xf5bd6d,AMBER=0xfc853c,
            VIOLET=0xc899f3,LEAF=0x7bb5aa,WOOD=0x68423a;
    static final Vec3 UP=new Vec3(0,1,0),RIGHT=new Vec3(1,0,0),Z=new Vec3(0,0,1),O=Vec3.ZERO;
    static ResourceLocation tex(String s){return Rimewild.at("textures/fx/"+s+".png");}
    static float sat(double t){return (float)Math.clamp(t,0,1);}
    static double arc(double x){return sin(PI*sat(x));}
    static Vec3 radial(double ang){return new Vec3(cos(ang),0,sin(ang));}
    static Vec3 right(Vec3 direction){
        Vec3 u=direction.cross(UP).normalize();return u.lengthSqr()<.01?RIGHT:u;
    }
    static class Ink {
        final Matrix4f model; final MultiBufferSource stream;
        VertexConsumer pen;int mat=-1;
        Ink(PoseStack.Pose p,MultiBufferSource out){model=p.pose();stream=out;}
        void texture(int style){
            if(style==mat)return;mat=style;
            pen=stream.getBuffer(RenderType.entityTranslucent(T[style]));
        }
        void vertex(Vec3 v,int rgb,int a,float u,float w){
            pen.addVertex(model,(float)v.x,(float)v.y,(float)v.z)
                .setColor(rgb>>16&255,rgb>>8&255,rgb&255,a).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tint,double alpha){
            int k=(int)(sat(alpha)*255);if(k<2)return;
            vertex(a,tint,k,0,0);vertex(b,tint,k,1,0);vertex(c,tint,k,1,1);vertex(d,tint,k,0,1);
        }
        void ribbon(Vec3 a,Vec3 b,Vec3 na,Vec3 nb,int tint,double alpha){
            quad(a.subtract(na),b.subtract(nb),b.add(nb),a.add(na),tint,alpha);
        }
        void line(Vec3 a,Vec3 b,double w,int tint,double alpha){
            if(w<.0004||alpha<.004)return;
            Vec3 q=b.subtract(a).normalize(),u=right(q).scale(w),v=q.cross(u);
            ribbon(a,b,u,u,tint,alpha);
            ribbon(a,b,v,v,tint,.83*alpha);
        }
        void band(Vec3 at,double r,double phase,double span,double width,int count,int tint,double alpha){
            if(r<=.009||alpha<.01)return;
            Vec3 q=radial(phase);
            for(int i=1;i<=count;i++){
                Vec3 b=radial(phase+span*i/count);
                ribbon(at.add(q.scale(r)),at.add(b.scale(r)),q.scale(width),b.scale(width),tint,alpha);
                q=b;
            }
        }
        void ring(Vec3 at,double r,double width,int tint,double alpha){
            band(at,r,0,2*PI,width,r>1.41?32:18,tint,alpha);
        }
        void halo(Vec3 at,Vec3 axis,double r,double width,int tint,double alpha,double start,double span){
            Vec3 x=right(axis),y=axis.normalize().cross(x),q=null;int n=max(5,(int)(span*4));
            for(int i=0;i<=n;i++){
                double angle=start+i*span/n;
                Vec3 v=x.scale(cos(angle)).add(y.scale(sin(angle)));
                if(i!=0)ribbon(at.add(q.scale(r)),at.add(v.scale(r)),q.scale(width),v.scale(width),tint,alpha);
                q=v;
            }
        }
        void crystal(Vec3 foot,Vec3 apex,double w,int a,int b,double alpha){
            if(w<.002)return;
            Vec3 d=apex.subtract(foot),x=right(d).scale(w),y=d.normalize().cross(x),q=foot.add(d.scale(.34));
            Vec3[] edge={q.add(x),q.add(y),q.subtract(x),q.subtract(y)};
            for(int i=0;i<4;i++){
                Vec3 l=edge[i],r=edge[(i+1)&3];
                quad(foot,l,r,r,b,alpha*.67);
                quad(l,apex,apex,r,i==1||i==3?b:a,alpha*(i<2?.92:.69));
            }
        }
        void star(Vec3 pos,double r,int tint,double alpha){
            line(pos.add(0,-r,0),pos.add(0,r,0),r*.145,tint,alpha);
            line(pos.add(-.71*r,0,0),pos.add(.71*r,0,0),r*.136,tint,alpha);
            line(pos.add(0,0,-.71*r),pos.add(0,0,.71*r),r*.133,tint,alpha);
        }
    }
    static void sweep(Ink ink,Denizen m,Rig.Pose historical,String plug,float t,float hit,int tint,float width){
        if(t<hit-4.3||t>hit+5.9)return;
        float start=max(hit-4.3f,t-4.14f);
        float end=min(t,hit+3.1f);
        if(end<=start)return;
        Vec3 prev=null,edge=null;
        float overall=sat((t-hit+4)/2)*sat((6+hit-t)/3);
        ink.texture(FROST);
        for(int i=0;i<=11;i++){
            float s=i/11f;
            float time=Mth.lerp(s,start,end);
            historical.exact(m.action(),time);
            Vec3 point=historical.get(plug);
            Vec3 shaft=switch(plug){
                case "bladetip"->historical.get("handR");
                case "rackL","rackR"->historical.get("muzzle");
                default->new Vec3(0,.62,0);
            };
            Vec3 taper=shaft.subtract(point).normalize().scale(width*sqrt(s)*overall);
            if(i>0){
                ink.ribbon(prev,point,edge,taper,tint,.45*s*overall);
                ink.ribbon(prev.subtract(edge.scale(.87)),point.subtract(taper.scale(.87)),edge.scale(.14),taper.scale(.14),SNOW,.93*s*overall);
            }
            prev=point;edge=taper;
        }
    }
    static void body(Denizen m,PoseStack.Pose root,MultiBufferSource out,Rig.Pose old,float dt){
        if(m.asleep()||m.on("death"))return;
        Ink ink=new Ink(root,out);
        float t=m.frame(dt),u=t-m.act().hit(),beat=m.tickCount+dt;
        String id=m.action();var rig=m.rig;
        double pulse=.67+.26*cos(beat*.293);
        if(m.copy()){
            ink.texture(WHISPER);
            for(int i=0;i<3;i++){
                Vec3 p=radial(2.094*i+beat*.102).scale(.375);
                double y=.25+(beat*.043+i*.623)%1.68;
                ink.line(p.add(0,y-.16,0),p.add(0,y+.28,0),.063,ICE,.54);
            }
        }
        switch(m.kin){
            case RUSTLE -> {
                if(m.on("bite")||m.on("leap")){
                    sweep(ink,m,old,"teeth",t,m.act().hit(),SNOW,.098f);
                    if(u<0&&u>=-5){ink.texture(RAY);ink.star(rig.get("teeth"),.19*arc((u+5)/5),ICE,.92);}
                }
                if(m.on("bury")||m.on("burrow")||m.on("leap")&&t<7){
                    double amount=m.on("bury")?sat(t/8):m.on("leap")?sat(1-t/7):1;
                    ink.texture(SOLID);
                    for(int i=0;i<8;i++){
                        Vec3 v=radial(i*.7854).scale(.26+.081*cos(beat*.58+i));
                        ink.crystal(v.add(0,.026,0),v.scale(1.43).add(0,(.14+.047*sin(i*7+beat*.67))*amount,0),.119,ICE,SNOW,amount);
                    }
                }
            }
            case SPINNER -> {
                Vec3 a=rig.get("spindle"),b=rig.get("handL"),d=rig.get("needle");
                if(m.on("weave")||m.on("thread")||m.on("bind")){
                    ink.texture(BRAID);
                    ink.line(a,b,.021,MOON,.8);ink.line(b,d,.023,ICE,.89);
                    if(m.busy()&&t>4&&t<27){
                        Vec3 goal=m.focus().subtract(m.getPosition(dt)).yRot((float)toRadians(m.yaw(dt))).add(0,.38,0);
                        double g=Rig.ease((t-4)/10);
                        double split=m.on("thread")?2.36*Rig.ease((t-10)/9):.371;
                        for(int j:new int[]{-1,1}){
                            Vec3 p=j<0?d:b;Vec3 q=p.lerp(goal.add(j*split,0,0),g);
                            ink.line(p,q,.021,ICE,sat((26-t)/6));
                        }
                    }
                }
                if(m.on("needle"))sweep(ink,m,old,"needle",t,12,GOLD,.084f);
                if(m.on("tumble")&&t<10){
                    ink.texture(FROST);for(int i=0;i<5;i++){
                        Vec3 dir=radial(i*1.257).add(0,sin(i*13)*.69,0);
                        ink.line(b.add(dir.scale(.09*t)),b.add(dir.scale(.09*t+.22)),.032,MOON,sat(1-t/10));
                    }
                }
            }
            case WINDFALL -> {
                if(m.on("sweep")||m.on("smash"))sweep(ink,m,old,"club",t,m.act().hit(),m.on("smash")?GOLD:LEAF,.24f);
                if(!m.on("core")){
                    var v=rig.get("core");
                    ink.texture(RAY);ink.star(v.add(0,0,-.056),.1+.079*pulse,ICE,m.on("stuck")?1:.54);
                }
            }
            case HUSHBELL -> {
                if(m.on("toll")||m.on("wake")||m.on("mute")){
                    Vec3 v=rig.get("note");double a=sat(t/7)*sat((8-u)/9);
                    ink.texture(WHISPER);int color=m.on("mute")?MOON:GOLD;
                    for(int j=0;j<3;j++)
                        ink.band(v.add(0,j*.087+.136,0),.42+.055*cos(t*.64+j)+.046*j,t*.113+2.09*j,4.76,.065,17,color,a*(.94-j*.19));
                    ink.texture(RAY);ink.star(v,.27*a,color,a);
                    if(m.on("toll")&&u<2){
                        // Amber vanes converge into a forward-facing brass bell mouth.
                        // A dark rim survives on a snow field at noon.
                        Vec3 point=v.add(0,.04,.32+.1*a);
                        double size=.31+.23*sat(-u/17);
                        Vec3 dir=m.focus().add(0,1.04,0).subtract(m.position()).yRot((float)toRadians(m.face())).subtract(v).normalize();
                        Vec3 across=right(dir),normal=dir.cross(across);
                        ink.texture(SOLID);
                        for(int j=0;j<4;j++){
                            double phi=1.57079633*j+u*.047;
                            ink.halo(point,dir,size,.026,WOOD,a*.88,phi,.92);
                            ink.halo(point.add(dir.scale(.009)),dir,size-.014,.019,GOLD,a,phi,.92);
                            Vec3 q=point.add(across.scale(size*cos(phi))).add(normal.scale(size*sin(phi)));
                            ink.crystal(q.subtract(dir.scale(.11)),q.add(dir.scale(.09+.079*a)),.045,AMBER,SNOW,a);
                        }
                    }
                }
            }
            case INVERSE -> {
                if(m.on("riposte"))sweep(ink,m,old,"bladetip",t,12,ICE,.162f);
                if(m.on("guard")||m.on("record")||m.on("arrow")){
                    ink.texture(RAY);var v=rig.get("glass");ink.star(v,.25*pulse,SNOW,.877);
                    if(m.on("guard")){
                        ink.texture(FROST);ink.halo(rig.get("handL").add(0,0,.071),Z,.437,.037,ICE,sat(t/5)*sat((34-t)/5),beat*.08,6.27);
                    }
                }
            }
            case SNOWOWL -> {
                if(m.on("gust")||m.on("needles")||m.on("dive")){
                    for(String wing:new String[]{"tipL","tipR"}){
                        if(!m.on("dive"))sweep(ink,m,old,wing,t,m.act().hit(),ICE,.193f);
                        if(u<0&&u>-11){
                            ink.texture(RAY);Vec3 pos=rig.get(wing);
                            ink.star(pos,.19,ICE,arc((11+u)/11));
                            ink.line(pos,pos.lerp(rig.get("beak"),.75),.068,SNOW,.77*arc((11+u)/11));
                        }
                    }
                    if(m.on("dive"))for(String foot:new String[]{"clawL","clawR"})sweep(ink,m,old,foot,t,14,GOLD,.118f);
                }
            }
            case WHITEHART -> {
                for(int i=0;i<2;i++)if(!m.lost(i)){
                    String name=i==0?"rackL":"rackR";
                    Vec3 p=rig.get(name);
                    if(m.on("antler_"+(i==0?"l":"r")))sweep(ink,m,old,name,t,18,ICE,.184f);
                    if(m.on("snag")||m.on("rush")||m.on("awaken")&&t>30){
                        ink.texture(RAY);ink.star(p,m.on("snag")?.318:.204,m.on("snag")?GOLD:ICE,pulse);
                    }
                }
                if(m.on("rage")&&u<0||m.on("trample")&&t<23){
                    double h=m.on("rage")?4.7:2.08;
                    ink.texture(FROST);
                    for(int i=0;i<9;i++)ink.band(new Vec3(0,.041,m.on("rage")?0:1.32),h-.051,i*.698+beat*.035,.443,.068,5,0xa56026,.49+.388*pulse);
                }
            }
            case PUPIL -> {
                if(m.on("lunge")||m.on("cross")||m.on("phase")||m.on("final")){
                    sweep(ink,m,old,"bladetip",t,m.act().hit(),m.on("phase")?VIOLET:ICE,.17f);
                    if(m.on("cross")||m.on("final"))sweep(ink,m,old,"bladetip",t,m.act().hit()+12,SNOW,.161f);
                }
                int bit=switch(id){case "volley"->0;case "phantoms"->1;case "phase"->2;default->-1;};
                if(bit>=0&&!m.lost(bit)&&u<0){
                    Vec3 v=rig.get("source"+bit);int color=bit==0?ICE:bit==1?SNOW:VIOLET;
                    double a=sat(t/4)*sat((bit==2?9-t:-u)/4);
                    ink.texture(RAY);ink.star(v,.318+.148*pulse,color,a);
                    ink.texture(WHISPER);ink.halo(v,new Vec3(0,1,.26),.32,.043,color,a,beat*.175,5.1);
                }
                if(m.loss()==7&&!m.on("lost")){
                    ink.texture(RAY);ink.line(rig.get("blade"),rig.get("bladetip"),.047,ICE,pulse);
                }
            }
            case SNOWHARE -> {
                if(m.on("signal")&&t>8&&t<28){
                    ink.texture(RAY);double k=arc((t-8)/20);
                    ink.star(rig.get("nose").add(0,.034,0),.082*k,GOLD,k);
                }
            }
        }
    }

    static class Bolt extends EntityRenderer<Lance>{
        Bolt(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
        @Override public ResourceLocation getTextureLocation(Lance m){return T[0];}
        @Override public void render(Lance e,float yaw,float dt,PoseStack pose,MultiBufferSource out,int light){
            var ink=new Ink(pose.last(),out);var dir=e.velocity().normalize();
            Vec3 side=right(dir),up=dir.cross(side);
            boolean feather=e.type()==Kin.SNOWOWL.ordinal(),purple=e.type()==Kin.PUPIL.ordinal();
            int color=feather?SNOW:purple?ICE:MOON;
            double power=e.fake()?.54:1;
            ink.texture(SOLID);
            ink.crystal(dir.scale(-.27),dir.scale(.21),.085,color,DEEP,power);
            if(feather){
                for(int sign:new int[]{-1,1}){
                    for(int i=0;i<3;i++){
                        Vec3 a=dir.scale(-.047-i*.101),b=a.add(side.scale(.12*sign)).add(dir.scale(-.17));
                        ink.quad(a,b,b.add(dir.scale(-.06)),a.add(dir.scale(-.062)),i==1?ICE:SNOW,power*.934);
                    }
                }
            }else{
                for(int i=0;i<3;i++){
                    double a=i*2.0944+(e.tickCount+dt)*.414;
                    Vec3 offset=side.scale(cos(a)*.098).add(up.scale(sin(a)*.098));
                    ink.crystal(offset.subtract(dir.scale(.31)),dir.scale(.064),.041,purple?ICE:VIOLET,SNOW,power);
                }
            }
            ink.texture(RAY);ink.star(O,.173,SNOW,power);
            ink.texture(SLASH);ink.line(dir.scale(.031),dir.scale(-min(.93,.27+(e.tickCount+dt)*.47)),.056,color,.81*power);
        }
    }
    static class Mark extends EntityRenderer<Scar>{
        Mark(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
        @Override public ResourceLocation getTextureLocation(Scar s){return T[0];}
        @Override public boolean shouldRender(Scar s,Frustum f,double x,double y,double z){
            return s.distanceToSqr(x,y,z)<9216&&f.isVisible(s.getBoundingBox().expandTowards(s.vector()).inflate(1.7+s.radius()));
        }
        @Override public void render(Scar s,float yaw,float dt,PoseStack stack,MultiBufferSource buffers,int light){
            Ink ink=new Ink(stack.last(),buffers);
            float t=s.t()+dt,k=t-s.waitTicks(),p=sat(k/s.activeLength()),end=sat((s.span()-t)/5);
            double r=s.radius();
            var style=s.style();Vec3 delta=s.vector();
            switch(style){
                case TRIP -> {
                    ink.texture(SOLID);
                    for(var a:new Vec3[]{O,delta}){
                        var toe=a.add(0,-.402,0);
                        ink.crystal(toe,a.add(0,.176,0),.084,DEEP,MOON,end);
                        ink.line(a.add(0,-.071,0),a.add(0,.075,0),.057,ICE,end);
                    }
                    double pulse=(.61+.28*cos(t*.64));
                    ink.texture(SOLID);
                    Vec3 last=O;
                    for(int j=1;j<=16;j++){
                        double x=j/16.;
                        Vec3 here=delta.scale(x).add(0,-sin(PI*x)*(k<0?.21*sat(-k/11):.014),0);
                        ink.line(last.add(0,-.012,0),here.add(0,-.012,0),.021,k<0?0x685288:0x366396,end*.83);
                        ink.line(last,here,.014,k<0?MOON:ICE,end*.98);last=here;
                    }
                    ink.texture(RAY);
                    for(int i=0;i<4;i++){
                        Vec3 here=delta.scale((i*.25+t*.03)%1);
                        ink.star(here,.096*pulse,k<0?GOLD:SNOW,end);
                    }
                }
                case KNOT,BRIAR,QUAKE -> {
                    boolean knot=style==Scar.Kind.KNOT,quake=style==Scar.Kind.QUAKE;
                    int main=knot?MOON:quake?GOLD:ICE,low=knot?0x64508a:quake?WOOD:0x365966;
                    Vec3 centre=O.add(0,.033,0);
                    if(k<4){
                        ink.texture(FROST);
                        for(int i=0;i<7;i++){
                            double phi=2*PI*i/7;
                            ink.band(centre,r*(.895+.032*cos(k*.73)),phi+t*.035,.62,.041,5,main,sat((t+1)/4)*sat((4-k)*.35));
                            Vec3 a=radial(phi).scale(r*.72);
                            ink.line(centre.add(a),centre.add(a.scale(.17)),.041,low,.97);
                            Vec3 tip=centre.add(a.scale(1.09));
                            Vec3 fork=right(a.normalize()).scale(r*.149);
                            ink.line(tip.add(fork),centre.add(a.scale(.56)),.029,low,.93);
                        }
                    }
                    double weight=Rig.ease((k+(quake?1:2.7f))/3.5f)*(1-Rig.ease((p-.32f)/.68f));
                    if(weight>.01){
                        ink.texture(SOLID);
                        for(int i=0;i<7;i++){
                            Vec3 a=radial(4.488*i+.32).scale(r*(i==0?.07:.74));
                            double h=(quake?.51:knot?.89:1.26)*weight*(.92+.19*cos(2*i));
                            Vec3 foot=a.add(0,.011,0);
                            Vec3 tip=a.scale(.48).add(0,h,0);
                            ink.crystal(foot,tip,(.087+r*.051)*sqrt(weight),low,main,end);
                            Vec3 point=foot.lerp(tip,.68);
                            ink.crystal(point,tip.add(a.scale(.39)).add(0,.16*weight,0),.052*weight,main,SNOW,end);
                        }
                        if(knot){
                            ink.texture(BRAID);
                            for(int i=0;i<3;i++)ink.band(new Vec3(0,.174+.15*i,0),.54*weight,.3*t+i*2.1,4.88,.038,18,MOON,end);
                        }
                    }
                }
                case NOTE,GUST -> {
                    Vec3 v=delta.scale(p),d=delta.normalize();
                    boolean note=style==Scar.Kind.NOTE;int tint=note?GOLD:ICE;
                    double w=s.waveWidth(k);
                    end=max(end,.66f);
                    ink.texture(SOLID);
                    int bevel=note?0x995025:0x345f89;
                    for(int i=0;i<4;i++){
                        double ph=i*1.5707963+t*.141;
                        ink.halo(v,d,w,.027,bevel,end*.78,ph,1.15);
                        ink.halo(v.add(d.scale(.012)),d,w-.021,.019,tint,end*.98,ph,1.06);
                    }
                    ink.texture(WHISPER);
                    for(int i=0;i<3;i++){
                        Vec3 middle=v.subtract(d.scale(.241*i));
                        double scale=w*(1-.15*i);
                        ink.halo(middle,d,scale,.076,tint,(.82-i*.177)*end,t*.15+i,5.417);
                        ink.halo(middle,d,scale+.03,.022,SNOW,.74*end,t*.15+i,2.38);
                    }
                    Vec3 across=right(d),u=d.cross(across);
                    ink.texture(SLASH);
                    for(int i=0;i<(note?7:13);i++){
                        double phi=i*2.386+.086*t;
                        Vec3 a=across.scale(cos(phi)*w).add(u.scale(sin(phi)*w));
                        Vec3 head=v.add(a.scale(.69+.26*cos(i*63)));
                        ink.line(head,head.subtract(d.scale(note?.26:.94)),.046,i%2==0?SNOW:tint,end);
                    }
                }
                case CALL,SILENCE -> {
                    boolean quiet=style==Scar.Kind.SILENCE;
                    ink.texture(WHISPER);
                    for(int i=0;i<(quiet?3:2);i++){
                        double u=quiet?1-(p*2.54+i*.333)%1:sat((p-.097*i)*1.13);
                        double size=r*u;
                        for(int j=0;j<7;j++)ink.band(new Vec3(0,.13*i+.25*cos(j*2.47+t*.12),0),size,j*.898+p,.68,.054,5,quiet?MOON:GOLD,
                            (quiet?.34:.61)*sin(u*PI)*end);
                    }
                    if(quiet){
                        for(int i=0;i<8;i++){
                            Vec3 q=radial(i*.7854+t*.027);
                            double h=sin(i*41.76+t*.112);
                            ink.line(q.scale(1.07).add(0,h,0),q.scale(.19).add(0,h*.4,0),.055,MOON,.59*end);
                        }
                    }
                }
                case TRANSIT,ICE,CROWN -> {
                    boolean phase=style==Scar.Kind.TRANSIT;
                    ink.texture(FROST);
                    ink.band(O.add(0,.038,0),r,t*.14,PI*1.854,.053,25,phase?VIOLET:ICE,end);
                    ink.texture(SOLID);
                    for(int i=0;i<6;i++){
                        double a=t*.119+1.047*i;
                        Vec3 v=radial(a).scale(.81*r).add(0,.05+(i%3)*.127+t*.03,0);
                        ink.crystal(v,v.add(0,.17+.12*cos(a*3),0),.057,phase?VIOLET:DEEP,SNOW,end);
                    }
                }
                case FOOT -> {
                    ink.texture(SOLID);Vec3 across=right(delta);Vec3 f=delta.normalize();
                    for(int sign:new int[]{-1,1}){
                        Vec3 foot=across.scale(sign*.13);
                        ink.crystal(foot,foot.add(across.scale(sign*.12)).add(0,.14*arc(p),0),.092,SNOW,ICE,end);
                        ink.line(foot,foot.subtract(f.scale(.23)),.033,SNOW,end);
                    }
                }
                case POUND -> {
                    ink.texture(FROST);
                    for(int i=0;i<12;i++){
                        Vec3 a=radial(i*.5236);
                        double q=(.89+.08*sin(i*12))*r*sqrt(p);
                        ink.band(O.add(0,.06,0),q,i*.5236,.46,.101,4,SNOW,end);
                        ink.line(a.scale(q).add(0,.24*arc(p),0),a.scale(q*.78).add(0,.031,0),.051,ICE,end);
                    }
                }
            }
        }
    }
}
