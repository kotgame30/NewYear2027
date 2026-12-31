package fw.beast;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;

public final class Voices {
    private static final DeferredRegister<SoundEvent> REG=DeferredRegister.create(Registries.SOUND_EVENT,Bestiary.ID);
    private static final Map<String,net.neoforged.neoforge.registries.DeferredHolder<SoundEvent,SoundEvent>> bank=new HashMap<>();
    private static final Set<String> kinds=new HashSet<>();
    // The two spider types share entity.spider.*. A positional sound doesn't
    // carry an entity ID, and the previous corpse can occupy the same point.
    private static java.lang.ref.WeakReference<Entity> hit=new java.lang.ref.WeakReference<>(null);
    private static long hitTime;
    private static void damage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        Entity e=event.getEntity();
        if(e instanceof net.minecraft.world.entity.monster.Spider && !e.level().isClientSide){
            hit=new java.lang.ref.WeakReference<>(e);hitTime=e.level().getGameTime();
        }
    }
    static void init(IEventBus bus){
        kinds.addAll(Bestiary.FORMS.values());kinds.add("candle");
        for(String mob:kinds)for(String role:"idle alert attack hurt death move special".split(" ")){
            String name=mob+"."+role;
            bank.put(name,REG.register(name,()->SoundEvent.createVariableRangeEvent(Bestiary.id(name))));
        }
        REG.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Voices::damage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Voices::swap);
    }
    static SoundEvent sound(String k,String role){return bank.get(k+"."+role).get();}
    static void emit(Entity e,String k,String role,float vol,float pitch){
        if(k==null||e.isSilent()||e.level().isClientSide)return;
        e.level().playSound(null,e.getX(),e.getY(),e.getZ(),sound(k,role),e.getSoundSource(),vol*.85f,
            Math.clamp(.97f+(pitch-1)*.22f+e.getRandom().nextFloat()*.06f,.78f,1.22f));
    }
    static void swap(PlayLevelSoundEvent event){
        var id=event.getSound().value().getLocation();
        if(!"minecraft".equals(id.getNamespace()))return;
        String path=id.getPath();
        if(!path.startsWith("entity."))return;
        int split=path.indexOf('.',7);if(split<0)return;
        String type=path.substring(7,split);
        if(!SetNames.ALL.contains(type))return;
        Entity source=null;
        if(event instanceof PlayLevelSoundEvent.AtEntity a)source=a.getEntity();
        else if(event instanceof PlayLevelSoundEvent.AtPosition a){
            Vec3 at=a.getPosition();
            Entity recent=hit.get();
            if(type.equals("spider")&&(path.endsWith(".death")||path.endsWith(".hurt"))&&recent!=null&&
                recent.level()==event.getLevel()&&hitTime==event.getLevel().getGameTime()&&recent.position().distanceToSqr(at)<.0001)
                source=recent;
            double min=source==null?.035:0;
            for(Mob m:event.getLevel().getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(.16))){
                double d=m.position().distanceToSqr(at);
                if(d<min&&matches(type,m)){source=m;min=d;}
            }
        }
        if(source==null||!matches(type,source))return;
        String k=Bestiary.kind(source);
        if(k==null)return;
        String action=path.substring(split+1);
        String role=action.contains("hurt")?"hurt":action.contains("death")?"death":
            action.contains("step")||action.contains("flap")||action.contains("swim")||action.contains("jump")||action.contains("squish")?"move":
            action.contains("ambient")?"idle":action.contains("warn")||action.contains("scream")?"alert":"attack";
        event.setSound(bank.get(k+"."+role));
        event.setNewPitch(Math.clamp(1+(event.getNewPitch()-1)*.42f,.83f,1.23f));
        event.setNewVolume(Math.min(event.getNewVolume(),role.equals("move")?.32f:.91f));
    }
    static boolean matches(String t,Entity e){
        String n=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return t.equals(n)||t.equals("spider")&&n.equals("cave_spider")||t.equals("skeleton")&&n.equals("stray")
            ||t.equals("zombie")&&n.equals("drowned");
    }
    private static class SetNames{
        static final Set<String> ALL=Set.of("zombie","skeleton","stray","creeper","spider","enderman","polar_bear","bat","witch","slime","drowned","phantom","cave_spider");
    }
    static void cue(Entity at,SoundEvent old,float volume,float pitch){
        String key=Bestiary.kind(at);
        if(key==null)key=at instanceof net.minecraft.world.entity.projectile.Snowball?"witch":"whaler";
        String name=old.getLocation().getPath();
        String role=switch(name){
            case "block.snow.break","block.chest.open","entity.polar_bear.warning","block.amethyst_block.chime","item.firecharge.use","block.chain.hit","entity.parrot.ambient" ->"alert";
            case "entity.firework_rocket.blast"->key.equals("witch")?"special":"attack";
            case "entity.drowned.shoot","entity.witch.throw","entity.wolf.growl","block.amethyst_block.hit","item.trident.hit"->"attack";
            case "block.powder_snow.break"->key.equals("blizzard")?"alert":"attack";
            case "block.wood.break","entity.snow_golem.shoot"->"special";
            case "block.powder_snow.step","block.copper_bulb.turn_on","item.crossbow.quick_charge_1"->"alert";
            default->"special";
        };
        if(key.equals("bear")&&name.equals("block.chain.hit"))role="attack";
        if(key.equals("rimewolf")&&pitch<.8f)role="alert";
        emit(at,key,role,volume,pitch);
    }
    private static boolean tickStart(Mob m){
        return !Bestiary.clip(m).isEmpty()&&Bestiary.elapsed(m)==1;
    }
    static void accents(Mob m,String k){
        if(m.isSilent())return;
        if(tickStart(m)){
            String action=Bestiary.clip(m);
            if((k.equals("rimewolf")&&action.equals("pounce"))||(k.equals("aurora")&&action.equals("dive"))
              ||(k.equals("crystal")&&action.equals("pounce"))||(k.equals("blizzard")&&action.equals("slash"))
              ||(k.equals("raven")&&action.equals("steal")))emit(m,k,"attack",.75f,1);
            if((k.equals("rimewolf")&&action.equals("scent"))||(k.equals("aurora")&&action.equals("skim"))
              ||(k.equals("snowman")&&action.equals("freeze"))||(k.equals("mimic")&&action.equals("hide")))emit(m,k,"special",.56f,1);
        }
        int t=m.tickCount;
        if((k.equals("raven")||k.equals("candle")||k.equals("blizzard")||k.equals("mimic")||k.equals("bear")||k.equals("witch"))
          && t%14==0&&m.getDeltaMovement().lengthSqr()>.018&&(m.onGround()||k.equals("raven")||k.equals("candle")))
            emit(m,k,"move",.29f,1);
        if((k.equals("candle")||k.equals("mimic")||k.equals("drift"))&&t%167==60&&(Bestiary.clip(m).isEmpty()||Bestiary.clip(m).equals("gift")))emit(m,k,"idle",.42f,1);
    }
}
