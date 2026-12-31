package fw.beast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fw.beast.Bestiary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import static fw.beast.client.BeastMesh.*;

/** One reusable pose per visible entity. The server owns gameplay timing.
 * Local locomotion and secondary motion run between its action packets. */
final class BeastPose {
    final BeastMesh mesh;
    private final float[] previous,base,pose;
    private final Quaternionf q=new Quaternionf();
    private Clip last;
    private float start,progress;
    private int effectTick=-1;

    BeastPose(BeastMesh model){
        mesh=model;
        int n=model.bones.length*STRIDE;
        previous=new float[n];base=new float[n];pose=new float[n];
    }

    private String death(){
        return switch(mesh.id){
            case "aurora"->"veil";
            case "candle"->"fade";
            case "crystal"->"shatter";
            case "drift"->"split";
            case "mimic"->"burst";
            case "snowman"->"death";
            case "soldier"->"collapse";
            case "whaler"->"sink";
            default->"fall";
        };
    }

    private String local(LivingEntity e,float pt){
        float speed=e.walkAnimation.speed(pt);
        boolean moving=speed>.045f, fast=speed>.45f;
        return switch(mesh.id){
            case "aurora"->e.getDeltaMovement().y<-.24?"dive":"bank";
            case "bear"->e.swinging?"swipe":fast?"run":moving?"walk":"idle";
            case "blizzard"->moving?"walk":"idle";
            case "crystal"->moving?"creep":"lurk";
            case "drift"->e.onGround()?"idle":"hop";
            case "keeper"->moving?"stalk":"idle";
            case "mimic"->moving?"prowl":"gift";
            case "raven"->e instanceof Bat bat&&bat.isResting()?"perch":"flight";
            case "rimewolf"->e.swinging?"bite":fast?"run":moving?"stalk":"idle";
            case "snowman"->moving?"chase":"idle";
            case "soldier"->moving?"march":"idle";
            case "whaler"->e.isInWater()?"swim":moving?"walk":"hunt";
            case "witch"->fast?"run":moving?"walk":"ready";
            default->"idle";
        };
    }

    private void update(LivingEntity e,float pt,boolean small,float swelling){
        float age=e.tickCount+pt;
        String signal=Bestiary.clip(e);
        int ticks=Bestiary.duration(e);
        Clip action=signal==null||ticks<=0?null:mesh.clips.get(signal);
        boolean dying=e.deathTime>0;
        Clip clip;
        if(small){
            clip=mesh.clips.get("scatter");
            progress=((age+e.getId()%53)%17+17)%17/17f;
        }else if(dying){
            clip=mesh.clips.get(death());
            progress=Math.min((e.deathTime+pt)/19f,1);
        }else if(swelling>0){
            clip=mesh.clips.get("fuse");
            progress=swelling;
        }else if(e.hurtTime>0&&(action==null||action.loop())){
            clip=mesh.clips.get("hurt");
            progress=1-(e.hurtTime-pt)/Math.max(1,e.hurtDuration);
        }else if(action!=null){
            clip=action;
            float t=Bestiary.elapsed(e)+pt;
            progress=clip.loop()&&ticks>clip.duration()*1.5f?t/clip.duration()%1:t/ticks;
        }else{
            clip=mesh.clips.get(local(e,pt));
            float cycle=(age+Math.floorMod(e.getId(),71))/clip.duration();
            progress=clip.loop()?cycle%1:clip!=last?0:(age-start)/clip.duration();
        }
        if(last!=clip){
            System.arraycopy(base,0,previous,0,base.length);
            start=last==null?age-10:age;
            last=clip;
        }
        clip.sample(progress,base);
        float mix=(age-start)/(dying||"hurt".equals(clip.name())?1.8f:3.2f);
        if(mix>=0&&mix<1)BeastMesh.mix(previous,0,base,0,mix*mix*(3-2*mix),base);
        System.arraycopy(base,0,pose,0,base.length);
    }

    void draw(LivingEntity e,float pt,PoseStack ps,MultiBufferSource src,int light){
        boolean small=e instanceof Slime slime&&slime.getSize()==1;
        float swell=e instanceof Creeper creeper?creeper.getSwelling(pt):0;
        update(e,pt,small,swell);
        String action=last.name();
        float yaw=Mth.rotLerp(pt,e.yBodyRotO,e.yBodyRot);
        float look=Mth.wrapDegrees(Mth.rotLerp(pt,e.yHeadRotO,e.yHeadRot)-yaw);
        float scale=e.getScale()*e.getAgeScale();
        float flash=0;
        int tint=0xffffff,root=0;
        int anchor=-1;
        switch(mesh.id){
            case "aurora"->{
                scale*=.49f*(1+.15f*((Phantom)e).getPhantomSize());
                anchor=mesh.index("body");
            }
            case "bear"->scale*=.72f;
            case "candle"->scale=e.getBbHeight()/1.45f;
            case "crystal"->{
                yaw+=22; scale*=.78f;
                if(!e.onGround()&&action.equals("pounce")){
                    int y=mesh.index("body")*STRIDE+1;
                    pose[y]=Math.min(6.56f,pose[y]);
                }
            }
            case "drift"->{
                if(small){
                    root=mesh.bud;
                    int i=root*STRIDE;
                    pose[i]=pose[i+2]=pose[i+4]=pose[i+5]=0;
                    pose[i+1]=2.2f;pose[i+3]=0;pose[i+6]=1;
                    pose[i+7]=pose[i+8]=pose[i+9]=e.deathTime==0?1:Math.max(0,1-(e.deathTime+pt)/19);
                    scale=e.getBbWidth()/.506f;
                }else{
                    scale=.63f*e.getBbWidth();
                    if(!e.onGround()&&(action.equals("hop")||action.equals("bounce")))
                        pose[mesh.bank*STRIDE+1]=4.7f;
                }
            }
            case "mimic"->{
                scale*=.92f*(1+.12f*swell);
                if((int)(swell*10)%2==1)flash=Math.clamp(swell,.35f,1f);
                if(e instanceof Creeper c&&c.isPowered())tint=0xb6efff;
            }
            case "raven"->{
                scale*=.50f;
                if(mesh.ring>=0)pose[mesh.ring*STRIDE+7]=0;
                anchor=mesh.index("chest");
            }
            case "rimewolf"->scale*=.79f;
            case "whaler"->scale*=.9f;
            case "witch"->{
                scale*=.84f;
                if(action.equals("throw")&&progress>=.357f)
                    for(int i:mesh.hideOnThrow)pose[i*STRIDE+7]=0;
            }
        }
        if(e.deathTime==0&&mesh.head>=0&&anchor<0){
            float aim=Math.clamp(look,-60f,60f);
            boolean attack=action.equals("aim")||action.equals("fire")||action.equals("cast")||
                    action.equals("throw")||action.equals("hold");
            float bodyFollow=attack?.92f:.23f;
            yaw+=aim*bodyFollow;
            int j=mesh.head*STRIDE+3;
            q.set(pose[j],pose[j+1],pose[j+2],pose[j+3])
                .rotateY(-aim*(1-bodyFollow)*RAD)
                .rotateX(Math.clamp(Mth.rotLerp(pt,e.xRotO,e.getXRot()),-40f,40f)*RAD*.65f);
            pose[j]=q.x;pose[j+1]=q.y;pose[j+2]=q.z;pose[j+3]=q.w;
        }
        var client=Minecraft.getInstance();
        double distance=client.gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position());
        ps.pushPose();
        try{
            ps.mulPose(q.rotationY(-yaw*RAD));
            float k=scale/24;
            ps.scale(k,k,k);
            if(anchor>=0){
                int j=anchor*STRIDE;
                ps.translate(-pose[j],e.getBbHeight()*.49f/k-pose[j+1],-pose[j+2]);
            }
            int overlay=LivingEntityRenderer.getOverlayCoords(e,flash);
            float cutoff=distance<256?0:Math.min(3.2f,(float)(distance-256)/3100/(scale*scale));
            mesh.draw(ps,src,light,overlay,tint,cutoff,pose,q,root);
            if(mesh.id.equals("raven")&&!e.getMainHandItem().isEmpty()){
                mesh.attach(mesh.head,ps,pose,q);
                ps.translate(0,-4.1,8.678);
                ps.scale(8,8,8);
                client.getItemRenderer().renderStatic(e.getMainHandItem(),ItemDisplayContext.FIXED,
                    light,OverlayTexture.NO_OVERLAY,ps,src,e.level(),e.getId());
            }
        }finally{
            ps.popPose();
        }
        if(distance<900&&effectTick!=e.tickCount&&!client.isPaused()&&e.deathTime==0){
            effectTick=e.tickCount;
            accent(e,action);
        }
    }

    // Subtle local details between server-side attack effects. One emission
    // per scheduled tick even when shaders submit an extra shadow pass.
    private void accent(LivingEntity e,String action){
        int n=e.tickCount+e.getId();
        var level=e.level();
        var type=switch(mesh.id){
            case "aurora"->n%3==0?ParticleTypes.END_ROD:ParticleTypes.SNOWFLAKE;
            case "candle"->n%5==0?ParticleTypes.SMALL_FLAME:null;
            case "blizzard"->n%3==0?ParticleTypes.SNOWFLAKE:null;
            case "whaler"->e.isInWater()&&n%7==0?ParticleTypes.BUBBLE:null;
            case "raven"->!e.getMainHandItem().isEmpty()&&n%10==0?ParticleTypes.WAX_ON:null;
            case "crystal"->n%16==0&&!action.equals("sleep")?ParticleTypes.END_ROD:null;
            case "bear","rimewolf","snowman","drift"->e.onGround()&&e.walkAnimation.speed()>.24f&&
                n%5==0?ParticleTypes.SNOWFLAKE:null;
            case "mimic"->e instanceof Creeper c&&c.isPowered()&&n%3==0?ParticleTypes.ELECTRIC_SPARK:null;
            default->null;
        };
        if(type==null)return;
        float radius=e.getBbWidth()*.48f;
        float h=switch(mesh.id){
            case "candle"->1f;
            case "bear","rimewolf","snowman","drift"->.09f;
            case "whaler"->.88f;
            default->.58f;
        };
        level.addParticle(type,e.getX()+Mth.sin(n*2.7f)*radius,e.getY()+e.getBbHeight()*h,
            e.getZ()+Mth.cos(n*2.7f)*radius,0,.026,0);
    }
}
