package frostbases.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Local sound design, separate from the gameplay channel. The server never
 * receives asset names, weights or a player's language preference. A take
 * can start on a real sound edge or the exact frame of an animation.
 */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class ActionVoices {
    private ActionVoices(){}
    private record Take(ResourceLocation event,int weight,String jaw,boolean call){}
    private record Route(float chance,int cooldown,int offset,int reach,float gain,int priority,
                         boolean first,boolean reply,boolean face,boolean lead,int rotation,
                         String group,List<Take> takes){}
    private record Use(BlockPos pos,String key){}
    private record Waiting(BlockEntity actor,Use use,Route route,long due,long seed){}
    private static volatile Map<String,Route> routes=Map.of();
    private static final class Cycle {
        long next,used,spoken;
        int played,missed;
        boolean introduced;

        boolean offer(long tick,Route rule,boolean combat,boolean demo,long seed){
            if(!combat && !demo && next>tick)return false;
            if(tick-used>2400 || rule.rotation>0 && played>=rule.takes.size() && tick-spoken>=rule.rotation)
                played=missed=0;
            // This clock measures inactivity, not time since a successful
            // take. Otherwise a quiet machine forgets every failed draw.
            used=tick;
            if(combat || demo || rule.first && !introduced || rule.chance>=1f)return true;
            if(rule.reply)return RandomSource.create(seed).nextFloat()<rule.chance;
            if(played>=rule.takes.size())return false;
            if(missed<3 && RandomSource.create(seed).nextFloat()>=rule.chance){
                missed++;
                next=tick+16;
                return false;
            }
            return true;
        }
        void played(long tick,int cooldown){
            introduced=true;
            played++;missed=0;used=spoken=tick;next=tick+cooldown;
        }
    }
    private static final Map<Use,Cycle> rest=new LinkedHashMap<>();
    private static final Map<String,Deque<ResourceLocation>> last=new HashMap<>();
    private static final Deque<ResourceLocation> recent=new ArrayDeque<>();
    private static final class Fight {
        final BlockPos origin;
        long lastShot;
        boolean heard;
        Fight(BlockPos origin){this.origin=origin.immutable();}
    }
    private static final List<Fight> fights=new ArrayList<>();
    private static Waiting queue;
    private static Line line;
    private static long now,after,priorityUntil,longAfter;
    private static int age;
    private static boolean flag(JsonObject a,String key){
        return a.has(key) && a.get(key).getAsBoolean();
    }
    private static int num(JsonObject a,String key,int fallback,int low,int high){
        return Math.clamp(a.has(key)?a.get(key).getAsInt():fallback,low,high);
    }
    private static float real(JsonObject a,String key,float fallback){
        float v=a.has(key)?a.get(key).getAsFloat():fallback;
        return Float.isFinite(v)?Math.clamp(v,0f,1f):fallback;
    }
    @SubscribeEvent public static void register(RegisterClientReloadListenersEvent e){
        e.registerReloadListener((ResourceManagerReloadListener)ActionVoices::load);
    }
    private static final java.util.regex.Pattern ACTION=java.util.regex.Pattern.compile("[a-z_]+/[a-z_]+/[a-z_0-9.]+");

    // One bad addition must not knock out the other takes, actions or
    // previously loaded table. An explicit empty list removes an action.
    private static int merge(JsonObject root,Map<String,Route> accepted){
        int ignored=0;
        for(var entry:root.entrySet()){
            var key=entry.getKey();
            if(!ACTION.matcher(key).matches() || accepted.size()>=512 && !accepted.containsKey(key)){
                ignored++;
                continue;
            }
            try{
                var value=entry.getValue().getAsJsonObject();
                var raw=value.getAsJsonArray("takes");
                if(raw==null){ignored++;continue;}
                if(raw.size()==0){accepted.remove(key);continue;}
                var takes=new ArrayList<Take>();
                for(var item:raw){
                    if(takes.size()==64)break;
                    try{
                        var name=item.isJsonObject()?item.getAsJsonObject().get("event"):item;
                        if(name==null || !name.isJsonPrimitive() || !name.getAsJsonPrimitive().isString()){
                            ignored++;
                            continue;
                        }
                        String id=name.getAsString();
                        var event=ResourceLocation.tryParse(id.contains(":")?id:FrostBases.ID+":"+id);
                        // No redirection to sirens, gameplay loops, music or a
                        // different mod. There is no recursive event routing.
                        if(event==null || !event.getNamespace().equals(FrostBases.ID) ||
                            !(event.getPath().startsWith("local_scene.") || event.getPath().startsWith("voice."))){
                            ignored++;
                            continue;
                        }
                        var obj=item.isJsonObject()?item.getAsJsonObject():null;
                        String jaw=obj!=null && obj.has("jaw")?obj.get("jaw").getAsString():"";
                        if(jaw.length()>200 || !jaw.chars().allMatch(ch->ch>='0' && ch<='9'))jaw="";
                        takes.add(new Take(event,obj==null?1:num(obj,"weight",1,1,100),jaw,obj!=null && flag(obj,"call")));
                    }catch(RuntimeException malformedTake){ignored++;}
                }
                if(takes.isEmpty())continue;
                String group=value.has("group")?value.get("group").getAsString():key;
                if(group.isBlank() || group.length()>80)group=key;
                var rule=new Route(real(value,"chance",.29f),num(value,"cooldown",640,12,12000),
                    num(value,"offset",0,0,50),num(value,"reach",7,2,14),real(value,"gain",.55f),
                    num(value,"priority",1,0,3),flag(value,"first"),flag(value,"reply"),flag(value,"face"),
                    flag(value,"lead"),num(value,"rotation",0,0,12000),group,List.copyOf(takes));
                accepted.put(key,rule);
            }catch(RuntimeException malformedAction){ignored++;}
        }
        return ignored;
    }

    private static void load(ResourceManager resources){
        var accepted=new LinkedHashMap<String,Route>();
        for(var resource:new TreeMap<>(resources.listResources("voice_routes",
            id->id.getNamespace().equals(FrostBases.ID) && id.getPath().endsWith(".json"))).entrySet()){
            try(var in=resource.getValue().openAsReader()){
                var root=JsonParser.parseReader(in).getAsJsonObject();
                int ignored=merge(root,accepted);
                if(ignored!=0)LogUtils.getLogger().warn("Skipped {} malformed or unsupported FrostBases voice entries in {}",ignored,resource.getKey());
            }catch(Exception e){
                LogUtils.getLogger().warn("Skipping invalid FrostBases voice table {} ({})",resource.getKey(),e.getClass().getSimpleName());
            }
        }
        reset();forgetTakes();routes=Map.copyOf(accepted);
        DeviceMix.reloaded();
    }

    // Practice travel stops local sound objects and ends an encounter,
    // but changing benches must not make every booth play take one.
    static void forgetTakes(){last.clear();recent.clear();}
    static void reset(){
        if(line!=null){
            line.finish();
            Minecraft.getInstance().getSoundManager().stop(line);
        }
        queue=null;line=null;rest.clear();fights.clear();after=priorityUntil=longAfter=now=0;age=0;
    }
    // One mouth at the sound source. A pair of workers must not recite
    // the same line in unison. The private pack supplies a 20 Hz envelope,
    // so the render thread has no decoder, audio access or world scan.
    static double jaw(BlockEntity actor,int seed,double time){
        var live=line;
        if(live==null || live.prop!=actor || live.fade>=0 || live.isStopped() || live.jaw.isEmpty())return -1;
        if(!live.cast){live.speaker=seed;live.cast=true;}
        if(live.speaker!=seed)return -1;
        int index=Math.max(0,age-1);
        if(index>=live.jaw.length())return -1;
        double a=live.jaw.charAt(index)-'0',b=index+1<live.jaw.length()?live.jaw.charAt(index+1)-'0':0;
        return (a+(b-a)*(time-Math.floor(time)))/9.;
    }

    static boolean speaking(){return line!=null || queue!=null;}
    static void urgent(int ticks){
        queue=null;
        if(line!=null)line.hush();
        priorityUntil=Math.max(priorityUntil,now+ticks);
    }
    /** Only an already audible muzzle serves as the origin. No target,
     * hit marker, tracker, hidden projectile or barrel status is consulted. */
    private static void shot(BlockPos pos,boolean second){
        fights.removeIf(f->now-f.lastShot>160);
        Fight group=null;
        for(var f:fights)if(f.origin.closerThan(pos,16)){group=f;break;}
        if(group==null){
            group=new Fight(pos);
            if(fights.size()==32)fights.removeFirst();
            fights.add(group);
        }
        group.lastShot=now;
        if(second && !group.heard && act(pos,"burst"))group.heard=true;
    }
    static void signal(BlockPos pos,Signal s,SoundInstance sound){
        // Move routine speech out of a gun's way while it takes aim.
        // Leave the actual gunner's cry alone through the whole burst.
        if(s==Signal.AIM || s==Signal.BURST || s==Signal.RAIL_CHARGE || s==Signal.JET_VALVE){
            if(line!=null && !line.gunner)line.hush();
            if(queue!=null && !queue.use.key.endsWith("/burst"))queue=null;
        }
        switch(s){
            case EVACUATION,CORE_BLAST,FINAL_CALL,SETTLE -> {urgent(68);return;}
            case WATCH_ALARM,WATCH_ANSWER,ALARM,DRILL_CALL,ESCAPE_TRIP,POWER_LOST -> {urgent(27);return;}
            case BURST,BURST_FOLLOW -> {shot(pos,s==Signal.BURST_FOLLOW);return;}
            case AIM,FIX,IMPACT,SHIELD,SENSOR_TRIP,QUIET_TAP,TRIP_WARNING,TRAP_GATE_WARN ->
                {return;} // a technical signal or warning, never a successful outcome
            default->{}
        }
        String id=switch(s){case COOL->"overheat";default->s.name().toLowerCase(Locale.ROOT);};
        act(pos,id);
    }
    private static boolean see(Waiting w){
        if(w.use.key.endsWith("/answer") && (!(w.actor instanceof PowerNode n) || !WorkshopTheatre.workingPartner(n)))return false;
        return w.route.face?TheatreCues.visible(w.actor,w.route.reach):TheatreCues.nearby(w.actor,w.route.reach);
    }
    private static boolean busy(Minecraft mc){
        return now<priorityUntil || AlarmAnswer.activeCall() || !LocalSound.enabled() || mc.player==null ||
            mc.level==null || mc.player.isSpectator() || mc.getCameraEntity()!=mc.player ||
            !mc.player.isAlive() || mc.isPaused() || mc.options.getSoundSourceVolume(SoundSource.BLOCKS)<=0 ||
            mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0;
    }
    /** Client-only sink of a server-verified outcome or a real animation
     * boundary. Never posts to the network. A queue is only an offset to the
     * visible contact in this action, not a backlog of failed reactions. */
    static boolean animation(BlockEntity source,String action){
        if(source instanceof PowerNode n && routes.containsKey(n.series().getSerializedName()+"/"+n.type().id()+"/"+action)){
            act(n.getBlockPos(),action);
            return true; // An intentional rest is not a request for the stock backup.
        }
        return act(source.getBlockPos(),action);
    }

    public static boolean act(BlockPos at,String action){
        if(routes.isEmpty() || at==null)return false;
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread() || busy(mc) || !DeviceMix.loaded(mc.level,at))return false;
        var source=mc.level.getBlockEntity(at);
        String key;
        if(source instanceof PowerNode n){
            if(n.evacuation()>0)return false;
            key=n.series().getSerializedName()+"/"+n.type().id()+"/"+action;
        }else if(source instanceof Node n)key=n.series().getSerializedName()+"/"+(n.core()?"core":"vault")+"/"+action;
        else return false;
        var rule=routes.get(key);
        if(rule==null || rule.chance<=0 || rule.gain<=0)return false;
        boolean combat=action.equals("burst"),linked=rule.reply || combat;
        if(line!=null || queue!=null && rule.priority<=queue.route.priority ||
            TheatreCues.performing() || !linked && now<after ||
            !combat && rule.priority<2 && !TheatreCues.propsEnabled())return false;
        var use=new Use(at.immutable(),key);
        // A shared block and game clock keep observers on the same take
        // without broadcasting any extra identifying data.
        long seed=at.asLong()^((mc.level.getGameTime()>>2)*0x9E3779B97F4A7C15L)^key.hashCode();
        var w=new Waiting(source,use,rule,now+rule.offset,seed);
        if(!see(w))return false;
        var cycle=rest.get(use);
        if(cycle==null){
            if(rest.size()>=256)rest.remove(rest.keySet().iterator().next());
            cycle=new Cycle();rest.put(use,cycle);
        }
        if(!cycle.offer(now,rule,combat,TheatreCues.rehearsal(),seed))return false;
        queue=w;
        return true;
    }
    private static Take draw(Minecraft mc,Waiting w){
        var pool=new ArrayList<Take>();
        boolean longRest=!w.route.reply && now<longAfter && !TheatreCues.rehearsal();
        for(var take:w.route.takes){
            if(longRest && (take.jaw.length()>58 || take.jaw.isEmpty() && w.route.priority<2))continue;
            var ev=mc.getSoundManager().getSoundEvent(take.event);
            if(ev!=null && ev.getWeight()>0)pool.add(take);
        }
        if(pool.isEmpty())return null;
        var previous=last.get(w.route.group);
        if(w.route.lead && previous==null)return pool.getFirst();
        if(previous!=null)for(var old:previous){
            if(pool.stream().anyMatch(t->!t.event.equals(old)))pool.removeIf(t->t.event.equals(old));
        }
        // Do not immediately repeat a worker who has the same response
        // assigned to a different appliance in the same room.
        for(var old:recent)if(pool.size()>1 && pool.stream().anyMatch(t->!t.event.equals(old)))
            pool.removeIf(t->t.event.equals(old));
        int n=RandomSource.create(w.seed^0x6A09E667F3BCC909L).nextInt(pool.stream().mapToInt(Take::weight).sum());
        for(var take:pool)if((n-=take.weight)<0)return take;
        return pool.getFirst();
    }
    static void tick(Minecraft mc,long tick){
        now=tick;
        if(line!=null && (line.isStopped() || ++age>5 && !mc.getSoundManager().isActive(line) || age>208)){
            var end=line;
            line.finish();line=null;
            after=now+(TheatreCues.rehearsal()?6:age<=32?30:46);
            if(age>58)longAfter=now+760;
            if(end.call && end.fade<0 && age>=Math.max(6,end.jaw.length()-4) && age<=208 &&
               !busy(mc) && TheatreCues.propsEnabled() && queue==null){
                var responder=WorkshopTheatre.partner(end.prop);
                if(responder!=null)act(responder.getBlockPos(),"answer");
            }
        }
        if(queue==null || tick<queue.due)return;
        var pending=queue;queue=null;
        if(line!=null || busy(mc) || TheatreCues.performing() || !see(pending) ||
           pending.actor instanceof PowerNode n && n.evacuation()>0)return;
        var r=pending.route;
        var take=draw(mc,pending);if(take==null)return;
        line=new Line(pending.actor,take,r,pending.use.key.endsWith("/burst"));age=0;
        var cycle=rest.get(pending.use);
        if(cycle!=null)cycle.played(now,r.cooldown);
        var previous=last.computeIfAbsent(r.group,k->new ArrayDeque<>());
        previous.remove(take.event);previous.addFirst(take.event);
        if(previous.size()>2)previous.removeLast();
        recent.remove(take.event);recent.addFirst(take.event);
        if(recent.size()>2)recent.removeLast();
        mc.getSoundManager().play(line);
    }
    private static final class Line extends AbstractTickableSoundInstance{
        final BlockEntity prop;
        final int reach;
        final float gain;
        int fade=-1;
        final boolean gunner,call;
        final String jaw;
        int speaker;
        boolean cast;
        Line(BlockEntity prop,Take take,Route rule,boolean gunner){
            super(SoundEvent.createVariableRangeEvent(take.event),SoundSource.BLOCKS,RandomSource.create());
            jaw=take.jaw;
            call=take.call && !rule.reply && prop instanceof PowerNode n && n.type()==PowerType.CHARGER;
            this.prop=prop;this.gunner=gunner;reach=rule.reach;volume=gain=rule.gain;pitch=1;
            var at=prop.getBlockPos().getCenter();x=at.x;y=at.y;z=at.z;
        }
        void finish(){stop();}
        void hush(){if(fade<0)fade=4;}
        @Override public void tick(){
            var mc=Minecraft.getInstance();
            if(mc.level==null || mc.player==null || mc.level!=prop.getLevel() ||
               !DeviceMix.loaded(mc.level,prop.getBlockPos())){stop();return;}
            // Turning away, a ricochet or the last shot is not an abort.
            // New takes still require clear sight of the equipment.
            if(!LocalSound.enabled() || prop.isRemoved() || !mc.player.isAlive() ||
               mc.player.isSpectator() || mc.getCameraEntity()!=mc.player ||
               !prop.getBlockPos().closerToCenterThan(mc.player.getEyePosition(),reach+1) ||
               prop instanceof PowerNode n && n.evacuation()>0)hush();
            if(fade>0){
                volume=gain*--fade/4f;
                if(fade==0)stop();
            }
        }
    }
}
