package fw.market.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fw.market.Settlement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Vector3f;
import software.bernie.geckolib.event.GeoRenderEvent;
import static java.lang.Math.*;

/** Draw on the existing actor pass. Groundwork owns transforms, ID, reach,
 * choreography and movement. Removing the wardrobe restores its own Geo model. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class WorkRenderer implements Mesh.Surface {
    private static final ResourceLocation GRAIN=ResourceLocation.fromNamespaceAndPath("frostmarket","textures/entity/workshop.png");
    private static final RenderType PAINT=RenderType.entityCutoutNoCull(GRAIN);
    private static final RenderType SHEET=RenderType.entityTranslucent(GRAIN);
    private MultiBufferSource source;
    private static final WorkRenderer painter=new WorkRenderer();
    private final Vector3f ratio=new Vector3f();
    final Mesh mesh=new Mesh(this);
    final Carving.WorkPose pose=new Carving.WorkPose();
    private final Mechanic mechanic=new Mechanic(this);
    private final Tailor tailor=new Tailor(this);
    private final Archivist archivist=new Archivist(this);
    private final Dispatch clerk=new Dispatch(this);
    private final Diver diver=new Diver(this);
    private final Stoker stoker=new Stoker(this);
    private PoseStack.Pose matrix;
    private VertexConsumer out;
    int light;
    int tile;
    static ResourceLocation grain(){return GRAIN;}
    private boolean icon;
    @SubscribeEvent public static void name(RenderNameTagEvent e){
        if(!Workshop.empty()&&Workshop.dressed(Settlement.actor(e.getEntity())))e.setCanRender(TriState.FALSE);
    }
    private Carving model(String id){
        return switch(id){
            case "beaver" -> mechanic;
            case "sable" -> tailor;
            case "crow" -> archivist;
            case "yeti" -> stoker;
            case "walrus" -> diver;
            case "grinch" -> clerk;
            default -> null;
        };
    }
    @SubscribeEvent public static void actor(GeoRenderEvent.Entity.Pre event){
        if(Workshop.empty())return;
        var e=event.getEntity();
        if(e==null||e.isInvisible())return;
        var id=Settlement.actor(e);
        if(!Workshop.dressed(id))return;
        var r=painter;var sculpt=r.model(id);
        if(sculpt==null)return;
        var a=Workshop.of(id,e);
        var mc=Minecraft.getInstance();
        float partial=event.getPartialTick();
        var camera=mc.gameRenderer.getMainCamera().getPosition().subtract(e.getPosition(partial));
        var state=event.getPoseStack();
        event.setCanceled(true);
        state.pushPose();
        // PreRender is after withScale and before the original pose rotations.
        var ratio=state.last().pose().getScale(r.ratio);
        if(ratio.x>.001&&ratio.y>.001&&ratio.z>.001)state.scale(1/ratio.x,1/ratio.y,1/ratio.z);
        int light=event.getPackedLight();
        r.begin(state,event.getBufferSource(),LightTexture.pack(max(6,LightTexture.block(light)),LightTexture.sky(light)),false);
        var m=r.mesh;m.eye(camera.x,camera.y,camera.z);m.push();
        m.ry(-Mth.rotLerp(partial,e.yRotO,e.getYRot()));
        r.pose.sample(a,partial,false);
        if(e instanceof groundwork.SableTailor s)r.pose.gaze=Mth.lerp(a.directed(r.pose.now),s.renderSeatedLook(partial)*s.renderLookBlend(partial),a.turn);
        sculpt.sculpt();
        m.pop();r.finish();state.popPose();
    }
    private final DressForm stand=new DressForm(this);
    static void mannequin(GuiGraphics g,int x,int y,int height,int colour,double turn,boolean extra,boolean show,int inspect){
        var r=painter;var pose=g.pose();g.flush();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();pose.translate(x,y,87);float unit=height*16f/31;
        pose.scale(unit,-unit,unit);Lighting.setupForEntityInInventory();
        try{
            r.begin(pose,buffers,LightTexture.FULL_BRIGHT,true);
            var m=r.mesh;m.eye(0,2.1,50);m.push();m.rx(6);
            var model=r.stand;model.cloth=colour;model.turn=turn;model.extra=extra;model.show=show;model.inspect=inspect;
            boolean prior=r.pose.portrait;r.pose.portrait=true;
            model.sculpt();r.pose.portrait=prior;
            m.pop();r.finish();buffers.endBatch(PAINT);
        }finally{
            Lighting.setupFor3DItems();pose.popPose();
        }
    }
    static boolean portrait(GuiGraphics g,String id,double x,double y,double size){
        return figure(g,id,x,y,size,15,true);
    }
    static boolean figure(GuiGraphics g,String id,double x,double y,double size,double angle,boolean cropped){
        var a=Workshop.byRole(id);var r=painter;
        var model=r.model(id);
        if(model==null||a==null||a.actor.isRemoved())return false;
        var mc=Minecraft.getInstance();
        var state=g.pose();g.flush();
        state.pushPose();state.translate(x,y,89);state.scale((float)size,(float)-size,(float)size);
        var buffers=mc.renderBuffers().bufferSource();
        Lighting.setupForEntityInInventory();
        try{
            r.begin(state,buffers,LightTexture.FULL_BRIGHT,true);
            var m=r.mesh;m.eye(0,1.35,50);m.push();m.ry(angle);
            r.pose.sample(a,mc.getTimer().getGameTimeDeltaPartialTick(false),true);
            r.pose.cropped=cropped;
            model.sculpt();
            m.pop();r.finish();buffers.endBatch(PAINT);
        }finally{
            Lighting.setupFor3DItems();state.popPose();
        }
        return true;
    }
    void begin(PoseStack stack,MultiBufferSource buffers,int light,boolean icon){
        this.light=light;this.icon=icon;tile=0;
        source=buffers;matrix=stack.last();out=buffers.getBuffer(PAINT);
    }
    void sheet(boolean pane){out=source.getBuffer(pane?SHEET:PAINT);}
    void finish(){mesh.endView();source=null;out=null;matrix=null;}
    @Override public void face(double[] v,int color,boolean lit){
        double ax=v[3]-v[0],ay=v[4]-v[1],az=v[5]-v[2];
        double bx=v[9]-v[0],by=v[10]-v[1],bz=v[11]-v[2];
        double x=ay*bz-az*by,y=az*bx-ax*bz,z=ax*by-ay*bx;
        double length=sqrt(x*x+y*y+z*z);
        if(length<1.e-12)return;
        float nx=(float)(x/length),ny=(float)(y/length),nz=(float)(z/length);
        float u=((tile%4)*64+1.5f)/256,vv=((tile/4)*64+1.5f)/128;
        float w=tile==0?0:Math.min(60,(int)(.5+32*sqrt(ax*ax+ay*ay+az*az)))/256f;
        float h=tile==0?0:Math.min(60,(int)(.5+32*sqrt(bx*bx+by*by+bz*bz)))/128f;
        if(icon){
            double gain=lit?1.22:.97+.18*ny+.07*nz-.137*nx;
            // Keep the tonal step between the blue-black feathers and the
            // plum wool under the flat light used by the inventory renderer.
            int high=max(max((color>>16)&255,(color>>8)&255),color&255);
            if(high<140)gain+=.43*(1-high/140.);
            int rd=min(255,(int)(((color>>16)&255)*gain));
            int gr=min(255,(int)(((color>>8)&255)*gain)),bl=min(255,(int)((color&255)*gain));
            color=0xff000000|rd<<16|gr<<8|bl;
            nx=0;ny=1;nz=0;
        }
        for(int i=0;i<12;i+=3)out.addVertex(matrix,(float)v[i],(float)v[i+1],(float)v[i+2])
            .setColor(color).setUv(i==3||i==6?u+w:u,i<6?vv+h:vv).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(lit?LightTexture.FULL_BRIGHT:light).setNormal(matrix,nx,ny,nz);
    }
}
