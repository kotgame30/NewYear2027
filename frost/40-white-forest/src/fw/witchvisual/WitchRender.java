package fw.witchvisual;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
public final class WitchRender extends EntityRenderer<WitchMob>{
    static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(WitchMod.ID,"animation/atlas.png");
    static final Logger LOG=LogUtils.getLogger();static volatile WitchBank bank;static boolean failed;
    private final java.util.WeakHashMap<WitchMob,WitchFooting> stances=new java.util.WeakHashMap<>();
    private record TerrainCache(int start,int clip,long bucket,WitchTerrain.Projector projector){} private final java.util.WeakHashMap<WitchMob,TerrainCache> terrainCache=new java.util.WeakHashMap<>();
    private int traced=-1,previousClip=-1,previousPhase=-1;private long renderTotal=0,renderMax=0,renderFrames=0;
    public WitchRender(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.45f;}
    @Override protected float getShadowRadius(WitchMob mob){
        // The entity is stationary in a root-motion demo, and is already at
        // the destination halfway through a dash. Never leave a second shadow.
        if(mob.isNoAi()||mob.inTransit())return 0;
        return shadowRadius*mob.silhouette(mob.frame(0),0);
    }
    private static final boolean PROFILE=Boolean.getBoolean("fw.witch.qa") || Boolean.getBoolean("fw.witch.aiqa")
        || Boolean.getBoolean("fw.witch.profile");
    private static float locomotion(int id,float stride,int sign,int ticks) {
        float t=stride%ticks;
        return id==4 && sign<0 ? ticks-t : t;
    }

    // Slightly lift the shadow floor. Mask emission and the room's daylight still use the lightmap.
    static int witchLight(int light) {
        int block=net.minecraft.client.renderer.LightTexture.block(light);
        return net.minecraft.client.renderer.LightTexture.pack(Math.max(block,10),
            Math.max(9,net.minecraft.client.renderer.LightTexture.sky(light)));
    }
    @Override public boolean shouldRender(WitchMob mob,net.minecraft.client.renderer.culling.Frustum frustum,double x,double y,double z){
        if (super.shouldRender(mob,frustum,x,y,z)||((mob.castLocked()||mob.isNoAi())&&frustum.isVisible(mob.getBoundingBox().inflate(20,8,20)))) return true;
        var field=mob.mistCenter();
        return field!=null && frustum.isVisible(net.minecraft.world.phys.AABB.ofSize(field,9,3,9));
    }
    @Override public ResourceLocation getTextureLocation(WitchMob mob){return ATLAS;}
    @Override public void render(WitchMob mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(failed)return;
        try{
            if(bank==null){bank=WitchStreaming.get();LOG.info("FROST WITCH bank READY meshes={}",bank.all.size());}
            WitchBank.Clip c=bank.clip(mob.clip(),mob.phase());
            float elapsedClip=mob.frame(partial), f=elapsedClip;
            boolean ai=!mob.isNoAi();
            float rx=0,rz=0,px=0,pz=0,pf=0,mix=0;
            WitchBank.Clip prev=null;
            int id=mob.clip(),old=mob.previousClip();
            if(id<=5) {
                f=ai&&id>=2 ? locomotion(id,mob.visualStride(partial),mob.strideSign(),c.ticks) : elapsedClip%c.ticks;
                if(ai) {
                    rx=WitchStride.rootX(id,f,c.ticks);
                    rz=WitchStride.rootZ(id,f,c.ticks);
                }
            }
            if(ai&&old>=1&&old<=17&&mob.previousEndFrame()>0&&old!=9) {
                mix=WitchStride.previousWeight(id,old,elapsedClip);
                if(mix>0) {
                    prev=bank.clip(old,mob.previousPhase());
                    pf=old==1?mob.previousEndFrame()%prev.ticks:
                        old<=5?locomotion(old,mob.visualPreviousStride(),mob.previousSign(),prev.ticks):
                        Math.min(prev.ticks,mob.previousEndFrame());
                    px=WitchStride.rootX(old,pf,prev.ticks);
                    // The entity itself is already at the arrival point when DASH recovers.
                    pz=old==13&&pf>=WitchSpellGeometry.DASH_WARP ? (float)WitchSpellGeometry.DASH_DISTANCE:WitchStride.rootZ(old,pf,prev.ticks);
                }
            }
            light=witchLight(light);
            // Hits that don't interrupt the cast still elicit a small, fast flinch.
            c.reaction(ai && mob.hurtTime>0 && id!=7 && id!=8 && id!=9?
                10f-mob.hurtTime+partial : -1f, id<=6, (mob.tickCount+mob.hurtTime)%2==0?1:-1);
            if(PROFILE&&!mob.isReflection()&&(previousClip!=mob.clip()||previousPhase!=mob.phase())){if(renderFrames>0)LOG.info("FROST WITCH RENDER STATS clip={} phase={} frames={} averageMs={} maxMs={}",previousClip,previousPhase,renderFrames,renderTotal/(renderFrames*1000000.0),renderMax/1000000.0);renderFrames=0;renderTotal=0;renderMax=0;traced=-1;previousClip=mob.clip();previousPhase=mob.phase();LOG.info("FROST WITCH clip READY name={} phase={} instances={} frames={}",c.name,c.phase,c.instances(),c.frames);}
            int ti=(int)Math.min(c.ticks,f);
            if(Boolean.getBoolean("fw.witch.qa")&&ti!=traced&&(ti%10==0||ti==c.ticks)){traced=ti;LOG.info("FROST WITCH FRAME name={} tick={} activeMorphs={} morphSignature={}",c.name,ti,c.movingMorphs(ti),Long.toUnsignedString(c.morphSignature(ti),16));}
            long begin=PROFILE?System.nanoTime():0;pose.pushPose();
            try {
            WitchAttackLayout layout=ai&&mob.castLocked()&&id>=10&&id<=17?new WitchAttackLayout(id,mob.castOrigin(),mob.lockedPoint(),mob.lockedYaw(),mob.spentProjectiles()):null;if(layout!=null){layout.launched=mob.launchedProjectiles(); long bucket=mob.level().getGameTime()/5;TerrainCache tc=terrainCache.get(mob);if(tc==null||tc.start()!=mob.castStartTick()||tc.clip()!=id||tc.bucket()!=bucket){tc=new TerrainCache(mob.castStartTick(),id,bucket,new WitchTerrain.Projector(mob.level(),layout));terrainCache.put(mob,tc);}layout.terrain=tc.projector();var origin=mob.castOrigin();pose.translate(origin.x-net.minecraft.util.Mth.lerp(partial,mob.xo,mob.getX()),origin.y-net.minecraft.util.Mth.lerp(partial,mob.yo,mob.getY()),origin.z-net.minecraft.util.Mth.lerp(partial,mob.zo,mob.getZ()));yaw=mob.lockedYaw();}pose.mulPose(Axis.YP.rotationDegrees(-yaw));if(mob.clip()>=18&&mob.actorRole()>=2)pose.translate(mob.actorRole()==2?3.6:-3.6,0,0);
            pose.pushPose();
            try {
            // Rotate the character in place, keeping spell telegraphs at their locked world bearing.
            if(mix>0)pose.mulPose(Axis.YP.rotationDegrees(net.minecraft.util.Mth.wrapDegrees(yaw-mob.previousYaw())*mix));
            WitchFooting stance=null;
            if(ai&&WitchStride.moving(id)){
                stance=stances.computeIfAbsent(mob,unused->new WitchFooting());
                stance.begin(id,f,mix,
                    net.minecraft.util.Mth.lerp(partial,mob.xo,mob.getX()),
                    net.minecraft.util.Mth.lerp(partial,mob.zo,mob.getZ()),
                    yaw-net.minecraft.util.Mth.wrapDegrees(yaw-mob.previousYaw())*mix,
                    mob.level().getGameTime()+(double)partial);
            }
            float alpha=mob.silhouette(f,partial);
            RenderType solid=alpha<1||c.fadesCopies(f)?RenderType.entityTranslucent(ATLAS):RenderType.entityCutoutNoCull(ATLAS);
            c.render(buffers.getBuffer(solid),pose.last(),f,light,false,mob.destroyedMask(),mob.actorRole(),rx,rz,prev,pf,px,pz,mix,layout,ai&&mob.phase()==2&&mob.actorRole()==1&&!mob.isReflection(),alpha,stance);
            c.render(buffers.getBuffer(RenderType.entityTranslucent(ATLAS)),pose.last(),f,light,true,mob.destroyedMask(),mob.actorRole(),rx,rz,prev,pf,px,pz,mix,layout,ai&&mob.phase()==2&&mob.actorRole()==1&&!mob.isReflection(),alpha,stance);
            WitchEffects.posedCues(mob,c,f,partial,pose,buffers,alpha);
            } finally { pose.popPose(); }
            WitchEffects.draw(mob,c,f,layout,pose,buffers);
            } finally { pose.popPose(); }
            WitchEffects.mist(mob,c,partial,pose,buffers);
            if(PROFILE){long elapsed=System.nanoTime()-begin;renderTotal+=elapsed;renderFrames++;renderMax=Math.max(renderMax,elapsed);}
            super.render(mob,yaw,partial,pose,buffers,light);
        }catch(Exception e){failed=true;LOG.error("FROST WITCH visual render failed",e);}
    }
}
