package fw.aware;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Two separate animations. Inventory observation never grants or consumes a book. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class VolumeScene {
    private static final int[] GET={3350,3900,4050,4550}, READ={4200,4350,4600,5000};
    private static final ArrayDeque<Integer> queue=new ArrayDeque<>();
    private static SimpleSoundInstance voice;
    private static int active=-1;
    private static long began;
    private VolumeScene(){}
    static int tier(int root){
        return switch(Chapters.owner(root).kind()){
            case "uncommon" -> 0;
            case "rare" -> 1;
            case "epic" -> 2;
            case "legendary" -> 3;
            default -> throw new IllegalArgumentException("Unknown volume "+root);
        };
    }
    static int pickupMs(int root){return GET[tier(root)];}
    static int readMs(int root){return READ[tier(root)];}
    static long elapsed(){return active<0?0:Math.max(0,SkillBook.time()-began);}
    static int current(){return active;}
    static void stopCue(){
        if(voice!=null){
            Minecraft.getInstance().getSoundManager().stop(voice);
            voice=null;
        }
    }
    private static void sound(int root,boolean reading){
        stopCue();
        String key="volume_"+Chapters.owner(root).kind()+(reading?"_read":"_get");
        var id=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosteye",key));
        voice=SimpleSoundInstance.forUI(id,1f,reading?.61f:.51f);
        Minecraft.getInstance().getSoundManager().play(voice);
    }
    static void acquired(int root){
        if(!Chapters.root(root)||root==active||queue.contains(root))return;
        queue.addLast(root);
        start(Minecraft.getInstance());
    }
    private static void start(Minecraft mc){
        if(active>=0||mc.screen!=null||mc.level==null||mc.player==null||queue.isEmpty()||mc.isPaused())return;
        active=queue.removeFirst();began=SkillBook.time();sound(active,false);
    }
    static void reading(int root){
        // A fast right click goes straight to the spread even if the pickup is in flight.
        queue.remove((Integer)root);
        active=-1;
        sound(root,true);
    }
    static void clear(){queue.clear();active=-1;stopCue();}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||!mc.player.isAlive()){clear();return;}
        if(active>=0&&elapsed()>=pickupMs(active))active=-1;
        start(mc);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        if(active<0)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null||mc.options.hideGui||mc.player.isSpectator())return;
        // Never obstruct fighting, aiming, or the hotbar. No screen steals mouse input.
        if(mc.player.hurtTime>0||mc.options.keyAttack.isDown()||mc.player.isUsingItem()){
            active=-1;stopCue();return;
        }
        draw(event.getGuiGraphics(),active,elapsed(),false);
    }
    static void draw(GuiGraphics g,int id,long elapsed,boolean reading){
        int duration=reading?readMs(id):pickupMs(id);
        if(elapsed<0||elapsed>=duration)return;
        int w=g.guiWidth(),h=g.guiHeight();
        float s=Math.min(w/1280f,h/720f)*(reading?1f:.835f);
        float centre=h*.5f;
        if(!reading){
            // The R13 skull, selected item and custom vitals use a fixed number of GUI
            // units. Keep the final star and the longest two-line title above them.
            float safeBottom=h-Math.min(80f,h*.34f);
            s=Math.min(s,safeBottom/686f);
            centre=Math.min(h*.439f,safeBottom-322*s);
        }
        g.flush();
        g.pose().pushPose();
        try{
            g.pose().translate(w*.5f,centre,175);g.pose().scale(s,s,1);g.pose().translate(-640,-360,0);
            VolumeFX.render(g,id,elapsed/(double)duration,reading,w/s,h/s,360-centre/s);
        }finally{
            g.flush();
            g.pose().popPose();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }
}
