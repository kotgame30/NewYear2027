package fw.snowroot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Vanilla advancements are the only personal ledger. They are saved and sent to the owner
 * by Minecraft. Server gates stay shared, but opening one doesn't decorate everyone else's book. */
@EventBusSubscriber(modid=Snowroot.ID)
public final class Chronicle {
    record Guardian(String id,String type,Vec3 at,double radius) {}
    static final Map<UUID,Guardian> REAL=Map.of(
        UUID.fromString("54ac2404-fa9e-563b-8dbc-96e245343bf2"),
            new Guardian("hart","rimewild:whitehart",Site.world(167.5,48.5,-28.5),39),
        UUID.fromString("b708056e-c01c-5451-bd73-6d21db977e23"),
            new Guardian("apprentice","rimewild:pupil",Site.world(217.5,44,-18.5),38),
        UUID.fromString("e8dbe678-9716-5e7d-9b25-be375f1c2882"),
            new Guardian("mistress","frostwitchvisual:frost_witch",Site.LAKE,37));

    static Guardian guardian(LivingEntity who){
        var g=REAL.get(who.getUUID());
        if(g==null||!who.getTags().contains("whiteforest")||!who.getTags().contains(g.id))return null;
        return BuiltInRegistries.ENTITY_TYPE.getKey(who.getType()).toString().equals(g.type)?g:null;
    }
    static boolean visitor(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()
            &&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer)
            &&Site.here(p.level(),p.blockPosition());
    }
    static void award(ServerPlayer p,String id){
        if(!visitor(p))return;
        var a=p.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("snowroot","forest/"+id));
        if(a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone())
            p.getAdvancements().award(a,"visit");
    }
    static boolean near(ServerPlayer p,double x,double y,double z,double distance){
        return p.distanceToSqr(Site.X+x,Site.Y+y,Site.Z+z)<=distance*distance;
    }
    static void walk(ServerPlayer p,Ritual.State state){
        if(near(p,.5,184,105.5,5.5))award(p,"threshold");
        if(state.on("secret")&&near(p,21.5,78,-42.5,11))award(p,"memory");
        if(state.on("cascade")&&near(p,143.5,72,-37.5,6.5))award(p,"cascade");
        if(state.on("vigil")&&(near(p,49,6,136,6)||near(p,.5,-16.5,120.5,8)))award(p,"vigil");
    }
    static boolean open(Guardian g,Ritual.State state){
        return g.id.equals("mistress")?state.on("vigil"):state.on("cascade");
    }
    @SubscribeEvent public static void gate(LivingIncomingDamageEvent e){
        var g=guardian(e.getEntity());
        if(g==null||!(e.getEntity().level() instanceof ServerLevel l)||!Site.here(l,e.getEntity().blockPosition()))return;
        if(!open(g,Ritual.state(l))||e.getSource().getEntity() instanceof ServerPlayer p &&
            (!visitor(p)||p.distanceToSqr(g.at)>g.radius*g.radius))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void record(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        var g=guardian(e.getEntity());
        if(g==null||!visitor(p)||p.level()!=e.getEntity().level()||p.distanceToSqr(g.at)>g.radius*g.radius)return;
        Ritual.state(p.serverLevel()).strikes.computeIfAbsent(g.id,key->new HashMap<>()).put(p.getUUID(),p.level().getGameTime());
    }
    static void finish(ServerLevel l,Ritual.State state,Guardian g,LivingEntity who,net.minecraft.world.entity.Entity killer){
        long tick=l.getGameTime();
        var party=state.strikes.remove(g.id);
        for(ServerPlayer p:l.players()){
            if(!visitor(p)||p.distanceToSqr(g.at)>g.radius*g.radius||p.distanceToSqr(who)>58*58)continue;
            if(killer==p||party!=null&&tick-party.getOrDefault(p.getUUID(),-2400L)<=1800)award(p,g.id);
        }
    }
    private Chronicle(){}
}
