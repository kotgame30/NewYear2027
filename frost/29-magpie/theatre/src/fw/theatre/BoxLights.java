package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Two real switch positions drive a local rehearsal over the viewing shaft.
 * Yokes, optical drums and light share one sampled rotation. Once closed, the
 * booth has no draw call, clock packet or emitter entity. */
@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
public final class BoxLights {
    private static final RenderType LIGHT=RenderType.eyes(ResourceLocation.fromNamespaceAndPath("frosttheatre","decor/falloff.png"));
    static final class Head {
        final Vec3 centre;
        final int side;
        float yaw,pitch;
        double amount;
        Head(int x,int side){
            centre=Vec3.atBottomCenterOf(SnowPlay.at(x,15,-32)).add(.122*side,.955,.08);
            this.side=side;
            yaw=2*side;pitch=-5;
        }
        void aim(double t,double a,double b){
            // Warm beams fan out to the proscenium and windlass. The cold
            // pair traces the high icy arcade. Both start with a slow iris.
            double phase=t*.037+side*.49;
            double low=-15+12*Math.sin(phase),high=-11+15*Math.sin(.82*phase);
            double pan=2+(low-2)*a+(high-2)*b;
            double dip=-5+(-5+(12-4*side)*Math.cos(.73*phase))*a+(17+7*Math.sin(phase+1.5))*b;
            yaw=(float)(side*pan);pitch=(float)dip;
            amount=Math.min(1,(a+b)*(side>0?1.13:1));
        }
    }
    private static final Head WEST=new Head(61,1),EAST=new Head(65,-1);
    private static double last=Double.NaN,warm,cold,started;
    private static int cue;
    private static boolean powered(ClientLevel w,BlockPos p){
        if(!w.hasChunkAt(p))return false;
        var state=w.getBlockState(p);
        return state.is(Blocks.LEVER)&&state.getValue(LeverBlock.POWERED);
    }
    static Head head(boolean west,double t){
        if(last!=t){
            var level=Minecraft.getInstance().level;
            if(level!=null){
                int setting=powered(level,Booth.AMBER)?1:powered(level,Booth.ICE)?2:0;
                if(Double.isNaN(last)||t<last-.01||t-last>64){
                    warm=cold=0;last=started=t;cue=0;
                }
                if(setting!=cue){cue=setting;if(cue!=0&&warm+cold<.03)started=t;}
                double speed=1-Math.exp(-Math.max(0,t-last)/(setting==0?4.7:5.6));
                warm+=((cue==1?1:0)-warm)*speed;
                cold+=((cue==2?1:0)-cold)*speed;
                if(warm<.0005)warm=0;
                if(cold<.0005)cold=0;
                WEST.aim(t-started,warm,cold);EAST.aim(t-started,warm,cold);
            }
            last=t;
        }
        return west?WEST:EAST;
    }
    static int light(){return cue;}
    private static int color(double gain){
        double f=cold/Math.max(.0001,warm+cold);
        return 0xff000000|(int)((160-101*f)*gain)<<16|(int)((94+48*f)*gain)<<8|(int)((33+148*f)*gain);
    }
    private static final float[] CS=new float[17],SN=new float[17];
    static{for(int j=0;j<=16;j++){
        CS[j]=(float)Math.cos(j*Math.PI/8);
        SN[j]=(float)Math.sin(j*Math.PI/8);
    }}
    private static void point(VertexConsumer out,PoseStack.Pose root,int j,float r,float distance,int c){
        out.addVertex(root.pose(),CS[j]*r,SN[j]*r,-distance).setColor(c).setUv(.5f,.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1);
    }
    private static void throwLight(Minecraft mc,PoseStack ps,Vec3 eye,Head head,VertexConsumer pen,double range){
        if(head.amount<.007)return;
        Vec3 line=Vec3.directionFromRotation(-head.pitch,180-head.yaw);
        Vec3 from=head.centre.add(line.scale(.789)),to=head.centre.add(line.scale(80));
        var hit=mc.level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        float distance=(float)hit.getLocation().distanceTo(head.centre);
        if(distance<1.17)return;
        ps.pushPose();
        ps.translate(head.centre.x-eye.x,head.centre.y-eye.y,head.centre.z-eye.z);
        ps.mulPose(Axis.YP.rotationDegrees(head.yaw));
        ps.mulPose(Axis.XP.rotationDegrees(head.pitch));
        var root=ps.last();
        for(int layer=0;layer<4;layer++){
            double amount=range*head.amount*(.162-layer*.035);
            float cone=(float)(.012+.015*layer)*(.3f+.7f*(float)head.amount);
            float s=.691f;
            for(int m=0;m<3;m++){
                float end=Math.min(distance,m==0?4.2f:m==1?24:80);
                float r=.196f+s*cone,h=.196f+end*cone;
                int a=color(amount/(1+s*.052)),b=color(amount/(1+end*.052));
                for(int i=0;i<16;i++){
                    point(pen,root,i,r,s,a);point(pen,root,i,h,end,b);
                    point(pen,root,i+1,h,end,b);point(pen,root,i+1,r,s,a);
                }
                s=end;if(s>=distance)break;
            }
        }
        ps.popPose();
    }
    @SubscribeEvent public static void shafts(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null)return;
        Vec3 eye=e.getCamera().getPosition();
        // Keep the stage and every telegraph in combat rooms free of the rehearsal light.
        double x=eye.x-SnowPlay.BASE.getX(),south=eye.z-SnowPlay.BASE.getZ();
        if(south<2||Math.abs(x-63)>39||eye.y< -4||eye.y>32)return;
        double t=mc.level.getGameTime()+(double)e.getPartialTick().getGameTimeDeltaPartialTick(false);
        head(true,t);
        if(warm+cold<.007)return;
        double fade=Math.clamp((south-2)/11,0,1);
        var batch=mc.renderBuffers().bufferSource();
        var out=batch.getBuffer(LIGHT);
        throwLight(mc,e.getPoseStack(),eye,WEST,out,fade);
        throwLight(mc,e.getPoseStack(),eye,EAST,out,fade);
        batch.endBatch(LIGHT);
    }
    private BoxLights(){}
}
