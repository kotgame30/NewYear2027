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
    void bell(Walker m,double f){
        double t=f-TOLL.impact;
        for(int ring=0;ring<3;ring++){
            double age=t-20*ring;
            if(age< -11||age>=14)continue;
            double opacity=bump(age,-11,-7,11,14);
            Vec3 gap=Trails.passage(m,ring);
            double half=acos(Trails.GAP_COS);
            int color=ring==0?0xff932d:ring==1?0xffc241:0xffac20;
            double radius=Trails.wave(max(0,age));
            if(age>=0){
                belt(m,Vec3.ZERO,gap.yRot((float)half),2*(PI-half),radius,64,color,opacity,.38,.085);
            }
            // The two lit tips retreat with the expanding wave. A teal double
            // chevron inside the open sector is visible before every toll.
            for(int j:new int[]{-1,1}){
                Vec3 end=gap.yRot((float)(j*half));
                Vec3 a=floorAt(m,end.scale(max(1.34,radius)));
                kite(a.add(0,.23,0),UP.scale(.23),across(end).scale(.095),0xffd681,opacity);
                Vec3 point=floorAt(m,gap.scale(max(2.1,radius+1.06))).add(0,.035,0);
                for(int k=0;k<2;k++){
                    Vec3 tip=point.add(gap.scale(-.46*k));
                    Vec3 base=tip.subtract(gap.scale(.34)).add(across(gap).scale(.39*j));
                    strip(tip,base,across(base.subtract(tip)).normalize().scale(.071),0x169f96,opacity);
                }
            }
        }
    }
    void stageCut(Walker m,double f,boolean sun){
        double t=f-CROSS.impact-(sun?14:0);
        if(t< -12||t>=7)return;
        Vec3 center=m.focus().subtract(origin);
        Vec3 dir=Trails.slash(m,sun),normal=across(dir);
        int color=sun?0xffa51b:0x893acc;
        double alpha=bump(t,-12,-8,2,7);
        double flash=pulse(t,.73,1.8);
        Vec3 prev=null;
        for(int i=-12;i<=12;i++){
            Vec3 point=floorAt(m,center.add(dir.scale(3.43*i/12.)));
            if(prev!=null&&abs(prev.y-point.y)<1.24){
                strip(prev,point,normal.scale(.061+flash*.09),color,alpha);
                for(int s=-1;s<=1;s+=2){
                    Vec3 edge=normal.scale(.87*s);
                    sheet(prev,point,point.add(edge),prev.add(edge),color,.21*alpha,0);
                }
                double peak=flash*(2.25-abs(i)*.089);
                if(peak>.04)sheet(prev,point,point.add(0,peak,0),prev.add(0,peak,0),color,alpha,0);
            }
            if(i%6==0)kite(point.add(0,.02,0),dir.scale(.27),normal.scale(.21),color,alpha);
            prev=point;
        }
    }
    void hammer(Walker m,double f,Vec3 dir){
        double t=f-FORGE.impact;
        if(t>=12)return;
        double hit=step(0,5,t),a=bump(t,-19,-13,4,12);
        Vec3 at=dir.scale(1.4);
        int color=Trails.gem(m);
        belt(m,at,dir,2*PI,3.98,60,color,a*.88,.12+.53*pulse(t,2,2),.054);
        if(t>0)belt(m,at,dir,2*PI,hit*3.93,36,color,a,.65,.16);
        for(int j=0;j<12;j++){
            Vec3 d=polar(2*PI*j/12.);
            Vec3 pos=floorAt(m,at.add(d.scale(3.71)));
            double width=j%3==0?.26:.15;
            kite(pos,d.scale(width),across(d).scale(width*.57),color,a);
        }
    }
    void route(Walker m,double f){
        double alpha=bump(f,6,13,24,27);
        if(alpha<.01)return;
        Vec3 delta=m.focus().subtract(origin);
        int count=min(34,(int)ceil(delta.length()/.57));
        Vec3 d=Trails.forward(m),side=across(d);
        for(int i=2;i<count;i++){
            Vec3 a=floorAt(m,delta.scale((i+(f*.14%1))/count));
            double width=i%3==0?.095:.055;
            kite(a,d.scale(.22),side.scale(width),0x277fd9,alpha);
        }
    }
    // A broad arc with a fine luminous leading edge, tangent to the riposte.
    void swing(Vec3 dir,double t,double r,int color,double tilt,boolean reversed){
        if(t< -4||t>5)return;
        double opacity=bump(t,-4,-1,1,5);
        double head=step(-4,3,t)*3.2-1.6;
        Vec3 prev=null,inner=null;
        for(int j=0;j<=24;j++){
            double u=(double)j/24;
            double a=head-u*1.72;
            Vec3 front=dir.yRot((float)(reversed?-a:a));
            Vec3 p=front.scale(r).add(0,1.11+tilt*sin(a),0);
            Vec3 q=p.subtract(front.scale(.32*(1-u*u))).add(0,.084*(1-u),0);
            if(prev!=null){
                sheet(prev,p,q,inner,color,opacity*(1-u),0);
                strip(prev,p,UP.scale(.019),color,opacity*(1-u));
            }
            prev=p;inner=q;
        }
    }
    void ward(Vec3 dir,double f){
        double alpha=bump(f,3,7,26,30);
        if(alpha<=.01)return;
        Vec3 pivot=dir.scale(.94).add(0,1.35,0);
        Vec3 side=across(dir);
        for(int i=0;i<8;i++){
            double a=f*.053+i*PI*.25;
            Vec3 ray=side.scale(sin(a)).add(UP.scale(cos(a)));
            Vec3 axis=side.scale(cos(a)).subtract(UP.scale(sin(a)));
            double r=.75+.125*alpha;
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
    static void cast(Walker m,float part,PoseStack ps,MultiBufferSource buf){
        if(!m.isAlive()||m.isInvisible())return;
        if(m.echo){
            Signs s=new Signs(ps,buf,m.getPosition(part));
            s.belt(m,Vec3.ZERO,polar(0),2*PI,.81,16,0x6cf3dc,.82,.22,.035);
            return;
        }
        Move a=m.motion();
        if(a==IDLE||m.phase()>=a.length)return;
        Signs s=new Signs(ps,buf,m.getPosition(part));
        double f=m.phase()+part;
        Vec3 dir=Trails.forward(m);
        switch(a){
            case WARD->s.ward(dir,f);
            case TOLL->s.bell(m,f);
            case CROSS->{
                s.stageCut(m,f,false);s.stageCut(m,f,true);
                s.swing(dir,f-a.impact,2.14,0xbe6fff,-.62,false);
                s.swing(dir,f-a.impact-14,2.14,0xffcb45,.62,true);
            }
            case FORGE->s.hammer(m,f,dir);
            case SCRIPT->s.route(m,f);
            case CUT,STAB,RIPOSTE->s.swing(dir,f-a.impact,a==STAB?1.26:1.88,m.kind.color,.46,a==STAB);
            default->{}
        }
    }
    static void tracer(Comet c,float part,PoseStack ps,MultiBufferSource buf){
        Vec3 d=c.getDeltaMovement();
        double len=min(c.tickCount+part,1.55);
        if(len<=0||d.lengthSqr()<.001)return;
        Signs s=new Signs(ps,buf,c.getPosition(part));
        int type=c.form();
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
