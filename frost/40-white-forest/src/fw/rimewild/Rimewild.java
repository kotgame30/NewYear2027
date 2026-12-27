package fw.rimewild;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Rimewild.ID)
public final class Rimewild {
    public static final String ID="rimewild";
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,ID);
    static final Map<Kin,Supplier<EntityType<Denizen>>> FOLK=new EnumMap<>(Kin.class);
    static final Map<String,Supplier<SoundEvent>> SOUND=new LinkedHashMap<>();
    static final Supplier<EntityType<Gem>> GEM=TYPES.register("fragment",()->EntityType.Builder.of(Gem::new,MobCategory.MISC)
        .sized(.58f,.64f).clientTrackingRange(10).updateInterval(1).noSave().noSummon().build(ID+":fragment"));
    static final Supplier<EntityType<Lance>> BOLT=TYPES.register("shiver",()->EntityType.Builder.of(Lance::new,MobCategory.MISC)
        .sized(.22f,.22f).clientTrackingRange(10).updateInterval(1).noSave().noSummon().build(ID+":shiver"));
    static final Supplier<EntityType<Scar>> TRACE=TYPES.register("spell",()->EntityType.Builder.of(Scar::new,MobCategory.MISC)
        .sized(.1f,.1f).clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(ID+":spell"));
    static ResourceLocation at(String key){return ResourceLocation.fromNamespaceAndPath(ID,key);}
    public Rimewild(IEventBus bus){
        for(Kin k:Kin.values()){
            FOLK.put(k,TYPES.register(k.id,()->EntityType.Builder.<Denizen>of((type,level)->new Denizen(type,level,k),
                k==Kin.SNOWHARE?MobCategory.CREATURE:MobCategory.MONSTER).sized(k.width,k.height).clientTrackingRange(10)
                .updateInterval(1).build(ID+":"+k.id)));
            Set<String> tags=new LinkedHashSet<>();
            for(var a:k.book.values())for(var c:a.cues())tags.add(c.sound());
            tags.add("step");
            if(k!=Kin.SNOWHARE)tags.add("touch");
            for(String tag:tags){
                String key=k.id+"_"+tag;
                SOUND.put(key,SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(at(key))));
            }
        }
        TYPES.register(bus); SOUNDS.register(bus); Flake.init(bus);
        bus.addListener(this::stats);
        NeoForge.EVENT_BUS.addListener(this::snow);
    }
    void stats(EntityAttributeCreationEvent e){FOLK.forEach((k,v)->e.put(v.get(),k.stats()));}
    void snow(ProjectileImpactEvent e){
        if(e.getProjectile() instanceof Snowball ball && ball.getOwner() instanceof Player p && ball.level() instanceof ServerLevel s){
            Vec3 point=e.getRayTraceResult().getLocation();
            for(var m:s.getEntitiesOfClass(Denizen.class,ball.getBoundingBox().inflate(11),x->x.kin==Kin.RUSTLE)){
                if(m.isAlive() && Combat.clear(m,m.getEyePosition(),point.add(0,.15,0)))m.brain.lure(point,p);
            }
        }
    }
    static void sound(Denizen who,String tag,Vec3 v,float level){
        Supplier<SoundEvent> source=SOUND.get(who.kin.id+"_"+tag);
        if(source==null || who.isSilent() || !(who.level() instanceof ServerLevel s))return;
        SoundSource group=who.kin==Kin.SNOWHARE?SoundSource.NEUTRAL:SoundSource.HOSTILE;
        s.playSound(null,v.x,v.y,v.z,source.get(),group,level*(who.copy()?.44f:1),.974f+s.random.nextFloat()*.056f);
    }
}
