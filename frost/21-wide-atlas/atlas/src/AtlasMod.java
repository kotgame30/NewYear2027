
package northatlas;

import com.mojang.brigadier.Command;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(AtlasMod.ID)
public final class AtlasMod {
    public static final String ID="frostwar";
    private static final Logger LOG=LogUtils.getLogger();
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    private static final net.neoforged.neoforge.registries.DeferredHolder<Item,Book> BOOK=ITEMS.register("northern_atlas",Book::new);
    public AtlasMod(IEventBus bus){
        ITEMS.register(bus); SkillEffects.install();
        bus.addListener(AtlasPackets::register);
        var game=NeoForge.EVENT_BUS;QuestSystem.install(game);
        game.addListener(this::joined);game.addListener(this::tick);
        game.addListener(net.neoforged.bus.api.EventPriority.HIGH,this::interact);
        game.addListener(net.neoforged.bus.api.EventPriority.HIGH,this::interactSpecific);
        game.addListener(this::commands);
        LOG.info("NORTHERN ATLAS loaded: independent item and personal world journal");
    }
    private static int radius(ServerPlayer p){int v=SkillEffects.bonus(p,Skill.SCOUT);return v==0?AtlasData.RADIUS:v;}
    static boolean canUse(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&!p.hasDisconnected()&&!groundwork.QuestBridge.transferring(p);
    }
    private static boolean active(ServerPlayer p){
        return p.level().dimension()==Level.OVERWORLD && canUse(p)
            && p.level().getWorldBorder().isWithinBounds(p.blockPosition());
    }
    static boolean holdingAtlas(ServerPlayer p){return p.getMainHandItem().is(BOOK.get())||p.getOffhandItem().is(BOOK.get());}
    static AtlasData data(ServerPlayer p){return AtlasData.of(p.serverLevel());}
    private static boolean issue(ServerPlayer p){
        ItemStack book=new ItemStack(BOOK.get());
        if(p.getInventory().contains(book))return true;
        if(!p.getInventory().add(book))return false;
        return true;
    }
    private void joined(PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return; SkillPackets.send(p,0); QuestSystem.sync(p,true);
        var d=data(p);var page=d.page(p.getUUID());
        if(canUse(p)&&!page.issued&&issue(p)){page.issued=true;d.setDirty();p.sendSystemMessage(Component.literal("Северный атлас у тебя в инвентаре. Возьми в руку и нажми ПКМ."));}
    }
    private void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("northernatlas").executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            if(!canUse(p))return 0;
            if(groundwork.AtlasSealBridge.northernBookSealed(p)){ p.sendSystemMessage(Component.literal("Северный атлас в талисмане. Забери его через /talisman.")); return 0; }
            if(!issue(p)){p.sendSystemMessage(Component.literal("Освободи слот для атласа."));return 0;}
            var d=data(p);var page=d.page(p.getUUID());page.issued=true;d.setDirty();
            p.sendSystemMessage(Component.literal("Северный атлас в инвентаре. Записи остались с тобой."));
            return Command.SINGLE_SUCCESS;
        }));
    }
    private void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        QuestSystem.tick(p);
        if(p.tickCount%20!=0||!active(p))return;
        var d=data(p);var page=d.page(p.getUUID());
        if(!page.issued&&issue(p)){page.issued=true;d.setDirty();}
        d.reveal(page,p.serverLevel(),p.blockPosition(),radius(p));
        SkillData.of(p).discover(p);
        final int complete=(1<<Sites.values().length)-1;
        if(page.seen!=complete)for(Entity npc:p.serverLevel().getEntities(p,p.getBoundingBox().inflate(9),n->Sites.match(n)!=null)){
            if(p.distanceToSqr(npc)<=81 && p.hasLineOfSight(npc))discover(p,npc,false);
        }
    }
    private void interact(PlayerInteractEvent.EntityInteract e){
        // NeoForge has already sent the entity packet before the client hook.
        // Consume this targeted click locally so the held backpack doesn't fall through to Item.use().
        if(clientTailorClick(e,e.getTarget())){
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if(e.getEntity() instanceof ServerPlayer p){
            discover(p,e.getTarget(),true);
            if(QuestSystem.talk(p,e.getTarget(),e.getHand())){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}
        }
    }
    private void interactSpecific(PlayerInteractEvent.EntityInteractSpecific e){
        // NeoForge has already sent the entity packet before the client hook.
        // Consume this targeted click locally so the held backpack doesn't fall through to Item.use().
        if(clientTailorClick(e,e.getTarget())){
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if(e.getEntity() instanceof ServerPlayer p){
            discover(p,e.getTarget(),true);
            if(QuestSystem.talk(p,e.getTarget(),e.getHand())){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}
        }
    }
    private static boolean clientTailorClick(PlayerInteractEvent e,Entity target){
        return e.getLevel().isClientSide&&e.getHand()==InteractionHand.MAIN_HAND
            &&!e.getEntity().isSpectator()&&target.isAlive()&&Sites.match(target)==Sites.SABLE;
    }
    static void discover(ServerPlayer p,Entity entity,boolean used){
        if(!active(p)||!entity.isAlive()||entity.level()!=p.level()||(used&&(p.distanceToSqr(entity)>36||!p.hasLineOfSight(entity))))return;
        Sites site=Sites.match(entity);
        if(site==null&&groundwork.QuestBridge.merchantTarget(entity))site=Sites.GRINCH;
        if(site==null && used && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("luckygroundwork:crow_counter"))site=Sites.CROW;
        if(site==null)return;
        var d=data(p);var page=d.page(p.getUUID());
        if((page.seen&site.bit())==0){
            page.seen|=site.bit();d.setDirty();SkillData.of(p).discover(p);
            p.displayClientMessage(Component.literal("В атласе появилась запись: "+site.name),true);
        }
    }
    private static final class Book extends Item {
        Book(){super(new Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,net.minecraft.world.entity.player.Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p && canUse(p)){
                var d=data(p);var page=d.page(p.getUUID());
                boolean here=active(p);
                if(here)d.reveal(page,p.serverLevel(),p.blockPosition(),radius(p));
                AtlasPackets.open(p,page,here);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
}
