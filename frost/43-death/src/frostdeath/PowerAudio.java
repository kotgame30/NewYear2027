package frostdeath;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static frostdeath.Blocking.*;
import static frostdeath.CabVisit.*;

/** A spatial emitter, not a local speaker per interaction. A late viewer hears
 * the present state, never an old starter or the previous customer's rev. */
final class PowerAudio extends AbstractTickableSoundInstance {
    private static BayProp car;
    private static PowerAudio idle,cut;
    private static long last=-1,run=Long.MIN_VALUE;
    private static int next,age=-1;
    private static boolean armed;
    private final BayProp prop;
    private final Vec3 source;
    private final float gain;
    private float envelope,cover=1,speech=1;
    private int ticks;
    private PowerAudio(BayProp root,String name,Vec3 local,float gain,boolean continuous){
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frostdeath","shop.motor_"+name)),
            SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
        this.prop=root;this.gain=gain;source=root.local(local);
        x=source.x;y=source.y;z=source.z;
        looping=continuous;relative=false;pitch=1.0f;
        attenuation=SoundInstance.Attenuation.LINEAR;
        envelope=continuous?.07f:1;
        mix();
    }
    private static PowerAudio emit(String name,float gain,boolean cycle){
        var sound=new PowerAudio(car,name,MOTOR,gain,cycle);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }
    private void close(){
        stop();
        Minecraft.getInstance().getSoundManager().stop(this);
    }
    private static void silence(){
        if(idle!=null)idle.close();
        if(cut!=null)cut.close();
        idle=cut=null;
    }
    private static void clear(){
        silence();car=null;age=-1;next=0;run=Long.MIN_VALUE;armed=false;last=-1;
    }
    private static void one(String id,float gain){
        if(cut!=null)cut.close();
        cut=emit(id,gain,false);
    }
    private static boolean inRange(Minecraft m,BayProp b){
        return b!=null&&b.part()==0&&!b.isRemoved()&&b.level()==m.level&&m.player.distanceToSqr(b)<23*23;
    }
    static void poll(Minecraft m){
        if(m.player==null||m.level==null||!m.player.isAlive()){
            if(car!=null)clear();
            return;
        }
        if(car!=null&&!inRange(m,car))clear();
        if(car==null){
            if(next-->0)return;
            next=3;
            for(var entity:m.level.getEntitiesOfClass(BayProp.class,m.player.getBoundingBox().inflate(23)))
                if(inRange(m,entity)){car=entity;break;}
            if(car==null)return;
        }
        long tick=m.level.getGameTime();
        if(tick==last)return;
        last=tick;
        var path=car.motion();
        var task=path.task();
        boolean current=power(task)&&!DirectionView.applies(car);
        int t=current?(int)(tick-path.time())-path.travel():-1;
        if(!current||run!=path.time()){
            boolean tail=armed&&age>=START&&age<STOP&&escape(task);
            if(!current&&run==Long.MIN_VALUE){
                if(cut!=null&&cut.ticks>33){cut.close();cut=null;}
                return;
            }
            silence();
            if(tail)one("off",.42f);
            age=current?t-1:-1;armed=false;
            run=current?path.time():Long.MIN_VALUE;
            if(!current)return;
        }
        // A slow frame can let the client's estimate run a few ticks ahead of
        // the next time packet. Never replay a starter, blip or idle in one take.
        // The entity and path identity have already been checked above.
        t=Math.max(t,age);
        boolean audible=m.options.getSoundSourceVolume(SoundSource.MASTER)>0&&m.options.getSoundSourceVolume(SoundSource.NEUTRAL)>0;
        if(!audible){silence();age=t;return;}
        if(age<START&&t>=START&&t<START+4)one("on",.84f);
        if(t>=START&&t<STOP)armed=true;
        if(t>=IDLE&&t<STOP+5){
            if(idle==null||idle.isStopped()||idle.ticks>8&&!m.getSoundManager().isActive(idle)){
                if(idle!=null)idle.close();
                idle=emit("idle",.72f,true);
            }
            float dip=(float)(task==Scene.BLIP?hold(GAS-1,GAS+2,GAS+14,GAS+21,t):
                task==Scene.REV?hold(GAS-1,GAS+4,GAS+55,GAS+62,t):0);
            idle.envelope=(float)((.09+.91*ease(IDLE,IDLE+5,t))*(1-.79*dip)*(1-ease(STOP,STOP+5,t)));
        }else if(idle!=null){idle.close();idle=null;}
        if(age<GAS&&t>=GAS&&t<GAS+4){
            if(task==Scene.BLIP)one("blip",.75f);
            if(task==Scene.REV)one("rev",.80f);
        }
        if(age<STOP&&t>=STOP&&t<STOP+4){one("off",.71f);armed=false;}
        age=Math.max(age,t);
    }
    private void mix(){
        var ear=Minecraft.getInstance().player;
        if(ear==null)return;
        if(ticks%3==0){
            Vec3 pos=ear.getEyePosition();
            var hit=prop.level().clip(new ClipContext(pos,source,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,ear));
            float target=hit.getType()==HitResult.Type.MISS||hit.getLocation().distanceToSqr(source)<.09?1:.27f;
            cover+=(target-cover)*(ticks==0?1:.54f);
        }
        boolean speaking=Booth.speaking(prop);
        speech+=((speaking?.19f:1f)-speech)*(ticks==0?1:speaking?.71f:.21f);
        volume=Math.max(.0001f,envelope*gain*cover*speech);
    }
    @Override public void tick(){
        ticks++;
        if(prop.isRemoved()||prop!=car||Minecraft.getInstance().level!=prop.level()||(!looping&&ticks>88)){
            stop();return;
        }
        mix();
    }
}
