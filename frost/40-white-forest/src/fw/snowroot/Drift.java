package fw.snowroot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static java.lang.Math.*;
import static fw.snowroot.Snowroot.*;

/** Local motes, transmitted light, glints on working parts and ripples. One depth-tested pass, no entities. */
@EventBusSubscriber(modid=Snowroot.ID, value=Dist.CLIENT)
public final class Drift {
    static final int SKY=0x9FE5FF,MILK=0xC5F5FF,BLOOM=0xE2BAFF,WARM=0xFFE5AB;
    static Vec3 eye,right,up;
    static double time;
    static BufferBuilder buf;
    static int n;
    static double rand(int i){int z=i*18839239+12411;z^=z>>>14;z*=0x5bd1e995;z^=z>>>16;return (z&65535)/65536.;}
    static double fract(double d){return d-floor(d);}
    static void put(double x,double y,double z,int rgb,double a){
        int alpha=(int)max(0,min(255,round(a)));
        buf.addVertex((float)(x-eye.x),(float)(y-eye.y),(float)(z-eye.z)).setColor((alpha<<24)|rgb);n++;
    }
    static void put(Vec3 p,int rgb,double a){put(p.x,p.y,p.z,rgb,a);}
    static void sprite(double x,double y,double z,double w,double h,int rgb,double a,double r){
        if(a<.8)return;
        double dx=eye.x-x,dy=eye.y-y,dz=eye.z-z;
        double dd=dx*dx+dy*dy+dz*dz;
        if(dd<1.6||dd>2350)return;
        double s=sin(r),c=cos(r);
        double ax=(right.x*c+up.x*s)*w,ay=(right.y*c+up.y*s)*w,az=(right.z*c+up.z*s)*w;
        double bx=(up.x*c-right.x*s)*h,by=(up.y*c-right.y*s)*h,bz=(up.z*c-right.z*s)*h;
        put(x-ax-bx,y-ay-by,z-az-bz,rgb,a);put(x+ax-bx,y+ay-by,z+az-bz,rgb,a);
        put(x+ax+bx,y+ay+by,z+az+bz,rgb,a);put(x-ax+bx,y-ay+by,z-az+bz,rgb,a);
    }
    static void glow(double x,double y,double z,double r,int k,double opacity){
        for(int i=1;i<=9;i++){
            double f=i/9.,w=r*(.042+f*f);
            sprite(x,y,z,w,w,k,opacity*pow(1.13-f,2)*.34,.9*i);
        }
    }
    static boolean near(double x,double y,double z,double r){return eye.distanceToSqr(x,y,z)<r*r;}
    // Feathered shafts are built from translucent strips with a continuously tapered base and zero opacity at the edges.
    static void shaft(double x,double y,double z,double dx,double dy,double dz,double sw,double width,int rgb,double a){
        if(!near(x+dx*.5,y+dy*.5,z+dz*.5,49))return;
        Vec3 base=new Vec3(x,y,z),axis=new Vec3(dx,dy,dz);
        Vec3 side=axis.cross(eye.subtract(base)).normalize();
        double nearest=eye.distanceTo(base.add(axis.scale(Math.clamp(eye.subtract(base).dot(axis)/axis.lengthSqr(),0,1))));
        if(nearest<1)return;
        a*=Math.clamp((nearest-1)/5,0,1);
        for(int j=0;j<20;j++){
            double u=(j-10)*.10,v=u+.1;
            double m=pow(1-u*u,2),b=pow(1-v*v,2);
            for(int t=0;t<3;t++){
                double f=t==0?0:t==1?.18:.61,g=t==0?.18:t==1?.61:1;
                double r1=sw+(width-sw)*f,r2=sw+(width-sw)*g;
                Vec3 p=base.add(axis.scale(f)),q=base.add(axis.scale(g));
                double l1=a*(1-f)*(1-f),l2=a*(1-g)*(1-g);
                put(p.add(side.scale(u*r1)),rgb,l1*m);
                put(p.add(side.scale(v*r1)),rgb,l1*b);
                put(q.add(side.scale(v*r2)),rgb,l2*b);
                put(q.add(side.scale(u*r2)),rgb,l2*m);
            }
        }
        for(int i=0;i<38;i++){
            double q=fract(rand(i+21)+time*(.00091+.00083*rand(70+i))),g=i*13.47+q*3+time*.012;
            Vec3 v=base.add(axis.scale(q)).add(side.scale((rand(i+432)*2-1)*(sw+(width-sw)*q)*.86));
            double r=.014+.025*rand(i+82);
            sprite(v.x+.4*sin(g),v.y,v.z+.27*cos(g),r,r*.75,MILK,135*sin(q*PI)*pow(sin(g*1.13),2),g);
        }
    }
    static void beam(double x,double y,double z,double dx,double dy,double dz,double size,int k){
        if(!near(x+dx*.35,y+dy*.42,z+dz*.35,46))return;
        shaft(x,y,z,dx,dy,dz,size*.93,size*3.1,k,69);
        shaft(x+.35*size,y-.12,z-.62*size,dx,dy*.94,dz,.24*size,.52*size,MILK,65);
        shaft(x-.39*size,y-.05,z+.23*size,dx,dy*1.1,dz,.14*size,.48*size,MILK,27);
        glow(x,y-.05,z,size*2.15,k,113);
    }
    static void petalGarden(){
        if(!near(192,65,-117,44))return;
        for(int j=0;j<176;j++){
            double q=fract(time*(.0011+.0017*rand(j+1))+rand(54+j)),angle=j*28.5+time*.037;
            double x=197.13-21*rand(j+678)+2.81*sin(j+q*3.22);
            double z=-104.6-22.1*rand(j+44)+1.19*cos(j+q*6.37);
            double y=63+8.5*(1-q)+1.62*rand(j*7);
            double f=.031+.052*rand(j+50),a=165*sin(PI*q);
            sprite(x,y,z,f,f*(.22+.61*abs(sin(angle))),j%4==0?MILK:BLOOM,a,angle*.53);
        }
    }
    static void ripple(double x,double y,double z,double r,int rgb,double a){
        int size=34;
        for(int j=0;j<size;j++){
            double t=PI*2*j/size,t1=t+PI*2/size;
            if(sin(t*4+time*.035)<-.55)continue;
            double w=.027+r*.018;
            put(x+r*cos(t),y,z+r*sin(t),rgb,a);
            put(x+r*cos(t1),y,z+r*sin(t1),rgb,a);
            put(x+(r+w)*cos(t1),y,z+(r+w)*sin(t1),rgb,0);
            put(x+(r+w)*cos(t),y,z+(r+w)*sin(t),rgb,0);
        }
    }
    static void spring(){
        if(!near(-67.5,118,-114,42))return;
        for(int i=0;i<44;i++){
            double q=fract(time*.006+rand(i+38));
            double x=-67.5+.14*sin(i*13.4+q*4),z=-113.925+.08*cos(i*3.27);
            sprite(x,135-31.86*q,z,.018,.062,MILK,148*sin(q*PI),.02);
        }
        for(int i=0;i<3;i++){
            double q=fract(time*.013+i/3.);
            ripple(-67.5,103.031,-113.92,.1+2.55*q,MILK,190*pow(1-q,1.35));
        }
        glow(-67.5,103.15,-113.91,2.4,SKY,94);
    }
    static void wind(){
        if(!near(-16,142,-86,32))return;
        double a=value(Minecraft.getInstance().level,"harp")/15.;
        for(int i=0;i<78;i++){
            double q=fract((.0035+.002*rand(i+56))*time+rand(i*2));
            double y=141.9+3.68*rand(i+360)+.34*sin(6.6*q+i*.43);
            double z=-82.63-5.22*rand(i+42)+.72*sin(8*q+i);
            double w=.037+.088*rand(i+1);
            sprite(-2.44-23.64*q,y,z,w,.012+i%3*.006,MILK,(58+69*a)*sin(PI*q),.037*sin(q*5+i));
        }
    }


    static final String[] steps={"dawn","crown","night"};
    static final double[][] points={{82.27,9.39,138.33},{76.07,11.81,140.26},{70.34,8.90,138.32}};
    static void stars(){
        if(!near(76,8,138,37))return;
        int n=0;
        var w=Minecraft.getInstance().level;
        for(var k:steps)if(value(w,k)>3)n++;
        for(int i=0;i<3;i++){
            double[] p=points[i];
            double lit=value(w,steps[i])/15.;
            double x=p[0],y=p[1]+.05*sin(time*.09+4*i)+lit*.29,z=p[2];
            double pulse=n==i?pow(.5+.5*sin(time*.104),3):0;
            glow(x,y,z,.49+pulse*.44+lit*.37,SKY,39+70*lit+50*pulse);
            for(int j=0;j<7;j++){
                double q=fract(time*.016+j/7.),ang=j*5.2+q*PI;
                sprite(x+cos(ang)*.29,y+q*.85,z+sin(ang)*.29,.019,.026,MILK,(lit*191+pulse*154)*sin(q*PI),ang);
            }
            if(lit>.1||pulse>.4)ripple(x,6.019,z,1.3+fract(time/78.+i*.24)*1.12,SKY,(81*lit+67*pulse)*(1-fract(time/78.+i*.24)));
        }
    }
    static void cascade(){
        if(!near(116,73,-39,28))return;
        var scene=Minecraft.getInstance().level;
        for(int k=0;k<2;k++){
            double x=111+8*k,y=74-k;
            if(value(scene,"lock"+(k+1))<2&&(k==0||value(scene,"fill1")>=13)){
                glow(x,y+1.6,-38.24,.48,WARM,31+29*sin(time*.153));
            }
            if(value(scene,"flow"+(k+1))<5)continue;
            for(int j=0;j<22;j++){
                double q=fract(time*.017+rand(j+6)),w=rand(j+13);
                double Y=y+.42-1.02*Math.clamp((q-.46)*2.44,0,1);
                sprite(x+.54+q*3.48,Y,-39.4+w*.8,.045,.019,MILK,142*sin(q*PI),.61*q);
            }
            if(value(scene,"fill"+(k+1))>12)glow(x+5,y-.46,-38.99,1.54,SKY,41);
        }
    }
    // Layers of ground mist on the two open drops. They are below the walk planes and use the same depth buffer.
    static void blanket(double x,double y,double z,double rx,double rz,int color,double a){
        if(!near(x,y,z,53))return;
        for(int i=0;i<38;i++){
            double cycle=fract(rand(i+114)+time*(.00085+.00031*rand(i)));
            double u=x+rx*(2*cycle-1),v=y+2.9*rand(i+236)+.35*sin(.025*time+i),w=z+rz*(rand(i+811)*2-1);
            double f=a*(.6+.4*rand(i))*sin(cycle*PI);
            double width=5.1+4*rand(i+205),height=1.41+rand(i+35)*1.62;
            // Triangular feather at each of the 16 edges prevents the sheets from reading as quads.
            for(int j=0;j<16;j++){
                double p=j*.3926990816987,q=p+.3926990816987;
                put(u,v,w,color,f);
                put(u+width*cos(p),v+height*sin(p),w,color,0);
                put(u+width*cos(q),v+height*sin(q),w,color,0);
                put(u,v,w,color,f);
            }
        }
    }
    static void snowfall(){
        if(!near(0,186,111,58))return;
        for(int j=0;j<185;j++){
            double q=fract(time*(.0028+.0016*rand(j+14))+rand(j+91)),sz=.011+.029*rand(j+76);
            double x=rand(j)*40-21+2.4*sin(q*5.7+j*3.),y=202-18*q,z=98+rand(j+346)*36+.55*sin(11*q+j);
            sprite(x,y,z,sz,sz*.89,0xF5FAFF,177*sin(q*PI),q*5);
        }
        glow(1.46,190.5,99.9,1.56,0x66F4FF,45);
    }
    static void underflow(){
        if(!near(134,67,-92,40))return;
        for(int i=0;i<96;i++){
            double q=fract(time*.003+rand(i+139)),z=-75-q*36;
            double x=133.8+.0063*(z+91)*(z+91)-4.5+9*rand(i+3),y=71.4+.98*rand(i+71)+.36*sin(4*q+i*2.7);
            double r=.021+.046*rand(i+7);
            sprite(x,y,z,r,r,0xDBFFFF,(69+99*rand(i+2))*sin(PI*q),i*.718);
        }
        for(int j=0;j<5;j++)beam(133+cos(j*3)*2.1,72.7,-82-5.7*j,2.1,-9.6,1.55,1.12,0x78EFFF);
    }
    static void seam(){
        Icelight.glass();
        if(!near(0,-12,66,50))return;
        Icelight.thaw();
        // Glints broken by darker patches within the ice, clear of the surface at combat range.
        for(int i=0;i<99;i++){
            double x=.5+34*(rand(200+i)-.5),z=47+rand(818+i)*39;
            if(hypot(x-.5,z-66.5)>19.8)continue;
            double far=Math.clamp((hypot(eye.x-x,eye.z-z)-2.5)/9,0,1);
            double shade=(.53+.47*sin(.043*time+4.18*i))*far;
            if(shade<.09)continue;
            double w=.11+.4*rand(43+i),d=.021+.046*rand(512+i);
            put(x-w,-14.985,z,MILK,1);put(x,-14.985,z+d,MILK,42*shade);
            put(x+w,-14.985,z+.16,MILK,1);put(x,-14.985,z-d,MILK,22*shade);
        }
    }
    // A cold ember blossoms in the rock. It is intentionally absent during the entire encounter.
    static void home(){
        if(!near(.5,-8,42,63))return;
        double a=value(Minecraft.getInstance().level,"mistress")/15.;
        if(a<=0)return;
        double b=.8+.2*sin(time*.089);
        for(int i=0;i<63;i++){
            double f=fract(rand(205+i)+time*(.0028+.0012*rand(370+i)));
            double u=f*15,tail=sin(f*PI),h=-14.93+u*a;
            double radius=(.93+rand(i)*1.8)*(.48+tail*.52);
            double x=.5+sin(i*4.3+f*10)*radius,z=42.61+radius*(.6+.62*cos(i+f*8));
            double r=.016+.033*rand(i+41);
            sprite(x,h,z,r,r*1.24,i%4==0?WARM:MILK,202*tail*a,i+f*3.1);
        }
        shaft(.50,-14.92,42.72,0,15*a,-.14,.42,1.19,0xCFF6FF,37*a);
        glow(.5,-13.44,42.64,1.21,MILK,105*a*b);
        glow(.5,-12.22,42.64,3.8,SKY,42*a*b);
        for(int side:new int[]{-1,1})for(int i=0;i<11;i++){
            double u=i/10.;
            double x=.5+side*.48*(1-abs(u*2-1));
            sprite(x,-14.46+2.03*u,42.71,.043,.073,0xFAFEFF,a*(209+32*sin(time*.14-u*6)),PI*.25);
        }
        for(int k=0;k<3;k++){
            double f=fract(time/70+k/3.);
            ripple(.5,-14.967,43.58,.74+4.32*f,MILK,110*(1-f)*a);
        }
    }
    static void strata(){
        seam();home();
        beam(1.6,176.1,50,-6,-26,5,1.77,SKY);
        beam(-21,157.41,12,2,-6,0,.95,MILK);
        beam(-20.2,154.84,-29,3.8,-10,-3,1.33,SKY);
        beam(-109,162,-34,-6,-34,-15,3.41,SKY);
        beam(-120,164,-56,8,-40,14,2.51,MILK);
        beam(-142,156,-54,21,-24,14,1.17,SKY);
        beam(-159,137,-98,1,-17,1.5,1.54,SKY);
        beam(-15.81,154,-86,4,-17,0,1.61,MILK);
        beam(-114,122,-170,-9,-38,11,2.52,SKY);
        beam(1,107,-147,6,-14,-7,1.44,SKY);
        beam(39,104,-111,9,-21,6,2.44,SKY);
        beam(51,84,-43,-4.5,-8,2,1.26,WARM);
        beam(109,86,-42,6,-16,3,1.53,SKY);
        beam(189,81,-115,6,-21,-1,2.47,0xDEDBFF);
        beam(206.5,78,-121,-3,-16,4,1.75,BLOOM);
        beam(164,61,-24,7,-14,2,2.16,WARM);
        beam(222,60,-23,-10,-18,6,1.83,SKY);
        beam(217,51,59,-5,-49,5,4.52,SKY);
        beam(130,38,103,-7,-45,-6,3.54,0xC6D9FF);
        beam(81,23.5,135,-6.8,-18,6.8,2.14,MILK);
        if(near(76,8,138,33)){
            shaft(80.6,18.53,136.5,-5.95,-13.21,4.14,.91,2.13,0xCFF2FF,113);
            shaft(82.65,18,136.6,-6.7,-13.46,4.61,.39,1.4,0xFBFDFF,63);
        }
        beam(185,83,-110,7,-20,-4,1.85,BLOOM);
        beam(-16,4,49,6,-19,-2,2.34,MILK);
        beam(-5.4,8.2,68,-7,-24,-12,2.55,SKY);
        if(near(15,79,-43,18)){
            glow(16.97,80.34,-46.23,.86,WARM,54+9*sin(time*.21));glow(12.54,79.7,-48.35,1,WARM,61);
        }
        if(near(203,30,61,60))for(int j=0;j<151;j++){
            double f=fract(rand(j+613)+time*(.0008+.0014*rand(j)));
            double r=.031+.034*rand(j+4);
            sprite(201+32*rand(j+12)+sin(f*PI*2+j),6+40*(1-f),34+44*rand(j+91),r,r*.61,MILK,129*sin(f*PI),f*3.4+j);
        }
        if(near(130,15,100,47))for(int i=0;i<56;i++){
            double q=fract(rand(272+i)+.0045*time),r=.012+rand(i+27)*.017;
            sprite(128.42+rand(i)*4.41,37-43*q,95.3+2*rand(i+2),r,.05+q*.13,MILK,157*sin(q*PI),-.03);
        }
        spring();wind();petalGarden();stars();cascade();underflow();
        blanket(131,3,101,21,15,0x91E1FF,85);
        blanket(131,7,102,24,18,0xC0CCFF,69);
        blanket(-114,124,-43,18,19,0x69C3F7,41);
        blanket(-126,87,-160,12,16,0x7ACBFF,54);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||e.getCamera().getFluidInCamera()!=FogType.NONE)return;
        var level=Minecraft.getInstance().level;
        eye=e.getCamera().getPosition();
        if(Site.ambience(level,eye)<=0)return;
        eye=Site.local(eye);
        var a=e.getCamera().getLeftVector();var b=e.getCamera().getUpVector();
        right=new Vec3(a.x,a.y,a.z);up=new Vec3(b.x,b.y,b.z);
        time=level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        n=0;buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        if(eye.y>178){snowfall();Icelight.hills();}else strata();
        var mesh=buf.build();
        if(mesh==null)return;
        var shader=RenderSystem.getShader();var stack=RenderSystem.getModelViewStack();
        stack.pushMatrix().set(e.getModelViewMatrix());RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try{BufferUploader.drawWithShader(mesh);}
        finally{
            stack.popMatrix();RenderSystem.applyModelViewMatrix();
            RenderSystem.setShader(()->shader);RenderSystem.enableCull();
            RenderSystem.disableBlend();RenderSystem.depthMask(true);
        }
    }
}
