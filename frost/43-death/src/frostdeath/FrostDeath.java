package frostdeath;

import java.io.IOException;
import net.minecraft.world.entity.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.*;

@Mod("frostdeath")
public final class FrostDeath {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("frostdeath");
    static final DeferredBlock<Cairn> CAIRN=BLOCKS.register("cairn",Cairn::new);
    static final DeferredBlock<Counter> COUNTER=BLOCKS.register("counter",Counter::new);
    static final DeferredBlock<Arbor> PRESS=BLOCKS.register("garage_press",Arbor::new);
    static final DeferredBlock<Drift> DRIFT=BLOCKS.register("garage_drift",Drift::new);
    static final DeferredBlock<GarageSign> SIGN=BLOCKS.register("garage_fascia",GarageSign::new);
    private static final DeferredRegister<EntityType<?>> SET=DeferredRegister.create(Registries.ENTITY_TYPE,"frostdeath");
    static final DeferredHolder<EntityType<?>,EntityType<BayProp>> SCENE=SET.register("workshop",()->
        EntityType.Builder.<BayProp>of(BayProp::new,MobCategory.MISC).sized(2f,1.1f).clientTrackingRange(7)
        .updateInterval(40).fireImmune().noSave().noSummon().build("frostdeath:workshop"));
    static Service current;
    public static boolean usesPersonalTrail(LivingDropsEvent event){
        return current!=null&&event.getEntity() instanceof ServerPlayer p&&p.server==current.server&&
            p.server.isSameThread()&&current.ledger.ready()&&Campaign.drops(p);
    }
    public FrostDeath(IEventBus mod) {
        BLOCKS.register(mod);SET.register(mod);Contact.register(mod);
        mod.addListener(Wire::register);
        mod.addListener(this::setup);
    }
    private void setup(FMLCommonSetupEvent ev) {
        // After all mod constructors, therefore after Corpse's own LOWEST drops listener.
        ev.enqueueWork(()->{
            var b=NeoForge.EVENT_BUS;
            b.addListener(this::start);
            b.addListener(GarageAdmin::setup);
            b.addListener((ServerStartedEvent e)->{
                if(current!=null)try{current.shipping.move.startup();}
                catch(IOException ex){throw new IllegalStateException("Данные приёмки сохранены. Проверьте журнал перемещения.",ex);}
            });
            NoEnderChest.install(b);
            GarageProtection.install(b);
            b.addListener((ServerStoppingEvent e)->{
                if(current!=null){current.ledger.disk.closeDrafts();current.shipping.clock.save();}
            });
            b.addListener((ServerStoppedEvent e)->{current=null;TrailEvents.stop();GarageAdmin.stop();});
            b.addListener((ServerTickEvent.Post e)->{if(current!=null)current.tick();});
            b.addListener(EventPriority.HIGHEST,(LivingIncomingDamageEvent e)->{if(current!=null){Exposure.impact(e);if(!e.isCanceled())current.shipping.garage.protect(e);}});
            b.addListener((LivingDamageEvent.Post e)->{if(current!=null)Incident.hurt(e);});
            b.addListener(EventPriority.HIGHEST,(LivingDeathEvent e)->{
                if(current!=null&&e.getEntity() instanceof ServerPlayer p)current.capture.remember(p);
            });
            b.addListener(EventPriority.LOW,(LivingDropsEvent e)->{
                if(current!=null&&e.getEntity() instanceof ServerPlayer p)current.capture.before(p,e);
            });
            b.addListener(EventPriority.HIGHEST,(de.maxhenkel.corpse.corelib.death.PlayerDeathEvent e)->{
                if(current!=null)current.capture.capture(e);
            });
            b.addListener(EventPriority.HIGHEST,(EntityJoinLevelEvent e)->{
                if(current!=null&&!e.getLevel().isClientSide){
                    if(e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot&&
                    (shot instanceof net.minecraft.world.entity.projectile.AbstractArrow||
                     shot.getType().builtInRegistryHolder().key().location().getNamespace().equals("tacz")))Exposure.fired(shot);
                current.shipping.garage.shot(e.getEntity());
                    current.capture.preventBody(e);
                }
            });
            b.addListener(EventPriority.LOWEST,true,(LivingDropsEvent e)->{
                if(current!=null&&e.getEntity() instanceof ServerPlayer p)current.capture.after(p,e);
            });
            b.addListener(EventPriority.HIGHEST,this::click);
            b.addListener(EventPriority.HIGHEST,(AttackEntityEvent e)->{
                if(current!=null&&e.getTarget() instanceof ServerPlayer&&e.getEntity() instanceof ServerPlayer hitter)
                    Exposure.commit(hitter);
                if(current!=null&&Campaign.DEMO&&e.getEntity() instanceof ServerPlayer p&&
                   !current.shipping.desk.contest.canWield(p,p.getMainHandItem())){
                    e.setCanceled(true);
                    current.shipping.note(p.getUUID(),"Привязка образца не подтверждена. Проверь оригинал на приёмке.");
                }
            });
            b.addListener((PlayerEvent.Clone e)->{
                if(current==null||!(e.getEntity() instanceof ServerPlayer target)||
                    !target.getUUID().equals(e.getOriginal().getUUID()))return;
                var before=e.getOriginal().getPersistentData();
                var after=target.getPersistentData();
                RoadNotes.copy((ServerPlayer)e.getOriginal(),target);
                for(var key:java.util.List.of("frost_death_quiet","frost_death_seen"))
                    if(before.contains(key))after.putBoolean(key,before.getBoolean(key));
                // Player clones may lose NeoForgeData. Keep the existing inventory generation,
                // never advance it here, and never copy another module's items or wallet.
                String key="fw_market_generation";
                if(before.getLong(key)>after.getLong(key))after.putLong(key,before.getLong(key));
            });
            b.addListener((PlayerEvent.PlayerRespawnEvent e)->{
                if(current!=null&&e.getEntity() instanceof ServerPlayer p&&!e.isEndConquered())current.respawn(p);
            });
            b.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
                if(current!=null&&e.getEntity() instanceof ServerPlayer p)current.logout(p);
            });
        });
    }
    private void start(ServerStartingEvent e){
        if(!Boolean.getBoolean("frost.death.copy"))return;
        if(!e.getServer().isDedicatedServer())throw new IllegalStateException("Use the isolated server profile");
        Capture.settings();
        try {current=new Service(e.getServer());}
        catch(IOException ex){throw new IllegalStateException("Не удалось открыть журнал имущества. "+ex.getMessage(),ex);}
    }
    private void click(PlayerInteractEvent.RightClickBlock e){
        var state=e.getLevel().getBlockState(e.getPos());
        boolean stand=state.is(COUNTER.get());
        if(current!=null&&e.getLevel()==current.server.overworld()&&e.getEntity() instanceof ServerPlayer worker&&
            (current.shipping.workshop.isTool(e.getPos())||Fitting.tray(current.shipping,e.getPos()))){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND){
                if(Fitting.tray(current.shipping,e.getPos()))current.shipping.workshop.select(worker,e.getPos(),e.getHitVec().getLocation());
                else current.shipping.workshop.use(worker,e.getPos());
            }
            return;
        }
        if(current!=null&&e.getLevel()==current.server.overworld()&&e.getEntity() instanceof ServerPlayer guest&&
            current.shipping.desk(e.getPos())&&current.shipping.partner instanceof Reception){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)current.shipping.counter(guest);
            return;
        }
        if(current!=null&&Campaign.DEMO&&current.shipping.enabled&&e.getEntity() instanceof ServerPlayer visitor&&
           e.getPos().equals(current.shipping.site.challenge())&&e.getLevel()==current.server.overworld()){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            current.challenge(visitor);return;
        }
        if(!state.is(CAIRN.get())&&!stand)return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(current!=null&&e.getEntity() instanceof ServerPlayer p){
            if(!stand)current.click(p,e.getPos());
            else if(current.shipping.desk(e.getPos()))current.shipping.counter(p);
        }
    }
}
