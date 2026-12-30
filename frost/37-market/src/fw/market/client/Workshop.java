package fw.market.client;

import com.google.gson.*;
import fw.market.Settlement;
import fw.market.VoicePlayer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Mouth, gesture and a caption on the work surface share one clock. There is
 * no character-by-character dialogue, no text overlay and no auto-chat. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class Workshop {
    @SubscribeEvent public static void opening(net.neoforged.neoforge.client.event.ScreenEvent.Opening e){
        if(Minecraft.getInstance().screen instanceof MarketScreen desk&&desk.localConversation()
            &&e.getNewScreen()!=null&&"northatlas.QuestDialog".equals(e.getNewScreen().getClass().getName()))e.setCanceled(true);
    }
    private static final Set<String> cast=new HashSet<>();
    private static final Map<String,Act> active=new HashMap<>();
    private static final Map<String,String> motion=new HashMap<>();
    private static boolean sound;
    private static final Minecraft mc=Minecraft.getInstance();

    static void cast(JsonObject packet){
        cast.clear();
        if(!Boolean.getBoolean("frost.market.classicView")&&packet.has("wardrobe"))
            for(var id:packet.getAsJsonArray("wardrobe"))cast.add(id.getAsString());
        sound=packet.has("foley")&&packet.get("foley").getAsBoolean();
        active.entrySet().removeIf(t->{
            if(cast.contains(t.getKey()))return false;
            t.getValue().silence();return true;
        });
        if(!cast.isEmpty()&&motion.isEmpty()){
            var key=ResourceLocation.fromNamespaceAndPath("frostmarket","motion/residents.json");
            var r=mc.getResourceManager().getResource(key);
            if(r.isPresent())try(var in=r.get().openAsReader()){
                JsonParser.parseReader(in).getAsJsonObject().entrySet().forEach(e->motion.put(e.getKey(),e.getValue().getAsString()));
            }catch(Exception invalid){System.err.println("[FrostMarket] Optional lip curves unavailable.");}
        }
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        for(var a:active.values())a.silence();
        cast.clear();active.clear();motion.clear();StreetSounds.clear();SiteView.clear();SignNeedle.clear();BearingPanel.forget();steam(0);
    }
    public static boolean dressed(String id){return cast.contains(id);}
    static boolean empty(){return cast.isEmpty();}
    static Act byRole(String name){return active.get(name);}
    static Act of(String role,Entity e){
        var a=active.get(role);
        if(a==null||a.actor!=e){
            if(a!=null)a.silence();
            active.put(role,a=new Act(role,e));
        }
        return a;
    }
    private static int pressure;
    private static long until;
    public static void steam(int phase){
        var level=Minecraft.getInstance().level;
        pressure=level==null?0:Math.clamp(phase,0,2);
        until=level==null?0:level.getGameTime()+46;
    }
    static int steam(long now){return now<=until?pressure:0;}
    public static void receive(JsonObject packet){
        if(mc.level==null)return;
        var cue=packet.getAsJsonObject("performance");
        var role=cue.get("role").getAsString();
        if(!dressed(role))return;
        var e=mc.level.getEntity(cue.get("actor").getAsInt());
        if(e==null||!Settlement.actor(e).equals(role))return;
        var a=of(role,e);
        long now=mc.level.getGameTime();
        if(packet.has("motion")){
            a.direct(packet,now);
            return;
        }
        if(packet.has("tool")){
            var key=packet.get("tool").getAsString();
            if(role.equals("grinch")&&key.equals("parcel"))a.packAt=now;
            if(role.equals("walrus")&&(key.equals("winch")||key.equals("rope")||key.equals("brine"))){
                if(key.equals("winch"))a.catchAt=now;else a.packAt=now;
                if(now-a.workAt>=8)a.tool(key,key.equals("winch")?.34f:.48f);
            }
            if(key.equals("flue")&&role.equals("yeti")&&packet.has("notch")&&packet.has("reading")){
                a.valve(packet.get("notch").getAsInt(),packet.get("reading").getAsInt(),now);
                if(now-a.workAt>=8)a.tool(key,.45f);
            }
            if(Set.of("drive","needle","trim","switch").contains(key))a.tool(key,key.equals("drive")?.58f:.44f);
        }
        if(packet.has("meaning")){
            a.meaning=packet.get("meaning").getAsString();a.spoken=now;
        }
        if(!cue.has("take"))return;
        int take=cue.get("take").getAsInt();
        if(!packet.get("play").getAsBoolean()||a.take>=take)return;
        a.take=take;a.started=now;a.glance=cue.get("glance").getAsInt();
        a.word=cue.get("word").getAsString();
        a.curve=motion.getOrDefault(role+"."+a.word,"");
        a.say();
    }
    static double step(double x){
        x=Math.clamp(x,0,1);return x*x*(3-2*x);
    }
    static double pulse(double t,double a,double b,double c,double d){
        return step((t-a)/(b-a))*step((d-t)/(d-c));
    }
    static final class Act {
        final String role;
        final Entity actor;
        fw.market.WinchRig winch;
        long glanceAt=-1000,searchAt;
        int take=-1,glance,phase=-1;
        double started=-1.e6,spoken=-1.e6,changedAt=-1.e6;
        double cycle,priorCycle,pace,priorPace,seated,lastSeated,weight,prevWeight;
        String curve="",word="",meaning="";
        Call voice,work;
        final int offset,period;
        long workAt=-1000,valveAt=-1000,catchAt=-1000,packAt=-1000;
        double handle=3,needle=2,newHandle=3,newNeedle=2;
        double scale(double at,boolean draft){
            double old=draft?needle:handle,target=draft?newNeedle:newHandle;
            double t=at-valveAt;
            if(t<0)return old;
            double value=t<8?target+(old-target)*(draft?Math.cos(.84*t):1)*Math.pow(1-t/8,3.8):target;
            double fade=step((t-144)/31);
            return value+((draft?2:3)-value)*fade;
        }
        void valve(int notch,int reading,long now){
            needle=scale(now,true);handle=scale(now,false);
            newNeedle=reading;newHandle=notch;valveAt=now;
        }
        Act(String r,Entity owner){
            role=r;actor=owner;
            int k=Math.floorMod(owner.getUUID().hashCode(),89);
            offset=61+k;period=524+k*2;
            update(true);
        }
        String execution="",gesture="";
        long entrance=-1,exit=-1;
        double turn;
        void direct(JsonObject packet,long now){
            String id=packet.get("execution").getAsString();
            String action=packet.get("motion").getAsString();
            if(action.equals("stop")){
                if(id.equals(execution))exit=Math.min(exit,now+4);
                return;
            }
            if(id.equals(execution))return;
            if(!action.equals("LOOK")&&!action.equals("PAUSE"))return;
            long left=Math.clamp(packet.get("left").getAsLong(),0L,120L);
            if(left<3)return;
            execution=id;gesture=action;entrance=now;exit=now+left;
            turn=action.equals("LOOK")?Math.clamp(packet.get("turn").getAsDouble(),-38.,38.):0;
        }
        double directed(double at){
            if(at>=exit||at<entrance)return 0;
            double rise=Math.min(6,(exit-entrance)*.45);
            return step((at-entrance)/rise)*step((exit-at)/rise);
        }
        int stamp(){
            if(actor instanceof groundwork.BeaverMiner b)return b.phase();
            if(actor instanceof groundwork.SableTailor s)return s.scene();
            return 0;
        }
        void update(boolean begin){
            int state=stamp();long t=actor.level().getGameTime();
            if(state!=phase){phase=state;changedAt=begin?t-90:t;}
            if(role.equals("beaver")&&t>=searchAt){
                searchAt=t+8;
                if(winch==null||!winch.isAlive()||winch.distanceToSqr(actor)>6)
                    winch=actor.level().getEntitiesOfClass(fw.market.WinchRig.class,actor.getBoundingBox().inflate(2),r->!r.cart()&&r.panel()<0)
                        .stream().findFirst().orElse(null);
                if(state==0&&winch!=null&&!winch.turning()&&!winch.delivered()&&t-glanceAt>362
                    &&mc.player!=null&&mc.player.distanceToSqr(actor)<36&&mc.screen==null&&t-started>23)glanceAt=t;
            }
            double speed=Math.min(.235,Math.hypot(actor.getX()-actor.xOld,actor.getZ()-actor.zOld));
            boolean sitting=switch(role){
                case "beaver" -> state==0||state==11;
                case "sable" -> state==0||state>=7;
                default -> false;
            };
            double sit=sitting?1:0;
            if(begin)lastSeated=seated=sit;
            lastSeated=seated;
            seated=Mth.approach((float)seated,(float)sit,role.equals("beaver")?.088f:.129f);
            priorCycle=cycle;priorPace=pace;
            pace+=.38*(Math.min(1,speed*9)-pace);
            if(speed>.001)cycle+=speed*(role.equals("sable")?5.85:4.20);
            prevWeight=weight;weight+=.32*((phase==0&&t-started>72&&t>=exit?1:0)-weight);
            if(begin)prevWeight=weight=phase==0?1:0;
            long beat=Math.floorMod(t+offset,period);
            // These are contact frames in the idle takes, not random periodic chatter.
            if(weight>.85&&t-workAt>120&&actor.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<105){
                if(role.equals("grinch")&&beat==86&&t-packAt>72)tool("scale",.48f);
                if(role.equals("beaver")&&beat==118)tool("crank",.33f);
                if(role.equals("sable")&&beat==91)tool("tape",.38f);
                if(role.equals("walrus")&&beat==97&&t-catchAt>30)tool("cork",.41f);
                if(role.equals("crow")&&beat==61)tool("locks",.44f);
                if(role.equals("yeti")&&beat==86)tool("embers",.32f);
            }
            if(role.equals("grinch")&&actor.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<120){
                long n=t-packAt;
                if(n==8)tool("fold",.53f);
                if(n==23)tool("tie",.55f);
                if(n==39)tool("casebox",.47f);
            }
            if(role.equals("yeti")&&actor.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<105){
                if(weight>.85&&beat==244&&t-workAt>120)tool("steam",.30f);
                if(word.startsWith("done")&&t-started==17&&t-workAt>32)tool("bellows",.43f);
            }
            if(role.equals("crow")&&actor.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<105){
                if(weight>.85&&beat==93&&t-workAt>25)tool("leaf",.32f);
                if(word.startsWith("yes")&&t-started==9&&t-workAt>28)tool("stamp",.65f);
            }
        }
        double mouth(double t){
            double x=(t-started)*1.25;
            int i=(int)x;
            if(x<0||i+1>=curve.length())return 0;
            return Mth.lerp(x-i,Character.digit(curve.charAt(i),16),Character.digit(curve.charAt(i+1),16))/15.;
        }
        String caption(){
            if(mc.level==null||mc.level.getGameTime()-spoken>92)return "";
            return meaning;
        }
        void silence(){
            if(voice!=null)voice.hush();
            if(work!=null)work.hush();
        }
        void say(){
            if(voice!=null)voice.hush();
            if(sound&&!curve.isEmpty()){
                voice=new Call(this,word,true,.72f);
                mc.getSoundManager().play(voice);
            }
        }
        void tool(String key,float gain){
            if(!sound||actor.isRemoved())return;
            workAt=actor.level().getGameTime();
            if(work!=null)work.hush();
            work=new Call(this,key,false,gain);mc.getSoundManager().play(work);
        }
    }
    static boolean foreground(){
        if(mc.level==null)return false;
        long clock=mc.level.getGameTime();
        var ear=mc.gameRenderer.getMainCamera().getPosition();
        for(var a:active.values())if((clock-a.started<34||clock-a.workAt<20)&&
                a.actor.distanceToSqr(ear)<166)return true;
        return false;
    }
    @SubscribeEvent public static void update(ClientTickEvent.Post e){
        if(mc.isPaused()||mc.level==null)return;
        if(!cast.isEmpty())StreetSounds.pulse(mc.level,sound);
        if(active.isEmpty())return;
        var it=active.values().iterator();
        while(it.hasNext()){
            var a=it.next();
            if(a.actor.isRemoved()||a.actor.level()!=mc.level){a.silence();it.remove();continue;}
            a.update(false);
        }
    }
    private static final class Call extends AbstractTickableSoundInstance {
        final Act a;
        final boolean talk;
        final Vec3 station;
        final float amount;
        float obstruction=1;
        int elapsed;
        boolean fade;
        Call(Act owner,String key,boolean talk,float gain){
            super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                "frostmarket","settler."+owner.role+"."+key)),talk?SoundSource.NEUTRAL:SoundSource.BLOCKS,RandomSource.create());
            a=owner;this.talk=talk;amount=gain;
            var frame=talk?null:SiteView.place(owner.role);
            station=frame==null||"v1".equals(frame.design())?null:switch(key){
                case "winch"->frame.local(-3.52,1.42,1.1);
                case "rope","brine"->frame.local(3.13,1.42,1.15);
                case "drive","switch"->frame.local(5.5,.85,6.17);
                case "needle"->frame.local(-3.01,1.57,.14);
                case "stamp"->frame.local(2.9,9.33,-.06);
                case "flue"->frame.local(6.11,1.56,-.88);
                case "steam","embers"->frame.local(-1.5,1.56,-1.47);
                default->null;
            };
            position(true);
        }
        void hush(){fade=true;}
        private void position(boolean initial){
            var e=a.actor;
            double yaw=Math.toRadians(e.getYRot());
            boolean parcel=a.role.equals("grinch");
            double side=talk?0:parcel?getLocation().getPath().endsWith(".scale")?-.54:.52:a.role.equals("beaver")?.82:-.37;
            double front=parcel?talk?.19:.82:talk?.27:.49;
            x=e.getX()+Math.cos(yaw)*side-Math.sin(yaw)*front;
            y=e.getY()+(parcel?talk?2.36:1.57:talk?(a.role.equals("yeti")?1.75:1.55):.96);
            z=e.getZ()+Math.sin(yaw)*side+Math.cos(yaw)*front;
            if(station!=null){x=station.x;y=station.y;z=station.z;}
            var ear=mc.gameRenderer.getMainCamera().getPosition();
            if(elapsed%4==0&&mc.level!=null&&mc.player!=null){
                var hit=mc.level.clip(new ClipContext(ear,new Vec3(x,y,z),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
                obstruction=hit.getType()==HitResult.Type.MISS||
                    station!=null&&hit.getBlockPos().equals(net.minecraft.core.BlockPos.containing(station))?1:.27f;
            }
            boolean speech=VoicePlayer.speaking();
            float mix=talk?(speech?.68f:1):(speech||e.level().getGameTime()-a.started<31?.27f:1);
            float target=amount*obstruction*mix;
            volume=initial?target:Mth.lerp(.32f,volume,target);
        }
        @Override public void tick(){
            if(fade){if((volume*=.25f)<.024f)stop();return;}
            if(++elapsed>80||a.actor.isRemoved()||mc.level!=a.actor.level()){stop();return;}
            position(false);
        }
    }
}
