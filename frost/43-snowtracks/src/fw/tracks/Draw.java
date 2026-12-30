package fw.tracks;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid="frosttracks",value=Dist.CLIENT)
public final class Draw {
    record Visible(Tracks.Stamp s,long until){}
    static final Map<Integer,Visible> marks=new LinkedHashMap<>();
    static final RenderType TYPE=RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath("frosttracks","textures/sole.png"));
    static final float[] U={0,0,1,1},V={0,1,1,0};
    static int actions;
    static final Map<Integer,Long> inspected=new HashMap<>();
    static void receive(Tracks.Focus msg){
        actions=msg.actions();
        var l=Minecraft.getInstance().level;
        if(l!=null)for(int id:msg.suspect())inspected.put(id,l.getGameTime()+60);
    }
    static boolean handles(net.minecraft.world.item.ItemStack stack,net.minecraft.world.InteractionHand hand){
        if(stack.is(net.minecraft.world.item.Items.SNOWBALL))return (actions&1)!=0;
        var p=Minecraft.getInstance().player;
        return (actions&2)!=0&&stack.isEmpty()&&hand==net.minecraft.world.InteractionHand.MAIN_HAND
            &&p!=null&&!p.getOffhandItem().is(net.minecraft.world.item.Items.SNOWBALL);
    }
    static void receive(Tracks.Batch batch){
        ClientLevel l=Minecraft.getInstance().level;if(l==null)return;
        for(int id:batch.remove())marks.remove(id);
        for(var s:batch.add())marks.put(s.id(),new Visible(s,l.getGameTime()+s.life()-s.age()));
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ClientLevel){marks.clear();inspected.clear();actions=0;}}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES||marks.isEmpty())return;
        var mc=Minecraft.getInstance();var l=mc.level;if(l==null)return;
        var cam=e.getCamera().getPosition();var matrix=e.getPoseStack().last();
        var buffers=mc.renderBuffers().bufferSource();var out=buffers.getBuffer(TYPE);
        long now=l.getGameTime();
        inspected.values().removeIf(t->t<=now);
        boolean hunter=mc.player!=null&&mc.player.getPersistentData().getLong("fwHunterVisual")>now;
        for(var it=marks.values().iterator();it.hasNext();){
            var v=it.next();var s=v.s();long left=v.until-now;
            if(left<=0){it.remove();continue;}
            double x=s.x()-cam.x,y=s.y()-cam.y,z=s.z()-cam.z;
            if(y>=0||x*x+y*y+z*z>576||!Tracks.exposed(l,s.block(),s.height()))continue;
            double a=s.angle()*Math.PI/128,c=Math.cos(a),q=Math.sin(a);
            int alpha=(int)(226*Math.min(1,left/(s.life()*.78)));
            double pulse=inspected.containsKey(s.id())?Math.min(1,(inspected.get(s.id())-now)/12.)*(.83+.17*Math.sin(now*.33)):0;
            int green=255-(int)(64*pulse),blue=255-(int)(191*pulse);
            int light=LevelRenderer.getLightColor(l,s.block().above());
            for(int i=0;i<4;i++){
                double along=(U[i]-.5)*.37,side=(V[i]-.5)*.205;
                out.addVertex(matrix,(float)(x+c*along-q*side),(float)(y+.004+.00015*(s.id()&7)),(float)(z+q*along+c*side))
                .setColor(hunter&&pulse==0?80:255,green,blue,pulse>0?Math.max(alpha,(int)(245*pulse)):hunter?Math.min(255,alpha*2):alpha).setUv(U[i],s.left()?1-V[i]:V[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(hunter||pulse>.05?0xf000f0:light).setNormal(matrix,0,1,0);
            }
        }
        buffers.endBatch(TYPE);
    }
}
