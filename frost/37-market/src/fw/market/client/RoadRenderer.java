package fw.market.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import fw.market.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import static fw.market.Foma.ease;
import static java.lang.Math.*;

@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class RoadRenderer extends EntityRenderer<Foma> implements Mesh.Surface {
    private static final ResourceLocation WHITE=ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    // A depth write here hid subsequent player skins and the frozen river.
    private static final RenderType PAINT=RenderType.entityCutoutNoCull(WHITE),
        GLASS=RenderType.entityTranslucentEmissive(WHITE,false);
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(Foma.ACTOR.get(),RoadRenderer::new);
        event.registerEntityRenderer(Foma.CAR.get(),NoopRenderer::new);
        event.registerEntityRenderer(Foma.ORE_CART.get(),WinchRenderer::new);
        event.registerEntityRenderer(Foma.HANDLE.get(),WinchRenderer::new);
    }
    private final Mesh mesh=new Mesh(this);
    private static final RoadLight beam=new RoadLight();
    // Ice is in the translucent block pass. Apply reflections to its upper
    // surface once the terrain depth is known, before the snow particles.
    @SubscribeEvent public static void reflect(net.neoforged.neoforge.client.event.RenderLevelStageEvent event){
        if(event.getStage()==net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)beam.flush();
    }
    private final JsonObject motion;
    private final List<double[]> translucent=new ArrayList<>();
    private int count,light;
    private PoseStack.Pose matrix;
    private VertexConsumer out;
    private final double[] grip=new double[7];
    private double gripYaw,gripLean;
    private Vec3 gripBase;
    private int posing=Integer.MIN_VALUE;
    private Vec3 previous;
    private double clock,phase,side,forward,lower,rest,guard,visitor;
    private FomaArt.Task interrupted=FomaArt.Task.NONE;
    private double interruptedAt,interruptedAge;
    private int portraitActor=Integer.MIN_VALUE;
    private double portraitTime,portraitYaw;
    private RoadRenderer(EntityRendererProvider.Context context){
        super(context);
        JsonObject curves=new JsonObject();
        var key=ResourceLocation.fromNamespaceAndPath("frostmarket","foma/motion.json");
        var resource=Minecraft.getInstance().getResourceManager().getResource(key);
        if(resource.isPresent())try(var reader=resource.get().openAsReader()){
            curves=JsonParser.parseReader(reader).getAsJsonObject();
        }catch(Exception invalid){System.err.println("[Foma] Optional mouth curves unavailable");}
        motion=curves;
    }
    @Override public ResourceLocation getTextureLocation(Foma f){return WHITE;}
    @Override public boolean shouldRender(Foma f,Frustum frustum,double x,double y,double z){
        // Culling must use the same axle as the mesh and the passenger's eye.
        // On a slow connection the newest server position can be around a bend.
        if(f.travelling()){
            var centre=f.rendered(1);
            double distance=centre.distanceToSqr(x,y,z);
            return distance<25||f.shouldRenderAtSqrDistance(distance)&&
                frustum.isVisible(AABB.ofSize(centre.add(0,1,0),12,8,12));
        }
        return f.shouldRenderAtSqrDistance(f.distanceToSqr(x,y,z))&&frustum.isVisible(f.getBoundingBox().inflate(7,3,7));
    }
    @Override public void face(double[] xyz,int argb,boolean emissive){
        if((argb>>>24)<255){
            if(count==translucent.size())translucent.add(new double[14]);
            double[] data=translucent.get(count++);System.arraycopy(xyz,0,data,0,12);
            data[12]=argb;data[13]=emissive?1:0;
        }else emit(xyz,argb,emissive);
    }
    private void emit(double[] v,int color,boolean lit){
        double ax=v[3]-v[0],ay=v[4]-v[1],az=v[5]-v[2];
        double bx=v[6]-v[0],by=v[7]-v[1],bz=v[8]-v[2];
        double x=ay*bz-az*by,y=az*bx-ax*bz,z=ax*by-ay*bx;
        double length=sqrt(x*x+y*y+z*z);
        if(length<1.e-12)return;
        float nx=(float)(x/length),ny=(float)(y/length),nz=(float)(z/length);
        for(int i=0;i<12;i+=3)out.addVertex(matrix,(float)v[i],(float)v[i+1],(float)v[i+2])
            .setColor(color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(lit?LightTexture.FULL_BRIGHT:light).setNormal(matrix,nx,ny,nz);
    }
    private double mouth(String name,double s){
        if(s<0||!motion.has(name)||!motion.get(name).isJsonPrimitive())return 0;
        String curve=motion.get(name).getAsString();
        int i=(int)s;
        if(i>=curve.length())return 0;
        int a=Character.digit(curve.charAt(i),16),b=i+1<curve.length()?Character.digit(curve.charAt(i+1),16):0;
        if(a<0||b<0)return 0;
        // A sample always keeps its measured value. Ease the jaw into a pause
        // without using the amplitude of the following word to fill the gap.
        return (a+(b-a)*ease(0,1,s-i))/15.;
    }
    // Sample exactly the same event as the portrait. Neither a radio cue nor a
    // door latch can make the face or its small level indicator start talking.
    private double voice(Foma f,double s){
        if(s<0||s>=f.duration())return 0;
        String base=f.line();
        if(base.isEmpty()||base.startsWith("radio_"))return 0;
        return switch(base){
            case "latch","door_open","door_lock","slam","door_heavy","door_close","lock","drive",
                 "pull_out","roll_up","beep_twice","motor_start","leave","braking"->0;
            default->mouth(f.cue(),s);
        };
    }
    static int speechMeter(Foma f,float partial,int column){
        if(f==null||f.isRemoved())return 0;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(f);
        if(!(renderer instanceof RoadRenderer r))return 0;
        double t=f.speech(partial);
        if(t>=f.duration())return 0;
        return (int)round(8*r.voice(f,t-(4-column)*.48));
    }
    private static double window(double s,double a,double b,double c,double d){return ease(a,b,s)*(1-ease(c,d,s));}

    // Sample the interpolated feet rather than the target. A sidestep or a retreat
    // keeps the weapon trained on the target while alternating the supporting leg.
    // The trade portrait can render a second time in one frame, never advancing it twice.
    private FomaArt.Motion motion(Foma f,float partial,double time,Vec3 p,double t,boolean portrait,boolean tyre){
        var act=f.action();
        double low=switch(act){case DRAW,HOLSTER,LOW,SHOVE -> 1;default -> 0;};
        double against=act==Foma.Act.LEAN?ease(0,15,t):0;
        double fists=act==Foma.Act.BRACE||act==Foma.Act.STRIKE||act==Foma.Act.JAB?1:0;
        // The customer may come into view halfway through the last word.
        // Ease the free hand up even when the server changes listener late.
        double notice=f.addressee()>=0&&f.phone()?1:0;
        var position=f.getPosition(partial);
        double elapsed=time-clock;
        if(f.getId()!=posing||elapsed<-.01||elapsed>5){
            posing=f.getId();clock=time;previous=position;
            phase=side=forward=0;lower=low;rest=against;guard=fists;visitor=notice;
        }else if(elapsed>.0001){
            float yaw=Mth.rotLerp(partial,f.yRotO,f.getYRot())*Mth.DEG_TO_RAD;
            var delta=position.subtract(previous).yRot(yaw);
            double distance=delta.horizontalDistance();
            if(distance>.54*elapsed||f.travelling()){
                side=forward=0;
            }else{
                phase=(phase+distance*2*PI/.88)%(2*PI);
                double gain=1-exp(-elapsed*.63);
                double normal=max(.087*elapsed,distance);
                side+=gain*(delta.x/normal-side);
                forward+=gain*(delta.z/normal-forward);
            }
            lower+=Math.clamp(low-lower,-elapsed*.26,elapsed*.19);
            rest+=Math.clamp(against-rest,-elapsed*.16,elapsed*.12);
            guard+=Math.clamp(fists-guard,-elapsed*.22,elapsed*.18);
            visitor+=Math.clamp(notice-visitor,-elapsed*.15,elapsed*.15);
            clock=time;previous=position;
        }
        boolean push=act==Foma.Act.SHOVE,scan=act==Foma.Act.SCAN;
        boolean bright=scan&&f.level().isDay()&&!f.level().isRaining()&&f.level().canSeeSky(f.blockPosition());
        boolean onFoot=!portrait&&act!=Foma.Act.ENTER&&act!=Foma.Act.SIT&&act!=Foma.Act.EXIT;
        return new FomaArt.Motion(act==Foma.Act.FIRE?0:lower,
                act==Foma.Act.FIRE?window(t,-.12,.87,1.12,4.35):0,
                push?window(t,0,2,7,10):0,push?window(t,1.5,4,5.25,8.5):0,
                rest,-p.x-.928,bright?window(t,4,15,44,57):0,
                scan?23*window(t,0,13,19,32)-28*window(t,25,40,44,60):0,
                phase,onFoot?side:0,onFoot?forward:0,tyre?t:0,portrait?0:guard,act==Foma.Act.JAB);
    }

    // Let him pocket a snack while he starts walking over. Combat, the phone
    // and crossing a door always take the hands back immediately.
    private FomaArt.Activity activity(Foma f,double time,double t,Vec3 p,double yaw){
        var act=f.action();
        var task=switch(act){
            case EAT->FomaArt.Task.EAT;
            case DRINK->FomaArt.Task.DRINK;
            case CLEAN->FomaArt.Task.CLEAN;
            case WAVE->FomaArt.Task.WAVE;
            default->FomaArt.Task.NONE;
        };
        if(task!=FomaArt.Task.NONE){
            interrupted=task;interruptedAt=time;interruptedAge=t;
            return new FomaArt.Activity(task,t,p.x,p.y,p.z,yaw);
        }
        double back=(time-interruptedAt)/10;
        if(interrupted!=FomaArt.Task.NONE&&f.getId()==posing&&back>=0&&back<1
            &&(act==Foma.Act.WAIT||act==Foma.Act.STEP))
            return new FomaArt.Activity(interrupted,interruptedAge,p.x,p.y,p.z,yaw,back);
        interrupted=FomaArt.Task.NONE;
        return FomaArt.Activity.NONE;
    }

    // The trade portrait is face-on, unlike the physical actor. Preserve which
    // way he turns when another customer speaks without turning the portrait's
    // back on its viewer. Only use the server's currently selected listener.
    private double portraitLook(Foma f,double time,float partial){
        var local=Minecraft.getInstance().player;
        double target=-6+.15*f.aim(partial);
        if(local!=null&&f.addressee()>=0){
            var other=f.level().getEntity(f.addressee());
            if(other==local)target=-9;
            else if(other!=null&&other.isAlive()&&!other.isInvisibleTo(local)){
                var eye=f.getEyePosition(partial);
                var a=local.getEyePosition(partial).subtract(eye);
                var b=other.getEyePosition(partial).subtract(eye);
                double angle=toDegrees(atan2(b.x*a.z-b.z*a.x,a.x*b.x+a.z*b.z));
                target=-9+Math.clamp(angle,-30,30);
            }
        }
        double dt=time-portraitTime;
        if(portraitActor!=f.getId()||dt<0||dt>8)portraitYaw=target;
        else portraitYaw+=Math.clamp(target-portraitYaw,-dt*6,dt*6);
        portraitActor=f.getId();portraitTime=time;
        return portraitYaw;
    }

    private void actor(Foma f,float partial,double time,boolean portrait){
        double t=f.age(partial),s=f.speech(partial);
        var act=f.action();
        String id=s>=0&&s<f.duration()?f.line():"";
        boolean bold=id.equals("nose");
        double seat=switch(act){case ENTER->ease(11,28,t); case SIT->1;case EXIT->1-ease(10,26,t);default->0;};
        // Use the driver's seat curve directly. Vanilla mob interpolation lags behind
        // the independently tracked cabin for several ticks after slowing to a stop.
        var p=act==Foma.Act.SIT||seat>0?new Vec3(-1.62+1.219*seat,0,-.25+.085*sin(PI*seat)):
            f.relative(f.getPosition(partial));
        boolean tyre=act==Foma.Act.CHECK&&p.x< -1.2&&abs(p.z+1.416)<.34;
        double phone=f.handset(partial);
        double reach=act==Foma.Act.LATCH?window(t,1,11,14,24):act==Foma.Act.CHECK&&!tyre?.75*window(t,2,15,37,52):0;
        double glasses=bold?window(s,8,18,24,34):act==Foma.Act.SHADES&&id.isEmpty()?window(t,4,16,24,37):0;
        double tilt=bold?window(s,16,27,64,78):.48*glasses;
        double point=0;
        double smile=bold?window(s,0,4,14,20)+.65*window(s,64,70,83,93):0;
        double gun=switch(act){
            case DRAW->Math.clamp(t/12,0,1);
            case HOLSTER->1-Math.clamp(t/12,0,1);
            case LOW,SHOVE,AIM,FIRE,RELOAD->1;
            default->f.weapon(partial);
        };
        double flash=act==Foma.Act.FIRE?1-ease(.5,1.95,t):0;
        double strike=act==Foma.Act.STRIKE||act==Foma.Act.JAB?window(t,-1,3,5,10):0;
        double cuff=act==Foma.Act.CUFF&&id.isEmpty()?window(t,0,10,26,39):0;
        double fall=act==Foma.Act.DOWN?window(t,1,17,40,67):0;
        double angry=switch(act){
            case WARN,AIM,BRACE,JAB,STRIKE,FIRE,RELOAD,SHOVE->1;
            case DRAW,HOLSTER,LOW->.65;
            default->0;
        };
        if(act==Foma.Act.WARN)point=max(point,window(t,0,6,17,28));
        if(gun>0||act==Foma.Act.DRAW||act==Foma.Act.HOLSTER||act==Foma.Act.STRIKE||act==Foma.Act.JAB||act==Foma.Act.BRACE){
            phone=reach=glasses=tilt=point=cuff=0;
        }
        double walk=sin(f.walkAnimation.position(partial)*1.12)*min(1,f.walkAnimation.speed(partial)*2.1);
        double look=portrait?portraitLook(f,time,partial):f.aim(partial)*(1-reach);
        double facing=seat>0?90+90*seat:-Mth.rotLerp(partial,f.yRotO,f.getYRot())-f.angle();
        double yaw=portrait?9:facing;
        double lean=-8*Math.clamp((f.hurtTime-partial)/9.,0,1);
        var held=f.getMainHandItem();
        boolean pistol=!portrait&&gun>0&&!held.isEmpty()
            &&BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace().equals("tacz");
        double reload=act==Foma.Act.RELOAD?Math.clamp(t/38.,0,1):0;
        var activity=activity(f,time,t,p,facing);
        if(!portrait&&f.roadside()&&f.curbAge(partial)<32)
            activity=new FomaArt.Activity(FomaArt.Task.CURB,f.curbAge(partial),0,0,0,0);
        var move=motion(f,partial,time,p,t,portrait,tyre);
        var speech=FomaArt.Expression.at(id,s,f.duration(),ease(0,1,visitor)*phone,f.travelling());
        boolean fighting=gun>0||switch(act){
            case DRAW,HOLSTER,BRACE,JAB,STRIKE,SHOVE,DOWN -> true;
            default -> false;
        };
        if(fighting||act==Foma.Act.ENTER||act==Foma.Act.EXIT)speech=FomaArt.Expression.NONE;
        if(seat>0){point=cuff=glasses=0;}
        if(!portrait){
            grip[6]=0;gripBase=pistol?p:null;gripYaw=yaw;gripLean=lean;
        }
        mesh.push();
        if(!portrait)mesh.move(p.x,seat>0?0:p.y,seat==1?-.25:p.z);
        mesh.ry(yaw);
        mesh.rx(lean);
        FomaArt.speak(mesh,time,portrait?0:walk,phone*(1-gun),reach,glasses,tilt,point,look,smile,
            0,f.reveal(),voice(f,s),portrait?0:seat,gun,flash,strike,cuff,fall,angry,id,s,reload,
            pistol,pistol?grip:null,f.elevation(partial),portrait?0:f.steering(partial),
            move,activity,speech,portrait?-1:f.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        mesh.pop();
    }
    private static int tint(int colour,int level){
        // This no-depth-write pass doesn't sample the vanilla lightmap.
        int n=48+level*13;
        return colour&0xff000000|((colour>>16&255)*n/243)<<16|((colour>>8&255)*n/243)<<8|(colour&255)*n/243;
    }
    private void finish(MultiBufferSource buffers){
        if(count>0){
            out=buffers.getBuffer(GLASS);
            var level=Minecraft.getInstance().level;
            int shade=Math.clamp(max(LightTexture.block(light),LightTexture.sky(light)-(level==null?0:level.getSkyDarken())),0,15);
            for(int i=0;i<count;i++){
                double[] data=translucent.get(i);boolean lit=data[13]>0;
                emit(data,lit?(int)data[12]:tint((int)data[12],shade),lit);
            }
        }
        matrix=null;out=null;
    }
    // Same expression, lip curve, hands and sunglasses as the world actor, in a clipped close-up.
    static void portrait(net.minecraft.client.gui.GuiGraphics g,Foma f,float partial){
        if(!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(f) instanceof RoadRenderer r))return;
        g.flush();
        var pose=g.pose();pose.pushPose();
        pose.translate(-56,229,182);pose.scale(109,-109,109);
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        r.count=0;r.matrix=pose.last();r.light=LightTexture.FULL_BRIGHT;
        r.out=buffers.getBuffer(PAINT);
        r.actor(f,partial,f.level().getGameTime()+partial,true);
        r.finish(buffers);buffers.endBatch();
        pose.popPose();
    }
    @Override public void render(Foma f,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int packed){
        // Cancel exactly the translation LevelRenderer used, including the first
        // frame after a position correction, before placing the shared car origin.
        var centre=f.rendered(partial);
        var origin=centre.subtract(Mth.lerp(partial,f.xOld,f.getX()),
            Mth.lerp(partial,f.yOld,f.getY()),Mth.lerp(partial,f.zOld,f.getZ()));
        pose.pushPose();pose.translate(origin.x,origin.y,origin.z);pose.mulPose(Axis.YP.rotationDegrees(f.heading(partial)));
        matrix=pose.last();
        light=LightTexture.pack(max(10,LightTexture.block(packed)),LightTexture.sky(packed));
        double time=f.level().getGameTime()+partial,door=f.door(partial);
        if(door>.36)CargoSheet.mark(pose.last().pose());
        int mask=0;
        for(int i=0;i<6;i++)if(!f.product(i).isEmpty())mask|=1<<i;
        count=0;out=buffers.getBuffer(PAINT);
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
            .subtract(centre).yRot(-f.heading(partial)*Mth.DEG_TO_RAD);
        boolean wet=f.engine()&&(f.whiteout()||f.level().isRaining())&&f.level().canSeeSky(net.minecraft.core.BlockPos.containing(centre).above(2));
        mesh.carView(eye.x,eye.y,eye.z,wet,f.engine());
        CarCabin.draw(mesh,f,door,mask,time,partial,centre);
        light=LightTexture.pack(max(11,LightTexture.block(packed)),LightTexture.sky(packed));
        mesh.eye(eye.x,eye.y,eye.z);
        mesh.push();
        try {
            if(f.action()==Foma.Act.SIT){mesh.rx(f.bodyPitch(partial));mesh.rz(f.bank(partial));}
            actor(f,partial,time,false);
        } finally {mesh.pop();mesh.endView();}
        finish(buffers);
        beam.prepare(GLASS,pose.last(),f,centre,partial,eye.lengthSqr());
        if(gripBase!=null&&grip[6]>0){
            pose.pushPose();
            pose.translate(gripBase.x,gripBase.y,gripBase.z);
            pose.mulPose(Axis.YP.rotationDegrees((float)gripYaw));
            pose.mulPose(Axis.XP.rotationDegrees((float)gripLean));
            pose.translate(grip[0],grip[1],grip[2]);
            pose.mulPose(Axis.YP.rotationDegrees((float)grip[3]));
            pose.mulPose(Axis.XP.rotationDegrees((float)grip[4]));
            pose.mulPose(Axis.ZP.rotationDegrees((float)grip[5]));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            Minecraft.getInstance().getItemRenderer().renderStatic(f,f.getMainHandItem(),ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                false,pose,buffers,f.level(),light,OverlayTexture.NO_OVERLAY,f.getId());
            pose.popPose();
        }
        if(eye.lengthSqr()<13*13&&!f.product(6).isEmpty()){
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees((float)f.bodyPitch(partial)));
            pose.mulPose(Axis.ZP.rotationDegrees((float)f.bank(partial)));
            var prop=f.product(6);
            boolean bottle=BuiltInRegistries.ITEM.getKey(prop.getItem()).getPath().equals("house_reserve");
            pose.translate(.418,bottle?.955:.958,-.712);
            if(bottle)pose.mulPose(Axis.ZP.rotationDegrees(-88));
            pose.scale(.164f,.164f,.164f);
            Minecraft.getInstance().getItemRenderer().renderStatic(prop,ItemDisplayContext.FIXED,
                light,OverlayTexture.NO_OVERLAY,pose,buffers,f.level(),f.getId()+6);
            pose.popPose();
        }
        if(door>.01&&eye.lengthSqr()<40*40)for(int i=0;i<6;i++){
            ItemStack item=f.product(i);
            if(item.isEmpty())continue;
            boolean block=Minecraft.getInstance().getItemRenderer().getModel(item,f.level(),null,0).isGui3d();
            boolean upper=i>=3;
            pose.pushPose();pose.translate((i%3-1)*.55,upper?(block?1.465:1.503):block?1.034:1.074,upper?2.032:2.035);
            float scale=upper?(block?.415f:.332f):block?.47f:.39f;
            if(BuiltInRegistries.ITEM.getKey(item.getItem()).getNamespace().equals("frostmarket")){
                pose.translate(0,upper?.017:.057,0);
                scale=upper?.315f:.397f;
            }
            if(i==5){pose.translate(0,0,.051);scale*=.68f;}
            if(i==3)pose.translate(0,0,.043);
            pose.scale(scale,scale,scale);
            if(block)pose.mulPose(Axis.YP.rotationDegrees(14));
            else pose.mulPose(Axis.XP.rotationDegrees(-12));
            Minecraft.getInstance().getItemRenderer().renderStatic(item,i==3?ItemDisplayContext.GUI:ItemDisplayContext.FIXED,
                LightTexture.pack(14,LightTexture.sky(packed)),OverlayTexture.NO_OVERLAY,pose,buffers,f.level(),f.getId()+i);
            pose.popPose();
        }
        pose.popPose();
    }
}
