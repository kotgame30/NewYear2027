package frostdeath;

import java.util.*;
import de.maxhenkel.corpse.Main;
import de.maxhenkel.corpse.corelib.death.PlayerDeathEvent;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Corpse 1.1.22 keeps its normal LivingDeath -> LivingDrops -> PlayerDeathEvent pipeline.
 * Its last step requests removal of vanilla drops and spawns an entity. Only publish the committed record.
 * The three event boundaries are synchronous, on the same thread, and checked by the server probe. */
final class Capture {
    private static final class Frame {
        final List<ItemEntity> original;
        final boolean eligible;
        boolean accepted;
        UUID id;
        Frame(ServerPlayer p,LivingDropsEvent e){
            original=List.copyOf(e.getDrops());
            eligible=Campaign.drops(p);
        }
    }
    private final Map<ServerPlayer,Outfit> outfits=new WeakHashMap<>();
    void remember(ServerPlayer p){
        if(Campaign.drops(p))outfits.put(p,new Outfit(p));
        else outfits.remove(p);
    }
    private final Map<ServerPlayer,Frame> current=new IdentityHashMap<>();
    private final Set<ServerPlayer> done=Collections.newSetFromMap(new WeakHashMap<>());
    private final Service game;
    Capture(Service game){this.game=game;}
    static void settings(){
        var c=Main.SERVER_CONFIG;
        if(c.maxDeathAge.get()!=0||!c.onlyOwnerAccess.get()||c.skeletonAccess.get()
            ||c.renderEquipment.get()||c.corpseForceDespawnTime.get()!=-1)
            throw new IllegalStateException("Use profile/corpse-server.toml on a fresh isolated copy");
    }
    void before(ServerPlayer p,LivingDropsEvent e) {
        // TrialKit.register() is optional in the campaign release. Never turn a marked loan into property.
        if(Campaign.drops(p))e.getDrops().removeIf(x->loan(x.getItem()));
        current.put(p,new Frame(p,e));
    }
    private static boolean loan(ItemStack s){
        return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean("frost_theatre_loan");
    }
    private static boolean matches(List<ItemEntity> before,List<ItemStack> after) {
        List<ItemStack> pending=new ArrayList<>(after);
        for(var item:before) {
            var stack=item.getItem();
            if(stack.isEmpty())continue;
            int k=0;
            while(k<pending.size()&&!ItemStack.matches(stack,pending.get(k)))k++;
            if(k==pending.size())return false;
            pending.remove(k);
        }
        return pending.isEmpty();
    }
    void capture(PlayerDeathEvent e) {
        var p=e.getPlayer();
        Frame f=current.get(p);
        if(f==null)return;
        // A live config reload must never reopen the coordinate/history path.
        if(Main.SERVER_CONFIG.maxDeathAge.get()!=0)Main.SERVER_CONFIG.maxDeathAge.set(0);
        var death=e.getDeath();
        f.id=death.getId();
        if(!f.eligible)return;
        if(f.accepted||done.contains(p)||game.ledger.recorded(f.id)){
            e.removeDrops();
            f.accepted=true;
            return;
        }
        if(!p.getUUID().equals(death.getPlayerUUID()))throw new IllegalStateException("Wrong death owner");
        boolean ordinary=matches(f.original,death.getAllItems());
        if(!ordinary) {
            // Other mods may replace or merge drops after the equipment snapshot.
            // Keep the final physical drops in this same Death, with no raider rights.
            for(var list:List.of(death.getMainInventory(),death.getArmorInventory(),death.getOffHandInventory()))
                Collections.fill(list,ItemStack.EMPTY);
            var extras=death.getAdditionalItems();
            extras.clear();
            for(var entity:f.original)if(!entity.getItem().isEmpty())extras.add(entity.getItem().copy());
            System.err.println("[FrostDeath] Slot mismatch. Final drops kept for their owner.");
        }
        // Vanilla spills menu cursor and personal 2x2 supplies after normal death drops. Reserve them first.
        int dropEnd=41+death.getAdditionalItems().size();
        var carried=p.containerMenu.getCarried();
        if(!carried.isEmpty()&&!loan(carried))death.getAdditionalItems().add(carried.copy());
        var grid=p.inventoryMenu.getCraftSlots();
        for(int i=0;i<grid.getContainerSize();i++) {
            var stack=grid.getItem(i);
            if(!stack.isEmpty()&&!loan(stack))death.getAdditionalItems().add(stack.copy());
        }
        var cause=ordinary?Incident.resolve(p,e.getSource()):new Incident("После боя",null);
        var intake=new Lot(death,game.ledger.next(p.getUUID()),cause.reason(),game.sites.locate(p));
        var outfit=outfits.remove(p);
        if(outfit!=null)outfit.annotate(p,intake,dropEnd);
        boolean success=false;
        try {
            game.intake(p,intake,cause);
            success=true;
        } finally {
            // World callbacks and notifications run after durable commit. A failing listener
            // there must not allow Corpse's catch block to leave a second loose drop.
            if(success||game.ledger.recorded(f.id)){
                game.shipping.clock.clearAssailant(p.getUUID());
                f.accepted=true;
                done.add(p);
                e.removeDrops();
                p.containerMenu.setCarried(ItemStack.EMPTY);
                grid.clearContent();
            }
        }
    }
    void preventBody(EntityJoinLevelEvent e) {
        if(e.loadedFromDisk()||!(e.getEntity() instanceof CorpseEntity body))return;
        if(current.values().stream().anyMatch(f->body.getDeath().getId().equals(f.id)))e.setCanceled(true);
    }
    void after(ServerPlayer p,LivingDropsEvent e) {
        var f=current.remove(p);
        if(f==null||e.isCanceled())return;
        if(f.accepted){
            e.getDrops().clear();
            return;
        }
        // Outside the campaign leave the pre-Corpse result intact, including TrialKit filtering.
        if(f.id!=null&&e.getDrops().isEmpty()&&game.ledger.ready())e.getDrops().addAll(f.original);
    }
    void respawn(ServerPlayer p){done.remove(p);current.remove(p);outfits.remove(p);}
}
