package fw.wander;

import com.mojang.logging.LogUtils;
import static net.minecraft.commands.Commands.literal;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.*;
import org.slf4j.Logger;
import java.util.*;

@Mod(Wanderers.ID)
public final class Wanderers {
    public static final String ID="frostwanderers";
    static final Logger LOG=LogUtils.getLogger();
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final Map<Kind,DeferredHolder<EntityType<?>,EntityType<Walker>>> MOBS=new EnumMap<>(Kind.class);
    public static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(ID,key);}
    static {
        for(Kind k:Kind.ALL)
            MOBS.put(k,TYPES.register(k.key,()->EntityType.Builder.<Walker>of((type,w)->new Walker(type,w,k,false),MobCategory.MONSTER)
                .sized(k.width,k.height).eyeHeight(k.eyes).clientTrackingRange(7).updateInterval(2).build(ID+":"+k.key)));
    }
    public static final DeferredHolder<EntityType<?>,EntityType<Walker>> ECHO=TYPES.register("afterimage",()->
        EntityType.Builder.<Walker>of((type,w)->new Walker(type,w,Kind.WIDOW,true),MobCategory.MISC)
            .noSave().noSummon().sized(.83f,2.36f).eyeHeight(1.99f).clientTrackingRange(6).updateInterval(2).build(ID+":afterimage"));
    public static final DeferredHolder<EntityType<?>,EntityType<Comet>> BOLT=TYPES.register("comet",()->
        EntityType.Builder.<Comet>of(Comet::new,MobCategory.MISC)
            .noSave().noSummon().sized(.22f,.22f).clientTrackingRange(7).updateInterval(1).build(ID+":comet"));
    public Wanderers(IEventBus bus){
        TYPES.register(bus);
        bus.addListener(Wanderers::attributes);
        NeoForge.EVENT_BUS.addListener(Wanderers::tick);
        NeoForge.EVENT_BUS.addListener(Wanderers::commands);
    }
    static void attributes(EntityAttributeCreationEvent event){
        for(Kind k:Kind.ALL)event.put(MOBS.get(k).get(),k.attributes());
        event.put(ECHO.get(),Kind.WIDOW.attributes());
    }
    static void tick(LevelTickEvent.Post event){
        if(event.getLevel() instanceof ServerLevel l&&l.dimension()==Level.OVERWORLD&&l.getGameTime()%20==0
                &&!l.players().isEmpty()&&Frontier.campaign(l))Journey.get(l).tick(l);
    }
    // Overlay components still have a vanilla fallback, and are easy for
    // this mod's client to identify without parsing translated player text.
    static void notice(net.minecraft.server.level.ServerPlayer p,Component message,boolean trail){
        String key=trail?"hud.frostwanderers.trail":"hud.frostwanderers.warning";
        p.displayClientMessage(Component.translatableWithFallback(key,"%s",message),true);
    }
    static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(literal("wanderers").requires(s->s.hasPermission(2))
            .then(literal("status").executes(c->{
                var s=c.getSource();var w=s.getServer().overworld();
                if(!Frontier.campaign(w)){
                    s.sendSuccess(()->Component.literal("Странники · естественные встречи только в кампании Frost1211"),false);
                    return 0;
                }
                var board=Journey.get(w);
                for(Component line:board.report(w))s.sendSuccess(()->line,false);
                return 1;
            })));
    }
}
