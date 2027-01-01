package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** One spatial voice per actor. No client chooses a take or restarts a clip on entering earshot. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class VoicePlayer {
    private static final int SPEECH=0,RADIO=1,HORN=2,DRIVE=3,DOOR=4; // DOOR + slot 0..4
    private static final Map<Integer,Playing> channels=new HashMap<>();
    private static Foma speaker;
    private static float radio,duck,depth,motorBed=1;
    private static long clock,hold;
    private record Pending(int actor,String key,int ticks,long expires){}
    private static final Deque<Pending> pending=new ArrayDeque<>();
    private static Playing successor;

    @SubscribeEvent public static void join(ClientPlayerNetworkEvent.LoggingIn event){
        clear();pending.clear();
        var client=Minecraft.getInstance();
        Path file=client.gameDirectory.toPath().resolve("config/frostmarket/foma-local.properties");
        var props=new Properties();
        try{
            Files.createDirectories(file.getParent());
            if(Files.notExists(file))Files.writeString(file,"""
                # Магнитола Гелика. Личные настройки, применяются при входе в мир.
                radio=true
                # Громкость 0–100. В игре также действует ползунок музыкальных блоков.
                radioVolume=75
                # Приглушение при слышимой речи, 8–16 дБ.
                radioDuckDb=10
                """,StandardOpenOption.CREATE_NEW);
            try(var r=Files.newBufferedReader(file)){props.load(r);}
        }catch(IOException|IllegalArgumentException ex){
            System.err.println("[FrostMarket] Cannot load foma-local.properties. Using defaults.");
            props.clear();
        }
        radio="false".equalsIgnoreCase(props.getProperty("radio","").strip())?0:setting(props,"radioVolume",75,0,100)/100f;
        duck=(float)Math.pow(10,-setting(props,"radioDuckDb",10,8,16)/20.0);
        long total=VoiceClip.ALL.keySet().stream().filter(key->packed(client,key)).count();
        long game=VoiceClip.ALL.keySet().stream().filter(VoicePlayer::gameClip).count();
        long loaded=VoiceClip.ALL.keySet().stream().filter(VoicePlayer::gameClip).filter(key->packed(client,key)).count();
        System.out.println("[FrostMarket] Foma audio: "+loaded+"/"+game+" game cues, "+(total-loaded)+" local extras");
    }
    private static boolean gameClip(String key){return !VoiceClip.music(key)&&!key.equals("car_radio_scene");}

    /** The receiver is shared, but reception belongs to each local listener. */
    public enum Reception { OFF, MUTED, STATIC, PLAYING }
    public static Reception reception(Foma f,int channel){
        if(channel==0)return Reception.OFF;
        var mc=Minecraft.getInstance();
        if(radio<=0||!audible(mc,SoundSource.RECORDS))return Reception.MUTED;
        var song=channels.get(RADIO);
        return speaker==f&&song!=null&&!song.isStopped()&&clock<song.until&&
            song.key.startsWith(channel==1?"radio_rock":"radio_pop")?Reception.PLAYING:Reception.STATIC;
    }
    private static void dial(Minecraft mc,Foma f,String effect){
        if(mc.level==null||!audible(mc,SoundSource.NEUTRAL))return;
        Vec3 pos=f.local(0,1.08,-.83);
        mc.level.playLocalSound(pos.x,pos.y,pos.z,SoundEvent.createVariableRangeEvent(local("drive."+effect)),
            SoundSource.NEUTRAL,.53f,1f,false);
    }
    private static int setting(Properties p,String key,int fallback,int low,int high){
        try{return Math.clamp(Integer.parseInt(p.getProperty(key,"").strip()),low,high);}
        catch(NumberFormatException ignored){return fallback;}
    }
    private static ResourceLocation local(String name){
        return ResourceLocation.fromNamespaceAndPath("frostmarket",name);
    }
    private static boolean packed(Minecraft mc,String key){
        return mc.getSoundManager().getSoundEvent(local("foma."+key))!=null
            &&mc.getResourceManager().getResource(local("sounds/foma/"+key+".ogg")).isPresent();
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){pending.clear();clear();}
    private static void clear(){
        for(Playing sound:channels.values())sound.cancel();
        channels.clear();speaker=null;successor=null;hold=0;depth=0;motorBed=1;
    }
    private static boolean audible(Minecraft mc,SoundSource source){
        return mc.options.getSoundSourceVolume(source)>0&&mc.options.getSoundSourceVolume(SoundSource.MASTER)>0;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){
            pending.clear();if(speaker!=null)clear();return;
        }
        if(speaker!=null&&(speaker.isRemoved()||speaker.level()!=mc.level))clear();
        if(mc.isPaused())return;
        ++clock;
        // A newly encountered actor's audio packet can beat the entity spawn.
        while(!pending.isEmpty()){
            var cue=pending.peekFirst();
            if(cue.expires<clock){pending.removeFirst();continue;}
            if(!(mc.level.getEntity(cue.actor) instanceof Foma f)||f.isRemoved())break;
            pending.removeFirst();play(f,cue.key,cue.ticks);
        }
        if(speaker==null)return;
        channels.values().removeIf(p->p.isStopped()||!mc.getSoundManager().isActive(p));
        if(successor!=null&&!channels.containsKey(SPEECH)){
            Playing next=successor;successor=null;
            start(next);
        }

        // Two to three ticks of attack, a short hang time across related lines,
        // then 600 ms of recovery. The dry signal is a real, local sound channel.
        // Silent gestures, missing takes and the trade UI never pump the stereo.
        Playing voice=channels.get(SPEECH);
        if(!audible(mc,SoundSource.VOICE)){
            hold=0;depth=0;
        }else{
            if(voice!=null&&voice.nearby())hold=clock+11;
            depth=Mth.approach(depth,clock<hold?1f:0f,clock<hold?.44f:1f/12);
        }
        Playing vehicle=channels.get(DRIVE);
        boolean accent=vehicle!=null&&vehicle.nearby();
        motorBed=Mth.approach(motorBed,accent?.38f:1f,accent?.21f:.078f);
    }

    /** Only our own loops use this bus. A recorded acceleration replaces most of
     * the synthetic engine bed for its duration. Tyres and the horn stay distinct. */
    public static boolean speaking(){
        var v=channels.get(SPEECH);
        return v!=null&&v.nearby();
    }
    public static float motorGain(Foma f,boolean tyres){
        return f==speaker?(1-.38f*depth)*(tyres?1:motorBed):1;
    }
    static void receive(int id,String key,int ticks){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        if(!pending.isEmpty()&&(pending.peekFirst().actor!=id||key.equals("_reset")))pending.clear();
        if(!pending.isEmpty()||!(mc.level.getEntity(id) instanceof Foma f)||f.isRemoved()){
            if(pending.size()<12)pending.addLast(new Pending(id,key,ticks,clock+12));
            return;
        }
        play(f,key,ticks);
    }
    private static void play(Foma f,String key,int ticks){
        var mc=Minecraft.getInstance();
        if(speaker!=f||key.equals("_reset")){clear();speaker=f;}
        boolean selected=key.startsWith("!");
        if(selected){
            key=key.substring(1);
            if(!VoiceClip.ALL.containsKey(key)||VoiceClip.music(key)||VoiceClip.effect(key))return;
            if(!packed(mc,key))return;
            f.privateCue(key,VoiceClip.ALL.get(key).ticks());
        }else if(key.equals("_private_off")){
            if(!f.privateCueActive())return;
            f.privateCue("",0);
            key="_voice_off";
        }else if(key.equals("_reset")||key.equals("_voice_off"))f.privateCue("",0);
        if(key.startsWith("_")){
            if(key.equals("_radio_off"))dial(mc,f,"dial");
            int bus=switch(key){case "_voice_off"->SPEECH;case "_radio_off"->RADIO;default->-1;};
            var current=channels.get(bus);
            if(bus==SPEECH)successor=null;
            if(current!=null)current.release(bus==SPEECH?2:3);
            return;
        }
        int slot=-1,colon=key.indexOf(':');
        if(colon!=-1){
            if(colon+2!=key.length()||(slot=key.charAt(colon+1)-'0')<0||slot>4)return;
            key=key.substring(0,colon);
        }
        String base=VoiceClip.base(key);
        VoiceClip clip=VoiceClip.ALL.get(base);
        if(clip==null)return;
        if(!VoiceClip.ALL.containsKey(key)){
            if(!key.matches("[a-z_]+__[a-z0-9]{1,14}"))return;
            if(!packed(mc,key))key=base;
        }
        int bus=bus(base,slot);
        if(bus==SPEECH&&!selected)f.privateCue("",0);
        boolean original=packed(mc,key);
        if(bus==RADIO){
            boolean muted=radio<=0||!audible(mc,SoundSource.RECORDS);
            // The mechanical detent remains audible when playback is disabled.
            // A missing second station must not keep playing the first one.
            dial(mc,f,muted||original?"dial":key.startsWith("radio_rock")?"seek_a":"seek_b");
            var old=channels.get(RADIO);
            if(old!=null)old.release(3);
            if(muted||!original)return;
        }
        var location=original?local("foma."+key):fallback(base);
        if(location==null)return;
        SoundSource layer=switch(bus){
            case SPEECH->SoundSource.VOICE;
            case RADIO->SoundSource.RECORDS;
            case DRIVE,HORN->SoundSource.NEUTRAL;
            default->SoundSource.BLOCKS;
        };
        if(!audible(mc,layer))return;
        var next=new Playing(f,location,layer,bus,base,original,ticks>0?ticks:clip.ticks());
        Playing current=channels.get(bus);
        if(current!=null&&!current.isStopped()){
            if(bus==SPEECH&&current.until>clock&&mc.getSoundManager().isActive(current)){
                // Let OpenAL ramp down the previous mouth before starting the warning.
                current.release(1);successor=next;return;
            }
            if(bus>=DOOR&&current.key.equals(base)&&clock-current.began<3)return;
        }
        if(bus==SPEECH)successor=null;
        start(next);
    }
    private static int bus(String key,int slot){
        if(VoiceClip.music(key))return RADIO;
        if(!VoiceClip.effect(key))return SPEECH;
        return switch(key){
            case "beep_twice"->HORN;
            case "motor_start","pull_out","drive","leave","roll_up","braking"->DRIVE;
            default->DOOR+(slot>=0?slot:switch(key){case "latch","door_heavy","slam"->4;default->0;});
        };
    }
    private static ResourceLocation fallback(String key){
        if(key.equals("beep_twice"))return local("drive.horn");
        String substitute=switch(key){
            case "door_lock","lock"->"block.lever.click";
            case "door_open","latch"->"block.iron_trapdoor.open";
            case "door_close","door_heavy","slam"->"block.iron_trapdoor.close";
            default->null; // campaign engine loops already cover starts and changes of speed
        };
        return substitute==null?null:ResourceLocation.withDefaultNamespace(substitute);
    }
    private static void start(Playing next){
        var old=channels.put(next.bus,next);
        if(old!=null)old.cancel();
        next.update();
        if(!next.isStopped())Minecraft.getInstance().getSoundManager().play(next);
    }
    /** Door gains use the same moving leaves as the model. The same voice keeps
     * moving between the seat and the yard, without a second "inside" instance. */
    public static float cabinSeal(Foma f,Gelik car){
        if(car==null)return 0;
        double aperture=f.door()*.76;
        for(int i=0;i<4;i++)aperture=Math.max(aperture,car.opening(i,1));
        return (float)(1-aperture);
    }
    public static boolean inCabin(Minecraft mc,Gelik car){
        return car!=null&&mc.player!=null&&mc.player.getVehicle()==car&&
            mc.getCameraEntity()==mc.player&&mc.options.getCameraType().isFirstPerson();
    }
    private static Vec3 handle(Foma f,Gelik car,int slot){
        if(slot==4){
            double a=Math.toRadians(-100*f.door());
            return f.local(-.86+1.58*Math.cos(a)+.07*Math.sin(a),1.04,2.27-1.58*Math.sin(a)+.07*Math.cos(a));
        }
        int side=(slot&1)==0?-1:1;
        double fraction=car==null?0:car.opening(slot,1);
        double a=Math.toRadians(side*(slot<2?68:62)*fraction);
        return f.local(side*.896+.81*Math.sin(a),1.10,(slot<2?-.873:.095)+.81*Math.cos(a));
    }
    private static final class Playing extends AbstractTickableSoundInstance {
        private final Foma actor;
        private final int bus;
        private final String key;
        private final boolean original;
        private final long began=clock,until;
        private float pass=-1,fade=1;
        private int releasing;
        private double distance;
        Playing(Foma f,ResourceLocation location,SoundSource layer,int bus,String key,boolean original,int ticks){
            super(SoundEvent.createVariableRangeEvent(location),layer,RandomSource.create());
            actor=f;this.bus=bus;this.key=key;this.original=original;
            until=clock+Math.clamp(ticks,1,1200);
        }
        void cancel(){
            stop();
            Minecraft.getInstance().getSoundManager().stop(this);
        }
        boolean nearby(){return !isStopped()&&clock<until+2&&distance<13.75&&volume>.04f;}
        void release(int ticks){releasing=ticks;}
        @Override public void tick(){
            if(releasing>0){
                fade*=releasing==1?.075f:.45f;
                if(--releasing==0)releasing=-1;
            }else if(releasing<0){stop();return;}
            update();
        }
        private Vec3 origin(Gelik car){
            return switch(bus){
                case SPEECH->actor.action()==Foma.Act.SIT?actor.local(-.401,1.52,-.25):actor.getEyePosition().add(0,-.11,0);
                case RADIO->actor.local(0,1.08,-.83);
                case HORN->actor.local(0,.965,-2.16);
                case DRIVE->actor.local(0,.71,key.equals("braking")?1.42:-1.62);
                default->handle(actor,car,bus-DOOR);
            };
        }
        private static boolean shout(String key){
            return switch(key){
                case "guys","in_the_car","sit_down","back_off","look_around","run_guys","step_away",
                     "warning_loud","hands_plural","hands","last_warning","my_car","window","lineup"->true;
                default->false;
            };
        }
        void update(){
            var mc=Minecraft.getInstance();
            if(actor!=speaker||actor.isRemoved()||mc.level!=actor.level()||mc.player==null||channels.get(bus)!=this){
                stop();return;
            }
            Gelik car=Gelik.cabin(actor);
            var pos=origin(car);
            x=pos.x;y=pos.y;z=pos.z;
            distance=mc.player.getEyePosition().distanceTo(pos);
            if(distance>32){stop();return;}
            boolean inside=inCabin(mc,car);
            boolean sealedSource=bus==RADIO||bus==SPEECH&&actor.action()==Foma.Act.SIT;
            float target=1;
            if(inside!=sealedSource&&(bus==RADIO||bus==SPEECH||bus==DRIVE)){
                target-=(bus==RADIO?.38f:bus==DRIVE?.21f:.255f)*cabinSeal(actor,car);
            }
            // Avoid an abrupt level change on entering the vehicle or opening a door.
            pass=pass<0?target:Mth.lerp(.34f,pass,target);
            float gain=switch(bus){
                case SPEECH->1;
                case HORN->original?.94f:.79f;
                case RADIO->radio*Mth.lerp(depth,1,duck);
                case DRIVE->.71f*(1-.38f*depth);
                default->original?(key.equals("lock")?.60f:.73f):.36f;
            };
            // OpenAL retains physical panning and linear attenuation. An extra
            // tapered edge localises conversations without cutting off a syllable.
            if(bus==SPEECH&&!shout(key)||bus==RADIO){
                float t=Mth.clamp((float)((distance-7)/(bus==RADIO?5:7)),0f,1f);
                gain*=1-t*t*(3-2*t);
            }
            volume=Math.max(.0001f,gain*pass*fade);
        }
    }
}
