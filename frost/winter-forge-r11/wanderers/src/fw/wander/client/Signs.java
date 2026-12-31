package fw.wander.client;

import fw.wander.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;

/**
 * Mesh telegraphs in world space. Unlike particles these remain visible when
 * particles are turned down. Angles, wave speed and aiming point come from
 * the server's damage functions. Per-frame work is bounded by the move.
 */
final class Signs {
    static final RenderType INK=RenderType.entityTranslucentEmissive(Wanderers.id("textures/entity/light.png"),false);
    static final Vec3 UP=new Vec3(0,1,0);
    final PoseStack.Pose matrix;
    final VertexConsumer out;
    final Vec3 origin;
    Signs(PoseStack stack,MultiBufferSource buffers,Vec3 at){
        matrix=stack.last();out=buffers.getBuffer(INK);origin=at;
    }
    void v(Vec3 p,int rgb,double alpha){
        int c=rgb&0xffffff|((int)(sat(alpha)*255.)<<24);
        out.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(c).setUv(.5f,.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f,1f,0f);
    }
    void sheet(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double edge,double fade){
        v(a,color,edge);v(b,color,edge);v(c,color,fade);v(d,color,fade);
    }
    void strip(Vec3 p,Vec3 q,Vec3 width,int color,double opacity){
        sheet(p.add(width),q.add(width),q.subtract(width),p.subtract(width),color,opacity,opacity);
    }
    static Vec3 polar(double a){return new Vec3(sin(a),0,cos(a));}
    static Vec3 across(Vec3 v){return new Vec3(v.z,0,-v.x);}
    Vec3 floorAt(Walker m,Vec3 d){
        return Trails.ground(m.level(),origin.add(d)).subtract(origin).add(0,-.038,0);
    }
    void kite(Vec3 tip,Vec3 a,Vec3 b,int color,double alpha){
        sheet(tip.add(a),tip.add(b),tip.subtract(a),tip.subtract(b),color,alpha,alpha);
    }
    void belt(Walker m,Vec3 center,Vec3 start,double span,double radius,int sides,int color,double alpha,
              double height,double thickness){
        if(alpha<.025||radius<=.05)return;
        Vec3 prev=null,u=null;
        for(int i=0;i<=sides;i++){
            Vec3 dir=start.yRot((float)(span*i/sides));
            Vec3 pos=floorAt(m,center.add(dir.scale(radius)));
            if(prev!=null&&abs(pos.y-prev.y)<1.17){
                sheet(prev.add(u.scale(thickness)),pos.add(dir.scale(thickness)),
                    pos.subtract(dir.scale(thickness)),prev.subtract(u.scale(thickness)),color,alpha,alpha);
                sheet(prev,pos,pos.add(0,height,0),prev.add(0,height,0),color,alpha*.89,0);
                if(i%3!=0){
                    Vec3 a=prev.add(0,.026,0),b=pos.add(0,.026,0);
                    sheet(a,b,b.add(0,.039,0),a.add(0,.039,0),0xfff9d5,alpha,alpha);
                }
            }
            prev=pos;u=dir;
        }
    }
    // Sample exactly the same grip path as the animation, in model units.
    // The thin leading edge and the fading inner ribbon travel with the tip.
    void hunterCut(Vec3 dir,double f){
        double alpha=bump(f,8,10.6,12.4,16.3);
        if(alpha<.005)return;
        double spark=pulse(f,CUT.impact+.35,.71);
        if(spark>.025){
            Vec3 center=dir.scale(1.48).add(0,1.04,0);
            kite(center,UP.scale(.25*spark),across(dir).scale(.038),0xffedff,spark);
            kite(center,UP.scale(.034),across(dir).scale(.21*spark),0xe4c3ff,spark);
        }
        Vec3 side=across(dir),prev=null,inner=null;
        for(int i=0;i<=16;i++){
            double u=i/16.,time=f-2.65*u;
            var grip=GrouseMotion.stroke(time);
            V tip=grip.tip(),back=grip.center().sub(tip).times(.42*(1-u*u));
            Vec3 edge=dir.scale(tip.z()/24).add(side.scale(tip.x()/24)).add(0,tip.y()/24,0);
            Vec3 base=edge.add(dir.scale(back.z()/24)).add(side.scale(back.x()/24)).add(0,back.y()/24,0);
            if(i!=0){
                sheet(prev,edge,base,inner,0xb675fb,.62*alpha*(1-u),0);
                strip(prev,edge,UP.scale(.015*(1-u*.7)),0xf7deff,alpha*(1-u));
            }
            prev=edge;inner=base;
        }
    }
    void ward(Vec3 dir,double f,double since){
        double alpha=bump(f,3,7,26.6,28.2);
        if(alpha<=.01)return;
        Vec3 pivot=dir.scale(.94).add(0,1.35,0);
        Vec3 side=across(dir);
        for(int i=0;i<8;i++){
            double a=f*.053+i*PI*.25;
            if(since>=0&&since<7){
                double spread=step(0,7,since);
                Vec3 ray=side.scale(sin(a)).add(UP.scale(cos(a)));
                Vec3 axis=side.scale(cos(a)).subtract(UP.scale(sin(a)));
                kite(pivot.add(ray.scale(.25+.89*spread)),ray.scale(.19),axis.scale(.034),
                    0xfff0cc,alpha*(1-spread));
            }
            Vec3 ray=side.scale(sin(a)).add(UP.scale(cos(a)));
            Vec3 axis=side.scale(cos(a)).subtract(UP.scale(sin(a)));
            double r=.71+.165*alpha+.045*ring(f,7,1.08,.33);
            kite(pivot.add(ray.scale(r)),ray.scale(.13),axis.scale(.057),0xe8c5ff,alpha);
            Vec3 last=null;
            for(int j=0;j<=6;j++){
                double angle=a+.11+j*(PI*.25-.22)/6;
                Vec3 point=pivot.add(side.scale(sin(angle)*r)).add(UP.scale(cos(angle)*r));
                if(last!=null)strip(last,point,ray.scale(.014),0xbc77f8,.96*alpha);
                last=point;
            }
        }
    }
    static void cast(Walker m,float part,PoseStack ps,MultiBufferSource buf,Rig rig){
        if(m.isInvisible())return;
        if(m.kind==Kind.OWL){
            if(m.motion()!=IDLE||!m.isAlive())
                new OwlSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).cast(part);
            return;
        }
        if(m.kind==Kind.STAG){
            new StagSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).cast(part);
            return;
        }
        if(m.kind==Kind.SMITH){
            if(m.motion()!=IDLE||!m.isAlive())
                new SmithSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).cast(part);
            return;
        }
        if(m.kind==Kind.LYNX){
            if(m.motion()!=IDLE||!m.isAlive())
                new LynxSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).cast(part);
            return;
        }
        if(m.kind==Kind.WIDOW){
            if(m.echo||m.motion()!=IDLE||!m.isAlive())
                new WidowSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).cast();
            return;
        }
        if(!m.isAlive()){
            if(m.kind==Kind.DANCER&&m.deathTime>0)
                new DancerSigns(m,new Signs(ps,buf,m.getPosition(part)),rig,part).farewell(m.deathTime-1+part);
            return;
        }
        Move a=m.motion();
        if(a==IDLE||m.phase()>=a.length)return;
        Signs s=new Signs(ps,buf,m.getPosition(part));
        double f=m.phase()+part;
        Vec3 dir=Trails.forward(m);
        switch(a){
            case WARD->s.ward(dir,f,96-m.aura()+part);
            case TOLL->new BellSigns(m,s,dir,f).toll(rig);
            case CRUSH->{if(m.kind==Kind.BELL)new BellSigns(m,s,dir,f).crush(rig);}
            case CROSS,RIPOSTE->new DancerSigns(m,s,rig,part).cast();
            case CUT->s.hunterCut(dir,f);
            default->{}
        }
    }
    static void tracer(Comet c,float part,PoseStack ps,MultiBufferSource buf){
        Vec3 d=c.getDeltaMovement();
        double len=min(c.tickCount+part,1.55);
        if(len<=0||d.lengthSqr()<.001)return;
        Signs s=new Signs(ps,buf,c.getPosition(part));
        int type=c.form();
        if(type==Comet.STAR)StagSigns.feather(s,d,c.tickCount+part);
        int rgb=type==Comet.STAR?0x5dffe0:type==Comet.ICE?0xa9ddff:0x6dacff;
        double width=type==Comet.BLADE?.14:type==Comet.ICE?.035:.057;
        Vec3 edge=across(d).normalize().scale(width);
        Vec3 cross=edge.cross(d).normalize().scale(width);
        Vec3 end=d.scale(-len);
        for(int k=-1;k<=1;k+=2){
            s.sheet(Vec3.ZERO,end,end.add(edge.scale(k)),edge.scale(k),rgb,.95,0);
            s.sheet(Vec3.ZERO,end,end.add(cross.scale(k)),cross.scale(k),rgb,.95,0);
        }
    }
}
