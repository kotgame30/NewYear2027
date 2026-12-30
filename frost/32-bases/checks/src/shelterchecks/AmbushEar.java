package shelterchecks;

import frostbases.EquipmentSeries;
import frostbases.EquipmentSeries.Signal;
import frostbases.FrostBases;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import static frostbases.EquipmentSeries.Signal.*;

/** Test mod on two disposable loopback clients only. The first receipt is
 * an ordinary inventory swap after opening six real OpenAL sources. The
 * last requires exactly one further warning, with no offline impact. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class AmbushEar {
    private static final boolean RUN=Boolean.getBoolean("frostbases.clientCheck") &&
        "ambushPair".equals(System.getProperty("frostbases.capture"));
    private static final String MODE=System.getProperty("frostbases.ambushSound","");
    private static final boolean LOCAL="local".equals(MODE);
    private record Receipt(BlockPos at,Signal signal){}
    private record Source(Receipt receipt,String file,int radius,float pitch,float gain,boolean block){}
    private static final List<Receipt> EXPECTED=List.of(
        new Receipt(AmbushPair.LEFT,TRAP_CATCH),new Receipt(AmbushPair.LEFT,TRAP_FLOOR),
        new Receipt(AmbushPair.LEFT,TRAP_LIFT),new Receipt(AmbushPair.TEETH,TRAP_CATCH),
        new Receipt(AmbushPair.TEETH,TRAP_SPIKES),new Receipt(AmbushPair.TEETH,TRAP_RETRACT),
        new Receipt(AmbushPair.TEETH,TRAP_CATCH));
    private static final Map<Signal,Integer> RANGES=Map.of(TRAP_CATCH,11,TRAP_FLOOR,13,TRAP_LIFT,11,
        TRAP_SPIKES,12,TRAP_RETRACT,11);
    private static final ConcurrentLinkedQueue<Source> OPENED=new ConcurrentLinkedQueue<>();
    private static final List<Receipt> LOG=new ArrayList<>();
    private static volatile boolean listening,leak;
    private static final ConcurrentLinkedQueue<SoundInstance> MOTORS=new ConcurrentLinkedQueue<>();
    private static SoundInstance loop;
    private static int starts,runs,stops,motorStage,settling;
    private static final SoundEventListener CAPTIONS=(sound,events,distance)->{
        // SubtitleOverlay uses this same listener channel. No text or owner
        // details from the potentially hidden character are read or logged.
        if(!LOCAL && listening && decorative(sound))leak=true;
    };
    private static boolean decorative(SoundInstance s){
        var id=s.getLocation();
        String key=id.getPath();
        return FrostBases.ID.equals(id.getNamespace()) && (key.startsWith("local_scene.") ||
            key.startsWith("device.") && Signal.byPath(key)==null);
    }
    private static boolean driving,failed,first,second;
    private static int quiet;
    private static void require(boolean test,String text){if(!test)throw new AssertionError(text);}
    private static void listen(Minecraft mc){
        require(LOCAL || "stock".equals(MODE),"missing ambushSound");
        String expected=LOCAL?"LuckyLocal1":"LuckyLocal3";
        require(mc.player.getGameProfile().getName().equals(expected),"expected "+expected);
        for(String event:List.of("office","proof","gallery","watch","drawer")){
            var id=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"local_scene."+event);
            var set=mc.getSoundManager().getSoundEvent(id);
            require((set!=null && set.getWeight()>0)==LOCAL,"optional pack state "+event);
        }
        require(mc.options.getSoundSourceVolume(SoundSource.BLOCKS)>0 &&
            mc.options.getSoundSourceVolume(SoundSource.MASTER)>0,"muted game");
        listening=true;
        mc.getSoundManager().addListener(CAPTIONS);
        System.out.println("FROSTBASES AMBUSH "+MODE+" optional="+LOCAL+" listening");
    }
    @SubscribeEvent public static void played(PlaySoundSourceEvent e){
        if(!RUN || !listening)return;
        var s=e.getSound();
        if(s==null || !s.getLocation().getNamespace().equals(FrostBases.ID))return;
        if(!LOCAL && decorative(s))leak=true;
        var cue=Signal.byPath(s.getLocation().getPath());
        if(cue==ENGINE_START || cue==ENGINE_STOP || cue==ENGINE_WORK){MOTORS.add(s);return;}
        if(cue==null || !cue.name().startsWith("TRAP_"))return;
        var pos=BlockPos.containing(s.getX(),s.getY(),s.getZ());
        var clip=s.getSound();
        OPENED.add(new Source(new Receipt(pos,cue),clip.getLocation().toString(),
            clip.getAttenuationDistance(),s.getPitch(),s.getVolume(),
            s.getSource()==SoundSource.BLOCKS && !s.isRelative() && !s.isLooping() &&
                s.getLocation().getPath().equals(EquipmentSeries.STANDARD.soundPath(cue))));
    }
    private static void check(Source s){
        var cue=s.receipt.signal;
        require(s.block && s.radius==RANGES.getOrDefault(cue,0) && s.pitch==1f,"radius or pitch "+s);
        String slug=cue.name().toLowerCase(java.util.Locale.ROOT);
        require(s.file.equals("frostbases:foley/"+slug),"unexpected master "+s);
        require(Math.abs(s.gain-(cue==TRAP_CATCH?.84f:.63f))<.002f,"different level "+s);
        require(LOG.size()<EXPECTED.size() && EXPECTED.get(LOG.size()).equals(s.receipt),"order or duplicate "+s);
        LOG.add(s.receipt);quiet=0;
        System.out.println("FROSTBASES AMBUSH "+MODE+" #"+LOG.size()+" "+s.file+
            " range="+s.radius+" pitch="+s.pitch+" gain="+s.gain);
    }
    private static void move(Minecraft mc){
        var held=mc.player.getMainHandItem();
        boolean enter=held.is(Items.CYAN_DYE),exit=held.is(Items.LIME_DYE),prick=held.is(Items.ORANGE_DYE);
        if(!driving && !enter && !exit && !prick)return;
        driving=enter || exit || prick;
        double z=mc.player.getZ();
        // Take the last step slowly and hold a key only on the approach.
        // Climbing out uses the actual jump key and the open north step.
        mc.options.keyShift.setDown(enter && z<97.2 || prick && z>93.8);
        mc.options.keyUp.setDown(enter && z>96.62 || exit && z>94.65 || prick && z<94.44);
        mc.options.keyJump.setDown(exit && z>94.95);
    }
    private static void swap(Minecraft mc){
        var p=mc.player;
        require(p.containerMenu==p.inventoryMenu && mc.gameMode!=null,"inventory swap");
        mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId,36+p.getInventory().selected,
            40,ClickType.SWAP,p);
    }
    private static void motor(Minecraft mc){
        for(SoundInstance s;(s=MOTORS.poll())!=null;){
            var signal=Signal.byPath(s.getLocation().getPath());
            var at=BlockPos.containing(s.getX(),s.getY(),s.getZ());
            require(AmbushPair.MOTOR.equals(at) && s.isLooping()==(signal==ENGINE_WORK) &&
                !s.isRelative() && s.getSource()==SoundSource.BLOCKS &&
                EquipmentSeries.DESPICABLE.soundPath(signal).equals(s.getLocation().getPath()) &&
                s.getSound().getAttenuationDistance()==16 && s.getPitch()==1,"engine location or mode");
            if(signal==ENGINE_START)starts++;
            else if(signal==ENGINE_WORK){runs++;loop=s;}
            else stops++;
            require(starts==1 && runs<=(LOCAL?1:2) && stops<=1,"motor restart or duplicate "+signal);
            settling=0;
            System.out.println("FROSTBASES AMBUSH "+MODE+" motor="+signal+" loop="+s.isLooping());
        }
        var held=mc.player.getMainHandItem();
        if(!first || ++settling<10 || mc.screen!=null)return;
        boolean active=loop!=null && mc.getSoundManager().isActive(loop);
        var at=AmbushPair.MOTOR;
        boolean loaded=mc.level.getChunkSource().getChunk(at.getX()>>4,at.getZ()>>4,
            net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false)!=null;
        if(!LOCAL && motorStage==1 && held.is(Items.AMETHYST_SHARD) && settling%40==0)
            System.out.println("FROSTBASES AMBUSH waiting for eviction loaded="+loaded+" active="+active);
        if(motorStage==0 && held.is(Items.LAPIS_LAZULI) && active && loaded){
            require(starts==1 && runs==1 && stops==0 && (LOCAL || mc.player.getZ()<80),"visible owner or outside guest");
            motorStage=LOCAL?3:1;
        }else if(motorStage==1 && held.is(Items.AMETHYST_SHARD) && !active && !loaded){
            require(starts==1 && runs==1 && stops==0,"unloaded with no invented stop");
            motorStage=2;
        }else if(motorStage==2 && held.is(Items.QUARTZ) && active && loaded){
            require(starts==1 && runs==2 && stops==0,"loop resumes without starter");
            motorStage=3;
        }else if(motorStage==3 && held.is(Items.REDSTONE) && !active && loaded && stops==1){
            require(starts==1 && runs==(LOCAL?1:2),"final engine counts");
            motorStage=4;
        }else return;
        swap(mc);
        System.out.println("FROSTBASES OK ambushMotor "+MODE+" loaded="+loaded+" active="+active+
            " start="+starts+" loops="+runs+" stop="+stops+" guestLeak="+leak);
    }
    private static void receipt(Minecraft mc,int count){
        if(LOG.size()<count || quiet<8)return;
        require(LOG.size()==count,"unexpected additional contacts");
        swap(mc);
        System.out.println("FROSTBASES OK ambushSound "+MODE+" sources="+count);
        if(count==6)first=true;else second=true;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!RUN || failed)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:"))return;
        try{
            if(!listening)listen(mc);
            require(!leak,"decorative sound or subtitle reached the outside guest");
            motor(mc);
            for(Source s;(s=OPENED.poll())!=null;)check(s);
            quiet++;
            if(mc.screen!=null)return;
            move(mc);
            var held=mc.player.getMainHandItem();
            if(!first && held.is(Items.CLOCK))receipt(mc,6);
            if(!LOCAL && first && !second && held.is(Items.COMPASS))receipt(mc,7);
        }catch(Throwable failure){
            failed=true;listening=false;
            mc.getSoundManager().removeListener(CAPTIONS);
            if(driving){
                mc.options.keyShift.setDown(false);mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
            }
            System.out.println("FROSTBASES FAIL ambushSound "+MODE+" "+failure);
        }
    }
}
