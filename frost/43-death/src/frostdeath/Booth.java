package frostdeath;

import java.io.*;
import java.util.*;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/** One moving mono source, even with multiple visitors. No local lottery. */
final class Booth extends AbstractTickableSoundInstance {
    private static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath("frostdeath",path);}
    private static final ResourceLocation TEST=key("mechanic.hello");
    private static final ResourceLocation LIPS=key("mechanic/lips.json");
    private static final Map<String,String> track=new HashMap<>();
    private static final Deque<UUID> received=new ArrayDeque<>();
    private static Object connection,pack;
    private static boolean ready,known;
    private static int check;
    private static Booth playing;
    private final UUID sequence;
    private final BayProp prop;
    private final String shapes;
    private final int length;
    private final long start;
    private int age;
    private boolean reported;
    private float gain=1;
    private static boolean audible(Minecraft mc){
        return mc.options.getSoundSourceVolume(SoundSource.MASTER)>0&&mc.options.getSoundSourceVolume(SoundSource.VOICE)>0;
    }
    private static void send(UUID seq,int state){
        PacketDistributor.sendToServer(new Wire.Ear(seq,state));
    }
    private static void end(){
        if(playing==null)return;
        playing.stop();
        Minecraft.getInstance().getSoundManager().stop(playing);
        playing=null;
    }
    private static void load(Minecraft mc){
        track.clear();
        try(var in=mc.getResourceManager().openAsReader(LIPS)){
            var root=JsonParser.parseReader(in).getAsJsonObject();
            for(var cue:Repertoire.INDEX.values()){
                var id=cue.id();
                if(!root.has(id)||mc.getSoundManager().getSoundEvent(key("mechanic."+id))==null)continue;
                var lip=root.get(id).getAsString();
                if(lip.length()<=cue.ticks()+2&&lip.matches("[0-9a-f]+"))track.put(id,lip);
            }
        }catch(IOException|RuntimeException ex){track.clear();}
    }
    static void poll(Minecraft mc){
        var conn=mc.getConnection();
        if(mc.level==null||mc.player==null||conn==null||!conn.isAcceptingMessages()){
            if(connection!=null){end();connection=pack=null;known=false;received.clear();track.clear();}
            return;
        }
        if(connection!=conn){end();connection=conn;pack=null;known=false;check=0;received.clear();track.clear();}
        if(playing!=null){
            if(playing.isStopped()||playing.age>playing.length+8||playing.prop.isRemoved()||
                mc.level!=playing.prop.level()||!mc.player.isAlive()||!audible(mc))end();
            else if(!playing.reported&&playing.age>=2&&mc.getSoundManager().isActive(playing)){
                playing.reported=true;send(playing.sequence,Wire.Ear.STARTED);
            }
        }
        if(check-->0)return;
        check=16;
        var marker=mc.getSoundManager().getSoundEvent(TEST);
        if(marker!=pack){
            end();pack=marker;
            if(marker!=null)load(mc);else track.clear();
        }
        boolean on=audible(mc)&&track.containsKey("hello");
        if(on!=ready||!known){
            ready=on;known=true;
            send(Wire.NONE,on?Wire.Ear.READY:Wire.Ear.NO_PACK);
        }
    }
    static void receive(Wire.Saying cue){
        if(cue.id().isEmpty()){
            if(playing!=null&&(cue.sequence().equals(Wire.NONE)||cue.sequence().equals(playing.sequence)))end();
            return;
        }
        var mc=Minecraft.getInstance();
        if(!ready||mc.level==null||mc.player==null||!audible(mc)||!track.containsKey(cue.id())||received.contains(cue.sequence()))return;
        if(!(mc.level.getEntity(cue.root()) instanceof BayProp root)||root.part()!=0)return;
        if(received.size()>=64)received.removeFirst();
        received.addLast(cue.sequence());
        end();playing=new Booth(cue,root);
        mc.getSoundManager().play(playing);
    }
    private Booth(Wire.Saying cue,BayProp prop){
        super(SoundEvent.createVariableRangeEvent(key("mechanic."+cue.id())),SoundSource.VOICE,SoundInstance.createUnseededRandom());
        this.prop=prop;sequence=cue.sequence();shapes=track.get(cue.id());
        length=Repertoire.INDEX.get(cue.id()).ticks();
        start=prop.level().getGameTime();
        pitch=1;looping=false;relative=false;attenuation=SoundInstance.Attenuation.LINEAR;
        place();
    }
    private void place(){
        var ear=Minecraft.getInstance().player;
        var pose=prop.motion().sample(prop.level().getGameTime());
        var mouth=prop.local(pose.feet().add(0,1.71,0));
        x=mouth.x;y=mouth.y;z=mouth.z;
        if(ear==null)return;
        if(age%3==0){
            var eye=ear.getEyePosition();
            var hit=prop.level().clip(new ClipContext(eye,mouth,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,ear));
            float target=hit.getType()==HitResult.Type.MISS||hit.getLocation().distanceToSqr(mouth)<.05?1:.24f;
            gain+= (target-gain)*(age==0?1:.47f);
        }
        volume=.935f*gain;
    }
    @Override public void tick(){
        if(++age>length+5||prop.isRemoved()){stop();return;}
        place();
    }
    static boolean speaking(BayProp prop){return playing!=null&&playing.prop==prop&&!playing.isStopped();}
    static double jaw(BayProp prop,double now){
        var b=playing;
        if(b==null||b.prop!=prop)return 0;
        double at=now-b.start-.65;
        int i=(int)Math.floor(at);
        if(i<0||i>=b.shapes.length())return 0;
        int a=Character.digit(b.shapes.charAt(i),16);
        int c=i+1<b.shapes.length()?Character.digit(b.shapes.charAt(i+1),16):0;
        return (a+(at-i)*(c-a))/15.;
    }
    static boolean pause(BayProp prop,double now){
        var b=playing;
        if(b==null||b.prop!=prop||b.length<110)return false;
        int i=(int)(now-b.start);
        if(i<8||i+6>=b.shapes.length())return false;
        for(int p=i-3;p<=i+3;p++)if(Character.digit(b.shapes.charAt(p),16)>2)return false;
        return true;
    }
}
