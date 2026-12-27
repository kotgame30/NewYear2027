package fw.snowroot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static fw.snowroot.Snowroot.*;

@EventBusSubscriber(modid=Snowroot.ID)
public final class Ritual {
    /** One instance in the campaign. Activation times persist even mid-stroke. */
    static final class State extends SavedData{
        final CompoundTag data;
        final Map<String,Map<UUID,Long>> strikes=new HashMap<>();
        long harp=-200;
        State(){data=new CompoundTag();}
        State(CompoundTag t, HolderLookup.Provider r){data=t.copy();}
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r){return t.merge(data);}
        boolean on(String key){return data.contains(key);}
        int age(String key,long t){return on(key)?(int)Math.min(100000,Math.max(0,t-data.getLong(key))):-1;}
        boolean start(String key,long t){
            if(on(key))return false;
            data.putLong(key,t);setDirty();return true;
        }
        void remember(String key,String room){data.putString(key,room);setDirty();}
    }
    static State state(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(State::new,State::new),"snowroot_ritual");
    }
    static String id(ServerPlayer player){return "visit_"+player.getStringUUID();}
    static void message(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s).withColor(0xBCEFFA),true);}
    static void sound(ServerLevel l,Vec3 v,SoundEvent e,float level,float pitch){
        l.playSound(null,v.x,v.y,v.z,e,SoundSource.BLOCKS,level,pitch);
    }
    static void note(ServerLevel l,String key,SoundEvent e,float volume,float pitch){sound(l,keys.get(key).center(),e,volume,pitch);}
    static void block(ServerLevel l,BlockPos at,int beat){
        var s=l.getBlockState(at);
        if(s.hasProperty(BEAT)&&s.getValue(BEAT)!=beat)l.setBlock(at,s.setValue(BEAT,beat),2|16);
    }
    // A gate takes fifteen small, physical steps. Only moving cells are updated, never whole chunks of scenery.
    static void position(ServerLevel l,String key,int beat){
        var part=keys.get(key);
        if(part==null||!here(l,part.at()))return;
        int old=value(l,key);
        if(old==beat)return;
        for(var bp:part.motion())block(l,bp,beat);
        block(l,part.at(),beat);
        if(!part.motion().isEmpty()&&old==0&&beat<=2)
            note(l,key,key.startsWith("lock")?SoundEvents.WOODEN_TRAPDOOR_OPEN:SoundEvents.PISTON_EXTEND,.69f,.59f);
        if(!part.motion().isEmpty()&&beat==15&&old>=13)
            note(l,key,SoundEvents.DEEPSLATE_PLACE,.8f,.55f);
    }
    static int ramp(int n,int delay,int ticks){return Math.clamp(Math.round((n-delay)*15f/ticks),0,15);}
    static int shards(State s){return s.on("night")?3:s.on("crown")?2:s.on("dawn")?1:0;}
    static boolean ready(State s,String gate,long tick){
        return switch(gate){
            case "cascade" -> s.age("lock2",tick)>=32;
            case "pupilgate" -> s.on("apprentice");
            case "vigil" -> shards(s)==3&&s.on("apprentice")&&s.on("lock2");
            default -> false;
        };
    }
    static void step(ServerLevel l,State s,long tick){
        int a=s.age("lock1",tick),b=s.age("lock2",tick);
        if(s.on("secret"))position(l,"secret",ramp(s.age("secret",tick),0,41));
        if(a>=0){
            position(l,"lock1",ramp(a,0,17));position(l,"flow1",ramp(a,11,11));position(l,"fill1",ramp(a,21,11));
            if(a==27)note(l,"fill1",SoundEvents.AMETHYST_BLOCK_CHIME,1.14f,1.11f);
        }
        if(b>=0){
            position(l,"lock2",ramp(b,0,17));position(l,"flow2",ramp(b,11,11));position(l,"fill2",ramp(b,21,11));
            if(b==27)note(l,"fill2",SoundEvents.AMETHYST_BLOCK_CHIME,1.14f,1.35f);
        }
        position(l,"dial",b>=27?15:a>=27?7:0);
        for(String k:List.of("dawn","crown","night"))if(s.on(k))position(l,k,ramp(s.age(k,tick),0,12));
        for(String k:List.of("cascade","pupilgate","vigil")){
            if(ready(s,k,tick))s.start(k,tick);
            if(s.on(k))position(l,k,ramp(s.age(k,tick),3,29));
        }
        // The entire lake opens a voluntary way home only once the real Witch has died.
        if(s.on("mistress")){
            int age=s.age("mistress",tick);
            position(l,"mistress",ramp(age,20,76));
            if(age==43||age==63||age==88)note(l,"mistress",SoundEvents.AMETHYST_BLOCK_CHIME,1.97f,age==43?.74f:age==63?1f:1.41f);
            if(age==98)for(var player:l.players())if(player.distanceToSqr(Site.LAKE)<37*37)
                message(player,"Лес отпускает тебя   ·   коснись светлой трещины в скале, чтобы вернуться");
        }
        long ringing=tick-s.harp;
        position(l,"harp",ringing>=0&&ringing<49?15:0);
        if(ringing==10||ringing==23||ringing==40)
            note(l,"harp",SoundEvents.AMETHYST_BLOCK_CHIME,.83f,ringing==10?1.32f:ringing==23?.93f:1.55f);
        // No orphaned open lids after ESC, disconnect, simultaneous access, unload or an abrupt stop.
        if(tick%3==0)for(var pair:keys.entrySet()){
            String k=pair.getKey();
            if(!k.startsWith("chest")||!l.hasChunkAt(pair.getValue().at()))continue;
            var at=BlockPos.containing(pair.getValue().center()).below(2);
            boolean opened=false;
            for(var p:l.players())if(p.containerMenu instanceof ChestMenu c&&c.getContainer() instanceof BarrelBlockEntity barrel&&barrel.getBlockPos().equals(at)){opened=true;break;}
            position(l,k,opened?15:0);
        }
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e){
        Level level=e.getLevel();
        if(!here(level,e.getPos())||!level.getBlockState(e.getPos()).is(of("mount")))return;
        String k=click.get(e.getPos().asLong());
        if(k==null||k.isEmpty()||e.getEntity().isSpectator())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(e.getEntity() instanceof ServerPlayer p))return;
        if(!p.canInteractWithBlock(e.getPos(),.2))return;
        invoke(p,k);
    }
    static void invoke(ServerPlayer p,String k){
        ServerLevel l=p.serverLevel();
        State s=state(l);long t=l.getGameTime();
        if(k.startsWith("chest")){
            var center=keys.get(k).center();
            if(l.getBlockEntity(BlockPos.containing(center).below(2)) instanceof BarrelBlockEntity box){
                p.openMenu(new SimpleMenuProvider((i,inv,user)->ChestMenu.threeRows(i,inv,box),Component.literal("Берестяной ларь")));
            }
            return;
        }
        switch(k){
            case "lock1","lock2" -> {
                if(k.equals("lock2")&&s.age("lock1",t)<31){
                    note(l,k,SoundEvents.DEEPSLATE_PLACE,.65f,.7f);message(p,"Сначала наполни среднюю чашу");return;
                }
                if(s.start(k,t))note(l,k,SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,1.2f,.77f);
            }
            case "secret" -> {
                if(s.start(k,t))note(l,k,SoundEvents.CHISELED_BOOKSHELF_PICKUP,.87f,.52f);
            }
            case "dawn","crown","night" -> {
                int n=List.of("dawn","crown","night").indexOf(k);
                if(n>shards(s)){
                    message(p,shards(s)==0?"Первой просыпается заря":"Следующий осколок выше остальных");
                    note(l,k,SoundEvents.AMETHYST_BLOCK_CHIME,.56f,.54f);return;
                }
                if(s.start(k,t))note(l,k,SoundEvents.AMETHYST_BLOCK_RESONATE,1.28f,.8f+.29f*n);
            }
            case "mistress" -> {
                if(!s.on(k)){message(p,"Пока Хозяйка держит озеро, камень молчит");return;}
                if(s.age(k,t)<96){message(p,"Свет поднимается по трещине");return;}
                s.remember(id(p),"1");
                Footing.reset(p);
                warp(p,"1");
                sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_RESONATE,1.16f,.74f);
                message(p,"Морозная ведьма повержена   ·   ты снова в Белом лесу");
            }
            case "cascade" -> {if(!s.on("lock2"))message(p,"Две задвижки разделяют три чаши");}
            case "pupilgate" -> {if(!s.on("apprentice"))message(p,"Проход держит Первая ученица");}
            case "vigil" -> {if(shards(s)<3)message(p,"Коснись трёх посохов вдоль берега");}
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void death(LivingDeathEvent e){
        var entity=e.getEntity();
        if(!(entity.level() instanceof ServerLevel l)||!entity.getTags().contains("whiteforest"))return;
        var g=Chronicle.guardian(entity);
        if(g==null||!here(l,entity.blockPosition()))return;
        State s=state(l);
        if(Chronicle.open(g,s)&&s.start(g.id(),l.getGameTime())){
            Chronicle.finish(l,s,g,entity,e.getSource().getEntity());
            sound(l,entity.position(),SoundEvents.BEACON_POWER_SELECT,.74f,.68f);
        }
    }
    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(!e.getPlayer().isCreative()&&e.getLevel() instanceof Level l&&here(l,e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!p.isCreative()&&here(p.level(),e.getPos()))e.setCanceled(true);
    }


    static final String[] camps={"16","4","18","20","6","21","22","10","24","25","25north","11","11west","12","26","27","13"};
    static void warp(ServerPlayer p,String k){
        float[] a=spots.get(k);if(a==null)return;
        Footing.reset(p);p.closeContainer();p.stopRiding();
        p.teleportTo(p.serverLevel(),a[0],a[1],a[2],a[3],a[4]);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
    }
    static String recall(ServerPlayer p,State s){
        String room=s.data.getString(id(p));return spots.containsKey(room)?room:"1";
    }
    static String fall(double x,double y,double z){
        x-=Site.X;y-=Site.Y;z-=Site.Z;
        if(y<149&&y>111&&x>-22&&x<25&&z>27&&z<78)return "3";
        if(y<132&&y>78&&x>-143&&x<-83&&z>-74&&z<-13)return "5";
        if(y<133&&y>110&&x>-44&&x<8&&z>-111&&z<-65)return "19";
        if(y<136.6&&y>81&&Math.hypot(x+67.5,z+110)<(y<104.91?8.6:4.84))return "20";
        if(y<97&&y>47&&x>-157&&x<-91&&z>-192&&z<-139)return "6";
        if(y<23.9&&y>-24&&x>188&&x<251&&z>24&&z<82)return "12";
        if(y<9.5&&y>-39&&x>104&&x<162&&z>75&&z<126)return "26";
        return null;
    }
    static void explore(ServerPlayer p,ServerLevel l,State s,long tick){
        if(!p.isAlive()||p.isSpectator()||p.isCreative())return;
        if(!s.on(id(p))){
            if(!Chronicle.near(p,.5,184,105.5,7))return;
            s.remember(id(p),"1");
            message(p,"Белый лес   ·   следуй за расколотым ромбом");
        }
        if(Footing.check(p,l,s,tick))return;
        if(p.distanceToSqr(Site.X-16.25,Site.Y+139,Site.Z-85.5)<37&&tick-s.harp>=127){
            s.harp=tick;note(l,"harp",SoundEvents.BELL_BLOCK,.38f,1.58f);
        }
        if(tick%5!=0)return;
        Chronicle.walk(p,s);
        for(String tag:camps){
            float[] a=spots.get(tag);
            if(p.distanceToSqr(a[0],a[1],a[2])>19.36||recall(p,s).equals(tag))continue;
            s.remember(id(p),tag);
            if(s.start("seen_"+p.getStringUUID()+"_"+tag,tick))
                sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.42f,1.02f);
        }
    }
    // A forest death is the only time a camp takes precedence. Beds, anchors and
    // ordinary deaths elsewhere keep the original respawn position and ownership.
    @SubscribeEvent public static void camp(net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent e){
        if(e.isFromEndFight()||!(e.getEntity() instanceof ServerPlayer p)||p.isCreative()||p.isSpectator()
              ||!here(p.level(),p.blockPosition()))return;
        var l=p.serverLevel();var s=state(l);
        if(!s.on(id(p)))return;
        var a=spots.get(recall(p,s));
        var target=new Vec3(a[0],a[1],a[2]);
        l.getChunkAt(BlockPos.containing(target));
        if(!l.noCollision(p,p.getType().getDimensions().makeBoundingBox(target).deflate(.005))){
            a=spots.get("1");target=new Vec3(a[0],a[1],a[2]);
        }
        e.setDimensionTransition(new net.minecraft.world.level.portal.DimensionTransition(l,target,Vec3.ZERO,a[3],a[4],
            net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        e.setCopyOriginalSpawnPosition(true);
        Footing.reset(p);
    }
    @SubscribeEvent public static void update(ServerTickEvent.Post e){
        ServerLevel l=e.getServer().overworld();
        if(l==null||l.players().isEmpty())return;
        State s=null;long tick=l.getGameTime();
        for(ServerPlayer p:l.players())if(here(l,p.blockPosition())){
            if(s==null)s=state(l);
            explore(p,l,s,tick);
        }
        if(s!=null)step(l,s,tick);
    }
}
