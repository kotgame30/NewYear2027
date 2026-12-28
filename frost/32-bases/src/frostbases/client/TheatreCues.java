package frostbases.client;

import frostbases.*;
import frostbases.EquipmentSeries.Cue;
import frostbases.EquipmentSeries.Signal;
import java.util.IdentityHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Optional local reactions. Never mute, replace or rebroadcast a server signal.
 * Play once at the animation cue, or discard it. Nothing waits for quiet. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class TheatreCues {
    private static ClientLevel scene;
    private static PrivateHistory history;
    private static PrivateClip active,motion;
    private static final java.util.Set<SoundInstance> music=
        java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private static Panel panel;
    private static PowerNode horn;
    private static long now,drill,quiet,nextMotion;
    private static final IdentityHashMap<BlockEntity,Long> alerts=new IdentityHashMap<>();
    private TheatreCues(){}
    private static boolean repeats;
    private static boolean privateField(){
        var mc=Minecraft.getInstance();
        if(!Boolean.getBoolean("frostbases.field14") || !Boolean.getBoolean("frostbases.yard")
            || mc.player==null || !mc.hasSingleplayerServer())return false;
        var local=mc.getSingleplayerServer();
        return local!=null && !local.isPublished() && !local.isDedicatedServer()
            && local.isSingleplayerOwner(mc.player.getGameProfile());
    }
    /** A local listener can opt in to repeated takes on the separate demonstration field.
     * Live event, sightline, priority and the one-voice rule still apply. */
    public static boolean rehearsal(){return repeats && privateField();}
    public static void rehearsal(boolean flag){repeats=flag && privateField();}

    /** Client-only projection API. The add-on supplies an unplaced object.
     * No live machine can be selected here, including a real tutorial station. */
    public static boolean project(BlockEntity detached,String key){
        var mc=Minecraft.getInstance();
        if(!privateField() || mc.screen==null || mc.level==null || detached.getLevel()!=mc.level ||
            mc.level.getBlockEntity(detached.getBlockPos())==detached)return false;
        WorkshopTheatre.present(detached,key);
        return true;
    }
    public static void photo(net.minecraft.client.gui.GuiGraphics g,String key,float t){
        if(privateField() && ("pair".equals(key) || "proof".equals(key)))PrivatePrint.stamp(g,key,t,t>=15);
    }
    private static ResourceLocation id(String key){
        return ResourceLocation.fromNamespaceAndPath(FrostBases.ID,key);
    }
    private static boolean viewer(Minecraft mc){
        return mc.player!=null && mc.level!=null && mc.level==scene && mc.player.isAlive() &&
            !mc.player.isSpectator() && mc.getCameraEntity()==mc.player;
    }
    static boolean propsEnabled(){
        var mc=Minecraft.getInstance();
        return viewer(mc) && LocalSound.enabled() && mc.player.hurtTime==0 && now>=quiet && alerts.isEmpty();
    }
    static boolean visibleProp(BlockEntity prop){
        return Minecraft.getInstance().screen==null && visible(prop,7) && side(prop,InatorButton.facing(prop));
    }
    private static boolean side(BlockEntity prop,Direction face){
        var toEye=Minecraft.getInstance().player.getEyePosition().subtract(prop.getBlockPos().getCenter());
        return toEye.dot(Vec3.atLowerCornerOf(face.getNormal()))>.15;
    }
    private static boolean upper(BlockPos pos){
        return scene.hasChunkAt(pos) && BuiltInRegistries.BLOCK.getKey(scene.getBlockState(pos).getBlock())
            .equals(id("frame"));
    }
    static boolean visible(BlockEntity prop,int reach){return witness(prop,reach,true);}
    static boolean nearby(BlockEntity prop,int reach){return witness(prop,reach,false);}
    private static boolean witness(BlockEntity prop,int reach,boolean looking){
        var mc=Minecraft.getInstance();
        if(!viewer(mc) || prop==null || prop.isRemoved() || prop.getLevel()!=scene)return false;
        BlockPos at=prop.getBlockPos();
        var eye=mc.player.getEyePosition();
        if(!at.closerToCenterThan(eye,reach) || !scene.hasChunkAt(at) || scene.getBlockEntity(at)!=prop)return false;
        if(prop instanceof PowerNode n && (n.lined() || n.type()==PowerType.SECRET ||
            n.type().door() && !InatorButton.visibleScanner(n) && InatorButton.fitting(n)==null))return false;
        boolean tall=prop instanceof Node n && n.tall();
        Vec3 centre=at.getCenter().add(0,tall?.45:0,0);
        if(looking && centre.subtract(eye).normalize().dot(mc.player.getLookAngle())<.71)return false;
        var hit=scene.clip(new ClipContext(eye,centre,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()==HitResult.Type.MISS)return true;
        var block=hit.getBlockPos();
        return block.equals(at) || (tall && block.equals(at.above()) && upper(block)) ||
            prop instanceof PowerNode && ControlFace.root(scene,block)==prop;
    }

    private static BlockEntity target(){
        var mc=Minecraft.getInstance();
        if(!(mc.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)return null;
        var at=hit.getBlockPos();
        if(!scene.hasChunkAt(at))return null;
        if(upper(at))at=at.below();
        if(scene.getBlockEntity(at) instanceof Node node)return node;
        return ControlFace.root(scene,at);
    }

    private static boolean present(ResourceLocation id){
        var sounds=Minecraft.getInstance().getSoundManager().getSoundEvent(id);
        return sounds!=null && sounds.getWeight()>0;
    }
    private static boolean manual(Cue cue){
        var sounds=Minecraft.getInstance().getSoundManager().getSoundEvent(id(cue.path()));
        return sounds!=null && sounds.getWeight()>0 &&
            sounds.getSound(RandomSource.create()).getLocation().getPath().startsWith("local/");
    }
    static boolean available(String key,boolean spontaneous){
        return propsEnabled() && history!=null && active==null && history.ready(key,spontaneous);
    }
    private static int draw(){return ThreadLocalRandom.current().nextInt(100);}
    // Mild first-evening bias, bounded droughts for an attentive player.
    // These are eligible completed actions, never render frames or power ticks.
    private static final java.util.Map<String,Integer> misses=new java.util.HashMap<>();
    private static final java.util.Map<String,Boolean> second=new java.util.HashMap<>();
    static boolean chance(String key,int percent){
        if(rehearsal())return true;
        int n=misses.getOrDefault(key,-1);
        boolean yes=n<0 || draw()<Math.min(100,Math.max(26,percent)+Math.max(0,n-2)*19);
        misses.put(key,yes?0:Math.max(n,0)+1);
        return yes;
    }
    static boolean chooseSecond(String key){
        if(rehearsal())return alternate();
        return second.compute(key,(k,previous)->previous==null?draw()<50:!previous);
    }
    static boolean answering(BlockEntity source){
        return source!=null && AlarmAnswer.active(source,now);
    }
    static boolean allowed(BlockEntity source){
        return propsEnabled() || answering(source);
    }

    static boolean performing(){return active!=null || motion!=null;}
    static boolean occupied(){return performing() || !alerts.isEmpty();}
    static void leaveSite(){
        var bank=Minecraft.getInstance().getSoundManager();
        if(active!=null)bank.stop(active);
        if(motion!=null)bank.stop(motion);
        active=motion=null;horn=null;panel=null;alerts.clear();quiet=0;
        AlarmAnswer.reset();PrivatePrint.cancel();
    }
    static void remember(String key){history.mark(key,true,false);}
    static boolean perform(String variant,Cue fallback,BlockEntity prop,int reach,
                           boolean theme,StationMenu window){
        if(!propsEnabled() || active!=null || ActionVoices.speaking() || !visible(prop,reach))return false;
        var mc=Minecraft.getInstance();
        ResourceLocation event=variant==null?null:id("local_scene."+variant);
        float gain=1;
        if(event==null || !present(event) || fallback!=null && manual(fallback)){
            if(fallback==null || !present(id(fallback.path())))return false;
            event=id(fallback.path());
            gain=fallback.volume;
            theme=false;
        }
        var channel=theme?SoundSource.RECORDS:SoundSource.BLOCKS;
        if(mc.options.getSoundSourceVolume(channel)<=0 || mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0)return false;
        if(theme && (music.stream().anyMatch(mc.getSoundManager()::isActive) ||
            mc.getMusicManager().isPlayingMusic(mc.getSituationalMusic())))return false;
        active=new PrivateClip(event,prop,reach,gain,theme,window);
        mc.getSoundManager().play(active);
        return true;
    }

    // Alternatives share a single limit. A v4 pack, where the second takes
    // are absent, retains its original choice without missing-event warnings.
    private static boolean supplied(String key){return present(id("local_scene."+key));}
    static String take(String original,String second,boolean alternative){
        return alternative && supplied(second)?second:original;
    }
    static boolean alternate(){
        var mc=Minecraft.getInstance();
        return mc.player!=null && (mc.player.isShiftKeyDown() || mc.options.keyShift.isDown());
    }
    /**
     * Completed actions have a single weighted draw. A hand-operated reveal has no
     * second draw. A failed sight test or a muted pack never queues a reply.
     */
    static boolean beat(String key,BlockEntity source,boolean deliberate){
        var mc=Minecraft.getInstance();
        int reach=key.equals("escape")?7:6;
        if(mc.screen!=null || !available(key,!deliberate) || !visible(source,reach))return false;
        if(source instanceof PowerNode n){
            if(n.evacuation()>0 || n.series()!=(key.equals("escape")?EquipmentSeries.PHINEAS:EquipmentSeries.DESPICABLE))return false;
            if(!side(n,n.front()))return false;
        }else if(!(source instanceof Node n) || !n.core() || n.series()!=EquipmentSeries.DESPICABLE ||
            n.display()!=Node.Display.NORMAL || !side(n,n.facing()))return false;
        // A visible hand-off has already selected the rare scene.
        if(!deliberate && !key.equals("helper") && !chance(key,key.equals("stroke")?26:31))return false;
        if(perform(key,null,source,reach,false,null)){
            history.mark(key,!deliberate,false);
            return true;
        }
        return false;
    }

    // Only the person running a local inspection sees this side action.
    // The device test still submits its ordinary menu action to the server.
    private static PowerNode winding;
    private static long windingUntil;
    static void preparation(StationMenu menu,int button,boolean crouching){
        var mc=Minecraft.getInstance();
        if(!viewer(mc) || mc.player.containerMenu!=menu || menu.series!=EquipmentSeries.DESPICABLE ||
            !menu.panel.getBoolean("owner") || !menu.panel.getBoolean("live") ||
            !(target() instanceof PowerNode n) || n.type()!=menu.type || n.series()!=menu.series ||
            !visible(n,6))return;
        if(n.type()==PowerType.DUMMY && button==StationMenu.PUFF && crouching && side(n,n.front().getOpposite())){
            winding=n;windingUntil=now+26;
        }else if(n.type()==PowerType.DIFFUSER && button==StationMenu.TEST &&
            menu.panel.getInt("charge")>0 && !menu.panel.getBoolean("spray") && side(n,n.front())){
            WorkshopTheatre.sample(n);
        }
    }

    static boolean longTake(PowerNode n){
        boolean held=alternate() || winding==n && now<windingUntil;
        if(winding==n)winding=null;
        return held && supplied("curtain") && !manual(Cue.PUFF);
    }

    static void peek(Node prop){
        if(!visibleProp(prop) || prop.series()!=EquipmentSeries.PHINEAS || !prop.core() ||
            prop.display()!=Node.Display.NORMAL || !available("HAT",false))return;
        if(perform("peek",Cue.HAT,prop,7,false,null))history.mark("HAT",false,false);
    }

    /** Called at the visible animation frame. A manual flag, staged reveal
     * or drill already has a trigger. Only frequent actions need a draw. */
    public static void play(Cue cue,BlockPos pos){play(cue,pos,false);}
    static void play(Cue cue,BlockPos pos,boolean longTake){
        var mc=Minecraft.getInstance();
        if(pos==null || !viewer(mc) || mc.screen!=null || !scene.hasChunkAt(pos))return;
        var prop=scene.getBlockEntity(pos);
        if(prop instanceof Node n){
            if(n.series()!=cue.series || n.display()!=Node.Display.NORMAL ||
                cue==Cue.HAT && !side(n,n.facing()))return;
        }else if(prop instanceof PowerNode n){
            if(n.series()!=cue.series || n.evacuation()>0 ||
                cue==Cue.SCAN && !InatorButton.visibleScanner(n) ||
                cue==Cue.PUFF && (n.type()!=PowerType.DUMMY || (n.dial()>>>7&7)!=6 ||
                    (n.dial()&1<<26)==0 || !side(n,n.front().getOpposite())))return;
        }else return;
        if(cue==Cue.PANIC || cue==Cue.FREEZE){
            // These original mechanical slots accompany the hatch/nozzle
            // animation only. They never select a local voice or a theme.
            if(!(prop instanceof PowerNode n) || n.type()!=(cue==Cue.PANIC?PowerType.LAST_SEAL:PowerType.SQUALL) ||
                !visible(prop,cue.reach))return;
            danger(42);
            if(!LocalSound.enabled() || motion!=null || now<nextMotion || !present(id(cue.path())))return;
            motion=new PrivateClip(id(cue.path()),prop,cue.reach,cue.volume,false,null);
            mc.getSoundManager().play(motion);
            nextMotion=now+cue.ticks;
            return;
        }
        if(cue!=Cue.BEACONS && cue!=Cue.LAUNDRY && ActionVoices.animation(prop,"anim."+cue.name().toLowerCase(java.util.Locale.ROOT)))return;
        String key=cue.name();
        boolean repeatable=cue==Cue.CHEER || cue==Cue.SCAN;
        boolean spontaneous=repeatable || cue==Cue.BULB || cue==Cue.REVENGE;
        if(!available(key,spontaneous) || !visible(prop,cue.reach))return;
        if(cue==Cue.BEACONS){
            // Short megaphone takes live only in the manual listening room.
            if(supplied("alarm_start"))return;
            if(prop!=horn || !testing() || now-drill<12 || now-drill>23)return;
            horn=null;
        }
        if(repeatable && !chance(key,cue==Cue.SCAN?16:21))return;
        String variant=switch(cue){
            case BEACONS->take("watch","salute",rehearsal() && alternate());
            case HAT->"drawer";
            case LAUNDRY->"laundry";
            case SCAN->"stamp";
            case PUFF->longTake?"curtain":"pennant";
            default->null;
        };
        if(perform(variant,cue,prop,cue.reach,cue==Cue.LAUNDRY,null))history.mark(key,spontaneous,cue==Cue.BEACONS);
    }
    private static boolean testing(){
        return horn!=null && !horn.isRemoved() && horn.type()==PowerType.HORN &&
            (horn.dial()&7)==7 && (horn.dial()>>>11&7)==4;
    }

    private static boolean control(Panel p,Panel.Mark mark){
        return p.view().lines().stream().anyMatch(x->x.enabled() && x.mark()==mark);
    }
    private static boolean igloo(BlockPos at){
        var climate=scene.getBiome(at);
        if(!climate.is(BiomeTags.IS_MOUNTAIN) || !climate.value().coldEnoughToSnow(at))return false;
        // Only the visible inner shell can distinguish the snowy variant.
        var mc=Minecraft.getInstance();
        Vec3 eye=mc.player.getEyePosition();
        int sides=0;
        boolean roof=false;
        for(var direction:Direction.values()){
            if(direction==Direction.DOWN)continue;
            var end=eye.add(Vec3.atLowerCornerOf(direction.getNormal()).scale(5));
            if(!scene.hasChunkAt(BlockPos.containing(end)))continue;
            var hit=scene.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()!=HitResult.Type.BLOCK)continue;
            var block=scene.getBlockState(hit.getBlockPos());
            if(!block.is(Blocks.SNOW_BLOCK) && !block.is(Blocks.ICE) &&
               !block.is(Blocks.PACKED_ICE) && !block.is(Blocks.BLUE_ICE))continue;
            if(direction==Direction.UP)roof=true;else sides++;
        }
        return roof && sides>=2;
    }
    private static void launch(Panel p,Node n){
        if(!propsEnabled() || history==null || n.series()==EquipmentSeries.STANDARD ||
            !n.core() || n.series()!=p.view().series() || n.display()!=Node.Display.NORMAL ||
            !visible(n,8))return;
        String key="intro."+n.series().getSerializedName();
        if(!history.first(key))return;
        boolean office=n.series()==EquipmentSeries.PHINEAS;
        String tune=office?(igloo(n.getBlockPos())?"ridge":"office"):"gallery";
        if(perform(tune,office?Cue.WELCOME:null,n,8,true,null))history.mark(key,false,true);
    }

    private static void danger(int duration){
        AlarmAnswer.interrupt(now,duration);
        suppress(duration);
    }
    private static void suppress(int duration){
        horn=null;
        quiet=Math.max(quiet,now+duration);
        if(active!=null)active.hush();
        PrivatePrint.cancel();
    }
    // Keep an already heard, sustained alarm quieting the room even if it
    // has just one rising edge. Never scan for or disclose hidden stations.
    private static boolean cleared(BlockEntity prop,long began){
        if(prop.isRemoved() || prop.getLevel()!=scene ||
            !prop.getBlockPos().closerToCenterThan(Minecraft.getInstance().player.position(),24))return true;
        if(now-began<8)return false;
        if(prop instanceof Node n)return n.display()!=Node.Display.ALARM;
        if(!(prop instanceof PowerNode n))return true;
        if(n.type()==PowerType.DIFFUSER)return now-began>84;
        return (n.dial()&4)==0 || n.type()==PowerType.HORN && (n.dial()>>>11&7)==4;
    }
    static void aborted(PowerNode prop){alerts.remove(prop);}
    @SubscribeEvent public static void evacuation(CustomizeGuiOverlayEvent.BossEventProgress event){
        // A visible countdown can extend beyond the physical siren's radius.
        var bar=event.getBossEvent();
        if(bar.getOverlay()!=net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10)return;
        var name=bar.getName().getString();
        if(name.startsWith("Эвакуация ·") || name.startsWith("Уходи от стен!") ||
            name.startsWith("Обвал ·") || name.startsWith("Обрушение продолжится") ||
            name.startsWith("Потеря питания · отсчёт")){
            danger(8);ActionVoices.urgent(8);AlarmAnswer.safety();
        }
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void played(PlaySoundEvent event){
        var mc=Minecraft.getInstance();
        var sound=event.getSound();
        if(sound==null || sound instanceof PrivateClip || !mc.isSameThread())return;
        if(sound.getSource()==SoundSource.MUSIC || sound.getSource()==SoundSource.RECORDS){
            if(music.size()<80)music.add(sound);
            if(active!=null && active.music)active.hush();
            return;
        }
        if(!viewer(mc) || sound.isRelative())return;
        var id=sound.getLocation();
        if(!id.getNamespace().equals(FrostBases.ID)){
            if(id.equals(ResourceLocation.withDefaultNamespace("entity.generic.explode")))danger(70);
            return;
        }
        var signal=Signal.byPath(id.getPath());
        if(signal==null)return;
        var at=BlockPos.containing(sound.getX(),sound.getY(),sound.getZ());
        boolean silentAlarm=signal==Signal.QUIET_TAP && scene.hasChunkAt(at) &&
            scene.getBlockEntity(at) instanceof PowerNode desk && desk.type()==PowerType.PATROL &&
            (desk.dial()>>>7&15)==2 && at.getCenter().distanceToSqr(sound.getX(),sound.getY(),sound.getZ())<.01;
        // The hand-wound teaching dummy has no ammunition or target.
        // Its own pop must not cut off the already started flag gag.
        if(signal==Signal.FIRE && DeviceMix.loaded(scene,at) &&
            scene.getBlockEntity(at) instanceof PowerNode dummy && dummy.type()==PowerType.DUMMY)return;
        if(signal.danger() || signal==Signal.AIM || silentAlarm){
            if(motion!=null)motion.hush();
            int span=switch(signal){
                case EVACUATION,ESCAPE_TRIP,FINAL_CALL,SETTLE,CORE_BLAST->110;
                case WATCH_ALARM,WATCH_ANSWER,ALARM->78;
                case MIST_PRIME->16;
                default->44;
            };
            suppress(span);
            var caller=scene.hasChunkAt(at)?scene.getBlockEntity(at):null;
            if(silentAlarm)AlarmAnswer.interrupt(now,span);
            else AlarmAnswer.alert(now,signal,caller,sound,span);
            if((signal==Signal.ALARM || signal==Signal.WATCH_ALARM || signal==Signal.WATCH_ANSWER || signal==Signal.SENSOR_TRIP || silentAlarm ||
                signal==Signal.EVACUATION || signal==Signal.MIST_PRIME) && scene.hasChunkAt(at)){
                var source=scene.getBlockEntity(at);
                if(source instanceof Node || source instanceof PowerNode n &&
                    (n.type()==PowerType.HORN || n.type()==PowerType.LAST_SEAL ||
                    n.type()==PowerType.PATROL || n.type()==PowerType.DIFFUSER))
                    alerts.put(source,now);
            }
            if(signal!=Signal.MIST_PRIME)return;
        }
        if(!LocalSound.enabled())return;
        if(signal!=Signal.DRILL_CALL && signal!=Signal.ACCESS_GRANTED &&
           signal!=Signal.PAPER_PRINT && signal!=Signal.MIST_PRIME)return;
        if(signal==Signal.DRILL_CALL){
            // A second call without a pause cancels the previous response,
            // also if the new horn is around a corner.
            horn=null;
            AlarmAnswer.interrupt(now,24);
            if(active!=null && active.prop instanceof PowerNode n && n.type()==PowerType.HORN)active.hush();
        }
        if(!scene.hasChunkAt(at))return;
        var prop=scene.getBlockEntity(at);
        if(signal==Signal.ACCESS_GRANTED && prop instanceof Node n &&
            mc.player.containerMenu instanceof Panel p && p.view().style()==Panel.Style.SETUP &&
            control(p,Panel.Mark.LOCK) && target()==n)launch(p,n);
        if(!(prop instanceof PowerNode n) || n.series()!=EquipmentSeries.DESPICABLE)return;
        if(signal==Signal.DRILL_CALL){
            if(n.type()==PowerType.HORN && propsEnabled() && visible(n,6)){
                horn=n;drill=now;
            }
        }else if(target()==n && mc.player.containerMenu instanceof StationMenu window)
            PrivatePrint.signal(signal,n,window);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.level!=scene || mc.player==null){
            if(active!=null)mc.getSoundManager().stop(active);
            if(motion!=null)mc.getSoundManager().stop(motion);
            motion=null;nextMotion=0;repeats=false;winding=null;windingUntil=0;
            alerts.clear();
            AlarmAnswer.reset();
            scene=mc.level;active=null;history=null;panel=null;horn=null;quiet=now=0;
            PrivatePrint.cancel();
        }
        if(!viewer(mc)){
            AlarmAnswer.interrupt(now,0);
            horn=null;PrivatePrint.cancel();
            if(active!=null)active.hush();
            if(motion!=null)motion.hush();
            return;
        }
        if(mc.isPaused())return;
        if(now>=windingUntil)winding=null;
        if(history==null)history=new PrivateHistory(mc);
        now++;
        if(!alerts.isEmpty())alerts.entrySet().removeIf(x->cleared(x.getKey(),x.getValue()));
        if(motion!=null && motion.ended(mc))motion=null;
        if(active!=null){
            if(active.ended(mc))active=null;
            else if(active.prop instanceof PowerNode n && n.type()==PowerType.HORN &&
                !answering(n) && ((n.dial()&7)!=7 || (n.dial()>>>11&7)!=4))active.hush();
        }
        if(horn!=null && (now-drill>23 || now-drill>5 && !testing()))horn=null;
        if(mc.player.hurtTime>0)danger(35);
        AlarmAnswer.tick(mc,now);
        if(!music.isEmpty())music.removeIf(song->!mc.getSoundManager().isActive(song));
        var home=mc.screen instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof Panel p &&
            p.view().style()==Panel.Style.HOME && control(p,Panel.Mark.KEY) && control(p,Panel.Mark.BOX)?p:null;
        if(home!=null && panel!=home && target() instanceof Node n)launch(home,n);
        panel=home;
        PrivatePrint.tick(mc);
    }

    @SubscribeEvent public static void inspect(InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isUseItem() || event.getHand()!=InteractionHand.MAIN_HAND || event.isCanceled())return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(mc.level==null || p==null || !p.isShiftKeyDown() || p.isSpectator() || mc.screen!=null ||
           !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty() ||
           !(mc.hitResult instanceof BlockHitResult hit) || !mc.level.hasChunkAt(hit.getBlockPos()))return;
        var pos=hit.getBlockPos();
        if(!(mc.level.getBlockEntity(pos) instanceof Node n) || n.core() || n.series()!=EquipmentSeries.DESPICABLE ||
            hit.getDirection()!=n.facing().getOpposite() || !pos.closerToCenterThan(p.getEyePosition(),2.85))return;
        // The small clothes peg on the back has no server function. This
        // explicit close inspection never spends, opens or requests a lock.
        var touch=hit.getLocation().subtract(pos.getCenter());
        // A 2x2 vault extends to the left of the root. Resolve the real
        // cast peg in model units for both the full and the legacy scale.
        double x=touch.dot(Vec3.atLowerCornerOf(n.facing().getClockWise().getNormal()));
        double pegX=n.tall()?12.6/8-1.5:12.6/16-.5;
        double pegY=7.21/(n.tall()?8:16)-.5;
        if(Math.abs(x-pegX)>.144 || Math.abs(touch.y-pegY)>.14)return;
        event.setCanceled(true);event.setSwingHand(true);
        WorkshopTheatre.peg(n);
        play(Cue.LAUNDRY,pos);
    }
}
