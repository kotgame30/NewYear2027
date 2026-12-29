package frostdeath;

import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import static frostdeath.Blocking.*;

/** One sound for a physical contact, with the same variant for all listeners.
 * Private receipts / work never reveal a payment to the neighbours. */
enum Contact {
    SLING, CLASP, BOOT, SPANNER, RAG, GLASS, DOOR, HOOD, STOOL, STAMP, SOCKET, LATHE, PRESS, STARTER, HANDLE, CATCH, IGNITION, RELEASE, SCUFF, LIFT, UNCAP, CROWN, SIP, COASTER, KEYRING;
    private DeferredHolder<SoundEvent, SoundEvent> event;
    static void register(IEventBus bus){
        var sounds=DeferredRegister.create(Registries.SOUND_EVENT,"frostdeath");
        for(var contact:values()){
            var name="shop."+contact.name().toLowerCase(Locale.ROOT);
            contact.event=sounds.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frostdeath",name)));
        }
        sounds.register(bus);
    }
    void only(ServerPlayer player,float volume){
        player.playNotifySound(event.get(),SoundSource.PLAYERS,volume,.972f+.056f*player.getRandom().nextFloat());
    }
    static Contact tool(int i){return i==0?SOCKET:i==1?LATHE:PRESS;}
    static float clear(ServerPlayer listener,Vec3 source){
        var ear=listener.getEyePosition();
        if(source.distanceToSqr(ear)<1)return 1;
        var hit=listener.serverLevel().clip(new ClipContext(ear,source,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,listener));
        return hit.getType()==HitResult.Type.MISS||hit.getLocation().distanceToSqr(source)<.09?1:.27f;
    }
    private void cue(ServerLevel w,GarageLayout plan,Vec3 spot,float gain){
        var origin=plan.at(spot.x,spot.y+1,spot.z);
        int range=this==STARTER?17:13;
        float rate=.964f+w.random.nextFloat()*.072f;
        long seed=w.random.nextLong();
        for(var p:w.players()){
            if(p.isRemoved()||p.distanceToSqr(origin)>range*range)continue;
            var service=FrostDeath.current;
            boolean talking=service!=null&&service.shipping.speech.talkingTo(p.getUUID());
            var volume=gain*clear(p,origin)*(talking?(this==STARTER?.31f:.55f):1);
            p.connection.send(new ClientboundSoundPacket(event,SoundSource.NEUTRAL,origin.x,origin.y,origin.z,volume,rate,seed));
        }
    }
    static void soundstage(ServerLevel w,GarageLayout plan,Path path,long tick){
        int age=(int)(tick-path.time())-path.travel();
        if(age<=0){
            var foot=path.landed(tick);
            if(foot!=null){
                boolean shuffle=path.pivot(tick);
                (shuffle?SCUFF:BOOT).cue(w,plan,foot.pos().add(0,.073,0),shuffle?.18f:.31f);
            }
            if(age<0)return;
        }
        switch(path.task()){
            case ADJUST,TUNE,STOW,LOWER_SLOW,LOWER_FAST,PACK_SLOW,PACK_FAST->{
                var scene=path.task();
                var pit=PitStop.of(scene);
                double t=PitStop.phase(scene,age),last=PitStop.phase(scene,age-1);
                boolean reverse=scene==Scene.LOWER_SLOW||scene==Scene.LOWER_FAST;
                int hit=reverse?pit.catchAt()+3:pit.latch()-3;
                if(reverse?t==hit:last<hit&&t>=hit)HOOD.cue(w,plan,car(-.61,.91,1.64),.53f);
                if(PitStop.finishing(scene))break;
                if(age==pit.catchAt()-2)CATCH.cue(w,plan,car(-.65,.91,1.42),.42f);
                if(age==pit.stroke1()||age==pit.stroke3())SPANNER.cue(w,plan,car(-.586,.9,1.59),.44f);
                if(age==pit.stroke2())SOCKET.cue(w,plan,car(-.586,.9,1.59),.33f);
            }
            case WIPE->{if(age==17||age==42)RAG.cue(w,plan,MECHANIC.add(0,1.13,0),.31f);}
            case OPEN,GLOVE,BLIP,CRANK,REV,OUT,OUT_R,OUT_KEY,OUT_PULL->{
                var task=path.task();
                int side=CabVisit.side(task);
                if(!CabVisit.escape(task)&&age==10)HANDLE.cue(w,plan,CabVisit.handle(side,0),.55f);
                int close=task.duration-(CabVisit.escape(task)?(int)Math.round(16/CabVisit.RELEASE_SPEED):16);
                if(age==close)DOOR.cue(w,plan,CabVisit.handle(side,0),.72f);
                if(task==Scene.GLOVE&&(age==77||age==task.duration-76)||task==Scene.OUT_R&&age==task.duration-Math.round(76/CabVisit.RELEASE_SPEED))CLASP.cue(w,plan,CabVisit.glove(0),.21f);
                if(CabVisit.power(task)){
                    if(age==CabVisit.KEY)IGNITION.cue(w,plan,CabVisit.SWITCH,.65f);
                    if(age==CabVisit.STOP-1)RELEASE.cue(w,plan,CabVisit.SWITCH,.52f);
                }
            }
            case SEAT,PUSH_IN,TUCK->{
                if(path.task()==Scene.TUCK?age==14:path.task()==Scene.PUSH_IN?age==0:age==17||age==80)
                    STOOL.cue(w,plan,BenchBreak.chair(age==17?0:1).add(0,.4,0),.41f);
            }
            case CLOSE->{if(age==15||age==39)KEYRING.cue(w,plan,BenchBreak.KEYS,age==15?.22f:.39f);}
            case DRINK,SHELVE,RETURN_GLASS->{
                double phase=BenchBreak.phase(path.task(),age),prior=BenchBreak.phase(path.task(),age-1);
                // The shortened return can skip integral ticks. Trigger on the
                // crossing, not on equality, and never pop a cap in reverse.
                if(phase>=BenchBreak.CATCH&&prior<BenchBreak.CATCH||
                        phase<=BenchBreak.CATCH&&prior>BenchBreak.CATCH)
                    LIFT.cue(w,plan,BenchBreak.CASE.add(0,.15,0),.32f);
                if(phase==BenchBreak.OPEN&&path.task()==Scene.DRINK)
                    UNCAP.cue(w,plan,COUNTER.add(.146,1.485,.391),.36f);
                if(phase>=62&&prior<62)CROWN.cue(w,plan,BenchBreak.CAP,.19f);
                if(phase>=74&&prior<74)SIP.cue(w,plan,COUNTER.add(.09,1.68,.301),.29f);
                if(phase>=BenchBreak.DOWN&&prior<BenchBreak.DOWN)
                    COASTER.cue(w,plan,BenchBreak.GLASS,.43f);
            }
            case RECEIVE->{if(age==19||age==62)CLASP.cue(w,plan,SEAL,.29f);}
            default->{}
        }
    }
}
