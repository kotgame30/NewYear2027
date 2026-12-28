package frostfield;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Optional companion for a local singleplayer laboratory, never a campaign jar. */
@Mod(value=TestField.ID,dist=Dist.CLIENT)
@EventBusSubscriber(modid=TestField.ID,value=Dist.CLIENT)
public final class TestField {
    static final String ID="frostbases_field";
    static final KeyMapping OPEN=new KeyMapping("key.frostfield.open",InputConstants.Type.KEYSYM,InputConstants.KEY_F6,"key.categories.frostbases");
    private static volatile boolean field;
    private static boolean greeted,requested;
    private static volatile boolean field15;
    private static int heard;
    private static final SystemToast.SystemToastId WELCOME=new SystemToast.SystemToastId(9700L);
    static void entered(){
        greeted=true;
        SystemToast.forceHide(Minecraft.getInstance().getToasts(),WELCOME);
    }
    static boolean compass(ItemStack stack){
        if(!stack.is(Items.COMPASS))return false;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data!=null && data.copyTag().getBoolean("field14");
    }
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(OPEN);}
    @SubscribeEvent public static void labels(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
            manager->StreetSigns.reload());
    }
    // The local range's sight line is calibrated to Sensors.ray, not a
    // trigger. It is never registered in a campaign or multiplayer client.
    @SubscribeEvent public static void alignment(RenderLevelStageEvent e){
        if(!field15 || !field || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)return;
        if(Street.active()){StreetSigns.render(e);return;}
        var live=Exercises.read();
        if(!live.active() || !Exercises.first(live.key()))return;
        int bits=live.guard(),distance=bits>>>9;
        if(distance<2 || distance>5 || (bits&69)!=69)return;
        var mc=Minecraft.getInstance();
        if(!FieldTravel.available(mc) || mc.player==null)return;
        var eye=e.getCamera().getPosition();
        if(eye.distanceToSqr(129.5,62.5,3)>144)return;
        float a=(float)Math.min(1,Math.abs(eye.x-129.5)*2.8);
        if(a<.03f)return;
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var style=net.minecraft.client.renderer.RenderType.lines();
        var pen=buffers.getBuffer(style);
        boolean hit=(bits&256)!=0;
        float reach=distance-1.02f;
        pose.pushPose();
        pose.translate(129.5-eye.x,62.5-eye.y,4.99-eye.z);
        // One illuminated thread, a short travelling return and two spots
        // on the actual faces. Depth-tested like the in-world measuring tool.
        float r=hit?1f:.22f,g=hit?.26f:1f,b=hit?.11f:.85f;
        float t=mc.level.getGameTime()%48+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float z=-reach*(1-Math.abs(1-t/24));
        var m=pose.last();
        pen.addVertex(m,0,0,0).setColor(r,g,b,a*.72f).setNormal(m,0,0,-1);
        pen.addVertex(m,0,0,-reach).setColor(r,g,b,a*.72f).setNormal(m,0,0,-1);
        pen.addVertex(m,0,0,Math.min(0,z+.1f)).setColor(1f,1f,.86f,a).setNormal(m,0,0,-1);
        pen.addVertex(m,0,0,Math.max(-reach,z-.1f)).setColor(1f,1f,.86f,a).setNormal(m,0,0,-1);
        for(int i=0;i<2;i++){
            double spot=i==0?0:-reach;
            net.minecraft.client.renderer.LevelRenderer.renderLineBox(pose,pen,
                -.043,-.043,spot-.008,.043,.043,spot+.008,r,g,b,a*.78f);
        }
        pose.popPose();
        buffers.endBatch(style);
    }
    @SubscribeEvent public static void validate(ServerTickEvent.Post e){
        var s=e.getServer();
        FieldTravel.drain(s);
        var players=s.getPlayerList().getPlayers();
        field=Boolean.getBoolean("frostbases.field14") && players.size()==1 && FieldTravel.permitted(s,players.getFirst());
        if(field){
            var p=players.getFirst();
            field15=Exercises.ENABLED && p.getTags().contains("field15");
            if(field15 && Street.ENABLED && p.getTags().contains("street16"))Street.tick(p);
            else if(field15 && !Street.ENABLED)Exercises.tick(p);
        }
    }
    @SubscribeEvent public static void savedRunner(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        // A quit during a shot must not restore a hostile, AI-controlled
        // pillager from this private demonstration on the next launch.
        if(Street.ENABLED && e.loadedFromDisk() && !e.getLevel().isClientSide() &&
            e.getEntity() instanceof net.minecraft.world.entity.monster.Pillager p &&
            p.getTags().contains(StreetRunner.TAG) && p.getTags().contains("field15_target") &&
            p.getServer()!=null && !p.getServer().isDedicatedServer() && !p.getServer().isPublished())
            e.setCanceled(true);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){
        field=field15=false;FieldTravel.forget();Exercises.clear();Street.clear();
    }
    @SubscribeEvent public static void respawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event){
        if(!Exercises.ENABLED || !event.isWasDeath() || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
            || p.getServer()==null || p.getServer().isPublished() || p.getServer().isDedicatedServer() ||
            !p.getServer().isSingleplayerOwner(p.getGameProfile()) || !event.getOriginal().getTags().contains("field15"))return;
        Street.cloneTags(p,event.getOriginal());
        for(var tag:new String[]{"frostbases_playground","field14","field15","field15_built"})
            if(event.getOriginal().getTags().contains(tag))p.addTag(tag);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void stand(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        if(!field15 || !field || e.getHand()!=InteractionHand.MAIN_HAND ||
            e.getEntity().distanceToSqr(e.getPos().getCenter())>36)return;
        if(e.getLevel().isClientSide()){
            // Predict the handled use on the client as well. The normal
            // use-on packet still goes to the server. No second use in
            // air (opening a receiver, raising a shield, placing paper).
            var mc=Minecraft.getInstance();
            if(Street.active() && mc.player==e.getEntity() && FieldTravel.available(mc) &&
                Street.control(e.getEntity(),e.getPos())!=null){
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                e.setCanceled(true);
            }
            return;
        }
        if(!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) ||
            !FieldTravel.permitted(p.getServer(),p))return;
        if(Street.ENABLED?Street.hit(p,e.getPos()):Exercises.gallery(p,e.getPos()) || Exercises.repeatAt(p,e.getPos())){
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        requested=greeted=false;StreetAudition.stop();StreetSigns.clear();
        FieldScreen.forget();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void compass(InputEvent.InteractionKeyMappingTriggered event){
        var mc=Minecraft.getInstance();
        if(field && event.isUseItem() && event.getHand()==InteractionHand.MAIN_HAND && mc.screen==null
            && FieldTravel.available(mc) && compass(mc.player.getMainHandItem())){
            if(Street.active() && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit &&
                hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && Street.control(mc.player,hit.getBlockPos())!=null)return;
            event.setCanceled(true);
            event.setSwingHand(false);
            requested=true;
        }
    }
    @SubscribeEvent public static void step(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(Street.ENABLED)StreetAudition.step(mc);
        if(field15 && heard!=Exercises.episode){
            heard=Exercises.episode;
            frostbases.client.DeviceMix.leaveSite();
        }
        while(OPEN.consumeClick())if(mc.screen==null)requested=true;
        if(!field || !FieldTravel.available(mc)){requested=false;return;}
        if(Street.ENABLED){
            greeted=true;
            if(requested){
                requested=false;
                if(mc.screen==null && Street.active())mc.setScreen(new StreetScreen());
            }
            return;
        }
        if(field15 && !greeted && mc.screen==null && !mc.options.hideGui && mc.player.tickCount>55){
            greeted=true;
            mc.getToasts().addToast(SystemToast.multiline(mc,WELCOME,Component.literal(Exercises.EMERGENCY?"Одноразовая копия":"Пройди через луч"),
                Component.literal(Exercises.EMERGENCY?"Пульт перед тобой. Кассета во второй ячейке.":"Иди по медной полосе. F6 — повтор, смена роли и другие схемы.")));
        }
        if(!greeted && mc.screen==null && !mc.options.hideGui && mc.player.tickCount>55){
            greeted=true;
            mc.getToasts().addToast(SystemToast.multiline(mc,WELCOME,Component.literal("Поле № 14  ·  "+OPEN.getTranslatedKeyMessage().getString()),
                Component.literal("Стенды, схемы и сценки со звуком. Компас в девятой ячейке.")));
        }
        if(requested){
            requested=false;
            if(mc.screen==null){
                if(field15 && Exercises.EMERGENCY)
                    mc.player.displayClientMessage(Component.literal("Одноразовая копия · выйди из игры и запусти «Полигон», чтобы вернуться"),true);
                else mc.setScreen(field15?new BenchScreen():new FieldScreen());
            }
        }
    }
}
